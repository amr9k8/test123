package com.zoho.waf.api.auth;

import java.util.Map;

public class WAFRoleFeatureOperation {
   private String name;
   private Map<String, WAFFeatureOperation> featureOperation;

   public WAFRoleFeatureOperation(String roleName, Map<String, WAFFeatureOperation> featureOperation) {
      this.name = roleName;
      this.featureOperation = featureOperation;
   }

   public boolean containsFeature(String featureName) {
      return this.featureOperation != null && this.featureOperation.containsKey(featureName);
   }

   public boolean containsFeatureOperation(String featureName, String operationName) {
      return this.containsFeature(featureName) ? this.featureOperation.get(featureName).containsOperation(operationName) : false;
   }
}
