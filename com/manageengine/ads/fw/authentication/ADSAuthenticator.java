package com.manageengine.ads.fw.authentication;

import com.adventnet.authentication.UserPrincipal;
import com.adventnet.authentication.callback.DomainCallback;
import com.adventnet.authentication.callback.ServiceCallback;
import com.adventnet.authentication.callback.ServletCallback;
import com.adventnet.authentication.lm.Authenticator;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.onpremise.passwordpolicy.PasswordPolicyHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.NameCallback;
import javax.security.auth.callback.PasswordCallback;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public abstract class ADSAuthenticator extends Authenticator {
   private static Logger out = Logger.getLogger("ADSLogger");
   public static final String ADS_AUTHENTICATION = CommonUtil.getApplicationDomainName();
   public static final String DEFAULT_SERVICE_NAME = "System";
   public HttpSession session = null;
   public static String className = null;
   public static String authRule = null;

   public void initialize(Subject subject, CallbackHandler callbackHandler, Map sharedState, Map options) {
      this.subject = subject;
      this.callbackHandler = callbackHandler;
      logger.log(
         Level.FINEST,
         "intialized with subject : {0}, cbh : {1}, sharedState : {2} & options : {3}",
         new Object[]{subject, callbackHandler, sharedState, options}
      );
   }

   public boolean login() throws LoginException {
      try {
         if (this.callbackHandler == null) {
            throw new LoginException("No callbackHandler specified");
         } else {
            Callback[] callbacks = new Callback[]{
               new NameCallback("Login name : ", "loginname"),
               new PasswordCallback("Password : ", false),
               new ServiceCallback(),
               new ServletCallback(),
               new DomainCallback()
            };

            try {
               this.callbackHandler.handle(callbacks);
               this.loginName = ((NameCallback)callbacks[0]).getName();
               this.password = new String(((PasswordCallback)callbacks[1]).getPassword());
               this.serviceName = ((ServiceCallback)callbacks[2]).getServiceName();
               this.request = ((ServletCallback)callbacks[3]).getHttpServletRequest();
               this.domainName = ((DomainCallback)callbacks[4]).getDomainName();
               logger.log(Level.FINE, "domainName :: [{0}]", this.domainName);
               this.serverHostName = this.request == null ? AuthUtil.getLocalHostName() : this.request.getServerName();
               this.hostName = this.request == null ? this.serverHostName : this.request.getRemoteHost();
               logger.log(Level.FINEST, "loginName obtained via callbacks are : {0}", this.loginName);
            } catch (Exception var27) {
               logger.log(Level.SEVERE, "Error occured while handling callbacks: ", (Throwable)var27);
               throw new LoginException("Error occured while handling callbacks");
            }

            this.session = this.request.getSession();
            if (this.session.getAttribute("MULTI_FACTOR_LOGIN_NAME") != null || this.session.getAttribute("MULTI_FACTOR_DOMAIN_NAME") != null) {
               String authLoginName = (String)this.session.getAttribute("MULTI_FACTOR_LOGIN_NAME");
               String authDomainName = (String)this.session.getAttribute("MULTI_FACTOR_DOMAIN_NAME");
               if (!this.loginName.equalsIgnoreCase(authLoginName) || !this.domainName.equalsIgnoreCase(authDomainName)) {
                  this.loginName = authLoginName;
                  this.domainName = authDomainName;
                  this.session.invalidate();
                  throw new LoginException("ads.login.session_attrib_differs_exception");
               }
            }

            Boolean isCustomSSOCompleted = (Boolean)(
               this.session.getAttribute("CUSTOM_SSO_AUTH_COMPLETED") == null ? false : this.session.getAttribute("CUSTOM_SSO_AUTH_COMPLETED")
            );
            Boolean isSAMLLoginCompleted = this.session.getAttribute("IS_LOGIN_VIA_SAML") == null
               ? false
               : Boolean.parseBoolean((String)this.session.getAttribute("IS_LOGIN_VIA_SAML"));
            if (this.domainName != null && !ADS_AUTHENTICATION.equals(this.domainName) && !isSAMLLoginCompleted && !isCustomSSOCompleted) {
               boolean forceSAMLLogin = SAMLIDPAuthHandler.isSAMLEnabled() && SAMLIDPAuthHandler.isForceSAMLLogin();
               if (forceSAMLLogin) {
                  throw new LoginException("ads.login.common.error.domain_login_restricted");
               }
            }

            authRule = this.request.getParameter("AUTHRULE_NAME");
            Class classToInvoke = Class.forName(className);
            ADSAuthInterface authInterface = (ADSAuthInterface)classToInvoke.newInstance();
            TreeMap<Long, JSONObject> multiFactorAuth = null;
            if (this.session.getAttribute("MULTI_FACTOR_AUTH") == null) {
               multiFactorAuth = ADSAuthenticatorUtil.getMultiFactorConfig();
               this.session.setAttribute("MULTI_FACTOR_AUTH", multiFactorAuth);
            } else {
               multiFactorAuth = (TreeMap<Long, JSONObject>)this.session.getAttribute("MULTI_FACTOR_AUTH");
            }

            Long currentAuthFactor = ADSAuthenticatorUtil.getCurrentAuthFactor(multiFactorAuth);
            ForcePasswordResetUtil.refreshDataSet();
            ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
            boolean multiFactorAuthCompleted = ADSTwoFactorHandler.isTwoFactorAuthEnabled() ? currentAuthFactor == null : true;
            boolean isApplicationDomainUser = ADS_AUTHENTICATION.equals(this.domainName);
            boolean isForceLoginChangePasswordEnabled = ForcePasswordResetHandler.forceUsersToChangePassword();
            boolean changePasswordSuccess = this.session.getAttribute("CHANGE_PASSWORD_SUCCESS") != null
               ? (Boolean)this.session.getAttribute("CHANGE_PASSWORD_SUCCESS")
               : false;
            boolean forceLoginChangePassword = this.session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD") != null
               ? (Boolean)this.session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD")
               : false;
            if (!isApplicationDomainUser
               || !isForceLoginChangePasswordEnabled
               || !multiFactorAuthCompleted
               || !changePasswordSuccess && !forceLoginChangePassword) {
               List<ADSAuthDO> authDOs = (List<ADSAuthDO>)multiFactorAuth.get(currentAuthFactor).get("AUTHDO_LIST");
               if (!ADSAuthenticatorUtil.isValidAuthRule(authDOs, authRule)) {
                  throw new LoginException("ads.login.page.invalid_auth_rule");
               }

               if (adsobject.getProductDataProviderImpl().isAccessRestricted(this.loginName, this.domainName)) {
                  throw new LoginException("ads.login.page.complete_admin_security_actions");
               }

               boolean authResult = this.authenticate();
               this.domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(this.domainName);
               if (!authResult) {
                  return false;
               }

               if (this.session.getAttribute("IS_VALID_USER") == null || !(Boolean)this.session.getAttribute("IS_VALID_USER")) {
                  boolean isValidUser = authInterface.isValidUser(this.loginName, this.domainName);
                  if (!isValidUser) {
                     throw new LoginException("ads.login.invalid_user_exception");
                  }

                  this.session.setAttribute("IS_VALID_USER", true);
               }

               if (!ADS_AUTHENTICATION.equals(this.domainName) || ADSTwoFactorHandler.isForceTFAEnabled()) {
                  ADSAuthenticatorUtil.setCurrentAuthFactorStatus(multiFactorAuth, currentAuthFactor, Boolean.TRUE);
                  Long nextFactorId = ADSAuthenticatorUtil.getNextFactorAuth(multiFactorAuth, currentAuthFactor, this.loginName, this.domainName);
                  Boolean isCustomTwoFactorAuthenticated = this.session.getAttribute("CUSTOM_SSO_TWO_FACTOR_AUTHENTICATED") != null
                     ? (Boolean)this.session.getAttribute("CUSTOM_SSO_TWO_FACTOR_AUTHENTICATED")
                     : false;
                  Boolean skipTwoFactorAuthentication = this.session.getAttribute("SKIP_TWO_FACTOR_AUTHENTICATION") != null
                     ? (Boolean)this.session.getAttribute("SKIP_TWO_FACTOR_AUTHENTICATION")
                     : false;
                  if ((isCustomTwoFactorAuthenticated || skipTwoFactorAuthentication) && ADSAuthenticatorUtil.SECOND_FACTOR_AUTH.equals(nextFactorId)) {
                     ADSAuthenticatorUtil.setCurrentAuthFactorStatus(multiFactorAuth, nextFactorId, Boolean.TRUE);
                     nextFactorId = ADSAuthenticatorUtil.getNextFactorAuth(multiFactorAuth, currentAuthFactor, this.loginName, this.domainName);
                  }

                  this.session.setAttribute("MULTI_FACTOR_AUTH", multiFactorAuth);
                  this.session.setAttribute("MULTI_FACTOR_LOGIN_NAME", this.loginName);
                  this.session.setAttribute("MULTI_FACTOR_DOMAIN_NAME", this.domainName);
                  this.session.setAttribute("TFA_LOGIN_NAME", this.loginName);
                  this.session.setAttribute("TFA_DOMAIN_NAME", this.domainName);
                  ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
                  if (dataProvider.isAdminUser(this.loginName, this.domainName) && dataProvider.isApplicationDomain(this.domainName)) {
                     this.session.setAttribute("isAdmin", true);
                  }

                  if (nextFactorId != null) {
                     throw new LoginException("FACTOR_AUTH~" + nextFactorId);
                  }
               }

               if (!CommonUtil.isDemo() && isApplicationDomainUser) {
                  boolean isForceLoginChangePwd = false;
                  if (isForceLoginChangePasswordEnabled) {
                     JSONObject userObject = JSONUtil.getJSONObject(adsobject.getProductDataProviderImpl().getAllDefaultAccounts(), "USER_NAME", this.loginName);
                     if (userObject != null
                        && userObject.optBoolean("FORCE_LOGIN_CHANGE_PASSWORD_ENABLED")
                        && !ForcePasswordResetHandler.isDefaultPasswordChanged(userObject)) {
                        isForceLoginChangePwd = true;
                     }
                  }

                  if (FeatureUtil.isFeatureEnabled("PASSWORD_POLICY")) {
                     try {
                        PasswordPolicyHandler.validatePassword(this.loginName, this.domainName, this.serviceName);
                     } catch (LoginException var26) {
                        logger.log(Level.SEVERE, "Login Exception due to: ", (Throwable)var26);
                        isForceLoginChangePwd = true;
                     }
                  }

                  if (isForceLoginChangePwd) {
                     this.session.setAttribute("FORCE_LOGIN_CHANGE_PASSWORD", true);
                     this.session.setAttribute("FORCE_CHANGE_LOGIN_NAME", this.loginName);
                     this.session.setAttribute("FORCE_CHANGE_DOMAIN_NAME", this.domainName);
                     throw new LoginException("FORCE_LOGIN_CHANGE_PASSWORD");
                  }
               }
            } else if (changePasswordSuccess) {
               if (!authRule.equals(ForcePasswordResetUtil.getResetPasswordParamValue("AUTHRULENAME"))) {
                  throw new LoginException("ads.login.page.invalid_auth_rule");
               }

               this.session.setAttribute("EXCLUDE_CAPTCHA", "true");
               boolean authResultx = this.authenticate();
               this.domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(this.domainName);
               if (!authResultx) {
                  return false;
               }

               this.session.removeAttribute("FORCE_CHANGE_LOGIN_NAME");
               this.session.removeAttribute("FORCE_CHANGE_DOMAIN_NAME");
               this.session.removeAttribute("CHANGE_PASSWORD_SUCCESS");
               PasswordPolicyHandler.setActivePasswordStatus(this.loginName, this.serviceName, this.domainName);
            } else if (forceLoginChangePassword) {
               throw new LoginException("FORCE_LOGIN_CHANGE_PASSWORD");
            }

            this.accountDO = authInterface.createUserPrincipal(this.request, this.loginName, this.serviceName, this.domainName);
            this.principal = new UserPrincipal(this.loginName);
            Row loginRow = this.accountDO.getRow("AaaLogin");
            Long loginId = (Long)loginRow.get("LOGIN_ID");
            this.session.setAttribute("ADS_SESSION_LOGIN_ID", loginId);
            this.removeTFASessionAttributes(this.session);
            return true;
         }
      } catch (LoginException var28) {
         throw var28;
      } catch (Exception var29) {
         out.log(Level.INFO, "", (Throwable)var29);
         return true;
      } finally {
         this.request.setAttribute("LOGIN_NAME", this.loginName);
         this.request.setAttribute("DOMAIN_NAME", this.domainName);
      }
   }

   private void removeTFASessionAttributes(HttpSession session) {
      session.removeAttribute("MULTI_FACTOR_AUTH");
      session.removeAttribute("MULTI_FACTOR_LOGIN_NAME");
      session.removeAttribute("MULTI_FACTOR_DOMAIN_NAME");
      session.removeAttribute("TFA_LOGIN_NAME");
      session.removeAttribute("TFA_DOMAIN_NAME");
   }

   static {
      className = CommonUtil.getProductParamValue("MULTI_FACTOR_AUTH_IMPL_CLASS");
   }
}
