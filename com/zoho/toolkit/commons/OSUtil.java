package com.zoho.toolkit.commons;

import java.util.Locale;
import lombok.Generated;

public final class OSUtil {
   private static final OSUtil.SimpleOS CURRENT_OS;

   private static OSUtil.SimpleOS simpleOS(String osString) {
      if (osString == null) {
         return OSUtil.SimpleOS.Unknown;
      } else {
         osString = osString.toLowerCase(Locale.ENGLISH);
         if (osString.startsWith("mac")) {
            return OSUtil.SimpleOS.Mac;
         } else if (osString.contains("windows")) {
            return OSUtil.SimpleOS.Windows;
         } else {
            return !osString.contains("solaris") && !osString.contains("linux") && !osString.contains("sunos")
               ? OSUtil.SimpleOS.Unknown
               : OSUtil.SimpleOS.Linux;
         }
      }
   }

   public static OSUtil.SimpleOS currentOS() {
      return CURRENT_OS;
   }

   public static boolean isWindows() {
      return CURRENT_OS == OSUtil.SimpleOS.Windows;
   }

   public static boolean isLinux() {
      return CURRENT_OS == OSUtil.SimpleOS.Linux;
   }

   public static boolean isMac() {
      return CURRENT_OS == OSUtil.SimpleOS.Mac;
   }

   public static boolean isUnix() {
      return isLinux() || isMac();
   }

   @Generated
   private OSUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   static {
      String osString = System.getProperty("os.name").trim().toLowerCase(Locale.ENGLISH);
      CURRENT_OS = simpleOS(osString);
   }

   public static enum SimpleOS {
      Windows,
      Linux,
      Mac,
      Unknown;
   }
}
