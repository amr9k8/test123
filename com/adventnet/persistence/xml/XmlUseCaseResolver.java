package com.adventnet.persistence.xml;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

class XmlUseCaseResolver {
   private List tableNames;
   private static final String CLASS_NAME = XmlUseCaseResolver.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);
   private boolean swap_parent_child;

   XmlUseCaseResolver(List tableNames, boolean swap_parent_child) {
      this.tableNames = tableNames;
      this.swap_parent_child = swap_parent_child;
   }

   ParentChildrenMap resolveUseCase(ParentChildrenMap pcm) throws MetaDataException {
      String tableName = pcm.getElementName();
      TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
      List fkList = tableDef.getForeignKeyList();
      if (fkList == null) {
         LOGGER.log(Level.FINEST, "{0} has no foreign key.", tableName);
         pcm.setUseCaseType(1);
         return pcm;
      } else {
         int size = fkList.size();
         if (size == 1) {
            LOGGER.log(Level.FINEST, "{0} has one foreign key.", tableName);
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkList.get(0);
            if (!this.tableNames.contains(fkDef.getMasterTableName())) {
               LOGGER.log(Level.FINEST, "{0}'s parent does not present in the specified table list:{1}", new Object[]{tableName, this.tableNames});
               pcm.setUseCaseType(1);
               return pcm;
            } else {
               return this.handleSingleFK(tableDef, fkDef, pcm);
            }
         } else {
            return this.handleMultipleFKs(tableDef, fkList, pcm);
         }
      }
   }

   ParentChildrenMap handleSingleFK(TableDefinition tableDef, ForeignKeyDefinition fkDef, ParentChildrenMap pcm) throws MetaDataException {
      String tableName = tableDef.getTableName();
      if (fkDef.getMasterTableName().equals(tableName)) {
         pcm.setUseCaseType(1);
         return pcm;
      } else {
         PrimaryKeyDefinition pkDef = tableDef.getPrimaryKey();
         List pkColumns = pkDef.getColumnList();
         List fkColumns = new ArrayList();
         List fkColumnDefs = fkDef.getForeignKeyColumns();

         for (ForeignKeyColumnDefinition fkColumnDef : fkColumnDefs) {
            fkColumns.add(fkColumnDef.getLocalColumnDefinition().getColumnName());
         }

         if (pkColumns.equals(fkColumns)) {
            if (!fkDef.isBidirectional()) {
               pcm.setUseCaseType(2);
               pcm.addParentElementName(fkDef.getMasterTableName());
               pcm.setMasterTableName(fkDef.getMasterTableName());
               return pcm;
            } else {
               LOGGER.log(Level.FINEST, "{0} is Single FK - Complete PK, BDFK.", tableName);
               if (!this.hasMoreThanOneChild(fkDef.getMasterTableName()) && this.swap_parent_child) {
                  pcm.setUseCaseType(3);
               } else {
                  pcm.setUseCaseType(2);
               }

               pcm.addParentElementName(fkDef.getMasterTableName());
               pcm.setMasterTableName(fkDef.getMasterTableName());
               pcm.setBdfk(true);
               return pcm;
            }
         } else if (this.hasPartialPKAsFK(pkColumns, fkColumns)) {
            return this.groupElements(tableName, fkDef.getMasterTableName(), pcm);
         } else {
            pcm.setSingleFKNonPK(true);
            if (this.isUniqueFK(fkColumnDefs)) {
               pcm.setUseCaseType(2);
               pcm.addParentElementName(fkDef.getMasterTableName());
               pcm.setMasterTableName(fkDef.getMasterTableName());
               return pcm;
            } else {
               return this.groupElements(tableName, fkDef.getMasterTableName(), pcm);
            }
         }
      }
   }

   boolean hasPartialPKAsFK(List pkColumns, List fkColumns) {
      for (String fkColumnName : fkColumns) {
         if (!pkColumns.contains(fkColumnName)) {
            return false;
         }
      }

      return true;
   }

   ParentChildrenMap groupElements(String tableName, String parentTableName, ParentChildrenMap pcm) {
      String suffix = "List";
      if (tableName.endsWith(suffix)) {
         suffix = "s";
      }

      String groupingTagName = tableName + suffix;
      pcm.setUseCaseType(2);
      pcm.addParentElementName(parentTableName);
      pcm.setMasterTableName(parentTableName);
      return pcm;
   }

   boolean isUniqueFK(List fkColumnDefs) throws MetaDataException {
      if (fkColumnDefs.size() != 1) {
         return false;
      } else {
         ForeignKeyColumnDefinition fkColumnDef = (ForeignKeyColumnDefinition)fkColumnDefs.get(0);
         ColumnDefinition colDef = fkColumnDef.getLocalColumnDefinition();
         return colDef.isUnique();
      }
   }

   ParentChildrenMap handleMultipleFKs(TableDefinition tableDef, List fkList, ParentChildrenMap pcm) throws MetaDataException {
      String tableName = tableDef.getTableName();
      PrimaryKeyDefinition pkDef = tableDef.getPrimaryKey();
      List pkColumns = pkDef.getColumnList();
      Iterator fkDefIterator = fkList.iterator();
      boolean isMultipleFK_CompletePK = false;
      boolean isMultipleFK_PartialPK = false;
      boolean isBDFK = false;
      String masterTableName = null;

      while (fkDefIterator.hasNext()) {
         ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkDefIterator.next();
         LOGGER.log(Level.FINEST, "fkDef.getMasterTableName():{0}", fkDef.getMasterTableName());
         LOGGER.log(Level.FINEST, "start of loop masterTableName:{0}", masterTableName);
         if (!fkDef.getMasterTableName().equals(tableName)) {
            List fkColumns = new ArrayList();

            for (ForeignKeyColumnDefinition fkColumnDef : fkDef.getForeignKeyColumns()) {
               fkColumns.add(fkColumnDef.getLocalColumnDefinition().getColumnName());
            }

            if (!isMultipleFK_CompletePK) {
               isMultipleFK_CompletePK = pkColumns.equals(fkColumns);
               isBDFK = fkDef.isBidirectional();
               if (isMultipleFK_CompletePK) {
                  masterTableName = fkDef.getMasterTableName();
               }
            } else if (pkColumns.equals(fkColumns)) {
               isMultipleFK_CompletePK = false;
               masterTableName = null;
               break;
            }

            LOGGER.log(Level.FINEST, "PKColumns:{0}", pkColumns);
            LOGGER.log(Level.FINEST, "FKColumns:{0}", fkColumns);
            if (!isMultipleFK_PartialPK) {
               isMultipleFK_PartialPK = this.hasPartialPKAsFK(pkColumns, fkColumns);
               LOGGER.log(Level.FINEST, "isMultipleFK_PartialPK:{0}", isMultipleFK_PartialPK);
               if (isMultipleFK_PartialPK) {
                  masterTableName = fkDef.getMasterTableName();
               }
            } else if (this.hasPartialPKAsFK(pkColumns, fkColumns)) {
               break;
            }
         }
      }

      if (!isMultipleFK_CompletePK) {
         if (isMultipleFK_PartialPK) {
            if (!this.tableNames.contains(masterTableName)) {
               pcm.setUseCaseType(1);
               return pcm;
            } else {
               LOGGER.log(Level.FINEST, "{0} is Multiple FK - Partial PK", tableName);
               LOGGER.log(Level.FINEST, "masterTableName:{0}", masterTableName);
               return this.groupElements(tableName, masterTableName, pcm);
            }
         } else {
            pcm.setUseCaseType(1);
            return pcm;
         }
      } else if (!this.tableNames.contains(masterTableName)) {
         pcm.setUseCaseType(1);
         return pcm;
      } else if (!isBDFK) {
         LOGGER.log(Level.FINEST, "{0} is Multiple FK - Complete PK, non BDFK", tableName);
         pcm.setUseCaseType(2);
         pcm.addParentElementName(masterTableName);
         pcm.setMasterTableName(masterTableName);
         return pcm;
      } else {
         LOGGER.log(Level.FINEST, "{0} is Multiple FK - Complete PK, BDFK", tableName);
         if (!this.hasMoreThanOneChild(masterTableName) && this.swap_parent_child) {
            pcm.setUseCaseType(3);
         } else {
            pcm.setUseCaseType(2);
         }

         pcm.addParentElementName(masterTableName);
         pcm.setMasterTableName(masterTableName);
         pcm.setBdfk(true);
         return pcm;
      }
   }

   private boolean hasMoreThanOneChild(String tableName) {
      try {
         List fkDefs = MetaDataUtil.getReferringForeignKeyDefinitions(tableName);
         Iterator fkIterator = fkDefs.iterator();
         int count = 0;

         while (fkIterator.hasNext()) {
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)fkIterator.next();
            if (fkDef.isBidirectional()) {
               String childTableName = fkDef.getSlaveTableName();
               if (this.tableNames.contains(childTableName)) {
                  count++;
               }
            }
         }

         return count > 1;
      } catch (Exception var7) {
         var7.printStackTrace();
         return true;
      }
   }
}
