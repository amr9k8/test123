package com.manageengine.ads.fw.onpremise.export;

import com.manageengine.ads.fw.common.executors.processor.ProcessorPoolExecutor;
import com.manageengine.ads.fw.common.executors.processor.ProcessorPoolExecutorImpl;
import com.manageengine.ads.fw.common.executors.queue.ConcurrentQueueImpl;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ExportProcessManager {
   private static final int MAX_THREADS = Integer.parseInt(ObjectFactory.getServiceProperty("ads.export.max_running_limit", "5"));
   private static ConcurrentQueueImpl<ExportStatusUpdater> exportQueue = new ConcurrentQueueImpl<>();
   private static ExportProcessManager exportProcessManager = null;
   private static ExportProcessor exportProcessor = new ExportProcessor(exportQueue);
   private static ProcessorPoolExecutor poolExecutor = new ProcessorPoolExecutorImpl<>(exportProcessor, MAX_THREADS);
   private static Logger logger = Logger.getLogger(ExportProcessManager.class.getName());

   public static ExportProcessManager getInstance() {
      if (exportProcessManager == null) {
         exportProcessManager = new ExportProcessManager();

         for (int i = 0; i < MAX_THREADS; i++) {
            try {
               poolExecutor.addProcessor();
            } catch (IllegalAccessException var2) {
               logger.log(Level.SEVERE, "Exception occurred", (Throwable)var2);
            }
         }
      }

      return exportProcessManager;
   }

   public void addNewExport(ExportStatusUpdater exportStatusUpdater) {
      try {
         exportQueue.add(exportStatusUpdater);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception occurred", (Throwable)var3);
      }
   }
}
