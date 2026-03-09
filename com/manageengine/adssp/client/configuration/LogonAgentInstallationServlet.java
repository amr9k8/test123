package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.ServerThreadPool;
import com.adventnet.sym.adsm.common.server.util.DNSIPCache;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentConstants;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentListener;
import com.manageengine.adssp.server.configuration.logonagent.installer.LogonAgentInstallationListener;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.MachineMFAHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_FEATURES;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.export.ReportExportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LogonAgentInstallationServlet {
   private static Logger logger = Logger.getLogger(LogonAgentInstallationServlet.class.getName());
   private static volatile LogonAgentInstallationServlet instance = null;

   public static LogonAgentInstallationServlet getInstance() {
      if (instance == null) {
         synchronized (LogonAgentInstallationServlet.class) {
            if (instance == null) {
               instance = new LogonAgentInstallationServlet();
            }
         }
      }

      return instance;
   }

   public static JSONArray processComputersList(
      String domainName, String installWith, List<String> allComputers, List<String> validNameList, List<String> validGUIDList, JSONObject requestObject
   ) {
      logger.log(Level.INFO, "Domain Name is : " + domainName);
      String tablename = DomainUtil.getDomainComputerTableName(domainName);
      String column = installWith.equalsIgnoreCase("dNSHostName") ? "DNS_NAME" : "NAME";
      JSONArray validComputerDetails = new JSONArray();

      try {
         SelectQuery selectQuery = LogonAgentInstallationHandler.getComputersSelectQuery(tablename, "CSV_IMPORTED", requestObject);
         Criteria criteria = new Criteria(Column.getColumn(tablename, column), allComputers.toArray(new String[allComputers.size()]), 8, false);
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         selectQuery.addSortColumns(LogonAgentInstallationHandler.getSortColumns(tablename, requestObject));
         DataObject dataObject = CommonUtil.getPersistenceLite().get(selectQuery);
         Iterator iterator = dataObject.getRows(tablename);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            JSONObject computerDetail = DBUtil.getAsJSON(row);
            LogonAgentInstallationHandler.setOSVersion(computerDetail);
            validComputerDetails.put(computerDetail);
            validGUIDList.add(computerDetail.optString("OBJECT_GUID"));
            validNameList.add(computerDetail.optString("NAME").toLowerCase());
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "::Exception message::" + var15.getMessage(), (Throwable)var15);
      }

      return validComputerDetails;
   }

   public static void installAgent(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         processComputerSelection(request.getSession(), requestObject, null);
         String action = requestObject.optString("ACTION", null);
         String domainName = requestObject.optString("DOMAIN_NAME", "");
         if (!"Uninstall".equalsIgnoreCase(action) && !AccessURLHandler.isHttpsEnabled()) {
            responseObject.put("SHOW_ENABLE_HTTPS_MESSAGE", true);
            throw new ADSSPException("adssp.configuration.gina.gina_install.enable_https");
         }

         if (!StringUtil.isEmpty(domainName) && !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         List<String> selectedComputers = (List<String>)request.getSession().getAttribute("GINA_SELECTED_COMPUTERS");
         if (!action.equalsIgnoreCase("Uninstall") && !LogonAgentInstallationHandler.isRemoteActionLicensed()) {
            throw new ADSSPException("adssp.common.error.access_denied");
         }

         if (selectedComputers != null && !selectedComputers.isEmpty()) {
            requestObject.put("SELECTED_GUIDS", selectedComputers);
            String computersType = requestObject.optString("COMPUTERS_TYPE", null);
            ArrayList computerDetails = LogonAgentInstallationHandler.getComputers(domainName, computersType, requestObject, true);
            ArrayList computers = new ArrayList();

            for (int i = 0; i < computerDetails.size(); i++) {
               JSONObject computerDetail = (JSONObject)computerDetails.get(i);
               Properties proSelComp = new Properties();
               proSelComp.setProperty("sAMAccountName", computerDetail.optString("NAME", null));
               proSelComp.setProperty("distinguishedName", computerDetail.optString("DN_STRING"));
               proSelComp.setProperty("objectGUID", computerDetail.optString("OBJECT_GUID"));
               String ipAddr = DNSIPCache.getInstance().getIPFromCache(computerDetail.optString("NAME", null));
               if (ipAddr != null) {
                  proSelComp.setProperty("computerIP", ipAddr);
               }

               if (!computerDetail.optString("DNS_NAME").isEmpty()) {
                  proSelComp.setProperty("dNSHostName", computerDetail.optString("DNS_NAME", null));
               }

               proSelComp.setProperty("domainName", domainName);
               proSelComp.setProperty("installAction", action);
               proSelComp.setProperty(
                  "isMachineMFAEnforced", Boolean.toString(MachineMFAHandler.isEnforced(proSelComp.getProperty("sAMAccountName"), domainName))
               );
               if (computerDetail.has("OS")) {
                  proSelComp.setProperty("os", computerDetail.optString("OS", null));
               }

               if (computerDetail.has("OS_VERSION")) {
                  proSelComp.setProperty("osVersion", computerDetail.optString("OS_VERSION", null));
               }

               computers.add(proSelComp);
            }

            if (!computers.isEmpty()) {
               Long loginId = AuthUtil.getUserCredential().getLoginId();
               ServerThreadPool threadPool = ServerThreadPool.getInstance();
               if (threadPool.hasSessions()) {
                  if (threadPool.isRunning(request.getSession().getId())) {
                     LogonAgentListener listener = (LogonAgentListener)request.getSession().getAttribute("GINA_LISTENER");
                     logger.log(Level.INFO, "ServerThreadPool is running in this session");
                     responseObject.put(
                        "eSTATUS",
                        MessageFormat.format(
                           rb.getString("adssp.admin.policies.gina_install.text_tryagain"),
                           rb.getString(LogonAgentInstallationHandler.getAction(listener.getInstallAction()))
                        )
                     );
                  } else {
                     logger.log(Level.INFO, "ServerThreadPool is running in another session or in scheduler");
                     responseObject.put(
                        "eSTATUS",
                        MessageFormat.format(
                           rb.getString("adssp.admin.policies.gina_install_uninstall.text_tryagain"),
                           rb.getString(LogonAgentInstallationHandler.getAction(action))
                        )
                     );
                     responseObject.put("IS_ANOTHER_SESSION_AVAILABLE", true);
                  }
               } else {
                  LogonAgentInstallationListener listener = new LogonAgentInstallationListener();
                  listener.setGenerationId(GinaUtil.addToAgentAuditActions(loginId, action.toLowerCase()));
                  listener.start(
                     request.getSession().getId(), computers, domainName, AgentSchedulerHandler.getCustomProps().optString("INSTALL_WITH", null), action
                  );
                  request.getSession().setAttribute("GINA_LISTENER", listener);
                  request.getSession().setAttribute("GINA_SELECTED_COMPUTERS", new ArrayList());
               }
            }
         }
      } catch (ADSSPException var19) {
         logger.log(Level.SEVERE, "::Exception message::" + var19.getMessage(), (Throwable)var19);
         responseObject.put("eSTATUS", var19.getMessage());
      } catch (Exception var20) {
         responseObject.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         logger.log(Level.SEVERE, "LogonAgentInstallationServlet :: installAgent :: Exception - ", (Throwable)var20);
      } finally {
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }

   public static int processComputerSelection(HttpSession session, JSONObject requestObject, JSONArray computerDetails) {
      try {
         List<String> persistedList = (List<String>)session.getAttribute("GINA_SELECTED_COMPUTERS");
         if (persistedList == null || requestObject.optBoolean("init")) {
            persistedList = new ArrayList<>();
            session.setAttribute("GINA_SELECTED_COMPUTERS", persistedList);
         }

         if (requestObject.has("UNSELECTED_COMPUTERS")) {
            persistedList.removeAll(CommonUtil.jsonArrayToArrayList(new JSONArray(requestObject.optString("UNSELECTED_COMPUTERS", null))));
         }

         if (requestObject.has("SELECTED_COMPUTERS")) {
            JSONArray selectedComputersFromRequest = new JSONArray(requestObject.optString("SELECTED_COMPUTERS"));

            for (int i = 0; i < selectedComputersFromRequest.length(); i++) {
               String selectedComputer = selectedComputersFromRequest.optString(i);
               if (!persistedList.contains(selectedComputer)) {
                  persistedList.add(selectedComputer);
               }
            }
         }

         if (computerDetails != null) {
            for (int ix = 0; ix < computerDetails.length(); ix++) {
               JSONObject computerDetail = computerDetails.getJSONObject(ix);
               computerDetail.put("IS_SELECTED", persistedList.contains(computerDetail.optString("OBJECT_GUID")));
            }
         }

         return persistedList.size();
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage(), (Throwable)var7);
         return 0;
      }
   }

   public void setDomainsAndOUs(HttpServletRequest request, String domainName, JSONObject requestObject, JSONObject responseObject) {
      try {
         JSONObject domainVsOUs = new JSONObject();
         HttpSession session = request.getSession();
         if (requestObject.has("DOMAIN_VS_OUS")) {
            domainVsOUs = new JSONObject(requestObject.optString("DOMAIN_VS_OUS"));
         } else if (session.getAttribute("AGENT_INSTALLATION_DOMAIN_VS_OUS") != null) {
            domainVsOUs = (JSONObject)session.getAttribute("AGENT_INSTALLATION_DOMAIN_VS_OUS");
            requestObject.put("DOMAIN_VS_OUS", domainVsOUs);
            requestObject.put("DOMAIN_NAME", domainName);
         }

         if (!domainVsOUs.isEmpty() && domainVsOUs.has(domainName) && !CommonUtil.isLocalUserDomain(domainName)) {
            JSONArray ousArray = domainVsOUs.getJSONObject(domainName).optJSONArray("OUS_ARRAY");
            if (ousArray != null && !ousArray.isEmpty()) {
               List<String> ousDN = new ArrayList<>();

               for (int i = 0; i < ousArray.length(); i++) {
                  ousDN.add(ousArray.getJSONObject(i).optString("DISTINGUISHED_NAME", null));
               }

               requestObject.put("SELECTED_OUS", ousDN);
            }
         }

         JSONArray domains = DomainHandler.getDomainListObject();

         for (int i = 0; i < domains.length(); i++) {
            JSONObject domain = domains.getJSONObject(i);
            JSONObject ouDetails;
            JSONArray ousArray;
            if (domainVsOUs.has(domain.optString("DOMAIN_NAME", null))) {
               ouDetails = domainVsOUs.getJSONObject(domain.optString("DOMAIN_NAME", null));
               ousArray = ouDetails.getJSONArray("OUS_ARRAY");
               ouDetails.put("INHERIT_CHILD_OUS", ouDetails.optBoolean("INHERIT_CHILD_OUS"));
            } else {
               ouDetails = new JSONObject();
               ousArray = new JSONArray();
               ouDetails.put("IS_ALL_OU_SELECTED", true);
               ouDetails.put("INHERIT_CHILD_OUS", true);
            }

            ouDetails.put("OUS_ARRAY", ousArray);
            domain.put("OU_DETAILS", ouDetails);
         }

         session.setAttribute("AGENT_INSTALLATION_DOMAIN_VS_OUS", domainVsOUs);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         if (ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)session.getAttribute("ROLES"))) {
            JSONObject workgroupDomain = new JSONObject();
            workgroupDomain.put("CLIENT_VALUE", rb.getString("adssp.common.text.adssp.local_user_authentication"));
            workgroupDomain.put("DOMAIN_DISPLAY_NAME", rb.getString("adssp.common.text.adssp.local_user_authentication"));
            workgroupDomain.put("SERVER_VALUE", "localusers.domain");
            workgroupDomain.put("DOMAIN_NAME", "localusers.domain");
            workgroupDomain.put("IS_DEFAULT_DOMAIN", "false");
            workgroupDomain.put("DEFAULT_NAMING_CONTEXT", "localusers.domain");
            domains.put(workgroupDomain);
         }

         responseObject.put("DOMAINS", domains);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "::Exception message::" + var12.getMessage(), (Throwable)var12);
      }
   }

   public void getComputerDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         LicenseManager licenseManager = LicenseManager.getInstance();
         if (licenseManager.isModuleLicensed("WinLogonExtension")
            && LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_WINDOWS_SERVER_MFA)
            && !licenseManager.isTrial()) {
            responseObject.put("IS_MODULE_LICENSED", true);
         } else {
            LogonAgentInstallationHandler.processLicenseAlert(responseObject, ResourceBundleMgr.getInstance().getBundle(requestObject));
         }

         String domainName = requestObject.optString("DOMAIN_NAME", DomainHandler.getDefaultDomain(AuthUtil.getUserCredential().getLoginId()));
         if (!StringUtil.isEmpty(domainName) && !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         Boolean isWorkgroupDomain = CommonUtil.isLocalUserDomain(domainName);
         this.setDomainsAndOUs(request, domainName, requestObject, responseObject);
         String computersType = isWorkgroupDomain ? "INSTALLED" : requestObject.optString("COMPUTERS_TYPE", "NEW").toUpperCase();
         if (LogonAgentConstants.COMPUTERS_TYPE.contains(computersType)) {
            if (computersType.equals("CSV_IMPORTED")) {
               responseObject.put("importFromCSV", true);
            } else {
               responseObject.put("importFromCSV", false);
               request.getSession().removeAttribute("GINA_IMPORTED_COMPUTERS");
               request.getSession().removeAttribute("GINA_INVALID_COMPUTERS");
            }

            int totalCount = 0;
            if (!isProcessRunningInSession(request.getSession(), responseObject) || isWorkgroupDomain) {
               totalCount = LogonAgentInstallationHandler.getComputersCount(domainName, computersType, requestObject, isWorkgroupDomain);
               JSONObject reportDetails = new JSONObject();
               JSONObject navigationParams = new JSONObject("{\"START_COUNT\":1,\"END_COUNT\":10,\"RECORDS_PER_PAGE\":25,\"PAGE_NAVIGATION\":1}");
               if (requestObject.has("NAVIGATION_PARAMS")) {
                  navigationParams = new JSONObject(requestObject.optString("NAVIGATION_PARAMS"));
               }

               CommonUtil.getRangeforNavData(navigationParams, totalCount);
               if (totalCount > 0) {
                  requestObject.put("START_COUNT", navigationParams.optInt("START_COUNT"));
                  requestObject.put("RECORDS_PER_PAGE", navigationParams.optInt("RECORDS_PER_PAGE"));
                  ArrayList computerDetails = LogonAgentInstallationHandler.getComputers(domainName, computersType, requestObject, false, isWorkgroupDomain);
                  reportDetails.put("COMPUTER_DETAILS", computerDetails);
                  CommonUtil.setEndCntForNavData(navigationParams, computerDetails.size());
               }

               responseObject.put("INSTALLED_COMPUTERS_STATUS", totalCount > 0 || LogonAgentInstallationHandler.getComputersCount("INSTALLED") > 0);
               responseObject.put("IS_WIN_TFA_CONFIGURED", MFAConfigurationHandler.isMFAEnabledForAnyPolicy("LOGON", "MACHINE", null));
               reportDetails.put("NAVIGATION_PARAMS", navigationParams);
               reportDetails.put("SORT_COLUMN", requestObject.optString("SORT_COLUMN"));
               reportDetails.put("ASCENDING", requestObject.optBoolean("ASCENDING"));
               reportDetails.put("SEARCH_STRING", requestObject.optString("SEARCH_STRING"));
               reportDetails.put("OS_FILTER", requestObject.has("OS") ? requestObject.optString("OS", null) : "[]");
               reportDetails.put("MFA_ENFORCE_STATUS", requestObject.has("MFA_ENFORCE_STATUS") ? requestObject.optBoolean("MFA_ENFORCE_STATUS") : "ALL");
               reportDetails.put(
                  "SELECTED_COMPUTERS_COUNT", processComputerSelection(request.getSession(), requestObject, reportDetails.optJSONArray("COMPUTER_DETAILS"))
               );
               responseObject.put("REPORT_DETAILS", reportDetails);
            }

            responseObject.put("DOMAIN_NAME", domainName);
            responseObject.put("COMPUTERS_TYPE", computersType);
            responseObject.put("AGENT_VERSION_DETAILS", new JSONObject(CommonUtil.getAgentVersionDetails()));
            responseObject.put("OS_TYPES", LogonAgentInstallationHandler.getOSTypes(true, isWorkgroupDomain));
            responseObject.put("EXPORT_SETTINGS", ReportExportUtil.getExportSettings("", 401));
            JSONObject mailSettings = MailHandler.getMailSettings();
            String adminMail = "";
            if (mailSettings.has("ADMIN_MAIL_ID")) {
               adminMail = mailSettings.optString("ADMIN_MAIL_ID", null);
            }

            responseObject.put("ADMIN_MAIL_ID", adminMail);
            responseObject.put("STORAGE_PATH", FileUtil.maskInstallationDirectory(FileUtil.getFolderPath("audit-data")));
            responseObject.put("SHOW_EXPORT_FIELD", ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.REPORTS_MAIL_EXPORT));
            if (!isWorkgroupDomain) {
               JSONObject agentCustomProps = AgentSchedulerHandler.getCustomProps();
               responseObject.put(
                  "AGENT_SELF_SERVICE_ENABLED",
                  agentCustomProps.has("SHOW_ADSSP_LINK") ? "true".equalsIgnoreCase(agentCustomProps.optString("SHOW_ADSSP_LINK", null)) : true
               );
               responseObject.put(
                  "AGENT_FORCE_REBOOT", agentCustomProps.has("FORCE_REBOOT") ? "true".equalsIgnoreCase(agentCustomProps.optString("FORCE_REBOOT", null)) : true
               );
               responseObject.put("ERROR_OCCURED_MACHINES_EXPORT_SETTINGS", ReportExportUtil.getExportSettings("", 402));
               responseObject.put("IS_INSTALL_ACTION_PERMITTED", LogonAgentInstallationHandler.isRemoteActionLicensed());
               responseObject.put("SUPPORTED_CHARSETS", CommonUtil.SUPPORTED_CHARSETS);
               responseObject.put("FILE_ENCODING", StandardCharsets.UTF_8.toString());
            }

            if (computersType.equalsIgnoreCase("NEW")) {
               responseObject.put("ERROR_COMPUTERS_COUNT_IN_SELECTED_OUS", LogonAgentInstallationHandler.getComputersCount(domainName, "ERROR", requestObject));
            }

            return;
         }
      } catch (ADSSPException var18) {
         logger.log(Level.SEVERE, "::Exception message::" + var18.getMessage(), (Throwable)var18);
         responseObject.put("eSTATUS", var18.getMessage());
         return;
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "::Exception message::" + var19.getMessage(), (Throwable)var19);
         responseObject.put("eSTATUS", var19.getMessage());
         return;
      } finally {
         JSONObject reportDetailsx = responseObject.optJSONObject("REPORT_DETAILS");
         if (!reportDetailsx.isEmpty() && reportDetailsx.has("COMPUTER_DETAILS")) {
            LogonAgentInstallationHandler.removeSensitiveProps(reportDetailsx.getJSONArray("COMPUTER_DETAILS"));
         }

         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }

   public void importComputersFromCSV(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         if (!AccessURLHandler.isHttpsEnabled()) {
            responseObject.put("SHOW_ENABLE_HTTPS_MESSAGE", true);
            throw new ADSSPException("adssp.configuration.gina.gina_install.enable_https");
         }

         CommonUtil.parseRequest(request, requestObject);
         File csvFile = ClientUtil.getFileFromRequest(request, "CSV_FILE");
         if (csvFile == null) {
            throw new Exception("INVALID_FILE");
         }

         String domainName = requestObject.optString("DOMAIN_NAME", DomainHandler.getDefaultDomain(AuthUtil.getUserCredential().getLoginId()));
         String csvFileName = csvFile.getName();
         logger.log(Level.INFO, "CSV File Name : " + csvFileName);
         String encodingFormat = requestObject.optString("FILE_ENCODING", null);
         Hashtable csvHash = ReportUtil.getListFromCSV(csvFile, encodingFormat);
         Vector headerVector = (Vector)csvHash.get("HeaderVector");
         logger.log(Level.INFO, "Header Vector : " + headerVector);
         String headerString = headerVector.size() > 0 ? headerVector.get(0).toString() : "";
         if (headerVector.size() != 1 || !headerString.equalsIgnoreCase("name") && !headerString.equalsIgnoreCase("dNSHostName")) {
            logger.log(Level.INFO, "CSV File header is not match to Import Computers");
            throw new Exception("adssp.admin.policies.import_computer.mismatch_option");
         }

         ArrayList csvList = (ArrayList)csvHash.get("CsvList");
         List<String> allCSVComputers = new ArrayList<>();

         for (Object csvRow : csvList) {
            allCSVComputers.add(((Vector)csvRow).get(0).toString().toUpperCase());
         }

         List<String> validComputerNames = new ArrayList<>();
         List<String> validComputerGUIDs = new ArrayList<>();
         List<String> invalidComputerNames = new ArrayList<>();
         JSONArray validComputerDetails = processComputersList(domainName, headerString, allCSVComputers, validComputerNames, validComputerGUIDs, requestObject);

         for (String allComputer : allCSVComputers) {
            if (!validComputerNames.contains(allComputer.toLowerCase())) {
               invalidComputerNames.add(allComputer);
            }
         }

         if (validComputerNames.size() > 0) {
            request.getSession().setAttribute("GINA_IMPORTED_COMPUTERS", validComputerGUIDs);
            responseObject.put("sSTATUS", "SUCCESS");
         } else {
            responseObject.put("eSTATUS", "adssp.configuration.gina.csvimport.text_cannot_import_computers");
         }

         if (invalidComputerNames.size() > 0) {
            request.getSession().setAttribute("GINA_INVALID_COMPUTERS", invalidComputerNames);
            responseObject.put("INVALID_COMPUTER_COUNT", invalidComputerNames.size());
            if (validComputerNames.size() > 0) {
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
               String alert = MessageFormat.format(
                  rb.getString("adssp.configuration.gina.csvimport.few_computer_not_import"), invalidComputerNames.size(), allCSVComputers.size()
               );
               responseObject.put("wSTATUS", alert);
            }
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "::Exception message::" + var20.getMessage(), (Throwable)var20);
         responseObject.put("eSTATUS", var20.getMessage());
      }

      CommonUtil.setResponsePlainText(request, response, responseObject);
   }

   public void getInvalidComputerList(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObject = new JSONObject();

      try {
         ArrayList invalidComputer = new ArrayList();
         if (request.getSession().getAttribute("GINA_INVALID_COMPUTERS") != null) {
            invalidComputer = (ArrayList)request.getSession().getAttribute("GINA_INVALID_COMPUTERS");
         }

         responseObject.put("GINA_INVALID_COMPUTERS", invalidComputer);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "::Exception message::" + var5.getMessage(), (Throwable)var5);
         responseObject.put("eSTATUS", var5.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void stopInstallation(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         ServerThreadPool threadPool = ServerThreadPool.getInstance();
         LogonAgentListener listener = (LogonAgentListener)request.getSession().getAttribute("GINA_LISTENER");
         if (threadPool.isRunning(request.getSession().getId()) && listener != null) {
            logger.log(Level.INFO, "Stopping the " + requestObject.optString("INSTALL_ACTION") + " process");
            listener.stop();
            responseObject.put("sSTATUS", "adssp.common.text.success");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage(), (Throwable)var7);
         responseObject.put("eSTATUS", var7.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getInstallationStatus(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         isProcessRunningInSession(request.getSession(), responseObject);
         JSONObject computerDetails = responseObject.optJSONObject("REPORT_DETAILS");
         if (!computerDetails.isEmpty()) {
            LogonAgentInstallationHandler.removeSensitiveProps(computerDetails.getJSONArray("COMPUTER_DETAILS"));
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public static boolean isProcessRunningInSession(HttpSession session, JSONObject responseObject) {
      ServerThreadPool threadPool = ServerThreadPool.getInstance();
      Boolean isProcessRunning = false;

      try {
         LogonAgentListener listener = (LogonAgentListener)session.getAttribute("GINA_LISTENER");
         JSONObject processDetails = new JSONObject();
         responseObject.put("PROCESS_DETAILS", processDetails);
         if (threadPool.isRunning(session.getId())) {
            processDetails.put("IS_PROCESS_RUNNING", true);
            isProcessRunning = true;
         }

         if (listener != null) {
            responseObject.put("REPORT_DETAILS", new JSONObject().put("COMPUTER_DETAILS", listener.getComputersList()));
            processDetails.put("TOTAL_COUNT", listener.getComputersList().size());
            processDetails.put("INSTALLED_COUNT", listener.getInstalledCount());
            processDetails.put("INSTALL_ACTION", LogonAgentInstallationHandler.getAction(listener.getInstallAction()));
            processDetails.put("IS_STOPPED", listener.isStopped());
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage(), (Throwable)var6);
      }

      return isProcessRunning;
   }

   public void exportReport(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         String domainName = request.getParameter("DOMAIN_NAME");
         List reportList = ReportUtil.getReportList(new Long[]{4L});
         if (!PrivilegeAuthorizer.isReportOperationAllowed(reportId, request, reportList) || !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         ReportHandler.exportReport(request, response);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage(), (Throwable)var6);
      }
   }

   public void mailReport(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusObj = new JSONObject();

      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         String domainName = request.getParameter("DOMAIN_NAME");
         List reportList = ReportUtil.getReportList(new Long[]{4L});
         if (!PrivilegeAuthorizer.isReportOperationAllowed(reportId, request, reportList) || !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         if (!ADSSPRoleHandler.isAdminUser(AuthUtil.getUserCredential().getLoginId()) && FileUtil.isUNCFilePath(request.getParameter("STORAGE_PATH"))) {
            throw new ADSSPException("adssp.reports.schedule_reports.storage_path.unc_storage_path");
         }

         statusObj.put("sSTATUS", ReportHandler.sendReportMail(request, response));
      } catch (ADSSPException var7) {
         logger.log(Level.SEVERE, "::Exception message in mailReport::" + var7.getMessage(), (Throwable)var7);
         statusObj.put("eSTATUS", var7.getMessage());
      } catch (Exception var8) {
         statusObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message in mailReport::" + var8.getMessage(), (Throwable)var8);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, statusObj.toString());
   }

   public void saveExportSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusObj = new JSONObject();
      JSONObject exportSettings = new JSONObject();

      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         List reportList = ReportUtil.getReportList(new Long[]{4L});
         if (!PrivilegeAuthorizer.isReportOperationAllowed(reportId, request, reportList)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         ReportUtil.parseExportSettings(request, reportId, exportSettings);
         ReportExportUtil.setExportSettings(exportSettings);
         statusObj.put("sSTATUS", "adssp.reports.export_save_success");
      } catch (Exception var7) {
         statusObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage(), (Throwable)var7);
      }

      CommonUtil.setResponsePlainText(request, response, statusObj);
   }
}
