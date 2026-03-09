package com.manageengine.ads.fw.db.backup;

import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_TYPE;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.io.File;
import java.io.FilenameFilter;
import java.sql.Connection;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class BackupDBUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String errorKey = null;

   public static ArrayList<String> getExcludedTableList() {
      ArrayList<String> excludedTables = null;

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSBDBExcludeTables", (Criteria)null);
         Iterator itr = obj.getRows("ADSBDBExcludeTables");
         if (obj.containsTable("ADSBDBExcludeTables")) {
            excludedTables = new ArrayList<>();

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               String tableName = (String)row.get("TABLE_NAME");
               excludedTables.add(tableName);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      logger.log(Level.INFO, "In BackupDBUtil - Excluded tables are: " + excludedTables);
      return excludedTables;
   }

   static ArrayList<String> getExcludedTableList(RelationalAPI relationalAPI, Connection conn) {
      ArrayList<String> excludedTables = new ArrayList<>();
      String query = "SELECT table_name FROM ADSBDBExcludeTables";

      try {
         DataSet ds = relationalAPI.executeQuery(query, conn);
         Throwable var5 = null;

         try {
            while (ds.next()) {
               excludedTables.add(ds.getAsString(1));
            }
         } catch (Throwable var15) {
            var5 = var15;
            throw var15;
         } finally {
            if (ds != null) {
               if (var5 != null) {
                  try {
                     ds.close();
                  } catch (Throwable var14) {
                     var5.addSuppressed(var14);
                  }
               } else {
                  ds.close();
               }
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      logger.log(Level.INFO, "In BackupDBUtil - Excluded tables are: " + excludedTables);
      return excludedTables;
   }

   @Deprecated
   public static JSONObject getBackupDetails() {
      JSONObject backupDetails = new JSONObject();

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSBackupDB", (Criteria)null);
         Row row = obj.getFirstRow("ADSBackupDB");

         for (String col : row.getColumns()) {
            if (row.get(col) != null) {
               backupDetails.put(col, row.get(col));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      logger.log(Level.FINE, "In BackupDBUtil - BackupDetails : " + backupDetails);
      return backupDetails;
   }

   @Deprecated
   public static String getBackupName() {
      SimpleDateFormat dateFormat = new SimpleDateFormat("EEE MMM dd yyyy");
      return dateFormat.format(new Date());
   }

   public static void deleteFailedBackupFile(String backupDir) {
      File directory = new File(backupDir);
      if (directory.exists()) {
         File[] nonZipFiles = directory.listFiles(
            new FilenameFilter() {
               @Override
               public boolean accept(File dir, String name) {
                  return name.startsWith(CommonUtil.getProductTagName() + "_Backup_")
                     && !name.toLowerCase().endsWith(".zip")
                     && !name.toLowerCase().endsWith(BackUpRestoreHandler.archiveExtension);
               }
            }
         );
         logger.log(Level.INFO, "In deleteFailedBackupFile method");
         if (nonZipFiles != null && nonZipFiles.length > 0) {
            List<String> purgeFileList = new ArrayList<>();

            for (File nonZipFile : nonZipFiles) {
               purgeFileList.add(nonZipFile.getAbsolutePath());
            }

            FileUtil.deleteFiles(purgeFileList);
         }
      }
   }

   public static void deleteOldBackup(String backupDir, int oldDays) {
      long purgeTime = calculatePurgeTime(oldDays);
      logger.log(Level.INFO, "In deleteOldBackup method purgeTime : " + purgeTime + " Date : " + new Date(purgeTime));
      List<String> purgeFileList = getPurgeFileList(backupDir, purgeTime);
      FileUtil.deleteFiles(purgeFileList);
   }

   private static long calculatePurgeTime(int oldDays) {
      Calendar cal = Calendar.getInstance();
      cal.add(5, -1 * oldDays);
      return cal.getTimeInMillis();
   }

   private static List<String> getPurgeFileList(String backupDir, long purgeTime) {
      List<String> purgeFileList = new ArrayList<>();
      JSONArray backupFilesList = getAllBackupFileList(backupDir);

      try {
         for (int i = backupFilesList.length() - 1; i >= 0; i--) {
            long backupTime = Long.parseLong(backupFilesList.getJSONObject(i).optString("backupTime", null));
            if (backupTime > purgeTime) {
               break;
            }

            String zipFileName = backupFilesList.getJSONObject(i).optString("zipFileName", null);
            String zipFilePassword = getDBBackupFilePassword(zipFileName);
            if (isPurgeable(zipFileName, backupFilesList, zipFilePassword)) {
               purgeFileList.add(zipFileName);
               if (isFullBackup(zipFileName, zipFilePassword)) {
                  purgeFileList.addAll(getDependentFiles(zipFileName, backupFilesList));
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
      }

      return purgeFileList;
   }

   private static boolean isPurgeable(String zipFileName, JSONArray backupFilesList, String password) throws Exception {
      if (isDumpBackup(zipFileName, password)) {
         return true;
      } else {
         if (isFullBackup(zipFileName, password)) {
            String recentBackup = backupFilesList.getJSONObject(0).optString("zipFileName", null);
            String recentBackupFilePassword = getDBBackupFilePassword(recentBackup);
            if (!isFullBackup(recentBackup, recentBackupFilePassword) && !isDumpBackup(recentBackup, recentBackupFilePassword)) {
               Properties props = getProperties(recentBackup, recentBackupFilePassword);
               if (props != null && !props.isEmpty()) {
                  return !new File(zipFileName).getName().equalsIgnoreCase(props.getProperty("fullbackup_zipname"));
               }

               return true;
            }
         } else {
            String dbName = PersistenceInitializer.getConfigurationValue("DBName");
            if ("postgres".equalsIgnoreCase(dbName)) {
               File backupDir = new File(zipFileName).getParentFile();
               Properties props = getProperties(zipFileName);
               if (props != null && !props.isEmpty()) {
                  return !new File(backupDir, props.getProperty("fullbackup_zipname", "")).exists();
               }

               return true;
            }
         }

         return true;
      }
   }

   public static void deleteOldBackupOnFileLimit(String backupDir, int fileLimit) {
      int RETAIN_ALL = -1;
      if (fileLimit != -1) {
         List<String> purgeFileList = getPurgeFileList(backupDir, fileLimit);
         FileUtil.deleteFiles(purgeFileList);
      }
   }

   private static List<String> getPurgeFileList(String backupDir, int fileLimit) {
      List<String> purgeFileList = new ArrayList<>();
      JSONArray backupFilesList = getAllBackupFileList(backupDir);
      if (backupFilesList.length() > fileLimit) {
         Set<String> purgeFileSet = new HashSet<>();

         for (int i = backupFilesList.length() - 1; i >= 0 && backupFilesList.length() - purgeFileSet.size() > fileLimit; i--) {
            try {
               String zipFileName = backupFilesList.getJSONObject(i).optString("zipFileName", null);
               String zipFilePassword = getDBBackupFilePassword(zipFileName);
               if (isPurgeable(zipFileName, backupFilesList, zipFilePassword)) {
                  purgeFileSet.add(zipFileName);
                  if (isFullBackup(zipFileName, zipFilePassword)) {
                     purgeFileSet.addAll(getDependentFiles(zipFileName, backupFilesList));
                  }
               }
            } catch (Exception var8) {
               logger.log(Level.INFO, "", (Throwable)var8);
            }
         }

         purgeFileList.addAll(purgeFileSet);
      }

      return purgeFileList;
   }

   public static boolean isFullBackup(String backupZipFile, String password) {
      String[] propFileNames = new String[]{"postgresql.conf", "full_index.props"};

      try {
         for (String propFile : propFileNames) {
            if (BackupZipUtil.isFileExistsInZip(backupZipFile, propFile, password)) {
               return true;
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
      }

      return false;
   }

   public static boolean isDumpBackup(String backupZipFile, String password) {
      boolean isDump = false;

      try {
         isDump = BackupZipUtil.isFileExistsInZip(backupZipFile, "backuprestore.conf", password);
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return isDump;
   }

   public static JSONArray getAllBackupFileList(String backupDir) {
      JSONArray backupDetailsArray = new JSONArray();
      File[] listFiles = getAllZipFiles(backupDir);

      for (File listFile : listFiles) {
         try {
            JSONObject backupDetails = new JSONObject();
            String filePath = listFile.getCanonicalPath();
            Properties props = getProperties(filePath);
            if (props != null && !props.isEmpty() && props.getProperty("version") != null) {
               String version = props.getProperty("version");
               JSONObject productDetails = new JSONObject(version);
               if (productDetails.optString("productName").equals(CommonUtil.getProductName())) {
                  backupDetails.put("backupTime", productDetails.optString("backupTime", null));
                  backupDetails.put("zipFileName", filePath);
                  if (props.containsKey("backup_type")) {
                     backupDetails.put("backupType", props.getProperty("backup_type"));
                  }

                  backupDetailsArray.put(backupDetails);
               }
            } else {
               String zipFileName = listFile.getName();
               if (zipFileName.contains(CommonUtil.getProductTagName())) {
                  backupDetails.put("backupTime", listFile.lastModified());
                  backupDetails.put("zipFileName", filePath);
                  backupDetailsArray.put(backupDetails);
               }
            }
         } catch (Exception var12) {
            logger.log(Level.INFO, " ", (Throwable)var12);
         }
      }

      JSONUtil.sortJSONArray(backupDetailsArray, "backupTime");
      return backupDetailsArray;
   }

   private static File[] getAllZipFiles(String backupDir) {
      File[] listFiles = null;
      File directory = new File(backupDir);
      if (directory.exists()) {
         listFiles = directory.listFiles(new FilenameFilter() {
            @Override
            public boolean accept(File dir, String name) {
               return name.toLowerCase().endsWith(".zip") || name.toLowerCase().endsWith(BackUpRestoreHandler.archiveExtension);
            }
         });
      }

      return listFiles != null ? listFiles : new File[0];
   }

   @Deprecated
   public static JSONArray doSort(JSONArray backupDetailsArray) {
      try {
         for (int i = 1; i < backupDetailsArray.length(); i++) {
            for (int j = i; j > 0; j--) {
               JSONObject backupDetails = backupDetailsArray.getJSONObject(j);
               JSONObject previousBackupDetails = backupDetailsArray.getJSONObject(j - 1);
               if (backupDetails.getLong("backupTime") > previousBackupDetails.getLong("backupTime")) {
                  backupDetailsArray.put(j, previousBackupDetails);
                  backupDetailsArray.put(j - 1, backupDetails);
               }
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return backupDetailsArray;
   }

   private static List<String> getDependentFiles(String purgeFilePath, JSONArray backupFilesList) {
      List<String> dependentFileList = new ArrayList<>();
      JSONArray incrementalBackupList = getIncrementalBackupList(backupFilesList);
      String purgeFileName = new File(purgeFilePath).getName();

      try {
         for (int i = 0; i < incrementalBackupList.length(); i++) {
            String zipFileName = incrementalBackupList.getJSONObject(i).optString("zipFileName", null);
            Properties props = getProperties(zipFileName, getDBBackupFilePassword(zipFileName));
            if (purgeFileName.equalsIgnoreCase(props.getProperty("fullbackup_zipname"))) {
               dependentFileList.add(zipFileName);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return dependentFileList;
   }

   public static JSONArray getFullBackupList(JSONArray backupFilesList) {
      String backupType = BACKUP_TYPE.FULL_BACKUP.toString();
      return getBackupList(backupType, backupFilesList);
   }

   public static JSONArray getIncrementalBackupList(JSONArray backupFilesList) {
      String backupType = BACKUP_TYPE.INCREMENTAL_BACKUP.toString();
      return getBackupList(backupType, backupFilesList);
   }

   private static JSONArray getBackupList(String backupType, JSONArray backupFilesList) {
      JSONArray list = new JSONArray();

      try {
         for (int i = 0; i < backupFilesList.length(); i++) {
            String zipBackupType = "";
            if (backupFilesList.getJSONObject(i).has("backupType")) {
               zipBackupType = backupFilesList.getJSONObject(i).optString("backupType", null);
            }

            if (backupType.equalsIgnoreCase(zipBackupType)) {
               list.put(backupFilesList.getJSONObject(i));
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return list;
   }

   public static Properties getProperties(String backupZipFile, String archivePassword) throws Exception {
      String targetFileName = getPropertyFileName(backupZipFile, archivePassword);
      return BackupZipUtil.readProperty(backupZipFile, targetFileName, archivePassword);
   }

   public static Properties getProperties(String backupZipFile) {
      Properties props = new Properties();

      try {
         if (!BackUpRestoreHandler.isPasswordProtected()) {
            String targetFileName = getPropertyFileName(backupZipFile, "");
            ZipFile zipFile = new ZipFile(backupZipFile);
            ZipEntry entry = new ZipEntry(targetFileName);
            props.load(zipFile.getInputStream(entry));
            zipFile.close();
         } else {
            props = getProperties(backupZipFile, getDBBackupFilePassword(backupZipFile));
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return props;
   }

   public static String getPropertyFileName(String backupZipFile, String password) throws Exception {
      String[] propFileNames = new String[]{"version.conf", "index.props", "full_index.props", "incremental_index.props"};

      for (String name : propFileNames) {
         if (BackupZipUtil.isFileExistsInZip(backupZipFile, name, password)) {
            return name;
         }
      }

      throw new Exception("Invalid or corrupted backup zip file :: " + backupZipFile);
   }

   @Deprecated
   public static boolean compareSize(String backupDir) {
      boolean status = false;

      try {
         JSONArray backupFilesList = getBackupFilesList(backupDir);
         if (backupFilesList.length() > 1) {
            JSONObject backupDetails = backupFilesList.getJSONObject(0);
            String ZipFileName = backupDetails.optString("zipFileName", null);
            File zipFile = new File(ZipFileName);
            long backupFileSize = zipFile.length() / 1024L;
            backupDetails = backupFilesList.getJSONObject(1);
            String BackupFile = backupDetails.optString("zipFileName", null);
            File PreviousBackup = new File(BackupFile);
            long previousFileSize = PreviousBackup.length() / 1024L;
            if (backupFileSize < previousFileSize) {
               status = true;
            }
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, " ", (Throwable)var12);
      }

      return status;
   }

   @Deprecated
   public static JSONArray getBackupFilesList(String backupDir) {
      JSONObject criteria = new JSONObject();

      try {
         criteria.put("DB_NAME", "postgres");
         criteria.put("BACKUP_CONTENT_TYPE", "DUMP");
      } catch (JSONException var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return getBackupFilesList(backupDir, criteria);
   }

   public static JSONArray getBackupFilesList(String backupDir, JSONObject criteria) {
      JSONArray backupDetailsArray = new JSONArray();

      try {
         File[] listFiles = getAllZipFiles(backupDir);
         ArrayList<String> targetPropFileList = getTargetPropFileList(criteria);

         for (File listFile : listFiles) {
            JSONObject backupDetails = new JSONObject();
            String filePath = listFile.getCanonicalPath();

            for (String propFile : targetPropFileList) {
               String password = getDBBackupFilePassword(filePath);
               if (BackupZipUtil.isFileExistsInZip(filePath, propFile, password)) {
                  Properties props = getProperties(filePath, password);
                  if (props != null && !props.isEmpty()) {
                     JSONObject productDetails = new JSONObject(props.getProperty("version"));
                     String versionNo = productDetails.optString("versionNo", null);
                     String currentVersion = new JSONObject(new BackUpRestoreHandler().getCurrentVersion()).optString("versionNo", null);
                     if (productDetails.optString("productName").equals(CommonUtil.getProductName()) && currentVersion.equalsIgnoreCase(versionNo)) {
                        backupDetails.put("backupTime", productDetails.optString("backupTime", null));
                        backupDetails.put("zipFileName", filePath);
                        if (props.containsKey("backup_type")) {
                           backupDetails.put("backupType", props.getProperty("backup_type"));
                        }

                        backupDetailsArray.put(backupDetails);
                     }
                  } else {
                     String zipFileName = listFile.getName();
                     if (zipFileName.contains(CommonUtil.getProductTagName())) {
                        backupDetails.put("backupTime", listFile.lastModified());
                        backupDetails.put("zipFileName", filePath);
                        backupDetailsArray.put(backupDetails);
                     }
                  }
               }
            }
         }

         JSONUtil.sortJSONArray(backupDetailsArray, "backupTime");
      } catch (Exception var18) {
         logger.log(Level.INFO, "", (Throwable)var18);
      }

      return backupDetailsArray;
   }

   private static ArrayList<String> getTargetPropFileList(JSONObject criteria) throws Exception {
      String dbName = criteria.optString("DB_NAME", null);
      ArrayList<String> targetPropFileList = new ArrayList<>();
      if ("postgres".equalsIgnoreCase(dbName)) {
         targetPropFileList.add("version.conf");
         targetPropFileList.add("index.props");
         if (criteria.has("BACKUP_CONTENT_TYPE")) {
            if ("DUMP".equalsIgnoreCase(criteria.optString("BACKUP_CONTENT_TYPE", null))) {
               targetPropFileList.remove("index.props");
            } else {
               targetPropFileList.remove("version.conf");
            }
         }
      } else if ("mssql".equalsIgnoreCase(dbName)) {
         targetPropFileList.add("full_index.props");
         targetPropFileList.add("incremental_index.props");
      }

      return targetPropFileList;
   }

   public static int compareVersion(String version1, String version2) {
      String[] a = version1.split("\\.");
      String[] b = version2.split("\\.");
      int minLen = a.length <= b.length ? a.length : b.length;

      for (int i = 0; i < minLen; i++) {
         int retVal = Integer.compare(Integer.parseInt(a[i]), Integer.parseInt(b[i]));
         if (retVal != 0) {
            return retVal;
         }
      }

      return Integer.compare(a.length, b.length);
   }

   public static int compareMajorVersion(String version1, String version2) {
      String a = version1.split("\\.")[0];
      String b = version2.split("\\.")[0];
      return Integer.compare(Integer.parseInt(a), Integer.parseInt(b));
   }

   public static JSONObject replaceBackupLocationRegex(JSONObject schedulerSettings) throws Exception {
      String backupLocation = schedulerSettings.optString("LOCATION", null);
      if (!backupLocation.isEmpty() && backupLocation.startsWith("%installationDirectory%")) {
         String serverHomePath = new File(System.getProperty("server.home")).getCanonicalPath();
         backupLocation = backupLocation.replace("%installationDirectory%", serverHomePath);
         backupLocation = new File(backupLocation).getCanonicalPath();
         schedulerSettings.put("LOCATION", backupLocation);
      }

      return schedulerSettings;
   }

   public static boolean isValidUNCPath(String path) {
      String uncPathRegex = "\\\\\\\\([^\\\\/*?\"<>|\\s]+)(\\\\[^\\\\/:*?\"<>|]+)+\\\\?";
      return Pattern.matches("\\\\\\\\([^\\\\/*?\"<>|\\s]+)(\\\\[^\\\\/:*?\"<>|]+)+\\\\?", path);
   }

   public static boolean isDBSupported() {
      boolean status = false;

      try {
         ProductDataProvider productData = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         JSONObject dbData = productData.isDBSupported();
         if (dbData.has("ERROR_KEY")) {
            setErrorKey(dbData.optString("ERROR_KEY", null));
         }

         status = dbData.optBoolean("DB_SUPPORTED");
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return status;
   }

   public static boolean isValidBackupLocation(JSONObject configuration) throws Exception {
      String backupDir = configuration.optString("LOCATION", null);
      if (backupDir.length() > 160) {
         setErrorKey("ads.admin.autobackup.cannot_exceed_max_path");
         return false;
      } else {
         if (isValidUNCPath(backupDir)) {
            if (!CommonUtil.isWindows()) {
               logger.log(Level.INFO, "Linux doesn't support shared path : {0}", backupDir);
               setErrorKey("ads.admin.autobackup.savesettings.invalidbackuplocation");
               return false;
            }

            String error = AutoBackupHandler.checkPermissionAndAuthenticate(configuration);
            if (!error.isEmpty()) {
               if (configuration.has("SCHEDULE_TASK") && configuration.getBoolean("SCHEDULE_TASK") && error.contains("serverunavailable")) {
                  String backupProcessorClass = AutoBackupHandler.getBackupProcessorClass(new JSONObject());
                  BackupProcessor backupProcessorImpl = (BackupProcessor)new WhitelistedReflectionHandler()
                     .forName(backupProcessorClass, DefaultBackupProcessorImpl.class.getName())
                     .newInstance();
                  backupProcessorImpl.backupRemoteLocationFail();
               }

               setErrorKey(error);
               return false;
            }
         } else if (!new File(backupDir).isDirectory()) {
            if (configuration.optBoolean("checkDirectoryExists") || !new File(backupDir).mkdirs()) {
               logger.log(Level.INFO, "Invalid backup location : {0}", backupDir);
               setErrorKey("ads.admin.autobackup.savesettings.invalidbackuplocation");
               return false;
            }
         } else if (!com.manageengine.ads.fw.common.util.FileUtil.isFolderWritePermitted(backupDir)) {
            logger.log(Level.WARNING, "No write access in backup location : {0}", backupDir);
            setErrorKey("ads.admin.autobackup.savesettings.nowriteaccessbackuplocation");
            return false;
         }

         return true;
      }
   }

   public static String getErrorKey() {
      return errorKey;
   }

   private static void setErrorKey(String code) {
      errorKey = code;
   }

   public static boolean isValidDBBackupFile(String backupFileName, String password) {
      try {
         return DBUtil.isMSSQL()
               && !BackupZipUtil.isFileExistsInZip(backupFileName, "full_index.props", password)
               && !BackupZipUtil.isFileExistsInZip(backupFileName, "incremental_index.props", password)
            ? false
            : DBUtil.isMSSQL()
               || BackupZipUtil.isFileExistsInZip(backupFileName, "index.props", password)
               || BackupZipUtil.isFileExistsInZip(backupFileName, "backuprestore.conf", password);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
         return false;
      }
   }

   public static boolean isDBBackupTaskIsRunning(Long productId) throws Exception {
      try {
         String tableName = "ADSBackupDBAudit";
         Criteria criteria = new Criteria(Column.getColumn("ADSBackupDBAudit", "STATUS"), 3, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSBackupDBAudit", "PRODUCT_ID"), productId, 0));
         DataObject dbAuditObject = CommonUtil.getPersistence().get("ADSBackupDBAudit", criteria);
         if (dbAuditObject.isEmpty()) {
            return false;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "A DB backup process is already in progress.", (Throwable)var4);
      }

      return true;
   }

   public static String getDBBackupFilePassword(String backupZipFileName) {
      String archivePassword = null;

      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         archivePassword = dataProvider.getDBBackupPassword(backupZipFileName, "BACKUP");
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception while getDBBackupPassword : ", (Throwable)var3);
      }

      return archivePassword;
   }
}
