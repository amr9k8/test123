package com.adventnet.ds;

import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class NamedDataSource implements Comparable, DataSource {
   private String dsName;
   private DataSource datasource;

   public NamedDataSource(String dsName, DataSource datasource) {
      this.dsName = dsName;
      this.datasource = datasource;
   }

   public String getDsName() {
      return this.dsName;
   }

   @Override
   public int compareTo(Object o) {
      if (o == null) {
         return -1;
      } else if (o instanceof NamedDataSource) {
         return this.dsName.compareTo(((NamedDataSource)o).getDsName());
      } else {
         return o instanceof String ? this.dsName.compareTo((String)o) : -1;
      }
   }

   public boolean equals(NamedDataSource dsCompare) {
      return this.dsName.equals(dsCompare.getDsName());
   }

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
      return this.datasource.getConnection();
   }

   @Override
   public Connection getConnection(String arg0, String arg1) throws SQLException {
      return null;
   }
}
