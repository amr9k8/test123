package com.manageengine.adssp.client.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.adssp.server.admin.RestrictUsersHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportSchedulerHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.export.ReportExportUtil;
import com.manageengine.adssp.server.reports.export.ReportExporter;
import com.manageengine.adssp.server.reports.listener.AbstractListener;
import com.manageengine.adssp.server.scheduler.RestrictUsersSchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LicenseManagementServlet {
   private static Logger logger = Logger.getLogger(LicenseManagementServlet.class.getName());
   private static volatile LicenseManagementServlet instance = null;
   public static final String SSP_RU_SCHEDULER = "SSPRestrictUsersScheduler";

   public static LicenseManagementServlet getInstance() {
      if (instance == null) {
         synchronized (LicenseManagementServlet.class) {
            if (instance == null) {
               instance = new LicenseManagementServlet();
            }
         }
      }

      return instance;
   }

   public void getRestrictedUsers(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         requestObj.put("LOGIN_ID", loginId);
         requestObj.put("REPORT_ID", 306);
         String defaultDomainName = DomainHandler.getDefaultDomain(loginId);
         boolean isSelectAll = Boolean.parseBoolean(requestObj.optString("SELECT_ALL"));
         boolean deSelectAll = Boolean.parseBoolean(requestObj.optString("DESELECT_ALL"));
         boolean clearAll = Boolean.parseBoolean(requestObj.optString("CLEAR_ALL_USERS"));
         if (!requestObj.has("DOMAIN_NAME")) {
            requestObj.put("DOMAIN_NAME", defaultDomainName);
         }

         String domainName = requestObj.optString("DOMAIN_NAME", null);
         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         String action = requestObj.optString("ACTION");
         logger.log(Level.INFO, "The Action from the request is " + action);
         ArrayList selectedUsers = new ArrayList();
         if (!requestObj.optString("SEARCH_CRITERIA", "").equalsIgnoreCase("")) {
            JSONArray selectedUsersArr = RestrictUsersHandler.getUsers(true, request, requestObj);

            for (int i = 0; i < selectedUsersArr.length(); i++) {
               JSONObject selectedUserObj = selectedUsersArr.getJSONObject(i);
               selectedUsers.add(selectedUserObj.optString("OBJECT_GUID", null));
            }

            requestObj.put("SEARCH_VIEW_OBJECTS", selectedUsers);
         }

         if (request.getSession().getAttribute("SELECT_ALL") != null
            && !(Boolean)request.getSession().getAttribute("SELECT_ALL")
            && (isSelectAll || deSelectAll)
            && clearAll
            && !requestObj.optString("SEARCH_CRITERIA", "").equalsIgnoreCase("")) {
            if (isSelectAll) {
               requestObj.put("SELECTED_USERS", selectedUsers);
            } else if (deSelectAll) {
               requestObj.put("REJECTED_USERS", selectedUsers);
            }

            ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
            isSelectAll = false;
         } else if (request.getSession().getAttribute("SELECT_ALL") != null
            && (Boolean)request.getSession().getAttribute("SELECT_ALL")
            && (isSelectAll || deSelectAll)
            && clearAll
            && !requestObj.optString("SEARCH_CRITERIA", "").equalsIgnoreCase("")) {
            if (isSelectAll) {
               requestObj.put("SELECTED_USERS", selectedUsers);
            } else if (deSelectAll) {
               requestObj.put("REJECTED_USERS", selectedUsers);
            }

            ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
            request.getSession().setAttribute("SELECTED_USERS", new ArrayList());
            isSelectAll = true;
         } else if (!"INIT".equalsIgnoreCase(action) && !clearAll) {
            ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
         } else {
            request.getSession().setAttribute("SELECTED_USERS", new ArrayList());
            request.getSession().setAttribute("REJECTED_USERS", new ArrayList());
            request.getSession().setAttribute("SELECT_ALL", false);
         }

         if ("UNRESTRICT_USERS".equalsIgnoreCase(action)) {
            ArrayList selectedUsersList = (ArrayList)session.getAttribute("SELECTED_USERS");
            ArrayList rejectedUsersList = (ArrayList)session.getAttribute("REJECTED_USERS");
            requestObj.put("SEARCH_CRITERIA", "");
            Boolean selectAll = Boolean.valueOf(requestObj.optString("SELECT_ALL", "false"));
            if (selectAll) {
               ArrayList usersList = RestrictUsersHandler.getUsersGuidList(request, requestObj);
               if (selectedUsersList != null) {
                  selectedUsersList.addAll(usersList);
               } else {
                  selectedUsersList = usersList;
               }

               selectedUsersList.removeAll(rejectedUsersList);
            }

            RestrictUsersHandler.unRestrictUsers(selectedUsersList, requestObj.optString("DOMAIN_NAME", null));
            request.getSession().setAttribute("SELECTED_USERS", new ArrayList());
            request.getSession().setAttribute("REJECTED_USERS", new ArrayList());
            responseObj.put("sSTATUS", rb.getString("adssp.admin.general.restricted_users.status.message"));
            isSelectAll = false;
         }

         responseObj.put("SELECTED_DOMAIN", requestObj.optString("DOMAIN_NAME", null));
         responseObj.put("DEFAULT_DOMAIN", defaultDomainName);
         responseObj.put("DEFAULT_DOMAIN_DN", DomainHandler.getDomainData("DOMAIN_NAME", defaultDomainName, "DEFAULT_NAMING_CONTEXT"));
         responseObj.put("RESULT_USERS_COUNT", RestrictUsersHandler.getUsersCount(request, requestObj));
         responseObj.put("RESULT_USERS_LIST", RestrictUsersHandler.getUsers(false, request, requestObj));
         JSONArray columnList = RestrictUsersHandler.getColumnList();
         RestrictUsersHandler.setSearchCriteriaInColumnList(requestObj.optString("SEARCH_CRITERIA"), columnList);
         responseObj.put("COLUMN_LIST", columnList);
         request.getSession().setAttribute("SELECT_ALL", isSelectAll);
         if (requestObj.optString("SEARCH_CRITERIA").equals("")) {
            request.getSession().setAttribute("TOTAL_COUNT", responseObj.getInt("RESULT_USERS_COUNT"));
         }

         responseObj.put("SELECT_ALL", isSelectAll);
         responseObj.put("EXPORT_SETTINGS", ReportExportUtil.getExportSettings("", 306));
         ReportUtil.updateSelectedList(request, responseObj, "RESULT_USERS_LIST", "OBJECT_GUID");
         responseObj.put(
            "SELECT_ALL_USERS_COUNT", responseObj.getInt("RESULT_USERS_COUNT") - (responseObj.optBoolean("IS_TECHNICIAN_IN_RESULT", false) ? 1 : 0)
         );
         responseObj.put(
            "SORT_COLUMN_ATTRIB_ID",
            requestObj.has("SORT_COLUMN_ATTRIB_ID") && requestObj.getInt("SORT_COLUMN_ATTRIB_ID") != -1
               ? Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null))
               : 1
         );
         responseObj.put("SELECT_FIELD", true);
         responseObj.put("SHOW_EXPORT_FIELD", ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.REPORTS_MAIL_EXPORT));
         this.setResponseObj(request, requestObj, responseObj);
      } catch (ADSSPException var19) {
         logger.log(Level.SEVERE, "::Exception message::" + var19.getMessage());
         responseObj.put("eSTATUS", var19.getMessage());
      } catch (Exception var20) {
         responseObj.put("eSTATUS", rb.getString("adssp.admin.general.restricted_users.status.message_failed"));
         logger.log(Level.SEVERE, "::Exception message::" + var20.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getToBeRestrictedUsers(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         requestObj.put("LOGIN_ID", loginId);
         Hashtable userHash = ADMPUserHandler.getUser(loginId);
         String loggedOnUserName = (String)userHash.get("NAME");
         String defaultDomainName = DomainHandler.getDefaultDomain(loginId);
         String loggedOnUserObjectGuid = UserUtil.getUserObjectGUIDFromName(loggedOnUserName, defaultDomainName);
         String reportId = requestObj.optString("REPORT_ID", null);
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         String prevReportId = String.valueOf(session.getAttribute("previousReportId"));
         String prevDomainName = (String)session.getAttribute("previousDomainName");
         boolean isSelectAll = Boolean.parseBoolean(requestObj.optString("SELECT_ALL"));
         boolean deSelectAll = Boolean.parseBoolean(requestObj.optString("DESELECT_ALL"));
         boolean clearAll = Boolean.parseBoolean(requestObj.optString("CLEAR_ALL_USERS"));
         if (!requestObj.has("DOMAIN_NAME")) {
            requestObj.put("DOMAIN_NAME", defaultDomainName);
            domainName = defaultDomainName;
         }

         requestObj.put("DONT_INHERIT_OUS", !ReportHandler.isChildOUsInherited(loginId, 306L, domainName));
         ArrayList selectedUsers = new ArrayList();
         if (!requestObj.optString("SEARCH_CRITERIA", "").equalsIgnoreCase("")) {
            JSONArray selectedUsersArr = null;
            String colName = null;
            if ("305".equalsIgnoreCase(reportId)) {
               String usersTable = DomainUtil.getDomainUserTableName(domainName);
               selectedUsersArr = RestrictUsersHandler.getDeletedUsers(usersTable, requestObj, true);
               colName = "SAM_ACCOUNT_NAME";
            } else {
               requestObj.put("IS_SELECT_ALL_ROWS", true);
               responseObj = this.generateUsers(request, requestObj);
               requestObj.remove("IS_SELECT_ALL_ROWS");
               selectedUsersArr = responseObj.getJSONArray("RESULT_USERS_LIST");
               colName = "OBJECT_GUID";
            }

            for (int i = 0; i < selectedUsersArr.length(); i++) {
               JSONObject selectedUserObj = selectedUsersArr.getJSONObject(i);
               selectedUsers.add(selectedUserObj.optString(colName, null));
            }

            requestObj.put("SEARCH_VIEW_OBJECTS", selectedUsers);
         }

         if (request.getSession().getAttribute("SELECT_ALL") != null
            && !(Boolean)request.getSession().getAttribute("SELECT_ALL")
            && (isSelectAll || deSelectAll)
            && clearAll
            && !requestObj.optString("SEARCH_CRITERIA", "").equalsIgnoreCase("")) {
            if (isSelectAll) {
               requestObj.put("SELECTED_USERS", selectedUsers);
            } else if (deSelectAll) {
               requestObj.put("REJECTED_USERS", selectedUsers);
            }

            ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
            isSelectAll = false;
         } else if (request.getSession().getAttribute("SELECT_ALL") != null
            && (Boolean)request.getSession().getAttribute("SELECT_ALL")
            && (isSelectAll || deSelectAll)
            && clearAll
            && !requestObj.optString("SEARCH_CRITERIA", "").equalsIgnoreCase("")) {
            if (isSelectAll) {
               requestObj.put("SELECTED_USERS", selectedUsers);
            } else if (deSelectAll) {
               requestObj.put("REJECTED_USERS", selectedUsers);
            }

            ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
            request.getSession().setAttribute("SELECTED_USERS", new ArrayList());
            isSelectAll = true;
         } else if ((reportId.equalsIgnoreCase(prevReportId) || domainName.equalsIgnoreCase(prevDomainName)) && !clearAll) {
            ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
         } else {
            request.getSession().setAttribute("SELECTED_USERS", new ArrayList());
            request.getSession().setAttribute("REJECTED_USERS", new ArrayList());
            request.getSession().setAttribute("SELECT_ALL", false);
         }

         if ("305".equalsIgnoreCase(reportId)) {
            responseObj = this.generateDeletedUsers(request, requestObj);
            responseObj.put("SELECT_FIELD", true);
            session.setAttribute("previousReportId", Integer.parseInt(reportId));
            session.setAttribute("previousDomainName", domainName);
         } else {
            responseObj = this.generateUsers(request, requestObj);
         }

         responseObj.put("SELECT_ALL", isSelectAll);
         if (responseObj.has("IS_GENERATING") && !responseObj.getBoolean("IS_GENERATING") || "305".equalsIgnoreCase(reportId)) {
            if (responseObj.optBoolean("IS_TECHNICIAN_IN_RESULT", false)) {
               if (session.getAttribute("REJECTED_USERS") != null && !((ArrayList)session.getAttribute("REJECTED_USERS")).contains(loggedOnUserObjectGuid)) {
                  ((ArrayList)session.getAttribute("REJECTED_USERS")).add(loggedOnUserObjectGuid);
               }

               ((ArrayList)session.getAttribute("SELECTED_USERS")).remove(loggedOnUserObjectGuid);
            } else if (session.getAttribute("REJECTED_USERS") != null && ((ArrayList)session.getAttribute("REJECTED_USERS")).contains(loggedOnUserObjectGuid)) {
               ((ArrayList)session.getAttribute("REJECTED_USERS")).remove(loggedOnUserObjectGuid);
               ((ArrayList)session.getAttribute("SELECTED_USERS")).remove(loggedOnUserObjectGuid);
            }

            ReportUtil.updateSelectedList(request, responseObj, "RESULT_USERS_LIST", "305".equalsIgnoreCase(reportId) ? "SAM_ACCOUNT_NAME" : "OBJECT_GUID");
         }

         if (requestObj.optString("SEARCH_CRITERIA").equals("")) {
            request.getSession().setAttribute("TOTAL_COUNT", responseObj.getInt("RESULT_USERS_COUNT"));
         }

         responseObj.put(
            "SELECT_ALL_USERS_COUNT", responseObj.getInt("RESULT_USERS_COUNT") - (responseObj.optBoolean("IS_TECHNICIAN_IN_RESULT", false) ? 1 : 0)
         );
         responseObj.put("SELECTED_DOMAIN", requestObj.optString("DOMAIN_NAME", null));
         responseObj.put("DEFAULT_DOMAIN", defaultDomainName);
         responseObj.put("DEFAULT_DOMAIN_DN", DomainHandler.getDomainData("DOMAIN_NAME", defaultDomainName, "DEFAULT_NAMING_CONTEXT"));
         responseObj.put("LOGGED_ON_USER_NAME", loggedOnUserName);
         responseObj.put("SHOW_EXPORT_FIELD", ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.REPORTS_MAIL_EXPORT));
         request.getSession().setAttribute("SELECT_ALL", isSelectAll);
         this.setResponseObj(request, requestObj, responseObj);
      } catch (Exception var23) {
         logger.log(Level.SEVERE, "::Exception message::" + var23.getMessage(), (Throwable)var23);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public JSONObject generateUsers(HttpServletRequest request, JSONObject requestObj) throws Exception {
      JSONObject restrictUsers = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         Integer reportId = Integer.parseInt(requestObj.optString("REPORT_ID", null));
         String action = requestObj.optString("ACTION", null);
         Long generationId = 0L;
         ReportUtil.setReportOUMapping(requestObj, loginId, domainName);
         String domainDN = DomainUtil.getDomainData(requestObj.optString("DOMAIN_NAME", null), "DEFAULT_NAMING_CONTEXT");
         String[] domainsDN = new String[]{domainDN};
         JSONObject domains = DomainHandler.getDomainsAndOUs(loginId, true);
         requestObj.put("dnDomainNameMap", domains.get("dnDomainNameMap"));
         requestObj.put("domains", domainsDN);
         if (reportId != 0 && !"".equalsIgnoreCase(action)) {
            try {
               AbstractListener listener = (AbstractListener)request.getSession().getAttribute("RESTRICT_REPORT_LISTENER");
               if ("GENERATE".equalsIgnoreCase(action)) {
                  if (!"".equals(request.getParameter("GENERATION_ID"))) {
                     listener.setGenerationId(request);
                  } else {
                     listener = this.initializeListener(request);
                     session.setAttribute("RESTRICT_REPORT_LISTENER", listener);
                     listener.start(reportId, request, requestObj);
                  }

                  restrictUsers.put("GENERATION_ID", listener.getGenerationId());
                  restrictUsers.put("IS_GENERATING", !listener.isCompletedAction());
               } else if (listener != null && "STOP".equalsIgnoreCase(action)) {
                  listener.setGenerationId(request);
                  listener.stop(request);
                  restrictUsers.put("IS_GENERATING", false);
               }

               if (listener.getGenerationId() != null) {
                  ArrayList attributeList = ReportAttributeHandler.getInstance().getViewColumn(reportId);
                  String nextAction = "RestrictShowList";
                  listener.setReportRows(request, requestObj, attributeList, nextAction);
                  if (reportId == 301) {
                     Map inputParams = (Map)session.getAttribute("inputParams");
                     restrictUsers.put("DC_LIST", listener.getDCStatus());
                     restrictUsers.put("INPUT_PARAMS", inputParams);
                  }

                  restrictUsers.put("RESULT_USERS_LIST", request.getAttribute("RESULT") != null ? (ArrayList)request.getAttribute("RESULT") : new ArrayList());
                  if (request.getAttribute("errorMsg") != null) {
                     restrictUsers.put("ERROR_MESSAGE", request.getAttribute("errorMsg"));
                  }

                  restrictUsers.put(
                     "RESULT_USERS_COUNT",
                     !listener.isCompletedAction()
                        ? listener.getResultCount()
                        : (request.getAttribute("RECORDS_COUNT") != null ? request.getAttribute("RECORDS_COUNT") : 0)
                  );
                  JSONArray columnList = new JSONArray(attributeList);
                  RestrictUsersHandler.setSearchCriteriaInColumnList(requestObj.optString("SEARCH_CRITERIA"), columnList);
                  restrictUsers.put("COLUMN_LIST", columnList);
                  restrictUsers.put("EXPORT_SETTINGS", ReportExportUtil.getExportSettings("", reportId));
                  int sortColAttId = -1;
                  if (requestObj.has("SORT_COLUMN_ATTRIB_ID") && Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null)) != -1) {
                     sortColAttId = Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null));
                  } else {
                     JSONObject defSortObj = listener.getDefaultSortingObj(attributeList);
                     sortColAttId = Integer.parseInt(defSortObj.optString("ATTRIB_ID", null));
                  }

                  restrictUsers.put("SORT_COLUMN_ATTRIB_ID", sortColAttId);
                  int resultCount = restrictUsers.getInt("RESULT_USERS_COUNT");
                  boolean isTechnicianInResult = checkIsTechnicianInReportResult(request, requestObj, listener.getGenerationId());
                  restrictUsers.put("IS_TECHNICIAN_IN_RESULT", isTechnicianInResult);
                  restrictUsers.put("SELECT_FIELD", resultCount > 0 && (resultCount != 1 || !isTechnicianInResult));
                  session.setAttribute("RESTRICTED_BEAN", requestObj);
               }

               session.setAttribute("previousReportId", reportId);
               session.setAttribute("previousDomainName", domainName);
            } catch (Exception var20) {
               logger.log(Level.SEVERE, "::Exception message::" + var20.getMessage(), (Throwable)var20);
            }
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "::Exception message::" + var21.getMessage(), (Throwable)var21);
      }

      return restrictUsers;
   }

   public JSONObject generateDeletedUsers(HttpServletRequest request, JSONObject requestObj) throws Exception {
      JSONObject deletedUsers = new JSONObject();

      try {
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         String usersTable = DomainUtil.getDomainUserTableName(domainName);
         deletedUsers.put("RESULT_USERS_LIST", RestrictUsersHandler.getDeletedUsers(usersTable, requestObj, false));
         deletedUsers.put("RESULT_USERS_COUNT", RestrictUsersHandler.getDeletedUsersCount(usersTable, requestObj));
         JSONArray attributeList = new JSONArray();
         JSONObject attribute = new JSONObject(
            "{ATTRIB_ID:1,ATTRIB_COLUMN_NAME:SAM_ACCOUNT_NAME,ATTRIB_DISP_NAME:adssp.reports.common.text.sam_name,SHOW_SEARCH:true,IS_SORT_AVAIL:true}"
         );
         attributeList.put(attribute);
         RestrictUsersHandler.setSearchCriteriaInColumnList(requestObj.optString("SEARCH_CRITERIA"), attributeList);
         deletedUsers.put("COLUMN_LIST", attributeList);
         int sortColAttId = -1;
         if (requestObj.has("SORT_COLUMN_ATTRIB_ID") && Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null)) != -1) {
            sortColAttId = Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null));
         } else {
            sortColAttId = 1;
         }

         deletedUsers.put("SORT_COLUMN_ATTRIB_ID", sortColAttId);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "::Exception message::" + var9.getMessage(), (Throwable)var9);
      }

      return deletedUsers;
   }

   public void toRestrictUsers(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         if (StringUtil.isEmpty(domainName)) {
            throw new ADSSPException("adssp.common.error.inavlid_request");
         }

         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
         ArrayList selectedUsersList = (ArrayList)request.getSession().getAttribute("SELECTED_USERS");
         ArrayList rejectedUsersList = (ArrayList)request.getSession().getAttribute("REJECTED_USERS");
         Integer reportId = Integer.parseInt(requestObj.optString("REPORT_ID", null));
         if (reportId == 305) {
            RestrictUsersHandler.deleteUnOwnedLicenses(selectedUsersList, rejectedUsersList, domainName);
         } else {
            if (requestObj.optBoolean("SELECT_ALL")) {
               Hashtable reportParams = new Hashtable();
               reportParams.put("REPORT_GENERATION_ID", Long.parseLong(requestObj.optString("GENERATION_ID", null)));
               reportParams.put("REJECTED_USERS_LIST", rejectedUsersList);
               selectedUsersList = RestrictUsersHandler.getGeneratedUsers(reportParams);
            }

            if (selectedUsersList.size() != 0) {
               RestrictUsersHandler.addUserToRestrict(selectedUsersList, domainName, reportId);
            }
         }

         responseObj.put("sSTATUS", rb.getString("adssp.admin.restrict_users.restrict_users_success"));
      } catch (ADSSPException var11) {
         logger.log(Level.SEVERE, "::Exception message::" + var11.getMessage());
         responseObj.put("eSTATUS", var11.getMessage());
      } catch (Exception var12) {
         responseObj.put("eSTATUS", rb.getString("adssp.admin.restrict_users.restrict_users_fail"));
         logger.log(Level.SEVERE, "::Exception in Restricting Users::" + var12.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void setResponseObj(HttpServletRequest request, JSONObject requestObj, JSONObject responseObj) {
      try {
         HttpSession session = request.getSession();
         long loginId = requestObj.getLong("LOGIN_ID");
         int reportId = requestObj.getInt("REPORT_ID");
         responseObj.put("SHOW_ALERT_INFO", session.getAttribute("SHOW_ALERT_INFO") == null || (Boolean)session.getAttribute("SHOW_ALERT_INFO"));
         responseObj.put("LICENSE_INFO", LicenseUtil.getLicenseInfo());
         JSONArray configuredDomains = DomainHandler.getDomainListObject();
         responseObj.put("CONFIGURED_DOMAINS", configuredDomains);
         responseObj.put("SELECTED_OUS", RestrictUsersHandler.setSelectedOus(loginId, reportId, configuredDomains));
         responseObj.put("SELECTED_DOMAIN_OUS", ReportHandler.getReportDomainOus(306, configuredDomains));
         responseObj.put("DONT_INHERITED_CHILD_OU_DOMAINS", ReportHandler.getDontInheritedDomains(loginId, 306, configuredDomains));
         responseObj.put("FROM_INDEX", requestObj.optInt("FROM_INDEX", 0));
         responseObj.put("RANGE", requestObj.optInt("RANGE", 25));
         responseObj.put("START_COUNT", requestObj.optString("START_COUNT", "1"));
         responseObj.put("END_COUNT", requestObj.optString("END_COUNT", "25"));
         responseObj.put("SEARCH_CRITERIA", requestObj.optString("SEARCH_CRITERIA", null));
         responseObj.put("IS_ASCENDING", requestObj.optBoolean("IS_ASCENDING", true));
         responseObj.put("IS_MAIL_CONFIGURED", MailHandler.isMailConfigured());
         Properties mailProps = ServerUtil.getMailServerSettings();
         responseObj.put("STORAGE_PATH", FileUtil.maskInstallationDirectory(FileUtil.getFolderPath("audit-data")));
         responseObj.put("ADMIN_MAIL_ID", mailProps.get("ADMIN_MAIL_ID"));
         responseObj.put("SELECTED_USERS_COUNT", getSelectedObjCount(request, responseObj));
         responseObj.put("CURRENT_VIEW_SELECTED_USERS_COUNT", getCurrentViewSelectedObjCount(request, responseObj, requestObj));
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "::Exception message::" + var10.getMessage(), (Throwable)var10);
      }
   }

   public void getComputerList(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         if ("INIT".equals(requestObj.optString("ACTION", null))) {
            request.getSession().setAttribute("REJECTED_COMPUTERS", new ArrayList());
            request.getSession().setAttribute("SELECTED_COMPUTERS", new ArrayList());
         }

         RestrictUsersHandler.checkAndSetSelectedComputers(request, requestObj);
         responseObj = RestrictUsersHandler.getComputerList(request, requestObj);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "::Exception message::" + var5.getMessage(), (Throwable)var5);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void exportReport(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObj = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         List reportList = ReportUtil.getReportList(new Long[]{10002L});
         if (PrivilegeAuthorizer.isReportOperationAllowed(reportId, request, reportList)
            && ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.LICENSE_USER_MANAGEMENT_ACTION)) {
            JSONObject requestObj = new JSONObject();
            CommonUtil.parseRequest(request, requestObj);
            String reportIdStr = requestObj.optString("REPORT_ID", null);
            String fileFormat = requestObj.optString("REPORT_TYPE", null);
            String domainName = requestObj.optString("DOMAIN_NAME", null);
            if (StringUtil.isEmpty(domainName)) {
               throw new ADSSPException("adssp.common.error.inavlid_request");
            }

            if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
               throw new ADSSPException("adssp.login.permission_denied_contact_admin");
            }

            if (RestrictUsersHandler.RESTRICTED_USER_REP_ID.toString().equals(reportIdStr)) {
               ReportExporter.getInstance().generateReport(request, response, reportIdStr, fileFormat, requestObj);
            } else {
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
               Map inputParams = new HashMap();
               AbstractListener listener = (AbstractListener)session.getAttribute("RESTRICT_REPORT_LISTENER");
               if (reportId != null) {
                  JSONObject exportSettings = ReportExportUtil.getExportSettings(fileFormat, reportId);
                  inputParams.put("EXS_LOGO_PATH", exportSettings.get("EXS_LOGO_PATH"));
                  inputParams.put("EXS_LOGO_IN_ALL_HEADER", exportSettings.get("EXS_LOGO_IN_ALL_HEADER"));
                  inputParams.put("reportType", fileFormat);
                  inputParams.put(
                     "date",
                     ((SimpleDateFormat)TimeZoneUtil.getCustomDateFormat(requestObj).get("simpleDateFormat")).format(new Date(System.currentTimeMillis()))
                  );
                  String exsDescription = exportSettings.optString("EXS_DESCRIPTION", null);
                  inputParams.put("EXS_DESCRIPTION", exsDescription);
                  if (rb.getString(exsDescription) != null) {
                     inputParams.put("EXS_DESCRIPTION", rb.getString(exsDescription));
                  }
               }

               ArrayList attributelist = ReportAttributeHandler.getInstance().getViewColumn(reportId);
               DataObject obj = ReportHandler.getReportDetails(reportId);
               Row r = obj.getFirstRow("ADSMReports");
               String reportName = rb.getString((String)r.get("REPORT_NAME")) + "_" + domainName;
               request.setAttribute("reportFileName", reportName);
               String reportFileName = (String)r.get("REPORT_FILE_NAME");
               String basepath = request.getSession().getServletContext().getRealPath("/");
               reportFileName = basepath + "resources" + File.separator + "jasperreports" + File.separator + "jrxml" + File.separator + reportFileName;
               listener.exportReport(reportFileName, fileFormat, attributelist, inputParams, request, response, "true");
            }

            return;
         }

         throw new ADSSPException("adssp.login.permission_denied_contact_admin");
      } catch (ADSSPException var20) {
         responseObj.put("eSTATUS", var20.getMessage());
         logger.log(Level.SEVERE, "::Exception message::" + var20.getMessage(), (Throwable)var20);
      } catch (Exception var21) {
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message::" + var21.getMessage(), (Throwable)var21);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public AbstractListener initializeListener(HttpServletRequest request) throws Exception {
      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         DataObject dO = ReportHandler.getReportDetails(reportId);
         Row row = dO.getFirstRow("ADSMReports");
         String className = (String)row.get("CLASS_NAME");
         Class classToInvoke = Class.forName(className.trim());
         AbstractListener listener = (AbstractListener)classToInvoke.newInstance();
         listener.init(request, row);
         return listener;
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "::Exception message::" + var8.getMessage(), (Throwable)var8);
         return null;
      }
   }

   public void removeAlertInfo(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         HttpSession session = request.getSession();
         session.setAttribute("SHOW_ALERT_INFO", false);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage(), (Throwable)var6);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getRestrictScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         JSONArray schedulerProps = RestrictUsersSchedulerHandler.getSchedulersProps(loginId, false);
         setAvailableList(request, schedulerProps);
         responseObj.put("RESTRICT_SCHEDULE_DETAILS", schedulerProps);
         responseObj.put("CONFIGURED_DOMAINS", DomainHandler.getDomainListObject());
         responseObj.put("SCHEDULE_PERIODS_LIST", SchedulerUtil.getScheduleTimePeriods());
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage(), (Throwable)var7);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void createRestrictScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String action = request.getParameter("ACTION");
         JSONObject restrictionSchedulerDetails = new JSONObject();
         if ("edit".equalsIgnoreCase(action)) {
            HttpSession session = request.getSession();
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.parseLong(request.getParameter("SCHEDULE_ID")) : null;
            restrictionSchedulerDetails = RestrictUsersSchedulerHandler.getSchedulerProps(scheduleId, loginId, true);
            restrictionSchedulerDetails.put(
               "MAIL_CONTENT", CommonUtil.removeUnsafeScripts(request, restrictionSchedulerDetails.optString("MAIL_CONTENT", null))
            );
            ReportSchedulerHandler.updateSelectedOUs(restrictionSchedulerDetails);
            RestrictUsersHandler.updateSelectedComputers(restrictionSchedulerDetails);
         }

         if (!restrictionSchedulerDetails.has("MAIL_SUBJECT")) {
            restrictionSchedulerDetails.put("MAIL_SUBJECT", "adssp.admin.license_mgmt.restrict_user.sch_mail_settings_sub");
            restrictionSchedulerDetails.put("MAIL_CONTENT", "adssp.admin.license_mgmt.restrict_user.sch_mail_settings_msg_html");
            restrictionSchedulerDetails.put("ADMIN_MAIL_PRIORITY", "Medium");
            restrictionSchedulerDetails.put("FILE_FORMAT", "HTML");
            restrictionSchedulerDetails.put("ATTACHMENT_TYPE", "FILE");
            restrictionSchedulerDetails.put("STORAGE_PATH", FileUtil.maskInstallationDirectory(FileUtil.getFolderPath("audit-data")));
         }

         responseObj.put("SCHEDULER_PROPS", restrictionSchedulerDetails);
         Boolean isMailConfigured = MailHandler.isMailConfigured();
         responseObj.put("IS_MAIL_CONFIGURED", isMailConfigured);
         responseObj.put("EMAIL_ID", isMailConfigured ? ServerUtil.getMailServerSettings().get("ADMIN_MAIL_ID") : "");
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "::Exception message::" + var9.getMessage(), (Throwable)var9);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void deleteRestrictScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         HttpSession localHttpSession = request.getSession();
         Long loginId = (Long)localHttpSession.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.parseLong(request.getParameter("SCHEDULE_ID")) : null;
         if (!isRestrictUsersSchedule(scheduleId)) {
            responseObj.put("eSTATUS", "adssp.scheduler.common.del_sch_no_privilege");
            com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
            throw new ADSSPException("adssp.scheduler.common.del_sch_no_privilege");
         }

         boolean isDeleted = RestrictUsersSchedulerHandler.deleteScheduler(scheduleId, loginId);
         if (isDeleted) {
            responseObj.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_deleted");
         } else {
            responseObj.put("eSTATUS", "adssp.scheduler.common.del_sch_no_privilege");
         }

         JSONArray schedulerProps = RestrictUsersSchedulerHandler.getSchedulersProps(loginId, false);
         setAvailableList(request, schedulerProps);
         responseObj.put("RESTRICT_SCHEDULE_DETAILS", schedulerProps);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "::Exception message::" + var9.getMessage(), (Throwable)var9);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void enableDisableRestrictScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.valueOf(request.getParameter("SCHEDULE_ID")) : null;
         if (!isRestrictUsersSchedule(scheduleId)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         Criteria criteria = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "SCHEDULE_ID"), scheduleId, 0);
         if (!ADSSPRoleHandler.isDefaultAdmin(loginId)) {
            criteria = criteria.and(Column.getColumn("SSPRestrictUsersScheduler", "LOGIN_ID"), loginId, 0);
         }

         DataObject obj = DBUtil.getPersistence(new boolean[0]).get("SSPRestrictUsersScheduler", criteria);
         if (obj.isEmpty()) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         SchedulerHandler.enableDisable(scheduleId);
         responseObj.put("sSTATUS", "adssp.admin.dashboard_updater.scheduler_status_changed");
         JSONArray schedulerProps = RestrictUsersSchedulerHandler.getSchedulersProps(loginId, false);
         setAvailableList(request, schedulerProps);
         responseObj.put("RESTRICT_SCHEDULE_DETAILS", schedulerProps);
      } catch (ADSSPException var10) {
         logger.log(Level.SEVERE, "::Exception in enableDisableRestrictScheduler::" + var10.getMessage());
         responseObj.put("eSTATUS", var10.getMessage());
      } catch (Exception var11) {
         responseObj.put("eSTATUS", "adssp.common.text.update_failed");
         logger.log(Level.SEVERE, "::Exception message in enableDisableRestrictScheduler::" + var11.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   private static boolean isRestrictUsersSchedule(Long scheduleID) {
      Criteria criteria = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "SCHEDULE_ID"), scheduleID, 0);
      return DBUtil.isRowExist("SSPRestrictUsersScheduler", criteria, new SSPPersistenceBean[]{SSPPersistenceBean.Cached});
   }

   public void saveRestrictScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         requestObj.put("LOGIN_ID", loginId);
         Long scheduleId = Long.parseLong(requestObj.optString("SCHEDULE_ID", null));
         String scheduleName = requestObj.optString("SCHEDULE_NAME", null);
         JSONArray domainsList = new JSONArray(requestObj.optString("DOMAINS", null));
         if (domainsList.isEmpty()) {
            throw new ADSSPException("adssp.common.error.inavlid_request");
         }

         if (!ADSSPRoleHandler.isADSSPUser(loginId) && (domainsList.length() > 1 || !PrivilegeAuthorizer.isAuthorizedDomain((String)domainsList.get(0)))
            || scheduleId != 0L && !isRestrictUsersSchedule(scheduleId)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         if (!ADSSPRoleHandler.isAdminUser(AuthUtil.getUserCredential().getLoginId()) && FileUtil.isUNCFilePath(requestObj.optString("STORAGE_PATH"))) {
            throw new ADSSPException("adssp.reports.schedule_reports.storage_path.unc_storage_path");
         }

         if (SchedulerHandler.isSchedulerNameExist(scheduleId, scheduleName)) {
            responseObj.put("eSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_exists");
         } else {
            RestrictUsersSchedulerHandler.setSchedulerProps(request, requestObj);
            if (scheduleId == 0L) {
               responseObj.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_created");
            } else {
               responseObj.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_updated");
            }
         }
      } catch (ADSSPException var10) {
         logger.log(Level.SEVERE, "::Exception message::" + var10.getMessage());
         responseObj.put("eSTATUS", var10.getMessage());
      } catch (Exception var11) {
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "::Exception message::" + var11.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void setUnrestrictScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         if (StringUtil.isEmpty(domainName)) {
            throw new ADSSPException("adssp.common.error.inavlid_request");
         }

         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         Long flag = 0L;
         flag = flag + ("true".equalsIgnoreCase(request.getParameter("ACCOUNT_ENABLED")) ? 1L : 0L);
         flag = flag + ("true".equalsIgnoreCase(request.getParameter("SMART_CARD_USERS")) ? 2L : 0L);
         flag = flag + ("true".equalsIgnoreCase(request.getParameter("ACCOUNT_EXPIRY_CHANGED")) ? 4L : 0L);
         flag = flag + ("true".equalsIgnoreCase(request.getParameter("USER_LOGGED_IN")) ? 8L : 0L);
         Long noOfDays = request.getParameter("NO_OF_DAYS") != null ? Long.parseLong(request.getParameter("NO_OF_DAYS")) : 7L;
         RestrictUsersHandler.setUnrestrictDetails(domainName, flag, noOfDays);
         JSONObject unrestrictionSettings = RestrictUsersHandler.getUnrestrictDetails(domainName);
         responseObj.put("UNRESTRICT_SCHEDULE_DETAILS", unrestrictionSettings);
         responseObj.put("sSTATUS", "adssp.common.text.success_update");
      } catch (ADSSPException var8) {
         logger.log(Level.SEVERE, "::Exception message::" + var8.getMessage());
         responseObj.put("eSTATUS", var8.getMessage());
      } catch (Exception var9) {
         responseObj.put("eStatus", "adssp.common.text.update_failed");
         logger.log(Level.SEVERE, "::Exception message::" + var9.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getUnrestrictScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         String defaultDomainName = DomainHandler.getDefaultDomain(loginId);
         domainName = domainName != null ? domainName : defaultDomainName;
         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         JSONObject unrestrictionSettings = RestrictUsersHandler.getUnrestrictDetails(domainName);
         responseObj.put("UNRESTRICT_SCHEDULE_DETAILS", unrestrictionSettings);
         responseObj.put("CONFIGURED_DOMAINS", DomainHandler.getDomainListObject());
         responseObj.put("SELECTED_DOMAIN", domainName);
      } catch (ADSSPException var9) {
         logger.log(Level.SEVERE, "::Exception in the getUnrestrictScheduler::" + var9.getMessage());
         responseObj.put("eSTATUS", var9.getMessage());
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "::Exception message::" + var10.getMessage(), (Throwable)var10);
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   private static void setAvailableList(HttpServletRequest request, JSONArray paramJSONArray) {
      try {
         for (int i = 0; i < paramJSONArray.length(); i++) {
            JSONObject props = (JSONObject)paramJSONArray.get(i);
            JSONObject inputParams = props.has("inputParams") ? (JSONObject)props.get("inputParams") : new JSONObject();
            String desciption = props.optString("DESCRIPTION", null);
            props.put("DESCRIPTION", !desciption.equals("") ? desciption : "-");
            String domNames = "";
            JSONArray schDs = (JSONArray)props.get("SCHEDULED_DOMAINS");
            int j = schDs.length();
            if (j > 0) {
               domNames = "";

               for (int k = 0; k < j; k++) {
                  domNames = domNames + (!domNames.equals("") ? ", " + (String)schDs.get(k) : (String)schDs.get(k));
               }
            }

            JSONArray reportIds = (JSONArray)props.get("SCHEDULED_REPORT_IDS");
            JSONObject reportNames = com.manageengine.adssp.server.scheduler.SchedulerUtil.getReportNames(reportIds);
            props.put("SCHEDULED_REPORT_NAME", reportNames);
            Boolean nAdmin = inputParams.getBoolean("NOTIFY_ADMIN");
            String adMail = nAdmin ? props.optString("EMAIL_ID") : "-";
            JSONObject map = new JSONObject();
            map.put("TIME_OF_DAY", props.optLong("TIME_OF_DAY"));
            map.put("SCHEDULE_TYPE", props.optString("SCHEDULE_TYPE"));
            map.put("DAY_OF_WEEK", props.optInt("DAY_OF_WEEK"));
            map.put("DATE_OF_MONTH", props.optInt("DATE_OF_MONTH"));
            if (inputParams.get("MINS_OF_HOUR") != null) {
               map.put("MINS_OF_HOUR", Long.parseLong((String)inputParams.get("MINS_OF_HOUR")));
               map.put("TIME_OF_DAY", Long.parseLong((String)inputParams.get("TIME_OF_DAY")));
            }

            props.put("DOMAIN_NAMES", domNames);
            props.put("SCHEDULER_FREQUENCY", com.manageengine.adssp.server.scheduler.SchedulerUtil.getScheduledTimeFormat(request, map));
            props.put("EMAIL_ADDRESS", adMail);
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "::Exception message::" + var14.getMessage(), (Throwable)var14);
      }
   }

   private static int getSelectedObjCount(HttpServletRequest request, JSONObject responseObj) {
      int selectedObjCount = 0;

      try {
         int totalCount = request.getSession().getAttribute("TOTAL_COUNT") != null
            ? (Integer)request.getSession().getAttribute("TOTAL_COUNT")
            : responseObj.getInt("RESULT_USERS_COUNT");
         if (responseObj.optBoolean("SELECT_ALL", false)) {
            selectedObjCount = totalCount
               - (request.getSession().getAttribute("REJECTED_USERS") != null ? ((ArrayList)request.getSession().getAttribute("REJECTED_USERS")).size() : 0);
         } else {
            selectedObjCount = request.getSession().getAttribute("SELECTED_USERS") != null
               ? ((ArrayList)request.getSession().getAttribute("SELECTED_USERS")).size()
               : 0;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "::Exception in the getSelectedObjCount::" + var4.getMessage());
      }

      return selectedObjCount;
   }

   private static int getCurrentViewSelectedObjCount(HttpServletRequest request, JSONObject responseObj, JSONObject requestObj) {
      int selectedObjCount = 0;

      try {
         if (!requestObj.optString("SEARCH_CRITERIA", "").equals("")) {
            JSONArray searchViewObjList = requestObj.has("SEARCH_VIEW_OBJECTS") ? requestObj.getJSONArray("SEARCH_VIEW_OBJECTS") : new JSONArray();
            if (searchViewObjList.length() > 0) {
               if (!responseObj.optBoolean("SELECT_ALL", false)) {
                  ArrayList<String> selectedUsers = request.getSession().getAttribute("SELECTED_USERS") != null
                     ? (ArrayList)request.getSession().getAttribute("SELECTED_USERS")
                     : new ArrayList<>();

                  for (int i = 0; i < searchViewObjList.length(); i++) {
                     if (selectedUsers.contains(searchViewObjList.get(i))) {
                        selectedObjCount++;
                     }
                  }
               } else {
                  ArrayList<String> rejectedUsers = request.getSession().getAttribute("REJECTED_USERS") != null
                     ? (ArrayList)request.getSession().getAttribute("REJECTED_USERS")
                     : new ArrayList<>();

                  for (int ix = 0; ix < searchViewObjList.length(); ix++) {
                     if (!rejectedUsers.contains(searchViewObjList.get(ix))) {
                        selectedObjCount++;
                     }
                  }
               }
            }
         } else {
            selectedObjCount = (Integer)responseObj.get("SELECTED_USERS_COUNT");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "::Exception message::" + var7.getMessage(), (Throwable)var7);
      }

      return selectedObjCount;
   }

   public static boolean checkIsTechnicianInReportResult(HttpServletRequest request, JSONObject requestObj, Long generationId) {
      Connection connection = null;
      DataSet dataSet = null;

      boolean var18;
      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Hashtable userHash = ADMPUserHandler.getUser(loginId);
         String technicianName = (String)userHash.get("NAME");
         String technicianDomainName = (String)userHash.get("DOMAIN_NAME");
         Integer reportId = Integer.parseInt(requestObj.optString("REPORT_ID", null));
         String objectGuid = UserUtil.getUserObjectGUIDFromName(technicianName, technicianDomainName);
         Criteria searchCrit = null;
         if (!"".equals(requestObj.optString("SEARCH_CRITERIA"))) {
            ArrayList attributelist = ReportAttributeHandler.getInstance().getViewColumn(reportId);
            AbstractListener listener = (AbstractListener)request.getSession().getAttribute("RESTRICT_REPORT_LISTENER");
            searchCrit = listener.getColumnSearchCriteria(request, requestObj, attributelist, new ArrayList());
         }

         SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSMUserReportResult"));
         Column countColumn = Column.getColumn(null, "*");
         sq.addSelectColumn(countColumn.count());
         Join join = new Join(
            Table.getTable("ADSMUserReportResult"), Table.getTable("ADSMUserGeneralDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2
         );
         sq.addJoin(join);
         Criteria crit = new Criteria(Column.getColumn("ADSMUserReportResult", "REPORT_GENERATION_ID"), generationId, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("ADSMUserReportResult", "OBJECT_GUID"), objectGuid, 0, false));
         if (searchCrit != null) {
            crit = crit.and(searchCrit);
         }

         sq.setCriteria(crit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);
         if (!dataSet.next()) {
            return false;
         }

         var18 = (Integer)dataSet.getValue(1) > 0;
      } catch (Exception var34) {
         logger.log(Level.SEVERE, "::Exception message::" + var34.getMessage(), (Throwable)var34);
         return false;
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (SQLException var33) {
               logger.log(Level.SEVERE, "::Exception message::" + var33.getMessage(), (Throwable)var33);
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (SQLException var32) {
               logger.log(Level.SEVERE, "::Exception message::" + var32.getMessage(), (Throwable)var32);
            }
         }
      }

      return var18;
   }

   public void mailReport(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusObj = new JSONObject();

      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         String domainName = request.getParameter("DOMAIN_NAME");
         List reportList = ReportUtil.getReportList(new Long[]{10002L});
         if (!ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.LICENSE_USER_MANAGEMENT_ACTION)
            || !PrivilegeAuthorizer.isReportOperationAllowed(reportId, request, reportList)
            || !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         if (!ADSSPRoleHandler.isAdminUser(AuthUtil.getUserCredential().getLoginId()) && FileUtil.isUNCFilePath(request.getParameter("STORAGE_PATH"))) {
            throw new ADSSPException("adssp.reports.schedule_reports.storage_path.unc_storage_path");
         }

         request.getSession().setAttribute("REPORT_LISTENER", request.getSession().getAttribute("RESTRICT_REPORT_LISTENER"));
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
         List reportList = ReportUtil.getReportList(new Long[]{10002L});
         if (!ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.LICENSE_USER_MANAGEMENT_ACTION)
            || !PrivilegeAuthorizer.isReportOperationAllowed(reportId, request, reportList)) {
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
