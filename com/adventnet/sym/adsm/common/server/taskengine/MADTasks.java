package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.mobile.mobilemanager.enrollment.MailDataSource;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MADTasks implements Task {
   private static Logger reportLogger = Logger.getLogger(MADTasks.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      reportLogger.log(Level.INFO, ".............Scheduling the Mobile App Deployment Tasks Starting.............");
      Long scheduleId = taskContext.getScheduleID();
      reportLogger.log(Level.INFO, "Task commenced. Schedule ID - " + scheduleId);

      try {
         Class<?> obj = Class.forName("com.adventnet.sym.adsm.common.server.mobile.mobilemanager.enrollment.MailDataSourceImpl");
         MailDataSource mds = (MailDataSource)obj.newInstance();
         boolean isMPMConfigured = IOSProfileConfigHandler.isMPMConfigured()
            && (!IOSProfileConfigHandler.isInBuiltMDMServer() || IOSProfileConfigHandler.verifyServerXML());
         if (isMPMConfigured) {
            boolean isPushCertExpired = IOSProfileConfigHandler.isAPNsExpired() || IOSProfileConfigHandler.isAPNsRenewal();
            if (isPushCertExpired) {
               reportLogger.log(Level.INFO, "........Skipping the Mobile App Deployment scheduler......");
               reportLogger.log(Level.INFO, "The APNs certificate is expired or in renew state. Sending notification to Admin...");
               boolean isSuccess = mds.sendApnsCertExpiredMail();
               if (isSuccess) {
                  reportLogger.log(Level.INFO, "Notification mail send to the admin successfully");
               } else {
                  reportLogger.log(Level.INFO, "Notification mail failed to send");
               }
            } else {
               Row taskRow = taskContext.getTaskRow();
               String taskName = (String)taskRow.get("TASK_NAME");
               if (taskName.equalsIgnoreCase("MADNotificationTask")) {
                  mds.sendMailTask(scheduleId);
               } else if (taskName.equalsIgnoreCase("MADInstallationTask")) {
                  mds.installAppsTask(scheduleId);
               } else if (taskName.equalsIgnoreCase("MADStatusUpdateTask")) {
                  mds.updateInstallationStatus(scheduleId);
               } else if (taskName.equalsIgnoreCase("MADStatusUpdateTaskExternal") && IOSProfileConfigHandler.isExternalMDMServerConfigured()) {
                  mds.syncAppStatusExternalMDM(scheduleId);
               }
            }
         } else {
            reportLogger.log(Level.INFO, "........Skipping the Mobile App Deployment scheduler......");
            reportLogger.log(Level.INFO, "MPM is not configured or HTTPS is not enabled");
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "MobileAppSyncTask";
   }
}
