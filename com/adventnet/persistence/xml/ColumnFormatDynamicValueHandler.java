package com.adventnet.persistence.xml;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataObject;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Logger;

public class ColumnFormatDynamicValueHandler implements DynamicValueHandler {
   private static final Logger LOGGER = Logger.getLogger(ColumnFormatDynamicValueHandler.class.getName());

   @Override
   public Object getColumnValue(String tableName, String columnName, Properties configuredDHVP, String xmlAttribute) throws DynamicValueHandlingException {
      try {
         TableDefinition tabdef = MetaDataUtil.getTableDefinitionByName(tableName);
         ColumnDefinition colmdef = tabdef.getColumnDefinitionByName(columnName);
         String datatype = colmdef.getDataType();
         if (xmlAttribute == null || !configuredDHVP.containsKey("format")) {
            return null;
         } else if (datatype.equals("DOUBLE") || datatype.equals("FLOAT")) {
            String pattern = configuredDHVP.getProperty("format");
            DecimalFormat formatter = new DecimalFormat(pattern);
            return formatter.parse(xmlAttribute);
         } else if (datatype.equals("DATE")) {
            String pattern = configuredDHVP.getProperty("format");
            SimpleDateFormat formatter = new SimpleDateFormat(pattern);
            Date utildate = formatter.parse(xmlAttribute);
            return new java.sql.Date(utildate.getTime());
         } else if (!datatype.equals("DATETIME") && !datatype.equals("TIMESTAMP")) {
            return xmlAttribute.toString();
         } else {
            String pattern = configuredDHVP.getProperty("format");
            SimpleDateFormat formatter = new SimpleDateFormat(pattern);
            Date utildate = formatter.parse(xmlAttribute);
            return new Timestamp(utildate.getTime());
         }
      } catch (ParseException var12) {
         return xmlAttribute;
      } catch (Exception var13) {
         throw new DynamicValueHandlingException(
            "Exception in getting colume value from formatted value for column  " + columnName + "Exception Message :: ", var13
         );
      }
   }

   @Override
   public String getAttributeValue(String tableName, String columnName, Properties configuredDHVP, Object columnValue) throws DynamicValueHandlingException {
      try {
         TableDefinition tabdef = MetaDataUtil.getTableDefinitionByName(tableName);
         ColumnDefinition colmdef = tabdef.getColumnDefinitionByName(columnName);
         String datatype = colmdef.getDataType();
         if (columnValue == null || !configuredDHVP.containsKey("format")) {
            return null;
         } else if (datatype.equals("DOUBLE") || datatype.equals("FLOAT")) {
            String pattern = configuredDHVP.getProperty("format");
            DecimalFormat formatter = new DecimalFormat(pattern);
            return formatter.format(columnValue);
         } else if (!datatype.equals("DATE") && !datatype.equals("DATETIME") && !datatype.equals("TIMESTAMP")) {
            return columnValue.toString();
         } else {
            String pattern = configuredDHVP.getProperty("format");
            SimpleDateFormat formatter = new SimpleDateFormat(pattern);
            return formatter.format(columnValue);
         }
      } catch (Exception var10) {
         throw new DynamicValueHandlingException("Exception in formatting colume value for column  " + columnName + "Exception Message :: ", var10);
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
