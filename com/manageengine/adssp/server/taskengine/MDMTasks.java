package com.manageengine.adssp.server.taskengine;

import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.adssp.server.scheduler.MDMSchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MDMTasks implements Task {
   private static Logger logger = Logger.getLogger(MDMTasks.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      logger.log(Level.INFO, ".............Scheduling the Mobile App Deployment Tasks Starting.............");
      Long scheduleId = taskContext.getScheduleID();
      logger.log(Level.INFO, "Task commenced. Schedule ID - " + scheduleId);

      try {
         boolean isMPMConfigured = IOSProfileConfigHandler.isMPMConfigured()
            && (!IOSProfileConfigHandler.isInBuiltMDMServer() || IOSProfileConfigHandler.verifyServerXML());
         if (isMPMConfigured) {
            boolean isPushCertExpired = IOSProfileConfigHandler.isAPNsExpired() || IOSProfileConfigHandler.isAPNsRenewal();
            if (isPushCertExpired) {
               logger.log(Level.INFO, "........Skipping the Mobile App Deployment scheduler......");
               logger.log(Level.INFO, "The APNs certificate is expired or in renew state. Sending notification to Admin...");
               boolean isSuccess = MDMSchedulerHandler.sendApnsCertExpiredMail();
               if (isSuccess) {
                  logger.log(Level.INFO, "Notification mail send to the admin successfully");
               } else {
                  logger.log(Level.INFO, "Notification mail failed to send");
               }
            } else {
               Row taskRow = taskContext.getTaskRow();
               String taskName = (String)taskRow.get("TASK_NAME");
               logger.log(Level.INFO, "Scheduled task : " + taskName);
               if (taskName.equalsIgnoreCase("MADNotificationTask")) {
                  MDMSchedulerHandler.sendMailTask(scheduleId);
               } else if (taskName.equalsIgnoreCase("MADInstallationTask")) {
                  MDMSchedulerHandler.installAppsTask(scheduleId);
               } else if (taskName.equalsIgnoreCase("MADStatusUpdateTask")) {
                  MDMSchedulerHandler.updateInstallationStatus(scheduleId);
               } else if (taskName.equalsIgnoreCase("MADStatusUpdateTaskExternal")) {
                  if (IOSProfileConfigHandler.isExternalMDMServerConfigured()) {
                     MDMSchedulerHandler.syncAppStatusExternalMDM(scheduleId);
                  } else {
                     SchedulerHandler.disableScheduler(scheduleId);
                  }
               }
            }
         } else {
            logger.log(Level.INFO, "........Skipping the Mobile App Deployment scheduler......");
            logger.log(Level.INFO, "MPM is not configured or HTTPS is not enabled");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "MobileAppSyncTask";
   }
}
