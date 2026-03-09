package com.manageengine.ads.fw.db.backup;

import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupRestoreException;
import com.adventnet.db.adapter.BackupResult;
import com.adventnet.db.adapter.BackupStatus;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_CONTENT_TYPE;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_TYPE;
import com.adventnet.db.adapter.postgres.PostgresBackupHandler;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.archive.TableArchiverUtil;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.zoho.framework.utils.archive.SevenZipUtils;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FilenameFilter;
import java.io.IOException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSPostgresBackupHandler extends PostgresBackupHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static long incrementalBackupCount = 0L;

   protected List<String> getTableNamesForBackUp() {
      List<String> tableListWithoutExcludeTables = new ArrayList<>();
      List<String> excludedTableList = BackupDBUtil.getExcludedTableList();
      logger.log(Level.INFO, "PostgresDBAdapter : getTableNamesForBackUp method");

      try {
         for (String tableName : super.getTableNamesForBackUp()) {
            if (excludedTableList == null || !excludedTableList.contains(tableName)) {
               tableListWithoutExcludeTables.add(tableName);
            }
         }

         String fileName = System.getProperty("server.home")
            + File.separator
            + "conf"
            + File.separator
            + "Persistence"
            + File.separator
            + "persistence-configurations.xml";
         ConfigurationParser configParser = new ConfigurationParser(fileName);
         Properties value = configParser.getConfigurationProps("BackupRestore");
         if (!Boolean.parseBoolean(value.getProperty("backup.nonmickey.tables"))) {
            tableListWithoutExcludeTables.addAll(TableArchiverUtil.getAllArchivedTables());
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
      }

      logger.log(Level.INFO, "No of tables going to be backed up is : " + tableListWithoutExcludeTables.size());
      return tableListWithoutExcludeTables;
   }

   public BackupResult doBackup(BackupDBParams backupdbparams) throws BackupRestoreException {
      BackupResult backupResult = null;
      RelationalAPI relAPI = RelationalAPI.getInstance();

      try (Connection conn = relAPI.getConnection()) {
         DBAdapter dbAdapter = relAPI.getDBAdapter();
         if (!dbAdapter.isTablePresentInDB(conn, null, "ADSProducts")) {
            dbAdapter.dropAllTables(conn, true);
            if (dbAdapter.isBundledDB()) {
               PersistenceInitializer.stopDB();
            }

            String msg = "BackupDB is not allowed if the product has not been started at-least once.";
            logger.log(Level.SEVERE, "BackupDB is not allowed if the product has not been started at-least once.");
            ConsoleOut.println("BackupDB is not allowed if the product has not been started at-least once.");
            throw new BackupRestoreException("BackupDB is not allowed if the product has not been started at-least once.");
         }

         boolean isDump = backupdbparams.backupContentType.equals(BACKUP_CONTENT_TYPE.DUMP);
         if (isDump && !this.checkBinaryForTableBackup()) {
            logger.log(Level.INFO, "Dump backup is not supported by current version of PgSQL. Hence taking Binary backup...");
            backupdbparams.backupContentType = BACKUP_CONTENT_TYPE.BINARY;
         }

         if (this.checkBinaryForFullBackup()) {
            backupdbparams.incrementalBackupEnabled = false;
            this.disableIncrementalBackup();
            if (backupdbparams.backupContentType == BACKUP_CONTENT_TYPE.BINARY) {
               this.enableReplicationInPostgres();
            }

            if (backupdbparams.backupType.equals(BACKUP_TYPE.INCREMENTAL_BACKUP)) {
               if (!this.isIncrementalBackupValid()) {
                  backupdbparams.backupType = BACKUP_TYPE.FULL_BACKUP;
               } else {
                  backupdbparams.incrementalBackupEnabled = true;
                  this.enableIncrementalBackup();
                  String backupDir = backupdbparams.backupFolder.getAbsolutePath();
                  String fullBackupZipName = this.getFullBackupName(backupDir);
                  String previousIncrBackupZipNames = this.getPreviousIncrBackupNames(backupDir);
                  JSONObject backupConfig = AutoBackupHandler.getBackupConfig();
                  long maxBackupCount = backupConfig.getLong("MAX_INCREMENTAL_BACKUP");
                  if (incrementalBackupCount >= maxBackupCount) {
                     fullBackupZipName = "";
                  }

                  if (fullBackupZipName.isEmpty()) {
                     logger.log(
                        Level.INFO,
                        "Either maximum incremental backup count reached or at least one full backup is needed in backup folder. Hence taking full backup..."
                     );
                     backupdbparams.backupType = BACKUP_TYPE.FULL_BACKUP;
                     backupdbparams.incrementalBackupEnabled = false;
                     this.disableIncrementalBackup();
                     incrementalBackupCount = 0L;
                  } else {
                     backupdbparams.fullbackup_zipname = fullBackupZipName;
                     backupdbparams.previous_incr_backup_zipnames = previousIncrBackupZipNames;
                     incrementalBackupCount++;
                  }
               }
            }
         }

         String versionHandler = CommonUtil.getProductParamValue("VERSION_HANDLER_CLASS");
         this.initVersionHandler(versionHandler);
         backupResult = super.doBackup(backupdbparams);
         this.backupEcTag(backupdbparams, backupResult);
      } catch (BackupRestoreException var25) {
         throw var25;
      } catch (Exception var26) {
         logger.log(Level.INFO, "", (Throwable)var26);
      }

      return backupResult;
   }

   private void backupEcTag(BackupDBParams backupdbparams, BackupResult backupResult) {
      String backupZipFile = backupResult.getBackupFolder() + File.separator + backupResult.getBackupFile();
      File ecTagBackupFile = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "ectag.properties");
      boolean isCreated = false;
      FileOutputStream fileOutputStream = null;

      try {
         isCreated = ecTagBackupFile.createNewFile();
         logger.info("Creating ectag.properties" + isCreated);
         fileOutputStream = new FileOutputStream(ecTagBackupFile);
         Properties properties = new Properties();
         properties.setProperty("ectag", CryptoUtil.decrypt(PersistenceInitializer.getConfigurationValue("ECTag")));
         properties.store(fileOutputStream, "ectag backup");
         CommonUtil.closeSilently(fileOutputStream);
         List<String> list = new ArrayList<>();
         list.add(ecTagBackupFile.getCanonicalPath());
         this.appendInZip(backupZipFile, list, backupdbparams.archivePassword, backupdbparams.archiveEncAlgo);
         logger.info("Appened ectag backup file in backupzipFile");
      } catch (IOException var13) {
         logger.log(Level.INFO, "Error while backing up ectag ", (Throwable)var13);
      } catch (BackupRestoreException var14) {
         throw new RuntimeException(var14);
      } finally {
         CommonUtil.closeSilently(fileOutputStream);
         logger.info("Deleting ectag.properties" + ecTagBackupFile.delete());
      }
   }

   private String getFullBackupName(String backupDir) throws Exception {
      String fullBackupZipName = "";
      String lastWALFileName = this.getLastWALFileName();
      if (!lastWALFileName.isEmpty()) {
         String zipFileName = this.getZipFileName(backupDir, lastWALFileName);
         if (!zipFileName.isEmpty()) {
            String password = BackupDBUtil.getDBBackupFilePassword(zipFileName);
            Properties props = BackupDBUtil.getProperties(zipFileName, password);
            if (props != null && !props.isEmpty()) {
               if (BackupDBUtil.isFullBackup(zipFileName, password)) {
                  fullBackupZipName = props.getProperty("zipfilename");
               } else {
                  fullBackupZipName = props.getProperty("fullbackup_zipname", "");
                  if (!new File(backupDir, fullBackupZipName).exists()) {
                     fullBackupZipName = "";
                  }
               }
            }
         }
      }

      return fullBackupZipName;
   }

   private String getPreviousIncrBackupNames(String backupDir) throws Exception {
      String previousIncrBackupZipNames = "";
      String lastWALFileName = this.getLastWALFileName();
      if (!lastWALFileName.isEmpty()) {
         String zipFileName = this.getZipFileName(backupDir, lastWALFileName);
         String password = BackupDBUtil.getDBBackupFilePassword(zipFileName);
         if (!zipFileName.isEmpty() && !BackupDBUtil.isFullBackup(zipFileName, password)) {
            Properties props = BackupDBUtil.getProperties(zipFileName, password);
            if (props != null && !props.isEmpty()) {
               incrementalBackupCount = Long.parseLong(props.getProperty("incremental_backup_count"));
               if (props.getProperty("previous_incr_backup_zipnames").isEmpty()) {
                  previousIncrBackupZipNames = props.getProperty("zipfilename");
               } else {
                  previousIncrBackupZipNames = props.getProperty("previous_incr_backup_zipnames");
                  previousIncrBackupZipNames = previousIncrBackupZipNames + "," + props.getProperty("zipfilename");
               }

               for (String zipFile : previousIncrBackupZipNames.split(",")) {
                  if (!new File(backupDir, zipFile).exists()) {
                     return "";
                  }
               }
            }
         }
      }

      return previousIncrBackupZipNames;
   }

   private String getLastWALFileName() {
      String walFileName = "";
      String walArchiveDirectory = System.getProperty("db.home")
         + File.separator
         + "data"
         + File.separator
         + this.getWALDirectory()
         + File.separator
         + "archive_status";
      File file = new File(walArchiveDirectory);
      if (file.exists()) {
         String[] listFiles = file.list(new FilenameFilter() {
            @Override
            public boolean accept(File dir, String name) {
               return name.endsWith(".backup.done");
            }
         });
         if (listFiles != null && listFiles.length > 0) {
            walFileName = listFiles[0];
            walFileName = walFileName.substring(0, walFileName.indexOf("."));
         }
      }

      return walFileName;
   }

   private String getWALDirectory() {
      String pgWaldir = System.getProperty("db.home") + File.separator + "data" + File.separator + "pg_wal";
      return new File(pgWaldir).exists() ? "pg_wal" : "pg_xlog";
   }

   private String getZipFileName(String backupDir, String walFileName) throws Exception {
      JSONObject criteria = new JSONObject();
      criteria.put("DB_NAME", "postgres");
      criteria.put("BACKUP_CONTENT_TYPE", "BINARY");
      JSONArray backupFileList = BackupDBUtil.getBackupFilesList(backupDir, criteria);
      JSONArray incrementalBackupList = BackupDBUtil.getIncrementalBackupList(backupFileList);
      if (incrementalBackupList.length() > 0) {
         String fileName = incrementalBackupList.getJSONObject(0).optString("zipFileName", null);
         if (BackupZipUtil.isFileExistsInZip(fileName, walFileName, BackupDBUtil.getDBBackupFilePassword(fileName))) {
            return fileName;
         }
      }

      String zipFileName = "";
      JSONArray fullBackupList = BackupDBUtil.getFullBackupList(backupFileList);
      if (fullBackupList.length() > 0) {
         String fileName = fullBackupList.getJSONObject(0).optString("zipFileName", null);
         List<String> includeFileList = new ArrayList<>();
         includeFileList.add(this.getWALDirectory());
         unZip(fileName, backupDir, includeFileList, BackupDBUtil.getDBBackupFilePassword(fileName));
         File pgxlogDir = new File(backupDir + File.separator + this.getWALDirectory());
         File walFile = new File(pgxlogDir, walFileName);
         if (walFile.exists()) {
            zipFileName = fileName;
         }

         FileUtil.deleteDir(pgxlogDir);
      }

      return zipFileName;
   }

   private static void unZip(String fileName, String backupDir, List<String> includeFileList, String archivePassword) throws Exception {
      SevenZipUtils.unZip(new File(fileName), new File(backupDir), includeFileList, null, archivePassword);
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

   protected void zip(
      File zipFolder,
      String zipFileName,
      File contentDirectory,
      boolean includeContentDirectoryToo,
      boolean includeFilesInContentDirectory,
      List<String> includeFileList,
      List<String> excludeFileList,
      String archivePassword,
      String encAlgo
   ) throws BackupRestoreException {
      if (excludeFileList == null) {
         excludeFileList = new ArrayList<>();
      }

      excludeFileList.add("archive.bat");
      super.zip(
         zipFolder,
         zipFileName,
         contentDirectory,
         includeContentDirectoryToo,
         includeFilesInContentDirectory,
         includeFileList,
         excludeFileList,
         archivePassword,
         encAlgo
      );
   }
}
