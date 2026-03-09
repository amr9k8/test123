package com.adventnet.db.adapter.postgres;

import com.adventnet.cp.WrappedConnection;
import com.adventnet.db.adapter.AbstractRestoreHandler;
import com.adventnet.db.adapter.BackupRestoreConfigurations;
import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.BackupRestoreUtil;
import com.adventnet.db.adapter.RestoreDBParams;
import com.adventnet.db.adapter.RestoreErrors;
import com.adventnet.db.adapter.RestoreResult;
import com.adventnet.db.adapter.RestoreStatus;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.zoho.conf.Configuration;
import com.zoho.cp.LogicalConnection;
import com.zoho.framework.utils.FileNameFilter;
import com.zoho.framework.utils.FileUtils;
import com.zoho.framework.utils.OSCheckUtil;
import com.zoho.framework.utils.crypto.EnDecryptUtil;
import com.zoho.mickey.exception.PasswordException;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FilenameUtils;
import org.postgresql.copy.CopyManager;
import org.postgresql.core.BaseConnection;

public class PostgresRestoreHandler extends AbstractRestoreHandler {
   private static final Logger LOGGER = Logger.getLogger(PostgresRestoreHandler.class.getName());
   public static final int OS = OSCheckUtil.getOS();
   private static String configPassword = null;
   private boolean isPasswordModified = false;

   @Override
   protected RestoreResult restoreDBBackup(RestoreDBParams rdbp) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Entered restoreBackup for [{0}]", rdbp.toString());
      RestoreResult restoreResult = new RestoreResult(rdbp.getSourceFile());
      RestoreStatus restoreStatus = getRestoreStatus(rdbp);
      restoreResult.setBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY);
      restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_STARTED);
      restoreResult.setRestoreStatus(restoreStatus.getStatus());
      this.sendRestoreNotification(restoreStatus);

      try {
         boolean isServerStarted = false;

         try {
            isServerStarted = this.dbInitializer.isServerStarted();
         } catch (Exception var46) {
            throw new BackupRestoreException(RestoreErrors.PROBLEM_CHECKING_DB_SERVER_STATUS, var46);
         }

         if (isServerStarted) {
            LOGGER.log(Level.SEVERE, "Postgres DB Server is already running, hence please stop the Database and then try restoring ...");
            throw new BackupRestoreException(RestoreErrors.DATABASE_ALREADY_RUNNING);
         }

         String serverHome = SERVER_HOME;
         File f = null;
         if (OSCheckUtil.isWindows(OS)) {
            f = new File(serverHome + File.separator + "bin" + File.separator + "change_datadir_perm.bat");
         } else {
            f = new File(serverHome + File.separator + "bin" + File.separator + "change_datadir_perm.sh");
         }

         if (!f.exists()) {
            LOGGER.log(Level.INFO, "change_datadir_perm script not exists at " + serverHome + File.separator + "bin");
            throw new BackupRestoreException(RestoreErrors.CHANGE_PERMISSION_SCRIPT_NOT_FOUND);
         }

         File tempDirectory = this.getTempBackupDirectory();
         File postgresConfFile = new File(tempDirectory, "postgresql.conf");
         File indexPropFile = new File(tempDirectory, "index.props");
         boolean isIncrementalBackup = indexPropFile.exists();
         boolean isFullBackup = postgresConfFile.exists();
         String backupZipFolder = new File(rdbp.getSourceFile()).getParent();
         Properties indexProps = new Properties();
         if (!isFullBackup && !isIncrementalBackup) {
            LOGGER.log(Level.SEVERE, "This is neither a Full nor a Incremental WAL Backup file, hence it cannot be restored using PostgresRestoreHandler");
            throw new BackupRestoreException(RestoreErrors.UNSUPPORTED_RESTORE_TYPE);
         }

         try {
            if (indexPropFile.exists()) {
               indexProps.putAll(FileUtils.readPropertyFile(indexPropFile));
            }
         } catch (IOException var47) {
            throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_CHECKING_FILE_IN_ZIP, var47);
         }

         restoreStatus.setRestoreStartTime(System.currentTimeMillis());
         restoreResult.setStartTime(restoreStatus.getRestoreStartTime());
         File newDataDir = new File(System.getProperty("db.home") + File.separator + "data_new");
         List<String> excludeFiles = new ArrayList<>();
         excludeFiles.add("conf");
         excludeFiles.add("PG_ARCH");
         excludeFiles.add("dcinfo.json");
         excludeFiles.add("index.props");
         if (indexProps.getProperty("osname") != null) {
            String backupOS = indexProps.getProperty("osname");
            String currentOS = OSCheckUtil.getOSName();
            LOGGER.log(Level.INFO, "Backup OS :: {0}", backupOS);
            LOGGER.log(Level.INFO, "Restore OS :: {0}", currentOS);
            if (!OSCheckUtil.getSimpleOSName(backupOS).equals(OSCheckUtil.getSimpleOSName(currentOS))) {
               LOGGER.log(Level.SEVERE, "Backup is taken from a different operating system");
               throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
            }
         } else {
            LOGGER.log(Level.WARNING, "Backedup OS unknown");
            LOGGER.log(Level.WARNING, "Restoring at risk");
         }

         if (indexProps.getProperty("dbversion") != null) {
            String backupVersion = indexProps.getProperty("dbversion");
            LOGGER.log(Level.INFO, "Backup DB Version :: {0}", backupVersion);
            String restoreVersion = null;

            try {
               restoreVersion = this.dbAdapter.getDBInitializer().getVersion();
            } catch (Exception var45) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_FETCHING_VERSION, var45);
            }

            LOGGER.log(Level.INFO, "Restore DB Version :: {0}", restoreVersion);
            String[] backupVersionSplit = backupVersion.split("\\.");
            String[] currentVersionSplit = restoreVersion.split("\\.");
            if (Integer.parseInt(currentVersionSplit[0]) >= 10) {
               if (Integer.parseInt(currentVersionSplit[0]) != Integer.parseInt(backupVersionSplit[0])) {
                  LOGGER.log(Level.SEVERE, "Backup is taken from a different database version");
                  throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
               }
            } else if (!new Float(backupVersionSplit[0] + "." + backupVersionSplit[1]).equals(new Float(currentVersionSplit[0] + "." + currentVersionSplit[1]))
               )
             {
               LOGGER.log(Level.SEVERE, "Backup is taken from a different database version");
               throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
            }
         } else {
            LOGGER.log(Level.WARNING, "Backedup Version unknown");
            LOGGER.log(Level.WARNING, "Restoring at risk");
         }

         File archFile = new File(System.getProperty("db.home") + File.separator + "bin" + File.separator + "PG_ARCH");
         if (indexProps.getProperty("arch") != null && archFile.exists()) {
            String arch = null;

            try {
               arch = new String(Files.readAllBytes(Paths.get(System.getProperty("db.home") + File.separator + "bin" + File.separator + "PG_ARCH"))).trim();
            } catch (IOException var44) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_READING_ARCHITECTURE_FILE, var44);
            }

            String archProp = indexProps.getProperty("arch").trim();
            LOGGER.log(Level.INFO, "Backup Architecture :: {0}", archProp);
            LOGGER.log(Level.INFO, "Restore Architecture :: {0}", arch);
            if (!arch.equals(archProp)) {
               LOGGER.log(Level.SEVERE, "Backup is taken from a different architecture");
               throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
            }
         } else if (!archFile.exists()) {
            LOGGER.log(Level.WARNING, "PG_ARCH doesnot exist at :: {0}", archFile.getAbsolutePath());
            throw new BackupRestoreException(RestoreErrors.ARCHITECTURE_FILE_NOT_FOUND);
         }

         if (isFullBackup) {
            LOGGER.log(Level.INFO, "This is a FullBackupZip");
            newDataDir.mkdir();
            if (!this.isBackupCompatible(rdbp.getSourceFile(), rdbp.getResetMickeyType(), rdbp.getArchivePassword())) {
               LOGGER.log(Level.SEVERE, "This backup is not compatible to this version of the product and hence it cannot be restored");
               throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
            }

            this.replaceUDTFiles(rdbp.getSourceFile(), rdbp.getArchivePassword());
            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.GOING_TO_UNZIP_BACKUPZIP);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
            this.unZip(new File(rdbp.getSourceFile()), newDataDir, null, excludeFiles, rdbp.getArchivePassword());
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

            String version;
            try {
               version = this.dbInitializer.getVersion();
               version = version.substring(0, version.lastIndexOf(46));
            } catch (Exception var43) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_FETCHING_VERSION, var43);
            }

            String walDir;
            if (Float.valueOf(version) < 10.0F) {
               walDir = "pg_xlog";
            } else {
               walDir = "pg_wal";
            }

            File newPgxlogDir = new File(System.getProperty("db.home") + File.separator + "data_new" + File.separator + walDir);
            newDataDir.mkdirs();
            if (!this.isBackupCompatible(fullBackupZipFile.toString(), rdbp.getResetMickeyType(), rdbp.getArchivePassword())) {
               LOGGER.log(Level.SEVERE, "This backup is not compatible to this version of the product and hence it cannot be restored");
               throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
            }

            this.replaceUDTFiles(fullBackupZipFile.getAbsolutePath(), rdbp.getArchivePassword());
            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.GOING_TO_UNZIP_BACKUPZIP);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
            this.unZip(new File(backupZipFolder, fullBackupZipFile.getName()), newDataDir, null, excludeFiles, rdbp.getArchivePassword());
            List<String> excludePropsFile = new ArrayList<>();
            excludePropsFile.add("index.props");
            if (previousIncrBackupZipFiles != null) {
               if (!newPgxlogDir.exists()) {
                  LOGGER.log(Level.SEVERE, "WAL directory is expected in [{0}]", newPgxlogDir);
                  throw new BackupRestoreException(RestoreErrors.WAL_DIRECTORY_MISSING);
               }

               for (File prevIncrBackupZipFile : previousIncrBackupZipFiles) {
                  this.unZip(new File(backupZipFolder, prevIncrBackupZipFile.getName()), newPgxlogDir, null, excludePropsFile, rdbp.getArchivePassword());
               }
            }

            this.unZip(new File(rdbp.getSourceFile()), newPgxlogDir, null, excludePropsFile, rdbp.getArchivePassword());
            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.UNZIP_BACKUPZIP_COMPLETED);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
         }

         try {
            this.assignPermissionsForDataDir(newDataDir);
         } catch (Exception var42) {
            LOGGER.log(Level.SEVERE, "Problem assigning permission to data directory :: [{0}]", newDataDir);
            throw new BackupRestoreException(RestoreErrors.PROBLEM_ASSIGNING_PERMISSION_TO_DATA_DIRECTORY, var42);
         }

         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RENAMING_DATA_DIRECTORY);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         File dataDirRenamedTo = this.renameDataDir();
         File dataDir = new File(System.getProperty("db.home") + File.separator + "data");
         if (!newDataDir.renameTo(dataDir)) {
            dataDirRenamedTo.renameTo(dataDir);
         }

         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_SUCCESSFULLY_COMPLETED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         restoreResult.setDataDirectory(dataDirRenamedTo);
         restoreStatus.setRestoreEndTime(System.currentTimeMillis());
         restoreResult.setEndTime(restoreStatus.getRestoreEndTime());
         restoreResult.calculateDuration();
         Properties configProps = this.dbAdapter.getDBProps();
         String configPasswordinDBProps = configProps.getProperty("password", "");
         String url = configProps.getProperty("url");
         if (url.contains("?")) {
            url = url.substring(0, url.indexOf("?"));
         }

         String backupPassword;
         try {
            EnDecryptUtil.setCryptTag(rdbp.getOldCryptTag());
            backupPassword = PersistenceUtil.getDBPasswordProvider().getPassword(indexProps.getProperty("uid"));
         } catch (PersistenceException | PasswordException var40) {
            var40.printStackTrace();
            throw new BackupRestoreException(RestoreErrors.PASSWORD_REQUIRED_FOR_ENCRYPTED_ZIP);
         } finally {
            EnDecryptUtil.setCryptTag(PersistenceInitializer.getConfigurationValue("CryptTag"));
         }

         if (!backupPassword.equals(configPasswordinDBProps)) {
            configPassword = configPasswordinDBProps;
            configProps.setProperty("password", backupPassword);
            this.dbAdapter.initialize(configProps);
            this.isPasswordModified = true;
         }

         if (indexProps.getProperty("authmode") != null && !indexProps.getProperty("authmode").equals(PostgresConfUtil.getDefaultAuthMode())) {
            try {
               PersistenceUtil.addKeyInDBConf("db.default.authmode", indexProps.getProperty("authmode"));
            } catch (IOException var39) {
               LOGGER.log(Level.WARNING, "Exception occurred while inserting default auth mode in database_params.conf");
            }
         }
      } catch (BackupRestoreException var48) {
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         throw var48;
      }

      LOGGER.log(Level.INFO, "Exiting restoreBackup with restoreResult :: {0}", restoreResult.toString());
      return restoreResult;
   }

   @Override
   protected RestoreDBParams preRestoreDB(String backupZipName, String password) throws BackupRestoreException {
      RestoreDBParams rdbp = super.preRestoreDB(backupZipName, password);
      String dbParamsFileName = PersistenceInitializer.getDBParamsFilePath();
      Properties dbProps = null;

      try {
         dbProps = PersistenceInitializer.getDBProps(dbParamsFileName);
      } catch (Exception var25) {
         var25.printStackTrace();
      }

      try {
         ((DefaultPostgresDBInitializer)this.dbInitializer).checkForPgIsReadybinary();
      } catch (IOException var24) {
         var24.printStackTrace();
      }

      try {
         File tempDirectory = this.getTempBackupDirectory();
         File indexPropFile = new File(tempDirectory, "index.props");
         File postgresConfFile = new File(tempDirectory, "postgresql.props");
         File backuprestoreFile = new File(tempDirectory, "backuprestore.conf");
         if (indexPropFile.exists() || postgresConfFile.exists()) {
            rdbp.setRestoreBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY);
            rdbp.setStartDBMode(BackupRestoreConfigurations.DB_START_MODE.POST_START_DB);
            rdbp.setRestoreBackupMode(null);
            this.setOldCryptTag(indexPropFile, rdbp);
            rdbp.setInitializePersistenceType(BackupRestoreConfigurations.INIT_PERSISTENCE.AFTER_RESTORE);
            if (System.getProperty("force.restore") == null
               ? !Configuration.getBoolean("force.restore", "false")
               : !System.getProperty("force.restore").equalsIgnoreCase("true")) {
               rdbp.setResetMickeyType(BackupRestoreConfigurations.RESET_MICKEY.RESET);

               try {
                  boolean isDBStarted = this.dbAdapter.startDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
                  Map<?, ?> urlProps = this.dbAdapter.splitConnectionURL(dbProps.getProperty("url"));
                  int port = (Integer)urlProps.get("Port");
                  String host = (String)urlProps.get("Server");
                  boolean isDBReady = ((DefaultPostgresDBInitializer)this.dbInitializer)
                     .isDBReadyToAcceptConnection(port, host, dbProps.getProperty("username"), dbProps.getProperty("password"));
                  if (isDBStarted && isDBReady) {
                     PersistenceInitializer.checkAndPrepareDatabase(this.dbAdapter, this.dataSource);
                     PersistenceInitializer.initializeMickey(true);

                     try {
                        String newDCInfoLocation = BackupRestoreUtil.getDynamicColumnsInfoFileLocation(SERVER_HOME + File.separator + "bin");
                        LOGGER.log(Level.INFO, "New DC File Location :: {0}", newDCInfoLocation);
                     } catch (Exception var22) {
                        throw new BackupRestoreException(RestoreErrors.PROBLEM_GENERATING_DYNAMIC_COLUMN_FILE, var22);
                     }
                  }
               } finally {
                  this.dbAdapter.stopDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
                  this.resetDataSource();
               }
            } else {
               rdbp.setResetMickeyType(BackupRestoreConfigurations.RESET_MICKEY.NOT_APPLICABLE);
            }
         } else if (!backuprestoreFile.exists()) {
            rdbp.setRestoreBackupMode(BackupRestoreConfigurations.BACKUP_MODE.FILE_BACKUP);
         } else {
            rdbp.setRestoreBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.DUMP);
            rdbp.setRestoreBackupMode(null);
            rdbp.setStartDBMode(BackupRestoreConfigurations.DB_START_MODE.PRE_START_DB);
            rdbp.setResetMickeyType(BackupRestoreConfigurations.RESET_MICKEY.NOT_APPLICABLE);
            this.setOldCryptTag(backuprestoreFile, rdbp);
            rdbp.setInitializePersistenceType(BackupRestoreConfigurations.INIT_PERSISTENCE.BEFORE_RESTORE);
            boolean startDB = Boolean.parseBoolean(PersistenceInitializer.getConfigurationValue("StartDBServer"));
            if (startDB) {
               boolean isDBStarted = this.dbAdapter.startDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
               Map<?, ?> urlProps = this.dbAdapter.splitConnectionURL(dbProps.getProperty("url"));
               int port = (Integer)urlProps.get("Port");
               String host = (String)urlProps.get("Server");
               boolean isDBReady = ((DefaultPostgresDBInitializer)this.dbInitializer)
                  .isDBReadyToAcceptConnection(port, host, dbProps.getProperty("username"), dbProps.getProperty("password"));
               if (isDBStarted && isDBReady) {
                  this.dbAdapter.createDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
               }

               rdbp.requiresDBStop(true);
            } else if (this.dbInitializer.isServerStarted()) {
               this.dbAdapter.createDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
            }
         }

         return rdbp;
      } catch (Exception var26) {
         var26.printStackTrace();
         throw new BackupRestoreException(RestoreErrors.PROBLEM_PRE_RESTORE_DATABASE, var26);
      }
   }

   @Deprecated
   @Override
   protected RestoreResult restoreTableBackup(RestoreDBParams rdbp) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Entered restoreBackup for [{0}]", rdbp.toString());
      RestoreResult restoreResult = new RestoreResult(rdbp.getSourceFile());
      RestoreStatus restoreStatus = getRestoreStatus(rdbp);
      restoreResult.setBackupMode(rdbp.getRestoreBackupMode());
      restoreResult.setBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.DUMP);
      restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_STARTED);
      restoreResult.setRestoreStatus(restoreStatus.getStatus());
      this.sendRestoreNotification(restoreStatus);
      Properties restoreProperties = new Properties();
      String zipFile = rdbp.getSourceFile();
      String path = FilenameUtils.removeExtension(zipFile);

      try {
         if (!this.isCompatibleVersion(zipFile, restoreProperties, rdbp.getArchivePassword())) {
            LOGGER.log(Level.SEVERE, "Incompatible zip file version :: {0}", zipFile);
            throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
         }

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
         LOGGER.log(Level.INFO, "Restore DB Started in RestoreHandler");
         boolean isWindows = OSCheckUtil.isWindows(OS);
         Properties getDBProperties = this.dbAdapter.getDBProps();
         String username = getDBProperties.getProperty("username");
         String password = getDBProperties.getProperty("password", "");
         String url = getDBProperties.getProperty("url");
         if (url.contains("?")) {
            url = url.substring(0, url.indexOf("?"));
         }

         String hostName = (String)getDBProperties.get("Server");
         Integer port = (Integer)getDBProperties.get("Port");
         String database = url.substring(url.lastIndexOf("/") + 1, url.length());
         Connection con = null;
         Statement stmt = null;

         try {
            ConsoleOut.print("Dropping all tables :: ");
            con = this.dataSource.getConnection();
            stmt = con.createStatement();
            ((PostgresDBAdapter)this.dbAdapter).disableForeignKeyChecks(stmt);

            for (int i = 0; i < restoreProperties.size(); i++) {
               String tableName = restoreProperties.getProperty("table" + i);
               if (tableName != null) {
                  try {
                     String dropSQL = this.sqlGenerator.getSQLForDrop(tableName, true);
                     this.dbAdapter.execute(stmt, dropSQL);
                     ConsoleOut.print(".");
                     LOGGER.log(Level.INFO, "Dropped table " + tableName);
                  } catch (SQLException var44) {
                     LOGGER.warning("Error while droping table " + tableName);
                     var44.printStackTrace();
                  }
               }
            }
         } catch (Exception var45) {
            LOGGER.log(Level.INFO, "Problem while Reinitializing the DB.");
            throw new BackupRestoreException(RestoreErrors.PROBLEM_REINITIALIZING_DB_SERVER, var45);
         } finally {
            if (stmt != null) {
               try {
                  stmt.close();
               } catch (SQLException var43) {
                  var43.printStackTrace();
               }
            }

            if (con != null) {
               try {
                  con.close();
               } catch (SQLException var42) {
                  var42.printStackTrace();
               }
            }
         }

         ConsoleOut.println("");
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.DROPPED_TABLES);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         ConsoleOut.println("Restoring ...");
         restoreStatus.setRestoreStartTime(System.currentTimeMillis());
         restoreResult.setStartTime(restoreStatus.getRestoreStartTime());
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_IN_PROGRESS);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         if (new File(file.getAbsolutePath() + File.separator + "table_create.sql").exists()) {
            restoreResult.setTables(this.restoreUsingCopyManager(restoreProperties, file, isWindows, port, hostName, username, password, database));
         } else {
            restoreResult.setTables(this.restoreUsingPgDump(restoreProperties, isWindows, file, port, hostName, username, password, database));
         }

         restoreStatus.setRestoreEndTime(System.currentTimeMillis());
         restoreResult.setEndTime(restoreStatus.getRestoreEndTime());
         restoreResult.calculateDuration();
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_SUCCESSFULLY_COMPLETED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
      } catch (BackupRestoreException var47) {
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         throw var47;
      } finally {
         this.fileHandler.delete(new File[]{new File(path)});
      }

      LOGGER.log(Level.INFO, "Exiting restoreBackup with restoreResult :: {0}", restoreResult.toString());
      return restoreResult;
   }

   private List<String> restoreUsingCopyManager(
      Properties restoreProperties, File file, boolean isWindows, int port, String hostName, String username, String password, String database
   ) throws BackupRestoreException {
      List<String> tablesRestored = new ArrayList<>();
      Connection conn = null;

      try {
         conn = this.dataSource.getConnection();
         BaseConnection baseConnection = null;
         if (conn instanceof WrappedConnection) {
            LogicalConnection logicalConnection = (LogicalConnection)((WrappedConnection)conn).getConnection(0);
            baseConnection = (BaseConnection)logicalConnection.getPhysicalConnection();
         } else {
            LogicalConnection logicalConnection = (LogicalConnection)conn;
            baseConnection = (BaseConnection)logicalConnection.getPhysicalConnection();
         }

         CopyManager copyManager = new CopyManager(baseConnection);
         ConsoleOut.println("Creating Tables : table_create.sql");
         LOGGER.log(Level.INFO, "Creating Tables :: {0}", "table_create.sql");
         this.processSQLForRestore(file, isWindows, port, hostName, username, password, database, "table_create", true);

         for (int i = 0; i < restoreProperties.size(); i++) {
            String tableName = restoreProperties.getProperty("table" + i);
            if (tableName == null) {
               LOGGER.severe("TableName cannot be null");
            } else {
               ConsoleOut.println("Restoring table : " + tableName);
               LOGGER.log(Level.INFO, "Restoring table :: {0}", tableName);
               tablesRestored.add(tableName);
               InputStreamReader freader = null;

               try {
                  String dataFileName = file.getCanonicalPath() + File.separator + tableName + ".txt";
                  dataFileName = dataFileName.replace("\"", "");
                  freader = new InputStreamReader(new FileInputStream(new File(dataFileName)), StandardCharsets.UTF_8);
                  copyManager.copyIn("COPY " + tableName + " FROM STDIN;", freader);
               } catch (Exception var38) {
                  throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var38);
               } finally {
                  try {
                     if (freader != null) {
                        freader.close();
                     }
                  } catch (Exception var37) {
                     var37.printStackTrace();
                  }
               }
            }
         }

         ConsoleOut.println("Adding Constrains : table_constrains.sql");
         LOGGER.log(Level.INFO, "Adding Constrains :: {0}", "table_constrains.sql");
         this.processSQLForRestore(file, isWindows, port, hostName, username, password, database, "table_constrains", true);
         File[] sequenceFiles = file.listFiles(new FileNameFilter("sequences", ".sql"));
         LOGGER.log(Level.INFO, "Sequence Files :: {0}", sequenceFiles);
         if (sequenceFiles != null) {
            for (File sequenceFile : sequenceFiles) {
               ConsoleOut.println("Updating Sequences : sequences.sql");
               LOGGER.log(Level.INFO, "Updating Sequences :: {0}", "sequences.sql");
               this.processSQLForRestore(
                  file,
                  isWindows,
                  port,
                  hostName,
                  username,
                  password,
                  database,
                  sequenceFile.getName().substring(0, sequenceFile.getName().lastIndexOf(".sql")),
                  true
               );
            }
         }
      } catch (SQLException var40) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_FETCHING_CONNECTION, var40);
      } finally {
         if (conn != null) {
            try {
               conn.close();
            } catch (SQLException var36) {
               var36.printStackTrace();
            }
         }
      }

      LOGGER.log(Level.INFO, "Exiting restoreBackup");
      return tablesRestored;
   }

   @Deprecated
   private List<String> restoreUsingPgDump(
      Properties restoreProperties, boolean isWindows, File file, int port, String hostName, String username, String password, String database
   ) throws BackupRestoreException {
      List<String> tablesRestored = new ArrayList<>();

      try {
         BufferedReader errStreamBuff = null;

         for (int i = 0; i < restoreProperties.size(); i++) {
            String tableName = restoreProperties.getProperty("table" + i);
            if (tableName == null) {
               LOGGER.severe("TableName cannot be null");
            } else {
               ConsoleOut.println("Restoring table : " + tableName);
               LOGGER.log(Level.INFO, "Restoring table :: {0}", tableName);
               tablesRestored.add(tableName);
               String tableFileName = file.getCanonicalPath() + File.separator + tableName + ".sql";
               if (isWindows) {
                  tableFileName = tableFileName.replace(File.separator, "/");
               }

               Process process = ((DefaultPostgresDBInitializer)this.dbInitializer)
                  .executeCommand(port, hostName, username, password, database, "\\i '" + tableFileName + "'");
               errStreamBuff = new BufferedReader(new InputStreamReader(process.getErrorStream()));
               String errStreamString = null;

               while ((errStreamString = errStreamBuff.readLine()) != null) {
                  LOGGER.warning(errStreamString);
                  errStreamString = errStreamString.toLowerCase(Locale.ENGLISH);
                  if (errStreamString != null && !errStreamString.contains(" ignored.")) {
                     LOGGER.log(Level.SEVERE, "Error occured while restoring " + tableName + " table :: ErrorStream message ::: " + errStreamString);
                     throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND);
                  }
               }
            }
         }

         return tablesRestored;
      } catch (IOException var16) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var16);
      }
   }

   @Override
   protected void postRestoreDB(RestoreDBParams rdbp) {
      String dbParamsFileName = PersistenceInitializer.getDBParamsFilePath();
      Properties dbProps = null;

      try {
         dbProps = PersistenceInitializer.getDBProps(dbParamsFileName);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      if (rdbp.getRestoreBackupContentType() == BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY) {
         try {
            boolean startDB = Boolean.parseBoolean(PersistenceInitializer.getConfigurationValue("StartDBServer"));
            if (startDB) {
               this.dbAdapter.startDB(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
               rdbp.requiresDBStop(true);
               this.resetDataSource();
            }
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, "Problem while starting DB");
            var5.printStackTrace();
         }
      }
   }

   private void assignPermissionsForDataDir(File newDataDir) throws IOException, InterruptedException, BackupRestoreException {
      List<String> commandList = new ArrayList<>();
      String serverHome = SERVER_HOME;
      if (OSCheckUtil.isWindows(OS)) {
         commandList.add(serverHome + File.separator + "bin" + File.separator + "change_datadir_perm.bat");
      } else {
         commandList.add("/bin/sh");
         String fileName = serverHome + File.separator + "bin" + File.separator + "change_datadir_perm.sh";
         FileUtils.changePermissionForFile(fileName);
         File changePermScriptFile = new File(fileName);
         commandList.add(changePermScriptFile.getAbsolutePath());
      }

      commandList.add(newDataDir.getAbsolutePath());
      LOGGER.log(Level.INFO, "{0}", commandList);
      this.executeCommand(commandList, null, null);
   }

   private File renameDataDir() throws BackupRestoreException {
      File dataDir = new File(System.getProperty("db.home") + File.separator + "data");
      if (!dataDir.exists()) {
         LOGGER.log(Level.SEVERE, "old data folder not found. Try calling initPgsql script and try restoring again");
         throw new BackupRestoreException(RestoreErrors.DATA_DIRECTORY_DOES_NOT_EXIST);
      } else {
         Date currDate = Calendar.getInstance().getTime();
         String currentTime = currDate.getYear()
            + 1900
            + String.valueOf(currDate.getMonth() + 1)
            + currDate.getDate()
            + currDate.getHours()
            + currDate.getMinutes()
            + currDate.getSeconds();
         File renameToFile = new File(dataDir + "_" + currentTime);
         boolean renameSuccess = this.fileHandler.move(dataDir, renameToFile);
         if (!renameSuccess) {
            LOGGER.log(
               Level.SEVERE,
               "Renaming operation failed. Please check whether the current data folder is being used anywhere and if yes please close and try the restoration again."
            );
            throw new BackupRestoreException(RestoreErrors.PROBLEM_RENAMING_DATA_DIRECTORY);
         } else {
            LOGGER.log(Level.INFO, "dataDir renamed to {0}", renameToFile);
            return renameToFile;
         }
      }
   }

   protected void processSQLForRestore(
      File file, boolean isWindows, Integer port, String hostName, String username, String password, String database, String fileName, boolean waitFor
   ) throws BackupRestoreException {
      AtomicBoolean errflag = new AtomicBoolean();
      List<String> errMsg = new ArrayList<>();
      errMsg.add(" ignored.");
      errMsg.add("error:");
      errMsg.add("fatal:");

      try {
         String sqlFileName = file.getCanonicalPath() + File.separator + fileName + ".sql";
         LOGGER.log(Level.INFO, "sqlFileName ::: {0}", sqlFileName);
         if (isWindows) {
            sqlFileName = sqlFileName.replace(File.separator, "/");
         }

         Process process = ((DefaultPostgresDBInitializer)this.dbInitializer)
            .executeCommand(port, hostName, username, password, database, "\\i '" + sqlFileName + "'");
         if (waitFor) {
            this.dbInitializer.dump(process, Logger.getLogger("PSQL OUTPUT"), errMsg, errflag);
            process.waitFor();
            if (errflag.get()) {
               LOGGER.log(Level.SEVERE, "Error occured while Restoring " + fileName + " schema");
               throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND);
            }
         }
      } catch (IOException var14) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var14);
      } catch (InterruptedException var15) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var15);
      }
   }

   @Override
   protected void resetPassword() throws BackupRestoreException {
      if (configPassword != null && this.isPasswordModified) {
         String version;
         try {
            version = this.dbInitializer.getVersion();
            version = version.substring(0, version.lastIndexOf(46));
         } catch (Exception var57) {
            throw new BackupRestoreException(RestoreErrors.PROBLEM_FETCHING_VERSION, var57);
         }

         try (Connection conn = this.dataSource.getConnection()) {
            if (Float.valueOf(version) < 10.0F) {
               String query = "ALTER USER " + this.dbAdapter.getDBProps().getProperty("username") + " WITH ENCRYPTED PASSWORD '" + configPassword + "'";
               LOGGER.log(Level.FINE, "Going to execute statement :: [{0}]", new Object[]{query.replace(configPassword, "**********")});

               try (Statement stmt = conn.createStatement()) {
                  stmt.executeUpdate(query);
               }

               LOGGER.log(Level.FINE, "Executed statement :: [{0}]", new Object[]{query.replace(configPassword, "**********")});
            } else {
               String query = "SELECT change_password('" + configPassword + "'::TEXT)";
               LOGGER.log(Level.FINE, "Going to execute statement :: [{0}]", new Object[]{query.replace(configPassword, "**********")});

               try (DataSet dataSet = RelationalAPI.getInstance().executeQuery(query, conn)) {
                  dataSet.next();
                  boolean isPasswordChanged = dataSet.getAsBoolean(1);
                  if (!isPasswordChanged) {
                     throw new BackupRestoreException(RestoreErrors.PROBLEM_RESETTING_DB_SERVER_PASSWORD);
                  }
               }

               LOGGER.log(Level.FINE, "Executed statement :: [{0}]", new Object[]{query.replace(configPassword, "**********")});
            }

            Properties dbProps = this.dbAdapter.getDBProps();
            dbProps.setProperty("password", configPassword);
            this.dbAdapter.initialize(dbProps);
            this.resetDataSource();
         } catch (SQLException | QueryConstructionException var63) {
            LOGGER.log(Level.SEVERE, "Problem while setting new password. Restoring old password");
            throw new BackupRestoreException(RestoreErrors.PROBLEM_RESETTING_DB_SERVER_PASSWORD, var63);
         }
      } else {
         LOGGER.log(Level.INFO, "Password change not required");
      }
   }
}
