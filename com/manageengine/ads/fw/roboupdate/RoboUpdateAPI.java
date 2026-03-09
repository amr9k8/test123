package com.manageengine.ads.fw.roboupdate;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.personalize.PersonalizeHandler;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.io.PrintWriter;
import java.text.MessageFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class RoboUpdateAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile RoboUpdateAPI instance = null;

   private RoboUpdateAPI() {
   }

   public static RoboUpdateAPI getInstance() {
      if (instance == null) {
         synchronized (RoboUpdateAPI.class) {
            if (instance == null) {
               instance = new RoboUpdateAPI();
            }
         }
      }

      return instance;
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject schedulerSettings = RoboUpdateHandler.getSchedulerSettings();
      JSONObject calendarSettings = RoboUpdateHandler.getCalendarSettings();
      JSONObject proxySetting = ProxyHandler.getProxySettings();
      HttpSession session = request.getSession();
      if (session.getAttribute("IS_PATCH_AVAILABLE") != null) {
         if ((Boolean)session.getAttribute("IS_PATCH_AVAILABLE")) {
            Properties patchDetails = (Properties)session.getAttribute("PATCH_DETAILS");
            String statusMessage = MessageFormat.format(rb.getString("ads.support.roboupdate.latest_version_available"), (String)patchDetails.get("BUILD_NO"));
            request.setAttribute("PATCH_STATUS", statusMessage);
         } else if (!(Boolean)session.getAttribute("IS_PATCH_AVAILABLE")) {
            request.setAttribute("PATCH_STATUS", rb.getString("ads.support.roboupdate.in_latest_version"));
         }
      }

      request.setAttribute("ROBOUPDATE_SCHEDULER_SETTINGS", schedulerSettings);
      request.setAttribute("ROBOUPDATE_CALENDAR_SETTINGS", calendarSettings);
      request.setAttribute("PROXY_SETTINGS", proxySetting);
      return "roboupdate";
   }

   public String checkVersion(HttpServletRequest request, HttpServletResponse response) {
      JSONObject patchStatus = null;

      try {
         CentralizedRoboUpdateUtil.CheckUpdateStatus updateStatus = new CentralizedRoboUpdateUtil.CheckUpdateStatus();
         updateStatus.start();

         try {
            patchStatus = RoboUpdateUtil.getPatchStatus(request);
         } catch (Exception var6) {
            patchStatus = new JSONObject();
            patchStatus.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
         }

         if (CommonUtil.isParentProduct() && CentralizedRoboUpdateUtil.isCentralizedRUFeatureEnabled(String.valueOf(CommonUtil.getProductId()))) {
            updateStatus.join();
            patchStatus.put("IS_ANY_UPDATE_IN_PROGRESS", updateStatus.getUpdateRunningStatus());
            patchStatus.put("IS_ANY_CHILD_SUPPORTS_CENTRALIZED_RU", updateStatus.isChildProductAvailable());
         }

         patchStatus.put("IS_UPDATE_AUDIT_AVAILABLE", RoboUpdateHandler.isRUMAuditAvailable());
         CommonUtil.setResponseText(response, patchStatus.toString());
      } catch (Exception var7) {
         CommonUtil.setResponseText(response, patchStatus.toString());
         logger.log(Level.INFO, "Error in checking for new patch from action class : " + var7.getMessage());
      }

      return null;
   }

   public String download(HttpServletRequest request, HttpServletResponse response) {
      JSONObject downloadStatus = null;

      try {
         if (CentralizedRoboUpdateUtil.isUpgradeProcessAllowed()) {
            CentralizedRoboUpdateUtil.isParentProductUpgrading.set(true);
            JSONObject queryParams = JSONUtil.convertRequestToJSON(request);
            HttpSession session = request.getSession(true);
            List<Properties> patchList = (List<Properties>)session.getAttribute("PATCH_LIST");
            downloadStatus = RoboUpdateUtil.downloadPPM(patchList);
            downloadStatus.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
            session.setAttribute("IS_DOWNLOAD_DONE", downloadStatus.getBoolean("IS_DOWNLOAD_DONE"));
            CommonUtil.setResponseText(response, downloadStatus.toString());
            if (downloadStatus.getBoolean("IS_DOWNLOAD_DONE") && queryParams.has("INSTALL_UPDATE") && queryParams.getBoolean("INSTALL_UPDATE")) {
               RoboUpdateUtil.restartServer();
            } else {
               CentralizedRoboUpdateUtil.isParentProductUpgrading.set(false);
            }
         } else {
            CommonUtil.setResponseText(response, new JSONObject().put("UPDATE_STATUS_FLAG", 1024L).toString());
         }
      } catch (Exception var8) {
         try {
            downloadStatus.put("IS_DOWNLOAD_DONE", false);
            CommonUtil.setResponseText(response, downloadStatus.toString());
         } catch (Exception var7) {
            var7.printStackTrace();
         }

         CentralizedRoboUpdateUtil.isParentProductUpgrading.set(false);
         logger.log(Level.INFO, " ", (Throwable)var8);
      }

      return null;
   }

   public String saveSchedulerSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONArray saveSchedulerStatus = RoboUpdateHandler.setSchedulerSettings(request);
      CommonUtil.setResponseText(response, saveSchedulerStatus.toString());
      return null;
   }

   public String saveUpdateScheduler(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject schedulerDetails = new JSONObject(request.getParameter("schedulerSettings").replaceAll("=", ":"));
         Properties schedulerSettings = new Properties();
         Iterator iterator = schedulerDetails.keys();

         while (iterator.hasNext()) {
            String key = (String)iterator.next();
            schedulerSettings.put(key, String.valueOf(schedulerDetails.get(key)));
         }

         String saveSchedulerStatus = RoboUpdateHandler.setUpdateSchedulerSettings(schedulerSettings);
         response.setContentType("text/html");
         PrintWriter out = response.getWriter();
         out.println(saveSchedulerStatus);
         out.flush();
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception during update", (Throwable)var8);
      }

      return null;
   }

   public String getUpdateDetails(HttpServletRequest request, HttpServletResponse response) {
      return this.getUpdateDetails(request, response, false);
   }

   public String getUpdateDetails(HttpServletRequest request, HttpServletResponse response, boolean mappingResult) {
      JSONObject dateFormat = PersonalizeHandler.getDateTimeFormat(request);
      JSONArray history = RoboUpdateHandler.getUpdateHistoryList(dateFormat);
      if (!mappingResult) {
         CommonUtil.setResponseText(response, history.toString());
      }

      request.setAttribute("RESPONSE", history.toString());
      return "result";
   }

   public String getUpdateHistory(HttpServletRequest request, HttpServletResponse response) {
      JSONArray updateHistory = RoboUpdateHandler.getAllUpdateHistory(request);
      request.setAttribute("UPDATE_HISTORY", updateHistory);
      if (request.getParameter("IS_EMBER") != null) {
         CommonUtil.setResponseText(response, updateHistory.toString());
      }

      return "updatehistory";
   }

   public String savePatchSession(HttpServletRequest request, HttpServletResponse response) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         String patchString = request.getParameter("patchString");
         String creatorURL = RoboUpdateUtil.getRUMParam();
         Properties patchDetails = null;
         CheckPatchVersion checkPatchVersion = new CheckPatchVersion();
         checkPatchVersion.updatePatchDetail(creatorURL, patchString);
         patchDetails = checkPatchVersion.getLatestPatchDetailsForDownload();
         List<Properties> patchList = checkPatchVersion.getPatchList();
         JSONObject patchStatus = new JSONObject();
         String statusMessage = null;
         if (patchDetails != null) {
            session.setAttribute("IS_PATCH_AVAILABLE", true);
            session.setAttribute("PATCH_DETAILS", patchDetails);
            session.setAttribute("PATCH_LIST", patchList);
            statusMessage = MessageFormat.format(rb.getString("ads.support.roboupdate.latest_version_available"), (String)patchDetails.get("BUILD_NO"));
            request.setAttribute("PATCH_STATUS", statusMessage);
            patchStatus.put("IS_PATCH_AVAILABLE", true);
            patchStatus.put("PATCH_STATUS", statusMessage);
            patchStatus.put("CURRENT_BUILD_NO", patchDetails.get("EXISTING_BUILD_NO"));
            patchStatus.put("BUILD_NO", patchDetails.get("BUILD_NO"));
            patchStatus.put("BASE_BUILD", patchDetails.get("BASE_BUILD"));
         } else {
            session.setAttribute("IS_PATCH_AVAILABLE", false);
            patchStatus.put("IS_PATCH_AVAILABLE", false);
            patchStatus.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
            if (checkPatchVersion.isDownloadCountExceeded()) {
               session.setAttribute("DOWNLOAD_COUNT_EXCEEDED_BUILD_NO", checkPatchVersion.downloadCountExceededBuildNo);
               patchStatus.put("IS_DOWNLOAD_COUNT_EXCEEDED", true);
               patchStatus.put(
                  "PATCH_STATUS",
                  MessageFormat.format(
                     rb.getString("ads.support.roboupdate.update_manually"),
                     checkPatchVersion.downloadCountExceededBuildNo,
                     rb.getString("ads.common.link.service_pack_link")
                  )
               );
            } else {
               patchStatus.put("PATCH_STATUS", rb.getString("ads.support.roboupdate.in_latest_version"));
            }
         }

         CommonUtil.setResponseText(response, patchStatus.toString());
      } catch (Exception var12) {
         logger.log(Level.INFO, " ", (Throwable)var12);
         logger.log(Level.INFO, "Error while saving patch details in session");
      }

      return null;
   }

   public String checkPopupNotifier(HttpServletRequest request, HttpServletResponse response) {
      String forwardPage = "popupNotifier";
      HttpSession session = request.getSession();
      Properties patchDetails = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         CheckPatchVersion checkPatchVersion = new CheckPatchVersion();
         boolean patchAvailable = false;
         if (session.getAttribute("IS_PATCH_AVAILABLE") == null) {
            patchAvailable = checkPatchVersion.isPatchAvailableForDownload(CommonUtil.getProductName());
            RoboUpdateUtil.updateIsPatchAvailable(CommonUtil.getProductName(), patchAvailable);
         }

         JSONObject isPatchAvaiableOrConnectionFailed = RoboUpdateUtil.isPatchAvaiableOrConnectionFailed(CommonUtil.getProductName());
         boolean isAdminUser = request.isUserInRole("Admin");
         boolean hidePopupNotifier = session.getAttribute("HIDE_POPUP_NOTIFIER") != null
            || !isAdminUser
            || HAHandler.isHAEnabled()
            || FeatureUtil.isFeatureConfigured("LOAD_BALANCING");
         if (session.getAttribute("IS_PATCH_AVAILABLE") != null
            && (Boolean)session.getAttribute("IS_PATCH_AVAILABLE")
            && !hidePopupNotifier
            && ((Boolean)isPatchAvaiableOrConnectionFailed.get("IS_PATCH_AVAILABLE") || (Boolean)isPatchAvaiableOrConnectionFailed.get("IS_CONNECTION_FAILED"))
            )
          {
            return forwardPage;
         }

         if (!hidePopupNotifier
            && ((Boolean)isPatchAvaiableOrConnectionFailed.get("IS_PATCH_AVAILABLE") || (Boolean)isPatchAvaiableOrConnectionFailed.get("IS_CONNECTION_FAILED"))
            )
          {
            JSONObject proxySettings = ProxyHandler.getProxySettings();
            checkPatchVersion.setProxy(proxySettings);

            try {
               if (patchAvailable) {
                  patchDetails = checkPatchVersion.getLatestPatchDetailsForDownload();
                  session.setAttribute("IS_PATCH_AVAILABLE", true);
                  session.setAttribute("PATCH_DETAILS", patchDetails);
                  session.setAttribute("PATCH_LIST", checkPatchVersion.getPatchList());
               } else if (checkPatchVersion.getLatestPatchDetails(true) != null) {
                  session.setAttribute("IS_DOWNLOAD_DONE", true);
               } else {
                  session.setAttribute("IS_PATCH_AVAILABLE", false);
                  forwardPage = null;
               }
            } catch (Exception var14) {
               request.setAttribute("ENABLE_CLIENT_SIDE_PROXY", true);
               logger.log(Level.INFO, " ", (Throwable)var14);
            }
         } else {
            forwardPage = null;
         }
      } catch (Exception var15) {
         session.setAttribute("IS_PATCH_AVAILABLE", false);
         logger.log(Level.INFO, "Exception in checkPopupNotifier :" + var15.getMessage());
      }

      return forwardPage;
   }

   public String closePopupNotifier(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      session.setAttribute("HIDE_POPUP_NOTIFIER", true);
      return null;
   }

   public String upgradeNow(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         if (CentralizedRoboUpdateUtil.isUpgradeProcessAllowed()) {
            CentralizedRoboUpdateUtil.isParentProductUpgrading.set(true);
            responseObject.put("UPDATE_STATUS_FLAG", 32L);
            CommonUtil.setResponseJSON(response, responseObject);
            RoboUpdateUtil.restartServer();
         } else {
            responseObject.put("UPDATE_STATUS_FLAG", 1024L);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in upgradeNow :" + var5.getMessage());
         responseObject.put("UPDATE_STATUS_FLAG", 1024L);
      }

      CommonUtil.setResponseJSON(response, responseObject);
      return null;
   }

   public String checkClientProxy(HttpServletRequest request, HttpServletResponse response) {
      return "clientsideproxy";
   }

   public String getRoboupdateDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject schedulerSettings = RoboUpdateHandler.getSchedulerSettings();
      JSONObject calendarSettings = RoboUpdateHandler.getCalendarSettings();
      JSONObject proxySetting = ProxyHandler.getProxySettings();
      HttpSession session = request.getSession();
      JSONObject updateDetails = new JSONObject();
      if (session.getAttribute("IS_PATCH_AVAILABLE") != null) {
         if ((Boolean)session.getAttribute("IS_PATCH_AVAILABLE")) {
            Properties patchDetails = (Properties)session.getAttribute("PATCH_DETAILS");
            String statusMessage = MessageFormat.format(rb.getString("ads.support.roboupdate.latest_version_available"), (String)patchDetails.get("BUILD_NO"));
            updateDetails.put("PATCH_STATUS", statusMessage);
         } else if (!(Boolean)session.getAttribute("IS_PATCH_AVAILABLE")
            && session.getAttribute("DOWNLOAD_COUNT_EXCEEDED_BUILD_NO") != null
            && !String.valueOf(session.getAttribute("DOWNLOAD_COUNT_EXCEEDED_BUILD_NO")).isEmpty()) {
            String statusMessage = MessageFormat.format(
               rb.getString("ads.support.roboupdate.update_manually"),
               String.valueOf(session.getAttribute("DOWNLOAD_COUNT_EXCEEDED_BUILD_NO")),
               rb.getString("ads.common.link.service_pack_link")
            );
            updateDetails.put("PATCH_STATUS", statusMessage);
            updateDetails.put("IS_DOWNLOAD_COUNT_EXCEEDED", true);
            updateDetails.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
         } else if (!(Boolean)session.getAttribute("IS_PATCH_AVAILABLE")) {
            updateDetails.put("PATCH_STATUS", rb.getString("ads.support.roboupdate.in_latest_version"));
         }
      }

      updateDetails.put("SCHEDULER_SETTINGS", schedulerSettings);
      updateDetails.put("CALENDAR_SETTINGS", calendarSettings);
      updateDetails.put("PROXY_SETTINGS", proxySetting);
      updateDetails.put("MAIL_CONFIG", MailHandler.isMailConfigured());
      CommonUtil.setResponseText(response, updateDetails.toString());
      return null;
   }

   public String getPatchDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      HttpSession session = request.getSession();
      JSONObject result = new JSONObject();
      checkDBSupported(result);
      Boolean isHAEnabled = HAHandler.isHAEnabled();
      result.put("IS_UPDATE_AUDIT_AVAILABLE", RoboUpdateHandler.isRUMAuditAvailable());
      result.put("IS_HA_ENABLED", isHAEnabled);
      result.put("CREATOR_URL", RoboUpdateUtil.getRUMParam());
      if (CommonUtil.isParentProduct() && CentralizedRoboUpdateUtil.isCentralizedRUFeatureEnabled(String.valueOf(CommonUtil.getProductId()))) {
         JSONObject childProductStatus = new JSONObject();
         new CentralizedRoboUpdateUtil.CheckUpdateStatus().updateRunningStatus(childProductStatus);
         result.put("IS_ANY_UPDATE_IN_PROGRESS", childProductStatus.optBoolean("IS_ANY_UPDATE_IN_PROGRESS"));
         result.put("IS_ANY_CHILD_SUPPORTS_CENTRALIZED_RU", childProductStatus.optBoolean("IS_ANY_CHILD_SUPPORTS_CENTRALIZED_RU"));
      }

      if (session.getAttribute("IS_PATCH_AVAILABLE") != null) {
         if ((Boolean)session.getAttribute("IS_PATCH_AVAILABLE")) {
            Boolean isDownloadDone = (Boolean)session.getAttribute("IS_DOWNLOAD_DONE");
            if (isDownloadDone != null && isDownloadDone) {
               result.put("IS_DOWNLOAD_DONE", isDownloadDone);
            } else {
               Properties patchDetails = (Properties)session.getAttribute("PATCH_DETAILS");
               String statusMessage = MessageFormat.format(
                  rb.getString("ads.support.roboupdate.latest_version_available"), (String)patchDetails.get("BUILD_NO")
               );
               result.put("PATCH_STATUS", statusMessage);
               result.put("IS_PATCH_AVAILABLE", true);
               result.put("BUILD_NO", patchDetails.get("BUILD_NO"));
               result.put("BASE_BUILD", patchDetails.get("BASE_BUILD"));
               result.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
            }
         } else if (!(Boolean)session.getAttribute("IS_PATCH_AVAILABLE")
            && session.getAttribute("DOWNLOAD_COUNT_EXCEEDED_BUILD_NO") != null
            && !String.valueOf(session.getAttribute("DOWNLOAD_COUNT_EXCEEDED_BUILD_NO")).isEmpty()) {
            String statusMessage = MessageFormat.format(
               rb.getString("ads.support.roboupdate.update_manually"),
               String.valueOf(session.getAttribute("DOWNLOAD_COUNT_EXCEEDED_BUILD_NO")),
               rb.getString("ads.common.link.service_pack_link")
            );
            result.put("PATCH_STATUS", statusMessage);
            result.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
            result.put("IS_DOWNLOAD_COUNT_EXCEEDED", true);
         } else if (!(Boolean)session.getAttribute("IS_PATCH_AVAILABLE")) {
            request.setAttribute("PATCH_STATUS", rb.getString("ads.support.roboupdate.in_latest_version"));
            result.put("IS_PATCH_AVAILABLE", false);
            result.put("PATCH_STATUS", rb.getString("ads.support.roboupdate.in_latest_version"));
         }
      }

      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String getPopupNotifierDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      HttpSession session = request.getSession();
      JSONObject result = new JSONObject();
      Properties patchDetails = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         result.put("CREATOR_URL", RoboUpdateUtil.getRUMParam());
         CheckPatchVersion checkPatchVersion = new CheckPatchVersion();
         boolean patchAvailable = false;
         if (session.getAttribute("IS_PATCH_AVAILABLE") == null) {
            patchAvailable = checkPatchVersion.isPatchAvailableForDownload(CommonUtil.getProductName());
            RoboUpdateUtil.updateIsPatchAvailable(CommonUtil.getProductName(), patchAvailable);
         }

         JSONObject isPatchAvaiableOrConnectionFailed = RoboUpdateUtil.isPatchAvaiableOrConnectionFailed(CommonUtil.getProductName());
         boolean isAdminUser = request.isUserInRole("Admin");
         boolean hidePopupNotifier = session.getAttribute("HIDE_POPUP_NOTIFIER") != null || !isAdminUser || HAHandler.isHAEnabled();
         if (session.getAttribute("IS_PATCH_AVAILABLE") != null
            && (Boolean)session.getAttribute("IS_PATCH_AVAILABLE")
            && !hidePopupNotifier
            && ((Boolean)isPatchAvaiableOrConnectionFailed.get("IS_PATCH_AVAILABLE") || (Boolean)isPatchAvaiableOrConnectionFailed.get("IS_CONNECTION_FAILED"))
            )
          {
            result.put("IS_PATCH_AVAILABLE", true);
         }

         if (!hidePopupNotifier
            && ((Boolean)isPatchAvaiableOrConnectionFailed.get("IS_PATCH_AVAILABLE") || (Boolean)isPatchAvaiableOrConnectionFailed.get("IS_CONNECTION_FAILED"))
            )
          {
            JSONObject proxySettings = ProxyHandler.getProxySettings();
            checkPatchVersion.setProxy(proxySettings);

            try {
               if (patchAvailable) {
                  patchDetails = checkPatchVersion.getLatestPatchDetailsForDownload();
                  session.setAttribute("IS_PATCH_AVAILABLE", true);
                  session.setAttribute("PATCH_DETAILS", patchDetails);
                  session.setAttribute("PATCH_LIST", checkPatchVersion.getPatchList());
                  result.put("IS_PATCH_AVAILABLE", true);
               } else if (checkPatchVersion.getLatestPatchDetails(true) != null) {
                  if (checkPatchVersion.isUpdatePending(Long.valueOf(CommonUtil.getBuildNumber()))) {
                     session.setAttribute("IS_RU_TRIED", true);
                  }

                  session.setAttribute("IS_DOWNLOAD_DONE", true);
               } else {
                  session.setAttribute("IS_PATCH_AVAILABLE", false);
                  result.put("IS_PATCH_AVAILABLE", false);
               }
            } catch (Exception var14) {
               result.put("ENABLE_CLIENT_SIDE_PROXY", true);
               logger.log(Level.INFO, " ", (Throwable)var14);
            }
         }

         checkDBSupported(result);
      } catch (Exception var15) {
         session.setAttribute("IS_PATCH_AVAILABLE", false);
         result.put("IS_PATCH_AVAILABLE", false);
         logger.log(Level.INFO, "Exception in checkPopupNotifier :" + var15.getMessage());
      }

      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   private static void checkDBSupported(JSONObject result) throws Exception {
      boolean isDBSupported = BackupDBUtil.isDBSupported();
      result.put("IS_DB_SUPPORTED", isDBSupported);
      if (!isDBSupported) {
         if (BackupDBUtil.getErrorKey().equals("ads.admin.autobackup.savesettings.dbversionnotsupported")) {
            result.put("eSTATUS", "ads.roboupdate.external_database.version_unsupported_message");
         } else {
            result.put("eSTATUS", "ads.roboupdate.external_database.unsupported_message");
         }
      }
   }

   public String getIntegratedProductsPatchDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject result = new JSONObject();
      JSONObject queryParams = JSONUtil.convertRequestToJSON(request);

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         if (queryParams.optBoolean("GET_UPGRADE_AUDIT")) {
            result = CentralizedRoboUpdateUtil.getUpgradeAudit(queryParams);
         } else if (queryParams.optBoolean("GET_PRODUCT_RUNNING_STATUS")) {
            result.put("CURRENT_BUILD_NO", CommonUtil.getBuildNumber());
            result.put("CENTRALIZED_ROBO_UPDATE_SUPPORTED", CentralizedRoboUpdateUtil.isCentralizedRUSupported());
            if (!CentralizedRoboUpdateUtil.patchDetailsCache.isEmpty()) {
               result.put("UPDATE_STATUS_FLAG", 16L);
            }
         } else {
            JSONArray patch = null;
            if (CommonUtil.isParentProduct()) {
               patch = CentralizedRoboUpdateUtil.getIntegratedProductsPatchDetails(rb);
               result.put("IS_ANY_UPDATE_IN_PROGRESS", CentralizedRoboUpdateUtil.checkPatchDetails(patch));
            } else {
               patch = CentralizedRoboUpdateUtil.getChildPatchDetails(request, queryParams, rb);
            }

            result.put("AVAILABLE_PATCH_DETAILS", patch);
         }

         CommonUtil.setResponseJSON(response, result);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception Occured ", (Throwable)var7);
      }

      return null;
   }

   public String performRoboUpdate(HttpServletRequest request, HttpServletResponse response) {
      JSONObject queryParams = JSONUtil.convertRequestToJSON(request);
      JSONObject result = null;

      try {
         if (CommonUtil.isParentProduct()) {
            result = CentralizedRoboUpdateUtil.getUpgradeStatus(queryParams);
         } else {
            result = CentralizedRoboUpdateUtil.performRoboUpdate(queryParams);
         }

         CommonUtil.setResponseJSON(response, result);
         if (result.optBoolean("RESTART_SERVER")) {
            RoboUpdateUtil.restartServer();
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception occured ", (Throwable)var6);
      }

      return null;
   }
}
