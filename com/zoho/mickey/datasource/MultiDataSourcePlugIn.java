package com.zoho.mickey.datasource;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.DefaultDataSourcePlugIn;
import com.adventnet.persistence.PersistenceInitializer;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class MultiDataSourcePlugIn extends DefaultDataSourcePlugIn {
   private static final Logger LOGGER = Logger.getLogger(MultiDataSourcePlugIn.class.getName());
   private DataSource dataSource = null;
   private MultiDataSource multiDS = null;

   @Override
   public String getDataSourcePlugInImplClass() throws Exception {
      return "com.zoho.mickey.datasource.MultiDataSourcePlugIn";
   }

   @Override
   public void initialize(Properties props) throws Exception {
      try {
         super.initialize(props);
         this.dataSource = super.getDataSource();
         if (props.getProperty("DSName") != null && props.getProperty("DSName").equals("RelationalAPI")) {
            String adapterType = PersistenceInitializer.getConfigurationValue("DSAdapter");
            if (adapterType.equals("mds")) {
               adapterType = props.getProperty("DefaultDSAdapter");
            }

            Properties dbAdapterProps = PersistenceInitializer.getConfigurationProps(adapterType);
            dbAdapterProps.setProperty("DSName", "default");
            DBAdapter dbadapter = (DBAdapter)DataSourceManager.getDSAdapter("default");
            if (dbadapter == null) {
               dbadapter = PersistenceInitializer.createDBAdapter(dbAdapterProps);
            }

            DataSourceManager.addDataSource("default", this.dataSource, dbadapter, this);
            dbAdapterProps.putAll(props);
            dbadapter.initialize(dbAdapterProps);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, "Exception occured while instantiating the default datasource and dbadapter.");
         throw new RuntimeException(var5);
      }

      this.multiDS = new MultiDataSource();
   }

   @Override
   public DataSource getDataSource() throws Exception {
      return this.multiDS;
   }
}
