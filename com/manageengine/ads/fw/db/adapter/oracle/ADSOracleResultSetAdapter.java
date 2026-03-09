package com.manageengine.ads.fw.db.adapter.oracle;

import com.adventnet.db.adapter.ResultSetAdapter;
import java.sql.ResultSet;
import java.sql.SQLException;

public class ADSOracleResultSetAdapter extends ResultSetAdapter {
   public ADSOracleResultSetAdapter(ResultSet rs) throws SQLException {
      super(rs);
   }

   public boolean relative(int rows) throws SQLException {
      if (rows < 0) {
         throw new SQLException("Only forward movement of cursor is supported");
      } else {
         boolean result = true;

         for (int i = 0; i < rows; i++) {
            if (!this.getResultSet().next()) {
               result = false;
               break;
            }
         }

         return result;
      }
   }

   public String getString(int columnIndex, int type) throws SQLException {
      String value = this.rs.getString(columnIndex);
      return value != null && value.equals("${{empty}}") ? "" : value;
   }
}
