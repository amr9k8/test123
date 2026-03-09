package com.zoho.waf.agent.protection.policy;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFProtectionPolicyStore {
   private static final Logger LOGGER = Logger.getLogger(WAFProtectionPolicyStore.class.getName());
   private Map<WAFProtectionPolicy.PROTECTION_POLICY_TYPE, List<WAFProtectionPolicy>> protectionPolicyMap;

   public void add(Collection<DataFormat> protectionPolicyDataCollection) throws WAFAgentException {
      if (WAFCommonUtil.isValid(protectionPolicyDataCollection)) {
         for (DataFormat protectionPolicyData : protectionPolicyDataCollection) {
            try {
               this.add(WAFProtectionPolicy.getInstance(protectionPolicyData));
            } catch (RuleException var5) {
               LOGGER.log(
                  Level.SEVERE,
                  "Protection Policy {0} with id {1} initialization failed while loading from cache or on full fetch, due to exception : {2}, logging the exception and ingnoring the policy",
                  new Object[]{protectionPolicyData.getString("NAME"), String.valueOf(protectionPolicyData.get("POLICY_AUTO_ID")), var5.getMessage()}
               );
            }
         }
      }
   }

   public void add(WAFProtectionPolicy protectionPolicy) throws WAFAgentException {
      if (this.protectionPolicyMap == null) {
         this.protectionPolicyMap = new HashMap<>();
      }

      List<WAFProtectionPolicy> protectionPolicies = this.protectionPolicyMap.get(protectionPolicy.getProtectionPolicyType());
      if (protectionPolicies == null) {
         protectionPolicies = new ArrayList<>();
         this.protectionPolicyMap.put(protectionPolicy.getProtectionPolicyType(), protectionPolicies);
      } else if (protectionPolicies.stream().anyMatch(existingProtectionPolicy -> {
         return existingProtectionPolicy.getPolicyAutoId() == protectionPolicy.getPolicyAutoId();
      })) {
         LOGGER.log(Level.SEVERE, "Cannot add policy as already exist. Policy Auto ID: {0}", protectionPolicy.getPolicyAutoId());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PROTECTION_POLICY_ADD_FAILED);
      }

      protectionPolicies.add(protectionPolicy);
   }

   public List<WAFProtectionPolicy> getPolicies(WAFProtectionPolicy.PROTECTION_POLICY_TYPE protectionType) {
      return this.protectionPolicyMap == null ? null : this.protectionPolicyMap.get(protectionType);
   }

   public List<WAFProtectionPolicy> getPolicies(WAFProtectionPolicy.PROTECTION_POLICY_TYPE protectionType, long apiID) {
      List<WAFProtectionPolicy> protectionPolicies = this.getPolicies(protectionType);
      if (protectionPolicies == null) {
         return null;
      } else {
         List<WAFProtectionPolicy> apiPolicies = new ArrayList<>(0);
         String apiIdentifier = String.valueOf(apiID);

         for (WAFProtectionPolicy protectionPolicy : protectionPolicies) {
            if (protectionPolicy.getAPIIncludeList() != null && protectionPolicy.getAPIIncludeList().contains(apiIdentifier)) {
               apiPolicies.add(protectionPolicy);
            } else if (protectionPolicy.getAPIExcludeList() != null && !protectionPolicy.getAPIExcludeList().contains(apiIdentifier)) {
               apiPolicies.add(protectionPolicy);
            }
         }

         return apiPolicies;
      }
   }

   public Collection<DataFormat> getData(FormatFactory formatter) {
      Collection<DataFormat> protectionPoliciesData = new ArrayList<>();
      if (this.protectionPolicyMap != null) {
         for (List<WAFProtectionPolicy> protectionPolicies : this.protectionPolicyMap.values()) {
            for (WAFProtectionPolicy protectionPolicy : protectionPolicies) {
               protectionPoliciesData.add(protectionPolicy.getData(formatter));
            }
         }
      }

      return protectionPoliciesData;
   }
}
