package com.zoho.waf.internal;

import com.zoho.waf.agent.AppProtection;
import com.zoho.waf.agent.WAFAgent;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.WAFConfiguration;
import com.zoho.waf.agent.WAFLocalConfigurationManager;
import com.zoho.waf.agent.WAFPortal;
import com.zoho.waf.agent.WAFRegex;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.auth.WAFRoleFeatureOperation;
import com.zoho.waf.api.http.WAFAppHttpAPICookie;
import com.zoho.waf.api.http.WAFAppHttpAPIParam;
import com.zoho.waf.api.http.WAFAppHttpAPIRequestHeader;
import com.zoho.waf.api.protection.HttpAPIProtectionRule;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.core.template.Template;
import com.zoho.waf.util.StringOrPatternKeyMap;
import java.util.Map;

class SecurityXMLLocalConfigurationManager extends WAFLocalConfigurationManager {
   public SecurityXMLLocalConfigurationManager(WAFAgentProxy agentProxy) throws WAFAgentException {
      super(agentProxy);
   }

   @Override
   protected boolean preInitialize() throws WAFAgentException {
      return true;
   }

   @Override
   protected WAFPortal getPortal() throws WAFAgentException {
      return this.agentProxy.getWAFPortal();
   }

   @Override
   public WAFApp getApp() throws WAFAgentException {
      return this.agentProxy.getWAFApp();
   }

   @Override
   protected WAFAgent getAgent() throws WAFAgentException {
      return this.agentProxy.getWAFAgent();
   }

   @Override
   protected Map<String, WAFConfiguration> getAppConfigurations() throws WAFAgentException {
      return null;
   }

   @Override
   protected Map<String, WAFRegex> getAppRegex() throws WAFAgentException {
      return null;
   }

   @Override
   protected StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> getDefaultReqHeaders() throws WAFAgentException {
      return null;
   }

   @Override
   protected StringOrPatternKeyMap<String, WAFAppHttpAPIParam> getDefaultParams() throws WAFAgentException {
      return null;
   }

   @Override
   protected StringOrPatternKeyMap<String, WAFAppHttpAPICookie> getDefaultCookies() throws WAFAgentException {
      return null;
   }

   @Override
   protected Map<String, HttpAPIProtectionRule> getAPIProtectionRules() throws WAFAgentException {
      return null;
   }

   @Override
   protected AppProtection getDefaultAppProtection() throws WAFAgentException {
      return null;
   }

   @Override
   protected Map<String, WAFRoleFeatureOperation> getRoleFeatureOperations() throws WAFAgentException {
      return null;
   }

   @Override
   protected Map<String, Template> getAppTemplates() throws WAFAgentException {
      return null;
   }

   @Override
   protected WAFProtectionPolicy getDefaultProtectionPolicy() throws WAFAgentException {
      return null;
   }

   @Override
   protected WAFAppAPIConfiguration getAppAPIConfiguration() throws WAFAgentException {
      return null;
   }
}
