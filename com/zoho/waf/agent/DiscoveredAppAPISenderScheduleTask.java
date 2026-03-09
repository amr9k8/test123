package com.zoho.waf.agent;

import com.zoho.waf.api.DiscoveredAppAPISender;

public class DiscoveredAppAPISenderScheduleTask extends WAFAgentPeriodicScheduleTask {
   private WAFAgentProxy agentProxy;
   private WAFApp wafApp;

   DiscoveredAppAPISenderScheduleTask(WAFAgentProxy agentProxy, WAFApp wafApp) {
      super("waf_api_discovery_notifier", 300000L);
      this.agentProxy = agentProxy;
      this.wafApp = wafApp;
   }

   @Override
   protected void process() {
      DiscoveredAppAPISender discoveredAppAPI = new DiscoveredAppAPISender(this.agentProxy, this.wafApp);
      discoveredAppAPI.send();
   }
}
