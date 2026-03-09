package com.manageengine.ads.fw.common.proxy;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ProxyHandler {
   private static final Logger LOGGER = Logger.getLogger(ProxyHandler.class.getName());
   public static final String KEY_USE_IN_RESTAPI = "USE_IN_RESTAPI";
   public static final String KEY_SERVER_NAME = "SERVER_NAME";
   public static final String KEY_USER_NAME = "USER_NAME";
   public static final String KEY_PASSWORD = "PASSWORD";
   public static final String KEY_PORT = "PORT";

   public static JSONObject getProxySettings() {
      try {
         return ObjectFactory.getInstance().getProxyAdapter().getProxySettings();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting proxy settings", (Throwable)var1);
         return new JSONObject();
      }
   }
}
