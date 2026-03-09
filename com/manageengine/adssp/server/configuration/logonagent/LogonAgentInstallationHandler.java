package com.manageengine.adssp.server.configuration.logonagent;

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
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.GinaReportUtil;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.reports.AgentReportHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.dataprovider.ReportDataProvider;
import com.manageengine.adssp.server.reports.export.ReportExportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.sql.Connection;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

public class LogonAgentInstallationHandler {
   public static final Logger LOGGER = Logger.getLogger(LogonAgentInstallationHandler.class.getName());

   public static SelectQuery getComputersSelectQuery(String tableName, String computersType, JSONObject requestObject) throws Exception {
      return getComputersSelectQuery(tableName, computersType, requestObject, false);
   }

   public static SelectQuery getComputersSelectQuery(String tableName, String computersType, JSONObject requestObject, Boolean isWorkgroupDomain) throws Exception {
      SelectQuery computersQuery = new SelectQueryImpl(Table.getTable(tableName));
      Criteria computersCriteria = getComputersCriteria(computersType);
      Criteria searchCriteria = getSearchCriteria(tableName, requestObject);
      computersCriteria = isWorkgroupDomain
         ? computersCriteria.and(new Criteria(Column.getColumn("AgentComputerDetails", "WORKGROUP_NAME"), null, 1))
         : computersCriteria;
      if (searchCriteria != null) {
         if (computersCriteria != null) {
            computersCriteria = computersCriteria.and(searchCriteria);
         } else {
            computersCriteria = searchCriteria;
         }
      }

      if (requestObject.has("FILTER_ARRAY") && !StringUtil.isEmpty(requestObject.optString("FILTER_ARRAY", ""))) {
         String filters = requestObject.optString("FILTER_ARRAY");
         JSONArray filterArray = new JSONArray(new JSONTokener(filters));
         if (!filterArray.isEmpty()) {
            computersCriteria = computersCriteria.and(ReportUtil.getFilterCriteria(filterArray, requestObject));
         }
      }

      if (requestObject.has("SELECTED_OUS")) {
         JSONArray ousArray = requestObject.optJSONArray("SELECTED_OUS");
         boolean inheritChildOus = requestObject.optBoolean("INHERIT_CHILD_OUS", true);
         Criteria ousCriteria = OUUtil.getOUCriteria(tableName, ousArray, inheritChildOus);
         if (ousCriteria != null) {
            if (computersCriteria != null) {
               computersCriteria = computersCriteria.and(ousCriteria);
            } else {
               computersCriteria = ousCriteria;
            }
         }
      }

      try {
         JSONArray selectedObjectGuids = requestObject.optJSONArray("SELECTED_GUIDS");
         if (selectedObjectGuids != null && selectedObjectGuids.length() > 0) {
            Criteria guidCriteria = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), CommonUtil.jsonArrayToArrayList(selectedObjectGuids).toArray(), 8);
            if (computersCriteria != null) {
               computersCriteria = computersCriteria.and(guidCriteria);
            } else {
               computersCriteria = guidCriteria;
            }
         }

         if (requestObject.has("SESSION")) {
            HttpSession session = (HttpSession)requestObject.get("SESSION");
            ArrayList importedComputers = (ArrayList)session.getAttribute("GINA_IMPORTED_COMPUTERS");
            if (importedComputers != null && importedComputers.size() > 0) {
               Criteria guidCriteria = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), importedComputers.toArray(), 8);
               if (computersCriteria != null) {
                  computersCriteria = computersCriteria.and(guidCriteria);
               } else {
                  computersCriteria = guidCriteria;
               }
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "::Exception in getComputersSelectQuery::", (Throwable)var11);
      }

      if (computersCriteria != null) {
         computersQuery.setCriteria(computersCriteria);
      }

      if (!isWorkgroupDomain) {
         Join join = new Join(
            tableName,
            "AgentComputerDetails",
            new String[]{"OBJECT_GUID"},
            new String[]{"OBJECT_GUID"},
            LogonAgentConstants.COMPUTERS_TYPE_VS_JOIN_TYPE.get(LogonAgentConstants.COMPUTERS_TYPE.indexOf(computersType))
         );
         computersQuery.addJoin(join);
      }

      return computersQuery;
   }

   public static int getComputersCount(String domainName, String computersType, JSONObject requestObject) {
      return getComputersCount(domainName, computersType, requestObject, false);
   }

   public static int getComputersCount(String domainName, String computersType, JSONObject requestObject, Boolean isWorkgroupDomain) {
      int count = 0;

      try {
         String tableName = isWorkgroupDomain ? "AgentComputerDetails" : DomainUtil.getDomainComputerTableName(domainName);
         SelectQuery computersQuery = getComputersSelectQuery(tableName, computersType, requestObject, isWorkgroupDomain);
         if (isWorkgroupDomain) {
            computersQuery.addJoin(new Join(new Table(tableName), new Table("SSPGinaOsList"), new String[]{"OS_ID"}, new String[]{"OS_ID"}, 2));
         }

         computersQuery.addSelectColumn(Column.getColumn(null, "*"));
         count = CommonUtil.getPersistenceLite().get(computersQuery).size(tableName);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "::Exception in getComputersCount::", (Throwable)var7);
      }

      LOGGER.log(Level.INFO, " Size : " + count);
      return count;
   }

   public static int getComputersCount(String computerType) {
      return DBUtil.getRowsCount("AgentComputerDetails", getComputersCriteria(computerType));
   }

   public static ArrayList getComputers(String domainName, String computersType, JSONObject requestObject, Boolean isExport) {
      return getComputers(domainName, computersType, requestObject, isExport, false);
   }

   public static ArrayList getComputers(String domainName, String computersType, JSONObject requestObject, Boolean isExport, Boolean isWorkgroupDomain) {
      ArrayList computersDetail = new ArrayList();
      RelationalAPI relationalAPI = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String tableName = isWorkgroupDomain ? "AgentComputerDetails" : DomainUtil.getDomainComputerTableName(domainName);
         SelectQuery computersQuery = getComputersSelectQuery(tableName, computersType, requestObject, isWorkgroupDomain);
         if (!isExport) {
            int startIndex = requestObject.optInt("START_COUNT", 1);
            int pageSize = requestObject.optInt("RECORDS_PER_PAGE", 25);
            computersQuery.setRange(new Range(startIndex, pageSize));
         }

         computersQuery.addSortColumns(getSortColumns(tableName, requestObject));
         if (isWorkgroupDomain) {
            computersQuery.addJoin(new Join(new Table(tableName), new Table("SSPGinaOsList"), new String[]{"OS_ID"}, new String[]{"OS_ID"}, 2));
            appendSelectColumns(
               computersQuery,
               "AgentComputerDetails",
               "OBJECT_GUID",
               "COMPUTER_NAME",
               "OS_ID",
               "WORKGROUP_NAME",
               "AGENT_VERSION",
               "IS_MFA_ENFORCED",
               "INSTALL_STATUS"
            );
            computersQuery.addSelectColumn(Column.getColumn("SSPGinaOsList", "OS_NAME"));
            relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            dataSet = relationalAPI.executeQuery(computersQuery, connection);

            while (dataSet.next()) {
               JSONObject computerDetail = new JSONObject();
               computerDetail.put("COMPUTER_NAME", dataSet.getAsString("COMPUTER_NAME"));
               computerDetail.put("OBJECT_GUID", dataSet.getAsString("OBJECT_GUID"));
               computerDetail.put("OS", dataSet.getAsString("OS_NAME"));
               computerDetail.put("WORKGROUP_NAME", dataSet.getAsString("WORKGROUP_NAME"));
               computerDetail.put("NAME", dataSet.getAsString("COMPUTER_NAME"));
               computerDetail.put("AGENT_VERSION", dataSet.getAsString("AGENT_VERSION"));
               computerDetail.put("IS_MFA_ENFORCED", dataSet.getAsBoolean("IS_MFA_ENFORCED"));
               computerDetail.put("INSTALL_STATUS", dataSet.getAsString("INSTALL_STATUS"));
               computersDetail.add(computerDetail);
            }
         } else {
            appendSelectColumns(computersQuery, tableName, "OBJECT_GUID", "OS", "OS_VERSION", "DN_STRING", "OU_NAME", "NAME", "LOCATION", "DNS_NAME");
            appendSelectColumns(
               computersQuery,
               "AgentComputerDetails",
               "UNIQUE_MAPPING_ID",
               "COMPUTER_NAME",
               "COMPUTER_IP",
               "INSTALL_STATUS",
               "AGENT_VERSION",
               "IS_MFA_ENFORCED",
               "STATUS_LIST"
            );
            relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            dataSet = relationalAPI.executeQuery(computersQuery, connection);

            while (dataSet.next()) {
               JSONObject computerDetail = new JSONObject();
               computerDetail.put("OBJECT_GUID", dataSet.getAsString("OBJECT_GUID"));
               computerDetail.put("OS", dataSet.getAsString("OS"));
               computerDetail.put("OS_VERSION", dataSet.getAsString("OS_VERSION"));
               computerDetail.put("DN_STRING", dataSet.getAsString("DN_STRING"));
               computerDetail.put("OU_NAME", dataSet.getAsString("OU_NAME"));
               computerDetail.put("NAME", dataSet.getAsString("NAME"));
               computerDetail.put("LOCATION", dataSet.getAsString("LOCATION"));
               computerDetail.put("DNS_NAME", dataSet.getAsString("DNS_NAME"));
               setOSVersion(computerDetail);
               if (dataSet.getAsString("UNIQUE_MAPPING_ID") != null) {
                  computerDetail.put("COMPUTER_NAME", dataSet.getAsString("COMPUTER_NAME"));
                  computerDetail.put("COMPUTER_IP", dataSet.getAsString("COMPUTER_IP"));
                  computerDetail.put("INSTALL_STATUS", dataSet.getAsString("INSTALL_STATUS"));
                  computerDetail.put("AGENT_VERSION", dataSet.getAsString("AGENT_VERSION"));
                  computerDetail.put("IS_MFA_ENFORCED", dataSet.getAsString("IS_MFA_ENFORCED"));
                  String statusListStr = dataSet.getAsString("STATUS_LIST");
                  JSONObject statusList = null;
                  if (statusListStr != null && !statusListStr.trim().equals("") && !statusListStr.trim().equals("-")) {
                     statusList = new JSONObject(statusListStr);
                  }

                  computerDetail.put("STATUS_LIST", statusList);
                  if (isExport) {
                     CommonUtil.escapeFormulaInjectionInJson(computerDetail, requestObject.optString("REPORT_TYPE", "-"));
                  }

                  computersDetail.add(computerDetail);
               } else if (!computersType.equalsIgnoreCase("INSTALLED")) {
                  if (isExport) {
                     CommonUtil.escapeFormulaInjectionInJson(computerDetail, requestObject.optString("REPORT_TYPE", "-"));
                  }

                  computersDetail.add(computerDetail);
               }
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "::Exception in getComputers::", (Throwable)var17);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return computersDetail;
   }

   public static ArrayList getInstallationSchedulerAuditData(String computersType, JSONObject reportDetails) {
      ArrayList computersDetail = new ArrayList();
      Connection connection = null;
      DataSet agentComputerDetailsDS = null;

      try {
         String tableName = DomainUtil.getDomainComputerTableName(reportDetails.optString("DOMAIN_NAME"));
         SelectQuery computersQuery = new SelectQueryImpl(Table.getTable(tableName));
         Join domainVsAgentjoin = new Join(
            tableName,
            "AgentComputerDetails",
            new String[]{"OBJECT_GUID"},
            new String[]{"OBJECT_GUID"},
            LogonAgentConstants.COMPUTERS_TYPE_VS_JOIN_TYPE.get(LogonAgentConstants.COMPUTERS_TYPE.indexOf(computersType))
         );
         Join agentVsAuditJoin = new Join(
            "AgentComputerDetails",
            "AgentAuditActionResult",
            new String[]{"OBJECT_GUID"},
            new String[]{"OBJECT_GUID"},
            LogonAgentConstants.COMPUTERS_TYPE_VS_JOIN_TYPE.get(LogonAgentConstants.COMPUTERS_TYPE.indexOf(computersType))
         );
         computersQuery.addJoin(domainVsAgentjoin);
         computersQuery.addJoin(agentVsAuditJoin);
         appendSelectColumns(computersQuery, tableName, "*");
         appendSelectColumns(
            computersQuery, "AgentComputerDetails", "OBJECT_GUID", "COMPUTER_NAME", "COMPUTER_IP", "AGENT_VERSION", "INSTALL_STATUS", "IS_MFA_ENFORCED"
         );
         appendSelectColumns(computersQuery, "AgentAuditActionResult", "STATUS");
         SortColumn sortColumn = new SortColumn(Column.getColumn("AgentComputerDetails", "COMPUTER_NAME"), true);
         computersQuery.addSortColumn(sortColumn);
         Criteria auditCriteria = new Criteria(Column.getColumn("AgentAuditActionResult", "AGENT_ACTION_ID"), reportDetails.getLong("AGENT_ACTION_ID"), 0);
         auditCriteria = auditCriteria.and(getComputersCriteria(computersType));
         computersQuery.setCriteria(auditCriteria);
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         LOGGER.log(Level.INFO, "getInstallationSchedulerAuditData method called ");
         agentComputerDetailsDS = relApi.executeQuery(computersQuery, connection);

         while (agentComputerDetailsDS.next()) {
            JSONObject computerDetail = new JSONObject();
            computerDetail.put("OS", agentComputerDetailsDS.getValue("OS"));
            computerDetail.put("OS_VERSION", agentComputerDetailsDS.getValue("OS_VERSION"));
            setOSVersion(computerDetail);
            computerDetail.put("NAME", agentComputerDetailsDS.getValue("NAME"));
            computerDetail.put("LOCATION", agentComputerDetailsDS.getValue("LOCATION"));
            computerDetail.put("IS_MFA_ENFORCED", agentComputerDetailsDS.getValue("IS_MFA_ENFORCED"));
            computerDetail.put("COMPUTER_IP", agentComputerDetailsDS.getValue("COMPUTER_IP"));
            computerDetail.put("INSTALL_STATUS", agentComputerDetailsDS.getValue("INSTALL_STATUS"));
            computerDetail.put("AGENT_VERSION", agentComputerDetailsDS.getValue("AGENT_VERSION"));
            CommonUtil.escapeFormulaInjectionInJson(computerDetail, reportDetails.optString("REPORT_TYPE", "-"));
            computersDetail.add(computerDetail);
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "::Exception in getInstallationSchedulerAuditData::", (Throwable)var16);
      } finally {
         DBUtil.closeQuietly(connection, agentComputerDetailsDS);
      }

      LOGGER.log(Level.FINE, "getInstallationSchedulerAuditData -> " + computersDetail.toString());
      return computersDetail;
   }

   public static Criteria getComputersCriteria(String computersType) {
      if (computersType.equalsIgnoreCase("NEW")) {
         return new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), null, 0);
      } else if (computersType.equalsIgnoreCase("INSTALLED")) {
         Criteria criteria = new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0, false);
         return criteria.or(new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 0, false));
      } else if (computersType.equalsIgnoreCase("ERROR")) {
         Criteria criteria = new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_install_success", 1, false);
         return criteria.and(new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 1, false));
      } else {
         return null;
      }
   }

   public static Criteria getSearchCriteria(String tableName, JSONObject filter) throws Exception {
      Criteria criteria = null;
      JSONObject searchObj = !StringUtil.isEmpty(filter.optString("SEARCH_STRING"))
         ? new JSONObject(filter.optString("SEARCH_STRING").trim())
         : new JSONObject();
      if (searchObj != null && searchObj.has("NAME") && !searchObj.getString("NAME").trim().equals("")) {
         criteria = new Criteria(
            Column.getColumn(tableName, tableName.equalsIgnoreCase("AgentComputerDetails") ? "COMPUTER_NAME" : "NAME"),
            '*' + QueryUtil.mickeyCriteriaEscape(searchObj.getString("NAME")) + '*',
            2,
            false
         );
      }

      if (searchObj != null && searchObj.has("AGENT_VERSION") && !searchObj.getString("AGENT_VERSION").trim().equals("")) {
         Criteria agentCrit = new Criteria(
            Column.getColumn("AgentComputerDetails", "AGENT_VERSION"),
            '*' + QueryUtil.mickeyCriteriaEscape(searchObj.getString("AGENT_VERSION")) + '*',
            2,
            false
         );
         criteria = criteria != null ? criteria.and(agentCrit) : agentCrit;
      }

      if (searchObj != null && searchObj.has("WORKGROUP_NAME") && !searchObj.getString("WORKGROUP_NAME").trim().equals("")) {
         Criteria workgroupCriteria = new Criteria(
            Column.getColumn("AgentComputerDetails", "WORKGROUP_NAME"),
            '*' + QueryUtil.mickeyCriteriaEscape(searchObj.getString("WORKGROUP_NAME")) + '*',
            2,
            false
         );
         criteria = criteria != null ? criteria.and(workgroupCriteria) : workgroupCriteria;
      }

      if (filter.has("MFA_ENFORCE_STATUS")) {
         Criteria statusCriteria = new Criteria(Column.getColumn("AgentComputerDetails", "IS_MFA_ENFORCED"), filter.optBoolean("MFA_ENFORCE_STATUS"), 0);
         criteria = criteria != null ? criteria.and(statusCriteria) : statusCriteria;
      }

      if (filter.has("OS")) {
         JSONArray osList = new JSONArray(filter.optString("OS", null));
         Criteria osCriteria = null;
         DataObject osListDataObj = getOSList();

         for (int i = 0; i < osList.length(); i++) {
            Long osId = osList.optLong(i);
            Row osRow = osListDataObj.getRow("SSPGinaOsList", new Criteria(Column.getColumn("SSPGinaOsList", "OS_ID"), osId, 0, false));
            Long typeID = (Long)osRow.get("OS_TYPE_ID");
            String colName = LogonAgentConstants.MAC_OS_TYPE.equals(typeID)
               ? "OS_VERSION"
               : ("AgentComputerDetails".equalsIgnoreCase(tableName) ? "OS_NAME" : "OS");
            String osSearchStr = (String)osRow.get("OS_NAME");
            Criteria crit = new Criteria(
               Column.getColumn("AgentComputerDetails".equalsIgnoreCase(tableName) ? "SSPGinaOsList" : tableName, colName), '*' + osSearchStr + '*', 2, false
            );
            osCriteria = i == 0 ? crit : osCriteria.or(crit);
         }

         criteria = criteria != null && osCriteria != null ? criteria.and(osCriteria) : (osCriteria != null ? osCriteria : criteria);
      }

      return criteria;
   }

   public static DataObject getOSList() {
      DataObject ginaOSList = null;

      try {
         ginaOSList = CommonUtil.getCachedPersistence().get("SSPGinaOsList", (Criteria)null);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "::Exception in getOSList::", (Throwable)var2);
      }

      return ginaOSList;
   }

   public static List<SortColumn> getSortColumns(String tableName, JSONObject filter) {
      List<SortColumn> sortColumns = new ArrayList<>();

      try {
         Boolean isWorkgroupDomain = tableName.equalsIgnoreCase("AgentComputerDetails");
         String defaultSortColumn = isWorkgroupDomain ? "COMPUTER_NAME" : "NAME";
         String sortColumn = filter.optString("SORT_COLUMN", defaultSortColumn);
         if (sortColumn.trim().equals("")
            || isWorkgroupDomain && "NAME".equalsIgnoreCase(sortColumn)
            || !isWorkgroupDomain && "COMPUTER_NAME".equalsIgnoreCase(sortColumn)) {
            sortColumn = defaultSortColumn;
         }

         boolean sortType = filter.optBoolean("ASCENDING", true);
         if (LogonAgentConstants.AGENT_SORT_COLUMNS.contains(sortColumn)) {
            sortColumns.add(new SortColumn(Column.getColumn("AgentComputerDetails", sortColumn), sortType));
         } else {
            Column col = Column.getColumn(tableName, sortColumn);
            if ("OS".equals(sortColumn)) {
               if (!isWorkgroupDomain) {
                  col = Column.createFunction("CONCAT", new Object[]{Column.getColumn(tableName, "OS"), Column.getColumn(tableName, "OS_VERSION")});
                  col.setType(1);
               } else {
                  col = Column.getColumn("SSPGinaOsList", "OS_NAME");
               }
            }

            sortColumns.add(new SortColumn(col, sortType));
         }

         filter.put("SORT_COLUMN", "COMPUTER_NAME".equalsIgnoreCase(sortColumn) ? "NAME" : sortColumn);
         filter.put("ASCENDING", sortType);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "::Exception in getSortColumns::", (Throwable)var8);
      }

      return sortColumns;
   }

   public static void appendSelectColumns(SelectQuery selectQuery, String tableName, String... columnNames) {
      for (String columnName : columnNames) {
         selectQuery.addSelectColumn(Column.getColumn(tableName, columnName));
      }
   }

   public static void setOSVersion(JSONObject computerDetail) {
      try {
         if (computerDetail.has("OS_VERSION")) {
            String os = computerDetail.optString("OS");
            String osVersion = computerDetail.optString("OS_VERSION");
            if (!osVersion.isEmpty() && ("Mac OS X".equals(os) || "macOs".equalsIgnoreCase(os) || LogonAgentConstants.LINUX_DISTROS.contains(os))) {
               computerDetail.put("OS", os + " - " + computerDetail.optString("OS_VERSION"));
            }
         } else if (!computerDetail.has("OS")) {
            computerDetail.put("OS", "--");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "::Exception in setOSVersion::", (Throwable)var3);
      }
   }

   public static JSONArray getOSTypes(boolean getOSList, boolean getWindowsOsListOnly) {
      JSONArray osArray = new JSONArray();

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPGinaOsTypes"));
         Join join = new Join("SSPGinaOsTypes", "SSPGinaOsList", new String[]{"OS_TYPE_ID"}, new String[]{"OS_TYPE_ID"}, 1);
         selQuery.addSelectColumn(Column.getColumn(null, "*"));
         selQuery.addJoin(join);
         selQuery.addSortColumn(new SortColumn(Column.getColumn("SSPGinaOsList", "OS_ID"), false));
         DataObject obj = CommonUtil.getPersistenceLite().get(selQuery);
         obj.sortRows("SSPGinaOsTypes", new SortColumn[]{new SortColumn(Column.getColumn("SSPGinaOsTypes", "OS_TYPE_ID"), true)});
         if (!obj.isEmpty()) {
            Iterator itr = obj.getRows("SSPGinaOsTypes");

            while (itr.hasNext()) {
               Row osTypesRow = (Row)itr.next();
               JSONObject osTypeDetails = DBUtil.getRowAsJSON(osTypesRow);
               Criteria crit = new Criteria(Column.getColumn("SSPGinaOsList", "OS_TYPE_ID"), osTypeDetails.getLong("OS_TYPE_ID"), 0, false);
               if ((
                     !getWindowsOsListOnly
                        || osTypeDetails.getLong("OS_TYPE_ID") == LogonAgentConstants.WINDOWS_OS_TYPE
                        || osTypeDetails.getLong("OS_TYPE_ID") == LogonAgentConstants.WINDOWS_SERVER_OS_TYPE
                  )
                  && getOSList) {
                  JSONArray list = new JSONArray();
                  Iterator it = obj.getRows("SSPGinaOsList", crit);

                  while (it.hasNext()) {
                     Row row = (Row)it.next();
                     list.put(DBUtil.getRowAsJSON(row));
                  }

                  osTypeDetails.put("OS_LIST", list);
                  osArray.put(osTypeDetails);
               }
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "::Exception in getOSTypes::", (Throwable)var13);
      }

      return osArray;
   }

   public static JSONObject getUpdatedList(Long generationId) {
      JSONObject ginaInstallStatus = new JSONObject();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("AgentAuditActionResult"));
         Criteria criteria = new Criteria(Column.getColumn("AgentAuditActionResult", "AGENT_ACTION_ID"), generationId, 0, false);
         query.setCriteria(criteria);
         query.addSelectColumn(Column.getColumn("AgentAuditActionResult", "OBJECT_GUID"));
         query.addSelectColumn(Column.getColumn("AgentAuditActionResult", "STATUS"));
         query.addSelectColumn(Column.getColumn("AgentAuditActionResult", "AGENT_ACTION_ID"));
         DataObject dataObject = CommonUtil.getPersistenceLite().get(query);
         Iterator iterator = dataObject.getRows("AgentAuditActionResult");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            ginaInstallStatus.put((String)row.get("OBJECT_GUID"), row.get("STATUS"));
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "::Exception in getUpdatedList::", (Throwable)var7);
      }

      return ginaInstallStatus;
   }

   public static long getGINAInstallCount(String os) {
      long installCount = 0L;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         ArrayList<Properties> domainNamesList = DomainHandler.getDomainList(false);
         String baseTable = "AgentComputerDetails";
         String joinTable = "";
         Criteria c = new Criteria(Column.getColumn(baseTable, "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0, false);

         for (Properties p : domainNamesList) {
            String domainName = p.getProperty("DOMAIN_NAME");
            joinTable = DomainUtil.getDomainComputerTableName(domainName);
            SelectQuery curQuery = new SelectQueryImpl(new Table(baseTable));
            Criteria crit = c.and(new Criteria(Column.getColumn(joinTable, "OS"), os, 2, false));
            curQuery.setCriteria(crit);
            curQuery.addJoin(new Join(baseTable, joinTable, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2));
            curQuery.addSelectColumns(new ArrayList<>(Arrays.asList(Column.getColumn(null, "*", "COUNT").count())));
            dataSet = relationalAPI.executeQuery(curQuery, connection);

            while (dataSet.next()) {
               installCount += ((Integer)dataSet.getValue(1)).intValue();
            }
         }
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "::Exception in GinaReportDataProvider::getGINAInstallCount", (Throwable)var18);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return installCount;
   }

   public static long getWorkgroupAgentInstallationCount() {
      Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0, false);
      crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "DOMAIN_NAME"), null, 0, false));
      crit = crit.and(new Criteria(Column.getColumn("AgentComputerDetails", "WORKGROUP_NAME"), null, 1, false));
      long count = new Long(DBUtil.getRowsCount("AgentComputerDetails", crit));
      return count != -1L ? count : 0L;
   }

   public static String getAction(String action) {
      if (action.equalsIgnoreCase("install")) {
         action = "adssp.common.text.install";
      } else if (action.equalsIgnoreCase("uninstall")) {
         action = "adssp.common.text.uninstall";
      } else if (action.equalsIgnoreCase("reinstall")) {
         action = "adssp.common.text.reinstall";
      } else if (action.equalsIgnoreCase("MFA ENFORCE")) {
         action = "adssp.configuration.mfa.computer.text.enforce_mfa";
      } else if (action.equalsIgnoreCase("MFA EXEMPT")) {
         action = "adssp.configuration.mfa.computer.text.exempt_mfa";
      }

      return action;
   }

   public static boolean isRemoteActionLicensed() {
      LicenseManager licenseManager = LicenseManager.getInstance();
      return licenseManager.isModuleLicensed("ENDPOINT_MFA") || licenseManager.isModuleLicensed("GINA_SSPR");
   }

   public static void processLicenseAlert(JSONObject response, ADSSPResourceBundle rb) {
      try {
         LicenseManager licMgr = LicenseManager.getInstance();
         String licenseButtonText = "adssp.common.button.buy_now";
         String licenseWarning = "";
         String licenseTooltipAlert = "";
         if (licMgr.getLicenseProductVersion(null) < 6.0) {
            if (licMgr.isModuleLicensed("ENDPOINT_MFA") && !licMgr.isTrial()) {
               licenseWarning = "adssp.license.std_emfa.agent_install_banner";
               licenseTooltipAlert = rb.getString("adssp.license.std_emfa.agent_install_banner_tooltip");
            } else {
               licenseWarning = "adssp.license.std.agent_install_banner";
               licenseTooltipAlert = rb.getString("adssp.license.std.agent_install_banner_tooltip");
            }
         } else if (licMgr.isTrial()) {
            licenseWarning = "adssp.license.std.agent_install_banner";
            licenseTooltipAlert = rb.getString("adssp.license.common.agent_install_banner_tooltip")
               + rb.getString("adssp.license.trial.agent_install_banner_tooltip");
         } else if (!LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_MACHINE_WINDOWS_SERVER_MFA)
            && licMgr.isModuleLicensed("WinLogonExtension")) {
            licenseWarning = "adssp.license.professional.agent_install_banner.without_emfa_addon";
            licenseTooltipAlert = rb.getString("adssp.license.common.agent_install_banner_tooltip");
         } else {
            licenseWarning = "adssp.license.std.agent_install_banner1";
            licenseTooltipAlert = rb.getString("adssp.license.common.agent_install_banner_tooltip");
         }

         response.put("IS_MODULE_LICENSED", false);
         response.put("LICENSE_BUTTON_TEXT", rb.getString(licenseButtonText));
         response.put("LICENSE_WARNING", rb.getString(licenseWarning));
         response.put("LICENSE_TOOLTIP_ALERT", licenseTooltipAlert);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "LogonAgentInstalltionHandler :: processLicenseAlert :: exception - ", (Throwable)var6);
      }
   }

   public static int[] parseAgentVersion(String agentVersion) {
      ArrayList<Integer> versionMap = new ArrayList<>();
      if (agentVersion != null) {
         String[] versionSplit = agentVersion.split("\\.");

         for (int i = 0; i < versionSplit.length && i < 3; i++) {
            versionMap.add(Integer.parseInt(versionSplit[i]));
         }
      }

      return versionMap.stream().mapToInt(Integer::intValue).toArray();
   }

   public static boolean isAgentVersionSupported(int[] versionMap, String typeOfOS, int[] windowsVersion, int[] linuxVersion, int[] macVersion) {
      if (typeOfOS != null) {
         int[] supportedVersionArr;
         switch (typeOfOS) {
            case "Windows":
               supportedVersionArr = windowsVersion;
               break;
            case "Linux":
               supportedVersionArr = linuxVersion;
               break;
            case "macOS":
               supportedVersionArr = macVersion;
               break;
            default:
               return false;
         }

         if (supportedVersionArr != null) {
            return isAgentVersionSupported(versionMap, supportedVersionArr);
         }
      }

      return false;
   }

   public static boolean isAgentVersionSupported(int[] inputVersionMap, int[] supportedVersionArr) {
      for (int i = 0; i < inputVersionMap.length; i++) {
         if (inputVersionMap[i] != supportedVersionArr[i]) {
            return inputVersionMap[i] > supportedVersionArr[i];
         }
      }

      return true;
   }

   public static void generateAccessKey(Properties machineProp) {
      try {
         String objectGUID = (String)machineProp.get("objectGUID");
         Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), objectGUID, 0);
         DataObject dataObject = DBUtil.getDataObject("AgentComputerDetails", crit);
         String key;
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("AgentComputerDetails");
            if (row.get("ACCESS_KEY") != null && row.get("AGENT_ID") != null) {
               key = (String)row.get("ACCESS_KEY");
               machineProp.put("ACCESS_KEY", LogonAgentUtils.encryptKey(key));
               machineProp.put("AGENT_ID", (String)row.get("AGENT_ID"));
            } else {
               JSONObject accessKeyDetails = LogonAgentUtils.generateAccessKey();
               key = accessKeyDetails.optString("ACCESS_KEY");
               machineProp.put("ACCESS_KEY", LogonAgentUtils.encryptKey(key));
               machineProp.put("AGENT_ID", accessKeyDetails.optString("AGENT_ID"));
            }
         } else {
            JSONObject accessKeyDetails = LogonAgentUtils.generateAccessKey();
            key = accessKeyDetails.optString("ACCESS_KEY");
            machineProp.put("ACCESS_KEY", LogonAgentUtils.encryptKey(key));
            machineProp.put("AGENT_ID", accessKeyDetails.optString("AGENT_ID"));
         }

         machineProp.put("GENERATED_ACCESS_KEY", key);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "LogonAgentInstallationHandler :: generateAccessKey : Exception - ", var7.getMessage());
      }
   }

   public static ArrayList getOSList(Long[] osTypeIdList) {
      ArrayList osList = new ArrayList();

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPGinaOsTypes"));
         Join join = new Join("SSPGinaOsTypes", "SSPGinaOsList", new String[]{"OS_TYPE_ID"}, new String[]{"OS_TYPE_ID"}, 1);
         selQuery.addSelectColumn(Column.getColumn(null, "*"));
         selQuery.setCriteria(new Criteria(Column.getColumn("SSPGinaOsTypes", "OS_TYPE_ID"), osTypeIdList, 8));
         selQuery.addJoin(join);
         selQuery.addSortColumn(new SortColumn(Column.getColumn("SSPGinaOsList", "OS_ID"), false));
         DataObject obj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistenceLite().get(selQuery);
         obj.sortRows("SSPGinaOsTypes", new SortColumn[]{new SortColumn(Column.getColumn("SSPGinaOsTypes", "OS_TYPE_ID"), true)});
         if (!obj.isEmpty()) {
            Iterator itr = obj.getRows("SSPGinaOsTypes");

            while (itr.hasNext()) {
               JSONObject osTypeDetails = new JSONObject();
               Row r = (Row)itr.next();
               Long osTypeId = (Long)r.get("OS_TYPE_ID");
               String osTypeName = (String)r.get("OS_TYPE");
               osTypeDetails.put("OS_TYPE_ID", osTypeId);
               osTypeDetails.put("OS_TYPE", osTypeName);
               Criteria crit = new Criteria(Column.getColumn("SSPGinaOsList", "OS_TYPE_ID"), osTypeId, 0, false);
               JSONArray list = new JSONArray();
               Iterator it = obj.getRows("SSPGinaOsList", crit);

               while (it.hasNext()) {
                  JSONObject osDetails = new JSONObject();
                  Row row = (Row)it.next();
                  Long osId = (Long)row.get("OS_ID");
                  String osName = (String)row.get("OS_NAME");
                  osDetails.put("OS_ID", osId);
                  osDetails.put("OS_NAME", osName);
                  list.put(osDetails);
               }

               osTypeDetails.put("OS_LIST", list);
               osList.add(osTypeDetails);
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getOSList", (Throwable)var17);
      }

      return osList;
   }

   public static Long getOsId(String osName) {
      Long osId = 0L;

      try {
         if (!StringUtil.isEmpty(osName)) {
            osName = getExactOsName(osName);
            String columnName = "OS_NAME";
            Criteria crit = new Criteria(Column.getColumn("SSPGinaOsList", columnName), osName, 0, false);
            DataObject obj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getCachedPersistence().get("SSPGinaOsList", crit);
            if (!obj.isEmpty()) {
               Row row = obj.getFirstRow("SSPGinaOsList");
               osId = (Long)row.get("OS_ID");
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getOsId", (Throwable)var6);
      }

      return osId;
   }

   public static String getExactOsName(String osName) {
      String exactOsName = "";
      if (LogonAgentUtils.isWindows(osName)) {
         exactOsName = "Windows";
         boolean isServerOs = osName.contains("Server");
         ArrayList osList = getOSList(isServerOs ? new Long[]{LogonAgentConstants.WINDOWS_SERVER_OS_TYPE} : new Long[]{LogonAgentConstants.WINDOWS_OS_TYPE});
         JSONObject osDetailsObj = (JSONObject)osList.get(0);
         JSONArray osDetailsArray = osDetailsObj.optJSONArray("OS_LIST");

         for (int i = 0; i < osDetailsArray.length(); i++) {
            JSONObject osDetailObj = (JSONObject)osDetailsArray.get(i);
            String osNameFromDB = osDetailObj.optString("OS_NAME");
            if (!osNameFromDB.equalsIgnoreCase("Windows") && osName.contains(osNameFromDB)) {
               exactOsName = osNameFromDB;
               if (isServerOs) {
                  if (osNameFromDB.contains("Windows Server 2012")) {
                     exactOsName = osNameFromDB.contains("Windows Server 2012 R2") ? "Windows Server 2012 R2" : "Windows Server 2012";
                  } else if (osNameFromDB.contains("Windows Server 2008")) {
                     exactOsName = osNameFromDB.contains("Windows Server 2008 R2") ? "Windows Server 2008 R2" : "Windows Server 2008";
                  } else if (osNameFromDB.contains("Windows Server 2003")) {
                     exactOsName = osNameFromDB.contains("Windows Server 2003 R2") ? "Windows Server 2003 R2" : "Windows Server 2003";
                  }
               } else if (osNameFromDB.contains("Windows 8")) {
                  exactOsName = osNameFromDB.contains("Windows 8.1") ? "Windows 8.1" : "Windows 8";
               }
               break;
            }
         }
      } else {
         ArrayList osList = getOSList(new Long[]{LogonAgentConstants.MAC_OS_TYPE, LogonAgentConstants.LINUX_OS_TYPE});

         for (int osListIndex = 0; osListIndex < osList.size(); osListIndex++) {
            JSONObject osDetailsObj = (JSONObject)osList.get(osListIndex);
            JSONArray osDetailsArray = osDetailsObj.optJSONArray("OS_LIST");

            for (int ix = 0; ix < osDetailsArray.length(); ix++) {
               JSONObject osDetailObj = (JSONObject)osDetailsArray.get(ix);
               String osNameFromDB = osDetailObj.optString("OS_NAME");
               if (osName.contains(osNameFromDB)) {
                  exactOsName = osNameFromDB;
                  if (osNameFromDB.contains("Sierra")) {
                     exactOsName = osNameFromDB.contains("High Sierra") ? "High Sierra 10.13" : "Sierra 10.12";
                  } else if (osNameFromDB.contains("Lion")) {
                     exactOsName = osNameFromDB.contains("Mountain Lion") ? "Mountain Lion 10.8" : "Lion 10.7";
                  } else if (osNameFromDB.contains("Leopard")) {
                     exactOsName = osNameFromDB.contains("Snow Leopard") ? "Snow Leopard 10.6" : "Leopard 10.5";
                  }
                  break;
               }
            }
         }
      }

      return exactOsName;
   }

   public static void removeSensitiveProps(JSONArray computersList) {
      String[] keysToBeRemoved = new String[]{"ACCESS_KEY", "AGENT_ID", "GENERATED_ACCESS_KEY"};
      List<String> keysList = Arrays.asList(keysToBeRemoved);

      try {
         for (int i = 0; i < computersList.length(); i++) {
            JSONObject machineProps = computersList.getJSONObject(i);

            for (String key : keysList) {
               if (machineProps.has(key)) {
                  machineProps.remove(key);
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "LogonAgentInstallationHandler :: removeSensitiveProps : Exception - ", var7.getMessage());
      }
   }

   public static boolean isWindowServer(String computerName, String domainName) throws Exception {
      boolean isWindowServer = false;
      String agentId = LogonAgentAPIHandler.getCurrentAgentId();
      Criteria criteria = null;
      if (agentId != null) {
         criteria = new Criteria(Column.getColumn("AgentComputerDetails", "AGENT_ID"), agentId, 0);
      } else {
         JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
         domainName = domainDetails.optString("DOMAIN_NAME", null);
         criteria = new Criteria(Column.getColumn("AgentComputerDetails", "DOMAIN_NAME"), domainName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("AgentComputerDetails", "COMPUTER_NAME"), computerName, 0));
      }

      JSONObject values = DBUtil.getColumnsValue("AgentComputerDetails", new String[]{"DOMAIN_NAME", "OS_TYPE_ID", "OBJECT_GUID", "WORKGROUP_NAME"}, criteria);
      Long osType = values != null ? values.optLong("OS_TYPE_ID") : null;
      domainName = values != null ? values.optString("DOMAIN_NAME") : domainName;
      String workgroupName = values != null ? values.optString("WORKGROUP_NAME") : "";
      String objectGuid = values != null ? values.getString("OBJECT_GUID") : null;
      if (osType != null && !StringUtil.isEmpty(workgroupName)) {
         return osType.equals(LogonAgentConstants.WINDOWS_SERVER_OS_TYPE);
      } else if ((osType == null || !osType.equals(LogonAgentConstants.MAC_OS_TYPE) && !osType.equals(GinaReportUtil.LINUX_OS_TYPE)) && domainName != null) {
         String tableName = com.adventnet.sym.adsm.common.server.util.CommonUtil.getDomainComputerTableName(domainName);

         try {
            Criteria agentCriteria = null;
            if (objectGuid != null) {
               agentCriteria = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), objectGuid, 0);
            } else {
               agentCriteria = new Criteria(Column.getColumn(tableName, "NAME"), computerName, 0);
            }

            String os = (String)DBUtil.getColumnValue(tableName, "OS", agentCriteria);
            if (os != null) {
               Pattern pattern = Pattern.compile("^Windows Server.*");
               Matcher matcher = pattern.matcher(os);
               if (matcher.find()) {
                  isWindowServer = true;
               }
            }
         } catch (Exception var14) {
            LOGGER.log(Level.SEVERE, "LicenseComponentUtil :: isWindowServer : Exception - ", var14.getMessage());
         }

         return isWindowServer;
      } else {
         return isWindowServer;
      }
   }

   public class GinaReportDataProvider extends ReportDataProvider {
      boolean dataAvailable = false;
      ADSSPResourceBundle rb = null;
      SimpleDateFormat simpleDateFormat = null;
      JSONObject customDateFormatMap = new JSONObject();
      String logoPath = "";
      String logoInAllHeader = "";
      String exsDescription = "";
      HttpServletRequest request = null;
      private ArrayList list = null;
      private int index = -1;
      private String title = "adssp.configuration.management.gina_install.export.title_new_machines";
      private String domainName = "";
      private String typeOfReport = "";
      private String reportId = "";

      public GinaReportDataProvider(JSONObject requestObject, HttpServletRequest request) {
         try {
            this.domainName = requestObject.optString("DOMAIN_NAME");
            String reportType = "pdf";
            Boolean isWorkgroupDomain = CommonUtil.isLocalUserDomain(this.domainName);
            this.reportId = requestObject.optString("REPORT_ID");
            this.rb = ResourceBundleMgr.getInstance().getBundle(request);
            JSONObject requestObj = new JSONObject();
            CommonUtil.parseRequest(request, requestObj);
            this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(requestObj);
            this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
            this.request = request;
            String computersType = null;
            if (requestObj.has("IS_REQUEST_FROM_REPORT_TAB") && requestObj.getInt("IS_REQUEST_FROM_REPORT_TAB") == 1) {
               JSONObject agentReportData = AgentReportHandler.getAgentReportData(requestObject, true);
               this.list = (ArrayList)agentReportData.opt("RESULTLIST");
               computersType = agentReportData.optString("COMPUTER_TYPE");
            } else {
               computersType = requestObject.optString("COMPUTERS_TYPE", this.reportId.equals(String.valueOf(401)) ? "INSTALLED" : "ERROR");
               this.list = LogonAgentInstallationHandler.getComputers(this.domainName, computersType, requestObject, true, isWorkgroupDomain);
            }

            if (this.list != null && this.list.size() > 0) {
               this.dataAvailable = true;
            }

            if (computersType.equalsIgnoreCase("installed")) {
               this.title = "adssp.configuration.management.gina_install.export.title_installed_machines";
               this.typeOfReport = "InstalledMachines";
            } else if (computersType.equalsIgnoreCase("error")) {
               this.title = "adssp.configuration.management.gina_install.export.title_error_machines";
               this.typeOfReport = "ErrorMachines";
               this.reportId = "402";
            }

            if (!this.list.isEmpty()) {
               this.dataAvailable = true;
            }

            JSONObject exportSettings = ReportExportUtil.getExportSettings(reportType, Integer.parseInt(this.reportId));
            this.logoPath = exportSettings.optString("EXS_LOGO_PATH", null);
            this.logoInAllHeader = exportSettings.optString("EXS_LOGO_IN_ALL_HEADER", null);
            this.exsDescription = exportSettings.optString("EXS_DESCRIPTION", null);
            this.exsDescription = this.rb.getString(this.exsDescription);
         } catch (Exception var91) {
            this.dataAvailable = false;
            LogonAgentInstallationHandler.LOGGER.log(Level.SEVERE, "::Exception in GinaReportDataProvider::", (Throwable)var91);
         }
      }

      public GinaReportDataProvider(JSONObject reportProps) {
         try {
            this.domainName = reportProps.optString("DOMAIN_NAME");
            String reportType = reportProps.optString("FILE_FORMAT", "PDF");
            int reportId = reportProps.optInt("REPORT_ID", 401);
            String computersType = "INSTALLED";
            this.rb = ResourceBundleMgr.getInstance().getBundle();
            this.customDateFormatMap = TimeZoneUtil.getCustomDateFormat(TechnicianUtil.getDefaultAdminLoginId());
            this.simpleDateFormat = (SimpleDateFormat)this.customDateFormatMap.get("simpleDateFormat");
            if (reportId == 401) {
               this.title = "adssp.configuration.management.gina_install.export.title_installed_machines";
               this.typeOfReport = "InstalledMachines";
               computersType = "INSTALLED";
            } else if (reportId == 402) {
               this.title = "adssp.configuration.management.gina_install.export.title_error_machines";
               this.typeOfReport = "ErrorMachines";
               computersType = "ERROR";
            }

            if (reportProps.has("AGENT_ACTION_ID")) {
               this.list = LogonAgentInstallationHandler.getInstallationSchedulerAuditData(computersType, reportProps);
            } else {
               this.list = (ArrayList)AgentReportHandler.getAgentAuditData(String.valueOf(reportId), reportProps).opt("RESULTLIST");
            }

            if (this.list != null && this.list.size() > 0) {
               reportProps.put(computersType + "_COUNT", this.list.size());
               this.dataAvailable = true;
            }

            JSONObject exportSettings = ReportExportUtil.getExportSettings(reportType, reportId);
            this.logoPath = exportSettings.optString("EXS_LOGO_PATH", null);
            this.logoInAllHeader = exportSettings.optString("EXS_LOGO_IN_ALL_HEADER", null);
            this.exsDescription = exportSettings.optString("EXS_DESCRIPTION", null);
            this.exsDescription = this.rb.getString(this.exsDescription);
         } catch (Exception var7) {
            this.dataAvailable = false;
            LogonAgentInstallationHandler.LOGGER.log(Level.SEVERE, "::Exception in GinaReportDataProvider::", (Throwable)var7);
         }
      }

      @Override
      public JRDataSource getJRDataSource() {
         return this;
      }

      @Override
      public Map getReportParams() {
         HashMap hm = new HashMap();
         hm.put("reportGenTimeLabel", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("reportGenTimeValue", ((SimpleDateFormat)this.customDateFormatMap.opt("simpleDateFormat")).format(new Date(System.currentTimeMillis())));
         hm.put("domainname", this.rb.getString("adssp.common.text.domain_name"));
         hm.put("domainName", this.domainName);
         hm.put("name", this.rb.getString("adssp.admin.policies.gina_install.tablecol_computername"));
         hm.put("location", this.rb.getString("adssp.common.text.location"));
         hm.put("ipaddress", this.rb.getString("adssp.admin.policies.gina_install.tablecol_ip"));
         hm.put("reason", this.rb.getString("adssp.admin.policies.gina_install.tablecol_reason"));
         hm.put("TITLE", this.rb.getString(this.title));
         hm.put("title", this.rb.getString(this.title));
         hm.put("reportDesc", this.rb.getString("adssp.reports.common.text.description"));
         hm.put("typeOfReport", this.typeOfReport);
         hm.put("EXS_LOGO_PATH", this.logoPath);
         hm.put("EXS_LOGO_IN_ALL_HEADER", this.logoInAllHeader);
         hm.put("EXS_DESCRIPTION", this.exsDescription);
         hm.put("os", this.rb.getString("adssp.common.text.operating_system"));
         hm.put("AGENT_VERSION", this.rb.getString("adssp.config.gina_agent_version"));
         hm.put("MFA_STATUS", this.rb.getString("adssp.configuration.mfa.computer.tablecol_enforce_status"));
         hm.put("domain_Name", this.rb.getString("adssp.common.text.domain_name"));
         hm.put("reportGenTime", this.rb.getString("adssp.reports.common.text.generated_at"));
         hm.put("date", hm.get("reportGenTimeValue"));
         return hm;
      }

      @Override
      public String getDesignFileName() {
         return ReportHandler.getExportDesignFileName(this.reportId);
      }

      public boolean next() throws JRException {
         this.index++;
         return this.index < this.list.size();
      }

      public Object getFieldValue(JRField jrField) throws JRException {
         try {
            String fieldname = jrField.getName();
            JSONObject hash = (JSONObject)this.list.get(this.index);
            Object value;
            if (fieldname.equals("IPNAME")) {
               value = hash.optString("COMPUTER_IP");
            } else if (fieldname.equals("FQDN")) {
               value = hash.optString("LOCATION");
            } else if (fieldname.equals("REASON")) {
               value = this.rb.getString(hash.optString("INSTALL_STATUS"));
            } else if (fieldname.equals("MFA_STATUS")) {
               value = hash.optBoolean("IS_MFA_ENFORCED")
                  ? this.rb.getString("adssp.configuration.mfa.computer.text.mfa_enforced")
                  : this.rb.getString("adssp.configuration.mfa.computer.text.mfa_exempted");
            } else {
               value = hash.has(fieldname) ? hash.get(fieldname) : null;
            }

            return value;
         } catch (Exception var5) {
            LogonAgentInstallationHandler.LOGGER.log(Level.SEVERE, "::Exception in GinaReportDataProvider::getFieldValue", (Throwable)var5);
            return null;
         }
      }

      @Override
      public Object getList() {
         return this.list;
      }

      @Override
      public boolean isDataAvailable() {
         return this.dataAvailable;
      }
   }
}
