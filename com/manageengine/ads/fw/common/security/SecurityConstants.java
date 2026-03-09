package com.manageengine.ads.fw.common.security;

import java.io.File;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SecurityConstants {
   private static final Logger LOGGER = Logger.getLogger(SecurityConstants.class.getName());
   public static final ArrayList<String> WHITELISTEDPATHS = new ArrayList<>();
   public static final String PORT_REGEX = "^[0-9]*$";
   public static final String HOST_NAME_REGEX = "^[a-zA-Z0-9._-]+$";
   public static final String IPV4_PATTERN = "^(([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5])$";

   static {
      try {
         WHITELISTEDPATHS.add(System.getProperty("server.dir") + File.separator);
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Error while getting server path : ", (Throwable)var1);
      }
   }
}
