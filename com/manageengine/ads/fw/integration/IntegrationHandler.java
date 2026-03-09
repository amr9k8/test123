package com.manageengine.ads.fw.integration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.appspane.AppsPaneProvider;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.dbsync.DBSyncLogHandler;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.onpremise.delegation.CentralisedTechnicianHandler;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.ssl.HostVerifier;
import com.manageengine.ads.fw.ssl.TrustStoreUtil;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.IntegrationUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.fw.version.VersionManager;
import com.manageengine.ads.startup.util.ServerHandler;
import java.io.File;
import java.io.FileNotFoundException;
import java.net.ConnectException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.URLConnection;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLHandshakeException;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IntegrationHandler implements IntegrationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void updateProductStatus(Long productId, Boolean isEnabled) {
      try {
         Criteria cri = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSProducts", cri);
         Row row = dO.getRow("ADSProducts");
         row.set("IS_ENABLED", isEnabled);
         dO.updateRow(row);
         CommonUtil.getPersistence().update(dO);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static JSONArray synchronizeNow(HttpServletRequest request) throws Exception {
      return synchronize(I18N.getInstance().getBundle(request));
   }

   public static JSONArray synchronize(ADSResourceBundle rb) throws Exception {
      JSONArray synchronizedProducts = new JSONArray();
      DBSynchronizer synchronizer = new DBSynchronizer();
      JSONArray adsSyncStatus = synchronizer.synchronize(true);
      boolean syncStatus = true;
      if (adsSyncStatus != null) {
         for (int i = 0; i < adsSyncStatus.length(); i++) {
            JSONObject productStatus = adsSyncStatus.getJSONObject(i);
            if (productStatus.optString("FETCH_STATUS").equalsIgnoreCase("failure") || productStatus.optString("EXEC_STATUS").equalsIgnoreCase("failure")) {
               syncStatus = false;
            }
         }
      }

      JSONObject adsProduct = new JSONObject();
      adsProduct.put("PRODUCT_NAME", CommonUtil.getProductName());
      adsProduct.put("STATUS", syncStatus);
      synchronizedProducts.put(adsProduct);
      if (rb == null) {
         rb = I18N.getInstance().getBundle();
      }

      Persistence p = CommonUtil.getPersistence();
      List tablesList = new ArrayList();
      tablesList.add("ADSDBSyncSubscription");
      tablesList.add("ADSProducts");
      tablesList.add("ADSProductDetails");
      DataObject dataObject = p.get(tablesList, new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), CommonUtil.getProductId(), 1));
      Iterator iterator = dataObject.getRows("ADSDBSyncSubscription");
      RestAPI restApi = new RestAPI();

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         Long productId = (Long)row.get("PRODUCT_ID");
         Properties properties = new Properties();
         JSONObject products = new JSONObject();

         try {
            Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
            DataObject dO = CommonUtil.getPersistence().get("ADSProducts", c);
            Row r = dO.getFirstRow("ADSProducts");
            products.put("PRODUCT_NAME", rb.getString((String)r.get("DISPLAY_NAME")));
            restApi.execute(productId, "SYNC_NOW", properties);
            String responseText = restApi.getResponseText();
            syncStatus = false;
            if (responseText != null) {
               syncStatus = true;
               JSONArray syncStatusArray = new JSONArray(responseText);

               for (int ix = 0; ix < syncStatusArray.length(); ix++) {
                  JSONObject productStatus = syncStatusArray.getJSONObject(ix);
                  if (productStatus.optString("FETCH_STATUS").equalsIgnoreCase("failure") || productStatus.optString("EXEC_STATUS").equalsIgnoreCase("failure")
                     )
                   {
                     syncStatus = false;
                  }
               }
            }

            products.put("STATUS", syncStatus);
            postUpdateProductDetails(productId);
         } catch (Exception var22) {
            var22.printStackTrace();
            if (CommonUtil.isProductActivated(productId)) {
               products.put("EXCEPTION", IntegrationErrorHandler.getStatusMessage(var22.getMessage(), rb));
            }
         }

         synchronizedProducts.put(products);
      }

      return synchronizedProducts;
   }

   private static void postUpdateProductDetails(Long productID) throws Exception {
      if (RestAPIUtil.checkApiExists(productID, "GET_POST_INTEGRATION_PRODUCT_DETAILS")) {
         JSONObject response = null;

         try {
            Properties params = new Properties();
            RestAPI api = new RestAPI();
            api.execute(productID, "GET_POST_INTEGRATION_PRODUCT_DETAILS", params);
            response = api.getResponseJSON();
         } catch (Exception var6) {
            logger.log(Level.INFO, " ", var6.getMessage());
         }

         try {
            if (response != null && response.has("GUID") && !response.get("GUID").equals("")) {
               Criteria cri = new Criteria(Column.getColumn("ADSProductInfos", "PRODUCT_ID"), productID, 0);
               DataObject dO = CommonUtil.getPersistence().get("ADSProductInfos", cri);
               if (!dO.isEmpty()) {
                  Row row = dO.getFirstRow("ADSProductInfos");
                  row.set("GUID", response.get("GUID"));
                  dO.updateRow(row);
                  CommonUtil.getPersistence().update(dO);
               }
            }
         } catch (Exception var5) {
            logger.log(Level.INFO, "Exception in postUpdateProductDetails" + var5.getMessage());
         }
      }
   }

   public static void updateProductSettings(HttpServletRequest request, Properties settings) throws Exception {
      try {
         Long productId = CommonUtil.getProductId(settings.getProperty("PRODUCT_NAME"));
         String host = settings.getProperty("HOST");
         String port = settings.getProperty("PORT");
         String protocol = settings.getProperty("PROTOCOL");
         String context = settings.getProperty("CONTEXT", "");
         String userName = settings.getProperty("USERNAME");
         String password = settings.getProperty("PASSWORD");
         String updateType = settings.getProperty("UPDATE_TYPE", "add");
         String localHostName = InetAddress.getLocalHost().getHostName();
         String localHostCN = InetAddress.getLocalHost().getCanonicalHostName();
         boolean isRemotelyHosted = !InetAddress.getByName(host).getCanonicalHostName().equalsIgnoreCase(localHostCN);
         Properties params = new Properties();
         Properties credential = new Properties();
         params.put("INTEGRATED_PRODUCT_NAME", INTEGRATED_PRODUCT_NAME);
         params.put("PROTOCOL", request.getScheme());
         params.put("HOST", localHostName);
         params.put("PORT", request.getServerPort());
         params.put("CONTEXT", request.getContextPath());
         params.put("UPDATE_TYPE", updateType);
         if (userName != null && password != null) {
            params.put("USERNAME", userName);
            params.put("PASSWORD", URLEncoder.encode(password, "UTF-8"));
            credential.put("USERNAME", userName);
            credential.put("PASSWORD", URLEncoder.encode(password, "UTF-8"));
         }

         params.put("EVENT_INDEX", DBSyncLogHandler.getLatestIndex());
         params.put("SEQUENCE_ID", ProductUniqueSeqGenerator.getCurrentSeqNumber());
         if (CommonUtil.isParentProduct()) {
            params.put("PRODUCT_ACTIVATION_DETAILS", ProductActivationHandler.getProductActivationDetail());
         }

         StringBuilder apiUrl = CommonUtil.constructURL(protocol, host, Integer.parseInt(port), context, "/servlet/UpdateProductDetails");
         if (!"remove".equalsIgnoreCase(updateType)) {
            executeUpdateProductAPI(productId, apiUrl, params);
            DBSyncModulesContainer.storeSubscriptionDetails(productId.toString(), "0");
            DBSyncModulesContainer.publishExistingData(productId);
            if (protocol.equalsIgnoreCase("HTTPS")) {
               TrustStoreUtil.trustProductURL(CommonUtil.constructURL(protocol, host, Integer.parseInt(port), context).toString());
            }

            JSONObject productSettings = JSONUtil.getJSONObject(settings);
            productSettings.put("IS_REMOTELY_HOSTED", String.valueOf(isRemotelyHosted));
            productSettings.put("PRODUCT_ID", productId.toString());
            productSettings.put("INTEGRATED_PRODUCT_NAME", INTEGRATED_PRODUCT_NAME);
            productSettings.put("IS_ENABLED", "true");
            if (productSettings.has("PASSWORD")) {
               productSettings.remove("PASSWORD");
            }

            String url = CommonUtil.constructURL(productSettings).toString();
            JSONObject versionDetails = VersionManager.getProductVersion(productId, new StringBuilder(url), credential);
            if (versionDetails != null && versionDetails.has("PRODUCT_SEQ_NO")) {
               productSettings.put("SEQUENCE_ID", versionDetails.optString("PRODUCT_SEQ_NO", null));
            } else {
               logger.log(Level.INFO, "Product seqNumber Not found  : " + versionDetails);
            }

            JumpToHandler.updateSettings(productSettings);
            IntegrationUtil.resetProductsDetailsCache();
            DBSynchronizer db = new DBSynchronizer();
            db.synchronize(true);
         } else {
            executeUpdateProductAPI(productId, apiUrl, params);
            DBSyncModulesContainer.storeSubscriptionDetails(productId.toString(), "0");
            DBSyncModulesContainer.storeDistributionDetails(productId, "0");
            JumpToHandler.removeSettings(productId);
            IntegrationUtil.resetProductsDetailsCache();
         }
      } catch (Exception var20) {
         throw new Exception(var20.getMessage());
      }
   }

   private static void executeUpdateProductAPI(Long productId, StringBuilder apiUrl, Properties params) throws Exception {
      RestAPI api = new RestAPI();
      Long apiId = RestAPIUtil.getAPIId(productId, "UPDATE_PRODUCT_DETAILS");
      api.execute(apiId, apiUrl, params);
      String responseText = api.getResponseText();
      if (!responseText.equalsIgnoreCase("success")) {
         if (!responseText.equalsIgnoreCase("failed")) {
            JSONObject responseTextException = ADSErrorHandler.getErrorObject(responseText);
            if (responseTextException != null) {
               throw new Exception(responseTextException.toString());
            } else {
               throw new Exception(new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.message.unknown").toString());
            }
         } else {
            throw new Exception(new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.message.failed_integrate").toString());
         }
      }
   }

   public static JSONObject getProductsPromotionalDetails(ADSResourceBundle rb, Long productId) {
      JSONObject promotionalDetails = new JSONObject();
      JSONArray promoMenus = new JSONArray();
      List tablesList = new ArrayList();
      tablesList.add("ADSProductPromotions");
      tablesList.add("ADSProductPromotionLinks");

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductPromotions", "PRODUCT_ID"), productId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get(tablesList, c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSProductPromotions");
            promotionalDetails.put("DESCRIPTION", r.get("DESCRIPTION"));
            promotionalDetails.put("DOWNLOAD_NOW", rb.getString(CommonUtil.getDownloadUrl(productId)));
            promotionalDetails.put("SERVICE_PACK", rb.getString(CommonUtil.getServicePackUrl(productId)));
            promotionalDetails.put("LEARN_MORE", rb.getString((String)r.get("LEARN_MORE_LINK")));
            Criteria linkCriteria = new Criteria(Column.getColumn("ADSProductPromotionLinks", "PROMOTION_ID"), r.get("PROMOTION_ID"), 0);
            Iterator iterator = dataobject.getRows("ADSProductPromotionLinks", linkCriteria);

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               JSONObject promoMenuDetails = new JSONObject();
               promoMenuDetails.put("NAME", row.get("DISPLAY_NAME"));
               promoMenuDetails.put("URL", rb.getString((String)row.get("URL")));
               promoMenus.put(promoMenuDetails);
            }

            promotionalDetails.put("PROMO_MENUS", promoMenus);
         }

         return promotionalDetails;
      } catch (Exception var12) {
         var12.printStackTrace();
         return null;
      }
   }

   public static boolean syncProductSettings(Properties params, JSONObject settings) {
      try {
         settings.put("API_URL", "/servlet/UpdateProductDetails");
         settings.put("INTEGRATED_PRODUCT_NAME", INTEGRATED_PRODUCT_NAME);
         StringBuilder apiUrl = CommonUtil.constructURL(settings);
         params.put(
            "HOST",
            HostVerifier.getValidHostName(
               (String)params.get("PROTOCOL"), (String)params.get("HOST"), (Integer)params.get("PORT"), (String)params.get("CONTEXT")
            )
         );
         System.setProperty("java.net.preferIPv4Stack", "true");
         HashSet<String> hostNames = new HashSet<>();

         for (InetAddress hostAddress : InetAddress.getAllByName((String)params.get("HOST"))) {
            if (!(hostAddress instanceof Inet6Address)) {
               hostNames.add(hostAddress.getHostName());
               hostNames.add(hostAddress.getCanonicalHostName());
               hostNames.add(hostAddress.getHostAddress());
            }
         }

         params.put("HOST_NAMES", hostNames);
         if (CommonUtil.isParentProduct()) {
            params.put("PRODUCT_ACTIVATION_DETAILS", ProductActivationHandler.getProductActivationDetail());
         }

         Long apiId = RestAPIUtil.getAPIId(settings.getLong("PRODUCT_ID"), "UPDATE_PRODUCT_DETAILS");
         RestAPI api = new RestAPI(settings.getLong("PRODUCT_ID"));
         api.execute(apiId, apiUrl, params);
         if (!api.getResponseText().equalsIgnoreCase("Success")) {
            String failureMsg = new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.message.failed_integrate").toString();
            throw new Exception(failureMsg);
         } else {
            settings.put("IS_INTEGRATED", "true");
            JSONObject versionDetails = VersionManager.getProductVersion(settings.getLong("PRODUCT_ID"));
            if (versionDetails != null && versionDetails.has("PRODUCT_SEQ_NO")) {
               settings.put("SEQUENCE_ID", versionDetails.optString("PRODUCT_SEQ_NO", null));
            } else {
               logger.log(Level.INFO, "Product seqNumber Not found  : " + versionDetails);
            }

            JumpToHandler.updateSettings(settings);
            return true;
         }
      } catch (Exception var8) {
         var8.printStackTrace();
         return false;
      }
   }

   public static boolean testConnection(JSONObject integrationSettings) throws Exception {
      StringBuilder url = null;
      boolean isVersionCompatible = false;

      try {
         url = CommonUtil.constructURL(integrationSettings);
         URLConnection connection = ADSURLConnection.openADSURLConnection(url.toString());
         if (connection == null) {
            return false;
         }

         connection.connect();
      } catch (SSLHandshakeException var5) {
         logger.log(Level.INFO, "SSL Exception Occurs: " + var5);
         throw new Exception(IntegrationErrorHandler.getErrorObject("00000050").toString());
      } catch (MalformedURLException var6) {
         throw new Exception(IntegrationErrorHandler.getErrorObject("00000040").toString());
      } catch (FileNotFoundException var7) {
         throw new Exception(IntegrationErrorHandler.getErrorObject("00000030").toString());
      } catch (ConnectException var8) {
         throw new Exception(IntegrationErrorHandler.getErrorObject("00000010").toString());
      } catch (UnknownHostException var9) {
         throw new Exception(IntegrationErrorHandler.getErrorObject("00000020").toString());
      } catch (Exception var10) {
         if (var10.getMessage() != null && var10.getMessage().contains("HTTPS hostname wrong")) {
            var10.printStackTrace();
            throw new Exception(IntegrationErrorHandler.getErrorObject("00000050").toString());
         }

         throw new Exception(IntegrationErrorHandler.getErrorObject("00000010").toString());
      }

      try {
         return VersionManager.isVersionCompatible(integrationSettings.getLong("PRODUCT_ID"));
      } catch (Exception var4) {
         throw var4;
      }
   }

   public static JSONArray getLocallyHostedOtherProducts() {
      JSONArray products = new JSONArray();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), CommonUtil.getProductId(CommonUtil.getProductName()), 1);
         Criteria c1 = new Criteria(Column.getColumn("ADSProductDetails", "IS_REMOTELY_HOSTED"), false, 0);
         c1 = c1.or(Column.getColumn("ADSProductDetails", "IS_REMOTELY_HOSTED"), null, 0);
         c = c.and(c1);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSProductDetails", c);
         Iterator iterator = dataobject.getRows("ADSProductDetails");

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            JSONObject product = new JSONObject();
            product.put("HOST", r.get("HOST"));
            product.put("PORT", r.get("PORT"));
            product.put("PROTOCOL", r.get("PROTOCOL"));
            if (r.get("CONTEXT") == null) {
               product.put("CONTEXT", "");
            } else {
               product.put("CONTEXT", r.get("CONTEXT"));
            }

            product.put("PRODUCT_ID", r.get("PRODUCT_ID"));
            product.put("IS_REMOTELY_HOSTED", r.get("IS_REMOTELY_HOSTED"));
            product.put("IS_INTEGRATED", r.get("IS_INTEGRATED"));
            products.put(product);
         }

         return products;
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }
   }

   public static void updateProductHost(String hostName) {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("ADSProductDetails");
         updateQuery.setUpdateColumn("HOST", hostName);
         CommonUtil.getPersistenceLite().update(updateQuery);
      } catch (Exception var2) {
         logger.log(Level.INFO, " Exception while updating productHost :: ", (Throwable)var2);
      }
   }

   public static void verifyProductsHostdetails(String localHostName) throws Exception {
      DataObject dataObject = CommonUtil.getPersistence().get("ADSProductDetails", (Criteria)null);
      Iterator<?> iterator = dataObject.getRows("ADSProductDetails");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         String host = (String)row.get("HOST");
         if (host.equalsIgnoreCase("localhost")) {
            String protocol = (String)row.get("PROTOCOL");
            row.set("HOST", HostVerifier.getValidHostName(protocol, localHostName, (Integer)row.get("PORT"), (String)row.get("CONTEXT")));
            dataObject.updateRow(row);
         }
      }

      CommonUtil.getPersistence().update(dataObject);
   }

   public static void removeCustomProduct(JSONObject params) throws Exception {
      String productId = params.optString("PRODUCT_ID");
      Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 0);
      c = c.and(new Criteria(Column.getColumn("ADSProducts", "IS_CUSTOM_APP"), true, 0));
      DataObject dataObject = CommonUtil.getPersistence().get("ADSProducts", c);
      if (!dataObject.isEmpty()) {
         Row row = dataObject.getFirstRow("ADSProducts");
         String iconStyle = (String)row.get("ICON_STYLE");
         if (!StrUtil.isEmpty(iconStyle) && !iconStyle.equalsIgnoreCase("myapp")) {
            removeCustomLogo(iconStyle);
         }

         dataObject.deleteRow(row);
         CommonUtil.getPersistence().update(dataObject);
      }
   }

   public static String getCustomIconPath() {
      String path = CommonUtil.getProductParamValue("CUSTOM_LOGO_LOCATION");
      if (path == null) {
         path = "webapps" + CommonUtil.getProductParamValue("PRODUCT_DEFAULT_DOCBASE_VALUE", File.separator + "ads");
      } else {
         path = path.replaceAll("/", File.separator);
      }

      return path;
   }

   public static JSONObject saveCustomProduct(JSONObject requestParams, JSONObject fileJson) throws Exception {
      JSONObject statusObj = new JSONObject();
      JSONObject productSettings = new JSONObject();
      JSONObject productDetails = new JSONObject();

      try {
         String logonParams = requestParams.optString("CUSTOMAPPPARAMS");
         String displayName = requestParams.optString("DISPLAY_NAME").trim();
         String productName = requestParams.optString("PRODUCT_NAME").trim();
         JSONObject jsonParam = new JSONObject(logonParams);
         jsonParam.put("PRODUCT_NAME", productName);
         jsonParam.put("DISPLAY_NAME", displayName);
         String type = jsonParam.optString("UPDATE_TYPE", "");
         if (type.equalsIgnoreCase("remove")) {
            removeCustomProduct(jsonParam);
            statusObj.put("sSTATUS", "ads.admin.integration_settings.message.remove_success");
         } else {
            validateCustomProductDetails(jsonParam);
            String host = jsonParam.optString("HOST");
            String protocol = jsonParam.optString("PROTOCOL");
            String port = jsonParam.optString("PORT");
            String logoPath = saveCustomLogo(fileJson);
            logoPath = !StrUtil.isEmpty(logoPath) ? logoPath : "myapp";
            if (logoPath.length() >= MAX_LOGO_LENGTH) {
               removeCustomLogo(logoPath);
               throw new Exception("ads.admin.integration_settings.logo_name_exceed");
            }

            productSettings.put("PROTOCOL", protocol);
            productSettings.put("HOST", host);
            productSettings.put("PORT", port);
            productDetails.put("PRODUCT_NAME", productName);
            productDetails.put("TAG_NAME", productName);
            productDetails.put("DISPLAY_NAME", displayName);
            productDetails.put("ICON_STYLE", logoPath);
            productDetails.put("ICON_DISPLAY_NAME", displayName);
            productDetails.put("COMPONENT_NAME", displayName);
            if (jsonParam.has("PRODUCT_ID")) {
               String productId = jsonParam.optString("PRODUCT_ID");
               boolean isProductExist = CommonUtil.isRowExist(
                  "ADSProducts", new String[]{"PRODUCT_ID", "PRODUCT_ID"}, new JSONObject().put("PRODUCT_ID", productId).put("IS_CUSTOM_APP", true)
               );
               if (!isProductExist) {
                  type = "save";
               } else {
                  productDetails.put("PRODUCT_ID", productId);
                  productSettings.put("PRODUCT_ID", productId);
               }
            }

            if (type.equalsIgnoreCase("save")) {
               Long highestPriority = DBUtil.getMaxValue("ADSProducts", "PRIORITY_ID", null);
               productDetails.put("PRIORITY_ID", highestPriority + 1L);
               productDetails.put("IS_PRIMARY_PRODUCT", false);
               productDetails.put("IS_CUSTOM_APP", true);
               productSettings.put("IS_INTEGRATED", true);
               productSettings.put("SEQUENCE_ID", ProductUniqueSeqGenerator.generateUniqueIdentifier());
               productSettings.put("IS_REMOTELY_HOSTED", !CommonUtil.isSameHost(host));
               productSettings.put("INTEGRATED_PRODUCT_NAME", CommonUtil.getProductName());
            }

            JumpToHandler.updateCustomProducts(productDetails);
            if (type.equalsIgnoreCase("save")) {
               productSettings.put("PRODUCT_ID", productDetails.getLong("PRODUCT_ID"));
               JumpToHandler.updateSettings(productSettings);
               AppsPaneProvider appsPaneImpl = ADSObjectBuilder.getInstance().getAppsPaneProvider();
               appsPaneImpl.addAppspanePriority(productDetails.getLong("PRODUCT_ID"));
               statusObj.put("sSTATUS", "ads.admin.integration_settings.message.custom_add_success");
            } else {
               JumpToHandler.updateSettings(productSettings);
               statusObj.put("sSTATUS", "ads.admin.integration_settings.message.custom_update_success");
            }
         }
      } catch (Exception var17) {
         Exception e = var17;
         var17.printStackTrace();

         try {
            statusObj.put("eSTATUS", e.getMessage());
         } catch (JSONException var16) {
            var16.printStackTrace();
         }
      }

      return statusObj;
   }

   public static String saveCustomLogo(JSONObject fileJson) throws JSONException {
      String logoPath = "";
      if (fileJson != null && fileJson.length() > 1) {
         String logoImageName = fileJson.has("FILE_NAME") ? (String)fileJson.get("FILE_NAME") : null;
         boolean isValidFileExtension = FileUtil.validateImageFileExtension(logoImageName, 5000L);
         String path = getCustomIconPath();
         String dir = System.getProperty("server.home") + File.separator + path + File.separator + "images/custom_logos/";
         String newFileName = logoImageName;
         if (!StrUtil.isEmpty(logoImageName) && isValidFileExtension) {
            try {
               String baseName = FilenameUtils.removeExtension(logoImageName);
               String extension = FilenameUtils.getExtension(logoImageName);
               newFileName = baseName + "_" + System.currentTimeMillis() + "." + extension;
               com.manageengine.ads.fw.onpremise.util.FileUtil.storeFile((File)fileJson.opt("FILE"), newFileName, dir);
            } catch (Exception var9) {
               var9.printStackTrace();
            }

            logoPath = File.separator + "images/custom_logos/" + newFileName;
         }
      }

      return logoPath;
   }

   public static void removeCustomLogo(String logoPath) {
      String path = getCustomIconPath();
      String logo = System.getProperty("server.home") + File.separator + path + File.separator + logoPath;
      File logoImage = new File(logo);
      if (logoImage.exists()) {
         logoImage.delete();
      }
   }

   public static void validateCustomProductDetails(JSONObject jsonParam) throws Exception {
      try {
         String productName = jsonParam.optString("PRODUCT_NAME");
         String displayName = jsonParam.optString("DISPLAY_NAME");
         String host = jsonParam.optString("HOST");
         String protocol = jsonParam.optString("PROTOCOL");
         String port = jsonParam.optString("PORT");
         String productId = jsonParam.optString("PRODUCT_ID", null);
         if (!StrUtil.isEmpty(productName) && !StrUtil.isEmpty(displayName)) {
            if (CommonUtil.isSameHost(host) && ("localhost".equalsIgnoreCase(host) || host.equals(InetAddress.getLoopbackAddress().getHostAddress()))) {
               host = InetAddress.getLocalHost().getHostName();
               jsonParam.put("HOST", host);
            }

            try {
               JumpToHandler.testConnection(jsonParam, false);
            } catch (Exception var9) {
               JSONObject error = new JSONObject(var9.getMessage());
               throw new Exception(error.optString("STATUS_MESSAGE"));
            }

            Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), productName, 0, false);
            c = c.or(new Criteria(Column.getColumn("ADSProducts", "DISPLAY_NAME"), displayName, 0, false));
            if (productId != null) {
               c = c.and(new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), productId, 1));
            }

            DataObject adsProductsDobj = CommonUtil.getPersistence().get("ADSProducts", c);
            if (!adsProductsDobj.isEmpty()) {
               throw new Exception("ads.admin.integration_settings.duplicate_app_name_or_display_name");
            } else if (isCustomProductConfigurationExists(jsonParam)) {
               throw new Exception("ads.admin.integration_settings.custom_integ_already_exists");
            }
         } else {
            throw new Exception("ads.admin.integration_settings.custom_invalid_user_input");
         }
      } catch (JSONException var10) {
         throw new Exception("ads.admin.integration_settings.custom_integ_unexpected");
      }
   }

   public static boolean isCustomProductConfigurationExists(JSONObject productSettings) {
      try {
         String host = productSettings.optString("HOST");
         String protocol = productSettings.optString("PROTOCOL");
         String port = productSettings.optString("PORT");
         String productId = productSettings.optString("PRODUCT_ID", null);
         Criteria criteria = new Criteria(Column.getColumn("ADSProductDetails", "HOST"), host, 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSProductDetails", "PROTOCOL"), protocol, 0, false));
         criteria = criteria.and(new Criteria(Column.getColumn("ADSProductDetails", "PORT"), port, 0));
         if (productId != null) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productId, 1));
         }

         DataObject dataObject = CommonUtil.getPersistence().get("ADSProductDetails", criteria);
         if (!dataObject.isEmpty()) {
            return true;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return false;
   }

   public static JSONObject save(JSONObject productSettings) throws Exception {
      JSONObject statusObj = new JSONObject();
      String classNameParam = "INTEGRATION_SETTINGS_CHANGE_LISTENER_IMPL";
      Class<?> cc = new WhitelistedReflectionHandler()
         .forName(CommonUtil.getProductParamValue(classNameParam), "", IntegrationSettingsChangeListener.class.getName());
      IntegrationSettingsChangeListener integrationSettingsChangeListener = (IntegrationSettingsChangeListener)cc.newInstance();
      Long productId = productSettings.getLong("PRODUCT_ID");
      updateProductStatus(productId, true);
      if (preIntegrationSettings(productSettings) && integrationSettingsChangeListener.preUpdate(productSettings)) {
         String protocol = productSettings.optString("PROTOCOL", null);
         updateProductDetails(productSettings);
         if (protocol.equalsIgnoreCase("HTTPS")) {
            TrustStoreUtil.trustProductURL(CommonUtil.constructURL(productSettings).toString());
         }

         if (productSettings.has("USERNAME")) {
            productSettings.remove("USERNAME");
         }

         if (productSettings.has("PASSWORD")) {
            productSettings.remove("PASSWORD");
         }

         JumpToHandler.updateSettings(productSettings);
         IntegrationUtil.resetProductsDetailsCache();
         DBUtil.updateColumn("ADSProductDiscovery", new Criteria(Column.getColumn("ADSProductDiscovery", "PRODUCT_ID"), productId, 0), "IS_AVAILABLE", false);
         statusObj.put("sSTATUS", "ads.admin.integration_settings.message.success");
         integrationSettingsChangeListener.postUpdate(productSettings);
      }

      return statusObj;
   }

   public static JSONObject remove(JSONObject productSettings) throws Exception {
      JSONObject statusObj = new JSONObject();
      Long productId = productSettings.getLong("PRODUCT_ID");
      String classNameParam = "INTEGRATION_SETTINGS_CHANGE_LISTENER_IMPL";
      Class<?> cc = new WhitelistedReflectionHandler()
         .forName(CommonUtil.getProductParamValue(classNameParam), "", IntegrationSettingsChangeListener.class.getName());
      IntegrationSettingsChangeListener integrationSettingsChangeListener = (IntegrationSettingsChangeListener)cc.newInstance();
      updateProductStatus(productId, true);
      if (preIntegrationSettings(productSettings) && integrationSettingsChangeListener.preRemove(productSettings)) {
         try {
            updateProductDetails(productSettings);
         } catch (UnknownHostException var7) {
            logger.log(
               Level.INFO,
               "Unable to reach the host "
                  + productSettings.optString("HOST", "")
                  + " , So details of "
                  + CommonUtil.getProductDisplayName()
                  + " will not be completely removed from this component."
            );
         } catch (Exception var8) {
            if (!var8.getMessage().contains("Connection refused") && !var8.getMessage().contains("connect timed out")) {
               throw var8;
            }

            logger.log(
               Level.INFO,
               "Product ID - "
                  + productSettings.getLong("PRODUCT_ID")
                  + " is down , So details of "
                  + CommonUtil.getProductDisplayName()
                  + " will not be completely removed from this component.  Exception :"
                  + var8.getMessage()
            );
         }

         DBSyncModulesContainer.storeSubscriptionDetails(productId.toString(), "0");
         DBSyncModulesContainer.storeDistributionDetails(productId, "0");
         JumpToHandler.removeSettings(productId);
         statusObj.put("sSTATUS", "ads.admin.integration_settings.message.remove_success");
         if (FeatureUtil.isFeatureEnabled("CENTRALISED_TECHNICIAN_FEATURE")) {
            CentralisedTechnicianHandler.deleteCentralisedTechnicianDetails(productId);
         }

         IntegrationUtil.resetProductsDetailsCache();
         integrationSettingsChangeListener.postRemove(productSettings);
         if (DBUtil.getCount("ADSProductDetails", null) > 0L) {
            ProductAccessHostHandler.deleteProductHosts(productId);
            ProductAccessHostHandler.syncProductHostDetails();
         } else {
            ProductAccessHostHandler.deleteProductHosts(null);
            ProductAccessHostHandler.updateRealTimeProductHosts();
         }
      }

      return statusObj;
   }

   public static JSONObject enableDisable(Long productId, boolean isEnabled) throws Exception {
      JSONObject statusObj = new JSONObject();
      if (!isEnabled) {
         if (CommonUtil.isProductIntegrated(productId)) {
            throw new Exception("ads.admin.integration_settings.message.cannot_disable_integrated_product");
         }

         Criteria criteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), CommonUtil.getProductId(), 1);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSProducts", "IS_ENABLED"), "true", 0));
         JSONArray enabledProducts = JSONUtil.getTableDataAsJSON("ADSProducts", criteria);
         if (enabledProducts.length() <= 1) {
            throw new Exception("ads.admin.integration_settings.message.disable_fail");
         }
      }

      updateProductStatus(productId, isEnabled);
      statusObj.put("sSTATUS", "ads.admin.integration_settings.message.dashboard_" + (!isEnabled ? "hidden_success" : "visible_success"));
      return statusObj;
   }

   public static JSONArray getIntegrationSettings() {
      JSONObject integrationSettings = JumpToHandler.getProductSettingsWOPC();
      return JSONUtil.sortJSONArray(integrationSettings);
   }

   public static JSONObject getIntegratedProducts(JSONObject integratedProducts, ADSResourceBundle rb) throws Exception {
      JSONObject result = new JSONObject();
      JSONArray integratedProductsArray = JSONUtil.sortJSONArray(integratedProducts);

      for (int i = 0; i < integratedProductsArray.length(); i++) {
         JSONObject json = integratedProductsArray.getJSONObject(i);
         long productId = json.getLong("PRODUCT_ID");
         json.put("PROMOTIONAL_DETAILS", getProductsPromotionalDetails(rb, productId));
         json.put("IS_INTEG_PROMOTION", Boolean.valueOf(CommonUtil.getProductInfoDetails(productId, "IS_INTEG_PROMOTION")));
         String context = CommonUtil.getProductInfoDetails(productId, "DEFAULT_CONTEXT");
         context = context != null ? context : "";
         json.put("CONTEXT", context);
         JSONObject params = ADSObjectBuilder.getInstance().getProductDataProviderImpl().getIntegratedProductsAdditionalParams(productId);
         if (params != null) {
            json = JSONUtil.appendJSON(json, params);
         }

         Row row = DBUtil.getFirstRow("ADSProductDiscovery", new Criteria(Column.getColumn("ADSProductDiscovery", "PRODUCT_ID"), productId, 0));
         if (row != null && (Boolean)row.get("IS_AVAILABLE")) {
            json.put("IS_DISCOVERED_PRODUCT", row.get("IS_AVAILABLE"));
            json.put("PORT", row.get("PORT"));
            json.put("PROTOCOL", row.get("PROTOCOL"));
            if (HAHandler.isHAEnabled()) {
               JSONObject haSettings = HAHandler.getHASettings(CommonUtil.getProductName());
               if (haSettings.has("MASTER_SERVER_NAME")) {
                  String hostName = haSettings.optString("MASTER_SERVER_NAME");
                  json.put("HOST", hostName);
               }
            }
         }

         integratedProductsArray.put(i, json);
      }

      result.put("PRIMARY_PRODUCTS", integratedProductsArray);
      return result;
   }

   public static JSONObject getIntegratedProductStatus(JSONObject integratedProducts, ADSResourceBundle rb) throws Exception {
      JSONObject result = new JSONObject();
      JSONArray integratedProductsArray = JSONUtil.sortJSONArray(integratedProducts);
      String arrowClass = null;

      for (int i = 0; i < integratedProductsArray.length(); i++) {
         JSONObject json = integratedProductsArray.getJSONObject(i);
         if (json.has("IS_INTEGRATED")) {
            try {
               JumpToHandler.testConnection(json, false);
               arrowClass = "up";
            } catch (Exception var9) {
               arrowClass = "down";
            }

            json.put("SERVER_STATUS", arrowClass);
            json.put("TARGET", json.optString("TARGET", null));
            json.put("IS_SYNCHRONIZED", DBSynchronizer.taskCompleted);
         }

         String context = CommonUtil.getProductInfoDetails(json.getLong("PRODUCT_ID"), "DEFAULT_CONTEXT");
         context = context != null ? context : "";
         json.put("CONTEXT", context);
         json.put("PROMOTIONAL_DETAILS", getProductsPromotionalDetails(rb, json.getLong("PRODUCT_ID")));
         json.put("IS_INTEG_PROMOTION", Boolean.valueOf(CommonUtil.getProductInfoDetails(json.getLong("PRODUCT_ID"), "IS_INTEG_PROMOTION")));
         JSONObject params = ADSObjectBuilder.getInstance().getProductDataProviderImpl().getIntegratedProductsAdditionalParams(json.getLong("PRODUCT_ID"));
         if (params != null) {
            json = JSONUtil.appendJSON(json, params);
         }

         integratedProductsArray.put(i, json);
      }

      result.put("PRIMARY_PRODUCTS", integratedProductsArray);
      return result;
   }

   private static void updateProductDetails(JSONObject productSettings) throws Exception {
      try {
         Long productId = productSettings.getLong("PRODUCT_ID");
         String protocol = productSettings.optString("PROTOCOL", null);
         String host = productSettings.optString("HOST", null);
         int port = productSettings.getInt("PORT");
         String context = productSettings.optString("CONTEXT", null);
         String updateType = productSettings.getString("UPDATE_TYPE");
         String localHostName = InetAddress.getLocalHost().getHostName();
         String localHostCN = InetAddress.getLocalHost().getCanonicalHostName();
         boolean isRemotelyHosted = !InetAddress.getByName(host).getCanonicalHostName().equalsIgnoreCase(localHostCN);
         productSettings.put("IS_REMOTELY_HOSTED", isRemotelyHosted);
         if (protocol.equalsIgnoreCase("HTTPS")) {
            host = HostVerifier.getValidHostName(protocol, host, port, context);
            productSettings.put("HOST", host);
         }

         StringBuilder apiUrl = CommonUtil.constructURL(protocol, host, port, context, "/servlet/UpdateProductDetails");
         String integrationUrl = CommonUtil.getProductParamValue("PARENT_JUMPTO_URL");
         String productActivationUrl = CommonUtil.getProductParamValue("PARENT_ACTIVATION_URL");
         Properties params = new Properties();
         params.put("INTEGRATED_PRODUCT_NAME", CommonUtil.getProductName());
         params.put("PROTOCOL", productSettings.optString("REQUEST_SCHEME"));
         params.put("HOST", localHostName);
         params.put("SERVER_NAME", productSettings.optString("REQUEST_SERVER_NAME"));
         params.put("PORT", productSettings.optInt("REQUEST_PORT"));
         params.put("CONTEXT", productSettings.optString("REQUEST_CONTEXT"));
         params.put("UPDATE_TYPE", updateType);
         params.put("EVENT_INDEX", DBSyncLogHandler.getLatestIndex());
         params.put("PARENT_APP_SEQNO", ProductUniqueSeqGenerator.getCurrentSeqNumber());
         params.put("SEQUENCE_ID", ProductUniqueSeqGenerator.getCurrentSeqNumber());
         if (productSettings.has("ADDITIONAL_PARAMS")) {
            params.put("ADDITIONAL_PARAMS", productSettings.getJSONObject("ADDITIONAL_PARAMS"));
         }

         if (CommonUtil.isParentProduct()) {
            params.put("PRODUCT_ACTIVATION_DETAILS", ProductActivationHandler.getProductActivationDetail());
         }

         if (productSettings.has("USERNAME")) {
            String userName = productSettings.optString("USERNAME", null);
            String domainName = AuthUtil.getUserCredential() != null ? AuthUtil.getUserCredential().getDomainName() : null;
            String appDN = CommonUtil.getApplicationDomainName();
            JSONObject credentials = StrUtil.parseUserCredential(domainName, userName);
            if (!credentials.optString("domainName").equalsIgnoreCase(appDN)) {
               params.put("domainName", credentials.get("domainName"));
               params.put("isProductUser", false);
               params.put("USERNAME", credentials.get("loginName"));
            } else {
               params.put("USERNAME", credentials.get("loginName"));
               params.put("isProductUser", true);
            }
         }

         if (productSettings.has("PASSWORD")) {
            params.put("PASSWORD", productSettings.optString("PASSWORD", null));
         }

         params.put("PARENT_APP", CommonUtil.getProductName());
         if (integrationUrl != null) {
            params.put("PARENT_JUMPTO_URL", URLEncoder.encode(integrationUrl, "UTF-8"));
         }

         if (productActivationUrl != null) {
            params.put("PARENT_ACTIVATION_URL", URLEncoder.encode(productActivationUrl, "UTF-8"));
         }

         String bindAddress = ServerHandler.getWebServerAddress(null);
         if (bindAddress != null && bindAddress != "") {
            params.put("HOST", bindAddress);
         } else {
            params.put(
               "HOST",
               HostVerifier.getValidHostName(
                  (String)params.get("PROTOCOL"), (String)params.get("HOST"), (Integer)params.get("PORT"), (String)params.get("CONTEXT")
               )
            );
            System.setProperty("java.net.preferIPv4Stack", "true");
            HashSet<String> hostNames = new HashSet<>();

            for (InetAddress hostAddress : InetAddress.getAllByName((String)params.get("HOST"))) {
               if (!(hostAddress instanceof Inet6Address)) {
                  hostNames.add(hostAddress.getHostName());
                  hostNames.add(hostAddress.getCanonicalHostName());
                  hostNames.add(hostAddress.getHostAddress());
               }
            }

            hostNames.addAll(ProductAccessHostHandler.getAllHosts(productId));
            hostNames.add(productSettings.getString("REQUEST_SERVER_NAME"));
            params.put("HOST_NAMES", hostNames);
         }

         if (HAHandler.isHAEnabled(CommonUtil.getProductName())) {
            params.put("HOST", HAHandler.getVirtualHostName(CommonUtil.getProductName()));
         }

         params.put("method", "POST");
         RestAPI api = new RestAPI(productId);
         api.execute(apiUrl, params);
         String responseText = api.getResponseText();
         if (!responseText.equalsIgnoreCase("success")) {
            if (!responseText.equalsIgnoreCase("failed")) {
               JSONObject responseTextException = ADSErrorHandler.getErrorObject(responseText);
               if (responseTextException != null) {
                  throw new Exception(responseTextException.toString());
               } else {
                  throw new Exception(new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.message.unknown").toString());
               }
            } else {
               throw new Exception(new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.message.failed_integrate").toString());
            }
         } else {
            DBSyncModulesContainer.storeSubscriptionDetails(productId.toString(), "0");
            if (updateType == null || !updateType.equalsIgnoreCase("remove")) {
               DBSyncModulesContainer.publishExistingData(productId);
            }

            ADSAuthTokenHandler.removeAllTokens(productId, null);
         }
      } catch (UnknownHostException var20) {
         throw var20;
      } catch (Exception var21) {
         throw new Exception(var21.getMessage());
      }
   }

   private static boolean preIntegrationSettings(JSONObject productSettings) throws Exception {
      String host = productSettings.optString("HOST", null);
      Long productId = productSettings.optLong("PRODUCT_ID");
      String userName = productSettings.optString("USERNAME", null);
      String password = productSettings.optString("PASSWORD", null);
      if (password != null || "".equalsIgnoreCase(password)) {
         password = URLEncoder.encode(password, "UTF-8");
         productSettings.put("PASSWORD", password);
      }

      String operation = productSettings.getString("mTCall");
      if (CommonUtil.isSameHost(host) && ("localhost".equalsIgnoreCase(host) || host.equals(InetAddress.getLoopbackAddress().getHostAddress()))) {
         host = InetAddress.getLocalHost().getHostName();
      }

      try {
         if (!"remove".equalsIgnoreCase(operation) && JumpToHandler.testConnection(productSettings, false)) {
            if (userName != null && !userName.isEmpty() && password != null && !password.isEmpty()) {
               StringBuilder url = CommonUtil.constructURL(productSettings);
               Properties props = new Properties();
               props.put("USERNAME", productSettings.optString("USERNAME"));
               props.put("PASSWORD", productSettings.optString("PASSWORD"));
               JSONObject versionDetails = VersionManager.getProductVersion(productId, url, props, true);
               productSettings.put("VERSION_DETAILS", versionDetails);
               VersionManager.isVersionCompatible(productId, versionDetails);
               productSettings.put("SEQUENCE_ID", versionDetails.optString("PRODUCT_SEQ_NO", null));
               if (!IntegrationUtil.isIntegratedProduct(productSettings)) {
                  String failureMsg = new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.message.invalid_product_details").toString();
                  throw new Exception(failureMsg);
               } else if (isCustomProductConfigurationExists(productSettings)) {
                  String failureMsg = new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.integration_error_custom_app_present").toString();
                  throw new Exception(failureMsg);
               } else {
                  return true;
               }
            } else {
               String failureMsg = new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.message.authentication_required").toString();
               throw new Exception(failureMsg);
            }
         } else if ("remove".equalsIgnoreCase(operation)) {
            boolean isComponentRunning = false;

            try {
               isComponentRunning = JumpToHandler.testConnection(productSettings, true, true);
            } catch (Exception var10) {
               logger.log(Level.INFO, "", (Throwable)var10);
            }

            if (!isComponentRunning || userName != null && !userName.isEmpty() && password != null && !password.isEmpty()) {
               if (!IntegrationUtil.validateProductSettings(productSettings)) {
                  String failureMsg = new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.message.wrong_component").toString();
                  throw new Exception(failureMsg);
               } else {
                  return true;
               }
            } else {
               String failureMsg = new JSONObject().put("STATUS_MESSAGE", "ads.admin.integration_settings.message.authentication_required").toString();
               throw new Exception(failureMsg);
            }
         } else {
            return false;
         }
      } catch (Exception var11) {
         throw new Exception(var11.getMessage());
      }
   }

   static JSONArray getDiscoveredProductDetails() {
      JSONArray availableProducts = new JSONArray();

      try {
         Iterator it = DBUtil.getRows("ADSProductDiscovery", new Criteria(new Column("ADSProductDiscovery", "IS_AVAILABLE"), true, 0));

         while (it != null && it.hasNext()) {
            Row row = (Row)it.next();
            Long productID = (Long)row.get("PRODUCT_ID");
            Criteria c = new Criteria(new Column("ADSProductDiscoveryUserNotificationDetails", "USER_ID"), UserHandler.getUserId(), 0);
            c = c.and(new Criteria(new Column("ADSProductDiscoveryUserNotificationDetails", "PRODUCT_ID"), productID, 0));
            Object showNotifierObject = DBUtil.getColumnValue("ADSProductDiscoveryUserNotificationDetails", "SHOW_NOTIFIER", c);
            boolean showNotifier = showNotifierObject == null || (Boolean)showNotifierObject;
            if (showNotifier) {
               JSONObject currentProduct = new JSONObject();
               currentProduct.put("PRODUCT_ID", productID);
               currentProduct.put("DISPLAY_NAME", CommonUtil.getProductDisplayName(productID));
               currentProduct.put("ICON_STYLE", CommonUtil.getProductIconStyle(productID));
               availableProducts.put(currentProduct);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception occurred in getDiscoveredProductDetails() ", (Throwable)var8);
      }

      return availableProducts;
   }

   public static boolean setUserSpecificNotifierDetails(Long userID, long productID, boolean showNotifier) {
      JSONObject tableDetails = new JSONObject();
      tableDetails.put("USER_ID", userID);
      tableDetails.put("SHOW_NOTIFIER", showNotifier);
      tableDetails.put("PRODUCT_ID", productID);
      return DBUtil.addRow("ADSProductDiscoveryUserNotificationDetails", tableDetails);
   }
}
