package com.adventnet.customview.table;

import com.adventnet.customview.service.ServiceConfiguration;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TableModelServiceConfiguration implements ServiceConfiguration {
   private static final String CLASS_NAME = TableModelServiceConfiguration.class.getName();
   private static Logger OUT = Logger.getLogger(CLASS_NAME);
   private String serviceName = "TABLEMODEL_SERVICE";
   private String baseResourceTableName = null;

   @Override
   public String getServiceName() {
      return this.serviceName;
   }

   public String getBaseTableName() {
      return this.baseResourceTableName;
   }

   public void setBaseTableName(String baseResourceTableName) {
      this.baseResourceTableName = baseResourceTableName;
      OUT.log(Level.FINER, " BaseResourceTableName set as : {0}", baseResourceTableName);
   }
}
