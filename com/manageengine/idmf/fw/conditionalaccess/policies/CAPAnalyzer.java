package com.manageengine.idmf.fw.conditionalaccess.policies;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.conditionalaccess.policies.assignments.CAPAssignments;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureAnalyzer;
import com.manageengine.idmf.fw.conditionalaccess.policies.features.CAPFeatureUtil;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class CAPAnalyzer {
   private static Logger logger = Logger.getLogger(CAPAnalyzer.class.getName());
   private int featureId;
   private String featureName;
   private LinkedHashMap<Integer, List<ConditionalAccessPolicy>> mappedCAPolicies;

   private CAPAnalyzer(int featureId, String featureName) {
      this.featureId = featureId;
      this.featureName = featureName;
      this.mappedCAPolicies = new LinkedHashMap<>();
      CAPDataProviderInterface dataProvider = IDMAPIFactory.getInstance().getCAPDataProvider();
      boolean isCAPLicensed = dataProvider.isFeatureLicensed(this.featureId);
      if (!isCAPLicensed) {
         logger.log(Level.INFO, "CA for the feature is not licensed");
      } else if (!CAPUtil.isLoopBackAddress()) {
         this.constructMappedPolicies();
      } else {
         logger.log(Level.INFO, "LOOP_BACK_ADDRESS - Skipping policy detection.");
      }
   }

   public CAPAnalyzer(int featureId) {
      this(featureId, CAPFeatureUtil.getFeatureName(featureId));
   }

   public CAPAnalyzer(String featureName) {
      this(CAPFeatureUtil.getFeatureId(featureName), featureName);
   }

   private ConditionalAccessPolicy getMatchedPolicy() {
      if (!this.mappedCAPolicies.isEmpty()) {
         JSONArray assignmentTypes = CAPAssignments.getAvailableAssignmentTypes();

         for (int i = 0; i < assignmentTypes.length(); i++) {
            JSONObject assignmentDetail = assignmentTypes.getJSONObject(i);
            int assignmentTypePriority = assignmentDetail.getInt("PRIORITY");
            if (this.mappedCAPolicies.containsKey(assignmentTypePriority)) {
               List<ConditionalAccessPolicy> accessPolicies = this.mappedCAPolicies.get(assignmentTypePriority);

               for (int j = 0; j < accessPolicies.size(); j++) {
                  ConditionalAccessPolicy accessPolicy = accessPolicies.get(j);
                  if (accessPolicy.isMatches()) {
                     logger.log(Level.INFO, "Current context info matches with the rule {0}", accessPolicy.getPolicyName());
                     return accessPolicy;
                  }
               }
            }
         }

         if (this.mappedCAPolicies.containsKey(-1)) {
            List<ConditionalAccessPolicy> accessPolicies = this.mappedCAPolicies.get(-1);

            for (int jx = 0; jx < accessPolicies.size(); jx++) {
               ConditionalAccessPolicy accessPolicy = accessPolicies.get(jx);
               if (accessPolicy.isMatches()) {
                  return accessPolicy;
               }
            }
         }
      }

      throw new IDMException(IDMErrorCode.NO_CAP_MATCH);
   }

   private void constructMappedPolicies() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("IDMFConditionalAccessPolicies", "IS_ENABLED"), Boolean.TRUE, 0);
         criteria = criteria.and(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "FEATURE_ID"), this.featureId, 0);
         criteria = criteria.and(Column.getColumn("IDMFConditionalAccessPoliciesVsFeatures", "IS_ENABLED"), true, 0);
         DataObject dataObject = CommonUtil.getPersistenceLite()
            .get(Arrays.asList("IDMFConditionalAccessPolicies", "IDMFConditionalAccessPoliciesVsFeatures"), criteria);
         dataObject.sortRows("IDMFConditionalAccessPolicies", new SortColumn[]{new SortColumn("IDMFConditionalAccessPolicies", "PRIORITY", Boolean.TRUE)});
         if (!dataObject.isEmpty()) {
            Iterator policiesIterator = dataObject.getRows("IDMFConditionalAccessPolicies");

            while (policiesIterator.hasNext()) {
               ConditionalAccessPolicy accessPolicy = new ConditionalAccessPolicy((Row)policiesIterator.next());
               CAPFeatureAnalyzer featureHandler = CAPFeatureUtil.getFeatureHandler(accessPolicy.getPolicyId(), this.featureId);
               Integer assignmentTypePriority = featureHandler.getMatchedAssignmentPriority();
               if (assignmentTypePriority != null) {
                  if (!this.mappedCAPolicies.containsKey(assignmentTypePriority)) {
                     this.mappedCAPolicies.put(assignmentTypePriority, new ArrayList<>());
                  }

                  this.mappedCAPolicies.get(assignmentTypePriority).add(accessPolicy);
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var7);
      }
   }

   public ConditionalAccessSpecifier getAccessToken() {
      try {
         logger.log(Level.INFO, CAPUtil.getParsedRequest().toString());
         return new ConditionalAccessSpecifier(this.featureId, this.featureName, this.getMatchedPolicy());
      } catch (IDMException var2) {
         logger.log(Level.INFO, var2.getMessage());
         return null;
      }
   }

   public boolean checkPermission() {
      ConditionalAccessSpecifier accessToken = this.getAccessToken();
      return accessToken == null || accessToken.checkPermission();
   }
}
