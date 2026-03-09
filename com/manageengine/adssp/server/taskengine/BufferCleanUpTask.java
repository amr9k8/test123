package com.manageengine.adssp.server.taskengine;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.selfservice.passwordsync.PasswordBufferManager;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BufferCleanUpTask implements Task {
   private static Logger logger = Logger.getLogger(BufferCleanUpTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      logger.log(Level.INFO, "Scheduling the BufferCleanUp Task.....");

      try {
         PasswordBufferManager.clearPasswordHashesInBuffer();
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in cleaning buffer data");
         var3.printStackTrace();
      }

      logger.log(Level.INFO, "Finished BufferCleanUp Task.....");
   }

   public void stopTask() throws TaskExecutionException {
   }
}
