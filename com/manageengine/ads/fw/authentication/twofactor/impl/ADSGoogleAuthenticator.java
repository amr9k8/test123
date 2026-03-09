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

public class ADSGoogleAuthenticator extends ADSTwoFactorAuthenticator {
   private static final int DEFAULT_VARIANCE = 5;

   public boolean authenticate() throws LoginException {
      logger.log(Level.FINE, "ADS Google Authenticator authenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName});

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

         details.put("IS_SELF_ENROLLMENT", isSelfEnrollment);
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return details;
   }

   public static JSONObject getNewKey(String loginName, String domainName) {
      JSONObject jObject = new JSONObject();

      try {
         String accountName = ADSTwoFactorTOTPUtil.getTOTPAccountName(loginName, domainName);
         jObject = ADSTwoFactorTOTPUtil.getNewKey(accountName);
         String secret = jObject.optString("AUTH_SECRET_KEY", null);
         putKey(loginName, domainName, secret, new String(), "TFA_GOOGLE_AUTHENTICATOR");
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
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
         if (!isEnrollmentNeeded && !userdetails.optString("PAMMODULE_NAME").equalsIgnoreCase("TFA_GOOGLE_AUTHENTICATOR")) {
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
            JSONObject modeParams = ADSTwoFactorHandler.getTwoFactorAuthProperties("TFA_GOOGLE_AUTHENTICATOR");
            long modeId = ADSTwoFactorHandler.getTwoFactorAuthModeID("TFA_GOOGLE_AUTHENTICATOR");
            JSONObject checkTOTPValidity = ADSTwoFactorTOTPUtil.checkTOTPValidity(secretKey, code, time, modeParams.optInt("TOTP_TIME_VARIANCE", 5));
            isValidCode = checkTOTPValidity.optBoolean("STATUS");
            if (isValidCode) {
               if (!ADSTwoFactorTOTPUtil.isTOTPUsed(code.toString(), modeParams.optInt("TOTP_TIME_VARIANCE", 5), time, 30, modeId, loginName, domainName)) {
                  statusMessage = "ads.login.twofactor.success";
                  if (isSelfEnrollment) {
                     ADSTwoFactorHandler.deleteAllTrustedBrowsers(loginName, domainName);
                     ADSTwoFactorTOTPUtil.clearUsedTOTPBuffer(loginName, domainName);
                  }

                  session.setAttribute("TFA_SUCCESS", true);
                  if (isEnrollmentNeeded) {
                     ADSTwoFactorHandler.enrollUserDetails(loginName, domainName, "TFA_GOOGLE_AUTHENTICATOR", true, secretKey);
                  }

                  if (trustedBrowser) {
                     ADSTwoFactorAuthenticatorUtil.addCookie(request, response, loginName, domainName, "TFA_GOOGLE_AUTHENTICATOR");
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
            updateTwoFactorAudit(request, loginName, domainName, "TFA_GOOGLE_AUTHENTICATOR", isValidCode, statusMessage);
         }
      } catch (NumberFormatException var26) {
         json.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.invalid_secret_key"));
      } catch (Exception var27) {
         logger.log(Level.INFO, "", (Throwable)var27);
         json.put("ERROR_MESSAGE", var27.getMessage());
      }

      json.put("IS_VALID", isValidCode);
      return json;
   }
}
