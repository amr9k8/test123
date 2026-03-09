package com.zoho.waf.core.event.transfer;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.event.transfer.error.EventTransferErrorCode;
import com.zoho.waf.core.event.transfer.error.EventTransferException;
import com.zoho.waf.util.HttpCall;
import com.zoho.waf.util.format.FormatFactory;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFRestTransferAPI implements WAFOrgEventTransferAPI {
   private static final Logger LOGGER = Logger.getLogger(WAFRestTransferAPI.class.getName());
   private static final String NAME = "RestAPI";
   private WAFAgentProxy agentProxy;

   public WAFRestTransferAPI(WAFAgentProxy agentProxy) {
      this.agentProxy = agentProxy;
   }

   public WAFAgentProxy getWAFAgentProxy() {
      return this.agentProxy;
   }

   @Override
   public String getName() {
      return "RestAPI";
   }

   @Override
   public void doPush(WAFOrgEvent event) throws EventTransferException {
      String eventRestURI = null;
      if (eventRestURI == null) {
         throw new UnsupportedOperationException("Org Event Rest URI Not supported yet");
      } else {
         if (!this.getWAFAgentProxy().getWAFApp().isStandalone()) {
            this.pushToRemoteRest(eventRestURI, event);
         }
      }
   }

   private void pushToRemoteRest(String eventRestURI, WAFOrgEvent event) throws EventTransferException {
      try {
         Map<String, String> params = Collections.singletonMap("data", event.getData(FormatFactory.JSON).getOriginal().toString());
         HttpCall httpCall = new HttpCall(this.getWAFAgentProxy().getWAFServerHost() + eventRestURI, "POST", params, null);
         if (200 != httpCall.getResponseCode()) {
            LOGGER.log(Level.SEVERE, "Invalid response. Code: {0} Message: {1}", new Object[]{httpCall.getResponseCode(), httpCall.getResponse()});
            throw new EventTransferException(EventTransferErrorCode.REST_TRANSFER_INVALID_RESPONSE);
         }
      } catch (IOException var5) {
         LOGGER.log(Level.SEVERE, "Transfer an event to WAF Server failed with exception: {0} and uri: {1}", new Object[]{var5.getMessage(), eventRestURI});
         throw new EventTransferException(EventTransferErrorCode.EVENT_TRANSFER_FAILED, var5);
      }
   }
}
