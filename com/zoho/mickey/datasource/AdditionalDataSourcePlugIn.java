package com.zoho.mickey.datasource;

import com.adventnet.ds.DefaultDataSourcePlugIn;
import com.adventnet.persistence.PersistenceUtil;
import java.util.Properties;

public class AdditionalDataSourcePlugIn extends DefaultDataSourcePlugIn {
   @Override
   public void initialize(Properties props) throws Exception {
      String dsName = props.getProperty("DSName");
      if (props.getProperty(dsName + ".url") == null) {
         throw new Exception("Additional DataSource configurations are not properly defined for the datasource " + dsName);
      } else {
         Properties dbProps = new Properties();
         dbProps.putAll(props);
         dbProps.setProperty(
            "username", props.getProperty(dsName + ".username") != null ? props.getProperty(dsName + ".username") : props.getProperty("username")
         );
         dbProps.setProperty(
            "password", props.getProperty(dsName + ".password") != null ? props.getProperty(dsName + ".password") : props.getProperty("password")
         );
         dbProps.setProperty("url", props.getProperty(dsName + ".url") != null ? props.getProperty(dsName + ".url") : props.getProperty("url"));
         dbProps.setProperty("minsize", props.getProperty(dsName + ".minsize") != null ? props.getProperty(dsName + ".minsize") : props.getProperty("minsize"));
         dbProps.setProperty("maxsize", props.getProperty(dsName + ".maxsize") != null ? props.getProperty(dsName + ".maxsize") : props.getProperty("maxsize"));
         dbProps.setProperty(
            "transaction_isolation",
            props.getProperty(dsName + ".transaction_isolation") != null
               ? props.getProperty(dsName + ".transaction_isolation")
               : props.getProperty("transaction_isolation")
         );
         if (props.getProperty(dsName + ".exceptionsorterclassname") != null || props.getProperty("exceptionsorterclassname") != null) {
            dbProps.setProperty(
               "exceptionsorterclassname",
               props.getProperty(dsName + ".exceptionsorterclassname") != null
                  ? props.getProperty(dsName + ".exceptionsorterclassname")
                  : props.getProperty("exceptionsorterclassname")
            );
         }

         dbProps.setProperty("password", PersistenceUtil.getDBPasswordProvider().getPassword(dbProps));
         super.initialize(dbProps);
      }
   }

   @Override
   public String getDataSourcePlugInImplClass() throws Exception {
      return "com.zoho.mickey.datasource.AdditionalDataSourcePlugIn";
   }
}
