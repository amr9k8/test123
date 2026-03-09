package com.adventnet.cp;

import com.adventnet.persistence.PersistenceInitializer;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class WrappedDataSource implements DataSource {
   private int i;
   private DataSource[] datasources = new DataSource[3];

   public WrappedDataSource() {
      this.i = 0;

      for (int i = 0; i < 3; i++) {
         this.datasources[i] = null;
      }
   }

   public void addDataSource(DataSource ds) {
      this.datasources[this.i++] = ds;
   }

   public DataSource getDataSource(int i) {
      return this.datasources[i];
   }

   private DataSource getReadDataSource() {
      Integer readDBIndex = ClientFilter.getThreadLocalDB();
      return readDBIndex != null && MultiDSUtil.isMultiDataSourceEnabled() ? this.datasources[readDBIndex] : this.datasources[0];
   }

   private DataSource getDefaultDataSource() {
      return this.datasources[0];
   }

   @Override
   public Connection getConnection() throws SQLException {
      Connection conn = new WrappedConnection();

      try {
         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            ((WrappedConnection)conn).addConnection(this.datasources[i].getConnection());
         }

         return conn;
      } catch (SQLException var3) {
         throw new SQLException(var3.toString() + " Connection couldn't be established", var3);
      }
   }

   @Override
   public PrintWriter getLogWriter() throws SQLException {
      return null;
   }

   @Override
   public void setLogWriter(PrintWriter out) throws SQLException {
   }

   @Override
   public Logger getParentLogger() throws SQLFeatureNotSupportedException {
      return null;
   }

   @Override
   public <T> T unwrap(Class<T> iface) throws SQLException {
      return null;
   }

   @Override
   public boolean isWrapperFor(Class<?> iface) throws SQLException {
      return false;
   }

   @Override
   public void setLoginTimeout(int seconds) throws SQLException {
   }

   @Override
   public int getLoginTimeout() throws SQLException {
      return 0;
   }

   @Override
   public Connection getConnection(String username, String password) throws SQLException {
      Connection conn = new WrappedConnection();

      try {
         for (int i = 0; i < PersistenceInitializer.getMWSRConfigCount(); i++) {
            ((WrappedConnection)conn).addConnection(this.datasources[i].getConnection(username, password));
         }

         return conn;
      } catch (SQLException var5) {
         throw new SQLException(var5.toString() + " Connection couldn't be established", var5);
      }
   }
}
