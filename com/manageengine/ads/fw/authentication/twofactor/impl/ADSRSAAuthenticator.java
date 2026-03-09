package com.manageengine.ads.fw.authentication.twofactor.impl;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.authentication.twofactor.impl.rsa.RSAAPIConnector;
import com.manageengine.ads.fw.authentication.twofactor.impl.rsa.RSAConnector;
import com.manageengine.ads.fw.authentication.twofactor.impl.rsa.RSASDKConnector;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Properties;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSRSAAuthenticator extends ADSTwoFactorAuthenticator {
   public boolean authenticate() throws LoginException {
      logger.log(Level.INFO, "ADS RSA Authenticator authenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName});

      try {
         HttpSession session = this.request.getSession();
         boolean isTFASuccess = session.getAttribute("TFA_SUCCESS") != null ? (Boolean)session.getAttribute("TFA_SUCCESS") : false;
         if (isTFASuccess) {
            session.removeAttribute("TFA_SUCCESS");
            session.removeAttribute("TFA_RSA_AUTHENTICATOR");
            return true;
         } else {
            throw new LoginException("ads.login.twofactor.invalid_secret_key");
         }
      } catch (Exception var3) {
         throw new LoginException(var3.getMessage());
      }
   }

   public static void test(JSONObject rsaConfigData, String integType) throws Exception {
      RSAConnector rsaConnector = null;
      if (integType.equals("SDK")) {
         rsaConnector = new RSASDKConnector();
      } else {
         rsaConnector = new RSAAPIConnector();
      }

      rsaConnector.test(rsaConfigData);
   }

   private RSAConnector getRSAConnector(JSONObject rsaStatus, String loginName, String domainName) throws Exception {
      JSONObject tfaProviderProps = new JSONObject(rsaStatus.toString());
      String rsaUserPattern = tfaProviderProps.has("USERNAME_PATTERN") ? tfaProviderProps.getString("USERNAME_PATTERN") : "";
      String integType;
      if (tfaProviderProps.has("INTEG_TYPE")) {
         integType = tfaProviderProps.getString("INTEG_TYPE");
      } else {
         Criteria c = new Criteria(new Column("ADSTFAModeParams", "PARAM_NAME"), "INTEGRATION_TYPE", 0);
         Row paramRow = DBUtil.getFirstRow("ADSTFAModeParams", c);
         Criteria userPatternCriteria = new Criteria(new Column("ADSTFAModeParams", "PARAM_NAME"), "RSA_USER_NAME", 0);
         Row userPatternRow = DBUtil.getFirstRow("ADSTFAModeParams", userPatternCriteria);
         if (userPatternRow != null) {
            rsaUserPattern = (String)userPatternRow.get("PARAM_VALUE");
            rsaStatus.put("USERNAME_PATTERN", rsaUserPattern);
         }

         if (paramRow != null) {
            integType = (String)paramRow.get("PARAM_VALUE");
         } else {
            integType = "SDK";
         }

         rsaStatus.put("INTEG_TYPE", integType);
      }

      String rsaUserName = rsaUserPattern.isEmpty() ? loginName : ADSTwoFactorHandler.getUserNameFromPattern(loginName, domainName, rsaUserPattern);
      return (RSAConnector)("SDK".equals(integType) ? new RSASDKConnector(rsaStatus, rsaUserName) : new RSAAPIConnector(rsaStatus, rsaUserName));
   }

   private boolean rsaAuthenticate(HttpServletRequest request, HttpServletResponse response, JSONObject modeDetails) throws Exception {
      HttpSession session = request.getSession();
      String loginName = null;
      String domainName = null;
      if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
         Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
         Properties prop = CommonUtil.getUserDetails(loginId);
         loginName = prop.getProperty("NAME");
         domainName = prop.getProperty("DOMAINNAME");
      } else {
         loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
         domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
      }

      Boolean closeSession = false;
      RSAConnector rsaConnector = null;

      try {
         RSAConnector.RSAAuthnStatus status = RSAConnector.RSAAuthnStatus.ACCESS_DENIED;
         JSONObject rsaStatus = session.getAttribute("TFA_RSA_AUTHENTICATOR") != null
            ? (JSONObject)session.getAttribute("TFA_RSA_AUTHENTICATOR")
            : new JSONObject();
         if (modeDetails.has("RESET") && modeDetails.getBoolean("RESET")) {
            rsaStatus = new JSONObject();
         }

         rsaStatus.put("PASS_CODE_POLICY", new JSONObject());
         session.setAttribute("TFA_RSA_AUTHENTICATOR", rsaStatus);
         JSONObject tfaProviderProps = new JSONObject(rsaStatus.toString());
         String passCode = modeDetails.optString("PASS_CODE");
         if (passCode.isEmpty()) {
            throw new LoginException("ads.admin.logon_settings.tfa_settings.rsa_authenticator.api.invalid_input");
         } else {
            rsaConnector = this.getRSAConnector(rsaStatus, loginName, domainName);
            if (tfaProviderProps.has("STATUS")) {
               status = (RSAConnector.RSAAuthnStatus)tfaProviderProps.getEnum(RSAConnector.RSAAuthnStatus.class, "STATUS");
            }

            if (RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED.equals(status)) {
               status = rsaConnector.setPin(passCode);
               closeSession = true;
               tfaProviderProps.put("STATUS", status);
               if (!RSAConnector.RSAAuthnStatus.PIN_ACCEPTED.equals(status)) {
                  rsaStatus.put("ERROR_STATUS", false);
                  throw new LoginException("ads_login_twofactor_rsa_new_pin_not_accepted");
               } else if (request.getParameter("onDemandAccess") != null) {
                  rsaStatus.put("ERROR_STATUS", true);
                  throw new LoginException("ads_login_twofactor_rsa_new_oda_pin_accepted");
               } else {
                  rsaStatus.put("ERROR_STATUS", true);
                  throw new LoginException("ads_login_twofactor_rsa_new_pin_accepted");
               }
            } else {
               if (RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED.equals(status)) {
                  status = rsaConnector.verifyNextPasscode(passCode);
                  tfaProviderProps.put("STATUS", status);
                  closeSession = true;
               } else {
                  status = rsaConnector.verifyPasscode(passCode);
               }

               if (RSAConnector.RSAAuthnStatus.ACCESS_OK.equals(status)) {
                  if (request.getParameter("onDemandAccess") == null) {
                     closeSession = true;
                     session.setAttribute("TFA_SUCCESS", true);
                     session.removeAttribute("TFA_RSA_AUTHENTICATOR");
                     return true;
                  }

                  tfaProviderProps.put("STATUS", RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED);
               } else if (RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED.equals(status)) {
                  rsaConnector.handlePinChange(session, rsaStatus);
               } else if (RSAConnector.RSAAuthnStatus.ACCESS_DENIED.equals(status) || RSAConnector.RSAAuthnStatus.NEXT_CODE_BAD.equals(status)) {
                  closeSession = true;
                  rsaStatus.put("ERROR_STATUS", false);
                  throw new LoginException("ads_login_twofactor_rsa_invalid_passcode");
               }

               if (RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED.equals(status)) {
                  JSONObject rsaPinData = new JSONObject();
                  rsaStatus.put("ERROR_STATUS", true);
                  rsaStatus.put("PASS_CODE_POLICY", rsaPinData);
                  rsaStatus.put("STATUS", RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED);
                  session.setAttribute("TFA_RSA_AUTHENTICATOR", rsaStatus);
                  throw new LoginException("ads_login_twofactor_rsa_next_code_required");
               } else {
                  throw new LoginException("FAILED");
               }
            }
         }
      } finally {
         if (closeSession) {
            try {
               rsaConnector.clearAuthnSession();
            } catch (Exception var20) {
               logger.log(Level.INFO, "", (Throwable)var20);
            }
         }
      }
   }

   @Override
   public JSONObject validate(HttpServletRequest request, HttpServletResponse response, JSONObject modeDetails) throws Exception {
      JSONObject details = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         String loginName = null;
         String domainName = null;
         String statusMessage = null;
         boolean isSelfEnrollment = false;
         Boolean isAdmin = Boolean.FALSE;
         HttpSession session = request.getSession();
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") != null) {
            Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            isSelfEnrollment = true;
         } else {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
         }

         if (request.getSession().getAttribute("isAdmin") != null && (Boolean)request.getSession().getAttribute("isAdmin")) {
            isAdmin = Boolean.TRUE;
         }

         if (isSkipped(loginName, domainName, modeDetails, isAdmin)) {
            session.setAttribute("TFA_SUCCESS", true);
            details.put("IS_VALID", Boolean.TRUE);
            return details;
         }

         Boolean trustedBrowser = modeDetails.getBoolean("TRUSTED_BROWSER");
         boolean isValidCode = this.rsaAuthenticate(request, response, modeDetails);
         details.put("IS_VALID", isValidCode);
         if (isValidCode) {
            statusMessage = "ads.login.twofactor.success";
            if (isSelfEnrollment) {
               ADSTwoFactorHandler.deleteAllTrustedBrowsers(loginName, domainName);
            }

            session.setAttribute("TFA_SUCCESS", true);
            ADSTwoFactorHandler.enrollUserDetails(loginName, domainName, "TFA_RSA_AUTHENTICATOR", true, new String());
            if (trustedBrowser) {
               ADSTwoFactorAuthenticatorUtil.addCookie(request, response, loginName, domainName, "TFA_RSA_AUTHENTICATOR");
            }
         } else {
            statusMessage = "ads.login.twofactor.invalid_secret_key";
            details.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.invalid_secret_key"));
         }

         updateTwoFactorAudit(request, loginName, domainName, "TFA_RSA_AUTHENTICATOR", isValidCode, statusMessage);
      } catch (LoginException var14) {
         if (request.getSession().getAttribute("TFA_RSA_AUTHENTICATOR") != null) {
            details = (JSONObject)request.getSession().getAttribute("TFA_RSA_AUTHENTICATOR");
         }

         logger.log(Level.INFO, "", var14.getMessage());
         details.put("ERROR_MESSAGE", var14.getMessage());
      } catch (Exception var15) {
         details.put("ERROR_MESSAGE", "ads_login_twofactor_rsa_error_unexpected");
         logger.log(Level.INFO, "", (Throwable)var15);
      }

      return details;
   }
}
