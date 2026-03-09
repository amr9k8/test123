package com.adventnet.persistence.template;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.template.AlterQueryInstanceWrapper;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TemplateUtil {
   public static TableDefinition createTableDefnForTemplateInstance(TableDefinition template_td, String instanceId) throws CloneNotSupportedException {
      if (!template_td.isTemplate()) {
         throw new UnsupportedOperationException("Not supported. The table [" + template_td.getTableName() + "] is NOT a template-table");
      } else {
         TableDefinition toRet = (TableDefinition)template_td.clone();
         toRet.setTemplate(false);
         String newTableName = getTableName(template_td.getTableName(), instanceId);
         toRet.setTableName(newTableName);

         for (Object colDefn : toRet.getColumnList()) {
            ((ColumnDefinition)colDefn).setTableName(newTableName);
         }

         PrimaryKeyDefinition pkDefn = toRet.getPrimaryKey();
         pkDefn.setTableName(newTableName);
         pkDefn.setName(getPKDefnName(pkDefn.getName(), instanceId));
         TableDefinition mastertd = null;
         List<ForeignKeyDefinition> fks = toRet.getForeignKeyList();
         if (fks != null && fks.size() > 0) {
            for (ForeignKeyDefinition fk : fks) {
               fk.setSlaveTableName(newTableName);
               String masterTableName = fk.getMasterTableName();
               mastertd = _getTableDefinitionByName(masterTableName);
               if (mastertd != null && mastertd.isTemplate()) {
                  masterTableName = getTableName(fk.getMasterTableName(), instanceId);
               }

               fk.setMasterTableName(masterTableName);
               fk.setName(getFKDefnName(fk.getName(), instanceId));

               for (Object fkColDefObj : fk.getForeignKeyColumns()) {
                  ForeignKeyColumnDefinition fkColDef = (ForeignKeyColumnDefinition)fkColDefObj;
                  fkColDef.getLocalColumnDefinition().setTableName(newTableName);
                  fkColDef.getReferencedColumnDefinition().setTableName(newTableName);
               }
            }
         }

         if (toRet.getUniqueKeys() != null) {
            for (Object obj : toRet.getUniqueKeys()) {
               UniqueKeyDefinition ukDefn = (UniqueKeyDefinition)obj;
               ukDefn.setName(getUKDefnName(ukDefn.getName(), instanceId));
            }
         }

         if (toRet.getIndexes() != null) {
            for (Object obj : toRet.getIndexes()) {
               IndexDefinition indexDefn = (IndexDefinition)obj;
               indexDefn.setName(getIndexDefnName(indexDefn.getName(), instanceId));
            }
         }

         return toRet;
      }
   }

   public static AlterTableQuery createAlterQueryForTemplateInst(AlterTableQuery template_aq, String instanceId) throws MetaDataException {
      TableDefinition td = MetaDataUtil.getTableDefinitionByName(template_aq.getTableName());
      if (td != null && !td.isTemplate()) {
         throw new UnsupportedOperationException("Not supported. The table [" + template_aq.getTableName() + "] is NOT a template-table");
      } else {
         return new AlterQueryInstanceWrapper(template_aq, instanceId);
      }
   }

   public static boolean isTemplate(String tableName) {
      TableDefinition td = _getTableDefinitionByName(tableName);
      return td == null ? false : td.isTemplate();
   }

   public static boolean isInstanceOfTemplate(String tableName, String templateTable) {
      TableDefinition td = _getTableDefinitionByName(tableName);
      return td != null && td.isTemplate() && templateTable.equals(td.getTableName()) && !tableName.equals(templateTable);
   }

   private static TableDefinition _getTableDefinitionByName(String tableName) {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var2) {
         var2.printStackTrace();
         return null;
      }
   }

   public static String getTableName(String templateTableName, String instanceId) {
      TableDefinition td = _getTableDefinitionByName(templateTableName);
      if (td != null && td.getTemplateInstancePatternName() != null) {
         String pattern = td.getTemplateInstancePatternName();
         return pattern.replace("${instancename}", instanceId);
      } else {
         return templateTableName + "_" + instanceId;
      }
   }

   public static String getPKDefnName(String templatePkDefnName, String instanceId) {
      return templatePkDefnName + "_" + instanceId;
   }

   public static String getIndexDefnName(String templateIndexDefnName, String instanceId) {
      return templateIndexDefnName + "_" + instanceId;
   }

   public static String getUKDefnName(String templateUniqueKeyDefnName, String instanceId) {
      return templateUniqueKeyDefnName + "_" + instanceId;
   }

   public static String getFKDefnName(String templateForeignKeyDefnName, String instanceId) {
      return templateForeignKeyDefnName + "_" + instanceId;
   }

   public static String getTemplateInstaceId(String templateName, String templateInstaceName) throws MetaDataException {
      TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(templateName);
      if (tabDef.getTemplateInstancePatternName() != null) {
         String pattern = "(" + tabDef.getTemplateInstancePatternName() + ")";
         pattern = pattern.replace("${instancename}", ")(.*)(");
         Matcher matches = Pattern.compile(pattern, 2).matcher(templateInstaceName);
         if (matches.matches()) {
            return matches.group(2);
         }
      }

      return templateInstaceName.substring(templateName.length() + 1, templateInstaceName.length());
   }
}
