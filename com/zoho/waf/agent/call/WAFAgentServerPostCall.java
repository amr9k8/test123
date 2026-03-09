package com.zoho.waf.agent.call;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.util.HttpMethod;

public abstract class WAFAgentServerPostCall extends WAFAgentServerCall {
   public WAFAgentServerPostCall(WAFAgentProxy agent, String endPointURI) {
      super(agent, endPointURI, HttpMethod.POST);
   }

   protected void addJsonRequestContentTypeHeader() {
      this.addHeader("content-type", "application/json");
   }

   protected void addPortalIDToBodyParam() {
      this.addBodyParam("portalId", this.getAgentProxy().getWAFPortal().getPortalID());
   }

   protected void addAppIdToBodyParam() {
      this.addBodyParam("appId", String.valueOf(this.getAgentProxy().getWAFApp().getAppAutoId()));
   }
}
