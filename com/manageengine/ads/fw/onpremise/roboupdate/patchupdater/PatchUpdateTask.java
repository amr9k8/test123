package com.manageengine.ads.fw.onpremise.roboupdate.patchupdater;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.api.CreatorV2API;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.proxy.ProxyHandler;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.roboupdate.RoboUpdateDownloader;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.onpremise.wrapper.WrapperHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.CreatorCriteriaUtil;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.json.JSONObject;

public class PatchUpdateTask implements Task {
   private Logger logger = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      this.logger.log(Level.INFO, "Executing PatchUpdateTask Task......");
      JSONObject proxySettings = ProxyHandler.getProxySettings();
      String productName = CommonUtil.getProductName();
      if (!HAHandler.isHAEnabled()) {
         try {
            this.logger.log(Level.INFO, "Patch(Fix) Update Scheduler");
            ADSResourceBundle rb = I18N.getInstance().getBundle(Locale.getDefault());
            String creatorURL = PatchUpdateUtil.getPUMParam();
            String patchString = CreatorV2API.processURL(creatorURL, "GET");
            List<Properties> patchListFromCreator = null;
            if (patchString != null) {
               patchListFromCreator = PatchUpdateUtil.parsePUMCreatorList(creatorURL, patchString);
            } else {
               this.logger.log(Level.INFO, "Patch String is null");
            }

            if (patchListFromCreator != null && patchListFromCreator.size() > 0) {
               Properties prop = patchListFromCreator.get(0);
               long maxCount = Long.parseLong(prop.getProperty("DOWNLOAD_LIMIT"));
               long downloadedCount = Long.parseLong(prop.getProperty("DOWNLOADED_COUNT"));
               String isLicensedUser = "false";
               if (CreatorCriteriaUtil.isLicensedUser()) {
                  maxCount = Long.parseLong(prop.getProperty("CX_DOWNLOAD_LIMIT"));
                  downloadedCount = Long.parseLong(prop.getProperty("CX_DOWNLOADED_COUNT"));
                  isLicensedUser = "true";
               }

               prop.setProperty("IS_LICENSED_USER", isLicensedUser);
               if (maxCount == 0L || downloadedCount < maxCount) {
                  String path = File.separator + "Patch" + File.separator + "Patchupdate";
                  prop.setProperty("PATCH_LOCATION", path);
                  RoboUpdateDownloader downloadPatch = new RoboUpdateDownloader(prop);
                  downloadPatch.setProxy(proxySettings);
                  downloadPatch.start();
                  downloadPatch.join();
                  if (downloadPatch.getDownloadStatus()) {
                     PatchUpdateUtil.updateDownloadedPatchCount(prop);
                     String homeDir = System.getProperty("server.home");
                     File file = new File(homeDir + path);
                     String filePath = downloadPatch.getFilePath();
                     FileUtil.unZip(filePath, homeDir + path);
                     this.logger.log(Level.INFO, "Gonna remove exising files");
                     File fixesDir = new File(homeDir + File.separator + "fixes");
                     if (fixesDir.exists()) {
                        FileUtils.cleanDirectory(fixesDir);
                     }

                     this.logger.log(Level.INFO, "Gonna copy files");
                     copyFiles(file, fixesDir);
                     this.logger.log(Level.INFO, "Going to delete Patchupdate folder");
                     FileUtils.deleteDirectory(file);
                     PatchUpdateUtil.addPatchDetailsToDB(prop);
                     String message = "";

                     try {
                        String description = String.valueOf(prop.get("FIXES"));
                        if (!description.equals("")) {
                           MessageFormat.format(rb.getString("ads.support.roboupdate.patch_update.mail.patches_downloaded_with_description"), description);
                        } else {
                           rb.getString("ads.support.roboupdate.patch_update.mail.patches_downloaded");
                        }
                     } catch (Exception var22) {
                        this.logger.log(Level.INFO, "Exception while parsing message. Setting default value");
                        message = rb.getString("ads.support.roboupdate.patch_update.mail.patches_downloaded");
                     }

                     if (!PatchUpdateUtil.isInstantPatchingDisabled()) {
                        prop.setProperty("IS_APPLIED", "true");
                        PatchUpdateUtil.updatePatchAudit(prop);
                        this.logger.log(Level.INFO, "Fixes have been downloaded. Restarting product to apply the fixes");
                        WrapperHandler.skipNotificationAndRestart();
                     } else {
                        prop.setProperty("IS_APPLIED", "false");
                        PatchUpdateUtil.updatePatchAudit(prop);
                        this.logger.log(Level.INFO, "Fixes have been downloaded and it will applied on next restart");
                     }
                  }
               }
            }
         } catch (Exception var23) {
            this.logger.log(Level.INFO, "Error occured while trying to download and applying Patch file : " + var23);
            var23.printStackTrace();
         }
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

   public static void copyFiles(File sourceDir, File destDir) throws IOException {
      if (!destDir.exists()) {
         destDir.mkdir();
      }

      File[] children = sourceDir.listFiles();

      for (File sourceChild : children) {
         String name = sourceChild.getName();
         File destChild = new File(destDir, name);
         if (sourceChild.isDirectory()) {
            copyFiles(sourceChild, destDir);
         } else if (name.endsWith(".fjar") || name.endsWith(".wjar") || name.endsWith(".jar")) {
            FileUtils.copyFile(sourceChild, destChild);
         }
      }
   }
}
