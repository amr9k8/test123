package com.adventnet.authentication.lm;

import com.adventnet.authentication.callback.SessionIdCallback;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.zoho.mickey.bean.BeanHelper;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.Subject;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.login.LoginException;
import javax.security.auth.spi.LoginModule;

public class SessionAuditor implements LoginModule {
   private static Logger logger = Logger.getLogger(SessionAuditor.class.getName());
   protected Subject subject = null;
   protected CallbackHandler callbackHandler = null;

   public SessionAuditor() {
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
      return true;
   }

   @Override
   public boolean commit() throws LoginException {
      boolean toreturn = false;
      WritableCredential wcr = getWritableCredential(this.subject);
      if (wcr != null) {
         toreturn = this.auditLogin(wcr);
      } else {
         logger.log(Level.SEVERE, "Writable credential obtained is null, unable to create audit record");
         toreturn = false;
      }

      return toreturn;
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
            logger.log(Level.SEVERE, "Error occured while handling callbacks: ", (Throwable)var4);
            throw new LoginException("Error occured while handling callbacks");
         }

         if (sessionId != null) {
            this.auditLogout(sessionId);
            return true;
         } else {
            logger.log(Level.WARNING, "unable to audit logout action as sessionId obtained is null");
            return false;
         }
      }
   }

   @Override
   public boolean abort() throws LoginException {
      logger.log(Level.FINEST, "abort invoked");
      boolean toreturn = false;
      WritableCredential wcr = getWritableCredential(this.subject);
      logger.log(Level.FINEST, "writableCredential obtained in abort is : {0}", wcr);
      if (wcr != null) {
         toreturn = this.auditFailedLogin(wcr);
      } else {
         logger.log(Level.SEVERE, "Writable credential obtained is null, unable to create audit record");
         toreturn = false;
      }

      return toreturn;
   }

   private boolean auditLogin(WritableCredential wcr) throws LoginException {
      try {
         DataObject auditRecord = this.constructAuditRecordDO(wcr, "SUCCESS", "LOGIN");
         AuthUtil.createAuditRecord(auditRecord, (Properties)null);
         return true;
      } catch (Exception var3) {
         throw new LoginException("DataAccessException occured while creating audit record");
      }
   }

   private boolean auditLogout(Object sessionId) {
      try {
         WritableCredential wcr = getWritableCredential(this.subject);
         Long currTime = new Long(System.currentTimeMillis());
         Row auditRow = new Row("AuditRecord");
         auditRow.set("PRINCIPAL", wcr.getLoginName());
         auditRow.set("TIMESTAMP", currTime);
         auditRow.set("RECORDTYPE", "OperationAuditRecord");
         Row operAuditRow = new Row("OperationAuditRecord");
         operAuditRow.set("AUDITID", auditRow.get("AUDITID"));
         operAuditRow.set("HOSTNAME", wcr.getHostName());
         operAuditRow.set("RESOURCENAME", wcr.getServiceName());
         operAuditRow.set("OPERATIONNAME", "LOGOUT");
         operAuditRow.set("STARTTIME", currTime);
         operAuditRow.set("COMPLETIONTIME", currTime);
         operAuditRow.set("RESULT", "SUCCESS");
         operAuditRow.set("SEVERITY", "Nil");
         Row sessionAuditRow = new Row("AaaAccSessionAudit");
         sessionAuditRow.set("SESSION_ID", sessionId);
         sessionAuditRow.set("AUDITID", auditRow.get("AUDITID"));
         DataObject auditRecDO = DataAccess.constructDataObject();
         auditRecDO.addRow(auditRow);
         auditRecDO.addRow(operAuditRow);
         auditRecDO.addRow(sessionAuditRow);
         BeanHelper.getPurePersistenceBean().add(auditRecDO);
         return true;
      } catch (DataAccessException var8) {
         logger.log(Level.FINEST, "DataAccessException occured while creating auditrecord : ", (Throwable)var8);
         logger.log(
            Level.SEVERE,
            "DataAccessException occured while creating auditrecord for logout of sessionId : {0} - {1}",
            new Object[]{sessionId, var8.getMessage()}
         );
         return false;
      }
   }

   private boolean auditFailedLogin(WritableCredential wcr) {
      try {
         Long currTime = new Long(System.currentTimeMillis());
         String loginName = wcr.getLoginName();
         String serviceName = wcr.getServiceName() == null ? "unknown" : wcr.getServiceName();
         String hostName = wcr.getHostName() == null ? "unknown" : wcr.getHostName();
         Row auditRow = new Row("AuditRecord");
         auditRow.set("PRINCIPAL", loginName);
         auditRow.set("TIMESTAMP", currTime);
         auditRow.set("RECORDTYPE", "OperationAuditRecord");
         Row operAuditRow = new Row("OperationAuditRecord");
         operAuditRow.set("AUDITID", auditRow.get("AUDITID"));
         operAuditRow.set("HOSTNAME", hostName);
         operAuditRow.set("RESOURCENAME", serviceName);
         operAuditRow.set("OPERATIONNAME", "LOGIN");
         operAuditRow.set("STARTTIME", currTime);
         operAuditRow.set("COMPLETIONTIME", currTime);
         operAuditRow.set("RESULT", "FAILED");
         operAuditRow.set("SEVERITY", "Nil");
         DataObject auditRecDO = DataAccess.constructDataObject();
         auditRecDO.addRow(auditRow);
         auditRecDO.addRow(operAuditRow);
         BeanHelper.getPurePersistenceBean().add(auditRecDO);
         return true;
      } catch (DataAccessException var9) {
         logger.log(Level.FINEST, "DataAccessException occured while creating auditrecord : ", (Throwable)var9);
         logger.log(
            Level.SEVERE, "DataAccessException occured while creating auditrecord for failed login for wcr : {0} - {1}", new Object[]{wcr, var9.getMessage()}
         );
         return false;
      }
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

   private DataObject constructAuditRecordDO(WritableCredential wcr, String result, String operationname) {
      try {
         Row auditRecordRow = new Row("AuditRecord");
         auditRecordRow.set("PRINCIPAL", wcr.getLoginName());
         auditRecordRow.set("RECORDTYPE", "OperationAuditRecord");
         auditRecordRow.set("TIMESTAMP", new Long(System.currentTimeMillis()));
         Row operAuditRecordRow = new Row("OperationAuditRecord");
         operAuditRecordRow.set("AUDITID", auditRecordRow.get("AUDITID"));
         operAuditRecordRow.set("HOSTNAME", wcr.getHostName());
         operAuditRecordRow.set("OPERATIONNAME", operationname);
         operAuditRecordRow.set("RESOURCENAME", wcr.getServiceName());
         operAuditRecordRow.set("RESULT", result);
         operAuditRecordRow.set("STARTTIME", new Long(System.currentTimeMillis()));
         operAuditRecordRow.set("COMPLETIONTIME", new Long(System.currentTimeMillis()));
         Row sessionAuditRow = new Row("AaaAccSessionAudit");
         sessionAuditRow.set("AUDITID", auditRecordRow.get("AUDITID"));
         sessionAuditRow.set("SESSION_ID", wcr.getSessionId());
         DataObject auditRecordDO = DataAccess.constructDataObject();
         auditRecordDO.addRow(auditRecordRow);
         auditRecordDO.addRow(operAuditRecordRow);
         auditRecordDO.addRow(sessionAuditRow);
         return auditRecordDO;
      } catch (Exception var8) {
         logger.log(Level.FINEST, "Exception occured while constructing audit record", (Throwable)var8);
         return null;
      }
   }
}
