package com.manageengine.adssp.server.reports;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.db.api.QueryGeneratorFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.querygenerator.AuditQueryGenerator;
import com.manageengine.adssp.server.reports.util.AuditTimeUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AuditReportHandler {
   private static Logger logger = Logger.getLogger(AuditReportHandler.class.getName());

   public static JSONObject getAuditData(JSONObject requestObject, Boolean export) {
      JSONObject auditData = new JSONObject();

      try {
         String reportId = requestObject.optString("REPORT_ID", null);
         if (!StringUtil.isEmpty(reportId)) {
            String categoryType = getAuditCategoryType(reportId);
            JSONArray columnList = new JSONArray(
               ReportAttributeHandler.getInstance().getAllAvailableColumnListForReport(Integer.parseInt(reportId), requestObject.optString("DOMAIN_NAME"))
            );
            boolean ascending = requestObject.optBoolean("IS_ASCENDING", true);
            String sortColumn = "TIME";
            new JSONObject();
            JSONObject sortingProp;
            if (requestObject.has("SORT_COLUMN_ATTRIB_ID") && Integer.parseInt(requestObject.optString("SORT_COLUMN_ATTRIB_ID", null)) != -1) {
               sortColumn = requestObject.optString("SORT_COLUMN_ATTRIB_ID", null);
               sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_ID", sortColumn);
            } else {
               sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_COLUMN_NAME", sortColumn);
            }

            sortColumn = sortingProp.optString("ATTRIB_COLUMN_NAME", null);
            if (export && (sortColumn.equalsIgnoreCase("NO_OF_ATTEMPT") || sortColumn.equalsIgnoreCase("SENT_COUNT"))) {
               sortColumn = "TIME";
            }

            StringBuffer action = ReportUtil.getAuditName(reportId);
            String searchString = StringUtil.htmlUnescape(requestObject.optString("SEARCH_CRITERIA", null));
            int startIndex = requestObject.optInt("FROM_INDEX", 0) - 1;
            int numOfObjects = requestObject.optInt("RANGE", 25);
            String filters = requestObject.optString("FILTER_ARRAY");
            JSONObject queryInputParamsJSON = new JSONObject();
            queryInputParamsJSON.put("DONT_INHERIT_OUS", requestObject.optBoolean("DONT_INHERIT_OUS"));
            if (requestObject.has("DOMAIN_NAME") && requestObject.get("DOMAIN_NAME") != null && !"".equals(requestObject.get("DOMAIN_NAME"))) {
               queryInputParamsJSON.put("DOMAIN_NAME", requestObject.optString("DOMAIN_NAME", null));
               JSONArray ouArr = requestObject.has("OU_LIST") ? new JSONArray(requestObject.optString("OU_LIST", null)) : new JSONArray();
               if (ouArr != null && ouArr.length() > 0) {
                  queryInputParamsJSON.put("OULIST", ouArr);
               } else {
                  Long loginId = AuthUtil.getUserCredential().getLoginId();
                  HashMap<String, String> ouListMap = ReportHandler.getUserVsReportOUMapping(
                     loginId, requestObject.optInt("REPORT_ID"), requestObject.optString("DOMAIN_NAME")
                  );
                  queryInputParamsJSON.put("OULIST", ouListMap.values());
               }
            } else {
               String defaultDomainName = DomainHandler.getDefaultDomain(requestObject.optLong("ADMP_SESSION_LOGIN_ID"));
               requestObject.put("DOMAIN_NAME", defaultDomainName);
               JSONObject domainDetails = new JSONObject();
               ReportUtil.fillDomainDetails(requestObject, domainDetails);
               queryInputParamsJSON.put("DOMAIN_NAME", domainDetails.optString("DOMAIN_NAME", null));
               queryInputParamsJSON.put("OULIST", domainDetails.optJSONArray("OU_LIST"));
            }

            queryInputParamsJSON.put("REPORT_ID", reportId);
            queryInputParamsJSON.put("SORT_COLUMN", sortColumn);
            queryInputParamsJSON.put("SEARCH_STRING", searchString);
            queryInputParamsJSON.put("FILTER_ARRAY", filters);
            queryInputParamsJSON.put("ASCENDING", ascending);
            queryInputParamsJSON.put("EXPORT", export);
            queryInputParamsJSON.put("START_INDEX", startIndex);
            queryInputParamsJSON.put("END_INDEX", numOfObjects);
            if (action != null) {
               queryInputParamsJSON.put("AUDIT_TYPE", action);
            }

            AuditTimeUtil.getAuditPeriod(requestObject, queryInputParamsJSON);
            String countColumnName = !reportId.equals(String.valueOf(110)) && !reportId.equals(String.valueOf(119)) ? "NO_OF_ATTEMPT" : "SENT_COUNT";
            ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
            queryInputParamsJSON.put("COLUMN_LIST", columnList);
            AuditAPI.getInstance();
            auditData = AuditAPI.getAuditLogs(categoryType, queryInputParamsJSON, countColumnName, requestObject);
            columnList = ReportUtil.getReportsColumnListDetails(Integer.parseInt(reportId), requestObject);
            ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
            auditData.put("COLUMN_LIST", columnList);
            auditData.put("START_TIME", queryInputParamsJSON.optLong("FROM_TIME"));
            auditData.put("END_TIME", queryInputParamsJSON.optLong("TO_TIME"));
            auditData.put("SORT_COLUMN_ATTRIB_ID", sortingProp.optInt("ATTRIB_ID", 0));
            Long currentLoginId = AuthUtil.getUserCredential().getLoginId();
            requestObject.put(
               "addSSPDomain",
               ReportHandler.ADSSP_DOMAIN_AVAILABLE_REPORT_IDS.contains(requestObject.optInt("REPORT_ID")) && ADSSPRoleHandler.isADSSPUser(currentLoginId)
            );
            requestObject.put(
               "addLocalUserDomain",
               ReportHandler.LOCAL_USER_AVAILABLE_REPORT_IDS.contains(requestObject.optInt("REPORT_ID")) && ADSSPRoleHandler.isLocalUserPermissionEnabled()
            );
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, " Exception in getAuditData", (Throwable)var18);
      }

      return auditData;
   }

   public static void setSearchCriteriaInColumnList(String searchString, JSONArray columnList) throws JSONException {
      if (searchString != null && searchString.length() > 0) {
         String[] splittedStr = searchString.split(Pattern.quote("||"));

         for (String param : splittedStr) {
            String[] arr = param.split("=", 2);

            for (int i = 0; i < columnList.length(); i++) {
               JSONObject column = columnList.optJSONObject(i);
               if (column.optString("COLUMN_NAME").equalsIgnoreCase(arr[0])) {
                  column.put("SEARCH_STRING", arr[1]);
               }
            }
         }
      }
   }

   public static JSONObject getAuditData(String reportId, JSONObject props) {
      JSONObject resultHash = new JSONObject();

      try {
         StringBuffer action = ReportUtil.getAuditName(reportId);
         String filter = AuditMgmtUtil.getInstance().getDefAuditFilter(reportId);
         props.put("SORT_COLUMN", "TIME");
         props.put("SEARCH_STRING", "");
         props.put("ASCENDING", false);
         if (filter != null) {
            props.put("FILTER", filter);
         }

         if (action != null) {
            props.put("AUDIT_TYPE", action);
         }

         if (props.has("OU_LIST") && props.get("OU_LIST") != null) {
            props.put("OULIST", props.get("OU_LIST"));
         }

         String categoryType = getAuditCategoryType(reportId);
         String countColumn = categoryType.equalsIgnoreCase("NOTIFICATION") ? "SENT_COUNT" : "NO_OF_ATTEMPT";
         boolean isMFAAuditCategoryReport = "MFA_USAGE".equalsIgnoreCase(categoryType)
            || "BACKUP_CODE_USAGE".equalsIgnoreCase(categoryType)
            || "MFA_ENROLLMENT".equalsIgnoreCase(categoryType);
         JSONArray columnList = isMFAAuditCategoryReport
            ? new JSONArray(ReportAttributeHandler.getInstance().getAllAvailableColumnListForReport(Integer.parseInt(reportId), props.optString("DOMAIN_NAME")))
            : ReportUtil.getReportsColumnListDetails(Integer.parseInt(reportId), props);
         props.put("COLUMN_LIST", columnList);
         AuditAPI.getInstance();
         resultHash = AuditAPI.getAuditLogs(categoryType, props, countColumn);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getAuditData ::", (Throwable)var9);
      }

      return resultHash;
   }

   public static JSONArray getPreviousAttempts(Properties moreRowProps, String reportType, JSONObject requestObject) {
      Connection connection = null;
      ResultSet rs = null;
      JSONArray previousAttemptsArray = new JSONArray();
      PreparedStatement pstmt = null;

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         new QueryGeneratorFactory();
         AuditQueryGenerator qgObj = QueryGeneratorFactory.getInstance();
         String preAtmtQry = qgObj.getPreviousAttemptQuery(reportType);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         pstmt = connection.prepareStatement(preAtmtQry);
         if ("USER_ATTEMPTS".equalsIgnoreCase(reportType)) {
            pstmt.setString(1, String.valueOf(moreRowProps.get("AUDIT_TYPE")));
            pstmt.setString(2, String.valueOf(moreRowProps.get("LOGIN_NAME")).toLowerCase());
            pstmt.setString(3, String.valueOf(moreRowProps.get("DOMAIN_NAME")));
            pstmt.setString(4, String.valueOf(moreRowProps.get("HOST")));
            pstmt.setString(5, String.valueOf(moreRowProps.get("IP")));
            pstmt.setString(6, String.valueOf(moreRowProps.get("POLICY_NAME")));
            pstmt.setString(7, String.valueOf(moreRowProps.get("CA_RULE_NAME")));
         } else if (reportType.equalsIgnoreCase("NOTIFICATION")) {
            pstmt.setString(1, String.valueOf(moreRowProps.get("ACTION_NAME")));
            pstmt.setString(2, String.valueOf(moreRowProps.get("NOTIFICATION_TYPE")));
            pstmt.setString(3, String.valueOf(moreRowProps.get("NAME")));
            pstmt.setString(4, String.valueOf(moreRowProps.get("SCHEDULE_NAME")));
            pstmt.setString(5, String.valueOf(moreRowProps.get("NOTIFICATION_CATEGORY")));
         } else if ("MFA_ENROLLMENT".equalsIgnoreCase(reportType) || "MFA_USAGE".equalsIgnoreCase(reportType)) {
            int index = 1;
            String authConfigName = (String)moreRowProps.get("AUTHENTICATOR_CONFIG_NAME");
            pstmt.setString(index++, String.valueOf(moreRowProps.get("NAME")));
            pstmt.setString(
               index++,
               !authConfigName.contains("Custom TOTP") && !authConfigName.contains("Custom SAML")
                  ? authConfigName
                  : authConfigName.substring(authConfigName.indexOf("-") + 1).trim()
            );
            pstmt.setString(index++, String.valueOf(moreRowProps.get("ACCESS_MODE_DISPLAY_NAME")));
            pstmt.setString(index++, String.valueOf(moreRowProps.get("ACCESS_HOST_NAME")));
            pstmt.setString(index++, String.valueOf(moreRowProps.get("MODULE_DISPLAY_NAME")));
            pstmt.setString(index++, String.valueOf(moreRowProps.get("ACCESS_IP")));
         } else if ("APPLICATION_ACCESS".equalsIgnoreCase(reportType)) {
            pstmt.setString(1, String.valueOf(moreRowProps.get("NAME")));
            pstmt.setString(2, String.valueOf(moreRowProps.get("POLICY_NAME")));
            pstmt.setString(3, String.valueOf(moreRowProps.get("APPLICATION_NAME")));
            pstmt.setString(4, String.valueOf(moreRowProps.get("MODULE")));
            pstmt.setString(5, String.valueOf(moreRowProps.get("HOST")));
            pstmt.setBoolean(6, (Boolean)moreRowProps.get("IS_IDP_INITIATED"));
            pstmt.setString(7, String.valueOf(moreRowProps.get("IP")));
         } else if ("USER_PROVISIONING".equalsIgnoreCase(reportType)) {
            pstmt.setString(1, String.valueOf(moreRowProps.get("NAME")));
            pstmt.setString(2, String.valueOf(moreRowProps.get("POLICY_NAME")));
            pstmt.setString(3, String.valueOf(moreRowProps.get("APPLICATION_NAME")));
            pstmt.setString(4, String.valueOf(moreRowProps.get("HOST")));
            pstmt.setString(5, String.valueOf(moreRowProps.get("IP")));
         } else {
            pstmt.setString(1, String.valueOf(moreRowProps.get("AUDIT_TYPE")));
            pstmt.setInt(2, Integer.parseInt(String.valueOf(moreRowProps.get("LOGIN_ID"))));
            pstmt.setInt(3, Integer.parseInt(String.valueOf(moreRowProps.get("USER_ID"))));
            pstmt.setString(4, String.valueOf(moreRowProps.get("HOST")));
            pstmt.setString(5, String.valueOf(moreRowProps.get("IP")));
         }

         rs = pstmt.executeQuery();
         String statusInt = "";
         String status = "";
         int i = 0;

         while (rs.next()) {
            JSONObject element = new JSONObject();
            element.put("TIME", TimeZoneUtil.getTimeInCustomFormat(rs.getLong("TIME"), requestObject));
            if (StringUtil.isEmpty(rs.getString("ERROR_MESSAGE"))) {
               status = "adssp.common.text.success";
               if (reportType.equalsIgnoreCase("NOTIFICATION") || !reportType.equalsIgnoreCase("NOTIFICATION") && rs.getString("STATUS").equals("0")) {
                  status = "adssp.common.text.failed";
               }

               if ((reportType.equalsIgnoreCase("APPLICATION_ACCESS") || reportType.equalsIgnoreCase("USER_PROVISIONING")) && !rs.getBoolean("STATUS")) {
                  status = "adssp.common.text.failed";
               }

               element.put("ERROR_MESSAGE", status);
            } else {
               status = rs.getString("ERROR_MESSAGE");
               if (status.equalsIgnoreCase("adssp.login.common.error.no_such_account_for_choosen_domain")) {
                  status = "adssp.login.error.invalid_user";
               }

               if (!status.equals("adssp.common.text.success")
                  && !status.equals("adssp.common.text.failed")
                  && !status.equals("ads.push_notification.pn_sent_success_txt")) {
                  status = rb.getString(status);
               }

               element.put("ERROR_MESSAGE", status);
            }

            if (reportType.equalsIgnoreCase("APPLICATION_ACCESS") || reportType.equalsIgnoreCase("USER_PROVISIONING")) {
               statusInt = rs.getBoolean("STATUS") ? "1" : "0";
               element.put("STATUS", statusInt);
            } else if (!reportType.equalsIgnoreCase("NOTIFICATION")) {
               element.put("STATUS", rs.getString("STATUS"));
            } else {
               statusInt = "0";
               if (status.equals("adssp.common.text.success") || status.equals("ads.push_notification.pn_sent_success_txt")) {
                  statusInt = "1";
               }

               element.put("STATUS", statusInt);
               element.put("NOTIFICATION_SENT_TO", rs.getObject("NOTIFICATION_SENT_TO") != null ? rs.getString("NOTIFICATION_SENT_TO") : "-");
            }

            element.put("S_NO", i + 1);
            previousAttemptsArray.put(i++, element);
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in getPreviousAttempts ::", (Throwable)var18);
      } finally {
         DBUtil.closeQuietly(connection, rs, pstmt);
      }

      return previousAttemptsArray;
   }

   private static String[] getListOfColumnDispNames(String reportId) {
      String[] USER_ATTEMPTS_UI_COLUMNS_DISP = new String[]{
         "adssp.reports.common.text.audit_login_name",
         "adssp.reports.common.text.time",
         "adssp.reports.common.text.audit_from_adress",
         "adssp.common.text.domain_name",
         "adssp.reports.audit_report.total_attempt",
         "adssp.common.text.type",
         "adssp.reports.common.text.status"
      };
      String[] NOTIFY_UI_COLUMNS_DISP = new String[]{
         "adssp.reports.common.text.audit_login_name",
         "adssp.reports.common.text.audit_sent_on",
         "adssp.reports.audit_rep.column.action_name",
         "adssp.reports.audit_rep.column.notify_type",
         "adssp.common.text.domain_name",
         "adssp.reports.notify_audit_rep.column.count",
         "adssp.common.text.delivery_status"
      };
      return reportId.equals("111") ? USER_ATTEMPTS_UI_COLUMNS_DISP : NOTIFY_UI_COLUMNS_DISP;
   }

   public static String getAuditCategoryType(String reportId) {
      if (reportId.equals("111")) {
         return "USER_ATTEMPTS";
      } else if (reportId.equals("110") || reportId.equals("119")) {
         return "NOTIFICATION";
      } else if (reportId.equals("130")) {
         return "MFA_ENROLLMENT";
      } else if (reportId.equals("131") || reportId.equals("132") || reportId.equals("133") || reportId.equals("118")) {
         return "MFA_USAGE";
      } else if (reportId.equals("134")) {
         return "BACKUP_CODE_USAGE";
      } else if (reportId.equals(String.valueOf(113))) {
         return "APPLICATION_ACCESS";
      } else if (reportId.equals(String.valueOf(114))) {
         return "USER_PROVISIONING";
      } else {
         return reportId.equals("120") ? "BLOCKED_USERS_HISTORY" : "SSP_ACTION";
      }
   }

   public static String generateReportQuery(long filterAsBit, long[] filters, String[] actions, String criteria) {
      String squery = "";

      for (int i = 0; i < filters.length; i++) {
         if (ReportUtil.isFilterEnabled(filters[i], filterAsBit)) {
            if (filters[i] == 4194304L) {
               if (ReportUtil.isFilterEnabled(8388608L, filterAsBit) && ReportUtil.isFilterEnabled(16777216L, filterAsBit)) {
                  squery = squery + criteria + "'" + actions[i] + "',";
                  squery = squery + criteria + "'" + actions[++i] + "',";
               } else if (ReportUtil.isFilterEnabled(8388608L, filterAsBit)) {
                  squery = squery + criteria + "'" + actions[i] + "',";
               } else if (ReportUtil.isFilterEnabled(16777216L, filterAsBit)) {
                  squery = squery + criteria + "'" + actions[++i] + "',";
               }
            } else {
               squery = squery + criteria + "'" + actions[i] + "',";
            }
         }
      }

      return squery;
   }
}
