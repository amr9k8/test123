package com.manageengine.adssp.server.reports.querygenerator;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.api.QueryGenerator;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.audit.MFAAuditConstants;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.util.AuditTimeUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.net.URLDecoder;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

public class AuditQueryGenerator implements QueryGenerator {
   private static final Logger LOGGER = Logger.getLogger(AuditQueryGenerator.class.getName());

   @Override
   public String generateQuery(String reportType, JSONObject inputParams) throws Exception {
      String sqlQuery = "";
      if ("USER_ATTEMPTS".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getUserAttemptsAuditUnionQuery(inputParams);
      } else if ("NOTIFICATION".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getNotifyAuditUnionQuery(inputParams);
      } else if ("MFA_ENROLLMENT".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getMFAEnrollmentAuditUnionQuery(inputParams);
      } else if ("MFA_USAGE".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getMFAUsageAuditUnionQuery(inputParams);
      } else if ("BACKUP_CODE_USAGE".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getBackupCodeUsageQuery(inputParams);
      } else if ("APPLICATION_ACCESS".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getApplicationAccessAuditUnionQuery(inputParams);
      } else if ("USER_PROVISIONING".equalsIgnoreCase(reportType)) {
         sqlQuery = this.getUserProvisioningAuditUnionQuery(inputParams);
      } else {
         sqlQuery = this.getActionAuditUnionQuery(inputParams);
      }

      return sqlQuery;
   }

   @Override
   public String getNavigationQuery(String query, int numOfObjects, int startIndex, String sortColumn) {
      return query + " LIMIT " + numOfObjects + " offset " + startIndex;
   }

   @Override
   public String getPreviousAttemptQuery(String category) {
      return null;
   }

   @Override
   public String moveOrRenameQuery(String oldTableName, String newTableName) {
      return "ALTER TABLE " + oldTableName + " RENAME " + newTableName + ";";
   }

   public String getColumnExistQuery(String tableName, String columnName) {
      return "SHOW COLUMNS FROM `" + tableName + "` LIKE '" + columnName + "'";
   }

   public static boolean isColumnExist(String sql) {
      boolean isColumnExist = false;
      Connection connection = null;
      Statement statement = null;
      ResultSet resultSet = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         statement = connection.createStatement();
         resultSet = QueryUtil.executeQuery("Getting row if column exist", statement, sql);
         if (resultSet.next()) {
            isColumnExist = true;
         }
      } catch (Exception var22) {
         var22.printStackTrace();
      } finally {
         try {
            if (resultSet != null) {
               resultSet.close();
            }
         } catch (Exception var21) {
            var21.printStackTrace();
         }

         try {
            if (statement != null) {
               statement.close();
            }
         } catch (Exception var20) {
            var20.printStackTrace();
         }

         try {
            if (connection != null) {
               connection.close();
            }
         } catch (Exception var19) {
            var19.printStackTrace();
         }
      }

      return isColumnExist;
   }

   public void getStatusMessage(String framedQuery, Map statusMap, String actionType, JSONObject inputHash) {
   }

   public String exportAuditQuery(String reportType, JSONObject inputParams) {
      try {
         String sqlQuery = "";
         if ("USER_ATTEMPTS".equalsIgnoreCase(reportType)) {
            sqlQuery = this.getUserAttemptsAuditUnionQuery(inputParams);
         } else if ("NOTIFICATION".equalsIgnoreCase(reportType)) {
            sqlQuery = this.getNotifyAuditUnionQuery(inputParams);
         } else if ("MFA_ENROLLMENT".equalsIgnoreCase(reportType)) {
            sqlQuery = this.getMFAEnrollmentAuditUnionQuery(inputParams);
         } else if ("MFA_USAGE".equalsIgnoreCase(reportType)) {
            sqlQuery = this.getMFAUsageAuditUnionQuery(inputParams);
         } else if ("BACKUP_CODE_USAGE".equalsIgnoreCase(reportType)) {
            sqlQuery = this.getBackupCodeUsageQuery(inputParams);
         } else if ("APPLICATION_ACCESS".equalsIgnoreCase(reportType)) {
            sqlQuery = this.getApplicationAccessAuditUnionQuery(inputParams);
         } else if ("USER_PROVISIONING".equalsIgnoreCase(reportType)) {
            sqlQuery = this.getUserProvisioningAuditUnionQuery(inputParams);
         } else {
            sqlQuery = this.getActionAuditUnionQuery(inputParams);
         }

         Object ascending = inputParams.get("ASCENDING");
         return this.addSortColumn(sqlQuery, inputParams.getString("SORT_COLUMN"), ascending != null ? (Boolean)ascending : false);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in exportAuditQuery", (Throwable)var5);
         return null;
      }
   }

   public String getUserAttemptsAuditUnionQuery(JSONObject reportData) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = reportData.optLong("FROM_TIME");
         long toTime = reportData.optLong("TO_TIME");
         String filters = reportData.optString("FILTER_ARRAY");
         String searchString = reportData.optString("SEARCH_STRING", "");
         String baseTable = "SSPUserAttemptsAudit";
         JSONArray columnList = reportData.optJSONArray("COLUMN_LIST");
         String filterAndSearchCrit = "";
         if (!filters.equalsIgnoreCase("")) {
            JSONArray filterArray = new JSONArray(new JSONTokener(filters));
            filterAndSearchCrit = this.auditUserAttemptsFilter(filterArray, baseTable);
         }

         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(ReportUtil.metaDataQuery(fromTime, toTime, baseTable));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  if (unionQuery.length() > 0) {
                     unionQuery.append(" UNION ALL ");
                  }

                  unionQuery.append(this.getUserAttemptsSubQuery(reportData, lookUpTableName, fromTime, toTime));
                  unionQuery.append(filterAndSearchCrit).append(this.quickSearchQuery(searchString, lookUpTableName, columnList));
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTable)) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            unionQuery.append(this.getUserAttemptsSubQuery(reportData, baseTable, fromTime, toTime));
            unionQuery.append(filterAndSearchCrit).append(this.quickSearchQuery(searchString, baseTable, columnList));
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in getUserAttemptsAuditUnionQuery", (Throwable)var16);
      }

      return unionQuery.toString();
   }

   public String getApplicationAccessAuditUnionQuery(JSONObject reportData) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = Long.valueOf(reportData.optString("FROM_TIME", null));
         long toTime = Long.valueOf(reportData.optString("TO_TIME", null));
         String filters = reportData.optString("FILTER_ARRAY");
         String searchString = reportData.optString("SEARCH_STRING", null);
         String baseTable = "IDMFAppAccessAudit";
         String childTable = "SSPAppAccessDetails";
         JSONArray columnList = reportData.optJSONArray("COLUMN_LIST");
         String domainName = reportData.optString("DOMAIN_NAME");
         JSONArray ouArray = reportData.optJSONArray("OULIST");
         ArrayList ouList = new ArrayList();
         boolean inheritChildOUs = reportData.optBoolean("INHERIT_CHILD_OUS", true);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         JSONArray filterArray = new JSONArray();
         if (!StringUtil.isEmpty(filters)) {
            filterArray = new JSONArray(new JSONTokener(filters));
         }

         DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, baseTable));
         if (!dataObject.isEmpty()) {
            DataObject childTableDataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, childTable));
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  Row chiildTableDataObjectRow = childTableDataObject.getRow(
                     "SSPMETATABLE",
                     new Criteria(
                        Column.getColumn("SSPMETATABLE", "LOOKUP_TABLENAME"), childTable + lookUpTableName.substring(lookUpTableName.lastIndexOf("_")), 0
                     )
                  );
                  String childLookUpTableName = (String)chiildTableDataObjectRow.get("LOOKUP_TABLENAME");
                  if (unionQuery.length() > 0) {
                     unionQuery.append(" UNION ALL ");
                  }

                  String filterCrit = null;
                  String subQuery = null;
                  filterCrit = this.auditApplicationsReportFilter(filterArray, lookUpTableName);
                  subQuery = this.getApplicationAccessSubQuery(
                     lookUpTableName, childLookUpTableName, reportData, domainName, ouList, fromTime, toTime, inheritChildOUs
                  );
                  unionQuery.append(subQuery);
                  unionQuery.append(filterCrit);
                  unionQuery.append(this.quickSearchQuery(searchString, lookUpTableName, columnList, "", childLookUpTableName));
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTable)) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            String filterCrit = "";
            String subQuery = "";
            filterCrit = this.auditApplicationsReportFilter(filterArray, baseTable);
            subQuery = this.getApplicationAccessSubQuery(baseTable, childTable, reportData, domainName, ouList, fromTime, toTime, inheritChildOUs);
            unionQuery.append(subQuery);
            unionQuery.append(filterCrit);
            unionQuery.append(this.quickSearchQuery(searchString, baseTable, columnList, "", childTable));
         }
      } catch (Exception var26) {
         LOGGER.log(Level.SEVERE, "Exception in getApplicationAccessAuditUnionQuery" + var26.getMessage(), (Throwable)var26);
      }

      return unionQuery.toString();
   }

   public String getApplicationAccessAuditGroupByQuery(StringBuffer subQuery, JSONObject reportData) {
      String selectQuery = "";
      StringBuffer completeQuery = new StringBuffer();
      completeQuery.append(
         "SELECT NAME, MAX(TIME) as TIME, MAX(AUDIT_ID) as AUDIT_ID, DOMAIN_NAME, POLICY_NAME, APPLICATION_NAME, MODULE, HOST, IP, IS_IDP_INITIATED, COUNT(*) AS NO_OF_ATTEMPT FROM ("
      );
      completeQuery.append(subQuery);
      completeQuery.append(
         ") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.DOMAIN_NAME, groupQuery.POLICY_NAME, groupQuery.APPLICATION_NAME, groupQuery.MODULE, groupQuery.HOST, groupQuery.IP, groupQuery.IS_IDP_INITIATED"
      );
      String sortColumn = reportData.optString("SORT_COLUMN", "TIME");
      boolean ascending = reportData.optBoolean("ASCENDING", true);
      return this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
   }

   public String getUserProvisioningAuditUnionQuery(JSONObject reportData) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = Long.valueOf(reportData.optString("FROM_TIME", null));
         long toTime = Long.valueOf(reportData.optString("TO_TIME", null));
         String filters = reportData.optString("FILTER_ARRAY");
         String searchString = reportData.optString("SEARCH_STRING", null);
         String baseTable = "SSPAppUserProvisionDetails";
         JSONArray columnList = reportData.optJSONArray("COLUMN_LIST");
         JSONArray ouArray = reportData.optJSONArray("OULIST");
         String domainName = reportData.optString("DOMAIN_NAME");
         ArrayList ouList = new ArrayList();
         boolean inheritChildOUs = reportData.optBoolean("INHERIT_CHILD_OUS", true);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         String filterAndSearchCrit = "";
         if (!filters.equalsIgnoreCase("")) {
            JSONArray filterArray = new JSONArray(new JSONTokener(filters));
            filterAndSearchCrit = this.auditApplicationsReportFilter(filterArray, baseTable);
         }

         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(ReportUtil.metaDataQuery(fromTime, toTime, baseTable));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  if (unionQuery.length() > 0) {
                     unionQuery.append(" UNION ALL ");
                  }

                  unionQuery.append(this.getUserProvisioningSubQuery(reportData, lookUpTableName, domainName, ouList, fromTime, toTime, inheritChildOUs));
                  unionQuery.append(filterAndSearchCrit).append(this.quickSearchQuery(searchString, lookUpTableName, columnList));
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTable)) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            unionQuery.append(this.getUserProvisioningSubQuery(reportData, baseTable, domainName, ouList, fromTime, toTime, inheritChildOUs));
            unionQuery.append(filterAndSearchCrit).append(this.quickSearchQuery(searchString, baseTable, columnList));
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception in getUserProvisioningAuditUnionQuery", (Throwable)var20);
      }

      return unionQuery.toString();
   }

   public String getUserProvisionAuditGroupByQuery(StringBuffer subQuery, JSONObject reportData) {
      String selectQuery = "";
      StringBuffer completeQuery = new StringBuffer();
      completeQuery.append(
         "SELECT NAME, DOMAIN_NAME, MAX(TIME) as TIME, MAX(AUDIT_ID) as AUDIT_ID, APPLICATION_NAME, POLICY_NAME, PROVISION_OPERATION, HOST, IP, COUNT(*) AS NO_OF_ATTEMPT FROM ("
      );
      completeQuery.append(subQuery);
      completeQuery.append(
         ") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.DOMAIN_NAME, groupQuery.APPLICATION_NAME, groupQuery.POLICY_NAME, groupQuery.PROVISION_OPERATION, groupQuery.HOST, groupQuery.IP"
      );
      String sortColumn = reportData.optString("SORT_COLUMN", "TIME");
      boolean ascending = reportData.optBoolean("ASCENDING", true);
      return this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
   }

   public String getNotifyAuditUnionQuery(JSONObject reportData) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = reportData.optLong("FROM_TIME");
         long toTime = reportData.optLong("TO_TIME");
         String filters = reportData.optString("FILTER_ARRAY");
         String searchString = reportData.optString("SEARCH_STRING");
         String domainName = reportData.optString("DOMAIN_NAME");
         JSONArray ouArray = reportData.optJSONArray("OULIST");
         JSONArray columnList = reportData.optJSONArray("COLUMN_LIST");
         String auditType = reportData.optString("AUDIT_TYPE", null);
         ArrayList ouList = new ArrayList();
         boolean inheritChildOUs = reportData.optBoolean("INHERIT_CHILD_OUS", true);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         String criteria = "";
         boolean isSSPSTEMAILAUDIT = !StringUtil.isEmpty(auditType) && auditType.contains("'PWD_ACC_EXP_NOTIFICATION'");
         List<String> managerNotificationNames = Arrays.asList(
            "adssp.reports.audit_report.notification_delivery_report.password_expire_delivery_notificaiton",
            "adssp.reports.audit_report.notification_delivery_report.password_expired_delivery_notificaiton",
            "adssp.reports.audit_report.notification_delivery_report.account_expire_delivery_notificaiton",
            "adssp.reports.audit_report.notification_delivery_report.account_expired_delivery_notificaiton",
            "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_password_expire_notificaiton",
            "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_account_expire_notificaiton"
         );
         String uiRestrictedNotificationNames = "'adssp.reports.audit_report.notification_delivery_report.mail_to_admin_sendmail','adssp.reports.audit_report.notification_delivery_report.mail_to_admin_report','adssp.reports.audit_report.notification_delivery_report.mail_to_manager_account_expiration_schedule'";
         StringBuilder managerActionNameBuilder = new StringBuilder("(");

         for (int i = 0; i < managerNotificationNames.size(); i++) {
            managerActionNameBuilder.append("'").append(managerNotificationNames.get(i)).append("'");
            if (i < managerNotificationNames.size() - 1) {
               managerActionNameBuilder.append(", ");
            }
         }

         if (!StringUtil.isEmpty(filters)) {
            JSONArray filterArray = new JSONArray(new JSONTokener(filters));
            criteria = this.auditNotifyFilter(filterArray, reportData.optString("DOMAIN_NAME"));
         }

         reportData.put("isSSPSTEMAILAUDIT", isSSPSTEMAILAUDIT);
         if (!isSSPSTEMAILAUDIT) {
            String stepCriteria = " AND ACTION_NAME NOT IN " + managerActionNameBuilder.toString() + "," + uiRestrictedNotificationNames + ")";
            if (!criteria.isEmpty()) {
               stepCriteria = criteria + stepCriteria;
            }

            DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, "SSPNotificationAudit"));
            if (!dataObject.isEmpty()) {
               Iterator itr = dataObject.getRows("SSPMETATABLE");

               while (itr.hasNext()) {
                  Row row = (Row)itr.next();
                  String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
                  if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                     if (unionQuery.length() > 0) {
                        unionQuery.append(" UNION ALL ");
                     }

                     unionQuery.append(this.getNotifySubQuery(reportData, lookUpTableName, domainName, ouList, fromTime, toTime, inheritChildOUs));
                     unionQuery.append(stepCriteria)
                        .append(
                           com.manageengine.adssp.server.util.CommonUtil.isADSSPDomain(domainName)
                              ? this.quickSearchQuery(searchString, lookUpTableName, columnList, domainName)
                              : this.quickSearchQuery(searchString, lookUpTableName, columnList)
                        );
                  }
               }
            }

            if (ReportUtil.isAuditTableExist("SSPNotificationAudit")) {
               if (unionQuery.length() > 0) {
                  unionQuery.append(" UNION ALL ");
               }

               unionQuery.append(this.getNotifySubQuery(reportData, "SSPNotificationAudit", domainName, ouList, fromTime, toTime, inheritChildOUs));
               unionQuery.append(stepCriteria)
                  .append(
                     com.manageengine.adssp.server.util.CommonUtil.isADSSPDomain(domainName)
                        ? this.quickSearchQuery(searchString, "SSPNotificationAudit", columnList, domainName)
                        : this.quickSearchQuery(searchString, "SSPNotificationAudit", columnList)
                  );
            }
         }

         if (isSSPSTEMAILAUDIT) {
            String stepCriteriax = "";
            DataObject backUpObj = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, "SSPSTEMailAudit"));
            if (!backUpObj.isEmpty() && !com.manageengine.adssp.server.util.CommonUtil.isADSSPDomain(domainName)) {
               Iterator Itr = backUpObj.getRows("SSPMETATABLE");

               while (Itr.hasNext()) {
                  Row row = (Row)Itr.next();
                  String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
                  if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                     if (unionQuery.length() > 0) {
                        unionQuery.append(" UNION ALL ");
                     }

                     unionQuery.append(this.getNotifySubQuery(reportData, lookUpTableName, domainName, ouList, fromTime, toTime, inheritChildOUs));
                     unionQuery.append(criteria).append(this.quickSearchQuery(searchString, lookUpTableName, columnList));
                  }
               }
            }

            if (!com.manageengine.adssp.server.util.CommonUtil.isADSSPDomain(domainName) && ReportUtil.isAuditTableExist("SSPSTEMailAudit")) {
               if (unionQuery.length() > 0) {
                  unionQuery.append(" UNION ALL ");
               }

               unionQuery.append(this.getNotifySubQuery(reportData, "SSPSTEMailAudit", domainName, ouList, fromTime, toTime, inheritChildOUs));
               unionQuery.append(criteria).append(this.quickSearchQuery(searchString, "SSPSTEMailAudit", columnList));
            }

            String actionNames;
            String notificationCategories;
            if (!com.manageengine.adssp.server.util.CommonUtil.isADSSPDomain(domainName)) {
               actionNames = managerActionNameBuilder.toString() + ")";
               notificationCategories = "'adssp.reports.audit_report.notification_delivery_report.category.manager'";
            } else {
               actionNames = "('adssp.reports.audit_report.notification_delivery_report.mail_to_admin_password_expire_notificaiton','adssp.reports.audit_report.notification_delivery_report.mail_to_admin_account_expire_notificaiton')";
               notificationCategories = "'adssp.reports.audit_report.notification_delivery_report.category.admin'";
            }

            stepCriteriax = " AND ACTION_NAME IN " + actionNames + " AND NOTIFICATION_CATEGORY = " + notificationCategories;
            if (!criteria.isEmpty()) {
               stepCriteriax = criteria + stepCriteriax;
            }

            backUpObj = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, "SSPNotificationAudit"));
            if (!backUpObj.isEmpty()) {
               Iterator Itr = backUpObj.getRows("SSPMETATABLE");

               while (Itr.hasNext()) {
                  Row row = (Row)Itr.next();
                  String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
                  if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                     if (unionQuery.length() > 0) {
                        unionQuery.append(" UNION ALL ");
                     }

                     unionQuery.append(this.getNotifySubQuery(reportData, lookUpTableName, domainName, ouList, fromTime, toTime, inheritChildOUs));
                     unionQuery.append(stepCriteriax).append(this.quickSearchQuery(searchString, lookUpTableName, columnList));
                  }
               }
            }

            if (ReportUtil.isAuditTableExist("SSPNotificationAudit")) {
               if (unionQuery.length() > 0) {
                  unionQuery.append(" UNION ALL ");
               }

               unionQuery.append(this.getNotifySubQuery(reportData, "SSPNotificationAudit", domainName, ouList, fromTime, toTime, inheritChildOUs));
               unionQuery.append(stepCriteriax).append(this.quickSearchQuery(searchString, "SSPNotificationAudit", columnList));
            }
         }
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, "Exception in getNotifyAuditUnionQuery", (Throwable)var27);
      }

      return unionQuery.toString();
   }

   private String generateFilterQuery(JSONObject filter, String tableName, String dbServerName, int j, String auditType, String domainName) {
      String partialQuery = "";
      String filterColumnName = filter.optString("COLUMN_NAME");
      String filterCriteria = filter.optString("QUERY_CONSTANT");
      String filterValue = filter.optString("FILTER_VALUE").trim();
      String filterCondition = filter.optString("FILTER_CONDITION");
      String colate = " ";
      String appendN = " ";
      String authAuditTableName = "";
      if ((filterColumnName.equalsIgnoreCase("NAME") || filterColumnName.equalsIgnoreCase("LOGIN_NAME")) && dbServerName.equalsIgnoreCase("mssql")) {
         colate = " COLLATE SQL_Latin1_General_CP1_CI_AS ";
         appendN = " N";
      }

      String LIKE = dbServerName.equalsIgnoreCase("postgres") ? " ILIKE " : colate + " LIKE " + appendN;
      String NOT_LIKE = dbServerName.equalsIgnoreCase("postgres") ? " NOT ILIKE " : colate + " NOT LIKE " + appendN;
      if (!filterColumnName.equals("") && !filterValue.equals("") && !filterCriteria.equals("")) {
         if (!filterCondition.equals("") && j != 0) {
            partialQuery = partialQuery + (Integer.parseInt(filterCondition) == 0 ? " AND " : " OR ");
         }

         if (filterColumnName.equalsIgnoreCase("NAME") && com.manageengine.adssp.server.util.CommonUtil.isADDomain(domainName)) {
            filterColumnName = "USERS.SAM_ACCOUNT_NAME";
         }

         if ("MFA_ENROLLMENT".equalsIgnoreCase(auditType) || "MFA_USAGE".equalsIgnoreCase(auditType) || "BACKUP_CODE_USAGE".equalsIgnoreCase(auditType)) {
            authAuditTableName = !"MFA_USAGE".equalsIgnoreCase(auditType) && !"BACKUP_CODE_USAGE".equalsIgnoreCase(auditType)
               ? tableName
               : "SSPAuthenticatorAudit" + (tableName.contains("_") ? tableName.substring(tableName.lastIndexOf("_")) : "");
            switch (filterColumnName) {
               case "NAME":
                  filterColumnName = tableName + ".NAME";
                  break;
               case "AUTHENTICATOR_CONFIG_NAME":
                  filterColumnName = authAuditTableName + "." + "AUTHENTICATOR_CONFIG_NAME";
                  if (filterValue.equalsIgnoreCase("adssp.domain.enrollment.custom_totp_auth.heading")) {
                     filterColumnName = authAuditTableName + "." + "AUTHENTICATOR_ID";
                     filterValue = String.valueOf(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID);
                  } else if (filterValue.equalsIgnoreCase("adssp.enrollment.saml_idp_auth.heading")) {
                     filterColumnName = authAuditTableName + "." + "AUTHENTICATOR_ID";
                     filterValue = String.valueOf(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID);
                  }
                  break;
               case "ACCESS_IP":
                  filterColumnName = tableName + "." + "ACCESS_IP";
                  break;
               case "ACCESS_HOST_NAME":
                  filterColumnName = tableName + "." + "ACCESS_HOST_NAME";
                  break;
               case "POLICY_NAME":
                  filterColumnName = tableName + ".POLICY_NAME";
                  break;
               case "MODULE_DISPLAY_NAME":
                  filterColumnName = (tableName.contains("SSPMFAAudit") ? "SSPMFAEndpointModule" : "SSPMFAEnrollmentAuditModule")
                     + ". "
                     + "MODULE_DISPLAY_NAME"
                     + "";
                  break;
               case "ACCESS_MODE_DISPLAY_NAME":
                  filterColumnName = "SSPMFAAccessMode.ACCESS_MODE_DISPLAY_NAME";
                  break;
               case "AUDIT_TYPE_DISPLAY_NAME":
                  filterColumnName = "SSPMFAAuditType.AUDIT_TYPE_DISPLAY_NAME";
                  break;
               case "STATUS_MESSAGE":
                  if ("MFA_USAGE".equalsIgnoreCase(auditType)) {
                     filterColumnName = tableName + "." + "STATUS_MESSAGE";
                  }
                  break;
               case "TIME":
                  filterColumnName = tableName + ".TIME";
            }
         }

         String criteriaString = "";
         int tempFilterCriteria = Integer.parseInt(filterCriteria);
         if (!filterColumnName.equalsIgnoreCase("ERROR_MESSAGE")
            && (!filterColumnName.equalsIgnoreCase("STATUS_MESSAGE") || "MFA_USAGE".equalsIgnoreCase(auditType))) {
            if (filter.optInt("COLUMN_TYPE") == 3) {
               Long fromTime = AuditTimeUtil.convertUTCToLocal(filter.optString("START_DATE"));
               Long toTime = AuditTimeUtil.convertUTCToLocal(filter.optString("END_DATE"));
               if (tempFilterCriteria == 0 || tempFilterCriteria == 14) {
                  partialQuery = partialQuery + filterColumnName + " BETWEEN " + fromTime + " AND " + toTime;
               } else if (tempFilterCriteria == 1 || tempFilterCriteria == 15) {
                  partialQuery = partialQuery + filterColumnName + " NOT BETWEEN " + fromTime + " AND " + toTime;
               } else if (tempFilterCriteria == 5 || tempFilterCriteria == 7) {
                  partialQuery = partialQuery + filterColumnName + (tempFilterCriteria == 5 ? " > " : " < ") + fromTime;
               }

               return partialQuery;
            }
         } else {
            if (tempFilterCriteria == 0) {
               tempFilterCriteria = filterValue.equalsIgnoreCase("adssp.common.text.failure") ? 9 : 8;
            } else if (tempFilterCriteria == 1) {
               tempFilterCriteria = filterValue.equalsIgnoreCase("adssp.common.text.failure") ? 8 : 9;
            }

            filterValue = "adssp.common.text.success,ads.push_notification.pn_sent_success_txt";
            if (auditType.equalsIgnoreCase("OTHER_AUDIT")) {
               if (tempFilterCriteria == 8) {
                  partialQuery = partialQuery + " (ERROR_MESSAGE = 'adssp.common.text.success' OR STATUS= 1) ";
               } else if (tempFilterCriteria == 9) {
                  partialQuery = partialQuery + " (ERROR_MESSAGE != 'adssp.common.text.success' AND ERROR_MESSAGE != 'NULL' AND STATUS != 1) ";
               }

               return partialQuery;
            }

            if ("MFA_ENROLLMENT".equalsIgnoreCase(auditType)) {
               if (tempFilterCriteria == 8) {
                  partialQuery = partialQuery
                     + " ("
                     + tableName
                     + "."
                     + "STATUS_MESSAGE"
                     + " = 'adssp.common.text.success' OR "
                     + tableName
                     + "."
                     + "STATUS_TYPE"
                     + " = 1) ";
               } else if (tempFilterCriteria == 9) {
                  partialQuery = partialQuery
                     + " ("
                     + tableName
                     + "."
                     + "STATUS_MESSAGE"
                     + " != 'adssp.common.text.success' AND "
                     + tableName
                     + "."
                     + "STATUS_MESSAGE"
                     + " != 'NULL' AND "
                     + tableName
                     + "."
                     + "STATUS_TYPE"
                     + " != 1)";
               }

               return partialQuery;
            }

            if ("BACKUP_CODE_USAGE".equalsIgnoreCase(auditType)) {
               authAuditTableName = tableName.contains("SSPMFAAudit") ? authAuditTableName : tableName;
               String statusType = "STATUS_TYPE";
               if (tempFilterCriteria == 8) {
                  partialQuery = partialQuery + " (" + authAuditTableName + "." + statusType + " = 1) ";
               } else if (tempFilterCriteria == 9) {
                  partialQuery = partialQuery + " (" + authAuditTableName + "." + statusType + " != 1) ";
               }

               return partialQuery;
            }
         }

         boolean specialFilterFlag = false;
         switch (tempFilterCriteria) {
            case 0:
               criteriaString = " = ";
               break;
            case 1:
               criteriaString = " != ";
               break;
            case 2:
            case 12:
               criteriaString = criteriaString + LIKE;
               criteriaString = criteriaString + "'%" + QueryUtil.criteriaEscape(filterValue) + "%'";
               specialFilterFlag = true;
               break;
            case 3:
            case 13:
               criteriaString = criteriaString + NOT_LIKE;
               criteriaString = criteriaString + "'%" + QueryUtil.criteriaEscape(filterValue) + "%'";
               specialFilterFlag = true;
               break;
            case 4:
               criteriaString = " >= ";
               break;
            case 5:
               criteriaString = " > ";
               break;
            case 6:
               criteriaString = " <= ";
               break;
            case 7:
               criteriaString = " < ";
               break;
            case 8:
            case 9:
               String[] values = filterValue.split(",");
               if (tempFilterCriteria == 8) {
                  criteriaString = " IN (";
               } else {
                  criteriaString = " NOT IN (";
               }

               for (int i = 0; i < values.length - 1; i++) {
                  criteriaString = criteriaString + "'" + StringUtil.queryEscape(values[i]) + "',";
               }

               if (values.length > 0) {
                  criteriaString = criteriaString + "'" + StringUtil.queryEscape(values[values.length - 1]) + "'";
               }

               criteriaString = criteriaString + ") ";
               specialFilterFlag = true;
               break;
            case 10:
               criteriaString = criteriaString + LIKE;
               criteriaString = criteriaString + "'" + QueryUtil.criteriaEscape(filterValue) + "%'";
               specialFilterFlag = true;
               break;
            case 11:
               criteriaString = criteriaString + LIKE;
               criteriaString = criteriaString + "'%" + QueryUtil.criteriaEscape(filterValue) + "'";
               specialFilterFlag = true;
               break;
            default:
               criteriaString = "";
         }

         if (!criteriaString.equals("")) {
            if (specialFilterFlag) {
               partialQuery = partialQuery + StringUtil.queryEscape(filterColumnName) + criteriaString;
            } else {
               partialQuery = partialQuery
                  + StringUtil.queryEscape(filterColumnName)
                  + colate
                  + criteriaString
                  + appendN
                  + "'"
                  + StringUtil.queryEscape(filterValue)
                  + "'";
            }
         }

         if (filter.optString("COLUMN_NAME").equalsIgnoreCase("AUTHENTICATOR_CONFIG_NAME")
            && filter.optString("FILTER_VALUE").equalsIgnoreCase("adssp.domain.enrollment.custom_totp_auth.heading")
            && !StringUtil.isEmpty(filter.optString("CUSTOM_SEARCH_VALUE"))) {
            partialQuery = partialQuery
               + " AND "
               + authAuditTableName
               + ".AUTHENTICATOR_CONFIG_NAME = '"
               + StringUtil.queryEscape(filter.optString("CUSTOM_SEARCH_VALUE"))
               + "'";
         }
      }

      return partialQuery;
   }

   private String generateFilterQuery(JSONObject filter, String tableName, String dbServerName, int j, String auditType) {
      return this.generateFilterQuery(filter, tableName, dbServerName, j, auditType, "");
   }

   private String auditUserAttemptsFilter(JSONArray filterArray, String tableName) {
      String query = "";

      try {
         String userAttemptsQuery = "";
         String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

         for (int i = 0; i < filterArray.length(); i++) {
            JSONObject eachFilter = filterArray.getJSONObject(i);
            String filterColumnName = eachFilter.optString("COLUMN_NAME");
            String filterValue = eachFilter.optString("FILTER_VALUE");
            if (filterColumnName.equalsIgnoreCase("ERROR_MESSAGE")) {
               eachFilter.put("COLUMN_NAME", "STATUS");
               int filter = 1;
               if (filterValue.equalsIgnoreCase("adssp.common.text.failure")) {
                  if (eachFilter.optIntegerObject("QUERY_CONSTANT") == 0) {
                     eachFilter.put("QUERY_CONSTANT", 1);
                  } else {
                     eachFilter.put("QUERY_CONSTANT", 0);
                  }
               }

               eachFilter.put("FILTER_VALUE", filter);
            }

            userAttemptsQuery = userAttemptsQuery + this.generateFilterQuery(eachFilter, tableName, dbServerName, i, "USER_ATTEMPT_AUDIT");
         }

         if (!userAttemptsQuery.equals("")) {
            query = " AND (" + userAttemptsQuery + ")";
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in auditUserAttemptsFilter", (Throwable)var11);
      }

      return query;
   }

   private String getUserAttemptsSubQuery(JSONObject reportData, String baseTable, long fromTime, long toTime) {
      StringBuffer sql = null;

      try {
         JSONArray columnList = reportData.optJSONArray("COLUMN_LIST");
         sql = new StringBuffer("SELECT ");

         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnObject = columnList.optJSONObject(i);
            String columnTableName = columnObject.optString("TABLE_NAME").equalsIgnoreCase("SSPUserAttemptsAudit")
               ? baseTable
               : columnObject.optString("TABLE_NAME");
            if (!columnObject.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase("NO_OF_ATTEMPT")) {
               sql.append(columnTableName + "." + columnObject.optString("ATTRIB_COLUMN_NAME") + ", ");
            }
         }

         sql.append(baseTable + ".STATUS, " + baseTable + ".AUDIT_ID FROM ")
            .append(baseTable)
            .append(" WHERE TIME BETWEEN ")
            .append(fromTime)
            .append(" AND ")
            .append(toTime)
            .append(" ");
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in getUserAttemptsSubQuery", (Throwable)var12);
      }

      return sql.toString();
   }

   private String getApplicationAccessSubQuery(
      String baseTable, String childTable, JSONObject reportData, String domainName, ArrayList ouList, long fromTime, long toTime, boolean inheritChildOUs
   ) {
      StringBuffer sql = null;

      try {
         sql = new StringBuffer("SELECT USER_NAME as NAME, ");
         sql.append(baseTable).append(".TIMESTAMP as TIME, ");
         sql.append(baseTable).append(".ACCESS_ID as AUDIT_ID, ");
         sql.append(childTable).append(".DOMAIN_NAME, ");
         sql.append(childTable).append(".POLICY_NAME, ");
         sql.append("APPLICATION_NAME, MODULE, REMARKS as ERROR_MESSAGE, ACCESS_STATUS, HOST, IP, IS_IDP_INITIATED FROM ").append(baseTable);
         sql.append(" INNER JOIN ").append(childTable).append(" ON (").append(baseTable).append(".ACCESS_ID = ").append(childTable).append(".ACCESS_ID)");
         if (domainName != null) {
            String domainTableName = DomainUtil.getDomainUserTableName(domainName);
            sql = sql.append(" INNER JOIN ").append(domainTableName).append(" USERS ON ").append(baseTable).append(".USER_NAME = USERS.SAM_ACCOUNT_NAME");
            sql = sql.append(" WHERE ").append(childTable).append(".DOMAIN_NAME = '").append(domainName).append("'");
            if (ouList != null) {
               int size = ouList.size();
               String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

               for (int index = 0; index < size; index++) {
                  String ouName = (String)ouList.get(index);
                  if (ouName != null) {
                     if (index == 0) {
                        sql.append(" AND (");
                     }

                     appendOUCriteria(sql, ouName, dbServerName, inheritChildOUs);
                     if (index != size - 1) {
                        sql.append(" OR ");
                     } else {
                        sql.append(")");
                     }
                  }
               }
            }
         }

         sql.append(" AND ").append(baseTable).append(".TIMESTAMP BETWEEN ").append(fromTime).append(" AND ").append(toTime);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getApplicationAccessSubQuery" + var17.getMessage(), (Throwable)var17);
      }

      return sql.toString();
   }

   private String getUserProvisioningSubQuery(
      JSONObject reportData, String baseTable, String domainName, ArrayList ouList, long fromTime, long toTime, boolean inheritChildOus
   ) {
      StringBuffer sql = null;

      try {
         sql = new StringBuffer(
               "SELECT UNIQUE_ID as AUDIT_ID, APPLICATION_NAME, DOMAIN_NAME, POLICY_NAME, LOGIN_NAME as NAME, PROVISION_OPERATION, STATUS as ERROR_MESSAGE, TIMESTAMP AS TIME, IS_SUCCESS, ACCESS_MODE, IP, HOST FROM "
            )
            .append(baseTable);
         if (domainName != null) {
            String domainTableName = DomainUtil.getDomainUserTableName(domainName);
            sql.append(" INNER JOIN ").append(domainTableName).append(" USERS ON ").append(baseTable).append(".LOGIN_NAME = USERS.SAM_ACCOUNT_NAME");
            sql.append(" WHERE DOMAIN_NAME = '").append(domainName).append("'");
            if (ouList != null) {
               int size = ouList.size();
               String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

               for (int index = 0; index < size; index++) {
                  String ouName = (String)ouList.get(index);
                  if (ouName != null) {
                     if (index == 0) {
                        sql.append(" AND (");
                     }

                     appendOUCriteria(sql, ouName, dbServerName, inheritChildOus);
                     if (index != size - 1) {
                        sql.append(" OR ");
                     } else {
                        sql.append(")");
                     }
                  }
               }
            }
         }

         sql.append(" AND TIMESTAMP BETWEEN ").append(fromTime).append(" AND ").append(toTime);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in getUserProvisioningSubQuery" + var16.getMessage(), (Throwable)var16);
      }

      return sql.toString();
   }

   private String getNotifySubQuery(
      JSONObject reportData, String baseTable, String domainName, ArrayList ouList, long fromTime, long toTime, boolean inheritChildOus
   ) {
      String notifSentToDecryptSQL = QueryUtil.getDecryptSQL(baseTable, "NOTIFICATION_SENT_TO", "SCHAR", true);
      StringBuffer sql = null;

      try {
         JSONArray columnList = reportData.optJSONArray("COLUMN_LIST");
         sql = new StringBuffer("SELECT ");

         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnObject = columnList.optJSONObject(i);
            String columnTableName = !columnObject.optString("TABLE_NAME").equalsIgnoreCase("SSPSTEMailAudit")
                  && !columnObject.optString("TABLE_NAME").equalsIgnoreCase("SSPNotificationAudit")
               ? columnObject.optString("TABLE_NAME")
               : baseTable;
            if (!columnObject.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase("SENT_COUNT")) {
               if (columnObject.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase("NOTIFICATION_TYPE")) {
                  sql.append(columnTableName + "." + columnObject.optString("ATTRIB_COLUMN_NAME"));
               } else if (columnObject.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase("NOTIFICATION_SENT_TO")) {
                  sql.append(notifSentToDecryptSQL + " AS NOTIFICATION_SENT_TO");
               } else {
                  sql.append(columnTableName + "." + columnObject.optString("ATTRIB_COLUMN_NAME"));
               }

               sql.append(", ");
            }
         }

         sql = sql.append(baseTable).append(".AUDIT_ID FROM ").append(baseTable);
         if (domainName != null && com.manageengine.adssp.server.util.CommonUtil.isADDomain(domainName)) {
            String domainTableName = DomainUtil.getDomainUserTableName(domainName);
            sql = sql.append(" INNER JOIN ").append(domainTableName).append(" USERS ON " + baseTable + ".NAME = USERS.SAM_ACCOUNT_NAME");
            sql = sql.append(" WHERE (" + baseTable + ".DOMAIN_NAME = '")
               .append(domainName)
               .append("'")
               .append(" OR ")
               .append(baseTable)
               .append(".DOMAIN_NAME='')");
            if (ouList != null) {
               int size = ouList.size();
               String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

               for (int ix = 0; ix < size; ix++) {
                  String ouName = (String)ouList.get(ix);
                  if (ouName != null) {
                     if (ix == 0) {
                        sql.append(" AND (");
                     }

                     appendOUCriteria(sql, ouName, dbServerName, inheritChildOus);
                     if (ix != size - 1) {
                        sql.append(" OR ");
                     } else {
                        sql.append(")");
                     }
                  }
               }
            }

            sql = sql.append(" AND ");
         } else if (com.manageengine.adssp.server.util.CommonUtil.isNonADDomain(domainName)) {
            sql = sql.append(" WHERE (" + baseTable + ".DOMAIN_NAME = '").append(domainName).append("'").append(")").append(" AND ");
         } else {
            sql.append(" WHERE ");
         }

         sql = sql.append("TIME BETWEEN ").append(fromTime).append(" AND ").append(toTime);
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception in getNotifySubQuery", (Throwable)var18);
      }

      return sql.toString();
   }

   public String quickSearchQuery(String searchString, String baseTable, JSONArray columnList) {
      return this.quickSearchQuery(searchString, baseTable, columnList, "", "");
   }

   public String quickSearchQuery(String searchString, String baseTable, JSONArray columnList, String domainName) {
      return this.quickSearchQuery(searchString, baseTable, columnList, domainName, "");
   }

   public String quickSearchQuery(String searchString, String baseTable, JSONArray columnList, String domainName, String childAuditTable) {
      String selectQuery = "";
      String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");
      String LIKE = dbServerName.equalsIgnoreCase("postgres")
         ? " ILIKE "
         : (dbServerName.equalsIgnoreCase("mssql") ? " COLLATE SQL_Latin1_General_CP1_CI_AS LIKE " : " LIKE ");
      if (!StringUtil.isEmpty(searchString)) {
         String[] splittedStr = searchString.split(Pattern.quote("||"));

         for (String param : splittedStr) {
            String[] arr = param.split("=", 2);
            arr[0] = ReportHandler.getColumnName(columnList, arr[0].substring("SEARCH_".length()));
            String tableName = baseTable;
            arr[1] = URLDecoder.decode(arr[1]);
            if (arr[0].equalsIgnoreCase("NAME")
               && !com.manageengine.adssp.server.util.CommonUtil.isADSSPDomain(domainName)
               && !baseTable.equalsIgnoreCase("SSPMFAAudit")
               && !baseTable.equalsIgnoreCase("SSPMFAEnrollmentAudit")) {
               tableName = "USERS";
               arr[0] = "SAM_ACCOUNT_NAME";
            }

            if (arr[0].equalsIgnoreCase("POLICY_NAME") && baseTable.contains("IDMFAppAccessAudit")) {
               tableName = childAuditTable;
            }

            if (baseTable.contains("SSPMFAAudit") && arr[0].equalsIgnoreCase("ENROLLED_BY")) {
               selectQuery = selectQuery + " AND " + tableName + ".NAME " + LIKE + "'%" + arr[1] + "%'";
            } else if (arr[0].equalsIgnoreCase("ENROLLED_BY") && baseTable.contains("SSPMFAEnrollmentAudit")) {
               String userName = arr[1].trim();
               String enrolledByDomainName = arr[1].trim();
               if (userName.matches("^(\\(|\\))*$")) {
                  selectQuery = selectQuery
                     + " AND ("
                     + tableName
                     + ".ENROLLED_BY "
                     + LIKE
                     + "'%"
                     + userName
                     + "%'"
                     + (arr[1].contains("(") ? " AND " : " OR ")
                     + tableName
                     + ".ENROLLED_BY_DOMAIN_NAME"
                     + LIKE
                     + "'%"
                     + enrolledByDomainName
                     + "%')";
               } else {
                  if (userName.contains("(") && userName.lastIndexOf("(") != userName.length() - 1) {
                     int openParenthesisIndex = userName.lastIndexOf("(");
                     userName = userName.substring(0, openParenthesisIndex == 0 ? 0 : openParenthesisIndex);
                     enrolledByDomainName = enrolledByDomainName.substring(openParenthesisIndex + 1, enrolledByDomainName.length()).replaceFirst("\\)$", "");
                  } else {
                     userName = userName.replaceFirst("\\($", "").replaceFirst("\\)$", "");
                     enrolledByDomainName = enrolledByDomainName.replaceFirst("\\($", "").replaceFirst("\\)$", "");
                  }

                  selectQuery = selectQuery
                     + " AND ("
                     + tableName
                     + ".ENROLLED_BY "
                     + LIKE
                     + "'%"
                     + QueryUtil.criteriaEscape(userName.trim())
                     + "%'"
                     + (arr[1].contains("(") ? " AND " : " OR ")
                     + tableName
                     + ".ENROLLED_BY_DOMAIN_NAME"
                     + LIKE
                     + "'%"
                     + QueryUtil.criteriaEscape(enrolledByDomainName.trim())
                     + "%')";
               }
            } else {
               selectQuery = selectQuery
                  + " AND "
                  + tableName
                  + "."
                  + (arr[0].equalsIgnoreCase("DOMAIN_DISPLAY_NAME") ? "DOMAIN_NAME" : arr[0])
                  + " "
                  + LIKE
                  + " '%"
                  + QueryUtil.criteriaEscape(arr[1])
                  + "%'";
            }
         }
      }

      return selectQuery;
   }

   public String addSortColumn(String query, String sortColumn, boolean ascending) {
      if (sortColumn != null && !StringUtil.isEmpty(query)) {
         if (!ascending) {
            query = query + " order by " + sortColumn + " desc ";
         } else {
            query = query + " order by " + sortColumn;
         }
      }

      return query;
   }

   public String auditNotifyFilter(JSONArray filterArray, String domainName) {
      String criteria = "";

      try {
         String actionQuery = "";
         String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

         for (int i = 0; i < filterArray.length(); i++) {
            actionQuery = actionQuery + this.generateFilterQuery(filterArray.getJSONObject(i), "", dbServerName, i, "NOTIFICATION_AUDIT", domainName);
         }

         if (!actionQuery.equals("")) {
            criteria = criteria + " AND (" + actionQuery + ")";
         }

         if (LicenseUtil.isFreeToolModule()) {
            criteria = criteria
               + " AND (NOTIFICATION_TYPE != 'adssp.reports.audit_report.notification_delivery_report.ios.push_notification' AND NOTIFICATION_TYPE != 'adssp.reports.audit_report.notification_delivery_report.android.push_notification')";
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in auditNotifyFilter", (Throwable)var7);
      }

      return criteria;
   }

   public String auditNotifyFilter(JSONArray filterArray) {
      return this.auditNotifyFilter(filterArray, "");
   }

   public String getCountQuery(Map countQueryMap) {
      StringBuffer cntQuery = new StringBuffer();

      try {
         long startTime = (Long)countQueryMap.get("startTime");
         long endTime = (Long)countQueryMap.get("endTime");
         String reportType = (String)countQueryMap.get("reportType");
         String tableName = "SSPAudit";
         if (reportType.equalsIgnoreCase("'MFA_VERIFICATION_FAILURE'")) {
            return this.getMFAUsageCountQuery(countQueryMap);
         }

         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(ReportUtil.metaDataQuery(startTime, endTime, tableName));
         if (ReportUtil.isAuditTableExist(tableName)) {
            cntQuery.append(this.getCountQuery(tableName, countQueryMap));
         }

         if (!dataObject.isEmpty()) {
            Iterator Itr = dataObject.getRows("SSPMETATABLE");

            while (Itr.hasNext()) {
               Row row = (Row)Itr.next();
               String metaTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(metaTableName)) {
                  cntQuery.append(" union all ");
                  cntQuery.append(this.getCountQuery(metaTableName, countQueryMap));
               }
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getCountQuery", (Throwable)var13);
      }

      return cntQuery.toString();
   }

   private String getIDVFailureUnionQuery(String tableName, Map countQueryMap) {
      StringBuffer sql = null;

      try {
         String domain = (String)countQueryMap.get("domain");
         long startTime = (Long)countQueryMap.get("startTime");
         long endTime = (Long)countQueryMap.get("endTime");
         sql = new StringBuffer("SELECT ")
            .append("AaaLogin")
            .append(".")
            .append("NAME")
            .append(" FROM ")
            .append(tableName)
            .append(" left join AaaLogin on ")
            .append(tableName)
            .append(".LOGIN_ID = AaaLogin.LOGIN_ID ");
         sql = sql.append(" where ");
         int size = 0;
         ArrayList ouList = null;
         if (countQueryMap.containsKey("OULIST")) {
            ouList = (ArrayList)countQueryMap.get("OULIST");
            size = ouList.size();
         }

         if (size > 0) {
            String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");
            boolean inheritChildOus = !countQueryMap.containsKey("INHERIT_CHILD_OUS") || (Boolean)countQueryMap.get("INHERIT_CHILD_OUS");

            for (int i = 0; i < size; i++) {
               String ouName = (String)ouList.get(i);
               if (ouName != null) {
                  if (i == 0) {
                     sql = sql.append(" (");
                  }

                  appendOUCriteria(sql, ouName, dbServerName, inheritChildOus);
                  if (i != size - 1) {
                     sql = sql.append(" OR ");
                  } else {
                     sql = sql.append(") and ");
                  }
               }
            }
         }

         sql = sql.append(tableName)
            .append(".time BETWEEN ")
            .append(startTime)
            .append(" and ")
            .append(endTime)
            .append(" and ")
            .append(tableName)
            .append(".type IN (")
            .append(
               "'audit.action.security_ques','audit.action.verification_code','audit.action.authenticator_code','audit.action.ms_authenticator_code','audit.action.rsa_authentication','audit.action.radius_authentication','audit.action.mobile_app_auth.push','audit.action.mobile_app_auth.finger_print','audit.action.mobile_app_auth.qr_code','audit.action.mobile_app_auth.totp','audit.action.saml_idp_authentication','audit.action.ad_security_ques','audit.action.yk_authenticator_code','audit.action.zoho_one_authenticator_code','audit.action.backup_verification_code','audit.action.custom_totp_authenticator_code','audit.action.azure_nps_mfa', 'audit.action.fido_auth'"
            )
            .append(")");
         sql = sql.append(" and ").append(tableName).append(".status= 0").append(" and AaaLogin.domainname='").append(domain).append("'");
         sql = sql.append("GROUP BY ").append("AaaLogin.NAME");
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in getCountQuery", (Throwable)var15);
      }

      return sql == null ? "" : sql.toString();
   }

   private String getCountQuery(String tableName, Map countQueryMap) {
      StringBuffer sql = null;

      try {
         String status = "";
         String domain = (String)countQueryMap.get("domain");
         long startTime = (Long)countQueryMap.get("startTime");
         long endTime = (Long)countQueryMap.get("endTime");
         String reportType = (String)countQueryMap.get("reportType");
         sql = new StringBuffer("SELECT ")
            .append(tableName)
            .append(".USER_ID, ")
            .append(tableName)
            .append(".IP, ")
            .append(tableName)
            .append(".TYPE ")
            .append(" FROM ")
            .append(tableName)
            .append(" inner join AaaLogin on ")
            .append(tableName)
            .append(".LOGIN_ID=AaaLogin.LOGIN_ID ");
         if (domain != null) {
            String domainUsersTable = DomainUtil.getDomainUserTableName(domain);
            sql = sql.append("inner join ").append(domainUsersTable).append(" on AaaLogin.name = ").append(domainUsersTable).append(".SAM_ACCOUNT_NAME ");
         }

         sql = sql.append(" where ");
         int size = 0;
         ArrayList ouList = null;
         if (countQueryMap.containsKey("OULIST")) {
            ouList = (ArrayList)countQueryMap.get("OULIST");
            size = ouList.size();
         }

         if (size > 0) {
            String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");
            boolean inheritChildOUs = !countQueryMap.containsKey("INHERIT_CHILD_OUS") || (Boolean)countQueryMap.get("INHERIT_CHILD_OUS");

            for (int i = 0; i < size; i++) {
               String ouName = (String)ouList.get(i);
               if (ouName != null) {
                  if (i == 0) {
                     sql = sql.append(" (");
                  }

                  appendOUCriteria(sql, ouName, dbServerName, inheritChildOUs);
                  if (i != size - 1) {
                     sql = sql.append(" OR ");
                  } else {
                     sql = sql.append(") and ");
                  }
               }
            }
         }

         sql = sql.append(tableName)
            .append(".time>")
            .append(startTime)
            .append(" and ")
            .append(tableName + ".time<")
            .append(endTime)
            .append(" and ")
            .append(tableName)
            .append(".type IN (")
            .append(reportType)
            .append(")");
         status = reportType.lastIndexOf("audit.action.security_ques") == -1 && reportType.lastIndexOf("audit.action.verification_code") == -1 ? "1" : "0";
         sql = sql.append(" and ").append(tableName).append(".status=").append(status).append(" and AaaLogin.domainname='").append(domain).append("'");
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getCountQuery", (Throwable)var17);
      }

      return sql == null ? "" : sql.toString();
   }

   private String getMFAUsageCountQuery(Map countQueryMap) {
      long startTime = (Long)countQueryMap.get("startTime");
      long endTime = (Long)countQueryMap.get("endTime");
      StringBuffer mfaFailureUnionAllQuery = new StringBuffer();
      StringBuffer idvUnionAllQuery = new StringBuffer();
      StringBuffer resultQuery = new StringBuffer();
      String unionQuery = "";

      try {
         String migrateIdentityVerifyFailureState = ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_STATE");
         if (!StringUtil.isEmpty(migrateIdentityVerifyFailureState)
            && migrateIdentityVerifyFailureState.equalsIgnoreCase(MFAAuditConstants.MigrationProcessStatus.COMPLETED.getStatusMessage())) {
            String tableName = "SSPAudit";
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(ReportUtil.metaDataQuery(startTime, endTime, tableName));
            if (ReportUtil.isAuditTableExist(tableName)) {
               idvUnionAllQuery.append(this.getIDVFailureUnionQuery(tableName, countQueryMap));
            }

            if (!dataObject.isEmpty()) {
               Iterator Itr = dataObject.getRows("SSPMETATABLE");

               while (Itr.hasNext()) {
                  Row row = (Row)Itr.next();
                  String rotatedTableName = (String)row.get("LOOKUP_TABLENAME");
                  if (ReportUtil.isAuditTableExist(rotatedTableName)) {
                     idvUnionAllQuery.append(" union all ");
                     idvUnionAllQuery.append(this.getIDVFailureUnionQuery(rotatedTableName, countQueryMap));
                  }
               }
            }
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception while construction SSPAudit union Query : ", (Throwable)var19);
      }

      try {
         String mfaAuditTableName = "SSPMFAAudit";
         if (ReportUtil.isAuditTableExist("SSPMFAAudit")) {
            mfaFailureUnionAllQuery.append(this.getMFAUsageCountQuery(mfaAuditTableName, "SSPAuthenticatorAudit", countQueryMap));
         }

         DataObject dataObjectx = CommonUtil.getPersistence(new boolean[0]).get(ReportUtil.metaDataQuery(startTime, endTime, mfaAuditTableName));
         if (!dataObjectx.isEmpty()) {
            DataObject authTableDataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(startTime, endTime, "SSPAuthenticatorAudit"));
            Iterator Itr = dataObjectx.getRows("SSPMETATABLE");

            while (Itr.hasNext()) {
               Row row = (Row)Itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               Row authTableDataObjectRow = authTableDataObject.getRow(
                  "SSPMETATABLE",
                  new Criteria(
                     Column.getColumn("SSPMETATABLE", "LOOKUP_TABLENAME"),
                     "SSPAuthenticatorAudit" + lookUpTableName.substring(lookUpTableName.lastIndexOf("_")),
                     0
                  )
               );
               String authTableName = (String)authTableDataObjectRow.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName) && ReportUtil.isAuditTableExist(authTableName)) {
                  mfaFailureUnionAllQuery.append(" UNION ALL ");
                  mfaFailureUnionAllQuery.append(this.getMFAUsageCountQuery(lookUpTableName, authTableName, countQueryMap));
               }
            }
         }
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception while construction SSPMFAAudit union Query : ", (Throwable)var18);
      }

      if (idvUnionAllQuery.length() == 0 && mfaFailureUnionAllQuery.length() == 0) {
         return "";
      } else if (idvUnionAllQuery.length() == 0 && mfaFailureUnionAllQuery.length() > 0) {
         return "SELECT NAME FROM (" + mfaFailureUnionAllQuery.toString() + " ) AS MFAFailureUnionQuery GROUP BY MFAFailureUnionQuery.NAME";
      } else if (idvUnionAllQuery.length() > 0 && mfaFailureUnionAllQuery.length() == 0) {
         return "SELECT NAME FROM (" + idvUnionAllQuery.toString() + " ) AS SSPAuditFailureUnionQuery GROUP BY SSPAuditFailureUnionQuery.NAME";
      } else {
         if (idvUnionAllQuery.length() > 0 && mfaFailureUnionAllQuery.length() > 0) {
            resultQuery.append("SELECT ");
            resultQuery.append("SSPAuditUnionQuery.NAME AS SSPAuditUnionQuery_NAME, ");
            resultQuery.append("MFAAuditUnionQuery.NAME AS MFAAuditUnionQuery_NAME");
            resultQuery.append("  FROM ( ").append(idvUnionAllQuery).append(" ) AS SSPAuditUnionQuery ");
            resultQuery.append(" FULL OUTER JOIN (");
            resultQuery.append(mfaFailureUnionAllQuery).append(" ) AS MFAAuditUnionQuery ");
            resultQuery.append(" ON SSPAuditUnionQuery.NAME = MFAAuditUnionQuery.NAME GROUP BY SSPAuditUnionQuery.NAME, MFAAuditUnionQuery.NAME");
         }

         return resultQuery.toString();
      }
   }

   private String getMFAUsageCountQuery(String tableName, String authAuditTable, Map countQueryMap) {
      StringBuffer sql = null;

      try {
         String domain = (String)countQueryMap.get("domain");
         long startTime = (Long)countQueryMap.get("startTime");
         long endTime = (Long)countQueryMap.get("endTime");
         sql = new StringBuffer("SELECT ")
            .append(tableName)
            .append(".NAME ")
            .append(" FROM ")
            .append(tableName)
            .append(" inner join " + authAuditTable + " on ")
            .append(tableName)
            .append(".AUDIT_ID = " + authAuditTable + "." + "AUDIT_ID");
         if (domain != null) {
            String domainUsersTable = DomainUtil.getDomainUserTableName(domain);
            sql = sql.append(" inner join ")
               .append(domainUsersTable)
               .append(" on " + tableName + ".NAME = ")
               .append(domainUsersTable)
               .append(".SAM_ACCOUNT_NAME ");
         }

         sql = sql.append(" where ");
         int ouSize = 0;
         ArrayList ouList = null;
         if (countQueryMap.containsKey("OULIST")) {
            ouList = (ArrayList)countQueryMap.get("OULIST");
            ouSize = ouList.size();
         }

         if (ouSize > 0) {
            String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");
            boolean inheritChildOus = !countQueryMap.containsKey("INHERIT_CHILD_OUS") || (Boolean)countQueryMap.get("INHERIT_CHILD_OUS");

            for (int i = 0; i < ouSize; i++) {
               String ouName = (String)ouList.get(i);
               if (!StringUtil.isEmpty(ouName)) {
                  if (i == 0) {
                     sql = sql.append(" (");
                  }

                  appendOUCriteria(sql, ouName, dbServerName, inheritChildOus);
                  if (i != ouSize - 1) {
                     sql = sql.append(" OR ");
                  } else {
                     sql = sql.append(") and ");
                  }
               }
            }
         }

         sql = sql.append(tableName).append(".TIME BETWEEN ").append(startTime).append(" and ").append(endTime);
         sql = sql.append(" and ")
            .append(authAuditTable)
            .append(".STATUS_TYPE != ")
            .append(1)
            .append(" and " + tableName + ".DOMAIN_NAME='")
            .append(domain)
            .append("'");
         sql = sql.append(" GROUP BY ").append(tableName + "." + "NAME");
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, " Exception in getMFAUsageCountQuery  method:: ", (Throwable)var16);
      }

      return sql == null ? "" : sql.toString();
   }

   public static void setDefaultFilterNotifyAudit(JSONArray filterArray) {
      try {
         JSONObject typeFil = null;
         if (LicenseUtil.isFreeToolModule() && filterArray.length() == 0) {
            String[] filterList = new String[]{
               "{\"FILTER_CONDITION\":1,\"QUERY_CONSTANT\":0,\"COLUMN_TYPE\":8,\"COLUMN_NAME\":\"ACTION_NAME\",\"FILTER_VALUE\":\"adssp.reports.audit_report.notification_delivery_report.password_expire_notificaiton\"}",
               "{\"FILTER_CONDITION\":1,\"QUERY_CONSTANT\":0,\"COLUMN_TYPE\":8,\"COLUMN_NAME\":\"ACTION_NAME\",\"FILTER_VALUE\":\"adssp.reports.audit_report.notification_delivery_report.password_expired_notificaiton\"}",
               "{\"FILTER_CONDITION\":1,\"QUERY_CONSTANT\":0,\"COLUMN_TYPE\":8,\"COLUMN_NAME\":\"ACTION_NAME\",\"FILTER_VALUE\":\"adssp.reports.audit_report.notification_delivery_report.account_expire_notificaiton\"}",
               "{\"FILTER_CONDITION\":1,\"QUERY_CONSTANT\":0,\"COLUMN_TYPE\":8,\"COLUMN_NAME\":\"ACTION_NAME\",\"FILTER_VALUE\":\"adssp.reports.audit_report.notification_delivery_report.account_expired_notification\"}"
            };

            for (String filter : filterList) {
               typeFil = new JSONObject(filter);
               filterArray.put(typeFil);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in setDefaultFilterNotifyAudit", (Throwable)var7);
      }
   }

   public int getResetUnlockCount(Map countQueryMap, String auditType) {
      int reportCnt = 0;

      try {
         long startTime = (Long)countQueryMap.get("startTime");
         long endTime = (Long)countQueryMap.get("endTime");
         String domain = (String)countQueryMap.get("domain");
         Long userId = (Long)countQueryMap.get("userId");
         String tableName = "SSPAudit";
         String type = auditType.equals("reset") ? "audit.action.reset_pwd" : (auditType.equals("unlock") ? "audit.action.unlocked" : "");
         String[] accessModes = new String[]{"WebPage", "NApp_IOS", "NApp_Android", "MApp", "GINA"};
         if (ReportUtil.isAuditTableExist("SSPAudit")) {
            Criteria crit = new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0);
            crit = crit.and(new Criteria(Column.getColumn(tableName, "TIME"), startTime, 4));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "TIME"), endTime, 6));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "STATUS"), '1', 0));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "TYPE"), type, 0));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "ERROR_MESSAGE"), "adssp.common.text.success", 0));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "ACCESS_MODE"), accessModes, 8));
            DataObject d = CommonUtil.getPersistence(new boolean[0]).get(tableName, crit);
            reportCnt = d.size(tableName);
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(ReportUtil.metaDataQuery(startTime, endTime, "SSPAudit"));
            if (!dataObject.isEmpty()) {
               Iterator Itr = dataObject.getRows("SSPMETATABLE");

               while (Itr.hasNext()) {
                  Row row = (Row)Itr.next();
                  tableName = (String)row.get("LOOKUP_TABLENAME");
                  if (ReportUtil.isAuditTableExist(tableName)) {
                     Criteria crite = new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0);
                     crite = crite.and(new Criteria(Column.getColumn(tableName, "TIME"), startTime, 4));
                     crite = crite.and(new Criteria(Column.getColumn(tableName, "TIME"), endTime, 6));
                     crite = crite.and(new Criteria(Column.getColumn(tableName, "STATUS"), '1', 0));
                     crite = crite.and(new Criteria(Column.getColumn(tableName, "TYPE"), type, 0));
                     crite = crite.and(new Criteria(Column.getColumn(tableName, "ERROR_MESSAGE"), "adssp.common.text.success", 0));
                     DataObject da = CommonUtil.getPersistence(new boolean[0]).get(tableName, crite);

                     for (Iterator iter = da.getRows(tableName); iter.hasNext(); reportCnt++) {
                        Row ro = (Row)iter.next();
                     }
                  }
               }
            }
         }
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception in getResetUnlockCount", (Throwable)var22);
      }

      return reportCnt;
   }

   public String getWhereClause(String auditType, String reportId) {
      StringBuilder whereClause = null;
      if (auditType.equals("'audit.action.unlocked'")) {
         whereClause = new StringBuilder("TYPE =  ").append(auditType).append(" OR TYPE = 'audit.action.automatic_unlock'");
      } else if (auditType.equals("'audit.action.reset_pwd'")) {
         whereClause = new StringBuilder("TYPE =  ").append(auditType).append(" OR TYPE = 'audit.action.automatic_reset_pwd'");
      } else if (auditType.contains("'audit.action.change_pwd'")) {
         whereClause = new StringBuilder("TYPE =  ").append(auditType).append(" OR TYPE = 'adssp.audit.change_pwd.umcp'");
      } else if (auditType.contains("'END_POINT_MFA_USAGE'")) {
         whereClause = new StringBuilder("SSPMFAAccessMode")
            .append(".ACCESS_MODE_NAME = 'WinAgent' OR ")
            .append("SSPMFAAccessMode")
            .append(".ACCESS_MODE_NAME = 'MACAgent' OR ")
            .append("SSPMFAAccessMode")
            .append(".ACCESS_MODE_NAME = 'LinuxAgent' OR ")
            .append("SSPMFAAccessMode")
            .append(".ACCESS_MODE_NAME = 'RadiusApp_VPN'  ");
         whereClause = whereClause.append(" OR SSPMFAEndpointModule.ENDPOINT_ID= '" + MFAAudit.getMFAAccessEndPointID("OWA") + "' ");
         whereClause = whereClause.append(" OR SSPMFAEndpointModule.ENDPOINT_ID= '" + MFAAudit.getMFAAccessEndPointID("VPN") + "' ");
      } else if (auditType.contains("'MOBILE_MFA_USAGE'")) {
         whereClause = new StringBuilder("SSPMFAAccessMode")
            .append(".ACCESS_MODE_NAME= 'NApp_Android' OR ")
            .append("SSPMFAAccessMode")
            .append(".ACCESS_MODE_NAME = 'NApp_IOS' OR ")
            .append("SSPMFAAccessMode")
            .append(".ACCESS_MODE_NAME = 'MWebApp'");
      } else if (auditType.equals("'AGENT_RESET_PASSWORD'")) {
         whereClause = new StringBuilder("TYPE = 'audit.action.reset_pwd' ").append(" AND ACCESS_MODE IN ('GINA','MAC','Linux') ");
      } else if (auditType.equals("'AGENT_UNLOCK_ACCOUNT'")) {
         whereClause = new StringBuilder("TYPE = 'audit.action.unlocked' ").append(" AND ACCESS_MODE IN ('GINA','MAC','Linux') ");
      } else {
         whereClause = new StringBuilder("TYPE IN (").append(auditType).append(")");
      }

      return whereClause.toString();
   }

   public String getWhereClause(String auditType) {
      return this.getWhereClause(auditType, "");
   }

   public String getActionAuditUnionQuery(JSONObject inputHash) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = Long.valueOf(inputHash.optString("FROM_TIME", null));
         long toTime = Long.valueOf(inputHash.optString("TO_TIME", null));
         String filters = inputHash.optString("FILTER_ARRAY");
         String searchString = inputHash.optString("SEARCH_STRING");
         String domainName = inputHash.optString("DOMAIN_NAME");
         String auditType = inputHash.optString("AUDIT_TYPE");
         JSONArray ouArray = inputHash.optJSONArray("OULIST");
         JSONArray columnList = inputHash.optJSONArray("COLUMN_LIST");
         boolean inheritChildOUs = inputHash.optBoolean("INHERIT_CHILD_OUS", true);
         ArrayList ouList = new ArrayList();
         if (ouArray != null && ouArray.length() > 0) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         String filterCrit = "";
         if (!filters.equalsIgnoreCase("")) {
            JSONArray filterArray = new JSONArray(new JSONTokener(filters));
            filterCrit = this.auditActionFilter(filterArray);
         }

         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(ReportUtil.metaDataQuery(fromTime, toTime, "SSPAudit"));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  if (unionQuery.length() > 0) {
                     unionQuery.append(" UNION ALL ");
                  }

                  unionQuery.append(
                     this.getActionSubQuery(
                        lookUpTableName,
                        inputHash,
                        this.getWhereClause(auditType, inputHash.optString("REPORT_ID")),
                        domainName,
                        ouList,
                        fromTime,
                        toTime,
                        inheritChildOUs
                     )
                  );
                  unionQuery.append(filterCrit).append(this.quickSearchQuery(searchString, lookUpTableName, columnList));
               }
            }
         }

         if (ReportUtil.isAuditTableExist("SSPAudit")) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            unionQuery.append(
               this.getActionSubQuery(
                  "SSPAudit",
                  inputHash,
                  this.getWhereClause(auditType, inputHash.optString("REPORT_ID")),
                  domainName,
                  ouList,
                  fromTime,
                  toTime,
                  inheritChildOUs
               )
            );
            unionQuery.append(filterCrit).append(this.quickSearchQuery(searchString, "SSPAudit", columnList));
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception in getActionAuditUnionQuery", (Throwable)var20);
      }

      return unionQuery.toString();
   }

   private String getActionSubQuery(
      String baseTable, JSONObject reportData, String whereClause, String domainName, ArrayList ouList, long fromTime, long toTime, boolean inheritChildOUs
   ) {
      StringBuffer sql = new StringBuffer();

      try {
         JSONArray columnList = reportData.optJSONArray("COLUMN_LIST");
         Integer reportId = reportData.optInt("REPORT_ID");
         sql = sql.append("SELECT ");

         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnObject = columnList.optJSONObject(i);
            String columnTableName = columnObject.optString("TABLE_NAME").equalsIgnoreCase("SSPAudit") ? baseTable : columnObject.optString("TABLE_NAME");
            if (!columnObject.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase("NO_OF_ATTEMPT")) {
               if (columnObject.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase("DOMAIN_NAME")) {
                  sql.append(columnTableName + ".DOMAINNAME AS DOMAIN_NAME, ");
               } else {
                  sql.append(columnTableName + "." + columnObject.optString("ATTRIB_COLUMN_NAME") + ", ");
               }
            }
         }

         if (103 == reportId || 403 == reportId || 404 == reportId) {
            sql = sql.append(baseTable + ".TYPE , ");
         }

         sql = sql.append(baseTable + ".STATUS, " + baseTable + ".AUDIT_ID, " + baseTable + ".LOGIN_ID, " + baseTable + ".USER_ID  FROM ")
            .append(baseTable)
            .append(" INNER JOIN AaaLogin ON (")
            .append(baseTable)
            .append(".USER_ID = AaaLogin.USER_ID)");
         if (domainName != null) {
            String domainTableName = DomainUtil.getDomainUserTableName(domainName);
            sql = sql.append(" INNER JOIN ").append(domainTableName).append(" USERS on AaaLogin.NAME = USERS.SAM_ACCOUNT_NAME");
            sql = sql.append(" WHERE AaaLogin.DOMAINNAME = '").append(domainName).append("'");
            if (ouList != null) {
               int size = ouList.size();
               String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

               for (int ix = 0; ix < size; ix++) {
                  String ouName = (String)ouList.get(ix);
                  if (ouName != null) {
                     if (ix == 0) {
                        sql.append(" AND (");
                     }

                     appendOUCriteria(sql, ouName, dbServerName, inheritChildOUs);
                     if (ix != size - 1) {
                        sql.append(" OR ");
                     } else {
                        sql.append(")");
                     }
                  }
               }
            }
         }

         sql = sql.append(" AND TIME BETWEEN ").append(fromTime).append(" AND ").append(toTime).append(" AND (").append(whereClause).append(")");
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception in getActionSubQuery", (Throwable)var19);
      }

      return sql.toString();
   }

   private String auditActionFilter(JSONArray filterArray) {
      String query = "";

      try {
         String actionQuery = "";
         String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

         for (int i = 0; i < filterArray.length(); i++) {
            actionQuery = actionQuery + this.generateFilterQuery(filterArray.getJSONObject(i), "", dbServerName, i, "OTHER_AUDIT");
         }

         if (!actionQuery.equals("")) {
            query = query + " AND (" + actionQuery + ")";
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in auditActionFilter", (Throwable)var6);
      }

      return query;
   }

   public String getMFAEnrollmentAuditUnionQuery(JSONObject inputData) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = inputData.optLong("FROM_TIME");
         long toTime = inputData.optLong("TO_TIME");
         String filters = inputData.optString("FILTER_ARRAY");
         String searchString = inputData.optString("SEARCH_STRING");
         String domainName = inputData.optString("DOMAIN_NAME");
         String reportType = inputData.optString("ACTION_TYPE", "");
         String whereClause = !StringUtil.isEmpty(reportType) && "BACKUP_CODE_USAGE".equalsIgnoreCase(reportType.trim())
            ? "SSPMFAEnrollmentAudit.AUTHENTICATOR_ID = '" + MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID + "'"
            : "";
         JSONArray ouArray = inputData.optJSONArray("OULIST");
         JSONArray columnList = inputData.optJSONArray("COLUMN_LIST");
         ArrayList ouList = new ArrayList();
         boolean inheritChildOUs = inputData.optBoolean("INHERIT_CHILD_OUS", true);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         JSONArray filterArray = new JSONArray();
         if (!StringUtil.isEmpty(filters)) {
            filterArray = new JSONArray(new JSONTokener(filters));
         }

         DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, "SSPMFAEnrollmentAudit"));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  if (unionQuery.length() > 0) {
                     unionQuery.append(" UNION ALL ");
                  }

                  String filterCrit = "";
                  String subQuery = "";
                  if ("BACKUP_CODE_USAGE".equalsIgnoreCase(reportType)) {
                     filterCrit = this.auditMFAUsageFilter(filterArray, inputData, lookUpTableName);
                     subQuery = this.getBackupCodeUsageSubQuery(
                        lookUpTableName,
                        "",
                        inputData,
                        lookUpTableName + ".AUTHENTICATOR_ID = '" + MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID + "'",
                        domainName,
                        ouList,
                        fromTime,
                        toTime,
                        inheritChildOUs
                     );
                  } else {
                     filterCrit = this.auditMFAEnrollmentFilter(filterArray, inputData, lookUpTableName);
                     subQuery = this.getMFAEnrollmentSubQuery(lookUpTableName, inputData, whereClause, domainName, ouList, fromTime, toTime, inheritChildOUs);
                  }

                  unionQuery.append(subQuery);
                  unionQuery.append(filterCrit).append(this.quickSearchQuery(searchString, lookUpTableName, columnList));
               }
            }
         }

         if (ReportUtil.isAuditTableExist("SSPMFAEnrollmentAudit")) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            String filterCrit = "";
            String subQuery = "";
            if ("BACKUP_CODE_USAGE".equalsIgnoreCase(reportType)) {
               filterCrit = this.auditMFAUsageFilter(filterArray, inputData, "SSPMFAEnrollmentAudit");
               subQuery = this.getBackupCodeUsageSubQuery(
                  "SSPMFAEnrollmentAudit",
                  "",
                  inputData,
                  "SSPMFAEnrollmentAudit.AUTHENTICATOR_ID = '" + MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID + "'",
                  domainName,
                  ouList,
                  fromTime,
                  toTime,
                  inheritChildOUs
               );
            } else {
               filterCrit = this.auditMFAEnrollmentFilter(filterArray, inputData, "SSPMFAEnrollmentAudit");
               subQuery = this.getMFAEnrollmentSubQuery("SSPMFAEnrollmentAudit", inputData, whereClause, domainName, ouList, fromTime, toTime, inheritChildOUs);
            }

            unionQuery.append(subQuery);
            unionQuery.append(filterCrit).append(this.quickSearchQuery(searchString, "SSPMFAEnrollmentAudit", columnList));
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception in getMFAEnrollmentAuditUnionQuery method :: ", (Throwable)var23);
      }

      return unionQuery.toString();
   }

   private String getMFAEnrollmentSubQuery(
      String baseTable, JSONObject reportData, String whereClause, String domainName, ArrayList ouList, long fromTime, long toTime, boolean inheritChildOus
   ) {
      StringBuffer sql = new StringBuffer();

      try {
         JSONArray columnList = reportData.optJSONArray("COLUMN_LIST");
         sql = sql.append("SELECT ");

         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnObject = columnList.optJSONObject(i);
            String columnTableName = columnObject.optString("TABLE_NAME").equalsIgnoreCase("SSPMFAEnrollmentAudit")
               ? baseTable
               : (
                  columnObject.optString("TABLE_NAME").equalsIgnoreCase("SSPMFAEndpointModule")
                     ? "SSPMFAEnrollmentAuditModule"
                     : columnObject.optString("TABLE_NAME")
               );
            sql.append(columnTableName + "." + columnObject.optString("ATTRIB_COLUMN_NAME")).append(", ");
         }

         sql.append(baseTable + ".AUDIT_ID , " + baseTable + ".STATUS_TYPE , " + baseTable + ".AUTHENTICATOR_ID , " + baseTable + ".ENROLLED_BY_DOMAIN_NAME ");
         if (sql.length() > 0) {
            sql.append(" FROM " + baseTable)
               .append(" INNER JOIN SSPMFAAuditType on " + baseTable + "." + "AUDIT_TYPE_ID" + " = " + "SSPMFAAuditType" + "." + "AUDIT_TYPE_ID");
            sql.append(
               " INNER JOIN SSPMFAEnrollmentAuditModule on " + baseTable + "." + "MODULE_ID" + " = " + "SSPMFAEnrollmentAuditModule" + "." + "MODULE_ID"
            );
            sql.append(" INNER JOIN SSPMFAAccessMode on " + baseTable + "." + "ACCESS_MODE_ID" + " = " + "SSPMFAAccessMode" + "." + "ACCESS_MODE_ID");
         }

         if (!StringUtil.isEmpty(domainName)) {
            Boolean isNonADDomain = com.manageengine.adssp.server.util.CommonUtil.isNonADDomain(domainName);
            String domainTableName = isNonADDomain ? "AaaLogin" : DomainUtil.getDomainUserTableName(domainName);
            sql.append(" INNER JOIN " + domainTableName + " USERS on " + baseTable + ".NAME = USERS." + (isNonADDomain ? "NAME" : "SAM_ACCOUNT_NAME"));
            if (com.manageengine.adssp.server.util.CommonUtil.isADDomain(domainName)) {
               sql = sql.append(" WHERE " + baseTable + ".DOMAIN_NAME = '").append(domainName).append("'");
            } else {
               sql = sql.append(" WHERE USERS.DOMAINNAME = '")
                  .append(domainName)
                  .append("'")
                  .append(" AND ")
                  .append(baseTable + "." + "DOMAIN_NAME" + " = '")
                  .append(domainName)
                  .append("'  ");
            }

            if (ouList != null) {
               int OuSize = ouList.size();
               String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

               for (int i = 0; i < OuSize; i++) {
                  String ouName = (String)ouList.get(i);
                  if (ouName != null) {
                     if (i == 0) {
                        sql.append(" AND (");
                     }

                     appendOUCriteria(sql, ouName, dbServerName, inheritChildOus);
                     if (i != OuSize - 1) {
                        sql.append(" OR ");
                     } else {
                        sql.append(")");
                     }
                  }
               }
            }
         }

         sql = sql.append(" AND " + baseTable + ".TIME BETWEEN ").append(fromTime).append(" AND ").append(toTime);
         if (whereClause != null && whereClause.length() > 0) {
            sql = sql.append(" AND (").append(whereClause).append(")");
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, " Exception in getMFAEnrollmentSubQuery  method:: ", (Throwable)var19);
      }

      return sql.toString();
   }

   private String auditMFAEnrollmentFilter(JSONArray filterArray, JSONObject reportData, String baseTable) {
      String query = "";

      try {
         String actionQuery = "";
         String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

         for (int i = 0; i < filterArray.length(); i++) {
            JSONObject filterColObj = filterArray.getJSONObject(i);
            actionQuery = actionQuery
               + this.generateFilterQuery(filterColObj, baseTable, dbServerName, i, "MFA_ENROLLMENT", reportData.optString("DOMAIN_NAME"));
         }

         if (!StringUtil.isEmpty(actionQuery)) {
            query = query + " AND (" + actionQuery + ")";
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " Exception in auditMFAEnrollmentFilter  method:: ", (Throwable)var9);
      }

      return query;
   }

   public String getMFAUsageAuditUnionQuery(JSONObject inputData) {
      return this.constructMFAUsageAuditReportQuery(inputData, "SSPMFAAudit", "SSPAuthenticatorAudit");
   }

   public String getBackupCodeUsageQuery(JSONObject inputHash) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         unionQuery.append(this.constructMFAUsageAuditReportQuery(inputHash, "SSPMFAAudit", "SSPAuthenticatorAudit"));
         if (unionQuery.length() > 0) {
            unionQuery.append(" UNION ALL ");
         }

         unionQuery.append(this.getMFAEnrollmentAuditUnionQuery(inputHash));
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, " Exception in getBackupCodeUsageQuery  method:: ", (Throwable)var4);
      }

      return unionQuery.toString();
   }

   private String getBackupCodeUsageSubQuery(
      String baseTableName,
      String authAuditTableName,
      JSONObject inputData,
      String whereClause,
      String domainName,
      ArrayList ouList,
      long fromTime,
      long toTime,
      boolean inheritChildOus
   ) {
      StringBuffer subQuery = new StringBuffer();

      try {
         JSONArray columnList = inputData.optJSONArray("COLUMN_LIST");
         subQuery = subQuery.append("SELECT ");

         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnObject = columnList.optJSONObject(i);
            String columnName = columnObject.optString("ATTRIB_COLUMN_NAME");
            if ("ENROLLED_BY".equalsIgnoreCase(columnName)) {
               if (baseTableName.contains("SSPMFAAudit")) {
                  subQuery.append(baseTableName + "." + "NAME" + " AS ENROLLED_BY , '' AS ENROLLED_BY_DOMAIN_NAME");
               } else {
                  subQuery.append(baseTableName + "." + columnName + ", " + baseTableName + ".ENROLLED_BY_DOMAIN_NAME");
               }
            } else if (columnName.equalsIgnoreCase("STATUS_MESSAGE") && !StringUtil.isEmpty(authAuditTableName)) {
               subQuery.append(authAuditTableName + "." + columnName);
            } else if (columnObject.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase("TIME") && !StringUtil.isEmpty(authAuditTableName)) {
               subQuery.append(authAuditTableName + ".TIME");
            } else if (columnObject.optString("TABLE_NAME").equalsIgnoreCase("SSPMFAAudit")) {
               subQuery.append(baseTableName + "." + columnName);
            } else if (columnObject.optString("TABLE_NAME").equalsIgnoreCase("ACCESS_IP")) {
               subQuery.append(baseTableName + "." + columnName);
            } else if (columnName.equalsIgnoreCase("AUDIT_TYPE_DISPLAY_NAME")) {
               subQuery.append(
                  "'" + (baseTableName.contains("SSPMFAAudit") ? "Backup Code Verification" : "Backup Code Generation") + "' AS AUDIT_TYPE_DISPLAY_NAME"
               );
            } else if (columnName.equalsIgnoreCase("MODULE_DISPLAY_NAME")) {
               subQuery.append((baseTableName.contains("SSPMFAAudit") ? "SSPMFAEndpointModule" : "SSPMFAEnrollmentAuditModule") + "." + columnName);
            } else {
               subQuery.append(columnObject.optString("TABLE_NAME") + "." + columnName);
            }

            subQuery.append(" , ");
         }

         subQuery.append(baseTableName + ".AUDIT_ID ");
         if (subQuery.length() > 0) {
            subQuery.append(" FROM " + baseTableName)
               .append(" INNER JOIN SSPMFAAuditType on " + baseTableName + ".AUDIT_TYPE_ID = " + "SSPMFAAuditType" + ".AUDIT_TYPE_ID");
            if (!StringUtil.isEmpty(authAuditTableName)) {
               subQuery.append(" INNER JOIN " + authAuditTableName + " on " + baseTableName + "." + "AUDIT_ID" + " = " + authAuditTableName + "." + "AUDIT_ID");
            }

            String moduleTableName = baseTableName.contains("SSPMFAAudit") ? "SSPMFAEndpointModule" : "SSPMFAEnrollmentAuditModule";
            subQuery.append(
               " INNER JOIN "
                  + moduleTableName
                  + " on "
                  + baseTableName
                  + "."
                  + (baseTableName.contains("SSPMFAAudit") ? "ENDPOINT_MODULE_ID" : "MODULE_ID")
                  + " = "
                  + moduleTableName
                  + "."
                  + "MODULE_ID"
            );
            subQuery.append(" INNER JOIN SSPMFAAccessMode on " + baseTableName + "." + "ACCESS_MODE_ID" + " = " + "SSPMFAAccessMode" + "." + "ACCESS_MODE_ID");
         }

         if (!StringUtil.isEmpty(domainName)) {
            boolean isNonADDomain = com.manageengine.adssp.server.util.CommonUtil.isNonADDomain(domainName);
            String domainTableName = isNonADDomain ? "AaaLogin" : DomainUtil.getDomainUserTableName(domainName);
            subQuery.append(" INNER JOIN " + domainTableName + " USERS on " + baseTableName + ".NAME = USERS." + (isNonADDomain ? "NAME" : "SAM_ACCOUNT_NAME"));
            if (com.manageengine.adssp.server.util.CommonUtil.isADDomain(domainName)) {
               subQuery = subQuery.append(" WHERE " + baseTableName + ".DOMAIN_NAME = '").append(domainName).append("'");
            } else {
               subQuery = subQuery.append(" WHERE USERS.DOMAINNAME = '")
                  .append(domainName)
                  .append("'")
                  .append(" AND ")
                  .append(baseTableName + "." + "DOMAIN_NAME" + " = '")
                  .append(domainName)
                  .append("'  ");
            }

            if (ouList != null) {
               int size = ouList.size();
               String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

               for (int i = 0; i < size; i++) {
                  String ouName = (String)ouList.get(i);
                  if (ouName != null) {
                     if (i == 0) {
                        subQuery.append(" AND (");
                     }

                     appendOUCriteria(subQuery, ouName, dbServerName, inheritChildOus);
                     if (i != size - 1) {
                        subQuery.append(" OR ");
                     } else {
                        subQuery.append(")");
                     }
                  }
               }
            }
         }

         subQuery = subQuery.append(" AND (" + (StringUtil.isEmpty(authAuditTableName) ? baseTableName : authAuditTableName) + ".TIME BETWEEN ")
            .append(fromTime)
            .append(" AND ")
            .append(toTime)
            .append(")");
         if (whereClause != null && whereClause.length() > 0) {
            subQuery = subQuery.append(" AND (").append(whereClause).append(")");
         }

         if (!StringUtil.isEmpty(authAuditTableName)) {
            subQuery = subQuery.append(" AND ").append(authAuditTableName).append(".AUTHENTICATOR_ID = " + MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID);
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, " Exception in getBackupCodeUsageSubQuery  method:: ", (Throwable)var20);
      }

      return subQuery.toString();
   }

   private String getMFAUsageSubQuery(
      String baseTable,
      String authAuditTableName,
      JSONObject reportData,
      String whereClause,
      String domainName,
      ArrayList ouList,
      long fromTime,
      long toTime,
      boolean inheritChildOUs
   ) {
      StringBuffer sql = new StringBuffer();

      try {
         JSONArray columnList = reportData.optJSONArray("COLUMN_LIST");
         sql = sql.append("SELECT ");

         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnObject = columnList.optJSONObject(i);
            String columnTableName = columnObject.optString("TABLE_NAME").equalsIgnoreCase("SSPMFAAudit")
               ? baseTable
               : (columnObject.optString("TABLE_NAME").contains("SSPAuthenticatorAudit") ? authAuditTableName : columnObject.optString("TABLE_NAME"));
            String columnName = columnObject.optString("ATTRIB_COLUMN_NAME");
            if ((!columnName.equalsIgnoreCase("AUTHENTICATOR_CONFIG_NAME") || 118 == reportData.optInt("REPORT_ID"))
               && !columnName.equalsIgnoreCase("NO_OF_ATTEMPT")) {
               sql.append(columnTableName + "." + columnName + ", ");
            }
         }

         if (118 == reportData.optInt("REPORT_ID")) {
            sql.append(
               authAuditTableName + ".AUTHENTICATOR_ID, " + authAuditTableName + ".STATUS_TYPE, " + authAuditTableName + ".TIME AS AUTH_FAILURE_TIME , "
            );
         }

         sql.append(baseTable + ".AUDIT_ID, '" + baseTable + "' AS BASE_TABLE ");
         if (sql.length() > 0) {
            sql.append(" FROM " + baseTable)
               .append(" LEFT JOIN " + authAuditTableName + " on " + baseTable + ".AUDIT_ID = " + authAuditTableName + ".AUDIT_ID");
            sql.append(" INNER JOIN SSPMFAEndpointModule on " + baseTable + "." + "ENDPOINT_MODULE_ID" + " = " + "SSPMFAEndpointModule" + "." + "MODULE_ID");
            sql.append(" INNER JOIN SSPMFAAccessMode on " + baseTable + "." + "ACCESS_MODE_ID" + " = " + "SSPMFAAccessMode" + "." + "ACCESS_MODE_ID");
         }

         if (domainName != null) {
            Boolean isNonADDomain = com.manageengine.adssp.server.util.CommonUtil.isNonADDomain(domainName);
            String domainTableName = isNonADDomain ? "AaaLogin" : DomainUtil.getDomainUserTableName(domainName);
            sql.append(" INNER JOIN " + domainTableName + " USERS on " + baseTable + ".NAME = USERS." + (isNonADDomain ? "NAME" : "SAM_ACCOUNT_NAME"));
            if (com.manageengine.adssp.server.util.CommonUtil.isADDomain(domainName)) {
               sql = sql.append(" WHERE " + baseTable + ".DOMAIN_NAME = '").append(domainName).append("'");
            } else {
               sql = sql.append(" WHERE USERS.DOMAINNAME = '")
                  .append(domainName)
                  .append("'")
                  .append(" AND ")
                  .append(baseTable + "." + "DOMAIN_NAME" + " = '")
                  .append(domainName)
                  .append("'  ");
            }

            if (ouList != null) {
               int size = ouList.size();
               String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

               for (int ix = 0; ix < size; ix++) {
                  String ouName = (String)ouList.get(ix);
                  if (ouName != null) {
                     if (ix == 0) {
                        sql.append(" AND (");
                     }

                     appendOUCriteria(sql, ouName, dbServerName, inheritChildOUs);
                     if (ix != size - 1) {
                        sql.append(" OR ");
                     } else {
                        sql.append(")");
                     }
                  }
               }
            }
         }

         if (118 == reportData.optInt("REPORT_ID")) {
            sql = sql.append(" AND " + authAuditTableName + ".TIME BETWEEN ").append(fromTime).append(" AND ").append(toTime);
         } else {
            sql = sql.append(" AND " + baseTable + ".TIME BETWEEN ").append(fromTime).append(" AND ").append(toTime);
         }

         if (whereClause != null && whereClause.length() > 0) {
            sql = sql.append(" AND (").append(whereClause).append(")");
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, " Exception in getMFAUsageSubQuery  method:: ", (Throwable)var20);
      }

      return sql.toString();
   }

   private String auditApplicationsReportFilter(JSONArray filterArray, String baseTable) {
      String query = "";

      try {
         String filterQuery = "";
         String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

         for (int index = 0; index < filterArray.length(); index++) {
            JSONObject eachFilter = filterArray.getJSONObject(index);
            String filterColumnName = eachFilter.optString("COLUMN_NAME");
            if (filterColumnName.equalsIgnoreCase("ERROR_MESSAGE")) {
               eachFilter.put("COLUMN_NAME", baseTable.contains("IDMFAppAccessAudit") ? "ACCESS_STATUS" : "IS_SUCCESS");
               eachFilter.put("FILTER_VALUE", eachFilter.optString("FILTER_VALUE").equalsIgnoreCase("adssp.common.text.success") ? "1" : "0");
            }

            filterQuery = filterQuery + this.generateFilterQuery(eachFilter, baseTable, dbServerName, index, "APPLICATIONS_AUDIT");
         }

         if (!filterQuery.equals("")) {
            query = " AND (" + filterQuery + ")";
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in auditApplicationFilter", (Throwable)var9);
      }

      return query;
   }

   private String auditMFAUsageFilter(JSONArray filterArray, JSONObject reportData, String baseTableName) {
      String query = "";

      try {
         String actionQuery = "";
         String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

         for (int i = 0; i < filterArray.length(); i++) {
            JSONObject filterColObj = filterArray.getJSONObject(i);
            actionQuery = actionQuery
               + this.generateFilterQuery(
                  filterColObj, baseTableName, dbServerName, i, reportData.optString("ACTION_TYPE", "MFA_USAGE"), reportData.optString("DOMAIN_NAME")
               );
         }

         if (!StringUtil.isEmpty(actionQuery)) {
            query = query + " AND (" + actionQuery + ")";
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " Exception in auditMFAUsageFilter  method:: ", (Throwable)var9);
      }

      return query;
   }

   public String constructMFAUsageAuditReportQuery(JSONObject inputData, String baseTableName, String authAuditTableName) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = inputData.optLong("FROM_TIME");
         long toTime = inputData.optLong("TO_TIME");
         String filters = inputData.optString("FILTER_ARRAY");
         String searchString = inputData.optString("SEARCH_STRING");
         String domainName = inputData.optString("DOMAIN_NAME");
         String auditType = inputData.optString("AUDIT_TYPE", null);
         String reportType = inputData.optString("ACTION_TYPE", "");
         JSONArray ouArray = inputData.optJSONArray("OULIST");
         JSONArray columnList = inputData.optJSONArray("COLUMN_LIST");
         String whereClause = !StringUtil.isEmpty(auditType.trim()) && 118 != inputData.optInt("REPORT_ID") ? this.getWhereClause(auditType) : "";
         ArrayList ouList = new ArrayList();
         boolean inheritChildOUs = inputData.optBoolean("INHERIT_CHILD_OUS", true);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         JSONArray filterArray = new JSONArray();
         if (!StringUtil.isEmpty(filters)) {
            filterArray = new JSONArray(new JSONTokener(filters));
         }

         DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, baseTableName));
         if (!dataObject.isEmpty()) {
            DataObject authTableDataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, authAuditTableName));
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               Row authTableDataObjectRow = authTableDataObject.getRow(
                  "SSPMETATABLE",
                  new Criteria(
                     Column.getColumn("SSPMETATABLE", "LOOKUP_TABLENAME"), authAuditTableName + lookUpTableName.substring(lookUpTableName.lastIndexOf("_")), 0
                  )
               );
               String authTableName = (String)authTableDataObjectRow.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName) && ReportUtil.isAuditTableExist(authTableName)) {
                  if (unionQuery.length() > 0) {
                     unionQuery.append(" UNION ALL ");
                  }

                  String filterCrit = null;
                  String subQuery = null;
                  if ("MFA_USAGE".equalsIgnoreCase(reportType)) {
                     filterCrit = this.auditMFAUsageFilter(filterArray, inputData, lookUpTableName);
                     if (auditType.contains("'MFA_VERIFICATION_FAILURE'")) {
                        whereClause = "(" + authTableName + "." + "STATUS_TYPE" + " != " + 1 + ") ";
                     }

                     subQuery = this.getMFAUsageSubQuery(
                        lookUpTableName, authTableName, inputData, whereClause, domainName, ouList, fromTime, toTime, inheritChildOUs
                     );
                  } else if ("BACKUP_CODE_USAGE".equalsIgnoreCase(reportType)) {
                     filterCrit = this.auditMFAUsageFilter(filterArray, inputData, lookUpTableName);
                     subQuery = this.getBackupCodeUsageSubQuery(
                        lookUpTableName,
                        authTableName,
                        inputData,
                        authTableName + ".AUTHENTICATOR_ID = '" + MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID + "'",
                        domainName,
                        ouList,
                        fromTime,
                        toTime,
                        inheritChildOUs
                     );
                  }

                  unionQuery.append(subQuery);
                  unionQuery.append(filterCrit).append(this.quickSearchQuery(searchString, lookUpTableName, columnList));
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTableName)) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            String filterCrit = "";
            String subQuery = "";
            if ("MFA_USAGE".equalsIgnoreCase(reportType)) {
               filterCrit = this.auditMFAUsageFilter(filterArray, inputData, baseTableName);
               if (auditType.contains("'MFA_VERIFICATION_FAILURE'")) {
                  whereClause = "(" + authAuditTableName + "." + "STATUS_TYPE" + " != " + 1 + ") ";
               }

               subQuery = this.getMFAUsageSubQuery(
                  baseTableName, authAuditTableName, inputData, whereClause, domainName, ouList, fromTime, toTime, inheritChildOUs
               );
            } else if ("BACKUP_CODE_USAGE".equalsIgnoreCase(reportType)) {
               filterCrit = this.auditMFAUsageFilter(filterArray, inputData, baseTableName);
               subQuery = this.getBackupCodeUsageSubQuery(
                  baseTableName,
                  authAuditTableName,
                  inputData,
                  authAuditTableName + ".AUTHENTICATOR_ID = '" + MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID + "'",
                  domainName,
                  ouList,
                  fromTime,
                  toTime,
                  inheritChildOUs
               );
            }

            unionQuery.append(subQuery);
            unionQuery.append(filterCrit).append(this.quickSearchQuery(searchString, baseTableName, columnList));
         }
      } catch (Exception var29) {
         LOGGER.log(Level.SEVERE, "Exception in constructMFAUsageAuditReportQuery method :: ", (Throwable)var29);
      }

      return unionQuery.toString();
   }

   public String getMFAEnrollmentAuditStatusQuery(String baseTable, JSONObject inputHash, String auditIds) {
      StringBuffer statusQuery = new StringBuffer();

      try {
         long fromTime = inputHash.optLong("FROM_TIME");
         long toTime = inputHash.optLong("TO_TIME");
         DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, baseTable));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  statusQuery.append(
                     "SELECT STATUS_MESSAGE AS ERROR_MESSAGE, STATUS_TYPE AS STATUS, AUDIT_ID FROM "
                        + lookUpTableName
                        + " WHERE AUDIT_ID IN ("
                        + auditIds
                        + ") UNION ALL "
                  );
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTable)) {
            statusQuery.append(
               "SELECT STATUS_MESSAGE AS ERROR_MESSAGE, STATUS_TYPE AS STATUS, AUDIT_ID FROM " + baseTable + " WHERE AUDIT_ID IN (" + auditIds + ")"
            );
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getMFAEnrollmentAuditStatusQuery method ::", (Throwable)var13);
      }

      return statusQuery.toString();
   }

   public String getMFAUsageAuditStatusQuery(String baseTable, JSONObject inputHash, String auditIds) {
      StringBuffer statusQuery = new StringBuffer();

      try {
         long fromTime = inputHash.optLong("FROM_TIME");
         long toTime = inputHash.optLong("TO_TIME");
         DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, baseTable));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  statusQuery.append(
                     "SELECT STATUS_MESSAGE AS ERROR_MESSAGE, STATUS_TYPE AS STATUS, AUDIT_ID FROM "
                        + lookUpTableName
                        + " WHERE AUDIT_ID IN ("
                        + auditIds
                        + ") UNION ALL "
                  );
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTable)) {
            statusQuery.append(
               "SELECT STATUS_MESSAGE AS ERROR_MESSAGE, STATUS_TYPE AS STATUS, AUDIT_ID FROM " + baseTable + " WHERE AUDIT_ID IN (" + auditIds + ")"
            );
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getMFAUsageAuditStatusQuery method ::", (Throwable)var13);
      }

      return statusQuery.toString();
   }

   public String getAuditStatusQuery(String baseTable, JSONObject inputHash, String auditIds) {
      StringBuffer statusQuery = new StringBuffer();

      try {
         long fromTime = inputHash.optLong("FROM_TIME");
         long toTime = inputHash.optLong("TO_TIME");
         DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, baseTable));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  statusQuery.append("SELECT ERROR_MESSAGE, STATUS, AUDIT_ID FROM " + lookUpTableName + " WHERE AUDIT_ID IN (" + auditIds + ") UNION ALL ");
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTable)) {
            statusQuery.append("SELECT ERROR_MESSAGE, STATUS, AUDIT_ID FROM " + baseTable + " WHERE AUDIT_ID IN (" + auditIds + ")");
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getAuditStatusQuery method ::", (Throwable)var13);
      }

      return statusQuery.toString();
   }

   public String getApplicationAccessStatusQuery(JSONObject inputHash, String auditIds) {
      StringBuffer statusQuery = new StringBuffer();

      try {
         String baseTable = "IDMFAppAccessAudit";
         long fromTime = inputHash.optLong("FROM_TIME");
         long toTime = inputHash.optLong("TO_TIME");
         DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, baseTable));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  statusQuery.append(
                     "SELECT REMARKS as ERROR_MESSAGE, ACCESS_STATUS as STATUS, ACCESS_ID as AUDIT_ID FROM "
                        + lookUpTableName
                        + " WHERE ACCESS_ID IN ("
                        + auditIds
                        + ") UNION ALL "
                  );
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTable)) {
            statusQuery.append(
               "SELECT REMARKS as ERROR_MESSAGE, ACCESS_STATUS as STATUS, ACCESS_ID as AUDIT_ID FROM " + baseTable + " WHERE ACCESS_ID IN (" + auditIds + ")"
            );
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getApplicationAccessStatusQuery method :: " + var13.getMessage(), (Throwable)var13);
      }

      return statusQuery.toString();
   }

   public String getUserProvisioningStatusQuery(JSONObject inputHash, String auditIds) {
      StringBuffer statusQuery = new StringBuffer();

      try {
         String baseTable = "SSPAppUserProvisionDetails";
         long fromTime = inputHash.optLong("FROM_TIME");
         long toTime = inputHash.optLong("TO_TIME");
         DataObject dataObject = DBUtil.getPersistence().get(ReportUtil.metaDataQuery(fromTime, toTime, baseTable));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (ReportUtil.isAuditTableExist(lookUpTableName)) {
                  statusQuery.append(
                     "SELECT STATUS as ERROR_MESSAGE, IS_SUCCESS as STATUS, UNIQUE_ID as AUDIT_ID FROM "
                        + lookUpTableName
                        + " WHERE UNIQUE_ID IN ("
                        + auditIds
                        + ") UNION ALL "
                  );
               }
            }
         }

         if (ReportUtil.isAuditTableExist(baseTable)) {
            statusQuery.append(
               "SELECT STATUS as ERROR_MESSAGE, IS_SUCCESS as STATUS, UNIQUE_ID as AUDIT_ID FROM " + baseTable + " WHERE UNIQUE_ID IN (" + auditIds + ")"
            );
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getUserProvisioningStatusQuery method :: " + var13.getMessage(), (Throwable)var13);
      }

      return statusQuery.toString();
   }

   public String getMFAEnrollmentAuditGroupByQuery(StringBuffer subQuery, JSONObject reportData) {
      StringBuffer completeQuery = new StringBuffer();
      String selectQuery = "";
      completeQuery.append(
         "SELECT NAME, POLICY_NAME, MODULE_DISPLAY_NAME, ACCESS_MODE_DISPLAY_NAME, ACCESS_HOST_NAME, ACCESS_IP,  MAX(TIME) as TIME, AUTHENTICATOR_CONFIG_NAME, AUTHENTICATOR_ID, ENROLLED_BY, ENROLLED_BY_DOMAIN_NAME, SCHEDULE_NAME, MAX(AUDIT_ID) AS AUDIT_ID, COUNT(*) AS NO_OF_ATTEMPT FROM ("
      );
      completeQuery.append(subQuery);
      completeQuery.append(
         ") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.POLICY_NAME, groupQuery.MODULE_DISPLAY_NAME, groupQuery.ACCESS_MODE_DISPLAY_NAME, groupQuery.ACCESS_HOST_NAME, groupQuery.ACCESS_IP, groupQuery.AUTHENTICATOR_CONFIG_NAME, groupQuery.AUTHENTICATOR_ID, groupQuery.ENROLLED_BY, groupQuery.ENROLLED_BY_DOMAIN_NAME, groupQuery.SCHEDULE_NAME"
      );
      String sortColumn = reportData.optString("SORT_COLUMN", "TIME");
      boolean ascending = reportData.optBoolean("ASCENDING", true);
      return this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
   }

   public String getMFAUsageGroupByQuery(String reportType, StringBuffer subQuery, JSONObject reportData) {
      StringBuffer completeQuery = new StringBuffer();
      String selectQuery = "";
      if ("BACKUP_CODE_USAGE".equalsIgnoreCase(reportType)) {
         completeQuery.append(
            "SELECT NAME, POLICY_NAME, AUDIT_TYPE_DISPLAY_NAME, MODULE_DISPLAY_NAME, ACCESS_MODE_DISPLAY_NAME, ACCESS_HOST_NAME, ACCESS_IP, ENROLLED_BY, ENROLLED_BY_DOMAIN_NAME, TIME as TIME, MAX(AUDIT_ID) AS AUDIT_ID, STATUS_MESSAGE FROM ("
         );
         completeQuery.append(subQuery);
         completeQuery.append(
            ") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.POLICY_NAME, groupQuery.AUDIT_TYPE_DISPLAY_NAME, groupQuery.MODULE_DISPLAY_NAME, groupQuery.ENROLLED_BY, groupQuery.ENROLLED_BY_DOMAIN_NAME, groupQuery.ACCESS_MODE_DISPLAY_NAME, groupQuery.ACCESS_HOST_NAME, groupQuery.ACCESS_IP, groupQuery.TIME, groupQuery.STATUS_MESSAGE"
         );
      } else if (118 == reportData.optInt("REPORT_ID")) {
         completeQuery.append(
            "SELECT NAME, POLICY_NAME, MODULE_DISPLAY_NAME, ACCESS_MODE_DISPLAY_NAME, ACCESS_HOST_NAME, ACCESS_IP, AUTHENTICATOR_ID, AUTHENTICATOR_CONFIG_NAME, MAX(TIME) as TIME, MAX(AUDIT_ID) AS AUDIT_ID, COUNT(*) AS NO_OF_ATTEMPT FROM ("
         );
         completeQuery.append(subQuery);
         completeQuery.append(
            ") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.POLICY_NAME, groupQuery.MODULE_DISPLAY_NAME, groupQuery.ACCESS_MODE_DISPLAY_NAME, groupQuery.ACCESS_HOST_NAME, groupQuery.ACCESS_IP, groupQuery.AUTHENTICATOR_ID, groupQuery.AUTHENTICATOR_CONFIG_NAME"
         );
      } else {
         completeQuery.append(
            "SELECT NAME, POLICY_NAME, MODULE_DISPLAY_NAME, ACCESS_MODE_DISPLAY_NAME, BASE_TABLE AS BASE_TABLE, ACCESS_HOST_NAME, ACCESS_IP, TIME as TIME, MAX(AUDIT_ID) AS AUDIT_ID, STATUS_MESSAGE, COUNT(*) AS NO_OF_ATTEMPT FROM ("
         );
         completeQuery.append(subQuery);
         completeQuery.append(
            ") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.POLICY_NAME, groupQuery.MODULE_DISPLAY_NAME, groupQuery.ACCESS_MODE_DISPLAY_NAME, groupQuery.ACCESS_HOST_NAME, groupQuery.ACCESS_IP,groupQuery.TIME, groupQuery.BASE_TABLE, groupQuery.STATUS_MESSAGE"
         );
      }

      String sortColumn = reportData.optString("SORT_COLUMN", "TIME");
      boolean ascending = reportData.optBoolean("ASCENDING", true);
      return this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
   }

   public String getSSPActionGroupByQuery(StringBuffer subQuery, JSONObject reportData) {
      StringBuffer completeQuery = new StringBuffer();
      String selectQuery = "";
      completeQuery.append("SELECT NAME, LOGIN_ID, USER_ID, HOST, IP, TYPE, MAX(TIME) AS TIME, MAX(AUDIT_ID) AS AUDIT_ID, COUNT(*) AS NO_OF_ATTEMPT FROM (");
      completeQuery.append(subQuery);
      completeQuery.append(") AS groupQuery GROUP BY groupQuery.NAME, groupQuery.IP, groupQuery.LOGIN_ID, groupQuery.USER_ID,groupQuery.HOST, groupQuery.TYPE");
      String sortColumn = reportData.optString("SORT_COLUMN", "TIME");
      boolean ascending = reportData.optBoolean("ASCENDING", true);
      return this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
   }

   public String getUserAttemptsGroupByQuery(StringBuffer subQuery, JSONObject reportData) {
      StringBuffer completeQuery = new StringBuffer();
      String selectQuery = "";
      completeQuery.append(
         "SELECT LOGIN_NAME, DOMAIN_NAME, POLICY_NAME, CA_RULE_NAME, HOST, IP, MAX(TIME) as TIME, TYPE, MAX(AUDIT_ID) AS AUDIT_ID, COUNT(*) AS NO_OF_ATTEMPT FROM ("
      );
      completeQuery.append(subQuery);
      completeQuery.append(
         ") AS groupQuery GROUP BY groupQuery.LOGIN_NAME, groupQuery.IP, groupQuery.DOMAIN_NAME, groupQuery.POLICY_NAME, groupQuery.CA_RULE_NAME, groupQuery.HOST, groupQuery.TYPE"
      );
      String sortColumn = reportData.optString("SORT_COLUMN", "TIME");
      boolean ascending = reportData.optBoolean("ASCENDING", true);
      return this.addSortColumn(completeQuery.toString(), sortColumn, ascending);
   }

   private static void appendOUCriteria(StringBuffer sql, String ouName, String dbServerName, boolean inheritChildOUs) {
      if (inheritChildOUs) {
         sql.append(" DN_STRING like '%").append(QueryUtil.escapeDBSpecificSpecialChars(ouName, 2)).append("'");
      } else {
         String ouCanonicalName = StringUtil.getCanonicalName(ouName);
         sql.append(" OU_NAME ='").append(QueryUtil.escapeDBSpecificSpecialChars(ouCanonicalName, 0)).append("'");
      }

      if (inheritChildOUs && "mysql".equalsIgnoreCase(dbServerName)) {
         sql.append(" escape '\\\\'");
      } else if (inheritChildOUs && "mssql".equalsIgnoreCase(dbServerName)) {
         sql.append(" escape '\\'");
      }
   }
}
