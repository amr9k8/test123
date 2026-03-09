package com.manageengine.ads.fw.db.backup;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.personalize.PersonalizeHandler;
import com.manageengine.ads.fw.roboupdate.RoboUpdateHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import java.lang.reflect.Method;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringEscapeUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AutoBackupAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile AutoBackupAPI instance = null;
   private String dbName = CommonUtil.getDBServerName();

   private AutoBackupAPI() {
   }

   public static AutoBackupAPI getInstance() {
      if (instance == null) {
         synchronized (AutoBackupAPI.class) {
            if (instance == null) {
               instance = new AutoBackupAPI();
            }
         }
      }

      return instance;
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      JSONObject autoBackupSchedulerSettings = AutoBackupHandler.getSchedulerSettings();
      JSONObject autoBackupCalendarSettings = AutoBackupHandler.getCalendarSettings();
      JSONObject roboUpdateSchedulerSettings = RoboUpdateHandler.getSchedulerSettings();
      JSONObject roboUpdateCalendarSettings = RoboUpdateHandler.getCalendarSettings();
      request.setAttribute("ROBOUPDATE_SCHEDULER_SETTINGS", roboUpdateSchedulerSettings);
      request.setAttribute("ROBOUPDATE_CALENDAR_SETTINGS", roboUpdateCalendarSettings);
      request.setAttribute("AUTOBACKUP_SCHEDULER_SETTINGS", autoBackupSchedulerSettings);
      request.setAttribute("AUTOBACKUP_CALENDAR_SETTINGS", autoBackupCalendarSettings);
      return "autobackup";
   }

   public String getBackupSettings(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject autoBackupSettings = new JSONObject();
      autoBackupSettings.put("SCHEDULER_SETTINGS", AutoBackupHandler.getSchedulerSettings());
      autoBackupSettings.put("CALENDAR_SETTINGS", AutoBackupHandler.getCalendarSettings());
      CommonUtil.setResponseJSON(response, autoBackupSettings.toString());
      return null;
   }

   public String getBackupDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject history = AutoBackupHandler.getBackupHistory();
      CommonUtil.setResponseJSON(response, history.toString());
      return null;
   }

   public String getBackupHistory(HttpServletRequest request, HttpServletResponse response) {
      try {
         String tagName = request.getParameter("TAG_NAME") != null ? request.getParameter("TAG_NAME") : "";
         JSONObject dateFormat = PersonalizeHandler.getDateTimeFormat(request);
         Locale locale = I18NUtil.getLocale(request);
         dateFormat.put("LOCALE", locale);
         if (tagName.isEmpty()) {
            JSONArray backupHistory = AutoBackupHandler.getAllBackupHistory(dateFormat);
            CommonUtil.setResponseText(response, backupHistory.toString());
         } else {
            JSONObject backupHistory = AutoBackupHandler.getBackupHistory(tagName, dateFormat);
            CommonUtil.setResponseText(response, backupHistory.toString());
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
      }

      return null;
   }

   public String saveSchedulerSettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = parseAndDecode(request);

         try {
            if (params.has("PASSWORD")) {
               params.put("PASSWORD", StringEscapeUtils.unescapeHtml4(params.getString("PASSWORD")));
            }
         } catch (Exception var8) {
            logger.log(Level.INFO, " ", (Throwable)var8);
         }

         if (!FileUtil.isValidFilePath(params.getString("LOCATION"))) {
            logger.log(Level.INFO, "Invalid location for backup.");
            throw new Exception("ads.admin.autobackup.savesettings.invalidbackuplocation");
         }

         AutoBackupHandler.preValidateBackupSettingParams(params);
         if (params.has("BACKUP_DB_ARCHIVE_PASSWORD")) {
            String backupArchivePassword = params.optString("BACKUP_DB_ARCHIVE_PASSWORD");
            if (!backupArchivePassword.trim().isEmpty() && backupArchivePassword.length() >= 8) {
               Class passwordProvider = Class.forName(BackUpRestoreHandler.getPasswordProvider());
               Object passwordProviderObj = passwordProvider.newInstance();
               Method passwordProviderMethod = passwordProvider.getMethod("setPassword", String.class);
               passwordProviderMethod.invoke(passwordProviderObj, backupArchivePassword);
            }
         }

         JSONArray saveSchedulerStatus = AutoBackupHandler.saveSchedulerSettings(params);
         boolean success = saveSchedulerStatus.length() > 0
            && saveSchedulerStatus.getJSONObject(0).has("STATUS")
            && saveSchedulerStatus.getJSONObject(0).getBoolean("STATUS");
         if (success && CommonUtil.isParentProduct()) {
            AutoBackupHandler.setMETrackDetails(params);
         }

         CommonUtil.setResponseText(response, saveSchedulerStatus.toString());
         if (success) {
            if (!params.getBoolean("ENABLE_BACKUP")) {
               AutoBackupHandler.databaseBackupAudit("DISABLED", "DB Backup disabled", false, "SaveBackupSettings", this.dbName, request);
            } else {
               AutoBackupHandler.databaseBackupAudit("UPDATED", "DB Backup updated", false, "SaveBackupSettings", this.dbName, request);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
         AutoBackupHandler.databaseBackupAudit("ERROR", var9.toString(), true, "SaveBackupSettingsError", this.dbName, request);
         CommonUtil.setResponseText(response, new JSONObject().put("eSTATUS", var9.getMessage()).toString());
      }

      return null;
   }

   private static JSONObject parseAndDecode(HttpServletRequest request) throws Exception {
      JSONObject params = JSONUtil.convertRequestToJSON(request);
      if (params.has("IS_EMBER")) {
         String backupLocation = URLDecoder.decode(params.optString("LOCATION", null), "UTF-8");
         params.put("LOCATION", backupLocation);
      }

      ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
      String maskDir = dataProvider.unmaskInstallationDir(params.optString("LOCATION"));
      params.put("LOCATION", maskDir);
      return params;
   }

   public String saveBackupScheduler(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject configurationSettings = new JSONObject(request.getParameter("configurationSettings"));
         JSONObject schedulerDetails = new JSONObject(request.getParameter("schedulerSettings"));
         Properties schedulerSettings = JSONUtil.getProperties(schedulerDetails);
         String saveSchedulerStatus = AutoBackupHandler.setBackupSchedulerSettings(configurationSettings, schedulerSettings);
         CommonUtil.setResponseText(response, saveSchedulerStatus);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception during save backup scheduler settings", (Throwable)var7);
      }

      return null;
   }

   public String backupNow(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseText = new JSONObject();

      try {
         Long productId = CommonUtil.getProductId(AutoBackupHandler.getProductName(parseAndDecode(request)));
         if (BackupDBUtil.isDBBackupTaskIsRunning(productId)) {
            responseText.put("eSTATUS", "ads.admin.autobackup.status.already_backup_running");
            throw new Exception("ads.admin.autobackup.status.already_backup_running");
         }

         JSONObject params = parseAndDecode(request);
         AutoBackupHandler.preValidateBackupSettingParams(params);
         String status = this.backupNow(params);
         responseText = this.getStatus(status);
         AutoBackupHandler.databaseBackupAudit("STARTED", "DB Backup started", false, "BackupNow", this.dbName, request);
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
         AutoBackupHandler.databaseBackupAudit("ERROR", var7.toString(), true, "BackupNowError", this.dbName, request);
      }

      CommonUtil.setResponseText(response, responseText.toString());
      return null;
   }

   public String doBackup(HttpServletRequest request, HttpServletResponse response) {
      try {
         if (!BackupDBUtil.isDBSupported()) {
            AutoBackupHandler.disableAutoBackup();
            CommonUtil.setResponseText(response, BackupDBUtil.getErrorKey());
            return null;
         }

         Long productId = CommonUtil.getProductId(AutoBackupHandler.getProductName(parseAndDecode(request)));
         if (BackupDBUtil.isDBBackupTaskIsRunning(productId)) {
            throw new Exception("ads.admin.autobackup.status.already_backup_running");
         }

         JSONObject configuration = new JSONObject(request.getParameter("Configuration"));
         attachPassword(configuration);
         if (!BackupDBUtil.isValidBackupLocation(configuration)) {
            CommonUtil.setResponseText(response, BackupDBUtil.getErrorKey());
            return null;
         }

         AutoBackupHandler.preValidateBackupSettingParams(configuration);
         BackupAPI.backupDB(configuration);
         CommonUtil.setResponseText(response, "");
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception during backup", (Throwable)var5);
      }

      return null;
   }

   private JSONObject getStatus(String statusMessage) {
      JSONObject status = new JSONObject();

      try {
         if (statusMessage != null) {
            if (statusMessage.equals("success")) {
               status.put("sSTATUS", "ads.admin.autobackup.backupnow.status");
            } else {
               status.put("eSTATUS", statusMessage);
            }
         }
      } catch (JSONException var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return status;
   }

   private String backupNow(JSONObject params) {
      JSONObject configuration = AutoBackupHandler.getBackupConfigurationDetails(params);
      String productName = AutoBackupHandler.getProductName(params);
      return this.backupDB(productName, configuration);
   }

   private String backupDB(String productName, JSONObject configuration) {
      try {
         if (CommonUtil.isSameProduct(productName)) {
            if (!BackupDBUtil.isDBSupported()) {
               AutoBackupHandler.disableAutoBackup();
               return BackupDBUtil.getErrorKey();
            } else {
               attachPassword(configuration);
               if (!BackupDBUtil.isValidBackupLocation(configuration)) {
                  return BackupDBUtil.getErrorKey();
               } else {
                  BackupAPI.backupDB(configuration);
                  return "success";
               }
            }
         } else {
            long productID = CommonUtil.getProductId(productName);
            Properties params = new Properties();
            params.put("Configuration", URLEncoder.encode(configuration.toString(), "UTF-8"));
            RestAPI api = new RestAPI();
            api.execute(productID, "DOBACKUP", params);
            return api.getResponseText() != null && api.getResponseText().isEmpty() ? "success" : api.getResponseText();
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Error during pre&post backup process", (Throwable)var7);
         return null;
      }
   }

   private static void attachPassword(JSONObject configuration) throws JSONException {
      if (configuration.has("LOGON_NAME")) {
         JSONObject schedulerSettings = JSONUtil.getTableFirstRowASJSON("ADSBackupDB", null);
         configuration.put("PASSWORD", schedulerSettings.optString("PASSWORD", ""));
      }
   }
}
