package com.zoho.waf.internal.util;

import com.zoho.waf.util.AccountsImplUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class SASConfigUtil {
   private static final Logger LOGGER = Logger.getLogger(SASConfigUtil.class.getName());
   private static Class<?> sasConfigProviderClass = null;

   public static boolean isLoaded() {
      return sasConfigProviderClass != null;
   }

   public static Object getString(String configName) {
      if (isLoaded()) {
         try {
            return sasConfigProviderClass.getMethod("getString", String.class).invoke(null, configName);
         } catch (IllegalArgumentException | SecurityException | ReflectiveOperationException var2) {
            LOGGER.log(
               Level.SEVERE, "Config \"{0}\" read from the SAS Configuration Provider failed with exception: {1}", new Object[]{configName, var2.getMessage()}
            );
         }
      }

      return null;
   }

   static {
      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      String ceClassName = "com.zoho.conf.Configuration";

      try {
         sasConfigProviderClass = cl.loadClass(ceClassName);
         LOGGER.log(Level.WARNING, "SAS Configuration Provider Class Loaded Successfully. Class Name : {0} ", new Object[]{ceClassName});
      } catch (ClassNotFoundException var3) {
         LOGGER.log(
            Level.WARNING,
            "SAS Configuration Provider Class Not Loaded. isIAM : {1} , Class Name : {2} , Exception {3}",
            new Object[]{AccountsImplUtil.isIAMSupported(), ceClassName, var3}
         );
      }
   }
}
