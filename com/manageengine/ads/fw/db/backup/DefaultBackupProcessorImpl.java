package com.manageengine.ads.fw.db.backup;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DefaultBackupProcessorImpl implements BackupProcessor {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void preAutoBackup(JSONObject configuration) {
      AutoBackupHandler.setAuditTable(configuration);
   }

   @Override
   public void postAutoBackup(JSONObject configuration) {
      JSONObject auditUpdateDetails = new JSONObject();

      try {
         String backupDir = configuration.optString("LOCATION", null);
         JSONObject recentBackup = AutoBackupHandler.getRecentBackupDetails();
         auditUpdateDetails.put("BACKUP_STARTTIME", recentBackup.getLong("BACKUP_STARTTIME"));
         auditUpdateDetails.put("STATUS", 1);
         if (configuration.getInt("BackupStatus") == 1) {
            JSONArray backupFileList = BackupDBUtil.getAllBackupFileList(backupDir);
            String zipFileName = backupFileList.getJSONObject(0).optString("zipFileName", null);
            long backupFileSize = new File(zipFileName).length() / 1024L;
            auditUpdateDetails.put("FILE_SIZE", backupFileSize);
         } else if (configuration.getInt("BackupStatus") == 5) {
            auditUpdateDetails.put("STATUS", 5);
            auditUpdateDetails.put("FILE_SIZE", 0L);
         } else {
            auditUpdateDetails.put("STATUS", 2);
            auditUpdateDetails.put("FILE_SIZE", 0L);
            BackupDBUtil.deleteFailedBackupFile(backupDir);
         }

         AutoBackupHandler.updatePreviousBackup(auditUpdateDetails);
         if (configuration.has("DAYS_TO_OVERWRITE")) {
            JSONObject overwrite = new JSONObject();
            overwrite.put("type", "Days");
            overwrite.put("limit", Integer.parseInt(configuration.optString("DAYS_TO_OVERWRITE", null)));
            configuration.put("OVERWRITE", overwrite);
         }

         JSONObject overwrite = new JSONObject(configuration.optString("OVERWRITE", new JSONObject().toString()));
         int limit = overwrite.getInt("limit");
         if (overwrite.optString("type").equalsIgnoreCase("Days")) {
            BackupDBUtil.deleteOldBackup(backupDir, limit);
         } else {
            BackupDBUtil.deleteOldBackupOnFileLimit(backupDir, limit);
         }

         boolean notifyAdmin = false;
         if (configuration.has("NOTIFY_ADMIN_FOR_FAILURE")) {
            notifyAdmin = configuration.optBoolean("NOTIFY_ADMIN_FOR_FAILURE");
         }

         if (notifyAdmin && configuration.getInt("BackupStatus") != 1) {
            ADSResourceBundle rb = I18N.getInstance().getBundle();
            this.sendMail(rb.getString("ads.admin.autobackup.backup_failed"), rb.getString("ads.admin.autobackup.logs"));
            logger.log(Level.INFO, "Backup Failed");
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }
   }

   public void sendMail(String title, String message) {
      JSONObject mailSettings = MailHandler.getMailSettings();

      try {
         if (mailSettings != null && mailSettings.has("ADMIN_MAIL_ID")) {
            JSONObject settings = new JSONObject();
            settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
            settings.put("TO_ADDRESSES", mailSettings.optString("ADMIN_MAIL_ID", null));
            settings.put("SUBJECT", title);
            settings.put("MESSAGE", message);
            MailAction.sendMail(settings);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }
   }

   @Override
   public void backupRemoteLocationFail() {
   }
}
