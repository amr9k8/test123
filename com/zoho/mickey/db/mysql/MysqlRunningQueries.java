package com.zoho.mickey.db.mysql;

import com.zoho.mickey.db.RunningQueries;
import java.sql.Connection;
import java.sql.SQLException;
import org.json.JSONObject;

public class MysqlRunningQueries extends RunningQueries {
   @Override
   public void dumpQueryInformation() throws SQLException {
      String query = "show full processlist";

      try (Connection conn = this.getConnection()) {
         JSONObject jsonObject = new JSONObject();
         jsonObject.put("Running_Queries", this.getAsJson(query, conn));
         this.dumpInformation(jsonObject);
      }
   }
}
