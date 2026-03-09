package com.manageengine.adssp.server.mobile;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.authenticators.SSPMobileAppAuthenticator;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class MobileUtil {
   private static Logger logger = Logger.getLogger(MobileUtil.class.getName());
   public static final String SSP_MOBILE_APP_SETTINGS = "SSPMobileAppSettings";
   public static final String FORCE_TLS_VALIDATION = "FORCE_TLS_VALIDATION";
   public static final String FORCE_SSL_PINNING = "FORCE_SSL_PINNING";
   public static final String HOME_VIEW_PROPERTIES = "HOME_VIEW_PROPERTIES";
   public static final String MOBILE_AUTO_LOGIN = "MOBILE_AUTO_LOGIN";
   public static final String RESTRICT_MOBILE_ACCESS = "RESTRICT_MOBILE_ACCESS";
   public static final String MOBILE_SHOW_DOMAIN_LIST = "MOBILE_SHOW_DOMAIN_LIST";
   public static final String MOBILE_LOGO = "MOBILE_LOGO";
   public static final String PUSH_CONF_ALERT_DISABL_PERIOD = "PUSH_CONF_ALERT_DISABL_PERIOD";
   public static final String MOBILE_SELECT_DOMAIN_OPTION = "MOBILE_SELECT_DOMAIN_OPTION";
   public static String[] mobFormElements = new String[]{"MOBILE_AUTO_LOGIN"};
   public static final String KEY = "KEY";
   public static final String TXT_VALUE = "TXT_VALUE";
   public static final String ACTION = "ACTION";
   public static final String ENABLED_STATUS = "ENABLED_STATUS";
   public static final String TEXT = "TEXT";
   public static final String MOB_HOME_RESET = "MOB_HOME_RESET";
   public static final String MOB_HOME_UNLOCK = "MOB_HOME_UNLOCK";
   public static final String MOB_HOME_CHANGEPWD = "MOB_HOME_CHANGEPWD";
   public static final String MOB_HOME_SS = "MOB_HOME_SS";
   public static final String MOB_HOME_LOGIN = "MOB_HOME_LOGIN";
   public static final String MOB_HOME_FEEDBACK = "MOB_HOME_FEEDBACK";
   public static final String MOB_HOME_HELP = "MOB_HOME_HELP";
   public static List<String> sortableMobHomeElements = Arrays.asList("MOB_HOME_RESET", "MOB_HOME_UNLOCK", "MOB_HOME_CHANGEPWD");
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
   public static String[] mobileHomeViewNonSortableActionKeys = new String[]{"serverSettings", "login", "help", "feedback"};
   private static JSONObject loadTargetMap;

   public static boolean isMobileAccess(HttpServletRequest request) {
      return isNativeApp(request) || isMobile(request);
   }

   public static boolean isMobileRequest(HttpServletRequest request) {
      String contextURL = request.getContextPath() + "/m/";
      return request.getRequestURI().startsWith("/m/") || request.getRequestURI().startsWith(contextURL);
   }

   public static Boolean getSelectDomainOption() {
      Boolean isOptionEnabled = true;

      try {
         DataObject dataObj = DBUtil.getPersistenceLite().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            isOptionEnabled = (Boolean)appSettingRow.get("MOBILE_SELECT_DOMAIN_OPTION");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the getSelectDomainOption :: " + var3.getMessage(), (Throwable)var3);
      }

      return isOptionEnabled;
   }

   public static boolean isNativeApp(HttpServletRequest request) {
      if (request != null && request.getHeader("User-Agent") != null) {
         String ua = request.getHeader("User-Agent").toLowerCase();
         return ua.contains("napp");
      } else {
         return false;
      }
   }

   public static boolean isADSQASupported(HttpServletRequest request) {
      return isThisFeatureSupported(request, 131L, 134L);
   }

   public static Boolean isMFASupportedApp(HttpServletRequest request) {
      return isThisFeatureSupported(request, 126L, 128L);
   }

   public static Boolean isThisFeatureSupported(HttpServletRequest request, Long minAndroidVersion, Long minIOSVersion) {
      String appVersion = request.getHeader("App-Version");
      if (isNativeApp(request) && appVersion != null) {
         Long version = convertVersionToLong(appVersion);
         boolean isAndroid = isProviderAndroid(request);
         if (isAndroid && version >= minAndroidVersion || !isAndroid && version >= minIOSVersion) {
            return true;
         }
      }

      return false;
   }

   public static Long convertVersionToLong(String version) {
      if (version == null) {
         return null;
      } else {
         version = version.trim();
         String[] subPart = version.split("\\.");
         version = "";

         for (int i = 0; i < subPart.length; i++) {
            version = version + subPart[i];
         }

         return version.equals("") ? null : Long.valueOf(version);
      }
   }

   public static boolean isProviderAndroid(HttpServletRequest request) {
      String provider = getMobileProvider(request);
      return provider.equalsIgnoreCase("NApp_Android");
   }

   public static String getMobileProvider(HttpServletRequest request) {
      String ua = request.getHeader("User-Agent");
      ua = ua != null ? ua.toLowerCase() : "";
      return ua.equals("napp_android") ? "NApp_Android" : "NApp_IOS";
   }

   public static List<String> getNonSupportedList(HttpServletRequest request) {
      List<String> nonSupMandList = new ArrayList<>();
      boolean isMobileSite = isMobile(request);
      boolean isNativeApp = isNativeApp(request);
      if ((isMobileSite || isNativeApp) && isMobileSite) {
         nonSupMandList.add(String.valueOf(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID));
         nonSupMandList.add(String.valueOf(IdentityVerifyHandler.TOTP_VERIFICATION_ID));
         nonSupMandList.add(String.valueOf(IdentityVerifyHandler.PN_VERIFICATION_ID));
         nonSupMandList.add(String.valueOf(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID));
      }

      return nonSupMandList;
   }

   public static boolean isMobile(HttpServletRequest request) {
      if (request != null && request.getHeader("User-Agent") != null) {
         String ua = request.getHeader("User-Agent").toLowerCase();
         String contextURL = request.getContextPath() + "/m/";
         return isUserAgentMobile(ua) && (request.getRequestURI().startsWith("/m/") || request.getRequestURI().startsWith(contextURL));
      } else {
         return false;
      }
   }

   public static boolean isUserAgentMobile(String ua) {
      return ua != null && (ua.indexOf("android") != -1 || ua.indexOf("blackberry") != -1 || ua.indexOf("iemobile") != -1 || ua.indexOf("mobile") != -1);
   }

   public static boolean isNappWebview(HttpServletRequest request) {
      if (request != null && request.getHeader("User-Agent") != null) {
         String ua = request.getHeader("User-Agent").toLowerCase();
         return ua.indexOf("ssp-mobile-saml-webview") != -1 || ua.indexOf("ssp-mobile-webview") != -1;
      } else {
         return false;
      }
   }

   public static Boolean isMobileAppSettingEnabled(String columnName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPMobileAppSettings", columnName), true, 0);
         return DBUtil.isRowExist("SSPMobileAppSettings", criteria);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the isMobileAppSettingEnabled :: " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static Boolean isMobileAppAccessRestricted() {
      Boolean isRestricted = false;

      try {
         DataObject dataObj = DBUtil.getPersistenceLite().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            int mobileAccessRestriction = ((Long)appSettingRow.get("RESTRICT_MOBILE_ACCESS")).intValue();
            isRestricted = (2 & mobileAccessRestriction) == 2;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in the isMobileAppAccessRestricted :: " + var4.getMessage(), (Throwable)var4);
      }

      return isRestricted;
   }

   public static Boolean isMobileSiteAccessRestricted() {
      Boolean isRestricted = false;

      try {
         DataObject dataObj = DBUtil.getPersistenceLite().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            int mobileAccessRestriction = ((Long)appSettingRow.get("RESTRICT_MOBILE_ACCESS")).intValue();
            isRestricted = (1 & mobileAccessRestriction) == 1;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in the isMobileAppAccessRestricted :: " + var4.getMessage(), (Throwable)var4);
      }

      return isRestricted;
   }

   public static Boolean isMobileSiteAccessRestricted(String requestURI) {
      boolean isMobSiteRestricted = false;

      try {
         isMobSiteRestricted = isMobileSiteAccessRestricted();
         if (isMobSiteRestricted) {
            if (requestURI.contains("mDeviceEnrollment") && "step4".equalsIgnoreCase(IOSProfileConfigHandler.getStepfromDB())) {
               isMobSiteRestricted = false;
            }
         } else if (requestURI.contains("mReset")) {
            isMobSiteRestricted = !isResetOptEnabled();
         } else if (requestURI.contains("mUnlock")) {
            isMobSiteRestricted = !isUnlockOptEnabled();
         } else if (requestURI.contains("mAuthorization")) {
            isMobSiteRestricted = !isLoginOptEnabled() && !isChangePwdOptEnabled();
         } else if (requestURI.contains("mDeviceEnrollment") && !"step4".equalsIgnoreCase(IOSProfileConfigHandler.getStepfromDB())) {
            isMobSiteRestricted = true;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the isMobileSiteAccessRestricted :: " + var3.getMessage(), (Throwable)var3);
      }

      return isMobSiteRestricted;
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
      boolean isActionKeyEnabled = true;

      try {
         DataObject dataObj = DBUtil.getPersistenceLite().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            String viewProps = (String)appSettingRow.get("HOME_VIEW_PROPERTIES");
            JSONArray homeViewProperties = new JSONArray(viewProps);
            if (homeViewProperties != null && homeViewProperties.length() > 0) {
               for (int index = 0; index < homeViewProperties.length(); index++) {
                  JSONObject homeViewProp = homeViewProperties.getJSONObject(index);
                  if (homeViewProp.has("ACTION") && homeViewProp.optString("KEY", null).equals(actionKey)) {
                     isActionKeyEnabled = homeViewProp.getBoolean("ENABLED_STATUS");
                  }
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in the getActionKeyEnabledStatus :: " + var8.getMessage(), (Throwable)var8);
      }

      return isActionKeyEnabled;
   }

   public static Boolean showDomainList() {
      Boolean isShowDomainListEnabled = true;

      try {
         DataObject dataObj = DBUtil.getPersistenceLite().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            isShowDomainListEnabled = (Boolean)appSettingRow.get("MOBILE_SHOW_DOMAIN_LIST");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, ":: Exception in the showDomainList :: " + var3.getMessage(), (Throwable)var3);
      }

      return isShowDomainListEnabled;
   }

   public static JSONObject getMobileAppSettings() {
      JSONObject appSettingProp = null;

      try {
         DataObject dataObj = DBUtil.getPersistenceLite().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            appSettingProp = new JSONObject();
            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");

            for (int index = 0; index < mobileSettngColumns.length; index++) {
               String key = mobileSettngColumns[index];
               appSettingProp.put(key, appSettingRow.get(key));
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in the getMobileAppSettings :: " + var5.getMessage(), (Throwable)var5);
      }

      return appSettingProp;
   }

   public static void updateMobileAppSettings(JSONObject appSettingProp, ADSResourceBundle mobI18N) {
      try {
         DataObject dataObj = DBUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            if (appSettingProp.has("HOME_VIEW_PROPERTIES")) {
               verifyCustomText(appSettingProp, mobI18N);
            }

            Row appSettingRow = dataObj.getFirstRow("SSPMobileAppSettings");
            Iterator keys = appSettingProp.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               appSettingRow.set(key, appSettingProp.optString(key, null));
            }

            dataObj.updateRow(appSettingRow);
            DBUtil.getPersistence().update(dataObj);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in the updateMobileAppSettings :: " + var6.getMessage(), (Throwable)var6);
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
         logger.log(Level.SEVERE, ":: Exception in the verifyCustomText :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void getMobCustomizedSettings(JSONObject mobileSettings, HttpServletRequest request) {
      try {
         String mobLogoPath = null;
         if (mobileSettings.has("MOBILE_LOGO")) {
            mobLogoPath = mobileSettings.optString("MOBILE_LOGO", null);
            if (!mobLogoPath.startsWith("/")) {
               mobLogoPath = "/" + mobLogoPath;
            }
         }

         if (mobLogoPath == null || mobLogoPath.equals("") || mobLogoPath.equals("null")) {
            JSONObject logoProps = ADSSPPersUtil.getLogoProps();
            mobLogoPath = logoProps.optString("LOGO_PATH", null);
         }

         mobLogoPath = mobLogoPath.startsWith("/") ? ".." + mobLogoPath : "../" + mobLogoPath;
         Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
         Locale locale = ResourceBundleMgr.getInstance().getClientLocale(loginId, request);
         ADSResourceBundle mobI18N = I18N.getInstance().getBundle(locale, "MOBILE");
         JSONArray homeViewProps = new JSONArray(mobileSettings.optString("HOME_VIEW_PROPERTIES", null));

         for (int i = 0; i < homeViewProps.length(); i++) {
            JSONObject homeViewProp = (JSONObject)homeViewProps.get(i);
            if (!homeViewProp.has("TEXT")) {
               homeViewProp.put("TEXT", mobI18N.getString(homeViewProp.optString("TXT_VALUE", null)));
            }

            homeViewProp.put("IS_ENABLED", homeViewProp.optString("ENABLED_STATUS", null).equals("true"));
            homeViewProp.put("IS_SORTABLE", sortableMobHomeElements.contains(homeViewProp.optString("KEY", null)));
         }

         mobileSettings.put("HOME_VIEW_PROPERTIES", homeViewProps);
         mobileSettings.put("LOGO_PATH", mobLogoPath);
         mobileSettings.put(
            "IS_MOBILE_APP_AUTH_ENABLED",
            SSPMobileAppAuthenticator.isMobileAppAuthEnabled()
               || MFAConfigurationHandler.isConfigured(
                  MFAConfigurationHandler.PN_VERIFICATION_ID,
                  MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID,
                  MFAConfigurationHandler.QR_CODE_VERIFICATION_ID,
                  MFAConfigurationHandler.TOTP_VERIFICATION_ID
               )
         );
         int mobileAccessRestriction = mobileSettings.has("RESTRICT_MOBILE_ACCESS") ? mobileSettings.getInt("RESTRICT_MOBILE_ACCESS") : 0;
         mobileSettings.put("RESTRICT_MOBILE_ACCESS", mobileAccessRestriction != 0);
         mobileSettings.put("IS_MOB_BRWSE_RESTRICTED", (1 & mobileAccessRestriction) == 1);
         mobileSettings.put("IS_MOB_APP_RESTRICTED", (2 & mobileAccessRestriction) == 2);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, ":: Exception in the getMobCustomizedSettings :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void resetMobileSettings(JSONObject responseObj) throws Exception {
      try {
         DataObject dataObj = DBUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         if (!dataObj.isEmpty()) {
            Row oldRow = dataObj.getFirstRow("SSPMobileAppSettings");
            JSONObject preserveValue = new JSONObject();
            preserveValue.put("MOBILE_SHOW_DOMAIN_LIST", oldRow.get("MOBILE_SHOW_DOMAIN_LIST"));
            preserveValue.put("MOBILE_SELECT_DOMAIN_OPTION", oldRow.get("MOBILE_SELECT_DOMAIN_OPTION"));
            dataObj.deleteRow(oldRow);
            DBUtil.getPersistence().update(dataObj);
            addDefaultMobileSettings(preserveValue);
         }

         responseObj.put("sSTATUS", "adssp.common.text.success_update");
      } catch (Exception var4) {
         responseObj.put("eSTATUS", "adssp.common.text.update_failed");
         logger.log(Level.SEVERE, ":: Exception in the resetMobileSettings :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   private static void addDefaultMobileSettings(JSONObject preserveValue) {
      String mobileHomeSettings = "[{\"KEY\":\"MOB_HOME_RESET\",\"TXT_VALUE\":\"adssp.mobile.home.button.password_reset\",\"ACTION\":\"resetPassword\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_UNLOCK\",\"TXT_VALUE\":\"adssp.mobile.home.button.account_unlock\",\"ACTION\":\"unlockAccount\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_CHANGEPWD\",\"TXT_VALUE\":\"adssp.mobile.home.button.password_change\",\"ACTION\":\"changePwd\",\"ENABLED_STATUS\":\"false\"},{\"KEY\":\"MOB_HOME_SS\",\"TXT_VALUE\":\"adssp.mobile.home.button.server_settings\",\"ACTION\":\"serverSettings\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_LOGIN\",\"TXT_VALUE\":\"adssp.mobile.login.button.login\",\"ACTION\":\"login\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_HELP\",\"TXT_VALUE\":\"adssp.mobile.home.button.help\",\"ACTION\":\"help\",\"ENABLED_STATUS\":\"true\"},{\"KEY\":\"MOB_HOME_FEEDBACK\",\"TXT_VALUE\":\"adssp.mobile.home.button.feedback\",\"ACTION\":\"feedback\",\"ENABLED_STATUS\":\"true\"}]";

      try {
         DataObject dataObj = DBUtil.getPersistence().get("SSPMobileAppSettings", (Criteria)null);
         Row newRow = new Row("SSPMobileAppSettings");
         newRow.set("HOME_VIEW_PROPERTIES", mobileHomeSettings);
         if (preserveValue.has("MOBILE_SHOW_DOMAIN_LIST")) {
            newRow.set("MOBILE_SHOW_DOMAIN_LIST", preserveValue.get("MOBILE_SHOW_DOMAIN_LIST"));
         }

         if (preserveValue.has("MOBILE_SELECT_DOMAIN_OPTION")) {
            newRow.set("MOBILE_SELECT_DOMAIN_OPTION", preserveValue.get("MOBILE_SELECT_DOMAIN_OPTION"));
         }

         dataObj.addRow(newRow);
         DBUtil.getPersistence().add(dataObj);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in the addDefaultMobileSettings :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static boolean isMobileForward(HttpServletRequest request) {
      String requestURI = request.getRequestURI();
      return isMobileForward(requestURI, request.getSession(), isMobile(request));
   }

   public static boolean isMobileForward(String requestURI, HttpSession session, boolean isMobile) {
      Boolean mobileSite = isMobile
         || requestURI.contains("m/mSelfService")
         || requestURI.contains("m/mMFA")
         || requestURI.contains("m/mLoginAction")
         || requestURI.contains("/m/")
         || requestURI.contains("/mAuthorization")
         || requestURI.contains("/mSelfChangePassword")
         || requestURI.contains("/mPasswordSelfService");
      if (session != null) {
         if (!mobileSite && session.getAttribute("MOBILE_SITE") != null) {
            mobileSite = (Boolean)session.getAttribute("MOBILE_SITE");
         }

         if (mobileSite) {
            session.setAttribute("MOBILE_SITE", mobileSite);
         }
      }

      return mobileSite;
   }

   public static void doMobileForward(HttpServletRequest request, HttpServletResponse response, JSONObject responseObj) {
      try {
         response.setContentType("text/html");
         String load = responseObj.has("LOAD")
            ? responseObj.optString("LOAD", null)
            : (request.getSession().getAttribute("PERSIST_LOAD") != null ? (String)request.getSession().getAttribute("PERSIST_LOAD") : "NULL");
         if (loadTargetMap.has(load)) {
            request.getSession().setAttribute("PERSIST_LOAD", load);
            request.setAttribute("RESPONSE", responseObj);
            RequestDispatcher rd;
            if (!responseObj.has("CHOSEN_MAIL_ADDRESS") && !responseObj.has("CHOSEN_MOBILE_NUMBER")) {
               rd = request.getRequestDispatcher(loadTargetMap.optString(load, null));
            } else {
               if (responseObj.has("RESEND_OTP")) {
                  CommonUtil.setResponseJSON(response, responseObj.toString());
                  return;
               }

               rd = request.getRequestDispatcher("/jsp/mobile/mapp/passwordselfservice/accounts/VerificationCode.jsp");
            }

            rd.include(request, response);
         } else if (load.equals("VERIFICATION_SUCCESS")
            && responseObj.has("OPERATION")
            && responseObj.optString("OPERATION", null).equals("twofactor")
            && responseObj.has("REPLACE_LOCATION")) {
            request.setAttribute("RESPONSE", responseObj);
            request.getRequestDispatcher("/jsp/mobile/mapp/passwordselfservice/accounts/CommonLoginForm.jsp").forward(request, response);
         } else if (responseObj.optString("LOAD", null).equals("selfservice-components/result-page")) {
            JSONArray status = new JSONArray();
            if (responseObj.has("WF_STATUS")) {
               status.put(responseObj.get("WF_STATUS"));
            }

            if (responseObj.has("SL_STATUS")) {
               status.put(responseObj.getJSONObject("SL_STATUS").put("TYPE", responseObj.getJSONObject("SL_STATUS").get("STATUS")));
            }

            if (responseObj.has("SUCCEEDED_ACCOUNTS")) {
               JSONArray succeededAccounts = responseObj.optJSONArray("SUCCEEDED_ACCOUNTS");

               for (int i = 0; i < succeededAccounts.length(); i++) {
                  JSONObject account = succeededAccounts.getJSONObject(i);
                  status.put(account.put("TYPE", "SUCCESS"));
               }
            }

            if (responseObj.has("FAILED_ACCOUNTS")) {
               JSONArray failedAccounts = responseObj.optJSONArray("FAILED_ACCOUNTS");

               for (int i = 0; i < failedAccounts.length(); i++) {
                  JSONObject account = failedAccounts.getJSONObject(i);
                  status.put(account.put("TYPE", "fail"));
               }
            }

            responseObj.put("STATUS", status);
            request.setAttribute("RESPONSE", responseObj);
            if (responseObj.optBoolean("IS_RETRY_ENABLED") && responseObj.has("OPERATION") && responseObj.optString("OPERATION", null).equals("reset")) {
               RequestDispatcher rd = request.getRequestDispatcher("/jsp/mobile/mapp/passwordselfservice/accounts/ResetPassword.jsp");
               rd.include(request, response);
            } else {
               RequestDispatcher rd = request.getRequestDispatcher("/m/home?result=true");
               rd.include(request, response);
            }
         } else {
            if (!responseObj.optString("LOAD", null).equals("verify-saml")
               && (!"OWA".equals(responseObj.optString("SYSTEM_MFA_TYPE", "")) || !responseObj.has("REPLACE_LOCATION"))) {
               CommonUtil.setResponseText(response, responseObj.toString());
               return;
            }

            response.sendRedirect(responseObj.optString("REPLACE_LOCATION", null));
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in the doMobileForward :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static boolean isDuoV4SupportedForNativeApp(HttpServletRequest request) {
      return isThisFeatureSupported(request, 165L, 159L);
   }

   public static boolean isDuoV4SupportedForNativeApp(JSONObject requestObject) throws Exception {
      return com.adventnet.sym.adsm.common.server.mobile.MobileUtil.isThisFeatureSupported(requestObject, 165L, 159L);
   }

   public static boolean isMobileSite(HttpSession session) {
      return session.getAttribute("isMobile") != null
         ? Boolean.valueOf(session.getAttribute("isMobile").toString())
         : (session.getAttribute("MOBILE_SITE") != null ? Boolean.valueOf(session.getAttribute("MOBILE_SITE").toString()) : false);
   }

   public static boolean isOneAuthTokenHashSupportedNativeApp(HttpServletRequest request) {
      return com.adventnet.sym.adsm.common.server.mobile.MobileUtil.isThisFeatureSupported(request, 167L, 161L);
   }

   public static boolean isOneAuthTokenHashSupportedNativeApp(JSONObject request) throws Exception {
      return com.adventnet.sym.adsm.common.server.mobile.MobileUtil.isThisFeatureSupported(request, 167L, 161L);
   }

   public static String getDeviceID(HttpServletRequest request) {
      String deviceId = request.getParameter("DEVICE_ID");
      if (deviceId != null && isOneAuthTokenHashSupportedNativeApp(request)) {
         deviceId = StringUtil.base64Decode(deviceId);
      }

      return deviceId;
   }

   public static String getDeviceUniqueID(HttpServletRequest request) {
      String deviceID = request.getParameter("DEVICE_UNIQUE_ID");
      if (isOneAuthTokenHashSupportedNativeApp(request)) {
         deviceID = request.getParameter("DEVICE_ID");
         if (deviceID != null) {
            deviceID = StringUtil.base64Decode(deviceID);
         }
      }

      return deviceID;
   }

   public static boolean isADEnable(HttpServletRequest request) {
      return request.getParameter("AD") != null && request.getParameter("AD").equals("enable") || request.getAttribute("AD") != null;
   }

   public static boolean isAutoLoginTokenHashSupportedNativeApp(HttpServletRequest request) {
      return com.adventnet.sym.adsm.common.server.mobile.MobileUtil.isThisFeatureSupported(request, 171L, 165L);
   }

   public static boolean isAutoLoginTokenHashSupportedNativeApp(JSONObject requestObj) {
      try {
         return com.adventnet.sym.adsm.common.server.mobile.MobileUtil.isThisFeatureSupported(requestObj, 171L, 165L);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: " + var2.getMessage(), (Throwable)var2);
         return false;
      }
   }

   public static Boolean isThisFeatureSupported(JSONObject requestObj, Long minAndroidVersion, Long minIOSVersion) {
      String appVersion = requestObj.optString("APP_VERSION");
      if (requestObj.optBoolean("IS_NATIVE_APP") && appVersion != null) {
         Long version = convertVersionToLong(appVersion);
         boolean isAndroid = requestObj.optString("MOBILE_PROVIDER").equalsIgnoreCase("NApp_Android");
         if (isAndroid && version >= minAndroidVersion || !isAndroid && version >= minIOSVersion) {
            return true;
         }
      }

      return false;
   }

   static {
      try {
         loadTargetMap = new JSONObject();
         loadTargetMap.put("selfservice-components/user-verification", "/jsp/mobile/mapp/passwordselfservice/accounts/VerifyUser.jsp");
         loadTargetMap.put("selfservice-components/reset-password", "/jsp/mobile/mapp/passwordselfservice/accounts/ResetPassword.jsp");
         loadTargetMap.put("selfservice-components/unlock-account", "/jsp/mobile/mapp/passwordselfservice/accounts/UnlockAccount.jsp");
         loadTargetMap.put("authenticators/choose-authenticator", "/jsp/mobile/mapp/passwordselfservice/accounts/ChooseVerifyMode.jsp");
         loadTargetMap.put("selfservice-components/workflow-verification", "/jsp/mobile/mapp/passwordselfservice/accounts/ADQuestions.jsp");
         loadTargetMap.put("user-disclaimer", "/jsp/mobile/mapp/passwordselfservice/accounts/UserDisclaimer.jsp");
         loadTargetMap.put("enroll-components/fido-enrollment", "/jsp/mobile/mapp/passwordselfservice/selfservice/FIDOAuthRegister.jsp");

         for (int i = 0; i < MFAConstants.AUTH_COMPONENTS.length; i++) {
            loadTargetMap.put(MFAConstants.AUTH_COMPONENTS[i], MFAConstants.AUTH_PAGES[i]);
         }
      } catch (Exception var1) {
         logger.log(Level.SEVERE, ":: Exception in the static block :: " + var1.getMessage(), (Throwable)var1);
      }
   }
}
