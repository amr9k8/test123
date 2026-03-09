package com.adventnet.persistence.xml;

import com.adventnet.persistence.ConcurrentStartupUtil;
import com.adventnet.persistence.Row;
import java.util.Map;
import java.util.logging.Logger;
import org.xml.sax.Attributes;

public class ModuleTableRowTransformer implements XmlRowTransformer {
   private static final Logger OUT = Logger.getLogger(ModuleTableRowTransformer.class.getName());

   @Override
   public Row createRow(String tableName, Attributes atts) {
      return new Row(tableName);
   }

   @Override
   public void setDisplayNames(String tableName, Map columnNameVsValue) {
   }

   @Override
   public void setColumnNames(String tableName, Map nodeNameVsValue) {
      if (ConcurrentStartupUtil.isConcurrentModulesEnabled()) {
         if (!nodeNameVsValue.containsKey("modulehierarchy")) {
            throw new RuntimeException(
               "Module entry does not have 'modulehierarchy' attribute. 'modulehierarchy' Attribute is mandatory when hierarchical module creation is enabled"
            );
         }

         ConcurrentStartupUtil.setModuleLevel(nodeNameVsValue.get("modulename").toString(), Integer.parseInt(nodeNameVsValue.get("modulehierarchy").toString()));
      }
   }
}
