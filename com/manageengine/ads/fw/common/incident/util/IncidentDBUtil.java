package com.manageengine.ads.fw.common.incident.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentDBUtil {
   private static final Logger LOGGER = Logger.getLogger(IncidentDBUtil.class.getName());

   public static SelectQuery getIncidentSelectQuery(List<Column> columnList, Criteria criteria) {
      String[] incidentIdArray = new String[]{"INCIDENT_ID"};
      String[] severityIdArray = new String[]{"SEVERITY_ID"};
      String[] statusIdArray = new String[]{"STATUS_ID"};
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidents"));
      selectQuery.addJoin(new Join("ADSIncidents", "ADSIncidentSeverity", severityIdArray, severityIdArray, 1));
      selectQuery.addJoin(new Join("ADSIncidents", "ADSIncidentStatus", statusIdArray, statusIdArray, 1));
      selectQuery.addJoin(new Join("ADSIncidents", "ADSIncidentVsUser", incidentIdArray, incidentIdArray, 1));
      if (columnList != null && columnList.size() > 0) {
         selectQuery.addSelectColumns(columnList);
      } else {
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      }

      selectQuery.setCriteria(criteria);
      return selectQuery;
   }

   public static SelectQuery getIncidentRuleSelectQuery(List<Column> columnList, Criteria criteria) {
      String[] incidentRuleIdArray = new String[]{"INCIDENT_RULE_ID"};
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidentRules"));
      selectQuery.addJoin(new Join("ADSIncidentRules", "ADSIncidentRuleVsUser", incidentRuleIdArray, incidentRuleIdArray, 1));
      selectQuery.addJoin(new Join("ADSIncidentRules", "ADSIncidentSeverity", new String[]{"INCIDENT_SEVERITY_ID"}, new String[]{"SEVERITY_ID"}, 1));
      if (columnList != null && columnList.size() > 0) {
         selectQuery.addSelectColumns(columnList);
      } else {
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      }

      selectQuery.setCriteria(criteria);
      return selectQuery;
   }

   public static String getIncidentName(Long incidentId) throws DataAccessException {
      String incidentName = null;
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidents"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidents", "INCIDENT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidents", "INCIDENT_NAME"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_ID"), incidentId, 0));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (dataObject.containsTable("ADSIncidents")) {
         incidentName = (String)dataObject.getFirstValue("ADSIncidents", "INCIDENT_NAME");
      }

      return incidentName;
   }

   public static JSONArray getIncidentNames(Object[] incidentIds) {
      JSONArray incidentNames = new JSONArray();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidents"));
         selectQuery.addSelectColumn(Column.getColumn("ADSIncidents", "INCIDENT_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSIncidents", "INCIDENT_NAME"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_ID"), incidentIds, 8));
         DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Iterator<?> iterator = dataObject.getRows("ADSIncidents");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               incidentNames.put((String)row.get("INCIDENT_NAME"));
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting incidentNames", (Throwable)var6);
      }

      return incidentNames;
   }

   public static DataObject getSeverityDO(Criteria criteria) throws DataAccessException {
      return getEntireTableDO("ADSIncidentSeverity", criteria, null);
   }

   public static JSONObject getSeverityObj(Criteria criteria) throws DataAccessException {
      DataObject severityDO = getSeverityDO(criteria);
      JSONObject incidentSeverityObj = new JSONObject();
      Iterator<Row> severityRows = severityDO.getRows("ADSIncidentSeverity");

      while (severityRows.hasNext()) {
         Row row = severityRows.next();
         incidentSeverityObj.put(row.get("SEVERITY_ID").toString(), row.get("SEVERITY"));
      }

      return incidentSeverityObj;
   }

   public static JSONObject getStatusObj(Criteria criteria) throws DataAccessException {
      DataObject statusDO = getStatusDO(criteria);
      JSONObject incidentStatusObj = new JSONObject();
      Iterator<Row> statusRows = statusDO.getRows("ADSIncidentStatus");

      while (statusRows.hasNext()) {
         Row row = statusRows.next();
         incidentStatusObj.put(row.get("STATUS_ID").toString(), row.get("STATUS"));
      }

      return incidentStatusObj;
   }

   public static DataObject getStatusDO(Criteria criteria) throws DataAccessException {
      return getEntireTableDO("ADSIncidentStatus", criteria, null);
   }

   public static DataObject getEntireTableDO(String tableName, Criteria criteria, SortColumn sortColumn) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tableName));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "*"));
      selectQuery.setCriteria(criteria);
      if (sortColumn != null) {
         selectQuery.addSortColumn(sortColumn);
      }

      return DBHandler.getPersistenceObject().get(selectQuery);
   }

   public static Long getEarliestIncidentCreationTime(Long[] incidentIds) throws BaseStatusCode {
      Long incidentCreatedTime = null;
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidents"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidents", "INCIDENT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidents", "CREATED_TIME"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_ID"), incidentIds, 8));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSIncidents", "CREATED_TIME"), true));

      try {
         DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
         if (dataObject.containsTable("ADSIncidents")) {
            incidentCreatedTime = (Long)dataObject.getFirstValue("ADSIncidents", "CREATED_TIME");
         }

         return incidentCreatedTime;
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting incident created time : ", (Throwable)var4);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }
}
