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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class SerialDTAdapter implements DTAdapter {
   @Override
   public void validateVersion(Connection conn) {
   }

   @Override
   public int getJavaSQLType() {
      return -5;
   }

   @Override
   public void validateAlterOperation(Connection conn, AlterOperation ao) throws QueryConstructionException, SQLException {
      ColumnDefinition modColDef = (ColumnDefinition)ao.getAlterObject();
      String columnName = modColDef.getColumnName();
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(ao.getTableName());
      } catch (MetaDataException var12) {
         throw new QueryConstructionException("Exception occurred while fetching the tableDefinition for the tableName :: [" + ao.getTableName() + "]", var12);
      }

      ColumnDefinition oldColDef = td.getColumnDefinitionByName(columnName);
      String oldDataType = oldColDef.getDataType();
      int nullCount = this.getNullCount(conn, ao.getTableName(), columnName);
      int totalCount = this.getTotalRowCount(conn, ao.getTableName());
      int notNullCount = totalCount - nullCount;
      if (notNullCount > 0) {
         Map<String, Set<String>> convertibleTypes = this.getConvertibleTypes();
         if (!modColDef.getDataType().equals(oldDataType) && !convertibleTypes.get(oldDataType).contains(modColDef.getDataType())) {
            throw new QueryConstructionException(
               "Datatype ["
                  + oldDataType
                  + "] of the column ["
                  + td.getTableName()
                  + "."
                  + columnName
                  + "] can be changed to ["
                  + modColDef.getDataType()
                  + "] only when the column is empty or when the new datatype is convertible. See the convertableDataTypes :: "
                  + convertibleTypes
            );
         }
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

   @Override
   public Map<String, Set<String>> getConvertibleTypes() {
      Map<String, Set<String>> convertibleTypes = new HashMap<>();
      Set<String> types = new HashSet<>();
      types.add("BIGINT");
      convertibleTypes.put("SERIAL", types);
      types = new HashSet<>();
      types.add("SERIAL");
      convertibleTypes.put("BIGINT", types);
      return convertibleTypes;
   }

   @Override
   public byte[] getBytes(Object value) {
      return null != value ? value.toString().getBytes() : "\\N".getBytes();
   }
}
