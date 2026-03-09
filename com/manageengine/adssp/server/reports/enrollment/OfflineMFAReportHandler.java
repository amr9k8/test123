package com.manageengine.adssp.server.reports.enrollment;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentConstants;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.net.URLDecoder;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class OfflineMFAReportHandler {
   private static Logger logger = Logger.getLogger(OfflineMFAReportHandler.class.getName());
   public static final int[] OFFLINE_MFA_COLUMNS_ID = new int[]{1601, 1602, 1603, 1604, 1605, 1606};
   public static final String[] OFFLINE_MFA_COLUMNS = new String[]{"UNIQUE_MAPPING_ID", "NAME", "OS", "COMPUTER_NAME", "ENROLLED_TIME", "LAST_SYNCED_TIME"};
   public static final String[] OFFLINE_MFA_COLUMNS_DISP = new String[]{
      "UNIQUE_MAPPING_ID",
      "adssp.reports.common.text.sam_name",
      "adssp.common.text.operating_system",
      "adssp.reports.offlinemfa.text.machine_name",
      "adssp.reports.enroll_rep.enroll.head_enrolled_time",
      "adssp.reports.offlinemfa.text.last_synced_time"
   };
   public static final String[] OFFLINE_MFA_SEARCH_COLUMNS = new String[]{OFFLINE_MFA_COLUMNS[1], OFFLINE_MFA_COLUMNS[3]};
   public static final String[] OFFLINE_MFA_FILTER_COLUMNS = new String[0];
   public static final int[] OFFLINE_MFA_FILTER_COLUMNS_TYPES = new int[]{1, 1, 1, 1, 1, 1};
   public static final boolean[] OFFLINE_MFA_VISIBLE_COLUMNS = new boolean[]{false, true, true, true, true, true};
   public static final boolean[] OFFLINE_MFA_SORT_COLUMNS = new boolean[]{false, true, true, true, true, true};

   public static JSONObject getDeviceEnrollmentData(HttpServletRequest request, JSONObject requestObj, boolean export) {
      JSONObject resultData = new JSONObject();
      HttpSession session = request.getSession();

      try {
         String isInitialize = requestObj.optString("IS_INITIALIZE", "false");
         String generateAction = requestObj.optString("ACTION");
         ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
         Long loginId = (Long)requestObj.opt("ADMP_SESSION_LOGIN_ID");
         if (ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)session.getAttribute("ROLES"))) {
            requestObj.put("addLocalUserDomain", true);
         }

         if (isInitialize.equalsIgnoreCase("true")) {
            session.setAttribute("SELECTED_USERS", new ArrayList());
         } else if (generateAction != null && generateAction.equalsIgnoreCase("getSelectedEnrollmentList")) {
            JSONArray selectedUsersDataArray = getEnrollmentSelectedList(request);
            resultData.put("SELECTED_OFFLINE_USERS", selectedUsersDataArray);
            resultData.put("SELECTED_OFFLINE_USERS_COUNT", selectedUsersDataArray.length());
            return resultData;
         }

         getReportData(requestObj, resultData, export);
         ReportUtil.updateSelectedList(request, resultData);
         resultData.put("SELECTED_USERS_COUNT", ReportUtil.getSelectedObjCount(request, resultData));
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "OfflineMFAReportHandler ::  getDeviceEnrollmentData : Exception - ", (Throwable)var9);
      }

      return resultData;
   }

   public static ArrayList getReportData(JSONObject requestObj, JSONObject resultData, Boolean export) {
      ArrayList list = new ArrayList();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Hashtable userHash = ADMPUserHandler.getUser(loginId);
         String technicianName = (String)userHash.get("NAME");
         String technicianDomainName = (String)userHash.get("DOMAIN_NAME");
         if ("ADSelfService Plus Authentication".equalsIgnoreCase(technicianDomainName)) {
            technicianName = "";
         }

         JSONArray columnList = getServerColumnList(requestObj.optString("DOMAIN_NAME"));
         int startIndex = requestObj.optInt("FROM_INDEX", 0);
         int numOfObjects = requestObj.optInt("RANGE", 25);
         String ascending = requestObj.optString("IS_ASCENDING", "true");
         String sortColumn = "NAME";
         JSONObject sortingProp;
         if (requestObj.has("SORT_COLUMN_ATTRIB_ID") && Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null)) != -1) {
            sortColumn = requestObj.optString("SORT_COLUMN_ATTRIB_ID", null);
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_ID", sortColumn);
         } else {
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_COLUMN_NAME", sortColumn);
         }

         sortColumn = sortingProp.optString("ATTRIB_COLUMN_NAME", null);
         String searchString = requestObj.optString("SEARCH_CRITERIA", "");
         if (!searchString.equalsIgnoreCase("")) {
            searchString = ReportHandler.convertSearchString(searchString, columnList);
         }

         String domainName = requestObj.optString("DOMAIN_NAME", null);
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         JSONObject domainDetails = new JSONObject();
         if (StringUtil.isEmpty(domainName) || !isLocalUserDomain) {
            ReportUtil.fillDomainDetails(requestObj, domainDetails);
            domainName = (String)domainDetails.get("DOMAIN_NAME");
         }

         JSONArray ouArray = domainDetails.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         boolean inheritChildOUs = !requestObj.has("DONT_INHERIT_OUS") || !requestObj.optBoolean("DONT_INHERIT_OUS");
         if (ouArray != null && ouArray.length() > 0) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         JSONObject reportData = new JSONObject();
         reportData.put("DOMAIN_NAME", domainName);
         reportData.put("OU_LIST", ouList);
         reportData.put("SEARCH_STRING", searchString);
         reportData.put("START_INDEX", startIndex);
         reportData.put("NO_OF_OBJECTS", numOfObjects);
         reportData.put("EXPORT", export);
         reportData.put("ASCENDING", Boolean.valueOf(ascending));
         reportData.put("SORT_COLUMN", sortColumn);
         reportData.put("INHERIT_CHILD_OUS", inheritChildOUs);
         if (requestObj.has("OS") && !StringUtil.isEmpty(requestObj.getString("OS")) && new JSONArray(requestObj.optString("OS")).length() > 0) {
            reportData.put("OS", requestObj.optString("OS"));
         }

         int records = getEnrolledDevicesCount(reportData);
         if (records != 0) {
            list = getUsersDetail(requestObj, reportData);
         }

         resultData.put("TOTALCOUNT", records);
         resultData.put("RESULTLIST", list);
         ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
         resultData.put("COLUMN_LIST", columnList);
         resultData.put(
            "OS_TYPES",
            isLocalUserDomain
               ? LogonAgentUtils.getGinaOSList(LogonAgentConstants.WINDOWS_OS_TYPE, LogonAgentConstants.WINDOWS_SERVER_OS_TYPE)
               : LogonAgentUtils.getGinaOSList(LogonAgentConstants.WINDOWS_OS_TYPE, LogonAgentConstants.WINDOWS_SERVER_OS_TYPE, LogonAgentConstants.MAC_OS_TYPE)
         );
         resultData.put("OS_FILTER", reportData.has("OS") ? new JSONArray(reportData.getString("OS")) : new JSONArray());
         resultData.put("SORT_COLUMN_ATTRIB_ID", Integer.parseInt(sortingProp.optString("ATTRIB_ID", null)));
         resultData.put("LOGGED_ON_USER_NAME", technicianName);
         resultData.put("DOMAIN_NAME", domainName);
         int totalCount = resultData.getInt("TOTALCOUNT");
         int totalCountOfTechnician = getTotalCountTechnicianInResult(list, technicianName);
         boolean selectField = totalCount > 0 && list.size() != totalCountOfTechnician;
         resultData.put("SELECT_ALL_FIELD", false);
         resultData.put("SELECT_FIELD", selectField);
      } catch (Exception var26) {
         logger.log(Level.SEVERE, "OfflineMFAReportHandler ::  getReportData : Exception - ", (Throwable)var26);
      }

      return list;
   }

   public static JSONArray getEnrollmentSelectedList(HttpServletRequest request) {
      JSONArray selectedEnrollmentDataArray = new JSONArray();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         ArrayList selectedEnrollmentList = (ArrayList)request.getSession().getAttribute("SELECTED_USERS");
         String[] strArray = selectedEnrollmentList.toArray(new String[selectedEnrollmentList.size()]);
         String domainName = request.getParameter("DOMAIN_NAME");
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         String users_Table = DomainUtil.getDomainUserTableName(domainName);
         SelectQuery sq = getSQForEnrolledDevices(users_Table, new JSONObject().put("DOMAIN_NAME", domainName));
         Criteria crit = sq.getCriteria().and(new Criteria(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "UNIQUE_MAPPING_ID"), strArray, 8));
         sq.setCriteria(crit);
         if (isLocalUserDomain) {
            sq.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         } else {
            sq.addSelectColumn(Column.getColumn(users_Table, "SAM_ACCOUNT_NAME"));
         }

         sq.addSelectColumn(Column.getColumn("AgentComputerDetails", "COMPUTER_NAME"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject userDataObj = new JSONObject();
            String columnName = isLocalUserDomain ? "NAME" : "SAM_ACCOUNT_NAME";
            userDataObj.put("NAME", dataSet.getString(columnName));
            userDataObj.put("COMPUTER_NAME", dataSet.getString("COMPUTER_NAME"));
            selectedEnrollmentDataArray.put(userDataObj);
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "OfflineMFAReportHandler ::  getEnrollmentSelectedList : Exception - ", (Throwable)var17);
      } finally {
         CommonUtil.closeResources(connection, dataSet);
      }

      return selectedEnrollmentDataArray;
   }

   public static ArrayList getUsersDetail(JSONObject requestObject, JSONObject reportData) {
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList userslist = new ArrayList();

      try {
         JSONObject customDateFormat;
         ADSSPResourceBundle rb;
         if (requestObject != null && requestObject.length() > 0) {
            customDateFormat = TimeZoneUtil.getCustomDateFormat(requestObject);
            rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         } else {
            customDateFormat = TimeZoneUtil.getCustomDateFormat(1L);
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         String domainName = reportData.optString("DOMAIN_NAME");
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         String usersTableName = DomainUtil.getDomainUserTableName(domainName);
         String computersTableName = DomainUtil.getDomainComputerTableName(domainName);
         String sortTable = "SSPOfflineMFAEnrollmentMapping";
         SelectQuery sQuery = getSQForEnrolledDevices(usersTableName, reportData);
         sQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         sQuery.addSelectColumn(Column.getColumn("AgentComputerDetails", "COMPUTER_NAME"));
         sQuery.addSelectColumn(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "ENROLLED_TIME"));
         sQuery.addSelectColumn(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "LAST_SYNCED_TIME"));
         sQuery.addSelectColumn(Column.getColumn("SSPOfflineMFAEnrollmentMapping", "UNIQUE_MAPPING_ID"));
         if (!isLocalUserDomain) {
            sQuery.addSelectColumn(Column.getColumn(computersTableName, "OS"));
            sQuery.addSelectColumn(Column.getColumn(computersTableName, "OS_VERSION"));
         } else {
            sQuery.addSelectColumn(Column.getColumn("SSPGinaOsList", "OS_NAME"));
         }

         String sortColumn = (String)reportData.get("SORT_COLUMN");
         if (sortColumn.equalsIgnoreCase("NAME")) {
            sortTable = "AaaLogin";
         } else if (sortColumn.equalsIgnoreCase("COMPUTER_NAME")) {
            sortTable = "AgentComputerDetails";
         } else if ("OS".equalsIgnoreCase(sortColumn) && isLocalUserDomain) {
            sortTable = "SSPGinaOsList";
            sortColumn = "OS_NAME";
         } else if ("OS".equalsIgnoreCase(sortColumn)) {
            sortTable = computersTableName;
         }

         sQuery.addSortColumn(new SortColumn(Column.getColumn(sortTable, sortColumn), (Boolean)reportData.get("ASCENDING")));
         if (!(Boolean)reportData.get("EXPORT")) {
            int startIndex = (Integer)reportData.get("START_INDEX");
            int numOfObjects = (Integer)reportData.get("NO_OF_OBJECTS");
            sQuery.setRange(new Range(startIndex, numOfObjects));
         }

         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sQuery, connection);

         while (dataSet.next()) {
            JSONObject usersDetails = new JSONObject();
            Long time = (Long)dataSet.getValue("ENROLLED_TIME");
            Long syncedTime = (Long)dataSet.getValue("LAST_SYNCED_TIME");
            String timeFormat = TimeZoneUtil.getTimeInCustomFormat(time, customDateFormat, rb);
            usersDetails.put("UNIQUE_MAPPING_ID", String.valueOf(dataSet.getValue("UNIQUE_MAPPING_ID")));
            usersDetails.put("NAME", dataSet.getValue("NAME"));
            usersDetails.put("COMPUTER_NAME", dataSet.getValue("COMPUTER_NAME"));
            usersDetails.put("ENROLLED_TIME", timeFormat);
            usersDetails.put("LAST_SYNCED_TIME", TimeZoneUtil.getTimeInCustomFormat(syncedTime, customDateFormat, rb));
            if (isLocalUserDomain) {
               usersDetails.put("OS", dataSet.getValue("OS_NAME"));
            } else {
               usersDetails.put("OS", dataSet.getValue("OS"));
               usersDetails.put("OS_VERSION", dataSet.getValue("OS_VERSION"));
            }

            LogonAgentInstallationHandler.setOSVersion(usersDetails);
            userslist.add(usersDetails);
         }
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "OfflineMFAReportHandler ::  getUsersDetail : Exception - ", (Throwable)var22);
      } finally {
         CommonUtil.closeResources(connection, dataSet);
      }

      return userslist;
   }

   public static int getTotalCountTechnicianInResult(ArrayList list, String technicianName) {
      int totalCount = 0;

      for (int i = 0; i < list.size(); i++) {
         JSONObject usersDetails = (JSONObject)list.get(i);
         if (usersDetails.getString("NAME").equalsIgnoreCase(technicianName)) {
            totalCount++;
         }
      }

      return totalCount;
   }

   public static SelectQuery getSQForEnrolledDevices(String usersTable, JSONObject reportData) {
      Table offlineTable = Table.getTable("SSPOfflineMFAEnrollmentMapping");
      SelectQuery sQuery = new SelectQueryImpl(offlineTable);

      try {
         String domainName = reportData.optString("DOMAIN_NAME", null);
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         String searchString = reportData.optString("SEARCH_STRING");
         JSONArray ouList = reportData.optJSONArray("OU_LIST");
         sQuery.addJoin(new Join(offlineTable, Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         String computerTableName = "";
         sQuery.addJoin(
            new Join(offlineTable, Table.getTable("AgentComputerDetails"), new String[]{"AGENT_UNIQUE_MAPPING_ID"}, new String[]{"UNIQUE_MAPPING_ID"}, 2)
         );
         if (!isLocalUserDomain) {
            if (domainName != null) {
               sQuery.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2));
            }

            computerTableName = DomainUtil.getDomainComputerTableName(domainName);
            sQuery.addJoin(
               new Join(Table.getTable("AgentComputerDetails"), Table.getTable(computerTableName), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2)
            );
         } else {
            sQuery.addJoin(new Join(new Table("AgentComputerDetails"), new Table("SSPGinaOsList"), new String[]{"OS_ID"}, new String[]{"OS_ID"}, 2));
         }

         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         if (ouList != null && ouList.length() > 0) {
            crit = crit.and(OUUtil.getOUCriteria(usersTable, ouList, reportData.optBoolean("INHERIT_CHILD_OUS", true)));
         }

         if (searchString != null && !searchString.equals("")) {
            crit = crit.and(getSearchCriteria(searchString));
         }

         Criteria osCriteria = reportData.has("OS")
            ? LogonAgentInstallationHandler.getSearchCriteria(isLocalUserDomain ? "AgentComputerDetails" : computerTableName, reportData)
            : null;
         if (osCriteria != null) {
            crit = crit.and(osCriteria);
         }

         sQuery.setCriteria(crit);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "OfflineMFAReportHandler ::  getSQForEnrolledDevices : Exception - ", (Throwable)var11);
      }

      return sQuery;
   }

   public static Criteria getSearchCriteria(String searchString) {
      Criteria searchCrit = null;
      String[] splittedStr = searchString.split(Pattern.quote("||"));

      for (String param : splittedStr) {
         String[] arr = param.split("=", 2);
         String searchColumn = arr[0];
         arr[1] = URLDecoder.decode(arr[1]);
         String tableName = "AaaLogin";
         if (searchColumn.equals("COMPUTER_NAME")) {
            tableName = "AgentComputerDetails";
         }

         Criteria crit = new Criteria(Column.getColumn(tableName, searchColumn), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false);
         if (searchCrit != null) {
            searchCrit = searchCrit.and(crit);
         } else {
            searchCrit = crit;
         }
      }

      return searchCrit;
   }

   private static JSONArray getServerColumnList(String domainName) throws JSONException {
      JSONArray columnList = new JSONArray();

      for (int i = 0; i < OFFLINE_MFA_COLUMNS.length; i++) {
         JSONObject columnObj = new JSONObject();
         columnObj.put("ATTRIB_ID", OFFLINE_MFA_COLUMNS_ID[i]);
         columnObj.put(
            "ATTRIB_DISP_NAME",
            CommonUtil.isLocalUserDomain(domainName) && OFFLINE_MFA_COLUMNS[i].equalsIgnoreCase("NAME")
               ? "adssp.configuration.tech_name"
               : OFFLINE_MFA_COLUMNS_DISP[i]
         );
         columnObj.put("ATTRIB_COLUMN_NAME", OFFLINE_MFA_COLUMNS[i]);
         columnObj.put("COLUMN_TYPE", OFFLINE_MFA_FILTER_COLUMNS_TYPES[i]);
         columnObj.put("SHOW_SEARCH", Arrays.asList(OFFLINE_MFA_SEARCH_COLUMNS).contains(OFFLINE_MFA_COLUMNS[i]));
         columnObj.put("IS_FILTER_COLUMN", Arrays.asList(OFFLINE_MFA_FILTER_COLUMNS).contains(OFFLINE_MFA_COLUMNS[i]));
         columnObj.put("IS_SORTABLE", OFFLINE_MFA_SORT_COLUMNS[i]);
         columnObj.put("IS_VISIBLE", OFFLINE_MFA_VISIBLE_COLUMNS[i]);
         columnList.put(columnObj);
      }

      return columnList;
   }

   public static int getEnrolledDevicesCount(JSONObject reportData) {
      int count = 0;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTableName = DomainUtil.getDomainUserTableName(domainName);
         SelectQuery sQuery = getSQForEnrolledDevices(usersTableName, reportData);
         count = DBUtil.getCount(sQuery);
         logger.log(Level.INFO, "Total enrolled Devices :: " + count + " ::For Domain :: " + domainName);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "OfflineMFAReportHandler :: getEnrolledDevicesCount : Exception - ", (Throwable)var5);
      }

      return count;
   }

   public static ArrayList getUsers(JSONObject props) {
      ArrayList list = new ArrayList();

      try {
         String domainName = (String)props.get("DOMAIN_NAME");
         JSONArray ouArray = props.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         boolean excludeChildOUs = props.has("DOMAIN_VS_DONT_INHERIT_OUS") && JSONUtil.hasObject(props.getJSONArray("DOMAIN_VS_DONT_INHERIT_OUS"), domainName);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = excludeChildOUs ? JSONUtil.getArrayListFromJson(ouArray) : OUUtil.getParentOUs(ouArray);
         }

         Boolean showNotified = props.has("SHOW_NOTIFIED") && props.get("SHOW_NOTIFIED") != null
            ? Boolean.parseBoolean((String)props.get("SHOW_NOTIFIED"))
            : false;
         JSONObject reportDetails = new JSONObject();
         reportDetails.put("DOMAIN_NAME", domainName);
         reportDetails.put("OU_LIST", ouList);
         reportDetails.put("SHOW_NOTIFIED", showNotified);
         reportDetails.put("SORT_COLUMN", "NAME");
         reportDetails.put("EXPORT", true);
         reportDetails.put("ASCENDING", true);
         reportDetails.put("SEARCH_STRING", "");
         reportDetails.put("INHERIT_CHILD_OUS", !excludeChildOUs);
         list = getUsersDetail(null, reportDetails);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "OfflineMFAReportHandler :: getUsers : Exception - ", (Throwable)var8);
      }

      return list;
   }
}
