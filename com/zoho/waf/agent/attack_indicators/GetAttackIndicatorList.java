package com.zoho.waf.agent.attack_indicators;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.call.WAFAgentServerGetCall;

public class GetAttackIndicatorList extends WAFAgentServerGetCall {
   public GetAttackIndicatorList(WAFAgentProxy agent) {
      super(agent, "/waf/agent/attackIndicatorList");
   }
}
