package com.manageengine.ads.fw.reverseproxy;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.iprestriction.IPRestrictionHandler;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReverseProxyHandler implements ReverseProxyConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static Set<String> reverseProxyTagSet = new HashSet<>();
   public static Boolean isIntegratedProductsConfiguredHttps = null;
   public static Map<String, String> rpClientIPMap = new HashMap<>();

   public static JSONObject saveConfig(JSONObject config) throws Exception {
      JSONObject result = new JSONObject();

      try {
         JSONObject validationResult = validateConfig(config);
         if (!validationResult.optString("STATUS").equalsIgnoreCase("SUCCESS")) {
            if (config.has("CONFIG_ID")) {
               startServer(config.optString("CONFIG_ID", null), true);
            }

            return validationResult;
         }

         if (config.has("CONFIG_ID")) {
            Criteria deleteCriteria = new Criteria(Column.getColumn("ADSReverseProxyConfig", "CONFIG_ID"), config.optString("CONFIG_ID", null), 0);
            CommonUtil.getPersistence().delete(deleteCriteria);
         }

         DataObject dataObject = new WritableDataObject();
         Row configRow = new Row("ADSReverseProxyConfig");

         for (String column : configRow.getColumns()) {
            if (config.has(column)) {
               configRow.set(column, MetaDataUtil.convert(config.optString(column, null), configRow.getColumnType(column)));
            }
         }

         dataObject.addRow(configRow);
         JSONArray productConfigArray = config.getJSONArray("PRODUCT_CONFIG");

         for (int i = 0; i < productConfigArray.length(); i++) {
            JSONObject productConfig = productConfigArray.getJSONObject(i);
            Row productConfigRow = new Row("ADSReverseProxyConfigVsProduct");

            for (String columnx : productConfigRow.getColumns()) {
               if (productConfig.has(columnx)) {
                  productConfigRow.set(columnx, MetaDataUtil.convert(productConfig.optString(columnx, null), productConfigRow.getColumnType(columnx)));
               }
            }

            productConfigRow.set("CONFIG_ID", configRow.get("CONFIG_ID"));
            dataObject.addRow(productConfigRow);
         }

         CommonUtil.getPersistence().update(dataObject);
         enableRemoteIPValve();
         result.put("STATUS", "SUCCESS");
         result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.saved_successfully");
      } catch (Exception var12) {
         result.put("STATUS", "ERROR");
         result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.save_error");
      }

      return result;
   }

   public static Long getPortBasedConfigId(Long productId) {
      Long configId = null;

      try {
         Criteria c1 = new Criteria(Column.getColumn("ADSReverseProxyConfigVsProduct", "PRODUCT_ID"), productId, 0);
         Criteria c2 = new Criteria(Column.getColumn("ADSReverseProxyConfigVsProduct", "CONFIG_ID"), getContextBasedConfigId(), 1);
         Criteria c = c1.and(c2);
         Row row = DBUtil.getFirstRow("ADSReverseProxyConfigVsProduct", c);
         configId = (Long)row.get("CONFIG_ID");
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in getPortBasedConfigId ", (Throwable)var6);
      }

      return configId;
   }

   public static Long getContextBasedConfigId() {
      Long configId = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSReverseProxyConfig", "IS_CONTEXT_BASED"), true, 0);
         Row row = DBUtil.getFirstRow("ADSReverseProxyConfig", c);
         configId = (Long)row.get("CONFIG_ID");
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in getContextBaseConfigId ", (Throwable)var3);
      }

      return configId;
   }

   public static void removeReverseProxyTags(String accessProductName, String reverseProxyTag) {
      Iterator<String> tagIterator = getReverseProxyTagSet().iterator();

      while (tagIterator.hasNext()) {
         if (tagIterator.next().matches("(.*)_" + accessProductName + "_" + reverseProxyTag)) {
            tagIterator.remove();
         }
      }
   }

   public static String getReverseProxyProtocol(Long configId) {
      String protocol = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSReverseProxyConfig", "CONFIG_ID"), configId, 0);
         Row row = DBUtil.getFirstRow("ADSReverseProxyConfig", c);
         protocol = (String)row.get("PROTOCOL");
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getReverseProxyProtocol ", (Throwable)var4);
      }

      return protocol;
   }

   public static void resetIntegratedProductsConfigured() {
      isIntegratedProductsConfiguredHttps = null;
   }

   public static boolean areIntegratedProductsConfiguredHttps() {
      if (isIntegratedProductsConfiguredHttps != null) {
         return isIntegratedProductsConfiguredHttps;
      } else {
         try {
            Criteria c = new Criteria(Column.getColumn("ADSReverseProxyConfig", "PROTOCOL"), "http", 0, false);
            c = c.and(new Criteria(Column.getColumn("ADSReverseProxyConfig", "IS_ENABLED"), true, 0));
            Iterator iterator = DBUtil.getRows("ADSReverseProxyConfig", c);
            if (iterator != null) {
               isIntegratedProductsConfiguredHttps = false;
               return isIntegratedProductsConfiguredHttps;
            }
         } catch (Exception var2) {
            logger.log(Level.INFO, "Exception in areIntegratedProductsConfiguredHttps ", (Throwable)var2);
            return false;
         }

         isIntegratedProductsConfiguredHttps = true;
         return isIntegratedProductsConfiguredHttps;
      }
   }

   public static Integer getReverseProxyPort(Long configId) {
      Integer port = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSReverseProxyConfig", "CONFIG_ID"), configId, 0);
         Row row = DBUtil.getFirstRow("ADSReverseProxyConfig", c);
         port = (Integer)row.get("PORT");
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in getReverseProxyPort ", (Throwable)var4);
      }

      return port;
   }

   public static JSONObject savePortBasedConfig(JSONArray configArray) throws Exception {
      JSONObject result = new JSONObject();

      try {
         JSONObject validationResult = validateConfigArray(configArray);
         if (!validationResult.optString("STATUS").equalsIgnoreCase("SUCCESS")) {
            startPortBasedServers();
            return validationResult;
         }

         Criteria deleteCriteria = new Criteria(Column.getColumn("ADSReverseProxyConfig", "IS_CONTEXT_BASED"), false, 0);
         CommonUtil.getPersistence().delete(deleteCriteria);
         DataObject dataObject = new WritableDataObject();

         for (int i = 0; i < configArray.length(); i++) {
            JSONObject config = configArray.getJSONObject(i);
            Row configRow = new Row("ADSReverseProxyConfig");

            for (String column : configRow.getColumns()) {
               if (config.has(column)) {
                  configRow.set(column, MetaDataUtil.convert(config.get(column).toString(), configRow.getColumnType(column)));
               }
            }

            dataObject.addRow(configRow);
            JSONArray productConfigArray = config.getJSONArray("PRODUCT_CONFIG");

            for (int j = 0; j < productConfigArray.length(); j++) {
               JSONObject productConfig = productConfigArray.getJSONObject(j);
               Row productConfigRow = new Row("ADSReverseProxyConfigVsProduct");

               for (String columnx : productConfigRow.getColumns()) {
                  if (productConfig.has(columnx)) {
                     productConfigRow.set(columnx, MetaDataUtil.convert(productConfig.get(columnx).toString(), productConfigRow.getColumnType(columnx)));
                  }
               }

               productConfigRow.set("CONFIG_ID", configRow.get("CONFIG_ID"));
               dataObject.addRow(productConfigRow);
            }
         }

         CommonUtil.getPersistence().update(dataObject);
         enableRemoteIPValve();
         result.put("STATUS", "SUCCESS");
         result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.saved_successfully");
      } catch (Exception var15) {
         result.put("STATUS", "ERROR");
         result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.save_error");
      }

      return result;
   }

   private static void enableRemoteIPValve() {
      if (isReverseProxyConfigured()) {
         IPRestrictionHandler.enableRemoteIPValve();
      }
   }

   public static JSONObject setEnabled(String configId, boolean isEnabled) throws Exception {
      JSONObject result = new JSONObject();

      try {
         UpdateQueryImpl updateQuery = new UpdateQueryImpl("ADSReverseProxyConfig");
         updateQuery.setUpdateColumn("IS_ENABLED", isEnabled);
         updateQuery.setCriteria(new Criteria(Column.getColumn("ADSReverseProxyConfig", "CONFIG_ID"), configId, 0));
         CommonUtil.getPersistence().update(updateQuery);
         if (!isEnabled) {
            ReverseProxyProvider.stop(configId);
            result.put("STATUS", "SUCCESS");
            result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.disabled_successfully");
         } else {
            JSONObject startResult = startServer(configId);
            if (startResult.optString("STATUS").equalsIgnoreCase("SUCCESS")) {
               result.put("STATUS", "SUCCESS");
               result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.enabled_successfully");
            } else {
               result.put("STATUS", "ERROR");
               result.put("STATUS_MESSAGE", startResult.optString("STATUS_MESSAGE", null));
            }
         }
      } catch (Exception var5) {
         result.put("STATUS", "ERROR");
         result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.save_error");
      }

      return result;
   }

   public static JSONObject getContextBasedConfig() {
      JSONObject result = new JSONObject();

      try {
         JSONArray resultArray = getAllConfig(null, true);
         List<String> productIds = new ArrayList<>();
         if (resultArray.length() <= 0) {
            JSONObject config = new JSONObject();
            config.put("HOST", StartupUtil.getProductDetails("HOST", null));
            if (CommonUtil.isParentProduct()) {
               config.put("PRIMARY_PRODUCT", CommonUtil.getProductTagName());
            }

            result.put("CONFIG", config);
         } else {
            JSONObject config = resultArray.getJSONObject(0);
            config.put("HOST", StartupUtil.getProductDetails("HOST", null));
            result.put("CONFIG", config);
            boolean isReverseProxyEnabled = false;
            boolean isProductEnabled = false;
            if (config.optBoolean("IS_ENABLED")) {
               isReverseProxyEnabled = true;
            }

            JSONArray productConfigArray = config.getJSONArray("PRODUCT_CONFIG");

            for (int i = 0; i < productConfigArray.length(); i++) {
               JSONObject productConfig = productConfigArray.getJSONObject(i);
               productIds.add(productConfig.get("PRODUCT_ID").toString());
               if (isReverseProxyEnabled && productConfig.optBoolean("IS_ENABLED")) {
                  isProductEnabled = true;
               }
            }

            if (isReverseProxyEnabled && !isProductEnabled) {
               setEnabled(config.optString("CONFIG_ID"), false);
               config.put("IS_ENABLED", false);
            }
         }

         JSONArray integratedProducts = getIntegratedProducts(productIds);
         result.put("PRODUCTS", integratedProducts);
         result.put("IS_HA_ENABLED", HAHandler.isHAEnabled());
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return result;
   }

   public static JSONObject getPortBasedConfig() {
      JSONObject result = new JSONObject();

      try {
         JSONArray config = getAllConfig(null, false);
         List<String> excludedProductIds = new ArrayList<>();

         for (int i = 0; i < config.length(); i++) {
            JSONObject productConfig = config.getJSONObject(i).getJSONArray("PRODUCT_CONFIG").getJSONObject(0);
            excludedProductIds.add(productConfig.get("PRODUCT_ID").toString());
         }

         result.put("CONFIG", config);
         result.put("PRODUCTS", getIntegratedProducts(excludedProductIds));
         result.put("HOST", StartupUtil.getProductDetails("HOST", null));
         result.put("IS_HA_ENABLED", HAHandler.isHAEnabled());
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.getPortBasedConfig()" + var5.getMessage());
      }

      return result;
   }

   public static JSONArray getAllConfig(String configId, Boolean isContextBased) {
      JSONArray result = new JSONArray();

      try {
         Criteria configCriteria = null;
         if (configId != null) {
            configCriteria = new Criteria(Column.getColumn("ADSReverseProxyConfigVsProduct", "CONFIG_ID"), configId, 0);
         }

         if (isContextBased != null) {
            configCriteria = new Criteria(Column.getColumn("ADSReverseProxyConfig", "IS_CONTEXT_BASED"), isContextBased, 0);
         }

         DataObject dataObject = CommonUtil.getPersistence().get(Arrays.asList("ADSReverseProxyConfig", "ADSReverseProxyConfigVsProduct"), configCriteria);
         Iterator<Row> configRows = dataObject.getRows("ADSReverseProxyConfig");

         while (configRows.hasNext()) {
            Row configRow = configRows.next();
            List<String> columns = configRow.getColumns();
            JSONObject configData = new JSONObject();

            for (String columnName : columns) {
               configData.put(columnName, configRow.get(columnName));
            }

            JSONArray productConfigArray = new JSONArray();
            Criteria productConfigCriteria = new Criteria(
               Column.getColumn("ADSReverseProxyConfigVsProduct", "CONFIG_ID"), configData.optString("CONFIG_ID", null), 0
            );
            Iterator<Row> productConfigRows = dataObject.getRows("ADSReverseProxyConfigVsProduct", productConfigCriteria);

            while (productConfigRows.hasNext()) {
               Row productConfigRow = productConfigRows.next();
               List<String> productConfigColumns = productConfigRow.getColumns();
               JSONObject productConfig = new JSONObject();

               for (String columnName : productConfigColumns) {
                  productConfig.put(columnName, productConfigRow.get(columnName));
               }

               JSONObject productJSON = CommonUtil.getADSProductDetails("PRODUCT_ID", productConfig.get("PRODUCT_ID").toString());
               productConfig.put("PRODUCT_NAME", productJSON.get("PRODUCT_NAME"));
               productConfig.put("DISPLAY_NAME", productJSON.get("DISPLAY_NAME"));
               productConfig.put("TAG_NAME", productJSON.get("TAG_NAME"));
               productConfig.put("PRIORITY_ID", productJSON.get("PRIORITY_ID"));
               String defaultContext = CommonUtil.getProductInfoDetails(productConfig.getLong("PRODUCT_ID"), "REVERSE_PROXY_CONTEXT");
               if (defaultContext != null) {
                  productConfig.put("DEFAULT_CONTEXT", defaultContext);
               }

               if (!productConfig.optString("PRODUCT_NAME").equalsIgnoreCase(CommonUtil.getProductName())) {
                  try {
                     productConfig.put(
                        "IS_UP", JumpToHandler.testConnection(CommonUtil.getProductURL("PRODUCT_ID", productConfig.optString("PRODUCT_ID", null)), 2500)
                     );
                  } catch (Exception var22) {
                     productConfig.put("IS_UP", false);
                  }
               } else {
                  productConfig.put("IS_UP", true);
               }

               Long productId = productJSON.getLong("PRODUCT_ID");
               new JSONObject();
               JSONObject licenseDetails = LicenseHandler.getModuleLicenseDetails(productId, "REVERSE_PROXY");
               JSONUtil.mergeJSON(licenseDetails, productConfig, false);
               if (productConfig.getLong("PRODUCT_ID") == CommonUtil.getProductId()) {
                  populateLocalProductDetails(productConfig);
                  productConfigArray.put(productConfig);
               } else {
                  Criteria productDetailsCriteria = new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), productConfig.get("PRODUCT_ID"), 0);
                  DataObject productDataObject = CommonUtil.getPersistence().get(Arrays.asList("ADSProducts", "ADSProductDetails"), productDetailsCriteria);
                  if (!productDataObject.isEmpty()) {
                     Row productDetailsRow = productDataObject.getRow("ADSProductDetails");
                     productConfig.put("HOST", productDetailsRow.get("HOST"));
                     productConfig.put("PORT", productDetailsRow.get("PORT"));
                     productConfig.put("PROTOCOL", productDetailsRow.get("PROTOCOL"));
                     productConfig.put("PRODUCT_CONTEXT", productDetailsRow.get("CONTEXT"));
                     productConfigArray.put(productConfig);
                  }
               }
            }

            if (productConfigArray.length() > 0) {
               configData.put("PRODUCT_CONFIG", productConfigArray);
               result.put(configData);
            }
         }
      } catch (Exception var23) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.getAllConfig()" + var23.getMessage());
      }

      return result;
   }

   public static JSONArray getIntegratedProducts(List<String> excludedProductIds) {
      JSONArray result = new JSONArray();

      try {
         Criteria excludedCriteria = null;
         if (!excludedProductIds.isEmpty()) {
            excludedCriteria = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), excludedProductIds.toArray(), 9);
         }

         Criteria customAppExcludeCriteria = new Criteria(Column.getColumn("ADSProducts", "IS_CUSTOM_APP"), false, 0);
         excludedCriteria = excludedCriteria != null ? excludedCriteria.and(customAppExcludeCriteria) : customAppExcludeCriteria;
         DataObject dataObject = CommonUtil.getPersistence()
            .get(Arrays.asList("ADSProducts", "ADSProductDetails"), Arrays.asList("ADSProductDetails"), excludedCriteria);
         dataObject.sortRows("ADSProducts", new SortColumn[]{new SortColumn(new Column("ADSProducts", "PRIORITY_ID"), true)});
         Iterator<Row> productRows = dataObject.getRows("ADSProducts");

         while (productRows.hasNext()) {
            Row row = productRows.next();
            Long productId = (Long)row.get("PRODUCT_ID");
            if (CommonUtil.isProductActivated(productId)) {
               JSONObject data = new JSONObject();
               data.put("PRODUCT_ID", productId);
               data.put("PRIORITY_ID", row.get("PRIORITY_ID"));
               data.put("PRODUCT_NAME", row.get("PRODUCT_NAME"));
               data.put("DISPLAY_NAME", row.get("DISPLAY_NAME"));
               data.put("TAG_NAME", row.get("TAG_NAME"));
               String defaultContext = CommonUtil.getProductInfoDetails(productId, "REVERSE_PROXY_CONTEXT");
               if (defaultContext != null) {
                  data.put("DEFAULT_CONTEXT", defaultContext);
               }

               new JSONObject();
               JSONObject licenseDetails = LicenseHandler.getModuleLicenseDetails(productId, "REVERSE_PROXY");
               JSONUtil.mergeJSON(licenseDetails, data, false);
               if (data.getLong("PRODUCT_ID") == CommonUtil.getProductId()) {
                  populateLocalProductDetails(data);
                  data.put("IS_UP", true);
                  result.put(data);
               } else {
                  Row productDetailsRow = dataObject.getRow(
                     "ADSProductDetails", new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), row.get("PRODUCT_ID"), 0)
                  );
                  if (productDetailsRow != null
                     && Boolean.parseBoolean(productDetailsRow.get("IS_INTEGRATED").toString())
                     && JumpToHandler.isProductActivated((Long)row.get("PRODUCT_ID"))) {
                     data.put("HOST", productDetailsRow.get("HOST"));
                     data.put("PORT", productDetailsRow.get("PORT"));
                     data.put("PROTOCOL", productDetailsRow.get("PROTOCOL"));

                     try {
                        data.put("IS_UP", JumpToHandler.testConnection(CommonUtil.getProductURL(productId), 2500));
                     } catch (Exception var13) {
                        data.put("IS_UP", false);
                     }

                     result.put(data);
                  }
               }
            }
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.getIntegratedProducts()" + var14.getMessage());
      }

      return result;
   }

   public static boolean isRequestFromContextBaseReverseProxy(HttpServletRequest request) throws Exception {
      return request.getHeader("isContextBaseReverseProxyRequest") != null;
   }

   public static void setReverseProxyTag(String accessProductName, String originProductName, String reverseProxyTag) {
      reverseProxyTagSet.add(originProductName + "_" + accessProductName + "_" + reverseProxyTag);
   }

   public static Set<String> getReverseProxyTagSet() {
      return reverseProxyTagSet;
   }

   public static void setRPClientIP(String key, String value) {
      rpClientIPMap.put(key, value);
   }

   public static boolean isReverseProxyIP(HttpServletRequest request) {
      boolean isReverseProxyIp = false;

      try {
         String clientUniqueId = CommonUtil.getCookie(request, "CLIENT_UNIQUE_ID");
         if (isRequestFromReverseProxy(request) && clientUniqueId != null) {
            isReverseProxyIp = request.getHeader("X-Forwarded-For").equals(getRPClientIP(clientUniqueId));
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.isReverseProxyIP()" + var3.getMessage());
      }

      return isReverseProxyIp;
   }

   public static String getRPClientIP(String clientUniqueId) {
      String clientIP = null;
      if (rpClientIPMap.containsKey(clientUniqueId)) {
         clientIP = rpClientIPMap.get(clientUniqueId);
      } else {
         try {
            Properties params = new Properties();
            RestAPI api = new RestAPI();
            params.put("CLIENT_UNIQUE_ID", clientUniqueId);
            api.execute(CommonUtil.getParentProductId(), "GET_REVERSE_PROXY_CLIENT_IP", params);
            clientIP = api.getResponseText();
         } catch (Exception var4) {
            logger.log(Level.INFO, "Exception in ReverseProxyHandler.getClientIp()" + var4.getMessage());
         }
      }

      return clientIP;
   }

   public static JSONObject getConfig(String configId) throws Exception {
      JSONArray result = getAllConfig(configId, null);
      return result.length() > 0 ? result.getJSONObject(0) : null;
   }

   public static JSONObject startServer(String configId) throws Exception {
      return startServer(getConfig(configId));
   }

   public static JSONObject startServer(String configId, boolean checkIsEnabled) throws Exception {
      JSONObject config = getConfig(configId);
      if (checkIsEnabled && config.getBoolean("IS_ENABLED")) {
         return startServer(config);
      } else {
         return !checkIsEnabled ? startServer(config) : null;
      }
   }

   public static void startAllEnabledServers() {
      try {
         JSONArray configArray = getAllConfig(null, null);

         for (int i = 0; i < configArray.length(); i++) {
            JSONObject config = configArray.getJSONObject(i);
            if (config.getBoolean("IS_ENABLED")) {
               JSONObject validationResponse = validateConfig(config);
               if (validationResponse.optString("STATUS").equalsIgnoreCase("SUCCESS")
                  || validationResponse.optString("STATUS_MESSAGE").equals("ads.restapi.error.api_not_found_description")) {
                  ReverseProxyProvider.start(config);
               }

               if (validationResponse.optBoolean("DISABLE_CONFIG")) {
                  setEnabled(config.optString("CONFIG_ID", null), false);
               }
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.startAllEnabledServers():", (Throwable)var4);
      }
   }

   public static JSONObject startPortBasedServers() throws Exception {
      JSONObject response = new JSONObject();

      try {
         JSONArray configArray = getAllConfig(null, false);

         for (int i = 0; i < configArray.length(); i++) {
            JSONObject config = configArray.getJSONObject(i);
            if (config.getBoolean("IS_ENABLED")) {
               startServer(config);
            }
         }

         response.put("STATUS", "SUCCESS");
         response.put("STATUS_MESSAGE", "ads.admin.reverseproxy.enabled_successfully");
      } catch (Exception var4) {
         response.put("STATUS", "ERROR");
         response.put("STATUS_MESSAGE", "ads.admin.reverseproxy.start_server_error");
      }

      return response;
   }

   public static JSONObject stopPortBasedServers() throws Exception {
      JSONObject response = new JSONObject();

      try {
         JSONArray configArray = getAllConfig(null, false);

         for (int i = 0; i < configArray.length(); i++) {
            JSONObject config = configArray.getJSONObject(i);
            stopServer(config.optString("CONFIG_ID", null));
         }

         response.put("STATUS", "SUCCESS");
         response.put("STATUS_MESSAGE", "ads.admin.reverseproxy.disabled_successfully");
      } catch (Exception var4) {
         response.put("STATUS", "ERROR");
         response.put("STATUS_MESSAGE", var4.getMessage());
      }

      return response;
   }

   private static JSONObject startServer(JSONObject config) throws Exception {
      JSONObject response = ReverseProxyProvider.start(config);
      if (!response.optString("STATUS").equals("SUCCESS")) {
         setEnabled(config.get("CONFIG_ID").toString(), false);
      }

      return response;
   }

   public static void stopServer(JSONObject config) throws Exception {
      stopServer(config.optString("CONFIG_ID", null));
   }

   public static void stopServer(String configId) throws Exception {
      ReverseProxyProvider.stop(configId);
   }

   private static void populateLocalProductDetails(JSONObject data) {
      try {
         JSONObject connectionDetails = SSLHandler.getConnectionDetails();
         String confFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product_detail.conf";
         Properties props = StartupUtil.getProperties(confFile);
         data.put("HOST", props.get("HOST"));
         data.put("PRODUCT_CONTEXT", props.get("CONTEXT"));
         if (connectionDetails.has("IS_SSL_ENABLED") && connectionDetails.getBoolean("IS_SSL_ENABLED")) {
            data.put("PORT", connectionDetails.get("HTTPS_PORT"));
            data.put("PROTOCOL", "HTTPS");
         } else {
            data.put("PORT", connectionDetails.get("HTTP_PORT"));
            data.put("PROTOCOL", "HTTP");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.populateLocalProductDetails()" + var4.getMessage());
      }
   }

   private static JSONObject validateConfig(JSONObject config) {
      JSONObject result = new JSONObject();

      try {
         if (config.has("CONFIG_ID")) {
            stopServer(config.optString("CONFIG_ID", null));
         }

         if (config.getBoolean("IS_ENABLED")) {
            int port = config.getInt("PORT");
            String protocol = config.optString("PROTOCOL");
            if (port == 443 && protocol.equalsIgnoreCase("http")) {
               result.put("STATUS", "ERROR");
               result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.secured_port_error");
               return result;
            }

            if (port == 80 && protocol.equalsIgnoreCase("https")) {
               result.put("STATUS", "ERROR");
               result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.default_port_error");
               return result;
            }
         }

         if (config.getBoolean("IS_ENABLED") && !PersistenceUtil.isPortFree(config.getInt("PORT"), "localhost")) {
            result.put("STATUS", "ERROR");
            result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.port_already_in_use");
            result.put("DATA", new JSONArray().put(config.get("PORT")));
            return result;
         }

         if (config.getBoolean("IS_ENABLED")) {
            JSONArray productConfigArray = config.getJSONArray("PRODUCT_CONFIG");

            for (int i = 0; i < productConfigArray.length(); i++) {
               JSONObject productConfig = productConfigArray.getJSONObject(i);
               if (productConfig.optBoolean("IS_ENABLED")
                  && productConfig.optString("PROTOCOL").equalsIgnoreCase("https")
                  && config.optString("PROTOCOL").equalsIgnoreCase("http")) {
                  result.put("STATUS", "ERROR");
                  result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.protocol_mismatch_https_required");
                  result.put("DISABLE_CONFIG", true);
                  return result;
               }

               if (productConfig.has("IS_ENABLED") && productConfig.getBoolean("IS_ENABLED")) {
                  Long productId = productConfig.getLong("PRODUCT_ID");
                  JSONObject licenseDetails = LicenseHandler.getModuleLicenseDetails(productId, "REVERSE_PROXY");
                  JSONUtil.mergeJSON(licenseDetails, productConfig, false);
                  if (productConfig.has("IS_LICENSED") && !productConfig.getBoolean("IS_LICENSED")) {
                     result.put("STATUS", "ERROR");
                     result.put("STATUS_MESSAGE", productConfig.optString("LIC_WARNING_MESSAGE", productConfig.optString("LIC_ERROR_MSG")));
                     if (!result.optString("STATUS_MESSAGE").equals("ads.restapi.error.api_not_found_description")) {
                        result.put("DISABLE_CONFIG", true);
                     }

                     return result;
                  }
               }
            }
         }

         result.put("STATUS", "SUCCESS");
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.validateConfig()" + var7.getMessage());
      }

      return result;
   }

   private static JSONObject validateConfigArray(JSONArray configArray) {
      JSONObject result = new JSONObject();

      try {
         stopPortBasedServers();
         HashMap<Integer, String> portMap = new HashMap<>();

         for (int i = 0; i < configArray.length(); i++) {
            JSONObject config = configArray.getJSONObject(i);
            if (config.has("IS_ENABLED") && config.getBoolean("IS_ENABLED")) {
               JSONObject prodConfig = config.getJSONArray("PRODUCT_CONFIG").getJSONObject(0);
               int port = config.getInt("PORT");
               if (portMap.containsKey(port)) {
                  result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.port_already_present_for_product");
                  result.put("DATA", prodConfig.optString("PRODUCT_NAME"));
                  return result;
               }

               portMap.put(port, prodConfig.optString("PRODUCT_NAME"));
            }

            if (config.has("IS_ENABLED") && config.getBoolean("IS_ENABLED")) {
               JSONObject prodConfig = config.getJSONArray("PRODUCT_CONFIG").getJSONObject(0);
               Long productId = prodConfig.getLong("PRODUCT_ID");
               new JSONObject();
               JSONObject licenseDetails = LicenseHandler.getModuleLicenseDetails(productId, "REVERSE_PROXY");
               JSONUtil.mergeJSON(licenseDetails, prodConfig, false);
               if (!prodConfig.optBoolean("IS_LICENSED")) {
                  result.put("STATUS", "ERROR");
                  result.put("STATUS_MESSAGE", prodConfig.optString("LIC_WARNING_MESSAGE", prodConfig.optString("LIC_ERROR_MSG")));
                  return result;
               }
            }

            if (config.getBoolean("IS_ENABLED") && !PersistenceUtil.isPortFree(config.getInt("PORT"), "localhost")) {
               result.put("STATUS", "ERROR");
               JSONArray data = new JSONArray();
               if (config.has("IS_CONTEXT_BASED") && config.getBoolean("IS_CONTEXT_BASED")) {
                  result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.port_already_in_use");
                  data.put(config.get("PORT"));
               } else {
                  result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.port_already_in_use_for_product");
                  data.put(config.get("PORT"));
                  data.put(config.getJSONArray("PRODUCT_CONFIG").getJSONObject(0).optString("DISPLAY_NAME", null));
               }

               result.put("DATA", data);
               return result;
            }
         }

         result.put("STATUS", "SUCCESS");
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.validateConfigArray()" + var8.getMessage());
      }

      return result;
   }

   public static boolean removeProduct(String productId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReverseProxyConfigVsProduct", "PRODUCT_ID"), productId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSReverseProxyConfigVsProduct", criteria);
         Iterator<Row> rows = dO.getRows("ADSReverseProxyConfigVsProduct");

         while (rows.hasNext()) {
            Row row = rows.next();
            String configId = row.get("CONFIG_ID").toString();
            String context = (String)row.get("CONTEXT");
            if (context != null && !context.isEmpty()) {
               ReverseProxyProvider.removeProductContext(configId, context);
               CommonUtil.getPersistence().delete(row);
            } else {
               stopServer(configId);
               CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSReverseProxyConfig", "CONFIG_ID"), configId, 0));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.removeProduct()" + var7);
      }

      return true;
   }

   public static boolean updateProduct(String productId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReverseProxyConfigVsProduct", "PRODUCT_ID"), productId, 0);
         DataObject dO = CommonUtil.getPersistence().get(Arrays.asList("ADSReverseProxyConfig", "ADSReverseProxyConfigVsProduct"), criteria);
         Iterator<Row> rows = dO.getRows("ADSReverseProxyConfigVsProduct");

         while (rows.hasNext()) {
            Row row = rows.next();
            String configId = row.get("CONFIG_ID").toString();
            Row configRow = dO.getRow("ADSReverseProxyConfig", new Criteria(Column.getColumn("ADSReverseProxyConfig", "CONFIG_ID"), configId, 0));
            String serverProtocol = configRow.get("PROTOCOL").toString();
            String context = (String)row.get("CONTEXT");
            JSONObject productDetails = new JSONObject();
            Row productDetailsRow = CommonUtil.getPersistence()
               .get("ADSProductDetails", new Criteria(Column.getColumn("ADSProductDetails", "PRODUCT_ID"), row.get("PRODUCT_ID"), 0))
               .getFirstRow("ADSProductDetails");
            if (productDetailsRow != null) {
               productDetails.put("HOST", productDetailsRow.get("HOST"));
               productDetails.put("PORT", productDetailsRow.get("PORT"));
               productDetails.put("PROTOCOL", productDetailsRow.get("PROTOCOL"));
            }

            if (context != null && !context.isEmpty()) {
               if (serverProtocol.equalsIgnoreCase("http") && productDetails.optString("PROTOCOL").equalsIgnoreCase("https")) {
                  ReverseProxyProvider.removeProductContext(configId, context);
                  row.set("IS_ENABLED", false);
                  dO.updateRow(row);
                  CommonUtil.getPersistence().update(dO);
               } else {
                  ReverseProxyProvider.updateProductContext(configId, context, productDetails);
               }
            } else if (serverProtocol.equalsIgnoreCase("http") && productDetails.optString("PROTOCOL").equalsIgnoreCase("https")) {
               setEnabled(configId, false);
            } else {
               stopServer(configId);
               startServer(configId);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.removeProduct()" + var11);
      }

      return true;
   }

   public static boolean isReverseProxyConfigured(String protocol, int port) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReverseProxyConfig", "PROTOCOL"), protocol.toUpperCase(), 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSReverseProxyConfig", "PORT"), port, 0));
         DataObject dO = CommonUtil.getPersistence().get("ADSReverseProxyConfig", criteria);
         return !dO.isEmpty();
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.isReverseProxyConfigured()" + var4);
         return false;
      }
   }

   public static boolean isReverseProxyConfigured() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReverseProxyConfig", "IS_ENABLED"), true, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSReverseProxyConfig", criteria);
         return !dO.isEmpty();
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.isReverseProxyConfigured()" + var2);
         return false;
      }
   }

   public static boolean isReverseProxyConfigured(String productId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReverseProxyConfig", "IS_ENABLED"), true, 0);
         criteria = criteria.and(Column.getColumn("ADSReverseProxyConfigVsProduct", "PRODUCT_ID"), productId, 0);
         criteria = criteria.and(Column.getColumn("ADSReverseProxyConfigVsProduct", "IS_ENABLED"), true, 0);
         DataObject dO = CommonUtil.getPersistence().get(Arrays.asList("ADSReverseProxyConfig", "ADSReverseProxyConfigVsProduct"), criteria);
         return !dO.isEmpty();
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.isReverseProxyConfigured()" + var3);
         return false;
      }
   }

   public static JSONObject getReverseProxyURLDetails(String reverseProxyTag, String accessProductName) {
      JSONObject reverseProxyDetails = new JSONObject();

      try {
         if (reverseProxyTag != null && reverseProxyTag.equals("ContextBase")) {
            Long configId = getContextBasedConfigId();
            reverseProxyDetails.put("PORT", getReverseProxyPort(configId));
            reverseProxyDetails.put("PROTOCOL", getReverseProxyProtocol(configId));
            reverseProxyDetails.put(
               "HOST", HAHandler.isHAEnabled() ? HAHandler.getVirtualHostName(CommonUtil.getProductName()) : CommonUtil.getProductHostName()
            );
         } else if (reverseProxyTag != null && reverseProxyTag.equals("PortBase")) {
            Long configId = getPortBasedConfigId(CommonUtil.getProductId(accessProductName));
            reverseProxyDetails.put("PORT", getReverseProxyPort(configId));
            reverseProxyDetails.put("PROTOCOL", getReverseProxyProtocol(configId));
            reverseProxyDetails.put(
               "HOST", HAHandler.isHAEnabled() ? HAHandler.getVirtualHostName(CommonUtil.getProductName()) : CommonUtil.getProductHostName()
            );
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.getReverseProxyDetails()" + var4);
      }

      return reverseProxyDetails;
   }

   public static JSONObject getReverseProxyDetails(String productId, String protocol) {
      try {
         JSONObject result = new JSONObject();
         Criteria criteria = new Criteria(Column.getColumn("ADSReverseProxyConfig", "IS_ENABLED"), true, 0);
         criteria = criteria.and(Column.getColumn("ADSReverseProxyConfig", "PROTOCOL"), protocol.toUpperCase(), 0);
         criteria = criteria.and(Column.getColumn("ADSReverseProxyConfigVsProduct", "PRODUCT_ID"), productId, 0);
         criteria = criteria.and(Column.getColumn("ADSReverseProxyConfigVsProduct", "IS_ENABLED"), true, 0);
         DataObject dO = CommonUtil.getPersistence().get(Arrays.asList("ADSReverseProxyConfig", "ADSReverseProxyConfigVsProduct"), criteria);
         if (!dO.isEmpty()) {
            Iterator rows = dO.getRows("ADSReverseProxyConfig");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               result.put("PROTOCOL", row.get("PROTOCOL").toString());
               result.put("PORT", row.get("PORT"));
               Boolean isContextBased = (Boolean)row.get("IS_CONTEXT_BASED");
               if (isContextBased) {
                  Row productConfigRow = dO.getRow(
                     "ADSReverseProxyConfigVsProduct", new Criteria(Column.getColumn("ADSReverseProxyConfigVsProduct", "CONFIG_ID"), row.get("CONFIG_ID"), 0)
                  );
                  result.put("CONTEXT", productConfigRow.get("CONTEXT"));
                  break;
               }
            }
         }

         return result;
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.getReverseProxyDetails()" + var9);
         return null;
      }
   }

   public static boolean isRequestFromReverseProxy(HttpServletRequest request) throws Exception {
      return request.getHeader("ReverseProxy") != null;
   }

   public static JSONObject getReverseProxyDetails() {
      JSONObject result = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSReverseProxyConfig", "IS_ENABLED"), true, 0);
         criteria = criteria.and(Column.getColumn("ADSReverseProxyConfigVsProduct", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         criteria = criteria.and(Column.getColumn("ADSReverseProxyConfigVsProduct", "IS_ENABLED"), true, 0);
         DataObject dO = CommonUtil.getPersistence().get(Arrays.asList("ADSReverseProxyConfig", "ADSReverseProxyConfigVsProduct"), criteria);
         if (!dO.isEmpty()) {
            Iterator rows = dO.getRows("ADSReverseProxyConfig");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               result.put("PROTOCOL", row.get("PROTOCOL").toString());
               result.put("PORT", row.get("PORT"));
               Boolean isContextBased = (Boolean)row.get("IS_CONTEXT_BASED");
               if (isContextBased) {
                  Row productConfigRow = dO.getRow(
                     "ADSReverseProxyConfigVsProduct", new Criteria(Column.getColumn("ADSReverseProxyConfigVsProduct", "CONFIG_ID"), row.get("CONFIG_ID"), 0)
                  );
                  result.put("CONTEXT", productConfigRow.get("CONTEXT"));
                  break;
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in ReverseProxyHandler.getReverseProxyDetails()" + var7);
      }

      return result;
   }

   public static boolean isContextBaseReverseProxyEnabled() {
      try {
         JSONObject contextBasedConfig = getContextBasedConfig().getJSONObject("CONFIG");
         return contextBasedConfig.optBoolean("IS_ENABLED");
      } catch (Exception var1) {
         var1.printStackTrace();
         return false;
      }
   }

   public static boolean isContextBaseReverseProxyEnabled(String productName) {
      try {
         JSONObject contextBasedConfig = getContextBasedConfig().getJSONObject("CONFIG");
         if (contextBasedConfig.has("PRODUCT_CONFIG")) {
            JSONArray productsConfiguration = contextBasedConfig.getJSONArray("PRODUCT_CONFIG");
            if (isContextBaseReverseProxyEnabled()) {
               for (int i = 0; i < productsConfiguration.length(); i++) {
                  JSONObject productConfig = productsConfiguration.getJSONObject(i);
                  if (productConfig.optString("PRODUCT_NAME").equals(productName)) {
                     return productConfig.optBoolean("IS_ENABLED");
                  }
               }
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return false;
   }

   public static void setReverseProxyMaxLineLength() {
      String maxLineLength = CommonUtil.getProductParamValue("REVERSE_PROXY_REQUEST_MAX_LINE_LENGTH");
      if (maxLineLength != null) {
         System.setProperty("membrane.core.http.body.maxlinelength", maxLineLength);
      }
   }
}
