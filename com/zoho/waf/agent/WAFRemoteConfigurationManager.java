package com.zoho.waf.agent;

import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.instrumentation.WAFJavaInstrumentation;
import com.zoho.waf.agent.ip.WAFIP;
import com.zoho.waf.agent.ip.WAFIPGroup;
import com.zoho.waf.agent.location.WAFCountryLocation;
import com.zoho.waf.agent.location.WAFLocation;
import com.zoho.waf.agent.location.WAFWorkLocation;
import com.zoho.waf.agent.protection.policy.WAFPolicy;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicyStore;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.agent.store.WAFRemoteConfigInMemoryStore;
import com.zoho.waf.agent.store.WAFRemoteConfigStore;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.WAFAppAPIGet;
import com.zoho.waf.api.http.WAFAppHttpAPICookie;
import com.zoho.waf.api.http.WAFAppHttpAPIParam;
import com.zoho.waf.api.http.WAFAppHttpAPIRequestHeader;
import com.zoho.waf.api.protection.HttpAPIProtectionRule;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.util.JSONUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormatIterator;
import com.zoho.waf.util.format.DataFormatUtil;
import com.zoho.waf.util.format.FormatFactory;
import com.zoho.waf.util.format.JSONDataFormat;
import com.zoho.waf.util.function.CheckedBiConsumer;
import com.zoho.waf.util.function.CheckedBiFunction;
import com.zoho.waf.util.function.TriCheckedFunction;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.json.JSONArray;

public class WAFRemoteConfigurationManager extends WAFConfigurationManager {
   private static final Logger LOGGER = Logger.getLogger(WAFRemoteConfigurationManager.class.getName());
   private final WAFLocalCacheStore localCacheStore;
   private WAFRemoteConfigStore remoteConfigStore;
   private DataFormat syncData;

   public WAFRemoteConfigurationManager(WAFAgentProxy agentProxy, WAFLocalCacheStore localCacheStore) throws WAFAgentException {
      super(agentProxy, localCacheStore);
      this.localCacheStore = localCacheStore;
      this.remoteConfigStore = localCacheStore;
   }

   @Override
   protected boolean preInitialize() throws WAFAgentException {
      if (this.needRemoteFetch()) {
         WAFRemoteConfigStore remoteConfig = this.newRemoteConfigStore();
         if (remoteConfig != null) {
            this.remoteConfigStore = remoteConfig;
            this.configStore = this.remoteConfigStore;
         }

         this.agentProxy.getHeartBeat().setRetry(0);
      }

      this.agentProxy.initNotificationListeners();
      return true;
   }

   private boolean needRemoteFetch() throws WAFAgentException {
      DataFormat agentData = this.localCacheStore.getAgent();
      DataFormat heartBeatData = this.localCacheStore.getHeartBeatData();
      this.agentProxy.initHeartBeat(heartBeatData);
      if (agentData != null && heartBeatData != null) {
         String storedAgentBaseVersion = this.getBaseMilestone(heartBeatData.getString("AGENT_VERSION"));
         String currentAgentVersion = this.getBaseMilestone(this.agentProxy.getWAFAgentMilestone().getVersion());
         if (storedAgentBaseVersion == null || !storedAgentBaseVersion.equals(currentAgentVersion)) {
            this.agentProxy.getHeartBeat().setDataSyncedVersion(-1L);
            LOGGER.log(
               Level.SEVERE, "Invalid milestone . Cached agent version :{0},agent version : {1}. ", new Object[]{storedAgentBaseVersion, currentAgentVersion}
            );
         }

         String cachedControlServerURL = agentData.getString("CONTROL_SERVER_URL");
         if (cachedControlServerURL == null || !this.agentProxy.getWAFServerHost().equals(cachedControlServerURL)) {
            this.agentProxy.getHeartBeat().setDataSyncedVersion(-1L);
            LOGGER.log(
               Level.SEVERE,
               "Control server URL has been updated. Old URL : {0}, New URL : {1}",
               new Object[]{cachedControlServerURL, this.agentProxy.getWAFServerHost()}
            );
         }
      } else {
         this.agentProxy.getHeartBeat().setDataSyncedVersion(-1L);
         LOGGER.log(Level.SEVERE, "Invalid agent data.");
      }

      return this.agentProxy.getHeartBeat().getDataSyncedVersion() == -1L;
   }

   private String getBaseMilestone(String agentVersion) {
      String splitChar = "\\.";
      if (agentVersion != null) {
         if (agentVersion.startsWith("M")) {
            splitChar = "_";
         }

         String[] milestoneList = agentVersion.split(splitChar);
         if (milestoneList.length >= 2) {
            return milestoneList[1];
         }
      }

      return agentVersion;
   }

   private void clearLocalCache() {
      this.portal = null;
      this.app = null;
      this.agent = null;
      this.localCacheStore.clearLocalCache();
   }

   private WAFRemoteConfigStore newRemoteConfigStore() throws WAFAgentException {
      try {
         WAFAppDataFetcher configurationFetcher = new WAFAppDataFetcher(this.agentProxy);
         DataFormat dataFromServer = new JSONDataFormat(configurationFetcher.fetchData());
         this.agentProxy.getHeartBeat().cleanControlMessageData();
         this.cacheDeltaData(dataFromServer);
         DataFormat fullData = this.getFullData(dataFromServer);
         if (fullData != null) {
            LOGGER.log(Level.SEVERE, "Local cache deleted");
            this.clearLocalCache();
            this.setHeartBeatData(dataFromServer);
            return new WAFRemoteConfigInMemoryStore(this.agentProxy.getWAFServerHost(), fullData);
         } else {
            return null;
         }
      } catch (GeneralException var4) {
         LOGGER.log(Level.SEVERE, "WAF configuration fetch failes with Exception: {0}", new Object[]{var4.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED, var4);
      }
   }

   private void setHeartBeatData(DataFormat fetchedData) {
      if (fetchedData != null) {
         DataFormat heartBeatData = fetchedData.getFirstChildAsFormat("heart_beat_data");
         if (heartBeatData != null) {
            this.agentProxy.initHeartBeat(heartBeatData);
         }
      }
   }

   private void cacheDeltaData(DataFormat fetchedData) {
      if (fetchedData != null) {
         Collection<DataFormat> syncDataCollection = fetchedData.getAllChildAsFormat("sync_data");
         if (syncDataCollection != null) {
            this.syncData = fetchedData;
         }
      }
   }

   private DataFormat getFullData(DataFormat fetchedData) throws GeneralException {
      if (fetchedData != null) {
         DataFormat fullData = fetchedData.getFirstChildAsFormat("full_data");
         if (fullData != null) {
            return fullData.getFirstChildAsFormat("data");
         }
      }

      return null;
   }

   @Override
   protected void postInitialize() throws WAFAgentException {
      if (this.isLocalCache()) {
         LOGGER.log(Level.INFO, "Configuration are successfully loaded from local cache store directory \"{0}\"", this.localCacheStore.getLocalCacheDir());
      } else {
         WAFRemoteConfigInMemoryStore fetchRemoteConfigData = (WAFRemoteConfigInMemoryStore)this.configStore;
         fetchRemoteConfigData.storeToCache(this.localCacheStore);
         this.configStore = this.localCacheStore;
         this.remoteConfigStore = this.localCacheStore;
         LOGGER.log(
            Level.INFO,
            "Configuration are successfully loaded from remote config and cached local store directory \"{0}\"",
            this.localCacheStore.getLocalCacheDir()
         );
      }

      DataFormat dataSync = this.agentProxy.getHeartBeat().getData(FormatFactory.JSON);
      this.localCacheStore.storeHeartBeat(dataSync);
      if (this.syncData != null) {
         WAFDeltaDataSync deltaSync = new WAFDeltaDataSync(this.agentProxy, this.localCacheStore);
         deltaSync.updateData(this.syncData);
         if (this.agentProxy.getHeartBeat().getControlMessageStatus() != null) {
            this.agentProxy.reIniHeartBeatScheduler(0L, true);
         }

         LOGGER.log(Level.INFO, "Sync data has been loaded");
      }
   }

   @Override
   public boolean reInitialize() throws WAFAgentException {
      return true;
   }

   @Override
   protected WAFProtectionPolicy getDefaultProtectionPolicy() throws WAFAgentException {
      return null;
   }

   @Override
   protected void initAppConfigurations(Map<String, WAFConfiguration> appConfigurations) throws WAFAgentException {
      super.initAppConfigurations(appConfigurations);
      this.agentProxy.initAttackIndicatorList();
   }

   @Override
   protected Collection<WAFJavaInstrumentation> getInstrumentationConfigs() throws WAFAgentException {
      Collection<DataFormat> instrumentConfigurationsData = this.remoteConfigStore.getJavaInstrumentationConfig();
      if (!WAFCommonUtil.isValid(instrumentConfigurationsData)) {
         return null;
      } else {
         Collection<WAFJavaInstrumentation> javaInstrumentationConfigs = new ArrayList<>();

         for (DataFormat instrumentConfigurationData : instrumentConfigurationsData) {
            WAFJavaInstrumentation javaInstrumentation = new WAFJavaInstrumentation(instrumentConfigurationData);
            javaInstrumentationConfigs.add(javaInstrumentation);
         }

         return javaInstrumentationConfigs;
      }
   }

   @Override
   protected WAFAppAPIConfiguration getAppAPIConfiguration() throws WAFAgentException {
      if (this.agentProxy.isApiDiscoveryEnabled() && this.isLocalCache()) {
         try {
            Collection<DataFormat> appAPIConfigurationData = this.cacheAndGetAppAPIsFromServer();
            if (appAPIConfigurationData != null && !appAPIConfigurationData.isEmpty()) {
               return this.toAppAPIConfiguration(appAPIConfigurationData);
            }
         } catch (GeneralException var2) {
            LOGGER.log(Level.SEVERE, "App API fetch and cache from the server failed.");
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_INITIALIZATION_FAILED, var2);
         }
      }

      return super.getAppAPIConfiguration();
   }

   private Collection<DataFormat> cacheAndGetAppAPIsFromServer() throws GeneralException {
      WAFAppAPIGet appAPIFetch = new WAFAppAPIGet(this.agentProxy);

      JSONArray appAPIConfigurationArray;
      try {
         appAPIConfigurationArray = appAPIFetch.getDataCollection();
      } catch (WAFAgentServerCallException var4) {
         LOGGER.log(Level.SEVERE, "APP api initialization failed. Exception: {0}", var4.getMessage());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_API_INITIALIZATION_FAILED, var4);
      }

      Collection<DataFormat> appAPIConfigurationDatas = null;
      if (appAPIConfigurationArray != null && appAPIConfigurationArray.length() > 0) {
         appAPIConfigurationDatas = JSONUtil.toDataFormat(appAPIConfigurationArray);
         this.configStore.storeAppAPI(appAPIConfigurationDatas);
      }

      return appAPIConfigurationDatas;
   }

   @Override
   public void addAppConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      String name = configuration.getName();
      Map<String, WAFConfiguration> appConfiguration = this.getAppConfigurations();
      if (appConfiguration == null) {
         appConfiguration = new HashMap<>();
      }

      if (appConfiguration.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot add app configuration as already exist. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_CONFIGURATION_ADD_FAILED);
      } else {
         appConfiguration.put(name, configuration);
         this.putAppConfiguration(appConfiguration);
      }
   }

   @Override
   public void updateAppConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      String name = configuration.getName();
      Map<String, WAFConfiguration> appConfiguration = this.getAppConfigurations();
      if (appConfiguration == null) {
         LOGGER.log(Level.SEVERE, "Cannot update app configuration as app configurations are not available. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_CONFIGURATION_UPDATE_FAILED);
      } else if (!appConfiguration.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot update app configuration, as could not find app configuration to be update. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_CONFIGURATION_UPDATE_FAILED);
      } else {
         appConfiguration.put(name, configuration);
         this.putAppConfiguration(appConfiguration);
      }
   }

   @Override
   public void removeAppConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      String name = configuration.getName();
      Map<String, WAFConfiguration> appConfiguration = this.getAppConfigurations();
      if (appConfiguration == null) {
         LOGGER.log(Level.SEVERE, "Cannot remove app configuration as app configurations are not available. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_CONFIGURATION_REMOVE_FAILED);
      } else if (!appConfiguration.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot remove app configuration, as could not find app configuration to be removed. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_CONFIGURATION_REMOVE_FAILED);
      } else {
         appConfiguration.remove(name);
         this.putAppConfiguration(appConfiguration);
      }
   }

   @Override
   public void addPortalConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      String name = configuration.getName();
      Map<String, WAFConfiguration> portalConfiguration = this.getPortalConfigurations();
      if (portalConfiguration == null) {
         portalConfiguration = new HashMap<>();
      }

      if (portalConfiguration.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot add portal configuration as already exist. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_CONFIGURATION_ADD_FAILED);
      } else {
         portalConfiguration.put(name, configuration);
         this.putPortalConfiguration(portalConfiguration);
      }
   }

   @Override
   public void updatePortalConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      String name = configuration.getName();
      Map<String, WAFConfiguration> portalConfiguration = this.getPortalConfigurations();
      if (portalConfiguration == null) {
         LOGGER.log(Level.SEVERE, "Cannot update portal configuration as portal configurations are not available. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_CONFIGURATION_UPDATE_FAILED);
      } else if (!portalConfiguration.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot update portal configuration, as could not find portal configuration to be update. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_CONFIGURATION_UPDATE_FAILED);
      } else {
         portalConfiguration.put(name, configuration);
         this.putPortalConfiguration(portalConfiguration);
      }
   }

   @Override
   public void removePortalConfiguration(WAFConfiguration configuration) throws WAFAgentException {
      String name = configuration.getName();
      Map<String, WAFConfiguration> portalConfiguration = this.getPortalConfigurations();
      if (portalConfiguration == null) {
         LOGGER.log(Level.SEVERE, "Cannot remove portal configuration as portal configurations are not available. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_CONFIGURATION_REMOVE_FAILED);
      } else if (!portalConfiguration.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot remove portal configuration, as could not find portal configuration to be removed. Configuration Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_CONFIGURATION_REMOVE_FAILED);
      } else {
         portalConfiguration.remove(name);
         this.putPortalConfiguration(portalConfiguration);
      }
   }

   private void putAppConfiguration(Map<String, WAFConfiguration> appConfiguration) throws WAFAgentException {
      if (this.app != null) {
         this.app.setConfiguration(appConfiguration);
      }

      this.configStore.storeAppConfiguration(DataFormatUtil.toDataCollection(appConfiguration, this.configStore.getFormatter()));
   }

   private void putPortalConfiguration(Map<String, WAFConfiguration> portalConfiguration) throws WAFAgentException {
      if (this.portal != null) {
         this.portal.setConfiguration(portalConfiguration);
      }

      this.configStore.storePortalConfiguration(DataFormatUtil.toDataCollection(portalConfiguration, this.configStore.getFormatter()));
   }

   @Override
   public void addAppRegex(WAFRegex appRegex) throws WAFAgentException {
      super.addAppRegex(appRegex);
      this.storeAppRegexes();
   }

   @Override
   public void updateAppRegex(WAFRegex appRegex) throws WAFAgentException {
      super.updateAppRegex(appRegex);
      this.storeAppRegexes();
   }

   @Override
   public void removeAppRegex(WAFRegex appRegex) throws WAFAgentException {
      super.removeAppRegex(appRegex);
      this.storeAppRegexes();
   }

   private void storeAppRegexes() throws WAFAgentException {
      Map<String, WAFRegex> appRegexes = this.app.getAppRegex();
      if (WAFCommonUtil.isValid(appRegexes)) {
         this.configStore.storeAppRegexes(DataFormatUtil.toDataCollection(appRegexes, this.configStore.getFormatter()));
      }
   }

   @Override
   public void updateAppProtection(DataFormat data) throws WAFAgentException {
      super.updateAppProtection(data);
      AppProtection updatedAppProtection = this.app.getAppProtection();
      if (updatedAppProtection != null) {
         this.configStore.storeAppProtection(updatedAppProtection.getData(this.configStore.getFormatter()));
      }
   }

   @Override
   public void addAppDefaultReqHeader(WAFAppHttpAPIRequestHeader appRequestHeader) throws WAFAgentException {
      super.addAppDefaultReqHeader(appRequestHeader);
      this.storeAppDefaultReqHeaders();
   }

   @Override
   public void updateAppDefaultReqHeader(WAFAppHttpAPIRequestHeader appRequestHeader) throws WAFAgentException {
      super.updateAppDefaultReqHeader(appRequestHeader);
      this.storeAppDefaultReqHeaders();
   }

   @Override
   public void removeAppDefaultReqHeader(WAFAppHttpAPIRequestHeader appRequestHeader) throws WAFAgentException {
      super.removeAppDefaultReqHeader(appRequestHeader);
      this.storeAppDefaultReqHeaders();
   }

   private void storeAppDefaultReqHeaders() throws WAFAgentException {
      Map<String, WAFAppHttpAPIRequestHeader> appDefaultRequestHeaders = this.app.getDefaultRequestHeaders();
      if (WAFCommonUtil.isValid(appDefaultRequestHeaders)) {
         this.configStore.storeAppDefaultReqHeaders(DataFormatUtil.toDataCollection(appDefaultRequestHeaders, this.configStore.getFormatter()));
      }
   }

   @Override
   public void addAppDefaultParam(WAFAppHttpAPIParam appParam) throws WAFAgentException {
      super.addAppDefaultParam(appParam);
      this.storeAppDefaultParams();
   }

   @Override
   public void updateAppDefaultParam(WAFAppHttpAPIParam appParam) throws WAFAgentException {
      super.updateAppDefaultParam(appParam);
      this.storeAppDefaultParams();
   }

   @Override
   public void removeAppDefaultParam(WAFAppHttpAPIParam appParam) throws WAFAgentException {
      super.removeAppDefaultParam(appParam);
      this.storeAppDefaultParams();
   }

   private void storeAppDefaultParams() throws WAFAgentException {
      Map<String, WAFAppHttpAPIParam> appDefaultParams = this.app.getDefaultParams();
      if (WAFCommonUtil.isValid(appDefaultParams)) {
         this.configStore.storeAppDefaultParams(DataFormatUtil.toDataCollection(appDefaultParams, this.configStore.getFormatter()));
      }
   }

   @Override
   public void addAppDefaultCookie(WAFAppHttpAPICookie appCookie) throws WAFAgentException {
      super.addAppDefaultCookie(appCookie);
      this.storeAppDefaultCookies();
   }

   @Override
   public void updateAppDefaultCookie(WAFAppHttpAPICookie appCookie) throws WAFAgentException {
      super.updateAppDefaultCookie(appCookie);
      this.storeAppDefaultCookies();
   }

   @Override
   public void removeAppDefaultCookie(WAFAppHttpAPICookie appCookie) throws WAFAgentException {
      super.removeAppDefaultCookie(appCookie);
      this.storeAppDefaultCookies();
   }

   private void storeAppDefaultCookies() throws WAFAgentException {
      Map<String, WAFAppHttpAPICookie> appDefaultCookies = this.app.getDefaultCookieMap();
      if (WAFCommonUtil.isValid(appDefaultCookies)) {
         this.configStore.storeAppDefaultCookie(DataFormatUtil.toDataCollection(appDefaultCookies, this.configStore.getFormatter()));
      }
   }

   @Override
   public void addAppApiProtection(DataFormat apiProtectionRuleData) throws WAFAgentException {
      super.addAppApiProtection(apiProtectionRuleData);
      this.storeAppAPIProtectionRules();
   }

   @Override
   public void updateAppApiProtection(DataFormat apiProtectionRuleData) throws WAFAgentException {
      super.updateAppApiProtection(apiProtectionRuleData);
      this.storeAppAPIProtectionRules();
   }

   @Override
   public void removeAppApiProtection(DataFormat apiProtectionRuleData) throws WAFAgentException {
      super.removeAppApiProtection(apiProtectionRuleData);
      this.storeAppAPIProtectionRules();
   }

   private void storeAppAPIProtectionRules() throws WAFAgentException {
      Map<String, HttpAPIProtectionRule> apiProtectionRules = this.app.getAPIProtectionRules();
      if (WAFCommonUtil.isValid(apiProtectionRules)) {
         this.configStore.storeAppAPIProtections(DataFormatUtil.toDataCollection(apiProtectionRules, this.configStore.getFormatter()));
      }
   }

   @Override
   public void addAppAPI(WAFAppAPI api) throws WAFAgentException {
      super.addAppAPI(api);
      this.storeAppAPIs();
   }

   @Override
   public void updateAppAPI(WAFAppAPI api) throws WAFAgentException {
      super.updateAppAPI(api);
      this.storeAppAPIs();
   }

   @Override
   public void removeAppAPI(WAFAppAPI api) throws WAFAgentException {
      super.removeAppAPI(api);
      this.storeAppAPIs();
   }

   private void storeAppAPIs() throws WAFAgentException {
      WAFAppAPIConfiguration appAPIConfiguration = this.app.getAppAPIConfiguration();
      if (appAPIConfiguration != null) {
         Collection<DataFormat> apiDataCollection = new ArrayList<>();

         for (WAFAppAPIConfiguration config : appAPIConfiguration.getProtocolConfiguration().values()) {
            config.getAPIs().stream().map(api -> {
               return api.getData(this.configStore.getFormatter());
            }).forEach(apiDataCollection::add);
         }

         this.configStore.storeAppAPI(apiDataCollection);
      }
   }

   @Override
   public void addPolicy(WAFProtectionPolicy policy) throws WAFAgentException {
      Collection<WAFProtectionPolicy> policies = this.getPolicies();
      if (policies == null) {
         policies = new ArrayList<>();
      } else if (policies.stream().anyMatch(existingPolicy -> {
         return existingPolicy.getPolicyAutoId() == policy.getPolicyAutoId();
      })) {
         LOGGER.log(Level.SEVERE, "Cannot add policy as already exist. Policy Auto ID: {0}", policy.getPolicyAutoId());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_POLICY_ADD_FAILED);
      }

      policies.add(policy);
      this.setPolicies(policies, this.app);
      this.configStore.storePolicy(DataFormatUtil.toDataCollection(policies, this.configStore.getFormatter()));
   }

   @Override
   public void updatePolicy(WAFProtectionPolicy policy) throws WAFAgentException {
      Collection<WAFProtectionPolicy> updatedPolicies = new ArrayList<>();
      Collection<WAFProtectionPolicy> cachedPolicies = this.getPolicies();
      this.updatePolicy(cachedPolicies, updatedPolicies, WAFAgentException.WAFAgentErrorCode.APP_POLICY_UPDATE_FAILED, policy, (policies, cachedPolicy) -> {
         WAFProtectionPolicy.Builder updatedPolicyBuilder = new WAFProtectionPolicy.Builder(policy);

         try {
            if (cachedPolicy.getRules() != null) {
               updatedPolicyBuilder.rules(cachedPolicy.getRules());
            }
         } catch (RuleException var5) {
            LOGGER.log(Level.SEVERE, "Policy Rule init failed. Policy Id: {0}, Exception: {1}", new Object[]{policy.getPolicyAutoId(), var5.getMessage()});
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_RULE_POLICY_UPDATE_FAILED, var5);
         }

         policies.add((WAFProtectionPolicy)updatedPolicyBuilder.build());
      });
      this.setPolicies(updatedPolicies, this.app);
      this.configStore.storePolicy(DataFormatUtil.toDataCollection(updatedPolicies, this.configStore.getFormatter()));
   }

   @Override
   public void removePolicy(WAFProtectionPolicy policy) throws WAFAgentException {
      Collection<WAFProtectionPolicy> updatedPolicies = new ArrayList<>();
      Collection<WAFProtectionPolicy> cachedPolicies = this.getPolicies();
      this.updatePolicy(cachedPolicies, updatedPolicies, WAFAgentException.WAFAgentErrorCode.APP_POLICY_REMOVE_FAILED, policy, CheckedBiConsumer.NULL());
      this.setPolicies(updatedPolicies, this.app);
      this.configStore.storePolicy(DataFormatUtil.toDataCollection(updatedPolicies, this.configStore.getFormatter()));
   }

   private void updatePolicy(
      Collection<WAFProtectionPolicy> cachedPolicies,
      Collection<WAFProtectionPolicy> updatedPolicies,
      WAFAgentException.WAFAgentErrorCode agentErrorCode,
      WAFProtectionPolicy policy,
      CheckedBiConsumer<Collection<WAFProtectionPolicy>, WAFProtectionPolicy, WAFAgentException> policyListUpdator
   ) throws WAFAgentException {
      long policyAutoId = policy.getPolicyAutoId();
      if (cachedPolicies != null) {
         Iterator<WAFProtectionPolicy> cachedPoliciesIterator = cachedPolicies.iterator();

         while (cachedPoliciesIterator.hasNext()) {
            WAFProtectionPolicy cachedPolicy = cachedPoliciesIterator.next();
            if (cachedPolicy.getPolicyAutoId() == policyAutoId) {
               policyListUpdator.accept(updatedPolicies, cachedPolicy);
               cachedPoliciesIterator.forEachRemaining(updatedPolicies::add);
               return;
            }

            updatedPolicies.add(cachedPolicy);
         }

         LOGGER.log(Level.SEVERE, "Policy not found. Policy Id: {1}", new Object[]{agentErrorCode, policyAutoId});
         throw new WAFAgentException(agentErrorCode);
      } else {
         LOGGER.log(Level.SEVERE, "No policies available. Policy Id: {1}", new Object[]{agentErrorCode, policyAutoId});
         throw new WAFAgentException(agentErrorCode);
      }
   }

   @Override
   public void addPolicyRule(DataFormat ruleData) throws WAFAgentException {
      this.policyRuleListReplace(
         WAFAgentException.WAFAgentErrorCode.APP_RULE_POLICY_ADD_FAILED,
         ruleData,
         (policyId, existingRuleList, rule) -> {
            if (existingRuleList == null) {
               return Arrays.asList(rule);
            } else {
               for (Rule existingRule : existingRuleList) {
                  if (existingRule.getRuleAutoId() == rule.getRuleAutoId()) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Rule already found in Policy. Data: {0}, Policy Id: {1}, Rule Id: {2}",
                        new Object[]{ruleData.getOriginal(), policyId, rule.getRuleAutoId()}
                     );
                     throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_RULE_POLICY_ADD_FAILED);
                  }
               }

               return Stream.concat(existingRuleList.stream(), Stream.of(rule)).collect(Collectors.toList());
            }
         }
      );
   }

   @Override
   public void updatePolicyRule(DataFormat ruleData) throws WAFAgentException {
      this.policyRuleListEdit(WAFAgentException.WAFAgentErrorCode.APP_RULE_POLICY_UPDATE_FAILED, ruleData, (rules, rule) -> {
         rules.add(rule);
         return rules;
      });
   }

   @Override
   public void removePolicyRule(DataFormat ruleData) throws WAFAgentException {
      this.policyRuleListEdit(WAFAgentException.WAFAgentErrorCode.APP_RULE_POLICY_REMOVE_FAILED, ruleData, (rules, rule) -> {
         return rules;
      });
   }

   private void policyRuleListEdit(
      WAFAgentException.WAFAgentErrorCode agentErrorCode, DataFormat ruleData, BiFunction<Collection<Rule>, Rule, Collection<Rule>> ruleEditor
   ) throws WAFAgentException {
      this.policyRuleListReplace(
         agentErrorCode,
         ruleData,
         (policyId, existingRules, rule) -> {
            List<Rule> rules = new ArrayList<>();
            if (existingRules != null) {
               Iterator<Rule> iterator = existingRules.iterator();

               while (iterator.hasNext()) {
                  Rule existingRule = iterator.next();
                  if (existingRule.getRuleAutoId() == rule.getRuleAutoId()) {
                     ruleEditor.apply(rules, rule);
                     iterator.forEachRemaining(rules::add);
                     return rules;
                  }

                  rules.add(existingRule);
               }

               LOGGER.log(
                  Level.WARNING,
                  "Rule not found in Policy. RuleId : {0} Data: {1}, Policy Id: {2}",
                  new Object[]{rule.getRuleAutoId(), ruleData.getOriginal(), policyId}
               );
               ruleEditor.apply(rules, rule);
               return rules;
            } else {
               LOGGER.log(
                  Level.WARNING,
                  "No Rules available for the Policy. RuleId : {0} Data: {1}, Policy Id: {2}",
                  new Object[]{rule.getRuleAutoId(), ruleData.getOriginal(), policyId}
               );
               ruleEditor.apply(rules, rule);
               return rules;
            }
         }
      );
   }

   private void policyRuleListReplace(
      WAFAgentException.WAFAgentErrorCode agentErrorCode,
      DataFormat ruleData,
      TriCheckedFunction<Long, Collection<Rule>, Rule, Collection<Rule>, WAFAgentException> ruleListReplacer
   ) throws WAFAgentException {
      try {
         RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();
         Collection<WAFProtectionPolicy> updatedPolicies = new ArrayList<>();
         Collection<WAFProtectionPolicy> cachedPolicies = this.getPolicies();
         long policyId = WAFCommonUtil.toLong(ruleData.get("POLICY_AUTO_ID"));
         Rule rule = ruleEngineManager.getRuleInstance(ruleData);
         if (cachedPolicies != null) {
            Iterator<WAFProtectionPolicy> cachedPoliciesIterator = cachedPolicies.iterator();

            while (cachedPoliciesIterator.hasNext()) {
               WAFProtectionPolicy cachedPolicy = cachedPoliciesIterator.next();
               if (cachedPolicy.getPolicyAutoId() == policyId) {
                  WAFProtectionPolicy.Builder updatedPolicyBuilder = new WAFProtectionPolicy.Builder(cachedPolicy);
                  Collection<Rule> existingRules = cachedPolicy.getRules();
                  Collection<Rule> rules = ruleListReplacer.apply(policyId, existingRules, rule);
                  if (rules != null) {
                     updatedPolicyBuilder.rules(rules);
                  }

                  updatedPolicies.add((WAFProtectionPolicy)updatedPolicyBuilder.build());
                  cachedPoliciesIterator.forEachRemaining(updatedPolicies::add);
                  this.setPolicies(updatedPolicies, this.app);
                  this.configStore.storePolicy(DataFormatUtil.toDataCollection(updatedPolicies, this.configStore.getFormatter()));
                  return;
               }

               updatedPolicies.add(cachedPolicy);
            }

            LOGGER.log(Level.SEVERE, "Policy not found. Data: {0}, Policy Id: {1}", new Object[]{ruleData.getOriginal(), policyId});
            throw new WAFAgentException(agentErrorCode);
         } else {
            LOGGER.log(Level.SEVERE, "No policies available. Data: {0}, Policy Id: {1}", new Object[]{ruleData.getOriginal(), policyId});
            throw new WAFAgentException(agentErrorCode);
         }
      } catch (RuleException var15) {
         LOGGER.log(Level.SEVERE, "Polic Rule Notification failed. Data: {0}, Exception: {1}", new Object[]{ruleData.getOriginal(), var15.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.RULE_NOTIFICATION_FAILED, var15);
      }
   }

   private void setPolicies(Collection<WAFProtectionPolicy> updatedPolicies, WAFApp app2) {
      if (this.app != null) {
         this.app.setPolicies(updatedPolicies);
      }
   }

   @Override
   public void addProtectionPolicy(DataFormat policyData) throws WAFAgentException {
      String type = policyData.getString("TYPE");
      WAFPolicy.POLICY_TYPE policyType = WAFPolicy.POLICY_TYPE.valueOf(type);
      com.zoho.waf.agent.protection.policy.WAFProtectionPolicy newProtectionPolicy = null;

      try {
         newProtectionPolicy = com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.getInstance(policyData);
      } catch (RuleException var6) {
         LOGGER.log(
            Level.SEVERE,
            "Cannot add protection policy {0} with id {1}, due to exception {2}, discarding the add opertaion",
            new Object[]{policyData.getString("NAME"), String.valueOf(policyData.get("POLICY_AUTO_ID")), var6.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PROTECTION_POLICY_ADD_FAILED, var6);
      }

      switch (policyType) {
         case PORTAL: {
            WAFProtectionPolicyStore protectonPolicyStore = this.addProtectionPolicy(this.configStore.getPortalProtectionPolicy(), newProtectionPolicy);
            this.portal.setPortalProtectionPolicy(protectonPolicyStore);
            this.configStore.storePortalProtectionPolicy(protectonPolicyStore.getData(FormatFactory.JSON));
            break;
         }
         case APP: {
            WAFProtectionPolicyStore protectonPolicyStore = this.addProtectionPolicy(this.configStore.getAppProtectionPolicy(), newProtectionPolicy);
            this.app.setAppProtectionPolicy(protectonPolicyStore);
            this.configStore.storeAppProtectionPolicy(protectonPolicyStore.getData(FormatFactory.JSON));
            break;
         }
         case API: {
            WAFProtectionPolicyStore protectonPolicyStore = this.addProtectionPolicy(this.configStore.getAPIProtectionPolicy(), newProtectionPolicy);
            this.app.setAPIProtectionPolicy(protectonPolicyStore);
            this.configStore.storeAPIProtectionPolicy(protectonPolicyStore.getData(FormatFactory.JSON));
         }
      }
   }

   private WAFProtectionPolicyStore addProtectionPolicy(
      DataFormatIterator cachedPolicyItr, com.zoho.waf.agent.protection.policy.WAFProtectionPolicy newProtectionPolicy
   ) throws WAFAgentException {
      WAFProtectionPolicyStore protectonPolicyStore = new WAFProtectionPolicyStore();

      while (cachedPolicyItr != null && cachedPolicyItr.hasNext()) {
         DataFormat cachedProtectionPolicyData = cachedPolicyItr.next();

         try {
            protectonPolicyStore.add(com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.getInstance(cachedProtectionPolicyData));
         } catch (RuleException var6) {
            LOGGER.log(
               Level.SEVERE,
               "Protection Policy {0} with id {1} initialization failed while loading from cache, due to exception : {2}, logging the exception and ignoring the policy",
               new Object[]{cachedProtectionPolicyData.getString("NAME"), String.valueOf(cachedProtectionPolicyData.get("POLICY_AUTO_ID")), var6.getMessage()}
            );
         }
      }

      protectonPolicyStore.add(newProtectionPolicy);
      return protectonPolicyStore;
   }

   @Override
   public void updateProtectionPolicy(DataFormat policyData) throws WAFAgentException {
      String type = policyData.getString("TYPE");
      WAFPolicy.POLICY_TYPE policyType = WAFPolicy.POLICY_TYPE.valueOf(type);
      com.zoho.waf.agent.protection.policy.WAFProtectionPolicy updatedProtectionPolicy = null;

      try {
         updatedProtectionPolicy = com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.getInstance(policyData);
      } catch (RuleException var6) {
         LOGGER.log(
            Level.SEVERE,
            "Cannot update protection policy {0} with id {1}, due to exception {2}, discarding the update operation",
            new Object[]{policyData.getString("NAME"), String.valueOf(policyData.get("POLICY_AUTO_ID")), var6.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PROTECTION_POLICY_UPDATE_FAILED, var6);
      }

      switch (policyType) {
         case PORTAL: {
            WAFProtectionPolicyStore protectionPolicyStore = this.updateProtectionPolicy(
               this.configStore.getPortalProtectionPolicy(), updatedProtectionPolicy, WAFPolicy.POLICY_TYPE.PORTAL
            );
            this.portal.setPortalProtectionPolicy(protectionPolicyStore);
            this.configStore.storePortalProtectionPolicy(protectionPolicyStore.getData(FormatFactory.JSON));
            break;
         }
         case APP: {
            WAFProtectionPolicyStore protectionPolicyStore = this.updateProtectionPolicy(
               this.configStore.getAppProtectionPolicy(), updatedProtectionPolicy, WAFPolicy.POLICY_TYPE.APP
            );
            this.app.setAppProtectionPolicy(protectionPolicyStore);
            this.configStore.storeAppProtectionPolicy(protectionPolicyStore.getData(FormatFactory.JSON));
            break;
         }
         case API: {
            WAFProtectionPolicyStore protectionPolicyStore = this.updateProtectionPolicy(
               this.configStore.getAPIProtectionPolicy(), updatedProtectionPolicy, WAFPolicy.POLICY_TYPE.API
            );
            this.app.setAPIProtectionPolicy(protectionPolicyStore);
            this.configStore.storeAPIProtectionPolicy(protectionPolicyStore.getData(FormatFactory.JSON));
         }
      }
   }

   private WAFProtectionPolicyStore updateProtectionPolicy(
      DataFormatIterator cachedPolicyItr, com.zoho.waf.agent.protection.policy.WAFProtectionPolicy updatedProtectionPolicy, WAFPolicy.POLICY_TYPE policyType
   ) throws WAFAgentException {
      WAFProtectionPolicyStore protectonPolicyStore = new WAFProtectionPolicyStore();
      com.zoho.waf.agent.protection.policy.WAFProtectionPolicy cachedProtectionPolicy = null;
      boolean isUpdated = false;

      while (cachedPolicyItr.hasNext()) {
         DataFormat cachedProtectionPolicyData = cachedPolicyItr.next();

         try {
            cachedProtectionPolicy = com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.getInstance(cachedProtectionPolicyData);
            if (cachedProtectionPolicy.getPolicyAutoId() == updatedProtectionPolicy.getPolicyAutoId()) {
               protectonPolicyStore.add(updatedProtectionPolicy);
               isUpdated = true;
            } else {
               protectonPolicyStore.add(cachedProtectionPolicy);
            }
         } catch (RuleException var9) {
            LOGGER.log(
               Level.SEVERE,
               "Protection Policy {0} with id {1} initialization failed while loading from cache, due to exception : {2}, logging the exception and ignoring the policy",
               new Object[]{cachedProtectionPolicyData.getString("NAME"), String.valueOf(cachedProtectionPolicyData.get("POLICY_AUTO_ID")), var9.getMessage()}
            );
         }
      }

      if (!isUpdated) {
         if (WAFPolicy.POLICY_TYPE.PORTAL != policyType) {
            WAFProtectionPolicyStore portalPolicyStore = this.removeProtectionPolicy(
               this.configStore.getPortalProtectionPolicy(), updatedProtectionPolicy.getPolicyAutoId()
            );
            this.portal.setPortalProtectionPolicy(portalPolicyStore);
            this.configStore.storePortalProtectionPolicy(portalPolicyStore.getData(FormatFactory.JSON));
         }

         if (WAFPolicy.POLICY_TYPE.APP != policyType) {
            WAFProtectionPolicyStore appPolicyStore = this.removeProtectionPolicy(
               this.configStore.getAppProtectionPolicy(), updatedProtectionPolicy.getPolicyAutoId()
            );
            this.app.setAppProtectionPolicy(appPolicyStore);
            this.configStore.storeAppProtectionPolicy(appPolicyStore.getData(FormatFactory.JSON));
         }

         if (WAFPolicy.POLICY_TYPE.API != policyType) {
            WAFProtectionPolicyStore apiPolicyStore = this.removeProtectionPolicy(
               this.configStore.getAPIProtectionPolicy(), updatedProtectionPolicy.getPolicyAutoId()
            );
            this.app.setAPIProtectionPolicy(apiPolicyStore);
            this.configStore.storeAPIProtectionPolicy(apiPolicyStore.getData(FormatFactory.JSON));
         }
      }

      return protectonPolicyStore;
   }

   private WAFProtectionPolicyStore removeProtectionPolicy(DataFormatIterator cachedPolicyItr, long removePolicyID) throws WAFAgentException {
      WAFProtectionPolicyStore protectonPolicyStore = new WAFProtectionPolicyStore();
      com.zoho.waf.agent.protection.policy.WAFProtectionPolicy cachedProtectionPolicy = null;

      while (cachedPolicyItr.hasNext()) {
         DataFormat cachedProtectionPolicyData = cachedPolicyItr.next();

         try {
            cachedProtectionPolicy = com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.getInstance(cachedProtectionPolicyData);
            if (cachedProtectionPolicy.getPolicyAutoId() != removePolicyID) {
               protectonPolicyStore.add(cachedProtectionPolicy);
            }
         } catch (RuleException var8) {
            LOGGER.log(
               Level.SEVERE,
               "Protection Policy {0} with id {1} initialization failed while loading from cache, due to exception : {2}, logging the exception and ignoring the policy",
               new Object[]{cachedProtectionPolicyData.getString("NAME"), String.valueOf(cachedProtectionPolicyData.get("POLICY_AUTO_ID")), var8.getMessage()}
            );
         }
      }

      return protectonPolicyStore;
   }

   @Override
   public void removeProtectionPolicy(DataFormat policyData) throws WAFAgentException {
      String type = policyData.getString("TYPE");
      WAFPolicy.POLICY_TYPE policyType = WAFPolicy.POLICY_TYPE.valueOf(type);
      long removePolicyID = WAFCommonUtil.toLong(policyData.get("POLICY_AUTO_ID"));
      switch (policyType) {
         case PORTAL: {
            WAFProtectionPolicyStore protectonPolicyStore = this.removeProtectionPolicy(this.configStore.getPortalProtectionPolicy(), removePolicyID);
            this.portal.setPortalProtectionPolicy(protectonPolicyStore);
            this.configStore.storePortalProtectionPolicy(protectonPolicyStore.getData(FormatFactory.JSON));
            break;
         }
         case APP: {
            WAFProtectionPolicyStore protectonPolicyStore = this.removeProtectionPolicy(this.configStore.getAppProtectionPolicy(), removePolicyID);
            this.app.setAppProtectionPolicy(protectonPolicyStore);
            this.configStore.storeAppProtectionPolicy(protectonPolicyStore.getData(FormatFactory.JSON));
            break;
         }
         case API: {
            WAFProtectionPolicyStore protectonPolicyStore = this.removeProtectionPolicy(this.configStore.getAPIProtectionPolicy(), removePolicyID);
            this.app.setAPIProtectionPolicy(protectonPolicyStore);
            this.configStore.storeAPIProtectionPolicy(protectonPolicyStore.getData(FormatFactory.JSON));
         }
      }
   }

   @Override
   public void addProtectionPolicyRule(DataFormat ruleData) throws WAFAgentException {
      this.protectionPolicyRuleListReplace(WAFAgentException.WAFAgentErrorCode.PROTECTION_POLICY_RULE_ADD_FAILED, ruleData, (rules, rule) -> {
         rules.add(rule);
         return rules;
      });
   }

   @Override
   public void updateProtectionPolicyRule(DataFormat ruleData) throws WAFAgentException {
      this.protecetionPolicyRuleListEdit(WAFAgentException.WAFAgentErrorCode.PROTECTION_POLICY_RULE_UPDATE_FAILED, ruleData, (rules, rule) -> {
         rules.add(rule);
         return rules;
      });
   }

   @Override
   public void removeProtectionPolicyRule(DataFormat ruleData) throws WAFAgentException {
      this.protecetionPolicyRuleListEdit(WAFAgentException.WAFAgentErrorCode.PROTECTION_POLICY_RULE_REMOVE_FAILED, ruleData, (rules, rule) -> {
         return rules;
      });
   }

   private void protecetionPolicyRuleListEdit(
      WAFAgentException.WAFAgentErrorCode agentErrorCode,
      DataFormat editRuleData,
      CheckedBiFunction<Collection<DataFormat>, DataFormat, Collection<DataFormat>> ruleEditor
   ) throws WAFAgentException {
      this.protectionPolicyRuleListReplace(
         agentErrorCode,
         editRuleData,
         (cachedRules, rule) -> {
            List<DataFormat> updatedRules = new ArrayList<>();
            long policyID = WAFCommonUtil.toLong(rule.get("POLICY_AUTO_ID"));
            long editRuleID = WAFCommonUtil.toLong(rule.get("RULE_AUTO_ID"));
            if (WAFCommonUtil.isValid(cachedRules)) {
               long cachedRuleID = -1L;
               Iterator<DataFormat> iterator = cachedRules.iterator();

               while (iterator.hasNext()) {
                  DataFormat cachedRuleData = iterator.next();
                  cachedRuleID = WAFCommonUtil.toLong(cachedRuleData.get("RULE_AUTO_ID"));
                  if (cachedRuleID == editRuleID) {
                     ruleEditor.apply(updatedRules, rule);
                     iterator.forEachRemaining(updatedRules::add);
                     return updatedRules;
                  }

                  updatedRules.add(cachedRuleData);
               }

               LOGGER.log(
                  Level.WARNING,
                  "Rule not found in Policy. RuleId : {0} Data: {1}, Policy Id: {2}",
                  new Object[]{editRuleID, editRuleData.getOriginal(), policyID}
               );
               ruleEditor.apply(updatedRules, editRuleData);
               return updatedRules;
            } else {
               LOGGER.log(
                  Level.WARNING,
                  "No Rules available for the Policy. RuleId : {0} Data: {1}, Policy Id: {2}",
                  new Object[]{editRuleID, editRuleData.getOriginal(), policyID}
               );
               ruleEditor.apply(updatedRules, rule);
               return updatedRules;
            }
         }
      );
   }

   private void protectionPolicyRuleListReplace(
      WAFAgentException.WAFAgentErrorCode agentErrorCode,
      DataFormat ruleData,
      CheckedBiFunction<Collection<DataFormat>, DataFormat, Collection<DataFormat>> ruleListReplacer
   ) throws WAFAgentException {
      Collection<DataFormat> portalProtectionPolicies = this.protectionPolicyRuleListUpdate(
         agentErrorCode, this.configStore.getPortalProtectionPolicy(), ruleData, ruleListReplacer
      );
      this.portal.setPortalProtectionPolicy(this.getProtectionPolicy(portalProtectionPolicies));
      this.configStore.storePortalProtectionPolicy(portalProtectionPolicies);
      Collection<DataFormat> appProtectionPolicies = this.protectionPolicyRuleListUpdate(
         agentErrorCode, this.configStore.getAppProtectionPolicy(), ruleData, ruleListReplacer
      );
      this.app.setAppProtectionPolicy(this.getProtectionPolicy(appProtectionPolicies));
      this.configStore.storeAppProtectionPolicy(appProtectionPolicies);
      Collection<DataFormat> apiProtectionPolicies = this.protectionPolicyRuleListUpdate(
         agentErrorCode, this.configStore.getAPIProtectionPolicy(), ruleData, ruleListReplacer
      );
      this.app.setAPIProtectionPolicy(this.getProtectionPolicy(apiProtectionPolicies));
      this.configStore.storeAPIProtectionPolicy(apiProtectionPolicies);
   }

   private Collection<DataFormat> protectionPolicyRuleListUpdate(
      WAFAgentException.WAFAgentErrorCode agentErrorCode,
      DataFormatIterator cachedPoliciesIterator,
      DataFormat ruleData,
      CheckedBiFunction<Collection<DataFormat>, DataFormat, Collection<DataFormat>> ruleListReplacer
   ) throws WAFAgentException {
      try {
         Collection<DataFormat> updatedPolicies = new ArrayList<>();
         long policyId = WAFCommonUtil.toLong(ruleData.get("POLICY_AUTO_ID"));
         if (cachedPoliciesIterator != null) {
            while (cachedPoliciesIterator.hasNext()) {
               DataFormat cachedPolicyData = cachedPoliciesIterator.next();
               if (WAFCommonUtil.toLong(cachedPolicyData.get("POLICY_AUTO_ID")) == policyId) {
                  Collection<DataFormat> cachedRules = cachedPolicyData.getAllChildAsFormat("RULE");
                  Collection<DataFormat> rules = ruleListReplacer.apply(cachedRules, ruleData);
                  cachedPolicyData.putChildViaFormat("RULE", rules);
                  updatedPolicies.add(cachedPolicyData);
                  cachedPoliciesIterator.forEachRemaining(updatedPolicies::add);
                  break;
               }

               updatedPolicies.add(cachedPolicyData);
            }
         }

         return updatedPolicies;
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Polic Rule Notification failed. Data: {0}, Exception: {1}", new Object[]{ruleData.getOriginal(), var11.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.RULE_NOTIFICATION_FAILED, var11);
      }
   }

   private WAFProtectionPolicyStore getProtectionPolicy(Collection<DataFormat> protectionPolcyDataCollection) throws WAFAgentException {
      WAFProtectionPolicyStore portalProtectionPolicyStore = new WAFProtectionPolicyStore();
      portalProtectionPolicyStore.add(protectionPolcyDataCollection);
      return portalProtectionPolicyStore;
   }

   @Override
   public void addAppUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      WAFUserThreatActor userThreatActor = new WAFUserThreatActor(userThreatActorData);
      WAFUserThreatActorMap userThreatActorMap = this.getAppUserThreatActor();
      if (userThreatActorMap == null) {
         userThreatActorMap = new WAFUserThreatActorMap();
      }

      userThreatActorMap.add(userThreatActor);
      this.putAppUserThreatActor(userThreatActorMap);
   }

   @Override
   public void updateAppUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      WAFUserThreatActor userThreatActor = new WAFUserThreatActor(userThreatActorData);
      WAFUserThreatActorMap userThreatActorMap = this.getAppUserThreatActor();
      if (userThreatActorMap == null) {
         LOGGER.log(Level.SEVERE, "User threat actor is null so cannot update");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.USER_THREAT_ACTOR_MODIFY_FAILED);
      } else {
         userThreatActorMap.update(userThreatActor);
         this.putAppUserThreatActor(userThreatActorMap);
      }
   }

   @Override
   public void removeAppUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      WAFUserThreatActor userThreatActor = new WAFUserThreatActor(userThreatActorData);
      WAFUserThreatActorMap userThreatActorMap = this.getAppUserThreatActor();
      if (userThreatActorMap == null) {
         LOGGER.log(Level.SEVERE, "user threat actor is null so cannot delete");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.USER_THREAT_ACTOR_DELETE_FAILED);
      } else {
         userThreatActorMap.remove(userThreatActor);
         this.putAppUserThreatActor(userThreatActorMap);
      }
   }

   private void putAppUserThreatActor(WAFUserThreatActorMap userThreatActorMap) throws WAFAgentException {
      if (this.app != null) {
         this.app.setAppUserThreatActorMap(userThreatActorMap);
      }

      Map<Long, WAFUserThreatActor> map = userThreatActorMap.getUserThreatActorMap();
      if (map == null) {
         map = new HashMap<>();
      }

      this.configStore.storeAppUserThreatActor(DataFormatUtil.toDataCollection(map, this.configStore.getFormatter()));
   }

   @Override
   public void addPortalIPGroup(DataFormat data) throws WAFAgentException {
      WAFIPGroup ipGroup = new WAFIPGroup(data);
      Map<Long, WAFIPGroup> ipGroupMap = this.getPortalIPGroup();
      if (ipGroupMap == null) {
         ipGroupMap = new HashMap<>();
      } else if (ipGroupMap.containsKey(ipGroup.getIPGroupID())) {
         LOGGER.log(Level.SEVERE, "Cannot add; portal ip group already exist. Configuration Name: {0}", ipGroup.getName());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_IP_GROUP_ADD_FAILED);
      }

      ipGroupMap.put(ipGroup.getIPGroupID(), ipGroup);
      this.putPortalIPGroup(ipGroupMap);
   }

   @Override
   public void removePortalIPGroup(DataFormat data) throws WAFAgentException {
      String ipGroupName = data.getString("NAME");
      long ipGroupId = WAFCommonUtil.toLong(data.get("IP_GROUP_ID"));
      Map<Long, WAFIPGroup> ipGroupMap = this.getPortalIPGroup();
      if (ipGroupMap == null) {
         LOGGER.log(Level.SEVERE, "Cannot delete portal ip group as portal ip-group is not available. Configuration Name: {0}", ipGroupName);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_IP_GROUP_DELETE_FAILED);
      } else {
         WAFIPGroup storedIPGroup = ipGroupMap.get(ipGroupId);
         if (storedIPGroup == null) {
            LOGGER.log(Level.SEVERE, "Cannot delete portal ip-group, as could not find portal ip-group to be deleted. Configuration Name: {0}", ipGroupName);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_IP_GROUP_DELETE_FAILED);
         } else {
            ipGroupMap.remove(ipGroupId);
            this.putPortalIPGroup(ipGroupMap);
         }
      }
   }

   @Override
   public void updatePortalIPGroup(DataFormat data) throws WAFAgentException {
      String ipGroupName = data.getString("NAME");
      long ipGroupId = WAFCommonUtil.toLong(data.get("IP_GROUP_ID"));
      Map<Long, WAFIPGroup> ipGroupMap = this.getPortalIPGroup();
      if (ipGroupMap == null) {
         LOGGER.log(Level.SEVERE, "Cannot update portal ip group as portal ip-group is not available. Configuration Name: {0}", ipGroupName);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_IP_GROUP_UPDATE_FAILED);
      } else {
         WAFIPGroup storedIPGroup = ipGroupMap.get(ipGroupId);
         if (storedIPGroup == null) {
            LOGGER.log(Level.SEVERE, "Cannot update portal ip-group, as could not find portal ip-group to be update. Configuration Name: {0}", ipGroupName);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_IP_GROUP_UPDATE_FAILED);
         } else {
            storedIPGroup.update(data);
            this.putPortalIPGroup(ipGroupMap);
         }
      }
   }

   @Override
   public void addPortalIPConfig(DataFormat ipConfigData) throws WAFAgentException {
      WAFIP ip = new WAFIP(ipConfigData);
      long ipGroupId = ip.getGroupID();
      Map<Long, WAFIPGroup> ipGroupMap = this.getPortalIPGroup();
      if (ipGroupMap == null) {
         LOGGER.log(Level.SEVERE, "Cannot find the portal ip group {0}", ipGroupId);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_IP_CONFIG_ADD_FAILED);
      } else {
         WAFIPGroup storedIPGroup = ipGroupMap.get(ipGroupId);
         if (storedIPGroup == null) {
            LOGGER.log(Level.SEVERE, "Cannot find the portal ip group {0}", ipGroupId);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_IP_CONFIG_ADD_FAILED);
         } else {
            storedIPGroup.add(ip);
            this.putPortalIPGroup(ipGroupMap);
         }
      }
   }

   @Override
   public void removePortalIPConfig(DataFormat ipConfigData) throws WAFAgentException {
      WAFIP ip = new WAFIP(ipConfigData);
      long ipGroupId = ip.getGroupID();
      Map<Long, WAFIPGroup> ipGroupMap = this.getPortalIPGroup();
      if (ipGroupMap == null) {
         LOGGER.log(Level.SEVERE, "Cannot find the portal ip group {0}", ipGroupId);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_IP_CONFIG_ADD_FAILED);
      } else {
         WAFIPGroup storedIPGroup = ipGroupMap.get(ipGroupId);
         if (storedIPGroup == null) {
            LOGGER.log(Level.SEVERE, "Cannot find the portal ip group {0}", ipGroupId);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_IP_CONFIG_ADD_FAILED);
         } else {
            storedIPGroup.remove(ip);
            this.putPortalIPGroup(ipGroupMap);
         }
      }
   }

   private void putPortalIPGroup(Map<Long, WAFIPGroup> ipGroupMap) throws WAFAgentException {
      if (this.portal != null) {
         this.portal.setPortalIPGroupMap(ipGroupMap);
      }

      this.configStore.storePortalIPGroup(DataFormatUtil.toDataCollection(ipGroupMap, this.configStore.getFormatter()));
   }

   @Override
   public void addPortalLocation(DataFormat portalLocationData) throws WAFAgentException {
      Map<String, WAFLocation> portalLocationMap = this.getPortalLocation();
      if (portalLocationMap == null) {
         portalLocationMap = new HashMap<>();
      }

      int type = WAFCommonUtil.toInt(portalLocationData.get("TYPE"));
      WAFLocation location = null;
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

      if (portalLocationMap.containsKey(location.getName())) {
         LOGGER.log(Level.SEVERE, "Cannot add; portal location already exist. Portal Location Name: {0}", location.getName());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_LOCATION_ADD_FAILED);
      } else {
         portalLocationMap.put(location.getName(), location);
         this.putPortalLocation(portalLocationMap);
      }
   }

   @Override
   public void updatePortalLocation(DataFormat portalLocationData) throws WAFAgentException {
      Map<String, WAFLocation> portalLocationMap = this.getPortalLocation();
      if (portalLocationMap == null) {
         LOGGER.log(
            Level.SEVERE, "Cannot update portal location as portal location is not available. Portal Location Name: {0}", portalLocationData.get("NAME")
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_LOCATION_UPDATE_FAILED);
      } else {
         int type = WAFCommonUtil.toInt(portalLocationData.get("TYPE"));
         WAFLocation location = null;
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

         if (!portalLocationMap.containsKey(location.getName())) {
            LOGGER.log(Level.SEVERE, "Cannot Update; portal location is not exist. Portal Location Name: {0}", location.getName());
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_LOCATION_UPDATE_FAILED);
         } else {
            portalLocationMap.put(location.getName(), location);
            this.putPortalLocation(portalLocationMap);
         }
      }
   }

   @Override
   public void removePortalLocation(DataFormat portalLocationData) throws WAFAgentException {
      String name = portalLocationData.getString("NAME");
      Map<String, WAFLocation> portalLocationMap = this.getPortalLocation();
      if (portalLocationMap == null) {
         LOGGER.log(
            Level.SEVERE, "Cannot Delete portal location as portal location is not available. Portal Location Name: {0}", portalLocationData.get("NAME")
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_LOCATION_DELETE_FAILED);
      } else if (!portalLocationMap.containsKey(name)) {
         LOGGER.log(Level.SEVERE, "Cannot Delete portal location is not exist. Portal Location Name: {0}", name);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_LOCATION_UPDATE_FAILED);
      } else {
         portalLocationMap.remove(name);
         this.putPortalLocation(portalLocationMap);
      }
   }

   private void putPortalLocation(Map<String, WAFLocation> location) throws WAFAgentException {
      if (this.portal != null) {
         this.portal.setPortalLocation(location);
      }

      this.configStore.storePortalLocation(DataFormatUtil.toDataCollection(location, this.configStore.getFormatter()));
   }

   @Override
   public void addPortalUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      WAFUserThreatActor userThreatActor = new WAFUserThreatActor(userThreatActorData);
      WAFUserThreatActorMap userThreatActorMap = this.getPortalUserThreatActor();
      if (userThreatActorMap == null) {
         userThreatActorMap = new WAFUserThreatActorMap();
      }

      userThreatActorMap.add(userThreatActor);
      this.putPortalUserThreatActor(userThreatActorMap);
   }

   @Override
   public void updatePortalUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      WAFUserThreatActor userThreatActor = new WAFUserThreatActor(userThreatActorData);
      WAFUserThreatActorMap userThreatActorMap = this.getPortalUserThreatActor();
      if (userThreatActorMap == null) {
         LOGGER.log(Level.SEVERE, "Portal User threat actor is null so cannot update");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.USER_THREAT_ACTOR_MODIFY_FAILED);
      } else {
         userThreatActorMap.update(userThreatActor);
         this.putPortalUserThreatActor(userThreatActorMap);
      }
   }

   @Override
   public void removePortalUserThreatActor(DataFormat userThreatActorData) throws WAFAgentException {
      WAFUserThreatActor userThreatActor = new WAFUserThreatActor(userThreatActorData);
      WAFUserThreatActorMap userThreatActorMap = this.getPortalUserThreatActor();
      if (userThreatActorMap == null) {
         LOGGER.log(Level.SEVERE, "Portal user threat actor is null so cannot delete");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.USER_THREAT_ACTOR_DELETE_FAILED);
      } else {
         userThreatActorMap.remove(userThreatActor);
         this.putPortalUserThreatActor(userThreatActorMap);
      }
   }

   private void putPortalUserThreatActor(WAFUserThreatActorMap userThreatActorMap) throws WAFAgentException {
      if (this.portal != null) {
         this.portal.setPortalUserThreatActorMap(userThreatActorMap);
      }

      Map<Long, WAFUserThreatActor> map = userThreatActorMap.getUserThreatActorMap();
      if (map == null) {
         map = new HashMap<>();
      }

      this.configStore.storePortalUserThreatActor(DataFormatUtil.toDataCollection(map, this.configStore.getFormatter()));
   }

   private boolean isLocalCache() {
      return this.configStore == this.localCacheStore;
   }
}
