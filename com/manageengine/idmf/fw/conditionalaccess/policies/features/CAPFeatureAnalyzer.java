package com.manageengine.idmf.fw.conditionalaccess.policies.features;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.assignments.CAPAssignments;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class CAPFeatureAnalyzer {
   protected static Logger logger = Logger.getLogger(CAPFeatureAnalyzer.class.getName());
   protected Object policyId;
   protected int featureId;
   protected CAPAssignments assignments;

   public CAPFeatureAnalyzer(Object policyId, int featureId) {
      this.policyId = policyId;
      this.featureId = featureId;
      this.assignments = new CAPAssignments(featureId, policyId);
   }

   public Object storeFeatureDetails(DataObject dataObject, JSONObject details) throws Exception {
      JSONObject featureBehaviour = details.opt("FEATURE_BEHAVIOUR") != null ? details.optJSONObject("FEATURE_BEHAVIOUR") : new JSONObject();
      Row featureRow = new Row("IDMFConditionalAccessPoliciesVsFeatures");
      featureRow.set("POLICY_ID", this.policyId);
      featureRow.set("FEATURE_ID", this.featureId);
      featureRow.set("FEATURE_BEHAVIOUR", featureBehaviour.toString());
      featureRow.set("IS_ENABLED", details.optBoolean("IS_ENABLED"));
      dataObject.addRow(featureRow);
      return featureRow.get("UNIQUE_ID");
   }

   public boolean isAllowed() {
      return this.getFeatureBehaviour().optBoolean("IS_ALLOW");
   }

   public JSONObject getFeatureBehaviour() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "POLICY_ID"), this.policyId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "FEATURE_ID"), this.featureId, 0));
         Row row = DBUtil.getRowFromTable("IDMFConditionalAccessPoliciesVsFeatures", criteria);
         if (row != null) {
            return new JSONObject(row.get("FEATURE_BEHAVIOUR").toString());
         }
      } catch (Exception var3) {
         logger.log(Level.WARNING, "Exception", (Throwable)var3);
      }

      return new JSONObject();
   }

   protected JSONObject getFeatureBehaviour(Row policyVsFeatureRow) {
      try {
         if (policyVsFeatureRow != null) {
            return new JSONObject(policyVsFeatureRow.get("FEATURE_BEHAVIOUR").toString());
         }
      } catch (Exception var3) {
         logger.log(Level.WARNING, "Exception", (Throwable)var3);
      }

      return new JSONObject();
   }

   public Integer getMatchedAssignmentPriority() {
      return -1;
   }

   public JSONObject getConfigurationDetails() {
      return new JSONObject();
   }

   public Object getFeatureConfig() {
      return this.getFeatureBehaviour();
   }

   public void setUsageStatisticsData(Properties usageProp) {
      usageProp.put(CAPFeatureUtil.getFeatureName(this.featureId), true);
   }
}
