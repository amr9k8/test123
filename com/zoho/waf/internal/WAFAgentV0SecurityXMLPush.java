package com.zoho.waf.internal;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.call.WAFAgentServerPostCall;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.error.WAFAgentException;
import java.util.HashMap;
import org.json.JSONArray;

public class WAFAgentV0SecurityXMLPush extends WAFAgentServerPostCall {
   private JSONArray hashes;

   public WAFAgentV0SecurityXMLPush(WAFAgentProxy agent, JSONArray hashes) {
      super(agent, "/waf/agent/v2/heartBeat");
      this.hashes = hashes;
      this.initBodyParams();
   }

   private void initBodyParams() {
      new HashMap();
   }

   public void push() throws WAFAgentServerCallException, WAFAgentException {
      this.doCall();
   }
}
