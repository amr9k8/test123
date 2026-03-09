package com.manageengine.ads.fw.onpremise.loadbalancing.persistence;

import com.adventnet.db.persistence.metadata.MetaDataChangeEvent;
import com.adventnet.db.persistence.metadata.MetaDataChangeListener;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.MetaDataPreChangeEvent;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterTableQuery;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Address;

public class ADSClusterMetaDataListener implements MetaDataChangeListener {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public void metaDataChanged(MetaDataChangeEvent metaDataChangeEvent) {
      try {
         int opType = metaDataChangeEvent.getOperationType();
         TableDefinition td = null;
         String tableName = null;
         HashMap<String, Object> data = null;
         List<TableDefinition> definitions = null;
         List<String> tableNames = null;
         switch (opType) {
            case 1:
               tableName = (String)metaDataChangeEvent.getObject();
               td = MetaDataUtil.getTableDefinitionByName(tableName);
               data = ClusterUtil.constructData("ADD_TABLE_DEF");
               data.put("TABLE_DEF", td);
               break;
            case 2:
               AlterTableQuery tableQuery = (AlterTableQuery)metaDataChangeEvent.getObject();
               data = ClusterUtil.constructData("ALTER_TABLE_DEF");
               data.put("ALTER_QUERY", tableQuery);
               break;
            case 3:
               td = (TableDefinition)metaDataChangeEvent.getObject();
               data = ClusterUtil.constructData("REMOVE_TABLE_DEF");
               data.put("TABLE_NAME", td.getTableName());
               break;
            case 4:
               definitions = (List<TableDefinition>)metaDataChangeEvent.getObject();
               data = ClusterUtil.constructData("ADD_TABLE_DEFS");
               data.put("TABLE_DEFS", definitions);
               break;
            case 5:
               definitions = (List<TableDefinition>)metaDataChangeEvent.getObject();
               data = ClusterUtil.constructData("REMOVE_TABLE_DEFS");
               List<String> var17 = new ArrayList();

               for (TableDefinition def : definitions) {
                  var17.add(def.getTableName());
               }

               data.put("TABLE_NAMES", var17);
            case 6:
            case 7:
         }

         if (data != null) {
            ClusterManager.getInstance().sendMessage(data, (List<Address>)null, -1L);
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "", (Throwable)var11);
      }
   }

   public void preMetaDataChange(MetaDataPreChangeEvent metaDataPreChangeEvent) {
   }

   public static void addTableDefinition(TableDefinition td) {
      try {
         MetaDataUtil.addTableDefinition(td.getModuleName(), td);
      } catch (MetaDataException var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   public static void alterTableDef(AlterTableQuery alterTableQuery) {
      try {
         MetaDataUtil.alterTableDefinition(alterTableQuery);
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   public static void removeTableDef(String tableName) {
      try {
         MetaDataUtil.removeTableDefinition(tableName);
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   public static void addTableDefs(List<TableDefinition> defs) {
      try {
         for (TableDefinition def : defs) {
            addTableDefinition(def);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static void removeTableDefs(List<String> tableNames) {
      try {
         for (String name : tableNames) {
            removeTableDef(name);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }
   }
}
