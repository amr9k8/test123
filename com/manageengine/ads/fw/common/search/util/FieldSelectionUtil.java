package com.manageengine.ads.fw.common.search.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldUtil;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.adapters.SearchCustomizationAdapter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.MissingResourceException;
import org.json.JSONArray;
import org.json.JSONObject;

public class FieldSelectionUtil {
   public static HashMap<String, ArrayList<String>> formattedSelectedFields(DataObject fieldsDO) throws Exception {
      HashMap<String, ArrayList<String>> currentFields = new HashMap<>();
      DataObject logtypeDO = LogtypeFieldUtil.getLogtypesAndFieldsDO(true, true);
      Iterator logTypesIterator = logtypeDO.getRows("ADSLogTypes");

      while (logTypesIterator.hasNext()) {
         Row logTypeRow = (Row)logTypesIterator.next();
         String logType = (String)logTypeRow.get("SERVER_VALUE");
         long logTypeID = (Long)logTypeRow.get("LOGTYPE_ID");
         ArrayList<String> fields = new ArrayList<>();
         fieldsDO.sortRows("ADSLogTypeVsFieldVsUser", new SortColumn[]{new SortColumn(Column.getColumn("ADSLogTypeVsFieldVsUser", "PRIORITY"), true)});
         Iterator selectedFieldsIterator = fieldsDO.getRows(
            "ADSLogTypeVsFieldVsUser", new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeID, 0)
         );

         while (selectedFieldsIterator.hasNext()) {
            Row selectedFieldsRow = (Row)selectedFieldsIterator.next();
            long mapID = (Long)selectedFieldsRow.get("MAP_ID");
            Row userSelectedFields = fieldsDO.getRow("ADSLogTypeVsFieldVsUser", new Criteria(Column.getColumn("ADSLogTypeVsFieldVsUser", "MAP_ID"), mapID, 0));
            if (userSelectedFields != null) {
               Row fieldRow = fieldsDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSLogTypeVsFields", "MAP_ID"), mapID, 0));
               String fieldName = (String)fieldRow.get("NAME");
               if (!fields.contains(fieldName)) {
                  fields.add(fieldName);
               }
            }
         }

         if (fields.isEmpty()) {
            Iterator defaultFieldsIterator = logtypeDO.getRows(
               "ADSLogTypeVsFields",
               new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeID, 0)
                  .and(Column.getColumn("ADSLogTypeVsFields", "IS_VIEW_FIELD"), true, 0)
            );

            while (defaultFieldsIterator.hasNext()) {
               Row defaultFieldRow = (Row)defaultFieldsIterator.next();
               long fieldID = (Long)defaultFieldRow.get("FIELD_ID");
               Row fieldRow = logtypeDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldID, 0));
               String fieldName = (String)fieldRow.get("NAME");
               if (!fields.contains(fieldName)) {
                  fields.add(fieldName);
               }
            }
         }

         for (String defaultField : SearchDataFactory.SEARCH_DEFAULT_FIELDS) {
            if (!fields.contains(defaultField)) {
               fields.add(defaultField);
            }
         }

         currentFields.put(logType, fields);
      }

      return currentFields;
   }

   public static SelectQuery getSelectedFieldQuery(long userID) {
      SelectQuery fieldsSelectQuery = new SelectQueryImpl(Table.getTable("ADSLogTypeVsFields"));
      fieldsSelectQuery.addSelectColumn(Column.getColumn("ADSLogTypeVsFields", "*"));
      fieldsSelectQuery.addJoin(new Join("ADSLogTypeVsFields", "ADSLogTypes", new String[]{"LOGTYPE_ID"}, new String[]{"LOGTYPE_ID"}, 1));
      fieldsSelectQuery.addSelectColumn(Column.getColumn("ADSLogTypes", "*"));
      fieldsSelectQuery.addJoin(new Join("ADSLogTypeVsFields", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      fieldsSelectQuery.addSelectColumn(Column.getColumn("ADSFields", "*"));
      fieldsSelectQuery.addJoin(new Join("ADSLogTypeVsFields", "ADSLogTypeVsFieldVsUser", new String[]{"MAP_ID"}, new String[]{"MAP_ID"}, 1));
      fieldsSelectQuery.addSelectColumn(Column.getColumn("ADSLogTypeVsFieldVsUser", "*"));
      fieldsSelectQuery.setCriteria(new Criteria(Column.getColumn("ADSLogTypeVsFieldVsUser", "USER_ID"), userID, 0));
      fieldsSelectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSLogTypeVsFieldVsUser", "PRIORITY"), true));
      return fieldsSelectQuery;
   }

   public static JSONObject getFormattedLogTypeVsFields(DataObject logTypeFieldDO) throws Exception {
      JSONObject formattedFieldDetails = new JSONObject();
      JSONArray formattedLogTypes = new JSONArray();
      JSONObject formattedAvailableFields = new JSONObject();
      SearchCustomizationAdapter searchCustomizationAdapter = SearchDataFactory.getSearchProductCustomizationImpl(true);
      Iterator<?> logtypeIterator = logTypeFieldDO.getRows("ADSLogTypes");
      HashMap<Long, JSONObject> fieldIdVsFieldObj = new HashMap<>();

      while (logtypeIterator.hasNext()) {
         JSONArray availableFieldsList = new JSONArray();
         Row logtype = (Row)logtypeIterator.next();
         String logtypeServerValue = (String)logtype.get("SERVER_VALUE");
         boolean showLogtype = true;
         if (searchCustomizationAdapter != null) {
            showLogtype = !(Boolean)logtype.get("IS_PREDEFINED") || searchCustomizationAdapter.showLogtype((String)logtype.get("SERVER_VALUE"));
         }

         if (showLogtype) {
            Long logTypeId = (Long)logtype.get("LOGTYPE_ID");
            String logtypeName = (String)logtype.get("NAME");

            try {
               logtypeName = I18N.getInstance().getBundle().getString(logtypeName);
            } catch (MissingResourceException var20) {
            }

            JSONObject logtypeObject = new JSONObject();
            logtypeObject.put("id", logtypeServerValue);
            logtypeObject.put("logtype_id", logTypeId);
            logtypeObject.put("title", logtypeName);
            formattedLogTypes.put(logtypeObject);
            Iterator<?> logTypeFieldsIterator = logTypeFieldDO.getRows(
               "ADSLogTypeVsFields", new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeId, 0)
            );

            while (logTypeFieldsIterator.hasNext()) {
               Row logTypeFieldRow = (Row)logTypeFieldsIterator.next();
               Long fieldId = (Long)logTypeFieldRow.get("FIELD_ID");
               JSONObject fieldObject = new JSONObject();
               if (fieldIdVsFieldObj.containsKey(fieldId)) {
                  fieldObject = fieldIdVsFieldObj.get(fieldId);
               } else {
                  String fieldName = (String)logTypeFieldDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldId, 0))
                     .get("NAME");
                  String fieldDisplayName = (String)logTypeFieldDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldId, 0))
                     .get("DISPLAY_NAME");
                  if (!SearchDataFactory.FIELD_SELECTION_EXCLUDED_FIELDS.contains(fieldName)) {
                     fieldObject.put("id", fieldId);
                     fieldObject.put("NAME", fieldName);
                     fieldObject.put("title", fieldDisplayName);
                  }

                  fieldIdVsFieldObj.put(fieldId, fieldObject);
               }

               if (fieldObject.length() != 0) {
                  availableFieldsList.put(fieldObject);
               }
            }

            formattedAvailableFields.put(String.valueOf(logTypeId), availableFieldsList);
         }
      }

      formattedFieldDetails.put("FIELD_SELECTION_LOG_TYPES", formattedLogTypes);
      formattedFieldDetails.put("AVAILABLE_FIELDS", formattedAvailableFields);
      return formattedFieldDetails;
   }
}
