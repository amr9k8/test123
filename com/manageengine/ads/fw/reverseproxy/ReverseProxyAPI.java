package com.manageengine.ads.fw.reverseproxy;

import com.manageengine.ads.fw.authorization.ModuleAuthProvider;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.ha.HAAPI;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReverseProxyAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile ReverseProxyAPI instance = null;

   public static ReverseProxyAPI getInstance() {
      if (instance == null) {
         synchronized (HAAPI.class) {
            if (instance == null) {
               instance = new ReverseProxyAPI();
            }
         }
      }

      return instance;
   }

   private ReverseProxyAPI() {
   }

   public String getContextBasedConfig(HttpServletRequest request, HttpServletResponse response) {
      CommonUtil.setResponseText(response, ReverseProxyHandler.getContextBasedConfig().toString());
      return null;
   }

   public String getPortBasedConfig(HttpServletRequest request, HttpServletResponse response) {
      CommonUtil.setResponseText(response, ReverseProxyHandler.getPortBasedConfig().toString());
      return null;
   }

   public String getForwardingServerConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject fsConfig = new JSONObject();
         fsConfig.put("CONTEXT_CONFIG", ReverseProxyHandler.getContextBasedConfig());
         fsConfig.put("PORT_CONFIG", ReverseProxyHandler.getPortBasedConfig());
         CommonUtil.setResponseText(response, fsConfig.toString());
      } catch (Exception var4) {
         CommonUtil.setResponseText(response, var4.getMessage());
      }

      return null;
   }

   public String saveConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         this.checkIsRequestFromReverseProxy(request);
         ModuleAuthProvider authProvider = ADSObjectBuilder.getInstance().getModuleAuthProviderImpl();
         if (authProvider.isReverseProxyConfigAllowed(request, "WRITE")) {
            String isPortBased = request.getParameter("IS_PORT_BASED");
            if (isPortBased != null && isPortBased.equalsIgnoreCase("true")) {
               JSONArray configArray = new JSONArray(request.getParameter("CONFIG"));
               CommonUtil.setResponseText(response, ReverseProxyHandler.savePortBasedConfig(configArray).toString());
            } else {
               JSONObject config = new JSONObject(request.getParameter("CONFIG"));
               CommonUtil.setResponseText(response, ReverseProxyHandler.saveConfig(config).toString());
            }

            if (DBSyncModulesContainer.isDBSyncModuleConfigured("ReverseProxyConfig")) {
               DBSyncModulesContainer.synchronizeNow();
            }
         } else {
            this.handleError(response);
         }
      } catch (Exception var6) {
         CommonUtil.setResponseText(response, var6.getMessage());
      }

      return null;
   }

   public String getReverseProxyDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject reverseProxyDetails = new JSONObject();
      JSONObject requestParams = new JSONObject(request.getParameter("params"));

      try {
         String originProductName = requestParams.optString("ORIGIN_PRODUCT_NAME");
         String reverseProxyTag = requestParams.optString("REVERSE_PROXY_TAG", null);
         String accessProductName = requestParams.optString("ACCESS_PRODUCT_NAME");
         if (StringUtil.isNullOrEmpty(reverseProxyTag) && StringUtil.isNullOrEmpty(accessProductName) && StringUtil.isNullOrEmpty(originProductName)) {
            reverseProxyDetails.put("CONTEXT_BASED_CONFIG", ReverseProxyHandler.getContextBasedConfig().getJSONObject("CONFIG"));
         } else {
            reverseProxyDetails = ReverseProxyHandler.getReverseProxyURLDetails(reverseProxyTag, accessProductName);
            ReverseProxyHandler.setReverseProxyTag(accessProductName, originProductName, reverseProxyTag);
         }

         CommonUtil.setResponseText(response, reverseProxyDetails.toString());
      } catch (Exception var8) {
         CommonUtil.setResponseText(response, var8.getMessage());
      }

      return null;
   }

   public String getReverseProxyClientIP(HttpServletRequest request, HttpServletResponse response) {
      String clientIP = null;
      String clientUniqueId = request.getParameter("CLIENT_UNIQUE_ID");

      try {
         clientIP = ReverseProxyHandler.getRPClientIP(clientUniqueId);
         CommonUtil.setResponseText(response, clientIP);
      } catch (Exception var6) {
         CommonUtil.setResponseText(response, var6.getMessage());
      }

      return null;
   }

   public String setEnabled(HttpServletRequest request, HttpServletResponse response) {
      try {
         this.checkIsRequestFromReverseProxy(request);
         ModuleAuthProvider authProvider = ADSObjectBuilder.getInstance().getModuleAuthProviderImpl();
         if (authProvider.isReverseProxyConfigAllowed(request, "WRITE")) {
            String isPortBased = request.getParameter("IS_PORT_BASED");
            Boolean isEnabled = Boolean.parseBoolean(request.getParameter("IS_ENABLED"));
            if (isPortBased != null && isPortBased.equalsIgnoreCase("true")) {
               JSONObject responseJSON = isEnabled ? ReverseProxyHandler.startPortBasedServers() : ReverseProxyHandler.stopPortBasedServers();
               CommonUtil.setResponseText(response, responseJSON.toString());
            } else {
               String configId = request.getParameter("CONFIG_ID");
               CommonUtil.setResponseText(response, ReverseProxyHandler.setEnabled(configId, isEnabled).toString());
            }

            if (DBSyncModulesContainer.isDBSyncModuleConfigured("ReverseProxyConfig")) {
               DBSyncModulesContainer.synchronizeNow();
            }
         } else {
            this.handleError(response);
         }
      } catch (Exception var7) {
         CommonUtil.setResponseText(response, var7.getMessage());
      }

      return null;
   }

   public String startServer(HttpServletRequest request, HttpServletResponse response) {
      try {
         this.checkIsRequestFromReverseProxy(request);
         ModuleAuthProvider authProvider = ADSObjectBuilder.getInstance().getModuleAuthProviderImpl();
         if (authProvider.isReverseProxyConfigAllowed(request, "WRITE")) {
            String isPortBased = request.getParameter("IS_PORT_BASED");
            if (isPortBased != null && isPortBased.equalsIgnoreCase("true")) {
               CommonUtil.setResponseText(response, ReverseProxyHandler.startPortBasedServers().toString());
            } else {
               String configId = request.getParameter("CONFIG_ID");
               CommonUtil.setResponseText(response, ReverseProxyHandler.startServer(configId).toString());
            }
         } else {
            this.handleError(response);
         }
      } catch (Exception var6) {
         CommonUtil.setResponseText(response, var6.getMessage());
      }

      return null;
   }

   public String stopServer(HttpServletRequest request, HttpServletResponse response) {
      try {
         this.checkIsRequestFromReverseProxy(request);
         JSONObject config = new JSONObject(request.getParameter("CONFIG"));
         CommonUtil.setResponseText(response, ReverseProxyHandler.saveConfig(config).toString());
      } catch (Exception var4) {
         CommonUtil.setResponseText(response, var4.getMessage());
      }

      return null;
   }

   private void checkIsRequestFromReverseProxy(HttpServletRequest request) throws Exception {
      if (request.getHeader("ReverseProxy") != null) {
         JSONArray data = new JSONArray();
         data.put(request.getScheme());
         data.put(request.getServerName());
         data.put(request.getLocalPort());
         JSONObject result = new JSONObject();
         result.put("STATUS", "ERROR");
         result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.operation_not_allowed_from_reverseproxy");
         result.put("DATA", data);
         throw new Exception(result.toString());
      }
   }

   private void handleError(HttpServletResponse response) throws Exception {
      JSONObject result = new JSONObject();
      result.put("STATUS", "ERROR");
      result.put("STATUS_MESSAGE", "ads.admin.reverseproxy.auth_error");
      response.sendError(401);
      CommonUtil.setResponseText(response, result.toString());
   }
}
