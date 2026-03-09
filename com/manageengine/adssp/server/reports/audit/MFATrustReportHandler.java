package com.manageengine.adssp.server.reports.audit;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.AuditMgmtUtil;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import ua_parser.Parser;
import ua_parser.UserAgent;

public class MFATrustReportHandler {
   private static Logger logger = Logger.getLogger(MFATrustReportHandler.class.getName());

   public static JSONObject deleteMFATrustData(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject reportData = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);

      try {
         int reportId = requestObject.optInt("REPORT_ID");
         String domainName = requestObject.optString("DOMAIN_NAME");

         try {
            ArrayList selectedUsersList = (ArrayList)request.getSession().getAttribute("SELECTED_USERS");
            if (!AuditMgmtUtil.MFA_TRUST_REPORT_IDS.contains(requestObject.optString("REPORT_ID"))) {
               throw new Exception("adssp.reports.schedule_reports.no_privilege_status");
            }

            deleteMFATrust(selectedUsersList.toArray(new String[selectedUsersList.size()]), domainName, requestObject.optInt("REPORT_ID"));
            reportData.put("sSTATUS", "adssp.reports.mfa_reports.trust_user.success.status_message");
         } catch (Exception var7) {
            reportData.put("eSTATUS", var7.getMessage());
         }

         String reportCategory = ReportHandler.getReportCategory(reportId);
         reportData.put("REPORT_CATEGORY", reportCategory);
         reportData.put("DOMAIN_NAME", requestObject.optString("DOMAIN_NAME", ""));
         reportData.put("LOGGED_ON_USER_NAME", AuthUtil.getUserCredential().getLoginName());
         reportData.put("LOGIN_USER_DOMAIN_NAME", AuthUtil.getUserCredential().getDomainName());
         ReportHandler.setUIFields(request, reportId, reportCategory, reportData, requestObject);
         reportData.put("REPORT_DESCRIPTION", ReportHandler.getReportDescription(reportId, requestObject));
         reportData.put("REPORT_ID", reportId);
         ReportHandler.setResponseObj(request, requestObject, reportData);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in deleteMFATrustData ", (Throwable)var8);
      }

      return reportData;
   }

   public static JSONObject getMFATrustUsersData(HttpServletRequest request, JSONObject requestObj) {
      JSONObject resultData = new JSONObject();

      try {
         HttpSession session = request.getSession();
         ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
         String generateAction = requestObj.optString("ACTION", null);
         String isInitialize = requestObj.optString("IS_INITIALIZE", "false");
         if (isInitialize.equalsIgnoreCase("true")) {
            session.setAttribute("SELECTED_USERS", new ArrayList());
            session.setAttribute("REJECTED_USERS", new ArrayList());
            session.setAttribute("SELECT_ALL", false);
         }

         if (generateAction != null && generateAction.equalsIgnoreCase("getMFATrustedUsersSelectedList")) {
            JSONArray selectedUsersDataArray = getMFATrustUsersSelectedList(request, resultData);
            if (selectedUsersDataArray.length() == 0) {
               resultData.put("eSTATUS", "adssp.reports.licensedusers.alert_select_user_cannot_reset");
            } else {
               resultData.put("SELECTED_MFA_TRUSTED_USERS", selectedUsersDataArray);
               resultData.put("SELECTED_MFA_TRUSTED_USERS_COUNT", selectedUsersDataArray.length());
            }

            return resultData;
         }

         getUsersData(requestObj, resultData, false);
         ReportUtil.updateSelectedList(request, resultData, "RESULTLIST", "ID");
         resultData.put("SELECTED_USERS_COUNT", ReportUtil.getSelectedObjCount(request, resultData));
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getMFATrustUsersData ", (Throwable)var7);
      }

      return resultData;
   }

   public static ArrayList getUsersData(JSONObject requestObj, JSONObject reportData, boolean export) {
      ArrayList resultList = new ArrayList();

      try {
         JSONObject reportDet = new JSONObject();
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         JSONObject domainDetails = new JSONObject();
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         if (StringUtil.isEmpty(domainName) || CommonUtil.isADDomain(domainName) || !ADSSPRoleHandler.isADSSPUser(loginId) && !isLocalUserDomain) {
            ReportUtil.fillDomainDetails(requestObj, domainDetails);
            domainName = domainDetails.optString("DOMAIN_NAME");
         }

         JSONArray ouArray = domainDetails.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         boolean inheritChildOUs = !requestObj.has("DONT_INHERIT_OUS") || !requestObj.optBoolean("DONT_INHERIT_OUS");
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         JSONArray columnList = ReportUtil.getReportsColumnListDetails(requestObj.optInt("REPORT_ID"), requestObj);
         String sortColumn = "LOGIN_NAME";
         JSONObject sortingProp = null;
         if (requestObj.has("SORT_COLUMN_ATTRIB_ID") && requestObj.optInt("SORT_COLUMN_ATTRIB_ID") != -1) {
            sortColumn = requestObj.optString("SORT_COLUMN_ATTRIB_ID");
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_ID", sortColumn);
         } else {
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_COLUMN_NAME", sortColumn);
         }

         sortColumn = sortingProp.optString("ATTRIB_COLUMN_NAME");
         String searchString = requestObj.optString("SEARCH_CRITERIA", "");
         if (!StringUtil.isEmpty(searchString)) {
            searchString = ReportHandler.convertSearchString(searchString, columnList);
         }

         reportDet.put("COLUMN_LIST", columnList);
         reportDet.put("OU_LIST", ouList);
         reportDet.put("INHERIT_CHILD_OUS", inheritChildOUs);
         reportDet.put("DOMAIN_NAME", domainName);
         reportDet.put("SEARCH_STRING", searchString);
         reportDet.put("SORT_COLUMN", sortColumn);
         reportDet.put("EXPORT", export);
         reportDet.put("START_INDEX", requestObj.optInt("FROM_INDEX", 0));
         reportDet.put("NO_OF_OBJECTS", requestObj.optInt("RANGE", 25));
         reportDet.put("ASCENDING", requestObj.optBoolean("IS_ASCENDING", true));
         reportDet.put("REPORT_ID", requestObj.optInt("REPORT_ID"));
         reportDet.put("LOGIN_ID", AuthUtil.getUserCredential().getLoginId());
         resultList = getMFATrustedUsersList(reportDet, requestObj);
         ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
         reportData.put("TOTALCOUNT", reportDet.optInt("TOTAL_COUNT"));
         reportData.put("TOTAL_TECHNICIAN_COUNT", reportDet.optInt("TOTAL_TECHNICIAN_COUNT"));
         reportData.put("IS_ADSSP_DOMAIN", CommonUtil.isADSSPDomain(domainName));
         reportData.put("SEARCH_CRITERIA", requestObj.optString("SEARCH_CRITERIA", ""));
         reportData.put("SORT_COLUMN_ATTRIB_ID", sortingProp.optInt("ATTRIB_ID"));
         reportData.put("RESULTLIST", resultList);
         reportData.put("COLUMN_LIST", columnList);
         Long currentLoginId = AuthUtil.getUserCredential().getLoginId();
         requestObj.put("addSSPDomain", ADSSPRoleHandler.isADSSPUser(currentLoginId) && 137 != requestObj.optInt("REPORT_ID"));
         requestObj.put(
            "addLocalUserDomain",
            ReportHandler.LOCAL_USER_AVAILABLE_REPORT_IDS.contains(requestObj.optInt("REPORT_ID")) && ADSSPRoleHandler.isLocalUserPermissionEnabled()
         );
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception in getUserData ", (Throwable)var17);
      }

      return resultList;
   }

   public static JSONObject getUsersData(JSONObject props) {
      JSONObject resultData = new JSONObject();

      try {
         String domainName = props.optString("DOMAIN_NAME");
         JSONArray ouArray = props.optJSONArray("OU_LIST");
         JSONArray columnList = ReportUtil.getReportsColumnListDetails(props.optInt("REPORT_ID"), props);
         ArrayList ouList = new ArrayList();
         boolean excludeChildOUs = props.has("DOMAIN_VS_DONT_INHERIT_OUS")
            && com.manageengine.ads.fw.util.JSONUtil.hasObject(props.getJSONArray("DOMAIN_VS_DONT_INHERIT_OUS"), domainName);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = excludeChildOUs ? JSONUtil.getArrayListFromJson(ouArray) : OUUtil.getParentOUs(ouArray);
         }

         JSONObject reportDetails = new JSONObject();
         reportDetails.put("DOMAIN_NAME", domainName);
         reportDetails.put("OU_LIST", ouList);
         reportDetails.put("INHERIT_CHILD_OUS", !excludeChildOUs);
         reportDetails.put("SORT_COLUMN", "LOGIN_NAME");
         reportDetails.put("EXPORT", true);
         reportDetails.put("ASCENDING", true);
         reportDetails.put("SEARCH_STRING", "");
         reportDetails.put("COLUMN_LIST", columnList);
         reportDetails.put("LOGIN_ID", props.optLong("LOGIN_ID"));
         reportDetails.put("REPORT_ID", props.optInt("REPORT_ID"));
         ArrayList resultList = getMFATrustedUsersList(reportDetails, new JSONObject());
         resultData.putOpt("RESULTLIST", resultList);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in Shceduler/export getUserData ", (Throwable)var9);
      }

      return resultData;
   }

   public static ArrayList getMFATrustedUsersList(JSONObject reportDet, JSONObject requestObject) {
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList trustedUsersList = new ArrayList();

      try {
         String domainName = reportDet.optString("DOMAIN_NAME");
         Hashtable userData = ADSSPUserHandler.getUser(reportDet.optLong("LOGIN_ID"));
         String loginName = (String)userData.get("NAME");
         String defaultTechnicianName = TechnicianUtil.getDefaultAdminName();
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         boolean isADSSPDomain = CommonUtil.isADSSPDomain(domainName);
         boolean isNonADDomain = CommonUtil.isNonADDomain(domainName);
         String usersTable = isNonADDomain ? "AaaLogin" : DomainUtil.getDomainUserTableName(domainName);
         String searchString = reportDet.optString("SEARCH_STRING");
         String filters = requestObject.optString("FILTER_ARRAY", "");
         boolean export = reportDet.optBoolean("EXPORT", false);
         JSONArray columnList = reportDet.optJSONArray("COLUMN_LIST");
         JSONArray ouList = reportDet.optJSONArray("OU_LIST");
         new JSONObject();
         ADSSPResourceBundle rb = null;
         JSONObject customDateFormat;
         if (requestObject != null && requestObject.length() > 0) {
            customDateFormat = TimeZoneUtil.getCustomDateFormat(requestObject);
            rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         } else {
            customDateFormat = TimeZoneUtil.getCustomDateFormat(1L);
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         String userAgentSearchString = ReportUtil.getSearchStringColumnValue(searchString, "USER_AGENT");
         String sortTable = "SSPTFATrust";
         String sortColumn = reportDet.optString("SORT_COLUMN", "LOGIN_NAME");
         if ("MODULE_DISPLAY_NAME".equals(sortColumn)) {
            sortTable = "SSPMFAEndpointModule";
         } else if ("ACCESS_MODE_DISPLAY_NAME".equals(sortColumn)) {
            sortTable = "SSPMFAAccessMode";
         }

         boolean ascending = reportDet.optBoolean("ASCENDING", true);
         Table trustTable = new Table("SSPTFATrust");
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("SSPTFATrust"));
         Join accessModuleJoin = new Join(trustTable, new Table("SSPMFAEndpointModule"), new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 2);
         Join accessModeJoin = new Join(trustTable, new Table("SSPMFAAccessMode"), new String[]{"ACCESS_MODE_ID"}, new String[]{"ACCESS_MODE_ID"}, 2);
         Join userTableJoin = new Join(
            trustTable, new Table(usersTable), new String[]{"LOGIN_NAME"}, new String[]{isNonADDomain ? "NAME" : "SAM_ACCOUNT_NAME"}, 2
         );
         Criteria crit = new Criteria(
            Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), isADSSPDomain ? null : (isLocalUserDomain ? "localusers.domain" : domainName), 0
         );
         boolean isTrustedMachineReport = 137 == reportDet.optInt("REPORT_ID");
         if (isTrustedMachineReport) {
            Join agentComputerTableJoin = new Join(
               trustTable, new Table("AgentComputerDetails"), new String[]{"AGENT_UNIQUE_MAPPING_ID"}, new String[]{"UNIQUE_MAPPING_ID"}, 2
            );
            selectQuery.addJoin(agentComputerTableJoin);
         }

         crit = crit.and(
            new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), new Long[]{MFAUtil.TRUST_MODE_SYSTEM_MFA}, 137 == reportDet.optInt("REPORT_ID") ? 8 : 9)
         );
         if (isNonADDomain) {
            crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         }

         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "EXPIRY_TIME"), System.currentTimeMillis(), 4));
         if (!StringUtil.isEmpty(searchString)) {
            crit = crit.and(ReportUtil.getSearchCriteria("SSPTFATrust", searchString));
         }

         if (!StringUtil.isEmpty(filters)) {
            JSONArray filterArray = new JSONArray(new JSONTokener(filters));
            if (!filterArray.isEmpty()) {
               crit = crit.and(ReportUtil.getFilterCriteria(filterArray, reportDet));
            }
         }

         if (!ouList.isEmpty()) {
            boolean inheritChildOUs = reportDet.optBoolean("INHERIT_CHILD_OUS", true);
            crit = crit.and(OUUtil.getOUCriteria(usersTable, ouList, inheritChildOUs));
         }

         selectQuery.addJoin(accessModuleJoin);
         selectQuery.addJoin(accessModeJoin);
         selectQuery.addJoin(userTableJoin);
         selectQuery.setCriteria(crit);
         reportDet.put("TOTAL_COUNT", DBUtil.getCount((SelectQueryImpl)selectQuery.clone()));

         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnObject = columnList.getJSONObject(i);
            selectQuery.addSelectColumn(Column.getColumn(columnObject.optString("TABLE_NAME"), columnObject.optString("ATTRIB_COLUMN_NAME")));
         }

         selectQuery.addSelectColumn(Column.getColumn("SSPTFATrust", "ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn(sortTable, sortColumn), ascending));
         if (!export) {
            int startIndex = reportDet.optInt("START_INDEX", 1);
            int numOfObjects = reportDet.optInt("NO_OF_OBJECTS", 25);
            selectQuery.setRange(new Range(startIndex, numOfObjects));
         }

         Parser parser = new Parser();
         int technicianCounts = 0;
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            JSONObject MFATrustUserObj = new JSONObject();
            boolean isUserTrustObjectAvailable = true;

            for (int i = 0; i < columnList.length(); i++) {
               String columnName = columnList.getJSONObject(i).optString("ATTRIB_COLUMN_NAME");
               if (columnName.equalsIgnoreCase("TIME") || columnName.equalsIgnoreCase("EXPIRY_TIME")) {
                  MFATrustUserObj.put(
                     columnName,
                     dataSet.getLong(columnName) == 0L ? "-" : TimeZoneUtil.getTimeInCustomFormat(dataSet.getLong(columnName), customDateFormat, rb)
                  );
               } else if (columnName.equalsIgnoreCase("USER_AGENT")) {
                  String userAgentString = dataSet.getAsString("USER_AGENT");
                  UserAgent userAgentDetails = parser.parseUserAgent(userAgentString);
                  if (!StringUtil.isEmpty(userAgentSearchString) && !StringUtils.containsIgnoreCase(userAgentDetails.family, userAgentSearchString)) {
                     isUserTrustObjectAvailable = false;
                     break;
                  }

                  MFATrustUserObj.put(columnName, userAgentDetails.family);
               } else if (isTrustedMachineReport && columnName.equalsIgnoreCase("MODULE_DISPLAY_NAME")) {
                  MFATrustUserObj.put(columnName, "adssp.mfa.module.machine.mfa");
                  String columnValue = (String)dataSet.getValue(columnName);
                  if ("adssp.mfa.module.machine.rdp_client_mfa".equalsIgnoreCase(columnValue)) {
                     MFATrustUserObj.put(columnName, dataSet.getValue(columnName));
                  }
               } else {
                  MFATrustUserObj.put(columnName, dataSet.getValue(columnName));
               }
            }

            if (!reportDet.optBoolean("EXPORT")
               && isADSSPDomain
               && !loginName.equalsIgnoreCase(defaultTechnicianName)
               && dataSet.getAsString("LOGIN_NAME").equalsIgnoreCase(defaultTechnicianName)) {
               technicianCounts++;
            }

            if (isUserTrustObjectAvailable) {
               MFATrustUserObj.put("ID", dataSet.getAsString("ID"));
               trustedUsersList.add(MFATrustUserObj);
            }
         }

         reportDet.put("TOTAL_TECHNICIAN_COUNT", technicianCounts);
      } catch (Exception var43) {
         logger.log(Level.SEVERE, "Exception in getMFATrustedUsersList ", (Throwable)var43);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return trustedUsersList;
   }

   public static void deleteMFATrust(String[] trustIds, String domainName, int reportId) {
      try {
         String defaultTechnicianName = TechnicianUtil.getDefaultAdminName();
         boolean isADSSPDomain = CommonUtil.isADSSPDomain(domainName);
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         Criteria criteria = new Criteria(Column.getColumn("SSPTFATrust", "ID"), trustIds, 8);
         criteria = criteria.and(
            new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), isADSSPDomain ? null : (isLocalUserDomain ? "localusers.domain" : domainName), 0)
         );
         criteria = criteria.and(new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), new Long[]{MFAUtil.TRUST_MODE_SYSTEM_MFA}, 137 == reportId ? 8 : 9));
         if (isADSSPDomain && !AuthUtil.getUserCredential().getLoginName().equalsIgnoreCase(defaultTechnicianName)) {
            criteria = criteria.and(new Criteria(Column.getColumn("SSPTFATrust", "LOGIN_NAME"), new String[]{defaultTechnicianName}, 9));
         }

         DBUtil.delete(criteria);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in deleteMFATrust ", (Throwable)var7);
      }
   }

   public static JSONArray getMFATrustUsersSelectedList(HttpServletRequest request, JSONObject resultData) {
      JSONArray selectedUsersDataArray = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         ArrayList selectedLicensedUsersList = (ArrayList)request.getSession().getAttribute("SELECTED_USERS");
         String[] strArray = selectedLicensedUsersList.toArray(new String[selectedLicensedUsersList.size()]);
         String domainName = request.getParameter("DOMAIN_NAME");
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         boolean isADSSPDomain = CommonUtil.isADSSPDomain(domainName);
         boolean isNonADDomain = CommonUtil.isNonADDomain(domainName);
         String defaultTechnicianName = TechnicianUtil.getDefaultAdminName();
         boolean isTrustedDeviceReport = 137 == Integer.parseInt(request.getParameter("REPORT_ID"));
         String users_Table = isNonADDomain ? "AaaLogin" : DomainUtil.getDomainUserTableName(domainName);
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(users_Table));
         Join userTableJoin = new Join(
            new Table(users_Table), new Table("SSPTFATrust"), new String[]{isNonADDomain ? "NAME" : "SAM_ACCOUNT_NAME"}, new String[]{"LOGIN_NAME"}, 2
         );
         sq.addJoin(userTableJoin);
         Criteria crit = new Criteria(Column.getColumn("SSPTFATrust", "ID"), strArray, 8);
         crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "MODE_ID"), new Long[]{MFAUtil.TRUST_MODE_SYSTEM_MFA}, isTrustedDeviceReport ? 8 : 9));
         if (isNonADDomain) {
            crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
            if (!AuthUtil.getUserCredential().getLoginName().equalsIgnoreCase(defaultTechnicianName) && !isLocalUserDomain) {
               crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), defaultTechnicianName, 1));
            }
         } else {
            crit = crit.and(new Criteria(Column.getColumn("SSPTFATrust", "DOMAIN_NAME"), domainName, 0));
         }

         sq.setCriteria(crit);
         sq.addSelectColumn(Column.getColumn("SSPTFATrust", "ID"));
         sq.addSelectColumn(Column.getColumn(users_Table, isNonADDomain ? "NAME" : "SAM_ACCOUNT_NAME", "SAM_ACCOUNT_NAME"));
         sq.addSelectColumn(Column.getColumn("SSPTFATrust", "USER_AGENT"));
         if (isTrustedDeviceReport) {
            sq.addSelectColumn(Column.getColumn("SSPTFATrust", "HOST"));
         }

         Parser parser = new Parser();
         int totalTechniciansCounts = 0;
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            if (isADSSPDomain
               && !AuthUtil.getUserCredential().getLoginName().equalsIgnoreCase(defaultTechnicianName)
               && dataSet.getString("SAM_ACCOUNT_NAME").equalsIgnoreCase(defaultTechnicianName)) {
               selectedLicensedUsersList.remove(dataSet.getString("SAM_ACCOUNT_NAME"));
               totalTechniciansCounts++;
            } else {
               JSONObject userDataObj = new JSONObject();
               userDataObj.put("SAM_ACCOUNT_NAME", dataSet.getString("SAM_ACCOUNT_NAME"));
               if (isTrustedDeviceReport) {
                  userDataObj.put("HOST", dataSet.getString("HOST"));
               } else {
                  String userAgentString = dataSet.getAsString("USER_AGENT");
                  UserAgent userAgentDetails = parser.parseUserAgent(userAgentString);
                  userDataObj.put("BROWSER_NAME", userAgentDetails.family);
               }

               selectedUsersDataArray.put(userDataObj);
            }
         }

         resultData.put("TOTALCOUNT", selectedUsersDataArray.length());
         resultData.put("TOTAL_TECHNICIAN_COUNT", totalTechniciansCounts);
      } catch (Exception var26) {
         logger.log(Level.SEVERE, "Exception in getMFATrustUsersSelectedList ", (Throwable)var26);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return selectedUsersDataArray;
   }
}
