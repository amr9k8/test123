package com.manageengine.ads.fw.common.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Properties;

public class PropertiesFileUtil {
   public static void updateProperties(String filePath, String key, String value) throws IOException {
      Properties returnedProperties = getPropertiesFromFile(filePath);
      returnedProperties.setProperty(key, value);
      updatePropertiesFile(returnedProperties, filePath);
   }

   public static void updatePropertiesFile(Properties properties, String filePath) throws IOException {
      OutputStream output = new FileOutputStream(filePath);
      properties.store(output, null);
   }

   public static String getPropertyValue(String path, String key) throws IOException {
      Properties prop = getPropertiesFromFile(path);
      return prop.getProperty(key);
   }

   public static Properties getPropertiesFromFile(String path) throws IOException {
      File propertyTxtFile = new File(path);
      Properties properties = new Properties();
      properties.load(new FileInputStream(propertyTxtFile));
      return properties;
   }
}
