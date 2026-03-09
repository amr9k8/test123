package com.zoho.waf.agent.protection.policy;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.ProtectionPolicyException;
import com.zoho.waf.agent.http.HttpAccessTracker;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import java.util.List;

public class WAFPortalAppProtectionPolicyValidator {
   private final WAFAgentProxy agentProxy;
   private HttpAccessTracker tracker;

   public WAFPortalAppProtectionPolicyValidator(WAFAgentProxy agentProxy, HttpAccessTracker tracker) {
      this.agentProxy = agentProxy;
      this.tracker = tracker;
   }

   public void validate(TypeDefinition definition) throws ProtectionPolicyException {
      if (definition instanceof HttpAPIDefinition) {
         HttpAPIDefinition apiDefinition = (HttpAPIDefinition)definition;
         List<WAFProtectionPolicy> portalProtectionPolicies = this.agentProxy
            .getWAFPortal()
            .getProtectionPolicy(WAFProtectionPolicy.PROTECTION_POLICY_TYPE.REMOTE_IP);
         this.validateProtectionPolicies(portalProtectionPolicies, apiDefinition);
         List<WAFProtectionPolicy> appProtectionPolicies = this.agentProxy
            .getWAFApp()
            .getAppProtectionPolicy(WAFProtectionPolicy.PROTECTION_POLICY_TYPE.REMOTE_IP);
         this.validateProtectionPolicies(appProtectionPolicies, apiDefinition);
      }
   }

   private void validateProtectionPolicies(List<WAFProtectionPolicy> protectionPolicies, HttpAPIDefinition apiDefinition) throws ProtectionPolicyException {
      if (protectionPolicies != null) {
         for (WAFProtectionPolicy protectionPolicy : protectionPolicies) {
            if (protectionPolicy.isEnabled() && !protectionPolicy.isExpired()) {
               WAFProtectionPolicyValidator validator = WAFProtectionPolicyValidator.getInstance(this.agentProxy, protectionPolicy, this.tracker, apiDefinition);
               validator.validate();
            }
         }
      }
   }
}
