package com.adventnet.sym.adsm.common.server.tfa;

import com.adventnet.sym.adsm.common.server.admin.authentication.Authenticator;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.rsa.authagent.authapi.AuthSession;
import com.rsa.authagent.authapi.AuthSessionFactory;
import com.rsa.authagent.authapi.PinData;
import javax.security.auth.login.LoginException;
import org.json.JSONObject;

public class RSAAuthenticator extends Authenticator {
   public boolean authenticate() throws LoginException {
      AuthSessionFactory api = null;
      AuthSession authSession = null;
      Boolean closeSession = false;
      String messageType = "error";
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         if (this.authStatus == null || this.authStatus != null && !this.authStatus.has(this.authRule)) {
            this.needAudit = false;
            return false;
         } else {
            int status = 1;
            JSONObject tfaProviderProps = this.authStatus.getJSONObject(this.authRule);
            tfaProviderProps.put("PASS_CODE_POLICY", new JSONObject());
            this.authStatus.put(this.authRule, tfaProviderProps);
            String passCode = this.request.getParameter("passCode");
            String rsaUserName = this.loginName;
            if (this.session.getAttribute("RSA_API") == null) {
               api = AuthSessionFactory.getInstance();
               authSession = api.createUserSession();
               this.session.setAttribute("RSA_API", api);
               this.session.setAttribute("RSA_API_SESSION", authSession);
               status = authSession.lock(rsaUserName);
            } else {
               api = (AuthSessionFactory)this.session.getAttribute("RSA_API");
               authSession = (AuthSession)this.session.getAttribute("RSA_API_SESSION");
            }

            if (tfaProviderProps.has("STATUS")) {
               status = tfaProviderProps.getInt("STATUS");
            }

            if (status == 5) {
               status = authSession.pin(passCode);
               closeSession = true;
               tfaProviderProps.put("STATUS", status);
               if (status != 6) {
                  messageType = "error";
                  throw new LoginException("adssp.login.tfa.rsa_new_pin_not_accepted");
               } else if (this.request.getParameter("onDemandAccess") != null) {
                  messageType = "success";
                  throw new LoginException("adssp.login.tfa.rsa_new_oda_pin_accepted");
               } else {
                  messageType = "success";
                  throw new LoginException("adssp.login.tfa.rsa_new_pin_accepted");
               }
            } else {
               if (status == 2) {
                  status = authSession.next(passCode);
                  tfaProviderProps.put("STATUS", status);
                  closeSession = true;
               } else {
                  status = authSession.check(rsaUserName, passCode);
               }

               if (!tfaProviderProps.has("TRUST")) {
                  tfaProviderProps.put("TRUST", "checked");
               } else {
                  tfaProviderProps.put("TRUST", "");
               }

               if (this.request.getParameter("TRUST") != null) {
                  tfaProviderProps.put("TRUST", "checked");
               }

               if (status == 0) {
                  if (this.request.getParameter("onDemandAccess") == null) {
                     closeSession = true;
                     return true;
                  }

                  tfaProviderProps.put("STATUS", 2);
               } else if (status == 5) {
                  PinData pinData = authSession.getPinData();
                  int pinGenerationType = pinData.getUserSelectable();
                  if (pinGenerationType == 0) {
                     status = authSession.pin(pinData.getSystemPin());
                     closeSession = true;
                     tfaProviderProps.put("STATUS", status);
                     if (status != 6) {
                        messageType = "error";
                        throw new LoginException("adssp.login.tfa.rsa_system_pin_not_accepted");
                     }

                     JSONObject rsaPinData = new JSONObject();
                     rsaPinData.put("SYSTEM_PIN", pinData.getSystemPin());
                     tfaProviderProps.put("PASS_CODE_POLICY", rsaPinData);
                  } else if (pinGenerationType == 1 || pinGenerationType == 2) {
                     JSONObject rsaPinData = new JSONObject();
                     rsaPinData.put("MIN_LEN", pinData.getMinPinLength());
                     rsaPinData.put("MAX_LEN", pinData.getMaxPinLength());
                     rsaPinData.put("IS_ALPHA_NUMERIC", pinData.isAlphanumeric());
                     if (pinGenerationType == 2) {
                        rsaPinData.put("SYSTEM_PIN", pinData.getSystemPin());
                     }

                     tfaProviderProps.put("PASS_CODE_POLICY", rsaPinData);
                     tfaProviderProps.put("STATUS", 5);
                     this.authStatus.put(this.authRule, tfaProviderProps);
                     messageType = "success";
                     throw new LoginException("adssp.login.tfa.rsa_new_pin_required");
                  }
               } else if (status == 1 || status == 4) {
                  closeSession = true;
                  messageType = "error";
                  throw new LoginException("adssp.login.tfa.rsa_invalid_passcode");
               }

               if (status == 2) {
                  JSONObject rsaPinData = new JSONObject();
                  tfaProviderProps.put("PASS_CODE_POLICY", rsaPinData);
                  tfaProviderProps.put("STATUS", 2);
                  this.authStatus.put(this.authRule, tfaProviderProps);
                  messageType = "success";
                  throw new LoginException("adssp.login.tfa.rsa_next_code_required");
               } else {
                  this.needAudit = false;
                  throw new Exception("TWO_FACTOR");
               }
            }
         }
      } catch (Exception var31) {
         if (this.authStatus != null) {
            try {
               this.authStatus.put("AUTH_STATE", 2);
               if (this.authStatus.has(this.authRule)) {
                  this.authStatus.getJSONObject(this.authRule).put("AUTH_STATE", 2);
               }
            } catch (Exception var30) {
               var30.printStackTrace();
            }
         }

         if (!"TWO_FACTOR".equals(var31.getMessage())) {
            this.errMsg = var31.getMessage();
            this.errMsg = this.errMsg.contains("sdconf.rec not found") ? rb.getString("adssp.configuration.rsa.sdconf_absent_error") : this.errMsg;
            this.request.setAttribute("message", this.errMsg);
            this.request.setAttribute("messageType", messageType);
            int statusx = 0;
            if ("success".equalsIgnoreCase(messageType)) {
               statusx = 1;
            }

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
      } finally {
         if (closeSession) {
            try {
               this.session.removeAttribute("RSA_API");
               this.session.removeAttribute("RSA_API_SESSION");
            } catch (Exception var29) {
               var29.printStackTrace();
            }

            try {
               if (authSession != null) {
                  authSession.close();
               }
            } catch (Exception var28) {
               var28.printStackTrace();
            }

            try {
               if (api != null) {
                  api.shutdown();
               }
            } catch (Exception var27) {
               var27.printStackTrace();
            }
         }
      }
   }
}
