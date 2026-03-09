package com.adventnet.authentication.lm;

import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.UserPrincipal;
import com.adventnet.authentication.callback.DomainCallback;
import com.adventnet.authentication.callback.ServiceCallback;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.zoho.mickey.bean.BeanHelper;
import java.security.Principal;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.NameCallback;
import javax.security.auth.login.AccountExpiredException;
import javax.security.auth.login.LoginException;
import javax.security.auth.spi.LoginModule;

public class AccountValidator implements LoginModule {
   private static Logger logger = Logger.getLogger(AccountValidator.class.getName());
   protected Subject subject = null;
   protected CallbackHandler callbackHandler = null;
   protected Principal principal = null;
   protected boolean committed = false;
   protected DataObject accountDO = null;

   public AccountValidator() {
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
         Callback[] callbacks = new Callback[]{new NameCallback("Login name : ", "loginname"), new ServiceCallback(), new DomainCallback()};
         String loginName = null;
         String serviceName = null;
         String domainName = null;

         try {
            this.callbackHandler.handle(callbacks);
            loginName = ((NameCallback)callbacks[0]).getName();
            serviceName = new String(((ServiceCallback)callbacks[1]).getServiceName());
            domainName = ((DomainCallback)callbacks[2]).getDomainName();
            logger.log(Level.FINEST, "loginName and serviceName obtained via callbacks are : {0} & {1}", new String[]{"*****", serviceName});
         } catch (Exception var6) {
            logger.log(Level.SEVERE, "Error occured while handling callbacks: ", (Throwable)var6);
            throw new LoginException("Error occured while handling callbacks");
         }

         this.validateAccount(loginName, serviceName, domainName);
         this.principal = new UserPrincipal(loginName);
         logger.log(Level.FINEST, "principal object constructed is : {0}", this.principal);
         return true;
      }
   }

   @Override
   public boolean commit() throws LoginException {
      logger.log(Level.FINEST, "subject in AccountValidator : {0}", this.subject);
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

   private static WritableCredential getWritableCredential(Subject subject) {
      Set set = subject.getPublicCredentials(WritableCredential.class);
      WritableCredential wcr = null;
      if (set != null) {
         Object[] objArr = set.toArray();
         wcr = (WritableCredential)(objArr.length > 0 ? objArr[0] : null);
      }

      return wcr;
   }

   private void validateAccount(String loginName, String serviceName, String domainName) throws LoginException {
      logger.log(Level.FINEST, "validateAccount invoked with loginName and serviceName");

      try {
         this.accountDO = AuthDBUtil.getAccountDO(loginName, serviceName, domainName);
      } catch (DataAccessException var10) {
         throw new PAMException("DataAccessException occured while fetching account Dataobject", var10);
      }

      try {
         if (this.accountDO.containsTable("AaaUserStatus")) {
            String status = (String)this.accountDO.getFirstValue("AaaUserStatus", "STATUS");
            if (status.equals("DISABLED")) {
               throw new LoginException("User status is disabled");
            }
         }

         String status = (String)this.accountDO.getFirstValue("AaaAccountStatus", "STATUS");
         if (status.equals("NEW")) {
            logger.log(Level.INFO, "updating account status from NEW to ACTIVE");
            Row accStatusRow = this.accountDO.getFirstRow("AaaAccountStatus");
            accStatusRow.set("STATUS", "ACTIVE");
            accStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
            this.accountDO.updateRow(accStatusRow);
            this.accountDO = BeanHelper.getPurePersistenceBean().update(this.accountDO);
         } else if (status.equals("INACTIVE")) {
            logger.log(Level.INFO, "[-TODO-] status INACTIVE, no validation is done");
         } else {
            if (status.equals("DEACTIVATED")) {
               throw new LoginException("Account deactivated");
            }

            if (status.equals("LOCKED")) {
               throw new LoginException("Account locked");
            }

            if (status.equals("EXPIRED")) {
               Row accStatusRow = this.accountDO.getFirstRow("AaaAccountStatus");
               int afterExpLogin = (Integer)accStatusRow.get("AFTEREXP_LOGIN");
               accStatusRow.set("AFTEREXP_LOGIN", new Integer(afterExpLogin + 1));
               accStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
               this.accountDO.updateRow(accStatusRow);
               this.accountDO = BeanHelper.getPurePersistenceBean().update(this.accountDO);
               throw new AccountExpiredException("Account expired");
            }
         }

         Long expireAt = (Long)this.accountDO.getFirstValue("AaaAccountStatus", "EXPIREAT");
         long now = System.currentTimeMillis();
         logger.log(Level.FINEST, "Account expire time obtained is : {0}, tobe verified against : {1}", new Object[]{expireAt, new Long(now)});
         if (expireAt == -1L) {
            logger.log(Level.FINEST, "not validating account expiry as the value is set to -1");
         } else if (expireAt < now) {
            logger.log(Level.INFO, "Account validity period is lesser than current time, i.e, AccountExpired");
            Row accStatusRow = this.accountDO.getFirstRow("AaaAccountStatus");
            accStatusRow.set("STATUS", "EXPIRED");
            accStatusRow.set("AFTEREXP_LOGIN", new Integer(0));
            accStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
            this.accountDO.updateRow(accStatusRow);
            this.accountDO = BeanHelper.getPurePersistenceBean().update(this.accountDO);
            throw new AccountExpiredException("Account validity period expired");
         }
      } catch (DataAccessException var9) {
         logger.log(Level.SEVERE, "DataAccessException occured while validating account", (Throwable)var9);
         throw new LoginException("Exception occured while validating account : " + var9.getMessage());
      }
   }
}
