package com.manageengine.adssp.client.support;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.roboupdate.CheckPatchVersion;
import com.manageengine.ads.fw.roboupdate.DownloadPatch;
import com.manageengine.ads.fw.roboupdate.RoboUpdateHandler;
import com.manageengine.ads.fw.roboupdate.RoboUpdateUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;

public class RoboUpdateServlet {
   private static volatile RoboUpdateServlet instance = null;

   public static RoboUpdateServlet getInstance() {
      if (instance == null) {
         synchronized (RoboUpdateServlet.class) {
            if (instance == null) {
               instance = new RoboUpdateServlet();
            }
         }
      }

      return instance;
   }

   private RoboUpdateServlet() {
   }

   public void getUpdateHistory(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONArray updateHistory = RoboUpdateHandler.getAllUpdateHistory(request);
         updateHistory.getJSONObject(0).put("IS_BUNDLED_DB", DBUtil.isBundledDB());
         updateHistory.getJSONObject(0).put("IS_HA_ENABLED", HAHandler.isHAEnabled());
         CommonUtil.setResponseJSON(response, updateHistory.toString());
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public void saveSchedulerSettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONArray saveSchedulerStatus = RoboUpdateHandler.setSchedulerSettings(request);
         CommonUtil.setResponseJSON(response, saveSchedulerStatus.toString());
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public void getPatchDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         JSONObject result = new JSONObject();
         result.put("IS_BUNDLED_DB", DBUtil.isBundledDB());
         result.put("IS_HA_ENABLED", HAHandler.isHAEnabled());
         result.put("CREATOR_URL", RoboUpdateUtil.getRUMParam());
         Boolean isPatchAvailable = session.getAttribute("IS_PATCH_AVAILABLE") != null ? (Boolean)session.getAttribute("IS_PATCH_AVAILABLE") : false;
         Boolean isDownloadDone = isPatchAvailable && session.getAttribute("IS_DOWNLOAD_DONE") != null && (Boolean)session.getAttribute("IS_DOWNLOAD_DONE");
         String patchStatusMessage = rb.getString("ads.support.roboupdate.in_latest_version");
         if (isPatchAvailable && !isDownloadDone) {
            Properties patchDetails = (Properties)session.getAttribute("PATCH_DETAILS");
            patchStatusMessage = MessageFormat.format(
               rb.getString("ads.support.roboupdate.latest_version_available"),
               (String)patchDetails.get("EXISTING_VERSION"),
               (String)patchDetails.get("EXISTING_BUILD_NO"),
               (String)patchDetails.get("PRODUCT_VERSION"),
               (String)patchDetails.get("BUILD_NO")
            );
            result.put("EXISTING_BUILD_NO", patchDetails.get("EXISTING_BUILD_NO"));
            result.put("BUILD_NO", patchDetails.get("BUILD_NO"));
         }

         result.put("IS_DOWNLOAD_DONE", isDownloadDone);
         result.put("PATCH_STATUS", patchStatusMessage);
         result.put("IS_PATCH_AVAILABLE", isPatchAvailable);
         CommonUtil.setResponseJSON(response, result.toString());
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public void checkVersion(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      JSONObject proxySettings = ProxyHandler.getProxySettings();
      CheckPatchVersion checkPatchVersion = new CheckPatchVersion();
      checkPatchVersion.setProxy(proxySettings);
      Properties patchDetails = null;
      String productName = CommonUtil.getProductName();
      JSONObject patchStatus = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);

         try {
            if (!RoboUpdateUtil.isPreviousUpgradeFailed(productName)) {
               boolean patchAvailable = checkPatchVersion.isPatchAvailableForDownload(CommonUtil.getProductName());
               if (patchAvailable) {
                  patchDetails = checkPatchVersion.getLatestPatchDetailsForDownload();
                  List<Properties> patchList = checkPatchVersion.getPatchList();
                  session.setAttribute("IS_PATCH_AVAILABLE", true);
                  session.setAttribute("PATCH_DETAILS", patchDetails);
                  session.setAttribute("PATCH_LIST", patchList);
                  patchStatus.put("IS_PATCH_AVAILABLE", true);
                  String statusMessage = MessageFormat.format(
                     rb.getString("ads.support.roboupdate.latest_version_available"),
                     (String)patchDetails.get("EXISTING_VERSION"),
                     (String)patchDetails.get("EXISTING_BUILD_NO"),
                     (String)patchDetails.get("PRODUCT_VERSION"),
                     (String)patchDetails.get("BUILD_NO")
                  );
                  patchStatus.put("PATCH_STATUS", statusMessage);
                  patchStatus.put("EXISTING_BUILD_NO", patchDetails.get("EXISTING_BUILD_NO"));
                  patchStatus.put("BUILD_NO", patchDetails.get("BUILD_NO"));
                  response.getWriter().write(patchStatus.toString());
               } else if (checkPatchVersion.getLatestPatchDetails() != null) {
                  patchStatus.put("IS_DOWNLOAD_DONE", true);
                  session.setAttribute("IS_DOWNLOAD_DONE", true);
                  response.getWriter().write(patchStatus.toString());
               } else {
                  session.setAttribute("IS_PATCH_AVAILABLE", false);
                  patchStatus.put("IS_PATCH_AVAILABLE", false);
                  patchStatus.put("PATCH_STATUS", rb.getString("ads.support.roboupdate.in_latest_version"));
                  response.getWriter().write(patchStatus.toString());
               }
            } else {
               patchStatus.put("IS_PREVIOUS_UPGRADE_FAILED", true);
               JSONObject failedUpdateDetail = RoboUpdateUtil.getFailedUpdateDetails(productName);
               patchStatus.put("buildNo", failedUpdateDetail.optString("BUILD_NO", null));
               response.getWriter().write(patchStatus.toString());
            }
         } catch (Exception var13) {
            response.getWriter().write(new JSONObject().put("eSTATUS", "ENABLE_CLIENT_SIDE_PROXY_ERROR").toString());
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public void savePatchSession(HttpServletRequest request, HttpServletResponse response) {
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
            statusMessage = MessageFormat.format(
               rb.getString("ads.support.roboupdate.latest_version_available"),
               (String)patchDetails.get("EXISTING_VERSION"),
               (String)patchDetails.get("EXISTING_BUILD_NO"),
               (String)patchDetails.get("PRODUCT_VERSION"),
               (String)patchDetails.get("BUILD_NO")
            );
            request.setAttribute("PATCH_STATUS", statusMessage);
            patchStatus.put("IS_PATCH_AVAILABLE", true);
            patchStatus.put("PATCH_STATUS", statusMessage);
            patchStatus.put("EXISTING_BUILD_NO", patchDetails.get("EXISTING_BUILD_NO"));
            patchStatus.put("BUILD_NO", patchDetails.get("BUILD_NO"));
         } else {
            session.setAttribute("IS_PATCH_AVAILABLE", false);
            patchStatus.put("IS_PATCH_AVAILABLE", false);
            patchStatus.put("PATCH_STATUS", rb.getString("ads.support.roboupdate.in_latest_version"));
         }

         response.getWriter().write(patchStatus.toString());
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public void download(HttpServletRequest request, HttpServletResponse response) {
      JSONObject downloadStatus = new JSONObject();

      try {
         JSONObject proxySettings = ProxyHandler.getProxySettings();
         HttpSession session = request.getSession(true);
         List<Properties> patchList = (List<Properties>)session.getAttribute("PATCH_LIST");
         List<DownloadPatch> downloadPatchList = new ArrayList<>();

         for (Properties patch : patchList) {
            DownloadPatch downloadPatch = new DownloadPatch(patch);
            downloadPatch.setProxy(proxySettings);
            downloadPatch.start();
            downloadPatchList.add(downloadPatch);
         }

         boolean allPatchesDownloaded = true;

         for (DownloadPatch downloadPatch : downloadPatchList) {
            downloadPatch.join();
            if (!downloadPatch.getDownloadStatus()) {
               allPatchesDownloaded = false;
            }
         }

         if (!allPatchesDownloaded) {
            downloadStatus.put("IS_DOWNLOAD_DONE", false);
            session.setAttribute("IS_DOWNLOAD_DONE", false);
         } else {
            for (Properties patch : patchList) {
               RoboUpdateUtil.addToDB(patch);
            }

            downloadStatus.put("IS_DOWNLOAD_DONE", true);
            session.setAttribute("IS_DOWNLOAD_DONE", true);
         }

         response.getWriter().write(downloadStatus.toString());
      } catch (Exception var12) {
         try {
            downloadStatus.put("IS_DOWNLOAD_DONE", false);
            response.getWriter().write(downloadStatus.toString());
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }
   }

   public void upgradeNow(HttpServletRequest request, HttpServletResponse response) {
      System.setProperty("isRoboUpdateRunning", "true");
      WrapperManager.restartAndReturn();
   }
}
