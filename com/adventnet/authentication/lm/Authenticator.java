package com.adventnet.authentication.lm;

import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.RolePrincipal;
import com.adventnet.authentication.UserPrincipal;
import com.adventnet.authentication.callback.DomainCallback;
import com.adventnet.authentication.callback.ServiceCallback;
import com.adventnet.authentication.callback.ServletCallback;
import com.adventnet.authentication.callback.SessionIdCallback;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.zoho.mickey.bean.BeanHelper;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.NameCallback;
import javax.security.auth.callback.PasswordCallback;
import javax.security.auth.login.LoginException;
import javax.security.auth.spi.LoginModule;
import javax.servlet.http.HttpServletRequest;

public class Authenticator implements LoginModule {
   protected static Logger logger = Logger.getLogger(Authenticator.class.getName());
   protected Subject subject = null;
   protected CallbackHandler callbackHandler = null;
   protected Principal principal = null;
   protected boolean committed = false;
   protected String loginName = null;
   protected String password = null;
   protected String serviceName = null;
   protected String domainName = null;
   protected HttpServletRequest request = null;
   protected String hostName = null;
   protected String serverHostName = null;
   protected DataObject accountDO = null;
   protected boolean updateBadLogin = true;

   public Authenticator() {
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
            logger.log(Level.FINEST, "loginName obtained via callbacks are : *****");
            this.accountDO = AuthDBUtil.getAccountDO(this.loginName, this.serviceName, this.domainName);
            if (this.accountDO != null && this.accountDO.containsTable("AaaAccount")) {
               this.checkBadLoginStatus(this.accountDO);
            }
         } catch (Exception var3) {
            if (var3 instanceof LoginException) {
               throw (LoginException)var3;
            }

            logger.log(Level.SEVERE, "Error occured while handling callbacks: ", (Throwable)var3);
            throw new LoginException("Error occured while handling callbacks");
         }

         if (!this.authenticate()) {
            logger.log(Level.SEVERE, "authenticate failed for the user [{0}], and hence returning return false", this.loginName);
            return false;
         } else {
            this.principal = new UserPrincipal(this.loginName);
            logger.log(Level.FINEST, "principal object constructed is : {0}", this.principal);
            return true;
         }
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

         this.removeBadLoginStatusIfPresent();
         List roleList = this.getRoles();
         WritableCredential wcr = this.constructWritableCredential();
         wcr.setHostName(this.hostName);
         String roleName = null;
         int noOfRoles = roleList.size();

         for (int i = 0; i < noOfRoles; i++) {
            roleName = (String)roleList.get(i);
            this.subject.getPrincipals().add(new RolePrincipal(roleName));
            wcr.addRole(roleName);
         }

         Object sessionId = this.createAccSession();
         wcr.setSessionId(sessionId);
         this.subject.getPublicCredentials().add(wcr);
         logger.log(Level.FINEST, "[{0}] successfully logged in from the host [{1}]", new Object[]{this.principal.getName(), this.hostName});
         this.committed = true;
         return true;
      }
   }

   @Override
   public boolean logout() throws LoginException {
      logger.log(Level.FINEST, "logout invoked");
      if (this.callbackHandler == null) {
         throw new LoginException("No callbackHandler specified");
      } else {
         Callback[] callbacks = new Callback[]{new SessionIdCallback()};
         Object sessionId = null;

         try {
            this.callbackHandler.handle(callbacks);
            sessionId = ((SessionIdCallback)callbacks[0]).getSessionID();
            logger.log(Level.FINEST, "sessionId obtained via callback is : {0}", sessionId);
         } catch (Exception var4) {
            logger.log(Level.FINEST, "Error occured while handling callbacks: ", (Throwable)var4);
            throw new LoginException("Error occured while handling callbacks");
         }

         this.closeAccSession(sessionId);
         return true;
      }
   }

   @Override
   public boolean abort() throws LoginException {
      logger.log(Level.FINEST, "abort invoked");
      if (this.updateBadLogin) {
         this.updateBadLoginCount();
      }

      if (this.committed) {
         this.logout();
      }

      WritableCredential wcr = new WritableCredential();
      wcr.setHostName(this.hostName);
      wcr.setLoginName(this.loginName);
      wcr.setServiceName(this.serviceName);
      wcr.setDomainName(this.domainName);
      this.subject.getPublicCredentials().add(wcr);
      logger.log(Level.FINEST, "Login failed for [{0}] from the host [{1}]", new Object[]{this.loginName, this.hostName});
      this.principal = null;
      return true;
   }

   public boolean authenticate() throws LoginException {
      logger.log(
         Level.FINE,
         "authenticate invoked with loginName [{0}], serviceName :: [{1}], domainName :: [{2}]",
         new Object[]{"*****", this.serviceName, this.domainName}
      );
      Row passwordRow = null;

      try {
         logger.log(Level.FINE, "accountDO :: {0}", this.accountDO);
         if (this.accountDO == null) {
            throw new PAMException("Account DO fetched is null for the loginName [" + this.loginName + "]");
         }

         if (!this.accountDO.containsTable("AaaAccount")) {
            throw new LoginException("No such account configured for the user [" + this.loginName + "]");
         }

         if (!this.accountDO.containsTable("AaaPassword")) {
            throw new LoginException("No password configured for this account");
         }

         passwordRow = this.accountDO.getFirstRow("AaaPassword");
      } catch (DataAccessException var7) {
         var7.printStackTrace();
         throw new PAMException("DataAccessException occured while fetching account Dataobject", var7);
      }

      String passwordFromDb = passwordRow.getString("PASSWORD");
      String salt = passwordRow.getString("SALT");
      String algorithm = passwordRow.getString("ALGORITHM");
      String encPassword = AuthUtil.getEncryptedPassword(this.password, salt, algorithm);
      boolean result = passwordFromDb.equals(encPassword);
      if (!result) {
         throw new LoginException("Invalid loginName/password");
      } else {
         return result;
      }
   }

   /** @deprecated */
   protected void checkBadLoginStatus(DataObject accountDO) throws DataAccessException, LoginException {
      if (AuthUtil.isAccountLocked(this.loginName, this.serviceName, this.domainName)) {
         logger.log(Level.INFO, "current status of user is BADLOGIN. cannot login until reset");
         throw new LoginException("Account has been locked due to BADLOGINS. Contact the administrator.");
      }
   }

   protected void removeBadLoginStatusIfPresent() throws PAMException {
      try {
         AuthUtil.removeBadLoginStatus(this.accountDO.getRow("AaaAccount").getLong(1));
      } catch (DataAccessException var2) {
         throw new PAMException("DataAccessExcepion occured while remove bad login status", var2);
      }
   }

   protected void updateBadLoginCount() throws PAMException {
      try {
         Long currentTime = new Long(System.currentTimeMillis());
         this.createFailedLogin(currentTime);
         AuthUtil.updateBadLoginCount(this.loginName, this.serviceName, this.domainName, this.request, currentTime);
      } catch (Exception var2) {
         logger.log(Level.WARNING, "Exception occured while updating BadLoginCount." + var2);
      }
   }

   protected List getRoles() {
      List roleList = new ArrayList();

      try {
         roleList = AuthDBUtil.getAuthorizedRoles(this.accountDO);
      } catch (DataAccessException var3) {
         logger.log(Level.SEVERE, "DataAccessException occured while getRoles : ", (Throwable)var3);
      }

      return roleList;
   }

   protected WritableCredential constructWritableCredential() throws PAMException {
      WritableCredential wcr = new WritableCredential();

      try {
         Row temp = null;
         if (this.accountDO.containsTable("AaaLogin")) {
            temp = this.accountDO.getFirstRow("AaaLogin");
            wcr.setUserId((Long)temp.get("USER_ID"));
            wcr.setLoginId((Long)temp.get("LOGIN_ID"));
            wcr.setLoginName((String)temp.get("NAME"));
            wcr.setDomainName((String)temp.get("DOMAINNAME"));
         }

         if (this.accountDO.containsTable("AaaAccount")) {
            temp = this.accountDO.getFirstRow("AaaAccount");
            wcr.setAccountId((Long)temp.get("ACCOUNT_ID"));
         }

         if (this.accountDO.containsTable("AaaService")) {
            temp = this.accountDO.getFirstRow("AaaService");
            wcr.setServiceName((String)temp.get("NAME"));
         }

         if (this.accountDO.containsTable("AaaUserProfile")) {
            temp = this.accountDO.getFirstRow("AaaUserProfile");
            wcr.setTimeZone((String)temp.get("TIMEZONE"));
            wcr.setCountryCode((String)temp.get("COUNTRY_CODE"));
            wcr.setLangCode((String)temp.get("LANGUAGE_CODE"));
         }

         return wcr;
      } catch (DataAccessException var3) {
         throw new PAMException("DataAccessException occured while constructing Wr.credential", var3);
      }
   }

   /** @deprecated */
   protected Object createAccSession() throws PAMException {
      try {
         return AuthUtil.auditLoginStatus(this.loginName, this.serviceName, this.domainName, AuthUtil.LOGIN_STATUS.ACTIVE, this.request, null);
      } catch (Exception var2) {
         throw new PAMException("Exception occured while creating account session", var2);
      }
   }

   /** @deprecated */
   protected void createFailedLogin(Long time) throws PAMException {
      try {
         AuthUtil.auditLoginStatus(this.loginName, this.serviceName, this.domainName, AuthUtil.LOGIN_STATUS.FAILED, this.request, time);
      } catch (Exception var3) {
         throw new PAMException("Exception occured while creating account session", var3);
      }
   }

   /** @deprecated */
   protected void closeAccSession(Long sessionId) throws PAMException {
      this.closeAccSession((Object)sessionId);
   }

   protected void closeAccSession(Object sessionId) throws PAMException {
      logger.log(Level.FINEST, "closeAccSession for id : {0}", sessionId);

      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("AaaAccHttpSession");
         deleteQuery.addJoin(new Join("AaaAccHttpSession", "AaaAccSession", new String[]{"SESSION_ID"}, new String[]{"SESSION_ID"}, 1));
         deleteQuery.setCriteria(new Criteria(Column.getColumn("AaaAccSession", "SESSION_ID"), sessionId, 0));
         UpdateQuery updateQuery = new UpdateQueryImpl("AaaAccSession");
         updateQuery.setCriteria(new Criteria(Column.getColumn("AaaAccSession", "SESSION_ID"), sessionId, 0));
         updateQuery.setUpdateColumn("CLOSETIME", new Long(System.currentTimeMillis()));
         updateQuery.setUpdateColumn("STATUS", "CLOSED");
         BeanHelper.getPurePersistenceBean().update(updateQuery);
         BeanHelper.getPurePersistenceBean().delete(deleteQuery);
         logger.log(Level.FINEST, "The user [{0}] has sucessfully logged out from the host [{1}]", new Object[]{"*****", this.hostName});
      } catch (Exception var4) {
         throw new PAMException("Exception occured while closing account session", var4);
      }
   }
}
