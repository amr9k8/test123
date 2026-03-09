package com.manageengine.ads.fw.common.incident.data.provider;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.adapter.IncidentRuleCriteriaFieldAdapter;
import com.manageengine.ads.fw.common.incident.data.repository.IncidentRuleCriteriaFieldsMetaData;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentRuleDataProvider {
   private static final Logger LOGGER = Logger.getLogger(IncidentRuleDataProvider.class.getName());

   public static JSONObject getIncidentRuleDetails(Long userId, Long incidentRuleId, ADSResourceBundle adsResourceBundle) throws DataAccessException, BaseStatusCode {
      JSONObject incidentRuleDetails = new JSONObject();
      SelectQuery selectQuery = IncidentDBUtil.getIncidentRuleSelectQuery(
         null, new Criteria(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_ID"), incidentRuleId, 0)
      );
      IncidentAdapterFactory.getIncidentRuleAdapter().modifyRuleSelectQuery(selectQuery);
      DataObject incidentRuleDO = DBHandler.getPersistenceObject().get(selectQuery);
      if (!incidentRuleDO.containsTable("ADSIncidentRules")) {
         throw BaseStatusCode.getBaseStatusCode(7430);
      } else {
         Row incidentRuleRow = incidentRuleDO.getFirstRow("ADSIncidentRules");
         incidentRuleDetails.put("INCIDENT_RULE_ID", incidentRuleRow.get("INCIDENT_RULE_ID"));
         incidentRuleDetails.put("INCIDENT_RULE_NAME", incidentRuleRow.get("INCIDENT_RULE_NAME"));
         incidentRuleDetails.put("INCIDENT_RULE_DESCRIPTION", incidentRuleRow.get("INCIDENT_RULE_DESCRIPTION"));
         incidentRuleDetails.put("THRESHOLD_VALUE", incidentRuleRow.get("THRESHOLD_VALUE"));
         incidentRuleDetails.put("THRESHOLD_TIME_RANGE", incidentRuleRow.get("THRESHOLD_TIME_RANGE"));
         if (incidentRuleDO.containsTable("ADSIncidentSeverity")) {
            Row incidentSeverityRow = incidentRuleDO.getFirstRow("ADSIncidentSeverity");
            JSONObject incidentSeverityData = new JSONObject();
            incidentSeverityData.put("SERVER_VALUE", incidentSeverityRow.get("SEVERITY_ID"));
            if ((Boolean)incidentSeverityRow.get("IS_CUSTOMIZED")) {
               incidentSeverityData.put("CLIENT_VALUE", incidentSeverityRow.get("SEVERITY"));
            } else {
               incidentSeverityData.put("CLIENT_VALUE", adsResourceBundle.getString((String)incidentSeverityRow.get("SEVERITY")));
            }

            incidentRuleDetails.put("SEVERITY", incidentSeverityData);
         }

         if (incidentRuleDO.containsTable("ADSIncidentRuleVsUser")) {
            Row incidentRuleVsUserRow = incidentRuleDO.getFirstRow("ADSIncidentRuleVsUser");
            JSONObject incidentRuleAssigneeData = new JSONObject();
            incidentRuleAssigneeData.put("SERVER_VALUE", incidentRuleVsUserRow.get("ASSIGN_TO"));
            incidentRuleAssigneeData.put("CLIENT_VALUE", incidentRuleVsUserRow.get("USER_NAME"));
            incidentRuleDetails.put("ASSIGNEE", incidentRuleAssigneeData);
         }

         JSONObject ruleCriteria = new JSONObject();
         ruleCriteria.put("isArr", true);
         ruleCriteria.put("logic", 111);
         JSONObject ruleCriteriaJSON = new JSONObject();
         HashMap<String, IncidentRuleCriteriaFieldAdapter> criteriaFieldAdapterHashMap = IncidentRuleCriteriaFieldsMetaData.getInstance()
            .getFieldNameVsAdapterMap();
         if (criteriaFieldAdapterHashMap != null && criteriaFieldAdapterHashMap.size() > 0) {
            for (Entry<String, IncidentRuleCriteriaFieldAdapter> entry : criteriaFieldAdapterHashMap.entrySet()) {
               IncidentRuleCriteriaFieldAdapter incidentRuleCriteriaFieldAdapter = entry.getValue();
               incidentRuleCriteriaFieldAdapter.getEditRuleCriteria(userId, incidentRuleId, entry.getKey(), incidentRuleDO, ruleCriteriaJSON);
            }
         }

         JSONArray ruleCriteriaArray = JSONUtil.getOrderedJSONArray(ruleCriteriaJSON);
         JSONObject innerRuleCriteria = new JSONObject();
         innerRuleCriteria.put("isArr", true);
         innerRuleCriteria.put("logic", 111);
         innerRuleCriteria.put("crit", ruleCriteriaArray);
         ruleCriteria.put("crit", new JSONArray().put(innerRuleCriteria));
         incidentRuleDetails.put("RULE_CRITERIA", ruleCriteria);
         return incidentRuleDetails;
      }
   }

   public static JSONObject getIncidentRuleCriteriaFieldDetails(Long userId, ADSResourceBundle resourceBundle) throws BaseStatusCode {
      JSONObject fieldDetails = new JSONObject();
      JSONObject fieldGroupObject = new JSONObject().put("value", "").put("title", "");
      JSONArray fieldOptionsArray = getRuleCriteriaFields(userId, resourceBundle);
      fieldGroupObject.put("options", fieldOptionsArray);
      JSONArray fieldGroupArray = new JSONArray().put(fieldGroupObject);
      fieldDetails.put("groups", fieldGroupArray);
      return fieldDetails;
   }

   private static JSONArray getRuleCriteriaFields(Long userId, ADSResourceBundle resourceBundle) throws BaseStatusCode {
      JSONArray fieldsArray = null;

      try {
         fieldsArray = IncidentRuleCriteriaFieldsMetaData.getInstance().getCriteriaFieldsData();

         for (int i = 0; i < fieldsArray.length(); i++) {
            JSONObject fieldObject = fieldsArray.getJSONObject(i);
            String criteriaFieldName = fieldObject.optString("id", null);
            if (criteriaFieldName != null) {
               IncidentRuleCriteriaFieldAdapter incidentRuleCriteriaFieldAdapter = IncidentRuleCriteriaFieldsMetaData.getInstance()
                  .getIncidentCriteriaFieldAdapter(criteriaFieldName);
               incidentRuleCriteriaFieldAdapter.fillFieldValueOptions(userId, fieldObject);
            }

            fieldObject.put("title", resourceBundle.getString(fieldObject.getString("title")));
         }

         return fieldsArray;
      } catch (DataAccessException var7) {
         LOGGER.log(Level.SEVERE, "Exception while populating criteria fields data : ", (Throwable)var7);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static JSONObject getCriteriaFieldComparisonOptions(ADSResourceBundle adsResourceBundle) throws BaseStatusCode {
      try {
         JSONObject criteriaComparisonOptions = IncidentRuleCriteriaFieldsMetaData.getInstance().getCriteriaFieldOptions();
         Iterator keys = criteriaComparisonOptions.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            JSONArray comparisonOptionsArray = criteriaComparisonOptions.getJSONObject(key).getJSONArray("options");

            for (int j = 0; j < comparisonOptionsArray.length(); j++) {
               JSONObject comparisonObject = comparisonOptionsArray.getJSONObject(j);
               comparisonObject.put("title", adsResourceBundle.getString(comparisonObject.getString("title")));
            }
         }

         return criteriaComparisonOptions;
      } catch (DataAccessException var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting criteria comparison options data : ", (Throwable)var7);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }
}
