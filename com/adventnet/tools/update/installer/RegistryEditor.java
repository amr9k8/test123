package com.adventnet.tools.update.installer;

import com.zoho.tools.util.OSCheckUtil;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;

public class RegistryEditor {
   public static final int HKEY_CURRENT_USER = -2147483647;
   public static final int HKEY_LOCAL_MACHINE = -2147483646;
   public static final int REG_SUCCESS = 0;
   private static final int KEY_ALL_ACCESS = 983103;
   private static final int KEY_READ = 131097;
   private static final int KEY_WRITE_ACCESS = 131078;
   private static final Preferences USER_ROOT = Preferences.userRoot();
   private static final Preferences SYSTEM_ROOT = Preferences.systemRoot();
   private static final Class<? extends Preferences> USER_CLASS = (Class<? extends Preferences>)USER_ROOT.getClass();
   private static Method regOpenKey;
   private static Method regCloseKey;
   private static Method regQueryValueEx;
   private static Method regEnumValue;
   private static Method regQueryInfoKey;
   private static Method regSetValueEx;
   private static final Logger LOGGER = Logger.getLogger(RegistryEditor.class.getName());
   private static final String JAVA_VERSION = System.getProperty("java.version");
   private static final boolean IS_JRE_VERSION_ABOVE_EIGHT = isJREVersionAboveEight();
   private static final boolean IS_JRE_VERSION_ABOVE_FIFTEEN = isJREVersionAboveFifteen();

   private static boolean isJREVersionAboveFifteen() {
      return JAVA_VERSION != null && !JAVA_VERSION.trim().isEmpty() ? Integer.parseInt(JAVA_VERSION.split("\\.")[0]) > 15 : false;
   }

   private static boolean isJREVersionAboveEight() {
      return JAVA_VERSION != null && !JAVA_VERSION.trim().isEmpty() ? Integer.parseInt(JAVA_VERSION.split("\\.")[0]) > 8 : false;
   }

   private RegistryEditor() {
   }

   public static String readString(int hkey, String key, String subKey) throws IllegalArgumentException, IllegalAccessException, InvocationTargetException {
      if (IS_JRE_VERSION_ABOVE_FIFTEEN) {
         LOGGER.log(Level.SEVERE, "JRE version detected : {0}. This utility won't work with JRE 15 & above as of now.", JAVA_VERSION);
         return null;
      } else if (hkey == -2147483646) {
         return readString(SYSTEM_ROOT, hkey, key, subKey);
      } else if (hkey == -2147483647) {
         return readString(USER_ROOT, hkey, key, subKey);
      } else {
         throw new IllegalArgumentException("hkey=" + hkey);
      }
   }

   public static void writeStringValue(int hkey, String key, String subKey, String value) throws IllegalArgumentException, IllegalAccessException, InvocationTargetException {
      if (IS_JRE_VERSION_ABOVE_FIFTEEN) {
         LOGGER.log(Level.SEVERE, "JRE version detected : {0}. This utility won't work with JRE 15 & above as of now.", JAVA_VERSION);
      } else if (hkey == -2147483646) {
         writeStringValue(SYSTEM_ROOT, hkey, key, subKey, value);
      } else {
         if (hkey != -2147483647) {
            throw new IllegalArgumentException("hkey=" + hkey);
         }

         writeStringValue(USER_ROOT, hkey, key, subKey, value);
      }
   }

   private static String readString(Preferences root, int hkey, String key, String value) throws IllegalArgumentException, IllegalAccessException, InvocationTargetException {
      if (IS_JRE_VERSION_ABOVE_EIGHT) {
         long[] handles = (long[])regOpenKey.invoke(root, hkey, toCstr(key), 131097);
         if (handles[1] != 0L) {
            return null;
         } else {
            byte[] valb = (byte[])regQueryValueEx.invoke(root, handles[0], toCstr(value));
            regCloseKey.invoke(root, handles[0]);
            return valb != null ? new String(valb).trim() : null;
         }
      } else {
         int[] handles = (int[])regOpenKey.invoke(root, hkey, toCstr(key), 131097);
         if (handles[1] != 0) {
            return null;
         } else {
            byte[] valb = (byte[])regQueryValueEx.invoke(root, handles[0], toCstr(value));
            regCloseKey.invoke(root, handles[0]);
            return valb != null ? new String(valb).trim() : null;
         }
      }
   }

   private static void writeStringValue(Preferences root, int hkey, String key, String valueName, String value) throws IllegalArgumentException, IllegalAccessException, InvocationTargetException {
      if (IS_JRE_VERSION_ABOVE_EIGHT) {
         long[] handles = (long[])regOpenKey.invoke(root, hkey, toCstr(key), 131078);
         regSetValueEx.invoke(root, (int)handles[0], toCstr(valueName), toCstr(value));
         regCloseKey.invoke(root, (int)handles[0]);
      } else {
         int[] handles = (int[])regOpenKey.invoke(root, hkey, toCstr(key), 131078);
         regSetValueEx.invoke(root, handles[0], toCstr(valueName), toCstr(value));
         regCloseKey.invoke(root, handles[0]);
      }
   }

   private static byte[] toCstr(String str) {
      byte[] result = new byte[str.length() + 1];

      for (int i = 0; i < str.length(); i++) {
         result[i] = (byte)str.charAt(i);
      }

      result[str.length()] = 0;
      return result;
   }

   public static Map<String, String> readStringValues(int hkey, String key) throws IllegalArgumentException, IllegalAccessException, InvocationTargetException {
      if (IS_JRE_VERSION_ABOVE_FIFTEEN) {
         LOGGER.log(Level.SEVERE, "JRE version detected : {0}. This utility won't work with JRE 15 & above as of now.", JAVA_VERSION);
         return null;
      } else if (hkey == -2147483646) {
         return readStringValues(SYSTEM_ROOT, hkey, key);
      } else if (hkey == -2147483647) {
         return readStringValues(USER_ROOT, hkey, key);
      } else {
         throw new IllegalArgumentException("hkey=" + hkey);
      }
   }

   private static Map<String, String> readStringValues(Preferences root, int hkey, String key) throws IllegalArgumentException, IllegalAccessException, InvocationTargetException {
      HashMap<String, String> results = new HashMap<>();
      if (IS_JRE_VERSION_ABOVE_EIGHT) {
         long[] handles = (long[])regOpenKey.invoke(root, hkey, toCstr(key), 131097);
         if (handles[1] != 0L) {
            return null;
         }

         long[] info = (long[])regQueryInfoKey.invoke(root, handles[0]);
         long count = info[2];
         long maxlen = info[4];

         for (int index = 0; index < count; index++) {
            byte[] name = (byte[])regEnumValue.invoke(root, handles[0], index, (int)(maxlen + 1L));
            String value = readString(hkey, key, new String(name));
            results.put(new String(name).trim(), value);
         }

         regCloseKey.invoke(root, handles[0]);
      } else {
         int[] handles = (int[])regOpenKey.invoke(root, hkey, toCstr(key), 131097);
         if (handles[1] != 0) {
            return null;
         }

         int[] info = (int[])regQueryInfoKey.invoke(root, handles[0]);
         int count = info[2];
         int maxlen = info[4];

         for (int index = 0; index < count; index++) {
            byte[] name = (byte[])regEnumValue.invoke(root, handles[0], index, maxlen + 1);
            String value = readString(hkey, key, new String(name));
            results.put(new String(name).trim(), value);
         }

         regCloseKey.invoke(root, handles[0]);
      }

      return results;
   }

   static {
      if (OSCheckUtil.isWindowsPlatform()) {
         if (IS_JRE_VERSION_ABOVE_FIFTEEN) {
            LOGGER.log(Level.SEVERE, "JRE version detected : {0}. This utility won't work with JRE 15 & above as of now.", JAVA_VERSION);
         } else {
            try {
               regOpenKey = USER_CLASS.getDeclaredMethod("WindowsRegOpenKey", IS_JRE_VERSION_ABOVE_EIGHT ? long.class : int.class, byte[].class, int.class);
               regOpenKey.setAccessible(true);
               regCloseKey = USER_CLASS.getDeclaredMethod("WindowsRegCloseKey", IS_JRE_VERSION_ABOVE_EIGHT ? long.class : int.class);
               regCloseKey.setAccessible(true);
               regQueryValueEx = USER_CLASS.getDeclaredMethod("WindowsRegQueryValueEx", IS_JRE_VERSION_ABOVE_EIGHT ? long.class : int.class, byte[].class);
               regQueryValueEx.setAccessible(true);
               regEnumValue = USER_CLASS.getDeclaredMethod("WindowsRegEnumValue", IS_JRE_VERSION_ABOVE_EIGHT ? long.class : int.class, int.class, int.class);
               regEnumValue.setAccessible(true);
               regQueryInfoKey = USER_CLASS.getDeclaredMethod("WindowsRegQueryInfoKey1", IS_JRE_VERSION_ABOVE_EIGHT ? long.class : int.class);
               regQueryInfoKey.setAccessible(true);
               regSetValueEx = USER_CLASS.getDeclaredMethod(
                  "WindowsRegSetValueEx", IS_JRE_VERSION_ABOVE_EIGHT ? long.class : int.class, byte[].class, byte[].class
               );
               regSetValueEx.setAccessible(true);
            } catch (Exception var1) {
               throw new RuntimeException(var1);
            }
         }
      }
   }
}
