package com.zoho.waf.agent.protection.policy;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.ProtectionPolicyException;
import com.zoho.waf.agent.http.HttpAccessTracker;
import com.zoho.waf.api.type.HttpAPIDefinition;

public abstract class WAFProtectionPolicyValidator {
   protected WAFAgentProxy agentProxy;
   protected HttpAccessTracker tracker;
   protected HttpAPIDefinition apiRequest;

   public WAFProtectionPolicyValidator(WAFAgentProxy agentProxy, HttpAccessTracker tracker, HttpAPIDefinition apiDefinition) {
      this.agentProxy = agentProxy;
      this.tracker = tracker;
      this.apiRequest = apiDefinition;
   }

   public HttpAPIDefinition getAPIRequest() {
      return this.apiRequest;
   }

   public abstract void validate() throws ProtectionPolicyException;

   public static WAFProtectionPolicyValidator getInstance(
      WAFAgentProxy agentProxy, WAFProtectionPolicy protectionPolicy, HttpAccessTracker tracker, HttpAPIDefinition apiDefinition
   ) {
      WAFProtectionPolicy.PROTECTION_POLICY_TYPE type = protectionPolicy.getProtectionPolicyType();
      switch (type) {
         case REMOTE_IP:
            return new WAFRemoteIPProtectionPolicyValidator(agentProxy, (WAFRemoteIPProtectionPolicy)protectionPolicy, tracker, apiDefinition);
         default:
            return null;
      }
   }
}
