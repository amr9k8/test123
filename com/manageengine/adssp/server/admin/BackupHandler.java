package com.manageengine.adssp.server.admin;

import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_STATUS;
import com.manageengine.ads.fw.db.backup.AutoBackupHandler;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class BackupHandler {
   private static Logger out = Logger.getLogger(BackupHandler.class.getName());
   public static final String BACKUP_SCHEDULER_NAME = "AutomaticDBBackupSchedule";

   public static Boolean isBuiltInDB() {
      return BackupDBUtil.isDBSupported();
   }

   public static int executeDBBackupOperation() {
      try {
         if (!isBuiltInDB()) {
            throw new Exception("The auto back-up facility is available only for the product-default database");
         }

         if (BackupDBUtil.isDBBackupTaskIsRunning(CommonUtil.getProductId())) {
            throw new Exception("ads.admin.autobackup.status.already_backup_running");
         }

         Long dbBackupScheduleID = SchedulerHandler.getSchedulerID("AutomaticDBBackupSchedule");
         if (dbBackupScheduleID != null) {
            JSONObject backupSchedulerValues = SchedulerHandler.getSchedulerDefaultTaskInputs(dbBackupScheduleID);
            backupSchedulerValues.put(CommonUtil.getProductTagName(), true);
            out.log(Level.INFO, "DataBase backup operation started..");
            AutoBackupHandler.doBackup(backupSchedulerValues);
         }
      } catch (Exception var2) {
         out.log(Level.SEVERE, "Exception in executeDBBackupOperation ", (Throwable)var2);
      }

      return BACKUP_STATUS.BACKUP_PROCESS_STARTED.getValue();
   }
}
