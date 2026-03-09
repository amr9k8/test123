package com.adventnet.persistence.migration;

import java.io.File;
import java.util.Properties;

public class DBParamsChanges {
   private String dbName;
   private File productOldFile;
   private File productNewFile;
   private File customerFile;
   private Properties mergedProps;
   private boolean propsChangePreference;

   public String getDBName() {
      return this.dbName;
   }

   public void setDBName(String dbName) {
      this.dbName = dbName;
   }

   public File getProductOldFile() {
      return this.productOldFile;
   }

   public void setProductOldFile(File productOldFile) {
      this.productOldFile = productOldFile;
   }

   public File getProductNewFile() {
      return this.productNewFile;
   }

   public void setProductNewFile(File productNewFile) {
      this.productNewFile = productNewFile;
   }

   public File getCustomerFile() {
      return this.customerFile;
   }

   public void setCustomerFile(File customerFile) {
      this.customerFile = customerFile;
   }

   public Properties getMergedProps() {
      return this.mergedProps;
   }

   public void setMergedProps(Properties mergedProps) {
      this.mergedProps = mergedProps;
   }

   public boolean getPropsChangePreference() {
      return this.propsChangePreference;
   }

   public void setPropsChangePreference(boolean propsChangePreference) {
      this.propsChangePreference = propsChangePreference;
   }
}
