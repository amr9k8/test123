package com.manageengine.idmf.fw.conditionalaccess.configuration;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.util.QueryUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPFactors;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessPolicy;
import com.manageengine.idmf.fw.conditionalaccess.policies.assignments.CAPAssignments;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureUtil;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import com.manageengine.idmf.fw.util.expressionparser.BooleanExpressionParser;
import com.manageengine.idmf.fw.util.expressionparser.lexer.LexicalAnalyzer;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.TransactionManager;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPConfigHandler {
   private static Logger logger = Logger.getLogger(CAPConfigHandler.class.getName());

   private static Criteria getPolicyIdCriteria(int policyId, int comparator) {
      return new Criteria(Column.getColumn("IDMFConditionalAccessPolicies", "POLICY_ID"), policyId, comparator, Boolean.FALSE);
   }

   private static Criteria getPolicyIdCriteria(int policyId) {
      return getPolicyIdCriteria(policyId, 0);
   }

   private static Criteria getPolicyNameCriteria(String policyName) {
      return new Criteria(Column.getColumn("IDMFConditionalAccessPolicies", "POLICY_NAME"), policyName, 0, Boolean.FALSE);
   }

   public static boolean isPolicyNameExists(String policyName, Integer currentPolicyId) throws DataAccessException {
      boolean result = false;

      try {
         Criteria criteria = getPolicyNameCriteria(policyName);
         if (currentPolicyId != null) {
            criteria = criteria.and(getPolicyIdCriteria(currentPolicyId, 1));
         }

         result = !CommonUtil.getPersistenceLite().get("IDMFConditionalAccessPolicies", criteria).isEmpty();
      } finally {
         logger.log(Level.INFO, "Conditional Access Policy name check for {0}", result);
      }

      return result;
   }

   public static SelectQuery getPoliciesSelectQuery(JSONObject reportOptions) {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("IDMFConditionalAccessPolicies"));
      if (reportOptions != null) {
         JSONObject searchData = reportOptions.optJSONObject("SEARCH_DATA");
         Boolean isEnabledOnly = reportOptions.optBoolean("IS_ENABLED_ONLY");
         if (searchData != null) {
            String policyName = searchData.optString("POLICY_NAME");
            if (!policyName.isEmpty()) {
               selectQuery.setCriteria(
                  new Criteria(
                     Column.getColumn("IDMFConditionalAccessPolicies", "POLICY_NAME"), QueryUtil.mickeyCriteriaEscape(policyName, new String[]{"*", "?"}), 12
                  )
               );
            }
         }

         if (isEnabledOnly) {
            selectQuery.setCriteria(new Criteria(Column.getColumn("IDMFConditionalAccessPolicies", "IS_ENABLED"), isEnabledOnly, 0));
         }
      }

      selectQuery.addSortColumn(new SortColumn("IDMFConditionalAccessPolicies", "PRIORITY", true));
      selectQuery.addSelectColumn(Column.getColumn("IDMFConditionalAccessPolicies", "*"));
      IDMAPIFactory.getInstance().getCAPDataProvider().constructExtendedColumnsQuery(selectQuery);
      return selectQuery;
   }

   public static JSONArray getAvailablePolicies(JSONObject reportOptions, JSONObject meta) throws DataAccessException {
      SelectQuery selectQuery = getPoliciesSelectQuery(reportOptions);
      if (meta != null) {
         int pageSize = reportOptions.optInt("PAGE_SIZE", 25);
         int pageNumber = reportOptions.optInt("PAGE_NUMBER", 1);
         int totalCount = (int)DBUtilHandler.getTotalCount(selectQuery);
         JSONAPIUtil.getPaginationMeta(meta, pageNumber, pageSize, totalCount);
         selectQuery.setRange(DBUtil.constructRange(pageNumber, pageSize));
      }

      DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
      JSONArray policies = new JSONArray();
      if (!dataObject.isEmpty()) {
         Iterator rowsIterator = dataObject.getRows("IDMFConditionalAccessPolicies");

         while (rowsIterator.hasNext()) {
            policies.put(ConditionalAccessPolicy.getPolicyDetails((Row)rowsIterator.next(), true, dataObject));
         }
      }

      return policies;
   }

   public static JSONArray getAllPoliciesGeneralDetails(JSONObject poliyDetails) throws DataAccessException {
      SelectQuery selectQuery = getPoliciesSelectQuery(poliyDetails);
      DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
      JSONArray policies = new JSONArray();
      if (!dataObject.isEmpty()) {
         Iterator rowsIterator = dataObject.getRows("IDMFConditionalAccessPolicies");

         while (rowsIterator.hasNext()) {
            Row policyRow = (Row)rowsIterator.next();
            JSONObject policyDetail = new JSONObject();
            policyDetail.put("POLICY_ID", policyRow.get("POLICY_ID"));
            policyDetail.put("POLICY_NAME", policyRow.get("POLICY_NAME"));
            policies.put(policyDetail);
         }
      }

      return policies;
   }

   public static JSONObject getPolicyDetails(int policyId) throws DataAccessException {
      Row policyRow = (Row)DBUtil.getRowFromTable("IDMFConditionalAccessPolicies", "POLICY_ID", policyId);
      return ConditionalAccessPolicy.getPolicyDetails(policyRow, true, IDMAPIFactory.getInstance().getCAPDataProvider().getExtendedColumnsDataObject(policyId));
   }

   public static synchronized void updatePolicyDetails(int policyId, JSONObject policyDetails) throws Exception {
      logger.log(Level.INFO, "Request to update Conditioinal Access Policy with id {0}", policyId);
      setPolicyDetails(policyDetails, policyId);
   }

   public static void deletePolicy(int policyId) throws Exception {
      CommonUtil.getPersistence(new boolean[0]).delete(getPolicyIdCriteria(policyId));
   }

   public static synchronized Integer createPolicy(JSONObject policyDetails) throws Exception {
      logger.log(Level.INFO, "Request to create Conditioinal Access Policy");
      return setPolicyDetails(policyDetails, null);
   }

   private static Integer setPolicyDetails(JSONObject policyDetails, Integer policyId) throws Exception {
      TransactionManager transactionManager = DataAccess.getTransactionManager();

      try {
         transactionManager.begin();
         if (isPolicyNameExists(policyDetails.optString("POLICY_NAME"), policyId)) {
            throw new IDMException(IDMErrorCode.POLICY_NAME_EXISTS);
         } else {
            DataObject dataObject;
            Row policyRow;
            if (policyId != null) {
               dataObject = DataAccess.get(
                  Arrays.asList("IDMFConditionalAccessPolicies", "IDMFConditionalAccessPoliciesVsFactors", "IDMFConditionalAccessPoliciesVsFeatures"),
                  Arrays.asList("IDMFConditionalAccessPoliciesVsFeatures"),
                  getPolicyIdCriteria(policyId)
               );
               policyRow = dataObject.getFirstRow("IDMFConditionalAccessPolicies");
               policyRow.set("PRIORITY", policyDetails.optInt("PRIORITY", (Integer)policyRow.get("PRIORITY")));
            } else {
               dataObject = DataAccess.constructDataObject();
               policyRow = new Row("IDMFConditionalAccessPolicies");
               policyRow.set("PRIORITY", ConditionalAccessPolicy.getNextAvailablePriority());
            }

            policyRow.set("POLICY_NAME", policyDetails.optString("POLICY_NAME", (String)policyRow.get("POLICY_NAME")));
            policyRow.set("IS_ENABLED", policyDetails.optBoolean("IS_ENABLED", true));
            policyRow.set("DESCRIPTION", policyDetails.optString("DESCRIPTION", (String)policyRow.get("DESCRIPTION")));
            if (policyDetails.has(ConditionalAccessPolicy.UI_CONSTANTS.FACTORS.toString())) {
               if (policyId != null) {
                  DataAccess.delete(new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFactors", "POLICY_ID"), policyId, 0));
               }

               List<String> enabledFactors = CAPFactors.createFactors(
                  policyRow.get("POLICY_ID"), dataObject, policyDetails.getJSONObject(ConditionalAccessPolicy.UI_CONSTANTS.FACTORS.toString())
               );
               if (enabledFactors.contains(String.valueOf(CAPConfigAPI.getFactorID("GEO"))) && !CAPConfigAPI.testConnection()) {
                  throw new IDMException(IDMErrorCode.GEO_SERVER_ERROR);
               }

               String infixExpression = policyDetails.optString("INFIX_NOTATION", (String)policyRow.get("INFIX_NOTATION"));
               LexicalAnalyzer analyzer = LexicalAnalyzer.getLexer(infixExpression, enabledFactors);
               BooleanExpressionParser parser = new BooleanExpressionParser(analyzer);
               parser.build();
               policyRow.set("INFIX_NOTATION", parser.infix(" "));
               policyRow.set("POSTFIX_NOTATION", parser.postfix(","));
            }

            if (policyDetails.has(ConditionalAccessPolicy.UI_CONSTANTS.FEATURES.toString())) {
               if (policyId != null) {
                  DataAccess.delete(new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "POLICY_ID"), policyId, 0));
               }

               policyDetails.getJSONObject(ConditionalAccessPolicy.UI_CONSTANTS.FEATURES.toString())
                  .remove(ConditionalAccessPolicy.UI_CONSTANTS.IS_ASSIGNED.toString());
               CAPFeatureUtil.storeFeatures(
                  policyRow.get("POLICY_ID"), dataObject, policyDetails.getJSONObject(ConditionalAccessPolicy.UI_CONSTANTS.FEATURES.toString())
               );
            }

            if (policyDetails.has(ConditionalAccessPolicy.UI_CONSTANTS.ASSIGNMENTS.toString())) {
               CAPAssignments.storeAssignments(
                  policyRow.get("POLICY_ID"), dataObject, policyDetails.getJSONObject(ConditionalAccessPolicy.UI_CONSTANTS.ASSIGNMENTS.toString())
               );
            }

            setPolicyModificationDetails(policyRow, policyId == null);
            if (policyId != null) {
               dataObject.updateRow(policyRow);
               DataAccess.update(dataObject);
            } else {
               dataObject.addRow(policyRow);
               DataAccess.add(dataObject);
            }

            transactionManager.commit();
            IDMAPIFactory.getInstance().getCAPDataProvider().setExtendedColumnsData(policyRow.get("POLICY_ID"), policyId == null);
            return (Integer)policyRow.get("POLICY_ID");
         }
      } catch (Exception var9) {
         transactionManager.rollback();
         throw var9;
      }
   }

   public static void reOrderPolicies(JSONObject policyIdVsPriority) throws Exception {
      logger.log(Level.INFO, "Request to prioritize Conditioinal Access Policies");
      DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("IDMFConditionalAccessPolicies", (Criteria)null);
      if (!dataObject.isEmpty()) {
         int totalCount = policyIdVsPriority.length();
         Iterator policiesIterator = dataObject.getRows("IDMFConditionalAccessPolicies");

         while (policiesIterator.hasNext()) {
            Row policy = (Row)policiesIterator.next();
            String policyId = policy.get("POLICY_ID").toString();
            policy.set("PRIORITY", policyIdVsPriority.has(policyId) ? policyIdVsPriority.optInt(policyId) : ++totalCount);
            dataObject.updateRow(policy);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      }
   }

   private static void setPolicyModificationDetails(Row policyRow, boolean isCreate) throws Exception {
      if (isCreate) {
         policyRow.set("CREATED_TIME", System.currentTimeMillis());
      }

      policyRow.set("MODIFIED_TIME", System.currentTimeMillis());
   }

   public static Vector<Properties> getUsageStatistics() {
      Vector<Properties> conditionalAccessConfigData = new Vector<>();

      try {
         JSONArray caPolicies = getAllPoliciesGeneralDetails(null);

         for (int i = 0; i < caPolicies.length(); i++) {
            JSONObject policyConfigData = caPolicies.getJSONObject(i);
            int policyId = policyConfigData.getInt("POLICY_ID");
            Properties caPolicyDetails = new Properties();
            caPolicyDetails.put("CA_RULE_NAME", policyConfigData.getString("POLICY_NAME"));
            CAPFactors factors = new CAPFactors(policyId);
            factors.setUsageStatisticsData(caPolicyDetails);
            CAPFeatureUtil.setUsageStatisticsData(policyId, caPolicyDetails);
            conditionalAccessConfigData.add(caPolicyDetails);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception : ", (Throwable)var7);
      }

      return conditionalAccessConfigData;
   }

   public static boolean showReorderInUI() {
      try {
         return (int)DBUtilHandler.getTotalCount(getPoliciesSelectQuery(null)) > 1;
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception while checking policy count.", (Throwable)var1);
         return false;
      }
   }
}
