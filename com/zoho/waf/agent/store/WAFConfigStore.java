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

public abstract class WAFConfigStore {
   private static final Logger LOGGER = Logger.getLogger(WAFConfigStore.class.getName());
   protected static final String APP_CONFIGURATION = "CONFIGURATION";
   protected static final String PORTAL_CONFIGURATION = "CONFIGURATION";

   public abstract FormatFactory getFormatter();

   public abstract DataFormat getPortal() throws WAFAgentException;

   public abstract DataFormat getApp() throws WAFAgentException;

   public abstract DataFormat getAgent() throws WAFAgentException;

   public abstract DataFormat getProtectionPolicy() throws WAFAgentException;

   public abstract Collection<DataFormat> getAppConfiguration() throws WAFAgentException;

   public abstract Collection<DataFormat> getPortalConfiguration() throws WAFAgentException;

   public DataFormat getDefaultAppProtection() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromResource("/default-app-protection.xml");
      } catch (GeneralException var2) {
         LOGGER.log(
            Level.SEVERE,
            "Default App protection read failed. Resource Name : {0} and Exception: {1}",
            new Object[]{"/default-app-protection.xml", var2.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_DEFAULT_CONFIG_READ_FAILED, var2);
      }
   }

   public abstract DataFormat getAppProtection() throws WAFAgentException;

   public abstract Collection<DataFormat> getAppRegex() throws WAFAgentException;

   public abstract Collection<DataFormat> getAppDefaultReqHeaders() throws WAFAgentException;

   public abstract Collection<DataFormat> getAppDefaultParams() throws WAFAgentException;

   public abstract Collection<DataFormat> getAppDefaultCookie() throws WAFAgentException;

   public DataFormatIterator getDefaultAPIProtections() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataIteratorFromResource("/default-api-protections.xml");
      } catch (GeneralException var2) {
         LOGGER.log(
            Level.SEVERE,
            "Default API protections read failed. Resource Name : {0} and Exception: {1}",
            new Object[]{"/default-api-protections.xml", var2.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_DEFAULT_CONFIG_READ_FAILED, var2);
      }
   }

   public abstract DataFormatIterator getPortalProtectionPolicy() throws WAFAgentException;

   public abstract DataFormatIterator getAppProtectionPolicy() throws WAFAgentException;

   public abstract DataFormatIterator getAPIProtectionPolicy() throws WAFAgentException;

   public abstract DataFormatIterator getAppAPIProtections() throws WAFAgentException;

   public abstract DataFormatIterator getAppRoleFeatureOperations() throws WAFAgentException;

   public abstract Collection<DataFormat> getAppAPI() throws WAFAgentException;

   public abstract Collection<DataFormat> getAppTemplates() throws WAFAgentException;

   public DataFormat getDefaultProtectionPolicy() throws WAFAgentException {
      try {
         return WAFConfigStoreUtil.getDataFromResource("/default-protection-policy.xml");
      } catch (GeneralException var2) {
         LOGGER.log(
            Level.SEVERE,
            "Default protection policy read failed. Resource Name : {0} and Exception: {1}",
            new Object[]{"/default-protection-policy.xml", var2.getMessage()}
         );
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_DEFAULT_CONFIG_READ_FAILED, var2);
      }
   }

   public abstract Collection<DataFormat> getPolicy() throws WAFAgentException;

   public abstract Collection<DataFormat> getAppUserThreatActor() throws WAFAgentException;

   public abstract Collection<DataFormat> getPortalIPGroup() throws WAFAgentException;

   public abstract Collection<DataFormat> getPortalUserThreatActor() throws WAFAgentException;

   public abstract Collection<DataFormat> getPortalLocation() throws WAFAgentException;

   public void storePortal(DataFormat portalData) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeApp(DataFormat appData) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAgent(DataFormat agentData) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppConfiguration(Collection<DataFormat> configurationDataCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppProtection(DataFormat appProtectionData) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppRegexes(Collection<DataFormat> regexDataCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppDefaultReqHeaders(Collection<DataFormat> defaultReqHeaderDataCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppDefaultParams(Collection<DataFormat> defaultParamDataCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppDefaultCookie(Collection<DataFormat> defaultCookieDataCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppAPIProtections(Collection<DataFormat> apiProtectionCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storePortalProtectionPolicy(Collection<DataFormat> appProtectionPolicyCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppProtectionPolicy(Collection<DataFormat> appProtectionPolicyCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAPIProtectionPolicy(Collection<DataFormat> apiProtectionPolicyCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppRoleFeatureOperations(DataFormatIterator roleFeatureOperationDataIterator) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppAPI(Collection<DataFormat> apiDataCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppTemplates(Collection<DataFormat> templates) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storePolicy(Collection<DataFormat> policyDataCollection) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storeAppUserThreatActor(Collection<DataFormat> userThreatActorData) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storePortalIPGroup(Collection<DataFormat> ipGroupData) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storePortalLocation(Collection<DataFormat> portalLocationData) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storePortalUserThreatActor(Collection<DataFormat> userThreatActorData) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }

   public void storePortalConfiguration(Collection<DataFormat> configuration) throws WAFAgentException {
      throw new WAFAgentException(GeneralErrorCode.UNSUPPORTED_OPERATION);
   }
}
