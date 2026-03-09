package com.zoho.waf.agent.http.api.record;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.call.WAFAgentServerPostCall;
import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.util.error.GeneralException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.OutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

public class APIAccessRecordSender extends WAFAgentServerPostCall {
   private static final Logger LOGGER = Logger.getLogger(APIAccessRecordSender.class.getName());
   private WAFApp wafApp;
   private File apiRecord;

   public APIAccessRecordSender(WAFAgentProxy agent, WAFApp wafApp, File apiRecord) {
      super(agent, "/waf/agent/api/accessRecord");
      this.wafApp = wafApp;
      this.apiRecord = apiRecord;
   }

   private void initHeaders() {
      this.addJsonRequestContentTypeHeader();
   }

   private void initParams() {
      super.addPortalIdToQueryParam();
      super.addQueryParam("appId", String.valueOf(this.wafApp.getAppAutoId()));
   }

   @Override
   protected void writeBody(OutputStream os) throws IOException, GeneralException {
      try {
         FileInputStream stream = new FileInputStream(this.apiRecord);

         try {
            StreamUtil.copy(stream, os);
         } catch (Throwable var6) {
            try {
               stream.close();
            } catch (Throwable var5) {
               var6.addSuppressed(var5);
            }

            throw var6;
         }

         stream.close();
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Unable To Write in Outputstream. Exception Message : {0}", var7.getMessage());
      }
   }

   public void send() throws WAFAgentServerCallException, FileNotFoundException {
      this.initHeaders();
      this.initParams();
      this.doCall();
   }
}
