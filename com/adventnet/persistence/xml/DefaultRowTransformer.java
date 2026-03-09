package com.adventnet.persistence.xml;

import com.adventnet.persistence.Row;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.xml.sax.Attributes;

public class DefaultRowTransformer implements XmlRowTransformer {
   private static final String CLASS_NAME = DefaultRowTransformer.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);

   @Override
   public Row createRow(String tableName, Attributes atts) {
      return new Row(tableName);
   }

   @Override
   public void setDisplayNames(String tableName, Map columnNameVsvalue) {
      Properties visibilityprop = DynamicValueHandlerRepositry.getColumnVisibilityProperties(tableName);
      Properties columnNamesProp = DynamicValueHandlerRepositry.getColumnNamesProperties(tableName);
      List columnstoHide = null;
      List columnstoShow = null;
      if (visibilityprop.containsKey("show")) {
         columnstoShow = (List)visibilityprop.get("show");
         Iterator columnitr = columnNameVsvalue.keySet().iterator();

         while (columnitr.hasNext()) {
            String colName = (String)columnitr.next();
            if (!columnstoShow.contains(colName)) {
               columnitr.remove();
            }
         }
      }

      if (visibilityprop.containsKey("hide")) {
         for (String hideColumn : (List)visibilityprop.get("hide")) {
            if (columnNameVsvalue.containsKey(hideColumn)) {
               columnNameVsvalue.remove(hideColumn);
            }
         }
      }

      Iterator namesItr = columnNamesProp.keySet().iterator();

      while (namesItr.hasNext()) {
         String colName = namesItr.next().toString();
         String displayName = columnNamesProp.getProperty(colName);
         if (columnNameVsvalue.containsKey(colName)) {
            columnNameVsvalue.put(displayName, columnNameVsvalue.get(colName));
            columnNameVsvalue.remove(colName);
         }
      }

      LOGGER.log(Level.FINE, "translated columnname vs columnvalue:{0}", columnNameVsvalue);
   }

   @Override
   public void setColumnNames(String tableName, Map nodeNameVsValue) {
      Properties nameProp = DynamicValueHandlerRepositry.getColumnNamesProperties(tableName);
      Iterator namesitr = nameProp.keySet().iterator();

      while (namesitr.hasNext()) {
         String colName = namesitr.next().toString();
         String displayName = nameProp.getProperty(colName).toString();
         String displayNameInLC = displayName.toLowerCase(Locale.ENGLISH);
         if (nodeNameVsValue.containsKey(displayName.toLowerCase())) {
            nodeNameVsValue.put(colName.toLowerCase(), nodeNameVsValue.get(displayNameInLC));
            nodeNameVsValue.remove(displayNameInLC);
         }
      }

      LOGGER.log(Level.FINE, "actual columnname vs columnvalue;{0}", nodeNameVsValue);
   }
}
