package com.manageengine.ads.fw.common.incident.data.provider;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentBasicDataProvider {
   private static final Logger LOGGER = Logger.getLogger(IncidentBasicDataProvider.class.getName());

   public static boolean isAccessGrantedForViewingAllIncidents(Long userId) throws Exception {
      return IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedForViewingAllIncidents(userId);
   }

   public static boolean isAccessGrantedForViewIncident(Long userId, Long incidentId) {
      try {
         return IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedForViewIncident(userId, incidentId);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting access info an incident : ", (Throwable)var3);
         return false;
      }
   }

   public static JSONObject getIncidentDetails(Long incidentId, Long userId, JSONObject requestData, Locale locale, TimeZone timeZone) throws DataAccessException {
      ADSResourceBundle resourceBundle = null;

      try {
         resourceBundle = I18N.getInstance().getBundle(locale);
      } catch (Exception var22) {
         LOGGER.log(Level.SEVERE, "Exception while getting resource bundle for incident details", (Throwable)var22);
      }

      JSONObject incidentDetails = new JSONObject();
      Criteria criteria = new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_ID"), incidentId, 0);
      DataObject dataObject = DBHandler.getPersistenceObject().get(IncidentDBUtil.getIncidentSelectQuery(null, criteria));
      if (dataObject.containsTable("ADSIncidents")) {
         Row incidentDetailsRow = dataObject.getFirstRow("ADSIncidents");
         incidentDetails.put("INCIDENT_ID", incidentDetailsRow.get("INCIDENT_ID"));
         incidentDetails.put("INCIDENT_NAME", incidentDetailsRow.get("INCIDENT_NAME"));
         incidentDetails.put("INCIDENT_DESCRIPTION", incidentDetailsRow.get("INCIDENT_DESCRIPTION"));
         incidentDetails.put("CREATED_BY", incidentDetailsRow.get("CREATED_BY"));
         Long createdTime = (Long)incidentDetailsRow.get("CREATED_TIME");
         incidentDetails.put("CREATED_TIME", createdTime);
         incidentDetails.put("CREATED_TIME_MILLIS", createdTime);
         Long incidentDueDate = (Long)incidentDetailsRow.get("DUE_DATE");
         if (incidentDueDate != null) {
            incidentDetails.put("DUE_DATE", incidentDueDate);
         }

         Long closedTime = (Long)incidentDetailsRow.get("CLOSED_TIME");
         Long incidentAge = 0L;
         if (closedTime == -1L) {
            incidentAge = System.currentTimeMillis() - createdTime;
            incidentDetails.put("IS_CLOSED", false);
         } else {
            incidentAge = closedTime - createdTime;
            incidentDetails.put("IS_CLOSED", true);
         }

         incidentDetails.put("INCIDENT_AGE", incidentAge);
         Long severityId = (Long)incidentDetailsRow.get("SEVERITY_ID");
         if (severityId != null) {
            Row severityRow = dataObject.getRow("ADSIncidentSeverity", new Criteria(Column.getColumn("ADSIncidentSeverity", "SEVERITY_ID"), severityId, 0));
            JSONObject severityData = frameStatusOrSeverityDetails(severityRow, "SEVERITY_ID", "SEVERITY", resourceBundle);
            incidentDetails.put("SEVERITY", severityData);
         }

         Long statusId = (Long)incidentDetailsRow.get("STATUS_ID");
         if (statusId != null) {
            Row statusRow = dataObject.getRow("ADSIncidentStatus", new Criteria(Column.getColumn("ADSIncidentStatus", "STATUS_ID"), statusId, 0));
            JSONObject statusData = frameStatusOrSeverityDetails(statusRow, "STATUS_ID", "STATUS", resourceBundle);
            incidentDetails.put("STATUS", statusData);
         }

         JSONObject assigneeData = new JSONObject();
         if (dataObject.containsTable("ADSIncidentVsUser")) {
            Row incidentUserMappingRow = dataObject.getFirstRow("ADSIncidentVsUser");
            Long assignToId = (Long)incidentUserMappingRow.get("ASSIGN_TO");
            String assignToName = (String)incidentUserMappingRow.get("USER_NAME");

            try {
               assignToName = UserHandler.getUserDisplayName(assignToId);
            } catch (Exception var21) {
               LOGGER.log(Level.SEVERE, "error occurred while getting username", (Throwable)var21);
            }

            assigneeData.put("SERVER_VALUE", assignToId);
            assigneeData.put("CLIENT_VALUE", assignToName);
         } else {
            assigneeData.put("SERVER_VALUE", -1L);
            assigneeData.put("CLIENT_VALUE", resourceBundle.getString("ads.incident.unassigned"));
         }

         incidentDetails.put("ASSIGNEE", assigneeData);
         IncidentAdapterFactory.getIncidentDetailsAdapter().customizeData(incidentDetails, userId, requestData, resourceBundle, timeZone);
      }

      return incidentDetails;
   }

   private static JSONObject frameStatusOrSeverityDetails(Row statusOrSeverityRow, String idColumn, String nameColumn, ADSResourceBundle resourceBundle) {
      JSONObject dataJson = new JSONObject();
      dataJson.put("SERVER_VALUE", statusOrSeverityRow.get(idColumn));
      if ((Boolean)statusOrSeverityRow.get("IS_CUSTOMIZED")) {
         dataJson.put("CLIENT_VALUE", statusOrSeverityRow.get(nameColumn));
      } else {
         dataJson.put("CLIENT_VALUE", resourceBundle.getString((String)statusOrSeverityRow.get(nameColumn)));
      }

      return dataJson;
   }

   public static JSONArray getSeverityOrStatusTableData(DataObject dataObject, String tableName, ADSResourceBundle adsResourceBundle) throws DataAccessException {
      JSONArray severityOrStatusArray = new JSONArray();
      String nameColumn = null;
      boolean isSeverityRequest = false;
      if (tableName.equalsIgnoreCase("ADSIncidentSeverity")) {
         nameColumn = "SEVERITY";
         isSeverityRequest = true;
      } else {
         nameColumn = "STATUS";
      }

      Iterator<Row> severityOrStatusRows = dataObject.getRows(tableName);

      while (severityOrStatusRows.hasNext()) {
         Row severityOrStatusRow = severityOrStatusRows.next();
         JSONObject severityOrStatusJSON = new JSONObject();
         if (isSeverityRequest) {
            severityOrStatusJSON.put("SERVER_VALUE", severityOrStatusRow.get("SEVERITY_ID"));
            severityOrStatusJSON.put("COLOR", severityOrStatusRow.get("SEVERITY_COLOUR"));
         } else {
            severityOrStatusJSON.put("SERVER_VALUE", severityOrStatusRow.get("STATUS_ID"));
            severityOrStatusJSON.put("COLOR", severityOrStatusRow.get("STATUS_COLOUR"));
            severityOrStatusJSON.put("STATUS_UPDATE_ACTION", severityOrStatusRow.get("STATUS_UPDATE_ACTION"));
         }

         severityOrStatusJSON.put("CREATED_BY", severityOrStatusRow.get("CREATED_BY"));
         Boolean isCustomized = (Boolean)severityOrStatusRow.get("IS_CUSTOMIZED");
         severityOrStatusJSON.put("IS_CUSTOMIZED", isCustomized);
         if (isCustomized) {
            severityOrStatusJSON.put("CLIENT_VALUE", severityOrStatusRow.get(nameColumn));
         } else {
            severityOrStatusJSON.put("CLIENT_VALUE", adsResourceBundle.getString((String)severityOrStatusRow.get(nameColumn)));
         }

         severityOrStatusArray.put(severityOrStatusJSON);
      }

      return severityOrStatusArray;
   }

   public static JSONArray getIncidentList(Long userId, Integer startValue, Integer limit, String searchValue) throws Exception {
      JSONArray incidentArray = new JSONArray();
      List<Column> columnList = new ArrayList<>();
      columnList.add(Column.getColumn("ADSIncidents", "INCIDENT_ID"));
      columnList.add(Column.getColumn("ADSIncidents", "INCIDENT_NAME"));
      columnList.add(Column.getColumn("ADSIncidentSeverity", "SEVERITY_ID"));
      columnList.add(Column.getColumn("ADSIncidentStatus", "STATUS_ID"));
      columnList.add(Column.getColumn("ADSIncidentVsUser", "INCIDENT_VS_USER_MAPPING_ID"));
      Criteria criteria = null;
      if (!StringUtil.isNullOrEmpty(searchValue)) {
         criteria = new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_NAME"), searchValue, 12, false);
      }

      if (!IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedForViewingAllIncidents(userId)) {
         if (criteria == null) {
            criteria = new Criteria(Column.getColumn("ADSIncidentVsUser", "ASSIGN_TO"), userId, 0);
         } else {
            criteria = criteria.and(Column.getColumn("ADSIncidentVsUser", "ASSIGN_TO"), userId, 0);
         }
      }

      SelectQuery selectQuery = IncidentDBUtil.getIncidentSelectQuery(columnList, criteria);
      Range incidentRange = new Range(startValue, limit);
      selectQuery.setRange(incidentRange);
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSIncidents", "INCIDENT_NAME"), true));
      DataObject incidentDO = DBHandler.getPersistenceObject().get(selectQuery);
      if (incidentDO.containsTable("ADSIncidents")) {
         Iterator<Row> incidentRows = incidentDO.getRows("ADSIncidents");

         while (incidentRows.hasNext()) {
            Row incidentRow = incidentRows.next();
            JSONObject incidentJSON = new JSONObject();
            incidentJSON.put("INCIDENT_ID", incidentRow.get("INCIDENT_ID"));
            incidentJSON.put("INCIDENT_NAME", incidentRow.get("INCIDENT_NAME"));
            incidentArray.put(incidentJSON);
         }
      }

      return incidentArray;
   }

   public static JSONArray getUsersWithUnassignedOption(Long userId, ADSResourceBundle resourceBundle) throws BaseStatusCode {
      JSONArray finalArray = new JSONArray();
      JSONArray assigneeArray = IncidentAdapterFactory.getIncidentDetailsAdapter().getUsersList(userId, false);
      JSONObject unassigned = new JSONObject();
      unassigned.put("SERVER_VALUE", -1L);
      unassigned.put("CLIENT_VALUE", resourceBundle.getString("ads.incident.unassigned"));
      finalArray.put(unassigned);
      if (assigneeArray != null) {
         JSONUtil.concatJSONArray(finalArray, assigneeArray);
      }

      return finalArray;
   }
}
