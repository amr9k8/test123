package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.instrumentation.WAFJavaInstrumentation;
import com.zoho.waf.agent.ip.WAFIPGroup;
import com.zoho.waf.agent.location.WAFLocation;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicyStore;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.auth.WAFRoleFeatureOperation;
import com.zoho.waf.api.http.WAFAppHttpAPICookie;
import com.zoho.waf.api.http.WAFAppHttpAPIParam;
import com.zoho.waf.api.http.WAFAppHttpAPIRequestHeader;
import com.zoho.waf.api.protection.HttpAPIProtectionRule;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.core.template.Template;
import com.zoho.waf.util.StringOrPatternKeyMap;
import com.zoho.waf.util.format.DataFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

class WAFLocalRemoteConfigurationManager extends WAFConfigurationManager {
   private static final Logger LOGGER = Logger.getLogger(WAFLocalRemoteConfigurationManager.class.getName());
   private final WAFLocalConfigurationManager localConfigurationManager;
   private final WAFRemoteConfigurationManager remoteConfigurationManager;
   private boolean isRemoteConfigManagerInitialized;

   WAFLocalRemoteConfigurationManager(
      WAFAgentProxy agentProxy, WAFLocalConfigurationManager localConfigurationManager, WAFRemoteConfigurationManager remoteConfigurationManager
   ) throws WAFAgentException {
      super(agentProxy);
      this.localConfigurationManager = localConfigurationManager;
      this.remoteConfigurationManager = remoteConfigurationManager;
   }

   public WAFRemoteConfigurationManager getRemoteConfigurationManager() {
      return this.remoteConfigurationManager;
   }

   boolean isRemoteConfigManagerInitialized() {
      return this.isRemoteConfigManagerInitialized;
   }

   @Override
   protected boolean preInitialize() throws WAFAgentException {
      try {
         this.isRemoteConfigManagerInitialized = this.remoteConfigurationManager.preInitialize();
      } catch (WAFAgentException var2) {
         LOGGER.log(Level.WARNING, "Remote configuration initialization failed. Exception: {0}", var2.getMessage());
      }

      return this.localConfigurationManager.preInitialize();
   }

   @Override
   protected void postInitialize() throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.postInitialize();
      }

      this.localConfigurationManager.postInitialize();
   }

   @Override
   public boolean reInitialize() throws WAFAgentException {
      return false;
   }

   @Override
   protected void initAppConfigurations(Map<String, WAFConfiguration> appConfigurations) throws WAFAgentException {
      super.initAppConfigurations(appConfigurations);
      if (this.isRemoteConfigManagerInitialized) {
         this.agentProxy.initAttackIndicatorList();
      }
   }

   @Override
   protected void initAppProtection(AppProtection appProtection) throws WAFAgentException {
      if (appProtection != null) {
         super.initAppProtection(appProtection);
      } else {
         this.initDefaultAppProtection();
      }
   }

   @Override
   protected AppProtection getDefaultAppProtection() throws WAFAgentException {
      return this.localConfigurationManager.getDefaultAppProtection();
   }

   @Override
   protected WAFPortal getPortal() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized && this.remoteConfigurationManager.getPortal() != null
         ? this.remoteConfigurationManager.getPortal()
         : this.localConfigurationManager.getPortal();
   }

   @Override
   protected WAFApp getApp() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized && this.remoteConfigurationManager.getApp() != null
         ? this.remoteConfigurationManager.getApp()
         : this.localConfigurationManager.getApp();
   }

   @Override
   protected WAFAgent getAgent() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized && this.remoteConfigurationManager.getAgent() != null
         ? this.remoteConfigurationManager.getAgent()
         : this.localConfigurationManager.getAgent();
   }

   @Override
   protected Map<String, WAFConfiguration> getAppConfigurations() throws WAFAgentException {
      Map<String, WAFConfiguration> appConfigurations = null;
      if (this.localConfigurationManager.getAppConfigurations() != null) {
         appConfigurations = new HashMap<>(this.localConfigurationManager.getAppConfigurations());
      }

      if (this.isRemoteConfigManagerInitialized && this.remoteConfigurationManager.getAppConfigurations() != null) {
         if (appConfigurations == null) {
            appConfigurations = new HashMap<>();
         }

         appConfigurations.putAll(this.remoteConfigurationManager.getAppConfigurations());
      }

      return appConfigurations;
   }

   @Override
   protected Map<String, WAFConfiguration> getPortalConfigurations() throws WAFAgentException {
      Map<String, WAFConfiguration> portalConfigurations = null;
      if (this.localConfigurationManager.getPortalConfigurations() != null) {
         portalConfigurations = new HashMap<>(this.localConfigurationManager.getPortalConfigurations());
      }

      if (this.isRemoteConfigManagerInitialized && this.remoteConfigurationManager.getPortalConfigurations() != null) {
         if (portalConfigurations == null) {
            portalConfigurations = new HashMap<>();
         }

         portalConfigurations.putAll(this.remoteConfigurationManager.getPortalConfigurations());
      }

      return portalConfigurations;
   }

   @Override
   protected Map<String, WAFRegex> getAppRegex() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized ? this.remoteConfigurationManager.getAppRegex() : this.localConfigurationManager.getAppRegex();
   }

   @Override
   protected StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> getDefaultReqHeaders() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized
         ? this.remoteConfigurationManager.getDefaultReqHeaders()
         : this.localConfigurationManager.getDefaultReqHeaders();
   }

   @Override
   protected StringOrPatternKeyMap<String, WAFAppHttpAPIParam> getDefaultParams() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized ? this.remoteConfigurationManager.getDefaultParams() : this.localConfigurationManager.getDefaultParams();
   }

   @Override
   protected StringOrPatternKeyMap<String, WAFAppHttpAPICookie> getDefaultCookies() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized ? this.remoteConfigurationManager.getDefaultCookies() : this.localConfigurationManager.getDefaultCookies();
   }

   @Override
   protected WAFProtectionPolicyStore getAppProtectionPolicy() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized
         ? this.remoteConfigurationManager.getAppProtectionPolicy()
         : this.localConfigurationManager.getAppProtectionPolicy();
   }

   @Override
   protected WAFProtectionPolicyStore getAPIProtectionPolicy() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized
         ? this.remoteConfigurationManager.getAPIProtectionPolicy()
         : this.localConfigurationManager.getAPIProtectionPolicy();
   }

   @Override
   protected Map<String, HttpAPIProtectionRule> getDefaultAPIProtections() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized
         ? this.remoteConfigurationManager.getDefaultAPIProtections()
         : this.localConfigurationManager.getDefaultAPIProtections();
   }

   @Override
   protected Map<String, HttpAPIProtectionRule> getAPIProtectionRules() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized
         ? this.remoteConfigurationManager.getAPIProtectionRules()
         : this.localConfigurationManager.getAPIProtectionRules();
   }

   @Override
   protected AppProtection getAppProtection() throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         AppProtection appProtection = this.remoteConfigurationManager.getAppProtection();
         if (appProtection != null) {
            return appProtection;
         }
      }

      return this.localConfigurationManager.getAppProtection();
   }

   @Override
   protected Map<String, WAFRoleFeatureOperation> getRoleFeatureOperations() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized
         ? this.remoteConfigurationManager.getRoleFeatureOperations()
         : this.localConfigurationManager.getRoleFeatureOperations();
   }

   @Override
   protected Map<String, Template> getAppTemplates() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized ? this.remoteConfigurationManager.getAppTemplates() : this.localConfigurationManager.getAppTemplates();
   }

   @Override
   protected WAFProtectionPolicy getDefaultProtectionPolicy() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized
         ? this.remoteConfigurationManager.getDefaultProtectionPolicy()
         : this.localConfigurationManager.getDefaultProtectionPolicy();
   }

   @Override
   protected WAFAppAPIConfiguration getAppAPIConfiguration() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized
         ? this.remoteConfigurationManager.getAppAPIConfiguration()
         : this.localConfigurationManager.getAppAPIConfiguration();
   }

   @Override
   public void addAppConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.addAppConfiguration(configuration);
      }

      this.app.setConfiguration(this.getAppConfigurations());
   }

   @Override
   public void updateAppConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.updateAppConfiguration(configuration);
      }

      this.app.setConfiguration(this.getAppConfigurations());
   }

   @Override
   public void removeAppConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.removeAppConfiguration(configuration);
      }

      this.app.setConfiguration(this.getAppConfigurations());
   }

   @Override
   public void addPortalConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.addPortalConfiguration(configuration);
      }

      this.portal.setConfiguration(this.getPortalConfigurations());
   }

   @Override
   public void updatePortalConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.updatePortalConfiguration(configuration);
      }

      this.portal.setConfiguration(this.getPortalConfigurations());
   }

   @Override
   public void removePortalConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.removePortalConfiguration(configuration);
      }

      this.portal.setConfiguration(this.getPortalConfigurations());
   }

   @Override
   protected Collection<WAFProtectionPolicy> getPolicies() throws WAFAgentException {
      Collection<WAFProtectionPolicy> policies = null;
      if (this.localConfigurationManager.getPolicies() != null) {
         policies = new ArrayList<>(this.localConfigurationManager.getPolicies());
      }

      if (this.isRemoteConfigManagerInitialized && this.remoteConfigurationManager.getPolicies() != null) {
         if (policies == null) {
            policies = new ArrayList<>();
         }

         policies.addAll(this.remoteConfigurationManager.getPolicies());
      }

      return policies;
   }

   @Override
   protected Collection<WAFJavaInstrumentation> getInstrumentationConfigs() throws WAFAgentException {
      return this.isRemoteConfigManagerInitialized ? this.remoteConfigurationManager.getInstrumentationConfigs() : null;
   }

   @Override
   public void addPolicy(WAFProtectionPolicy policy) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.addPolicy(policy);
      }

      this.app.setPolicies(this.getPolicies());
   }

   @Override
   public void updatePolicy(WAFProtectionPolicy policy) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.updatePolicy(policy);
      }

      this.app.setPolicies(this.getPolicies());
   }

   @Override
   public void removePolicy(WAFProtectionPolicy policy) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.removePolicy(policy);
      }

      this.app.setPolicies(this.getPolicies());
   }

   @Override
   public void addPolicyRule(DataFormat ruleData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.addPolicyRule(ruleData);
      }

      this.app.setPolicies(this.getPolicies());
   }

   @Override
   public void updatePolicyRule(DataFormat ruleData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.updatePolicyRule(ruleData);
      }

      this.app.setPolicies(this.getPolicies());
   }

   @Override
   public void removePolicyRule(DataFormat ruleData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.removePolicyRule(ruleData);
      }

      this.app.setPolicies(this.getPolicies());
   }

   @Override
   public void addProtectionPolicy(DataFormat policyData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.portal = this.portal;
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.addProtectionPolicy(policyData);
         this.remoteConfigurationManager.app = null;
         this.remoteConfigurationManager.portal = null;
      }
   }

   @Override
   public void updateProtectionPolicy(DataFormat policyData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.portal = this.portal;
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.updateProtectionPolicy(policyData);
         this.remoteConfigurationManager.app = null;
         this.remoteConfigurationManager.portal = null;
      }
   }

   @Override
   public void removeProtectionPolicy(DataFormat policyData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.portal = this.portal;
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.removeProtectionPolicy(policyData);
         this.remoteConfigurationManager.app = null;
         this.remoteConfigurationManager.portal = null;
      }
   }

   @Override
   public void addProtectionPolicyRule(DataFormat ruleData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.portal = this.portal;
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.addProtectionPolicyRule(ruleData);
         this.remoteConfigurationManager.app = null;
         this.remoteConfigurationManager.portal = null;
      }
   }

   @Override
   public void updateProtectionPolicyRule(DataFormat ruleData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.portal = this.portal;
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.updateProtectionPolicyRule(ruleData);
         this.remoteConfigurationManager.app = null;
         this.remoteConfigurationManager.portal = null;
      }
   }

   @Override
   public void removeProtectionPolicyRule(DataFormat ruleData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.portal = this.portal;
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.removeProtectionPolicyRule(ruleData);
         this.remoteConfigurationManager.app = null;
         this.remoteConfigurationManager.portal = null;
      }
   }

   @Override
   public void addAppApiProtection(DataFormat apiProtectionRuleData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.addAppApiProtection(apiProtectionRuleData);
         this.remoteConfigurationManager.app = null;
      }
   }

   @Override
   public void updateAppApiProtection(DataFormat apiProtectionRuleData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.updateAppApiProtection(apiProtectionRuleData);
         this.remoteConfigurationManager.app = null;
      }
   }

   @Override
   public void removeAppApiProtection(DataFormat apiProtectionRuleData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.removeAppApiProtection(apiProtectionRuleData);
         this.remoteConfigurationManager.app = null;
      }
   }

   @Override
   public void updateAppProtection(DataFormat data) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.updateAppProtection(data);
         this.remoteConfigurationManager.app = null;
      }
   }

   @Override
   public void addAppAPI(WAFAppAPI api) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.addAppAPI(api);
         this.remoteConfigurationManager.app = null;
      }
   }

   @Override
   public void updateAppAPI(WAFAppAPI api) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.updateAppAPI(api);
         this.remoteConfigurationManager.app = null;
      }
   }

   @Override
   public void removeAppAPI(WAFAppAPI api) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.app = this.app;
         this.remoteConfigurationManager.removeAppAPI(api);
         this.remoteConfigurationManager.app = null;
      }
   }

   @Override
   public void addPortalIPGroup(DataFormat data) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.addPortalIPGroup(data);
      }

      Map<Long, WAFIPGroup> portalIPGroup = this.getPortalIPGroup();
      this.portal.setPortalIPGroupMap(portalIPGroup);
      this.updateAllPortalIPGroupReference(portalIPGroup);
   }

   @Override
   public void updatePortalIPGroup(DataFormat data) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.updatePortalIPGroup(data);
      }

      Map<Long, WAFIPGroup> portalIPGroup = this.getPortalIPGroup();
      this.portal.setPortalIPGroupMap(portalIPGroup);
      this.updateAllPortalIPGroupReference(portalIPGroup);
   }

   @Override
   public void removePortalIPGroup(DataFormat data) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.removePortalIPGroup(data);
      }

      Map<Long, WAFIPGroup> portalIPGroup = this.getPortalIPGroup();
      this.portal.setPortalIPGroupMap(portalIPGroup);
      this.updateAllPortalIPGroupReference(portalIPGroup);
   }

   @Override
   public void addPortalIPConfig(DataFormat ipConfigData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.addPortalIPConfig(ipConfigData);
      }

      Map<Long, WAFIPGroup> portalIPGroup = this.getPortalIPGroup();
      this.portal.setPortalIPGroupMap(portalIPGroup);
      this.updateAllPortalIPGroupReference(portalIPGroup);
   }

   @Override
   public void removePortalIPConfig(DataFormat ipConfigData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.removePortalIPConfig(ipConfigData);
      }

      Map<Long, WAFIPGroup> portalIPGroup = this.getPortalIPGroup();
      this.portal.setPortalIPGroupMap(portalIPGroup);
      this.updateAllPortalIPGroupReference(portalIPGroup);
   }

   private void updateAllPortalIPGroupReference(Map<Long, WAFIPGroup> portalIPGroup) throws WAFAgentException {
   }

   @Override
   protected Map<Long, WAFIPGroup> getPortalIPGroup() throws WAFAgentException {
      Map<Long, WAFIPGroup> portalIPGroup = null;
      if (this.isRemoteConfigManagerInitialized) {
         portalIPGroup = this.remoteConfigurationManager.getPortalIPGroup();
      }

      if (portalIPGroup == null) {
         portalIPGroup = this.localConfigurationManager.getPortalIPGroup();
      }

      return portalIPGroup;
   }

   @Override
   public void addAppUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.addAppUserThreatActor(userThreatActorData);
      }

      this.app.setAppUserThreatActorMap(this.getAppUserThreatActor());
   }

   @Override
   public void updateAppUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.updateAppUserThreatActor(userThreatActorData);
      }

      this.app.setAppUserThreatActorMap(this.getAppUserThreatActor());
   }

   @Override
   public void removeAppUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.removeAppUserThreatActor(userThreatActorData);
      }

      this.app.setAppUserThreatActorMap(this.getAppUserThreatActor());
   }

   @Override
   protected WAFUserThreatActorMap getAppUserThreatActor() throws WAFAgentException {
      WAFUserThreatActorMap userThreatActorMap = null;
      if (this.isRemoteConfigManagerInitialized) {
         userThreatActorMap = this.remoteConfigurationManager.getAppUserThreatActor();
      }

      if (userThreatActorMap == null) {
         userThreatActorMap = this.localConfigurationManager.getAppUserThreatActor();
      }

      return userThreatActorMap;
   }

   @Override
   public void addPortalUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.addPortalUserThreatActor(userThreatActorData);
      }

      this.portal.setPortalUserThreatActorMap(this.getPortalUserThreatActor());
   }

   @Override
   public void updatePortalUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.updatePortalUserThreatActor(userThreatActorData);
      }

      this.portal.setPortalUserThreatActorMap(this.getPortalUserThreatActor());
   }

   @Override
   public void removePortalUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.removePortalUserThreatActor(userThreatActorData);
      }

      this.portal.setPortalUserThreatActorMap(this.getPortalUserThreatActor());
   }

   @Override
   protected WAFUserThreatActorMap getPortalUserThreatActor() throws WAFAgentException {
      WAFUserThreatActorMap userThreatActorMap = null;
      if (this.isRemoteConfigManagerInitialized) {
         userThreatActorMap = this.remoteConfigurationManager.getPortalUserThreatActor();
      }

      if (userThreatActorMap == null) {
         userThreatActorMap = this.localConfigurationManager.getPortalUserThreatActor();
      }

      return userThreatActorMap;
   }

   @Override
   public void addPortalLocation(DataFormat userThreatActorData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.addPortalLocation(userThreatActorData);
      }

      this.portal.setPortalLocation(this.getPortalLocation());
   }

   @Override
   public void updatePortalLocation(DataFormat userThreatActorData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.updatePortalLocation(userThreatActorData);
      }

      this.portal.setPortalLocation(this.getPortalLocation());
   }

   @Override
   public void removePortalLocation(DataFormat userThreatActorData) throws WAFAgentException {
      if (this.isRemoteConfigManagerInitialized) {
         this.remoteConfigurationManager.removePortalLocation(userThreatActorData);
      }

      this.portal.setPortalLocation(this.getPortalLocation());
   }

   @Override
   protected Map<String, WAFLocation> getPortalLocation() throws WAFAgentException {
      Map<String, WAFLocation> locationMap = null;
      if (this.isRemoteConfigManagerInitialized) {
         locationMap = this.remoteConfigurationManager.getPortalLocation();
      }

      if (locationMap == null) {
         locationMap = this.localConfigurationManager.getPortalLocation();
      }

      return locationMap;
   }
}
