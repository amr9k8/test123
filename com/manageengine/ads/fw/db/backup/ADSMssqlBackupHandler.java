package com.manageengine.ads.fw.db.backup;

import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.BackupResult;
import com.adventnet.db.adapter.BackupStatus;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_CONTENT_TYPE;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_TYPE;
import com.adventnet.db.adapter.mssql.MssqlBackupHandler;
import com.adventnet.db.adapter.mssql.MssqlDBInitializer;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.mfw.ConsoleOut;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.sql.Connection;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSMssqlBackupHandler extends MssqlBackupHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static long incrementalBackupCount = 0L;

   public BackupResult doBackup(BackupDBParams backupdbparams) throws BackupRestoreException {
      BackupResult backupResult = null;
      RelationalAPI relAPI = RelationalAPI.getInstance();

      try (Connection conn = relAPI.getConnection()) {
         DBAdapter dbAdapter = relAPI.getDBAdapter();
         if (!dbAdapter.isTablePresentInDB(conn, null, "ADSProducts")) {
            dbAdapter.dropAllTables(conn, true);
            String msg = "BackupDB is not allowed if the product has not been started at-least once";
            logger.log(Level.SEVERE, "BackupDB is not allowed if the product has not been started at-least once");
            ConsoleOut.println("BackupDB is not allowed if the product has not been started at-least once");
            throw new BackupRestoreException("BackupDB is not allowed if the product has not been started at-least once");
         }

         if (backupdbparams.backupContentType.equals(BACKUP_CONTENT_TYPE.DUMP)) {
            logger.log(Level.INFO, "Dump backup is not supported in Mssql. Hence taking Binary backup...");
            backupdbparams.backupContentType = BACKUP_CONTENT_TYPE.BINARY;
         }

         if (backupdbparams.backupType.equals(BACKUP_TYPE.FULL_BACKUP)) {
            backupdbparams.incrementalBackupEnabled = false;
         } else if (this.isIncrementalBackupValid()) {
            backupdbparams.incrementalBackupEnabled = true;
            this.enableIncrementalBackup();
            String fullBackupZipName = "";
            String lastBackupZipName = this.getLastBackupZipName();
            if (!lastBackupZipName.isEmpty() && !lastBackupZipName.contains("Offline")) {
               File file = new File(backupdbparams.backupFolder, lastBackupZipName);
               if (file.exists()) {
                  Properties props = BackupDBUtil.getProperties(file.getAbsolutePath(), BackupDBUtil.getDBBackupFilePassword(file.getAbsolutePath()));
                  if (props != null && !props.isEmpty()) {
                     JSONObject backupConfig = AutoBackupHandler.getBackupConfig();
                     long maxBackupCount = backupConfig.getLong("MAX_INCREMENTAL_BACKUP");
                     if (Long.parseLong(props.getProperty("incremental_backup_count")) < maxBackupCount) {
                        incrementalBackupCount = Long.parseLong(props.getProperty("incremental_backup_count"));
                        fullBackupZipName = props.getProperty("fullbackup_zipname", "");
                        if (fullBackupZipName.isEmpty()) {
                           fullBackupZipName = props.getProperty("zipfilename");
                        } else if (!new File(backupdbparams.backupFolder, fullBackupZipName).exists()) {
                           fullBackupZipName = "";
                        }
                     }
                  }
               }
            }

            if (fullBackupZipName.isEmpty()) {
               logger.log(
                  Level.INFO,
                  "Either maximum incremental backup count reached or at least one full backup is needed in backup folder. Hence taking full backup..."
               );
               backupdbparams.backupType = BACKUP_TYPE.FULL_BACKUP;
               incrementalBackupCount = 0L;
            } else {
               backupdbparams.fullbackup_zipname = fullBackupZipName;
               incrementalBackupCount++;
            }
         } else {
            this.disableIncrementalBackup();
            backupdbparams.backupType = BACKUP_TYPE.FULL_BACKUP;
         }

         String mssqlBackupRestoreVersionHandler = CommonUtil.getProductParamValue("VERSION_HANDLER_CLASS");
         this.initVersionHandler(mssqlBackupRestoreVersionHandler);
         backupResult = super.doBackup(backupdbparams);
      } catch (Exception var24) {
         logger.log(Level.INFO, " ", (Throwable)var24);
      }

      return backupResult;
   }

   protected Properties generateIndexProperties(BackupDBParams params, BackupStatus status) {
      Properties props = super.generateIndexProperties(params, status);
      String version = new BackUpRestoreHandler().getCurrentVersion();
      if (version == null) {
         logger.severe("Current version cannot be null. Provide proper version.");
      }

      props.setProperty("version", version);
      props.setProperty("incremental_backup_count", String.valueOf(incrementalBackupCount));
      return props;
   }

   private String getLastBackupZipName() {
      int LOCATION_INDEX = 1;
      String[] lastBackupDetails = this.getLastBackupDetails();
      String lastBackupZipPath = lastBackupDetails[1];
      String lastBackupZipName = "";
      if (!lastBackupZipPath.isEmpty()) {
         lastBackupZipName = lastBackupZipPath.substring(lastBackupZipPath.lastIndexOf("\\") + 1);
         lastBackupZipName = lastBackupZipName.replace(".bak", BackUpRestoreHandler.archiveExtension);
      }

      return lastBackupZipName;
   }

   private String[] getLastBackupDetails() {
      String[] details = new String[3];

      try (Connection conn = this.dataSource.getConnection()) {
         String backupSetId = "";
         String query = "SELECT TOP 1 msdb.dbo.restorehistory.backup_set_id, msdb.dbo.restorehistory.restore_type  FROM msdb.dbo.restorehistory WHERE msdb.dbo.restorehistory.destination_database_name ='"
            + ((MssqlDBInitializer)this.dbInitializer).getDBName()
            + "' ORDER BY msdb.dbo.restorehistory.restore_date DESC";
         DataSet ds = RelationalAPI.getInstance().executeQuery(query, conn);
         Throwable LOCATION_INDEX = null;

         try {
            if (ds.next()) {
               String restoreType = ds.getAsString(2);
               if (restoreType != null && restoreType.equalsIgnoreCase("I")) {
                  backupSetId = ds.getAsString(1);
               }
            }
         } catch (Throwable var57) {
            LOCATION_INDEX = var57;
            throw var57;
         } finally {
            if (ds != null) {
               if (LOCATION_INDEX != null) {
                  try {
                     ds.close();
                  } catch (Throwable var54) {
                     LOCATION_INDEX.addSuppressed(var54);
                  }
               } else {
                  ds.close();
               }
            }
         }

         int BACKUP_SIZE_INDEX = 0;
         int LOCATION_INDEXx = 1;
         int BACKUP_SET_ID_INDEX = 2;
         query = "SELECT TOP 1 msdb.dbo.backupset.compressed_backup_size, msdb.dbo.backupmediafamily.physical_device_name, msdb.dbo.backupset.backup_set_id FROM msdb.dbo.backupmediafamily INNER JOIN msdb.dbo.backupset ON msdb.dbo.backupmediafamily.media_set_id = msdb.dbo.backupset.media_set_id WHERE msdb.dbo.backupset.database_name  = '"
            + ((MssqlDBInitializer)this.dbInitializer).getDBName()
            + "' ORDER BY msdb.dbo.backupset.backup_finish_date DESC";
         DataSet dsx = RelationalAPI.getInstance().executeQuery(query, conn);
         Throwable var10 = null;

         try {
            if (dsx.next()) {
               details[0] = dsx.getAsString(1);
               details[1] = dsx.getAsString(2);
               details[2] = dsx.getAsString(3);
            } else {
               details[0] = "-1";
               details[1] = "";
               details[2] = "";
            }
         } catch (Throwable var55) {
            var10 = var55;
            throw var55;
         } finally {
            if (dsx != null) {
               if (var10 != null) {
                  try {
                     dsx.close();
                  } catch (Throwable var53) {
                     var10.addSuppressed(var53);
                  }
               } else {
                  dsx.close();
               }
            }
         }

         if (!backupSetId.isEmpty() && !details[2].isEmpty() && backupSetId.equals(details[2])) {
            details[1] = "";
         }
      } catch (Exception var61) {
         logger.log(Level.INFO, " ", (Throwable)var61);
      }

      return details;
   }
}
