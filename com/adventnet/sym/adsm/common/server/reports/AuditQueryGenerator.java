package com.adventnet.sym.adsm.common.server.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.mysql.QueryGenerator;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.QueryUtil;
import com.manageengine.adssp.server.reports.AuditMgmtUtil;
import com.manageengine.adssp.server.util.OUUtil;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class AuditQueryGenerator implements QueryGenerator {
   protected String[] tableNames = new String[]{"SSPAudit", "SSPSTEMailAudit"};
   protected String[] fkColumns = new String[]{"LOGIN_ID", "USER_UNIQUE_ID"};
   protected String[] referenceTableNames = new String[]{"AaaLogin", "SSPSTEDeliveryStatus"};
   private static Logger logger = Logger.getLogger(AuditQueryGenerator.class.getName());

   @Override
   public String generateQuery(String reportType, Hashtable inputHash) throws Exception {
      return "USER_ATTEMPTS".equalsIgnoreCase(reportType)
         ? this.getUserAttemptsAuditUnionQuery(inputHash)
         : ("NOTIFICATION".equalsIgnoreCase(reportType) ? this.getNotifyAuditUnionQuery(inputHash) : this.getActionAuditUnionQuery(inputHash));
   }

   @Override
   public String getNavigationQuery(String query, int numOfObjects, int startIndex, String sortColumn) {
      return query + " LIMIT " + numOfObjects + " offset " + startIndex;
   }

   @Override
   public String moveOrRenameQuery(String tableName, String newTableName) {
      return "ALTER TABLE " + tableName + " RENAME " + newTableName + ";";
   }

   public String exportAuditQuery(String reportType, Hashtable inputHash) {
      try {
         String innerQuery = "USER_ATTEMPTS".equalsIgnoreCase(reportType)
            ? this.getUserAttemptsAuditUnionQuery(inputHash)
            : ("NOTIFICATION".equalsIgnoreCase(reportType) ? this.getNotifyAuditUnionQuery(inputHash) : this.getActionAuditUnionQuery(inputHash));
         Object ascending = inputHash.get("ASCENDING");
         return this.addSortColumn(innerQuery, (String)inputHash.get("SORT_COLUMN"), ascending != null ? (Boolean)ascending : false);
      } catch (Exception var5) {
         var5.printStackTrace();
         return null;
      }
   }

   public String addSortColumn(String query, String sortColumn, boolean ascending) {
      if (sortColumn != null) {
         if (!ascending) {
            query = query + " order by " + sortColumn + " desc ";
         } else {
            query = query + " order by " + sortColumn;
         }
      }

      return query;
   }

   public String getPreviousAttemptQuery(Properties props, String reportType) {
      return null;
   }

   public String getActionAuditUnionQuery(Hashtable inputHash) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = (Long)inputHash.get("FROM_TIME");
         long toTime = (Long)inputHash.get("TO_TIME");
         String filter = (String)inputHash.get("FILTER");
         long filterAsBit = filter != null ? Long.parseLong(filter) : 0L;
         String domainName = (String)inputHash.get("DOMAIN_NAME");
         String searchString = (String)inputHash.get("SEARCH_STRING");
         String auditType = inputHash.get("AUDIT_TYPE").toString();
         ArrayList ouList = (ArrayList)inputHash.get("OULIST");
         if (ouList != null && ouList.size() > 0) {
            ouList = OUUtil.getParentOUs(ouList);
         }

         String filterCrit = this.auditActionFilter(filterAsBit);
         DataObject dataObject = CommonUtil.getPersistence().get(AuditReportHandler.metaDataQuery(fromTime, toTime, "SSPAudit"));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (unionQuery.length() > 0) {
                  unionQuery.append(" UNION ALL ");
               }

               unionQuery.append(this.getActionSubQuery(lookUpTableName, this.getWhereClause(auditType, filterAsBit), domainName, ouList, fromTime, toTime));
               unionQuery.append(filterCrit).append(this.quickSearchQuery(searchString, lookUpTableName));
            }
         }

         if (AuditReportHandler.isAuditTableExist("SSPAudit")) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            unionQuery.append(this.getActionSubQuery("SSPAudit", this.getWhereClause(auditType, filterAsBit), domainName, ouList, fromTime, toTime));
            unionQuery.append(filterCrit).append(this.quickSearchQuery(searchString, "SSPAudit"));
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return unionQuery.toString();
   }

   public String getNotifyAuditUnionQuery(Hashtable inputHash) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = (Long)inputHash.get("FROM_TIME");
         long toTime = (Long)inputHash.get("TO_TIME");
         String filter = (String)inputHash.get("FILTER");
         long filterAsBit = filter != null ? Long.parseLong(filter) : 0L;
         String searchString = (String)inputHash.get("SEARCH_STRING");
         String domainName = (String)inputHash.get("DOMAIN_NAME");
         ArrayList ouList = (ArrayList)inputHash.get("OULIST");
         if (ouList != null && ouList.size() > 0) {
            ouList = OUUtil.getParentOUs(ouList);
         }

         String criteria = "";
         String actionQuery = "";
         String[] arrayOfCriteria = new String[0];
         if (filterAsBit != Long.parseLong("4413477363710")) {
            arrayOfCriteria = this.auditNotifyFilter(filterAsBit);
         }

         if (arrayOfCriteria.length > 0) {
            criteria = arrayOfCriteria[0];
            actionQuery = arrayOfCriteria[1];
         }

         DataObject dataObject = CommonUtil.getPersistence().get(AuditReportHandler.metaDataQuery(fromTime, toTime, "SSPNotificationAudit"));
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (unionQuery.length() > 0) {
                  unionQuery.append(" UNION ALL ");
               }

               unionQuery.append(this.getNotifySubQuery(lookUpTableName, domainName, ouList, fromTime, toTime));
               unionQuery.append(criteria).append(this.quickSearchQuery(searchString, lookUpTableName));
            }
         }

         if (AuditReportHandler.isAuditTableExist("SSPNotificationAudit")) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            unionQuery.append(this.getNotifySubQuery("SSPNotificationAudit", domainName, ouList, fromTime, toTime));
            unionQuery.append(criteria).append(this.quickSearchQuery(searchString, "SSPNotificationAudit"));
         }

         if (AuditReportHandler.isFilterEnabled(4L, filterAsBit)
            || AuditReportHandler.isFilterEnabled(8L, filterAsBit)
            || AuditReportHandler.isFilterEnabled(33554432L, filterAsBit)
            || AuditReportHandler.isFilterEnabled(67108864L, filterAsBit)) {
            DataObject backUpObj = CommonUtil.getPersistence().get(AuditReportHandler.metaDataQuery(fromTime, toTime, "SSPSTEMailAudit"));
            if (!backUpObj.isEmpty()) {
               Iterator Itr = backUpObj.getRows("SSPMETATABLE");

               while (Itr.hasNext()) {
                  Row row = (Row)Itr.next();
                  String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
                  if (unionQuery.length() > 0) {
                     unionQuery.append(" UNION ALL ");
                  }

                  unionQuery.append(this.getNotifySubQuery(lookUpTableName, domainName, ouList, fromTime, toTime));
                  unionQuery.append(criteria).append(this.quickSearchQuery(searchString, lookUpTableName));
               }
            }

            if (AuditReportHandler.isAuditTableExist("SSPSTEMailAudit")) {
               if (unionQuery.length() > 0) {
                  unionQuery.append(" UNION ALL ");
               }

               unionQuery.append(this.getNotifySubQuery("SSPSTEMailAudit", domainName, ouList, fromTime, toTime));
               unionQuery.append(criteria).append(this.quickSearchQuery(searchString, "SSPSTEMailAudit"));
            }
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return unionQuery.toString();
   }

   public String getUserAttemptsAuditUnionQuery(Hashtable inputHash) {
      StringBuffer unionQuery = new StringBuffer();

      try {
         long fromTime = (Long)inputHash.get("FROM_TIME");
         long toTime = (Long)inputHash.get("TO_TIME");
         String filter = (String)inputHash.get("FILTER");
         long filterAsBit = filter != null ? Long.parseLong(filter) : 0L;
         String searchString = (String)inputHash.get("SEARCH_STRING");
         String baseTable = "SSPUserAttemptsAudit";
         String filterAndSearchCrit = "";
         if (!filter.equals("26544644687360") || searchString != null && !searchString.equals("")) {
            filterAndSearchCrit = this.auditUserAttemptsFilter(searchString, filterAsBit, baseTable);
         }

         DataObject dataObject = CommonUtil.getPersistence().get(AuditReportHandler.metaDataQuery(fromTime, toTime, baseTable));
         String[] colList = AuditMgmtUtil.getInstance().getColList(baseTable.toUpperCase());
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("SSPMETATABLE");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               if (unionQuery.length() > 0) {
                  unionQuery.append(" UNION ALL ");
               }

               unionQuery.append(this.getUserAttemptsSubQuery(lookUpTableName, colList, fromTime, toTime));
               unionQuery.append(filterAndSearchCrit).append(this.quickSearchQuery(searchString, lookUpTableName));
            }
         }

         if (AuditReportHandler.isAuditTableExist(baseTable)) {
            if (unionQuery.length() > 0) {
               unionQuery.append(" UNION ALL ");
            }

            unionQuery.append(this.getUserAttemptsSubQuery(baseTable, colList, fromTime, toTime));
            unionQuery.append(filterAndSearchCrit).append(this.quickSearchQuery(searchString, baseTable));
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return unionQuery.toString();
   }

   private String getActionSubQuery(String baseTable, String whereClause, String domainName, ArrayList ouList, long fromTime, long toTime) {
      StringBuffer sql = null;

      try {
         sql = new StringBuffer("SELECT  AaaLogin.DOMAINNAME as DOMAIN_NAME, AaaLogin.NAME, ")
            .append(baseTable)
            .append(".LOGIN_ID, ")
            .append(baseTable)
            .append(".USER_ID, ")
            .append("HOST, IP, TYPE, TIME AS TIME, ERROR_MESSAGE, STATUS, AUDIT_ID  FROM ")
            .append(baseTable)
            .append(" INNER JOIN AaaLogin ON (")
            .append(baseTable)
            .append(".USER_ID = AaaLogin.USER_ID)");
         if (domainName != null) {
            String domainTableName = CommonUtil.getDomainUserTableName(domainName);
            sql = sql.append(" INNER JOIN ").append(domainTableName).append(" USERS on AaaLogin.NAME = USERS.SAM_ACCOUNT_NAME");
            sql = sql.append(" WHERE AaaLogin.DOMAINNAME = '").append(domainName).append("'");
            if (ouList != null) {
               int size = ouList.size();
               String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");

               for (int i = 0; i < size; i++) {
                  String ouName = (String)ouList.get(i);
                  if (ouName != null) {
                     if (i == 0) {
                        sql.append(" AND (");
                     }

                     if ("mysql".equalsIgnoreCase(dbServerName)) {
                        sql = sql.append(" DN_STRING like '%").append(QueryUtil.mySqlCritEscape(ouName)).append("'");
                     } else {
                        sql = sql.append(" DN_STRING like '%").append(QueryUtil.criteriaEscape(ouName)).append("'");
                     }

                     if (i != size - 1) {
                        sql.append(" OR ");
                     } else {
                        if ("mysql".equalsIgnoreCase(dbServerName)) {
                           sql = sql.append(" escape '\\\\'");
                        } else if ("mssql".equalsIgnoreCase(dbServerName)) {
                           sql = sql.append(" escape '\\'");
                        }

                        sql.append(")");
                     }
                  }
               }
            }
         }

         sql = sql.append(" AND TIME BETWEEN ").append(fromTime).append(" AND ").append(toTime).append(" AND (").append(whereClause).append(")");
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return sql.toString();
   }

   private String getNotifySubQuery(String baseTable, String domainName, ArrayList ouList, long fromTime, long toTime) {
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
            .append(baseTable);
         if (domainName == null) {
            sql.append(" WHERE ");
         } else {
            String domainTableName = CommonUtil.getDomainUserTableName(domainName);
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

               for (int i = 0; i < size; i++) {
                  String ouName = (String)ouList.get(i);
                  if (ouName != null) {
                     if (i == 0) {
                        sql.append(" AND (");
                     }

                     if ("mysql".equalsIgnoreCase(dbServerName)) {
                        sql = sql.append(" DN_STRING like '%").append(QueryUtil.mySqlCritEscape(ouName)).append("'");
                     } else {
                        sql = sql.append(" DN_STRING like '%").append(QueryUtil.criteriaEscape(ouName)).append("'");
                     }

                     if (i != size - 1) {
                        sql.append(" OR ");
                     } else {
                        if ("mysql".equalsIgnoreCase(dbServerName)) {
                           sql = sql.append(" escape '\\\\'");
                        } else if ("mssql".equalsIgnoreCase(dbServerName)) {
                           sql = sql.append(" escape '\\'");
                        }

                        sql.append(")");
                     }
                  }
               }
            }

            sql = sql.append(" AND ");
         }

         sql = sql.append("TIME BETWEEN ").append(fromTime).append(" AND ").append(toTime);
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return sql.toString();
   }

   private String getUserAttemptsSubQuery(String baseTable, String[] colList, long fromTime, long toTime) {
      StringBuffer sql = null;

      try {
         sql = new StringBuffer("SELECT AUDIT_ID");

         for (int i = 0; i < colList.length; i++) {
            sql.append(", ").append(colList[i]);
         }

         sql.append(" FROM ").append(baseTable).append(" WHERE TIME BETWEEN ").append(fromTime).append(" AND ").append(toTime).append(" ");
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return sql.toString();
   }

   private String auditActionFilter(long filterAsBit) {
      String query = "";

      try {
         if ((!AuditReportHandler.isFilterEnabled(512L, filterAsBit) || !AuditReportHandler.isFilterEnabled(1024L, filterAsBit))
            && (
               !AuditReportHandler.isFilterEnabled(32768L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(65536L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(2097152L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(576460752303423488L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(4611686018427387904L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(34359738368L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(68719476736L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(274877906944L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(549755813888L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(1099511627776L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(2199023255552L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(1125899906842624L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(2251799813685248L, filterAsBit)
                  || !AuditReportHandler.isFilterEnabled(4611686018427387804L, filterAsBit)
            )) {
            if (AuditReportHandler.isFilterEnabled(512L, filterAsBit)) {
               query = " AND (ERROR_MESSAGE = 'adssp.common.text.success' OR STATUS= 1) ";
            } else if (AuditReportHandler.isFilterEnabled(1024L, filterAsBit)) {
               query = " AND (ERROR_MESSAGE != 'adssp.common.text.success' AND ERROR_MESSAGE != 'NULL' AND STATUS != 1) ";
            } else {
               boolean flag = false;
               query = " AND (";
               if (AuditReportHandler.isFilterEnabled(32768L, filterAsBit)) {
                  query = query + "(TYPE='audit.action.security_ques')";
                  flag = true;
               }

               if (AuditReportHandler.isFilterEnabled(65536L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.verification_code')";
               }

               if (AuditReportHandler.isFilterEnabled(2097152L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.authenticator_code')";
               }

               if (AuditReportHandler.isFilterEnabled(576460752303423488L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.ms_authenticator_code')";
               }

               if (AuditReportHandler.isFilterEnabled(4611686018427387904L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.yk_authenticator_code')";
               }

               if (AuditReportHandler.isFilterEnabled(34359738368L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.rsa_authentication')";
               }

               if (AuditReportHandler.isFilterEnabled(68719476736L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.radius_authentication')";
               }

               if (AuditReportHandler.isFilterEnabled(274877906944L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.mobile_app_auth.push')";
               }

               if (AuditReportHandler.isFilterEnabled(549755813888L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.mobile_app_auth.finger_print')";
               }

               if (AuditReportHandler.isFilterEnabled(1099511627776L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.mobile_app_auth.qr_code')";
               }

               if (AuditReportHandler.isFilterEnabled(2199023255552L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.mobile_app_auth.totp')";
               }

               if (AuditReportHandler.isFilterEnabled(1125899906842624L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.saml_idp_authentication')";
               }

               if (AuditReportHandler.isFilterEnabled(2251799813685248L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  }

                  query = query + "(TYPE='audit.action.ad_security_ques')";
               }

               if (AuditReportHandler.isFilterEnabled(4611686018427387804L, filterAsBit)) {
                  if (flag) {
                     query = query + " OR ";
                  } else {
                     flag = true;
                  }

                  query = query + "(TYPE='audit.action.fido_auth')";
               }

               query = query + ")";
            }
         } else {
            query = "";
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return query;
   }

   public String[] auditNotifyFilter(long filterAsBit) {
      String[] criterias = new String[3];
      String criteria = "";

      try {
         criteria = AuditReportHandler.constructCondition(filterAsBit);
         int notificationFilterLen = 0;
         int actionFilterLen = 0;
         String tempStr = AuditReportHandler.generateReportQuery(
            filterAsBit, AuditMgmtUtil.NOTIFICATION_IDS, AuditMgmtUtil.NOTIFICATIONS_CONDITION, " NOTIFICATION_TYPE = "
         );
         String[] notificationConditions = tempStr.split(",");
         tempStr = AuditReportHandler.generateReportQuery(filterAsBit, AuditMgmtUtil.MAIL_IDS, AuditMgmtUtil.MAIL_ACTIONS, " ACTION_NAME = ");
         String[] actionConditions = tempStr.split(",");
         notificationFilterLen = notificationConditions.length;
         actionFilterLen = actionConditions.length;
         String actionQuery = "";

         for (int i = 0; i < notificationFilterLen; i++) {
            String str = notificationConditions[i];

            for (int j = 0; j < actionFilterLen; j++) {
               if (!actionQuery.equals("")) {
                  actionQuery = actionQuery + " OR";
               }

               actionQuery = actionQuery + "(" + str + "AND " + actionConditions[j] + ")";
            }
         }

         if (!actionQuery.equals("")) {
            criteria = criteria + " AND (" + actionQuery + ")";
         }

         criterias[0] = criteria;
         criterias[1] = actionQuery;
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return criterias;
   }

   private String auditUserAttemptsFilter(String searchString, long filterAsBit, String tableName) {
      String query = "";

      try {
         if (AuditReportHandler.isFilterEnabled(512L, filterAsBit) && AuditReportHandler.isFilterEnabled(1024L, filterAsBit)) {
            query = "";
         } else if (AuditReportHandler.isFilterEnabled(512L, filterAsBit)) {
            query = " AND STATUS = 1 ";
         } else if (AuditReportHandler.isFilterEnabled(1024L, filterAsBit)) {
            query = " AND STATUS = 0 ";
         }

         String userAttemptsQuery = AuditReportHandler.constructingCriteria(
            filterAsBit, AuditMgmtUtil.USR_ATTEMPTS_IDS, AuditMgmtUtil.USER_ATTEMPTS, " TYPE = "
         );
         if (!userAttemptsQuery.equals("")) {
            query = query + " AND (" + userAttemptsQuery + ")";
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return query;
   }

   public String getCountQuery(Map countQueryMap) {
      StringBuffer cntQuery = new StringBuffer();

      try {
         long startTime = (Long)countQueryMap.get("startTime");
         long endTime = (Long)countQueryMap.get("endTime");
         DataObject dataObject = CommonUtil.getPersistence().get(AuditReportHandler.metaDataQuery(startTime, endTime, "SSPAudit"));
         if (AuditReportHandler.isAuditTableExist("SSPAudit")) {
            cntQuery.append(this.getCountQuery("SSPAudit", countQueryMap));
            if (!dataObject.isEmpty()) {
               Iterator Itr = dataObject.getRows("SSPMETATABLE");

               while (Itr.hasNext()) {
                  Row row = (Row)Itr.next();
                  String tableName = (String)row.get("LOOKUP_TABLENAME");
                  cntQuery.append(" union all ");
                  cntQuery.append(this.getCountQuery(tableName, countQueryMap));
               }
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return cntQuery.toString();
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
            String domainUsersTable = CommonUtil.getDomainUserTableName(domain);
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
            for (int i = 0; i < size; i++) {
               String ouName = (String)ouList.get(i);
               if (ouName != null) {
                  if (i == 0) {
                     sql = sql.append(" (");
                  }

                  sql = sql.append(" DN_STRING like '%").append(QueryUtil.criteriaEscape(ouName)).append("'");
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
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return sql == null ? "" : sql.toString();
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
         if (AuditReportHandler.isAuditTableExist("SSPAudit")) {
            Criteria crit = new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0);
            crit = crit.and(new Criteria(Column.getColumn(tableName, "TIME"), startTime, 4));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "TIME"), endTime, 6));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "STATUS"), '1', 0));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "TYPE"), type, 0));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "ERROR_MESSAGE"), "adssp.common.text.success", 0));
            crit = crit.and(new Criteria(Column.getColumn(tableName, "ACCESS_MODE"), accessModes, 8));
            DataObject d = CommonUtil.getPersistence().get(tableName, crit);
            reportCnt = d.size(tableName);
            DataObject dataObject = CommonUtil.getPersistence().get(AuditReportHandler.metaDataQuery(startTime, endTime, "SSPAudit"));
            if (!dataObject.isEmpty()) {
               Iterator Itr = dataObject.getRows("SSPMETATABLE");

               while (Itr.hasNext()) {
                  Row row = (Row)Itr.next();
                  tableName = (String)row.get("LOOKUP_TABLENAME");
                  Criteria crite = new Criteria(Column.getColumn(tableName, "USER_ID"), userId, 0);
                  crite = crite.and(new Criteria(Column.getColumn(tableName, "TIME"), startTime, 4));
                  crite = crite.and(new Criteria(Column.getColumn(tableName, "TIME"), endTime, 6));
                  crite = crite.and(new Criteria(Column.getColumn(tableName, "STATUS"), '1', 0));
                  crite = crite.and(new Criteria(Column.getColumn(tableName, "TYPE"), type, 0));
                  crite = crite.and(new Criteria(Column.getColumn(tableName, "ERROR_MESSAGE"), "adssp.common.text.success", 0));
                  DataObject da = CommonUtil.getPersistence().get(tableName, crite);

                  for (Iterator iter = da.getRows(tableName); iter.hasNext(); reportCnt++) {
                     Row ro = (Row)iter.next();
                  }
               }
            }
         }
      } catch (Exception var22) {
         var22.printStackTrace();
      }

      return reportCnt;
   }

   public String quickSearchQuery(String searchString, String baseTable) {
      String selectQuery = "";
      String dbServerName = PersistenceInitializer.getConfigurationValue("DBName");
      String LIKE = dbServerName.equalsIgnoreCase("postgres") ? "ILIKE" : "LIKE";
      if (searchString != null && searchString != "") {
         String[] splittedStr = searchString.split(Pattern.quote("||"));

         for (String param : splittedStr) {
            String[] arr = param.split("=", 2);
            String tableName = baseTable;
            if (arr[0].equalsIgnoreCase("NAME")) {
               tableName = "USERS";
               arr[0] = "SAM_ACCOUNT_NAME";
            }

            selectQuery = selectQuery + " AND " + tableName + "." + arr[0] + " " + LIKE + " '%" + QueryUtil.criteriaEscape(arr[1]) + "%'";
         }
      }

      return selectQuery;
   }

   public void getStatusMessage(String framedQuery, Map statusMap, String actionType, Hashtable inputHash) {
   }

   public String getWhereClause(String auditType, long filterAsBit) {
      StringBuilder whereClause = null;
      if (auditType.equals("'audit.action.unlocked'")) {
         whereClause = AuditReportHandler.isFilterEnabled(8192L, filterAsBit) ? new StringBuilder("TYPE = ").append(auditType) : null;
         if (AuditReportHandler.isFilterEnabled(16384L, filterAsBit)) {
            whereClause = whereClause == null ? new StringBuilder(" ") : whereClause.append(" OR ");
            whereClause = whereClause.append("TYPE = 'audit.action.automatic_unlock'");
         }
      } else if (auditType.equals("'audit.action.reset_pwd'")) {
         whereClause = AuditReportHandler.isFilterEnabled(8192L, filterAsBit) ? new StringBuilder("TYPE = ").append(auditType) : null;
         if (AuditReportHandler.isFilterEnabled(16384L, filterAsBit)) {
            whereClause = whereClause == null ? new StringBuilder(" ") : whereClause.append(" OR ");
            whereClause = whereClause.append("TYPE = 'audit.action.automatic_reset_pwd'");
         }
      } else if (auditType.contains("'audit.action.change_pwd'")) {
         whereClause = AuditReportHandler.isFilterEnabled(35184372088832L, filterAsBit)
            ? new StringBuilder("TYPE = ").append("'audit.action.change_pwd'")
            : null;
         if (AuditReportHandler.isFilterEnabled(70368744177664L, filterAsBit)) {
            whereClause = whereClause == null ? new StringBuilder(" ") : whereClause.append(" OR ");
            whereClause = whereClause.append("TYPE = 'adssp.audit.change_pwd.umcp'");
         }
      } else {
         whereClause = new StringBuilder("TYPE IN (").append(auditType).append(")");
      }

      return whereClause.toString();
   }

   public String getFalse() {
      return "0";
   }

   public String getTrue() {
      return "1";
   }

   public boolean isDelConstrainPresent(String fkConName, Statement statement) {
      return false;
   }
}
