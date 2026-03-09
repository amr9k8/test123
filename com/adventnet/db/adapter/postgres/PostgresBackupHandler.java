package com.adventnet.db.adapter.postgres;

import com.adventnet.cp.WrappedConnection;
import com.adventnet.db.adapter.AbstractBackupHandler;
import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupErrors;
import com.adventnet.db.adapter.BackupRestoreConfigurations;
import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.BackupRestoreUtil;
import com.adventnet.db.adapter.BackupResult;
import com.adventnet.db.adapter.BackupStatus;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.mfw.BackupDB;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.zoho.conf.Configuration;
import com.zoho.cp.LogicalConnection;
import com.zoho.framework.utils.FileNameFilter;
import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.OSCheckUtil;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.mickey.exception.PasswordException;
import com.zoho.mickey.ha.HAHelper;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.postgresql.copy.CopyManager;
import org.postgresql.core.BaseConnection;

public class PostgresBackupHandler extends AbstractBackupHandler implements MessageListener {
   protected List<String> sequenceNames = new ArrayList<>();
   private static final Logger LOGGER = Logger.getLogger(PostgresBackupHandler.class.getName());
   public static final int OS = OSCheckUtil.getOS();
   private static boolean isReplicationEnabled = false;
   public static final String BACKUP_STATUS_TOPIC = "WALBackupStatusTopic";

   protected String getStartWALFileName(String wal_backupstatus_file) throws BackupRestoreException {
      InputStreamReader isr = null;
      FileInputStream fis = null;
      BufferedReader br = null;

      String var6;
      try {
         isr = new InputStreamReader(new FileInputStream(new File(wal_backupstatus_file)));
         br = new BufferedReader(isr);
         String startFile = null;

         do {
            if ((startFile = br.readLine()) == null) {
               return null;
            }
         } while (!startFile.toLowerCase(Locale.ENGLISH).startsWith("start wal location"));

         startFile = startFile.substring(startFile.indexOf("file") + 5, startFile.length() - 1);
         LOGGER.log(Level.INFO, "startWALFile :: [{0}]", startFile);
         var6 = startFile;
      } catch (IOException var20) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_DB_LOG_FILE, var20);
      } finally {
         if (br != null) {
            try {
               br.close();
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }

         if (fis != null) {
            try {
               fis.close();
            } catch (Exception var18) {
               var18.printStackTrace();
            }
         }
      }

      return var6;
   }

   protected File getStopFile(File backupStatusFile, int waitDuration) throws BackupRestoreException {
      LOGGER.log(Level.FINE, "Entered getStopFile method :: [{0}]", backupStatusFile);
      String stopWALFileName = this.getStopWALFileName(backupStatusFile);
      FileNameFilter fileFilter = new FileNameFilter(stopWALFileName, null);
      int count = 0;
      int checkFrequency = 1;
      if (waitDuration > 10) {
         checkFrequency = (int)Math.round(waitDuration / 10.0);
      }

      for (; count * checkFrequency < waitDuration; count++) {
         File[] archivedFiles = this.getDBArchiveFolder().listFiles(fileFilter);
         if (archivedFiles != null && archivedFiles.length > 0) {
            LOGGER.log(Level.INFO, "backupStatusFile found in {0} seconds", count * checkFrequency);
            LOGGER.log(Level.INFO, "Returning getBackupStatusFile :: File :: [{0}]", archivedFiles[0]);
            return archivedFiles[0];
         }

         try {
            Thread.sleep(checkFrequency * 1000);
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      }

      LOGGER.log(Level.SEVERE, "The stopWALFile is not found in the dbarchive folder after waiting for preconfigured time, hence WAL backup fails");
      throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_DB_LOG_FILE);
   }

   protected String getStopWALFileName(File wal_backupstatus_file) throws BackupRestoreException {
      LOGGER.log(Level.FINE, "getStopWALFileName :: [{0}]", wal_backupstatus_file);
      InputStreamReader isr = null;
      FileInputStream fis = null;
      BufferedReader br = null;

      try {
         isr = new InputStreamReader(new FileInputStream(wal_backupstatus_file));
         br = new BufferedReader(isr);
         String stopFile = null;

         while ((stopFile = br.readLine()) != null && stopFile.length() > 0) {
            if (stopFile.toLowerCase(Locale.ENGLISH).startsWith("stop wal location")) {
               stopFile = stopFile.substring(stopFile.indexOf("file") + 5, stopFile.length() - 1);
               LOGGER.log(Level.INFO, "stopWALFile :: [{0}]", stopFile);
               return stopFile;
            }
         }

         return null;
      } catch (IOException var20) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_DB_LOG_FILE, var20);
      } finally {
         if (br != null) {
            try {
               br.close();
            } catch (IOException var19) {
               var19.printStackTrace();
            }
         }

         if (fis != null) {
            try {
               fis.close();
            } catch (IOException var18) {
               var18.printStackTrace();
            }
         }
      }
   }

   /** @deprecated */
   protected long startBackup(Statement s, String backupLabel) throws BackupRestoreException {
      try {
         if (new Float(this.dbInitializer.getVersion()) >= 15.0F) {
            s.execute("SELECT PG_BACKUP_START('" + backupLabel + "', true)");
         } else {
            s.execute("SELECT PG_START_BACKUP('" + backupLabel + "', true)");
         }

         return System.currentTimeMillis();
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Problem while executing start backup command.");
         throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var4);
      }
   }

   protected String startBackup(Connection connection, String backupLabel) throws BackupRestoreException {
      try {
         String startBackUpQuery = "";
         if (new Float(this.dbInitializer.getVersion()) >= 15.0F) {
            startBackUpQuery = "SELECT PG_BACKUP_START(?, true)";
         } else {
            startBackUpQuery = "SELECT PG_START_BACKUP(?, true, false)";
         }

         String var8;
         try (PreparedStatement preparedStatement = connection.prepareStatement(startBackUpQuery)) {
            preparedStatement.setString(1, backupLabel);

            try (ResultSet rs = preparedStatement.executeQuery()) {
               if (!rs.next()) {
                  return null;
               }

               var8 = rs.getString(1);
            }
         }

         return var8;
      } catch (Exception var40) {
         LOGGER.log(Level.SEVERE, "Problem while executing start backup command.");
         throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var40);
      }
   }

   protected long stopBackup(Statement s) throws BackupRestoreException {
      try {
         if (new Float(this.dbInitializer.getVersion()) >= 15.0F) {
            s.execute("SELECT PG_BACKUP_STOP()");
         } else {
            s.execute("SELECT PG_STOP_BACKUP()");
         }

         return System.currentTimeMillis();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Problem while executing stop backup command.");
         throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var3);
      }
   }

   protected String stopBackup(Connection connection) throws BackupRestoreException {
      try {
         String stopBackUpQuery = "";
         if (new Float(this.dbInitializer.getVersion()) >= 15.0F) {
            stopBackUpQuery = "SELECT PG_BACKUP_STOP()";
         } else {
            stopBackUpQuery = "SELECT PG_STOP_BACKUP(false)";
         }

         String var7;
         try (
            Statement statement = connection.createStatement();
            ResultSet rs = statement.executeQuery(stopBackUpQuery);
         ) {
            if (!rs.next()) {
               return null;
            }

            var7 = rs.getString(1);
         }

         return var7;
      } catch (Exception var39) {
         LOGGER.log(Level.SEVERE, "Problem while executing stop backup command.");
         throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var39);
      }
   }

   @Override
   protected void flushBuffers(Statement s) throws BackupRestoreException {
      try {
         s.execute("CHECKPOINT");
      } catch (SQLException var3) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FLUSHING_LOGS, var3);
      }
   }

   public void onMessage(Object msg) {
      LOGGER.log(Level.INFO, "Entered into the onMessage of serverStartupNotification");
      String dbHome = System.getProperty("db.home");
      File backupLabelFile = new File(dbHome + File.separator + "data" + File.separator + "backup_label");
      label83:
      if (!backupLabelFile.exists()) {
         LOGGER.log(Level.INFO, "Returning from PostgresBackupHandler onMessage method");
      } else if (!backupLabelFile.isFile()) {
         LOGGER.log(
            Level.SEVERE, "A folder with the name [backup_label] exists in [{0}], hence postgresDB backup cannot be initiated.", backupLabelFile.getParent()
         );
      } else {
         try {
            String startWALFileName = this.getStartWALFileName(backupLabelFile.toString());
            LOGGER.log(Level.INFO, "Start WAL File of previous backup :: [{0}]", startWALFileName);
            String stopWALFileName = this.getStopWALFileName(backupLabelFile);
            LOGGER.log(Level.INFO, "Stop WAL File of previous backup :: [{0}]", stopWALFileName);
            if (stopWALFileName == null) {
               LOGGER.log(Level.SEVERE, "Previous backup seems to be incomplete, please wait ... ");
               Connection c = null;
               Statement s = null;

               try {
                  c = this.dataSource.getConnection();
                  s = c.createStatement();
                  this.stopBackup(s);
               } finally {
                  if (s != null) {
                     try {
                        s.close();
                     } catch (Exception var18) {
                        var18.printStackTrace();
                     }
                  }

                  if (c != null) {
                     try {
                        c.close();
                     } catch (Exception var17) {
                        var17.printStackTrace();
                     }
                  }
               }

               LOGGER.log(Level.SEVERE, " Now completed.");
            } else {
               LOGGER.log(Level.SEVERE, "Improper cleanup of previous backup ... ");
               File renamedBackupFile = new File(backupLabelFile.toString() + System.currentTimeMillis());
               backupLabelFile.renameTo(renamedBackupFile);
               LOGGER.log(Level.SEVERE, "Renamed the backup_log file to [{0}]", renamedBackupFile);
            }
            break label83;
         } catch (Exception var20) {
            var20.printStackTrace();
            LOGGER.log(Level.SEVERE, "Exception occurred while trying to complte the incomplete backup :: {0}", var20.getMessage());
         }
      }
   }

   @Override
   protected BackupResult doIncrementalBackup(BackupDBParams params) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Entered doIncrementalBackup :: [{0}]", params);
      BackupResult backupResult = null;

      try {
         backupResult = new BackupResult(params.zipFileName, params.backupFolder.getCanonicalPath());
      } catch (IOException var32) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_BACKUP_DIRECTORY_PATH, var32);
      }

      backupResult.setBackupMode(params.backupMode);
      backupResult.setBackupType(params.backupType);
      backupResult.setBackupContentType(params.backupContentType);
      BackupStatus backupStatus = getBackupStatus(params);

      try {
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_STARTED);
         String startWALFileName = null;

         try (Connection c = this.dataSource.getConnection()) {
            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.GOING_TO_PERFORM_PG_START_BACKUP);
            this.startBackup(c, params.zipFileName);
            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.PG_START_BACKUP_COMPLETED);
            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.GOING_TO_PERFORM_PG_STOP_BACKUP);
            String backupData = this.stopBackup(c);
            if (!backupData.toLowerCase(Locale.ENGLISH).contains("start wal location")) {
               LOGGER.log(Level.SEVERE, "stop backup didn't return proper wal information");
               throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND);
            }

            startWALFileName = backupData.substring(backupData.indexOf("file") + 5, backupData.indexOf(")"));
            LOGGER.log(Level.INFO, "startWALFile :: [{0}]", startWALFileName);
            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.PG_STOP_BACKUP_COMPLETED);
         } catch (SQLException var36) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_CONNECTION, var36);
         }

         File stopWALFile = null;
         File backupStatusFile = null;

         try {
            backupStatusFile = this.getBackupStatusFile(startWALFileName, params.backupLabelWaitDuration);
            stopWALFile = this.getStopFile(backupStatusFile, params.backupLabelWaitDuration);
         } catch (BackupRestoreException var31) {
            throw var31;
         }

         File[] filesInArchiveFolder = this.getDBArchiveFolder().listFiles();
         List<File> filesInArchiveDir = new ArrayList<>();
         if (filesInArchiveFolder != null) {
            filesInArchiveDir = Arrays.asList(filesInArchiveFolder);
         }

         LOGGER.log(Level.INFO, "filesInArchiveDir before sorting :: {0}", filesInArchiveDir);
         Collections.sort(filesInArchiveDir);
         LOGGER.log(Level.INFO, "filesInArchiveDir after sorting :: {0}", filesInArchiveDir);
         List<File> archivedFilesForBackUp = new ArrayList<>();
         List<String> walFileNames = new ArrayList<>();
         int walFileCount = 0;

         for (int i = 0; i < filesInArchiveDir.size(); i++) {
            File file = filesInArchiveDir.get(i);
            archivedFilesForBackUp.add(file);
            walFileNames.add(file.getName());
            walFileCount++;
            if (file.equals(stopWALFile)) {
               if (i + 1 < filesInArchiveDir.size() && filesInArchiveDir.get(i + 1).getName().contains(stopWALFile.getName() + ".")) {
                  archivedFilesForBackUp.add(filesInArchiveDir.get(i + 1));
                  walFileNames.add(filesInArchiveDir.get(i + 1).getName());
                  walFileCount++;
               }
               break;
            }
         }

         LOGGER.log(Level.INFO, "archivedFilesForBackup :: {0}", archivedFilesForBackUp);
         LOGGER.log(Level.INFO, "walFileNames :: {0}", walFileNames);
         backupStatus.setLastDataFileName(stopWALFile.getName());
         backupStatus.setDataFileCount(walFileCount);
         backupStatus.setFileNames(walFileNames);
         File indexFile = this.generateIndexFile(params, backupStatus);
         params.lastDataFileName = backupStatus.getLastDataFileName();
         long sTime = params.lastIncrementalBackupEndTime != -1L && params.lastIncrementalBackupEndTime < params.prevBackupLastDataFileModifiedTime
            ? params.lastIncrementalBackupEndTime
            : params.prevBackupLastDataFileModifiedTime;
         long eTime = new File(this.getDBArchiveFolder() + File.separator + "index.props").lastModified();
         LOGGER.log(Level.INFO, "sTime :: {0}, eTime :: {1}, sTimeDate :: {2}, eTimeDate :: {3}", new Object[]{sTime, eTime, new Date(sTime), new Date(eTime)});
         List<String> fileListForCleanup = new ArrayList<>();

         for (File file : archivedFilesForBackUp) {
            fileListForCleanup.add(file.getAbsolutePath());
         }

         fileListForCleanup.add(indexFile.getAbsolutePath());
         LOGGER.log(Level.INFO, "fileListForCleanup :: {0}", fileListForCleanup);
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.GOING_TO_CREATE_BACKUPZIP);

         try {
            List<String> filesToExclude = new ArrayList<>();

            for (File archivedFile : filesInArchiveDir) {
               if (!archivedFilesForBackUp.contains(archivedFile)) {
                  filesToExclude.add(archivedFile.getCanonicalPath());
               }
            }

            this.zip(
               params.backupFolder,
               params.zipFileName,
               this.getDBArchiveFolder(),
               false,
               true,
               null,
               filesToExclude,
               params.archivePassword,
               params.archiveEncAlgo
            );
         } catch (Exception var33) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_ZIPPING, var33);
         }

         params.backupSize = new File(params.backupFolder, params.zipFileName).length();
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUPZIP_CREATION_COMPLETED);
         params.backupEndTime = System.currentTimeMillis();
         backupStatus.setBackupStartTime(params.backupStartTime);
         backupStatus.setBackupEndTime(params.backupEndTime);
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
         backupResult.setBackupSize(params.backupSize);
         backupResult.setStartTime(params.backupStartTime);
         backupResult.setEndTime(params.backupEndTime);
         backupResult.calculateDuration();
         backupResult.setFilesToBeCleaned(fileListForCleanup);
         backupResult.setBackupStatus(backupStatus.getStatus());
         LOGGER.log(Level.INFO, "Exiting doIncrementalBackup with backupResult :: {0}", backupResult);
         return backupResult;
      } catch (BackupRestoreException var37) {
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
         backupResult.setBackupStatus(backupStatus.getStatus());
         throw var37;
      }
   }

   @Override
   protected BackupResult doFullBackup(BackupDBParams params) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Entered doFullBackup :: [{0}]", params);
      boolean isBundled = this.dbAdapter.isBundledDB();
      if (!isBundled) {
         LOGGER.log(Level.WARNING, "Binary Backup not supported for Installed DB. Instead backing up by Dump (Tables) Method");
         params.backupContentType = BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.DUMP;
         return this.doTableBackup(params);
      } else if (!this.isWALBackupEnabledInDB(isBundled)) {
         throw new BackupRestoreException(BackupErrors.DATABASE_BACKUP_MISCONFIGURED);
      } else {
         BackupResult backupResult = null;

         try {
            backupResult = new BackupResult(params.zipFileName, params.backupFolder.getCanonicalPath());
         } catch (IOException var25) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_BACKUP_DIRECTORY_PATH, var25);
         }

         backupResult.setBackupMode(params.backupMode);
         backupResult.setBackupType(params.backupType);
         backupResult.setBackupContentType(params.backupContentType);
         BackupStatus backupStatus = getBackupStatus(params);

         try {
            String backupStatusFileName = System.getProperty("db.home") + File.separator + "data" + File.separator + "backup_label";
            if (new File(backupStatusFileName).exists()) {
               LOGGER.log(Level.SEVERE, "Already a backup has been triggered, hence without completing that, another backup is not possible");
               throw new BackupRestoreException(BackupErrors.ALREADY_BACKUP_RUNNING);
            } else {
               Properties properties = this.dbAdapter.getDBProps();
               String username = properties.getProperty("username");
               String password = properties.getProperty("password", "");
               String url = properties.getProperty("url");
               if (url.contains("?")) {
                  url = url.substring(0, url.indexOf("?"));
               }

               String hostName = (String)properties.get("Server");
               Integer port = (Integer)properties.get("Port");
               Properties envProp = new Properties();
               envProp.setProperty("PGPASSWORD", password);
               if (!Configuration.getString("OPENSSL_CONF", "").isEmpty()) {
                  envProp.put("OPENSSL_CONF", Configuration.getString("OPENSSL_CONF"));
               }

               File tempBackupDir = new File(params.backupFolder + File.separator + params.zipFileName.replace(".ezip", ""));
               File tempDataDir = new File(tempBackupDir, "data");
               LOGGER.log(Level.INFO, "Created directory [{0}] :: {1}", new Object[]{tempBackupDir, tempBackupDir.mkdirs()});
               this.fileCleanUpTracker.addToCleanupOnStartup(tempBackupDir.toPath());
               List<String> commandList = this.getBackupCommand(tempDataDir, username, port, hostName, null);
               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_STARTED);

               try {
                  if (!BackupDB.BACKUP_DB_USING_SCRIPTS) {
                     this.fileHandler.delete(new File[]{new File(System.getProperty("db.home") + File.separator + "data", "wal_archive")});
                  }

                  this.touchFile("full_backup");
                  if (tempDataDir.exists()) {
                     String[] filesInDataDir = tempDataDir.list();
                     if (filesInDataDir != null && filesInDataDir.length > 0) {
                        this.fileHandler.delete(new File[]{tempDataDir});
                     }
                  }

                  LOGGER.log(Level.INFO, "Command to be executed :: [{0}]", commandList);
                  this.executeCommand(commandList, envProp, null);
                  sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.GOING_TO_CREATE_BACKUPZIP);
                  List<String> excludeWalArchive = new ArrayList<>();
                  excludeWalArchive.add("wal_archive");
                  excludeWalArchive.add("full_backup");
                  this.zip(
                     params.backupFolder, params.zipFileName, tempDataDir, false, true, null, excludeWalArchive, params.archivePassword, params.archiveEncAlgo
                  );
                  sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUPZIP_CREATION_COMPLETED);
               } finally {
                  if (new File(System.getProperty("db.home") + File.separator + "data" + File.separator + "full_backup").exists()) {
                     new File(System.getProperty("db.home") + File.separator + "data" + File.separator + "full_backup").delete();
                  }
               }

               File indexFile = this.generateIndexFile(params, backupStatus);
               File versionFile = new File(System.getProperty("db.home") + File.separator + "bin" + File.separator + "PG_ARCH");
               List<String> fileList = new ArrayList<>();
               fileList.add(indexFile.getAbsolutePath());
               fileList.add(versionFile.getAbsolutePath());

               try {
                  fileList.add(BackupRestoreUtil.getDynamicColumnsInfoFileLocation(tempBackupDir.getAbsolutePath()));
               } catch (Exception var24) {
                  throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_DYNAMIC_COLUMN_FILE, var24);
               }

               fileList.add(this.getConfFilesLocation(tempBackupDir));
               this.appendInZip(params.backupFolder + File.separator + params.zipFileName, fileList, params.archivePassword, params.archiveEncAlgo);
               fileList.remove(versionFile.getAbsolutePath());
               fileList.add(tempBackupDir.getAbsolutePath());
               params.backupSize = new File(params.backupFolder, params.zipFileName).length();
               params.backupEndTime = System.currentTimeMillis();
               backupStatus.setBackupEndTime(params.backupEndTime);
               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
               backupResult.setBackupSize(params.backupSize);
               backupResult.setStartTime(params.backupStartTime);
               backupResult.setEndTime(params.backupEndTime);
               backupResult.calculateDuration();
               backupResult.setFilesToBeCleaned(fileList);
               backupResult.setBackupStatus(backupStatus.getStatus());
               LOGGER.log(Level.INFO, "Exiting doFullBackup with backupResult :: {0}", backupResult);
               return backupResult;
            }
         } catch (BackupRestoreException var27) {
            sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
            backupResult.setBackupStatus(backupStatus.getStatus());
            throw var27;
         }
      }
   }

   /** @deprecated */
   public void executeBackup(File dataDirectory, String username, String password, int port, String hostName) throws BackupRestoreException {
      this.executeBackup(dataDirectory, username, password, port, hostName, null);
   }

   public void executeBackup(File dataDirectory, String username, String password, int port, String hostName, List<String> otherArgs) throws BackupRestoreException {
      Properties envProp = new Properties();
      envProp.setProperty("PGPASSWORD", password);
      if (dataDirectory.exists()) {
         String[] filesInDataDir = dataDirectory.list();
         if (filesInDataDir != null && filesInDataDir.length > 0) {
            this.fileHandler.delete(new File[]{dataDirectory});
         }
      }

      LOGGER.log(Level.INFO, "Created directory [{0}] :: {1}", new Object[]{dataDirectory, dataDirectory.mkdirs()});
      List<String> commandList = this.getBackupCommand(dataDirectory, username, port, hostName, otherArgs);
      LOGGER.log(Level.INFO, "Command to be executed :: [{0}]", commandList);
      this.executeCommand(commandList, envProp, null);
   }

   private List<String> getBackupCommand(File dataDirectory, String username, int port, String hostName, List<String> otherArgs) throws BackupRestoreException {
      List<String> commandList = new ArrayList<>();
      commandList.add(System.getProperty("db.home") + File.separator + "bin" + File.separator + "pg_basebackup");
      commandList.add("-D");
      commandList.add(dataDirectory.getAbsolutePath());
      commandList.add("-U");
      commandList.add(username);
      commandList.add("-p");
      commandList.add("" + port);
      if (!hostName.equals("localhost")) {
         commandList.add("-h");
         commandList.add(hostName);
      } else {
         try {
            String hostAddress = this.dbInitializer.getHostAddressName(hostName);
            LOGGER.log(Level.INFO, "hostAddress of localhost is {0}", hostAddress);
            commandList.add("-h");
            commandList.add(hostAddress);
         } catch (IOException var9) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_RESOLVING_HOSTNAME, var9);
         }
      }

      commandList.add("-X");
      commandList.add("s");
      commandList.add("-w");
      if (otherArgs != null && !otherArgs.isEmpty()) {
         commandList.addAll(otherArgs);
      }

      return commandList;
   }

   @Override
   protected File generateIndexFile(BackupDBParams params, BackupStatus status) throws BackupRestoreException {
      Properties properties = this.dbAdapter.getDBProps();
      String password = properties.getProperty("password", "");
      String url = properties.getProperty("url");
      if (url.contains("?")) {
         url = url.substring(0, url.indexOf("?"));
      }

      String database = url.substring(url.lastIndexOf("/") + 1, url.length());
      String host = properties.getProperty("Server");
      Integer port = (Integer)properties.get("Port");
      String dbName = properties.getProperty("DBName");
      String userName = properties.getProperty("username");
      Properties p = this.generateIndexProperties(params, status);
      p.setProperty("walfile_count", String.valueOf(status.getDataFileCount()));
      p.setProperty("last_walfile_name", status.getLastDataFileName() == null ? "" : status.getLastDataFileName());
      if (this.dbAdapter.isBundledDB()) {
         if (new File(System.getProperty("db.home") + File.separator + "bin" + File.separator + "PG_ARCH").exists()) {
            try {
               String arch = new String(Files.readAllBytes(Paths.get(System.getProperty("db.home") + File.separator + "bin" + File.separator + "PG_ARCH")))
                  .trim();
               p.setProperty("arch", arch);
            } catch (IOException var20) {
               throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_BACKUP_INDEX_PROPS, var20);
            }
         } else {
            try {
               ((PostgresDBAdapter)this.dbAdapter).createVersionFile(port, host, userName, password, dbName);
               String arch = new String(Files.readAllBytes(Paths.get(System.getProperty("db.home") + File.separator + "bin" + File.separator + "PG_ARCH")))
                  .trim();
               p.setProperty("arch", arch);
            } catch (IOException var19) {
               LOGGER.log(
                  Level.WARNING,
                  "Cannot create version file at :: {0}",
                  new File(System.getProperty("db.home") + File.separator + "bin" + File.separator + "PG_ARCH").getAbsolutePath()
               );
               throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_BACKUP_INDEX_PROPS, var19);
            }
         }

         try {
            p.setProperty("dbversion", this.dbInitializer.getVersion());
         } catch (Exception var18) {
            var18.printStackTrace();
         }
      }

      try {
         password = PersistenceUtil.getDBPasswordProvider().getEncryptedPassword(password);
      } catch (PasswordException | PersistenceException var17) {
         var17.printStackTrace();
         throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_PASSWORD);
      }

      p.setProperty("uid", password);
      p.setProperty("uname", CryptoUtil.encrypt(database));
      p.setProperty("authmode", PostgresConfUtil.getDefaultAuthMode());
      int index = 0;
      List<String> walFileNames = status.getFileNames();
      if (walFileNames != null) {
         for (String walFileName : walFileNames) {
            p.setProperty("walfilename." + String.valueOf(index++), walFileName);
         }
      }

      File indexFile = null;
      if (params.backupType == BackupRestoreConfigurations.BACKUP_TYPE.FULL_BACKUP) {
         indexFile = new File(
            Configuration.getString("db.archive.folder", System.getProperty("db.home") + File.separator + "data") + File.separator + "index.props"
         );
      } else {
         indexFile = new File(
            Configuration.getString("db.archive.folder", System.getProperty("db.home") + File.separator + "data" + File.separator + "wal_archive")
               + File.separator
               + "index.props"
         );
      }

      try {
         FileUtils.writeToFile(indexFile, p, "backup_index_props");
         LOGGER.log(Level.INFO, "index.props file generated for the backup");
      } catch (IOException var16) {
         LOGGER.log(Level.SEVERE, "Error while writing into property file");
         throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_BACKUP_INDEX_PROPS, var16);
      }

      sendBackupStatusNotification(status, BackupRestoreConfigurations.BACKUP_STATUS.INDEXFILE_GENERATED_FOR_BACKUP);
      return indexFile;
   }

   public File getDBArchiveFolder() {
      return new File(Configuration.getString("db.archive.folder", System.getProperty("db.home") + File.separator + "data" + File.separator + "wal_archive"));
   }

   protected File getBackupStatusFile(String startFileName, int waitDuration) throws BackupRestoreException {
      LOGGER.log(Level.FINE, "Entered getBackupStatusFile :: startFileName :: [{0}]", startFileName);
      FileNameFilter fileFilter = new FileNameFilter(startFileName, "backup");
      int count = 0;
      int checkFrequency = 1;
      if (waitDuration > 10) {
         checkFrequency = (int)Math.round(waitDuration / 10.0);
      }

      for (; count * checkFrequency < waitDuration; count++) {
         File[] files = this.getDBArchiveFolder().listFiles(fileFilter);
         if (files != null && files.length > 0) {
            LOGGER.log(Level.INFO, "backupStatusFile found in {0} seconds", count * checkFrequency);
            LOGGER.log(Level.INFO, "Returning getBackupStatusFile :: File :: [{0}]", files[0]);
            return files[0];
         }

         try {
            Thread.sleep(checkFrequency * 1000);
         } catch (Exception var8) {
            var8.printStackTrace();
         }
      }

      throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_BACKUP_STATUS_FILE);
   }

   public boolean isWALBackupEnabledInDB(boolean isBundled) {
      boolean enabled = true;
      Connection con = null;

      try {
         con = this.dataSource.getConnection();
         if (isBundled) {
            String wal_level = this.dbAdapter.getDBSystemProperty(con, "wal_level");
            String archive_command = this.dbAdapter.getDBSystemProperty(con, "archive_command").toLowerCase(Locale.ENGLISH);
            String archive_mode = this.dbAdapter.getDBSystemProperty(con, "archive_mode");
            LOGGER.log(
               Level.INFO, "wal_level :: [{0}]  archive_mode :: [{1}]  archive_command :: [{2}]", new Object[]{wal_level, archive_mode, archive_command}
            );
            if (wal_level.equals("minimal") || archive_mode.equals("off")) {
               LOGGER.log(
                  Level.SEVERE,
                  "OnlineBackup schedule will be disabled since the Archiving not enabled during DB startup. To enable change the property [wal_level] to [archive / replica] and the [archive_mode] to [on] in postgresql.conf file"
               );
               enabled = false;
            }

            if (OSCheckUtil.getOSName().toLowerCase(Locale.ENGLISH).contains("windows")) {
               if (!archive_command.equals("if exist archive.bat (archive.bat \"%p\" \"%f\")")) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Zoho's scheduled online backup solution is not configured hence disabling the scheduled backup task !!! Configured archive_command is :: ["
                        + archive_command
                        + "]"
                  );
                  enabled = false;
               }
            } else if (!archive_command.equals("if [ -f \"archive.sh\" ]; then sh archive.sh \"%p\" \"%f\"; else echo \"archive script not found\"; fi")) {
               LOGGER.log(
                  Level.SEVERE,
                  "Zoho's scheduled online backup solution is not configured hence disabling the scheduled backup task !!! Configured archive_command is :: ["
                     + archive_command
                     + "]"
               );
               enabled = false;
            }
         } else {
            String wal_levelx = this.dbAdapter.getDBSystemProperty(con, "wal_level");
            if (wal_levelx.equals("minimal")) {
               LOGGER.log(
                  Level.SEVERE,
                  "OnlineBackup schedule will be disabled since the Archiving not enabled during DB startup. To enable change the property [wal_level] to [archive]"
               );
               enabled = false;
            }
         }
      } catch (SQLException var17) {
         var17.printStackTrace();
      } catch (QueryConstructionException var18) {
         var18.printStackTrace();
      } finally {
         if (con != null) {
            try {
               con.close();
            } catch (SQLException var16) {
               var16.printStackTrace();
            }
         }
      }

      return enabled;
   }

   protected File touchFile(String fileName) throws BackupRestoreException {
      try {
         File file = new File(System.getProperty("db.home") + File.separator + "data" + File.separator + fileName);
         file.createNewFile();
         return file;
      } catch (IOException var3) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_CREATING_TOUCH_FILE, var3);
      }
   }

   @Deprecated
   @Override
   protected BackupResult doTableBackup(BackupDBParams params) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Entered doTableBackup :: [{0}]", params);
      BackupResult backupResult = null;
      BackupStatus backupStatus = getBackupStatus(params);
      String backupDir = null;

      try {
         backupDir = params.backupFolder.getCanonicalPath();
         backupResult = new BackupResult(params.zipFileName, params.backupFolder.getCanonicalPath());
      } catch (IOException var92) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_FETCHING_BACKUP_DIRECTORY_PATH, var92);
      }

      backupResult.setBackupMode(params.backupMode);
      backupResult.setBackupContentType(params.backupContentType);
      String backupFile = params.zipFileName;
      if (backupFile == null || backupFile.equals("")) {
         backupFile = this.getBackUpFileName(backupFile);
         backupFile = backupFile + ".ezip";
      }

      String backupFileName = backupFile.substring(0, backupFile.lastIndexOf("."));
      String path = backupDir + File.separator + backupFileName;

      try {
         String pgDumpPath = System.getProperty("db.home") + "/bin/pg_dump";
         OutputStreamWriter fWriter = null;
         boolean isWindows = OSCheckUtil.isWindows(OS);
         if (!this.checkBinaryForTableBackup()) {
            LOGGER.log(Level.SEVERE, "{0} is not bundled with the database.", pgDumpPath);
            throw new BackupRestoreException(BackupErrors.DUMP_BINARY_NOT_FOUND);
         } else {
            File file = new File(path);
            File zipFile = new File(path + ".ezip");
            if (!zipFile.exists() && !file.exists() && !file.isDirectory()) {
               file.mkdirs();
               this.fileCleanUpTracker.addToCleanupOnStartup(file.toPath());
               if (this.backupRestoreHandler != null) {
                  String version = this.backupRestoreHandler.getCurrentVersion();
                  if (version == null) {
                     LOGGER.severe("Current version cannot be null. Provide proper version.");
                     backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_TERMINATED);
                     return backupResult;
                  }

                  Properties versionProp = new Properties();
                  versionProp.put("handler", this.backupRestoreHandler.getClass().getName());
                  versionProp.put("version", version);

                  try {
                     FileUtils.writeToFile(new File(path + File.separator + "version.conf"), versionProp, "version properties");
                  } catch (IOException var91) {
                     throw new BackupRestoreException(BackupErrors.PROBLEM_WRITING_VERSION_PROPERTIES, var91);
                  }
               }

               try (Connection conn = this.dataSource.getConnection()) {
                  LOGGER.log(Level.INFO, "Backup DB started...");
                  if (BackupDB.SHOW_STATUS) {
                     ConsoleOut.println("Backup DB started...");
                  }

                  if (!BackupDB.BACKUP_DB_USING_SCRIPTS) {
                     this.startBackup(conn, params.zipFileName);
                  }

                  List<String> tableList = this.getTableNamesForBackUp();
                  String[] tableNames = tableList.toArray(new String[0]);
                  Properties properties = this.dbAdapter.getDBProps();
                  String username = properties.getProperty("username");
                  String password = properties.getProperty("password", "");
                  String url = properties.getProperty("url");
                  if (url.contains("?")) {
                     url = url.substring(0, url.indexOf("?"));
                  }

                  String hostName = (String)properties.get("Server");
                  Integer port = (Integer)properties.get("Port");
                  String database = url.substring(url.lastIndexOf("/") + 1, url.length());
                  Properties props = new Properties();
                  int index = 0;
                  int fileSerial = 0;
                  Properties envProp = new Properties();
                  envProp.setProperty("PGPASSWORD", password);
                  BaseConnection baseConnection = null;
                  if (conn instanceof WrappedConnection) {
                     LogicalConnection logicalConnection = (LogicalConnection)((WrappedConnection)conn).getConnection(0);
                     baseConnection = (BaseConnection)logicalConnection.getPhysicalConnection();
                  } else {
                     LogicalConnection logicalConnection = (LogicalConnection)conn;
                     baseConnection = (BaseConnection)logicalConnection.getPhysicalConnection();
                  }

                  CopyManager copyManager = new CopyManager(baseConnection);
                  List<String> dumpcmd = new ArrayList<>();
                  List<String> srccmd = null;
                  int flag = 0;
                  dumpcmd.add(pgDumpPath);
                  dumpcmd.add("-U" + username);
                  if (!hostName.equals("localhost")) {
                     dumpcmd.add("-h");
                     dumpcmd.add(hostName);
                  } else {
                     String hostAddress = this.dbInitializer.getHostAddressName(hostName);
                     LOGGER.log(Level.INFO, "hostAddress of localhost is {0}", hostAddress);
                     dumpcmd.add("-h");
                     dumpcmd.add(hostAddress);
                  }

                  dumpcmd.add("--port=" + port);
                  dumpcmd.add("--no-owner");
                  dumpcmd.add("-x");
                  dumpcmd.add("-w");
                  dumpcmd.add("-s");
                  List<String> var108 = new ArrayList<>(dumpcmd);
                  sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_STARTED);
                  backupResult.setStartTime(System.currentTimeMillis());

                  for (String tableName : tableNames) {
                     if (!backupDBInProgress) {
                        if (BackupDB.SHOW_STATUS) {
                           ConsoleOut.println("backupDB is aborted" + path);
                        }

                        LOGGER.log(Level.SEVERE, "backupDB is aborted" + path);
                        this.fileHandler.delete(new File[]{new File(path)});
                        sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_TERMINATED);
                        backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_TERMINATED);
                        return backupResult;
                     }

                     if (flag == 1) {
                        dumpcmd = new ArrayList<>(var108);
                        flag = 0;
                     }

                     dumpcmd.add("-t");

                     try {
                        fWriter = new OutputStreamWriter(new FileOutputStream(new File(path + File.separator + tableName + ".txt")), StandardCharsets.UTF_8);
                        String dbSpecificTableName = this.sqlGenerator.getDBSpecificTableName(tableName);
                        String quotedTableName = isWindows
                              && (!isWindows || ((PostgresDBAdapter)this.dbAdapter).getIsAutoQuoteEnabled() || !dbSpecificTableName.equals(tableName))
                           ? "\\\"" + dbSpecificTableName + "\\\""
                           : dbSpecificTableName;
                        dumpcmd.add(quotedTableName);
                        copyManager.copyOut("COPY " + dbSpecificTableName + " TO STDOUT;", fWriter);
                        props.put("table" + index, dbSpecificTableName);
                        LOGGER.log(Level.INFO, "Backup table name :: " + tableName);
                        if (BackupDB.SHOW_STATUS) {
                           ConsoleOut.println("Backup table name :: " + tableName);
                        }

                        index++;
                     } finally {
                        try {
                           if (fWriter != null) {
                              fWriter.close();
                           }
                        } catch (Exception var88) {
                           var88.printStackTrace();
                        }
                     }

                     if (index % 100 == 0 || tableNames.length == index) {
                        this.createSchemaForBackup(dumpcmd, file, database, envProp, fileSerial);
                        fileSerial++;
                        flag = 1;
                     }
                  }

                  for (int i = 0; i < fileSerial; i++) {
                     this.sqlFileParser(path, "schema" + i + ".sql", tableNames);
                  }

                  if (this.sequenceNames.size() != 0) {
                     this.backupSequences(pgDumpPath, path, properties, this.sequenceNames);
                  }

                  this.addSpecXMLEntryToProps(props);
                  String oldCryptTag = PersistenceInitializer.getConfigurationValue("CryptTag") == null
                     ? "MLITE_ENCRYPT_DECRYPT"
                     : PersistenceInitializer.getConfigurationValue("CryptTag");
                  props.put("oldCryptTag", oldCryptTag);
                  FileUtils.writeToFile(new File(path + File.separator + "backuprestore.conf"), props, "Backup Tables");
                  if (!BackupDB.BACKUP_DB_USING_SCRIPTS) {
                     this.stopBackup(conn);
                  }
               } catch (IOException var96) {
                  LOGGER.log(Level.SEVERE, "Problem while writing spec.xml or backuprestore.conf");
                  throw new BackupRestoreException(BackupErrors.PROBLEM_GENERATING_BACKUPRESTORE_PROPS, var96);
               } catch (SQLException var97) {
                  LOGGER.log(Level.SEVERE, "Unable to retrieve tables from DB");
                  if (BackupDB.SHOW_STATUS) {
                     ConsoleOut.println("Unable to retrieve tables from DB");
                  }

                  throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var97);
               }

               List<String> dirs = new ArrayList<>();
               dirs.add(path);

               try {
                  sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.GOING_TO_CREATE_BACKUPZIP);
                  this.zip(params.backupFolder, backupFile, new File(path), false, true, null, null, params.archivePassword, params.archiveEncAlgo);
                  sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUPZIP_CREATION_COMPLETED);
               } catch (Exception var89) {
                  throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_ZIPPING, var89);
               } finally {
                  this.fileHandler.delete(new File[]{new File(path)});
               }

               LOGGER.log(Level.INFO, "Backup File {0}", path + ".ezip");
               params.backupSize = new File(params.backupFolder, params.zipFileName).length();
               params.backupEndTime = System.currentTimeMillis();
               backupResult.setBackupSize(params.backupSize);
               backupResult.setEndTime(params.backupEndTime);
               backupResult.calculateDuration();
               backupResult.setBackupStatus(BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
               backupStatus.setBackupEndTime(params.backupEndTime);
               sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED);
               LOGGER.log(Level.INFO, "Exiting doTableBackup with backupResult :: {0}", backupResult);
               return backupResult;
            } else {
               LOGGER.log(Level.INFO, "Already a file/directory with this name [{0}] is found. Take the backup after a minute.", path);
               throw new BackupRestoreException(BackupErrors.BACKUP_FILE_ALREADY_EXISTS);
            }
         }
      } catch (BackupRestoreException var98) {
         this.fileHandler.delete(new File[]{new File(path)});
         sendBackupStatusNotification(backupStatus, BackupRestoreConfigurations.BACKUP_STATUS.BACKUP_PROCESS_FAILED);
         backupResult.setBackupStatus(backupStatus.getStatus());
         throw var98;
      }
   }

   protected void sqlFileParser(String path, String fileName, String[] tableNames) throws BackupRestoreException {
      BufferedReader sqlReader = null;
      BufferedWriter ddlWriter = null;
      BufferedWriter constraintWriter = null;
      int stmtType = 0;

      try {
         File createTableFile = new File(path + File.separator + "table_create.sql");
         File constraintsFile = new File(path + File.separator + "table_constrains.sql");
         String str = "";
         sqlReader = new BufferedReader(new FileReader(new File(path + File.separator + fileName)));
         if (createTableFile.exists()) {
            ddlWriter = new BufferedWriter(new FileWriter(createTableFile, true));
         } else {
            ddlWriter = new BufferedWriter(new FileWriter(createTableFile));
         }

         if (constraintsFile.exists()) {
            constraintWriter = new BufferedWriter(new FileWriter(constraintsFile, true));
         } else {
            constraintWriter = new BufferedWriter(new FileWriter(constraintsFile));
         }

         while ((str = sqlReader.readLine()) != null) {
            if (!str.startsWith("--")) {
               if (str.startsWith("SET")) {
                  this.writeToStream(ddlWriter, str);
                  this.writeToStream(constraintWriter, str);
               } else {
                  if (str.startsWith("CREATE TABLE") || str.startsWith("CREATE SEQUENCE")) {
                     this.writeToStream(ddlWriter, str);
                     stmtType = 1;
                     continue;
                  }

                  if (str.startsWith("ALTER TABLE") || str.startsWith("CREATE INDEX")) {
                     this.writeToStream(constraintWriter, str);
                     stmtType = 2;
                     continue;
                  }

                  if (str.startsWith("ALTER SEQUENCE")) {
                     String tableName = str.substring(str.lastIndexOf("OWNED BY") + "OWNED BY".length(), str.lastIndexOf(".")).trim();
                     if (tableName.contains(".")) {
                        tableName = tableName.substring(tableName.indexOf(46) + 1);
                     }

                     String seqenceName = str.substring(str.indexOf("SEQUENCE") + "SEQUENCE".length(), str.indexOf("OWNED BY")).trim();
                     if (this.contains(tableNames, tableName)) {
                        this.addSequenceName(seqenceName);
                        this.writeToStream(constraintWriter, str);
                        stmtType = 2;
                        continue;
                     }
                  }
               }

               if (stmtType == 1) {
                  this.writeToStream(ddlWriter, str);
               } else if (stmtType == 2) {
                  this.writeToStream(constraintWriter, str);
               }
            }
         }
      } catch (IOException var26) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_WRITING_SQL_FILE, var26);
      } finally {
         if (ddlWriter != null) {
            try {
               ddlWriter.close();
            } catch (IOException var25) {
               var25.printStackTrace();
            }
         }

         if (constraintWriter != null) {
            try {
               constraintWriter.close();
            } catch (IOException var24) {
               var24.printStackTrace();
            }
         }

         if (sqlReader != null) {
            try {
               sqlReader.close();
            } catch (IOException var23) {
               var23.printStackTrace();
            }
         }

         new File(path + File.separator + fileName).delete();
      }
   }

   protected void createSchemaForBackup(List<String> dumpcmd, File file, String database, Properties envProp, int fileSerial) throws BackupRestoreException {
      try {
         dumpcmd.add("-f");
         dumpcmd.add(file.getCanonicalPath() + File.separator + "schema" + fileSerial + ".sql");
         dumpcmd.add(database);
         LOGGER.log(Level.INFO, "Command to be executed {0}", dumpcmd);
         this.executeCommand(dumpcmd, envProp, " ignored.");
         LOGGER.log(Level.INFO, "Creating SQL files for restore......Tables in range :" + fileSerial * 100 + "-" + (fileSerial + 1) * 100);
      } catch (Exception var7) {
         if (BackupDB.SHOW_STATUS) {
            ConsoleOut.println("Unable to create table-schema from DB");
         }

         LOGGER.log(Level.SEVERE, "Unable to create table-schema from DB");
         throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var7);
      }
   }

   protected void writeToStream(BufferedWriter bwriter, String str) throws IOException {
      try {
         bwriter.write(str);
         bwriter.newLine();
         bwriter.flush();
      } catch (IOException var4) {
         var4.printStackTrace();
         throw var4;
      }
   }

   public boolean checkBinaryForTableBackup() {
      String pgdumpPath = System.getProperty("db.home") + File.separator + "bin" + File.separator + "pg_dump";
      if (OSCheckUtil.isWindows(OS)) {
         pgdumpPath = pgdumpPath + ".exe";
      }

      return new File(pgdumpPath).exists();
   }

   private boolean isArchiveScriptExists() {
      String archiveFileName = "archive";
      if (OSCheckUtil.isWindows(OSCheckUtil.getOS())) {
         archiveFileName = archiveFileName + ".bat";
      } else {
         archiveFileName = archiveFileName + ".sh";
      }

      File archiveScript = new File(System.getProperty("db.home") + File.separator + "data" + File.separator + archiveFileName);
      if (archiveScript.exists()) {
         LOGGER.log(Level.INFO, "Archive Script exists");
         return true;
      } else {
         LOGGER.log(Level.INFO, "Archive Script does not exists");
         return false;
      }
   }

   @Override
   public boolean isValid(Properties backupProps) throws BackupRestoreException {
      boolean isValid = false;
      boolean isBundled = false;
      boolean isDumpBackup = false;
      isBundled = this.dbAdapter.isBundledDB();
      isDumpBackup = backupProps.getProperty("backup.content.type").equals("dump");
      if (isBundled) {
         if (isDumpBackup) {
            isValid = true;
         } else {
            isValid = this.isWALBackupEnabledInDB(true);
         }
      } else {
         if (!isDumpBackup) {
            LOGGER.log(Level.SEVERE, "Postgres Online Backup doesnot support binary backup for installed DB");
            throw new BackupRestoreException(BackupErrors.DATABASE_BACKUP_MISCONFIGURED);
         }

         if (!BackupDB.BACKUP_DB_USING_SCRIPTS) {
            isValid = this.isWALBackupEnabledInDB(false);
         } else {
            isValid = true;
         }
      }

      if (isValid) {
         if (isDumpBackup) {
            if (!this.checkBinaryForTableBackup()) {
               LOGGER.log(Level.SEVERE, "pg_dump not found.");
               throw new BackupRestoreException(BackupErrors.DUMP_BINARY_NOT_FOUND);
            }
         } else {
            if (!this.isArchiveScriptExists()) {
               LOGGER.log(Level.SEVERE, "Archive Script not found at " + System.getProperty("db.home") + File.separator + "data");
               throw new BackupRestoreException(BackupErrors.ARCHIVE_SCRIPT_NOT_FOUND);
            }

            if (!this.checkBinaryForFullBackup()) {
               LOGGER.log(Level.SEVERE, "pg_basebackup not found.");
               throw new BackupRestoreException(BackupErrors.FULL_BINARY_NOT_FOUND);
            }

            try {
               this.enableReplicationInPostgres();
            } catch (IOException var6) {
               throw new BackupRestoreException(BackupErrors.PROBLEM_ENABLING_REPLICATION, var6);
            }
         }
      }

      return isValid;
   }

   @Override
   public void enableIncrementalBackup() throws BackupRestoreException {
      if (this.createTouchFile("incremental_backup_disabled", "incremental_backup")) {
         LOGGER.log(Level.INFO, "IncrementalBackup enabled successfully");
      } else {
         LOGGER.log(Level.INFO, "Incremental Backup is already enabled.");
      }
   }

   @Override
   public void disableIncrementalBackup() throws BackupRestoreException {
      if (this.createTouchFile("incremental_backup", "incremental_backup_disabled")) {
         LOGGER.log(Level.INFO, "IncrementalBackup disabled successfully");
      } else {
         LOGGER.log(Level.INFO, "Incremental Backup is already disabled.");
      }
   }

   @Override
   public void cleanBackupConfigFiles() throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Deleting the touchFiles");

      try {
         if (this.dbAdapter != null && this.dbAdapter.isBundledDB()) {
            File touchFile = new File(System.getProperty("db.home") + File.separator + "data" + File.separator + "full_backup");
            this.deleteTouchFile(touchFile);
            touchFile = new File(System.getProperty("db.home") + File.separator + "data" + File.separator + "incremental_backup");
            this.deleteTouchFile(touchFile);
            touchFile = new File(System.getProperty("db.home") + File.separator + "data" + File.separator + "incremental_backup_disabled");
            this.deleteTouchFile(touchFile);
            if (!HAHelper.isDataBaseHAEnabled()) {
               PostgresConfUtil.revokeAccessForHost("127.0.0.1/32", "replication", true);
               if (OSCheckUtil.getOS() == 1) {
                  PostgresConfUtil.revokeAccessForHost("", "replication", true);
               }

               InetAddress address = InetAddress.getByName("localhost");
               if (address instanceof Inet6Address) {
                  PostgresConfUtil.revokeAccessForHost("::1/128", "replication", true);
               }
            }
         }
      } catch (Exception var3) {
         throw new BackupRestoreException(BackupErrors.PROBLEM_DISABLING_REPLICATION, var3);
      }
   }

   private boolean createTouchFile(String fromFileName, String toFileName) throws BackupRestoreException {
      boolean isCreated = false;
      File fromFile = new File(System.getProperty("db.home") + File.separator + "data" + File.separator + fromFileName);
      File toFile = new File(System.getProperty("db.home") + File.separator + "data" + File.separator + toFileName);
      if (toFile.exists()) {
         isCreated = false;
      }

      if (fromFile.exists()) {
         if (!fromFile.renameTo(toFile)) {
            LOGGER.log(Level.SEVERE, "Unable to rename the the file [" + fromFile + "] to [" + toFile + "]");
            throw new BackupRestoreException(BackupErrors.PROBLEM_RENAMING_TOUCH_FILE);
         }
      } else {
         try {
            toFile.createNewFile();
         } catch (IOException var7) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_CREATING_TOUCH_FILE, var7);
         }

         isCreated = true;
      }

      return isCreated;
   }

   public boolean checkBinaryForFullBackup() {
      String pgdumpPath = System.getProperty("db.home") + File.separator + "bin" + File.separator + "pg_basebackup";
      if (OSCheckUtil.isWindows(OS)) {
         pgdumpPath = pgdumpPath + ".exe";
      }

      return new File(pgdumpPath).exists();
   }

   protected void backupSequences(String pgDumpPath, String backupPath, Properties dbProps, List<String> sequenceNames) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Going to backup the sequences :: {0}", sequenceNames);
      String username = dbProps.getProperty("username");
      String password = dbProps.getProperty("password", "");
      String url = dbProps.getProperty("url");
      if (url.contains("?")) {
         url = url.substring(0, url.indexOf("?"));
      }

      String hostName = (String)dbProps.get("Server");
      Integer port = (Integer)dbProps.get("Port");
      String database = url.substring(url.lastIndexOf("/") + 1, url.length());
      Properties envProp = new Properties();
      envProp.setProperty("PGPASSWORD", password);
      List<String> dumpcmd = new ArrayList<>();
      dumpcmd.add(pgDumpPath);
      dumpcmd.add("-U" + username);
      if (!hostName.equals("localhost")) {
         dumpcmd.add("-h");
         dumpcmd.add(hostName);
      } else {
         String hostAddress = null;

         try {
            hostAddress = this.dbInitializer.getHostAddressName(hostName);
         } catch (IOException var17) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_RESOLVING_HOSTNAME, var17);
         }

         LOGGER.log(Level.INFO, "hostAddress of localhost is {0}", hostAddress);
         dumpcmd.add("-h");
         dumpcmd.add(hostAddress);
      }

      dumpcmd.add("--port=" + port);
      dumpcmd.add("-w");
      dumpcmd.add("-a");
      int fileIndex = 0;
      int seqCount = 1;

      while (seqCount <= sequenceNames.size()) {
         List<String> seqCommand = new ArrayList<>();
         seqCommand.addAll(dumpcmd);

         while (seqCount <= sequenceNames.size()) {
            seqCommand.add("-t");
            seqCommand.add(sequenceNames.get(seqCount - 1));
            if (seqCount % 100 == 0) {
               seqCount++;
               break;
            }

            seqCount++;
         }

         try {
            seqCommand.add("-f");
            seqCommand.add(new File(backupPath).getCanonicalPath() + File.separator + "sequences_" + fileIndex + ".sql");
            seqCommand.add(database);
            LOGGER.log(Level.INFO, "Going to execute command {0}", seqCommand);
            this.executeCommand(seqCommand, envProp, " ignored.");
            if (BackupDB.SHOW_STATUS) {
               ConsoleOut.println("Creating sequence file for restore.... sequences_" + fileIndex + ".sql");
            }

            LOGGER.log(Level.INFO, "Creating sequence file for restore.... sequences_" + fileIndex + ".sql");
            fileIndex++;
         } catch (Exception var18) {
            if (BackupDB.SHOW_STATUS) {
               ConsoleOut.println("Unable to fetch sequence data from DB");
            }

            LOGGER.log(Level.SEVERE, "Unable to fetch sequence data from DB");
            throw new BackupRestoreException(BackupErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var18);
         }
      }
   }

   protected void enableReplicationInPostgres() throws IOException {
      if (!isReplicationEnabled) {
         Properties props = this.dbAdapter.getDBProps();
         String username = props.getProperty("username");
         String authMode = props.getProperty("db.default.authmode", "md5");
         PostgresConfUtil.grantAccessForHost("127.0.0.1/32", "replication", username, authMode, "host", true);
         if (OSCheckUtil.getOS() == 1) {
            PostgresConfUtil.grantAccessForHost("", "replication", username, authMode, "local", true);
         }

         InetAddress address = InetAddress.getByName("localhost");
         if (address instanceof Inet6Address) {
            PostgresConfUtil.grantAccessForHost("::1/128", "replication", username, authMode, "host", true);
         }

         isReplicationEnabled = true;
      }
   }

   protected void addSequenceName(String sequenceName) {
      if (!this.sequenceNames.contains(sequenceName)) {
         this.sequenceNames.add(sequenceName);
      }
   }

   protected boolean contains(String[] tableNames, String tableNameToSearch) {
      for (String tableName : tableNames) {
         if (tableName.equalsIgnoreCase(tableNameToSearch)) {
            return true;
         }
      }

      return false;
   }

   protected void deleteTouchFile(File touchFile) throws BackupRestoreException {
      if (touchFile.exists()) {
         boolean isDeleted = this.fileHandler.delete(new File[]{touchFile});
         if (!isDeleted) {
            throw new BackupRestoreException(BackupErrors.PROBLEM_DELETING_TOUCH_FILE);
         }

         LOGGER.log(Level.INFO, "Deleted file :: [{0}]", touchFile.getAbsolutePath());
      }
   }
}
