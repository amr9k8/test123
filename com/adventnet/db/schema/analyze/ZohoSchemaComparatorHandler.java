package com.adventnet.db.schema.analyze;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.PersistenceInitializer;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ZohoSchemaComparatorHandler implements SchemaComparatorHandler {
   private static final Logger LOGGER = Logger.getLogger(ZohoSchemaComparatorHandler.class.getName());
   private Set<String> ukModules = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
   private SchemaComparator.ComparatorType type = null;

   public ZohoSchemaComparatorHandler() {
      try {
         Properties props = PersistenceInitializer.getDBProps();
         String modules = props.getProperty("ukmodules");
         if (modules != null) {
            for (String module : modules.split(",")) {
               this.ukModules.add(module.trim());
            }
         }
      } catch (Exception var7) {
         LOGGER.severe("Exception occurred:: " + var7.getMessage());
         var7.printStackTrace();
      }
   }

   @Override
   public void preInvoke(String tableName) throws Exception {
   }

   @Override
   public boolean compareFKConstrains(String tableName) {
      return true;
   }

   @Override
   public boolean compareUniqueConstraints(String tableName) {
      if (this.type.equals(SchemaComparator.ComparatorType.METADATA_VS_DATABASE)) {
         try {
            TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
            if (tabDef != null) {
               if (this.ukModules.contains(tabDef.getModuleName())) {
                  return true;
               }

               return false;
            }
         } catch (Exception var3) {
            LOGGER.severe("Exception occurred:: " + var3.getMessage());
            var3.printStackTrace();
            return true;
         }
      }

      return true;
   }

   @Override
   public boolean comparePKColumns(String tableName) {
      return true;
   }

   @Override
   public boolean compareColumns(String tableName) {
      return true;
   }

   @Override
   public boolean compareTableSchema(String tableName) {
      return true;
   }

   @Override
   public boolean ignoreTableRowCount(String tableName) throws Exception {
      return false;
   }

   @Override
   public boolean compareIndexes(String tableName) {
      return true;
   }

   @Override
   public void postInvoke(String tableName, JSONArray diffstrings) throws Exception {
   }

   @Override
   public void setComparatorType(SchemaComparator.ComparatorType type) {
      this.type = type;
   }

   @Override
   public boolean isDiffIgnorable(String tableName, JSONObject diffstring) {
      return false;
   }
}
