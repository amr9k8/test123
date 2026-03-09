package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.sym.adsm.common.server.util.CleanUpUtil;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CleanUpTask implements Task {
   private static Logger logger = Logger.getLogger(CleanUpTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      logger.log(Level.INFO, "Scheduling the CleanUp Scheduler Task.....");

      try {
         CleanUpUtil.getInstance().executeCleanUpTasks(taskContext);
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      logger.log(Level.INFO, "Finished CleanUp of Databases.....");
   }

   public void stopTask() throws TaskExecutionException {
   }
}
