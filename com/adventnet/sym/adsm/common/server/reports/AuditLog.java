package com.adventnet.sym.adsm.common.server.reports;

import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.audit.AuditOperation;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class AuditLog {
   private static Logger logger = Logger.getLogger(AuditLog.class.getName());

   public static void addUserAttemptsAuditLog(
      String loginName,
      String domainName,
      String auditType,
      String errMsg,
      int status,
      String ip,
      String accessMode,
      String policyName,
      String conditionalAccessRuleName
   ) throws OutOfMemoryError {
      addUserAttemptsAuditLog(
         loginName, domainName, auditType, errMsg, System.currentTimeMillis(), status, ip, accessMode, policyName, conditionalAccessRuleName
      );
   }

   public static void addUserAttemptsAuditLog(
      String loginName,
      String domainName,
      String auditType,
      String errMsg,
      Long time,
      int status,
      String ip,
      String accessMode,
      String policyName,
      String conditionalAccessRuleName
   ) throws OutOfMemoryError {
      class Action extends Thread {
         String loginName;
         String domainName;
         String auditType;
         String errMsg;
         Long time;
         int status;
         String ip;
         String accessMode;
         String policyName;
         String conditionalAccessRuleName;

         Action(
            String loginName,
            String domainName,
            String auditType,
            String errMsg,
            Long time,
            int status,
            String ip,
            String accessMode,
            String policyName,
            String conditionalAccessRuleName
         ) {
            this.loginName = loginName;
            this.domainName = domainName;
            this.auditType = auditType;
            this.errMsg = errMsg;
            this.time = time;
            this.status = status;
            this.ip = ip;
            this.accessMode = accessMode;
            this.policyName = policyName;
            this.conditionalAccessRuleName = conditionalAccessRuleName;
         }

         @Override
         public void run() {
            try {
               String tableName = "SSPUserAttemptsAudit";
               if (!AuditReportHandler.isAuditTableExist(tableName) && !CreateAuditTable.create(tableName)) {
                  return;
               }

               if (this.errMsg != null && !this.errMsg.equals("")) {
                  if (this.status == -1) {
                     this.status = 0;
                  }

                  this.errMsg = AuditLog.getErrMsg(this.errMsg);
               } else {
                  if (this.status == -1) {
                     this.status = 1;
                  }

                  this.errMsg = "adssp.common.text.success";
               }

               if (this.loginName != null) {
                  this.domainName = this.domainName != null && (this.domainName == null || !this.domainName.equals("")) ? this.domainName : "-";
                  Map result = (HashMap)CommonUtil.getHostDetails(this.ip);
                  HashMap<String, Object> attemptAuditProps = new HashMap<>();
                  attemptAuditProps.put("LOGIN_NAME", this.loginName);
                  attemptAuditProps.put("DOMAIN_NAME", this.domainName);
                  attemptAuditProps.put("HOST", (String)result.get("host"));
                  attemptAuditProps.put("IP", (String)result.get("ip"));
                  attemptAuditProps.put("TIME", this.time);
                  attemptAuditProps.put("TYPE", this.auditType);
                  attemptAuditProps.put("STATUS", this.status);
                  attemptAuditProps.put("ERROR_MESSAGE", this.errMsg);
                  if (this.accessMode != null) {
                     this.accessMode = AuditLog.getAccessMode(this.accessMode);
                  }

                  attemptAuditProps.put("ACCESS_MODE", this.accessMode);
                  attemptAuditProps.put("POLICY_NAME", this.policyName);
                  attemptAuditProps.put("CA_RULE_NAME", this.conditionalAccessRuleName);
                  AuditOperation.getInstance(tableName).addAudit(attemptAuditProps);
                  AdventNetResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
                  if (!(this.auditType + "_attempt").equalsIgnoreCase(adminRb.getString(this.auditType + "_attempt"))) {
                     this.auditType = this.auditType + "_attempt";
                  }

                  JSONObject jsonLog = AuditAPI.getInstance()
                     .setAuditProps(
                        this.loginName,
                        this.domainName,
                        this.time,
                        this.auditType,
                        (String)result.get("ip"),
                        (String)result.get("host"),
                        this.accessMode,
                        this.errMsg
                     );
                  jsonLog.put("POLICY_NAME", this.policyName);
                  jsonLog.put("CA_RULE_NAME", this.conditionalAccessRuleName);
                  AuditLog.logger.log(Level.INFO, "calling LogForwarderAPI : " + jsonLog.toString());
                  LogForwarderAPI.getInstance().sendMessage(jsonLog);
               }
            } catch (Exception var6) {
               var6.printStackTrace();
            }
         }
      }

      Action acn = new Action(loginName, domainName, auditType, errMsg, time, status, ip, accessMode, policyName, conditionalAccessRuleName);
      acn.start();
   }

   private static String getAccessMode(String accessMode) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      if (accessMode != null && !accessMode.equalsIgnoreCase("")) {
         if (accessMode.equalsIgnoreCase("NApp_Android")) {
            accessMode = rb.getString("adssp.mfa.access_mode.android_napp");
         } else if (accessMode.equalsIgnoreCase("MApp")) {
            accessMode = rb.getString("adssp.mfa.access_mode.mobile_site");
         } else if (accessMode.equalsIgnoreCase("NApp_IOS")) {
            accessMode = rb.getString("adssp.mfa.access_mode.ios_napp");
         } else if (accessMode.equalsIgnoreCase("WebPage")) {
            accessMode = rb.getString("adssp.mfa.access_mode.desktop");
         }
      }

      return accessMode;
   }

   private static String getErrMsg(String errMsg) {
      if (errMsg.equals("adssp.login.common.error.invalid_login")) {
         return "adssp.reports.audit_report.user_attempts.error.invalid_login";
      } else if (errMsg.equals("adssp.login.common.error.acc_has_locked")) {
         return "adssp.reports.audit_report.user_attempts.error.acc_locked";
      } else if (errMsg.equals("adssp.login.common.error.acc_has_expired")) {
         return "adssp.reports.audit_report.user_attempts.error.acc_expired";
      } else if (errMsg.equals("adssp.login.common.error.acc_has_disabled")) {
         return "adssp.reports.audit_report.user_attempts.error.acc_disabled";
      } else if (errMsg.equals("adssp.login.common.error.acc_has_restricted")) {
         return "adssp.reports.audit_report.user_attempts.error.user_restricted";
      } else if (errMsg.equals("adssp.login.common.error.pwd_expired")) {
         return "adssp.reports.audit_report.user_attempts.error.pwd_expired";
      } else if (errMsg.equals("adssp.security.que.rp.ua.page.account.blocked")) {
         return "adssp.reports.audit_report.user_attempts.error.user_blocked";
      } else if (errMsg.equals("adssp.reset_unlock.accounts.rp_ua.permission_denied_contact_admin")) {
         return "adssp.reports.audit_report.user_attempts.error.permission_denied";
      } else if (errMsg.equals("adssp.reset_unlock.accounts.username.error_invalid_not_enrolled")) {
         return "adssp.reports.audit_report.user_attempts.error.invalid_not_enrolled";
      } else if (errMsg.equals("adssp.reset_unlock.accounts.not_reg_verification_code")) {
         return "adssp.reports.audit_report.user_attempts.error.not_enrolled_ver_code";
      } else if (errMsg.equals("adssp.reset_unlock.accounts.not_reg_security_qa")) {
         return "adssp.reports.audit_report.user_attempts.error.not_enrolled_sec_qa";
      } else if (errMsg.equals("adssp.reset_unlock.accounts.not_reg_auth_app")) {
         return "adssp.reports.audit_report.user_attempts.error.not_enrolled_auth_app";
      } else if (errMsg.equals("adssp.reset_unlock.accounts.not_reg_duo_app")) {
         return "adssp.reports.audit_report.user_attempts.error.not_enrolled_duo_security";
      } else if (errMsg.equals("adssp.login.tfa.invalid_verification_code")) {
         return "adssp.login.tfa.audit_invalid_verification_code";
      } else if (errMsg.equals("adssp.login.tfa.rsa_new_pin_accepted")) {
         return "adssp.login.tfa.rsa_audit_new_pin_accepted";
      } else if (errMsg.equals("adssp.login.tfa.rsa_new_pin_not_accepted")) {
         return "adssp.login.tfa.rsa_audit_new_pin_not_accepted";
      } else if (errMsg.equals("adssp.login.tfa.rsa_system_pin_not_accepted")) {
         return "adssp.login.tfa.rsa_audit_system_pin_not_accepted";
      } else if (errMsg.equals("adssp.login.tfa.rsa_new_oda_pin_accepted")) {
         return "adssp.login.tfa.rsa_audit_new_oda_pin_accepted";
      } else if (errMsg.equals("adssp.reset_unlock.accounts.not_reg.mobile_app_auth.push")) {
         return "adssp.reports.audit_report.user_attempts.error.not_enrolled_push_notification";
      } else if (errMsg.equals("adssp.reset_unlock.accounts.not_reg.mobile_app_auth.finger_print")) {
         return "adssp.reports.audit_report.user_attempts.error.not_enrolled_finger_print";
      } else if (errMsg.equals("adssp.reset_unlock.accounts.not_reg.mobile_app_auth.qr_code")) {
         return "adssp.reports.audit_report.user_attempts.error.not_enrolled_qr_code";
      } else {
         return errMsg.equals("adssp.reset_unlock.accounts.not_reg.mobile_app_auth.totp")
            ? "adssp.reports.audit_report.user_attempts.error.not_enrolled_totp"
            : errMsg;
      }
   }
}
