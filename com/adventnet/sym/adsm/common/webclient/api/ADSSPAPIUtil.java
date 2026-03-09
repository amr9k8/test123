package com.adventnet.sym.adsm.common.webclient.api;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.TabCustomization;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.webclient.LoginUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthConstants;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.selfservice.pss.PasswordSelfServiceServlet;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSSPAPIUtil implements AuthConstants, PSSConstants {
   public static String[] tabArray = new String[]{"Enrollment", "ChangePwd", "UnAvailable"};
   public static String[] urlArray = new String[]{
      "EnrollmentAPI?operation=enrollment", "ChangePasswordAPI?operation=changePassword", "AuthenticationAPI?operation=error"
   };
   public static final String DUO_WEB = "DUO_WEB";
   public static final String RSA = "RSA";
   public static final String RADIUS = "RADIUS";
   private static boolean isMFASupported = true;

   public static JSONObject getPermitedFileds(HttpServletRequest request, Long loginId, String userDN, ArrayList userGroups) throws JSONException {
      JSONObject permitedFields = new JSONObject();
      String forward = null;
      String goToMethod = null;
      boolean forceEnrollStatus = false;

      try {
         JSONObject permit = LoginUtil.getUserPermissions(loginId, userDN, userGroups, true);
         List<String> fields = new ArrayList<>();
         Long policyId = (Long)permit.get("POLICY_ID");
         JSONObject tabPriority = TabCustomization.getPriorityList(tabArray, policyId, request);
         Boolean isUserLicensed = LicenseUtil.isUserLicensedForSSPR(loginId);
         if (!isUserLicensed) {
            permit.put("CHANGE_PASSWORD", false);
         }

         if (EnrollmentHandler.isEnrollmentEnabled(policyId, loginId)) {
            String isReg = EnrollmentHandler.isEnrolled(loginId, request);
            Boolean hideEnrollmentTab = Boolean.valueOf(String.valueOf(request.getSession().getAttribute("HIDE_ENROLLMENT_TAB")));
            if (!hideEnrollmentTab || !isReg.equals("true")) {
               forward = tabArray[0];
               fields.add(tabArray[0]);
               if (permit.getBoolean("CHANGE_PASSWORD")) {
                  fields.add(tabArray[1]);
                  if (MobileUtil.isThisFeatureSupported(request, 161L, 157L) && tabPriority.getLong(tabArray[0]) > tabPriority.getLong(tabArray[1])) {
                     Collections.swap(fields, 0, 1);
                  }

                  forward = tabArray[0];
                  forceEnrollStatus = EnrollmentHandler.getForceEnrollStatus(loginId, request);
                  if (forceEnrollStatus || tabPriority.getLong(tabArray[0]) < tabPriority.getLong(tabArray[1])) {
                     forward = tabArray[0];
                  } else if (permit.getBoolean("CHANGE_PASSWORD")) {
                     forward = tabArray[1];
                  }
               }
            } else if (permit.getBoolean("CHANGE_PASSWORD")) {
               forward = tabArray[1];
               fields.add(tabArray[1]);
            } else {
               forward = tabArray[2];
               fields.add(tabArray[2]);
            }
         } else if (permit.getBoolean("CHANGE_PASSWORD")) {
            forward = tabArray[1];
            fields.add(tabArray[1]);
         } else {
            forward = tabArray[2];
            fields.add(tabArray[2]);
         }

         permitedFields.put("FORWARD", forward);
         permitedFields.put("AVILABLE_OPTIONS", fields);
         HttpSession session = request.getSession();
         boolean isPushConfigured = false;
         String appToken = (String)session.getAttribute("newAppToken");
         if (appToken != null && !appToken.equals("")) {
            isPushConfigured = PNEnrollmentHandler.isPushConfigured(appToken, appToken);
         }

         permitedFields.put("IS_PUSH_CONFIGURED", isPushConfigured);
         if (MobileUtil.isThisFeatureSupported(request, 161L, 157L)) {
            String isBackupVCEnabled = MFAUtil.getRequiredPCValue(policyId, "BACKUP_VERIFICATION_CODE_ENABLED", "SSPSecurity");
            EnrollmentToken etoken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, new JSONObject());
            permitedFields.put("SHOW_BACKUP_VC_MANAGE", "1".equals(isBackupVCEnabled) && etoken != null && etoken.getEnrolledAuths().size() > 0);
         }

         if (MobileUtil.isNativeApp(request)) {
            isMFASupported = MobileUtil.isMFASupportedApp(request);
            String changePwd = Boolean.toString(permit.getBoolean("CHANGE_PASSWORD"));
            removeEnrollmentOptionToLowerVersionApp(request, permitedFields, policyId, changePwd, forceEnrollStatus);
            ArrayList mandatoryList = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request, false);
            if (!isMFASupported
               && (
                  mandatoryList.contains(IdentityVerifyHandler.DUO_VERIFICATION_ID)
                     || mandatoryList.contains(IdentityVerifyHandler.PN_VERIFICATION_ID)
                     || mandatoryList.contains(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID)
                     || mandatoryList.contains(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID)
                     || mandatoryList.contains(IdentityVerifyHandler.TOTP_VERIFICATION_ID)
               )) {
               request.setAttribute("dontForceEnrol", true);
            }
         }

         if (permitedFields.optBoolean("NO_PRIM_MFC_ENABLED", false)) {
            request.setAttribute("dontForceEnrol", true);
         }

         if (permitedFields.optBoolean("MOB_SUPPORTED_MFA_ENABLED", false)) {
            request.setAttribute("mayShowReset", true);
         }

         if (EnrollmentHandler.getForceEnrollStatus(loginId, request)
            && permitedFields.optBoolean("AUTO_ENROLL_MFA_ENABLED", permitedFields.optBoolean("NO_SUPPORT_MFA_ENABLED"))
            && !EnrollmentHandler.isEnrolled(loginId, request).equals("true")) {
            fields = new ArrayList<>();
            forward = tabArray[2];
            permitedFields.put("FORWARD", forward);
            fields.add(tabArray[2]);
            permitedFields.put("AVILABLE_OPTIONS", fields);
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return permitedFields;
   }

   public static void removeEnrollmentOptionToLowerVersionApp(
      HttpServletRequest request, JSONObject permitedFields, Long policyId, String changePwd, boolean forceEnrollStatus
   ) throws Exception {
      JSONObject requestObject = new JSONObject();
      PasswordSelfServiceServlet.getInstance().parseRequest(request, requestObject);
      Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
      EnrollmentToken etoken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, requestObject);
      List<Long> authList = etoken.getEnabledAuths();
      authList.addAll(etoken.getMandatoryAuths());
      boolean primaryCustomTOTPMFAEnabled = false;
      if (authList.contains(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) && MobileUtil.isThisFeatureSupported(request, 161L, 157L)) {
         primaryCustomTOTPMFAEnabled = true;
         if (!MobileUtil.isThisFeatureSupported(request, 163L, 158L) && TOTPUtil.isHardwareToken(policyId)) {
            primaryCustomTOTPMFAEnabled = false;
         }
      }

      boolean primaryMFCEnabled = authList.contains(MFAConfigurationHandler.SQA_VERIFICATION_ID)
         || primaryCustomTOTPMFAEnabled
         || authList.contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.SMS_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID) && MobileUtil.isThisFeatureSupported(request, 145L, 141L)
         || authList.contains(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID) && MobileUtil.isThisFeatureSupported(request, 161L, 157L)
         || authList.contains(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID) && MobileUtil.isThisFeatureSupported(request, 145L, 141L);
      boolean noEnrollmentMFAEnabled_mobSupport = authList.contains(MFAConfigurationHandler.RSA_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.RADIUS_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID);
      boolean autoEnrollMFAEnabled = authList.contains(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID);
      boolean noEnrollmentMFAEnabled_noMobSupprt = false;
      boolean secMFAEnabled_mobSupport = authList.contains(MFAConfigurationHandler.DUO_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.PN_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID);
      boolean secMFAEnabled_noMobSupport = authList.contains(MFAConfigurationHandler.QR_CODE_VERIFICATION_ID)
         || authList.contains(MFAConfigurationHandler.TOTP_VERIFICATION_ID);
      boolean primaryMFANoSupport = !primaryCustomTOTPMFAEnabled
         || authList.contains(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID) && !MobileUtil.isThisFeatureSupported(request, 161L, 157L)
         || authList.contains(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID) && !MobileUtil.isThisFeatureSupported(request, 145L, 141L)
         || authList.contains(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID) && !MobileUtil.isThisFeatureSupported(request, 145L, 141L);
      boolean autoEnrollEnabled = !primaryMFCEnabled
         && !noEnrollmentMFAEnabled_mobSupport
         && !secMFAEnabled_mobSupport
         && !secMFAEnabled_noMobSupport
         && autoEnrollMFAEnabled;
      boolean noSupportEnrollmentEnabled = !primaryMFCEnabled
         && !noEnrollmentMFAEnabled_mobSupport
         && !secMFAEnabled_mobSupport
         && !secMFAEnabled_noMobSupport
         && !autoEnrollMFAEnabled
         && primaryMFANoSupport;
      boolean mobsupportedMFAEnabled = primaryMFCEnabled
         || noEnrollmentMFAEnabled_mobSupport
         || secMFAEnabled_mobSupport
         || autoEnrollMFAEnabled && MobileUtil.isADSQASupported(request);
      boolean shouldRemoveEnrollment = !primaryMFCEnabled && !isMFASupported
         || !primaryMFCEnabled
            && !secMFAEnabled_mobSupport
            && !secMFAEnabled_noMobSupport
            && (noEnrollmentMFAEnabled_mobSupport || noEnrollmentMFAEnabled_noMobSupprt || autoEnrollMFAEnabled || noSupportEnrollmentEnabled);
      if (autoEnrollEnabled) {
         permitedFields.put("AUTO_ENROLL_MFA_ENABLED", true);
      }

      if (mobsupportedMFAEnabled) {
         permitedFields.put("MOB_SUPPORTED_MFA_ENABLED", true);
      }

      if (noSupportEnrollmentEnabled) {
         permitedFields.put("NO_SUPPORT_MFA_ENABLED", true);
      }

      if (shouldRemoveEnrollment) {
         permitedFields.put("NO_PRIM_MFC_ENABLED", true);
         if (permitedFields.has("AVILABLE_OPTIONS")) {
            List<String> fields = new ArrayList<>();
            JSONArray fieldsJSONArray = (JSONArray)permitedFields.get("AVILABLE_OPTIONS");

            for (int index = 0; index < fieldsJSONArray.length(); index++) {
               String field = (String)fieldsJSONArray.get(index);
               if (!field.equals(tabArray[0])) {
                  fields.add(field);
               }
            }

            if (fields.size() <= 0) {
               fields.add(tabArray[2]);
               permitedFields.put("FORWARD", tabArray[2]);
            }

            permitedFields.put("AVILABLE_OPTIONS", fields);
         }

         if (permitedFields.has("FORWARD")) {
            String forward = permitedFields.optString("FORWARD", null);
            if (forward.equals(tabArray[0]) && changePwd.equals("true")) {
               permitedFields.put("FORWARD", tabArray[1]);
            }
         }
      }
   }

   public static String getRequestedApi(JSONObject responseObj) throws JSONException {
      String forward = responseObj.optString("FORWARD");

      for (int i = 0; i < urlArray.length; i++) {
         if (forward.equals(tabArray[i])) {
            return urlArray[i];
         }
      }

      return "AuthenticationAPI?operation=error";
   }

   public static void goToAuthorizedAPI(HttpServletRequest request, HttpServletResponse response) throws JSONException, ServletException, IOException {
      JSONObject responseObj = new JSONObject();
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      responseObj.put(
         "PERMITED_FIELDS", getPermitedFileds(request, loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"))
      );
      String apiToCall;
      if (request.getParameter("REDIRECT_MOBILE_URI") != null
         && request.getParameter("REDIRECT_MOBILE_URI").equalsIgnoreCase("/RestAPI/EnrollmentAPI?operation=enrollApp")) {
         apiToCall = "/RestAPI/EnrollmentAPI?operation=enrollApp";
      } else if ("AuthenticationAPI?operation=error".equalsIgnoreCase(getRequestedApi((JSONObject)responseObj.get("PERMITED_FIELDS")))
         && ((JSONObject)responseObj.get("PERMITED_FIELDS")).optBoolean("SHOW_BACKUP_VC_MANAGE")) {
         apiToCall = "MFARecoveryAPI?operation=generateBackupCode";
      } else {
         apiToCall = getRequestedApi((JSONObject)responseObj.get("PERMITED_FIELDS"));
      }

      RequestDispatcher disp = request.getRequestDispatcher(apiToCall);
      disp.forward(request, response);
   }

   public static String getLocale(long loginId, HttpServletRequest request) {
      Locale locale = ResourceBundleMgr.getInstance().getClientLocale(loginId, request);
      return locale.toString();
   }

   public static JSONObject getPasswordProperties(String loginName, String domainName, long policyId, HttpServletRequest request) throws Exception {
      JSONObject requestObject = new JSONObject();
      MFAUtil.parseRequestForMFA(request, requestObject);
      Long loginId = 1L;
      HttpSession session = request.getSession();
      if (session.getAttribute("ADMP_SESSION_LOGIN_ID") != null) {
         loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      }

      requestObject.put("LOCALE", ResourceBundleMgr.getInstance().getClientLocale(loginId, request));
      return getPasswordProperties(loginName, domainName, policyId, requestObject);
   }

   public static JSONObject getPasswordProperties(String loginName, String domainName, long policyId, JSONObject requestObject) throws Exception {
      JSONObject PwdProperties = new JSONObject();
      Long minPwdAgeOrg = 0L;
      ArrayList colNames = new ArrayList();
      colNames.add("PASSWORD_STRENGTH");
      colNames.add("ENFORCE_PWD_HIS");
      colNames.add("ONLY_PWD_EXPIRED");
      colNames.add("HIDE_OLD_PWD");
      colNames.add("PREVENT_COPY_PASTE");
      Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
      String pwdStrCh = (String)colValues.get("PASSWORD_STRENGTH");
      Boolean preventCopyPaste = ((String)colValues.get("PREVENT_COPY_PASTE")).equals("1");
      JSONObject fields = new JSONObject();
      String forcedLevel = PPEHandler.getPasswordPolicy(policyId, fields);
      String appVersion = requestObject.optString("App-Version");
      if (requestObject.optBoolean("IS_NATIVE_APP") && appVersion != null && !MobileUtil.isThisFeatureSupported(requestObject, 146L, 143L)) {
         fields.put("START_WITH_ALPHA_Custom", fields.optString("START_WITH_ALPHA_Custom").equals("0") ? "-1" : "1");
         fields.put("MIXED_CASE_Custom", fields.optString("UPPER_CASE_Custom").equals("0") ? "-1" : "1");
         fields.put("PREVENT_REPEATED_CHARS_Custom", fields.optString("PREVENT_REPEATED_CHARS_Custom").equals("0") ? "-1" : "1");
         fields.put("UNICODE_CHARS_Custom", fields.optString("UNICODE_CHARS_Custom").equals("0") ? "-1" : "1");
         fields.put("INCREMENTAL_PWD_Custom", fields.optString("INCREMENTAL_PWD_Custom").equals("0") ? "-1" : "1");
         fields.put("PREVENT_CHARS_FRM_NAME_Custom", fields.optString("PREVENT_CHARS_FRM_NAME_Custom").equals("0") ? "-1" : "1");
      }

      if (requestObject.optBoolean("IS_NATIVE_APP")
         && appVersion != null
         && !MobileUtil.isThisFeatureSupported(requestObject, 173L, 167L)
         && fields.optString("REGEX_Custom") != null) {
         fields.remove("REGEX_Custom");
      }

      JSONArray ldapValuesArray = new JSONArray();
      if (!fields.getString("PREVENT_CHARS_FRM_NAME_Custom").equals("0")) {
         ldapValuesArray = PPEHandler.getPpeParams(policyId, loginName, "PPE_CONS_CHAR_RULE_LDAP_ATTRIBUTE");
      }

      PwdProperties.put("CUSTOM_LDAP_ATTR_VALUES", ldapValuesArray);
      Long minPwdAge = 0L;
      String complexity = null;

      try {
         String pso = UserUtil.getReqUserAttribute(loginName, domainName, "PSO_RESULTANT");
         boolean hasPSO = pso != null && !pso.equals("") && !pso.equals("-");
         Hashtable psoProp = DomainHandler.getPSOProp(domainName, pso, new String[]{"MIN_PWD_AGE", "PWD_COMPLEXITY"});
         if (hasPSO && psoProp.containsKey("MIN_PWD_AGE")) {
            minPwdAge = (Long)psoProp.get("MIN_PWD_AGE");
            minPwdAgeOrg = (Long)psoProp.get("MIN_PWD_AGE");
            minPwdAge = minPwdAge != -1L ? minPwdAge / -864000000000L : 0L;
            complexity = String.valueOf(psoProp.get("PWD_COMPLEXITY"));
         } else if (fields.optInt("SHOW_POLICY_REQUIREMENTS_Custom") != 1) {
            new Properties();
            Properties isUserPwdExp = ADHandler.getPasswordPolicy(domainName, 1L);
            minPwdAge = !isUserPwdExp.isEmpty() ? Long.parseLong((String)isUserPwdExp.get("minPwdAge")) : 0L;
            minPwdAgeOrg = minPwdAge;
            complexity = (String)isUserPwdExp.get("pwdProperties");
         }
      } catch (NativeException var24) {
         var24.printStackTrace();
      } catch (Exception var25) {
         var25.printStackTrace();
      }

      String enPwdHis = (String)colValues.get("ENFORCE_PWD_HIS");
      String onlyPwdExp = (String)colValues.get("ONLY_PWD_EXPIRED");
      String hideOldPwd = (String)colValues.get("HIDE_OLD_PWD");
      Boolean isUserPwdExp = onlyPwdExp.equals("1") ? SelfServiceHandler.isUserPasswordExpired(loginName, domainName) : false;
      String userSID = UserUtil.getSID(domainName, loginName);
      Boolean isUserCantCP = ADHandler.checkCantChangePassword(domainName, 1L, userSID);
      Boolean isPwdNevExp = ADHandler.checkPasswordNeverExpires(domainName, 1L, userSID);
      PwdProperties.put("ENFORCE_PWD_HIS", enPwdHis);
      PwdProperties.put("ONLY_PWD_EXPIRED", onlyPwdExp);
      PwdProperties.put("HIDE_OLD_PWD", hideOldPwd);
      PwdProperties.put("USER_PWD_EXPIRED", isUserPwdExp);
      PwdProperties.put("USER_CANT_CP", isUserCantCP);
      PwdProperties.put("PWD_NEVER_EXPIRED", isPwdNevExp);
      PwdProperties.put("MIN_PWD_AGE", minPwdAge);
      PwdProperties.put("MIN_PWD_AGE_ORG", Math.abs(minPwdAgeOrg));
      PwdProperties.put("PWD_COMPLEXITY", complexity);
      PwdProperties.put("PASSWORD_STRENGTH", pwdStrCh);
      PwdProperties.put("FORCED_LEVEL", forcedLevel);
      PwdProperties.put("PREVENT_COPY_PASTE", preventCopyPaste);
      PwdProperties.put("PASSWORD_STRENGTHENER", fields);
      setDictWord(PwdProperties, fields, requestObject.optString("APP_VERSION"), requestObject.optBoolean("IS_NATIVE_APP"));
      setCustomText(PwdProperties, policyId, requestObject);
      setPwdStrengthener(PwdProperties, fields, requestObject.optBoolean("IS_NATIVE_APP"));
      PwdProperties.put("Build_No", CommonUtil.getBuildNumber());
      return PwdProperties;
   }

   private static void setDictWord(JSONObject pwdProp, JSONObject pwdPolicy, String appVersion, boolean isNativeApp) throws Exception {
      if (isNativeApp && appVersion != null) {
         Long version = MobileUtil.convertVersionToLong(appVersion);
         if (version >= 121L) {
            pwdProp.put("DICT_WORDS", PPEHandler.getDictWords(pwdPolicy, false));
         }
      }
   }

   private static void setCustomText(JSONObject pwdProp, long policyId, JSONObject requestObject) throws Exception {
      String clientAgent = "WEB";
      if (requestObject.optBoolean("IS_MOBILE") || requestObject.optBoolean("IS_NATIVE_APP")) {
         clientAgent = "MOB";
      }

      JSONObject custom_text = new JSONObject();
      ADSSPResourceBundle rb = com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(requestObject);
      PPEHandler.getCustomMsgText(policyId, clientAgent, custom_text, rb, requestObject);
      if (custom_text.length() != 0) {
         try {
            Iterator keys = custom_text.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               custom_text.put(key, custom_text.optString(key).replaceAll("%count%", "{0}"));
            }
         } catch (Exception var10) {
            var10.printStackTrace();
         }

         String appVersion = requestObject.optString("APP_VERSION");
         if (requestObject.optBoolean("IS_NATIVE_APP") && appVersion != null && !MobileUtil.isThisFeatureSupported(requestObject, 146L, 143L)) {
            JSONObject default_text = new JSONObject();
            int count = -1;
            default_text.put("MAX_LEN_MOB", "Maximum length should not exceed");
            default_text.put("MAX_LEN_POS_M", custom_text.optString("MAX_LEN_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("MIN_LEN_MOB", "Minimum length should be at least");
            default_text.put("MIN_LEN_POS_M", custom_text.optString("MIN_LEN_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("NO_OF_SPL_CHARS_MOB", "Number of special characters to include");
            default_text.put("NO_OF_SPL_CHARS_POS_M", custom_text.optString("NO_OF_SPL_CHARS_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("START_WITH_ALPHA_MOB", "Must start with a letter");
            default_text.put("START_WITH_ALPHA_POS_M", custom_text.optString("START_WITH_ALPHA_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("MIXED_CASE_MOB", "Must contain both upper and lowercase characters");
            default_text.put("MIXED_CASE_POS_M", custom_text.optString("UPPER_CASE_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("NUMERAL_REQ_MOB", "Number of numerals to include");
            default_text.put("NUMERAL_REQ_POS_M", custom_text.optString("NUMERAL_REQ_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("PALINDROME_REQ_MOB", "Must not be a palindrome");
            default_text.put("PALINDROME_REQ_POS_M", custom_text.optString("PALINDROME_REQ_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("PREVENT_REPEATED_CHARS_MOB", "Must not contain any character more than twice consecutively");
            default_text.put("PREVENT_REPEATED_CHARS_POS_M", custom_text.optString("PREVENT_REPEATED_CHARS_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("PREVENT_CHARS_FRM_NAME_MOB", "Must not have 5 consecutive characters from username");
            default_text.put("PREVENT_CHARS_FRM_NAME_POS_M", custom_text.optString("PREVENT_CHARS_FRM_NAME_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("EXCLUDED_WORDS_MOB", "Must not contain restricted patterns");
            default_text.put("EXCLUDED_WORDS_POS_M", custom_text.optString("EXCLUDED_WORDS_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("INCREMENTAL_PWD_MOB", "Must not contain 5 consecutive characters from your old password");
            default_text.put("INCREMENTAL_PWD_POS_M", custom_text.optString("INCREMENTAL_PWD_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("UNICODE_CHARS_MOB", "Must contain at least one unicode character");
            default_text.put("UNICODE_CHARS_POS_M", custom_text.optString("UNICODE_CHARS_POS_M").equals("-1") ? "-1" : ++count);
            default_text.put("PASS_PHRASE_LENGTH_MOB", "You can ignore complexity rules if password length is at least");
            default_text.put("PASS_PHRASE_LENGTH_POS_M", custom_text.optString("PASS_PHRASE_LENGTH_POS_M").equals("-1") ? "-1" : ++count);
            pwdProp.put("CUSTOM_TEXT", default_text);
         } else {
            pwdProp.put("CUSTOM_TEXT", custom_text);
         }
      }
   }

   private static void setPwdStrengthener(JSONObject pwdProp, JSONObject pwdPolicy, boolean isNativeApp) throws Exception {
      int CUSTOM_LEVEL_BIT = 1;
      String force = pwdPolicy.optString("FORCE_LEVEL_Custom", null);
      if (isNativeApp) {
         int enabledForceLevelBit = Integer.valueOf(force);
         pwdPolicy.put("FORCE_LEVEL_Custom", String.valueOf(enabledForceLevelBit & CUSTOM_LEVEL_BIT));
      }

      pwdProp.put("PASSWORD_STRENGTHENER", pwdPolicy);
   }

   public static JSONObject getStatusObject(String message, String severity, String type, String source) throws JSONException {
      JSONObject status = new JSONObject();
      if (message != null && !message.equals("")) {
         status.put("TYPE", type);
         status.put("SOURCE", source);
         status.put("DISPLAY_MESSAGE", message);
         status.put("SEVERITY", severity);
      }

      return status;
   }

   public static Properties getFormattedStatus(String errorCode) {
      Properties statusProp = new Properties();

      try {
         if (errorCode.equals("00001007")) {
            statusProp.put("STATUS", getStatusArray(getStatusObject("adssp.common.error.not_authorized", "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECOTRY")));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return statusProp;
   }

   public static JSONObject getResponseObject(HttpServletRequest request) {
      return request.getAttribute("RESPONSE") != null ? (JSONObject)request.getAttribute("RESPONSE") : new JSONObject();
   }

   public static void removeSecureValues(JSONObject responseObj) {
      String[] secureParams = new String[]{"OBJECT_GUID", "USER_DN", "OBJECT_SID"};

      for (int index = 0; index < secureParams.length; index++) {
         responseObj.remove(secureParams[index]);
      }
   }

   public static void setResponseObjet(HttpServletRequest request, JSONObject responseObj) {
      removeSecureValues(responseObj);
      request.setAttribute("RESPONSE", responseObj);
   }

   public static Boolean isRequestValid(HttpServletRequest request, JSONObject responseObj) throws JSONException {
      if (!request.getRequestURI().startsWith("/api/Authentication")
         && (
            !request.getRequestURI().startsWith("/api/PasswordSelfService")
               || request.getParameter("apiToCall") == null
               || !request.getParameter("apiToCall").equals("verifyUser")
         )) {
         responseObj.put("SESSION_STATUS", "INVALID");
         return true;
      } else {
         return false;
      }
   }

   public static JSONObject setLicenseError(HttpServletRequest request) throws JSONException {
      JSONObject responseObj = new JSONObject();
      JSONObject status = getStatusObject("adssp.common.text.license_msg_components", "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECTORY");
      JSONArray statusArray = new JSONArray();
      statusArray.put(status);
      responseObj.put("STATUS", statusArray);
      request.setAttribute("RESPONSE", responseObj);
      return responseObj;
   }

   public static JSONArray getStatusArray(JSONObject status) {
      JSONArray statusArray = new JSONArray();
      statusArray.put(status);
      return statusArray;
   }

   public static boolean isValidUserSession(HttpServletRequest request) throws Exception {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
      String domainName = domainDetails.getProperty("LOGIN_DOMAIN_NAME");
      String loginName = domainDetails.getProperty("LOGIN_NAME");
      if (domainName != null && loginName != null) {
         return true;
      } else {
         session.invalidate();
         return false;
      }
   }

   public static boolean isMobileAppURIAuthenticated(HttpServletRequest request) {
      HttpSession session = request.getSession();
      return session.getAttribute("ADMP_SESSION_LOGIN_ID") != null;
   }
}
