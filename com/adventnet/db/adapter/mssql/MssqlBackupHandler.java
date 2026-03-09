package com.adventnet.db.adapter.mssql;

import com.adventnet.db.adapter.AbstractBackupHandler;
import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupErrors;
import com.adventnet.db.adapter.BackupRestoreConfigurations;
import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.BackupRestoreUtil;
import com.adventnet.db.adapter.BackupResult;
import com.adventnet.db.adapter.BackupStatus;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.mfw.message.MessageListener;
import com.zoho.framework.utils.FileUtils;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MssqlBackupHandler extends AbstractBackupHandler implements MessageListener {
   private static final Logger LOGGER = Logger.getLogger(MssqlBackupHandler.class.getName());

   public void onMessage(Object msg) {
      LOGGER.log(Level.INFO, "Entered into the onMessage of MssqlBackupHandler");
      LOGGER.log(Level.INFO, "No handling required for improper cleanup in MSSQL Backup");
      LOGGER.log(Level.INFO, "Returning from the onMessage of MssqlBackupHandler");
   }

   @Override
   protected void flushBuffers(Statement s) throws BackupRestoreException {
   }

   @Deprecated
   @Override
   protected BackupResult doTableBackup(BackupDBParams params) throws BackupRestoreException {
      LOGGER.log(Level.SEVERE, "Backup Operation not Supported");
      throw new BackupRestoreException(BackupErrors.UNSUPPORTED_BACKUP_TYPE);
   }

   @Override
   protected BackupResult doIncrementalBackup(BackupDBParams params) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Entered doIncrementalBackup :: [{0}]", params);
      return this.doCommonBackup(params);
   }

   @Override
   protected BackupResult doFullBackup(BackupDBParams params) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Entered doFullBackup :: [{0}]", params);
      return this.doCommonBackup(params);
   }

   private BackupResult doCommonBackup(BackupDBParams params) throws BackupRestoreException {
      BackupResult backupResult = null;
      BackupStatus backupStatus = null;

      try {
         backupResult = new BackupResult(params.zipFileName, params.backupFolder.getCanonicalPath());
      } catch (IOException var21) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_BACKUP_DIRECTORY_PATH, var21);
      }

      backupResult.setBackupMode(params.backupMode);
      backupResult.setBackupType(params.backupType);
      backupResult.setBackupContentType(params.backupContentType);
      backupStatus = getBackupStatus(params);

      try {
         Connection conn = null;

         try {
            conn = this.dataSource.getConnection();
            String database = ((MssqlDBInitializer)this.dbInitializer).getDBName();
            String backupFile = params.zipFileName.substring(0, params.zipFileName.lastIndexOf(46)) + ".bak";
            if (params.remoteBackupDir != null && !params.remoteBackupDir.trim().isEmpty()) {
               if (params.remoteBackupDir.endsWith("\\")) {
                  backupFile = params.remoteBackupDir + backupFile;
               } else {
                  backupFile = params.remoteBackupDir + "\\" + backupFile;
               }
            }

            StringBuilder query = new StringBuilder("BACKUP DATABASE [" + database + "] TO DISK='" + backupFile + "' WITH FORMAT");
            if (this.isCompressionEnabled(conn)) {
               query.append(", COMPRESSION");
            }

            if (params.backupMode == BackupRestoreConfigurations.BACKUP_MODE.OFFLINE_BACKUP || this.isIncrementalDisabled()) {
               query.append(", COPY_ONLY");
            } else if (params.backupType == BackupRestoreConfigurations.BACKUP_TYPE.INCREMENTAL_BACKUP) {
               query.append(", DIFFERENTIAL");
            }

            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_STARTED);
            LOGGER.log(Level.INFO, query.toString());
            RelationalAPI.getInstance().execute(conn, query.toString());

            try {
               ((MssqlDBAdapter)this.dbAdapter).checkSanityOfBackupFile(conn, backupFile);
            } catch (SQLException var22) {
               if (!var22.getMessage().contains("permission denied")) {
                  LOGGER.log(Level.SEVERE, "The backup file which has be obtained has been corrupted for some reason.", (Throwable)var22);
                  throw var22;
               }

               LOGGER.warning("Can't check for the sanity of backup file due to lack of permission. So assuming backup was a success.");
            }
         } catch (SQLException var23) {
            LOGGER.log(Level.SEVERE, "backup query execution failed");
            if (var23.getMessage().startsWith("Cannot open backup device")) {
               throw new BackupRestoreException(BackupErrors.REMOTE_BACKUP_PATH_ERROR, var23);
            }

            throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var23);
         } finally {
            if (conn != null) {
               try {
                  conn.close();
               } catch (SQLException var19) {
                  var19.printStackTrace();
               }
            }
         }

         File tempBackupDir = new File(params.backupFolder + File.separator + params.zipFileName.replace(".ezip", ""));
         LOGGER.log(Level.INFO, "Created directory [{0}] :: {1}", new Object[]{tempBackupDir, tempBackupDir.mkdirs()});
         this.fileCleanUpTracker.addToCleanupOnStartup(tempBackupDir.toPath());
         File indexFile = this.generateIndexFile(params, backupStatus);
         backupResult.setBackupSize(params.backupSize);
         params.backupEndTime = System.currentTimeMillis();
         params.lastFullBackupStartTime = params.backupStartTime;
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.GOING_TO_CREATE_BACKUPZIP);
         List<String> zipFileList = new ArrayList<>();
         zipFileList.add(indexFile.getAbsolutePath());
         if (params.backupType == BackupRestoreConfigurations.BACKUP_TYPE.FULL_BACKUP) {
            zipFileList.add(this.getConfFilesLocation(tempBackupDir));

            try {
               zipFileList.add(BackupRestoreUtil.getDynamicColumnsInfoFileLocation(tempBackupDir.getCanonicalPath()));
            } catch (Exception var20) {
               throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_DYNAMIC_COLUMN_FILE, var20);
            }
         }

         this.zip(params.backupFolder, params.zipFileName, null, false, false, zipFileList, null, params.archivePassword, params.archiveEncAlgo);
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUPZIP_CREATION_COMPLETED);
         zipFileList.add(tempBackupDir.getAbsolutePath());
         params.backupSize = params.backupSize + new File(params.backupFolder, params.zipFileName).length();
         backupResult.setFilesToBeCleaned(zipFileList);
         backupResult.setStartTime(params.backupStartTime);
         backupResult.setEndTime(params.backupEndTime);
         backupResult.calculateDuration();
         backupStatus.setBackupEndTime(params.backupEndTime);
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
         backupResult.setBackupStatus(backupStatus.getStatus());
         LOGGER.log(Level.INFO, "Exiting doFullBackup with backupResult :: {0}", backupResult);
         return backupResult;
      } catch (BackupRestoreException var25) {
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
         backupResult.setBackupStatus(backupStatus.getStatus());
         throw var25;
      }
   }

   @Override
   protected File generateIndexFile(BackupDBParams params, BackupStatus status) throws BackupRestoreException {
      Properties p = this.generateIndexProperties(params, status);
      String[] details = this.getLastBackupDetails();
      params.backupSize = Long.parseLong(details[0]);
      p.setProperty("location", details[1]);
      p.setProperty("bakSize", params.backupSize + " Bytes");
      if (params.remoteBackupDir != null && !params.remoteBackupDir.trim().isEmpty()) {
         p.setProperty("remoteBackupFolder", params.remoteBackupDir);
      }

      try {
         p.setProperty("dbversion", this.dbInitializer.getVersion());
         p.setProperty("arch", this.dbInitializer.getDBArchitecture() + "");
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      File indexFile;
      if (params.backupType == BackupRestoreConfigurations.BACKUP_TYPE.FULL_BACKUP) {
         indexFile = new File(params.backupFolder + File.separator + params.zipFileName.replace(".ezip", ""), "full_index.props");
      } else {
         indexFile = new File(params.backupFolder + File.separator + params.zipFileName.replace(".ezip", ""), "incremental_index.props");
      }

      try {
         FileUtils.writeToFile(indexFile, p, "backup_index_props");
         LOGGER.log(Level.INFO, indexFile.getName() + " file generated for the backup");
      } catch (IOException var7) {
         LOGGER.log(Level.SEVERE, "Error while writing into property file");
         throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_BACKUP_INDEX_PROPS, var7);
      }

      sendBackupStatusNotification(status, BackupRestoreConfigurations.BACKUP_STATUS.INDEXFILE_GENERATED_FOR_BACKUP);
      return indexFile;
   }

   private boolean isCompressionEnabled(Connection conn) {
      DataSet ds = null;
      boolean isCompressionEnabled = false;

      try {
         String query = "SELECT CONVERT(VARCHAR, value) FROM sys.configurations WHERE name = 'backup compression default'";
         LOGGER.log(Level.FINE, query);
         ds = RelationalAPI.getInstance().executeQuery(query, conn);
         if (ds.next()) {
            isCompressionEnabled = true;
         }
      } catch (Exception var13) {
         LOGGER.log(
            Level.SEVERE,
            "Exception while obtaining 'backup compression default' from sys.configurations. So assuming compression is not supported. {0}",
            (Throwable)var13
         );
      } finally {
         if (ds != null) {
            try {
               ds.close();
            } catch (SQLException var12) {
               var12.printStackTrace();
            }
         }
      }

      return isCompressionEnabled;
   }

   private String[] getLastBackupDetails() {
      String[] details = new String[]{"-1", ""};

      try (Connection conn = RelationalAPI.getInstance().getConnection()) {
         boolean isCompressionEnabled = this.isCompressionEnabled(conn);
         String query = "SELECT TOP 1 ";
         if (isCompressionEnabled) {
            query = query + "msdb.dbo.backupset.compressed_backup_size,";
         } else {
            query = query + "msdb.dbo.backupset.backup_size,";
         }

         query = query
            + " msdb.dbo.backupmediafamily.physical_device_name FROM msdb.dbo.backupmediafamily INNER JOIN msdb.dbo.backupset ON msdb.dbo.backupmediafamily.media_set_id = msdb.dbo.backupset.media_set_id WHERE msdb.dbo.backupset.database_name  = '"
            + ((MssqlDBInitializer)this.dbInitializer).getDBName()
            + "' ORDER BY msdb.dbo.backupset.backup_finish_date DESC";
         LOGGER.log(Level.FINE, query);

         try (DataSet ds = RelationalAPI.getInstance().executeQuery(query, conn)) {
            if (ds.next()) {
               details[0] = ds.getAsString(1);
               details[1] = ds.getAsString(2);
            }
         }
      } catch (Exception var36) {
         var36.printStackTrace();
      }

      return details;
   }

   @Override
   public boolean isValid(Properties backupProps) throws BackupRestoreException {
      return backupProps.getProperty("backup.content.type").equalsIgnoreCase("binary");
   }

   @Override
   public void checkForSpace(BackupDBParams params) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Assuming there is enough space for backup in the machine where MS-SQL Database Service is running");
   }

   @Override
   public boolean isIncrementalBackupValid() throws BackupRestoreException {
      if (this.isIncrementalDisabled()) {
         return false;
      } else {
         Connection conn = null;
         boolean isValid = true;

         try {
            conn = this.dataSource.getConnection();
            isValid = this.isRecoveryModelFull(conn);
            if (!isValid) {
               LOGGER.log(Level.WARNING, "The RECOVERY model of the database is not FULL. Incremental backup is possible only when recovery is FULL");
               if (((MssqlDBAdapter)this.dbAdapter).hasPermissionForAlterDatabase(conn)) {
                  LOGGER.log(Level.INFO, "While executing enableIncrementalBackup, the recovery mode of the database will be changed to FULL.");
                  isValid = true;
               } else {
                  LOGGER.log(Level.SEVERE, "There is no permission for executing ALTER DATABASE query. So Recovery Mode switch may fail.");
               }
            }
         } catch (Exception var11) {
            throw new BackupRestoreException(BackupErrors.DATABASE_BACKUP_MISCONFIGURED, var11);
         } finally {
            if (conn != null) {
               try {
                  conn.close();
               } catch (SQLException var10) {
                  var10.printStackTrace();
               }
            }
         }

         return isValid;
      }
   }

   @Override
   public void enableIncrementalBackup() throws BackupRestoreException {
      Connection conn = null;

      try {
         conn = this.dataSource.getConnection();
         if (!this.isRecoveryModelFull(conn)) {
            LOGGER.log(Level.INFO, "Switching the recovery model of the database to FULL");
            ((MssqlDBAdapter)this.dbAdapter).alterDatabase(conn, "RECOVERY FULL");
         }
      } catch (Exception var10) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_ENABLING_BACKUP, var10);
      } finally {
         if (conn != null) {
            try {
               conn.close();
            } catch (SQLException var9) {
               var9.printStackTrace();
            }
         }
      }
   }

   private boolean isRecoveryModelFull(Connection conn) throws SQLException, QueryConstructionException {
      boolean isFullRecovery = false;
      String result = ((MssqlDBAdapter)this.dbAdapter).getMssqlDBProperty(conn, "RECOVERY");
      if (result != null && !result.equals("")) {
         isFullRecovery = result.equalsIgnoreCase("FULL");
      } else {
         LOGGER.log(Level.SEVERE, "The recovery cannot be null or empty. So assuming incremental backup is not possible.");
      }

      return isFullRecovery;
   }
}
