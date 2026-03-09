package com.adventnet.db.adapter.mssql;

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
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.conf.Configuration;
import com.zoho.framework.utils.FileUtils;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MssqlRestoreHandler extends AbstractRestoreHandler {
   private static final Logger LOGGER = Logger.getLogger(MssqlRestoreHandler.class.getName());
   private String database = null;

   @Override
   protected RestoreDBParams preRestoreDB(String src, String password) throws BackupRestoreException {
      RestoreDBParams rdbp = super.preRestoreDB(src, password);

      try {
         PersistenceInitializer.checkAndPrepareDatabase(this.dbAdapter, this.dataSource);
         this.database = ((MssqlDBInitializer)this.dbInitializer).getDBName();
         File tempDirectory = this.getTempBackupDirectory();
         File fullIndexPropFile = new File(tempDirectory, "full_index.props");
         File incrementalIndexPropFile = new File(tempDirectory, "incremental_index.props");
         if (fullIndexPropFile.exists()) {
            rdbp.setRestoreBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY);
            rdbp.setRestoreBackupMode(null);
            this.setOldCryptTag(fullIndexPropFile, rdbp);
         } else {
            if (!incrementalIndexPropFile.exists()) {
               LOGGER.log(
                  Level.SEVERE, "The given file dosent contain both full_index.props or incremental_index.props, so it is not a valid zip to restore from"
               );
               throw new BackupRestoreException(RestoreErrors.UNSUPPORTED_RESTORE_TYPE);
            }

            rdbp.setRestoreBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY);
            rdbp.setRestoreBackupMode(BackupRestoreConfigurations.BACKUP_MODE.ONLINE_BACKUP);
            this.setOldCryptTag(incrementalIndexPropFile, rdbp);
         }

         if (System.getProperty("force.restore") == null
            ? !Configuration.getBoolean("force.restore", "false")
            : !System.getProperty("force.restore").equalsIgnoreCase("true")) {
            rdbp.setResetMickeyType(BackupRestoreConfigurations.RESET_MICKEY.RESET);
            PersistenceInitializer.initializeMickey(true);

            try {
               String newDCInfoLocation = BackupRestoreUtil.getDynamicColumnsInfoFileLocation(SERVER_HOME + File.separator + "bin");
               LOGGER.log(Level.INFO, "New DC File Location :: {0}", newDCInfoLocation);
            } catch (Exception var8) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_GENERATING_DYNAMIC_COLUMN_FILE, var8);
            }
         } else {
            rdbp.setResetMickeyType(BackupRestoreConfigurations.RESET_MICKEY.NOT_APPLICABLE);
         }

         return rdbp;
      } catch (BackupRestoreException var9) {
         throw var9;
      } catch (Exception var10) {
         throw new BackupRestoreException(RestoreErrors.PROBLEM_PRE_RESTORE_DATABASE, var10);
      }
   }

   @Override
   protected void postRestoreDB(RestoreDBParams rdbp) {
      try {
         this.resetDataSource();
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   @Override
   protected RestoreResult restoreDBBackup(RestoreDBParams rdbp) throws BackupRestoreException {
      LOGGER.log(Level.INFO, "Entered restoreBackup for [{0}]", rdbp.toString());
      boolean isMultiUserMode = false;
      String zipFile = rdbp.getSourceFile();
      RestoreResult restoreResult = new RestoreResult(zipFile);
      RestoreStatus restoreStatus = getRestoreStatus(rdbp);
      restoreResult.setBackupContentType(BackupRestoreConfigurations.BACKUP_CONTENT_TYPE.BINARY);
      restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_STARTED);
      restoreResult.setRestoreStatus(restoreStatus.getStatus());
      this.sendRestoreNotification(restoreStatus);
      Connection conn = null;

      try {
         RestoreResult e;
         try {
            conn = this.dataSource.getConnection();
            String backupZipFolder = zipFile.substring(0, zipFile.lastIndexOf(File.separator));
            restoreStatus.setRestoreStartTime(System.currentTimeMillis());
            restoreResult.setStartTime(restoreStatus.getRestoreStartTime());
            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.GOING_TO_UNZIP_BACKUPZIP);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
            String restoreFile = null;
            boolean isFullBackup = true;
            File fullBackupZipFile = new File(zipFile);

            Properties prop;
            try {
               File tempDirectory = this.getTempBackupDirectory();
               File fullIndexFile = new File(tempDirectory, "full_index.props");
               isFullBackup = fullIndexFile.exists();
               prop = FileUtils.readPropertyFile(isFullBackup ? fullIndexFile : new File(tempDirectory, "incremental_index.props"));
            } catch (IOException var92) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_CHECKING_FILE_IN_ZIP, var92);
            }

            restoreFile = this.getBAKFile(zipFile, prop, rdbp);
            List<String> restoreFiles = new ArrayList<>(2);
            restoreFiles.add(restoreFile);
            if (!isFullBackup) {
               LOGGER.log(Level.INFO, "This is incremental backup.");
               String lastFullBackupZip = prop.getProperty("fullbackup_zipname");
               fullBackupZipFile = new File(backupZipFolder, lastFullBackupZip);
               if (!fullBackupZipFile.exists()) {
                  LOGGER.log(Level.SEVERE, "Full Backup Zip Cant be found in the location " + fullBackupZipFile.getAbsolutePath());
                  throw new BackupRestoreException(RestoreErrors.MISSING_DEPENDENT_BACKUPS);
               }

               Properties fullBakProps;
               try {
                  fullBakProps = this.readProperty(fullBackupZipFile.getAbsolutePath(), "full_index.props", rdbp.getArchivePassword());
               } catch (IOException var91) {
                  throw new RuntimeException("Problem while reading file", var91);
               }

               restoreFiles.add(0, this.getBAKFile(lastFullBackupZip, fullBakProps, rdbp));
            } else {
               LOGGER.log(Level.INFO, "This is full backup.");
            }

            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.UNZIP_BACKUPZIP_COMPLETED);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
            this.checkSanityOfTheBackupFiles(conn, restoreFiles);
            String version = null;

            try {
               version = this.dbInitializer.getVersion();
            } catch (Exception var90) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_FETCHING_VERSION, var90);
            }

            if (!this.isDBVersionCompatable(version, prop.getProperty("dbversion", null))) {
               LOGGER.log(Level.SEVERE, "DB Version incompatable");
               throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
            }

            prop.clear();
            if (!this.isBackupCompatible(fullBackupZipFile.getAbsolutePath(), rdbp.getResetMickeyType(), rdbp.getArchivePassword())) {
               LOGGER.log(Level.SEVERE, "This backup is not compatible to this version of the product and hence it cannot be restored");
               throw new BackupRestoreException(RestoreErrors.INCOMPATIBLE_BACKUP);
            }

            this.replaceUDTFiles(fullBackupZipFile.getAbsolutePath(), rdbp.getArchivePassword());
            String[] locToStoreFileTemp = this.getLocationOfDatabaseFiles(conn, version);
            LOGGER.log(Level.INFO, "Preparing for restore");

            try {
               if (((MssqlDBAdapter)this.dbAdapter).hasPermissionForAlterDatabase(conn)) {
                  isMultiUserMode = this.isDatabaseInMultiUserMode(conn);
               } else {
                  LOGGER.log(Level.INFO, "No permission for DDL command on database.");
               }
            } catch (Exception var89) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_SWITCHING_DB_MODE, var89);
            }

            try {
               this.useMasterDB(conn);
            } catch (SQLException var88) {
               LOGGER.log(Level.SEVERE, "Cant switch to master database");
               throw new BackupRestoreException(RestoreErrors.PROBLEM_SWITCHING_DB_MODE, var88);
            }

            if (isMultiUserMode) {
               try {
                  this.setSingleUserMode(conn);
               } catch (SQLException var87) {
                  LOGGER.log(Level.SEVERE, "Cant switch to single user mode :: " + var87);
               }
            } else {
               LOGGER.log(Level.INFO, "There is no need to switch to single user mode");
            }

            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_IN_PROGRESS);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
            byte restoreQueryType = 0;
            String errorPattern1 = ".*The file .* cannot be overwritten.*It is being used by database.*";
            String errorPattern2 = ".*Directory lookup for the file.*failed.*";
            HashMap<String, String> fileNameRelation = null;
            String[] locToStoreFile = null;
            if (isFullBackup) {
               LOGGER.log(Level.INFO, "Restoring the full backup file " + restoreFile);
            } else {
               restoreQueryType++;

               while (true) {
                  try {
                     this.executeRestore(restoreFiles.get(0), restoreQueryType, locToStoreFile, fileNameRelation, conn);
                     restoreQueryType++;
                  } catch (SQLException var93) {
                     String errorMessage = var93.getMessage();
                     LOGGER.log(Level.SEVERE, errorMessage);
                     boolean matchesErrorPattern1 = errorMessage.matches(".*The file .* cannot be overwritten.*It is being used by database.*");
                     boolean matchesErrorPattern2 = errorMessage.matches(".*Directory lookup for the file.*failed.*");
                     if (matchesErrorPattern1 || matchesErrorPattern2) {
                        if (matchesErrorPattern1) {
                           LOGGER.log(
                              Level.WARNING, "The executution failed because on the MS SQL Server side there might be a data or log file with the same name."
                           );
                        } else {
                           LOGGER.log(Level.WARNING, "The executution failed because expected backup directory dosent exists.");
                        }

                        if (locToStoreFileTemp != null) {
                           locToStoreFile = locToStoreFileTemp;
                           LOGGER.log(Level.INFO, "Trying the restoration with MOVE");
                           fileNameRelation = new HashMap<>();
                           continue;
                        }

                        LOGGER.log(Level.WARNING, "Data of log files location cannot be obtained. So the restoration failed.");
                     }

                     throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var93);
                  }

                  LOGGER.log(Level.INFO, "Restoring the incremental backup file " + restoreFile);
                  break;
               }
            }

            while (true) {
               try {
                  this.executeRestore(restoreFile, restoreQueryType, locToStoreFile, fileNameRelation, conn);
                  break;
               } catch (SQLException var94) {
                  String errorMessage = var94.getMessage();
                  LOGGER.log(Level.SEVERE, errorMessage);
                  boolean matchesErrorPattern1 = errorMessage.matches(".*The file .* cannot be overwritten.*It is being used by database.*");
                  boolean matchesErrorPattern2 = errorMessage.matches(".*Directory lookup for the file.*failed.*");
                  if (locToStoreFile == null && (matchesErrorPattern1 || matchesErrorPattern2)) {
                     if (matchesErrorPattern1) {
                        LOGGER.log(
                           Level.WARNING, "The executution failed because on the MS SQL Server side there might be a data or log file with the same name."
                        );
                     } else {
                        LOGGER.log(Level.WARNING, "The executution failed because expected backup directory dosent exists.");
                     }

                     if (locToStoreFileTemp != null) {
                        locToStoreFile = locToStoreFileTemp;
                        LOGGER.log(Level.INFO, "Trying the restoration with MOVE");
                        continue;
                     }

                     LOGGER.log(Level.WARNING, "Data of log files location cannot be obtained. So the restoration failed.");
                  }

                  throw new BackupRestoreException(RestoreErrors.PROBLEM_WHILE_EXECUTING_COMMAND, var94);
               }
            }

            restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_SUCCESSFULLY_COMPLETED);
            restoreResult.setRestoreStatus(restoreStatus.getStatus());
            this.sendRestoreNotification(restoreStatus);
            restoreStatus.setRestoreEndTime(System.currentTimeMillis());
            restoreResult.setEndTime(restoreStatus.getRestoreEndTime());
            restoreResult.calculateDuration();
            e = restoreResult;
         } catch (SQLException var95) {
            throw new BackupRestoreException(RestoreErrors.PROBLEM_FETCHING_CONNECTION, var95);
         } finally {
            try {
               if (isMultiUserMode) {
                  this.setMultiUserMode(conn);
               }

               this.useGivenDB(conn);
            } catch (Exception var85) {
               throw new BackupRestoreException(RestoreErrors.PROBLEM_SWITCHING_DB_MODE, var85);
            } finally {
               try {
                  if (conn != null) {
                     conn.close();
                  }
               } catch (SQLException var84) {
                  var84.printStackTrace();
               }
            }
         }

         return e;
      } catch (BackupRestoreException var97) {
         restoreStatus.setStatus(BackupRestoreConfigurations.RESTORE_STATUS.RESTORE_PROCESS_FAILED);
         restoreResult.setRestoreStatus(restoreStatus.getStatus());
         this.sendRestoreNotification(restoreStatus);
         throw var97;
      }
   }

   private void checkSanityOfTheBackupFiles(Connection conn, List<String> restoreFiles) throws BackupRestoreException {
      for (String restoreFile : restoreFiles) {
         try {
            ((MssqlDBAdapter)this.dbAdapter).checkSanityOfBackupFile(conn, restoreFile);
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "The backup file '" + restoreFile + "' is corrupted.");
            throw new BackupRestoreException(RestoreErrors.FW_SANITY_TEST_FAILED, var6);
         }
      }

      LOGGER.log(Level.INFO, "None of the backup file(s) are corrupted");
   }

   private String[] getLocationOfDatabaseFiles(Connection conn, String version) {
      String[] folders = new String[2];

      try {
         if (version != null && Integer.parseInt(version.substring(0, version.indexOf(46))) >= 11) {
            folders[0] = this.getDefaultDataFilesLocation(conn);
            folders[1] = this.getDefaultLogFilesLocation(conn);
         } else {
            boolean isDataFileSet = false;
            boolean isLogFileSet = false;
            Map<String, String> map = ((MssqlDBInitializer)this.dbInitializer).getDBFilesLocation();

            for (String key : map.keySet()) {
               if (isLogFileSet && isDataFileSet) {
                  break;
               }

               String type = map.get(key);
               if (type.equals("ROWS")) {
                  folders[0] = this.getDataFileFolder(key);
                  isDataFileSet = true;
               } else if (type.equals("LOG")) {
                  folders[1] = this.getDataFileFolder(key);
                  isLogFileSet = true;
               }
            }
         }

         if (folders[0] != null && folders[1] != null) {
            LOGGER.log(Level.INFO, "The default location of data-files is : " + folders[0] + " and log files is " + folders[1]);
         } else {
            LOGGER.log(Level.INFO, "The default location couldnt be obtained.");
            folders = null;
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Couldn't get the default location of log & data files. {0}", (Throwable)var10);
         folders = null;
      }

      return folders;
   }

   private String getDataFileFolder(String file) {
      return file.substring(0, file.lastIndexOf("\\"));
   }

   private String getDefaultLogFilesLocation(Connection conn) throws SQLException, QueryConstructionException {
      return this.dbAdapter.getDBSystemProperty(conn, "INSTANCEDEFAULTLOGPATH");
   }

   private String getDefaultDataFilesLocation(Connection conn) throws SQLException, QueryConstructionException {
      return this.dbAdapter.getDBSystemProperty(conn, "INSTANCEDEFAULTDATAPATH");
   }

   private HashMap<String, String> getRestoreFiles(Connection conn, String restoreFile) {
      DataSet ds = null;
      HashMap<String, String> fileAndType = new HashMap<>();

      try {
         String query = "RESTORE FILELISTONLY FROM DISK =?";
         LOGGER.log(Level.FINE, query);
         ds = RelationalAPI.getInstance().executeQuery(conn, query, restoreFile);

         while (ds.next()) {
            fileAndType.put(ds.getAsString(1), ds.getAsString(3));
         }

         if (fileAndType.size() == 0) {
            fileAndType = null;
         }
      } catch (Exception var14) {
         fileAndType = null;
      } finally {
         if (ds != null) {
            try {
               ds.close();
            } catch (SQLException var13) {
               var13.printStackTrace();
            }
         }
      }

      return fileAndType;
   }

   private boolean isDatabaseInMultiUserMode(Connection conn) {
      boolean isMultiUserMode = false;
      String result = null;

      try {
         result = ((MssqlDBAdapter)this.dbAdapter).getMssqlDBProperty(conn, "UserAccess");
         if (result != null && !result.equals("")) {
            isMultiUserMode = result.equalsIgnoreCase("MULTI_USER");
         } else {
            LOGGER.log(Level.INFO, "The useraccess cannot be null or empty.");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return isMultiUserMode;
   }

   private void executeRestore(String fileLocation, byte restoreQyeryType, String[] locToStoreFile, HashMap<String, String> fileNameRelation, Connection conn) throws SQLException {
      StringBuilder query = new StringBuilder("RESTORE DATABASE [" + this.database + "] FROM DISK=? WITH REPLACE");
      if (restoreQyeryType == 1) {
         query.append(", NORECOVERY");
      } else if (restoreQyeryType == 2) {
         query.append(", RECOVERY");
      }

      if (locToStoreFile != null) {
         HashMap<String, String> fileAndType = this.getRestoreFiles(conn, fileLocation);
         if (fileAndType == null) {
            LOGGER.log(
               Level.SEVERE,
               "No records where found while executing restore FILELISTONLY query. So now trying to restore without MOVE command. This might throw execption while running."
            );
         } else {
            LOGGER.log(
               Level.WARNING,
               "MOVE command is used only when there exists another database with the same set of file names as that of the file which are being restored from thisd backup."
            );
            LOGGER.log(Level.WARNING, "Since MOVE command is used, the file name which is being used by the database might vary.");
            int mdfCount = 0;
            int ldfCount = 0;
            if (fileNameRelation != null) {
               if (fileNameRelation.containsKey("dataFileCount")) {
                  mdfCount = Integer.parseInt(fileNameRelation.get("dataFileCount"));
               }

               if (fileNameRelation.containsKey("logFileCount")) {
                  ldfCount = Integer.parseInt(fileNameRelation.get("logFileCount"));
               }
            }

            for (String logicalName : fileAndType.keySet()) {
               query.append(", MOVE '" + logicalName + "' TO '");
               if (fileNameRelation != null && fileNameRelation.containsKey(logicalName)) {
                  query.append(fileNameRelation.get(logicalName) + "' ");
               } else {
                  String moveName = null;
                  char type = fileAndType.get(logicalName).charAt(0);
                  if (type == 'D') {
                     moveName = locToStoreFile[0] + "\\" + this.database + "_" + mdfCount++ + ".mdf";
                  } else if (type == 'L') {
                     moveName = locToStoreFile[1] + "\\" + this.database + "_" + ldfCount++ + ".ldf";
                  }

                  query.append(moveName + "' ");
                  if (fileNameRelation != null) {
                     fileNameRelation.put(logicalName, moveName);
                  }
               }
            }

            if (fileNameRelation != null) {
               fileNameRelation.put("logFileCount", mdfCount + "");
               fileNameRelation.put("dataFileCount", ldfCount + "");
            }
         }
      }

      LOGGER.log(Level.FINE, query.toString());
      RelationalAPI.getInstance().execute(conn, query.toString(), fileLocation);
   }

   private boolean isDBVersionCompatable(String version, String prevVersion) {
      if (version != null && prevVersion != null) {
         String[] propVersion = prevVersion.split("\\.");
         String[] currVersion = version.split("\\.");
         return Float.parseFloat(propVersion[0] + "." + propVersion[1]) == Float.parseFloat(currVersion[0] + "." + currVersion[1]);
      } else {
         return true;
      }
   }

   private void setSingleUserMode(Connection conn) throws SQLException {
      LOGGER.log(Level.INFO, "Changing the database to single user mode");
      ((MssqlDBAdapter)this.dbAdapter).alterDatabase(conn, "SINGLE_USER WITH ROLLBACK IMMEDIATE");
   }

   private void setMultiUserMode(Connection conn) throws SQLException {
      LOGGER.log(Level.INFO, "Changing the database to multi user mode");
      ((MssqlDBAdapter)this.dbAdapter).alterDatabase(conn, "MULTI_USER");
   }

   private void useMasterDB(Connection conn) throws SQLException {
      this.useDB(conn, "master");
   }

   private void useGivenDB(Connection conn) throws SQLException {
      this.useDB(conn, this.database);
   }

   private void useDB(Connection conn, String database) throws SQLException {
      LOGGER.log(Level.INFO, "Connecting to the " + database + " database");
      String query = "USE [" + database + "]";
      LOGGER.log(Level.FINE, query);
      RelationalAPI.getInstance().execute(conn, query);
   }

   protected String getBAKFile(String file, Properties prop, RestoreDBParams rdbp) {
      int pos = file.lastIndexOf(File.separator);
      if (pos != -1) {
         file = file.substring(pos + 1);
      }

      pos = file.lastIndexOf(46);
      if (pos != -1) {
         file = file.substring(0, pos);
      }

      file = file + ".bak";
      String backupFolder = prop.getProperty("remoteBackupFolder");
      if (backupFolder != null && !backupFolder.trim().isEmpty()) {
         if (backupFolder.endsWith("\\")) {
            file = backupFolder + file;
         } else {
            file = backupFolder + "\\" + file;
         }
      }

      return file;
   }

   @Deprecated
   @Override
   protected RestoreResult restoreTableBackup(RestoreDBParams rdbp) throws BackupRestoreException {
      LOGGER.log(Level.SEVERE, "Restore Operation not Supported");
      throw new BackupRestoreException(RestoreErrors.UNSUPPORTED_RESTORE_TYPE);
   }
}
