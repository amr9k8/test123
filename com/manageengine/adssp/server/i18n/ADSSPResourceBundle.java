package com.manageengine.adssp.server.i18n;

import java.io.File;
import java.io.FilenameFilter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

public class ADSSPResourceBundle extends ResourceBundle {
   private ResourceBundle rb;
   private Locale locale = null;

   public ADSSPResourceBundle(String baseName, Locale locale) {
      this.getResourceBundle(baseName, locale);
   }

   public ADSSPResourceBundle(String baseName, Locale locale, ResourceBundle parentRb) {
      try {
         this.setParent(parentRb);
         this.getResourceBundle(baseName, locale);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public void getResourceBundle(String baseName, Locale locale) {
      try {
         this.locale = locale;
         String location = System.getProperty("server.home") + File.separator + "resources" + File.separator + "adssp";
         final String localeFile = this.getLocaleFile("ApplicationResources");
         File dir = new File(location);
         String[] filesList = dir.list(new FilenameFilter() {
            @Override
            public boolean accept(File dir, String name) {
               return name.equalsIgnoreCase(localeFile);
            }
         });
         String resourceFileName = location + File.separator + localeFile;
         if (filesList != null && filesList.length != 0) {
            resourceFileName = location + File.separator + filesList[filesList.length - 1];
         } else {
            resourceFileName = location + File.separator + "ApplicationResources_" + locale.getLanguage() + ".properties";
         }

         File propFile = new File(resourceFileName);
         if (!propFile.exists()) {
            this.locale = ResourceBundleMgr.getInstance().getDefaultLocale();
            resourceFileName = location + File.separator + this.getLocaleFile("ApplicationResources");
         }

         try {
            this.rb = getBundle(baseName, locale);
         } catch (Exception var10) {
            this.rb = getBundle(baseName, Locale.US);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   @Override
   public Object handleGetObject(String key) {
      if (this.rb == null) {
         return key.trim();
      } else {
         try {
            return this.rb.getString(key);
         } catch (MissingResourceException var5) {
            if (this.parent == null) {
               return key.trim();
            } else {
               try {
                  return this.parent.getString(key);
               } catch (MissingResourceException var4) {
                  return key.trim();
               }
            }
         }
      }
   }

   @Override
   public Enumeration getKeys() {
      Enumeration<String> keys;
      if (this.parent != null) {
         ArrayList<String> parentKeys = Collections.list(this.parent.getKeys());
         parentKeys.addAll(Collections.list(this.rb.getKeys()));
         keys = Collections.enumeration(parentKeys);
      } else {
         keys = this.rb.getKeys();
      }

      return keys;
   }

   public String getLocaleFile(String fName) {
      String file = fName;

      try {
         String language = this.locale.getLanguage();
         String country = this.locale.getCountry();
         if (country != null && !country.equals("")) {
            file = fName + "_" + language + "_" + country;
         } else {
            file = fName + "_" + language;
         }

         file = file + ".properties";
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return file;
   }

   @Override
   public Locale getLocale() {
      return this.rb.getLocale();
   }

   public String getParentValue(String key) {
      if (this.parent != null) {
         try {
            return this.parent.getString(key);
         } catch (Exception var3) {
            var3.printStackTrace();
         }
      }

      return null;
   }

   public static void clearCachedResults() {
      ResourceBundle.clearCache();
   }
}
