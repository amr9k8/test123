package com.adventnet.ds;

import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.xml.ConfigurationPopulationException;
import com.zoho.cp.ConnectionCreator;
import com.zoho.cp.ConnectionPool;
import com.zoho.cp.IdleConnectionRemover;
import com.zoho.cp.Metrics;
import com.zoho.cp.MultiTxMgrTxDataSource;
import com.zoho.cp.TraceInfo;
import com.zoho.cp.TxDataSource;
import com.zoho.cp.TxMgr;
import com.zoho.cp.ConnectionPool.ConnectionPoolStats;
import com.zoho.mickey.cp.DefaultTraceInfoMetaData;
import java.util.Properties;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import javax.transaction.TransactionManager;

public class DefaultDataSourcePlugIn implements DataSourcePlugIn {
   private static final Logger LOGGER = Logger.getLogger(DefaultDataSourcePlugIn.class.getName());
   private DataSource dataSource = null;
   private Properties initProperties;
   private TransactionManager transactionManager = null;
   private ConnectionPool connPool;
   private Metrics<ConnectionPoolStats> stats;

   @Override
   public String getDataSourcePlugInImplClass() throws Exception {
      return "com.adventnet.ds.DefaultDataSourcePlugIn";
   }

   @Override
   public void initialize(Properties props) throws Exception {
      if (props == null) {
         throw new NullPointerException("Properties are required to initialize DefaultDataSourcePlugIn");
      } else {
         this.initProperties = props;
         String url = props.getProperty("url");
         if (url.contains("$port")) {
            url = PersistenceInitializer.getTemplatesReplacedUrl(props);
            props.replace("url", url);
         }

         if (props.getProperty("url") == null && props.getProperty("username") == null && props.getProperty("url").indexOf("user") == -1) {
            throw new ConfigurationPopulationException("DB Params are not populated");
         } else {
            ConnectionCreator creator = new ConnectionCreator();
            creator.initialize(props);
            if (this.connPool != null) {
               this.connPool.setActive(false);
            }

            this.connPool = this.createConnectionPool(props, creator);
            this.dataSource = this.createDataSource();
            IdleConnectionRemover.register(this.dataSource, this.connPool);
            String configValue = PersistenceInitializer.getConfigurationValue("TransactionTimeOut");
            int transTimeOut = Integer.parseInt(configValue != null && !configValue.equals("") ? configValue : "300");
            this.setTxManager();
            ((TxMgr)this.transactionManager).setDefaultTxnTimeout(transTimeOut);
         }
      }
   }

   protected DataSource createDataSource() {
      return (DataSource)(PersistenceInitializer.getConfigurationValue("EnableMWSR") != null
            && PersistenceInitializer.getConfigurationValue("EnableMWSR").equals("true")
         ? new MultiTxMgrTxDataSource(this.connPool)
         : new TxDataSource(this.connPool));
   }

   private ConnectionPool createConnectionPool(Properties props, ConnectionCreator creator) throws Exception {
      Integer maxSize = new Integer(props.getProperty("maxsize"));
      if (maxSize == null || maxSize < 1) {
         maxSize = new Integer(5);
      }

      int blockingTimeout = Integer.parseInt(props.getProperty("blockingtimeout", "30").trim());
      Integer idleTimeout = Integer.parseInt(props.getProperty("idletimeout", "1800").trim());
      return new ConnectionPool(
         maxSize,
         creator,
         blockingTimeout,
         idleTimeout,
         Boolean.parseBoolean(props.getProperty("trace.connections", "false")),
         props.getProperty("traceinfometadata", DefaultTraceInfoMetaData.class.getName())
      );
   }

   @Override
   public DataSource getDataSource() throws Exception {
      LOGGER.log(Level.INFO, "DataSource" + this.dataSource);
      return this.dataSource;
   }

   public void setTxManager() throws Exception {
      if (this.dataSource instanceof TxDataSource) {
         this.transactionManager = ((TxDataSource)this.dataSource).getTxManager();
      } else {
         throw new IllegalArgumentException("Unknown TransactionManager implementation found :(");
      }
   }

   @Override
   public TransactionManager getTxManager() throws Exception {
      return this.transactionManager;
   }

   @Override
   public void flush() throws Exception {
      this.connPool.flush();
   }

   @Override
   public void setMaxSize(int maxConnections) throws Exception {
      this.connPool.setMaxConnections(maxConnections);
   }

   @Override
   public int getMaxSize() throws Exception {
      this.stats = this.connPool.getStats();
      return this.stats.get(ConnectionPoolStats.max_connections);
   }

   @Override
   public void setMinSize(int arg0) throws Exception {
      throw new Exception("setMinSize not supported");
   }

   @Override
   public int getMinSize() throws Exception {
      return 0;
   }

   @Override
   public long getAvailableConnectionCount() throws Exception {
      return this.stats.get(ConnectionPoolStats.free_connections);
   }

   @Override
   public int getInUseConnectionCount() throws Exception {
      this.stats = this.connPool.getStats();
      return this.stats.get(ConnectionPoolStats.used_connections);
   }

   @Override
   public Properties getInitProperties() throws Exception {
      return this.initProperties;
   }

   @Override
   public void abortAllConnections() {
      this.connPool.abortAllConnections();
   }

   @Override
   public void abortAllConnections(boolean forceAbort) {
      this.connPool.abortAllConnections(forceAbort);
   }

   @Override
   public TreeSet<TraceInfo> getTraceInfos() {
      return this.connPool.getSortedTraces();
   }

   @Override
   public Metrics<ConnectionPoolStats> getStats() {
      return this.connPool.getStats();
   }

   @Override
   public void destroy(boolean forceDestroy) throws Exception {
      if (forceDestroy) {
         this.connPool.abortAllConnections(true);
      } else {
         this.connPool.flush();
      }

      this.connPool.setActive(false);
   }
}
