package com.manageengine.idmf.fw.conditionalaccess.policies;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.conditionalaccess.policies.assignments.CAPAssignments;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureAnalyzer;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureUtil;
import org.json.JSONObject;

public class ConditionalAccessPolicy {
   private int policyId;
   private String policyName;
   private int priority;
   private String infixNotaion;
   private String postFixNotaion;
   private CAPFactors factors;

   public ConditionalAccessPolicy(Row policyRow) {
      this.policyId = (Integer)policyRow.get("POLICY_ID");
      this.policyName = (String)policyRow.get("POLICY_NAME");
      this.priority = (Integer)policyRow.get("PRIORITY");
      this.infixNotaion = (String)policyRow.get("INFIX_NOTATION");
      this.postFixNotaion = (String)policyRow.get("POSTFIX_NOTATION");
      this.factors = new CAPFactors(this.policyId);
   }

   public ConditionalAccessPolicy(String infixNotaion, String postFixNotaion, CAPFactors capFactors) {
      this.infixNotaion = infixNotaion;
      this.postFixNotaion = postFixNotaion;
      this.factors = capFactors;
   }

   public ConditionalAccessPolicy(int policyId) throws DataAccessException {
      this((Row)DBUtil.getRowFromTable("IDMFConditionalAccessPolicies", "POLICY_ID", policyId));
   }

   public static JSONObject getPolicyDetails(Row policyRow, boolean getExtendedColumnsData, DataObject extendedColumnsDataObject) {
      JSONObject policyDetails = null;

      try {
         policyDetails = com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(policyRow);
         int policyId = (Integer)policyRow.get("POLICY_ID");
         if (policyId > 0L) {
            policyDetails.put(ConditionalAccessPolicy.UI_CONSTANTS.FACTORS.toString(), CAPFactors.getFactorsDetailForPolicy(policyId));
            policyDetails.put(ConditionalAccessPolicy.UI_CONSTANTS.ASSIGNMENTS.toString(), CAPAssignments.getAssignmentDetails(policyId));
            policyDetails.put(ConditionalAccessPolicy.UI_CONSTANTS.FEATURES.toString(), CAPFeatureUtil.getFeatureDetails(policyId));
            if (getExtendedColumnsData && extendedColumnsDataObject != null) {
               CAPDataProviderInterface dataProvider = IDMAPIFactory.getInstance().getCAPDataProvider();
               policyDetails.put("EXTENDED_COLUMNS_DATA", dataProvider.getExtendedColumnsData(policyId, extendedColumnsDataObject, policyDetails));
            }
         }

         return policyDetails;
      } catch (Exception var6) {
         return null;
      }
   }

   public boolean isMatches() {
      return this.factors.isMatches(this.postFixNotaion);
   }

   public CAPFeatureAnalyzer getFeatureHandler(int featureId) throws DataAccessException {
      return CAPFeatureUtil.getFeatureHandler(this.policyId, featureId);
   }

   public int getPolicyId() {
      return this.policyId;
   }

   public static int getNextAvailablePriority() throws DataAccessException {
      SelectQuery policyQuery = new SelectQueryImpl(Table.getTable("IDMFConditionalAccessPolicies"));
      policyQuery.addSelectColumn(Column.getColumn("IDMFConditionalAccessPolicies", "POLICY_ID"));
      policyQuery.addSelectColumn(Column.getColumn("IDMFConditionalAccessPolicies", "PRIORITY"));
      policyQuery.addSortColumn(new SortColumn(Column.getColumn("IDMFConditionalAccessPolicies", "PRIORITY"), false));
      DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(policyQuery);
      return dataObject.isEmpty() ? 1 : (Integer)dataObject.getFirstValue("IDMFConditionalAccessPolicies", "PRIORITY") + 1;
   }

   public String getPolicyName() {
      return this.policyName;
   }

   public static enum UI_CONSTANTS {
      FACTORS,
      ASSIGNMENTS,
      FEATURES,
      IS_ASSIGNED;
   }
}
