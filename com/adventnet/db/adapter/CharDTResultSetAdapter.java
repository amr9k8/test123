package com.adventnet.db.adapter;

import java.sql.SQLException;

public class CharDTResultSetAdapter implements DTResultSetAdapter {
   @Override
   public Object getValue(ResultSetAdapter rs, int columnIndex, String dataType) throws SQLException {
      return rs.getString(columnIndex, 12);
   }

   @Override
   public Object getValue(ResultSetAdapter rs, String columnAlias, String dataType) throws SQLException {
      return rs.getString(columnAlias, 12);
   }
}
