package com.manageengine.ads.fw.common.compliance.common;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class ComplianceUtil {
   private static final Logger LOGGER = Logger.getLogger(ComplianceUtil.class.getName());
   private static HashMap<Long, Boolean> predefinedPolicyMap = new HashMap<>();

   public static ArrayList<Long> getRequiredProducts(DataObject reportGroupDataObject, DataObject rulesDataObject) throws BaseStatusCode {
      return new ArrayList<>(getRunningProductIdsWithCriteriaName(reportGroupDataObject, rulesDataObject).keySet());
   }

   public static HashMap<Long, HashSet<String>> getRunningProductIdsWithCriteriaName(DataObject reportGroupDataObject, DataObject rulesDataObject) throws BaseStatusCode {
      HashMap<Long, HashSet<String>> productMap = new HashMap<>();

      try {
         if (reportGroupDataObject != null) {
            Iterator<Row> rowIterator = reportGroupDataObject.getRows("ComplianceReportGroup");

            while (rowIterator.hasNext()) {
               Row productRow = rowIterator.next();
               Long productId = productRow.get("PRODUCT_ID") != null ? (Long)productRow.get("PRODUCT_ID") : CommonUtil.getProductId();
               String criteriaName = (String)productRow.get("CRITERIA_NAME");
               addCriteria(productMap, productId, criteriaName);
            }
         }

         if (rulesDataObject != null) {
            Iterator<Row> rowIterator = rulesDataObject.getRows("FwCompliancePolicyVsCriteria", rulesDataObject.getRow("CompliancePolicy"));

            while (rowIterator.hasNext()) {
               Row policyVsCriteriaRow = rowIterator.next();
               Row criteriaRow = rulesDataObject.getRow("FwSourceCriteria", policyVsCriteriaRow);
               Long productId = criteriaRow.get("PRODUCT_ID") != null ? (Long)criteriaRow.get("PRODUCT_ID") : CommonUtil.getProductId();
               String criteriaName = (String)criteriaRow.get("CRITERIA_NAME");
               addCriteria(productMap, productId, criteriaName);
            }
         }

         return productMap;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Failed to get product id - criteriaName map", (Throwable)var8);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   private static void addCriteria(HashMap<Long, HashSet<String>> productMap, Long productId, String criteriaName) {
      if (productMap.containsKey(productId)) {
         productMap.get(productId).add(criteriaName);
      } else {
         HashSet<String> criteriaNamesSet = new HashSet<>();
         criteriaNamesSet.add(criteriaName);
         productMap.put(productId, criteriaNamesSet);
      }
   }

   public static String getSearchString(String objectType, String searchString, String baseDN) {
      return objectType.equals("domain") ? searchString + baseDN + ")" : null;
   }

   public static boolean isPredefinedCompliance(Long policyId) throws DataAccessException {
      if (!predefinedPolicyMap.containsKey(policyId)) {
         predefinedPolicyMap.put(policyId, ComplianceDBUtil.isPredefinedCompliance(policyId));
      }

      return predefinedPolicyMap.get(policyId);
   }

   public static void changeRunAnalysisStatusOnStartUp() {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("FwComplianceRuleScheduleHistory");
         updateQuery.setUpdateColumn("STATUS", "COMPLETED");
         CommonUtil.getPersistence().update(updateQuery);
      } catch (DataAccessException var1) {
         LOGGER.log(Level.SEVERE, "Exception while changing the status compliance schedule history", (Throwable)var1);
      }
   }

   public static boolean isSecurityPosture(Long policyId) {
      return Boolean.parseBoolean(
         DBUtil.getColumnValue("CompliancePolicy", "IS_SECURITY_POSTURE", new Criteria(Column.getColumn("CompliancePolicy", "POLICY_ID"), policyId, 0))
            .toString()
      );
   }

   public static boolean isAnalysisSupported(Row compliancePolicyRow, JSONObject policyJson, Long userId, HttpServletRequest request) {
      boolean isAnalysisSupported = true;
      if (compliancePolicyRow != null) {
         isAnalysisSupported = (Boolean)compliancePolicyRow.get("IS_ANALYSIS_SUPPORTED");
      } else if (policyJson != null) {
         isAnalysisSupported = policyJson.optBoolean("IS_ANALYSIS_SUPPORTED");
      }

      return isAnalysisSupported
         && ComplianceHandler.isAnalyzerFeatureEnabled()
         && ComplianceHandler.isGapAnalysisAddOnEnabled()
         && ComplianceHandler.isOperationAuthorized(request, "VIEW_GAP_ANALYSIS", null, userId);
   }
}
