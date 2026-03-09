package com.manageengine.adssp.server.i18n;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.io.File;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.servlet.jsp.jstl.core.Config;
import javax.servlet.jsp.jstl.fmt.LocalizationContext;
import org.json.JSONArray;
import org.json.JSONObject;

public class ResourceBundleMgr {
   private static volatile ResourceBundleMgr handler = null;
   private HashMap rbLocaleMap;
   private HashMap jsLocaleMap;
   private String defaultBaseName = null;
   private static final String RESOURCE_BUNDLE_NAME = "RESOURCE_BUNDLE_NAME";
   private static final String PROP_TYPE_SERVER = "SERVER";
   private static final Logger LOGGER = Logger.getLogger(ResourceBundleMgr.class.getName());

   private ResourceBundleMgr() {
      this.rbLocaleMap = new HashMap();
      this.jsLocaleMap = new HashMap();
   }

   public static ResourceBundleMgr getInstance() {
      if (handler == null) {
         synchronized (ResourceBundleMgr.class) {
            if (handler == null) {
               handler = new ResourceBundleMgr();
               handler.setDefaultBaseName("adssp/ApplicationResources");
            }
         }
      }

      return handler;
   }

   public void setDefaultBaseName(String baseName) {
      this.defaultBaseName = baseName;
   }

   public ADSSPResourceBundle getBundle() {
      return this.getBundle(this.defaultBaseName, this.getServerLocale());
   }

   public ADSSPResourceBundle getBundle(Locale locale) {
      return this.getBundle(this.defaultBaseName, locale);
   }

   public ADSSPResourceBundle getBundle(String baseName, Locale locale) {
      ADSSPResourceBundle rb = null;

      try {
         rb = (ADSSPResourceBundle)this.rbLocaleMap.get(locale);
         if (rb == null) {
            Locale supportedLocale = this.getSupportedLocale(locale);
            rb = (ADSSPResourceBundle)this.rbLocaleMap.get(supportedLocale);
            if (rb == null) {
               rb = new ADSSPResourceBundle(baseName, supportedLocale);
               String custExtPropBaseName = I18NUtil.getCustomerExtendedBN("SERVER");
               if (propFileExists(custExtPropBaseName, rb.getLocale())) {
                  rb = new ADSSPResourceBundle(custExtPropBaseName, rb.getLocale(), rb);
               }
            }

            this.rbLocaleMap.put(locale, rb);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting bundle", (Throwable)var6);
      }

      return rb;
   }

   public ADSSPResourceBundle getBundle(JSONObject requestObject) {
      try {
         if (requestObject != null && requestObject.has("LOCALE")) {
            Locale locale = (Locale)requestObject.opt("LOCALE");
            return this.getBundle(locale);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting bundle", (Throwable)var3);
      }

      return this.getBundle();
   }

   public ADSSPResourceBundle getBundle(HttpServletRequest request) {
      Locale locale = null;

      try {
         HttpSession session = request.getSession();
         Object loginId = session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (session.getAttribute("USER_LOCALE") != null) {
            locale = (Locale)session.getAttribute("USER_LOCALE");
         } else if (loginId != null) {
            Long policyId = (Long)session.getAttribute("POLICY_ID");
            if (CommonUtil.isDemo()) {
               locale = this.getUserLocale(request);
               session.setAttribute("USER_LOCALE", locale);
            } else if ((policyId != null || ADSSPRoleHandler.isADSSPUser((Long)loginId) || !AdvancedPolicyHandler.isHidePersonalizationEnabled((Long)loginId))
               && !AdvancedPolicyHandler.isHidePersonalizationEnabledForPolicy(policyId)) {
               locale = this.getClientLocale((Long)loginId, request);
            } else {
               locale = this.getUserLocale(request);
            }
         } else {
            locale = this.getUserLocale(request);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting bundle", (Throwable)var6);
      }

      return this.getBundle(locale);
   }

   public void setUserLocale(Long loginId, Long localeId, HttpServletRequest request) {
      try {
         Criteria crit = new Criteria(new Column("User_Locale", "LOGIN_ID"), loginId, 0);
         DataObject dObj = DBUtil.getPersistence().get("User_Locale", crit);
         if (!dObj.isEmpty()) {
            dObj.deleteRows("User_Locale", crit);
         }

         Row r = new Row("User_Locale");
         r.set("LOGIN_ID", loginId);
         r.set("LOCALE_ID", localeId);
         dObj.addRow(r);
         DBUtil.getPersistence().update(dObj);
         Locale locale = this.getLocale(localeId);
         request.getSession().setAttribute("USER_LOCALE", locale);
         JSONObject systemSettings = new JSONObject();
         systemSettings.put("USER_LOCALE", locale);
         request.getSession().setAttribute("AAA_SYSTEM_SETTINGS", systemSettings);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while setting user Locale", (Throwable)var9);
      }
   }

   public void deleteUserLocale(Long loginId) {
      try {
         Criteria crit = new Criteria(new Column("User_Locale", "LOGIN_ID"), loginId, 0);
         DBUtil.getPersistence().delete(crit);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while deleting user Locale", (Throwable)var3);
      }
   }

   public void updateLocaleDetails(Long localeId, String language, String country) {
      try {
         Criteria crit = new Criteria(new Column("LocaleDetails", "LOCALE_ID"), localeId, 0);
         DataObject dObj = DBUtil.getPersistence().get("LocaleDetails", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("LocaleDetails");
            r.set("LOCALE_LANGUAGE", language);
            r.set("LOCALE_COUNTRY", country);
            dObj.updateRow(r);
            DBUtil.getPersistence().update(dObj);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while updating locale details", (Throwable)var7);
      }
   }

   public Locale getServerLocale() {
      Locale locale = null;
      Long localeId = this.getUserLocaleId(1L);
      if (localeId != 0L && localeId != -1L) {
         locale = this.getLocale(localeId);
      } else {
         locale = Locale.getDefault();
      }

      return locale;
   }

   public Locale getClientLocale(HttpServletRequest request) {
      HttpSession session = request.getSession();
      Locale locale = null;
      if (locale == null) {
         Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
         return this.getClientLocale(loginId, request);
      } else {
         return locale;
      }
   }

   public Locale getClientLocale(Long loginId, HttpServletRequest request) {
      Locale locale = null;

      try {
         Long localeId = this.getClientLocaleId(loginId, request);
         if (localeId != 0L && localeId != -1L && (loginId == null || loginId != 1L || !this.allowMobLocalLang(request))) {
            locale = this.getLocale(localeId);
         } else {
            locale = request.getLocale();
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting client Locale", (Throwable)var5);
      }

      return locale;
   }

   public Long getUserLocaleId(Long loginId) {
      Long localeId = 0L;

      try {
         Criteria crit = new Criteria(new Column("User_Locale", "LOGIN_ID"), loginId, 0);
         DataObject dObj = DBUtil.getPersistence().get("User_Locale", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("User_Locale");
            localeId = (Long)r.get("LOCALE_ID");
         } else {
            if (loginId != null && loginId == 1L && localeId = this.getLocaleId(this.getDefaultLocale().toString()) != 1L) {
               return localeId;
            }

            localeId = -1L;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting user LocaleId", (Throwable)var6);
      }

      return localeId;
   }

   public Long getLocaleId(String localeStr) {
      Long localeId = -1L;

      try {
         String[] splits = localeStr.split("_");
         if (splits.length == 2) {
            Criteria crit = new Criteria(new Column("LocaleDetails", "LOCALE_LANGUAGE"), splits[0], 0);
            crit = crit.and(new Criteria(new Column("LocaleDetails", "LOCALE_COUNTRY"), splits[1], 0));
            DataObject dObj = DBUtil.getPersistence().get("LocaleDetails", crit);
            if (!dObj.isEmpty()) {
               Row r = dObj.getFirstRow("LocaleDetails");
               localeId = (Long)r.get("LOCALE_ID");
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting LocaleId", (Throwable)var7);
      }

      return localeId;
   }

   public Locale getLocale(String langCountry, HttpServletRequest request) {
      Locale locale = this.getDefaultLocale();

      try {
         String[] splits = langCountry.split("_");
         if ("--_--".equalsIgnoreCase(langCountry)) {
            locale = request.getLocale();
         } else if (splits.length > 1) {
            locale = new Locale(splits[0], splits[1]);
         } else if (splits.length == 1) {
            locale = new Locale(splits[0]);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting locale", (Throwable)var5);
      }

      return locale;
   }

   public Locale getUserLocale(HttpServletRequest request) {
      return this.getUserLocale(request, null);
   }

   public Locale getUserLocale(HttpServletRequest request, HttpServletResponse servletresponse) {
      Locale locale = null;

      try {
         String paramLocale = request.getParameter("paramLocale");
         String adsspLocale = com.manageengine.adssp.server.util.CommonUtil.getCookieValue(request, "adssplocale");
         if (paramLocale != null) {
            locale = this.getLocale(paramLocale, request);
            if (servletresponse != null) {
               Cookie cookie = new Cookie("adssplocale", paramLocale);
               cookie.setPath("/");
               if (request.isSecure()) {
                  cookie.setSecure(true);
               }

               cookie.setMaxAge(63072000);
               servletresponse.addCookie(cookie);
               com.adventnet.sym.adsm.common.server.util.CommonUtil.setHttpOnly(servletresponse, "adssplocale");
            }
         } else if (!"".equals(adsspLocale)) {
            locale = this.getLocale(adsspLocale, request);
         } else {
            locale = this.getClientLocale(1L, request);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting user locale", (Throwable)var7);
      }

      return locale;
   }

   public Locale getLocale(Long localeId) {
      Locale locale = this.getDefaultLocale();

      try {
         Criteria crit = new Criteria(new Column("LocaleDetails", "LOCALE_ID"), localeId, 0);
         DataObject dObj = DBUtil.getPersistence().get("LocaleDetails", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("LocaleDetails");
            String language = (String)r.get("LOCALE_LANGUAGE");
            String country = (String)r.get("LOCALE_COUNTRY");
            if (!language.equalsIgnoreCase("--") && !country.equalsIgnoreCase("--")) {
               if (country != null && !country.equals("")) {
                  locale = new Locale(language, country);
               } else {
                  locale = new Locale(language);
               }
            } else if (IDMThreadLocal.getCurrentRequest() != null) {
               return this.getClientLocale(IDMThreadLocal.getCurrentRequest());
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting locale", (Throwable)var8);
      }

      return locale;
   }

   private boolean allowMobLocalLang(HttpServletRequest request) {
      Locale locale = request.getLocale();
      if (!MobileUtil.isNativeApp(request)) {
         return false;
      } else {
         Locale supLocale = this.getSupportedLocale(locale);
         return locale.equals(supLocale);
      }
   }

   public Long getClientLocaleId(Long loginId, HttpServletRequest request) {
      Long localeId = this.getUserLocaleId(loginId);
      if (localeId == -1L && (loginId == null || loginId != 1L) && !this.allowMobLocalLang(request)) {
         localeId = this.getUserLocaleId(1L);
      }

      return localeId;
   }

   public Long getClientLocaleId(Long loginId) {
      Long localeId = this.getUserLocaleId(loginId);
      if (localeId == -1L && (loginId == null || loginId != 1L)) {
         localeId = this.getUserLocaleId(1L);
      }

      return localeId;
   }

   public Locale getSupportedLocale(Locale locale) {
      try {
         Criteria crit = new Criteria(new Column("LocaleDetails", "LOCALE_LANGUAGE"), locale.getLanguage(), 0);
         crit = crit.and(new Criteria(new Column("LocaleDetails", "LOCALE_ID"), 0, 5));
         DataObject dObj = DBUtil.getPersistence().get("LocaleDetails", crit);
         if (!dObj.isEmpty()) {
            Row r = null;
            if (!"".equals(locale.getCountry())) {
               r = dObj.getRow("LocaleDetails", new Criteria(Column.getColumn("LocaleDetails", "LOCALE_COUNTRY"), locale.getCountry(), 0, false));
            }

            if (r == null) {
               r = dObj.getFirstRow("LocaleDetails");
            }

            String language = (String)r.get("LOCALE_LANGUAGE");
            String country = (String)r.get("LOCALE_COUNTRY");
            if (country != null && !country.equals("")) {
               locale = new Locale(language, country);
            } else {
               locale = new Locale(language);
            }
         } else {
            locale = this.getDefaultLocale();
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting supported locale", (Throwable)var7);
      }

      return locale;
   }

   public void setLocale(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      this.setLocale(loginId, request, response);
   }

   public void setLocale(Long loginId, HttpServletRequest request, HttpServletResponse response) {
      try {
         Locale locale = this.getLocale(loginId, request, response);
         ADSSPResourceBundle rb = getInstance().getBundle(locale);
         LocalizationContext lContext = new LocalizationContext(rb, locale);
         Config.set(request, "javax.servlet.jsp.jstl.fmt.localizationContext", lContext);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while setting locale", (Throwable)var7);
      }
   }

   public Locale getLocale(Long loginId, HttpServletRequest request, HttpServletResponse response) {
      Locale locale = null;

      try {
         HttpSession session = request.getSession();
         locale = (Locale)session.getAttribute("USER_LOCALE");
         if (locale == null) {
            if (loginId != null && loginId != 0L) {
               Long policyId = (Long)session.getAttribute("POLICY_ID");
               if ((policyId != null || ADSSPRoleHandler.isADSSPUser(loginId) || !AdvancedPolicyHandler.isHidePersonalizationEnabled(loginId))
                  && !AdvancedPolicyHandler.isHidePersonalizationEnabledForPolicy(policyId)) {
                  locale = getInstance().getClientLocale(loginId, request);
               } else {
                  locale = this.getUserLocale(request);
               }

               session.setAttribute("USER_LOCALE", locale);
               JSONObject systemSettings = new JSONObject();
               systemSettings.put("USER_LOCALE", locale);
               session.setAttribute("AAA_SYSTEM_SETTINGS", systemSettings);
            } else {
               locale = getInstance().getUserLocale(request, response);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting locale", (Throwable)var8);
      }

      return locale;
   }

   public Locale getDefaultLocale() {
      Locale locale = new Locale("en", "US");

      try {
         Criteria crit = new Criteria(new Column("SystemParams", "PARAM_NAME"), "BASE_BUILD_LANGUAGE", 0);
         DataObject dObj = DBUtil.getPersistence().get("SystemParams", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("SystemParams");
            String localeStr = (String)r.get("PARAM_VALUE");
            String[] splits = localeStr.split("_");
            locale = new Locale(splits[0], splits[1]);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting default locale", (Throwable)var7);
      }

      return locale;
   }

   public static boolean clearCache() {
      try {
         ResourceBundleMgr clrCache = handler;
         clrCache.rbLocaleMap.clear();
         clrCache.jsLocaleMap.clear();
         ADSSPResourceBundle.clearCachedResults();
         return true;
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception while clearing cache", (Throwable)var1);
         return false;
      }
   }

   public static JSONArray getRTLLanguages() {
      JSONArray rtlLanguages = new JSONArray();

      try {
         Criteria crit = new Criteria(new Column("LocaleDetails", "DIRECTION"), "rtl", 0);
         DataObject dObj = DBUtil.getPersistence().get("LocaleDetails", crit);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("LocaleDetails");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long localeId = (Long)r.get("LOCALE_ID");
               rtlLanguages.put(localeId);
            }
         } else {
            rtlLanguages.put(-1);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting RTL Languages", (Throwable)var6);
      }

      return rtlLanguages;
   }

   public static boolean propFileExists(String baseName, Locale locale) {
      boolean fileExists = false;

      try {
         fileExists = new File(System.getProperty("server.home") + File.separator + "resources" + File.separator + baseName + "_" + locale + ".properties")
            .exists();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while checking property file exist or not", (Throwable)var4);
      }

      return fileExists;
   }
}
