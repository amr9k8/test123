package com.manageengine.ads.fw.common.incident.data.repository;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.incident.adapter.IncidentRuleCriteriaFieldAdapter;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentRuleCriteriaFieldsMetaData {
   private static final Logger LOGGER = Logger.getLogger(IncidentRuleCriteriaFieldsMetaData.class.getName());
   private static JSONArray criteriaFieldsData;
   private static JSONObject criteriaFieldOptionsData;
   private static HashMap<String, IncidentRuleCriteriaFieldAdapter> fieldNameVsAdapterMap;
   private static final IncidentRuleCriteriaFieldsMetaData INCIDENT_RULE_CRITERIA_FIELDS_META_DATA = new IncidentRuleCriteriaFieldsMetaData();

   public static IncidentRuleCriteriaFieldsMetaData getInstance() {
      return INCIDENT_RULE_CRITERIA_FIELDS_META_DATA;
   }

   private IncidentRuleCriteriaFieldsMetaData() {
      try {
         this.populateCriteriaFieldsData();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while populating incident rule criteria meta data : ", (Throwable)var2);
      }
   }

   private void populateCriteriaFieldsData() throws DataAccessException {
      String[] criteriaFieldTypeIdArray = new String[]{"CRITERIA_FIELD_TYPE_ID"};
      String[] criteriaFieldIdArray = new String[]{"CRITERIA_FIELD_ID"};
      String[] optionsIdArray = new String[]{"OPTION_ID"};
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIncidentRuleCriteriaFieldDetails"));
      selectQuery.addJoin(
         new Join("ADSIncidentRuleCriteriaFieldDetails", "ADSIncidentRuleCriteriaFieldTypes", criteriaFieldTypeIdArray, criteriaFieldTypeIdArray, 1)
      );
      selectQuery.addJoin(
         new Join("ADSIncidentRuleCriteriaFieldDetails", "ADSIncidentRuleCriteriaFieldVsOptions", criteriaFieldIdArray, criteriaFieldIdArray, 1)
      );
      selectQuery.addJoin(new Join("ADSIncidentRuleCriteriaFieldVsOptions", "ADSIncidentRuleCriteriaFieldComparisonOptions", optionsIdArray, optionsIdArray, 1));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (dataObject.containsTable("ADSIncidentRuleCriteriaFieldDetails")) {
         Iterator<Row> fieldsDetailsIterator = dataObject.getRows("ADSIncidentRuleCriteriaFieldDetails");
         criteriaFieldsData = new JSONArray();
         criteriaFieldOptionsData = new JSONObject();
         fieldNameVsAdapterMap = new HashMap<>();

         while (fieldsDetailsIterator.hasNext()) {
            Row fieldDetailsRow = fieldsDetailsIterator.next();
            JSONObject fieldDataObject = new JSONObject();
            String criteriaFieldName = (String)fieldDetailsRow.get("CRITERIA_FIELD_NAME");
            fieldDataObject.put("id", criteriaFieldName);
            fieldDataObject.put("title", fieldDetailsRow.get("CRITERIA_FIELD_DISPLAY_NAME"));
            Long fieldTypeId = (Long)fieldDetailsRow.get("CRITERIA_FIELD_TYPE_ID");
            Row fieldTypeRow = dataObject.getRow(
               "ADSIncidentRuleCriteriaFieldTypes",
               new Criteria(Column.getColumn("ADSIncidentRuleCriteriaFieldTypes", "CRITERIA_FIELD_TYPE_ID"), fieldTypeId, 0)
            );
            String fieldType = (String)fieldTypeRow.get("CRITERIA_FIELD_TYPE");
            fieldDataObject.put("type", fieldTypeRow.get("FIELD_TYPE_CLIENT_ID"));
            String handlerClass = (String)fieldDetailsRow.get("CRITERIA_FIELD_HANDLER_CLASS");
            if (!StringUtil.isNullOrEmpty(handlerClass)) {
               try {
                  fieldNameVsAdapterMap.put(
                     criteriaFieldName,
                     (IncidentRuleCriteriaFieldAdapter)new WhitelistedReflectionHandler()
                        .forName(handlerClass, "", IncidentRuleCriteriaFieldAdapter.class.getName())
                        .newInstance()
                  );
               } catch (IllegalAccessException | InstantiationException | ClassNotFoundException var26) {
                  LOGGER.log(Level.SEVERE, "Exception while creating incident criteria field adapter class : ", (Throwable)var26);
               }
            }

            Long fieldId = (Long)fieldDetailsRow.get("CRITERIA_FIELD_ID");
            Iterator<Row> fieldVsOptionRows = dataObject.getRows(
               "ADSIncidentRuleCriteriaFieldVsOptions",
               new Criteria(Column.getColumn("ADSIncidentRuleCriteriaFieldVsOptions", "CRITERIA_FIELD_ID"), fieldId, 0)
            );

            while (fieldVsOptionRows.hasNext()) {
               Row fieldVsOptionRow = fieldVsOptionRows.next();
               Long optionId = (Long)fieldVsOptionRow.get("OPTION_ID");
               Row optionRow = dataObject.getRow(
                  "ADSIncidentRuleCriteriaFieldComparisonOptions",
                  new Criteria(Column.getColumn("ADSIncidentRuleCriteriaFieldComparisonOptions", "OPTION_ID"), optionId, 0)
               );
               Integer optionValue = (Integer)optionRow.get("OPTION_CLIENT_ID");
               JSONObject overallOptionsObject = criteriaFieldOptionsData.optJSONObject(fieldType);
               if (overallOptionsObject == null) {
                  overallOptionsObject = new JSONObject();
                  JSONArray optionsArray = new JSONArray();
                  JSONObject optionObject = new JSONObject();
                  optionObject.put("value", optionValue);
                  optionObject.put("title", optionRow.get("OPTION"));
                  optionsArray.put(optionObject);
                  overallOptionsObject.put("options", optionsArray);
                  criteriaFieldOptionsData.put(fieldType, overallOptionsObject);
               } else {
                  boolean isOptionExist = false;
                  JSONArray optionsArray = overallOptionsObject.getJSONArray("options");
                  int i = 0;

                  while (true) {
                     if (i < optionsArray.length()) {
                        JSONObject optionObject = optionsArray.getJSONObject(i);
                        Integer optionValueFromObject = optionObject.optInt("value", -1);
                        if (optionValueFromObject <= 0) {
                           i++;
                           continue;
                        }

                        isOptionExist = true;
                     }

                     if (!isOptionExist) {
                        JSONObject optionObject = new JSONObject();
                        optionObject.put("value", optionValue);
                        optionObject.put("title", optionRow.get("OPTION"));
                        optionsArray.put(optionObject);
                     }
                     break;
                  }
               }
            }

            criteriaFieldsData.put(fieldDataObject);
         }
      }
   }

   public JSONArray getCriteriaFieldsData() throws DataAccessException {
      if (criteriaFieldsData == null || criteriaFieldsData.length() == 0) {
         this.populateCriteriaFieldsData();
      }

      return new JSONArray(criteriaFieldsData.toString());
   }

   public JSONObject getCriteriaFieldOptions() throws DataAccessException {
      if (criteriaFieldOptionsData == null || criteriaFieldOptionsData.length() == 0) {
         this.populateCriteriaFieldsData();
      }

      return new JSONObject(criteriaFieldOptionsData.toString());
   }

   public IncidentRuleCriteriaFieldAdapter getIncidentCriteriaFieldAdapter(String criteriaFieldName) {
      if (fieldNameVsAdapterMap == null || fieldNameVsAdapterMap.size() == 0) {
         try {
            this.populateCriteriaFieldsData();
         } catch (DataAccessException var3) {
            LOGGER.log(Level.SEVERE, "Exception while populating incident rule criteria meta data : ", (Throwable)var3);
         }
      }

      return fieldNameVsAdapterMap.get(criteriaFieldName);
   }

   public HashMap getFieldNameVsAdapterMap() {
      return fieldNameVsAdapterMap;
   }
}
