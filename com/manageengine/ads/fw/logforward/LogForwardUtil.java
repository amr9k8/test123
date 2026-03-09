package com.manageengine.ads.fw.logforward;

import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.api.RestAPI;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogForwardUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String propFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "logforwarding.properties";
   private static String jsonFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "log-forwarding.json";

   public static void addSyslogForwardConfigurations(JSONObject requestObj) throws Exception {
      JSONObject serverDetails = new JSONObject();
      if (requestObj.optBoolean("IS_UPDATE", false)) {
         String forwarderName = requestObj.optString("TAGNAME") + "Forward";
         HashMap configMap = LogForwardHandler.getInstance().getLogForwarderConfig(forwarderName);
         serverDetails.put("protocol", configMap.get("protocol"));
         serverDetails.put("PORT", configMap.get("PORT"));
         serverDetails.put("HOST", configMap.get("HOST"));
      } else {
         serverDetails = getLogForwardingDetails(requestObj);
      }

      addSyslogLogForwarderProfile(serverDetails, requestObj);
   }

   public static void addSyslogLogForwarderProfile(JSONObject serverDetails, JSONObject requestObj) throws Exception {
      String tagName = requestObj.optString("TAGNAME");
      if (serverDetails != null) {
         serverDetails.put("FORWARDER_NAME", tagName + "Forward");
         serverDetails.put("FORWARDER_CLASS", requestObj.optString("FORWARDER_CLASS"));
         serverDetails.put("TYPE", tagName);
         serverDetails.put("IS_DEFAULT", false);
         serverDetails.put("IS_ENABLED", true);
         serverDetails.put("SAVE_AS_FILE", requestObj.optBoolean("SAVE_AS_FILE"));
         JSONObject params = new JSONObject();
         params.put("protocol", serverDetails.getString("protocol"));
         params.put("CATEGORIES", new JSONObject(requestObj.optString("CATEGORIES")));
         params.put("PRODUCT_NAME", requestObj.optString("PRODUCT_NAME"));
         params.put("severity", requestObj.optString("severity"));
         params.put("version", "");
         params.put("keyValueSeparator", ":");
         params.put("keyPrefix", " ");
         params.put("valueSuffix", " ");
         serverDetails.put("PARAMS", params);
         HashMap configMap = LogForwardHandler.getInstance().getLogForwarderConfig(tagName + "Forward");
         if (configMap != null) {
            serverDetails.put("CONFIG_ID", Long.parseLong((String)configMap.get("CONFIG_ID")));
         }

         LogForwardHandler.getInstance().setLogForwarderProfile(serverDetails);
      } else {
         logger.log(Level.SEVERE, "LogForwardUtil.addSyslogLogForwarderProfile", "Error during log-forwarding settings fetch from " + tagName);
      }
   }

   public static JSONObject getLogForwardingDetails(JSONObject request) throws Exception {
      String username = request.optString("USERNAME");
      String password = request.optString("PASSWORD");
      JSONObject requestParams = request.optJSONObject("REQUEST_PARAMS");
      StringBuilder params = new StringBuilder();
      if (!username.isEmpty() && !password.isEmpty()) {
         byte[] paramBytes = username.getBytes();
         username = Base64.encodeBase64URLSafeString(paramBytes);
         paramBytes = password.getBytes();
         password = Base64.encodeBase64URLSafeString(paramBytes);
      }

      if (requestParams != null) {
         JSONArray keys = requestParams.names();

         for (int i = 0; i < keys.length(); i++) {
            String paramKey = keys.getString(i);
            params.append("&" + paramKey + "=" + requestParams.get(paramKey));
         }
      }

      String url = CommonUtil.constructURL(request).toString();
      String authorizationParams = "username=" + username + "&password=" + password;
      Properties requestHeaders = new Properties();
      requestHeaders.setProperty("Authorization", authorizationParams);
      JSONObject testConnectionJSON = new JSONObject();
      testConnectionJSON.put("PROTOCOL", request.optString("PROTOCOL").toLowerCase());
      testConnectionJSON.put("HOST", request.optString("HOST"));
      testConnectionJSON.put("PORT", request.optString("PORT"));
      JSONObject serverDetails = new JSONObject();
      if (JumpToHandler.testConnection(testConnectionJSON, false)) {
         String responseText = RestAPIUtil.getConnectionResult(url, params.toString(), requestHeaders, RestAPI.HTTPMethod.POST.toString());
         JSONObject responseJSON = new JSONObject(responseText);
         if (responseJSON.has("ERROR_CODE") && responseJSON.has("STATUS_MESSAGE")) {
            throw new Exception(responseJSON.optString("STATUS_MESSAGE"));
         }

         serverDetails = responseJSON.optJSONObject("response");
      }

      return serverDetails;
   }

   public static void updateToProps() {
      try {
         JSONObject configMap = null;
         File jsonFile = new File(jsonFileName);
         if (jsonFile.exists()) {
            BufferedReader br = new BufferedReader(new FileReader(jsonFile));
            String forwarderInstanceRow = br.readLine();
            br.close();
            if (forwarderInstanceRow != null && !forwarderInstanceRow.equals("{}")) {
               if (forwarderInstanceRow.contains("com.manageengine.ads.fw.logforward.impl.SyslogForwarder")) {
                  forwarderInstanceRow = forwarderInstanceRow.replace(
                     "com.manageengine.ads.fw.logforward.impl.SyslogForwarder", "com.manageengine.ads.fw.onpremise.logging.logforwarder.impl.SyslogForwarder"
                  );
               }

               configMap = new JSONObject(forwarderInstanceRow);
               Iterator<String> it = configMap.keys();
               Properties props = new Properties();
               File confFile = new File(propFileName);
               if (!confFile.exists()) {
                  confFile.createNewFile();
               } else {
                  InputStream in = new FileInputStream(confFile);
                  props.load(in);
                  in.close();
               }

               while (it.hasNext()) {
                  JSONObject config = configMap.getJSONObject(it.next());
                  String forwarderName = config.optString("FORWARDER_NAME");
                  if (props.get("FORWARDERS") != null && !props.get("FORWARDERS").equals("")) {
                     props.put("FORWARDERS", props.get("FORWARDERS") + "," + forwarderName);
                  } else {
                     props.put("FORWARDERS", forwarderName);
                  }

                  updateToProps(config, forwarderName, props);
               }

               FileOutputStream propFile = null;

               try {
                  propFile = new FileOutputStream(confFile);
                  propFile.write("".getBytes());
                  props.store(propFile, null);
                  propFile.close();
                  if (jsonFile.exists()) {
                     jsonFile.delete();
                  }
               } catch (Exception var18) {
                  logger.log(Level.SEVERE, "Exception while updating to properties file");
               } finally {
                  try {
                     propFile.close();
                  } catch (Exception var17) {
                     logger.log(Level.SEVERE, "Exception while closing output stream");
                  }
               }
            } else {
               jsonFile.delete();
            }
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception while updating log-forwarding JSON file configuration to properties file configuration: ", (Throwable)var20);
      }
   }

   private static void updateToProps(JSONObject config, String forwarderName, Properties props) throws Exception {
      Iterator<?> it = config.keys();

      while (it.hasNext()) {
         String key = (String)it.next();
         if (!key.equals("PARAMS") && !key.equals("CATEGORIES")) {
            props.put(forwarderName + "_" + key, config.optString(key));
         } else {
            JSONObject paramObj = config.optJSONObject(key);
            updateToProps(paramObj, forwarderName, props);
         }
      }
   }
}
