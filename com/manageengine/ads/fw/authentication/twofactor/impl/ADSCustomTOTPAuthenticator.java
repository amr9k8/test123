package com.manageengine.ads.fw.authentication.twofactor.impl;

import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorTOTPUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Calendar;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSCustomTOTPAuthenticator extends ADSTwoFactorAuthenticator {
   private static final int DEFAULT_VARIANCE = 5;

   public boolean authenticate() throws LoginException {
      logger.log(
         Level.FINE, "ADS Custom TOTP Authenticator authenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName}
      );

      try {
         HttpSession session = this.request.getSession();
         boolean isTFASuccess = session.getAttribute("TFA_SUCCESS") != null ? (Boolean)session.getAttribute("TFA_SUCCESS") : false;
         if (isTFASuccess) {
            session.removeAttribute("TFA_SUCCESS");
            return true;
         } else {
            String tfaFailureMsg = session.getAttribute("TFA_FAILURE_MSG") != null
               ? (String)session.getAttribute("TFA_FAILURE_MSG")
               : "ads.login.twofactor.invalid_secret_key";
            throw new LoginException(tfaFailureMsg);
         }
      } catch (Exception var4) {
         throw new LoginException(var4.getMessage());
      }
   }

   @Override
   public JSONObject getEnrollmentDetails(HttpServletRequest request) {
      JSONObject details = new JSONObject();

      try {
         HttpSession session = request.getSession();
         boolean isSelfEnrollment = false;
         String loginName = null;
         String domainName = null;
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

         boolean isEnrollmentNeeded = ADSTwoFactorAuthenticator.isEnrollmentNeeded(loginName, domainName, isSelfEnrollment);
         if (isEnrollmentNeeded) {
            details = getNewKey(loginName, domainName);
         }

         JSONObject modeParams = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_CUSTOM_TOTP_AUTHENTICATOR");
         String accNameFormat = modeParams.optString("ACC_NAME_FORMAT", null);
         String accountName = ADSTwoFactorHandler.getUserNameFromPattern(loginName, domainName, accNameFormat);
         details.put("AUTHENTICATOR_NAME", modeParams.optString("AUTHENTICATOR_NAME", null));
         details.put("ACC_NAME_FORMAT", accountName.trim().replace(" ", ""));
         details.put("PASSCODE_HASH_ALGORITHM", modeParams.optString("PASSCODE_HASH_ALGORITHM", null));
         details.put("PASSCODE_LENGTH", modeParams.getInt("PASSCODE_LENGTH"));
         details.put("PASSCODE_EXP_TIME", modeParams.getInt("PASSCODE_EXP_TIME"));
         details.put("IS_SELF_ENROLLMENT", isSelfEnrollment);
      } catch (Exception var11) {
         logger.log(Level.INFO, "Error while getting Enrollment details", (Throwable)var11);
      }

      return details;
   }

   public static JSONObject getNewKey(String loginName, String domainName) {
      JSONObject jObject = new JSONObject();

      try {
         JSONObject modeParams = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_CUSTOM_TOTP_AUTHENTICATOR");
         String algorithm = modeParams.optString("PASSCODE_HASH_ALGORITHM", null);
         int digits = modeParams.getInt("PASSCODE_LENGTH");
         int timeout = modeParams.getInt("PASSCODE_EXP_TIME");
         String accNameFormat = modeParams.optString("ACC_NAME_FORMAT", null);
         String accountName = ADSTwoFactorTOTPUtil.getTOTPAccountName(loginName, domainName, accNameFormat);
         jObject = ADSTwoFactorTOTPUtil.getNewKey(digits, timeout, algorithm, accountName);
         String secret = jObject.optString("AUTH_SECRET_KEY", null);
         putKey(loginName, domainName, secret, new String(), "TFA_CUSTOM_TOTP_AUTHENTICATOR");
      } catch (Exception var10) {
         logger.log(Level.INFO, "Error while getting new secret key", (Throwable)var10);
      }

      return jObject;
   }

   @Override
   public JSONObject validate(HttpServletRequest request, HttpServletResponse response, JSONObject modeDetails) throws Exception {
      JSONObject json = new JSONObject();
      Boolean isValidCode = Boolean.FALSE;
      Boolean isAdmin = Boolean.FALSE;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         HttpSession session = request.getSession();
         String loginName = null;
         String domainName = null;
         String statusMessage = null;
         boolean isSelfEnrollment = false;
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

         JSONObject userdetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
         boolean isEnrollmentNeeded = ADSTwoFactorAuthenticator.isEnrollmentNeeded(loginName, domainName, isSelfEnrollment);
         if (!isEnrollmentNeeded && !userdetails.optString("PAMMODULE_NAME").equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")) {
            throw new Exception("Invalid Authenticator");
         }

         if (request.getSession().getAttribute("isAdmin") != null && (Boolean)request.getSession().getAttribute("isAdmin")) {
            isAdmin = Boolean.TRUE;
         }

         if (isSkipped(loginName, domainName, modeDetails, isAdmin)) {
            session.setAttribute("TFA_SUCCESS", true);
            json.put("IS_VALID", Boolean.TRUE);
            return json;
         }

         String confirmCode = modeDetails.optString("SECRET_KEY", null);
         Boolean trustedBrowser = modeDetails.getBoolean("TRUSTED_BROWSER");
         String secretKey = null;
         if (isEnrollmentNeeded) {
            JSONObject secretjson = getKey(loginName, domainName);
            if (secretjson != null && secretjson.has("KEY")) {
               secretKey = (String)secretjson.get("KEY");
            }
         }

         if (secretKey == null || secretKey.equals("")) {
            JSONObject details = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
            if (details.has("ATTRIBUTE_VALUE")) {
               secretKey = details.optString("ATTRIBUTE_VALUE", null);
            }
         }

         Long code = new Long(confirmCode);
         if (secretKey != null) {
            Calendar cal = Calendar.getInstance();
            cal.setTimeZone(TimeZone.getTimeZone(TimeUtil.getConfiguredTimeZone()));
            long time = cal.getTimeInMillis();
            JSONObject modeParams = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_CUSTOM_TOTP_AUTHENTICATOR");
            long modeId = ADSTwoFactorHandler.getTwoFactorAuthModeID("TFA_CUSTOM_TOTP_AUTHENTICATOR");
            JSONObject checkTOTPValidity = checkTOTPValidity(secretKey, code, time, modeParams);
            isValidCode = checkTOTPValidity.optBoolean("STATUS");
            if (isValidCode) {
               if (!ADSTwoFactorTOTPUtil.isTOTPUsed(
                  code.toString(), modeParams.optInt("TOTP_TIME_VARIANCE", 5), time, modeParams.optInt("PASSCODE_EXP_TIME", 30), modeId, loginName, domainName
               )) {
                  statusMessage = "ads.login.twofactor.success";
                  if (isSelfEnrollment) {
                     ADSTwoFactorHandler.deleteAllTrustedBrowsers(loginName, domainName);
                     ADSTwoFactorTOTPUtil.clearUsedTOTPBuffer(loginName, domainName);
                  }

                  session.setAttribute("TFA_SUCCESS", true);
                  if (isEnrollmentNeeded) {
                     ADSTwoFactorHandler.enrollUserDetails(loginName, domainName, "TFA_CUSTOM_TOTP_AUTHENTICATOR", true, secretKey);
                  }

                  if (trustedBrowser) {
                     ADSTwoFactorAuthenticatorUtil.addCookie(request, response, loginName, domainName, "TFA_CUSTOM_TOTP_AUTHENTICATOR");
                  }

                  ADSTwoFactorTOTPUtil.addUsedTOTPToBuffer(loginName, domainName, modeId, checkTOTPValidity.optLong("VERIFIED_TIMESTAMP"), code.toString());
               } else {
                  isValidCode = false;
                  session.setAttribute("TFA_FAILURE_MSG", "ads.login.twofactor.alert_used_totp");
                  statusMessage = "ads.login.twofactor.alert_used_totp";
                  json.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.alert_used_totp"));
               }
            } else {
               statusMessage = "ads.login.twofactor.invalid_secret_key";
               json.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.invalid_secret_key"));
            }

            ADSTwoFactorTOTPUtil.clearUsedTOTPBuffer();
            updateTwoFactorAudit(request, loginName, domainName, "TFA_CUSTOM_TOTP_AUTHENTICATOR", isValidCode, statusMessage);
         }
      } catch (NumberFormatException var26) {
         json.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.invalid_secret_key"));
      } catch (Exception var27) {
         logger.log(Level.INFO, "Error while validate the secret code", (Throwable)var27);
         json.put("ERROR_MESSAGE", var27.getMessage());
      }

      json.put("IS_VALID", isValidCode);
      return json;
   }

   public static JSONObject checkTOTPValidity(String secretKey, long code, long time, JSONObject modeparam) throws Exception {
      String algorithm = modeparam.optString("PASSCODE_HASH_ALGORITHM", null);
      int digits = modeparam.getInt("PASSCODE_LENGTH");
      int timeout = modeparam.getInt("PASSCODE_EXP_TIME");
      int variance = modeparam.optInt("TOTP_TIME_VARIANCE", 5);
      return ADSTwoFactorTOTPUtil.checkTOTPValidity(secretKey, code, time, digits, timeout, algorithm, variance);
   }
}
