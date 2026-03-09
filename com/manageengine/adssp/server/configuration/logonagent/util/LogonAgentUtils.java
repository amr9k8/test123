package com.manageengine.adssp.server.configuration.logonagent.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.notifications.NotificationConstants.Icon;
import com.manageengine.ads.fw.common.util.StringUtil.SecureRandomDRBGType;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainListener;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.HashUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogonAgentUtils {
   private static Logger logger = Logger.getLogger(LogonAgentUtils.class.getName());
   public static final String BIN_LOCATION;
   public static final String AGENT_CONF_FILE;
   public static final String LINUX_LOGON_AGENT_DEPENDENCIES_PATH;
   public static final String LINUX_LOGON_AGENT_WEBKIT2_GREETERS_ZIP_PATH;
   public static final String LINUX_LOGON_AGENT_WEBKIT2_GREETERS_FOLDER_PATH;
   public static final String LINUX_LOGON_AGENT_WEBKIT2_GREETERS_DOWNLOAD_URL = "https://download.manageengine.com/products/self-service-password/res/ADSSP_LinuxAgent_LightDMWebkit2Greeters.zip";
   public static final String LINUX_LOGON_AGENT_WEBKIT2_GREETERS_FILE_CHECKSUM = "93372c4788c2278c5df299cb653a03fa9ea5c7bc249e16b46f7a3eb8b434f3ab";
   public static final String[] WINDOWS_AGENT_INSTALL_PARAMS;
   public static final String[] WINDOWS_AGENT_CUSTOM_PROPS;
   public static final String[] WINDOWS_REGISTRY_SYNC_PROPS;
   public static final String[] WINDOWS_REGISTRY_SYNC_PARAMS;
   public static final String[] MACOS_REGISTRY_SYNC_PROPS;
   public static final String[] MACOS_REGISTRY_SYNC_PARAMS;
   public static final String[] LINUX_REGISTRY_SYNC_PROPS;
   public static final String[] LINUX_REGISTRY_SYNC_PARAMS;
   public static final String[] WORKGROUP_AGENT_INSTALL_PARAMS;
   public static final String[] WORKGROUP_AGENT_CUSTOM_PROPS;
   public static final String[] WORKGROUP_EXCLUDE_PARAMS;
   public static final String[] MAC_AGENT_CUSTOM_PROPS;
   public static final String[] MAC_AGENT_INSTALL_PARAMS;
   public static final String[] LINUX_AGENT_INSTALL_PARAMS;
   public static final String[] LINUX_AGENT_CUSTOM_PROPS;
   public static final HashMap<String, String> INSTALLATION_KEY_APP_NAMES;
   public static final String[] SUPPORTED_LINUX_DISTROS;

   public static native String getEncryptedKey(String var0);

   public static native String getEncryptedText(String var0, String var1);

   public static native String getDecryptedText(String var0, String var1);

   public static String encryptKey(String plainKey) {
      try {
         return getEncryptedKey(plainKey);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "LogonAgentUtils :: encryptKey : Exception - ", var2.getMessage());
         return null;
      }
   }

   public static String regenerateInstallationKey(String os) {
      try {
         String key = INSTALLATION_KEY_APP_NAMES.get(os);
         Criteria c1 = new Criteria(Column.getColumn("SSPProtectedAppAPIs", "APP_NAME"), key, 0);
         DataObject dataObject = DBUtil.getDataObject("SSPProtectedAppAPIs", c1);
         logger.log(Level.INFO, "LogonAgentUtils :: regenerateInstallationKey - Generating new API secret key for " + os);
         String installationKey = StrUtil.generateUniqueCode(
            40, "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", SecureRandomDRBGType.CTR_DRBG
         );
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("SSPProtectedAppAPIs", c1);
            row.set("SECRET_KEY", installationKey);
            row.set("GENERATED_TIME", System.currentTimeMillis());
            dataObject.updateRow(row);
         } else {
            Row row = new Row("SSPProtectedAppAPIs");
            row.set("APP_NAME", key);
            row.set("SECRET_KEY", installationKey);
            row.set("GENERATED_TIME", System.currentTimeMillis());
            dataObject.addRow(row);
         }

         DBUtil.getPersistence().update(dataObject);
         return installationKey;
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "LogonAgentUtils :: regenerateInstallationKey : Exception - ", var6.getMessage());
         return null;
      }
   }

   public static String getInstallationKey(String os, boolean isRegenerateIfNotExists) {
      try {
         String key = INSTALLATION_KEY_APP_NAMES.get(os);
         String installationKey = null;
         Criteria c1 = new Criteria(Column.getColumn("SSPProtectedAppAPIs", "APP_NAME"), key, 0);
         DataObject dataObject = DBUtil.getDataObject("SSPProtectedAppAPIs", c1);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("SSPProtectedAppAPIs", c1);
            installationKey = (String)row.get("SECRET_KEY");
         } else if (isRegenerateIfNotExists) {
            installationKey = StrUtil.generateUniqueCode(40, "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", SecureRandomDRBGType.CTR_DRBG);
            Row row = new Row("SSPProtectedAppAPIs");
            row.set("APP_NAME", key);
            row.set("SECRET_KEY", installationKey);
            row.set("GENERATED_TIME", System.currentTimeMillis());
            dataObject.addRow(row);
            DBUtil.getPersistence().update(dataObject);
         }

         return installationKey;
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "LogonAgentUtil :: getInstallationKey : Exception - ", var7.getMessage());
         return null;
      }
   }

   public static Long getInstallationKeyID(String os) {
      try {
         String key = INSTALLATION_KEY_APP_NAMES.get(os);
         Long installationKeyId = null;
         JSONObject colValues = DBUtil.getColumnsValue(
            "SSPProtectedAppAPIs", new String[]{"APP_ID"}, new Criteria(Column.getColumn("SSPProtectedAppAPIs", "APP_NAME"), key, 0)
         );
         if (colValues != null) {
            installationKeyId = colValues.optLong("APP_ID");
         }

         return installationKeyId;
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "LogonAgentUtil :: getInstallationKeyID : Exception - ", var4.getMessage());
         return null;
      }
   }

   public static JSONObject getInstallationKeys(boolean isRegenerateIfNotExists) {
      JSONObject installationKeys = new JSONObject();

      try {
         for (String key : INSTALLATION_KEY_APP_NAMES.keySet()) {
            installationKeys.put(INSTALLATION_KEY_APP_NAMES.get(key), getInstallationKey(key, isRegenerateIfNotExists));
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "LogonAgentUtils :: getInstallationKeys : Exception - ", var4.getMessage());
      }

      return installationKeys;
   }

   public static String getAccessKey(String agentId) {
      try {
         JSONObject colValues = DBUtil.getColumnsValue(
            "AgentComputerDetails", new String[]{"ACCESS_KEY"}, new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_ID"), agentId, 0)
         );
         if (colValues != null) {
            return colValues.optString("ACCESS_KEY");
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "LogonAgentUtils :: getAccessKey : Exception - ", var2.getMessage());
      }

      return null;
   }

   public static Boolean isDeprecatedAPIsRestricted() {
      return Boolean.valueOf(ADSSPPersUtil.getSyMParameter("RESTRICT_LOGON_AGENT_DEPRECATED_APIS"));
   }

   public static void cleanUpUnusedAgents(String domainName) {
      try {
         String compTableName = DomainUtil.getDomainComputerTableName(domainName);
         String daysString = ADSSPPersUtil.getSyMParameter("PURGE_PERIOD_FOR_UNUSED_AGENT_DETAILS");
         int noOfDays = daysString != null ? Integer.parseInt(daysString) : 365;
         Calendar cal = Calendar.getInstance();
         cal.add(6, -1 * noOfDays);
         DeleteQuery deleteQuery = new DeleteQueryImpl("AgentComputerDetails");
         Join join = new Join("AgentComputerDetails", compTableName, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         deleteQuery.addJoin(join);
         Criteria criteria = new Criteria(Column.getColumn(compTableName, "OBJECT_GUID"), null, 0);
         criteria = criteria.and(new Criteria(new Column("AgentComputerDetails", "DOMAIN_NAME"), domainName, 0));
         criteria = criteria.and(new Criteria(new Column("AgentComputerDetails", "LAST_ACCESSED_TIMESTAMP"), cal.getTimeInMillis(), 7));
         deleteQuery.setCriteria(criteria);
         DBUtil.getPersistence().delete(deleteQuery);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "LogonAgentUtils :: cleanUpAgentComputerDetails : Exception - ", var8.getMessage());
      }
   }

   public static void updateLastAccessTime(String agentId) {
      try {
         com.manageengine.ads.fw.common.db.DBUtil.updateColumn(
            "AgentComputerDetails",
            new Criteria(new Column("AgentComputerDetails", "AGENT_ID"), agentId, 0),
            "LAST_ACCESSED_TIMESTAMP",
            String.valueOf(System.currentTimeMillis())
         );
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "LogonAgentUtils :: updateLastAccessTime : Exception - ", (Throwable)var2);
      }
   }

   public static JSONObject generateAccessKey() {
      JSONObject accesskeyDetails = new JSONObject();

      try {
         String agentID = StringUtil.getUniqueToken();
         String accessKey = HashUtil.getHashValue(
            (StrUtil.generateUniqueCode(40, "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", SecureRandomDRBGType.CTR_DRBG)
                  + agentID
                  + System.currentTimeMillis())
               .getBytes(StandardCharsets.UTF_8),
            "SHA-256"
         );
         accesskeyDetails.put("AGENT_ID", agentID);
         accesskeyDetails.put("ACCESS_KEY", accessKey);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "LogonAgentUtil :: getAccessKey : Exception - ", var3.getMessage());
      }

      return accesskeyDetails;
   }

   public static boolean isMac(String os) {
      boolean isMac = false;

      try {
         isMac = os != null && !os.equals("") && (os.toLowerCase().indexOf("macos") != -1 || os.toLowerCase().indexOf("mac os x") != -1);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "::Exception in the isMac::" + var3.getMessage());
      }

      return isMac;
   }

   public static boolean isWindows(String os) {
      boolean isWindows = false;

      try {
         isWindows = os != null && !os.equals("") && os.toLowerCase().indexOf("windows") != -1;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "::Exception in the isWindows::" + var3.getMessage());
      }

      return isWindows;
   }

   public static boolean isSupportedLinuxDistro(String os) {
      if (!StringUtil.isEmpty(os)) {
         for (String distro : SUPPORTED_LINUX_DISTROS) {
            if (os.toLowerCase().contains(distro)) {
               return true;
            }
         }
      }

      return false;
   }

   public static JSONObject getAgentPackageDetails() {
      JSONObject pkgDetails = new JSONObject();

      try {
         Properties installProp = new Properties();
         File installFile = new File(AGENT_CONF_FILE);
         if (installFile.exists()) {
            installProp.load(new FileInputStream(installFile));
            pkgDetails.put("WINDOWS_AGENT_VERSION", installProp.getProperty("gina.package.version"));
            pkgDetails.put("MAC_AGENT_VERSION", installProp.getProperty("mac.package.version"));
            pkgDetails.put("LINUX_AGENT_VERSION", installProp.getProperty("linux.package.version"));
            pkgDetails.put("MANDATORY_WINDOWS_AGENT_VERSION", installProp.getProperty("gina.mandatory.package.version"));
            pkgDetails.put("MANDATORY_MAC_AGENT_VERSION", installProp.getProperty("mac.mandatory.package.version"));
            pkgDetails.put("MANDATORY_LINUX_AGENT_VERSION", installProp.getProperty("linux.mandatory.package.version"));
            pkgDetails.put(
               "AGENT_UPDATE_NOTIFICATION_TYPE",
               !StringUtil.isEmpty(installProp.getProperty("notification_center.logon_agent.notification_type"))
                  ? installProp.getProperty("notification_center.logon_agent.notification_type").toUpperCase()
                  : Icon.WARNING
            );
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "LogonAgentUtil :: getAgentPackageDetails : Exception - ", var3.getMessage());
      }

      return pkgDetails;
   }

   public static boolean isDeprecatedVersionInstalled(int[] inputVersionMap, int[] mandatoryAgentVer) {
      Boolean isDeprecatedVersionInstalled = false;

      for (int i = 0; i < inputVersionMap.length; i++) {
         if (inputVersionMap[i] != mandatoryAgentVer[i] && inputVersionMap[i] <= mandatoryAgentVer[i]) {
            isDeprecatedVersionInstalled = true;
         }
      }

      return isDeprecatedVersionInstalled;
   }

   public static LicenseComponentUtil.LICENSE_FEATURES getWindowsFeatureType(Integer mfaUsageScenarioBitVal) {
      LicenseComponentUtil.LICENSE_FEATURES feature = LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA;
      if (mfaUsageScenarioBitVal != null) {
         if (mfaUsageScenarioBitVal == MFAConstants.MachineMFAUsageScenario.RDP_CLIENT.getBitValue()
            || mfaUsageScenarioBitVal == MFAConstants.MachineMFAUsageScenario.RDP.getBitValue()) {
            feature = LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_RDP_MFA;
         } else if (mfaUsageScenarioBitVal == MFAConstants.MachineMFAUsageScenario.UAC.getBitValue()) {
            feature = LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_UAC_MFA;
         } else if (mfaUsageScenarioBitVal == MFAConstants.MachineMFAUsageScenario.UNLOCK.getBitValue()) {
            feature = LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_UNLOCK_MFA;
         }
      }

      return feature;
   }

   public static void setSystemMFASession(HttpServletRequest request, HttpSession session) {
      if (MFAUtil.hasWinTFARequest(request)) {
         session.setAttribute("isWinLogTFA", true);
      } else if (MFAUtil.hasMacTFARequest(request)) {
         session.setAttribute("isMACLogonTFA", true);
      } else if (MFAUtil.hasLinuxTFARequest(request)) {
         session.setAttribute("isLinuxLogonTFA", true);
      } else if (MFAUtil.hasOWATFARequest(request)) {
         session.setAttribute("isOWALogonTFA", true);
      }

      if (request.getParameter("machineName") != null) {
         session.setAttribute("machineName", request.getParameter("machineName"));
      }

      if (request.getParameter("machineDomainName") != null) {
         String machineDomainName = request.getParameter("machineDomainName");
         JSONObject domainDetails = DomainHandler.getDomainDetails(machineDomainName);
         machineDomainName = domainDetails.has("DOMAIN_NAME") ? domainDetails.optString("DOMAIN_NAME", null) : machineDomainName;
         session.setAttribute("machineDomainName", machineDomainName);
      }

      if (request.getParameter("parent") != null) {
         session.setAttribute("parent", request.getParameter("parent"));
      }

      if (request.getParameter("machineMFAUsageScenario") != null) {
         session.setAttribute("machineMFAUsageScenario", request.getParameter("machineMFAUsageScenario"));
      }

      LicenseComponentUtil.LICENSE_FEATURES offlineMFAFeature = LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA;
      if (LicenseComponentUtil.isFeatureLicensed(offlineMFAFeature)) {
         session.setAttribute(
            "isOfflineMfaEnabled",
            request.getParameter("isOfflineMfaEnabled") != null ? Boolean.parseBoolean(request.getParameter("isOfflineMfaEnabled")) : false
         );
      } else {
         logger.log(
            Level.INFO, "LogonAgentUtils :: setSystemMFASession : feature is not allowed for the current license : " + offlineMFAFeature.getFeatureName()
         );
      }

      session.setAttribute("SYSTEM_MFA_KEY", request.getParameter("userName") + "@" + request.getParameter("domainName"));
   }

   public static Long getOsType(String osType) {
      try {
         Long osTypeId = null;
         JSONObject colValues = DBUtil.getColumnsValue(
            "SSPGinaOsTypes", new String[]{"OS_TYPE_ID"}, new Criteria(Column.getColumn("SSPGinaOsTypes", "OS_TYPE"), osType, 0)
         );
         if (colValues != null) {
            osTypeId = colValues.optLong("OS_TYPE_ID");
         }

         return osTypeId;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "LogonAgentUtil :: getOsType : Exception - ", var3.getMessage());
         return null;
      }
   }

   public static void downloadLinuxAgentDependencies() {
      try {
         File webkitPath = new File(LINUX_LOGON_AGENT_WEBKIT2_GREETERS_FOLDER_PATH);
         if (!webkitPath.exists()) {
            (new Thread() {
                  @Override
                  public void run() {
                     try {
                        LogonAgentUtils.logger
                           .log(Level.INFO, "LogonAgentUtil :: downloadLogonAgentDependencies : Going to download the linux logon agent dependencies....");
                        FileUtil.downloadFile(
                           "https://download.manageengine.com/products/self-service-password/res/ADSSP_LinuxAgent_LightDMWebkit2Greeters.zip",
                           LogonAgentUtils.LINUX_LOGON_AGENT_WEBKIT2_GREETERS_ZIP_PATH
                        );
                        if (!FileUtil.isValidChecksum(
                           LogonAgentUtils.LINUX_LOGON_AGENT_WEBKIT2_GREETERS_ZIP_PATH,
                           "93372c4788c2278c5df299cb653a03fa9ea5c7bc249e16b46f7a3eb8b434f3ab",
                           "SHA-256"
                        )) {
                           throw new ADSSPException("INVALID_CHECKSUM");
                        }

                        com.manageengine.ads.fw.onpremise.util.FileUtil.unZip(
                           LogonAgentUtils.LINUX_LOGON_AGENT_WEBKIT2_GREETERS_ZIP_PATH, LogonAgentUtils.LINUX_LOGON_AGENT_WEBKIT2_GREETERS_FOLDER_PATH
                        );
                        LogonAgentUtils.logger
                           .log(Level.INFO, "LogonAgentUtil :: downloadLogonAgentDependencies : Download successfully completed and files are extracted");
                     } catch (ADSSPException var6) {
                        LogonAgentUtils.logger.log(Level.SEVERE, ":: Exception in downloadLinuxAgentDependencies ::" + var6.getMessage(), (Throwable)var6);
                     } catch (Exception var7) {
                        LogonAgentUtils.logger
                           .log(Level.SEVERE, "LogonAgentUtil :: downloadLogonAgentDependencies : Download failed - " + var7.getMessage(), (Throwable)var7);
                     } finally {
                        com.manageengine.ads.fw.onpremise.util.FileUtil.deleteFile(LogonAgentUtils.LINUX_LOGON_AGENT_WEBKIT2_GREETERS_ZIP_PATH);
                     }
                  }
               })
               .start();
         }
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "LogonAgentUtil :: downloadLogonAgentDependencies : Exception - ", var1.getMessage());
      }
   }

   public static int getAgentVersionNumber(String version) {
      ArrayList<Integer> versionMap = new ArrayList<>();
      if (version != null) {
         String[] versionSplit = version.split("\\.");

         for (int i = 0; i < 3; i++) {
            int value = i < versionSplit.length ? Integer.parseInt(versionSplit[i]) : 0;
            versionMap.add(value);
         }
      }

      int[] versionMapInt = versionMap.stream().mapToInt(Integer::intValue).toArray();
      return versionMapInt[0] * 10000 + versionMapInt[1] * 100 + versionMapInt[2] * 1;
   }

   public static boolean isUnsupportedAgentPresent(String osType, String mandatoryAgentVer) {
      return isUnsupportedAgentPresent(osType, mandatoryAgentVer, null);
   }

   public static boolean isUnsupportedAgentPresent(String osType, String mandatoryAgentVer, String domainName) {
      Boolean isUnsupportedAgentPresent = false;

      try {
         Long osId = getOsType(osType);
         Criteria crit = LogonAgentInstallationHandler.getComputersCriteria("INSTALLED");
         crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "OS_TYPE_ID"), osId, 0));
         crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_VERSION_NUMBER"), getAgentVersionNumber(mandatoryAgentVer), 7));
         if (domainName != null) {
            crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "DOMAIN_NAME"), domainName, 0));
         }

         SelectQuery computersQuery = new SelectQueryImpl(new Table("AgentComputerDetails"));
         computersQuery.setCriteria(crit);
         isUnsupportedAgentPresent = DBUtil.getCount(computersQuery) > 0;
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception in the isUnsupportedAgentPresent::" + var7.getMessage());
      }

      return isUnsupportedAgentPresent;
   }

   public static void addToDomainComputersTable(String machineName, String domainName, JSONObject computerDetails) {
      try {
         String domainCompTableName = DomainUtil.getDomainComputerTableName(domainName);
         logger.log(Level.INFO, "Adding the machine - " + machineName + " to the table : " + domainCompTableName);
         Row rowToBeAdded = new Row(domainCompTableName);

         for (int i = 0; i < DomainListener.computerColumns.length; i++) {
            rowToBeAdded.set(DomainListener.computerColumns[i], computerDetails.optString(DomainListener.computerAttribs[i]));
         }

         DataObject obj = DBUtil.getPersistence().constructDataObject();
         obj.addRow(rowToBeAdded);
         DBUtil.getPersistence().add(obj);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in the addToDomainComputersTable::" + var6.getMessage());
      }
   }

   public static JSONObject getComputerDetails(String computerName, String domainName) {
      String domainCompTableName = DomainUtil.getDomainComputerTableName(domainName.toUpperCase());
      JSONObject computerDetails = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn(domainCompTableName, "NAME"), computerName, 0);
         computerDetails = DBUtil.getColumnsValue(domainCompTableName, DomainListener.computerColumns, criteria);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in the getComputerDetails::" + var5.getMessage());
      }

      return computerDetails;
   }

   public static JSONArray getGinaOSList(Long... osTypes) {
      JSONArray osArray = new JSONArray();

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPGinaOsTypes"));
         Join join = new Join("SSPGinaOsTypes", "SSPGinaOsList", new String[]{"OS_TYPE_ID"}, new String[]{"OS_TYPE_ID"}, 1);
         selQuery.addSelectColumn(Column.getColumn(null, "*"));
         selQuery.addJoin(join);
         selQuery.addSortColumn(new SortColumn(Column.getColumn("SSPGinaOsList", "OS_ID"), false));
         Criteria criteria = new Criteria(Column.getColumn("SSPGinaOsTypes", "OS_TYPE_ID"), osTypes, 8);
         selQuery.setCriteria(criteria);
         DataObject obj = CommonUtil.getPersistenceLite().get(selQuery);
         obj.sortRows("SSPGinaOsTypes", new SortColumn[]{new SortColumn(Column.getColumn("SSPGinaOsTypes", "OS_TYPE_ID"), true)});
         if (!obj.isEmpty()) {
            Iterator itr = obj.getRows("SSPGinaOsTypes");

            while (itr.hasNext()) {
               Row osTypesRow = (Row)itr.next();
               JSONObject osTypeDetails = DBUtil.getRowAsJSON(osTypesRow);
               Criteria crit = new Criteria(Column.getColumn("SSPGinaOsList", "OS_TYPE_ID"), osTypeDetails.getLong("OS_TYPE_ID"), 0, false);
               JSONArray list = new JSONArray();
               Iterator it = obj.getRows("SSPGinaOsList", crit);

               while (it.hasNext()) {
                  Row row = (Row)it.next();
                  list.put(DBUtil.getRowAsJSON(row));
               }

               osTypeDetails.put("OS_LIST", list);
               osArray.put(osTypeDetails);
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "getOfflineOSTypes :: Exception - ", (Throwable)var13);
      }

      return osArray;
   }

   static {
      try {
         System.loadLibrary("ADSMSecurity");
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "LogonAgentUtils :: loading ADSMSecurity : Exception - ", var1.getMessage());
      }

      BIN_LOCATION = System.getProperty("user.dir") + File.separator + ".." + File.separator + "bin";
      AGENT_CONF_FILE = System.getProperty("server.home") + File.separator + "conf" + File.separator + "AgentPackage.conf";
      LINUX_LOGON_AGENT_DEPENDENCIES_PATH = System.getProperty("server.home")
         + File.separator
         + "webapps"
         + File.separator
         + "adssp"
         + File.separator
         + "resources"
         + File.separator
         + "dependencies"
         + File.separator
         + "linux-logon-agent";
      LINUX_LOGON_AGENT_WEBKIT2_GREETERS_ZIP_PATH = LINUX_LOGON_AGENT_DEPENDENCIES_PATH + File.separator + "ADSSP_LinuxAgent_LightDMWebkit2Greeters.zip";
      LINUX_LOGON_AGENT_WEBKIT2_GREETERS_FOLDER_PATH = LINUX_LOGON_AGENT_DEPENDENCIES_PATH + File.separator + "webkit2-greeter-themes";
      WINDOWS_AGENT_INSTALL_PARAMS = new String[]{
         "SERVERNAME",
         "PORTNO",
         "INSTALLATION_KEY",
         "BUTTONTEXT",
         "BYPASS",
         "SERVERCONTEXTPATH",
         "FRAMETEXT",
         "GINAHOSTEXCLUDE",
         "MFAENROLLMENTWINDOWTITLE",
         "MFAWINDOWTITLE",
         "PPE_POPUP",
         "PROD_TITLE",
         "RESTRICTBADCERT",
         "SERVERUNREACH",
         "SHOWADSSPLINK",
         "SHOWADSSPTILE",
         "SHOW_SELECTED_TILE",
         "WINDOWSLOGONTFA",
         "MACHINEMFAUSAGESCENARIO",
         "OFFLINEMFA",
         "OFFLINE_WEB_LOGO_NAME",
         "ENFORCE_WIN_LOGON_PPE"
      };
      WINDOWS_AGENT_CUSTOM_PROPS = new String[]{
         "SERVER_NAME",
         "PORT_NO",
         "INSTALLATION_KEY",
         "BUTTON_TEXT",
         "BYPASS_ADSSPSERVER_UNREACH",
         "CONTEXT",
         "FRAME_TEXT",
         "GINA_HOST_EXCLUDE",
         "MFA_ENROLLMENT_WINDOW_TITLE",
         "MFA_WINDOW_TITLE",
         "PPE_POPUP",
         "PROD_TITLE",
         "RESTRICT_BAD_CERT",
         "SERVER_UNREACH",
         "SHOW_ADSSP_LINK",
         "SHOW_ADSSP_TILE",
         "SHOW_SELECTED_TILE",
         "WINDOWS_LOGON_TFA",
         "MACHINE_MFA_USAGE_SCENARIO_MASK",
         "OFFLINE_MFA",
         "OFFLINE_WEB_LOGO_NAME",
         "ENFORCE_WIN_LOGON_PPE"
      };
      WINDOWS_REGISTRY_SYNC_PROPS = new String[]{"BYPASS_ADSSPSERVER_UNREACH", "WINDOWS_LOGON_TFA", "MACHINE_MFA_USAGE_SCENARIO_MASK", "OFFLINE_MFA"};
      WINDOWS_REGISTRY_SYNC_PARAMS = new String[]{"Bypass", "WindowsLogonTFA", "MFAUsageScenarioMask", "OfflineMFA"};
      MACOS_REGISTRY_SYNC_PROPS = new String[]{"BYPASS_ADSSPSERVER_UNREACH", "WINDOWS_LOGON_TFA", "OFFLINE_MFA"};
      MACOS_REGISTRY_SYNC_PARAMS = new String[]{"BYPASS_MFA_SERVERUNREACH", "LOGIN_MFA", "OFFLINE_MFA"};
      LINUX_REGISTRY_SYNC_PROPS = new String[]{"BYPASS_ADSSPSERVER_UNREACH", "WINDOWS_LOGON_TFA"};
      LINUX_REGISTRY_SYNC_PARAMS = new String[]{"bypassMFAServerUnreach", "loginMFA"};
      WORKGROUP_AGENT_INSTALL_PARAMS = new String[]{
         "SERVERNAME",
         "PORTNO",
         "INSTALLATION_KEY",
         "BYPASS",
         "SERVERCONTEXTPATH",
         "GINAHOSTEXCLUDE",
         "MFAENROLLMENTWINDOWTITLE",
         "MFAWINDOWTITLE",
         "PROD_TITLE",
         "RESTRICTBADCERT",
         "SERVERUNREACH",
         "SHOW_SELECTED_TILE",
         "WINDOWSLOGONTFA",
         "MACHINEMFAUSAGESCENARIO",
         "OFFLINEMFA",
         "OFFLINE_WEB_LOGO_NAME"
      };
      WORKGROUP_AGENT_CUSTOM_PROPS = new String[]{
         "SERVER_NAME",
         "PORT_NO",
         "INSTALLATION_KEY",
         "BYPASS_ADSSPSERVER_UNREACH",
         "CONTEXT",
         "GINA_HOST_EXCLUDE",
         "MFA_ENROLLMENT_WINDOW_TITLE",
         "MFA_WINDOW_TITLE",
         "PROD_TITLE",
         "RESTRICT_BAD_CERT",
         "SERVER_UNREACH",
         "SHOW_SELECTED_TILE",
         "WINDOWS_LOGON_TFA",
         "MACHINE_MFA_USAGE_SCENARIO_MASK",
         "OFFLINE_MFA",
         "OFFLINE_WEB_LOGO_NAME"
      };
      WORKGROUP_EXCLUDE_PARAMS = new String[]{"BUTTONTEXT", "FRAMETEXT", "SHOWADSSPLINK", "SHOWADSSPTILE", "ENFORCE_WIN_LOGON_PPE"};
      MAC_AGENT_CUSTOM_PROPS = new String[]{
         "SERVER_NAME",
         "PROD_TITLE",
         "PORT_NO",
         "CONTEXT",
         "RESTRICT_BAD_CERT",
         "WINDOWS_LOGON_TFA",
         "BYPASS_ADSSPSERVER_UNREACH",
         "SERVER_UNREACH",
         "SHOW_ADSSP_LINK",
         "BUTTON_TEXT",
         "INSTALLATION_KEY",
         "OFFLINE_MFA",
         "OFFLINE_WEB_LOGO_NAME"
      };
      MAC_AGENT_INSTALL_PARAMS = new String[]{
         "serverName",
         "prodTitle",
         "portNumber",
         "contextPath",
         "restrictBadCert",
         "loginMFA",
         "bypassMFAServerUnreach",
         "serverUnreachMsg",
         "showRPUALink",
         "buttonText",
         "installationKey",
         "offlineMFA",
         "offlineWebLogoName"
      };
      LINUX_AGENT_INSTALL_PARAMS = new String[]{
         "serverName",
         "portNumber",
         "title",
         "restrictBadCert",
         "loginMFA",
         "bypassMFA",
         "selfService",
         "linkText",
         "contextPath",
         "serverUnreachMsg",
         "forceReboot",
         "installationKey"
      };
      LINUX_AGENT_CUSTOM_PROPS = new String[]{
         "SERVER_NAME",
         "PORT_NO",
         "PROD_TITLE",
         "RESTRICT_BAD_CERT",
         "WINDOWS_LOGON_TFA",
         "BYPASS_ADSSPSERVER_UNREACH",
         "SHOW_ADSSP_LINK",
         "BUTTON_TEXT",
         "CONTEXT",
         "SERVER_UNREACH",
         "FORCE_REBOOT",
         "INSTALLATION_KEY"
      };
      INSTALLATION_KEY_APP_NAMES = new HashMap<String, String>() {
         {
            this.put("WINDOWS", "WINDOWS_INSTALLATION_KEY");
            this.put("MAC", "MAC_INSTALLATION_KEY");
            this.put("LINUX", "LINUX_INSTALLATION_KEY");
         }
      };
      SUPPORTED_LINUX_DISTROS = new String[]{"ubuntu", "centos", "fedora", "redhat", "red hat distro"};
   }
}
