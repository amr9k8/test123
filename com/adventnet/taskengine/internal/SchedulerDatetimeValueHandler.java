package com.adventnet.taskengine.internal;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.xml.DynamicValueHandler;
import java.sql.Timestamp;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;

public class SchedulerDatetimeValueHandler implements DynamicValueHandler {
   private static final Logger LOGGER = Logger.getLogger(SchedulerDatetimeValueHandler.class.getName());

   public Object getColumnValue(String tableName, String columnName, Properties params, String xmlAttrValue) {
      if (!StringUtils.isEmpty(xmlAttrValue)) {
         if (xmlAttrValue.indexOf("-") == 4) {
            return xmlAttrValue;
         } else {
            long value = Long.parseLong(xmlAttrValue);
            return value == -1L ? null : new Timestamp(value);
         }
      } else {
         return null;
      }
   }

   public String getAttributeValue(String tableName, String columnName, Properties params, Object columnValue) {
      if (columnValue instanceof Date) {
         return ((Date)columnValue).getTime() + "";
      } else {
         LOGGER.log(Level.WARNING, "Unknown value type received [{0}] for DATE/TIME column, hence replacing it with NULL", columnValue);
         return null;
      }
   }

   public void set(Object obj) {
   }

   public DataObject get() {
      return null;
   }
}
