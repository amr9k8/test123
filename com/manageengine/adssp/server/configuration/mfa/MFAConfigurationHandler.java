package com.manageengine.adssp.server.configuration.mfa;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OWAMFAHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.RadiusMFAHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.authenticators.ADQuestionsAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.DUOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.MultiFactAuthenticatorInterface;
import com.manageengine.adssp.server.mfa.authenticators.RSAAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.SSPMobileAppAuthenticator;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.sms.SMSHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLMetaDataUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.sql.Connection;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class MFAConfigurationHandler {
   private static Logger logger = Logger.getLogger(MFAConfigurationHandler.class.getName());
   public static final Long SQA_VERIFICATION_ID = 1L;
   public static final Long MAIL_VERIFICATION_ID = 2L;
   public static final Long AUTHENTICATOR_VERIFICATION_ID = 3L;
   public static final Long DUO_VERIFICATION_ID = 4L;
   public static final Long RSA_VERIFICATION_ID = 5L;
   public static final Long RADIUS_VERIFICATION_ID = 6L;
   public static final Long PN_VERIFICATION_ID = 7L;
   public static final Long FINGER_PRINT_VERIFICATION_ID = 8L;
   public static final Long QR_CODE_VERIFICATION_ID = 9L;
   public static final Long TOTP_VERIFICATION_ID = 10L;
   public static final Long SAML_IDP_VERIFICATION_ID = 11L;
   public static final Long AD_SQA_VERIFICATION_ID = 12L;
   public static final Long SMS_VERIFICATION_ID = 13L;
   public static final Long MS_AUTH_VERIFICATION_ID = 14L;
   public static final Long YUBIKEY_AUTH_VERIFICATION_ID = 15L;
   public static final Long ZOHO_ONE_AUTH_VERIFICATION_ID = 16L;
   public static final Long SMART_CARD_VERIFICATION_ID = 17L;
   public static final Long CUSTOM_TOTP_AUTH_VERIFICATION_ID = 18L;
   public static final Long AZURE_NPS_MFA_VERIFICATION_ID = 19L;
   public static final Long FIDO_AUTH_VERIFICATION_ID = 20L;
   public static final Long BACKUP_VC_AUTHENTICATOR_ID = 21L;
   public static final Long MFA_AUTH_MODE_BIT = 2L;
   public static final int VERIFICATION_CODE_LENGTH = 8;
   public static final Long[] UNSUPPORTED_ENROLLMENT_ACKNOWLEDGEMENT_METHODS = new Long[]{
      FINGER_PRINT_VERIFICATION_ID, QR_CODE_VERIFICATION_ID, TOTP_VERIFICATION_ID, PN_VERIFICATION_ID
   };
   public static final Long[] UNSUPPORTED_MFA_ENROLL_METHODS = new Long[]{
      FINGER_PRINT_VERIFICATION_ID, QR_CODE_VERIFICATION_ID, TOTP_VERIFICATION_ID, PN_VERIFICATION_ID, AD_SQA_VERIFICATION_ID, SMART_CARD_VERIFICATION_ID
   };
   public static final Long[] UNSUPPORTED_NATIVE_MOBILE_METHODS = new Long[]{
      QR_CODE_VERIFICATION_ID, TOTP_VERIFICATION_ID, SMART_CARD_VERIFICATION_ID, FIDO_AUTH_VERIFICATION_ID
   };
   public static final Long[] UNSUPPORTED_MOBILE_METHODS = new Long[]{
      FINGER_PRINT_VERIFICATION_ID, QR_CODE_VERIFICATION_ID, TOTP_VERIFICATION_ID, PN_VERIFICATION_ID, SMART_CARD_VERIFICATION_ID
   };
   public static final Long[] UNSUPPORTED_NATIVE_ENROLL_METHODS = new Long[]{
      DUO_VERIFICATION_ID,
      RSA_VERIFICATION_ID,
      RADIUS_VERIFICATION_ID,
      FINGER_PRINT_VERIFICATION_ID,
      QR_CODE_VERIFICATION_ID,
      TOTP_VERIFICATION_ID,
      PN_VERIFICATION_ID,
      SAML_IDP_VERIFICATION_ID,
      AD_SQA_VERIFICATION_ID,
      SMS_VERIFICATION_ID,
      MS_AUTH_VERIFICATION_ID,
      YUBIKEY_AUTH_VERIFICATION_ID,
      ZOHO_ONE_AUTH_VERIFICATION_ID,
      SMART_CARD_VERIFICATION_ID,
      CUSTOM_TOTP_AUTH_VERIFICATION_ID,
      AZURE_NPS_MFA_VERIFICATION_ID,
      FIDO_AUTH_VERIFICATION_ID
   };
   public static final Long[] UNSUPPORTED_MOBILE_ENROLL_METHODS = new Long[]{
      AD_SQA_VERIFICATION_ID, SAML_IDP_VERIFICATION_ID, RSA_VERIFICATION_ID, RADIUS_VERIFICATION_ID, SMART_CARD_VERIFICATION_ID, AZURE_NPS_MFA_VERIFICATION_ID
   };
   public static final Long[] AUTO_ENROLL_MFA_METHODS = new Long[]{
      RSA_VERIFICATION_ID, RADIUS_VERIFICATION_ID, SAML_IDP_VERIFICATION_ID, AD_SQA_VERIFICATION_ID, SMART_CARD_VERIFICATION_ID, AZURE_NPS_MFA_VERIFICATION_ID
   };
   public static final Long[] SUPPORTED_TECHNICIAN_AUTH_METHODS = new Long[]{
      SQA_VERIFICATION_ID,
      MAIL_VERIFICATION_ID,
      SMS_VERIFICATION_ID,
      AUTHENTICATOR_VERIFICATION_ID,
      MS_AUTH_VERIFICATION_ID,
      DUO_VERIFICATION_ID,
      RSA_VERIFICATION_ID,
      YUBIKEY_AUTH_VERIFICATION_ID,
      ZOHO_ONE_AUTH_VERIFICATION_ID,
      CUSTOM_TOTP_AUTH_VERIFICATION_ID,
      FIDO_AUTH_VERIFICATION_ID
   };
   public static final Long[] SUPPORTED_LOCAL_USER_AUTH_METHODS = new Long[]{
      SQA_VERIFICATION_ID,
      MAIL_VERIFICATION_ID,
      SMS_VERIFICATION_ID,
      AUTHENTICATOR_VERIFICATION_ID,
      MS_AUTH_VERIFICATION_ID,
      DUO_VERIFICATION_ID,
      ZOHO_ONE_AUTH_VERIFICATION_ID,
      CUSTOM_TOTP_AUTH_VERIFICATION_ID,
      RSA_VERIFICATION_ID
   };
   public static final Long[] LOCAL_USER_DEFAULT_AUTH = new Long[]{SQA_VERIFICATION_ID, MAIL_VERIFICATION_ID, SMS_VERIFICATION_ID};
   public static final Long[] TOTP_BASED_MFA_METHODS = new Long[]{
      AUTHENTICATOR_VERIFICATION_ID, MS_AUTH_VERIFICATION_ID, ZOHO_ONE_AUTH_VERIFICATION_ID, CUSTOM_TOTP_AUTH_VERIFICATION_ID
   };
   public static final Long[] WIN_TFA_UNSUPPORTED_MFA_METHODS = new Long[0];
   public static final Long LOGON_TFA = 2L;
   public static final Long WIN_LOGON_TFA = 4L;
   public static final String WINDOWS_LOGON_TFA = "WINDOWS_LOGON_TFA";
   public static final String RADIUS_MFA_TABLE = "SSPRADIUSMFAVerificationsSettings";
   public static final String IS_LOGON_TFA_ENABLED = "IS_LOGON_TFA_ENABLED";
   public static final String IS_SSO_APPS_MFA_ENABLED = "IS_SSO_APPS_MFA_ENABLED";
   public static final String IS_WIN_TFA_ENABLED = "IS_WIN_TFA_ENABLED";
   public static final String IS_OWA_TFA_ENABLED = "IS_OWA_TFA_ENABLED";
   public static final String IS_VPN_MFA_ENABLED = "IS_VPN_MFA_ENABLED";
   public static final String IS_OFFLINE_MFA_ENABLED = "IS_OFFLINE_MFA_ENABLED";
   public static final String ENROLLMENT_AUTH_DETAILS = "ENROLLMENT_AUTH_DETAILS";
   public static final String SELFSERVICE_ENROLLMENT_AUTH_DETAILS = "SELFSERVICE_ENROLLMENT_AUTH_DETAILS";
   public static final String ENDPOINT_ENROLLMENT_AUTH_DETAILS = "ENDPOINT_ENROLLMENT_AUTH_DETAILS";
   public static final String APPLICATION_ENROLLMENT_AUTH_DETAILS = "APPLICATION_ENROLLMENT_AUTH_DETAILS";
   public static final String HIDE_ENROLLMENT_TAB = "HIDE_ENROLLMENT_TAB";
   public static final String MFA_NO_OF_FACTORS = "MFA_NO_OF_FACTORS";
   public static final String RP_MFA_AUTH_DETAILS = "RP_MFA_AUTH_DETAILS";
   public static final String UA_MFA_AUTH_DETAILS = "UA_MFA_AUTH_DETAILS";
   public static final String IS_MANDATORY = "IS_MANDATORY";
   public static final String IS_ENABLED = "IS_ENABLED";
   public static final String ENABLED_AUTH_COUNT = "ENABLED_AUTH_COUNT";
   public static final String MANDATORY_AUTH_COUNT = "MANDATORY_AUTH_COUNT";
   public static final String DISPLAY_NAME = "DISPLAY_NAME";
   public static final String TFA_DETAILS = "TFA_DETAILS";
   public static final String SSO_APPS_MFA_DETAILS = "SSO_APPS_MFA_DETAILS";
   public static final String TFA_FOR_SSO = "EXCLUDE_TFA_FOR_SSO";
   public static final String WIN_TFA_DETAILS = "WIN_TFA_DETAILS";
   public static final String OWA_TFA_DETAILS = "OWA_TFA_DETAILS";
   public static final String VPN_MFA_DETAILS = "VPN_MFA_DETAILS";
   public static final String OFFLINE_MFA_DETAILS = "OFFLINE_MFA_DETAILS";
   public static final String BYPASS_ADSSPSERVER_UNREACH = "BYPASS_ADSSPSERVER_UNREACH";
   public static final String AUTHENTICATOR_DETAILS = "AUTHENTICATOR_DETAILS";
   public static final String AUTHENTICATOR_ID = "AUTHENTICATOR_ID";
   public static final String MODULE_ID = "MODULE_ID";
   public static final String AUTHENTICATOR_NAME = "AUTHENTICATOR_NAME";
   public static final String AUTHENTICATOR_CLASS = "AUTHENTICATOR_CLASS";
   public static final String VERIFICATION_AUTH_COMPONENT = "VERIFICATION_AUTH_COMPONENT";
   public static final String VERIFICATION_ENROLL_COMPONENT = "VERIFICATION_ENROLL_COMPONENT";
   public static final String AUTHENTICATOR_DISPLAY_NAME = "AUTHENTICATOR_DISPLAY_NAME";
   public static final String AUTHENTICATOR_ICON_CLASS = "AUTHENTICATOR_ICON_CLASS";
   public static final String TFA_AUDIT_TYPE = "TFA_AUDIT_TYPE";
   public static final String AUTHENTICATOR_PRIORITY = "PRIORITY";
   public static final String CAPTCHA_BIT_VALUE = "CAPTCHA_BIT_VALUE";
   public static final String RP_MFA_NO_OF_FACTORS = "RP_MFA_NO_OF_FACTORS";
   public static final String UA_MFA_NO_OF_FACTORS = "UA_MFA_NO_OF_FACTORS";
   public static final String PRODUCT_MFA_NO_OF_FACTORS = "PRODUCT_MFA_NO_OF_FACTORS";
   public static final String SSO_APPS_MFA_NO_OF_FACTORS = "SSO_APPS_MFA_NO_OF_FACTORS";
   public static final String SYSTEM_MFA_NO_OF_FACTORS = "SYSTEM_MFA_NO_OF_FACTORS";
   public static final String OWA_MFA_NO_OF_FACTORS = "OWA_MFA_NO_OF_FACTORS";
   public static final String VPN_MFA_NO_OF_FACTORS = "VPN_MFA_NO_OF_FACTORS";
   public static final String ADSSP_AUTH_DISPLAY = "ADSelfServicePlus";
   public static final String DISABLED_TFA_AUTHS = "DISABLED_TFA_AUTHS";
   public static final String DISABLED_SSO_APPS_MFA_AUTHS = "DISABLED_SSO_APPS_MFA_AUTHS";
   public static final String DISABLED_WIN_TFA_AUTHS = "DISABLED_WIN_TFA_AUTHS";
   public static final String DISABLED_OWA_MFA_AUTHS = "DISABLED_OWA_MFA_AUTHS";
   public static final int TOTAL_AUTH_COUNT = 20;
   private static JSONObject sspVerificationDetails = null;
   public static final String DEFAULT_RPUA_SESSION_IDLE_TIME = "2";
   public static final String DEFAULT_PRODUCT_MFA_SESSION_IDLE_TIME = "2";
   public static final String DEFAULT_SYSTEM_MFA_SESSION_EXPIRY_TIME = "2";
   public static final String DEFAULT_OWA_MFA_SESSION_IDLE_TIME = "2";
   public static final String DEFAULT_VPN_MFA_SESSION_IDLE_TIME = "2";
   public static final int DEFAULT_VPN_MFA_SESSION_TIMEOUT = 2;
   public static final int DEFAULT_OFFLINE_MFA_LIMIT_TYPE = 1;
   public static final int DEFAULT_OFFLINE_MFA_LIMIT_VALUE = 7;
   public static final int VPN_NATIVE_MODE = 1;
   public static final int VPN_SECURE_LINK_MODE = 2;
   public static final String MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK = "MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK";

   public static int updateMFAModuleBitValue(MFAConfigurationHandler.MFAModule scenario, boolean isEnabled, int bitValueMask) {
      int scenarioBitValue = scenario.getBitValue();
      if (isEnabled && (bitValueMask & scenarioBitValue) == 0) {
         bitValueMask += scenarioBitValue;
      } else if (!isEnabled && (bitValueMask & scenarioBitValue) != 0) {
         bitValueMask -= scenarioBitValue;
      }

      return bitValueMask;
   }

   public static JSONObject getAuthenticatorDetails() {
      try {
         if (sspVerificationDetails == null) {
            synchronized (MFAConfigurationHandler.class) {
               DataObject dataObject = CommonUtil.getPersistence().get("SSPAuthenticators", (Criteria)null);
               if (!dataObject.isEmpty()) {
                  sspVerificationDetails = new JSONObject();
                  Iterator iterator = dataObject.getRows("SSPAuthenticators");

                  while (iterator.hasNext()) {
                     Row verificationRow = (Row)iterator.next();
                     JSONObject verificationDetail = new JSONObject();

                     for (Object columnName : verificationRow.getColumns()) {
                        verificationDetail.put(columnName.toString().toUpperCase(), verificationRow.get(columnName.toString()));
                     }

                     sspVerificationDetails.put(Long.toString((Long)verificationRow.get("AUTHENTICATOR_ID")), verificationDetail);
                  }
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getAuthenticatorDetails : Exception - ", (Throwable)var9);
      }

      return sspVerificationDetails;
   }

   public static JSONArray getAuthenticatorDetails(String sortColumn, Long policyId) {
      JSONArray sortedAuthDetails = new JSONArray();

      try {
         Criteria criteria = null;
         if (PolicyHandler.isLocalUserPolicyID(policyId)) {
            criteria = new Criteria(new Column("SSPAuthenticators", "AUTHENTICATOR_ID"), SUPPORTED_LOCAL_USER_AUTH_METHODS, 8);
         }

         DataObject dataObject = DBUtil.getPersistence().get("SSPAuthenticators", criteria);
         dataObject.sortRows("SSPAuthenticators", new SortColumn[]{new SortColumn("SSPAuthenticators", sortColumn, true)});
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("SSPAuthenticators");

            while (iterator.hasNext()) {
               Row verificationRow = (Row)iterator.next();
               JSONObject verificationDetail = new JSONObject();

               for (Object columnName : verificationRow.getColumns()) {
                  verificationDetail.put(columnName.toString().toUpperCase(), verificationRow.get(columnName.toString()));
               }

               boolean isLicensed = true;
               long authId = (Long)verificationRow.get("AUTHENTICATOR_ID");
               LicenseManager licenseManager = LicenseManager.getInstance();
               if (licenseManager.getLicenseProductVersion(null) >= 6.0 && licenseManager.isTrial()) {
                  List<Long> professionalAuth = new ArrayList<>(Arrays.asList(LicenseComponentUtil.PROFESSIONAL_SUPPORTED_AUTH_METHODS));
                  if (professionalAuth.contains(authId)) {
                     isLicensed = false;
                  }
               } else {
                  isLicensed = LicenseComponentUtil.isAuthenticatorLicensed(authId, policyId);
               }

               verificationDetail.put("IS_LICENSED", isLicensed);
               sortedAuthDetails.put(verificationDetail);
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getAuthenticatorDetails : Exception - ", (Throwable)var13);
      }

      return sortedAuthDetails;
   }

   public static List<Long> getUnSupportedMobileAppMethods(JSONObject requestObject, EnrollmentToken enrollmentToken) throws Exception {
      List<Long> unsupportedAuths = new ArrayList<>(Arrays.asList(UNSUPPORTED_NATIVE_MOBILE_METHODS));
      if (!MobileUtil.isThisFeatureSupported(requestObject, 155L, 153L)) {
         unsupportedAuths.add(AZURE_NPS_MFA_VERIFICATION_ID);
      }

      if (!MobileUtil.isThisFeatureSupported(requestObject, 163L, 158L) && TOTPUtil.isHardwareToken(enrollmentToken.getPolicyId())) {
         unsupportedAuths.add(CUSTOM_TOTP_AUTH_VERIFICATION_ID);
      }

      if (!MobileUtil.isThisFeatureSupported(requestObject, 161L, 157L)) {
         unsupportedAuths.add(CUSTOM_TOTP_AUTH_VERIFICATION_ID);
         unsupportedAuths.add(ZOHO_ONE_AUTH_VERIFICATION_ID);
      }

      if (!Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("ALLOW_PUSH_MFA_SAME_DEVICE"))) {
         JSONArray authDetails = enrollmentToken.getAuthDetails();

         for (int j = 0; j < authDetails.length(); j++) {
            JSONObject authObject = authDetails.getJSONObject(j);
            Long authId = authObject.getLong("AUTHENTICATOR_ID");
            if (authId.equals(PN_VERIFICATION_ID) && requestObject.optString("ONE_AUTH_UNIQUE_TOKEN") != null) {
               List<String> tokenList = SSPMobileAppAuthenticator.getUniqueTokenList(64L, enrollmentToken.getLoginId());
               if (tokenList != null && !tokenList.equals("") && requestObject.optString("ONE_AUTH_UNIQUE_TOKEN") != null) {
                  String oneAuthToken = requestObject.optString("ONE_AUTH_UNIQUE_TOKEN");
                  if (tokenList.contains(oneAuthToken)) {
                     unsupportedAuths.add(PN_VERIFICATION_ID);
                  }
               }
            }
         }
      }

      return unsupportedAuths;
   }

   public static void getMFASettings(JSONObject requestObject, JSONObject responseObject) throws Exception {
      Long policyId = requestObject.optLong("POLICY_ID");
      Boolean isLocalUserPolicy = PolicyHandler.isLocalUserPolicyID(policyId);
      responseObject.put("POLICY_ID", policyId);
      JSONObject authenticatorDetails = getAuthenticatorDetails();
      authenticatorDetails.getJSONObject(Long.toString(CUSTOM_TOTP_AUTH_VERIFICATION_ID))
         .put("AUTHENTICATOR_DISPLAY_NAME", TOTPUtil.getConfigurationDetails(policyId, CUSTOM_TOTP_AUTH_VERIFICATION_ID).optString("AUTHENTICATOR_NAME"));
      responseObject.put("AUTHENTICATOR_DETAILS", authenticatorDetails);
      Hashtable<String, List<Long>> configuredAuths = getConfiguredAuthDetails(policyId);
      List<Long> mandatoryAuths = configuredAuths.get("MANDATORY_AUTHS");
      JSONObject enrollmentAuthDetails = new JSONObject();
      enrollmentAuthDetails.put("ENABLED_AUTHS", configuredAuths.get("ENABLED_AUTHS"));
      enrollmentAuthDetails.put("MANDATORY_AUTHS", mandatoryAuths);
      enrollmentAuthDetails.put("ENFORCE_ENROLLMENT", mandatoryAuths.size() > 0);
      responseObject.put("ENROLLMENT_AUTH_DETAILS", enrollmentAuthDetails);
      if (!PolicyHandler.isRPEnabled(policyId)) {
         responseObject.put("RP_MFA_DISABLED", true);
      }

      if (!PolicyHandler.isUAEnabled(policyId)) {
         responseObject.put("UA_MFA_DISABLED", true);
      }

      JSONArray columns = new JSONArray();
      columns.put("SYSTEM_MFA_NO_OF_FACTORS");
      if (!isLocalUserPolicy) {
         columns.put("RP_MFA_NO_OF_FACTORS")
            .put("UA_MFA_NO_OF_FACTORS")
            .put("PRODUCT_MFA_NO_OF_FACTORS")
            .put("VPN_MFA_NO_OF_FACTORS")
            .put("SSO_APPS_MFA_NO_OF_FACTORS")
            .put("PRODUCT_MFA_PWDLESS_LOGIN")
            .put("SSO_APPS_MFA_PWDLESS_LOGIN")
            .put("OWA_MFA_NO_OF_FACTORS")
            .put("VPN_MFA_VERIFICATION_MODE");
      }

      JSONObject values = MFAUtil.getRequiredPCValues(policyId, columns, "SSPSecurity");
      responseObject.put("SYSTEM_MFA_NO_OF_FACTORS", values.optInt("SYSTEM_MFA_NO_OF_FACTORS", 1));
      responseObject.put("OFFLINE_MFA_NO_OF_FACTORS", Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "NO_OF_FACTORS", "SSPOfflineMFASettings")));
      getWinTFASettings(policyId, requestObject, responseObject, false);
      if (!isLocalUserPolicy) {
         String[] mfaNoOfFactorsKeys = new String[]{
            "RP_MFA_NO_OF_FACTORS",
            "UA_MFA_NO_OF_FACTORS",
            "PRODUCT_MFA_NO_OF_FACTORS",
            "OWA_MFA_NO_OF_FACTORS",
            "VPN_MFA_NO_OF_FACTORS",
            "SSO_APPS_MFA_NO_OF_FACTORS",
            "PRODUCT_MFA_PWDLESS_LOGIN",
            "SSO_APPS_MFA_PWDLESS_LOGIN",
            "VPN_MFA_VERIFICATION_MODE"
         };

         for (String mfaNoOfFactorsKey : mfaNoOfFactorsKeys) {
            if (!mfaNoOfFactorsKey.equalsIgnoreCase("PRODUCT_MFA_PWDLESS_LOGIN") && !mfaNoOfFactorsKey.equalsIgnoreCase("SSO_APPS_MFA_PWDLESS_LOGIN")) {
               responseObject.put(mfaNoOfFactorsKey, values.optInt(mfaNoOfFactorsKey, 1));
            } else {
               responseObject.put(mfaNoOfFactorsKey, values.optBoolean(mfaNoOfFactorsKey));
            }
         }

         responseObject.put("RP_MFA_AUTH_DETAILS", getIdentityDetails(policyId, requestObject, false, "RESET_PASSWORD", "PRODUCT", false));
         responseObject.put("UA_MFA_AUTH_DETAILS", getIdentityDetails(policyId, requestObject, false, "UNLOCK_ACCOUNT", "PRODUCT", false));
         getTFASettings(policyId, requestObject, responseObject, false);
         JSONObject enrollmentModuleFlags = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "ENROLLMENT");
         responseObject.put("HIDE_ENROLLMENT_TAB", enrollmentModuleFlags.optString("PERMIT_QA_CONFIG").equals("1"));
         responseObject.put("FORCE_ENROLLMENT", enrollmentModuleFlags.optString("FORCE_ENROLLMENT").equals("1"));
         responseObject.put("SECURE_LINK_MAIL_SETTINGS", MFAUtil.getPolNotVals(policyId, new String[]{String.valueOf(36L)}).optJSONObject(String.valueOf(36L)));
      }

      Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);
      if (isHardwareToken) {
         ArrayList<Long> AUTO_ENROLLMENT_MFA_METHODS = new ArrayList<>(Arrays.asList(AUTO_ENROLL_MFA_METHODS));
         AUTO_ENROLLMENT_MFA_METHODS.add(CUSTOM_TOTP_AUTH_VERIFICATION_ID);
         responseObject.put("AUTO_ENROLL_MFA_METHODS", AUTO_ENROLLMENT_MFA_METHODS);
      } else {
         responseObject.put("AUTO_ENROLL_MFA_METHODS", AUTO_ENROLL_MFA_METHODS);
      }
   }

   public static boolean isMFAConfigurationSecure(JSONObject mfaAuthSettings) throws Exception {
      String[] mfaModuleKeys = new String[]{
         "RP_MFA_AUTH_DETAILS", "UA_MFA_AUTH_DETAILS", "TFA_DETAILS", "SSO_APPS_MFA_DETAILS", "OWA_TFA_DETAILS", "WIN_TFA_DETAILS"
      };
      String[] noOfFactorKeys = new String[]{
         "RP_MFA_NO_OF_FACTORS",
         "UA_MFA_NO_OF_FACTORS",
         "PRODUCT_MFA_NO_OF_FACTORS",
         "SSO_APPS_MFA_NO_OF_FACTORS",
         "OWA_MFA_NO_OF_FACTORS",
         "SYSTEM_MFA_NO_OF_FACTORS"
      };

      for (int i = 0; i < mfaModuleKeys.length; i++) {
         boolean isAdsqaEnabled = false;
         int mandatoryCount = 0;
         if (mfaAuthSettings.has(mfaModuleKeys[i])) {
            JSONObject mfaAuthDetail = mfaAuthSettings.optJSONObject(mfaModuleKeys[i]) == null
               ? new JSONObject()
               : mfaAuthSettings.optJSONObject(mfaModuleKeys[i]);
            int noOfFactor = mfaAuthSettings.optInt(noOfFactorKeys[i], 0);
            Iterator authSettings = mfaAuthDetail.keys();

            while (authSettings.hasNext()) {
               String authenticatorId = (String)authSettings.next();
               JSONObject mfaDetail = mfaAuthDetail.getJSONObject(authenticatorId);
               if (AD_SQA_VERIFICATION_ID.equals(Long.parseLong(authenticatorId))) {
                  isAdsqaEnabled = mfaDetail.optBoolean("IS_ENABLED");
               } else if (mfaDetail.optBoolean("IS_MANDATORY", false) && mfaDetail.optBoolean("IS_ENABLED", false)) {
                  mandatoryCount++;
               }
            }

            if (isAdsqaEnabled && noOfFactor == 1 && mandatoryCount == 0) {
               throw new Exception("adssp.configuration.combine_adsqa.alert");
            }
         }
      }

      return true;
   }

   public static JSONObject getBlockingSettings(Long policyId) throws Exception {
      try {
         Criteria blockingCriteria = new Criteria(Column.getColumn("SSPBlocking", "POLICY_ID"), policyId, 0);
         JSONObject policyDetails = DBUtil.getRowData("SSPBlocking", blockingCriteria);
         JSONObject blockDetails = new JSONObject();
         if (policyDetails != null && !policyDetails.isEmpty()) {
            blockDetails.put("UNBLOCK_MODE", policyDetails.optLong("UNBLOCK_MODE"));
            blockDetails.put("BLOCKING_DURATION", policyDetails.optLong("BLOCKING_DURATION"));
            blockDetails.put("RESET_ATTEMPTS", policyDetails.optLong("RESET_ATTEMPTS"));
            blockDetails.put("MAX_ATTEMPTS", policyDetails.optLong("MAX_ATTEMPTS"));
         }

         return blockDetails;
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getBlockingSettings :: Exception  - ", (Throwable)var4);
         throw new Exception("adssp.common.error.access_denied");
      }
   }

   public static void setBlockingSettings(JSONObject updatedBlockingDetails) throws Exception {
      try {
         if (updatedBlockingDetails != null) {
            Criteria blockingCriteria = new Criteria(Column.getColumn("SSPBlocking", "POLICY_ID"), updatedBlockingDetails.optLong("POLICY_ID"), 0);
            UpdateQuery updateQuery = new UpdateQueryImpl("SSPBlocking");
            updateQuery.setCriteria(blockingCriteria);
            updateQuery.setUpdateColumn("UNBLOCK_MODE", updatedBlockingDetails.get("UNBLOCK_MODE"));
            if (updatedBlockingDetails.get("UNBLOCK_MODE").equals(MFAConstants.TIMEOUT_UNBLOCK)) {
               updateQuery.setUpdateColumn("BLOCKING_DURATION", updatedBlockingDetails.get("BLOCKING_DURATION"));
            }

            updateQuery.setUpdateColumn("RESET_ATTEMPTS", updatedBlockingDetails.get("RESET_ATTEMPTS"));
            updateQuery.setUpdateColumn("MAX_ATTEMPTS", updatedBlockingDetails.get("MAX_ATTEMPTS"));
            DBUtil.getPersistence().update(updateQuery);
         } else {
            throw new Exception("adssp.common.text.update_failed");
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: setBlockingSettings :: Exception  - ", (Throwable)var3);
         throw new Exception("adssp.common.text.update_failed");
      }
   }

   public static void setMFASettings(HttpServletRequest request, JSONObject requestObject, JSONObject responseObject) throws Exception {
      Long policyId = requestObject.optLong("POLICY_ID");
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
      LicenseManager licenseMgr = LicenseManager.getInstance();
      boolean isMFAModLicensed = licenseMgr.isModuleLicensed("ENDPOINT_MFA");
      JSONObject authSettings = new JSONObject(requestObject.optString("AUTH_SETTINGS", null));
      Hashtable<String, List<Long>> configuredAuths = getConfiguredAuthDetails(policyId);
      List enabledAuths = configuredAuths.get("ENABLED_AUTHS");
      if (authSettings.has("ENROLLMENT_AUTH_DETAILS")) {
         logger.log(Level.INFO, "setMFASettings : Updating MFA Enrollment details");
         JSONArray enrollmentDetails = authSettings.getJSONArray("ENROLLMENT_AUTH_DETAILS");
         checkAuthenticatorAllowed(policyId, enrollmentDetails, enabledAuths);
         setMandatory(policyId, enrollmentDetails, "SSPEnrollmentSettings", false);
         if (authSettings.has("HIDE_ENROLLMENT_TAB") && authSettings.has("FORCE_ENROLLMENT")) {
            String hideEnrollmentTab = authSettings.optBoolean("HIDE_ENROLLMENT_TAB") ? "1" : "0";
            String forceEnrollment = authSettings.optBoolean("FORCE_ENROLLMENT") ? "1" : "0";
            PrivilegeAuthorizer.Handler.setPrivilegeAccess(PrivilegeAuthorizer.PERMISSION.ENROLLMENT, policyId, !authSettings.optBoolean("HIDE_ENROLLMENT_TAB"));
            MFAAdvancedConfigHandler.setModuleValues(
               policyId, new JSONObject().put("PERMIT_QA_CONFIG", hideEnrollmentTab).put("FORCE_ENROLLMENT", forceEnrollment), "ENROLLMENT"
            );
         }
      }

      JSONArray array = authSettings.has("SELFSERVICE_ENROLLMENT_AUTH_DETAILS")
         ? authSettings.getJSONArray("SELFSERVICE_ENROLLMENT_AUTH_DETAILS")
         : (
            authSettings.has("ENDPOINT_ENROLLMENT_AUTH_DETAILS")
               ? authSettings.getJSONArray("ENDPOINT_ENROLLMENT_AUTH_DETAILS")
               : (authSettings.has("APPLICATION_ENROLLMENT_AUTH_DETAILS") ? authSettings.getJSONArray("APPLICATION_ENROLLMENT_AUTH_DETAILS") : null)
         );
      if (array != null) {
         checkAuthenticatorAllowed(policyId, array, enabledAuths);
         setMandatory(policyId, array, "SSPEnrollmentSettings", true);
      }

      isMFAConfigurationSecure(authSettings);
      Boolean isSSLEnabledinAccessUrl = AccessURLHandler.isHttpsEnabled();
      Boolean isSSLEnabled = ADSSPPersUtil.checkSSLEnabled();
      if (authSettings.has("RP_MFA_AUTH_DETAILS") && PolicyHandler.isRPEnabled(policyId)) {
         logger.log(Level.INFO, "setMFASettings : Updating RP/UA MFA details");
         int mfaNoOfFactors = authSettings.optInt("RP_MFA_NO_OF_FACTORS", 1);
         JSONObject mfaAuthDetail = authSettings.getJSONObject("RP_MFA_AUTH_DETAILS");
         if (!isOnlyConfiguredAuths(mfaAuthDetail, enabledAuths)) {
            throw new Exception("adssp.configuration.mfa_settings.select_only_configured");
         }

         if (!isSSLEnabledinAccessUrl && isAuthenticatorEnabled(mfaAuthDetail, SAML_IDP_VERIFICATION_ID)) {
            throw new Exception("adssp.configuration.mfa_settings.must_sslenabled");
         }

         if (!isSSLEnabledinAccessUrl
            && isAuthenticatorEnabled(mfaAuthDetail, DUO_VERIFICATION_ID)
            && DUOAuthenticator.getServerProps(policyId).optInt("WEB_SDK_VERSION", 2) == 4) {
            throw new Exception("adssp.configuration.mfa.duo_mfa.ssl_alert.connection_settings");
         }

         JSONObject mfaAuthCountDetails = getAuthCountDetails(mfaAuthDetail);
         if (mfaNoOfFactors > mfaAuthCountDetails.optInt("ENABLED_AUTH_COUNT")) {
            throw new Exception("adssp.configuration.mfa.auth_settings.mfa.factors_greater_than_enabled_auths");
         }

         if (mfaNoOfFactors < mfaAuthCountDetails.optInt("MANDATORY_AUTH_COUNT")) {
            throw new Exception("adssp.configuration.mfa.auth_settings.mfa.mandatory.greater_than_factors");
         }

         MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", new JSONObject().put("RP_MFA_NO_OF_FACTORS", mfaNoOfFactors));
         setIdentityDetails(policyId, mfaAuthDetail, "RESET_PASSWORD", "PRODUCT");
      }

      if (authSettings.has("UA_MFA_AUTH_DETAILS") && PolicyHandler.isUAEnabled(policyId)) {
         logger.log(Level.INFO, "setMFASettings : Updating RP/UA MFA details");
         int mfaNoOfFactorsx = authSettings.optInt("UA_MFA_NO_OF_FACTORS", 1);
         JSONObject mfaAuthDetailx = authSettings.getJSONObject("UA_MFA_AUTH_DETAILS");
         if (!isOnlyConfiguredAuths(mfaAuthDetailx, enabledAuths)) {
            throw new Exception("adssp.configuration.mfa_settings.select_only_configured");
         }

         if (!isSSLEnabledinAccessUrl && isAuthenticatorEnabled(mfaAuthDetailx, SAML_IDP_VERIFICATION_ID)) {
            throw new Exception("adssp.configuration.mfa_settings.must_sslenabled");
         }

         if (!isSSLEnabledinAccessUrl
            && isAuthenticatorEnabled(mfaAuthDetailx, DUO_VERIFICATION_ID)
            && DUOAuthenticator.getServerProps(policyId).optInt("WEB_SDK_VERSION", 2) == 4) {
            throw new Exception("adssp.configuration.mfa.duo_mfa.ssl_alert.connection_settings");
         }

         JSONObject mfaAuthCountDetailsx = getAuthCountDetails(mfaAuthDetailx);
         if (mfaNoOfFactorsx > mfaAuthCountDetailsx.optInt("ENABLED_AUTH_COUNT")) {
            throw new Exception("adssp.configuration.mfa.auth_settings.mfa.factors_greater_than_enabled_auths");
         }

         if (mfaNoOfFactorsx < mfaAuthCountDetailsx.optInt("MANDATORY_AUTH_COUNT")) {
            throw new Exception("adssp.configuration.mfa.auth_settings.mfa.mandatory.greater_than_factors");
         }

         MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", new JSONObject().put("UA_MFA_NO_OF_FACTORS", mfaNoOfFactorsx));
         setIdentityDetails(policyId, mfaAuthDetailx, "UNLOCK_ACCOUNT", "PRODUCT");
      }

      if (authSettings.has("TFA_DETAILS")) {
         logger.log(Level.INFO, "setMFASettings : Updating ADSSP login MFA details");
         JSONObject tfaAuthDetail = authSettings.optJSONObject("TFA_DETAILS");
         if (!isOnlyConfiguredAuths(tfaAuthDetail, enabledAuths)) {
            throw new Exception("adssp.configuration.mfa_settings.select_only_configured");
         }

         int tfaNoOfFactors = authSettings.optInt("PRODUCT_MFA_NO_OF_FACTORS", 1);
         if (!isSSLEnabledinAccessUrl && isAuthenticatorEnabled(tfaAuthDetail, SAML_IDP_VERIFICATION_ID)) {
            throw new Exception("adssp.configuration.mfa_settings.must_sslenabled");
         }

         if (!isSSLEnabledinAccessUrl
            && isAuthenticatorEnabled(tfaAuthDetail, DUO_VERIFICATION_ID)
            && DUOAuthenticator.getServerProps(policyId).optInt("WEB_SDK_VERSION", 2) == 4) {
            throw new Exception("adssp.configuration.mfa.duo_mfa.ssl_alert.connection_settings");
         }

         JSONObject tfaAuthCountDetails = getAuthCountDetails(tfaAuthDetail);
         if (tfaNoOfFactors > tfaAuthCountDetails.optInt("ENABLED_AUTH_COUNT") && authSettings.optBoolean("IS_LOGON_TFA_ENABLED")) {
            throw new Exception("adssp.configuration.mfa.auth_settings.mfa.factors_greater_than_enabled_auths");
         }

         if (tfaNoOfFactors < tfaAuthCountDetails.optInt("MANDATORY_AUTH_COUNT") && authSettings.optBoolean("IS_LOGON_TFA_ENABLED")) {
            throw new Exception("adssp.configuration.mfa.auth_settings.mfa.mandatory.greater_than_factors");
         }

         if (!authSettings.optBoolean("IS_LOGON_TFA_ENABLED") || tfaAuthDetail == null || tfaAuthDetail.length() <= 0) {
            tfaAuthDetail = new JSONObject();
            MFAUtil.setRequestedPCValues(policyId, "SSPSECURITY", new JSONObject().put("EXCLUDE_TFA_FOR_SAML", "0"));
         }

         JSONObject sspSecurityTableSettings = new JSONObject().put("PRODUCT_MFA_NO_OF_FACTORS", tfaNoOfFactors);
         if (tfaAuthDetail.length() == 0) {
            sspSecurityTableSettings.put("PRODUCT_MFA_PWDLESS_LOGIN", false);
         }

         MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", sspSecurityTableSettings);
         setIdentityDetails(policyId, tfaAuthDetail, "LOGIN", "PRODUCT");
      }

      if (authSettings.has("SSO_APPS_MFA_DETAILS")) {
         logger.log(Level.INFO, "setMFASettings : Updating ADSSP SSO MFA details");
         JSONObject ssoMfaAuthDetail = authSettings.optJSONObject("SSO_APPS_MFA_DETAILS");
         if (LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_SSO_MFA) && isSSLEnabledinAccessUrl) {
            if (!isOnlyConfiguredAuths(ssoMfaAuthDetail, enabledAuths)) {
               throw new Exception("adssp.configuration.mfa_settings.select_only_configured");
            }

            int ssoNoOfFactors = authSettings.optInt("SSO_APPS_MFA_NO_OF_FACTORS", 1);
            if (!isSSLEnabledinAccessUrl && isAuthenticatorEnabled(ssoMfaAuthDetail, SAML_IDP_VERIFICATION_ID)) {
               throw new Exception("adssp.configuration.mfa_settings.must_sslenabled");
            }

            if (!isSSLEnabledinAccessUrl
               && isAuthenticatorEnabled(ssoMfaAuthDetail, DUO_VERIFICATION_ID)
               && DUOAuthenticator.getServerProps(policyId).optInt("WEB_SDK_VERSION", 2) == 4) {
               throw new Exception("adssp.configuration.mfa.duo_mfa.ssl_alert.connection_settings");
            }

            JSONObject ssoAuthCountDetails = getAuthCountDetails(ssoMfaAuthDetail);
            if (ssoNoOfFactors > ssoAuthCountDetails.optInt("ENABLED_AUTH_COUNT") && authSettings.optBoolean("IS_SSO_APPS_MFA_ENABLED")) {
               throw new Exception("adssp.configuration.mfa.auth_settings.mfa.factors_greater_than_enabled_auths");
            }

            if (ssoNoOfFactors < ssoAuthCountDetails.optInt("MANDATORY_AUTH_COUNT") && authSettings.optBoolean("IS_SSO_APPS_MFA_ENABLED")) {
               throw new Exception("adssp.configuration.mfa.auth_settings.mfa.mandatory.greater_than_factors");
            }

            if (!authSettings.optBoolean("IS_SSO_APPS_MFA_ENABLED") || ssoMfaAuthDetail == null || ssoMfaAuthDetail.length() <= 0) {
               ssoMfaAuthDetail = new JSONObject();
            }

            JSONObject sspSecurityTableSettings = new JSONObject().put("SSO_APPS_MFA_NO_OF_FACTORS", ssoNoOfFactors);
            if (ssoMfaAuthDetail.length() == 0) {
               sspSecurityTableSettings.put("SSO_APPS_MFA_PWDLESS_LOGIN", false);
            }

            MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", sspSecurityTableSettings);
            setIdentityDetails(policyId, ssoMfaAuthDetail, "LOGIN", "SSO_APPLICATIONS");
         } else if (!ssoMfaAuthDetail.isEmpty()) {
            throw new Exception("adssp.common.text.license.not_free");
         }
      }

      if (authSettings.has("WIN_TFA_DETAILS")
         || authSettings.has("VPN_MFA_DETAILS")
         || authSettings.has("OWA_TFA_DETAILS")
         || authSettings.has("SECURE_LINK_MAIL_SETTINGS")) {
         if (!isSSLEnabledinAccessUrl || !isMFAModLicensed) {
            throw new Exception("adssp.license.addon_buy.endpoint_mfa");
         }

         logger.log(Level.INFO, "setMFASettings : Updating Endpoint MFA details");
         if (authSettings.has("WIN_TFA_DETAILS") && LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA)) {
            JSONObject mfaAuthDetailxx = authSettings.optJSONObject("WIN_TFA_DETAILS");
            List unsupportedAuth = Arrays.asList(WIN_TFA_UNSUPPORTED_MFA_METHODS);
            Iterator iterator = mfaAuthDetailxx.keys();

            while (iterator.hasNext()) {
               String identityId = (String)iterator.next();
               if (unsupportedAuth.contains(Long.parseLong(identityId))) {
                  throw new Exception("Not a Machine Login supported MFA factor");
               }
            }

            if (!isOnlyConfiguredAuths(mfaAuthDetailxx, enabledAuths)) {
               throw new Exception("adssp.configuration.mfa_settings.select_only_configured");
            }

            int winTfaNoOfFactors = authSettings.optInt("SYSTEM_MFA_NO_OF_FACTORS", 1);
            JSONObject winTfaAuthCountDetails = getAuthCountDetails(mfaAuthDetailxx);
            if (winTfaNoOfFactors > winTfaAuthCountDetails.optInt("ENABLED_AUTH_COUNT") && authSettings.optBoolean("IS_WIN_TFA_ENABLED")) {
               throw new Exception("adssp.configuration.mfa.auth_settings.mfa.factors_greater_than_enabled_auths");
            }

            if (winTfaNoOfFactors < winTfaAuthCountDetails.optInt("MANDATORY_AUTH_COUNT") && authSettings.optBoolean("IS_WIN_TFA_ENABLED")) {
               throw new Exception("adssp.configuration.mfa.auth_settings.mfa.mandatory.greater_than_factors");
            }

            if (!authSettings.optBoolean("IS_WIN_TFA_ENABLED") || mfaAuthDetailxx == null || mfaAuthDetailxx.length() <= 0) {
               mfaAuthDetailxx = new JSONObject();
            }

            MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", new JSONObject().put("SYSTEM_MFA_NO_OF_FACTORS", winTfaNoOfFactors));
            setIdentityDetails(policyId, mfaAuthDetailxx, "LOGON", "MACHINE");
            AgentSchedulerHandler.setCustomPropValue("WINDOWS_LOGON_TFA", mfaAuthDetailxx.length() > 0 || isMFAEnabledForAnyPolicy("LOGON", "MACHINE", null));
         }

         if (!LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA)
            && authSettings.optBoolean("IS_WIN_TFA_ENABLED")
            && authSettings.optBoolean("IS_OFFLINE_MFA_ENABLED")) {
            throw new Exception(
               MessageFormat.format(
                  rb.getString("adssp.license.addon_buy.professional_endpoint_mfa_for_feature"),
                  rb.getString("adssp.configuration.mfa.endpoint.offline_mfa.module_name")
               )
            );
         }

         if (authSettings.has("OFFLINE_MFA_DETAILS") && authSettings.has("WIN_TFA_DETAILS")) {
            JSONObject mfaAuthDetailxx = authSettings.optJSONObject("WIN_TFA_DETAILS");
            JSONObject offlineMfaAuthDetail = authSettings.optJSONObject("OFFLINE_MFA_DETAILS");
            if (!authSettings.optBoolean("IS_OFFLINE_MFA_ENABLED")
               || offlineMfaAuthDetail == null
               || offlineMfaAuthDetail.length() <= 0
               || !authSettings.optBoolean("IS_WIN_TFA_ENABLED")
               || mfaAuthDetailxx == null
               || mfaAuthDetailxx.length() <= 0) {
               offlineMfaAuthDetail = new JSONObject();
            }

            MFAUtil.setRequestedPCValues(
               policyId, "SSPOfflineMFASettings", new JSONObject().put("NO_OF_FACTORS", authSettings.optInt("OFFLINE_MFA_NO_OF_FACTORS", 1))
            );
            OfflineMFAHandler.setConfiguration(policyId, offlineMfaAuthDetail);
            AgentSchedulerHandler.setCustomPropValue(
               "OFFLINE_MFA", offlineMfaAuthDetail.length() > 0 || isMFAEnabledForAnyPolicy("OFFLINE_LOGIN", "MACHINE", null)
            );
         }

         if (!LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_VPN_MFA)
            && authSettings.optBoolean("IS_VPN_MFA_ENABLED")
            && !authSettings.has("SECURE_LINK_MAIL_SETTINGS")) {
            throw new Exception(
               MessageFormat.format(
                  rb.getString("adssp.license.addon_buy.professional_endpoint_mfa_for_feature"),
                  rb.getString("adssp.configuration.mfa.endpoint.vpn_mfa.module_name")
               )
            );
         }

         if (authSettings.has("VPN_MFA_DETAILS")) {
            JSONObject mfaAuthDetailxx = authSettings.optJSONObject("VPN_MFA_DETAILS");
            if (!isOnlyConfiguredAuths(mfaAuthDetailxx, enabledAuths)) {
               throw new Exception("adssp.configuration.mfa_settings.select_only_configured");
            }

            int vpnMfaNoOfFactors = authSettings.optInt("VPN_MFA_NO_OF_FACTORS", 1);
            JSONObject vpnMfaAuthCountDetails = getAuthCountDetails(mfaAuthDetailxx);
            if (authSettings.optBoolean("IS_VPN_MFA_ENABLED")) {
               if (authSettings.optInt("VPN_MFA_VERIFICATION_MODE", 1) == 1) {
                  if (vpnMfaNoOfFactors != vpnMfaAuthCountDetails.optInt("ENABLED_AUTH_COUNT") && authSettings.optBoolean("IS_VPN_MFA_ENABLED")) {
                     throw new Exception("adssp.configuration.tfa.auth_settings.vpn_mfa.factors_greater_than_enabled_auths");
                  }

                  Iterator iterator = mfaAuthDetailxx.keys();

                  while (iterator.hasNext()) {
                     Long authId = Long.parseLong((String)iterator.next());
                     if (!RadiusMFAHandler.isRADIUSSupportedAuth(authId) && mfaAuthDetailxx.getJSONObject(String.valueOf(authId)).getBoolean("IS_ENABLED")) {
                        throw new Exception("adssp.configuration.tfa.auth_settings.vpn_mfa.unsupported_modes");
                     }
                  }
               } else if (authSettings.optInt("VPN_MFA_VERIFICATION_MODE") == 2
                  && mfaAuthDetailxx.getJSONObject(String.valueOf(MAIL_VERIFICATION_ID)).getBoolean("IS_ENABLED")) {
                  throw new Exception("adssp.configuration.tfa.auth_settings.vpn_mfa.unsupported_modes");
               }
            }

            if (vpnMfaNoOfFactors > vpnMfaAuthCountDetails.optInt("ENABLED_AUTH_COUNT")
               && authSettings.optBoolean("IS_VPN_MFA_ENABLED")
               && authSettings.optInt("VPN_MFA_VERIFICATION_MODE", 1) == 2) {
               throw new Exception("adssp.configuration.tfa.auth_settings.vpn_mfa.factors_greater_than_enabled_auths");
            }

            if (!MailHandler.isMailConfigured() && authSettings.optBoolean("IS_VPN_MFA_ENABLED") && authSettings.optInt("VPN_MFA_VERIFICATION_MODE", 1) == 2) {
               throw new Exception("adssp.configuration.tfa.auth_settings.vpn_mfa.mailsettings_not_configured");
            }

            if (vpnMfaNoOfFactors < vpnMfaAuthCountDetails.optInt("MANDATORY_AUTH_COUNT") && authSettings.optBoolean("IS_VPN_MFA_ENABLED")) {
               throw new Exception("adssp.configuration.mfa.auth_settings.mfa.mandatory.greater_than_factors");
            }

            if (!authSettings.optBoolean("IS_VPN_MFA_ENABLED") || mfaAuthDetailxx == null || mfaAuthDetailxx.length() <= 0) {
               mfaAuthDetailxx = new JSONObject();
            }

            MFAUtil.setRequestedPCValues(
               policyId,
               "SSPSecurity",
               new JSONObject()
                  .put("VPN_MFA_NO_OF_FACTORS", vpnMfaNoOfFactors)
                  .put("VPN_MFA_VERIFICATION_MODE", authSettings.optInt("VPN_MFA_VERIFICATION_MODE", 1))
            );
            setIdentityDetails(policyId, mfaAuthDetailxx, "LOGIN", "VPN");
         }

         if (authSettings.optBoolean("IS_VPN_MFA_ENABLED")
            && authSettings.has("SECURE_LINK_MAIL_SETTINGS")
            && authSettings.optInt("VPN_MFA_VERIFICATION_MODE", 1) == 2) {
            JSONObject secureLinkNotProps = new JSONObject();
            JSONObject secureLinkMailSettings = authSettings.optJSONObject("SECURE_LINK_MAIL_SETTINGS");
            if (StringUtil.isEmpty(secureLinkMailSettings.optString("MAIL_CONTENT"))
               || !secureLinkMailSettings.optString("MAIL_CONTENT").toLowerCase().contains("%secureLink%".toLowerCase())) {
               throw new Exception("adssp.configuration.mfa.endpoint.vpn_mfa.secure_link.mandatory_macro");
            }

            secureLinkNotProps.put(Long.toString(36L), authSettings.optJSONObject("SECURE_LINK_MAIL_SETTINGS"));
            secureLinkNotProps.put("NOTIFICATION_IDS", new String[]{String.valueOf(36L)});
            MFAUtil.setPolNotVals(policyId, secureLinkNotProps);
         }

         if (!LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_OWA_MFA) && authSettings.optBoolean("IS_OWA_TFA_ENABLED")) {
            throw new Exception(
               MessageFormat.format(
                  rb.getString("adssp.license.addon_buy.professional_endpoint_mfa_for_feature"),
                  rb.getString("adssp.configuration.mfa.endpoint.owa_mfa.module_name")
               )
            );
         }

         if (authSettings.has("OWA_TFA_DETAILS")) {
            JSONObject mfaAuthDetailxxx = authSettings.optJSONObject("OWA_TFA_DETAILS");
            if (!isOnlyConfiguredAuths(mfaAuthDetailxxx, enabledAuths)) {
               throw new Exception("adssp.configuration.mfa_settings.select_only_configured");
            }

            int owaMfaNoOfFactors = authSettings.optInt("OWA_MFA_NO_OF_FACTORS", 1);
            JSONObject owaMfaAuthCountDetails = getAuthCountDetails(mfaAuthDetailxxx);
            if (owaMfaNoOfFactors > owaMfaAuthCountDetails.optInt("ENABLED_AUTH_COUNT") && authSettings.optBoolean("IS_OWA_TFA_ENABLED")) {
               throw new Exception("adssp.configuration.mfa.auth_settings.mfa.factors_greater_than_enabled_auths");
            }

            if (owaMfaNoOfFactors < owaMfaAuthCountDetails.optInt("MANDATORY_AUTH_COUNT") && authSettings.optBoolean("IS_OWA_TFA_ENABLED")) {
               throw new Exception("adssp.configuration.mfa.auth_settings.mfa.mandatory.greater_than_factors");
            }

            if (!authSettings.optBoolean("IS_OWA_TFA_ENABLED") || mfaAuthDetailxxx == null || mfaAuthDetailxxx.length() <= 0) {
               mfaAuthDetailxxx = new JSONObject();
            }

            MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", new JSONObject().put("OWA_MFA_NO_OF_FACTORS", owaMfaNoOfFactors));
            setIdentityDetails(policyId, mfaAuthDetailxxx, "LOGIN", "OWA");
         }
      }

      if (!authSettings.has("SECURE_LINK_MAIL_SETTINGS")) {
         handleSmartCardClientAuth(policyId, isSSLEnabled, responseObject);
      }

      HttpSession session = request.getSession();
      if (session.getAttribute("ENROLLMENT_TOKEN") != null) {
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         if (EnrollmentHandler.isEnrollmentEnabled(enrollmentToken.getPolicyId(), enrollmentToken.getLoginId())) {
            enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject);
            session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
         } else {
            session.removeAttribute("ENROLLMENT_TOKEN");
         }
      } else if (session.getAttribute("POLICY_ID") != null) {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Long technicianPolicyId = (Long)session.getAttribute("POLICY_ID");
         if (EnrollmentHandler.isEnrollmentEnabled(technicianPolicyId, loginId)) {
            EnrollmentToken prodEnrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, technicianPolicyId, requestObject);
            session.setAttribute("ENROLLMENT_TOKEN", prodEnrollmentToken);
         }
      }

      setDataForDeprecatedMFATable(policyId);
   }

   public static Boolean isOnlyConfiguredAuths(JSONObject authDetails, List enabledAuths) {
      Iterator iterator = authDetails.keys();

      while (iterator.hasNext()) {
         Long authId = Long.parseLong((String)iterator.next());
         if (!enabledAuths.contains(authId)) {
            return false;
         }
      }

      return true;
   }

   public static JSONObject getAuthCountDetails(JSONObject authDetails) {
      JSONObject authCountDetails = new JSONObject();
      int enabledAuthCount = 0;
      int mandatoryAuthCount = 0;
      Iterator iterator = authDetails.keys();

      while (iterator.hasNext()) {
         String identityId = (String)iterator.next();
         JSONObject jsonObject = authDetails.getJSONObject(identityId);
         if (jsonObject.optBoolean("IS_ENABLED") && jsonObject.optBoolean("IS_MANDATORY")) {
            mandatoryAuthCount++;
         }

         if (jsonObject.optBoolean("IS_ENABLED")) {
            enabledAuthCount++;
         }
      }

      authCountDetails.put("ENABLED_AUTH_COUNT", enabledAuthCount);
      authCountDetails.put("MANDATORY_AUTH_COUNT", mandatoryAuthCount);
      return authCountDetails;
   }

   public static void getTFASettings(Long policyId, JSONObject requestObject, JSONObject responseObject, boolean checkNonSup) throws Exception {
      JSONArray tfaDetails = getIdentityDetails(policyId, requestObject, checkNonSup, "LOGIN", "PRODUCT", false);
      responseObject.put("IS_LOGON_TFA_ENABLED", getIdentityDetails(policyId, requestObject, checkNonSup, "LOGIN", "PRODUCT", true).length() > 0);
      responseObject.put("TFA_DETAILS", tfaDetails);
      JSONArray ssoMfaDetails = getIdentityDetails(policyId, requestObject, checkNonSup, "LOGIN", "SSO_APPLICATIONS", false);
      responseObject.put("IS_SSO_APPS_MFA_ENABLED", getIdentityDetails(policyId, requestObject, checkNonSup, "LOGIN", "SSO_APPLICATIONS", true).length() > 0);
      responseObject.put("SSO_APPS_MFA_DETAILS", ssoMfaDetails);
      responseObject.put("IS_SSO_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_SSO_MFA));
   }

   public static void getWinTFASettings(Long policyId, JSONObject requestObject, JSONObject responseObject, boolean checkNonSup) throws Exception {
      JSONArray tfaDetails = getIdentityDetails(policyId, requestObject, checkNonSup, "LOGON", "MACHINE", false);
      responseObject.put("IS_WIN_TFA_ENABLED", getIdentityDetails(policyId, requestObject, checkNonSup, "LOGON", "MACHINE", true).length() > 0);
      responseObject.put("WIN_TFA_DETAILS", tfaDetails);
      responseObject.put("IS_WIN_TFA_ENABLED_OTHER_POLICY", isMFAEnabledForAnyPolicy("LOGON", "MACHINE", policyId));
      if (!PolicyHandler.isLocalUserPolicyID(policyId)) {
         JSONArray vpnMfaDetails = RadiusMFAHandler.getRadiusMfaConfiguration(policyId, requestObject, checkNonSup, true);
         responseObject.put("IS_VPN_MFA_ENABLED", vpnMfaDetails.length() > 0);
         vpnMfaDetails = RadiusMFAHandler.getRadiusMfaConfiguration(policyId, requestObject, checkNonSup, false);
         responseObject.put("VPN_MFA_DETAILS", vpnMfaDetails);
         JSONArray owaMfaDetails = OWAMFAHandler.getOWAMfaConfiguration(policyId, requestObject, checkNonSup, true);
         responseObject.put("IS_OWA_TFA_ENABLED", owaMfaDetails.length() > 0);
         owaMfaDetails = OWAMFAHandler.getOWAMfaConfiguration(policyId, requestObject, checkNonSup, false);
         responseObject.put("OWA_TFA_DETAILS", owaMfaDetails);
      }

      JSONArray offlineAuthDetails = OfflineMFAHandler.getConfiguration(policyId, requestObject, checkNonSup, true);
      responseObject.put("IS_OFFLINE_MFA_ENABLED", offlineAuthDetails.length() > 0);
      offlineAuthDetails = OfflineMFAHandler.getConfiguration(policyId, requestObject, checkNonSup, false);
      responseObject.put("OFFLINE_MFA_DETAILS", offlineAuthDetails);
      String domainName = DomainHandler.getDomainNameFromPolicyId(policyId);
      domainName = CommonUtil.isLocalUserDomain(domainName) ? null : domainName;
      responseObject.put(
         "IS_OFFLINE_MFA_UNSUPPORTED_AGENT_PRESENT",
         LogonAgentUtils.isUnsupportedAgentPresent("WINDOWS", "6.3", domainName) || LogonAgentUtils.isUnsupportedAgentPresent("MAC", "3.0", domainName)
      );
      responseObject.put("IS_LOCAL_USER_OFFLINE_MFA_UNSUPPORTED_AGENT_PRESENT", LogonAgentUtils.isUnsupportedAgentPresent("WINDOWS", "6.3", domainName));
      responseObject.put(
         "IS_WIN_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA)
      );
      responseObject.put("IS_OWA_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_OWA_MFA));
      responseObject.put("IS_VPN_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_VPN_MFA));
      responseObject.put(
         "IS_OFFLINE_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA)
      );
   }

   public static boolean isMFAEnabledForAnyPolicy(String moduleName, String endpointName, Long excludePolicyId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), true, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAUtil.getMFAAccessModuleId(moduleName, endpointName), 0));
         if (excludePolicyId != null) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), excludePolicyId, 1));
         }

         DataObject dataObject = CommonUtil.getPersistence().get("SSPMFASettings", criteria);
         return !dataObject.isEmpty();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: isMFAEnabledForAnyPolicy : Exception - ", (Throwable)var5);
         return false;
      }
   }

   public static boolean isMFAEnabledForPolicy(String moduleName, String endpointName, Long policyId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), true, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), policyId, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAUtil.getMFAAccessModuleId(moduleName, endpointName), 0));
         return DBUtil.isRowExist("SSPMFASettings", criteria);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: isMFAEnabledForPolicy : Exception - ", (Throwable)var4);
         return false;
      }
   }

   public static boolean isMFAEnabledForPolicy(String moduleName, String endpointName, String[] policyIds) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), true, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAUtil.getMFAAccessModuleId(moduleName, endpointName), 0));
         if (policyIds.length != 0) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), policyIds, 8));
         }

         return DBUtil.isRowExist("SSPMFASettings", criteria);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: isMFAEnabledForPolicy : Exception - ", (Throwable)var4);
         return false;
      }
   }

   public static void addAuthenticatorRows(Long policyId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();

         try {
            Row authRow = new Row("SSPMFASettings");
            authRow.set("POLICY_ID", policyId);
            authRow.set("MODULE_ID", MFAConstants.MFAAccessModule.RESET_MODULE_ID);
            authRow.set("PRIORITY", 1L);
            authRow.set("AUTHENTICATOR_ID", SQA_VERIFICATION_ID);
            authRow.set("IS_ENABLED", true);
            authRow.set("IS_MANDATORY", false);
            dataObject.addRow(authRow);
            authRow = new Row("SSPMFASettings");
            authRow.set("POLICY_ID", policyId);
            authRow.set("MODULE_ID", MFAConstants.MFAAccessModule.UNLOCK_MODULE_ID);
            authRow.set("PRIORITY", 1L);
            authRow.set("AUTHENTICATOR_ID", SQA_VERIFICATION_ID);
            authRow.set("IS_ENABLED", true);
            authRow.set("IS_MANDATORY", false);
            dataObject.addRow(authRow);
         } catch (Exception var8) {
            logger.log(Level.SEVERE, "MFAConfigurationHandler :: addAuthenticatorRows : Exception -", (Throwable)var8);
         }

         JSONObject authenticatorDetails = getAuthenticatorDetails();

         for (Long i = 1L; i <= 20L; i = i + 1L) {
            try {
               JSONObject authDetails = authenticatorDetails.optJSONObject(i.toString());
               Row authRow = new Row("SSPEnrollmentSettings");
               authRow.set("POLICY_ID", policyId);
               authRow.set("PRIORITY", authDetails.optLong("PRIORITY"));
               authRow.set("AUTHENTICATOR_ID", i);
               authRow.set("IS_ENABLED", i.equals(SQA_VERIFICATION_ID));
               authRow.set("IS_MANDATORY", false);
               dataObject.addRow(authRow);
            } catch (Exception var7) {
               logger.log(Level.SEVERE, "Exception in addAuthenticatorRows", (Throwable)var7);
               logger.log(Level.SEVERE, "Error in adding auth in Enrollment Table. Auth Id - " + i);
            }
         }

         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: addAuthenticatorRows : Exception - ", (Throwable)var9);
      }
   }

   public static void prePopulateDataFromRequest(HttpServletRequest request, JSONObject requestObject, JSONObject responseObject, File uploadMetadataFile) throws Exception {
      String errMsg = null;

      try {
         if (request.getParameter("SAML_IDP_CONFIG") != null) {
            JSONObject requestSAMLParams = new JSONObject(request.getParameter("SAML_IDP_CONFIG"));
            if (uploadMetadataFile != null
               && (
                  !requestSAMLParams.has("ISSUER_URL")
                     || "".equals(requestSAMLParams.optString("ISSUER_URL", null))
                     || !requestSAMLParams.has("LOGIN_URL")
                     || "".equals(requestSAMLParams.optString("ISSUER_URL", null))
                     || !requestSAMLParams.has("PUBLIC_KEY")
                     || "".equals(requestSAMLParams.optString("ISSUER_URL", null))
               )) {
               String sp_metadata = SecurityUtil.getFileAsString(uploadMetadataFile);
               JSONObject parsedIDPmetadata = SSOSAMLMetaDataUtil.parseIDPMetadataFile(sp_metadata);
               if (!parsedIDPmetadata.has("LOGIN_URL") || !parsedIDPmetadata.has("ISSUER") || !parsedIDPmetadata.has("CERTIFICATE")) {
                  throw new Exception("adssp_login_tfa_alert_saml_metadata_file_invalid");
               }

               String publicKey = "-----BEGIN CERTIFICATE-----" + parsedIDPmetadata.optString("CERTIFICATE", null) + "-----END CERTIFICATE-----";
               requestSAMLParams.put("ISSUER_URL", parsedIDPmetadata.optString("ISSUER", null));
               requestSAMLParams.put("LOGIN_URL", parsedIDPmetadata.optString("LOGIN_URL", null));
               requestSAMLParams.put("PUBLIC_KEY", publicKey);
               if (parsedIDPmetadata.has("LOGOUT_URL")) {
                  requestSAMLParams.put("LOGOUT_URL", parsedIDPmetadata.optString("LOGOUT_URL", null));
               } else if (requestObject.has("LOGOUT_URL")) {
                  requestSAMLParams.put("LOGOUT_URL", requestObject.optString("LOGOUT_URL", null));
               }
            }

            String[] samlIDPProps = new String[]{
               "AUTHENTICATOR_ID",
               "policyId",
               "isSAMLValuesChanged",
               "IDP_AUTHENTICATOR_ID",
               "IDP_PROVIDER_LOGO_PATH",
               "IDP_PROVIDER_LOGO_NAME",
               "IDP_PROVIDER_NAME",
               "ISSUER_URL",
               "LOGIN_URL",
               "LOGOUT_URL",
               "PUBLIC_KEY",
               "AUTH_CONFIG_ID",
               "URL_CONFIG_ID",
               "AUTH_MODE_NAME",
               "CONFIG_ID",
               "SAML_LOGOUT_REQ_SIGNED",
               "SAML_LOGOUT_RES_SIGNED",
               "UPDATE_AUTH_CONFIG_ID",
               "SAML_AUTHN_CONTEXT",
               "SAML_REQUEST_SIGNED",
               "SAML_RESPONSE_SIGNED",
               "SAML_ASSERTION_SIGNED",
               "ASSERTION_SIG_ALG",
               "SAML_ASSERTION_ENCRYPTED",
               "ENCRYPTION_CERT_SELECTED",
               "SAML_SLO_ENABLED",
               "CA_SIGNED_PUBLIC_KEY",
               "CA_SIGNED_PRIVATE_KEY",
               "CA_SIGNED_PUBLIC_KEY_FILE_NAME",
               "CA_SIGNED_PRIVATE_KEY_FILE_NAME"
            };
            int samlDPPropsLength = samlIDPProps.length;

            for (int i = 0; i < samlDPPropsLength; i++) {
               if (requestSAMLParams.has(samlIDPProps[i]) && !"".equals(requestSAMLParams.optString(samlIDPProps[i], null))) {
                  requestObject.put(samlIDPProps[i], requestSAMLParams.optString(samlIDPProps[i], null));
               }
            }

            errMsg = SAMLIDPAuthHandler.validateSAMLConfigParams(requestObject);
            if (!StringUtil.isEmpty(errMsg)) {
               throw new Exception(errMsg);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: prePopulateDataFromRequest : Exception - ", (Throwable)var9);
         if (errMsg != null) {
            responseObject.put("eSTATUS", errMsg);
         } else {
            responseObject.put("eSTATUS", "adssp_login_tfa_alert_saml_metadata_file_invalid");
         }

         throw var9;
      }
   }

   public static void updateParams(JSONObject requestObject, JSONObject responseObject) throws Exception {
      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
         if (requestObject.has("policyId")) {
            Long policyId = requestObject.getLong("policyId");
            Long verificationId = requestObject.getLong("AUTHENTICATOR_ID");
            if (!PolicyHandler.isPolicyPresent(policyId)) {
               responseObject.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
               responseObject.put("RELOAD", true);
            } else if (verificationId > 0L && verificationId <= 20L) {
               if (RSA_VERIFICATION_ID == verificationId && ClusterUtil.isClusteringEnabled() && !ClusterUtil.isFileUpdateAllowed()) {
                  responseObject.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.file_update_not_allowed"));
                  return;
               }

               addIdentityDetail(policyId, verificationId);
               JSONObject authenticatorDetail = getAuthenticatorDetails().getJSONObject(Long.toString(verificationId));
               MultiFactAuthenticatorInterface mfaObject = (MultiFactAuthenticatorInterface)Class.forName(
                     authenticatorDetail.optString("AUTHENTICATOR_CLASS", null)
                  )
                  .getConstructor(null)
                  .newInstance(null);
               if (mfaObject.setConfiguration(policyId, requestObject, responseObject)) {
                  boolean isVerificationEnabled = !requestObject.has("IS_ENABLED") || requestObject.optBoolean("IS_ENABLED");
                  JSONArray enabledModes = isAuthEnabled(policyId, verificationId);
                  if (!isVerificationEnabled && enabledModes != null) {
                     String errorStatus = rb.getString("adssp.config.selfservice.identity_ver.status.cannot_disable_one_mode") + " ";
                     int noOfEnabledModes = enabledModes.length();
                     if (noOfEnabledModes > 1) {
                        for (int i = 0; i < noOfEnabledModes - 1; i++) {
                           errorStatus = errorStatus
                              + rb.getString(enabledModes.getString(i))
                              + (i < noOfEnabledModes - 2 ? ", " : " and " + rb.getString(enabledModes.getString(i + 1)) + ".");
                        }
                     } else if (noOfEnabledModes == 1) {
                        errorStatus = errorStatus + rb.getString(enabledModes.getString(0)) + ".";
                     }

                     responseObject.put("eSTATUS", errorStatus);
                     return;
                  }

                  updateIdentityDetail(policyId, verificationId, "SSPEnrollmentSettings", isVerificationEnabled);
                  JSONObject authenticatorDetails = getAuthenticatorDetails();
                  authenticatorDetails.getJSONObject(Long.toString(CUSTOM_TOTP_AUTH_VERIFICATION_ID))
                     .put("AUTHENTICATOR_DISPLAY_NAME", "adssp.domain.enrollment.custom_totp_auth.heading");
                  String authFactorName = rb.getString(
                     authenticatorDetails.getJSONObject(verificationId.toString()).optString("AUTHENTICATOR_DISPLAY_NAME", null)
                  );
                  String statusString = rb.getString("adssp.common.text.configured");
                  Boolean isLocalUserPolicy = PolicyHandler.isLocalUserPolicyID(policyId);
                  String statusMessage;
                  if (Arrays.asList(
                        AUTHENTICATOR_VERIFICATION_ID,
                        MS_AUTH_VERIFICATION_ID,
                        ZOHO_ONE_AUTH_VERIFICATION_ID,
                        RSA_VERIFICATION_ID,
                        PN_VERIFICATION_ID,
                        FINGER_PRINT_VERIFICATION_ID,
                        QR_CODE_VERIFICATION_ID,
                        TOTP_VERIFICATION_ID,
                        SMART_CARD_VERIFICATION_ID
                     )
                     .contains(verificationId)) {
                     statusString = isVerificationEnabled ? rb.getString("ads.common.text.enabled") : rb.getString("adssp.admin.common.text.disabled");
                     statusMessage = MessageFormat.format(
                           rb.getString("adssp.config.selfservice.identity_ver.status.success_update"), authFactorName, statusString
                        )
                        + (
                           isVerificationEnabled
                              ? (
                                 isLocalUserPolicy
                                    ? " "
                                       + rb.getString("adssp.configuration.selfservice.mfa.local_user_mfa.identity_ver.status.success_update.associate_auth")
                                    : " " + rb.getString("adssp.config.selfservice.identity_ver.status.success_update.associate_auth")
                              )
                              : ""
                        );
                     if (verificationId == RSA_VERIFICATION_ID && 1 == requestObject.optInt("INTEGRATION_TYPE")) {
                        Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), policyId, 0);
                        criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), RSA_VERIFICATION_ID, 0));
                        Long configuredId = (Long)DBUtil.getColumnValue("SSPAuthConfigVsPolicies", "CONFIG_ID", criteria);
                        updateSDConfInCluster(configuredId);
                     }
                  } else {
                     statusMessage = MessageFormat.format(
                           rb.getString("adssp.config.selfservice.identity_ver.status.success_update"), authFactorName, statusString
                        )
                        + " "
                        + (
                           isLocalUserPolicy
                              ? rb.getString("adssp.configuration.selfservice.mfa.local_user_mfa.identity_ver.status.success_update.associate_auth")
                              : rb.getString("adssp.config.selfservice.identity_ver.status.success_update.associate_auth")
                        );
                  }

                  responseObject.put("sSTATUS", statusMessage);
               } else if (responseObject.has("messageType")) {
                  responseObject.put("eSTATUS", responseObject.optString("statusMessage", "adssp.common.text.failure"));
               }
            }
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: updateParams : Exception - ", (Throwable)var16);
         responseObject.put("eSTATUS", var16.getMessage());
      }
   }

   public static void updateSDConfInCluster(Long configId) {
      try (FileInputStream inputStream = new FileInputStream(System.getProperty("server.dir") + File.separator + "bin" + File.separator + "sdconf.rec")) {
         if (ClusterUtil.isClusteringEnabledAndActive()) {
            ClusterManager.getInstance().lock("UPDATE_SDCONF");
            byte[] bytes = new byte[inputStream.available()];
            inputStream.read(bytes);
            HashMap<String, Object> data = ClusterUtil.constructData("UPDATE_FILES");
            HashMap<String, byte[]> files = new HashMap<>();
            byte[] rsaAPIPropsBytes = FileUtil.getFileContentAsBytes(
               RSAAuthenticator.RSA_SDK_PROPS_PATH_PREFIX + configId + ".properties", FileUtil.WHITE_LISTED_FILE_PATHS.RSA_SDK
            );
            byte[] sdConfBytes = FileUtil.getFileContentAsBytes(
               RSAAuthenticator.RSA_SDCONF_PATH_PREFIX + configId + ".rec", FileUtil.WHITE_LISTED_FILE_PATHS.RSA_SDK
            );
            files.put(RSAAuthenticator.RSA_SDK_PROPS_PATH_PREFIX + configId + ".properties", rsaAPIPropsBytes);
            files.put(RSAAuthenticator.RSA_SDCONF_PATH_PREFIX + configId + ".rec", sdConfBytes);
            data.put("FILES", files);
            ClusterManager.getInstance().sendMessage(data, (List)null, -1L);
         }
      } catch (FileNotFoundException var28) {
         logger.log(Level.INFO, "sdconf dont exists, hence not copying");
      } catch (Exception var29) {
         logger.log(Level.INFO, "Error copying sdconf file to cluster", (Throwable)var29);
      } finally {
         if (ClusterUtil.isClusteringEnabledAndActive()) {
            ClusterManager.getInstance().unlock("UPDATE_SDCONF");
         }
      }
   }

   public static Hashtable<String, List<Long>> getConfiguredAuthDetails(Long policyId) {
      Hashtable<String, List<Long>> configurationDetails = new Hashtable<>();
      List<Long> enabledVerifications = new ArrayList<>();
      List<Long> mandatoryVerifications = new ArrayList<>();
      Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPEnrollmentSettings"));
         Criteria cri = new Criteria(Column.getColumn("SSPEnrollmentSettings", "POLICY_ID"), policyId, 0);
         List<SortColumn> sortColumn = new ArrayList<>();
         sortColumn.add(new SortColumn("SSPEnrollmentSettings", "IS_MANDATORY", false));
         sortColumn.add(new SortColumn("SSPEnrollmentSettings", "PRIORITY", true));
         selectQuery.setCriteria(cri);
         selectQuery.addSortColumns(sortColumn);
         selectQuery.addSelectColumn(Column.getColumn("SSPEnrollmentSettings", "*"));
         DataObject dataObj = DBUtil.getPersistence().get(selectQuery);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("SSPEnrollmentSettings");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long verificationId = (Long)r.get("AUTHENTICATOR_ID");
               boolean isEnabled = (Boolean)r.get("IS_ENABLED");
               if (verificationId.equals(MAIL_VERIFICATION_ID)) {
                  isEnabled = MailHandler.isMailConfigured();
               } else if (verificationId.equals(SMS_VERIFICATION_ID)) {
                  isEnabled = SMSHandler.isSMSConfigured();
               } else if (verificationId.equals(SQA_VERIFICATION_ID)) {
                  isEnabled = true;
               }

               if (isEnabled) {
                  enabledVerifications.add(verificationId);
                  if (!verificationId.equals(RADIUS_VERIFICATION_ID)
                     && !verificationId.equals(RSA_VERIFICATION_ID)
                     && !verificationId.equals(SAML_IDP_VERIFICATION_ID)
                     && !verificationId.equals(AD_SQA_VERIFICATION_ID)
                     && !verificationId.equals(AZURE_NPS_MFA_VERIFICATION_ID)
                     && (!verificationId.equals(CUSTOM_TOTP_AUTH_VERIFICATION_ID) || !isHardwareToken)
                     && (Boolean)r.get("IS_MANDATORY")) {
                     mandatoryVerifications.add(verificationId);
                  }
               }
            }
         }

         configurationDetails.put("ENABLED_AUTHS", enabledVerifications);
         configurationDetails.put("MANDATORY_AUTHS", mandatoryVerifications);
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getConfiguredAuthDetails : Exception - ", (Throwable)var13);
      }

      return configurationDetails;
   }

   public static boolean isConfigured(Long... authId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentSettings", "AUTHENTICATOR_ID"), authId, 8);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPEnrollmentSettings", "IS_ENABLED"), true, 0));
         return !CommonUtil.getPersistence().get("SSPEnrollmentSettings", criteria).isEmpty();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: isConfigured : Exception - ", (Throwable)var2);
         return false;
      }
   }

   public static JSONArray getIdentityDetails(Long policyId, JSONObject requestObject, boolean checkNonSup, String tableName, boolean getOnlyEnabled) {
      JSONArray identDetails = new JSONArray();
      Hashtable<String, List<Long>> configuredAuths = getConfiguredAuthDetails(policyId);

      try {
         List<Long> enabledAuths = configuredAuths.get("ENABLED_AUTHS");
         List<Long> mandatoryAuths = configuredAuths.get("MANDATORY_AUTHS");
         Boolean isNativeApp = requestObject.optBoolean("IS_NATIVE_APP") && !requestObject.optBoolean("SKIP_NATIVE_CHECK");
         List<String> nonSupList = CommonUtil.jsonArrayToArrayList(requestObject.optJSONArray("NON_SUPPORTED_LIST"));
         List<Long> unsupportedMobileEnrollMethods = new ArrayList<>(Arrays.asList(UNSUPPORTED_MOBILE_ENROLL_METHODS));
         Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);
         if (isHardwareToken) {
            unsupportedMobileEnrollMethods.add(CUSTOM_TOTP_AUTH_VERIFICATION_ID);
         }

         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tableName));
         Criteria cri = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn(tableName, "AUTHENTICATOR_ID"), enabledAuths.toArray(), 8));
         selectQuery.setCriteria(cri);
         List<SortColumn> sortColumn = new ArrayList<>();
         sortColumn.add(new SortColumn(tableName, "IS_MANDATORY", false));
         sortColumn.add(new SortColumn(tableName, "PRIORITY", true));
         selectQuery.addSortColumns(sortColumn);
         selectQuery.addSelectColumn(Column.getColumn(tableName, "AUTHENTICATOR_ID"));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "PRIORITY"));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "IS_ENABLED"));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "IS_MANDATORY"));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "POLICY_ID"));
         DataObject dataObj = DBUtil.getPersistence().get(selectQuery);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows(tableName);

            while (it.hasNext()) {
               JSONObject json = new JSONObject();
               Row r = (Row)it.next();
               if ((Boolean)r.get("IS_ENABLED")) {
                  Long verificationId = (Long)r.get("AUTHENTICATOR_ID");
                  json.put("AUTHENTICATOR_ID", verificationId);
                  json.put("PRIORITY", r.get("PRIORITY"));
                  json.put("IS_ENABLED", r.get("IS_ENABLED"));
                  json.put(
                     "IS_MANDATORY",
                     (unsupportedMobileEnrollMethods.contains(verificationId) || mandatoryAuths.contains(verificationId))
                        && (!checkNonSup || nonSupList == null || !nonSupList.contains(verificationId.toString()))
                        && (Boolean)r.get("IS_MANDATORY")
                  );
                  if (!isNativeApp || !verificationId.equals(AD_SQA_VERIFICATION_ID) || requestObject.optBoolean("IS_NATIVE_ADSQA_SUPPORT")) {
                     identDetails.put(json);
                     enabledAuths.remove(verificationId);
                  }
               }
            }
         }

         if (!getOnlyEnabled && enabledAuths.size() > 0) {
            for (Long authId : enabledAuths) {
               JSONObject json = new JSONObject();
               json.put("AUTHENTICATOR_ID", authId);
               json.put("IS_ENABLED", false);
               json.put("IS_MANDATORY", false);
               identDetails.put(json);
            }
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getIdentityDetails : Exception - ", (Throwable)var21);
      }

      return identDetails;
   }

   public static JSONArray getIdentityDetails(
      Long policyId, JSONObject requestObject, boolean checkNonSup, String moduleName, String endpointName, boolean getOnlyEnabled
   ) {
      logger.fine("Entering method: getIdentityDetails");
      JSONArray identDetails = new JSONArray();
      Hashtable<String, List<Long>> configuredAuths = getConfiguredAuthDetails(policyId);

      try {
         List<Long> enabledAuths = configuredAuths.get("ENABLED_AUTHS");
         List<Long> mandatoryAuths = configuredAuths.get("MANDATORY_AUTHS");
         Boolean isNativeApp = requestObject.optBoolean("IS_NATIVE_APP") && !requestObject.optBoolean("SKIP_NATIVE_CHECK");
         List<String> nonSupList = CommonUtil.jsonArrayToArrayList(requestObject.optJSONArray("NON_SUPPORTED_LIST"));
         List<Long> unsupportedMobileEnrollMethods = new ArrayList<>(Arrays.asList(UNSUPPORTED_MOBILE_ENROLL_METHODS));
         Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);
         if (isHardwareToken) {
            unsupportedMobileEnrollMethods.add(CUSTOM_TOTP_AUTH_VERIFICATION_ID);
         }

         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPMFASettings"));
         Join join1 = new Join(
            Table.getTable("SSPMFASettings"), Table.getTable("SSPMFAEndpointModule"), new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 2
         );
         Join join2 = new Join(
            Table.getTable("SSPMFAEndpointModule"), Table.getTable("SSPMFAEndpoint"), new String[]{"ENDPOINT_ID"}, new String[]{"ENDPOINT_ID"}, 2
         );
         Criteria mfaModuleIdCrit = new Criteria(Column.getColumn("SSPMFAEndpoint", "ENDPOINT_NAME"), endpointName, 0);
         mfaModuleIdCrit = mfaModuleIdCrit.and(new Criteria(Column.getColumn("SSPMFAEndpointModule", "MODULE_NAME"), moduleName, 0));
         Criteria cri = new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"), enabledAuths.toArray(), 8));
         selectQuery.addJoin(join1);
         selectQuery.addJoin(join2);
         selectQuery.setCriteria(mfaModuleIdCrit.and(cri));
         List<SortColumn> sortColumn = new ArrayList<>();
         sortColumn.add(new SortColumn("SSPMFASettings", "IS_MANDATORY", false));
         sortColumn.add(new SortColumn("SSPMFASettings", "PRIORITY", true));
         selectQuery.addSortColumns(sortColumn);
         selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "PRIORITY"));
         selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "IS_ENABLED"));
         selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "IS_MANDATORY"));
         selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "POLICY_ID"));
         DataObject dataObj = DBUtil.getPersistence().get(selectQuery);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("SSPMFASettings");

            while (it.hasNext()) {
               JSONObject json = new JSONObject();
               Row r = (Row)it.next();
               if ((Boolean)r.get("IS_ENABLED")) {
                  Long verificationId = (Long)r.get("AUTHENTICATOR_ID");
                  json.put("AUTHENTICATOR_ID", verificationId);
                  json.put("PRIORITY", r.get("PRIORITY"));
                  json.put("IS_ENABLED", r.get("IS_ENABLED"));
                  json.put(
                     "IS_MANDATORY",
                     (unsupportedMobileEnrollMethods.contains(verificationId) || mandatoryAuths.contains(verificationId))
                        && (!checkNonSup || nonSupList == null || !nonSupList.contains(verificationId.toString()))
                        && (Boolean)r.get("IS_MANDATORY")
                  );
                  if (!isNativeApp || !verificationId.equals(AD_SQA_VERIFICATION_ID) || requestObject.optBoolean("IS_NATIVE_ADSQA_SUPPORT")) {
                     identDetails.put(json);
                     enabledAuths.remove(verificationId);
                  }
               }
            }
         }

         if (!getOnlyEnabled && enabledAuths.size() > 0) {
            for (Long authId : enabledAuths) {
               JSONObject json = new JSONObject();
               json.put("AUTHENTICATOR_ID", authId);
               json.put("IS_ENABLED", false);
               json.put("IS_MANDATORY", false);
               identDetails.put(json);
            }
         }
      } catch (Exception var28) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getIdentityDetails : Exception - ", (Throwable)var28);
      } finally {
         logger.fine("Exiting method: getIdentityDetails");
      }

      return identDetails;
   }

   public static List getEnabledAuthIdList(Long policyId, String moduleName, String endpointName, List enabledAuths, Boolean isMandatory) {
      List enabledList = new ArrayList();
      Boolean isEnrollmentTable = moduleName.equalsIgnoreCase("SSPEnrollmentSettings");
      String tableName = isEnrollmentTable ? "SSPEnrollmentSettings" : "SSPMFASettings";

      try {
         Criteria cri = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn(tableName, "AUTHENTICATOR_ID"), enabledAuths.toArray(), 8));
         cri = cri.and(new Criteria(Column.getColumn(tableName, "IS_ENABLED"), true, 0));
         if (!isEnrollmentTable) {
            cri = cri.and(new Criteria(Column.getColumn(tableName, "MODULE_ID"), MFAUtil.getMFAAccessModuleId(moduleName, endpointName), 0));
         }

         if (isMandatory) {
            cri = cri.and(new Criteria(Column.getColumn(tableName, "IS_MANDATORY"), true, 0));
         }

         enabledList = DBUtil.getColumnValues(tableName, "AUTHENTICATOR_ID", cri);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getEnabledAuthIdList : Exception - ", (Throwable)var9);
      }

      return enabledList;
   }

   public static void checkAuthenticatorAllowed(Long policyId, JSONArray authIds, List enabledAuths) throws Exception {
      for (int i = 0; i < authIds.length(); i++) {
         Long authId = authIds.optLong(i);
         if (!LicenseComponentUtil.isAuthenticatorLicensed(authId, policyId)) {
            throw new ADSSPException("adssp.configuration.mfa.authenticators_enabled_required_professional_license");
         }

         if (!enabledAuths.contains(authId)) {
            throw new Exception("adssp.configuration.mfa_settings.select_only_configured");
         }
      }
   }

   public static void setMandatory(Long policyId, JSONArray authIds, String tableName, boolean update) {
      try {
         Criteria cri = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, cri);
         Iterator iterator = dataObject.getRows(tableName);
         List authList = CommonUtil.jsonArrayToArrayList(authIds);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            boolean addMandatory = authList.contains(Integer.parseInt(row.get("AUTHENTICATOR_ID").toString()));
            if (addMandatory) {
               row.set("IS_ENABLED", addMandatory);
            }

            if (!update || addMandatory) {
               row.set("IS_MANDATORY", addMandatory);
            }

            dataObject.updateRow(row);
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: setMandatory : Exception - ", (Throwable)var10);
      }
   }

   public static void setAuthDetails(Long policyId, Long authId, Boolean isEnabled, Boolean isMandatory) {
      try {
         Criteria cri = new Criteria(Column.getColumn("SSPEnrollmentSettings", "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn("SSPEnrollmentSettings", "AUTHENTICATOR_ID"), authId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPEnrollmentSettings", cri);
         Iterator iterator = dataObject.getRows("SSPEnrollmentSettings");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            if (isMandatory != null) {
               row.set("IS_MANDATORY", isMandatory);
            }

            if (isEnabled != null) {
               row.set("IS_ENABLED", isEnabled);
            }

            dataObject.updateRow(row);
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: setAuthDetails : Exception - ", (Throwable)var8);
      }
   }

   public static void setIdentityDetails(Long policyId, JSONObject json, String moduleName, String endpointName) throws Exception {
      Iterator iterator = json.keys();

      while (iterator.hasNext()) {
         String identityId = (String)iterator.next();
         JSONObject jsonObject = json.getJSONObject(identityId);
         Long verificationId = Long.parseLong(identityId);
         if (jsonObject.optBoolean("IS_ENABLED") && !LicenseComponentUtil.isAuthenticatorLicensed(verificationId, policyId)) {
            throw new ADSSPException("adssp.configuration.mfa.authenticators_enabled_required_professional_license");
         }
      }

      try {
         int moduleId = MFAUtil.getMFAAccessModuleId(moduleName, endpointName);
         Criteria cri = new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), moduleId, 0));
         CommonUtil.getPersistence().delete(cri);
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         iterator = json.keys();

         while (iterator.hasNext()) {
            String identityId = (String)iterator.next();
            JSONObject jsonObject = json.getJSONObject(identityId);
            Row row = new Row("SSPMFASettings");
            row.set("MODULE_ID", moduleId);
            row.set("POLICY_ID", policyId);
            row.set("AUTHENTICATOR_ID", identityId);
            row.set("PRIORITY", jsonObject.getLong("PRIORITY"));
            row.set("IS_ENABLED", jsonObject.optBoolean("IS_ENABLED"));
            row.set("IS_MANDATORY", jsonObject.optBoolean("IS_MANDATORY"));
            dataObject.addRow(row);
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: setIdentityDetails : Exception - ", (Throwable)var11);
      }
   }

   public static void updateIdentityDetail(Long policyId, Long authId, String tableName, boolean isEnabled) {
      try {
         Criteria cri = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn(tableName, "AUTHENTICATOR_ID"), authId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, cri);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow(tableName);
            row.set("IS_ENABLED", isEnabled);
            if (!isEnabled) {
               row.set("IS_MANDATORY", isEnabled);
               APCModuleHandler.updateModule(policyId, authId, APCModuleHandler.getModuleId("ID_VERIFICATIONS"));
            }

            dataObject.updateRow(row);
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: updateIdentityDetail : Exception - ", (Throwable)var7);
      }
   }

   public static int getVerificationCodeLength(Long policyId) {
      try {
         String vcLengthStr = MFAUtil.getRequiredPCValue(policyId, "VERIFICATION_CODE_LENGTH", "SSPSecurity");
         if (vcLengthStr != null && !vcLengthStr.equals("") && !vcLengthStr.equals("-1")) {
            int vcLength = Integer.parseInt(vcLengthStr);
            if (vcLength > 0 && vcLength <= 10) {
               return vcLength;
            }
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getVerificationCodeLength : Exception - ", (Throwable)var3);
      }

      return 8;
   }

   public static String generateVerificationCode(Long policyId, ADSSPResourceBundle rb) {
      return StringUtil.generateUniqueCode(getVerificationCodeLength(policyId), rb.getString("adssp.common.verification.code"));
   }

   public static void setQASettings(Long policyId, JSONObject requestObject) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPQASettings", "POLICY_ID"), policyId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPQASettings", crit);
         Row r = dataObject.getFirstRow("SSPQASettings");
         JSONObject sqaCount = MFAUtil.getRequiredPCValues(
            policyId, new JSONArray().put("PRE_DEFINED_QUESTIONS").put("USER_DEFINED_QUESTIONS"), "SSPQASettings"
         );
         Long adSqaCount = (long)ADQuestionsAuthenticator.getMFAADSecurityQuestions(policyId, null).size();
         if (r != null) {
            List columnList = r.getColumns();

            for (int j = 1; j < columnList.size(); j++) {
               String column = (String)columnList.get(j);
               String value = requestObject.optString(column, "-2");
               if (value != null && !value.equals("-2")) {
                  String columnType = r.getColumnType(column);
                  Object columnValue = MetaDataUtil.convert(value, columnType);
                  if (column.equals("RANDOM_QUES")) {
                     if ((Long)columnValue > sqaCount.getLong("PRE_DEFINED_QUESTIONS") + sqaCount.getLong("USER_DEFINED_QUESTIONS")) {
                        throw new Exception("adssp.configuration.mfa.advanced.failure");
                     }
                  } else if (column.equals("AD_SECQA_RANDOM_QUES") && (Long)columnValue > adSqaCount) {
                     throw new Exception("adssp.configuration.mfa.advanced.failure");
                  }

                  r.set(column, columnValue);
               }
            }

            r.set("POLICY_ID", policyId);
            dataObject.updateRow(r);
         }

         CommonUtil.getPersistence().update(dataObject);
         crit = new Criteria(Column.getColumn("SSPSecurity", "POLICY_ID"), policyId, 0);
         dataObject = CommonUtil.getPersistence().get("SSPSecurity", crit);
         Row row = dataObject.getFirstRow("SSPSecurity");
         if (row != null) {
            String value = requestObject.optString("HIDE_ANSWER", "0");
            if (value != null) {
               String columnType = row.getColumnType("HIDE_ANSWER");
               Object columnValue = MetaDataUtil.convert(value, columnType);
               row.set("HIDE_ANSWER", columnValue);
            }

            value = requestObject.optString("ENCRYPT_TWO_WAY", "0");
            if (value != null) {
               String columnType = row.getColumnType("ENCRYPT_TWO_WAY");
               Object columnValue = MetaDataUtil.convert(value, columnType);
               row.set("ENCRYPT_TWO_WAY", columnValue);
            }

            dataObject.updateRow(row);
         }

         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: setQASettings : Exception - ", (Throwable)var13);
      }
   }

   public static JSONArray getPoliciesForConfig(Long configId, Long authId) {
      JSONArray resultArray = new JSONArray();

      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "CONFIG_ID"), configId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0));
         DataObject dataObject = CommonUtil.getPersistence().get("SSPAuthConfigVsPolicies", criteria);
         if (!dataObject.isEmpty()) {
            Iterator rowsIterator = dataObject.getRows("SSPAuthConfigVsPolicies");

            while (rowsIterator.hasNext()) {
               Row row = (Row)rowsIterator.next();
               resultArray.put(row.get("POLICY_ID"));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getPoliciesForConfig : Exception - ", (Throwable)var7);
      }

      return resultArray;
   }

   public static void removeAuthConfiguration(final Long policyId) throws Exception {
      try {
         String tableName = "";
         String columnName = "CONFIG_ID";
         HashMap<Long, String> authConfigurations = new HashMap<Long, String>() {
            {
               if (!PolicyHandler.isLocalUserPolicyID(policyId)) {
                  this.put(MFAConfigurationHandler.RADIUS_VERIFICATION_ID, "SSPRadiusConfiguration");
                  this.put(MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID, "SSPRadiusConfiguration");
                  this.put(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID, "ADSIAMIDPAuthConfig");
                  this.put(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, "SSPYubikeyConfiguration");
                  this.put(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, "SSPFIDOConfiguration");
               }

               this.put(MFAConfigurationHandler.DUO_VERIFICATION_ID, "SSPDuoConfiguration");
               this.put(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, "SSPCustomTOTPConfiguration");
            }
         };

         for (Long authId : authConfigurations.keySet()) {
            if (authId.equals(SAML_IDP_VERIFICATION_ID)) {
               columnName = "AUTH_CONFIG_ID";
            }

            tableName = authConfigurations.get(authId);
            Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), policyId, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0));
            DataObject dataObj = CommonUtil.getPersistence().get("SSPAuthConfigVsPolicies", criteria);
            if (!dataObj.isEmpty()) {
               Row row = dataObj.getFirstRow("SSPAuthConfigVsPolicies");
               Long configId = (Long)row.get("CONFIG_ID");
               Criteria policyCriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "CONFIG_ID"), configId, 0);
               policyCriteria = policyCriteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0));
               DataObject dataObjPolicyCount = CommonUtil.getPersistence().get("SSPAuthConfigVsPolicies", policyCriteria);
               if (dataObjPolicyCount.size("SSPAuthConfigVsPolicies") == 1) {
                  DBUtil.delete(tableName, columnName, configId, 0);
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "Error While deleting the unnecessary configurations...");
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: removeAuthConfiguration : Exception - ", (Throwable)var12);
      }
   }

   public static void removeAuthConfiguration(Long configId, Long authId) throws Exception {
      JSONObject authenticatorDetail = getAuthenticatorDetails().getJSONObject(Long.toString(authId));
      MultiFactAuthenticatorInterface mfaObject = (MultiFactAuthenticatorInterface)Class.forName(authenticatorDetail.optString("AUTHENTICATOR_CLASS", null))
         .getConstructor(null)
         .newInstance(null);
      mfaObject.removeConfiguration(configId, authId);
      assignUnMappedPolicies();
   }

   public static Long getConfigId(Long authId, Long policyId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), policyId, 0);
         Criteria authCriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0);
         DataObject dataObject = DBUtil.getPersistence().get("SSPAuthConfigVsPolicies", criteria.and(authCriteria));
         if (dataObject.isEmpty() && !policyId.equals(PolicyHandler.getTechnicianPolicyID()) && !PolicyHandler.isLocalUserPolicyID(policyId)) {
            Criteria cri = new Criteria(
               Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"),
               new String[]{PolicyHandler.getTechnicianPolicyID().toString(), PolicyHandler.getLocalUserPolicyID().toString()},
               9
            );
            dataObject = DBUtil.getPersistence().get("SSPAuthConfigVsPolicies", authCriteria.and(cri));
            dataObject.sortRows("SSPAuthConfigVsPolicies", new SortColumn[]{new SortColumn(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), true)});
         }

         if (!dataObject.isEmpty()) {
            return (Long)dataObject.getFirstRow("SSPAuthConfigVsPolicies").get("CONFIG_ID");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getConfigId : Exception - ", (Throwable)var6);
      }

      return null;
   }

   public static List<Long> getAllAssignedPolicies(Long authId) {
      List<Long> policies = new ArrayList<>();

      try {
         Criteria authCriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPAuthConfigVsPolicies", authCriteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("SSPAuthConfigVsPolicies");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               policies.add((Long)row.get("POLICY_ID"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getAllAssignedPolicies : Exception - ", (Throwable)var6);
      }

      return policies;
   }

   public static List<Long> getAllAssignedPoliciesForConfig(Long configId) {
      List<Long> policies = new ArrayList<>();

      try {
         Criteria authCriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "CONFIG_ID"), configId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPAuthConfigVsPolicies", authCriteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("SSPAuthConfigVsPolicies");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               policies.add((Long)row.get("POLICY_ID"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getAllAssignedPoliciesForConfig : Exception - ", (Throwable)var6);
      }

      return policies;
   }

   public static void assignUnMappedPolicies() throws DataAccessException {
      Long[] authIds = new Long[]{
         DUO_VERIFICATION_ID,
         RADIUS_VERIFICATION_ID,
         SAML_IDP_VERIFICATION_ID,
         YUBIKEY_AUTH_VERIFICATION_ID,
         CUSTOM_TOTP_AUTH_VERIFICATION_ID,
         AZURE_NPS_MFA_VERIFICATION_ID,
         FIDO_AUTH_VERIFICATION_ID,
         AUTHENTICATOR_VERIFICATION_ID,
         MS_AUTH_VERIFICATION_ID,
         ZOHO_ONE_AUTH_VERIFICATION_ID,
         RSA_VERIFICATION_ID
      };
      List<Long> policyIds = PolicyHandler.getAllPolicyIds();
      if (!policyIds.isEmpty()) {
         Long localUserPolicyId = PolicyHandler.getLocalUserPolicyID();

         for (Long authId : authIds) {
            List<Long> configuredPolicies = getAllAssignedPolicies(authId);
            Long technicianPolicyId = PolicyHandler.getTechnicianPolicyID();

            for (Long policyId : policyIds) {
               if ((!Arrays.asList(TOTP_BASED_MFA_METHODS).contains(authId) || !policyId.equals(technicianPolicyId) && !policyId.equals(localUserPolicyId))
                  && !configuredPolicies.contains(policyId)) {
                  Long configId = getConfigId(authId, policyId);
                  Long technicianConfigId = getConfigId(authId, technicianPolicyId);
                  Long localUserConfigId = getConfigId(authId, localUserPolicyId);
                  if (Arrays.asList(TOTP_BASED_MFA_METHODS).contains(authId)
                     && !policyId.equals(technicianPolicyId)
                     && technicianConfigId != null
                     && configId != null
                     && configId.equals(technicianConfigId)
                     && !policyId.equals(localUserPolicyId)
                     && localUserConfigId != null
                     && configId.equals(localUserConfigId)) {
                     Long resultConfigId = (Long)DBUtil.getColumnValue(
                        "SSPAuthConfigVsPolicies",
                        "CONFIG_ID",
                        new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0)
                           .and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), technicianPolicyId, 1))
                           .and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), localUserPolicyId, 1))
                     );
                     configId = resultConfigId != null ? resultConfigId : null;
                  }

                  if (configId != null) {
                     setAuthConfigVsPolicyMapping(authId, policyId, configId);
                     addIdentityDetail(policyId, authId);
                     setAuthDetails(policyId, authId, true, null);
                  }
               }
            }
         }
      }
   }

   public static JSONObject getServerProps(Long authId, Long policyId, String tableName) {
      JSONObject result = new JSONObject();

      try {
         Long configId = getConfigId(authId, policyId);
         result = getConfiguration(configId, tableName);
         Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "CONFIG_ID"), configId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), policyId, 0));
         result.put("IS_NOT_CONFIGURED_FOR_POLICY", !DBUtil.isRowExist("SSPAuthConfigVsPolicies", criteria));
         if (result.length() > 0) {
            result.put("CONFIGURED_POLICIES", getPoliciesForConfig(configId, authId));
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getServerProps : Exception - ", (Throwable)var6);
      }

      return result;
   }

   public static JSONObject getConfiguration(Long configId, String tableName) {
      JSONObject result = new JSONObject();

      try {
         if (configId == null) {
            return new JSONObject();
         }

         Criteria criteria = new Criteria(Column.getColumn(tableName, "CONFIG_ID"), configId, 0);
         DataObject dataObject = DBUtil.getDataObject(tableName, criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow(tableName);

            for (Object colName : row.getColumns()) {
               result.put(colName.toString().toUpperCase(), row.get(colName.toString()));
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getConfiguration : Exception - ", (Throwable)var9);
      }

      return result;
   }

   public static boolean setServerDetails(Long authId, Long policyId, Long configId, String tableName, JSONObject requestObject) {
      try {
         setAuthConfigVsPolicyMapping(authId, policyId, setConfigDetails(configId, tableName, requestObject));
         return true;
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: setServerDetails : Exception - ", (Throwable)var6);
         return false;
      }
   }

   public static Long setConfigDetails(String tableName, JSONObject configProps) throws Exception {
      return setConfigDetails(null, tableName, configProps);
   }

   public static Long setConfigDetails(Long configId, String tableName, JSONObject configProps) throws Exception {
      DataObject dataObject = CommonUtil.getPersistence().get(tableName, new Criteria(Column.getColumn(tableName, "CONFIG_ID"), configId, 0));
      boolean isAdd = configId == null || dataObject.isEmpty();
      Row configRow;
      if (isAdd) {
         configRow = new Row(tableName);
      } else {
         configRow = dataObject.getFirstRow(tableName);
      }

      List columnList = configRow.getColumns();

      for (int i = 0; i < columnList.size(); i++) {
         String key = columnList.get(i).toString();
         if (!key.equalsIgnoreCase("CONFIG_ID") && configProps.has(key.toUpperCase())) {
            configRow.set(key, configProps.get(key.toUpperCase()));
         }
      }

      if (isAdd) {
         dataObject.addRow(configRow);
         CommonUtil.getPersistence().add(dataObject);
      } else {
         configRow.set("CONFIG_ID", configId);
         dataObject.updateRow(configRow);
         CommonUtil.getPersistence().update(dataObject);
      }

      return (Long)configRow.get("CONFIG_ID");
   }

   public static void setAuthConfigVsPolicyMapping(Long authId, Long policyId, Long configId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), policyId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0));
         CommonUtil.getPersistence().delete(criteria);
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row authVsPolicyRow = new Row("SSPAuthConfigVsPolicies");
         authVsPolicyRow.set("POLICY_ID", policyId);
         authVsPolicyRow.set("AUTH_ID", authId);
         authVsPolicyRow.set("CONFIG_ID", configId);
         dataObject.addRow(authVsPolicyRow);
         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: setAuthConfigVsPolicyMapping : Exception - ", (Throwable)var6);
      }
   }

   public static Hashtable<String, List<Long>> getAuthDetails(Long policyId, int moduleId) {
      Hashtable<String, List<Long>> result = new Hashtable<>();
      List<Long> enabledAuths = new ArrayList<>();
      List<Long> mandatoryAuths = new ArrayList<>();
      Hashtable<String, List<Long>> configuredAuths = getConfiguredAuthDetails(policyId);

      try {
         List<Long> enabledAuthsEnrollment = configuredAuths.get("ENABLED_AUTHS");
         List<Long> mandatoryAuthsEnrollment = configuredAuths.get("MANDATORY_AUTHS");
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPMFASettings"));
         Criteria cri = new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"), enabledAuthsEnrollment.toArray(), 8));
         cri = cri.and(new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), moduleId, 0));
         selectQuery.setCriteria(cri);
         List<SortColumn> sortColumn = new ArrayList<>();
         sortColumn.add(new SortColumn("SSPMFASettings", "IS_MANDATORY", false));
         sortColumn.add(new SortColumn("SSPMFASettings", "PRIORITY", true));
         selectQuery.addSortColumns(sortColumn);
         selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "IS_ENABLED"));
         selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "IS_MANDATORY"));
         selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "POLICY_ID"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();

         try (Connection connection = relationalAPI.getConnection()) {
            DataSet dataSet = relationalAPI.executeQuery(selectQuery, connection);

            while (dataSet.next()) {
               if (dataSet.getAsBoolean("IS_ENABLED")) {
                  Long verificationId = dataSet.getAsLong("AUTHENTICATOR_ID");
                  enabledAuths.add(verificationId);
                  if ((
                        verificationId.equals(SAML_IDP_VERIFICATION_ID)
                           || verificationId.equals(AD_SQA_VERIFICATION_ID)
                           || verificationId.equals(RADIUS_VERIFICATION_ID)
                           || verificationId.equals(AZURE_NPS_MFA_VERIFICATION_ID)
                           || verificationId.equals(RSA_VERIFICATION_ID)
                           || verificationId.equals(SMART_CARD_VERIFICATION_ID)
                           || mandatoryAuthsEnrollment.contains(verificationId)
                     )
                     && dataSet.getAsBoolean("IS_ENABLED")
                     && dataSet.getAsBoolean("IS_MANDATORY")) {
                     mandatoryAuths.add(verificationId);
                  }
               }
            }

            dataSet.close();
         }
      } catch (Exception var26) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getAuthDetails : Exception - ", (Throwable)var26);
      }

      result.put("ENABLED_AUTHS", enabledAuths);
      result.put("MANDATORY_AUTHS", mandatoryAuths);
      return result;
   }

   public static ArrayList<Long> getUserDisabledAuths(Long loginId, String columnName) {
      ArrayList<Long> userDisabledList = new ArrayList<>();

      try {
         Long disabledAuths = 0L;
         Criteria criteria = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPUserPropertyMap", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPUserPropertyMap");
            disabledAuths = (Long)row.get(columnName);
         }

         if (disabledAuths != 0L) {
            for (long authId = 1L; authId <= 20L; authId++) {
               Long enrollMode = EnrollmentHandler.authIdVsEnrollment[(int)authId];
               if ((enrollMode & disabledAuths) == enrollMode) {
                  userDisabledList.add(authId);
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: getUserDisabledAuths : Exception - ", (Throwable)var9);
      }

      return userDisabledList;
   }

   public static void setDataForDeprecatedMFATable(Long policyId) throws Exception {
      Long bitVal = 0L;
      boolean isVCPresent = false;
      boolean isMailEnabled = false;
      boolean isMobileEnabled = false;
      Long[] flagBitVals = new Long[]{
         0L, 1L, 2L, 4L, 8L, 16L, 32L, 64L, 128L, 256L, 512L, 1024L, 2048L, 0L, 4096L, 8192L, 16384L, 32768L, 65536L, 131072L, 262144L
      };
      Hashtable<String, List<Long>> configuredAuths = getConfiguredAuthDetails(policyId);
      List<Long> enabledAuths = configuredAuths.get("ENABLED_AUTHS");
      List totalEnabledAuthIdList = new ArrayList();
      List rpMfaEnabledAuthIdList = getEnabledAuthIdList(policyId, "RESET_PASSWORD", "PRODUCT", enabledAuths, false);
      if (rpMfaEnabledAuthIdList != null) {
         totalEnabledAuthIdList.addAll(rpMfaEnabledAuthIdList);
      }

      List uaMfaEnabledAuthIdList = getEnabledAuthIdList(policyId, "UNLOCK_ACCOUNT", "PRODUCT", enabledAuths, false);
      if (uaMfaEnabledAuthIdList != null) {
         totalEnabledAuthIdList.addAll(uaMfaEnabledAuthIdList);
      }

      List tfaEnabledAuthIdList = getEnabledAuthIdList(policyId, "LOGIN", "PRODUCT", enabledAuths, false);
      if (tfaEnabledAuthIdList != null) {
         totalEnabledAuthIdList.addAll(tfaEnabledAuthIdList);
      }

      List ssoMfaEnabledAuthIdList = getEnabledAuthIdList(policyId, "LOGIN", "SSO_APPLICATIONS", enabledAuths, false);
      if (ssoMfaEnabledAuthIdList != null) {
         totalEnabledAuthIdList.addAll(ssoMfaEnabledAuthIdList);
      }

      List enrollEnabledAuthIdList = getEnabledAuthIdList(policyId, "SSPEnrollmentSettings", "PRODUCT", enabledAuths, true);
      if (enrollEnabledAuthIdList != null) {
         totalEnabledAuthIdList.addAll(enrollEnabledAuthIdList);
      }

      LicenseManager licenseMgr = LicenseManager.getInstance();
      Boolean isModuleLicensed = "T".equals(licenseMgr.getUserType()) || !LicenseUtil.isLicenseMessageNeeded();
      Boolean isSSLEnabledinAccessUrl = AccessURLHandler.isHttpsEnabled();
      if (isSSLEnabledinAccessUrl && isModuleLicensed) {
         List winTfaEnabledAuthIdList = getEnabledAuthIdList(policyId, "LOGON", "MACHINE", enabledAuths, false);
         if (winTfaEnabledAuthIdList != null) {
            totalEnabledAuthIdList.addAll(winTfaEnabledAuthIdList);
         }

         List offlineMfaEnabledAuthIdList = getEnabledAuthIdList(policyId, "OFFLINE_LOGIN", "MACHINE", enabledAuths, false);
         if (offlineMfaEnabledAuthIdList != null) {
            totalEnabledAuthIdList.addAll(offlineMfaEnabledAuthIdList);
         }

         List owaMfaEnabledAuthIdList = getEnabledAuthIdList(policyId, "LOGIN", "OWA", enabledAuths, false);
         if (owaMfaEnabledAuthIdList != null) {
            totalEnabledAuthIdList.addAll(owaMfaEnabledAuthIdList);
         }

         List vpnMfaEnabledAuthIdList = getEnabledAuthIdList(policyId, "LOGIN", "VPN", enabledAuths, false);
         if (vpnMfaEnabledAuthIdList != null) {
            totalEnabledAuthIdList.addAll(vpnMfaEnabledAuthIdList);
         }
      }

      for (int i = 0; i < totalEnabledAuthIdList.size(); i++) {
         Long identityId = (Long)totalEnabledAuthIdList.get(i);
         if (!identityId.equals(MAIL_VERIFICATION_ID) && !identityId.equals(SMS_VERIFICATION_ID)) {
            bitVal = bitVal | flagBitVals[Integer.parseInt(identityId.toString())];
         } else {
            if (identityId.equals(MAIL_VERIFICATION_ID)) {
               isMailEnabled = true;
            } else {
               isMobileEnabled = true;
            }

            if (!isVCPresent) {
               bitVal = bitVal | flagBitVals[Integer.parseInt(MAIL_VERIFICATION_ID.toString())];
            }
         }
      }

      APCModuleHandler.setModule(APCModuleHandler.getModuleId("ID_VERIFICATIONS"), policyId, bitVal);
      Hashtable det = new Hashtable();
      Hashtable kv = new Hashtable();
      kv.put("ENABLED", isMailEnabled ? "1" : "0");
      det.put(4L, kv);
      det.put(34L, kv);
      kv = new Hashtable();
      kv.put("ENABLED", isMobileEnabled ? "1" : "0");
      det.put(5L, kv);
      det.put(35L, kv);
      det.put("NOTIFICATION_IDS", new String[]{Long.toString(4L), Long.toString(5L), Long.toString(34L), Long.toString(35L)});
      APCUtil.setPolNotVals(policyId, det);
   }

   public static JSONArray isAuthEnabled(Long policyId, Long authId) {
      String[] moduleNames = new String[]{"RESET_PASSWORD", "UNLOCK_ACCOUNT", "LOGIN", "LOGIN", "LOGON", "LOGIN", "LOGIN", "OFFLINE_LOGIN"};
      String[] endpointNames = new String[]{"PRODUCT", "PRODUCT", "PRODUCT", "SSO_APPLICATIONS", "MACHINE", "VPN", "OWA", "MACHINE"};
      String[] authModes = new String[]{
         "adssp.selfservice.enrollment.configured_modes.reset_password",
         "adssp.selfservice.enrollment.configured_modes.unlock_account",
         "adssp.selfservice.enrollment.configured_modes.adssp_login",
         "adssp.selfservice.enrollment.configured_modes.sso_apps_login",
         "adssp.selfservice.enrollment.configured_modes.windows_login",
         "adssp.configuration.mfa.endpoint.vpn_mfa.module_name",
         "adssp.configuration.mfa.endpoint.owa_mfa.module_name",
         "adssp.configuration.mfa.endpoint.offline_mfa.module_name"
      };
      JSONArray enabledModes = new JSONArray();

      for (int i = 0; i < moduleNames.length; i++) {
         Hashtable<String, List<Long>> configuredAuths = getAuthDetails(policyId, MFAUtil.getMFAAccessModuleId(moduleNames[i], endpointNames[i]));
         List<Long> enabledAuths = configuredAuths.get("ENABLED_AUTHS");
         if (enabledAuths.contains(authId)) {
            enabledModes.put(authModes[i]);
         }
      }

      return enabledModes.length() > 0 ? enabledModes : null;
   }

   public static boolean isAuthenticatorInUse(List<Long> associatedPolicies, Long authId) throws Exception {
      String[] moduleNames = new String[]{"RESET_PASSWORD", "UNLOCK_ACCOUNT", "LOGIN", "LOGIN", "LOGON", "LOGIN", "LOGIN", "OFFLINE_LOGIN"};
      String[] endpointNames = new String[]{"PRODUCT", "PRODUCT", "PRODUCT", "SSO_APPLICATIONS", "MACHINE", "VPN", "OWA", "MACHINE"};

      for (int i = 0; i < moduleNames.length; i++) {
         Criteria criteria = new Criteria(Column.getColumn("SSPMFASettings", "AUTHENTICATOR_ID"), authId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "POLICY_ID"), associatedPolicies.toArray(), 8));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), true, 0));
         criteria = criteria.and(
            new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MFAUtil.getMFAAccessModuleId(moduleNames[i], endpointNames[i]), 0)
         );
         if (!CommonUtil.getPersistence().get("SSPMFASettings", criteria).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   public static void disableConfiguration(Long authId, List<Long> associatedPolicies) throws Exception {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("SSPEnrollmentSettings");
         Criteria criteria = new Criteria(Column.getColumn("SSPEnrollmentSettings", "AUTHENTICATOR_ID"), authId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPEnrollmentSettings", "POLICY_ID"), associatedPolicies.toArray(), 8));
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn("IS_ENABLED", false);
         CommonUtil.getPersistence().update(updateQuery);
      } catch (Exception var4) {
         throw new Exception("ERROR_WHILE_DISABLING_CONFIGURATION");
      }
   }

   public static void addIdentityDetail(Long policyId, Long verificationId) {
      try {
         Criteria cri = new Criteria(Column.getColumn("SSPEnrollmentSettings", "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn("SSPEnrollmentSettings", "AUTHENTICATOR_ID"), verificationId, 0));
         DataObject authDO = CommonUtil.getPersistence()
            .get("SSPAuthenticators", new Criteria(Column.getColumn("SSPAuthenticators", "AUTHENTICATOR_ID"), verificationId, 0));
         Long priority = (Long)authDO.getFirstRow("SSPAuthenticators").get("PRIORITY");
         if (!DBUtil.isRowExist("SSPEnrollmentSettings", cri)) {
            Row row = new Row("SSPEnrollmentSettings");
            row.set("POLICY_ID", policyId);
            row.set("AUTHENTICATOR_ID", verificationId);
            row.set("IS_ENABLED", false);
            row.set("PRIORITY", priority);
            row.set("IS_MANDATORY", false);
            DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
            dataObject.addRow(row);
            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "MFAConfigurationHandler :: addIdentityDetail : Exception - ", (Throwable)var7);
      }
   }

   public static boolean isAuthenticatorEnabled(Long authenticatorID, String moduleName, String endpointName, String tableName) {
      return isAuthenticatorEnabled(authenticatorID, null, moduleName, endpointName, tableName);
   }

   public static boolean isAuthenticatorEnabled(Long authenticatorID, Long policyId, String moduleName, String endpointName, String tableName) {
      Criteria criteria = new Criteria(Column.getColumn(tableName, "AUTHENTICATOR_ID"), authenticatorID, 0);
      criteria = criteria.and(new Criteria(Column.getColumn(tableName, "IS_ENABLED"), true, 0));
      if (policyId != null) {
         criteria = criteria.and(new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0));
      }

      if (tableName.equalsIgnoreCase("SSPMFASettings")) {
         try {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPMFASettings"));
            Join join1 = new Join(
               Table.getTable("SSPMFASettings"), Table.getTable("SSPMFAEndpointModule"), new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 2
            );
            Join join2 = new Join(
               Table.getTable("SSPMFAEndpointModule"), Table.getTable("SSPMFAEndpoint"), new String[]{"ENDPOINT_ID"}, new String[]{"ENDPOINT_ID"}, 2
            );
            criteria = criteria.and(new Criteria(Column.getColumn("SSPMFAEndpoint", "ENDPOINT_NAME"), endpointName, 0));
            criteria = criteria.and(new Criteria(Column.getColumn("SSPMFAEndpointModule", "MODULE_NAME"), moduleName, 0));
            selectQuery.addJoin(join1);
            selectQuery.addJoin(join2);
            selectQuery.setCriteria(criteria);
            selectQuery.addSelectColumn(Column.getColumn("SSPMFASettings", "*"));
            DataObject dataObject = DBUtil.getPersistence().get(selectQuery);
            return !dataObject.isEmpty();
         } catch (Exception var10) {
            logger.log(Level.INFO, "Exception occurs in isAuthenticatorEnabled method: " + var10.getMessage());
         }
      }

      return DBUtil.isRowExist(tableName, criteria);
   }

   public static boolean isEndpointMFAEnabledForAuthenticator(Long authenticatorID) {
      return isAuthenticatorEnabled(authenticatorID, "LOGON", "MACHINE", "SSPMFASettings");
   }

   public static boolean isEndpointMFAEnabledForAuthenticator(Long authenticatorID, Long policyId) {
      return isAuthenticatorEnabled(authenticatorID, policyId, "LOGON", "MACHINE", "SSPMFASettings");
   }

   public static boolean isOfflineMFAEnabledForAuthenticator(Long authenticatorID, Long policyId) {
      return isAuthenticatorEnabled(authenticatorID, policyId, "OFFLINE_LOGIN", "MACHINE", "SSPMFASettings");
   }

   public static boolean isOWAMFAEnabledForAuthenticator(Long authenticatorID) {
      return isAuthenticatorEnabled(authenticatorID, "LOGIN", "OWA", "SSPMFASettings");
   }

   public static boolean isVPNMFAEnabledForAuthenticator(Long authenticatorID) {
      return isAuthenticatorEnabled(authenticatorID, "LOGIN", "VPN", "SSPMFASettings");
   }

   public static boolean isSSPLogonMFAEnabledForAuthenticator(Long authenticatorID) {
      return isAuthenticatorEnabled(authenticatorID, "LOGIN", "PRODUCT", "SSPMFASettings");
   }

   public static boolean isSSPSSOMFAEnabledForAuthenticator(Long authenticatorID) {
      return isAuthenticatorEnabled(authenticatorID, "LOGIN", "SSO_APPLICATIONS", "SSPMFASettings");
   }

   public static boolean isRPMFAEnabledForAuthenticator(Long authenticatorID) {
      return isAuthenticatorEnabled(authenticatorID, "RESET_PASSWORD", "PRODUCT", "SSPMFASettings");
   }

   public static boolean isUAMFAEnabledForAuthenticator(Long authenticatorID) {
      return isAuthenticatorEnabled(authenticatorID, "UNLOCK_ACCOUNT", "PRODUCT", "SSPMFASettings");
   }

   public static boolean isAuthenticatorAssociatedToAnyModule(Long authId) {
      return isEndpointMFAEnabledForAuthenticator(authId)
         || isSSPLogonMFAEnabledForAuthenticator(authId)
         || isSSPSSOMFAEnabledForAuthenticator(authId)
         || isRPMFAEnabledForAuthenticator(authId)
         || isUAMFAEnabledForAuthenticator(authId)
         || isOWAMFAEnabledForAuthenticator(authId)
         || isVPNMFAEnabledForAuthenticator(authId);
   }

   public static JSONObject getMFAProps(Long policyId, JSONObject requestObject) {
      return "radius".equalsIgnoreCase(requestObject.optString("MFA_MODULE", null)) ? RadiusMFAHandler.getRadiusMfaModeProps(policyId, requestObject) : null;
   }

   public static boolean isEndpointMFAEnabled() {
      return isMFAEnabledForAnyPolicy("LOGON", "MACHINE", null)
         || isMFAEnabledForAnyPolicy("LOGIN", "SSO_APPLICATIONS", null)
         || isMFAEnabledForAnyPolicy("LOGIN", "OWA", null)
         || RadiusMFAHandler.isRadiusMFAEnabledForAnyPolicy(null);
   }

   private static void handleSmartCardClientAuth(Long policyId, Boolean isSSLEnabled, JSONObject responseObject) throws Exception {
      boolean clientAuthFlag = false;
      String clientAuthvalue = "false";
      if (isRPMFAEnabledForAuthenticator(SMART_CARD_VERIFICATION_ID)
         || isUAMFAEnabledForAuthenticator(SMART_CARD_VERIFICATION_ID)
         || isSSPLogonMFAEnabledForAuthenticator(SMART_CARD_VERIFICATION_ID)
         || isSSPSSOMFAEnabledForAuthenticator(SMART_CARD_VERIFICATION_ID)
         || isOWAMFAEnabledForAuthenticator(SMART_CARD_VERIFICATION_ID)
         || isVPNMFAEnabledForAuthenticator(SMART_CARD_VERIFICATION_ID)) {
         if (!isSSLEnabled) {
            throw new Exception("adssp.sca.tfa.ssl.error.alert");
         }

         clientAuthFlag = true;
         clientAuthvalue = "want";
      }

      SmartCardConfigHandler.updateClientAuth(policyId, clientAuthFlag, clientAuthvalue);
      if (SmartCardConfigHandler.getIsRestartRequired()) {
         responseObject.put("wSTATUS", true);
      }
   }

   public static Boolean isAuthenticatorEnabled(JSONObject mfaAuthDetails, Long authId) throws Exception {
      Boolean isEnabled = false;

      try {
         Iterator iterator = mfaAuthDetails.keys();

         while (iterator.hasNext()) {
            String identityId = (String)iterator.next();
            JSONObject jsonObject = mfaAuthDetails.getJSONObject(identityId);
            if (authId.equals(Long.parseLong(identityId))) {
               isEnabled = jsonObject.optBoolean("IS_ENABLED");
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in isAuthenticatorEnabled :: " + var6.getMessage(), (Throwable)var6);
      }

      return isEnabled;
   }

   public static boolean isDuoV4ConfiguredInAnyPolicies() {
      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPDuoConfiguration"));
         String[] configID = new String[]{"CONFIG_ID"};
         Join join = new Join("SSPDuoConfiguration", "SSPAuthConfigVsPolicies", configID, configID, 2);
         sq.addJoin(join);
         Criteria duoV4Criteria = new Criteria(Column.getColumn("SSPDuoConfiguration", "WEB_SDK_VERSION"), new Integer(4), 0);
         Criteria duoAuthIDCriteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), DUO_VERIFICATION_ID, 0);
         Criteria criteria = duoV4Criteria.and(duoAuthIDCriteria);
         sq.setCriteria(criteria);
         Integer noOfDuoV4ConfiguredPolicies = DBUtil.getCount(sq);
         return noOfDuoV4ConfiguredPolicies != null && noOfDuoV4ConfiguredPolicies > 0;
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while getting the rows for Duo V4 enabled policies: " + var7.getMessage());
         return false;
      }
   }

   public static boolean isNoOfAuthFactorNotSatisfied(EnrollmentToken enrollmentToken, int noOfFactor, int moduleId, JSONArray disabledAuthsArray) throws Exception {
      try {
         List<Long> disabledAuthList = CommonUtil.jsonArrayToArrayListLong(disabledAuthsArray);
         List<Long> moduleEnabledAuthsList = getAuthDetails(enrollmentToken.getPolicyId(), moduleId).get("ENABLED_AUTHS");
         List<Long> userEnrolledAuths = new ArrayList<>(enrollmentToken.getEnrolledAuths());
         userEnrolledAuths.retainAll(moduleEnabledAuthsList);
         userEnrolledAuths.removeAll(disabledAuthList);
         return userEnrolledAuths.size() < noOfFactor;
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in isNoOfAuthFactorNotSatisfied method ", (Throwable)var7);
         return false;
      }
   }

   public static void setDisabledAuthStatus(JSONArray authParams, JSONArray disabledAuthList) {
      for (int i = 0; i < authParams.length(); i++) {
         JSONObject authDetail = authParams.getJSONObject(i);
         Long authId = ((JSONObject)authParams.get(i)).getLong("AUTH_ID");
         if (disabledAuthList.toList().contains(authId)) {
            authDetail.put("IS_DISABLED", true);
         } else {
            authDetail.put("IS_DISABLED", false);
         }
      }
   }

   public static JSONArray getRPUAIdentityDetails(Long policyId, JSONObject requestObject, boolean checkNonSup, boolean getOnlyEnabled) {
      JSONArray mfaDetails = new JSONArray();
      JSONArray rpDetails = getIdentityDetails(policyId, requestObject, checkNonSup, "RESET_PASSWORD", "PRODUCT", true);
      JSONArray uaDetails = getIdentityDetails(policyId, requestObject, checkNonSup, "UNLOCK_ACCOUNT", "PRODUCT", true);
      Set<Long> authIdList = new HashSet<>();
      JSONArray nonMandatoryAuthDetails = new JSONArray();
      getRPUAAuthDetails(rpDetails, mfaDetails, nonMandatoryAuthDetails, authIdList);
      Set<Long> repeatingAuthId = getRPUAAuthDetails(uaDetails, mfaDetails, nonMandatoryAuthDetails, authIdList);

      for (int i = 0; i < nonMandatoryAuthDetails.length(); i++) {
         JSONObject authDetail = nonMandatoryAuthDetails.getJSONObject(i);
         Long authId = authDetail.getLong("AUTHENTICATOR_ID");
         if (!repeatingAuthId.contains(authId)) {
            mfaDetails.put(nonMandatoryAuthDetails.get(i));
         }
      }

      return mfaDetails;
   }

   public static Set<Long> getRPUAAuthDetails(JSONArray moduleDetails, JSONArray mandatoryAuth, JSONArray nonMandatoryAuth, Set authIdList) {
      Set<Long> repeatingAuthId = new HashSet<>();

      for (int i = 0; i < moduleDetails.length(); i++) {
         JSONObject authDetail = moduleDetails.getJSONObject(i);
         Long authId = authDetail.getLong("AUTHENTICATOR_ID");
         Boolean isMandatory = authDetail.getBoolean("IS_MANDATORY");
         if (authIdList.contains(authId)) {
            if (!isMandatory) {
               continue;
            }

            repeatingAuthId.add(authId);
         }

         if (isMandatory) {
            mandatoryAuth.put(authDetail);
            authIdList.add(authId);
         } else {
            nonMandatoryAuth.put(authDetail);
            authIdList.add(authId);
         }
      }

      return repeatingAuthId;
   }

   public static int getComputedMFAUsageScenarioMask(JSONArray usageScenarios, int mfaBitValueMask) throws Exception {
      int enabledScenarioCount = 0;
      List<String> mfaUseCases = Stream.of(MFAConstants.MachineMFAUsageScenario.values()).map(Enum::name).collect(Collectors.toList());

      for (int index = 0; index < usageScenarios.length(); index++) {
         JSONObject usageScenario = usageScenarios.getJSONObject(index);
         String scenario = usageScenario.getString("SCENARIO");
         boolean isEnabled = usageScenario.getBoolean("IS_ENABLED");
         if (mfaUseCases.contains(scenario.toUpperCase())) {
            Integer mfaUsageScenarioBitVal = MFAConstants.MachineMFAUsageScenario.valueOf(scenario.toUpperCase()).getBitValue();
            LicenseComponentUtil.LICENSE_FEATURES feature = LogonAgentUtils.getWindowsFeatureType(mfaUsageScenarioBitVal);
            if (isEnabled && (mfaBitValueMask & mfaUsageScenarioBitVal) == 0 && !LicenseComponentUtil.isFeatureLicensed(feature)) {
               logger.log(
                  Level.INFO, "MFAConfig :: getComputedMFAUsageScenarioMask : feature is not allowed for the current license : " + feature.getFeatureName()
               );
               throw new ADSSPException("adssp.common.text.eval_profess2");
            }

            if (isEnabled && LicenseComponentUtil.isFeatureLicensed(feature)) {
               enabledScenarioCount++;
            }

            mfaBitValueMask = MFAUtil.updateMFABitValueMask(MFAConstants.MachineMFAUsageScenario.valueOf(scenario.toUpperCase()), isEnabled, mfaBitValueMask);
         }
      }

      if (enabledScenarioCount <= 0) {
         throw new ADSSPException("adssp.configuration.mfa.computer.select_atleast_one_scenario");
      } else {
         return mfaBitValueMask;
      }
   }

   public static enum MFAModule {
      NONE(0),
      RP(1),
      LOGIN(2),
      SSO(4),
      EPMachine(8),
      EPVPN(16),
      EPOWA(32),
      EPMachineOffline(64),
      UA(128);

      private final int bitValue;

      private MFAModule(int mfaBitValue) {
         this.bitValue = mfaBitValue;
      }

      public int getBitValue() {
         return this.bitValue;
      }
   }
}
