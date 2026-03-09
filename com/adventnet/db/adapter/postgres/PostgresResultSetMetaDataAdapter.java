package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.ResultSetMetaDataAdapter;
import com.adventnet.db.adapter.TypeTransformer;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;

public class PostgresResultSetMetaDataAdapter extends ResultSetMetaDataAdapter {
   public PostgresResultSetMetaDataAdapter(ResultSetMetaData rsmd, TypeTransformer transformer) {
      super(rsmd, transformer);
   }

   @Override
   public int getColumnType(int column) throws SQLException {
      int orginalIndex = this.rsmd.getColumnType(column);
      int type = orginalIndex;
      if (orginalIndex == 1111) {
         String typeName = this.rsmd.getColumnTypeName(column);
         if ("citext".equalsIgnoreCase(typeName)) {
            type = 12;
         }
      }

      return this.transformer.getColumnType(orginalIndex, type, column, this);
   }
}
