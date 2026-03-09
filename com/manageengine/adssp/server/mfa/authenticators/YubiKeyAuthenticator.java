package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.yubico.client.v2.ResponseStatus;
import com.yubico.client.v2.VerificationResponse;
import com.yubico.client.v2.YubicoClient;
import com.yubico.client.v2.exceptions.YubicoValidationFailure;
import com.yubico.client.v2.exceptions.YubicoVerificationException;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.util.Arrays;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class YubiKeyAuthenticator implements MultiFactAuthenticatorInterface {
   public static final String SSP_YUBIKEY_AUTH_TABLE = "SSPYubikeyAuthenticator";
   public static final String SSP_YUBIKEY_CONFIG_TABLE = "SSPYubikeyConfiguration";
   public static final String YUBIKEY_CLIENT_ID = "YUBIKEY_CLIENT_ID";
   public static final String YUBIKEY_SECRET_KEY = "YUBIKEY_SECRET_KEY";
   public static final String YUBIKEY_DEVICE_ID = "YUBIKEY_DEVICE_ID";
   public static final String ENROLLED_TIME = "ENROLLED_TIME";
   public static final String MODIFIED_TIME = "MODIFIED_TIME";
   public static final String YK_AUTH_CODE = "YK_AUTH_CODE";
   public static final int ALLOW_MULTIUSER_ENROLLMENT_DOMAIN_BASED = 1;
   private static Logger logger = Logger.getLogger(YubiKeyAuthenticator.class.getName());

   public static String getYubikeyDeviceId(Long loginId) {
      Criteria crit = new Criteria(Column.getColumn("SSPYubikeyAuthenticator", "LOGIN_ID"), loginId, 0);
      return (String)DBUtil.getColumnValue("SSPYubikeyAuthenticator", "YUBIKEY_DEVICE_ID", crit);
   }

   private static boolean isEnrollmentAllowed(Long loginId, String deviceId) {
      try {
         Integer count = null;
         Criteria criteria = new Criteria(Column.getColumn("SSPYubikeyAuthenticator", "YUBIKEY_DEVICE_ID"), deviceId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPYubikeyAuthenticator", "LOGIN_ID"), loginId, 1));
         String multiUserEnrollmentFlag = ADSSPPersUtil.getSyMParameter("ALLOW_YUBIKEY_MULTIUSER_ENROLLMENT");
         int multiUserEnrollmentFlagValue = multiUserEnrollmentFlag != null ? Integer.parseInt(multiUserEnrollmentFlag) : 0;
         if (multiUserEnrollmentFlagValue == 1) {
            String domainName = ADSSPRoleHandler.isADSSPUser(loginId) ? "ADSelfService Plus Authentication" : DomainHandler.getDomainName(loginId);
            criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
            SelectQuery selectQuery = com.manageengine.ads.fw.db.util.DBUtil.getJoinQuery(
               "AaaLogin", "SSPYubikeyAuthenticator", "LOGIN_ID", "LOGIN_ID", 2, criteria
            );
            count = DBUtil.getCount(selectQuery);
            logger.log(
               Level.INFO,
               "isEnrollmentAllowed ::: Allowed yubikey multiple user enrollment for LoginId - " + loginId + " :: domain - " + StringUtil.maskValue(domainName)
            );
         } else {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPYubikeyAuthenticator"));
            selectQuery.setCriteria(criteria);
            count = DBUtil.getCount(selectQuery);
         }

         return count != null ? count == 0 : false;
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "isEnrollmentAllowed ::: Exception - " + var8.getMessage(), (Throwable)var8);
         return false;
      }
   }

   public static boolean setYubikeyDeviceId(Long loginId, String deviceId) {
      try {
         if (isEnrollmentAllowed(loginId, deviceId)) {
            Criteria criteria = new Criteria(Column.getColumn("SSPYubikeyAuthenticator", "LOGIN_ID"), loginId, 0);
            DataObject dataObject = DBUtil.getPersistence().get("SSPYubikeyAuthenticator", criteria);
            if (dataObject.isEmpty()) {
               Row row = new Row("SSPYubikeyAuthenticator");
               row.set("LOGIN_ID", loginId);
               row.set("YUBIKEY_DEVICE_ID", deviceId);
               row.set("ENROLLED_TIME", System.currentTimeMillis());
               dataObject.addRow(row);
            } else {
               Row row = dataObject.getRow("SSPYubikeyAuthenticator", criteria);
               row.set("YUBIKEY_DEVICE_ID", deviceId);
               row.set("MODIFIED_TIME", System.currentTimeMillis());
               dataObject.updateRow(row);
            }

            DBUtil.getPersistence().update(dataObject);
            return true;
         }

         logger.log(Level.INFO, "setYubikeyDeviceId ::: Enrollment is not allowed for the loginId - " + loginId);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "setYubikeyDeviceId ::: Exception - " + var5.getMessage(), (Throwable)var5);
      }

      return false;
   }

   public static boolean isValidYubikeyConfiguration(String clientId, String secretKey) {
      String dummyReplayedOTP = "ccccccklnijrcltrcgijljehfcitekklervcinbhgnni";

      try {
         YubicoClient client = YubicoClient.getClient(Integer.parseInt(clientId), secretKey);
         VerificationResponse yubiKeyResponse = client.verify(dummyReplayedOTP);
         ResponseStatus status = yubiKeyResponse.getStatus();
         if (status == ResponseStatus.REPLAYED_OTP) {
            return true;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "setYubikeyDeviceId ::: isValidYubikeyConfiguration - " + var6.getMessage(), (Throwable)var6);
      }

      return false;
   }

   public static boolean saveYubikeyConfiguration(Long policyId, Long configId, JSONObject requestObject) throws Exception {
      if (isValidYubikeyConfiguration(requestObject.optString("YUBIKEY_CLIENT_ID", null), requestObject.optString("YUBIKEY_SECRET_KEY", null))) {
         requestObject.put("YUBIKEY_SECRET_KEY", CryptoUtil.encrypt(requestObject.optString("YUBIKEY_SECRET_KEY", null)));
         return MFAConfigurationHandler.setServerDetails(
            MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, policyId, configId, "SSPYubikeyConfiguration", requestObject
         );
      } else {
         throw new Exception("adssp.mfa.yubico.signature.bad_signature");
      }
   }

   public static JSONObject getYubikeyConfiguration(Long policyId) {
      JSONObject yubikeyProps = new JSONObject();

      try {
         yubikeyProps = MFAConfigurationHandler.getServerProps(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, policyId, "SSPYubikeyConfiguration");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "setYubikeyDeviceId ::: getYubikeyConfiguration - " + var3.getMessage(), (Throwable)var3);
      }

      return yubikeyProps;
   }

   public static YubicoClient getYubicoClient(Long policyId) {
      JSONObject clientDetails = getYubikeyConfiguration(policyId);

      try {
         Integer CLIENT_ID = Integer.parseInt(clientDetails.optString("YUBIKEY_CLIENT_ID", null));
         String SECRETKEY = CryptoUtil.decrypt(clientDetails.optString("YUBIKEY_SECRET_KEY", null));
         return YubicoClient.getClient(CLIENT_ID, SECRETKEY);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "setYubikeyDeviceId ::: getYubicoClient - " + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public static String validateYubikeyOTP(String yubikeyOTP, Long policyId) throws Exception {
      YubicoClient client = getYubicoClient(policyId);
      if (client != null) {
         VerificationResponse yubiKeyResponse = client.verify(yubikeyOTP);
         if (yubiKeyResponse != null && yubiKeyResponse.isOk()) {
            return YubicoClient.getPublicId(yubikeyOTP);
         }
      }

      return null;
   }

   public boolean remove(Long loginId) {
      try {
         DBUtil.delete("SSPYubikeyAuthenticator", "LOGIN_ID", loginId, 0);
         EnrollmentHandler.removeRegistered(loginId, MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID);
         return true;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "setYubikeyDeviceId ::: remove - " + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public void validate(String yubikeyDeviceId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      String status = "success";
      String statusMsg = "adssp.common.text.success";
      String yubikeyOTP = requestObject.optString("YK_AUTH_CODE", "");
      if (!yubikeyOTP.isEmpty()) {
         try {
            String uniqueID = validateYubikeyOTP(yubikeyOTP, policyId);
            if (yubikeyDeviceId != null && (uniqueID == null || !uniqueID.equals(yubikeyDeviceId))) {
               status = "error";
               statusMsg = "adssp.domain_user.enrollment.ykauth.invalid_code";
            }
         } catch (YubicoVerificationException var9) {
            var9.printStackTrace();
            status = "error";
            statusMsg = "adssp.domain_user.enrollment.ykauth.server_unreachable";
         } catch (YubicoValidationFailure var10) {
            var10.printStackTrace();
            status = "error";
            statusMsg = "adssp.domain_user.enrollment.ykauth.unable_to_verify";
         } catch (Exception var11) {
            var11.printStackTrace();
            status = "error";
            statusMsg = "adssp.domain_user.enrollment.ykauth.invalid_code";
         }
      } else {
         status = "error";
         statusMsg = "adssp.domain_user.enrollment.ykauth.invalid_code";
      }

      responseObject.put("STATUS", status);
      responseObject.put("MESSAGE", statusMsg);
   }

   public boolean register(Long loginId, String yubikeyDeviceId) {
      try {
         if (setYubikeyDeviceId(loginId, yubikeyDeviceId)) {
            EnrollmentHandler.register(loginId, MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, System.currentTimeMillis());
            return true;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "setYubikeyDeviceId ::: register - " + var4.getMessage(), (Throwable)var4);
      }

      return false;
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPYubikeyAuthenticator", "LOGIN_ID"), loginId, 0);
         if (DBUtil.isRowExist("SSPYubikeyAuthenticator", criteria)) {
            return "TRUE";
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "setYubikeyDeviceId ::: isEnrolled - " + var8.getMessage(), (Throwable)var8);
      }

      return "FALSE";
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeId, JSONObject disEnrollData) throws Exception {
      JSONObject usersEnrollmentType = disEnrollData.optJSONObject("USERS_VS_ENROLLMENT_TYPE");

      try {
         TOTPUtil.removeEnrollment(
            domainName, users, isIN, loginId, "SSPYubikeyAuthenticator", "LOGIN_ID", MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID
         );

         for (int i = 0; i < users.length; i++) {
            if ((32768L & usersEnrollmentType.optLong(users[i])) == 32768L) {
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
                  MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID))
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

         logger.log(Level.INFO, "VCMobileAuthenticator DisEnrolled Users ::: " + Arrays.toString((Object[])users));
         logger.log(Level.INFO, "Yubikey DisEnrolled Users ::: " + Arrays.toString((Object[])users));
      } catch (Exception var10) {
         Exception e = var10;

         for (int ix = 0; ix < users.length; ix++) {
            if ((32768L & usersEnrollmentType.optLong(users[ix])) == 32768L) {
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
                  MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID))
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
      if ((enrollmentToken.isEnrolled() || !enrollmentToken.containsEnrollableAuths()) && isEdit && attributeAction.equalsIgnoreCase("REMOVE")) {
         if (this.remove(enrollmentToken.getLoginId())) {
            responseObject.put("sSTATUS", "Success");
            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_DISENROLLMENT",
               "DisEnroll",
               MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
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
            MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
            3,
            "adssp.common.text.failure"
         );
         responseObject.put("eSTATUS", "Failure");
      } else if (requestObject.has("YK_AUTH_CODE")) {
         String yubikeyDeviceId = null;

         try {
            yubikeyDeviceId = validateYubikeyOTP(requestObject.optString("YK_AUTH_CODE", ""), enrollmentToken.getPolicyId());
         } catch (YubicoVerificationException var9) {
            var9.printStackTrace();
            responseObject.put("eSTATUS", "adssp.domain_user.enrollment.ykauth.server_unreachable");
            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_ENROLLMENT",
               "Enroll",
               MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
               3,
               "adssp.domain_user.enrollment.ykauth.server_unreachable"
            );
            return;
         } catch (Exception var10) {
            var10.printStackTrace();
            responseObject.put("eSTATUS", "adssp.domain_user.enrollment.ykauth.invalid_code");
            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_ENROLLMENT",
               "Enroll",
               MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
               6,
               "adssp.domain_user.enrollment.ykauth.invalid_code"
            );
            return;
         }

         if (yubikeyDeviceId != null) {
            if (this.register(enrollmentToken.getLoginId(), yubikeyDeviceId)) {
               responseObject.put("sSTATUS", "SUCCESS");
               MFAAudit.addMFAEnrollmentLog(
                  requestObject,
                  enrollmentToken,
                  "SELF_ENROLLMENT",
                  "Enroll",
                  MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
                  1,
                  "adssp.common.text.success"
               );
               throw new ADSSPException("REGISTRATION_SUCCESS");
            }

            responseObject.put("eSTATUS", "adssp.domain_user.enrollment.ykauth.device_already_inuse");
            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_ENROLLMENT",
               "Enroll",
               MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
               6,
               responseObject.getString("eSTATUS")
            );
         } else {
            responseObject.put("eSTATUS", "adssp.domain_user.enrollment.ykauth.invalid_code");
            MFAAudit.addMFAEnrollmentLog(
               requestObject,
               enrollmentToken,
               "SELF_ENROLLMENT",
               "Enroll",
               MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
               6,
               responseObject.getString("eSTATUS")
            );
         }
      } else {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID))
               .optString("VERIFICATION_ENROLL_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
         responseObject.put(
            "AUTH_DISPLAY_NAME",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID))
               .optString("AUTHENTICATOR_DISPLAY_NAME", null)
         );
      }
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Long captchaBitValueForYK = MFAUtil.getDefaultCaptchaBitValues().getLong("YUBIKEY_AUTHENTICATOR");
      requestObject.put("LOGIN_ID", mfaProps.optLong("LOGIN_ID"));
      if (requestObject.has("YK_AUTH_CODE")) {
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForYK) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            JSONObject result = new JSONObject();
            this.validate(getYubikeyDeviceId(enrollmentToken.getLoginId()), enrollmentToken.getPolicyId(), requestObject, result);
            if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
               responseObject.put("sSTATUS", result.optString("MESSAGE", null));
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, "adssp.domain_user.enrollment.yubikey_auth.heading", 1, "adssp.common.text.success"
               );
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            String tfaAuditStatus = result.optString("MESSAGE", null);
            int failureStatusType = 0;
            Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
               ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
               : true;
            Boolean isVPNBackupVCEnabled = MFAUtil.isBackupVerificationEnabledForVPN(
               session, mfaProps.optBoolean("IS_BACKUP_VC_CONFIGURED"), requestObject.optString("mfa_code")
            );
            if (tfaAuditStatus.equalsIgnoreCase("adssp.domain_user.enrollment.ykauth.invalid_code")
               || tfaAuditStatus.equalsIgnoreCase("adssp.domain_user.enrollment.ykauth.unable_to_verify")) {
               tfaAuditStatus = "adssp.login.yubikey.tfa.audit_invalid_verification_code";
               failureStatusType = isModuleEnabled ? 2 : 6;
            } else if (tfaAuditStatus.equalsIgnoreCase("adssp.domain_user.enrollment.ykauth.server_unreachable")) {
               tfaAuditStatus = "adssp.login.yubikey.tfa.audit_server_unreachable";
               failureStatusType = 3;
            }

            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, "adssp.domain_user.enrollment.yubikey_auth.heading", failureStatusType, tfaAuditStatus
            );
            responseObject.put("eSTATUS", result.optString("MESSAGE", null));
            if (isModuleEnabled && !isVPNBackupVCEnabled && !tfaAuditStatus.equalsIgnoreCase("adssp.login.yubikey.tfa.audit_server_unreachable")) {
               MFAUtil.enrollBlocking(
                  enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), result.optString("STATUS", null).equalsIgnoreCase("SUCCESS"), requestObject
               );
            }
         }
      } else {
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
      }

      responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForYK) == 0L);
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject config = getYubikeyConfiguration(policyId);
      config.remove("YUBIKEY_SECRET_KEY");
      responseObject.put("YUBIKEY_PROPS", config);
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
            EnrollmentHandler.getEnrolledTime(enrollmentToken.getLoginId(), MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID)
         )
      );
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      Boolean isYubikeyAuthValuesChanged = requestObject.getBoolean("isYubikeyAuthValuesChanged");
      Long configId = requestObject.has("CONFIG_ID") ? requestObject.getLong("CONFIG_ID") : null;

      boolean e;
      try {
         if (!isYubikeyAuthValuesChanged) {
            if (configId != null) {
               MFAConfigurationHandler.setAuthConfigVsPolicyMapping(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, policyId, configId);
            }

            return true;
         }

         if (configId != null && configId == 0L) {
            configId = null;
         }

         requestObject.put("YUBIKEY_SECRET_KEY", ClientEncryptionHandler.getPlainText(requestObject.optString("YUBIKEY_SECRET_KEY", null)));
         e = saveYubikeyConfiguration(policyId, configId, requestObject);
      } catch (Exception var12) {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.opt("LOCALE"));
         responseObject.put("statusMessage", rb.getString(var12.getMessage()));
         responseObject.put("messageType", "error");
         return false;
      } finally {
         MFAConfigurationHandler.assignUnMappedPolicies();
      }

      return e;
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      DBUtil.delete("SSPYubikeyConfiguration", "CONFIG_ID", configId, 0);
      MultiFactAuthenticatorInterface.super.removeConfiguration(configId, authId);
   }
}
