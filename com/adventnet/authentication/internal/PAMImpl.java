package com.adventnet.authentication.internal;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.PAM;
import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.callback.LoginCallbackHandler;
import com.adventnet.authentication.callback.LogoutCallbackHandler;
import com.adventnet.authentication.twofactor.TwoFactorAuth;
import com.adventnet.authentication.util.AuthUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.security.auth.login.AccountExpiredException;
import javax.security.auth.login.CredentialExpiredException;
import javax.security.auth.login.FailedLoginException;
import javax.security.auth.login.LoginContext;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;

public class PAMImpl extends PAM {
   private static Logger logger = Logger.getLogger(PAMImpl.class.getName());

   @Override
   public Subject validate(String loginName, String password, String serviceName, HttpServletRequest request) throws PAMException, LoginException {
      logger.log(Level.FINEST, "validate invoked with loginname : {0}, servicename : {1} and httpServletReq : {2}", new Object[]{"*****", serviceName, request});
      String domainName = null;
      String authRuleName = request.getParameter("AUTHRULE_NAME");
      domainName = request.getParameter(DOMAINNAME);
      LoginCallbackHandler cbh = new LoginCallbackHandler(loginName, password, serviceName, request, domainName);
      LoginContext loginContext = null;

      try {
         if (authRuleName == null || authRuleName.equals("")) {
            authRuleName = AuthUtil.getDefaultAuthRule();
         }

         loginContext = new LoginContext(authRuleName, cbh);
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception occured while initializing loginContext : for the login [" + loginName + "]", (Throwable)var16);
         return null;
      }

      Subject subject = null;

      try {
         loginContext.login();
         subject = loginContext.getSubject();
         if (subject == null) {
            logger.log(Level.INFO, "subject obtained is null, hence login failed for user : {0}", loginName);
            return null;
         }

         loginContext = null;
      } catch (AccountExpiredException var11) {
         logger.log(Level.INFO, "AccountExpired for user : {0} wit msg : {1}", new Object[]{loginName, var11.getMessage()});
         throw var11;
      } catch (CredentialExpiredException var12) {
         logger.log(Level.INFO, "CredentialExpired for user : {0} with msg : {1}", new Object[]{loginName, var12.getMessage()});
         throw var12;
      } catch (FailedLoginException var13) {
         logger.log(Level.INFO, "FailedLogin occured for user : {0} wit hmsg : {1}", new Object[]{loginName, var13.getMessage()});
         throw var13;
      } catch (LoginException var14) {
         var14.printStackTrace();
         logger.log(Level.INFO, "LoginException occured for user : {0} with msg : {1}", new Object[]{loginName, var14.getMessage()});
         throw var14;
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Unexpected error occured while login : for the user :: [" + loginName + "]", (Throwable)var15);
         throw new PAMException("Unexpected exception occured while login", var15);
      }

      if ("true".equalsIgnoreCase((String)request.getAttribute("IGNORE_TFA"))) {
         logger.log(Level.INFO, "Ignoring TwoFactorAuthentication, as the IGNORE_TFA attribute is set to true");
      } else {
         Long userId = this.getUserId(loginName, request);
         if (AuthUtil.isTwofactorLoginEnabled(userId) && !this.validateTwoFactorAuth(loginName, request)) {
            return null;
         }
      }

      return subject;
   }

   private Long getUserId(String loginName, HttpServletRequest request) {
      Long userId = null;

      try {
         if (request.getParameter(DOMAINNAME) != null) {
            userId = AuthUtil.getUserId(request.getParameter("j_username"), request.getParameter(DOMAINNAME));
         } else {
            userId = AuthUtil.getUserId(request.getParameter("j_username"));
         }
      } catch (Exception var5) {
         userId = null;
      }

      return userId;
   }

   public boolean validateTwoFactorAuth(String loginName, HttpServletRequest request) {
      Long userId = null;

      try {
         if (request.getParameter(DOMAINNAME) != null) {
            userId = AuthUtil.getUserId(request.getParameter("j_username"), request.getParameter(DOMAINNAME));
         } else {
            userId = AuthUtil.getUserId(request.getParameter("j_username"));
         }
      } catch (Exception var7) {
         userId = null;
      }

      try {
         if (System.getProperty("2factor.auth") == null && !AuthUtil.isTwofactorLoginEnabled(userId)) {
            return true;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "No details for AaaUserTwoFactorDetails table for user " + loginName);
         return true;
      }

      boolean ret = false;

      try {
         var userAuthImpl = (TwoFactorAuth & TwoFactorAuth)AuthUtil.getTwoFactorImpl(userId);
         return userAuthImpl.validate(userId, request, null);
      } catch (Exception var6) {
         logger.log(
            Level.SEVERE, "Exception while instantiating Two Factor implementation class or No details for AaaUserTwoFactorDetails table for user " + loginName
         );
         return ret;
      }
   }

   /** @deprecated */
   @Override
   public void inValidate(Long sessionId) throws PAMException, LoginException {
      this.inValidate((Object)sessionId);
   }

   @Override
   public void inValidate(Object sessionId) throws PAMException, LoginException {
      logger.log(Level.FINEST, "inValidate invoked for sessionId : {0}", sessionId);
      LogoutCallbackHandler cbh = new LogoutCallbackHandler(sessionId);
      LoginContext loginContext = null;

      try {
         Credential cr = AuthUtil.getUserCredential();
         String authRuleName = null;
         if (cr != null && cr.getAuthRuleName() != null) {
            authRuleName = cr.getAuthRuleName();
         } else {
            logger.log(Level.WARNING, "Credential in the thread context is null");
            authRuleName = AuthUtil.getDefaultAuthRule();
         }

         logger.log(Level.FINER, "AuthRuleName is :: {0}", authRuleName);
         loginContext = new LoginContext(authRuleName, new Subject(), cbh);
         loginContext.logout();
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception occured while initializing loginContext : ", (Throwable)var6);
         throw new PAMException("Unexpected error occured while logout : ", var6);
      }
   }
}
