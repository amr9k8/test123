package com.adventnet.persistence.json;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.xml.DVHandlerTemplate;
import com.adventnet.persistence.xml.DynamicValueHandler;
import com.adventnet.persistence.xml.DynamicValueHandlerRepositry;
import com.adventnet.persistence.xml.DynamicValueHandlingException;
import com.adventnet.persistence.xml.SQLDynamicValueHandler;
import com.adventnet.persistence.xml.XmlDoUtil;
import com.adventnet.persistence.xml.XmlRowTransformer;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class Json2DoConverter {
   private static final String CLASS_NAME = Json2DoConverter.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);
   private DataObject dataObject;
   private JSONObject jsonObject;
   private Map<String, Object> uvhMap = new HashMap<>();
   private Json2DoConverter.MultiMap<String, Json2DoConverter.ChildRow> uvhChildRowsMap = new Json2DoConverter.MultiMap<>();
   private boolean handleEnDecryption;

   public static DataObject transform(String jsonFilepath, boolean isTransformedJsonObject) throws IOException, JSONException, DataAccessException, DynamicValueHandlingException {
      if (jsonFilepath == null) {
         throw new IllegalArgumentException("jsonFilepath cannot be null");
      } else {
         FileReader fileReader = null;

         DataObject var3;
         try {
            fileReader = new FileReader(jsonFilepath);
            var3 = transform(fileReader, isTransformedJsonObject);
         } finally {
            if (fileReader != null) {
               fileReader.close();
            }
         }

         return var3;
      }
   }

   public static DataObject transform(Reader jsonInputReader, boolean isTransformedJsonObject) throws IOException, JSONException, DataAccessException, DynamicValueHandlingException {
      if (jsonInputReader == null) {
         throw new IllegalArgumentException("jsonInputReader cannot be null");
      } else {
         char[] buff = new char[4096];
         StringBuilder jsonInput = new StringBuilder();
         Reader bufferedReader = null;

         try {
            bufferedReader = new BufferedReader(jsonInputReader);

            int len;
            while ((len = bufferedReader.read(buff)) != -1) {
               jsonInput.append(buff, 0, len);
            }
         } finally {
            if (bufferedReader != null) {
               bufferedReader.close();
            }
         }

         return isTransformedJsonObject ? getDataObjectFromTransformedJson(jsonInput.toString()) : getDataObjectFromSerializedJson(jsonInput.toString());
      }
   }

   public static DataObject transform(String jsonStr, boolean isTransformedJsonObject, boolean handleEnDecryption) throws IOException, JSONException, DataAccessException, DynamicValueHandlingException {
      Json2DoConverter json2doConv = new Json2DoConverter(jsonStr, handleEnDecryption);
      if (isTransformedJsonObject) {
         json2doConv.init(jsonStr);
         return json2doConv.dataObject;
      } else {
         Iterator<String> keys = json2doConv.jsonObject.keys();

         while (keys.hasNext()) {
            String tableName = keys.next();
            if (json2doConv.jsonObject.get(tableName) instanceof JSONArray) {
               json2doConv.addRowsFromSerilizedJsonArray(tableName, (JSONArray)json2doConv.jsonObject.get(tableName));
            }
         }

         return json2doConv.dataObject;
      }
   }

   public static DataObject transform(JSONObject jsonobj, boolean isTransformedJsonObject) throws IOException, JSONException, DataAccessException, DynamicValueHandlingException {
      return isTransformedJsonObject ? getDataObjectFromTransformedJson(jsonobj.toString()) : getDataObjectFromSerializedJson(jsonobj.toString());
   }

   public static DataObject transformJsonString(String jsonString, boolean isTransformedJsonObject) throws IOException, JSONException, DataAccessException, DynamicValueHandlingException {
      return isTransformedJsonObject ? getDataObjectFromTransformedJson(jsonString) : getDataObjectFromSerializedJson(jsonString);
   }

   private static DataObject getDataObjectFromSerializedJson(String jsonStr) throws JSONException, DataAccessException {
      Json2DoConverter json2doConv = new Json2DoConverter(jsonStr);
      Iterator<String> keys = json2doConv.jsonObject.keys();

      while (keys.hasNext()) {
         String tableName = keys.next();
         if (json2doConv.jsonObject.get(tableName) instanceof JSONArray) {
            json2doConv.addRowsFromSerilizedJsonArray(tableName, (JSONArray)json2doConv.jsonObject.get(tableName));
         }
      }

      return json2doConv.dataObject;
   }

   private static DataObject getDataObjectFromTransformedJson(String jsonStr) throws JSONException, DataAccessException, DynamicValueHandlingException {
      Json2DoConverter json2doConv = new Json2DoConverter(jsonStr);
      json2doConv.init(jsonStr);
      return json2doConv.dataObject;
   }

   private Json2DoConverter(String js) throws DataAccessException, JSONException {
      this(js, false);
   }

   private Json2DoConverter(String js, boolean handleEnDecryption) throws DataAccessException, JSONException {
      this.dataObject = DataAccess.constructDataObject();
      this.jsonObject = new JSONObject(js);
      this.handleEnDecryption = handleEnDecryption;
   }

   private void init(String jsonStr) throws JSONException, DataAccessException, DynamicValueHandlingException {
      Json2DoConverter.JSONObject1 jsonObj1 = new Json2DoConverter.JSONObject1(new JSONObject(jsonStr));
      Iterator<String> keys = jsonObj1.get().keys();

      while (keys.hasNext()) {
         String tableName = keys.next();
         this.addRowsFromTransformedJsonArray(tableName, jsonObj1.get().getJSONArray(tableName), null);
      }

      this.doUVHhandling();
   }

   private void doUVHhandling() throws JSONException {
      for (String uvhPattern : this.uvhChildRowsMap.keySet()) {
         List<Json2DoConverter.ChildRow> rows = this.uvhChildRowsMap.getList(uvhPattern);
         Object uvhValue = this.uvhMap.get(uvhPattern);
         if (uvhValue == null) {
            throw JsonUtil.createJsonExpception("No parent row available with id " + uvhPattern + " for these row(s) " + rows);
         }

         for (Json2DoConverter.ChildRow childRow : rows) {
            childRow.row.set(childRow.columnName, uvhValue);
            if (childRow.isPk) {
               ((WritableDataObject)this.dataObject).reIndex(childRow.row);
            }

            LOGGER.log(Level.FINEST, "chrow; {0}", childRow.row);
         }
      }
   }

   private void addRowsFromSerilizedJsonArray(String tableNameinLowerCase, JSONArray rowsArr) throws JSONException, DataAccessException {
      try {
         String tableName = null;
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableNameinLowerCase);
         if (null != td && td.isTemplate()) {
            tableName = tableNameinLowerCase;
         } else {
            tableName = MetaDataUtil.getDefinedTableName(tableNameinLowerCase);
         }

         JsonUtil.assertTableName(tableName);

         for (int i = 0; i < rowsArr.length(); i++) {
            JSONObject rowJson = rowsArr.getJSONObject(i);
            Row row = this.getRowFromSerializedJsonObject(tableName, rowsArr.getJSONObject(i));
            this.dataObject.addRow(row);
         }
      } catch (MetaDataException var8) {
         var8.printStackTrace();
      }
   }

   private void addRowsFromTransformedJsonArray(String displayName, JSONArray rowsArr, Row parentRow) throws JSONException, DataAccessException, DynamicValueHandlingException {
      String tableName = this.getTableName(displayName);
      JsonUtil.assertTableName(tableName);

      for (int i = 0; i < rowsArr.length(); i++) {
         Json2DoConverter.JSONObject1 rowJson = new Json2DoConverter.JSONObject1(rowsArr.getJSONObject(i));
         Row row = this.getRowFromTransformedJsonObject(tableName, rowsArr.getJSONObject(i), parentRow);
         this.dataObject.addRow(row);

         for (String childTableName : rowJson.childTables()) {
            this.addRowsFromTransformedJsonArray(childTableName, rowJson.get().getJSONArray(childTableName), row);
         }
      }
   }

   private Row getRowFromSerializedJsonObject(String tableName, JSONObject rowJson) throws JSONException, DataAccessException {
      Row row = new Row(tableName);
      Iterator jsoncols = rowJson.keys();

      for (ColumnDefinition columnDefn : this.getColumnDefs(tableName)) {
         String columnName = columnDefn.getColumnName();
         String key = columnName.toLowerCase();
         String datatype = columnDefn.getDataType();
         Object colValue = null;
         if (rowJson.has(key)) {
            Object value = rowJson.get(key);

            try {
               String dataType = columnDefn.getDataType();
               if (this.handleEnDecryption && columnDefn.isEncryptedColumn() && !DataTypeUtil.isUDT(dataType)) {
                  value = JsonUtil.decryptValue(String.valueOf(value));
               }

               colValue = MetaDataUtil.convert(value.toString(), dataType);
               row.set(columnName, colValue);
            } catch (MetaDataException var18) {
               try {
                  if (datatype.equals("DATE")) {
                     SimpleDateFormat sdf = new SimpleDateFormat("EE MMM dd HH:mm:ss z yyyy");
                     Date parsedDate = sdf.parse(value.toString());
                     java.sql.Date sqlDate = new java.sql.Date(parsedDate.getTime());
                     row.set(columnName, sqlDate);
                  } else if (!datatype.equals("DATETIME") && !datatype.equals("TIMESTAMP")) {
                     row.set(columnName, value);
                     LOGGER.log(Level.FINE, "Illegal column value {0} for datatype " + columnDefn.getDataType(), value);
                  } else {
                     SimpleDateFormat sdf = new SimpleDateFormat("EE MMM dd HH:mm:ss z yyyy");
                     Date parsedDate = sdf.parse(value.toString());
                     Timestamp timestamp = new Timestamp(parsedDate.getTime());
                     row.set(columnName, timestamp);
                  }
               } catch (Exception var17) {
                  row.set(columnName, value);
               }
            } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var19) {
               LOGGER.log(Level.FINE, "Exception when decrypting encrypted value.");
            }
         }
      }

      return row;
   }

   private Row getRowFromTransformedJsonObject(String tableName, JSONObject rowJson, Row parentRow) throws JSONException, DynamicValueHandlingException, DataAccessException {
      HashMap colVsValue = new HashMap();
      Iterator jsoncols = rowJson.keys();

      while (jsoncols.hasNext()) {
         String colName = (String)jsoncols.next();
         Object colvalue = rowJson.get(colName);
         colVsValue.put(colName, colvalue);
      }

      XmlRowTransformer rowProcessInstance = DynamicValueHandlerRepositry.getRowTransformer(tableName);
      if (rowProcessInstance != null) {
         rowProcessInstance.setColumnNames(tableName, colVsValue);
      }

      LOGGER.log(Level.FINEST, "actual colum name vs column value :{0}", colVsValue);
      Row row = new Row(tableName);

      for (ColumnDefinition columnDefn : this.getColumnDefs(tableName)) {
         String columnName = columnDefn.getColumnName();
         Object value = null;
         if (colVsValue.containsKey(columnName.toLowerCase())) {
            value = colVsValue.get(columnName.toLowerCase());
         }

         if (XmlDoUtil.checkIfDynamicValueGeneratorExists(tableName + ":" + columnName) && value != null) {
            Object dyvalue = this.getDynamicValue(tableName, columnName, value.toString());
            if (dyvalue != null) {
               value = dyvalue;
            }
         }

         if (value == null) {
            if (parentRow != null && columnDefn.isChildOf(parentRow.getTableName())) {
               value = parentRow.get(columnDefn.getParentColumn().getColumnName());
            } else {
               value = columnDefn.getDefaultValue();
            }
         }

         if (value != null && value instanceof String) {
            String valueStr = (String)value;
            if (columnDefn.getUniqueValueGeneration() != null) {
               if (this.isUVHPattern(valueStr, columnDefn)) {
                  this.uvhMap.put(valueStr, row.get(columnDefn.getColumnName()));
                  continue;
               }

               if (valueStr.toString().startsWith("UVH@")) {
                  value = valueStr;
               }
            } else if (columnDefn.getParentColumn() != null) {
               if (this.isUVHPattern(valueStr, columnDefn.getParentColumn())) {
                  this.uvhChildRowsMap.addToList(valueStr, new Json2DoConverter.ChildRow(row, columnName, columnDefn.isKey()));
                  LOGGER.log(Level.FINEST, "uvhchild; {0}" + columnName, this.uvhChildRowsMap);
               } else if (valueStr.toString().startsWith("UVH@")) {
                  value = valueStr;
               }
            }
         }

         Object colvalue = null;

         try {
            if (value != null) {
               String dataType = columnDefn.getDataType();
               if (this.handleEnDecryption && columnDefn.isEncryptedColumn() && !DataTypeUtil.isUDT(dataType)) {
                  value = JsonUtil.decryptValue(String.valueOf(value));
               }

               colvalue = XmlDoUtil.convert(value.toString(), dataType);
            }

            if (colVsValue.containsKey(columnName.toLowerCase(Locale.ENGLISH)) || colvalue != null) {
               row.set(columnName, colvalue);
            }
         } catch (Exception var15) {
            row.set(columnDefn.getColumnName(), value);
            LOGGER.log(Level.FINE, "Illegal column value {0} for datatype " + columnDefn.getDataType(), value);
         }
      }

      return row;
   }

   private boolean isUVHPattern(String input, ColumnDefinition columnDefn) {
      return input.toLowerCase().startsWith((columnDefn.getTableName() + ':' + columnDefn.getColumnName() + ':').toLowerCase());
   }

   private Long getLongValue(String valueStr, ColumnDefinition column) throws JSONException {
      try {
         return Long.valueOf(valueStr);
      } catch (NumberFormatException var4) {
         throw JsonUtil.createJsonExpception("Long value should be given for this column - " + column.getTableName() + '.' + column.getColumnName(), var4);
      }
   }

   private List<ColumnDefinition> getColumnDefs(String tableName) {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName).getColumnList();
      } catch (MetaDataException var3) {
         var3.printStackTrace();
         return null;
      }
   }

   private Object getDynamicValue(String tableName, String columnName, String columnValue) throws DynamicValueHandlingException, DataAccessException, JSONException {
      Object returnValue = null;
      Object temp = DynamicValueHandlerRepositry.dynamicHandlers.get(tableName + ":" + columnName);
      if (temp != null) {
         DVHandlerTemplate dvTemplate = (DVHandlerTemplate)temp;
         DynamicValueHandler handler = dvTemplate.getDynamicValueHandler();
         if (handler != null) {
            returnValue = handler.getColumnValue(dvTemplate.getTableName(), dvTemplate.getColumnName(), dvTemplate.getConfiguredAttributes(), columnValue);
            if (returnValue == null && handler instanceof SQLDynamicValueHandler) {
               String refTbName = dvTemplate.getConfiguredAttributes().getProperty("referred-table");
               String reftableNodename = DynamicValueHandlerRepositry.getTableDisplayName(refTbName);

               try {
                  if (reftableNodename == null) {
                     TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(refTbName);
                     reftableNodename = tableDef.getDisplayName();
                     if (reftableNodename == null) {
                        reftableNodename = refTbName;
                     }
                  }

                  reftableNodename = reftableNodename.toLowerCase(Locale.ENGLISH);
               } catch (MetaDataException var20) {
                  var20.printStackTrace();
               }

               if (this.jsonObject.has(reftableNodename) && dvTemplate.getConfiguredAttributes() != null) {
                  JSONArray jsonArr = this.jsonObject.getJSONArray(reftableNodename);
                  String cricol = dvTemplate.getConfiguredAttributes().getProperty("criteria-column");
                  DataObject tempDO = new WritableDataObject();

                  for (int i = 0; i < jsonArr.length(); i++) {
                     Row r = this.getRowFromTransformedJsonObject(refTbName, jsonArr.getJSONObject(i), null);
                     Object jsonColValue = r.get(cricol);
                     if (jsonColValue != null && jsonColValue.equals(columnValue)) {
                        tempDO.addRow(r);
                        break;
                     }
                  }

                  if (tempDO.size(refTbName) > 0) {
                     try {
                        handler.set(tempDO);
                        returnValue = handler.getColumnValue(
                           dvTemplate.getTableName(), dvTemplate.getColumnName(), dvTemplate.getConfiguredAttributes(), columnValue
                        );
                     } finally {
                        handler.set(null);
                     }
                  }
               }
            }
         }
      }

      return returnValue;
   }

   private String getTableName(String displayName) {
      String tableName = null;

      try {
         tableName = DynamicValueHandlerRepositry.getTableName(displayName);
         if (tableName == null) {
            tableName = MetaDataUtil.getDefinedTableNameByDisplayName(displayName);
            if (tableName == null) {
               tableName = displayName;
            }
         }

         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
         if (null != tableDef && tableDef.isTemplate()) {
            return tableName;
         }

         tableName = MetaDataUtil.getDefinedTableName(tableName);
         LOGGER.log(Level.FINE, "defined tablename : {0}", tableName);
      } catch (MetaDataException var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting table name", (Throwable)var4);
      }

      return tableName;
   }

   private class ChildRow {
      private Row row;
      private String columnName;
      private boolean isPk;

      ChildRow(Row row, String columnName, boolean isPk) {
         this.row = row;
         this.columnName = columnName;
         this.isPk = isPk;
      }
   }

   private static class JSONObject1 {
      private JSONObject jsonObj = null;
      private List<String> childTables = null;

      JSONObject1(JSONObject jsonObj) throws JSONException {
         this.jsonObj = jsonObj;
         if (jsonObj.length() == 0) {
            this.childTables = Collections.EMPTY_LIST;
         } else {
            this.childTables = new ArrayList<>();
            Iterator<String> keys = jsonObj.keys();

            while (keys.hasNext()) {
               String key = keys.next();
               if (jsonObj.get(key) instanceof JSONArray) {
                  this.childTables.add(key);
               }
            }
         }
      }

      JSONObject get() {
         return this.jsonObj;
      }

      Object getValue(String key) {
         try {
            return this.jsonObj.get(key);
         } catch (JSONException var3) {
            return null;
         }
      }

      List<String> childTables() {
         return this.childTables;
      }
   }

   private static class MultiMap<K, V> {
      private Map<K, List<V>> map = new Hashtable<>();

      private MultiMap() {
      }

      private Set<K> keySet() {
         return this.map.keySet();
      }

      private List<V> getList(K key) {
         return this.map.get(key);
      }

      private boolean addToList(K key, V value) {
         List<V> list = this.map.get(key);
         if (list == null) {
            list = new ArrayList<>();
            this.map.put(key, list);
         }

         return list.add(value);
      }
   }
}
