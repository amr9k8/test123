package com.adventnet.authentication.lm;

import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.UserPrincipal;
import com.adventnet.authentication.callback.DomainCallback;
import com.adventnet.authentication.callback.ServiceCallback;
import com.adventnet.authentication.callback.ServletCallback;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.zoho.mickey.bean.BeanHelper;
import java.security.Principal;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.NameCallback;
import javax.security.auth.login.CredentialExpiredException;
import javax.security.auth.login.LoginException;
import javax.security.auth.spi.LoginModule;
import javax.servlet.http.HttpServletRequest;

public class PasswordValidator implements LoginModule {
   private static Logger logger = Logger.getLogger(PasswordValidator.class.getName());
   protected Subject subject = null;
   protected CallbackHandler callbackHandler = null;
   protected Principal principal = null;
   protected boolean committed = false;
   protected DataObject passwordDO = null;

   public PasswordValidator() {
      logger.log(Level.FINEST, "constructor invoked");
   }

   @Override
   public void initialize(Subject subject, CallbackHandler callbackHandler, Map sharedState, Map options) {
      this.subject = subject;
      this.callbackHandler = callbackHandler;
      logger.log(
         Level.FINEST,
         "intialized with subject : {0}, cbh : {1}, sharedState : {2} & options : {3}",
         new Object[]{subject, callbackHandler, sharedState, options}
      );
   }

   @Override
   public boolean login() throws LoginException {
      if (this.callbackHandler == null) {
         throw new LoginException("No callbackHandler specified");
      } else {
         Callback[] callbacks = new Callback[]{
            new NameCallback("Login name : ", "loginname"), new ServiceCallback(), new DomainCallback(), new ServletCallback()
         };
         String loginName = null;
         String serviceName = null;
         String domainName = null;
         HttpServletRequest request = null;

         try {
            this.callbackHandler.handle(callbacks);
            loginName = ((NameCallback)callbacks[0]).getName();
            serviceName = new String(((ServiceCallback)callbacks[1]).getServiceName());
            domainName = ((DomainCallback)callbacks[2]).getDomainName();
            request = ((ServletCallback)callbacks[3]).getHttpServletRequest();
            logger.log(Level.FINEST, "loginName and serviceName obtained via callbacks are : {0} & {1}", new String[]{"*****", serviceName});
         } catch (Exception var7) {
            logger.log(Level.SEVERE, "Error occured while handling callbacks: ", (Throwable)var7);
            throw new LoginException("Error occured while handling callbacks");
         }

         this.validatePassword(loginName, serviceName, domainName, request);
         this.principal = new UserPrincipal(loginName);
         logger.log(Level.FINEST, "principal object constructed is : {0}", this.principal);
         return true;
      }
   }

   @Override
   public boolean commit() throws LoginException {
      if (this.principal == null) {
         logger.log(Level.SEVERE, "principal obj is null, commit failed");
         return false;
      } else {
         if (!this.subject.getPrincipals().contains(this.principal)) {
            this.subject.getPrincipals().add(this.principal);
         }

         this.committed = true;
         return true;
      }
   }

   @Override
   public boolean logout() throws LoginException {
      logger.log(Level.FINEST, "logout invoked");
      this.subject.getPrincipals().remove(this.principal);
      this.principal = null;
      this.committed = false;
      return true;
   }

   @Override
   public boolean abort() throws LoginException {
      logger.log(Level.FINEST, "abort invoked");
      if (this.committed) {
         this.logout();
      }

      this.principal = null;
      return true;
   }

   private void validatePassword(String loginName, String serviceName, String domainName, HttpServletRequest request) throws LoginException {
      logger.log(Level.FINEST, "validatePassword invoked with loginName :: [{0}] and serviceName :: [{1}]", new Object[]{"*****", serviceName});

      try {
         this.passwordDO = AuthDBUtil.getAccountDO(loginName, serviceName, domainName);
      } catch (DataAccessException var11) {
         throw new PAMException("DataAccessException occured while fetching account password Dataobject", var11);
      }

      try {
         boolean isFirstLogin = false;
         String status = (String)this.passwordDO.getFirstValue("AaaPasswordStatus", "STATUS");
         logger.log(Level.FINEST, "isValid invoked for password with status : {0}", status);
         if (status.equals("NEW")) {
            logger.log(Level.FINEST, "updating password status from NEW to ACTIVE");
            Row passStatusRow = this.passwordDO.getFirstRow("AaaPasswordStatus");
            passStatusRow.set("STATUS", "ACTIVE");
            passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
            this.passwordDO.updateRow(passStatusRow);
            this.passwordDO = BeanHelper.getPurePersistenceBean().update(this.passwordDO);
            isFirstLogin = true;
         } else {
            if (status.equals("EXPIRED")) {
               Row passStatusRow = this.passwordDO.getFirstRow("AaaPasswordStatus");
               Row passProfileRow = this.passwordDO.getFirstRow("AaaPasswordProfile");
               int afterExpLogin = (Integer)passStatusRow.get("AFTEREXP_LOGIN") + 1;
               int loginAfterExp = (Integer)passProfileRow.get("LOGIN_AFTEREXP");
               logger.log(
                  Level.FINEST,
                  "after expiry login count = {0}, where allowed count = {1}",
                  new Object[]{new Integer(afterExpLogin), new Integer(loginAfterExp)}
               );
               if (loginAfterExp < afterExpLogin) {
                  passStatusRow.set("AFTEREXP_LOGIN", new Integer(afterExpLogin));
                  passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
                  this.passwordDO.updateRow(passStatusRow);
                  this.passwordDO = BeanHelper.getPurePersistenceBean().update(this.passwordDO);
                  throw new CredentialExpiredException("Password expired");
               }

               passStatusRow.set("AFTEREXP_LOGIN", new Integer(afterExpLogin));
               passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
               this.passwordDO.updateRow(passStatusRow);
               this.passwordDO = BeanHelper.getPurePersistenceBean().update(this.passwordDO);
               return;
            }

            if (status.equals("BADLOGIN")) {
               int updateInterval = (Integer)this.passwordDO.getFirstValue("AaaPasswordProfile", "UPDATE_INTERVAL");
               long statusUpdatedTime = (Long)this.passwordDO.getFirstValue("AaaPasswordStatus", "UPDATEDTIME");
               if (updateInterval == -1 || updateInterval <= 0 || statusUpdatedTime + updateInterval * 60 * 1000L >= System.currentTimeMillis()) {
                  logger.log(Level.INFO, "current status of user is BADLOGIN. cannot login until reset");
                  throw new LoginException("Password status set as BadLogin. Cannot login until reactivated");
               }

               logger.log(Level.FINEST, "time duration has elapsed. The status can be reset as ACTIVE");
               Row passStatusRow = this.passwordDO.getFirstRow("AaaPasswordStatus");
               passStatusRow.set("STATUS", "ACTIVE");
               passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
               this.passwordDO.updateRow(passStatusRow);
               this.passwordDO = BeanHelper.getPurePersistenceBean().update(this.passwordDO);
               logger.log(Level.FINEST, "password status updated from BADLOGIN to ACTIVE");
            }
         }

         Long expireAt = (Long)this.passwordDO.getFirstValue("AaaPasswordStatus", "EXPIREAT");
         long now = System.currentTimeMillis();
         logger.log(Level.FINEST, "Password expire time obtained is : {0}, tobe verified against : {1}", new Object[]{expireAt, new Long(now)});
         if (expireAt == -1L) {
            logger.log(Level.FINEST, "not validating password expiry as the value is set to -1");
         } else if (expireAt < now) {
            logger.log(Level.INFO, "Password validity period is lesser than current time, i.e, PasswordExpired");
            Row passStatusRow = this.passwordDO.getFirstRow("AaaPasswordStatus");
            passStatusRow.set("STATUS", "EXPIRED");
            passStatusRow.set("AFTEREXP_LOGIN", new Integer(0));
            passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
            this.passwordDO.updateRow(passStatusRow);
            this.passwordDO = BeanHelper.getPurePersistenceBean().update(this.passwordDO);
            throw new CredentialExpiredException("Password validity period expired");
         }

         if (isFirstLogin && (Boolean)this.passwordDO.getFirstValue("AaaPasswordProfile", "CHPASSWD_ONFL")
            || (Boolean)this.passwordDO.getFirstValue("AaaPasswordStatus", "CHANGE_PWD_ON_LOGIN")) {
            request.getSession().setAttribute("CHANGE_PASSWORD", true);
         }
      } catch (DataAccessException var12) {
         logger.log(Level.SEVERE, "DataAccessException occured when fetching password status details from DO", (Throwable)var12);
         throw new LoginException("Exception occured while validating password : " + var12.getMessage());
      }
   }
}
