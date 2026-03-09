package com.adventnet.persistence.xml;

import com.adventnet.persistence.Row;
import java.util.Map;
import org.xml.sax.Attributes;

public class JoinRelCriteriaValueTransformer implements XmlRowTransformer {
   @Override
   public Row createRow(String tableName, Attributes atts) {
      return new Row(tableName);
   }

   @Override
   public void setDisplayNames(String tableName, Map columnNameVsValue) {
   }

   @Override
   public void setColumnNames(String tableName, Map nodeNameVsValue) {
      Object value = nodeNameVsValue.get("value");
      Object value_datatype = nodeNameVsValue.get("value_datatype");
      if (value_datatype != null && value_datatype.equals("COLUMN") && !((String)value).startsWith("column:{")) {
         nodeNameVsValue.remove("value");
         String pattern_value = "column:{" + value + "}";
         nodeNameVsValue.put("value", pattern_value);
      }
   }
}
