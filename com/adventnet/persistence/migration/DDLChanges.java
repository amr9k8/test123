package com.adventnet.persistence.migration;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ElementTransformer;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.zoho.dddiff.AddedElement;
import com.zoho.dddiff.DataDictionaryDiff;
import com.zoho.dddiff.DeletedElement;
import com.zoho.dddiff.ModifiedElement;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;

public class DDLChanges {
   private static final Logger OUT = Logger.getLogger(DDLChanges.class.getName());
   private List[] installQueries = new List[17];
   private List[] revertQueries = new List[17];
   private DataDictionaryDiff ddDiff = null;
   private boolean ignoreMaxSizeReduction = false;
   private DDLChanges.DDLOperationType operationType = DDLChanges.DDLOperationType.INSTALL;

   DDLChanges(DataDictionaryDiff diff) {
      this.ddDiff = diff;
   }

   void ignoreMaxSizeReduction() {
      this.ignoreMaxSizeReduction = true;
   }

   void setOperationType(DDLChanges.DDLOperationType operationType) {
      this.operationType = operationType;
   }

   List[] getQueries(DDLChanges.DDLOperationType type) {
      return type == DDLChanges.DDLOperationType.INSTALL ? this.installQueries : this.revertQueries;
   }

   public List<AlterTableQuery> getDroppedForeignKeys(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.DROP_FK.ordinal()];
   }

   public List<AlterTableQuery> getDroppedUniqueKeys(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.DROP_UK.ordinal()];
   }

   public List<AlterTableQuery> getDroppedPrimaryKeys(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.DROP_PK.ordinal()];
   }

   public List<AlterTableQuery> getDroppedIndexes(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.DROP_IDX.ordinal()];
   }

   public List<AlterTableQuery> getAddedColumns(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.ADD_COLUMN.ordinal()];
   }

   public List<AlterTableQuery> getModifiedColumns(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()];
   }

   public List<AlterTableQuery> getModifiedPrimaryKeys(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.MODIFY_PK.ordinal()];
   }

   public List<AlterTableQuery> getAddedIndexes(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.ADD_IDX.ordinal()];
   }

   public List<AlterTableQuery> getAddedPrimaryKeys(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.ADD_PK.ordinal()];
   }

   public List<AlterTableQuery> getAddedUniqueKeys(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.ADD_UK.ordinal()];
   }

   public List<TableDefinition> getCreatedTables(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.CREATE_TABLE.ordinal()];
   }

   public List<AlterTableQuery> getModifiedForeignKeys(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.MODIFY_FK.ordinal()];
   }

   public List<AlterTableQuery> getAddedForeignKeys(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.ADD_FK.ordinal()];
   }

   public List<String> getDroppedTableNames(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.DROP_TABLE.ordinal()];
   }

   public List<AlterTableQuery> getDroppedColumns(DDLChanges.DDLOperationType operation) {
      return this.getQueries(operation)[DDLChanges.DDLOperation.DROP_COLUMN.ordinal()];
   }

   private void initArray(List[] listArray) {
      listArray[DDLChanges.DDLOperation.MODIFY_DD.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.DROP_FK.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.DROP_UK.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.DROP_PK.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.DROP_IDX.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.ADD_COLUMN.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.MODIFY_PK.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.ADD_IDX.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.ADD_PK.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.ADD_UK.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.CREATE_TABLE.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.MODIFY_TABLE.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.MODIFY_FK.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.ADD_FK.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.DROP_TABLE.ordinal()] = new ArrayList();
      listArray[DDLChanges.DDLOperation.DROP_COLUMN.ordinal()] = new ArrayList();
   }

   void generateDDLQueries() {
      this.initArray(this.installQueries);
      this.initArray(this.revertQueries);
      List<DeletedElement> droppedFKs = this.ddDiff.getDroppedForeignKeys();
      List<AddedElement> addedFKs = this.ddDiff.getNewForeignKeys();
      List<ModifiedElement> modifiedFK = this.ddDiff.getModifiedForeignKeys();
      List<DeletedElement> droppedUKs = this.ddDiff.getDroppedUniquesKeys();
      List<AddedElement> addedUKs = this.ddDiff.getNewUniqueKeys();
      List<ModifiedElement> modifiedUKs = this.ddDiff.getModifiedUniqueKeys();
      List<DeletedElement> droppedIDXs = this.ddDiff.getDroppedIndexes();
      List<AddedElement> addedIdxs = this.ddDiff.getNewIndexes();
      List<ModifiedElement> modifiedIdxs = this.ddDiff.getModifiedIndexes();
      List<ModifiedElement> modifiedPKs = this.ddDiff.getModifiedPrimaryKeys();
      List<AddedElement> addedColumns = this.ddDiff.getNewColumns();
      List<DeletedElement> droppedColumns = this.ddDiff.getDroppedColumns();
      List<ModifiedElement> modifiedColumns = this.ddDiff.getModifiedColumns();
      List<AddedElement> addedTables = this.ddDiff.getNewTables();
      List<DeletedElement> droppedTables = this.ddDiff.getDroppedTables();
      List<ModifiedElement> modifiedDDs = this.ddDiff.getModifiedDDs();
      List<ModifiedElement> modifiedTables = this.ddDiff.getModifiedTables();
      if (!modifiedDDs.isEmpty()) {
         for (ModifiedElement modify : modifiedDDs) {
            String ddName = modify.getDDName();
            UpdateQuery uq = new UpdateQueryImpl("SB_Applications");
            UpdateQuery uq2 = new UpdateQueryImpl("SB_Applications");
            Criteria cri = new Criteria(Column.getColumn("SB_Applications", "APPL_NAME"), ddName, 0);
            uq.setCriteria(cri);
            uq2.setCriteria(cri);
            List<String> changedAttributes = modify.getChangedAttributes();

            for (int i = 0; i < changedAttributes.size(); i++) {
               String attributeName = changedAttributes.get(i);
               if (attributeName.equals("description")) {
                  String oldDesc = this.getDescriptionForDD(modify.getOldElementForChangedAttribute(attributeName));
                  String newDesc = this.getDescriptionForDD(modify.getNewElementForChangedAttribute(attributeName));
                  uq.setUpdateColumn("APPL_DESC", newDesc);
                  uq2.setUpdateColumn("APPL_DESC", oldDesc);
               } else if (attributeName.equals("template-meta-handler")) {
                  String oldHandler = modify.getOldElementForChangedAttribute(attributeName).getAttribute("template-meta-handler");
                  String newHandler = modify.getNewElementForChangedAttribute(attributeName).getAttribute("template-meta-handler");
                  uq.setUpdateColumn("TEMPLATE_META_HANDLER", newHandler.isEmpty() ? null : newHandler);
                  uq2.setUpdateColumn("TEMPLATE_META_HANDLER", oldHandler.isEmpty() ? null : oldHandler);
               } else if (attributeName.equals("dc-type")) {
                  String oldDcType = modify.getOldElementForChangedAttribute(attributeName).getAttribute("dc-type");
                  String newDcType = modify.getNewElementForChangedAttribute(attributeName).getAttribute("dc-type");
                  uq.setUpdateColumn("DC_TYPE", newDcType.isEmpty() ? null : newDcType);
                  uq2.setUpdateColumn("DC_TYPE", oldDcType.isEmpty() ? null : oldDcType);
                  if (oldDcType != null && !oldDcType.equals("nodc") && (newDcType == null || newDcType.equals("nodc"))) {
                     try {
                        SelectQuery sq = new SelectQueryImpl(Table.getTable("TableDetails"));
                        sq.addSelectColumn(Column.getColumn(null, "*"));
                        Criteria jnCri = new Criteria(Column.getColumn("TableDetails", "APPL_ID"), Column.getColumn("SB_Applications", "APPL_ID"), 0);
                        sq.addJoin(new Join("TableDetails", "SB_Applications", jnCri, 1));
                        sq.setCriteria(cri.and(new Criteria(Column.getColumn("TableDetails", "DC_TYPE"), null, 0)));
                        DataObject dobj = DataAccess.get(sq);
                        Iterator tableEntries = dobj.getRows("TableDetails");

                        while (tableEntries.hasNext()) {
                           Row tableEntry = (Row)tableEntries.next();
                           String tableName = (String)tableEntry.get("TABLE_NAME");
                           TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
                           if (td.getDynamicColumnNames() != null && !td.getDynamicColumnNames().isEmpty()) {
                              boolean isTableLevelDcTypeChangeRequired = true;
                              if (!modifiedTables.isEmpty()) {
                                 for (ModifiedElement modifyTable : modifiedTables) {
                                    String tName = modifyTable.getTableName();
                                    if (tName.equals(td.getTableName()) && modifyTable.getChangedAttributes().contains("dc-type")) {
                                       OUT.log(
                                          Level.INFO,
                                          "Not setting dc-type as \""
                                             + newDcType
                                             + "\" for table \""
                                             + tName
                                             + "\", due to \""
                                             + ddName
                                             + "\" module's dc-type change.Because, table level dc-type got modified."
                                       );
                                       isTableLevelDcTypeChangeRequired = false;
                                       break;
                                    }
                                 }
                              }

                              if (isTableLevelDcTypeChangeRequired) {
                                 OUT.log(
                                    Level.INFO,
                                    "Going to set dc-type as \""
                                       + newDcType
                                       + "\" for table \""
                                       + td.getTableName()
                                       + "\", as \""
                                       + ddName
                                       + "\" module's dc-type is changed."
                                 );
                                 AlterTableQuery atq = this.getATQForModifyTablesDCType(td.getTableName(), newDcType);
                                 AlterTableQuery revertAtq = this.getATQForModifyTablesDCType(td.getTableName(), oldDcType);
                                 if (this.operationType == DDLChanges.DDLOperationType.INSTALL) {
                                    this.installQueries[DDLChanges.DDLOperation.MODIFY_TABLE.ordinal()].add(0, atq);
                                    this.revertQueries[DDLChanges.DDLOperation.MODIFY_TABLE.ordinal()].add(0, revertAtq);
                                 } else {
                                    this.installQueries[DDLChanges.DDLOperation.MODIFY_TABLE.ordinal()].add(0, atq);
                                    this.revertQueries[DDLChanges.DDLOperation.MODIFY_TABLE.ordinal()].add(0, revertAtq);
                                 }
                              }
                           }
                        }
                     } catch (Exception var72) {
                        throw new IllegalArgumentException("Exception Occured while using \"MetaDataUtil.getDataDictionary(ddName)\" method.", var72);
                     }
                  }
               }
            }

            this.installQueries[DDLChanges.DDLOperation.MODIFY_DD.ordinal()].add(uq);
            this.revertQueries[DDLChanges.DDLOperation.MODIFY_DD.ordinal()].add(uq2);
         }
      }

      if (!droppedFKs.isEmpty()) {
         for (DeletedElement drop : droppedFKs) {
            String tableName = drop.getTableName();
            AlterTableQuery aq = this.getATQforDropForeignKey(tableName, drop.getElement());
            AlterTableQuery aq2 = this.getATQforAddForeignKey(tableName, drop.getElement());
            this.installQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(aq);
            this.revertQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(aq2);
         }
      }

      if (!droppedUKs.isEmpty()) {
         for (DeletedElement drop : droppedUKs) {
            String tableName = drop.getTableName();
            TableDefinition oldTd = ElementTransformer.getTableDefinition((Element)drop.getElement().getParentNode().getParentNode());
            UniqueKeyDefinition oldUK = ElementTransformer.getUniqueKeyDefinition(drop.getElement());
            if (this.isUK_duplicate_of_PK_orAnotherUK_of_Table(oldTd, oldUK, false)) {
               OUT.log(
                  Level.INFO,
                  "Ignoring the delete Unique-key \"{0}\" query, as entry for UK is not there in meta-data cache(since earlier it is duplicate of either Primary-key or another Unique-key of table \"{1}\").",
                  new String[]{oldUK.getName(), tableName}
               );
            } else {
               AlterTableQuery aq = this.getATQforDropUniqueKey(tableName, oldUK);
               this.installQueries[DDLChanges.DDLOperation.DROP_UK.ordinal()].add(aq);
               AlterTableQuery aq2 = this.getATQforAddUniqueKey(tableName, oldUK);
               this.revertQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(aq2);
            }
         }
      }

      if (!droppedIDXs.isEmpty()) {
         for (DeletedElement dropx : droppedIDXs) {
            String tableName = dropx.getTableName();
            TableDefinition td = null;

            try {
               td = MetaDataUtil.getTableDefinitionByName(tableName);
            } catch (Exception var66) {
               throw new IllegalArgumentException("Exception got while getting TableDefinition from MetaData", var66);
            }

            if (td == null) {
               throw new IllegalArgumentException(
                  "TableDefinition for table '"
                     + tableName
                     + "', is missing in meta-data cache, while constructing delete_index query for '"
                     + dropx.getElement().getAttribute("name")
                     + "'."
               );
            }

            IndexDefinition id = ElementTransformer.getIndexDefinition(dropx.getElement(), td);
            if (td.getIndexDefinitionByName(id.getName()) == null) {
               OUT.log(Level.INFO, "Ignoring the drop index \"{0}\" query, since the index is not created.", new String[]{id.getName()});
            } else {
               AlterTableQuery aq = this.getATQforDropIndex(tableName, id.getName());
               this.installQueries[DDLChanges.DDLOperation.DROP_IDX.ordinal()].add(aq);
               AlterTableQuery aq2 = this.getATQforAddIndex(tableName, id);
               this.revertQueries[DDLChanges.DDLOperation.ADD_IDX.ordinal()].add(aq2);
            }
         }
      }

      if (!droppedTables.isEmpty()) {
         for (DeletedElement dropx : droppedTables) {
            TableDefinition td = ElementTransformer.getTableDefinition(dropx.getElement());
            String tableName = td.getTableName();

            for (ColumnDefinition cd : td.getColumnList()) {
               String maxValueInCustomUtil;
               try {
                  maxValueInCustomUtil = MetaDataUtil.getAttribute(tableName, cd.getColumnName(), "maxsize");
               } catch (MetaDataException var65) {
                  var65.printStackTrace();
                  throw new IllegalArgumentException(
                     "Exception occurred while getting custom attribute value of " + this.getKey(tableName, cd.getColumnName(), "maxsize") + " from metadata"
                  );
               }

               Integer oldExtendedMaxVal = ExtendedDDAggregator.isExtendedDDModified()
                  ? ExtendedDDAggregator.getOldExtendedMaxValue(tableName, cd.getColumnName())
                  : (maxValueInCustomUtil != null ? Integer.parseInt(maxValueInCustomUtil) : null);
               if (oldExtendedMaxVal != null) {
                  cd.setMaxLength(oldExtendedMaxVal);
               }

               String oldExtendedDefaultVal;
               try {
                  oldExtendedDefaultVal = ExtendedDDAggregator.isExtendedDDModified()
                     ? ExtendedDDAggregator.getOldExtendedDefaultValue(tableName, cd.getColumnName())
                     : MetaDataUtil.getAttribute(tableName, cd.getColumnName(), "defaultvalue");
               } catch (MetaDataException var64) {
                  var64.printStackTrace();
                  throw new IllegalArgumentException(
                     "Exception occurred while getting custom attribute value " + this.getKey(tableName, cd.getColumnName(), "defaultvalue") + " from metadata"
                  );
               }

               if (oldExtendedDefaultVal != null) {
                  try {
                     cd.setDefaultValue(oldExtendedDefaultVal);
                  } catch (MetaDataException var63) {
                     var63.printStackTrace();
                  }
               }
            }

            for (ForeignKeyDefinition fk : new ArrayList(td.getForeignKeyList())) {
               String fkName = fk.getName();
               this.installQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(this.getATQforDropForeignKey(tableName, fkName));
               this.revertQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(this.getATQforAddForeignKey(tableName, fk));
               td.removeForeignKey(fkName);
            }

            this.installQueries[DDLChanges.DDLOperation.DROP_TABLE.ordinal()].add(tableName);
            this.revertQueries[DDLChanges.DDLOperation.CREATE_TABLE.ordinal()].add(td);
         }
      }

      if (!addedColumns.isEmpty()) {
         for (AddedElement add : addedColumns) {
            String tableName = add.getTableName();
            ColumnDefinition col = ElementTransformer.getColumnDefinition(add.getElement());
            boolean needToModify = false;

            String maxValueInCustomUtilx;
            try {
               maxValueInCustomUtilx = MetaDataUtil.getAttribute(tableName, col.getColumnName(), "maxsize");
            } catch (MetaDataException var62) {
               var62.printStackTrace();
               throw new IllegalArgumentException(
                  "Exception occurred while getting custom attribute value " + this.getKey(tableName, col.getColumnName(), "maxsize") + " from metadata"
               );
            }

            Integer extendedMaxVal = ExtendedDDAggregator.isExtendedDDModified()
               ? ExtendedDDAggregator.getNewExtendedMaxValue(tableName, col.getColumnName())
               : (maxValueInCustomUtilx != null ? Integer.parseInt(maxValueInCustomUtilx) : null);
            if (extendedMaxVal != null) {
               col.setMaxLength(extendedMaxVal);
            }

            String extendedDefVal;
            try {
               extendedDefVal = ExtendedDDAggregator.isExtendedDDModified()
                  ? ExtendedDDAggregator.getNewExtendedDefaultValue(tableName, col.getColumnName())
                  : MetaDataUtil.getAttribute(tableName, col.getColumnName(), "defaultvalue");
            } catch (MetaDataException var61) {
               var61.printStackTrace();
               throw new IllegalArgumentException(
                  "Exception occurred while getting custom attribute value " + this.getKey(tableName, col.getColumnName(), "defaultvalue") + " from metadata"
               );
            }

            if (extendedDefVal != null) {
               try {
                  col.setDefaultValue(extendedDefVal);
               } catch (MetaDataException var60) {
                  var60.printStackTrace();
               }
            }

            if (!col.isNullable() && col.getDefaultValue() == null) {
               col.setNullable(true);
               needToModify = true;
            }

            if (col.isUnique()) {
               col.setUnique(false);
               AlterTableQuery atq = this.getATQforAddUniqueKey(tableName, col);
               this.installQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(atq);
            }

            AlterTableQuery aq = this.getATQforAddColumn(tableName, col);
            this.installQueries[DDLChanges.DDLOperation.ADD_COLUMN.ordinal()].add(aq);
            if (needToModify) {
               List<String> dummyList = new ArrayList<>();
               dummyList.add("nullable");
               ColumnDefinition cd = ElementTransformer.getColumnDefinition(add.getElement());
               if (extendedMaxVal != null) {
                  cd.setMaxLength(extendedMaxVal);
               }

               if (extendedDefVal != null) {
                  try {
                     cd.setDefaultValue(extendedDefVal);
                  } catch (MetaDataException var59) {
                     var59.printStackTrace();
                  }
               }

               cd.setUnique(false);
               AlterTableQuery atq = this.getATQforModifyColumn(tableName, cd, cd, dummyList);
               this.installQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(atq);
               AlterTableQuery atq2 = null;
               this.revertQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(atq2);
            }

            AlterTableQuery aq2 = this.getATQforDropColumn(tableName, add.getElement());
            this.revertQueries[DDLChanges.DDLOperation.DROP_COLUMN.ordinal()].add(aq2);
         }
      }

      if (!modifiedFK.isEmpty()) {
         for (ModifiedElement modify : modifiedFK) {
            ForeignKeyDefinition oldFK = ElementTransformer.getForeignKeyDefinition(modify.getOldElement());
            ForeignKeyDefinition newFK = ElementTransformer.getForeignKeyDefinition(modify.getNewElement());
            if (modify.getChangedAttributes().contains("isbidirectional") && oldFK.isBidirectional() == newFK.isBidirectional()) {
               modify.getChangedAttributes().remove("isbidirectional");
            }

            if (!modify.getChangedAttributes().isEmpty()) {
               OUT.log(
                  Level.INFO,
                  "processing MODIFY_FK query for constraint {0}.{1} modified in {2}",
                  new Object[]{modify.getTableName(), oldFK.getName(), modify.getChangedAttributes()}
               );
               if (!modify.getChangedAttributes().contains("fk-local-column")
                  && !modify.getChangedAttributes().contains("fk-reference-column")
                  && !modify.getChangedAttributes().contains("reference-table-name")) {
                  AlterTableQuery[] aqs = this.getATQforModifyForeignKey(modify);
                  this.installQueries[DDLChanges.DDLOperation.MODIFY_FK.ordinal()].add(aqs[0]);
                  this.revertQueries[DDLChanges.DDLOperation.MODIFY_FK.ordinal()].add(aqs[1]);
               } else {
                  String tableName = modify.getTableName();
                  this.installQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(this.getATQforDropForeignKey(tableName, modify.getOldElement()));
                  this.installQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(this.getATQforAddForeignKey(tableName, modify.getNewElement()));
                  this.revertQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(this.getATQforAddForeignKey(tableName, modify.getOldElement()));
                  this.revertQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(this.getATQforDropForeignKey(tableName, modify.getNewElement()));
               }
            }
         }
      }

      if (!modifiedColumns.isEmpty()) {
         for (ModifiedElement modify : modifiedColumns) {
            String tableName = modify.getTableName();
            ColumnDefinition oldCD = ElementTransformer.getColumnDefinition(modify.getOldElement());
            ColumnDefinition newCD = ElementTransformer.getColumnDefinition(modify.getNewElement());
            String key = tableName + "." + newCD.getColumnName() + ".maxsize";

            String maxValueInCustomUtilxx;
            try {
               maxValueInCustomUtilxx = MetaDataUtil.getAttribute(tableName, newCD.getColumnName(), "maxsize");
            } catch (MetaDataException var58) {
               var58.printStackTrace();
               throw new IllegalArgumentException(
                  "Exception occurred while getting custom attribute value " + this.getKey(tableName, newCD.getColumnName(), "maxsize") + " from metadata"
               );
            }

            Integer newExtendedMaxVal = ExtendedDDAggregator.isExtendedDDModified()
               ? ExtendedDDAggregator.getNewExtendedMaxValue(tableName, newCD.getColumnName())
               : (maxValueInCustomUtilxx != null ? Integer.parseInt(maxValueInCustomUtilxx) : null);
            Integer oldExtendedMaxValx = ExtendedDDAggregator.isExtendedDDModified()
               ? ExtendedDDAggregator.getOldExtendedMaxValue(tableName, newCD.getColumnName())
               : (maxValueInCustomUtilxx != null ? Integer.parseInt(maxValueInCustomUtilxx) : null);
            if (oldExtendedMaxValx != null) {
               oldCD.setMaxLength(oldExtendedMaxValx);
            }

            if (newExtendedMaxVal != null) {
               newCD.setMaxLength(newExtendedMaxVal);
            }

            if (this.operationType == DDLChanges.DDLOperationType.INSTALL
               && ExtendedDDAggregator.isExtendedDDModified()
               && oldExtendedMaxValx != null
               && newExtendedMaxVal == null) {
               ExtendedDDAggregator.setColsModifiedInDD("maxsize", key);
            }

            key = tableName + "." + newCD.getColumnName() + ".defaultvalue";

            String newExtendedDefVal;
            try {
               newExtendedDefVal = ExtendedDDAggregator.isExtendedDDModified()
                  ? ExtendedDDAggregator.getNewExtendedDefaultValue(tableName, newCD.getColumnName())
                  : MetaDataUtil.getAttribute(tableName, newCD.getColumnName(), "defaultvalue");
            } catch (MetaDataException var57) {
               var57.printStackTrace();
               throw new IllegalArgumentException(
                  "Exception occurred while getting custom attribute value " + this.getKey(tableName, newCD.getColumnName(), "defaultvalue") + " from metadata"
               );
            }

            if (newExtendedDefVal != null) {
               try {
                  newCD.setDefaultValue(newExtendedDefVal);
               } catch (MetaDataException var56) {
               }
            }

            String oldExtendedDefVal;
            try {
               oldExtendedDefVal = ExtendedDDAggregator.isExtendedDDModified()
                  ? ExtendedDDAggregator.getOldExtendedDefaultValue(tableName, newCD.getColumnName())
                  : MetaDataUtil.getAttribute(tableName, newCD.getColumnName(), "defaultvalue");
            } catch (MetaDataException var55) {
               var55.printStackTrace();
               throw new IllegalArgumentException(
                  "Exception occurred while getting custom attribute value " + this.getKey(tableName, newCD.getColumnName(), "defaultvalue") + " from metadata"
               );
            }

            if (oldExtendedDefVal != null) {
               try {
                  oldCD.setDefaultValue(oldExtendedDefVal);
               } catch (MetaDataException var54) {
               }
            }

            if (this.operationType == DDLChanges.DDLOperationType.INSTALL
               && ExtendedDDAggregator.isExtendedDDModified()
               && oldExtendedDefVal != null
               && newExtendedDefVal == null) {
               ExtendedDDAggregator.setColsModifiedInDD("defaultvalue", key);
            }

            if (modify.getChangedAttributes().contains("nullable") && oldCD.isNullable() == newCD.isNullable()) {
               modify.getChangedAttributes().remove("nullable");
            }

            if (modify.getChangedAttributes().contains("max-size") && oldCD.getMaxLength() == newCD.getMaxLength()) {
               modify.getChangedAttributes().remove("max-size");
            }

            if (modify.getChangedAttributes().contains("precision") && oldCD.getPrecision() == newCD.getPrecision()) {
               modify.getChangedAttributes().remove("precision");
            }

            if (modify.getChangedAttributes().contains("unique") && !oldCD.isUnique() && newCD.isUnique()) {
               for (AddedElement ae : addedUKs) {
                  UniqueKeyDefinition ukDef = ElementTransformer.getUniqueKeyDefinition(ae.getElement());
                  if (ukDef.getColumns().contains(oldCD.getColumnName()) && ukDef.getColumns().size() == 1 && ae.getTableName().equals(tableName)) {
                     modify.getChangedAttributes().remove("unique");
                     break;
                  }
               }
            }

            if (modify.getChangedAttributes().contains("unique")) {
               if (oldCD.isUnique() && !newCD.isUnique()) {
                  UniqueKeyDefinition ukDef = this.getMickeyUniqueKeyForColumn(tableName, newCD.getColumnName(), modify.getOldElement());
                  if (ukDef != null) {
                     AlterTableQuery atq1 = this.getATQforDropUniqueKey(tableName, ukDef);
                     this.installQueries[DDLChanges.DDLOperation.DROP_UK.ordinal()].add(atq1);
                     AlterTableQuery atq2 = this.getATQforAddUniqueKey(tableName, ukDef);
                     this.revertQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(atq2);
                  } else {
                     OUT.info("No Unique-key details were found in meta-data for \"" + tableName + "\".\"" + newCD.getColumnName() + "\" column.");
                  }
               } else if (!oldCD.isUnique() && newCD.isUnique()) {
                  TableDefinition newTd = ElementTransformer.getTableDefinition((Element)modify.getNewElement().getParentNode().getParentNode());
                  UniqueKeyDefinition newUK = new UniqueKeyDefinition();
                  newUK.addColumn(newCD.getColumnName());
                  newUK.setName("Temp_UK_Temp");
                  if (this.isUK_duplicate_of_PK_orAnotherUK_of_Table(newTd, newUK, true)) {
                     OUT.info(
                        "As the column \""
                           + tableName
                           + "\".\""
                           + newCD.getColumnName()
                           + "\" alone participates in Primary-key or another Uniuq-key of table, not creating new Unique-key for change in unique attribute."
                     );
                  } else {
                     AlterTableQuery atq = this.getATQforAddUniqueKey(tableName, newCD);
                     this.installQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(atq);
                  }
               }

               oldCD.setUnique(false);
               newCD.setUnique(false);
               modify.getChangedAttributes().remove("unique");
            }

            if (!modify.getChangedAttributes().isEmpty()) {
               TableDefinition td = null;
               String columnName = oldCD.getColumnName();

               try {
                  OUT.log(
                     Level.INFO,
                     "Getting TableDefintion for table "
                        + tableName
                        + ", to get column's dependent foreign-keys to drop and add while modifying column "
                        + columnName
                        + " and to set isKey() value in modified columnDefinition."
                  );
                  td = MetaDataUtil.getTableDefinitionByName(tableName);
                  if (td == null) {
                     throw new IllegalArgumentException(
                        "TableDefinition for table '"
                           + tableName
                           + "', is missing in meta-data cache, while constructing modify_column query for '"
                           + columnName
                           + "'."
                     );
                  }

                  ColumnDefinition cacheCD = td.getColumnDefinitionByName(columnName);
                  if (cacheCD == null) {
                     throw new IllegalArgumentException(
                        "ColumnDefinition for column '"
                           + tableName
                           + "'.'"
                           + columnName
                           + "', is missing in meta-data cache, while constructing modify_column query."
                     );
                  }

                  if (cacheCD.isKey()) {
                     oldCD.setNullable(false);
                  }

                  TableDefinition newTd = ElementTransformer.getTableDefinition((Element)modify.getNewElement().getParentNode().getParentNode());
                  if (newTd.getColumnDefinitionByName(columnName).isKey()) {
                     newCD.setNullable(false);
                  }
               } catch (MetaDataException var71) {
                  throw new IllegalArgumentException("Exception Occured while using \"MetaDataUtil.getTableDefinitionByName(tableName)\" method.", var71);
               }

               OUT.log(
                  Level.INFO,
                  "processing MODIFY_COLUMN query for column {0}.{1} modified in {2}",
                  new Object[]{tableName, oldCD.getColumnName(), modify.getChangedAttributes()}
               );
               AlterTableQuery aq = this.getATQforModifyColumn(tableName, oldCD, newCD, modify.getChangedAttributes());
               this.installQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(aq);
               AlterTableQuery aq2 = this.getATQforModifyColumn(tableName, newCD, oldCD, modify.getChangedAttributes());
               this.revertQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(aq2);
               if (!modify.getChangedAttributes().contains("data-type")
                  && (oldCD.getDataType().equals("CHAR") || oldCD.getDataType().equals("NCHAR") || oldCD.getDataType().equals("DECIMAL"))
                  && modify.getChangedAttributes().contains("max-size")
                  && this.ignoreMaxSizeReduction) {
                  if (this.operationType == DDLChanges.DDLOperationType.INSTALL) {
                     AlterOperation ao = aq2.getAlterOperations().get(0);
                     ao.ignoreMaxSizeReduction();
                  } else {
                     AlterOperation ao = aq.getAlterOperations().get(0);
                     ao.ignoreMaxSizeReduction();
                  }
               }

               if (aq.isExecutable()) {
                  try {
                     for (ForeignKeyDefinition fkDef : MetaDataUtil.getReferringForeignKeyDefinitions(tableName, columnName)) {
                        this.dropAndreCreateFK(fkDef);
                     }
                  } catch (MetaDataException var70) {
                     throw new IllegalArgumentException(
                        "Exception Occured while using \"MetaDataUtil.getReferringForeignKeyDefinitions(tableName, columnName)\" method.", var70
                     );
                  }

                  for (ForeignKeyDefinition fk : td.getForeignKeyList()) {
                     if (fk.childColumnNames().contains(columnName)) {
                        this.dropAndreCreateFK(fk);
                     }
                  }
               }
            }
         }
      }

      if (!modifiedIdxs.isEmpty()) {
         for (ModifiedElement modify : modifiedIdxs) {
            boolean needToDrop = true;
            boolean needToAdd = true;
            String tableName = modify.getTableName();
            TableDefinition td = null;

            try {
               td = MetaDataUtil.getTableDefinitionByName(tableName);
            } catch (Exception var53) {
               throw new IllegalArgumentException("Exception got while getting TableDefinition from MetaData", var53);
            }

            if (td == null) {
               throw new IllegalArgumentException(
                  "TableDefinition for table '"
                     + tableName
                     + "', is missing in meta-data cache, while constructing modify_index query for '"
                     + modify.getOldElement().getAttribute("name")
                     + "'."
               );
            }

            IndexDefinition oldIdx = ElementTransformer.getIndexDefinition(modify.getOldElement(), td);
            TableDefinition newTd = ElementTransformer.getTableDefinition((Element)modify.getNewElement().getParentNode().getParentNode());
            IndexDefinition newIdx = ElementTransformer.getIndexDefinition(modify.getNewElement(), newTd);
            if (RelationalAPI.getInstance().getDBAdapter().isIndexModified(oldIdx, newIdx, modify.getChangedAttributes())) {
               if (td.getIndexDefinitionByName(oldIdx.getName()) == null) {
                  OUT.log(Level.INFO, "Ignoring the drop index \"{0}\" query, since the index is not created.", new String[]{oldIdx.getName()});
                  needToDrop = false;
               }

               if (this.isIndex_Duplicate_Of_OtherConstraint(newTd, newIdx)) {
                  needToAdd = false;
               }

               if (needToAdd) {
                  AlterTableQuery aqx = this.getATQforAddIndex(tableName, newIdx);
                  this.installQueries[DDLChanges.DDLOperation.ADD_IDX.ordinal()].add(aqx);
                  AlterTableQuery aq2x = this.getATQforDropIndex(tableName, newIdx.getName());
                  this.revertQueries[DDLChanges.DDLOperation.DROP_IDX.ordinal()].add(aq2x);
               }

               if (needToDrop) {
                  AlterTableQuery aqx = this.getATQforDropIndex(tableName, oldIdx.getName());
                  this.installQueries[DDLChanges.DDLOperation.DROP_IDX.ordinal()].add(aqx);
                  AlterTableQuery aq2x = this.getATQforAddIndex(tableName, oldIdx);
                  this.revertQueries[DDLChanges.DDLOperation.ADD_IDX.ordinal()].add(aq2x);
               }
            }
         }
      }

      if (!modifiedPKs.isEmpty()) {
         for (ModifiedElement modify : modifiedPKs) {
            String tableName = modify.getTableName();
            if (modify.getChangedAttributes().contains("primary-key-column")) {
               PrimaryKeyDefinition oldPK = ElementTransformer.getPrimaryKeyDefinition(modify.getOldElement());
               PrimaryKeyDefinition newPK = ElementTransformer.getPrimaryKeyDefinition(modify.getNewElement());
               AlterTableQuery aq1 = this.getATQforDropPrimaryKey(tableName, oldPK.getName());
               AlterTableQuery aq2x = this.getATQforAddPrimaryKey(tableName, newPK);
               this.installQueries[DDLChanges.DDLOperation.DROP_PK.ordinal()].add(aq1);
               this.installQueries[DDLChanges.DDLOperation.ADD_PK.ordinal()].add(aq2x);
               AlterTableQuery aq3 = this.getATQforDropPrimaryKey(tableName, newPK.getName());
               AlterTableQuery aq4 = this.getATQforAddPrimaryKey(tableName, oldPK);
               this.revertQueries[DDLChanges.DDLOperation.DROP_PK.ordinal()].add(aq3);
               this.revertQueries[DDLChanges.DDLOperation.ADD_PK.ordinal()].add(aq4);
               List<String> oldPKColumns = oldPK.getColumnList();
               List<String> newPKColumns = newPK.getColumnList();

               for (String columnName : oldPKColumns) {
                  if (!newPKColumns.contains(columnName)) {
                     TableDefinition newTd = ElementTransformer.getTableDefinition((Element)modify.getNewElement().getParentNode());
                     ColumnDefinition cdx = newTd.getColumnDefinitionByName(columnName);
                     TableDefinition oldTd = ElementTransformer.getTableDefinition((Element)modify.getOldElement().getParentNode());
                     ColumnDefinition oldColDef = oldTd.getColumnDefinitionByName(columnName);
                     if (cdx == null) {
                        cdx = oldColDef;
                     }

                     cdx.setUnique(false);
                     oldColDef.setUnique(false);
                     if (cdx.isNullable()) {
                        boolean isColumnAlreadyAddedForModification = false;

                        for (AlterTableQuery atq : this.getModifiedColumns(DDLChanges.DDLOperationType.INSTALL)) {
                           if (atq != null) {
                              ColumnDefinition colDef = (ColumnDefinition)atq.getAlterOperations().get(0).getAlterObject();
                              if (atq.getTableName().equals(tableName) && colDef.getColumnName().equals(columnName)) {
                                 isColumnAlreadyAddedForModification = true;
                                 break;
                              }
                           }
                        }

                        if (!isColumnAlreadyAddedForModification) {
                           OUT.log(
                              Level.INFO,
                              "processing MODIFY_COLUMN query for column {0}.{1} to drop not-null constraint, as column removed from PK.",
                              new Object[]{tableName, columnName}
                           );
                           List<String> modifiedAttributes = new ArrayList<>();
                           modifiedAttributes.add("nullable");
                           AlterTableQuery atq1 = null;
                           if (newTd.getColumnDefinitionByName(columnName) != null) {
                              atq1 = this.getATQforModifyColumn(tableName, oldColDef, cdx, modifiedAttributes);
                           }

                           this.installQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(atq1);
                           oldColDef.setNullable(false);
                           AlterTableQuery atq2 = this.getATQforModifyColumn(tableName, cdx, oldColDef, modifiedAttributes);
                           this.revertQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(atq2);
                        }
                     }
                  }
               }

               Element oldTableElement = (Element)modify.getOldElement().getParentNode();
               Element newTableElement = (Element)modify.getNewElement().getParentNode();
               List<UniqueKeyDefinition> oldUKsDefinedInXML = this.getUniqueKeysOfTable(oldTableElement);
               List<UniqueKeyDefinition> newUKsDefinedInXML = this.getUniqueKeysOfTable(newTableElement);

               TableDefinition tdInCache;
               try {
                  tdInCache = MetaDataUtil.getTableDefinitionByName(tableName);
                  if (tdInCache == null) {
                     throw new IllegalArgumentException(
                        "TableDefinition for table '" + tableName + "', is missing in meta-data cache, while checking duplicate UK."
                     );
                  }
               } catch (MetaDataException var69) {
                  throw new IllegalArgumentException("Exception Occured while using \"MetaDataUtil.getTableDefinitionByName(tableName)\" method.", var69);
               }

               label1006:
               for (UniqueKeyDefinition oldxmlUK : oldUKsDefinedInXML) {
                  if (oldxmlUK.getColumns().equals(oldPKColumns)) {
                     boolean breakTheLoop = false;
                     Iterator var327 = newUKsDefinedInXML.iterator();

                     while (true) {
                        if (var327.hasNext()) {
                           UniqueKeyDefinition newxmlUK = (UniqueKeyDefinition)var327.next();
                           if (!oldxmlUK.getName().equals(newxmlUK.getName()) || !oldxmlUK.getColumns().equals(newxmlUK.getColumns())) {
                              continue;
                           }

                           UniqueKeyDefinition ukInCache = tdInCache.getUniqueKeyDefinitionByName(oldxmlUK.getName());
                           if (ukInCache == null) {
                              AlterTableQuery atq1 = this.getATQforAddUniqueKey(tableName, oldxmlUK);
                              this.installQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(atq1);
                              AlterTableQuery atq2 = this.getATQforDropUniqueKey(tableName, oldxmlUK);
                              this.revertQueries[DDLChanges.DDLOperation.DROP_UK.ordinal()].add(atq2);
                           }

                           breakTheLoop = true;
                        }

                        if (breakTheLoop) {
                           break label1006;
                        }
                        break;
                     }
                  }
               }

               for (UniqueKeyDefinition newXmlUK : newUKsDefinedInXML) {
                  if (newXmlUK.getColumns().equals(newPKColumns)) {
                     for (UniqueKeyDefinition oldXmlUK : oldUKsDefinedInXML) {
                        if (newXmlUK.getName().equals(oldXmlUK.getName()) && newXmlUK.getColumns().equals(oldXmlUK.getColumns())) {
                           UniqueKeyDefinition ukInCache = tdInCache.getUniqueKeyDefinitionByName(newXmlUK.getName());
                           if (ukInCache != null) {
                              if (!ukInCache.getColumns().equals(newXmlUK.getColumns())) {
                                 OUT.log(
                                    Level.SEVERE,
                                    "UK column(s) list for \"{0}\" constraint varies between meta-data cache [{1}] and the one defined in xml [{2}].",
                                    new Object[]{newXmlUK.getName(), ukInCache.getColumns(), newXmlUK.getColumns()}
                                 );
                              } else {
                                 AlterTableQuery atq1 = this.getATQforDropUniqueKey(tableName, newXmlUK);
                                 this.installQueries[DDLChanges.DDLOperation.DROP_UK.ordinal()].add(atq1);
                                 AlterTableQuery atq2 = this.getATQforAddUniqueKey(tableName, newXmlUK);
                                 this.revertQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(atq2);
                              }
                           }
                           break;
                        }
                     }
                  }
               }

               for (String columnNamex : newPKColumns) {
                  if (!oldPKColumns.contains(columnNamex)) {
                     TableDefinition newTdx = ElementTransformer.getTableDefinition((Element)modify.getNewElement().getParentNode());
                     ColumnDefinition cdxx = newTdx.getColumnDefinitionByName(columnNamex);
                     if (cdxx.isNullable()) {
                        boolean isColumnAlreadyAddedForModification = false;

                        for (AlterTableQuery atqx : this.getModifiedColumns(DDLChanges.DDLOperationType.INSTALL)) {
                           if (atqx != null) {
                              ColumnDefinition colDef = (ColumnDefinition)atqx.getAlterOperations().get(0).getAlterObject();
                              if (atqx.getTableName().equals(tableName) && colDef.getColumnName().equals(columnNamex)) {
                                 isColumnAlreadyAddedForModification = true;
                                 break;
                              }
                           }
                        }

                        if (!isColumnAlreadyAddedForModification) {
                           OUT.log(
                              Level.INFO,
                              "processing MODIFY_COLUMN query for column {0}.{1} to add not-null constraint, as column added to PK.",
                              new Object[]{tableName, columnNamex}
                           );
                           List<String> modifiedAttributes = new ArrayList<>();
                           modifiedAttributes.add("nullable");
                           TableDefinition oldTdx = ElementTransformer.getTableDefinition((Element)modify.getOldElement().getParentNode());
                           ColumnDefinition oldColDefx = oldTdx.getColumnDefinitionByName(columnNamex);
                           if (oldColDefx == null) {
                              oldColDefx = cdxx;
                           }

                           cdxx.setUnique(false);
                           oldColDefx.setUnique(false);
                           cdxx.setNullable(false);
                           AlterTableQuery atq1 = this.getATQforModifyColumn(tableName, oldColDefx, cdxx, modifiedAttributes);
                           this.installQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(atq1);
                           AlterTableQuery atq2 = null;
                           if (oldTdx.getColumnDefinitionByName(columnNamex) != null) {
                              atq2 = this.getATQforModifyColumn(tableName, cdxx, oldColDefx, modifiedAttributes);
                           }

                           this.revertQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(atq2);
                        }
                     }
                  }
               }
            } else {
               AlterTableQuery aqx = this.getATQforModifyPrimaryKey(tableName, modify.getOldElement(), modify.getNewElement());
               this.installQueries[DDLChanges.DDLOperation.MODIFY_PK.ordinal()].add(aqx);
               AlterTableQuery aq2x = this.getATQforModifyPrimaryKey(tableName, modify.getNewElement(), modify.getOldElement());
               this.revertQueries[DDLChanges.DDLOperation.MODIFY_PK.ordinal()].add(aq2x);
            }
         }
      }

      if (!modifiedUKs.isEmpty()) {
         for (ModifiedElement modifyx : modifiedUKs) {
            String tableName = modifyx.getTableName();
            TableDefinition oldTdxx = ElementTransformer.getTableDefinition((Element)modifyx.getOldElement().getParentNode().getParentNode());
            UniqueKeyDefinition oldUK = ElementTransformer.getUniqueKeyDefinition(modifyx.getOldElement());
            if (this.isUK_duplicate_of_PK_orAnotherUK_of_Table(oldTdxx, oldUK, false)) {
               OUT.log(
                  Level.INFO,
                  "Ignoring the delete Unique-key \"{0}\" query for change in unique-column list, as entry for UK is not there in meta-data cache(since earlier it is duplicate of either Primary-key or another Unique-key of table \"{1}\").",
                  new String[]{oldUK.getName(), tableName}
               );
            } else {
               AlterTableQuery atq1 = this.getATQforDropUniqueKey(tableName, oldUK);
               this.installQueries[DDLChanges.DDLOperation.DROP_UK.ordinal()].add(atq1);
               AlterTableQuery atq2 = this.getATQforAddUniqueKey(tableName, oldUK);
               this.revertQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(atq2);
            }

            TableDefinition newTdx = ElementTransformer.getTableDefinition((Element)modifyx.getNewElement().getParentNode().getParentNode());
            UniqueKeyDefinition newUK = ElementTransformer.getUniqueKeyDefinition(modifyx.getNewElement());
            if (this.isUK_duplicate_of_PK_orAnotherUK_of_Table(newTdx, newUK, true)) {
               OUT.log(
                  Level.INFO,
                  "Ignoring the add Unique-key \"{0}\" query for change in unique-column list, since it is duplicate of either Primary-key or another Unique-key of table \"{1}\".",
                  new String[]{newUK.getName(), tableName}
               );
            } else {
               AlterTableQuery atq3 = this.getATQforAddUniqueKey(tableName, newUK);
               this.installQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(atq3);
               AlterTableQuery atq4 = this.getATQforDropUniqueKey(tableName, newUK);
               this.revertQueries[DDLChanges.DDLOperation.DROP_UK.ordinal()].add(atq4);
            }
         }
      }

      if (!addedIdxs.isEmpty()) {
         for (AddedElement add : addedIdxs) {
            String tableNamex = add.getTableName();
            TableDefinition td = ElementTransformer.getTableDefinition((Element)add.getElement().getParentNode().getParentNode());
            IndexDefinition idx = ElementTransformer.getIndexDefinition(add.getElement(), td);
            if (this.isIndex_Duplicate_Of_OtherConstraint(td, idx)) {
               OUT.log(
                  Level.INFO, "Ignoring the add index \"{0}\" query, since other constraint is defined for same set of column.", new String[]{idx.getName()}
               );
            } else {
               AlterTableQuery aqx = this.getATQforAddIndex(tableNamex, idx);
               this.installQueries[DDLChanges.DDLOperation.ADD_IDX.ordinal()].add(aqx);
               AlterTableQuery aq2x = this.getATQforDropIndex(tableNamex, idx.getName());
               this.revertQueries[DDLChanges.DDLOperation.DROP_IDX.ordinal()].add(aq2x);
            }
         }
      }

      if (!addedUKs.isEmpty()) {
         for (AddedElement addx : addedUKs) {
            String tableNamex = addx.getTableName();
            TableDefinition newTdx = ElementTransformer.getTableDefinition((Element)addx.getElement().getParentNode().getParentNode());
            UniqueKeyDefinition newUK = ElementTransformer.getUniqueKeyDefinition(addx.getElement());
            if (this.isUK_duplicate_of_PK_orAnotherUK_of_Table(newTdx, newUK, true)) {
               OUT.log(
                  Level.INFO,
                  "Ignoring the add Unique-key \"{0}\" query, since it is duplicate of either Primary-key or another Unique-key of table \"{1}\".",
                  new String[]{newUK.getName(), tableNamex}
               );
            } else {
               AlterTableQuery aqx = this.getATQforAddUniqueKey(tableNamex, newUK);
               this.installQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(aqx);
               AlterTableQuery aq2x = this.getATQforDropUniqueKey(tableNamex, newUK);
               this.revertQueries[DDLChanges.DDLOperation.DROP_UK.ordinal()].add(aq2x);
            }
         }
      }

      if (!addedTables.isEmpty()) {
         for (AddedElement addxx : addedTables) {
            TableDefinition td = ElementTransformer.getTableDefinition(addxx.getElement());
            String tableNamex = td.getTableName();

            for (ColumnDefinition cdxx : td.getColumnList()) {
               String maxValueInCustomUtilxxx;
               try {
                  maxValueInCustomUtilxxx = MetaDataUtil.getAttribute(tableNamex, cdxx.getColumnName(), "maxsize");
               } catch (MetaDataException var52) {
                  var52.printStackTrace();
                  throw new IllegalArgumentException(
                     "Exception occurred while getting custom attribute value " + this.getKey(tableNamex, cdxx.getColumnName(), "maxsize") + " from metadata"
                  );
               }

               Integer extendedMaxValx = ExtendedDDAggregator.isExtendedDDModified()
                  ? ExtendedDDAggregator.getNewExtendedMaxValue(tableNamex, cdxx.getColumnName())
                  : (maxValueInCustomUtilxxx != null ? Integer.parseInt(maxValueInCustomUtilxxx) : null);
               if (extendedMaxValx != null) {
                  cdxx.setMaxLength(extendedMaxValx);
               }

               String extendedDefValx;
               try {
                  extendedDefValx = ExtendedDDAggregator.isExtendedDDModified()
                     ? ExtendedDDAggregator.getNewExtendedDefaultValue(tableNamex, cdxx.getColumnName())
                     : MetaDataUtil.getAttribute(tableNamex, cdxx.getColumnName(), "defaultvalue");
               } catch (MetaDataException var51) {
                  var51.printStackTrace();
                  throw new IllegalArgumentException(
                     "Exception occurred while getting custom attribute value "
                        + this.getKey(tableNamex, cdxx.getColumnName(), "defaultvalue")
                        + " from metadata"
                  );
               }

               if (extendedDefValx != null) {
                  try {
                     cdxx.setDefaultValue(extendedDefValx);
                  } catch (MetaDataException var50) {
                     var50.printStackTrace();
                  }
               }
            }

            for (ForeignKeyDefinition fkx : new ArrayList(td.getForeignKeyList())) {
               String fkName = fkx.getName();
               this.installQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(this.getATQforAddForeignKey(tableNamex, fkx));
               this.revertQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(this.getATQforDropForeignKey(tableNamex, fkName));
               td.removeForeignKey(fkName);
            }

            this.installQueries[DDLChanges.DDLOperation.CREATE_TABLE.ordinal()].add(td);
            this.revertQueries[DDLChanges.DDLOperation.DROP_TABLE.ordinal()].add(tableNamex);
         }
      }

      if (!modifiedTables.isEmpty()) {
         for (ModifiedElement modifyx : modifiedTables) {
            String tableNamex = modifyx.getTableName();
            AlterTableQuery aqx = this.getATQforModifyTable(tableNamex, modifyx.getNewElement(), modifyx.getChangedAttributes());
            AlterTableQuery aq2x = this.getATQforModifyTable(tableNamex, modifyx.getOldElement(), modifyx.getChangedAttributes());
            this.installQueries[DDLChanges.DDLOperation.MODIFY_TABLE.ordinal()].add(0, aqx);
            this.revertQueries[DDLChanges.DDLOperation.MODIFY_TABLE.ordinal()].add(0, aq2x);
         }
      }

      if (!addedFKs.isEmpty()) {
         for (AddedElement addxx : addedFKs) {
            String tableNamex = addxx.getTableName();
            this.installQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(this.getATQforAddForeignKey(tableNamex, addxx.getElement()));
            this.revertQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(this.getATQforDropForeignKey(tableNamex, addxx.getElement()));
         }
      }

      if (!droppedColumns.isEmpty()) {
         for (DeletedElement dropx : droppedColumns) {
            String tableNamex = dropx.getTableName();
            ColumnDefinition cdxx = ElementTransformer.getColumnDefinition(dropx.getElement());
            if (cdxx.isUnique()) {
               cdxx.setUnique(false);
            }

            AlterTableQuery aqx = this.getATQforDropColumn(tableNamex, dropx.getElement());
            this.installQueries[DDLChanges.DDLOperation.DROP_COLUMN.ordinal()].add(aqx);
            boolean needtoModify = false;

            String maxValueInCustomUtilxxxx;
            try {
               maxValueInCustomUtilxxxx = MetaDataUtil.getAttribute(tableNamex, cdxx.getColumnName(), "maxsize");
            } catch (MetaDataException var49) {
               var49.printStackTrace();
               throw new IllegalArgumentException(
                  "Exception occurred while getting custom attribute value " + this.getKey(tableNamex, cdxx.getColumnName(), "maxsize") + " from metadata"
               );
            }

            Integer oldExtendedMaxValxx = ExtendedDDAggregator.isExtendedDDModified()
               ? ExtendedDDAggregator.getOldExtendedMaxValue(tableNamex, cdxx.getColumnName())
               : (maxValueInCustomUtilxxxx != null ? Integer.parseInt(maxValueInCustomUtilxxxx) : null);
            if (oldExtendedMaxValxx != null) {
               cdxx.setMaxLength(oldExtendedMaxValxx);
            }

            String extendedDefValxx;
            try {
               extendedDefValxx = ExtendedDDAggregator.isExtendedDDModified()
                  ? ExtendedDDAggregator.getOldExtendedDefaultValue(tableNamex, cdxx.getColumnName())
                  : MetaDataUtil.getAttribute(tableNamex, cdxx.getColumnName(), "defaultvalue");
            } catch (MetaDataException var48) {
               var48.printStackTrace();
               throw new IllegalArgumentException(
                  "Exception occurred while getting custom attribute value " + this.getKey(tableNamex, cdxx.getColumnName(), "defaultvalue") + " from metadata"
               );
            }

            if (extendedDefValxx != null) {
               try {
                  cdxx.setDefaultValue(extendedDefValxx);
               } catch (MetaDataException var47) {
                  var47.printStackTrace();
               }
            }

            if (!cdxx.isNullable() && cdxx.getDefaultValue() == null) {
               cdxx.setNullable(true);
               needtoModify = true;
            }

            AlterTableQuery aq2x = this.getATQforAddColumn(tableNamex, cdxx);
            this.revertQueries[DDLChanges.DDLOperation.ADD_COLUMN.ordinal()].add(aq2x);
            if (needtoModify) {
               List dummyListx = new ArrayList();
               dummyListx.add("nullable");
               ColumnDefinition colDef = ElementTransformer.getColumnDefinition(dropx.getElement());
               if (oldExtendedMaxValxx != null) {
                  colDef.setMaxLength(oldExtendedMaxValxx);
               }

               if (extendedDefValxx != null) {
                  try {
                     colDef.setDefaultValue(extendedDefValxx);
                  } catch (MetaDataException var46) {
                     var46.printStackTrace();
                  }
               }

               colDef.setUnique(false);
               AlterTableQuery atqxx = this.getATQforModifyColumn(tableNamex, colDef, colDef, dummyListx);
               this.revertQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(atqxx);
               AlterTableQuery atq2 = null;
               this.installQueries[DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal()].add(atq2);
            }

            try {
               OUT.log(
                  Level.INFO,
                  "Getting TableDefintion for table {0}, to get Unique-key name to drop while dropping unique column {1}.",
                  new String[]{tableNamex, (String)aqx.getAlterOperations().get(0).getAlterObject()}
               );
               TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableNamex);
               if (td == null) {
                  throw new IllegalArgumentException(
                     "TableDefinition for table '"
                        + tableNamex
                        + "', is missing in meta-data cache, while constructing delete_column query for '"
                        + cdxx.getColumnName()
                        + "'."
                  );
               }

               List<UniqueKeyDefinition> uks = td.getUniqueKeys();
               if (uks != null) {
                  for (UniqueKeyDefinition uk : uks) {
                     List<String> ukColumns = uk.getColumns();
                     if (ukColumns.size() == 1 && ukColumns.contains((String)aqx.getAlterOperations().get(0).getAlterObject())) {
                        boolean alreadyMarked = false;

                        for (AlterTableQuery query : this.installQueries[DDLChanges.DDLOperation.DROP_UK.ordinal()]) {
                           if (((String)query.getAlterOperations().get(0).getAlterObject()).equals(uk.getName())) {
                              alreadyMarked = true;
                              break;
                           }
                        }

                        if (!alreadyMarked) {
                           AlterTableQuery atqxx = new AlterTableQueryImpl(tableNamex);
                           AlterTableQuery atq2 = new AlterTableQueryImpl(tableNamex);

                           try {
                              atqxx.removeUniqueKey(uk.getName());
                              atq2.addUniqueKey(uk);
                           } catch (QueryConstructionException var45) {
                              throw new IllegalArgumentException(var45);
                           }

                           this.installQueries[DDLChanges.DDLOperation.DROP_UK.ordinal()].add(atqxx);
                           this.revertQueries[DDLChanges.DDLOperation.ADD_UK.ordinal()].add(atq2);
                        }
                     }
                  }
               }
            } catch (MetaDataException var68) {
               throw new IllegalArgumentException("Exception Occured while using \"MetaDataUtil.getTableDefinitionByName(tableName)\" method.", var68);
            }
         }
      }

      try {
         List<AlterTableQuery> dropPKs = this.getDroppedPrimaryKeys(DDLChanges.DDLOperationType.INSTALL);
         List<AlterTableQuery> newUKs = this.getAddedUniqueKeys(DDLChanges.DDLOperationType.INSTALL);

         for (AlterTableQuery dropPK : dropPKs) {
            TableDefinition tdx = MetaDataUtil.getTableDefinitionByName(dropPK.getTableName());
            if (tdx == null) {
               throw new IllegalArgumentException(
                  "TableDefinition for table '" + dropPK.getTableName() + "', is missing in meta-data cache, while checking PK to UK movement check."
               );
            }

            PrimaryKeyDefinition oldPKDef = tdx.getPrimaryKey();
            boolean isMarkedforNewUK = false;

            for (AlterTableQuery addUK : newUKs) {
               if (addUK.getTableName().equals(dropPK.getTableName())
                  && ((UniqueKeyDefinition)addUK.getAlterOperations().get(0).getAlterObject()).getColumns().equals(oldPKDef.getColumnList())) {
                  isMarkedforNewUK = true;
                  break;
               }
            }

            if (isMarkedforNewUK) {
               List<ForeignKeyDefinition> refFKs = MetaDataUtil.getReferringForeignKeyDefinitions(dropPK.getTableName());
               if (refFKs != null) {
                  for (ForeignKeyDefinition fkx : refFKs) {
                     if (oldPKDef.getColumnList().equals(fkx.getFkRefColumns())) {
                        String fkName = fkx.getName();
                        boolean alreadyMarked = false;

                        for (AlterTableQuery atqxx : this.getDroppedForeignKeys(DDLChanges.DDLOperationType.INSTALL)) {
                           if (((String)atqxx.getAlterOperations().get(0).getAlterObject()).equals(fkName)) {
                              alreadyMarked = true;
                              break;
                           }
                        }

                        if (!alreadyMarked) {
                           AlterTableQuery addFK = this.getATQforAddForeignKey(fkx.getSlaveTableName(), fkx);
                           AlterTableQuery dropFK = this.getATQforDropForeignKey(fkx.getSlaveTableName(), fkName);
                           this.installQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(dropFK);
                           this.revertQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(addFK);
                           this.installQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(addFK);
                           this.revertQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(dropFK);
                        }
                     }
                  }
               }
            }
         }

         List<AlterTableQuery> dropUKs = this.getDroppedUniqueKeys(DDLChanges.DDLOperationType.INSTALL);
         List<AlterTableQuery> newPKs = this.getAddedPrimaryKeys(DDLChanges.DDLOperationType.INSTALL);

         for (AlterTableQuery dropUK : dropUKs) {
            TableDefinition tdxx = MetaDataUtil.getTableDefinitionByName(dropUK.getTableName());
            if (tdxx == null) {
               throw new IllegalArgumentException(
                  "TableDefinition for table '" + dropUK.getTableName() + "', is missing in meta-data cache, while checking PK to UK movement check."
               );
            }

            UniqueKeyDefinition oldUKDef = tdxx.getUniqueKeyDefinitionByName((String)dropUK.getAlterOperations().get(0).getAlterObject());
            boolean isMarkedForNewPK = false;

            for (AlterTableQuery addPK : newPKs) {
               if (addPK.getTableName().equals(dropUK.getTableName())
                  && ((PrimaryKeyDefinition)addPK.getAlterOperations().get(0).getAlterObject()).getColumnList().equals(oldUKDef.getColumns())) {
                  isMarkedForNewPK = true;
                  break;
               }
            }

            if (isMarkedForNewPK) {
               List<ForeignKeyDefinition> refFKs = MetaDataUtil.getReferringForeignKeyDefinitions(dropUK.getTableName());
               if (refFKs != null) {
                  for (ForeignKeyDefinition fkxx : refFKs) {
                     if (oldUKDef.getColumns().equals(fkxx.getFkRefColumns())) {
                        String fkName = fkxx.getName();
                        boolean alreadyMarked = false;

                        for (AlterTableQuery atqxxx : this.getDroppedForeignKeys(DDLChanges.DDLOperationType.INSTALL)) {
                           if (((String)atqxxx.getAlterOperations().get(0).getAlterObject()).equals(fkName)) {
                              alreadyMarked = true;
                              break;
                           }
                        }

                        if (!alreadyMarked) {
                           AlterTableQuery addFK = this.getATQforAddForeignKey(fkxx.getSlaveTableName(), fkxx);
                           AlterTableQuery dropFK = this.getATQforDropForeignKey(fkxx.getSlaveTableName(), fkName);
                           this.installQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(dropFK);
                           this.revertQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(addFK);
                           this.installQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(addFK);
                           this.revertQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(dropFK);
                        }
                     }
                  }
               }
            }
         }
      } catch (MetaDataException var67) {
         throw new IllegalArgumentException("Exception Occured while using \"MetaDataUtil.getReferringForeignKeyDefinitions(tableName)\" method.", var67);
      }
   }

   private void dropAndreCreateFK(ForeignKeyDefinition fk) {
      String fkName = fk.getName();
      String tableName = fk.getSlaveTableName();
      boolean isAlreadyMarkedForDrop = false;

      for (AlterTableQuery atq : this.installQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()]) {
         if (((String)atq.getAlterOperations().get(0).getAlterObject()).equals(fkName)) {
            isAlreadyMarkedForDrop = true;
            break;
         }
      }

      if (!isAlreadyMarkedForDrop) {
         int modifyFKQueryIndex = -1;

         for (int j = 0; j < this.installQueries[DDLChanges.DDLOperation.MODIFY_FK.ordinal()].size(); j++) {
            AlterTableQuery atqx = (AlterTableQuery)this.installQueries[DDLChanges.DDLOperation.MODIFY_FK.ordinal()].get(j);
            if (((ForeignKeyDefinition)atqx.getAlterOperations().get(0).getAlterObject()).getName().equals(fkName)) {
               modifyFKQueryIndex = j;
            }
         }

         if (modifyFKQueryIndex != -1) {
            OUT.log(
               Level.INFO, "Modified FK {0}.{1} is constructed as DROP and ADD, as the column present in this FK got modifed.", new String[]{tableName, fkName}
            );
            AlterTableQuery modifyFK_install_atq = (AlterTableQuery)this.installQueries[DDLChanges.DDLOperation.MODIFY_FK.ordinal()].remove(modifyFKQueryIndex);
            ForeignKeyDefinition newFK = (ForeignKeyDefinition)modifyFK_install_atq.getAlterOperations().get(0).getAlterObject();
            AlterTableQuery modifyFK_revert_atq = (AlterTableQuery)this.revertQueries[DDLChanges.DDLOperation.MODIFY_FK.ordinal()].remove(modifyFKQueryIndex);
            ForeignKeyDefinition oldFK = (ForeignKeyDefinition)modifyFK_revert_atq.getAlterOperations().get(0).getAlterObject();
            this.installQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(this.getATQforDropForeignKey(fk.getSlaveTableName(), fkName));
            this.revertQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(this.getATQforAddForeignKey(fk.getSlaveTableName(), oldFK));
            this.installQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(this.getATQforAddForeignKey(fk.getSlaveTableName(), newFK));
            this.revertQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(this.getATQforDropForeignKey(fk.getSlaveTableName(), fkName));
         } else {
            AlterTableQuery addFK = this.getATQforAddForeignKey(tableName, fk);
            AlterTableQuery dropFK = this.getATQforDropForeignKey(tableName, fkName);
            this.installQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(dropFK);
            this.revertQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(addFK);
            this.installQueries[DDLChanges.DDLOperation.ADD_FK.ordinal()].add(addFK);
            this.revertQueries[DDLChanges.DDLOperation.DROP_FK.ordinal()].add(dropFK);
         }
      }
   }

   private boolean isUK_duplicate_of_PK_orAnotherUK_of_Table(TableDefinition td, UniqueKeyDefinition uk, boolean checkForAddition) {
      PrimaryKeyDefinition pkDef = td.getPrimaryKey();
      if (pkDef.getColumnList().equals(uk.getColumns())) {
         return true;
      } else {
         try {
            TableDefinition tdInCache = MetaDataUtil.getTableDefinitionByName(td.getTableName());
            if (tdInCache == null) {
               throw new IllegalArgumentException(
                  "TableDefinition for table '"
                     + td.getTableName()
                     + "', is missing in meta-data cache, while checking if '"
                     + uk.getName()
                     + "' is duplicating some othe unique-key in table."
               );
            } else {
               List<UniqueKeyDefinition> uniqueKeys = td.getUniqueKeys();
               if (uniqueKeys != null) {
                  for (UniqueKeyDefinition ukDef : uniqueKeys) {
                     if (!ukDef.getName().equals(uk.getName()) && ukDef.getColumns().equals(uk.getColumns())) {
                        if (checkForAddition) {
                           boolean duplicatingExistingUK = false;
                           List<UniqueKeyDefinition> uniqueKeysInCache = tdInCache.getUniqueKeys();
                           if (uniqueKeysInCache != null) {
                              for (UniqueKeyDefinition ukInCache : uniqueKeysInCache) {
                                 if (ukInCache.getName().equals(ukDef.getName()) && ukInCache.getColumns().equals(ukDef.getColumns())) {
                                    duplicatingExistingUK = true;
                                    break;
                                 }
                              }
                           }

                           if (duplicatingExistingUK) {
                              return true;
                           }

                           for (AlterTableQuery addUK : this.getAddedUniqueKeys(DDLChanges.DDLOperationType.INSTALL)) {
                              if (addUK.getTableName().equals(td.getTableName())
                                 && ((UniqueKeyDefinition)addUK.getAlterOperations().get(0).getAlterObject()).getColumns().equals(uk.getColumns())) {
                                 return true;
                              }
                           }
                        } else if (tdInCache.getUniqueKeyDefinitionByName(uk.getName()) == null) {
                           return true;
                        }
                     }
                  }
               }

               return false;
            }
         } catch (MetaDataException var14) {
            throw new IllegalArgumentException("Exception Occured while using \"MetaDataUtil.getTableDefinitionByName(tableName)\" method.", var14);
         }
      }
   }

   private boolean isIndex_Duplicate_Of_OtherConstraint(TableDefinition td, IndexDefinition idx) {
      List<String> idxColumns = idx.getColumns();
      PrimaryKeyDefinition pkDef = td.getPrimaryKey();
      if (pkDef.getColumnList().equals(idxColumns)) {
         OUT.log(
            Level.WARNING,
            "Ignoring IndexDefinition {0} of table {1}, as it redefinies the primary-key {2} of table.",
            new String[]{idx.getName(), td.getTableName(), pkDef.getName()}
         );
         return true;
      } else {
         List<UniqueKeyDefinition> uks = td.getUniqueKeys();
         if (uks != null) {
            for (UniqueKeyDefinition ukDef : uks) {
               if (ukDef.getColumns().equals(idxColumns)) {
                  OUT.log(
                     Level.WARNING,
                     "Ignoring IndexDefinition {0} of table {1}, as it redefinies the unique-key {2} of table.",
                     new String[]{idx.getName(), td.getTableName(), ukDef.getName()}
                  );
                  return true;
               }
            }
         }

         for (ForeignKeyDefinition fk : td.getForeignKeyList()) {
            if (fk.getFkColumns().equals(idxColumns)) {
               OUT.log(
                  Level.WARNING,
                  "Ignoring IndexDefinition {0} of table {1}, as it redefinies the foreign-key {2} of table.",
                  new String[]{idx.getName(), td.getTableName(), fk.getName()}
               );
               return true;
            }
         }

         List<IndexDefinition> idxs = td.getIndexes();
         if (idxs != null) {
            for (IndexDefinition id : idxs) {
               if (id.getColumns().equals(idxColumns) && !id.getName().equals(idx.getName())) {
                  OUT.log(
                     Level.WARNING,
                     "Ignoring IndexDefinition {0} of table {1}, as it redefinies the index {2} of table.",
                     new String[]{idx.getName(), td.getTableName(), id.getName()}
                  );
                  return true;
               }
            }
         }

         return false;
      }
   }

   private AlterTableQuery getATQforAddColumn(String tableName, ColumnDefinition columnDefinition) {
      AlterTableQuery aq = new AlterTableQueryImpl(tableName);

      try {
         aq.addColumn(columnDefinition);
         return aq;
      } catch (QueryConstructionException var5) {
         throw new IllegalArgumentException(var5);
      }
   }

   private AlterTableQuery getATQforDropColumn(String tableName, Element columnElement) {
      AlterTableQuery aq = new AlterTableQueryImpl(tableName);
      ColumnDefinition columnDefinition = ElementTransformer.getColumnDefinition(columnElement);

      try {
         aq.removeColumn(columnDefinition.getColumnName());
         return aq;
      } catch (QueryConstructionException var6) {
         throw new IllegalArgumentException(var6);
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

   private AlterTableQuery getATQforDropPrimaryKey(String tableName, String pkName) {
      AlterTableQuery atq = new AlterTableQueryImpl(tableName, 8);
      atq.setConstraintName(pkName);
      return atq;
   }

   private AlterTableQuery getATQforAddPrimaryKey(String tableName, PrimaryKeyDefinition pkDef) {
      AlterTableQuery atq = new AlterTableQueryImpl(tableName, 9);
      atq.setConstraintName(pkDef.getName());
      atq.setPKColumns(pkDef.getColumnList());
      return atq;
   }

   private AlterTableQuery getATQforModifyPrimaryKey(String tableName, Element oldPKElement, Element newPKElement) {
      AlterTableQuery atq = new AlterTableQueryImpl(tableName);
      PrimaryKeyDefinition oldPK = ElementTransformer.getPrimaryKeyDefinition(oldPKElement);
      PrimaryKeyDefinition newPK = ElementTransformer.getPrimaryKeyDefinition(newPKElement);

      try {
         atq.modifyPrimaryKey(oldPK.getName(), newPK);
         return atq;
      } catch (QueryConstructionException var8) {
         throw new IllegalArgumentException(var8);
      }
   }

   private AlterTableQuery getATQforAddForeignKey(String tableName, Element foreignKeyElement) {
      ForeignKeyDefinition fkDef = ElementTransformer.getForeignKeyDefinition(foreignKeyElement);
      return this.getATQforAddForeignKey(tableName, fkDef);
   }

   private AlterTableQuery getATQforAddForeignKey(String tableName, ForeignKeyDefinition fkDef) {
      AlterTableQuery aq = new AlterTableQueryImpl(tableName);

      try {
         aq.addForeignKey(fkDef);
         return aq;
      } catch (QueryConstructionException var5) {
         throw new IllegalArgumentException(var5);
      }
   }

   private AlterTableQuery getATQforDropForeignKey(String tableName, Element foreignKeyElement) {
      ForeignKeyDefinition fkDef = ElementTransformer.getForeignKeyDefinition(foreignKeyElement);
      return this.getATQforDropForeignKey(tableName, fkDef.getName());
   }

   private AlterTableQuery getATQforDropForeignKey(String tableName, String fkName) {
      AlterTableQuery aq = new AlterTableQueryImpl(tableName);

      try {
         aq.removeForeignKey(fkName);
         return aq;
      } catch (QueryConstructionException var5) {
         throw new IllegalArgumentException(var5);
      }
   }

   private AlterTableQuery[] getATQforModifyForeignKey(ModifiedElement modify) {
      String tableName = modify.getTableName();
      AlterTableQuery aq = new AlterTableQueryImpl(tableName);
      AlterTableQuery aq2 = new AlterTableQueryImpl(tableName);
      ForeignKeyDefinition oldFK = ElementTransformer.getForeignKeyDefinition(modify.getOldElement());
      ForeignKeyDefinition newFK = ElementTransformer.getForeignKeyDefinition(modify.getNewElement());
      aq.modifyForeignKey(newFK);
      aq2.modifyForeignKey(oldFK);
      List<String> attributes = modify.getChangedAttributes();
      if (!attributes.contains("fk-constraints")) {
         aq.setIsExecutable(false);
         aq2.setIsExecutable(false);
      }

      return new AlterTableQuery[]{aq, aq2};
   }

   private AlterTableQuery getATQforAddUniqueKey(String tableName, ColumnDefinition cd) {
      UniqueKeyDefinition ukDef = new UniqueKeyDefinition();
      ukDef.addColumn(cd.getColumnName());
      return this.getATQforAddUniqueKey(tableName, ukDef);
   }

   private AlterTableQuery getATQforAddUniqueKey(String tableName, UniqueKeyDefinition ukd) {
      AlterTableQuery atq = new AlterTableQueryImpl(tableName);

      try {
         atq.addUniqueKey(ukd);
         return atq;
      } catch (QueryConstructionException var5) {
         throw new IllegalArgumentException(var5);
      }
   }

   private UniqueKeyDefinition getMickeyUniqueKeyForColumn(String tableName, String columnName, Element columnElement) {
      UniqueKeyDefinition ukDef = null;

      try {
         Element tableElement = (Element)columnElement.getParentNode().getParentNode();
         TableDefinition tableDefinition = ElementTransformer.getTableDefinition(tableElement);
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td == null) {
            throw new IllegalArgumentException(
               "TableDefinition for table '"
                  + tableName
                  + "', is missing in meta-data cache, while constructing drop_uk query for unique attribute change in '"
                  + columnName
                  + "' column."
            );
         } else {
            List<UniqueKeyDefinition> uks = td.getUniqueKeys();
            List<String> definedUKNames = new ArrayList<>();
            if (tableDefinition.getUniqueKeys() != null) {
               for (UniqueKeyDefinition uk : tableDefinition.getUniqueKeys()) {
                  if (!uk.isAutoGenerated()) {
                     definedUKNames.add(uk.getName());
                  }
               }
            }

            if (uks != null) {
               for (UniqueKeyDefinition ukx : uks) {
                  if (ukx.getColumns().size() == 1 && ukx.getColumns().contains(columnName) && !definedUKNames.contains(ukx.getName())) {
                     ukDef = ukx;
                  }
               }
            }

            return ukDef;
         }
      } catch (Exception var12) {
         throw new IllegalArgumentException(var12);
      }
   }

   private AlterTableQuery getATQforDropUniqueKey(String tableName, UniqueKeyDefinition ukd) {
      AlterTableQuery atq = new AlterTableQueryImpl(tableName);

      try {
         atq.removeUniqueKey(ukd.getName());
         return atq;
      } catch (QueryConstructionException var5) {
         throw new IllegalArgumentException(var5);
      }
   }

   private AlterTableQuery getATQforAddIndex(String tableName, IndexDefinition idxDef) {
      AlterTableQuery aq = new AlterTableQueryImpl(tableName);

      try {
         aq.addIndex(idxDef);
         return aq;
      } catch (QueryConstructionException var5) {
         throw new IllegalArgumentException(var5);
      }
   }

   private AlterTableQuery getATQforDropIndex(String tableName, String idxName) {
      AlterTableQuery aq = new AlterTableQueryImpl(tableName);

      try {
         aq.dropIndex(idxName);
         return aq;
      } catch (QueryConstructionException var5) {
         throw new IllegalArgumentException(var5);
      }
   }

   private AlterTableQuery getATQforModifyTable(String tableName, Element newTableElement, List<String> modifiedAttributes) {
      TableDefinition newTd = ElementTransformer.getTableDefinition(newTableElement);
      Properties tableProp = new Properties();

      for (String attribute : modifiedAttributes) {
         if (attribute.equals("createtable")) {
            tableProp.setProperty(attribute, newTd.creatable() ? "true" : "false");
         } else if (attribute.equals("display-name")) {
            tableProp.setProperty(attribute, newTd.getDisplayName());
         } else if (attribute.equals("description")) {
            tableProp.setProperty(attribute, newTd.getDescription() == null ? "" : newTd.getDescription());
         } else if (attribute.equals("ddName")) {
            tableProp.setProperty("modulename", newTd.getModuleName());
         } else if (attribute.equals("dc-type")) {
            tableProp.setProperty("dc-type", newTd.getDynamicColumnType() == null ? "" : newTd.getDynamicColumnType());
         }
      }

      AlterTableQuery atq = null;
      if (!tableProp.isEmpty()) {
         atq = new AlterTableQueryImpl(tableName);
         atq.modifyTableAttributes(tableProp);
         if (!modifiedAttributes.contains("createtable") && !modifiedAttributes.contains("dc-type")) {
            atq.setIsExecutable(false);
         }
      }

      return atq;
   }

   private AlterTableQuery getATQForModifyTablesDCType(String tableName, String newDCType) {
      Properties tableProp = new Properties();
      tableProp.setProperty("dc-type", newDCType == null ? "" : newDCType);
      AlterTableQuery atq = new AlterTableQueryImpl(tableName);
      atq.modifyTableAttributes(tableProp);
      return atq;
   }

   private String getDescriptionForDD(Element ddElement) {
      String description = null;
      NodeList nodes = ddElement.getChildNodes();

      for (int i = 0; i < nodes.getLength(); i++) {
         Node node = nodes.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)node;
            if (element.getTagName().equals("description")) {
               NodeList innerNodes = element.getChildNodes();

               for (int j = 0; j < innerNodes.getLength(); j++) {
                  Node innerNode = innerNodes.item(j);
                  if (innerNode.getNodeType() == 3) {
                     description = ((Text)innerNode).getData();
                  }
               }
            }
         }
      }

      return description;
   }

   private List<UniqueKeyDefinition> getUniqueKeysOfTable(Element tableElement) {
      String tableName = tableElement.getAttribute("name");
      List<UniqueKeyDefinition> uks = new ArrayList<>();
      NodeList childNodes = tableElement.getChildNodes();

      for (int i = 0; i < childNodes.getLength(); i++) {
         Node node = childNodes.item(i);
         if (node.getNodeType() == 1) {
            Element childElement = (Element)node;
            if (childElement.getTagName().equals("columns")) {
               NodeList columnNodes = childElement.getChildNodes();

               for (int l = 0; l < columnNodes.getLength(); l++) {
                  Node columnNode = columnNodes.item(l);
                  if (columnNode.getNodeType() == 1) {
                     Element columnElement = (Element)columnNode;
                     if (columnElement.getTagName().equals("column")) {
                        ColumnDefinition cd = ElementTransformer.getColumnDefinition(columnElement);
                        if (cd.isUnique()) {
                           UniqueKeyDefinition ukd = new UniqueKeyDefinition();
                           int ukNo = uks.size();
                           ukd.setName(tableName + "_UK" + ukNo);
                           ukd.addColumn(cd.getColumnName());
                           uks.add(ukd);
                        }
                     }
                  }
               }
            }

            if (childElement.getTagName().equals("unique-keys")) {
               NodeList ukNodes = childElement.getChildNodes();

               for (int j = 0; j < ukNodes.getLength(); j++) {
                  Node ukNode = ukNodes.item(j);
                  if (ukNode.getNodeType() == 1) {
                     Element ukElement = (Element)ukNode;
                     if (ukElement.getTagName().equals("unique-key")) {
                        UniqueKeyDefinition ukDef = ElementTransformer.getUniqueKeyDefinition(ukElement);
                        uks.add(ukDef);
                     }
                  }
               }
               break;
            }
         }
      }

      return uks;
   }

   private String getKey(String tableName, String columnName, String attributeName) {
      String key = null;
      if (columnName != null) {
         key = tableName + "." + columnName + "." + attributeName;
      } else {
         key = tableName + "." + attributeName;
      }

      return key;
   }

   static enum DDLOperation {
      MODIFY_DD,
      DROP_FK,
      DROP_UK,
      DROP_PK,
      DROP_IDX,
      CREATE_TABLE,
      ADD_COLUMN,
      MODIFY_COLUMN,
      ADD_PK,
      ADD_UK,
      ADD_IDX,
      MODIFY_PK,
      MODIFY_FK,
      ADD_FK,
      DROP_TABLE,
      DROP_COLUMN,
      MODIFY_TABLE;
   }

   public static enum DDLOperationType {
      INSTALL,
      REVERT;
   }
}
