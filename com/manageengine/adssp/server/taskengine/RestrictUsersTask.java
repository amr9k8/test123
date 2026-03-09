package com.manageengine.adssp.server.taskengine;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.scheduler.RestrictUsersSchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class RestrictUsersTask implements Task {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         reportLogger.log(Level.INFO, "Scheduling the Restrict User Report Starting............");
         Long scheduleId = taskContext.getScheduleID();
         JSONObject props = RestrictUsersSchedulerHandler.getSchedulerProps(scheduleId, null, true);
         props.put("RESTRICT_USERS", "true");
         props.put("DIRECTORY_NAME", "Restricted Users");
         props.put("moduleName", "restrictuser").put("scheduleName", SchedulerHandler.getSchedulerProp(String.valueOf(scheduleId), "SCHEDULE_NAME"));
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
