package org.tanukisoftware.wrapper;

public final class WrapperSystemPropertyUtil {
   public static String getStringProperty(String name, String defaultValue) {
      String val = System.getProperty(name);
      return val == null ? defaultValue : val;
   }

   public static boolean getBooleanProperty(String name, boolean defaultValue) {
      String val = getStringProperty(name, null);
      return val == null ? defaultValue : val.equalsIgnoreCase("TRUE");
   }

   public static int getIntProperty(String name, int defaultValue) {
      String val = getStringProperty(name, null);
      if (val == null) {
         return defaultValue;
      } else {
         try {
            return Integer.parseInt(val);
         } catch (NumberFormatException var4) {
            return defaultValue;
         }
      }
   }

   public static long getLongProperty(String name, long defaultValue) {
      String val = getStringProperty(name, null);
      if (val == null) {
         return defaultValue;
      } else {
         try {
            return Long.parseLong(val);
         } catch (NumberFormatException var5) {
            return defaultValue;
         }
      }
   }

   private WrapperSystemPropertyUtil() {
   }
}
