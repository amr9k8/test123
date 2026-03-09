package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.scheduler.ScheduleRUHandler;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SchedulerRestrictUsers implements Task {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         reportLogger.log(Level.INFO, "Scheduling the Restrict User Report Starting............");
         Long scheduleId = taskContext.getScheduleID();
         Hashtable props = ScheduleRUHandler.getSchedulerProps(scheduleId, null);
         props.put("RESTRICT_USERS", "true");
         props.put("DIRECTORY_NAME", "Restricted Users");
         ReportHandler.executeReport(props);
         reportLogger.log(Level.INFO, "Scheduling the Restrict User Report Ending............");
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "SchedulerRestrictUsers";
   }
}
