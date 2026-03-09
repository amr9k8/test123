package com.manageengine.adssp.server.configuration.logonagent;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.DNSIPCache;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.endpoint.MachineMFAHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainListener;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.login.util.LoginUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LogonAgentAPIHandler {
   public static Logger logger = Logger.getLogger(LogonAgentAPIHandler.class.getName());
   private static final InheritableThreadLocal<String> CURRENT_AGENT_ID = new InheritableThreadLocal<>();
   private static final InheritableThreadLocal<ArrayList<LicenseComponentUtil.LICENSE_FEATURES>> ALLOWED_FEATURE_LIST = new InheritableThreadLocal<>();
   public static final String PPE_DICTIONARY_PATH = System.getProperty("user.dir")
      + File.separator
      + ".."
      + File.separator
      + "webapps"
      + File.separator
      + "adssp"
      + File.separator
      + "resources"
      + File.separator
      + "dictionaries"
      + File.separator;

   public static void setCurrentAgentId(String agentId) {
      CURRENT_AGENT_ID.set(agentId);
   }

   public static void addFeatureIfLicensed(LicenseComponentUtil.LICENSE_FEATURES feature) {
      if (LicenseComponentUtil.isFeatureLicensed(feature)) {
         ArrayList<LicenseComponentUtil.LICENSE_FEATURES> features = ALLOWED_FEATURE_LIST.get() != null ? ALLOWED_FEATURE_LIST.get() : new ArrayList<>();
         features.add(feature);
         ALLOWED_FEATURE_LIST.set(features);
      }
   }

   public static boolean isFeatureEnabled(LicenseComponentUtil.LICENSE_FEATURES feature) {
      ArrayList<LicenseComponentUtil.LICENSE_FEATURES> features = ALLOWED_FEATURE_LIST.get();
      return features.contains(feature);
   }

   public static void clearFeatureList() {
      ALLOWED_FEATURE_LIST.remove();
   }

   public static void clearCurrentAgentId() {
      CURRENT_AGENT_ID.remove();
   }

   public static String getCurrentAgentId() {
      return CURRENT_AGENT_ID.get();
   }

   public static Boolean removeAgentComputerDetails(String agentID) {
      Boolean isAgentRemoved = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_ID"), agentID, 0);
         DBUtil.delete(crit);
         isAgentRemoved = true;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "removeAgentComputerDetails :: Exception -" + var3.getMessage(), (Throwable)var3);
      }

      return isAgentRemoved;
   }

   public static String updateAgentComputerDetails(String machineName, String domainName, String agentVersion, String osType, String agentId) {
      try {
         logger.log(
            Level.INFO,
            "Going to update Agent Details for the machine - " + machineName + " , domainName - " + domainName + ", Agent version - " + agentVersion
         );
         JSONObject machineDetails = LogonAgentUtils.getComputerDetails(machineName, domainName);
         String objectGUID = null;
         String dnString = null;
         String dnsName = null;
         Long osId = 0L;
         if (machineDetails != null && !machineDetails.isEmpty()) {
            objectGUID = machineDetails.optString("OBJECT_GUID");
            dnString = machineDetails.optString("DN_STRING");
            dnsName = machineDetails.optString("DNS_NAME");
            osId = LogonAgentInstallationHandler.getOsId(machineDetails.optString(osType.equalsIgnoreCase("Mac") ? "OS_VERSION" : "OS"));
         } else {
            logger.log(
               Level.INFO,
               "Machine - " + machineName + " , domainName - " + domainName + " - does not exist in Domain Computers table, so going to get details from AD"
            );
            JSONObject computerDetails = UserUtil.getComputerObjectDetails(machineName, domainName, DomainListener.computerAttribs);
            if (computerDetails != null && !computerDetails.isEmpty()) {
               objectGUID = computerDetails.optString("objectGUID");
               dnString = computerDetails.optString("distinguishedName");
               dnsName = computerDetails.optString("dNSHostName");
               osId = LogonAgentInstallationHandler.getOsId(
                  computerDetails.optString(osType.equalsIgnoreCase("Mac") ? "operatingSystemVersion" : "operatingSystem")
               );
               LogonAgentUtils.addToDomainComputersTable(machineName, domainName, computerDetails);
            }
         }

         if (!StringUtil.isEmpty(objectGUID) && !StringUtil.isEmpty(dnString) && !StringUtil.isEmpty(dnsName)) {
            Row rowToBeUpdated = new Row("AgentComputerDetails");
            DataObject computerDO = null;
            if (!StringUtil.isEmpty(agentId)) {
               Criteria computerCriteria = new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_ID"), agentId, 0);
               computerDO = DBUtil.getDataObject("AgentComputerDetails", computerCriteria);
               rowToBeUpdated = computerDO.getRow("AgentComputerDetails");
            }

            String ipAddress = DNSIPCache.getInstance().getIP(machineName);
            rowToBeUpdated.set("COMPUTER_NAME", machineName);
            rowToBeUpdated.set("INSTALL_STATUS", "adssp_admin_gina_install_success");
            rowToBeUpdated.set("DOMAIN_NAME", domainName);
            rowToBeUpdated.set("AGENT_INSTALLED_ON", System.currentTimeMillis());
            rowToBeUpdated.set("INSTALLATION_KEY_ID", LogonAgentUtils.getInstallationKeyID(getCurrentAgentId()));
            rowToBeUpdated.set("OS_TYPE_ID", LogonAgentUtils.getOsType(osType));
            if (!StringUtil.isEmpty(agentVersion)) {
               rowToBeUpdated.set("AGENT_VERSION", agentVersion);
               rowToBeUpdated.set("AGENT_VERSION_NUMBER", LogonAgentUtils.getAgentVersionNumber(agentVersion));
            }

            if (!StringUtil.isEmpty(ipAddress)) {
               rowToBeUpdated.set("COMPUTER_IP", ipAddress);
            }

            rowToBeUpdated.set("OBJECT_GUID", objectGUID);
            rowToBeUpdated.set("COMPUTER_DN", dnString);
            rowToBeUpdated.set("DNS_NAME", dnsName);
            if (!osId.equals(0L)) {
               rowToBeUpdated.set("OS_ID", osId);
            }

            if (StringUtil.isEmpty(agentId)) {
               JSONObject accessKeyDetails = LogonAgentUtils.generateAccessKey();
               rowToBeUpdated.set("AGENT_ID", accessKeyDetails.optString("AGENT_ID"));
               rowToBeUpdated.set("ACCESS_KEY", accessKeyDetails.optString("ACCESS_KEY"));
               Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), objectGUID, 0);
               if (DBUtil.isRowExist("AgentComputerDetails", crit)) {
                  logger.log(Level.INFO, "updateAgentComputerDetails :: Existing entry deleted in AgentComputerDetails");
                  DBUtil.delete(crit);
               }

               DataObject dataObject = DBUtil.getPersistence().constructDataObject();
               dataObject.addRow(rowToBeUpdated);
               DBUtil.getPersistence().update(dataObject);
               agentId = accessKeyDetails.optString("AGENT_ID");
            } else {
               rowToBeUpdated.set("WORKGROUP_NAME", null);
               computerDO.updateRow(rowToBeUpdated);
               DBUtil.getPersistence().update(computerDO);
            }

            logger.log(Level.INFO, "Machine is added in AgentComputerDetails :: " + machineName);
            return agentId;
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "updateAgentComputerDetails : Exception - " + var16.getMessage(), (Throwable)var16);
      }

      return null;
   }

   public static String addNonDomainJoinedAgentComputerDetails(
      String machineName, String workgroupName, String agentVersion, String osType, Long osId, String agentId
   ) {
      try {
         logger.log(
            Level.INFO, "LogonAgentAPIHandler:: addNonDomainJoinedAgentComputerDetails:: Workgroup Machine is adding in AgentComputerDetails :: Started"
         );
         String ipAddress = DNSIPCache.getInstance().getIP(machineName);
         Row rowToBeUpdated = new Row("AgentComputerDetails");
         DataObject computerDO = null;
         if (!StringUtil.isEmpty(agentId)) {
            Criteria computerCriteria = new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_ID"), agentId, 0);
            computerDO = DBUtil.getDataObject("AgentComputerDetails", computerCriteria);
            rowToBeUpdated = computerDO.getRow("AgentComputerDetails");
         }

         rowToBeUpdated.set("COMPUTER_NAME", machineName);
         rowToBeUpdated.set("INSTALL_STATUS", "adssp_admin_gina_install_success");
         rowToBeUpdated.set("DOMAIN_NAME", null);
         rowToBeUpdated.set("WORKGROUP_NAME", workgroupName);
         if (!osId.equals(0)) {
            rowToBeUpdated.set("OS_ID", osId);
         }

         rowToBeUpdated.set("AGENT_INSTALLED_ON", System.currentTimeMillis());
         rowToBeUpdated.set("INSTALLATION_KEY_ID", LogonAgentUtils.getInstallationKeyID(getCurrentAgentId()));
         rowToBeUpdated.set("OS_TYPE_ID", LogonAgentUtils.getOsType(osType));
         if (!StringUtil.isEmpty(agentVersion)) {
            rowToBeUpdated.set("AGENT_VERSION", agentVersion);
            rowToBeUpdated.set("AGENT_VERSION_NUMBER", LogonAgentUtils.getAgentVersionNumber(agentVersion));
         }

         if (!StringUtil.isEmpty(ipAddress)) {
            rowToBeUpdated.set("COMPUTER_IP", ipAddress);
         }

         rowToBeUpdated.set("OBJECT_GUID", StringUtil.getUniqueToken());
         rowToBeUpdated.set("COMPUTER_DN", machineName);
         if (StringUtil.isEmpty(agentId)) {
            JSONObject accessKeyDetails = LogonAgentUtils.generateAccessKey();
            rowToBeUpdated.set("AGENT_ID", accessKeyDetails.optString("AGENT_ID"));
            rowToBeUpdated.set("ACCESS_KEY", accessKeyDetails.optString("ACCESS_KEY"));
            Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "COMPUTER_NAME"), machineName, 0);
            crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "DOMAIN_NAME"), null, 0));
            crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "WORKGROUP_NAME"), workgroupName, 0));
            if (DBUtil.isRowExist("AgentComputerDetails", crit)) {
               logger.log(Level.INFO, "LogonAgentAPIHandler:: addNonDomainJoinedAgentComputerDetails :: Existing entry deleted in AgentComputerDetails");
               DBUtil.getPersistence().delete(crit);
            }

            DataObject dataObject = DBUtil.getPersistence().constructDataObject();
            dataObject.addRow(rowToBeUpdated);
            DBUtil.getPersistence().update(dataObject);
            agentId = accessKeyDetails.optString("AGENT_ID");
         } else {
            rowToBeUpdated.set("DNS_NAME", "--");
            computerDO.updateRow(rowToBeUpdated);
            DBUtil.getPersistence().update(computerDO);
         }

         logger.log(
            Level.INFO,
            "LogonAgentAPIHandler::  addNonDomainJoinedAgentComputerDetails :: Workgroup Machine is added successfully in AgentComputerDetails :: "
               + machineName
         );
         return agentId;
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "addNonDomainJoinedAgentComputerDetails :: Exception - " + var12.getMessage(), (Throwable)var12);
         return null;
      }
   }

   public static void syncAgentComputerDetails(HttpServletRequest request, String agentId, String apiURI) {
      try {
         Criteria computerCriteria = new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_ID"), agentId, 0);
         DataObject computerDO = DBUtil.getDataObject("AgentComputerDetails", computerCriteria);
         if (!computerDO.isEmpty()) {
            Row row = computerDO.getRow("AgentComputerDetails");
            String computerName = (String)row.get("COMPUTER_NAME");
            String domainName = (String)row.get("DOMAIN_NAME");
            Long osId = (Long)row.get("OS_ID");
            Boolean isDomainComputer = !StringUtil.isEmpty(computerName) && !StringUtil.isEmpty(domainName);
            if (isDomainComputer) {
               if (apiURI.endsWith("/RestAPI/logonagent/mfa/preauth") && "Windows".equalsIgnoreCase(request.getParameter("OS"))) {
                  changeDomainJoinedStatus(request, row, agentId);
               } else {
                  updateOSId(row, osId, computerName, domainName, computerDO);
               }
            } else if ("Windows".equalsIgnoreCase(request.getParameter("OS"))) {
               String machineName = "";
               String machineDomainName = "";
               Boolean isDomainMachine = request.getParameter("isDomainMachine") != null && Boolean.valueOf(request.getParameter("isDomainMachine"));
               if ("/RestAPI/logonagent/mfa/preauth".equalsIgnoreCase(apiURI) || "/jsp/AgentPasswordSelfservice.jsp".equalsIgnoreCase(apiURI)) {
                  machineName = request.getParameter("machineName");
                  machineDomainName = request.getParameter("machineDomainName");
               } else if ("/RestAPI/logonagent/ppe/getPwdPolicy".equalsIgnoreCase(apiURI) || "/RestAPI/logonagent/ppe/validatePPE".equalsIgnoreCase(apiURI)) {
                  machineName = request.getParameter("machineName");
                  machineDomainName = request.getParameter("domainName");
                  isDomainMachine = true;
               }

               if (isDomainMachine && !StringUtil.isEmpty(machineName) && !StringUtil.isEmpty(machineDomainName)) {
                  updateAgentComputerDetails(machineName, machineDomainName, (String)row.get("AGENT_VERSION"), "Windows", agentId);
                  return;
               }

               if ("/RestAPI/logonagent/mfa/preauth".equalsIgnoreCase(apiURI)) {
                  String osName = request.getParameter("OS_NAME");
                  changeComputerName(osName, machineDomainName, machineName, computerName, agentId, row);
                  computerDO.updateRow(row);
                  DBUtil.getPersistence().update(computerDO);
               }
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "LogonAgentAPIHandler :: updateNonDomainJoinedAgentComputerDetails :: Exception - " + var14.getMessage(), (Throwable)var14);
      }
   }

   public static void updateOSId(Row row, Long osId, String computerName, String domainName, DataObject computerDO) throws Exception {
      JSONObject machineDetails = LogonAgentUtils.getComputerDetails(computerName, domainName);
      if (machineDetails != null && !machineDetails.isEmpty()) {
         String osName = machineDetails.optString("OS");
         osName = !LogonAgentUtils.isWindows(osName) && !LogonAgentUtils.isSupportedLinuxDistro(osName) ? machineDetails.optString("OS_VERSION") : osName;
         Long currentOsId = LogonAgentInstallationHandler.getOsId(osName);
         if (!currentOsId.equals(0L) && !currentOsId.equals(osId)) {
            row.set("OS_ID", osId);
            computerDO.updateRow(row);
            DBUtil.getPersistence().update(computerDO);
         }
      }
   }

   public static void changeDomainJoinedStatus(HttpServletRequest request, Row row, String agentId) {
      if (request.getParameter("isDomainMachine") != null && !Boolean.valueOf(request.getParameter("isDomainMachine"))) {
         String machineName = request.getParameter("machineName");
         String machineDomainName = request.getParameter("machineDomainName");
         String agentVersion = (String)row.get("AGENT_VERSION");
         Long osId = (Long)row.get("OS_ID");
         addNonDomainJoinedAgentComputerDetails(machineName, machineDomainName, agentVersion, "WINDOWS", osId, agentId);
      }
   }

   public static void changeComputerName(String osName, String machineDomainName, String machineName, String computerName, String agentId, Row row) throws Exception {
      String workgroupName = (String)row.get("WORKGROUP_NAME");
      Long currentOsId = LogonAgentInstallationHandler.getOsId(osName);
      if (!StringUtil.isEmpty(machineName) && !computerName.equalsIgnoreCase(machineName)) {
         row.set("COMPUTER_NAME", machineName);
         row.set("COMPUTER_DN", machineName);
         UpdateQuery updateQuery = new UpdateQueryImpl("SSPTFATrust");
         updateQuery.setUpdateColumn("HOST", machineName);
         Criteria updateCrit = new Criteria(Column.getColumn("SSPTFATrust", "AGENT_UNIQUE_MAPPING_ID"), OfflineMFAHandler.getAgentUniqueMappingId(agentId), 0);
         updateQuery.setCriteria(updateCrit);
         DataAccess.update(updateQuery);
      }

      if (!StringUtil.isEmpty(machineDomainName) && !machineDomainName.equalsIgnoreCase(workgroupName)) {
         row.set("WORKGROUP_NAME", machineDomainName);
      }

      if (!currentOsId.equals(0L) && !currentOsId.equals(row.get("OS_ID"))) {
         row.set("OS_ID", currentOsId);
      }
   }

   public static String getMFAResultFunction(HttpSession session) {
      String onClickFun = "";

      try {
         if (MFAUtil.hasMacTFASession(session)) {
            onClickFun = "macOnClickErrorFunction();";
         } else if (MFAUtil.hasLinuxTFASession(session)) {
            onClickFun = "LinuxLoginAgent.SetMFAResult('FAILURE'," + null + ",'');";
         } else {
            onClickFun = "window.external.SuccessFromWLogonTFA('" + new JSONObject().put("SYSTEM_MFA_RESULT", "FAILURE").toString() + "');";
         }

         return onClickFun;
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "getMFAResultFunction : Exception - " + var3.getMessage(), (Throwable)var3);
         return onClickFun;
      }
   }

   public static String getDictFileForAgent(Long policyId) {
      try {
         String dictonaryVal = "";
         String[] forceLevel = new String[]{"2", "3", "6", "7"};
         Criteria criteria = new Criteria(Column.getColumn("SSPPasswordPolicy", "FORCE_LEVEL"), forceLevel, 8);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPPasswordPolicy", "POLICY_ID"), policyId, 0));
         JSONObject values = DBUtil.getColumnsValue("SSPPasswordPolicy", new String[]{"DICTIONARY"}, criteria);
         if (values != null) {
            dictonaryVal = values.optString("DICTIONARY", null);
         }

         if (!StringUtil.isEmpty(dictonaryVal)) {
            File folder = new File(PPE_DICTIONARY_PATH);
            File[] listOfFiles = folder.listFiles();
            StringBuilder sb = new StringBuilder();

            for (int i = 0; i < listOfFiles.length; i++) {
               String[] temp = listOfFiles[i].toString().split("\\\\");
               String dictFileName = temp[temp.length - 1];
               if (dictonaryVal != "-1" && dictFileName.equals(dictonaryVal)) {
                  BufferedReader br = new BufferedReader(new FileReader(listOfFiles[i]));
                  sb.append("***START_OF_DICTIONARY***\n");
                  sb.append(dictFileName);
                  sb.append("===");

                  for (String line = br.readLine(); line != null; line = br.readLine()) {
                     sb.append(line);
                     sb.append("\n");
                  }

                  sb.append("***END_OF_DICTIONARY***\n");
                  br.close();
               }
            }

            return sb.toString();
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception at getDictFilesForSyncAgent - " + var13.getMessage(), (Throwable)var13);
      }

      return "";
   }

   public static String getAccessMode(HttpSession session) {
      if (MFAUtil.hasMacTFASession(session)) {
         return "MAC";
      } else {
         return MFAUtil.hasLinuxTFASession(session) ? "Linux" : "GINA";
      }
   }

   public static JSONObject validateUserForPPE(String loginName, String domainName) {
      JSONObject result = new JSONObject();
      String status = "failure";
      String statusMsg = "";

      try {
         if (!StringUtil.isEmpty(loginName)) {
            if (loginName.contains("@") || loginName.contains("\\")) {
               Hashtable h = UserUtil.getLogonNameFromUPN(loginName);
               loginName = (String)h.get("userName");
               domainName = (String)h.get("domainName");
            }

            JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
            domainName = domainDetails.has("DOMAIN_NAME") ? domainDetails.optString("DOMAIN_NAME", null) : "";
         }

         if (!StringUtil.isEmpty(loginName) && !StringUtil.isEmpty(domainName)) {
            result.put("LOGIN_NAME", loginName);
            result.put("DOMAIN_NAME", domainName);
         }

         String objectGUID = UserUtil.getReqUserAttribute(loginName, domainName, "OBJECT_GUID");
         if (!PolicyHandler.isUserRestricted(objectGUID)) {
            JSONObject policyObj = PolicyHandler.checkPermission(domainName, loginName, new String[]{"objectSID"});
            if (policyObj != null && !policyObj.has("eSTATUS") && policyObj.has("policyId")) {
               Long policyId = (Long)policyObj.get("policyId");
               result.put("POLICY_ID", policyId);
               result.put("objectSID", policyObj.getString("objectSID"));
               status = "success";
            } else if (policyObj != null && !policyObj.has("eSTATUS")) {
               statusMsg = "POLICY_NOT_FOUND";
               logger.log(Level.INFO, "preValidateUser :: User not part of any policy");
            } else {
               statusMsg = "POLICY_EXCEPTION";
               logger.log(Level.INFO, "preValidateUser :: Exception while try to get policy");
            }
         } else {
            statusMsg = "USER_RESTRICTED";
            logger.log(Level.INFO, "preValidateUser : Restricted User Account");
         }

         result.put("STATUS", status);
         result.put("STATUS_MSG", statusMsg);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception at validateUserForPPE - " + var8.getMessage(), (Throwable)var8);
      }

      return result;
   }

   public static String getCustomTextForPPE(String pwdPolicyForAgent, Long policyId, HttpServletRequest request) throws Exception {
      StringBuilder sb = new StringBuilder();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONObject ppeCustomMsg = new JSONObject();
      JSONObject custom_text = new JSONObject();

      try {
         PPEHandler.getCustomMsgText(policyId, "GINA", custom_text);
         if (custom_text.length() != 0) {
            try {
               Iterator keys = custom_text.keys();

               while (keys.hasNext()) {
                  String key = (String)keys.next();
                  custom_text.put(key, custom_text.optString(key).replaceAll("%count%", "{0}"));
               }
            } catch (Exception var10) {
               logger.log(Level.SEVERE, "Exception at getCustomTextForPPE - " + var10.getMessage(), (Throwable)var10);
            }
         }

         String version = request.getParameter("Version");
         if (version != null
            && LogonAgentInstallationHandler.isAgentVersionSupported(LogonAgentInstallationHandler.parseAgentVersion(version), new int[]{5, 3, 0})) {
            ppeCustomMsg.put("CUSTOM_TEXT", custom_text);
         } else {
            JSONObject default_text = new JSONObject();
            int count = -1;
            default_text.put("DICTIONARY_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_dict_words"));
            default_text.put("DICTIONARY_POS_G", custom_text.optString("DICTIONARY_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("MAX_LEN_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_max_len1"));
            default_text.put("MAX_LEN_POS_G", custom_text.optString("MAX_LEN_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("MIN_LEN_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_min_len1"));
            default_text.put("MIN_LEN_POS_G", custom_text.optString("MIN_LEN_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("NO_OF_SPL_CHARS_GINA", rb.getString("adssp.config.pwd_policy_enforcer.no_of_spl_char"));
            default_text.put("NO_OF_SPL_CHARS_POS_G", custom_text.optString("NO_OF_SPL_CHARS_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("START_WITH_ALPHA_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_start_with_letter1"));
            default_text.put("START_WITH_ALPHA_POS_G", custom_text.optString("START_WITH_ALPHA_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("MIXED_CASE_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_mixed_case"));
            default_text.put("MIXED_CASE_POS_G", custom_text.optString("UPPER_CASE_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("NUMERAL_REQ_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_number1"));
            default_text.put("NUMERAL_REQ_POS_G", custom_text.optString("NUMERAL_REQ_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("PALINDROME_REQ_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_palindrome"));
            default_text.put("PALINDROME_REQ_POS_G", custom_text.optString("PALINDROME_REQ_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("PREVENT_REPEATED_CHARS_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_character_repetition1"));
            default_text.put("PREVENT_REPEATED_CHARS_POS_G", custom_text.optString("PREVENT_REPEATED_CHARS_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("PREVENT_CHARS_FRM_NAME_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_username_similarity1"));
            default_text.put("PREVENT_CHARS_FRM_NAME_POS_G", custom_text.optString("PREVENT_CHARS_FRM_NAME_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("EXCLUDED_WORDS_GINA", rb.getString("adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_exclude_words"));
            default_text.put("EXCLUDED_WORDS_POS_G", custom_text.optString("EXCLUDED_WORDS_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("INCREMENTAL_PWD_GINA", rb.getString("adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_inc_pwd1"));
            default_text.put("INCREMENTAL_PWD_POS_G", custom_text.optString("INCREMENTAL_PWD_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("UNICODE_CHARS_GINA", rb.getString("adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_unic_chars1"));
            default_text.put("UNICODE_CHARS_POS_G", custom_text.optString("UNICODE_CHARS_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("PASS_PHRASE_LENGTH_GINA", rb.getString("adssp.config.pwd_policy_enforcer.default_text_passphrase"));
            default_text.put("PASS_PHRASE_LENGTH_POS_G", custom_text.optString("PASS_PHRASE_LENGTH_POS_G").equals("-1") ? "-1" : ++count);
            default_text.put("RESTRICTED_PATTERNS_TEXT_G", rb.getString("adssp.admin.policies.pwd_strengthner.policy_config_apc_pwd_pol_exclude_words_header"));
            default_text.put("RESTRICTED_PATTERNS_PPEPOPUP_TEXT_G", rb.getString("adssp.config.management.gina.ppe_popup_restricted_patterns_text"));
            default_text.put("PPEPOPUP_TITLE_TEXT_G", rb.getString("adssp.config.management.gina.ppe_popup_title"));
            default_text.put("PPEPOPUP_BUTTON_TEXT_G", rb.getString("adssp.config.management.gina.ppe_popup_button_text"));
            ppeCustomMsg.put("CUSTOM_TEXT", default_text);
         }

         Iterator<String> keys = ppeCustomMsg.getJSONObject("CUSTOM_TEXT").keys();

         while (keys.hasNext()) {
            String key = keys.next();
            sb.append(key);
            sb.append("=");
            sb.append(rb.getString(ppeCustomMsg.getJSONObject("CUSTOM_TEXT").optString(key, null)));
            sb.append("||");
         }

         if (pwdPolicyForAgent != null
            && (
               version == null
                  || !LogonAgentInstallationHandler.isAgentVersionSupported(LogonAgentInstallationHandler.parseAgentVersion(version), new int[]{5, 3, 0})
            )) {
            pwdPolicyForAgent = pwdPolicyForAgent.replace(
               "START_WITH_ALPHA=" + parsePPERuleForKey("START_WITH_ALPHA", pwdPolicyForAgent),
               "START_WITH_ALPHA=" + (parsePPERuleForKey("START_WITH_ALPHA", pwdPolicyForAgent).equals("0") ? "0" : "1")
            );
            pwdPolicyForAgent = pwdPolicyForAgent.replace(
               "UPPER_CASE=" + parsePPERuleForKey("UPPER_CASE", pwdPolicyForAgent),
               "MIXED_CASE=" + (parsePPERuleForKey("UPPER_CASE", pwdPolicyForAgent).equals("0") ? "0" : "1")
            );
            pwdPolicyForAgent = pwdPolicyForAgent.replace(
               "PREVENT_REPEATED_CHARS=" + parsePPERuleForKey("PREVENT_REPEATED_CHARS", pwdPolicyForAgent),
               "PREVENT_REPEATED_CHARS=" + (parsePPERuleForKey("PREVENT_REPEATED_CHARS", pwdPolicyForAgent).equals("0") ? "0" : "1")
            );
            pwdPolicyForAgent = pwdPolicyForAgent.replace(
               "UNICODE_CHARS=" + parsePPERuleForKey("UNICODE_CHARS", pwdPolicyForAgent),
               "UNICODE_CHARS=" + (parsePPERuleForKey("UNICODE_CHARS", pwdPolicyForAgent).equals("0") ? "0" : "1")
            );
            pwdPolicyForAgent = pwdPolicyForAgent.replace(
               "INCREMENTAL_PWD=" + parsePPERuleForKey("INCREMENTAL_PWD", pwdPolicyForAgent),
               "INCREMENTAL_PWD=" + (parsePPERuleForKey("INCREMENTAL_PWD", pwdPolicyForAgent).equals("0") ? "0" : "1")
            );
            pwdPolicyForAgent = pwdPolicyForAgent.replace(
               "PREVENT_CHARS_FRM_NAME=" + parsePPERuleForKey("PREVENT_CHARS_FRM_NAME", pwdPolicyForAgent),
               "PREVENT_CHARS_FRM_NAME=" + (parsePPERuleForKey("PREVENT_CHARS_FRM_NAME", pwdPolicyForAgent).equals("0") ? "0" : "1")
            );
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception at getCustomTextForPPE - " + var11.getMessage(), (Throwable)var11);
      }

      return sb.toString() + pwdPolicyForAgent;
   }

   public static String parsePPERuleForKey(String key, String pwdPolicy) {
      String value = "";

      try {
         int pos1 = pwdPolicy.indexOf(key + "=");
         int pos2 = pwdPolicy.indexOf("||", pos1 + 1);
         value = pwdPolicy.substring(pos1 + key.length() + 1, pos2);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception at parsePPERuleForKey - " + var5.getMessage(), (Throwable)var5);
      }

      return value;
   }

   public static JSONObject getMachineMFAProps(EnrollmentToken enrollmentToken, JSONObject requestObject, JSONObject colValues) throws Exception {
      JSONObject mfaProps = new JSONObject();
      String sessionExpiryTime = colValues.get("SYSTEM_MFA_SESSION_EXPIRY").equals("1") ? (String)colValues.get("SYSTEM_MFA_SESSION_EXPIRY_TIME") : "-1";
      Long policyId = requestObject.optLong("POLICY_ID");
      int noOfFactors = requestObject.optInt("MFA_NO_OF_FACTORS");
      String winModuleId = String.valueOf(MFAConstants.MFAAccessModule.MACHINE_LOGIN_MODULE_ID);
      mfaProps.put("OPERATION", "TWOFACTOR");
      mfaProps.put("IS_GINA", requestObject.optString("IS_GINA").equalsIgnoreCase("true"));
      mfaProps.put("ERROR_API", requestObject.optString("ERROR_API"));
      mfaProps.put("REDIRECT_TO", requestObject.optString("REDIRECT_TO"));
      mfaProps.put("VC_MAIL_NOTIFICATION_ID", 24L);
      mfaProps.put("VC_SMS_NOTIFICATION_ID", 25L);
      mfaProps.put("IS_FROM_TFA", true);
      mfaProps.put("SESSION_EXPIRY_TIME", sessionExpiryTime);
      mfaProps.put("HIDE_CAPTCHA", colValues.get("HIDE_CAPTCHA"));
      mfaProps.put("SKIP_CHOOSE_RECIPIENT", colValues.optBoolean("SKIP_CHOOSE_RECIPIENT", false));
      String showAudCap = ADSSPPersUtil.getSyMParameter("audioCaptcha");
      mfaProps.put("ENABLE_AUDIO_CAPTCHA", showAudCap != null && showAudCap.equalsIgnoreCase("true"));
      JSONArray columns = new JSONArray();
      columns.put("ENDPOINT_MFA_TRUST_VALIDITY").put("ENDPOINT_MFA_TRUST_VALIDITY_TYPE").put("ENDPOINT_MFA_TRUST_CHECKED");
      JSONObject endPointValues = MFAUtil.getRequiredPCValues(policyId, columns, "SSPSecurity");
      String endpointMFATrustValidity = endPointValues.optString("ENDPOINT_MFA_TRUST_VALIDITY");
      String machineDomainName = requestObject.optString("machineDomainName");
      String domainName = enrollmentToken.getDomainName();
      machineDomainName = machineDomainName == null ? enrollmentToken.getDomainName() : machineDomainName;
      boolean isMFAEnforcedEvenTrusted = MachineMFAHandler.isMFAEnforcedEvenTrusted(
         requestObject.optString("machineName"), machineDomainName, CommonUtil.isLocalUserDomain(domainName)
      );
      if (requestObject.optString("machineName", null) != null
         && Long.valueOf(endpointMFATrustValidity) > 0L
         && enrollmentToken.isEnrolled(winModuleId)
         && !isMFAEnforcedEvenTrusted) {
         Boolean isEndpointMFATrustEnabled = !MFAUtil.getRequiredPCValue(policyId, "ENDPOINT_MFA_TRUST_CHECKED", "SSPSecurity").equals("0");
         LoginUtil.getTrustExpiryPeriodProps(mfaProps, endPointValues.optString("ENDPOINT_MFA_TRUST_VALIDITY_TYPE", "DAYS"));
         mfaProps.put("SHOW_TFA", true);
         mfaProps.put("TFA_TRUST_CHECKED", isEndpointMFATrustEnabled);
         mfaProps.put("TFA_COOKIE_VALIDITY", endpointMFATrustValidity);
         mfaProps.put("TRUST_TYPE", "adssp.login.system_tfa.trust_machine");
         mfaProps.put("TRUST_VALIDITY_TYPE", "adssp.login.tfa.trust_machine_no_days");
      }

      String disabled_column = "DISABLED_WIN_TFA_ENROLLMENTS";
      List<Long> mandatoryEnrolledAuths = enrollmentToken.getMandatoryEnrolledAuths(winModuleId);
      List<Long> optionalEnrolledAuths = enrollmentToken.getOptionalEnrolledAuths(winModuleId);
      List<Long> userDisabledAuths = MFAUtil.getDisableAuthsForMFA(
         disabled_column, mandatoryEnrolledAuths, optionalEnrolledAuths, enrollmentToken.getLoginId(), noOfFactors
      );
      if (userDisabledAuths.size() > 0) {
         optionalEnrolledAuths.removeAll(userDisabledAuths);
         if (optionalEnrolledAuths.isEmpty()) {
            List<Long> enrolledAuths = enrollmentToken.getEnrolledAuths(winModuleId);

            for (int i = 0; i < userDisabledAuths.size(); i++) {
               if (enrolledAuths.contains(userDisabledAuths.get(i))) {
                  optionalEnrolledAuths.add(userDisabledAuths.get(i));
               }
            }
         }
      }

      if (!enrollmentToken.isEnrolled(winModuleId) || userDisabledAuths.size() > 0) {
         String offlineModuleId = String.valueOf(MFAConstants.MFAAccessModule.OFFLINE_LOGIN_MODULE_ID);
         if (enrollmentToken.getOptionalEnrolledAuths(winModuleId).size() == 0 && mandatoryEnrolledAuths.size() == 0) {
            optionalEnrolledAuths.addAll(enrollmentToken.getPartiallyEnrolledAuths(winModuleId));
         }

         int enrolledFactors = mandatoryEnrolledAuths.size() + optionalEnrolledAuths.size();
         if (enrolledFactors == 0 && enrollmentToken.hasEnrollmentModule(offlineModuleId)) {
            List<Long> offlineEnrolledAuths = enrollmentToken.getEnrolledAuths(offlineModuleId);
            List<Long> userOfflineDisabledAuths = MFAConfigurationHandler.getUserDisabledAuths(enrollmentToken.getLoginId(), "DISABLED_OFFLINE_MFA_ENROLLMENTS");
            offlineEnrolledAuths.removeAll(userOfflineDisabledAuths);
            optionalEnrolledAuths.addAll(offlineEnrolledAuths);
            enrolledFactors = 1;
         }

         noOfFactors = enrolledFactors < noOfFactors ? enrolledFactors : noOfFactors;
      }

      mfaProps.put("MANDATORY_AUTHS", mandatoryEnrolledAuths);
      mfaProps.put("OPTIONAL_AUTHS", optionalEnrolledAuths);
      mfaProps.put("MFA_NO_OF_FACTORS", noOfFactors);
      mfaProps.put(
         "MFA_ACCESS_MODULE_NAME",
         ((HttpSession)requestObject.opt("SESSION")).getAttribute("machineMFAUsageScenario") == null
            ? MFAConstants.MachineMFAUsageScenario.LOGON.name()
            : ((HttpSession)requestObject.opt("SESSION")).getAttribute("machineMFAUsageScenario")
      );
      return mfaProps;
   }

   public static boolean getUserDetails(HttpServletRequest request, JSONObject requestObject) throws JSONException, IOException {
      String userName = request.getParameter("loginName");
      boolean isLocalUserAccount = request.getParameter("isLocalUserAccount") != null
         ? Boolean.parseBoolean(request.getParameter("isLocalUserAccount"))
         : false;
      String domainName = isLocalUserAccount ? "localusers.domain" : request.getParameter("domainName");
      String machineDomainName = request.getParameter("machineDomainName");
      boolean isInputValid = false;
      if (!StringUtil.isEmpty(userName)) {
         if (isLocalUserAccount) {
            if (userName.contains("\\")) {
               userName = userName.substring(userName.indexOf("\\"));
            }
         } else {
            if (userName.contains("@") || userName.contains("\\")) {
               Hashtable h = UserUtil.getLogonNameFromUPN(userName);
               userName = (String)h.get("userName");
               domainName = (String)h.get("domainName");
            }

            JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
            domainName = domainDetails.has("DOMAIN_NAME") ? domainDetails.optString("DOMAIN_NAME", null) : "";
         }

         isInputValid = !StringUtil.isEmpty(userName) && !StringUtil.isEmpty(domainName);
      }

      if (isInputValid) {
         requestObject.put("user_name", userName.toLowerCase());
         requestObject.put("domain_name", domainName);
      }

      if (machineDomainName != null && !machineDomainName.isEmpty()) {
         JSONObject domainDetails = DomainHandler.getDomainDetails(machineDomainName);
         machineDomainName = domainDetails.has("DOMAIN_NAME") ? domainDetails.optString("DOMAIN_NAME", null) : machineDomainName;
         requestObject.put("MACHINE_DOMAIN_NAME", machineDomainName);
      }

      return isInputValid;
   }

   public static Properties getErrorProperties(String errorCode) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      Properties props = new Properties();
      String result = "api_auth_failed";
      String statusMessage = "REST API authorization failed";
      String statusCode = "api_auth_failed";
      if (errorCode.equals("LOGON_AGENT_EMFA_LICENSE_INSUFFICIENT")) {
         result = "bypass";
         statusCode = MFAUtil.getMFAErrorCode("EMFA_SCENARIO_INSUFFICIENT_LICENSE");
         statusMessage = rb.getString(MFAUtil.getMFAErrorMsg(statusCode));
         boolean isMFAModLicensed = LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA);
         props.put("is_mfa_licensed", String.valueOf(isMFAModLicensed));
      } else if (errorCode.equals("LOGON_AGENT_LICENSE_INSUFFICIENT")) {
         result = "failure";
         statusCode = MFAUtil.getMFAErrorCode("EMFA_SCENARIO_INSUFFICIENT_LICENSE");
         statusMessage = rb.getString(MFAUtil.getMFAErrorMsg(statusCode));
      } else if (errorCode.equalsIgnoreCase("DOMAIN_NOT_AVAILABLE")) {
         result = "domain_not_available";
         statusCode = "domain_not_available";
         statusMessage = rb.getString("adssp.configuration.mfa.local_user_mfa.configuration_error");
      }

      props.put("result", result);
      props.put("status_msg", statusMessage);
      props.put("status_code", statusCode);
      return props;
   }
}
