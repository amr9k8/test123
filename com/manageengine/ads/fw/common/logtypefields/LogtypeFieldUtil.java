package com.manageengine.ads.fw.common.logtypefields;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.reports.util.FieldsUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.search.adapters.LogTypeCacheAdapter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LogtypeFieldUtil {
   private static final Logger LOGGER = Logger.getLogger(LogtypeFieldUtil.class.getName());

   public static JSONObject formatLogtypeDetails(Row logtypeRow) throws JSONException {
      JSONObject logTypeJSON = new JSONObject();
      logTypeJSON.put("LOGTYPE_ID", logtypeRow.get("LOGTYPE_ID"));
      logTypeJSON.put("NAME", logtypeRow.get("NAME"));
      logTypeJSON.put("SERVER_VALUE", logtypeRow.get("SERVER_VALUE"));
      logTypeJSON.put("IS_PREDEFINED", logtypeRow.get("IS_PREDEFINED"));
      logTypeJSON.put("PRIORITY", logtypeRow.get("PRIORITY"));
      return logTypeJSON;
   }

   public static DataObject getDataObject(SelectQuery query) throws Exception {
      return ((LogTypeCacheAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_CACHE_IMPL")).getDataObject(query);
   }

   public static DataObject getLogtypesDO(boolean prioritize, String logtypeName) throws Exception {
      SelectQueryImpl searchLogTypes = new SelectQueryImpl(new Table("ADSLogTypes"));
      searchLogTypes.addSelectColumn(Column.getColumn("ADSLogTypes", "*"));
      if (prioritize) {
         searchLogTypes.addSortColumn(new SortColumn("ADSLogTypes", "PRIORITY", true));
      }

      if (logtypeName != null) {
         Criteria criteria = new Criteria(Column.getColumn("ADSLogTypes", "NAME"), logtypeName, 0)
            .or(new Criteria(Column.getColumn("ADSLogTypes", "SERVER_VALUE"), logtypeName, 0));
         searchLogTypes.setCriteria(criteria);
      }

      return getDataObject(searchLogTypes);
   }

   public static DataObject getFieldsDO(String fieldName) throws Exception {
      return getFieldsDO(fieldName, null);
   }

   public static DataObject getFieldsDO(String fieldName, Criteria criteria) throws Exception {
      SelectQueryImpl fieldSearchQuery = new SelectQueryImpl(new Table("ADSFields"));
      fieldSearchQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
      fieldSearchQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      fieldSearchQuery.addJoin(new Join("ADSFields", "ADSFieldsVsValueProviders", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      fieldSearchQuery.addSelectColumn(Column.getColumn("ADSFields", "*"));
      fieldSearchQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "*"));
      fieldSearchQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "*"));
      fieldSearchQuery.addSelectColumn(Column.getColumn("ADSFieldsVsValueProviders", "*"));
      if (fieldName != null) {
         Criteria finalCriteria;
         if (criteria == null) {
            finalCriteria = new Criteria(Column.getColumn("ADSFields", "NAME"), fieldName, 0, true);
         } else {
            finalCriteria = criteria.and(new Criteria(Column.getColumn("ADSFields", "NAME"), fieldName, 0, true));
         }

         fieldSearchQuery.setCriteria(finalCriteria);
      }

      return getDataObject(fieldSearchQuery);
   }

   public static DataObject getLogtypesAndFieldsDO(String formatName) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("ADSLogTypes", "NAME"), formatName, 0, false)
         .or(new Criteria(Column.getColumn("ADSLogTypes", "SERVER_VALUE"), formatName, 0, false));
      return getLogtypesAndFieldsDO(criteria, false);
   }

   public static DataObject getLogtypesAndFieldsDO(boolean showHiddenFields, boolean prioritize) throws Exception {
      Criteria viewFieldsCriteria = null;
      if (!showHiddenFields) {
         viewFieldsCriteria = new Criteria(Column.getColumn("ADSLogTypeVsFields", "IS_VIEW_FIELD"), true, 0);
      }

      return getLogtypesAndFieldsDO(viewFieldsCriteria, prioritize);
   }

   public static DataObject getLogtypesAndFieldsDO(Criteria additionalCriteria, boolean prioritize) throws Exception {
      SelectQueryImpl searchLogTypes = new SelectQueryImpl(new Table("ADSLogTypes"));
      searchLogTypes.addSelectColumn(Column.getColumn(null, "*"));
      searchLogTypes.addJoin(new Join("ADSLogTypes", "ADSLogTypeVsFields", new String[]{"LOGTYPE_ID"}, new String[]{"LOGTYPE_ID"}, 1));
      searchLogTypes.addJoin(new Join("ADSLogTypeVsFields", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      if (prioritize) {
         searchLogTypes.addSortColumn(new SortColumn("ADSLogTypes", "PRIORITY", true));
      }

      if (additionalCriteria != null) {
         searchLogTypes.setCriteria(additionalCriteria);
      }

      return getDataObject(searchLogTypes);
   }

   public static void updateLogtypeVsFieldTable(String logTypeName, String fieldName, String esType, String runTimeType) throws Exception {
      SelectQueryImpl searchLogTypes = new SelectQueryImpl(new Table("ADSLogTypes"));
      searchLogTypes.addSelectColumn(Column.getColumn("ADSLogTypes", "*"));
      Criteria criteria = new Criteria(Column.getColumn("ADSLogTypes", "SERVER_VALUE"), logTypeName, 0);
      searchLogTypes.setCriteria(criteria);
      DataObject logtypeDO = ((LogTypeCacheAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_CACHE_IMPL")).getDataObject(searchLogTypes);
      boolean isPredefinedLogtype = true;
      if (logtypeDO.isEmpty()) {
         LOGGER.log(Level.INFO, "Adding Logtype {0}", new Object[]{logTypeName});
         DataObject dataObject = new WritableDataObject();
         Row logtypeRow = new Row("ADSLogTypes");
         logtypeRow.set("NAME", logTypeName);
         logtypeRow.set("IS_PREDEFINED", false);
         logtypeRow.set("SERVER_VALUE", logTypeName);
         dataObject.addRow(logtypeRow);
         ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().add(dataObject);
         isPredefinedLogtype = false;
      } else {
         Row row = logtypeDO.getFirstRow("ADSLogTypes");
         isPredefinedLogtype = (Boolean)row.get("IS_PREDEFINED");
      }

      DataObject dataObject = getFieldsDO(fieldName);
      LogtypeFieldHandler handler = new LogtypeFieldHandler();
      Field field;
      if (!dataObject.isEmpty()) {
         Row fieldRow = dataObject.getFirstRow("ADSFields");
         Row adsFieldTypesRow = dataObject.getRow("ADSFieldTypes", fieldRow);
         Row adsFieldRunTimeTypesRow = dataObject.getRow("ADSFieldRunTimeTypes", fieldRow);
         field = new Field(fieldRow, adsFieldTypesRow, adsFieldRunTimeTypesRow);
         if (isPredefinedLogtype && field.isPredefinedField()) {
            return;
         }
      } else {
         field = new Field(fieldName, false, esType, runTimeType);
         handler.addCustomField(field);
      }

      handler.mapFieldToLogtype(field, logTypeName);
   }

   public static Row getFieldTypeRow(String fieldType) throws Exception {
      SelectQueryImpl fieldTypeQuery = new SelectQueryImpl(new Table("ADSFieldTypes"));
      fieldTypeQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "*"));
      if (fieldType != null) {
         Criteria criteria = new Criteria(Column.getColumn("ADSFieldTypes", "FIELD_TYPE"), fieldType, 0);
         fieldTypeQuery.setCriteria(criteria);
      }

      DataObject fieldTypeDO = getDataObject(fieldTypeQuery);
      return !fieldTypeDO.isEmpty() ? fieldTypeDO.getFirstRow("ADSFieldTypes") : null;
   }

   public static Row getFieldRunTimeTypeRow(String fieldType) throws Exception {
      SelectQueryImpl fieldTypeQuery = new SelectQueryImpl(new Table("ADSFieldRunTimeTypes"));
      fieldTypeQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "*"));
      if (fieldType != null) {
         Criteria criteria = new Criteria(Column.getColumn("ADSFieldRunTimeTypes", "RUN_TIME_TYPE"), fieldType, 0);
         fieldTypeQuery.setCriteria(criteria);
      }

      DataObject fieldTypeDO = getDataObject(fieldTypeQuery);
      return !fieldTypeDO.isEmpty() ? fieldTypeDO.getFirstRow("ADSFieldRunTimeTypes") : null;
   }

   public static JSONObject getFieldTypeAndOptions(DataObject dataObject, String fieldName) throws Exception {
      JSONObject returnJSON = new JSONObject();
      Row adsFieldRow = dataObject.getRow("ADSFields", new Criteria(Column.getColumn("ADSFields", "NAME"), fieldName, 0));
      if (adsFieldRow != null) {
         Long fieldId = (Long)adsFieldRow.get("FIELD_ID");
         Row adsFieldvalueprovidersRow = dataObject.getRow("ADSFieldsVsValueProviders", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldId, 0));
         Row adsFieldruntimetypesRow = dataObject.getRow("ADSFieldRunTimeTypes", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldId, 0));
         returnJSON.put("runtimetype", adsFieldruntimetypesRow.get("RUN_TIME_TYPE"));
         if (adsFieldvalueprovidersRow != null) {
            JSONObject fieldValues = null;
            String className = (String)adsFieldvalueprovidersRow.get("VALUE_PROVIDER_CLASS");
            FieldValueProvider valueProviderClass = (FieldValueProvider)Class.forName(className).newInstance();
            fieldValues = valueProviderClass.getValueList(fieldId);
            Iterator fieldValuesKey = fieldValues.keys();
            if (fieldValuesKey.hasNext()) {
               String keyName = (String)fieldValuesKey.next();
               returnJSON.put("options", fieldValues.get(keyName));
            }
         }
      }

      return returnJSON;
   }

   public static DataObject getFieldTypeDataobject() throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSFields"));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 2));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldsVsValueProviders", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      return DBHandler.getPersistence().get(selectQuery);
   }

   public static JSONArray getCustomClassFieldValues(Long fieldId, DataObject customClassDO) throws Exception {
      JSONObject fieldValues = new JSONObject();
      JSONArray fieldValuesArr = new JSONArray();
      Criteria customClassCriteria = new Criteria(Column.getColumn("ADSFieldsVsValueProviders", "FIELD_ID"), fieldId, 0);
      Iterator<?> optionsIterator = customClassDO.getRows("ADSFieldsVsValueProviders", customClassCriteria);
      if (optionsIterator.hasNext()) {
         Row r = (Row)optionsIterator.next();
         String className = (String)r.get("VALUE_PROVIDER_CLASS");
         WhitelistedReflectionHandler whitelistedReflectionHandler = new WhitelistedReflectionHandler();
         FieldValueProvider valueProviderClass = (FieldValueProvider)whitelistedReflectionHandler.forName(className, "", FieldValueProvider.class.getName())
            .newInstance();
         fieldValues = valueProviderClass.getValueList(fieldId);
      }

      Iterator<String> fieldValuesKey = fieldValues.keys();
      if (fieldValuesKey.hasNext()) {
         String key = fieldValuesKey.next();
         fieldValuesArr = (JSONArray)fieldValues.get(key);
      }

      return fieldValuesArr;
   }

   public static Map<String, String> getCustomFieldNameToDisplayNameMap() throws Exception {
      Map<String, String> customADSFields = new HashMap<>();
      SelectQuery adsSelectQuery = new SelectQueryImpl(Table.getTable("ADSFields"));
      adsSelectQuery.setCriteria(new Criteria(Column.getColumn("ADSFields", "IS_PREDEFINED"), false, 0));
      adsSelectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_ID"));
      adsSelectQuery.addSelectColumn(Column.getColumn("ADSFields", "NAME"));
      adsSelectQuery.addSelectColumn(Column.getColumn("ADSFields", "DISPLAY_NAME"));
      DataObject customADSFieldsDO = getDataObject(adsSelectQuery);
      Iterator<Row> iterator = customADSFieldsDO.getRows("ADSFields");

      while (iterator.hasNext()) {
         Row row = iterator.next();
         String fieldName = (String)row.get("NAME");
         String displayName = (String)row.get("DISPLAY_NAME");
         if (displayName == null) {
            displayName = fieldName;
         }

         customADSFields.put(fieldName, displayName);
      }

      return customADSFields;
   }

   private static LogTypeCacheAdapter getLogTypeCacheAdapter() throws Exception {
      return (LogTypeCacheAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_CACHE_IMPL");
   }

   public static Collection<Field> mapCustomFieldsToLogType(Collection<Field> fields, String formatName) throws Exception {
      List<String> tableNames = Arrays.asList("ADSFields", "ADSFieldTypes", "ADSFieldRunTimeTypes");
      boolean[] boolArray = new boolean[]{false, true, true};
      String[] fieldArray = new String[fields.size()];
      List<Field> newFields = new ArrayList<>();
      int i = 0;

      for (Field field : fields) {
         fieldArray[i++] = field.getName();
      }

      Criteria criteria = new Criteria(Column.getColumn("ADSFields", "NAME"), fieldArray, 8, true);
      SelectQuery selectQuery = QueryConstructor.get(tableNames, boolArray, criteria);
      DataObject dataObject = getLogTypeCacheAdapter().getWritableDataObject(selectQuery);
      Collection<Long> adsFieldIds = new HashSet<>();

      for (Field field : fields) {
         Long fieldTypeId = FieldsUtil.getFieldTypeId(dataObject, field.getEsType());
         Criteria fieldCriteria = new Criteria(Column.getColumn("ADSFields", "NAME"), field.getName(), 0, true);
         fieldCriteria = fieldCriteria.and(new Criteria(Column.getColumn("ADSFields", "FIELD_TYPE_ID"), fieldTypeId, 0));
         fieldCriteria = fieldCriteria.and(new Criteria(Column.getColumn("ADSFields", "IS_PREDEFINED"), field.isPredefinedField(), 0));
         Iterator<?> iterator = dataObject.getRows("ADSFields", fieldCriteria);
         if (!iterator.hasNext()) {
            Row newFieldRow = new Row("ADSFields");
            newFieldRow.set("NAME", field.getName());
            newFieldRow.set("DISPLAY_NAME", field.getDisplayName());
            newFieldRow.set("IS_PREDEFINED", false);
            newFieldRow.set("RUN_TIME_TYPE_ID", FieldsUtil.getRunTimeTypeId(dataObject, field.getRunTimeType()));
            newFieldRow.set("FIELD_TYPE_ID", fieldTypeId);
            Long fieldId = (Long)DBUtilHandler.generateUniqueId("ADSFields", "FIELD_ID");
            newFieldRow.set("FIELD_ID", fieldId);
            adsFieldIds.add(fieldId);
            dataObject.addRow(newFieldRow);
            newFields.add(new Field(newFieldRow));
         } else {
            Row existingField = (Row)iterator.next();
            Long fieldId = (Long)existingField.get("FIELD_ID");
            adsFieldIds.add(fieldId);
         }
      }

      DataObject logTypeDataObject = getLogtypesDO(false, formatName);
      Long logTypeId;
      if (logTypeDataObject.isEmpty()) {
         Row newLogTypeRow = new Row("ADSLogTypes");
         DataAccess.generateValues(newLogTypeRow);
         newLogTypeRow.set("NAME", formatName);
         newLogTypeRow.set("SERVER_VALUE", formatName);
         newLogTypeRow.set("IS_PREDEFINED", false);
         logTypeId = (Long)newLogTypeRow.get("LOGTYPE_ID");
         dataObject.addRow(newLogTypeRow);
      } else {
         Row logTypeRow = logTypeDataObject.getFirstRow("ADSLogTypes");
         logTypeId = (Long)logTypeRow.get("LOGTYPE_ID");
      }

      SelectQueryImpl mapQuery = new SelectQueryImpl(new Table("ADSLogTypeVsFields"));
      mapQuery.addSelectColumn(Column.getColumn("ADSLogTypeVsFields", "*"));
      mapQuery.setCriteria(new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeId, 0));
      DataObject mapDataObject = getLogTypeCacheAdapter().getWritableDataObject(mapQuery);

      for (Long fieldId : adsFieldIds) {
         Iterator<?> rows = mapDataObject.getRows("ADSLogTypeVsFields", new Criteria(Column.getColumn("ADSLogTypeVsFields", "FIELD_ID"), fieldId, 0));
         if (!rows.hasNext()) {
            Row mapRow = new Row("ADSLogTypeVsFields");
            mapRow.set("IS_INDEXED_FIELD", true);
            mapRow.set("IS_VIEW_FIELD", true);
            mapRow.set("FIELD_ID", fieldId);
            mapRow.set("LOGTYPE_ID", logTypeId);
            dataObject.addRow(mapRow);
         }
      }

      getLogTypeCacheAdapter().update(dataObject);
      return newFields;
   }

   public static Collection<Field> removeCustomFieldsFromLogType(Collection<Field> fields, String logTypeName) throws Exception {
      String[] fieldArray = new String[fields.size()];
      int i = 0;

      for (Field field : fields) {
         fieldArray[i++] = field.getName();
      }

      List<Field> deletedFields = new ArrayList<>();
      List<String> tableNames = Arrays.asList("ADSLogTypes", "ADSLogTypeVsFields", "ADSFields");
      boolean[] boolArray = new boolean[]{false, true, true};
      Criteria adsFieldCustomCriteria = new Criteria(Column.getColumn("ADSFields", "IS_PREDEFINED"), false, 0);
      Criteria criteria = adsFieldCustomCriteria.and(new Criteria(Column.getColumn("ADSFields", "NAME"), fieldArray, 8, true));
      SelectQuery selectQuery = QueryConstructor.get(tableNames, boolArray, criteria);
      DataObject dataObject = getLogTypeCacheAdapter().getWritableDataObject(selectQuery);
      if (!dataObject.isEmpty()) {
         int size = dataObject.size("ADSLogTypeVsFields");
         if (size <= 1) {
            dataObject.deleteRows("ADSFields", (Criteria)null);
            getLogTypeCacheAdapter().update(dataObject);
            deletedFields.addAll(fields);
         } else {
            Criteria logTypeCriteria = new Criteria(Column.getColumn("ADSLogTypes", "NAME"), logTypeName, 0)
               .or(new Criteria(Column.getColumn("ADSLogTypes", "SERVER_VALUE"), logTypeName, 0));
            Iterator<Row> iterator = dataObject.getRows("ADSLogTypes", logTypeCriteria);
            if (iterator.hasNext()) {
               Long logtypeId = (Long)iterator.next().get("LOGTYPE_ID");
               Iterator<?> fieldRows = dataObject.getRows("ADSFields");
               List<Long> fieldIdList = new ArrayList<>();
               List<Long> fieldsToBeDeleted = new ArrayList<>();

               while (fieldRows.hasNext()) {
                  Row fieldRow = (Row)fieldRows.next();
                  Long fieldId = (Long)fieldRow.get("FIELD_ID");
                  fieldIdList.add(fieldId);
                  Iterator<?> mappingRows = dataObject.getRows(
                     "ADSLogTypeVsFields", new Criteria(Column.getColumn("ADSLogTypeVsFields", "FIELD_ID"), fieldId, 0)
                  );
                  int iteratorSize = 0;

                  while (mappingRows.hasNext()) {
                     if (++iteratorSize > 1) {
                        break;
                     }

                     mappingRows.next();
                  }

                  if (iteratorSize <= 1) {
                     fieldsToBeDeleted.add(fieldId);
                     deletedFields.add(new Field(fieldRow));
                  }
               }

               Criteria mapDeleteCriteria = new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logtypeId, 0)
                  .and(new Criteria(Column.getColumn("ADSLogTypeVsFields", "FIELD_ID"), fieldIdList.toArray(), 8));
               dataObject.deleteRows("ADSLogTypeVsFields", mapDeleteCriteria);
               Criteria fieldDeleteCriteria = new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldsToBeDeleted.toArray(), 8);
               dataObject.deleteRows("ADSFields", fieldDeleteCriteria);
               getLogTypeCacheAdapter().update(dataObject);
            }
         }
      }

      return deletedFields;
   }

   public static int getCustomFieldCount() throws Exception {
      List<String> tableNames = Collections.singletonList("ADSFields");
      Criteria criteria = new Criteria(Column.getColumn("ADSFields", "IS_PREDEFINED"), false, 0);
      SelectQuery selectQuery = QueryConstructor.get(tableNames, criteria);
      return getLogTypeCacheAdapter().getDataObject(selectQuery).size("ADSFields");
   }

   public static int getCustomLogFormatCount() throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLogTypes"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSLogTypes", "IS_PREDEFINED"), false, 0));
      selectQuery.addSelectColumn(Column.getColumn("ADSLogTypes", "LOGTYPE_ID"));
      return getLogTypeCacheAdapter().getDataObject(selectQuery).size("ADSLogTypes");
   }

   public static Criteria getCustomADSFieldCriteria() {
      return new Criteria(Column.getColumn("ADSFields", "IS_PREDEFINED"), false, 0);
   }

   public static Map<Long, String> getFieldIdVsType(Collection<Field> fields) throws Exception {
      List<Long> fieldIdsList = new ArrayList<>();

      for (Field field : fields) {
         fieldIdsList.add(field.getFieldId());
      }

      Map<Long, String> fieldMap = new HashMap<>();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSFields"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFields", "FIELD_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "FIELD_TYPE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "FIELD_TYPE"));
      selectQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldIdsList.toArray(), 8));
      DataObject dataObject = getLogTypeCacheAdapter().getDataObject(selectQuery);
      Iterator<?> iterator = dataObject.getRows("ADSFields");

      while (iterator.hasNext()) {
         Row adsFieldRow = (Row)iterator.next();
         String fieldType = (String)dataObject.getRow("ADSFieldTypes", adsFieldRow).get("FIELD_TYPE");
         fieldMap.put((Long)adsFieldRow.get("FIELD_ID"), fieldType);
      }

      return fieldMap;
   }

   public static Map<LogType, List<Field>> getOrderedLogTypeToFields(Criteria additionalCriteria, List<SortColumn> sortColumns) throws Exception {
      return getLogTypeToFields(additionalCriteria, sortColumns, new LinkedHashMap<>());
   }

   public static Map<LogType, List<Field>> getLogTypeToFields(Criteria additionalCriteria) throws Exception {
      return getLogTypeToFields(additionalCriteria, null, new HashMap<>());
   }

   public static Map<LogType, List<Field>> getLogTypeToFields(Criteria additionalCriteria, List<SortColumn> sortColumns, Map<LogType, List<Field>> logTypeMap) throws Exception {
      List<String> table = Arrays.asList("ADSLogTypes", "ADSLogTypeVsFields", "ADSFields", "ADSFieldTypes", "ADSFieldRunTimeTypes");
      SelectQuery selectQuery = QueryConstructor.get(table, additionalCriteria);
      if (sortColumns != null) {
         selectQuery.addSortColumns(sortColumns);
      }

      DataObject dataObject = getDataObject(selectQuery);
      Iterator<Row> adsLogTypes = dataObject.getRows("ADSLogTypes");

      while (adsLogTypes.hasNext()) {
         Row logTypeRow = adsLogTypes.next();
         Iterator<Row> logTypeVsFields = dataObject.getRows("ADSLogTypeVsFields", logTypeRow);
         List<Field> fields = new ArrayList<>();
         logTypeMap.put(new LogType(logTypeRow), fields);

         while (logTypeVsFields.hasNext()) {
            Row adsLogTypeVsFieldRow = logTypeVsFields.next();
            Row adsFieldRow = dataObject.getRow("ADSFields", adsLogTypeVsFieldRow);
            Row fieldTypeRow = dataObject.getRow("ADSFieldTypes", adsFieldRow);
            Row runTimeTypesRow = dataObject.getRow("ADSFieldRunTimeTypes", adsFieldRow);
            Field field = new Field(adsFieldRow, fieldTypeRow, runTimeTypesRow);
            fields.add(field);
         }
      }

      return logTypeMap;
   }

   public static List<Field> getFields(Criteria additionalCriteria) throws Exception {
      List<Field> fields = new ArrayList<>();
      List<String> table = Arrays.asList("ADSFields", "ADSFieldTypes", "ADSFieldRunTimeTypes");
      SelectQuery selectQuery = QueryConstructor.get(table, additionalCriteria);
      DataObject dataObject = getDataObject(selectQuery);
      Iterator<?> adsFieldIt = dataObject.getRows("ADSFields");

      while (adsFieldIt.hasNext()) {
         Row adsFieldRow = (Row)adsFieldIt.next();
         Row fieldTypeRow = dataObject.getRow("ADSFieldTypes", adsFieldRow);
         Row runTimeTypesRow = dataObject.getRow("ADSFieldRunTimeTypes", adsFieldRow);
         Field field = new Field(adsFieldRow, fieldTypeRow, runTimeTypesRow);
         fields.add(field);
      }

      return fields;
   }

   public static Map<LogType, List<Field>> getLogTypeToCustomFields() throws Exception {
      return getLogTypeToFields(getCustomADSFieldCriteria());
   }

   public static List<Field> getCustomFields() throws Exception {
      List<String> table = Arrays.asList("ADSFields", "ADSFieldTypes", "ADSFieldRunTimeTypes");
      SelectQuery selectQuery = QueryConstructor.get(table, getCustomADSFieldCriteria());
      DataObject dataObject = getDataObject(selectQuery);
      Iterator<Row> adsFields = dataObject.getRows("ADSFields");
      List<Field> fields = new ArrayList<>();

      while (adsFields.hasNext()) {
         Row adsFieldRow = adsFields.next();
         Row fieldTypeRow = dataObject.getRow("ADSFieldTypes", adsFieldRow);
         Row runTimeTypesRow = dataObject.getRow("ADSFieldRunTimeTypes", adsFieldRow);
         Field field = new Field(adsFieldRow, fieldTypeRow, runTimeTypesRow);
         fields.add(field);
      }

      return fields;
   }

   public static List<LogType> getAllLogTypes() throws Exception {
      List<LogType> logTypes = new ArrayList<>();
      DataObject dataObject = getLogtypesDO(false, null);
      Iterator<Row> logTypeIterator = dataObject.getRows("ADSLogTypes");

      while (logTypeIterator.hasNext()) {
         logTypes.add(new LogType(logTypeIterator.next()));
      }

      return logTypes;
   }

   public static LogType getLogType(String logType) throws Exception {
      DataObject logTypesDO = getLogtypesDO(false, logType);
      return !logTypesDO.isEmpty() ? new LogType(logTypesDO.getRow("ADSLogTypes")) : null;
   }

   public static List<Field> getAllFields(Long logTypeId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("ADSLogTypes", "LOGTYPE_ID"), logTypeId, 0);
      Collection<List<Field>> values = getLogTypeToFields(criteria).values();
      Iterator<List<Field>> iterator = values.iterator();
      return iterator.hasNext() ? iterator.next() : Collections.emptyList();
   }

   public static List<Field> getAllFields(Criteria criteria) throws Exception {
      Collection<List<Field>> values = getLogTypeToFields(criteria).values();
      Iterator<List<Field>> iterator = values.iterator();
      return iterator.hasNext() ? iterator.next() : Collections.emptyList();
   }

   public static JSONObject getAdsFieldsVsLogTypes(String serverValueKey, String clientValueKey) throws Exception {
      JSONObject adsFieldsVsLogType = new JSONObject();

      try {
         ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
         DataObject adsFieldsVsLogTypeDO = getLogtypesAndFieldsDO(true, false);
         Iterator adsLogTypeIterator = adsFieldsVsLogTypeDO.getRows("ADSLogTypes");

         while (adsLogTypeIterator.hasNext()) {
            Row adsLogTypeRow = (Row)adsLogTypeIterator.next();
            String adsLogType = ((String)adsLogTypeRow.get("SERVER_VALUE")).toLowerCase();
            JSONArray adsFields = new JSONArray();
            Iterator adsLogTypesVsFieldsIterator = adsFieldsVsLogTypeDO.getRows("ADSLogTypeVsFields", adsLogTypeRow);

            while (adsLogTypesVsFieldsIterator.hasNext()) {
               Row adsLogTypeVsFieldsRow = (Row)adsLogTypesVsFieldsIterator.next();
               Row adsFieldsRow = adsFieldsVsLogTypeDO.getRow("ADSFields", adsLogTypeVsFieldsRow);
               String adsField = (String)adsFieldsRow.get("NAME");
               JSONObject adsFieldJsonObject = new JSONObject();
               adsFieldJsonObject.put(serverValueKey, adsField);
               adsFieldJsonObject.put(clientValueKey, adsResourceBundle.getString(adsField));
               adsFields.put(adsFieldJsonObject);
            }

            adsFieldsVsLogType.put(adsLogType, adsFields);
         }

         return adsFieldsVsLogType;
      } catch (MissingResourceException var14) {
         LOGGER.log(Level.SEVERE, var14.getMessage());
         throw BaseStatusCode.getBaseStatusCode(1003);
      }
   }

   public static JSONArray getAdsLogTypes(String serverValueKey, String clientValueKey) throws Exception {
      JSONArray adsLogTypes = new JSONArray();

      try {
         ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
         DataObject adsLogTypeDO = getLogtypesDO(false, null);
         Iterator adsLogTypeIterator = adsLogTypeDO.getRows("ADSLogTypes");

         while (adsLogTypeIterator.hasNext()) {
            Row adsLogTypeRow = (Row)adsLogTypeIterator.next();
            JSONObject adsLogTypeJsonObject = new JSONObject();
            adsLogTypeJsonObject.put(serverValueKey, adsLogTypeRow.get("SERVER_VALUE").toString().toLowerCase());
            adsLogTypeJsonObject.put(clientValueKey, adsResourceBundle.getString((String)adsLogTypeRow.get("NAME")));
            adsLogTypes.put(adsLogTypeJsonObject);
         }

         return adsLogTypes;
      } catch (MissingResourceException var8) {
         LOGGER.log(Level.SEVERE, var8.getMessage());
         throw BaseStatusCode.getBaseStatusCode(1003);
      }
   }

   public static Long getFieldTypeId(String fieldType) throws Exception {
      Row fieldTypeRow = getFieldTypeRow(fieldType);
      return fieldTypeRow != null ? (Long)fieldTypeRow.get("FIELD_TYPE_ID") : null;
   }

   public static Long getRunTimeTypeId(String runTimeType) throws Exception {
      Row runTimeTypeRow = getFieldRunTimeTypeRow(runTimeType);
      return runTimeTypeRow != null ? (Long)runTimeTypeRow.get("RUN_TIME_TYPE_ID") : null;
   }
}
