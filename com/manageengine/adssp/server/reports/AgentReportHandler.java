package com.manageengine.adssp.server.reports;

import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class AgentReportHandler {
   private static final Logger LOGGER = Logger.getLogger(AuditReportHandler.class.getName());

   public static JSONObject getAgentReportData(JSONObject requestObject, boolean export) {
      JSONObject agentReportData = new JSONObject();

      try {
         JSONObject reportDet = new JSONObject();
         String reportId = requestObject.optString("REPORT_ID");
         String filters = requestObject.optString("FILTER_ARRAY", "");
         String domainName = requestObject.optString("DOMAIN_NAME");
         Boolean isWorkgroupDomain = CommonUtil.isLocalUserDomain(domainName);
         Long loginId = (Long)requestObject.opt("ADMP_SESSION_LOGIN_ID");
         JSONArray columnList = ReportUtil.getReportsColumnListDetails(Integer.valueOf(reportId), requestObject);
         JSONObject domainDetails = new JSONObject();
         boolean isLocalUserPermitted = ADSSPRoleHandler.isLocalUserPermissionEnabled();
         if (isLocalUserPermitted) {
            requestObject.put("addLocalUserDomain", Integer.parseInt(reportId) != 402);
         }

         if (StringUtil.isEmpty(domainName) || CommonUtil.isADDomain(domainName) || !ADSSPRoleHandler.isADSSPUser(loginId) && !isWorkgroupDomain) {
            ReportUtil.fillDomainDetails(requestObject, domainDetails);
            domainName = (String)domainDetails.get("DOMAIN_NAME");
         }

         JSONArray ouArray = domainDetails.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         boolean inheritChildOUs = !requestObject.has("DONT_INHERIT_OUS") || !requestObject.optBoolean("DONT_INHERIT_OUS");
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         reportDet.put("INHERIT_CHILD_OUS", inheritChildOUs);
         reportDet.put("REPORT_ID", reportId);
         reportDet.put("SELECTED_OUS", ouList);
         reportDet.put("DOMAIN_NAME", domainName);
         String sortColumn = isWorkgroupDomain ? "COMPUTER_NAME" : "NAME";
         new JSONObject();
         JSONObject sortingProp;
         if (requestObject.has("SORT_COLUMN_ATTRIB_ID") && Integer.parseInt(requestObject.getString("SORT_COLUMN_ATTRIB_ID")) != -1) {
            sortColumn = requestObject.getString("SORT_COLUMN_ATTRIB_ID");
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_ID", sortColumn);
         } else {
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_COLUMN_NAME", sortColumn);
         }

         sortColumn = sortingProp.optString("ATTRIB_COLUMN_NAME", "NAME");
         reportDet.put("SORT_COLUMN", sortColumn);
         reportDet.put("ASCENDING", requestObject.optBoolean("IS_ASCENDING", true));
         String searchString = requestObject.optString("SEARCH_CRITERIA", "");
         if (!StringUtil.isEmpty(searchString)) {
            JSONObject searchJSON = ReportHandler.getSearchCriteriaAsJSON(columnList, searchString);
            if (isWorkgroupDomain && searchJSON.has("COMPUTER_NAME")) {
               searchJSON.put("NAME", searchJSON.optString("COMPUTER_NAME"));
               searchJSON.remove("COMPUTER_NAME");
            }

            reportDet.put("SEARCH_STRING", searchJSON.toString());
         } else {
            reportDet.put("SEARCH_STRING", searchString);
         }

         if (!StringUtil.isEmpty(filters)) {
            reportDet.put("FILTER_ARRAY", filters);
         }

         if (requestObject.has("OS") && !StringUtil.isEmpty(requestObject.getString("OS")) && new JSONArray(requestObject.optString("OS")).length() > 0) {
            reportDet.put("OS", requestObject.optString("OS"));
         }

         int startIndex = requestObject.optInt("FROM_INDEX", 0) - 1;
         int numOfObjects = requestObject.optInt("RANGE", 25);
         reportDet.put("START_COUNT", startIndex);
         reportDet.put("RECORDS_PER_PAGE", numOfObjects);
         String computersType = null;
         if (401 == Integer.valueOf(reportId)) {
            computersType = "INSTALLED".toUpperCase();
         } else if (402 == Integer.valueOf(reportId)) {
            computersType = "ERROR".toUpperCase();
         }

         int totalCount = LogonAgentInstallationHandler.getComputersCount(domainName, computersType, reportDet, isWorkgroupDomain);
         ArrayList computerDetails = new ArrayList();
         if (totalCount > 0) {
            computerDetails = LogonAgentInstallationHandler.getComputers(domainName, computersType, reportDet, export, isWorkgroupDomain);
         } else {
            totalCount = 0;
         }

         ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
         agentReportData.put("TOTALCOUNT", totalCount);
         agentReportData.put("SEARCH_CRITERIA", requestObject.optString("SEARCH_CRITERIA", ""));
         agentReportData.put("SORT_COLUMN_ATTRIB_ID", Integer.parseInt(sortingProp.optString("ATTRIB_ID")));
         agentReportData.putOpt("RESULTLIST", computerDetails);
         agentReportData.put("COLUMN_LIST", columnList);
         agentReportData.put("OS_TYPES", LogonAgentInstallationHandler.getOSTypes(true, isWorkgroupDomain));
         agentReportData.put("OS_FILTER", reportDet.has("OS") ? new JSONArray(requestObject.getString("OS")) : new JSONArray());
         agentReportData.put("COMPUTER_TYPE", computersType);
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception in getAgentReportData method :: ", (Throwable)var23);
      }

      return agentReportData;
   }

   public static JSONObject getAgentAuditData(String reportId, JSONObject reportObject) {
      new ArrayList();
      JSONObject resultObject = new JSONObject();

      try {
         if (reportObject.has("OU_LIST") && reportObject.get("OU_LIST") != null) {
            reportObject.put("SELECTED_OUS", reportObject.get("OU_LIST"));
         }

         reportObject.put("SORT_COLUMN", "NAME");
         reportObject.put("ASCENDING", false);
         reportObject.put("SEARCH_STRING", "");
         String computersType = null;
         if (401 == Integer.valueOf(reportId)) {
            computersType = "INSTALLED".toUpperCase();
         } else if (402 == Integer.valueOf(reportId)) {
            computersType = "ERROR".toUpperCase();
         }

         ArrayList computerLists = LogonAgentInstallationHandler.getComputers(reportObject.optString("DOMAIN_NAME"), computersType, reportObject, true);
         resultObject.putOpt("RESULTLIST", computerLists);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getAgentAuditData method :: ", (Throwable)var5);
      }

      return resultObject;
   }
}
