package com.adventnet.tools.prevalent;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Properties;
import java.util.PropertyResourceBundle;

class ToolsResourceBundle {
   static String bundleName = "Tools";
   private String fileName = "";
   public static String searchPath = "";
   private PropertyResourceBundle bundle = null;

   public ToolsResourceBundle(Locale locale) {
      this.setBundle(locale);
   }

   void setBundle(Locale locale) {
      String localeSuffix = locale.toString();

      try {
         if (localeSuffix.length() > 0) {
            this.fileName = bundleName + "_" + localeSuffix + ".properties";
         } else if (locale.getVariant().length() > 0) {
            this.fileName = bundleName + "___" + ".properties";
         } else if (localeSuffix.length() == 0) {
            this.fileName = bundleName + ".properties";
         }

         if (!searchPath.equals("") && !searchPath.endsWith(File.separator)) {
            searchPath = searchPath + File.separator;
         }

         File file = new File(searchPath + this.fileName);
         if (!file.exists()) {
            file = new File(searchPath + bundleName + ".properties");
         }

         InputStream stream = new FileInputStream(file);
         InputStream trimmedstream = this.getTrimmedStream(stream);
         if (trimmedstream != null) {
            this.bundle = new PropertyResourceBundle(trimmedstream);
         }
      } catch (Exception var6) {
      }
   }

   private InputStream getTrimmedStream(InputStream inStream) {
      try {
         Properties p = new Properties();
         p.load(inStream);
         ByteArrayOutputStream boa = new ByteArrayOutputStream();
         Enumeration en = p.keys();

         while (en.hasMoreElements()) {
            Object key = en.nextElement();
            Object value = p.get(key);
            if (value == null || value.toString().equals("")) {
               p.remove(key);
            }
         }

         p.store(boa, bundleName + ".properties");
         byte[] buf = boa.toByteArray();
         return new ByteArrayInputStream(buf);
      } catch (Exception var7) {
         return null;
      }
   }

   public String returnString(String key) {
      return this.bundle.getString(key);
   }
}
