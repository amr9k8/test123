package com.zoho.waf.agent;

import com.zoho.waf.agent.call.HttpCall;
import com.zoho.waf.agent.error.WAFAgentException;

public interface AgentAuthenticator {
   void authenticate(HttpCall var1) throws WAFAgentException;
}
