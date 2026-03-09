package com.manageengine.ads.fw.common.i18n;

import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class I18N {
   private static I18N i18n = null;
   private static I18N systemI18n = null;
   private HashMap<String, ADSResourceBundle> localeVsRb = new HashMap<>();
   private HashMap<String, JSONObject> localeVsJSONObj = new HashMap<>();
   private HashMap<String, ADSResourceBundle> systemLocaleVsRb = new HashMap<>();
   private ConcurrentHashMap<String, ADSResourceBundle> typelocaleVsRb = new ConcurrentHashMap<>();
   private ConcurrentHashMap<String, JSONObject> typejsonVsRb = new ConcurrentHashMap<>();
   private String defaultBaseName = null;
   private String defaultJSBaseName = null;
   private String defaultSystemBaseName = null;
   private static final String RESOURCE_BUNDLE_NAME = "RESOURCE_BUNDLE_NAME";
   private static final String JS_RESOURCE_BUNDLE_NAME = "JS_RESOURCE_BUNDLE_NAME";
   public static final String PROP_TYPE_SERVER = "SERVER";
   public static final String PROP_TYPE_CLIENT = "CLIENT";
   private static final String PROP_TYPE_SYSTEM = "SYSTEM";
   private static final Logger LOGGER = Logger.getLogger(I18N.class.getName());

   public static I18N getInstance() throws Exception {
      if (i18n == null) {
         synchronized (I18N.class) {
            if (i18n == null) {
               i18n = new I18N();
               JSONObject params = CommonUtil.getProductParamValue(CommonUtil.getProductId());
               if (params.has("RESOURCE_BUNDLE_NAME")) {
                  i18n.setDefaultBaseName(params.optString("RESOURCE_BUNDLE_NAME", null));
               }

               if (params.has("JS_RESOURCE_BUNDLE_NAME")) {
                  i18n.setDefaultJSBaseName(params.optString("JS_RESOURCE_BUNDLE_NAME", null));
               }
            }
         }
      }

      return i18n;
   }

   public static I18N getSystemInstance() throws Exception {
      synchronized (I18N.class) {
         if (systemI18n == null) {
            systemI18n = new I18N();
            systemI18n.setDefaultSystemBaseName(System.getProperty("java.i18n.resource.system_baseName"));
         }

         return systemI18n;
      }
   }

   public ADSResourceBundle getBundle() throws Exception {
      return I18NUtil.hasCustomBundle("SERVER")
         ? this.getBundle(I18NUtil.getDefaultLocale(), "SERVER")
         : this.getBundle(this.defaultBaseName, I18NUtil.getDefaultLocale());
   }

   public ADSResourceBundle getBundle(Long userId) throws Exception {
      Locale locale = UserHandler.getUserAdapter().getLocale(userId);
      return this.getBundle(locale);
   }

   public ADSResourceBundle getBundle(HttpServletRequest request) throws Exception {
      return I18NUtil.hasCustomBundle("SERVER")
         ? this.getBundle(I18NUtil.getLocale(request), "SERVER")
         : this.getBundle(this.defaultBaseName, I18NUtil.getLocale(request));
   }

   public ADSResourceBundle getBundle(Locale locale) throws Exception {
      return I18NUtil.hasCustomBundle("SERVER") ? this.getBundle(locale, "SERVER") : this.getBundle(this.defaultBaseName, locale);
   }

   public String getJSBundle(HttpServletRequest request) throws Exception {
      return I18NUtil.hasCustomBundle("CLIENT")
         ? this.getJSONBundle(I18NUtil.getLocale(request), "CLIENT").toString()
         : this.getJSBundle(this.defaultJSBaseName, request);
   }

   public String getJSBundle(String baseName, Locale locale) {
      JSONObject obj = new JSONObject();

      try {
         String bNVsLocale = baseName + "_" + locale;
         if (this.localeVsJSONObj.containsKey(bNVsLocale)) {
            obj = this.localeVsJSONObj.get(bNVsLocale);
         } else {
            ADSResourceBundle rb = null;
            if (I18NUtil.hasCustomBundle("CLIENT")) {
               obj = this.getJSONBundle(locale, "CLIENT");
            } else {
               rb = new ADSResourceBundle(baseName, locale, I18NUtil.getDefaultLocale());
               Enumeration keys = rb.getKeys();

               while (keys.hasMoreElements()) {
                  String key = (String)keys.nextElement();
                  obj.put(key, rb.getString(key));
               }
            }

            this.localeVsJSONObj.put(bNVsLocale, obj);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting JS Bundle ", (Throwable)var8);
      }

      return obj.toString();
   }

   public ADSResourceBundle getBundle(HttpServletRequest request, String propType) throws Exception {
      return this.getBundle(I18NUtil.getLocale(request), propType);
   }

   public ADSResourceBundle getBundle(String propType) throws Exception {
      return this.getBundle(I18NUtil.getDefaultLocale(), propType);
   }

   public ADSResourceBundle getBundle(Locale locale, String proptype) throws Exception {
      ADSResourceBundle rb = null;

      try {
         String typeVsLocale = proptype + "_" + locale;
         rb = this.typelocaleVsRb.computeIfAbsent(typeVsLocale, adsResourceBundle -> {
            return I18NUtil.getCustomBundle(null, proptype, locale);
         });
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting bundle: ", (Throwable)var5);
      }

      return rb;
   }

   public ADSResourceBundle getBundle(String baseName, Locale locale) throws Exception {
      ADSResourceBundle rb = null;

      try {
         String bNVsLocale = baseName + "_" + locale;
         if (this.localeVsRb.containsKey(bNVsLocale)) {
            rb = this.localeVsRb.get(bNVsLocale);
         } else {
            if (I18NUtil.hasCustomBundle("SERVER")) {
               rb = this.getBundle(locale, "SERVER");
            } else {
               rb = new ADSResourceBundle(baseName, locale, I18NUtil.getDefaultLocale());
            }

            this.localeVsRb.put(bNVsLocale, rb);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting Bundle ", (Throwable)var5);
      }

      return rb;
   }

   public JSONObject getJSONBundle(HttpServletRequest request, String propType) throws Exception {
      return this.getJSONBundle(I18NUtil.getLocale(request), propType);
   }

   public JSONObject getJSONBundle(String propType) throws Exception {
      return this.getJSONBundle(I18NUtil.getDefaultLocale(), propType);
   }

   public JSONObject getJSONBundle(Locale locale, String proptype) throws Exception {
      JSONObject obj = null;

      try {
         String jsonVsLocale = proptype + "_" + locale;
         obj = this.typejsonVsRb.computeIfAbsent(jsonVsLocale, jsonBundle -> {
            JSONObject jsonObject = new JSONObject();

            ADSResourceBundle adsResourceBundle;
            try {
               adsResourceBundle = this.getBundle(locale, proptype);
            } catch (Exception var8) {
               throw new RuntimeException(var8);
            }

            if (adsResourceBundle != null) {
               Enumeration keys = adsResourceBundle.getKeys();

               while (keys.hasMoreElements()) {
                  String key = (String)keys.nextElement();
                  jsonObject.put(key, adsResourceBundle.getString(key));
               }
            }

            return jsonObject;
         });
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting json bundle:", (Throwable)var5);
      }

      return obj;
   }

   public void setDefaultBaseName(String baseName) throws Exception {
      this.defaultBaseName = baseName;
   }

   public void setDefaultJSBaseName(String baseName) throws Exception {
      this.defaultJSBaseName = baseName;
   }

   public void setDefaultSystemBaseName(String systemBaseName) throws Exception {
      this.defaultSystemBaseName = systemBaseName;
   }

   public String getDefaultSystemBaseName() throws Exception {
      return this.defaultSystemBaseName;
   }

   public ADSResourceBundle getBundle(String baseName, HttpServletRequest request) throws Exception {
      return this.getBundle(baseName, I18NUtil.getLocale(request));
   }

   public String getJSBundle(String baseName, HttpServletRequest request) throws Exception {
      return this.getJSBundle(baseName, I18NUtil.getLocale(request));
   }

   public ADSResourceBundle getSystemBundle() throws Exception {
      return this.getSystemBundle(this.defaultSystemBaseName, I18NUtil.getLocalizedSystemLocale());
   }

   public ADSResourceBundle getSystemBundle(HttpServletRequest request) throws Exception {
      return this.getSystemBundle(this.defaultSystemBaseName, I18NUtil.getLocale(request));
   }

   public ADSResourceBundle getSystemBundle(String baseName, Locale locale) throws Exception {
      ADSResourceBundle rb = null;

      try {
         String sBNVsLocale = baseName + "_" + locale;
         if (this.systemLocaleVsRb.containsKey(sBNVsLocale)) {
            rb = this.systemLocaleVsRb.get(sBNVsLocale);
         } else {
            if (I18NUtil.hasCustomBundle("SYSTEM")) {
               rb = this.getBundle(locale, "SYSTEM");
            } else {
               rb = new ADSResourceBundle(baseName, locale, Locale.getDefault());
            }

            this.systemLocaleVsRb.put(sBNVsLocale, rb);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting System Bundle ", (Throwable)var5);
      }

      return rb;
   }

   public static boolean clearCache() {
      try {
         I18N i18nCache = i18n;
         i18nCache.localeVsRb.clear();
         i18nCache.localeVsJSONObj.clear();
         i18nCache.systemLocaleVsRb.clear();
         i18nCache.typelocaleVsRb.clear();
         i18nCache.typejsonVsRb.clear();
         ADSResourceBundle.clearCachedResults();
         return true;
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception occurred while clearing cache", (Throwable)var1);
         return false;
      }
   }
}
