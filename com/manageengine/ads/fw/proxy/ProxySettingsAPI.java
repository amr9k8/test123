package com.manageengine.ads.fw.proxy;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ProxySettingsAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile ProxySettingsAPI instance = null;

   private ProxySettingsAPI() {
   }

   public static ProxySettingsAPI getInstance() {
      if (instance == null) {
         synchronized (ProxySettingsAPI.class) {
            if (instance == null) {
               instance = new ProxySettingsAPI();
            }
         }
      }

      return instance;
   }

   public String proxySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject proxyStatus = new JSONObject();

      try {
         ProxyHandler.setProxySettings(request);
         proxyStatus.put("sSTATUS", rb.getString("ads.admin.server_settings.proxy_settings.success"));
      } catch (Exception var6) {
         proxyStatus.put("eSTATUS", rb.getString("ads.admin.server_settings.proxy_settings.fail"));
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, proxyStatus.toString());
      return null;
   }

   public String testConnection(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject proxySettings = new JSONObject();
      JSONObject proxyStatus = new JSONObject();

      try {
         proxySettings.put("SERVER_NAME", request.getParameter("SERVER_NAME"));
         proxySettings.put("PORT", request.getParameter("PORT"));
         proxySettings.put("USER_NAME", request.getParameter("USER_NAME"));
         proxySettings.put("PASSWORD", request.getParameter("PASSWORD"));
         ProxyHandler.testConnection(proxySettings);
         proxyStatus.put("sSTATUS", rb.getString("ads.admin.server_settings.proxy_settings.server_up"));
      } catch (Exception var8) {
         if (var8 instanceof IllegalArgumentException) {
            boolean isAuthRequired = var8.getMessage() == null;
            proxyStatus.put(
               "eSTATUS",
               isAuthRequired
                  ? rb.getString("ads.admin.server_settings.proxy_settings.authentication_required")
                  : rb.getString("ads.common.error.invalid_credential")
            );
         } else {
            proxyStatus.put("eSTATUS", rb.getString("ads.admin.server_settings.proxy_settings.server_down"));
         }

         out.log(Level.INFO, " ", (Throwable)var8);
      }

      CommonUtil.setResponseText(response, proxyStatus.toString());
      return null;
   }

   public String getProxySettings(HttpServletRequest request, HttpServletResponse response) throws IOException {
      CommonUtil.setResponseJSON(response, getSettings().toString());
      return null;
   }

   public static JSONObject getSettings() {
      JSONObject proxySettings = new JSONObject();

      try {
         proxySettings = ProxyHandler.getProxySettings();
         proxySettings.remove("PASSWORD");
         if (proxySettings.has("SERVER_NAME")) {
            proxySettings.put("ENABLE_PROXY", true);
         } else {
            proxySettings.put("ENABLE_PROXY", false);
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return proxySettings;
   }
}
