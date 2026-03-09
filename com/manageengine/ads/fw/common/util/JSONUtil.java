package com.manageengine.ads.fw.common.util;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class JSONUtil {
   private static final Logger LOGGER = Logger.getLogger(JSONUtil.class.getName());

   public static String getJSONString(ArrayList arr) {
      return getJSONArray(arr).toString();
   }

   public static JSONArray getJSONArray(ArrayList arr) {
      JSONArray jsonArr = new JSONArray();

      try {
         for (int i = 0; i < arr.size(); i++) {
            jsonArr.put(arr.get(i).toString());
         }
      } catch (Exception var3) {
         LOGGER.log(Level.FINE, "Exception while getting JSONArray", (Throwable)var3);
      }

      return jsonArr;
   }

   public static String getJSONString(Properties props) {
      return getJSONObject(props).toString();
   }

   public static JSONObject getJSONObject(Properties props) {
      JSONObject jsonObj = new JSONObject();

      try {
         Enumeration e = props.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            jsonObj.put(key, props.get(key));
         }
      } catch (Exception var4) {
         LOGGER.log(Level.FINE, "Exception while getting JSONObject", (Throwable)var4);
      }

      return jsonObj;
   }

   public static JSONArray getJSONArrayFrmListOfHash(List list) {
      JSONArray json = new JSONArray();

      try {
         for (int i = 0; i < list.size(); i++) {
            json.put(new JSONObject((HashMap)list.get(i)));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.FINE, "Exception while getting getJSONArrayFrmListOfHash", (Throwable)var3);
      }

      return json;
   }

   public static <T, U> JSONArray convertToJSONArray(List<Map<T, U>> list) {
      JSONArray result = new JSONArray();

      try {
         for (Map mapData : list) {
            result.put(new JSONObject(mapData));
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error while converting List to JSONArray", (Throwable)var4);
      }

      return result;
   }

   public static String[] getJSONKeys(JSONObject dataObj) {
      try {
         if (dataObj != null) {
            JSONArray keyNames = dataObj.names();
            int len = keyNames.length();
            String[] keys = new String[len];

            for (int i = 0; i < len; i++) {
               keys[i] = (String)keyNames.get(i);
            }

            return keys;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error while getting JSONKeys", (Throwable)var5);
      }

      return null;
   }

   public static JSONArray getTableDataAsJSON(String tableName, Criteria criteria) {
      JSONArray tableRowsArray = null;

      try {
         DataObject table = DBHandler.getPersistenceObject().get(tableName, criteria);
         tableRowsArray = getTableDataAsJSON(table, tableName);
         if (tableRowsArray == null) {
            return new JSONArray();
         }
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting tables as JSOn", (Throwable)var4);
      }

      return tableRowsArray;
   }

   public static JSONArray getTableDataAsJSON(DataObject dataObj, String tableName) {
      JSONArray tableRowsArray = null;

      try {
         if (!dataObj.isEmpty()) {
            tableRowsArray = new JSONArray();
            Row row = dataObj.getRow(tableName);
            Iterator rowsIterator = dataObj.getRows(tableName);

            while (rowsIterator.hasNext()) {
               row = (Row)rowsIterator.next();
               Iterator columnsIterator = row.getColumns().iterator();
               JSONObject tableDataJSON = new JSONObject();

               while (columnsIterator.hasNext()) {
                  String columnName = (String)columnsIterator.next();
                  Object colValue = row.get(columnName);
                  tableDataJSON.put(columnName, colValue);
               }

               tableRowsArray.put(tableDataJSON);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while getting table data as JSON", (Throwable)var9);
      }

      return tableRowsArray;
   }

   public static JSONObject getTableFirstRowASJSON(String tableName, Criteria criteria) {
      JSONObject tableData = new JSONObject();

      try {
         DataObject table = DBHandler.getPersistenceObject().get(tableName, criteria);
         tableData = getTableFirstRowAsJSON(table, tableName);
         if (tableData == null) {
            return new JSONObject();
         }
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception while getting First ROW as JSON", (Throwable)var4);
      }

      return tableData;
   }

   public static JSONObject getTableFirstRowAsJSON(DataObject dataObj, String tableName) {
      JSONObject tableDataJSON = null;

      try {
         if (!dataObj.isEmpty()) {
            tableDataJSON = new JSONObject();
            Row row = dataObj.getFirstRow(tableName);

            for (String columnName : row.getColumns()) {
               Object colValue = row.get(columnName);
               tableDataJSON.put(columnName, colValue);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting Rows as JSON", (Throwable)var7);
      }

      return tableDataJSON;
   }

   public static JSONObject getTableFirstRowInJSON(DataObject dataObj, String tableName, JSONObject tableDataJSON) {
      try {
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow(tableName);

            for (String columnName : row.getColumns()) {
               Object colValue = row.get(columnName);
               tableDataJSON.put(columnName, colValue);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while querying first row and converting that as JSON", (Throwable)var7);
      }

      return tableDataJSON;
   }

   public static JSONObject getTableDataAsJSON(DataObject dataObj, String tableName, String uniqueIdentifier) {
      JSONObject tableRowsArray = null;

      try {
         if (!dataObj.isEmpty()) {
            tableRowsArray = new JSONObject();
            Row row = dataObj.getRow(tableName);
            Iterator rowsIterator = dataObj.getRows(tableName);

            while (rowsIterator.hasNext()) {
               row = (Row)rowsIterator.next();
               Iterator columnsIterator = row.getColumns().iterator();
               JSONObject tableDataJSON = new JSONObject();

               while (columnsIterator.hasNext()) {
                  String columnName = (String)columnsIterator.next();
                  Object colValue = row.get(columnName);
                  tableDataJSON.put(columnName, colValue);
               }

               String identifierKey = String.valueOf(row.get(uniqueIdentifier));
               tableRowsArray.put(identifierKey, tableDataJSON);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception while converting table data as JSON", (Throwable)var10);
      }

      return tableRowsArray;
   }

   public static JSONObject getJSONObject(JSONArray jsonArr, String key, Object value) {
      try {
         for (int i = 0; i < jsonArr.length(); i++) {
            JSONObject json = jsonArr.getJSONObject(i);
            if (json.has(key) && json.get(key).toString().equalsIgnoreCase(value.toString())) {
               return json;
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error Occurred while getting JSONObject from JSONArray", (Throwable)var5);
      }

      return null;
   }

   public static Properties getProperties(JSONObject jsonObj) {
      Properties props = new Properties();

      try {
         Iterator iterator = jsonObj.keys();

         while (iterator.hasNext()) {
            String key = (String)iterator.next();

            try {
               props.put(key, jsonObj.get(key).toString());
            } catch (Exception var5) {
               LOGGER.log(Level.FINE, "Exception while getting Properties", (Throwable)var5);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.FINE, "Exception while getting Properties", (Throwable)var6);
      }

      return props;
   }

   public static JSONObject convertRequestToJSON(HttpServletRequest req) {
      JSONObject jsonObj = new JSONObject();

      try {
         Map<String, String[]> params = req.getParameterMap();

         for (Entry<String, String[]> entry : params.entrySet()) {
            String[] v = entry.getValue();
            Object o = v.length == 1 ? v[0] : v;
            jsonObj.put(entry.getKey(), o);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.FINE, "Exception while converting request to JSON", (Throwable)var7);
      }

      return jsonObj;
   }

   public static JSONObject getTableParamsfromJSON(String tableName, JSONObject params) {
      JSONObject tableParamsfromJSON = new JSONObject();

      try {
         Row symParamRow = new Row(tableName);

         for (String col : symParamRow.getColumns()) {
            if (params.optString(col) != null && params.optString(col) != "") {
               tableParamsfromJSON.put(col, MetaDataUtil.convert(params.optString(col, null), symParamRow.getColumnType(col)));
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while getting Table Params from JSON", (Throwable)var7);
      }

      return tableParamsfromJSON;
   }

   public static JSONArray sortJSONArray(JSONObject jsonObj) {
      try {
         List<Integer> list = new ArrayList<>();
         Iterator itr = jsonObj.keys();

         while (itr.hasNext()) {
            Integer key = Integer.parseInt((String)itr.next());
            list.add(key);
         }

         Collections.sort(list);
         JSONArray resultArray = new JSONArray();

         for (Integer key : list) {
            resultArray.put(jsonObj.getJSONObject(String.valueOf(key)));
         }

         return resultArray;
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while Sorting JSONObject", (Throwable)var6);
         return null;
      }
   }

   public static String[] getStringArray(JSONArray arr) throws Exception {
      String[] list = new String[arr.length()];

      for (int i = 0; i < arr.length(); i++) {
         list[i] = String.valueOf(arr.get(i));
      }

      return list;
   }

   public static JSONArray sortStringArray(JSONArray jsonArr, String key, boolean isAscending) {
      try {
         for (int i = 1; i < jsonArr.length(); i++) {
            for (int j = i; j > 0; j--) {
               JSONObject jsonObj = jsonArr.getJSONObject(j);
               JSONObject prevJsonObj = jsonArr.getJSONObject(j - 1);
               if (isAscending
                  ? jsonObj.optString(key).compareToIgnoreCase(prevJsonObj.optString(key)) < 0
                  : jsonObj.optString(key).compareToIgnoreCase(prevJsonObj.optString(key)) > 0) {
                  jsonArr.put(j, prevJsonObj);
                  jsonArr.put(j - 1, jsonObj);
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, " Exception while sorting string array: ", (Throwable)var7);
      }

      return jsonArr;
   }

   public static JSONArray sortJSONArray(JSONArray jsonArr, String key, boolean isAscending) {
      try {
         for (int i = 1; i < jsonArr.length(); i++) {
            for (int j = i; j > 0; j--) {
               JSONObject jsonObj = jsonArr.getJSONObject(j);
               JSONObject prevJsonObj = jsonArr.getJSONObject(j - 1);
               if (isAscending ? jsonObj.getDouble(key) < prevJsonObj.getDouble(key) : jsonObj.getDouble(key) > prevJsonObj.getDouble(key)) {
                  jsonArr.put(j, prevJsonObj);
                  jsonArr.put(j - 1, jsonObj);
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while sorting JSONArray: ", (Throwable)var7);
      }

      return jsonArr;
   }

   public static JSONArray sortJSONArrayBasedString(JSONArray jsonArr, String key, boolean isAscending) {
      try {
         for (int i = 1; i < jsonArr.length(); i++) {
            for (int j = i; j > 0; j--) {
               JSONObject jsonObj = jsonArr.getJSONObject(j);
               JSONObject prevJsonObj = jsonArr.getJSONObject(j - 1);
               if (isAscending ? jsonObj.getString(key).compareToIgnoreCase(prevJsonObj.getString(key)) < 0 : jsonObj.getLong(key) > prevJsonObj.getLong(key)) {
                  jsonArr.put(j, prevJsonObj);
                  jsonArr.put(j - 1, jsonObj);
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while sorting JSONArray Based String: ", (Throwable)var7);
      }

      return jsonArr;
   }

   public static JSONArray sortJSONArray(JSONArray jsonArr, String key) {
      return sortJSONArray(jsonArr, key, false);
   }

   public static JSONArray concatJSONArray(JSONArray destArr, JSONArray srcArr, boolean... canHaveDulpicate) {
      try {
         for (int i = 0; i < srcArr.length(); i++) {
            boolean toBeAdded = canHaveDulpicate.length > 0 ? (canHaveDulpicate[0] ? true : !hasObject(destArr, srcArr.get(i))) : true;
            if (toBeAdded) {
               destArr.put(srcArr.get(i));
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while concatenating JSONArrays", (Throwable)var5);
      }

      return destArr;
   }

   public static JSONObject appendJSON(JSONObject obj1, JSONObject obj2) {
      JSONObject retObj = new JSONObject();

      try {
         Iterator it = obj1.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            retObj.put(key, obj1.get(key));
         }

         it = obj2.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            retObj.put(key, obj2.get(key));
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while appending to JSONObject ", (Throwable)var5);
      }

      return retObj;
   }

   public static JSONArray getOrderedJSONArray(JSONObject jsonData) {
      JSONArray result = new JSONArray();

      try {
         if (jsonData.length() == 0) {
            return result;
         }

         JSONArray keys = jsonData.names();
         long[] sortedKeys = new long[keys.length()];

         for (int i = 0; i < keys.length(); i++) {
            sortedKeys[i] = keys.getLong(i);
         }

         Arrays.sort(sortedKeys);

         for (int i = 0; i < sortedKeys.length; i++) {
            result.put(jsonData.getJSONObject(sortedKeys[i] + ""));
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while getting ordered JSONArray: ", (Throwable)var5);
      }

      return result;
   }

   public static int getJSONLength(JSONObject json) {
      int len = 0;

      try {
         for (Iterator<String> keys = json.keys(); keys.hasNext(); len++) {
            keys.next();
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting json length", (Throwable)var3);
      }

      return len;
   }

   public static Boolean hasObject(JSONArray list, Object keyValue) {
      try {
         for (int i = 0; i < list.length(); i++) {
            if (list.get(i).equals(keyValue)) {
               return true;
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while checking if object exist in list", (Throwable)var3);
      }

      return false;
   }

   public static JSONObject cloneJSON(JSONObject source) {
      return new JSONObject(source.toMap());
   }

   public static JSONArray cloneJSON(JSONArray source) {
      return new JSONArray(source);
   }

   public static JSONObject mergeJSON(JSONObject source, JSONObject target, boolean deepMerge) {
      try {
         if (source != null && target != null) {
            Iterator iter = source.keys();

            while (iter.hasNext()) {
               String key = (String)iter.next();
               Object value = source.get(key);
               if (!target.has(key)) {
                  target.put(key, value);
               } else if (value instanceof JSONObject && deepMerge) {
                  JSONObject valueJSON = (JSONObject)value;
                  mergeJSON(valueJSON, target.getJSONObject(key), true);
               } else {
                  target.put(key, value);
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while merging JSON:", (Throwable)var7);
      }

      return target;
   }

   public static JSONObject mergeJSON(String key, JSONObject source, JSONObject target, boolean deepMerge) {
      try {
         if (target.has(key)) {
            JSONObject merged = mergeJSON(source, target.getJSONObject(key), deepMerge);
            target.put(key, merged);
         } else {
            target.put(key, source);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while merging JSON:", (Throwable)var5);
      }

      return target;
   }

   public static JSONObject mergeJSON(JSONArray source, boolean deepMerge) {
      JSONObject merged = new JSONObject();

      try {
         for (int i = 0; i < source.length(); i++) {
            mergeJSON(source.getJSONObject(i), merged, deepMerge);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while merging JSON:", (Throwable)var4);
      }

      return merged;
   }

   public static JSONObject rowToJSON(Row row) throws JSONException {
      JSONObject jsonObject = new JSONObject();

      for (Object columnObject : row.getColumns()) {
         String columnName = String.valueOf(columnObject);
         jsonObject.put(columnName, row.get(columnName));
      }

      return jsonObject;
   }

   public static JSONObject rowToJSON(Row row, JSONObject jsonObject) throws JSONException {
      for (Object columnObject : row.getColumns()) {
         String columnName = String.valueOf(columnObject);
         jsonObject.put(columnName, row.get(columnName));
      }

      return jsonObject;
   }

   public static JSONArray longArrayToJsonArray(Long[] longArray) {
      JSONArray jsonArray = new JSONArray();

      for (Long temp : longArray) {
         jsonArray.put(temp);
      }

      return jsonArray;
   }

   public static Long[] toLongArray(JSONArray jsonArray) throws JSONException {
      Long[] array = new Long[jsonArray.length()];

      for (int index = 0; index < jsonArray.length(); index++) {
         array[index] = jsonArray.getLong(index);
      }

      return array;
   }

   public static boolean hasCaseInsensitive(JSONObject json, String key) throws JSONException {
      Iterator<String> it = json.keys();

      while (it.hasNext()) {
         String jsonKey = it.next();
         if (jsonKey.equalsIgnoreCase(key)) {
            return true;
         }
      }

      return false;
   }

   public static String getStringCaseInsensitive(JSONObject json, String key) throws JSONException {
      Iterator<String> it = json.keys();

      while (it.hasNext()) {
         String jsonKey = it.next();
         if (jsonKey.equalsIgnoreCase(key)) {
            return json.optString(jsonKey, null);
         }
      }

      throw new JSONException("Key not found :: " + key);
   }

   public static boolean isJSONValid(String test) {
      try {
         new JSONObject(test);
      } catch (JSONException var4) {
         try {
            new JSONArray(test);
         } catch (JSONException var3) {
            return false;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception while checking string is a valid json ", (Throwable)var5);
         return false;
      }

      return true;
   }

   public static JSONArray getMatchingJSON(JSONArray nodes, String key, String value) throws JSONException {
      JSONArray array = new JSONArray();

      for (int i = 0; i < nodes.length(); i++) {
         JSONObject nodeDetails = nodes.getJSONObject(i);
         if (nodeDetails.optString(key, "").equalsIgnoreCase(value)) {
            array.put(nodeDetails);
         }
      }

      return array;
   }

   public static <T> List<T> convertJSONArrayToList(JSONArray jsonArray) {
      List<T> list = new ArrayList<>();

      for (int i = 0; jsonArray != null && i < jsonArray.length(); i++) {
         T item = (T)jsonArray.opt(i);
         list.add(item);
      }

      return list;
   }

   public static boolean isNullOrEmpty(JSONArray array) {
      return array == null || array.length() == 0;
   }

   public static boolean isNullOrEmpty(JSONObject jsonObject) {
      return jsonObject == null || jsonObject.length() == 0;
   }

   public static <T> JSONArray convertListToJSONArray(List<T> list) {
      JSONArray result = new JSONArray();

      try {
         for (T data : list) {
            result.put(data);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while converting List to JSONArray", (Throwable)var4);
      }

      return result;
   }

   public static JSONArray removeObjectFromJsonArray(JSONArray jsonArray, int position) {
      try {
         JSONArray response = new JSONArray();

         for (int i = 0; i < jsonArray.length(); i++) {
            if (i != position) {
               response.put(jsonArray.get(i));
            }
         }

         return response;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while removing element from JSONArray", (Throwable)var4);
         return jsonArray;
      }
   }

   public static Object[] toArray(JSONArray jarr) throws JSONException {
      Object[] retArr = null;
      if (jarr != null) {
         retArr = new Object[jarr.length()];

         for (int i = 0; i < jarr.length(); i++) {
            retArr[i] = jarr.get(i);
         }
      }

      return retArr;
   }

   public static void safePut(JSONObject json, String key, Object value) {
      try {
         json.put(key, value);
      } catch (Exception var4) {
      }
   }

   public static List<Long> toLongList(JSONArray jsonArray) throws JSONException {
      List<Long> list = new ArrayList<>();
      if (jsonArray != null) {
         for (int i = 0; i < jsonArray.length(); i++) {
            list.add(jsonArray.getLong(i));
         }
      }

      return list;
   }

   public static JSONObject mergeJSONObject(JSONObject dst, JSONObject tomerge) {
      Iterator<String> keyItr = tomerge.keys();

      while (keyItr.hasNext()) {
         String key = keyItr.next();
         dst.put(key, tomerge.get(key));
      }

      return dst;
   }

   public static String[] toStringArray(JSONArray jsonArray) throws JSONException {
      String[] array = new String[jsonArray.length()];

      for (int index = 0; index < jsonArray.length(); index++) {
         array[index] = jsonArray.optString(index, "");
      }

      return array;
   }

   public static Object[] getObjectArray(JSONArray array) throws Exception {
      Object[] objArr = new Object[array.length()];

      for (int i = 0; i < array.length(); i++) {
         objArr[i] = array.get(i);
      }

      return objArr;
   }

   public static JSONObject datasetToJson(DataSet ds, ADSResourceBundle... rb) throws Exception {
      ADSResourceBundle rb1 = rb.length > 0 ? rb[0] : I18N.getInstance().getBundle();
      return datasetToJson(ds, new JSONObject(), rb1);
   }

   public static int getCountInJSONArray(JSONArray jsonArray, String key, String value, boolean isRemoveString) {
      int count = 0;

      for (int i = 0; i < jsonArray.length(); i++) {
         if (value.equals(jsonArray.getJSONObject(i).optString(key, ""))) {
            if (isRemoveString) {
               jsonArray.getJSONObject(i).remove(key);
            }

            count++;
         }
      }

      return count;
   }

   public static JSONObject datasetToJson(DataSet ds, JSONObject json, ADSResourceBundle rb) throws Exception {
      for (int i = 1; i <= ds.getColumnCount(); i++) {
         String columnName = ds.getColumnName(i);
         Object columnValue = ds.getValue(i);
         if (columnValue instanceof ByteArrayInputStream) {
            try {
               columnValue = IOUtils.toString((InputStream)columnValue, String.valueOf(StandardCharsets.UTF_8));
            } catch (IOException var7) {
               LOGGER.log(Level.SEVERE, "Exception while converting data set to json", (Throwable)var7);
            }
         }

         json.put(columnName, columnValue);
      }

      return json;
   }

   public static void convertJSONToRow(JSONObject jsonObject, Row row) {
      Iterator<String> keys = jsonObject.keys();

      while (keys.hasNext()) {
         String key = keys.next();

         try {
            row.set(key, jsonObject.get(key));
         } catch (JSONException var5) {
            LOGGER.log(Level.SEVERE, "Exception while converting JSON to row", (Throwable)var5);
         }
      }
   }

   public static Row convertJSONToRow(String tableName, JSONObject jsonObject) {
      Row row = new Row(tableName);
      Iterator<String> keys = jsonObject.keys();

      while (keys.hasNext()) {
         String key = keys.next();

         try {
            row.set(key, jsonObject.get(key));
         } catch (JSONException var6) {
            LOGGER.log(Level.SEVERE, "Exception while converting json to row", (Throwable)var6);
         }
      }

      return row;
   }

   public static JSONObject convertToJSONObject(JSONArray arr) {
      JSONObject json = new JSONObject();

      try {
         for (int index = 0; index < arr.length(); index++) {
            json.put(String.valueOf(index), arr.opt(index));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while converting array to JSOn object", (Throwable)var3);
      }

      return json;
   }

   public static JSONObject loadJSONObjectFromFile(File jsonFile) throws IOException, JSONException {
      String fileToString = FileUtil.fileToString(jsonFile, false);
      return fileToString.isEmpty() ? null : new JSONObject(fileToString);
   }

   public static void removeExcludeData(JSONArray jsonArray, List<String> excludeData) {
      for (int i = 0; i < jsonArray.length(); i++) {
         if (jsonArray.get(i) instanceof JSONObject) {
            JSONObject product = jsonArray.getJSONObject(i);

            for (String param : excludeData) {
               product.remove(param);
            }
         }
      }
   }

   public static void removeExcludeData(JSONObject jsonObject, List<String> excludeData) {
      Iterator keys = jsonObject.keys();

      while (keys.hasNext()) {
         String key = String.valueOf(keys.next());
         if (jsonObject.get(key) instanceof JSONArray) {
            removeExcludeData(jsonObject.getJSONArray(key), excludeData);
         } else if (jsonObject.get(key) instanceof JSONObject) {
            removeExcludeData(jsonObject.getJSONObject(key), excludeData);
         }
      }
   }

   public static long sumOfJSONArray(JSONArray array) {
      long sum = 0L;

      for (int i = 0; i < array.length(); i++) {
         sum += array.getLong(i);
      }

      return sum;
   }

   public static JSONArray getOrAddJSONArray(JSONObject json, String key) {
      JSONArray jsonArray;
      if (json.has(key)) {
         jsonArray = json.getJSONArray(key);
      } else {
         jsonArray = new JSONArray();
         json.put(key, jsonArray);
      }

      return jsonArray;
   }

   public static JSONObject getOrAddJSONObject(JSONObject json, String key) {
      JSONObject jsonObject;
      if (json.has(key)) {
         jsonObject = json.getJSONObject(key);
      } else {
         jsonObject = new JSONObject();
         json.put(key, jsonObject);
      }

      return jsonObject;
   }

   public static Properties getPropFromJson(JSONObject jsonObject) {
      Properties prop = new Properties();

      for (String key : jsonObject.keySet()) {
         ArrayList array = new ArrayList();
         Object value = jsonObject.get(key);
         if (value instanceof JSONArray) {
            for (int i = 0; i < ((JSONArray)value).length(); i++) {
               array.add(((JSONArray)value).get(i));
            }
         } else {
            array.add(value);
         }

         prop.put(key, array);
      }

      return prop;
   }

   public static ArrayList getArrayListFromJson(JSONArray array) {
      if (array != null && array.length() != 0) {
         ArrayList arrayList = new ArrayList();

         for (int idx = 0; idx < array.length(); idx++) {
            arrayList.add(array.get(idx));
         }

         return arrayList;
      } else {
         throw new RuntimeException("jsonarray is null or empty");
      }
   }

   public static String getJsonStringWithOutEscChar(String str) {
      if (str == null) {
         return null;
      } else {
         String[] chars = new String[]{"'"};
         String ret = str;

         for (String s : chars) {
            if (ret.contains(s)) {
               ret = ret.replaceAll(s, "\\\\" + s);
            }
         }

         return ret;
      }
   }

   public static List<Long> convertJSONArrayToListOfLong(JSONArray jsonArrayToConvert) {
      List<Long> listToReturn = new ArrayList<>();

      try {
         for (int index = 0; index < jsonArrayToConvert.length(); index++) {
            listToReturn.add(jsonArrayToConvert.getLong(index));
         }
      } catch (JSONException var3) {
         LOGGER.log(Level.SEVERE, "Exception while converting json array to list", (Throwable)var3);
      }

      return listToReturn;
   }

   public static HashMap<String, String> convertJSONToMap(JSONObject jsonObject) {
      HashMap<String, String> map = new HashMap<>();
      Iterator<String> keysItr = jsonObject.keys();

      while (keysItr.hasNext()) {
         String key = keysItr.next();
         String value = jsonObject.optString(key);
         map.put(key, value);
      }

      return map;
   }

   public static boolean isSubset(JSONObject superset, JSONObject subset) throws JSONException {
      Iterator it = subset.keys();

      while (it.hasNext()) {
         String key = (String)it.next();
         if (!superset.has(key) || !superset.get(key).equals(subset.get(key))) {
            return false;
         }
      }

      return true;
   }

   public static boolean isDuplicatePresent(JSONArray jsonArray) {
      if (jsonArray != null && jsonArray.length() > 0) {
         HashSet<Object> hashSet = new HashSet<>();

         for (Object obj : jsonArray) {
            if (!hashSet.add(obj)) {
               return true;
            }
         }
      }

      return false;
   }

   public static Set<Object> jsonArrayToSet(JSONArray jsonArray) {
      Set<Object> set = new HashSet<>();

      for (int i = 0; i < jsonArray.length(); i++) {
         set.add(jsonArray.get(i));
      }

      return set;
   }

   public static Object checkAndGetJSONNull(Object value) {
      return value == null ? JSONObject.NULL : value;
   }

   public static Boolean isValidJSONObject(String jsonString) {
      try {
         new JSONObject(jsonString);
      } catch (JSONException var2) {
         return false;
      }

      return true;
   }

   public static Boolean isValidJSONArray(String jsonString) {
      try {
         new JSONArray(jsonString);
      } catch (JSONException var2) {
         return false;
      }

      return true;
   }

   public static boolean compareJSONObjects(JSONObject json1, JSONObject json2) {
      boolean result = true;
      if (json1 == null && json2 == null) {
         result = true;
      } else if (json1 != null && json2 != null) {
         if (!json1.keySet().equals(json2.keySet())) {
            result = false;
         } else {
            for (String key : json1.keySet()) {
               Object value1 = json1.get(key);
               Object value2 = json2.get(key);
               if (value1 instanceof JSONObject && value2 instanceof JSONObject) {
                  if (!compareJSONObjects((JSONObject)value1, (JSONObject)value2)) {
                     result = false;
                     break;
                  }
               } else if (value1 instanceof JSONArray && value2 instanceof JSONArray) {
                  if (!compareJSONArray((JSONArray)value1, (JSONArray)value2)) {
                     result = false;
                     break;
                  }
               } else if (!value1.equals(value2)) {
                  result = false;
                  break;
               }
            }
         }
      } else {
         result = false;
      }

      return result;
   }

   public static boolean compareJSONArray(JSONArray json1, JSONArray json2) {
      boolean result = true;
      if (json1 == null && json2 == null) {
         result = true;
      } else if (json1 != null && json2 != null) {
         if (json1.length() != json2.length()) {
            result = false;
         } else {
            for (int i = 0; i < json1.length(); i++) {
               Object value1 = json1.get(i);
               Object value2 = json2.get(i);
               if (value1 instanceof JSONObject && value2 instanceof JSONObject) {
                  if (!compareJSONObjects((JSONObject)value1, (JSONObject)value2)) {
                     result = false;
                     break;
                  }
               } else if (value1 instanceof JSONArray && value2 instanceof JSONArray) {
                  if (!compareJSONArray((JSONArray)value1, (JSONArray)value2)) {
                     result = false;
                     break;
                  }
               } else if (!value1.equals(value2)) {
                  result = false;
                  break;
               }
            }
         }
      } else {
         result = false;
      }

      return result;
   }

   public static JSONObject convertKeysToUppercase(JSONObject jsonObject) {
      JSONObject result = new JSONObject();

      for (String key : jsonObject.keySet()) {
         Object value = jsonObject.get(key);
         if (value instanceof JSONObject) {
            result.put(key.toUpperCase(), convertKeysToUppercase((JSONObject)value));
         } else {
            result.put(key.toUpperCase(), value);
         }
      }

      return result;
   }

   public static JSONObject convertKeysToLowercase(JSONObject jsonObject) {
      JSONObject result = new JSONObject();

      for (String key : jsonObject.keySet()) {
         Object value = jsonObject.get(key);
         if (value instanceof JSONObject) {
            result.put(key.toLowerCase(), convertKeysToLowercase((JSONObject)value));
         } else {
            result.put(key.toLowerCase(), value);
         }
      }

      return result;
   }

   public static List<Long> jsonArrayOfJSONObjectsToLongList(JSONArray jsonArray, String key) throws JSONException {
      List<Long> list = new ArrayList<>();
      if (jsonArray != null && jsonArray.length() >= 1 && key != null) {
         for (int i = 0; i < jsonArray.length(); i++) {
            Object obj = jsonArray.get(i);
            JSONObject json = (JSONObject)obj;
            if (json.has(key)) {
               list.add(json.getLong(key));
            }
         }

         return list;
      } else {
         return list;
      }
   }
}
