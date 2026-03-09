package com.manageengine.ads.fw.onpremise.securityhardening;

import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.zoho.me.security.alert.bean.SecurityAlertDataHandler;
import com.zoho.me.security.alert.common.AlertCommonData;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class SecurityAdvisoryImpl implements SecurityAlertDataHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public AlertCommonData getCommanData() {
      return new AlertCommonData(CommonUtil.getProductTagName());
   }

   public boolean allowUserToUpdate(HttpServletRequest request) {
      boolean allowUserToUpdate = false;

      try {
         allowUserToUpdate = UserHandler.isAdmin();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "", (Throwable)var4);
      }

      return allowUserToUpdate;
   }

   public Properties getProxy() {
      JSONObject proxySettings = ProxyHandler.getProxySettings();
      Properties proxyProperties = null;
      if (proxySettings != null && !proxySettings.isEmpty()) {
         proxyProperties = new Properties();
         String serverName = (String)proxySettings.get("SERVER_NAME");
         String serverPort = (String)proxySettings.get("PORT");
         proxyProperties.setProperty("host", serverName);
         proxyProperties.setProperty("port", serverPort);
         if (proxySettings.has("USER_NAME")) {
            String username = (String)proxySettings.get("USER_NAME");
            String password = (String)proxySettings.get("PASSWORD");
            proxyProperties.setProperty("username", username);
            proxyProperties.setProperty("password", password);
         }
      }

      return proxyProperties;
   }
}
