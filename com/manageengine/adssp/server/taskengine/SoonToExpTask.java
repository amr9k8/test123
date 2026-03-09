package com.manageengine.adssp.server.taskengine;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.configuration.SoonToExpireHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SoonToExpTask implements Task {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      Long scheduleId = null;

      try {
         reportLogger.log(Level.INFO, "Scheduling the Soon-To-Expire Report Starting............");
         Integer reportId = 2;
         JSONObject props = new JSONObject();
         Long mailSentTime = 0L;
         scheduleId = SchedulerHandler.getScheduleId(taskContext);
         props.put("SCHEDULE_ID", scheduleId);
         String poolName = taskContext.getPoolName();
         if (poolName == null || poolName == "") {
            poolName = "default";
         }

         props.put("POOL_NAME", poolName);
         props.put("GROUP_SELECTION", true);
         SchedulerHandler.getInstance();
         SchedulerHandler.getSchedulerProps(scheduleId, props, true);
         Long notifyTypeId = 1L;
         JSONObject inputs = props.getJSONObject("inputParams");
         if (inputs != null && (!inputs.has("UpdateDashBoard") || !"true".equals(inputs.get("UpdateDashBoard")))) {
            SoonToExpireHandler.getInstance();
            SoonToExpireHandler.setNotifyMailProps(scheduleId, props);
            notifyTypeId = (Long)props.get("NOTIFY_TYPE_ID");
            String notificationType = notifyTypeId == 1L ? "Password Expiry Notification" : "Account Expiry Notification";
            reportLogger.log(Level.INFO, "Notification Type : " + notificationType);
            if (notifyTypeId == 2L) {
               reportId = 4;
            }

            mailSentTime = System.currentTimeMillis();
            props.put("MAIL_SENT_TIME", mailSentTime);
            props.put("NOTIFY_USERS", "true");
            inputs.put("noOfDays", Integer.parseInt(props.get("MAX_CONFIG_DAYS").toString()));
            props.put("CHECK_LICENSE", true);
         } else {
            SchedulerHandler.getInstance();
            SchedulerHandler.deleteScheduleDomainMapping(scheduleId);
         }

         ArrayList repIds = new ArrayList();
         repIds.add(reportId);
         if (props.has("NOTIFY_PWD_EXPIRED_USERS") && props.get("NOTIFY_PWD_EXPIRED_USERS").toString().equalsIgnoreCase("true")) {
            if (notifyTypeId == 2L) {
               reportLogger.log(Level.INFO, "NOTIFY_ACC_EXPIRED_USERS enabled");
               repIds.add(new Integer(5));
            } else {
               reportLogger.log(Level.INFO, "NOTIFY_PWD_EXPIRED_USERS enabled");
               repIds.add(new Integer(3));
            }
         }

         props.put("SCHEDULED_REPORT_IDS", repIds);
         String moduleName = "";
         if (repIds.contains(3) || repIds.contains(2)) {
            moduleName = "password_expire_notificaiton";
         } else if (repIds.contains(5) || repIds.contains(4)) {
            moduleName = "account_expire_notificaiton";
         }

         props.put("DIRECTORY_NAME", "Expiry Notification");
         props.put("moduleName", moduleName).put("scheduleName", SchedulerHandler.getSchedulerProp(String.valueOf(scheduleId), "SCHEDULE_NAME"));
         int notifyVia = 0;
         if (props.has("NOTIFY_VIA")) {
            notifyVia = Integer.parseInt(props.get("NOTIFY_VIA").toString());
         }

         if (!LicenseUtil.isFreeToolModule() || notifyVia != 4) {
            ReportHandler.executeReport(props);
         }

         reportLogger.log(Level.INFO, "Scheduling the Soon-To-Expire Report Ending............");
      } catch (Exception var15) {
         var15.printStackTrace();
      } finally {
         if (scheduleId != null) {
            SchedulerHandler.getInstance().removeAsyncSchedulerEntry(scheduleId.toString());
         }
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "SoonToExpTask";
   }
}
