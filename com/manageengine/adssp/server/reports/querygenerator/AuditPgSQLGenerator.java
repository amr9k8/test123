package com.manageengine.adssp.server.reports.querygenerator;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.FileReader;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.postgresql.copy.CopyManager;
import org.postgresql.core.BaseConnection;

public class AuditPgSQLGenerator extends AuditQueryGenerator {
   private StringBuffer subQuery = new StringBuffer();
   private static Logger logger = Logger.getLogger(AuditMsSQLGenerator.class.getName());

   @Override
   public String generateQuery(String reportType, JSONObject inputHash) throws Exception {
      String sqlQuery = "";
      if ("USER_ATTEMPTS".equalsIgnoreCase(reportType)) {
         sqlQuery = this.userAttemptsAuditQuery(reportType, inputHash);
      } else if ("NOTIFICATION".equalsIgnoreCase(reportType)) {
         sqlQuery = this.notifyAuditQuery(reportType, inputHash);
      } else if ("MFA_ENROLLMENT".equalsIgnoreCase(reportType)) {
         sqlQuery = this.MFAEnrollmentAuditQuery(reportType, inputHash);
      } else if ("MFA_USAGE".equalsIgnoreCase(reportType) || "BACKUP_CODE_USAGE".equalsIgnoreCase(reportType)) {
         sqlQuery = this.MFAUsageAuditQuery(reportType, inputHash);
      } else if ("APPLICATION_ACCESS".equalsIgnoreCase(reportType)) {
         sqlQuery = this.applicationAccessAuditQuery(reportType, inputHash);
      } else if ("USER_PROVISIONING".equalsIgnoreCase(reportType)) {
         sqlQuery = this.userProvisioningAuditQuery(reportType, inputHash);
      } else {
         sqlQuery = this.actionAuditQuery(reportType, inputHash);
      }

      logger.log(Level.INFO, sqlQuery);
      return sqlQuery;
   }

   @Override
   public String getPreviousAttemptQuery(String reportType) {
      String sqlQuery = "";
      if ("USER_ATTEMPTS".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getUserAttempts();
      } else if ("NOTIFICATION".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getNotifyAttempts();
      } else if ("MFA_ENROLLMENT".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getMFAEnrollmentAttempts();
      } else if ("MFA_USAGE".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getMFAUsageAttempts();
      } else if ("APPLICATION_ACCESS".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getApplicationAccessAttempts();
      } else if ("USER_PROVISIONING".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getUserProvisioningAttempts();
      } else {
         sqlQuery = this.getActionAttempts();
      }

      return sqlQuery;
   }

   public String MFAUsageAuditQuery(String reportType, JSONObject inputHash) {
      String sq = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         StringBuffer completeQuery = new StringBuffer();
         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0 && "BACKUP_CODE_USAGE".equalsIgnoreCase(reportType)) {
            completeQuery.append(
               "SELECT NAME, POLICY_NAME, AUDIT_TYPE_DISPLAY_NAME, MODULE_DISPLAY_NAME, ACCESS_MODE_DISPLAY_NAME, ACCESS_HOST_NAME, ACCESS_IP, ENROLLED_BY, ENROLLED_BY_DOMAIN_NAME, TIME as TIME, MAX(AUDIT_ID) AS AUDIT_ID, STATUS_MESSAGE FROM ("
            );
            completeQuery.append(this.subQuery);
            completeQuery.append(
               ") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.POLICY_NAME, groupQuery.AUDIT_TYPE_DISPLAY_NAME, groupQuery.MODULE_DISPLAY_NAME, groupQuery.ENROLLED_BY, groupQuery.ENROLLED_BY_DOMAIN_NAME, groupQuery.ACCESS_MODE_DISPLAY_NAME, groupQuery.ACCESS_HOST_NAME, groupQuery.ACCESS_IP, groupQuery.TIME, groupQuery.STATUS_MESSAGE"
            );
         } else if (118 == inputHash.optInt("REPORT_ID")) {
            completeQuery.append(
               "SELECT NAME, POLICY_NAME, MODULE_DISPLAY_NAME, ACCESS_MODE_DISPLAY_NAME, ACCESS_HOST_NAME, ACCESS_IP, AUTHENTICATOR_ID, AUTHENTICATOR_CONFIG_NAME, MAX(TIME) as TIME, MAX(AUDIT_ID) AS AUDIT_ID, COUNT(*) AS NO_OF_ATTEMPT FROM ("
            );
            completeQuery.append(this.subQuery);
            completeQuery.append(
               ") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.POLICY_NAME, groupQuery.MODULE_DISPLAY_NAME, groupQuery.ACCESS_MODE_DISPLAY_NAME, groupQuery.ACCESS_HOST_NAME, groupQuery.ACCESS_IP, groupQuery.AUTHENTICATOR_ID, groupQuery.AUTHENTICATOR_CONFIG_NAME"
            );
         } else {
            completeQuery.append(
               "SELECT NAME, POLICY_NAME, MODULE_DISPLAY_NAME, ACCESS_MODE_DISPLAY_NAME, BASE_TABLE :: text, ACCESS_HOST_NAME, ACCESS_IP, TIME as TIME, MAX(AUDIT_ID) AS AUDIT_ID, STATUS_MESSAGE, COUNT(*) AS NO_OF_ATTEMPT FROM ("
            );
            completeQuery.append(this.subQuery);
            completeQuery.append(
               ") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.POLICY_NAME, groupQuery.MODULE_DISPLAY_NAME, groupQuery.ACCESS_MODE_DISPLAY_NAME, groupQuery.ACCESS_HOST_NAME, groupQuery.ACCESS_IP,groupQuery.TIME, groupQuery.BASE_TABLE :: text, groupQuery.STATUS_MESSAGE"
            );
         }

         String sortColumn = inputHash.optString("SORT_COLUMN");
         if (!StringUtil.isEmpty(sortColumn)) {
            boolean ascending = inputHash.optBoolean("ASCENDING", true);
            sq = this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in MFAUsageAuditQuery method ::", (Throwable)var7);
      }

      return sq;
   }

   public String getMFAFailureReportStatusQuery(JSONObject reportData, String framedQuery, String auditIds) {
      StringBuffer statusQuery = new StringBuffer();

      try {
         statusQuery = new StringBuffer("SELECT AUDIT_ID, AUTHENTICATOR_ID, MAX(AUTH_FAILURE_TIME), STATUS_MESSAGE AS ERROR_MESSAGE FROM (");
         statusQuery.append((CharSequence)(reportData.optBoolean("EXPORT", false) ? framedQuery : this.subQuery));
         statusQuery.append(
            ") MFA_FAILURE_QUERY WHERE MFA_FAILURE_QUERY.AUDIT_ID IN (" + auditIds.toString() + ") GROUP BY AUDIT_ID, AUTHENTICATOR_ID, STATUS_MESSAGE"
         );
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getMFAUsageAuditStatusQuery method ::", (Throwable)var6);
      }

      return statusQuery.toString();
   }

   public String MFAEnrollmentAuditQuery(String reportType, JSONObject reportData) {
      String sq = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         this.subQuery.append(super.generateQuery(reportType, reportData));
         if (this.subQuery.length() > 0) {
            sq = this.getMFAEnrollmentAuditGroupByQuery(this.subQuery, reportData);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in MFAEnrollmentAuditQuery method ::", (Throwable)var5);
      }

      return sq;
   }

   public String actionAuditQuery(String reportType, JSONObject inputHash) {
      String sq = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0) {
            sq = this.getSSPActionGroupByQuery(this.subQuery, inputHash);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in actionAuditQuery method ::", (Throwable)var5);
      }

      return sq;
   }

   public String notifyAuditQuery(String reportType, JSONObject inputHash) {
      String sq = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         StringBuffer completeQuery = new StringBuffer();
         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0) {
            completeQuery.append(
               "SELECT ACTION_NAME,NOTIFICATION_CATEGORY, NOTIFICATION_TYPE, NAME, MAX(TIME) AS TIME, MAX(AUDIT_ID) AS AUDIT_ID, COUNT(*) as SENT_COUNT,SCHEDULE_NAME FROM ("
            );
            completeQuery.append(this.subQuery);
            completeQuery.append(") AS mainQuery");
            completeQuery.append(
               " GROUP BY mainQuery.ACTION_NAME, mainQuery.NOTIFICATION_TYPE, mainQuery.NAME,mainQuery.NOTIFICATION_CATEGORY, mainquery.SCHEDULE_NAME"
            );
            String sortColumn = (String)inputHash.get("SORT_COLUMN");
            if (sortColumn != null) {
               boolean ascending = (Boolean)inputHash.get("ASCENDING");
               sq = this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in notifyAuditQuery method ::", (Throwable)var7);
      }

      return sq;
   }

   public String getNotifyStatusQuery(JSONObject inputHash, String auditIds) {
      StringBuffer statusQuery = new StringBuffer();

      try {
         long fromTime = inputHash.optLong("FROM_TIME");
         long toTime = inputHash.optLong("TO_TIME");
         boolean isSSPSTEMAILAUDIT = inputHash.optBoolean("isSSPSTEMAILAUDIT");
         if (!isSSPSTEMAILAUDIT) {
            DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, "SSPNotificationAudit"));
            if (!dataObject.isEmpty()) {
               Iterator itr = dataObject.getRows("SSPMETATABLE");

               while (itr.hasNext()) {
                  Row row = (Row)itr.next();
                  String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
                  if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                     statusQuery.append(
                        "SELECT ERROR_MESSAGE, pgp_sym_decrypt(NOTIFICATION_SENT_TO, '"
                           + PersistenceInitializer.getConfigurationValue("ECTag")
                           + "') AS NOTIFICATION_SENT_TO, AUDIT_ID,ACTION_NAME FROM "
                           + lookUpTableName
                           + " WHERE AUDIT_ID IN ("
                           + auditIds
                           + ") UNION ALL "
                     );
                  }
               }
            }

            if (ReportUtil.isAuditTableExist("SSPNotificationAudit")) {
               statusQuery.append(
                  "SELECT ERROR_MESSAGE, pgp_sym_decrypt(NOTIFICATION_SENT_TO, '"
                     + PersistenceInitializer.getConfigurationValue("ECTag")
                     + "') AS NOTIFICATION_SENT_TO, AUDIT_ID,ACTION_NAME FROM SSPNotificationAudit WHERE AUDIT_ID IN ("
                     + auditIds
                     + ")"
               );
            }
         }

         if (isSSPSTEMAILAUDIT) {
            DataObject backUpObj = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, "SSPSTEMailAudit"));
            if (!backUpObj.isEmpty()) {
               Iterator Itr = backUpObj.getRows("SSPMETATABLE");

               while (Itr.hasNext()) {
                  Row row = (Row)Itr.next();
                  String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
                  if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                     if (statusQuery.length() > 0) {
                        statusQuery.append(" UNION ALL ");
                     }

                     statusQuery.append(
                        " SELECT ERROR_MESSAGE, pgp_sym_decrypt(NOTIFICATION_SENT_TO, '"
                           + PersistenceInitializer.getConfigurationValue("ECTag")
                           + "') AS NOTIFICATION_SENT_TO, AUDIT_ID,ACTION_NAME FROM "
                           + lookUpTableName
                           + " WHERE AUDIT_ID IN ("
                           + auditIds
                           + ")"
                     );
                  }
               }
            }

            if (ReportUtil.isAuditTableExist("SSPSTEMailAudit")) {
               if (statusQuery.length() > 0) {
                  statusQuery.append(" UNION ALL ");
               }

               statusQuery.append(
                  " SELECT ERROR_MESSAGE, pgp_sym_decrypt(NOTIFICATION_SENT_TO, '"
                     + PersistenceInitializer.getConfigurationValue("ECTag")
                     + "') AS NOTIFICATION_SENT_TO, AUDIT_ID,ACTION_NAME FROM SSPSTEMailAudit WHERE AUDIT_ID IN ("
                     + auditIds
                     + ")"
               );
            }

            backUpObj = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, "SSPNotificationAudit"));
            if (!backUpObj.isEmpty()) {
               Iterator Itr = backUpObj.getRows("SSPMETATABLE");

               while (Itr.hasNext()) {
                  Row row = (Row)Itr.next();
                  String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
                  if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                     if (statusQuery.length() > 0) {
                        statusQuery.append(" UNION ALL ");
                     }

                     statusQuery.append(
                        " SELECT ERROR_MESSAGE, pgp_sym_decrypt(NOTIFICATION_SENT_TO, '"
                           + PersistenceInitializer.getConfigurationValue("ECTag")
                           + "') AS NOTIFICATION_SENT_TO, AUDIT_ID,ACTION_NAME FROM "
                           + lookUpTableName
                           + " WHERE AUDIT_ID IN ("
                           + auditIds
                           + ")"
                     );
                  }
               }
            }

            if (ReportUtil.isAuditTableExist("SSPNotificationAudit")) {
               if (statusQuery.length() > 0) {
                  statusQuery.append(" UNION ALL ");
               }

               statusQuery.append(
                  " SELECT ERROR_MESSAGE, pgp_sym_decrypt(NOTIFICATION_SENT_TO, '"
                     + PersistenceInitializer.getConfigurationValue("ECTag")
                     + "') AS NOTIFICATION_SENT_TO, AUDIT_ID,ACTION_NAME FROM SSPNotificationAudit WHERE AUDIT_ID IN ("
                     + auditIds
                     + ")"
               );
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in getNotifyStatusQuery method ::", (Throwable)var13);
      }

      return statusQuery.toString();
   }

   @Override
   public void getStatusMessage(String framedQuery, Map statusMap, String actionType, JSONObject inputHash) {
      Connection connection = null;
      Statement statement = null;
      ResultSet resultSetObj = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         statement = connection.createStatement();
         if (framedQuery != null && !framedQuery.equals("")) {
            StringBuffer auditIds = new StringBuffer();
            resultSetObj = QueryUtil.executeQuery("Getting value from tables", statement, framedQuery, false);

            while (resultSetObj.next()) {
               Long auditId = null;

               try {
                  if (auditIds.length() > 0) {
                     auditIds.append(", ");
                  }

                  auditId = resultSetObj.getLong("AUDIT_ID");
                  auditIds.append(auditId);
               } catch (SQLException var23) {
                  logger.log(Level.INFO, "SQL Exception occured while iterating result set objects....." + var23.getMessage());
               }
            }

            String statusQuery = "";
            if (auditIds.length() > 0) {
               if (actionType.equalsIgnoreCase("NOTIFICATION")) {
                  statusQuery = this.getNotifyStatusQuery(inputHash, auditIds.toString());
               } else if ("MFA_ENROLLMENT".equalsIgnoreCase(actionType)) {
                  statusQuery = this.getMFAEnrollmentAuditStatusQuery("SSPMFAEnrollmentAudit", inputHash, auditIds.toString());
               } else if ("MFA_USAGE".equalsIgnoreCase(actionType) && 118 == inputHash.optInt("REPORT_ID")) {
                  statusQuery = this.getMFAFailureReportStatusQuery(inputHash, framedQuery, auditIds.toString());
                  resultSetObj = QueryUtil.executeQuery("Getting MFA Verification failure value from tables", statement, statusQuery);

                  while (resultSetObj.next()) {
                     String errorMsgValue = resultSetObj.getString("ERROR_MESSAGE");
                     String authId = resultSetObj.getString("AUTHENTICATOR_ID");
                     String auditId = resultSetObj.getString("AUDIT_ID");
                     if (statusMap.containsKey(auditId)) {
                        JSONObject auditStatus = (JSONObject)statusMap.get(auditId);
                        auditStatus.put(authId, errorMsgValue);
                     } else {
                        JSONObject auditStatus = new JSONObject();
                        auditStatus.put(authId, errorMsgValue);
                        statusMap.put(auditId, auditStatus);
                     }
                  }
               } else if ("MFA_USAGE".equalsIgnoreCase(actionType)) {
                  statusQuery = this.getMFAUsageAuditStatusQuery("SSPMFAAudit", inputHash, auditIds.toString());
               } else if ("APPLICATION_ACCESS".equalsIgnoreCase(actionType)) {
                  statusQuery = this.getApplicationAccessStatusQuery(inputHash, auditIds.toString());
               } else if ("USER_PROVISIONING".equalsIgnoreCase(actionType)) {
                  statusQuery = this.getUserProvisioningStatusQuery(inputHash, auditIds.toString());
               } else if ("BACKUP_CODE_USAGE".equalsIgnoreCase(actionType)) {
                  statusQuery = "";
               } else {
                  statusQuery = this.getAuditStatusQuery(
                     "USER_ATTEMPTS".equalsIgnoreCase(actionType) ? "SSPUserAttemptsAudit" : "SSPAudit", inputHash, auditIds.toString()
                  );
               }
            }

            if (statusQuery != null && !statusQuery.equals("") && statusMap.isEmpty()) {
               resultSetObj = QueryUtil.executeQuery("Getting value from tables", statement, statusQuery);

               while (resultSetObj.next()) {
                  ArrayList statusList = new ArrayList();
                  int statusValue = 1;
                  Long auditIdValue = 0L;
                  String errorMsgValue = "";
                  String notificationSentTo = "";
                  JSONObject notifyType = new JSONObject();

                  try {
                     if (actionType.equalsIgnoreCase("NOTIFICATION")) {
                        errorMsgValue = resultSetObj.getString("ERROR_MESSAGE");
                        notificationSentTo = resultSetObj.getObject("NOTIFICATION_SENT_TO") != null ? resultSetObj.getString("NOTIFICATION_SENT_TO") : "-";
                        auditIdValue = resultSetObj.getLong("AUDIT_ID");
                        if (statusMap.get(auditIdValue) != null) {
                           notifyType = (JSONObject)statusMap.get(auditIdValue);
                        }

                        notifyType.put(resultSetObj.getString("ACTION_NAME"), new JSONArray().put(errorMsgValue).put(notificationSentTo));
                        statusMap.put(auditIdValue, notifyType);
                     } else {
                        errorMsgValue = resultSetObj.getString("ERROR_MESSAGE");
                        statusList.add(errorMsgValue);
                        if (actionType.equalsIgnoreCase("SSP_ACTION")
                           || actionType.equalsIgnoreCase("USER_ATTEMPTS")
                           || "MFA_ENROLLMENT".equalsIgnoreCase(actionType)
                           || "MFA_USAGE".equalsIgnoreCase(actionType)) {
                           statusValue = resultSetObj.getInt("STATUS");
                           statusList.add(statusValue);
                        } else if (actionType.equalsIgnoreCase("APPLICATION_ACCESS") || actionType.equalsIgnoreCase("USER_PROVISIONING")) {
                           statusList.add(resultSetObj.getBoolean("STATUS"));
                        }

                        auditIdValue = resultSetObj.getLong("AUDIT_ID");
                        statusMap.put(auditIdValue, statusList);
                     }
                  } catch (SQLException var24) {
                     logger.log(Level.INFO, "SQL Exception occured while iterating result set objects....." + var24.getMessage());
                  }
               }
            }
         }
      } catch (Exception var25) {
         logger.log(Level.SEVERE, "Exception in getStatusMessage method ::", (Throwable)var25);
      } finally {
         DBUtil.closeQuietly(connection, resultSetObj, statement);
      }
   }

   private String getActionAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer("SELECT LOGIN_ID, ERROR_MESSAGE, USER_ID, HOST, IP, STATUS, TIME from ( ")
            .append(this.subQuery)
            .append(
               " AND TYPE= ? )  PRETIMETEMP where PRETIMETEMP.LOGIN_ID=? AND PRETIMETEMP.USER_ID = ? AND PRETIMETEMP.HOST =? AND PRETIMETEMP.IP =? ORDER BY TIME DESC"
            );
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getActionAttempts method ::", (Throwable)var3);
      }

      return sq != null ? sq.toString() : null;
   }

   private String getMFAEnrollmentAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer("SELECT NAME, STATUS_MESSAGE  AS ERROR_MESSAGE, STATUS_TYPE AS STATUS,  TIME from ( ")
            .append(this.subQuery)
            .append(") RESULT_QUERY  WHERE (")
            .append(
               " RESULT_QUERY.NAME = ?  AND RESULT_QUERY.AUTHENTICATOR_CONFIG_NAME = ?  AND RESULT_QUERY.ACCESS_MODE_DISPLAY_NAME = ?   AND RESULT_QUERY.ACCESS_HOST_NAME =? AND RESULT_QUERY.MODULE_DISPLAY_NAME =? AND RESULT_QUERY.ACCESS_IP =? ) ORDER BY TIME DESC, STATUS DESC"
            );
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception in getMFAEnrollmentAttempts ", (Throwable)var3);
      }

      return sq != null ? sq.toString() : null;
   }

   private String getMFAUsageAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer("SELECT NAME, STATUS_MESSAGE  AS ERROR_MESSAGE, STATUS_TYPE AS STATUS,  AUTH_FAILURE_TIME AS TIME from ( ")
            .append(this.subQuery)
            .append(") RESULT_QUERY WHERE ")
            .append(
               " ( RESULT_QUERY.NAME = ?  AND RESULT_QUERY.AUTHENTICATOR_CONFIG_NAME = ?  AND RESULT_QUERY.ACCESS_MODE_DISPLAY_NAME = ?   AND RESULT_QUERY.ACCESS_HOST_NAME =? AND RESULT_QUERY.MODULE_DISPLAY_NAME =? AND RESULT_QUERY.ACCESS_IP =? ) ORDER BY TIME DESC, STATUS DESC"
            );
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception in getMFAUsageAttempts ", (Throwable)var3);
      }

      return sq != null ? sq.toString() : null;
   }

   private String getNotifyAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer("SELECT AUDIT_ID, ERROR_MESSAGE, NOTIFICATION_SENT_TO, TIME, ACTION_NAME,NOTIFICATION_CATEGORY, SCHEDULE_NAME from ( ")
            .append(this.subQuery)
            .append(
               ")  PRETIMETEMP WHERE  ACTION_NAME =? AND NOTIFICATION_TYPE = ? AND LOWER(NAME) =LOWER(?) AND SCHEDULE_NAME=? AND NOTIFICATION_CATEGORY=? ORDER BY TIME DESC"
            );
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getNotifyAttempts method ::", (Throwable)var3);
      }

      return sq != null ? sq.toString() : null;
   }

   private String getUserAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer("SELECT AUDIT_ID, LOGIN_NAME, DOMAIN_NAME, POLICY_NAME, CA_RULE_NAME, ERROR_MESSAGE, HOST, IP, STATUS, TIME from ( ")
            .append(this.subQuery)
            .append(
               " )  PRETIMETEMP where PRETIMETEMP.TYPE = ? AND LOWER(PRETIMETEMP.LOGIN_NAME)=? AND PRETIMETEMP.DOMAIN_NAME = ? AND PRETIMETEMP.HOST =? AND PRETIMETEMP.IP =? AND PRETIMETEMP.POLICY_NAME =? AND PRETIMETEMP.CA_RULE_NAME =?  ORDER BY TIME DESC"
            );
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getUserAttempts method ::", (Throwable)var3);
      }

      return sq != null ? sq.toString() : null;
   }

   private String getApplicationAccessAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer(
               "SELECT AUDIT_ID, NAME, DOMAIN_NAME, POLICY_NAME, APPLICATION_NAME, MODULE, ERROR_MESSAGE, HOST, IP, ACCESS_STATUS as STATUS, TIME from ( "
            )
            .append(this.subQuery)
            .append(
               ")  RESULT_QUERY where RESULT_QUERY.NAME=? AND RESULT_QUERY.POLICY_NAME =? AND RESULT_QUERY.APPLICATION_NAME =? AND RESULT_QUERY.MODULE =? AND RESULT_QUERY.HOST =? AND RESULT_QUERY.IS_IDP_INITIATED=? AND RESULT_QUERY.IP=? ORDER BY TIME DESC"
            );
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getApplicationAccessAttempts method :: " + var3.getMessage(), (Throwable)var3);
      }

      return sq != null ? sq.toString() : null;
   }

   private String getUserProvisioningAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer(
               "SELECT AUDIT_ID, NAME, DOMAIN_NAME, POLICY_NAME, APPLICATION_NAME, PROVISION_OPERATION, ERROR_MESSAGE, HOST, IP, IS_SUCCESS as STATUS, TIME from ( "
            )
            .append(this.subQuery)
            .append(
               ")  RESULT_QUERY where RESULT_QUERY.NAME=? AND RESULT_QUERY.POLICY_NAME =? AND RESULT_QUERY.APPLICATION_NAME =? AND RESULT_QUERY.HOST =? AND RESULT_QUERY.IP=? ORDER BY TIME DESC"
            );
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getUserProvisioningAttempts method :: " + var3.getMessage(), (Throwable)var3);
      }

      return sq != null ? sq.toString() : null;
   }

   @Override
   public String getCountQuery(Map countQueryMap) {
      String cntQuery = "";

      try {
         cntQuery = super.getCountQuery(countQueryMap);
         if (!cntQuery.equals("")) {
            String reportType = (String)countQueryMap.get("reportType");
            if (reportType.equalsIgnoreCase("'MFA_VERIFICATION_FAILURE'")) {
               cntQuery = "select count(*) from (" + cntQuery + ") as count_table";
            } else {
               cntQuery = "select user_id from (" + cntQuery + ") as number_attempts group by user_id";
               cntQuery = "select count(user_id) from (" + cntQuery + ") as count_table";
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in getCountQuery method ::", (Throwable)var4);
      }

      return cntQuery;
   }

   @Override
   public String getNavigationQuery(String query, int numOfObjects, int startIndex, String sortColumn) {
      int endIndex = startIndex + numOfObjects;
      String sorting = "";
      if (query.toLowerCase().indexOf("desc") != -1) {
         sorting = "DESC";
      }

      if (sortColumn.equalsIgnoreCase("TIME")) {
         sortColumn = "MAX(TIME)";
      } else if (sortColumn.equalsIgnoreCase("NO_OF_ATTEMPT") || sortColumn.equalsIgnoreCase("SENT_COUNT")) {
         sortColumn = "COUNT(*)";
      }

      query = query.replaceFirst("SELECT ", "SELECT ROW_NUMBER() OVER (ORDER BY " + sortColumn + " " + sorting + ") AS ROWNUM, ");
      return "SELECT * FROM (" + query + " LIMIT " + endIndex + ") AS limitQuery WHERE limitQuery.ROWNUM BETWEEN " + (startIndex + 1) + " AND " + endIndex;
   }

   @Override
   public String moveOrRenameQuery(String tableName, String newTableName) {
      return "ALTER TABLE " + tableName + " RENAME TO " + newTableName + "; ";
   }

   @Override
   public String getColumnExistQuery(String tableName, String columnName) {
      return "SELECT * FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME ILIKE '" + tableName + "' AND COLUMN_NAME ILIKE '" + columnName + "';";
   }

   public String createTableQuery(String tableName, String newFKName) {
      String createQuery = "";
      if (tableName.equalsIgnoreCase("SSPAudit")) {
         createQuery = "CREATE TABLE SSPAudit (LOGIN_ID bigint NOT NULL default '0', HOST CITEXT default NULL, CONSTRAINT SSPAUDIT_HOST_C CHECK(length(HOST::TEXT)<=255), IP CITEXT default NULL, CONSTRAINT SSPAUDIT_IP_C CHECK(length(IP::TEXT)<=100) , USER_ID bigint NOT NULL default '0', TIME bigint default '0', TYPE CITEXT default NULL, CONSTRAINT SSPAUDIT_TYPE_C CHECK(length(TYPE::TEXT)<=100) , STATUS int NOT NULL default '0', ERROR_MESSAGE CITEXT , CONSTRAINT SSPAUDIT_ERROR_MESSAGE_C CHECK(length(ERROR_MESSAGE::TEXT)<=2000), ACCESS_MODE CITEXT , CONSTRAINT SSPAUDIT_ACCESS_MODE_C CHECK(length(ACCESS_MODE::TEXT)<=20) , AUDIT_ID bigint NOT NULL, PRIMARY KEY  (AUDIT_ID), CONSTRAINT "
            + newFKName
            + " FOREIGN KEY (LOGIN_ID) REFERENCES AaaLogin (LOGIN_ID) ON DELETE CASCADE);";
         createQuery = createQuery + "CREATE INDEX HOSTIndex ON SSPAudit(HOST); CREATE INDEX IPIndex ON SSPAudit(IP);";
         createQuery = createQuery + "CREATE INDEX " + this.getFKIndexName(newFKName) + " ON SSPAudit(LOGIN_ID);";
      } else if (tableName.equalsIgnoreCase("SSPNotificationAudit")) {
         createQuery = "CREATE TABLE SSPNotificationAudit (NAME CITEXT default NULL,CONSTRAINT SSPNotificationAudit_NAME_C CHECK(length(NAME::TEXT)<=50), DOMAIN_NAME CITEXT default NULL,CONSTRAINT SSPNotificationAudit_DOMAIN_NAME_C CHECK(length(DOMAIN_NAME::TEXT)<=250), NOTIFICATION_TYPE CITEXT NOT NULL,CONSTRAINT SSPNotificationAudit_NOTIFICATION_TYPE_C CHECK(length(NOTIFICATION_TYPE::TEXT)<=200), ACTION_NAME CITEXT NOT NULL,CONSTRAINT SSPNotificationAudit_ACTION_NAME_C CHECK(length(ACTION_NAME::TEXT)<=200), TIME bigint default '0', DELIVERED_TIME bigint NOT NULL default '0', ERROR_MESSAGE CITEXT,CONSTRAINT SSPNotificationAudit_ERROR_MESSAGE_C CHECK(length(ERROR_MESSAGE::TEXT)<=2000), AUDIT_ID bigint NOT NULL, PRIMARY KEY  (AUDIT_ID));";
         createQuery = createQuery
            + "CREATE INDEX NAMEIndex ON SSPNotificationAudit(NAME);CREATE INDEX DOMAIN_NAMEIndex ON SSPNotificationAudit(DOMAIN_NAME);CREATE INDEX NOTIFICATION_TYPEIndex ON SSPNotificationAudit(NOTIFICATION_TYPE);CREATE INDEX ACTION_NAMEIndex ON SSPNotificationAudit(ACTION_NAME)";
      } else if (tableName.equalsIgnoreCase("SSPSTEMailAudit")) {
         createQuery = "CREATE TABLE SSPSTEMailAudit (AUDIT_ID bigint NOT NULL, USER_UNIQUE_ID bigint NOT NULL, OBJECT_GUID CITEXT,CONSTRAINT SSPSTEMailAudit_OBJECT_GUID_C CHECK(length(OBJECT_GUID::TEXT)<=2000), NAME CITEXT NOT NULL, CONSTRAINT SSPSTEMailAudit_NAME_C CHECK(length(NAME::TEXT)<=255), DOMAIN_NAME CITEXT, CONSTRAINT SSPSTEMailAudit_DOMAIN_NAME_C CHECK(length(DOMAIN_NAME::TEXT)<=2000), NOTIFICATION_TYPE CITEXT, CONSTRAINT SSPSTEMailAudit_NOTIFICATION_TYPE_C CHECK(length(NOTIFICATION_TYPE::TEXT)<=255), ACTION_NAME CITEXT, CONSTRAINT SSPSTEMailAudit_ACTION_NAME_C CHECK(length(ACTION_NAME::TEXT)<=255), TIME bigint NOT NULL default '-1', DELIVERED_TIME bigint NOT NULL default '-1', STATUS int NOT NULL, ERROR_MESSAGE CITEXT, CONSTRAINT SSPSTEMailAudit_ERROR_MESSAGE_C CHECK(length(ERROR_MESSAGE::TEXT)<=2000), PRIMARY KEY  (AUDIT_ID), CONSTRAINT "
            + newFKName
            + " FOREIGN KEY (USER_UNIQUE_ID) REFERENCES sspstedeliverystatus (USER_UNIQUE_ID) ON DELETE CASCADE)";
      } else if (tableName.equalsIgnoreCase("SSPUserAttemptsAudit")) {
         createQuery = "CREATE TABLE SSPUserAttemptsAudit (LOGIN_NAME CITEXT NOT NULL, CONSTRAINT SSPUserAttemptsAudit_LOGIN_NAME_C CHECK(length(LOGIN_NAME::TEXT)<=255), DOMAIN_NAME CITEXT default NULL, CONSTRAINT SSPUserAttemptsAudit_DOMAIN_NAME_C CHECK(length(DOMAIN_NAME::TEXT)<=250), HOST CITEXT default NULL, CONSTRAINT SSPUserAttemptsAudit_HOST_C CHECK(length(HOST::TEXT)<=255), IP CITEXT default NULL, CONSTRAINT SSPUserAttemptsAudit_IP_C CHECK(length(IP::TEXT)<=100), POLICY_NAME CITEXT default NULL, CONSTRAINT SSPUserAttemptsAudit_POLICY_NAME_C CHECK(length(POLICY_NAME::TEXT)<=250), CA_RULE_NAME CITEXT default NULL, CONSTRAINT SSPUserAttemptsAudit_CA_RULE_NAME_C CHECK(length(CA_RULE_NAME::TEXT)<=250), TIME bigint default '0', TYPE CITEXT default NULL, CONSTRAINT SSPUserAttemptsAudit_TYPE_C CHECK(length(TYPE::TEXT)<=100), STATUS int NOT NULL default '0', ERROR_MESSAGE CITEXT, CONSTRAINT SSPUserAttemptsAudit_ERROR_MESSAGE_C CHECK(length(ERROR_MESSAGE::TEXT)<=2000), ACCESS_MODE CITEXT, CONSTRAINT SSPUserAttemptsAudit_ACCESS_MODE_C CHECK(length(ACCESS_MODE::TEXT)<=20), AUDIT_ID bigint, PRIMARY KEY  (AUDIT_ID));";
         createQuery = createQuery + "CREATE INDEX LOGIN_NAMEIndex ON " + tableName + "(LOGIN_NAME);CREATE INDEX TYPEIndex ON " + tableName + "(TYPE);";
      }

      logger.log(Level.INFO, "creating table for ..." + tableName + " & qry is :::" + createQuery);
      return createQuery;
   }

   public String getActionSubQuery(String baseTable, String auditType, long fromTime, long toTime) {
      StringBuffer sql = null;

      try {
         sql = new StringBuffer("SELECT PERCENT AaaLogin.DOMAINNAME as DOMAIN_NAME, AaaLogin.NAME, ")
            .append(baseTable)
            .append(".LOGIN_ID, ")
            .append(baseTable)
            .append(".USER_ID, HOST, IP, TYPE, TIME AS TIME, AUDIT_ID FROM ")
            .append(baseTable)
            .append(" INNER JOIN AaaLogin ON (")
            .append(baseTable)
            .append(".USER_ID = AaaLogin.USER_ID) WHERE TIME BETWEEN ")
            .append(fromTime)
            .append(" AND ")
            .append(toTime)
            .append(" AND ( TYPE = '")
            .append(auditType)
            .append("' LIMIT 100)");
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getActionSubQuery method ::", (Throwable)var9);
      }

      return sql != null ? sql.toString() : null;
   }

   public String getNotifySubQuery(String baseTable, long fromTime, long toTime) {
      StringBuffer sql = null;

      try {
         sql = new StringBuffer("SELECT ")
            .append(baseTable)
            .append(".AUDIT_ID, ")
            .append(baseTable)
            .append(".DOMAIN_NAME, ")
            .append(baseTable)
            .append(".ERROR_MESSAGE, ")
            .append(baseTable)
            .append(".TIME, ")
            .append(baseTable)
            .append(".NOTIFICATION_TYPE, ")
            .append(baseTable)
            .append(".ACTION_NAME, ")
            .append(baseTable)
            .append(".NAME FROM ")
            .append(baseTable)
            .append(" WHERE TIME BETWEEN ")
            .append(fromTime)
            .append(" AND ")
            .append(toTime)
            .append(" ");
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getNotifySubQuery method ::", (Throwable)var8);
      }

      return sql != null ? sql.toString() : null;
   }

   public String getFKIndexName(String name) {
      name = String.valueOf(name.hashCode()).replace("-", "_");
      return "IDX_" + name;
   }

   public String userAttemptsAuditQuery(String reportType, JSONObject inputHash) {
      String sq = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         new StringBuffer();
         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0) {
            sq = this.getUserAttemptsGroupByQuery(this.subQuery, inputHash);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in userAttemptsAuditQuery method ::", (Throwable)var5);
      }

      return sq;
   }

   public String applicationAccessAuditQuery(String reportType, JSONObject inputHash) {
      String selectQuery = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0) {
            selectQuery = this.getApplicationAccessAuditGroupByQuery(this.subQuery, inputHash);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in applicationAccessAuditQuery method :: " + var5.getMessage(), (Throwable)var5);
      }

      return selectQuery;
   }

   public String userProvisioningAuditQuery(String reportType, JSONObject inputHash) {
      String selectQuery = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0) {
            selectQuery = this.getUserProvisionAuditGroupByQuery(this.subQuery, inputHash);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in userProvisioningAuditQuery method :: " + var5.getMessage(), (Throwable)var5);
      }

      return selectQuery;
   }

   public static void dumpFile(Connection con, String filePath, String tableName) {
      FileReader fileReader = null;

      try {
         CopyManager copyManager = new CopyManager((BaseConnection)con);
         fileReader = new FileReader(filePath);
         String sql = "copy " + tableName + " from STDIN with delimiter as '\t'";
         Long recordCount = copyManager.copyIn(sql, fileReader);
         logger.log(Level.FINER, "Loaded {0} rows to Table {1}", new Object[]{new Long(recordCount), tableName});
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in dumpFile method ::", (Throwable)var15);
      } finally {
         try {
            if (fileReader != null) {
               fileReader.close();
            }
         } catch (Exception var14) {
            FileReader var17 = null;
            logger.log(Level.SEVERE, "Exception in dumpFile method  finally block ::", (Throwable)var14);
         }
      }
   }
}
