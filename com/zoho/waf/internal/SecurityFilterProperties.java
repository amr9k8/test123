package com.zoho.waf.internal;

import com.zoho.waf.agent.WAFAgentConfiguration;
import com.zoho.waf.agent.WAFAgentMilestone;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFLocalConfigurationManager;
import com.zoho.waf.agent.WAFRemoteConfigurationManager;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.core.event.transfer.WAFOrgEventTransferAPI;
import com.zoho.waf.core.event.transfer.WAFOrgEventTransferAPIRegistry;
import java.util.Arrays;
import java.util.List;

public class SecurityFilterProperties extends WAFAgentProxy {
   private WAFAgentV0 agentV0;

   public SecurityFilterProperties(WAFAgentConfiguration agentConfig) throws WAFAgentException {
      super(agentConfig);
   }

   void setAgentV0(WAFAgentV0 agentV0) {
      this.agentV0 = agentV0;
   }

   public WAFAgentV0 getAgentV0() {
      return this.agentV0;
   }

   @Override
   public WAFAgentMilestone initWAFAgentMilestone() {
      return new ZohoFWMilestone();
   }

   @Override
   protected WAFLocalConfigurationManager newLocalConfigurationManager() throws WAFAgentException {
      return new SecurityXMLLocalConfigurationManager(this);
   }

   @Override
   protected WAFRemoteConfigurationManager newRemoteConfigurationManager(WAFLocalCacheStore localCacheStore) throws WAFAgentException {
      return new SecurityXMLRemoteConfigurationManager(this, localCacheStore);
   }

   @Override
   public boolean isEnabledAPISecurity() {
      return false;
   }

   @Override
   protected List<WAFOrgEventTransferAPI> getDefaultEventQueueTransferAPIs() throws WAFAgentException {
      return Arrays.asList(WAFOrgEventTransferAPIRegistry.getOrgEventTransferAPI("ZohoLogs"));
   }
}
