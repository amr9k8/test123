package com.adventnet.sym.adsm.common.server.mysql;

import com.adventnet.db.adapter.DBAdapter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import javax.sql.DataSource;

public class DBManagerAPI {
   private static DataSource dataSource;
   private static DBManagerAPI relapi;
   private DBAdapter dbAdapter = null;

   public DBManagerAPI(DBAdapter dbadapter, DataSource dataSource) {
      this.dbAdapter = dbadapter;
      DBManagerAPI.dataSource = dataSource;
      relapi = this;
   }

   public List getTables(String schemaName) throws SQLException {
      Connection conn = null;
      List tableList = null;

      try {
         conn = this.getConnection();
         tableList = this.dbAdapter.getTables(conn, schemaName != null ? schemaName : this.dbAdapter.getDBName(conn));
      } finally {
         this.closeConnection(conn);
      }

      return tableList;
   }

   public List getTables() throws SQLException {
      return this.getTables(null);
   }

   public Connection getConnection() throws SQLException {
      return dataSource.getConnection();
   }

   private void closeConnection(Connection conn) {
      try {
         if (conn != null) {
            conn.close();
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }
}
