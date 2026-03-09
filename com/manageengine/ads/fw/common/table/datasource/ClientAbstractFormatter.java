package com.manageengine.ads.fw.common.table.datasource;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.converter.DataConverter;
import com.manageengine.ads.fw.common.table.structure.ClientTableStructureHandler;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class ClientAbstractFormatter<T> {
   private static final Logger LOGGER = Logger.getLogger(ClientAbstractFormatter.class.getName());

   public ArrayList<T> getColumnList(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      return this.getAllColumns(tableIdentifier).get("original_columns");
   }

   public Map<String, ArrayList<T>> getAllColumns(TableUniqueIdentifier tableIdentifier) throws BaseStatusCode {
      return this.getAllColumns(tableIdentifier, null);
   }

   public ArrayList<T> getColumnList(TableUniqueIdentifier tableIdentifier, ArrayList<T> allowedList) throws BaseStatusCode {
      return this.getAllColumns(tableIdentifier, allowedList).get("original_columns");
   }

   public Map<String, ArrayList<T>> getAllColumns(TableUniqueIdentifier tableIdentifier, ArrayList<T> allowedList) throws BaseStatusCode {
      return this.getColumnListMap(tableIdentifier, null, allowedList);
   }

   private Map<String, ArrayList<T>> getColumnListMap(TableUniqueIdentifier tableIdentifier, ArrayList<T> skipList, ArrayList<T> allowedList) throws BaseStatusCode {
      JSONArray structure = ClientTableStructureHandler.getColumnDefinition(tableIdentifier);
      return this.collectColumnBasedOnCriteria(tableIdentifier.getTransformerKey(), structure, skipList, allowedList);
   }

   protected Map<String, ArrayList<T>> collectColumnBasedOnCriteria(
      String transformerKey, JSONArray columnDefinition, ArrayList<T> skipList, ArrayList<T> allowdList
   ) throws BaseStatusCode {
      Map<String, ArrayList<T>> columnDetailsMap = new HashMap<>();
      ArrayList<T> orgColumnList = new ArrayList<>();
      ArrayList<T> psedoColumns = new ArrayList<>();

      for (int index = 0; index < columnDefinition.length(); index++) {
         try {
            JSONObject singleObject = columnDefinition.getJSONObject(index);
            boolean isPseudoColumn = !singleObject.isNull("IS_PSEUDO") && singleObject.getBoolean("IS_PSEUDO");
            if (this.isValidColumn(singleObject)) {
               T column = this.getNewColumn(singleObject);
               if (this.verifySkipListAndAllowedList(column, skipList, allowdList)) {
                  Long transformID = singleObject.isNull("TRANSFORM_ID") ? null : singleObject.getLong("TRANSFORM_ID");
                  if (transformID != null && this.checkAndAddtransformerCache(transformerKey, column, transformID)) {
                     this.fillDependentColumns(transformID, orgColumnList);
                  }

                  if (isPseudoColumn) {
                     psedoColumns.add(column);
                  } else {
                     this.handleInsert(orgColumnList, column);
                  }
               }
            }
         } catch (JSONException var13) {
            LOGGER.log(Level.SEVERE, "Exception occurred while collecting column based on Criteria", (Throwable)var13);
         }
      }

      columnDetailsMap.put("original_columns", orgColumnList);
      columnDetailsMap.put("pseudo_columns", psedoColumns);
      return columnDetailsMap;
   }

   public JSONArray getTransformedData(
      LinkedList<HashMap<T, Object>> table, Locale locale, TimeZone timeZone, String dateFormat, String transformerKey, JSONObject request
   ) throws JSONException {
      JSONArray resultJsonArray = new JSONArray();

      for (HashMap<T, Object> singleRowHashMap : table) {
         JSONObject rowJsonObject = this.transform(locale, timeZone, singleRowHashMap, dateFormat, transformerKey, request);
         resultJsonArray.put(rowJsonObject);
      }

      return resultJsonArray;
   }

   public JSONArray getTransformedDataWithDummyValue(
      LinkedList<HashMap<T, Object>> table, List<T> dummy, Locale locale, TimeZone timeZone, String dateFormat, String transformerKey, JSONObject request
   ) throws JSONException {
      JSONArray resultJsonArray = new JSONArray();
      HashMap<T, Object> dummymap = new HashMap<>();

      for (T column : dummy) {
         dummymap.put(column, null);
      }

      for (HashMap<T, Object> singleRowHashMap : table) {
         singleRowHashMap.putAll(dummymap);
         JSONObject rowJsonObject = this.transform(locale, timeZone, singleRowHashMap, dateFormat, transformerKey, request);
         resultJsonArray.put(rowJsonObject);
      }

      return resultJsonArray;
   }

   private JSONObject transform(Locale locale, TimeZone timeZone, HashMap<T, Object> rowHashMap, String dateFormat, String transformerKey, JSONObject request) throws JSONException {
      JSONObject rowJsonObject = new JSONObject();
      Map<Object, Object> additionalArgs = new HashMap<>();
      additionalArgs.put("clienttimezone", timeZone);
      additionalArgs.put("conversionLocale", locale);
      additionalArgs.put("dateFormat", dateFormat);
      additionalArgs.put("clientRequest", request);

      for (T key : rowHashMap.keySet()) {
         String jsonKey = this.getCustomResultKeyName(key);
         additionalArgs.put("key", jsonKey);
         DataConverter<T, Object> convertr = this.getTransformer(key, transformerKey);
         if (convertr != null) {
            try {
               rowJsonObject.put(jsonKey, convertr.transform(rowHashMap.get(key), rowHashMap, additionalArgs));
            } catch (Exception var14) {
               rowJsonObject.put(jsonKey, rowHashMap.get(key));
               LOGGER.log(Level.SEVERE, "Exception in data conversion : ", (Throwable)var14);
            }
         } else {
            rowJsonObject.put(jsonKey, rowHashMap.get(key));
         }
      }

      return rowJsonObject;
   }

   protected void handleInsert(ArrayList<T> orgColumnList, T column) {
      if (!orgColumnList.contains(column)) {
         orgColumnList.add(column);
      }
   }

   protected abstract DataConverter<T, Object> getTransformer(T var1, String var2);

   protected abstract String getCustomResultKeyName(T var1);

   protected abstract boolean verifySkipListAndAllowedList(T var1, ArrayList<T> var2, ArrayList<T> var3);

   protected abstract boolean checkAndAddtransformerCache(String var1, T var2, Long var3);

   protected abstract T getNewColumn(JSONObject var1) throws JSONException;

   protected abstract boolean isValidColumn(JSONObject var1) throws JSONException;

   protected abstract void fillDependentColumns(Long var1, ArrayList<T> var2) throws BaseStatusCode;
}
