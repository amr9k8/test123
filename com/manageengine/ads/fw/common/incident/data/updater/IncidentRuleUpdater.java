package com.manageengine.ads.fw.common.incident.data.updater;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.adapter.IncidentRuleCriteriaFieldAdapter;
import com.manageengine.ads.fw.common.incident.data.repository.IncidentRuleCriteriaFieldsMetaData;
import com.manageengine.ads.fw.common.incident.data.validator.IncidentRuleDataValidator;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentRuleUpdater {
   public static JSONObject createOrUpdateIncidentRuleDetails(Long userID, Long incidentRuleId, JSONObject incidentRuleJson) throws DataAccessException, BaseStatusCode {
      JSONObject responseJSON = new JSONObject();
      boolean isUpdateRequest = incidentRuleId > 0L;
      Persistence persistence = DBHandler.getPersistenceLiteObject();
      DataObject incidentRuleDO = null;
      Row incidentRuleRow = null;
      String incidentRuleName = incidentRuleJson.getString("INCIDENT_RULE_NAME");
      if (IncidentRuleDataValidator.isValidIncidentRuleName(incidentRuleName, incidentRuleId)) {
         if (isUpdateRequest) {
            SelectQuery selectQuery = IncidentDBUtil.getIncidentRuleSelectQuery(
               null, new Criteria(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_ID"), incidentRuleId, 0)
            );
            IncidentAdapterFactory.getIncidentRuleAdapter().modifyRuleSelectQuery(selectQuery);
            incidentRuleDO = persistence.get(selectQuery);
            if (!incidentRuleDO.containsTable("ADSIncidentRules")) {
               throw BaseStatusCode.getBaseStatusCode(7430);
            }

            incidentRuleRow = incidentRuleDO.getFirstRow("ADSIncidentRules");
         } else {
            incidentRuleDO = persistence.constructDataObject();
            incidentRuleRow = new Row("ADSIncidentRules");
            incidentRuleRow.set("CREATED_BY_USER_ID", userID);
            incidentRuleRow.set("CREATED_BY", IncidentAdapterFactory.getIncidentDetailsAdapter().getUserName(userID));
         }

         incidentRuleRow.set("INCIDENT_RULE_NAME", incidentRuleName);
         String incidentRuleDescription = incidentRuleJson.optString("INCIDENT_RULE_DESCRIPTION", null);
         if (IncidentRuleDataValidator.isValidIncidentRuleDescription(incidentRuleDescription)) {
            incidentRuleRow.set("INCIDENT_RULE_DESCRIPTION", incidentRuleDescription);
         } else if (incidentRuleDescription != null) {
            throw BaseStatusCode.getBaseStatusCode(7427, "ads.incident.invalid_description");
         }

         if (incidentRuleJson.has("SEVERITY")) {
            JSONObject severityJson = incidentRuleJson.getJSONObject("SEVERITY");
            incidentRuleRow.set("INCIDENT_SEVERITY_ID", severityJson.getLong("SERVER_VALUE"));
         }

         Long thresholdValue = incidentRuleJson.optLong("THRESHOLD_VALUE", -1L);
         if (thresholdValue > 0L) {
            incidentRuleRow.set("THRESHOLD_VALUE", thresholdValue);
         }

         Long thresholdTimeRange = incidentRuleJson.optLong("THRESHOLD_TIME_RANGE", -1L);
         if (thresholdTimeRange > 0L) {
            incidentRuleRow.set("THRESHOLD_TIME_RANGE", thresholdTimeRange);
         }

         if (incidentRuleJson.has("ASSIGNEE")) {
            JSONObject assigneeData = incidentRuleJson.getJSONObject("ASSIGNEE");
            if (incidentRuleDO.containsTable("ADSIncidentRuleVsUser")) {
               Row incidentRuleVsUserRow = incidentRuleDO.getFirstRow("ADSIncidentRuleVsUser");
               incidentRuleVsUserRow.set("ASSIGN_TO", assigneeData.getLong("SERVER_VALUE"));
               incidentRuleVsUserRow.set("USER_NAME", assigneeData.getString("CLIENT_VALUE"));
               incidentRuleDO.updateRow(incidentRuleVsUserRow);
            } else {
               Row incidentRuleVsUserRow = new Row("ADSIncidentRuleVsUser");
               incidentRuleVsUserRow.set("INCIDENT_RULE_ID", incidentRuleRow.get("INCIDENT_RULE_ID"));
               incidentRuleVsUserRow.set("ASSIGN_TO", assigneeData.getLong("SERVER_VALUE"));
               incidentRuleVsUserRow.set("USER_NAME", assigneeData.getString("CLIENT_VALUE"));
               incidentRuleDO.addRow(incidentRuleVsUserRow);
            }
         }

         if (isUpdateRequest) {
            incidentRuleDO.updateRow(incidentRuleRow);
         } else {
            incidentRuleDO.addRow(incidentRuleRow);
         }

         if (saveIncidentRuleConditions(userID, incidentRuleId, incidentRuleDO, isUpdateRequest, incidentRuleJson)) {
            IncidentAdapterFactory.getIncidentRuleAdapter().preIncidentRuleSave(userID, incidentRuleId, incidentRuleName, isUpdateRequest);
            if (isUpdateRequest) {
               persistence.update(incidentRuleDO);
            } else {
               persistence.add(incidentRuleDO);
            }

            IncidentAdapterFactory.getIncidentRuleAdapter().postIncidentRuleSave(userID, incidentRuleId, incidentRuleName, isUpdateRequest);
            return responseJSON;
         } else if (isUpdateRequest) {
            throw BaseStatusCode.getBaseStatusCode(7432, "ads.incident_rule.error_while_updating_rule");
         } else {
            throw BaseStatusCode.getBaseStatusCode(7431, "ads.incident_rule.error_while_creating_rule");
         }
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427, "ads.incident.invalid_name");
      }
   }

   private static boolean saveIncidentRuleConditions(
      Long userId, Long incidentRuleId, DataObject incidentRuleDO, boolean isUpdateRequest, JSONObject incidentRuleJson
   ) throws BaseStatusCode {
      boolean saveStatus = true;
      HashMap<String, IncidentRuleCriteriaFieldAdapter> fieldAdapterHashMap = IncidentRuleCriteriaFieldsMetaData.getInstance().getFieldNameVsAdapterMap();
      JSONObject ruleCriteriaJson = new JSONObject(incidentRuleJson.optString("RULE_CRITERIA", "{}"));
      if (ruleCriteriaJson.length() == 0) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      } else {
         if (isUpdateRequest) {
            IncidentAdapterFactory.getIncidentRuleAdapter().clearExistingRuleCriteria(incidentRuleId, incidentRuleDO);
         }

         JSONArray ruleCriteriaArray = ruleCriteriaJson.getJSONArray("crit").getJSONObject(0).getJSONArray("crit");

         for (int i = 0; i < ruleCriteriaArray.length(); i++) {
            JSONObject ruleCriteriaObject = ruleCriteriaArray.getJSONObject(i);
            String key = ruleCriteriaObject.getString("key");
            IncidentRuleCriteriaFieldAdapter incidentRuleCriteriaFieldAdapter = fieldAdapterHashMap.get(key);
            if (incidentRuleCriteriaFieldAdapter == null
               || !incidentRuleCriteriaFieldAdapter.saveRuleCriteria(userId, incidentRuleId, incidentRuleDO, ruleCriteriaObject, i)) {
               saveStatus = false;
               break;
            }
         }

         return saveStatus;
      }
   }

   public static JSONObject deleteIncidentRules(Long userID, Long[] incidentRuleIds) throws DataAccessException {
      JSONObject responseJSON = new JSONObject();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidentRules"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_ID"));
      Criteria deleteCriteria = new Criteria(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_ID"), incidentRuleIds, 8);
      selectQuery.setCriteria(deleteCriteria);
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (dataObject.containsTable("ADSIncidentRules")) {
         Iterator<Row> incidentRuleRows = dataObject.getRows("ADSIncidentRules");
         ArrayList<String> incidentRuleNames = new ArrayList<>();

         while (incidentRuleRows.hasNext()) {
            Row incidentRuleRow = incidentRuleRows.next();
            String incidentRuleName = (String)incidentRuleRow.get("INCIDENT_RULE_NAME");
            incidentRuleNames.add(incidentRuleName);
         }

         dataObject.deleteRows("ADSIncidentRules", deleteCriteria);
         DBHandler.getPersistenceObject().update(dataObject);
         IncidentAdapterFactory.getIncidentRuleAdapter().deleteIncidentRules(userID, incidentRuleIds, incidentRuleNames);
      }

      return responseJSON;
   }

   public static boolean enableOrDisableIncidentRules(Long userID, Long[] incidentRuleIds, boolean enableStatus) throws DataAccessException, BaseStatusCode {
      boolean isUpdated = false;
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidentRules"));
      Criteria updateCriteria = new Criteria(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_ID"), incidentRuleIds, 8);
      selectQuery.setCriteria(updateCriteria);
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentRules", "IS_ENABLED"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_NAME"));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (dataObject.containsTable("ADSIncidentRules")) {
         ArrayList<String> incidentRuleNames = new ArrayList<>();
         Iterator<Row> incidentRuleRows = dataObject.getRows("ADSIncidentRules");

         while (incidentRuleRows.hasNext()) {
            Row incidentRuleRow = incidentRuleRows.next();
            String incidentRuleName = (String)incidentRuleRow.get("INCIDENT_RULE_NAME");
            incidentRuleNames.add(incidentRuleName);
            incidentRuleRow.set("IS_ENABLED", enableStatus);
            dataObject.updateRow(incidentRuleRow);
         }

         DBHandler.getPersistenceObject().update(dataObject);
         isUpdated = IncidentAdapterFactory.getIncidentRuleAdapter().enableOrDisableRules(userID, incidentRuleIds, incidentRuleNames, enableStatus);
      }

      return isUpdated;
   }
}
