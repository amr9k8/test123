package com.zoho.waf.api.resourceaccess;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.call.WAFAgentServerPostCall;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.error.WAFAgentException;
import org.json.JSONArray;

public class ResourceAccessSender extends WAFAgentServerPostCall {
   private WAFApp wafApp;
   private JSONArray resourceAccesses;

   public ResourceAccessSender(WAFAgentProxy agent, WAFApp wafApp, JSONArray appAPIResourcceAccesses) {
      super(agent, "/waf/agent/api/resourceAccess");
      this.wafApp = wafApp;
      this.resourceAccesses = appAPIResourcceAccesses;
   }

   public WAFApp getWAFApp() {
      return this.wafApp;
   }

   public JSONArray getResourceAccesses() {
      return this.resourceAccesses;
   }

   private void initHeaders() {
      this.addJsonRequestContentTypeHeader();
   }

   private void initParams() {
      super.addPortalIdToQueryParam();
      super.addQueryParam("appId", String.valueOf(this.getWAFApp().getAppAutoId()));
   }

   private void initBody() {
      this.setBody(this.getResourceAccesses());
   }

   public void send() throws WAFAgentServerCallException, WAFAgentException {
      this.initHeaders();
      this.initParams();
      this.initBody();
      this.doCall();
   }
}
