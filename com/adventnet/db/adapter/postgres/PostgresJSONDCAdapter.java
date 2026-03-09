package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.BulkInsertObject;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.DCAdapter;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.zoho.mickey.api.DataTypeUtil;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class PostgresJSONDCAdapter implements DCAdapter {
   private static final Logger LOGGER = Logger.getLogger(PostgresJSONDCAdapter.class.getName());
   private static String physicalColumnName = "DYJSONCOL";
   private DBAdapter dbAdapter = null;

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, Map<String, Integer> sqlTypes, Map<String, Object> value) throws SQLException {
      if (value != null) {
         Map<String, Object> valueMap = value;
         if (ps.toString().toLowerCase().startsWith("insert")) {
            Set<String> keys = valueMap.keySet();
            Iterator<String> i = keys.iterator();

            while (i.hasNext()) {
               String columnName = i.next();
               if (valueMap.get(columnName) == null) {
                  i.remove();
               }
            }
         }

         JSONObject dcValue = new JSONObject(valueMap);
         ps.setObject(columnIndex, dcValue.toString(), 1111);
      } else {
         ps.setNull(columnIndex, 1111);
      }
   }

   @Override
   public UpdateQuery getModifiedUpdateQuery(UpdateQuery query) throws MetaDataException {
      Map updateColumns = query.getUpdateColumns();
      Iterator<?> colIterator = updateColumns.keySet().iterator();
      Map<Column, Object> dynamicColumns = new HashMap<>();
      Map<Column, Object> staticColumns = new HashMap<>();

      while (colIterator.hasNext()) {
         Column updateCol = (Column)colIterator.next();
         if (MetaDataUtil.getTableDefinitionByName(query.getTableName()).getColumnDefinitionByName(updateCol.getColumnName()).isDynamic()) {
            dynamicColumns.put(updateCol, updateColumns.get(updateCol));
         } else {
            staticColumns.put(updateCol, updateColumns.get(updateCol));
         }
      }

      UpdateQuery uq = null;
      if (!dynamicColumns.isEmpty()) {
         uq = new UpdateQueryImpl(query.getTableName());
         if (dynamicColumns.isEmpty()) {
            for (Column col : staticColumns.entrySet()) {
               uq.setUpdateColumn(col.getColumnName(), staticColumns.get(col));
            }
         } else {
            for (Column col : staticColumns.keySet()) {
               uq.setUpdateColumn(col.getColumnName(), staticColumns.get(col));
            }

            colIterator = dynamicColumns.keySet().iterator();
            Column col = (Column)colIterator.next();
            String physicalColumn = MetaDataUtil.getTableDefinitionByName(query.getTableName())
               .getColumnDefinitionByName(col.getColumnName())
               .getPhysicalColumn();
            Column func = Column.createFunction(
               "JSONB_UPDATE", new Function.ReservedParameter(uq.getTableName() + "." + physicalColumn), new Function.ReservedParameter("?")
            );
            func.setType(2000);
            uq.setUpdateColumn(
               MetaDataUtil.getTableDefinitionByName(query.getTableName()).getColumnDefinitionByName(col.getColumnName()).getPhysicalColumn(), func
            );
         }

         uq.setCriteria(query.getCriteria());

         for (Join join : query.getJoins()) {
            uq.addJoin(join);
         }
      } else {
         uq = query;
      }

      return uq;
   }

   @Override
   public void addDynamicColumn(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      try {
         ColumnDefinition colDef = (ColumnDefinition)alterTableQuery.getAlterOperations().get(0).getAlterObject();
         String dataType = colDef.getDataType();
         if (DataTypeUtil.isEDT(dataType)) {
            dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
         } else if (DataTypeUtil.isUDT(dataType) && colDef.isEncryptedColumn()) {
            Column c = new Column(alterTableQuery.getTableName(), null);
            c.setDataType(dataType);
            String encryptedString = DataTypeManager.getDataTypeDefinition(dataType)
               .getDTSQLGenerator(this.dbAdapter.getDBType())
               .getDTSpecificDecryptionString(c, "?");
            if (!encryptedString.equals("?")) {
               throw new IllegalArgumentException(colDef.getDataType() + " is not allowed for jsondc");
            }

            if (colDef.getDefaultValue() != null) {
               throw new IllegalArgumentException(colDef.getDataType() + " is not allowed for jsondc with default value");
            }
         }

         if (!dataType.equals("SCHAR") && !dataType.equals("BLOB") && !dataType.equals("SBLOB")) {
            TableDefinition td = alterTableQuery.getTableDefinition();
            if (td == null) {
               td = MetaDataUtil.getTableDefinitionByName(alterTableQuery.getTableName());
            }

            if (td.getDynamicColumnNames() == null) {
               ColumnDefinition clonedColDef = (ColumnDefinition)colDef.clone();
               AlterTableQueryImpl modifiedAtq = new AlterTableQueryImpl(alterTableQuery.getTableName());
               modifiedAtq.addColumn(clonedColDef);
               clonedColDef.setColumnName(physicalColumnName);
               clonedColDef.setNullable(true);
               clonedColDef.setDefaultValue(null);
               clonedColDef.setDataType("DCJSON");
               clonedColDef.setTableName(alterTableQuery.getTableName());
               this.dbAdapter.alterTable(connection, modifiedAtq);
            }

            colDef.setPhysicalColumn(physicalColumnName);
         } else {
            throw new IllegalArgumentException(colDef.getDataType() + " is not allowed for jsondc");
         }
      } catch (CloneNotSupportedException var8) {
         throw new SQLException(var8.getMessage(), var8);
      } catch (QueryConstructionException var9) {
         throw new SQLException(var9.getMessage(), var9);
      } catch (MetaDataException var10) {
         throw new SQLException(var10.getMessage(), var10);
      }
   }

   @Override
   public void deleteDynamicColumn(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      try {
         TableDefinition td = alterTableQuery.getTableDefinition();
         if (td == null) {
            td = MetaDataUtil.getTableDefinitionByName(alterTableQuery.getTableName());
         }

         if (td.getDynamicColumnNames().size() == 1) {
            AlterTableQueryImpl modifiedAtq = new AlterTableQueryImpl(alterTableQuery.getTableName());
            modifiedAtq.removeColumn(physicalColumnName);
            this.dbAdapter.alterTable(connection, modifiedAtq);
         }
      } catch (QueryConstructionException var5) {
         throw new SQLException(var5.getMessage(), var5);
      } catch (MetaDataException var6) {
         throw new SQLException(var6.getMessage(), var6);
      }
   }

   @Override
   public void validateVersion(Connection conn) {
      try {
         DatabaseMetaData dbm = conn.getMetaData();
         String version = dbm.getDatabaseProductVersion();
         LOGGER.log(Level.INFO, "Postgres version : {0}", version);
         Float dbVer = new Float(dbm.getDatabaseMajorVersion() + "." + dbm.getDatabaseMinorVersion());
         if (!(dbVer >= new Float("9.5"))) {
            throw new UnsupportedOperationException("This version of Postgres :: " + version + " is not supported for dynamic columns of type jsondc");
         }

         LOGGER.log(Level.INFO, "This version of Postgres :: {0} is supported for dynamic columns of type jsondc", version);
      } catch (SQLException var5) {
         LOGGER.log(Level.INFO, "Unable to validate version for dynamic columns of type jsondc");
         var5.printStackTrace();
      }
   }

   @Override
   public void modifyDynamicColumn(Connection conn, AlterTableQuery alterTableQuery) throws SQLException {
   }

   @Override
   public void renameDynamicColumn(Connection conn, AlterTableQuery alterTableQuery) throws SQLException {
      throw new UnsupportedOperationException("Renaming JSON type dynamic column is not supported yet.");
   }

   @Override
   public String getDataType(String tableName, String columnName) {
      return "DCJSON";
   }

   @Override
   public void deleteAllDynamicColumns(Connection connection, String tableName) throws SQLException {
      try {
         List<String> dynamicColumns = MetaDataUtil.getTableDefinitionByName(tableName).getDynamicColumnNames();
         if (dynamicColumns != null) {
            AlterTableQueryImpl modifiedAtq = new AlterTableQueryImpl(tableName);
            modifiedAtq.removeColumn(physicalColumnName);
            LOGGER.log(Level.INFO, this.dbAdapter.getSQLGenerator().getSQLForAlterTable(modifiedAtq));
            this.dbAdapter.alterTable(connection, modifiedAtq);
         }
      } catch (QueryConstructionException var5) {
         throw new SQLException(var5.getMessage(), var5);
      } catch (MetaDataException var6) {
         throw new SQLException(var6.getMessage(), var6);
      }
   }

   @Override
   public void preAlterTable(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      try {
         for (AlterOperation ao : alterTableQuery.getAlterOperations()) {
            if (ao.getOperationType() == 20) {
               String columnName = (String)ao.getAlterObject();
               ColumnDefinition cd = MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getColumnDefinitionByName(columnName);
               if (cd.getPhysicalColumn() != null) {
                  UpdateQuery uq = new UpdateQueryImpl(cd.getTableName());
                  uq.setUpdateColumn(cd.getColumnName(), null);

                  try (Statement s = connection.createStatement()) {
                     s.execute(this.dbAdapter.getSQLGenerator().getSQLforUpdate(uq));
                  }
               }
            }
         }
      } catch (QueryConstructionException | MetaDataException var21) {
         throw new SQLException(var21.getMessage(), var21);
      }
   }

   @Override
   public void initDBAdapter(DBAdapter dbAdapter) {
      if (this.dbAdapter == null) {
         this.dbAdapter = dbAdapter;
      } else {
         LOGGER.log(Level.WARNING, "DBAdapter has already been initialized. Existing value :: {0}", this.dbAdapter);
      }
   }

   @Override
   public void loadDynamicColumnDetails(BulkInsertObject bio, BulkLoad bulk, List<String> dynamicColumns, int[] recomputedIndex, int startingIndex) throws MetaDataException {
      bio.addColName(physicalColumnName);
      bio.addColTypeName("DCJSON");
      bio.addColType(1111);

      for (String dynamicColumn : dynamicColumns) {
         recomputedIndex[bulk.getColumnNames().indexOf(dynamicColumn)] = startingIndex;
      }
   }

   @Override
   public Object getModifiedObjectForDynamicColumn(Object oldValue, String newColumnName, Object newValue) throws JSONException {
      if (oldValue == null) {
         JSONObject dcValue = new JSONObject();
         dcValue.put(newColumnName, newValue);
         return dcValue;
      } else if (oldValue instanceof JSONObject) {
         JSONObject dcValue = (JSONObject)oldValue;
         dcValue.put(newColumnName, newValue);
         return dcValue;
      } else if (oldValue instanceof Map) {
         JSONObject dcValue = new JSONObject((Map)oldValue);
         dcValue.put(newColumnName, newValue);
         return dcValue;
      } else {
         throw new IllegalArgumentException("Unknown old value format");
      }
   }
}
