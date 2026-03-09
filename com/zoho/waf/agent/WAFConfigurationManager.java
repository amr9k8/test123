package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.instrumentation.WAFJavaInstrumentation;
import com.zoho.waf.agent.ip.WAFIPGroup;
import com.zoho.waf.agent.location.WAFCountryLocation;
import com.zoho.waf.agent.location.WAFLocation;
import com.zoho.waf.agent.location.WAFWorkLocation;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicyStore;
import com.zoho.waf.agent.store.WAFConfigStore;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.auth.WAFFeatureOperation;
import com.zoho.waf.api.auth.WAFRoleFeatureOperation;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.http.WAFAppHttpAPICookie;
import com.zoho.waf.api.http.WAFAppHttpAPIParam;
import com.zoho.waf.api.http.WAFAppHttpAPIRequestHeader;
import com.zoho.waf.api.protection.GeoFenceProtectionRule;
import com.zoho.waf.api.protection.HSTSAPIProtectionRule;
import com.zoho.waf.api.protection.HttpAPIProtectionRule;
import com.zoho.waf.api.protection.HttpMethodProtectionRule;
import com.zoho.waf.api.protection.MatrixParamAPIProtectionRule;
import com.zoho.waf.api.protection.RemoteIPProtectionRule;
import com.zoho.waf.api.protection.attack.HttpAPIAttackProtection;
import com.zoho.waf.api.protection.attack.pathtraversal.PathTraversalProtection;
import com.zoho.waf.core.rule.PolicyException;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.core.template.Template;
import com.zoho.waf.core.template.error.TemplateException;
import com.zoho.waf.util.StringOrPatternKeyMap;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.error.GeneralErrorCode;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormatIterator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class WAFConfigurationManager {
   private static final Logger LOGGER = Logger.getLogger(WAFConfigurationManager.class.getName());
   protected final WAFAgentProxy agentProxy;
   protected WAFConfigStore configStore;
   protected WAFPortal portal;
   protected WAFApp app;
   protected WAFAgent agent;

   protected WAFConfigurationManager(WAFAgentProxy agentProxy) {
      this(agentProxy, null);
   }

   protected WAFConfigurationManager(WAFAgentProxy agentProxy, WAFConfigStore configStore) {
      this.agentProxy = agentProxy;
      this.configStore = configStore;
   }

   public final void initialize() throws WAFAgentException {
      if (!this.preInitialize()) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED);
      } else {
         this.initializeImpl();
         this.postInitialize();
      }
   }

   protected boolean preInitialize() throws WAFAgentException {
      if (this.configStore == null) {
         LOGGER.log(Level.SEVERE, "Config store not configured");
         return false;
      } else {
         return true;
      }
   }

   protected void initializeImpl() throws WAFAgentException {
      this.portal = this.getPortal();
      this.app = this.getApp();
      this.app.setWAFPortal(this.portal);
      this.agentProxy.setWAFApp(this.app);
      this.agentProxy.setWAFPortal(this.portal);
      this.initApp();
      this.agent = this.getAgent();
   }

   protected void postInitialize() throws WAFAgentException {
   }

   public abstract boolean reInitialize() throws WAFAgentException;

   protected WAFPortal getPortal() throws WAFAgentException {
      DataFormat portalData = this.configStore.getPortal();
      return portalData != null ? new WAFPortal(portalData) : this.agentProxy.getWAFPortal();
   }

   protected WAFApp getApp() throws WAFAgentException {
      DataFormat appData = this.configStore.getApp();
      return appData != null ? new WAFApp(appData) : this.agentProxy.getWAFApp();
   }

   protected WAFAgent getAgent() throws WAFAgentException {
      DataFormat agentData = this.configStore.getAgent();
      return agentData != null ? new WAFAgent(agentData) : this.agentProxy.getWAFAgent();
   }

   protected void initApp() throws WAFAgentException {
      this.initAppConfigurations(this.getAppConfigurations());
      this.app.setAppRegex(this.getAppRegex());
      this.app.setDefaultRequestHeaders(this.getDefaultReqHeaders());
      this.app.setDefaultParams(this.getDefaultParams());
      this.app.setDefaultCookies(this.getDefaultCookies());
      this.app.setAppProtectionPolicy(this.getAppProtectionPolicy());
      this.app.setAPIProtectionPolicy(this.getAPIProtectionPolicy());
      this.app.setDefaultAPIProtectionRules(this.getDefaultAPIProtections());
      this.app.setAPIProtectionRule(this.getAPIProtectionRules());
      this.initAppProtection(this.getAppProtection());
      this.app.setRoleFeatureOperations(this.getRoleFeatureOperations());
      this.app.setTemplates(this.getAppTemplates());
      this.initDefaultProtectionPolicy();
      this.initAppPolicies(this.getPolicies());
      this.initAppAPI(this.getAppAPIConfiguration());
      this.app.setInstrumentationConfig(this.getInstrumentationConfigs());
      this.app.setAppUserThreatActorMap(this.getAppUserThreatActor());
   }

   protected void initAppConfigurations(Map<String, WAFConfiguration> appConfigurations) throws WAFAgentException {
      this.app.setConfiguration(appConfigurations);
      this.agentProxy.initConfigurationContext();
      this.agentProxy.loadAuthProviders();
   }

   protected void initAppProtection(AppProtection appProtection) throws WAFAgentException {
      this.app.setAppProtection(appProtection);
   }

   protected void initDefaultAppProtection() throws WAFAgentException {
      AppProtection defaultAppProtection = this.getDefaultAppProtection();
      if (defaultAppProtection != null) {
         LOGGER.log(Level.INFO, "Default app protection initialized");
         this.app.setAppProtection(defaultAppProtection);
      }
   }

   protected void initDefaultProtectionPolicy() throws WAFAgentException {
      if (this.agentProxy.isDefaultProtectionPolicyEnabled()) {
         WAFProtectionPolicy defaultProtectionPolicy = this.getDefaultProtectionPolicy();
         if (defaultProtectionPolicy != null) {
            LOGGER.log(Level.INFO, "Default protection policy initialized");
            this.app.setDefaultProtectionPolicy(defaultProtectionPolicy);
         }
      }
   }

   protected void initAppPolicies(Collection<WAFProtectionPolicy> policies) {
      if (policies != null && !policies.isEmpty()) {
         this.app.setPolicies(policies);
      }
   }

   protected void initAppAPI(WAFAppAPIConfiguration apiConfiguration) throws WAFAgentException {
      if (apiConfiguration != null) {
         this.app.setAppAPIConfiguration(apiConfiguration);
      } else if (this.agentProxy.isApiDiscoveryEnabled()) {
         this.app.setAppAPIConfiguration(new WAFAppAPIConfiguration(this.agentProxy));
      }
   }

   protected void initAgent(DataFormat agentData) throws WAFAgentException {
      this.agent = new WAFAgent(agentData);
   }

   public WAFPortal getWAFPortal() throws WAFAgentException {
      return this.portal;
   }

   public WAFApp getWAFApp() throws WAFAgentException {
      return this.app;
   }

   public WAFAgent getWAFAgent() throws WAFAgentException {
      return this.agent;
   }

   protected Map<String, WAFConfiguration> getAppConfigurations() throws WAFAgentException {
      Collection<DataFormat> appConfigurationDataCollection = this.configStore.getAppConfiguration();
      return WAFCommonUtil.isValid(appConfigurationDataCollection) ? this.toAppConfiguration(appConfigurationDataCollection) : null;
   }

   protected Map<String, WAFRegex> getAppRegex() throws WAFAgentException {
      Collection<DataFormat> appRegexDataCollection = this.configStore.getAppRegex();
      return WAFCommonUtil.isValid(appRegexDataCollection) ? this.toAppRegex(appRegexDataCollection) : null;
   }

   protected AppProtection getDefaultAppProtection() throws WAFAgentException {
      DataFormat appProtectionData = this.configStore.getDefaultAppProtection();
      return appProtectionData != null ? this.toAppProtection(appProtectionData) : null;
   }

   protected AppProtection getAppProtection() throws WAFAgentException {
      DataFormat appProtectionData = this.configStore.getAppProtection();
      return appProtectionData != null ? this.toAppProtection(appProtectionData) : null;
   }

   protected StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> getDefaultReqHeaders() throws WAFAgentException {
      Collection<DataFormat> defaultRequestHeadersDataCollection = this.configStore.getAppDefaultReqHeaders();
      return WAFCommonUtil.isValid(defaultRequestHeadersDataCollection) ? this.toAppDefaultReqHeaders(defaultRequestHeadersDataCollection) : null;
   }

   protected StringOrPatternKeyMap<String, WAFAppHttpAPIParam> getDefaultParams() throws WAFAgentException {
      Collection<DataFormat> defaultParamsDataCollection = this.configStore.getAppDefaultParams();
      return WAFCommonUtil.isValid(defaultParamsDataCollection) ? this.toAppDefaultParams(defaultParamsDataCollection) : null;
   }

   protected StringOrPatternKeyMap<String, WAFAppHttpAPICookie> getDefaultCookies() throws WAFAgentException {
      Collection<DataFormat> defaultCookieDataCollection = this.configStore.getAppDefaultCookie();
      return WAFCommonUtil.isValid(defaultCookieDataCollection) ? this.toAppDefaultCookies(defaultCookieDataCollection) : null;
   }

   protected Map<String, HttpAPIProtectionRule> getAPIProtectionRules() throws WAFAgentException {
      DataFormatIterator apiProtections = this.configStore.getAppAPIProtections();
      return apiProtections != null ? this.toAppAPIProtections(apiProtections) : null;
   }

   protected Map<String, HttpAPIProtectionRule> getDefaultAPIProtections() throws WAFAgentException {
      DataFormatIterator apiProtections = this.configStore.getDefaultAPIProtections();
      return apiProtections != null ? this.toAppAPIProtections(apiProtections) : null;
   }

   protected Map<String, WAFRoleFeatureOperation> getRoleFeatureOperations() throws WAFAgentException {
      DataFormatIterator appRoleFeatureOperationDataIterator = this.configStore.getAppRoleFeatureOperations();
      return appRoleFeatureOperationDataIterator != null ? this.toRoleFeatureOperations(appRoleFeatureOperationDataIterator) : null;
   }

   protected WAFAppAPIConfiguration getAppAPIConfiguration() throws WAFAgentException {
      Collection<DataFormat> appAPIDataCollection = this.configStore.getAppAPI();
      return WAFCommonUtil.isValid(appAPIDataCollection) ? this.toAppAPIConfiguration(appAPIDataCollection) : null;
   }

   protected Map<String, Template> getAppTemplates() throws WAFAgentException {
      Collection<DataFormat> templateDatas = this.configStore.getAppTemplates();
      return WAFCommonUtil.isValid(templateDatas) ? this.toTemplate(templateDatas) : null;
   }

   protected WAFProtectionPolicyStore getAppProtectionPolicy() throws WAFAgentException {
      DataFormatIterator protectionPolciesData = this.configStore.getAppProtectionPolicy();
      if (protectionPolciesData != null && protectionPolciesData.hasNext()) {
         WAFProtectionPolicyStore appProtectionPolicy = new WAFProtectionPolicyStore();

         while (protectionPolciesData.hasNext()) {
            DataFormat cachedProtectionPolicyData = protectionPolciesData.next();

            try {
               appProtectionPolicy.add(com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.getInstance(cachedProtectionPolicyData));
            } catch (RuleException var5) {
               LOGGER.log(
                  Level.SEVERE,
                  "APP Protection Policy {0} with id {1} initialization failed while loading from cache or on full fetch, due to exception : {2}, logging the exception and ingnoring the policy",
                  new Object[]{
                     cachedProtectionPolicyData.getString("NAME"), String.valueOf(cachedProtectionPolicyData.get("POLICY_AUTO_ID")), var5.getMessage()
                  }
               );
            }
         }

         return appProtectionPolicy;
      } else {
         return null;
      }
   }

   protected WAFProtectionPolicyStore getAPIProtectionPolicy() throws WAFAgentException {
      DataFormatIterator protectionPolciesData = this.configStore.getAPIProtectionPolicy();
      if (protectionPolciesData != null && protectionPolciesData.hasNext()) {
         WAFProtectionPolicyStore apiProtectionPolicy = new WAFProtectionPolicyStore();

         while (protectionPolciesData.hasNext()) {
            DataFormat cachedProtectionPolicyData = protectionPolciesData.next();

            try {
               apiProtectionPolicy.add(com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.getInstance(cachedProtectionPolicyData));
            } catch (RuleException var5) {
               LOGGER.log(
                  Level.SEVERE,
                  "API Protection Policy {0} with id {1} initialization failed while loading from cache or on full fetch, due to exception : {2}, logging the exception and ingnoring the policy",
                  new Object[]{
                     cachedProtectionPolicyData.getString("NAME"), String.valueOf(cachedProtectionPolicyData.get("POLICY_AUTO_ID")), var5.getMessage()
                  }
               );
            }
         }

         return apiProtectionPolicy;
      } else {
         return null;
      }
   }

   protected WAFProtectionPolicy getDefaultProtectionPolicy() throws WAFAgentException {
      DataFormat defaultProtectionPolicyData = this.configStore.getDefaultProtectionPolicy();
      if (defaultProtectionPolicyData != null) {
         try {
            RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();
            return new WAFProtectionPolicy(ruleEngineManager, defaultProtectionPolicyData);
         } catch (PolicyException | RuleException var3) {
            LOGGER.log(Level.SEVERE, "Default Protection Policy initialization failed. Exception: {0}", var3.getMessage());
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.POLICY_INITIALIZATION_FAILED, var3);
         }
      } else {
         return null;
      }
   }

   protected Collection<WAFProtectionPolicy> getPolicies() throws WAFAgentException {
      try {
         Collection<DataFormat> policyDatas = this.configStore.getPolicy();
         return policyDatas != null && !policyDatas.isEmpty() ? this.toPolicyDataFormatCollection(policyDatas) : null;
      } catch (PolicyException | RuleException var2) {
         LOGGER.log(Level.SEVERE, "Policy initialization failed. Exception: {0}", var2.getMessage());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.POLICY_INITIALIZATION_FAILED, var2);
      }
   }

   protected Collection<WAFJavaInstrumentation> getInstrumentationConfigs() throws WAFAgentException {
      return null;
   }

   protected WAFUserThreatActorMap getAppUserThreatActor() throws WAFAgentException {
      Collection<DataFormat> userThreatActorConfig = this.configStore.getAppUserThreatActor();
      if (userThreatActorConfig != null && !userThreatActorConfig.isEmpty()) {
         WAFUserThreatActorMap userThreatActorMap = new WAFUserThreatActorMap();
         userThreatActorMap.init(userThreatActorConfig);
         return userThreatActorMap;
      } else {
         return null;
      }
   }

   protected Map<Long, WAFIPGroup> getPortalIPGroup() throws WAFAgentException {
      Collection<DataFormat> ipGroup = this.configStore.getPortalIPGroup();
      if (ipGroup != null && !ipGroup.isEmpty()) {
         Map<Long, WAFIPGroup> ipGroupMap = new HashMap<>();

         for (DataFormat ipGroupData : ipGroup) {
            WAFIPGroup ipGroupObj = new WAFIPGroup(ipGroupData);
            ipGroupMap.put(ipGroupObj.getIPGroupID(), ipGroupObj);
         }

         return ipGroupMap;
      } else {
         return null;
      }
   }

   protected Map<String, WAFLocation> getPortalLocation() throws WAFAgentException {
      Collection<DataFormat> portalLocation = this.configStore.getPortalLocation();
      if (portalLocation != null && !portalLocation.isEmpty()) {
         Map<String, WAFLocation> poratlLocationMap = new HashMap<>();

         for (DataFormat portalLocationData : portalLocation) {
            WAFLocation location = null;
            int type = WAFCommonUtil.toInt(portalLocationData.get("TYPE"));
            WAFLocation.LOCATION_TYPE locationType = WAFLocation.LOCATION_TYPE.values()[type];
            switch (locationType) {
               case LOCATION:
                  location = new WAFLocation(portalLocationData);
                  break;
               case COUNTRY_LOCATION:
                  location = new WAFCountryLocation(portalLocationData);
                  break;
               case WORK_LOCATION:
                  location = new WAFWorkLocation(portalLocationData);
            }

            poratlLocationMap.put(location.getName(), location);
         }

         return poratlLocationMap;
      } else {
         return null;
      }
   }

   protected WAFUserThreatActorMap getPortalUserThreatActor() throws WAFAgentException {
      Collection<DataFormat> userThreatActorConfig = this.configStore.getPortalUserThreatActor();
      if (userThreatActorConfig != null && !userThreatActorConfig.isEmpty()) {
         WAFUserThreatActorMap userThreatActorMap = new WAFUserThreatActorMap();
         userThreatActorMap.init(userThreatActorConfig);
         return userThreatActorMap;
      } else {
         return null;
      }
   }

   protected Map<String, WAFConfiguration> getPortalConfigurations() throws WAFAgentException {
      Collection<DataFormat> portalConfigurationDataCollection = this.configStore.getPortalConfiguration();
      return WAFCommonUtil.isValid(portalConfigurationDataCollection) ? this.toAppConfiguration(portalConfigurationDataCollection) : null;
   }

   WAFAppAPIConfiguration toAppAPIConfiguration(Collection<DataFormat> appAPIConfigurationDatas) throws WAFAgentException {
      WAFAppAPIConfiguration appAPIConfiguration = new WAFAppAPIConfiguration(this.agentProxy);

      for (DataFormat appAPIConfigurationData : appAPIConfigurationDatas) {
         try {
            WAFAppAPI api = WAFAppAPI.getInstance(this.agentProxy.getWAFApp(), appAPIConfigurationData);
            this.addAppAPI(appAPIConfiguration, api);
         } catch (APIException | RuleException var6) {
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_INITIALIZATION_FAILED, var6);
         }
      }

      return appAPIConfiguration;
   }

   private void addAppAPI(WAFAppAPIConfiguration appAPIConfiguration, WAFAppAPI api) throws APIException {
      WAFAppAPIConfiguration apiConfiguration = appAPIConfiguration.getInstance(this.agentProxy, api.getProtocol());
      apiConfiguration.addAPI(api);
   }

   protected Map<String, WAFConfiguration> toAppConfiguration(Collection<DataFormat> appConfigurationDataCollection) {
      Map<String, WAFConfiguration> appConfiguration = new HashMap<>();

      for (DataFormat confRO : appConfigurationDataCollection) {
         WAFConfiguration config = new WAFConfiguration(confRO);
         appConfiguration.put(config.getName(), config);
      }

      return appConfiguration;
   }

   protected Map<String, WAFRegex> toAppRegex(Collection<DataFormat> appRegexDataCollection) {
      Map<String, WAFRegex> appRegex = new HashMap<>();

      for (DataFormat regexData : appRegexDataCollection) {
         WAFRegex regex = new WAFRegex(regexData);
         appRegex.put(regex.getName(), regex);
      }

      return appRegex;
   }

   protected AppProtection toAppProtection(DataFormat appProtectionData) {
      return new AppProtection(this.agentProxy.getWAFApp(), appProtectionData);
   }

   protected StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> toAppDefaultReqHeaders(Collection<DataFormat> defaultReqHeadersData) throws WAFAgentException {
      try {
         StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> defaultReqHeaders = new StringOrPatternKeyMap<>();

         for (DataFormat defaultReqHeaderData : defaultReqHeadersData) {
            WAFAppHttpAPIRequestHeader defaultReqHeader = new WAFAppHttpAPIRequestHeader(this.agentProxy.getWAFApp(), defaultReqHeaderData);
            defaultReqHeaders.put(defaultReqHeader.getName(), defaultReqHeader.getNamePattern(), defaultReqHeader);
         }

         return defaultReqHeaders;
      } catch (RuleException | APIException var6) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_INITIALIZATION_FAILED, var6);
      }
   }

   protected StringOrPatternKeyMap<String, WAFAppHttpAPIParam> toAppDefaultParams(Collection<DataFormat> defaultParamsData) throws WAFAgentException {
      try {
         StringOrPatternKeyMap<String, WAFAppHttpAPIParam> defaultParams = new StringOrPatternKeyMap<>();

         for (DataFormat defaultParamData : defaultParamsData) {
            WAFAppHttpAPIParam defaultParam = new WAFAppHttpAPIParam(this.agentProxy.getWAFApp(), defaultParamData);
            defaultParams.put(defaultParam.getName(), defaultParam.getNamePattern(), defaultParam);
         }

         return defaultParams;
      } catch (RuleException | APIException var6) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_INITIALIZATION_FAILED, var6);
      }
   }

   protected StringOrPatternKeyMap<String, WAFAppHttpAPICookie> toAppDefaultCookies(Collection<DataFormat> defaultCookiesDataCollection) throws WAFAgentException {
      try {
         StringOrPatternKeyMap<String, WAFAppHttpAPICookie> defaultCookies = new StringOrPatternKeyMap<>();

         for (DataFormat defaultCookieData : defaultCookiesDataCollection) {
            WAFAppHttpAPICookie defaultCookie = new WAFAppHttpAPICookie(this.agentProxy.getWAFApp(), defaultCookieData);
            defaultCookies.put(defaultCookie.getName(), defaultCookie.getNamePattern(), defaultCookie);
         }

         return defaultCookies;
      } catch (RuleException | APIException var6) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_INITIALIZATION_FAILED, var6);
      }
   }

   protected Map<String, HttpAPIProtectionRule> toAppAPIProtections(DataFormatIterator apiProtections) throws WAFAgentException {
      try {
         Map<String, HttpAPIProtectionRule> appApiProtectionRules = new HashMap<>();

         while (apiProtections.hasNext()) {
            DataFormat apiProtection = apiProtections.next();
            HttpAPIProtectionRule.API_PROTECTION_TYPE type = HttpAPIProtectionRule.API_PROTECTION_TYPE.valueOf(
               StringUtil.toUpperCase(apiProtection.getString("TYPE"))
            );

            try {
               HttpAPIProtectionRule apiProtectionRule = HttpAPIProtectionRule.getInstance(this.agentProxy.getWAFApp(), type, apiProtection);
               appApiProtectionRules.put(apiProtectionRule.getName(), apiProtectionRule);
            } catch (RuleException var6) {
               LOGGER.log(
                  Level.SEVERE,
                  "Http API Protection Rule initialize failed with exception. API Protection Data: " + apiProtection.getOriginal(),
                  (Throwable)var6
               );
            }
         }

         return appApiProtectionRules;
      } catch (APIException var7) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_INITIALIZATION_FAILED, var7);
      }
   }

   protected Map<String, Template> toTemplate(Collection<DataFormat> templateDatas) throws WAFAgentException {
      Map<String, Template> templates = new HashMap<>();

      for (DataFormat templateData : templateDatas) {
         try {
            Template template = Template.getInstance(this.agentProxy.getWAFApp(), templateData.getString("TYPE"), templateData);
            templates.put(template.getTemplateName(), template);
         } catch (TemplateException var6) {
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.TEMPLATE_INITIALIZATION_FAILED, var6);
         }
      }

      return templates;
   }

   protected Collection<WAFProtectionPolicy> toPolicyDataFormatCollection(Collection<DataFormat> policyDatas) throws RuleException, PolicyException {
      Collection<WAFProtectionPolicy> policies = new ArrayList<>();
      RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();

      for (DataFormat policyData : policyDatas) {
         WAFProtectionPolicy policy = new WAFProtectionPolicy(ruleEngineManager, policyData);
         policies.add(policy);
      }

      return policies;
   }

   protected Map<String, WAFRoleFeatureOperation> toRoleFeatureOperations(DataFormatIterator rolesIterator) {
      Map<String, WAFRoleFeatureOperation> roleFeatureOperations = new HashMap<>();

      while (rolesIterator.hasNext()) {
         DataFormat role = rolesIterator.next();
         String roleName = role.getString("NAME");
         Collection<DataFormat> features = role.getAllChildAsFormat("FEATURE");
         Map<String, WAFFeatureOperation> featureOperationMap = new HashMap<>();

         for (DataFormat feature : features) {
            String featureName = feature.getString("NAME");
            String operationName = feature.getString("OPERATION");
            WAFFeatureOperation featureOperation = new WAFFeatureOperation(featureName, operationName);
            featureOperationMap.put(featureName, featureOperation);
         }

         roleFeatureOperations.put(roleName, new WAFRoleFeatureOperation(roleName, featureOperationMap));
      }

      return roleFeatureOperations;
   }

   public void addAppConfiguration(WAFConfiguration configuration) throws WAFAgentException {
   }

   public void updateAppConfiguration(WAFConfiguration configuration) throws WAFAgentException {
   }

   public void removeAppConfiguration(WAFConfiguration configuration) throws WAFAgentException {
   }

   public void addPortalConfiguration(WAFConfiguration configuration) throws WAFAgentException {
   }

   public void updatePortalConfiguration(WAFConfiguration configuration) throws WAFAgentException {
   }

   public void removePortalConfiguration(WAFConfiguration configuration) throws WAFAgentException {
   }

   public void addAppRegex(WAFRegex appRegex) throws WAFAgentException {
      String name = appRegex.getName();
      Map<String, WAFRegex> appRegexes = this.getAppRegex();
      if (appRegexes == null) {
         appRegexes = new HashMap<>();
      } else if (appRegexes.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot add regex configuration as already exist. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_REGEX_ADD_FAILED);
      }

      appRegexes.put(name, appRegex);
      this.app.setAppRegex(appRegexes);
   }

   public void updateAppRegex(WAFRegex appRegex) throws WAFAgentException {
      String name = appRegex.getName();
      Map<String, WAFRegex> appRegexes = this.getAppRegex();
      if (appRegexes == null) {
         LOGGER.log(Level.SEVERE, "Cannot update app regex as app regexs are not available. regex Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_REGEX_UPDATE_FAILED);
      } else if (!appRegexes.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot update app regex, as could not find app regex to be update. regex Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_REGEX_UPDATE_FAILED);
      } else {
         appRegexes.put(name, appRegex);
         this.app.setAppRegex(appRegexes);
      }
   }

   public void removeAppRegex(WAFRegex appRegex) throws WAFAgentException {
      String name = appRegex.getName();
      Map<String, WAFRegex> appRegexes = this.getAppRegex();
      if (appRegexes == null) {
         LOGGER.log(Level.SEVERE, "Cannot remove app regex as app regexs are not available. regex Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_REGEX_UPDATE_FAILED);
      } else if (!appRegexes.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot remove app regex, as could not find app regex to be removed. regex Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_REGEX_UPDATE_FAILED);
      } else {
         appRegexes.put(name, null);
         this.app.setAppRegex(appRegexes);
      }
   }

   public void updateAppProtection(DataFormat data) throws WAFAgentException {
      AppProtection storedAppProtection = this.getAppProtection();
      if (storedAppProtection == null) {
         storedAppProtection = new AppProtection();
      }

      String type = data.getString("type");
      String name = data.getString("name");
      switch (type) {
         case "HSTS_PROTECTION":
            storedAppProtection.setHstsProtectionRule((HSTSAPIProtectionRule)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "MATRIX_PARAM_PROTECTION":
            storedAppProtection.setMatrixParamProtectionRule((MatrixParamAPIProtectionRule)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "METHOD_PROTECTION":
            storedAppProtection.setMethodProtectionRule((HttpMethodProtectionRule)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "REMOTE_IP_PROTECTION":
            storedAppProtection.setRemoteIpProtectionRule((RemoteIPProtectionRule)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "PATH_TRAVERSAL_PROTECTION":
            storedAppProtection.setPathTraversalProtection((PathTraversalProtection)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "SQL_INJECTION_PROTECTION":
            storedAppProtection.setSQLInjectionProtection((HttpAPIAttackProtection)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "SSRF_PROTECTION":
            storedAppProtection.setSSRFProtection((HttpAPIAttackProtection)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "XSS_PROTECTION":
            storedAppProtection.setXSSProtection((HttpAPIAttackProtection)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "OS_COMMAND_INJECTION_PROTECTION":
            storedAppProtection.setOSCommandInjectionProtection((HttpAPIAttackProtection)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "CODE_INJECTION_PROTECTION":
            storedAppProtection.setCodeInjectionProtection((HttpAPIAttackProtection)this.app.getAppOrDefaultAPIProtectionRule(name));
            break;
         case "GEO_FENCE_PROTECTION":
            storedAppProtection.setGeoFenceProtection((GeoFenceProtectionRule)this.app.getAppOrDefaultAPIProtectionRule(name));
      }

      this.app.setAppProtection(storedAppProtection);
   }

   public void addAppDefaultReqHeader(WAFAppHttpAPIRequestHeader appRequestHeader) throws WAFAgentException {
      StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> appDefaultReqHeaders = this.getDefaultReqHeaders();
      if (appDefaultReqHeaders == null) {
         appDefaultReqHeaders = new StringOrPatternKeyMap<>();
      }

      appDefaultReqHeaders.put(appRequestHeader.getName(), appRequestHeader.getNamePattern(), appRequestHeader);
      this.app.setDefaultRequestHeaders(appDefaultReqHeaders);
   }

   public void updateAppDefaultReqHeader(WAFAppHttpAPIRequestHeader appRequestHeader) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void removeAppDefaultReqHeader(WAFAppHttpAPIRequestHeader appRequestHeader) throws WAFAgentException {
      StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> appDefaultReqHeaders = this.getDefaultReqHeaders();
      WAFAppHttpAPIRequestHeader removedAppRequestHeader = appDefaultReqHeaders.remove(appRequestHeader.getName());
      if (removedAppRequestHeader == null) {
         LOGGER.log(
            Level.SEVERE,
            "Cannot remove app default request header, as could not find app default request header to be removed. App Default Request Header Name: {0}",
            appRequestHeader.getName()
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_DEFAULT_REQ_HEADER_REMOVE_FAILED);
      } else {
         this.app.setDefaultRequestHeaders(appDefaultReqHeaders);
      }
   }

   public void addAppDefaultParam(WAFAppHttpAPIParam appParam) throws WAFAgentException {
      StringOrPatternKeyMap<String, WAFAppHttpAPIParam> appDefaultParams = this.getDefaultParams();
      if (appDefaultParams == null) {
         appDefaultParams = new StringOrPatternKeyMap<>();
      }

      appDefaultParams.put(appParam.getName(), appParam.getNamePattern(), appParam);
      this.app.setDefaultParams(appDefaultParams);
   }

   public void updateAppDefaultParam(WAFAppHttpAPIParam appParam) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void removeAppDefaultParam(WAFAppHttpAPIParam appParam) throws WAFAgentException {
      StringOrPatternKeyMap<String, WAFAppHttpAPIParam> appDefaultParams = this.getDefaultParams();
      WAFAppHttpAPIParam removedAppParam = appDefaultParams.remove(appParam.getName());
      if (removedAppParam == null) {
         LOGGER.log(
            Level.SEVERE, "Cannot remove app default param, as could not find app default param to be removed. App Default Param Name: {0}", appParam.getName()
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_DEFAULT_PARAM_REMOVE_FAILED);
      } else {
         this.app.setDefaultParams(appDefaultParams);
      }
   }

   public void addAppDefaultCookie(WAFAppHttpAPICookie appCookie) throws WAFAgentException {
      StringOrPatternKeyMap<String, WAFAppHttpAPICookie> appDefaultCookies = this.getDefaultCookies();
      if (appDefaultCookies == null) {
         appDefaultCookies = new StringOrPatternKeyMap<>();
      }

      appDefaultCookies.put(appCookie.getName(), appCookie.getNamePattern(), appCookie);
      this.app.setDefaultCookies(appDefaultCookies);
   }

   public void updateAppDefaultCookie(WAFAppHttpAPICookie appCookie) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void removeAppDefaultCookie(WAFAppHttpAPICookie appCookie) throws WAFAgentException {
      StringOrPatternKeyMap<String, WAFAppHttpAPICookie> appDefaultCookies = this.getDefaultCookies();
      WAFAppHttpAPICookie removedAppCookie = appDefaultCookies.remove(appCookie.getName());
      if (removedAppCookie == null) {
         LOGGER.log(
            Level.SEVERE,
            "Cannot remove app default cookie, as could not find app default cookie to be removed. App Default Cookie Name: {0}",
            appCookie.getName()
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_DEFAULT_COOKIE_REMOVE_FAILED);
      } else {
         this.app.setDefaultCookies(appDefaultCookies);
      }
   }

   public void addAppApiProtection(DataFormat protectionRuleData) throws WAFAgentException {
      HttpAPIProtectionRule apiProtectionRule = null;

      try {
         apiProtectionRule = HttpAPIProtectionRule.getInstance(this.getWAFApp(), protectionRuleData);
      } catch (APIException | WAFAgentException | RuleException var5) {
         LOGGER.log(
            Level.SEVERE, "Cannot add app api protection : {0}, due to exception {1}", new Object[]{protectionRuleData.getString("NAME"), var5.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_PROTECTION_ADD_FAILED);
      }

      String name = apiProtectionRule.getName();
      Map<String, HttpAPIProtectionRule> apiProtectionRules = this.getAPIProtectionRules();
      if (apiProtectionRules == null) {
         apiProtectionRules = new HashMap<>();
      } else if (apiProtectionRules.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot add api protections as already exist. API Protection Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_PROTECTION_ADD_FAILED);
      }

      apiProtectionRules.put(name, apiProtectionRule);
      this.app.setAPIProtectionRule(apiProtectionRules);
   }

   public void updateAppApiProtection(DataFormat protectionRuleData) throws WAFAgentException {
      HttpAPIProtectionRule apiProtectionRule = null;

      try {
         apiProtectionRule = HttpAPIProtectionRule.getInstance(this.getWAFApp(), protectionRuleData);
      } catch (APIException | WAFAgentException | RuleException var5) {
         LOGGER.log(
            Level.SEVERE, "Cannot update app api protection : {0}, due to exception {1}", new Object[]{protectionRuleData.getString("NAME"), var5.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_PROTECTION_UPDATE_FAILED);
      }

      String name = apiProtectionRule.getName();
      Map<String, HttpAPIProtectionRule> apiProtectionRules = this.getAPIProtectionRules();
      if (apiProtectionRules == null) {
         apiProtectionRules = new HashMap<>();
      }

      apiProtectionRules.put(name, apiProtectionRule);
      this.app.setAPIProtectionRule(apiProtectionRules);
      this.app.setAppAPIConfiguration(this.getAppAPIConfiguration());
      this.app.setAppProtection(this.getAppProtection());
   }

   public void removeAppApiProtection(DataFormat protectionRuleData) throws WAFAgentException {
      String name = protectionRuleData.getString("NAME");
      Map<String, HttpAPIProtectionRule> apiProtectionRules = this.getAPIProtectionRules();
      if (apiProtectionRules == null) {
         LOGGER.log(Level.WARNING, "Cannot remove app api protection, as could not find app api protection to be removed. api protection Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_PROTECTION_REMOVE_FAILED);
      } else {
         HttpAPIProtectionRule removedAPIProtectionRule = apiProtectionRules.remove(name);
         if (removedAPIProtectionRule == null) {
            LOGGER.log(Level.WARNING, "Cannot remove app api protection, as could not find app api protection to be removed. api protection Name: {0}", name);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_PROTECTION_REMOVE_FAILED);
         } else {
            this.app.setAPIProtectionRule(apiProtectionRules);
            this.app.setAppAPIConfiguration(this.getAppAPIConfiguration());
            this.app.setAppProtection(this.getAppProtection());
         }
      }
   }

   public void addAppAPI(WAFAppAPI api) throws WAFAgentException {
      WAFAppAPIConfiguration appAPIConfiguration = this.getAppAPIConfiguration();
      if (appAPIConfiguration == null) {
         appAPIConfiguration = new WAFAppAPIConfiguration(this.agentProxy);
      }

      try {
         this.addAppAPI(appAPIConfiguration, api);
      } catch (APIException var4) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_ADD_FAILED, var4);
      }

      this.app.setAppAPIConfiguration(appAPIConfiguration);
   }

   public void updateAppAPI(WAFAppAPI api) throws WAFAgentException {
      WAFAppAPIConfiguration appAPIConfiguration = this.getAppAPIConfiguration();
      if (appAPIConfiguration == null) {
         LOGGER.log(Level.SEVERE, "Cannot update app api as app api are not available.");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_UPDATE_FAILED);
      } else {
         WAFAppAPIConfiguration apiConfiguration = appAPIConfiguration.getInstance(this.agentProxy, api.getProtocol());

         try {
            WAFAppAPI existingAppAPI = apiConfiguration.getAPI(api);
            if (existingAppAPI == null) {
               LOGGER.log(Level.SEVERE, "Cannot update app api, as could not find app api to be updated.");
               throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_UPDATE_FAILED);
            }

            apiConfiguration.removeAPI(existingAppAPI);
            apiConfiguration.addAPI(api);
         } catch (APIException var5) {
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_UPDATE_FAILED, var5);
         }

         this.app.setAppAPIConfiguration(appAPIConfiguration);
      }
   }

   public void removeAppAPI(WAFAppAPI api) throws WAFAgentException {
      WAFAppAPIConfiguration appAPIConfiguration = this.getAppAPIConfiguration();
      if (appAPIConfiguration == null) {
         LOGGER.log(Level.SEVERE, "Cannot remove app api as app api are not available.");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_REMOVE_FAILED);
      } else {
         WAFAppAPIConfiguration apiConfiguration = appAPIConfiguration.getInstance(this.agentProxy, api.getProtocol());
         WAFAppAPI existingAppAPI = apiConfiguration.getAPI(api);
         if (existingAppAPI == null) {
            LOGGER.log(Level.SEVERE, "Cannot remove app api, as could not find app api to be removed.");
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_REMOVE_FAILED);
         } else {
            apiConfiguration.removeAPI(existingAppAPI);
            this.app.setAppAPIConfiguration(appAPIConfiguration);
         }
      }
   }

   public void addPolicy(WAFProtectionPolicy policy) throws WAFAgentException {
   }

   public void updatePolicy(WAFProtectionPolicy policy) throws WAFAgentException {
   }

   public void removePolicy(WAFProtectionPolicy policy) throws WAFAgentException {
   }

   public void addPolicyRule(DataFormat ruleData) throws WAFAgentException {
   }

   public void updatePolicyRule(DataFormat ruleData) throws WAFAgentException {
   }

   public void removePolicyRule(DataFormat ruleData) throws WAFAgentException {
   }

   public void addProtectionPolicy(DataFormat policyData) throws WAFAgentException {
   }

   public void updateProtectionPolicy(DataFormat policyData) throws WAFAgentException {
   }

   public void removeProtectionPolicy(DataFormat policyData) throws WAFAgentException {
   }

   public void addProtectionPolicyRule(DataFormat ruleData) throws WAFAgentException {
   }

   public void updateProtectionPolicyRule(DataFormat ruleData) throws WAFAgentException {
   }

   public void removeProtectionPolicyRule(DataFormat ruleData) throws WAFAgentException {
   }

   public void addAppUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
   }

   public void updateAppUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
   }

   public void removeAppUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
   }

   public void addPortalIPGroup(DataFormat data) throws WAFAgentException {
   }

   public void updatePortalIPGroup(DataFormat data) throws WAFAgentException {
   }

   public void removePortalIPGroup(DataFormat data) throws WAFAgentException {
   }

   public void addPortalIPConfig(DataFormat ipConfigData) throws WAFAgentException {
   }

   public void updatePortalIPConfig(DataFormat ipConfigData) throws WAFAgentException {
   }

   public void removePortalIPConfig(DataFormat ipConfigData) throws WAFAgentException {
   }

   public void addPortalUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
   }

   public void updatePortalUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
   }

   public void removePortalUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
   }

   public void addPortalLocation(DataFormat userThreatActorData) throws WAFAgentException {
   }

   public void updatePortalLocation(DataFormat userThreatActorData) throws WAFAgentException {
   }

   public void removePortalLocation(DataFormat userThreatActorData) throws WAFAgentException {
   }
}
