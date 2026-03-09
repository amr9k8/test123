package com.manageengine.ads.fw.db.backup;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.internal.SchedulerBean;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.onpremise.audit.AuditInterface;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.ads.fw.util.SchedulerUtil;
import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AutoBackupHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static final String WINDOWS_ERROR_CODE_ACCESS_DENIED = "5";
   private static final String WINDOWS_ERROR_CODE_NETWORK_PATH_NOT_FOUND = "53";
   private static final String WINDOWS_ERROR_CODE_INVALID_LOCATION = "55";
   private static final String WINDOWS_ERROR_CODE_INVALID_USERNAME_OR_PASSWORD = "1326";
   private static final String WINDOWS_ERROR_CODE_PASSWORD_INCORRECT = "86";
   private static ConfigurationParser configParser = null;

   public static JSONArray getAllBackupHistory(JSONObject dateFormat) {
      JSONArray backupHistory = new JSONArray();

      try {
         JSONArray productDetails = JSONUtil.getTableDataAsJSON("ADSProducts", null);

         for (int i = 0; i < productDetails.length(); i++) {
            if (CommonUtil.isProductActivated(productDetails.getJSONObject(i).optLong("PRODUCT_ID", 0L))) {
               String tagName = productDetails.getJSONObject(i).optString("TAG_NAME", null);
               JSONObject history = getBackupHistory(tagName, dateFormat);
               if (history.length() > 0) {
                  backupHistory.put(history);
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return backupHistory;
   }

   public static JSONObject getBackupHistory(String tagName, JSONObject dateFormat) {
      JSONObject history = new JSONObject();

      try {
         String configuredTimeZone = TimeUtil.getConfiguredTimeZone();
         if (CommonUtil.isSameProduct(tagName)) {
            history = getBackupHistory();
            convertToTimeZone(configuredTimeZone, history, dateFormat);
         } else {
            JSONArray integratedProducts = JSONUtil.getTableDataAsJSON("ADSProductDetails", null);

            for (int i = 0; i < integratedProducts.length(); i++) {
               JSONObject product = integratedProducts.getJSONObject(i);
               long productID = product.getLong("PRODUCT_ID");
               if (tagName.equalsIgnoreCase(CommonUtil.getProductTagName(productID))) {
                  history = getIntegratedProductHistory(productID);
                  if (history.length() > 0) {
                     convertToTimeZone(configuredTimeZone, history, dateFormat);
                  }
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      return history;
   }

   private static JSONObject getIntegratedProductHistory(long productID) throws Exception {
      boolean isSupportedVersion = true;
      String errorMessage = null;
      if (RestAPIUtil.checkApiExists(productID, "GET_BACKUP_DETAILS")) {
         boolean isAuthorizationFailed = false;

         JSONObject history;
         try {
            Properties params = new Properties();
            RestAPI api = new RestAPI();
            api.execute(productID, "GET_BACKUP_DETAILS", params);
            history = api.getResponseJSON();
            isAuthorizationFailed = RestAPIUtil.isAuthorizationFailed(history);
            isSupportedVersion = history.has("SCHEDULER_SETTINGS")
               || !history.has("STATUS_MESSAGE")
               || !history.optString("STATUS_MESSAGE").equals("ads.restapi.error.api_not_found");
         } catch (Exception var8) {
            errorMessage = var8.getMessage();
            history = new JSONObject();
            history.put("PRODUCT_NAME", CommonUtil.getProductDisplayName(productID));
            history.put("TAG_NAME", CommonUtil.getProductTagName(productID));
            history.put("STATUS", constructErrorMessage(errorMessage));
         }

         if (!history.has("PRODUCT_NAME")) {
            history = new JSONObject();
            history.put("PRODUCT_NAME", CommonUtil.getProductDisplayName(productID));
            history.put("TAG_NAME", CommonUtil.getProductTagName(productID));
            if (isAuthorizationFailed) {
               history.put("STATUS", "ads.admin.logonsettings.status.unauthorized");
            } else {
               history.put("STATUS", "ads.admin.logonsettings.status.communicationfailed");
            }
         }

         if (isSupportedVersion && (errorMessage == null || !errorMessage.contains("00000006"))) {
            return history;
         }
      }

      return new JSONObject();
   }

   public static JSONObject getBackupHistory() {
      JSONObject backupHistory = new JSONObject();

      try {
         backupHistory.put("TAG_NAME", CommonUtil.getProductTagName());
         backupHistory.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
         backupHistory.put("IS_WINDOWS", CommonUtil.isWindows());
         JSONObject schedulerSettings = getSchedulerSettings();
         backupHistory.put("SCHEDULER_SETTINGS", schedulerSettings);
         JSONObject calendarSettings = getCalendarSettings();
         backupHistory.put("CALENDAR_SETTINGS", calendarSettings);
         boolean enableBackup = schedulerSettings.getBoolean("ENABLE_BACKUP");
         if (enableBackup && !BackupDBUtil.isDBSupported()) {
            disableAutoBackup();
            schedulerSettings.put("ENABLE_BACKUP", false);
         }

         if (schedulerSettings.getBoolean("ENABLE_BACKUP")) {
            Object scheduleTime = SchedulerUtil.getScheduleTime(getBackupScheduleID());
            if (scheduleTime == null) {
               setScheduleTime(JSONUtil.getProperties(getCalendarSettings()));
               scheduleTime = SchedulerUtil.getScheduleTime(getBackupScheduleID());
            }

            backupHistory.put("SCHEDULE_TIME", scheduleTime);
         }

         JSONObject backupList = getBackupList();
         if (backupList.has("BACKUP_LIST")) {
            JSONArray backupDetailsList = backupList.getJSONArray("BACKUP_LIST");
            JSONArray updatedBackupDetailsList = new JSONArray();

            for (int i = 0; i < backupDetailsList.length(); i++) {
               JSONObject backupListItem = backupDetailsList.getJSONObject(i);
               JSONObject updatedBackupListItem = new JSONObject();
               if (backupListItem.has("BACKUP_LOCATION")) {
                  updatedBackupListItem.put("BUILD_NO", backupListItem.getLong("BUILD_NO"));
                  Date date = new Date(backupListItem.getLong("BACKUP_STARTTIME"));
                  DateFormat dateFormat = new SimpleDateFormat("d MMMMM yyyy HH:mm:ss");
                  updatedBackupListItem.put("BACKUP_TIME", dateFormat.format(date));
                  updatedBackupListItem.put("BACKUP_LOCATION", backupListItem.optString("BACKUP_LOCATION", null));
               }

               backupListItem = getBackupStatus(backupListItem);
               updatedBackupListItem.put("STATUS", backupListItem.optString("STATUS", null));
               if (i == 0) {
                  backupHistory.put("LATEST_BACKUP", updatedBackupListItem);
               }

               updatedBackupDetailsList.put(updatedBackupListItem);
            }

            backupHistory.put("BACKUP_LIST", updatedBackupDetailsList);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "", (Throwable)var12);
      }

      return backupHistory;
   }

   private static JSONObject getBackupStatus(JSONObject backup) throws Exception {
      if (backup.has("STATUS")) {
         String status = getI18NKey(backup.getInt("STATUS"));
         backup.put("STATUS", status);
      } else {
         backup.put("STATUS", "ads.admin.autobackup.status.nodata");
      }

      return backup;
   }

   private static String getI18NKey(int status) {
      switch (status) {
         case 1:
            return "ads.admin.autobackup.status.success";
         case 2:
            return "ads.admin.autobackup.status.failed";
         case 3:
            return "ads.admin.autobackup.status.backup_running";
         case 4:
            return "ads.admin.autobackup.status.halted";
         case 5:
            return "ads.admin.autobackup.status.unsupported_db";
         default:
            return null;
      }
   }

   public static JSONArray saveSchedulerSettings(JSONObject params) {
      JSONArray integratedProducts = new JSONArray();

      try {
         JSONObject productStatus = new JSONObject();
         productStatus.put("PRODUCT_NAME", CommonUtil.getProductDisplayName());
         JSONObject configurationSettings = getBackupConfigurationDetails(params);
         JSONObject tableParams = JSONUtil.getTableParamsfromJSON("ADSBackupDB", params);
         String backupDir = params.optString("LOCATION", "");
         if (!new File(backupDir).isAbsolute()) {
            Path absolutePath = Paths.get(backupDir + File.separator).toAbsolutePath();
            tableParams.put("LOCATION", absolutePath.toString());
            configurationSettings.put("LOCATION", absolutePath.toString());
         }

         configurationSettings.put("TABLE_PARAMS", tableParams);
         JSONObject schedulerSettings = getBackupSchedulerDetails(params);
         schedulerSettings.put("TIME_ZONE", TimeUtil.getConfiguredTimeZone());
         schedulerSettings.put("ENABLE_SCHEDULER", params.optString("ENABLE_BACKUP", null));
         String productName = getProductName(params);
         String response = null;
         if (CommonUtil.isSameProduct(productName)) {
            Properties schedulerDetails = JSONUtil.getProperties(schedulerSettings);
            response = setBackupSchedulerSettings(configurationSettings, schedulerDetails);
         } else {
            try {
               Properties parameters = new Properties();
               parameters.put("configurationSettings", URLEncoder.encode(configurationSettings.toString(), "UTF-8"));
               parameters.put("schedulerSettings", URLEncoder.encode(schedulerSettings.toString(), "UTF-8"));
               long productID = CommonUtil.getProductId(productName);
               RestAPI api = new RestAPI();
               api.execute(productID, "SET_BACKUP_SCHEDULER", parameters);
               response = api.getResponseText();
            } catch (Exception var13) {
               productStatus.put("EXCEPTION", getErrorMessage(var13.getMessage()));
               logger.log(Level.INFO, " ", (Throwable)var13);
            }
         }

         if (response != null && !response.equalsIgnoreCase("false") && !response.equalsIgnoreCase("true")) {
            productStatus.put("EXCEPTION", getErrorMessage(response));
         } else {
            productStatus.put("STATUS", true);
         }

         integratedProducts.put(productStatus);
      } catch (Exception var14) {
         logger.log(Level.INFO, " ", (Throwable)var14);
      }

      return integratedProducts;
   }

   public static void disableAutoBackup() {
      try {
         if (isEnabled()) {
            JSONObject params = getSchedulerSettings();
            params.put("ENABLE_BACKUP", "false");
            JSONObject tableParams = JSONUtil.getTableParamsfromJSON("ADSBackupDB", params);
            setAutoBackup(tableParams);
            setBackupAdminStatus(4);
         }
      } catch (JSONException var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   public static boolean isEnabled() {
      boolean isEnabled = false;
      JSONObject schedulerSettings = getSchedulerSettings();

      try {
         isEnabled = schedulerSettings.getBoolean("ENABLE_BACKUP");
      } catch (JSONException var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return isEnabled;
   }

   public static JSONArray getAuditTable() {
      String tableName = "ADSBackupDBAudit";
      Criteria criteria = new Criteria(Column.getColumn("ADSBackupDBAudit", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
      return JSONUtil.getTableDataAsJSON("ADSBackupDBAudit", criteria);
   }

   public static void setAuditTable(JSONObject configuration) {
      try {
         String tableName = "ADSBackupDBAudit";
         DataObject symParamDO = CommonUtil.getPersistence().constructDataObject();
         Row symParamRow = new Row("ADSBackupDBAudit");
         Properties productDetails = CommonUtil.getProductDetails();
         symParamRow.set("PRODUCT_ID", CommonUtil.getProductId());
         symParamRow.set("BUILD_NO", Long.parseLong(productDetails.getProperty("product.build_number")));
         symParamRow.set("VERSION", productDetails.getProperty("product.version"));
         symParamRow.set("BACKUP_LOCATION", configuration.optString("LOCATION", null));
         symParamRow.set("BACKUP_STARTTIME", System.currentTimeMillis());
         symParamRow.set("STATUS", 3);
         symParamDO.addRow(symParamRow);
         CommonUtil.getPersistence().update(symParamDO);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in updating audit values into DB.", (Throwable)var5);
      }
   }

   public static void updatePreviousBackup(JSONObject backupResultDetails) {
      try {
         String tableName = "ADSBackupDBAudit";
         Criteria criteria = new Criteria(Column.getColumn("ADSBackupDBAudit", "BACKUP_STARTTIME"), backupResultDetails.getLong("BACKUP_STARTTIME"), 0);
         DataObject table = CommonUtil.getPersistence().get("ADSBackupDBAudit", criteria);
         Row row = table.getRow("ADSBackupDBAudit");
         row.set("STATUS", backupResultDetails.getInt("STATUS"));
         row.set("FILE_SIZE", backupResultDetails.getLong("FILE_SIZE"));
         table.updateRow(row);
         CommonUtil.getPersistence().update(table);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in updating audit values into DB", (Throwable)var5);
      }
   }

   public static void removeFailedBackup() {
      String latestBackupLocation = null;

      try {
         String tableName = "ADSBackupDBAudit";
         Criteria criteria = new Criteria(Column.getColumn("ADSBackupDBAudit", "STATUS"), 3, 0);
         DataObject table = CommonUtil.getPersistence().get("ADSBackupDBAudit", criteria);
         Iterator<?> itr = table.getRows("ADSBackupDBAudit", criteria);

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            row.set("STATUS", 4);
            latestBackupLocation = (String)row.get("BACKUP_LOCATION");
            table.updateRow(row);
         }

         CommonUtil.getPersistence().update(table);
         if (latestBackupLocation != null) {
            BackupDBUtil.deleteFailedBackupFile(latestBackupLocation);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }
   }

   public static JSONObject getRecentBackupDetails() {
      JSONObject recentBackupDetails = null;

      try {
         JSONObject backupList = getBackupList();
         if (backupList.has("BACKUP_LIST")) {
            recentBackupDetails = backupList.getJSONArray("BACKUP_LIST").getJSONObject(0);
         } else {
            recentBackupDetails = new JSONObject();
            recentBackupDetails.put("BACKUP_RUNNING", false);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error in getting recent Backup Details", (Throwable)var2);
      }

      return recentBackupDetails;
   }

   private static JSONObject getBackupList() {
      JSONObject backupList = new JSONObject();

      try {
         JSONArray backupDetails = getAuditTable();
         if (backupDetails != null && backupDetails.length() > 0) {
            for (int i = 0; i < backupDetails.length(); i++) {
               JSONObject backup = backupDetails.getJSONObject(i);
               backup.put("BACKUP_RUNNING", backup.getInt("STATUS") == 3);
            }

            backupDetails = JSONUtil.sortJSONArray(backupDetails, "BACKUP_STARTTIME");
            backupList.put("BACKUP_LIST", backupDetails);
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error in updating audit values into DB", (Throwable)var4);
      }

      return backupList;
   }

   static String getBackupProcessorClass(JSONObject configuration) {
      String backupProcessorClass = null;

      try {
         backupProcessorClass = configuration.optString("BACKUP_PROCESSOR_CLASS", null);
         if (backupProcessorClass == null) {
            backupProcessorClass = CommonUtil.getProductParamValue("BACKUP_PROCESSOR_CLASS");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return backupProcessorClass;
   }

   public static void convertToTimeZone(String toTimeZoneID, JSONObject history, JSONObject dateFormat) {
      try {
         Calendar calendar = Calendar.getInstance();
         if (history.has("SCHEDULE_TIME")) {
            String scheduleTime = history.optString("SCHEDULE_TIME", null);
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            Date generatedOn = sdf.parse(scheduleTime);
            String loc = dateFormat.optString("LOCALE", null);
            Locale locale = new Locale(loc);
            scheduleTime = TimeUtil.convertToTimeZone(generatedOn, locale);
            history.put("SCHEDULE_TIME", scheduleTime);
            JSONObject calendarSettings = history.getJSONObject("CALENDAR_SETTINGS");
            if (!calendarSettings.optString("REPEAT_FREQUENCY").equalsIgnoreCase("Hourly")) {
               sdf = new SimpleDateFormat(dateFormat.optString("TIME_FORMAT"));

               try {
                  calendar.setTime(sdf.parse(scheduleTime));
                  calendarSettings.put("HOURS", String.format("%02d", calendar.get(11)));
                  calendarSettings.put("MINUTES", String.format("%02d", calendar.get(12)));
                  calendarSettings.put("DAY_OF_WEEK", String.valueOf(calendar.get(7)));
                  calendarSettings.put("DATE_OF_MONTH", String.format("%02d", calendar.get(5)));
                  calendarSettings.put("TIME_ZONE", toTimeZoneID);
               } catch (Exception var11) {
                  logger.log(Level.INFO, "Error in Parsing schedule time " + scheduleTime + "  : " + var11.getMessage());
               }
            }
         }

         if (history.has("LATEST_BACKUP")) {
            JSONObject backupHistory = history.getJSONObject("LATEST_BACKUP");
            String backupTime = backupHistory.optString("BACKUP_TIME", null);
            Date generatedOn = new Date(backupTime);
            String loc = dateFormat.optString("LOCALE", null);
            Locale locale = new Locale(loc);
            backupTime = TimeUtil.convertToTimeZone(generatedOn, locale);
            backupHistory.put("BACKUP_TIME", backupTime);
         }

         if (history.has("BACKUP_LIST")) {
            JSONArray backupList = history.getJSONArray("BACKUP_LIST");

            for (int i = 1; i < backupList.length(); i++) {
               JSONObject backupHistory = backupList.getJSONObject(i);
               String backupTime = backupHistory.optString("BACKUP_TIME", null);
               Date generatedOn = new Date(backupTime);
               String loc = dateFormat.optString("LOCALE", null);
               Locale locale = new Locale(loc);
               backupTime = TimeUtil.convertToTimeZone(generatedOn, locale);
               backupHistory.put("BACKUP_TIME", backupTime);
            }
         }
      } catch (ParseException | JSONException var12) {
         logger.log(Level.INFO, "", (Throwable)var12);
      }
   }

   private static String constructErrorMessage(String errorMessage) {
      if (errorMessage.contains("00000006")) {
         errorMessage = "ads.admin.autobackup.error.unsupportedversion";
      } else if (errorMessage.contains("00000011")) {
         errorMessage = "ads.admin.autobackup.error.connectionfailed";
      } else {
         errorMessage = "ads.admin.autobackup.error.unavailable";
      }

      return errorMessage;
   }

   public static JSONObject getSchedulerSettings() {
      JSONObject schedulerSettings = new JSONObject();

      try {
         schedulerSettings = JSONUtil.getTableFirstRowASJSON("ADSBackupDB", null);
         checkAndUpdateDeprecatedColumn(schedulerSettings);
         removeShareCredential(schedulerSettings);
         BackupDBUtil.replaceBackupLocationRegex(schedulerSettings);
         String disableLocalBackupPath = CommonUtil.getProductParamValue("DISABLE_LOCAL_BACKUP_PATH") != null
            ? CommonUtil.getProductParamValue("DISABLE_LOCAL_BACKUP_PATH")
            : "false";
         schedulerSettings.put("DISABLE_LOCAL_BACKUP_PATH", disableLocalBackupPath);
         schedulerSettings.put("BACKUP_PROCESSOR_CLASS", CommonUtil.getProductParamValue("BACKUP_PROCESSOR_CLASS"));
         JSONObject backupConfig = getBackupConfig();
         BackUpRestoreHandler.updateBackupContentType(PersistenceInitializer.getConfigurationValue("DBName"), backupConfig);
         if (backupConfig.optString("BACKUP_CONTENT_TYPE").equals("BINARY") && backupConfig.optString("BACKUP_TYPE").equals("INCREMENTAL_BACKUP")) {
            schedulerSettings.put("MAX_INCREMENTAL_BACKUP", backupConfig.getLong("MAX_INCREMENTAL_BACKUP"));
         }

         schedulerSettings.put("IS_MSSQL_DB", DBUtil.isMSSQL());
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         String maskDir = dataProvider.maskInstallationDir(schedulerSettings.optString("LOCATION"));
         schedulerSettings.put("LOCATION", maskDir);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in reading scheduler settings from DB", (Throwable)var5);
      }

      return schedulerSettings;
   }

   private static void checkAndUpdateDeprecatedColumn(JSONObject schedulerSettings) throws Exception {
      if (schedulerSettings.has("OVERWRITE") && schedulerSettings.optString("OVERWRITE").equals("-1")) {
         schedulerSettings.remove("OVERWRITE");
      }

      if (schedulerSettings.has("OVERWRITE")) {
         int DEPRECATED_COLUMN_VALUE = -1;
         int daysToOverwrite = schedulerSettings.getInt("DAYS_TO_OVERWRITE");
         if (daysToOverwrite != -1) {
            schedulerSettings.put("DAYS_TO_OVERWRITE", -1);
            schedulerSettings.put("OVERWRITE", "{\"type\":\"Days\", \"limit\":" + daysToOverwrite + "}");
            setAutoBackup(schedulerSettings);
         }

         schedulerSettings.remove("DAYS_TO_OVERWRITE");
      }
   }

   private static void removeShareCredential(JSONObject schedulerSettings) throws Exception {
      if (schedulerSettings.has("LOGON_NAME")) {
         if (schedulerSettings.optString("LOGON_NAME").isEmpty()) {
            schedulerSettings.remove("LOGON_NAME");
         }

         schedulerSettings.remove("PASSWORD");
      }
   }

   public static void setAutoBackup(JSONObject configurationSettings) {
      try {
         String tableName = "ADSBackupDB";
         DataObject adsBackupDB = CommonUtil.getPersistence().get("ADSBackupDB", (Criteria)null);
         if (!adsBackupDB.isEmpty()) {
            initDefaultColumn(configurationSettings);
            Row row = adsBackupDB.getFirstRow("ADSBackupDB");

            for (String col : row.getColumns()) {
               if (!col.equals("BDB_ID") && !col.equals("CONFIGURED_PRODUCTS")) {
                  row.set(col, MetaDataUtil.convert(configurationSettings.get(col).toString(), row.getColumnType(col)));
               }
            }

            adsBackupDB.updateRow(row);
            CommonUtil.getPersistence().update(adsBackupDB);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
      }
   }

   private static void initDefaultColumn(JSONObject configurationSettings) throws Exception {
      if (!configurationSettings.has("OVERWRITE")) {
         configurationSettings.put("OVERWRITE", "-1");
      }

      if (!configurationSettings.has("DAYS_TO_OVERWRITE")) {
         int DEPRECATED_COLUMN_VALUE = -1;
         configurationSettings.put("DAYS_TO_OVERWRITE", -1);
      }

      if (!configurationSettings.has("LOGON_NAME")) {
         configurationSettings.put("LOGON_NAME", "");
         configurationSettings.put("PASSWORD", "");
      }
   }

   public static JSONObject getCalendarSettings() {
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
         } else if (schedulerTable.optString("TABLE").equalsIgnoreCase("Periodic")) {
            long timePeriod = schedulerTable.getLong("TIME_PERIOD");
            calendarSettings.put("HOURS", timePeriod / 60L);
            calendarSettings.put("MINUTES", timePeriod % 60L);
            calendarSettings.put("REPEAT_FREQUENCY", "Hourly");
         }

         formatCalendarSettings(calendarSettings);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error in reading calendar setting from DB", (Throwable)var4);
      }

      return calendarSettings;
   }

   private static JSONObject initCalendarSettings(JSONObject calendarSettings) throws Exception {
      calendarSettings.put("REPEAT_FREQUENCY", "Daily");
      calendarSettings.put("HOURS", -1);
      calendarSettings.put("MINUTES", -1);
      calendarSettings.put("DAY_OF_WEEK", -1);
      calendarSettings.put("DATE_OF_MONTH", -1);
      calendarSettings.put("TIME_ZONE", TimeZone.getDefault());
      return calendarSettings;
   }

   private static JSONObject getSchedulerTable() throws Exception {
      JSONObject calendarSettings = new JSONObject();
      Long scheduleID = getBackupScheduleID();
      DataObject schedulerDO = SchedulerUtil.getSchedulerSettings(scheduleID);
      if (!schedulerDO.isEmpty()) {
         if (schedulerDO.containsTable("Calendar")) {
            calendarSettings = JSONUtil.getTableFirstRowAsJSON(schedulerDO, "Calendar");
            calendarSettings.put("TABLE", "Calendar");
         } else if (schedulerDO.containsTable("Periodic")) {
            calendarSettings = JSONUtil.getTableFirstRowAsJSON(schedulerDO, "Periodic");
            calendarSettings.put("TABLE", "Periodic");
         }
      }

      return calendarSettings;
   }

   private static JSONObject calculateTime(JSONObject schedulerTable) throws Exception {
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
      return schedulerTable;
   }

   private static JSONObject formatCalendarSettings(JSONObject calendarSettings) throws Exception {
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
      return calendarSettings;
   }

   private static void setScheduleTime(Properties schedulerDetails) {
      try {
         Long scheduleID = getBackupScheduleID();
         SchedulerUtil.deleteScheduleRow(scheduleID);
         SchedulerUtil.createScheduleRow(scheduleID, "AutomaticDBBackupSchedule", "Schedule for Backup");
         if ("Hourly".equalsIgnoreCase(schedulerDetails.getProperty("REPEAT_FREQUENCY"))) {
            SchedulerUtil.createPeriodicRow(scheduleID, schedulerDetails);
         } else {
            SchedulerUtil.createCalenderRow(scheduleID, schedulerDetails);
         }

         SchedulerUtil.createScheduledTaskRow("AutomaticDBBackupSchedule", "AutomaticDBBackupTask");
         Long taskID = getBackupTaskID();
         SchedulerUtil.createScheduledTaskRetry(scheduleID, taskID);
         SchedulerUtil.updateScheduledTask(scheduleID);
      } catch (Exception var3) {
         logger.log(Level.INFO, var3.getMessage(), (Throwable)var3);
      }
   }

   private static Long getBackupTaskID() {
      Long taskID = null;

      try {
         Long scheduleID = getBackupScheduleID();
         Criteria criteria = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleID, 0);
         DataObject taskInputDO = CommonUtil.getPersistence().get("Task_Input", criteria);
         if (!taskInputDO.isEmpty()) {
            Row row = taskInputDO.getRow("Task_Input");
            taskID = (Long)row.get("TASK_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return taskID;
   }

   protected static String getProductName(JSONObject params) {
      String productName = null;
      String tableName = "ADSProducts";

      try {
         DataObject table = CommonUtil.getPersistence().get("ADSProducts", (Criteria)null);
         Iterator itr = table.getRows("ADSProducts");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            String tagName = row.get("TAG_NAME").toString();
            if (params.has(tagName)) {
               String products = params.optString(tagName, null);
               if (products != null && products.equals("true")) {
                  productName = (String)row.get("PRODUCT_NAME");
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return productName;
   }

   public static void setBackupAdminStatus(int status) {
      try {
         SchedulerBean schedulerBean = new SchedulerBean();
         schedulerBean.setScheduledTaskAdminStatus("AutomaticDBBackupSchedule", "AutomaticDBBackupTask", status);
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   protected static JSONObject getBackupConfigurationDetails(JSONObject params) {
      JSONObject configuration = new JSONObject();

      try {
         configuration.put("LOCATION", params.optString("LOCATION", null));
         if (params.has("MAX_INCREMENTAL_BACKUP")) {
            configuration.put("MAX_INCREMENTAL_BACKUP", params.getLong("MAX_INCREMENTAL_BACKUP"));
         }

         if (params.has("NOTIFY_ADMIN_FOR_FAILURE")) {
            configuration.put("NOTIFY_ADMIN_FOR_FAILURE", params.getBoolean("NOTIFY_ADMIN_FOR_FAILURE"));
         }

         if (params.has("OVERWRITE")) {
            configuration.put("OVERWRITE", params.optString("OVERWRITE", null));
            if (params.has("LOGON_NAME")) {
               configuration.put("LOGON_NAME", params.optString("LOGON_NAME", null));
            }

            if (params.has("PASSWORD")) {
               configuration.put("PASSWORD", params.optString("PASSWORD", null));
            }
         } else {
            configuration.put("DAYS_TO_OVERWRITE", params.optString("DAYS_TO_OVERWRITE", null));
         }

         configuration.put("BACKUP_PROCESSOR_CLASS", CommonUtil.getProductParamValue("BACKUP_PROCESSOR_CLASS"));
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return configuration;
   }

   public static void preValidateBackupSettingParams(JSONObject configuration) throws Exception {
      try {
         JSONObject overWriteValue = new JSONObject(configuration.optString("OVERWRITE", ""));
         if (overWriteValue.optString("type").equalsIgnoreCase("Days") && overWriteValue.optInt("limit") < 0) {
            throw new Exception("ads.admin.autobackup.limit.error");
         } else {
            if (configuration.has("BACKUP_DB_ARCHIVE_PASSWORD")) {
               String backupArchivePassword = configuration.optString("BACKUP_DB_ARCHIVE_PASSWORD");
               if (backupArchivePassword.length() > 0 && backupArchivePassword.trim().isEmpty()) {
                  throw new Exception("ads.admin.autobackup.password_space.error");
               }
            }
         }
      } catch (Exception var3) {
         throw new Exception(var3.getMessage());
      }
   }

   private static JSONObject getBackupSchedulerDetails(JSONObject params) {
      JSONObject schedulerDetails = new JSONObject();

      try {
         schedulerDetails.put("REPEAT_FREQUENCY", params.optString("REPEAT_FREQUENCY", null));
         if ("Hourly".equalsIgnoreCase(params.optString("REPEAT_FREQUENCY", null))) {
            schedulerDetails.put("TIME_PERIOD", params.optString("TIME_PERIOD", null));
            schedulerDetails.put("UNIT_OF_TIME", params.optString("UNIT_OF_TIME", null));
            schedulerDetails.put("EXECUTE_IMMEDIATELY", params.optString("EXECUTE_IMMEDIATELY", null));
         } else {
            schedulerDetails.put("HOURS", params.optString("HOURS", null));
            schedulerDetails.put("MINUTES", params.optString("MINUTES", null));
            schedulerDetails.put("DAY_OF_WEEK", params.optString("DAY_OF_WEEK", null));
            schedulerDetails.put("DATE_OF_MONTH", params.optString("DATE_OF_MONTH", null));
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return schedulerDetails;
   }

   public static String setBackupSchedulerSettings(JSONObject configurationSettings, Properties schedulerDetails) {
      String status = "true";
      if (!BackupDBUtil.isDBSupported()) {
         disableAutoBackup();
         return BackupDBUtil.getErrorKey();
      } else {
         try {
            boolean enableScheduler = Boolean.valueOf(schedulerDetails.getProperty("ENABLE_SCHEDULER"));
            if (enableScheduler) {
               BackupDBUtil.replaceBackupLocationRegex(configurationSettings);
               String backupDir = configurationSettings.optString("LOCATION", null);
               boolean disableLocalPath = Boolean.valueOf(schedulerDetails.getProperty("DISABLE_LOCAL_BACKUP_PATH"));
               if (disableLocalPath && !BackupDBUtil.isValidUNCPath(backupDir)) {
                  logger.log(Level.INFO, "Invalid shared network location for backup.");
                  return "ads.admin.autobackup.savesettings.invalidbackuplocation";
               }

               configurationSettings = encloseIPv6InBracket(configurationSettings);
               if (!BackupDBUtil.isValidBackupLocation(configurationSettings)) {
                  return BackupDBUtil.getErrorKey();
               }
            }

            String oldBackupLocation = getSchedulerSettings().optString("LOCATION", null);
            if (BackupDBUtil.isValidUNCPath(oldBackupLocation) && !oldBackupLocation.equalsIgnoreCase(configurationSettings.optString("LOCATION", null))) {
               String driveLetter = getNetworkDrive(oldBackupLocation).trim();
               if (!driveLetter.isEmpty()) {
                  String[] drives = driveLetter.split(",");

                  for (String drive : drives) {
                     BackupAPI.runWinCmd("net use " + drive.trim() + " /delete /y");
                  }
               }
            }

            setBackupConfig(configurationSettings);
            setScheduleTime(schedulerDetails);
            JSONObject tableParams = (JSONObject)configurationSettings.get("TABLE_PARAMS");
            setAutoBackup(tableParams);
            configurationSettings.remove("TABLE_PARAMS");
            setDefaultTaskInput(configurationSettings);
            if (!enableScheduler) {
               setBackupAdminStatus(4);
            }
         } catch (Exception var11) {
            logger.log(Level.INFO, var11.getMessage(), (Throwable)var11);
            status = "false";
         }

         return status;
      }
   }

   public static JSONObject getBackupConfig() {
      JSONObject backupConfig = JSONUtil.getTableFirstRowASJSON("ADSBackupConfig", null);

      try {
         if (backupConfig.isNull("BACKUP_CONTENT_TYPE")) {
            backupConfig = new JSONObject();
            backupConfig.put("BACKUP_CONTENT_TYPE", "DUMP");
            backupConfig.put("BACKUP_TYPE", "FULL_BACKUP");
            backupConfig.put("MAX_INCREMENTAL_BACKUP", 3);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }

      return backupConfig;
   }

   public static void setBackupConfig(JSONObject config) throws Exception {
      String tableName = "ADSBackupConfig";
      DataObject table = CommonUtil.getPersistence().get("ADSBackupConfig", (Criteria)null);
      if (!table.isEmpty()) {
         Row row = table.getFirstRow("ADSBackupConfig");
         if (config.has("BACKUP_CONTENT_TYPE")) {
            row.set("BACKUP_CONTENT_TYPE", config.optString("BACKUP_CONTENT_TYPE", null));
         }

         if (config.has("BACKUP_TYPE")) {
            row.set("BACKUP_TYPE", config.optString("BACKUP_TYPE", null));
         }

         if (config.has("MAX_INCREMENTAL_BACKUP")) {
            long maxIncrementalBackup = config.getLong("MAX_INCREMENTAL_BACKUP");
            long MIN = 0L;
            long MAX = 99L;
            if (maxIncrementalBackup < 0L || maxIncrementalBackup > 99L) {
               throw new Exception("MAX_INCREMENTAL_BACKUP value must be between 0 and 99");
            }

            row.set("MAX_INCREMENTAL_BACKUP", maxIncrementalBackup);
         }

         table.updateRow(row);
         CommonUtil.getPersistence().update(table);
      }
   }

   private static JSONObject encloseIPv6InBracket(JSONObject configuration) throws Exception {
      String uncPathRegex = "\\\\{2}([^\\\\/*?\"<>|\\s]+)(\\\\[^\\\\/:*?\"<>|]+)+\\\\?";
      String backupDir = configuration.optString("LOCATION", null);
      Matcher matcher = Pattern.compile("\\\\{2}([^\\\\/*?\"<>|\\s]+)(\\\\[^\\\\/:*?\"<>|]+)+\\\\?").matcher(backupDir);
      if (matcher.matches()) {
         String ipv6 = matcher.group(1);
         if (ipv6.contains(":") && (!ipv6.startsWith("[") || !ipv6.endsWith("]"))) {
            backupDir = backupDir.replace(ipv6, "[" + ipv6 + "]");
         }

         configuration.put("LOCATION", backupDir);
      }

      return configuration;
   }

   protected static JSONObject getDefaultTaskInput() throws Exception {
      String tableName = "Default_Task_Input";
      Long instanceID = getBackupInstanceID();
      Criteria criteria = new Criteria(Column.getColumn("Default_Task_Input", "INSTANCE_ID"), instanceID, 0);
      DataObject table = CommonUtil.getPersistence().get("Default_Task_Input", criteria);
      JSONObject backupConfigurationDetails = new JSONObject();
      if (!table.isEmpty()) {
         Iterator<?> itr = table.getRows("Default_Task_Input", criteria);

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            backupConfigurationDetails.put((String)row.get("VARIABLE_NAME"), row.get("VARIABLE_VALUE"));
         }
      }

      return backupConfigurationDetails;
   }

   public static void setDefaultTaskInput(JSONObject configuration) {
      try {
         Long instanceID = getBackupInstanceID();
         Iterator<?> iterator = configuration.keys();

         while (iterator.hasNext()) {
            String key = (String)iterator.next();
            DataObject symParamDO = CommonUtil.getPersistence().constructDataObject();
            Row symParamRow = new Row("Default_Task_Input");
            symParamRow.set("INSTANCE_ID", instanceID);
            symParamRow.set("VARIABLE_NAME", key);
            symParamRow.set("VARIABLE_VALUE", configuration.optString(key, null));
            symParamDO.addRow(symParamRow);
            CommonUtil.getPersistence().update(symParamDO);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }
   }

   public static JSONObject getValidBackupLocation(JSONObject backupConfigurationDetails) throws Exception {
      backupConfigurationDetails = BackupDBUtil.replaceBackupLocationRegex(backupConfigurationDetails);
      if (!BackupDBUtil.isValidBackupLocation(backupConfigurationDetails)) {
         String backupLocation = backupConfigurationDetails.optString("LOCATION", null);
         String allowDefaultLocationBackup = CommonUtil.getProductParamValue("ALLOW_DEFAULT_LOCATION_BACKUP") != null
            ? CommonUtil.getProductParamValue("ALLOW_DEFAULT_LOCATION_BACKUP")
            : "true";
         if (BackupDBUtil.isValidUNCPath(backupLocation) && !Boolean.valueOf(allowDefaultLocationBackup)) {
            logger.log(Level.INFO, "Unable to take Backup in location :: {0}", backupLocation);
            backupConfigurationDetails.remove("LOCATION");
         } else {
            getDefaultBackupLocation(backupConfigurationDetails);
         }
      }

      return backupConfigurationDetails;
   }

   private static JSONObject getDefaultBackupLocation(JSONObject backupConfigurationDetails) throws Exception {
      String backupLocation = new File(System.getProperty("server.home") + File.separator + "Backup").getCanonicalPath();
      backupConfigurationDetails.put("LOCATION", backupLocation);
      logger.log(Level.INFO, "Taking Backup in default location {0}", backupLocation);
      return backupConfigurationDetails;
   }

   private static String getErrorMessage(String errorMessage) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         if (errorMessage.contains("00000006")) {
            errorMessage = rb.getString("ads.admin.autobackup.savesettings.unsupportedversion");
         } else if (errorMessage.contains("00000011")) {
            errorMessage = rb.getString("ads.admin.autobackup.savesettings.connectionfailed");
         } else if (RestAPIUtil.isAuthorizationFailed(errorMessage)) {
            errorMessage = "ads.restapi.error.user_not_authorized";
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return errorMessage;
   }

   public static String checkPermissionAndAuthenticate(JSONObject configuration) {
      String status = "";

      try {
         String backupDir = configuration.optString("LOCATION", null);
         String touchFileName = "check_permission_" + System.currentTimeMillis();
         if (configuration.has("LOGON_NAME") && !configuration.optString("LOGON_NAME").isEmpty()) {
            String[] logonName = configuration.optString("LOGON_NAME").split("\\\\");
            String domainName = logonName.length > 1 ? logonName[0] : "";
            String username = logonName[logonName.length - 1];
            String password = configuration.optString("PASSWORD", null);
            String driveLetter = getNetworkDrive(backupDir);
            if (driveLetter.isEmpty()) {
               String[] command = new String[]{"net", "use", "*", backupDir, "/u:" + domainName + "\\" + username, password, "/p:no"};
               HashMap output = ProcessUtil.executeAndGetOutputAndExitCode(command);
               logger.log(Level.FINE, "Mapping network drive for share location:: " + output.get("messages"));
               int exitCode = (Integer)output.get("exitCode");
               if (exitCode != 0) {
                  String errorMessage = output.get("errorMessage").toString();
                  String[] errorValue = errorMessage.split(",");
                  String errorCode = errorValue[0].replaceAll("[^0-9]", "");
                  return getI18NKey(errorCode);
               }
            }
         }

         try {
            File shareFolder = new File(backupDir);
            File touchFile = new File(shareFolder, touchFileName);
            if (!shareFolder.exists()) {
               if (configuration.optBoolean("checkDirectoryExists")) {
                  return "ads.admin.autobackup.savesettings.invalidbackuplocation";
               }

               shareFolder.mkdirs();
            } else if (!shareFolder.canWrite()) {
               return "ads.admin.autobackup.savesettings.readwritepermissiondenied";
            }

            touchFile.createNewFile();
            if (touchFile.exists()) {
               touchFile.delete();
            }

            return status;
         } catch (IOException var15) {
            logger.log(Level.INFO, "Unable to access backup share location: ", (Throwable)var15);
            if (var15.getMessage().contains("The user name or password is incorrect")) {
               return "ads.admin.autobackup.savesettings.authenticationrequired";
            } else if (var15.getMessage().contains("The network path was not found")) {
               return "ads.admin.autobackup.savesettings.serverunavailable";
            } else {
               return var15.getMessage().contains("The network name cannot be found")
                  ? "ads.admin.autobackup.savesettings.invalidbackuplocation"
                  : "ads.admin.autobackup.savesettings.authenticationrequired";
            }
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, "", (Throwable)var16);
         return "ads.admin.autobackup.savesettings.invalidbackuplocation";
      }
   }

   private static String getI18NKey(String errorCode) {
      if (errorCode.equals("5")) {
         return "ads.admin.autobackup.savesettings.readwritepermissiondenied";
      } else if (errorCode.equals("53")) {
         return "ads.admin.autobackup.savesettings.serverunavailable";
      } else if (errorCode.equals("55")) {
         return "ads.admin.autobackup.savesettings.invalidbackuplocation";
      } else {
         return !errorCode.equals("1326") && !errorCode.equals("86")
            ? "ads.admin.autobackup.savesettings.authenticationrequired"
            : "ads.common.error.invalid_credential";
      }
   }

   protected static String getNetworkDrive(String share) {
      String result = "";

      try {
         result = BackupAPI.runWinCmd("net use");
         String[] lines = result.split(System.lineSeparator());
         StringBuilder drives = new StringBuilder();

         for (String line : lines) {
            if (line.contains(share) && line.contains(":")) {
               drives.append(line, line.indexOf(":") - 1, line.indexOf(":") + 1);
               drives.append(",");
            }
         }

         result = drives.toString();
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return result;
   }

   public static Long getBackupInstanceID() {
      Long scheduleID = getBackupScheduleID();
      Long instanceID = null;
      Row symParamRow = null;

      try {
         String tableName = "Task_Input";
         Criteria criteria = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleID, 0);
         DataObject symParamDO = CommonUtil.getPersistence().get("Task_Input", criteria);
         if (!symParamDO.isEmpty()) {
            symParamRow = symParamDO.getRow("Task_Input");
            instanceID = (Long)symParamRow.get("INSTANCE_ID");
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return instanceID;
   }

   private static Long getBackupScheduleID() {
      Long scheduleID = null;

      try {
         String tableName = "Schedule";
         Criteria criteria = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), "AutomaticDBBackupSchedule", 0);
         DataObject symParamDO = CommonUtil.getPersistence().get("Schedule", criteria);
         if (!symParamDO.isEmpty()) {
            Row symParamRow = symParamDO.getRow("Schedule");
            scheduleID = (Long)symParamRow.get("SCHEDULE_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return scheduleID;
   }

   public static String getMETrackDetails() {
      String details = "NA";
      String tableName = "ADSBackupConfigAudit";

      try {
         details = isEnabled() ? "true" : "false";
         JSONObject allProductAudit = new JSONObject();
         DataObject table = CommonUtil.getPersistence().get("ADSBackupConfigAudit", (Criteria)null);
         Iterator itr = table.getRows("ADSBackupConfigAudit");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            String productTagName = CommonUtil.getProductTagName((Long)row.get("PRODUCT_ID"));
            allProductAudit.put(productTagName, row.get("AUDIT_VALUE"));
         }

         if (allProductAudit.length() > 0) {
            details = allProductAudit.toString();
         }

         logger.log(Level.INFO, "Backup config audit: " + allProductAudit.toString());
      } catch (Exception var7) {
         logger.log(Level.INFO, "", var7.getMessage());
      }

      return details;
   }

   public static void setMETrackDetails(JSONObject params) {
      try {
         JSONObject auditDetails = new JSONObject();
         auditDetails.put("IS_ENABLED", params.optString("ENABLE_BACKUP", null));
         auditDetails.put("BACKUP_FREQUENCY", params.optString("REPEAT_FREQUENCY", null));
         String backupLocation = params.optString("LOCATION", null);
         auditDetails.put("LOCATION_TYPE", BackupDBUtil.isValidUNCPath(backupLocation) ? "Shared" : "Local");
         if (params.has("MAX_INCREMENTAL_BACKUP")) {
            auditDetails.put("MAX_INCREMENTAL_BACKUP", params.optString("MAX_INCREMENTAL_BACKUP", null));
         }

         if (params.has("DAYS_TO_OVERWRITE")) {
            JSONObject overwrite = new JSONObject();
            overwrite.put("type", "Days");
            overwrite.put("limit", params.optString("DAYS_TO_OVERWRITE", null));
            auditDetails.put("MAINTAIN_BACKUP", overwrite.toString());
         } else {
            auditDetails.put("MAINTAIN_BACKUP", params.optString("OVERWRITE", null));
         }

         Long productId = CommonUtil.getProductId(getProductName(params));
         String tableName = "ADSBackupConfigAudit";
         Criteria criteria = new Criteria(Column.getColumn("ADSBackupConfigAudit", "PRODUCT_ID"), productId, 0);
         DataObject table = CommonUtil.getPersistence().get("ADSBackupConfigAudit", criteria);
         if (table.isEmpty()) {
            Row row = new Row("ADSBackupConfigAudit");
            row.set("PRODUCT_ID", productId);
            row.set("AUDIT_VALUE", auditDetails.toString());
            table.addRow(row);
         } else {
            Row row = table.getFirstRow("ADSBackupConfigAudit");
            row.set("AUDIT_VALUE", auditDetails.toString());
            table.updateRow(row);
         }

         CommonUtil.getPersistence().update(table);
      } catch (Exception var8) {
         logger.log(Level.INFO, " ", (Throwable)var8);
      }
   }

   public static String getDBName() {
      return getPersistenceConfig("DBName");
   }

   public static String getPersistenceConfig(String configName) {
      String value = null;

      try {
         if (configParser == null) {
            String fileName = System.getProperty("server.home")
               + File.separator
               + "conf"
               + File.separator
               + "Persistence"
               + File.separator
               + "persistence-configurations.xml";
            configParser = new ConfigurationParser(fileName);
         }

         value = configParser.getConfigurationValue(configName);
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return value;
   }

   public static void doBackup(JSONObject data) {
      try {
         JSONObject backupConfigurationDetails = getDefaultTaskInput();
         if (!backupConfigurationDetails.has("LOCATION")) {
            return;
         }

         BackupAPI.backupDB(com.manageengine.ads.fw.common.util.JSONUtil.mergeJSON(data, backupConfigurationDetails, false));
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   public static void databaseBackupAudit(
      String actionType, String message, boolean isErrorAudit, String methodName, String resourceName, HttpServletRequest request
   ) {
      JSONObject auditData = new JSONObject();
      auditData.put("MODULE_NAME", "DATABASE_BACKUP");
      auditData.put("ACTION_TYPE", actionType);
      auditData.put("MESSAGE", message);
      auditData.put("IS_ERROR_AUDIT", isErrorAudit);
      auditData.put("METHOD_NAME", methodName);
      auditData.put("RESOURCE_NAME", resourceName);

      try {
         AuditInterface configAuditClass = ADSObjectBuilder.getInstance().getAuditImpl();
         configAuditClass.updateAuditDetails("DATABASE_BACKUP", request, auditData);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in databaseBackupAudit method: ", (Throwable)var8);
      }
   }
}
