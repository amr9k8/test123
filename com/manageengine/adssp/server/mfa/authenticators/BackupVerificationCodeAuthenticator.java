package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.idmf.fw.mfa.backupcode.BackupVerificationCodeHandler;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class BackupVerificationCodeAuthenticator {
   private static Logger logger = Logger.getLogger(BackupVerificationCodeAuthenticator.class.getName());

   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      requestObject.put("LOGIN_ID", mfaProps.optLong("LOGIN_ID"));
      requestObject.put("CURR_AUTH_ID", MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID);
      Long captchaBitValueForBackupCode = MFAUtil.getDefaultCaptchaBitValues().getLong("BACKUP_CODE_VERIFICATION_AUTHENTICATOR");
      if (requestObject.has("BACKUP_VERIFICATION_CODE")
         && ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForBackupCode) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject))) {
         JSONObject result = new JSONObject();
         boolean isValid = BackupVerificationCodeHandler.verifyCode(
            enrollmentToken.getLoginId(), requestObject.optString("BACKUP_VERIFICATION_CODE"), requestObject
         );
         if (isValid) {
            result.put("STATUS", "success");
            result.put("MESSAGE", "adssp.common.text.success");
         } else {
            result.put("STATUS", "error");
            result.put("MESSAGE", "idm.mfa.backup.invalid_backup_code");
         }

         if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
            String requestId = mfaProps.optString("REQUEST_ID", null);
            if (requestId != null) {
               MobileOneAuthHandler.deleteRequest(requestId);
               mfaProps.remove("REQUEST_ID");
            }

            mfaProps.put("AUTH_FACTOR_TOKEN", new JSONArray());
            responseObject.put("sSTATUS", result.optString("MESSAGE", null));
            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID, "audit.action.backup_verification_code", 1, "adssp.common.text.success"
            );
            Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
               ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
               : true;
            if (((Integer)session.getAttribute("BLOCKING_MODULE_TYPE")).equals(MFAConstants.BlockingModule.EPVPN_MFA.getBitValue()) && isModuleEnabled) {
               Long mfaAccessAuditId = (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID");

               try {
                  MFAAudit.deletePreviousVPNMFAAudit("SSPAuthenticatorAudit", mfaAccessAuditId);
               } catch (Exception var16) {
                  if (var16.getMessage().equalsIgnoreCase("NO_ROWS_FOUND")) {
                     String tableName = MFAAudit.getLastLookupTableNameFromMetatable("SSPAuthenticatorAudit");

                     try {
                        MFAAudit.deletePreviousVPNMFAAudit(tableName, mfaAccessAuditId);
                     } catch (Exception var15) {
                        logger.severe("Exception in deleting PreviousVPNMFAAudit from Backup:" + var15.getMessage());
                     }
                  } else {
                     logger.severe("Exception in deleting PreviousVPNMFAAudit:" + var16.getMessage());
                  }
               }
            }

            throw new ADSSPException("BACKUP_CODE_VERIFICATION_SUCCESS");
         }

         Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
            ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
            : true;
         if (!((Integer)session.getAttribute("BLOCKING_MODULE_TYPE")).equals(MFAConstants.BlockingModule.EPVPN_MFA.getBitValue())) {
            String tfaAuditStatus = result.optString("MESSAGE", null);
            if (tfaAuditStatus.equalsIgnoreCase("idm.mfa.backup.invalid_backup_code")) {
               tfaAuditStatus = "adssp.login.yubikey.tfa.audit_invalid_verification_code";
            }

            MFAAudit.addMFAAccessAuthenticatorAudit(
               MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID, "audit.action.backup_verification_code", isModuleEnabled ? 2 : 6, tfaAuditStatus
            );
         }

         if (isModuleEnabled) {
            JSONObject prop = MFAUtil.enrollBlocking(
               enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), result.optString("STATUS", null).equalsIgnoreCase("SUCCESS"), requestObject
            );
            if (prop.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")
               && requestObject.optBoolean("IS_NATIVE_APP")
               && MobileUtil.isThisFeatureSupported(requestObject, 171L, 165L)) {
               responseObject.put("LOAD", "authenticators/backup-verificationcode-authenticator");
            }
         }

         responseObject.put("eSTATUS", result.optString("MESSAGE", null));
      } else {
         responseObject.put("LOAD", "authenticators/backup-verificationcode-authenticator");
      }

      responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForBackupCode) == 0L);
   }
}
