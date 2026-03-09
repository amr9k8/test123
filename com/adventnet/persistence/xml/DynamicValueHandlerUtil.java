package com.adventnet.persistence.xml;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.HashMap;
import java.util.List;

public class DynamicValueHandlerUtil {
   public HashMap getDynamicValues(String tableName, List columnNames, Row row, DataObject dobj) throws DynamicValueHandlingException {
      HashMap dynamicValues = new HashMap();

      for (String columnName : columnNames) {
         Object temp = DynamicValueHandlerRepositry.getDVHandlerTemplate(tableName, columnName);
         if (temp != null) {
            DVHandlerTemplate dvTemplate = (DVHandlerTemplate)temp;
            DynamicValueHandler handler = dvTemplate.getDynamicValueHandler();
            if (handler != null) {
               try {
                  handler.set(dobj);
                  Object toSet = handler.getAttributeValue(tableName, columnName, dvTemplate.getConfiguredAttributes(), row.get(columnName));
                  dynamicValues.put(columnName, toSet);
               } finally {
                  handler.set(null);
               }
            }
         }
      }

      return dynamicValues;
   }
}
