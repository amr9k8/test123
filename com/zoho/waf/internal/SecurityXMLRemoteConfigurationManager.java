package com.zoho.waf.internal;

import com.zoho.waf.agent.WAFRemoteConfigurationManager;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.http.WAFAppHttpAPIConfiguration;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.util.format.DataFormat;

class SecurityXMLRemoteConfigurationManager extends WAFRemoteConfigurationManager {
   private SecurityFilterProperties securityFilterProperties;

   public SecurityXMLRemoteConfigurationManager(SecurityFilterProperties securityFilterProperties, WAFLocalCacheStore localCacheStore) throws WAFAgentException {
      super(securityFilterProperties, localCacheStore);
      this.securityFilterProperties = securityFilterProperties;
   }

   @Override
   public void addAppAPI(WAFAppAPI api) throws WAFAgentException {
      super.addAppAPI(api);
      if (this.securityFilterProperties.getAgentV0() != null) {
         this.securityFilterProperties.getAgentV0().setAppAPI((WAFAppHttpAPI)api);
      }
   }

   @Override
   public void updateAppAPI(WAFAppAPI api) throws WAFAgentException {
      super.updateAppAPI(api);
      if (this.securityFilterProperties.getAgentV0() != null) {
         this.securityFilterProperties.getAgentV0().setAppAPI((WAFAppHttpAPI)api);
      }
   }

   @Override
   public void removeAppAPI(WAFAppAPI api) throws WAFAgentException {
      super.removeAppAPI(api);
      if (this.securityFilterProperties.getAgentV0() != null) {
         this.securityFilterProperties.getAgentV0().removeAppAPI((WAFAppHttpAPI)api);
      }
   }

   @Override
   public void updateAppApiProtection(DataFormat apiProtectionRuleData) throws WAFAgentException {
      super.updateAppApiProtection(apiProtectionRuleData);
      this.reinitHttpAPIConfiguration();
   }

   @Override
   public void removeAppApiProtection(DataFormat apiProtectionRuleData) throws WAFAgentException {
      super.removeAppApiProtection(apiProtectionRuleData);
      this.reinitHttpAPIConfiguration();
   }

   private void reinitHttpAPIConfiguration() throws WAFAgentException {
      if (this.securityFilterProperties.getAgentV0() != null) {
         WAFAppAPIConfiguration appAPIConfiguration = this.getWAFApp().getAppAPIConfiguration();
         if (appAPIConfiguration != null) {
            WAFAppHttpAPIConfiguration httpAPIConfiguration = (WAFAppHttpAPIConfiguration)appAPIConfiguration.getInstance(
               this.agentProxy, APIDefinition.PROTOCOL.HTTP
            );
            if (httpAPIConfiguration != null && !httpAPIConfiguration.getAPIs().isEmpty()) {
               this.securityFilterProperties.getAgentV0().reInitHttpAPIConfiguration(httpAPIConfiguration);
            }
         }
      }
   }
}
