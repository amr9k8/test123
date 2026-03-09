package com.manageengine.ads.fw.personalize;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class PersonalizeHandler {
   public static final String IMAGE_LOCATION = "images" + File.separator + "adsf" + File.separator + "common" + File.separator + "logos" + File.separator;

   public static JSONObject getPersonalizeSettings(HttpServletRequest request) {
      return getPersonalizeSettings(request, false);
   }

   public static JSONObject getPersonalizeSettings(HttpServletRequest request, boolean refreshSettings) {
      HttpSession session = request.getSession();
      JSONObject personalizeSettings = null;

      try {
         personalizeSettings = new JSONObject();
         Credential credential = AuthUtil.getUserCredential();
         Long userId = null;
         if (credential != null) {
            userId = credential.getUserId();
            personalizeSettings = PersonalizeUtil.getPersonalizeSettings(userId);
         }

         if (personalizeSettings.length() == 0) {
            personalizeSettings = PersonalizeUtil.getDefaultSettings();
         }

         if (!personalizeSettings.has("TIME_ZONE")) {
            personalizeSettings.put("TIME_ZONE", TimeZone.getDefault().getID());
         }

         boolean isLocalizedBuild = !"en_US".equalsIgnoreCase(CommonUtil.getProductParamValue("DEFAULT_LOCALE"));
         Locale locale = null;
         if (!personalizeSettings.has("USER_LOCALE")) {
            Long localeId = I18NUtil.getLocaleId(userId);
            if (localeId == null) {
               userId = AuthUtil.getUserId("admin", CommonUtil.getApplicationDomainName());
               localeId = I18NUtil.getLocaleId(userId);
            }

            locale = localeId != null
               ? I18NUtil.getLocale(localeId, request.getLocale())
               : (isLocalizedBuild ? I18NUtil.getDefaultLocale() : request.getLocale());
            personalizeSettings.put("USER_LOCALE", locale);
         }

         if (userId != null) {
            session.setAttribute("AAA_SYSTEM_SETTINGS", personalizeSettings);
         }

         Long localeId = I18NUtil.getLocaleId(userId);
         ADSResourceBundle rb = I18N.getInstance().getBundle(locale);
         JSONArray availableLanguages = new JSONArray();
         JSONArray localeDetails = I18NUtil.getLocaleSettings();
         String selectedLang = "ads.admin.personalize.lang_time.browser_default";
         if (localeId == null && isLocalizedBuild || localeId != null && localeId != 0L) {
            selectedLang = I18NUtil.getDisplayName(locale);
         }

         for (int i = 0; i < localeDetails.length(); i++) {
            JSONObject Languages = new JSONObject();
            JSONObject langList = (JSONObject)localeDetails.get(i);
            String displayName = langList.optString("DISPLAY_NAME", null);
            if (selectedLang != null && selectedLang.equalsIgnoreCase(displayName)) {
               personalizeSettings.put("SELECTED_LANGUAGE", langList.getLong("LOCALE_ID"));
            }

            localeId = langList.getLong("LOCALE_ID");
            Languages.put("SERVER_VALUE", langList.getLong("LOCALE_ID"));
            Languages.put("CLIENT_VALUE", rb.getString(langList.optString("DISPLAY_NAME", null)));
            availableLanguages.put(Languages);
         }

         if (personalizeSettings.has("BROWSER_TITLE")) {
            personalizeSettings.put("BROWSER_TITLE", rb.getString(personalizeSettings.optString("BROWSER_TITLE", null)));
         }

         personalizeSettings.put("AVAILABLE_LANGUAGES", availableLanguages);
         personalizeSettings.put("AVAILABLE_TIME_ZONES", TimeUtil.getAvailableTimeZones(locale));
         personalizeSettings.put("AVAILABLE_DATE_TIME_FORMATS", TimeUtil.getDateTimeFormats());
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return personalizeSettings;
   }

   public static void updateSettings(HttpServletRequest request, JSONObject requestParams, JSONObject uploadedFiles) {
      HttpSession session = request.getSession();
      Credential credential = AuthUtil.getUserCredential();
      Long userId = credential.getUserId();
      JSONObject userDetails = new JSONObject();

      try {
         JSONObject logoJson = uploadedFiles.getJSONObject("LOGO_PATH");
         JSONObject favIconJson = uploadedFiles.getJSONObject("FAVICON_PATH");
         File logoFile = logoJson.opt("FILE") != null ? (File)logoJson.opt("FILE") : null;
         String logoFileName = logoJson.optString("FILE_NAME", null);
         File favIconFile = favIconJson.opt("FILE") != null ? (File)favIconJson.opt("FILE") : null;
         String favIconFileName = favIconJson.optString("FILE_NAME", null);
         Long localeId = requestParams.has("SELECT_LANGUAGE") ? Long.parseLong(requestParams.optString("SELECT_LANGUAGE", null)) : 0L;
         userDetails.put("USER_LOCALE", localeId == 0L ? request.getLocale() : I18NUtil.getLocale(localeId, request.getLocale()));
         I18NUtil.setUserLocale(userId, localeId);
         String path = CommonUtil.getProductParamValue("APPBASE_PATH");
         if (path == null) {
            path = "webapps" + File.separator + "ads";
         } else {
            path = path.replaceAll("/", Matcher.quoteReplacement(File.separator));
         }

         String dir = System.getProperty("server.home") + File.separator + path + File.separator + IMAGE_LOCATION;
         boolean isValidLogofile = FileUtil.validateImageFileExtension(logoFileName, 5000L);
         boolean isValidIconfile = FileUtil.validateIconFileExtension(favIconFileName, 5000L);
         Date date = new Date(System.currentTimeMillis());
         SimpleDateFormat dateFormatter = new SimpleDateFormat("dd_MMM_yyyy_hh_mm_ss_SSS", Locale.ENGLISH);
         if (logoFile != null && logoFileName != null && !logoFileName.equals("") && isValidLogofile) {
            logoFileName = dateFormatter.format(date) + "_LOGO." + FilenameUtils.getExtension(logoFileName);
            com.manageengine.ads.fw.onpremise.util.FileUtil.storeFile(logoFile, logoFileName, dir);
            userDetails.put("LOGO_PATH", IMAGE_LOCATION + logoFileName);
            Logger.getLogger("ADSLogger").log(Level.INFO, "Stored location :: {0} :: {1}", new Object[]{dir, logoFileName});
         }

         if (favIconFile != null && favIconFileName != null && !favIconFileName.equals("") && isValidIconfile) {
            try {
               File saveDir = new File(dir);
               if (!saveDir.exists()) {
                  saveDir.mkdirs();
               }

               favIconFileName = dateFormatter.format(date) + "_FAVICON." + FilenameUtils.getExtension(favIconFileName);
               Logger.getLogger("ADSLogger").log(Level.INFO, "Stored location :: {0} :: {1}", new Object[]{dir, favIconFileName});
               File writeFile = SecurityFileUtil.getFile(dir + favIconFileName, dir);
               FileUtils.copyFile(favIconFile, writeFile);
               userDetails.put("FAVICON_PATH", IMAGE_LOCATION + favIconFileName);
               FileUtils.forceDelete(favIconFile);
            } catch (Exception var23) {
               Logger.getLogger("ADSLogger").log(Level.INFO, "", (Throwable)var23);
            }
         }

         Criteria c = new Criteria(Column.getColumn("ADSPersonalizeSettings", "USER_ID"), userId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSPersonalizeSettings", c);
         Row row = dO.isEmpty() ? new Row("ADSPersonalizeSettings") : dO.getRow("ADSPersonalizeSettings");
         updateSettings(userDetails, request, row, requestParams);
         if (dO.isEmpty()) {
            row.set("USER_ID", userId);
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         CommonUtil.getPersistence().update(dO);
         if (UserHandler.isAdmin(userId)) {
            dO = CommonUtil.getPersistence().get("ADSSystemDefaults", (Criteria)null);
            row = dO.getFirstRow("ADSSystemDefaults");
            updateSettings(userDetails, request, row, requestParams);
            dO.updateRow(row);
            CommonUtil.getPersistence().update(dO);
         }
      } catch (Exception var24) {
         var24.printStackTrace();
      }
   }

   private static void updateSettings(JSONObject personalizeSettings, HttpServletRequest request, Row row) {
      updateSettings(personalizeSettings, request, row, ServletRequestHandler.getRequestParameters(request));
   }

   private static void updateSettings(JSONObject personalizeSettings, HttpServletRequest request, Row row, JSONObject requestParams) {
      HttpSession session = request.getSession();

      try {
         for (String col : row.getColumns()) {
            if (personalizeSettings.has(col)) {
               row.set(col, MetaDataUtil.convert(personalizeSettings.optString(col, null), row.getColumnType(col)));
            } else if (requestParams.has(col) && requestParams.optString(col, null) != "") {
               row.set(col, MetaDataUtil.convert(requestParams.optString(col, null), row.getColumnType(col)));
               personalizeSettings.put(col, requestParams.optString(col, null));
            }
         }

         if (row.get("LOGO_PATH") != null && row.get("LOGO_PATH") != "") {
            personalizeSettings.put("LOGO_PATH", (String)row.get("LOGO_PATH"));
         }

         if (row.get("FAVICON_PATH") != null && row.get("FAVICON_PATH") != "") {
            personalizeSettings.put("FAVICON_PATH", (String)row.get("FAVICON_PATH"));
         }

         if (row.get("BROWSER_TITLE") == null || row.get("BROWSER_TITLE") == "") {
            String browserTitle = PersonalizeUtil.getDefaultSettings().optString("BROWSER_TITLE");
            row.set("BROWSER_TITLE", browserTitle);
            personalizeSettings.put("BROWSER_TITLE", browserTitle);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      session.setAttribute("AAA_SYSTEM_SETTINGS", personalizeSettings);
   }

   public static void updateDefaultSettings(HttpServletRequest request) {
      new JSONObject();

      try {
         HttpSession session = request.getSession();
         Credential credential = AuthUtil.getUserCredential();
         Long userId = credential.getUserId();
         DataObject dO = CommonUtil.getPersistence().get("ADSPersonalizeSettings", (Criteria)null);
         Criteria c = new Criteria(Column.getColumn("ADSPersonalizeSettings", "USER_ID"), userId, 0);
         dO.deleteRows("ADSPersonalizeSettings", c);
         CommonUtil.getPersistence().update(dO);
         DataObject dO1 = CommonUtil.getPersistence().get("ADSUserVsLocale", (Criteria)null);
         Criteria c1 = new Criteria(Column.getColumn("ADSUserVsLocale", "USER_ID"), userId, 0);
         dO1.deleteRows("ADSUserVsLocale", c1);
         CommonUtil.getPersistence().update(dO1);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static JSONObject getDateTimeFormat(HttpServletRequest request) {
      JSONObject dateFormat = new JSONObject();

      try {
         Long userId = AuthUtil.getUserCredential().getLoginId();
         dateFormat = PersonalizeUtil.getDateTimeFormat(userId, request);
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return dateFormat;
   }

   public static JSONObject updateLogonSettings(HttpServletRequest request, JSONObject userlogonDetails) {
      HttpSession session = request.getSession();
      Credential credential = AuthUtil.getUserCredential();
      Long userId = credential.getUserId();
      JSONObject status = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSPersonalizeSettings", "USER_ID"), userId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSPersonalizeSettings", c);
         Row row = dO.isEmpty() ? new Row("ADSPersonalizeSettings") : dO.getRow("ADSPersonalizeSettings");
         updateSettings(userlogonDetails, request, row);
         if (dO.isEmpty()) {
            if (!userlogonDetails.has("BROWSER_TITLE")) {
               row.set("BROWSER_TITLE", PersonalizeUtil.getDefaultSettings().get("BROWSER_TITLE"));
            }

            row.set("USER_ID", userId);
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         CommonUtil.getPersistence().update(dO);
         if (isDefaultAdmin(userId)) {
            dO = CommonUtil.getPersistence().get("ADSSystemDefaults", (Criteria)null);
            row = dO.getFirstRow("ADSSystemDefaults");
            updateSettings(userlogonDetails, request, row);
            dO.updateRow(row);
            CommonUtil.getPersistence().update(dO);
         }

         status.put("sSTATUS", "ads.admin.logonsettings.success");
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return status;
   }

   public static Boolean isDefaultAdmin(Long... userIds) {
      for (Long userId : userIds) {
         if (userId.equals(TechnicianUtil.getDefaultAdminuserId())) {
            return true;
         }
      }

      return false;
   }

   public static Boolean isDefaultAdmin(Long userId) {
      return userId.equals(TechnicianUtil.getDefaultAdminuserId());
   }

   public static Locale getUserLocale() {
      try {
         Locale defaultLocale = Locale.ENGLISH;
         long userId = AuthUtil.getUserCredential().getUserId();
         Long localeId = I18NUtil.getLocaleId(userId);
         if (localeId == null) {
            userId = AuthUtil.getUserId("admin", CommonUtil.getApplicationDomainName());
            localeId = I18NUtil.getLocaleId(userId);
         }

         Properties productDetails = CommonUtil.getProductDetails();
         String defaultLocaleStr = productDetails.containsKey("product.default_locale")
            ? productDetails.getProperty("product.default_locale")
            : CommonUtil.getProductParamValue("DEFAULT_LOCALE");
         boolean isLocalizedBuild = defaultLocaleStr != null ? !"en_US".equalsIgnoreCase(defaultLocaleStr) : true;
         return localeId != null ? I18NUtil.getLocale(localeId, defaultLocale) : (isLocalizedBuild ? I18NUtil.getDefaultLocale() : defaultLocale);
      } catch (Exception var7) {
         var7.printStackTrace();
         return Locale.ENGLISH;
      }
   }

   public static void updateADSSystemDefaults(String colName, String colValue) {
      try {
         DataObject dObj = CommonUtil.getPersistence().get("ADSSystemDefaults", (Criteria)null);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("ADSSystemDefaults");
            r.set(colName, colValue);
            dObj.updateRow(r);
            CommonUtil.getPersistence().update(dObj);
         } else {
            Row r = new Row("ADSSystemDefaults");
            r.set(colName, colValue);
            dObj.addRow(r);
            CommonUtil.getPersistence().add(dObj);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
