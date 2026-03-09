package com.manageengine.ads.fw.onpremise.filetamperdetection;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FileTamperDetectionTask implements Task {
   private Logger logger = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      FileTamperDetectionUtil.instantScan(true);
   }

   public void stopTask() throws TaskExecutionException {
      this.logger.log(Level.INFO, "File Tamper Detection task Stopped");
   }
}
