package com.manageengine.adssp.server.mfa.authenticators;

import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.Arrays;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ZohoOneAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger logger = Logger.getLogger(ZohoOneAuthenticator.class.getName());
   public static final String ZOHO_TOTP_USER_INFIX = "[\"%@%\",\"%%\"]";
   public static final String ZOHO_TOTP_USER_INFIX_LABEL = "[\"@\",\"EMPTY\"]";

   public void load(
      HttpSession session, Long policyId, String loginName, String domainName, String objectGUID, ADSSPResourceBundle rb, JSONObject responseObject
   ) {
      try {
         JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
         String accountName;
         if (!CommonUtil.isADSSPDomain(domainName)) {
            accountName = TOTPUtil.getAccountName(configDetails.optString("ACCOUNT_NAME", null), domainName, loginName);
         } else {
            accountName = loginName + "@" + "ADSelfServicePlus";
         }

         configDetails.put("ISSUER_ACCOUNT_NAME", accountName);
         JSONObject jObject = TOTPUtil.getKey(loginName, domainName, configDetails, rb);
         String secret = TOTPUtil.parseSecretKey((String)jObject.get("AUTH_SECRET_KEY"));
         responseObject.put("AUTH_QR_CODE_STRING", jObject.optString("AUTH_QR_CODE_STRING", null));
         session.setAttribute("ZOHO_ONE_AUTH_SECRET_KEY", secret);
         responseObject.put("ZOHO_ONE_AUTH_SECRET_KEY", secret);
         responseObject.put("AUTH_QR_CODE_STRING", jObject.optString("AUTH_QR_CODE_STRING", null));
         responseObject.put("ISSUER_ACCOUNT_NAME", accountName);
      } catch (Exception var12) {
         var12.printStackTrace();
         if (var12.getMessage().equals("adssp.login.tfa.duoweb_username_error")) {
            responseObject.put("eSTATUS", "adssp.login.tfa.duoweb_username_error");
         }
      }
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      return DBUtil.isRowExist(new String[]{"LOGIN_ID"}, new Long[]{loginId}, new int[]{0}, new boolean[]{true}, "SSPZohoOneAuthenticator") ? "TRUE" : "FALSE";
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeId, JSONObject disEnrollData) throws Exception {
      JSONObject usersEnrollmentType = disEnrollData.optJSONObject("USERS_VS_ENROLLMENT_TYPE");

      try {
         TOTPUtil.removeEnrollment(
            domainName, users, isIN, loginId, "SSPZohoOneAuthenticator", "LOGIN_ID", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID
         );

         for (int i = 0; i < users.length; i++) {
            if ((65536L & usersEnrollmentType.optLong(users[i])) == 65536L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[i],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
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

         logger.log(Level.INFO, "DUO DisEnrolled Users ::: " + Arrays.toString((Object[])users));
      } catch (Exception var10) {
         Exception e = var10;

         for (int ix = 0; ix < users.length; ix++) {
            if ((65536L & usersEnrollmentType.optLong(users[ix])) == 65536L) {
               MFAAudit.addMFAEnrollmentAudit(
                  users[ix],
                  domainName,
                  disEnrollData.optString("INITIATED_BY"),
                  disEnrollData.optString("INITIATER_DOMAIN_NAME"),
                  disEnrollData.optInt("MFA_ENROLLMENT_AUDIT_TYPE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_MODULE_ID"),
                  disEnrollData.optInt("MFA_ENROLLMENT_ACCESS_MODE_ID"),
                  MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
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
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && attributeAction.equalsIgnoreCase("REMOVE")) {
         if (TOTPUtil.removeEnrollment(enrollmentToken.getLoginId(), "SSPZohoOneAuthenticator", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
            responseObject.put("sSTATUS", "Success");
            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_DISENROLLMENT",
               "DisEnroll",
               MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
               1,
               "adssp.common.text.success"
            );
            throw new ADSSPException("SUCCESS");
         }

         responseObject.put("eSTATUS", "Failure");
         MFAAudit.addMFAEnrollmentLog(
            requestObject,
            enrollmentToken,
            "SELF_DISENROLLMENT",
            "DisEnroll",
            MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
            3,
            "adssp.common.text.failure"
         );
      } else if (requestObject.has("ZOHO_ONE_AUTH_CODE") && requestObject.has("time") && session.getAttribute("ZOHO_ONE_AUTH_SECRET_KEY") != null) {
         JSONObject result = new JSONObject();
         requestObject.put("LOGIN_ID", enrollmentToken.getLoginId());
         requestObject.put("AUTH_CODE", requestObject.optString("ZOHO_ONE_AUTH_CODE"));
         requestObject.put("AUTH_ID", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
         TOTPUtil.validateTOTP((String)session.getAttribute("ZOHO_ONE_AUTH_SECRET_KEY"), requestObject, result, enrollmentToken.getPolicyId());
         String status = result.optString("STATUS", null);
         if (status.equalsIgnoreCase("SUCCESS")) {
            responseObject.put("sSTATUS", "SUCCESS");
            TOTPUtil.addEnrollment(
               enrollmentToken.getLoginId(),
               (String)session.getAttribute("ZOHO_ONE_AUTH_SECRET_KEY"),
               "SSPZohoOneAuthenticator",
               MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID
            );
            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_ENROLLMENT",
               "Enroll",
               MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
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
            MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
            isModuleEnabled ? 2 : 6,
            result.optString("MESSAGE", "adssp.common.text.failure")
         );
         if (isModuleEnabled) {
            JSONObject blockDetails = MFAUtil.enrollBlocking(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), false, requestObject);
            if (blockDetails.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
               throw new ADSSPException("adssp.security.que.rp.ua.page.account.blocked");
            }

            if (blockDetails.has("attemptsRemaining")) {
               responseObject.put("ATTEMPTS_REMAINING", blockDetails.optLong("attemptsRemaining"));
            }
         }

         responseObject.put("eSTATUS", rb.getString(result.optString("MESSAGE", null)));
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
               .optString("VERIFICATION_ENROLL_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
         responseObject.put(
            "AUTH_DISPLAY_NAME",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
               .optString("AUTHENTICATOR_DISPLAY_NAME", null)
         );
         this.load(
            session,
            enrollmentToken.getPolicyId(),
            enrollmentToken.getLoginName(),
            enrollmentToken.getDomainName(),
            enrollmentToken.getObjectGUID(),
            rb,
            responseObject
         );
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Long captchaBitValueForOA = MFAUtil.getDefaultCaptchaBitValues().getLong("ZOHO_ONE_AUTH_AUTHENTICATOR");
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      requestObject.put("LOGIN_ID", mfaProps.optLong("LOGIN_ID"));
      if (requestObject.has("ZOHO_ONE_AUTH_CODE") && requestObject.has("time")) {
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForOA) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            JSONObject result = new JSONObject();
            requestObject.put("AUTH_CODE", requestObject.optString("ZOHO_ONE_AUTH_CODE"));
            requestObject.put("AUTH_ID", MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
            TOTPUtil.validateTOTP(
               TOTPUtil.getRegisteredKey(enrollmentToken.getLoginId(), "SSPZohoOneAuthenticator"), requestObject, result, enrollmentToken.getPolicyId()
            );
            if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
               responseObject.put("sSTATUS", rb.getString(result.optString("MESSAGE", null)));
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, "adssp.domain_user.enrollment.zoho_one_auth.heading", 1, "adssp.common.text.success"
               );
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            String tfaAuditStatus = result.optString("MESSAGE", null);
            if (tfaAuditStatus.equalsIgnoreCase("adssp.domain_user.enrollment.totp_auth.hardware_totp.invalid_code")
               || tfaAuditStatus.equalsIgnoreCase("adssp.domain_user.enrollment.totp_auth.invalid_code")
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
               MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
               "adssp.domain_user.enrollment.zoho_one_auth.heading",
               tfaAuditStatus.equalsIgnoreCase("adssp.login.tfa.audit_invalid_verification_code") ? (isModuleEnabled ? 2 : 6) : 3,
               tfaAuditStatus
            );
            responseObject.put("eSTATUS", rb.getString(result.optString("MESSAGE", null)));
            if (isModuleEnabled && !isVPNBackupVCEnabled && tfaAuditStatus.equalsIgnoreCase("adssp.login.tfa.audit_invalid_verification_code")) {
               MFAUtil.enrollBlocking(
                  enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), result.optString("STATUS", null).equalsIgnoreCase("SUCCESS"), requestObject
               );
            }
         }
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
      }

      responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForOA) == 0L);
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      String policyName = PolicyHandler.getPolicyName(policyId);
      if (!"SystemPolicy".equals(policyName)) {
         JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
         Boolean isLocalUserPolicy = PolicyHandler.isLocalUserPolicyID(policyId);
         if ("".equals(configDetails.optString("ACCOUNT_NAME"))) {
            configDetails.put(
               "TOTP_PREFIX",
               new JSONArray(
                     "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                  )
                  .get(2)
            );
            configDetails.put(
               "TOTP_INFIX", isLocalUserPolicy ? new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]").get(2) : new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]").get(1)
            );
            configDetails.put(
               "TOTP_SUFIX",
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
            configDetails.put("TOTP_PREFIX", preFix);
            preFix = new JSONArray(
                  "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
               )
               .get(
                  CustomTOTPAuthenticator.getUserNamePrefixSufixIndex(
                     match.group(0),
                     new JSONArray(
                        "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                     )
                  )
               )
               .toString();
            String inFix = match.find() ? match.group(0) : "%@%";
            configDetails.put("TOTP_INFIX", inFix);
            inFix = new JSONArray("[\"@\",\"EMPTY\"]")
               .get(CustomTOTPAuthenticator.getUserNamePrefixSufixIndex(match.group(0), new JSONArray("[\"%@%\",\"%%\"]")))
               .toString();
            String suFix = match.find() ? match.group(0) : "%userName%";
            configDetails.put("TOTP_SUFIX", suFix);
            suFix = new JSONArray(
                  "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
               )
               .get(
                  CustomTOTPAuthenticator.getUserNamePrefixSufixIndex(
                     match.group(0),
                     new JSONArray(
                        "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
                     )
                  )
               )
               .toString();
            configDetails.put("ACCOUNT_NAME", (preFix + inFix + suFix).replaceAll("EMPTY", ""));
         }

         responseObject.put("TOTP_PROPS", configDetails);
         responseObject.put(
            "TOTP_USER_PREFIX_SUFIX",
            new JSONArray(
               "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
            )
         );
         responseObject.put(
            "TOTP_USER_PREFIX_SUFIX_LABEL",
            new JSONArray(
               "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
            )
         );
         responseObject.put("TOTP_USER_INFIX", new JSONArray("[\"%@%\",\"%%\"]"));
         responseObject.put("TOTP_USER_INFIX_LABEL", new JSONArray("[\"@\",\"EMPTY\"]"));
      }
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
            EnrollmentHandler.getEnrolledTime(enrollmentToken.getLoginId(), MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)
         )
      );
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      String policyName = PolicyHandler.getPolicyName(policyId);
      if (!"SystemPolicy".equals(policyName)) {
         Boolean isTOTPAuthValuesChanged = requestObject.getBoolean("isTOTPAuthValuesChanged");
         Long configId = requestObject.has("CONFIG_ID") ? requestObject.getLong("CONFIG_ID") : null;
         Boolean isConfigurationValid = TOTPUtil.isConfigurationValid(requestObject, MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID);
         if (!isConfigurationValid) {
            responseObject.put("statusMessage", "adssp.reports.invalid_vals");
            responseObject.put("messageType", "error");
            return false;
         } else {
            requestObject.put("AUTHENTICATOR_NAME", "zoho one authenticator");
            requestObject.put("ACCOUNT_NAME", requestObject.optString("ACCOUNT_NAME", null));

            boolean var16;
            try {
               if (!isTOTPAuthValuesChanged) {
                  return true;
               }

               if (configId != null && configId == 0L) {
                  configId = null;
               }

               requestObject.put("ALGORITHM_TYPE", "SHA1");
               requestObject.put("EXPIRY_TIME", 30);
               requestObject.put("DIGITS", 6);
               requestObject.put("AUTH_LOGO", "");
               Boolean configStatus = saveConfiguration(policyId, configId, requestObject);
               var16 = configStatus;
            } catch (Exception var13) {
               responseObject.put("statusMessage", var13.getMessage());
               responseObject.put("messageType", "error");
               return false;
            } finally {
               MFAConfigurationHandler.assignUnMappedPolicies();
            }

            return var16;
         }
      } else {
         return true;
      }
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      DBUtil.delete("SSPCustomTOTPConfiguration", "CONFIG_ID", configId, 0);
      MultiFactAuthenticatorInterface.super.removeConfiguration(configId, authId);
   }

   public static boolean saveConfiguration(Long policyId, Long configId, JSONObject requestObject) throws Exception {
      if (!PolicyHandler.getPolicyName(policyId).equals("SystemPolicy")) {
         return MFAConfigurationHandler.setServerDetails(
            MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, policyId, configId, "SSPCustomTOTPConfiguration", requestObject
         );
      } else {
         throw new Exception("INVALID_AUTH_ID");
      }
   }
}
