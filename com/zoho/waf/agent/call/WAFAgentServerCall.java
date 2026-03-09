package com.zoho.waf.agent.call;

import com.zoho.waf.agent.AgentAuthenticator;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.call.error.WAFAgentServerCallErrorCode;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.HttpMethod;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class WAFAgentServerCall extends HttpCall {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentServerCall.class.getName());
   private final WAFAgentProxy agentProxy;

   WAFAgentServerCall(WAFAgentProxy agentProxy, String path, HttpMethod method) {
      super(agentProxy.getWAFServerHost() + path, method);
      this.agentProxy = agentProxy;
   }

   public WAFAgentProxy getAgentProxy() {
      return this.agentProxy;
   }

   protected void addPortalIdToQueryParam() {
      this.addQueryParam("portalId", this.getAgentProxy().getWAFPortal().getPortalID());
   }

   protected void addAppIdToQueryParam() {
      this.addQueryParam("appId", String.valueOf(this.getAgentProxy().getWAFApp().getAppAutoId()));
   }

   public InputStream getDataAsStream() throws WAFAgentServerCallException, WAFAgentException {
      try {
         this.doCall();
         return this.getResponseStream();
      } catch (IOException var2) {
         LOGGER.log(Level.SEVERE, "WAF Server failed call failed with exception: {0} and uri: {1}", new Object[]{var2.getMessage(), this.getURL()});
         throw new WAFAgentServerCallException(WAFAgentServerCallErrorCode.CALL_FAILED, var2.getMessage(), var2);
      }
   }

   public JSONObject getData() throws WAFAgentServerCallException {
      String response = this.getDataAsString();
      if (response != null && WAFCommonUtil.isValid(response)) {
         try {
            return JSONFactory.library().desJSONObject(response);
         } catch (IOException var3) {
            LOGGER.log(Level.SEVERE, "WAF Server failed call failed with exception: {0} and uri: {1}", new Object[]{var3.getMessage(), this.getURL()});
            throw new WAFAgentServerCallException(WAFAgentServerCallErrorCode.CALL_FAILED, var3.getMessage(), var3);
         }
      } else {
         return null;
      }
   }

   public JSONArray getDataCollection() throws WAFAgentServerCallException {
      String response = this.getDataAsString();
      if (response != null && WAFCommonUtil.isValid(response)) {
         try {
            return JSONFactory.library().desJSONArray(response);
         } catch (IOException var3) {
            LOGGER.log(Level.SEVERE, "WAF Server failed call failed with exception: {0} and uri: {1}", new Object[]{var3.getMessage(), this.getURL()});
            throw new WAFAgentServerCallException(WAFAgentServerCallErrorCode.CALL_FAILED, var3.getMessage(), var3);
         }
      } else {
         return null;
      }
   }

   protected String getDataAsString() throws WAFAgentServerCallException {
      this.doCall();

      try {
         return this.getResponse();
      } catch (IOException var2) {
         LOGGER.log(Level.SEVERE, "WAF Server failed call failed with exception: {0} and uri: {1}", new Object[]{var2.getMessage(), this.getURL()});
         throw new WAFAgentServerCallException(WAFAgentServerCallErrorCode.CALL_FAILED, var2.getMessage(), var2);
      }
   }

   protected void doCall() throws WAFAgentServerCallException {
      try {
         AgentAuthenticator agentAuthenticator = this.getAgentProxy().getAgentAuthenticator();
         if (agentAuthenticator != null) {
            agentAuthenticator.authenticate(this);
         }

         this.call();
         if (!this.isSuccess()) {
            LOGGER.log(Level.SEVERE, "Invalid response status code \"{0}\" for uri \"{1}\"", new Object[]{this.getResponseCode(), this.getURL()});
            throw new WAFAgentServerCallException(WAFAgentServerCallErrorCode.INVALID_RESPONSE_STATUS);
         }
      } catch (GeneralException | IOException var2) {
         LOGGER.log(Level.SEVERE, "WAF Server failed call failed with exception: {0} and uri: {1}", new Object[]{var2.getMessage(), this.getURL()});
         throw new WAFAgentServerCallException(WAFAgentServerCallErrorCode.CALL_FAILED, var2.getMessage(), var2);
      }
   }
}
