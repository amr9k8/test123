package com.adventnet.db.adapter.mssql;

import com.adventnet.db.adapter.ResultSetMetaDataAdapter;
import com.adventnet.db.adapter.TypeTransformer;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;

public class MssqlResultSetMetaDataAdapter extends ResultSetMetaDataAdapter {
   public MssqlResultSetMetaDataAdapter(ResultSetMetaData rsmd, TypeTransformer transformer) {
      super(rsmd, transformer);
   }

   @Override
   public int getColumnType(int column) throws SQLException {
      int orginalType = this.rsmd.getColumnType(column);
      int type = orginalType;
      if (orginalType == 2005) {
         type = -1;
      }

      if (orginalType == -3) {
         type = -4;
      } else if (orginalType == -151) {
         type = 93;
      }

      return this.transformer.getColumnType(orginalType, type, column, this);
   }
}
