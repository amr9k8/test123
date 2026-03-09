package com.manageengine.ads.fw.adsync;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSyncTask implements Task {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext arg0) throws TaskExecutionException {
      logger.log(Level.INFO, "Initiating ADSync");
      ADSyncUtil.synchronizeDomains();
   }

   public void stopTask() throws TaskExecutionException {
   }
}
