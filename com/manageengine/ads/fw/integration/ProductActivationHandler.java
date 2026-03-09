package com.manageengine.ads.fw.integration;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.startup.actions.SingleStartUp;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.io.UnsupportedEncodingException;
import java.net.InetAddress;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ProductActivationHandler implements IntegrationConstants {
   private static Logger logger = Logger.getLogger("ProductActivation");

   public static boolean startProduct(String productName) {
      boolean status = false;
      if (!JumpToHandler.isRemotelyHostedProduct(productName) && CommonUtil.isProductIntegrated(productName)) {
         try {
            activateProduct(productName);
            String productGUID = CommonUtil.getProductInfoDetails(CommonUtil.getProductId(productName), "GUID");
            JSONObject productDetails = new JSONObject();
            productDetails.put("TAG_NAME", CommonUtil.getProductTagName(CommonUtil.getProductId(productName)));
            productDetails.put("SHOW_SPLASHSCREEN", "false");
            productDetails.put("GUID", productGUID);
            SingleStartUp.startIntegratedProducts(new JSONArray().put(productDetails).toString());
            String url = CommonUtil.getProductURL(productName);

            for (int count = 0; count < 60; count++) {
               if (JumpToHandler.testConnection(url)) {
                  logger.log(Level.INFO, "Started Product " + productName + ", " + url + "  integrate or update product called");
                  status = integrateProduct(productName);
                  CommonUtil.resetProductInfos();
                  logger.log(Level.INFO, "Product Integration status : " + status);
                  break;
               }

               try {
                  Thread.sleep(6000L);
               } catch (Exception var9) {
                  logger.log(Level.INFO, var9.getMessage());
               }
            }

            if (status) {
               new DBSynchronizer().synchronize(true);
            }

            String confFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "client_params.conf";

            try {
               Properties props = StartupUtil.getProperties(confFileName);
               props.setProperty("LAUNCH_BROWSER_CLIENT", "true");
               props.setProperty("LAUNCH_TRAY_ICON", "true");
               props.setProperty("LAUNCH_SPLASH_SCREEN", "true");
               StartupUtil.storeProperties(props, confFileName);
            } catch (Exception var8) {
               status = false;
               var8.printStackTrace();
            }
         } catch (Exception var10) {
            var10.printStackTrace();
         }
      }

      return status;
   }

   public static JSONArray getProductActivationDetail() {
      JSONArray productActivationDetail = new JSONArray();

      try {
         DataObject dataObj = CommonUtil.getCachedPersistence().get("ADSProductInfos", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("ADSProductInfos");
            Iterator rowsIterator = dataObj.getRows("ADSProductInfos");

            while (rowsIterator.hasNext()) {
               JSONObject productActivationObj = new JSONObject();
               row = (Row)rowsIterator.next();
               productActivationObj.put("IS_ACTIVATED", (Boolean)row.get("IS_ACTIVATED"));
               productActivationObj.put("PRODUCT_NAME", CommonUtil.getProductName((Long)row.get("PRODUCT_ID")));
               productActivationDetail.put(productActivationObj);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in getProductActivationDetail", (Throwable)var5);
      }

      return productActivationDetail;
   }

   public static void updateProductActivationDetails(JSONArray productActivationDetails) {
      try {
         for (int i = 0; i < productActivationDetails.length(); i++) {
            JSONObject productActivationDetail = productActivationDetails.getJSONObject(i);
            Long productId = CommonUtil.getProductId(productActivationDetail.getString("PRODUCT_NAME"));
            Criteria criteria = new Criteria(Column.getColumn("ADSProductInfos", "PRODUCT_ID"), productId, 0);
            DataObject dataobject = CommonUtil.getPersistence().get("ADSProductInfos", criteria);
            if (!dataobject.isEmpty()) {
               Row row = dataobject.getFirstRow("ADSProductInfos");
               row.set("IS_ACTIVATED", productActivationDetail.get("IS_ACTIVATED"));
               dataobject.updateRow(row);
               CommonUtil.getPersistence().update(dataobject);
            }
         }

         CommonUtil.resetProductInfos();
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in updateProductActivationDetails", (Throwable)var7);
      }
   }

   public static boolean activateProduct(String productName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductInfos", "PRODUCT_ID"), CommonUtil.getProductId(productName), 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSProductInfos", criteria);
         Row row = dataobject.getRow("ADSProductInfos");
         row.set("IS_ACTIVATED", "true");
         row.set("ACTIVATED_BY_BUNDLE", CommonUtil.getProductDetails().getProperty("product.build_type"));
         dataobject.updateRow(row);
         CommonUtil.getPersistence().update(dataobject);
         CommonUtil.resetProductInfos();
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return true;
   }

   private static boolean integrateProduct(String productName) {
      boolean status = true;

      try {
         Properties integrationParams = getIntegrationParams();
         JSONObject productdetails = CommonUtil.getADSProductDetails(productName);
         status = IntegrationHandler.syncProductSettings(integrationParams, productdetails);
      } catch (Exception var4) {
         status = false;
         logger.info("Exception occurred while integrating product from ProductIntegrationThread");
      }

      return status;
   }

   private static Properties getIntegrationParams() throws DataAccessException, JSONException, UnsupportedEncodingException, UnknownHostException {
      XMLHandler serverXml = new XMLHandler("server.xml");
      JSONObject serverSettings = serverXml.getConnectionSettings();
      String localHost = InetAddress.getLocalHost().getHostName();
      String integrationUrl = CommonUtil.getProductParamValue("PARENT_JUMPTO_URL");
      String productActivationUrl = CommonUtil.getProductParamValue("PARENT_ACTIVATION_URL");
      String protocol = "TRUE".equalsIgnoreCase(serverSettings.optString("SSL", null)) ? "https" : "http";
      int portNumber = Integer.parseInt(
         "TRUE".equalsIgnoreCase(serverSettings.optString("SSL", null)) ? serverSettings.optString("HTTPS", null) : serverSettings.optString("HTTP", null)
      );
      JSONObject productParams = CommonUtil.getADSProductDetails(CommonUtil.getProductName());
      Properties params = new Properties();
      params.put("INTEGRATED_PRODUCT_NAME", CommonUtil.getProductName());
      params.put("UPDATE_TYPE", "update");
      params.put("PROTOCOL", protocol);
      params.put("HOST", localHost);
      params.put("PORT", portNumber);
      params.put("USERNAME", "admin");
      params.put("PASSWORD", "admin");
      params.put("PARENT_APP", CommonUtil.getProductName());
      params.put("PARENT_APP_SEQNO", ProductUniqueSeqGenerator.getCurrentSeqNumber());
      params.put("SEQUENCE_ID", ProductUniqueSeqGenerator.getCurrentSeqNumber());
      params.put("PARENT_APP_LOCALE", I18NUtil.getProductLocale());
      if (integrationUrl != null) {
         params.put("PARENT_JUMPTO_URL", URLEncoder.encode(integrationUrl, "UTF-8"));
      }

      if (productActivationUrl != null) {
         params.put("PARENT_ACTIVATION_URL", URLEncoder.encode(productActivationUrl, "UTF-8"));
      }

      if (productParams.has("CONTEXT")) {
         params.put("CONTEXT", productParams.get("CONTEXT"));
      } else {
         params.put("CONTEXT", "");
      }

      return params;
   }
}
