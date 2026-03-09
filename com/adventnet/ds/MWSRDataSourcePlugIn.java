package com.adventnet.ds;

import com.adventnet.cp.WrappedDataSource;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.conf.Configuration;
import com.zoho.cp.Metrics;
import com.zoho.cp.TraceInfo;
import com.zoho.cp.WrappedTxMgr;
import com.zoho.cp.ConnectionPool.ConnectionPoolStats;
import java.util.Properties;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import javax.transaction.TransactionManager;

public class MWSRDataSourcePlugIn extends DefaultDataSourcePlugIn {
   private Properties dbProps = new Properties();
   private DataSource wdatasource;
   private TransactionManager wtransactionmanager;
   private static final Logger LOGGER = Logger.getLogger(MWSRDataSourcePlugIn.class.getName());

   @Override
   public void initialize(Properties props) throws Exception {
      if (Configuration.getBoolean("development.mode")) {
         if (!DBMigrationUtil.isDBMigrationRunning()) {
            this.wdatasource = new WrappedDataSource();
            this.wtransactionmanager = new WrappedTxMgr();
            this.dbProps.putAll(props);
            this.dbProps.setProperty(props.getProperty("DSAdapter") + ".url", props.getProperty("url"));
            this.dbProps.setProperty(props.getProperty("DSAdapter") + ".username", props.getProperty("username"));
            this.dbProps.setProperty(props.getProperty("DSAdapter") + ".password", props.getProperty("password"));
            this.dbProps.setProperty(props.getProperty("DSAdapter") + ".drivername", props.getProperty("drivername"));
            this.dbProps.setProperty(props.getProperty("DSAdapter") + ".exceptionsorterclassname", props.getProperty("exceptionsorterclassname"));
            this.dbProps.setProperty(props.getProperty("DSAdapter") + ".aborthandlerclassname", props.getProperty("aborthandlerclassname"));

            for (String db : PersistenceInitializer.getDatabases()) {
               Properties specificDBProps = new Properties();
               specificDBProps.putAll(this.dbProps);
               specificDBProps.putAll(this.loadProperties(db));
               super.initialize(specificDBProps);
               ((WrappedDataSource)this.wdatasource).addDataSource(super.getDataSource());
               ((WrappedTxMgr)this.wtransactionmanager).addTransactionManager(super.getTxManager());
            }

            this.loadProperties(this.dbProps.getProperty("DSAdapter"));
            super.initialize(this.dbProps);
         } else {
            super.initialize(props);
         }
      } else {
         LOGGER.log(Level.SEVERE, "Development mode should be set while using MWSR");
         ConsoleOut.println("Development mode should be set while using MWSR");
         System.exit(1);
      }
   }

   @Override
   public String getDataSourcePlugInImplClass() throws Exception {
      return "com.adventnet.ds.MWSRDataSourcePlugIn ";
   }

   @Override
   public DataSource getDataSource() throws Exception {
      if (Configuration.getBoolean("development.mode")) {
         return !DBMigrationUtil.isDBMigrationRunning() ? this.wdatasource : super.getDataSource();
      } else {
         LOGGER.log(Level.SEVERE, "Development mode should be set while using MWSR");
         ConsoleOut.println("Development mode should be set while using MWSR");
         System.exit(1);
         return this.wdatasource;
      }
   }

   @Override
   public TransactionManager getTxManager() throws Exception {
      if (Configuration.getBoolean("development.mode")) {
         return !DBMigrationUtil.isDBMigrationRunning() ? this.wtransactionmanager : super.getTxManager();
      } else {
         LOGGER.log(Level.SEVERE, "Development mode should be set while using MWSR");
         ConsoleOut.println("Development mode should be set while using MWSR");
         System.exit(1);
         return this.wtransactionmanager;
      }
   }

   private Properties loadProperties(String dbName) {
      Properties dbProps = new Properties();
      dbProps.setProperty("url", this.dbProps.getProperty(dbName + ".url"));
      dbProps.setProperty("username", this.dbProps.getProperty(dbName + ".username"));
      dbProps.setProperty("password", this.dbProps.getProperty(dbName + ".password", ""));
      dbProps.setProperty("drivername", this.dbProps.getProperty(dbName + ".drivername"));
      dbProps.setProperty("exceptionsorterclassname", this.dbProps.getProperty(dbName + ".exceptionsorterclassname"));
      return dbProps;
   }

   @Override
   public TreeSet<TraceInfo> getTraceInfos() {
      LOGGER.log(Level.SEVERE, "getTraceInfos is not implemented for MWSR.");
      return null;
   }

   @Override
   public Metrics<ConnectionPoolStats> getStats() {
      LOGGER.log(Level.SEVERE, "getStats is not implemented for MWSR.");
      return null;
   }
}
