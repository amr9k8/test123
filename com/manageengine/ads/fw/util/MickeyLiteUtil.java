package com.manageengine.ads.fw.util;

import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MickeyLiteUtil {
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");

   public static Class getServerClass() {
      List<String> classNames = Arrays.asList("com.adventnet.mfw.Server", "com.zoho.mickey.startup.MEServer");
      return getAvailableClass(classNames);
   }

   public static Class getAvailableClass(List<String> classNames) {
      for (String className : classNames) {
         try {
            return Class.forName(className, false, MickeyLiteUtil.class.getClassLoader());
         } catch (ClassNotFoundException var4) {
            LOGGER.log(Level.WARNING, className + " not found in classpath. ", var4.getMessage());
         }
      }

      return null;
   }
}
