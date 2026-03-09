package com.adventnet.sym.adsm.common.webclient.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.webclient.reports.ReportBean;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.reports.AuditMgmtUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class ExportAuditUtil {
   private static HashMap<String, String[]> reportIdVsActions = new HashMap<>();

   public static ArrayList getAuditLogs(Boolean export, ReportBean bean, HttpServletRequest request) {
      ArrayList list = new ArrayList();
      new ArrayList();
      long auditCount = 0L;

      try {
         String reportId = request.getParameter("reportId");
         Hashtable inputHash = new Hashtable();
         if (bean != null) {
            Integer beanReportId = (Integer)bean.get("reportId");
            Integer beanPreviousReportId = (Integer)bean.get("previousReportId");
            String isInit = request.getParameter("isInit");
            if ("true".equalsIgnoreCase(isInit)) {
               bean.set("domainList", new ArrayList());
            }

            if (beanReportId != null && !beanReportId.equals(beanPreviousReportId)) {
               bean.set("domainOUList", new Hashtable());
               bean.set("domains", new String[0]);
            }

            Hashtable domainDetails = new Hashtable();
            ADSSPReportUtil.fillDomainDetails(request, bean, domainDetails);
            bean.set("previousReportId", beanReportId);
            inputHash.put("DOMAIN_NAME", domainDetails.get("DOMAIN_NAME"));
            inputHash.put("OULIST", domainDetails.get("OU_LIST"));
         } else if (!"111".equals(reportId)) {
            inputHash.put("DOMAIN_NAME", request.getParameter("domainName"));
         }

         StringBuffer action = getAuditName(reportId);
         String startIndexStr = request.getParameter("FROM_INDEX");
         String numOfObjectsStr = request.getParameter("RANGE");
         String ascending = request.getParameter("ascending");
         String sortColumn = request.getParameter("sortColumn");
         String search = StrUtil.htmlUnescape(request.getParameter("search"));
         String searchString = "";
         if (search != null && !search.equals("")) {
            searchString = search.substring(search.indexOf("(") + 1, search.lastIndexOf(")"));
         }

         int startIndex = 0;
         int numOfObjects = 25;
         if (startIndexStr != null) {
            startIndex = Integer.parseInt(startIndexStr) - 1;
         }

         if (numOfObjectsStr != null) {
            numOfObjects = Integer.parseInt(numOfObjectsStr);
         }

         if (sortColumn == null) {
            sortColumn = "TIME";
         }

         ascending = "false".equalsIgnoreCase(ascending) ? "true" : "false";
         String filter = request.getParameter("filter");
         if ((reportId.equals("111") || reportId.equals("106")) && request.getParameter("filterIds") != null && !request.getParameter("filterIds").equals("")) {
            Long filterValue = 0L;
            String filterIds = request.getParameter("filterIds");
            String[] filterIdsArr = filterIds.split(",");

            for (int i = 0; i < filterIdsArr.length; i++) {
               filterValue = filterValue + Long.parseLong(filterIdsArr[i]);
            }

            filter = filterValue.toString();
         }

         if (filter == null) {
            filter = AuditMgmtUtil.getInstance().getDefAuditFilter(reportId);
         }

         inputHash.put("REPORT_ID", reportId);
         inputHash.put("SORT_COLUMN", sortColumn);
         inputHash.put("SEARCH_STRING", searchString);
         inputHash.put("FILTER", filter);
         inputHash.put("ASCENDING", Boolean.valueOf(ascending));
         inputHash.put("EXPORT", export);
         inputHash.put("START_INDEX", startIndex);
         inputHash.put("END_INDEX", numOfObjects);
         inputHash.putAll(AuditTimeUtil.getAuditPeriod(request));
         if (action != null) {
            inputHash.put("AUDIT_TYPE", action);
         }

         String[] queryCols = getQueryCols(reportId);
         String[] attrList = getAttributeList(reportId);
         String[] colList = getColumnList(reportId);
         String categoryType = reportId.equals("111") ? "USER_ATTEMPTS" : (reportId.equals("110") ? "NOTIFICATION" : "SSP_ACTION");
         String noOfTimesPerObj = reportId.equals("110") ? "SENT_COUNT" : "NO_OF_ATTEMPT";
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         AuditAPI.getInstance();
         JSONObject resultHash = AuditAPI.getAuditLogs(categoryType, new JSONObject(inputHash), noOfTimesPerObj, requestObj);
         if (resultHash != null && !resultHash.isEmpty()) {
            list = (ArrayList)resultHash.opt("RESULTLIST");
            if (!export) {
               auditCount = (Long)resultHash.opt("TOTALCOUNT");
            }
         }

         request.setAttribute("attributeList", attrList);
         request.setAttribute("columnList", colList);
         request.setAttribute("filter", filter);
         request.setAttribute("ascending", ascending);
         request.setAttribute("auditRecordCount", auditCount);
         request.setAttribute("searchString", searchString);
         request.setAttribute("sortColumn", sortColumn);
         request.setAttribute("domainName", (String)inputHash.get("DOMAIN_NAME"));
      } catch (Exception var26) {
         var26.printStackTrace();
      }

      return list;
   }

   public static ArrayList getAuditLogs(String reportId, Hashtable props) {
      ArrayList list = new ArrayList();

      try {
         StringBuffer action = getAuditName(reportId);
         String filter = AuditMgmtUtil.getInstance().getDefAuditFilter(reportId);
         if (filter != null) {
            props.put("FILTER", filter);
         }

         if (action != null) {
            props.put("AUDIT_TYPE", action);
         }

         if (props.get("OU_LIST") != null) {
            props.put("OULIST", props.get("OU_LIST"));
         }

         String[] queryCols = getQueryCols(reportId);
         String categoryType = reportId.equals("111") ? "USER_ATTEMPTS" : (reportId.equals("110") ? "NOTIFICATION" : "SSP_ACTION");
         String noOfTimesPerObj = reportId.equals("110") ? "SENT_COUNT" : "NO_OF_ATTEMPT";
         AuditAPI.getInstance();
         JSONObject resultHash = AuditAPI.getAuditLogs(categoryType, new JSONObject(props), noOfTimesPerObj);
         if (resultHash != null && !resultHash.isEmpty()) {
            list = (ArrayList)resultHash.get("RESULTLIST");
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return list;
   }

   public static String[] getAttributeList(String reportId) {
      if (AuditMgmtUtil.NOTIFY_REPORT_IDS.contains(reportId)) {
         return AuditMgmtUtil.NOTIFY_UI_COLUMNS;
      } else if (AuditMgmtUtil.RPUA_REPORT_IDS.contains(reportId)) {
         return AuditMgmtUtil.RP_UI_COLUMNS;
      } else if (AuditMgmtUtil.ID_VERIFICATION_REPORT_IDS.contains(reportId)) {
         return AuditMgmtUtil.ID_VERIFICATION_UI_COLUMNS;
      } else {
         return AuditMgmtUtil.CHANGE_PWD_IDS.contains(reportId) ? AuditMgmtUtil.CP_UI_COLUMNS : AuditMgmtUtil.MISC_UI_COLUMNS;
      }
   }

   public static String[] getColumnList(String reportId) {
      if (AuditMgmtUtil.NOTIFY_REPORT_IDS.contains(reportId)) {
         return AuditMgmtUtil.NOTIFY_UI_COLUMNS_DISP;
      } else if (AuditMgmtUtil.RPUA_REPORT_IDS.contains(reportId)) {
         return AuditMgmtUtil.RP_UI_COLUMNS_DISP;
      } else if (AuditMgmtUtil.ID_VERIFICATION_REPORT_IDS.contains(reportId)) {
         return AuditMgmtUtil.ID_VERIFICATION_UI_COLUMNS_DISP;
      } else {
         return AuditMgmtUtil.CHANGE_PWD_IDS.contains(reportId) ? AuditMgmtUtil.CP_UI_COLUMNS_DISP : AuditMgmtUtil.MISC_UI_COLUMNS_DISP;
      }
   }

   public static StringBuffer getAuditName(String reportId) {
      StringBuffer action = new StringBuffer();

      try {
         if (reportId.equals("101")) {
            action.append("'audit.action.reset_pwd'");
         } else if (reportId.equals("102")) {
            action.append("'audit.action.unlocked'");
         } else if (reportId.equals("103")) {
            action.append("'audit.action.self_update'");
         } else if (reportId.equals("106")) {
            String[] reportActions = reportIdVsActions.get(reportId);

            for (String actionName : reportActions) {
               action.append(actionName);
            }
         } else if (reportId.equals("108")) {
            action.append("'audit.action.change_pwd',");
            action.append("'adssp.audit.change_pwd.umcp'");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return action;
   }

   public static void setBlockedUsers(
      HttpServletRequest request, Long policyId, String domainName, int startIndex, int numOfObjects, String ascending, String sortColumn, String searchString
   ) {
      Connection connection = null;
      DataSet dataSet = null;

      try {
         ArrayList blockUserslist = new ArrayList();
         String sortTable = "AaaLogin";
         if (sortColumn == null) {
            sortColumn = "NAME";
         }

         if (ascending == null) {
            ascending = "true";
         }

         String userTN = com.adventnet.sym.adsm.common.server.util.CommonUtil.getDomainUserTableName(domainName);
         Criteria policyIdCrit = new Criteria(Column.getColumn("SSPBlocking", "POLICY_ID"), policyId, 0);
         DataObject sspBlockObj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get("SSPBlocking", policyIdCrit);
         Long blockDuration = 0L;
         if (!sspBlockObj.isEmpty()) {
            Row blockingRow = sspBlockObj.getFirstRow("SSPBlocking");
            blockDuration = (Long)blockingRow.get("BLOCKING_DURATION");
         }

         Long currentTime = System.currentTimeMillis();
         Long unblockTime = currentTime - blockDuration * 60L * 1000L;
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2);
         Join join1 = new Join(new Table("AaaLogin"), new Table(userTN), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "BLOCKING_STATUS"), 1, 0));
         crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "INVALID_ANS_TIME"), unblockTime, 5));
         if (searchString != null && !searchString.equals("")) {
            crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), "*" + searchString + "*", 2));
         }

         selectQuery.addJoin(join);
         selectQuery.addJoin(join1);
         selectQuery.setCriteria(crit);
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "BLOCKING_STATUS"));
         selectQuery.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "INVALID_ANS_TIME"));
         selectQuery.addSelectColumn(Column.getColumn(userTN, "DN_STRING"));
         selectQuery.addSelectColumn(Column.getColumn(userTN, "OBJECT_GUID"));
         selectQuery.addSelectColumn(Column.getColumn(userTN, "PRIMARY_GROUP_ID"));
         if (sortColumn.equalsIgnoreCase("INVALID_ANS_TIME")) {
            sortTable = "SSPUserPropertyMap";
         }

         selectQuery.addSortColumn(new SortColumn(Column.getColumn(sortTable, sortColumn), Boolean.valueOf(ascending)));
         selectQuery.setRange(new Range(startIndex, numOfObjects));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            String userDN = ((String)dataSet.getValue("DN_STRING")).toLowerCase();
            String userGuid = dataSet.getString("OBJECT_GUID");
            String primaryGroupId = dataSet.getString("PRIMARY_GROUP_ID");
            ArrayList groupsDN = GroupUtil.getAllGroupsOfUser(domainName, userGuid, primaryGroupId);
            Hashtable hash = PolicyHandler.checkUserPermission(domainName, userDN, groupsDN);
            if ((Boolean)hash.get("status") && ((Long)hash.get("policyId")).equals(policyId)) {
               Hashtable blockUsersDetails = new Hashtable();
               blockUsersDetails.put("NAME", (String)dataSet.getValue("NAME"));
               blockUsersDetails.put("INVALID_ANS_TIME", dataSet.getValue("INVALID_ANS_TIME"));
               blockUserslist.add(blockUsersDetails);
            }
         }

         Integer count = getBlockUserCount(crit);
         request.setAttribute("BLOCK_DURATION", new Long(blockDuration));
         request.setAttribute("LIST", blockUserslist);
         request.setAttribute("COUNT", count);
      } catch (Exception var41) {
         var41.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var40) {
            var40.printStackTrace();
         }

         try {
            if (dataSet != null) {
               dataSet.close();
            }
         } catch (SQLException var39) {
            var39.printStackTrace();
         }
      }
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

   public static String[] getQueryCols(String reportId) {
      return reportId.equals("111")
         ? AuditMgmtUtil.USER_ATTEMPTS_QUERY_COLUMNS
         : (reportId.equals("110") ? AuditMgmtUtil.NOTIFY_AUDIT_QUERY_COLUMNS : AuditMgmtUtil.AUDIT_QUERY_COLUMNS);
   }

   static {
      String[] actions = new String[]{
         "'audit.action.verification_code',",
         "'audit.action.authenticator_code',",
         "'audit.action.ms_authenticator_code',",
         "'audit.action.yk_authenticator_code',",
         "'audit.action.rsa_authentication',",
         "'audit.action.radius_authentication',",
         "'audit.action.security_ques',",
         "'audit.action.mobile_app_auth.push',",
         "'audit.action.mobile_app_auth.finger_print',",
         "'audit.action.mobile_app_auth.qr_code',",
         "'audit.action.mobile_app_auth.totp',",
         "'audit.action.saml_idp_authentication',",
         "'audit.action.ad_security_ques',"
      };
      reportIdVsActions.put("106", actions);
   }
}
