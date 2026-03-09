package com.adventnet.taskengine.logging;

import com.adventnet.mfw.logging.LogsArchiver;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LogArchiveScheduler implements Task {
   private static final Logger LOGGER = Logger.getLogger(LogArchiveScheduler.class.getName());

   @Override
   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         LOGGER.info("LogArchive task invoked.... ");
         LogsArchiver.archiveLogs();
         LOGGER.info("LogArchive task completed.... ");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception during execute LogArchiveScheduler :: {0}", (Throwable)var3);
         throw new TaskExecutionException("Exception occured while archiving old log files", var3);
      }
   }

   @Override
   public void stopTask() throws TaskExecutionException {
   }
}
