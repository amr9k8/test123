package com.adventnet.db.adapter;

import java.sql.SQLException;

public class SerialDTResultSetAdapter implements DTResultSetAdapter {
   @Override
   public Object getValue(ResultSetAdapter rs, int columnIndex, String dataType) throws SQLException {
      return rs.getString(columnIndex) == null ? null : Long.valueOf(rs.getString(columnIndex));
   }

   @Override
   public Object getValue(ResultSetAdapter rs, String columnAlias, String dataType) throws SQLException {
      return rs.getString(columnAlias) == null ? null : Long.valueOf(rs.getString(columnAlias));
   }
}
