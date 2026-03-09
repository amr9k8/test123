package com.manageengine.ads.fw.common.compliance.analyzer.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.CaseExpression;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.ComplianceGpoHandler;
import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleParamData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceRuleADGPOUtil {
   public static final int USER_OBJECT_ANALYSIS = 1;
   public static final int GPO_RULE_ANALYSIS = 2;
   public static final int GROUP_OBJECT_ANALYSIS = 3;
   public static final int BLOCK_INHERITANCE_ENABLED = 1;
   private static final Logger LOGGER = Logger.getLogger(ComplianceRuleADGPOUtil.class.getName());
   public static JSONObject status = new JSONObject();
   public static ADSResourceBundle rb;

   public static JSONObject getResultList(
      ComplianceRuleData complianceRuleData,
      SourceCriteria sourceCriteria,
      String responseType,
      boolean isSummary,
      boolean isConsolidated,
      Criteria customAnalysisCriteria,
      int analysisType
   ) {
      Integer startIndex = 0;
      String layoutName = null;
      ArrayList<ComplianceRuleParamData> ruleParams = complianceRuleData.getRuleParams();
      JSONArray sourceList = sourceCriteria.getSelectedSource() == null ? complianceRuleData.getSelectedSourceArray() : sourceCriteria.getSelectedSource();
      String sourceCriteriaName = sourceCriteria.getCriteriaName();
      JSONObject paginationParams = complianceRuleData.getResultParams();
      Integer pageLimit;
      String resultPageCriteria;
      if (paginationParams != null && paginationParams.optJSONObject("INDEX") != null) {
         pageLimit = paginationParams.optIntegerObject("LIMIT");
         startIndex = paginationParams.getJSONObject("INDEX").optIntegerObject(sourceCriteriaName, null);
         resultPageCriteria = paginationParams.getString("FILTER_CRITERIA");
         layoutName = paginationParams.getString("LAYOUT_NAME");
      } else {
         resultPageCriteria = "ALL";
         pageLimit = Integer.MAX_VALUE;
      }

      JSONObject resultList;
      if (isConsolidated) {
         resultList = getResultList(
            sourceList,
            ruleParams,
            customAnalysisCriteria,
            resultPageCriteria,
            responseType,
            sourceCriteriaName,
            analysisType,
            paginationParams,
            layoutName,
            pageLimit,
            startIndex,
            isSummary
         );
      } else {
         resultList = new JSONObject();

         for (int i = 0; i < sourceList.length(); i++) {
            resultList.put(
               sourceList.getString(i),
               getResultList(
                  new JSONArray().put(sourceList.getString(i)),
                  ruleParams,
                  customAnalysisCriteria,
                  resultPageCriteria,
                  responseType,
                  sourceCriteriaName,
                  analysisType,
                  paginationParams,
                  layoutName,
                  pageLimit,
                  startIndex,
                  isSummary
               )
            );
         }
      }

      return resultList != null && resultList.isEmpty()
         ? resultList.put("ANALYSIS_STATUS", "ads.compliance.analyzer.status.unable_to_verify")
            .put("STATUS_ID", ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus())
         : resultList;
   }

   public static JSONObject getResultList(
      JSONArray sourceList,
      ArrayList<ComplianceRuleParamData> ruleParams,
      Criteria customAnalysisCriteria,
      String resultPageCriteria,
      String responseType,
      String sourceCriteriaName,
      int analysisType,
      JSONObject paginationParams,
      String layoutName,
      Integer pageLimit,
      Integer startIndex,
      boolean isSummary
   ) {
      JSONObject result;
      switch (analysisType) {
         case 1:
            result = getResultsFromADObjectAnalysis(
               customAnalysisCriteria,
               resultPageCriteria,
               sourceList,
               responseType,
               ruleParams,
               "ADSADUserGeneralDetails",
               "user",
               paginationParams,
               layoutName,
               pageLimit,
               startIndex,
               sourceCriteriaName,
               isSummary
            );
            break;
         case 2:
            result = getResultListForGPO(
               resultPageCriteria, sourceList, responseType, ruleParams, startIndex, paginationParams, layoutName, pageLimit, sourceCriteriaName, isSummary
            );
            break;
         default:
            throw new IllegalStateException("Unexpected Type value: " + analysisType);
      }

      return result;
   }

   public static JSONObject getFullResultList(JSONObject domainResult, JSONArray domainList) {
      JSONObject fullResultList = domainResult.getJSONObject(domainList.getString(0));

      for (int i = 1; i < domainList.length(); i++) {
         JSONObject domainResultList = domainResult.getJSONObject(domainList.getString(i));
         if (fullResultList.opt("RESULT_LIST") != null) {
            fullResultList.put(
               "RESULT_LIST", JSONUtil.concatJSONArray(fullResultList.getJSONArray("RESULT_LIST"), domainResultList.getJSONArray("RESULT_LIST"))
            );
         }

         if (fullResultList.opt("STATUS_RESULT_TABLE_LIST") != null) {
            fullResultList.put(
               "STATUS_RESULT_TABLE_LIST",
               concatStatusResultCount(fullResultList.getJSONObject("STATUS_RESULT_TABLE_LIST"), domainResultList.getJSONObject("STATUS_RESULT_TABLE_LIST"))
            );
         }

         fullResultList.put(
            "STATUS_ID",
            fullResultList.getInt("STATUS_ID") != ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
                  && domainResultList.getInt("STATUS_ID") != ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
               ? (
                  fullResultList.getInt("STATUS_ID") != ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus()
                        && domainResultList.getInt("STATUS_ID") != ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus()
                     ? ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getStatus()
                     : ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus()
               )
               : ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
         );
         fullResultList.put(
            "ANALYSIS_STATUS",
            fullResultList.getString("ANALYSIS_STATUS").equals("ads.common.status.failure")
                  && domainResultList.getString("ANALYSIS_STATUS").equals("ads.common.status.failure")
               ? "ads.common.status.failure"
               : (
                  fullResultList.getString("ANALYSIS_STATUS").equals("ads.compliance.analyzer.status.unable_to_verify")
                        && domainResultList.getString("ANALYSIS_STATUS").equals("ads.compliance.analyzer.status.unable_to_verify")
                     ? "ads.compliance.analyzer.status.unable_to_verify"
                     : "ads.common.status.success"
               )
         );
      }

      return fullResultList;
   }

   public static JSONObject concatStatusResultCount(JSONObject first, JSONObject second) {
      if (first != null && second != null) {
         first.put("ALL", first.getInt("ALL") + second.getInt("ALL"));
         first.put("UNABLE_VERIFY", first.getInt("UNABLE_VERIFY") + second.getInt("UNABLE_VERIFY"));
         first.put("SUCCESS", first.getInt("SUCCESS") + second.getInt("SUCCESS"));
         first.put("FAILED", first.getInt("FAILED") + second.getInt("FAILED"));
         return first;
      } else {
         return first == null && second == null ? null : (first != null ? first : second);
      }
   }

   public static String getFileTime(String oldAccValue) {
      Date today = new Date();
      Calendar cal = new GregorianCalendar();
      cal.setTime(today);
      int inactiveUsersDays = Integer.parseInt(oldAccValue);
      inactiveUsersDays *= -1;
      cal.add(5, inactiveUsersDays);
      Date date = cal.getTime();
      return String.valueOf((date.getTime() + 11644473600000L) * 10000L);
   }

   public static String getAbsRuleValue(String key, String ruleValue) {
      return !key.equals("LAST_LOGON_TIMESTAMP") && !key.equals("LAST_LOGON_TIME") && !key.equals("PASSWORD_LAST_SET") ? ruleValue : getFileTime(ruleValue);
   }

   public static boolean analyzeRuleParamData(ArrayList<ComplianceRuleParamData> ruleParams, DataSet dataSet) {
      try {
         for (ComplianceRuleParamData complianceRuleParamData : ruleParams) {
            if (dataSet.getValue(complianceRuleParamData.getParamName()) == null
               || !compareValue(
                  String.valueOf(dataSet.getValue(complianceRuleParamData.getParamName())),
                  getAbsRuleValue(complianceRuleParamData.getParamName(), complianceRuleParamData.getParamValue()),
                  complianceRuleParamData.getComparator()
               )) {
               return false;
            }
         }

         return true;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while checking the given condition for rule", (Throwable)var4);
         return false;
      }
   }

   public static HashMap<String, Long> getCountMap(
      SelectQuery selectQuery, List<String> domainList, String tableName, HashMap<String, Criteria> criteriaMapList
   ) throws Exception {
      SelectQuery countQuery = (SelectQuery)selectQuery.clone();
      List<Column> columnList = new ArrayList<>();

      for (String domainName : domainList) {
         CaseExpression domainCountExpression = new CaseExpression(domainName);
         Criteria domainCountCriteria = new Criteria(Column.getColumn("ADSDomainConfiguration", "DOMAIN_DNS_NAME"), domainName, 0)
            .and(new Criteria(Column.getColumn(tableName, "IS_DELETED"), 0, 0));
         domainCountExpression.addWhen(domainCountCriteria, 1);
         Column domainCountColumn = domainCountExpression.count();
         domainCountColumn.setColumnAlias(domainName);
         columnList.add(domainCountColumn);
      }

      criteriaMapList.forEach((statusKey, criteria) -> {
         CaseExpression statusCaseExpression = new CaseExpression(statusKey);
         statusCaseExpression.addWhen(criteria, 1);
         Column successCountColumn = statusCaseExpression.count();
         successCountColumn.setColumnAlias(statusKey);
         columnList.add(successCountColumn);
      });
      countQuery.addSelectColumns(columnList);
      HashMap<String, Long> countMap = new HashMap<>();

      try (Connection con = RelationalAPI.getInstance().getConnection()) {
         DataSet dataSet = RelationalAPI.getInstance().executeQuery(countQuery, con);
         if (dataSet.next()) {
            for (int i = 1; i <= dataSet.getColumnCount(); i++) {
               String columnName = dataSet.getColumnName(i);
               countMap.put(columnName, ((Integer)dataSet.getValue(columnName)).longValue());
            }
         }

         dataSet.close();
      }

      return countMap;
   }

   public static HashMap<String, HashMap<String, String>> getCountMapForComputer(
      SelectQuery selectQuery, List<String> deviceList, String tableName, HashMap<String, Criteria> criteriaMapList
   ) throws Exception {
      List<String> tempList = new ArrayList<>(deviceList);
      SelectQuery countQuery = (SelectQuery)selectQuery.clone();
      List<Column> columnList = new ArrayList<>();
      columnList.add(Column.getColumn(tableName, "COMMON_NAME"));
      columnList.add(Column.getColumn("ADSDomainConfiguration", "DOMAIN_NAME"));
      CaseExpression statusCaseExpression = new CaseExpression("STATUS");
      criteriaMapList.forEach((statusKey, criteria) -> {
         statusCaseExpression.addWhen(criteria, statusKey);
         statusCaseExpression.elseVal("UNABLE_VERIFY");
      });
      columnList.add(statusCaseExpression);
      countQuery.addSelectColumns(columnList);
      HashMap<String, String> countMap = new HashMap<>();
      HashMap<String, String> domainComputerMap = new HashMap<>();
      HashMap<String, HashMap<String, String>> countAndDomainMap = new HashMap<>();

      try (Connection con = RelationalAPI.getInstance().getConnection()) {
         DataSet dataSet = RelationalAPI.getInstance().executeQuery(countQuery, con);

         while (dataSet.next()) {
            String commonName = (String)dataSet.getValue("COMMON_NAME");
            String domainName = (String)dataSet.getValue("DOMAIN_NAME");
            domainComputerMap.put(commonName, domainName);
            tempList.removeIf(name -> {
               return name.equalsIgnoreCase(commonName);
            });
            countMap.put(commonName, (String)dataSet.getValue("STATUS"));
         }

         dataSet.close();
      }

      for (String notAvailableComputer : tempList) {
         countMap.put(notAvailableComputer, "UNABLE_VERIFY");
      }

      countAndDomainMap.put("COUNT_MAP", countMap);
      countAndDomainMap.put("DOMAIN_COMPUTER_MAP", domainComputerMap);
      return countAndDomainMap;
   }

   public static String getTableNameForColumn(List<String> tableNames, String columnName) {
      try {
         for (String tableName : tableNames) {
            TableDefinition childTableDef = MetaDataUtil.getTableDefinitionByName(tableName);
            if (childTableDef.getColumnNames().contains(columnName)) {
               return tableName;
            }
         }
      } catch (MetaDataException var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting table name for the specified column", (Throwable)var5);
      }

      return null;
   }

   public static Criteria formRuleCriteria(List<String> tableNames, ArrayList<ComplianceRuleParamData> ruleValue) {
      Criteria ruleCriteria = null;

      for (ComplianceRuleParamData complianceRuleParamData : ruleValue) {
         String paramName = complianceRuleParamData.getParamName();
         String paramValue = complianceRuleParamData.getParamValue();
         String tableName = getTableNameForColumn(tableNames, paramName);
         int comparator = complianceRuleParamData.getComparator();
         ruleCriteria = ruleCriteria == null
            ? new Criteria(Column.getColumn(tableName, paramName), getAbsRuleValue(paramName, paramValue), comparator)
            : ruleCriteria.and(new Criteria(Column.getColumn(tableName, paramName), getAbsRuleValue(paramName, paramValue), comparator));
         if (comparator == 6 || comparator == 4) {
            ruleCriteria = ruleCriteria.and(new Criteria(Column.getColumn(tableName, paramName), null, 1));
         }
      }

      return ruleCriteria;
   }

   public static SelectQuery getSelectQueryForRuleAnalysis(
      String tableName,
      List<String> joinTableList,
      String tableColumn,
      String joinTableColumn,
      int joinType,
      String sortColumn,
      List<String> sourceList,
      String sourceCriteriaTableName,
      String sourceCriteriaColumn,
      boolean isDeletedNeeded,
      Criteria customCriteria
   ) {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSDomainConfiguration"));
      selectQuery.addJoin(new Join("ADSDomainConfiguration", tableName, new String[]{"DOMAIN_ID"}, new String[]{"DOMAIN_ID"}, 2));

      for (String joinTableName : joinTableList) {
         selectQuery.addJoin(new Join(tableName, joinTableName, new String[]{tableColumn}, new String[]{joinTableColumn}, joinType));
      }

      if (sortColumn != null) {
         selectQuery.addSortColumn(new SortColumn(Column.getColumn(tableName, sortColumn), true));
      }

      Criteria sourceCriteria = new Criteria(Column.getColumn(sourceCriteriaTableName, sourceCriteriaColumn), sourceList.toArray(), 8, false);
      if (isDeletedNeeded) {
         sourceCriteria = sourceCriteria.and(new Criteria(Column.getColumn(tableName, "IS_DELETED"), 0, 0));
      }

      if (customCriteria != null) {
         sourceCriteria = sourceCriteria.and(customCriteria);
      }

      selectQuery.setCriteria(sourceCriteria);
      return selectQuery;
   }

   public static List<String> getObjectChildTableList(String objectClass) throws DataAccessException {
      SelectQuery childTableQuery = DBUtil.getJoinQuery(
         "ADSADObjects", "ADSADObjectTables", "OBJECT_ID", "OBJECT_ID", 2, new Criteria(Column.getColumn("ADSADObjects", "OBJECT_CLASS"), objectClass, 0)
      );
      childTableQuery.addSelectColumn(new Column(null, "*"));
      Iterator<?> childTableIterator = CommonUtil.getPersistence().get(childTableQuery).getRows("ADSADObjectTables");
      List<String> childTableList = new ArrayList<>();

      while (childTableIterator.hasNext()) {
         childTableList.add((String)((Row)childTableIterator.next()).get("TABLE_NAME"));
      }

      return childTableList;
   }

   public static JSONObject getResultsFromADObjectAnalysis(
      Criteria customAnalysisCriteria,
      String resultPageCriteria,
      JSONArray sourceList,
      String responseType,
      ArrayList<ComplianceRuleParamData> ruleParams,
      String tableName,
      String objectClass,
      JSONObject paginationParams,
      String layoutName,
      Integer pageLimit,
      Integer startIndex,
      String sourceCriteriaName,
      boolean isSummary
   ) {
      JSONObject ruleAnalysisResultData = new JSONObject();
      List<String> domainList = getAnalysisSourceMap(sourceList).get("DOMAIN_LIST");

      try {
         List<String> childTableList = getObjectChildTableList(objectClass);
         SelectQuery selectQuery = getSelectQueryForRuleAnalysis(
            tableName, childTableList, "UNIQUE_ID", "UNIQUE_ID", 1, null, domainList, "ADSDomainConfiguration", "DOMAIN_DNS_NAME", true, customAnalysisCriteria
         );
         childTableList.add(tableName);
         Criteria ruleCriteria = formRuleCriteria(childTableList, ruleParams);
         HashMap<String, Criteria> criteriaMap = new HashMap<>();
         criteriaMap.put("Success", ruleCriteria);
         criteriaMap.put("Failed", ruleCriteria.negate());
         HashMap<String, Long> countMap = getCountMap(selectQuery, domainList, tableName, criteriaMap);
         long successCount = countMap.get("Success");
         long failureCount = countMap.get("Failed");
         List<String> unableToVerifyDomainList = new ArrayList<>();

         for (String domainName : domainList) {
            if (countMap.get(domainName) == 0L) {
               unableToVerifyDomainList.add(domainName);
            }
         }

         long unableToVerifyCount = unableToVerifyDomainList.size();
         long all = successCount + failureCount + unableToVerifyCount;
         getRuleAnalysisResponseList(successCount, failureCount, unableToVerifyCount, ruleAnalysisResultData);
         if (ruleAnalysisResultData.has("STATUS_RESULT_TABLE_LIST") && ruleAnalysisResultData.optJSONObject("STATUS_RESULT_TABLE_LIST").getInt("ALL") <= 1) {
            ruleAnalysisResultData.remove("STATUS_RESULT_TABLE_LIST");
         }

         if (!isSummary) {
            JSONArray resultStatusList = new JSONArray();
            JSONArray unableToVerifyList = new JSONArray();
            startIndex = getPageStartIndex(
               startIndex, resultPageCriteria, successCount, failureCount, unableToVerifyCount, pageLimit, paginationParams, sourceCriteriaName
            );
            if (!resultPageCriteria.equals("UNABLE_VERIFY")) {
               if (!resultPageCriteria.equals("ALL")) {
                  ruleCriteria = resultPageCriteria.equals("SUCCESS") ? ruleCriteria : ruleCriteria.negate();
                  selectQuery.setCriteria(selectQuery.getCriteria().and(ruleCriteria));
               }

               int sourceLimit = Math.min(
                  Math.max(
                     resultPageCriteria.equals("SUCCESS")
                        ? (int)(successCount - startIndex.intValue())
                        : (
                           resultPageCriteria.equals("FAILED")
                              ? (int)(failureCount - startIndex.intValue())
                              : (int)(successCount + failureCount - startIndex.intValue())
                        ),
                     0
                  ),
                  pageLimit
               );
               if (paginationParams != null) {
                  paginationParams.getJSONObject("SOURCE_LIMIT").put(sourceCriteriaName, sourceLimit);
               }

               selectQuery.setRange(new Range(startIndex + 1, sourceLimit));
               selectQuery.addSortColumn(new SortColumn(Column.getColumn(tableName, "COMMON_NAME"), true));
               List<Column> columnList = new ArrayList<>();
               columnList.add(Column.getColumn(tableName, "COMMON_NAME"));
               columnList.add(Column.getColumn("ADSDomainConfiguration", "DOMAIN_NAME"));

               for (ComplianceRuleParamData complianceRuleParamData : ruleParams) {
                  String paramName = complianceRuleParamData.getParamName();
                  columnList.add(Column.getColumn(getTableNameForColumn(childTableList, paramName), paramName));
               }

               selectQuery.addSelectColumns(columnList);

               try (Connection con = RelationalAPI.getInstance().getConnection()) {
                  DataSet dataSet = RelationalAPI.getInstance().executeQuery(selectQuery, con);

                  while (dataSet.next()) {
                     JSONObject resultStatus = new JSONObject();
                     String commonName = (String)dataSet.getValue("COMMON_NAME");
                     String domainNamex = (String)dataSet.getValue("DOMAIN_NAME");
                     if (!resultPageCriteria.equals("SUCCESS") && !analyzeRuleParamData(ruleParams, dataSet)) {
                        populateResultPageStatus(
                           resultStatus,
                           responseType,
                           commonName,
                           "FAILED",
                           sourceCriteriaName,
                           rb.getString("ads.compliance.source_type." + sourceCriteriaName + "_user"),
                           layoutName,
                           null,
                           null
                        );
                     } else {
                        populateResultPageStatus(
                           resultStatus,
                           responseType,
                           commonName,
                           "SUCCESS",
                           sourceCriteriaName,
                           rb.getString("ads.compliance.source_type." + sourceCriteriaName + "_user"),
                           layoutName,
                           null,
                           null
                        );
                     }

                     resultStatus.put("DOMAIN_NAME", domainNamex);
                     resultStatusList.put(resultStatus);
                  }

                  ruleAnalysisResultData.put("RESULT_LIST", resultStatusList);
                  dataSet.close();
               }
            }

            int resultLength = resultStatusList.length();
            if ((resultPageCriteria.equals("ALL") && resultLength != pageLimit || resultPageCriteria.equals("UNABLE_VERIFY")) && unableToVerifyCount != 0L) {
               if (resultPageCriteria.equals("ALL")) {
                  startIndex = (int)Math.max(unableToVerifyCount - (all - startIndex.intValue()), 0L);
                  pageLimit = pageLimit - resultLength;
               }

               if (paginationParams != null) {
                  JSONObject sourceLimitParams = paginationParams.getJSONObject("SOURCE_LIMIT");
                  sourceLimitParams.put(sourceCriteriaName, sourceLimitParams.optInt(sourceCriteriaName, 0) + pageLimit);
               }

               pageLimit = Math.min(pageLimit + startIndex, (int)unableToVerifyCount);

               for (int i = startIndex; i < pageLimit; i++) {
                  JSONObject resultStatus = new JSONObject();
                  populateResultPageStatus(
                     resultStatus,
                     responseType,
                     rb.getString("ads.compliance.report.all_users"),
                     "UNABLE_VERIFY",
                     sourceCriteriaName,
                     rb.getString("ads.compliance.source_type." + sourceCriteriaName + "_user"),
                     layoutName,
                     null,
                     null
                  );
                  resultStatus.put("DOMAIN_NAME", unableToVerifyDomainList.get(i));
                  unableToVerifyList.put(resultStatus);
               }

               ruleAnalysisResultData.put("UNABLE_TO_VERIFY_LIST", unableToVerifyList);
            }
         }
      } catch (Exception var49) {
         ruleAnalysisResultData.put("ANALYSIS_STATUS", "ads.common.status.failure");
         LOGGER.log(Level.SEVERE, "Exception occurred while analysing AD Objects Rules", (Throwable)var49);
      }

      return ruleAnalysisResultData;
   }

   public static void populateResultPageStatus(
      JSONObject resultStatus,
      String responseType,
      String commonName,
      String statusKey,
      String sourceCriteriaName,
      String type,
      String layoutName,
      String statusMsg,
      List<String> failedUserList
   ) {
      resultStatus.put(responseType, commonName);
      JSONObject statusMap = new JSONObject(status.getJSONObject(statusKey).toString());
      if (statusKey.equals("UNABLE_VERIFY")) {
         if (statusMsg != null) {
            statusMap.put("VALUE", statusMsg);
         }

         resultStatus.put("HELP_DOC_LINK", "ads.home.layout.name.compliance.analyzer.ts_link");
      } else if (statusKey.equals("FAILED")) {
         resultStatus.put("HELP_DOC_LINK", layoutName + ".rule_link");
      }

      if (failedUserList != null && !failedUserList.isEmpty()) {
         statusMap.put("VALUE", "Failed Users List:" + failedUserList);
      }

      resultStatus.put("STATUS", statusMap);
      resultStatus.put("CRITERIA", sourceCriteriaName);
      resultStatus.put("TYPE", type);
   }

   public static void getRuleAnalysisResponseList(Long success, Long failure, Long unableToVerify, JSONObject result) {
      JSONObject count = new JSONObject();
      count.put("SUCCESS", success);
      count.put("FAILED", failure);
      count.put("UNABLE_VERIFY", unableToVerify);
      count.put("ALL", success + failure + unableToVerify);
      if (success + failure + unableToVerify == 0L) {
         result.put("ANALYSIS_STATUS", "ads.compliance.analyzer.status.unable_to_verify");
         result.put("STATUS_ID", ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus());
      } else {
         int statusID = failure > 0L
            ? ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
            : (
               unableToVerify > 0L
                  ? ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus()
                  : ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getStatus()
            );
         String analysisStatus = "ads.common.status.success";
         result.put("STATUS_ID", statusID);
         if (unableToVerify > 0L) {
            analysisStatus = "ads.compliance.analyzer.status.unable_to_verify";
            if (success + failure > 0L) {
               analysisStatus = "ads.compliance.analyzer.status.unable_to_verify_for_some_sources";
            }
         }

         result.put("ANALYSIS_STATUS", analysisStatus);
         result.put("STATUS_RESULT_TABLE_LIST", count);
      }
   }

   public static String getDomainName(String distinguishedName) {
      return distinguishedName.replaceAll("DC=", "").replaceAll(",", ".").toLowerCase();
   }

   public static DataObject getDataObjectForRuleAnalysis(
      String tableName,
      List<String> joinTableList,
      String tableColumn,
      String joinTableColumn,
      int joinType,
      String sortColumn,
      List<String> sourceList,
      String sourceCriteriaColumn,
      Criteria customCriteria,
      boolean isDeletedNeeded
   ) throws DataAccessException {
      SelectQuery selectQuery = getSelectQueryForRuleAnalysis(
         tableName,
         joinTableList,
         tableColumn,
         joinTableColumn,
         joinType,
         sortColumn,
         sourceList,
         "ADSDomainConfiguration",
         sourceCriteriaColumn,
         isDeletedNeeded,
         customCriteria
      );
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      return CommonUtil.getPersistence().get(selectQuery);
   }

   public static List<HashMap<String, String>> getGPContainerVsRuleValueMappingList(ArrayList<ComplianceRuleParamData> ruleName, DataObject dataObject) throws DataAccessException {
      List<HashMap<String, String>> ruleValueMappingList = new ArrayList<>();

      for (ComplianceRuleParamData complianceRuleParamData : ruleName) {
         ruleValueMappingList.add(ComplianceGpoHandler.gpContainerVsRuleValueMapping(complianceRuleParamData.getParamName(), dataObject));
      }

      return ruleValueMappingList;
   }

   public static HashMap<String, List<String>> getOUVsAppliedGPOListMapping(DataObject gpoDetailsDataObject, DataObject ouDetailsdataObject) {
      try {
         Criteria gpLinkCriteria = new Criteria(Column.getColumn("ADSADOUGeneralDetails", "GP_LINK"), null, 1);
         gpLinkCriteria = gpLinkCriteria.or(new Criteria(Column.getColumn("ADSADOUGeneralDetails", "GP_OPTIONS"), null, 1));
         Iterator<?> ouIterator = ouDetailsdataObject.getRows("ADSADOUGeneralDetails", gpLinkCriteria);
         HashMap<String, List<String>> ouWithGPLink = new HashMap<>();

         while (ouIterator.hasNext()) {
            Row ouRow = (Row)ouIterator.next();
            List<String> gpoArray = new ArrayList<>();
            List<String> linkGpoArray = new ArrayList<>();
            List<String> enforceGpoArray = new ArrayList<>();
            boolean isSuccess = getAppliedGPOArray(ouRow, ouDetailsdataObject, gpoDetailsDataObject, gpoArray, linkGpoArray, enforceGpoArray, false);
            if (isSuccess) {
               ouWithGPLink.put((String)ouRow.get("DISTINGUISHED_NAME"), gpoArray);
            }
         }

         return ouWithGPLink;
      } catch (DataAccessException var10) {
         LOGGER.log(Level.SEVERE, "Exception in while getting OU Details from database", (Throwable)var10);
         return null;
      }
   }

   private static HashMap<String, List<String>> getAnalysisSourceMap(JSONArray sourceList) {
      HashMap<String, List<String>> analysisSourceMap = new HashMap<>();
      List<String> domainList = new ArrayList<>();
      List<String> computerList = new ArrayList<>();
      analysisSourceMap.put("DOMAIN_LIST", domainList);
      analysisSourceMap.put("COMPUTER_LIST", computerList);

      for (int i = 0; i < sourceList.length(); i++) {
         String sourceName = sourceList.getString(i);
         if (sourceName.contains("@")) {
            int separatorSymbol = sourceName.lastIndexOf("@");
            computerList.add(sourceName.substring(0, separatorSymbol));
            String domainName = sourceName.substring(separatorSymbol + 1);
            if (!domainList.contains(domainName)) {
               domainList.add(domainName);
            }
         } else if (sourceName.contains("DC=")) {
            domainList.add(getDomainName(sourceName));
         } else {
            domainList.add(sourceName);
         }
      }

      return analysisSourceMap;
   }

   public static JSONObject getResultListForGPO(
      String resultPageCriteria,
      JSONArray sourceList,
      String responseType,
      ArrayList<ComplianceRuleParamData> ruleParams,
      Integer startIndex,
      JSONObject paginationParams,
      String layoutName,
      Integer pageLimit,
      String sourceCriteriaName,
      boolean isSummary
   ) {
      HashMap<String, List<String>> analysisSourceMap = getAnalysisSourceMap(sourceList);
      List<String> domainList = analysisSourceMap.get("DOMAIN_LIST");
      List<String> computerList = analysisSourceMap.get("COMPUTER_LIST");
      HashMap<String, List<String>> analysisResultsForGPO = getAnalysisResultsForGPO(domainList, ruleParams);
      if (analysisResultsForGPO != null && !analysisResultsForGPO.isEmpty()) {
         List<String> successList = analysisResultsForGPO.get("Success");
         List<String> failureList = analysisResultsForGPO.get("Failed");
         return responseType.equals("OU_PATH")
            ? getGPOAnalysisResultForOU(
               successList, failureList, responseType, resultPageCriteria, sourceCriteriaName, paginationParams, layoutName, startIndex, pageLimit, isSummary
            )
            : getGPOAnalysisResultForComputer(
               successList,
               failureList,
               computerList,
               responseType,
               resultPageCriteria,
               sourceCriteriaName,
               paginationParams,
               layoutName,
               startIndex,
               pageLimit,
               isSummary
            );
      } else {
         return null;
      }
   }

   public static String[] getEnforce(String gpLink) {
      String[] enforce = gpLink.split(";");
      enforce[0] = enforce[0].substring(0, enforce[0].indexOf(",")).replaceAll("(?i)cn=", "");
      return enforce;
   }

   public static boolean getAppliedGPOArray(
      Row ouRow,
      DataObject dataObject,
      DataObject gpoDetailsDataObject,
      List<String> gpoArray,
      List<String> linkGpoArray,
      List<String> enforceArray,
      boolean onlyEnforce
   ) {
      try {
         String ouGpLink = (String)ouRow.get("GP_LINK");
         String distinguishedName = (String)ouRow.get("DISTINGUISHED_NAME");
         boolean isGPODataAvailable = true;
         if (ouGpLink != null && !ouGpLink.trim().isEmpty()) {
            String[] gpLinks = ouGpLink.split("\\[LDAP://");
            isGPODataAvailable = false;

            for (int i = gpLinks.length - 1; i > 0; i--) {
               String[] gpEnforce = getEnforce(gpLinks[i].substring(0, gpLinks[i].length() - 1));
               String gpContainerName = gpEnforce[0];
               Row gpoDetailsRow = gpoDetailsDataObject.getRow(
                  "ADSADGPODetails",
                  new Criteria(new Column("ADSADGPODetails", "DOMAIN_ID"), ouRow.get("DOMAIN_ID"), 0)
                     .and(new Criteria(new Column("ADSADGPODetails", "GPO_DN"), gpContainerName, 12))
               );
               if (gpoDetailsRow != null) {
                  isGPODataAvailable = true;
                  String uniqueId = String.valueOf(gpoDetailsRow.get("UNIQUE_ID"));
                  String enforceStatus = gpEnforce[1];
                  if (!enforceStatus.equals("1") && !enforceStatus.equals("3") && !enforceStatus.equals("2") && !onlyEnforce) {
                     linkGpoArray.add(uniqueId);
                  } else if (enforceStatus.equals("2")) {
                     enforceArray.add(0, uniqueId);
                  }
               }
            }
         }

         int gpOptions = ouRow.get("GP_OPTIONS") == null ? 0 : (Integer)ouRow.get("GP_OPTIONS");
         if (distinguishedName.contains("OU") || distinguishedName.contains("CN")) {
            return getAppliedGPOArray(
               dataObject.getRow(
                  "ADSADOUGeneralDetails",
                  new Criteria(
                     Column.getColumn("ADSADOUGeneralDetails", "DISTINGUISHED_NAME"), distinguishedName.substring(distinguishedName.indexOf(",") + 1), 0
                  )
               ),
               dataObject,
               gpoDetailsDataObject,
               gpoArray,
               linkGpoArray,
               enforceArray,
               gpOptions == 1 || onlyEnforce
            );
         } else if (!isGPODataAvailable) {
            return false;
         } else {
            gpoArray.addAll(enforceArray);
            gpoArray.addAll(linkGpoArray);
            return true;
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, String.format("Exception in getting AppliedGPOArray for %s", ouRow.get("DISTINGUISHED_NAME")), (Throwable)var17);
         return false;
      }
   }

   public static HashMap<String, List<String>> getAnalysisResultsForGPO(List<String> domainList, ArrayList<ComplianceRuleParamData> ruleParams) {
      try {
         HashMap<String, List<String>> gpoAnalysisResults = new HashMap<>();
         DataObject ouDetailsDataObject = getDataObjectForRuleAnalysis(
            "ADSADOUGeneralDetails", new ArrayList<>(), null, null, 0, null, domainList, "DOMAIN_DNS_NAME", null, true
         );
         List<String> joinTableList = new ArrayList<>();
         joinTableList.add("ADSGPOSettingDetails");
         DataObject gpoDetailsDataObject = getDataObjectForRuleAnalysis(
            "ADSADGPODetails", joinTableList, "UNIQUE_ID", "GP_CONTAINER_ID", 2, null, domainList, "DOMAIN_DNS_NAME", null, true
         );
         HashMap<String, List<String>> ouVsAppliedGPOListMapping = new HashMap<>();
         List<HashMap<String, String>> gpContainerVsRuleValueMappingList = new ArrayList<>();
         if (!ouDetailsDataObject.isEmpty() && !gpoDetailsDataObject.isEmpty()) {
            ouVsAppliedGPOListMapping = getOUVsAppliedGPOListMapping(gpoDetailsDataObject, ouDetailsDataObject);
            gpContainerVsRuleValueMappingList = getGPContainerVsRuleValueMappingList(ruleParams, gpoDetailsDataObject);
         }

         List<String> successList = new ArrayList<>();
         List<String> failureList = new ArrayList<>();
         if (ouVsAppliedGPOListMapping != null && !ouVsAppliedGPOListMapping.isEmpty()) {
            Iterator<String> ouNames = ouVsAppliedGPOListMapping.keySet().iterator();
            Criteria gpOptions = new Criteria(Column.getColumn("ADSADOUGeneralDetails", "GP_OPTIONS"), 1, 1);
            gpOptions = gpOptions.or(new Criteria(Column.getColumn("ADSADOUGeneralDetails", "GP_OPTIONS"), null, 0));

            while (ouNames.hasNext()) {
               String ouName = ouNames.next();
               List<String> appliedGPOArray = ouVsAppliedGPOListMapping.get(ouName);
               boolean ruleAnalysisResult = appliedGPOArray != null && getRuleAnalysisResult(appliedGPOArray, gpContainerVsRuleValueMappingList, ruleParams);
               List<String> tempList = ruleAnalysisResult ? successList : failureList;
               tempList.add(ouName);
               addChildOUStatusList(ouDetailsDataObject, gpOptions, ouName, tempList);
            }
         }

         gpoAnalysisResults.put("Success", successList);
         gpoAnalysisResults.put("Failed", failureList);
         return gpoAnalysisResults;
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in getting GPO List", (Throwable)var16);
         return null;
      }
   }

   public static JSONObject getGPOAnalysisResultForOU(
      List<String> successList,
      List<String> failureList,
      String responseType,
      String resultPageCriteria,
      String sourceCriteriaName,
      JSONObject paginationParams,
      String layoutName,
      Integer startIndex,
      Integer pageLimit,
      boolean isSummary
   ) {
      long successCount = successList.size();
      long failureCount = failureList.size();
      JSONObject ruleAnalysisResultData = new JSONObject();
      getRuleAnalysisResponseList(successCount, failureCount, 0L, ruleAnalysisResultData);
      JSONArray resultStatusList = new JSONArray();
      if (!isSummary) {
         startIndex = getPageStartIndex(startIndex, resultPageCriteria, successCount, failureCount, 0L, pageLimit, paginationParams, sourceCriteriaName);
         pageLimit = startIndex + pageLimit;
         if (paginationParams != null && !paginationParams.isEmpty()) {
            paginationParams.optJSONObject("INDEX", new JSONObject()).put(sourceCriteriaName, startIndex);
            paginationParams.optJSONObject("SOURCE_LIMIT").put(sourceCriteriaName, pageLimit - startIndex);
         }

         Comparator<String> caseInsensitiveComparator = String.CASE_INSENSITIVE_ORDER;
         successList.sort(caseInsensitiveComparator);
         failureList.sort(caseInsensitiveComparator);
         if (!resultPageCriteria.equals("ALL")) {
            List<String> tempList = resultPageCriteria.equals("SUCCESS") ? successList : failureList;
            pageLimit = Math.min(pageLimit, tempList.size());

            for (int i = startIndex; i < pageLimit; i++) {
               JSONObject resultStatus = new JSONObject();
               populateResultPageStatus(
                  resultStatus,
                  responseType,
                  tempList.get(i),
                  resultPageCriteria,
                  sourceCriteriaName,
                  rb.getString("ads.compliance.source_type." + sourceCriteriaName + "_device"),
                  layoutName,
                  null,
                  null
               );
               resultStatusList.put(resultStatus);
            }
         } else {
            int i = 0;
            int j = 0;

            while ((pageLimit == -1 || startIndex < pageLimit) && (successList.size() > i || failureList.size() > j)) {
               JSONObject resultStatus = new JSONObject();
               String statusMsg;
               String statusName;
               if (!failureList.isEmpty()
                  && failureList.size() > j
                  && (successList.isEmpty() || successList.size() <= i || successList.get(i).compareToIgnoreCase(failureList.get(j)) >= 0)) {
                  statusMsg = "FAILED";
                  statusName = failureList.get(j);
                  j++;
               } else {
                  statusMsg = "SUCCESS";
                  statusName = successList.get(i);
                  i++;
               }

               if (startIndex < i + j) {
                  populateResultPageStatus(
                     resultStatus,
                     responseType,
                     statusName,
                     statusMsg,
                     sourceCriteriaName,
                     rb.getString("ads.compliance.source_type." + sourceCriteriaName + "_device"),
                     layoutName,
                     null,
                     null
                  );
                  resultStatusList.put(resultStatus);
                  startIndex = startIndex + 1;
               }
            }
         }

         ruleAnalysisResultData.put("RESULT_LIST", resultStatusList);
      }

      return ruleAnalysisResultData;
   }

   public static JSONObject getGPOAnalysisResultForComputer(
      List<String> successList,
      List<String> failureList,
      List<String> deviceList,
      String responseType,
      String resultPageCriteria,
      String sourceCriteriaName,
      JSONObject paginationParams,
      String layoutName,
      Integer startIndex,
      Integer pageLimit,
      boolean isSummary
   ) {
      JSONObject ruleAnalysisResultData = null;
      List<String> successDCList = getDCsFromOUList(successList);
      List<String> failedDCList = getDCsFromOUList(failureList);

      try {
         ruleAnalysisResultData = new JSONObject();
         SelectQuery computerDetailsSelectQuery = getSelectQueryForRuleAnalysis(
            "ADSADComputerGeneralDetails", new ArrayList<>(), null, null, 0, null, deviceList, "ADSADComputerGeneralDetails", "COMMON_NAME", true, null
         );
         Criteria successRuleCriteria = getRuleStatusCriteria(successList, successDCList);
         Criteria failureRuleCriteria = getRuleStatusCriteria(failureList, failedDCList);
         HashMap<String, Criteria> criteriaMap = new HashMap<>();
         criteriaMap.put("SUCCESS", successRuleCriteria);
         criteriaMap.put("FAILED", failureRuleCriteria);
         HashMap<String, HashMap<String, String>> countAndDomainMap = getCountMapForComputer(
            computerDetailsSelectQuery, deviceList, "ADSADComputerGeneralDetails", criteriaMap
         );
         HashMap<String, String> countMap = countAndDomainMap.get("COUNT_MAP");
         HashMap<String, String> domainComputerMap = countAndDomainMap.get("DOMAIN_COMPUTER_MAP");
         long success = countMap.entrySet().stream().filter(entryx -> {
            return "SUCCESS".equals(entryx.getValue());
         }).count();
         long failure = countMap.entrySet().stream().filter(entryx -> {
            return "FAILED".equals(entryx.getValue());
         }).count();
         long unableToVerify = countMap.entrySet().stream().filter(entryx -> {
            return "UNABLE_VERIFY".equals(entryx.getValue());
         }).count();
         getRuleAnalysisResponseList(success, failure, unableToVerify, ruleAnalysisResultData);
         if (!isSummary) {
            startIndex = getPageStartIndex(startIndex, resultPageCriteria, success, failure, unableToVerify, pageLimit, paginationParams, sourceCriteriaName);
            pageLimit = Math.min(startIndex + pageLimit, pageLimit);
            startIndex = Math.max(startIndex, 0);
            if (paginationParams != null && !paginationParams.isEmpty()) {
               paginationParams.optJSONObject("INDEX", new JSONObject()).put(sourceCriteriaName, startIndex);
               paginationParams.optJSONObject("SOURCE_LIMIT").put(sourceCriteriaName, pageLimit);
            }

            Iterator<Entry<String, String>> iterator;
            if (resultPageCriteria.equals("ALL")) {
               iterator = countMap.entrySet()
                  .stream()
                  .sorted(Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER))
                  .skip(startIndex.intValue())
                  .limit(pageLimit.intValue())
                  .iterator();
            } else {
               iterator = countMap.entrySet().stream().filter(entryx -> {
                  return resultPageCriteria.equals(entryx.getValue());
               }).sorted(Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER)).skip(startIndex.intValue()).limit(pageLimit.intValue()).iterator();
            }

            JSONArray resultStatusList = new JSONArray();

            while (iterator.hasNext()) {
               JSONObject resultStatus = new JSONObject();
               Entry<String, String> entry = iterator.next();
               String commonName = entry.getKey();
               populateResultPageStatus(
                  resultStatus,
                  responseType,
                  commonName,
                  entry.getValue(),
                  sourceCriteriaName,
                  rb.getString("ads.compliance.source_type." + sourceCriteriaName + "_device"),
                  layoutName,
                  null,
                  null
               );
               resultStatus.put("DOMAIN_NAME", domainComputerMap.getOrDefault(commonName, "-"));
               resultStatusList.put(resultStatus);
            }

            ruleAnalysisResultData.put("RESULT_LIST", resultStatusList);
         }
      } catch (Exception var32) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting status List for GPO Sync", (Throwable)var32);
      }

      return ruleAnalysisResultData;
   }

   public static List<String> getDCsFromOUList(List<String> ouList) {
      List<String> dcList = new ArrayList<>();

      for (int i = 0; i < ouList.size(); i++) {
         if (ouList.get(i).startsWith("DC=")) {
            dcList.add(ouList.get(i));
            ouList.remove(ouList.get(i));
            i--;
         }
      }

      return dcList;
   }

   public static Criteria getRuleStatusCriteria(List<String> ouList, List<String> dcList) {
      return new Criteria(Column.getColumn("ADSADComputerGeneralDetails", "ROLE"), "Workstation or Server", 0)
         .and(new Criteria(Column.getColumn("ADSADComputerGeneralDetails", "OU_DN_NAME"), ouList.toArray(), 8))
         .or(
            new Criteria(Column.getColumn("ADSADComputerGeneralDetails", "ROLE"), "Domain Controller", 0)
               .and(new Criteria(Column.getColumn("ADSDomainConfiguration", "DEFAULT_NAMING_CONTEXT"), dcList.toArray(), 8))
         )
         .and(new Criteria(Column.getColumn("ADSADComputerGeneralDetails", "IS_DELETED"), 0, 0));
   }

   public static boolean compareValue(String ruleValue, String checkValue, int comparison) {
      switch (comparison) {
         case 0:
            return ruleValue.equals(checkValue);
         case 4:
            return Long.parseLong(ruleValue) >= Long.parseLong(checkValue) && Long.parseLong(ruleValue) > 0L;
         case 6:
            return Long.parseLong(ruleValue) <= Long.parseLong(checkValue) && Long.parseLong(ruleValue) > 0L;
         default:
            throw new IllegalStateException("Unexpected Comparison value: " + comparison);
      }
   }

   public static boolean getRuleAnalysisResult(List<String> appliedGPOArray, HashMap<String, String> ruleAnalyzer, String checkValue, int comparator) {
      for (String gpoUniqueId : appliedGPOArray) {
         String ruleValue = ruleAnalyzer.get(gpoUniqueId);
         if (ruleValue != null) {
            return compareValue(ruleValue, checkValue, comparator);
         }
      }

      return false;
   }

   public static boolean getRuleAnalysisResult(
      List<String> appliedGPOArray, List<HashMap<String, String>> ruleAnalyzer, ArrayList<ComplianceRuleParamData> ruleList
   ) {
      boolean ruleAnalysisResult = true;

      for (int i = 0; i < ruleList.size(); i++) {
         ComplianceRuleParamData complianceRuleParamData = ruleList.get(i);
         boolean currentResult = getRuleAnalysisResult(
            appliedGPOArray, ruleAnalyzer.get(i), complianceRuleParamData.getParamValue(), complianceRuleParamData.getComparator()
         );
         if (i > 0 && ruleList.get(i - 1).getParamName().equals(complianceRuleParamData.getParamName())) {
            ruleAnalysisResult = ruleAnalysisResult || currentResult;
         } else {
            ruleAnalysisResult = ruleAnalysisResult && currentResult;
         }
      }

      return ruleAnalysisResult;
   }

   public static int getPageStartIndex(
      Integer startIndex,
      String resultPageCriteria,
      long successCount,
      long failureCount,
      long unableToVerifyCount,
      int pageLimit,
      JSONObject paginationParams,
      String sourceCriteriaName
   ) {
      if (startIndex == null) {
         startIndex = resultPageCriteria.equals("SUCCESS")
            ? (int)(successCount - pageLimit)
            : (
               resultPageCriteria.equals("FAILED")
                  ? (int)(failureCount - pageLimit)
                  : (
                     resultPageCriteria.equals("UNABLE_VERIFY")
                        ? (int)(unableToVerifyCount - pageLimit)
                        : (int)(successCount + failureCount + unableToVerifyCount - pageLimit)
                  )
            );
         paginationParams.getJSONObject("INDEX").put(sourceCriteriaName, startIndex);
      }

      return startIndex;
   }

   public static void addChildOUStatusList(DataObject dataObject, Criteria gpOptions, String ouName, List<String> list) throws DataAccessException {
      if (!ouName.contains("CN=System,DC=")) {
         Criteria gpLinkCriteria = new Criteria(Column.getColumn("ADSADOUGeneralDetails", "OU_DN_NAME"), ouName, 0);
         gpLinkCriteria = gpLinkCriteria.and(new Criteria(Column.getColumn("ADSADOUGeneralDetails", "GP_LINK"), null, 0));
         Iterator<?> subOUIterator = dataObject.getRows("ADSADOUGeneralDetails", gpLinkCriteria.and(gpOptions));

         while (subOUIterator.hasNext()) {
            String distinguishedName = (String)((Row)subOUIterator.next()).get("DISTINGUISHED_NAME");
            list.add(distinguishedName);
            addChildOUStatusList(dataObject, gpOptions, distinguishedName, list);
         }
      }
   }

   static {
      try {
         rb = I18N.getInstance().getBundle();
         ComplianceAnalyzerUtil.initializeResultStatus(status);
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Error Occurred while initializing Variables for Rule Analysis", (Throwable)var1);
      }
   }
}
