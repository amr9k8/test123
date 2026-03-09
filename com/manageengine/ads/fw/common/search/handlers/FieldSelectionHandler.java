package com.manageengine.ads.fw.common.search.handlers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldHandler;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.adapters.FieldAdapter;
import com.manageengine.ads.fw.common.search.util.FieldSelectionUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.MissingResourceException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class FieldSelectionHandler {
   private static final Logger LOGGER = Logger.getLogger(FieldSelectionHandler.class.getName());
   private HashMap<String, ArrayList<String>> logTypeVsFields = null;

   public void updateSelColumns(Long saveSearchId) throws Exception {
      try {
         SaveSearchHandler saveSearchHandler = new SaveSearchHandler();
         this.updateSelColumns(saveSearchHandler.getAllSavedFields(saveSearchId));
      } catch (BaseStatusCode var3) {
         if (!var3.getStatusCode().equalsIgnoreCase(BaseStatusCode.getBaseStatusCode(7426).getStatusCode())) {
            throw var3;
         }
      }
   }

   public void updateSelColumns(JSONObject selectedFields) throws BaseStatusCode {
      try {
         FieldAdapter logTypeFieldAdapter = SearchDataFactory.getLogTypeFieldImpl(true);
         HashMap<String, ArrayList<String>> fieldMap = new HashMap<>();
         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSLogTypeVsFieldVsUser");
         deleteQuery.addJoin(new Join("ADSLogTypeVsFieldVsUser", "ADSLogTypeVsFields", new String[]{"MAP_ID"}, new String[]{"MAP_ID"}, 2));
         Criteria deleteCriteria = new Criteria(Column.getColumn("ADSLogTypeVsFieldVsUser", "USER_ID"), UserHandler.getUserId(), 0)
            .and(new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), new ArrayList(selectedFields.keySet()).toArray(), 8));
         deleteQuery.setCriteria(deleteCriteria);
         DBHandler.getPersistenceObject().delete(deleteQuery);
         DataObject availableFieldsDO = LogtypeFieldUtil.getLogtypesAndFieldsDO(true, true);
         DataObject updateSelectedFieldsDO = new WritableDataObject();
         Iterator<String> logTypesIterator = selectedFields.keys();

         while (logTypesIterator.hasNext()) {
            String logTypeID = logTypesIterator.next();
            Row logTypeRow = availableFieldsDO.getRow("ADSLogTypes", new Criteria(Column.getColumn("ADSLogTypes", "LOGTYPE_ID"), logTypeID, 0));
            String logTypeName = (String)logTypeRow.get("NAME");
            int order = 0;
            String[] selectedFieldsList = selectedFields.optString(logTypeID).split(",");
            ArrayList<String> fieldNameList = new ArrayList<>();

            for (String s : selectedFieldsList) {
               long fieldID;
               try {
                  fieldID = Long.parseLong(s);
               } catch (Exception var26) {
                  continue;
               }

               Row logFieldRow = availableFieldsDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldID, 0));
               String fieldName = (String)logFieldRow.get("NAME");
               Row selectedFieldsRow = new Row("ADSLogTypeVsFieldVsUser");
               Criteria mapIdCrit = new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeID, 0);
               mapIdCrit = mapIdCrit.and(new Criteria(Column.getColumn("ADSLogTypeVsFields", "FIELD_ID"), fieldID, 0));
               Row logtypeVsFieldRow = availableFieldsDO.getRow("ADSLogTypeVsFields", mapIdCrit);
               LOGGER.log(Level.FINER, "logtypeVsFieldRow : {0} for logtypeId : {1} fieldId : {1}", new Object[]{logtypeVsFieldRow, logTypeID, fieldID});
               if (logtypeVsFieldRow != null) {
                  selectedFieldsRow.set("MAP_ID", logtypeVsFieldRow.get("MAP_ID"));
                  selectedFieldsRow.set("PRIORITY", order++);
                  selectedFieldsRow.set("USER_ID", UserHandler.getUserId());
                  updateSelectedFieldsDO.addRow(selectedFieldsRow);
               }

               LOGGER.log(Level.FINER, "updated row selectedFieldsRow : {0}", selectedFieldsRow);
               fieldNameList.add(fieldName);
            }

            fieldMap.put(logTypeName, fieldNameList);
         }

         logTypeFieldAdapter.writeDataObject(updateSelectedFieldsDO, UserHandler.getUserId(), fieldMap, selectedFields.keySet());
      } catch (DataAccessException var27) {
         LOGGER.log(Level.SEVERE, "Exception while updating selected Fields", (Throwable)var27);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (BaseStatusCode var28) {
         throw var28;
      } catch (Exception var29) {
         LOGGER.log(Level.SEVERE, "Exception while updating selected Fields", (Throwable)var29);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public HashMap<Long, ArrayList<Long>> getCurrentUserFields() throws BaseStatusCode {
      try {
         DataObject selectedFieldsDO = DBHandler.getPersistenceObject().get(FieldSelectionUtil.getSelectedFieldQuery(UserHandler.getUserId()));
         HashMap<Long, ArrayList<Long>> selectedFieldsMap = new HashMap<>();
         DataObject logtypeFieldDO = LogtypeFieldUtil.getLogtypesAndFieldsDO(true, true);
         Iterator logTypesIterator = logtypeFieldDO.getRows("ADSLogTypes");

         while (logTypesIterator.hasNext()) {
            Row logTypeRow = (Row)logTypesIterator.next();
            if (logTypeRow != null) {
               long logTypeID = (Long)logTypeRow.get("LOGTYPE_ID");
               ArrayList<Long> fields = new ArrayList<>();
               Iterator selectedFieldsIterator = selectedFieldsDO.getRows(
                  "ADSLogTypeVsFieldVsUser", new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeID, 0)
               );

               while (selectedFieldsIterator.hasNext()) {
                  Row selectedFieldsRow = (Row)selectedFieldsIterator.next();
                  long mapID = (Long)selectedFieldsRow.get("MAP_ID");
                  Row userSelectedFields = selectedFieldsDO.getRow(
                     "ADSLogTypeVsFieldVsUser", new Criteria(Column.getColumn("ADSLogTypeVsFieldVsUser", "MAP_ID"), mapID, 0)
                  );
                  if (userSelectedFields != null) {
                     Row fieldRow = selectedFieldsDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSLogTypeVsFields", "MAP_ID"), mapID, 0));
                     Long fieldId = (Long)fieldRow.get("FIELD_ID");
                     fields.add(fieldId);
                  }
               }

               if (fields.isEmpty()) {
                  Iterator defaultFieldsIterator = logtypeFieldDO.getRows(
                     "ADSLogTypeVsFields",
                     new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeID, 0)
                        .and(Column.getColumn("ADSLogTypeVsFields", "IS_VIEW_FIELD"), true, 0)
                  );

                  while (defaultFieldsIterator.hasNext()) {
                     Row defaultFieldRow = (Row)defaultFieldsIterator.next();
                     long fieldID = (Long)defaultFieldRow.get("FIELD_ID");
                     Row fieldRow = logtypeFieldDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldID, 0));
                     Long fieldId = (Long)fieldRow.get("FIELD_ID");
                     fields.add(fieldId);
                  }
               }

               selectedFieldsMap.put(logTypeID, fields);
            }
         }

         return selectedFieldsMap;
      } catch (BaseStatusCode var16) {
         throw var16;
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting selected fields", (Throwable)var17);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public JSONObject getFormattedFieldDetails() throws BaseStatusCode {
      try {
         JSONObject selectedFields = new JSONObject();
         DataObject logTypeFieldDO = LogtypeFieldUtil.getLogtypesAndFieldsDO(true, true);
         Iterator<?> logtypeIterator = logTypeFieldDO.getRows("ADSLogTypes");
         SelectQuery selectQuery = FieldSelectionUtil.getSelectedFieldQuery(UserHandler.getUserId());
         DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
         HashMap<String, ArrayList<String>> userLogTypeVsFields = FieldSelectionUtil.formattedSelectedFields(dataObject);

         while (logtypeIterator.hasNext()) {
            Row logtype = (Row)logtypeIterator.next();
            Long logTypeId = (Long)logtype.get("LOGTYPE_ID");
            String logtypeServerValue = (String)logtype.get("SERVER_VALUE");
            if (userLogTypeVsFields.containsKey(logtypeServerValue)) {
               List<String> logTypeSelectedFields = userLogTypeVsFields.get(logtypeServerValue);
               selectedFields.put(String.valueOf(logTypeId), logTypeSelectedFields);
            }
         }

         JSONObject logTypeFieldDetails = SearchDataFactory.getLogTypeCacheImpl().getLogTypeFieldDetails(logTypeFieldDO);
         JSONObject formattedFieldDetails = new JSONObject();
         formattedFieldDetails.put("FIELD_SELECTION_LOG_TYPES", logTypeFieldDetails.getJSONArray("FIELD_SELECTION_LOG_TYPES"));
         formattedFieldDetails.put("AVAILABLE_FIELDS", logTypeFieldDetails.getJSONObject("AVAILABLE_FIELDS"));
         formattedFieldDetails.put("SELECTED_FIELDS", selectedFields);
         return formattedFieldDetails;
      } catch (DataAccessException var11) {
         LOGGER.log(Level.SEVERE, "Exception while getting available Fields", (Throwable)var11);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (BaseStatusCode var12) {
         throw var12;
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception while getting available Fields", (Throwable)var13);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public JSONObject getFormattedSelectedLogTypeVsFields() throws BaseStatusCode {
      try {
         JSONObject selectedFieldsMap = new JSONObject();
         DataObject logtypeDO = LogtypeFieldUtil.getLogtypesAndFieldsDO(true, true);
         DataObject selectedFieldsDO = DBHandler.getPersistenceObject().get(FieldSelectionUtil.getSelectedFieldQuery(UserHandler.getUserId()));
         ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
         Iterator logTypesIterator = logtypeDO.getRows("ADSLogTypes");

         while (logTypesIterator.hasNext()) {
            Row logTypeRow = (Row)logTypesIterator.next();
            long logTypeID = (Long)logTypeRow.get("LOGTYPE_ID");
            JSONArray fields = new JSONArray();
            Iterator selectedFieldsIterator = selectedFieldsDO.getRows(
               "ADSLogTypeVsFieldVsUser", new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeID, 0)
            );

            while (selectedFieldsIterator.hasNext()) {
               Row selectedFieldsRow = (Row)selectedFieldsIterator.next();
               long mapID = (Long)selectedFieldsRow.get("MAP_ID");
               Row userSelectedFields = selectedFieldsDO.getRow(
                  "ADSLogTypeVsFieldVsUser", new Criteria(Column.getColumn("ADSLogTypeVsFieldVsUser", "MAP_ID"), mapID, 0)
               );
               if (userSelectedFields != null) {
                  Row fieldRow = selectedFieldsDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSLogTypeVsFields", "MAP_ID"), mapID, 0));
                  Long fieldID = (Long)fieldRow.get("FIELD_ID");
                  boolean isPredefined = (Boolean)fieldRow.get("IS_PREDEFINED");
                  JSONObject fieldObject = new JSONObject();
                  fieldObject.put("id", fieldID);

                  try {
                     if (isPredefined) {
                        fieldObject.put("title", adsResourceBundle.getString((String)fieldRow.get("DISPLAY_NAME")));
                     } else {
                        fieldObject.put("title", fieldRow.get("DISPLAY_NAME"));
                     }
                  } catch (MissingResourceException var20) {
                     fieldObject.put("title", fieldRow.get("DISPLAY_NAME"));
                  }

                  fields.put(fieldObject);
               }
            }

            if (fields.length() == 0) {
               Iterator defaultFieldsIterator = logtypeDO.getRows(
                  "ADSLogTypeVsFields",
                  new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeID, 0)
                     .and(Column.getColumn("ADSLogTypeVsFields", "IS_VIEW_FIELD"), true, 0)
               );

               while (defaultFieldsIterator.hasNext()) {
                  Row defaultFieldRow = (Row)defaultFieldsIterator.next();
                  long fieldID = (Long)defaultFieldRow.get("FIELD_ID");
                  Row fieldRow = logtypeDO.getRow("ADSFields", new Criteria(Column.getColumn("ADSFields", "FIELD_ID"), fieldID, 0));
                  JSONObject fieldObject = new JSONObject();
                  boolean isPredefined = (Boolean)fieldRow.get("IS_PREDEFINED");
                  fieldObject.put("id", fieldID);

                  try {
                     if (isPredefined) {
                        fieldObject.put("title", adsResourceBundle.getString((String)fieldRow.get("DISPLAY_NAME")));
                     } else {
                        fieldObject.put("title", fieldRow.get("DISPLAY_NAME"));
                     }
                  } catch (MissingResourceException var21) {
                     fieldObject.put("title", fieldRow.get("DISPLAY_NAME"));
                  }

                  fields.put(fieldObject);
               }
            }

            selectedFieldsMap.put(String.valueOf(logTypeID), fields);
         }

         return selectedFieldsMap;
      } catch (DataAccessException var22) {
         LOGGER.log(Level.SEVERE, "Exception while getting available Fields", (Throwable)var22);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception while getting available Fields", (Throwable)var23);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public List getAllFormattedLogTypes() throws BaseStatusCode {
      try {
         ArrayList<JSONObject> logtypes = new ArrayList<>();
         SelectQueryImpl searchLogTypes = new SelectQueryImpl(new Table("ADSLogTypes"));
         searchLogTypes.addSelectColumn(Column.getColumn("ADSLogTypes", "*"));
         searchLogTypes.addSortColumn(new SortColumn("ADSLogTypes", "PRIORITY", true));
         DataObject dataObject = DBHandler.getPersistenceObject().get(searchLogTypes);
         Iterator<?> logtypeIterator = dataObject.getRows("ADSLogTypes");

         while (logtypeIterator.hasNext()) {
            Row logtype = (Row)logtypeIterator.next();
            JSONObject logtypeObject = new JSONObject();
            logtypeObject.put("id", logtype.get("SERVER_VALUE"));
            logtypeObject.put("logtype_id", logtype.get("LOGTYPE_ID"));
            logtypeObject.put("title", (String)logtype.get("NAME"));
            logtypes.add(logtypeObject);
         }

         return logtypes;
      } catch (DataAccessException var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting all logtypes", (Throwable)var7);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting all logtypes", (Throwable)var8);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public Iterator getSelectedFieldsIterator(JSONObject log) throws Exception {
      String logType = SearchDataFactory.getLogTypeFieldImpl(false).getLogType(log);
      if (logType == null) {
         return SearchDataFactory.UNKNOWN_LOGTYPE_FIELDS.iterator();
      } else {
         ArrayList viewFields = this.getLogTypeVsFields().get(logType);
         if (viewFields == null) {
            viewFields = this.getLogTypeVsFields().get(capitalize(logType));
            if (viewFields == null) {
               return log.keys();
            }
         }

         return viewFields.iterator();
      }
   }

   public static String capitalize(String name) {
      if ("sonicwall device".equals(name)) {
         return "SonicWall Device";
      } else if ("paloalto device".equals(name)) {
         return "PaloAlto Device";
      } else if ("watchguard device".equals(name)) {
         return "watchGuard device";
      } else {
         String[] names = name.split(" ");
         StringBuilder finalName = new StringBuilder();

         for (int i = 0; i < names.length; i++) {
            finalName.append(names[i].substring(0, 1).toUpperCase()).append(names[i].substring(1).toLowerCase());
            if (i != names.length - 1) {
               finalName.append(" ");
            }
         }

         return finalName.toString();
      }
   }

   public HashMap<String, ArrayList<String>> getLogTypeVsFields() throws Exception {
      if (this.logTypeVsFields == null) {
         this.logTypeVsFields = SearchDataFactory.getLogTypeFieldImpl(true).getUserCurrentFields(UserHandler.getUserId());
      }

      LOGGER.log(Level.INFO, "logTypeVsFields : {0}", new Object[]{this.logTypeVsFields});
      return this.logTypeVsFields;
   }

   public HashSet<String> getAllFieldsOfSelectedLogTypes(JSONArray logTypes, DataObject dataObject) throws Exception {
      LinkedHashSet<String> allFieldsOfSelectedLogTypes = new LinkedHashSet<>();
      if (logTypes == null || logTypes.length() == 0) {
         logTypes = new JSONArray(new LogtypeFieldHandler().getAllLogtypes(true, dataObject));
      }

      for (int i = 0; i < logTypes.length(); i++) {
         String logType = logTypes.optString(i, null);
         ArrayList<String> viewFields = this.getLogTypeVsFields().get(logType);
         if (viewFields != null) {
            allFieldsOfSelectedLogTypes.addAll(viewFields);
         }
      }

      return allFieldsOfSelectedLogTypes;
   }

   public List<String> getSelectedLogTypeFields(JSONObject log) throws Exception {
      return this.getLogTypeVsFields().get(SearchDataFactory.getLogTypeFieldImpl(true).getLogType(log));
   }
}
