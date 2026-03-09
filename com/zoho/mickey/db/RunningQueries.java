package com.zoho.mickey.db;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.zoho.mickey.db.mssql.MssqlRunningQueries;
import com.zoho.mickey.db.mysql.MysqlRunningQueries;
import com.zoho.mickey.db.postgres.PostgresRunningQueries;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class RunningQueries {
   private static final Logger LOGGER = Logger.getLogger(RunningQueries.class.getName());

   public static synchronized void dumpInformation() {
      String className = getClassName();
      if (className != null && !className.isEmpty()) {
         try {
            RunningQueries runningQueries = (RunningQueries)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
            runningQueries.dumpQueryInformation();
         } catch (IllegalAccessException | ClassNotFoundException | SQLException | InstantiationException var2) {
            LOGGER.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
         }
      } else {
         LOGGER.severe("Unknown DB Specified");
      }
   }

   private static String getClassName() {
      DBAdapter dbAdapter = RelationalAPI.getInstance().getDBAdapter();
      String className = dbAdapter.getDBProps().getProperty("RunningQueries");
      if (className == null) {
         String var2 = dbAdapter.getDBType();
         switch (var2) {
            case "mssql":
               className = MssqlRunningQueries.class.getName();
               break;
            case "postgres":
               className = PostgresRunningQueries.class.getName();
               break;
            case "mysql":
               className = MysqlRunningQueries.class.getName();
         }
      }

      return className;
   }

   protected void dumpInformation(JSONObject jsonObject) {
      LOGGER.fine(jsonObject::toString);
      String lineSeparator = System.lineSeparator();
      StringBuilder sb = new StringBuilder();

      for (Object key : jsonObject.keySet()) {
         JSONObject table = jsonObject.getJSONObject((String)key);
         if (table.length() > 0) {
            String tableHeader = key.toString().replaceAll("_", " ");
            sb.append(lineSeparator);
            sb.append(new TableLogger(tableHeader, table).getTableContent());
            sb.append(lineSeparator);
         }
      }

      sb.append(lineSeparator).append(lineSeparator);
      LOGGER.info(sb.toString());
   }

   protected JSONObject getAsJson(String query, Connection conn) throws SQLException {
      JSONObject var41;
      try (
         Statement stmt = conn.createStatement();
         ResultSet rs = stmt.executeQuery(query);
      ) {
         ResultSetMetaData metadata = rs.getMetaData();
         int count = metadata.getColumnCount();
         JSONObject jsonObject = new JSONObject();
         JSONArray jsonArray = new JSONArray();

         for (int i = 1; i <= count; i++) {
            jsonArray.put(metadata.getColumnName(i));
         }

         jsonObject.put("columns", jsonArray);
         jsonArray = new JSONArray();

         while (rs.next()) {
            JSONArray row = new JSONArray();

            for (int i = 1; i <= count; i++) {
               String string = rs.getString(i);
               row.put(StringUtils.trimToNull(string));
            }

            jsonArray.put(row);
         }

         jsonObject.put("data", jsonArray);
         var41 = jsonObject;
      }

      return var41;
   }

   protected Connection getConnection() throws SQLException {
      Properties dbProps = RelationalAPI.getInstance().getDBAdapter().getDBProps();
      return DriverManager.getConnection(dbProps.getProperty("url"), dbProps.getProperty("username"), dbProps.getProperty("password"));
   }

   public abstract void dumpQueryInformation() throws SQLException;
}
