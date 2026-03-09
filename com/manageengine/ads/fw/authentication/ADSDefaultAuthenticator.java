package com.manageengine.ads.fw.authentication;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.captcha.CaptchaUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.Properties;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;
import org.json.JSONObject;

public class ADSDefaultAuthenticator extends ADSAuthenticator {
   public boolean authenticate() throws LoginException {
      boolean result = false;

      try {
         JSONObject loginDetails = StrUtil.parseUserCredential(this.domainName, this.loginName);
         this.domainName = loginDetails.optString("domainName", ADSAuthenticator.ADS_AUTHENTICATION);
         this.loginName = loginDetails.optString("loginName").toLowerCase();
      } catch (Exception var3) {
         logger.log(Level.INFO, " Exception while parsing user credential :: ", (Throwable)var3);
      }

      this.captchaAuthenticate();
      if (this.domainName.equals(ADSAuthenticator.ADS_AUTHENTICATION)) {
         result = this.productAuthenticate();
      } else {
         result = this.activeDirectoryAuthenticate();
      }

      return result;
   }

   protected void captchaAuthenticate() throws LoginException {
      CaptchaUtil.verifyCaptchaOnLogin(this.loginName, this.domainName, this.request);
      if (ADSAuthenticatorUtil.isUserBlocked(this.loginName, this.domainName)) {
         throw new LoginException("ads.login.common.error.user_blocked");
      }
   }

   protected boolean productAuthenticate() throws LoginException {
      boolean result = false;
      logger.log(Level.INFO, "ADSAuthenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName});

      try {
         this.accountDO = AuthDBUtil.getAccountDO(this.loginName, this.serviceName, this.domainName);
         ADSAuthenticatorUtil.isValidAccount(this.accountDO);
         Row pwdRow = this.accountDO.getFirstRow("AaaPassword");
         String pwdFrmDB = (String)pwdRow.get("PASSWORD");
         String salt = (String)pwdRow.get("SALT");
         String algorithm = (String)pwdRow.get("ALGORITHM");
         String encPwd = AuthUtil.getEncryptedPassword(this.password, salt, algorithm);
         result = pwdFrmDB.equals(encPwd);
         String loginStatus = result ? "success" : "failure";
         ADSAuthenticatorUtil.updateLoginStatus(this.loginName, this.domainName, this.request, loginStatus);
         if (!result) {
            throw new LoginException("ads.login.common.error.invalid_login");
         }
      } catch (DataAccessException var8) {
         logger.log(Level.INFO, " Excpetion :: ", (Throwable)var8);
      }

      return result;
   }

   protected boolean activeDirectoryAuthenticate() throws LoginException {
      boolean result = false;

      try {
         String authenticationStatus = null;
         logger.log(Level.INFO, "Domain Authenticate invoked with loginName {0}, domainName {1}", new Object[]{this.loginName, this.domainName});

         try {
            Properties statusProp = ADSNativeHandler.DomainUserADAuth(null, this.domainName, this.loginName, this.password, null);
            authenticationStatus = statusProp.getProperty("Status");
            authenticationStatus = authenticationStatus == null ? "ads.login.common.error.invalid_login" : authenticationStatus;
         } catch (Exception var4) {
            authenticationStatus = "ads.login.common.error.invalid_login";
         }

         if (authenticationStatus.equals("ads.login.common.error.invalid_login") || authenticationStatus.equalsIgnoreCase("success")) {
            ADSAuthenticatorUtil.updateLoginStatus(this.loginName, this.domainName, this.request, authenticationStatus);
         }

         if (authenticationStatus.equalsIgnoreCase("success")) {
            return true;
         } else {
            throw new LoginException(authenticationStatus);
         }
      } catch (LoginException var5) {
         throw var5;
      } catch (Exception var6) {
         throw new LoginException("ads.login.common.error.invalid_login");
      }
   }
}
