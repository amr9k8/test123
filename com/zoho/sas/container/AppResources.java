package com.zoho.sas.container;

import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletContext;

@Deprecated
public class AppResources {
   private static ConcurrentHashMap<String, String> appProps = new ConcurrentHashMap<>();
   private static String propFilePath = "/WEB-INF/conf/";
   private static final Logger LOGGER = Logger.getLogger(AppResources.class.getName());

   public static String getProperty(String key) {
      return trim(appProps.get(key));
   }

   public static String getProperty(String key, String defaultValue) {
      String value = appProps.get(key);
      return value != null ? value.trim() : defaultValue;
   }

   public static boolean getBoolean(String key) {
      String value = trim(appProps.get(key));
      return value != null && value.equalsIgnoreCase("true");
   }

   public static Integer getInteger(String key) {
      return getInteger(key, null);
   }

   public static Integer getInteger(String key, Integer defaultValue) {
      String value = appProps.get(key);
      return value != null ? Integer.decode(value.trim()) : defaultValue;
   }

   public static Long getLong(String key) {
      return getLong(key, null);
   }

   public static Long getLong(String key, Long defaultValue) {
      String value = appProps.get(key);
      return value != null ? Long.decode(value.trim()) : defaultValue;
   }

   public static Object setProperty(String key, String value) {
      return appProps.put(key, value);
   }

   private static void load(InputStream is) throws IOException {
      if (is != null) {
         try {
            Properties props = new Properties();
            props.load(is);
            Enumeration elements = props.propertyNames();

            while (elements.hasMoreElements()) {
               String key = (String)elements.nextElement();
               String val = props.getProperty(key);
               appProps.put(key, val);
            }

            LOGGER.log(Level.INFO, "Properties file has been loaded.");
         } finally {
            is.close();
         }
      }
   }

   public static void load(ServletContext sc, String propFileName) throws IOException {
      String logMessage = "Going to load : " + propFileName;
      LOGGER.log(Level.INFO, logMessage);
      InputStream is = sc.getResourceAsStream(propFilePath + propFileName);
      load(is);
   }

   private static String trim(String value) {
      return value != null ? value.trim() : value;
   }
}
