package com.manageengine.adssp.server.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CollectionsUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class PersonalizeHandler {
   public static final String SSP_USERPERSONAL_TABLE = "ADMPUsersPersonal";
   private static final Pattern PATTERN = Pattern.compile("%{1}\\w+%{1}");
   private static Logger logger = Logger.getLogger(PersonalizeHandler.class.getName());

   public static JSONObject getPersonalizeSettings(Long userId) {
      JSONObject personalizeSettings = new JSONObject();

      try {
         personalizeSettings = getUserPersonalizedSettings(userId);
         personalizeSettings.remove("TEMP_PWD");
         personalizeSettings.remove("PASSWORD_LAST_SET");
         Locale locale = (Locale)personalizeSettings.get("USER_LOCALE");
         personalizeSettings.put("AVAILABLE_TIME_ZONES", TimeZoneUtil.getAvailableTimeZones(locale));
         personalizeSettings.put("AVAILABLE_DATE_FORMATS", getAvailableFormats("SSPDateFormats"));
         personalizeSettings.put("AVAILABLE_TIME_FORMATS", getAvailableFormats("SSPTimeFormats"));
         if (ADSSPRoleHandler.isAdminUser(userId)) {
            personalizeSettings.put("NAMING_FORMATS", getWelcomeNameFormats());
         }

         personalizeSettings.put("LANGUAGE_LIST", getLocaleDetails());
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception occurred in getPersonalizeSettings :: " + var3.getMessage(), (Throwable)var3);
      }

      return personalizeSettings;
   }

   public static JSONObject getDisplaySettings(Long loginId) {
      JSONObject personalizeSettings = new JSONObject();

      try {
         personalizeSettings = getUserDisplaySettings(loginId);
         Locale locale = (Locale)personalizeSettings.get("USER_LOCALE");
         personalizeSettings.put("AVAILABLE_TIME_ZONES", TimeZoneUtil.getAvailableTimeZones(locale));
         personalizeSettings.put("AVAILABLE_DATE_FORMATS", getAvailableFormats("SSPDateFormats"));
         personalizeSettings.put("AVAILABLE_TIME_FORMATS", getAvailableFormats("SSPTimeFormats"));
         if (ADSSPRoleHandler.isAdminUser(loginId)) {
            personalizeSettings.put("NAMING_FORMATS", getWelcomeNameFormats());
         }

         personalizeSettings.put("LANGUAGE_LIST", getLocaleDetails());
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception occurred in getDisplaySettings :: " + var3.getMessage(), (Throwable)var3);
      }

      return personalizeSettings;
   }

   public static JSONObject getUserPersonalizedSettings(Long loginId) throws Exception {
      return getUserPersonalizedSettings(loginId, null);
   }

   public static JSONObject getUserPersonalizedSettings(Long loginId, Long policyId) throws Exception {
      JSONObject personalizeSettings = new JSONObject();
      boolean hidePersonalize = false;
      if (!ADSSPRoleHandler.isADSSPUser(loginId) && !ADSSPRoleHandler.isAdminUser(loginId)) {
         if (policyId != null) {
            hidePersonalize = AdvancedPolicyHandler.isHidePersonalizationEnabledForPolicy(policyId);
         } else {
            hidePersonalize = AdvancedPolicyHandler.isHidePersonalizationEnabled(loginId);
         }
      }

      Long[] userIds = hidePersonalize ? new Long[]{1L} : new Long[]{loginId, 1L};

      for (Long userId : userIds) {
         Criteria c = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), userId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", c);
         if (!dO.isEmpty()) {
            Row row = dO.getFirstRow("ADMPUsersPersonal");
            List<String> columns = row.getColumns();
            DBUtil.getRowAsJSONSupressOverwrite(row, personalizeSettings, columns);
            if (personalizeSettings.has("FLAT_UI_THEME")
               && personalizeSettings.has("FLAT_UI_CSS")
               && personalizeSettings.has("THEME_COLOR")
               && personalizeSettings.length() != 0
               && userId != 1L) {
               break;
            }
         }
      }

      Locale locale = null;
      if (!personalizeSettings.has("USER_LOCALE")) {
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
         if (localeId == -1L && (loginId == null || !loginId.equals(1L))) {
            localeId = ResourceBundleMgr.getInstance().getUserLocaleId(1L);
         }

         if (localeId == -1L) {
            localeId = 0L;
         }

         locale = localeId == 0L ? ResourceBundleMgr.getInstance().getDefaultLocale() : ResourceBundleMgr.getInstance().getLocale(localeId);
         personalizeSettings.put("USER_LOCALE", locale);
         personalizeSettings.put("SELECTED_LANGUAGE", localeId);
      } else {
         locale = (Locale)personalizeSettings.get("USER_LOCALE");
      }

      if (!personalizeSettings.has("TIME_ZONE")) {
         personalizeSettings.put("TIME_ZONE", TimeZone.getDefault().getID());
      }

      JSONObject logoProps = ADSSPPersUtil.getLogoProps();
      JSONObject welcomeNameJson = PolicyHandler.isLocalUserPolicyID(policyId) ? getUserDisplayName(loginId, policyId) : getUserDisplayName(loginId);
      personalizeSettings.put("LANGUAGE_LIST", getLocaleDetails());
      if (AuthUtil.getUserCredential() != null
         && !"ADSelfService Plus Authentication".equals(AuthUtil.getUserCredential().getDomainName())
         && !ADSSPRoleHandler.isAdminUser(loginId)) {
         personalizeSettings.put(
            "NAMING_FORMATS", getNamingFormats(loginId, AuthUtil.getUserCredential().getDomainName(), AuthUtil.getUserCredential().getLoginName())
         );
      }

      personalizeSettings.put("LOGO_PATH", logoProps.optString("LOGO_PATH"));
      personalizeSettings.put("LOGO_WIDTH", logoProps.optString("LOGO_WIDTH"));
      personalizeSettings.put("LOGO_HEIGHT", logoProps.optString("LOGO_HEIGHT"));
      personalizeSettings.put("WELCOME_NAME", welcomeNameJson.optString("WELCOME_NAME"));
      personalizeSettings.put("SELECTED_FORMAT_ID", welcomeNameJson.optString("SELECTED_FORMAT_ID"));
      personalizeSettings.put("TITLE", logoProps.optString("TITLE"));
      personalizeSettings.put("FAVICON_PATH", logoProps.optString("FAVICON_PATH"));
      personalizeSettings.put("EDIT_PWD_POLICY", ADSSPPersUtil.getSyMParameter("editPwdPolicy"));
      return personalizeSettings;
   }

   public static JSONObject getUserDisplaySettings(Long loginId) throws Exception {
      JSONObject displaySettings = new JSONObject();
      Long[] userIds = new Long(1L).equals(loginId) ? new Long[]{1L} : new Long[]{loginId, 1L};

      for (Long userId : userIds) {
         Criteria c = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), userId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", c);
         if (!dO.isEmpty()) {
            Row row = dO.getFirstRow("ADMPUsersPersonal");
            ArrayList<String> columns = new ArrayList<String>() {
               {
                  this.add("NAMING_FORMAT_ID");
                  this.add("TIME_ZONE");
                  this.add("DATE_FORMAT");
                  this.add("TIME_FORMAT");
               }
            };
            DBUtil.getRowAsJSON(row, displaySettings, columns);
            if (displaySettings.length() != 0 && userId != 1L) {
               break;
            }
         }
      }

      displaySettings.put("LOGIN_ID", loginId);
      Locale locale = null;
      Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
      if (localeId == -1L && (loginId == null || !loginId.equals(1L))) {
         localeId = ResourceBundleMgr.getInstance().getUserLocaleId(1L);
      }

      if (localeId == -1L) {
         localeId = 0L;
      }

      locale = localeId == 0L ? ResourceBundleMgr.getInstance().getDefaultLocale() : ResourceBundleMgr.getInstance().getLocale(localeId);
      displaySettings.put("USER_LOCALE", locale);
      displaySettings.put("SELECTED_LANGUAGE", localeId);
      if (!displaySettings.has("TIME_ZONE")) {
         displaySettings.put("TIME_ZONE", TimeZone.getDefault().getID());
      }

      JSONObject welcomeNameJson = getUserDisplayName(loginId);
      displaySettings.put("LANGUAGE_LIST", getLocaleDetails());
      if (AuthUtil.getUserCredential() != null
         && !"ADSelfService Plus Authentication".equals(AuthUtil.getUserCredential().getDomainName())
         && !ADSSPRoleHandler.isAdminUser(loginId)) {
         displaySettings.put(
            "NAMING_FORMATS", getNamingFormats(loginId, AuthUtil.getUserCredential().getDomainName(), AuthUtil.getUserCredential().getLoginName())
         );
      }

      displaySettings.put("WELCOME_NAME", welcomeNameJson.optString("WELCOME_NAME"));
      displaySettings.put("SELECTED_FORMAT_ID", welcomeNameJson.optString("SELECTED_FORMAT_ID"));
      displaySettings.put("EDIT_PWD_POLICY", ADSSPPersUtil.getSyMParameter("editPwdPolicy"));
      return displaySettings;
   }

   public static JSONObject getUserRebrandingSettings(Long loginId, ADSSPResourceBundle rb) throws Exception {
      JSONObject rebrandingSettings = getThemeProps(loginId);
      JSONObject logoProps = ADSSPPersUtil.getLogoProps();
      rebrandingSettings.put("LOGO_PATH", logoProps.optString("LOGO_PATH"));
      rebrandingSettings.put("LOGO_WIDTH", logoProps.optString("LOGO_WIDTH"));
      rebrandingSettings.put("LOGO_HEIGHT", logoProps.optString("LOGO_HEIGHT"));
      rebrandingSettings.put("TITLE", logoProps.optString("TITLE"));
      rebrandingSettings.put("FAVICON_PATH", logoProps.optString("FAVICON_PATH"));
      JSONObject logonPageProps = ADSSPPersUtil.getLogonPageProps();
      String logonButtonPropStr = logonPageProps.optString("LOGON_BUTTON_PROPERTIES");
      JSONArray logonButtonProps = new JSONArray(logonButtonPropStr);
      setTextValueForLogonButtonProps(logonButtonProps, rb);
      rebrandingSettings.put("LOGON_BUTTON_PROPERTIES", logonButtonProps);
      rebrandingSettings.put("LOGIN_BG_IMAGE_PATH", logonPageProps.optString("LOGIN_BG_IMAGE_PATH"));
      return rebrandingSettings;
   }

   public static JSONArray setTextValueForLogonButtonProps(JSONArray logonBtnProps, ADSSPResourceBundle rb) {
      try {
         for (int i = 0; i < logonBtnProps.length(); i++) {
            JSONObject logonBtnProp = logonBtnProps.getJSONObject(i);
            String textKey = logonBtnProp.optString("TEXT_KEY", null);
            logonBtnProp.put("TEXT_VALUE", rb.getString(textKey));
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception occurred in setTextValueForLogonButtonProps :: " + var5.getMessage(), (Throwable)var5);
      }

      return logonBtnProps;
   }

   public static JSONArray alterTextKeyForLogonButtonProps(JSONArray logonBtnProps, ADSSPResourceBundle rb) {
      try {
         for (int i = 0; i < logonBtnProps.length(); i++) {
            JSONObject logonBtnProp = logonBtnProps.getJSONObject(i);
            String textKey = logonBtnProp.optString("TEXT_KEY", null);
            String textValue = logonBtnProp.optString("TEXT_VALUE", null);
            if (!textValue.trim().equals(rb.getString(textKey))) {
               logonBtnProp.put("TEXT_KEY", textValue);
            }

            logonBtnProp.remove("TEXT_VALUE");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception occurred in setTextValueForLogonButtonProps :: " + var6.getMessage(), (Throwable)var6);
      }

      return logonBtnProps;
   }

   public static JSONObject getUserDisplayName(Long loginId) {
      return getUserDisplayName(loginId, null);
   }

   public static JSONObject getUserDisplayName(Long loginId, Long policyId) {
      String displayName = null;
      JSONObject json = new JSONObject();
      boolean hidePersonalize = false;

      try {
         if (!ADSSPRoleHandler.isADSSPUser(loginId) && !PolicyHandler.isLocalUserPolicyID(policyId)) {
            Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
            String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
            String loginName = domainDetails.getProperty("LOGIN_NAME");
            if (!ADSSPRoleHandler.isAdminUser(loginId)) {
               if (policyId != null) {
                  hidePersonalize = AdvancedPolicyHandler.isHidePersonalizationEnabledForPolicy(policyId);
               } else {
                  hidePersonalize = AdvancedPolicyHandler.isHidePersonalizationEnabled(loginName, domainName);
               }
            }

            String tN = "ADMPUsersPersonal";
            Long[] userIds = hidePersonalize ? new Long[]{1L} : new Long[]{loginId, 1L};
            Long formatId = null;
            DataObject o = null;

            try {
               for (Long userId : userIds) {
                  Criteria c = new Criteria(Column.getColumn(tN, "LOGIN_ID"), userId, 0);
                  o = CommonUtil.getPersistence(new boolean[0]).get(tN, c);
                  if (!o.isEmpty()) {
                     Row r = o.getFirstRow(tN);
                     formatId = (Long)r.get("NAMING_FORMAT_ID");
                  }

                  if (formatId != null && userId != 1L) {
                     break;
                  }
               }

               if (formatId == null) {
                  formatId = (Long)getDefaultNamingFormat("FORMAT_ID");
               }

               Criteria cx = new Criteria(Column.getColumn("SSPNamingFormats", "FORMAT_ID"), formatId, 0);
               cx = cx.or(new Criteria(Column.getColumn("SSPNamingFormats", "IS_DEFAULT"), "1", 0));
               o = CommonUtil.getPersistence(new boolean[0]).get("SSPNamingFormats", cx);
               Properties attribDetails = getNamingProperties(loginName, domainName, o);
               Properties attribValues = (Properties)attribDetails.get("attribValues");
               String[] allAttrib = (String[])attribDetails.get("attribList");
               if (!o.isEmpty()) {
                  Row r = o.getRow("SSPNamingFormats", new Criteria(Column.getColumn("SSPNamingFormats", "FORMAT_ID"), formatId, 0));
                  if (r != null) {
                     displayName = r.get("FORMAT_VALUE") != null ? (String)r.get("FORMAT_VALUE") : "1";
                     displayName = replaceNames(allAttrib, attribValues, displayName);
                     if (displayName == null) {
                        displayName = (String)getDefaultNamingFormat("FORMAT_VALUE");
                        displayName = replaceNames(allAttrib, attribValues, displayName);
                        if (displayName == null) {
                           displayName = loginName;
                        } else {
                           formatId = (Long)getDefaultNamingFormat("FORMAT_ID");
                        }
                     }
                  } else {
                     displayName = loginName;
                  }
               } else {
                  displayName = loginName;
               }
            } catch (Exception var18) {
               logger.log(Level.SEVERE, ":: Exception occurred in getUserDisplayName :: " + var18.getMessage(), (Throwable)var18);
            }

            json.put("SELECTED_FORMAT_ID", formatId);
         } else {
            displayName = ADAuthHandler.getLoginUserDetails(loginId).getProperty("LOGIN_NAME");
         }

         json.put("WELCOME_NAME", displayName);
      } catch (Exception var19) {
         logger.log(Level.SEVERE, ":: Exception occurred in getUserDisplayName :: " + var19.getMessage(), (Throwable)var19);
      }

      return json;
   }

   public static JSONArray getWelcomeNameFormats() {
      JSONArray namingFormats = new JSONArray();

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPNamingFormats", (Criteria)null);
         Iterator iterator = dataObject.getRows("SSPNamingFormats");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            JSONObject namingFormat = new JSONObject();
            namingFormat.put("SERVER_VALUE", row.get("FORMAT_ID"));
            namingFormat.put("CLIENT_VALUE", row.get("FORMAT_NAME"));
            namingFormat.put("isDefault", row.get("IS_DEFAULT"));
            namingFormats.put(namingFormat);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception occurred in getWelcomeNameFormats :: " + var5.getMessage(), (Throwable)var5);
      }

      return namingFormats;
   }

   public static Object getDefaultNamingFormat(String column) {
      Object defaulNamingDetails = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPNamingFormats", "IS_DEFAULT"), 1, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPNamingFormats", crit);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("SSPNamingFormats");
            defaulNamingDetails = r.get(column);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception occurred in getDefaultNamingFormat :: " + var5.getMessage(), (Throwable)var5);
      }

      return defaulNamingDetails;
   }

   public static Properties getNamingProperties(String loginName, String domainName, DataObject dataObject) {
      StringBuffer allFormatValue = new StringBuffer();
      Properties attributeDetails = new Properties();

      try {
         Iterator ite = dataObject.get("SSPNamingFormats", "FORMAT_VALUE");

         while (ite.hasNext()) {
            allFormatValue.append((String)ite.next());
         }

         Matcher matcher = PATTERN.matcher(allFormatValue);
         Properties attribValues = null;
         ArrayList allAttribList = new ArrayList();

         while (matcher.find()) {
            String attribute = allFormatValue.substring(matcher.start() + 1, matcher.end() - 1);
            allAttribList.add(attribute);
         }

         String[] allAttrib = allAttribList.toArray(new String[allAttribList.size()]);
         attribValues = UserUtil.getUserObjectDetails(loginName, domainName, allAttrib);
         attributeDetails.put("attribValues", attribValues);
         attributeDetails.put("attribList", allAttrib);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, ":: Exception occurred in getNamingProperties :: " + var10.getMessage(), (Throwable)var10);
      }

      return attributeDetails;
   }

   public static String replaceNames(String[] allAttrib, Properties attribValues, String displayName) {
      for (String attrib : allAttrib) {
         Pattern PATTERN = Pattern.compile("%" + attrib + "%");
         Matcher matcher = PATTERN.matcher(displayName);
         String value = (String)attribValues.get(attrib);
         if (value == null && displayName.indexOf(attrib) != -1) {
            displayName = null;
            break;
         }

         displayName = matcher.replaceAll(Matcher.quoteReplacement(attribValues.getProperty(attrib, "")));
      }

      return displayName;
   }

   public static void setUserPersonal(Long loginId, JSONObject props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow("ADMPUsersPersonal");
            Iterator keys = props.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               if (!key.equals("THEME_FONT_SIZE") && !key.equals("THEME_FONT_FAMILY")) {
                  if (!key.equals("LOCALE_ID")) {
                     if (props.get(key) == JSONObject.NULL) {
                        r.set(key, null);
                     } else {
                        r.set(key, props.get(key));
                     }
                  }
               } else if (r.get(key) == null) {
                  r.set(key, props.get(key));
               }
            }

            o.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(o);
         } else {
            Row r = new Row("ADMPUsersPersonal");
            Iterator keys = props.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               if (!key.equals("LOCALE_ID")) {
                  r.set(key, props.get(key));
               }
            }

            o.addRow(r);
            CommonUtil.getPersistence(new boolean[0]).add(o);
         }

         if (loginId == 1L && props.has("FLAT_UI_CSS")) {
            updateLoginPageCSS(props.optString("FLAT_UI_CSS", null));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception occurred in setUserPersonal :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static void updateLoginPageCSS(String cssString) {
      String loginPageThemeFilePath = FileUtil.WEBAPP_HOME + File.separator + "styles" + File.separator + "loginPageTheme.css";

      try {
         if (FileUtil.isWritePermitted(new File(loginPageThemeFilePath).getCanonicalPath(), FileUtil.WHITE_LISTED_FILE_PATHS.PERSONALIZE_PORTAL)) {
            cssString = cssString != null && cssString != "null" ? cssString : "";
            BufferedWriter bufferedWriter = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(loginPageThemeFilePath), StandardCharsets.UTF_8));
            bufferedWriter.write(cssString);
            bufferedWriter.close();
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception occurred in updateLoginPageCSS :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static JSONArray getAvailableFormats(String tableName) throws Exception {
      JSONArray formats = null;

      try {
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableName, (Criteria)null);
         if (!dO.isEmpty()) {
            formats = new JSONArray();
            Iterator it = dO.getRows(tableName);

            while (it.hasNext()) {
               Row row = (Row)it.next();
               JSONObject formatList = new JSONObject();
               formatList.put("UNIQUE_ID", row.get("UNIQUE_ID"));
               formatList.put("SERVER_VALUE", row.get("SERVER_VALUE"));
               formatList.put("CLIENT_VALUE", row.get("CLIENT_VALUE"));
               formats.put(formatList);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception occurred in getAvailableFormats :: " + var6.getMessage(), (Throwable)var6);
      }

      return formats;
   }

   public static JSONArray getLocaleDetails() throws Exception {
      JSONArray languageList = new JSONArray();

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("LocaleDetails"));
         sq.addSelectColumn(Column.getColumn("LocaleDetails", "*"));
         sq.setCriteria((Criteria)null);
         sq.addSortColumn(new SortColumn(Column.getColumn("LocaleDetails", "LOCALE_ID"), true));
         Criteria criteria = null;
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("LocaleDetails");

            while (it.hasNext()) {
               JSONObject locale = new JSONObject();
               Row r = (Row)it.next();
               locale.put("CLIENT_VALUE", r.get("LOCALE_DISPLAY"));
               locale.put("SERVER_VALUE", r.get("LOCALE_ID"));
               locale.put("LOCALE_LANG_COUNTRY", r.get("LOCALE_LANGUAGE") + "_" + r.get("LOCALE_COUNTRY"));
               languageList.put(locale);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception occurred in getLocaleDetails :: " + var7.getMessage(), (Throwable)var7);
      }

      return languageList;
   }

   public static JSONArray getAvailableFonts(String tableName) throws Exception {
      JSONArray formats = null;

      try {
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableName, (Criteria)null);
         if (!dO.isEmpty()) {
            SortColumn sortColumn = new SortColumn(Column.getColumn(tableName, "CLIENT_VALUE"), true);
            dO.sortRows(tableName, new SortColumn[]{sortColumn});
            formats = new JSONArray();
            Iterator it = dO.getRows(tableName);

            while (it.hasNext()) {
               Row row = (Row)it.next();
               JSONObject formatList = new JSONObject();
               formatList.put("UNIQUE_ID", row.get("UNIQUE_ID"));
               formatList.put("SERVER_VALUE", row.get("SERVER_VALUE"));
               formatList.put("CLIENT_VALUE", row.get("CLIENT_VALUE"));
               formats.put(formatList);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception occurred in getAvailableFonts :: " + var7.getMessage(), (Throwable)var7);
      }

      return formats;
   }

   public static void setTitleIcon(String imagePath) {
      try {
         Criteria crit = new Criteria(new Column("SSPASCustomValues", "AGENT_ID"), "-1", 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPASCustomValues", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPASCustomValues");
            r.set("TITLE_ICON", imagePath);
            obj.updateRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).update(obj);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception occurred in setTitleIcon :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static JSONArray getNamingFormats(Long loginId, String domainName, String loginName) {
      JSONArray namingFormats = new JSONArray();

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPNamingFormats", (Criteria)null);
         Properties attribDetails = getNamingProperties(loginName, domainName, dataObject);
         Properties attribValues = (Properties)attribDetails.get("attribValues");
         String[] allAttrib = (String[])attribDetails.get("attribList");
         Iterator iterator = dataObject.getRows("SSPNamingFormats");

         try {
            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String name = (String)row.get("FORMAT_VALUE");
               name = replaceNames(allAttrib, attribValues, name);
               if (name != null) {
                  JSONObject namingFormat = new JSONObject();
                  namingFormat.put("SERVER_VALUE", row.get("FORMAT_ID"));
                  namingFormat.put("CLIENT_VALUE", name);
                  namingFormat.put("isDefault", row.get("IS_DEFAULT"));
                  namingFormats.put(namingFormat);
               }
            }
         } catch (Exception var12) {
            logger.log(Level.SEVERE, ":: Exception occurred in getNamingFormats :: " + var12.getMessage(), (Throwable)var12);
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, ":: Exception occurred in getNamingFormats :: " + var13.getMessage(), (Throwable)var13);
      }

      return namingFormats;
   }

   public static JSONObject getThemeProps(Long loginId) throws Exception {
      JSONObject rebrandingSettings = new JSONObject();
      rebrandingSettings.put("LOGIN_ID", loginId);
      Long[] userIds = new Long(1L).equals(loginId) ? new Long[]{1L} : new Long[]{loginId, 1L};

      for (Long userId : userIds) {
         Criteria c = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), userId, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", c);
         if (!dO.isEmpty()) {
            Row row = dO.getFirstRow("ADMPUsersPersonal");
            ArrayList<String> columns = new ArrayList<String>() {
               {
                  this.add("THEME_COLOR");
                  this.add("FLAT_UI_THEME");
                  this.add("FLAT_UI_CSS");
               }
            };
            DBUtil.getRowAsJSONSupressOverwrite(row, rebrandingSettings, columns);
            if (rebrandingSettings.has("FLAT_UI_THEME")
               && rebrandingSettings.has("FLAT_UI_CSS")
               && rebrandingSettings.has("THEME_COLOR")
               && rebrandingSettings.length() != 0
               && userId != 1L) {
               break;
            }
         }
      }

      return rebrandingSettings;
   }

   public static void validateMobileHomeViewProps(JSONArray homeViewProps) throws ADSSPException {
      ArrayList<String> actionList = new ArrayList<>();
      ArrayList<String> nonSortableActionList = new ArrayList<>();

      for (int i = 0; i < homeViewProps.length(); i++) {
         JSONObject jsonObject = homeViewProps.getJSONObject(i);
         if (!jsonObject.optBoolean("IS_SORTABLE")) {
            if (i < homeViewProps.length() - MobileUtil.mobileHomeViewNonSortableActionKeys.length) {
               throw new ADSSPException("adssp.common.error.inavlid_request");
            }

            nonSortableActionList.add(jsonObject.optString("ACTION"));
         }

         actionList.add(jsonObject.optString("ACTION"));
      }

      CollectionsUtil.checkForDuplicates(actionList);
      CollectionsUtil.checkForOrder(nonSortableActionList, MobileUtil.mobileHomeViewNonSortableActionKeys);
   }
}
