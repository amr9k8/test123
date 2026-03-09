package com.manageengine.ads.fw.logforward;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.logging.logforwarder.LogForwardConstants;
import com.manageengine.ads.fw.util.CommonUtil;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LogForwardConfigHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static final String INTEGRATIONTABENDPOINT = "#/admin?productName=";

   public static JSONObject saveConfig(JSONObject requestObj) {
      logger.log(Level.INFO, "Inside saveConfig");
      JSONObject result = new JSONObject();

      try {
         String id = requestObj.optString("CONFIG_ID", null);
         String serverAddress = requestObj.optString("HOST", null);
         String port = requestObj.optString("PORT", null);
         String type = requestObj.optString("TYPE", null);
         String productName = requestObj.optString("PRODUCT_NAME", null);
         String isEnabled = requestObj.optString("IS_ENABLED", null);
         String isEmber = requestObj.optString("IS_EMBER", null);
         String forwarderName = requestObj.optString("FORWARDER_NAME", null);
         String configParamsString = requestObj.optString("PARAMS", null);
         String logCategories = requestObj.optString("CATEGORIES", null);
         String isMultipleConfigEnabled = requestObj.optString("isMultipleConfigEnabled", null);
         Properties params = new Properties();
         new Properties();
         JSONObject configParams = new JSONObject(configParamsString);
         if (type != null && forwarderName != null) {
            if (id != null) {
               params.setProperty("CONFIG_ID", id);
            }

            params.setProperty("HOST", serverAddress);
            params.setProperty("PORT", port);
            params.setProperty("TYPE", type);
            params.setProperty("IS_ENABLED", isEnabled);
            params.setProperty("FORWARDER_NAME", forwarderName);
            params.setProperty("isMultipleConfigEnabled", isMultipleConfigEnabled);
            params.setProperty("PARAMS", URLEncoder.encode(configParams.toString()));
            if (logCategories != null) {
               params.setProperty("CATEGORIES", logCategories.toString());
            }

            params.setProperty("IS_DEFAULT", "true");
            params.setProperty("includeheaders", "false");
            params.setProperty("method", "post");
            params.setProperty("RESPONSE_TYPE", "json");
            RestAPI restAPI = new RestAPI();
            restAPI.execute(CommonUtil.getProductId(productName), "SAVE_PRODUCT_LOGFORWARD_CONFIG", params);
            logger.log(Level.INFO, "API Call executed");
            logger.log(Level.INFO, restAPI.getResponseText());
            JSONObject apiResponse = restAPI.getResponseJSON();
            if (apiResponse.has("ERROR_CODE")) {
               setStatusMessage(apiResponse, "eStatus", apiResponse.optString("ERROR_CODE", null));
            } else {
               result = apiResponse;
               setStatusMessage(
                  apiResponse, apiResponse.optString("status", null), apiResponse.optString("statusMsg", null), apiResponse.optString("productDisplayName")
               );
               updateAudit(CommonUtil.getProductId(productName), type, forwarderName);
            }

            logger.log(Level.INFO, result.toString());
            return result;
         } else {
            setStatusMessage(result, "eStatus", "ads.admin.logforwarderconfig.error.save_config_error");
            return result;
         }
      } catch (Exception var18) {
         setStatusMessage(result, "eStatus", var18.getMessage());
         logger.log(Level.INFO, "", (Throwable)var18);
         return result;
      }
   }

   public static JSONObject saveProductConfig(JSONObject requestObj) {
      logger.log(Level.INFO, "Inside saveProductConfig");
      JSONObject result = new JSONObject();

      try {
         JSONObject config = new JSONObject();
         new JSONObject();
         LogForwardHandler logForwardHandler = LogForwardHandler.getInstance();
         if (requestObj.optString("CONFIG_ID", null) != null && !requestObj.optString("CONFIG_ID").equals("")) {
            config.put("CONFIG_ID", requestObj.optString("CONFIG_ID", null));
         }

         String type = requestObj.optString("TYPE", null);
         config.put("HOST", requestObj.optString("HOST", null));
         config.put("PORT", requestObj.optString("PORT", null));
         config.put("TYPE", type);
         config.put("IS_DEFAULT", requestObj.optString("IS_DEFAULT", null));
         config.put("IS_ENABLED", requestObj.optString("IS_ENABLED", null));
         config.put("FORWARDER_NAME", requestObj.optString("FORWARDER_NAME", null));
         config.put("SAVE_AS_FILE", requestObj.optString("SAVE_AS_FILE", null));
         if (type.equals("syslog")) {
            String forwarderClass = CommonUtil.getProductParamValue("SYSLOG_FORWARDER_CLASS");
            if (forwarderClass != null) {
               config.put("FORWARDER_CLASS", forwarderClass);
            } else {
               config.put("FORWARDER_CLASS", "com.manageengine.ads.fw.onpremise.logging.logforwarder.impl.SyslogForwarder");
            }
         } else if (type.equals("splunk")) {
            String forwarderClass = CommonUtil.getProductParamValue("SPLUNK_FORWARDER_CLASS");
            if (forwarderClass != null) {
               config.put("FORWARDER_CLASS", forwarderClass);
            } else {
               config.put("FORWARDER_CLASS", "com.manageengine.ads.fw.onpremise.logging.logforwarder.impl.SplunkForwarder");
            }
         }

         JSONObject je = new JSONObject(requestObj.optString("PARAMS", new JSONObject().toString()));
         config.put("PARAMS", je);
         if (requestObj.has("isMultipleConfigEnabled") && requestObj.optString("isMultipleConfigEnabled").equals("false")) {
            disableAllOtherForwarders((String)config.get("FORWARDER_NAME"));
         }

         isValidLogForwarderProfile(config.optString("HOST", null), config.optString("PORT", null), je);
         logForwardHandler.setLogForwarderProfile(config);
         result.put("status", "sStatus");
         result.put("statusMsg", "ads.admin.logforwarderconfig.status.save_success");
         result.put("productDisplayName", CommonUtil.getProductDisplayName());
      } catch (Exception var8) {
         Exception e = var8;
         logger.log(Level.INFO, "", (Throwable)var8);

         try {
            result.put("status", "eStatus");
            result.put("statusMsg", e.getMessage());
         } catch (JSONException var7) {
            logger.log(Level.INFO, "", (Throwable)var7);
         }
      }

      return result;
   }

   public static JSONObject getAllProductEnabledConfig() {
      logger.log(Level.INFO, "Inside getAllProductEnabledConfig");
      JSONObject result = new JSONObject();

      try {
         JSONArray allLogForwardConfigs = new JSONArray();
         JSONArray supportedProducts = getSupportedProducts();
         if (supportedProducts.length() == 0) {
            setStatusMessage(result, "sStatus", "ads.admin.logforwarderconfig.error.no_supported_products_found");
            result.put("isUnsupported", true);
            result.put("configs", getSupportedProductVersions());
            return result;
         } else {
            for (int i = 0; i < supportedProducts.length(); i++) {
               JSONArray productConfigs = new JSONArray();
               JSONObject productConfig = new JSONObject();
               new JSONArray();
               Properties params = new Properties();
               params.put("method", "get");
               params.put("RESPONSE_TYPE", "json");
               params.put("GET_ENABLED_ONLY", Boolean.TRUE);

               try {
                  RestAPI restAPI = new RestAPI();
                  restAPI.execute(
                     CommonUtil.getProductId((String)((JSONObject)supportedProducts.get(i)).get("PRODUCT_NAME")), "FETCH_PRODUCT_LOGFORWARD_CONFIG", params
                  );
                  String apiResponse = restAPI.getResponseText();
                  JSONObject jsonAPIResponse = new JSONObject(apiResponse);
                  if (jsonAPIResponse.has("ERROR_CODE")) {
                     setStatusMessage(productConfig, "eStatus", jsonAPIResponse.optString("ERROR_CODE", null));
                     productConfigs.put(productConfig);
                  } else {
                     productConfigs = jsonAPIResponse.getJSONArray("configs");
                  }
               } catch (Exception var13) {
                  setStatusMessage(productConfig, "eStatus", var13.getMessage());
                  productConfigs.put(productConfig);
               }

               for (int j = 0; j < productConfigs.length(); j++) {
                  JSONObject temp = productConfigs.getJSONObject(j);
                  temp.put("PRODUCT_NAME", ((JSONObject)supportedProducts.get(i)).get("PRODUCT_NAME"));
                  temp.put("DISPLAY_NAME", ((JSONObject)supportedProducts.get(i)).get("DISPLAY_NAME"));
                  temp.put("TAG_NAME", ((JSONObject)supportedProducts.get(i)).get("TAG_NAME"));
                  if (productConfigs.length() > 1) {
                     temp.put("isMultipleConfigEnabled", true);
                  } else {
                     temp.put("isMultipleConfigEnabled", false);
                  }

                  if (temp.has("status") && temp.has("statusMsg")) {
                     setStatusMessage(temp, temp.optString("status"), temp.optString("statusMsg"));
                  }

                  allLogForwardConfigs.put(temp);
               }
            }

            result.put("configs", allLogForwardConfigs);
            return result;
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "", (Throwable)var14);
         return result;
      }
   }

   public static JSONObject fetchProductConfig(JSONObject requestObj) {
      logger.log(Level.INFO, "Inside fetchProductConfig");

      try {
         new JSONArray();
         JSONObject response = new JSONObject();
         new JSONObject();
         String isCEFSupported = null;
         String isRawLogSupported = null;
         String forwarderName = requestObj.optString("FORWARDER_NAME", null);
         boolean getEnabledOnly = requestObj.optString("GET_ENABLED_ONLY", null) != null
            ? Boolean.parseBoolean(requestObj.optString("GET_ENABLED_ONLY", null))
            : false;
         LogForwardHandler logForwardHandler = LogForwardHandler.getInstance();
         String isLogForwardConfigAllowed = CommonUtil.getProductParamValue("IS_LOGFORWARD_CONFIG_ALLOWED");
         boolean isConfigAllowed = isLogForwardConfigAllowed != null && !isLogForwardConfigAllowed.equalsIgnoreCase("false");
         JSONArray e;
         if (getEnabledOnly) {
            e = getEnabledConfig();
            if (e.length() == 0) {
               e = getDefaultConfig();
            }
         } else {
            if (forwarderName == null) {
               throw new Exception("NoForwarderFoundException");
            }

            e = new JSONArray().put(getConfigByName(forwarderName));
         }

         for (int i = 0; i < e.length(); i++) {
            JSONObject config = (JSONObject)e.get(i);
            JSONObject configParams = config.optJSONObject("PARAMS");

            try {
               if (configParams != null && configParams.has("authenticationToken")) {
                  configParams.remove("authenticationToken");
               }

               config.put("PARAMS", configParams);
               if (isLogForwarderConfigured(config) && isConfigAllowed) {
                  config.put("isConfigured", Boolean.TRUE);
               } else {
                  config.put("isConfigured", Boolean.FALSE);
               }

               isCEFSupported = CommonUtil.getProductParamValue("LOGFORWARD_SYSLOG_CEF_SUPPORT");
               isRawLogSupported = CommonUtil.getProductParamValue("LOGFORWARD_SYSLOG_RAWLOG_SUPPORT");
               isCEFSupported = isCEFSupported != null ? isCEFSupported : "false";
               isRawLogSupported = isRawLogSupported != null ? isRawLogSupported : "false";
               config.put("isCEFSupported", isCEFSupported);
               config.put("isRawLogSupported", isRawLogSupported);
               if (!isConfigAllowed) {
                  config.put("status", "eStatus");
                  config.put("statusMsg", "ads.admin.logforwarderconfig.error.config_not_allowed");
               } else {
                  config.put("status", "sStatus");
                  config.put("statusMsg", "ads.admin.logforwarderconfig.status.success");
               }
            } catch (Exception var15) {
               logger.log(Level.INFO, "", (Throwable)var15);
               config.put("status", "eStatus");
               config.put("statusMsg", "ads.admin.logforwarderconfig.error.error_occured");
            }

            e.put(i, config);
         }

         e = processConfig(e);
         logger.log(Level.INFO, e.toString());
         response.put("configs", e);
         if (!isConfigAllowed) {
            response.put("status", "eStatus");
            response.put("statusMsg", "ads.admin.logforwarderconfig.error.config_not_allowed");
         } else {
            response.put("status", "sStatus");
            response.put("statusMsg", "ads.admin.logforwarderconfig.status.success");
         }

         return response;
      } catch (Exception var16) {
         logger.log(Level.INFO, "", (Throwable)var16);
         return new JSONObject();
      }
   }

   public static JSONObject fetchConfig(JSONObject requestObj) {
      logger.log(Level.INFO, "Inside fetchConfig");
      JSONObject response = new JSONObject();

      try {
         String productName = requestObj.optString("PRODUCT_NAME", null);
         String forwarderName = requestObj.optString("FORWARDER_NAME", null);
         String getEnabledOnly = requestObj.optString("GET_ENABLED_ONLY", null);
         Properties params = null;
         RestAPI restAPI = null;
         new JSONArray();
         JSONArray supportedProducts = null;
         Long productId = null;
         String isLogForwardConfigAllowed = null;
         supportedProducts = getSupportedProducts();
         productId = CommonUtil.getProductId(productName);
         if (supportedProducts.length() == 0) {
            if (!CommonUtil.isProductIntegrated(productName)) {
               setStatusMessage(
                  response,
                  "eStatus",
                  "ads.admin.logforwarderconfig.error.component_not_integrated",
                  CommonUtil.getProductDisplayName(productId),
                  "#/admin?productName=" + CommonUtil.getProductDisplayName(productId)
               );
               return response;
            }

            setStatusMessage(
               response,
               "eStatus",
               "ads.admin.logforwarderconfig.error.component_not_supported",
               CommonUtil.getProductDisplayName(productId),
               CommonUtil.getServicePackUrl(productId)
            );
            return response;
         }

         if (productName != null) {
            try {
               params = new Properties();
               restAPI = new RestAPI();
               if (forwarderName != null) {
                  params.setProperty("FORWARDER_NAME", forwarderName);
               }

               if (getEnabledOnly != null) {
                  params.setProperty("GET_ENABLED_ONLY", getEnabledOnly);
               }

               restAPI.execute(CommonUtil.getProductId(productName), "FETCH_PRODUCT_LOGFORWARD_CONFIG", params);
               JSONObject apiResponse = restAPI.getResponseJSON();
               if (apiResponse.has("ERROR_CODE")) {
                  setStatusMessage(response, "eStatus", apiResponse.optString("ERROR_CODE", null));
               } else {
                  JSONArray productConfigs = apiResponse.getJSONArray("configs");

                  for (int i = 0; i < productConfigs.length(); i++) {
                     JSONObject temp = productConfigs.getJSONObject(i);
                     setStatusMessage(temp, temp.optString("status", null), temp.optString("statusMsg", null));
                     productConfigs.put(i, temp);
                  }

                  isLogForwardConfigAllowed = apiResponse.optString("isLogForwardConfigAllowed", null);
                  response.put("config", productConfigs);
                  setStatusMessage(response, apiResponse.optString("status"), apiResponse.optString("statusMsg"));
               }
            } catch (Exception var14) {
               logger.log(Level.INFO, "", (Throwable)var14);
               setStatusMessage(response, "eStatus", var14.getMessage());
            }
         }
      } catch (Exception var15) {
         logger.log(Level.INFO, "", (Throwable)var15);
      }

      return response;
   }

   public static JSONObject doEnableDisable(JSONObject requestObj) {
      logger.log(Level.INFO, "Inside doEnableDisable");
      JSONObject response = null;

      try {
         String forwarderName = requestObj.optString("FORWARDER_NAME", null);
         String productName = requestObj.optString("PRODUCT_NAME", null);
         String doEnable = requestObj.optString("DO_ENABLE", null);
         Properties params = null;
         RestAPI restAPI = null;
         JSONArray supportedProducts = null;
         Long productId = null;
         supportedProducts = getSupportedProducts();
         productId = CommonUtil.getProductId(productName);
         if (supportedProducts.length() == 0) {
            if (!CommonUtil.isProductIntegrated(productName)) {
               setStatusMessage(
                  response,
                  "eStatus",
                  "ads.admin.logforwarderconfig.error.component_not_integrated",
                  CommonUtil.getProductDisplayName(productId),
                  "#/admin?productName=" + CommonUtil.getProductDisplayName(productId)
               );
               return response;
            }

            setStatusMessage(
               response,
               "eStatus",
               "ads.admin.logforwarderconfig.error.component_not_supported",
               CommonUtil.getProductDisplayName(productId),
               CommonUtil.getServicePackUrl(productId)
            );
            return response;
         }

         response = new JSONObject();
         params = new Properties();
         restAPI = new RestAPI();
         params.setProperty("FORWARDER_NAME", forwarderName);
         params.setProperty("DO_ENABLE", doEnable);
         params.setProperty("RESPONSE_TYPE", "json");
         restAPI.execute(CommonUtil.getProductId(productName), "PRODUCT_LOGFORWARD_ENABLE_DISABLE", params);
         JSONObject apiResponse = restAPI.getResponseJSON();
         if (apiResponse.has("ERROR_CODE")) {
            setStatusMessage(response, "eStatus", apiResponse.optString("ERROR_CODE", null));
         } else {
            response = apiResponse;
            setStatusMessage(apiResponse, apiResponse.optString("status"), apiResponse.optString("statusMsg"));
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
         setStatusMessage(response, "eStatus", var10.getMessage());
      }

      return response;
   }

   public static JSONObject doProductEnableDisable(JSONObject requestObj) {
      logger.log(Level.INFO, "Inside doProductEnableDisable");
      JSONObject response = new JSONObject();
      String isLogForwardConfigAllowed = null;

      try {
         isLogForwardConfigAllowed = CommonUtil.getProductParamValue("IS_LOGFORWARD_CONFIG_ALLOWED");
         if (isLogForwardConfigAllowed == null || isLogForwardConfigAllowed.equalsIgnoreCase("false")) {
            setStatusMessage(response, "eStatus", "ads.admin.logforwarderconfig.error.config_not_allowed");
            return response;
         }

         String forwarderName = requestObj.optString("FORWARDER_NAME", null);
         boolean doEnable = Boolean.parseBoolean(requestObj.optString("DO_ENABLE", null));
         LogForwardHandler logForwardHandler = LogForwardHandler.getInstance();
         logForwardHandler.enableDisableProfiles(new String[]{forwarderName}, doEnable);
         response.put("status", "sStatus");
         response.put("statusMsg", "ads.admin.logforwarderconfig.status.success");
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);

         try {
            response.put("status", "sStatus");
            response.put("statusMsg", "ads.admin.logforwarderconfig.error.error_occured");
         } catch (Exception var7) {
            logger.log(Level.INFO, "", (Throwable)var7);
         }
      }

      return response;
   }

   public static JSONArray getSupportedProducts() throws Exception {
      logger.log(Level.INFO, "Inside getSupportedProducts");

      try {
         JSONArray supportedProducts = new JSONArray();
         List<String> tables = new ArrayList<>();
         Persistence persistence = CommonUtil.getPersistence();
         tables.add("ADSProducts");
         tables.add("ADSFeatures");
         DataObject dO = persistence.get(tables, (Criteria)null);
         Criteria criteria = new Criteria(new Column("ADSFeatures", "IS_ENABLED"), true, 0);
         criteria = criteria.and(new Column("ADSFeatures", "FEATURE_NAME"), "CENTRALIZED_LOGFORWARD_CONFIG", 0);
         Join join = new Join("ADSFeatures", "ADSProducts", new String[]{"PRODUCT_ID"}, new String[]{"PRODUCT_ID"}, 1);
         dO.sortRows("ADSProducts", new SortColumn[]{new SortColumn("ADSProducts", "PRODUCT_ID", true)});
         Iterator iterator = dO.getRows("ADSProducts", criteria, join);

         while (iterator.hasNext()) {
            Row r = (Row)iterator.next();
            if ((CommonUtil.isProductIntegrated((String)r.get("PRODUCT_NAME")) || ((String)r.get("PRODUCT_NAME")).equals(CommonUtil.getProductName()))
               && CommonUtil.isProductActivated((Long)r.get("PRODUCT_ID"))) {
               JSONObject productDetails = new JSONObject();
               logger.log(Level.INFO, "Product name : " + r.get("PRODUCT_NAME"));
               logger.log(Level.INFO, "Product name : " + r.get("PRODUCT_ID"));
               productDetails.put("PRODUCT_NAME", r.get("PRODUCT_NAME"));
               productDetails.put("PRODUCT_ID", r.get("PRODUCT_ID"));
               productDetails.put("TAG_NAME", r.get("TAG_NAME"));
               productDetails.put("DISPLAY_NAME", r.get("DISPLAY_NAME"));
               supportedProducts.put(productDetails);
            }
         }

         return supportedProducts;
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
         throw new Exception(var9.getMessage());
      }
   }

   public static void setStatusMessage(JSONObject result, String statusName, String message, String... params) {
      logger.log(Level.INFO, "Inside setStatusMessage");

      try {
         if (result == null) {
            result = new JSONObject();
         }

         if (message == null) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.error_occured"));
            return;
         }

         if (message.contains("00000006")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.unsupported_version", params));
         } else if (message.contains("00000002")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.service_unavailable", params));
         } else if (message.contains("00000012")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.ssl_handshake_exception", params));
         } else if (message.contains("00000011")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.connection_timed_out", params));
         } else if (message.contains("00000003")) {
            result.put(statusName, "-");
            result.put("DESCRIPTION", getMessage("ads.restapi.error.hskey_auth_failed_description"));
            result.put("ERROR_CODE", "00000003");
         } else if (RestAPIUtil.isAuthorizationFailed(message)) {
            result.put(statusName, getMessage("ads.restapi.error.user_not_authorized", params));
         } else if (message.contains("ads.admin.logforwarderconfig.error.save_config_error")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.save_config_error", params));
         } else if (message.contains("ads.admin.logforwarderconfig.error.no_supported_products_found")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.no_supported_products_found", params));
         } else if (message.contains("ads.admin.logforwarderconfig.error.no_integrated_products_found")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.no_integrated_products_found", params));
         } else if (message.contains("Connection refused")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.service_unavailable", params));
         } else if (message.contains("ads.admin.logforwarderconfig.status.success")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.status.success", params));
         } else if (message.contains("ads.admin.logforwarderconfig.error.fetch_config_error")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.fetch_config_error", params));
         } else if (message.contains("ads.admin.logforwarderconfig.status.save_success")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.status.save_success", params));
         } else if (message.contains("HostNotFoundException")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.host_not_reachable", params));
         } else if (message.contains("ads.admin.logforwarderconfig.error.component_not_integrated")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.component_not_integrated", params));
            logger.log(Level.INFO, result.optString(statusName, null));
         } else if (message.contains("ads.admin.logforwarderconfig.error.component_not_supported")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.component_not_supported", params));
            logger.log(Level.INFO, result.optString(statusName, null) + params[0] + params[1]);
         } else if (message.contains("ads.admin.logforwarderconfig.error.config_not_allowed")) {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.config_not_allowed", params));
         } else {
            result.put(statusName, getMessage("ads.admin.logforwarderconfig.error.error_occured"));
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }
   }

   public static String getMessage(String key, String... params) {
      String value;
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         value = rb.handleGetObject(key, params);
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
         value = key;
      }

      return value;
   }

   public static boolean isLogForwarderConfigured(JSONObject config) {
      logger.log(Level.INFO, "Inside isLogForwarderConfigured");

      try {
         if (config.has("HOST") && config.has("PORT")) {
            return true;
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return false;
   }

   public static JSONArray getEnabledConfig() throws Exception {
      logger.log(Level.INFO, "Inside getEnabledConfig");
      LogForwardHandler logForwardHandler = LogForwardHandler.getInstance();
      JSONArray allConfigs = processConfig(logForwardHandler.getAllConfigs());
      JSONArray configs = new JSONArray();
      JSONObject temp = null;
      boolean isConfigFound = false;

      for (int i = 0; i < allConfigs.length(); i++) {
         temp = (JSONObject)allConfigs.get(i);
         if (temp.getBoolean("IS_ENABLED") == Boolean.TRUE) {
            configs.put(temp);
            isConfigFound = true;
         }
      }

      logger.log(Level.INFO, "Enabled configs :" + configs.toString());
      return !isConfigFound ? new JSONArray() : configs;
   }

   public static JSONArray getDefaultConfig() throws Exception {
      LogForwardHandler logForwardHandler = LogForwardHandler.getInstance();
      JSONArray allConfigs = processConfig(logForwardHandler.getAllConfigs());
      JSONArray configs = new JSONArray();
      int tempCount = 0;
      int index = 0;

      for (int i = 0; i < allConfigs.length(); i++) {
         JSONObject temp = (JSONObject)allConfigs.get(i);
         if (isLogForwarderConfigured(temp)) {
            tempCount++;
            index = i;
         }
      }

      if (tempCount == 1) {
         configs.put(allConfigs.getJSONObject(index));
      } else {
         configs.put(getConfigByName("syslogForward"));
      }

      return configs;
   }

   public static JSONObject getConfigByName(String forwarderName) throws Exception {
      logger.log(Level.INFO, "Inside getConfigByName");
      logger.log(Level.INFO, "Forwarder Name -- >" + forwarderName);
      LogForwardHandler logForwardHandler = LogForwardHandler.getInstance();
      JSONArray allConfigs = processConfig(logForwardHandler.getAllConfigs());
      JSONObject config = new JSONObject();
      boolean isConfigFound = false;

      for (int i = 0; i < allConfigs.length(); i++) {
         config = (JSONObject)allConfigs.get(i);
         if (config.get("FORWARDER_NAME").equals(forwarderName)) {
            isConfigFound = true;
            break;
         }
      }

      return !isConfigFound ? new JSONObject() : config;
   }

   public static void disableAllOtherForwarders(String forwarderName) throws Exception {
      logger.log(Level.INFO, "Inside disableAllOtherForwarders");
      logger.log(Level.INFO, "Forwarder Name -- >" + forwarderName);
      LogForwardHandler logForwardHandler = LogForwardHandler.getInstance();
      JSONArray allConfigs = processConfig(logForwardHandler.getAllConfigs());
      new JSONObject();
      boolean isEnabled = false;
      ArrayList<String> tempList = new ArrayList<>();

      for (int i = 0; i < allConfigs.length(); i++) {
         JSONObject config = (JSONObject)allConfigs.get(i);
         if (!forwarderName.equals((String)config.get("FORWARDER_NAME"))) {
            isEnabled = config.getBoolean("IS_ENABLED");
            if (isEnabled) {
               tempList.add((String)config.get("FORWARDER_NAME"));
            }
         }
      }

      String[] enabledForwarders = new String[tempList.size()];
      logForwardHandler.enableDisableProfiles(tempList.toArray(enabledForwarders), false);
   }

   public static void isValidLogForwarderProfile(String serverAddress, String port, JSONObject configParams) throws Exception {
      try {
         InetAddress serverIpAddress = InetAddress.getByName(serverAddress);
         if (!configParams.optString("protocol").equalsIgnoreCase("udp")) {
            int portNumber = Integer.parseInt(port);
            new Socket(serverIpAddress, portNumber);
         } else if (!serverIpAddress.isReachable(10000)) {
            throw new Exception("DestinationUnreachable");
         }
      } catch (Exception var6) {
         throw new Exception("HostNotFoundException");
      }
   }

   private static JSONArray getSupportedProductVersions() throws Exception {
      logger.log(Level.INFO, "Inside getSupportedProductVersions");
      JSONObject config = null;
      JSONArray configs = new JSONArray();

      try {
         Persistence persistence = CommonUtil.getPersistence();
         List<String> tablesList = new ArrayList<>();
         tablesList.add("ADSProducts");
         tablesList.add("ADSFeatureVersions");
         DataObject dO = persistence.get(
            tablesList, new Criteria(new Column("ADSProducts", "IS_ENABLED"), true, 0).and(new Column("ADSProducts", "IS_PRIMARY_PRODUCT"), true, 0)
         );
         Criteria criteria = new Criteria(new Column("ADSFeatureVersions", "FEATURE_NAME"), "CENTRALIZED_LOGFORWARD_CONFIG", 0);
         dO.sortRows("ADSFeatureVersions", new SortColumn[]{new SortColumn("ADSFeatureVersions", "PRODUCT_ID", true)});
         Iterator iterator = dO.getRows("ADSFeatureVersions", criteria);
         Row r = null;

         while (iterator.hasNext()) {
            r = (Row)iterator.next();
            config = new JSONObject();
            config.put("PRODUCT_ID", r.get("PRODUCT_ID"));
            config.put("eStatus", "-");
            config.put("SUPPORTED_BUILD_NO", r.get("SUPPORTED_BUILD_NO"));
            config.put("PRODUCT_NAME", CommonUtil.getProductName(config.optString("PRODUCT_ID", null)));
            config.put("DISPLAY_NAME", CommonUtil.getProductDisplayName(config.getLong("PRODUCT_ID")));
            configs.put(config);
         }

         return configs;
      } catch (Exception var8) {
         throw new Exception(var8.getMessage());
      }
   }

   public static JSONObject canShowSIEM() {
      JSONObject response = new JSONObject();

      try {
         JSONArray supportedProductVersion = getSupportedProductVersions();
         JSONArray supportedProducts = getSupportedProducts();
         if (supportedProducts.length() <= 0 && supportedProductVersion.length() <= 0) {
            response.put("canShowSIEM", "false");
         } else {
            response.put("canShowSIEM", "true");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return response;
   }

   public static void updateAudit(Long productId, String type, String forwarderName) {
      JSONArray allTypeAudit = null;

      try {
         DataObject dO = CommonUtil.getPersistence()
            .get("ADSLogForwardConfigAudit", new Criteria(new Column("ADSLogForwardConfigAudit", "PRODUCT_ID"), productId, 0));
         Row r = dO.getRow("ADSLogForwardConfigAudit");
         if (r == null) {
            JSONObject audit = null;
            allTypeAudit = new JSONArray();
            audit = new JSONObject();
            audit.put("TYPE", type);
            audit.put("USAGE_COUNT", 1L);
            r = new Row("ADSLogForwardConfigAudit");
            allTypeAudit.put(audit);
            r.set("PRODUCT_ID", productId);
            r.set("AUDIT_VALUE", allTypeAudit.toString());
            dO.addRow(r);
         } else {
            JSONObject audit = null;
            Boolean isTypeExist = false;
            allTypeAudit = new JSONArray((String)r.get("AUDIT_VALUE"));

            for (int i = 0; i < allTypeAudit.length(); i++) {
               audit = allTypeAudit.getJSONObject(i);
               if (type.equals(audit.optString("TYPE", null))) {
                  Long count = audit.getLong("USAGE_COUNT");
                  logger.log(Level.INFO, "Count Before : " + count);
                  count = count + 1L;
                  audit.put("USAGE_COUNT", count);
                  logger.log(Level.INFO, "Count After : " + audit.get("USAGE_COUNT"));
                  allTypeAudit.put(i, audit);
                  isTypeExist = true;
                  break;
               }
            }

            if (!isTypeExist) {
               audit = new JSONObject();
               audit.put("TYPE", type);
               audit.put("USAGE_COUNT", 1L);
               allTypeAudit.put(audit);
            }

            r.set("AUDIT_VALUE", allTypeAudit.toString());
            dO.updateRow(r);
         }

         CommonUtil.getPersistence().update(dO);
      } catch (Exception var10) {
         logger.log(Level.INFO, "", var10.getMessage());
      }
   }

   public static String getTrackingAudit() {
      JSONObject allProductAudit = new JSONObject();
      String response = "";

      try {
         JSONArray supportedProducts = getSupportedProducts();
         DataObject dO = CommonUtil.getPersistence().get("ADSLogForwardConfigAudit", (Criteria)null);
         Iterator it = dO.getRows("ADSLogForwardConfigAudit");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String productTagName = CommonUtil.getProductTagName((Long)r.get("PRODUCT_ID"));
            JSONArray audit = new JSONArray((String)r.get("AUDIT_VALUE"));
            allProductAudit.put(productTagName, audit.toString());
         }

         if (allProductAudit.length() > 0) {
            response = allProductAudit.toString();
         } else {
            response = "NA";
         }

         logger.log(Level.INFO, "LOG FORWARD CONFIG AUDIT: " + allProductAudit.toString());
      } catch (Exception var8) {
         logger.log(Level.INFO, "", var8.getMessage());
      }

      return response;
   }

   private static JSONArray processConfig(JSONArray allConfig) {
      try {
         for (int j = 0; j < allConfig.length(); j++) {
            JSONObject config = (JSONObject)allConfig.remove(0);
            JSONObject params = null;
            if (config.has("PARAMS")) {
               params = config.optJSONObject("PARAMS");
            } else {
               params = new JSONObject();
            }

            for (int i = 0; i < LogForwardConstants.CONFIG_PARAMS_KEYS.length; i++) {
               String key = LogForwardConstants.CONFIG_PARAMS_KEYS[i];
               if (config.has(key)) {
                  params.put(key, config.get(key));
                  config.remove(key);
               }
            }

            config.put("PARAMS", params);
            allConfig.put(config);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in processConfig", (Throwable)var6);
      }

      return allConfig;
   }
}
