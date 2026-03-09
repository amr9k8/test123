package com.adventnet.persistence.json;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.SequenceGeneratorRepository;
import com.adventnet.persistence.xml.DynamicValueHandlerRepositry;
import com.adventnet.persistence.xml.DynamicValueHandlerUtil;
import com.adventnet.persistence.xml.DynamicValueHandlingException;
import com.adventnet.persistence.xml.ParentChildrenMap;
import com.adventnet.persistence.xml.XmlDoUtil;
import com.adventnet.persistence.xml.XmlRowTransformer;
import com.zoho.mickey.api.DataTypeUtil;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class Do2JsonConverter {
   private static final String CLASS_NAME = Do2JsonConverter.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);
   private HashMap rowVsJsonObj = new HashMap();
   private List uvhPatternList = new ArrayList();
   private boolean useuvh;
   private boolean handleEnDecryption;
   private ParentChildrenMap rootNode;
   private DataObject dataObject;
   private JSONObject jsonObject;

   public static void transform(DataObject dataObject, String filePath) throws IOException, JSONException, DataAccessException, DynamicValueHandlingException {
      transform(dataObject, filePath, false);
   }

   public static void transform(DataObject dataObject, String filePath, boolean useuvh) throws IOException, JSONException, DataAccessException, DynamicValueHandlingException {
      PrintWriter out = new PrintWriter(filePath);

      try {
         transform(dataObject, out, useuvh);
      } finally {
         if (out != null) {
            out.flush();
            out.close();
         }
      }
   }

   public static void transform(DataObject dataObject, Writer writer) throws IOException, JSONException, DataAccessException, DynamicValueHandlingException {
      transform(dataObject, writer, false);
   }

   public static void transform(DataObject dataObject, Writer writer, boolean useuvh) throws IOException, JSONException, DataAccessException, DynamicValueHandlingException {
      if (writer == null) {
         throw new IllegalArgumentException("Writer param cannot be null");
      } else {
         writer.write(getJsonString(dataObject, useuvh));
      }
   }

   public static void serialize(DataObject dataObject, String filePath) throws IOException, JSONException, DataAccessException {
      PrintWriter out = new PrintWriter(filePath);

      try {
         serialize(dataObject, out);
      } finally {
         if (out != null) {
            out.flush();
            out.close();
         }
      }
   }

   public static void serialize(DataObject dataObject, Writer writer) throws IOException, JSONException, DataAccessException {
      if (writer == null) {
         throw new IllegalArgumentException("Writer param cannot be null");
      } else {
         writer.write(getSerializedJsonString(dataObject));
      }
   }

   public static String getJsonString(DataObject dataObject) throws JSONException, DataAccessException, DynamicValueHandlingException {
      return getJsonString(dataObject, false);
   }

   public static String getJsonString(DataObject dataObject, boolean useuvh) throws JSONException, DataAccessException, DynamicValueHandlingException {
      return getJsonObject(dataObject, useuvh).toString();
   }

   public static JSONObject getJsonObject(DataObject dataObject) throws JSONException, DataAccessException, DynamicValueHandlingException {
      return getJsonObject(dataObject, false);
   }

   public static JSONObject getJsonObject(DataObject dataObject, boolean useuvh) throws JSONException, DataAccessException, DynamicValueHandlingException {
      Do2JsonConverter jsonConv = null;

      try {
         jsonConv = new Do2JsonConverter(XmlDoUtil.getPCM("root", dataObject), dataObject, useuvh);
      } catch (Exception var4) {
         throw JsonUtil.createJsonExpception("Problem during [DO to JSON] conversion", var4);
      }

      jsonConv.initTransformation();
      return jsonConv.jsonObject;
   }

   public static JSONObject getJsonObject(DataObject dataObject, boolean useuvh, boolean handleEnDecryption) throws Exception {
      Do2JsonConverter jsonConv = null;

      try {
         jsonConv = new Do2JsonConverter(XmlDoUtil.getPCM("root", dataObject), dataObject, useuvh, handleEnDecryption);
      } catch (Exception var5) {
         throw JsonUtil.createJsonExpception("Problem during [DO to JSON] conversion", var5);
      }

      jsonConv.initTransformation();
      return jsonConv.jsonObject;
   }

   public static String getSerializedJsonString(DataObject dataObject) throws JSONException, DataAccessException {
      return getSerializedJSONObject(dataObject).toString();
   }

   public static JSONObject getSerializedJSONObject(DataObject dataObject) throws JSONException, DataAccessException {
      Do2JsonConverter jsonConv = null;

      try {
         jsonConv = new Do2JsonConverter(dataObject);
      } catch (Exception var4) {
         throw JsonUtil.createJsonExpception("Problem during [DO to JSON] conversion", var4);
      }

      try {
         jsonConv.initSerialization();
      } catch (MetaDataException var3) {
         throw new JSONException("Meta Data Exception has occured : " + var3.getMessage());
      }

      return jsonConv.jsonObject;
   }

   private Do2JsonConverter(ParentChildrenMap rootNode, DataObject dataObject, boolean useUvhPattern) {
      this(rootNode, dataObject, useUvhPattern, false);
   }

   private Do2JsonConverter(ParentChildrenMap rootNode, DataObject dataObject, boolean useUvhPattern, boolean handleEnDecryption) {
      this.rootNode = rootNode;
      this.dataObject = dataObject;
      this.jsonObject = new JSONObject();
      this.useuvh = useUvhPattern;
      this.handleEnDecryption = handleEnDecryption;
   }

   private Do2JsonConverter(DataObject dataObject) {
      this.dataObject = dataObject;
      this.jsonObject = new JSONObject();
   }

   private void initSerialization() throws DataAccessException, JSONException, MetaDataException {
      for (String tableName : this.dataObject.getTableNames()) {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         this.jsonObject
            .put(null != td ? (td.isTemplate() ? tableName : tableName.toLowerCase()) : tableName.toLowerCase(), this.getSerializedJsonArray(tableName));
      }
   }

   private void initTransformation() throws DataAccessException, JSONException, DynamicValueHandlingException {
      for (ParentChildrenMap tableNode : getChildNodes(this.rootNode)) {
         String tableName = tableNode.getElementName();
         this.jsonObject.put(this.getDisplayName(tableName), this.getTableJson(tableNode, this.dataObject.getRows(tableName), false));
      }
   }

   private JSONArray getSerializedJsonArray(String tablename) throws JSONException, DataAccessException {
      JSONArray toRet = new JSONArray();
      Iterator<Row> rows = this.dataObject.getRows(tablename);

      while (rows.hasNext()) {
         Row row = rows.next();
         JSONObject rowJson = row.getAsJSON();
         if (rowJson == null) {
            rowJson = new JSONObject();
         }

         toRet.put(rowJson);
      }

      return toRet;
   }

   private JSONArray getTableJson(ParentChildrenMap node, Iterator<Row> rowsIter, Boolean isChildTable) throws JSONException, DataAccessException, DynamicValueHandlingException {
      JsonUtil.assertTableName(node.getElementName());
      JSONArray toRet = new JSONArray();
      if (!isChildTable) {
         while (rowsIter.hasNext()) {
            JSONObject rowJson = new JSONObject();
            Row row = rowsIter.next();
            this.insertRow(node, row, rowJson, false);
            this.rowVsJsonObj.put(row, rowJson);
            toRet.put(rowJson);
         }
      } else {
         String childTableName = node.getElementName();
         String childTableDisplayName = this.getDisplayName(childTableName);
         String parentTableName = node.getMasterTableName();
         Iterator<Row> childRows = this.dataObject.getRows(childTableName);
         JSONArray rootArray = new JSONArray();

         while (childRows.hasNext()) {
            JSONObject rowjson = new JSONObject();
            Row row = childRows.next();
            ForeignKeyDefinition fkdef = QueryConstructor.getSuitableFK(childTableName, parentTableName);
            Join join = QueryConstructor.getJoin(fkdef);
            Row parentRow = this.dataObject.getRow(parentTableName, row, join);
            if (parentRow == null) {
               this.insertRow(node, row, rowjson, false);
               this.rowVsJsonObj.put(row, rowjson);
               rootArray.put(rowjson);
            } else {
               this.insertRow(node, row, rowjson, true);
               this.rowVsJsonObj.put(row, rowjson);
               JSONObject parentJson = (JSONObject)this.rowVsJsonObj.get(parentRow);
               if (parentJson.isNull(childTableDisplayName)) {
                  JSONArray newchildArray = new JSONArray();
                  newchildArray.put(rowjson);
                  parentJson.put(childTableDisplayName, newchildArray);
               } else {
                  JSONArray childArray = parentJson.getJSONArray(childTableDisplayName);
                  childArray.put(rowjson);
                  parentJson.put(childTableDisplayName, childArray);
               }
            }
         }

         if (rootArray.length() > 0) {
            this.jsonObject.put(childTableDisplayName, rootArray);
         }
      }

      for (ParentChildrenMap childNode : getChildNodes(node)) {
         this.getTableJson(childNode, this.dataObject.getRows(childNode.getElementName()), true);
      }

      return toRet;
   }

   private void insertRow(ParentChildrenMap node, Row row, JSONObject rowJson, Boolean isChildRow) throws JSONException, DynamicValueHandlingException {
      try {
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(row.getTableName());
         SequenceGeneratorRepository.initGeneratorValues(tableDef);
         List<String> columnNames = new ArrayList<>(tableDef.getColumnNames());
         HashMap colVsvalue = new HashMap();
         DynamicValueHandlerUtil util = new DynamicValueHandlerUtil();
         HashMap dynamicValues = util.getDynamicValues(row.getTableName(), columnNames, row, this.dataObject);
         LOGGER.log(Level.FINEST, "row; {0}", row);

         for (ColumnDefinition columnDefn : tableDef.getColumnList()) {
            if (!columnDefn.isChildOf(node.getMasterTableName()) || !isChildRow) {
               String columnName = columnDefn.getColumnName();
               Object columnValue = row.get(columnName);
               Object defaultValue = columnDefn.getDefaultValue();
               if (columnValue != null && !columnValue.equals(defaultValue)) {
                  ColumnDefinition parentcolmDefn = columnDefn.getParentColumn();
                  if (parentcolmDefn != null && parentcolmDefn.getUniqueValueGeneration() != null && this.useuvh) {
                     String tableName = parentcolmDefn.getTableName().toLowerCase();
                     String parentcolumn = parentcolmDefn.getColumnName().toLowerCase();
                     String template = tableName + ":" + parentcolumn;
                     String rowValue = String.valueOf(columnValue);
                     String key = template + ":" + rowValue;

                     try {
                        Criteria criteria = new Criteria(new Column(parentcolmDefn.getTableName(), parentcolmDefn.getColumnName()), columnValue, 0);
                        Row parentRow = this.dataObject.getRow(parentcolmDefn.getTableName(), criteria);
                        if (this.uvhPatternList.contains(key) || parentRow != null) {
                           columnValue = key;
                        }
                     } catch (Exception var26) {
                        LOGGER.log(Level.FINEST, "Exception in fetching matching parent row- {0}", var26.getMessage());
                     }
                  }

                  if (columnDefn.getDataType().equals("DATE")) {
                     SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");
                     if (columnValue instanceof String) {
                        try {
                           columnValue = formatter.parseObject((String)columnValue);
                           columnValue = formatter.format(columnValue);
                        } catch (Exception var25) {
                           var25.printStackTrace();
                           throw new DynamicValueHandlingException(var25.getLocalizedMessage());
                        }
                     } else {
                        columnValue = formatter.format((Date)columnValue);
                     }
                  }

                  if (columnDefn.getDataType().equals("DATETIME") || columnDefn.getDataType().equals("TIMESTAMP")) {
                     SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                     if (columnValue instanceof String) {
                        try {
                           columnValue = formatter.parseObject((String)columnValue);
                           columnValue = formatter.format(columnValue);
                        } catch (Exception var24) {
                           var24.printStackTrace();
                           throw new DynamicValueHandlingException(var24.getLocalizedMessage());
                        }
                     } else {
                        columnValue = formatter.format((Date)columnValue);
                     }
                  }

                  if (dynamicValues.containsKey(columnName)) {
                     columnValue = dynamicValues.get(columnName);
                     if (columnValue == null) {
                        continue;
                     }
                  }

                  Object colval = this.getValue(columnValue, columnDefn);
                  colVsvalue.put(columnName, colval);
               }
            }
         }

         XmlRowTransformer rowProcessInstance = DynamicValueHandlerRepositry.getRowTransformer(row.getTableName());
         if (rowProcessInstance != null) {
            rowProcessInstance.setDisplayNames(row.getTableName(), colVsvalue);
         }

         LOGGER.log(Level.FINEST, "col name Vs value:{0} ", colVsvalue);

         for (Entry col : colVsvalue.entrySet()) {
            rowJson.put(col.getKey().toString().toLowerCase(), col.getValue());
         }
      } catch (PersistenceException var27) {
         throw JsonUtil.createJsonExpception("Problem during [DO to JSON] conversion", var27);
      } catch (MetaDataException var28) {
         throw JsonUtil.createJsonExpception("Problem during [DO to JSON] conversion", var28);
      }
   }

   private Object getValue(Object colvalue, ColumnDefinition coldef) {
      String columnName = coldef.getColumnName();
      if (coldef.getUniqueValueGeneration() != null && this.useuvh) {
         String tableName = coldef.getTableName().toLowerCase();
         String template = tableName + ":" + columnName.toLowerCase();
         String rowValue = String.valueOf(colvalue);
         String key = template + ":" + rowValue;
         this.uvhPatternList.add(key);
         return key;
      } else {
         if (this.handleEnDecryption && coldef.isEncryptedColumn() && !DataTypeUtil.isUDT(coldef.getDataType())) {
            try {
               return JsonUtil.encryptValue(colvalue.toString());
            } catch (Exception var8) {
               LOGGER.log(Level.FINE, "Exception in encrypting value");
            }
         }

         return colvalue instanceof Long ? colvalue.toString() : colvalue;
      }
   }

   private static List getChildNodes(ParentChildrenMap node) {
      List childs = node.getChildPCMs();
      return childs != null ? childs : Collections.emptyList();
   }

   private String getDisplayName(String tableName) {
      String displayname = DynamicValueHandlerRepositry.getTableDisplayName(tableName);

      try {
         if (displayname == null) {
            TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
            if (tableDef.isTemplate()) {
               displayname = tableName;
               return tableName;
            }

            displayname = tableDef.getDisplayName();
            if (displayname == null) {
               displayname = tableName;
            }
         }
      } catch (MetaDataException var4) {
         var4.printStackTrace();
      }

      return displayname.toLowerCase();
   }
}
