package com.adventnet.ds.adapter.mds;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.DataSourceManager;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.HashMap;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class MDSDataSource implements DataSource {
   private static Logger logger = Logger.getLogger(MDSDataSource.class.getName());

   private DataSource lookUpDataSource(String dataSourceName) throws SQLException {
      if (dataSourceName != null) {
         return DataSourceManager.getDataSource(dataSourceName);
      } else {
         throw new IllegalArgumentException("dataSourceName cannot be null");
      }
   }

   @Override
   public Connection getConnection() throws SQLException {
      DataSource dataSource = null;
      Connection connection = null;
      DBAdapter dbAdapter = null;
      String dsName = null;
      String dbName = null;
      HashMap hashMap = DBThreadLocal.get();
      if (hashMap != null) {
         dsName = (String)hashMap.get("dsName");
         dbName = (String)hashMap.get("dbName");
         dbAdapter = RelationalAPI.getInstance().getDBAdapter();
         dataSource = this.lookUpDataSource(dsName);
         connection = dataSource.getConnection();
         dbAdapter.connectTo(connection, dbName != null ? dbName : dbAdapter.getDefaultDB(connection));
         return connection;
      } else {
         dataSource = this.lookUpDataSource("default");
         DataSourceManager.getInstance();
         dbAdapter = (DBAdapter)DataSourceManager.getDSAdapter("default");
         connection = dataSource.getConnection();
         dbAdapter.connectTo(connection, dbAdapter.getDefaultDB(connection));
         return connection;
      }
   }

   @Override
   public Connection getConnection(String username, String password) throws SQLException {
      return null;
   }

   @Override
   public PrintWriter getLogWriter() throws SQLException {
      return null;
   }

   @Override
   public int getLoginTimeout() throws SQLException {
      return -1;
   }

   @Override
   public void setLogWriter(PrintWriter out) throws SQLException {
   }

   @Override
   public void setLoginTimeout(int seconds) throws SQLException {
   }

   @Override
   public <T> T unwrap(Class<T> iface) throws SQLException {
      throw new UnsupportedOperationException("Not implemented yet");
   }

   @Override
   public boolean isWrapperFor(Class<?> iface) throws SQLException {
      throw new UnsupportedOperationException("Not implemented yet");
   }

   @Override
   public Logger getParentLogger() throws SQLFeatureNotSupportedException {
      return null;
   }
}
