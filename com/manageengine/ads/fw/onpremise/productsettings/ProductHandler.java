package com.manageengine.ads.fw.onpremise.productsettings;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.logging.LoggerUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.manageengine.ads.fw.appspane.AppsPaneHandler;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.notifications.impl.FreeSpaceNotifier;
import com.manageengine.ads.fw.onpremise.logretention.LogRetentionHandler;
import com.manageengine.ads.fw.ssl.SSLImpl;
import com.manageengine.ads.fw.sso.cookie.SSOutHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.me.tools.zcutil.METrack;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class ProductHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static JSONObject getSettings(HttpServletRequest request) {
      JSONObject productSettings = null;

      try {
         productSettings = new JSONObject();
         DataObject sharefolderDO = CommonUtil.getPersistence().get("ADSProductSettings", (Criteria)null);
         Row sfrow = sharefolderDO.getFirstRow("ADSProductSettings");

         for (String col : sfrow.getColumns()) {
            productSettings.put(col, String.valueOf(sfrow.get(col)));
         }

         String singleStartupShutdown = CommonUtil.getProductParamValue("ENABLE_SINGLE_SHUTDOWN");
         productSettings.put("ENABLE_SINGLE_SHUTDOWN", singleStartupShutdown);
         productSettings.put("DISK_SPACE_ALERT", FreeSpaceNotifier.getTreshold());
         productSettings.put("KEYSTORE_ENCRYPTION", new SSLImpl().isKeystoreEncryptionEnabled());
         productSettings.put("ENABLE_LOG_RETENTION", CommonUtil.getProductParamValue("ENABLE_LOG_RETENTION"));
         productSettings.put("LOG_RETENTION_PERIOD", LogRetentionHandler.getLogRetentionPeriod());
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return productSettings;
   }

   public static JSONObject updateSettings(HttpServletRequest request) {
      JSONObject result = new JSONObject();

      try {
         result.put("STATUS", "ads.admin.product_settings.successful_updated");
         JSONObject existingProductSettings = getSettings(null);
         String oldLogSettings = (String)existingProductSettings.get("LOG_LEVEL");
         if (!oldLogSettings.equalsIgnoreCase(request.getParameter("LOG_LEVEL"))) {
            updateLoggerSettings(request);
         }

         String oldSessionTime = (String)existingProductSettings.get("SESSION_EXPIRY_TIME");
         if (!oldSessionTime.equalsIgnoreCase(request.getParameter("SESSION_EXPIRY_TIME"))) {
            new XMLHandler("web.xml").updateSessionSettings(request);
         }

         String oldMeTrack = (String)existingProductSettings.get("ENABLE_METRACK");
         if (!oldMeTrack.equalsIgnoreCase(request.getParameter("ENABLE_METRACK"))) {
            updateMeTrack(request);
         }

         FreeSpaceNotifier.updateDiskSpaceConfiguration(Long.parseLong(request.getParameter("DISK_SPACE_ALERT")));
         DataObject symParamDO = CommonUtil.getPersistence().get("ADSProductSettings", (Criteria)null);
         if (!symParamDO.isEmpty()) {
            Row symParamRow = symParamDO.getFirstRow("ADSProductSettings");

            for (String col : symParamRow.getColumns()) {
               if (request.getParameter(col) != null) {
                  symParamRow.set(col, MetaDataUtil.convert(request.getParameter(col), symParamRow.getColumnType(col)));
               }
            }

            symParamDO.updateRow(symParamRow);
            CommonUtil.getPersistence().update(symParamDO);
         }

         String singleShutdown = request.getParameter("ENABLE_SINGLE_SHUTDOWN");
         Long productId = CommonUtil.getProductId();
         CommonUtil.setProductParamValue(productId.toString(), "ENABLE_SINGLE_SHUTDOWN", singleShutdown);
         String logRetention = request.getParameter("ENABLE_LOG_RETENTION");
         if (existingProductSettings.optBoolean("ENABLE_LOG_RETENTION") != Boolean.parseBoolean(logRetention)) {
            LogRetentionHandler.enableDisableSchedule(Boolean.parseBoolean(logRetention));
         }

         if (Boolean.parseBoolean(logRetention)) {
            int logRetentionPeriod = Integer.parseInt(request.getParameter("LOG_RETENTION_PERIOD"));
            if (existingProductSettings.optInt("LOG_RETENTION_PERIOD") != logRetentionPeriod) {
               if (logRetentionPeriod < 1 || logRetentionPeriod > 365) {
                  result.put("STATUS", "ads.admin.product_settings.invalid_log_retention_period");
                  return result;
               }

               int retentionPeriod = logRetentionPeriod * 24;
               LogRetentionHandler.updateLogRetentionPeriod(String.valueOf(retentionPeriod));
            }
         }

         String isSingleSignOutEnabled = request.getParameter("ENABLE_SINGLE_SIGNOUT");
         boolean singleSignOutEnabled = isSingleSignOutEnabled.equalsIgnoreCase("true");
         boolean showSingleSignOn = CommonUtil.getProductParamValue("SHOW_SINGLE_SIGNON") != null
            && CommonUtil.getProductParamValue("SHOW_SINGLE_SIGNON").equalsIgnoreCase("true");
         String isSingleConsoleEnabled = request.getParameter("ENABLE_SINGLE_CONSOLE");
         String isSingleConsoleEnabledFromdb = "true".equalsIgnoreCase(CommonUtil.getCentralizedSettings("SINGLE_CONSOLE")) ? "true" : "false";
         String isCustomSSOEnabled = "";
         String isCustomSSOEnabledFromdb = "";
         if (showSingleSignOn) {
            isCustomSSOEnabled = request.getParameter("ENABLE_SINGLE_SIGNON");
            isCustomSSOEnabledFromdb = "true".equalsIgnoreCase(CommonUtil.getCentralizedSettings("CUSTOM_SSO")) ? "true" : "false";
         }

         boolean ssOutSaved = false;
         boolean consoleSaved = false;
         boolean ssoSaved = false;
         if (singleSignOutEnabled != SSOutHandler.isSSOutEnabled()) {
            if (!SSOutHandler.saveSSOut("SINGLE_SIGNOUT", isSingleSignOutEnabled)) {
               result.put("STATUS", "ads.admin.product_settings.single_sign_out_not_updated");
               return result;
            }

            ssOutSaved = true;
         }

         if (!isSingleConsoleEnabledFromdb.equalsIgnoreCase(isSingleConsoleEnabled)) {
            if (!AppsPaneHandler.saveSingleConsole(isSingleConsoleEnabled)) {
               result.put("STATUS", "ads.admin.product_settings.single_console_not_updated");
               return result;
            }

            consoleSaved = true;
         }

         if (showSingleSignOn && !isCustomSSOEnabledFromdb.equalsIgnoreCase(isCustomSSOEnabled)) {
            if (!CommonUtil.setCentralizedSettings("CUSTOM_SSO", isCustomSSOEnabled)) {
               result.put("STATUS", "ads.admin.product_settings.single_sign_on_not_updated");
               return result;
            }

            ssoSaved = true;
         }

         if (ssOutSaved || consoleSaved || ssoSaved) {
            JSONArray syncResult = DBSynchronizer.syncWithSubscribers(new JSONObject());
            JSONArray failedDetails = new JSONArray();

            for (int i = 0; i < syncResult.length(); i++) {
               JSONObject syncstatus = syncResult.getJSONObject(i);
               if (syncstatus.has("EXCEPTION")) {
                  failedDetails.put(syncstatus);
               }
            }

            JSONArray filteredArray = new JSONArray();

            for (int ix = 0; ix < failedDetails.length(); ix++) {
               JSONObject obj = failedDetails.getJSONObject(ix);
               long productIdValue = (Long)CommonUtil.getADSProductDetails("DISPLAY_NAME", obj.getString("PRODUCT_NAME")).get("PRODUCT_ID");
               if (CommonUtil.isProductActivated(productIdValue)) {
                  filteredArray.put(failedDetails.get(ix));
               }
            }

            if (filteredArray.length() > 0) {
               if (consoleSaved && ssOutSaved && ssoSaved) {
                  result.put("STATUS", "ads.admin.product_settings.single_sign_out_and_single_console_sync_failure");
               } else {
                  result.put("STATUS", "ads.admin.product_settings.sync_failure");
               }

               result.put("SYNC_STATUS", filteredArray);
            }
         }
      } catch (Exception var27) {
         var27.printStackTrace();
      }

      return result;
   }

   public static void updateLoggerSettings(HttpServletRequest request) {
      logger.log(Level.INFO, "changing the logger level");
      List loggerNames = new ArrayList();
      loggerNames.add("ADSLogger");
      loggerNames.add("ADSLayoutLogger");
      loggerNames.add("ADSDBSyncLogger");
      String logLevel = request.getParameter("LOG_LEVEL").equalsIgnoreCase("DEBUG") ? "ALL" : "INFO";

      try {
         logger.log(Level.INFO, "LoggerNames are: " + loggerNames);
         logger.log(Level.ALL, "LoggerNames are: " + loggerNames);
         if (loggerNames != null) {
            Level l = Level.parse(logLevel);
            int lsize = loggerNames.size();

            for (int i = 0; i < lsize; i++) {
               String loggerName = (String)loggerNames.get(i);
               LoggerUtil.setLoggerLevel(loggerName, l, true);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Error while setting the log level");
         var7.printStackTrace();
      }
   }

   public static void updateMeTrack(HttpServletRequest request) {
      boolean enableMeTrack = request.getParameter("ENABLE_METRACK").equalsIgnoreCase("true");

      try {
         long sIDMETrack = PersistenceUtil.getIDByNameForSchedule("METrack");
         CommonUtil.enableDisableScheduler(sIDMETrack, enableMeTrack);
         if (enableMeTrack) {
            METrack.enable();
         } else {
            METrack.disable();
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
