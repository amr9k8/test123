package com.manageengine.ads.fw.db.backup;

import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupHandler;
import com.adventnet.db.adapter.BackupResult;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_CONTENT_TYPE;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_MODE;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_STATUS;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_TYPE;
import com.adventnet.db.adapter.postgres.PostgresBackupHandler;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.mfw.VersionHandler;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.json.JSONObject;

public class BackUpRestoreHandler implements VersionHandler {
   public static String archiveExtension = ".zip";
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static int backupDB(String backupDir, String backupFile) {
      JSONObject backupConfig = AutoBackupHandler.getBackupConfig();
      return backupDB(backupDir, backupFile, backupConfig);
   }

   public static int backupDB(String backupDir, String backupFile, JSONObject backupConfig) {
      int backUpStatus = 2;

      try {
         Class.forName("com.adventnet.db.adapter.BackupDBParams");
         BackupHandler backupHandler = null;
         String tempDir = CommonUtil.getTempDir();
         DBAdapter dbAdapter = RelationalAPI.getInstance().getDBAdapter();
         String DBName = PersistenceInitializer.getConfigurationValue("DBName");
         if (dbAdapter.getDBProps().getProperty("backuphandler") != null) {
            backupHandler = dbAdapter.getBackupHandler();
         } else if ("postgres".equalsIgnoreCase(DBName)) {
            backupHandler = (BackupHandler)Class.forName("com.manageengine.ads.fw.db.backup.ADSPostgresBackupHandler").newInstance();
         } else if ("mssql".equalsIgnoreCase(DBName)) {
            backupHandler = (BackupHandler)Class.forName("com.manageengine.ads.fw.db.backup.ADSMssqlBackupHandler").newInstance();
         }

         updateBackupContentType(DBName, backupConfig);
         BackupDBParams params = new BackupDBParams();
         params.backupStartTime = System.currentTimeMillis();
         backupFile = backupFile == null ? getBackupZipFileName() : backupFile;
         params.zipFileName = backupFile.endsWith(archiveExtension) ? backupFile : backupFile + archiveExtension;
         if (BackupDBUtil.isValidUNCPath(backupDir)) {
            params.backupFolder = new File(tempDir);
         } else {
            params.backupFolder = new File(backupDir);
         }

         params.backupLabelWaitDuration = 200;
         params.backupType = BACKUP_TYPE.valueOf(backupConfig.optString("BACKUP_TYPE", null));
         params.backupContentType = BACKUP_CONTENT_TYPE.valueOf(backupConfig.optString("BACKUP_CONTENT_TYPE", null));
         params.backupMode = BACKUP_MODE.ONLINE_BACKUP;
         BackupResult backupResult = backupHandler.doBackup(params);
         backupHandler.doCleanup(backupResult.getFilesToBeCleaned());
         if (backupResult.getBackupStatus() == BACKUP_STATUS.BACKUP_SUCCESSFULLY_COMPLETED) {
            backUpStatus = 1;
            if (BackupDBUtil.isValidUNCPath(backupDir)) {
               byte var11;
               try {
                  tempDir = tempDir + File.separator + params.zipFileName;
                  FileUtils.copyFileToDirectory(new File(tempDir), new File(backupDir));
                  return backUpStatus;
               } catch (Exception var16) {
                  logger.log(Level.SEVERE, var16.getMessage(), (Throwable)var16);
                  var11 = 2;
               } finally {
                  FileUtil.deleteFile(tempDir);
               }

               return var11;
            }
         } else if (backupResult.getBackupStatus() == BACKUP_STATUS.BACKUP_PROCESS_IN_PROGRESS) {
            backUpStatus = 3;
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, " ", (Throwable)var18);
      }

      return backUpStatus;
   }

   public static void updateBackupContentType(String dbName, JSONObject backupConfig) throws Exception {
      String backupContentType = backupConfig.optString("BACKUP_CONTENT_TYPE", null);
      Boolean isBundledDumpBackupEnabled = CommonUtil.getProductParamBooleanValue(CommonUtil.getProductId(), "USE_DUMP_BACKUP_FOR_BUNDLEDDB");
      if ("postgres".equalsIgnoreCase(dbName) && backupContentType.equalsIgnoreCase("BINARY")) {
         if (!new PostgresBackupHandler().checkBinaryForFullBackup()) {
            logger.log(Level.INFO, "Binary backup is not supported by current version of PgSQL. Hence taking Dump backup...");
            backupContentType = "DUMP";
            backupConfig.put("BACKUP_CONTENT_TYPE", backupContentType);
            AutoBackupHandler.setBackupConfig(backupConfig);
         } else if (!DBUtil.isBuiltInDB()) {
            logger.log(Level.INFO, "Postgres Online Backup does not support binary backup for installed DB. Hence taking Dump backup...");
            backupContentType = "DUMP";
            backupConfig.put("BACKUP_CONTENT_TYPE", backupContentType);
            AutoBackupHandler.setBackupConfig(backupConfig);
         }
      } else if ("mssql".equalsIgnoreCase(dbName) && backupContentType.equalsIgnoreCase("DUMP")) {
         logger.log(Level.INFO, "Mssql does not support dump backup solution. Hence taking binary backup...");
         backupContentType = "BINARY";
         backupConfig.put("BACKUP_CONTENT_TYPE", backupContentType);
         AutoBackupHandler.setBackupConfig(backupConfig);
      } else if (DBUtil.isBuiltInDB()
         && backupContentType.equalsIgnoreCase("DUMP")
         && new PostgresBackupHandler().checkBinaryForFullBackup()
         && !isBundledDumpBackupEnabled) {
         logger.log(Level.INFO, "Since it is bundled Postgres DB. Taking binary backup...");
         backupContentType = "BINARY";
         backupConfig.put("BACKUP_CONTENT_TYPE", backupContentType);
         AutoBackupHandler.setBackupConfig(backupConfig);
      }
   }

   public static int fullBackupDB(String backupDir, String backupFile) {
      JSONObject backupConfig = AutoBackupHandler.getBackupConfig();

      try {
         backupConfig.put("BACKUP_TYPE", "FULL_BACKUP");
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return backupDB(backupDir, backupFile, backupConfig);
   }

   private static String getBackupZipFileName() {
      Calendar calender = Calendar.getInstance();
      SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy_MM_dd_HH_mm_ss");
      String displayName = CommonUtil.getProductTagName();
      return displayName + "_Backup_" + dateFormat.format(calender.getTime());
   }

   public String getCurrentVersion() {
      String version = null;

      try {
         JSONObject versionDetails = new JSONObject();
         Properties productDetails = CommonUtil.getProductDetails();
         versionDetails.put("versionNo", Long.parseLong(productDetails.getProperty("product.build_number")));
         versionDetails.put("backupTime", System.currentTimeMillis());
         versionDetails.put("productName", productDetails.getProperty("product.name"));
         version = versionDetails.toString();
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return version;
   }

   public boolean isCompatible(String buildNumberFromZip) {
      boolean result = false;

      try {
         JSONObject buildNoFromZip = new JSONObject(buildNumberFromZip);
         JSONObject buildNoFromConfFile = new JSONObject(this.getCurrentVersion());
         String zipVersionNo = buildNoFromZip.optString("versionNo", null);
         String confVersionNo = buildNoFromConfFile.optString("versionNo", null);
         String zipProductName = buildNoFromZip.optString("productName", null);
         String confProductName = buildNoFromConfFile.optString("productName", null);
         result = zipVersionNo.equalsIgnoreCase(confVersionNo) && zipProductName.equalsIgnoreCase(confProductName);
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return result;
   }

   public long getCurrentBuildNumber() {
      Properties productDetails = CommonUtil.getProductDetails();
      return Long.parseLong(productDetails.getProperty("product.build_number"));
   }

   public static boolean isPasswordProtected() {
      return getPasswordProvider() != null;
   }

   public static String getPasswordProvider() {
      Properties props = PersistenceInitializer.getConfigurationProps("BackupRestore");
      return props != null ? props.getProperty("PasswordProvider") : null;
   }

   static {
      try {
         if (PersistenceInitializer.getConfigurationProps("BackupRestore") == null) {
            PersistenceInitializer.loadPersistenceConfigurations();
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, " ", (Throwable)var1);
      }

      if (isPasswordProtected()) {
         archiveExtension = ".ezip";
      }
   }
}
