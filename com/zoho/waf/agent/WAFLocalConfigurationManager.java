package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.store.WAFLocalConfigStore;

public class WAFLocalConfigurationManager extends WAFConfigurationManager {
   protected WAFLocalConfigurationManager(WAFAgentProxy agentProxy) throws WAFAgentException {
      super(agentProxy, new WAFLocalConfigStore(agentProxy));
   }

   @Override
   public boolean reInitialize() throws WAFAgentException {
      return false;
   }

   @Override
   protected void initAppProtection(AppProtection appProtection) throws WAFAgentException {
      if (appProtection != null) {
         super.initAppProtection(appProtection);
      } else {
         this.initDefaultAppProtection();
      }
   }
}
