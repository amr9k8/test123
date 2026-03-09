package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.DTResultSetAdapter;
import com.adventnet.db.adapter.ResultSetAdapter;
import java.sql.SQLException;

public class PostgresUuidDTResultSetAdapter implements DTResultSetAdapter {
   @Override
   public Object getValue(ResultSetAdapter rs, int columnIndex, String dataType) throws SQLException {
      return rs.getString(columnIndex) == null ? null : rs.getString(columnIndex);
   }

   @Override
   public Object getValue(ResultSetAdapter rs, String columnAlias, String dataType) throws SQLException {
      return rs.getString(columnAlias) == null ? null : rs.getString(columnAlias);
   }
}
