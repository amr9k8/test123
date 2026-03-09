package com.adventnet.sym.adsm.common.server.mobile;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class MobileUtil {
   public static final String SSP_MOBILE_APP_SETTINGS = "SSPMobileAppSettings";
   public static final String ALLOW_ROOTED_DEVICES = "ALLOW_ROOTED_DEVICES";
   public static final String HOME_VIEW_PROPERTIES = "HOME_VIEW_PROPERTIES";
   public static final String FORCE_SSL_PINNING = "FORCE_SSL_PINNING";
   public static final String FORCE_TLS_VALIDATION = "FORCE_TLS_VALIDATION";
   public static final String MOBILE_AUTO_LOGIN = "MOBILE_AUTO_LOGIN";
   public static final String RESTRICT_MOBILE_ACCESS = "RESTRICT_MOBILE_ACCESS";
   public static final String MOBILE_SHOW_DOMAIN_LIST = "MOBILE_SHOW_DOMAIN_LIST";
   public static final String MOBILE_LOGO = "MOBILE_LOGO";
   public static final String PUSH_CONF_ALERT_DISABL_PERIOD = "PUSH_CONF_ALERT_DISABL_PERIOD";
   public static final String MOBILE_SELECT_DOMAIN_OPTION = "MOBILE_SELECT_DOMAIN_OPTION";
   public static String[] mobFormElements = new String[]{"MOBILE_AUTO_LOGIN"};
   public static String[] mobFormElemTxt = new String[]{
      "adssp.admin.customize.logon_settgs.enable_mobile_auto_login", "adssp.admin.customize.logon_settings.hide_mobile_site"
   };
   public static final String KEY = "KEY";
   public static final String TXT_VALUE = "TXT_VALUE";
   public static final String ACTION = "ACTION";
   public static final String ENABLED_STATUS = "ENABLED_STATUS";
   public static final String TEXT = "TEXT";
   public static String[] mobCustomParams = new String[]{"KEY", "TXT_VALUE", "ACTION", "ENABLED_STATUS"};
   public static final String MOB_HOME_RESET = "MOB_HOME_RESET";
   public static final String MOB_HOME_UNLOCK = "MOB_HOME_UNLOCK";
   public static final String MOB_HOME_CHANGEPWD = "MOB_HOME_CHANGEPWD";
   public static final String MOB_HOME_SS = "MOB_HOME_SS";
   public static final String MOB_HOME_LOGIN = "MOB_HOME_LOGIN";
   public static final String MOB_HOME_FEEDBACK = "MOB_HOME_FEEDBACK";
   public static final String MOB_HOME_HELP = "MOB_HOME_HELP";
   public static final int BROWSER_BIT_VALUE = 1;
   public static final int APP_BIT_VALUE = 2;
   public static String[] mobileSettngColumns = new String[]{
      "HOME_VIEW_PROPERTIES",
      "MOBILE_AUTO_LOGIN",
      "RESTRICT_MOBILE_ACCESS",
      "FORCE_TLS_VALIDATION",
      "FORCE_SSL_PINNING",
      "MOBILE_SHOW_DOMAIN_LIST",
      "MOBILE_SELECT_DOMAIN_OPTION",
      "MOBILE_LOGO"
   };
   public static final String RESET_BTN_LINK = "../m/mSelfService?operation=reset&init=true";
   public static final String UNLOCK_BTN_LINK = "../m/mSelfService?operation=unlock&init=true";
   public static final String LOGIN_BTN_LINK = "../m/mAuthorization.do?isMobile=true";
   public static final String ACTION_BTN_ICON = "ACTION_BTN_ICON";
   public static final String ACTION_BTN_LINK = "ACTION_BTN_LINK";
   public static final String CHANGE_PASSWORD_API = "/RestAPI/ChangePasswordAPI";
   public static final String ENROLLMENT_API = "/RestAPI/EnrollmentAPI";
   public static final String BACKUP_CODE_API = "/RestAPI/MFARecoveryAPI";
   private static Logger logger = Logger.getLogger(MobileUtil.class.getName());

   public static boolean isMobileAccess(HttpServletRequest request) {
      return isNativeApp(request) || isMobile(request);
   }

   public static boolean isNativeApp(HttpServletRequest request) {
      if (request != null && request.getHeader("User-Agent") != null) {
         String ua = request.getHeader("User-Agent").toLowerCase();
         return ua.contains("napp");
      } else {
         return false;
      }
   }

   public static boolean isMobile(HttpServletRequest request) {
      if (request == null) {
         return false;
      } else if (request.getHeader("User-Agent") == null) {
         return false;
      } else {
         String ua = request.getHeader("User-Agent").toLowerCase();
         String contextURL = request.getContextPath() + "/m/";
         return isUserAgentMobile(ua) && (request.getRequestURI().startsWith("/m/") || request.getRequestURI().startsWith(contextURL));
      }
   }

   public static boolean isUserAgentMobile(String ua) {
      return ua.indexOf("android") != -1 || ua.indexOf("blackberry") != -1 || ua.indexOf("iemobile") != -1 || ua.indexOf("mobile") != -1;
   }

   public static String getMobileProvider(HttpServletRequest request) {
      String ua = request.getHeader("User-Agent").toLowerCase();
      return ua.equals("napp_android") ? "NApp_Android" : "NApp_IOS";
   }

   public static Long convertVersionToLong(String version) {
      version = version.trim();
      String[] subPart = version.split("\\.");
      version = "";

      for (int i = 0; i < subPart.length; i++) {
         version = version + subPart[i];
      }

      return version.equals("") ? null : Long.valueOf(version);
   }

   public static boolean isProviderAndroid(HttpServletRequest request) {
      String provider = getMobileProvider(request);
      return provider.equalsIgnoreCase("NApp_Android");
   }

   public static Boolean isMFASupportedApp(HttpServletRequest request) {
      return isThisFeatureSupported(request, 126L, 128L);
   }

   public static Boolean isMultipleMobFormatSupported(HttpServletRequest request) {
      return isThisFeatureSupported(request, 129L, 132L);
   }

   public static boolean isADSQASupported(HttpServletRequest request) {
      return isThisFeatureSupported(request, 131L, 134L);
   }

   public static boolean isSAMLSupported(HttpServletRequest request) {
      return isThisFeatureSupported(request, 152L, 148L);
   }

   public static boolean isLowerVersion(HttpServletRequest request) {
      return !isThisFeatureSupported(request, 136L, 1L);
   }

   public static Boolean isThisFeatureSupported(HttpServletRequest request, Long minAndroidVersion, Long minIOSVersion) {
      JSONObject requestObject = new JSONObject();

      try {
         MFAUtil.parseRequestForMFA(request, requestObject);
         return isThisFeatureSupported(requestObject, minAndroidVersion, minIOSVersion);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var5);
         return true;
      }
   }

   public static Boolean isThisFeatureSupported(JSONObject requestObject, Long minAndroidVersion, Long minIOSVersion) throws Exception {
      String appVersion = requestObject.optString("APP_VERSION");
      if (appVersion == null) {
         return false;
      } else {
         if (requestObject.optBoolean("IS_NATIVE_APP")) {
            Long version = convertVersionToLong(appVersion);
            boolean isAndroid = requestObject.optString("MOBILE_PROVIDER").equals("NApp_Android");
            if (isAndroid && version >= minAndroidVersion || !isAndroid && version >= minIOSVersion) {
               return true;
            }
         }

         return false;
      }
   }

   public static JSONObject getMobileAppSettings() {
      JSONObject appSettingProp = null;

      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            appSettingProp = new JSONObject();
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");

            for (int index = 0; index < mobileSettngColumns.length; index++) {
               String key = mobileSettngColumns[index];
               appSettingProp.put(key, appSettingRow.get(key));
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var5);
      }

      return appSettingProp;
   }

   public static int getMobileAuthEnrolmentAllowedDevicesCount() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            return (Integer)appSettingRow.get("MAX_NOS_DEVICES_ONEAUTH_ENROLLMENT");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var2);
      }

      return 0;
   }

   public static boolean checkMobileAuthEnrollmentAllowed(Long loginId, String oneAuthUniqueToken) {
      try {
         long userEnrolledDeviceCount = 0L;
         Criteria cri = new Criteria(new Column("SSPMobileOneAuthEnrollment", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", cri);
         if (dataObject.isEmpty()) {
            return true;
         }

         userEnrolledDeviceCount = dataObject.size("SSPMobileOneAuthEnrollment");
         Criteria criteria = new Criteria(new Column("SSPMobileOneAuthEnrollment", "UNIQUE_TOKEN"), oneAuthUniqueToken, 0);
         if (dataObject.getRow("SSPMobileOneAuthEnrollment", criteria) != null) {
            return true;
         }

         if (userEnrolledDeviceCount < getMobileAuthEnrolmentAllowedDevicesCount()) {
            return true;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var7);
      }

      return false;
   }

   public static void updateMobileAppSettings(JSONObject appSettingProp, ADSResourceBundle mobI18N) {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            verifyCustomText(appSettingProp, mobI18N);
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            Iterator keys = appSettingProp.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               appSettingRow.set(key, appSettingProp.optString(key, null));
            }

            dataObj.updateRow(appSettingRow);
            CommonUtil.getPersistence().update(dataObj);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var6);
      }
   }

   private static void verifyCustomText(JSONObject appSettingProp, ADSResourceBundle mobI18N) {
      try {
         JSONArray homeViewProperties = new JSONArray(appSettingProp.optString("HOME_VIEW_PROPERTIES", "[]"));
         boolean isCustomized = false;

         for (int i = 0; i < homeViewProperties.length(); i++) {
            JSONObject prop = homeViewProperties.getJSONObject(i);
            if (!prop.has("TEXT") || !prop.optString("TEXT", null).equals(mobI18N.getString(prop.optString("TXT_VALUE", null)))) {
               isCustomized = true;
               break;
            }

            prop.remove("TEXT");
         }

         if (!isCustomized) {
            appSettingProp.put("HOME_VIEW_PROPERTIES", homeViewProperties);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var6);
      }
   }

   public static Boolean isMobileAppSettingEnabled(String columnName) {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            return (Boolean)appSettingRow.get(columnName);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var3);
      }

      return false;
   }

   public static Boolean showDomainList() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            return (Boolean)appSettingRow.get("MOBILE_SHOW_DOMAIN_LIST");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var2);
      }

      return true;
   }

   public static Boolean getSelectDomainOption() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            return (Boolean)appSettingRow.get("MOBILE_SELECT_DOMAIN_OPTION");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var2);
      }

      return true;
   }

   public static Boolean isAutoLoginEnabled() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            return (Boolean)appSettingRow.get("MOBILE_AUTO_LOGIN");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var2);
      }

      return false;
   }

   public static int getPNConfigAlertDisablePeriod() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            return ((Long)appSettingRow.get("PUSH_CONF_ALERT_DISABL_PERIOD")).intValue();
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var2);
      }

      return 0;
   }

   public static Boolean isMobileSiteAccessRestricted(String requestURI) {
      boolean isMobSiteRestricted = false;

      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            int mobileAccessRestriction = ((Long)appSettingRow.get("RESTRICT_MOBILE_ACCESS")).intValue();
            isMobSiteRestricted = (1 & mobileAccessRestriction) == 1;
         }

         if (isMobSiteRestricted) {
            if (requestURI.contains("mDeviceEnrollment") && IOSProfileConfigHandler.isMPMConfigured()) {
               isMobSiteRestricted = false;
            }
         } else if (requestURI.contains("mReset")) {
            isMobSiteRestricted = !isResetOptEnabled();
         } else if (requestURI.contains("mUnlock")) {
            isMobSiteRestricted = !isUnlockOptEnabled();
         } else if (requestURI.contains("mAuthorization")) {
            isMobSiteRestricted = !isLoginOptEnabled() && !isChangePwdOptEnabled();
         } else if (requestURI.contains("mDeviceEnrollment") && !IOSProfileConfigHandler.isMPMConfigured()) {
            isMobSiteRestricted = true;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var5);
      }

      return isMobSiteRestricted;
   }

   public static Boolean isMobileAppAccessRestricted() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            int mobileAccessRestriction = ((Long)appSettingRow.get("RESTRICT_MOBILE_ACCESS")).intValue();
            return (2 & mobileAccessRestriction) == 2;
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var3);
      }

      return false;
   }

   public static Boolean isRootedDeviceAllowed() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            return (Boolean)appSettingRow.get("ALLOW_ROOTED_DEVICES");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var2);
      }

      return false;
   }

   public static JSONObject getActionBtnProp(String actionBtn) {
      JSONObject actionBtnProp = new JSONObject();

      try {
         if (actionBtn.equals("MOB_HOME_RESET")) {
            actionBtnProp.put("ACTION_BTN_LINK", "../m/mSelfService?operation=reset&init=true");
            actionBtnProp.put("ACTION_BTN_ICON", "resetBtnIcon");
         } else if (actionBtn.equals("MOB_HOME_UNLOCK")) {
            actionBtnProp.put("ACTION_BTN_LINK", "../m/mSelfService?operation=unlock&init=true");
            actionBtnProp.put("ACTION_BTN_ICON", "unlockBtnIcon");
         } else if (actionBtn.equals("MOB_HOME_CHANGEPWD")) {
            actionBtnProp.put("ACTION_BTN_LINK", "../m/mAuthorization.do?isMobile=true");
            actionBtnProp.put("ACTION_BTN_ICON", "chPwdBtnIcon");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var3);
      }

      return actionBtnProp;
   }

   public static String getMobLogoPath() {
      String imageDir = System.getProperty("server.home") + File.separator + "webapps" + File.separator + "adssp" + File.separator;

      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            String mobLogoPath = (String)appSettingRow.get("MOBILE_LOGO");
            if (mobLogoPath != null && !mobLogoPath.equals("") && new File(imageDir + mobLogoPath).exists()) {
               return mobLogoPath;
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var4);
      }

      return null;
   }

   public static boolean isMobDefaultLogo() {
      try {
         String mobLogoPath = getMobLogoPath();
         if (mobLogoPath != null) {
            return false;
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var1);
      }

      return true;
   }

   public static boolean isResetOptEnabled() {
      return getActionKeyEnabledStatus("MOB_HOME_RESET");
   }

   public static boolean isUnlockOptEnabled() {
      return getActionKeyEnabledStatus("MOB_HOME_UNLOCK");
   }

   public static boolean isLoginOptEnabled() {
      return getActionKeyEnabledStatus("MOB_HOME_LOGIN");
   }

   public static boolean isChangePwdOptEnabled() {
      return getActionKeyEnabledStatus("MOB_HOME_CHANGEPWD");
   }

   public static boolean isServSettngOptEnabled() {
      return getActionKeyEnabledStatus("MOB_HOME_SS");
   }

   public static boolean getActionKeyEnabledStatus(String actionKey) {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            String viewProps = (String)appSettingRow.get("HOME_VIEW_PROPERTIES");
            JSONArray homeViewProperties = new JSONArray(viewProps);
            if (homeViewProperties != null && homeViewProperties.length() > 0) {
               for (int index = 0; index < homeViewProperties.length(); index++) {
                  JSONObject homeViewProp = homeViewProperties.getJSONObject(index);
                  if (homeViewProp.has("ACTION") && homeViewProp.optString("KEY", null).equals(actionKey)) {
                     return homeViewProp.getBoolean("ENABLED_STATUS");
                  }
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var7);
      }

      return true;
   }

   public static void removeTempImage() {
      String imageDir = System.getProperty("user.dir") + File.separator + ".." + File.separator + "webapps" + File.separator + "adssp" + File.separator;

      try {
         File tempLogoImg = new File(imageDir + "/temp/tempMobPreview.jpeg");
         if (tempLogoImg.exists()) {
            tempLogoImg.delete();
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var2);
      }
   }

   public static void resetMobileSettings() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row oldRow = dataObj.getFirstRow("SSPMobileAppSettings");
            dataObj.deleteRow(oldRow);
            CommonUtil.getPersistence().update(dataObj);
            addDefaultMobileSettings();
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var2);
      }
   }

   private static void addDefaultMobileSettings() {
      String mobileHomeSettings = "[{\"KEY\":\"MOB_HOME_RESET\",\"TXT_VALUE\":\"adssp.mobile.home.button.password_reset\",\"ACTION\":\"resetPassword\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_UNLOCK\",\"TXT_VALUE\":\"adssp.mobile.home.button.account_unlock\",\"ACTION\":\"unlockAccount\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_CHANGEPWD\",\"TXT_VALUE\":\"adssp.mobile.home.button.password_change\",\"ACTION\":\"changePwd\",\"ENABLED_STATUS\":\"false\"},{\"KEY\":\"MOB_HOME_SS\",\"TXT_VALUE\":\"adssp.mobile.home.button.server_settings\",\"ACTION\":\"serverSettings\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_LOGIN\",\"TXT_VALUE\":\"adssp.mobile.login.button.login\",\"ACTION\":\"login\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_HELP\",\"TXT_VALUE\":\"adssp.mobile.home.button.help\",\"ACTION\":\"help\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_FEEDBACK\",\"TXT_VALUE\":\"adssp.mobile.home.button.feedback\",\"ACTION\":\"feedback\",\"ENABLED_STATUS\":\"true\"}]";

      try {
         DataObject dataObj = CommonUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         Row newRow = new Row("SSPMobileAppSettings");
         newRow.set("HOME_VIEW_PROPERTIES", mobileHomeSettings);
         dataObj.addRow(newRow);
         CommonUtil.getPersistence().add(dataObj);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var3);
      }
   }

   public static boolean isActionPermitted(HttpServletRequest request) {
      String pssoperation = request.getParameter("PSS_OPERATION");
      String operation = request.getParameter("operation");
      String selfServiceOperation = request.getParameter("SELF_SERVICE_OPERATION");
      return (!"unlock".equals(pssoperation) || isUnlockOptEnabled())
         && (!"reset".equals(pssoperation) || isResetOptEnabled())
         && (!"login".equals(selfServiceOperation) || isLoginOptEnabled())
         && (!"changePwd".equals(selfServiceOperation) || isChangePwdOptEnabled());
   }

   public static List<String> getNonSupportedList(HttpServletRequest request) {
      List<String> nonSupMandList = new ArrayList<>();
      boolean isMobileSite = isMobile(request);
      boolean isNativeApp = isNativeApp(request);
      if (isMobileSite || isNativeApp) {
         nonSupMandList.add(String.valueOf(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID));
         nonSupMandList.add(String.valueOf(IdentityVerifyHandler.TOTP_VERIFICATION_ID));
         if (isMobileSite) {
            nonSupMandList.add(String.valueOf(IdentityVerifyHandler.PN_VERIFICATION_ID));
            nonSupMandList.add(String.valueOf(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID));
         }

         if (isNativeApp) {
            nonSupMandList.add(String.valueOf(IdentityVerifyHandler.SAML_IDP_VERIFICATION_ID));
         }
      }

      return nonSupMandList;
   }

   public static List<String> getNonSupportedList(HttpServletRequest request, String supportCategory) {
      try {
         if (request != null && isNativeApp(request)) {
            String[] baseNonSupportAppArr = new String[0];
            return new ArrayList<>(Arrays.asList(baseNonSupportAppArr));
         } else {
            return null;
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var3);
         return null;
      }
   }

   public static Boolean isAppBannerDisabled() {
      try {
         Criteria crit = new Criteria(new Column("SystemParams", "PARAM_NAME"), "HIDE_APP_SUGGESTION", 0);
         DataObject dObj = CommonUtil.getPersistence().get("SystemParams", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("SystemParams");
            return Boolean.valueOf((String)r.get("PARAM_VALUE"));
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var3);
      }

      return false;
   }

   public static Boolean isEmpSearchHidden() {
      try {
         Criteria crit = new Criteria(new Column("SystemParams", "PARAM_NAME"), "HIDE_MOB_EMP_SEARCH", 0);
         DataObject dObj = CommonUtil.getPersistence().get("SystemParams", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("SystemParams");
            return Boolean.valueOf((String)r.get("PARAM_VALUE"));
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var3);
      }

      return false;
   }

   public static void updateDeviceId(String oldDeviceId, String currentDeviceId) {
      try {
         Column adsmobreg = Column.getColumn("ADSMobileRegistration", "DEVICE_INSTALLATION_ID");
         Criteria matchDeviceId = new Criteria(adsmobreg, oldDeviceId, 0, true);
         DataObject dObj = CommonUtil.getPersistence().get("ADSMobileRegistration", matchDeviceId);
         Iterator it = dObj.getRows("ADSMobileRegistration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            r.set("DEVICE_INSTALLATION_ID", currentDeviceId);
            dObj.updateRow(r);
         }

         CommonUtil.getPersistence().update(dObj);
         Column oneauth = Column.getColumn("SSPMobileOneAuthEnrollment", "DEVICE_ID");
         matchDeviceId = new Criteria(oneauth, oldDeviceId, 0, true);
         dObj = CommonUtil.getPersistence().get("SSPMobileOneAuthEnrollment", matchDeviceId);
         it = dObj.getRows("SSPMobileOneAuthEnrollment");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            r.set("DEVICE_ID", currentDeviceId);
            dObj.updateRow(r);
         }

         CommonUtil.getPersistence().update(dObj);
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception occured while updating device id.");
         var8.printStackTrace();
      }
   }
}
