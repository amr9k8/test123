package com.adventnet.persistence.xml;

import com.adventnet.ds.query.Column;
import com.adventnet.persistence.DataObject;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Logger;

public class DefaultDynamicValueHandler implements DynamicValueHandler {
   Logger logger = Logger.getLogger(DefaultDynamicValueHandler.class.getName());
   static Column COLUMN_NAME_COLUMN = new Column("ColumnDetails", "COLUMN_NAME");

   @Override
   public Object getColumnValue(String tableName, String columnName, Properties configuredDHVP, String xmlAttribute) throws DynamicValueHandlingException {
      if (configuredDHVP.getProperty("return-value").equals("SYSTIME")) {
         return new Long(System.currentTimeMillis());
      } else {
         return configuredDHVP.getProperty("return-value").equals("SYSDATE") ? new Date(System.currentTimeMillis()) : xmlAttribute;
      }
   }

   @Override
   public String getAttributeValue(String tableName, String columnName, Properties configuredDHVP, Object columnValue) throws DynamicValueHandlingException {
      if (configuredDHVP.getProperty("return-value").equals("SYSTIME")) {
         return "SYSTIME";
      } else {
         return configuredDHVP.getProperty("return-value").equals("SYSDATE") ? "SYSDATE" : columnValue.toString();
      }
   }

   @Override
   public void set(Object obj) {
   }

   @Override
   public DataObject get() {
      return null;
   }
}
