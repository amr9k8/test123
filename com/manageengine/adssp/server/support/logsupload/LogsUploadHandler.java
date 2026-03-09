package com.manageengine.adssp.server.support.logsupload;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.support.ProductEnvDetails;
import com.manageengine.adssp.server.support.utils.LogsUploadUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.file.FileFilter;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.zoho.framework.utils.FileNameFilter;
import com.zoho.framework.utils.FileUtils;
import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.MessageFormat;
import java.text.ParseException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.apache.commons.io.FilenameUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogsUploadHandler extends LogsUploadUtil {
   static Logger logger = Logger.getLogger(LogsUploadHandler.class.getName());
   private static String supportMailAddress = "support@adselfserviceplus.com";
   public static BufferedWriter uploadLoggerWriter = null;
   static List<File> selectedFilesList;
   static Hashtable<ZipFile, JSONArray> selectedZipFileEntries;
   private static final int BUILD_NUMBER_HAS_WEEKLY_ACCESSLOG = 6305;
   public static int olderBUILD_NUMBER = 6304;
   private static File uLOGGER;
   private static JSONObject resultantJSON;
   private static boolean isGenerated;
   private static boolean uploaded;
   private static String productName;

   private static void init() {
      isGenerated = false;
      uploaded = false;
      System.setProperty("server.dir", SERVER_HOME);
      uLOGGER = new File(LOG_DIR + File.separator + "uploadLog_" + CommonUtil.getCurrentDateTime() + ".txt");
      resultantJSON = new JSONObject();
      selectedFilesList = new ArrayList<>();
      selectedZipFileEntries = new Hashtable<>();
   }

   public static JSONObject compressAndUploadLogs(JSONObject inputJsonObject, boolean isOnlineMode) {
      init();
      AdventNetResourceBundle rb = null;

      try {
         ResourceBundleMgr rmgr = ResourceBundleMgr.getInstance();
         if (DBUtil.isDBConnectionAlive()) {
            rb = rmgr.getBundle();
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception while init in LogsUploadHandler " + var11.getMessage(), (Throwable)var11);
      }

      String supportFile = null;

      try {
         if (!isOnlineMode) {
            changeGUIScannerStatus("compressing");
         }

         JSONObject jsonStatus = compress(inputJsonObject, isOnlineMode);
         if (!jsonStatus.has("eSTATUS")) {
            supportFile = jsonStatus.getString("fileName");
            if (supportFile != null) {
               isGenerated = true;
               if (!isOnlineMode) {
                  changeGUIScannerStatus("uploading");
               }

               if (BonitasUpload.checkUploadAccess()
                  && BonitasUpload.uploadFilesToBonitas(
                        inputJsonObject.getString("FROM_ADDRESS"),
                        LogsUploadUtil.dbSupportMail != null ? LogsUploadUtil.dbSupportMail : supportMailAddress,
                        ARCHIVE_DIR + File.separator + File.separator + supportFile,
                        inputJsonObject.getString("MAIL_CONTENT"),
                        inputJsonObject.optString("TICKET_ID", null),
                        true
                     )
                     != null) {
                  uploaded = true;
               }

               if (!isOnlineMode) {
                  changeGUIScannerStatus("completed");
               }
            }
         }

         resultantJSON = !isGenerated
            ? setJSONResult("eSTATUS", jsonStatus.has("eSTATUS") ? jsonStatus.getString("eSTATUS") : "adssp.support.zip_gen_failed", null, rb)
            : (
               !uploaded
                  ? setJSONResult("eSTATUS", "adssp.support.could_not_upload", supportFile, rb)
                  : setJSONResult("sSTATUS", "adssp.support.upload_log_success", supportFile, rb)
            );
      } catch (Exception var9) {
         resultantJSON.put("eSTATUS", var9.getMessage());
      } finally {
         removeUploadedFiles(uploaded, supportFile);
      }

      return resultantJSON;
   }

   private static JSONObject setJSONResult(String status, String message, String fileName, AdventNetResourceBundle resourceBundle) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put(status, resourceBundle != null ? MessageFormat.format(resourceBundle.getString(message), fileName) : message);
      if (resourceBundle == null && fileName != null) {
         jsonObject.put("fileName", fileName);
      }

      return jsonObject;
   }

   private static void removeUploadedFiles(boolean uploaded, String supportFile) {
      try {
         if (removeSupportFile && supportFile != null && uploaded) {
            FileUtils.deleteFile(ARCHIVE_DIR + File.separator + supportFile);
         }

         if (uLOGGER != null && uLOGGER.exists()) {
            FileUtils.deleteFile(uLOGGER);
         }

         if (ProductEnvDetails.propFile != null && ProductEnvDetails.propFile.exists()) {
            String renamedPropertyFileName = "ProductEnvDetails.properties";
            File renameFile = new File(LOG_DIR + File.separator + renamedPropertyFileName);
            FileUtils.deleteFile(renameFile);
            File tempDir = new File(TEMP_PATH);
            if (!tempDir.exists()) {
               tempDir.mkdir();
            }

            File tempFile = new File(TEMP_PATH + File.separator + renamedPropertyFileName);
            FileUtils.deleteFile(tempFile);
            if (ProductEnvDetails.propFile.renameTo(renameFile)) {
               try {
                  Files.move(Paths.get(renameFile.toURI()), Paths.get(tempFile.toURI()));
               } catch (Exception var7) {
                  logger.log(Level.SEVERE, "Exception while removeUploadedFiles in LogsUploadHandler " + var7.getMessage(), (Throwable)var7);
               }
            } else {
               FileUtils.deleteFile(ProductEnvDetails.propFile);
            }
         }

         File[] uploadedFiles = new File(ARCHIVE_DIR).listFiles(new FileNameFilter(productName, ".zip"));
         if (uploadedFiles != null) {
            for (int i = 0; i < uploadedFiles.length - 10; i++) {
               if (uploadedFiles[i] != null && uploadedFiles[i].exists()) {
                  FileUtils.deleteFile(uploadedFiles[i]);
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception while removing upload related files " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static JSONObject compress(JSONObject inputJsonObject, boolean isOnlineMode) throws IOException {
      JSONObject jsonObject = new JSONObject();

      JSONObject var16;
      try {
         uploadLoggerWriter = Files.newBufferedWriter(uLOGGER.toPath(), StandardCharsets.UTF_8);
         writeToLogger((isOnlineMode ? "Online" : "Offline") + " mode of uploading started...");
         productName = (isOnlineMode
               ? com.manageengine.ads.fw.util.CommonUtil.getProductName(com.manageengine.ads.fw.util.CommonUtil.getProductId())
               : com.manageengine.ads.fw.util.CommonUtil.getProductName())
            .replaceAll(" ", "");
         String fileName = productName + "_Logs_" + CommonUtil.getCurrentDateTime() + ".zip";
         File archiveDir = new File(ARCHIVE_DIR);
         if (!archiveDir.exists()) {
            archiveDir.mkdir();
         }

         try {
            PersistenceInitializer.loadPersistenceConfigurations();
         } catch (Exception var13) {
            logger.log(Level.SEVERE, "Exception while loading persistenceProperties " + var13.getMessage());
         }

         writeToLogger("ready to compress the required files");

         for (Object loggerName : getSelectedLoggers(inputJsonObject.getJSONArray("SELECTED_LOGGERS"))) {
            if ("Application Logs".equals(String.valueOf(loggerName))) {
               addDateFilterLoggers(inputJsonObject.getLong("START_TIME"), inputJsonObject.getLong("END_TIME"));
            } else if ("DB and Service Logs".equals(String.valueOf(loggerName)) && DBUtil.isBundledPostgresDB()) {
               File[] files = new File(DB_PATH).listFiles();
               selectedFilesList.addAll(Arrays.asList(Objects.requireNonNull(files)));
               doDBCrashLogCompression();
               doCompressServiceLogs();
            } else if ("AccessLog".equals(String.valueOf(loggerName))) {
               doAccessLogCompression(inputJsonObject.getLong("START_TIME"), inputJsonObject.getLong("END_TIME"));
            } else if ("Upgrade Logs".equals(String.valueOf(loggerName))) {
               File[] files = new File(LOG_DIR).listFiles(new FileFilter.DateFileFilter("updatemanager", null));
               selectedFilesList.addAll(Arrays.asList(Objects.requireNonNull(files)));
            } else if ("Others".equals(String.valueOf(loggerName))) {
               addOtherLoggers();
            }
         }

         if (!selectedFilesList.isEmpty() || !selectedZipFileEntries.isEmpty()) {
            File customerConfigFile = new File(CUSTOMER_CONFIG_FILE);
            if (customerConfigFile.exists() && customerConfigFile.length() > 0L) {
               selectedFilesList.add(customerConfigFile);
            }

            if (ProductEnvDetails.productEnvInfo(inputJsonObject, isOnlineMode) != null && ProductEnvDetails.propFile.exists()) {
               selectedFilesList.add(ProductEnvDetails.propFile);
            }

            copySelectedFilesToZip(fileName, jsonObject);
            return jsonObject;
         }

         jsonObject.put("eSTATUS", "adssp.support.no_log_found");
         var16 = jsonObject;
      } catch (Exception var14) {
         jsonObject.put("eSTATUS", "adssp.support.zip_gen_failed");
         logger.log(Level.SEVERE, "Exception in compress() " + var14.getMessage(), (Throwable)var14);
         return jsonObject;
      } finally {
         closeWriter();
      }

      return var16;
   }

   private static void addOtherLoggers() {
      File[] files = new File(LOG_DIR).listFiles();
      List<String> logsToBeIgnored = CommonUtil.getLoggingProperties(".prefix");
      logsToBeIgnored.addAll(dbAndServiceLogs);
      logsToBeIgnored.add("access_log_");
      logsToBeIgnored.add("updatemanager");
      if (files != null && files.length > 0) {
         for (File loggerName : files) {
            if (loggerName.length() > 0L) {
               String fileName = loggerName.getName().toLowerCase();
               if (logsToBeIgnored.stream().noneMatch(fileName::startsWith) && SELECTED_EXTENSIONS.contains(FilenameUtils.getExtension(fileName))) {
                  selectedFilesList.add(loggerName);
               }
            }
         }
      }
   }

   private static void doCompressServiceLogs() {
      for (String loggerName : dbAndServiceLogs) {
         File[] files = new File(LOG_DIR).listFiles(new FileFilter.DateFileFilter(String.valueOf(loggerName), null));
         if (files != null && files.length > 0) {
            selectedFilesList.addAll(Arrays.asList(files));
         }
      }
   }

   private static void addDateFilterLoggers(long startTime, long endTime) throws IOException {
      boolean scanningArchiveLogs = isArchiveScanRequired(startTime);

      for (String loggerName : applicationLoggers) {
         File[] files = new File(LOG_DIR).listFiles(new FileFilter.DateFileFilter(String.valueOf(loggerName), SELECTED_EXTENSIONS, startTime, endTime, false));
         if (files != null && files.length > 0) {
            selectedFilesList.addAll(Arrays.asList(files));
         }

         if (scanningArchiveLogs) {
            File[] archiveFile = new File(ARCHIVE_DIR).listFiles(new FileFilter.DateFileFilter(String.valueOf(loggerName), ".zip"));
            if (archiveFile != null && archiveFile.length > 0) {
               for (File file : archiveFile) {
                  ZipFile zipFile = new ZipFile(file);
                  JSONArray zipEntries = new FileFilter.ZipFileDateFilter(zipFile, SELECTED_EXTENSIONS, startTime, endTime, false).getEntries();
                  if (!zipEntries.isEmpty()) {
                     selectedZipFileEntries.put(zipFile, zipEntries);
                  }
               }
            }
         }
      }
   }

   private static void copySelectedFilesToZip(String productFileName, JSONObject jsonObject) {
      ZipOutputStream zipOutputStream = null;

      try {
         zipOutputStream = new ZipOutputStream(Files.newOutputStream(Paths.get(ARCHIVE_DIR + File.separator + File.separator + productFileName)));
         if (!selectedZipFileEntries.isEmpty() && zipOutputStream != null) {
            for (ZipFile zipFile : selectedZipFileEntries.keySet()) {
               JSONArray jsonArray = selectedZipFileEntries.get(zipFile);

               for (int index = 0; index < jsonArray.length(); index++) {
                  ZipEntry zipEntry = (ZipEntry)jsonArray.get(index);
                  if (zipEntry.getSize() > 0L && zipFile.getName().contains("access_log_")) {
                     String replaceName = zipEntry.getName().replace("logs", new File(zipFile.getName()).getName().split("\\.")[0]);
                     FileUtil.copyFileToZip(zipOutputStream, new BufferedInputStream(zipFile.getInputStream(zipEntry)), replaceName);
                     writeToLogger("compressing... " + replaceName);
                  }

                  if (zipEntry.getSize() > 0L) {
                     FileUtil.copyFileToZip(zipOutputStream, new BufferedInputStream(zipFile.getInputStream(zipEntry)), zipEntry.getName());
                     writeToLogger("compressing... " + zipEntry.getName());
                  }
               }
            }
         }

         if (!selectedFilesList.isEmpty() && zipOutputStream != null) {
            for (File selectedFile : selectedFilesList) {
               if (selectedFile.isFile() && selectedFile.length() > 0L) {
                  FileUtil.copyFileToZip(zipOutputStream, new BufferedInputStream(Files.newInputStream(selectedFile.toPath())), selectedFile.getName());
                  writeToLogger("compressing... " + selectedFile.getName());
               }
            }
         }

         closeWriter();
         FileUtil.copyFileToZip(zipOutputStream, new BufferedInputStream(Files.newInputStream(uLOGGER.toPath())), uLOGGER.getName());
      } catch (IOException var17) {
         logger.log(Level.SEVERE, "Exception while generating LogsCompression " + var17.getMessage(), (Throwable)var17);
      } finally {
         try {
            if (zipOutputStream != null) {
               zipOutputStream.closeEntry();
            }
         } catch (IOException var16) {
            logger.log(Level.SEVERE, "Exception while closeEntry of ZipOutputStream in LogsUploadHandler " + var16.getMessage(), (Throwable)var16);
         }

         CommonUtil.closeResources(zipOutputStream);
      }

      jsonObject.put("fileName", productFileName);
   }

   private static void doDBCrashLogCompression() {
      File binFolder = new File(BIN_DIR);
      if (binFolder.exists()) {
         String[] filesList = binFolder.list();
         if (filesList != null) {
            for (String file : filesList) {
               if (file.endsWith(".log") && file.startsWith("hs_err")) {
                  selectedFilesList.add(new File(BIN_DIR + File.separator + file));
               }
            }
         }
      }
   }

   private static void doAccessLogCompression(long startDate, long endDate) {
      try {
         int bZipFileEntrySize = selectedZipFileEntries.size();
         int bFilesListSize = selectedFilesList.size();

         for (Object logIndex : getSelectedAccessLogsList(cBUILD_NUMBER, startDate, endDate)) {
            File accessLogFile = new File(LOG_DIR + File.separator + "access_log_" + logIndex + ".txt");
            if (accessLogFile.exists()) {
               selectedFilesList.add(accessLogFile);
            } else {
               File archiveAccessLog = new File(ARCHIVE_DIR + File.separator + File.separator + "access_log_" + logIndex + ".zip");
               if (archiveAccessLog.exists()) {
                  addToZip(archiveAccessLog);
               }

               File upgradeArchivedFile = new File(ARCHIVE_DIR + File.separator + File.separator + "access_log_" + ((Integer)logIndex - 1) + "_upgrade.zip");
               if (upgradeArchivedFile.exists()) {
                  addToZip(upgradeArchivedFile);
               }
            }
         }

         if (bFilesListSize == selectedFilesList.size()) {
            for (Object logIndexx : getSelectedAccessLogsList(olderBUILD_NUMBER, startDate, endDate)) {
               File accessLogFile = new File(LOG_DIR + File.separator + "access_log_" + logIndexx + ".txt");
               if (accessLogFile.exists()) {
                  selectedFilesList.add(accessLogFile);
               }
            }
         }

         if (bZipFileEntrySize == selectedZipFileEntries.size()) {
            File[] archiveFile = new File(ARCHIVE_DIR).listFiles(new FileFilter.DateFileFilter("access_log_", ".zip"));
            if (archiveFile != null) {
               for (File file : archiveFile) {
                  if (isArchiveFileFiltered(file.getName(), startDate, endDate)) {
                     addToZip(file);
                  }
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception while compressing accessLog " + var12.getMessage(), (Throwable)var12);
      }
   }

   public static void writeToLogger(String lines) {
      try {
         uploadLoggerWriter.write(lines + "\n");
      } catch (Exception var2) {
      }
   }

   private static void closeWriter() {
      try {
         if (uploadLoggerWriter != null) {
            uploadLoggerWriter.close();
         }
      } catch (IOException var1) {
         logger.log(Level.SEVERE, "Exception while closing UploadLoggerStream " + var1.getMessage(), (Throwable)var1);
      }
   }

   private static boolean isArchiveFileFiltered(String fileName, long startDate, long endDate) throws ParseException {
      long currFileLong = TimeZoneUtil.getTime(getDateFromLoggerFileName(fileName));
      LocalDate localDate = TimeZoneUtil.convertDateToLocalDate(currFileLong).minusMonths(2L);
      long archivedDate = TimeZoneUtil.commonDateFormat.parse(localDate.toString()).getTime();
      return startDate <= archivedDate && endDate >= archivedDate;
   }

   private static void addToZip(File archiveAccessLog) throws IOException {
      ZipFile zipFile = new ZipFile(archiveAccessLog);
      Enumeration<? extends ZipEntry> enumeration = zipFile.entries();
      JSONArray zipEntryArray = new JSONArray();

      while (enumeration.hasMoreElements()) {
         zipEntryArray.put(enumeration.nextElement());
      }

      selectedZipFileEntries.put(zipFile, zipEntryArray);
   }

   private static JSONArray getSelectedAccessLogsList(int buildNumber, long startDate, long endDate) {
      LocalDate startLocalDate = TimeZoneUtil.convertDateToLocalDate(startDate);
      LocalDate endLocalDate = TimeZoneUtil.convertDateToLocalDate(endDate);
      return buildNumber >= 6305
         ? TimeZoneUtil.getWeeksBetweenTwoDates(startLocalDate, endLocalDate)
         : TimeZoneUtil.getMonthsBetweenTwoDates(startLocalDate, endLocalDate);
   }

   private static boolean isArchiveScanRequired(long startDate) {
      try {
         if (startDate != 0L) {
            String str = "serverOut_" + TimeZoneUtil.getDate(startDate) + ".txt";
            File file = new File(LOG_DIR + File.separator + str);
            return !file.exists();
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isArchiveScanRequired() " + var4.getMessage(), (Throwable)var4);
      }

      return false;
   }

   public static boolean addAudit(JSONObject auditJsonObject) throws Exception {
      HashMap<String, Object> consentAuditProps = new HashMap<>();
      if (auditJsonObject.has("ADMP_SESSION_LOGIN_ID")) {
         Properties domainDetails = ADAuthHandler.getLoginUserDetails(auditJsonObject.getLong("ADMP_SESSION_LOGIN_ID"));
         consentAuditProps.put("TECHNICIAN_NAME", domainDetails.getProperty("LOGIN_DOMAIN_NAME") + "\\" + domainDetails.getProperty("LOGIN_NAME"));
      } else {
         try {
            consentAuditProps.put("TECHNICIAN_NAME", System.getenv().get("USERDOMAIN") + "\\" + System.getenv().get("USERNAME"));
         } catch (Exception var7) {
            consentAuditProps.put("TECHNICIAN_NAME", System.getProperty("user.name"));
         }
      }

      consentAuditProps.put("TIME", System.currentTimeMillis());
      consentAuditProps.put("IS_CONSENT_ACCEPTED", auditJsonObject.getBoolean("USER_CONSENT"));
      consentAuditProps.put("IS_ONLINE_MODE", auditJsonObject.getBoolean("IS_ONLINE_MODE"));
      JSONArray loggers = LogsUploadUtil.getSelectedLoggers(auditJsonObject.getJSONArray("SELECTED_LOGGERS"));
      consentAuditProps.put("SELECTED_LOGGERS_LIST", loggers.toList());
      DataObject dataObject = DBUtil.getPersistence().constructDataObject();
      Row row = new Row("SSPLogsUploadAudit");

      for (String key : consentAuditProps.keySet()) {
         row.set(key, consentAuditProps.get(key));
      }

      dataObject.addRow(row);
      DBUtil.getPersistence().update(dataObject);
      return true;
   }
}
