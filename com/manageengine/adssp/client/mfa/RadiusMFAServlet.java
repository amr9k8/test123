package com.manageengine.adssp.client.mfa;

import com.manageengine.adssp.server.api.session.SessionFactory;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.RadiusMFAHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.api.MFAAPIController;
import com.manageengine.adssp.server.mfa.authenticators.SSPMobileAppAuthenticator;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.text.MessageFormat;
import java.util.Hashtable;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class RadiusMFAServlet {
   private static Logger logger = Logger.getLogger(RadiusMFAServlet.class.getName());
   private static volatile RadiusMFAServlet instance = null;

   public static RadiusMFAServlet getInstance() {
      if (instance == null) {
         synchronized (RadiusMFAServlet.class) {
            if (instance == null) {
               instance = new RadiusMFAServlet();
            }
         }
      }

      return instance;
   }

   public void doPreAuth(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         String userName = StringUtil.decodeURIComponent(request.getParameter("user_name"));
         String domainName = StringUtil.decodeURIComponent(request.getParameter("domain_name"));
         boolean isInputValid = false;
         if (!StringUtil.isEmpty(userName)) {
            if (!StringUtil.isEmpty(domainName) && userName.indexOf("\\") != -1) {
               userName = userName.substring(userName.indexOf("\\") + 1);
            } else if (userName.contains("@") || userName.contains("\\")) {
               Hashtable h = UserUtil.getLogonNameFromUPN(userName);
               userName = (String)h.get("userName");
               domainName = (String)h.get("domainName");
            }

            JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
            domainName = domainDetails.has("DOMAIN_NAME") ? domainDetails.optString("DOMAIN_NAME", null) : "";
            isInputValid = !StringUtil.isEmpty(userName) && !StringUtil.isEmpty(domainName);
         }

         if (isInputValid) {
            CommonUtil.parseRequest(request, requestObject);
            this.parseRequest(request, requestObject);
            requestObject.put("user_name", userName);
            requestObject.put("domain_name", domainName);
            requestObject.put("MFA_MODULE", "RADIUS");
            requestObject.put("MFA_MODULE_APP", "VPN");
            requestObject.put("OPERATION", "TWOFACTOR");
            responseObject = MFAAPIController.doPreAuth(requestObject);
            Locale userLocale = ResourceBundleMgr.getInstance()
               .getLocale(ResourceBundleMgr.getInstance().getClientLocaleId(requestObject.optLong("LOGIN_ID", 1L)));
            requestObject.put("LOCALE", userLocale);
            if ("allow".equals(responseObject.optString("result"))) {
               String mfaTransId = responseObject.optString("mfa_transaction_id", null);
               JSONObject authResponseObj = new JSONObject();
               if (!requestObject.optBoolean("IS_SECURE_LINK_MODE_ENABLED")) {
                  MFAAPIController.authenticate(mfaTransId, requestObject, authResponseObj, true);
               }

               this.interfereAuthResponse(mfaTransId, request, requestObject, authResponseObj, responseObject);
            } else if ("deny".equals(responseObject.optString("result"))
               && ("enroll".equals(responseObject.optString("status")) || "ACCOUNT_BLOCKED".equals(responseObject.optString("status")))) {
               String errorMessage = "ACCOUNT_BLOCKED".equals(responseObject.optString("status"))
                  ? "adssp.security.que.rp.ua.page.account.blocked"
                  : "adssp.reports.audit_report.user_attempts.error.mfa_notenrolled";
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
               Long policyId = requestObject.opt("SESSION") != null ? (Long)((HttpSession)requestObject.opt("SESSION")).getAttribute("POLICY_ID") : null;
               AuditAPI.getInstance()
                  .addUserAttemptsAuditLog(
                     requestObject.optString("IP_ADDRESS", null),
                     RadiusMFAHandler.getAuditAccessMode("VPN"),
                     userName,
                     domainName,
                     RadiusMFAHandler.getUserAttemptAuditType("VPN"),
                     rb.getString(errorMessage),
                     -1,
                     policyId
                  );
            }
         } else {
            responseObject.put("result", "deny");
            responseObject.put("status_msg", "adssp.mfa.endpoint.api.status_msg.invalid_user_domain");
            logger.log(Level.INFO, "RadiusMFAServlet :: doPreAuth : Invalid input - userName: " + userName + ", domainName: " + domainName);
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "RadiusMFAServlet :: doPreAuth : Exception - ", (Throwable)var17);
      } finally {
         String statusMsg = responseObject.optString("status_msg");
         if (statusMsg != null && statusMsg.startsWith("adssp.")) {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
            responseObject.put("status_msg", rb.getString(statusMsg));
         }

         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }

   public void authenticate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      JSONObject authResponseObj = new JSONObject();
      JSONObject requestObject = new JSONObject();

      try {
         String mfaTransId = request.getParameter("mfa_transaction_id");
         if (StringUtil.isEmpty(mfaTransId)) {
            responseObject.put("result", "failure");
            responseObject.put("status_msg", "adssp.mfa.endpoint.api.status_msg.session_invalid");
            responseObject.put("status", "failure");
            logger.log(Level.INFO, "RadiusMFAServlet :: authenticate : MFA_TRANSACTION_ID empty in request");
         } else {
            CommonUtil.parseRequest(request, requestObject);
            this.parseRequest(request, requestObject);
            this.interfereAuthRequest(requestObject);
            MFAAPIController.authenticate(mfaTransId, requestObject, authResponseObj, false);
            authResponseObj = this.handleMFABackupVerification(mfaTransId, requestObject, authResponseObj);
            this.interfereAuthResponse(mfaTransId, request, requestObject, authResponseObj, responseObject);
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "RadiusMFAServlet :: authenticate : Exception - ", (Throwable)var13);
      } finally {
         String statusMsg = responseObject.optString("status_msg");
         ADSSPResourceBundle rb = null;
         rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         responseObject.put("status_msg", rb.getString(statusMsg));
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }

   public void getAuthStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         String mfaTransId = request.getParameter("mfa_transaction_id");
         JSONObject sessionMFAProps = SessionFactory.getSession(mfaTransId);
         if (sessionMFAProps == null) {
            responseObject.put("result", "failure");
            responseObject.put("status_msg", "adssp.mfa.endpoint.api.status_msg.session_invalid");
            responseObject.put("status", "failure");
            logger.log(Level.INFO, "RadiusMFAServlet :: getAuthStatus : Invalid MFA Session transaction");
         } else {
            boolean isSecureLinkEnabled = sessionMFAProps.getJSONObject("MFA_PROPS").getBoolean("IS_SECURE_LINK_MODE_ENABLED");
            JSONObject mfaProps = sessionMFAProps.getJSONObject("MFA_PROPS");
            if (isSecureLinkEnabled) {
               String status = mfaProps.optString("vpn_status");
               responseObject.put("result", "success");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", status.equalsIgnoreCase("check_auth_status") ? "" : status);
            } else if (!StringUtil.isEmpty(mfaTransId) && !StringUtil.isEmpty(mfaProps.optString("REQUEST_ID"))) {
               JSONObject requestObject = new JSONObject();
               JSONObject statusObj = new JSONObject();
               this.parseRequest(request, requestObject);
               SSPMobileAppAuthenticator.checkOneAuthStatus(mfaProps.optString("REQUEST_ID", null), statusObj);
               responseObject.put("result", "success");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", statusObj.optString("ONE_AUTH_STATUS", null));
            } else {
               responseObject.put("result", "failure");
               responseObject.put("status_msg", "adssp.mfa.endpoint.api.status_msg.session_invalid");
               responseObject.put("status", "failure");
               logger.log(Level.INFO, "RadiusMFAServlet :: getAuthStatus : Empty MFA_TRANSACTION_ID or ONEWAY_MFA_REQID in request");
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "RadiusMFAServlet :: getAuthStatus : Exception - ", (Throwable)var13);
         responseObject.put("result", "failure");
         responseObject.put("status_msg", "adssp.mfa.endpoint.api.status_msg.session_invalid");
         responseObject.put("status", "failure");
      } finally {
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }

   private void interfereAuthRequest(JSONObject requestObject) {
      try {
         if (requestObject.has("mfa_code")) {
            String vcode = requestObject.get("mfa_code").toString();
            requestObject.put("AUTH_CODE", vcode);
            requestObject.put("MS_AUTH_CODE", vcode);
            requestObject.put("YK_AUTH_CODE", vcode);
            requestObject.put("ZOHO_ONE_AUTH_CODE", vcode);
            requestObject.put("CUSTOM_TOTP_AUTH_CODE", vcode);
            requestObject.put("CONFIRMATION_CODE", vcode);
            requestObject.put("VALIDATE_OTP", true);
            requestObject.put("ENTERED_OTP", vcode);
            requestObject.put("time", System.currentTimeMillis());
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "RadiusMFAServlet :: interfereAuthRequest : Exception - ", (Throwable)var3);
      }
   }

   private void interfereAuthResponse(
      String mfaTransId, HttpServletRequest request, JSONObject requestObject, JSONObject authResponseObject, JSONObject responseObject
   ) throws Exception {
      try {
         String customTOTPAuthName = "";
         if (authResponseObject.optLong("CURR_AUTH_ID") == MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) {
            customTOTPAuthName = authResponseObject.optString("AUTHENTICATOR_NAME");
            authResponseObject.put("AUTHENTICATOR_NAME", "CustomTOTPAuthenticator");
         }

         String authName = authResponseObject.optString("AUTHENTICATOR_NAME");
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         if (authResponseObject.has("LOAD") && "VERIFICATION_SUCCESS".equals(authResponseObject.optString("LOAD", null))) {
            if ("success".equals(authResponseObject.optString("result", null))) {
               responseObject.put("result", "success");
               responseObject.put("status_msg", rb.getString("adssp.mfa.endpoint.api.status_msg.success"));
               if (authResponseObject.has("RADIUS_RESPONSE_ATTRIBUTES") && authResponseObject.optJSONArray("RADIUS_RESPONSE_ATTRIBUTES") != null) {
                  logger.log(
                     Level.INFO,
                     "RadiusMFAServlet :: interfereAuthResponse : Adding configured Radius response attributes to access accept packet after successful MFA verification"
                  );
                  responseObject.put("radius_response_attributes", authResponseObject.optJSONArray("RADIUS_RESPONSE_ATTRIBUTES"));
               }
            } else {
               responseObject.put("result", "failure");
               responseObject.put(
                  "status_msg",
                  rb.getString(
                     StringUtil.isEmpty(authResponseObject.optString("status_msg"))
                        ? "adssp.mfa.endpoint.api.status_msg.failure"
                        : authResponseObject.optString("status_msg", null)
                  )
               );
               responseObject.put("status", "failure");
            }

            MFAAPIController.deleteSession(mfaTransId);
            return;
         }

         if (authResponseObject.has("eSTATUS") || authResponseObject.has("result") && "failure".equalsIgnoreCase(authResponseObject.optString("result"))) {
            String errorMsg = authResponseObject.has("eSTATUS") ? authResponseObject.optString("eSTATUS", null) : authResponseObject.optString("status_msg");
            responseObject.put("result", "error");
            responseObject.put("status_msg", rb.getString(errorMsg));
            if (!RadiusMFAHandler.isChallengeBasedAuth(authName) && !"idm.mfa.backup.invalid_backup_code".equals(errorMsg)) {
               logger.log(Level.INFO, "RadiusMFAServlet :: interfereAuthResponse : destroying oneway mfa session");
               MFAAPIController.deleteSession(mfaTransId);
               if ("adssp.reset_unlock.accounts.finger_print_fail".equals(errorMsg)) {
                  responseObject.put("status_msg", rb.getString("adssp.login.tfa.audit_invalid_finger_print"));
               }
            } else {
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", "prompt_mfa");
            }

            return;
         }

         StringBuilder statusMsg = new StringBuilder();
         JSONObject sessionMFAProps = SessionFactory.getSession(mfaTransId);
         if (sessionMFAProps == null) {
            responseObject.put("result", "failure");
            responseObject.put("status_msg", "adssp.mfa.endpoint.api.status_msg.session_invalid");
            responseObject.put("status", "failure");
            logger.log(Level.INFO, "RadiusMFAServlet :: interfereAuthResponse : Invalid MFA Session transaction");
         } else {
            JSONObject mfaProps = sessionMFAProps.getJSONObject("MFA_PROPS");
            if (requestObject.optBoolean("IS_SECURE_LINK_MODE_ENABLED")) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("oneway_mfa_req_id", mfaTransId);
               responseObject.put("status", "check_auth_status");
            } else if (("PUSH_NOTIFICATION_AUTH".equals(authName) || "FINGER_PRINT_AUTH".equals(authName))
               && "authenticators/ssp-mobileapp-authenticator".equals(authResponseObject.optString("LOAD"))
               && !StringUtil.isEmpty(mfaProps.optString("REQUEST_ID"))) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("oneway_mfa_req_id", mfaProps.optString("REQUEST_ID", null));
               responseObject.put("status", "check_auth_status");
               statusMsg.append(rb.getString("adssp.mfa.endpoint.api.reply_msg.oneauth_request_msg"));
            } else if ("Mail Authentication".equals(authName) && "authenticators/mail-authenticator".equals(authResponseObject.optString("LOAD"))) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", "prompt_mfa");
               statusMsg.append(
                  MessageFormat.format(rb.getString("adssp.mfa.endpoint.api.reply_msg.prompt_vc_email"), authResponseObject.optString("CHOSEN_MAIL_ADDRESS"))
               );
            } else if ("VerifyCodeSMS".equals(authName) && "authenticators/sms-authenticator".equals(authResponseObject.optString("LOAD"))) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", "prompt_mfa");
               statusMsg.append(
                  MessageFormat.format(rb.getString("adssp.mfa.endpoint.api.reply_msg.prompt_vc_sms"), authResponseObject.optString("CHOSEN_MOBILE_NUMBER"))
               );
            } else if ("Mobile Authenticator".equals(authName) && "authenticators/google-authenticator".equals(authResponseObject.optString("LOAD"))) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", "prompt_mfa");
               statusMsg.append(rb.getString("adssp.mfa.endpoint.api.reply_msg.prompt_totp_google"));
            } else if ("MSAuthenticator".equals(authName) && "authenticators/microsoft-authenticator".equals(authResponseObject.optString("LOAD"))) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", "prompt_mfa");
               statusMsg.append(rb.getString("adssp.mfa.endpoint.api.reply_msg.prompt_totp_ms"));
            } else if ("ZohoOneAuthenticator".equals(authName) && "authenticators/zoho-one-auth-authenticator".equals(authResponseObject.optString("LOAD"))) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", "prompt_mfa");
               statusMsg.append(rb.getString("adssp.mfa.endpoint.api.reply_msg.prompt_totp_zoho"));
            } else if ("YUBIKEY_AUTHENTICATOR".equals(authName) && "authenticators/yubikey-authenticator".equals(authResponseObject.optString("LOAD"))) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", "prompt_mfa");
               statusMsg.append(rb.getString("adssp.mfa.domain_user.yubikey_authenticator.enter_code"));
            } else if ("TOTP_AUTH".equals(authName)
               && "authenticators/ssp-mobileapp-authenticator".equals(authResponseObject.optString("LOAD"))
               && !StringUtil.isEmpty(mfaProps.optString("REQUEST_ID"))) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", "prompt_mfa");
               statusMsg.append(rb.getString("adssp.mfa.endpoint.api.reply_msg.prompt_totp_ssp"));
            } else if ("CustomTOTPAuthenticator".equals(authName)
               && "authenticators/custom-totp-auth-authenticator".equals(authResponseObject.optString("LOAD"))) {
               responseObject.put("result", "allow");
               responseObject.put("mfa_transaction_id", mfaTransId);
               responseObject.put("status", "prompt_mfa");
               statusMsg.append(MessageFormat.format(rb.getString("adssp.mfa.endpoint.api.reply_msg.prompt_custom_totp"), customTOTPAuthName));
            } else if (authResponseObject.has("result")) {
               responseObject.put("result", authResponseObject.optString("result"));
               statusMsg.append(rb.getString(authResponseObject.optString("status_msg")));
               if ("success".equals(authResponseObject.optString("result", null))
                  && authResponseObject.has("RADIUS_RESPONSE_ATTRIBUTES")
                  && authResponseObject.optJSONArray("RADIUS_RESPONSE_ATTRIBUTES") != null) {
                  logger.log(
                     Level.INFO,
                     "RadiusMFAServlet :: interfereAuthResponse : Adding configured Radius response attributes to access accept packet after successful MFA verification"
                  );
                  responseObject.put("radius_response_attributes", authResponseObject.optJSONArray("RADIUS_RESPONSE_ATTRIBUTES"));
               }
            } else {
               responseObject.put("result", "error");
               statusMsg.append("Unknown MFA response. Please contact the administrator.");
               MFAAPIController.deleteSession(mfaTransId);
               logger.log(Level.INFO, "RadiusMFAServlet :: interfereAuthResponse : MFA failed, destroying mfa session");
            }

            if (authResponseObject.has("TOTAL_NO_OF_FACTORS")
               && authResponseObject.getLong("TOTAL_NO_OF_FACTORS") > 1L
               && !"error".equalsIgnoreCase(responseObject.optString("result"))) {
               statusMsg.append(
                  MessageFormat.format(
                     rb.getString("adssp.mfa.endpoint.api.reply_msg.mfa_step"),
                     authResponseObject.getLong("TOTAL_NO_OF_FACTORS") - authResponseObject.getLong("MFA_NO_OF_FACTORS") + 1L,
                     authResponseObject.getLong("TOTAL_NO_OF_FACTORS")
                  )
               );
            }

            responseObject.put("status_msg", statusMsg.toString());
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "RadiusMFAServlet :: interfereAuthResponse : Exception - ", (Throwable)var12);
      }
   }

   private void parseRequest(HttpServletRequest request, JSONObject requestObject) {
      try {
         requestObject.put("USER_AGENT", request.getHeader("User-Agent"));
         requestObject.put("SESSION", request.getSession());
         requestObject.put("IP_ADDRESS", com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request));
         requestObject.put("HOST", request.getRemoteHost());
         requestObject.put("REQUEST_URI", request.getRequestURI());
         requestObject.put("SERVER_PORT", request.getServerPort());
         requestObject.put("REQUEST_SCHEME", request.getScheme());
         requestObject.put("CONTEXT_PATH", request.getContextPath());
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "RadiusMFAServlet :: parseRequest : Exception - ", (Throwable)var4);
      }
   }

   private JSONObject handleMFABackupVerification(String mfaTransId, JSONObject requestObject, JSONObject authResponseObject) {
      try {
         String verificationCode = requestObject.optString("mfa_code");
         String authName = authResponseObject.optLong("CURR_AUTH_ID") == MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID
            ? "CustomTOTPAuthenticator"
            : authResponseObject.optString("AUTHENTICATOR_NAME");
         if (authResponseObject.has("eSTATUS")
            && RadiusMFAHandler.isChallengeBasedAuth(authName)
            && authResponseObject.optBoolean("IS_BACKUP_VC_ALLOWED")
            && verificationCode.length() > 0) {
            logger.log(Level.SEVERE, "RadiusMFAServlet :: handleMFABackupVerification : Verfying the code for backup verification");
            authResponseObject = new JSONObject();
            requestObject.put("BACKUP_VERIFICATION_CODE", verificationCode);
            requestObject.put("IS_BACKUP_VC_CONFIGURED", true);
            MFAAPIController.authenticate(mfaTransId, requestObject, authResponseObject, true);
         } else {
            try {
               ((HttpSession)requestObject.get("SESSION")).invalidate();
            } catch (Exception var7) {
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "RadiusMFAServlet :: handleMFABackupVerification : Exception - ", (Throwable)var8);
      }

      return authResponseObject;
   }
}
