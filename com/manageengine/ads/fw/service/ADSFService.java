package com.manageengine.ads.fw.service;

import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.service.Service;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.compliance.common.ComplianceUtil;
import com.manageengine.ads.fw.db.CustomDBHandler;
import com.manageengine.ads.fw.db.backup.AutoBackupHandler;
import com.manageengine.ads.fw.db.changedb.ChangeDBMigrationAlert;
import com.manageengine.ads.fw.db.changedb.ChangeDBServer;
import com.manageengine.ads.fw.db.restore.RestoreDBHandler;
import com.manageengine.ads.fw.dbsync.DBSyncFilter;
import com.manageengine.ads.fw.dbsync.DBSyncListener;
import com.manageengine.ads.fw.dbsync.DBSyncLogHandler;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.dbsync.Publisher;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.incident.imworkflow.IMUtil;
import com.manageengine.ads.fw.instanotification.InstaNotificationUtil;
import com.manageengine.ads.fw.onpremise.alarm.DownTimeAlarm;
import com.manageengine.ads.fw.onpremise.alarm.ServerUpTimeAlarm;
import com.manageengine.ads.fw.onpremise.filetamperdetection.FileTamperDetectionUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.onpremise.util.ProcessUtil;
import com.manageengine.ads.fw.productsettings.ConnectionHandler;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.roboupdate.CentralizedRoboUpdateUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdateFileUtil;
import com.manageengine.ads.fw.security.SecretHandler;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.IntegrationUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.startup.actions.SingleShutDown;
import com.manageengine.ads.startup.actions.SingleStartUp;
import com.manageengine.ads.startup.util.RegistryUtil;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.tanukisoftware.wrapper.WrapperManager;

public class ADSFService implements Service {
   private static Logger out = Logger.getLogger("ADSLogger");

   public void create(DataObject dataObject) throws Exception {
      if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
         ClusterUtil.setSchedulerStatus();
      }

      ReverseProxyHandler.setReverseProxyMaxLineLength();
   }

   public void start() throws Exception {
      try {
         boolean isProductUpgraded = CommonUtil.isProductUpgraded(true);
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         if (dataProvider.isColdStart()) {
            this.updateCustomDBChanges(true);
            if (this.isRegenerateADSSecretKeysEnabled()) {
               JSONObject logConfiguration = DBSyncModulesContainer.getLogFileConfiguration();
               File dataFolder = new File(logConfiguration.optString("LOG_FILE_PATH", null));
               FileUtil.deleteDir(dataFolder);
               dataProvider.regenerateADSSecretKeys();
            }
         } else if (isProductUpgraded) {
            dataProvider.regenerateADSSecretKeys(new String[]{"RU_ENCRYPT_DECRYPT", "DOWNTIME_NOTIFY_ENCRYPT_DECRYPT"}, true);
         }

         DownTimeAlarm.storeConfig();
         if (!CommonUtil.isParentProduct() && CommonUtil.isProductIntegrated()) {
            DownTimeAlarm.notifyDowntime(CommonUtil.getParentAppName(), false);
         }

         IntegrationUtil.restoreProductIntegration();
         ProductUniqueSeqGenerator.rePopulateProductSeqNumber();
         CommonUtil.storeProductDetails(true);
         System.setProperty("IS_PRODUCT_DETAILS_POPULATED", "true");
         if (dataProvider.isColdStart()) {
            if (CommonUtil.isParentProduct()) {
               IntegrationUtil.discoverLocalProducts();
            } else {
               IntegrationUtil.notifyLocalHostIntegration();
            }
         }

         Messenger.subscribe("PersistenceTopic", new DBSyncListener(), true, new DBSyncFilter());
         DBSyncLogHandler.initializeFilePath();
         DBSynchronizer synchronizer = new DBSynchronizer();
         if (FeatureUtil.isFeatureEnabled("FW_PRODUCT_ACCESS_HOSTS_SYNC")) {
            ProductAccessHostHandler.updateRealTimeProductHosts();
            ProductAccessHostHandler.syncProductHostDetails();
         }

         if (isProductUpgraded) {
            RoboUpdateFileUtil.cleanUpPPMFiles();
            this.updateCustomDBChanges(false);
            synchronizer.synchronize(true);
         } else {
            synchronizer.synchronize();
         }

         RoboUpdateFileUtil.movePatchStatusFromFile();
         RoboUpdateFileUtil.moveRUMAuditFromFile();
         ChangeDBServer.removeReInitializeFile(false);
         this.removeChangeDBLockFile();
         HAHandler.restoreHASetup();
         if (dataProvider.isColdStart()) {
            out.log(Level.INFO, "Cold Start Verification");
            InstaNotificationUtil.setNotficationScheduleState();
         }

         String isInternetDenied = CommonUtil.getProductParamValue("DENY_INTERNET_ACCESS");
         isInternetDenied = isInternetDenied == null ? "false" : isInternetDenied;
         System.setProperty("DENY_INTERNET_ACCESS", String.valueOf(isInternetDenied));
         if (FeatureUtil.isFeatureEnabled("PRODUCT_FILE_TAMPER_DETECTION")) {
            if (HAHandler.isHAEnabled() && "true".equalsIgnoreCase(CommonUtil.getProductParamValue("SHUTDOWN_FOS_SERVER"))) {
               CommonUtil.setProductParamValue("SHUTDOWN_FOS_SERVER", "false");
               System.setProperty("skipSingleShutdown", "true");
               WrapperManager.stop(1);
            }

            FileTamperDetectionUtil.instantScan();
         }

         Thread serviceThread = new Thread(new Runnable() {
            @Override
            public void run() {
               ADSFService.this.asynchronousServiceOperations();
            }
         });
         serviceThread.start();
         if (FeatureUtil.isFeatureEnabled("INCIDENT_WORKFLOW")) {
            IMUtil.stopIncidentWorkflows();
         }

         this.startClustering();
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }
   }

   private void startClustering() {
      try {
         if (FeatureUtil.isFeatureEnabled("LOAD_BALANCING")) {
            if (ClusterUtil.isClusteringEnabled()) {
               ClusterHandler.startClustering();
            } else if (ClusterUtil.isFirstRestartAfterClusterRemoval()) {
               DBSynchronizer.syncWithSubscribers();
               ClusterUtil.setFirstRestartAfterClusterRemoval("false");
            }
         }
      } catch (Exception var2) {
         out.log(Level.INFO, "", (Throwable)var2);
      }
   }

   public void stop() {
      StartupUtil.setProductDetails("PRODUCT_STATUS", "STOPPED");
      boolean isRoboUpdateRunning = Boolean.parseBoolean(System.getProperty("isRoboUpdateRunning"));
      boolean isRUPatchDownloaded = Boolean.parseBoolean(System.getProperty("isRUPatchDownloaded"));
      boolean skipDownTimeAlarm = Boolean.parseBoolean(System.getProperty("skipDownTimeAlarm", "false"));
      if (CommonUtil.getProductParamValue("SKIP_DOWNTIME_ALARM") != null) {
         skipDownTimeAlarm = Boolean.parseBoolean(CommonUtil.getProductParamValue("SKIP_DOWNTIME_ALARM"));
         CommonUtil.removeProductParam(CommonUtil.getProductId(), "SKIP_DOWNTIME_ALARM");
      }

      if (!skipDownTimeAlarm && !isRoboUpdateRunning) {
         out.log(Level.INFO, "Downtime Alarm Raised from Framework");
         DownTimeAlarm.triggerMail();
         DownTimeAlarm.triggerSMS();
      }

      if (!CommonUtil.isParentProduct() && CommonUtil.isProductIntegrated()) {
         DownTimeAlarm.notifyDowntime(CommonUtil.getParentAppName(), true);
      }

      String singleShutdown = CommonUtil.getProductParamValue("ENABLE_SINGLE_SHUTDOWN");
      boolean skipSingleShutdown = Boolean.parseBoolean(System.getProperty("skipSingleShutdown", "false"));
      if (System.getProperty("isRoboUpdateRunning") != null) {
         isRoboUpdateRunning = System.getProperty("isRoboUpdateRunning").equalsIgnoreCase("true");
      }

      this.notifyConnectionSettings();
      if ("true".equalsIgnoreCase(singleShutdown) && !isRoboUpdateRunning && !HAHandler.isHAEnabled(CommonUtil.getProductName()) && !skipSingleShutdown) {
         JSONArray productList = JumpToHandler.getProductAttribute(true, "TAG_NAME", true);
         JSONArray productDetails = JumpToHandler.getProductsGUID(productList);
         if (productDetails != null && productDetails.length() > 0) {
            SingleShutDown.stopIntegratedProducts(productDetails.toString());
         }
      }

      if (isRoboUpdateRunning || isRUPatchDownloaded) {
         out.log(Level.INFO, "Downtime : Going to save mail settings in file for RoboUpdate");
         RoboUpdateFileUtil.prepareFilesForUpdate();
      }

      try {
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
            ClusterHandler.stopClustering();
         }
      } catch (Exception var8) {
         out.log(Level.SEVERE, "", (Throwable)var8);
      }
   }

   public void destroy() {
   }

   public void asynchronousServiceOperations() {
      try {
         this.deleteChangeDBProps();
         ChangeDBMigrationAlert.triggerMigrationMail();
         ChangeDBMigrationAlert.deleteMigrationFile();
         Boolean skipServerupAlarm = false;
         if (CommonUtil.getProductParamValue("SKIP_SERVER_UP_ALARM") != null) {
            skipServerupAlarm = Boolean.parseBoolean(CommonUtil.getProductParamValue("SKIP_SERVER_UP_ALARM"));
            CommonUtil.removeProductParam(CommonUtil.getProductId(), "SKIP_SERVER_UP_ALARM");
         }

         if (!skipServerupAlarm) {
            ServerUpTimeAlarm.triggerMail();
            ServerUpTimeAlarm.triggerSMS();
         }

         if (CommonUtil.isParentProduct()) {
            CentralizedRoboUpdateUtil.changeStatusToAbort();
         }

         AutoBackupHandler backuphandler = new AutoBackupHandler();
         AutoBackupHandler.removeFailedBackup();
         String singleStartup = CommonUtil.getProductParamValue("ENABLE_SINGLE_STARTUP");
         if ("true".equalsIgnoreCase(singleStartup) && HAHandler.isMasterServer()) {
            JSONArray productList = JumpToHandler.getProductAttributes(true, Arrays.asList("TAG_NAME", "SHOW_SPLASHSCREEN"));
            JSONArray productDetails = JumpToHandler.getProductsGUID(productList);
            if (productDetails != null && productDetails.length() > 0) {
               SingleStartUp.startIntegratedProducts(productDetails.toString());
            }
         }

         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         boolean isColdStart = dataProvider.isColdStart();
         String productGUID = CommonUtil.getProductInfoDetails(CommonUtil.getProductId(), "GUID");
         String installationType = null;

         try {
            installationType = RegistryUtil.getRegValue(productGUID, "PRODUCT_INSTALL_TYPE");
         } catch (Exception var11) {
            out.log(Level.INFO, "Exception in RegistryUtil.getRegValue  : ", (Throwable)var11);
         }

         boolean isSingleExeColdStart = isColdStart && installationType != null && installationType.trim().equals("SINGLE_EXE");
         if (isSingleExeColdStart) {
            String singleExeStartProductCommand = CommonUtil.getProductParamValue("SINGLE_EXE_START_PRODUCT_COMMAND");
            if (singleExeStartProductCommand != null) {
               this.startRequestedServer(singleExeStartProductCommand);
            }
         }

         SecretHandler.removeADSSecretKeysNonUVHValues();
         this.notifyConnectionSettingsOnStartup();
         if (FeatureUtil.isFeatureEnabled("DB_RESTORE")) {
            RestoreDBHandler.checkLastRestoreStatus();
         }

         SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
         if (sslImpl.isSSLEnabled() && sslImpl.isKeystoreMacroRemoved()) {
            String keystorePass = sslImpl.getKeystorePass();
            if (!sslImpl.getMaskedKeystorePass().equals(keystorePass)) {
               sslImpl.initalize(null, keystorePass, null, null);
               sslImpl.setKeystoreMacro();
               sslImpl.setEncryptedKeystorePass();
               sslImpl.setKeystoreEncryptionStatus(true);
               sslImpl.setKeystoreMacroRemoveStatus(false);
            }
         }

         File serviceFile = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "wrapper.service");
         if (serviceFile.exists()) {
            FileUtil.deleteFile(serviceFile);
         }

         if (FeatureUtil.isFeatureEnabled("SECURITY_POSTURE")) {
            ComplianceUtil.changeRunAnalysisStatusOnStartUp();
         }
      } catch (Exception var12) {
         out.log(Level.INFO, "Exception in ADSServiceThread  : ", (Throwable)var12);
      }
   }

   private void startRequestedServer(String productStartupCommand) {
      ProcessUtil.execute(true, productStartupCommand, "-c");
   }

   private void notifyConnectionSettingsOnStartup() {
      try {
         if (CommonUtil.isParentProduct() && "true".equalsIgnoreCase(CommonUtil.getProductParamValue("ENABLE_NOTIFY_CONNECTION_CHANGE"))) {
            String notifyOnStartup = CommonUtil.getProductParamValue("NOTIFY_CONNECTION_CHANGE_ON_STARTUP");
            if ("true".equalsIgnoreCase(notifyOnStartup)) {
               try {
                  out.log(Level.INFO, "Publishing parent port/protocol changes to child products");
                  Publisher publisher = DBSyncModulesContainer.getPublisher();
                  JSONObject connectionDetails = SSLHandler.getConnectionDetails();
                  String productName = CommonUtil.getProductName();
                  publisher.createRow("ProductSync", 2);
                  publisher.addColumn("ProductId", productName, productName);
                  publisher.addColumn("Port", connectionDetails.optString("HTTPS_PORT"), connectionDetails.optString("HTTP_PORT"));
                  publisher.addColumn("Protocol", "HTTPS", "http");
                  publisher.addRowtoEvent();
                  JSONObject toBePublishedEvent = publisher != null ? publisher.getEventToPublish() : null;
                  DBSyncLogHandler.addEvent(toBePublishedEvent);
                  CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "NOTIFY_CONNECTION_CHANGE_ON_STARTUP", "false");
                  DBSynchronizer.syncWithSubscribers();
               } catch (Exception var6) {
                  out.log(Level.INFO, "Error occurred while publishing parent port/protocol changes to child products", (Throwable)var6);
               }
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "", var7.getMessage());
      }
   }

   private void notifyConnectionSettings() {
      try {
         String notifyConnectionChange = CommonUtil.getProductParamValue("NOTIFY_CONNECTION_CHANGE");
         if (notifyConnectionChange != null && notifyConnectionChange.equals("true")) {
            ConnectionHandler.notifyConnectionSettings();
            CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "NOTIFY_CONNECTION_CHANGE", "false");
         }
      } catch (Exception var2) {
         out.log(Level.INFO, "Exception in ADSService:updateSessionExpiry:" + var2.getMessage());
      }
   }

   private void deleteChangeDBProps() {
      try {
         String fileName = System.getProperty("server.home") + File.separator + "bin" + File.separator + "ChangeDB.properties";
         File file = new File(fileName);
         file.delete();
      } catch (Exception var3) {
         out.log(Level.INFO, "Error in deleteChangeDBProps", var3.getMessage());
      }
   }

   private boolean isRegenerateADSSecretKeysEnabled() {
      String isEnabled = CommonUtil.getProductParamValue("IS_REGENERATE_ADSSECRETKEYS_ENABLED", "false");
      return Boolean.parseBoolean(isEnabled);
   }

   private void removeChangeDBLockFile() {
      File lockfile = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "changeDB.lock");
      if (lockfile.exists()) {
         lockfile.delete();
      }
   }

   private void updateCustomDBChanges(boolean isColdStart) {
      try {
         CustomDBHandler.updateCustomDBChanges(isColdStart);
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in updateCustomDBChanges() ", var3.getMessage());
      }
   }
}
