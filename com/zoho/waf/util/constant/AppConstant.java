package com.zoho.waf.util.constant;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class AppConstant {
   public static final String WAF_APP_NAME = "WAF";
   public static final int DEFAULT_INMEMORY_SIZE_THRESHOLD = 10240;
   public static final int DEFAULT_POSTSIZE_THRESHOLD = 2097152;
   public static final String INMEMORY_MAX_SIZE = "inmemory.max.size";
   public static final String FILE_MAX_SIZE = "file.max.size";
   public static final String REQ_MAX_SIZE = "request.max.size";
   public static final String DEFAULT_CONFIG_FILE_EXTENSION = ".xml";
   public static final String DEFAULT_API_PROTECTIONS = "default-api-protections.xml";
   public static final String DEFAULT_API_PROTECTIONS_RESOURCE_NAME = "/default-api-protections.xml";
   public static final String DEFAULT_APP_PROTECTION = "default-app-protection.xml";
   public static final String DEFAULT_APP_PROTECTION_RESOURCE_NAME = "/default-app-protection.xml";
   public static final String DEFAULT_PROTECTION_POLICY = "default-protection-policy.xml";
   public static final String DEFAULT_PROTECTION_POLICY_RESOURCE_NAME = "/default-protection-policy.xml";
   public static final String SERVER_LOCAL_CACHE_FILE_EXTENSION = ".json";
   public static final String SERVER_LOCAL_CACHE_DIR_NAME = "Zoho_WAF";
   public static final String DATA_STORE_SPACE = "data_store";
   public static final String PORTAL = "portal";
   public static final String APP = "app";
   public static final String AGENT = "agent";
   public static final String AGENT_PACKAGE = "agentPackage";
   public static final String JAVA_INSTRUMENTATION = "javainstrumentation";
   public static final String APP_API = "api";
   public static final String POLICY = "policy";
   public static final String API_PROTECTION = "apiProtection";
   public static final String WAF_INSTRUMENTS_CONFIG_FILE = "waf-instruments.xml";
   public static final String ROLE = "role";
   public static final String EVIDENCE_PROCESSED_APP_PACKAGES = "evidenceProcessedAppPackages";
   public static final String HEARTBEAT = "heartBeat";
   public static final String API_RECORD_DIR = "API_Record";
   public static final String API_RECORD = "apiRecord";
   public static final String LOCAL_CONFIG_FILE_EXTENSION = ".xml";
   public static final String LOCAL_STORE_DIR_NAME = "Zoho_WAF";
   public static final String LOCAL_PORTAL = "portal";
   public static final String LOCAL_APP = "app";
   public static final String LOCAL_AGENT = "agent";
   public static final String LOCAL_APP_API_DIR = "apis";
   public static final String LOCAL_API_PROTECTION = "apiProtection";
   public static final String LOCAL_ROLE = "role";
   public static final String LOCAL_POLICY = "policy";
   public static final String LOCAL_PROTECTION_POLICY = "protectionPolicy";
   public static final String CURRENT_DC_LOCATION = "current.dc.location";
   public static final String INTER_SYSTEM_PRIVATEKEY = "internalrequest.privatekey";
   public static final String INTER_DC_SYSTEM_PRIVATEKEY = "interdc.privatekey";
   public static final String TOKEN_VERIFICATION_ALGORITHM = "signature.verification.algorithm";
   public static final String TOKEN_EXPIRY_TIME = "token.expiry.time";
   public static final String WAF_AGENT_FIREWALLCONFIGURATION = "/waf/agent/v2/heartBeat";
   public static final String WAF_API_URL = "/waf/agent/api";
   public static final String WAF_DISCOVERY_API_URL = "/waf/agent/discoveredApi";
   public static final String WAF_RESOURCE_ACCESS_SEND_URL = "/waf/agent/api/resourceAccess";
   public static final String WAF_INBOUND_LOAD_BALANCER_IP_URL = "/waf/agent/ip/inboundLoadBalancerIP";
   public static final String WAF_AGENT_PACKAGES_URL = "/waf/agent/package";
   public static final String WAF_AGENT_ATTACK_INDICATOR_LIST = "/waf/agent/attackIndicatorList";
   public static final String WAF_AGENT_STATS_URL = "/waf/agent/stats";
   public static final String WAF_AGENT_DEPENDENCY_URL = "/waf/agent/appPackageIdentifierServlet";
   public static final String WAF_AGENT_LIVE_ATTACK_URL = "/waf/agent/liveAttack";
   public static final String WAF_AGENT_API_ACCESS_RECORD = "/waf/agent/api/accessRecord";
   public static final String API_DISCOVERY_NOTIFIER_SCHEDULE_NAME = "waf_api_discovery_notifier";
   public static final long API_DISCOVERY_NOTIFIER_SCHEDULE_TIME = 300000L;
   public static final String API_RESOURCE_ACCESS_NOTIFIER_SCHEDULER_NAME = "waf_api_resacc_notifier";
   public static final long API_RESOURCE_ACCESS_NOTIFIER_SCHEDULE_TIME = 300000L;
   public static final String STATS_PUBLISH_SCHEDULER_NAME = "waf_stats_publisher";
   public static final long STATS_PUBLISH_SCHEDULE_TIME = 300000L;
   public static final String AGENT_PACKAGE_SCHEDULER_NAME = "agent_package_sender";
   public static final String AGENT_EVENT_QUEUE_SCHEDULER_NAME = "agent_event_queue";
   public static final String AGENT_LIVE_ATTACK_QUEUE_SCHEDULER_NAME = "agent_live_attack_queue";
   public static final String DEPENDENCY_EVIDENCE_NOTIFIER_SCHEDULER_NAME = "waf_agent_dependency_evidence_notifier";
   public static final long DEPENDENCY_EVIDENCE_NOTIFIER_SCHEDULE_TIME = 300000L;
   public static final String HEART_BEAT_SCHEDULER_NAME = "waf_agent_heart_beat";
   public static final long HEART_BEAT_SCHEDULER_TIME = 300000L;
   public static final long HEART_BEAT_DELAY_TIME = 300000L;
   public static final String API_ACCESS_RECORD_NOTIFIER_SCHEDULER_NAME = "waf_api_access_record";
   public static final long API_ACCESS_RECORD_ACCESS_NOTIFIER_SCHEDULER_TIME = 300000L;
   public static final int API_ACCESS_RECORD_LIST_THRESHOLD_VALUE = 5;
   public static final String CAPTCHA_DIGEST_PARAM_NAME = "captcha_digest";
   public static final String CAPTCHA_TEXT_PARAM_NAME = "captcha_text";
   public static final String G_RECAPTCHA_RESPONSE = "g-recaptcha-response";
   public static final String AGENT_IP = "agentIP";
   public static final String AGENT_PORT = "agentPort";
   public static final String AGENT_USER = "agentUser";
   public static final String CONTROL_MESSAGE_STATUS = "controlMessageStatus";
   public static final String CONTROL_MESSAGE = "controlMessage";
   public static final String SYNCED_VERSION = "syncedVersion";

   public static enum AGENT_SCOPED_URLS {
      NOTIFICATION_URL("/zsecagentnotify"),
      CAPTCHA_URL("/showcaptcha", "image/jpeg"),
      FETCHING_APP_API_URL("/waf/agent/springAPI", "application/xml"),
      LEARNED_APP_API_URL("/learnedappapi", "application/json"),
      CLEAR_LOCAL_CACHE("/clearLocalCache");

      private static List<String> urls = null;
      private String url;
      private String responseType;

      private AGENT_SCOPED_URLS(String url) {
         this(url, null);
      }

      private AGENT_SCOPED_URLS(String url, String responseType) {
         this.url = url;
         this.responseType = responseType;
      }

      public String getUrl() {
         return this.url;
      }

      public String getResponseType() {
         return this.responseType;
      }

      public static boolean isAgentUrl(String url) {
         if (urls == null) {
            urls = Stream.of(values()).map(AppConstant.AGENT_SCOPED_URLS::getUrl).collect(Collectors.toList());
         }

         return urls.contains(url);
      }

      public static AppConstant.AGENT_SCOPED_URLS value(String url) {
         for (AppConstant.AGENT_SCOPED_URLS agenturl : values()) {
            if (agenturl.getUrl().equals(url)) {
               return agenturl;
            }
         }

         return null;
      }

      // $VF: synthetic method
      private static AppConstant.AGENT_SCOPED_URLS[] $values() {
         return new AppConstant.AGENT_SCOPED_URLS[]{NOTIFICATION_URL, CAPTCHA_URL, FETCHING_APP_API_URL, LEARNED_APP_API_URL, CLEAR_LOCAL_CACHE};
      }
   }
}
