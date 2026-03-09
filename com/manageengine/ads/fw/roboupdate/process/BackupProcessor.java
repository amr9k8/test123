package com.manageengine.ads.fw.roboupdate.process;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.installer.InstanceConfig;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.db.backup.BackUpRestoreHandler;
import com.manageengine.ads.fw.roboupdate.RoboUpdateFileUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdateUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdater;
import com.manageengine.ads.fw.util.CommonUtil;
import com.zoho.tools.CertificateUtil;
import com.zoho.tools.util.FileUtil;
import com.zoho.tools.util.NetworkUtil;
import java.io.File;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.MessageFormat;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class BackupProcessor implements ProcessorInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");
   String userDir = System.getProperty("user.dir");
   int m = this.userDir.lastIndexOf("\\");
   String homeDir = this.userDir.substring(0, this.m);
   InstanceConfig instanceConfig = null;

   @Override
   public Properties preInstall(String version, String buildNo, String ppmLocation) {
      String oldCertURL = "https://www.manageengine.com/certificate/ppmsigner_publickey.crt";
      String newCertURL = "https://updates.manageengine.com/certificates/latest.crt";
      RoboUpdateUtil.initializeStandAloneInstance();
      RoboUpdateUtil.startDB();
      logger.log(Level.INFO, "BackupProcessor preInstall : " + version + " : " + buildNo + " : " + ppmLocation);
      this.downloadAndImportCertificate(oldCertURL);
      this.downloadAndImportCertificate(newCertURL);
      this.storeMailHandler();
      RoboUpdateUtil.stopDB();
      return new Properties();
   }

   public void storeMailHandler() {
      try {
         JSONObject mailSettings = RoboUpdateFileUtil.getMailSettingsFromFile();
         if (!mailSettings.has("MAIL_HANDLER")) {
            RoboUpdateFileUtil.setMailSettingsToFile();
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception while storeMailHandler : " + var2.getMessage(), (Throwable)var2);
      }
   }

   public void downloadAndImportCertificate(String address) {
      try {
         Path certTempDir = Paths.get(this.homeDir, "Patch", "certTempDir");
         Path certFileFilePath = Paths.get(certTempDir.toString(), "ppmsigner_publickey.crt");
         String certFile = certFileFilePath.toString();
         HttpURLConnection connection = null;

         try {
            if (Files.exists(certTempDir)) {
               FileUtil.deleteFiles(new String[]{certTempDir.toString()});
            }

            certTempDir.toFile().mkdirs();
            connection = ADSURLConnection.openADSURLConnectionWithProxy(new URL(address), true);
            logger.log(Level.INFO, "Going to download certificate with the URL : " + address);
            NetworkUtil.downloadFile(certFile, connection);
            logger.log(Level.INFO, "Certificate downloaded successfully");
         } catch (Exception var27) {
            logger.log(Level.SEVERE, "Exception occurred while downloading certificate from configured URL,", (Throwable)var27);
         } finally {
            if (connection != null) {
               connection.disconnect();
            }
         }

         try {
            if (Files.exists(certFileFilePath)) {
               CertificateUtil.importCertificate(certFile, this.homeDir + File.separator + "conf", this.getInstanceConfig().getKeyStorePassword());
            }
         } catch (Exception var25) {
            logger.log(Level.WARNING, "Exception while import keystore file", (Throwable)var25);
         } finally {
            try {
               FileUtil.deleteFiles(new String[]{certTempDir.toString()});
            } catch (IOException var24) {
               logger.log(
                  Level.INFO,
                  "Deletion of downloaded certificate {0} failed. The certificate could be held by some other process(es)",
                  certFileFilePath.toFile().getAbsolutePath()
               );
            }
         }
      } catch (Exception var29) {
         logger.log(Level.SEVERE, "Exception in downloadCertificate " + var29.getMessage(), (Throwable)var29);
      }
   }

   private InstanceConfig getInstanceConfig() {
      if (this.instanceConfig == null) {
         try {
            String instanceConfigPath = this.homeDir + File.separator + "conf" + File.separator + "um_instance.config";
            this.instanceConfig = UpdateManagerUtil.getInstanceConfig(instanceConfigPath);
         } catch (Exception var2) {
            logger.log(Level.SEVERE, "Problem while reading/generating instance config : " + var2.getMessage(), (Throwable)var2);
         }
      }

      return this.instanceConfig;
   }

   @Override
   public Properties install(JSONObject patchDetails, RoboUpdateInfoParser parser) {
      Properties prop = new Properties();

      try {
         String productBuildNo = CommonUtil.getBuildNumber();
         String folder = this.homeDir + System.getProperty("backUpDir");
         DisasterHandler.changeFNIfExists(folder, productBuildNo);
         String status = DisasterHandler.backupDB(folder, productBuildNo);
         prop.put("STATUS_MESSAGE", status);
         String isUpdated = "BACKUP SUCCESS".equalsIgnoreCase(status) ? "true" : "false";
         if (isUpdated.equals("false")) {
            ADSResourceBundle rb = RoboUpdater.getRUBundle(parser.getProcessInfo("BackUpRestore", "resourceBundleName"));
            RoboUpdater.sendMail(
               rb.getString("ads.support.robo_update.updatefailed.title"),
               MessageFormat.format(rb.getString("ads.support.robo_update.backupfailed.message"), patchDetails.optString("buildNo", null)),
               rb
            );
            prop.put("IS_RETRYABLE_FAILURE", "true");
         }

         RoboUpdateFileUtil.updateProcessAuditToFile(
            patchDetails.optString("productId", null),
            patchDetails.optString("buildNo", null),
            patchDetails.optString("version", null),
            isUpdated,
            status,
            "BackUpRestore",
            String.valueOf(new Date().getTime())
         );
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return prop;
   }

   @Override
   public Properties revert(JSONObject patchDetails, RoboUpdateInfoParser parser, Long processStatus) {
      Properties prop = new Properties();

      try {
         if (processStatus != 4L) {
            String productBuildNo = CommonUtil.getBuildNumber();
            String folder = this.homeDir + System.getProperty("backUpDir");
            String fileName = folder + "\\" + productBuildNo + BackUpRestoreHandler.archiveExtension;
            RoboUpdateProcessUtil.printMessage("fileName" + fileName);
            String status = DisasterHandler.restoreDB(fileName);
            prop.put("STATUS_MESSAGE", status);
            String isUpdated = "RESTORE SUCCESS".equalsIgnoreCase(status) ? "true" : "false";
            RoboUpdateFileUtil.updateProcessAuditToFile(
               patchDetails.optString("productId", null),
               patchDetails.optString("buildNo", null),
               patchDetails.optString("version", null),
               isUpdated,
               status,
               "RestoreDB",
               String.valueOf(new Date().getTime())
            );
         } else {
            String status = "BACKUP REVERT SUCCESS";
            prop.put("STATUS_MESSAGE", status);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return prop;
   }

   @Override
   public Properties postInstall(String version, String buildNo, String ppmLocation, boolean processStatus) {
      logger.log(Level.INFO, "BackupProcessor postInstall : " + version + " : " + buildNo + " : " + ppmLocation + " : " + processStatus);
      return new Properties();
   }
}
