package com.manageengine.adssp.server.reports.license;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.reports.LicensedUsersHandler;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.enrollment.EnrolledUsersReportUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.net.URLDecoder;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LicenseReportHandler {
   private static Logger logger = Logger.getLogger(LicenseReportHandler.class.getName());
   public static String[] attrList = new String[]{
      "SAM_ACCOUNT_NAME", "DISPLAY_NAME", "OU_NAME", "EMFA_LICENSE_STATUS", "REGISTRATION_STATUS", "DISCLAIMER_STATUS"
   };
   public static String[] attrListForADSSPDomain = new String[]{"NAME"};
   public static final int[] LICENSED_USERS_COLUMNS_ID = new int[]{1101, 1102, 1103, 1104, 1105, 1106};
   public static final String[] LICENSED_USERS_COLUMNS = new String[]{
      "SAM_ACCOUNT_NAME", "DISPLAY_NAME", "OU_NAME", "EMFA_LICENSE_STATUS", "REGISTRATION_STATUS", "DISCLAIMER_STATUS"
   };
   public static final String[] LICENSED_USERS_COLUMNS_DISPLAY = new String[]{
      "adssp.reports.common.text.sam_name",
      "adssp.reports.common.text.display_name_txt",
      "adssp.common.text.ou_name",
      "adssp.reports.lincensedUsers.table_emfa_license_status",
      "adssp.reports.audit.licensedusers.table_enroll_status",
      "adssp.reports.lincensedUsers.table_Disclaimer_status"
   };
   public static final String[] LICENSED_USERS_SEARCH_COLUMNS = new String[]{LICENSED_USERS_COLUMNS[0], LICENSED_USERS_COLUMNS[1], LICENSED_USERS_COLUMNS[2]};
   public static final String[] LICENSED_USERS_FILTER_COLUMNS = new String[]{LICENSED_USERS_COLUMNS[0], LICENSED_USERS_COLUMNS[2]};
   public static final int[] LICENSED_USERS_FILTER_COLUMNS_TYPES = new int[]{1, 1, 1, 1, 1, 1};
   public static final boolean[] LICENSED_USERS_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true};
   public static final boolean[] LICENSED_USERS_SORT_COLUMNS = new boolean[]{true, true, true, true, true, true};
   public static final int[] SSP_LICENSED_USERS_COLUMNS_ID = new int[]{1201, 1202};
   public static final String[] SSP_LICENSED_USERS_COLUMNS = new String[]{"NAME", "REGISTRATION_STATUS"};
   public static final String[] SSP_LICENSED_USERS_COLUMNS_DISPLAY = new String[]{
      "adssp.configuration.tech_name", "adssp.reports.audit.licensedusers.table_enroll_status"
   };
   public static final String[] SSP_LICENSED_USERS_SEARCH_COLUMNS = new String[]{SSP_LICENSED_USERS_COLUMNS[0]};
   public static final String[] SSP_LICENSED_USERS_FILTER_COLUMNS = new String[]{SSP_LICENSED_USERS_COLUMNS[0]};
   public static final int[] SSP_LICENSED_USERS_FILTER_COLUMNS_TYPES = new int[]{1, 1};
   public static final boolean[] SSP_LICENSED_USERS_VISIBLE_COLUMNS = new boolean[]{true, true};
   public static final boolean[] SSP_LICENSED_USERS_SORT_COLUMNS = new boolean[]{true, false};
   public static final int[] LICENSED_LOCAL_USERS_COLUMNS_ID = new int[]{1201, 1202, 1104};
   public static final String[] LICENSED_LOCAL_USERS_COLUMNS = new String[]{"NAME", "REGISTRATION_STATUS", "EMFA_LICENSE_STATUS"};
   public static final String[] LICENSED_LOCAL_USERS_COLUMNS_DISPLAY = new String[]{
      "adssp.configuration.tech_name", "adssp.reports.audit.licensedusers.table_enroll_status", "adssp.reports.lincensedUsers.table_emfa_license_status"
   };
   public static final String[] LICENSED_LOCAL_USERS_SEARCH_COLUMNS = new String[]{LICENSED_LOCAL_USERS_COLUMNS[0]};
   public static final String[] LICENSED_LOCAL_USERS_FILTER_COLUMNS = new String[]{LICENSED_LOCAL_USERS_COLUMNS[0]};
   public static final int[] LICENSED_LOCAL_USERS_FILTER_COLUMNS_TYPES = new int[]{1, 1, 1};
   public static final boolean[] LICENSED_LOCAL_USERS_VISIBLE_COLUMNS = new boolean[]{true, true, true};
   public static final boolean[] LICENSED_LOCAL_USERS_SORT_COLUMNS = new boolean[]{true, false, false};
   public static final String LICENSED_USER_TYPE = "[{CLIENT_VALUE:\"adssp.common.text.all\",SERVER_VALUE:\"all\"},{CLIENT_VALUE:\"adssp.common.text.enrolled_users\",SERVER_VALUE:\"Enrolled\"},{CLIENT_VALUE:\"adssp.reports.audit.licensedusers.text_not_enrolled_users\",SERVER_VALUE:\"Not-Enrolled\"},{CLIENT_VALUE:\"adssp.admin.general.technicianconfiguration\",SERVER_VALUE:\"Technician\"},{CLIENT_VALUE:\"adssp.reports.audit.licensedusers.text_domain_user_license_consumed\",SERVER_VALUE:\"SSPR-License-Consumed\"},{CLIENT_VALUE:\"adssp.reports.audit.licensedusers.text_emfa_license_consumed\",SERVER_VALUE:\"EMFA-License-Consumed\"}]";
   public static final String SSP_LICENSED_USER_TYPE = "[{CLIENT_VALUE:\"adssp.common.text.all\",SERVER_VALUE:\"all\"},{CLIENT_VALUE:\"adssp.common.text.enrolled_users\",SERVER_VALUE:\"Enrolled\"},{CLIENT_VALUE:\"adssp.reports.audit.licensedusers.text_not_enrolled_users\",SERVER_VALUE:\"Not-Enrolled\"}]";
   public static final String LICENSE_TYPE = "[{SERVER_VALUE: \"ALL_LICENSE\" , CLIENT_VALUE : \"adssp.reports.license.product_license_type\"}, {SERVER_VALUE: \"SSPR\" , CLIENT_VALUE : \"adssp.reports.license.sspr_license_type\"}, {SERVER_VALUE: \"ENDPOINT_MFA\" , CLIENT_VALUE : \"adssp.reports.license.emfa_license_type\"}]";
   public static final String LOCAL_USER_LICENSE_TYPE = "[{SERVER_VALUE: \"ALL_LICENSE\" , CLIENT_VALUE : \"adssp.reports.license.product_license_type\"}]";
   public static final String OLD_LICENSE_TYPE = "[{SERVER_VALUE: \"ALL_LICENSE\" , CLIENT_VALUE : \"adssp.reports.license.product_license_type\"}, {SERVER_VALUE: \"ENDPOINT_MFA\" , CLIENT_VALUE : \"adssp.reports.license.emfa_license_type\"}]";
   public static final String EMFA_LICENSE_CONSUMED = "EMFA-License-Consumed";
   public static final String SSPR_LICENSE_CONSUMED = "SSPR-License-Consumed";
   public static final String ENROLLED = "Enrolled";
   public static final String NOT_ENROLLED = "Not-Enrolled";

   public static JSONObject getLicensedUsersData(HttpServletRequest request, JSONObject requestObj, boolean export) {
      HttpSession session = request.getSession();
      JSONObject resultData = new JSONObject();

      try {
         String generateAction = requestObj.optString("ACTION");
         String isInitialize = requestObj.optString("IS_INITIALIZE", "false");
         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnUserId = cred.getUserId();
         String loggedOnUserName = cred.getLoginName();
         String loggedOnDomainName = cred.getDomainName();
         requestObj.put("loggedOnDomainName", loggedOnDomainName);
         requestObj.put("loggedOnUserName", loggedOnUserName);
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(request.getParameter("DOMAIN_NAME"));
         boolean isADSSPUser = ADSSPRoleHandler.isADSSPUser(loggedOnUserId);
         if (isADSSPUser) {
            requestObj.put("addSSPDomain", true);
            loggedOnUserName = "";
         }

         if (ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)session.getAttribute("ROLES"))) {
            requestObj.put("addLocalUserDomain", true);
         }

         ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
         if (isInitialize.equalsIgnoreCase("true")) {
            session.setAttribute("SELECTED_USERS", new ArrayList());
         } else {
            if (generateAction != null && generateAction.equalsIgnoreCase("getLicensedUsersSelectedList")
               || generateAction.equalsIgnoreCase("getUserDisclaimerAcceptedList")) {
               boolean getUserDisclaimerAcceptedList = generateAction.equalsIgnoreCase("getUserDisclaimerAcceptedList");
               new JSONArray();
               JSONArray selectedUsersDataArray;
               if (isLocalUserDomain) {
                  selectedUsersDataArray = getLicensedLocalUsersSelectedList(request, requestObj);
               } else {
                  selectedUsersDataArray = getLicensedUsersSelectedList(request, getUserDisclaimerAcceptedList);
               }

               if (selectedUsersDataArray.length() == 0) {
                  resultData.put("eSTATUS", "adssp.reports.licensedusers.alert_select_user_cannot_reset");
               } else {
                  resultData.put("SELECTED_LICENSED_USERS", selectedUsersDataArray);
                  resultData.put("SELECTED_LICENSED_USERS_COUNT", selectedUsersDataArray.length());
               }

               return resultData;
            }

            if (generateAction != null && generateAction.equalsIgnoreCase("resetDisclaimerStatus")) {
               return resetDisclaimerStatus(request, requestObj);
            }

            if (generateAction != null && generateAction.equalsIgnoreCase("deleteLicensedUsers")) {
               return deleteLicensedUsers(request, requestObj);
            }
         }

         getUsersData(request, requestObj, resultData, export);
         ReportUtil.updateSelectedList(request, resultData);
         resultData.put("SELECTED_USERS_COUNT", ReportUtil.getSelectedObjCount(request, resultData));
         boolean isOldLicense = LicenseManager.getInstance().getLicenseProductVersion(null) < 6.0;
         resultData.put(
            "LICENSE_USER_REMOVAL_TYPE_FILTER",
            new JSONArray(
               isOldLicense
                  ? "[{SERVER_VALUE: \"ALL_LICENSE\" , CLIENT_VALUE : \"adssp.reports.license.product_license_type\"}, {SERVER_VALUE: \"ENDPOINT_MFA\" , CLIENT_VALUE : \"adssp.reports.license.emfa_license_type\"}]"
                  : (
                     isLocalUserDomain
                        ? "[{SERVER_VALUE: \"ALL_LICENSE\" , CLIENT_VALUE : \"adssp.reports.license.product_license_type\"}]"
                        : "[{SERVER_VALUE: \"ALL_LICENSE\" , CLIENT_VALUE : \"adssp.reports.license.product_license_type\"}, {SERVER_VALUE: \"SSPR\" , CLIENT_VALUE : \"adssp.reports.license.sspr_license_type\"}, {SERVER_VALUE: \"ENDPOINT_MFA\" , CLIENT_VALUE : \"adssp.reports.license.emfa_license_type\"}]"
                  )
            )
         );
         if (CommonUtil.isNonADDomain(request.getParameter("DOMAIN_NAME"))) {
            resultData.put(
               "LICENSE_USER_TYPE_FILTER",
               new JSONArray(
                  "[{CLIENT_VALUE:\"adssp.common.text.all\",SERVER_VALUE:\"all\"},{CLIENT_VALUE:\"adssp.common.text.enrolled_users\",SERVER_VALUE:\"Enrolled\"},{CLIENT_VALUE:\"adssp.reports.audit.licensedusers.text_not_enrolled_users\",SERVER_VALUE:\"Not-Enrolled\"}]"
               )
            );
         } else {
            resultData.put(
               "LICENSE_USER_TYPE_FILTER",
               new JSONArray(
                  "[{CLIENT_VALUE:\"adssp.common.text.all\",SERVER_VALUE:\"all\"},{CLIENT_VALUE:\"adssp.common.text.enrolled_users\",SERVER_VALUE:\"Enrolled\"},{CLIENT_VALUE:\"adssp.reports.audit.licensedusers.text_not_enrolled_users\",SERVER_VALUE:\"Not-Enrolled\"},{CLIENT_VALUE:\"adssp.admin.general.technicianconfiguration\",SERVER_VALUE:\"Technician\"},{CLIENT_VALUE:\"adssp.reports.audit.licensedusers.text_domain_user_license_consumed\",SERVER_VALUE:\"SSPR-License-Consumed\"},{CLIENT_VALUE:\"adssp.reports.audit.licensedusers.text_emfa_license_consumed\",SERVER_VALUE:\"EMFA-License-Consumed\"}]"
               )
            );
         }

         if (!"Technician".equalsIgnoreCase(requestObj.optString("LICENSE_USER_TYPE"))
            && !"EMFA-License-Consumed".equalsIgnoreCase(requestObj.optString("LICENSE_USER_TYPE"))
            && !"SSPR-License-Consumed".equalsIgnoreCase(requestObj.optString("LICENSE_USER_TYPE"))) {
            resultData.put("LICENSE_USER_TYPE", requestObj.optString("LICENSE_USER_TYPE", "all"));
         } else if (!CommonUtil.isADSSPDomain(requestObj.optString("DOMAIN_NAME", null))
            && !CommonUtil.isLocalUserDomain(requestObj.optString("DOMAIN_NAME", null))) {
            resultData.put("LICENSE_USER_TYPE", requestObj.optString("LICENSE_USER_TYPE", "all"));
         } else {
            resultData.put("LICENSE_USER_TYPE", "all");
         }

         resultData.put("LOGGED_ON_USER_NAME", loggedOnUserName);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in getLicensedUsersData method : ", (Throwable)var15);
      }

      return resultData;
   }

   public static JSONObject deleteLicensedUsers(HttpServletRequest request, JSONObject requestObj) {
      JSONObject resultData = new JSONObject();

      try {
         HttpSession session = request.getSession();
         ArrayList selectedUsers = (ArrayList)session.getAttribute("SELECTED_USERS");
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         if (domainName.equalsIgnoreCase(requestObj.optString("loggedOnDomainName")) && selectedUsers.contains(requestObj.optString("loggedOnUserName"))) {
            selectedUsers.remove(requestObj.optString("loggedOnUserName"));
         }

         try {
            session.setAttribute("SELECTED_USERS", new ArrayList());
            session.setAttribute("REJECTED_USERS", new ArrayList());

            for (int from = 0; from < selectedUsers.size(); from += 200) {
               int length = Math.min(from + 200, selectedUsers.size());
               String[] usersToDelete = selectedUsers.subList(from, length).toArray(new String[0]);
               if (usersToDelete == null || usersToDelete.length == 0 || !ReportHandler.isAllowedToDelete(domainName, usersToDelete, request)) {
                  logger.log(Level.INFO, "No users to Delete");
                  if (usersToDelete != null && usersToDelete.length != 0) {
                     resultData.put("eSTATUS", "adssp.common.error.access_denied");
                  } else {
                     resultData.put("eSTATUS", "adssp.common.text.no_users_found");
                  }

                  return resultData;
               }

               String licenseType = !isLocalUserDomain ? requestObj.optString("SELECTED_LICENSE_REMOVAL_TYPE") : "all";
               if (licenseType != null && LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.name().equalsIgnoreCase(licenseType)) {
                  deleteLicensedUsersForComponent(domainName, usersToDelete, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
                  Long[] modeIds = LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0
                     ? new Long[]{MFAUtil.TRUST_MODE_SYSTEM_MFA, MFAUtil.TRUST_MODE_OWA_LOGIN, MFAUtil.TRUST_MODE_SSO_APPS_MFA}
                     : new Long[]{MFAUtil.TRUST_MODE_SYSTEM_MFA, MFAUtil.TRUST_MODE_OWA_LOGIN};
                  MFAUtil.clearMFATrustDetails(domainName, usersToDelete, true, modeIds);
                  OfflineMFAHandler.disEnrollDevices(usersToDelete, domainName);
                  logger.log(
                     Level.INFO,
                     "Successfully removed the licenses for the selected users :: License Type -"
                        + licenseType
                        + " domainName -"
                        + domainName
                        + " :: Users Count -"
                        + usersToDelete.length
                  );
               } else if (licenseType != null && LicenseComponentUtil.LICENSE_COMPONENT.SSPR.name().equalsIgnoreCase(licenseType)) {
                  deleteLicensedUsersForComponent(domainName, usersToDelete, LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId());
                  logger.log(
                     Level.INFO,
                     "Successfully removed the licenses for the selected users :: License Type -"
                        + licenseType
                        + " domainName -"
                        + domainName
                        + " :: Users Count -"
                        + usersToDelete.length
                  );
               } else {
                  MFAUtil.clearMFABackUpCodeDetails(domainName, usersToDelete);
                  deleteLicensedUsers(domainName, usersToDelete);
                  MFAUtil.clearMFATrustDetails(domainName, usersToDelete, true);
                  logger.log(
                     Level.INFO,
                     "Successfully removed the licenses for the selected users :: License Type -"
                        + licenseType
                        + " :: domainName -"
                        + domainName
                        + " :: Users Count -"
                        + usersToDelete.length
                  );
               }

               logger.log(Level.INFO, "License removal success for " + length + " users");
            }

            resultData.put("sSTATUS", "adssp.common.text.success_deleted");
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            JSONObject jsonLog = new JSONObject();
            jsonLog.put("DOMAIN_NAME", domainName);
            jsonLog.put("USERS_LIST", selectedUsers.toString());
            jsonLog.put("ACTION_NAME", rb.getString("adssp.reports.license_rep.delete_licensed_user"));
            jsonLog.put("TIME", System.currentTimeMillis());
            jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime(requestObj, null));
            jsonLog.put("STATUS", rb.getString("adssp.reports.license_rep.license.status_deleted"));
            LogForwarderAPI.getInstance().sendMessage(jsonLog);
         } catch (Exception var12) {
            logger.log(Level.SEVERE, "Exception while deleting users' license in batch", (Throwable)var12);
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception - deleteLicensedUsers method ", (Throwable)var13);
      }

      return resultData;
   }

   public static JSONObject resetDisclaimerStatus(HttpServletRequest request, JSONObject requestObj) {
      JSONObject resultData = new JSONObject();

      try {
         ArrayList list = new ArrayList();
         HttpSession session = request.getSession();
         ArrayList selectedUsers = (ArrayList)session.getAttribute("SELECTED_USERS");
         String[] usersToReset = selectedUsers.toArray(new String[list.size()]);
         session.setAttribute("SELECTED_USERS", new ArrayList());
         session.setAttribute("REJECTED_USERS", new ArrayList());
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         if (usersToReset.length != 0) {
            UserUtil.resetUserDisclaimerStatus(usersToReset, domainName);
         } else {
            logger.log(Level.INFO, "No users to Delete");
         }

         resultData.put("sSTATUS", "adssp.reports.licensedusers.success.statmsg");
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         JSONObject jsonLog = new JSONObject();
         jsonLog.put("DOMAIN_NAME", domainName);
         jsonLog.put("USERS_LIST", selectedUsers.toString());
         jsonLog.put("ACTION_NAME", rb.getString("adssp.reports.license_rep.delete_licensed_user"));
         jsonLog.put("TIME", System.currentTimeMillis());
         jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime(requestObj, null));
         jsonLog.put("STATUS", rb.getString("adssp.reports.license_rep.license.status_deleted"));
         LogForwarderAPI.getInstance().sendMessage(jsonLog);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in resetDisclaimerStatus method ", (Throwable)var10);
      }

      return resultData;
   }

   public static JSONArray getLicensedUsersSelectedList(HttpServletRequest request, boolean getUserDisclaimerAcceptedList) {
      JSONArray selectedUsersDataArray = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Credential cred = AuthUtil.getUserCredential();
         String loggedOnUserName = cred.getLoginName();
         String loggedOnDomainName = cred.getDomainName();
         ArrayList selectedLicensedUsersList = (ArrayList)request.getSession().getAttribute("SELECTED_USERS");
         if (request.getParameter("DOMAINS").equalsIgnoreCase(loggedOnDomainName) && selectedLicensedUsersList.contains(loggedOnUserName)) {
            selectedLicensedUsersList.remove(loggedOnUserName);
         }

         String[] strArray = selectedLicensedUsersList.toArray(new String[selectedLicensedUsersList.size()]);
         String defDN = request.getParameter("DOMAINS");
         String users_Table = DomainUtil.getDomainUserTableName(DomainHandler.getDomainName(defDN));
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(users_Table));
         Criteria crit = new Criteria(Column.getColumn(users_Table, "SAM_ACCOUNT_NAME"), strArray, 8);
         if (getUserDisclaimerAcceptedList) {
            Join aaaTablejoin = new Join(Table.getTable(users_Table), Table.getTable("AaaLogin"), new String[]{"SAM_ACCOUNT_NAME"}, new String[]{"NAME"}, 2);
            sq.addJoin(aaaTablejoin);
            Join disclaimerjoin = new Join(
               Table.getTable("AaaLogin"), Table.getTable("ADMPUsersPersonal"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2
            );
            sq.addJoin(disclaimerjoin);
            crit = crit.and(new Criteria(Column.getColumn("ADMPUsersPersonal", "IS_DISCLAIMER_ACCEPTED"), true, 0));
            crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), DomainHandler.getDomainName(defDN), 0));
         }

         sq.setCriteria(crit);
         sq.addSelectColumn(Column.getColumn(users_Table, "SAM_ACCOUNT_NAME"));
         sq.addSelectColumn(Column.getColumn(users_Table, "DISPLAY_NAME"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            String displayName = dataSet.getString("DISPLAY_NAME");
            if (displayName == null || "".equals(displayName)) {
               displayName = "-";
            }

            JSONObject userDataObj = new JSONObject();
            userDataObj.put("SAM_ACCOUNT_NAME", dataSet.getString("SAM_ACCOUNT_NAME"));
            userDataObj.put("DISPLAY_NAME", displayName);
            selectedUsersDataArray.put(userDataObj);
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception in getLicensedUsersSelectedList method ", (Throwable)var20);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return selectedUsersDataArray;
   }

   public static JSONArray getLicensedLocalUsersSelectedList(HttpServletRequest request, JSONObject requestObj) {
      JSONArray result = new JSONArray();
      if (ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)request.getSession().getAttribute("ROLES"))) {
         try {
            String domainName = requestObj.optString("DOMAIN_NAME");
            ArrayList selectedLicensedUsersList = (ArrayList)request.getSession().getAttribute("SELECTED_USERS");
            String[] userArray = selectedLicensedUsersList.toArray(new String[selectedLicensedUsersList.size()]);
            Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), userArray, 8);
            crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
            DataObject dataObject = DBUtil.getPersistence().get("AaaLogin", crit);
            Iterator it = dataObject.getRows("AaaLogin");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String name = (String)r.get("NAME");
               JSONObject userDataObj = new JSONObject();
               userDataObj.put("SAM_ACCOUNT_NAME", name);
               userDataObj.put("DISPLAY_NAME", name);
               result.put(userDataObj);
            }
         } catch (Exception var12) {
            logger.log(Level.SEVERE, "Exception in getLicensedLocalUsersSelectedList method ", (Throwable)var12);
         }
      }

      return result;
   }

   public static ArrayList getUsersData(HttpServletRequest request, JSONObject requestObj, JSONObject resultData, Boolean export) {
      ArrayList list = new ArrayList();
      ArrayList disclaimerAcceptedList = new ArrayList();

      try {
         JSONObject requestData = (JSONObject)request.getSession().getAttribute("ENROLLMENT_REPORT_REQUEST_DATA");
         Integer reportId = requestObj.optInt("REPORT_ID");
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Hashtable userHash = ADSSPUserHandler.getUser(loginId);
         String technicianName = (String)userHash.get("NAME");
         String technicianDomainName = (String)userHash.get("DOMAIN_NAME");
         String domainName = requestObj.has("DOMAIN_NAME") ? requestObj.optString("DOMAIN_NAME", null) : null;
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         Boolean isNonADDomain = CommonUtil.isNonADDomain(domainName);
         String reportFilter = requestObj.optString("FILTER_ARRAY", "");
         String licenseUserType = requestData.optString("LICENSE_USER_TYPE", "all");
         if (isNonADDomain && (licenseUserType.equalsIgnoreCase("SSPR-License-Consumed") || licenseUserType.equalsIgnoreCase("EMFA-License-Consumed"))) {
            licenseUserType = "all";
         }

         String startIndexStr = requestObj.optString("FROM_INDEX", null);
         String numOfObjectsStr = requestObj.optString("RANGE", null);
         String ascending = requestObj.optString("IS_ASCENDING", "true");
         String exportType = requestObj.optString("REPORT_TYPE", "");
         int startIndex = 0;
         int numOfObjects = 25;
         if (startIndexStr != null) {
            startIndex = Integer.parseInt(startIndexStr);
         }

         if (numOfObjectsStr != null) {
            numOfObjects = Integer.parseInt(numOfObjectsStr);
         }

         String searchString = StringUtil.htmlUnescape(requestObj.optString("SEARCH_CRITERIA", ""));
         int records = 0;
         if (domainName == null || domainName.equals("")) {
            if (!ADSSPRoleHandler.isADSSPUser(loginId)) {
               domainName = DomainHandler.getDomainName(loginId);
            } else {
               JSONObject confDomains = DomainHandler.getConfiguredDomains();
               Iterator domainsIterator = confDomains.keys();

               while (domainsIterator.hasNext()) {
                  String dn = (String)domainsIterator.next();
                  JSONObject p = (JSONObject)confDomains.get(dn);
                  String defaultDomain = (String)p.get("IS_DEFAULT_DOMAIN");
                  if (defaultDomain.equalsIgnoreCase("true")) {
                     domainName = (String)p.get("DOMAIN_NAME");
                     break;
                  }
               }
            }

            if (domainName == null || domainName.equals("")) {
               domainName = "ADSelfService Plus Authentication";
            }
         }

         JSONObject disclaimerSetting = ADSSPPersUtil.getUserDisclaimerSettings();
         boolean isDisclaimerEnabled = disclaimerSetting.optBoolean("USER_DISCLAIMER_ENABLE_STATUS");
         JSONArray columnList = getServerColumnList(domainName, isDisclaimerEnabled);
         String sortColumn = "SAM_ACCOUNT_NAME";
         new JSONObject();
         JSONObject var45;
         if (requestObj.has("SORT_COLUMN_ATTRIB_ID") && Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null)) != -1) {
            sortColumn = requestObj.optString("SORT_COLUMN_ATTRIB_ID", null);
            var45 = ReportHandler.getSortingProp(columnList, "ATTRIB_ID", sortColumn);
         } else {
            var45 = ReportHandler.getSortingProp(columnList, "ATTRIB_COLUMN_NAME", sortColumn);
         }

         sortColumn = var45.optString("ATTRIB_COLUMN_NAME", null);
         if (!searchString.equalsIgnoreCase("")) {
            searchString = ReportHandler.convertSearchString(searchString, columnList);
         }

         if (isNonADDomain) {
            records = getADSSPUsersCount(domainName, searchString, licenseUserType);
            list = getADSSPUsersList(
               domainName, searchString, attrListForADSSPDomain, Boolean.valueOf(ascending), startIndex, numOfObjects, export, licenseUserType, exportType
            );
            resultData.put("SELECT_FIELD", isLocalUserDomain);
         } else {
            JSONObject domainDetails = new JSONObject();
            ReportUtil.fillDomainDetails(requestObj, domainDetails);
            JSONArray ouArray = domainDetails.optJSONArray("OU_LIST");
            ArrayList ouList = new ArrayList();
            logger.log(Level.INFO, "The domain Name in Action : " + domainName + " : for the OU : " + ouList);
            boolean excludeChildOUs = requestObj.has("DONT_INHERIT_OUS") && requestObj.optBoolean("DONT_INHERIT_OUS");
            if (ouArray != null && ouArray.length() > 0) {
               ouList = excludeChildOUs ? JSONUtil.getArrayListFromJson(ouArray) : OUUtil.getParentOUs(ouArray);
            }

            records = getUsersCount(domainName, reportId, ouList, searchString, licenseUserType, !excludeChildOUs);
            list = getUsers(
               domainName,
               reportId,
               ouList,
               attrList,
               sortColumn,
               Boolean.valueOf(ascending),
               startIndex,
               numOfObjects,
               export,
               exportType,
               searchString,
               licenseUserType,
               disclaimerAcceptedList,
               !excludeChildOUs
            );
            boolean isTechnicianInResult = false;
            if (records == 1) {
               JSONObject p = (JSONObject)list.get(0);
               if (domainName.equalsIgnoreCase(technicianDomainName) && technicianName.equalsIgnoreCase((String)p.get("SAM_ACCOUNT_NAME"))) {
                  isTechnicianInResult = true;
               }
            }

            resultData.put("IS_TECHNICIAN_IN_RESULT", isTechnicianInResult);
            resultData.put("SELECT_FIELD", records > 0 && (records != 1 || !isTechnicianInResult));
         }

         ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
         resultData.put("IS_USER_DISCLAIMER_ENABLED", isDisclaimerEnabled);
         resultData.put("TOTALCOUNT", new Integer(records));
         resultData.put("SEARCH_CRITERIA", requestObj.optString("SEARCH_CRITERIA", ""));
         resultData.put("SORT_COLUMN_ATTRIB_ID", Integer.parseInt(var45.optString("ATTRIB_ID", null)));
         resultData.put("DOMAIN_NAME", domainName);
         resultData.put("COLUMN_LIST", columnList);
         resultData.put("RESULTLIST", list);
         resultData.put("DISCLAIMER_ACCEPTED_USERS", disclaimerAcceptedList);
         resultData.put("FILTER_ARRAY", reportFilter);
         resultData.put("SELECT_ALL_FIELD", false);
      } catch (Exception var37) {
         logger.log(Level.SEVERE, "Exception in getUsersData method ", (Throwable)var37);
      }

      return list;
   }

   public static JSONObject getPreviewDisplayNameList(HttpServletRequest request, JSONObject requestObj, String[] strArray) {
      JSONObject jsonList = new JSONObject();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String defDN = request.getParameter("domains");
         String users_Table = DomainUtil.getDomainUserTableName(DomainHandler.getDomainName(defDN));
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(users_Table));
         sq.addSelectColumn(Column.getColumn(users_Table, "SAM_ACCOUNT_NAME"));
         sq.addSelectColumn(Column.getColumn(users_Table, "DISPLAY_NAME"));
         Criteria crit = new Criteria(Column.getColumn(users_Table, "SAM_ACCOUNT_NAME"), strArray, 8);
         sq.setCriteria(crit);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            String displayName = dataSet.getString("DISPLAY_NAME");
            if (displayName == null || "".equals(displayName)) {
               displayName = "-";
            }

            jsonList.put(dataSet.getString("SAM_ACCOUNT_NAME"), displayName);
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in getPreviewDisplayNameList method", (Throwable)var15);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return jsonList;
   }

   public static ArrayList getADSSPUsersList(
      String domainName,
      String searchString,
      String[] attrList,
      boolean ascending,
      int startIndex,
      int numOfObjects,
      Boolean export,
      String reportFilter,
      String exportType
   ) {
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Boolean isNewLicense = LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0;
         Table baseTable = new Table("AaaLogin");
         Table joinTable = new Table("AaaUser");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2);
         Join enrollJoin = new Join(baseTable, Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         query.addJoin(enrollJoin);
         query.addJoin(join);
         query.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "DOMAINNAME"));
         query.addSelectColumn(Column.getColumn("AaaUser", "FULL_NAME"));
         query.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"));
         query.addSelectColumn(Column.getColumn("ADMPRoles", "ADMP_ROLE_NAME"));
         query.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
         query.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"));
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         if (isLocalUserDomain) {
            query.addSelectColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", isNewLicense ? "SUM" : "COMPONENT_ID"));
         }

         Table accountTable = new Table("AaaAccount");
         Table authTable = new Table("AaaAuthorizedRole");
         Table roleTable = new Table("AaaRole");
         Table admpUserRole = new Table("ADMPUsersRoleMapping");
         Table admpRoles = new Table("ADMPRoles");
         Join join1 = new Join(baseTable, accountTable, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         Join join2 = new Join(accountTable, authTable, new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 2);
         Join join3 = new Join(authTable, roleTable, new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 2);
         Join join4 = new Join(accountTable, admpUserRole, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         Join join5 = new Join(admpUserRole, admpRoles, new String[]{"ADMP_ROLE_ID"}, new String[]{"ADMP_ROLE_ID"}, 2);
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), 1L, 1));
         if (reportFilter.equalsIgnoreCase("Enrolled")) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 5));
         } else if (reportFilter.equalsIgnoreCase("Not-Enrolled")) {
            Criteria nonEnrollCriteria = new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 0);
            nonEnrollCriteria = nonEnrollCriteria.or(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), null, 0));
            criteria = criteria.and(nonEnrollCriteria);
         }

         Criteria emfaLicenseCriteria = getLicenseComponentCriteria(reportFilter, isNewLicense);
         if (emfaLicenseCriteria != null) {
            criteria = criteria.and(emfaLicenseCriteria);
         }

         if (searchString != null && !searchString.equals("")) {
            StringTokenizer st = new StringTokenizer(searchString, "||");

            while (st.hasMoreTokens()) {
               String param = st.nextToken();
               String[] arr = param.split("=");
               arr[1] = URLDecoder.decode(arr[1]);
               criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", arr[0]), "*" + arr[1] + "*", 2, false));
            }
         }

         query.addJoin(join1);
         query.addJoin(join2);
         query.addJoin(join3);
         query.addJoin(join4);
         query.addJoin(join5);
         query.addJoin(getLicenseComponentTableJoin(isNewLicense));
         query.setCriteria(criteria);
         if (!export) {
            query.addSortColumn(new SortColumn("AaaLogin", "NAME", ascending));
            query.setRange(new Range(startIndex, numOfObjects));
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);
         ArrayList keys = new ArrayList();

         while (dataSet.next()) {
            String key = dataSet.getValue("NAME").toString() + dataSet.getValue("DOMAINNAME").toString();
            if (!keys.contains(key)) {
               keys.add(key);
               JSONObject p = new JSONObject();
               p.put("NAME", dataSet.getValue("NAME"));
               p.put("REGISTRATION_STATUS", "--N/A--");
               if (export) {
                  CommonUtil.escapeFormulaInjectionInJson(p, exportType);
               }

               if (dataSet.getValue("REGISTRATION_STATUS") != null && dataSet.getInt("REGISTRATION_STATUS") != 0) {
                  if (dataSet.getInt("IS_PARTIALLY_ENROLLED") == 1) {
                     p.put("REGISTRATION_STATUS", "adssp.reports.enroll.status.partial");
                  } else {
                     p.put("REGISTRATION_STATUS", "adssp.reports.audit.licensedusers.statmsg_enrolled_user");
                  }
               } else {
                  p.put("REGISTRATION_STATUS", "adssp.reports.audit.licensedusers.statmsg_not_enrolled_user");
               }

               if (isLocalUserDomain) {
                  int endpointId = LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId();
                  Boolean isEMFALicensed = false;
                  if (isNewLicense) {
                     isEMFALicensed = dataSet.getValue("SUM") != null && ((Long)dataSet.getValue("SUM") & endpointId) == endpointId;
                  } else {
                     isEMFALicensed = dataSet.getValue("COMPONENT_ID") != null
                        && dataSet.getValue("COMPONENT_ID").equals((long)LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
                  }

                  p.put(
                     "EMFA_LICENSE_STATUS",
                     isEMFALicensed ? "adssp.reports.audit.licensedusers.emfa_license_consumed" : "adssp.reports.audit.licensedusers.emfa_license_not_consumed"
                  );
               }

               list.add(p);
            }
         }
      } catch (Exception var40) {
         logger.log(Level.SEVERE, "Exception in getADSSPUsersList method", (Throwable)var40);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static int getADSSPUsersCount(String domainName, String searchString, String reportFilter) {
      int i = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Boolean isNewLicense = LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0;
         Table baseTable = new Table("AaaLogin");
         Table joinTable = new Table("ADMPUsersRoleMapping");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1);
         query.addJoin(join);
         Join enrollJoin = new Join(baseTable, Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         query.addJoin(enrollJoin);
         query.addJoin(getLicenseComponentTableJoin(isNewLicense));
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), 1L, 1));
         if (reportFilter.equalsIgnoreCase("Enrolled")) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 5));
         } else if (reportFilter.equalsIgnoreCase("Not-Enrolled")) {
            Criteria nonEnrollCriteria = new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 0);
            nonEnrollCriteria = nonEnrollCriteria.or(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), null, 0));
            criteria = criteria.and(nonEnrollCriteria);
         }

         Criteria emfaLicenseCriteria = getLicenseComponentCriteria(reportFilter, isNewLicense);
         if (emfaLicenseCriteria != null) {
            criteria = criteria.and(emfaLicenseCriteria);
         }

         if (searchString != null && !searchString.equals("")) {
            StringTokenizer st = new StringTokenizer(searchString, "||");

            while (st.hasMoreTokens()) {
               String param = st.nextToken();
               String[] arr = param.split("=");
               arr[1] = URLDecoder.decode(arr[1]);
               criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", arr[0]), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false));
            }
         }

         Column countColumn = Column.getColumn(null, "*");
         query.addSelectColumn(countColumn.count());
         query.setCriteria(criteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            i = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception in getADSSPUsersCount mehtod", (Throwable)var20);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return i;
   }

   public static ArrayList getUsers(JSONObject props) {
      ArrayList list = new ArrayList();

      try {
         Integer reportId = Integer.parseInt((String)props.get("REPORT_ID"));
         String domainName = (String)props.get("DOMAIN_NAME");
         JSONArray ouArray = props.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         boolean inheritChildOus = !props.has("DOMAIN_VS_DONT_INHERIT_OUS")
            || !JSONUtil.hasObject(props.getJSONArray("DOMAIN_VS_DONT_INHERIT_OUS"), domainName);
         if (ouArray != null && ouArray.length() > 0) {
            ouList = inheritChildOus ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         list = getUsers(
            domainName,
            reportId,
            ouList,
            attrList,
            "SAM_ACCOUNT_NAME",
            Boolean.TRUE,
            -1,
            -1,
            Boolean.TRUE,
            props.optString("FILE_FORMAT", ""),
            "",
            "",
            new ArrayList(),
            inheritChildOus
         );
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getUsers method", (Throwable)var7);
      }

      return list;
   }

   public static Join getLicenseComponentTableJoin(Boolean isNewLicense) {
      Join licenseComponentJoin;
      if (isNewLicense) {
         SelectQuery licenseSql = new SelectQueryImpl(Table.getTable("SSPLicenseComponentVsUserEntity"));
         Column column = new Column("SSPLicenseComponentVsUserEntity", "COMPONENT_ID", "SUM").summation();
         column.setDataType("BIGINT");
         column.setColumnAlias("SUM");
         licenseSql.addSelectColumn(column);
         licenseSql.addSelectColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", "USER_ID"));
         licenseSql.addGroupByColumn(new Column("SSPLicenseComponentVsUserEntity", "USER_ID"));
         licenseSql.setCriteria(new Criteria(Column.getColumn("SSPLicenseComponentVsUserEntity", "STATUS"), true, 0));
         DerivedTable licenseTable = new DerivedTable("SSPLicenseComponentVsUserEntity", licenseSql);
         licenseComponentJoin = new Join(Table.getTable("AaaLogin"), licenseTable, new String[]{"LOGIN_ID"}, new String[]{"USER_ID"}, 1);
      } else {
         SelectQuery licenseSql = new SelectQueryImpl(Table.getTable("SSPLicenseComponentVsUserEntity"));
         licenseSql.addSelectColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", "USER_ID"));
         licenseSql.addSelectColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"));
         Criteria emfaLicenseCriteria = new Criteria(
            Column.getColumn("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId(), 0
         );
         emfaLicenseCriteria = emfaLicenseCriteria.and(Column.getColumn("SSPLicenseComponentVsUserEntity", "STATUS"), true, 0);
         licenseSql.setCriteria(emfaLicenseCriteria);
         DerivedTable licenseTable = new DerivedTable("SSPLicenseComponentVsUserEntity", licenseSql);
         licenseComponentJoin = new Join(Table.getTable("AaaLogin"), licenseTable, new String[]{"LOGIN_ID"}, new String[]{"USER_ID"}, 1);
      }

      return licenseComponentJoin;
   }

   public static Criteria getLicenseComponentCriteria(String reportFilter, Boolean isNewLicense) {
      Criteria emfaLicenseCriteria = null;
      if (isNewLicense) {
         int[] componentSummationarray;
         if (reportFilter.equalsIgnoreCase("EMFA-License-Consumed")) {
            componentSummationarray = new int[]{
               LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId(),
               LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() + LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId()
            };
         } else if (reportFilter.equalsIgnoreCase("SSPR-License-Consumed")) {
            componentSummationarray = new int[]{
               LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId(),
               LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() + LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId()
            };
         } else {
            componentSummationarray = new int[]{
               LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId(),
               LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId(),
               LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() + LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId()
            };
         }

         emfaLicenseCriteria = new Criteria(new Column("SSPLicenseComponentVsUserEntity", "SUM"), componentSummationarray, 8);
      } else if (reportFilter.equalsIgnoreCase("EMFA-License-Consumed")) {
         emfaLicenseCriteria = new Criteria(
            Column.getColumn("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId(), 0
         );
      }

      return emfaLicenseCriteria;
   }

   public static int getUsersCount(String domainName, Integer reportId, ArrayList ouList, String searchString, String reportFilter, boolean inheritChildOus) throws Exception {
      int count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Boolean isNewLicense = LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0;
         String users_Table = DomainUtil.getDomainUserTableName(domainName);
         Table aaaLogin = Table.getTable("AaaLogin");
         SelectQueryImpl sq = new SelectQueryImpl(aaaLogin);
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         Join aaaTablejoin = new Join(aaaLogin, Table.getTable(users_Table), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
         Join enrollJoin = new Join(aaaLogin, Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         sq.addJoin(aaaTablejoin);
         sq.addJoin(enrollJoin);
         sq.addJoin(getLicenseComponentTableJoin(isNewLicense));
         if (reportFilter.equalsIgnoreCase("Technician")) {
            Join techJoin = new Join(aaaLogin, Table.getTable("ADMPUsersRoleMapping"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
            sq.addJoin(techJoin);
            crit = crit.and(new Criteria(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), 10000L, 1));
            ArrayList objectGUIDList = getGroupRoleMappingUsers(domainName);
            crit = crit.or(new Criteria(Column.getColumn(users_Table, "OBJECT_GUID"), objectGUIDList.toArray(), 8));
         } else if (reportFilter.equalsIgnoreCase("Enrolled")) {
            crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 5));
         } else if (reportFilter.equalsIgnoreCase("Not-Enrolled")) {
            Criteria nonEnrollCriteria = new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 0);
            nonEnrollCriteria = nonEnrollCriteria.or(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), null, 0));
            crit = crit.and(nonEnrollCriteria);
         }

         Criteria emfaLicenseCriteria = getLicenseComponentCriteria(reportFilter, isNewLicense);
         if (emfaLicenseCriteria != null) {
            crit = crit.and(emfaLicenseCriteria);
         }

         if (ouList != null && !ouList.isEmpty()) {
            crit = crit.and(OUUtil.getOUCriteria(users_Table, JSONUtil.convertListToJSONArray(ouList), inheritChildOus));
         }

         if (searchString != null && !searchString.equals("")) {
            crit = crit.and(ReportUtil.getSearchCriteria(users_Table, searchString));
         }

         sq.addSelectColumn(Column.getColumn(users_Table, "SAM_ACCOUNT_NAME").count());
         sq.setCriteria(crit);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         logger.log(Level.INFO, "The SELECT QUERY ::: " + relAPI.getSelectSQL(sq));
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
            logger.log(Level.INFO, "The count is " + count);
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Exception in getUserCount method", (Throwable)var21);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static ArrayList getUsers(
      String domainName,
      Integer reportId,
      ArrayList ouList,
      String[] attrList,
      String sortColumn,
      boolean ascending,
      int startIndex,
      int numOfObjects,
      Boolean export,
      String exportType,
      String searchString,
      String reportFilter,
      ArrayList disclaimerAcceptedList,
      boolean isInheritChildOUs
   ) throws Exception {
      ArrayList list = new ArrayList();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         Boolean isNewLicense = LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0;
         JSONObject disclaimerSetting = ADSSPPersUtil.getUserDisclaimerSettings();
         boolean isDisclaimerEnabled = disclaimerSetting.optBoolean("USER_DISCLAIMER_ENABLE_STATUS", false);
         String users_Table = DomainUtil.getDomainUserTableName(domainName);
         Table aaaLogin = Table.getTable("AaaLogin");
         SelectQueryImpl sq = new SelectQueryImpl(aaaLogin);
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         Join aaaTablejoin = new Join(aaaLogin, Table.getTable(users_Table), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
         Join enrollJoin = new Join(aaaLogin, Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         sq.addJoin(aaaTablejoin);
         sq.addJoin(enrollJoin);
         sq.addJoin(getLicenseComponentTableJoin(isNewLicense));
         if (isDisclaimerEnabled) {
            Join disclaimerjoin = new Join(aaaLogin, Table.getTable("ADMPUsersPersonal"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
            sq.addJoin(disclaimerjoin);
         }

         if (reportFilter.equalsIgnoreCase("Technician")) {
            Join techJoin = new Join(aaaLogin, Table.getTable("ADMPUsersRoleMapping"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
            sq.addJoin(techJoin);
            Criteria var45 = crit.and(new Criteria(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), 10000L, 1));
            ArrayList objectGUIDList = getGroupRoleMappingUsers(domainName);
            crit = var45.or(new Criteria(Column.getColumn(users_Table, "OBJECT_GUID"), objectGUIDList.toArray(), 8));
            logger.log(Level.INFO, "The technician query added " + crit);
         } else if (reportFilter.equalsIgnoreCase("Enrolled")) {
            crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 5));
         } else if (reportFilter.equalsIgnoreCase("Not-Enrolled")) {
            Criteria nonEnrollCriteria = new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 0);
            nonEnrollCriteria = nonEnrollCriteria.or(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), null, 0));
            crit = crit.and(nonEnrollCriteria);
         }

         Criteria emfaLicenseCriteria = getLicenseComponentCriteria(reportFilter, isNewLicense);
         if (emfaLicenseCriteria != null) {
            crit = crit.and(emfaLicenseCriteria);
         }

         if (ouList != null && !ouList.isEmpty()) {
            crit = crit.and(OUUtil.getOUCriteria(users_Table, JSONUtil.convertListToJSONArray(ouList), isInheritChildOUs));
         }

         if (searchString != null && !searchString.equals("")) {
            crit = crit.and(ReportUtil.getSearchCriteria(users_Table, searchString));
         }

         sq.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"));
         sq.addSelectColumn(Column.getColumn(users_Table, "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(users_Table, "DN_STRING"));
         String licenseSelectColumn = isNewLicense ? "SUM" : "COMPONENT_ID";

         for (String str : attrList) {
            if (str.equalsIgnoreCase("DISCLAIMER_STATUS") && isDisclaimerEnabled) {
               sq.addSelectColumn(Column.getColumn("ADMPUsersPersonal", "IS_DISCLAIMER_ACCEPTED"));
            } else if (str.equalsIgnoreCase("EMFA_LICENSE_STATUS")) {
               sq.addSelectColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", licenseSelectColumn));
            } else if (!str.equalsIgnoreCase("REGISTRATION_STATUS") && !str.equalsIgnoreCase("DISCLAIMER_STATUS")) {
               sq.addSelectColumn(Column.getColumn(users_Table, str));
            }
         }

         if (sortColumn.equalsIgnoreCase("REGISTRATION_STATUS")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"), ascending));
         } else if (sortColumn.equalsIgnoreCase("DISCLAIMER_STATUS")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("ADMPUsersPersonal", "IS_DISCLAIMER_ACCEPTED"), ascending));
         } else if (sortColumn.equalsIgnoreCase("EMFA_LICENSE_STATUS")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("SSPLicenseComponentVsUserEntity", licenseSelectColumn), ascending));
         } else {
            sq.addSortColumn(new SortColumn(Column.getColumn(users_Table, sortColumn), ascending));
         }

         if (!export) {
            sq.setRange(new Range(startIndex, numOfObjects));
            logger.log(Level.INFO, "Export :: " + export);
         }

         sq.setCriteria(crit);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         logger.log(Level.INFO, "GetUsers :: The SELECT QUERY ::: " + relAPI.getSelectSQL(sq));
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);
         new ArrayList();
         Long loginId = null;

         try {
            while (dataSet.next()) {
               JSONObject p = new JSONObject();
               p.put("OBJECT_GUID", (String)dataSet.getValue("OBJECT_GUID"));

               for (String strx : attrList) {
                  if (strx.equalsIgnoreCase("DISCLAIMER_STATUS")) {
                     if (isDisclaimerEnabled) {
                        boolean isDisclaimerAccepted = (Boolean)dataSet.getValue("IS_DISCLAIMER_ACCEPTED");
                        if (isDisclaimerAccepted) {
                           p.put("DISCLAIMER_STATUS", "adssp.reports.licensedusers.statmsg_accepted_user");
                           if (!disclaimerAcceptedList.contains((String)dataSet.getValue("SAM_ACCOUNT_NAME"))) {
                              disclaimerAcceptedList.add((String)dataSet.getValue("SAM_ACCOUNT_NAME"));
                           }
                        } else {
                           p.put("DISCLAIMER_STATUS", "adssp.reports.licensedusers.statmsg_not_accepted_user");
                        }
                     }
                  } else if (strx.equalsIgnoreCase("REGISTRATION_STATUS")) {
                     if (dataSet.getValue("REGISTRATION_STATUS") != null && dataSet.getInt("REGISTRATION_STATUS") != 0) {
                        if (dataSet.getInt("IS_PARTIALLY_ENROLLED") == 1) {
                           p.put("REGISTRATION_STATUS", "adssp.reports.enroll.status.partial");
                        } else {
                           p.put("REGISTRATION_STATUS", "adssp.reports.audit.licensedusers.statmsg_enrolled_user");
                        }
                     } else {
                        p.put("REGISTRATION_STATUS", "adssp.reports.audit.licensedusers.statmsg_not_enrolled_user");
                     }
                  } else if (strx.equalsIgnoreCase("EMFA_LICENSE_STATUS")) {
                     int endpointId = LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId();
                     Boolean isEMFALicensed;
                     if (isNewLicense) {
                        isEMFALicensed = dataSet.getValue("SUM") != null && ((Long)dataSet.getValue("SUM") & endpointId) == endpointId;
                     } else {
                        isEMFALicensed = dataSet.getValue("COMPONENT_ID") != null
                           && dataSet.getValue("COMPONENT_ID").equals((long)LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
                     }

                     if (isEMFALicensed) {
                        p.put("EMFA_LICENSE_STATUS", "adssp.reports.audit.licensedusers.emfa_license_consumed");
                     } else {
                        p.put("EMFA_LICENSE_STATUS", "adssp.reports.audit.licensedusers.emfa_license_not_consumed");
                     }
                  } else {
                     String val = (String)dataSet.getValue(strx);
                     if (val == null) {
                        val = "-";
                     }

                     p.put(strx, val);
                  }
               }

               if (export) {
                  CommonUtil.escapeFormulaInjectionInJson(p, exportType);
               }

               list.add(p);
            }
         } catch (Exception var42) {
            logger.log(Level.SEVERE, "Dataset Exception in getUsers method", (Throwable)var42);
         }
      } catch (Exception var43) {
         logger.log(Level.SEVERE, "Exception in getUsers method", (Throwable)var43);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static String isTechnicanUser(String samAccName, String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), samAccName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         crit = crit.and(new Criteria(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), 10000L, 1));
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Join j = new Join(Table.getTable("AaaLogin"), Table.getTable("ADMPUsersRoleMapping"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         sq.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"));
         sq.addJoin(j);
         sq.setCriteria(crit);
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            return "adssp.reports.audit.licensedusers.text_technician_notallow";
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isTechnicianUser method", (Throwable)var6);
      }

      return null;
   }

   public static boolean isEnrolledUser(Long loginId) {
      return isEnrolledUser(loginId, (Criteria)null);
   }

   public static boolean isEnrolledUser(Long loginId, Criteria criteria) {
      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Join join = new Join(Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2);
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         if (criteria != null) {
            crit = crit.and(criteria);
         }

         sq.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         sq.addJoin(join);
         sq.setCriteria(crit);
         DataObject obj = DBUtil.getPersistence().get(sq);
         if (obj.isEmpty()) {
            return false;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isEnrolledUser method ", (Throwable)var6);
      }

      return true;
   }

   public static String isEnrolledUser(String samAccName, String domainName) {
      return isEnrolledUser(samAccName, domainName, null);
   }

   public static String isEnrolledUser(String samAccName, String domainName, String domainDnsName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), samAccName, 0, false);
         if (domainDnsName != null && !domainDnsName.equals("")) {
            String tableName = "ADSMDomainConfiguration";
            Criteria c = new Criteria(Column.getColumn(tableName, "DOMAIN_DNS_NAME"), domainDnsName, 0, false);
            c.and(new Criteria(Column.getColumn(tableName, "DOMAIN_FLAT_NAME"), domainName, 0, false));
            DataObject dataObj = CommonUtil.getPersistence().get(tableName, c);
            if (!dataObj.isEmpty()) {
               Row r = dataObj.getFirstRow(tableName);
               domainName = (String)r.get("DOMAIN_NAME");
            }
         }

         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Join j = new Join(Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2);
         sq.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         sq.addJoin(j);
         sq.setCriteria(crit);
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            Boolean enrollStatus = EnrollmentHandler.isEnrolled(samAccName, domainName);
            if (enrollStatus) {
               return "adssp.reports.audit.licensedusers.statmsg_enrolled_user";
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in isEnrolledUser method", (Throwable)var8);
      }

      return "adssp.reports.audit.licensedusers.statmsg_not_enrolled_user";
   }

   public static Criteria getSearchCriteria(String tableName, String searchString) {
      Criteria searchCrit = null;

      try {
         String[] splittedStr = searchString.split(Pattern.quote("||"));

         for (String param : splittedStr) {
            String[] arr = param.split("=", 2);
            if (searchCrit != null) {
               searchCrit = searchCrit.and(new Criteria(Column.getColumn(tableName, arr[0]), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false));
            } else {
               searchCrit = new Criteria(Column.getColumn(tableName, arr[0]), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getSearchCriteria method", (Throwable)var9);
      }

      return searchCrit;
   }

   public static void deleteLicensedUsers(String domainName, String[] usersToDelete) {
      try {
         SchedulerHandler.changeTechnicianSchedulerProps(domainName, usersToDelete);
         DeleteQuery deleteQuery = new DeleteQueryImpl("AaaLogin");
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         crit = crit.and(Column.getColumn("AaaLogin", "NAME"), usersToDelete, 8, false);
         deleteQuery.setCriteria(crit);
         DBUtil.getPersistence().delete(deleteQuery);
         if (com.manageengine.ads.fw.util.CommonUtil.isProductIntegrated()) {
            TechnicianHandler.syncTechnicianDetails();
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in deleteLicensedUsers method", (Throwable)var4);
      }
   }

   public static void deleteLicensedUsersForComponent(String domainName, String[] usersToDelete, int componentId) {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("SSPLicenseComponentVsUserEntity");
         Join join = new Join("SSPLicenseComponentVsUserEntity", "AaaLogin", new String[]{"USER_ID"}, new String[]{"LOGIN_ID"}, 2);
         updateQuery.addJoin(join);
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), usersToDelete, 8, false));
         criteria = criteria.and(new Criteria(new Column("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), componentId, 0));
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn("STATUS", false);
         DBUtil.getPersistence().update(updateQuery);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in deleteLicensedUsersForComponent method", (Throwable)var6);
      }
   }

   public static int getEnrolledUsersCount() {
      Connection connection = null;
      int usedLicenseCount = 0;
      DataSet dataSet = null;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPUserPropertyMap"));
         sq.setCriteria(EnrolledUsersReportUtil.getCriteriaForEnrolledUsers());
         Column col = Column.getColumn(null, "*").count();
         sq.addSelectColumn(col);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            usedLicenseCount = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getEnrolledUsersCount method", (Throwable)var9);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return usedLicenseCount;
   }

   public static int getAvailableLicenseCount() {
      int usedLicenseCount = LicensedUsersHandler.getUsedSSPRLicenseCount();
      int totalLicenseCount = Integer.parseInt(com.adventnet.sym.adsm.common.server.util.CommonUtil.getLicenseProperty("DomainUsers", "NumberOfUsers"));
      return totalLicenseCount - usedLicenseCount;
   }

   public static JSONArray getServerColumnList(String domainName, boolean isDisclaimerEnabled) throws JSONException {
      JSONArray columnList = new JSONArray();
      if (CommonUtil.isADSSPDomain(domainName)) {
         for (int i = 0; i < SSP_LICENSED_USERS_COLUMNS.length; i++) {
            JSONObject columnObj = new JSONObject();
            columnObj.put("ATTRIB_ID", SSP_LICENSED_USERS_COLUMNS_ID[i]);
            columnObj.put("ATTRIB_DISP_NAME", SSP_LICENSED_USERS_COLUMNS_DISPLAY[i]);
            columnObj.put("ATTRIB_COLUMN_NAME", SSP_LICENSED_USERS_COLUMNS[i]);
            columnObj.put("COLUMN_TYPE", SSP_LICENSED_USERS_FILTER_COLUMNS_TYPES[i]);
            columnObj.put("SHOW_SEARCH", Arrays.asList(SSP_LICENSED_USERS_SEARCH_COLUMNS).contains(SSP_LICENSED_USERS_COLUMNS[i]));
            columnObj.put("IS_FILTER_COLUMN", Arrays.asList(SSP_LICENSED_USERS_FILTER_COLUMNS).contains(SSP_LICENSED_USERS_COLUMNS[i]));
            columnObj.put("IS_SORTABLE", SSP_LICENSED_USERS_SORT_COLUMNS[i]);
            columnObj.put("IS_VISIBLE", SSP_LICENSED_USERS_VISIBLE_COLUMNS[i]);
            columnList.put(columnObj);
         }
      } else if (CommonUtil.isLocalUserDomain(domainName)) {
         for (int i = 0; i < LICENSED_LOCAL_USERS_COLUMNS.length; i++) {
            JSONObject columnObj = new JSONObject();
            columnObj.put("ATTRIB_ID", LICENSED_LOCAL_USERS_COLUMNS_ID[i]);
            columnObj.put("ATTRIB_DISP_NAME", LICENSED_LOCAL_USERS_COLUMNS_DISPLAY[i]);
            columnObj.put("ATTRIB_COLUMN_NAME", LICENSED_LOCAL_USERS_COLUMNS[i]);
            columnObj.put("COLUMN_TYPE", LICENSED_LOCAL_USERS_FILTER_COLUMNS_TYPES[i]);
            columnObj.put("SHOW_SEARCH", Arrays.asList(LICENSED_LOCAL_USERS_SEARCH_COLUMNS).contains(LICENSED_LOCAL_USERS_COLUMNS[i]));
            columnObj.put("IS_FILTER_COLUMN", Arrays.asList(LICENSED_LOCAL_USERS_FILTER_COLUMNS).contains(LICENSED_LOCAL_USERS_COLUMNS[i]));
            columnObj.put("IS_SORTABLE", LICENSED_LOCAL_USERS_SORT_COLUMNS[i]);
            columnObj.put("IS_VISIBLE", LICENSED_LOCAL_USERS_VISIBLE_COLUMNS[i]);
            columnList.put(columnObj);
         }
      } else {
         for (int i = 0; i < LICENSED_USERS_COLUMNS.length; i++) {
            if (isDisclaimerEnabled || !LICENSED_USERS_COLUMNS[i].equalsIgnoreCase("DISCLAIMER_STATUS")) {
               JSONObject columnObj = new JSONObject();
               columnObj.put("ATTRIB_ID", LICENSED_USERS_COLUMNS_ID[i]);
               columnObj.put("ATTRIB_DISP_NAME", LICENSED_USERS_COLUMNS_DISPLAY[i]);
               columnObj.put("ATTRIB_COLUMN_NAME", LICENSED_USERS_COLUMNS[i]);
               columnObj.put("COLUMN_TYPE", LICENSED_USERS_FILTER_COLUMNS_TYPES[i]);
               columnObj.put("SHOW_SEARCH", Arrays.asList(LICENSED_USERS_SEARCH_COLUMNS).contains(LICENSED_USERS_COLUMNS[i]));
               columnObj.put("IS_FILTER_COLUMN", Arrays.asList(LICENSED_USERS_FILTER_COLUMNS).contains(LICENSED_USERS_COLUMNS[i]));
               columnObj.put("IS_SORTABLE", LICENSED_USERS_SORT_COLUMNS[i]);
               columnObj.put("IS_VISIBLE", LICENSED_USERS_VISIBLE_COLUMNS[i]);
               columnList.put(columnObj);
            }
         }
      }

      return columnList;
   }

   public static ArrayList getGroupRoleMappingUsers(String domainName) {
      ArrayList objectGUIDList = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         ArrayList groupsList = new ArrayList();
         String technicianGroupMapTN = "ADMPDomainGroupRoleMapping";
         Criteria cr = new Criteria(new Column(technicianGroupMapTN, "DOMAIN_NAME"), domainName, 0);
         DataObject dObj = CommonUtil.getPersistenceLite().get(technicianGroupMapTN, cr);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows(technicianGroupMapTN);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               groupsList.add(r.get("OBJECT_GUID"));
            }
         }

         SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSMGroupMembers"));
         Criteria groupMemCri = new Criteria(new Column("ADSMGroupMembers", "OBJECT_GUID"), groupsList.toArray(), 8);
         sq.setCriteria(groupMemCri);
         sq.addSelectColumn(Column.getColumn("ADSMGroupMembers", "GROUP_MEMBER_OBJECTGUID"));
         sq.addSelectColumn(Column.getColumn("ADSMGroupMembers", "MEMBER_ID"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            String objectGUID = dataSet.getString("GROUP_MEMBER_OBJECTGUID");
            if (objectGUID != null && !objectGUIDList.contains(objectGUID)) {
               objectGUIDList.add(objectGUID);
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in getGroupRoleMappingUsers method", (Throwable)var15);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return objectGUIDList;
   }
}
