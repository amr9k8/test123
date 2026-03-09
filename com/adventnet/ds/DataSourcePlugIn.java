package com.adventnet.ds;

import com.zoho.cp.Metrics;
import com.zoho.cp.TraceInfo;
import com.zoho.cp.ConnectionPool.ConnectionPoolStats;
import java.util.Properties;
import java.util.TreeSet;
import javax.sql.DataSource;
import javax.transaction.TransactionManager;

public interface DataSourcePlugIn {
   void initialize(Properties var1) throws Exception;

   DataSource getDataSource() throws Exception;

   TransactionManager getTxManager() throws Exception;

   String getDataSourcePlugInImplClass() throws Exception;

   void flush() throws Exception;

   void setMaxSize(int var1) throws Exception;

   int getMaxSize() throws Exception;

   void setMinSize(int var1) throws Exception;

   int getMinSize() throws Exception;

   int getInUseConnectionCount() throws Exception;

   long getAvailableConnectionCount() throws Exception;

   Properties getInitProperties() throws Exception;

   void abortAllConnections();

   default void abortAllConnections(boolean forceAbort) {
      throw new UnsupportedOperationException("This method has to be implemented by the implemention class.");
   }

   default TreeSet<TraceInfo> getTraceInfos() {
      throw new UnsupportedOperationException("This method has to be implemented by the implemention class.");
   }

   default Metrics<ConnectionPoolStats> getStats() {
      throw new UnsupportedOperationException("This method has to be implemented by the implemention class.");
   }

   default void destroy(boolean forceDestroy) throws Exception {
      throw new UnsupportedOperationException("API has to be implemented in respective implementation class.");
   }
}
