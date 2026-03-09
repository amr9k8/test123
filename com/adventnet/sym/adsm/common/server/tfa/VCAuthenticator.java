package com.adventnet.sym.adsm.common.server.tfa;

import com.adventnet.sym.adsm.common.server.admin.authentication.Authenticator;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.sms.SMSAction;
import com.adventnet.sym.adsm.common.server.util.FormatUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import javax.security.auth.login.LoginException;
import org.json.JSONArray;
import org.json.JSONObject;

public class VCAuthenticator extends Authenticator {
   public boolean authenticate() throws LoginException {
      String messageType = "success";

      try {
         if (this.authStatus != null && (this.authStatus == null || this.authStatus.has(this.authRule))) {
            JSONObject tfaProviderProps = this.authStatus.getJSONObject(this.authRule);
            Boolean isVerifyMode = tfaProviderProps.has("IS_VERIFY_MODE") ? tfaProviderProps.getBoolean("IS_VERIFY_MODE") : false;
            Long providerId = tfaProviderProps.getLong("PROVIDER_ID");
            String providerName = tfaProviderProps.optString("PROVIDER_NAME", null);
            String confirmationCode = this.request.getParameter("passCode");
            if (isVerifyMode && confirmationCode != null && !confirmationCode.equals("")) {
               String verificationCode = tfaProviderProps.optString("VERIFICATION_CODE", null);
               Boolean isValidCode = verificationCode.equals(confirmationCode);
               if (!isValidCode) {
                  messageType = "error";
                  throw new LoginException("adssp.login.tfa.invalid_verification_code");
               } else {
                  return isValidCode;
               }
            } else {
               JSONObject tfaProviderModes = tfaProviderProps.getJSONObject("MODES");
               JSONArray modeNames = tfaProviderProps.getJSONArray("MODE_NAMES");
               String modeName = modeNames.getString(0);
               Long modeId = tfaProviderModes.getJSONObject(modeName).getLong("MODE_ID");
               JSONObject tfaProviderModeParams = tfaProviderModes.getJSONObject(modeName).getJSONObject("PARAMS");
               if (tfaProviderModes.length() > 1) {
                  modeId = Long.parseLong(this.request.getParameter(tfaProviderProps.optString("PROVIDER_ID", null) + "_MODE"));

                  for (int m = 0; m < modeNames.length(); m++) {
                     String mName = modeNames.getString(m);
                     if (tfaProviderModes.getJSONObject(mName).getLong("MODE_ID") == modeId) {
                        modeName = mName;
                        tfaProviderModeParams = tfaProviderModes.getJSONObject(mName).getJSONObject("PARAMS");
                        break;
                     }
                  }
               }

               tfaProviderProps.put("SELECTED_MODE", modeId);
               String msg = tfaProviderModeParams.getJSONObject("MESSAGE").optString("PARAM_VALUE", null);
               String address = tfaProviderModeParams.getJSONObject("AD_ATTRIBUTES")
                  .getJSONObject("PARAM_DISPLAY_VALUE")
                  .getJSONObject(this.request.getParameter(modeId + "_AD_ATTRIBUTES"))
                  .optString("SERVER_VALUE", null);
               String sendVia = "EMAIL_VERIFICATION_CODE".equals(modeName) ? "MAIL" : "SMS";
               int verificationCodeLength = IdentityVerifyHandler.getVerificationCodeLength((Long)this.session.getAttribute("POLICY_ID"));
               String confirmCode = IdentityVerifyHandler.generateVerificationCode(this.request, (Long)this.session.getAttribute("POLICY_ID"));
               Hashtable keyPairValue = new Hashtable();
               keyPairValue.put("confirmCode", confirmCode);
               keyPairValue.put("sAMAccountName", this.loginName);
               keyPairValue.put("userName", this.loginName);
               msg = FormatUtil.getNameFormats(this.domainName, msg, this.loginName, "sAMAccountName", keyPairValue);
               Properties userProps = UserUtil.getUserObjectDetails(this.loginName, this.domainName, new String[]{"objectGUID"});
               String objGUID = userProps.getProperty("objectGUID", "");
               String status = "adssp.common.text.success";
               Properties mailConfig = ADSMPersUtil.getMailServerSettings();
               if (sendVia.equals("MAIL")) {
                  String sub = tfaProviderModeParams.getJSONObject("SUBJECT").optString("PARAM_VALUE", null);
                  sub = FormatUtil.getNameFormats(this.domainName, sub, this.loginName, "sAMAccountName", keyPairValue);
                  Hashtable auditProps = new Hashtable();
                  HashMap map = new HashMap();
                  map.put("MAIL_IDS", new String[]{address});
                  map.put("MAIL_SERVER", (String)mailConfig.get("MAIL_SERVER"));
                  map.put("FROM_ADDRESS", (String)mailConfig.get("FROM_ADDRESS"));
                  map.put("MAIL_SUBJECT", sub);
                  map.put("MAIL_CONTENT", msg);
                  map.put("SMTP_PORT", (String)mailConfig.get("SMTP_PORT"));
                  map.put("MAIL_SERVER_USER", (String)mailConfig.get("MAIL_SERVER_USER"));
                  map.put("MAIL_SERVER_PWD", (String)mailConfig.get("MAIL_SERVER_PWD"));
                  map.put("DOMAIN_NAME", this.domainName);
                  map.put("OBJECT_GUID", objGUID);
                  map.put("NAME", this.loginName);
                  map.put("MAIL_SENT_TIME", System.currentTimeMillis());
                  map.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
                  map.put("ACTION_NAME", "adssp.reports.audit_report.notification_delivery_report.vc_login");
                  status = SendMailAPI.getInstance().sendMail(map, auditProps, mailConfig);
                  JSONObject sentToObject = new JSONObject();
                  if (status.equals("adssp.common.text.mail_sent_success")) {
                     status = "adssp.common.text.success";
                  } else {
                     status = "adssp.reset_unlock.accounts.status.unable_send_code";
                  }

                  AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, status, address);
                  auditProps.put("NOTIFICATION_SENT_TO", sentToObject);
                  AuditAPI.getInstance();
                  AuditAPI.addNotificationAuditLogs(auditProps);
               } else if (sendVia.equals("SMS")) {
                  JSONObject sentToObject = new JSONObject();
                  status = SMSAction.sendSMS(address, msg, true);
                  if (status.equals("adssp.common.text.smssent")) {
                     status = "adssp.common.text.success";
                  } else {
                     status = "adssp.reset_unlock.accounts.status.unable_send_code";
                  }

                  AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, status, address);
                  Hashtable auditLogs = new Hashtable();
                  Properties auditProps = new Properties();
                  auditProps.put("ACTION_NAME", "adssp.reports.audit_report.notification_delivery_report.vc_login");
                  auditProps.put("DOMAIN_NAME", this.domainName);
                  auditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.sms");
                  auditProps.put("MAIL_SENT_TIME", System.currentTimeMillis());
                  auditProps.put("STATUS", status);
                  auditProps.put("NAME", this.loginName);
                  auditProps.put("NOTIFICATION_SENT_TO", sentToObject);
                  auditLogs.put(objGUID, auditProps);
                  AuditAPI.getInstance();
                  AuditAPI.addNotificationAuditLogs(auditLogs);
               }

               if (!status.equalsIgnoreCase("adssp.common.text.success")) {
                  messageType = "error";
                  throw new LoginException(status);
               } else {
                  tfaProviderProps.put("VERIFICATION_CODE", confirmCode);
                  tfaProviderProps.put("IS_VERIFY_MODE", true);
                  JSONObject passCodePolicy = new JSONObject();
                  passCodePolicy.put("MIN_LEN", verificationCodeLength);
                  passCodePolicy.put("MAX_LEN", verificationCodeLength);
                  Boolean isAlphanumeric = false;

                  try {
                     Long l = Long.parseLong(confirmCode);
                     isAlphanumeric = false;
                  } catch (NumberFormatException var27) {
                     isAlphanumeric = true;
                  }

                  passCodePolicy.put("IS_ALPHA_NUMERIC", isAlphanumeric);
                  tfaProviderProps.put("PASS_CODE_POLICY", passCodePolicy);
                  this.authStatus.put(this.authRule, tfaProviderProps);
                  this.needAudit = false;
                  throw new Exception("TWO_FACTOR");
               }
            }
         } else {
            this.needAudit = false;
            return false;
         }
      } catch (Exception var28) {
         if (this.authStatus != null) {
            try {
               this.authStatus.put("AUTH_STATE", 2);
               if (this.authStatus.has(this.authRule)) {
                  this.authStatus.getJSONObject(this.authRule).put("AUTH_STATE", 2);
               }
            } catch (Exception var26) {
               var26.printStackTrace();
            }
         }

         if (!"TWO_FACTOR".equals(var28.getMessage())) {
            this.request.setAttribute("message", var28.getMessage());
            this.request.setAttribute("messageType", messageType);
            int statusx = 0;
            if ("success".equalsIgnoreCase(messageType)) {
               statusx = 1;
            }

            this.errMsg = var28.getMessage();
            if (this.session.getAttribute("isWinLogTFA") != null) {
               this.auditType = "adssp.reports.audit_report.user_attempts.type_windows_login_text";
            }

            AuditAPI.getInstance()
               .addUserAttemptsAuditLog(
                  this.request, this.loginName, this.domainName, this.auditType, this.errMsg, statusx, (Long)this.session.getAttribute("POLICY_ID")
               );
         }

         this.needAudit = false;
         throw new LoginException("TWO_FACTOR");
      }
   }
}
