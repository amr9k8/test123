package com.manageengine.adssp.server.reports.querygenerator;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.StringUtil;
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

public class AuditMySQL5Generator extends AuditQueryGenerator {
   private StringBuffer subQuery = new StringBuffer();
   private static Logger logger = Logger.getLogger(AuditMySQL5Generator.class.getName());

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

   public String actionAuditQuery(String reportType, JSONObject inputHash) {
      String sq = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         StringBuffer completeQuery = new StringBuffer();
         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0) {
            completeQuery.append(
               "SELECT LOGIN_ID, USER_ID, NAME, ERROR_MESSAGE, HOST, IP, TYPE, STATUS, MAX(TIME) as TIME, MAX(AUDIT_ID) AS AUDIT_ID, COUNT(*) as NO_OF_ATTEMPT from ( SELECT * FROM( "
            );
            completeQuery.append(this.subQuery);
            completeQuery.append(")TEMP1 ORDER BY TIME DESC ) TEMP GROUP BY TEMP.TYPE,TEMP.NAME, TEMP.IP, TEMP.LOGIN_ID, TEMP.USER_ID,TEMP.HOST");
            String sortColumn = inputHash.optString("SORT_COLUMN");
            if (!StringUtil.isEmpty(sortColumn)) {
               boolean ascending = inputHash.optBoolean("ASCENDING");
               sq = this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in  actionAuditQuery ::", (Throwable)var7);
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
               "SELECT ERROR_MESSAGE, COALESCE(NOTIFICATION_SENT_TO, '-') AS NOTIFICATION_SENT_TO, MAX(TIME) as TIME,MAX(AUDIT_ID) AS AUDIT_ID, COUNT(*) as SENT_COUNT,SCHEDULE_NAME, ACTION_NAME,NOTIFICATION_CATEGORY, NAME, NOTIFICATION_TYPE from ("
            );
            completeQuery.append(this.subQuery);
            completeQuery.append(" ORDER BY TIME DESC ) TEMP ");
            completeQuery.append(" GROUP BY TEMP.ACTION_NAME,TEMP.NOTIFICATION_TYPE,TEMP.NAME,TEMP.SCHEDULE_NAME,TEMP.NOTIFICATION_CATEGORY");
            String sortColumn = inputHash.optString("SORT_COLUMN");
            if (!StringUtil.isEmpty(sortColumn)) {
               boolean ascending = inputHash.optBoolean("ASCENDING");
               sq = this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, " Exception in notifyAuditQuery ::", (Throwable)var7);
      }

      return sq;
   }

   public String userAttemptsAuditQuery(String reportType, JSONObject inputHash) {
      String sq = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         StringBuffer completeQuery = new StringBuffer();
         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0) {
            completeQuery.append(
               "SELECT LOGIN_NAME, DOMAIN_NAME, POLICY_NAME, CA_RULE_NAME, HOST, IP, MAX(TIME) as TIME, TYPE, STATUS, ERROR_MESSAGE, MAX(AUDIT_ID) AS AUDIT_ID, COUNT(*) as NO_OF_ATTEMPT from ("
            );
            completeQuery.append(this.subQuery);
            completeQuery.append(
               " ORDER BY TIME DESC ) TEMP GROUP BY TEMP.TYPE, TEMP.LOGIN_NAME, TEMP.IP, TEMP.DOMAIN_NAME, TEMP.POLICY_NAME, TEMP.CA_RULE_NAME, TEMP.HOST"
            );
            String sortColumn = inputHash.optString("SORT_COLUMN", "TIME");
            boolean ascending = inputHash.optBoolean("ASCENDING", true);
            sq = this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in  userAttemptsAuditQuery", (Throwable)var7);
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

   public String MFAEnrollmentAuditQuery(String reportType, JSONObject inputHash) {
      String sq = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0) {
            sq = this.getMFAEnrollmentAuditGroupByQuery(this.subQuery, inputHash);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in MFAEnrollmentAuditQuery ::", (Throwable)var5);
      }

      return sq;
   }

   public String MFAUsageAuditQuery(String reportType, JSONObject inputHash) {
      String sq = null;

      try {
         if (this.subQuery.length() > 0) {
            this.subQuery = new StringBuffer();
         }

         this.subQuery.append(super.generateQuery(reportType, inputHash));
         if (this.subQuery.length() > 0) {
            sq = this.getMFAUsageGroupByQuery(reportType, this.subQuery, inputHash);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in MFAUsageAuditQuery ::", (Throwable)var5);
      }

      return sq;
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
         if (!StringUtil.isEmpty(framedQuery)) {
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
                  logger.log(Level.INFO, "MFA Failure statuse message query : " + statusQuery);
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
               } else if ("BACKUP_CODE_USAGE".equalsIgnoreCase(actionType)) {
                  statusQuery = "";
               } else if ("APPLICATION_ACCESS".equalsIgnoreCase(actionType)) {
                  statusQuery = this.getApplicationAccessStatusQuery(inputHash, auditIds.toString());
               } else if ("USER_PROVISIONING".equalsIgnoreCase(actionType)) {
                  statusQuery = this.getUserProvisioningStatusQuery(inputHash, auditIds.toString());
               } else {
                  statusQuery = this.getAuditStatusQuery(
                     "USER_ATTEMPTS".equalsIgnoreCase(actionType) ? "SSPUserAttemptsAudit" : "SSPAudit", inputHash, auditIds.toString()
                  );
               }
            }

            if (!StringUtil.isEmpty(statusQuery) && statusMap.isEmpty()) {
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
                        "SELECT ERROR_MESSAGE, AES_DECRYPT(NOTIFICATION_SENT_TO, '"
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
                  "SELECT ERROR_MESSAGE, AES_DECRYPT(NOTIFICATION_SENT_TO, '"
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
                        " SELECT ERROR_MESSAGE, AES_DECRYPT(NOTIFICATION_SENT_TO, '"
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
                  " SELECT ERROR_MESSAGE, AES_DECRYPT(NOTIFICATION_SENT_TO, '"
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
                        " SELECT ERROR_MESSAGE, AES_DECRYPT(NOTIFICATION_SENT_TO, '"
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
                  " SELECT ERROR_MESSAGE, AES_DECRYPT(NOTIFICATION_SENT_TO, '"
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

   public String getMFAFailureReportStatusQuery(JSONObject reportData, String framedQuery, String auditIds) {
      StringBuffer statusQuery = new StringBuffer();

      try {
         statusQuery = new StringBuffer("SELECT AUDIT_ID, AUTHENTICATOR_ID, MAX(AUTH_FAILURE_TIME), STATUS_MESSAGE AS ERROR_MESSAGE FROM (");
         statusQuery.append((CharSequence)(reportData.optBoolean("EXPORT", false) ? framedQuery : this.subQuery));
         statusQuery.append(
            ") MFA_FAILURE_QUERY WHERE MFA_FAILURE_QUERY.AUDIT_ID IN (" + auditIds.toString() + ") GROUP BY AUDIT_ID, AUTHENTICATOR_ID, STATUS_MESSAGE"
         );
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getMFAFailureReportStatusQuery method ::", (Throwable)var6);
      }

      return statusQuery.toString();
   }

   private String getActionAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer("SELECT LOGIN_ID, ERROR_MESSAGE, USER_ID, HOST, IP, STATUS, TIME from ( ")
            .append(this.subQuery)
            .append(
               "AND TYPE= ? )  PRETIMETEMP where PRETIMETEMP.LOGIN_ID=? AND PRETIMETEMP.USER_ID = ? AND PRETIMETEMP.HOST =? AND PRETIMETEMP.IP =? ORDER BY TIME DESC"
            );
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return sq != null ? sq.toString() : null;
   }

   private String getNotifyAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer("SELECT AUDIT_ID, ERROR_MESSAGE, NOTIFICATION_SENT_TO, TIME, ACTION_NAME,NOTIFICATION_CATEGORY, SCHEDULE_NAME from ( ")
            .append(this.subQuery)
            .append(
               ")  PRETIMETEMP WHERE  ACTION_NAME =? AND NOTIFICATION_TYPE = ?  AND LOWER(NAME) =LOWER(?) AND SCHEDULE_NAME = ? AND NOTIFICATION_CATEGORY = ? "
            )
            .append(" ORDER BY TIME DESC");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getNotifyAttempts ", (Throwable)var3);
      }

      return sq != null ? sq.toString() : null;
   }

   private String getUserAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer("SELECT AUDIT_ID, LOGIN_NAME, DOMAIN_NAME, POLICY_NAME, CA_RULE_NAME, ERROR_MESSAGE, HOST, IP, STATUS, TIME from ( ")
            .append(this.subQuery)
            .append(
               ")  PRETIMETEMP where TYPE= ? AND LOWER(PRETIMETEMP.LOGIN_NAME)=? AND PRETIMETEMP.DOMAIN_NAME = ? AND PRETIMETEMP.HOST =? AND PRETIMETEMP.IP =? AND PRETIMETEMP.POLICY_NAME =? AND PRETIMETEMP.CA_RULE_NAME =? ORDER BY TIME DESC"
            );
      } catch (Exception var3) {
         var3.printStackTrace();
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

   private String getMFAEnrollmentAttempts() {
      StringBuffer sq = null;

      try {
         sq = new StringBuffer("SELECT NAME, STATUS_MESSAGE  AS ERROR_MESSAGE, STATUS_TYPE AS STATUS,  TIME from ( ")
            .append(this.subQuery)
            .append(") RESULT_QUERY  WHERE (")
            .append(
               " RESULT_QUERY.NAME = ?  AND RESULT_QUERY.AUTHENTICATOR_CONFIG_NAME = ?  AND RESULT_QUERY.ACCESS_MODE_DISPLAY_NAME = ?   AND RESULT_QUERY.ACCESS_HOST_NAME =? AND RESULT_QUERY.MODULE_DISPLAY_NAME =? AND RESULT_QUERY.ACCESS_IP =?) ORDER BY TIME DESC, STATUS DESC"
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

   @Override
   public String getCountQuery(Map countQueryMap) {
      String cntQuery = "";

      try {
         cntQuery = super.getCountQuery(countQueryMap);
         if (!cntQuery.equals("")) {
            String reportType = (String)countQueryMap.get("reportType");
            if (reportType.equalsIgnoreCase("'MFA_VERIFICATION_FAILURE'")) {
               if (cntQuery.contains("FULL OUTER JOIN")) {
                  String rightJoinQuery = new String(cntQuery);
                  StringBuffer query = new StringBuffer();
                  query.append(rightJoinQuery.replace("FULL OUTER JOIN", "RIGHT JOIN"));
                  query.append(" UNION ALL ");
                  query.append(cntQuery.replace("FULL OUTER JOIN", "LEFT JOIN"));
                  cntQuery = new String(query.toString());
               }

               cntQuery = "select count(*) from (" + cntQuery + ") as count_table";
            } else {
               cntQuery = "select user_id from (" + cntQuery + ") as number_attempts group by user_id";
               cntQuery = "select count(user_id) from (" + cntQuery + ") as count_table";
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getCountQuery ", (Throwable)var6);
      }

      return cntQuery;
   }
}
