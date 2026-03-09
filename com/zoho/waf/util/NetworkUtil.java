package com.zoho.waf.util;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class NetworkUtil {
   private static final Logger LOGGER = Logger.getLogger(NetworkUtil.class.getName());
   public static final String APP_SERVER_IP = getAppServerIP();

   public static String getAppServerIP() {
      String appServerIP = null;

      try {
         appServerIP = InetAddress.getLocalHost().getHostAddress();
      } catch (UnknownHostException var2) {
         LOGGER.log(Level.WARNING, "Exception occurred while fetching host address.", (Throwable)var2);
      }

      return appServerIP;
   }
}
