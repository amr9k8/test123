package com.zoho.waf.agent.call;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.util.HttpMethod;
import com.zoho.waf.util.error.GeneralErrorCode;
import java.io.OutputStream;

public abstract class WAFAgentServerGetCall extends WAFAgentServerCall {
   public WAFAgentServerGetCall(WAFAgentProxy agent, String endPointURI) {
      super(agent, endPointURI, HttpMethod.GET);
   }

   @Override
   protected final void writeBody(OutputStream os) throws WAFAgentServerCallException {
      throw new WAFAgentServerCallException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }
}
