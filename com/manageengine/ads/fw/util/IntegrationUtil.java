package com.manageengine.ads.fw.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.fw.version.VersionManager;
import com.manageengine.ads.startup.util.RegistryUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.net.InetAddress;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IntegrationUtil {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static Boolean isIntegratedProductsUsingHttps = null;

   public static void restoreProductIntegration() {
      String productName = CommonUtil.getProductName();
      String parentAppName = CommonUtil.getParentAppName();
      if (parentAppName != null && !productName.equalsIgnoreCase(parentAppName)) {
         boolean isProductRemoved = false;

         try {
            JSONObject parentDetails = getProductDetails(parentAppName);
            if (parentDetails.has("IS_INTEGRATED") && parentDetails.getBoolean("IS_INTEGRATED")) {
               isProductRemoved = !isProductIntegrated(parentAppName);
            }

            if (isProductRemoved) {
               removeIntegrationDetails(parentAppName);
            }
         } catch (Exception var4) {
            out.log(Level.INFO, "Exception in restoreProductIntegration :" + var4.getMessage());
         }
      }
   }

   public static void notifyLocalHostIntegration() {
      String productToBeNotified = CommonUtil.getProductParamValue("AUTO_INTEGRATION_NOTIFY_PRODUCTS", "");
      String[] products = productToBeNotified.split(",");

      for (int i = 0; i < products.length; i++) {
         try {
            String guid = (String)DBUtil.getColumnValue(
               "ADSProductInfos", "GUID", new Criteria(Column.getColumn("ADSProductInfos", "PRODUCT_ID"), CommonUtil.getProductIdByTagName(products[i]), 0)
            );
            String installLocation = RegistryUtil.getInstalledLocation(guid);
            if (installLocation != null) {
               boolean isProductIntegrated = true;
               String productDetailFile = installLocation.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
               String port = StartupUtil.getProductDetails("PORT", productDetailFile);
               if (port != null) {
                  Properties properties = new Properties();
                  properties.setProperty("PRODUCT_SEQ_ID", CommonUtil.getProductParamValue("PRODUCT_SEQ_NO"));
                  properties.setProperty("PRODUCT_NAME", URLEncoder.encode(CommonUtil.getProductName()));
                  properties.setProperty("method", "post");
                  StringBuilder url = new StringBuilder();
                  url.append(StartupUtil.getProductDetails("PROTOCOL", productDetailFile));
                  url.append("://");
                  url.append(InetAddress.getLocalHost().getHostName());
                  url.append(":");
                  url.append(port);
                  url.append("/servlet/CheckProductIntegration");
                  RestAPI api = new RestAPI();
                  api.execute(url, properties);
                  isProductIntegrated = !api.getResponseText().equalsIgnoreCase("false");
               }

               if (isProductIntegrated) {
                  out.log(Level.INFO, "isProductIntegrated " + isProductIntegrated);
               }
            }
         } catch (Exception var11) {
            out.log(Level.INFO, "Exception in notifyLocalHostIntegration :" + var11.getMessage());
         }
      }
   }

   public static void removeIntegrationDetails(String parentAppName) {
      try {
         Criteria cri = new Criteria(Column.getColumn("ADSProductDetails", "INTEGRATED_PRODUCT_NAME"), parentAppName, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(cri);
         cri = new Criteria(Column.getColumn("ADSProductParams", "PARAM_NAME"), "PARENT_APP", 0);
         CommonUtil.getPersistence(new boolean[0]).delete(cri);
         cri = new Criteria(Column.getColumn("ADSProductParams", "PARAM_NAME"), "PARENT_APP_SEQNO", 0);
         CommonUtil.getPersistence(new boolean[0]).delete(cri);
         ProductAccessHostHandler.deleteProductHosts(null);
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception in removeIntegrationDetails :" + var2.getMessage());
      }
   }

   public static JSONObject getProductDetails(String productName) {
      JSONObject productDetails = new JSONObject();

      try {
         JSONObject details = JumpToHandler.getProductSettings(productName);
         Iterator it = details.keys();
         String key = null;

         while (it.hasNext()) {
            key = (String)it.next();
         }

         productDetails = details.getJSONObject(key);
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in getProductDetails :" + var5.getMessage());
      }

      return productDetails;
   }

   public static boolean isProductIntegrated(String productName) {
      boolean isProductIntegrated = true;

      try {
         Properties properties = new Properties();
         String productSeqId = CommonUtil.getProductParamValue("PRODUCT_SEQ_NO");
         properties.setProperty("PRODUCT_SEQ_ID", productSeqId);
         RestAPI api = new RestAPI();
         api.execute(CommonUtil.getProductId(productName), "CHECK_PRODUCT_INTEGRATION", properties);
         isProductIntegrated = !api.getResponseText().equalsIgnoreCase("false");
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in isProductIntegrated :" + var5.getMessage());
      }

      return isProductIntegrated;
   }

   public static boolean isIntegratedProduct(String productName, String sequenceId) {
      boolean isProductIntegrated = false;
      JSONObject integrationSettings = getProductDetails(productName);
      if (integrationSettings.has("SEQUENCE_ID")) {
         String productSequenceId = integrationSettings.optString("SEQUENCE_ID", null);
         if (sequenceId.equalsIgnoreCase(productSequenceId)) {
            isProductIntegrated = true;
         }
      }

      return isProductIntegrated;
   }

   public static boolean isIntegratedProduct(JSONObject productSettings) {
      try {
         Long productId = productSettings.getLong("PRODUCT_ID");
         String productName = CommonUtil.getProductName(productId.toString());
         String url = CommonUtil.constructURL(productSettings).toString();
         JSONObject integrationSettings = getProductDetails(productName);
         if (integrationSettings.has("SEQUENCE_ID")) {
            JSONObject versionDetails = productSettings.optJSONObject("VERSION_DETAILS");
            if (versionDetails == null) {
               try {
                  Properties props = new Properties();
                  props.put("USERNAME", productSettings.optString("USERNAME"));
                  props.put("PASSWORD", productSettings.optString("PASSWORD"));
                  versionDetails = VersionManager.getProductVersion(productId, new StringBuilder(url), props);
               } catch (Exception var8) {
                  out.log(Level.INFO, "Unable to get productSequence number :" + productName);
               }
            }

            String productSequenceId = versionDetails.optString("PRODUCT_SEQ_NO", null);
            String sequenceId = integrationSettings.optString("SEQUENCE_ID", null);
            if (versionDetails.has("PRODUCT_NAME") && !sequenceId.equalsIgnoreCase(productSequenceId)) {
               return false;
            }
         }
      } catch (Exception var9) {
         out.log(Level.INFO, "Exception in isIntegratedProduct:" + var9.getMessage());
      }

      return true;
   }

   public static boolean validateProductSettings(JSONObject productSettings) {
      boolean status = false;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productSettings.getLong("PRODUCT_ID"), 0);
         c = c.and(new Criteria(Column.getColumn("ADSProductDetails", "HOST"), productSettings.optString("HOST", null), 0));
         c = c.and(new Criteria(Column.getColumn("ADSProductDetails", "PORT"), productSettings.getInt("PORT"), 0));
         c = c.and(new Criteria(Column.getColumn("ADSProductDetails", "PROTOCOL"), productSettings.optString("PROTOCOL"), 0));
         if (CommonUtil.getPersistence(new boolean[0]).get("ADSProductDetails", c).isEmpty()) {
            status = false;
         } else {
            status = true;
         }
      } catch (Exception var3) {
         out.log(Level.INFO, " ", var3.getMessage());
      }

      return status;
   }

   public static JSONObject getIntergatedProductsURL() {
      String table = "ADSProductDetails";
      String url = null;
      JSONObject urlObj = new JSONObject();

      try {
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(table, (Criteria)null);
         Iterator it = dO.getRows(table);

         while (it.hasNext()) {
            Row productRow = (Row)it.next();
            String protocol = (String)productRow.get("PROTOCOL");
            String host = (String)productRow.get("HOST");
            int port = (Integer)productRow.get("PORT");
            String tagName = CommonUtil.getProductTagName((Long)productRow.get("PRODUCT_ID"));
            url = CommonUtil.constructURL(protocol, host, port).toString();
            urlObj.put(tagName, url);
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception in getIntergatedProductsURL : ", var10.getMessage());
      }

      return urlObj;
   }

   public static void resetProductsDetailsCache() {
      isIntegratedProductsUsingHttps = null;
   }

   public static boolean areIntegratedProductsUsingHttps() {
      return areIntegratedProductsUsingHttps(false);
   }

   public static boolean areIntegratedProductsUsingHttps(boolean checkFromCache) {
      if (checkFromCache && isIntegratedProductsUsingHttps != null) {
         return isIntegratedProductsUsingHttps;
      } else {
         try {
            Criteria criteria = new Criteria(Column.getColumn("ADSProductDetails", "PROTOCOL"), "http", 0, false);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSProductDetails", "IS_INTEGRATED"), true, 0));
            Iterator iterator = DBUtil.getRows("ADSProductDetails", criteria);
            if (iterator != null) {
               isIntegratedProductsUsingHttps = false;
               return isIntegratedProductsUsingHttps;
            }
         } catch (Exception var3) {
            out.log(Level.INFO, "Error in areIntegratedProductsUsingHttps " + var3.getMessage());
            return false;
         }

         isIntegratedProductsUsingHttps = true;
         return isIntegratedProductsUsingHttps;
      }
   }

   public static void discoverLocalProducts() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSProductDiscovery", "IS_AVAILABLE"), false, 0);
         Iterator rows = DBUtil.getRows("ADSProductDiscovery", criteria);

         while (rows != null && rows.hasNext()) {
            Row row = (Row)rows.next();
            Long productId = (Long)row.get("PRODUCT_ID");

            try {
               if (!CommonUtil.isProductIntegrated(productId) && !CommonUtil.isSameProduct(productId)) {
                  String productGuid = (String)DBUtil.getColumnValue(
                     "ADSProductInfos", "GUID", new Criteria(Column.getColumn("ADSProductInfos", "PRODUCT_ID"), productId, 0)
                  );
                  String installLocation = RegistryUtil.getInstalledLocation(productGuid);
                  if (installLocation != null) {
                     String confLocation = installLocation.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
                     HashMap<String, String> columnDetails = new HashMap<>();
                     columnDetails.put("PORT", StartupUtil.getProductDetails("PORT", confLocation));
                     columnDetails.put("PROTOCOL", StartupUtil.getProductDetails("PROTOCOL", confLocation));
                     columnDetails.put("IS_AVAILABLE", "true");
                     DBUtil.updateColumns(
                        "ADSProductDiscovery", new Criteria(Column.getColumn("ADSProductDiscovery", "PRODUCT_ID"), productId, 0), columnDetails
                     );
                  }
               }
            } catch (Exception var8) {
               out.log(Level.SEVERE, "Problem in updating discovery details for " + CommonUtil.getProductName(productId));
            }
         }
      } catch (Exception var9) {
         out.log(Level.SEVERE, "Exception in discoverLocalProducts() ", (Throwable)var9);
      }
   }
}
