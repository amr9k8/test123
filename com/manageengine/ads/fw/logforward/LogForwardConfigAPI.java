package com.manageengine.ads.fw.logforward;

import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class LogForwardConfigAPI {
   private static final Logger LOGGER = Logger.getLogger(LogForwardConfigAPI.class.getName());
   private static volatile LogForwardConfigAPI instance = null;

   private LogForwardConfigAPI() {
   }

   public static LogForwardConfigAPI getInstance() {
      if (instance == null) {
         synchronized (LogForwardConfigAPI.class) {
            if (instance == null) {
               instance = new LogForwardConfigAPI();
            }
         }
      }

      return instance;
   }

   public String saveConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         new JSONObject();
         JSONObject requestObj = JSONUtil.convertRequestToJSON(request);
         JSONObject e = LogForwardConfigHandler.saveConfig(requestObj);
         CommonUtil.setResponseText(response, e.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while saving configuraiton", (Throwable)var5);
      }

      return null;
   }

   public String saveProductConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         new JSONObject();
         JSONObject requestObj = JSONUtil.convertRequestToJSON(request);
         JSONObject e = LogForwardConfigHandler.saveProductConfig(requestObj);
         CommonUtil.setResponseText(response, e.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while saving product config: ", (Throwable)var5);
      }

      return null;
   }

   public String getAllProductEnabledConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         new JSONObject();
         JSONObject e = LogForwardConfigHandler.getAllProductEnabledConfig();
         CommonUtil.setResponseText(response, e.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting enabled configs: ", (Throwable)var4);
      }

      return null;
   }

   public String fetchConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         new JSONObject();
         JSONObject requestObj = JSONUtil.convertRequestToJSON(request);
         JSONObject e = LogForwardConfigHandler.fetchConfig(requestObj);
         CommonUtil.setResponseText(response, e.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while fetching config: ", (Throwable)var5);
      }

      return null;
   }

   public String fetchProductConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         new JSONObject();
         JSONObject requestObj = JSONUtil.convertRequestToJSON(request);
         JSONObject e = LogForwardConfigHandler.fetchProductConfig(requestObj);
         CommonUtil.setResponseText(response, e.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while fetching product config: ", (Throwable)var5);
      }

      return null;
   }

   public String doEnableDisable(HttpServletRequest request, HttpServletResponse response) {
      try {
         new JSONObject();
         JSONObject requestObj = JSONUtil.convertRequestToJSON(request);
         JSONObject e = LogForwardConfigHandler.doEnableDisable(requestObj);
         CommonUtil.setResponseText(response, e.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while enabling or disabling LF: ", (Throwable)var5);
      }

      return null;
   }

   public String doProductEnableDisable(HttpServletRequest request, HttpServletResponse response) {
      try {
         new JSONObject();
         JSONObject requestObj = JSONUtil.convertRequestToJSON(request);
         JSONObject e = LogForwardConfigHandler.doProductEnableDisable(requestObj);
         CommonUtil.setResponseText(response, e.toString());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while enabling or disabling LF: ", (Throwable)var5);
      }

      return null;
   }

   public String canShowSIEM(HttpServletRequest request, HttpServletResponse response) {
      try {
         new JSONObject();
         JSONObject e = LogForwardConfigHandler.canShowSIEM();
         CommonUtil.setResponseText(response, e.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while checking show SIEM: ", (Throwable)var4);
      }

      return null;
   }
}
