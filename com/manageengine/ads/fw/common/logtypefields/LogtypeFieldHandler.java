package com.manageengine.ads.fw.common.logtypefields;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.search.adapters.LogTypeCacheAdapter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogtypeFieldHandler {
   public LogType addLogtype(String logtypeName, boolean isPredefined, String serverValue) throws Exception {
      SelectQueryImpl searchLogTypes = new SelectQueryImpl(new Table("ADSLogTypes"));
      searchLogTypes.addSelectColumn(Column.getColumn("ADSLogTypes", "*"));
      Criteria criteria = new Criteria(Column.getColumn("ADSLogTypes", "SERVER_VALUE"), logtypeName, 0);
      searchLogTypes.setCriteria(criteria);
      DataObject logtypeDO = ((LogTypeCacheAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_CACHE_IMPL")).getDataObject(searchLogTypes);
      if (logtypeDO.isEmpty()) {
         DataObject dataObject = new WritableDataObject();
         Row logtypeRow = new Row("ADSLogTypes");
         logtypeRow.set("NAME", logtypeName);
         logtypeRow.set("IS_PREDEFINED", isPredefined);
         logtypeRow.set("SERVER_VALUE", serverValue);
         dataObject.addRow(logtypeRow);
         logtypeDO = ((LogTypeCacheAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_CACHE_IMPL")).update(dataObject);
      }

      return new LogType(logtypeDO.getRow("ADSLogTypes"));
   }

   public void deleteLogtype(String logtypeName, String serverValue) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("ADSLogTypes", "SERVER_VALUE"), serverValue, 0);
      if (logtypeName != null) {
         criteria.and(new Criteria(Column.getColumn("ADSLogTypes", "NAME"), logtypeName, 0));
      }

      ((LogTypeCacheAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_CACHE_IMPL")).delete(criteria);
   }

   public void updateLogtype(String logtypeName, String serverValue, String newLogtypeName) throws Exception {
      UpdateQueryImpl query = new UpdateQueryImpl("ADSLogTypes");
      Criteria criteria = new Criteria(Column.getColumn("ADSLogTypes", "SERVER_VALUE"), serverValue, 0);
      if (logtypeName != null) {
         criteria.and(new Criteria(Column.getColumn("ADSLogTypes", "NAME"), logtypeName, 0));
      }

      query.setCriteria(criteria);
      query.setUpdateColumn("NAME", newLogtypeName);
      ((LogTypeCacheAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_CACHE_IMPL")).update(query);
   }

   public List getAllLogtypes(boolean prioritize, DataObject dataObject) throws Exception {
      ArrayList<String> logtypes = new ArrayList<>();
      if (dataObject == null) {
         dataObject = LogtypeFieldUtil.getLogtypesDO(prioritize, null);
      }

      Iterator<?> logtypeIterator = dataObject.getRows("ADSLogTypes");

      while (logtypeIterator.hasNext()) {
         Row logtype = (Row)logtypeIterator.next();
         logtypes.add((String)logtype.get("SERVER_VALUE"));
      }

      return logtypes;
   }

   public Map getAllLogtypeServerVsClientValueMap(DataObject dataObject) throws Exception {
      Map<String, String> logtypes = new HashMap<>();
      if (dataObject == null) {
         dataObject = LogtypeFieldUtil.getLogtypesDO(false, null);
      }

      Iterator<?> logtypeIterator = dataObject.getRows("ADSLogTypes");

      while (logtypeIterator.hasNext()) {
         Row logtype = (Row)logtypeIterator.next();
         logtypes.put((String)logtype.get("SERVER_VALUE"), (String)logtype.get("NAME"));
      }

      return logtypes;
   }

   public Map getAllLogTypeDetails() throws Exception {
      Map<Long, JSONObject> logtypes = new HashMap<>();
      DataObject dataObject = LogtypeFieldUtil.getLogtypesDO(false, null);
      Iterator<?> logtypeIterator = dataObject.getRows("ADSLogTypes");

      while (logtypeIterator.hasNext()) {
         Row logtype = (Row)logtypeIterator.next();
         logtypes.put((Long)logtype.get("LOGTYPE_ID"), LogtypeFieldUtil.formatLogtypeDetails(logtype));
      }

      return logtypes;
   }

   public JSONArray getLogtypeDetails(String logtype) throws Exception {
      DataObject dataObject = LogtypeFieldUtil.getLogtypesDO(false, logtype);
      JSONArray result = new JSONArray();
      if (dataObject.isEmpty()) {
         throw new IllegalArgumentException("No logtype present");
      } else {
         Iterator<?> logtypeRows = dataObject.getRows("ADSLogTypes");

         while (logtypeRows.hasNext()) {
            Row logtypeRow = (Row)logtypeRows.next();
            result.put(LogtypeFieldUtil.formatLogtypeDetails(logtypeRow));
         }

         return result;
      }
   }

   public Map getAllLogtypesWithFields(boolean showHiddenFields, boolean prioritize) throws Exception {
      DataObject dataObject = LogtypeFieldUtil.getLogtypesAndFieldsDO(showHiddenFields, prioritize);
      HashMap<String, ArrayList<String>> logtypeIdVsFieldsMap = new HashMap<>();
      Iterator<?> logtypeIterator = dataObject.getRows("ADSLogTypes");

      while (logtypeIterator.hasNext()) {
         Row logtype = (Row)logtypeIterator.next();
         String logtypeName = (String)logtype.get("NAME");
         Long logtypeId = (Long)logtype.get("LOGTYPE_ID");
         ArrayList<String> fieldList = new ArrayList<>();
         Criteria logtypeCrit = new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logtypeId, 0);
         Iterator<?> fieldMapIterator = dataObject.getRows("ADSLogTypeVsFields", logtypeCrit);

         while (fieldMapIterator.hasNext()) {
            Row fieldMap = (Row)fieldMapIterator.next();
            Long fieldId = (Long)fieldMap.get("FIELD_ID");
            Criteria fieldCrit = new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldId, 0);
            Row field = dataObject.getRow("ADSFields", fieldCrit);
            fieldList.add((String)field.get("NAME"));
         }

         logtypeIdVsFieldsMap.put(logtypeName, fieldList);
      }

      return logtypeIdVsFieldsMap;
   }

   public Map getAllLogtypeIDsWithFieldIDs(boolean showHiddenFields, boolean prioritize) throws Exception {
      DataObject dataObject = LogtypeFieldUtil.getLogtypesAndFieldsDO(showHiddenFields, prioritize);
      HashMap<Long, ArrayList<Long>> logtypeIdVsFieldsMap = new HashMap<>();
      Iterator<?> logtypeIterator = dataObject.getRows("ADSLogTypes");

      while (logtypeIterator.hasNext()) {
         Row logtype = (Row)logtypeIterator.next();
         Long logtypeId = (Long)logtype.get("LOGTYPE_ID");
         ArrayList<Long> fieldList = new ArrayList<>();
         Criteria logtypeCrit = new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logtypeId, 0);
         Iterator<?> fieldMapIterator = dataObject.getRows("ADSLogTypeVsFields", logtypeCrit);

         while (fieldMapIterator.hasNext()) {
            Row fieldMap = (Row)fieldMapIterator.next();
            Long fieldId = (Long)fieldMap.get("FIELD_ID");
            Criteria fieldCrit = new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldId, 0);
            Row field = dataObject.getRow("ADSFields", fieldCrit);
            fieldList.add((Long)field.get("FIELD_ID"));
         }

         logtypeIdVsFieldsMap.put(logtypeId, fieldList);
      }

      return logtypeIdVsFieldsMap;
   }

   public List getAllFieldDetails() throws Exception {
      ArrayList<Field> fields = new ArrayList<>();
      SelectQueryImpl fieldsQuery = new SelectQueryImpl(new Table("ADSFields"));
      fieldsQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
      fieldsQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
      fieldsQuery.addSelectColumn(Column.getColumn(null, "*"));
      Criteria mapJoinCriteria = new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), Column.getColumn("ADSLogTypeVsFields", "FIELD_ID"), 0);
      Join mapJoin = new Join("ADSFields", "ADSLogTypeVsFields", mapJoinCriteria, 1);
      fieldsQuery.addJoin(mapJoin);
      Criteria logtypeJoinCriteria = new Criteria(
         Column.getColumn("ADSLogTypeVsFields", "MAP_ID"), Column.getColumn("ADSLogTypeFieldValueOptions", "MAP_ID"), 0
      );
      Join logtypeJoin = new Join("ADSLogTypeVsFields", "ADSLogTypeFieldValueOptions", logtypeJoinCriteria, 1);
      fieldsQuery.addJoin(logtypeJoin);
      DataObject dataObject = LogtypeFieldUtil.getDataObject(fieldsQuery);
      Iterator<?> fieldsIterator = dataObject.getRows("ADSFields");

      while (fieldsIterator.hasNext()) {
         Row fieldRow = (Row)fieldsIterator.next();
         Row adsFieldTypesRow = dataObject.getRow("ADSFieldTypes", fieldRow);
         Row adsFieldRunTimeTypesRow = dataObject.getRow("ADSFieldRunTimeTypes", fieldRow);
         Long fieldId = (Long)fieldRow.get("FIELD_ID");
         Field fieldDetails = new Field(fieldRow, adsFieldTypesRow, adsFieldRunTimeTypesRow);
         Criteria mapCrit = new Criteria(Column.getColumn("ADSLogTypeVsFields", "FIELD_ID"), fieldId, 0);
         Iterator<?> mapIdIterator = dataObject.getRows("ADSLogTypeVsFields", mapCrit);
         ArrayList<Long> mapIDs = new ArrayList<>();

         while (mapIdIterator.hasNext()) {
            Row mapRow = (Row)mapIdIterator.next();
            mapIDs.add((Long)mapRow.get("MAP_ID"));
         }

         if (!mapIDs.isEmpty()) {
            Criteria valueCrit = new Criteria(Column.getColumn("ADSLogTypeFieldValueOptions", "MAP_ID"), mapIDs.toArray(), 8);
            Iterator<?> optionsIterator = dataObject.getRows("ADSLogTypeFieldValueOptions", valueCrit);
            if (optionsIterator.hasNext()) {
               fieldDetails.setOptions(optionsIterator);
            }
         }

         fields.add(fieldDetails);
      }

      return fields;
   }

   public List getAllFieldNames() throws Exception {
      ArrayList<String> fields = new ArrayList<>();
      DataObject dataObject = LogtypeFieldUtil.getFieldsDO(null);
      Iterator<?> fieldsIterator = dataObject.getRows("ADSFields");

      while (fieldsIterator.hasNext()) {
         Row field = (Row)fieldsIterator.next();
         fields.add((String)field.get("NAME"));
      }

      return fields;
   }

   public void addCustomField(Field field) throws Exception {
      DataObject dataObject = LogtypeFieldUtil.getFieldsDO(field.getName());
      Row fieldTypeRow = LogtypeFieldUtil.getFieldTypeRow(field.getEsType());
      Row fieldRunTimeTypeRow = LogtypeFieldUtil.getFieldRunTimeTypeRow(field.getRunTimeType());
      if (!dataObject.isEmpty()) {
         throw new IllegalArgumentException("Field Name: " + field.getName() + " already Exists");
      } else if (fieldTypeRow != null && fieldRunTimeTypeRow != null) {
         Row newField = new Row("ADSFields");
         newField.set("NAME", field.getName());
         newField.set("IS_PREDEFINED", field.isPredefinedField());
         newField.set("FIELD_TYPE_ID", fieldTypeRow.get("FIELD_TYPE_ID"));
         newField.set("RUN_TIME_TYPE_ID", fieldRunTimeTypeRow.get("RUN_TIME_TYPE_ID"));
         dataObject.addRow(newField);
         ((LogTypeCacheAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_CACHE_IMPL")).update(dataObject);
         field.setFieldId((Long)newField.get("FIELD_ID"));
      } else {
         throw new IllegalArgumentException("Field type: " + field.getName() + " does not Exists");
      }
   }

   public void removeCustomField(String fieldName) throws Exception {
      Criteria customFieldCriteria = new Criteria(Column.getColumn("ADSFields", "IS_PREDEFINED"), false, 0);
      DataObject dataObject = LogtypeFieldUtil.getFieldsDO(fieldName, customFieldCriteria);
      if (dataObject.isEmpty()) {
         throw new IllegalArgumentException("Field Name: " + fieldName + " does not Exists");
      } else {
         Criteria criteria = new Criteria(Column.getColumn("ADSFields", "NAME"), fieldName, 0, true);
         ((LogTypeCacheAdapter)ObjectFactory.getInstance().getImpl("LOGTYPE_CACHE_IMPL")).delete(criteria.and(customFieldCriteria));
      }
   }

   public void mapFieldToLogtype(Field field, String logtype) throws Exception {
      SelectQueryImpl mapQuery = new SelectQueryImpl(new Table("ADSLogTypeVsFields"));
      mapQuery.addSelectColumn(Column.getColumn("ADSLogTypeVsFields", "*"));
      Long logtypeID = this.getLogtypeDetails(logtype).getJSONObject(0).getLong("LOGTYPE_ID");
      Criteria criteria = new Criteria(Column.getColumn("ADSLogTypeVsFields", "FIELD_ID"), field.getFieldId(), 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logtypeID, 0));
      mapQuery.setCriteria(criteria);
      DataObject dataObject = LogtypeFieldUtil.getDataObject(mapQuery);
      if (dataObject.isEmpty()) {
         Row newMap = new Row("ADSLogTypeVsFields");
         newMap.set("LOGTYPE_ID", logtypeID);
         newMap.set("FIELD_ID", field.getFieldId());
         newMap.set("IS_VIEW_FIELD", true);
         newMap.set("IS_INDEXED_FIELD", true);
         dataObject.addRow(newMap);
         ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().update(dataObject);
      }
   }

   public HashMap<Long, HashMap<Long, Long>> getAllMapIDs() throws Exception {
      HashMap<Long, HashMap<Long, Long>> logtypeVsFieldsMap = new HashMap<>();
      SelectQuery logtypeVsFieldQuery = new SelectQueryImpl(Table.getTable("ADSLogTypeVsFields"));
      logtypeVsFieldQuery.addJoin(
         new Join(
            "ADSLogTypeVsFields",
            "ADSLogTypes",
            new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), Column.getColumn("ADSLogTypes", "LOGTYPE_ID"), 0),
            2
         )
      );
      logtypeVsFieldQuery.addSelectColumn(Column.getColumn("ADSLogTypeVsFields", "*"));
      logtypeVsFieldQuery.addSelectColumn(Column.getColumn("ADSLogTypes", "*"));
      DataObject logtypeVsFieldDO = LogtypeFieldUtil.getDataObject(logtypeVsFieldQuery);
      if (!logtypeVsFieldDO.isEmpty()) {
         Iterator logtypeRows = logtypeVsFieldDO.getRows("ADSLogTypes");

         while (logtypeRows.hasNext()) {
            Row logtypeRow = (Row)logtypeRows.next();
            Long logtypeId = (Long)logtypeRow.get("LOGTYPE_ID");
            HashMap<Long, Long> fieldMap = new HashMap<>();
            Iterator logtypeVsFieldRows = logtypeVsFieldDO.getRows(
               "ADSLogTypeVsFields", new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logtypeId, 0)
            );

            while (logtypeVsFieldRows.hasNext()) {
               Row logtypeVsFieldRow = (Row)logtypeVsFieldRows.next();
               fieldMap.put((Long)logtypeVsFieldRow.get("FIELD_ID"), (Long)logtypeVsFieldRow.get("MAP_ID"));
            }

            logtypeVsFieldsMap.put(logtypeId, fieldMap);
         }
      }

      return logtypeVsFieldsMap;
   }

   public Map getFormattedFieldDetails(DataObject fieldsDO) throws Exception {
      HashMap<String, Field> fieldsMap = new HashMap<>();
      if (fieldsDO == null) {
         SelectQuery fieldsQuery = new SelectQueryImpl(Table.getTable("ADSFields"));
         fieldsQuery.addJoin(new Join("ADSFields", "ADSFieldTypes", new String[]{"FIELD_TYPE_ID"}, new String[]{"FIELD_TYPE_ID"}, 1));
         fieldsQuery.addJoin(new Join("ADSFields", "ADSFieldRunTimeTypes", new String[]{"RUN_TIME_TYPE_ID"}, new String[]{"RUN_TIME_TYPE_ID"}, 1));
         fieldsQuery.addSelectColumn(Column.getColumn("ADSFields", "*"));
         fieldsQuery.addSelectColumn(Column.getColumn("ADSFieldTypes", "*"));
         fieldsQuery.addSelectColumn(Column.getColumn("ADSFieldRunTimeTypes", "*"));
         fieldsDO = LogtypeFieldUtil.getDataObject(fieldsQuery);
      }

      if (!fieldsDO.isEmpty()) {
         Iterator<?> fieldRows = fieldsDO.getRows("ADSFields");

         while (fieldRows.hasNext()) {
            Row fieldRow = (Row)fieldRows.next();
            Row adsFieldTypesRow = fieldsDO.getRow("ADSFieldTypes", fieldRow);
            Row adsFieldRunTimeTypesRow = fieldsDO.getRow("ADSFieldRunTimeTypes", fieldRow);
            Field fieldDetails = new Field(fieldRow, adsFieldTypesRow, adsFieldRunTimeTypesRow);
            fieldsMap.put((String)fieldRow.get("NAME"), fieldDetails);
         }
      }

      return fieldsMap;
   }
}
