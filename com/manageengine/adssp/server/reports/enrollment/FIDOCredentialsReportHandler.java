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
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class FIDOCredentialsReportHandler {
   private static Logger logger = Logger.getLogger(FIDOCredentialsReportHandler.class.getName());
   public static final int[] COLUMNS_ID = new int[]{1701, 1702, 1703, 1704, 1705, 1706, 1707, 1708};
   public static final String[] COLUMNS = new String[]{
      "NAME",
      "FIDO_TYPE",
      "ENROLLED_CLIENT_USER_AGENT",
      "IS_BACKUP_ELIGIBLE",
      "ENROLLED_TIME",
      "LAST_USED_TIME",
      "LAST_USED_CLIENT_USER_AGENT",
      "CREDENTIAL_ID"
   };
   public static final String[] COLUMNS_DISPLAY = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.reports.fido.credential_type",
      "adssp.reports.fido.registered_device_type",
      "adssp.reports.fido.passkey",
      "adssp.reports.fido.enrolled_time",
      "adssp.reports.fido.last_used_time",
      "adssp.reports.fido.last_used_device_type",
      "CREDENTIAL_ID"
   };
   public static final String[] SEARCH_COLUMNS = new String[]{COLUMNS[0]};
   public static final String[] FILTER_COLUMNS = new String[]{COLUMNS[0], COLUMNS[1], COLUMNS[3]};
   public static final int[] FILTER_COLUMNS_TYPES = new int[]{1, 10, 1, 10, 1, 1, 1, 1};
   public static final boolean[] VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true, true, false};
   public static final boolean[] SORT_COLUMNS = new boolean[]{true, true, false, false, true, true, false, false};

   public static JSONObject handleReportAction(HttpServletRequest request, JSONObject requestObj, boolean export) {
      JSONObject resultData = new JSONObject();
      HttpSession session = request.getSession();

      try {
         boolean isInitialize = requestObj.optBoolean("IS_INITIALIZE", false);
         String action = requestObj.optString("ACTION");
         ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
         if (isInitialize) {
            session.setAttribute("SELECTED_USERS", new ArrayList());
         } else if (action != null && action.equalsIgnoreCase("getSelectedCredentials")) {
            JSONArray selectedCredentialsDataArray = getSelectedCredentialList(request, requestObj);
            resultData.put("SELECTED_CREDENTIALS_LIST", selectedCredentialsDataArray);
            resultData.put("SELECTED_CREDENTIALS_COUNT", selectedCredentialsDataArray.length());
            return resultData;
         }

         getCredentials(request, requestObj, resultData, export);
         ReportUtil.updateSelectedList(request, resultData);
         resultData.put("SELECTED_USERS_COUNT", ReportUtil.getSelectedObjCount(request, resultData));
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "FIDOCredentialsReportHandler ::  handleReportAction : Exception - ", (Throwable)var8);
      }

      return resultData;
   }

   public static ArrayList getCredentials(HttpServletRequest request, JSONObject requestObj, JSONObject resultData, boolean export) {
      ArrayList credentials = new ArrayList();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Hashtable userHash = ADMPUserHandler.getUser(loginId);
         String technicianName = (String)userHash.get("NAME");
         String technicianDomainName = (String)userHash.get("DOMAIN_NAME");
         if (CommonUtil.isADSSPDomain(technicianDomainName)) {
            requestObj.put("addSSPDomain", true);
         }

         String domainName = requestObj.has("DOMAIN_NAME") ? requestObj.optString("DOMAIN_NAME", null) : null;
         JSONObject domainDetails = new JSONObject();
         if (StringUtil.isEmpty(domainName) || !CommonUtil.isADSSPDomain(domainName) || !ADSSPRoleHandler.isADSSPUser(loginId)) {
            ReportUtil.fillDomainDetails(requestObj, domainDetails);
            domainName = (String)domainDetails.get("DOMAIN_NAME");
         }

         boolean inheritChildOus = !requestObj.has("DONT_INHERIT_OUS") || !requestObj.optBoolean("DONT_INHERIT_OUS");
         JSONArray ouArray = domainDetails.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOus ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         JSONArray columnList = getServerColumnList();
         String searchString = StringUtil.htmlUnescape(requestObj.optString("SEARCH_CRITERIA", ""));
         if (!searchString.isEmpty()) {
            searchString = ReportHandler.convertSearchString(searchString, columnList);
         }

         String sortColumn = "NAME";
         JSONObject sortingProp;
         if (requestObj.has("SORT_COLUMN_ATTRIB_ID") && requestObj.optInt("SORT_COLUMN_ATTRIB_ID", -1) != -1) {
            sortColumn = requestObj.optString("SORT_COLUMN_ATTRIB_ID", null);
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_ID", sortColumn);
         } else {
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_COLUMN_NAME", sortColumn);
         }

         sortColumn = sortingProp.optString("ATTRIB_COLUMN_NAME", null);
         boolean ascending = requestObj.optBoolean("IS_ASCENDING", true);
         int startIndex = requestObj.optInt("FROM_INDEX", 0);
         int numOfObjects = requestObj.optInt("RANGE", 25);
         JSONObject reportQueryProperties = new JSONObject();
         reportQueryProperties.put("ACTION", requestObj.optString("ACTION", ""));
         reportQueryProperties.put("DOMAIN_NAME", domainName);
         reportQueryProperties.put("OU_LIST", ouList);
         reportQueryProperties.put("INHERIT_CHILD_OUS", inheritChildOus);
         reportQueryProperties.put("FILTER", requestObj.optString("FILTER_ARRAY"));
         reportQueryProperties.put("SEARCH_STRING", searchString);
         reportQueryProperties.put("SORT_COLUMN", sortColumn);
         reportQueryProperties.put("ASCENDING", ascending);
         reportQueryProperties.put("START_INDEX", startIndex);
         reportQueryProperties.put("NO_OF_OBJECTS", numOfObjects);
         reportQueryProperties.put("EXPORT", export);
         long credentialCount = getCredentialsCount(reportQueryProperties);
         if (credentialCount != 0L) {
            credentials = getCredentialsData(requestObj, reportQueryProperties);
         }

         ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
         resultData.put("TOTALCOUNT", credentialCount);
         resultData.put("RESULTLIST", credentials);
         resultData.put("COLUMN_LIST", columnList);
         resultData.put("SORT_COLUMN_ATTRIB_ID", Integer.parseInt(sortingProp.optString("ATTRIB_ID", null)));
         resultData.put(
            "LOGGED_ON_USER_NAME", !technicianName.equalsIgnoreCase("admin") && !CommonUtil.isADSSPDomain(technicianDomainName) ? technicianName : ""
         );
         resultData.put("SEARCH_CRITERIA", requestObj.optString("SEARCH_CRITERIA", ""));
         resultData.put("DOMAIN_NAME", domainName);
         resultData.put("IS_ADSSP_DOMAIN", CommonUtil.isADSSPDomain(domainName));
         int totalCountOfTechnician = getTechnicianCount(credentials, technicianName, domainName);
         resultData.put("TOTAL_TECHNICIAN_COUNT", totalCountOfTechnician);
      } catch (Exception var25) {
         logger.log(Level.SEVERE, "FIDOCredentialsReportHandler ::  getCredentials : Exception - ", (Throwable)var25);
      }

      return credentials;
   }

   public static ArrayList getCredentials(JSONObject props) {
      ArrayList credentials = new ArrayList();

      try {
         String domainName = (String)props.get("DOMAIN_NAME");
         JSONArray ouArray = props.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         boolean inheritChildOus = !props.has("DOMAIN_VS_DONT_INHERIT_OUS")
            || !JSONUtil.hasObject(props.getJSONArray("DOMAIN_VS_DONT_INHERIT_OUS"), domainName);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOus ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         JSONObject reportQueryProperties = new JSONObject();
         reportQueryProperties.put("DOMAIN_NAME", domainName);
         reportQueryProperties.put("OU_LIST", ouList);
         reportQueryProperties.put("INHERIT_CHILD_OUS", inheritChildOus);
         reportQueryProperties.put("EXPORT", true);
         reportQueryProperties.put("SORT_COLUMN", "NAME");
         reportQueryProperties.put("EXPORT", true);
         reportQueryProperties.put("ASCENDING", true);
         reportQueryProperties.put("SEARCH_STRING", "");
         credentials = getCredentialsData(null, reportQueryProperties);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "FIDOCredentialsReportHandler ::  getCredentials : Exception - ", (Throwable)var7);
      }

      return credentials;
   }

   public static ArrayList getCredentialsData(JSONObject requestObj, JSONObject reportData) {
      ArrayList credentialsData = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         JSONObject customDateFormat;
         ADSSPResourceBundle rb;
         if (requestObj != null && !requestObj.isEmpty()) {
            customDateFormat = TimeZoneUtil.getCustomDateFormat(requestObj);
            rb = ResourceBundleMgr.getInstance().getBundle(requestObj);
         } else {
            customDateFormat = TimeZoneUtil.getCustomDateFormat(1L);
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         String usersTableName;
         if (CommonUtil.isADSSPDomain(reportData.optString("DOMAIN_NAME"))) {
            usersTableName = "AaaLogin";
         } else {
            usersTableName = DomainUtil.getDomainUserTableName(reportData.optString("DOMAIN_NAME"));
         }

         SelectQuery selectQuery = getSelectQuery(usersTableName, reportData);
         selectQuery.addSelectColumn(new Column("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(new Column("SSPFIDOUserEnrollmentVsCredential", "FIDO_TYPE"));
         selectQuery.addSelectColumn(new Column("SSPFIDOUserEnrollmentVsCredential", "IS_BACKUP_ELIGIBLE"));
         selectQuery.addSelectColumn(new Column("SSPFIDOUserEnrollmentVsCredential", "ENROLLED_TIME"));
         selectQuery.addSelectColumn(new Column("SSPFIDOUserEnrollmentVsCredential", "ENROLLED_CLIENT_USER_AGENT"));
         selectQuery.addSelectColumn(new Column("SSPFIDOUserEnrollmentVsCredential", "LAST_USED_TIME"));
         selectQuery.addSelectColumn(new Column("SSPFIDOUserEnrollmentVsCredential", "LAST_USED_CLIENT_USER_AGENT"));
         selectQuery.addSelectColumn(new Column("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"));
         String sortColumn = reportData.optString("SORT_COLUMN", null);
         boolean ascending = reportData.optBoolean("ASCENDING", true);
         if (sortColumn != null && !sortColumn.isEmpty()) {
            String sortTable = "SSPFIDOUserEnrollmentVsCredential";
            if (sortColumn.equalsIgnoreCase("NAME")) {
               sortTable = "AaaLogin";
            }

            selectQuery.addSortColumn(new SortColumn(Column.getColumn(sortTable, sortColumn), ascending));
         }

         if (!reportData.optBoolean("EXPORT")) {
            int startIndex = reportData.optInt("START_INDEX", 0);
            int numOfObjects = reportData.optInt("NO_OF_OBJECTS", 25);
            selectQuery.setRange(new Range(startIndex, numOfObjects));
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            JSONObject credentialRecord = new JSONObject();
            credentialRecord.put("NAME", dataSet.getAsString("NAME"));
            if (dataSet.getAsLong("FIDO_TYPE") == FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()) {
               credentialRecord.put("FIDO_TYPE", rb.getString("adssp.reports.fido.platform"));
            } else {
               credentialRecord.put("FIDO_TYPE", rb.getString("adssp.reports.fido.roaming"));
            }

            if (dataSet.getAsString("ENROLLED_CLIENT_USER_AGENT") != null) {
               JSONObject clientDetails = com.manageengine.ads.fw.common.util.CommonUtil.getClientDetails(dataSet.getAsString("ENROLLED_CLIENT_USER_AGENT"));
               credentialRecord.put("ENROLLED_CLIENT_USER_AGENT", clientDetails.getString("CLIENT_OS"));
            } else {
               credentialRecord.put("ENROLLED_CLIENT_USER_AGENT", "-");
            }

            if (dataSet.getAsBoolean("IS_BACKUP_ELIGIBLE")) {
               credentialRecord.put("IS_BACKUP_ELIGIBLE", rb.getString("adssp.reports.fido.synced_passkey"));
            } else {
               credentialRecord.put("IS_BACKUP_ELIGIBLE", rb.getString("adssp.reports.fido.device_bound_passkey"));
            }

            if (dataSet.getAsLong("ENROLLED_TIME") != null && dataSet.getAsLong("ENROLLED_TIME") != 0L) {
               credentialRecord.put("ENROLLED_TIME", TimeZoneUtil.getTimeInCustomFormat(dataSet.getAsLong("ENROLLED_TIME"), customDateFormat, rb));
            } else {
               credentialRecord.put("ENROLLED_TIME", "-");
            }

            if (dataSet.getAsLong("LAST_USED_TIME") != null && dataSet.getAsLong("LAST_USED_TIME") != 0L) {
               credentialRecord.put("LAST_USED_TIME", TimeZoneUtil.getTimeInCustomFormat(dataSet.getAsLong("LAST_USED_TIME"), customDateFormat, rb));
            } else {
               credentialRecord.put("LAST_USED_TIME", "-");
            }

            if (dataSet.getAsString("LAST_USED_CLIENT_USER_AGENT") != null) {
               JSONObject clientDetails = com.manageengine.ads.fw.common.util.CommonUtil.getClientDetails(dataSet.getAsString("ENROLLED_CLIENT_USER_AGENT"));
               credentialRecord.put("LAST_USED_CLIENT_USER_AGENT", clientDetails.getString("CLIENT_OS"));
            } else {
               credentialRecord.put("LAST_USED_CLIENT_USER_AGENT", "-");
            }

            credentialRecord.put("CREDENTIAL_ID", dataSet.getAsLong("CREDENTIAL_ID"));
            credentialsData.add(credentialRecord);
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "FIDOCredentialsReportHandler ::  getCredentialsData : Exception - ", (Throwable)var17);
      } finally {
         CommonUtil.closeResources(connection, dataSet);
      }

      return credentialsData;
   }

   public static JSONArray getSelectedCredentialList(HttpServletRequest request, JSONObject requestObj) {
      JSONArray selectedCredentialsDataArray = new JSONArray();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         ADSSPResourceBundle rb = null;
         JSONObject customDateFormat;
         if (requestObj != null && !requestObj.isEmpty()) {
            customDateFormat = TimeZoneUtil.getCustomDateFormat(requestObj);
            rb = ResourceBundleMgr.getInstance().getBundle(requestObj);
         } else {
            customDateFormat = TimeZoneUtil.getCustomDateFormat(1L);
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         ArrayList selectedCredential = (ArrayList)request.getSession().getAttribute("SELECTED_USERS");
         String[] selectedCredentialArray = selectedCredential.toArray(new String[selectedCredential.size()]);
         String domainName = requestObj.getString("DOMAIN_NAME");
         String usersTableName;
         if (CommonUtil.isADSSPDomain(domainName)) {
            usersTableName = "AaaLogin";
         } else {
            usersTableName = DomainUtil.getDomainUserTableName(domainName);
         }

         SelectQuery selectQuery = getSelectQuery(usersTableName, new JSONObject().put("DOMAIN_NAME", domainName));
         Criteria criteria = new Criteria(Column.getColumn("SSPFIDOUserEnrollmentVsCredential", "CREDENTIAL_ID"), selectedCredentialArray, 8);
         criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         if (!ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())) {
            selectQuery.setCriteria(
               selectQuery.getCriteria().and(new Criteria(Column.getColumn("AaaLogin", "NAME"), AuthUtil.getUserCredential().getLoginName(), 1))
            );
         } else if (ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId()) && CommonUtil.isADSSPDomain(domainName)) {
            Criteria subcriteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), TechnicianUtil.getDefaultAdminName(), 1);
            subcriteria = subcriteria.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), AuthUtil.getUserCredential().getLoginName(), 1));
            selectQuery.setCriteria(selectQuery.getCriteria().and(subcriteria));
         }

         selectQuery.setCriteria(selectQuery.getCriteria().and(criteria));
         selectQuery.addSelectColumn(new Column("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(new Column("SSPFIDOUserEnrollmentVsCredential", "FIDO_TYPE"));
         selectQuery.addSelectColumn(new Column("SSPFIDOUserEnrollmentVsCredential", "ENROLLED_TIME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            JSONObject credentialDataObj = new JSONObject();
            credentialDataObj.put("NAME", dataSet.getAsString("NAME"));
            if (dataSet.getAsLong("FIDO_TYPE") == FIDOConstants.AuthenticatorAttachment.DEVICE_PLATFORM.ordinal()) {
               credentialDataObj.put("FIDO_TYPE", rb.getString("adssp.reports.fido.platform"));
            } else {
               credentialDataObj.put("FIDO_TYPE", rb.getString("adssp.reports.fido.roaming"));
            }

            if (dataSet.getAsLong("ENROLLED_TIME") != null && dataSet.getAsLong("ENROLLED_TIME") != 0L) {
               credentialDataObj.put("ENROLLED_TIME", TimeZoneUtil.getTimeInCustomFormat(dataSet.getAsLong("ENROLLED_TIME"), customDateFormat, rb));
            } else {
               credentialDataObj.put("ENROLLED_TIME", "-");
            }

            selectedCredentialsDataArray.put(credentialDataObj);
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "FIDOCredentialsReportHandler ::  getSelectedCredentialList : Exception - ", (Throwable)var18);
      } finally {
         CommonUtil.closeResources(connection, dataSet);
      }

      return selectedCredentialsDataArray;
   }

   public static SelectQuery getSelectQuery(String usersTable, JSONObject reportQueryProperties) {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPFIDOUserEnrollment"));

      try {
         Join fidoUsertoAaaLoginJoin = new Join(
            Table.getTable("SSPFIDOUserEnrollment"), Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2
         );
         selectQuery.addJoin(fidoUsertoAaaLoginJoin);
         String domainName = reportQueryProperties.optString("DOMAIN_NAME", null);
         if (domainName != null && !CommonUtil.isADSSPDomain(domainName)) {
            Join aaaLoginToDomainUsersJoin = new Join(
               Table.getTable("AaaLogin"), Table.getTable(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2
            );
            selectQuery.addJoin(aaaLoginToDomainUsersJoin);
         }

         Join fidoUserToCredentialsJoin = new Join(
            Table.getTable("SSPFIDOUserEnrollment"),
            Table.getTable("SSPFIDOUserEnrollmentVsCredential"),
            new String[]{"USER_ENROLLMENT_ID"},
            new String[]{"USER_ENROLLMENT_ID"},
            2
         );
         selectQuery.addJoin(fidoUserToCredentialsJoin);
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         JSONArray ouList = reportQueryProperties.optJSONArray("OU_LIST");
         if (ouList != null && !ouList.isEmpty()) {
            boolean inheritChildOus = reportQueryProperties.optBoolean("INHERIT_CHILD_OUS", true);
            criteria = criteria.and(OUUtil.getOUCriteria(usersTable, ouList, inheritChildOus));
         }

         String searchString = reportQueryProperties.optString("SEARCH_STRING", null);
         if (searchString != null && !searchString.isEmpty()) {
            criteria = criteria.and(EnrollmentReportHandler.getSearchCriteria(usersTable, searchString));
         }

         String filter = reportQueryProperties.optString("FILTER", null);
         if (filter != null && !filter.isEmpty()) {
            JSONArray filterArray = new JSONArray(filter);

            for (int i = 0; i < filterArray.length(); i++) {
               JSONObject currentFilter = filterArray.getJSONObject(i);
               String columnName = currentFilter.optString("COLUMN_NAME");
               String columnValue = currentFilter.optString("FILTER_VALUE").trim();
               String queryConstant = currentFilter.optString("QUERY_CONSTANT");
               String condition = currentFilter.optString("FILTER_CONDITION");
               if (!columnName.isEmpty() && !queryConstant.isEmpty() && !columnValue.isEmpty() && !condition.isEmpty()) {
                  if (Integer.parseInt(condition) == 0) {
                     criteria = criteria.and(
                        new Criteria(
                           Column.getColumn(getFilterTable(columnName), columnName),
                           QueryUtil.mickeyCriteriaEscape(columnValue),
                           Integer.parseInt(queryConstant),
                           false
                        )
                     );
                  } else {
                     criteria = criteria.or(
                        new Criteria(
                           Column.getColumn(getFilterTable(columnName), columnName),
                           QueryUtil.mickeyCriteriaEscape(columnValue),
                           Integer.parseInt(queryConstant),
                           false
                        )
                     );
                  }
               }
            }
         }

         selectQuery.setCriteria(criteria);
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "FIDOCredentialsReportHandler ::  getSelectQuery : Exception - ", (Throwable)var17);
      }

      return selectQuery;
   }

   public static long getCredentialsCount(JSONObject reportData) {
      int count = 0;

      try {
         String domainName = reportData.getString("DOMAIN_NAME");
         String usersTableName;
         if (CommonUtil.isADSSPDomain(domainName)) {
            usersTableName = "AaaLogin";
         } else {
            usersTableName = DomainUtil.getDomainUserTableName(domainName);
         }

         SelectQuery selectQuery = getSelectQuery(usersTableName, reportData);
         count = DBUtil.getCount(selectQuery);
         logger.log(Level.INFO, "Total enrolled Credentials :: " + count + " ::For Domain :: " + domainName);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "FIDOCredentialsReportHandler :: getCredentialsCount : Exception - ", (Throwable)var5);
      }

      return count;
   }

   public static String getFilterTable(String column) {
      String filterTable = "SSPFIDOUserEnrollmentVsCredential";
      if (column.equalsIgnoreCase("NAME")) {
         filterTable = "AaaLogin";
      }

      return filterTable;
   }

   public static JSONArray getServerColumnList() {
      JSONArray columnList = new JSONArray();

      for (int i = 0; i < COLUMNS.length; i++) {
         JSONObject columnObj = new JSONObject();
         columnObj.put("ATTRIB_ID", COLUMNS_ID[i]);
         columnObj.put("ATTRIB_DISP_NAME", COLUMNS_DISPLAY[i]);
         columnObj.put("ATTRIB_COLUMN_NAME", COLUMNS[i]);
         columnObj.put("COLUMN_TYPE", FILTER_COLUMNS_TYPES[i]);
         columnObj.put("SHOW_SEARCH", Arrays.asList(SEARCH_COLUMNS).contains(COLUMNS[i]));
         columnObj.put("IS_FILTER_COLUMN", Arrays.asList(FILTER_COLUMNS).contains(COLUMNS[i]));
         columnObj.put("IS_SORTABLE", SORT_COLUMNS[i]);
         columnObj.put("IS_VISIBLE", VISIBLE_COLUMNS[i]);
         columnList.put(columnObj);
      }

      return columnList;
   }

   public static int getTechnicianCount(ArrayList credentials, String technicianName, String domainName) {
      int totalCount = 0;
      String defaultTechnicianName = TechnicianUtil.getDefaultAdminName();
      String loginName = AuthUtil.getUserCredential().getLoginName();

      for (int i = 0; i < credentials.size(); i++) {
         JSONObject usersDetails = (JSONObject)credentials.get(i);
         if (CommonUtil.isADSSPDomain(domainName)
            && loginName.equalsIgnoreCase(defaultTechnicianName)
            && usersDetails.optString("NAME").equalsIgnoreCase(defaultTechnicianName)) {
            totalCount++;
         } else if (CommonUtil.isADSSPDomain(domainName)
               && !AuthUtil.getUserCredential().getLoginName().equalsIgnoreCase(defaultTechnicianName)
               && (
                  usersDetails.optString("NAME").equalsIgnoreCase(defaultTechnicianName)
                     || AuthUtil.getUserCredential().getLoginName().equalsIgnoreCase(usersDetails.optString("NAME"))
               )
            || !CommonUtil.isADSSPDomain(domainName)
               && !ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())
               && AuthUtil.getUserCredential().getLoginName().equalsIgnoreCase(usersDetails.optString("NAME"))) {
            totalCount++;
         }
      }

      return totalCount;
   }
}
