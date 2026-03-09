package com.adventnet.db.persistence.metadata;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterTableQuery;
import java.util.List;
import java.util.logging.Level;

class MetaDataAccess$1TableStateHandler implements MetaDataChangeListener {
   @Override
   public void preMetaDataChange(MetaDataPreChangeEvent preMDCEvent) {
   }

   @Override
   public void metaDataChanged(MetaDataChangeEvent mdcEvent) {
      int opType = mdcEvent.getOperationType();
      TableDefinition td = null;
      switch (opType) {
         case 2:
            AlterTableQuery alterTableQuery = (AlterTableQuery)mdcEvent.getObject();
            String tableName = alterTableQuery.getTableName();

            try {
               td = MetaDataUtil.getTableDefinitionByName(tableName);
            } catch (Exception var9) {
               MetaDataAccess.access$000().log(Level.WARNING, "unable to get table definition to change state fori the table " + tableName);
            }
            break;
         case 3:
            td = (TableDefinition)mdcEvent.getObject();
         case 4:
         default:
            break;
         case 5:
            for (TableDefinition tabDef : (List)mdcEvent.getObject()) {
               tabDef.tableState++;
            }
      }

      if (td != null) {
         td.tableState++;
      }
   }
}
