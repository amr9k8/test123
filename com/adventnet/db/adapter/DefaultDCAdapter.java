package com.adventnet.db.adapter;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.UpdateQuery;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultDCAdapter implements DCAdapter {
   private static final Logger LOGGER = Logger.getLogger(DefaultDCAdapter.class.getName());
   private DBAdapter dbAdapter = null;

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, Map<String, Integer> sqlTypes, Map<String, Object> dyValues) throws SQLException {
      for (String columnName : dyValues.keySet()) {
         this.dbAdapter.setValue(ps, columnIndex++, sqlTypes.get(columnName), dyValues.get(columnName));
      }
   }

   @Override
   public UpdateQuery getModifiedUpdateQuery(UpdateQuery query) {
      return query;
   }

   @Override
   public void addDynamicColumn(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      AlterTableQuery modifiedAtq = new AlterTableQueryImpl(alterTableQuery.getTableName());

      try {
         ColumnDefinition colDef = (ColumnDefinition)alterTableQuery.getAlterOperations().get(0).getAlterObject();
         modifiedAtq.addColumn(colDef);
      } catch (QueryConstructionException var5) {
         throw new SQLException(var5.getMessage(), var5);
      }

      LOGGER.log(Level.FINE, "Formed AlterQuery Object :: {0}", modifiedAtq);
      this.dbAdapter.alterTable(connection, modifiedAtq);
   }

   @Override
   public void deleteDynamicColumn(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      AlterTableQuery modifiedAtq = new AlterTableQueryImpl(alterTableQuery.getTableName());

      try {
         modifiedAtq.removeColumn((String)alterTableQuery.getAlterOperations().get(0).getAlterObject());
      } catch (QueryConstructionException var5) {
         throw new SQLException(var5.getMessage(), var5);
      }

      LOGGER.log(Level.FINE, "Formed AlterQuery Object :: {0}", modifiedAtq);
      this.dbAdapter.alterTable(connection, modifiedAtq);
   }

   @Override
   public void validateVersion(Connection conn) {
   }

   @Override
   public void modifyDynamicColumn(Connection conn, AlterTableQuery alterTableQuery) throws SQLException {
      AlterTableQuery modifiedAtq = new AlterTableQueryImpl(alterTableQuery.getTableName());

      try {
         ColumnDefinition cd = (ColumnDefinition)alterTableQuery.getAlterOperations().get(0).getAlterObject();
         modifiedAtq.modifyColumn(cd.getColumnName(), cd);
      } catch (QueryConstructionException var5) {
         throw new SQLException(var5.getMessage(), var5);
      }

      LOGGER.log(Level.FINE, "Formed AlterQuery Object :: {0}", modifiedAtq);
      this.dbAdapter.alterTable(conn, modifiedAtq);
   }

   @Override
   public void renameDynamicColumn(Connection conn, AlterTableQuery alterTableQuery) throws SQLException {
      AlterTableQuery modifiedAtq = new AlterTableQueryImpl(alterTableQuery.getTableName());

      try {
         String[] names = (String[])alterTableQuery.getAlterOperations().get(0).getAlterObject();
         modifiedAtq.renameColumn(names[0], names[1]);
      } catch (QueryConstructionException var5) {
         throw new SQLException(var5.getMessage(), var5);
      }

      LOGGER.log(Level.FINE, "Formed AlterQuery Object :: {0}", modifiedAtq);
      this.dbAdapter.alterTable(conn, modifiedAtq);
   }

   @Override
   public String getDataType(String tableName, String columnName) throws MetaDataException {
      return MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(columnName).getDataType();
   }

   @Override
   public void deleteAllDynamicColumns(Connection connection, String tableName) throws SQLException {
      try {
         List<String> dynamicColumns = MetaDataUtil.getTableDefinitionByName(tableName).getDynamicColumnNames();
         if (dynamicColumns != null) {
            AlterTableQuery atq = new AlterTableQueryImpl(tableName);

            for (String columnName : dynamicColumns) {
               atq.removeColumn(columnName, true);
            }

            LOGGER.log(Level.INFO, this.dbAdapter.getSQLGenerator().getSQLForAlterTable(atq));
            this.dbAdapter.alterTable(connection, atq);
         }
      } catch (QueryConstructionException var7) {
         throw new SQLException(var7.getMessage(), var7);
      } catch (MetaDataException var8) {
         throw new SQLException(var8.getMessage(), var8);
      }
   }

   @Override
   public void preAlterTable(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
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
   public Object getModifiedObjectForDynamicColumn(Object oldValue, String newColumnName, Object newValue) {
      return newValue;
   }

   @Override
   public void loadDynamicColumnDetails(BulkInsertObject bio, BulkLoad bulk, List<String> dynamicColumns, int[] recomputedIndex, int index) throws MetaDataException {
      for (String columnName : dynamicColumns) {
         bio.addColName(columnName);
         bio.addColTypeName(MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(columnName).getDataType());
         bio.addColType(MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(columnName).getSQLType());
         recomputedIndex[bulk.getColumnNames().indexOf(columnName)] = index++;
      }
   }
}
