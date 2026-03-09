package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import java.util.List;
import java.util.Map;

public class CreateTableLike {
   private String tableName;
   private String tableToBeCloned;
   private TableDefinition mainTableDef;
   private SelectQuery selectQuery;
   private boolean cloneContraintWithName = true;
   private boolean regenerateCloneeDef = true;
   private TableDefinition cloneTableDefinition;
   private Map<String, ArchiveTable> relatedTableNameVsArchiveTable = null;
   private ArchiveTable arcTable;

   public CreateTableLike(
      String existingTableName, SelectQuery query, Map<String, ArchiveTable> tableNameVsArchiveTable, boolean cloneContraintWithExistingName
   ) throws Exception {
      this.relatedTableNameVsArchiveTable = tableNameVsArchiveTable;
      this.arcTable = this.relatedTableNameVsArchiveTable.get(existingTableName);
      this.tableName = this.arcTable.getInvisibleTableName();
      this.tableToBeCloned = this.arcTable.getTableName();
      this.mainTableDef = MetaDataUtil.getTableDefinitionByName(this.tableToBeCloned);
      this.selectQuery = query;
      this.cloneContraintWithName = cloneContraintWithExistingName;
      this.cloneNewTableDefinition(this.cloneContraintWithName);
      this.regenerateCloneeDef = false;
   }

   public void setAlternativeNamesForAllConstraints(boolean setAlternativeNames) {
      this.regenerateCloneeDef = this.cloneContraintWithName != setAlternativeNames;
      this.cloneContraintWithName = setAlternativeNames;
   }

   public String getTableName() {
      return this.tableName;
   }

   public String getTableNameToBeCloned() {
      return this.tableToBeCloned;
   }

   public TableDefinition getTableDefinition() {
      return this.mainTableDef;
   }

   public boolean isCloneConstraintWithActualName() {
      return this.cloneContraintWithName;
   }

   public void setSelectQuery(SelectQuery sQuery) {
      this.selectQuery = sQuery;
   }

   public SelectQuery getSelectQuery() {
      return this.selectQuery;
   }

   private void cloneNewTableDefinition(boolean copyConstraintsNamesToo) throws CloneNotSupportedException, QueryConstructionException {
      this.mainTableDef.setArchivalTable(true);
      TableDefinition newTableDef = (TableDefinition)this.mainTableDef.clone();
      if (newTableDef == null) {
         throw new QueryConstructionException("Table definition cannot be null");
      } else {
         ArchiveTable newTable = this.relatedTableNameVsArchiveTable.get(newTableDef.getTableName());
         if (newTable != null) {
            newTableDef.setTableName(newTable.getInvisibleTableName());
         }

         PrimaryKeyDefinition pkDef = newTableDef.getPrimaryKey();
         if (!copyConstraintsNamesToo) {
            String oldPKName = pkDef.getName();
            pkDef.setName(this.getNewConstraintName(oldPKName));
         }

         List<ForeignKeyDefinition> fkList = newTableDef.getForeignKeyList();
         if (fkList != null) {
            for (ForeignKeyDefinition fkDef : fkList) {
               if (!copyConstraintsNamesToo) {
                  String oldFKName = fkDef.getName();
                  fkDef.setName(this.getNewConstraintName(oldFKName));
               }

               ArchiveTable masterTable = this.relatedTableNameVsArchiveTable.get(fkDef.getMasterTableName());
               if (masterTable != null) {
                  fkDef.setMasterTableName(masterTable.getInvisibleTableName());
               }
            }
         }

         List<UniqueKeyDefinition> ukList = newTableDef.getUniqueKeys();
         if (ukList != null) {
            for (UniqueKeyDefinition ukDef : ukList) {
               if (!copyConstraintsNamesToo) {
                  String oldUKName = ukDef.getName();
                  ukDef.setName(this.getNewConstraintName(oldUKName));
               }
            }
         }

         List<IndexDefinition> idxDefList = newTableDef.getIndexes();
         if (idxDefList != null) {
            for (IndexDefinition idxDef : idxDefList) {
               if (!copyConstraintsNamesToo) {
                  String oldIdxName = idxDef.getName();
                  idxDef.setName(this.getNewConstraintName(oldIdxName));
               }
            }
         }

         this.setCloneTableDefinition(newTableDef);
      }
   }

   private String getNewConstraintName(String constraintName) {
      return "_" + constraintName;
   }

   public TableDefinition getCloneTableDefinition() throws Exception {
      if (!this.regenerateCloneeDef) {
         this.cloneNewTableDefinition(this.cloneContraintWithName);
      }

      return this.cloneTableDefinition;
   }

   private void setCloneTableDefinition(TableDefinition cloneTableDefinition) {
      this.cloneTableDefinition = cloneTableDefinition;
   }

   public ArchiveTable getArchiveTable() {
      return this.arcTable;
   }
}
