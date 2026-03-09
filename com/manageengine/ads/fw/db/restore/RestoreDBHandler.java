package com.manageengine.ads.fw.db.restore;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.RestoreDB;
import com.adventnet.mfw.ServerInterface;
import com.adventnet.mfw.Starter;
import com.adventnet.mfw.logging.LoggerUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.db.backup.AutoBackupHandler;
import com.manageengine.ads.fw.db.backup.BackUpRestoreHandler;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.util.WrapperUtil;
import java.io.File;
import java.io.FileWriter;
import java.io.FilenameFilter;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class RestoreDBHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String auditFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "RestoreAuditTableData.json";
   private static HashMap<String, JSONArray> backupDataMap = new HashMap<>();
   private static JSONArray auditData = new JSONArray();

   public static void main(String[] args) {
      try {
         boolean isProductStartRequired = false;
         if (args.length > 3 && args[3] != null && Integer.valueOf(args[3]) == 1) {
            isProductStartRequired = true;
         } else if (args[1].equals("1")) {
            isProductStartRequired = true;
         }

         if (!isProductStartRequired) {
            args = Arrays.copyOf(args, args.length - 1);
            RestoreDB.main(args);
         } else {
            try {
               LoggerUtil.initLog("restore");
               Starter.loadSystemProperties();
               ServerInterface server = Starter.getNewServerClassInstance();
               Starter.initializeDiskSpaceMonitor();
               String src = args[0];
               String password = null;
               if (args[1].equals("-p")) {
                  password = args[2];
               }

               server.restoreDB(src, password);
            } catch (Exception var17) {
               logger.log(Level.SEVERE, "Exception while restoring backup: ", (Throwable)var17);
            } finally {
               Starter.shutDownDiskSpaceMonitor();
               String params = "-c";
               String serviceFile = System.getProperty("server.home") + File.separator + "bin" + File.separator + "wrapper.service";
               if (new File(serviceFile).exists()) {
                  params = "-t";
                  FileUtil.deleteFile(serviceFile);
               }

               ProcessUtil.execute(true, "runAsAdmin.bat", params);
            }
         }
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "Exception while restoring backup: ", (Throwable)var19);
      } finally {
         System.exit(0);
      }
   }

   public static JSONObject getAllRestoreHistory(JSONObject dateFormat) {
      JSONObject restoreDetails = new JSONObject();

      try {
         JSONArray restoreHistory = new JSONArray();
         restoreHistory.put(getRestoreHistory(dateFormat));
         JSONArray productDetails = JSONUtil.getTableDataAsJSON("ADSProductDetails", null);

         for (int i = 0; i < productDetails.length(); i++) {
            Long productId = productDetails.getJSONObject(i).optLong("PRODUCT_ID");
            if (CommonUtil.isProductActivated(productId)) {
               JSONObject history = getIntegratedProductHistory(productId);
               if (history != null && !history.isEmpty()) {
                  restoreHistory.put(history);
               }
            }
         }

         restoreDetails.put("RESTORE_HISTORY", restoreHistory);
         RestoreProcessor restoreProcessorImpl = ADSObjectBuilder.getInstance().getDBRestoreProcessorImpl();
         restoreDetails.put("isEnabledForMultipleUsers", restoreProcessorImpl.isEnabledForMultipleUsers());
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
      }

      return restoreDetails;
   }

   public static JSONObject getRestoreHistory(Long productID, JSONObject dateFormat) {
      JSONObject history = new JSONObject();

      try {
         if (CommonUtil.isSameProduct(productID)) {
            history = getRestoreHistory(dateFormat);
         } else if (CommonUtil.isProductIntegrated(productID)) {
            history = getIntegratedProductHistory(productID);
         }

         return history;
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
         return null;
      }
   }

   private static JSONObject getIntegratedProductHistory(long productID) {
      try {
         if (RestAPIUtil.checkApiExists(productID, "GET_DB_RESTORE_DETAILS")) {
            new JSONObject();
            Properties params = new Properties();
            RestAPI api = new RestAPI();
            api.execute(productID, "GET_DB_RESTORE_DETAILS", params);
            JSONObject e;
            if (api.isCommunicationFailed()) {
               e = new JSONObject();
               e.put("PRODUCT_NAME", CommonUtil.getProductDisplayName(productID));
               e.put("TAG_NAME", CommonUtil.getProductTagName(productID));
               e.put("COMP_NOT_AVAILABLE", "true");
            } else {
               e = api.getResponseJSON();
            }

            return e;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return null;
   }

   private static JSONObject getRestoreHistory(JSONObject dateFormat) {
      JSONObject restoreHistory = new JSONObject();

      try {
         restoreHistory.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
         restoreHistory.put("TAG_NAME", CommonUtil.getProductTagName());
         JSONArray auditDataList = getAuditTable();
         JSONArray restoreDataList = new JSONArray();

         for (int i = 0; i < auditDataList.length(); i++) {
            JSONObject auditData = auditDataList.getJSONObject(i);
            JSONObject restoreData = new JSONObject();
            restoreData.put("BACKUP_FILE", auditData.optString("BACKUP_FILE"));
            restoreData.put("BACKUP_SIZE", auditData.optString("BACKUP_SIZE"));
            Date date = new Date(auditData.getLong("RESTORE_STARTTIME"));
            String backupTime = TimeUtil.convertToTimeZone(TimeUtil.getConfiguredTimeZone(), date, dateFormat);
            restoreData.put("RESTORE_TIME", backupTime);
            restoreData.put("INITIATED_BY", auditData.optString("INITIATED_BY"));
            String status = getRestoreStatus(auditData);
            restoreData.put("STATUS", status);
            if (i == 0) {
               restoreHistory.put("LAST_RESTORE", restoreData);
            }

            restoreDataList.put(restoreData);
         }

         restoreHistory.put("AUDIT_HISTORY", restoreDataList);
         JSONObject backupData = getBackupData();
         JSONArray backupFiles = retrieveBackupFilesFromLocation(backupData, dateFormat);
         backupData.put("BACKUP_FILES", backupFiles);
         backupData.remove("PASSWORD");
         restoreHistory.put("AVAILABLE_BACKUPS", backupData.optInt("BACKUP_LENGTH"));
         restoreHistory.put("BACKUP_DATA", backupData);
         return restoreHistory;
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
         return null;
      }
   }

   private static JSONObject getBackupData() {
      JSONObject backupData = new JSONObject();

      try {
         JSONObject backupTableData = JSONUtil.getTableFirstRowASJSON("ADSBackupDB", null);
         backupTableData = BackupDBUtil.replaceBackupLocationRegex(backupTableData);
         String backupDir = backupTableData.optString("LOCATION");
         String locationType = BackupDBUtil.isValidUNCPath(backupDir) ? "ads.admin.dbrestore.settings.shared" : "ads.admin.dbrestore.settings.local";
         backupData.put("BACKUP_LOCATION", backupDir);
         backupData.put("BACKUP_LOCATION_TYPE", locationType);
         if (!backupTableData.optString("LOGON_NAME").isEmpty()) {
            backupData.put("LOGON_NAME", backupTableData.optString("LOGON_NAME"));
            backupData.put("PASSWORD", backupTableData.optString("PASSWORD"));
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return backupData;
   }

   private static String getRestoreStatus(JSONObject auditData) {
      String status = "ads.admin.autobackup.status.nodata";
      if (auditData.has("STATUS")) {
         status = getI18NKey(auditData.getInt("STATUS"));
      }

      return status;
   }

   private static String getI18NKey(int status) {
      switch (status) {
         case 1:
            return "ads.admin.dbrestore.status.success";
         case 2:
            return "ads.admin.dbrestore.status.failed";
         case 3:
            return "ads.admin.dbrestore.status.initiated";
         default:
            return null;
      }
   }

   private static JSONArray getAuditTable() {
      try {
         if (auditData.isEmpty()) {
            auditData = JSONUtil.getTableDataAsJSON("ADSRestoreDBAudit", null);
            auditData = JSONUtil.sortJSONArray(auditData, "RESTORE_STARTTIME");
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, "Error in getting audit values from DB.", (Throwable)var1);
      }

      return auditData;
   }

   public static void backupAuditDataAsJSON() {
      FileWriter file = null;

      try {
         file = new FileWriter(auditFile);
         file.write(getAuditTable().toString());
      } catch (Exception var10) {
         logger.log(Level.INFO, "Error in setting audit values into JSON file", (Throwable)var10);
      } finally {
         try {
            if (file != null) {
               file.close();
            }
         } catch (Exception var9) {
            logger.log(Level.INFO, " ", (Throwable)var9);
         }
      }
   }

   public static void setAuditTable(JSONObject configuration) {
      try {
         DataObject symParamDO = CommonUtil.getPersistence().constructDataObject();
         Row symParamRow = new Row("ADSRestoreDBAudit");
         symParamRow.set("BACKUP_FILE", configuration.optString("BACKUP_FILE"));
         symParamRow.set("BACKUP_SIZE", configuration.optString("FILE_SIZE"));
         symParamRow.set("INITIATED_BY", configuration.optString("INITIATED_BY"));
         symParamRow.set("RESTORE_STARTTIME", System.currentTimeMillis());
         symParamRow.set("STATUS", configuration.optInt("STATUS"));
         JSONObject dbType = new JSONObject();
         dbType.put("IS_BUNDLED", DBUtil.isBuiltInDB());
         dbType.put("DB_NAME", AutoBackupHandler.getDBName());
         symParamRow.set("DB_TYPE", dbType.toString());
         String dbVersion = RelationalAPI.getInstance().getDBAdapter().getDBInitializer().getVersion();
         symParamRow.set("DB_VERSION", dbVersion);
         symParamDO.addRow(symParamRow);
         CommonUtil.getPersistence().update(symParamDO);
         resetAuditData();
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in updating audit values into DB.", (Throwable)var5);
      }
   }

   private static void resetAuditData() {
      auditData = new JSONArray();
   }

   public static void checkLastRestoreStatus() {
      try {
         if (new File(auditFile).exists()) {
            RestoreProcessor restoreProcessorImpl = ADSObjectBuilder.getInstance().getDBRestoreProcessorImpl();
            restoreProcessorImpl.postRestore();
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, " ", (Throwable)var1);
      }
   }

   public static void updateLastRestoreStatus(int status, boolean updateToDB) {
      FileWriter file = null;

      try {
         if (new File(auditFile).exists()) {
            String fileContent = com.manageengine.ads.fw.common.util.FileUtil.getFileContent(new File(auditFile), null);
            if (fileContent != null) {
               JSONArray auditDetails = new JSONArray(fileContent);
               if (auditDetails.optJSONObject(0).optInt("STATUS") == 3) {
                  auditDetails.optJSONObject(0).put("STATUS", Integer.toString(status));
                  file = new FileWriter(auditFile);
                  file.write(auditDetails.toString());
                  file.close();
               }

               if (updateToDB) {
                  Long criteriaCheckTime = 0L;
                  Row row = DBUtil.getFirstRow("ADSRestoreDBAudit", "RESTORE_STARTTIME", null, false);
                  if (row != null) {
                     criteriaCheckTime = (Long)row.get("RESTORE_STARTTIME");
                  }

                  if (row != null && (Integer)row.get("STATUS") == 3) {
                     Criteria criteria = new Criteria(Column.getColumn("ADSRestoreDBAudit", "RESTORE_STARTTIME"), criteriaCheckTime, 0);
                     DBUtil.updateColumn("ADSRestoreDBAudit", criteria, "STATUS", String.valueOf(2));
                  }

                  for (int i = 0; i < auditDetails.length(); i++) {
                     JSONObject auditDetail = auditDetails.optJSONObject(i);
                     if (auditDetail.optLong("RESTORE_STARTTIME") > criteriaCheckTime) {
                        DBUtil.addRow("ADSRestoreDBAudit", auditDetail);
                     }
                  }

                  resetAuditData();
                  FileUtil.deleteFile(auditFile);
                  String backupFile = FilenameUtils.getName(auditDetails.optJSONObject(0).optString("BACKUP_FILE"));
                  String tempBackupFile = CommonUtil.getTempDir() + File.separator + backupFile;
                  FileUtil.deleteFile(tempBackupFile);
               }
            }
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, "Error in updating last restore audit status" + var17.getMessage());
      } finally {
         try {
            if (file != null) {
               file.close();
            }
         } catch (Exception var16) {
            logger.log(Level.INFO, " ", (Throwable)var16);
         }
      }
   }

   private static JSONObject getLastRestoreDetails() {
      JSONObject lastRestoreDetails = new JSONObject();

      try {
         JSONArray auditData = getAuditTable();
         if (auditData.length() > 0) {
            lastRestoreDetails = auditData.getJSONObject(0);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error in getting last restore Details", (Throwable)var2);
      }

      return lastRestoreDetails;
   }

   public static JSONObject retrieveBackup(JSONObject params, JSONObject dateFormat) {
      JSONObject backupData = new JSONObject();

      try {
         String productName = params.optString("PRODUCT_NAME");
         if (CommonUtil.isSameProduct(productName)) {
            if (!BackupDBUtil.isDBSupported()) {
               backupData.put("eSTATUS", BackupDBUtil.getErrorKey());
               return backupData;
            }

            String backupDir = URLDecoder.decode(params.optString("BACKUP_LOCATION"), "UTF-8");
            if (BackupDBUtil.isValidUNCPath(backupDir)) {
               JSONObject defaultBackupData = getBackupData();
               if (backupDir.equals(defaultBackupData.optString("BACKUP_LOCATION")) && params.optString("PASSWORD").isEmpty()) {
                  params.put("PASSWORD", defaultBackupData.optString("PASSWORD"));
               }
            }

            if (!backupDataMap.containsKey(backupDir) || !params.has("START_INDEX") && !params.has("IS_ASCENDING")) {
               params.put("LOCATION", backupDir);
               params.put("checkDirectoryExists", true);
               if (!BackupDBUtil.isValidBackupLocation(params)) {
                  backupData.put("eSTATUS", BackupDBUtil.getErrorKey());
                  return backupData;
               }
            }

            JSONArray backupFiles = retrieveBackupFilesFromLocation(params, dateFormat);
            backupData.put("BACKUP_FILES", backupFiles);
            backupData.put("AVAILABLE_BACKUPS", params.optInt("BACKUP_LENGTH"));
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in retrieving backup files: ", (Throwable)var6);
      }

      return backupData;
   }

   private static JSONArray retrieveBackupFilesFromLocation(JSONObject params, JSONObject dateFormat) {
      JSONArray backupFilesList = new JSONArray();

      try {
         String backupDir = URLDecoder.decode(params.optString("BACKUP_LOCATION"), "UTF-8");
         if (!backupDataMap.containsKey(backupDir) || !params.has("START_INDEX") && !params.has("IS_ASCENDING")) {
            if (backupDataMap.containsKey(backupDir)) {
               backupDataMap.remove(backupDir);
            }

            JSONArray backupFiles = new JSONArray();
            JSONObject validateParams = com.manageengine.ads.fw.common.util.FileUtil.getZipValidateParams("BACKUP_FILE");
            long maxSize = validateParams.optLong("maxSize", 2097152L);
            File[] listFiles = getAllZipFiles(backupDir);

            for (File listFile : listFiles) {
               try {
                  JSONObject backupDetails = new JSONObject();
                  String filePath = listFile.getCanonicalPath();
                  boolean isValidfileExtension = com.manageengine.ads.fw.common.util.FileUtil.validateFileExtension(
                     filePath, "ZIP_FILE", "zip", maxSize, new String[]{BackUpRestoreHandler.archiveExtension}
                  );
                  if (isValidfileExtension) {
                     long size = listFile.length();
                     if (size != 0L && size < 1024L) {
                        size = 1024L;
                     }

                     size /= 1024L;
                     String fileSize = size + " KB";
                     if (size >= 1024L) {
                        size /= 1024L;
                        fileSize = size + " MB";
                     }

                     Date date = new Date(listFile.lastModified());
                     String backupTime = TimeUtil.convertToTimeZone(TimeUtil.getConfiguredTimeZone(), date, dateFormat);
                     backupDetails.put("FILE_NAME", listFile.getName());
                     backupDetails.put("BACKUP_TIME", backupTime);
                     backupDetails.put("FILE_SIZE", fileSize);
                     backupFiles.put(backupDetails);
                  }
               } catch (Exception var21) {
                  logger.log(Level.FINE, " ", (Throwable)var21);
               }
            }

            backupDataMap.put(backupDir, backupFiles);
         }

         JSONArray backupListArray = backupDataMap.get(backupDir);
         boolean isAscending = params.optBoolean("IS_ASCENDING", true);
         JSONUtil.sortStringArray(backupListArray, "FILE_NAME", isAscending);
         params.put("BACKUP_LENGTH", backupListArray.length());
         int startIndex = params.optInt("START_INDEX", 1);
         int endIndex = params.optInt("END_INDEX", 25);
         int searchCount = 0;
         if (endIndex > params.optInt("BACKUP_LENGTH")) {
            endIndex = params.optInt("BACKUP_LENGTH");
         }

         for (String searchContent = params.optString("SEARCH_KEY"); startIndex <= endIndex; startIndex++) {
            JSONObject backupFile = backupListArray.optJSONObject(startIndex - 1);
            String fileName = backupFile.optString("FILE_NAME");
            if (searchContent.equals("")) {
               backupFilesList.put(backupFile);
            } else if (fileName.toLowerCase().contains(searchContent.toLowerCase())) {
               backupFilesList.put(backupFile);
               searchCount++;
            }
         }

         if (searchCount != 0) {
            params.put("BACKUP_LENGTH", searchCount);
         }
      } catch (Exception var22) {
         logger.log(Level.INFO, "Error in retrieving backup files: ", (Throwable)var22);
      }

      return backupFilesList;
   }

   private static File[] getAllZipFiles(String backupDir) {
      File[] listFiles = null;
      File directory = new File(backupDir);
      if (directory.exists()) {
         listFiles = directory.listFiles(new FilenameFilter() {
            @Override
            public boolean accept(File dir, String name) {
               return name.toLowerCase().endsWith(BackUpRestoreHandler.archiveExtension);
            }
         });
      }

      return listFiles != null ? listFiles : new File[0];
   }

   public static JSONObject restoreBackup(JSONObject params, JSONObject dateFormat) {
      JSONObject result = new JSONObject();

      try {
         String productName = params.optString("PRODUCT_NAME");
         if (CommonUtil.isSameProduct(productName)) {
            if (HAHandler.isHAEnabled()) {
               result.put("eSTATUS", "ads.admin.dbrestore.status.ha_enabled");
               return result;
            }

            JSONObject lastAuditDetails = getLastRestoreDetails();
            if (lastAuditDetails.length() > 0 && lastAuditDetails.optInt("STATUS") == 3) {
               result.put("eSTATUS", "ads.admin.dbrestore.status.restore_running");
               return result;
            }

            String backupDir = URLDecoder.decode(params.optString("BACKUP_LOCATION"), "UTF-8");
            if (!backupDir.endsWith("\\")) {
               backupDir = backupDir + "\\";
            }

            String backupFileToRestore = StrUtil.decodeURIComponent(params.optString("BACKUP_FILE"));
            String backupFile = backupDir + backupFileToRestore;
            String tempBackupFile = CommonUtil.getTempDir() + File.separator + backupFileToRestore;
            if (BackupDBUtil.isValidUNCPath(backupDir)) {
               FileUtils.copyFile(new File(backupFile), new File(tempBackupFile));
               params.put("BACKUP_LOCATION", tempBackupFile);
            } else {
               params.put("BACKUP_LOCATION", backupFile);
            }

            params.put("BACKUP_FILE", backupFile);
            params.put("STATUS", 3);
            RestoreProcessor restoreProcessorImpl = ADSObjectBuilder.getInstance().getDBRestoreProcessorImpl();
            JSONObject backupCheck = restoreProcessorImpl.checkBackupFileToRestore(params);
            if (backupCheck.has("eSTATUS")) {
               result.put("eSTATUS", backupCheck.get("eSTATUS"));
               FileUtil.deleteFile(tempBackupFile);
               return result;
            }

            restoreProcessorImpl.preRestore(params);
            JSONObject lastRestoreData = new JSONObject();
            JSONObject auditDetails = getLastRestoreDetails();
            lastRestoreData.put("BACKUP_FILE", auditDetails.optString("BACKUP_FILE"));
            lastRestoreData.put("BACKUP_SIZE", auditDetails.optString("BACKUP_SIZE"));
            Date date = new Date(auditDetails.getLong("RESTORE_STARTTIME"));
            String backupTime = TimeUtil.convertToTimeZone(TimeUtil.getConfiguredTimeZone(), date, dateFormat);
            lastRestoreData.put("RESTORE_TIME", backupTime);
            lastRestoreData.put("INITIATED_BY", auditDetails.optString("INITIATED_BY"));
            String status = getRestoreStatus(auditDetails);
            lastRestoreData.put("STATUS", status);
            result.put("LAST_RESTORE", lastRestoreData);
            List<String> commandList = new ArrayList<>();
            commandList.add("restoreDB.bat");
            commandList.add("RESTART");
            commandList.add(params.optString("BACKUP_LOCATION"));
            if (backupCheck.has("BACKUP_PASSWORD")) {
               commandList.add("-p");
               commandList.add(backupCheck.optString("BACKUP_PASSWORD"));
            }

            RestoreDBHandler.RestoreThread restore = new RestoreDBHandler.RestoreThread(commandList);
            Runtime.getRuntime().addShutdownHook(restore);
            System.setProperty("skipDownTimeAlarm", "true");
            WrapperUtil.stopWrapper(false);
            result.put("sSTATUS", "Success");
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, "Error in restoring backup: ", (Throwable)var18);
      }

      return result;
   }

   public static String getMETrackAudit() {
      String auditData = "NA";

      try {
         JSONObject lastRestoreDetails = getLastRestoreDetails();
         if (lastRestoreDetails.length() > 0) {
            JSONObject auditDetails = new JSONObject();
            auditDetails.put("RESTORE_TIME", lastRestoreDetails.optLong("RESTORE_STARTTIME"));
            auditDetails.put("FILE_SIZE", lastRestoreDetails.optString("BACKUP_SIZE"));
            auditDetails.put("STATUS", getRestoreStatus(lastRestoreDetails));
            auditDetails.put("DB_TYPE", lastRestoreDetails.optString("DB_TYPE"));
            auditDetails.put("DB_VERSION", lastRestoreDetails.optString("DB_VERSION"));
            auditData = auditDetails.toString();
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error in getting db restore ME audit: ", (Throwable)var3);
      }

      return auditData;
   }

   public static class RestoreThread extends Thread {
      private List<String> commandList = new ArrayList<>();

      public RestoreThread(List<String> commandList) {
         this.commandList = commandList;
      }

      @Override
      public void run() {
         try {
            ProcessUtil.executeFromBin(this.commandList);
         } catch (Exception var2) {
            RestoreDBHandler.logger.log(Level.INFO, " ", (Throwable)var2);
         }
      }
   }
}
