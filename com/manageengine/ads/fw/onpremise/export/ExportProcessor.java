package com.manageengine.ads.fw.onpremise.export;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.executors.processor.ConcurrentQueueProcessor;
import com.manageengine.ads.fw.common.executors.queue.ConcurrentQueueImpl;
import com.manageengine.ads.fw.common.export.ExportManager;

public class ExportProcessor extends ConcurrentQueueProcessor<ExportStatusUpdater> {
   public ExportProcessor(ConcurrentQueueImpl<ExportStatusUpdater> queue) {
      super(queue);
   }

   public void process(ExportStatusUpdater data) throws Exception {
      data.setThread(Thread.currentThread());
      AuthUtil.setUserCredential(data.getCredential());
      ExportManager.export(data.getExportId());
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void process(Object var1) throws Exception {
      this.process((ExportStatusUpdater)var1);
   }
}
