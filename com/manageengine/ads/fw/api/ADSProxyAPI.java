package com.manageengine.ads.fw.api;

import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.proxy.ProxySettingsAPI;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSProxyAPI {
   private static ADSProxyAPIErrorHandler errorHandler = new ADSProxyAPIErrorHandler();
   private static Logger logger = Logger.getLogger(ADSProxyAPI.class.getName());
   private static volatile ADSProxyAPI instance = null;

   public static ADSProxyAPI getInstance() {
      if (instance == null) {
         synchronized (ADSProxyAPI.class) {
            if (instance == null) {
               instance = new ADSProxyAPI();
            }
         }
      }

      return instance;
   }

   public void getSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject proxySettings = ProxySettingsAPI.getSettings();
      proxySettings.remove("UNIQUE_ID");
      proxySettings.remove("USE_IN_RESTAPI");
      CommonUtil.setResponseJSON(response, proxySettings.toString());
   }

   public void updateSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject params = parseDetails(request);

      try {
         validateUpdateParams(params);
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
         CommonUtil.setResponseJSON(response, errorHandler.getErrorResponse(var7.getMessage()).toString());
         return;
      }

      if (Boolean.valueOf(params.optString("ENABLE_PROXY", "false"))) {
         try {
            ProxyHandler.testConnection(params);
         } catch (Exception var8) {
            logger.log(Level.INFO, " ", (Throwable)var8);
            if (var8 instanceof IllegalArgumentException) {
               boolean isAuthRequired = var8.getMessage() == null;
               CommonUtil.setResponseJSON(
                  response, isAuthRequired ? errorHandler.getErrorResponse("PS001").toString() : errorHandler.getErrorResponse("CE003").toString()
               );
            } else {
               CommonUtil.setResponseJSON(response, errorHandler.getErrorResponse("PS002").toString());
            }

            return;
         }
      }

      try {
         ProxyHandler.setProxySettings(params);
         JSONObject result = new JSONObject();
         result.put("STATUS", "SUCCESS");
         Thread dbSyncThread = new Thread() {
            @Override
            public void run() {
               try {
                  String moduleName = "ADSProxySettings";
                  DBSyncModulesContainer.publishExistingData(moduleName);
                  DBSynchronizer.syncWithSubscribers();
               } catch (Exception var2) {
                  ADSProxyAPI.logger.log(Level.INFO, "Unable to perform DBSync ", (Throwable)var2);
               }
            }
         };
         dbSyncThread.start();
         CommonUtil.setResponseJSON(response, result.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
         CommonUtil.setResponseJSON(response, errorHandler.getErrorResponse("PS003").toString());
      }
   }

   private static void validateUpdateParams(JSONObject proxySettings) throws Exception {
      String enable = proxySettings.optString("ENABLE_PROXY", "");
      enable = !enable.equalsIgnoreCase("true") && !enable.equalsIgnoreCase("false") ? "" : enable;
      String port = proxySettings.optString("PORT", "");
      String serverName = proxySettings.optString("SERVER_NAME", "");
      if (!enable.isEmpty() && (!enable.equalsIgnoreCase("true") || !serverName.isEmpty() && !port.isEmpty())) {
         if (enable.equalsIgnoreCase("false")) {
            proxySettings.put("SERVER_NAME", "");
            proxySettings.put("PORT", "");
         }

         if (!proxySettings.has("USER_NAME")) {
            proxySettings.put("USER_NAME", "");
         }

         if (!proxySettings.has("PASSWORD")) {
            proxySettings.put("PASSWORD", "");
         }
      } else {
         throw new Exception("CE001");
      }
   }

   private static JSONObject parseDetails(HttpServletRequest request) throws JSONException {
      JSONObject params = new JSONObject();
      if (request.getParameter("PROXY_SETTINGS") != null) {
         params = new JSONObject(request.getParameter("PROXY_SETTINGS"));
      }

      return params;
   }
}
