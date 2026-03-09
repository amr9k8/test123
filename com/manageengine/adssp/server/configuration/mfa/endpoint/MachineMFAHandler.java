package com.manageengine.adssp.server.configuration.mfa.endpoint;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.agent.AgentTaskExecutor;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentAPIHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class MachineMFAHandler {
   private static Logger logger = Logger.getLogger(MachineMFAHandler.class.getName());
   public static final String ENFORCE_MFA_WHEN_TRUSTED = "IS_MFA_ENFORCED_EVEN_TRUSTED";
   public static final Hashtable<Long, Object> MACHINE_MFA_SUPPORTED_AUTHS_MAP = new Hashtable<>();
   public static final Hashtable<Long, Object> OFFLINE_MFA_SUPPORTED_AUTHS_MAP;

   public static boolean isEnforced(String machineName, String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "COMPUTER_NAME"), machineName, 0));
         DataObject dObj = CommonUtil.getPersistence().get("AgentComputerDetails", crit);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow("AgentComputerDetails");
            return (Boolean)row.get("IS_MFA_ENFORCED");
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "MachineMFAHandler :: isEnforced :: Exception - ", (Throwable)var5);
      }

      return false;
   }

   public static boolean isEnforced(String agentId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_ID"), agentId, 0);
         DataObject dObj = CommonUtil.getPersistence().get("AgentComputerDetails", crit);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow("AgentComputerDetails");
            return (Boolean)row.get("IS_MFA_ENFORCED");
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "MachineMFAHandler :: isEnforced :: Exception - ", (Throwable)var4);
      }

      return false;
   }

   public static Boolean setEnforcedStatusDB(String[] objectGUID, boolean isMachineMFAEnforced) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), objectGUID, 8);
         DataObject dObj = DBUtil.getDataObject("AgentComputerDetails", crit);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("AgentComputerDetails");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               row.set("IS_MFA_ENFORCED", isMachineMFAEnforced);
               dObj.updateRow(row);
            }

            CommonUtil.getPersistence().update(dObj);
            return true;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "MachineMFAHandler :: setEnforcedStatusDB :: Exception - ", (Throwable)var6);
      }

      return false;
   }

   public static void setEnforcedStatusAgent(String objGuid, Properties customProps) {
      String status = new String();

      try {
         Properties machineProp = AgentSchedulerUtil.getDetails(objGuid);
         machineProp.put("isMachineMFAEnforced", customProps.get("IS_MFA_ENFORCED"));
         machineProp.setProperty("installAction", "enforce_mfa");
         if (!machineProp.isEmpty()) {
            String installWithDBVal = (String)AgentSchedulerHandler.getCustomPropValue("INSTALL_WITH");
            String installWith = installWithDBVal.equalsIgnoreCase("1") ? "sAMAccountName" : "dNSHostName";
            String os = machineProp.getProperty("os");
            if (GinaUtil.isMac(os)) {
               ArrayList arrList = com.adventnet.sym.adsm.common.server.util.CommonUtil.getDomainUserDetails(machineProp.getProperty("domainName"));
               if (arrList.size() > 0) {
                  GinaUtil.installMacPackage(machineProp, (String)arrList.get(0), (String)arrList.get(1), installWith);
                  status = machineProp.getProperty("installStatus");
               }
            } else if (GinaUtil.isWindows(os)) {
               customProps.put("MACHINE_MFA_USAGE_SCENARIO_MASK", String.valueOf(AgentSchedulerHandler.getCustomPropValue("MACHINE_MFA_USAGE_SCENARIO_MASK")));
               status = ADHandler.UpdateRegistry(machineProp.getProperty(installWith), customProps, machineProp.getProperty("domainName"), true);
            } else if (GinaUtil.isSupportedLinuxDistro(os)) {
               ArrayList arrList = com.adventnet.sym.adsm.common.server.util.CommonUtil.getDomainUserDetails(machineProp.getProperty("domainName"));
               if (arrList.size() > 0) {
                  AgentTaskExecutor.handleRemoteTask(machineProp, (String)arrList.get(0), (String)arrList.get(1), installWith);
                  status = machineProp.getProperty("installStatus");
               }
            } else {
               logger.log(Level.INFO, "Unknown OS, skipping push with failure status");
               machineProp.put("installStatus", "adssp_configuration_gina_mac_error_unsupported_os");
            }
         }
      } catch (ADSSPException var8) {
         status = var8.getMessage();
      } catch (Exception var9) {
         status = "adssp.config.management.custom_text.remreg_not_connect";
         logger.log(Level.SEVERE, "MachineMFAHandler :: setEnforcedStatusAgent :: Exception - ", (Throwable)var9);
      }

      customProps.put("status", status);
   }

   public static boolean isMFAEnforcedEvenTrusted(String machineName, String domainName) {
      return isMFAEnforcedEvenTrusted(machineName, domainName, false);
   }

   public static boolean isMFAEnforcedEvenTrusted(String machineName, String domainName, boolean isLocalUserAccount) {
      try {
         String columnName = isLocalUserAccount ? "WORKGROUP_NAME" : "DOMAIN_NAME";
         Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", columnName), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "COMPUTER_NAME"), machineName, 0));
         DataObject dObj = CommonUtil.getPersistence().get("AgentComputerDetails", crit);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow("AgentComputerDetails");
            return (Boolean)row.get("IS_MFA_ENFORCED_EVEN_TRUSTED") && (Boolean)row.get("IS_MFA_ENFORCED");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "MachineMFAHandler :: isMFAEnforcedEvenTrusted :: Exception - ", (Throwable)var7);
      }

      return false;
   }

   public static Long getEnforcedComputersCount(boolean isLocalUserDomain) {
      Long enforcedComputersCount = 0L;

      try {
         Criteria criteria = new Criteria(Column.getColumn("AgentComputerDetails", "IS_MFA_ENFORCED"), true, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("AgentComputerDetails", "DOMAIN_NAME"), null, isLocalUserDomain ? 0 : 1));
         criteria = criteria.and(new Criteria(Column.getColumn("AgentComputerDetails", "WORKGROUP_NAME"), null, isLocalUserDomain ? 1 : 0));
         enforcedComputersCount = new Long(DBUtil.getRowsCount("AgentComputerDetails", criteria));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "MachineMFAHandler :: getEnforcedComputersCount :: Exception - ", (Throwable)var3);
      }

      return enforcedComputersCount;
   }

   public static boolean isMFARequestTrusted(JSONObject requestObject) {
      boolean isOfflineLimitReached = OfflineMFAHandler.isLimitReachedMFARequest(requestObject);
      String machineDomainName = requestObject.has("MACHINE_DOMAIN_NAME")
         ? requestObject.optString("MACHINE_DOMAIN_NAME")
         : requestObject.optString("domain_name");
      String machineName = requestObject.optString("machineName");
      Long policyId = requestObject.optLong("PolicyId");
      Long userLoginId = requestObject.optLong("LOGIN_ID");
      Boolean isLocalUserAccount = requestObject.optBoolean("isLocalUserAccount");
      if (isOfflineLimitReached) {
         logger.log(Level.INFO, "MachineMFAHandler::isMFATrusted - Bypassing MFA not allowed since user's offline limit is Reached");
         return false;
      } else if (isMFAEnforcedEvenTrusted(machineName, machineDomainName, isLocalUserAccount)) {
         logger.log(Level.INFO, "MachineMFAHandler::isMFATrusted - Bypassing MFA not allowed since MFA Enforced even trusted flag is enabled");
         return false;
      } else {
         String domainName = isLocalUserAccount ? "localusers.domain" : requestObject.optString("domain_name");
         String userName = requestObject.optString("user_name");
         String machineMFAUsageScenario = requestObject.optString("mfaUsageScenario");
         Integer mfaUsageScenarioBitVal = MFAUtil.getBitValueForScenario(machineMFAUsageScenario);
         Integer machineMFATrustedScenarioVal = mfaUsageScenarioBitVal != null
               && mfaUsageScenarioBitVal == MFAConstants.MachineMFAUsageScenario.RDP_CLIENT.getBitValue()
            ? mfaUsageScenarioBitVal
            : null;
         if (!MFAUtil.getRequiredPCValue(policyId, "ENDPOINT_MFA_TRUST_VALIDITY", "SSPSecurity").equals("0")) {
            if (!StringUtil.isEmpty(machineName)
               && MFAUtil.isSystemTrustedForMFA(userName, domainName, requestObject.optString("UNIQUE_MAPPING_ID", null), machineMFATrustedScenarioVal)) {
               String version = requestObject.optString("version");
               String typeOfOS = requestObject.optString("OS");
               int[] versionMapInt = LogonAgentInstallationHandler.parseAgentVersion(version);
               Boolean isOfflineMfaEnabled = LogonAgentInstallationHandler.isAgentVersionSupported(
                  versionMapInt, typeOfOS, new int[]{6, 3, 0}, null, new int[]{3, 0, 0}
               );
               if (isOfflineMfaEnabled
                  && MFAConfigurationHandler.isMFAEnabledForPolicy("OFFLINE_LOGIN", "MACHINE", policyId)
                  && OfflineMFAHandler.isEnrollmentForced(userLoginId, policyId, LogonAgentAPIHandler.getCurrentAgentId())) {
                  logger.log(
                     Level.INFO,
                     "MachineMFAHandler::isMFATrusted - Bypassing MFA not allowed since user is not enrolled for offline and offline enrollment is forced for the user"
                  );
                  return false;
               } else {
                  logger.log(Level.INFO, "MachineMFAHandler::isMFATrusted - Bypassing MFA since machine is trusted");
                  return true;
               }
            } else {
               logger.log(
                  Level.INFO,
                  "MachineMFAHandler::isMFATrusted - Bypassing MFA not allowed since machine is not trusted or trust is expired for the machine: "
                     + machineName
               );
               return false;
            }
         } else {
            logger.log(Level.INFO, "MachineMFAHandler::isMFATrusted - Bypassing MFA not allowed since trust is not enabled for the policy ID:" + policyId);
            return false;
         }
      }
   }

   public static JSONObject getRegistrySyncValues(String osType) {
      JSONObject registryValue = new JSONObject();
      if (StringUtil.isEmpty(osType)) {
         return registryValue;
      } else {
         Properties customProps = GinaUtil.getAgentCustomizationParams();
         String[] customPropList = "Windows".equalsIgnoreCase(osType)
            ? LogonAgentUtils.WINDOWS_REGISTRY_SYNC_PROPS
            : ("macOS".equalsIgnoreCase(osType) ? LogonAgentUtils.MACOS_REGISTRY_SYNC_PROPS : LogonAgentUtils.LINUX_REGISTRY_SYNC_PROPS);
         String[] agentInstallParams = "Windows".equalsIgnoreCase(osType)
            ? LogonAgentUtils.WINDOWS_REGISTRY_SYNC_PARAMS
            : ("macOS".equalsIgnoreCase(osType) ? LogonAgentUtils.MACOS_REGISTRY_SYNC_PARAMS : LogonAgentUtils.LINUX_REGISTRY_SYNC_PARAMS);

         for (int i = 0; i < customPropList.length; i++) {
            if (customProps.get(customPropList[i]) != null) {
               String customPropValue = customProps.remove(customPropList[i]).toString();
               if (customPropValue != null && !customPropValue.equalsIgnoreCase("")) {
                  registryValue.put(agentInstallParams[i], customPropValue);
               }
            }
         }

         return registryValue;
      }
   }

   static {
      try {
         MACHINE_MFA_SUPPORTED_AUTHS_MAP.put(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, new HashMap<String, Object>() {
            {
               this.put("Windows", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "6.11");
                  }
               });
               this.put("macOS", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "false");
                  }
               });
               this.put("Linux", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "false");
                  }
               });
            }
         });
         MACHINE_MFA_SUPPORTED_AUTHS_MAP.put(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, new HashMap<String, Object>() {
            {
               this.put("Windows", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "6.13");
                  }
               });
               this.put("macOS", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "3.5");
                  }
               });
               this.put("Linux", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "3.5");
                  }
               });
            }
         });
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "MachineMFAHandler :: MACHINE_MFA_SUPPORTED_AUTHS_MAP - Exception", (Throwable)var2);
      }

      OFFLINE_MFA_SUPPORTED_AUTHS_MAP = new Hashtable<>();

      try {
         OFFLINE_MFA_SUPPORTED_AUTHS_MAP.put(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID, new HashMap<String, Object>() {
            {
               this.put("Windows", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "6.13");
                  }
               });
               this.put("macOS", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "3.5");
                  }
               });
               this.put("Linux", new HashMap<String, String>() {
                  {
                     this.put("IS_SUPPORTED", "true");
                     this.put("version", "3.5");
                  }
               });
            }
         });
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "MachineMFAHandler :: OFFLINE_MFA_SUPPORTED_AUTHS_MAP - Exception", (Throwable)var1);
      }
   }
}
