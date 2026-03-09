package com.adventnet.sym.adsm.common.server.mysql;

import com.adventnet.db.adapter.DBAdapter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import javax.sql.DataSource;

public class DBManagerObject {
   private DataSource dataSource;
   private DBManagerObject relapi;
   private DBAdapter dbAdapter = null;

   public DBManagerObject(DBAdapter dbadapter, DataSource dataSource) {
      this.dbAdapter = dbadapter;
      this.dataSource = dataSource;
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
      return this.dataSource.getConnection();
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
