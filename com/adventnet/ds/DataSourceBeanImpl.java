package com.adventnet.ds;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.QueryConstructionException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collection;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DataSourceBeanImpl implements DataSourceBean {
   private static final Logger LOGGER = Logger.getLogger(DataSourceBeanImpl.class.getName());

   @Override
   public <T extends ResultSetHandler> T executeQuery(Class<T> rsHandlerClass, String sql, Object... values) throws SQLException {
      return RelationalAPI.getInstance().executeQuery(rsHandlerClass, sql, values);
   }

   @Override
   public int executeUpdate(String sql, Object... values) throws SQLException {
      return RelationalAPI.getInstance().executeUpdate(sql, values);
   }

   @Override
   public int[] executeBatch(String sql, Collection<Object[]> paramsList) throws SQLException {
      Connection conn = null;
      PreparedStatement pStmt = null;
      RelationalAPI relAPI = RelationalAPI.getInstance();

      int[] var12;
      try {
         conn = relAPI.getConnection();
         pStmt = conn.prepareStatement(sql);

         for (Object[] params : paramsList) {
            for (int j = 0; j < params.length; j++) {
               pStmt.setObject(j + 1, params[j]);
            }

            pStmt.addBatch();
         }

         var12 = relAPI.executeBatch(pStmt);
      } finally {
         this.Close(pStmt);
         this.Close(conn);
      }

      return var12;
   }

   private void Close(Connection conn) {
      try {
         if (conn != null) {
            conn.close();
         }
      } catch (SQLException var3) {
         LOGGER.log(Level.SEVERE, "Exception while closing", (Throwable)var3);
      }
   }

   private void Close(Statement stmt) {
      try {
         if (stmt != null) {
            stmt.close();
         }
      } catch (SQLException var3) {
         LOGGER.log(Level.SEVERE, "Exception while closing", (Throwable)var3);
      }
   }

   @Override
   public int executeDeleteSQL(String deleteSql, Object... values) throws SQLException, QueryConstructionException {
      String sql = RelationalAPI.getInstance().getDBAdapter().getSQLGenerator().processDeleteSQLString(deleteSql);
      return this.executeUpdate(sql, values);
   }
}
