package com.zoho.waf.core.event;

import com.zoho.waf.core.event.transfer.WAFOrgEventTransferAPI;
import com.zoho.waf.core.event.transfer.error.EventTransferException;
import com.zoho.waf.util.WAFQueue;
import com.zoho.waf.util.format.FormatFactory;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFEventQueue extends WAFQueue<WAFOrgEvent> {
   private static final Logger LOGGER = Logger.getLogger(WAFEventQueue.class.getName());
   private volatile List<WAFOrgEventTransferAPI> transferApis;

   private WAFEventQueue(int queueSize, List<WAFOrgEventTransferAPI> transferApis) {
      super(queueSize);
      this.transferApis = transferApis;
   }

   protected void process(WAFOrgEvent event) throws EventTransferException {
      if (this.transferApis != null) {
         for (WAFOrgEventTransferAPI transferApi : this.transferApis) {
            try {
               transferApi.doPush(event);
            } catch (EventTransferException var5) {
               LOGGER.log(
                  Level.INFO,
                  "Exception occurred while pushing event \"{0}\" to transfer API: \"{1}\"",
                  new Object[]{event.getData(FormatFactory.JSON).getOriginal(), transferApi.getName()}
               );
               throw var5;
            }
         }
      }
   }

   public boolean addEventToQueue(WAFOrgEvent event) {
      return super.add(event);
   }

   public void populateTransferApis(List<WAFOrgEventTransferAPI> transferApis) {
      this.transferApis = transferApis;
   }

   public static WAFEventQueue getInstance(int queueSize, List<WAFOrgEventTransferAPI> transferApis) {
      return new WAFEventQueue(queueSize, transferApis);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected void process(Object var1) throws Exception {
      this.process((WAFOrgEvent)var1);
   }
}
