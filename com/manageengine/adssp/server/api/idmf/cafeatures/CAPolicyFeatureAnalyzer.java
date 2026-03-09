package com.manageengine.adssp.server.api.idmf.cafeatures;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureAnalyzer;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPolicyFeatureAnalyzer extends CAPFeatureAnalyzer {
   public static final String SSP_CA_VS_POLICY_TABLE = "SSPCAMappedPolicies";
   public static final String UNIQUE_ID = "UNIQUE_ID";
   public static final String POLICY_ID = "POLICY_ID";

   public CAPolicyFeatureAnalyzer(Object policyId, int featureId) {
      super(policyId, featureId);
   }

   public JSONObject getConfigurationDetails() {
      JSONObject configDetails = new JSONObject();

      try {
         configDetails.put("POLICIES", this.getAllPolicies());
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return configDetails;
   }

   public Object storeFeatureDetails(DataObject dataObject, JSONObject featureDetails) throws Exception {
      Object uniqueId = super.storeFeatureDetails(dataObject, new JSONObject().put("IS_ENABLED", featureDetails.opt("IS_ENABLED")));
      JSONObject details = featureDetails.optJSONObject("FEATURE_BEHAVIOUR");
      JSONArray associatedPolicies = details.optJSONArray("ASSOCIATED_POLICIES");
      if (associatedPolicies != null) {
         ArrayList domainPolicyIds = PolicyHandler.getAllDomainPolicyIds();

         for (int i = 0; i < associatedPolicies.length(); i++) {
            if (!domainPolicyIds.contains(associatedPolicies.optLong(i))) {
               throw new IDMException(IDMErrorCode.INVALID_POLICY);
            }

            Row mappingRow = new Row("SSPCAMappedPolicies");
            mappingRow.set("UNIQUE_ID", uniqueId);
            mappingRow.set("POLICY_ID", associatedPolicies.optLong(i));
            dataObject.addRow(mappingRow);
         }
      }

      return uniqueId;
   }

   public JSONObject getFeatureBehaviour() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "POLICY_ID"), this.policyId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "FEATURE_ID"), this.featureId, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "IS_ENABLED"), true, 0));
         Row row = DBUtil.getRowFromTable("IDMFConditionalAccessPoliciesVsFeatures", criteria);
         if (row != null) {
            return this.getFeatureBehaviour(row);
         }
      } catch (Exception var3) {
         logger.log(Level.WARNING, "Exception", (Throwable)var3);
      }

      return new JSONObject();
   }

   public JSONObject getFeatureBehaviour(Row policyVsFeatureRow) {
      JSONObject featureDetails = super.getFeatureBehaviour(policyVsFeatureRow);
      JSONArray associatedPolicies = new JSONArray();
      JSONArray policyNames = new JSONArray();
      int uniqueId = (Integer)policyVsFeatureRow.get("UNIQUE_ID");

      try {
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred != null ? AuthUtil.getUserCredential().getLoginId() : null;
         Criteria criteria = null;
         if (loggedOnLoginId != null && !ADSSPRoleHandler.isADSSPUser(loggedOnLoginId)) {
            String domainName = DomainHandler.getDomainName(loggedOnLoginId);
            criteria = new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0, false);
         }

         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         selectQuery.addJoin(new Join("PolicyConfiguration", "SSPCAMappedPolicies", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2));
         Criteria policyCrit = new Criteria(Column.getColumn("SSPCAMappedPolicies", "UNIQUE_ID"), uniqueId, 0);
         if (criteria != null) {
            policyCrit = policyCrit.and(criteria);
         }

         selectQuery.setCriteria(policyCrit);
         selectQuery.addSelectColumn(Column.getColumn("SSPCAMappedPolicies", "POLICY_ID"));
         selectQuery.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();

         try (Connection connection = relationalAPI.getConnection()) {
            DataSet dataSet = relationalAPI.executeQuery(selectQuery, connection);
            Throwable var15 = null;

            try {
               while (dataSet.next()) {
                  associatedPolicies.put(dataSet.getAsLong("POLICY_ID"));
                  policyNames.put(dataSet.getAsString("POLICY_NAME"));
               }
            } catch (Throwable var53) {
               var15 = var53;
               throw var53;
            } finally {
               if (dataSet != null) {
                  if (var15 != null) {
                     try {
                        dataSet.close();
                     } catch (Throwable var52) {
                        var15.addSuppressed(var52);
                     }
                  } else {
                     dataSet.close();
                  }
               }
            }
         } finally {
            featureDetails.put("ASSOCIATED_POLICIES", associatedPolicies);
            featureDetails.put("FEATURE_DISPLAY_VALUE", policyNames);
         }
      } catch (Exception var58) {
         var58.printStackTrace();
      }

      return featureDetails;
   }

   public JSONArray getAllPolicies() {
      return this.getAllPolicies(null);
   }

   public JSONArray getAllPolicies(Criteria criteria) {
      JSONArray availablePolicies = new JSONArray();

      try {
         JSONArray policies = PolicyHandler.getAllPolicies(criteria);

         for (int i = 0; i < policies.length(); i++) {
            JSONObject policy = policies.getJSONObject(i);
            JSONObject policyDetail = new JSONObject();
            policyDetail.put("POLICY_NAME", policy.optString("POLICY_NAME", null));
            policyDetail.put("POLICY_ID", policy.getInt("POLICY_ID"));
            availablePolicies.put(policyDetail);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return availablePolicies;
   }

   public Object getFeatureConfig() {
      return this.getFeatureBehaviour().optJSONArray("ASSOCIATED_POLICIES");
   }

   public void setUsageStatisticsData(Properties usageProp) {
      int policiesCount = 0;
      JSONArray policies = (JSONArray)this.getFeatureConfig();
      if (policies != null) {
         policiesCount = policies.length();
      }

      usageProp.put("ASSOCIATED_POLICIES", policiesCount);
   }

   public Integer getMatchedAssignmentPriority() {
      return this.assignments.getMatchedAssignmentPriority();
   }
}
