package com.adventnet.db.adapter;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.QueryConstructionException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class UUIDDTAdapter implements DTAdapter {
   @Override
   public int getJavaSQLType() {
      return 1111;
   }

   @Override
   public void validateAlterOperation(Connection conn, AlterOperation ao) throws QueryConstructionException, SQLException {
      ColumnDefinition modColDef = (ColumnDefinition)ao.getAlterObject();
      String columnName = modColDef.getColumnName();
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(ao.getTableName());
      } catch (MetaDataException var11) {
         throw new QueryConstructionException("Exception occurred while fetching the tableDefinition for the tableName :: [" + ao.getTableName() + "]", var11);
      }

      ColumnDefinition oldColDef = td.getColumnDefinitionByName(columnName);
      String oldDataType = oldColDef.getDataType();
      int nullCount = this.getNullCount(conn, ao.getTableName(), columnName);
      int totalCount = this.getTotalRowCount(conn, ao.getTableName());
      int notNullCount = totalCount - nullCount;
      if (notNullCount > 0 && !modColDef.getDataType().equals(oldDataType)) {
         throw new QueryConstructionException(
            "Datatype ["
               + oldDataType
               + "] of the column ["
               + td.getTableName()
               + "."
               + columnName
               + "] can be changed to ["
               + modColDef.getDataType()
               + "] only when the column is empty."
         );
      }
   }

   private int getNullCount(Connection conn, String tableName, String columnName) throws SQLException {
      StringBuilder sb = new StringBuilder();
      sb.append("SELECT COUNT(*) FROM ");
      sb.append(tableName);
      sb.append(" WHERE ");
      sb.append(columnName);
      sb.append(" IS NULL");

      int var9;
      try (
         Statement s = conn.createStatement();
         ResultSet rs = s.executeQuery(sb.toString());
      ) {
         var9 = rs.next() ? rs.getInt(1) : 0;
      }

      return var9;
   }

   private int getTotalRowCount(Connection conn, String tableName) throws SQLException {
      StringBuilder sb = new StringBuilder();
      sb.append("SELECT COUNT(*) FROM ");
      sb.append(tableName);

      int var8;
      try (
         Statement s = conn.createStatement();
         ResultSet rs = s.executeQuery(sb.toString());
      ) {
         var8 = rs.next() ? rs.getInt(1) : 0;
      }

      return var8;
   }
}
