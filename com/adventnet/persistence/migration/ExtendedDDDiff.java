package com.adventnet.persistence.migration;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.parser.ParserUtil;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.zoho.conf.tree.ConfTree;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

class ExtendedDDDiff {
   private static final Logger OUT = Logger.getLogger(ExtendedDDDiff.class.getName());
   private List<AlterTableQuery> installQueries = new ArrayList<>();
   private List<AlterTableQuery> revertQueries = new ArrayList<>();
   private boolean ignoreMaxSizeReduction = false;
   private DDChangeListener.MigrationType operationType = DDChangeListener.MigrationType.INSTALL;
   ConfTree deletedMax = new ConfTree();
   ConfTree addedMax = new ConfTree();
   ConfTree modifiedMax = new ConfTree();
   ConfTree modifiedOldMax = new ConfTree();
   ConfTree deletedDefault = new ConfTree();
   ConfTree addedDefault = new ConfTree();
   ConfTree modifiedDefault = new ConfTree();
   ConfTree modifiedOldDefault = new ConfTree();
   ConfTree oldMaxConf = null;
   ConfTree newMaxConf = null;
   ConfTree oldDefaultConf = null;
   ConfTree newDefaultConf = null;
   ConfTree oldExtendedDDConfTree = null;
   ConfTree newExtendedDDConfTree = null;
   ConfTree deletedOldMaxConf = null;
   ConfTree deletedOldDefConf = null;
   String oldExtendedDDPath = null;
   String newExtendedDDPath = null;
   private List<String> modifiedMaxSizeOfColsInDD = null;
   private List<String> modifiedDefValOfColsInDD = null;
   private List<String> newlyAddedKeys = new ArrayList<>();

   ExtendedDDDiff(
      ConfTree oldExtendedDDConfTree,
      ConfTree newExtendedDDConfTree,
      DDChangeListener.MigrationType operationType,
      boolean ignoreMaxsize,
      String oldExtendedDDPath,
      String newExtendedDDPath,
      List<String> modifiedMaxSizeOfColsInDD,
      List<String> modifiedDefValOfColsInDD
   ) {
      this.oldExtendedDDConfTree = oldExtendedDDConfTree;
      this.newExtendedDDConfTree = newExtendedDDConfTree;
      this.ignoreMaxSizeReduction = ignoreMaxsize;
      this.operationType = operationType;
      this.oldExtendedDDPath = oldExtendedDDPath;
      this.newExtendedDDPath = newExtendedDDPath;
      this.modifiedMaxSizeOfColsInDD = modifiedMaxSizeOfColsInDD;
      this.modifiedDefValOfColsInDD = modifiedDefValOfColsInDD;
   }

   private ConfTree getConfTree(ConfTree existingConfTree, String attribute) {
      ConfTree requiredConfTree = new ConfTree();

      for (String key : existingConfTree.keySet()) {
         if (key.substring(key.lastIndexOf(".") + 1).equalsIgnoreCase(attribute)) {
            requiredConfTree.put(key, existingConfTree.get(key));
         }
      }

      return requiredConfTree;
   }

   public void generateDiff() {
      if (this.oldExtendedDDConfTree != null) {
         this.oldMaxConf = this.getConfTree(this.oldExtendedDDConfTree, "maxsize");
         this.oldDefaultConf = this.getConfTree(this.oldExtendedDDConfTree, "defaultvalue");
      }

      if (this.newExtendedDDConfTree != null) {
         this.newMaxConf = this.getConfTree(this.newExtendedDDConfTree, "maxsize");
         this.newDefaultConf = this.getConfTree(this.newExtendedDDConfTree, "defaultvalue");
      }

      if (this.oldMaxConf != null) {
         if (this.newMaxConf != null) {
            for (String set : this.oldMaxConf.keySet()) {
               if (!this.newMaxConf.containsKey(set)) {
                  this.deletedMax.put(set, this.oldMaxConf.get(set));
               } else if (!this.oldMaxConf.get(set).equals(this.newMaxConf.get(set))) {
                  this.modifiedMax.put(set, this.newMaxConf.get(set));
                  this.modifiedOldMax.put(set, this.oldMaxConf.get(set));
               }
            }

            for (String setx : this.newMaxConf.keySet()) {
               if (!this.oldMaxConf.containsKey(setx)) {
                  this.addedMax.put(setx, this.newMaxConf.get(setx));
               }
            }
         } else {
            for (String setxx : this.oldMaxConf.keySet()) {
               this.deletedMax.put(setxx, this.oldMaxConf.get(setxx));
            }
         }
      } else if (this.newMaxConf != null) {
         for (String setxx : this.newMaxConf.keySet()) {
            this.addedMax.put(setxx, this.newMaxConf.get(setxx));
         }
      }

      if (this.oldDefaultConf != null) {
         if (this.newDefaultConf != null) {
            for (String setxx : this.oldDefaultConf.keySet()) {
               if (!this.newDefaultConf.containsKey(setxx)) {
                  this.deletedDefault.put(setxx, this.oldDefaultConf.get(setxx));
               } else if (!this.oldDefaultConf.get(setxx).equals(this.newDefaultConf.get(setxx))) {
                  this.modifiedDefault.put(setxx, this.newDefaultConf.get(setxx));
                  this.modifiedOldDefault.put(setxx, this.oldDefaultConf.get(setxx));
               }
            }

            for (String setxxx : this.newDefaultConf.keySet()) {
               if (!this.oldDefaultConf.containsKey(setxxx)) {
                  this.addedDefault.put(setxxx, this.newDefaultConf.get(setxxx));
               }
            }
         } else {
            for (String setxxxx : this.oldDefaultConf.keySet()) {
               this.deletedDefault.put(setxxxx, this.oldDefaultConf.get(setxxxx));
            }
         }
      } else if (this.newDefaultConf != null) {
         for (String setxxxx : this.newDefaultConf.keySet()) {
            this.addedDefault.put(setxxxx, this.newDefaultConf.get(setxxxx));
         }
      }

      if (this.operationType == DDChangeListener.MigrationType.UNINSTALL) {
         String tempFilePath = new File(this.newExtendedDDPath) + File.separator + "ExtendedDD_old.atr";
         ConfTree deletedOldConf = ParserUtil.parseExtendedDDConfTree(new File(tempFilePath));
         this.deletedOldMaxConf = deletedOldConf != null ? this.getConfTree(deletedOldConf, "maxsize") : null;
         this.deletedOldDefConf = deletedOldConf != null ? this.getConfTree(deletedOldConf, "defaultvalue") : null;
         OUT.fine("deletedOldMaxConf :: " + this.deletedOldMaxConf);
      }

      OUT.fine(
         " addedMax:: "
            + this.addedMax
            + " modifiedMax:: "
            + this.modifiedMax
            + " modifiedOldMax:: "
            + this.modifiedOldMax
            + " deletedMax:: "
            + this.deletedMax
      );
      OUT.fine(
         "addedDefault :: "
            + this.addedDefault
            + " modifiedDefault :: "
            + this.modifiedDefault
            + " modifiedOldDefault :: "
            + this.modifiedOldDefault
            + " deletedDefault :: "
            + this.deletedDefault
      );
   }

   void generateQueries() throws Exception {
      for (String set : this.addedMax.keySet()) {
         ColumnDefinition cd = this.getColDefinitionIfValuesDifferFromMetaData(set, this.addedMax.get(set), "maxSize");
         if (cd != null) {
            ColumnDefinition newCD = (ColumnDefinition)cd.clone();
            newCD.setMaxLength(Integer.parseInt(this.addedMax.get(set)));
            if (this.operationType == DDChangeListener.MigrationType.INSTALL && (this.oldMaxConf == null || !this.oldMaxConf.containsKey(set))) {
               this.newlyAddedKeys
                  .add(set + "=" + MetaDataUtil.getTableDefinitionByName(cd.getTableName()).getColumnDefinitionByName(cd.getColumnName()).getMaxLength());
            }

            String tableName = set.substring(0, set.indexOf("."));
            String columnName = set.substring(set.indexOf(".") + 1, set.lastIndexOf("."));
            String key = tableName + "." + columnName + ".defaultvalue";
            if (this.addedDefault != null && this.addedDefault.containsKey(key)) {
               ColumnDefinition modifiedCD = this.ModifyCDForAddDefault(key, newCD);
               this.constructATQsForModifyColumn(cd.getTableName(), cd, modifiedCD, "both", "ignoreRevert");
               this.addedDefault.remove(key);
            } else if (this.modifiedDefault != null && this.modifiedDefault.containsKey(key)) {
               if (cd != null) {
                  cd.setDefaultValue(this.modifiedOldDefault.get(set));
               }

               ColumnDefinition modifiedCD = this.ModifyCDForModifyDefault(key, newCD);
               this.constructATQsForModifyColumn(cd.getTableName(), cd, modifiedCD, "both", "ignoreRevert");
               this.modifiedDefault.remove(key);
               this.modifiedOldDefault.remove(key);
            } else {
               this.constructATQsForModifyColumn(cd.getTableName(), cd, newCD, "maxsize", "ignoreRevert");
            }
         }
      }

      for (String setx : this.modifiedMax.keySet()) {
         ColumnDefinition cd = this.getColDefinitionIfValuesDifferFromMetaData(setx, this.modifiedMax.get(setx), "maxSize");
         if (cd != null) {
            cd.setMaxLength(Integer.parseInt(this.modifiedOldMax.get(setx)));
            ColumnDefinition newCDx = (ColumnDefinition)cd.clone();
            newCDx.setMaxLength(Integer.parseInt(this.modifiedMax.get(setx)));
            String tableName = setx.substring(0, setx.indexOf("."));
            String columnName = setx.substring(setx.indexOf(".") + 1, setx.lastIndexOf("."));
            String key = tableName + "." + columnName + ".defaultvalue";
            if (this.addedDefault != null && this.addedDefault.containsKey(key)) {
               ColumnDefinition modifiedCD = this.ModifyCDForAddDefault(key, newCDx);
               this.constructATQsForModifyColumn(cd.getTableName(), cd, modifiedCD, "both", null);
               this.addedDefault.remove(key);
            } else if (this.modifiedDefault != null && this.modifiedDefault.containsKey(key)) {
               if (cd != null) {
                  cd.setDefaultValue(this.modifiedOldDefault.get(setx));
               }

               ColumnDefinition modifiedCD = this.ModifyCDForModifyDefault(key, newCDx);
               this.constructATQsForModifyColumn(cd.getTableName(), cd, modifiedCD, "both", null);
               this.modifiedDefault.remove(key);
               this.modifiedOldDefault.remove(key);
            } else {
               this.constructATQsForModifyColumn(cd.getTableName(), cd, newCDx, "maxsize", "ignoreRevert");
            }
         }
      }

      for (String setxx : this.deletedMax.keySet()) {
         String tableName = setxx.substring(0, setxx.indexOf("."));
         String columnName = setxx.substring(setxx.indexOf(".") + 1, setxx.lastIndexOf("."));

         try {
            if (this.operationType == DDChangeListener.MigrationType.INSTALL) {
               TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
               if (td != null) {
                  ColumnDefinition coldef = td.getColumnDefinitionByName(columnName);
                  if (coldef != null && (this.modifiedMaxSizeOfColsInDD == null || !this.modifiedMaxSizeOfColsInDD.contains(setxx))) {
                     throw new IllegalArgumentException(
                        "Entries in extended_dd.conf cannot be deleted with out modifying ["
                           + coldef.getTableName()
                           + "."
                           + coldef.getColumnName()
                           + "] column's respective data dictionary"
                     );
                  }
               }
            }
         } catch (MetaDataException var10) {
            OUT.severe("exception while getting column definition of [" + tableName + "." + columnName + "] column");
            throw var10;
         }
      }

      for (String setxx : this.addedDefault.keySet()) {
         ColumnDefinition cd = this.getColDefinitionIfValuesDifferFromMetaData(setxx, this.addedDefault.get(setxx), "defaultValue");
         if (cd != null) {
            ColumnDefinition newCDx = this.ModifyCDForAddDefault(setxx, cd);
            this.constructATQsForModifyColumn(cd.getTableName(), cd, newCDx, "defaultValue", "ignoreRevert");
         }
      }

      for (String setxxx : this.modifiedDefault.keySet()) {
         ColumnDefinition cd = this.getColDefinitionIfValuesDifferFromMetaData(setxxx, this.modifiedDefault.get(setxxx), "defaultValue");
         if (cd != null) {
            cd.setDefaultValue(this.modifiedOldDefault.get(setxxx));
            ColumnDefinition newCDx = this.ModifyCDForModifyDefault(setxxx, cd);
            this.constructATQsForModifyColumn(cd.getTableName(), cd, newCDx, "defaultValue", null);
         }
      }

      for (String setxxxx : this.deletedDefault.keySet()) {
         String tableName = setxxxx.substring(0, setxxxx.indexOf("."));
         String columnName = setxxxx.substring(setxxxx.indexOf(".") + 1, setxxxx.lastIndexOf("."));

         try {
            if (this.operationType == DDChangeListener.MigrationType.INSTALL) {
               TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
               if (td != null) {
                  ColumnDefinition coldef = td.getColumnDefinitionByName(columnName);
                  if (coldef != null && (this.modifiedDefValOfColsInDD == null || !this.modifiedDefValOfColsInDD.contains(setxxxx))) {
                     throw new IllegalArgumentException(
                        "Entries in extended_dd.conf cannot be deleted with out modifying ["
                           + coldef.getTableName()
                           + "."
                           + coldef.getColumnName()
                           + "] column's respective data dictionary"
                     );
                  }
               }
            }
         } catch (MetaDataException var9) {
            OUT.severe("exception while getting column definition of [" + tableName + "." + columnName + "] column");
            throw var9;
         }
      }

      if (this.operationType == DDChangeListener.MigrationType.UNINSTALL && this.deletedOldMaxConf != null) {
         for (String key : this.deletedOldMaxConf.keySet()) {
            String tableName = key.substring(0, key.indexOf("."));
            String columnName = key.substring(key.indexOf(".") + 1, key.lastIndexOf("."));
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            if (td != null) {
               ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
               if (cd != null) {
                  ColumnDefinition newCDx = (ColumnDefinition)cd.clone();
                  newCDx.setMaxLength(Integer.parseInt(this.deletedOldMaxConf.get(key)));
                  this.constructATQsForModifyColumn(cd.getTableName(), cd, newCDx, "maxsize", null);
               }
            }
         }

         for (String keyx : this.deletedOldDefConf.keySet()) {
            String tableName = keyx.substring(0, keyx.indexOf("."));
            String columnName = keyx.substring(keyx.indexOf(".") + 1, keyx.lastIndexOf("."));
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            if (td != null) {
               ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
               if (cd != null) {
                  ColumnDefinition newCDx = (ColumnDefinition)cd.clone();
                  if (this.deletedOldDefConf.get(keyx).equals("{null}")) {
                     newCDx.setDefaultValue(null);
                  } else {
                     newCDx.setDefaultValue(this.deletedOldDefConf.get(keyx));
                  }

                  this.constructATQsForModifyColumn(cd.getTableName(), cd, newCDx, "defaultValue", null);
               }
            }
         }

         File file = new File(this.oldExtendedDDPath + File.separator + "ExtendedDD_old.atr");
         if (file.exists() && !file.delete()) {
            OUT.warning("Exception occured while deleting the file :: " + file.getPath());
         }
      }

      if (this.operationType == DDChangeListener.MigrationType.INSTALL && !this.newlyAddedKeys.isEmpty()) {
         this.writeToFile();
      }
   }

   private ColumnDefinition ModifyCDForAddDefault(String set, ColumnDefinition cd) {
      ColumnDefinition newCD = null;
      if (cd != null) {
         try {
            newCD = (ColumnDefinition)cd.clone();
            newCD.setDefaultValue(this.addedDefault.get(set));
            if (this.operationType == DDChangeListener.MigrationType.INSTALL && (this.oldDefaultConf == null || !this.oldDefaultConf.containsKey(set))) {
               Object defaultValue = MetaDataUtil.getTableDefinitionByName(cd.getTableName()).getColumnDefinitionByName(cd.getColumnName()).getDefaultValue();
               if (defaultValue == null) {
                  defaultValue = "{null}";
               }

               this.newlyAddedKeys.add(set + "=" + defaultValue);
            }
         } catch (MetaDataException var5) {
            OUT.log(Level.SEVERE, "Exception occured while constructing alterQuery for modified Default value :: " + var5.getMessage());
         } catch (CloneNotSupportedException var6) {
            var6.printStackTrace();
         }
      }

      return newCD;
   }

   private ColumnDefinition ModifyCDForModifyDefault(String set, ColumnDefinition cd) {
      ColumnDefinition newCD = null;
      if (cd != null) {
         try {
            newCD = (ColumnDefinition)cd.clone();
            newCD.setDefaultValue(this.modifiedDefault.get(set));
            this.constructATQsForModifyColumn(cd.getTableName(), cd, newCD, "defaultValue", null);
         } catch (MetaDataException var5) {
            OUT.log(Level.SEVERE, "Exception occured while constructing alterQuery for modified Default value :: " + var5.getMessage());
         } catch (CloneNotSupportedException var6) {
            var6.printStackTrace();
         }
      }

      return newCD;
   }

   List[] getQueries() {
      return new List[]{this.installQueries, this.revertQueries};
   }

   private ColumnDefinition getColDefinitionIfValuesDifferFromMetaData(String set, String value, String type) {
      String tableName = set.substring(0, set.indexOf("."));
      String columnName = set.substring(set.indexOf(".") + 1, set.lastIndexOf("."));

      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td != null) {
            ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
            if (cd != null && type.equalsIgnoreCase("maxSize")) {
               if (cd.getMaxLength() != Integer.parseInt(value)) {
                  return cd;
               }

               OUT.info("max-length of column [" + tableName + "." + columnName + "] is already modified , hence skipping alter Query ");
            } else if (cd != null && type.equalsIgnoreCase("defaultValue")) {
               if (cd.getDefaultValue() != value) {
                  return cd;
               }

               OUT.info("default value of column [" + tableName + "." + columnName + "] is already modified , hence skipping alter Query ");
            } else if (cd == null) {
               OUT.info(
                  "column definition of ["
                     + tableName
                     + "."
                     + columnName
                     + "] is null, this may occur when drop column is executed for this column while applying data-dictionary changes or if column does not exist"
               );
            }
         } else {
            OUT.info(
               "table definition of ["
                  + tableName
                  + "] is null, this may occur when drop table is executed for this table while applying data-dictionary changes or if table does not exist"
            );
         }

         return null;
      } catch (MetaDataException var8) {
         OUT.severe("Exception occured while getting meta info :: " + var8.getMessage());
         var8.printStackTrace();
         return null;
      }
   }

   private AlterTableQuery getATQforModifyColumn(
      String tableName, ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, List<String> attributeNames
   ) {
      AlterTableQuery aq = new AlterTableQueryImpl(tableName);
      newColumnDefinition.setTableName(tableName);

      try {
         aq.modifyColumn(newColumnDefinition.getColumnName(), newColumnDefinition);
      } catch (Exception var7) {
         throw new IllegalArgumentException(var7);
      }

      boolean isExecutable = RelationalAPI.getInstance().getDBAdapter().isColumnModified(oldColumnDefinition, newColumnDefinition, attributeNames);
      aq.setIsExecutable(isExecutable);
      return aq;
   }

   private void constructATQsForModifyColumn(String tableName, ColumnDefinition oldCD, ColumnDefinition newCD, String type, String ignore) {
      List<String> attributes = new ArrayList<>();
      AlterTableQuery aq = null;
      AlterTableQuery aq2 = null;
      if (type.equalsIgnoreCase("defaultValue")) {
         attributes.add("default-value");
      } else if (type.equalsIgnoreCase("maxsize")) {
         attributes.add("max-size");
      } else if (type.equalsIgnoreCase("both")) {
         attributes.add("default-value");
         attributes.add("max-size");
      }

      if (ignore != null && ignore.equals("ignoreInstall")) {
         this.installQueries.add(aq);
      } else {
         OUT.log(
            Level.INFO, "processing MODIFY_COLUMN query for column [ {0}.{1} ] modified in {2}", new Object[]{tableName, newCD.getColumnName(), attributes}
         );
         aq = this.getATQforModifyColumn(tableName, oldCD, newCD, attributes);
         this.installQueries.add(aq);
      }

      if (ignore != null && ignore.equals("ignoreRevert")) {
         this.revertQueries.add(aq2);
      } else {
         aq2 = this.getATQforModifyColumn(tableName, newCD, oldCD, attributes);
         this.revertQueries.add(aq2);
      }

      if ((oldCD.getDataType().equals("CHAR") || oldCD.getDataType().equals("NCHAR") || oldCD.getDataType().equals("DECIMAL")) && this.ignoreMaxSizeReduction) {
         if (this.operationType == DDChangeListener.MigrationType.INSTALL && aq2 != null) {
            AlterOperation ao = aq2.getAlterOperations().get(0);
            ao.ignoreMaxSizeReduction();
         } else if (aq != null) {
            AlterOperation ao = aq.getAlterOperations().get(0);
            ao.ignoreMaxSizeReduction();
         }
      }
   }

   private void writeToFile() throws Exception {
      OutputStream out = null;

      try {
         File file = new File(new File(this.oldExtendedDDPath) + File.separator + "ExtendedDD_old.atr");
         if (!file.exists()) {
            File parent = file.getParentFile();
            parent.mkdirs();
         }

         for (String b : this.newlyAddedKeys) {
            out = new FileOutputStream(file, true);
            out.write((b + "\n").getBytes());
         }
      } catch (Exception var8) {
         OUT.severe("Exception while adding newly added enries to extendedDD_old.atr in PPM");
         var8.printStackTrace();
         throw var8;
      } finally {
         out.close();
      }
   }
}
