package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.AbstractRestoreHandler;
import com.adventnet.db.adapter.BackupRestoreConfigurations;
import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.BackupRestoreUtil;
import com.adventnet.db.adapter.RestoreDBParams;
import com.adventnet.db.adapter.RestoreErrors;
import com.adventnet.db.adapter.RestoreResult;
import com.adventnet.db.adapter.RestoreStatus;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.conf.Configuration;
import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.OSCheckUtil;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FilenameUtils;

public class MysqlRestoreHandler extends AbstractRestoreHandler {
   private static final Logger LOGGER = Logger.getLogger(MysqlRestoreHandler.class.getName());
   public static final int OS = OSCheckUtil.getOS();
   protected boolean endsWithEZIP = true;

   @Override
   protected RestoreResult restoreDBBackup(RestoreDBParams rdbp) throws BackupRestoreException {
      this.endsWithEZIP = rdbp.getSourceFile().endsWith(".ezip");
      LOGGER.log(Level.INFO, "Entered restoreBackup for [{0}]", rdbp.toString());
      String myCnf = System.getProperty("db.home") + File.separator + "bin" + File.separator + "my.cnf";
      boolean isLoopBackAddress = ((MysqlDBAdapter)this.dbAdapter).isLoopbackAddress();
      boolean isBundledDB = this.dbAdapter.isBundledDB();
      RestoreResult restoreResult = new RestoreResult(rdbp.getSourceFile());
      RestoreStatus restoreStatus = getRestoreStatus(rdbp);
      restoreResult.setBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY);
      restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_STARTED);
      restoreResult.setRestoreStatus(restoreStatus.getStatus());
      this.sendRestoreNotification(restoreStatus);

      try {
         if (!isBundledDB && !OSCheckUtil.isWindows(OS) && isLoopBackAddress) {
            File f = new File(myCnf);
            if (!f.exists()) {
               LOGGER.log(Level.SEVERE, "Restore failed for Installed DB :: Required file my.cnf not found at :: [{0}]", myCnf);
               throw new BackupRestoreException(RestoreErrors.INSTALLED_DB_CONF_FILE_NOT_FOUND);
            }
         }

         boolean isServerStarted = false;

         try {
            isServerStarted = this.dbInitializer.isServerStarted();
         } catch (IOException var35) {
            throw new BackupRestoreException(RestoreErrors.PROBLEM_CHECKING_DB_SERVER_STATUS, var35);
         }

         if (!isServerStarted) {
            LOGGER.log(Level.SEVERE, "Mysql DB Server is not running, hence please start the Database and then try restoring ...");
            throw new BackupRestoreException(RestoreErrors.DATABASE_NOT_RUNNING);
         }

         Properties properties = this.dbAdapter.getDBProps();
         String username = properties.getProperty("username");
         String password = properties.getProperty("password", "");
         String url = properties.getProperty("url");
         if (url.contains("?")) {
            url = url.substring(0, url.indexOf("?"));
         }

         String hostName = (String)properties.get("Server");
         String sockPath = System.getProperty("db.home") + File.separator + "tmp" + File.separator + "mysql.sock";
         Integer port = (Integer)properties.get("Port");
         String database = url.substring(url.lastIndexOf("/") + 1, url.length());
         File tempDirectory = this.getTempBackupDirectory();
         File fullIndexFile = new File(tempDirectory, "full_index.props");
         File incrementalIndexFile = new File(tempDirectory, "incremental_index.props");
         boolean isIncrementalBackup = incrementalIndexFile.exists();
         boolean isFullBackup = fullIndexFile.exists();
         String backupZipFolder = new File(rdbp.getSourceFile()).getParent();
         String mysqlPath = System.getProperty("db.home") + File.separator + "bin" + File.separator + "mysql";
         if (OSCheckUtil.isWindows(OS)) {
            mysqlPath = mysqlPath + ".exe";
         }

         File file = new File(mysqlPath);
         if (!file.exists()) {
            LOGGER.log(Level.SEVERE, "mysql not found at :: {0}", mysqlPath);
            throw new BackupRestoreException(RestoreErrors.RESTORE_BINARY_NOT_FOUND);
         }

         if (!isFullBackup && !isIncrementalBackup) {
            LOGGER.log(Level.SEVERE, "This is neither a Full nor a Incremental Backup file, hence it cannot be restored using MysqlBackupHandler");
            throw new BackupRestoreException(RestoreErrors.UNSUPPORTED_RESTORE_TYPE);
         }

         File propFile = isFullBackup ? fullIndexFile : incrementalIndexFile;

         Properties indexProps;
         try {
            indexProps = FileUtils.readPropertyFile(propFile);
         } catch (IOException var34) {
            throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_CHECKING_FILE_IN_ZIP, var34);
         }

         String newDBName = database + "_old";
         restoreStatus.setRestoreStartTime(System.currentTimeMillis());
         restoreResult.setStartTime(restoreStatus.getRestoreStartTime());
         if (isFullBackup) {
            LOGGER.log(Level.INFO, "This is a FullBackupZip");
            if (!this.isBackupCompatible(rdbp.getSourceFile(), rdbp.getResetMickeyType(), rdbp.getArchivePassword())) {
               LOGGER.log(Level.SEVERE, "This backup is not compatible to this version of the product and hence it cannot be restored");
               throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
            }

            if (isBundledDB) {
               LOGGER.log(Level.INFO, "Preparing RestoreDB");
               LOGGER.log(
                  Level.INFO, "Moving database :: " + database + " to " + newDBName + " for safety reasons. Can be deleted manually after successful restore"
               );
               boolean renameDBResult = this.renameDatabase(port, hostName, username, password, database, newDBName);
               restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.MOVING_DATABASE);
               restoreResult.setRestoreStatus(restoreStatus.getStatus());
               this.sendRestoreNotification(restoreStatus);
               if (renameDBResult) {
                  LOGGER.log(Level.INFO, "Previous working copy of database moved to {0}", newDBName);
               } else {
                  LOGGER.log(Level.SEVERE, "Previous working copy of database will not be found after restore. Data will be lost it restore fails");
               }
            }

            LOGGER.log(Level.INFO, "Starting RestoreDB");
            this.replaceUDTFiles(rdbp.getSourceFile(), rdbp.getArchivePassword());
            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.GOING_TO_UNZIP_BACKUPZIP);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
            this.restoreFile(
               username, password, hostName, sockPath, port, database, new File(rdbp.getSourceFile()).getAbsolutePath(), rdbp.getArchivePassword()
            );
            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.UNZIP_BACKUPZIP_COMPLETED);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
         } else {
            LOGGER.log(Level.INFO, "This is an Incremental BackupZip");
            File fullBackupZipFile = new File(backupZipFolder, indexProps.getProperty("fullbackup_zipname"));
            LOGGER.log(Level.INFO, "fullBackupZipFile :: [{0}], exists :: [{1}]", new Object[]{fullBackupZipFile, fullBackupZipFile.exists()});
            String[] previousIncrBackupZipFileNames = null;
            if (!indexProps.getProperty("previous_incr_backup_zipnames", "").equals("")) {
               previousIncrBackupZipFileNames = indexProps.getProperty("previous_incr_backup_zipnames", "").split(",");
               LOGGER.log(Level.INFO, "previousIncrBackupZipFileNames :: {0}", Arrays.toString((Object[])previousIncrBackupZipFileNames));
            }

            File[] previousIncrBackupZipFiles = null;
            if (previousIncrBackupZipFileNames != null) {
               previousIncrBackupZipFiles = new File[previousIncrBackupZipFileNames.length];
               boolean allDependentZipsAvailable = true;
               allDependentZipsAvailable = allDependentZipsAvailable && fullBackupZipFile.exists();
               LOGGER.log(Level.INFO, "allDependentZipsAvailable :: {0}", allDependentZipsAvailable);
               LOGGER.log(Level.INFO, "length :: {0}", previousIncrBackupZipFileNames.length);
               LOGGER.log(Level.INFO, "backupZipFolder :: {0}", backupZipFolder);

               for (int index = 0; allDependentZipsAvailable && index < previousIncrBackupZipFileNames.length; index++) {
                  String prevIncrBackupFileName = previousIncrBackupZipFileNames[index];
                  previousIncrBackupZipFiles[index] = new File(backupZipFolder, prevIncrBackupFileName);
                  LOGGER.log(
                     Level.INFO,
                     "index :: {0}, zipFile :: [{1}] exists() :: {2}",
                     new Object[]{index, previousIncrBackupZipFileNames[index], previousIncrBackupZipFiles[index].exists()}
                  );
                  allDependentZipsAvailable = allDependentZipsAvailable && previousIncrBackupZipFiles[index].exists();
               }

               if (!allDependentZipsAvailable) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Some/All of the dependent backup zips ["
                        + fullBackupZipFile
                        + ", "
                        + Arrays.toString((Object[])previousIncrBackupZipFileNames)
                        + "] are not found in the parent folder of this backupZipFileName :: ["
                        + rdbp.getSourceFile()
                        + "], hence it cannot be restored."
                  );
                  throw new BackupRestoreException(RestoreErrors.MISSING_DEPENDENT_BACKUPS);
               }
            } else if (!fullBackupZipFile.exists()) {
               LOGGER.log(
                  Level.SEVERE,
                  "Full backup zip ["
                     + fullBackupZipFile
                     + "] is not found in the parent folder of this backupZipFileName :: ["
                     + rdbp.getSourceFile()
                     + "], hence it cannot be restored."
               );
               throw new BackupRestoreException(RestoreErrors.MISSING_DEPENDENT_BACKUPS);
            }

            if (!this.isBackupCompatible(fullBackupZipFile.toString(), rdbp.getResetMickeyType(), rdbp.getArchivePassword())) {
               LOGGER.log(Level.SEVERE, "This backup is not compatible to this version of the product and hence it cannot be restored");
               throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
            }

            LOGGER.log(Level.INFO, "Preparing RestoreDB");
            LOGGER.log(
               Level.INFO, "Moving database :: " + database + " to " + newDBName + " for safety reasons. Can be deleted manually after successful restore"
            );
            boolean renameDBResult = this.renameDatabase(port, hostName, username, password, database, newDBName);
            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.MOVING_DATABASE);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
            if (renameDBResult) {
               LOGGER.log(Level.INFO, "Previous working copy of database moved to {0}", newDBName);
            } else {
               LOGGER.log(Level.SEVERE, "Previous working copy of database will not be found after restore. Data will be lost it restore fails");
            }

            LOGGER.log(Level.INFO, "Starting RestoreDB");
            this.replaceUDTFiles(fullBackupZipFile.getAbsolutePath(), rdbp.getArchivePassword());
            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.GOING_TO_UNZIP_BACKUPZIP);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
            this.restoreFile(
               username,
               password,
               hostName,
               sockPath,
               port,
               database,
               new File(backupZipFolder, fullBackupZipFile.getName()).getAbsolutePath(),
               rdbp.getArchivePassword()
            );
            if (previousIncrBackupZipFiles != null) {
               for (File prevIncrBackupZipFile : previousIncrBackupZipFiles) {
                  this.restoreFile(
                     username,
                     password,
                     hostName,
                     sockPath,
                     port,
                     database,
                     new File(backupZipFolder, prevIncrBackupZipFile.getName()).getAbsolutePath(),
                     rdbp.getArchivePassword()
                  );
               }
            }

            this.restoreFile(username, password, hostName, sockPath, port, database, rdbp.getSourceFile(), rdbp.getArchivePassword());
            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.UNZIP_BACKUPZIP_COMPLETED);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
         }

         LOGGER.log(Level.INFO, "Finishing RestoreDB");
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_SUCCESSFULLY_COMPLETED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         restoreStatus.setRestoreEndTime(System.currentTimeMillis());
         restoreResult.setEndTime(restoreStatus.getRestoreEndTime());
         restoreResult.calculateDuration();
         restoreResult.setDataDirectory(new File(System.getProperty("db.home") + File.separator + "data"));
      } catch (BackupRestoreException var36) {
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         throw var36;
      }

      LOGGER.log(Level.INFO, "Exiting restoreBackup with restoreResult :: {0}", restoreResult.toString());
      return restoreResult;
   }

   private void restoreFile(
      String username, String password, String hostName, String sockPath, int port, String database, String zipFile, String archivePassword
   ) throws BackupRestoreException {
      String mysqlPath = System.getProperty("db.home") + File.separator + "bin" + File.separator + "mysql";
      String sqlFileName = new File(zipFile).getName().substring(0, new File(zipFile).getName().length() - (this.endsWithEZIP ? 4 : 3)) + "sql";
      boolean isLoopBackAddress = ((MysqlDBAdapter)this.dbAdapter).isLoopbackAddress();
      String myCnf = System.getProperty("db.home") + File.separator + "bin" + File.separator + "my.cnf";
      boolean isBundledDB = this.dbAdapter.isBundledDB();
      List<String> includeFileList = new ArrayList<>();
      includeFileList.add(sqlFileName);
      this.unZip(new File(zipFile), new File(zipFile).getParentFile(), includeFileList, null, archivePassword);
      String sqlFilePath = zipFile.substring(0, zipFile.length() - (this.endsWithEZIP ? 4 : 3)) + "sql";
      List<String> commandList = new ArrayList<>();
      commandList.add(mysqlPath);
      if (isLoopBackAddress && !isBundledDB && !OSCheckUtil.isWindows(OS)) {
         commandList.add("--defaults-file=" + myCnf);
      } else {
         commandList.add("--no-defaults");
      }

      commandList.add("--quick");
      commandList.add("--user=" + username);
      commandList.add("--password=" + password);
      commandList.add("--port=" + port);
      commandList.add("--host=" + hostName);
      commandList.add("--force");
      if (isBundledDB && !OSCheckUtil.isWindows(OS)) {
         commandList.add("-S");
         commandList.add(sockPath);
      }

      commandList.add(database);
      commandList.add("-e");
      if (OSCheckUtil.isWindows(OS)) {
         sqlFilePath = sqlFilePath.replaceAll("\\\\", "/");
         commandList.add("\"SET AUTOCOMMIT = 0;SET FOREIGN_KEY_CHECKS=0;SOURCE " + sqlFilePath + ";SET FOREIGN_KEY_CHECKS=1;COMMIT;SET AUTOCOMMIT = 1;\"");
      } else {
         commandList.add("SET AUTOCOMMIT = 0;SET FOREIGN_KEY_CHECKS=0;SOURCE " + sqlFilePath + ";SET FOREIGN_KEY_CHECKS=1;COMMIT;SET AUTOCOMMIT = 1;");
      }

      try {
         this.executeCommand(commandList);
      } catch (Exception var18) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var18);
      }

      this.fileHandler.delete(new File[]{new File(sqlFilePath)});
      LOGGER.log(Level.INFO, "Restored :: [{0}]", sqlFilePath);
   }

   private boolean renameDatabase(int port, String host, String userName, String passwd, String oldDBName, String newDBName) throws BackupRestoreException {
      List<?> tableList = null;
      Connection c = null;
      Statement s = null;
      boolean result = false;

      try {
         c = this.dataSource.getConnection();
         LOGGER.log(Level.INFO, "Attempting to create database :: {0}", newDBName);
         boolean isDBExists = this.dbAdapter.getAllDatabaseNames(c).contains(newDBName);
         s = c.createStatement();
         if (isDBExists) {
            LOGGER.log(Level.INFO, "{0} already found. Dropping it", newDBName);
            s.execute("DROP DATABASE " + newDBName);
         }

         ((MySqlDBInitializer)this.dbInitializer).createDB(port, host, userName, passwd, newDBName);
         LOGGER.log(Level.INFO, "{0} created successfully", newDBName);

         for (String tableName : this.dbAdapter.getTables(c, oldDBName)) {
            s.execute("RENAME TABLE " + oldDBName + "." + tableName + " TO " + newDBName + "." + tableName);
            LOGGER.log(Level.INFO, "Renamed table :: {0}", tableName);
         }

         result = true;
      } catch (SQLException var24) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var24);
      } finally {
         if (s != null) {
            try {
               s.close();
            } catch (SQLException var23) {
               var23.printStackTrace();
            }
         }

         if (c != null) {
            try {
               c.close();
            } catch (SQLException var22) {
               var22.printStackTrace();
            }
         }
      }

      return result;
   }

   private void executeCommand(List<String> commandList) throws Exception {
      try {
         this.executeCommand(commandList, null, null);
      } catch (BackupRestoreException var6) {
         int index = -1;

         for (String str : commandList) {
            if (str.startsWith("--password")) {
               index = commandList.indexOf(str);
               break;
            }
         }

         if (index != -1) {
            commandList.set(index, "--password=********");
         }

         LOGGER.log(Level.SEVERE, "Unable to execute command ", commandList);
         throw var6;
      }
   }

   @Override
   protected RestoreDBParams preRestoreDB(String backupZipName, String password) throws BackupRestoreException {
      RestoreDBParams rdbp = super.preRestoreDB(backupZipName, password);
      String dbParamsFileName = PersistenceInitializer.getDBParamsFilePath();
      Properties dbProps = null;

      try {
         dbProps = PersistenceInitializer.getDBProps(dbParamsFileName);
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      try {
         boolean startDB = Boolean.parseBoolean(PersistenceInitializer.getConfigurationValue("StartDBServer"));
         File tempDirectory = this.getTempBackupDirectory();
         File fullIndexPropFile = new File(tempDirectory, "full_index.props");
         File incrementalIndexPropFile = new File(tempDirectory, "incremental_index.props");
         File backuprestoreFile = new File(tempDirectory, "backuprestore.conf");
         if (fullIndexPropFile.exists() || incrementalIndexPropFile.exists()) {
            rdbp.setRestoreBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY);
            rdbp.setStartDBMode(BackupRestoreConfigurations.DB_START_MODE.PRE_START_DB);
            rdbp.setRestoreBackupMode(null);
            this.setOldCryptTag(fullIndexPropFile.exists() ? fullIndexPropFile : incrementalIndexPropFile, rdbp);
            rdbp.setInitializePersistenceType(BackupRestoreConfigurations.INIT_PERSISTENCE.BEFORE_RESTORE);
            if (startDB) {
               boolean isDBStarted = this.dbAdapter.startDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
               if (isDBStarted) {
                  this.dbAdapter.createDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
               }

               rdbp.requiresDBStop(true);
            }

            if (System.getProperty("force.restore") == null
               ? !Configuration.getBoolean("force.restore", "false")
               : !System.getProperty("force.restore").equalsIgnoreCase("true")) {
               rdbp.setResetMickeyType(BackupRestoreConfigurations.RESET_MICKEY.RESET);
               PersistenceInitializer.checkAndPrepareDatabase(this.dbAdapter, this.dataSource);
               PersistenceInitializer.initializeMickey(true);

               try {
                  String newDCInfoLocation = BackupRestoreUtil.getDynamicColumnsInfoFileLocation(SERVER_HOME + File.separator + "bin");
                  LOGGER.log(Level.INFO, "New DC File Location :: {0}", newDCInfoLocation);
               } catch (Exception var12) {
                  throw new BackupRestoreException(RestoreErrors.PROBLEM_GENERATING_DYNAMIC_COLUMN_FILE, var12);
               }
            } else {
               rdbp.setResetMickeyType(BackupRestoreConfigurations.RESET_MICKEY.NOT_APPLICABLE);
            }
         } else if (!backuprestoreFile.exists()) {
            rdbp.setRestoreBackupMode(BackupRestoreConfigurations.BACKUP_MODE.FILE_BACKUP);
         } else {
            rdbp.setRestoreBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.DUMP);
            rdbp.setStartDBMode(BackupRestoreConfigurations.DB_START_MODE.PRE_START_DB);
            rdbp.setRestoreBackupMode(null);
            rdbp.setInitializePersistenceType(BackupRestoreConfigurations.INIT_PERSISTENCE.BEFORE_RESTORE);
            rdbp.setResetMickeyType(BackupRestoreConfigurations.RESET_MICKEY.NOT_APPLICABLE);
            this.setOldCryptTag(backuprestoreFile, rdbp);
            if (startDB) {
               boolean isDBStarted = this.dbAdapter.startDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
               if (isDBStarted) {
                  this.dbAdapter.createDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
               }

               rdbp.requiresDBStop(true);
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return rdbp;
   }

   @Deprecated
   @Override
   protected RestoreResult restoreTableBackup(RestoreDBParams rdbp) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Entered restoreBackup for [{0}]", rdbp.toString());
      String myCnf = System.getProperty("db.home") + File.separator + "bin" + File.separator + "my.cnf";
      boolean isLoopBackAddress = ((MysqlDBAdapter)this.dbAdapter).isLoopbackAddress();
      boolean isBundledDB = this.dbAdapter.isBundledDB();
      RestoreResult restoreResult = new RestoreResult(rdbp.getSourceFile());
      RestoreStatus restoreStatus = getRestoreStatus(rdbp);
      restoreResult.setBackupMode(rdbp.getRestoreBackupMode());
      restoreResult.setBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.DUMP);
      restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_STARTED);
      restoreResult.setRestoreStatus(restoreStatus.getStatus());
      this.sendRestoreNotification(restoreStatus);

      try {
         if (!isBundledDB && !OSCheckUtil.isWindows(OS) && isLoopBackAddress) {
            File f = new File(myCnf);
            if (!f.exists()) {
               LOGGER.log(Level.SEVERE, "my.cnf not found at " + myCnf);
               throw new BackupRestoreException(RestoreErrors.INSTALLED_DB_CONF_FILE_NOT_FOUND);
            }
         }

         Properties props = new Properties();
         String zipFile = rdbp.getSourceFile();
         if (!this.isCompatibleVersion(zipFile, props, rdbp.getArchivePassword())) {
            LOGGER.log(Level.SEVERE, "Incompatible zip file version :: {0}", zipFile);
            throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
         }

         String path = FilenameUtils.removeExtension(zipFile);
         File file = new File(path);
         if (!file.exists() && !file.isDirectory()) {
            file.mkdirs();
         }

         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.GOING_TO_UNZIP_BACKUPZIP);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         this.unZip(new File(zipFile), new File(path), null, null, rdbp.getArchivePassword());
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.UNZIP_BACKUPZIP_COMPLETED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         ConsoleOut.println("Starting to restore the DB");
         LOGGER.log(Level.INFO, "Restore DB Started");
         String mysqlPath = System.getProperty("db.home") + "/bin/mysql";
         if (OSCheckUtil.isWindows(OS)) {
            mysqlPath = System.getProperty("db.home") + "/bin/mysql.exe";
         }

         Properties properties = this.dbAdapter.getDBProps();
         String username = properties.getProperty("username");
         String password = properties.getProperty("password", "");
         String url = properties.getProperty("url");
         if (url.contains("?")) {
            url = url.substring(0, url.indexOf("?"));
         }

         String hostName = (String)properties.get("Server");
         String sockPath = System.getProperty("db.home") + "/tmp/mysql.sock";
         Integer port = (Integer)properties.get("Port");
         String database = url.substring(url.lastIndexOf("/") + 1, url.length());
         Connection con = null;
         Statement stmt = null;

         try {
            ConsoleOut.print("Dropping Tables ...");
            con = this.dataSource.getConnection();
            stmt = con.createStatement();
            ((MysqlDBAdapter)this.dbAdapter).disableForeignKeyChecks(stmt);

            for (int i = 0; i < props.size(); i++) {
               String tableName = props.getProperty("table" + i);
               if (tableName != null) {
                  String dropSQL = null;

                  try {
                     dropSQL = this.sqlGenerator.getSQLForDrop(tableName, true);
                     this.dbAdapter.execute(stmt, dropSQL);
                     ConsoleOut.print(".");
                     LOGGER.log(Level.INFO, "Dropped table " + tableName);
                  } catch (SQLException var40) {
                     LOGGER.log(Level.INFO, "tableName " + tableName);
                     var40.printStackTrace();
                  }
               }
            }
         } catch (Exception var41) {
            LOGGER.log(Level.INFO, "Problem while Reinitializing the DB.");
            throw new BackupRestoreException(RestoreErrors.PROBLEM_REINITIALIZING_DB_SERVER, var41);
         } finally {
            if (stmt != null) {
               try {
                  stmt.close();
               } catch (SQLException var38) {
                  var38.printStackTrace();
               }
            }

            if (con != null) {
               try {
                  con.close();
               } catch (SQLException var37) {
                  var37.printStackTrace();
               }
            }
         }

         ConsoleOut.println("");
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.DROPPED_TABLES);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         ConsoleOut.print("Restoring ...");
         restoreStatus.setRestoreStartTime(System.currentTimeMillis());
         restoreResult.setStartTime(restoreStatus.getRestoreStartTime());
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_IN_PROGRESS);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         List<String> commandList = new ArrayList<>();
         commandList.add(mysqlPath);
         if (isLoopBackAddress && !isBundledDB && !OSCheckUtil.isWindows(OS)) {
            commandList.add("--defaults-file=" + myCnf);
         } else {
            commandList.add("--no-defaults");
         }

         commandList.add("--user=" + username);
         commandList.add("--password=" + password);
         commandList.add("--port=" + port);
         commandList.add("--host=" + hostName);
         if (isBundledDB && !OSCheckUtil.isWindows(OS)) {
            commandList.add("-S");
            commandList.add(sockPath);
         }

         commandList.add("--force");
         commandList.add(database);

         for (int ix = props.size() - 1; ix >= 0; ix--) {
            String tableName = props.getProperty("table" + ix);
            LOGGER.log(Level.INFO, "Restoring Table :: {0}", tableName);
            if (tableName != null) {
               String backupFile = path + "/" + tableName + ".sql";
               List<String> command = new ArrayList<>();
               command.addAll(commandList);
               command.add("-e");
               if (OSCheckUtil.isWindows(OS)) {
                  backupFile = backupFile.replaceAll("\\\\", "/");
                  command.add("\"SET AUTOCOMMIT = 0;SET FOREIGN_KEY_CHECKS=0;source " + backupFile + ";SET FOREIGN_KEY_CHECKS=1;COMMIT;SET AUTOCOMMIT = 1;\"");
               } else {
                  command.add("SET AUTOCOMMIT = 0;SET FOREIGN_KEY_CHECKS=0;source " + backupFile + ";SET FOREIGN_KEY_CHECKS=1;COMMIT;SET AUTOCOMMIT = 1;");
               }

               ConsoleOut.print(".");

               try {
                  this.executeCommand(command);
               } catch (Exception var39) {
                  throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var39);
               }

               restoreResult.addTable(tableName);
            }
         }

         ConsoleOut.println("");
         restoreStatus.setRestoreEndTime(System.currentTimeMillis());
         restoreResult.setEndTime(restoreStatus.getRestoreEndTime());
         restoreResult.calculateDuration();
         this.fileHandler.delete(new File[]{new File(path)});
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_SUCCESSFULLY_COMPLETED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
      } catch (BackupRestoreException var43) {
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         throw var43;
      }

      LOGGER.log(Level.INFO, "Exiting restoreBackup with restoreResult :: {0}", restoreResult.toString());
      return restoreResult;
   }

   @Override
   protected void postRestoreDB(RestoreDBParams rdbp) {
   }
}
