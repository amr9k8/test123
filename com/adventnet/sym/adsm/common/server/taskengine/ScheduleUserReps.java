package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.scheduler.ScheduleReportsHandler;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ScheduleUserReps implements Task {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         reportLogger.log(Level.INFO, "Scheduling the User Reports Starting............");
         Long scheduleId = taskContext.getScheduleID();
         Hashtable props = ScheduleReportsHandler.getSchedulerProps(scheduleId, null);
         props.put("DIRECTORY_NAME", "User Reports");
         ReportHandler.executeReport(props);
         reportLogger.log(Level.INFO, "Scheduling the User Report Ending............");
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "ScheduleUserReps";
   }
}
