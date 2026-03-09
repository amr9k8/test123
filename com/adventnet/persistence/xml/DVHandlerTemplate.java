package com.adventnet.persistence.xml;

import java.util.Properties;

public class DVHandlerTemplate {
   private String tableName;
   private String columnName;
   private DynamicValueHandler dynamicValueHandler;
   private Properties configuredDVHP;

   public void setColumnName(String columnName) {
      this.columnName = columnName;
   }

   public String getColumnName() {
      return this.columnName;
   }

   public void setTableName(String tableName) {
      this.tableName = tableName;
   }

   public String getTableName() {
      return this.tableName;
   }

   public void setDynamicValueHandler(DynamicValueHandler dynamicValueHandler) {
      this.dynamicValueHandler = dynamicValueHandler;
   }

   public DynamicValueHandler getDynamicValueHandler() {
      return this.dynamicValueHandler;
   }

   public void setConfiguredAttributes(Properties configuredDVHP) {
      this.configuredDVHP = configuredDVHP;
   }

   public Properties getConfiguredAttributes() {
      return this.configuredDVHP;
   }
}
