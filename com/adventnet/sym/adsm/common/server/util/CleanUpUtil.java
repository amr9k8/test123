package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.TaskContext;
import com.manageengine.adssp.server.api.session.SessionFactory;
import com.manageengine.adssp.server.common.FileAttachmentHandler;
import com.manageengine.adssp.server.configuration.SoonToExpireHandler;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import java.sql.Connection;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.Transaction;

public class CleanUpUtil {
   private static Logger logger = Logger.getLogger(CleanUpUtil.class.getName());
   private static CleanUpUtil cleanupUtil = null;
   private static final Integer OBJ_GEN_DETAILS_DELETE_LIMIT = 20;
   private static final Integer DELETE_LIMIT = 50;
   private static final String MINIMUM_ID = "MINIMUM_ID";
   private static final String MAXIMUM_ID = "MAXIMUM_ID";
   public static final String AGENT_AUDIT_ACTIONS_TABLE = "AgentAuditActions";
   public static final String AGENT_AUDIT_ACTIONS_ID = "AGENT_ACTION_ID";
   public static final String AGENT_AUDIT_ACTIONS_TIME = "TIME";
   public static final String OBJ_GEN_DETAILS_TABLE = "ADSMObjectGenerationDetails";
   public static final String OBJ_GEN_DETAILS_ID = "REPORT_GENERATION_ID";
   public static final String OBJ_GEN_DETAILS_TIME = "CREATION_TIME";
   public static final String SCHEDULE_AUDIT_TABLE = "Schedule_Audit";
   public static final String SCHEDULE_AUDIT_ID = "AUDIT_ID";
   public static final String SCHEDULE_AUDIT_TIME = "SCHEDULE_FINISH_TIME";
   public static final String SSP_META_TABLE = "SSPMETATABLE";
   public static final String SSP_META_TABLE_COLUMN = "LOOKUP_TABLENAME";
   public static final String SSP_META_TABLE_TIME = "END_TIME";
   public static final String AD_DATA_CLEANUP_PERIOD = "AD_DATA_CLEANUP_PERIOD";
   public static final String ADSSP_DATA_CLEANUP_PERIOD = "ADSSP_DATA_CLEANUP_PERIOD";

   public static synchronized CleanUpUtil getInstance() throws Exception {
      if (cleanupUtil == null) {
         cleanupUtil = new CleanUpUtil();
      }

      return cleanupUtil;
   }

   public void executeCleanUpTasks(TaskContext taskContext) {
      Transaction txn = null;

      try {
         txn = DataAccess.getTransactionManager().suspend();
         Integer daysToBePertained = this.getCleanupPeriod(taskContext, "AD_DATA_CLEANUP_PERIOD");
         Long cleanUpTimeStamp = this.getCleanUptimeStamp(daysToBePertained);
         this.cleanUpScheduleHistory(cleanUpTimeStamp);
         this.cleanUpObjectDetails(cleanUpTimeStamp);
         this.cleanUpIDMSamlCertificateDetails();
         this.cleanUpIDMSamlRequestBufferDetails();
         this.cleanUpMFASessionBuffer();
         this.cleanUpMailAttachments();
         OUUtil.clearOpenNodeTransactionDetails();
         this.cleanUpPasswordSyncSessionState();
         this.cleanUpAgentAuditLogs(cleanUpTimeStamp);
         TOTPUtil.clearUsedTOTPBuffer();
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception occurred :-", (Throwable)var15);
      } finally {
         try {
            DataAccess.getTransactionManager().resume(txn);
         } catch (Exception var13) {
            var13.printStackTrace();
         }

         logger.log(Level.INFO, "TaskEngine's Default Transaction resumes.");
      }

      try {
         this.cleanUpMetaTable(this.getCleanupPeriod(taskContext, "ADSSP_DATA_CLEANUP_PERIOD"));
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception occurred :-", (Throwable)var14);
      }
   }

   public void cleanUpMailAttachments() throws Exception {
      logger.log(Level.INFO, "Going to delete buffer entries and the unused attachment folders");

      try {
         FileAttachmentHandler.cleanUpBufferAttachmentDetails();
         FileAttachmentHandler.deleteMailAttachmentFolder("scheduler", SoonToExpireHandler.getSavedFolders());
         FileAttachmentHandler.deleteMailAttachmentFolder("notification", AdvancedPolicyHandler.getSavedFolders());
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in cleanUpMailAttachments " + var2.getMessage());
      }
   }

   public void cleanUpObjectDetails(Long cleanUpTimeStamp) throws Exception {
      try {
         logger.log(Level.INFO, "Going to delete ADSMObjectGenerationDetails");
         Criteria crit = this.getCritForObjDetails(cleanUpTimeStamp);
         this.deleteRecords("ADSMObjectGenerationDetails", "REPORT_GENERATION_ID", OBJ_GEN_DETAILS_DELETE_LIMIT, crit);
         logger.log(Level.INFO, "Schedule Audit Logs has been cleaned up successfully");
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public Criteria getCritForObjDetails(Long cleanUpTimeStamp) {
      ArrayList genIds = this.getGenIdsForDashboard();
      Criteria crit = null;

      try {
         crit = this.getCritForCleanUp("ADSMObjectGenerationDetails", "CREATION_TIME", cleanUpTimeStamp);
         if (genIds != null) {
            String[] genIdsArr = genIds.toArray(new String[genIds.size()]);
            crit = crit.and(new Criteria(Column.getColumn("ADSMObjectGenerationDetails", "REPORT_GENERATION_ID"), genIdsArr, 9));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return crit;
   }

   public ArrayList getGenIdsForDashboard() {
      ArrayList genIds = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMHomeProps", "REPORT_GENERATION_ID"), null, 1);
         DataAccess.getTransactionManager().begin();
         DataObject dataObj = CommonUtil.getPersistenceLite().get("ADSMHomeProps", criteria);
         DataAccess.getTransactionManager().commit();
         if (!dataObj.isEmpty()) {
            genIds = new ArrayList();
            Iterator iter = dataObj.getRows("ADSMHomeProps");

            while (iter.hasNext()) {
               Row r = (Row)iter.next();
               String genIdStr = ((Long)r.get("REPORT_GENERATION_ID")).toString();
               genIds.add(genIdStr);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();

         try {
            DataAccess.getTransactionManager().rollback();
         } catch (Exception var7) {
            var7.printStackTrace();
         }
      }

      return genIds;
   }

   public void cleanUpScheduleHistory(Long cleanUpTimeStamp) throws Exception {
      try {
         logger.log(Level.INFO, "Schedule Audit Logs started");
         Criteria crit = this.getCritForCleanUp("Schedule_Audit", "SCHEDULE_FINISH_TIME", cleanUpTimeStamp);
         this.deleteRecords("Schedule_Audit", "AUDIT_ID", DELETE_LIMIT, crit);
         logger.log(Level.INFO, "Schedule Audit Logs has been cleaned up successfully");
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public void cleanUpMetaTable(Integer cleanUpPeriod) throws Exception {
      try {
         logger.log(Level.INFO, "cleanMetaTable method called");
         SelectQuery sq = new SelectQueryImpl(Table.getTable("SSPMETATABLE"));
         sq.addSelectColumn(Column.getColumn("SSPMETATABLE", "LOOKUP_TABLENAME"));
         Criteria crit = this.getCritForCleanUp("SSPMETATABLE", "END_TIME", this.getCleanUptimeStamp(cleanUpPeriod));
         sq.setCriteria(crit);
         DataObject dataObject = CommonUtil.getPersistenceLite().get(sq);
         Iterator it = dataObject.getRows("SSPMETATABLE");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            String tableName = (String)row.get("LOOKUP_TABLENAME");
            CommonUtil.getPersistenceLite().dropTable(tableName);
            logger.log(Level.INFO, "Deleted table " + tableName);
            crit = new Criteria(Column.getColumn("SSPMETATABLE", "LOOKUP_TABLENAME"), tableName, 0);
            CommonUtil.getPersistenceLite().delete(crit);
         }

         logger.log(Level.INFO, "MetaTable has been cleaned up successfully");
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public void cleanUpAgentAuditLogs(Long cleanUpTimeStamp) throws Exception {
      logger.log(Level.INFO, "Going to delete Agent Audit Logs");

      try {
         Criteria crit = this.getCritForCleanUp("AgentAuditActions", "TIME", cleanUpTimeStamp);
         this.deleteRecords("AgentAuditActions", "AGENT_ACTION_ID", DELETE_LIMIT, crit);
         logger.log(Level.INFO, "Agent Audit Logs has been cleaned up successfully");
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public Criteria getCritForCleanUp(String tableName, String columnName, Long columnValue) {
      Criteria crit = null;

      try {
         Object colValue = columnValue;
         if (tableName.equals("Schedule_Audit") && columnName.equals("SCHEDULE_FINISH_TIME")) {
            colValue = new Timestamp(columnValue);
         }

         crit = new Criteria(Column.getColumn(tableName, columnName), colValue, 7);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      logger.log(Level.FINE, "CleanUp Criteria :: " + crit);
      return crit;
   }

   public HashMap getCleanUpDataStats(String tableName, String columnName, Criteria agentAuditCrit) {
      HashMap dataStat = new HashMap();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable(tableName));
         Column maxAuditIdColumn = Column.getColumn(tableName, columnName).maximum();
         maxAuditIdColumn.setColumnAlias("MAXIMUM_ID");
         Column minAuditIdColumn = Column.getColumn(tableName, columnName).minimum();
         minAuditIdColumn.setColumnAlias("MINIMUM_ID");
         selQuery.addSelectColumn(maxAuditIdColumn);
         selQuery.addSelectColumn(minAuditIdColumn);
         selQuery.setCriteria(agentAuditCrit);
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = RelationalAPI.getInstance().executeQuery(selQuery, connection);

         while (dataSet.next()) {
            dataStat.put("MAXIMUM_ID", (Long)dataSet.getValue("MAXIMUM_ID"));
            dataStat.put("MINIMUM_ID", (Long)dataSet.getValue("MINIMUM_ID"));
         }
      } catch (Exception var22) {
         var22.printStackTrace();
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var21) {
               var21.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var20) {
               var20.printStackTrace();
            }
         }
      }

      return dataStat;
   }

   public void deleteRecords(String tableName, String columnName, Integer deleteRange, Criteria crit) throws Exception {
      long auditMinId = 0L;
      long auditMaxId = 0L;
      HashMap dataStat = this.getCleanUpDataStats(tableName, columnName, crit);
      if (dataStat.containsKey("MINIMUM_ID")) {
         if (dataStat.get("MINIMUM_ID") == null) {
            return;
         }

         auditMinId = (Long)dataStat.get("MINIMUM_ID");
      }

      if (dataStat.containsKey("MAXIMUM_ID")) {
         auditMaxId = (Long)dataStat.get("MAXIMUM_ID");
      }

      long minId = auditMinId;

      while (minId <= auditMaxId) {
         Criteria rangeCrit = new Criteria(Column.getColumn(tableName, columnName), minId, 4);
         rangeCrit = rangeCrit.and(new Criteria(Column.getColumn(tableName, columnName), minId + deleteRange.intValue(), 7));
         rangeCrit = rangeCrit.and(crit);

         try {
            DataAccess.getTransactionManager().begin();
            CommonUtil.getPersistenceLite().delete(rangeCrit);
            DataAccess.getTransactionManager().commit();
         } catch (Exception var16) {
            var16.printStackTrace();

            try {
               DataAccess.getTransactionManager().rollback();
            } catch (Exception var15) {
               var15.printStackTrace();
            }
         }

         minId += deleteRange.intValue();
      }
   }

   public Long getCleanUptimeStamp(int cleanUpLimit) throws Exception {
      GregorianCalendar gCal = new GregorianCalendar();
      int year = gCal.get(1);
      int month = gCal.get(2);
      int date = gCal.get(5);
      date -= cleanUpLimit;
      gCal = new GregorianCalendar(year, month, date);
      return gCal.getTimeInMillis();
   }

   public Integer getCleanupPeriod(TaskContext taskContext, String paramName) {
      int daysToReturn = paramName.equals("AD_DATA_CLEANUP_PERIOD") ? 30 : 365;

      try {
         Iterator it = taskContext.getDefaultTaskInputs();
         Long instanceId = taskContext.getID();

         while (it.hasNext()) {
            Row r = (Row)it.next();
            if (((String)r.get("VARIABLE_NAME")).equals(paramName)) {
               String value = (String)r.get("VARIABLE_VALUE");
               daysToReturn = Integer.parseInt(value);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return daysToReturn;
   }

   public void cleanUpIDMSamlCertificateDetails() throws Exception {
      try {
         logger.log(Level.INFO, "Going to delete Saml certificate details from temporary table");
         SSOSAMLHandler.deleteStoredSAMLCertDetails();
         logger.log(Level.INFO, "Saml certificate details has been cleaned up successfully");
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void cleanUpIDMSamlRequestBufferDetails() throws Exception {
      try {
         logger.log(Level.INFO, "Going to delete Saml certificate details from temporary table");
         SSOSAMLHandler.deleteStoredSAMLReqBufferDetails();
         logger.log(Level.INFO, "Saml certificate details has been cleaned up successfully");
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void cleanUpMFASessionBuffer() {
      try {
         logger.log(Level.INFO, "Clearing Expired MFA Session Transactions starts");
         SessionFactory.cleanSessionBuffer();
         logger.log(Level.INFO, "MFA Session Transaction details has been cleaned up successfully");
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void cleanUpPasswordSyncSessionState() {
      try {
         logger.log(Level.INFO, "Clearing Expired Password sync manual account linking session state");
         com.manageengine.adssp.server.util.CommonUtil.cleanOAuthSessionState();
         logger.log(Level.INFO, "Password sync manual account linking session state has been cleaned up successfully");
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in cleanUpPasswordSyncSessionState: " + var2.getMessage());
      }
   }
}
