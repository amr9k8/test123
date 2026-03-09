package com.adventnet.persistence.template;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.mfw.message.DataObjectFilter;
import com.adventnet.mfw.message.MessageFilter;
import java.util.Arrays;
import java.util.List;

public class TemplateBasedDataObjectFilter extends DataObjectFilter implements MessageFilter {
   public TemplateBasedDataObjectFilter() {
   }

   public TemplateBasedDataObjectFilter(String... tableNames) {
      if (tableNames.length > 0) {
         this.setTableList(Arrays.asList(tableNames));
      }
   }

   protected boolean isTableNameMatches(List<String> tableNames, List<String> incomingTableNames) {
      if (tableNames == null) {
         return true;
      } else {
         for (String incomingTableName : incomingTableNames) {
            if (tableNames.contains(this.getTableName(incomingTableName))) {
               return true;
            }
         }

         return false;
      }
   }

   private String getTableName(String tableName) {
      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         return td != null ? td.getTableName() : tableName;
      } catch (MetaDataException var3) {
         var3.printStackTrace();
         return tableName;
      }
   }
}
