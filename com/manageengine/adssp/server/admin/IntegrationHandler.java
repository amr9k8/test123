package com.manageengine.adssp.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIKey;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.logforward.LogForwardHandler;
import com.manageengine.ads.fw.logforward.LogForwardUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IntegrationHandler {
   public static final long TICKET_GENERATION_ID = 21L;
   public static final String HOST = "HOST";
   public static final String PORT = "PORT";
   public static final String PROTOCOL = "PROTOCOL";
   public static final String CONTEXT = "CONTEXT";
   public static final String PRODUCT_NAME = "PRODUCT_NAME";
   public static final String PRODUCT_ID = "PRODUCT_ID";
   public static final HashMap ME_PRODUCTS = new HashMap<String, String>() {
      {
         this.put("admp", "ManageEngine ADManager Plus");
         this.put("sdp", "ManageEngine ServiceDesk Plus");
         this.put("ela", "ManageEngine EventLog Analyzer");
         this.put("sdp-cloud", "ManageEngine ServiceDesk Plus Cloud");
      }
   };
   private static Logger logger = Logger.getLogger(IntegrationHandler.class.getName());

   public static String saveSyslogSettings(JSONObject requestObj) {
      String message = "adssp.admin.general.server_settgs.success_updated";

      try {
         JSONObject syslogData = new JSONObject();
         if (requestObj.has("CONFIG_ID")) {
            syslogData.put("CONFIG_ID", requestObj.get("CONFIG_ID"));
         }

         boolean isEnabled = requestObj.optBoolean("IS_ENABLED", true);
         if (!isEnabled) {
            if (requestObj.has("CONFIG_ID")) {
               LogForwardHandler.getInstance().disableLogForwarderProfile(requestObj.getLong("CONFIG_ID"));
            }
         } else {
            syslogData.put("IS_ENABLED", Boolean.valueOf(requestObj.optString("IS_ENABLED", "true")));
            syslogData.put("FORWARDER_NAME", "syslogForward");
            syslogData.put("FORWARDER_CLASS", "com.manageengine.ads.fw.onpremise.logging.logforwarder.impl.SyslogForwarder");
            syslogData.put("TYPE", "syslog");
            syslogData.put("IS_DEFAULT", "true");
            String[] syslogParams = new String[]{"HOST", "PORT"};

            for (int i = 0; i < syslogParams.length; i++) {
               if (requestObj.has(syslogParams[i])) {
                  syslogData.put(syslogParams[i], requestObj.get(syslogParams[i]));
               }
            }

            JSONObject syslogObj = new JSONObject();
            String[] syslogSubParams = new String[]{
               "severity",
               "hostNameSeparator",
               "keyValueSeparator",
               "valueSuffix",
               "version",
               "keyPrefix",
               "protocol",
               "cefVersion",
               "cefDeviceVendor",
               "cefDeviceVersion",
               "cefDeviceEventClassId",
               "cefEventDescription",
               "cefSeverity"
            };

            for (int ix = 0; ix < syslogSubParams.length; ix++) {
               if (requestObj.has(syslogSubParams[ix])) {
                  syslogObj.put(syslogSubParams[ix], requestObj.get(syslogSubParams[ix]));
               }
            }

            syslogData.put("PARAMS", syslogObj);
            LogForwardHandler.getInstance().setLogForwarderProfile(syslogData);
            requestObj.put("CONFIG_ID", syslogData.optString("CONFIG_ID", null));
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var8);
         message = var8.getMessage().contains("HostNotFoundException") ? "adssp.admin.integration.destination_unreachable" : var8.getMessage();
      }

      return message;
   }

   public static void fillSyslogSettings(JSONObject responseObj) {
      try {
         JSONArray allProviders = LogForwardHandler.getInstance().getAllConfigs();

         for (int i = 0; i < allProviders.length(); i++) {
            JSONObject allProviderObject = allProviders.getJSONObject(i);
            if ("syslog".equalsIgnoreCase(allProviderObject.optString("TYPE", null))) {
               responseObj.put("IS_ENABLED", allProviderObject.getBoolean("IS_ENABLED"));
               responseObj.put("HOST", allProviderObject.optString("HOST", null));
               responseObj.put("PORT", allProviderObject.optString("PORT", null));
               responseObj.put("CONFIG_ID", allProviderObject.optString("CONFIG_ID", null));
               String[] syslogParamsKey = new String[]{
                  "protocol",
                  "hostNameSeparator",
                  "valueSuffix",
                  "keyPrefix",
                  "severity",
                  "keyValueSeparator",
                  "version",
                  "cefVersion",
                  "cefDeviceVendor",
                  "cefDeviceVersion",
                  "cefDeviceEventClassId",
                  "cefEventDescription",
                  "cefSeverity"
               };

               for (String key : syslogParamsKey) {
                  if (allProviderObject.has(key)) {
                     responseObj.put(key, allProviderObject.optString(key, null));
                  }
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var9);
      }
   }

   public static String saveSplunkSettings(JSONObject requestObj) {
      String message = "adssp.admin.general.server_settgs.success_updated";

      try {
         JSONObject splunkData = new JSONObject();
         if (requestObj.has("CONFIG_ID")) {
            splunkData.put("CONFIG_ID", requestObj.get("CONFIG_ID"));
         }

         boolean isEnabled = requestObj.optBoolean("IS_ENABLED", true);
         if (!isEnabled) {
            if (requestObj.has("CONFIG_ID")) {
               LogForwardHandler.getInstance().disableLogForwarderProfile(requestObj.getLong("CONFIG_ID"));
            }
         } else {
            splunkData.put("IS_ENABLED", isEnabled);
            splunkData.put("FORWARDER_NAME", "splunkForward");
            splunkData.put("FORWARDER_CLASS", "com.manageengine.ads.fw.onpremise.logging.logforwarder.impl.SplunkForwarder");
            splunkData.put("TYPE", "splunk");
            splunkData.put("IS_DEFAULT", "true");
            String[] splunkParams = new String[]{"HOST", "PORT"};

            for (int i = 0; i < splunkParams.length; i++) {
               if (requestObj.has(splunkParams[i])) {
                  splunkData.put(splunkParams[i], requestObj.get(splunkParams[i]));
               }
            }

            JSONObject splunkObj = new JSONObject();
            String[] splunkSubParams = new String[]{"SSLEnabled", "authenticationToken"};

            for (int ix = 0; ix < splunkSubParams.length; ix++) {
               if (requestObj.has(splunkSubParams[ix])) {
                  splunkObj.put(splunkSubParams[ix], requestObj.get(splunkSubParams[ix]));
               }
            }

            String ssl_enabled = requestObj.optString("SSLEnabled", null);
            String splunkUrl = "";
            if ("true".equalsIgnoreCase(ssl_enabled)) {
               splunkUrl = "https://";
            } else {
               splunkUrl = "http://";
            }

            splunkUrl = splunkUrl + requestObj.optString("HOST", null) + ":" + requestObj.optString("PORT", null) + "/services/collector/event";
            splunkObj.put("postURL", splunkUrl);
            splunkData.put("PARAMS", splunkObj);
            LogForwardHandler.getInstance().setLogForwarderProfile(splunkData);
            requestObj.put("CONFIG_ID", splunkData.optString("CONFIG_ID", null));
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var9);
         message = var9.getMessage().contains("HostNotFoundException") ? "adssp.admin.integration.destination_unreachable" : var9.getMessage();
      }

      return message;
   }

   public static void fillSplunkSettings(JSONObject responseObj) {
      try {
         JSONArray allProviders = LogForwardHandler.getInstance().getAllConfigs();

         for (int i = 0; i < allProviders.length(); i++) {
            JSONObject allProviderObject = allProviders.getJSONObject(i);
            if ("splunk".equalsIgnoreCase(allProviderObject.optString("TYPE", null))) {
               responseObj.put("IS_ENABLED", allProviderObject.getBoolean("IS_ENABLED"));
               responseObj.put("HOST", allProviderObject.optString("HOST", null));
               responseObj.put("PORT", allProviderObject.optString("PORT", null));
               responseObj.put("CONFIG_ID", allProviderObject.optString("CONFIG_ID", null));
               JSONObject splunkParams = new JSONObject();
               splunkParams.put("postURL", allProviderObject.optString("postURL", null));
               splunkParams.put("SSLEnabled", allProviderObject.optString("SSLEnabled", null));
               splunkParams.put("authenticationToken", allProviderObject.optString("authenticationToken", null));
               String[] splunkParamsKey = new String[]{"SSLEnabled"};

               for (int j = 0; j < splunkParamsKey.length; j++) {
                  if (splunkParams.has(splunkParamsKey[j])) {
                     responseObj.put(splunkParamsKey[j], splunkParams.optString(splunkParamsKey[j], null));
                  }
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var7);
      }
   }

   public static void fillELASettings(JSONObject productDetails) {
      try {
         HashMap elaForwardConfig = LogForwardHandler.getInstance().getLogForwarderConfig("ELAForward");
         JSONObject categoriesJSON = new JSONObject((String)elaForwardConfig.get("CATEGORIES"));
         if (!categoriesJSON.getBoolean("ACCESS_LOGS")) {
            categoriesJSON.remove("ACCESS_LOGS");
         }

         if (!categoriesJSON.getBoolean("DEBUG_LOGS")) {
            categoriesJSON.remove("DEBUG_LOGS");
         }

         productDetails.put("CATEGORIES", categoriesJSON);
         Long configId = Long.parseLong((String)elaForwardConfig.get("CONFIG_ID"));
         Criteria criteria = new Criteria(new Column("ELALogForwardConfig", "CONFIG_ID"), configId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ELALogForwardConfig", criteria);
         Iterator iterator = dataObject.getRows("ELALogForwardConfig");
         Row row = (Row)iterator.next();
         productDetails.put("HOST", row.get("HOST"));
         productDetails.put("PORT", row.get("PORT"));
         productDetails.put("PROTOCOL", row.get("PROTOCOL"));
         productDetails.put("USERNAME", row.get("USERNAME"));
      } catch (Exception var8) {
         logger.log(Level.INFO, "IntegrationHandler.fillELASettings", (Throwable)var8);
      }
   }

   public static void saveELASettings(JSONObject requestObj) throws Exception {
      String localHostName = InetAddress.getLocalHost().getHostName();
      JSONObject categoriesJSON = new JSONObject(requestObj.getString("CATEGORIES"));
      if (!categoriesJSON.has("ACCESS_LOGS")) {
         categoriesJSON.put("ACCESS_LOGS", false);
      }

      if (!categoriesJSON.has("DEBUG_LOGS")) {
         categoriesJSON.put("DEBUG_LOGS", false);
      }

      requestObj.put("CATEGORIES", categoriesJSON);
      requestObj.put("TAGNAME", "ELA");
      requestObj.put("PRODUCT_NAME", "ADSSP");
      requestObj.put("FORWARDER_CLASS", "com.manageengine.ads.fw.onpremise.logging.logforwarder.impl.SyslogForwarder");
      requestObj.put("severity", "7");
      requestObj.put("CONTEXT", "/RestAPI");
      requestObj.put("API_URL", "ELAExternalApplicationAPI");
      requestObj.put("SAVE_AS_FILE", true);
      JSONObject requestProperties = new JSONObject();
      requestProperties.put("mTCall", "addMeApplicationByAuthCheck");
      requestProperties.put("APP_NAME", "ADSSP");
      requestProperties.put("DEVICE_NAME", localHostName);
      requestProperties.put("GET_SYSLOG_PORT", true);
      requestProperties.put("RESPONSE_TYPE", "json");
      requestObj.put("REQUEST_PARAMS", requestProperties);

      try {
         checkELAVersion(requestObj, 12322L);
         LogForwardUtil.addSyslogForwardConfigurations(requestObj);
         if (LogForwardHandler.getInstance().getLogForwarderConfig("ELAForward") != null) {
            Long configId = Long.parseLong((String)LogForwardHandler.getInstance().getLogForwarderConfig("ELAForward").get("CONFIG_ID"));
            Row row = new Row("ELALogForwardConfig");
            DataObject obj = CommonUtil.getPersistence(new boolean[0])
               .get("ELALogForwardConfig", new Criteria(Column.getColumn("ELALogForwardConfig", "CONFIG_ID"), configId, 0));
            if (!obj.isEmpty()) {
               row = obj.getRow("ELALogForwardConfig");
            }

            row.set("CONFIG_ID", configId);
            row.set("HOST", requestObj.optString("HOST"));
            row.set("PORT", requestObj.optString("PORT"));
            row.set("PROTOCOL", requestObj.optString("PROTOCOL"));
            row.set("USERNAME", requestObj.optString("USERNAME"));
            row.set("CATEGORIES", requestObj.optString("CATEGORIES"));
            if (obj.isEmpty()) {
               obj.addRow(row);
               CommonUtil.getPersistence(new boolean[0]).add(obj);
            } else {
               obj.updateRow(row);
               CommonUtil.getPersistence(new boolean[0]).update(obj);
            }
         }

         if (ClusterUtil.isClusteringEnabled()) {
            List<String> nodesList = ClusterUtil.getAllNodeHostNames();

            for (int i = 0; i < nodesList.size(); i++) {
               requestObj.getJSONObject("REQUEST_PARAMS").put("DEVICE_NAME", nodesList.get(i));
               LogForwardUtil.getLogForwardingDetails(requestObj);
            }

            HashMap<String, Object> logForwardConfigData = ClusterUtil.constructData("INITIATE_LOG_FORWARDING");
            ClusterManager.getInstance().sendMessage(logForwardConfigData, ClusterUtil.getAllNodeNames());
         }
      } catch (Exception var7) {
         if (var7.getMessage().equals("Unrecognized SSL message, plaintext connection?")) {
            throw new Exception("adssp.admin.integration_settings.ela.alert_invalid_protocol");
         } else {
            throw new Exception(var7.getMessage());
         }
      }
   }

   public static void removeELASettings() throws Exception {
      HashMap configMap = LogForwardHandler.getInstance().getLogForwarderConfig("ELAForward");
      Long configId = Long.parseLong((String)configMap.get("CONFIG_ID"));
      LogForwardHandler.getInstance().removeSyslogConfig(configId);
   }

   private static void checkELAVersion(JSONObject requestObj, Long minBuild) throws Exception {
      StringBuilder url = new StringBuilder(requestObj.optString("PROTOCOL", null))
         .append("://")
         .append(requestObj.optString("HOST", null))
         .append(":")
         .append(requestObj.optString("PORT", null))
         .append("/servlet/GetProductVersion");
      String params = "";
      if (!StringUtil.isEmpty(requestObj.getString("USERNAME")) && !StringUtil.isEmpty("PASSWORD")) {
         params = "USERNAME="
            + URLEncoder.encode(requestObj.getString("USERNAME"), StandardCharsets.UTF_8.name())
            + "&PASSWORD="
            + URLEncoder.encode(requestObj.getString("PASSWORD"), StandardCharsets.UTF_8.name());
      }

      JSONObject versionDetails;
      try {
         String response = RestAPIUtil.getConnectionResult(url.toString(), params);

         try {
            versionDetails = new JSONObject(response);
         } catch (JSONException var7) {
            throw new Exception(response);
         }
      } catch (ConnectException | UnknownHostException var8) {
         throw new Exception("adssp.admin.integration_settings.ela.alert_unknown_host");
      }

      if (versionDetails.has("STATUS_MESSAGE")) {
         throw new Exception(versionDetails.optString("STATUS_MESSAGE"));
      } else if (versionDetails.optString("PRODUCT_NAME", "").equalsIgnoreCase("ManageEngine EventLog Analyzer")) {
         Long buildNo = versionDetails.optLong("BUILD_NUMBER");
         if (buildNo < minBuild) {
            throw new Exception("adssp.admin.integration_settings.ela.alert_lower_version");
         }
      } else {
         throw new Exception("ads.restapi.error.invalid_params");
      }
   }

   public static void handleELALogForwardConfiguration() {
      try {
         DataObject obj = CommonUtil.getPersistence(new boolean[0])
            .get("ADSLogForwardConfig", new Criteria(Column.getColumn("ADSLogForwardConfig", "FORWARDER_NAME"), "ELAForward", 0));
         Row row = obj.getRow("ADSLogForwardConfig");
         if (row != null) {
            DataObject paramObj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0])
               .get(
                  "ADSLogForwardConfigParams",
                  new Criteria(Column.getColumn("ADSLogForwardConfigParams", "CONFIG_ID"), Long.parseLong(row.get("CONFIG_ID").toString()), 0)
               );
            JSONObject logForwardData = new JSONObject();
            List<Object> values = row.getValues();
            List<String> columns = row.getColumns();

            for (int valueIndex = 0; valueIndex < values.size(); valueIndex++) {
               if (values.get(valueIndex) != null) {
                  logForwardData.put(columns.get(valueIndex).toString(), values.get(valueIndex));
               }
            }

            JSONObject params = new JSONObject();
            Iterator it = paramObj.getRows("ADSLogForwardConfigParams");

            while (it.hasNext()) {
               Row s = (Row)it.next();
               if (s.get("PARAM_NAME").equals("CATEGORIES")) {
                  params.put(s.get("PARAM_NAME").toString(), new JSONObject(s.get("PARAM_VALUE").toString()));
               } else {
                  params.put(s.get("PARAM_NAME").toString(), s.get("PARAM_VALUE"));
               }
            }

            logForwardData.put("PARAMS", params);
            logForwardData.put("FORWARDER_NAME", "ELAForward");
            logForwardData.put("SAVE_AS_FILE", true);
            HashMap configMap = LogForwardHandler.getInstance().getLogForwarderConfig("ELAForward");
            if (configMap != null) {
               logForwardData.put("CONFIG_ID", Long.parseLong((String)configMap.get("CONFIG_ID")));
            }

            LogForwardHandler.getInstance().setLogForwarderProfile(logForwardData);
            logger.log(Level.INFO, "ELA log-forward configurations are saved in conf/logforwarding.properties and resumed forwarding");
         } else {
            File syslogConfigFile = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "log-forwarding.json");
            BufferedWriter bw = null;
            if (syslogConfigFile.exists()) {
               try {
                  bw = new BufferedWriter(new FileWriter(syslogConfigFile));
                  bw.write(new JSONObject().toString());
               } catch (IOException var18) {
                  logger.log(Level.SEVERE, "IntegrationHandler.handleELALogForwardConfiguration - IO exception", (Throwable)var18);
               } finally {
                  if (bw != null) {
                     try {
                        bw.close();
                     } catch (IOException var17) {
                        logger.log(Level.WARNING, "IntegrationHandler.handleELALogForwardConfiguration - unable to close writer", (Throwable)var17);
                     }
                  }
               }
            }
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception while handling ELA log forwarding configurations");
      }
   }

   public static void disableSDPTicket() throws DataAccessException {
      UpdateQuery s = new UpdateQueryImpl("PolicyNotifications");
      Criteria c = new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), 21L, 0);
      s.setCriteria(c);
      s.setUpdateColumn("ENABLED", 0);
      CommonUtil.getPersistenceLite().update(s);
      CommonUtil.removeProductParam(CommonUtil.getProductId("ManageEngine ServiceDesk Plus"), "TECHNICIAN_KEY");
   }

   public static JSONArray getAddOnList(ArrayList productList) {
      JSONArray list = new JSONArray();

      try {
         JSONObject integratedProducts = JumpToHandler.getProductSettingsWOP();
         Iterator it = integratedProducts.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject settings = integratedProducts.getJSONObject(key);
            if (settings.has("IS_INTEGRATED")) {
               String integratedProductName = settings.optString("PRODUCT_NAME", null);
               if (productList.contains(integratedProductName)) {
                  JSONObject props = new JSONObject();
                  props.put("PRODUCT_ID", settings.optString("PRODUCT_ID", null));
                  props.put("HOST", settings.optString("HOST", null));
                  props.put("PORT", (Integer)settings.get("PORT"));
                  props.put("PROTOCOL", settings.optString("PROTOCOL", null).toUpperCase());
                  props.put("PRODUCT_NAME", integratedProductName);
                  list.put(props);
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var8);
      }

      return list;
   }

   public static JSONObject getAddOnList(String productName) {
      JSONObject props = new JSONObject();

      try {
         JSONObject integratedProducts = JumpToHandler.getProductSettings(productName);
         Iterator it = integratedProducts.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject settings = integratedProducts.getJSONObject(key);
            if (settings.has("IS_INTEGRATED")) {
               props.put("PRODUCT_ID", settings.optString("PRODUCT_ID", null));
               props.put("HOST", settings.optString("HOST", null));
               props.put("PORT", (Integer)settings.get("PORT"));
               props.put("PROTOCOL", settings.optString("PROTOCOL", null).toUpperCase());
               props.put("PRODUCT_NAME", settings.optString("PRODUCT_NAME", null));
               props.put("CONTEXT", settings.optString("CONTEXT"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var6);
      }

      return props;
   }

   public static boolean addProductDetails(String productName, Properties prop) throws Exception {
      boolean status = false;
      boolean versionCompatable = false;

      try {
         Long productId = productName != null ? CommonUtil.getProductId(productName) : null;
         if (productId != null) {
            JSONObject productSettings = new JSONObject();
            productSettings.put("PRODUCT_ID", productId);
            productSettings.put("PROTOCOL", prop.getProperty("PROTOCOL").toLowerCase());
            productSettings.put("HOST", prop.getProperty("HOST"));
            productSettings.put("PORT", (Integer)prop.get("PORT"));
            if (prop.get("CONTEXT") != null) {
               productSettings.put("CONTEXT", prop.get("CONTEXT"));
            }

            productSettings.put("INTEGRATED_PRODUCT_NAME", CommonUtil.getProductName());
            Boolean isAccessUrl = (Boolean)(prop.containsKey("IS_ACCESS_URL") ? prop.get("IS_ACCESS_URL") : false);
            if ("ManageEngine ADSelfService Plus".equalsIgnoreCase(productName) || JumpToHandler.testConnection(productSettings, false)) {
               if (productName.equalsIgnoreCase("ManageEngine ServiceDesk Plus")) {
                  if (!prop.getProperty("TECHNICIAN_KEY").equalsIgnoreCase("")
                     && !ConnectionHandler.testSDPConnection(productSettings, prop.getProperty("TECHNICIAN_KEY"))) {
                     status = false;
                  } else {
                     JumpToHandler.removeSettings(productName);
                     JumpToHandler.addSettings(productSettings);
                     if (!prop.getProperty("TECHNICIAN_KEY").equalsIgnoreCase("")) {
                        CommonUtil.setProductParamValue(productId.toString(), "TECHNICIAN_KEY", prop.getProperty("TECHNICIAN_KEY"));
                     }

                     status = true;
                  }
               } else if (productName.equalsIgnoreCase("ManageEngine ADManager Plus")) {
                  JSONObject versionDetails = new JSONObject();

                  try {
                     if (!isAccessUrl) {
                        StringBuilder url = new StringBuilder(productSettings.optString("PROTOCOL", null))
                           .append("://")
                           .append(productSettings.optString("HOST", null))
                           .append(":")
                           .append(productSettings.optString("PORT", null))
                           .append("/servlet/GetProductVersion");
                        String params = "";
                        if (!StringUtil.isEmpty(prop.getProperty("USERNAME")) && !StringUtil.isEmpty("PASSWORD")) {
                           params = "USERNAME="
                              + URLEncoder.encode(prop.getProperty("USERNAME"), StandardCharsets.UTF_8.name())
                              + "&PASSWORD="
                              + URLEncoder.encode(prop.getProperty("PASSWORD"), StandardCharsets.UTF_8.name());
                        }

                        try {
                           String responseText = RestAPIUtil.getConnectionResult(url.toString(), params);
                           if ("00007".equalsIgnoreCase(responseText)
                              && !CommonUtil.isSameHost(prop.getProperty("HOST"))
                              && "".equals(prop.getProperty("USERNAME", ""))) {
                              throw new Exception("ads.admin.integration_settings.message.authentication_required");
                           }

                           versionDetails = new JSONObject(responseText);
                        } catch (JSONException var12) {
                           throw new Exception("connection_failed");
                        }
                     }
                  } catch (Exception var13) {
                     if ("ads.admin.integration_settings.message.authentication_required".equalsIgnoreCase(var13.getMessage())) {
                        throw new Exception(var13.getMessage());
                     }

                     logger.log(Level.SEVERE, "Exception occurred during GetProduct version check :", (Throwable)var13);
                  }

                  if (isAccessUrl || versionDetails.has("PRODUCT_NAME") && versionDetails.optString("PRODUCT_NAME", null).equalsIgnoreCase(productName)) {
                     versionCompatable = true;
                     productSettings.put("UPDATE_TYPE", "add");
                     productSettings.put("USERNAME", prop.getProperty("USERNAME", ""));
                     productSettings.put("PASSWORD", prop.getProperty("PASSWORD", ""));
                     productSettings.put("SOURCE_PROTOCOL", prop.getProperty("SOURCE_PROTOCOL"));
                     productSettings.put("SOURCE_SERVER_NAME", prop.getProperty("SOURCE_SERVER_NAME"));
                     productSettings.put("SOURCE_PORT", prop.get("SOURCE_PORT"));
                     productSettings.put("SOURCE_CONTEXT", prop.getProperty("SOURCE_CONTEXT"));
                     updateProductDetails(productSettings, productName);
                     if (!prop.getProperty("USERNAME").equalsIgnoreCase("")) {
                        CommonUtil.setProductParamValue(productId.toString(), "USERNAME", prop.getProperty("USERNAME"));
                     }

                     status = true;
                  }
               } else {
                  JSONObject versionDetails = new JSONObject();

                  try {
                     if (!isAccessUrl) {
                        StringBuilder url = new StringBuilder(productSettings.optString("PROTOCOL", null))
                           .append("://")
                           .append(productSettings.optString("HOST", null))
                           .append(":")
                           .append(productSettings.optString("PORT", null))
                           .append("/servlet/GetProductVersion");
                        versionDetails = new JSONObject(RestAPIUtil.getConnectionResult(url.toString(), ""));
                     }
                  } catch (Exception var11) {
                     logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var11);
                  }

                  if (isAccessUrl || versionDetails.has("PRODUCT_NAME") && versionDetails.optString("PRODUCT_NAME", null).equalsIgnoreCase(productName)) {
                     if (productSettings.has("PASSWORD")) {
                        productSettings.remove("PASSWORD");
                     }

                     JumpToHandler.updateSettings(productSettings);
                     status = true;
                  }
               }
            }
         }

         return status;
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var14);
         if (var14.getMessage().toLowerCase().contains("key_not_found")) {
            throw new Exception(var14.getMessage());
         } else if (var14.getMessage().toLowerCase().contains("access_denied")) {
            throw new Exception(var14.getMessage());
         } else if (var14.getMessage().toLowerCase().contains("connect_refused")) {
            throw new Exception("adssp.admin.settings.connection.config_other_prod_timed_out");
         } else if (versionCompatable
            && var14.getMessage().toLowerCase().contains("ads.admin.integration_settings.message.failed_integrate")
            && "".equals(prop.getProperty("USERNAME", ""))
            && !CommonUtil.isSameHost(prop.getProperty("HOST"))) {
            throw new Exception("ads.admin.integration_settings.message.authentication_required");
         } else {
            throw new Exception(var14.getMessage());
         }
      }
   }

   public static void updateProductDetails(JSONObject details, String productName) throws Exception {
      try {
         Long productId = details.getLong("PRODUCT_ID");
         String protocol = details.optString("PROTOCOL", null);
         String host = details.optString("HOST", null);
         int port = details.getInt("PORT");
         String context = "";
         String updateType = details.has("UPDATE_TYPE") ? details.optString("UPDATE_TYPE", null) : "add";
         String localHostName = InetAddress.getLocalHost().getHostName();
         StringBuilder apiUrl = CommonUtil.constructURL(protocol, host, port, context, "/servlet/UpdateProductDetails");
         Properties params = new Properties();
         params.put("INTEGRATED_PRODUCT_NAME", CommonUtil.getProductName());
         params.put("PROTOCOL", details.optString("SOURCE_PROTOCOL", null));
         params.put("HOST", localHostName);
         params.put("SERVER_NAME", details.optString("SOURCE_SERVER_NAME", null));
         params.put("PORT", details.optString("SOURCE_PORT", null));
         params.put("CONTEXT", details.optString("SOURCE_CONTEXT", null));
         params.put("UPDATE_TYPE", updateType);
         params.put("USERNAME", details.optString("USERNAME", ""));
         params.put("PASSWORD", URLEncoder.encode(details.optString("PASSWORD", ""), "UTF-8"));
         if (ClusterUtil.isClusteringEnabled()) {
            JSONObject props = AccessURLHandler.getAccessURLProperties();
            params.put("HOST", props.optString("SERVER_NAME", null));
         }

         if (!updateType.equalsIgnoreCase("remove")) {
            params.put("EVENTS", DBSyncModulesContainer.getExistingEvents(new String[0]).toString().replaceAll("&", "%26"));
         }

         params.put("HANDSHAKE_KEY", RestAPIKey.getKey());
         Long apiId = RestAPIUtil.getAPIId(productId, "UPDATE_PRODUCT_DETAILS");
         RestAPI api = new RestAPI();
         api.execute(apiId, apiUrl, params);
         String responseText = api.getResponseText();
         if (!responseText.equalsIgnoreCase("Success")) {
            if ("00003000".equals(responseText)) {
               throw new Exception("ads.login.common.error.invalid_login");
            } else if ("00001000".equals(responseText)) {
               throw new Exception("ads.login.authentication_error_no_such_account_configured_for_the_user");
            } else {
               throw new Exception("ads.admin.integration_settings.message.failed_integrate");
            }
         } else {
            if (updateType.equalsIgnoreCase("add")) {
               JumpToHandler.removeSettings(productName);
               if (details.has("PASSWORD")) {
                  details.remove("PASSWORD");
               }

               JumpToHandler.updateSettings(details);
            }

            class Action extends Thread {
               Long productId;

               Action(Long productId) {
                  this.productId = productId;
               }

               @Override
               public void run() {
                  try {
                     try {
                        Thread.sleep(10000L);
                     } catch (InterruptedException var2) {
                        Thread.currentThread().interrupt();
                     }

                     DBSyncModulesContainer.storeSubscriptionDetails(this.productId.toString(), "0");
                     DBSynchronizer db = new DBSynchronizer();
                     db.synchronize(new boolean[0]);
                  } catch (Exception var3) {
                     IntegrationHandler.logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var3);
                  }
               }
            }

            Action acn = new Action(productId);
            acn.start();
         }
      } catch (Exception var15) {
         String errMsg = var15.getMessage() != null ? var15.getMessage() : "ads.admin.integration_settings.message.failed_integrate";
         throw new Exception(errMsg);
      }
   }

   public static boolean deleteAddOnRow(String pdtName) {
      boolean deleted = false;

      try {
         JumpToHandler.removeSettings(pdtName);
         deleted = true;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception occurred :", (Throwable)var3);
      }

      return deleted;
   }
}
