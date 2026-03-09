package com.manageengine.ads.fw.common.i18n;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSResourceBundle extends ResourceBundle {
   private ResourceBundle rb;
   private static JSONObject languageLocaleMap;
   private static final Logger LOGGER = Logger.getLogger(ADSResourceBundle.class.getName());

   public ADSResourceBundle(ADSResourceBundle rb) {
      this.rb = rb;
   }

   public ADSResourceBundle(String baseName, Locale locale, Locale defaultLocale) {
      this.getResourceBundle(baseName, locale, defaultLocale);
   }

   public ADSResourceBundle(InputStream inputStream, ResourceBundle resourceBundle) throws IOException {
      this.setParent(resourceBundle);
      this.rb = new PropertyResourceBundle(inputStream);
   }

   public ADSResourceBundle(String baseName, Locale locale, Locale defaultLocale, ResourceBundle parentRb) {
      try {
         this.setParent(parentRb);
         this.getResourceBundle(baseName, locale, defaultLocale);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while initializing ADSResourceBundle constructor", (Throwable)var6);
      }
   }

   public ADSResourceBundle(String baseName, Locale locale, ClassLoader classLoader, Locale defaultLocale, ResourceBundle parentRb) {
      try {
         this.setParent(parentRb);
         this.getResourceBundle(baseName, locale, defaultLocale, classLoader);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while initializing ADSResourceBundle constructor", (Throwable)var7);
      }
   }

   public void getResourceBundle(String baseName, Locale locale, Locale defaultLocale) {
      this.getResourceBundle(baseName, locale, defaultLocale, this.getClass().getClassLoader());
   }

   public void getResourceBundle(String baseName, Locale locale, Locale defaultLocale, ClassLoader classLoader) {
      try {
         LOGGER.log(Level.INFO, "ADSResourceBundle getResourceBundle called with params ({0},{1},{2})", new Object[]{baseName, locale, defaultLocale});
         JSONArray localeArray = languageLocaleMap.has(locale.getLanguage()) ? languageLocaleMap.getJSONArray(locale.getLanguage()) : new JSONArray();
         Locale langaugeLocale = locale;
         int i = 0;

         do {
            this.rb = this.tryGetBundle(baseName, langaugeLocale, classLoader);
            if (this.rb.getLocale().getLanguage().equals(langaugeLocale.getLanguage())) {
               break;
            }

            langaugeLocale = (Locale)localeArray.get(i);
         } while (++i < localeArray.length());

         if (i == localeArray.length()) {
            this.rb = this.tryGetBundle(baseName, defaultLocale, classLoader);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting resource bundle. ", (Throwable)var8);
      }
   }

   private ResourceBundle tryGetBundle(String baseName, Locale locale, ClassLoader classLoader) {
      try {
         return getBundle(baseName, locale, classLoader);
      } catch (Exception var5) {
         return getBundle(baseName, Locale.US, classLoader);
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
   public Locale getLocale() {
      return this.rb.getLocale();
   }

   public String handleGetObject(String key, String[] values) {
      try {
         if (this.rb != null && this.rb.getString(key) != null && !"".equals(this.rb.getString(key))) {
            String keyValue = this.rb.getString(key);

            for (int i = 0; i < values.length; i++) {
               keyValue = keyValue.replace("{" + i + "}", values[i]);
            }

            return keyValue;
         } else {
            return key.trim();
         }
      } catch (MissingResourceException var7) {
         if (this.parent == null) {
            return key.trim();
         } else {
            try {
               String keyValue = this.parent.getString(key);

               for (int i = 0; i < values.length; i++) {
                  keyValue = keyValue.replace("{" + i + "}", values[i]);
               }

               return keyValue;
            } catch (MissingResourceException var6) {
               return key.trim();
            }
         }
      }
   }

   public Boolean isParentContainsKey(String key) {
      if (this.parent != null) {
         try {
            return this.parent.containsKey(key);
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception occurred while checking key availability in property file.", (Throwable)var3);
         }
      }

      return false;
   }

   public String getParentValue(String key) {
      if (this.parent != null) {
         try {
            return this.parent.getString(key);
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception occurred while getting parent value", (Throwable)var3);
         }
      }

      return null;
   }

   public static void clearCachedResults() {
      ResourceBundle.clearCache();
   }

   static {
      try {
         languageLocaleMap = new JSONObject();

         for (Locale locale : Locale.getAvailableLocales()) {
            languageLocaleMap.accumulate(locale.getLanguage(), locale);
         }
      } catch (JSONException var4) {
         LOGGER.log(Level.SEVERE, "JSONException while executing the static block of ADSResourceBundle", (Throwable)var4);
      }
   }
}
