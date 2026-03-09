package com.zoho.waf.api;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.call.WAFAgentServerPostCall;
import com.zoho.waf.util.constant.CommonConstant;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.FormatFactory;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;
import org.json.JSONWriter;

public class DiscoveredAppAPISender extends WAFAgentServerPostCall {
   private static final Logger LOGGER = Logger.getLogger(DiscoveredAppAPISender.class.getName());
   private WAFApp app;

   public DiscoveredAppAPISender(WAFAgentProxy agentProxy, WAFApp app) {
      super(agentProxy, "/waf/agent/discoveredApi");
      this.app = app;
   }

   public WAFApp getWAFApp() {
      return this.app;
   }

   private void initParams() {
      this.addPortalIdToQueryParam();
      this.addQueryParam("appId", String.valueOf(this.getWAFApp().getAppAutoId()));
   }

   private void initHeaders() {
      this.addJsonRequestContentTypeHeader();
   }

   @Override
   protected void writeBody(OutputStream os) throws IOException, GeneralException {
      OutputStreamWriter outputStreamWriter = new OutputStreamWriter(os, CommonConstant.STD_CHARSET);
      JSONWriter jsonWriter = new JSONWriter(outputStreamWriter);
      WAFAppAPIConfiguration apiConfiguration = this.app.getAppAPIConfiguration();
      jsonWriter.array();

      for (WAFAppAPIConfiguration config : apiConfiguration.getProtocolConfiguration().values()) {
         for (WAFAppAPI appAPI : config.getConfigurations()) {
            JSONObject appAPIObj = (JSONObject)appAPI.getData(FormatFactory.JSON).getOriginal();
            jsonWriter.value(appAPIObj);
         }
      }

      jsonWriter.endArray();
      outputStreamWriter.flush();
   }

   public void send() {
      try {
         this.initParams();
         this.initHeaders();
         this.doCall();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "API discovery notify failed with exception: {0}", var2.toString());
      } catch (Throwable var3) {
         LOGGER.log(Level.SEVERE, "API discovery notify failed with exception: {0}", var3.toString());
      }
   }
}
