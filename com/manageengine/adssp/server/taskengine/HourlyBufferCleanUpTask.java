package com.manageengine.adssp.server.taskengine;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HourlyBufferCleanUpTask implements Task {
   private static Logger logger = Logger.getLogger(BufferCleanUpTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      logger.log(Level.INFO, "Scheduling the HourlyBufferCleanUp Task.....");

      try {
         SSOSAMLHandler.deleteStoredSAMLReqBufferDetails();
         logger.log(Level.INFO, "Cleaning up SAML Buffer Table completed.....");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in cleaning buffer data :: " + var3.getMessage(), (Throwable)var3);
      }

      logger.log(Level.INFO, "Finished HourlyBufferCleanUp Task.....");
   }

   public void stopTask() throws TaskExecutionException {
   }
}
