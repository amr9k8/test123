package com.manageengine.adssp.server.audit;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.audit.BlockedUsersHistoryAuditReportHandler;
import com.manageengine.adssp.server.reports.tableoperations.MoveRecreateTableHandler;
import java.sql.Connection;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class AuditOperation {
   private static Logger logger = Logger.getLogger(AuditOperation.class.getName());
   public static final int TABLE_ROTATION_THRESHOLD = 500000;
   private String tableName;
   private static final ConcurrentHashMap<String, AuditOperation> AUDIT_INSTANCES = new ConcurrentHashMap<>();

   private AuditOperation(String tableName) {
      this.tableName = tableName;
   }

   public static AuditOperation getInstance(String tableName) {
      return AUDIT_INSTANCES.get(tableName);
   }

   public synchronized void addAudit(HashMap auditProps) {
      try {
         DataObject dO = DBUtil.getPersistence().constructDataObject();
         this.addAudit(auditProps, dO);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in addAudit method :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public synchronized void addAudit(HashMap auditProps, DataObject dataObject) {
      try {
         Row row = new Row(this.tableName);

         for (String key : auditProps.keySet()) {
            row.set(key, auditProps.get(key));
         }

         dataObject.addRow(row);
         DBUtil.getPersistence().update(dataObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in addAudit method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public synchronized Long addMFAReportsAudit(String tableName, JSONObject auditProps) {
      try {
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();
         Row r = new Row(tableName);
         String[] columnNames = JSONObject.getNames(auditProps);

         for (String columnName : columnNames) {
            r.set(columnName, auditProps.opt(columnName));
         }

         dataObject.addRow(r);
         DBUtil.getPersistence().add(dataObject);
         logger.log(Level.INFO, " Audit added successfully in table name : " + tableName);
         String auditKey = "SSPAuthenticatorAudit".equalsIgnoreCase(tableName) ? "AUTH_AUDIT_ID" : "AUDIT_ID";
         return (Long)r.get(auditKey);
      } catch (Exception var16) {
         if (tableName.contains("SSPAuthenticatorAudit")
            && auditProps.has("AUTHENTICATOR_ID")
            && auditProps.has("AUDIT_ID")
            && auditProps.has("AUTHENTICATOR_CONFIG_NAME")
            && auditProps.has("STATUS_TYPE")
            && auditProps.has("STATUS_MESSAGE")
            && auditProps.keySet().stream().allMatch(key -> {
               return auditProps.get(key) != null;
            })) {
            String lookupTableName = MFAAudit.getLastLookupTableNameFromMetatable("SSPAuthenticatorAudit");
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(lookupTableName));
            selectQuery.addSelectColumn(Column.getColumn(lookupTableName, "AUTH_AUDIT_ID", "AUTH_AUDIT_ID").maximum());
            RelationalAPI relAPI = null;
            Connection conn = null;
            DataSet resultSet = null;

            try {
               relAPI = RelationalAPI.getInstance();
               conn = relAPI.getConnection();
               resultSet = relAPI.executeQuery(selectQuery, conn);
               if (resultSet.next()) {
                  Long maxAuditId = resultSet.getAsLong(1);
                  DBUtil.addRows(lookupTableName, new JSONArray().put(auditProps.put("AUTH_AUDIT_ID", maxAuditId + 1L)));
                  logger.log(Level.INFO, " Audit added successfully in table :: " + lookupTableName);
               }
            } catch (Exception var14) {
               logger.log(Level.SEVERE, " Exception while table rotation audit ", (Throwable)var14);
            } finally {
               DBUtil.closeQuietly(conn, resultSet);
            }
         } else {
            logger.log(Level.SEVERE, "Exception in addMFAReportsAudit method :: " + var16.getMessage(), (Throwable)var16);
         }

         return null;
      }
   }

   public synchronized void checkAndRotateTable(Long currentTime) {
      try {
         if (ReportUtil.isAuditTableExist(this.tableName)) {
            String query = "SELECT COUNT(*) FROM " + this.tableName;
            int rowsCount = QueryUtil.getRowsCount(query);
            if (rowsCount >= 500000) {
               if (this.tableName.equalsIgnoreCase("SSPMFAAudit")) {
                  logger.log(Level.INFO, " MFA Access Audit table count :: " + rowsCount + " Rotation ignored.");
                  return;
               }

               if (this.tableName.equalsIgnoreCase("SSPAudit") && MFAAudit.isMigrationRunning()) {
                  logger.log(Level.INFO, "IDV migration is running in process so Rotation ignored.");
                  return;
               }

               if (this.tableName.equalsIgnoreCase("SSPAuthenticatorAudit")) {
                  logger.log(Level.INFO, " MFA Access Audit Tables going to be rotate.");
                  MoveRecreateTableHandler.getInstance().moveRecreateTable("SSPMFAAudit", currentTime);
                  MoveRecreateTableHandler.getInstance().moveRecreateTable(this.tableName, currentTime);
                  logger.log(Level.INFO, " MFA Access Audit Tables Rotation completed.");
               } else {
                  if (this.tableName.equalsIgnoreCase("SSPAppAccessDetails")) {
                     return;
                  }

                  if (this.tableName.equalsIgnoreCase("IDMFAppAccessAudit")) {
                     logger.log(Level.INFO, this.tableName + " App Access Audit Tables going to be rotate.");
                     Long auditTablePostfixName = System.currentTimeMillis();
                     MoveRecreateTableHandler.getInstance().moveRecreateTable(this.tableName, auditTablePostfixName);
                     MoveRecreateTableHandler.getInstance().moveRecreateTable("SSPAppAccessDetails", auditTablePostfixName);
                     logger.log(Level.INFO, this.tableName + " App Access Audit Tables Rotation completed.");
                  } else {
                     MoveRecreateTableHandler.getInstance().moveRecreateTable(this.tableName);
                  }
               }
            }
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in checkAndRotateTable method :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public synchronized void checkAndRotateTable() {
      this.checkAndRotateTable(System.currentTimeMillis());
   }

   public synchronized Boolean checkForBackUp() {
      try {
         String query = "SELECT COUNT(*) FROM " + this.tableName;
         int rowsCount = QueryUtil.getRowsCount(query);
         if (rowsCount >= 500000) {
            return true;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in checkForBackUp method", (Throwable)var3);
         return false;
      }

      return false;
   }

   public synchronized Boolean isAuditReportAvailable(String uniqueGenId) {
      return DBUtil.isRowExist(this.tableName, new Criteria(Column.getColumn(this.tableName, "UNIQUE_GENERATION_ID"), uniqueGenId, 0));
   }

   static {
      try {
         for (AuditOperation.AUDIT_TABLES auditTable : AuditOperation.AUDIT_TABLES.values()) {
            if (!AUDIT_INSTANCES.containsKey(auditTable.getName())) {
               AUDIT_INSTANCES.putIfAbsent(auditTable.getName(), new AuditOperation(auditTable.getName()));
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in static block in AuditOperation :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static enum AUDIT_TABLES {
      STEP_AUDIT("SSPSTEMailAudit", "TIME"),
      NOTIFICATION_AUDIT("SSPNotificationAudit", "TIME"),
      SSP_AUDIT("SSPAudit", "TIME"),
      USER_ATTEMPTS_AUDIT("SSPUserAttemptsAudit", "TIME"),
      BLOCKED_USER_HISTORY_AUDIT(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName(), "BLOCKED_TIME"),
      SSP_AUTHENTICATOR_AUDIT("SSPAuthenticatorAudit", "TIME"),
      SSP_MFA_ENROLLMENT_AUDIT("SSPMFAEnrollmentAudit", "TIME"),
      SSP_MFA_AUDIT("SSPMFAAudit", "TIME"),
      IDMF_APP_ACCESS_AUDIT("IDMFAppAccessAudit", "TIMESTAMP"),
      SSP_APP_ACCESS_AUDIT("SSPAppAccessDetails", "TIMESTAMP"),
      SSP_APP_USER_PROVISION_DETAILS("SSPAppUserProvisionDetails", "TIMESTAMP");

      private final String name;
      private final String timeColumn;

      private AUDIT_TABLES(String tableName, String timeColumn) {
         this.name = tableName;
         this.timeColumn = timeColumn;
      }

      public String getName() {
         return this.name;
      }

      public String getTimeColumn() {
         return this.timeColumn;
      }

      public static String getTimeColumn(String table) {
         for (AuditOperation.AUDIT_TABLES auditTable : values()) {
            if (auditTable.getName().equalsIgnoreCase(table)) {
               return auditTable.getTimeColumn();
            }
         }

         return null;
      }
   }
}
