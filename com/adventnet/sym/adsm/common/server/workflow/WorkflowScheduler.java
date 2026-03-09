package com.adventnet.sym.adsm.common.server.workflow;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WorkflowScheduler implements Task {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext arg0) throws TaskExecutionException {
      logger.log(Level.INFO, "Creating Pending Requests...");
      WFRequestHandler.createPendingRequests();
      logger.log(Level.INFO, "Getting All Request Details...");
      WFRequestHandler.getAllRequestAndUpdate();
   }

   public void stopTask() throws TaskExecutionException {
   }
}
