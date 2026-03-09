package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.DTResultSetAdapter;
import com.adventnet.db.adapter.ResultSetAdapter;
import java.sql.SQLException;

public class MysqlUuidDTResultSetAdapter implements DTResultSetAdapter {
   @Override
   public Object getValue(ResultSetAdapter rs, int columnIndex, String dataType) throws SQLException {
      String s = rs.getString(columnIndex);
      return s == null ? null : s;
   }

   @Override
   public Object getValue(ResultSetAdapter rs, String columnAlias, String dataType) throws SQLException {
      String s = rs.getString(columnAlias);
      return s == null ? null : s;
   }
}
