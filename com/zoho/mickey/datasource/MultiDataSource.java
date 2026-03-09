package com.zoho.mickey.datasource;

import com.adventnet.ds.DataSourceManager;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class MultiDataSource implements DataSource {
   @Override
   public PrintWriter getLogWriter() throws SQLException {
      return null;
   }

   @Override
   public int getLoginTimeout() throws SQLException {
      return 0;
   }

   @Override
   public Logger getParentLogger() throws SQLFeatureNotSupportedException {
      return null;
   }

   @Override
   public void setLogWriter(PrintWriter arg0) throws SQLException {
   }

   @Override
   public void setLoginTimeout(int arg0) throws SQLException {
   }

   @Override
   public boolean isWrapperFor(Class<?> arg0) throws SQLException {
      return false;
   }

   @Override
   public <T> T unwrap(Class<T> arg0) throws SQLException {
      return null;
   }

   @Override
   public Connection getConnection() throws SQLException {
      DataSource ds = null;
      if (DSThreadLocal.getDSName() != null) {
         ds = DataSourceManager.getDataSource(DSThreadLocal.getDSName());
         if (ds == null) {
            throw new SQLException("Given DataSource name: " + DSThreadLocal.getDSName() + " is not configured");
         }
      } else {
         ds = DataSourceManager.getDataSource("default");
      }

      return ds.getConnection();
   }

   @Override
   public Connection getConnection(String arg0, String arg1) throws SQLException {
      throw new UnsupportedOperationException("Connection cannot be made using the given username and password in additional datasources.");
   }
}
