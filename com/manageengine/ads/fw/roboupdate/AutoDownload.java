package com.manageengine.ads.fw.roboupdate;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.wrapper.WrapperHandler;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class AutoDownload implements Task {
   private Logger logger = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      JSONObject proxySettings = ProxyHandler.getProxySettings();
      JSONObject schedulerSettings = RoboUpdateHandler.getSchedulerSettings();
      String productName = CommonUtil.getProductName();

      try {
         if (BackupDBUtil.isDBSupported()
            && !HAHandler.isHAEnabled()
            && !RoboUpdateUtil.isPreviousUpgradeFailed(productName)
            && !FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
            this.logger.log(Level.INFO, "Executing AutoDownload Task......");
            ADSResourceBundle rb = I18N.getInstance().getBundle(Locale.getDefault());
            String updateMySelf = (String)schedulerSettings.get("UPDATE_MY_SELF");
            String notifyAdmin = (String)schedulerSettings.get("NOTIFY_ADMIN");
            RoboUpdateUtil.updateColumnsSelfProduct(productName, false, false);

            try {
               CheckPatchVersion checkPatchVersion = new CheckPatchVersion();
               checkPatchVersion.setProxy(proxySettings);
               boolean patchAvailableForDownload = checkPatchVersion.isPatchAvailableForDownload(productName);
               List<Properties> patchList = checkPatchVersion.getPatchList();
               if (patchAvailableForDownload) {
                  RoboUpdateUtil.updateIsPatchAvailable(productName, true);
                  Properties patchDetails = checkPatchVersion.getLatestPatchDetailsForDownload();
                  if (updateMySelf.equalsIgnoreCase("true")) {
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

                     if (allPatchesDownloaded) {
                        for (Properties patch : patchList) {
                           RoboUpdateUtil.addToDB(patch);
                        }

                        sendMail(rb.getString("ads.support.roboupdate.title"), rb.getString("ads.support.roboupdate.mail.patches_downloaded"));
                        System.setProperty("isRoboUpdateRunning", "true");
                        WrapperHandler.restartAndReturn();
                     } else {
                        sendMail(rb.getString("ads.support.robo_update.updatefailed.title"), rb.getString("ads.support.robo_update.autoupdatefailed.message"));
                     }
                  } else if (notifyAdmin.equalsIgnoreCase("true")) {
                     String statusMessage = RoboUpdateUtil.getNotifyAdminMessage(patchDetails, rb);
                     sendMail(rb.getString("ads.support.roboupdate.title"), statusMessage);
                  }
               } else if (checkPatchVersion.getLatestPatchDetails(true) != null && updateMySelf.equalsIgnoreCase("true")) {
                  this.logger.log(Level.INFO, "Restarting from AutoDownload for Patch Update");
                  sendMail(rb.getString("ads.support.roboupdate.title"), rb.getString("ads.support.roboupdate.mail.patches_downloaded"));
                  System.setProperty("isRoboUpdateRunning", "true");
                  WrapperHandler.restartAndReturn();
               } else {
                  RoboUpdateUtil.updateIsPatchAvailable(productName, false);
               }
            } catch (Exception var16) {
               RoboUpdateUtil.updateIsConnectionFailed(productName, true);
               this.logger.log(Level.INFO, "Error in automatic download");
               this.logger.log(Level.INFO, " ", (Throwable)var16);
            }
         }
      } catch (Exception var17) {
         this.logger.log(Level.INFO, " ", (Throwable)var17);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   public static void sendMail(String title, String message) {
      JSONObject mailSettings = MailHandler.getMailSettings();
      Logger logger = Logger.getLogger("ADSLogger");

      try {
         if (mailSettings != null && mailSettings.has("ADMIN_MAIL_ID")) {
            JSONObject settings = new JSONObject();
            settings.put("FROM_MAIL_ID", mailSettings.optString("FROM_MAIL_ID", null));
            settings.put("TO_ADDRESSES", mailSettings.optString("ADMIN_MAIL_ID", null));
            settings.put("SUBJECT", title);
            settings.put("MESSAGE", message);
            settings.put("ENABLE_HTML_FORMAT", true);
            MailAction.sendMail(settings);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }
   }
}
