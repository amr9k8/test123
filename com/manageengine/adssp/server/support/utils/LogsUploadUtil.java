package com.manageengine.adssp.server.support.utils;

import com.manageengine.ads.fw.roboupdate.process.RoboUpdateProcessUtil;
import com.manageengine.adssp.server.support.logsupload.offlinemode.LogsUploadGUI;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogsUploadUtil {
   public static JSONArray loggersListOption = getLoggers();
   public static String dbBonitasUrl = null;
   public static String dbSupportMail = null;
   public static boolean removeSupportFile = false;
   public static final String ACCESS_LOG_PREFIX = "access_log_";
   public static final String DB_AND_SERVICE = "DB and Service Logs";
   public static final String ALL_LOGS = "All Logs";
   public static final String APPLICATION_LOGS = "Application Logs";
   public static final String UPGRADE_LOGS = "Upgrade Logs";
   public static final String ACCESS_LOG = "AccessLog";
   public static final String OTHER_LOGS = "Others";
   public static final String README_URL = "README_URL";
   public static final String ESTATUS = "eSTATUS";
   public static final String SSTATUS = "sSTATUS";
   public static final String USER_CONSENT = "USER_CONSENT";
   public static final String FROM_ADDRESS = "FROM_ADDRESS";
   public static final String MAIL_CONTENT = "MAIL_CONTENT";
   public static final String START_TIME = "START_TIME";
   public static final String END_TIME = "END_TIME";
   public static final String SELECTED_LOGGERS = "SELECTED_LOGGERS";
   public static final String TICKET_ID = "TICKET_ID";
   public static final String UPLOADED_FILE_NAME = "fileName";
   public static final String UPDATEMANAGER_LOG_PREFIX = "updatemanager";
   public static final String ERROR_WRITING_FILE = "adssp.support.error_writing_file";
   public static List<String> applicationLoggers = Arrays.asList(
      "serverOut", "NativeLog", "ADMangLog", "catalina", "idmflog", "loadbalancerlogs", "ADSAgentInstall", "ADSyncLog", "adslog", "wrapper"
   );
   public static List<String> dbAndServiceLogs = Arrays.asList("backup", "stop", "restore", "reinit", "wrapper", "start", "init");
   public static final String ERROR_GETTING_LOGGERSLIST = "adssp.support.error_getting_loggerslist";
   public static final String INVALID_DATA = "adssp.support.wrong_file";
   public static final String NO_LOG_FOUND = "adssp.support.no_log_found";
   public static final String UPLOAD_LOG_SUCCESS = "adssp.support.upload_log_success";
   public static final String ZIP_GEN_FAILED = "adssp.support.zip_gen_failed";
   public static final String COULD_NOT_UPLOAD = "adssp.support.could_not_upload";
   public static final String PERMISSION_DENIED = "adssp.support.permission_denied";
   public static final String UPLOAD_RUNNING_ALREADY = "adssp.support.upload_process_initiated_already";
   public static final String UPLOADING_ON_ANOTHER_SESSION = "adssp.support.upload_process_running_on_another_session";
   public static final String SEPARATOR = ":";
   public static final String COMPRESSING_STATUS = "compressing";
   public static final String UPLOADING_STATUS = "uploading";
   public static final String INITIALIZING_STATUS = "initializing";
   public static final String COMPLETED_STATUS = "completed";
   public static final String AUDIT_TABLE_NAME = "SSPLogsUploadAudit";
   public static final boolean ONLINE_MODE = true;
   public static final boolean OFFLINE_MODE = false;
   public static final String SERVER_HOME = System.getProperty("server.home");
   public static final String LOG_DIR = SERVER_HOME + File.separator + "logs";
   public static final String BIN_DIR = SERVER_HOME + File.separator + "bin";
   public static final String CONF_DIR = SERVER_HOME + File.separator + "conf";
   public static final String ARCHIVE_DIR = LOG_DIR + File.separator + "archive";
   public static final String TEMP_PATH = SERVER_HOME + File.separator + "temp";
   public static int cBUILD_NUMBER = Integer.parseInt(RoboUpdateProcessUtil.getBuildNumber());
   public static final String CUSTOMER_CONFIG_FILE = CONF_DIR + File.separator + "customer-config.xml";
   static String[] extensions = new String[]{"txt", "zip", "ezip", "log", "xml", "bak"};
   public static final ArrayList<String> SELECTED_EXTENSIONS = new ArrayList<>(Arrays.asList(extensions));
   public static final String DB_PATH = SERVER_HOME + File.separator + "pgsql" + File.separator + "data" + File.separator + "pg_log";

   public static String getStartAndEndTime(int index) {
      long startDate = 0L;
      long endDate = 0L;
      Calendar startCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
      Calendar todayCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
      switch (index) {
         case 0:
            endDate = startDate = TimeZoneUtil.getDateLong(startCalendar.getTime().getTime());
            break;
         case 1:
            startCalendar.add(5, -1);
            endDate = startDate = TimeZoneUtil.getDateLong(startCalendar.getTime().getTime());
            break;
         case 2:
            startCalendar.add(5, -6);
            startDate = TimeZoneUtil.getDateLong(startCalendar.getTime().getTime());
            endDate = TimeZoneUtil.getDateLong(todayCalendar.getTime().getTime());
            break;
         case 3:
            startCalendar.add(2, -1);
            startCalendar.add(5, 2);
            startDate = TimeZoneUtil.getDateLong(startCalendar.getTime().getTime());
            endDate = TimeZoneUtil.getDateLong(todayCalendar.getTime().getTime());
            break;
         case 4: {
            int currDate = startCalendar.get(5);
            startCalendar.add(5, currDate + 1 - currDate * 2);
            startDate = TimeZoneUtil.getDateLong(startCalendar.getTime().getTime());
            endDate = TimeZoneUtil.getDateLong(todayCalendar.getTime().getTime());
            break;
         }
         case 5: {
            int currDate = startCalendar.get(5);
            startCalendar.add(5, currDate - currDate * 2);
            endDate = TimeZoneUtil.getDateLong(startCalendar.getTime().getTime());
            int lastDate = startCalendar.get(5);
            startCalendar.add(5, lastDate + 1 - lastDate * 2);
            startDate = TimeZoneUtil.getDateLong(startCalendar.getTime().getTime());
            break;
         }
         case 6:
            endDate = TimeZoneUtil.getDateLong(startCalendar.getTime().getTime());
      }

      return startDate + " " + endDate;
   }

   public static boolean isAllowedFromDateFilter(String fileName, long startDate, long endDate) {
      long currentDateLong;
      try {
         currentDateLong = TimeZoneUtil.getTime(getDateFromLoggerFileName(fileName));
      } catch (Exception var8) {
         return true;
      }

      return currentDateLong != 0L && startDate != 0L && endDate != 0L ? currentDateLong >= startDate && currentDateLong <= endDate : false;
   }

   public static void changeGUIScannerStatus(String status) {
      LogsUploadGUI.scanningText.setText(status);
   }

   public static String getDateFromLoggerFileName(String var0) {
      String var1 = ".+\\_(\\d{4}-\\d{2}-\\d{2}).+";
      Pattern var2 = Pattern.compile(var1);
      Matcher var3 = var2.matcher(var0);
      return !var3.matches() ? null : var3.group(1);
   }

   public static JSONArray getLoggers() {
      loggersListOption = new JSONArray();
      loggersListOption.put(new JSONObject().put("0", "All Logs"));
      loggersListOption.put(new JSONObject().put("1", "Application Logs"));
      loggersListOption.put(new JSONObject().put("2", "Upgrade Logs"));
      loggersListOption.put(new JSONObject().put("3", "DB and Service Logs"));
      loggersListOption.put(new JSONObject().put("4", "AccessLog"));
      loggersListOption.put(new JSONObject().put("5", "Others"));
      return loggersListOption;
   }

   public static JSONArray getSelectedLoggers(JSONArray loggersList) {
      JSONArray selectedList = new JSONArray();

      for (Object listIndex : loggersList) {
         selectedList.put(loggersListOption.getJSONObject((Integer)listIndex).getString(String.valueOf(listIndex)));
      }

      return selectedList;
   }
}
