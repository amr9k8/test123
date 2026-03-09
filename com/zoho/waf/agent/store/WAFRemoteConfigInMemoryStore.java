package com.zoho.waf.agent.store;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormatIterator;
import java.util.Collection;

public class WAFRemoteConfigInMemoryStore extends WAFRemoteConfigStore {
   private final String controlServerURL;
   private final DataFormat data;

   public WAFRemoteConfigInMemoryStore(String controlServerURL, DataFormat data) {
      this.controlServerURL = controlServerURL;
      this.data = data;
   }

   @Override
   public DataFormat getPortal() throws WAFAgentException {
      return this.data.getFirstChildAsFormat("PORTAL");
   }

   @Override
   public DataFormat getApp() throws WAFAgentException {
      return this.data.getFirstChildAsFormat("APP");
   }

   @Override
   public DataFormatIterator getAppAPIProtections() throws WAFAgentException {
      try {
         DataFormat appData = this.getApp();
         return appData.getAllChildFormatIterator("API_PROTECTION");
      } catch (GeneralException var2) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_INITIALIZATION_FAILED, var2);
      }
   }

   @Override
   public DataFormat getAppProtection() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getFirstChildAsFormat("APP_PROTECTION");
   }

   @Override
   protected DataFormat getAppProtectionsData() throws WAFAgentException {
      DataFormat appProtectionsData = this.getFormatter().newInstance();
      DataFormatIterator appAPIProtections = this.getAppAPIProtections();
      if (appAPIProtections != null) {
         appProtectionsData.putChildViaFormatIterator("API_PROTECTION", appAPIProtections);
      }

      DataFormat appProtectionData = this.getAppProtection();
      if (appProtectionData != null) {
         appProtectionsData.putChildViaFormat("APP_PROTECTION", appProtectionData);
      }

      return appProtectionsData;
   }

   @Override
   public DataFormat getProtectionPolicy() throws WAFAgentException {
      DataFormat protectionPolicyData = this.getFormatter().newInstance();
      DataFormatIterator appProtectionPolicy = this.getAppProtectionPolicy();
      if (appProtectionPolicy != null) {
         protectionPolicyData.putChildViaFormatIterator("APP_PROTECTION_POLICY", appProtectionPolicy);
      }

      DataFormatIterator apiProtectionPolicy = this.getAPIProtectionPolicy();
      if (apiProtectionPolicy != null) {
         protectionPolicyData.putChildViaFormatIterator("API_PROTECTION_POLICY", apiProtectionPolicy);
      }

      return protectionPolicyData;
   }

   @Override
   public DataFormatIterator getAppRoleFeatureOperations() throws WAFAgentException {
      try {
         DataFormat appData = this.getApp();
         return appData.getAllChildFormatIterator("ROLE");
      } catch (GeneralException var2) {
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_INITIALIZATION_FAILED, var2);
      }
   }

   @Override
   public DataFormatIterator getPortalProtectionPolicy() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      if (portalData != null) {
         try {
            return portalData.getAllChildFormatIterator("PORTAL_PROTECTION_POLICY");
         } catch (GeneralException var3) {
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_INITIALIZATION_FAILED, var3);
         }
      } else {
         return null;
      }
   }

   @Override
   public DataFormatIterator getAppProtectionPolicy() throws WAFAgentException {
      DataFormat appData = this.getApp();
      if (appData != null) {
         try {
            return appData.getAllChildFormatIterator("APP_PROTECTION_POLICY");
         } catch (GeneralException var3) {
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_INITIALIZATION_FAILED, var3);
         }
      } else {
         return null;
      }
   }

   @Override
   public DataFormatIterator getAPIProtectionPolicy() throws WAFAgentException {
      DataFormat appData = this.getApp();
      if (appData != null) {
         try {
            return appData.getAllChildFormatIterator("API_PROTECTION_POLICY");
         } catch (GeneralException var3) {
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_INITIALIZATION_FAILED, var3);
         }
      } else {
         return null;
      }
   }

   @Override
   public Collection<DataFormat> getAppAPI() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("APP_HTTP_API");
   }

   @Override
   public Collection<DataFormat> getPolicy() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("POLICY");
   }

   @Override
   public Collection<DataFormat> getJavaInstrumentationConfig() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("JAVA_INSTRUMENATION_CONFIG");
   }

   @Override
   public DataFormat getAgent() throws WAFAgentException {
      return this.data.getFirstChildAsFormat("AGENT");
   }

   public void storeToCache(WAFLocalCacheStore localCacheStore) throws WAFAgentException {
      DataFormat portal = this.getPortal();
      if (portal != null) {
         localCacheStore.storePortal(portal);
      }

      DataFormat app = this.getApp();
      if (app != null) {
         localCacheStore.storeApp(app);
      }

      DataFormat appProtectionsData = this.getAppProtectionsData();
      if (appProtectionsData != null) {
         localCacheStore.storeAppProtections(appProtectionsData);
      }

      DataFormat protectionPolicyData = this.getProtectionPolicy();
      if (protectionPolicyData != null) {
         localCacheStore.storeProtectionPolicy(protectionPolicyData);
      }

      DataFormatIterator appRoleFeatureOperations = this.getAppRoleFeatureOperations();
      if (appRoleFeatureOperations != null) {
         localCacheStore.storeAppRoleFeatureOperations(appRoleFeatureOperations);
      }

      Collection<DataFormat> appAPI = this.getAppAPI();
      if (WAFCommonUtil.isValid(appAPI)) {
         localCacheStore.storeAppAPI(appAPI);
      }

      Collection<DataFormat> policy = this.getPolicy();
      if (WAFCommonUtil.isValid(policy)) {
         localCacheStore.storePolicy(policy);
      }

      Collection<DataFormat> javaInstrumentationConfig = this.getJavaInstrumentationConfig();
      if (WAFCommonUtil.isValid(javaInstrumentationConfig)) {
         localCacheStore.storeJavaInstrumentationConfig(javaInstrumentationConfig);
      }

      DataFormat agent = this.getAgent();
      if (agent != null) {
         agent.put("CONTROL_SERVER_URL", this.controlServerURL);
         localCacheStore.storeAgent(agent);
      }
   }
}
