package com.zoho.waf.agent.http.api.record;

import com.zoho.waf.agent.WAFAgentPeriodicScheduleTask;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;

public class APIAccessRecordNotifier extends WAFAgentPeriodicScheduleTask {
   private static final Logger LOGGER = Logger.getLogger(APIAccessRecordNotifier.class.getName());
   private WAFAgentProxy agent;
   private WAFApp wafApp;
   private WAFLocalCacheStore localCacheStore;

   public APIAccessRecordNotifier(WAFAgentProxy agent, WAFLocalCacheStore localCacheStore, WAFApp wafApp) {
      super("waf_api_access_record", 300000L);
      this.agent = agent;
      this.localCacheStore = localCacheStore;
      this.wafApp = wafApp;
   }

   @Override
   protected void process() {
      File apiRecordDir = this.localCacheStore.getAPIRecordDir();
      if (apiRecordDir != null && apiRecordDir.exists() && apiRecordDir.isDirectory()) {
         File[] apiRecordFileArr = apiRecordDir.listFiles();

         for (File apiRecordFile : apiRecordFileArr) {
            try {
               APIAccessRecordSender apiRecordSender = new APIAccessRecordSender(this.agent, this.wafApp, apiRecordFile);
               apiRecordSender.send();
            } catch (Exception var11) {
               LOGGER.log(
                  Level.SEVERE, "Unable to push API Record File to Server. File Name : {0} , Exception : {1}", new Object[]{apiRecordFile.getName(), var11}
               );
            } finally {
               apiRecordFile.delete();
            }
         }
      }
   }
}
