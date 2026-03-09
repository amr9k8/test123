package com.adventnet.sym.adsm.common.webclient.selfservice.implementation;

import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.DuoWebAuthenticator;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.tfa.TFAHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.enrollment.EnrollmentConstants;
import com.adventnet.sym.adsm.common.webclient.selfservice.FIDORegister;
import com.adventnet.sym.adsm.common.webclient.selfservice.MobileAuthRegister;
import com.adventnet.sym.adsm.common.webclient.selfservice.QARegister;
import com.adventnet.sym.adsm.common.webclient.selfservice.VCRegister;
import com.adventnet.sym.adsm.common.webclient.selfservice.YubikeyAuthRegister;
import com.adventnet.sym.adsm.common.webclient.selfservice.interfaces.Enrollment;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.Handler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.PERMISSION;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.mfa.MFAConstants.BlockingModule;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.CustomTOTPAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.DUOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.MicrosoftAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.YubiKeyAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.ZohoOneAuthenticator;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TabCustomization;
import com.manageengine.adssp.server.util.file.ImageUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class EnrollmentImpl implements Enrollment, EnrollmentConstants {
   private static Logger logger = Logger.getLogger(EnrollmentImpl.class.getName());

   public JSONObject excute(HttpServletRequest request, Boolean changeAllKeysToValue) throws JSONException {
      JSONObject responseObj = null;

      try {
         responseObj = this.excute(request);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Locale locale = ResourceBundleMgr.getInstance().getClientLocale(loginId, request);
         ADSResourceBundle rb = I18N.getInstance().getBundle("adssp/ApplicationResources", locale);
         if (responseObj.has("PREDEFINED_QUESTION_LIST")) {
            ArrayList preDefinedList = (ArrayList)responseObj.get("PREDEFINED_QUESTION_LIST");

            for (int i = 0; i < preDefinedList.size(); i++) {
               Properties quesObj = (Properties)preDefinedList.get(i);
               String quesKey = quesObj.getProperty("QUESTION_TEXT");
               if (changeAllKeysToValue
                  || !changeAllKeysToValue && !quesKey.equals("adssp.xml.qadesign.alert_select_qn") && !quesKey.equals("admin.pre.questions.q0")) {
                  String quesValue = rb.getString(quesKey);
                  quesObj.setProperty("QUESTION_TEXT", quesValue);
                  preDefinedList.set(i, quesObj);
               }
            }

            responseObj.put("PREDEFINED_QUESTION_LIST", preDefinedList);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return responseObj;
   }

   @Override
   public JSONObject excute(HttpServletRequest request) throws JSONException {
      JSONObject jObject = new JSONObject();
      HttpSession session = request.getSession();
      String forward = "settings";
      Boolean isReg = null;
      String isEnroll = null;

      try {
         Properties enrollmentProps = new Properties();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Boolean isDUAsTech = ADMPUserHandler.isDomainUserTechnician(loginId);
         if (isDUAsTech) {
            forward = "adminEnrollment";
         }

         Long policyId = (Long)session.getAttribute("POLICY_ID");
         EnrollmentToken enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, new JSONObject());
         List<Long> enabledAuths = enrollmentToken.getEnabledAuths();
         JSONObject json = APCModuleHandler.getModuleFlagValues(policyId, "ENROLLMENT");
         isEnroll = EnrollmentHandler.isEnrolled(loginId, request);
         isReg = isEnroll.equals("true");
         boolean isMFASupported = true;
         if (MobileUtil.isNativeApp(request)) {
            MobileOneAuthHandler.validateAndSetOneAuthTokenDetails(request);
            isMFASupported = MobileUtil.isMFASupportedApp(request);
         }

         Properties dNDet = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = dNDet.getProperty("LOGIN_DOMAIN_NAME");
         String logonName = dNDet.getProperty("LOGIN_NAME");
         ArrayList colNames = new ArrayList();
         json = APCModuleHandler.getModuleFlagValues(policyId, "ID_VERIFICATIONS");
         colNames.add("MOBILE_FORMAT");
         colNames.add("MAIL_FORMAT");
         colNames.add("EMAIL_DOMAIN_RESTRICT_TYPE");
         colNames.add("MOBILE_FORMAT_RESTRICT_TYPE");
         colNames.add("SEC_MOBILE_MAX_LIMIT");
         colNames.add("SEC_MAIL_MAX_LIMIT");
         Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         String mobileFormat = (String)colValues.get("MOBILE_FORMAT");
         String mailFormat = (String)colValues.get("MAIL_FORMAT");
         Long emailDomainRestrictType = Long.parseLong((String)colValues.get("EMAIL_DOMAIN_RESTRICT_TYPE"));
         Long mobileFormatRestrictType = Long.parseLong((String)colValues.get("MOBILE_FORMAT_RESTRICT_TYPE"));
         Integer secMailMaxLimit = Integer.parseInt((String)colValues.get("SEC_MAIL_MAX_LIMIT"));
         Integer secMobileMaxLimit = Integer.parseInt((String)colValues.get("SEC_MOBILE_MAX_LIMIT"));
         Long isSQAEnabled = enabledAuths.contains(MFAConfigurationHandler.SQA_VERIFICATION_ID) ? 1L : 0L;
         Long isVCEnabled = !enabledAuths.contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID)
               && !enabledAuths.contains(MFAConfigurationHandler.SMS_VERIFICATION_ID)
            ? 0L
            : 1L;
         Long isAuthEnabled = enabledAuths.contains(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID) ? 1L : 0L;
         Long isDuoEnabled = enabledAuths.contains(MFAConfigurationHandler.DUO_VERIFICATION_ID) ? 1L : 0L;
         Long isRsaEnabled = enabledAuths.contains(MFAConfigurationHandler.RSA_VERIFICATION_ID) ? 1L : 0L;
         Long isRADIUSEnabled = enabledAuths.contains(MFAConfigurationHandler.RADIUS_VERIFICATION_ID) ? 1L : 0L;
         Long isPushEnabled = enabledAuths.contains(MFAConfigurationHandler.PN_VERIFICATION_ID) ? 1L : 0L;
         Long isFPEnabled = enabledAuths.contains(MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID) ? 1L : 0L;
         Long isQREnabled = enabledAuths.contains(MFAConfigurationHandler.QR_CODE_VERIFICATION_ID) ? 1L : 0L;
         Long isTotpEnabled = enabledAuths.contains(MFAConfigurationHandler.TOTP_VERIFICATION_ID) ? 1L : 0L;
         Long isSAMLIDPEnabled = enabledAuths.contains(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID) ? 1L : 0L;
         Long isADQuestionsEnabled = enabledAuths.contains(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID) ? 1L : 0L;
         Long isMSAuthEnabled = enabledAuths.contains(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID) ? 1L : 0L;
         Long isYKAuthEnabled = enabledAuths.contains(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID) ? 1L : 0L;
         Long isZohoOneAuthEnabled = enabledAuths.contains(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID) ? 1L : 0L;
         Long isSmartCardAuthEnabled = enabledAuths.contains(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID) ? 1L : 0L;
         Long isCustomTOTPAuthEnabled = enabledAuths.contains(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) ? 1L : 0L;
         Long isAzureNPSMFAEnabled = enabledAuths.contains(MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID) ? 1L : 0L;
         Long isFIDOAuthEnabled = enabledAuths.contains(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID) ? 1L : 0L;
         if (MobileUtil.isNativeApp(request)) {
            isFIDOAuthEnabled = 0L;
         }

         if (MobileUtil.isNativeApp(request)
            && !MobileUtil.isThisFeatureSupported(request, 163L, 158L)
            && TOTPUtil.isHardwareToken(enrollmentToken.getPolicyId())) {
            isCustomTOTPAuthEnabled = 0L;
         }

         if (isDuoEnabled == 1L) {
            jObject.put("LOGIN_ID", loginId);
            jObject.put("DUO_ENROLLED", enrollmentToken.isEnrolled(MFAConfigurationHandler.DUO_VERIFICATION_ID));
            TFAHandler.setPropsinRequest(request, policyId, "DuoWebAuthenticator", "DUOWEB", jObject);
            request.setAttribute("LOGIN_NAME", logonName);
            request.setAttribute("DOMAIN_NAME", domainName);
         }

         ArrayList verifyId = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request);
         Long forceAllIdent = verifyId.size() == 0 ? 0L : 1L;
         Boolean isModuleEnabled = MFAUtil.isModuleEnabled(enrollmentToken.getPolicyId(), BlockingModule.ENROLLMENT.getBitValue());
         if (isModuleEnabled) {
            JSONObject userBlockedDetails = MFAUtil.getUserBlockedDetails(enrollmentToken.getPolicyId(), enrollmentToken.getLoginId());
            if (userBlockedDetails.has("attemptsRemaining")) {
               jObject.put("ATTEMPTS_REMAINING", userBlockedDetails.optLong("attemptsRemaining"));
            }
         }

         json = APCModuleHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
         Long forceSecMail = new Long((String)json.get("FORCE_SEC_MAIL"));
         Long forceSecMobile = new Long((String)json.get("FORCE_SEC_MOBILE"));
         Long enSecMail = new Long((String)json.get("ENABLE_SEC_MAIL"));
         Long enSecMobile = new Long((String)json.get("ENABLE_SEC_MOBILE"));
         colNames.clear();
         colNames.add("PREVENT_MUL_BYTE_CHAR");
         colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPQASettings");
         Long isMulByteDisabled = new Long((String)colValues.get("PREVENT_MUL_BYTE_CHAR"));
         enrollmentProps.put("isMulByteDisabled", isMulByteDisabled);
         if (mobileFormat != null) {
            if (mobileFormat.contains(",") && MobileUtil.isNativeApp(request) && !MobileUtil.isMultipleMobFormatSupported(request)) {
               String[] mobileFormatArray = mobileFormat.split(",");
               mobileFormat = mobileFormatArray[0];
            }

            if (mobileFormat.length() > 0) {
               enrollmentProps.put("mobileFormat", mobileFormat);
               enrollmentProps.put("MOBILE_FORMAT_RESTRICT_TYPE", mobileFormatRestrictType);
            }
         }

         if (mailFormat != null && mailFormat.length() > 0) {
            enrollmentProps.put("mailFormat", mailFormat);
            enrollmentProps.put("EMAIL_DOMAIN_RESTRICT_TYPE", emailDomainRestrictType);
         }

         if (MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 154L, 152L)) {
            enrollmentProps.put("ENABLE_SEC_MAIL_MOBILE", enSecMail != 1L && enSecMobile != 1L ? 0 : 1);
            enrollmentProps.remove("mobileFormat");
         }

         Properties prop = UserUtil.getUserData(domainName, logonName);
         String guid = prop.getProperty("objectGUID");
         enrollmentProps.put("ENABLE_MOBILE_AUTH", isAuthEnabled);
         enrollmentProps.put("SQA_ENABLED", isSQAEnabled);
         enrollmentProps.put("VC_ENABLED", isVCEnabled);
         enrollmentProps.put("DUO_WEB", isDuoEnabled);
         enrollmentProps.put("RSA", isRsaEnabled);
         enrollmentProps.put("AD_SECURITY_QUESTION", isADQuestionsEnabled);
         enrollmentProps.put("RADIUS", isRADIUSEnabled);
         enrollmentProps.put("PUSH_NOTIFICATION_AUTH", isPushEnabled);
         enrollmentProps.put("FINGER_PRINT_AUTH", isFPEnabled);
         enrollmentProps.put("QR_CODE_AUTH", isQREnabled);
         enrollmentProps.put("TOTP_AUTH", isTotpEnabled);
         enrollmentProps.put("SAML_IDP_AUTH", isSAMLIDPEnabled);
         enrollmentProps.put("MS_AUTH", isMSAuthEnabled);
         enrollmentProps.put("ZOHO_ONE_AUTH", isZohoOneAuthEnabled);
         enrollmentProps.put("YK_AUTH", isYKAuthEnabled);
         enrollmentProps.put("SC_AUTH", isSmartCardAuthEnabled);
         enrollmentProps.put("CUSTOM_TOTP_AUTH", isCustomTOTPAuthEnabled);
         enrollmentProps.put("AZURE_NPS_MFA", isAzureNPSMFAEnabled);
         enrollmentProps.put("FIDO_AUTH", isFIDOAuthEnabled);
         enrollmentProps.put("POLICY_ID", policyId);
         enrollmentProps.put("LOGIN_NAME", logonName);
         enrollmentProps.put("DOMAIN_NAME", domainName);
         enrollmentProps.put("FORCE_SEC_MAIL", forceSecMail);
         enrollmentProps.put("FORCE_SEC_MOBILE", forceSecMobile);
         enrollmentProps.put("ENABLE_SEC_MAIL", enSecMail);
         enrollmentProps.put("ENABLE_SEC_MOBILE", enSecMobile);
         enrollmentProps.put("SEC_MAIL_MAX_LIMIT", secMailMaxLimit);
         enrollmentProps.put("SEC_MOBILE_MAX_LIMIT", secMobileMaxLimit);
         enrollmentProps.put("OBJECT_GUID", guid);
         enrollmentProps.put("FORCE_ALL_IDENTITY", forceAllIdent);
         enrollmentProps.put("VERIFICATION_DETAILS", IdentityVerifyHandler.getIdentityDetails(policyId, request, false));
         JSONObject responseObject = new JSONObject();
         JSONObject requestObject = new JSONObject();
         if (isPushEnabled == 1L) {
            enrollmentProps.put(
               "IS_ABLE_TO_REMOVE_PUSH",
               EnrollmentHandler.isAbleToRemove(
                  enrollmentToken, IdentityVerifyHandler.PN_VERIFICATION_ID, enrollmentToken.getPolicyId(), requestObject, responseObject
               )
            );
         }

         if (isQREnabled == 1L) {
            enrollmentProps.put(
               "IS_ABLE_TO_REMOVE_QR",
               EnrollmentHandler.isAbleToRemove(
                  enrollmentToken, IdentityVerifyHandler.QR_CODE_VERIFICATION_ID, enrollmentToken.getPolicyId(), requestObject, responseObject
               )
            );
         }

         if (isTotpEnabled == 1L) {
            enrollmentProps.put(
               "IS_ABLE_TO_REMOVE_TOTP",
               EnrollmentHandler.isAbleToRemove(
                  enrollmentToken, IdentityVerifyHandler.TOTP_VERIFICATION_ID, enrollmentToken.getPolicyId(), requestObject, responseObject
               )
            );
         }

         if (isFPEnabled == 1L) {
            enrollmentProps.put(
               "IS_ABLE_TO_REMOVE_FP",
               EnrollmentHandler.isAbleToRemove(
                  enrollmentToken, IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID, enrollmentToken.getPolicyId(), requestObject, responseObject
               )
            );
         }

         session.setAttribute("enrollmentProps", enrollmentProps);
         loadValues(request, policyId, loginId);
         jObject = this.loadFromRequest(request, jObject);
      } catch (Exception var58) {
         forward = "settings";
         request.setAttribute("errMsg", var58.getMessage());
         logger.log(Level.INFO, "Exception while calling excute" + var58);
      }

      String action = request.getParameter("action");
      String uri = (String)request.getAttribute("javax.servlet.forward.request_uri");
      if (action != null && action.equals("authorization")) {
         session.setAttribute("forceEnroll", "1");
         jObject.put("FORCE_ENROLL", "1");
         request.setAttribute("ALLOW_TO_UPDATE", "update");
      } else {
         session.setAttribute("forceEnroll", "0");
         jObject.put("FORCE_ENROLL", "0");
         request.setAttribute("ALLOW_TO_UPDATE", "enroll");
      }

      try {
         if (MobileUtil.isNativeApp(request)) {
            MobileOneAuthHandler.setMobileOneAuthDetails(request, jObject);
         }
      } catch (Exception var57) {
         jObject.put("STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY")));
      }

      jObject.put("IS_ENROLLED", isEnroll);
      request.setAttribute("isEnrolled", isReg);
      jObject.put("ALLOW_TO_UPDATE", "enroll");
      jObject.put("ENROLLMENT_PROPERTIES", session.getAttribute("enrollmentProps"));
      jObject.put(
         "STATUS",
         getCustomizedStatus(ADSSPAPIUtil.getStatusObject((String)request.getAttribute("statusMessage"), "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECTORY"))
      );
      jObject.put("FORWARD", forward);
      if (MobileUtil.isMobileAppSettingEnabled("FORCE_SSL_PINNING")) {
         jObject.put("FORCE_SSL_PINNING", "true");
      }

      if (MobileUtil.isMobileAppSettingEnabled("FORCE_TLS_VALIDATION")) {
         jObject.put("FORCE_TLS_VALIDATION", "true");
      }

      jObject.put("ALLOW_ROOTED_DEVICES", MobileUtil.isMobileAppSettingEnabled("ALLOW_ROOTED_DEVICES"));
      return jObject;
   }

   private JSONObject loadFromRequest(HttpServletRequest request, JSONObject requestObj) throws JSONException {
      HttpSession session = request.getSession();
      requestObj.put("IS_MAIL_ENABLED", request.getAttribute("isEmailEnabled"));
      requestObj.put("IS_MOBILE_ENABLED", request.getAttribute("isMobileEnabled"));
      requestObj.put("PREDEFINED_QUESTION_LIST", request.getAttribute("preDefinedSet"));
      requestObj.put("AD_SECURITY_QUESTION_LIST", request.getAttribute("adSecurityQuestionList"));
      ArrayList mailList = (ArrayList)request.getAttribute("mail");
      requestObj.put("PRIMARY_MAIL", mailList != null && !mailList.isEmpty() ? (String)mailList.get(0) : null);
      ArrayList mobileList = (ArrayList)request.getAttribute("MobileList");
      requestObj.put("PRIMARY_MOBILE", mobileList != null && !mobileList.isEmpty() ? (String)mobileList.get(0) : null);
      requestObj.put("PRIMARY_MAIL_LIST", request.getAttribute("mail"));
      requestObj.put("PRIMARY_MOBILE_LIST", request.getAttribute("MobileList"));
      requestObj.put("SECONDARY_MAIL", request.getAttribute("MailIdList"));
      requestObj.put("SECONDARY_MOBILE", request.getAttribute("OtherMobileList"));
      if ((request.getAttribute("SecretKey") == null || request.getAttribute("SecretKey") == "")
         && (session.getAttribute("SECRET_KEY") != null || session.getAttribute("SECRET_KEY") != "")) {
         request.setAttribute("SecretKey", session.getAttribute("SECRET_KEY"));
      }

      requestObj.put("SECRET_KEY", session.getAttribute("SECRET_KEY"));
      requestObj.put("MS_AUTH_SECRET_KEY", session.getAttribute("MS_AUTH_SECRET_KEY"));
      requestObj.put("ZOHO_ONE_AUTH_SECRET_KEY", session.getAttribute("ZOHO_ONE_AUTH_SECRET_KEY"));
      requestObj.put("CUSTOM_TOTP_AUTH_SECRET_KEY", session.getAttribute("CUSTOM_TOTP_AUTH_SECRET_KEY"));
      requestObj.put("IS_HARDWARE_TOKEN", session.getAttribute("IS_HARDWARE_TOKEN"));
      requestObj.put("HARDWARE_TOKEN_SERIAL_NUMBER", session.getAttribute("HARDWARE_TOKEN_SERIAL_NUMBER"));
      requestObj.put("ENROLLED_IDS", request.getAttribute("ENROLLED_IDS"));
      if (MobileUtil.isNativeApp(request) && MobileUtil.isThisFeatureSupported(request, 161L, 157L)) {
         String path = System.getProperty("server.home")
            + File.separator
            + "webapps"
            + File.separator
            + "adssp"
            + File.separator
            + session.getAttribute("CUSTOM_TOTP_LOGO");
         String base64String = ImageUtil.getBase64Image(path, WHITE_LISTED_FILE_PATHS.AUTHENTICATOR_LOGO);
         requestObj.put("CUSTOM_TOTP_LOGO", base64String);
         requestObj.put("BUILD_NO", CommonUtil.getBuildNumber());
      } else {
         requestObj.put("CUSTOM_TOTP_LOGO", session.getAttribute("CUSTOM_TOTP_LOGO"));
      }

      requestObj.put("CUSTOM_TOTP_CONFIG", session.getAttribute("CUSTOM_TOTP_CONFIG"));
      requestObj.put("GOOGLE_AUTH_CONFIG", session.getAttribute("GOOGLE_AUTH_CONFIG"));
      requestObj.put("MS_AUTH_CONFIG", session.getAttribute("MS_AUTH_CONFIG"));
      requestObj.put("ZOHO_ONE_AUTH_CONFIG", session.getAttribute("ZOHO_ONE_AUTH_CONFIG"));
      requestObj.put("IS_GOOGLE_AUTH_USERNAME_VALID", session.getAttribute("IS_GOOGLE_AUTH_USERNAME_VALID"));
      requestObj.put("IS_MS_AUTH_USERNAME_VALID", session.getAttribute("IS_MS_AUTH_USERNAME_VALID"));
      requestObj.put("IS_CUSTOM_TOTP_AUTH_USERNAME_VALID", session.getAttribute("IS_CUSTOM_TOTP_AUTH_USERNAME_VALID"));
      requestObj.put("IS_ZOHO_ONE_AUTH_USERNAME_VALID", session.getAttribute("IS_ZOHO_ONE_AUTH_USERNAME_VALID"));
      requestObj.put("IS_ENROLLMENT_LIMIT_REACHED", session.getAttribute("IS_ENROLLMENT_LIMIT_REACHED"));
      requestObj.put("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS", session.getAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS"));
      requestObj.put("RESIDENT_KEY_OPTION", session.getAttribute("RESIDENT_KEY_OPTION"));
      requestObj.put("FIDO_TYPES", session.getAttribute("FIDO_TYPES"));
      requestObj.put("ENROLLED_CREDENTIALS", session.getAttribute("ENROLLED_CREDENTIALS"));
      return requestObj;
   }

   @Override
   public JSONObject register(HttpServletRequest request) throws JSONException {
      JSONObject jObject = new JSONObject();
      HttpSession session = request.getSession();
      boolean loadValues = false;
      int errorCount = 0;
      Boolean isAuthSuccess = true;
      Boolean isMSAuthSuccess = true;
      Boolean isZohoOneAuthSuccess = true;
      Boolean isYKAuthSuccess = true;
      Boolean isCustomTOTPAuthSuccess = true;
      Boolean isFIDOAuthSuccess = true;
      Boolean isVCSuccess = true;
      Boolean isDisenrolled = false;
      Boolean isEnrolled = false;
      Boolean sendResponseAsJSON = false;
      String forward = "settings";
      Long loginId = null;
      Long policyId = null;
      String isReg = null;
      String type = "ERROR";
      String forceUpdate = session.getAttribute("FORCE_UPDATE") != null ? (String)session.getAttribute("FORCE_UPDATE") : "false";
      String statusMsg = null;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         isReg = EnrollmentHandler.isEnrolled(loginId, request);
         Boolean isDUAsTech = ADMPUserHandler.isDomainUserTechnician(loginId);
         if (isDUAsTech) {
            forward = "adminEnrollment";
         }

         Properties prop = (Properties)session.getAttribute("enrollmentProps");
         Long isSQAEnabled = (Long)prop.get("SQA_ENABLED");
         Long isVCEnabled = (Long)prop.get("VC_ENABLED");
         Long isAuthEnabled = (Long)prop.get("ENABLE_MOBILE_AUTH");
         Long isMSAuthEnabled = (Long)prop.get("MS_AUTH");
         Long isZohoOneAuthEnabled = (Long)prop.get("ZOHO_ONE_AUTH");
         Long isYKAuthEnabled = (Long)prop.get("YK_AUTH");
         Long isCustomTOTPAuthEnabled = (Long)prop.get("CUSTOM_TOTP_AUTH");
         Long isDuoEnabled = (Long)prop.get("DUO_WEB");
         Long isPushEnabled = (Long)prop.get("PUSH_NOTIFICATION_AUTH");
         Long isFingerPrintEnabled = (Long)prop.get("FINGER_PRINT_AUTH");
         Long isQRCodeEnabled = (Long)prop.get("QR_CODE_AUTH");
         Long isTOTPEnabled = (Long)prop.get("TOTP_AUTH");
         Long isFIDOAuthEnabled = (Long)prop.get("FIDO_AUTH");
         String isDuo = request.getParameter("isDuo");
         String domainName = (String)prop.get("DOMAIN_NAME");
         String logonName = (String)prop.get("LOGIN_NAME");
         policyId = (Long)prop.get("POLICY_ID");
         ArrayList mandatoryIds = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request);
         JSONObject jsonObj = APCModuleHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
         Long enSecMail = new Long((String)jsonObj.get("ENABLE_SEC_MAIL"));
         Long enSecMobile = new Long((String)jsonObj.get("ENABLE_SEC_MOBILE"));
         Hashtable hash = null;
         String errorStatus = null;
         JSONObject requestObject = new JSONObject();
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         EnrollmentToken enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, requestObject);
         Boolean isModuleEnabled = MFAUtil.isModuleEnabled(policyId, BlockingModule.ENROLLMENT.getBitValue());
         session.setAttribute("IS_MODULE_BLOCKING_ENABLED", isModuleEnabled);
         session.setAttribute("BLOCKING_MODULE_TYPE", BlockingModule.ENROLLMENT.getBitValue());
         String accessMode = ReportUtil.getSSPAccessMode(request);
         requestObject.put(!accessMode.equalsIgnoreCase("WebPage") && !accessMode.equalsIgnoreCase("MApp") ? "IS_NATIVE_APP" : "IS_MOBILE", true);
         if (isDuoEnabled.equals(1L)) {
            if (isDuo != null && "true".equalsIgnoreCase(isDuo)) {
               String authUser = "";
               String webSDK4Status = "";
               JSONObject serverSettings = DUOAuthenticator.getServerProps(policyId);
               Integer duoWebSDKVersion = serverSettings.optInt("WEB_SDK_VERSION", 2);
               String ikey = serverSettings.optString("I_KEY", null);
               String skey = serverSettings.optString("S_KEY", null);
               String userName = serverSettings.optString("USER_NAME", null);
               String apiHostName = serverSettings.optString("API_HOST_NAME", null);
               if (MobileUtil.isNativeApp(request) && duoWebSDKVersion == 4) {
                  DUOAuthenticator.setDuoV4MobileCallbackParams(requestObject, session);
               }

               request.setAttribute("SOURCE", "adssp.admin.policies.identity_verify.authenticator_duo");

               try {
                  if (DUOAuthenticator.hasDuoV4Response(session) && duoWebSDKVersion == 4) {
                     JSONObject result = new JSONObject();
                     String duoUserName = DUOAuthenticator.getUserName(userName, domainName, logonName);
                     DUOAuthenticator.verifyDuoV4Response(session, ikey, skey, apiHostName, duoUserName, result, "ENROLLMENT");
                     if (result.optString("STATUS").equalsIgnoreCase("failure")) {
                        throw new ADSSPException(result.optString("MESSAGE"));
                     }

                     webSDK4Status = result.optString("STATUS");
                  } else {
                     String akey = ((JSONObject)session.getAttribute("MFA_AUTH_STATUS"))
                        .getJSONObject("DuoWebAuthenticator")
                        .getJSONObject("MODES")
                        .getJSONObject("DUOWEB")
                        .getJSONObject("PARAMS")
                        .getJSONObject("A_KEY")
                        .optString("PARAM_VALUE", null);
                     authUser = DuoWebAuthenticator.verifyDuoResponse(request, ikey, skey, akey);
                  }

                  request.setAttribute("DUO_WEB", isDuoEnabled);
               } catch (Exception var69) {
                  jObject.put("SOURCE", "DUO");
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.DUO_VERIFICATION_ID, 3, var69.getMessage()
                  );
                  this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.DUO_VERIFICATION_ID, isReg);
                  if (var69 instanceof ADSSPException) {
                     throw var69;
                  }

                  throw new Exception(var69.getMessage());
               }

               if (authUser != null && authUser != "" || !StringUtil.isEmpty(webSDK4Status)) {
                  isEnrolled = true;
                  enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.DUO_VERIFICATION_ID);
                  EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.DUO_VERIFICATION_ID);
                  EnrollmentHandler.setEnrolledforDuo(loginId, true);
                  if (mandatoryIds.contains(IdentityVerifyHandler.DUO_VERIFICATION_ID)) {
                     mandatoryIds.remove(IdentityVerifyHandler.DUO_VERIFICATION_ID);
                  }

                  MFAAudit.addMFAEnrollmentLog(
                     requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.DUO_VERIFICATION_ID, 1, "adssp.common.text.success"
                  );
               }
            } else {
               jObject.put("LOGIN_ID", loginId);
               jObject.put("DUO_ENROLLED", enrollmentToken.isEnrolled(MFAConfigurationHandler.DUO_VERIFICATION_ID));
               TFAHandler.setPropsinRequest(request, policyId, "DuoWebAuthenticator", "DUOWEB", jObject);
               request.setAttribute("LOGIN_NAME", logonName);
               request.setAttribute("DOMAIN_NAME", domainName);
            }
         }

         if (isSQAEnabled.equals(1L)
            && (
               request.getParameter("SAVE") != null
                     && (
                        !StrUtil.isEmpty(request.getParameter("preAns"))
                           || !StrUtil.isEmpty(request.getParameter("manAns"))
                           || !StrUtil.isEmpty(request.getParameter("userAns"))
                     )
                  || request.getParameter("SAVE_SQA") != null
            )) {
            if (MobileUtil.isNativeApp(request)) {
               hash = QARegister.validateMobileRequest(request, policyId);
            } else {
               hash = QARegister.validate(request, policyId);
            }

            errorStatus = (String)hash.get("errorStatus");
            request.setAttribute("SOURCE", "adssp.reports.enrolled_rep.sqa");
            if (errorStatus.equalsIgnoreCase("error")) {
               request.setAttribute("messageType", "error");
               jObject.put("MESSAGE_TYPE", "error");
               jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SOURCE", "SQA");
               request.setAttribute("statusMessage", (String)hash.get("errorMessage"));
               request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
               type = "ERROR";
               loadValues = true;
               MFAAudit.addMFAEnrollmentLog(
                  requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.SQA_VERIFICATION_ID, 3, (String)hash.get("errorMessage")
               );
               this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.SQA_VERIFICATION_ID, isReg);
            } else {
               if (MobileUtil.isNativeApp(request)) {
                  QARegister.registerMobileAppRequest(request, loginId, policyId);
               } else {
                  QARegister.register(request, loginId, policyId);
               }

               EnrollmentHandler.register(loginId, MFAConfigurationHandler.SQA_VERIFICATION_ID, System.currentTimeMillis());
               enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.SQA_VERIFICATION_ID);
               request.setAttribute("SQA_ENABLED", isSQAEnabled);
               isEnrolled = true;
               EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.SQA_VERIFICATION_ID);
               if (mandatoryIds.contains(IdentityVerifyHandler.SQA_VERIFICATION_ID)) {
                  mandatoryIds.remove(IdentityVerifyHandler.SQA_VERIFICATION_ID);
               }

               MFAAudit.addMFAEnrollmentLog(
                  requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.SQA_VERIFICATION_ID, 1, "adssp.common.text.success"
               );
            }
         }

         boolean isMail = request.getParameter("otherMailAddress") != null && request.getParameter("otherMailAddress") != "";
         boolean isMob = request.getParameter("otherMobile") != null && request.getParameter("otherMobile") != "";
         if (isVCEnabled.equals(1L) && (request.getParameter("SAVE") != null && (isMail || isMob) || request.getParameter("SAVE_VC") != null)) {
            hash = VCRegister.validate(request, policyId, loginId, enSecMail, enSecMobile);
            errorStatus = (String)hash.get("errorStatus");
            if (isMail) {
               request.setAttribute("SOURCE", "adssp.reports.common.text_verification_code_mail");
            } else {
               request.setAttribute("SOURCE", "adssp.reports.common.text_verification_code_mobile");
            }

            Long authId = request.getAttribute("SOURCE").equals("adssp.reports.common.text_verification_code_mobile")
               ? MFAConfigurationHandler.SMS_VERIFICATION_ID
               : MFAConfigurationHandler.MAIL_VERIFICATION_ID;
            if (errorStatus.equalsIgnoreCase("error")) {
               isVCSuccess = false;
               request.setAttribute("messageType", "error");
               request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
               jObject.put("MESSAGE_TYPE", "error");
               jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SOURCE", "VC");
               request.setAttribute("statusMessage", rb.getString((String)hash.get("errorMessage")));
               type = "ERROR";
               loadValues = true;
               authId = hash.containsKey("AUTH_ID") ? (Long)hash.get("AUTH_ID") : authId;
               MFAAudit.addMFAEnrollmentLog(requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", authId, 3, (String)hash.get("errorMessage"));
               this.authFailureNotification(requestObject, session, enrollmentToken, authId, isReg);
            } else if (request.getParameter("hasPrimaryMobile") == null
               || request.getParameter("hasPrimaryMail") == null
               || enSecMail == 1L
               || enSecMobile == 1L) {
               VCRegister.register(request, loginId, policyId, domainName, logonName);
               isEnrolled = true;
               if (mandatoryIds.contains(IdentityVerifyHandler.CODE_VERIFICATION_ID)) {
                  mandatoryIds.remove(IdentityVerifyHandler.CODE_VERIFICATION_ID);
               }

               if (hash.containsKey("ADDED_MOB_NO") && (Integer)hash.get("ADDED_MOB_NO") != 0) {
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.SMS_VERIFICATION_ID, 1, "adssp.common.text.success"
                  );
               }

               if (hash.containsKey("ADDED_MAIL_IDS") && (Integer)hash.get("ADDED_MAIL_IDS") != 0) {
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.MAIL_VERIFICATION_ID, 1, "adssp.common.text.success"
                  );
               }

               if (hash.containsKey("REMOVED_MOB_NO") && (Integer)hash.get("REMOVED_MOB_NO") != 0) {
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_DISENROLLMENT",
                     "DisEnroll",
                     MFAConfigurationHandler.SMS_VERIFICATION_ID,
                     1,
                     "adssp.common.text.success"
                  );
               }

               if (hash.containsKey("REMOVED_MAIL_IDS") && (Integer)hash.get("REMOVED_MAIL_IDS") != 0) {
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_DISENROLLMENT",
                     "DisEnroll",
                     MFAConfigurationHandler.MAIL_VERIFICATION_ID,
                     1,
                     "adssp.common.text.success"
                  );
               }
            }
         }

         if (isAuthEnabled.equals(1L)
            && (
               request.getParameter("SAVE") != null && request.getParameter("AUTH_CODE") != null && request.getParameter("AUTH_CODE") != ""
                  || request.getParameter("SAVE_AUTH") != null
            )) {
            isAuthSuccess = false;
            JSONObject configDetails = new JSONObject();
            configDetails.put("LOGIN_ID", loginId);
            configDetails.put("FACTOR_CONFIG_ID", MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
            configDetails.put(
               "CONFIG_DETAILS", TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID, new Boolean[0])
            );
            hash = MobileAuthRegister.validateTOTP(request.getParameter("AUTH_CODE"), (String)session.getAttribute("SECRET_KEY"), configDetails);
            errorStatus = (String)hash.get("errorStatus");
            request.setAttribute("SOURCE", "adssp.reports.common.text_google_auth");
            if (errorStatus.equalsIgnoreCase("error")) {
               request.setAttribute("messageType", "error");
               request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
               request.setAttribute("statusMessage", rb.getString((String)hash.get("errorMessage")));
               jObject.put("MESSAGE_TYPE", "error");
               jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SOURCE", "AUTH");
               requestObject.put("AUTH_ID", MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
               type = "ERROR";
               loadValues = true;
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
                  isModuleEnabled ? 2 : 6,
                  (String)hash.get("errorMessage")
               );
               this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID, isReg);
            } else {
               TOTPUtil.addEnrollment(
                  loginId, (String)session.getAttribute("SECRET_KEY"), "SSPMobileAuthenticator", MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID
               );
               request.setAttribute("ENABLE_MOBILE_AUTH", isAuthEnabled);
               isEnrolled = true;
               EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
               EnrollmentHandler.register(loginId, MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID, System.currentTimeMillis());
               enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID);
               isAuthSuccess = true;
               if (mandatoryIds.contains(IdentityVerifyHandler.AUTHENTICATOR_VERIFICATION_ID)) {
                  mandatoryIds.remove(IdentityVerifyHandler.AUTHENTICATOR_VERIFICATION_ID);
               }

               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
                  1,
                  "adssp.common.text.success"
               );
            }

            if (isModuleEnabled) {
               this.handleEnrollmentFailure(loginId, policyId, hash, request, requestObject, jObject);
            }
         }

         if (isMSAuthEnabled.equals(1L)
            && (
               request.getParameter("SAVE") != null && request.getParameter("MS_AUTH_CODE") != null && request.getParameter("MS_AUTH_CODE") != ""
                  || request.getParameter("SAVE_MS_AUTH") != null
            )) {
            isMSAuthSuccess = false;
            JSONObject configDetailsx = new JSONObject();
            configDetailsx.put("LOGIN_ID", loginId);
            configDetailsx.put("FACTOR_CONFIG_ID", MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
            configDetailsx.put("CONFIG_DETAILS", TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, new Boolean[0]));
            hash = MobileAuthRegister.validateTOTP(request.getParameter("MS_AUTH_CODE"), (String)session.getAttribute("MS_AUTH_SECRET_KEY"), configDetailsx);
            errorStatus = (String)hash.get("errorStatus");
            request.setAttribute("SOURCE", "adssp.reports.common.text_ms_auth");
            if (errorStatus.equalsIgnoreCase("error")) {
               request.setAttribute("messageType", "error");
               request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
               request.setAttribute("statusMessage", rb.getString((String)hash.get("errorMessage")));
               jObject.put("MESSAGE_TYPE", "error");
               jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SOURCE", "MS_AUTH");
               type = "ERROR";
               requestObject.put("AUTH_ID", MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
               loadValues = true;
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
                  isModuleEnabled ? 2 : 6,
                  (String)hash.get("errorMessage")
               );
               this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, isReg);
            } else {
               TOTPUtil.addEnrollment(
                  loginId, (String)session.getAttribute("MS_AUTH_SECRET_KEY"), "SSPMicrosoftAuthenticator", MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID
               );
               EnrollmentHandler.register(loginId, MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, System.currentTimeMillis());
               request.setAttribute("MS_AUTH", isMSAuthEnabled);
               isEnrolled = true;
               EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
               enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID);
               isMSAuthSuccess = true;
               if (mandatoryIds.contains(IdentityVerifyHandler.MS_AUTH_VERIFICATION_ID)) {
                  mandatoryIds.remove(IdentityVerifyHandler.MS_AUTH_VERIFICATION_ID);
               }

               MFAAudit.addMFAEnrollmentLog(
                  requestObject, enrollmentToken, "SELF_ENROLLMENT", "Enroll", MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, 1, "adssp.common.text.success"
               );
            }

            if (isModuleEnabled) {
               this.handleEnrollmentFailure(loginId, policyId, hash, request, requestObject, jObject);
            }
         }

         if (isZohoOneAuthEnabled.equals(1L)
            && (
               request.getParameter("SAVE") != null && request.getParameter("ZOHO_ONE_AUTH_CODE") != null && request.getParameter("ZOHO_ONE_AUTH_CODE") != ""
                  || request.getParameter("SAVE_ZOHO_ONE_AUTH") != null
            )) {
            isZohoOneAuthSuccess = false;
            JSONObject configDetailsxx = new JSONObject();
            configDetailsxx.put("LOGIN_ID", loginId);
            configDetailsxx.put("FACTOR_CONFIG_ID", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
            configDetailsxx.put(
               "CONFIG_DETAILS", TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, new Boolean[0])
            );
            hash = MobileAuthRegister.validateTOTP(
               request.getParameter("ZOHO_ONE_AUTH_CODE"), (String)session.getAttribute("ZOHO_ONE_AUTH_SECRET_KEY"), configDetailsxx
            );
            errorStatus = (String)hash.get("errorStatus");
            request.setAttribute("SOURCE", "adssp.reports.common.text_zoho_one_auth");
            if (errorStatus.equalsIgnoreCase("error")) {
               request.setAttribute("messageType", "error");
               request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
               request.setAttribute("statusMessage", rb.getString((String)hash.get("errorMessage")));
               jObject.put("MESSAGE_TYPE", "error");
               jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SOURCE", "ZOHO_ONE_AUTH");
               requestObject.put("AUTH_ID", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
               type = "ERROR";
               loadValues = true;
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                  isModuleEnabled ? 2 : 6,
                  (String)hash.get("errorMessage")
               );
               this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, isReg);
            } else {
               TOTPUtil.addEnrollment(
                  loginId,
                  (String)session.getAttribute("ZOHO_ONE_AUTH_SECRET_KEY"),
                  "SSPZohoOneAuthenticator",
                  MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID
               );
               EnrollmentHandler.register(loginId, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, System.currentTimeMillis());
               request.setAttribute("ZOHO_ONE_AUTH", isZohoOneAuthEnabled);
               isEnrolled = true;
               EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
               enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
               isZohoOneAuthSuccess = true;
               if (mandatoryIds.contains(IdentityVerifyHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
                  mandatoryIds.remove(IdentityVerifyHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
               }

               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                  1,
                  "adssp.common.text.success"
               );
            }

            if (isModuleEnabled) {
               this.handleEnrollmentFailure(loginId, policyId, hash, request, requestObject, jObject);
            }
         }

         if (isYKAuthEnabled.equals(1L)
            && (
               request.getParameter("SAVE") != null && request.getParameter("YK_AUTH_CODE") != null && request.getParameter("YK_AUTH_CODE") != ""
                  || request.getParameter("SAVE_YK_AUTH") != null
            )) {
            isYKAuthSuccess = false;
            hash = YubikeyAuthRegister.validate(request);
            errorStatus = (String)hash.get("errorStatus");
            request.setAttribute("SOURCE", "adssp.enrollment.yubikey_auth.heading");
            if (errorStatus.equalsIgnoreCase("error")) {
               request.setAttribute("messageType", "error");
               request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
               request.setAttribute("statusMessage", (String)hash.get("errorMessage"));
               jObject.put("MESSAGE_TYPE", "error");
               jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SOURCE", "YK_AUTH");
               type = "ERROR";
               loadValues = true;
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
                  "adssp.domain_user.enrollment.yk_auth.server_unreachable".equalsIgnoreCase(hash.get("errorMessage").toString()) ? 3 : 6,
                  (String)hash.get("errorMessage")
               );
               this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, isReg);
            } else if (!new YubiKeyAuthenticator().register(loginId, (String)hash.get("YUBIKEY_DEVICE_ID"))) {
               request.setAttribute("messageType", "error");
               request.setAttribute("message", rb.getString("adssp.domain_user.enrollment.ykauth.device_already_inuse"));
               request.setAttribute("statusMessage", "adssp.domain_user.enrollment.ykauth.device_already_inuse");
               jObject.put("MESSAGE_TYPE", "error");
               jObject.put("MESSAGE", rb.getString("adssp.domain_user.enrollment.ykauth.device_already_inuse"));
               jObject.put("SOURCE", "YK_AUTH");
               type = "ERROR";
               loadValues = true;
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
                  6,
                  (String)hash.get("errorMessage")
               );
            } else {
               isYKAuthSuccess = true;
               request.setAttribute("YK_AUTH", isYKAuthEnabled);
               isEnrolled = true;
               EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID);
               enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID);
               if (mandatoryIds.contains(IdentityVerifyHandler.YUBIKEY_AUTH_VERIFICATION_ID)) {
                  mandatoryIds.remove(IdentityVerifyHandler.YUBIKEY_AUTH_VERIFICATION_ID);
               }

               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
                  1,
                  "adssp.common.text.success"
               );
            }
         }

         if (isCustomTOTPAuthEnabled.equals(1L)
            && (
               request.getParameter("SAVE") != null
                     && request.getParameter("CUSTOM_TOTP_AUTH_CODE") != null
                     && request.getParameter("CUSTOM_TOTP_AUTH_CODE") != ""
                  || request.getParameter("SAVE_CUSTOM_TOTP_AUTH") != null
            )) {
            isCustomTOTPAuthSuccess = false;
            JSONObject configDetailsxxx = new JSONObject();
            configDetailsxxx.put("LOGIN_ID", loginId);
            configDetailsxxx.put("FACTOR_CONFIG_ID", MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
            configDetailsxxx.put(
               "CONFIG_DETAILS", TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0])
            );
            hash = MobileAuthRegister.validateTOTP(
               request.getParameter("CUSTOM_TOTP_AUTH_CODE"), (String)session.getAttribute("CUSTOM_TOTP_AUTH_SECRET_KEY"), configDetailsxxx
            );
            errorStatus = (String)hash.get("errorStatus");
            request.setAttribute("SOURCE", "adssp.reports.common.text_custom_totp_auth");
            String authName = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0])
               .optString("AUTHENTICATOR_NAME", null);
            if ("error".equalsIgnoreCase(errorStatus)) {
               request.setAttribute("messageType", "error");
               request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
               request.setAttribute("statusMessage", rb.getString((String)hash.get("errorMessage")));
               jObject.put("MESSAGE_TYPE", "error");
               jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SOURCE", "CUSTOM_TOTP_AUTH");
               requestObject.put("AUTH_ID", MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
               type = "ERROR";
               loadValues = true;
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                  authName,
                  isModuleEnabled ? 2 : 6,
                  (String)hash.get("errorMessage")
               );
               this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, isReg);
            } else {
               CustomTOTPAuthenticator.addEnrollment(
                  loginId,
                  (String)session.getAttribute("CUSTOM_TOTP_AUTH_SECRET_KEY"),
                  "SSPCustomTOTPEnrollment",
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, policyId),
                  null
               );
               EnrollmentHandler.register(loginId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, System.currentTimeMillis());
               request.setAttribute("CUSTOM_TOTP_AUTH", isCustomTOTPAuthEnabled);
               isEnrolled = true;
               EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
               enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
               isCustomTOTPAuthSuccess = true;
               if (mandatoryIds.contains(IdentityVerifyHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
                  mandatoryIds.remove(IdentityVerifyHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
               }

               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                  authName,
                  1,
                  "adssp.common.text.success"
               );
            }

            if (isModuleEnabled) {
               this.handleEnrollmentFailure(loginId, policyId, hash, request, requestObject, jObject);
            }
         }

         if (isFIDOAuthEnabled.equals(1L)
            && (
               request.getParameter("FIDO_DISENROLLMENT") != null && request.getParameter("CREDENTIAL_ID") != null
                  || request.getParameter("FIDO_ENROLLMENT_RESPONSE") != null && request.getParameter("FIDO_ENROLLMENT_RESPONSE") != ""
                  || request.getParameter("CREDENTIAL_NAME") != null && request.getParameter("CREDENTIAL_NAME") != ""
            )) {
            if (request.getParameter("FIDO_UPDATE") != null && request.getParameter("FIDO_UPDATE") != "") {
               hash = FIDORegister.updateCredential(enrollmentToken, request);
               errorStatus = (String)hash.get("errorStatus");
               request.setAttribute("SOURCE", "adssp.enrollment.fido_auth.heading");
               if ("error".equalsIgnoreCase(errorStatus)) {
                  isFIDOAuthSuccess = false;
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_ENROLLMENT",
                     "Enroll",
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                     0,
                     StringUtil.isEmpty((String)hash.get("errorMessage")) ? "adssp.common.text.failure" : hash.get("errorMessage").toString()
                  );
                  this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, isReg);
               } else {
                  type = "SUCCESS";
                  jObject.put("CREDENTIAL_ID", request.getParameter("CREDENTIAL_ID"));
                  jObject.put("CREDENTIAL_NAME", request.getParameter("CREDENTIAL_NAME"));
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_ENROLLMENT",
                     "Enroll",
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                     1,
                     "adssp.common.text.success"
                  );
               }

               request.setAttribute("messageType", errorStatus);
               request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
               request.setAttribute("statusMessage", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SOURCE", "FIDO_AUTH");
               jObject.put("MESSAGE_TYPE", errorStatus);
               jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SEND_RESPONSE_AS_JSON", true);
            } else if (request.getParameter("FIDO_ENROLLMENT_RESPONSE") != null && request.getParameter("FIDO_ENROLLMENT_RESPONSE") != "") {
               hash = FIDORegister.validateEnrollmentResponse(loginId, request);
               errorStatus = (String)hash.get("errorStatus");
               request.setAttribute("SOURCE", "adssp.enrollment.fido_auth.heading");
               if ("error".equalsIgnoreCase(errorStatus)) {
                  isFIDOAuthSuccess = false;
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_ENROLLMENT",
                     "Enroll",
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                     0,
                     StringUtil.isEmpty((String)hash.get("errorMessage")) ? "adssp.common.text.failure" : hash.get("errorMessage").toString()
                  );
                  this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, isReg);
               } else {
                  jObject.put("DO_NOT_SET_STATUS_DATA", true);
                  type = "SUCCESS";
               }

               request.setAttribute("messageType", errorStatus);
               request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
               request.setAttribute("statusMessage", rb.getString((String)hash.get("errorMessage")));
               jObject.put("SOURCE", "FIDO_AUTH");
               jObject.put("MESSAGE_TYPE", errorStatus);
               jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
               jObject.put("FIDO_CREDENTIAL_TYPE", (Integer)hash.get("FIDO_CREDENTIAL_TYPE"));
               jObject.put("SEND_RESPONSE_AS_JSON", true);
               sendResponseAsJSON = true;
            } else if (request.getParameter("CREDENTIAL_NAME") != null && request.getParameter("CREDENTIAL_NAME") != "") {
               hash = FIDORegister.saveCredentialName(enrollmentToken, request);
               errorStatus = (String)hash.get("errorStatus");
               request.setAttribute("SOURCE", "adssp.enrollment.fido_auth.heading");
               if ("error".equalsIgnoreCase(errorStatus)) {
                  request.setAttribute("IS_FIDO_CREDENTIAL_NAME_ERROR", "true");
                  jObject.put("IS_FIDO_CREDENTIAL_NAME_ERROR", true);
                  jObject.put("FIDO_TYPE_ON_ERROR", session.getAttribute("FIDO_TYPE"));
                  isFIDOAuthSuccess = false;
                  type = "ERROR";
                  loadValues = true;
                  request.setAttribute("messageType", "error");
                  request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
                  request.setAttribute("statusMessage", rb.getString((String)hash.get("errorMessage")));
                  jObject.put("MESSAGE_TYPE", errorStatus);
                  jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
                  jObject.put("SOURCE", "FIDO_AUTH");
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_ENROLLMENT",
                     "Enroll",
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                     0,
                     StringUtil.isEmpty((String)hash.get("errorMessage")) ? "adssp.common.text.failure" : hash.get("errorMessage").toString()
                  );
                  this.authFailureNotification(requestObject, session, enrollmentToken, MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, isReg);
               } else {
                  request.setAttribute("FIDO_AUTH", isFIDOAuthEnabled);
                  isEnrolled = true;
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_ENROLLMENT",
                     "Enroll",
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                     1,
                     "adssp.common.text.success"
                  );
                  EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID);
                  enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID);
                  if (mandatoryIds.contains(IdentityVerifyHandler.FIDO_AUTH_VERIFICATION_ID)) {
                     mandatoryIds.remove(IdentityVerifyHandler.FIDO_AUTH_VERIFICATION_ID);
                  }
               }
            } else if (request.getParameter("FIDO_DISENROLLMENT") != null && request.getParameter("FIDO_DISENROLLMENT") != "") {
               hash = FIDORegister.disEnrollCredential(enrollmentToken, request);
               errorStatus = (String)hash.get("errorStatus");
               request.setAttribute("SOURCE", "adssp.enrollment.fido_auth.heading");
               if ("error".equalsIgnoreCase(errorStatus)) {
                  isFIDOAuthSuccess = false;
                  type = "ERROR";
                  loadValues = true;
                  request.setAttribute("messageType", "error");
                  request.setAttribute("message", rb.getString((String)hash.get("errorMessage")));
                  request.setAttribute("statusMessage", rb.getString((String)hash.get("errorMessage")));
                  jObject.put("MESSAGE_TYPE", errorStatus);
                  jObject.put("MESSAGE", rb.getString((String)hash.get("errorMessage")));
                  jObject.put("SOURCE", "FIDO_AUTH");
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_DISENROLLMENT",
                     "DisEnroll",
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                     3,
                     StringUtil.isEmpty((String)hash.get("errorMessage")) ? "adssp.common.text.failure" : (String)hash.get("errorMessage")
                  );
               } else {
                  request.setAttribute("FIDO_AUTH", isFIDOAuthEnabled);
                  type = "SUCCESS";
                  isDisenrolled = true;
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_DISENROLLMENT",
                     "DisEnroll",
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                     1,
                     "adssp.common.text.success"
                  );
               }
            }
         }

         if (request.getParameter("MOBILE_ONE_AUTH") != null) {
            boolean isOneAuthValidationFailed = false;
            if (MobileUtil.isNativeApp(request)) {
               MobileOneAuthHandler.validateAndSetOneAuthTokenDetails(request);
               if (!com.manageengine.adssp.server.mobile.MobileUtil.isOneAuthTokenHashSupportedNativeApp(request)
                  && !ADSSPPersUtil.getSymParamInBool("IGNORE_ONE_AUTH_TOKEN_HASHING")) {
                  request.setAttribute("messageType", "error");
                  request.setAttribute("message", rb.getString("adssp.login.mobile.update_app_exception"));
                  request.setAttribute("statusMessage", rb.getString("adssp.login.mobile.update_app_exception"));
                  jObject.put("MESSAGE_TYPE", "error");
                  jObject.put("MESSAGE", rb.getString("adssp.login.mobile.update_app_exception"));
                  jObject.put("SOURCE", "MOBILE_ONE_AUTH");
                  type = "ERROR";
                  loadValues = true;
                  isOneAuthValidationFailed = true;
               } else if (com.manageengine.adssp.server.mobile.MobileUtil.isOneAuthTokenHashSupportedNativeApp(request)
                  && request.getAttribute("MAPP_ONE_AUTH_HASH_VALIDATION_RESULT") != null) {
                  String mappOneAuthHashValidationResult = (String)request.getAttribute("MAPP_ONE_AUTH_HASH_VALIDATION_RESULT");
                  if (mappOneAuthHashValidationResult.equals("HASH_MISMATCH")) {
                     request.setAttribute("messageType", "error");
                     request.setAttribute("message", rb.getString("adssp.common.text.enrollment_time_sync_error"));
                     request.setAttribute("statusMessage", rb.getString("adssp.common.text.enrollment_time_sync_error"));
                     jObject.put("MESSAGE_TYPE", "error");
                     jObject.put("MESSAGE", rb.getString("adssp.common.text.enrollment_time_sync_error"));
                     jObject.put("SOURCE", "MOBILE_ONE_AUTH");
                     type = "ERROR";
                     loadValues = true;
                     isOneAuthValidationFailed = true;
                  }
               }
            }

            String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
            if (MobileUtil.checkMobileAuthEnrollmentAllowed(loginId, oneAuthUniqueToken) && !isOneAuthValidationFailed) {
               ArrayList disEnrollment = new ArrayList();
               EnrollmentHandler.registerMobileOneAuth(request, loginId);
               if (isPushEnabled.equals(1L) && request.getParameter("PUSH_NOTIFICATION_AUTH") != null) {
                  if (request.getParameter("PUSH_NOTIFICATION_AUTH").equals("1")) {
                     request.setAttribute("SOURCE", "adssp.enrollment.push_notification_auth.heading");
                     boolean isPushNotificationEnrollmentSuccess = enrollAppForPushNotification(request);
                     if (isPushNotificationEnrollmentSuccess) {
                        request.setAttribute("PUSH_NOTIFICATION_AUTH", isPushEnabled);
                        isEnrolled = true;
                        EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.PN_VERIFICATION_ID);
                        enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.PN_VERIFICATION_ID);
                        if (mandatoryIds.contains(IdentityVerifyHandler.PN_VERIFICATION_ID)) {
                           mandatoryIds.remove(IdentityVerifyHandler.PN_VERIFICATION_ID);
                        }

                        MFAAudit.addMFAEnrollmentLog(
                           requestObject,
                           enrollmentToken,
                           "SELF_ENROLLMENT",
                           "Enroll",
                           MFAConfigurationHandler.PN_VERIFICATION_ID,
                           1,
                           "adssp.common.text.success"
                        );
                     } else {
                        jObject.put("PUSH_ENROLLMENT_SUCCESS", "false");
                        jObject.put("LOAD", "N/A");
                        jObject.put("eSTATUS", "adssp.mobile.push_common.alert.push_fail_mismatched_version");
                     }
                  } else {
                     disEnrollment.add("PUSH_NOTIFICATION_AUTH");
                  }
               }

               if (isFingerPrintEnabled.equals(1L) && request.getParameter("FINGER_PRINT_AUTH") != null) {
                  if (request.getParameter("FINGER_PRINT_AUTH").equals("1")) {
                     request.setAttribute("SOURCE", "adssp.enrollment.finger_print_auth.heading");
                     request.setAttribute("FINGER_PRINT_AUTH", isFingerPrintEnabled);
                     isEnrolled = true;
                     EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID);
                     enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID);
                     if (mandatoryIds.contains(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID)) {
                        mandatoryIds.remove(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID);
                     }

                     MFAAudit.addMFAEnrollmentLog(
                        requestObject,
                        enrollmentToken,
                        "SELF_ENROLLMENT",
                        "Enroll",
                        MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID,
                        1,
                        "adssp.common.text.success"
                     );
                  } else {
                     disEnrollment.add("FINGER_PRINT_AUTH");
                  }
               }

               if (isQRCodeEnabled.equals(1L) && request.getParameter("QR_CODE_AUTH") != null) {
                  if (request.getParameter("QR_CODE_AUTH").equals("1")) {
                     request.setAttribute("SOURCE", "adssp.enrollment.qr_code_auth.heading");
                     request.setAttribute("QR_CODE_AUTH", isQRCodeEnabled);
                     isEnrolled = true;
                     EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.QR_CODE_VERIFICATION_ID);
                     enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.QR_CODE_VERIFICATION_ID);
                     if (mandatoryIds.contains(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID)) {
                        mandatoryIds.remove(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID);
                     }

                     MFAAudit.addMFAEnrollmentLog(
                        requestObject,
                        enrollmentToken,
                        "SELF_ENROLLMENT",
                        "Enroll",
                        MFAConfigurationHandler.QR_CODE_VERIFICATION_ID,
                        1,
                        "adssp.common.text.success"
                     );
                  } else {
                     disEnrollment.add("QR_CODE_AUTH");
                  }
               }

               if (isTOTPEnabled.equals(1L) && request.getParameter("TOTP_AUTH") != null) {
                  if (request.getParameter("TOTP_AUTH").equals("1")) {
                     request.setAttribute("SOURCE", "adssp.enrollment.totp_auth.heading");
                     request.setAttribute("TOTP_AUTH", isTOTPEnabled);
                     isEnrolled = true;
                     EnrollmentHandler.setAuthList(session, MFAConfigurationHandler.TOTP_VERIFICATION_ID);
                     enrollmentToken.addEnrolledAuths(MFAConfigurationHandler.TOTP_VERIFICATION_ID);
                     if (mandatoryIds.contains(IdentityVerifyHandler.TOTP_VERIFICATION_ID)) {
                        mandatoryIds.remove(IdentityVerifyHandler.TOTP_VERIFICATION_ID);
                     }

                     MFAAudit.addMFAEnrollmentLog(
                        requestObject,
                        enrollmentToken,
                        "SELF_ENROLLMENT",
                        "Enroll",
                        MFAConfigurationHandler.TOTP_VERIFICATION_ID,
                        1,
                        "adssp.common.text.success"
                     );
                  } else {
                     disEnrollment.add("TOTP_AUTH");
                  }
               }

               MobileOneAuthHandler.disenrollMobileOneAuth(disEnrollment, loginId);
               if (disEnrollment.size() > 0) {
                  for (Object mobAuthName : disEnrollment) {
                     Long mobAuthId = 0L;
                     if (mobAuthName.equals("PUSH_NOTIFICATION_AUTH")) {
                        mobAuthId = MFAConfigurationHandler.PN_VERIFICATION_ID;
                     } else if (mobAuthName.equals("TOTP_AUTH")) {
                        mobAuthId = MFAConfigurationHandler.TOTP_VERIFICATION_ID;
                     } else if (mobAuthName.equals("FINGER_PRINT_AUTH")) {
                        mobAuthId = MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID;
                     } else if (mobAuthName.equals("QR_CODE_AUTH")) {
                        mobAuthId = MFAConfigurationHandler.QR_CODE_VERIFICATION_ID;
                     }

                     MFAAudit.addMFAEnrollmentLog(requestObject, enrollmentToken, "SELF_DISENROLLMENT", "Enroll", mobAuthId, 1, "adssp.common.text.success");
                  }

                  isDisenrolled = true;
               }
            } else if (!isOneAuthValidationFailed) {
               request.setAttribute("messageType", "error");
               request.setAttribute("message", rb.getString("adssp.mfa.common.error.limit_mobile_enrollment"));
               request.setAttribute("statusMessage", rb.getString("adssp.mfa.common.error.limit_mobile_enrollment"));
               jObject.put("MESSAGE_TYPE", "error");
               jObject.put("MESSAGE", rb.getString("adssp.mfa.common.error.limit_mobile_enrollment"));
               jObject.put("SOURCE", "MOBILE_ONE_AUTH");
               type = "ERROR";
               loadValues = true;
            }
         }

         Boolean isMandatoryEnrolled = true;
         if (!mandatoryIds.isEmpty()) {
            for (int i = 0; i < mandatoryIds.size(); i++) {
               isMandatoryEnrolled = EnrollmentHandler.isRegistered(request, loginId, (Long)mandatoryIds.get(i), policyId, domainName, logonName)
                  ? isMandatoryEnrolled
                  : false;
            }
         }

         String idenSource = null;
         String sourceStr = (String)request.getAttribute("SOURCE");
         if (sourceStr != null) {
            idenSource = rb.getString(sourceStr);
            request.setAttribute("SOURCE", idenSource);
         }

         if ((!isAuthSuccess || !isMSAuthSuccess || !isZohoOneAuthSuccess || !isCustomTOTPAuthSuccess || !isYKAuthSuccess || !isVCSuccess || !isFIDOAuthSuccess)
            && idenSource != null) {
            try {
               String ipAddress = request.getHeader("X-FORWARDED-FOR");
               JSONObject jsonLog = AuditAPI.getInstance()
                  .setAuditProps(
                     logonName,
                     domainName,
                     System.currentTimeMillis(),
                     "adssp.admin.policies.policy_config.apc_enrollment",
                     ipAddress,
                     "",
                     accessMode,
                     (String)jObject.get("MESSAGE")
                  );
               jsonLog.put("ENROLLMENT_SOURCE", idenSource);
               logger.log(Level.INFO, "calling LogForwarderAPI : " + jsonLog.toString());
               LogForwarderAPI.getInstance().sendMessage(jsonLog);
            } catch (Exception var68) {
               logger.log(Level.INFO, "Exception while calling LogForwarderAPI" + var68);
            }
         }

         if (enrollmentToken.isEnrolled() && session.getAttribute("IS_TFA_SKIPPED_USER") != null) {
            session.removeAttribute("IS_TFA_SKIPPED_USER");
         }

         if (isEnrolled) {
            isDisenrolled = false;
            if (session.getAttribute("HIDE_ENROLLMENT_TAB") != null && (Boolean)session.getAttribute("HIDE_ENROLLMENT_TAB") && enrollmentToken.isEnrolled()) {
               Handler.addOrRemovePermission(request, PERMISSION.ENROLLMENT, false);
               Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
               JSONArray availableTabs = (JSONArray)aaaDetails.get("AVAILABLE_SS_TABS");
               ADSSPRoleHandler.removeFromAvailableTabs(TabCustomization.ENROLLMENT_TAB_ID, availableTabs);
            }
         }

         new JSONObject();
         if ((
               request.getParameter("SAVE") != null && isAuthSuccess
                  || request.getParameter("SAVE_AUTH") != null && isAuthSuccess
                  || request.getParameter("SAVE_YK_AUTH") != null && isYKAuthSuccess
                  || request.getParameter("SAVE_MS_AUTH") != null && isMSAuthSuccess
                  || request.getParameter("SAVE_ZOHO_ONE_AUTH") != null && isZohoOneAuthSuccess
                  || request.getParameter("SAVE_CUSTOM_TOTP_AUTH") != null && isCustomTOTPAuthSuccess
                  || request.getParameter("SAVE_VC") != null && isVCSuccess
                  || request.getParameter("SAVE_SQA") != null
                  || request.getParameter("SAVE_FIDO_AUTH") != null && isFIDOAuthSuccess && !sendResponseAsJSON
                  || isAuthSuccess && isMSAuthSuccess && isZohoOneAuthSuccess && isCustomTOTPAuthSuccess && isYKAuthSuccess && isVCSuccess
            )
            && !EnrollmentHandler.getForceEnrollStatus(loginId, request)
            && isMandatoryEnrolled
            && !isDisenrolled) {
            List<Long> authIds = (List<Long>)session.getAttribute("authList");
            if (authIds != null) {
               if (Boolean.parseBoolean(isReg)) {
                  EnrollmentHandler.sendEnrolledAcknowledgement(requestObject, policyId, domainName, logonName, "ENROLLMENT_MODIFICATION");
               } else {
                  EnrollmentHandler.sendEnrolledAcknowledgement(requestObject, policyId, domainName, logonName, "NEW_USER_ENROLLMENT");
               }
            }
         }

         if (!sendResponseAsJSON && !loadValues) {
            statusMsg = session.getAttribute("HIDE_ENROLLMENT_TAB") != null && session.getAttribute("HIDE_ENROLLMENT_TAB") && enrollmentToken.isEnrolled()
               ? rb.getString("adssp.domain_user.enrollment.hide_enrollment.success")
               : (!isReg.equals("true") ? "adssp.domain_user.enrollment.status_msg.success" : "adssp.domain_user.enrollment.status_msg.success_update");
            if (request.getParameter("SAVE_VC") != null
               && request.getParameter("hasPrimaryMobile") != null
               && request.getParameter("hasPrimaryMail") != null
               && enSecMail != 1L
               && enSecMobile != 1L) {
               statusMsg = "adssp.domain_user.enrollment.status_msg.no_modif";
            }

            String tempStatusMsg = statusMsg;
            type = "SUCCESS";
            forward = forceUpdate.equals("true") ? forward : (isDUAsTech ? "adminEnrollResult" : "Redirect");
            Boolean isNativeApp = MobileUtil.isNativeApp(request);
            Boolean isMFASupportedApp = MobileUtil.isMFASupportedApp(request);
            if (!EnrollmentHandler.getForceEnrollStatus(loginId, request) && isMandatoryEnrolled) {
               if (!"true".equalsIgnoreCase(isDuo)) {
                  EnrollmentHandler.setEnrolled(loginId, policyId);
               }

               isReg = "true";
               this.postEnrollAction(logonName, domainName, request);
            } else {
               String forceEnrollPopupTxt = rb.getString("adssp.domain_user.enrollment.status_msg.success_new_msg_3");
               Hashtable hashT = EnrollmentHandler.getEnrollmentMethodsStatus(loginId, request);
               ArrayList enrolledList = (ArrayList)hashT.get("ENROLLED");
               ArrayList yetToEnrollList = (ArrayList)hashT.get("YET_TO_ENROLL");
               if (!yetToEnrollList.isEmpty()) {
                  String enrMsg = "";
                  String notEnrMsg = "";
                  statusMsg = rb.getString("adssp.domain_user.enrollment.status_msg.success_new_msg");

                  for (int i = 0; i < enrolledList.size(); i++) {
                     if (i != 0) {
                        enrMsg = enrMsg + ", ";
                     }

                     enrMsg = enrMsg + rb.getString((String)enrolledList.get(i));
                  }

                  for (int j = 0; j < yetToEnrollList.size(); j++) {
                     if (j != 0) {
                        notEnrMsg = notEnrMsg + ", ";
                     }

                     notEnrMsg = notEnrMsg + rb.getString((String)yetToEnrollList.get(j));
                  }

                  statusMsg = MessageFormat.format(statusMsg, enrMsg, notEnrMsg);
                  forceEnrollPopupTxt = MessageFormat.format(forceEnrollPopupTxt, notEnrMsg);
                  request.setAttribute("forceEnrollStatMsg", forceEnrollPopupTxt);
               }
            }

            if (isNativeApp) {
               statusMsg = isMFASupportedApp ? statusMsg.replaceAll("<[^>]+>", " ") : tempStatusMsg;
            }

            request.setAttribute("statusMessage", statusMsg);
            if (forceUpdate.equals("true")) {
               loadValues = true;
               request.setAttribute("isSuccess", "true");
               jObject.put("MESSAGE_TYPE", "success");
            }
         } else {
            request.setAttribute("ALLOW_TO_UPDATE", "update");
         }
      } catch (ADSSPException var70) {
         if (var70.getMessage().equalsIgnoreCase("adssp.domain_user.enrollment.status_msg.failure_update_duov4")
            || var70.getMessage().equals("adssp.security.que.rp.ua.page.account.blocked")) {
            request.setAttribute("message", rb.getString(var70.getMessage()));
            request.setAttribute("statusMessage", rb.getString(var70.getMessage()));
            jObject.put("MESSAGE", rb.getString(var70.getMessage()));
         }

         throw var70;
      } catch (Exception var71) {
         forward = forward.contains("admin") ? "adminEnrollment" : "settings";
         loadValues = true;
         request.setAttribute("messageType", "error");
         request.setAttribute("message", rb.getString("adssp.domain_user.enrollment.status_msg.failure"));
         request.setAttribute("statusMessage", rb.getString("adssp.domain_user.enrollment.status_msg.failure"));
         logger.log(Level.INFO, "Exception while executing register : " + var71);
      }

      if (loadValues) {
         loadValues(request, policyId, loginId);
      }

      request.setAttribute("ALLOW_TO_REGISTER", "true");
      request.setAttribute("isEnrolled", isReg);
      request.setAttribute("forceEnroll", "0");
      session.removeAttribute("BLOCKING_MODULE_TYPE");
      jObject.put("ALLOW_TO_REGISTER", true);
      jObject.put("IS_ENROLLED", isReg);
      jObject.put("ENROLLMENT_PROPERTIES", session.getAttribute("enrollmentProps"));
      jObject = this.loadFromRequest(request, jObject);
      jObject.put("FORWARD", forward);
      jObject.put(
         "STATUS", getCustomizedStatus(ADSSPAPIUtil.getStatusObject((String)request.getAttribute("statusMessage"), "SEVERITY_HIGH", type, "ACTIVE DIRECTORY"))
      );
      return jObject;
   }

   private void authFailureNotification(JSONObject requestObject, HttpSession session, EnrollmentToken enrollmentToken, Long authId, String isReg) throws Exception {
      session.removeAttribute("authListFailure");
      EnrollmentHandler.setAuthListFailure(session, authId);
      if (!new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_ENROLLMENT_ACKNOWLEDGEMENT_METHODS)).contains(authId)) {
         enrollmentToken.setSupportEnrollmentAckNotification(true);
      }

      if (enrollmentToken.isSupportEnrollmentAckNotification()) {
         if (Boolean.parseBoolean(isReg)) {
            EnrollmentHandler.sendEnrollmentFailureAcknowledgment(
               requestObject, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), "ENROLLMENT_MODIFICATION"
            );
         } else {
            EnrollmentHandler.sendEnrollmentFailureAcknowledgment(
               requestObject, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), "NEW_USER_ENROLLMENT"
            );
         }
      }
   }

   private void postEnrollAction(String logonName, String domainName, HttpServletRequest request) {
      AgentSchedulerUtil.removeScriptPath(domainName, logonName);
   }

   public static JSONArray getCustomizedStatus(JSONObject status) {
      JSONArray statusGroup = new JSONArray();
      statusGroup.put(status);
      return statusGroup;
   }

   public static void loadValues(HttpServletRequest request, Long policyId, Long loginId) {
      try {
         HttpSession session = request.getSession();
         Properties prop = (Properties)session.getAttribute("enrollmentProps");
         JSONObject mobileAppAuth = MobileOneAuthHandler.getMobileAppAuthRegValues(request, loginId, true);
         EnrollmentToken enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, new JSONObject());
         Long isSQAEnabled = (Long)prop.get("SQA_ENABLED");
         Long isVCEnabled = (Long)prop.get("VC_ENABLED");
         Long isAuthEnabled = (Long)prop.get("ENABLE_MOBILE_AUTH");
         Long isDuoEnabled = (Long)prop.get("DUO_WEB");
         Long isRsaEnabled = (Long)prop.get("RSA");
         Long isRADIUSEnabled = (Long)prop.get("RADIUS");
         Long isPushEnabled = (Long)prop.get("PUSH_NOTIFICATION_AUTH");
         Long isFPEnabled = (Long)prop.get("FINGER_PRINT_AUTH");
         Long isQREnabled = (Long)prop.get("QR_CODE_AUTH");
         Long isTotpEnabled = (Long)prop.get("TOTP_AUTH");
         Long isSAMLIDPEnabled = (Long)prop.get("SAML_IDP_AUTH");
         Long isADQuestionsEnabled = (Long)prop.get("AD_SECURITY_QUESTION");
         Long isMSAuthEnabled = (Long)prop.get("MS_AUTH");
         Long isZohoOneAuthEnabled = (Long)prop.get("ZOHO_ONE_AUTH");
         Long isYKAuthEnabled = (Long)prop.get("YK_AUTH");
         Long isSCAuthEnabled = (Long)prop.get("SC_AUTH");
         Long isCustomTOTPAuthEnabled = (Long)prop.get("CUSTOM_TOTP_AUTH");
         Long isAzureNPSMFAEnabled = (Long)prop.get("AZURE_NPS_MFA");
         Long isFIDOAuthEnabled = (Long)prop.get("FIDO_AUTH");
         String domainName = (String)prop.get("DOMAIN_NAME");
         String logonName = (String)prop.get("LOGIN_NAME");
         if (isSQAEnabled.equals(1L)) {
            QARegister.loadRegisteredSQ(policyId, request);
         }

         if (isVCEnabled.equals(1L)) {
            VCRegister.loadRegisteredVC(request, loginId, policyId, domainName, logonName);
         }

         if (isAuthEnabled.equals(1L)) {
            String msg = (String)request.getAttribute("messageType");
            if (msg == null || !"error".equals(msg)) {
               try {
                  JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID, new Boolean[0]);
                  configDetails.put("ISSUER_ACCOUNT_NAME", TOTPUtil.getAccountName(configDetails.optString("ACCOUNT_NAME", null), domainName, logonName));
                  JSONObject jObject = TOTPUtil.getKey(
                     logonName, domainName, configDetails, com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(request)
                  );
                  String secretKey = (String)jObject.get("AUTH_SECRET_KEY");
                  request.setAttribute("SECRET_KEY", secretKey);
                  session.setAttribute("GOOGLE_AUTH_CONFIG", configDetails);
                  session.setAttribute("SECRET_KEY", secretKey);
                  session.setAttribute("IS_GOOGLE_AUTH_USERNAME_VALID", true);
               } catch (Exception var36) {
                  if (var36.getMessage().equals("adssp.login.tfa.duoweb_username_error")) {
                     session.setAttribute("IS_GOOGLE_AUTH_USERNAME_VALID", false);
                  }

                  logger.log(Level.SEVERE, "Exception occurred while getting google authenticator details :: " + var36.getMessage(), (Throwable)var36);
               }
            }
         }

         if (isADQuestionsEnabled.equals(1L)) {
            request.setAttribute("adSecurityQuestionList", PolicyHandler.getMFAADSecurityQuestions(policyId, null));
         }

         if (isMSAuthEnabled.equals(1L)) {
            String msg = (String)request.getAttribute("messageType");
            if (msg == null || !msg.equals("error")) {
               try {
                  JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, new Boolean[0]);
                  configDetails.put("ISSUER_ACCOUNT_NAME", TOTPUtil.getAccountName(configDetails.optString("ACCOUNT_NAME", null), domainName, logonName));
                  JSONObject jObject = TOTPUtil.getKey(
                     logonName, domainName, configDetails, com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(request)
                  );
                  String secretKey = (String)jObject.get("AUTH_SECRET_KEY");
                  request.setAttribute("MS_AUTH_SECRET_KEY", secretKey);
                  session.setAttribute("MS_AUTH_CONFIG", configDetails);
                  session.setAttribute("MS_AUTH_SECRET_KEY", secretKey);
                  session.setAttribute("IS_MS_AUTH_USERNAME_VALID", true);
               } catch (Exception var35) {
                  if (var35.getMessage().equals("adssp.login.tfa.duoweb_username_error")) {
                     session.setAttribute("IS_MS_AUTH_USERNAME_VALID", false);
                  }

                  logger.log(Level.SEVERE, "Exception occurred while getting google authenticator details :: " + var35.getMessage(), (Throwable)var35);
               }
            }
         }

         if (isZohoOneAuthEnabled.equals(1L)) {
            String msg = (String)request.getAttribute("messageType");
            if (msg == null || !msg.equals("error")) {
               try {
                  JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, new Boolean[0]);
                  configDetails.put("ISSUER_ACCOUNT_NAME", TOTPUtil.getAccountName(configDetails.optString("ACCOUNT_NAME", null), domainName, logonName));
                  JSONObject jObject = TOTPUtil.getKey(
                     logonName, domainName, configDetails, com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(request)
                  );
                  String secretKey = (String)jObject.get("AUTH_SECRET_KEY");
                  request.setAttribute("ZOHO_ONE_AUTH_SECRET_KEY", secretKey);
                  session.setAttribute("ZOHO_ONE_AUTH_CONFIG", configDetails);
                  session.setAttribute("ZOHO_ONE_AUTH_SECRET_KEY", secretKey);
                  session.setAttribute("IS_ZOHO_ONE_AUTH_USERNAME_VALID", true);
               } catch (Exception var34) {
                  if (var34.getMessage().equals("adssp.login.tfa.duoweb_username_error")) {
                     session.setAttribute("IS_ZOHO_ONE_AUTH_USERNAME_VALID", false);
                  }

                  logger.log(Level.SEVERE, "Exception occurred while getting google authenticator details :: " + var34.getMessage(), (Throwable)var34);
               }
            }
         }

         if (isYKAuthEnabled.equals(1L)) {
            YubikeyAuthRegister.loadRegisteredYubikeyDeviceId(request);
         }

         if (isCustomTOTPAuthEnabled.equals(1L)) {
            String msg = (String)request.getAttribute("messageType");
            if (msg == null || !"error".equals(msg)) {
               try {
                  JSONObject configDetails = TOTPUtil.getConfigurationDetails(
                     policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0]
                  );
                  session.setAttribute("CUSTOM_TOTP_LOGO", configDetails.optString("AUTH_LOGO", null));
                  session.setAttribute("CUSTOM_TOTP_CONFIG", configDetails);
                  configDetails.put("ISSUER_ACCOUNT_NAME", TOTPUtil.getAccountName(configDetails.optString("ACCOUNT_NAME", null), domainName, logonName));
                  JSONObject jObject = TOTPUtil.getKey(
                     logonName, domainName, configDetails, com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(request)
                  );
                  String secretKey = (String)jObject.get("AUTH_SECRET_KEY");
                  session.setAttribute("CUSTOM_TOTP_AUTH_SECRET_KEY", secretKey);
                  Boolean isHardwareToken = configDetails.getBoolean("IS_HARDWARE_TOKEN");
                  session.setAttribute("IS_HARDWARE_TOKEN", isHardwareToken);
                  if (isHardwareToken) {
                     session.setAttribute("HARDWARE_TOKEN_SERIAL_NUMBER", TOTPUtil.getHardwareTokenSerialNumber(loginId));
                  }

                  session.setAttribute("IS_CUSTOM_TOTP_AUTH_USERNAME_VALID", true);
               } catch (Exception var33) {
                  if (var33.getMessage().equals("adssp.login.tfa.duoweb_username_error")) {
                     session.setAttribute("IS_CUSTOM_TOTP_AUTH_USERNAME_VALID", false);
                  }

                  logger.log(Level.SEVERE, "Exception occurred while getting google authenticator details :: " + var33.getMessage(), (Throwable)var33);
               }
            }
         }

         String isFIDOCredentialNameError = (String)request.getAttribute("IS_FIDO_CREDENTIAL_NAME_ERROR");
         if (isFIDOAuthEnabled.equals(1L) && isFIDOCredentialNameError == null) {
            FIDORegister.loadCredentialsData(enrollmentToken, request);
         }

         ArrayList enrolId = new ArrayList();
         if (isSQAEnabled.equals(1L) && EnrollmentHandler.isUserQExist(loginId)) {
            enrolId.add(IdentityVerifyHandler.SQA_VERIFICATION_ID);
         }

         if (isVCEnabled.equals(1L) && EnrollmentHandler.isVCRegistered(loginId, policyId, logonName, domainName)) {
            enrolId.add(IdentityVerifyHandler.CODE_VERIFICATION_ID);
         }

         if (isAuthEnabled.equals(1L) && EnrollmentHandler.isMobAuthRegistered(loginId)) {
            enrolId.add(IdentityVerifyHandler.AUTHENTICATOR_VERIFICATION_ID);
         }

         if (isDuoEnabled.equals(1L) && EnrollmentHandler.isDuoEnrollmentRegistered(loginId)) {
            enrolId.add(IdentityVerifyHandler.DUO_VERIFICATION_ID);
         }

         if (isRsaEnabled.equals(1L)) {
            enrolId.add(IdentityVerifyHandler.RSA_VERIFICATION_ID);
         }

         if (isRADIUSEnabled.equals(1L)) {
            enrolId.add(IdentityVerifyHandler.RADIUS_VERIFICATION_ID);
         }

         if (isPushEnabled.equals(1L) && mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("true")) {
            enrolId.add(IdentityVerifyHandler.PN_VERIFICATION_ID);
         }

         if (isFPEnabled.equals(1L) && mobileAppAuth.optString("FINGER_PRINT_AUTH", null).equals("true")) {
            enrolId.add(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID);
         }

         if (isQREnabled.equals(1L) && mobileAppAuth.optString("QR_CODE_AUTH", null).equals("true")) {
            enrolId.add(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID);
         }

         if (isTotpEnabled.equals(1L) && mobileAppAuth.optString("TOTP_AUTH", null).equals("true")) {
            enrolId.add(IdentityVerifyHandler.TOTP_VERIFICATION_ID);
         }

         if (isSAMLIDPEnabled.equals(1L)) {
            enrolId.add(IdentityVerifyHandler.SAML_IDP_VERIFICATION_ID);
         }

         if (isADQuestionsEnabled.equals(1L) && EnrollmentHandler.isADMFAAnswersExist(domainName, logonName, policyId)) {
            enrolId.add(IdentityVerifyHandler.AD_SQA_VERIFICATION_ID);
         }

         if (isMSAuthEnabled.equals(1L)
            && new MicrosoftAuthenticator()
               .isEnrolled(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, loginId, policyId, logonName, domainName, new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrolId.add(IdentityVerifyHandler.MS_AUTH_VERIFICATION_ID);
         }

         if (isZohoOneAuthEnabled.equals(1L)
            && new ZohoOneAuthenticator()
               .isEnrolled(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, loginId, policyId, logonName, domainName, new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrolId.add(IdentityVerifyHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
         }

         if (isCustomTOTPAuthEnabled.equals(1L)
            && "TRUE"
               .equalsIgnoreCase(
                  new CustomTOTPAuthenticator()
                     .isEnrolled(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, loginId, policyId, logonName, domainName, new JSONObject())
               )) {
            enrolId.add(IdentityVerifyHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
         }

         if (isYKAuthEnabled.equals(1L)
            && new YubiKeyAuthenticator()
               .isEnrolled(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, loginId, policyId, logonName, domainName, new JSONObject())
               .equalsIgnoreCase("TRUE")) {
            enrolId.add(IdentityVerifyHandler.YUBIKEY_AUTH_VERIFICATION_ID);
         }

         if (isAzureNPSMFAEnabled.equals(1L)) {
            enrolId.add(IdentityVerifyHandler.AZURE_NPS_MFA_VERIFICATION_ID);
         }

         if (isFIDOAuthEnabled.equals(1L)
            && "TRUE"
               .equalsIgnoreCase(
                  new FIDOAuthenticator()
                     .isEnrolled(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, loginId, policyId, logonName, domainName, new JSONObject())
               )) {
            enrolId.add(IdentityVerifyHandler.FIDO_AUTH_VERIFICATION_ID);
         }

         request.setAttribute("ENROLLED_IDS", enrolId);
         if (isSCAuthEnabled.equals(1L)) {
            enrolId.add(IdentityVerifyHandler.SMARTCARD_AUTH_VERIFICATION_ID);
         }
      } catch (Exception var37) {
         logger.log(Level.INFO, "Exception while executing loadValues" + var37);
      }
   }

   public static boolean enrollAppForPushNotification(HttpServletRequest request) {
      boolean result = false;
      Boolean mAppEnrolled = false;
      String loginStatus = null;

      try {
         String oldAppToken = request.getParameter("oldAppToken");
         String newAppToken = request.getParameter("newAppToken");
         String appBundleId = request.getParameter("appBundleId");
         String deviceModel = request.getParameter("DEVICE_MODEL");
         String osVersion = request.getParameter("OS_VERSION");
         String platform = request.getHeader("User-Agent");
         if (platform.equals("NAPP_Android")) {
            platform = "ANDROID";
         } else {
            platform = "IOS";
         }

         String deviceID = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceUniqueID(request);
         HttpSession session = request.getSession();
         session.setAttribute("appToken", request.getParameter("oldAppToken") + "");
         session.setAttribute("newAppToken", request.getParameter("newAppToken") + "");
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (loginId != null) {
            loginStatus = "true";
         }

         if (loginStatus.equals("true")) {
            session = request.getSession();
            loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            if (!newAppToken.equals("") && newAppToken != null) {
               mAppEnrolled = PNEnrollmentHandler.enrollDevice(loginId, oldAppToken, newAppToken, platform, deviceID, deviceModel, osVersion, appBundleId);
            }

            if (mAppEnrolled) {
               result = true;
            }
         }
      } catch (Exception var13) {
         result = false;
         var13.printStackTrace();
      }

      return result;
   }

   public void handleEnrollmentFailure(Long loginId, Long policyId, Hashtable hash, HttpServletRequest request, JSONObject requestObject, JSONObject jObject) {
      if (hash != null
         && hash.get("errorMessage") != null
         && ((String)hash.get("errorMessage")).equalsIgnoreCase("adssp.domain_user.enrollment.totp_auth.invalid_code")) {
         JSONObject enrollResult = MFAUtil.enrollBlocking(loginId, policyId, false, requestObject);
         if (enrollResult.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
            throw new ADSSPException("adssp.security.que.rp.ua.page.account.blocked");
         }

         if (enrollResult.has("attemptsRemaining")) {
            request.setAttribute("ATTEMPTS_REMAINING", enrollResult.optLong("attemptsRemaining"));
            jObject.put("ATTEMPTS_REMAINING", enrollResult.optLong("attemptsRemaining"));
         }
      }
   }
}
