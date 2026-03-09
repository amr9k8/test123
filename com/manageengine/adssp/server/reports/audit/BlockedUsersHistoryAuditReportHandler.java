package com.manageengine.adssp.server.reports.audit;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UnionQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.audit.AuditOperation;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.util.AuditTimeUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.net.URLDecoder;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class BlockedUsersHistoryAuditReportHandler {
   private static final Logger LOGGER = Logger.getLogger(BlockedUsersHistoryAuditReportHandler.class.getName());

   private static Query getBlockedUserQuery(
      String tableName, String domainName, Long fromTime, Long toTime, String searchString, String sortColumn, String ascending, Properties queryProperties
   ) throws DataAccessException {
      UnionQuery unionQuery = null;
      Long totalCount = 0L;
      DataObject dataObj = DBUtil.getPersistence()
         .get(ReportUtil.metaDataQuery(fromTime, toTime, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName()));
      Boolean isRedirectionQuery = queryProperties.get("IS_REDIRECTION_FILTER") != null ? (Boolean)queryProperties.get("IS_REDIRECTION_FILTER") : false;
      SelectQuery baseTableSQ = (SelectQuery)getBlockedUserSubQuery(tableName, domainName, fromTime, toTime, searchString, isRedirectionQuery);
      totalCount = totalCount + QueryUtil.getQueryResultCount(baseTableSQ);
      Query query = baseTableSQ;
      if (!dataObj.isEmpty()) {
         Iterator Itr = dataObj.getRows("SSPMETATABLE");

         while (Itr.hasNext()) {
            Row row = (Row)Itr.next();
            String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
            if (ReportUtil.isAuditTableExist(lookUpTableName)) {
               Query lookUpTableSQ = getBlockedUserSubQuery(lookUpTableName, domainName, fromTime, toTime, searchString, isRedirectionQuery);
               totalCount = totalCount + QueryUtil.getQueryResultCount((SelectQuery)lookUpTableSQ);
               UnionQuery var19 = new UnionQueryImpl(query, lookUpTableSQ, true);
               query = var19;
            }
         }
      }

      sortColumn = sortColumn == null ? BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName() : sortColumn;
      query.addSortColumn(
         new SortColumn(
            new Column(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName(), sortColumn), Boolean.parseBoolean(ascending)
         )
      );
      queryProperties.put("TOTAL_COUNT", totalCount);
      return query;
   }

   public static Query getBlockedUserSubQuery(String tableName, String domainName, Long fromTime, Long toTime, String searchString, Boolean isRedirectionQuery) {
      SelectQuery selectQuery = new SelectQueryImpl(new Table(tableName));
      Criteria crit = new Criteria(
         Column.getColumn(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName()), domainName, 0
      );
      Criteria startTime = new Criteria(
         Column.getColumn(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName()), fromTime, 4
      );
      Criteria endTime = new Criteria(
         Column.getColumn(tableName, BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName()), toTime, 6
      );
      crit = crit.and(startTime);
      crit = crit.and(endTime);
      if (searchString != null && !searchString.isEmpty()) {
         crit = crit.and(getSearchCriteria(tableName, searchString, isRedirectionQuery));
      }

      for (BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE column : BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.values()) {
         if (column != BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_USERS_HISTORY_AUDIT_TABLE) {
            selectQuery.addSelectColumn(Column.getColumn(tableName, column.getName()));
         }
      }

      selectQuery.setCriteria(crit);
      return selectQuery;
   }

   public static void getBlockedUsersResultData(Query query, ADSSPResourceBundle rb, JSONObject resultData, JSONObject requestObj, boolean export) {
      RelationalAPI relAPI = RelationalAPI.getInstance();
      ArrayList blockedUserAuditList = new ArrayList();

      try (Connection connection = relAPI.getConnection()) {
         DataSet dataSet = relAPI.executeQuery(query, connection);
         Throwable var10 = null;

         try {
            JSONObject dateFormatMap = requestObj != null ? TimeZoneUtil.getCustomDateFormat(requestObj) : TimeZoneUtil.getCustomDateFormat(1L);

            while (dataSet.next()) {
               JSONObject blockedUserAuditDetails = new JSONObject();
               blockedUserAuditDetails.put("NAME", dataSet.getValue(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName()));
               Long blockedTime = (Long)dataSet.getValue(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName());
               String blockedTimeValue = TimeZoneUtil.getTimeInCustomFormat(blockedTime, dateFormatMap, rb);
               blockedUserAuditDetails.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName(), blockedTimeValue);
               Long unblockTime = (Long)dataSet.getValue(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName());
               Long resetAttemptsTime = (Long)dataSet.getValue(
                  BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.ATTEMPTS_RESET_TIME.getName()
               );
               String policyName = (String)dataSet.getValue(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.POLICY_NAME.getName());
               String unblockTimeValue = "-";
               String technician = "-";
               if (unblockTime <= System.currentTimeMillis() && unblockTime != -1L) {
                  unblockTimeValue = TimeZoneUtil.getTimeInCustomFormat(unblockTime, dateFormatMap, rb);
                  if (dataSet.getValue(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCKED_BY.getName()) != null) {
                     technician = String.valueOf(
                        dataSet.getValue(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCKED_BY.getName())
                     );
                  } else {
                     technician = rb.getString("adssp.reports.enroll_rep.blocked_user_audit.auto_unblock");
                  }
               }

               blockedUserAuditDetails.put("ATTEMPTS_RESET_TIME", resetAttemptsTime);
               blockedUserAuditDetails.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCKED_BY.getName(), technician);
               blockedUserAuditDetails.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.POLICY_NAME.getName(), policyName);
               blockedUserAuditDetails.put("UNPARSED_BLOCKED_TIME", blockedTime);
               blockedUserAuditDetails.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName(), unblockTimeValue);
               blockedUserAuditDetails.put(
                  BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BAD_ATTEMPTS_COUNT.getName(),
                  dataSet.getValue(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BAD_ATTEMPTS_COUNT.getName())
               );
               blockedUserAuditList.add(blockedUserAuditDetails);
            }

            resultData.putOpt("RESULTLIST", blockedUserAuditList);
            if (export) {
               resultData.put("TOTALCOUNT", blockedUserAuditList.size());
            }
         } catch (Throwable var43) {
            var10 = var43;
            throw var43;
         } finally {
            if (dataSet != null) {
               if (var10 != null) {
                  try {
                     dataSet.close();
                  } catch (Throwable var42) {
                     var10.addSuppressed(var42);
                  }
               } else {
                  dataSet.close();
               }
            }
         }
      } catch (Exception var47) {
         LOGGER.log(Level.SEVERE, "Exception while getting data for user blocking audit", (Throwable)var47);
      }
   }

   public static JSONObject getBlockedUserAuditData(JSONObject requestObj, boolean export) {
      JSONObject resultData = new JSONObject();

      try {
         String domainName = requestObj.optString("DOMAIN_NAME");
         Long currentLoginId = AuthUtil.getUserCredential().getLoginId();
         boolean isADSSPUser = ADSSPRoleHandler.isADSSPUser(currentLoginId);
         if (isADSSPUser) {
            requestObj.put("addSSPDomain", true);
         }

         if (ADSSPRoleHandler.isLocalUserPermissionEnabled()) {
            requestObj.put("addLocalUserDomain", true);
         }

         if (StringUtil.isEmpty(domainName)) {
            domainName = DomainHandler.getDefaultDomain();
         }

         JSONArray columnList = ReportUtil.getReportsColumnListDetails(120, requestObj);
         JSONObject timePeriod = new JSONObject();
         AuditTimeUtil.getAuditPeriod(requestObj, timePeriod);
         int startIndex = requestObj.optInt("FROM_INDEX", 1);
         int numOfObjects = export ? -1 : requestObj.optInt("RANGE", 25);
         String ascending = requestObj.optString("IS_ASCENDING", "true");
         String sortColumn = requestObj.optString("SORT_COLUMN_ATTRIB_ID", null);
         Long fromTime = timePeriod.getLong("FROM_TIME");
         Long toTime = timePeriod.getLong("TO_TIME");
         JSONObject sortingProp = null;
         if (sortColumn != null && !sortColumn.equals("-1")) {
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_ID", sortColumn);
         } else {
            sortColumn = BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName();
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_COLUMN_NAME", sortColumn);
         }

         sortColumn = sortingProp.optString("ATTRIB_COLUMN_NAME", null);
         String searchString = requestObj.optString("SEARCH_CRITERIA", "");
         if (!searchString.equalsIgnoreCase("")) {
            searchString = ReportHandler.convertSearchString(searchString, columnList);
            ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
         }

         if (ascending == null) {
            ascending = "true";
         }

         sortColumn = sortColumn.equalsIgnoreCase("NAME") ? BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName() : sortColumn;
         Properties queryProperties = new Properties();
         queryProperties.put("IS_REDIRECTION_FILTER", requestObj.optBoolean("IS_REDIRECTION_FILTER", false));
         Query query = getBlockedUserQuery(
            BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName(),
            domainName,
            fromTime,
            toTime,
            searchString,
            sortColumn,
            ascending,
            queryProperties
         );
         if (numOfObjects != -1) {
            resultData.put("TOTALCOUNT", queryProperties.get("TOTAL_COUNT"));
            query.setRange(new Range(startIndex, numOfObjects));
         }

         getBlockedUsersResultData(query, ResourceBundleMgr.getInstance().getBundle(requestObj), resultData, requestObj, export);
         resultData.put("COLUMN_LIST", columnList);
         resultData.put("SORT_COLUMN_ATTRIB_ID", Integer.parseInt(sortingProp.optString("ATTRIB_ID", null)));
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception in constructing query for user blocking audit", (Throwable)var18);
      }

      return resultData;
   }

   public static JSONObject getBlockedUserAuditData(JSONObject props) {
      JSONObject resultData = new JSONObject();

      try {
         Properties queryProperties = new Properties();
         String domainName = props.optString("DOMAIN_NAME");
         Long fromTime = props.optLong("FROM_TIME", new Long(0L));
         Long toTime = props.optLong("TO_TIME", System.currentTimeMillis());
         Query query = getBlockedUserQuery(
            BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName(),
            domainName,
            fromTime,
            toTime,
            null,
            null,
            "true",
            queryProperties
         );
         getBlockedUsersResultData(query, ResourceBundleMgr.getInstance().getBundle(), resultData, null, true);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while constructing query for user blocking audit ", (Throwable)var7);
      }

      return resultData;
   }

   public static Criteria getSearchCriteria(String tableName, String searchString, Boolean isRedirectionQuery) {
      Criteria searchCrit = null;
      String[] splittedStr = searchString.split(Pattern.quote("||"));

      for (String param : splittedStr) {
         String[] arr = param.split("=", 2);
         arr[1] = URLDecoder.decode(arr[1]);
         String searchColumn = "NAME".equalsIgnoreCase(arr[0])
            ? BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName()
            : arr[0];
         Criteria crit = new Criteria(Column.getColumn(tableName, searchColumn), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false);
         if (isRedirectionQuery) {
            crit = new Criteria(Column.getColumn(tableName, searchColumn), QueryUtil.mickeyCriteriaEscape(arr[1]), 0, false);
         }

         if (searchCrit != null) {
            searchCrit = searchCrit.and(crit);
         } else {
            searchCrit = crit;
         }
      }

      return searchCrit;
   }

   public static JSONArray getPreviousAttempts(JSONObject requestObject) {
      JSONArray previousAttemptsArray = new JSONArray();
      List<JSONObject> previousAttemptsList = new ArrayList<>();
      List<JSONObject> sortedList = new ArrayList<>();
      String auditTablePostfixName = "";

      try {
         Long blockedTime = requestObject.optLong("BLOCKED_TIME");
         Long firstFailureTime = blockedTime - requestObject.optLong("ATTEMPTS_RESET_TIME") * 60L * 1000L;
         firstFailureTime = firstFailureTime - 120000L;
         if (requestObject.optLong("ATTEMPTS_RESET_TIME") == 0L) {
            firstFailureTime = 0L;
         }

         String sortPostfixName = "";
         Query query = getPreviousAttemptsSubQuery("", blockedTime, firstFailureTime, requestObject);
         UnionQuery unionQuery = null;
         DataObject dataObj = DBUtil.getPersistence()
            .get(ReportUtil.metaDataQuery(firstFailureTime, blockedTime, AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName()));
         DataObject dataObj2 = DBUtil.getPersistence()
            .get(ReportUtil.metaDataQuery(firstFailureTime, blockedTime, AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName()));
         if (!dataObj.isEmpty() || !dataObj2.isEmpty()) {
            Iterator Itr = dataObj.isEmpty() ? dataObj2.getRows("SSPMETATABLE") : dataObj.getRows("SSPMETATABLE");

            while (Itr.hasNext()) {
               Row row = (Row)Itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               auditTablePostfixName = lookUpTableName.split("_")[1] != null && !lookUpTableName.split("_")[1].equalsIgnoreCase("")
                  ? lookUpTableName.split("_")[1]
                  : "";
               auditTablePostfixName = auditTablePostfixName.equalsIgnoreCase("") ? auditTablePostfixName : "_" + auditTablePostfixName;
               if (ReportUtil.isAuditTableExist(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName() + auditTablePostfixName)
                  && ReportUtil.isAuditTableExist(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + auditTablePostfixName)) {
                  Query lookUpTableSQ = getPreviousAttemptsSubQuery(auditTablePostfixName, blockedTime, firstFailureTime, requestObject);
                  UnionQuery var62 = new UnionQueryImpl(query, lookUpTableSQ, true);
                  query = var62;
               }
            }
         }

         DataObject enrollmentDataObj = DBUtil.getPersistence()
            .get(ReportUtil.metaDataQuery(firstFailureTime, blockedTime, AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName()));
         UnionQuery enrollmentUnionQuery = null;
         Query enrollmentSubQuery = getPreviousAttemptsEnrollmentSubQuery("", blockedTime, firstFailureTime, requestObject);
         if (!enrollmentDataObj.isEmpty()) {
            Iterator Itr = enrollmentDataObj.getRows("SSPMETATABLE");

            while (Itr.hasNext()) {
               Row row = (Row)Itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               String enrollmentAuditTablePostfixName = lookUpTableName.split("_")[1] != null && !lookUpTableName.split("_")[1].equalsIgnoreCase("")
                  ? lookUpTableName.split("_")[1]
                  : "";
               enrollmentAuditTablePostfixName = enrollmentAuditTablePostfixName.equalsIgnoreCase("")
                  ? enrollmentAuditTablePostfixName
                  : "_" + enrollmentAuditTablePostfixName;
               if (ReportUtil.isAuditTableExist(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + enrollmentAuditTablePostfixName)) {
                  Query lookUpTableSQ = getPreviousAttemptsEnrollmentSubQuery(enrollmentAuditTablePostfixName, blockedTime, firstFailureTime, requestObject);
                  UnionQuery var65 = new UnionQueryImpl(enrollmentSubQuery, lookUpTableSQ, true);
                  enrollmentSubQuery = var65;
               }
            }
         }

         query = new UnionQueryImpl(query, enrollmentSubQuery, true);
         DataObject primaryDataObj = DBUtil.getPersistence()
            .get(ReportUtil.metaDataQuery(firstFailureTime, blockedTime, AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName()));
         UnionQuery primaryUnionQuery = null;
         Query primaryAuthSubQuery = getPreviousAttemptsPrimarySubQuery("", blockedTime, firstFailureTime, requestObject);
         if (!primaryDataObj.isEmpty()) {
            Iterator Itr = primaryDataObj.getRows("SSPMETATABLE");

            while (Itr.hasNext()) {
               Row row = (Row)Itr.next();
               String lookUpTableName = (String)row.get("LOOKUP_TABLENAME");
               String primaryAuditTablePostfixName = lookUpTableName.split("_")[1] != null && !lookUpTableName.split("_")[1].equalsIgnoreCase("")
                  ? lookUpTableName.split("_")[1]
                  : "";
               primaryAuditTablePostfixName = primaryAuditTablePostfixName.equalsIgnoreCase("")
                  ? primaryAuditTablePostfixName
                  : "_" + primaryAuditTablePostfixName;
               if (ReportUtil.isAuditTableExist(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + primaryAuditTablePostfixName)) {
                  Query lookUpTableSQ = getPreviousAttemptsPrimarySubQuery(primaryAuditTablePostfixName, blockedTime, firstFailureTime, requestObject);
                  UnionQuery var70 = new UnionQueryImpl(primaryAuthSubQuery, lookUpTableSQ, true);
                  primaryAuthSubQuery = var70;
               }
            }
         }

         query = new UnionQueryImpl(query, primaryAuthSubQuery, true);
         query.addSortColumn(new SortColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + auditTablePostfixName, "TIME"), true));
         boolean isAscending = requestObject.optBoolean("IS_SORT_ASCENDING_ATTEMPT_TIME");
         RelationalAPI relAPI = RelationalAPI.getInstance();

         try (Connection connection = relAPI.getConnection()) {
            DataSet dataSet = relAPI.executeQuery(query, connection);
            Throwable var23 = null;

            try {
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);

               while (dataSet.next()) {
                  JSONObject element = new JSONObject();
                  element.put("TIME", TimeZoneUtil.getTimeInCustomFormat(dataSet.getLong("TIME"), requestObject));
                  element.put("UNFORMATTED_TIME", dataSet.getLong("TIME"));
                  element.put("ACCESS_MODE_DISPLAY_NAME", dataSet.getString("ACCESS_MODE_DISPLAY_NAME"));
                  element.put("IP", dataSet.getString("ACCESS_IP"));
                  element.put("HOST", dataSet.getString("ACCESS_HOST_NAME"));
                  String authName = dataSet.getString("AUTHENTICATOR_CONFIG_NAME");
                  if (authName == null) {
                     authName = "-";
                  }

                  if (MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID.equals(dataSet.getLong("AUTHENTICATOR_ID"))
                     && !authName.toString().equalsIgnoreCase("adssp.domain.enrollment.custom_totp_auth.heading")) {
                     authName = rb.getString("adss.mfa.module.authenticator.custom_totp_prefix") + authName;
                  } else if (MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID.equals(dataSet.getLong("AUTHENTICATOR_ID"))) {
                     authName = rb.getString("adss.mfa.module.authenticator.custom_saml_prefix") + rb.getString(authName.toString());
                  }

                  element.put("AUTHENTICATOR", authName);
                  element.put("ACTION", dataSet.getString("MODULE_DISPLAY_NAME"));
                  previousAttemptsList.add(element);
               }

               int count = 0;

               for (int index = previousAttemptsList.size() - 1;
                  count < requestObject.optInt(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BAD_ATTEMPTS_COUNT.getName())
                     && index >= 0;
                  index--
               ) {
                  sortedList.add(previousAttemptsList.get(index));
                  count++;
               }

               sortedList.sort((element1, element2) -> {
                  int compare = 0;

                  try {
                     long key1 = element1.getLong("UNFORMATTED_TIME");
                     long key2 = element2.getLong("UNFORMATTED_TIME");
                     compare = Long.compare(key1, key2);
                  } catch (Exception var8x) {
                     LOGGER.log(Level.SEVERE, "Exception occurred while sorting " + var8x);
                  }

                  return isAscending ? compare : -compare;
               });

               for (int ele = 0;
                  ele < requestObject.optInt(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BAD_ATTEMPTS_COUNT.getName());
                  ele++
               ) {
                  sortedList.get(ele).put("S_NO", ele + 1);
                  previousAttemptsArray.put(ele, sortedList.get(ele));
               }
            } catch (Throwable var52) {
               var23 = var52;
               throw var52;
            } finally {
               if (dataSet != null) {
                  if (var23 != null) {
                     try {
                        dataSet.close();
                     } catch (Throwable var51) {
                        var23.addSuppressed(var51);
                     }
                  } else {
                     dataSet.close();
                  }
               }
            }
         } catch (Exception var56) {
            LOGGER.log(Level.SEVERE, "Exception while retrieving data for getPreviousAttempts : " + var56);
         }
      } catch (Exception var57) {
         LOGGER.log(Level.SEVERE, "Exception in Blocked user history getPreviousAttempts " + var57);
      }

      return previousAttemptsArray;
   }

   public static SelectQuery getPreviousAttemptsSubQuery(String tableNameSuffix, long blockedTime, Long firstFailureTime, JSONObject requestObject) {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(new Table(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName() + tableNameSuffix));
         Join join = new Join(
            Table.getTable(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName() + tableNameSuffix),
            Table.getTable(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + tableNameSuffix),
            new String[]{"AUDIT_ID"},
            new String[]{"AUDIT_ID"},
            2
         );
         Join join1 = new Join(
            Table.getTable(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName() + tableNameSuffix),
            Table.getTable("SSPMFAEndpointModule"),
            new String[]{"ENDPOINT_MODULE_ID"},
            new String[]{"MODULE_ID"},
            2
         );
         Join join2 = new Join(
            Table.getTable(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName() + tableNameSuffix),
            Table.getTable("SSPMFAAccessMode"),
            new String[]{"ACCESS_MODE_ID"},
            new String[]{"ACCESS_MODE_ID"},
            2
         );
         selectQuery.addJoin(join);
         selectQuery.addJoin(join1);
         selectQuery.addJoin(join2);
         Criteria crit = new Criteria(
            Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName() + tableNameSuffix, "DOMAIN_NAME"), requestObject.optString("DOMAIN_NAME"), 0
         );
         crit = crit.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName() + tableNameSuffix, "NAME"), requestObject.optString("NAME"), 0)
         );
         crit = crit.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + tableNameSuffix, "TIME"), blockedTime, 6)
         );
         crit = crit.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + tableNameSuffix, "TIME"), firstFailureTime, 4)
         );
         Criteria failureCriteria = new Criteria(
            Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + tableNameSuffix, "STATUS_TYPE"), 3, 1
         );
         failureCriteria = failureCriteria.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + tableNameSuffix, "STATUS_TYPE"), 1, 1)
         );
         failureCriteria = failureCriteria.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + tableNameSuffix, "STATUS_TYPE"), 6, 1)
         );
         crit = crit.and(failureCriteria);
         selectQuery.setCriteria(crit);
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + tableNameSuffix, "AUTHENTICATOR_ID"));
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + tableNameSuffix, "AUTHENTICATOR_CONFIG_NAME"));
         selectQuery.addSelectColumn(new Column("SSPMFAAccessMode", "ACCESS_MODE_DISPLAY_NAME"));
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName() + tableNameSuffix, "ACCESS_IP"));
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName() + tableNameSuffix, "ACCESS_HOST_NAME"));
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_AUTHENTICATOR_AUDIT.getName() + tableNameSuffix, "TIME"));
         selectQuery.addSelectColumn(new Column("SSPMFAEndpointModule", "MODULE_DISPLAY_NAME"));
         return selectQuery;
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in Blocked user history getPreviousAttemptsSubQuery " + var11);
         return null;
      }
   }

   public static SelectQuery getPreviousAttemptsEnrollmentSubQuery(String tableNameSuffix, long blockedTime, Long firstFailureTime, JSONObject requestObject) {
      try {
         long[] enrollmentAuths = new long[]{
            MFAConfigurationHandler.MAIL_VERIFICATION_ID,
            MFAConfigurationHandler.SMS_VERIFICATION_ID,
            MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
            MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
            MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
            MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID
         };
         SelectQuery selectQuery = new SelectQueryImpl(new Table(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix));
         Join join = new Join(
            Table.getTable(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix),
            Table.getTable("SSPMFAEnrollmentAuditModule"),
            new String[]{"MODULE_ID"},
            new String[]{"MODULE_ID"},
            2
         );
         Join join1 = new Join(
            Table.getTable(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix),
            Table.getTable("SSPMFAAccessMode"),
            new String[]{"ACCESS_MODE_ID"},
            new String[]{"ACCESS_MODE_ID"},
            2
         );
         selectQuery.addJoin(join);
         selectQuery.addJoin(join1);
         Criteria crit = new Criteria(
            Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "DOMAIN_NAME"),
            requestObject.optString("DOMAIN_NAME"),
            0
         );
         crit = crit.and(
            new Criteria(
               Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "NAME"), requestObject.optString("NAME"), 0
            )
         );
         crit = crit.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "TIME"), blockedTime, 6)
         );
         crit = crit.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "TIME"), firstFailureTime, 4)
         );
         crit = crit.and(
            new Criteria(
               Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "AUTHENTICATOR_ID"), enrollmentAuths, 8
            )
         );
         Criteria failureCriteria = new Criteria(
            Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "STATUS_TYPE"), 3, 1
         );
         failureCriteria = failureCriteria.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "STATUS_TYPE"), 1, 1)
         );
         failureCriteria = failureCriteria.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "STATUS_TYPE"), 6, 1)
         );
         crit = crit.and(failureCriteria);
         selectQuery.setCriteria(crit);
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "AUTHENTICATOR_ID"));
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "AUTHENTICATOR_CONFIG_NAME"));
         selectQuery.addSelectColumn(new Column("SSPMFAAccessMode", "ACCESS_MODE_DISPLAY_NAME"));
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "ACCESS_IP"));
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "ACCESS_HOST_NAME"));
         selectQuery.addSelectColumn(new Column(AuditOperation.AUDIT_TABLES.SSP_MFA_ENROLLMENT_AUDIT.getName() + tableNameSuffix, "TIME"));
         selectQuery.addSelectColumn(new Column("SSPMFAEnrollmentAuditModule", "MODULE_DISPLAY_NAME"));
         return selectQuery;
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in Blocked user history getPreviousAttemptsEnrollmentSubQuery " + var11);
         return null;
      }
   }

   public static SelectQuery getPreviousAttemptsPrimarySubQuery(String tableNameSuffix, long blockedTime, Long firstFailureTime, JSONObject requestObject) {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(new Table(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix));
         Criteria crit = new Criteria(
            Column.getColumn(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "DOMAIN_NAME"),
            requestObject.optString("DOMAIN_NAME"),
            0
         );
         crit = crit.and(
            new Criteria(
               Column.getColumn(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "LOGIN_NAME"), requestObject.optString("NAME"), 0
            )
         );
         crit = crit.and(new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "TIME"), blockedTime, 6));
         crit = crit.and(
            new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "TIME"), firstFailureTime, 4)
         );
         crit = crit.and(new Criteria(Column.getColumn(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "STATUS"), 2, 0));
         crit = crit.and(
            new Criteria(
               Column.getColumn(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "ERROR_MESSAGE"),
               "adssp.login.common.error.incorrect_password",
               0
            )
         );
         selectQuery.setCriteria(crit);
         Column authID = Column.createFunction("DUMMY_COL", new Object[]{-1L});
         authID.setType(-5);
         authID.setColumnAlias("AUTHENTICATOR_ID");
         selectQuery.addSelectColumn(authID);
         Column auth = Column.createFunction("DUMMY_COL", new Object[]{"adssp.report.blocked_history.auth.password"});
         ColumnDefinition columnDefinition = new ColumnDefinition();
         columnDefinition.setColumnName("AUTHENTICATOR_CONFIG_NAME");
         columnDefinition.setDataType("NCHAR");
         auth.setDefinition(columnDefinition);
         auth.setColumnAlias("AUTHENTICATOR_CONFIG_NAME");
         selectQuery.addSelectColumn(auth);
         Column accessMode = new Column(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "ACCESS_MODE");
         accessMode.setColumnAlias("ACCESS_MODE_DISPLAY_NAME");
         selectQuery.addSelectColumn(accessMode);
         Column ip = new Column(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "IP");
         ip.setColumnAlias("ACCESS_IP");
         selectQuery.addSelectColumn(ip);
         Column host = new Column(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "HOST");
         host.setColumnAlias("ACCESS_HOST_NAME");
         selectQuery.addSelectColumn(host);
         Column time = new Column(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "TIME");
         time.setColumnAlias("TIME");
         selectQuery.addSelectColumn(time);
         Column module = new Column(AuditOperation.AUDIT_TABLES.USER_ATTEMPTS_AUDIT.getName() + tableNameSuffix, "TYPE");
         module.setColumnAlias("MODULE_DISPLAY_NAME");
         selectQuery.addSelectColumn(module);
         return selectQuery;
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in Blocked user history getPreviousAttemptsPrimarySubQuery " + var15);
         return null;
      }
   }

   public static enum BLOCKED_USERS_HISTORY_AUDIT_TABLE {
      BLOCKED_USERS_HISTORY_AUDIT_TABLE("SSPBlockedUsersAudit"),
      AUDIT_ID("AUDIT_ID"),
      NAME("LOGIN_NAME"),
      DOMAIN_NAME("DOMAIN_NAME"),
      POLICY_NAME("POLICY_NAME"),
      BLOCKED_TIME("BLOCKED_TIME"),
      UNBLOCK_TIME("UNBLOCK_TIME"),
      BAD_ATTEMPTS_COUNT("BAD_ATTEMPTS_COUNT"),
      ATTEMPTS_RESET_TIME("ATTEMPTS_RESET_TIME"),
      UNBLOCKED_BY("UNBLOCKED_BY");

      private final String name;

      private BLOCKED_USERS_HISTORY_AUDIT_TABLE(String name) {
         this.name = name;
      }

      public String getName() {
         return this.name;
      }

      public static String getColumnName(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE column) {
         return column.getName();
      }

      public static String getTableName() {
         return BLOCKED_USERS_HISTORY_AUDIT_TABLE.getName();
      }
   }
}
