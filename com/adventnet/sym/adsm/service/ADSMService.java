package com.adventnet.sym.adsm.service;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.adapter.postgres.PostgresConfUtil;
import com.adventnet.db.adapter.postgres.PostgresConfUtil.HBAFields;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.service.Service;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.metracker.METrackHandler;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseManager;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.adventnet.sym.adsm.start.StartADSM;
import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.i18n.translation.TranslationUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.roboupdate.RoboUpdateUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.ads.fw.util.BonitasUpload;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.IntegrationHandler;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.api.idmf.IDMCAPDataProviderImpl;
import com.manageengine.adssp.server.clustering.ClusterChangeListener;
import com.manageengine.adssp.server.common.FileAttachmentHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainOperations;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.audit.MFAAuditConstants.MigrationProcessStatus;
import com.manageengine.adssp.server.security.SecurityAlertDataHandlerImpl;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.passwordsync.SSPSelfServiceQueueHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.me.tools.zcutil.METrack;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.owasp.esapi.ESAPI;
import org.owasp.esapi.reference.DefaultSecurityConfiguration;

public class ADSMService implements Service {
   private Logger logger = null;

   public ADSMService() {
      this.logger = Logger.getLogger(ADSMService.class.getName());
   }

   public void create(DataObject dobj) {
      this.logger.log(Level.INFO, "Creating ADSM Service... ");
   }

   public void destroy() {
      this.logger.log(Level.INFO, "Destroying ADSM Service...");
   }

   public void start() throws Exception {
      AuthUtil.ENCODING_FORMAT = System.getProperty("file.encoding");
      this.logger.log(Level.INFO, "Starting ADSSP Service...");
      this.logger.log(Level.INFO, "System File Encoding ...." + System.getProperty("file.encoding"));
      DomainHandler.startDomainDiscovery(true);
      Properties lang = ADSMPersUtil.getLanguageSettings();
      if (lang.isEmpty()) {
         this.logger.log(Level.INFO, "Starts Getting Default language settings...");
         ADSMPersUtil.changeLanguageSettings(null);
      }

      String serverHome = new File(System.getProperty("server.home")).getAbsoluteFile().getParentFile().getParent();
      String confDir = serverHome + File.separator + "conf";

      try {
         File updateJarFile = new File(serverHome + File.separator + "update.jar");
         if (updateJarFile.exists() && updateJarFile.delete()) {
            this.logger.log(Level.INFO, "UpdateJar File Deleted successfully");
         }
      } catch (Exception var12) {
         this.logger.log(Level.INFO, "UpdateJar File Deletion failed");
      }

      try {
         this.initESAPIProperties();
         this.logger.log(Level.INFO, "ESAPI.properties Intialized Successfully");
      } catch (Exception var11) {
         this.logger.log(Level.INFO, "ESAPI.properties Intialization failed");
      }

      this.logger.log(Level.INFO, "Starting METrack service from :: " + serverHome);
      METrack me = new METrack(confDir, serverHome, "mickeylite", null, null, true, METrackHandler.getProxySettings());
      Thread metrack = new Thread(me);
      metrack.start();
      if (!ClusterUtil.isClusteringEnabled() && !HAHandler.isHAEnabled() || HAHandler.isMasterServer() || ClusterUtil.isPrimaryNode()) {
         this.backupMssqlDatabaseMasterKey();
      }

      String productName = CommonUtil.getProductName();
      if (RoboUpdateUtil.isPreviousUpgradeFailed(productName)) {
         JSONObject failedDetails = RoboUpdateUtil.getFailedUpdateDetails(productName);
         if (failedDetails.has("BUILD_NO") && !BonitasUpload.isLogsUploaded(failedDetails.getLong("BUILD_NO"))) {
            METrack.ZCScheduler(METrackHandler.getProxySettings());
         }
      }

      ServerUtil.setSystemProxySettings();
      AgentSchedulerUtil.populateASCustomValues();
      String migrationStatus = ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_STATE");
      if (!StringUtil.isEmpty(migrationStatus) && MigrationProcessStatus.STARTED.getStatusMessage().equalsIgnoreCase(migrationStatus)) {
         this.logger.log(Level.INFO, "Migration Process has Resumed. ");
         MigrationProcessStatus migrationProcessStatus = MFAAudit.startMigration();
         this.logger.log(Level.INFO, "Migration Resumed Status is : " + migrationProcessStatus.getStatusMessage());
      }

      MFAAudit.cleanupIDVFMigrationValues();
      this.removeOldJRE();
      com.adventnet.sym.adsm.common.server.util.CommonUtil.generateQrForSettingsConfiguration();
      File samlPrivateKey = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "samlprivate.key");
      File samlPrivateKey256 = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "samlprivate256.key");
      if (samlPrivateKey.exists() && samlPrivateKey256.exists()) {
         this.logger.log(Level.INFO, "SAML Certificates are already generated for SSO");
      } else if (SAMLIDPUtil.generateSAMLCertificates().equals("success")) {
         this.logger.log(Level.INFO, "SAML Certificates generated successfully for SSO");
      } else {
         this.logger.log(Level.INFO, "SAML Certificates generation failed");
      }

      SAMLIDPUtil.generateSPEncCertificate();
      if (HAHandler.isHAEnabled()) {
         ExecutorService hACallbackThread = Executors.newFixedThreadPool(1);
         hACallbackThread.execute(new Runnable() {
            @Override
            public void run() {
               try {
                  HAHandler.hALicenseInvokeThread.awaitTermination(10L, TimeUnit.SECONDS);
                  LicenseManager.getInstance().resetValues();
               } catch (Exception var2) {
                  ADSMService.this.logger.log(Level.SEVERE, "Exception :: ", var2.getMessage());
               }
            }
         });
      }

      this.handleCryptTagChanges();
      this.handleTrustRecords();
      FileAttachmentHandler.cleanUpBufferTableEntries();
      if (ClusterUtil.isClusteringEnabled()) {
         Messenger.subscribe("CLUSTER_NEW_NODES_JOINED", new ClusterChangeListener(), true, null);
      }

      if (PersistenceInitializer.isColdStart()) {
         this.coldStartHandling();
      }

      SSPSelfServiceQueueHandler.clearSelfServiceQueue();
      this.checkAndAddSecurityAdvisoryProps();
      LogonAgentUtils.downloadLinuxAgentDependencies();
      this.performADSyncForOUs();
      IntegrationHandler.handleELALogForwardConfiguration();
      this.publishTechnicianSyncModules();
      this.createExtendedPropertiesFile();
      this.cleanExportTempFolder();
      this.cleanUpSSPUserEnrollmentUpdateBufferTable();
      IDMCAPDataProviderImpl.checkAndRunIPThreatAndGeoScheduler();
   }

   public void coldStartHandling() {
      this.awsHandling();
      this.setOriginBuildNumber();
      if (LicenseManager.getInstance().isFreeTool()) {
         this.changeFeedbackFormStatus("EXTEND_TRIAL_ALERT", false);
      }
   }

   private void removeOldJRE() {
      try {
         File jreOldDirFObje = new File(System.getProperty("server.home") + File.separator + "jre_old");
         FileUtils.deleteQuietly(jreOldDirFObje);
      } catch (Exception var2) {
         this.logger.log(Level.SEVERE, "Exception :: ", var2.getMessage());
      }
   }

   public void stop() throws Exception {
      this.logger.log(Level.INFO, "Stopping ADSM Service...");
   }

   public void awsHandling() {
      Thread thread = new Thread() {
         @Override
         public void run() {
            try {
               String EC2Id = null;
               HttpURLConnection EC2MD = ADSURLConnection.openADSURLConnection("http://169.254.169.254/latest/meta-data/instance-id");
               BufferedReader in = new BufferedReader(new InputStreamReader(EC2MD.getInputStream()));

               String inputLine;
               while ((inputLine = in.readLine()) != null) {
                  EC2Id = inputLine;
               }

               in.close();
               String serviceName = ADSMPersUtil.getServiceName("admin");
               AuthUtil.changePassword("admin", serviceName, "admin", EC2Id, "ADSelfService Plus Authentication");
               ADSMPersUtil.updateSyMParameter("isAWSImage", "true");
            } catch (Exception var6) {
               ADSMService.this.logger.log(Level.INFO, "Unable to connect to AWS Magic IP.This is not an AWS Instance.");
            }
         }
      };
      thread.start();
   }

   public void setOriginBuildNumber() {
      String buildNo = CommonUtil.getBuildNumber();
      ADSMPersUtil.updateSyMParameter("ORIGIN_BUILD_NUMBER", buildNo);
   }

   public void changeFeedbackFormStatus(String formName, Boolean status) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSFeedbackAlerts", "ALERT_NAME"), formName, 0);
         DataObject upDO = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get("ADSFeedbackAlerts", c);
         Row fbRow = upDO.getRow("ADSFeedbackAlerts");
         fbRow.set("SHOW_DD", status);
         upDO.updateRow(fbRow);
         com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).update(upDO);
      } catch (Exception var6) {
         this.logger.log(Level.SEVERE, "Exception :: ", var6.getMessage());
      }
   }

   private void handleCryptTagChanges() {
      try {
         ConfigurationParser customerConfigParser = StartADSM.customerConfigParser;
         if (Boolean.getBoolean("IS_HA_ENABLED") && !HAHandler.isHAEnabled()) {
            ConfigurationParser.writeExtendedPersistenceConfFile(
               customerConfigParser.getConfigurationValues(), customerConfigParser.getConfigurationProps(), customerConfigParser.getConfigurationList(), null
            );
            PersistenceInitializer.loadPersistenceConfigurations();
         }
      } catch (Exception var5) {
         this.logger.log(Level.SEVERE, "Exception while handling CryptTag changes");
      } finally {
         StartADSM.customerConfigParser = null;
      }
   }

   private void handleTrustRecords() {
      try {
         if (HAHandler.isMasterServer() || ClusterUtil.isPrimaryNode()) {
            String dbName = PersistenceInitializer.getConfigurationValue("DBName");
            if ("postgres".equalsIgnoreCase(dbName) && RelationalAPI.getInstance().getDBAdapter().isBundledDB()) {
               for (Properties prop : PostgresConfUtil.getAllTrustModeRecords()) {
                  if ("all".equalsIgnoreCase((String)prop.get(HBAFields.USER))) {
                     PostgresConfUtil.changeAuthModeToMD5(prop);
                  }
               }
            }
         }
      } catch (Exception var4) {
         this.logger.log(Level.SEVERE, "Exception while removing trust records in pghba.conf");
      }
   }

   private void performADSyncForOUs() {
      this.logger.log(Level.INFO, "performADSyncForOUs Started.......");

      try {
         String isFullSyncAlreadyPerformed = ADSMPersUtil.getSyMParameter("IS_OU_OPTIMIZE_SYNC_PERFORMED");
         if (isFullSyncAlreadyPerformed != null && !isFullSyncAlreadyPerformed.equalsIgnoreCase("false")) {
            this.logger.log(Level.INFO, "IS_OU_OPTIMIZE_SYNC_PERFORMED is already done.......");
         } else {
            (new Thread() {
               @Override
               public void run() {
                  try {
                     for (Object obj : com.manageengine.adssp.server.domain.DomainHandler.getDomainList(false)) {
                        String domainName = (String)((Properties)obj).get("DOMAIN_NAME");
                        ADSMService.this.logger.log(Level.INFO, "OU Object Sync Started for " + domainName + " domain");
                        DomainOperations.addOUs(domainName, 1L, true);
                        ADSMService.this.logger.log(Level.INFO, "OU Object Sync Completed for " + domainName + " domain");
                     }

                     ADSMPersUtil.updateSyMParameter("IS_OU_OPTIMIZE_SYNC_PERFORMED", "true");
                  } catch (Exception var5) {
                     ADSMService.this.logger.log(Level.SEVERE, "Exception Occurred during perform ou sync:-", (Throwable)var5);
                  }
               }
            }).start();
         }
      } catch (Exception var2) {
         this.logger.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var2);
      }

      this.logger.log(Level.INFO, "performADSyncForOUs Completed.......");
   }

   private void initESAPIProperties() throws Exception {
      String systemPropertyKey = "org.owasp.esapi.SecurityConfiguration";
      String defaultEsapiConfigImpl = DefaultSecurityConfiguration.class.getName();
      System.setProperty(systemPropertyKey, defaultEsapiConfigImpl);
      ESAPI.initialize(defaultEsapiConfigImpl);
   }

   private void publishTechnicianSyncModules() {
      String isTechSyncComplete = CommonUtil.getProductParamValue("IS_TECH_SYNC_COMPLETE");
      if (isTechSyncComplete == null || isTechSyncComplete.equals("false")) {
         try {
            new Thread(() -> {
               this.logger.log(Level.INFO, "Publishing Technician Sync Modules after upgrade : starts");
               CommonUtil.setProductParamValue(CommonUtil.getProductId().toString(), "IS_TECH_SYNC_COMPLETE", "true");
               DBSyncModulesContainer.publishExistingData(new String[]{"DomainConfiguration", "TechnicianRoleSync", "TechnicianSync"});
               DBSynchronizer.syncWithSubscribers();
               this.logger.log(Level.INFO, "Publishing Technician Sync Modules after upgrade : completed");
            }).start();
         } catch (Exception var3) {
            this.logger.log(Level.SEVERE, "Publishing Technician Sync Modules after upgrade : failed " + var3);
         }
      }
   }

   public void createExtendedPropertiesFile() {
      new Thread(() -> {
         try {
            if (TranslationUtil.loadResourceConfigFile()) {
               this.logger.log(Level.INFO, "Creating Extended Properties file for all languages started...");
               String extFilePath = TranslationUtil.getCustomerExtPath("adssp/ApplicationResources");
               String extFolderPath = extFilePath.substring(0, extFilePath.lastIndexOf("/"));
               File file = new File(extFolderPath);
               if (!file.exists()) {
                  file.mkdirs();
               }

               JSONArray langList = PersonalizeHandler.getLocaleDetails();

               for (int i = 0; i < langList.length(); i++) {
                  JSONObject langDetails = (JSONObject)langList.get(i);
                  if (!langDetails.optString("CLIENT_VALUE").equals("adssp.xml.localedetails.brow_default")) {
                     String locale = langDetails.optString("LOCALE_LANG_COUNTRY");
                     File propertyFile = new File(extFilePath + "_" + locale + ".properties");
                     if (!propertyFile.exists()) {
                        propertyFile.createNewFile();
                     }
                  }
               }

               this.logger.log(Level.INFO, "Creating Extended Properties file for all languages ended...");
            }
         } catch (Exception var9) {
            this.logger.log(Level.SEVERE, "Exception :: ", var9.getMessage());
         }
      }).start();
   }

   private void backupMssqlDatabaseMasterKey() {
      new Thread(() -> {
         try {
            Properties mssqlConfig = PersistenceInitializer.getConfigurationProps("mssql");
            String masterKey = mssqlConfig.getProperty("masterkey.password");
            JSONObject systemUtilityProps = new JSONObject();
            if (!StringUtil.isEmpty(masterKey)) {
               String encryptedKey = SecurityHandler.encryptDataUsingSystemKey(masterKey);
               if (encryptedKey != null) {
                  ADSSPPersUtil.updateSystemUtilityProps(systemUtilityProps.put("MASTER_KEY_PASSWORD", encryptedKey), false);
                  this.logger.log(Level.INFO, "Encrypted Master Key updated in the database.");
               } else {
                  this.logger.log(Level.SEVERE, "Error encrypting the master key.");
               }
            } else {
               this.logger.log(Level.WARNING, "Master key not found in configuration properties.");
            }
         } catch (Exception var5) {
            this.logger.log(Level.SEVERE, "Error in backupMssqlDatabaseMasterKey Thread", (Throwable)var5);
         }
      }).start();
   }

   private void cleanExportTempFolder() {
      try {
         File exportTempFolder = new File(System.getProperty("server.home") + File.separator + "temp" + File.separator + "export");
         if (exportTempFolder.exists()) {
            FileUtil.deleteDirectory(String.valueOf(exportTempFolder));
         }
      } catch (Exception var2) {
         this.logger.log(Level.SEVERE, "Cleaning Export Temp Folder : failed " + var2);
      }
   }

   public void cleanUpSSPUserEnrollmentUpdateBufferTable() {
      new Thread(() -> {
         try {
            if (DBUtil.isRowExist("SSPUserEnrollmentUpdateBuffer", null, new SSPPersistenceBean[0])) {
               this.logger.log(Level.INFO, "Cleaning SSPUserEnrollmentUpdateBuffer table started...");
               DeleteQuery deleteQueryForCredentialDelete = new DeleteQueryImpl("SSPUserEnrollmentUpdateBuffer");
               DBUtil.getPersistence(new boolean[0]).delete(deleteQueryForCredentialDelete);
               this.logger.log(Level.INFO, "Cleaning SSPUserEnrollmentUpdateBuffer table completed...");
            }
         } catch (Exception var2) {
            this.logger.log(Level.SEVERE, "Exception in cleanUpSSPUserEnrollmentUpdateBufferTable method:: ", var2.getMessage());
         }
      }).start();
   }

   public void checkAndAddSecurityAdvisoryProps() {
      try {
         String SECALT_PROPS = System.getProperty("server.home") + File.separator + "conf" + File.separator + "secalt.properties";
         File secaltPropertiesFile = new File(SECALT_PROPS);
         if (secaltPropertiesFile.exists()) {
            new Thread(SecurityAlertDataHandlerImpl::updateBuildInfo, "SecurityAdvisoryInProductSubscriptionThread").start();
         }
      } catch (Exception var3) {
         this.logger.log(Level.SEVERE, "Exception in checkAndAddSecurityAdvisoryProps() ->" + var3.getMessage());
         var3.printStackTrace();
      }
   }
}
