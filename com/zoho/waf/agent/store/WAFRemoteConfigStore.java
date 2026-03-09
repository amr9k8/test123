package com.zoho.waf.agent.store;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.error.GeneralErrorCode;
import com.zoho.waf.util.error.GeneralException;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormatIterator;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class WAFRemoteConfigStore extends WAFConfigStore {
   private static final Logger LOGGER = Logger.getLogger(WAFRemoteConfigStore.class.getName());

   @Override
   public FormatFactory getFormatter() {
      return FormatFactory.JSON;
   }

   @Override
   public Collection<DataFormat> getAppConfiguration() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("CONFIGURATION");
   }

   @Override
   public Collection<DataFormat> getPortalConfiguration() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      return portalData != null ? portalData.getAllChildAsFormat("CONFIGURATION") : null;
   }

   @Override
   public Collection<DataFormat> getAppRegex() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("REGEX");
   }

   @Override
   public Collection<DataFormat> getAppDefaultReqHeaders() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("DEFAULT_REQ_HEADER");
   }

   @Override
   public Collection<DataFormat> getAppDefaultParams() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("DEFAULT_PARAM");
   }

   @Override
   public Collection<DataFormat> getAppDefaultCookie() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("DEFAULT_COOKIE");
   }

   @Override
   public DataFormatIterator getAppAPIProtections() throws WAFAgentException {
      DataFormat appProtections = this.getAppProtectionsData();
      if (appProtections != null) {
         try {
            return appProtections.getAllChildFormatIterator("API_PROTECTION");
         } catch (GeneralException var3) {
            LOGGER.log(Level.SEVERE, "App API protections read failed. Exception: {1}", new Object[]{var3.getMessage()});
            throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_REMOTE_CONFIG_CACHE_READ_FAILED, var3);
         }
      } else {
         return null;
      }
   }

   @Override
   public DataFormat getAppProtection() throws WAFAgentException {
      DataFormat appProtections = this.getAppProtectionsData();
      return appProtections != null ? appProtections.getFirstChildAsFormat("APP_PROTECTION") : null;
   }

   protected abstract DataFormat getAppProtectionsData() throws WAFAgentException;

   public abstract Collection<DataFormat> getJavaInstrumentationConfig() throws WAFAgentException;

   @Override
   public Collection<DataFormat> getAppTemplates() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("TEMPLATE");
   }

   @Override
   public Collection<DataFormat> getAppUserThreatActor() throws WAFAgentException {
      DataFormat appData = this.getApp();
      return appData.getAllChildAsFormat("APP_USER_THREAT_ACTOR");
   }

   @Override
   public Collection<DataFormat> getPortalIPGroup() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      return portalData.getAllChildAsFormat("PORTAL_IP_GROUP");
   }

   @Override
   public Collection<DataFormat> getPortalUserThreatActor() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      return portalData.getAllChildAsFormat("PORTAL_USER_THREAT_ACTOR");
   }

   @Override
   public Collection<DataFormat> getPortalLocation() throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      return portalData.getAllChildAsFormat("PORTAL_LOCATION");
   }

   @Override
   public void storeAppConfiguration(Collection<DataFormat> configurationDataCollection) throws WAFAgentException {
      DataFormat appData = this.getApp();
      appData.putChildViaFormat("CONFIGURATION", configurationDataCollection);
      this.storeApp(appData);
   }

   @Override
   public void storeAppRegexes(Collection<DataFormat> regexDataCollection) throws WAFAgentException {
      DataFormat appData = this.getApp();
      appData.putChildViaFormat("REGEX", regexDataCollection);
      this.storeApp(appData);
   }

   @Override
   public void storeAppDefaultReqHeaders(Collection<DataFormat> defaultReqHeaderDataCollection) throws WAFAgentException {
      DataFormat appData = this.getApp();
      appData.putChildViaFormat("DEFAULT_REQ_HEADER", defaultReqHeaderDataCollection);
      this.storeApp(appData);
   }

   @Override
   public void storeAppDefaultParams(Collection<DataFormat> defaultParamDataCollection) throws WAFAgentException {
      DataFormat appData = this.getApp();
      appData.putChildViaFormat("DEFAULT_PARAM", defaultParamDataCollection);
      this.storeApp(appData);
   }

   @Override
   public void storeAppDefaultCookie(Collection<DataFormat> defaultCookieDataCollection) throws WAFAgentException {
      DataFormat appData = this.getApp();
      appData.putChildViaFormat("DEFAULT_COOKIE", defaultCookieDataCollection);
      this.storeApp(appData);
   }

   @Override
   public void storeAppTemplates(Collection<DataFormat> templates) throws WAFAgentException {
      DataFormat appData = this.getApp();
      appData.putChildViaFormat("TEMPLATE", templates);
      this.storeApp(appData);
   }

   @Override
   public void storeAppAPIProtections(Collection<DataFormat> apiProtectionsDataIterator) throws WAFAgentException {
      DataFormat appProtectionsData = this.getOrCreateAppProtections();
      appProtectionsData.putChildViaFormat("API_PROTECTION", apiProtectionsDataIterator);
      this.storeAppProtections(appProtectionsData);
   }

   @Override
   public void storeAppProtection(DataFormat appProtectionData) throws WAFAgentException {
      DataFormat appProtectionsData = this.getOrCreateAppProtections();
      appProtectionsData.putChildViaFormat("APP_PROTECTION", appProtectionData);
      this.storeAppProtections(appProtectionsData);
   }

   @Override
   public void storePortalProtectionPolicy(Collection<DataFormat> portakProtectionPolicyCollection) throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      portalData.putChildViaFormat("PORTAL_PROTECTION_POLICY", portakProtectionPolicyCollection);
      this.storePortal(portalData);
   }

   @Override
   public void storeAppProtectionPolicy(Collection<DataFormat> appProtectionPolicyCollection) throws WAFAgentException {
      DataFormat appProtectionsData = this.getOrCreateProtectionPolicy();
      appProtectionsData.putChildViaFormat("APP_PROTECTION_POLICY", appProtectionPolicyCollection);
      this.storeProtectionPolicy(appProtectionsData);
   }

   @Override
   public void storeAPIProtectionPolicy(Collection<DataFormat> apiProtectionPolicyCollection) throws WAFAgentException {
      DataFormat appProtectionsData = this.getOrCreateProtectionPolicy();
      appProtectionsData.putChildViaFormat("API_PROTECTION_POLICY", apiProtectionPolicyCollection);
      this.storeProtectionPolicy(appProtectionsData);
   }

   @Override
   public void storeAppUserThreatActor(Collection<DataFormat> userThreatActorData) throws WAFAgentException {
      DataFormat appData = this.getApp();
      appData.putChildViaFormat("APP_USER_THREAT_ACTOR", userThreatActorData);
      this.storeApp(appData);
   }

   @Override
   public void storePortalIPGroup(Collection<DataFormat> ipGroupData) throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      portalData.putChildViaFormat("PORTAL_IP_GROUP", ipGroupData);
      this.storePortal(portalData);
   }

   @Override
   public void storePortalLocation(Collection<DataFormat> locationData) throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      portalData.putChildViaFormat("PORTAL_LOCATION", locationData);
      this.storePortal(portalData);
   }

   @Override
   public void storePortalUserThreatActor(Collection<DataFormat> userThreatActorData) throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      portalData.putChildViaFormat("PORTAL_USER_THREAT_ACTOR", userThreatActorData);
      this.storePortal(portalData);
   }

   @Override
   public void storePortalConfiguration(Collection<DataFormat> configurationDataCollection) throws WAFAgentException {
      DataFormat portalData = this.getPortal();
      portalData.putChildViaFormat("CONFIGURATION", configurationDataCollection);
      this.storePortal(portalData);
   }

   private DataFormat getOrCreateAppProtections() throws WAFAgentException {
      DataFormat appProtectionsData = this.getAppProtectionsData();
      if (appProtectionsData == null) {
         appProtectionsData = this.getFormatter().newInstance();
      }

      return appProtectionsData;
   }

   private DataFormat getOrCreateProtectionPolicy() throws WAFAgentException {
      DataFormat appProtectionsData = this.getProtectionPolicy();
      if (appProtectionsData == null) {
         appProtectionsData = this.getFormatter().newInstance();
      }

      return appProtectionsData;
   }

   protected void storeAppProtections(DataFormat appProtection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   protected void storeProtectionPolicy(DataFormat appProtection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   protected void storeJavaInstrumentationConfig(Collection<DataFormat> javaInstrumentationConfigDataCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }
}
