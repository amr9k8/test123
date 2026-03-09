package com.manageengine.ads.fw.diskspace;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.authentication.twofactor.impl.ADSMailAuthenticator;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.notifications.impl.FreeSpaceNotifier;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdateFileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.lang.reflect.Method;
import java.sql.Date;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.GregorianCalendar;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.comparator.LastModifiedFileComparator;
import org.apache.commons.io.filefilter.AndFileFilter;
import org.apache.commons.io.filefilter.DirectoryFileFilter;
import org.apache.commons.io.filefilter.SuffixFileFilter;
import org.apache.commons.io.filefilter.WildcardFileFilter;
import org.json.JSONArray;
import org.json.JSONObject;

public class DiskSpaceHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   public static final String INSTALL_LOCATION = System.getProperty("server.home");
   public static final String ADS_DISK_SPACE_DAILY_USAGE = "ADSDiskSpaceDailyUsage";
   public static final String MONITOR_DATE = "MONITOR_DATE";
   public static final String DB_SIZE = "DB_SIZE";
   public static final String ES_SIZE = "ES_SIZE";
   public static final String CLUSTER_NODE_ID = "CLUSTER_NODE_ID";
   public static final String ROOT_FOLDER_SIZE = "ROOT_FOLDER_SIZE";
   public static final String ADS_DISK_SPACE_ALERT_SETTINGS = "ADSDiskSpaceAlertSettings";
   public static final String FREE_SPACE_LIMIT = "FREE_SPACE_LIMIT";
   public static final String IS_ALERT_ENABLED = "IS_ALERT_ENABLED";
   public static final String IS_EMAIL_ALERT_ENABLED = "IS_EMAIL_ALERT_ENABLED";
   public static final String EMAIL_IDS = "EMAIL_IDS";
   public static final String MAIL_SUBJECT = "MAIL_SUBJECT";
   public static final String MAIL_CONTENT = "MAIL_CONTENT";
   public static final String MAIL_PRIORITY = "MAIL_PRIORITY";
   private static String fs = File.separator;
   static final String SERVER_HOME = System.getProperty("server.home");
   public static final String PATCH_DIR = SERVER_HOME + fs + "patch";
   static final String LOGS_DIR = SERVER_HOME + fs + "logs";
   static final String ARCHIVE_DIR = SERVER_HOME + fs + "archive";
   static final String DB_BACKUP_DIR = PATCH_DIR + fs + "BackupDB";
   static final String RU_DIR = PATCH_DIR + fs + "Roboupdate";
   static final String PRODUCT_NAME = CommonUtil.getProductName();

   public static JSONObject getDBDetails() {
      return getDBDetails(null);
   }

   public static JSONObject getDBDetails(JSONObject macroVsTables) {
      JSONObject dbDetails = new JSONObject();

      try {
         JSONObject dbParams = DBUtil.getDBAttributes();
         Long dbSize = dbParams.getLong("DB_SIZE");
         dbDetails.put("DB_SIZE", dbSize);
         dbDetails.put("DB_NAME", dbParams.optString("DB_NAME", null));
         Long othersSize = dbSize;
         if (macroVsTables != null && macroVsTables.length() > 0) {
            JSONArray macros = macroVsTables.names();

            for (int i = 0; i < macros.length(); i++) {
               String macro = macros.optString(i, null);
               JSONArray tables = macroVsTables.getJSONArray(macro);
               Long contentSize = 0L;

               for (int j = 0; j < tables.length(); j++) {
                  contentSize = contentSize + DBUtil.getTableSize(tables.optString(j, null));
               }

               dbDetails.put(macro, contentSize);
               othersSize = othersSize - contentSize;
            }

            dbDetails.put("OTHERS_SIZE", othersSize);
         }
      } catch (Exception var11) {
         out.log(Level.INFO, " ", (Throwable)var11);
      }

      return dbDetails;
   }

   public static JSONObject getESMacroDetails(JSONObject macroVsIndices) {
      JSONObject esDetails = new JSONObject();

      try {
         Long esSize = getESDetails(null).optLong("ALL_INDICES_SIZE");
         esDetails.put("ES_SIZE", esSize);
         if (macroVsIndices != null && macroVsIndices.length() > 0) {
            JSONArray macros = macroVsIndices.names();

            for (int i = 0; i < macros.length(); i++) {
               String macro = macros.getString(i);
               JSONArray indices = macroVsIndices.getJSONArray(macro);
               JSONObject indicesStats = new JSONObject();

               try {
                  Method method = Class.forName("com.manageengine.ads.fw.onpremise.elasticsearch.ESHandler")
                     .getDeclaredMethod("getIndicesStats", String[].class);
                  indicesStats = (JSONObject)method.invoke(null, JSONUtil.getStringArray(indices));
               } catch (Exception var9) {
                  out.log(Level.INFO, "Error while fetching getIndicesStats::getESMacroDetails", (Throwable)var9);
               }

               esDetails.put(macro, indicesStats.has("SIZE_IN_BYTES") ? indicesStats.get("SIZE_IN_BYTES") : "ads.rteditor.no_data_avail");
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, " ", (Throwable)var10);
      }

      return esDetails;
   }

   public static JSONObject getRootDirectoryDetails() {
      return getRootDirectoryDetails(null);
   }

   public static JSONObject getRootDirectoryDetails(JSONObject macroVsFolders) {
      JSONObject folderDetails = new JSONObject();

      try {
         String rootFolderPath = new File(INSTALL_LOCATION).getCanonicalPath();
         Long rootFolderSize = FileUtil.getFolderSize(rootFolderPath);
         folderDetails.put("ROOT_FOLDER_SIZE", rootFolderSize);
         folderDetails.put("ROOT_FOLDER_PATH", rootFolderPath);
         long othersSize = rootFolderSize;
         if (macroVsFolders != null && macroVsFolders.length() > 0) {
            JSONArray macros = macroVsFolders.names();

            for (int i = 0; i < macros.length(); i++) {
               String macro = macros.optString(i, null);
               JSONArray folders = macroVsFolders.getJSONArray(macro);
               Long contentSize = 0L;

               for (int j = 0; j < folders.length(); j++) {
                  Long folderSize = FileUtil.getFolderSize(folders.optString(j, null));
                  contentSize = contentSize + (folderSize != null ? folderSize : 0L);
               }

               folderDetails.put(macro, contentSize);
               othersSize -= contentSize;
            }

            folderDetails.put("OTHERS_SIZE", othersSize);
         }
      } catch (Exception var13) {
         out.log(Level.INFO, " ", (Throwable)var13);
      }

      return folderDetails;
   }

   public static JSONObject getDriveSpaceDetails() {
      File file = new File(INSTALL_LOCATION);
      JSONObject driveDetails = new JSONObject();

      try {
         driveDetails.put("TOTAL_SPACE", file.getTotalSpace());
         driveDetails.put("FREE_SPACE", file.getFreeSpace());
         driveDetails.put("USABLE_SPACE", file.getUsableSpace());
         driveDetails.put("USED_SPACE", file.getTotalSpace() - file.getFreeSpace());
         driveDetails.put("DRIVE", file.getCanonicalPath().substring(0, 1));
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return driveDetails;
   }

   public static JSONObject getDiskSpaceAlertConfig() throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      return getDiskSpaceAlertConfig(rb);
   }

   public static JSONObject getDiskSpaceAlertConfig(ADSResourceBundle rb) throws Exception {
      DataObject dtObj = CommonUtil.getPersistence().get("ADSDiskSpaceAlertSettings", (Criteria)null);
      Row row = dtObj.getFirstRow("ADSDiskSpaceAlertSettings");
      JSONObject alertSettings = new JSONObject();
      alertSettings.put("IS_ALERT_ENABLED", row.get("IS_ALERT_ENABLED"));
      alertSettings.put("FREE_SPACE_LIMIT", row.get("FREE_SPACE_LIMIT"));
      alertSettings.put("IS_EMAIL_ALERT_ENABLED", row.get("IS_EMAIL_ALERT_ENABLED"));
      String subj = (String)row.get("MAIL_SUBJECT");
      String msg = (String)row.get("MAIL_CONTENT");
      if (subj == null || "".equals(subj)) {
         subj = rb.getString("ads.diskspace.message_settings.default_subject");
      }

      if (msg == null || "".equals(msg)) {
         msg = rb.getString("ads.diskspace.message_settings.default_message");
      }

      alertSettings.put("EMAIL_IDS", row.get("EMAIL_IDS"));
      alertSettings.put("MAIL_SUBJECT", subj);
      alertSettings.put("MAIL_CONTENT", msg);
      alertSettings.put("MAIL_PRIORITY", row.get("MAIL_PRIORITY"));
      return alertSettings;
   }

   public static void configureFreeSpaceAlert(JSONObject alertSettings) throws Exception {
      DataObject dtObj = CommonUtil.getPersistence().get("ADSDiskSpaceAlertSettings", (Criteria)null);
      Row row = dtObj.getRow("ADSDiskSpaceAlertSettings");
      row.set("FREE_SPACE_LIMIT", alertSettings.getLong("FREE_SPACE_LIMIT"));
      row.set("IS_ALERT_ENABLED", alertSettings.getBoolean("IS_ALERT_ENABLED"));
      row.set("IS_EMAIL_ALERT_ENABLED", alertSettings.getBoolean("IS_EMAIL_ALERT_ENABLED"));
      row.set("EMAIL_IDS", alertSettings.optString("EMAIL_IDS", null));
      row.set("MAIL_SUBJECT", alertSettings.optString("MAIL_SUBJECT", null));
      row.set("MAIL_CONTENT", alertSettings.optString("MAIL_CONTENT", null));
      row.set("MAIL_PRIORITY", alertSettings.getLong("MAIL_PRIORITY"));
      dtObj.updateRow(row);
      CommonUtil.getPersistence().update(dtObj);
   }

   public static JSONArray getMemoryUsageReport(long fromTime, long toTime, boolean isMonthlyReport) {
      return getMemoryUsageReport(fromTime, toTime, isMonthlyReport, null);
   }

   public static JSONArray getMemoryUsageReport(long fromTime, long toTime, boolean isMonthlyReport, Long nodeID) {
      JSONArray usageReport = new JSONArray();

      try {
         Date startDate = new Date(fromTime);
         Date endDate = new Date(toTime);
         Criteria crit = new Criteria(new Column("ADSDiskSpaceDailyUsage", "MONITOR_DATE"), new Date[]{startDate, endDate}, 14);
         crit.and(new Criteria(Column.getColumn("ADSDiskSpaceDailyUsage", "CLUSTER_NODE_ID"), nodeID, 0));
         DataObject dtObj = CommonUtil.getPersistence().get("ADSDiskSpaceDailyUsage", crit);
         if (isMonthlyReport) {
            dtObj = getMonthlyReport(fromTime, toTime, dtObj, nodeID);
         }

         Iterator itr = dtObj.getRows("ADSDiskSpaceDailyUsage");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            JSONObject rowData = new JSONObject();
            rowData.put("MONITOR_DATE", ((Date)row.get("MONITOR_DATE")).getTime());
            rowData.put("DB_SIZE", row.get("DB_SIZE"));
            rowData.put("ROOT_FOLDER_SIZE", row.get("ROOT_FOLDER_SIZE"));
            rowData.put("ES_SIZE", row.get("ES_SIZE"));
            usageReport.put(rowData);
         }
      } catch (Exception var14) {
         out.log(Level.INFO, " ", (Throwable)var14);
      }

      return usageReport;
   }

   public static DataObject getMonthlyReport(long fromTime, long toTime, DataObject dtObj) {
      return getMonthlyReport(fromTime, toTime, dtObj, null);
   }

   public static DataObject getMonthlyReport(long fromTime, long toTime, DataObject dtObj, Long nodeID) {
      DataObject monthlyReport = new WritableDataObject();

      try {
         dtObj.sortRows("ADSDiskSpaceDailyUsage", new SortColumn[]{new SortColumn(new Column("ADSDiskSpaceDailyUsage", "MONITOR_DATE"), false)});
         GregorianCalendar instance = (GregorianCalendar)GregorianCalendar.getInstance();
         instance.setTimeInMillis(toTime);
         GregorianCalendar date = (GregorianCalendar)GregorianCalendar.getInstance();
         date.setTimeInMillis(fromTime);
         date.set(11, 0);
         date.set(12, 0);
         date.set(13, 0);
         date.set(14, 0);
         date.set(5, 1);
         int field = 2;

         do {
            date.add(field, 1);
            Criteria crit = new Criteria(new Column("ADSDiskSpaceDailyUsage", "MONITOR_DATE"), new Date(date.getTimeInMillis()), 7);
            Row row = dtObj.getRow("ADSDiskSpaceDailyUsage", crit);
            crit.and(new Criteria(Column.getColumn("ADSDiskSpaceDailyUsage", "CLUSTER_NODE_ID"), nodeID, 0));
            if (row != null) {
               monthlyReport.addRow(row);
            }
         } while (date.before(instance));
      } catch (Exception var12) {
         out.log(Level.INFO, " ", (Throwable)var12);
      }

      return monthlyReport;
   }

   public static void executeDiskSpaceTask() {
      executeDiskSpaceTask(null, null);
   }

   public static void executeDiskSpaceTask(JSONObject dbMacro, JSONObject folderMacro) {
      executeDiskSpaceTask(dbMacro, folderMacro, null);
   }

   public static void executeDiskSpaceTask(JSONObject dbMacro, JSONObject folderMacro, JSONObject esMacro) {
      Long installationDirectorySize = 0L;
      Long dbSize = 0L;
      Long esSize = null;
      File rootFolder = new File(INSTALL_LOCATION);

      try {
         boolean isEsEnabled = FeatureUtil.getFeatureDetails("ELASTICSEARCH").optBoolean("IS_ENABLED");
         String rootFolderPath = rootFolder.getCanonicalPath();
         installationDirectorySize = FileUtil.getFolderSize(rootFolderPath);
         dbSize = DBUtil.getDBAttributes().getLong("DB_SIZE");
         GregorianCalendar cal = (GregorianCalendar)GregorianCalendar.getInstance();
         Long time = cal.getTimeInMillis();
         if (isEsEnabled) {
            JSONObject esDetails = getESDetails(null);
            if (esDetails.has("ALL_INDICES_SIZE")) {
               esSize = esDetails.getLong("ALL_INDICES_SIZE");
            }
         }

         addDiskUsageReportData(time, installationDirectorySize, dbSize, esSize);
         JSONObject alertSettings = getDiskSpaceAlertConfig();
         if (alertSettings.getBoolean("IS_ALERT_ENABLED") && alertSettings.getBoolean("IS_EMAIL_ALERT_ENABLED")) {
            Long driveFreeSpace = rootFolder.getFreeSpace();
            Long freeSpaceLimit = alertSettings.getLong("FREE_SPACE_LIMIT");
            if (driveFreeSpace <= freeSpaceLimit) {
               JSONObject taskData = new JSONObject();
               taskData.put("DRIVE_FREE_SPACE", driveFreeSpace);
               taskData.put("FREE_SPACE_LIMIT", freeSpaceLimit);
               taskData.put("ROOT_FOLDER_SIZE", installationDirectorySize);
               taskData.put("DB_SIZE", dbSize);
               taskData.put("ES_SIZE", esSize);
               taskData.put("DB_MACRO", dbMacro);
               taskData.put("FOLDER_MACRO", folderMacro);
               taskData.put("ALERT_SETTINGS", alertSettings);
               taskData.put("ES_MACRO", esMacro);
               sendEmailAlert(taskData);
            }
         }
      } catch (Exception var15) {
         out.log(Level.INFO, " ", (Throwable)var15);
      }
   }

   public static void addDiskUsageReportData(long dateTime, long rootDirSize, long dbSize, Long esSize) {
      addDiskUsageReportData(dateTime, rootDirSize, dbSize, esSize, null);
   }

   public static void addDiskUsageReportData(long dateTime, long rootDirSize, long dbSize, Long esSize, Long nodeID) {
      try {
         Date date = new Date(dateTime);
         Criteria crit = new Criteria(new Column("ADSDiskSpaceDailyUsage", "MONITOR_DATE"), date, 0);
         DataObject dtObj = CommonUtil.getPersistence().get("ADSDiskSpaceDailyUsage", crit);
         Row row = dtObj.getRow("ADSDiskSpaceDailyUsage");
         if (row == null) {
            row = new Row("ADSDiskSpaceDailyUsage");
            row.set("MONITOR_DATE", date);
            row.set("ROOT_FOLDER_SIZE", rootDirSize);
            row.set("DB_SIZE", dbSize);
            row.set("ES_SIZE", esSize);
            row.set("CLUSTER_NODE_ID", nodeID);
            dtObj.addRow(row);
            CommonUtil.getPersistence().add(dtObj);
         } else {
            row.set("ROOT_FOLDER_SIZE", rootDirSize);
            row.set("DB_SIZE", dbSize);
            row.set("ES_SIZE", esSize);
            row.set("CLUSTER_NODE_ID", nodeID);
            dtObj.updateRow(row);
            CommonUtil.getPersistence().update(dtObj);
         }
      } catch (Exception var12) {
         out.log(Level.INFO, " ", (Throwable)var12);
      }
   }

   public static void sendEmailAlert(JSONObject taskData) {
      try {
         JSONObject alertSettings = taskData.getJSONObject("ALERT_SETTINGS");
         JSONObject mailprops = new JSONObject();
         String recipientAddress = alertSettings.optString("EMAIL_IDS", null);
         String mailSubject = handleMacros(taskData, alertSettings.optString("MAIL_SUBJECT", null));
         String mailBody = handleMacros(taskData, alertSettings.optString("MAIL_CONTENT", null));
         long mailPriority = alertSettings.getLong("MAIL_PRIORITY");
         mailprops.put("TO_ADDRESSES", recipientAddress);
         mailprops.put("SUBJECT", mailSubject);
         mailprops.put("MESSAGE", mailBody);
         mailprops.put("PRIORITY", ADSMailAuthenticator.getMailPriority(mailPriority));
         mailprops.put("ENABLE_HTML_FORMAT", true);
         MailAction.sendMail(mailprops);
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }
   }

   public static String handleMacros(JSONObject taskData, String mailBody) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject macroVsValue = new JSONObject();
         if (mailBody.contains("%currentlyAvailableFreespace%")) {
            macroVsValue.put("%currentlyAvailableFreespace%", taskData.getLong("DRIVE_FREE_SPACE"));
         }

         if (mailBody.contains("%configuredFreespaceLimit%")) {
            macroVsValue.put("%configuredFreespaceLimit%", taskData.getLong("FREE_SPACE_LIMIT"));
         }

         if (mailBody.contains("%dbSize%")) {
            macroVsValue.put("%dbSize%", taskData.getLong("DB_SIZE"));
         }

         if (mailBody.contains("%esSize%")) {
            macroVsValue.put("%esSize%", taskData.getLong("ES_SIZE"));
         }

         if (mailBody.contains("%rootFolderSize%")) {
            macroVsValue.put("%rootFolderSize%", taskData.getLong("ROOT_FOLDER_SIZE"));
         }

         mailBody = replaceMacros(mailBody, macroVsValue, rb);
         mailBody = replaceMacros(mailBody, getDBDetails(taskData.getJSONObject("DB_MACRO")), rb);
         mailBody = replaceMacros(mailBody, getRootDirectoryDetails(taskData.getJSONObject("FOLDER_MACRO")), rb);
         if (taskData.has("ES_MACRO")) {
            mailBody = replaceMacros(mailBody, getESMacroDetails(taskData.getJSONObject("ES_MACRO")), rb);
         }
      } catch (Exception var4) {
         out.log(Level.INFO, " ", (Throwable)var4);
      }

      return mailBody;
   }

   public static String replaceMacros(String mailBody, JSONObject macroVsValue, ADSResourceBundle rb) {
      try {
         JSONArray macros = macroVsValue.names();

         for (int i = 0; macros != null && i < macros.length(); i++) {
            String macroKey = macros.optString(i, null);

            String macroValue;
            try {
               long macroSize = macroVsValue.getLong(macroKey);
               macroValue = getCustomizedSize(macroSize);
            } catch (Exception var9) {
               macroValue = rb.getString("ads.rteditor.no_data_avail");
            }

            mailBody = mailBody.replaceAll(macroKey, macroValue);
         }
      } catch (Exception var10) {
         out.log(Level.INFO, " ", (Throwable)var10);
      }

      return mailBody;
   }

   public static String getCustomizedSize(Long sizeInBytes) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      return getCustomizedSize(sizeInBytes, rb);
   }

   public static String getCustomizedSize(Long sizeInBytes, ADSResourceBundle rb) {
      String customizedSize = sizeInBytes + " Bytes";

      try {
         DecimalFormat decFormatter = new DecimalFormat("#0.00");
         String[] sizeUnits = new String[]{
            "ads.diskspace.size_unit.bytes",
            "ads.diskspace.size_unit.kb",
            "ads.diskspace.size_unit.mb",
            "ads.diskspace.size_unit.gb",
            "ads.diskspace.size_unit.tb",
            "ads.diskspace.size_unit.pb",
            "ads.diskspace.size_unit.eb"
         };
         int unitOrder = 0;

         double formattedVal;
         do {
            formattedVal = sizeInBytes.longValue() / Math.pow(1024.0, unitOrder);
            customizedSize = decFormatter.format(formattedVal) + " " + rb.getString(sizeUnits[unitOrder]);
         } while (formattedVal > 1024.0 && ++unitOrder < sizeUnits.length);
      } catch (Exception var8) {
         out.log(Level.INFO, " ", (Throwable)var8);
      }

      return customizedSize;
   }

   public static JSONObject getESDetails(JSONObject data) {
      JSONObject esDetails = new JSONObject();

      try {
         Method method = Class.forName("com.manageengine.ads.fw.onpremise.elasticsearch.ESHandler").getDeclaredMethod("getIndicesStats", String.class);
         JSONObject indicesStats = (JSONObject)method.invoke(null, "*");
         long gatheredSize = 0L;
         if (data != null) {
            Iterator keys = data.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               JSONObject stats = (JSONObject)method.invoke(null, data.optString(key, null));
               Long size = stats.getLong("SIZE_IN_BYTES");
               esDetails.put(key, size);
               gatheredSize += size;
            }
         }

         esDetails.put("ALL_INDICES_SIZE", indicesStats.get("SIZE_IN_BYTES"));
         esDetails.put("OTHER_INDICES_SIZE", indicesStats.getLong("SIZE_IN_BYTES") - gatheredSize);
      } catch (Exception var10) {
         out.log(Level.INFO, "Error while calculating ES Storage size " + var10.getMessage(), (Throwable)var10);
      }

      return esDetails;
   }

   public static Long cleanPatch() {
      return cleanPatch(0, true);
   }

   public static Long cleanPatch(int cleanupTreshold, Boolean deleteLogFiles) {
      Long cleanupinMb = 0L;
      Long sizeBefore = 0L;
      File patchDir = new File(PATCH_DIR);

      Long ppmFiles;
      try {
         JSONObject patchDetails = RoboUpdateFileUtil.getPatchForUpdateFromFile();
         if (patchDetails == null) {
            if (patchDir.exists()) {
               sizeBefore = directorySizeinMb(patchDir);
               File[] ppmFilesx = patchDir.listFiles(new SuffixFileFilter(".ppm"));
               deleteDirectory(ppmFilesx, cleanupTreshold, LastModifiedFileComparator.LASTMODIFIED_REVERSE);
               File[] dirFiles = patchDir.listFiles(
                  new AndFileFilter(new WildcardFileFilter("*" + PRODUCT_NAME.replace(' ', '?') + "*"), DirectoryFileFilter.INSTANCE)
               );
               deleteDirectory(dirFiles, cleanupTreshold, LastModifiedFileComparator.LASTMODIFIED_REVERSE);
               if (deleteLogFiles) {
                  File logDir = new File(PATCH_DIR + fs + "logs");
                  FileUtils.deleteQuietly(logDir);
               }

               try {
                  File[] backupFiles = new File(DB_BACKUP_DIR).listFiles(new SuffixFileFilter(".zip"));
                  deleteDirectory(backupFiles, cleanupTreshold, LastModifiedFileComparator.LASTMODIFIED_REVERSE);
               } catch (NullPointerException var21) {
                  out.log(Level.INFO, "DB Backup Directory does not exist.");
               }

               try {
                  File[] ruFiles = new File(RU_DIR).listFiles(new SuffixFileFilter(".ppm"));
                  deleteDirectory(ruFiles, cleanupTreshold, LastModifiedFileComparator.LASTMODIFIED_REVERSE);
               } catch (NullPointerException var20) {
                  out.log(Level.INFO, "Roboupdate Directory does not exist.");
               }

               return cleanupinMb;
            }

            return cleanupinMb;
         }

         ppmFiles = cleanupinMb;
      } catch (Exception var22) {
         out.log(Level.INFO, " ", (Throwable)var22);
         return cleanupinMb;
      } finally {
         try {
            cleanupinMb = sizeBefore - directorySizeinMb(patchDir);
         } catch (Exception var19) {
            out.log(Level.INFO, "Error while calculating belowTreshold in server location." + var19.getMessage());
         }
      }

      return ppmFiles;
   }

   public static Long archiveLogs() {
      Long cleanupinMb = 0L;
      Long sizeBefore = 0L;
      ArrayList<String> fileList = new ArrayList<>();
      String dateString = new SimpleDateFormat("dd_MM_yyyy_HH_mm_ss").format(new java.util.Date());
      byte[] buffer = new byte[1024];
      File logsDir = new File(LOGS_DIR);
      File archiveDir = new File(ARCHIVE_DIR);
      File zipFile = new File(ARCHIVE_DIR + fs + dateString + ".zip");
      if (!archiveDir.exists()) {
         archiveDir.mkdir();
      }

      ZipOutputStream zipOut = null;
      FileInputStream in = null;
      PrintWriter writer = null;

      try {
         Boolean archiveCriteria = directorySizeinMb(archiveDir) * 2L < FreeSpaceNotifier.getFreeDiskSpace() / 1024L;
         sizeBefore = directorySizeinMb(logsDir);
         if (archiveCriteria) {
            addFiles(logsDir, fileList);
            zipOut = new ZipOutputStream(new FileOutputStream(zipFile));

            for (String file : fileList) {
               File f = new File(LOGS_DIR + fs + file);
               ZipEntry ze = new ZipEntry(file);
               zipOut.putNextEntry(ze);
               in = new FileInputStream(f);

               int len;
               while ((len = in.read()) != -1) {
                  zipOut.write(len);
               }

               in.close();
               writer = new PrintWriter(f);
               writer.close();
            }

            zipOut.close();
         }
      } catch (Exception var25) {
         out.log(Level.INFO, " ", (Throwable)var25);
      } finally {
         try {
            cleanupinMb = sizeBefore - directorySizeinMb(logsDir);
            if (in != null) {
               in.close();
            }

            if (zipOut != null) {
               zipOut.close();
            }

            if (writer != null) {
               writer.close();
            }
         } catch (Exception var24) {
            out.log(Level.INFO, " ", (Throwable)var24);
         }
      }

      return cleanupinMb;
   }

   private static void addFiles(File file, ArrayList<String> fileList) {
      if (file.isFile()) {
         if (!FilenameUtils.getExtension(file.getName()).equalsIgnoreCase("txt") && !FilenameUtils.getExtension(file.getName()).equalsIgnoreCase("log")) {
            out.log(Level.INFO, "Skipped file:" + file.getName());
         } else {
            fileList.add(formatFilePath(file.getAbsoluteFile().toString()));
         }
      }

      if (file.isDirectory()) {
         for (String subDir : file.list()) {
            addFiles(new File(file, subDir), fileList);
         }
      }
   }

   private static String formatFilePath(String absFilePath) {
      return absFilePath.substring(absFilePath.lastIndexOf("\\") + 1);
   }

   private static Long directorySizeinMb(File dir) {
      return FileUtils.sizeOfDirectory(dir) / 1024L / 1024L;
   }

   private static void deleteDirectory(File[] file) {
      deleteDirectory(file, 0);
   }

   private static void deleteDirectory(File[] file, int treshold) {
      deleteDirectory(file, treshold, null);
   }

   private static void deleteDirectory(File[] file, int treshold, Comparator comparator) {
      if (file.length > treshold) {
         if (comparator != null) {
            Arrays.sort(file, comparator);
         }

         for (int i = treshold; i < file.length; i++) {
            FileUtils.deleteQuietly(file[i]);
         }
      }
   }

   public static void resetClusterNodeID(Long nodeID) {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("ADSDiskSpaceDailyUsage");
         updateQuery.setCriteria(new Criteria(Column.getColumn("ADSDiskSpaceDailyUsage", "CLUSTER_NODE_ID"), nodeID, 0));
         updateQuery.setUpdateColumn("CLUSTER_NODE_ID", null);
         CommonUtil.getPersistence().update(updateQuery);
      } catch (DataAccessException var2) {
         var2.printStackTrace();
      }
   }

   public static void removeClusterNode(Long nodeID) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSDiskSpaceDailyUsage", "CLUSTER_NODE_ID"), nodeID, 0);
         CommonUtil.getPersistence().delete(criteria);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }
}
