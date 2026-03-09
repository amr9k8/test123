package com.zoho.waf.agent.ip;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.call.WAFAgentServerGetCall;
import java.util.logging.Logger;

public class WAFInboundLoadBalancerIPGet extends WAFAgentServerGetCall {
   private static final Logger LOGGER = Logger.getLogger(WAFInboundLoadBalancerIPGet.class.getName());

   public WAFInboundLoadBalancerIPGet(WAFAgentProxy agentProxy) {
      super(agentProxy, "/waf/agent/ip/inboundLoadBalancerIP");
      this.initParams();
   }

   private void initParams() {
      this.addPortalIdToQueryParam();
   }
}
