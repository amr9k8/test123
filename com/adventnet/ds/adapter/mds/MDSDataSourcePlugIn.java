package com.adventnet.ds.adapter.mds;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.DefaultDataSourcePlugIn;
import com.adventnet.persistence.PersistenceInitializer;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import javax.transaction.TransactionManager;

public class MDSDataSourcePlugIn extends DefaultDataSourcePlugIn {
   private static final Logger LOGGER = Logger.getLogger(MDSDataSourcePlugIn.class.getName());
   DataSource dataSource = null;
   TransactionManager transactionManager = null;
   DataSource mdsDataSource = null;

   @Override
   public String getDataSourcePlugInImplClass() throws Exception {
      return "com.adventnet.ds.DefaultDataSourcePlugIn";
   }

   @Override
   public void initialize(Properties props) throws Exception {
      try {
         super.initialize(props);
         this.dataSource = super.getDataSource();
         String adapterType = props.getProperty("DefaultDSAdapter");
         if (adapterType == null || adapterType.equals("")) {
            adapterType = PersistenceInitializer.getConfigurationValue("DSAdapter");
         }

         Properties dbAdapterProps = PersistenceInitializer.getConfigurationProps(adapterType);
         dbAdapterProps.setProperty("DSName", "default");
         DBAdapter dbadapter = (DBAdapter)DataSourceManager.getDSAdapter("default");
         if (dbadapter == null) {
            dbadapter = PersistenceInitializer.createDBAdapter(dbAdapterProps);
         }

         this.transactionManager = super.getTxManager();
         DataSourceManager.addDataSource("default", this.dataSource, dbadapter, this);
         dbAdapterProps.putAll(props);
         dbadapter.initialize(dbAdapterProps);
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, "Exception occured while instantiating the default datasource and dbadapter.");
         throw new RuntimeException(var5);
      }

      this.mdsDataSource = new MDSDataSource();
   }

   @Override
   public DataSource getDataSource() throws Exception {
      return this.mdsDataSource;
   }

   @Override
   public TransactionManager getTxManager() throws Exception {
      return this.transactionManager;
   }
}
