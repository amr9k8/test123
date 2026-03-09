package com.zoho.waf.agent.store;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.FileUtil;
import com.zoho.waf.util.JSONUtil;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormatIterator;
import com.zoho.waf.util.format.FormatFactory;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;

public class WAFLocalCacheStore extends WAFRemoteConfigStore {
   private static final Logger LOGGER = Logger.getLogger(WAFLocalCacheStore.class.getName());
   private final WAFAgentProxy agentProxy;
   private File localCacheDir;
   private File portalLocalFile;
   private File appDirectory;
   private File appLocalFile;
   private File apiLocalFile;
   private File protectionPolicyLocalFile;
   private File policyLocalFile;
   private File javaInstrumentationLocalFile;
   private File appProtectionsFile;
   private File agentLocalFile;
   private File agentPackagesLocalFile;
   private File roleFeatureOperationFile;
   private File evidenceProcessedAppPackagesFile;
   private File heartBeatFile;
   private File apiRecordDir;

   public WAFLocalCacheStore(WAFAgentProxy agentProxy) throws WAFAgentException {
      this.agentProxy = agentProxy;
      this.setLocalStoreDir();
   }

   private void setLocalStoreDir() throws WAFAgentException {
      String agentLocalCacheStore = this.agentProxy.getAgentLocalCacheStore();
      if (agentLocalCacheStore != null && agentLocalCacheStore.startsWith("${home}")) {
         agentLocalCacheStore = agentLocalCacheStore.substring(7);
         agentLocalCacheStore = FileUtil.USER_HOME + agentLocalCacheStore;
      }

      this.localCacheDir = new File(agentLocalCacheStore, "Zoho_WAF");

      try {
         this.localCacheDir = this.localCacheDir.getCanonicalFile();
      } catch (IOException var5) {
         LOGGER.log(Level.SEVERE, "Local cache directory initialize failed. Exception: {0}", var5.getMessage());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED, var5);
      }

      if (!this.localCacheDir.exists()) {
         WAFConfigStoreUtil.createDirectories(this.localCacheDir);
      }

      File portalDirectory = new File(this.localCacheDir, this.agentProxy.getWAFPortal().getPortalID());
      this.portalLocalFile = new File(portalDirectory, "portal.json");
      this.appDirectory = new File(portalDirectory, this.agentProxy.getWAFApp().getName());
      this.appLocalFile = new File(this.appDirectory, "app.json");
      this.apiLocalFile = new File(this.appDirectory, "api.json");
      this.roleFeatureOperationFile = new File(this.appDirectory, "role.json");
      this.protectionPolicyLocalFile = new File(this.appDirectory, "protectionPolicy.json");
      this.appProtectionsFile = new File(this.appDirectory, "apiProtection.json");
      this.policyLocalFile = new File(this.appDirectory, "policy.json");
      this.javaInstrumentationLocalFile = new File(this.appDirectory, "javainstrumentation.json");
      File dataStoreDirectory = new File(this.appDirectory, "data_store");
      File agentDirectory = new File(dataStoreDirectory, this.agentProxy.getWAFAgent().getAgentId());
      this.agentLocalFile = new File(agentDirectory, "agent.json");
      this.agentPackagesLocalFile = new File(agentDirectory, "agentPackage.json");
      this.evidenceProcessedAppPackagesFile = new File(agentDirectory, "evidenceProcessedAppPackages.json");
      this.heartBeatFile = new File(agentDirectory, "heartBeat.json");
      this.apiRecordDir = new File(agentDirectory, "API_Record");
   }

   public File getLocalCacheDir() {
      return this.localCacheDir;
   }

   @Override
   public DataFormat getPortal() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromJSONFile(this.portalLocalFile);
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "Portal local cache file read failed. File: {0} and Exception: {1}", new Object[]{this.portalLocalFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   @Override
   public DataFormat getApp() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromJSONFile(this.appLocalFile);
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "App local cache file read failed. File: {0} and Exception: {1}", new Object[]{this.appLocalFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   @Override
   public DataFormat getProtectionPolicy() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromJSONFile(this.protectionPolicyLocalFile);
      } catch (GeneralException var2) {
         LOGGER.log(
            Level.SEVERE, "ProtectionPolicy local cache file read failed. File: {0} and Exception: {1}", new Object[]{this.appLocalFile, var2.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   @Override
   protected DataFormat getAppProtectionsData() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromJSONFile(this.appProtectionsFile);
      } catch (GeneralException var2) {
         LOGGER.log(
            Level.SEVERE, "API Protections local cache file read failed. File: {0} and Exception: {1}", new Object[]{this.portalLocalFile, var2.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   @Override
   public DataFormatIterator getAppRoleFeatureOperations() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataAsIteratorFromJSONFile(this.roleFeatureOperationFile);
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "App role file read failed. File: {0} and Exception: {1}", new Object[]{this.roleFeatureOperationFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   @Override
   public Collection<DataFormat> getAppAPI() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataAsCollectionFromJSONFile(this.apiLocalFile);
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "App api file read failed. File: {0} and Exception: {1}", new Object[]{this.apiLocalFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   @Override
   public Collection<DataFormat> getPolicy() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataAsCollectionFromJSONFile(this.policyLocalFile);
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "Policy file read failed. File: {0} and Exception: {1}", new Object[]{this.policyLocalFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   @Override
   public Collection<DataFormat> getJavaInstrumentationConfig() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataAsCollectionFromJSONFile(this.javaInstrumentationLocalFile);
      } catch (GeneralException var2) {
         LOGGER.log(
            Level.SEVERE,
            "Java Instrumentation config file read failed. File: {0} and Exception: {1}",
            new Object[]{this.javaInstrumentationLocalFile, var2.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   @Override
   public DataFormat getAgent() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromJSONFile(this.agentLocalFile);
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "Agent local cache file read failed. File: {0} and Exception: {1}", new Object[]{this.agentLocalFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   public DataFormat getHeartBeatData() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromJSONFile(this.heartBeatFile);
      } catch (GeneralException var2) {
         LOGGER.log(
            Level.SEVERE,
            "Data Sync local cache file read failed. File: {0} and Exception: {1}",
            new Object[]{this.javaInstrumentationLocalFile, var2.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   public Collection<DataFormat> getStoredAgentPackages() throws GeneralException {
      return WAFConfigStoreUtil.getDataAsCollectionFromJSONFile(this.agentPackagesLocalFile);
   }

   public Collection<DataFormat> getEvidenceProcessedAppPackages() throws GeneralException {
      return WAFConfigStoreUtil.getDataAsCollectionFromJSONFile(this.evidenceProcessedAppPackagesFile);
   }

   @Override
   public DataFormatIterator getPortalProtectionPolicy() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      if (portalData != null) {
         try {
            return portalData.getAllChildFormatIterator("PORTAL_PROTECTION_POLICY");
         } catch (GeneralException var3) {
            LOGGER.log(Level.SEVERE, "Portal protection policy read failed with exception: {0}", var3.getMessage());
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var3);
         }
      } else {
         return null;
      }
   }

   @Override
   public DataFormatIterator getAppProtectionPolicy() throws WAFAgentException {
      DataFormat protectionPolicyData = this.getProtectionPolicy();
      if (protectionPolicyData != null) {
         try {
            return protectionPolicyData.getAllChildFormatIterator("APP_PROTECTION_POLICY");
         } catch (GeneralException var3) {
            LOGGER.log(Level.SEVERE, "App protection policy read failed with exception: {0}", var3.getMessage());
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var3);
         }
      } else {
         return null;
      }
   }

   @Override
   public DataFormatIterator getAPIProtectionPolicy() throws WAFAgentException {
      DataFormat protectionPolicyData = this.getProtectionPolicy();
      if (protectionPolicyData != null) {
         try {
            return protectionPolicyData.getAllChildFormatIterator("API_PROTECTION_POLICY");
         } catch (GeneralException var3) {
            LOGGER.log(Level.SEVERE, "API protection policy read failed with exception: {0}", var3.getMessage());
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var3);
         }
      } else {
         return null;
      }
   }

   @Override
   public void storePortal(DataFormat portalData) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(portalData, this.portalLocalFile);
      } catch (GeneralException var3) {
         LOGGER.log(Level.SEVERE, "Portal local cache file store failed. File: {0} and Exception: {1}", new Object[]{this.portalLocalFile, var3.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_WRITE_FAILED, var3);
      }
   }

   @Override
   public void storeApp(DataFormat appData) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(appData, this.appLocalFile);
      } catch (GeneralException var3) {
         LOGGER.log(Level.SEVERE, "APP local cache file store failed. File: {0} and Exception: {1}", new Object[]{this.appLocalFile, var3.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_WRITE_FAILED, var3);
      }
   }

   @Override
   public void storeAgent(DataFormat agentData) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(agentData, this.agentLocalFile);
      } catch (GeneralException var3) {
         LOGGER.log(Level.SEVERE, "Agent local cache file store failed. File: {0} and Exception: {1}", new Object[]{this.agentLocalFile, var3.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_WRITE_FAILED, var3);
      }
   }

   @Override
   protected void storeAppProtections(DataFormat appProtection) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(appProtection, this.appProtectionsFile);
      } catch (GeneralException var3) {
         LOGGER.log(
            Level.SEVERE,
            "App Protection local cache file store failed. File: {0} and Exception: {1}",
            new Object[]{this.appProtectionsFile, var3.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_WRITE_FAILED, var3);
      }
   }

   @Override
   protected void storeProtectionPolicy(DataFormat protectionPolicy) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(protectionPolicy, this.protectionPolicyLocalFile);
      } catch (GeneralException var3) {
         LOGGER.log(
            Level.SEVERE,
            "protection policy local cache file store failed. File: {0} and Exception: {1}",
            new Object[]{this.protectionPolicyLocalFile, var3.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_WRITE_FAILED, var3);
      }
   }

   @Override
   public void storeAppRoleFeatureOperations(DataFormatIterator roleData) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeJSONToLocal(roleData, this.roleFeatureOperationFile);
      } catch (GeneralException var3) {
         LOGGER.log(
            Level.SEVERE,
            "App role local cache file store failed. File: {0} and Exception: {1}",
            new Object[]{this.roleFeatureOperationFile, var3.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_WRITE_FAILED, var3);
      }
   }

   @Override
   public void storeAppAPI(Collection<DataFormat> apiDataCollection) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(this.toOriginalData(apiDataCollection).toString(), this.apiLocalFile);
      } catch (GeneralException var3) {
         LOGGER.log(Level.SEVERE, "App API cache to file failed. File: {0} and Exception: {1}", new Object[]{this.apiLocalFile, var3.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_WRITE_FAILED, var3);
      }
   }

   @Override
   public void storePolicy(Collection<DataFormat> policyDataCollection) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(this.toOriginalData(policyDataCollection).toString(), this.policyLocalFile);
      } catch (GeneralException var3) {
         LOGGER.log(Level.SEVERE, "Policy local cache file store failed. File: {0} and Exception: {1}", new Object[]{this.policyLocalFile, var3.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.POLICY_LOCAL_CACHE_FAILED, var3);
      }
   }

   @Override
   public void storeJavaInstrumentationConfig(Collection<DataFormat> javaInstrumentationConfigDataCollection) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(this.toOriginalData(javaInstrumentationConfigDataCollection).toString(), this.javaInstrumentationLocalFile);
      } catch (GeneralException var3) {
         LOGGER.log(
            Level.SEVERE,
            "Java Instrumentation Config local cache file store failed. File: {0} and Exception: {1}",
            new Object[]{this.javaInstrumentationLocalFile, var3.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.JAVA_INSTRUMENTATION_CONFIG_LOCAL_CACHE_FAILED, var3);
      }
   }

   public void storeHeartBeat(DataFormat heartBeatData) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(heartBeatData, this.heartBeatFile);
      } catch (GeneralException var3) {
         LOGGER.log(Level.SEVERE, "Agent Sync local cache file store failed. File: {0} and Exception: {1}", new Object[]{this.heartBeatFile, var3.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_WRITE_FAILED, var3);
      }
   }

   public void storeAgentPackagesLocalCache(Collection<DataFormat> agentPackages) throws WAFAgentException {
      try {
         WAFConfigStoreUtil.storeToLocal(this.toOriginalData(agentPackages).toString(), this.agentPackagesLocalFile);
      } catch (GeneralException var3) {
         LOGGER.log(Level.SEVERE, "WAF Agent packages change local cache store failed. Exception: {0}", var3.getMessage());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_WRITE_FAILED, var3);
      }
   }

   public synchronized void storeEvidenceProcessedAppPackages(Collection<DataFormat> appPackages) {
      try {
         WAFConfigStoreUtil.storeToLocal(this.toOriginalData(appPackages).toString(), this.evidenceProcessedAppPackagesFile);
      } catch (GeneralException var3) {
         LOGGER.log(Level.SEVERE, "Failed to store list of packages whose evidence already processed", (Throwable)var3);
      }
   }

   public void storeAPIRecord(JSONArray apiRecordArr) {
      LocalDateTime currentLocalDate = LocalDateTime.now();
      String uniqueFileName = "apiRecord-" + currentLocalDate + ".json";
      File apiRecordFile = new File(this.apiRecordDir, uniqueFileName);

      try {
         WAFConfigStoreUtil.storeToLocal(apiRecordArr.toString(), apiRecordFile);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Local file Store failed. File Name: {0} and Exception: {1}", new Object[]{apiRecordFile.getName(), var6.getMessage()});
      }
   }

   public File getAPIRecordDir() {
      return this.apiRecordDir;
   }

   public void clearLocalCache() {
      FileUtil.deleteDir(this.appLocalFile.getParentFile());
   }

   private Object toOriginalData(Collection<DataFormat> dataCollection) throws WAFAgentException {
      if (this.getFormatter() == FormatFactory.JSON) {
         return JSONUtil.toJSONArray(dataCollection);
      } else {
         LOGGER.log(Level.SEVERE, "Invalid formatter factory: ", this.getFormatter());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_PACKAGES_INITIALISATION_FAILED);
      }
   }
}
