package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.ds.query.InsertQueryImpl.Condition;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.api.session.SessionFactory;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.mfa.AuthFactorToken;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants;
import com.manageengine.adssp.server.mfa.util.EnrollmentSyncUpdate;
import com.manageengine.adssp.server.mfa.util.FIDOUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.selfservice.securelink.SendSecureLink;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.ImageUtil;
import com.webauthn4j.data.RegistrationData;
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier;
import com.webauthn4j.validator.exception.BadOriginException;
import com.webauthn4j.validator.exception.BadRpIdException;
import com.webauthn4j.validator.exception.BadSignatureException;
import com.webauthn4j.validator.exception.MaliciousCounterValueException;
import com.webauthn4j.validator.exception.NotAllowedCredentialIdException;
import com.webauthn4j.validator.exception.ValidationException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class FIDOAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger logger = Logger.getLogger(FIDOAuthenticator.class.getName());
   public static final String SSP_FIDO_CONFIG_TABLE = "SSPFIDOConfiguration";
   public static final String SSP_FIDO_USER_ENROLLMENT_TABLE = "SSPFIDOUserEnrollment";
   public static final String SSP_FIDO_CREDENTIAL_ENROLLMENT_TABLE = "SSPFIDOUserEnrollmentVsCredential";
   public static final String[] SUPPORTED_USERNAME_PREFIX_SUFFIX_LABEL = new String[]{
      "user_name", "userPrincipalName", "emailId", "domain_dns_name", "domain_flat_name", "EMPTY"
   };
   public static final String[] SUPPORTED_USERNAME_PREFIX_SUFFIX_VALUE = new String[]{
      "%userName%", "%userPrincipalName%", "%emailId%", "%domainDNSName%", "%domainFlatName%", "%%"
   };
   public static JSONArray supportedUsernamePrefixSuffixParam = new JSONArray();
   public static final String[] SUPPORTED_USERNAME_INFIX_LABEL = new String[]{"\\", "@", "EMPTY"};
   public static final String[] SUPPORTED_USERNAME_INFIX_VALUE = new String[]{"%\\%", "%@%", "%%"};
   public static JSONArray supportedUsernameInfixParam = new JSONArray();
   public static final String[] FIDO_TYPES_LABEL = new String[]{
      "adssp.configuration.mfa.fido.platform_type_label_security_key", "adssp.configuration.mfa.fido.platform_type_label_device_platform"
   };
   public static final int[] FIDO_TYPES_VALUE = new int[]{
      FIDOConstants.AuthenticatorAttachment.SECURITY_KEY.ordinal(), FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()
   };
   public static JSONArray fidoTypesParam = new JSONArray();
   public static final String[] USER_VERIFICATION_REQUIREMENT_LABEL = new String[]{
      "adssp.configuration.mfa.fido.user_verification_label_Discouraged",
      "adssp.configuration.mfa.fido.user_verification_label_Preferred",
      "adssp.configuration.mfa.fido.user_verification_label_Required"
   };
   public static final int[] USER_VERIFICATION_REQUIREMENT_VALUE = new int[]{
      FIDOConstants.UserVerificationRequirement.DISCOURAGED.ordinal(),
      FIDOConstants.UserVerificationRequirement.PREFERRED.ordinal(),
      FIDOConstants.UserVerificationRequirement.REQUIRED.ordinal()
   };
   public static JSONArray userVerificationRequirementParam = new JSONArray();
   private static Map<Integer, String> configuredUserVerificationRequirement;
   public static final String DEFAULT_USERNAME_PREFIX = SUPPORTED_USERNAME_PREFIX_SUFFIX_VALUE[0];
   public static final String DEFAULT_USERNAME_INFIX = SUPPORTED_USERNAME_INFIX_VALUE[1];
   public static final String DEFAULT_USERNAME_SUFFIX = SUPPORTED_USERNAME_PREFIX_SUFFIX_VALUE[4];
   public static final int DEFAULT_MAXIMUM_ENROLLMENT_COUNT = 3;
   public static final boolean DEFAULT_IS_PASSKEY_ALLOWED = true;
   public static final int DEFAULT_USER_VERIFICATION = USER_VERIFICATION_REQUIREMENT_VALUE[1];
   public static JSONArray defaultFIDOTypes = new JSONArray();
   public static final int UNKNOWN_TRANSPORT_BIT_VALUE = 0;
   public static final int USB_TRANSPORT_BIT_VALUE = 1;
   public static final int NFC_TRANSPORT_BIT_VALUE = 2;
   public static final int BLE_TRANSPORT_BIT_VALUE = 4;
   public static final int HYBRID_TRANSPORT_BIT_VALUE = 8;
   public static final int INTERNAL_TRANSPORT_BIT_VALUE = 16;
   public static final int MAXIMUM_CLIENT_USER_AGENT_STRING_LENGTH = 500;

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject configDetails = getConfigurationDetails(policyId, requestObject);
      JSONObject accessURLProperties = AccessURLHandler.getAccessURLProperties();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      if (!configDetails.optBoolean("IS_NOT_CONFIGURED_FOR_POLICY", true)) {
         setConfiguredUsernamePattern(configDetails);
         setConfiguredFIDOType(configDetails, requestObject);
         configDetails.put(
            "CONFIGURED_USER_VERIFICATION_REQUIREMENT_TEXT",
            rb.getString(configuredUserVerificationRequirement.get(configDetails.getInt("USER_VERIFICATION_REQUIREMENT")))
         );
      } else {
         configDetails.put("USERNAME_PREFIX", DEFAULT_USERNAME_PREFIX);
         configDetails.put("USERNAME_INFIX", DEFAULT_USERNAME_INFIX);
         configDetails.put("USERNAME_SUFFIX", DEFAULT_USERNAME_SUFFIX);
         configDetails.put("FIDO_TYPES", defaultFIDOTypes);
         configDetails.put("IS_PASSKEY_ALLOWED", true);
         configDetails.put("USER_VERIFICATION_REQUIREMENT", DEFAULT_USER_VERIFICATION);
         configDetails.put("MAXIMUM_ENROLLMENT_COUNT", 3);
         configDetails.put("RELYING_PARTY_IDENTIFIER", accessURLProperties.getString("SERVER_NAME"));
      }

      responseObject.put("FIDO_AUTH_PROPS", configDetails);
      responseObject.put("ACCESS_URL_SERVER_NAME", accessURLProperties.getString("SERVER_NAME"));
      responseObject.put("SUPPORTED_USER_PREFIX_SUFFIX", supportedUsernamePrefixSuffixParam);
      responseObject.put("SUPPORTED_USER_INFIX", supportedUsernameInfixParam);
      responseObject.put("FIDO_TYPES", fidoTypesParam);
      responseObject.put("USER_VERIFICATION", userVerificationRequirementParam);
      responseObject.put("IS_SSL_ENABLED", accessURLProperties.getString("PROTOCOL").equalsIgnoreCase("https"));
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      Boolean isFIDOAuthValuesChanged = requestObject.getBoolean("isFIDOAuthValuesChanged");
      Long configId = requestObject.has("CONFIG_ID") ? requestObject.getLong("CONFIG_ID") : null;

      boolean var14;
      try {
         JSONObject accessURLProperties = AccessURLHandler.getAccessURLProperties();
         boolean isTechnicianPolicyID = PolicyHandler.isTechnicianPolicyID(policyId);
         boolean isUsernameNotPresent = !isTechnicianPolicyID
            && requestObject.getString("USERNAME_PREFIX").indexOf("serName%") == -1
            && requestObject.getString("USERNAME_PREFIX").indexOf("serPrincipalName%") == -1
            && !requestObject.getString("USERNAME_PREFIX").equalsIgnoreCase("%emailId%")
            && requestObject.getString("USERNAME_SUFFIX").indexOf("serName%") == -1
            && requestObject.getString("USERNAME_SUFFIX").indexOf("serPrincipalName%") == -1
            && !requestObject.getString("USERNAME_SUFFIX").equalsIgnoreCase("%emailId%");
         boolean isUsernameRepeated = !isTechnicianPolicyID
            && (
               requestObject.getString("USERNAME_PREFIX").indexOf("serName%") != -1 && requestObject.getString("USERNAME_SUFFIX").indexOf("serName%") != -1
                  || requestObject.getString("USERNAME_PREFIX").indexOf("serPrincipalName%") != -1
                     && requestObject.getString("USERNAME_SUFFIX").indexOf("serPrincipalName%") != -1
                  || requestObject.getString("USERNAME_PREFIX").indexOf("%emailId%") != -1
                     && requestObject.getString("USERNAME_SUFFIX").indexOf("%emailId%") != -1
            );
         if (!accessURLProperties.getString("PROTOCOL").equalsIgnoreCase("https")) {
            throw new Exception("adssp.configuration.mfa.fido.enable_https");
         }

         if (!CommonUtil.isValidDomainName(requestObject.getString("RELYING_PARTY_IDENTIFIER"))) {
            throw new Exception("adssp.configuration.mfa.fido.error.invalid_rp_id_format");
         }

         if (!CommonUtil.isParentDomain(accessURLProperties.getString("SERVER_NAME"), requestObject.optString("RELYING_PARTY_IDENTIFIER"))) {
            throw new Exception("adssp.configuration.mfa.fido.error.invalid_rp_id");
         }

         if (isUsernameNotPresent) {
            throw new Exception("adssp.configuration.mfa.fido.error.no_username_email_in_username_pattern");
         }

         if (isUsernameRepeated) {
            throw new Exception("adssp.configuration.mfa.fido.error.twice_username_email_in_username_pattern");
         }

         if (PolicyHandler.isTechnicianPolicyID(policyId)
            && (requestObject.has("USERNAME_PREFIX") || requestObject.has("USERNAME_INFIX") || requestObject.has("USERNAME_SUFFIX"))) {
            throw new Exception("adssp.common.error.inavlid_request");
         }

         if (!isFIDOAuthValuesChanged) {
            if (configId != null) {
               MFAConfigurationHandler.setAuthConfigVsPolicyMapping(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, policyId, configId);
            }

            return true;
         }

         if (configId != null && configId == 0L) {
            configId = null;
         }

         boolean isRPIdChanged = false;
         boolean isAnyFIDOConfigEnabled = isAnyFIDOConfigEnabled();
         if (isAnyFIDOConfigEnabled) {
            String oldRPId = (String)DBUtil.getColumnValue("SSPFIDOConfiguration", "RELYING_PARTY_IDENTIFIER", (Criteria)null);
            isRPIdChanged = !oldRPId.equalsIgnoreCase(requestObject.getString("RELYING_PARTY_IDENTIFIER"));
         }

         if (requestObject.has("USERNAME_PREFIX") && requestObject.has("USERNAME_INFIX") && requestObject.has("USERNAME_SUFFIX")) {
            String usernamePattern = requestObject.getString("USERNAME_PREFIX")
               + requestObject.getString("USERNAME_INFIX")
               + requestObject.getString("USERNAME_SUFFIX");
            requestObject.put("USER_NAME_PATTERN", usernamePattern);
         }

         Boolean configStatus = saveConfiguration(policyId, configId, requestObject);
         if (configStatus && isAnyFIDOConfigEnabled && isRPIdChanged) {
            updateRPId(requestObject.getString("RELYING_PARTY_IDENTIFIER"));
            deleteAllCredentials();
         }

         var14 = configStatus;
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.setConfiguration() ::: " + var18.getMessage(), (Throwable)var18);
         responseObject.put("statusMessage", rb.getString(var18.getMessage()));
         responseObject.put("messageType", "error");
         return false;
      } finally {
         MFAConfigurationHandler.assignUnMappedPolicies();
      }

      return var14;
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CONFIG_ID"), configId, 0);
      Boolean isEnrollmentExists = DBUtil.isRowExist("SSPFIDOUserEnrollmentVsCredential", criteria);
      EnrollmentSyncUpdate enrollmentSyncUpdate = null;
      if (isEnrollmentExists) {
         enrollmentSyncUpdate = new EnrollmentSyncUpdate(
            getConfigListAndUpdateTempTableFIDO(configId),
            PolicyHandler.getDomainListForConfiguration(configId, "SSPFIDOConfiguration", MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID),
            MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID
         );
      }

      DBUtil.delete("SSPFIDOConfiguration", "CONFIG_ID", configId, 0);
      MultiFactAuthenticatorInterface.super.removeConfiguration(configId, authId);
      EnrollmentHandler.startEnrollmentSyncThread(enrollmentSyncUpdate);
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      JSONObject configData = getConfigurationDetails(policyId, requestObject);
      Long userEnrollmentId = getUserEnrollmentId(loginId);
      if (userEnrollmentId == null) {
         return "FALSE";
      } else {
         int FIDOType = configData.getInt("FIDO_TYPES");
         int[] FIDOTypeCriteriaValue = FIDOType == 2
            ? new int[]{FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal(), FIDOConstants.AuthenticatorAttachment.SECURITY_KEY.ordinal()}
            : new int[]{FIDOType};
         Criteria criteriaForEnrollmentCheck = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
         criteriaForEnrollmentCheck = criteriaForEnrollmentCheck.and(
            new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "FIDO_TYPE"), FIDOTypeCriteriaValue, 8)
         );
         boolean isPasskeyAllowed = configData.getBoolean("IS_PASSKEY_ALLOWED");
         if (!isPasskeyAllowed) {
            criteriaForEnrollmentCheck = criteriaForEnrollmentCheck.and(
               new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "IS_BACKUP_ELIGIBLE"), false, 0)
            );
         }

         return DBUtil.isRowExist("SSPFIDOUserEnrollmentVsCredential", criteriaForEnrollmentCheck) ? "TRUE" : "FALSE";
      }
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      String attributeAction = requestObject.optString("ACTION", null);
      boolean isEdit = requestObject.optBoolean("IS_EDIT", false);
      boolean isEnrollmentLimitReached = isEnrollmentLimitReached(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId());
      boolean isFIDOSecureLinkQRMode = session.getAttribute("FIDO_SECURE_QR_STATE") != null
         && ((String)session.getAttribute("FIDO_SECURE_QR_STATE")).equalsIgnoreCase(FIDOConstants.SecureQRState.LINK_ACCESSED.getStringValue());

      try {
         if (requestObject.has("CREDENTIAL_NAME")) {
            requestObject.put("CREDENTIAL_NAME", StringUtil.decodeURIComponent(requestObject.getString("CREDENTIAL_NAME").trim()));
         }

         if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && attributeAction.equalsIgnoreCase("REMOVE")) {
            if (removeCredential(requestObject.getLong("CREDENTIAL_ID"))) {
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_DISENROLLMENT",
                  "DisEnroll",
                  MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                  1,
                  "adssp.common.text.success"
               );
               boolean isEnrolled = this.isEnrolled(
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), "", "", new JSONObject()
                  )
                  .equalsIgnoreCase("TRUE");
               responseObject.put("ENROLLMENT_REMOVAL_NOT_ALLOWED", isEnrolled);
               responseObject.put("sSTATUS", "adssp.common.text.success");
               throw new ADSSPException("SUCCESS");
            }

            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_DISENROLLMENT",
               "DisEnroll",
               MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
               3,
               "adssp.common.text.failure"
            );
            responseObject.put("eSTATUS", "adssp.common.text.failed");
         } else if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && attributeAction.equalsIgnoreCase("UPDATE")) {
            if (requestObject.getString("CREDENTIAL_NAME").isEmpty()) {
               responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.error.empty_credential_name");
               return;
            }

            if (isCredentialNameExist(requestObject.getLong("CREDENTIAL_ID"), requestObject.getString("CREDENTIAL_NAME"), enrollmentToken.getLoginId())) {
               responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.error.credential_name_exist");
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                  3,
                  responseObject.optString("eSTATUS", "adssp.common.text.failure")
               );
               return;
            }

            if (updateCredential(requestObject.getLong("CREDENTIAL_ID"), new String[]{"CREDENTIAL_NAME"}, requestObject)) {
               responseObject.put("sSTATUS", "adssp.common.text.success");
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                  1,
                  "adssp.common.text.success"
               );
               throw new ADSSPException("SUCCESS");
            }

            responseObject.put("eSTATUS", "adssp.common.text.failed");
         } else if (!requestObject.has("FIDO_ENROLLMENT_RESPONSE")) {
            if (requestObject.has("CREDENTIAL_NAME")) {
               if (isEnrollmentLimitReached) {
                  responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.enrollment_limit_reached");
                  return;
               }

               if (isFIDOSecureLinkQRMode && SessionFactory.getSession((String)session.getAttribute("mfa_transaction_id")) == null) {
                  responseObject.put("eSTATUS", "IS_FIDO_SECURE_QR_EXPIRED");
                  throw new ADSSPException("FIDO_SECURE_QR_EXPIRED");
               }

               if (requestObject.getString("CREDENTIAL_NAME").trim().isEmpty()) {
                  responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.error.empty_credential_name");
                  return;
               }

               if (session.getAttribute("FIDO_ENROLLMENT_RESPONSE") != null) {
                  if (isCredentialNameExist(null, requestObject.getString("CREDENTIAL_NAME"), enrollmentToken.getLoginId())) {
                     responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.error.credential_name_exist");
                     MFAAudit.addMFAEnrollmentLog(
                        requestObject,
                        enrollmentToken,
                        "SELF_ENROLLMENT",
                        "Enroll",
                        MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                        3,
                        responseObject.optString("eSTATUS", "adssp.common.text.failure")
                     );
                     return;
                  }

                  RegistrationData registrationData = (RegistrationData)session.getAttribute("FIDO_ENROLLMENT_RESPONSE");
                  JSONObject publicKeyCredentialCreationOptions = (JSONObject)session.getAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS");
                  int FIDOType = (Integer)session.getAttribute("FIDO_TYPE");
                  FIDOUtil.saveEnrollment(FIDOType, registrationData, publicKeyCredentialCreationOptions, requestObject, enrollmentToken);
                  session.removeAttribute("FIDO_ENROLLMENT_RESPONSE");
                  session.removeAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS");
                  session.removeAttribute("FIDO_TYPE");
                  boolean isPlatformAuth = FIDOType == FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal();
                  responseObject.put(
                     "sSTATUS", isPlatformAuth ? "adssp.domain_user.enrollment.fido.device_added" : "adssp.domain_user.enrollment.fido.security_key_added"
                  );
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_ENROLLMENT",
                     "Enroll",
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                     1,
                     "adssp.common.text.success"
                  );
                  throw new ADSSPException("REGISTRATION_SUCCESS");
               }

               responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.error.unexpected");
            } else if (requestObject.optBoolean("LOAD_SECURE_QR_CODE_IMAGE", false) && requestObject.optInt("FIDO_TYPE", 1) == 0) {
               if (session.getAttribute("mfa_transaction_id") == null) {
                  loadSecureQR(requestObject, responseObject, "ENROLLMENT");
               } else {
                  if (session.getAttribute("FIDO_SECURE_QR_STATE") != null
                     && ((String)session.getAttribute("FIDO_SECURE_QR_STATE"))
                        .equalsIgnoreCase(FIDOConstants.SecureQRState.VERIFICATION_SUCCEEDED.getStringValue())) {
                     MFAAudit.addMFAEnrollmentLog(
                        requestObject,
                        enrollmentToken,
                        "SELF_ENROLLMENT",
                        "Enroll",
                        MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                        1,
                        "adssp.common.text.success"
                     );
                     clearFIDOAuthTransaction(session, responseObject);
                     session.removeAttribute("FIDO_SECURE_QR_STATE");
                     throw new ADSSPException("REGISTRATION_SUCCESS");
                  }

                  responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
                  MFAAudit.addMFAEnrollmentLog(
                     requestObject,
                     enrollmentToken,
                     "SELF_ENROLLMENT",
                     "Enroll",
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                     3,
                     responseObject.optString("eSTATUS", "adssp.common.text.failure")
                  );
               }
            } else {
               if (session.getAttribute("FIDO_ENROLLMENT_RESPONSE") != null) {
                  session.removeAttribute("FIDO_ENROLLMENT_RESPONSE");
               }

               String fidoSecureQRState = (String)session.getAttribute("FIDO_SECURE_QR_STATE");
               if (fidoSecureQRState != null && fidoSecureQRState.equalsIgnoreCase(FIDOConstants.SecureQRState.LINK_GENERATED.getStringValue())) {
                  session.removeAttribute("FIDO_SECURE_QR_STATE");
                  clearFIDOAuthTransaction(session, new JSONObject());
               }

               responseObject.put(
                  "LOAD",
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID))
                     .optString("VERIFICATION_ENROLL_COMPONENT", null)
               );
               responseObject.put(
                  "ICON_CLASS",
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_ICON_CLASS", null)
               );
               responseObject.put("AUTH_DISPLAY_NAME", "adssp.enrollment.fido_auth.user_heading");
               if (!isEnrollmentLimitReached) {
                  JSONObject mfaProps = session.getAttribute("MFA_PROPS") != null ? (JSONObject)session.getAttribute("MFA_PROPS") : new JSONObject();
                  JSONObject configData = getConfigurationDetails(enrollmentToken.getPolicyId(), requestObject);
                  if (mfaProps.has("SESSION_EXPIRY_TIME") && Long.parseLong((String)mfaProps.get("SESSION_EXPIRY_TIME")) > 0L) {
                     configData.put("CREDENTIAL_CREATION_TIMEOUT", Long.parseLong((String)mfaProps.get("SESSION_EXPIRY_TIME")) * 60000L);
                  } else if (session.getAttribute("SESSION_EXPIRY_TIME") != null && Long.parseLong((String)session.getAttribute("SESSION_EXPIRY_TIME")) > 0L) {
                     configData.put("CREDENTIAL_CREATION_TIMEOUT", Long.parseLong((String)session.getAttribute("SESSION_EXPIRY_TIME")) * 60000L);
                  } else {
                     configData.put("CREDENTIAL_CREATION_TIMEOUT", 40000);
                  }

                  JSONObject publicKeyCredentialCreationOptions = FIDOUtil.getFIDOEnrollmentParam(enrollmentToken, configData);
                  String systemMFASession = MFAUtil.getSystemMFATypeFromSession(session);
                  if (!MFAUtil.hasOWATFASession(session) && !StringUtil.isEmpty(systemMFASession)) {
                     String machineMFACOSEAlgorithmType = com.manageengine.ads.fw.common.util.CommonUtil.getProductParamValue(
                        "FIDO_MACHINE_MFA_COSE_ALGORITHM_TYPE"
                     );
                     publicKeyCredentialCreationOptions.put(
                        "machineMFACOSEAlgorithmType",
                        StringUtil.isEmpty(machineMFACOSEAlgorithmType)
                              || !machineMFACOSEAlgorithmType.equals("-7") && !machineMFACOSEAlgorithmType.equals("-257")
                           ? COSEAlgorithmIdentifier.ES256.getValue()
                           : Integer.parseInt(machineMFACOSEAlgorithmType)
                     );
                     responseObject.put("MACHINE_MFA_CONCURRENT_ALLOWED_DEVICES_COUNT", 10);
                     responseObject.put("MACHINE_MFA_USER_PRESENCE_TIME_OUT", configData.optLong("CREDENTIAL_CREATION_TIMEOUT", 40000L));
                     responseObject.put("IS_SYSTEM_MFA", true);
                     responseObject.put("SYSTEM_MFA_TYPE", systemMFASession);
                     responseObject.put(
                        "ALLOW_FIDO_QR_FOR_MACHINE_LOGIN",
                        com.manageengine.ads.fw.common.util.CommonUtil.getProductParamValue("ALLOW_FIDO_QR_FOR_MACHINE_LOGIN")
                     );
                     responseObject.put("IS_MOBILE_SITE_ACCESS_RESTRICTED", String.valueOf(MobileUtil.isMobileSiteAccessRestricted()));
                  }

                  session.setAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS", publicKeyCredentialCreationOptions);
                  Boolean isFIDOEnabledForOfflineMFA = MFAConfigurationHandler.isOfflineMFAEnabledForAuthenticator(
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, enrollmentToken.getPolicyId()
                  );
                  requestObject.put("IS_OFFLINE_MFA_ENABLED_FOR_FIDO_AUTHENTICATOR", isFIDOEnabledForOfflineMFA);
                  requestObject.put("FIDO_CONFIG_DATA", configData);
                  responseObject.put("FIDO_TYPES", configData.getInt("FIDO_TYPES"));
                  responseObject.put("IS_ENROLLMENT_LIMIT_REACHED", false);
                  responseObject.put("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS", publicKeyCredentialCreationOptions);
                  responseObject.put("RESIDENT_KEY_OPTION", FIDOConstants.ResidentKeyRequirement.REQUIRED.getStringValue());
                  if (isFIDOSecureLinkQRMode && MobileUtil.isMobileSite(session)) {
                     this.loadListViewData(requestObject, responseObject);
                     responseObject.put("SESSION_EXPIRY_TIME", session.getAttribute("SESSION_EXPIRY_TIME"));
                  }
               } else {
                  responseObject.put("IS_ENROLLMENT_LIMIT_REACHED", true);
               }
            }
         } else {
            if (isEnrollmentLimitReached) {
               responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.enrollment_limit_reached");
               return;
            }

            if (isFIDOSecureLinkQRMode && SessionFactory.getSession((String)session.getAttribute("mfa_transaction_id")) == null) {
               responseObject.put("eSTATUS", "IS_FIDO_SECURE_QR_EXPIRED");
               throw new ADSSPException("FIDO_SECURE_QR_EXPIRED");
            }

            JSONObject authenticatorAttestationResponse = new JSONObject(StringUtil.decodeURIComponent(requestObject.getString("FIDO_ENROLLMENT_RESPONSE")));
            JSONObject publicKeyCredentialCreationOptionsx = (JSONObject)session.getAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS");
            if (isFIDOCredentialIdExist(authenticatorAttestationResponse.getString("id"), enrollmentToken.getLoginId())) {
               responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
               return;
            }

            RegistrationData registrationData = FIDOUtil.validateEnrollmentResponse(authenticatorAttestationResponse, publicKeyCredentialCreationOptionsx);
            JSONObject configDatax = getConfigurationDetails(enrollmentToken.getPolicyId(), requestObject);
            boolean isPasskeyAllowed = configDatax.getBoolean("IS_PASSKEY_ALLOWED");
            boolean isPasskey = registrationData.getAttestationObject().getAuthenticatorData().isFlagBE();
            if (!isPasskeyAllowed && isPasskey) {
               responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.error.passkey_not_allowed");
               return;
            }

            int configuredFIDOType = configDatax.getInt("FIDO_TYPES");
            int transportsBitValue = FIDOUtil.getTransportsBitValue(registrationData.getTransports());
            int currentCredentialFIDOType = isPasskey
                  || transportsBitValue != 0 && (transportsBitValue & 1) == 0 && (transportsBitValue & 2) == 0 && (transportsBitValue & 4) == 0
               ? FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()
               : FIDOConstants.AuthenticatorAttachment.SECURITY_KEY.ordinal();
            if (configuredFIDOType == FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()
                  && currentCredentialFIDOType == FIDOConstants.AuthenticatorAttachment.SECURITY_KEY.ordinal()
               || configuredFIDOType == FIDOConstants.AuthenticatorAttachment.SECURITY_KEY.ordinal()
                  && currentCredentialFIDOType == FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()
               || isFIDOSecureLinkQRMode && !isPasskey && currentCredentialFIDOType != FIDOConstants.AuthenticatorAttachment.SECURITY_KEY.ordinal()) {
               responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.error.not_configured_type");
               return;
            }

            session.setAttribute("FIDO_ENROLLMENT_RESPONSE", registrationData);
            session.setAttribute("FIDO_TYPE", currentCredentialFIDOType);
            responseObject.put("FIDO_CREDENTIAL_TYPE", currentCredentialFIDOType);
            boolean isPlatformAuth = currentCredentialFIDOType == FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal();
            responseObject.put(
               "sSTATUS", isPlatformAuth ? "adssp.domain_user.enrollment.fido.device_verified" : "adssp.domain_user.enrollment.fido.security_key_verified"
            );
         }
      } catch (ADSSPException var19) {
         throw var19;
      } catch (ValidationException var20) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.doEnrollmentAction() ::: " + var20.getMessage(), (Throwable)var20);
         if (!(var20 instanceof BadOriginException) && !(var20 instanceof BadRpIdException)) {
            responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
         } else {
            responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.error.invalid_rp_id");
         }

         MFAAudit.addMFAEnrollmentLog(
            requestObject,
            enrollmentToken,
            "SELF_ENROLLMENT",
            "Enroll",
            MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
            3,
            responseObject.optString("eSTATUS", "adssp.common.text.failure")
         );
      } catch (Exception var21) {
         responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.doEnrollmentAction() ::: " + var21.getMessage(), (Throwable)var21);
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Boolean isMobileSite = MobileUtil.isMobileSite(session);
      requestObject.put("LOGIN_ID", mfaProps.optLong("LOGIN_ID"));

      try {
         if (requestObject.has("FIDO_VERIFICATION_RESPONSE")) {
            JSONObject publicKeyCredentialRequestOptions = mfaProps.getJSONObject("PUBLICKEY_CREDENTIAL_REQUEST_OPTIONS");
            JSONObject credentialData = FIDOUtil.validateFIDOVerificationResponse(enrollmentToken, requestObject, publicKeyCredentialRequestOptions);
            if (updateCredential(
               getCredentialId(credentialData.getString("FIDO_CREDENTIAL_ID")),
               new String[]{"CURRENT_SIGNATURE_COUNTER", "LAST_USED_TIME", "LAST_USED_CLIENT_USER_AGENT"},
               credentialData
            )) {
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, "adssp.enrollment.fido_auth.heading", 1, "adssp.common.text.success"
               );
               responseObject.put("sSTATUS", "adssp.common.text.success");
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, "adssp.enrollment.fido_auth.heading", 6, "adssp.common.text.unexpected_error"
            );
            responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
         } else if (requestObject.optBoolean("LOAD_SECURE_QR_CODE_IMAGE", false)) {
            if (session.getAttribute("mfa_transaction_id") == null) {
               loadSecureQR(requestObject, responseObject, "MFA");
            } else {
               if (session.getAttribute("FIDO_SECURE_QR_STATE") != null
                  && ((String)session.getAttribute("FIDO_SECURE_QR_STATE"))
                     .equalsIgnoreCase(FIDOConstants.SecureQRState.VERIFICATION_SUCCEEDED.getStringValue())) {
                  MFAAudit.addMFAAccessAuthenticatorAudit(
                     MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, "adssp.enrollment.fido_auth.heading", 1, "adssp.common.text.success"
                  );
                  clearFIDOAuthTransaction(session, responseObject);
                  session.removeAttribute("FIDO_SECURE_QR_STATE");
                  responseObject.put("sSTATUS", "adssp.common.text.success");
                  throw new ADSSPException("VERIFICATION_SUCCESS");
               }

               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, "adssp.enrollment.fido_auth.heading", 6, "adssp.common.text.unexpected_error"
               );
               responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
            }
         } else {
            String fidoSecureQRState = (String)session.getAttribute("FIDO_SECURE_QR_STATE");
            if (fidoSecureQRState != null && fidoSecureQRState.equalsIgnoreCase(FIDOConstants.SecureQRState.LINK_GENERATED.getStringValue())) {
               session.removeAttribute("FIDO_SECURE_QR_STATE");
               clearFIDOAuthTransaction(session, new JSONObject());
            }

            responseObject.put(
               "LOAD",
               MFAConfigurationHandler.getAuthenticatorDetails()
                  .getJSONObject(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID))
                  .optString("VERIFICATION_AUTH_COMPONENT", null)
            );
            responseObject.put(
               "ICON_CLASS",
               MFAConfigurationHandler.getAuthenticatorDetails()
                  .getJSONObject(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID))
                  .optString("AUTHENTICATOR_ICON_CLASS", null)
            );
            responseObject.put("AUTH_DISPLAY_NAME", "adssp.enrollment.fido_auth.user_heading");
            this.loadVerificationData(requestObject, responseObject);
         }
      } catch (ADSSPException var10) {
         throw var10;
      } catch (ValidationException var11) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.doAuthenticate() ::: " + var11.getMessage(), (Throwable)var11);
         String tfaAuditStatus = "adssp.login.tfa.audit.fido.login_failed";
         responseObject.put("eSTATUS", "adssp.login.tfa.audit.fido.login_failed");
         if (var11 instanceof BadOriginException || var11 instanceof BadRpIdException) {
            tfaAuditStatus = "adssp.login.tfa.audit.fido.invalid_rp_id";
            responseObject.put("eSTATUS", "adssp.domain_user.enrollment.fido.error.invalid_rp_id");
         } else if (var11 instanceof NotAllowedCredentialIdException) {
            tfaAuditStatus = "adssp.login.tfa.audit.fido.not_allowed_credential_id";
            responseObject.put("eSTATUS", "adssp.domain_user.verification.fido.error.not_allowed_credential_id");
         } else if (var11 instanceof BadSignatureException) {
            tfaAuditStatus = "adssp.login.tfa.audit.fido.invalid_signature";
            responseObject.put("eSTATUS", "adssp.domain_user.verification.fido.error.invalid_signature");
         } else if (var11 instanceof MaliciousCounterValueException) {
            tfaAuditStatus = "adssp.login.tfa.audit.fido.invalid_signature_counter";
            responseObject.put("eSTATUS", "adssp.domain_user.verification.fido.error.invalid_signature_counter");
         }

         Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
            ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
            : true;
         MFAAudit.addMFAAccessAuthenticatorAudit(
            MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
            "adssp.enrollment.fido_auth.heading",
            isModuleEnabled && !tfaAuditStatus.equalsIgnoreCase("adssp.login.tfa.audit.fido.invalid_rp_id") ? 2 : 6,
            tfaAuditStatus
         );
         if (isModuleEnabled && !tfaAuditStatus.equalsIgnoreCase("adssp.login.tfa.audit.fido.invalid_rp_id")) {
            MFAUtil.enrollBlocking(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), false, requestObject);
         }

         if (isMobileSite) {
            this.loadVerificationData(requestObject, responseObject);
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.doAuthenticate() ::: " + var12.getMessage(), (Throwable)var12);
         responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
         if (isMobileSite) {
            this.loadVerificationData(requestObject, responseObject);
         }
      }
   }

   public void loadVerificationData(JSONObject requestObject, JSONObject responseObject) {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      JSONObject configData = getConfigurationDetails(enrollmentToken.getPolicyId(), requestObject);
      if (!configData.optBoolean("IS_NOT_CONFIGURED_FOR_POLICY", true)) {
         if (mfaProps.has("SESSION_EXPIRY_TIME") && mfaProps.getLong("SESSION_EXPIRY_TIME") > 0L) {
            configData.put("ASSERTION_GENERATION_TIMEOUT", mfaProps.getLong("SESSION_EXPIRY_TIME") * 60000L);
         }

         int fidoType = configData.getInt("FIDO_TYPES");
         JSONObject publicKeyCredentialRequestOptions = getFIDOVerificationParam(enrollmentToken.getLoginId(), fidoType, configData);
         mfaProps.put("PUBLICKEY_CREDENTIAL_REQUEST_OPTIONS", publicKeyCredentialRequestOptions);
         session.setAttribute("MFA_PROPS", mfaProps);
         int userEnrolledFIDOType = getUserEnrolledFIDOType(enrollmentToken.getLoginId());
         int configuredFIDOType = configData.getInt("FIDO_TYPES");
         responseObject.put("PUBLICKEY_CREDENTIAL_REQUEST_OPTIONS", publicKeyCredentialRequestOptions);
         if (!MFAUtil.hasOWATFASession(session) && !StringUtil.isEmpty(MFAUtil.getSystemMFATypeFromSession(session))) {
            responseObject.put("MACHINE_MFA_CONCURRENT_ALLOWED_DEVICES_COUNT", 10);
            responseObject.put("MACHINE_MFA_USER_PRESENCE_TIME_OUT", mfaProps.getLong("SESSION_EXPIRY_TIME") * 60000L);
            responseObject.put("IS_SYSTEM_MFA", true);
            responseObject.put("SYSTEM_MFA_TYPE", MFAUtil.getSystemMFATypeFromSession(session));
            responseObject.put(
               "ALLOW_FIDO_QR_FOR_MACHINE_LOGIN", com.manageengine.ads.fw.common.util.CommonUtil.getProductParamValue("ALLOW_FIDO_QR_FOR_MACHINE_LOGIN")
            );
            responseObject.put("IS_MOBILE_SITE_ACCESS_RESTRICTED", String.valueOf(MobileUtil.isMobileSiteAccessRestricted()));
         }

         responseObject.put("FIDO_TYPES", Math.min(userEnrolledFIDOType, configuredFIDOType));
      }
   }

   public static void loadOfflineMFAUserData(JSONObject authData, Long loginId) {
      try {
         long userEnrollmentId = getUserEnrollmentId(loginId);
         Criteria criteriaForPasskeyCredentials = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
         JSONArray passkeyCredentialsJSONArray = DBUtil.getTableData(
            "SSPFIDOUserEnrollmentVsCredential",
            criteriaForPasskeyCredentials,
            Arrays.asList(
               "FIDO_CREDENTIAL_ID",
               "CREDENTIAL_NAME",
               "FIDO_TYPE",
               "PUBLIC_KEY",
               "CURRENT_SIGNATURE_COUNTER",
               "TRANSPORT_TYPES",
               "IS_USER_VERIFIED_CREDENTIAL",
               "ENROLLED_CLIENT_USER_AGENT"
            )
         );
         JSONArray finalPasskeyCredentialsJSONArray = new JSONArray();
         if (passkeyCredentialsJSONArray != null) {
            for (int i = 0; i < passkeyCredentialsJSONArray.length(); i++) {
               JSONObject passkeyCredential = passkeyCredentialsJSONArray.getJSONObject(i);
               finalPasskeyCredentialsJSONArray.put(passkeyCredential);
            }
         }

         if (finalPasskeyCredentialsJSONArray.length() > 0) {
            authData.put("FIDO_USER_ID", getFIDOUserId(loginId));
            authData.put("PASSKEY_CREDENTIALS", finalPasskeyCredentialsJSONArray);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.loadOfflineMFAVerificationData() ::: " + var9.getMessage(), (Throwable)var9);
      }
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      new JSONArray();
      JSONArray devicePlatformEnrolledCredentials = new JSONArray();
      JSONArray securityKeyEnrolledCredentials = new JSONArray();

      try {
         Long userEnrollmentId = getUserEnrollmentId(enrollmentToken.getLoginId());
         if (userEnrollmentId == null) {
            responseObject.put("ENROLLED_CREDENTIALS", new JSONObject());
            return;
         }

         Criteria criteria = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
         JSONArray enrolledCredentials = DBUtil.getTableData(
            "SSPFIDOUserEnrollmentVsCredential", criteria, Arrays.asList("CREDENTIAL_ID", "CREDENTIAL_NAME", "FIDO_TYPE", "ENROLLED_TIME")
         );

         for (int i = 0; i < enrolledCredentials.length(); i++) {
            JSONObject credentialDetail = enrolledCredentials.getJSONObject(i);
            credentialDetail.put(
               "ENROLLED_TIME",
               TimeZoneUtil.getTimeInCustomFormat(credentialDetail.optLong("ENROLLED_TIME"), enrollmentToken.getLoginId(), (Locale)requestObject.opt("LOCALE"))
            );
            if (credentialDetail.getInt("FIDO_TYPE") == FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()) {
               devicePlatformEnrolledCredentials.put(credentialDetail);
            } else {
               securityKeyEnrolledCredentials.put(credentialDetail);
            }
         }

         responseObject.put(
            "ENROLLED_CREDENTIALS",
            new JSONObject().put("DEVICE_PLATFORM", devicePlatformEnrolledCredentials).put("SECURITY_KEY", securityKeyEnrolledCredentials)
         );
         responseObject.put("IS_FIDO_ENROLLMENT_ALLOWED", !isEnrollmentLimitReached(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId()));
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.loadListViewData() ::: " + var12.getMessage(), (Throwable)var12);
      }
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeID, JSONObject disEnrollData) throws Exception {
      JSONObject usersEnrollmentType = disEnrollData.optJSONObject("USERS_VS_ENROLLMENT_TYPE");

      try {
         DerivedColumn loginIds = MFAUtil.getDerivedColumnForDisenrollment(domainName, users, loginId);
         SelectQuery SQForUserEnrollmentIds = new SelectQueryImpl(Table.getTable("SSPFIDOUserEnrollment"));
         SQForUserEnrollmentIds.addSelectColumn(Column.getColumn("SSPFIDOUserEnrollment", "USER_ENROLLMENT_ID"));
         Criteria criteriaForUserEnrollmentIds = new Criteria(Column.getColumn("SSPFIDOUserEnrollment", "LOGIN_ID"), loginIds, 8);
         SQForUserEnrollmentIds.setCriteria(criteriaForUserEnrollmentIds);
         DerivedColumn userEnrollmentIds = new DerivedColumn("USER_ENROLLMENT_ID", SQForUserEnrollmentIds);
         userEnrollmentIds.setDataType("BIGINT");
         int queryConstant = isIN ? 8 : 9;
         Criteria criteriaForCredentialDelete = new Criteria(
            Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentIds, queryConstant
         );
         DataAccess.delete(criteriaForCredentialDelete);

         for (int i = 0; i < users.length; i++) {
            if ((1048576L & usersEnrollmentType.optLong(users[i])) == 1048576L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[i],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  "ADSelfService Plus Authentication".equalsIgnoreCase(domainName)
                     ? PolicyHandler.getPolicyName(PolicyHandler.getTechnicianPolicyID())
                     : PolicyHandler.getPolicyName(PolicyHandler.getPolicyId(domainName, users[i])),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  1,
                  "adssp.common.text.success"
               );
            }
         }

         logger.log(Level.INFO, "FIDOAuthenticator DisEnrolled Users ::: " + Arrays.toString((Object[])users));
      } catch (Exception var15) {
         Exception e = var15;

         for (int ix = 0; ix < users.length; ix++) {
            if ((1048576L & usersEnrollmentType.optLong(users[ix])) == 1048576L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[ix],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  "ADSelfService Plus Authentication".equalsIgnoreCase(domainName)
                     ? PolicyHandler.getPolicyName(PolicyHandler.getTechnicianPolicyID())
                     : PolicyHandler.getPolicyName(PolicyHandler.getPolicyId(domainName, users[ix])),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_DISPLAY_NAME"),
                  System.currentTimeMillis(),
                  disEnrollData.optString("IP_ADDRESS"),
                  disEnrollData.optString("HOST"),
                  disEnrollData.optString("USER_AGENT"),
                  3,
                  e.getMessage()
               );
            }
         }

         throw e;
      }
   }

   public static void updateRPId(String rpId) {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("SSPFIDOConfiguration");
         updateQuery.setUpdateColumn("RELYING_PARTY_IDENTIFIER", rpId);
         DBUtil.getPersistence().update(updateQuery);
      } catch (DataAccessException var2) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.updateRPId() ::: " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static void deleteAllCredentials() {
      try {
         Boolean isEnrollmentExists = DBUtil.isRowExist("SSPFIDOUserEnrollmentVsCredential", null);
         if (isEnrollmentExists) {
            EnrollmentSyncUpdate enrollmentSyncUpdate = new EnrollmentSyncUpdate(
               getConfigListAndUpdateTempTableFIDO(null),
               PolicyHandler.getDomainListForConfiguration(null, "SSPFIDOConfiguration", MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID),
               MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID
            );
            DeleteQuery deleteQueryForCredentialDelete = new DeleteQueryImpl("SSPFIDOUserEnrollmentVsCredential");
            DBUtil.getPersistence().delete(deleteQueryForCredentialDelete);
            logger.log(
               Level.INFO,
               "All FIDO Authenticator enrollment data has been deleted, as RP ID/Access URL server name is changed. FIDO Authenticator enrollment will not be usable if RP ID/Access URL server name is changed"
            );
            EnrollmentHandler.startEnrollmentSyncThread(enrollmentSyncUpdate);
         }
      } catch (DataAccessException var3) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.deleteAllCredentials() ::: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static boolean checkForInvalidAccessURLConf(String oldServerName, String currentServerName) {
      boolean isInvalidFIDOConf = false;
      if (!currentServerName.equalsIgnoreCase(oldServerName)) {
         String rpId = (String)DBUtil.getColumnValue("SSPFIDOConfiguration", "RELYING_PARTY_IDENTIFIER", (Criteria)null);
         isInvalidFIDOConf = !CommonUtil.isSubDomain(rpId, currentServerName);
      }

      return isInvalidFIDOConf;
   }

   public static boolean updateCredential(long credentialId, String[] columnNamesToBeUpdated, JSONObject columnValues) {
      try {
         Criteria criteriaForCredential = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"), credentialId, 0);
         DataObject credentialDataObject = DBUtil.getPersistenceLite().get("SSPFIDOUserEnrollmentVsCredential", criteriaForCredential);
         if (!credentialDataObject.isEmpty()) {
            Iterator it = credentialDataObject.getRows("SSPFIDOUserEnrollmentVsCredential");
            if (it.hasNext()) {
               Row credentialRow = (Row)it.next();

               for (String column : columnNamesToBeUpdated) {
                  if (columnValues.has(column)) {
                     credentialRow.set(column, columnValues.get(column));
                  }
               }

               credentialDataObject.updateRow(credentialRow);
               DBUtil.getPersistenceLite().update(credentialDataObject);
            }
         }

         return true;
      } catch (DataAccessException var12) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.updateCredential() ::: " + var12.getMessage(), (Throwable)var12);
         return false;
      }
   }

   public static boolean isAbleToRemove(EnrollmentToken enrollmentToken, JSONObject requestObject) throws Exception {
      try {
         JSONObject configData = getConfigurationDetails(enrollmentToken.getPolicyId(), new JSONObject());
         long userEnrollmentId = getUserEnrollmentId(enrollmentToken.getLoginId());
         int FIDOType = configData.getInt("FIDO_TYPES");
         int[] FIDOTypeCriteriaValue = FIDOType == 2
            ? new int[]{FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal(), FIDOConstants.AuthenticatorAttachment.SECURITY_KEY.ordinal()}
            : new int[]{FIDOType};
         Criteria criteriaForOptionalCredential = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
         criteriaForOptionalCredential = criteriaForOptionalCredential.and(
            new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"), requestObject.getLong("CREDENTIAL_ID"), 0)
         );
         criteriaForOptionalCredential = criteriaForOptionalCredential.and(
            new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "FIDO_TYPE"), FIDOTypeCriteriaValue, 9)
         );
         boolean isOptionalCredential = DBUtil.isRowExist("SSPFIDOUserEnrollmentVsCredential", criteriaForOptionalCredential);
         if (isOptionalCredential) {
            return true;
         } else {
            Criteria criteriaForEnrollmentCheck = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
            criteriaForEnrollmentCheck = criteriaForEnrollmentCheck.and(
               new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "FIDO_TYPE"), FIDOTypeCriteriaValue, 8)
            );
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPFIDOUserEnrollmentVsCredential"));
            selectQuery.setCriteria(criteriaForEnrollmentCheck);
            long enrolledCredentialCount = DBUtil.getCount(selectQuery).intValue();
            return enrolledCredentialCount > 1L;
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.isAbleToRemove() ::: " + var13.getMessage(), (Throwable)var13);
         return false;
      }
   }

   public static boolean removeCredential(Long credentialId) {
      try {
         DBUtil.delete("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID", credentialId, 0);
         return true;
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.removeCredential() ::: " + var2.getMessage(), (Throwable)var2);
         return false;
      }
   }

   public static JSONObject getFIDOVerificationParam(Long loginId, int fidoType, JSONObject configDetails) {
      JSONObject publicKeyCredentialRequestOptions = new JSONObject();
      publicKeyCredentialRequestOptions.put("challenge", FIDOUtil.generateChallenge());
      if (configDetails.has("ASSERTION_GENERATION_TIMEOUT")) {
         publicKeyCredentialRequestOptions.put("timeout", configDetails.getLong("ASSERTION_GENERATION_TIMEOUT"));
      }

      publicKeyCredentialRequestOptions.put("rpId", configDetails.getString("RELYING_PARTY_IDENTIFIER"));
      String port = AccessURLHandler.getServerPortNumber();
      if (!port.startsWith(":")) {
         port = ":" + port;
      }

      publicKeyCredentialRequestOptions.put("originUrl", "https://" + configDetails.getString("RELYING_PARTY_IDENTIFIER") + port);
      boolean isPasskeyAllowed = configDetails.getBoolean("IS_PASSKEY_ALLOWED");
      JSONArray allowedCredentials = getEnrolledCredential(fidoType, loginId, isPasskeyAllowed);
      publicKeyCredentialRequestOptions.put("allowCredentials", allowedCredentials);
      String userVerificationRequirement = FIDOConstants.UserVerificationRequirement.values()[configDetails.getInt("USER_VERIFICATION_REQUIREMENT")]
         .getStringValue();
      publicKeyCredentialRequestOptions.put("userVerification", userVerificationRequirement);
      return publicKeyCredentialRequestOptions;
   }

   public static JSONObject getConfigurationDetails(Long policyId, JSONObject requestObject) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      return getConfigurationDetails(policyId, rb);
   }

   public static JSONObject getConfigurationDetails(Long policyId, ADSSPResourceBundle rb) {
      JSONObject configDetails = MFAConfigurationHandler.getServerProps(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, policyId, "SSPFIDOConfiguration");
      if (!configDetails.optBoolean("IS_NOT_CONFIGURED_FOR_POLICY", true)) {
         configDetails.put("CONFIG_ID", MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, policyId));
      }

      JSONObject rpData = getRelyingPartyData(rb);
      configDetails.put("RELYING_PARTY_NAME", rpData.getString("RELYING_PARTY_NAME"));
      return configDetails;
   }

   public static boolean saveConfiguration(Long policyId, Long configId, JSONObject requestObject) throws Exception {
      JSONArray FIDO_TYPES = requestObject.getJSONArray("FIDO_TYPES");
      if (FIDO_TYPES.length() == 2) {
         requestObject.put("FIDO_TYPES", 2);
      } else {
         requestObject.put("FIDO_TYPES", FIDO_TYPES.get(0));
      }

      return MFAConfigurationHandler.setServerDetails(
         MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, policyId, configId, "SSPFIDOConfiguration", requestObject
      );
   }

   public static void setConfiguredUsernamePattern(JSONObject configDetails) {
      String userNamePattern = configDetails.getString("USER_NAME_PATTERN");
      Pattern pattern = Pattern.compile("%(.*?)%");
      Matcher match = pattern.matcher(userNamePattern);
      String prefix = match.find() ? match.group(0) : "%domainFlatName%";
      configDetails.put("USERNAME_PREFIX", prefix);
      prefix = new JSONArray(SUPPORTED_USERNAME_PREFIX_SUFFIX_LABEL)
         .get(getUserNamePrefixSuffixIndex(match.group(0), new JSONArray(SUPPORTED_USERNAME_PREFIX_SUFFIX_VALUE)))
         .toString();
      String infix = match.find() ? match.group(0) : "%\\%";
      configDetails.put("USERNAME_INFIX", infix);
      infix = new JSONArray(SUPPORTED_USERNAME_INFIX_LABEL)
         .get(getUserNamePrefixSuffixIndex(match.group(0), new JSONArray(SUPPORTED_USERNAME_INFIX_VALUE)))
         .toString();
      String sufix = match.find() ? match.group(0) : "%userName%";
      configDetails.put("USERNAME_SUFFIX", sufix);
      sufix = new JSONArray(SUPPORTED_USERNAME_PREFIX_SUFFIX_LABEL)
         .get(getUserNamePrefixSuffixIndex(match.group(0), new JSONArray(SUPPORTED_USERNAME_PREFIX_SUFFIX_VALUE)))
         .toString();
      configDetails.put("CONFIGURED_USER_NAME_PATTERN", (prefix + infix + sufix).replaceAll("EMPTY", ""));
   }

   public static void setConfiguredFIDOType(JSONObject configDetails, JSONObject requestObject) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      int FIDOType = configDetails.getInt("FIDO_TYPES");
      switch (FIDOType) {
         case 0:
            configDetails.put("CONFIGURED_FIDO_TYPES_TEXT", rb.getString(FIDO_TYPES_LABEL[1]));
            configDetails.put("FIDO_TYPES", new JSONArray().put(FIDO_TYPES_VALUE[1]));
            break;
         case 1:
            configDetails.put("CONFIGURED_FIDO_TYPES_TEXT", rb.getString(FIDO_TYPES_LABEL[0]));
            configDetails.put("FIDO_TYPES", new JSONArray().put(FIDO_TYPES_VALUE[0]));
            break;
         case 2:
            configDetails.put("CONFIGURED_FIDO_TYPES_TEXT", rb.getString(FIDO_TYPES_LABEL[0]) + ", " + rb.getString(FIDO_TYPES_LABEL[1]));
            configDetails.put("FIDO_TYPES", defaultFIDOTypes);
      }
   }

   public static int getUserNamePrefixSuffixIndex(String value, JSONArray array) {
      int userNamePrefixSufixIndex = 0;

      for (int i = 0; i < array.length(); i++) {
         if (value.equals(array.get(i))) {
            userNamePrefixSufixIndex = i;
            break;
         }
      }

      return userNamePrefixSufixIndex;
   }

   public static boolean isAnyFIDOConfigEnabled() {
      Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, 0);
      return DBUtil.isRowExist("SSPAuthConfigVsPolicies", criteria);
   }

   public static boolean isEnrollmentLimitReached(Long loginId, Long policyId) {
      Long configId = MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, policyId);
      Criteria criteriaForConfigCount = new Criteria(Column.getColumn("SSPFIDOConfiguration", "CONFIG_ID"), configId, 0);
      int allowedEnrollmentCount = (Integer)DBUtil.getColumnValue("SSPFIDOConfiguration", "MAXIMUM_ENROLLMENT_COUNT", criteriaForConfigCount);
      int currentEnrolledCount = 0;
      Long userEnrollmentId = getUserEnrollmentId(loginId);
      if (userEnrollmentId != null) {
         Criteria criteriaForEnrollmentCount = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
         currentEnrolledCount = DBUtil.getRowsCount("SSPFIDOUserEnrollmentVsCredential", criteriaForEnrollmentCount);
      }

      return currentEnrolledCount >= allowedEnrollmentCount;
   }

   public static boolean isFIDOUserIdentityExist(Long loginId) {
      boolean status = false;
      if (DBUtil.isRowExist(new String[]{"LOGIN_ID"}, new Long[]{loginId}, new int[]{0}, new boolean[]{true}, "SSPFIDOUserEnrollment")) {
         status = true;
      }

      return status;
   }

   public static Long getUserEnrollmentId(Long loginId) {
      Long userEnrollmentId = null;
      JSONObject userIdObject = DBUtil.getColumnsValue(
         "SSPFIDOUserEnrollment", new String[]{"USER_ENROLLMENT_ID"}, new Criteria(Column.getColumn("SSPFIDOUserEnrollment", "LOGIN_ID"), loginId, 0)
      );
      if (userIdObject != null && userIdObject.has("USER_ENROLLMENT_ID")) {
         userEnrollmentId = userIdObject.getLong("USER_ENROLLMENT_ID");
      }

      return userEnrollmentId;
   }

   public static String getFIDOUserId(Long loginId) {
      String FIDOUserId = null;
      JSONObject FIDOUserIdObject = DBUtil.getColumnsValue(
         "SSPFIDOUserEnrollment", new String[]{"FIDO_USER_ID"}, new Criteria(Column.getColumn("SSPFIDOUserEnrollment", "LOGIN_ID"), loginId, 0)
      );
      if (FIDOUserIdObject != null && FIDOUserIdObject.has("FIDO_USER_ID")) {
         FIDOUserId = FIDOUserIdObject.getString("FIDO_USER_ID");
      }

      return FIDOUserId;
   }

   public static String getFIDOUserName(String loginName, String domainName, String userNamePattern) {
      try {
         if (domainName.equalsIgnoreCase("ADSelfService Plus Authentication")) {
            userNamePattern = loginName + "@" + "ADSelfServicePlus";
         } else {
            if (userNamePattern.toLowerCase().contains("userName%".toLowerCase())) {
               userNamePattern = userNamePattern.replace("%userName%", loginName.toLowerCase());
               userNamePattern = userNamePattern.replace("%capsUserName%", loginName.toUpperCase());
            }

            boolean hasUserPrincipalNamePattern = userNamePattern.toLowerCase().contains("userPrincipalName%".toLowerCase());
            boolean hasEmailIdPattern = userNamePattern.toLowerCase().contains("emailId%".toLowerCase());
            if (hasUserPrincipalNamePattern || hasEmailIdPattern) {
               Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
               ArrayList<String> requiredAttribute = new ArrayList<>(Arrays.asList("userPrincipalName", "mail"));
               String userPrincipalName = "";
               String emailId = "";
               Properties userDetails = UserUtil.getObjValList(loginName, properties, requiredAttribute);
               if (userDetails.get("userPrincipalName") != null) {
                  userPrincipalName = (String)((ArrayList)userDetails.get("userPrincipalName")).get(0);
               }

               if (userDetails.get("mail") != null) {
                  emailId = (String)((ArrayList)userDetails.get("mail")).get(0);
                  if (emailId == null || emailId.isEmpty()) {
                     emailId = loginName;
                  }
               }

               if (hasUserPrincipalNamePattern && "".equals(userPrincipalName) || hasEmailIdPattern && "".equals(emailId)) {
                  throw new Exception("adssp.login.tfa.duoweb_username_error");
               }

               userNamePattern = userNamePattern.replace("%userPrincipalName%", userPrincipalName.toLowerCase());
               userNamePattern = userNamePattern.replace("%capsUserPrincipalName%", userPrincipalName.toUpperCase());
               userNamePattern = userNamePattern.replace("%emailId%", emailId);
            }

            if (userNamePattern.toLowerCase().contains("domainDNSName%".toLowerCase())) {
               String domainDNSName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DNS_NAME");
               userNamePattern = userNamePattern.replace("%domainDNSName%", domainDNSName.toLowerCase());
               userNamePattern = userNamePattern.replace("%capsDomainDNSName%", domainDNSName.toUpperCase());
            }

            if (userNamePattern.toLowerCase().contains("domainFlatName%".toLowerCase())) {
               String domainFlatName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_FLAT_NAME");
               userNamePattern = userNamePattern.replace("%domainFlatName%", domainFlatName.toLowerCase());
               userNamePattern = userNamePattern.replace("%capsDomainFlatName%", domainFlatName.toUpperCase());
            }

            userNamePattern = userNamePattern.replace("%\\%", "\\");
            userNamePattern = userNamePattern.replace("%@%", "@");
            userNamePattern = userNamePattern.replace("%%", "");
            if (userNamePattern.isEmpty() || "".equals(userNamePattern) || "\\".equals(userNamePattern) || "@".equals(userNamePattern)) {
               throw new Exception("adssp.login.tfa.duoweb_username_error");
            }
         }
      } catch (Exception var10) {
         userNamePattern = loginName + "@" + DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.getFIDOUserName() ::: " + var10.getMessage(), (Throwable)var10);
      }

      return userNamePattern;
   }

   public static long getCredentialId(String fidoCredentialId) {
      long userEnrollmentId = 0L;
      JSONObject credentialIdObject = DBUtil.getColumnsValue(
         "SSPFIDOUserEnrollmentVsCredential",
         new String[]{"CREDENTIAL_ID"},
         new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "FIDO_CREDENTIAL_ID"), fidoCredentialId, 0)
      );
      if (credentialIdObject != null && credentialIdObject.has("CREDENTIAL_ID")) {
         userEnrollmentId = credentialIdObject.getLong("CREDENTIAL_ID");
      }

      return userEnrollmentId;
   }

   public static boolean isFIDOCredentialIdExist(String fidoCredentialId, Long loginId) {
      Long userEnrollmentId = getUserEnrollmentId(loginId);
      if (userEnrollmentId == null) {
         return false;
      } else {
         Criteria criteria = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "FIDO_CREDENTIAL_ID"), fidoCredentialId, 0));
         return DBUtil.isRowExist("SSPFIDOUserEnrollmentVsCredential", criteria);
      }
   }

   public static boolean isCredentialNameExist(Long credentialId, String credentialName, Long loginId) {
      Long userEnrollmentId = getUserEnrollmentId(loginId);
      if (userEnrollmentId == null) {
         return false;
      } else {
         Criteria criteria = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_NAME"), credentialName, 0));
         if (credentialId != null) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"), credentialId, 1));
         }

         return DBUtil.isRowExist("SSPFIDOUserEnrollmentVsCredential", criteria);
      }
   }

   public static JSONObject getRelyingPartyData(ADSSPResourceBundle rb) {
      JSONObject data = new JSONObject();

      try {
         String defaultRPName = rb.getString("adssp.common.text.product_title");
         String rpName = ADSSPPersUtil.getLogoProps().getString("TITLE");
         if (rpName.equals("adssp.common.text.product_title")) {
            rpName = defaultRPName;
         }

         data.put("RELYING_PARTY_NAME", rpName);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in FIDOAuthenticator.getRelyingPartyData() ::: " + var4.getMessage(), (Throwable)var4);
      }

      return data;
   }

   public static JSONArray getEnrolledCredential(int fidoType, Long loginId, boolean isPasskeyAllowed) {
      JSONArray publicKeyCredentialDescriptors = new JSONArray();
      Long userEnrollmentId = getUserEnrollmentId(loginId);
      if (userEnrollmentId == null) {
         return publicKeyCredentialDescriptors;
      } else {
         Criteria criteria = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "USER_ENROLLMENT_ID"), userEnrollmentId, 0);
         if (fidoType != 2) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "FIDO_TYPE"), fidoType, 0));
         }

         if (!isPasskeyAllowed) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "IS_BACKUP_ELIGIBLE"), false, 0));
         }

         publicKeyCredentialDescriptors = DBUtil.getTableData(
            "SSPFIDOUserEnrollmentVsCredential", criteria, Arrays.asList("FIDO_CREDENTIAL_ID", "TRANSPORT_TYPES", "IS_BACKUP_ELIGIBLE", "FIDO_TYPE")
         );
         if (publicKeyCredentialDescriptors != null) {
            for (int i = 0; i < publicKeyCredentialDescriptors.length(); i++) {
               JSONObject publicKeyCredentialDescriptor = publicKeyCredentialDescriptors.getJSONObject(i);
               publicKeyCredentialDescriptor.put("type", "public-key");
               publicKeyCredentialDescriptor.put("id", publicKeyCredentialDescriptor.getString("FIDO_CREDENTIAL_ID"));
               publicKeyCredentialDescriptor.put("transports", FIDOUtil.getTransportsArray(publicKeyCredentialDescriptor.getInt("TRANSPORT_TYPES")));
               publicKeyCredentialDescriptor.remove("FIDO_CREDENTIAL_ID");
            }
         }

         return publicKeyCredentialDescriptors;
      }
   }

   public static int getUserEnrolledFIDOType(Long loginId) {
      long userEnrollmentId = getUserEnrollmentId(loginId);
      boolean isDevicePlatformAuthEnrolled = DBUtil.isRowExist(
         new String[]{"USER_ENROLLMENT_ID", "FIDO_TYPE"},
         new Long[]{userEnrollmentId, (long)FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()},
         new int[]{0, 0, 0},
         new boolean[]{true, true, true},
         "SSPFIDOUserEnrollmentVsCredential"
      );
      boolean isSecurityKeyAuthEnrolled = DBUtil.isRowExist(
         new String[]{"USER_ENROLLMENT_ID", "FIDO_TYPE"},
         new Long[]{userEnrollmentId, (long)FIDOConstants.AuthenticatorAttachment.SECURITY_KEY.ordinal()},
         new int[]{0, 0, 0},
         new boolean[]{true, true, true},
         "SSPFIDOUserEnrollmentVsCredential"
      );
      int FIDOType = -1;
      if (isDevicePlatformAuthEnrolled && isSecurityKeyAuthEnrolled) {
         FIDOType = 2;
      } else if (isDevicePlatformAuthEnrolled) {
         FIDOType = 0;
      } else if (isSecurityKeyAuthEnrolled) {
         FIDOType = 1;
      }

      return FIDOType;
   }

   @Override
   public void handleBack(JSONObject requestObject, String operation) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      String fidoSecureQRState = (String)session.getAttribute("FIDO_SECURE_QR_STATE");
      if (fidoSecureQRState != null && fidoSecureQRState.equalsIgnoreCase(FIDOConstants.SecureQRState.LINK_GENERATED.getStringValue())) {
         session.removeAttribute("FIDO_SECURE_QR_STATE");
         clearFIDOAuthTransaction(session, new JSONObject());
      }

      if (operation.equals("MFA")) {
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         mfaProps.remove("PUBLICKEY_CREDENTIAL_REQUEST_OPTIONS");
      } else if (operation.equals("ENROLLMENT")) {
         session.removeAttribute("PUBLICKEY_CREDENTIAL_CREATION_OPTIONS");
         session.removeAttribute("FIDO_ENROLLMENT_RESPONSE");
         session.removeAttribute("FIDO_TYPE");
      }
   }

   @Override
   public Boolean isBackAllowedNow(JSONObject requestObject, JSONObject responseObject, Integer optionAuthCount, Integer noOfFactors, String operation) throws Exception {
      Boolean allowBackOption = false;
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      if (operation.equals("MFA")) {
         allowBackOption = MultiFactAuthenticatorInterface.super.isBackAllowedNow(requestObject, responseObject, optionAuthCount, noOfFactors, operation);
      } else if (operation.equals("ENROLLMENT")) {
         Boolean hasFidoResponse = session.getAttribute("FIDO_ENROLLMENT_RESPONSE") != null;
         Boolean isChooseVerify = session.getAttribute("CHOOSE_VERIFICATION") != null;
         if (isChooseVerify && session.getAttribute("DISABLED_AUTH_LIST") != null) {
            JSONArray disabledAuthList = (JSONArray)session.getAttribute("DISABLED_AUTH_LIST");
            Integer remainAuthCount = optionAuthCount - disabledAuthList.length();
            if (noOfFactors < remainAuthCount || hasFidoResponse) {
               allowBackOption = true;
            }
         } else if (isChooseVerify || hasFidoResponse) {
            allowBackOption = true;
         }
      }

      return allowBackOption;
   }

   public static void loadSecureQR(JSONObject requestObject, JSONObject responseObject, String mfaAction) {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject mfaTransactionProps = new JSONObject();
      JSONArray enrollmentModules = new JSONArray();
      JSONObject enrollModule = new JSONObject();
      String fidoSecureLink = "";

      try {
         Long fidoSecureLinkModeSessionExpiryTime = System.currentTimeMillis() + (long)SendSecureLink.getSecureLinkExpireTime() * 60L * 1000L;
         if (session.getAttribute("PSS_PROPS") != null) {
            mfaTransactionProps.put("PSS_PROPS", session.getAttribute("PSS_PROPS"));
         }

         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         JSONArray authDetails = new JSONArray();
         JSONObject authObject = new JSONObject();
         authObject.put("IS_ENABLED", true);
         authObject.put("PRIORITY", 0);
         authObject.put("AUTHENTICATOR_ID", MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID);
         authObject.put("IS_MANDATORY", true);
         authDetails.put(authObject);
         String pssOperation = session.getAttribute("PSS_OPERATION") != null ? session.getAttribute("PSS_OPERATION").toString() : null;
         if (StringUtil.isEmpty(pssOperation) || pssOperation.equalsIgnoreCase("TWOFACTOR") || pssOperation.equalsIgnoreCase("ENROLLMENT")) {
            enrollModule.put("MODULE_ID", MFAUtil.getMFAAccessModuleId("LOGON", "MACHINE"));
         } else if ("reset".equalsIgnoreCase(pssOperation)) {
            enrollModule.put("MODULE_ID", MFAUtil.getMFAAccessModuleId("RESET_PASSWORD", "PRODUCT"));
         } else if ("unlock".equalsIgnoreCase(pssOperation)) {
            enrollModule.put("MODULE_ID", MFAUtil.getMFAAccessModuleId("UNLOCK_ACCOUNT", "PRODUCT"));
         }

         enrollModule.put("NO_OF_FACTORS", 1);
         enrollModule.put("AUTH_DETAILS", authDetails);
         enrollmentModules.put(enrollModule);
         mfaTransactionProps.put("ENROLL_MODULES", enrollmentModules)
            .put("LICENSE_COMPONENT", LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId())
            .put("LOGIN_ID", enrollmentToken.getLoginId())
            .put("POLICY_ID", enrollmentToken.getPolicyId())
            .put("LOGIN_NAME", enrollmentToken.getLoginName())
            .put("DOMAIN_NAME", enrollmentToken.getDomainName())
            .put("RESPONSE_API", requestObject.optString("CONTEXT_PATH") + "/SecureLinkMFAResponse.cc");
         EnrollmentToken transactionEnrollmentToken = new EnrollmentToken(
            enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), mfaTransactionProps
         );
         transactionEnrollmentToken.setEnrollAllowed(true);
         mfaTransactionProps.put("ENROLLMENT_TOKEN", transactionEnrollmentToken);
         mfaTransactionProps.remove("ENROLL_MODULES");
         mfaTransactionProps.remove("LICENSE_COMPONENT");
         mfaTransactionProps.remove("LOGIN_ID");
         mfaTransactionProps.remove("POLICY_ID");
         mfaTransactionProps.remove("LOGIN_NAME");
         mfaTransactionProps.remove("DOMAIN_NAME");
         if (!"MFA".equals(mfaAction)) {
            JSONObject mfaProps = new JSONObject();
            mfaProps.put("ERROR_API", requestObject.optString("CONTEXT_PATH") + "/SecureLinkMFAResponse.cc");
            mfaProps.put("REDIRECT_TO", requestObject.optString("CONTEXT_PATH") + "/SecureLinkMFAResponse.cc");
            mfaProps.put("DOMAIN_USER_NAME", enrollmentToken.getLoginName());
            mfaProps.put("DOMAIN_NAME", enrollmentToken.getDomainName());
            mfaProps.put("POLICY_ID", enrollmentToken.getPolicyId());
            JSONObject mfaClientProps = new JSONObject();
            mfaClientProps.put("OPERATION", mfaAction);
            session.setAttribute("MFA_CLIENT_PROPS", mfaClientProps);
            mfaTransactionProps.put("IS_FIDO_MACHINE_MFA_ENROLLMENT", true);
            JSONObject pssProps = (JSONObject)session.getAttribute("PSS_PROPS");
            mfaTransactionProps.put(
               "SESSION_EXPIRY_TIME", pssProps != null ? pssProps.optString("SESSION_EXPIRY_TIME") : session.getAttribute("SESSION_EXPIRY_TIME")
            );
            mfaTransactionProps.put("MFA_CLIENT_PROPS", mfaClientProps);
            mfaTransactionProps.put("MFA_PROPS", mfaProps);
         } else {
            JSONObject mfaProps = session.getAttribute("MFA_PROPS") != null ? (JSONObject)session.getAttribute("MFA_PROPS") : new JSONObject();
            JSONObject mfaSessionProps = new JSONObject(mfaProps.toString());
            mfaSessionProps.put("MFA_NO_OF_FACTORS", 1);
            mfaSessionProps.put("ERROR_API", requestObject.optString("CONTEXT_PATH") + "/SecureLinkMFAResponse.cc");
            mfaSessionProps.put("REDIRECT_TO", requestObject.optString("CONTEXT_PATH") + "/SecureLinkMFAResponse.cc");
            mfaSessionProps.put("DOMAIN_USER_NAME", enrollmentToken.getLoginName());
            mfaSessionProps.put("DOMAIN_NAME", enrollmentToken.getDomainName());
            mfaSessionProps.put("POLICY_ID", enrollmentToken.getPolicyId());
            mfaSessionProps.put("IS_FROM_TFA", false);
            JSONArray authFactorTokenList = mfaSessionProps.getJSONArray("AUTH_FACTOR_TOKEN");
            JSONArray fidoSecureLinkAuthFactorTokenList = new JSONArray();

            for (int i = 0; i < authFactorTokenList.length(); i++) {
               if ((new AuthFactorToken(authFactorTokenList.get(i).toString())).authenticatorId == MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID) {
                  fidoSecureLinkAuthFactorTokenList.put(new AuthFactorToken(authFactorTokenList.get(i).toString()));
                  break;
               }
            }

            mfaSessionProps.put("AUTH_FACTOR_TOKEN", fidoSecureLinkAuthFactorTokenList);
            mfaTransactionProps.put("IS_FIDO_MACHINE_MFA_AUTHENTICATION", true);
            mfaTransactionProps.put("MFA_ACCESS_AUDIT_ID", session.getAttribute("MFA_ACCESS_AUDIT_ID"));
            mfaTransactionProps.put("MFA_PROPS", mfaSessionProps);
            mfaTransactionProps.put("MFA_CLIENT_PROPS", session.getAttribute("MFA_CLIENT_PROPS"));
         }

         String mfaTransId = SessionFactory.createSession(mfaTransactionProps, fidoSecureLinkModeSessionExpiryTime);
         requestObject.put("mfa_transaction_id", mfaTransId);
         JSONObject mfaClientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
         JSONObject secureLinkProps = new JSONObject();
         secureLinkProps.put("LOGIN_ID", enrollmentToken.getLoginId());
         secureLinkProps.put("OPERATION", mfaClientProps.optString("OPERATION", null));
         secureLinkProps.put("mfa_transaction_id", requestObject.optString("mfa_transaction_id"));
         secureLinkProps.put("FIDO_SECURE_QR_STATE", FIDOConstants.SecureQRState.LINK_GENERATED.getStringValue());
         session.setAttribute("mfa_transaction_id", requestObject.optString("mfa_transaction_id"));
         fidoSecureLink = SendSecureLink.getSecureLink(secureLinkProps);
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "FIDOAuthenticator :: Unable to generate the secure link: " + var19.getStackTrace());
      }

      if (!StringUtil.isEmpty(fidoSecureLink)) {
         responseObject.put("FIDO_SECURE_LINK_QR_CODE", ImageUtil.getQRImageAsBase64String(fidoSecureLink, 150));
         session.setAttribute("FIDO_SECURE_QR_STATE", FIDOConstants.SecureQRState.LINK_GENERATED.getStringValue());
      } else {
         responseObject.put("eSTATUS", "adssp.domain_user.verification.fido_emfa.error.unable_to_fetch_secure_link");
      }
   }

   public static void getFIDOAuthStatus(HttpSession session, JSONObject responseObject) {
      try {
         String mfaTransId = session.getAttribute("mfa_transaction_id") != null ? session.getAttribute("mfa_transaction_id").toString() : null;
         JSONObject sessionMFAProps = SessionFactory.getSession(mfaTransId);
         if (sessionMFAProps == null) {
            responseObject.put("eSTATUS", "adssp.mfa.endpoint.api.status_msg.session_invalid");
            logger.log(Level.INFO, "FIDOAuthenticator :: authenticate : Invalid MFA Session transaction");
         } else {
            JSONObject mfaProps = sessionMFAProps.optJSONObject("MFA_PROPS");
            String fidoSecureLinkStatus = mfaProps != null && !mfaProps.isEmpty() ? mfaProps.optString("FIDO_SECURE_QR_AUTH_STATUS") : "";
            if ("allow".equalsIgnoreCase(fidoSecureLinkStatus)) {
               session.setAttribute("FIDO_SECURE_QR_STATE", FIDOConstants.SecureQRState.VERIFICATION_SUCCEEDED.getStringValue());
               responseObject.put("sSTATUS", "adssp.configuration.mfa.auth_settings.verification_success_message");
            } else if ("deny".equalsIgnoreCase(fidoSecureLinkStatus)) {
               session.setAttribute("FIDO_SECURE_QR_STATE", FIDOConstants.SecureQRState.VERIFICATION_FAILED.getStringValue());
               responseObject.put("eSTATUS", "adssp.configuration.mfa.auth_settings.verification_failure_message");
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "FIDOAuthenticator:: getFIDOAuthStatus : Exception - ", (Throwable)var6);
         responseObject.put("eSTATUS", "adssp.domain_user.my_group.status_common_error");
      }
   }

   public static void clearFIDOAuthTransaction(HttpSession session, JSONObject responseObject) {
      try {
         String mfaTransId = session.getAttribute("mfa_transaction_id") != null ? session.getAttribute("mfa_transaction_id").toString() : null;
         SessionFactory.deleteSession(mfaTransId);
         session.removeAttribute("mfa_transaction_id");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "FIDOAuthenticator:: clearFIDOAuthTransaction : Exception - ", (Throwable)var3);
         responseObject.put("eSTATUS", "error");
      }
   }

   public static Set<Long> getConfigListAndUpdateTempTableFIDO(Long configId) {
      Set<Long> confidIdSet = null;

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPFIDOUserEnrollment"));
         Join join = new Join(
            Table.getTable("SSPFIDOUserEnrollment"),
            new Table("SSPFIDOUserEnrollmentVsCredential"),
            new String[]{"USER_ENROLLMENT_ID"},
            new String[]{"USER_ENROLLMENT_ID"},
            2
         );
         Join joinUserEnrollmentPolicyConfigTable = new Join(
            Table.getTable("SSPFIDOUserEnrollmentVsCredential"), new Table("SSPFIDOConfiguration"), new String[]{"CONFIG_ID"}, new String[]{"CONFIG_ID"}, 2
         );
         selectQuery.addJoin(join);
         selectQuery.addJoin(joinUserEnrollmentPolicyConfigTable);
         if (configId != null) {
            confidIdSet = new HashSet<>();
            confidIdSet.add(configId);
            Criteria criteria = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CONFIG_ID"), configId, 0);
            selectQuery.setCriteria(criteria);
         } else {
            confidIdSet = EnrollmentHandler.getAllConfigId("SSPFIDOUserEnrollmentVsCredential");
         }

         Column authenticatorIDColumn = Column.createFunction("DUMMY_COL", new Object[]{MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID});
         authenticatorIDColumn.setType(-5);
         authenticatorIDColumn.setColumnAlias("AUTHENTICATOR_ID");
         Column actionTypeColumn = Column.createFunction("DUMMY_COL", new Object[]{2});
         actionTypeColumn.setType(-6);
         actionTypeColumn.setColumnAlias("ACTION_TYPE");
         selectQuery.addSelectColumn(Column.getColumn("SSPFIDOUserEnrollment", "LOGIN_ID"));
         selectQuery.addSelectColumn(authenticatorIDColumn);
         selectQuery.addSelectColumn(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CONFIG_ID"));
         selectQuery.addSelectColumn(actionTypeColumn);
         String[] cols = new String[]{"LOGIN_ID", "AUTHENTICATOR_ID", "AUTH_CONFIG_ID", "ACTION_TYPE"};
         InsertQueryImpl iq = new InsertQueryImpl("SSPUserEnrollmentUpdateBuffer", cols, selectQuery, Condition.ON_DUPLICATE_PK_IGNORE);
         DBUtil.getPersistence().add(iq);
      } catch (Exception var9) {
         logger.log(Level.WARNING, "Exception in FIDOAuthenticator.getConfigListAndUpdateTempTableFIDO() ::: " + var9.getMessage(), (Throwable)var9);
      }

      return confidIdSet;
   }

   static {
      for (int i = 0; i < SUPPORTED_USERNAME_PREFIX_SUFFIX_LABEL.length; i++) {
         supportedUsernamePrefixSuffixParam.put(
            new JSONObject().put("CLIENT_VALUE", SUPPORTED_USERNAME_PREFIX_SUFFIX_LABEL[i]).put("SERVER_VALUE", SUPPORTED_USERNAME_PREFIX_SUFFIX_VALUE[i])
         );
      }

      for (int i = 0; i < SUPPORTED_USERNAME_INFIX_LABEL.length; i++) {
         supportedUsernameInfixParam.put(
            new JSONObject().put("CLIENT_VALUE", SUPPORTED_USERNAME_INFIX_LABEL[i]).put("SERVER_VALUE", SUPPORTED_USERNAME_INFIX_VALUE[i])
         );
      }

      for (int i = 0; i < FIDO_TYPES_LABEL.length; i++) {
         fidoTypesParam.put(new JSONObject().put("CLIENT_VALUE", FIDO_TYPES_LABEL[i]).put("SERVER_VALUE", FIDO_TYPES_VALUE[i]));
      }

      for (int i = 0; i < FIDO_TYPES_VALUE.length; i++) {
         defaultFIDOTypes.put(FIDO_TYPES_VALUE[i]);
      }

      for (int i = 0; i < USER_VERIFICATION_REQUIREMENT_LABEL.length; i++) {
         userVerificationRequirementParam.put(
            new JSONObject().put("CLIENT_VALUE", USER_VERIFICATION_REQUIREMENT_LABEL[i]).put("SERVER_VALUE", USER_VERIFICATION_REQUIREMENT_VALUE[i])
         );
      }

      configuredUserVerificationRequirement = new HashMap<>();
      configuredUserVerificationRequirement.put(FIDOConstants.UserVerificationRequirement.DISCOURAGED.ordinal(), USER_VERIFICATION_REQUIREMENT_LABEL[0]);
      configuredUserVerificationRequirement.put(FIDOConstants.UserVerificationRequirement.PREFERRED.ordinal(), USER_VERIFICATION_REQUIREMENT_LABEL[1]);
      configuredUserVerificationRequirement.put(FIDOConstants.UserVerificationRequirement.REQUIRED.ordinal(), USER_VERIFICATION_REQUIREMENT_LABEL[2]);
   }
}
