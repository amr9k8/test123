package com.zoho.waf.agent;

import com.zoho.waf.agent.call.WAFAgentServerGetCall;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.internal.util.ZohoLogsUtil;
import org.json.JSONObject;

public class WAFAppDataFetcher extends WAFAgentServerGetCall {
   public static final String APP_NAME = "appName";
   public static final String AGENT_VERSION = "agentVersion";
   public static final String PARAM_INCLUDE_PORTAL = "includePortal";
   public static final String LOG_SERVICE_NAME = "logServiceName";
   private String appName;
   private String agentIP;
   private int agentPort;
   private String agentUser;
   private String agentVersion;
   private long dataSyncedVersion;
   private WAFLocalCacheStore localCacheStore;
   private String logServiceName;
   private Boolean controlMessageStatus = null;
   private String controlMessage = null;

   public WAFAppDataFetcher(WAFAgentProxy agent) {
      super(agent, "/waf/agent/v2/heartBeat");
      this.appName = agent.getWAFApp().getName();
      WAFAgent wafAgent = agent.getWAFAgent();
      this.agentIP = wafAgent.getIp();
      this.agentPort = wafAgent.getPort();
      this.agentUser = wafAgent.getUser();
      this.agentVersion = this.getAgentProxy().getWAFAgentMilestone().getVersion();
      this.dataSyncedVersion = agent.getHeartBeat().getDataSyncedVersion();
      this.logServiceName = ZohoLogsUtil.getLogServiceName();
      this.controlMessageStatus = this.getAgentProxy().getHeartBeat().getControlMessageStatus();
      this.controlMessage = this.getAgentProxy().getHeartBeat().getControlMessage();
   }

   private void intQueryParams() {
      this.addPortalIdToQueryParam();
      this.addQueryParam("appName", this.appName);
      this.addQueryParam("agentIP", this.agentIP);
      this.addQueryParam("agentPort", String.valueOf(this.agentPort));
      this.addQueryParam("agentUser", this.agentUser);
      if (this.agentVersion != null) {
         this.addQueryParam("agentVersion", this.agentVersion);
      }

      this.addQueryParam("includePortal", "true");
      this.addQueryParam("syncedVersion", String.valueOf(this.dataSyncedVersion));
      if (this.logServiceName != null) {
         this.addQueryParam("logServiceName", this.logServiceName);
      }

      if (this.controlMessageStatus != null) {
         this.addQueryParam("controlMessageStatus", this.controlMessageStatus.toString());
      }

      if (this.controlMessage != null) {
         this.addQueryParam("controlMessage", this.controlMessage);
      }
   }

   public JSONObject fetchData() throws WAFAgentServerCallException {
      this.intQueryParams();
      return this.getData();
   }
}
