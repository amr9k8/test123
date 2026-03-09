package com.zoho.waf.agent;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Expiry;
import com.zoho.waf.agent.attack.LiveAttackQueue;
import com.zoho.waf.agent.attack_indicators.AttackIndicatorList;
import com.zoho.waf.agent.attack_indicators.GetAttackIndicatorList;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.http.api.record.APIAccessRecord;
import com.zoho.waf.agent.http.api.record.APIAccessRecordNotifier;
import com.zoho.waf.agent.instrumentation.WAFJavaInstrumentation;
import com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil;
import com.zoho.waf.agent.ip.WAFInboundLoadBalancerIPGet;
import com.zoho.waf.agent.listener.ConfigType;
import com.zoho.waf.agent.listener.ConfigurationListenerManager;
import com.zoho.waf.agent.stats.WAFAgentStats;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.agent.tip.Indicators;
import com.zoho.waf.agent.tip.TIPAgent;
import com.zoho.waf.agent.tip.TIPAgentException;
import com.zoho.waf.agent.trace.TraceIDGenerator;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.auth.AuthenticationProvider;
import com.zoho.waf.api.auth.AuthenticationProviderRegistry;
import com.zoho.waf.api.auth.AuthorizationProvider;
import com.zoho.waf.api.auth.AuthorizationProviderRegistry;
import com.zoho.waf.api.captcha.Captcha;
import com.zoho.waf.api.captcha.CaptchaProvider;
import com.zoho.waf.api.http.WAFAppHttpAPICookie;
import com.zoho.waf.api.http.WAFAppHttpAPIParam;
import com.zoho.waf.api.http.WAFAppHttpAPIRequestHeader;
import com.zoho.waf.api.ma.AntiMalwareClientProvider;
import com.zoho.waf.api.ma.zohomalware.ZohoMalwareConfiguration;
import com.zoho.waf.api.resourceaccess.ResourceAccessNotifier;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.api.util.AppAPIUtil;
import com.zoho.waf.core.attack.taint.AttackTaintTracker;
import com.zoho.waf.core.event.WAFEventQueue;
import com.zoho.waf.core.event.transfer.WAFOrgEventTransferAPI;
import com.zoho.waf.core.event.transfer.WAFOrgEventTransferAPIRegistry;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.core.util.CoreFileUtil;
import com.zoho.waf.lib.urlconnection.WAFProxyServer;
import com.zoho.waf.pii.PIIConstants;
import com.zoho.waf.pii.PIIException;
import com.zoho.waf.pii.detector.PIIDetector;
import com.zoho.waf.pii.detector.PIIDetectorFactory;
import com.zoho.waf.plugin.spring.SpringUtil;
import com.zoho.waf.util.HashUtil;
import com.zoho.waf.util.IPUtil;
import com.zoho.waf.util.NetworkUtil;
import com.zoho.waf.util.RandomUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.cache.CacheManager;
import com.zoho.waf.util.constant.AgentConfigurationConstant;
import com.zoho.waf.util.constant.AppConfigurationConstant;
import com.zoho.waf.util.constant.AppConstant;
import com.zoho.waf.util.constant.ControlMessageConstant;
import com.zoho.waf.util.error.GeneralErrorCode;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import com.zoho.waf.util.format.JSONDataFormat;
import com.zoho.waf.util.function.CheckedConsumer;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.net.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import org.roaringbitmap.longlong.Roaring64NavigableMap;

public class WAFAgentProxy {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentProxy.class.getName());
   private static WAFAgentProxy agentProxy;
   private WAFAgentConfiguration agentConfig;
   private WAFPortal wafPortal;
   private WAFApp wafApp;
   private WAFAgent wafAgent;
   private WAFAgentMilestone wafAgentMilestone;
   private String wafServerHost;
   private WAFAgentPackageRegistry agentPackageRegistry;
   private boolean isInitialised = false;
   private Roaring64NavigableMap inboundLoadBalancerIps;
   private WAFRemoteConfigurationManager remoteConfigurationManager;
   private boolean isRemoteConfigManagerInitialized;
   private WAFConfigurationManager configurationManager;
   private WAFLocalCacheStore localCacheStore;
   private int agentSchedulerPoolSize;
   private final WAFAgentScheduler agentScheduler = new WAFAgentScheduler();
   private boolean isInstrumentationEnabled;
   private boolean isAttackIndicatorListsEnabled;
   private boolean apiDiscoveryEnabled;
   private Pattern apiDiscoveryIdRegex;
   private Pattern apiDiscoveryResourceRegex;
   private List<String> apiDiscoveryFeatureList;
   private boolean apiResourceAccessDiscoveryEnabled;
   private Boolean apiSecurityEnabled = false;
   private boolean headerValidationEnabled;
   private boolean cookieValidationEnabled;
   private boolean bodyValidationEnabled = true;
   private boolean remoteIpSwitchEnabled;
   private boolean trustedIpCheckEnabled;
   private boolean inboundLoadBalancerIPFetchEnabled;
   private String remoteIPHeader;
   private boolean apiHttpRequestExtraHeaderAllow;
   private boolean apiHttpResponseCSPReportURIEnabled;
   private String apiHttpResponseCSPReportURI;
   private boolean apiHttpUploadFileHashEnabled;
   private String captchaDimensions;
   private String captchaSecretKey;
   private String fileUploadStore;
   private String[] authenticationProvider;
   private String[] authorizationProvider;
   private boolean packageCACertsDiscoveryEnabled;
   private boolean packageWAFMilestoneDiscoveryEnabled;
   private boolean apiHttpUploadFileWAFParserEnabled;
   private String apiHttpUploadFileHashAlgorithm;
   private String clientIDName;
   private String apiHttpRequestCharacterEncoding;
   private String apiHttpResponseCharacterEncoding;
   private List<String> apiHttpRequestParamSecretNames;
   private List<String> apiHttpRequestHeaderSecretNames;
   private List<String> apiHttpResponseHeaderSecretNames;
   private Map<String, AttackIndicatorList> attackIndicatorLists;
   private String agentConfigLocation;
   private String agentLocalCacheStore;
   private AgentAuthenticator agentAuthenticator;
   private boolean agentStatsEnabled;
   private boolean apiAccessStatsEnabled;
   private WAFAgentStats agentStats;
   private boolean isDefaultProtectionPolicyEnabled = true;
   private boolean piiDetectionEnabled;
   private PIIDetectorFactory piiDetectorFactory;
   private PIIDetector piiDetector;
   private String avServer;
   private AntiMalwareClientProvider amwClientProvider;
   private boolean dependencyEvidenceNotifierEnabled;
   private int eventQueueSize;
   private List<WAFOrgEventTransferAPI> eventQueueTransferAPIs;
   private WAFEventQueue eventQueue;
   private boolean isEventQueueEnabled;
   private boolean isLiveAttackEnabled = false;
   private int liveAttackQueueSize;
   private LiveAttackQueue liveAttackQueue;
   private ZohoMalwareConfiguration malwareConfig;
   private boolean attackTaintTrackerEnabled;
   private AttackTaintTracker attackTaintTracker;
   private boolean isTIPAgentEnable;
   private boolean isMonitorMaliciousRefererEnable;
   private boolean isMonitorMaliciousRemoteIPEnable;
   private WAFAgentHeartBeat heartBeat;
   private boolean pushInprogress = false;
   private TraceIDGenerator traceId;
   private boolean isAPIAccessRecordEnable;
   private APIAccessRecord apiAccessRecord;
   private List<WAFProxyServer> proxyServerList;
   private Cache<Long, Long> notifiedAttacks;
   private Properties sfProperties;
   private Boolean isStatsFineLogEnabled;
   private final Object heartBeatLockObj = new Object();

   public WAFAgentProxy(WAFAgentConfiguration agentConfig) throws WAFAgentException {
      if (agentProxy != null) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_ALREADY_INITIALIZED);
      } else {
         this.agentConfig = agentConfig;
         this.wafPortal = new WAFPortal(agentConfig.getPortalID());
         this.wafApp = new WAFApp(agentConfig.getAppName());
         this.wafAgent = this.newWAFAgent();
         this.wafAgentMilestone = this.initWAFAgentMilestone();
         this.wafServerHost = agentConfig.getWAFServerHost();
         this.agentConfigLocation = agentConfig.getAgentConfigLocation();
         this.agentLocalCacheStore = agentConfig.getAgentConfigCache();
         this.localCacheStore = new WAFLocalCacheStore(this);
         this.configurationManager = this.newConfigurationManager(agentConfig.getWAFConfigSource());
         this.initAgentAuthenticator();
         agentProxy = this;
         this.initRuleEngine();
         this.loadConfiguration();
         this.initialize();
      }
   }

   private WAFConfigurationManager newConfigurationManager(AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE configSource) throws WAFAgentException {
      if (configSource != null && AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE.REMOTE.equals(configSource)) {
         this.remoteConfigurationManager = this.newRemoteConfigurationManager(this.localCacheStore);
         return this.remoteConfigurationManager;
      } else if (this.hasServer()) {
         WAFLocalRemoteConfigurationManager wafLocalRemoteConfigurationManager = new WAFLocalRemoteConfigurationManager(
            this, this.newLocalConfigurationManager(), this.newRemoteConfigurationManager(this.localCacheStore)
         );
         this.remoteConfigurationManager = wafLocalRemoteConfigurationManager.getRemoteConfigurationManager();
         return wafLocalRemoteConfigurationManager;
      } else {
         return this.newLocalConfigurationManager();
      }
   }

   protected WAFLocalConfigurationManager newLocalConfigurationManager() throws WAFAgentException {
      return new WAFLocalConfigurationManager(this);
   }

   protected WAFRemoteConfigurationManager newRemoteConfigurationManager(WAFLocalCacheStore localCacheStore) throws WAFAgentException {
      return new WAFRemoteConfigurationManager(this, localCacheStore);
   }

   private WAFAgent newWAFAgent() {
      String agentIP = NetworkUtil.getAppServerIP();
      int agentPort = this.agentConfig.getAgentPort() != -1 ? this.agentConfig.getAgentPort() : 8080;
      String agentId = agentIP + "[" + agentPort + "]";
      String user = System.getProperty("user.name", "sas");
      return new WAFAgent(agentId, user, agentIP, agentPort);
   }

   protected WAFAgentMilestone initWAFAgentMilestone() {
      return new WAFAgentMilestone();
   }

   public WAFAgentPackageRegistry getAgentPackageRegistry() {
      return this.agentPackageRegistry;
   }

   private void loadConfiguration() throws WAFAgentException {
      this.configurationManager.initialize();
      this.setIsRemoteConfigManagerInitialized();
      this.wafPortal = this.configurationManager.getWAFPortal();
      if (this.wafPortal == null) {
         LOGGER.log(Level.SEVERE, "No portal configuration present");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED);
      } else {
         this.wafApp = this.configurationManager.getWAFApp();
         if (this.wafApp == null) {
            LOGGER.log(Level.SEVERE, "No app configuration present");
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED);
         } else {
            this.wafAgent = this.configurationManager.getWAFAgent();
            if (this.wafAgent == null) {
               LOGGER.log(Level.SEVERE, "No agent configuration present");
               throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED);
            }
         }
      }
   }

   private void setIsRemoteConfigManagerInitialized() {
      if (this.configurationManager instanceof WAFRemoteConfigurationManager
         || this.configurationManager instanceof WAFLocalRemoteConfigurationManager
            && ((WAFLocalRemoteConfigurationManager)this.configurationManager).isRemoteConfigManagerInitialized()) {
         this.isRemoteConfigManagerInitialized = true;
      }
   }

   private void initialize() throws WAFAgentException {
      this.cleanUp();
      this.initAgentPackageRegistry();
      this.initAgentStats();
      this.initStartupTasks();
      if (this.isRemoteConfigManagerInitialized) {
         this.loadInstrumentation();
         this.initStartupTasksOnServerConfiguration();
         this.initScheduleTasks();
      }

      this.initPIIDetection();
      this.initMalwareConfiguration();
      this.initTraceId();
      this.isInitialised = true;
   }

   private void initMalwareConfiguration() {
      if (this.avServer != null) {
         String host = this.avServer.substring(0, this.avServer.indexOf(58));
         int port = WAFCommonUtil.toInt(this.avServer.substring(this.avServer.indexOf(58) + 1));
         if (this.malwareConfig == null || !host.equals(this.malwareConfig.getHost()) || this.malwareConfig.getPort() != port) {
            this.malwareConfig = new ZohoMalwareConfiguration(host, port);
         }
      }
   }

   protected void initAttackIndicatorList() throws WAFAgentException {
      if (this.isAttackIndicatorListsEnabled) {
         try {
            GetAttackIndicatorList serverCall = new GetAttackIndicatorList(agentProxy);
            JSONArray attackIndicatorListData = serverCall.getDataCollection();
            if (this.attackIndicatorLists == null) {
               this.attackIndicatorLists = new HashMap<>();
            }

            if (attackIndicatorListData != null) {
               Iterator<Object> itr = attackIndicatorListData.iterator();

               while (itr.hasNext()) {
                  AttackIndicatorList attackIndicatorList = new AttackIndicatorList(new JSONDataFormat((JSONObject)itr.next()));
                  this.attackIndicatorLists.put(attackIndicatorList.getType(), attackIndicatorList);
               }
            }
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, "Exception occured while fetching Attack Indicators List", (Throwable)var5);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.ATTACK_INDICATOR_LISTS_INITIALIZATION_FAILED, var5);
         }
      }
   }

   protected void initPIIDetection() throws WAFAgentException {
      if (this.isApiDiscoveryEnabled() && this.isPIIDetectionEnabled()) {
         this.initPIIDetector();
      }
   }

   private void initPIIDetector() throws WAFAgentException {
      try {
         PIIDetectorFactory piiDetectorFactory = this.getPIIDetectorFactory();
         this.piiDetector = piiDetectorFactory.getDetector(Arrays.asList(PIIConstants.DetectionType.REGEX, PIIConstants.DetectionType.ZLABPII));
      } catch (PIIException var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while initializing PII Detector");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PII_DETECTION_INITIALIZATION_FAILED, var2);
      }
   }

   public PIIDetectorFactory getPIIDetectorFactory() throws PIIException {
      if (this.piiDetectorFactory == null) {
         this.piiDetectorFactory = PIIDetectorFactory.createFactoryInstance();
      }

      return this.piiDetectorFactory;
   }

   protected boolean hasServer() {
      String serverHost = this.agentConfig.getWAFServerHost();
      return WAFCommonUtil.isValid(serverHost);
   }

   protected void initAgentAuthenticator() throws WAFAgentException {
      this.agentAuthenticator = this.agentConfig.getAgentAuthenticator();
   }

   public Pattern getWAFAppRegex(String regexName) {
      return this.wafApp.getAppRegex(regexName);
   }

   public Pattern getWAFPortalRegex(String regexName) {
      return this.wafPortal.getPortalRegex(regexName);
   }

   protected void initScheduleTasks() throws WAFAgentException {
      this.initDiscoveredAppAPISenderScheduleTask();
      this.initAPIResourceAccessDiscoveryScheduleTask();
      this.initStatsPublisher();
      this.initAgentDependencyNotifier(this);
      this.iniHeartBeatScheduler();
      this.initAPIAccessRecordScheduleTask();
   }

   protected void initStartupTasks() throws WAFAgentException {
      this.initEventQueueStartupTask();
   }

   protected void initStartupTasksOnServerConfiguration() throws WAFAgentException {
      this.initAgentPackageSender();
      this.initInboundLoadBalancerIPs();
      this.initLiveAttackQueueStartupTask();
   }

   protected void reInitSchedulers() throws WAFAgentException {
      this.initEventQueueStartupTask();
      this.initLiveAttackQueueStartupTask();
      this.initDiscoveredAppAPISenderScheduleTask();
      this.initAPIResourceAccessDiscoveryScheduleTask();
      this.initStatsPublisher();
      this.initPIIDetection();
      this.initMalwareConfiguration();
      this.initAgentStats();
      this.initAPIAccessRecordScheduleTask();
   }

   public void reIniHeartBeatScheduler(long delayTime, boolean immediateCall) throws WAFAgentException {
      this.reInitAgentScheduleTask("waf_agent_heart_beat", true, () -> {
         return new HeartBeatScheduler(this, this.localCacheStore, delayTime + RandomUtil.getRandomNumber(0, 10) * 1000, immediateCall);
      });
   }

   public void iniHeartBeatScheduler() throws WAFAgentException {
      this.initAgentScheduleTask("waf_agent_heart_beat", true, () -> {
         return new HeartBeatScheduler(this, this.localCacheStore, 300000L, false);
      });
   }

   private void reInitAgentScheduleTask(String taskName, boolean taskEnableStatus, Supplier<? extends WAFAgentScheduleTask> taskInstanceSupplier) throws WAFAgentException {
      if (taskEnableStatus) {
         if (!this.agentScheduler.isScheduled(taskName)) {
            WAFAgentScheduleTask agentScheduleTask = taskInstanceSupplier.get();
            this.agentScheduler.scheduleTask(agentScheduleTask);
         } else {
            this.agentScheduler.reStartTask(taskName, taskInstanceSupplier.get());
         }
      } else if (this.agentScheduler.isScheduled(taskName)) {
         this.agentScheduler.stopTask(taskName);
      }
   }

   private void initDiscoveredAppAPISenderScheduleTask() throws WAFAgentException {
      this.initAgentScheduleTask("waf_api_discovery_notifier", this.isApiDiscoveryEnabled(), () -> {
         return new DiscoveredAppAPISenderScheduleTask(this, this.getWAFApp());
      });
   }

   private void initAPIResourceAccessDiscoveryScheduleTask() throws WAFAgentException {
      this.initAgentScheduleTask("waf_api_resacc_notifier", this.isAPIResourceAccessDiscoveryEnabled(), () -> {
         return new ResourceAccessNotifier("waf_api_resacc_notifier", 300000L, this, this.getWAFApp());
      });
   }

   private void initAPIAccessRecordScheduleTask() throws WAFAgentException {
      this.initAgentScheduleTask("waf_api_access_record", this.isAPIAccessRecordEnable(), () -> {
         return new APIAccessRecordNotifier(this, this.localCacheStore, this.getWAFApp());
      });
   }

   private void initStatsPublisher() throws WAFAgentException {
      this.initAgentScheduleTask(
         "waf_stats_publisher",
         this.isAgentStatsEnabled(),
         () -> {
            return new WAFAgentPeriodicScheduleTask("waf_stats_publisher", 300000L) {
               @Override
               protected void process() {
                  if (WAFAgentProxy.this.agentStats != null) {
                     try {
                        if (WAFAgentProxy.this.agentStats.hasStats()) {
                           WAFServerAgentStatsPublisher agentStatsPublisher = new WAFServerAgentStatsPublisher(
                              WAFAgentProxy.agentProxy, WAFAgentProxy.this.agentStats
                           );
                           agentStatsPublisher.send();
                        }
                     } catch (Throwable var5) {
                        WAFAgentProxy.LOGGER.log(Level.SEVERE, "Http API Stats publish failed.", var5);
                     } finally {
                        WAFAgentProxy.this.agentStats.logMetric();
                     }
                  }
               }
            };
         }
      );
   }

   private void initAgentScheduleTask(String taskName, boolean taskEnableStatus, Supplier<? extends WAFAgentScheduleTask> taskInstanceSupplier) throws WAFAgentException {
      if (taskEnableStatus) {
         if (!this.agentScheduler.isScheduled(taskName)) {
            WAFAgentScheduleTask agentScheduleTask = taskInstanceSupplier.get();
            this.agentScheduler.scheduleTask(agentScheduleTask);
         } else {
            this.agentScheduler.startTask(taskName);
         }
      } else if (this.agentScheduler.isScheduled(taskName)) {
         this.agentScheduler.stopTask(taskName);
      }
   }

   private void initEventQueueStartupTask() throws WAFAgentException {
      this.initAgentScheduleTask("agent_event_queue", this.isEventQueueEnabled(), () -> {
         return new WAFAgentFixedDelayScheduleTask("agent_event_queue") {
            @Override
            protected void process() {
               try {
                  WAFAgentProxy.this.eventQueue.run();
               } catch (Exception var2) {
                  WAFAgentProxy.LOGGER.log(Level.SEVERE, "WAF Agent Queue Initialization failed. Exception: {0}", var2.getMessage());
               }
            }
         };
      });
   }

   private void initLiveAttackQueueStartupTask() throws WAFAgentException {
      this.initAgentScheduleTask("agent_live_attack_queue", this.isLiveAttackEnabled(), () -> {
         return new WAFAgentFixedDelayScheduleTask("agent_live_attack_queue") {
            @Override
            protected void process() {
               try {
                  WAFAgentProxy.this.liveAttackQueue.run();
               } catch (Exception var2) {
                  WAFAgentProxy.LOGGER.log(Level.SEVERE, "WAF Agent Live attack Queue Initialization failed. Exception: {0}", var2.getMessage());
               }
            }
         };
      });
   }

   private void initAgentPackageSender() throws WAFAgentException {
      this.agentScheduler.scheduleTask(new WAFAgentFixedDelayScheduleTask("agent_package_sender") {
         @Override
         protected void process() {
            try {
               WAFAgentPackageNotifier agentPackageNotifier = new WAFAgentPackageNotifier(WAFAgentProxy.agentProxy, WAFAgentProxy.this.localCacheStore);
               agentPackageNotifier.send();
            } catch (Exception var2) {
               WAFAgentProxy.LOGGER.log(Level.SEVERE, "WAF Agent packages info notify failed. Exception: {0}", var2.getMessage());
            }
         }
      });
   }

   private void initAgentDependencyNotifier(WAFAgentProxy agentProxy) throws WAFAgentException {
      if (this.isDependencyEvidenceNotifierEnabled()) {
         WAFAgentDependencyEvidenceNotifier.getPackageListfromLocalCacheStore(this.localCacheStore);
         this.initAgentScheduleTask("waf_agent_dependency_evidence_notifier", this.isDependencyEvidenceNotifierEnabled(), () -> {
            return new WAFAgentPeriodicScheduleTask("waf_agent_dependency_evidence_notifier", 300000L) {
               @Override
               protected void process() {
                  WAFAgentDependencyEvidenceNotifier wafAgentDependencyEvidenceNotifier = new WAFAgentDependencyEvidenceNotifier(agentProxy);
                  wafAgentDependencyEvidenceNotifier.sendEvidence();
               }
            };
         });
      }
   }

   private void initAgentPackageRegistry() throws WAFAgentException {
      this.agentPackageRegistry = new WAFAgentPackageRegistry();
      WAFAgentCACerts agentCACerts = new WAFAgentCACerts();
      this.agentPackageRegistry.addPackage(agentCACerts);
   }

   private void initAgentStats() throws WAFAgentException {
      if (this.isAgentStatsEnabled()) {
         if (this.agentStats == null) {
            this.agentStats = new WAFAgentStats(this);
         } else {
            this.agentStats.updateLogLevel();
         }
      } else {
         this.agentStats = null;
      }
   }

   protected void loadAuthProviders() throws WAFAgentException {
      if (this.getAuthorizationProviders() != null) {
         for (String authorizationProviderImpl : this.getAuthorizationProviders()) {
            try {
               Class<AuthorizationProvider> authorizationProviderImplClass = (Class<AuthorizationProvider>)Class.forName(authorizationProviderImpl);
               Constructor<AuthorizationProvider> constructor = authorizationProviderImplClass.getDeclaredConstructor();
               AuthorizationProvider authProvider = constructor.newInstance();
               AuthorizationProviderRegistry.addAuthorizationProvider(authProvider);
            } catch (Exception var9) {
               LOGGER.log(Level.SEVERE, "Exception occurred while registering authorization provider {0} ", var9.getMessage());
               throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_AUTH_PROVIDER_INITIALIZATION_FAILED, var9);
            }
         }
      }

      if (this.getAuthenticationProviders() != null) {
         for (String authenticationProvider : this.getAuthenticationProviders()) {
            try {
               Class<AuthenticationProvider> authenticationProviderImplClass = (Class<AuthenticationProvider>)Class.forName(authenticationProvider);
               Constructor<AuthenticationProvider> constructor = authenticationProviderImplClass.getDeclaredConstructor();
               AuthenticationProvider authProvider = constructor.newInstance();
               AuthenticationProviderRegistry.addAuthenticationProvider(authProvider);
            } catch (Exception var8) {
               LOGGER.log(Level.SEVERE, "Exception occurred while registering authentication provider {0} ", var8.getMessage());
               throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_AUTH_PROVIDER_INITIALIZATION_FAILED, var8);
            }
         }
      }
   }

   protected void initInboundLoadBalancerIPs() throws WAFAgentException {
      if (this.isInboundLoadBalancerIPFetchEnabled()) {
         this.fetchInboundLoadBalancerIPsFromServer();
      }
   }

   private void fetchInboundLoadBalancerIPsFromServer() throws WAFAgentException {
      InputStream inStream = null;

      try {
         WAFInboundLoadBalancerIPGet serverCall = new WAFInboundLoadBalancerIPGet(agentProxy);
         inStream = serverCall.getDataAsStream();
         if (inStream == null) {
            LOGGER.log(Level.SEVERE, "Trusted IPs fetched is null");
         } else {
            if (this.inboundLoadBalancerIps == null) {
               this.inboundLoadBalancerIps = new Roaring64NavigableMap();
            }

            this.inboundLoadBalancerIps.deserialize(new DataInputStream(inStream));
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured while fetching Inbound Load-Balancer IP", (Throwable)var10);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.INBOUND_LOAD_BALANCER_IP_FETCH_FAILED, var10);
      } finally {
         if (inStream != null) {
            try {
               inStream.close();
            } catch (IOException var9) {
               LOGGER.log(Level.WARNING, "Exception while closing LoadBalncer IPs input-stream", (Throwable)var9);
            }
         }
      }
   }

   protected void initConfigurationContext() throws WAFAgentException {
      this.setBooleanConfig("app.api.discovery.enable", enable -> {
         this.apiDiscoveryEnabled = enable;
      });
      this.setPatternConfig("api.discovery.id.regex", AppConfigurationConstant.API_DISCOVERY_ID_REGEX_DV, value -> {
         this.apiDiscoveryIdRegex = value;
      });
      this.setPatternConfig("api.discovery.resource.regex", AppConfigurationConstant.API_DISCOVERY_RESOURCE_REGEX_DV, value -> {
         this.apiDiscoveryResourceRegex = value;
      });
      this.setListConfig("api.discovery.feature.list", AppConfigurationConstant.API_DISCOVERY_FEATURE_LIST_DV, value -> {
         this.apiDiscoveryFeatureList = value;
      });
      this.setBooleanConfig("app.api.resourceaccess.discovery.enable", enable -> {
         this.apiResourceAccessDiscoveryEnabled = enable;
      });
      this.setBooleanConfig("instrumentation.enable", enable -> {
         this.isInstrumentationEnabled = enable;
      });
      this.setBooleanConfig("dependency.evidence.notifier.enable", enable -> {
         this.dependencyEvidenceNotifierEnabled = enable;
      });
      this.setBooleanConfig("api.security.enable", false, enable -> {
         this.apiSecurityEnabled = enable;
      });
      this.setBooleanConfig("inbound.load.balancer.ip.fetch.enable", enable -> {
         this.inboundLoadBalancerIPFetchEnabled = enable;
      });
      this.setBooleanConfig("inbound.load.balancer.ip.check", enable -> {
         this.trustedIpCheckEnabled = enable;
      });
      this.setBooleanConfig("remote.ip.switch", true, enable -> {
         this.remoteIpSwitchEnabled = enable;
      });
      this.setStringConfig("remote.ip.header.name", "LB_SSL_REMOTE_IP", value -> {
         this.remoteIPHeader = value;
      });
      this.setStringConfig("CAPTCHA_IMAGE_DIMENSIONS", value -> {
         this.captchaDimensions = value;
      });
      this.setStringConfig("CAPTCHA_SECRET_KEY", value -> {
         this.captchaSecretKey = value;
      });
      this.setStringConfig("waf.client.id.name", value -> {
         this.clientIDName = value;
      });
      WAFConfiguration authenticationConfig = this.getConfiguration("authentication.providers");
      if (authenticationConfig != null) {
         this.authenticationProvider = authenticationConfig.getValue().split(",");
      }

      WAFConfiguration authorizationConfig = this.getConfiguration("authorization.providers");
      if (authorizationConfig != null) {
         this.authorizationProvider = authorizationConfig.getValue().split(",");
      }

      WAFConfiguration fileUploadStoreConfig = this.getConfiguration("file.upload.store");
      if (fileUploadStoreConfig != null && !fileUploadStoreConfig.getValue().equalsIgnoreCase("temp")) {
         this.fileUploadStore = fileUploadStoreConfig.getValue();
      } else {
         this.fileUploadStore = CoreFileUtil.getWAFFileUploadTempDirectory().getPath();
      }

      this.setBooleanConfig("package.wafmilestone.discovery.enable", true, enable -> {
         this.packageWAFMilestoneDiscoveryEnabled = enable;
      });
      this.setBooleanConfig("package.cacerts.discovery.enable", false, enable -> {
         this.packageCACertsDiscoveryEnabled = enable;
      });
      this.setBooleanConfig("api.http.request.extraheader.allow", enable -> {
         this.apiHttpRequestExtraHeaderAllow = enable;
      });
      this.setBooleanConfig("api.http.upload.file.parser.waf.enable", enable -> {
         this.apiHttpUploadFileWAFParserEnabled = enable;
      });
      this.setBooleanConfig("api.http.response.csp.reporturi.enable", true, enable -> {
         this.apiHttpResponseCSPReportURIEnabled = enable;
      });
      this.setStringConfig("api.http.response.csp.reporturi", "https://logsapi.localzoho.com/csplog", str -> {
         this.apiHttpResponseCSPReportURI = str;
      });
      this.setBooleanConfig("api.http.upload.file.hash.enable", true, enable -> {
         this.apiHttpUploadFileHashEnabled = enable;
      });
      this.setStringConfig(
         "api.http.upload.file.hash.algorithm", AppConfigurationConstant.API_HTTP_UPLOAD_FILE_HASH_ALOG_DV, this::setApiHttpUploadFileHashAlgorithm
      );
      this.setStringConfig("api.http.request.character.encoding", AppConfigurationConstant.API_HTTP_REQUEST_CHARACTER_ENCODING_DEFAULT, str -> {
         this.apiHttpRequestCharacterEncoding = str;
      });
      this.setStringConfig("api.http.response.character.encoding", AppConfigurationConstant.API_HTTP_RESPONSE_CHARACTER_ENCODING_DEFAULT, str -> {
         this.apiHttpResponseCharacterEncoding = str;
      });
      this.setListConfig("api.http.request.param.secretnames", list -> {
         this.apiHttpRequestParamSecretNames = list;
      });
      WAFConfiguration apiHttpRequestHeaderSecretNames = this.getConfiguration("api.http.request.header.secretnames");
      if (apiHttpRequestHeaderSecretNames != null && apiHttpRequestHeaderSecretNames.getValue() != null) {
         List<String> list = new ArrayList<>();
         list.addAll(StringUtil.splitToList(',', apiHttpRequestHeaderSecretNames.getValue()));
         list.addAll(AppConfigurationConstant.API_HTTP_REQUEST_HEADER_SECRETNAMES_DV);
         this.apiHttpRequestHeaderSecretNames = list;
      } else {
         this.apiHttpRequestHeaderSecretNames = AppConfigurationConstant.API_HTTP_REQUEST_HEADER_SECRETNAMES_DV;
      }

      this.setListConfig("api.http.response.header.secretnames", list -> {
         this.apiHttpResponseHeaderSecretNames = list;
      });
      this.setBooleanConfig("api.http.request.header.validation.enable", enable -> {
         this.headerValidationEnabled = enable;
      });
      this.setBooleanConfig("api.http.request.cookie.validation.enable", enable -> {
         this.cookieValidationEnabled = enable;
      });
      this.setBooleanConfig("api.http.request.body.validation.enable", true, enable -> {
         this.bodyValidationEnabled = enable;
      });
      this.setBooleanConfig("enable.attack.indicator.lists", enable -> {
         this.isAttackIndicatorListsEnabled = enable;
      });
      this.setBooleanConfig("enable.agent.stats", false, enable -> {
         this.agentStatsEnabled = enable;
      });
      this.setBooleanConfig("enable.api.access.stats", enable -> {
         this.apiAccessStatsEnabled = enable;
      });
      this.setBooleanConfig("default.protection.policy.enable", true, enable -> {
         this.isDefaultProtectionPolicyEnabled = enable;
      });
      this.setBooleanConfig("pii.detection.enable", enable -> {
         this.piiDetectionEnabled = enable;
      });
      this.setStringConfig("antivirus.server", str -> {
         this.avServer = str;
      });
      this.setIntegerConfig("event.queue.size", 2000, integer -> {
         this.eventQueueSize = integer;
      });
      this.setBooleanConfig("event.queue.enable", true, enable -> {
         this.isEventQueueEnabled = enable;
      });
      this.initEventQueue();
      this.setIntegerConfig("live.attack.queue.size", 200, integer -> {
         this.liveAttackQueueSize = integer;
      });
      this.initLiveAttack();
      this.setBooleanConfig("attack.taint.tracker.enable", bool -> {
         this.attackTaintTrackerEnabled = bool;
      });
      WAFConfiguration attackTaintTrackerClassConfig = this.getConfiguration("api.http.request.header.secretnames");
      if (attackTaintTrackerClassConfig != null && attackTaintTrackerClassConfig.getValue() != null) {
         String attackTaintTrackerClass = attackTaintTrackerClassConfig.getValue();

         try {
            this.attackTaintTracker = (AttackTaintTracker)Class.forName(attackTaintTrackerClass).getDeclaredConstructor().newInstance();
         } catch (ReflectiveOperationException var8) {
            LOGGER.log(Level.SEVERE, "Attack Taint Tracker instantiate failed. Class Name: {0}", attackTaintTrackerClass);
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED, var8);
         }
      }

      this.setBooleanConfig("monitor.malicious.referer.enable", enable -> {
         this.isMonitorMaliciousRefererEnable = enable;
      });
      this.setBooleanConfig("monitor.malicious.remote.ip.enable", enable -> {
         this.isMonitorMaliciousRemoteIPEnable = enable;
      });
      this.setBooleanConfig("tip.agent.enable", enable -> {
         this.isTIPAgentEnable = enable;
      });
      this.setBooleanConfig("api.access.record.enable", enable -> {
         this.isAPIAccessRecordEnable = enable;
      });
      this.setBooleanConfig("enable.agent.stats.fine.log", null, enable -> {
         this.isStatsFineLogEnabled = enable;
      });
      this.updateStatsFineLogProperty();
      this.initTIPAgent();
      this.initAgentScheduler();
      this.initAPIAccessRecord();
   }

   private void initTIPAgent() throws WAFAgentException {
      if (this.isTIPAgentEnable()) {
         try {
            TIPAgent.init(Indicators.IPV4, Indicators.IPV6, Indicators.TOR_IPV4, Indicators.TOR_IPV6, Indicators.DOMAIN, Indicators.URL);
            LOGGER.log(Level.INFO, "TIP Agent Initialization Successful");
         } catch (TIPAgentException | WAFAgentException var2) {
            LOGGER.log(Level.SEVERE, "Unable to init TIP Agent {0}", var2.getMessage());
         }
      }
   }

   private void initAPIAccessRecord() {
      if (this.isAPIAccessRecordEnable) {
         this.apiAccessRecord = new APIAccessRecord(this.localCacheStore);
      }
   }

   private void initEventQueue() throws WAFAgentException {
      if (this.isEventQueueEnabled()) {
         WAFConfiguration eventQueueTransferAPIListAsString = this.getConfiguration("event.queue.transfer.apis");
         if (eventQueueTransferAPIListAsString == null) {
            this.eventQueueTransferAPIs = this.getDefaultEventQueueTransferAPIs();
         } else {
            List<String> eventQueueTransferAPIList = StringUtil.splitToList(',', eventQueueTransferAPIListAsString.getValue());
            List<WAFOrgEventTransferAPI> eventQueueTransferAPIs = new ArrayList<>(eventQueueTransferAPIList.size());

            for (String eventQueueTransferAPIName : eventQueueTransferAPIList) {
               WAFOrgEventTransferAPI eventQueueTransferAPI = WAFOrgEventTransferAPIRegistry.getOrgEventTransferAPI(eventQueueTransferAPIName);
               if (eventQueueTransferAPI == null) {
                  LOGGER.log(Level.SEVERE, "No transfer API registered for name: {0}", eventQueueTransferAPIName);
                  throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.EVENT_QUEUE_INITIALISATION_FAILED);
               }

               eventQueueTransferAPIs.add(eventQueueTransferAPI);
            }

            this.eventQueueTransferAPIs = eventQueueTransferAPIs;
         }

         if (this.eventQueue != null) {
            this.eventQueue.populateTransferApis(this.eventQueueTransferAPIs);
         } else {
            this.eventQueue = WAFEventQueue.getInstance(this.getEventQueueSize(), this.eventQueueTransferAPIs);
         }

         this.eventQueue.setQueueEnable(this.isEventQueueEnabled());
      } else {
         if (this.eventQueue != null) {
            this.eventQueue.setQueueEnable(this.isEventQueueEnabled());
         }

         this.eventQueue = null;
      }
   }

   protected List<WAFOrgEventTransferAPI> getDefaultEventQueueTransferAPIs() throws WAFAgentException {
      return AppConfigurationConstant.EVENT_QUEUE_TRANSFER_APIS_DV;
   }

   private void initLiveAttack() {
      if (this.isLiveAttackEnabled()) {
         if (this.liveAttackQueue != null) {
            return;
         }

         this.liveAttackQueue = new LiveAttackQueue(this, this.getLiveAttackQueueSize());
         this.liveAttackQueue.setQueueEnable(this.isLiveAttackEnabled());
         this.notifiedAttacks = CacheManager.createCacheWithCustomExpiry("notified-attacks", new Expiry<Long, Long>() {
            public long expireAfterCreate(Long key, Long expiryTime, long currentTime) {
               long duration = expiryTime - System.currentTimeMillis();
               return Long.signum(duration) == 1 ? TimeUnit.MILLISECONDS.toNanos(duration) : 0L;
            }

            public long expireAfterUpdate(Long key, Long value, long currentTime, long currentDuration) {
               return currentDuration;
            }

            public long expireAfterRead(Long key, Long value, long currentTime, long currentDuration) {
               return currentDuration;
            }

            // $VF: synthetic method
            // $VF: bridge method
            public long expireAfterRead(Object var1, Object var2, long var3, long var5) {
               return this.expireAfterRead((Long)var1, (Long)var2, var3, var5);
            }

            // $VF: synthetic method
            // $VF: bridge method
            public long expireAfterUpdate(Object var1, Object var2, long var3, long var5) {
               return this.expireAfterUpdate((Long)var1, (Long)var2, var3, var5);
            }

            // $VF: synthetic method
            // $VF: bridge method
            public long expireAfterCreate(Object var1, Object var2, long var3) {
               return this.expireAfterCreate((Long)var1, (Long)var2, var3);
            }
         });
      } else {
         if (this.liveAttackQueue != null) {
            this.liveAttackQueue.setQueueEnable(this.isLiveAttackEnabled());
         }

         this.liveAttackQueue = null;
         this.notifiedAttacks = null;
      }
   }

   private void initAgentScheduler() {
      WAFConfiguration agentSchedulerPoolSizeConfig = this.getConfiguration("agent.scheduler.poolsize");
      if (agentSchedulerPoolSizeConfig != null) {
         this.agentSchedulerPoolSize = Integer.parseInt(agentSchedulerPoolSizeConfig.getValue());
         this.agentScheduler.setPoolSize(this.agentSchedulerPoolSize);
      } else {
         this.agentScheduler.setDefaultPoolSize();
      }
   }

   private void setBooleanConfig(String configName, CheckedConsumer<Boolean, GeneralException> consumer) throws WAFAgentException {
      this.setBooleanConfig(configName, false, consumer);
   }

   private void setBooleanConfig(String configName, Boolean defaultValue, CheckedConsumer<Boolean, GeneralException> consumer) throws WAFAgentException {
      try {
         WAFConfiguration config = this.getConfiguration(configName);
         if (config != null) {
            Boolean bool = WAFCommonUtil.toBoolean(config.getValue());
            consumer.accept(bool);
         } else {
            consumer.accept(defaultValue);
         }
      } catch (GeneralException var6) {
         LOGGER.log(Level.SEVERE, "Configuration initialization failed. Config Name: {0}", configName);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.CONFIGURATION_INITIALISATION_FAILED, var6);
      }
   }

   private void setIntegerConfig(String configName, Consumer<Integer> consumer) {
      this.setIntegerConfig(configName, null, consumer);
   }

   private void setIntegerConfig(String configName, Integer defaultValue, Consumer<Integer> consumer) {
      WAFConfiguration config = this.getConfiguration(configName);
      if (config != null) {
         Integer integer = WAFCommonUtil.toInt(config.getValue());
         consumer.accept(integer);
      } else {
         consumer.accept(defaultValue);
      }
   }

   private void setStringConfig(String configName, CheckedConsumer<String, GeneralException> consumer) throws WAFAgentException {
      this.setStringConfig(configName, null, consumer);
   }

   private void setStringConfig(String configName, String defaultValue, CheckedConsumer<String, GeneralException> consumer) throws WAFAgentException {
      try {
         WAFConfiguration config = this.getConfiguration(configName);
         if (config != null && config.getValue() != null) {
            String str = config.getValue();
            consumer.accept(str);
         } else {
            consumer.accept(defaultValue);
         }
      } catch (GeneralException var6) {
         LOGGER.log(Level.SEVERE, "Configuration initialization failed. Config Name: {0}", configName);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.CONFIGURATION_INITIALISATION_FAILED, var6);
      }
   }

   private void setPatternConfig(String configName, Pattern defaultValue, CheckedConsumer<Pattern, GeneralException> consumer) throws WAFAgentException {
      try {
         WAFConfiguration config = this.getConfiguration(configName);
         if (config != null && config.getValue() != null) {
            String str = config.getValue();
            consumer.accept(Pattern.compile(str));
         } else {
            consumer.accept(defaultValue);
         }
      } catch (GeneralException var6) {
         LOGGER.log(Level.SEVERE, "Configuration initialization failed. Config Name: {0}", configName);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.CONFIGURATION_INITIALISATION_FAILED, var6);
      }
   }

   private void setListConfig(String configName, Consumer<List<String>> consumer) {
      this.setListConfig(configName, null, consumer);
   }

   private void setListConfig(String configName, List<String> defaultValue, Consumer<List<String>> consumer) {
      WAFConfiguration config = this.getConfiguration(configName);
      if (config != null && config.getValue() != null) {
         List<String> list = StringUtil.splitToList(',', config.getValue());
         consumer.accept(list);
      } else {
         consumer.accept(defaultValue);
      }
   }

   private WAFConfiguration getConfiguration(String configName) {
      WAFConfiguration config = null;
      WAFApp wafApp = this.getWAFApp();
      if (wafApp.getConfiguration() != null) {
         config = wafApp.getConfiguration(configName);
      }

      if (config == null && this.wafPortal.getConfiguration() != null) {
         config = this.wafPortal.getConfiguration(configName);
      }

      return config;
   }

   private void cleanUp() {
      cleanTempFilesFromWAFDirectory();
   }

   public static void cleanTempFilesFromWAFDirectory() {
      File fileUploadDir = CoreFileUtil.getWAFFileUploadTempDirectory();
      long clearedFilesSize = 0L;
      if (fileUploadDir.exists()) {
         List<String> clearedFiles = new ArrayList<>();
         List<String> unClearedDirs = new ArrayList<>();

         for (File tempFile : fileUploadDir.listFiles()) {
            StringBuilder strBuilder = new StringBuilder("Name: ");
            strBuilder.append(tempFile.getName());
            strBuilder.append(", lastModificationTime: ");
            strBuilder.append(new Date(tempFile.lastModified()));
            strBuilder.append(", size (bytes): ");
            strBuilder.append(tempFile.length());
            if (tempFile.isFile()) {
               clearedFiles.add(strBuilder.toString());
               clearedFilesSize += tempFile.length();
               tempFile.delete();
            } else {
               unClearedDirs.add(strBuilder.toString());
            }
         }

         LOGGER.log(Level.INFO, "Cleared files in temp directory during server startup: {0}", new Object[]{clearedFiles});
         LOGGER.log(Level.INFO, "Uncleared directories in temp directory during server start up: {0}", new Object[]{unClearedDirs});
      }

      LOGGER.log(
         Level.INFO,
         "File upload directory: {0}, IsExists: {1}, ClearedTempFilesSize: {2} bytes",
         new Object[]{fileUploadDir, fileUploadDir.exists(), clearedFilesSize}
      );
   }

   protected void loadInstrumentation() throws WAFAgentException {
      if (this.isInstrumentationEnabled() && WAFCommonUtil.isWAFInstrumentLoaded()) {
         Collection<WAFJavaInstrumentation> javaInstrumentations = this.getWAFApp().getJavaInstrumentationConfigs();
         if (javaInstrumentations != null) {
            for (WAFJavaInstrumentation javaInstrumentation : javaInstrumentations) {
               WAFInstrumentUtil.loadJavaInstrumentationConfig(javaInstrumentation);
            }
         }
      }
   }

   public Object handleWAFScopedUrl(AppConstant.AGENT_SCOPED_URLS agenturl, String data) {
      return this.handleWAFScopedUrl(agenturl, data, null);
   }

   public Object handleWAFScopedUrl(AppConstant.AGENT_SCOPED_URLS agenturl, String data, String serviceName) {
      switch (agenturl) {
         case NOTIFICATION_URL:
            if (!this.wafApp.getName().equals(serviceName)) {
               LOGGER.log(Level.SEVERE, "Service name mismatched. AppName:{0}. Request param service:{1}", new Object[]{this.wafApp.getName(), serviceName});
               return null;
            }

            if (data != null && this.wafApp.getName().equals(serviceName) && this.handleNotification(data)) {
               return true;
            }
            break;
         case LEARNED_APP_API_URL:
            if (this.getWAFApp().getAppAPIConfiguration() != null && this.isApiDiscoveryEnabled()) {
               return AppAPIUtil.toJSONArray(this.getWAFApp().getAppAPIConfiguration());
            }
         case CAPTCHA_URL:
            Captcha captcha = CaptchaProvider.getCaptchaFromCache(data);
            if (captcha != null) {
               return captcha.getCaptchaProvider().getCaptchaImage(data);
            }
            break;
         case FETCHING_APP_API_URL:
            return SpringUtil.getAllAPIsInXML();
         case CLEAR_LOCAL_CACHE:
            if (serviceName != null && !this.wafApp.getName().equals(serviceName)) {
               LOGGER.log(Level.SEVERE, "Service name mismatched. AppName:{0}. Request param service:{1}", new Object[]{this.wafApp.getName(), serviceName});
               return null;
            }

            if (this.localCacheStore != null) {
               this.localCacheStore.clearLocalCache();
            }

            return true;
      }

      return null;
   }

   public boolean handleNotification(String config) {
      boolean var2;
      try {
         this.pushInprogress = true;
         if (config == null) {
            return false;
         }

         if (this.isRemoteConfigManagerInitialized) {
            return ConfigurationListenerManager.parseDataToNotify(config);
         }

         LOGGER.log(Level.WARNING, "Cannot handle config notification as remote configuration manager is not initialized");
         var2 = false;
      } finally {
         this.pushInprogress = false;
      }

      return var2;
   }

   protected void initNotificationListeners() {
      ConfigurationListenerManager.addListener(ConfigType.APP_CONFIG_ADD, this::appConfigAddNotification);
      ConfigurationListenerManager.addListener(ConfigType.APP_CONFIG_MODIFY, this::appConfigModifyNotification);
      ConfigurationListenerManager.addListener(ConfigType.APP_CONFIG_DELETE, this::appConfigDeleteNotification);
      ConfigurationListenerManager.addListener(ConfigType.APP_PROTECTION, (configType, data) -> {
         this.configurationManager.updateAppProtection(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_DEFAULT_REQ_HEADER_ADD, (configType, data) -> {
         this.configurationManager.addAppDefaultReqHeader(new WAFAppHttpAPIRequestHeader(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_DEFAULT_REQ_HEADER_MODIFY, (configType, data) -> {
         this.configurationManager.updateAppDefaultReqHeader(new WAFAppHttpAPIRequestHeader(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_DEFAULT_REQ_HEADER_DELETE, (configType, data) -> {
         this.configurationManager.removeAppDefaultReqHeader(new WAFAppHttpAPIRequestHeader(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_DEFAULT_PARAM_ADD, (configType, data) -> {
         this.configurationManager.addAppDefaultParam(new WAFAppHttpAPIParam(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_DEFAULT_PARAM_MODIFY, (configType, data) -> {
         this.configurationManager.updateAppDefaultParam(new WAFAppHttpAPIParam(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_DEFAULT_PARAM_DELETE, (configType, data) -> {
         this.configurationManager.removeAppDefaultParam(new WAFAppHttpAPIParam(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_DEFAULT_COOKIE_ADD, (configType, data) -> {
         this.configurationManager.addAppDefaultCookie(new WAFAppHttpAPICookie(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_DEFAULT_COOKIE_MODIFY, (configType, data) -> {
         this.configurationManager.updateAppDefaultCookie(new WAFAppHttpAPICookie(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_DEFAULT_COOKIE_DELETE, (configType, data) -> {
         this.configurationManager.removeAppDefaultCookie(new WAFAppHttpAPICookie(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_API_PROTECTION_ADD, (configType, data) -> {
         this.configurationManager.addAppApiProtection(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_API_PROTECTION_MODIFY, (configType, data) -> {
         this.configurationManager.updateAppApiProtection(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_API_PROTECTION_DELETE, (configType, data) -> {
         this.configurationManager.removeAppApiProtection(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.API_ADD, (configType, data) -> {
         this.configurationManager.addAppAPI(WAFAppAPI.getInstance(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.API_MODIFY, (configType, data) -> {
         this.configurationManager.updateAppAPI(WAFAppAPI.getInstance(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.API_DELETE, (configType, data) -> {
         this.configurationManager.removeAppAPI(WAFAppAPI.getInstance(this.getWAFApp(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.POLICY_ADD, (configType, data) -> {
         this.configurationManager.addPolicy(new WAFProtectionPolicy(WAFAgentRuleEngineManager.getInstance(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.POLICY_MODIFY, (configType, data) -> {
         this.configurationManager.updatePolicy(new WAFProtectionPolicy(WAFAgentRuleEngineManager.getInstance(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.POLICY_DELETE, (configType, data) -> {
         this.configurationManager.removePolicy(new WAFProtectionPolicy(WAFAgentRuleEngineManager.getInstance(), new JSONDataFormat(data)));
      });
      ConfigurationListenerManager.addListener(ConfigType.RULE_ADD, (configType, data) -> {
         this.configurationManager.addPolicyRule(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.RULE_MODIFY, (configType, data) -> {
         this.configurationManager.updatePolicyRule(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.RULE_DELETE, (configType, data) -> {
         this.configurationManager.removePolicyRule(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PROTECTION_POLICY_ADD, (configType, data) -> {
         this.configurationManager.addProtectionPolicy(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PROTECTION_POLICY_MODIFY, (configType, data) -> {
         this.configurationManager.updateProtectionPolicy(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PROTECTION_POLICY_DELETE, (configType, data) -> {
         this.configurationManager.removeProtectionPolicy(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PROTECTION_POLICY_RULE_ADD, (configType, data) -> {
         this.configurationManager.addProtectionPolicyRule(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PROTECTION_POLICY_RULE_MODIFY, (configType, data) -> {
         this.configurationManager.updateProtectionPolicyRule(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PROTECTION_POLICY_RULE_DELETE, (configType, data) -> {
         this.configurationManager.removeProtectionPolicyRule(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_USER_THREAT_ACTOR_ADD, (configType, data) -> {
         this.configurationManager.addAppUserThreatActor(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_USER_THREAT_ACTOR_MODIFY, (configType, data) -> {
         this.configurationManager.updateAppUserThreatActor(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.APP_USER_THREAT_ACTOR_DELETE, (configType, data) -> {
         this.configurationManager.removeAppUserThreatActor(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_IP_GROUP_ADD, (configType, data) -> {
         this.configurationManager.addPortalIPGroup(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_IP_GROUP_MODIFY, (configType, data) -> {
         this.configurationManager.updatePortalIPGroup(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_IP_GROUP_DELETE, (configType, data) -> {
         this.configurationManager.removePortalIPGroup(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_IP_CONFIG_ADD, (configType, data) -> {
         this.configurationManager.addPortalIPConfig(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_IP_CONFIG_MODIFY, (configType, data) -> {
         this.configurationManager.updatePortalIPConfig(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_IP_CONFIG_DELETE, (configType, data) -> {
         this.configurationManager.removePortalIPConfig(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_USER_THREAT_ACTOR_ADD, (configType, data) -> {
         this.configurationManager.addPortalUserThreatActor(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_USER_THREAT_ACTOR_MODIFY, (configType, data) -> {
         this.configurationManager.updatePortalUserThreatActor(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_USER_THREAT_ACTOR_DELETE, (configType, data) -> {
         this.configurationManager.removePortalUserThreatActor(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_CONFIG_ADD, this::portalConfigAddNotification);
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_CONFIG_MODIFY, this::portalConfigModifyNotification);
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_CONFIG_DELETE, this::portalConfigDeleteNotification);
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_LOCATION_ADD, (configType, data) -> {
         this.configurationManager.addPortalLocation(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_LOCATION_MODIFY, (configType, data) -> {
         this.configurationManager.updatePortalLocation(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.PORTAL_LOCATION_DELETE, (configType, data) -> {
         this.configurationManager.removePortalLocation(new JSONDataFormat(data));
      });
      ConfigurationListenerManager.addListener(ConfigType.CONTROL_MESSAGE, this::executeControlMessage);
   }

   private void appConfigAddNotification(ConfigType configType, JSONObject data) throws GeneralException {
      WAFConfiguration appConfiguration = new WAFConfiguration(new JSONDataFormat(data));
      this.configurationManager.addAppConfiguration(appConfiguration);
      this.initConfigurationContext();
      this.reInitSchedulers();
   }

   private void appConfigModifyNotification(ConfigType configType, JSONObject data) throws GeneralException {
      WAFConfiguration appConfiguration = new WAFConfiguration(new JSONDataFormat(data));
      this.configurationManager.updateAppConfiguration(appConfiguration);
      this.initConfigurationContext();
      this.reInitSchedulers();
   }

   private void appConfigDeleteNotification(ConfigType configType, JSONObject data) throws GeneralException {
      WAFConfiguration appConfiguration = new WAFConfiguration(new JSONDataFormat(data));
      this.configurationManager.removeAppConfiguration(appConfiguration);
      this.initConfigurationContext();
      this.reInitSchedulers();
   }

   private void portalConfigAddNotification(ConfigType configType, JSONObject data) throws GeneralException {
      WAFConfiguration portalConfiguration = new WAFConfiguration(new JSONDataFormat(data));
      this.configurationManager.addPortalConfiguration(portalConfiguration);
      this.initConfigurationContext();
      this.reInitSchedulers();
   }

   private void portalConfigModifyNotification(ConfigType configType, JSONObject data) throws GeneralException {
      WAFConfiguration portalConfiguration = new WAFConfiguration(new JSONDataFormat(data));
      this.configurationManager.updatePortalConfiguration(portalConfiguration);
      this.initConfigurationContext();
      this.reInitSchedulers();
   }

   private void portalConfigDeleteNotification(ConfigType configType, JSONObject data) throws GeneralException {
      WAFConfiguration portalConfiguration = new WAFConfiguration(new JSONDataFormat(data));
      this.configurationManager.removePortalConfiguration(portalConfiguration);
      this.initConfigurationContext();
      this.reInitSchedulers();
   }

   public boolean executeControlMessage(ConfigType configType, JSONObject jsonDataFormat) throws WAFAgentException {
      String commandStr = jsonDataFormat.getString("command");
      boolean status = true;
      ControlMessageConstant.ControlMessage message = WAFCommonUtil.getEnum(ControlMessageConstant.ControlMessage.class, commandStr);
      if (message == null) {
         return false;
      } else {
         switch (message) {
            case CLEAR_LOCAL_CACHE:
               if (this.localCacheStore != null) {
                  this.localCacheStore.clearLocalCache();
                  LOGGER.log(Level.SEVERE, "LOCALCACHE has been cleared successfully");
               }
               break;
            case INSTANT_SYNC:
               this.updateRetry(0);
               this.reIniHeartBeatScheduler(0L, true);
         }

         return status;
      }
   }

   private void updateRetry(int i) throws WAFAgentException {
      if (this.heartBeat.getRetry() != i) {
         this.heartBeat.setRetry(i);
         DataFormat heartBeatData = this.heartBeat.getData(FormatFactory.JSON);
         this.localCacheStore.storeHeartBeat(heartBeatData);
         LOGGER.log(Level.SEVERE, "Retry has been updated as {0}", this.heartBeat.getRetry());
      }
   }

   private void initRuleEngine() throws WAFAgentException {
      try {
         WAFAgentRuleEngineManager.init(this);
      } catch (RuleException var2) {
         LOGGER.log(Level.SEVERE, "Rule Engine Manager cannot be Initialized");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED, var2);
      }
   }

   private void initTraceId() throws WAFAgentException {
      if (this.traceId == null) {
         this.traceId = new TraceIDGenerator(this.wafAgent);
      }
   }

   public String getWAFServerHost() {
      return this.wafServerHost;
   }

   public WAFPortal getWAFPortal() {
      return this.wafPortal;
   }

   public TraceIDGenerator getTraceIdGenerator() {
      return this.traceId;
   }

   public APIAccessRecord getAPIRecord() {
      return this.apiAccessRecord;
   }

   void setWAFApp(WAFApp wafApp) {
      this.wafApp = wafApp;
   }

   void setWAFPortal(WAFPortal wafPortal) {
      this.wafPortal = wafPortal;
   }

   public WAFApp getWAFApp() {
      return this.wafApp;
   }

   public WAFAgent getWAFAgent() {
      return this.wafAgent;
   }

   public WAFAgentMilestone getWAFAgentMilestone() {
      return this.wafAgentMilestone;
   }

   public boolean isApiDiscoveryEnabled() {
      return this.apiDiscoveryEnabled;
   }

   public Pattern getAPIDiscoveryIDRegex() {
      return this.apiDiscoveryIdRegex;
   }

   public Pattern getAPIDiscoveryResourceRegex() {
      return this.apiDiscoveryResourceRegex;
   }

   public List<String> getAPIDiscoveryFeatureList() {
      return this.apiDiscoveryFeatureList;
   }

   public boolean isEnabledAPISecurity() {
      return this.apiSecurityEnabled;
   }

   public boolean isHeaderValidationEnabled() {
      return this.headerValidationEnabled;
   }

   public boolean isCookieValidationEnabled() {
      return this.cookieValidationEnabled;
   }

   public boolean isBodyValidationEnabled() {
      return this.bodyValidationEnabled;
   }

   public boolean isInitialised() {
      return this.isInitialised;
   }

   public boolean isApiHttpRequestExtraHeaderAllow() {
      return this.apiHttpRequestExtraHeaderAllow;
   }

   public boolean isInboundLoadBalancerIP(String ip) {
      if (!IPUtil.isValidIPv4(ip)) {
         LOGGER.log(Level.WARNING, "Remote address : {0} is not IPv4 Format", ip);
         return false;
      } else {
         Roaring64NavigableMap inboundLoadBalancerIps = this.getInBoundLoadBalancerIPs();
         return inboundLoadBalancerIps != null && inboundLoadBalancerIps.contains(IPUtil.ipToLong(ip));
      }
   }

   public String switchIP(String remoteIP, HttpAPIDefinition request) {
      if (this.isRemoteIPSwitchEnbled()) {
         boolean switchIP = true;
         if (this.isTrustedIPCheckEnabled() && !this.isInboundLoadBalancerIP(remoteIP)) {
            switchIP = false;
         }

         if (switchIP) {
            String[] originalRemoteIP = request.getParsedHeaderMap().get(this.getRemoteIPHeader().toLowerCase());
            if (originalRemoteIP != null) {
               return originalRemoteIP[0];
            }
         }
      }

      return remoteIP;
   }

   public String getCaptchaImageDimensions() {
      return this.captchaDimensions;
   }

   public String getCaptchaSecretKey() {
      return this.captchaSecretKey;
   }

   public WAFAppHttpAPIParam getDefaultParameter(String name) {
      return this.wafApp.getDefaultParameter(name);
   }

   public WAFAppHttpAPIRequestHeader getDefaultHeader(String name) {
      return this.wafApp.getDefaultRequestHeader(name);
   }

   public WAFAppHttpAPIRequestHeader getDefaultContentLengthHeader() {
      return this.wafApp.getDefaultContentLengthHeader();
   }

   public WAFAppHttpAPICookie getDefaultCookie(String name) {
      return this.wafApp.getDefaultCookie(name);
   }

   public boolean isApiHttpUploadFileWAFParserEnabled() {
      return this.apiHttpUploadFileWAFParserEnabled;
   }

   public String getAgentConfigLocation() {
      return this.agentConfigLocation;
   }

   public String getAgentLocalCacheStore() {
      return this.agentLocalCacheStore;
   }

   public boolean isPackageCACertsDiscoveryEnabled() {
      return this.packageCACertsDiscoveryEnabled;
   }

   public boolean isPackageWAFMilestoneDiscoveryEnabled() {
      return this.packageWAFMilestoneDiscoveryEnabled;
   }

   Roaring64NavigableMap getInBoundLoadBalancerIPs() {
      return this.inboundLoadBalancerIps;
   }

   String getRemoteIPHeader() {
      return this.remoteIPHeader;
   }

   boolean isTrustedIPCheckEnabled() {
      return this.trustedIpCheckEnabled;
   }

   public boolean isAPIResourceAccessDiscoveryEnabled() {
      return this.apiResourceAccessDiscoveryEnabled;
   }

   boolean isRemoteIPSwitchEnbled() {
      return this.remoteIpSwitchEnabled;
   }

   boolean isInstrumentationEnabled() {
      return this.isInstrumentationEnabled;
   }

   String[] getAuthorizationProviders() {
      return this.authorizationProvider;
   }

   String[] getAuthenticationProviders() {
      return this.authenticationProvider;
   }

   boolean isInboundLoadBalancerIPFetchEnabled() {
      return this.inboundLoadBalancerIPFetchEnabled;
   }

   public boolean isApiHttpResponseCSPReportURIEnabled() {
      return this.apiHttpResponseCSPReportURIEnabled;
   }

   public String getApiHttpResponseCSPReportURI() {
      return this.apiHttpResponseCSPReportURI;
   }

   public boolean isApiHttpUploadFileHashEnabled() {
      return this.apiHttpUploadFileHashEnabled;
   }

   public String getClientIdName() {
      return this.clientIDName;
   }

   void setApiHttpUploadFileHashAlgorithm(String apiHttpUploadFileHashAlgorithm) throws GeneralException {
      if (!HashUtil.HashType.isValid(apiHttpUploadFileHashAlgorithm)) {
         LOGGER.log(Level.SEVERE, "Invalid Encryption Algorithm {0}", apiHttpUploadFileHashAlgorithm);
         throw new GeneralException(GeneralErrorCode.INVALID_ENCRYPTION_ALGORITHM);
      } else {
         this.apiHttpUploadFileHashAlgorithm = apiHttpUploadFileHashAlgorithm;
      }
   }

   public AgentAuthenticator getAgentAuthenticator() {
      return this.agentAuthenticator;
   }

   public boolean isAPIAccessStatsEnabled() {
      return this.apiAccessStatsEnabled;
   }

   public boolean isAgentStatsEnabled() {
      return this.agentStatsEnabled;
   }

   public Level getStatsLogLevel() {
      return this.isStatsFineLogEnabled != null && this.isStatsFineLogEnabled ? Level.FINE : Level.INFO;
   }

   public boolean isDependencyEvidenceNotifierEnabled() {
      return this.dependencyEvidenceNotifierEnabled;
   }

   public WAFAgentStats getAgentStats() {
      return this.agentStats;
   }

   public WAFEventQueue getEventQueue() {
      return this.eventQueue;
   }

   public LiveAttackQueue getLiveAttackQueue() {
      return this.liveAttackQueue;
   }

   public static synchronized WAFAgentProxy getInstance(WAFAgentConfiguration agentConfig) throws WAFAgentException {
      if (agentProxy != null) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_ALREADY_INITIALIZED);
      } else {
         return new WAFAgentProxy(agentConfig);
      }
   }

   public static boolean isInstanceInitialised() {
      return agentProxy != null && agentProxy.isInitialised();
   }

   public static WAFAgentProxy getInstance() throws WAFAgentException {
      if (agentProxy != null && agentProxy.isInitialised()) {
         return agentProxy;
      } else {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_NOT_INITIALIZED);
      }
   }

   public String getApiHttpUploadFileHashAlgorithm() {
      return this.apiHttpUploadFileHashAlgorithm;
   }

   public List<String> getApiHttpRequestParamSecretNames() {
      return this.apiHttpRequestParamSecretNames;
   }

   public List<String> getApiHttpRequestHeaderSecretNames() {
      return this.apiHttpRequestHeaderSecretNames;
   }

   public String getApiHttpRequestCharacterEncoding() {
      return this.apiHttpRequestCharacterEncoding;
   }

   public String getApiHttpResponseCharacterEncoding() {
      return this.apiHttpResponseCharacterEncoding;
   }

   public List<String> getApiHttpResponseHeaderSecretNames() {
      return this.apiHttpResponseHeaderSecretNames;
   }

   public Map<String, AttackIndicatorList> getAttackIndicatorLists() {
      return this.attackIndicatorLists;
   }

   public boolean isAttackIndicatorListsEnabled() {
      return this.isAttackIndicatorListsEnabled;
   }

   public String getAVServer() {
      return this.avServer;
   }

   public void setAMWClient(AntiMalwareClientProvider provider) {
      this.amwClientProvider = provider;
   }

   public AntiMalwareClientProvider getAMWClientProvider() {
      return this.amwClientProvider;
   }

   public boolean isDefaultProtectionPolicyEnabled() {
      return this.isDefaultProtectionPolicyEnabled;
   }

   public boolean isPIIDetectionEnabled() {
      return this.piiDetectionEnabled;
   }

   public PIIDetector getPIIDetector() {
      return this.piiDetector;
   }

   private int getEventQueueSize() {
      return this.eventQueueSize;
   }

   private List<WAFOrgEventTransferAPI> getEventQueueTransferAPIs() {
      return this.eventQueueTransferAPIs;
   }

   private boolean isEventQueueEnabled() {
      return this.isEventQueueEnabled;
   }

   private int getLiveAttackQueueSize() {
      return this.liveAttackQueueSize;
   }

   public boolean isLiveAttackEnabled() {
      return this.isLiveAttackEnabled;
   }

   public ZohoMalwareConfiguration getZohoMalwareConfig() {
      return this.malwareConfig;
   }

   public boolean isAttackTaintEnabled() {
      return this.attackTaintTrackerEnabled;
   }

   public AttackTaintTracker getAttackTaintTracker() {
      return this.attackTaintTracker;
   }

   public boolean isTIPAgentEnable() {
      return this.isTIPAgentEnable;
   }

   public boolean isMonitorMaliciousRefererEnable() {
      return this.isMonitorMaliciousRefererEnable;
   }

   public boolean isMonitorMaliciousRemoteIPEnable() {
      return this.isMonitorMaliciousRemoteIPEnable;
   }

   public WAFUserThreatActor getUserThreatActor(long userID) {
      WAFUserThreatActor userThreatActor = this.wafApp.getUserThreatActor(userID);
      if (userThreatActor == null) {
         userThreatActor = this.wafPortal.getUserThreatActor(userID);
      }

      return userThreatActor;
   }

   public WAFAgentHeartBeat getHeartBeat() {
      return this.heartBeat;
   }

   public boolean isAPIAccessRecordEnable() {
      return this.isAPIAccessRecordEnable;
   }

   void initHeartBeat(DataFormat heartBeatData) {
      this.heartBeat = new WAFAgentHeartBeat(heartBeatData);
   }

   public Object getHeartBeatLockObj() {
      return this.heartBeatLockObj;
   }

   public boolean getIsPushActive() {
      return this.pushInprogress;
   }

   public void setHttpProxy(List<Proxy> proxies) {
      if (this.proxyServerList == null) {
         List<WAFProxyServer> list = new ArrayList<>();

         for (Proxy proxy : proxies) {
            WAFProxyServer proxyServer = new WAFProxyServer(proxy);
            list.add(proxyServer);
         }

         this.proxyServerList = list;
      }
   }

   public List<WAFProxyServer> getHttpProxyServerList() {
      return this.proxyServerList;
   }

   public ConcurrentMap<Long, Long> getNotifiedAttacks() {
      return this.notifiedAttacks.asMap();
   }

   public void setProperties(Properties properties) {
      this.sfProperties = properties;
      WAFSystemAuthUtil.loadConfiguration(properties);
      this.updateStatsFineLogProperty();
      if (this.agentStats != null) {
         this.agentStats.updateLogLevel();
      }
   }

   private void updateStatsFineLogProperty() {
      if (this.sfProperties != null && this.isStatsFineLogEnabled == null) {
         this.isStatsFineLogEnabled = WAFCommonUtil.toBoolean(false, this.sfProperties.getProperty("enable.agent.stats.fine.log"));
      }
   }

   public Properties getProperties() {
      return this.sfProperties;
   }
}
