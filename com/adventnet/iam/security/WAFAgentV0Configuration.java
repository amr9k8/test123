package com.adventnet.iam.security;

import com.zoho.waf.agent.AgentAuthenticator;
import com.zoho.waf.agent.IntraDCSystemAuthenticator;
import com.zoho.waf.agent.WAFAgentConfiguration;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.constant.AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFAgentV0Configuration implements WAFAgentConfiguration {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentV0Configuration.class.getName());
   private SecurityFilterProperties securityFilterProperties;
   private String wafServerHost;
   private AgentAuthenticator agentAuthenticator;

   public WAFAgentV0Configuration(SecurityFilterProperties securityFilterProperties) throws WAFAgentException {
      this.securityFilterProperties = securityFilterProperties;
      if (SecurityFilterProperties.isUsingIAMImpl() && securityFilterProperties.isAppSenseEnabled()) {
         if (SecurityFilterProperties.isROOTContext()) {
            this.wafServerHost = SecurityFilterProperties.getZohoSecurityServerHost();
            this.agentAuthenticator = new IntraDCSystemAuthenticator(SecurityFilterProperties.getServiceName(), SecurityFilterProperties.getPrivateKey());
         } else {
            LOGGER.log(Level.WARNING, "AppSense not enabled for the context  :: {0}", SecurityFilterProperties.getContextName());
         }
      }
   }

   public String getAgentConfigCache() {
      return super.getAgentConfigCache();
   }

   public String getAppName() {
      return SecurityFilterProperties.getServiceName();
   }

   public String getPortalID() {
      return this.securityFilterProperties.getZohoSecurityPortalId();
   }

   public String getWAFServerHost() {
      return this.wafServerHost;
   }

   public WAF_CONFIG_SOURCE_VALUE getWAFConfigSource() {
      return WAF_CONFIG_SOURCE_VALUE.LOCAL;
   }

   public AgentAuthenticator getAgentAuthenticator() {
      return this.agentAuthenticator;
   }
}
