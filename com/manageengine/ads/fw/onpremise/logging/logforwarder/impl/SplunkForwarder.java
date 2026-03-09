package com.manageengine.ads.fw.onpremise.logging.logforwarder.impl;

import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.onpremise.logging.logforwarder.LogForwardInterface;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class SplunkForwarder implements LogForwardInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public boolean sendMessage(HashMap msg, HashMap config) {
      String sendData = this.formatMessage(msg, config);
      return this.sendMessage(sendData, config);
   }

   @Override
   public boolean sendMessage(HashMap msg, HashMap config, Long time) {
      String sendData = this.formatMessage(msg, config, time);
      return this.sendMessage(sendData, config);
   }

   private boolean sendMessage(String sendData, HashMap config) {
      String splunkUrl = "";
      String splunkAuthorizationHeader = "";
      boolean successResponse = true;

      try {
         String result = "";
         splunkAuthorizationHeader = (String)config.get("authenticationToken");
         splunkUrl = (String)config.get("postURL");
         if (splunkUrl.equals("") || splunkAuthorizationHeader.equals("")) {
            throw new Exception("INVALID_SPLUNK_CONFIG");
         }

         Properties requestHeaders = new Properties();
         requestHeaders.put("Authorization", "Splunk " + splunkAuthorizationHeader);
         Properties params = new Properties();
         params.put("header", requestHeaders);
         params.put("rawPayLoad", sendData);
         params.put("method", "post");
         result = RestAPIUtil.getConnectionResult(splunkUrl, params);
         if (!result.equalsIgnoreCase("Success")) {
            successResponse = false;
         }
      } catch (Exception var9) {
         logger.log(Level.FINE, "SplunkForwarder.sendMessage", (Throwable)var9);
         successResponse = false;
      }

      return successResponse;
   }

   @Override
   public String formatMessage(HashMap msg, HashMap config) {
      try {
         HashMap<String, String> sendData = new HashMap<>();
         sendData.put("event", this.makeJSONMessage(msg));
         return this.makeJSONMessage(sendData);
      } catch (JSONException var4) {
         Logger.getLogger(SplunkForwarder.class.getName()).log(Level.SEVERE, "SplunkForwarder.formatMessage", (Throwable)var4);
         return null;
      }
   }

   @Override
   public String formatMessage(HashMap msg, HashMap config, Long time) {
      try {
         HashMap<String, String> sendData = new HashMap<>();
         sendData.put("event", this.makeJSONMessage(msg));
         sendData.put("time", time.toString());
         return this.makeJSONMessage(sendData);
      } catch (JSONException var5) {
         Logger.getLogger(SplunkForwarder.class.getName()).log(Level.SEVERE, "SplunkForwarder.formatMessage", (Throwable)var5);
         return null;
      }
   }

   private String makeJSONMessage(HashMap<String, String> map) {
      String retVal = "";

      try {
         retVal = new JSONObject(map).toString();
      } catch (Exception var4) {
         Logger.getLogger(SplunkForwarder.class.getName()).log(Level.SEVERE, "SplunkForwarder.makeJSONMessage", (Throwable)var4);
      }

      return retVal;
   }
}
