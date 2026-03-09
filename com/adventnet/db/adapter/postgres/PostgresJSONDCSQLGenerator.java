package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.DCSQLGenerator;
import com.adventnet.db.adapter.SQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class PostgresJSONDCSQLGenerator implements DCSQLGenerator {
   private static final Logger LOGGER = Logger.getLogger(PostgresJSONDCSQLGenerator.class.getName());
   private SQLGenerator sqlGenerator = null;

   @Override
   public void getColumnsBufferForInsert(String tableName, Map<Column, Object> values, StringBuilder buffer) throws QueryConstructionException {
      if (values == null || values.isEmpty()) {
         buffer.append("DYJSONCOL");
      }

      String columnName = values.entrySet().iterator().next().getKey().getDefinition().getPhysicalColumn();
      buffer.append(columnName);
   }

   @Override
   public List<String> getDCColumnNames(Map<Column, Object> values) throws QueryConstructionException {
      List<String> columnNames = new ArrayList<>(1);
      if (values == null || values.isEmpty()) {
         columnNames.add("DYJSONCOL");
      }

      String columnName = values.entrySet().iterator().next().getKey().getDefinition().getPhysicalColumn();
      columnNames.add(columnName);
      return columnNames;
   }

   @Override
   public void getValueBufferForInsert(String tableName, Map<Column, Object> values, StringBuilder valueBuffer) throws QueryConstructionException {
      if (values == null || values.isEmpty()) {
         valueBuffer.append("null");
      } else if (values.containsValue(QueryConstants.PREPARED_STMT_CONST)) {
         valueBuffer.append("?");
      } else {
         Map<String, Object> keyVsValue = new HashMap<>();

         for (Column dyCol : values.keySet()) {
            if (values.get(dyCol) != null) {
               keyVsValue.put(dyCol.getColumnName(), values.get(dyCol));
            }
         }

         JSONObject dcValue = new JSONObject(keyVsValue);
         valueBuffer.append("'");
         valueBuffer.append(dcValue.toString());
         valueBuffer.append("'");
      }
   }

   @Override
   public String getDCSpecificColumnName(String columnName) {
      return "DYJSONCOL->>'" + columnName + "'";
   }

   @Override
   public String getDCSpecificColumnName(String tableName, String columnName) {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName).getDynamicColumnNames() != null
               && MetaDataUtil.getTableDefinitionByName(tableName).getDynamicColumnNames().contains(columnName)
            ? this.getDCSpecificColumnName(columnName)
            : this.sqlGenerator.getDBSpecificColumnName(columnName);
      } catch (MetaDataException var4) {
         var4.printStackTrace();
         return null;
      }
   }

   @Override
   public String getSQLForCast(String columnString, Column column) {
      try {
         return "(" + columnString + ")::" + this.sqlGenerator.getDBDataType(column.getDefinition());
      } catch (QueryConstructionException var4) {
         var4.printStackTrace();
         return "";
      }
   }

   @Override
   public String getDCDataType(String columnName) {
      return "DCJSON";
   }

   @Override
   public int getDCSQLType(String columnName) {
      return 1111;
   }

   @Override
   public Map getModifiedValueForUpdate(String tableName, Map<Column, Object> dyValues) throws MetaDataException {
      if (dyValues != null && !dyValues.isEmpty()) {
         String physicalColumn = null;
         Map<String, Object> keyVsValue = new HashMap<>();

         for (Column dyCol : dyValues.keySet()) {
            if (physicalColumn == null) {
               physicalColumn = MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(dyCol.getColumnName()).getPhysicalColumn();
            }

            if (dyValues.get(dyCol) != QueryConstants.PREPARED_STMT_CONST) {
               keyVsValue.put(dyCol.getColumnName(), dyValues.get(dyCol));
            }
         }

         JSONObject dcValue = new JSONObject(keyVsValue);
         Column func = Column.createFunction(
            "JSONB_UPDATE",
            new Function.ReservedParameter(tableName + "." + physicalColumn),
            keyVsValue.isEmpty() ? new Function.ReservedParameter("?") : dcValue.toString()
         );
         func.setType(2000);
         Map values = new HashMap();
         values.put(Column.getColumn(tableName, physicalColumn), func);
         return values;
      } else {
         return null;
      }
   }

   @Override
   public boolean isUniqueKeySupported() {
      return false;
   }

   @Override
   public void initSQLGenerator(SQLGenerator sqlGenerator) {
      if (this.sqlGenerator == null) {
         this.sqlGenerator = sqlGenerator;
      } else {
         LOGGER.log(Level.WARNING, "SQLGenerator has already been initialized. Existing value :: {0}", this.sqlGenerator);
      }
   }

   @Override
   public String getSQLForArchiveTableCheckConstraint(String invisibleTable, List<ColumnDefinition> colDefs) {
      return null;
   }
}
