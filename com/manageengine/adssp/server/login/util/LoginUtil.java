package com.manageengine.adssp.server.login.util;

import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.login.validators.ADAccountValidator;
import com.manageengine.adssp.server.login.validators.AccountValidator;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.authenticators.SSPMobileAppAuthenticator;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LoginUtil {
   public static final String LOGIN_STATUS = "LOGIN_STATUS";
   public static final String PASSWORDLESS = "PASSWORDLESS";
   public static final String PASSWORD = "PASSWORD";
   public static final Long[] UNSUPPORTED_LOGIN_MFA_ENROLL_METHODS = new Long[]{MFAConfigurationHandler.AD_SQA_VERIFICATION_ID};
   public static final Long[] UNSUPPORTED_MOBILESITE_LOGIN_MFA_ENROLL_METHODS = new Long[]{
      MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID,
      MFAConfigurationHandler.QR_CODE_VERIFICATION_ID,
      MFAConfigurationHandler.TOTP_VERIFICATION_ID,
      MFAConfigurationHandler.PN_VERIFICATION_ID,
      MFAConfigurationHandler.AD_SQA_VERIFICATION_ID,
      MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID
   };
   public static final String[] AUTHN_CRITICAL_SESSION_PARAMS = new String[]{"IS_TFA_SKIPPED_USER", "PWD_EXPIRED", "POLICY_ID", "ENROLLMENT_TOKEN"};
   private static Logger logger = Logger.getLogger(LoginUtil.class.getName());

   public static void getTrustExpiryPeriodProps(JSONObject mfaProps, String trustExpiryPeriodType) throws Exception {
      switch (trustExpiryPeriodType) {
         case "HOURS":
            mfaProps.put("TRUST_PERIOD_TYPE", "adssp.common.text.hours");
            mfaProps.put("TRUST_VALIDITY_TYPE", "adssp.login.tfa.trust_browser_no_hours");
            break;
         case "MINUTES":
            mfaProps.put("TRUST_PERIOD_TYPE", "adssp.common.text.minutes");
            mfaProps.put("TRUST_VALIDITY_TYPE", "adssp.login.tfa.trust_browser_no_minutes");
            break;
         case "DAYS":
            mfaProps.put("TRUST_PERIOD_TYPE", "adssp.common.text.day_s");
            mfaProps.put("TRUST_VALIDITY_TYPE", "adssp.login.tfa.trust_browser_no_days");
      }
   }

   public static JSONObject constructLoginMFAProps(EnrollmentToken enrollmentToken, JSONObject requestObject, JSONObject policyConfigValues) throws Exception {
      JSONObject mfaProps = new JSONObject();
      int noOfFactors = requestObject.optInt("MFA_NO_OF_FACTORS");
      Long policyId = requestObject.optLong("POLICY_ID");
      String isTrustEnabled = policyConfigValues.optString("TFA_COOKIE_VALIDITY");
      Boolean showTrust = requestObject.getBoolean("SHOW_TRUST");
      String sessionExpiryTime = policyConfigValues.get("PRODUCT_MFA_SESSION_EXPIRY").equals("1")
         ? (String)policyConfigValues.get("PRODUCT_MFA_SESSION_EXPIRY_TIME")
         : "-1";
      mfaProps.put("OPERATION", "TWOFACTOR");
      mfaProps.put("IS_GINA", requestObject.optString("IS_GINA").equalsIgnoreCase("true"));
      mfaProps.put("IS_REDIRECT", true);
      mfaProps.put("ERROR_API", requestObject.getString("CONTEXT_PATH") + requestObject.getString("ERROR_API"));
      if (requestObject.optBoolean("IS_NATIVE_APP")) {
         mfaProps.put("IS_REDIRECT", false);
         mfaProps.put("REDIRECT_TO", "/RestAPI/AuthenticationAPI?operation=mobileLoginCallBack");
         String urlParams = "";
         ArrayList<String> paramName = new ArrayList<>(
            Arrays.asList("oldAppToken", "newAppToken", "appBundleId", "DEVICE_MODEL", "OS_VERSION", "DEVICE_UNIQUE_ID", "REDIRECT_MOBILE_URI")
         );

         for (int i = 0; i < paramName.size(); i++) {
            String val = requestObject.optString(paramName.get(i));
            urlParams = urlParams + paramName.get(i) + "=" + val + "&";
         }

         mfaProps.put("REDIRECT_MOBILE_URI", requestObject.optString("REDIRECT_MOBILE_URI"));
         urlParams = urlParams + "userName=" + URLEncoder.encode(enrollmentToken.getLoginName(), "UTF-8") + "&";
         urlParams = urlParams + "password=" + URLEncoder.encode(enrollmentToken.getDomainName(), "UTF-8") + "&";
         urlParams = urlParams + "domainName=" + URLEncoder.encode(enrollmentToken.getDomainName(), "UTF-8") + "&";
         urlParams = urlParams + "AUTHRULE_NAME=RSAAuthenticator&";
         mfaProps.put("REDIRECT_URI_PARAMS", urlParams);
      } else {
         mfaProps.put(
            "REDIRECT_TO",
            requestObject.getString("CONTEXT_PATH")
               + "/j_security_check?j_username="
               + URLEncoder.encode(enrollmentToken.getLoginName(), "UTF-8").replace("+", "%20")
               + "&j_password="
               + URLEncoder.encode(enrollmentToken.getDomainName(), "UTF-8").replace("+", "%20")
               + "&domainName="
               + URLEncoder.encode(enrollmentToken.getDomainName(), "UTF-8").replace("+", "%20")
               + "&AUTHRULE_NAME=RSAAuthenticator"
         );
         mfaProps.put("IS_FORM_SUBMIT", true);
      }

      mfaProps.put("VC_MAIL_NOTIFICATION_ID", 22L);
      mfaProps.put("VC_SMS_NOTIFICATION_ID", 23L);
      mfaProps.put("MFA_TRUST_MODE_ID", MFAUtil.TRUST_MODE_WEBPORTAL_LOGIN);
      mfaProps.put("SESSION_EXPIRY_TIME", sessionExpiryTime);
      mfaProps.put("HIDE_CAPTCHA", policyConfigValues.get("HIDE_CAPTCHA"));
      String showAudCap = ADSSPPersUtil.getSyMParameter("audioCaptcha");
      mfaProps.put("ENABLE_AUDIO_CAPTCHA", showAudCap != null && showAudCap.equalsIgnoreCase("true"));
      mfaProps.put("SHOW_TFA", !isTrustEnabled.equals("0") && showTrust && enrollmentToken.isEnrolled());
      mfaProps.put("IS_FROM_TFA", true);
      mfaProps.put("SKIP_CHOOSE_RECIPIENT", policyConfigValues.optBoolean("SKIP_CHOOSE_RECIPIENT", false));
      if (mfaProps.optBoolean("SHOW_TFA")) {
         JSONArray columns = new JSONArray();
         columns.put("TFA_COOKIE_VALIDITY").put("TFA_TRUST_CHECKED").put("TFA_COOKIE_VALIDITY_TYPE");
         JSONObject values = MFAUtil.getRequiredPCValues(policyId, columns, "SSPSecurity");
         mfaProps.put("TFA_COOKIE_VALIDITY", values.optString("TFA_COOKIE_VALIDITY"));
         mfaProps.put("TFA_TRUST_CHECKED", values.optString("TFA_TRUST_CHECKED").equals("1"));
         mfaProps.put("TRUST_TYPE", "adssp.login.tfa.trust_browser");
         getTrustExpiryPeriodProps(mfaProps, values.optString("TFA_COOKIE_VALIDITY_TYPE", "DAYS"));
      }

      List<Long> mandatoryAuths = enrollmentToken.getMandatoryEnrolledAuths();
      List<Long> optionalAuths = enrollmentToken.getOptionalEnrolledAuths();
      List<Long> userDisabledAuths = MFAUtil.getDisableAuthsForMFA(
         "DISABLED_TFA_ENROLLMENTS", mandatoryAuths, optionalAuths, enrollmentToken.getLoginId(), noOfFactors
      );
      if (requestObject.optBoolean("isMobile")) {
         optionalAuths.removeAll(new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MOBILE_METHODS)));
         userDisabledAuths.removeAll(new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MOBILE_METHODS)));
      }

      if (requestObject.optBoolean("IS_NATIVE_APP")) {
         optionalAuths.removeAll(new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_NATIVE_MOBILE_METHODS)));
         userDisabledAuths.removeAll(new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_NATIVE_MOBILE_METHODS)));
         List<String> tokenList = SSPMobileAppAuthenticator.getUniqueTokenList(64L, enrollmentToken.getLoginId());
         if (tokenList != null && !tokenList.equals("") && requestObject.optString("ONE_AUTH_UNIQUE_TOKEN") != null) {
            String oneAuthToken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN");
            if (tokenList.contains(oneAuthToken)) {
               optionalAuths.remove(MFAConfigurationHandler.PN_VERIFICATION_ID);
               userDisabledAuths.remove(MFAConfigurationHandler.PN_VERIFICATION_ID);
            }
         }
      }

      if (userDisabledAuths.size() > 0) {
         optionalAuths.removeAll(userDisabledAuths);
         if (optionalAuths.isEmpty()) {
            Set<Long> enrolledAuths = enrollmentToken.getEnrolledAuths();

            for (int i = 0; i < userDisabledAuths.size(); i++) {
               if (enrolledAuths.contains(userDisabledAuths.get(i))) {
                  optionalAuths.add(userDisabledAuths.get(i));
               }
            }
         }
      }

      mfaProps.put("MANDATORY_AUTHS", mandatoryAuths);
      mfaProps.put("OPTIONAL_AUTHS", optionalAuths);
      if (!enrollmentToken.isEnrolled()) {
         if (enrollmentToken.getOptionalEnrolledAuths().size() == 0 && enrollmentToken.getMandatoryEnrolledAuths().size() == 0) {
            mfaProps.put("OPTIONAL_AUTHS", enrollmentToken.getPartiallyEnrolledAuths());
         }

         int enrolledFactors = enrollmentToken.getMandatoryEnrolledAuths().size() + mfaProps.getJSONArray("OPTIONAL_AUTHS").length();
         noOfFactors = enrolledFactors < noOfFactors ? enrolledFactors : noOfFactors;
      }

      mfaProps.put("MFA_NO_OF_FACTORS", noOfFactors);
      mfaProps.put("MFA_ACCESS_MODULE_NAME", "LOGIN");
      return mfaProps;
   }

   public static JSONObject constructSSOAppsLoginMFAProps(EnrollmentToken enrollmentToken, JSONObject requestObject, JSONObject policyConfigValues) throws Exception {
      JSONObject mfaProps = new JSONObject();
      int noOfFactors = requestObject.optInt("MFA_NO_OF_FACTORS");
      Long policyId = requestObject.optLong("POLICY_ID");
      String isTrustEnabled = policyConfigValues.optString("SSO_APPS_MFA_TRUST_VALIDITY");
      Boolean showTrust = requestObject.getBoolean("SHOW_TRUST");
      String sessionExpiryTime = policyConfigValues.optBoolean("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY")
         ? (String)policyConfigValues.get("SSO_APPS_MFA_SESSION_EXPIRY_TIME")
         : "-1";
      mfaProps.put("OPERATION", "TWOFACTOR");
      mfaProps.put("IS_GINA", requestObject.optString("IS_GINA").equalsIgnoreCase("true"));
      mfaProps.put("IS_REDIRECT", true);
      mfaProps.put("ERROR_API", requestObject.getString("CONTEXT_PATH") + requestObject.getString("ERROR_API"));
      mfaProps.put(
         "REDIRECT_TO",
         requestObject.getString("CONTEXT_PATH")
            + "/j_security_check?j_username="
            + URLEncoder.encode(enrollmentToken.getLoginName(), "UTF-8").replace("+", "%20")
            + "&j_password="
            + URLEncoder.encode(enrollmentToken.getDomainName(), "UTF-8").replace("+", "%20")
            + "&domainName="
            + URLEncoder.encode(enrollmentToken.getDomainName(), "UTF-8").replace("+", "%20")
            + "&AUTHRULE_NAME=RSAAuthenticator"
      );
      mfaProps.put("IS_FORM_SUBMIT", true);
      mfaProps.put("VC_MAIL_NOTIFICATION_ID", 26L);
      mfaProps.put("VC_SMS_NOTIFICATION_ID", 27L);
      mfaProps.put("MFA_TRUST_MODE_ID", MFAUtil.TRUST_MODE_SSO_APPS_MFA);
      mfaProps.put("SESSION_EXPIRY_TIME", sessionExpiryTime);
      mfaProps.put("HIDE_CAPTCHA", policyConfigValues.get("HIDE_CAPTCHA"));
      String showAudCap = ADSSPPersUtil.getSyMParameter("audioCaptcha");
      mfaProps.put("ENABLE_AUDIO_CAPTCHA", showAudCap != null && showAudCap.equalsIgnoreCase("true"));
      mfaProps.put("SHOW_TFA", !isTrustEnabled.equals("0") && showTrust && enrollmentToken.isEnrolled());
      mfaProps.put("IS_FROM_TFA", true);
      mfaProps.put("SKIP_CHOOSE_RECIPIENT", policyConfigValues.optBoolean("SKIP_CHOOSE_RECIPIENT", false));
      if (mfaProps.optBoolean("SHOW_TFA")) {
         JSONArray columns = new JSONArray();
         columns.put("SSO_APPS_MFA_TRUST_VALIDITY").put("SSO_APPS_MFA_TRUST_CHECKED").put("SSO_APPS_MFA_TRUST_VALIDITY_TYPE");
         JSONObject values = MFAUtil.getRequiredPCValues(policyId, columns, "SSPSecurity");
         mfaProps.put("TFA_COOKIE_VALIDITY", values.optString("SSO_APPS_MFA_TRUST_VALIDITY"));
         mfaProps.put("TFA_TRUST_CHECKED", values.optString("SSO_APPS_MFA_TRUST_CHECKED").equals("1"));
         mfaProps.put("TRUST_TYPE", "adssp.login.tfa.trust_browser");
         getTrustExpiryPeriodProps(mfaProps, values.optString("SSO_APPS_MFA_TRUST_VALIDITY_TYPE", "DAYS"));
      }

      List<Long> mandatoryAuths = enrollmentToken.getMandatoryEnrolledAuths();
      List<Long> optionalAuths = enrollmentToken.getOptionalEnrolledAuths();
      List<Long> userDisabledAuths = MFAUtil.getDisableAuthsForMFA(
         "DISABLED_SSO_APPS_MFA_ENROLLMENTS", mandatoryAuths, optionalAuths, enrollmentToken.getLoginId(), noOfFactors
      );
      if (requestObject.optBoolean("isMobile")) {
         optionalAuths.removeAll(new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MOBILE_METHODS)));
         userDisabledAuths.removeAll(new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MOBILE_METHODS)));
      }

      if (userDisabledAuths.size() > 0) {
         optionalAuths.removeAll(userDisabledAuths);
         if (optionalAuths.isEmpty()) {
            Set<Long> enrolledAuths = enrollmentToken.getEnrolledAuths();

            for (int i = 0; i < userDisabledAuths.size(); i++) {
               if (enrolledAuths.contains(userDisabledAuths.get(i))) {
                  optionalAuths.add(userDisabledAuths.get(i));
               }
            }
         }
      }

      mfaProps.put("MANDATORY_AUTHS", mandatoryAuths);
      mfaProps.put("OPTIONAL_AUTHS", optionalAuths);
      if (!enrollmentToken.isEnrolled()) {
         if (enrollmentToken.getOptionalEnrolledAuths().size() == 0 && enrollmentToken.getMandatoryEnrolledAuths().size() == 0) {
            mfaProps.put("OPTIONAL_AUTHS", enrollmentToken.getPartiallyEnrolledAuths());
         }

         int enrolledFactors = enrollmentToken.getMandatoryEnrolledAuths().size() + mfaProps.getJSONArray("OPTIONAL_AUTHS").length();
         noOfFactors = enrolledFactors < noOfFactors ? enrolledFactors : noOfFactors;
      }

      mfaProps.put("MFA_NO_OF_FACTORS", noOfFactors);
      mfaProps.put("MFA_ACCESS_MODULE_NAME", "LOGIN");
      return mfaProps;
   }

   public static EnrollmentToken getLoginEnrollmentToken(
      Long loginId, Long policyId, JSONArray authDetails, int moduleId, int noOfFactors, JSONObject requestObject
   ) throws Exception {
      JSONArray enrollmentModules = new JSONArray();
      JSONObject enrollmodule = new JSONObject();
      enrollmodule.put("NO_OF_FACTORS", noOfFactors);
      enrollmodule.put("MODULE_ID", moduleId);
      enrollmodule.put("AUTH_DETAILS", authDetails);
      enrollmentModules.put(enrollmodule);
      requestObject.put("ENROLL_MODULES", enrollmentModules);
      if (requestObject.optBoolean("IS_MOBILE")) {
         requestObject.put("UNSUPPORTED_ENROLL_METHODS", Arrays.asList(UNSUPPORTED_MOBILESITE_LOGIN_MFA_ENROLL_METHODS));
      } else {
         requestObject.put("UNSUPPORTED_ENROLL_METHODS", Arrays.asList(UNSUPPORTED_LOGIN_MFA_ENROLL_METHODS));
      }

      requestObject.put("RESPONSE_API", "/ServletAPI/selfservice/getListViewData");
      return new EnrollmentToken(loginId, policyId, requestObject);
   }

   public static void authenticate(String loginName, String domainName, String password, JSONObject result) throws Exception {
      String authStatus = "FAILURE";
      String message = "adssp.common.text.unexpected_error";

      try {
         String serverName = ADAuthHandler.getDomainDetails(domainName, "DOMAIN_NAME").getProperty("SERVER_NAME");
         Properties statusProp = ADHandler.DomainUserADAuth(serverName, domainName, loginName, password, ADSMPersUtil.checkLDAPSSL());
         String auth = statusProp.getProperty("IsAuthenticated");
         String status = statusProp.getProperty("Status");
         if (status == null) {
            status = statusProp.getProperty("Bind_Error");
         }

         Boolean isAuthenticated = auth != null && !auth.equalsIgnoreCase("false");
         if (isAuthenticated) {
            authStatus = "SUCCESS";
            message = status != null ? status : "";
         } else {
            message = status == null ? "adssp.login.ad.error.authentication_failed" : ADMPADAuthenticator.getLoginStatusMsg(status);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      result.put("STATUS", authStatus);
      result.put("MESSAGE", message);
   }

   public static void clearAuthnCriticalSessionData() {
      HttpSession session = (SecurityUtil.getCurrentRequest() != null ? SecurityUtil.getCurrentRequest() : IDMThreadLocal.getCurrentRequest()).getSession();

      for (String attribute : AUTHN_CRITICAL_SESSION_PARAMS) {
         session.removeAttribute(attribute);
      }
   }

   public static boolean isBlockingModuleEnabled(String loginName, String domainName) {
      Boolean isModuleEnabled = false;

      try {
         Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
         Long policyId;
         if (loginId != null && ADSSPRoleHandler.isADSSPUser(loginId)) {
            policyId = PolicyHandler.getTechnicianPolicyID();
         } else if (loginId == null) {
            policyId = PolicyHandler.getPolicyId(domainName, loginName);
         } else {
            policyId = PolicyHandler.getPolicyId(loginId);
         }

         isModuleEnabled = MFAUtil.isModuleEnabled(policyId, MFAConstants.BlockingModule.PASSWORD_AUTHENTICATION.getBitValue());
      } catch (Exception var5) {
         logger.log(Level.INFO, "Not able to get module enabled status - " + var5.getMessage());
      }

      return isModuleEnabled;
   }

   public static String enrollPrimaryFailure(String loginName, String domainName, HttpServletRequest request) throws LoginException {
      HttpSession session = request.getSession();

      try {
         Boolean blockingAllowed = !LicenseUtil.isFreeToolModule() ? true : domainName.equals("ADSelfService Plus Authentication");
         if (session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null && (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED") && blockingAllowed) {
            Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
            if (loginId == null && loginName != null && domainName != null) {
               AccountValidator validator = new ADAccountValidator(loginName, domainName);
               validator.validate();
               if (!StringUtil.isEmpty(validator.getErrorMessage()) || !validator.isAccountValid() || !validator.isLoginAllowed()) {
                  throw new LoginException(validator.getErrorMessage());
               }

               loginId = ADSSPUserHandler.addDomainUser(loginName, domainName);
            }

            if (loginId != null) {
               Long policyId = PolicyHandler.getPolicyId(loginId);
               if (ADSSPRoleHandler.isTechnician(loginId) && ADSSPRoleHandler.isADSSPUser(loginId)) {
                  policyId = PolicyHandler.getTechnicianPolicyID();
               }

               JSONObject requestObject = new JSONObject();
               session.setAttribute("BLOCKING_MODULE_TYPE", MFAConstants.BlockingModule.PASSWORD_AUTHENTICATION.getBitValue());
               CommonUtil.parseRequest(request, requestObject);
               MFAUtil.parseRequestForMFA(request, requestObject);
               JSONObject blockDetails = MFAUtil.enrollBlocking(loginId, policyId, false, requestObject);
               session.removeAttribute("BLOCKING_MODULE_TYPE");
               session.removeAttribute("IS_MODULE_BLOCKING_ENABLED");
               if (blockDetails.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
                  return "adssp.security.que.rp.ua.page.account.blocked";
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "enrollPrimaryFailure : Not able to create user account Message - " + var9.getMessage());
      }

      return "adssp.login.common.error.invalid_login";
   }

   public static enum ALLOWED_ALERT_MSGS {
      ACCOUNT_DISABLED("adssp.login.common.error.acc_has_disabled"),
      ACCOUNT_RESTRICTED("adssp.login.common.error.permission_denied_restrict"),
      ACCOUNT_RESTRICTED_COMMON_ERROR("adssp.common.error.permission_denied_restrict"),
      ACCOUNT_EXPIRED("adssp.login.common.error.acc_has_expired"),
      ACCOUNT_NOT_CONFIGURED_MFA("adssp.login.tfa.tfa_not_configured"),
      ALREADY_ACTIVE_SESSION("adssp.login.common.error.user_already_loggedin"),
      PRODUCT_ACCESS_RESTRICTION("adssp.login.page.complete_admin_security_actions"),
      ADMIN_ACCESS_RESTRICTION("adssp.login.restricted"),
      PERMISSION_DENIED("adssp.login.common.error.permission_denied"),
      LICENSE_EXCEED("adssp.exception.java.license.license_exceeded_contact_admin"),
      ACCOUNT_TIME_RESTRICTED("adssp.login.common.error.acc_has_restricted");

      private String key;

      private ALLOWED_ALERT_MSGS(String errorMsg) {
         this.key = errorMsg;
      }

      String getValue() {
         return this.key;
      }

      public static Boolean has(String errorMsg) {
         for (LoginUtil.ALLOWED_ALERT_MSGS error : values()) {
            if (error.getValue().equalsIgnoreCase(errorMsg)) {
               return true;
            }
         }

         return false;
      }
   }

   public static enum RESTRICTED_ALERT_MSGS {
      USER_NOT_FOUND("adssp.login.common.error.no_such_account_for_choosen_domain"),
      INVALID_LOGIN("adssp.login.common.error.invalid_login"),
      ACCOUNT_LOCKED_OUT("adssp.login.common.error.acc_has_locked"),
      ACCOUNT_EXPIRED("adssp.login.common.error.acc_has_expired"),
      ACCOUNT_DISABLED("adssp.login.common.error.acc_has_disabled"),
      ACCOUNT_TIME_RESTRICTED("adssp.login.common.error.acc_has_restricted"),
      ACCOUNT_PWD_EXPIRED("adssp.login.common.error.pwd_expired"),
      ACCOUNT_MULTI_MATCH("adssp.login.common.error.multiple_accounts_matched"),
      SERVICE_ACCOUNT_EXPIRED("adssp.custom.error.text_service_acc_expired"),
      ACCOUNT_RESTRICTED("adssp.login.common.error.permission_denied_restrict"),
      NO_PASSWORD_CONFIGURED("adssp.login.common.error.no_password_configured"),
      ACCOUNT_RESTRICTED_COMMON_ERROR("adssp.common.error.permission_denied_restrict"),
      ACCOUNT_NOT_CONFIGURED_MFA("adssp.login.tfa.tfa_not_configured"),
      ALREADY_ACTIVE_SESSION("adssp.login.common.error.user_already_loggedin"),
      PERMISSION_DENIED("adssp.login.common.error.permission_denied"),
      LICENSE_EXCEED("adssp.exception.java.license.license_exceeded_contact_admin"),
      PRODUCT_ACCESS_RESTRICTION("adssp.login.page.complete_admin_security_actions"),
      ADMIN_ACCESS_RESTRICTION("adssp.login.restricted");

      private String key;

      private RESTRICTED_ALERT_MSGS(String errorMsg) {
         this.key = errorMsg;
      }

      String getValue() {
         return this.key;
      }

      public static Boolean has(String errorMsg) {
         for (LoginUtil.RESTRICTED_ALERT_MSGS error : values()) {
            if (error.getValue().equalsIgnoreCase(errorMsg)) {
               return true;
            }
         }

         return false;
      }
   }
}
