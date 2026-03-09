package com.manageengine.adssp.server.reports.audit;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

public class BlockedUsersReportHandler {
   private static Logger logger = Logger.getLogger(BlockedUsersReportHandler.class.getName());
   public static final int[] BLOCKED_USER_COLUMNS_ID = new int[]{1101, 1102, 1103, 1104, 1105};
   public static final String[] BLOCKED_USER_COLUMNS = new String[]{"NAME", "INVALID_ANS_TIME", "UNBLOCK_TIME", "DOMAIN_NAME", "BLOCKED_DURING"};
   public static final String[] BLOCKED_USER_COLUMNS_DISP = new String[]{
      "adssp.reports.enroll_rep.blocked_user.name",
      "adssp.reports.enroll_rep.blocked_user.blocked_time",
      "adssp.reports.enroll_rep.blocked_user.unblock_time",
      "adssp.common.text.domain_name",
      "adssp.common.text.blocked_during"
   };
   public static final String[] BLOCKED_USER_SEARCH_COLUMNS = new String[]{BLOCKED_USER_COLUMNS[0]};
   public static final String[] BLOCKED_USER_FILTER_COLUMNS = new String[]{BLOCKED_USER_COLUMNS[4]};
   public static final int[] BLOCKED_USER_FILTER_COLUMNS_TYPES = new int[]{1, 1, 1, 1, 10};
   public static final boolean[] BLOCKED_USER_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true};
   public static final boolean[] BLOCKED_USER_SORT_COLUMNS = new boolean[]{true, true, false, false, false};

   public static JSONObject getBlockedUsersData(HttpServletRequest request, JSONObject requestObj) {
      JSONObject resultData = new JSONObject();

      try {
         Long policyId = requestObj.optLong("POLICY_ID", 0L);
         if (!policyId.equals(0L) && !PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            resultData.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
            return resultData;
         }

         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         String domainName;
         if (policyId.equals(0L)) {
            domainName = "AllPolicies";
         } else if (PolicyHandler.isLocalUserPolicyID(policyId)) {
            domainName = "localusers.domain";
         } else {
            String policyProps = AdvancedPolicyHandler.getDomainName(policyId);
            domainName = new JSONObject(policyProps).optString("DOMAIN_NAME", null);
         }

         Credential cred = AuthUtil.getUserCredential();
         Long loggedOnLoginId = cred.getLoginId();
         String loggedOnUserDomainName = cred.getDomainName();
         JSONArray policyDetails = PolicyHandler.getPolicyProps(rb);
         JSONObject policyProps = new JSONObject();
         policyProps.put("POLICY_ID", 0);
         policyProps.put("POLICY_NAME", rb.getString("adssp.reports.blocked_users.all_policy"));
         policyProps.put("PRIORITY", 1L);
         policyDetails.put(policyProps);
         if (ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)session.getAttribute("ROLES"))) {
            policyProps = new JSONObject();
            Long localUserPolicyId = PolicyHandler.getLocalUserPolicyID();
            policyProps.put("POLICY_ID", localUserPolicyId);
            policyProps.put("POLICY_NAME", PolicyHandler.getPolicyName(localUserPolicyId));
            policyProps.put("DOMAIN_NAME", "localusers.domain");
            policyProps.put("PRIORITY", 2L);
            policyDetails.put(policyProps);
         }

         ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
         String generateAction = requestObj.optString("ACTION", null);
         String isInitialize = requestObj.optString("IS_INITIALIZE", "false");
         if (isInitialize.equalsIgnoreCase("true")) {
            session.setAttribute("SELECTED_USERS", new ArrayList());
            session.setAttribute("REJECTED_USERS", new ArrayList());
            session.setAttribute("SELECT_ALL", false);
         }

         if (generateAction != null && generateAction.equalsIgnoreCase("UNBLOCK")) {
            ArrayList selectedUsersList = (ArrayList)request.getSession().getAttribute("SELECTED_USERS");

            try {
               unblockUser(selectedUsersList.toArray(new String[selectedUsersList.size()]), domainName, loggedOnLoginId, requestObj);
               resultData.put("sSTATUS", "adssp.reports.enroll_rep.blocked_user.status_message");
            } catch (Exception var27) {
               resultData.put("eSTATUS", var27.getMessage());
            }
         } else {
            JSONArray columnList = ReportUtil.getReportsColumnListDetails(112, requestObj);
            int startIndex = requestObj.optInt("FROM_INDEX", 0);
            int numOfObjects = requestObj.optInt("RANGE", 25);
            String ascending = requestObj.optString("IS_ASCENDING", "true");
            String sortColumn = "INVALID_ANS_TIME";
            JSONObject sortingProp = null;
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

            resultData = setBlockedUsers(requestObj, policyId, domainName, startIndex, numOfObjects, ascending, sortColumn, searchString);
            ReportUtil.updateSelectedList(request, resultData, "RESULTLIST", "UNIQUE_MAPPING_ID");
            ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
            Long loginId = requestObj.optLong("ADMP_SESSION_LOGIN_ID");
            String defaultDomainName = DomainHandler.getDefaultDomain(loginId);
            domainName = !"AllPolicies".equalsIgnoreCase(domainName) ? domainName : defaultDomainName;
            resultData.put("SELECTED_DOMAIN", domainName);
            resultData.put(
               "SELECTED_DOMAIN_DN",
               CommonUtil.isLocalUserDomain(domainName)
                  ? domainName
                  : DomainHandler.getDomainData(
                     "DOMAIN_NAME", !"AllPolicies".equalsIgnoreCase(domainName) ? domainName : defaultDomainName, "DEFAULT_NAMING_CONTEXT"
                  )
            );
            resultData.put("DEFAULT_DOMAIN", defaultDomainName);
            resultData.put("DEFAULT_DOMAIN_DN", DomainHandler.getDomainData("DOMAIN_NAME", defaultDomainName, "DEFAULT_NAMING_CONTEXT"));
            resultData.put("POLICY_ID", policyId);
            resultData.put("POLICY_PROPS", policyDetails);
            resultData.put("COLUMN_LIST", columnList);
            resultData.put("SORT_COLUMN_ATTRIB_ID", sortingProp.optInt("ATTRIB_ID"));
            Long totalCount = resultData.getLong("TOTALCOUNT");
            boolean isTechnicianInResult = resultData.optBoolean("IS_TECHNICIAN_IN_RESULT", false);
            boolean isDefaultAdminInResult = resultData.optBoolean("IS_DEFAULT_ADMIN_IN_RESULT", false);
            boolean unblockField = totalCount > 0L && (totalCount != 1L || !isTechnicianInResult);
            if (CommonUtil.isADSSPDomain(domainName) && totalCount >= 1L && isDefaultAdminInResult && !ADSSPRoleHandler.isDefaultAdmin(loggedOnLoginId)) {
               unblockField = totalCount == 1L ? false : totalCount != 2L || !isTechnicianInResult || !isDefaultAdminInResult;
            }

            resultData.put("UNBLOCK_FIELD", unblockField);
            resultData.put("LOGIN_USER_DOMAIN_NAME", loggedOnUserDomainName);
            resultData.put("SELECTED_USERS_COUNT", ReportUtil.getSelectedObjCount(request, resultData));
         }
      } catch (Exception var28) {
         var28.printStackTrace();
      }

      return resultData;
   }

   public static JSONObject setBlockedUsers(
      JSONObject requestObject, Long policyId, String domainName, int startIndex, int numOfObjects, String ascending, String sortColumn, String searchString
   ) {
      Connection connection = null;
      DataSet dataSet = null;
      JSONObject blockedUsersData = new JSONObject();
      Locale locale = (Locale)requestObject.opt("LOCALE");
      Long loginId = requestObject.optLong("ADMP_SESSION_LOGIN_ID");

      try {
         ArrayList blockUserslist = new ArrayList();
         String sortTable = "AaaLogin";
         if (sortColumn == null) {
            sortColumn = "INVALID_ANS_TIME";
         }

         if (ascending == null) {
            ascending = "true";
         }

         String userTN = null;
         Long blockDuration = 0L;
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         if (!domainName.equals("AllPolicies") && !isLocalUserDomain) {
            userTN = DomainUtil.getDomainUserTableName(domainName);
            Criteria policyIdCrit = new Criteria(Column.getColumn("SSPBlocking", "POLICY_ID"), policyId, 0);
            DataObject sspBlockObj = CommonUtil.getPersistence().get("SSPBlocking", policyIdCrit);
            if (!sspBlockObj.isEmpty()) {
               Row blockingRow = sspBlockObj.getFirstRow("SSPBlocking");
               blockDuration = (Long)blockingRow.get("BLOCKING_DURATION");
            }
         }

         Long currentTime = System.currentTimeMillis();
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2);
         List<String> domainLists = new ArrayList<>();
         if (isLocalUserDomain) {
            domainLists.add("localusers.domain");
         } else if (!domainName.equals("AllPolicies")) {
            Join join1 = new Join(new Table("AaaLogin"), new Table(userTN), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
            selectQuery.addJoin(join1);
            domainLists.add(domainName);
         } else {
            domainLists = DomainHandler.getAllowedDomainList(loginId);
            boolean isADSSPUser = ADSSPRoleHandler.isADSSPUser(loginId);
            if (isADSSPUser) {
               domainLists.add("ADSelfService Plus Authentication");
            }

            if (ADSSPRoleHandler.isLocalUserPermissionEnabled()) {
               domainLists.add("localusers.domain");
            }
         }

         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainLists.toArray(), 8);
         crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "BLOCKING_STATUS"), 1, 0));
         String filters = requestObject.optString("FILTER_ARRAY");
         if (!filters.equalsIgnoreCase("") && !filters.equalsIgnoreCase("[]")) {
            JSONArray filterArray = new JSONArray(new JSONTokener(filters));
            crit = getFilterCriteria(crit, filterArray);
         }

         if (searchString != null && !searchString.equals("")) {
            crit = crit.and(ReportUtil.getSearchCriteria("AaaLogin", searchString));
         }

         selectQuery.addJoin(join);
         selectQuery.setCriteria(crit);
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "DOMAINNAME"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "BLOCKING_STATUS"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "INVALID_ANS_TIME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "UNBLOCK_TIME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "BLOCKED_DURING"));
         if (!domainName.equals("AllPolicies") && !isLocalUserDomain) {
            selectQuery.addSelectColumn(Column.getColumn(userTN, "DN_STRING"));
            selectQuery.addSelectColumn(Column.getColumn(userTN, "OBJECT_GUID"));
            selectQuery.addSelectColumn(Column.getColumn(userTN, "PRIMARY_GROUP_ID"));
         }

         if (sortColumn.equalsIgnoreCase("INVALID_ANS_TIME") || sortColumn.equalsIgnoreCase("UNBLOCK_TIME") || sortColumn.equalsIgnoreCase("BLOCKED_DURING")) {
            sortTable = "SSPUserPropertyMap";
         }

         selectQuery.addSortColumn(new SortColumn(Column.getColumn(sortTable, sortColumn), Boolean.valueOf(ascending)));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            JSONObject hash = new JSONObject();
            if (!domainName.equals("AllPolicies") && !isLocalUserDomain) {
               String userDN = ((String)dataSet.getValue("DN_STRING")).toLowerCase();
               String userGuid = dataSet.getString("OBJECT_GUID");
               String primaryGroupId = dataSet.getString("PRIMARY_GROUP_ID");
               ArrayList groupsDN = GroupUtil.getAllGroupsOfUser(domainName, userGuid, primaryGroupId);
               hash = PolicyHandler.checkUserPermission(domainName, userDN, groupsDN);
            }

            if (hash.optBoolean("status") && Long.valueOf(hash.optLong("policyId")).equals(policyId) || domainName.equals("AllPolicies") || isLocalUserDomain) {
               JSONObject blockUsersDetails = new JSONObject();
               Long invalidAnsTime = (Long)dataSet.getValue("INVALID_ANS_TIME");
               Long unBlockTime = dataSet.getLong("UNBLOCK_TIME");
               if (unBlockTime == 0L) {
                  if (domainName.equals("AllPolicies")) {
                     unBlockTime = -1L;
                  } else {
                     unBlockTime = invalidAnsTime + blockDuration * 60L * 1000L;
                  }
               }

               if (unBlockTime == -1L || unBlockTime > currentTime) {
                  String invalidAnsTimeFormat = requestObject != null
                     ? TimeZoneUtil.getTimeInCustomFormat(invalidAnsTime, loginId, locale)
                     : TimeZoneUtil.getTimeInCustomFormat(invalidAnsTime, 1L, locale);
                  String unBlockTimeFormat = unBlockTime != -1L
                     ? (
                        requestObject != null
                           ? TimeZoneUtil.getTimeInCustomFormat(unBlockTime, loginId, locale)
                           : TimeZoneUtil.getTimeInCustomFormat(unBlockTime, 1L, locale)
                     )
                     : "-";
                  blockUsersDetails.put("UNBLOCK_TIME", unBlockTimeFormat);
                  blockUsersDetails.put("NAME", dataSet.getValue("NAME"));
                  blockUsersDetails.put("IS_SELECTED", false);
                  blockUsersDetails.put("INVALID_ANS_TIME", invalidAnsTimeFormat);
                  Integer blockedDuringBitValue = (Integer)dataSet.getValue("BLOCKED_DURING");
                  String blockedDuring = blockedDuringBitValue == null
                     ? "adssp.general.mfa_failure"
                     : (
                        blockedDuringBitValue.equals(MFAConstants.BlockingModule.PASSWORD_AUTHENTICATION.getBitValue())
                           ? "adssp.configuration.mfa.endpoint.vpn_mfa.arch_diag.label.primary_auth"
                           : (
                              blockedDuringBitValue.equals(MFAConstants.BlockingModule.ENROLLMENT.getBitValue())
                                 ? "adssp.configuration.module.enrollment"
                                 : "adssp.general.mfa_failure"
                           )
                     );
                  blockUsersDetails.put("BLOCKED_DURING", blockedDuring);
                  blockUsersDetails.put("UNIQUE_MAPPING_ID", (Long)dataSet.getValue("LOGIN_ID"));
                  String userDomainName = (String)dataSet.getValue("DOMAINNAME");
                  ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                  if (userDomainName.equals("ADSelfService Plus Authentication")) {
                     blockUsersDetails.put("DOMAIN_NAME", rb.getString("adssp.common.text.adssp_authentication"));
                     blockUsersDetails.put("DOMAIN_NAME_SERVER", "ADSelfService Plus Authentication");
                     blockedUsersData.put("IS_ADSSP_DOMAIN", true);
                     if (dataSet.getValue("NAME").equals(TechnicianUtil.getDefaultAdminName())) {
                        blockUsersDetails.put("IS_ADSSP_DEFAULT_ADMIN", true);
                        blockedUsersData.put("IS_DEFAULT_ADMIN_IN_RESULT", true);
                     }
                  } else if (CommonUtil.isLocalUserDomain(userDomainName)) {
                     blockUsersDetails.put("DOMAIN_NAME", rb.getString("adssp.common.text.adssp.local_user_authentication"));
                  } else {
                     blockUsersDetails.put("DOMAIN_NAME", userDomainName);
                  }

                  if (((Long)dataSet.getValue("LOGIN_ID")).equals(loginId)) {
                     blockedUsersData.put("LOGGED_ON_USER_NAME", dataSet.getValue("NAME"));
                     blockedUsersData.put("IS_TECHNICIAN_IN_RESULT", true);
                  }

                  blockUserslist.add(blockUsersDetails);
               }
            }
         }

         Integer count = blockUserslist.size();
         ArrayList blockedUsersArrList = new ArrayList();

         for (int i = startIndex - 1; i < blockUserslist.size() && i - (startIndex - 1) < numOfObjects; i++) {
            blockedUsersArrList.add(blockUserslist.get(i));
         }

         blockedUsersData.put("RESULTLIST", blockedUsersArrList);
         blockedUsersData.put("TOTALCOUNT", count);
      } catch (Exception var47) {
         logger.log(Level.INFO, "Blocked user report generation Error" + var47.getMessage());
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var46) {
            var46.printStackTrace();
         }

         try {
            if (dataSet != null) {
               dataSet.close();
            }
         } catch (SQLException var45) {
            var45.printStackTrace();
         }
      }

      return blockedUsersData;
   }

   private static Criteria getFilterCriteria(Criteria crit, JSONArray filterArray) {
      try {
         Criteria subCriteria = null;

         for (int i = 0; i < filterArray.length(); i++) {
            JSONObject eachFilter = filterArray.getJSONObject(i);
            subCriteria = getFilterSubQueryCriteria(eachFilter, subCriteria);
         }

         if (subCriteria != null) {
            crit = crit.and(subCriteria);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Blocked user report generation error in getFilterCriteria" + var5.getMessage());
      }

      return crit;
   }

   private static Criteria getFilterSubQueryCriteria(JSONObject filter, Criteria criteria) {
      String filterColumnName = filter.optString("COLUMN_NAME");
      Integer filterCriteria = filter.optInt("QUERY_CONSTANT");
      String filterValue = filter.optString("FILTER_VALUE").trim();
      String filterCondition = filter.optString("FILTER_CONDITION");
      if (!filterColumnName.equals("") && !filterValue.equals("") && !filterCriteria.equals("")) {
         Criteria subCriteria = null;
         if (filterColumnName.equalsIgnoreCase("BLOCKED_DURING")) {
            Integer alterFilterCriteria = filterCriteria.equals(1) ? 0 : 1;
            Column andOperatorColumn = Column.createFunction(
               "AND_OPERATOR", new Object[]{Column.getColumn("SSPUserPropertyMap", filterColumnName), filterValue}
            );
            andOperatorColumn.setType(-5);
            subCriteria = new Criteria(andOperatorColumn, 0, alterFilterCriteria);
            if (filterCriteria.equals(0) && Integer.valueOf(filterValue).equals(MFAConstants.MFA_BITVALUE)) {
               subCriteria = subCriteria.or(new Criteria(new Column("SSPUserPropertyMap", filterColumnName), null, filterCriteria));
            } else if (filterCriteria.equals(1)
               && (
                  Integer.valueOf(filterValue).equals(MFAConstants.BlockingModule.PASSWORD_AUTHENTICATION.getBitValue())
                     || Integer.valueOf(filterValue).equals(MFAConstants.BlockingModule.ENROLLMENT.getBitValue())
               )) {
               subCriteria = subCriteria.or(new Criteria(new Column("SSPUserPropertyMap", filterColumnName), null, 0));
            }
         } else {
            subCriteria = new Criteria(
               new Column(filterColumnName.equalsIgnoreCase("NAME") ? "AaaLogin" : "SSPUserPropertyMap", filterColumnName), filterValue, filterCriteria
            );
         }

         if (criteria == null) {
            criteria = subCriteria;
         } else if (Integer.parseInt(filterCondition) == 0) {
            criteria = criteria.and(subCriteria);
         } else {
            criteria = criteria.or(subCriteria);
         }
      }

      return criteria;
   }

   public static Integer getBlockUserCount(Criteria criteria) {
      Integer count = 0;
      Connection connection = null;
      DataSet countDataSet = null;

      try {
         SelectQueryImpl countSelectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2);
         countSelectQuery.addJoin(join);
         countSelectQuery.setCriteria(criteria);
         Column column = Column.getColumn(null, "*").count();
         countSelectQuery.addSelectColumn(column);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         countDataSet = relAPI.executeQuery(countSelectQuery, connection);

         while (countDataSet.next()) {
            count = (Integer)countDataSet.getValue(1);
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      } finally {
         if (connection != null) {
            try {
               connection.close();
            } catch (SQLException var19) {
               var19.printStackTrace();
            }
         }

         if (countDataSet != null) {
            try {
               countDataSet.close();
            } catch (SQLException var18) {
               var18.printStackTrace();
            }
         }
      }

      return count;
   }

   public static void unblockUser(String[] userUniqueIds, String domainName, Long loggedOnLoginId, JSONObject request) {
      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), userUniqueIds, 8);
         new ArrayList();
         List<String> domainLists = DomainHandler.getAllowedDomainList(loggedOnLoginId);
         boolean isADSSPUser = ADSSPRoleHandler.isADSSPUser(loggedOnLoginId);
         if (isADSSPUser) {
            domainLists.add("ADSelfService Plus Authentication");
         }

         if (ADSSPRoleHandler.isLocalUserPermissionEnabled()) {
            domainLists.add("localusers.domain");
         }

         criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainLists.toArray(), 8));
         criteria = criteria.and(Column.getColumn("AaaLogin", "LOGIN_ID"), new Long[]{loggedOnLoginId, TechnicianUtil.getDefaultAdminLoginId()}, 9, false);
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2);
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "DOMAINNAME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "BLOCKING_STATUS"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "INVALID_ANS_COUNT"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "INVALID_ANS_TIME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "UNBLOCK_TIME"));
         selectQuery.addJoin(join);
         selectQuery.setCriteria(criteria);
         DataObject SSPObj = CommonUtil.getPersistence().get(selectQuery);
         List<Map<String, String>> unblockedUsers = new ArrayList<>();
         List<String> userList = new ArrayList<>();
         if (!SSPObj.isEmpty()) {
            Iterator it = SSPObj.getRows("SSPUserPropertyMap");
            Iterator loginIterator = SSPObj.getRows("AaaLogin");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Row loginDetails = (Row)loginIterator.next();
               Long unblockTime = (Long)r.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName());
               r.set("BLOCKING_STATUS", 0);
               r.set("BLOCKED_DURING", null);
               r.set("UNBLOCK_TIME", 0);
               SSPObj.updateRow(r);
               HashMap<String, String> userDetails = new HashMap<>();
               userDetails.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName(), String.valueOf(loginDetails.get("NAME")));
               userDetails.put(
                  BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName(), String.valueOf(loginDetails.get("DOMAINNAME"))
               );
               userDetails.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName(), String.valueOf(unblockTime));
               userDetails.put("INVALID_ANS_TIME", String.valueOf(r.get("INVALID_ANS_TIME")));
               userList.add(String.valueOf(loginDetails.get("NAME")));
               unblockedUsers.add(userDetails);
            }

            CommonUtil.getPersistence().update(SSPObj);
            Credential userCredential = AuthUtil.getUserCredential();
            String technician = userCredential.getLoginName() + " (" + userCredential.getDomainName() + ")";
            AuditAPI.getInstance().addUserUnblockedAudit(technician, unblockedUsers);

            for (int i = 0; i < unblockedUsers.size(); i++) {
               Map<String, String> curUser = unblockedUsers.get(i);
               String userDomainName = curUser.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName());
               Long userLoginId = ADSSPUserHandler.getLoginId(
                  curUser.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName()),
                  curUser.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName())
               );
               Long policyId = CommonUtil.isLocalUserDomain(userDomainName) ? PolicyHandler.getLocalUserPolicyID() : PolicyHandler.getPolicyId(userLoginId);
               sendUnBlockedUserNotification(
                  policyId,
                  curUser.get(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName()),
                  userDomainName,
                  userCredential.getLoginName(),
                  request
               );
            }
         }

         JSONObject jsonLog = AuditAPI.getInstance()
            .setBulkAuditProps(domainName, userList.toString(), "adssp.admin.policies.policy_config.aidv_user_blcoked", System.currentTimeMillis());
         jsonLog.put("STATUS", rb.getString("audit.action.user_unblocked"));
         LogForwarderAPI.getInstance().sendMessage(jsonLog);
      } catch (Exception var22) {
         var22.printStackTrace();
      }
   }

   public static void sendUnBlockedUserNotification(Long policyId, String loginName, String domainName, String technician, JSONObject request) {
      try {
         Hashtable keyPairValue = new Hashtable();
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, null));
         String ipAddress = request.optString("IP_ADDRESS", null);
         JSONObject result = CommonUtil.getHostDetails(request, ipAddress);
         keyPairValue.put("hostName", result.get("host"));
         keyPairValue.put("ipAddress", result.get("ip"));
         keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
         keyPairValue.put("technicianName", technician);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         ArrayList nIds = new ArrayList();
         nIds.add(37L);
         nIds.add(38L);
         nIds.add(39L);
         PolicyNotifications.sendNotification(domainName, loginName, policyId, nIds, keyPairValue);
         JSONObject jsonLog = AuditAPI.getInstance()
            .setAuditProps(
               loginName,
               domainName,
               System.currentTimeMillis(),
               "adssp.notification.actio.unblock_user",
               (String)result.get("ip"),
               (String)result.get("host"),
               "",
               "adssp.reports.audit_report.user_attempts.error.user_unblocked"
            );
         LogForwarderAPI.getInstance().sendMessage(jsonLog);
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in sendUnBlockedUserNotification: " + var11.getMessage());
      }
   }

   private static JSONArray getServerColumnList(String reportId) throws JSONException {
      JSONArray columnList = new JSONArray();

      for (int i = 0; i < BLOCKED_USER_COLUMNS.length; i++) {
         JSONObject columnObj = new JSONObject();
         columnObj.put("ATTRIB_ID", BLOCKED_USER_COLUMNS_ID[i]);
         columnObj.put("ATTRIB_DISP_NAME", BLOCKED_USER_COLUMNS_DISP[i]);
         columnObj.put("ATTRIB_COLUMN_NAME", BLOCKED_USER_COLUMNS[i]);
         columnObj.put("COLUMN_TYPE", BLOCKED_USER_FILTER_COLUMNS_TYPES[i]);
         columnObj.put("SHOW_SEARCH", Arrays.asList(BLOCKED_USER_SEARCH_COLUMNS).contains(BLOCKED_USER_COLUMNS[i]));
         columnObj.put("IS_FILTER_COLUMN", Arrays.asList(BLOCKED_USER_FILTER_COLUMNS).contains(BLOCKED_USER_COLUMNS[i]));
         columnObj.put("IS_SORTABLE", BLOCKED_USER_SORT_COLUMNS[i]);
         columnObj.put("IS_VISIBLE", BLOCKED_USER_VISIBLE_COLUMNS[i]);
         columnList.put(columnObj);
      }

      return columnList;
   }
}
