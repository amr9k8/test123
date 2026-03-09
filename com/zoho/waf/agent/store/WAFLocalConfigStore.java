package com.zoho.waf.agent.store;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.ConfigLocationUtil;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormatIterator;
import com.zoho.waf.util.format.FormatFactory;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFLocalConfigStore extends WAFConfigStore {
   private static final Logger LOGGER = Logger.getLogger(WAFLocalConfigStore.class.getName());
   private File portalFile;
   private File appFile;
   private File agentFile;
   private File apiProtectionsFile;
   private File apiDir;
   private File roleFile;
   private File policyFile;
   private File protectionPolicyFile;

   public WAFLocalConfigStore(WAFAgentProxy agentProxy) throws WAFAgentException {
      this.setLocalStoreDir(agentProxy);
   }

   private void setLocalStoreDir(WAFAgentProxy agentProxy) throws WAFAgentException {
      File localDir = agentProxy.getAgentConfigLocation() != null
         ? new File(agentProxy.getAgentConfigLocation())
         : ConfigLocationUtil.getDefaultWAFConfigurationDir();

      try {
         localDir = localDir.getCanonicalFile();
      } catch (IOException var4) {
         LOGGER.log(Level.SEVERE, "Local config directory initialize failed. Exception: {0}", var4.getMessage());
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_INITIALISATION_FAILED, var4);
      }

      this.portalFile = new File(localDir, "portal.xml");
      this.appFile = new File(localDir, "app.xml");
      this.agentFile = new File(localDir, "agent.xml");
      this.apiProtectionsFile = new File(localDir, "apiProtection.xml");
      this.apiDir = new File(localDir, "apis");
      this.roleFile = new File(localDir, "role.xml");
      this.policyFile = new File(localDir, "policy.xml");
      this.protectionPolicyFile = new File(localDir, "protectionPolicy.xml");
   }

   @Override
   public FormatFactory getFormatter() {
      return FormatFactory.XML;
   }

   @Override
   public void storeApp(DataFormat appData) throws WAFAgentException {
   }

   @Override
   public DataFormat getPortal() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromXMLFile(this.portalFile);
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "Portal config file read failed. File: {0} and Exception: {1}", new Object[]{this.portalFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var2);
      }
   }

   @Override
   public DataFormat getApp() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromXMLFile(this.appFile);
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "App config file read failed. File: {0} and Exception: {1}", new Object[]{this.appFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var2);
      }
   }

   @Override
   public DataFormat getProtectionPolicy() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromXMLFile(this.protectionPolicyFile);
      } catch (GeneralException var2) {
         LOGGER.log(
            Level.SEVERE, "ProtectionPolicy config file read failed. File: {0} and Exception: {1}", new Object[]{this.protectionPolicyFile, var2.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var2);
      }
   }

   @Override
   public DataFormat getAgent() throws WAFAgentException {
      return null;
   }

   @Override
   public void storeAppConfiguration(Collection<DataFormat> configurationDataCollection) throws WAFAgentException {
   }

   @Override
   public void storePortalConfiguration(Collection<DataFormat> configurationDataCollection) throws WAFAgentException {
   }

   @Override
   public Collection<DataFormat> getAppConfiguration() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData != null ? appData.getAllChildAsFormat("CONFIGURATION") : null;
   }

   @Override
   public Collection<DataFormat> getPortalConfiguration() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      return portalData != null ? portalData.getAllChildAsFormat("CONFIGURATION") : null;
   }

   @Override
   public Collection<DataFormat> getAppRegex() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData != null ? appData.getAllChildAsFormat("REGEX") : null;
   }

   @Override
   public DataFormat getAppProtection() throws WAFAgentException {
      DataFormat appProtections = this.getAppProtections();
      return appProtections != null ? appProtections.getFirstChildAsFormat("APP_PROTECTION") : null;
   }

   @Override
   public Collection<DataFormat> getAppDefaultReqHeaders() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData != null ? appData.getAllChildAsFormat("DEFAULT_REQ_HEADER") : null;
   }

   @Override
   public Collection<DataFormat> getAppDefaultParams() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData != null ? appData.getAllChildAsFormat("DEFAULT_PARAM") : null;
   }

   @Override
   public Collection<DataFormat> getAppDefaultCookie() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData != null ? appData.getAllChildAsFormat("DEFAULT_COOKIE") : null;
   }

   @Override
   public DataFormatIterator getAppAPIProtections() throws WAFAgentException {
      DataFormat appProtections = this.getAppProtections();
      if (appProtections != null) {
         try {
            return appProtections.getAllChildFormatIterator("API_PROTECTION");
         } catch (GeneralException var3) {
            LOGGER.log(Level.SEVERE, "App API protections read failed. Exception: {1}", new Object[]{var3.getMessage()});
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var3);
         }
      } else {
         return null;
      }
   }

   private DataFormat getAppProtections() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromXMLFile(this.apiProtectionsFile);
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "App protections file read failed. File: {0} and Exception: {1}", new Object[]{this.apiProtectionsFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var2);
      }
   }

   @Override
   public DataFormatIterator getAppRoleFeatureOperations() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataAsIteratorFromXMLFile(this.roleFile, "role");
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "App role file read failed. File: {0} and Exception: {1}", new Object[]{this.roleFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var2);
      }
   }

   @Override
   public Collection<DataFormat> getAppAPI() throws WAFAgentException {
      if (this.apiDir.exists()) {
         File[] listOfFiles = this.apiDir.listFiles();
         if (listOfFiles.length > 0) {
            Collection<DataFormat> apiData = new ArrayList<>();

            for (File file : listOfFiles) {
               try {
                  Collection<DataFormat> data = WAFConfigStoreUtil.getDataAsCollectionFromXMLFile(file, "app-http-api");
                  if (data != null) {
                     apiData.addAll(data);
                  }
               } catch (GeneralException var8) {
                  LOGGER.log(Level.SEVERE, "App API file read failed. File: {0} and Exception: {1}", new Object[]{file, var8.getMessage()});
                  throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var8);
               }
            }

            return apiData;
         }
      }

      return null;
   }

   @Override
   public Collection<DataFormat> getAppTemplates() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData != null ? appData.getAllChildAsFormat("TEMPLATE") : null;
   }

   @Override
   public Collection<DataFormat> getPolicy() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataAsCollectionFromXMLFile(this.policyFile, "policy");
      } catch (GeneralException var2) {
         LOGGER.log(Level.SEVERE, "Policy file read failed. File: {0} and Exception: {1}", new Object[]{this.policyFile, var2.getMessage()});
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var2);
      }
   }

   @Override
   public Collection<DataFormat> getAppUserThreatActor() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData != null ? appData.getAllChildAsFormat("APP_USER_THREAT_ACTOR") : null;
   }

   @Override
   public Collection<DataFormat> getPortalIPGroup() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      return portalData != null ? portalData.getAllChildAsFormat("PORTAL_IP_GROUP") : null;
   }

   @Override
   public Collection<DataFormat> getPortalUserThreatActor() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      return portalData != null ? portalData.getAllChildAsFormat("PORTAL_USER_THREAT_ACTOR") : null;
   }

   @Override
   public Collection<DataFormat> getPortalLocation() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      return portalData != null ? portalData.getAllChildAsFormat("PORTAL_LOCATION") : null;
   }

   @Override
   public DataFormatIterator getPortalProtectionPolicy() throws WAFAgentException {
      DataFormat policyData = this.getPortal();
      if (policyData != null) {
         try {
            return policyData.getAllChildFormatIterator("PORTAL_PROTECTION_POLICY");
         } catch (GeneralException var3) {
            LOGGER.log(Level.SEVERE, "Portal protections policy read failed. Exception: {0}", var3.getMessage());
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var3);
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
            LOGGER.log(Level.SEVERE, "App protections policy read failed. Exception: {0}", var3.getMessage());
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var3);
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
            LOGGER.log(Level.SEVERE, "API rotection policy read failed. Exception: {0}", var3.getMessage());
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_LOCAL_CONFIG_READ_FAILED, var3);
         }
      } else {
         return null;
      }
   }
}
