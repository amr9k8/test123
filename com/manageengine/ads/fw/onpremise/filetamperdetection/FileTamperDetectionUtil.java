package com.manageengine.ads.fw.onpremise.filetamperdetection;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.iprestriction.IPRestrictionHandler;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.SchedulerUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.io.FileInputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Map;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.apache.commons.codec.digest.DigestUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class FileTamperDetectionUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static String baseDirectory = System.getProperty("server.home");
   private static JSONObject fileTamperDetectionParams = null;
   private static JSONArray secondaryDefaultFiles = null;
   private static JSONArray tamperedFiles = new JSONArray();
   private static JSONArray newFiles = new JSONArray();
   private static JSONArray monitoredFiles = new JSONArray();
   private static JSONArray totalFiles = new JSONArray();
   private static boolean isScanRunning = false;

   protected static JSONObject getFileTamperDetectionDetails(JSONObject dateFormat, String address) {
      JSONObject fileTamperDetectionDetails = new JSONObject();

      try {
         fileTamperDetectionDetails.put("TAMPERED_FILES", retrieveFileData(tamperedFiles, 25, 1));
         fileTamperDetectionDetails.put("MONITORED_FILES", retrieveFileData(monitoredFiles, 25, 1));
         fileTamperDetectionDetails.put("NEW_FILES", retrieveFileData(newFiles, 25, 1));
         fileTamperDetectionDetails.put("TAMPERED_FILE_COUNT", tamperedFiles.length());
         fileTamperDetectionDetails.put("MONITORED_FILE_COUNT", monitoredFiles.length());
         fileTamperDetectionDetails.put("NEW_FILE_COUNT", newFiles.length());
         fileTamperDetectionDetails.put("IS_EXTERNAL_ACCESS_RESTRICTED", isExternalAccessRestricted());
         if (CommonUtil.isSameHost(address)) {
            fileTamperDetectionDetails.put("IS_LOCALHOST", true);
         } else {
            fileTamperDetectionDetails.put("IS_LOCALHOST", false);
         }

         if (getLastScannedMillis() != 0L) {
            fileTamperDetectionDetails.put("LAST_SCANNED_TIME", getLastScannedTime(dateFormat, getLastScannedMillis()));
         }

         if (scheduleStatus()) {
            Object scheduleTime = SchedulerUtil.getScheduleTime(SchedulerUtil.getScheduleID("FileTamperDetectionSchedule"));
            Calendar calendar = Calendar.getInstance();
            String nextScanTime = scheduleTime.toString();
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            calendar.setTime(sdf.parse(nextScanTime));
            nextScanTime = TimeUtil.convertToTimeZone(TimeUtil.getConfiguredTimeZone(), calendar.getTime(), dateFormat);
            fileTamperDetectionDetails.put("NEXT_SCAN_TIME", nextScanTime);
         }

         if (MailHandler.isMailConfigured()) {
            JSONObject mailSettings = MailHandler.getMailSettings();
            if (mailSettings.has("ADMIN_MAIL_ID")) {
               fileTamperDetectionDetails.put("ADMIN_MAIL_ID", mailSettings.optString("ADMIN_MAIL_ID"));
            }
         }

         fileTamperDetectionDetails.put("IS_SCAN_RUNNING", isScanRunning);
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
      }

      return fileTamperDetectionDetails;
   }

   private static JSONArray constructSearchList(JSONArray searchFiles, String searchContent) {
      JSONArray searchMatchedFiles = new JSONArray();

      try {
         if (searchFiles != null && searchFiles.length() > 0) {
            int i = 0;

            for (int searchCount = 0; i < searchFiles.length(); i++) {
               String fileName = searchFiles.getJSONObject(i).optString("FILE_NAME", null);
               String filePath = searchFiles.getJSONObject(i).optString("FILE_PATH", null);
               String fullFileName = filePath + File.separator + fileName;
               searchContent = searchContent.replace("/", File.separator);
               if (fullFileName.toLowerCase().contains(searchContent.toLowerCase())) {
                  searchMatchedFiles.put(searchCount, searchFiles.get(i));
                  searchCount++;
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return searchMatchedFiles;
   }

   protected static JSONObject retrieveFileData(JSONObject params) {
      JSONObject tableData = new JSONObject();

      try {
         String tableType = params.optString("TABLE_TYPE");
         int startIndex = params.optInt("START_INDEX", 1);
         int endIndex = params.optInt("END_INDEX", 25);
         String searchContent = params.optString("SEARCH_KEY");
         new JSONArray();
         if (tableType.equalsIgnoreCase("monitoredNavData")) {
            if (!searchContent.isEmpty()) {
               JSONArray searchMatchedFiles = constructSearchList(monitoredFiles, searchContent);
               tableData.put("MONITORED_FILES", retrieveFileData(searchMatchedFiles, endIndex, startIndex));
               tableData.put("AVAILABLE_SEARCH_FILE", searchMatchedFiles.length());
            } else {
               tableData.put("MONITORED_FILES", retrieveFileData(monitoredFiles, endIndex, startIndex));
            }
         } else if (tableType.equalsIgnoreCase("tamperedNavData")) {
            if (!searchContent.isEmpty()) {
               JSONArray var17 = constructSearchList(tamperedFiles, searchContent);
               tableData.put("TAMPERED_FILES", retrieveFileData(var17, endIndex, startIndex));
               tableData.put("AVAILABLE_SEARCH_FILE", var17.length());
            } else {
               tableData.put("TAMPERED_FILES", retrieveFileData(tamperedFiles, endIndex, startIndex));
            }
         } else if (tableType.equalsIgnoreCase("newFileNavData")) {
            if (!searchContent.isEmpty()) {
               JSONArray var18 = constructSearchList(newFiles, searchContent);
               tableData.put("NEW_FILES", retrieveFileData(var18, endIndex, startIndex));
               tableData.put("AVAILABLE_SEARCH_FILE", var18.length());
            } else {
               tableData.put("NEW_FILES", retrieveFileData(newFiles, endIndex, startIndex));
            }
         } else {
            new JSONArray();
            JSONArray totalFileData;
            if (!searchContent.isEmpty()) {
               JSONArray var19 = constructSearchList(totalFiles, searchContent);
               totalFileData = retrieveFileData(var19, endIndex, startIndex);
               tableData.put("AVAILABLE_SEARCH_FILE", var19.length());
            } else {
               totalFileData = retrieveFileData(totalFiles, endIndex, startIndex);
            }

            JSONArray totalTamperedFiles = new JSONArray();
            JSONArray totalMonitoredFiles = new JSONArray();
            JSONArray totalNewFiles = new JSONArray();
            if (totalFileData != null && totalFileData.length() > 0) {
               int i = 0;
               int tamperedIndex = 0;
               int newFileIndex = 0;

               for (int monitoredFileIndex = 0; i < totalFileData.length(); i++) {
                  String tableDataType = totalFileData.getJSONObject(i).optString("TABLE_TYPE", null);
                  if (tableDataType != null && tableDataType.equalsIgnoreCase("tamperedFiles")) {
                     totalTamperedFiles.put(tamperedIndex, totalFileData.get(i));
                     tamperedIndex++;
                  }

                  if (tableDataType != null && tableDataType.equalsIgnoreCase("monitoredFiles")) {
                     totalMonitoredFiles.put(newFileIndex, totalFileData.get(i));
                     newFileIndex++;
                  }

                  if (tableDataType != null && tableDataType.equalsIgnoreCase("newFiles")) {
                     totalNewFiles.put(monitoredFileIndex, totalFileData.get(i));
                     monitoredFileIndex++;
                  }
               }
            }

            tableData.put("TOTAL_TAMPERED_FILES", totalTamperedFiles);
            tableData.put("TOTAL_MONITORED_FILES", totalMonitoredFiles);
            tableData.put("TOTAL_NEW_FILES", totalNewFiles);
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, " ", (Throwable)var16);
      }

      return tableData;
   }

   private static JSONArray retrieveFileData(JSONArray filetype, int range, int startIndex) {
      JSONArray fileData = new JSONArray();
      int i = 0;
      if (filetype != null && filetype.length() > 0) {
         if (startIndex >= 1) {
            startIndex--;
         }

         while (startIndex < filetype.length() && startIndex != range) {
            fileData.put(i, filetype.get(startIndex));
            i++;
            startIndex++;
         }
      }

      return fileData;
   }

   public static void instantScan() {
      instantScan(false);
   }

   protected static void instantScan(boolean isSchedule) {
      try {
         isScanRunning = true;
         DeleteQuery deleteQuery = new DeleteQueryImpl("FwFileTamperDetectionMonitoredFiles");
         deleteQuery.setCriteria(null);
         FileTamperDetectionHandler.clearTableData(deleteQuery);
         Criteria criteria = new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "IS_CUSTOM_FILE"), true, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "IS_SCAN_ENABLED"), false, 0));
         FileTamperDetectionHandler.clearTableData(criteria);
         scanDirectory(baseDirectory);
         FileTamperDetectionHandler.postCustomFileAction();
         FileTamperDetectionHandler.setFileTamperDetectionParams("LAST_SCANNED_MILLIS", String.valueOf(System.currentTimeMillis()));
         fileTamperDetectionParams = null;
         resetFilesData();
         if (isTamperedFilesPresent()) {
            FileTamperDetectionHandler.updateTamperedAuditTable(tamperedFiles, true);
         }

         if (newFiles != null && newFiles.length() != 0) {
            FileTamperDetectionHandler.updateTamperedAuditTable(newFiles, false);
         }

         if (isTamperedFilesPresent() && isSchedule) {
            FileTamperDetectionActionInterface actionInterface = ADSObjectBuilder.getInstance().getFileTamperDetectionActionImpl();
            actionInterface.fileTamperDetectionActions();
         } else if (!isTamperedFilesPresent() && isExternalAccessRestricted()) {
            restrictExternalAccess(false);
         }

         isScanRunning = false;
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   protected static JSONObject getFileTamperDetectionParamValue() {
      try {
         if (fileTamperDetectionParams == null) {
            fileTamperDetectionParams = FileTamperDetectionHandler.getFileTamperDetectionParams();
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, " ", (Throwable)var1);
      }

      return fileTamperDetectionParams;
   }

   protected static Long getLastScannedMillis() throws Exception {
      Long lastScannedMillis = 0L;

      try {
         lastScannedMillis = getFileTamperDetectionParamValue().optLong("LAST_SCANNED_MILLIS");
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }

      return lastScannedMillis;
   }

   private static void scanDirectory(String dir) {
      try {
         Map<String, String> whitelistedFiles = FileTamperDetectionHandler.getWhitelistedFilesMap();
         Map<String, Long> whitelistedFileId = FileTamperDetectionHandler.getWhitelistedFileIdMap();
         String whitelistExtensions = getWhitelistExtensions();
         String excludeDir = getExcludeDir();
         String excludeFilePattern = getExcludeFilePattern();
         scanDirectory(dir, whitelistExtensions, whitelistedFiles, whitelistedFileId, excludeDir, excludeFilePattern);
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }
   }

   private static void scanDirectory(
      String dir, String whitelistExtensions, Map whitelistedFiles, Map whitelistedFileId, String excludeDir, String excludeFilePattern
   ) throws Exception {
      if (!SecurityFileUtil.isFilePathMatched(dir, baseDirectory)) {
         logger.log(Level.INFO, "Invalid Directory Received in Scanning - " + dir);
         throw new Exception("PRODUCT FILE TAMPER DETECTION :: Invalid Directory Received in Scanning");
      } else {
         File directory = new File(dir);
         String[] childEntries = directory.list();
         if (childEntries.length > 0) {
            for (int iter = 0; iter < childEntries.length; iter++) {
               String childEntry = childEntries[iter];
               int extIndex = childEntry.lastIndexOf(46);
               File childType = new File(dir + File.separator + childEntry);
               if (childType.isDirectory()) {
                  if (excludeDir != null) {
                     String scanDir = dir.substring(baseDirectory.length()) + File.separator + childEntry;
                     scanDir = scanDir.replace(File.separator, "/");
                     if (Pattern.matches(excludeDir, scanDir)) {
                        continue;
                     }
                  }

                  scanDirectory(dir + File.separator + childEntry, whitelistExtensions, whitelistedFiles, whitelistedFileId, excludeDir, excludeFilePattern);
               } else if (extIndex != -1 && whitelistExtensions != null && Pattern.matches(whitelistExtensions, childEntry.substring(extIndex))) {
                  if (excludeFilePattern != null) {
                     String scanFile = dir.substring(baseDirectory.length()) + File.separator + childEntry;
                     scanFile = scanFile.replace(File.separator, "/");
                     if (Pattern.matches(excludeFilePattern, scanFile)) {
                        continue;
                     }
                  }

                  String fullFileName = new File(dir.substring(baseDirectory.length()) + File.separator + childEntry).toString();
                  String filePath = "";
                  if (!new File(fullFileName).getParent().toString().equalsIgnoreCase(File.separator)) {
                     filePath = new File(fullFileName).getParent();
                  }

                  if (whitelistedFiles.containsKey(fullFileName)) {
                     String currentChecksum = getFileChecksum(baseDirectory, fullFileName);
                     JSONObject rowDataAsJSON = new JSONObject();
                     rowDataAsJSON.put("FILE_ID", whitelistedFileId.get(fullFileName));
                     if (!whitelistedFiles.get(fullFileName).equals(currentChecksum)
                        && !isSecondaryChecksumMatched((Long)whitelistedFileId.get(fullFileName), currentChecksum)) {
                        rowDataAsJSON.put("IS_TAMPERED", true);
                        rowDataAsJSON.put("CURRENT_CHECKSUM", currentChecksum);
                        rowDataAsJSON.put("CURRENT_FILE_SIZE", getFileSize(baseDirectory, fullFileName));
                     }

                     DBUtil.addRow("FwFileTamperDetectionMonitoredFiles", rowDataAsJSON);
                  } else {
                     String currentChecksum = getFileChecksum(baseDirectory, fullFileName);
                     JSONObject rowDataAsJSON = new JSONObject();
                     rowDataAsJSON.put("FILE_NAME", childEntry);
                     rowDataAsJSON.put("FILE_PATH", filePath);
                     rowDataAsJSON.put("CHECKSUM", currentChecksum);
                     rowDataAsJSON.put("FILE_SIZE", getFileSize(baseDirectory, fullFileName));
                     rowDataAsJSON.put("IS_CUSTOM_FILE", true);
                     rowDataAsJSON.put("IS_SCAN_ENABLED", false);
                     DBUtil.addRow("FwFileTamperDetectionWhitelistedFiles", rowDataAsJSON);
                  }
               }
            }
         }
      }
   }

   private static boolean isSecondaryChecksumMatched(Long fileID, String checksum) {
      boolean isSecondaryChecksumMatched = false;

      try {
         if (secondaryDefaultFiles == null) {
            secondaryDefaultFiles = FileTamperDetectionHandler.getSecondaryWhitelistedFiles();
         }

         if (secondaryDefaultFiles.length() > 0) {
            for (int i = 0; i < secondaryDefaultFiles.length(); i++) {
               if (secondaryDefaultFiles.getJSONObject(i).optString("CHECKSUM").equalsIgnoreCase(checksum)
                  && secondaryDefaultFiles.getJSONObject(i).optLong("FILE_ID") == fileID) {
                  return true;
               }
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return isSecondaryChecksumMatched;
   }

   private static String getWhitelistExtensions() throws Exception {
      String whitelistExtension = null;

      try {
         whitelistExtension = getFileTamperDetectionParamValue().optString("WHITELIST_EXTENSION_PATTERN");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in getWhitelistExtensions()", (Throwable)var2);
      }

      return whitelistExtension;
   }

   private static String getExcludeDir() throws Exception {
      String excludedDirectory = null;

      try {
         excludedDirectory = getFileTamperDetectionParamValue().optString("EXCLUDE_DIRECTORY_PATTERN");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in getExcludeDir()", (Throwable)var2);
      }

      return excludedDirectory;
   }

   private static String getExcludeFilePattern() throws Exception {
      String excludedFilePattern = null;

      try {
         excludedFilePattern = getFileTamperDetectionParamValue().optString("EXCLUDE_FILE_PATTERN");
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in getExcludeFilePattern()", (Throwable)var2);
      }

      return excludedFilePattern;
   }

   protected static String getFileChecksum(String homeDirectory, String fileName) throws Exception {
      String checkSum = null;
      FileInputStream fileStream = null;

      try {
         File inputFile = new File(homeDirectory + File.separator + fileName);
         if (!SecurityFileUtil.isFilePathMatched(String.valueOf(inputFile), homeDirectory)) {
            logger.log(Level.INFO, "Invalid Directory Received in Scanning - " + inputFile);
            throw new Exception("PRODUCT FILE TAMPER DETECTION :: Invalid Directory Received in Scanning");
         }

         if (inputFile.exists()) {
            fileStream = new FileInputStream(inputFile);
            checkSum = DigestUtils.sha256Hex(fileStream);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in getFileChecksum()", (Throwable)var8);
      } finally {
         CommonUtil.closeSilently(fileStream);
      }

      return checkSum;
   }

   protected static String getFileSize(String homeDirectory, String fileName) throws Exception {
      String formattedFileSize = null;

      try {
         String fullFileName = homeDirectory + File.separator + fileName;
         JSONObject fileSize = FileUtil.getFormattedFileSize(fullFileName);
         if (fileSize.has("SIZE_IN_GB")) {
            return fileSize.optLong("SIZE_IN_GB") + " GB";
         }

         if (fileSize.has("SIZE_IN_MB")) {
            return fileSize.optLong("SIZE_IN_MB") + " MB";
         }

         if (fileSize.has("SIZE_IN_KB")) {
            return fileSize.optLong("SIZE_IN_KB") + " KB";
         }

         long fileSizeInBytes = fileSize.optLong("SIZE_IN_BYTES");
         if (fileSizeInBytes == 0L) {
            formattedFileSize = fileSizeInBytes + " KB";
         } else {
            formattedFileSize = "1 KB";
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in getFileSize()", (Throwable)var7);
      }

      return formattedFileSize;
   }

   private static void resetFilesData() {
      try {
         tamperedFiles = FileTamperDetectionHandler.getTamperedFiles();
         monitoredFiles = FileTamperDetectionHandler.getMonitoredFiles();
         newFiles = FileTamperDetectionHandler.getNewFiles();
         getTotalFiles();
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception in resetFilesData()", (Throwable)var1);
      }
   }

   private static String getLastScannedTime(JSONObject dateFormat, Long lastScannedMillis) {
      String lastScannedTime = null;

      try {
         Date date = new Date(lastScannedMillis);
         lastScannedTime = TimeUtil.convertToTimeZone(TimeUtil.getConfiguredTimeZone(), date, dateFormat);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return lastScannedTime;
   }

   private static void getTotalFiles() throws Exception {
      int i = 0;
      if (tamperedFiles != null && tamperedFiles.length() > 0) {
         for (int j = 0; j < tamperedFiles.length(); j++) {
            JSONObject temp = tamperedFiles.getJSONObject(j);
            temp.put("TABLE_TYPE", "tamperedFiles");
            totalFiles.put(i, temp);
            i++;
         }
      }

      if (newFiles != null && newFiles.length() > 0) {
         for (int j = 0; j < newFiles.length(); j++) {
            JSONObject temp = newFiles.getJSONObject(j);
            temp.put("TABLE_TYPE", "newFiles");
            totalFiles.put(i, temp);
            i++;
         }
      }

      if (monitoredFiles != null && monitoredFiles.length() > 0) {
         for (int j = 0; j < monitoredFiles.length(); j++) {
            JSONObject temp = monitoredFiles.getJSONObject(j);
            temp.put("TABLE_TYPE", "monitoredFiles");
            totalFiles.put(i, temp);
            i++;
         }
      }
   }

   protected static String includeForScan(Long fileId) throws Exception {
      String status = "failure";

      try {
         Criteria customCriteria = new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "FILE_ID"), fileId, 0);
         Row customRow = DBUtil.getFirstRow("FwFileTamperDetectionWhitelistedFiles", customCriteria);
         if (customRow != null) {
            String fileName = customRow.get("FILE_NAME").toString();
            String filePath = customRow.get("FILE_PATH").toString();
            String checkSum = getFileChecksum(baseDirectory, filePath + File.separator + fileName);
            if (checkSum == null || checkSum.isEmpty()) {
               return status;
            }

            JSONObject rowDataAsJSON = new JSONObject();
            rowDataAsJSON.put("IS_SCAN_ENABLED", true);
            rowDataAsJSON.put("CHECKSUM", checkSum);
            DBUtil.updateRow("FwFileTamperDetectionWhitelistedFiles", customCriteria, rowDataAsJSON);
            status = "Success";
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return status;
   }

   protected static String restrictFileExecution(Long fileId) throws Exception {
      String status = "failure";

      try {
         Criteria customCriteria = new Criteria(Column.getColumn("FwFileTamperDetectionWhitelistedFiles", "FILE_ID"), fileId, 0);
         Row customRow = DBUtil.getFirstRow("FwFileTamperDetectionWhitelistedFiles", customCriteria);
         if (customRow != null) {
            String fileName = customRow.get("FILE_NAME").toString();
            String filePath = baseDirectory + customRow.get("FILE_PATH").toString();
            if (SecurityFileUtil.isFilePathMatched(filePath, baseDirectory)) {
               File executableFile = new File(filePath + File.separator + fileName);
               if (executableFile.exists()) {
                  Calendar calender = Calendar.getInstance();
                  SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy_MM_dd_HH_mm_ss_z");
                  File newFile = new File(filePath + File.separator + fileName + "_" + dateFormat.format(calender.getTime()) + ".txt");
                  boolean isChanged = executableFile.renameTo(newFile);
                  if (isChanged) {
                     status = "Success";
                  }
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, " ", (Throwable)var11);
      }

      return status;
   }

   protected static String restrictExternalAccess(boolean restrictAccess) throws Exception {
      String status = null;

      try {
         if (HAHandler.isHAEnabled()) {
            StartupUtil.setProductDetails("IS_EXTERNAL_ACCESS_RESTRICTED", String.valueOf(restrictAccess));
         }

         FileTamperDetectionHandler.setFileTamperDetectionParams("IS_EXTERNAL_ACCESS_RESTRICTED", String.valueOf(restrictAccess));
         fileTamperDetectionParams = null;
         IPRestrictionHandler.setForceIPRestrictionStatus(restrictAccess);
         status = "Success";
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return status;
   }

   private static boolean isExternalAccessRestricted() throws Exception {
      boolean isRestricted = false;

      try {
         if (HAHandler.isHAEnabled()) {
            if ("true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_EXTERNAL_ACCESS_RESTRICTED", null))) {
               return true;
            }

            return isRestricted;
         }

         isRestricted = getFileTamperDetectionParamValue().optBoolean("IS_EXTERNAL_ACCESS_RESTRICTED", false);
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }

      return isRestricted;
   }

   protected static boolean isTamperedFilesPresent() {
      boolean isTamperedFileDetected = false;

      try {
         if (tamperedFiles != null && tamperedFiles.length() != 0) {
            isTamperedFileDetected = true;
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }

      return isTamperedFileDetected;
   }

   protected static JSONObject getScanSchedulerSettings(JSONObject dateFormat) {
      JSONObject scanSchedulerDetails = new JSONObject();

      try {
         JSONObject fileTamperDetectionParamValues = getFileTamperDetectionParamValue();
         fileTamperDetectionParamValues.optBoolean("IS_SCAN_SCHEDULE_ENABLED");
         scanSchedulerDetails.put("IS_SCAN_SCHEDULE_ENABLED", fileTamperDetectionParamValues.optBoolean("IS_SCAN_SCHEDULE_ENABLED"));
         scanSchedulerDetails.put("ENABLE_NOTIFY", fileTamperDetectionParamValues.optBoolean("ENABLE_NOTIFICATION"));
         scanSchedulerDetails.put("DISABLE_ACCESS", fileTamperDetectionParamValues.optBoolean("SCAN_SCHEDULE_RESTRICT_ACCESS"));
         scanSchedulerDetails.put("SHUTDOWN_ACTION", fileTamperDetectionParamValues.optBoolean("SHUTDOWN_ACTION"));
         scanSchedulerDetails.put("IS_MAIL_CONFIGURED", MailHandler.isMailConfigured());
         scanSchedulerDetails.put("NOTIFY_USER", FileTamperDetectionHandler.getNotifyUserDetails());
         JSONObject scheduleDetails = getSchedulerSettings(dateFormat);
         scanSchedulerDetails.put("CALENDAR_SETTINGS", scheduleDetails.get("CALENDAR_SETTINGS"));
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return scanSchedulerDetails;
   }

   private static void updateActionDetails(JSONObject params) {
      try {
         FileTamperDetectionHandler.setFileTamperDetectionParams("ENABLE_NOTIFICATION", String.valueOf(params.optBoolean("ENABLE_NOTIFY")));
         FileTamperDetectionHandler.setFileTamperDetectionParams("SCAN_SCHEDULE_RESTRICT_ACCESS", String.valueOf(params.optBoolean("DISABLE_ACCESS")));
         FileTamperDetectionHandler.setFileTamperDetectionParams("SHUTDOWN_ACTION", String.valueOf(params.optBoolean("SHUTDOWN_ACTION")));
         FileTamperDetectionHandler.setFileTamperDetectionParams("IS_SCAN_SCHEDULE_ENABLED", String.valueOf(params.optBoolean("IS_SCAN_SCHEDULE_ENABLED")));
         fileTamperDetectionParams = null;
         String notifyUserList = params.optString("NOTIFY_USERS", null);
         if (notifyUserList != null && !notifyUserList.isEmpty()) {
            FileTamperDetectionHandler.setNotifyUserDetails(notifyUserList);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   protected static JSONObject getTamperedStatus() {
      JSONObject threatStatus = new JSONObject();

      try {
         if (tamperedFiles.length() <= 0 && newFiles.length() <= 0) {
            threatStatus.put("THREAT_STATUS", false);
         } else {
            threatStatus.put("THREAT_STATUS", true);
            threatStatus.put("TAMPERED_FILE_COUNT", tamperedFiles.length());
            threatStatus.put("NEW_FILE_COUNT", newFiles.length());
            threatStatus.put("IS_ALERT_SHOWN", false);
            threatStatus.put("IS_ADMIN", UserHandler.isAdmin());
            threatStatus.put("IS_LICENSED_USER", LicenseHandler.isLicensePurchased());
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }

      return threatStatus;
   }

   private static JSONObject getSchedulerSettings(JSONObject dateFormat) {
      JSONObject scheduleDetails = new JSONObject();
      String configuredTimeZone = TimeUtil.getConfiguredTimeZone();

      try {
         JSONObject calendarSettings = getCalendarSettings();
         scheduleDetails.put("CALENDAR_SETTINGS", calendarSettings);
         Object scheduleTime = SchedulerUtil.getScheduleTime(SchedulerUtil.getScheduleID("FileTamperDetectionSchedule"));
         if (scheduleTime == null) {
            setScheduleTime(JSONUtil.getProperties(getCalendarSettings()));
            scheduleTime = SchedulerUtil.getScheduleTime(SchedulerUtil.getScheduleID("FileTamperDetectionSchedule"));
         }

         scheduleDetails.put("SCHEDULE_TIME", scheduleTime);
         convertToTimeZone(configuredTimeZone, scheduleDetails, dateFormat);
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return scheduleDetails;
   }

   private static JSONObject getCalendarSettings() {
      JSONObject calendarSettings = new JSONObject();

      try {
         initCalendarSettings(calendarSettings);
         JSONObject schedulerTable = getSchedulerTable();
         if (schedulerTable.optString("TABLE").equalsIgnoreCase("Calendar")) {
            calculateTime(schedulerTable);
            calendarSettings.put("HOURS", schedulerTable.getLong("HOURS"));
            calendarSettings.put("MINUTES", schedulerTable.getLong("MINUTES"));
            calendarSettings.put("REPEAT_FREQUENCY", schedulerTable.optString("REPEAT_FREQUENCY", null));
            calendarSettings.put("DAY_OF_WEEK", schedulerTable.getInt("DAY_OF_WEEK"));
            calendarSettings.put("DATE_OF_MONTH", schedulerTable.getInt("DATE_OF_MONTH"));
            if (schedulerTable.has("TZ")) {
               calendarSettings.put("TIME_ZONE", schedulerTable.optString("TZ", null));
            }
         }

         formatCalendarSettings(calendarSettings);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error in reading calendar setting from DB", (Throwable)var2);
      }

      return calendarSettings;
   }

   private static void setScheduleTime(Properties schedulerDetails) {
      try {
         Long scheduleID = SchedulerUtil.getScheduleID("FileTamperDetectionSchedule");
         SchedulerUtil.deleteScheduleRow(scheduleID);
         SchedulerUtil.createScheduleRow(scheduleID, "FileTamperDetectionSchedule", "Scheduler for File Tamper Detection Scan");
         SchedulerUtil.createCalenderRow(scheduleID, schedulerDetails);
         SchedulerUtil.createScheduledTaskRow("FileTamperDetectionSchedule", "FileTamperDetectionTask");
         Long instanceID = SchedulerUtil.getInstanceID("FileTamperDetectionSchedule");
         SchedulerUtil.createDefaultTaskInputRow(
            instanceID, "task.completion.handler", "com.manageengine.ads.fw.onpremise.filetamperdetection.FileTamperDetectionTaskCompletionHandler"
         );
         SchedulerUtil.updateScheduledTask(scheduleID);
      } catch (Exception var3) {
         logger.log(Level.INFO, var3.getMessage(), (Throwable)var3);
      }
   }

   private static void initCalendarSettings(JSONObject calendarSettings) throws Exception {
      calendarSettings.put("REPEAT_FREQUENCY", "Daily");
      calendarSettings.put("HOURS", -1);
      calendarSettings.put("MINUTES", -1);
      calendarSettings.put("DAY_OF_WEEK", -1);
      calendarSettings.put("DATE_OF_MONTH", -1);
      calendarSettings.put("TIME_ZONE", TimeZone.getDefault());
   }

   private static JSONObject getSchedulerTable() throws Exception {
      JSONObject calendarSettings = new JSONObject();
      Long scheduleID = SchedulerUtil.getScheduleID("FileTamperDetectionSchedule");
      DataObject schedulerDO = SchedulerUtil.getSchedulerSettings(scheduleID);
      if (!schedulerDO.isEmpty() && schedulerDO.containsTable("Calendar")) {
         calendarSettings = JSONUtil.getTableFirstRowAsJSON(schedulerDO, "Calendar");
         calendarSettings.put("TABLE", "Calendar");
      }

      return calendarSettings;
   }

   private static void formatCalendarSettings(JSONObject calendarSettings) throws Exception {
      long hours = calendarSettings.getLong("HOURS");
      long minutes = calendarSettings.getLong("MINUTES");
      int dateOfMonth = calendarSettings.getInt("DATE_OF_MONTH");
      String repeatFrequency = calendarSettings.optString("REPEAT_FREQUENCY", null);
      String formattedHours = String.format("%02d", hours);
      String formattedMinutes = String.format("%02d", minutes);
      String formattedDateOfMonth = String.format("%02d", dateOfMonth);
      String capitalizedRepeatFrequency = repeatFrequency.substring(0, 1).toUpperCase() + repeatFrequency.substring(1).toLowerCase();
      calendarSettings.put("HOURS", formattedHours);
      calendarSettings.put("MINUTES", formattedMinutes);
      calendarSettings.put("DATE_OF_MONTH", formattedDateOfMonth);
      calendarSettings.put("REPEAT_FREQUENCY", capitalizedRepeatFrequency);
   }

   private static void convertToTimeZone(String toTimeZoneID, JSONObject scheduleDetails, JSONObject dateFormat) {
      try {
         Calendar calendar = Calendar.getInstance();
         if (scheduleDetails.has("SCHEDULE_TIME")) {
            String scheduleTime = scheduleDetails.optString("SCHEDULE_TIME", null);
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            calendar.setTime(sdf.parse(scheduleTime));
            scheduleTime = TimeUtil.convertToTimeZone(toTimeZoneID, calendar.getTime(), dateFormat);
            scheduleDetails.put("SCHEDULE_TIME", scheduleTime);
            JSONObject calendarSettings = scheduleDetails.getJSONObject("CALENDAR_SETTINGS");
            if (!calendarSettings.optString("REPEAT_FREQUENCY").equalsIgnoreCase("Hourly")) {
               sdf = new SimpleDateFormat(dateFormat.optString("TIME_FORMAT"));

               try {
                  calendar.setTime(sdf.parse(scheduleTime));
                  calendarSettings.put("HOURS", String.format("%02d", calendar.get(11)));
                  calendarSettings.put("MINUTES", String.format("%02d", calendar.get(12)));
                  calendarSettings.put("DAY_OF_WEEK", String.valueOf(calendar.get(7)));
                  calendarSettings.put("DATE_OF_MONTH", String.format("%02d", calendar.get(5)));
                  calendarSettings.put("TIME_ZONE", toTimeZoneID);
               } catch (Exception var8) {
                  logger.log(Level.INFO, "Error in Parsing schedule time " + scheduleTime + "  : " + var8.getMessage());
               }
            }
         }
      } catch (ParseException | JSONException var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }
   }

   private static void calculateTime(JSONObject schedulerTable) throws Exception {
      long hours = 0L;
      long minutes = 0L;
      if (schedulerTable.optString("UNIT_OF_TIME").equalsIgnoreCase("Hours")) {
         hours = schedulerTable.getLong("TIME_OF_DAY");
         minutes = 0L;
      } else if (schedulerTable.optString("UNIT_OF_TIME").equalsIgnoreCase("Minutes")) {
         long timeOfDay = schedulerTable.getLong("TIME_OF_DAY");
         hours = timeOfDay / 60L;
         minutes = timeOfDay % 60L;
      }

      schedulerTable.put("HOURS", hours);
      schedulerTable.put("MINUTES", minutes);
   }

   public static boolean scheduleStatus() {
      boolean status = false;

      try {
         status = getFileTamperDetectionParamValue().optBoolean("IS_SCAN_SCHEDULE_ENABLED");
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }

      return status;
   }

   protected static void updateScanSchedulerSettings(JSONObject params) {
      try {
         JSONObject schedulerSettings = getFileTamperDetectionSchedulerDetails(params);
         schedulerSettings.put("TIME_ZONE", TimeUtil.getConfiguredTimeZone());
         Properties schedulerDetails = JSONUtil.getProperties(schedulerSettings);
         setScheduleTime(schedulerDetails);
         updateActionDetails(params);
         CommonUtil.enableDisableScheduler(SchedulerUtil.getScheduleID("FileTamperDetectionSchedule"), params.optBoolean("IS_SCAN_SCHEDULE_ENABLED"));
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   private static JSONObject getFileTamperDetectionSchedulerDetails(JSONObject params) {
      JSONObject schedulerDetails = new JSONObject();

      try {
         schedulerDetails.put("REPEAT_FREQUENCY", params.optString("REPEAT_FREQUENCY", null));
         schedulerDetails.put("HOURS", params.optString("HOURS", null));
         schedulerDetails.put("MINUTES", params.optString("MINUTES", null));
         schedulerDetails.put("DAY_OF_WEEK", params.optString("DAY_OF_WEEK", null));
         schedulerDetails.put("DATE_OF_MONTH", params.optString("DATE_OF_MONTH", null));
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return schedulerDetails;
   }
}
