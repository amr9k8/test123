package com.zoho.waf.api;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.call.WAFAgentServerGetCall;
import com.zoho.waf.agent.error.WAFAgentException;

public class WAFAppAPIGet extends WAFAgentServerGetCall {
   public WAFAppAPIGet(WAFAgentProxy agent) throws WAFAgentException {
      super(agent, "/waf/agent/api");
      this.initParams();
   }

   private void initParams() throws WAFAgentException {
      this.addPortalIdToQueryParam();
      this.addAppIdToQueryParam();
   }
}
