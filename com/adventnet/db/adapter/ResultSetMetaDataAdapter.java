package com.adventnet.db.adapter;

import java.sql.ResultSetMetaData;
import java.sql.SQLException;

public class ResultSetMetaDataAdapter implements ResultSetMetaData {
   protected final ResultSetMetaData rsmd;
   protected final TypeTransformer transformer;

   public ResultSetMetaDataAdapter(ResultSetMetaData rsmd, TypeTransformer transformer) {
      this.rsmd = rsmd;
      this.transformer = transformer == null ? TypeTransformer.DEFAULT : transformer;
   }

   @Override
   public int getColumnCount() throws SQLException {
      return this.rsmd.getColumnCount();
   }

   @Override
   public boolean isAutoIncrement(int column) throws SQLException {
      return this.rsmd.isAutoIncrement(column);
   }

   @Override
   public boolean isCaseSensitive(int column) throws SQLException {
      return this.rsmd.isCaseSensitive(column);
   }

   @Override
   public boolean isSearchable(int column) throws SQLException {
      return this.rsmd.isSearchable(column);
   }

   @Override
   public boolean isCurrency(int column) throws SQLException {
      return this.rsmd.isCurrency(column);
   }

   @Override
   public int isNullable(int column) throws SQLException {
      return this.rsmd.isNullable(column);
   }

   @Override
   public boolean isSigned(int column) throws SQLException {
      return this.rsmd.isSigned(column);
   }

   @Override
   public int getColumnDisplaySize(int column) throws SQLException {
      return this.rsmd.getColumnDisplaySize(column);
   }

   @Override
   public String getColumnLabel(int column) throws SQLException {
      return this.rsmd.getColumnLabel(column);
   }

   @Override
   public String getColumnName(int column) throws SQLException {
      return this.rsmd.getColumnName(column);
   }

   @Override
   public String getSchemaName(int column) throws SQLException {
      return this.rsmd.getSchemaName(column);
   }

   @Override
   public int getPrecision(int column) throws SQLException {
      return this.rsmd.getPrecision(column);
   }

   @Override
   public int getScale(int column) throws SQLException {
      return this.rsmd.getScale(column);
   }

   @Override
   public String getTableName(int column) throws SQLException {
      return this.rsmd.getTableName(column);
   }

   @Override
   public String getCatalogName(int column) throws SQLException {
      return this.rsmd.getCatalogName(column);
   }

   @Override
   public int getColumnType(int column) throws SQLException {
      int type = this.rsmd.getColumnType(column);
      return this.transformer.getColumnType(type, type, column, this);
   }

   @Override
   public String getColumnTypeName(int column) throws SQLException {
      return this.rsmd.getColumnTypeName(column);
   }

   @Override
   public boolean isReadOnly(int column) throws SQLException {
      return this.rsmd.isReadOnly(column);
   }

   @Override
   public boolean isWritable(int column) throws SQLException {
      return this.rsmd.isWritable(column);
   }

   @Override
   public boolean isDefinitelyWritable(int column) throws SQLException {
      return this.rsmd.isDefinitelyWritable(column);
   }

   @Override
   public String getColumnClassName(int column) throws SQLException {
      return this.rsmd.getColumnClassName(column);
   }

   @Override
   public <T> T unwrap(Class<T> iface) throws SQLException {
      return this.rsmd.unwrap(iface);
   }

   @Override
   public boolean isWrapperFor(Class<?> iface) throws SQLException {
      return this.rsmd.isWrapperFor(iface);
   }
}
