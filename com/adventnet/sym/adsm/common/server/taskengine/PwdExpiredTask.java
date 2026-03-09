package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.sym.adsm.common.server.admin.SchedulerHandler;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PwdExpiredTask implements Task {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      reportLogger.log(Level.INFO, "Scheduling the Password Expired Report Task Starting............");
      Hashtable props = new Hashtable();
      Long scheduleId = taskContext.getScheduleID();
      props.put("SCHEDULE_ID", scheduleId);
      SchedulerHandler.getInstance();
      SchedulerHandler.getSchedulerProps(scheduleId, props, true);
      Hashtable inputs = (Hashtable)props.get("inputParams");
      boolean dashBoardScheduler = inputs == null || "true".equals(inputs.get("UpdateDashBoard"));
      if (!dashBoardScheduler) {
         SchedulerConfiguration.fillPolicyContainers(scheduleId, props);
      } else {
         SchedulerHandler.getInstance();
         SchedulerHandler.deleteScheduleDomainMapping(scheduleId);
      }

      ArrayList repIds = new ArrayList();
      repIds.add(new Integer(3));
      props.put("SCHEDULED_REPORT_IDS", repIds);
      Hashtable result = ReportHandler.executeReport(props);
      if (!dashBoardScheduler) {
         Enumeration e = result.keys();

         while (e.hasMoreElements()) {
            String domainName = (String)e.nextElement();
            Properties schedulerProps = (Properties)result.get(domainName);
            Long generationId = (Long)schedulerProps.get("GENERATION_ID");
            ReportHandler.resetPassword(generationId, scheduleId);
         }
      }

      reportLogger.log(Level.INFO, "Scheduling the Password Expired Report Task Ending............");
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "PwdExpiredTask";
   }
}
