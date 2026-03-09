package com.zoho.security.policy;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SecurityPolicyCache {
   private Map<String, List<SecurityPolicyRule>> map = new HashMap<>();

   public List<SecurityPolicyRule> getPolicyRules(String featureName) {
      return this.map.get(featureName);
   }
}
