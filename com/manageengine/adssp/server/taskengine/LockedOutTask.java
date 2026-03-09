package com.manageengine.adssp.server.taskengine;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LockedOutTask implements Task {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      reportLogger.log(Level.INFO, "Scheduling the Locked Out Reports Starting.............");

      try {
         JSONObject props = new JSONObject();
         Long scheduleId = taskContext.getScheduleID();
         props.put("SCHEDULE_ID", scheduleId);
         SchedulerHandler.getInstance();
         SchedulerHandler.getSchedulerProps(scheduleId, props, true);
         JSONObject inputs = props.getJSONObject("inputParams");
         boolean dashBoardScheduler = inputs == null || "true".equals(inputs.optString("UpdateDashBoard", "false"));
         if (!dashBoardScheduler) {
            SchedulerHandler.fillPolicyContainers(scheduleId, props);
         } else {
            SchedulerHandler.getInstance();
            SchedulerHandler.deleteScheduleDomainMapping(scheduleId);
         }

         ArrayList repIds = new ArrayList();
         repIds.add(new Integer(1));
         props.put("SCHEDULED_REPORT_IDS", repIds);
         Hashtable result = ReportHandler.executeReport(props);
         if (!dashBoardScheduler) {
            Enumeration e = result.keys();

            while (e.hasMoreElements()) {
               String domainName = (String)e.nextElement();
               Properties schedulerProps = (Properties)result.get(domainName);
               Long generationId = (Long)schedulerProps.get("GENERATION_ID");
               ReportHandler.unlockUser(generationId, scheduleId);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      reportLogger.log(Level.INFO, "Scheduling the Locked Out Report Ending............");
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "LockedOutTask";
   }
}
