package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.InsertQueryImpl.Condition;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.util.EnrollmentSyncUpdate;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.StringUtil;
import java.sql.Connection;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class CustomTOTPAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger logger = Logger.getLogger(CustomTOTPAuthenticator.class.getName());
   public static final String SSP_CUSTOM_TOTP_CONFIG_TABLE = "SSPCustomTOTPConfiguration";
   public static final String[] ALGORITHMS = new String[]{"SHA1", "SHA256", "SHA512"};
   public static final String[] DIGITS = new String[]{"6", "7", "8"};
   public static String[] timeSteps = new String[]{"10", "15", "20", "25", "30", "35", "40", "45", "50", "55", "60"};
   public static final String CUSTOM_TOTP_USER_PREFIX_SUFIX = "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]";
   public static final String CUSTOM_TOTP_USER_PREFIX_SUFIX_LABEL = "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]";
   public static final String CUSTOM_TOTP_USER_INFIX = "[\"%\\\\%\",\"%@%\",\"%%\"]";
   public static final String CUSTOM_TOTP_USER_INFIX_LABEL = "[\"\\\\\",\"@\",\"EMPTY\"]";

   public void load(HttpSession session, Long policyId, String loginName, String domainName, ADSSPResourceBundle rb, JSONObject responseObject, Long loginId) throws Exception {
      try {
         JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
         configDetails.put("ISSUER_ACCOUNT_NAME", TOTPUtil.getAccountName(configDetails.optString("ACCOUNT_NAME", null), domainName, loginName));
         JSONObject jObject = TOTPUtil.getKey(loginName, domainName, configDetails, rb);
         String secret = TOTPUtil.parseSecretKey((String)jObject.get("AUTH_SECRET_KEY"));
         session.setAttribute("CUSTOM_TOTP_AUTH_SECRET_KEY", secret);
         responseObject.put("CUSTOM_TOTP_AUTH_SECRET_KEY", secret);
         responseObject.put("AUTH_QR_CODE_STRING", jObject.optString("AUTH_QR_CODE_STRING", null));
         responseObject.put("AUTH_LOGO", configDetails.optString("AUTH_LOGO", null));
         responseObject.put("CONFIG_DETAILS", configDetails);
         Boolean isHardwareToken = configDetails.optBoolean("IS_HARDWARE_TOKEN");
         responseObject.put("IS_HARDWARE_TOKEN", isHardwareToken);
         if (isHardwareToken) {
            responseObject.put("HARDWARE_TOKEN_SERIAL_NUMBER", TOTPUtil.getHardwareTokenSerialNumber(loginId));
         }
      } catch (Exception var12) {
         var12.printStackTrace();
         if (var12.getMessage().equals("adssp.login.tfa.duoweb_username_error")) {
            responseObject.put("eSTATUS", "adssp.login.tfa.duoweb_username_error");
         }
      }
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      Long configId = MFAConfigurationHandler.getConfigId(authId, policyId);
      return DBUtil.isRowExist(
            new String[]{"CONFIG_ID", "LOGIN_ID"}, new Long[]{configId, loginId}, new int[]{0, 0}, new boolean[]{true}, "SSPCustomTOTPEnrollment"
         )
         ? "TRUE"
         : "FALSE";
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeId, JSONObject disEnrollData) throws Exception {
      JSONObject usersEnrollmentType = disEnrollData.optJSONObject("USERS_VS_ENROLLMENT_TYPE");

      try {
         TOTPUtil.removeEnrollment(
            domainName, users, isIN, loginId, "SSPCustomTOTPEnrollment", "LOGIN_ID", MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID
         );

         for (int i = 0; i < users.length; i++) {
            if ((262144L & usersEnrollmentType.optLong(users[i])) == 262144L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[i],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID))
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

         logger.log(Level.INFO, "CustomTOTP DisEnrolled Users ::: " + Arrays.toString((Object[])users));
      } catch (Exception var10) {
         Exception e = var10;

         for (int ix = 0; ix < users.length; ix++) {
            if ((262144L & usersEnrollmentType.optLong(users[ix])) == 262144L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[ix],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID))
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

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      String attributeAction = requestObject.optString("ACTION");
      boolean isEdit = requestObject.optBoolean("IS_EDIT");
      Boolean isHardwareToken = TOTPUtil.isHardwareToken(enrollmentToken.getPolicyId());
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      if (!isHardwareToken) {
         if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && "REMOVE".equalsIgnoreCase(attributeAction)) {
            if (TOTPUtil.removeEnrollment(enrollmentToken.getLoginId(), "SSPCustomTOTPEnrollment", MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
               responseObject.put("sSTATUS", "Success");
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_DISENROLLMENT",
                  "DisEnroll",
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                  TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
                     .optString("AUTHENTICATOR_NAME", null),
                  1,
                  "adssp.common.text.success"
               );
               throw new ADSSPException("SUCCESS");
            }

            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_DISENROLLMENT",
               "DisEnroll",
               MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
               TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
                  .optString("AUTHENTICATOR_NAME", null),
               3,
               "adssp.common.text.failure"
            );
            responseObject.put("eSTATUS", "Failure");
         } else if (requestObject.has("CUSTOM_TOTP_AUTH_CODE") && requestObject.has("time") && session.getAttribute("CUSTOM_TOTP_AUTH_SECRET_KEY") != null) {
            JSONObject result = new JSONObject();
            requestObject.put("LOGIN_ID", enrollmentToken.getLoginId());
            requestObject.put("AUTH_CODE", requestObject.optString("CUSTOM_TOTP_AUTH_CODE"));
            requestObject.put("AUTH_ID", MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
            TOTPUtil.validateTOTP((String)session.getAttribute("CUSTOM_TOTP_AUTH_SECRET_KEY"), requestObject, result, enrollmentToken.getPolicyId());
            String status = result.optString("STATUS", null);
            if ("SUCCESS".equalsIgnoreCase(status)) {
               responseObject.put("sSTATUS", "SUCCESS");
               addEnrollment(
                  enrollmentToken.getLoginId(),
                  (String)session.getAttribute("CUSTOM_TOTP_AUTH_SECRET_KEY"),
                  "SSPCustomTOTPEnrollment",
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getConfigId(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, enrollmentToken.getPolicyId()),
                  null
               );
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
                  TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
                     .optString("AUTHENTICATOR_NAME", null),
                  1,
                  "adssp.common.text.success"
               );
               throw new ADSSPException("REGISTRATION_SUCCESS");
            }

            Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
               ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
               : true;
            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_ENROLLMENT",
               "Enroll",
               MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
               TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
                  .optString("AUTHENTICATOR_NAME", null),
               isModuleEnabled ? 2 : 6,
               result.getString("MESSAGE")
            );
            if (isModuleEnabled) {
               JSONObject blockDetails = MFAUtil.enrollBlocking(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), false, requestObject);
               if (blockDetails.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
                  throw new ADSSPException("adssp.security.que.rp.ua.page.account.blocked");
               }
            }

            responseObject.put("eSTATUS", rb.getString(result.optString("MESSAGE", null)));
         } else {
            responseObject.put(
               "LOAD",
               MFAConfigurationHandler.getAuthenticatorDetails()
                  .getJSONObject(Long.toString(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID))
                  .optString("VERIFICATION_ENROLL_COMPONENT", null)
            );
            responseObject.put(
               "ICON_CLASS",
               MFAConfigurationHandler.getAuthenticatorDetails()
                  .getJSONObject(Long.toString(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID))
                  .optString("AUTHENTICATOR_ICON_CLASS", null)
            );
            responseObject.put(
               "AUTH_DISPLAY_NAME",
               TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
                  .optString("AUTHENTICATOR_NAME", null)
            );
            this.load(
               session,
               enrollmentToken.getPolicyId(),
               enrollmentToken.getLoginName(),
               enrollmentToken.getDomainName(),
               rb,
               responseObject,
               enrollmentToken.getLoginId()
            );
         }
      } else {
         logger.log(Level.SEVERE, "Only Bulk enrollment is allowed in Hardware Token TOTP");
         responseObject.put("eSTATUS", rb.getString("adssp.selfservice.selfupdate.update.no_permission"));
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Long captchaBitValue = MFAUtil.getDefaultCaptchaBitValues().getLong("CUSTOM_TOTP_AUTHENTICATOR");
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      requestObject.put("LOGIN_ID", mfaProps.optLong("LOGIN_ID"));
      JSONObject configDetails = TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
      if (requestObject.has("CUSTOM_TOTP_AUTH_CODE") && requestObject.has("time")) {
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValue) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            JSONObject result = new JSONObject();
            requestObject.put("AUTH_CODE", requestObject.optString("CUSTOM_TOTP_AUTH_CODE"));
            requestObject.put("AUTH_ID", MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
            TOTPUtil.validateTOTP(
               TOTPUtil.getRegisteredKey(enrollmentToken.getLoginId(), "SSPCustomTOTPEnrollment"), requestObject, result, enrollmentToken.getPolicyId()
            );
            if ("SUCCESS".equalsIgnoreCase(result.optString("STATUS", null))) {
               responseObject.put("sSTATUS", rb.getString(result.optString("MESSAGE", null)));
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, configDetails.optString("AUTHENTICATOR_NAME", null), 1, "adssp.common.text.success"
               );
               MFAUtil.enrollBlocking(
                  enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), "SUCCESS".equalsIgnoreCase(result.optString("STATUS", null)), requestObject
               );
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            String tfaAuditStatus = result.optString("MESSAGE", null);
            if (tfaAuditStatus.equalsIgnoreCase("adssp.domain_user.enrollment.totp_auth.hardware_totp.invalid_code")
               || "adssp.domain_user.enrollment.totp_auth.invalid_code".equalsIgnoreCase(tfaAuditStatus)
               || "adssp.domain_user.enrollment.auth.invalid_numb".equals(tfaAuditStatus)
               || "adssp.mfa.domain_user.mobile_app_authenticator.enter_code_here".equals(tfaAuditStatus)) {
               tfaAuditStatus = "adssp.login.tfa.audit_invalid_verification_code";
            }

            Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
               ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
               : true;
            Boolean isVPNBackupVCEnabled = MFAUtil.isBackupVerificationEnabledForVPN(
               session, mfaProps.optBoolean("IS_BACKUP_VC_CONFIGURED"), requestObject.optString("mfa_code")
            );
            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
               configDetails.optString("AUTHENTICATOR_NAME", null),
               tfaAuditStatus.equalsIgnoreCase("adssp.login.tfa.audit_invalid_verification_code") ? (isModuleEnabled ? 2 : 6) : 3,
               tfaAuditStatus
            );
            if (isModuleEnabled && !isVPNBackupVCEnabled && tfaAuditStatus.equalsIgnoreCase("adssp.login.tfa.audit_invalid_verification_code")) {
               MFAUtil.enrollBlocking(
                  enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), "SUCCESS".equalsIgnoreCase(result.optString("STATUS", null)), requestObject
               );
            }

            responseObject.put("eSTATUS", rb.getString(result.optString("MESSAGE", null)));
         }
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
      }

      responseObject.put("AUTHENTICATOR_NAME", configDetails.optString("AUTHENTICATOR_NAME", null));
      responseObject.put("DIGITS_LENGTH", configDetails.optString("DIGITS", null));
      responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValue) == 0L);
      Boolean isHardwareToken = configDetails.optBoolean("IS_HARDWARE_TOKEN");
      responseObject.put("IS_HARDWARE_TOKEN", isHardwareToken);
      if (isHardwareToken) {
         String hardwareSerialNo = TOTPUtil.getHardwareTokenSerialNumber(enrollmentToken.getLoginId());
         hardwareSerialNo = StringUtil.getMaskedString(hardwareSerialNo, 2, hardwareSerialNo.length() - 2);
         responseObject.put("HARDWARE_TOKEN_SERIAL_NUMBER", hardwareSerialNo);
      }
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
      JSONArray algorithmArray = new JSONArray();
      JSONArray timeStepArray = new JSONArray();

      for (int i = 0; i < ALGORITHMS.length; i++) {
         algorithmArray.put(new JSONObject().put("CLIENT_VALUE", ALGORITHMS[i]).put("SERVER_VALUE", ALGORITHMS[i]));
      }

      for (int i = 0; i < timeSteps.length; i++) {
         timeStepArray.put(new JSONObject().put("CLIENT_VALUE", timeSteps[i]).put("SERVER_VALUE", timeSteps[i]));
      }

      Boolean isLocalUserPolicy = PolicyHandler.isLocalUserPolicyID(policyId);
      if ("".equals(configDetails.optString("ACCOUNT_NAME"))) {
         configDetails.put(
            "CUSTOM_TOTP_PREFIX",
            new JSONArray(
                  "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
               )
               .get(2)
         );
         configDetails.put(
            "CUSTOM_TOTP_INFIX", isLocalUserPolicy ? new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]").get(2) : new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]").get(1)
         );
         configDetails.put(
            "CUSTOM_TOTP_SUFIX",
            isLocalUserPolicy
               ? new JSONArray(
                     "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                  )
                  .get(6)
               : new JSONArray(
                     "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                  )
                  .get(1)
         );
      } else {
         String accountName = configDetails.optString("ACCOUNT_NAME");
         Pattern pattern = Pattern.compile("%(.*?)%");
         Matcher match = pattern.matcher(accountName);
         String preFix = match.find() ? match.group(0) : "%domainFlatName%";
         configDetails.put("CUSTOM_TOTP_PREFIX", preFix);
         preFix = new JSONArray(
               "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
            )
            .get(
               getUserNamePrefixSufixIndex(
                  match.group(0),
                  new JSONArray(
                     "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                  )
               )
            )
            .toString();
         String inFix = match.find() ? match.group(0) : "%\\%";
         configDetails.put("CUSTOM_TOTP_INFIX", inFix);
         inFix = new JSONArray("[\"\\\\\",\"@\",\"EMPTY\"]")
            .get(getUserNamePrefixSufixIndex(match.group(0), new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]")))
            .toString();
         String suFix = match.find() ? match.group(0) : "%userName%";
         configDetails.put("CUSTOM_TOTP_SUFIX", suFix);
         suFix = new JSONArray(
               "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
            )
            .get(
               getUserNamePrefixSufixIndex(
                  match.group(0),
                  new JSONArray(
                     "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                  )
               )
            )
            .toString();
         configDetails.put("ACCOUNT_NAME", (preFix + inFix + suFix).replaceAll("EMPTY", ""));
      }

      responseObject.put("CUSTOM_TOTP_PROPS", configDetails);
      responseObject.put("ALGORITHMS", algorithmArray);
      responseObject.put("EXPIRY_TIME_OPTION", timeStepArray);
      responseObject.put(
         "CUSTOM_TOTP_USER_PREFIX_SUFIX",
         new JSONArray(
            "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
         )
      );
      responseObject.put(
         "CUSTOM_TOTP_USER_PREFIX_SUFIX_LABEL",
         new JSONArray(
            "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
         )
      );
      responseObject.put("CUSTOM_TOTP_USER_INFIX", new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]"));
      responseObject.put("CUSTOM_TOTP_USER_INFIX_LABEL", new JSONArray("[\"\\\\\",\"@\",\"EMPTY\"]"));
   }

   public static int getUserNamePrefixSufixIndex(String value, JSONArray array) {
      try {
         for (int i = 0; i < array.length(); i++) {
            if (value.equals(array.get(i))) {
               return i;
            }
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return 0;
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      responseObject.put(
         "ENROLLED_TIME",
         EnrollmentHandler.getFormattedEnrolledTime(
            enrollmentToken.getLoginId(),
            (Locale)requestObject.get("LOCALE"),
            EnrollmentHandler.getEnrolledTime(enrollmentToken.getLoginId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
         )
      );
      JSONObject configDetails = TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
      responseObject.put("AUTHENTICATOR_NAME", configDetails.optString("AUTHENTICATOR_NAME", null));
      responseObject.put("AUTH_LOGO", configDetails.optString("AUTH_LOGO", null));
      Boolean isHardwareToken = configDetails.optBoolean("IS_HARDWARE_TOKEN");
      responseObject.put("IS_HARDWARE_TOKEN", isHardwareToken);
      if (isHardwareToken) {
         responseObject.put("HARDWARE_TOKEN_SERIAL_NUMBER", TOTPUtil.getHardwareTokenSerialNumber(enrollmentToken.getLoginId()));
      }
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
      Boolean isCustomTOTPAuthValuesChanged = requestObject.getBoolean("isCustomTOTPAuthValuesChanged");
      Long configId = requestObject.has("CONFIG_ID") ? requestObject.getLong("CONFIG_ID") : null;
      Boolean isConfigurationValid = isConfigurationValid(requestObject);
      Boolean isHardwareToken = TOTPUtil.isHardwareToken(policyId);
      if (!isConfigurationValid) {
         responseObject.put("statusMessage", rb.getString("adssp.reports.invalid_vals"));
         responseObject.put("messageType", "error");
         return false;
      } else {
         requestObject.put("AUTHENTICATOR_NAME", requestObject.optString("AUTHENTICATOR_NAME", null));
         requestObject.put("ACCOUNT_NAME", requestObject.optString("ACCOUNT_NAME", null));

         boolean e;
         try {
            if (!isCustomTOTPAuthValuesChanged) {
               if (configId != null && policyId.equals(PolicyHandler.getTechnicianPolicyID())) {
                  MFAConfigurationHandler.setAuthConfigVsPolicyMapping(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, policyId, configId);
               }

               return true;
            }

            if (!policyId.equals(PolicyHandler.getTechnicianPolicyID()) || !isHardwareToken) {
               if (configId != null && configId == 0L) {
                  configId = null;
               }

               Boolean configStatus = saveConfiguration(policyId, configId, requestObject);
               if (configStatus && configId != null && !requestObject.optBoolean("VALUES_WITHOUT_CHANGE")) {
                  Criteria criteria = new Criteria(Column.getColumn("SSPCustomTOTPEnrollment", "CONFIG_ID"), configId, 0);
                  Boolean isEnrollmentExists = DBUtil.isRowExist("SSPCustomTOTPEnrollment", criteria);
                  EnrollmentSyncUpdate enrollmentSyncUpdate = null;
                  if (isEnrollmentExists) {
                     enrollmentSyncUpdate = new EnrollmentSyncUpdate(
                        getConfigListAndUpdateTempTableCustomTOTP(configId),
                        PolicyHandler.getDomainListForConfiguration(
                           configId, "SSPCustomTOTPConfiguration", MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID
                        ),
                        MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID
                     );
                  }

                  DBUtil.delete("SSPCustomTOTPEnrollment", "CONFIG_ID", configId, 0);
                  EnrollmentHandler.startEnrollmentSyncThread(enrollmentSyncUpdate);
               }

               return configStatus;
            }

            responseObject.put("statusMessage", rb.getString("adssp.reports.invalid_vals"));
            responseObject.put("messageType", "error");
            e = false;
         } catch (Exception var16) {
            responseObject.put("statusMessage", rb.getString(var16.getMessage()));
            responseObject.put("messageType", "error");
            return false;
         } finally {
            MFAConfigurationHandler.assignUnMappedPolicies();
         }

         return e;
      }
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("SSPCustomTOTPEnrollment", "CONFIG_ID"), configId, 0);
      Boolean isEnrollmentExists = DBUtil.isRowExist("SSPCustomTOTPEnrollment", criteria);
      EnrollmentSyncUpdate enrollmentSyncUpdate = null;
      if (isEnrollmentExists) {
         enrollmentSyncUpdate = new EnrollmentSyncUpdate(
            getConfigListAndUpdateTempTableCustomTOTP(configId),
            PolicyHandler.getDomainListForConfiguration(configId, "SSPCustomTOTPConfiguration", MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID),
            MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID
         );
      }

      DBUtil.delete("SSPCustomTOTPConfiguration", "CONFIG_ID", configId, 0);
      MultiFactAuthenticatorInterface.super.removeConfiguration(configId, authId);
      EnrollmentHandler.startEnrollmentSyncThread(enrollmentSyncUpdate);
   }

   public static boolean saveConfiguration(Long policyId, Long configId, JSONObject requestObject) throws Exception {
      return MFAConfigurationHandler.setServerDetails(
         MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, policyId, configId, "SSPCustomTOTPConfiguration", requestObject
      );
   }

   public static void addEnrollment(Long loginId, String secretKey, String tableName, Long authId, Long configId, String hardwareSerialNo) {
      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         DataObject dobj = DBUtil.getDataObject(tableName, crit);
         if (dobj.isEmpty()) {
            Row r = new Row(tableName);
            r.set("LOGIN_ID", loginId);
            r.set("SECRET_KEY", secretKey);
            r.set("CONFIG_ID", configId);
            r.set("HARDWARE_TOKEN_SERIAL_NUMBER", hardwareSerialNo);
            dobj.addRow(r);
            DBUtil.getPersistenceLite().add(dobj);
         } else {
            Row r = dobj.getFirstRow(tableName);
            r.set("SECRET_KEY", secretKey);
            r.set("CONFIG_ID", configId);
            r.set("HARDWARE_TOKEN_SERIAL_NUMBER", hardwareSerialNo);
            dobj.updateRow(r);
            DBUtil.getPersistenceLite().update(dobj);
         }

         EnrollmentHandler.register(loginId, authId, System.currentTimeMillis());
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static Long getAuthConfigId(Long loginId, String tableName) {
      try {
         JSONObject values = DBUtil.getColumnsValue(tableName, new String[]{"CONFIG_ID"}, new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0));
         if (values != null) {
            return values.getLong("CONFIG_ID");
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return null;
   }

   private static Boolean isConfigurationValid(JSONObject requestObject) {
      String accountName = requestObject.optString("ACCOUNT_NAME");
      String[] accName = accountName.split("%");

      try {
         if (accName.length <= 0) {
            return false;
         } else {
            String customPrefixName = "%" + accName[1] + "%";
            String customSufixName;
            String customInfixName;
            if (accName.length <= 2) {
               customSufixName = "%%";
               customInfixName = "%%";
            } else if (accName.length <= 4) {
               if (accName[3].equals("\\")) {
                  customInfixName = "%" + accName[3] + "\\%";
               } else {
                  customInfixName = "%" + accName[3] + "%";
               }

               customSufixName = "%%";
            } else {
               customSufixName = "%" + accName[5] + "%";
               if (accName[3].equals("\\")) {
                  customInfixName = "%" + accName[3] + "\\%";
               } else {
                  customInfixName = "%" + accName[3] + "%";
               }
            }

            if (requestObject.optString("AUTHENTICATOR_NAME").isEmpty()) {
               return false;
            } else if (!Arrays.asList(timeSteps).contains(requestObject.optString("EXPIRY_TIME"))) {
               return false;
            } else if (!Arrays.asList(ALGORITHMS).contains(requestObject.optString("ALGORITHM_TYPE"))) {
               return false;
            } else if (!Arrays.asList(DIGITS).contains(requestObject.optString("DIGITS"))) {
               return false;
            } else if ("[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                  .contains(customPrefixName)
               && "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                  .contains(customSufixName)
               && "[\"%\\\\%\",\"%@%\",\"%%\"]".contains(customInfixName)) {
               if (customPrefixName.indexOf("serName%") == -1
                  && customPrefixName.indexOf("serPrincipalName%") == -1
                  && customSufixName.indexOf("serName%") == -1
                  && customSufixName.indexOf("serPrincipalName%") == -1) {
                  logger.log(Level.INFO, "isConfigurationValid :: Username prefix and suffix have no unique value");
                  return false;
               } else if (!customPrefixName.equals(customSufixName)
                  && (customPrefixName.indexOf("serName%") == -1 || customSufixName.indexOf("serName%") == -1)) {
                  if (requestObject.optString("IS_HARDWARE_TOKEN").isEmpty()) {
                     return false;
                  } else {
                     customInfixName = accName.length <= 2 ? customInfixName : "%" + accName[3] + "%";
                     requestObject.put("ACCOUNT_NAME", customPrefixName + customInfixName + customSufixName);
                     return true;
                  }
               } else {
                  logger.log(Level.INFO, "isConfigurationValid :: Username prefix and suffix have the same value");
                  return false;
               }
            } else {
               return false;
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "isConfigurationValid : Exception - ", var6.getMessage());
         return false;
      }
   }

   public static Boolean isBulkEnrollmentScheduled() {
      RelationalAPI relationalAPI = RelationalAPI.getInstance();
      DataSet dataSet = null;
      Connection connection = null;

      Boolean selQueryForFetcher;
      try {
         SelectQuery selQueryForScheduler = new SelectQueryImpl(Table.getTable("Scheduled_Task"));
         selQueryForScheduler.addJoin(new Join("Scheduled_Task", "SSPAutoEnrollmentScheduler", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
         selQueryForScheduler.addSelectColumn(new Column("Scheduled_Task", "SCHEDULE_ID"));
         selQueryForScheduler.addSelectColumn(new Column("Scheduled_Task", "ADMIN_STATUS"));
         Column importType = Column.createFunction("AND_OPERATOR", new Object[]{Column.getColumn("SSPAutoEnrollmentScheduler", "IMPORT_COLUMNS"), 256L});
         importType.setType(-5);
         Criteria critForSch = new Criteria(Column.getColumn("SSPAutoEnrollmentScheduler", "SCHEDULE_ID"), Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), 0);
         critForSch = critForSch.and(new Criteria(Column.getColumn("Scheduled_Task", "ADMIN_STATUS"), 3, 0));
         critForSch = critForSch.and(new Criteria(importType, 256L, 0));
         selQueryForScheduler.setCriteria(critForSch);
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQueryForScheduler, connection);
         if (!dataSet.next()) {
            SelectQuery selQueryForFetcherx = new SelectQueryImpl(Table.getTable("Scheduled_Task"));
            selQueryForFetcherx.addJoin(new Join("Scheduled_Task", "SSPSQAVerification", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
            selQueryForFetcherx.addSelectColumn(new Column("Scheduled_Task", "SCHEDULE_ID"));
            selQueryForFetcherx.addSelectColumn(new Column("Scheduled_Task", "ADMIN_STATUS"));
            Column columnFlag = Column.createFunction("AND_OPERATOR", new Object[]{Column.getColumn("SSPSQAVerification", "COLUMN_FLAGS"), 256L});
            importType.setType(-5);
            Criteria critForFetch = new Criteria(Column.getColumn("SSPSQAVerification", "SCHEDULE_ID"), Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), 0);
            critForFetch = critForFetch.and(new Criteria(Column.getColumn("Scheduled_Task", "ADMIN_STATUS"), 3, 0));
            critForFetch = critForFetch.and(new Criteria(columnFlag, 256L, 0));
            selQueryForFetcherx.setCriteria(critForFetch);
            connection = relationalAPI.getConnection();
            dataSet = relationalAPI.executeQuery(selQueryForFetcherx, connection);
            if (!dataSet.next()) {
               return false;
            }

            return true;
         }

         selQueryForFetcher = true;
      } catch (Exception var13) {
         logger.log(Level.INFO, "Exception in isEnrollmentScheduled ::: " + var13.getMessage());
         return false;
      } finally {
         com.manageengine.ads.fw.common.db.DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return selQueryForFetcher;
   }

   public static Set<Long> getConfigListAndUpdateTempTableCustomTOTP(Long configId) {
      Set<Long> confidIdSet = null;

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPCustomTOTPEnrollment"));
         if (configId != null) {
            confidIdSet = new HashSet<>();
            Criteria criteria = new Criteria(Column.getColumn("SSPCustomTOTPEnrollment", "CONFIG_ID"), configId, 0);
            selectQuery.setCriteria(criteria);
            confidIdSet.add(configId);
         } else {
            confidIdSet = EnrollmentHandler.getAllConfigId("SSPCustomTOTPEnrollment");
         }

         Column authenticatorIDColumn = Column.createFunction("DUMMY_COL", new Object[]{MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID});
         authenticatorIDColumn.setType(-5);
         authenticatorIDColumn.setColumnAlias("AUTHENTICATOR_ID");
         Column actionTypeColumn = Column.createFunction("DUMMY_COL", new Object[]{2});
         actionTypeColumn.setType(-6);
         actionTypeColumn.setColumnAlias("ACTION_TYPE");
         selectQuery.addSelectColumn(Column.getColumn("SSPCustomTOTPEnrollment", "LOGIN_ID"));
         selectQuery.addSelectColumn(authenticatorIDColumn);
         selectQuery.addSelectColumn(Column.getColumn("SSPCustomTOTPEnrollment", "CONFIG_ID"));
         selectQuery.addSelectColumn(actionTypeColumn);
         String[] cols = new String[]{"LOGIN_ID", "AUTHENTICATOR_ID", "AUTH_CONFIG_ID", "ACTION_TYPE"};
         InsertQueryImpl iq = new InsertQueryImpl("SSPUserEnrollmentUpdateBuffer", cols, selectQuery, Condition.ON_DUPLICATE_PK_IGNORE);
         DBUtil.getPersistence().add(iq);
      } catch (Exception var7) {
         logger.log(Level.WARNING, "Exception in CustomTOTPAuthenticator.getConfigListAndUpdateTempTableCustomTOTP() ::: " + var7.getMessage(), (Throwable)var7);
      }

      return confidIdSet;
   }
}
