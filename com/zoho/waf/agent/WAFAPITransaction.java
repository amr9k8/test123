package com.zoho.waf.agent;

import com.zoho.waf.agent.http.HttpAPIAccessTracker;
import com.zoho.waf.agent.http.api.record.APIAccessRecord;
import com.zoho.waf.agent.http.api.record.SampleHttpAPIRequest;
import com.zoho.waf.agent.ratelimiter.Window;
import com.zoho.waf.agent.ratelimiter.server.ServerLiveWindow;
import com.zoho.waf.agent.stats.WAFAgentStats;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.http.AppProtectionValidator;
import com.zoho.waf.api.http.HttpAPIAccess;
import com.zoho.waf.api.http.HttpAPIValidator;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;

public class WAFAPITransaction implements Transaction {
   private static final Logger LOGGER = Logger.getLogger(WAFAPITransaction.class.getName());
   private WAFAgentProxy agentProxy;
   private WAFAppAPI currentAppAPI = null;
   private HttpAPIDefinition currentRequest = null;
   private List<Window> rateLimitAgentLiveWindowList = null;
   private ServerLiveWindow rateLimitserverLiveWindow = null;
   private int rateLimitCreditScore;
   private DocumentBuilder documentBuilder = null;
   private HttpAPIAccessTracker httpAPIAccessTracker;
   private Collection<WAFOrgEvent> events;
   private Map<AttackMeta, Collection<Attack>> attacks;
   private AppProtectionValidator appProtectionValidator;
   private HttpAPIValidator httpAPIValidator;
   private String traceId;

   public void setAgentProxy(WAFAgentProxy agentProxy) {
      this.agentProxy = agentProxy;
   }

   public void setCurrentAppAPI(WAFAppAPI currentAppAPI) {
      this.currentAppAPI = currentAppAPI;
   }

   public WAFAppAPI getCurrentAppAPI() {
      return this.currentAppAPI;
   }

   public void setCurrentRequest(HttpAPIDefinition currentRequest) {
      this.currentRequest = currentRequest;
      this.traceId = currentRequest.getHeader("trace_id");
      if (this.traceId == null) {
         this.traceId = this.agentProxy.getTraceIdGenerator().generateTraceId();
      }

      currentRequest.setTraceId(this.traceId);
      String clientId = currentRequest.getCookie("_zwaf_client_id");
      if (clientId != null) {
         currentRequest.setClientId(clientId);
      }
   }

   public HttpAPIDefinition getCurrentRequest() {
      return this.currentRequest;
   }

   public void setDocumentBuilder(DocumentBuilder documentBuilder) {
      this.documentBuilder = documentBuilder;
   }

   public DocumentBuilder getDocumentBuilder() {
      return this.documentBuilder;
   }

   public void setHttpAPIAccessTracker(HttpAPIAccessTracker httpAPIFirewallTracker) {
      this.httpAPIAccessTracker = httpAPIFirewallTracker;
   }

   public HttpAPIAccessTracker getHttpAPIAccessTracker() {
      return this.httpAPIAccessTracker;
   }

   public void setHttpAPIValidator(HttpAPIValidator httpAPIValidator) {
      this.httpAPIValidator = httpAPIValidator;
   }

   public void setAppProtectionValidator(AppProtectionValidator appProtectionValidator) {
      this.appProtectionValidator = appProtectionValidator;
   }

   public AppProtectionValidator getCurrentAppProtectionValidator() {
      return this.appProtectionValidator;
   }

   public HttpAPIValidator getCurrentAPIValidator() {
      return this.httpAPIValidator;
   }

   public void setRateLimitAgentLiveWindowList(List<Window> windowList) {
      this.rateLimitAgentLiveWindowList = windowList;
   }

   public void setRateLimitServerLiveWindow(ServerLiveWindow serverLiveWindow) {
      this.rateLimitserverLiveWindow = serverLiveWindow;
   }

   public void setRateLimitCreditScore(int rateLimitCreditScore) {
      this.rateLimitCreditScore = rateLimitCreditScore;
   }

   public void trackSuspectedEvent(WAFOrgEvent event) {
      this.trackEvent(event);
   }

   public void trackBlockedEvent(WAFOrgEvent event) {
      this.trackEvent(event);
   }

   public String getTraceId() {
      return this.traceId;
   }

   public void trackEvent(WAFOrgEvent event) {
      if (this.events == null) {
         this.events = new ArrayList<>();
      }

      this.events.add(event);
   }

   public void trackSuspectedAttack(Attack attack) {
      this.trackAttack(attack);
      if (this.httpAPIAccessTracker != null) {
         this.httpAPIAccessTracker.suspected(attack.getAttackMeta());
      }
   }

   public void trackBlockedAttack(Attack attack) {
      this.trackAttack(attack);
      if (this.httpAPIAccessTracker != null) {
         this.httpAPIAccessTracker.blocked(attack.getAttackMeta());
      }
   }

   private void trackAttack(Attack attack) {
      Collection<Attack> attackList;
      if (this.attacks == null) {
         this.attacks = new HashMap<>();
         attackList = new ArrayList<>();
         this.attacks.put(attack.getAttackMeta(), attackList);
      } else {
         attackList = this.attacks.get(attack.getAttackMeta());
      }

      attackList.add(attack);
   }

   public Collection<Attack> getTrackedAttacks(AttackMeta attackMeta) {
      return this.attacks == null ? null : this.attacks.get(attackMeta);
   }

   @Override
   public void completed() {
      if (this.rateLimitAgentLiveWindowList != null) {
         for (Window liveWindow : this.rateLimitAgentLiveWindowList) {
            liveWindow.postRequest(this.rateLimitCreditScore);
         }
      }

      if (this.currentRequest != null) {
         this.currentRequest.clean();
      }

      if (this.httpAPIAccessTracker != null) {
         this.httpAPIAccessTracker.apiTransactionCompleted();
         HttpAPIAccess httpAPIAccess = this.httpAPIAccessTracker.getTrackedHttpAPIAccess();
         if (this.agentProxy.isAPIAccessRecordEnable()) {
            this.recordSampleRequest();
         }

         WAFAgentStats agentStats = this.agentProxy.getAgentStats();
         if (agentStats != null) {
            agentStats.addAPIAccess(httpAPIAccess);
         }
      }

      if (this.events != null) {
         for (WAFOrgEvent event : this.events) {
            if (this.agentProxy.getEventQueue() != null) {
               this.agentProxy.getEventQueue().addEventToQueue(event);
            }
         }
      }

      if (this.rateLimitserverLiveWindow != null) {
         try {
            this.rateLimitserverLiveWindow.accessExit();
         } catch (Exception var3) {
            LOGGER.log(
               Level.INFO,
               "Jedis Exception occured while clearing live window. Ratelimit check has been skipped. RateLimitProtectionRule: {0}",
               new Object[]{this.rateLimitserverLiveWindow.getRateLimitProtectionRule()}
            );
         }
      }
   }

   private SampleHttpAPIRequest getAPIRequest() {
      WAFAppHttpAPI httpAPI = this.httpAPIAccessTracker.getTrackedHttpAPIAccess().getHttpAPIRule();
      String name = httpAPI.getName();
      String url = this.currentRequest.getPath();
      String method = this.currentRequest.getMethod();
      String contentType = this.currentRequest.getContentType();
      SampleHttpAPIRequest apiRequest = new SampleHttpAPIRequest(name, url, method, contentType);
      if (this.currentRequest.getBodyParameterMap() != null && !this.currentRequest.getBodyParameterMap().isEmpty()) {
         apiRequest.initRequestComponetData(this.currentRequest.getBodyParameterMap(), HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM.name());
      }

      if (this.currentRequest.getQueryParameterMap() != null && !this.currentRequest.getQueryParameterMap().isEmpty()) {
         apiRequest.initRequestComponetData(this.currentRequest.getQueryParameterMap(), HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM.name());
      }

      if (this.currentRequest.getHeaderMap() != null && !this.currentRequest.getHeaderMap().isEmpty()) {
         apiRequest.initRequestComponetData(this.currentRequest.getHeaderMap(), HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER.name());
      }

      if (httpAPI.isPathPattern()) {
         apiRequest.initRequestComponetData(this.currentRequest.getPathParameterMap(), HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PATH_PARAM.name());
      }

      return apiRequest;
   }

   private void recordSampleRequest() {
      APIAccessRecord apiRecord = this.agentProxy.getAPIRecord();
      apiRecord.addSampleRequest(this.getAPIRequest());
   }

   public static WAFAPITransaction getInstance() {
      WAFContext context = WAFContextManager.getInstance();
      WAFAPITransaction object = (WAFAPITransaction)context.get();
      if (object == null) {
         object = new WAFAPITransaction();
         context.set(object);
      }

      return object;
   }
}
