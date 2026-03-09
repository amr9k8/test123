package com.manageengine.ads.fw.onpremise.logretention;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LogRetentionTask implements Task {
   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      Logger logger = Logger.getLogger("ADSLogger");

      try {
         logger.log(Level.INFO, "Log Retention task started");
         LogRetentionHandler.deleteOldArchive();
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
