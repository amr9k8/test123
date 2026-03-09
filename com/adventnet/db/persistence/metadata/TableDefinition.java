package com.adventnet.db.persistence.metadata;

import com.adventnet.persistence.PersistenceInitializer;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TableDefinition implements Serializable, Cloneable {
   private static final Logger OUT = Logger.getLogger(TableDefinition.class.getName());
   private static final long serialVersionUID = 5097156068917996073L;
   private HashMap<Long, String> colIDVsColName = new HashMap<>();
   private boolean template;
   private List<String> columnNames = null;
   private List<String> dynamicColumnNames = null;
   private List<String> encryptedColumnNames = null;
   private List<String> physicalColumnNames = new ArrayList<>();
   private List<ColumnDefinition> columnList = null;
   private HashMap<String, ColumnDefinition> columnsMap = new HashMap<>();
   private PrimaryKeyDefinition primaryKey;
   private List<ForeignKeyDefinition> foreignKeyList = new ArrayList<>();
   private HashMap<String, ForeignKeyDefinition> fkMap = new HashMap<>();
   private List<UniqueKeyDefinition> uniqueKeyList = null;
   private List<IndexDefinition> indexList = null;
   private String tableName;
   private String displayName;
   private boolean hasBDFK = false;
   private boolean bdfkImpact = false;
   private Long tableID = null;
   private String piiKey = null;
   private String dcType = null;
   private List<ColumnDefinition> dynamicColumnList = null;
   int tableState = 0;
   private boolean isValidated = false;
   private int[] uvhColumnIndices = null;
   private long modifiedTime = System.currentTimeMillis();
   private String template_instance_pattern = null;
   boolean isSystem = false;
   boolean createTable = true;
   private String dirtyWriteCheckColumnNamesStr = null;
   private List dirtyWriteCheckColNamesExcludingPK;
   private List dirtyWriteCheckColumnNames;
   private String moduleName;
   private String description;
   private int[] keyIndices = null;
   private long metaDigest = 0L;
   private long metaDigestWithDataType = 0L;
   private boolean isParticipatedInArchival = false;

   public void setTemplateInstancePatternName(String name) {
      this.isValidated = false;
      this.template_instance_pattern = name;
   }

   public String getTemplateInstancePatternName() {
      return this.template_instance_pattern;
   }

   public void setTableID(Long id) {
      this.tableID = id;
   }

   @Deprecated
   public Long getTableID() {
      return this.tableID;
   }

   @Override
   public Object clone() throws CloneNotSupportedException {
      if (!this.foreignKeyList.isEmpty() && !this.isTemplate() && !this.isParticipatedInArchival()) {
         throw new CloneNotSupportedException("Has FK and not a template. Hence clone Not supported.");
      } else {
         TableDefinition copy = (TableDefinition)super.clone();
         copy.columnList = new ArrayList<>();
         copy.columnNames = new ArrayList<>();
         copy.columnsMap = new HashMap<>();
         copy.dynamicColumnList = new ArrayList<>();
         copy.dynamicColumnNames = new ArrayList<>();
         copy.physicalColumnNames = new ArrayList<>();
         copy.dcType = this.dcType;

         for (ColumnDefinition colDefn : this.columnList) {
            ColumnDefinition _colDefn = (ColumnDefinition)colDefn.clone();
            copy.columnList.add(_colDefn);
            copy.columnNames.add(_colDefn.getColumnName());
            copy.columnsMap.put(_colDefn.getColumnName(), _colDefn);
            if (_colDefn.isDynamic()) {
               copy.dynamicColumnList.add(_colDefn);
               copy.dynamicColumnNames.add(_colDefn.getColumnName());
               copy.physicalColumnNames.add(_colDefn.getPhysicalColumn());
            }
         }

         if (this.encryptedColumnNames != null) {
            copy.encryptedColumnNames = new ArrayList<>(this.encryptedColumnNames);
         }

         if (this.uvhColumnIndices != null) {
            copy.uvhColumnIndices = new int[this.uvhColumnIndices.length];
            System.arraycopy(this.uvhColumnIndices, 0, copy.uvhColumnIndices, 0, this.uvhColumnIndices.length);
         }

         copy.primaryKey = (PrimaryKeyDefinition)this.primaryKey.clone();
         copy.keyIndices = new int[this.keyIndices.length];
         System.arraycopy(this.keyIndices, 0, copy.keyIndices, 0, this.keyIndices.length);
         if (this.indexList != null) {
            copy.indexList = new ArrayList<>();

            for (IndexDefinition indexDefn : this.indexList) {
               copy.indexList.add((IndexDefinition)indexDefn.clone());
            }
         }

         if (this.uniqueKeyList != null) {
            copy.uniqueKeyList = new ArrayList<>();

            for (UniqueKeyDefinition ukDefn : this.uniqueKeyList) {
               copy.uniqueKeyList.add((UniqueKeyDefinition)ukDefn.clone());
            }
         }

         if (this.foreignKeyList != null && this.foreignKeyList.size() > 0) {
            copy.foreignKeyList = new ArrayList<>();
            copy.fkMap = new HashMap<>();

            for (ForeignKeyDefinition fkDef : this.foreignKeyList) {
               ForeignKeyDefinition fkdefClone = (ForeignKeyDefinition)fkDef.clone();
               copy.foreignKeyList.add(fkdefClone);
               copy.fkMap.put(fkdefClone.getName(), fkdefClone);
            }
         }

         return copy;
      }
   }

   public Object cloneWithoutFK() throws CloneNotSupportedException {
      TableDefinition copy = (TableDefinition)super.clone();
      copy.columnList = new ArrayList<>();
      copy.columnNames = new ArrayList<>();
      copy.columnsMap = new HashMap<>();
      copy.dynamicColumnList = new ArrayList<>();
      copy.dynamicColumnNames = new ArrayList<>();
      copy.physicalColumnNames = new ArrayList<>();
      copy.dcType = this.dcType;

      for (ColumnDefinition colDefn : this.columnList) {
         ColumnDefinition _colDefn = (ColumnDefinition)colDefn.clone();
         copy.columnList.add(_colDefn);
         copy.columnNames.add(_colDefn.getColumnName());
         copy.columnsMap.put(_colDefn.getColumnName(), _colDefn);
         if (_colDefn.isDynamic()) {
            copy.dynamicColumnList.add(_colDefn);
            copy.dynamicColumnNames.add(_colDefn.getColumnName());
            copy.physicalColumnNames.add(_colDefn.getPhysicalColumn());
         }
      }

      if (this.encryptedColumnNames != null) {
         copy.encryptedColumnNames = new ArrayList<>(this.encryptedColumnNames);
      }

      copy.primaryKey = (PrimaryKeyDefinition)this.primaryKey.clone();
      copy.keyIndices = new int[this.keyIndices.length];
      System.arraycopy(this.keyIndices, 0, copy.keyIndices, 0, this.keyIndices.length);
      if (this.indexList != null) {
         copy.indexList = new ArrayList<>();

         for (IndexDefinition indexDefn : this.indexList) {
            copy.indexList.add((IndexDefinition)indexDefn.clone());
         }
      }

      if (this.uniqueKeyList != null) {
         copy.uniqueKeyList = new ArrayList<>();

         for (UniqueKeyDefinition ukDefn : this.uniqueKeyList) {
            copy.uniqueKeyList.add((UniqueKeyDefinition)ukDefn.clone());
         }
      }

      if (this.foreignKeyList != null && this.foreignKeyList.size() > 0) {
         copy.foreignKeyList = new ArrayList<>();

         for (ForeignKeyDefinition fkDef : this.foreignKeyList) {
            copy.removeForeignKey(fkDef.getName());
         }
      }

      return copy;
   }

   public long getModifiedTime() {
      return this.modifiedTime;
   }

   public void setModifiedTime(long newModTime) {
      this.modifiedTime = newModTime;
   }

   public TableDefinition(boolean isSystem) {
      this(isSystem, true);
   }

   public TableDefinition(boolean isSystem, boolean createTable) {
      this(isSystem, createTable, null);
   }

   public TableDefinition(boolean isSystem, boolean createTable, String dirtyWriteCheckColNamesValue) {
      this.isSystem = isSystem;
      this.createTable = createTable;
      this.dirtyWriteCheckColumnNamesStr = dirtyWriteCheckColNamesValue;
      if (this.dirtyWriteCheckColumnNamesStr != null && !"*".equals(this.dirtyWriteCheckColumnNamesStr)) {
         this.dirtyWriteCheckColNamesExcludingPK = new ArrayList<>(Arrays.asList(this.dirtyWriteCheckColumnNamesStr.split(",")));
         this.dirtyWriteCheckColumnNames = new ArrayList(this.dirtyWriteCheckColNamesExcludingPK);
      }
   }

   public boolean isDirtyWriteCheckColumnsDefined() {
      return this.dirtyWriteCheckColumnNamesStr != null;
   }

   public List<String> getPKExcludingDirtyWriteCheckColumnNames() {
      if (this.dirtyWriteCheckColumnNamesStr == null) {
         return null;
      } else {
         if (this.dirtyWriteCheckColNamesExcludingPK == null) {
            this.fillDirtyWriteCheckColumnNames();
         }

         return this.dirtyWriteCheckColNamesExcludingPK;
      }
   }

   public List<String> getDirtyWriteCheckColumnNames() {
      return this.dirtyWriteCheckColumnNamesStr != null && "*".equals(this.dirtyWriteCheckColumnNamesStr) ? this.columnNames : this.dirtyWriteCheckColumnNames;
   }

   private void fillDirtyWriteCheckColumnNames() {
      List<String> colsExcludingPK = null;
      ArrayList var2;
      if ("*".equals(this.dirtyWriteCheckColumnNamesStr)) {
         var2 = new ArrayList<>(this.columnNames);
      } else {
         var2 = new ArrayList(this.dirtyWriteCheckColNamesExcludingPK);
      }

      var2.removeAll(this.primaryKey.getColumnList());
      this.dirtyWriteCheckColNamesExcludingPK = var2;
   }

   private void cleanDirtyWriteColumnNames() {
      if (this.dirtyWriteCheckColumnNamesStr != null && this.dirtyWriteCheckColumnNamesStr.equals("*")) {
         this.dirtyWriteCheckColNamesExcludingPK = null;
      }
   }

   public String getModuleName() {
      return this.moduleName;
   }

   public void setModuleName(String moduleName) {
      this.moduleName = moduleName;
   }

   public TableDefinition() {
   }

   public boolean isTemplate() {
      return this.template;
   }

   public void setTemplate(boolean template) {
      this.isValidated = false;
      this.template = template;
   }

   public boolean isSystem() {
      return this.isSystem;
   }

   public void setCreateTable(boolean createTable) {
      this.createTable = createTable;
   }

   public void validate() throws MetaDataException {
      if (this.tableName == null || this.tableName.trim().equals("")) {
         throw new MetaDataException("TableName cannot be null/empty");
      } else if (this.template && this.template_instance_pattern != null && !this.template_instance_pattern.contains("${instancename}")) {
         throw new MetaDataException(
            " The template table [" + this.tableName + "] should define pattern with ${instancename} for proper replacing of this holder with instance-name."
         );
      } else {
         if (this.indexList != null) {
            for (IndexDefinition idx : this.indexList) {
               this.validateIndexDefinition(idx);
            }
         }

         this.isValidated = true;
      }
   }

   public void validateIndexDefinition(IndexDefinition idx) throws MetaDataException {
      if (idx != null && idx.isPartialIndex()) {
         for (String col : idx.getColumns()) {
            String dataType = this.getColumnDefinitionByName(col).getDataType();
            DataTypeDefinition udt = DataTypeManager.getDataTypeDefinition(dataType);
            boolean isUDT = udt != null && udt.getMeta() != null;
            if (idx.getSize(col) != -1 && (isUDT && !udt.getMeta().isPartialIndexSupported() || !isUDT && !dataType.equals("CHAR"))) {
               throw new MetaDataException("Partial Indexing is not supported for this column " + this.tableName + "." + col + " type ");
            }
         }
      }
   }

   public boolean creatable() {
      return this.createTable;
   }

   public int getState() {
      return this.tableState;
   }

   public boolean isValidated() {
      return this.isValidated;
   }

   public String getDisplayName() {
      if (this.displayName == null) {
         this.displayName = this.tableName;
      }

      return this.displayName;
   }

   public void setDisplayName(String v) {
      this.displayName = v;
      this.tableState++;
   }

   public String getDescription() {
      return this.description;
   }

   public void setDescription(String v) {
      this.description = v;
      this.tableState++;
   }

   public String getTableName() {
      return this.tableName;
   }

   public void setTableName(String tableName) {
      this.tableName = tableName;
      this.tableState++;
      this.isValidated = false;
   }

   public PrimaryKeyDefinition getPrimaryKey() {
      return this.primaryKey;
   }

   public void setPrimaryKey(PrimaryKeyDefinition primaryKey) {
      this.primaryKey = primaryKey;
      primaryKey.setTableName(this.tableName);
      this.tableState++;
      this.isValidated = false;
      this.initKeyIndices();

      for (ColumnDefinition cd : this.columnList) {
         cd.setKey(primaryKey.getColumnList().contains(cd.getColumnName()));
      }

      if (this.dirtyWriteCheckColumnNamesStr != null) {
         this.fillDirtyWriteCheckColumnNames();
      }
   }

   private void initKeyIndices() {
      if (this.primaryKey != null) {
         List pkColumns = this.primaryKey.getColumnList();
         int keySize = pkColumns.size();
         this.keyIndices = new int[keySize];

         for (int i = 0; i < keySize; i++) {
            String columnName = (String)pkColumns.get(i);
            this.keyIndices[i] = this.columnNames.indexOf(columnName) + 1;
         }
      }
   }

   public List getForeignKeyList() {
      return this.foreignKeyList.size() > 0 ? this.foreignKeyList : Collections.EMPTY_LIST;
   }

   public void addForeignKey(ForeignKeyDefinition fkd) {
      String fkName = fkd.getName();
      fkd.setSlaveTableName(this.tableName);
      if (this.foreignKeyList == null) {
         this.foreignKeyList = new ArrayList<>(1);
      }

      if (fkd.isBidirectional()) {
         this.hasBDFK = true;
      }

      this.foreignKeyList.add(fkd);
      this.fkMap.put(fkName, fkd);
      this.tableState++;
      this.isValidated = false;
   }

   public void removeForeignKey(String foreignKeyName) {
      ForeignKeyDefinition removedFK = this.fkMap.remove(foreignKeyName);
      if (removedFK != null) {
         this.foreignKeyList.remove(removedFK);
         this.tableState++;
         this.isValidated = false;
         this.hasBDFK = false;

         for (ForeignKeyDefinition fkDef : this.foreignKeyList) {
            if (fkDef.isBidirectional()) {
               this.hasBDFK = true;
               break;
            }
         }
      }
   }

   public boolean isUnique(List<String> columnNames) {
      if (this.uniqueKeyList != null && columnNames != null) {
         for (UniqueKeyDefinition uk : this.getUniqueKeys()) {
            if (uk.getColumns().size() == columnNames.size()) {
               boolean isUnique = true;

               for (int index = 0; index < uk.getColumns().size(); index++) {
                  if (!uk.getColumns().get(index).equals(columnNames.get(index))) {
                     isUnique = false;
                     break;
                  }
               }

               if (isUnique) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public List getColumnList() {
      return this.columnList;
   }

   public List<String> getColumnNames() {
      return this.columnNames;
   }

   public List<String> getEncryptedColumnNames() {
      return this.encryptedColumnNames;
   }

   public int getColumnIndex(String columnName) {
      if (columnName == null) {
         throw new NullPointerException("The column name specified to identify the column index in the table " + this.tableName + " is null");
      } else {
         return this.getColumnIndex(columnName, false);
      }
   }

   public int getColumnIndex(String columnName, boolean ignoreCase) {
      if (columnName == null) {
         throw new NullPointerException("The column name specified to identify the column index in the table " + this.tableName + " is null");
      } else {
         if (ignoreCase) {
            for (ColumnDefinition cd : this.columnList) {
               if (cd.getColumnName().equalsIgnoreCase(columnName)) {
                  return cd.index();
               }
            }
         } else {
            ColumnDefinition cdx = this.columnsMap.get(columnName);
            if (cdx != null) {
               return cdx.index();
            }
         }

         return -1;
      }
   }

   public void renameTableName(String newTableName) {
      String oldTableName = this.tableName;
      this.tableState++;
      this.tableName = newTableName;
      if (this.displayName.equals(oldTableName)
         && null != PersistenceInitializer.getConfigurationValue("changeDisplayName")
         && PersistenceInitializer.getConfigurationValue("changeDisplayName").equalsIgnoreCase("yes")) {
         this.displayName = newTableName;
      }

      for (ColumnDefinition c : this.columnList) {
         c.setTableName(newTableName);
      }

      this.primaryKey.setTableName(newTableName);
      if (this.foreignKeyList != null) {
         for (ForeignKeyDefinition fk : this.foreignKeyList) {
            fk.setSlaveTableName(newTableName);
         }
      }
   }

   public void renameColumn(String oldColumnName, String newColumnName) {
      ColumnDefinition colDef = this.getColumnDefinitionByName(oldColumnName);
      int index = -1;
      if (colDef.isEncryptedColumn()) {
         index = this.encryptedColumnNames.indexOf(oldColumnName);
         this.encryptedColumnNames.set(index, newColumnName);
      }

      index = this.columnList.indexOf(colDef);
      colDef.setColumnName(newColumnName);
      index = this.columnNames.indexOf(oldColumnName);
      this.columnNames.set(index, newColumnName);
      this.columnsMap.put(newColumnName, colDef);
      this.columnsMap.remove(oldColumnName);
      if (colDef.getDisplayName().equals(oldColumnName)
         && null != PersistenceInitializer.getConfigurationValue("changeDisplayName")
         && PersistenceInitializer.getConfigurationValue("changeDisplayName").equalsIgnoreCase("yes")) {
         colDef.setDisplayName(newColumnName);
      }

      if (colDef.isDynamic()) {
         int idx = this.dynamicColumnNames.indexOf(oldColumnName);
         this.dynamicColumnNames.set(idx, newColumnName);
      }

      this.primaryKey.renameColumn(oldColumnName, newColumnName);
      if (this.dirtyWriteCheckColumnNamesStr != null && !this.dirtyWriteCheckColumnNamesStr.equals("*")) {
         List<String> collist = new ArrayList<>(this.dirtyWriteCheckColNamesExcludingPK);
         collist.set(collist.indexOf(oldColumnName), newColumnName);
         this.dirtyWriteCheckColNamesExcludingPK = collist;
      } else {
         this.cleanDirtyWriteColumnNames();
      }

      for (ForeignKeyDefinition fk : this.foreignKeyList) {
         fk.renameColumn(oldColumnName, newColumnName, true);
      }

      if (this.uniqueKeyList != null) {
         for (UniqueKeyDefinition uk : this.uniqueKeyList) {
            uk.renameColumn(oldColumnName, newColumnName);
         }
      }

      if (this.indexList != null) {
         for (IndexDefinition idx : this.indexList) {
            idx.renameColumn(oldColumnName, newColumnName);
         }
      }

      this.tableState++;
      this.isValidated = false;
   }

   public void addColumnDefinition(ColumnDefinition cd) {
      if (cd != null) {
         String columnName = cd.getColumnName();
         Long columnID = cd.getColumnID();
         if (columnID != null) {
            this.colIDVsColName.put(columnID, columnName);
         }

         cd.setTableName(this.tableName);
         if (this.columnList == null) {
            this.columnList = new ArrayList<>(1);
            this.encryptedColumnNames = new ArrayList<>(1);
            this.columnNames = new ArrayList<>(1);
         }

         if (cd.isDynamic()) {
            if (this.dynamicColumnList == null) {
               this.dynamicColumnList = new ArrayList<>();
               this.dynamicColumnNames = new ArrayList<>();
            }

            this.dynamicColumnList.add(cd);
            this.dynamicColumnNames.add(columnName);
            if (cd.getPhysicalColumn() != null) {
               this.addPhysicalColumn(cd.getPhysicalColumn());
            }
         }

         if (cd.isEncryptedColumn()) {
            this.encryptedColumnNames.add(columnName);
         }

         this.columnList.add(cd);
         cd.setIndex(this.columnList.size());
         this.columnNames.add(columnName);
         this.columnsMap.put(columnName, cd);
         this.tableState++;
         this.isValidated = false;
         this.initKeyIndices();
         if (cd.getUniqueValueGeneration() != null) {
            this.updateUVHColumnIndices();
         }

         this.cleanDirtyWriteColumnNames();
      }
   }

   private void updateUVHColumnIndices() {
      List<Integer> uvhColumnsIndexes = new ArrayList<>();

      for (ColumnDefinition cd : this.columnList) {
         if (cd.getUniqueValueGeneration() != null) {
            uvhColumnsIndexes.add(cd.index());
         }
      }

      if (!uvhColumnsIndexes.isEmpty()) {
         int[] newArray = new int[uvhColumnsIndexes.size()];

         for (int i = 0; i < uvhColumnsIndexes.size(); i++) {
            newArray[i] = uvhColumnsIndexes.get(i);
         }

         this.uvhColumnIndices = newArray;
      } else {
         this.uvhColumnIndices = null;
      }
   }

   public int[] getUVHColumnIndices() {
      return this.uvhColumnIndices;
   }

   public void modifyColumnDefinition(ColumnDefinition modifiedColumnDef) throws MetaDataException {
      ColumnDefinition columnDefinition = this.columnsMap.get(modifiedColumnDef.getColumnName());
      String existingColumnDataType = columnDefinition.getDataType();
      String modifiedColumnDataType = modifiedColumnDef.getDataType();
      boolean isDataTypeChanged = !modifiedColumnDataType.equals(existingColumnDataType);
      if (isDataTypeChanged) {
         if (this.encryptedColumnNames.contains(modifiedColumnDef.getColumnName()) && !modifiedColumnDef.isEncryptedColumn()) {
            this.encryptedColumnNames.remove(modifiedColumnDef.getColumnName());
         } else if (!this.encryptedColumnNames.contains(modifiedColumnDef.getColumnName()) && modifiedColumnDef.isEncryptedColumn()) {
            this.encryptedColumnNames.add(modifiedColumnDef.getColumnName());
         }
      }

      boolean isUVGAddedOrDropped = false;
      if (columnDefinition.getUniqueValueGeneration() != null && modifiedColumnDef.getUniqueValueGeneration() == null
         || columnDefinition.getUniqueValueGeneration() == null && modifiedColumnDef.getUniqueValueGeneration() != null) {
         isUVGAddedOrDropped = true;
      }

      columnDefinition.setDataType(modifiedColumnDataType);
      columnDefinition.setDefaultValue(modifiedColumnDef.getDefaultValue());
      columnDefinition.setMaxLength(modifiedColumnDef.getMaxLength());
      columnDefinition.setNullable(modifiedColumnDef.isNullable());
      columnDefinition.setAllowedValues(modifiedColumnDef.getAllowedValues());
      columnDefinition.setUniqueValueGeneration(modifiedColumnDef.getUniqueValueGeneration());
      columnDefinition.setDescription(modifiedColumnDef.getDescription());
      columnDefinition.setDisplayName(modifiedColumnDef.getDisplayName());
      columnDefinition.setPrecision(modifiedColumnDef.getPrecision());
      columnDefinition.setUnique(modifiedColumnDef.isUnique());
      if (isUVGAddedOrDropped) {
         this.updateUVHColumnIndices();
      }

      this.isValidated = false;
   }

   public ColumnDefinition removeColumnDefinition(String columnName) {
      ColumnDefinition coldef = null;
      if (this.columnNames.contains(columnName)) {
         int index = this.columnNames.indexOf(columnName);
         coldef = this.columnList.remove(index);
         this.columnNames.remove(columnName);
         this.columnsMap.remove(columnName);
         if (coldef.isDynamic()) {
            int idx = this.dynamicColumnNames.indexOf(columnName);
            this.dynamicColumnList.remove(idx);
            this.dynamicColumnNames.remove(columnName);
            String phyCol = coldef.getPhysicalColumn();
            if (phyCol != null) {
               boolean removePhycol = true;

               for (ColumnDefinition dcColDef : this.dynamicColumnList) {
                  if (dcColDef.getPhysicalColumn() != null && dcColDef.getPhysicalColumn().equals(phyCol)) {
                     removePhycol = false;
                  }
               }

               if (removePhycol) {
                  this.physicalColumnNames.remove(phyCol);
               }
            }

            if (this.dynamicColumnList.isEmpty()) {
               this.dynamicColumnList = null;
               this.dynamicColumnNames = null;
            }
         }

         for (int i = index; i < this.columnList.size(); i++) {
            this.columnList.get(i).setIndex(i + 1);
         }

         this.initKeyIndices();
         this.tableState++;
         this.isValidated = false;
         if (coldef.getUniqueValueGeneration() != null) {
            this.updateUVHColumnIndices();
         }
      }

      if (this.dirtyWriteCheckColumnNamesStr != null && !this.dirtyWriteCheckColumnNamesStr.equals("*")) {
         List<String> collist = new ArrayList<>(this.dirtyWriteCheckColNamesExcludingPK);
         collist.remove(columnName);
         this.dirtyWriteCheckColNamesExcludingPK = collist;
      } else {
         this.cleanDirtyWriteColumnNames();
      }

      return coldef;
   }

   public ColumnDefinition getColumnDefinitionByName(String name) {
      return this.columnsMap.get(name);
   }

   public String getColumnNameForID(Long id) {
      return id != null ? this.colIDVsColName.get(id) : null;
   }

   public String getDefinedColumnName(String columnName) {
      int colIdx = this.getColumnIndex(columnName, true);
      return colIdx > 0 ? this.getColumnNames().get(colIdx - 1) : null;
   }

   public ForeignKeyDefinition getForeignKeyDefinitionByName(String name) {
      return this.fkMap.get(name);
   }

   public void addUniqueKey(UniqueKeyDefinition ukd) {
      if (this.uniqueKeyList == null) {
         this.uniqueKeyList = new ArrayList<>();
      }

      this.uniqueKeyList.add(ukd);
      this.tableState++;
      this.isValidated = false;
   }

   public UniqueKeyDefinition removeUniqueKey(String uniqueKeyName) {
      if (this.uniqueKeyList != null && this.uniqueKeyList.size() > 0) {
         for (UniqueKeyDefinition ukDef : this.uniqueKeyList) {
            if (ukDef.getName().equals(uniqueKeyName)) {
               this.tableState++;
               this.isValidated = false;
               return this.uniqueKeyList.remove(this.uniqueKeyList.indexOf(ukDef));
            }
         }
      }

      return null;
   }

   public List<UniqueKeyDefinition> getUniqueKeys() {
      return this.uniqueKeyList;
   }

   public UniqueKeyDefinition getUniqueKeyDefinitionByName(String uniqueKeyName) {
      if (uniqueKeyName != null && this.uniqueKeyList != null) {
         for (UniqueKeyDefinition ukDef : this.uniqueKeyList) {
            if (ukDef.getName().equals(uniqueKeyName)) {
               return ukDef;
            }
         }
      }

      return null;
   }

   public void addIndex(IndexDefinition id) {
      if (this.indexList == null) {
         this.indexList = new ArrayList<>();
      }

      this.indexList.add(id);
      this.tableState++;
      this.isValidated = false;
   }

   public IndexDefinition removeIndex(String indexName) {
      if (this.indexList != null && this.indexList.size() > 0) {
         for (IndexDefinition iDef : this.indexList) {
            if (iDef.getName().equals(indexName)) {
               this.tableState++;
               this.isValidated = false;
               return this.indexList.remove(this.indexList.indexOf(iDef));
            }
         }
      }

      return null;
   }

   public List<IndexDefinition> getIndexes() {
      return this.indexList;
   }

   public IndexDefinition getIndexDefinitionByName(String indexName) {
      if (indexName != null && this.indexList != null) {
         for (IndexDefinition iDef : this.indexList) {
            if (iDef.getName().equals(indexName)) {
               return iDef;
            }
         }
      }

      return null;
   }

   public int[] getKeyIndices() {
      if (this.keyIndices == null) {
         this.initKeyIndices();
      }

      return this.keyIndices;
   }

   public String getColumnType(String columnName) {
      int index = this.getColumnIndex(columnName);
      return this.getColumnType(index);
   }

   public String getColumnType(int columnIndex) {
      ColumnDefinition cd = this.columnList.get(columnIndex - 1);
      return cd.getDataType();
   }

   public int getSQLType(String columnName) {
      int index = this.getColumnIndex(columnName);
      return this.getSQLType(index);
   }

   public int getSQLType(int columnIndex) {
      return this.columnList.get(columnIndex - 1).getSQLType();
   }

   @Override
   public String toString() {
      StringBuffer buffer = new StringBuffer("\n<TableDefinition>");
      buffer.append("\n\t<table-name>" + this.tableName + "</table-name>");
      buffer.append("\n\t<template>" + this.template + "</template>");
      buffer.append("\n\t<display-name>" + this.displayName + "</display-name>");
      buffer.append("\n\t<isSystem>" + this.isSystem + "</isSystem>");
      buffer.append("\n\t<createTable>" + this.createTable + "</createTable>");
      if (this.dcType != null) {
         buffer.append("\n\t<dc-type>" + this.dcType + "</dc-type>");
      }

      buffer.append("\n\t<columns>" + this.columnList + "\n\t</columns>");
      buffer.append("\n\t<primary-key>" + this.primaryKey + "</primary-key>");
      buffer.append("\n\t<foreign-key-List>" + this.foreignKeyList + "\n\t</foreign-key-List>");
      buffer.append("\n\t<unique-key-list>" + this.uniqueKeyList + "\n\t</unique-key-list>");
      buffer.append("\n</TableDefinition>");
      return buffer.toString();
   }

   void setValidate(boolean validate) throws MetaDataException {
      this.isValidated = validate;
   }

   public boolean hasBDFK() {
      return this.hasBDFK;
   }

   public void setBDFKImpact(boolean bdfkImpact) {
      this.isValidated = false;
      this.bdfkImpact = bdfkImpact;
   }

   public boolean hasBDFKImpact() {
      return this.bdfkImpact;
   }

   @Deprecated
   public String name() {
      return this.tableName;
   }

   @Deprecated
   public int columnCount() {
      return this.columnList.size();
   }

   public boolean hasColumn(String columnName) {
      return this.getColumnDefinitionByName(columnName) != null;
   }

   public long metaDigest() {
      try {
         if (this.metaDigest == 0L) {
            if (PersistenceInitializer.onSAS()) {
               this.metaDigest = this.tableName.hashCode() + this.columnNames.size();

               for (ColumnDefinition cd : this.columnList) {
                  this.metaDigest = this.metaDigest + (cd.getColumnName().hashCode() + cd.getSQLType() + cd.index());
               }
            } else {
               this.metaDigest = this.tableName.hashCode();

               for (ColumnDefinition column : this.columnList) {
                  this.metaDigest = this.metaDigest + column.metaDigest();
               }
            }
         }
      } catch (Exception var3) {
         OUT.log(Level.WARNING, "Exception occurred while constructing meta digest of a table: " + this.tableName, (Throwable)var3);
      }

      return this.metaDigest;
   }

   public long metaDigestWithDataType() {
      try {
         if (this.metaDigestWithDataType == 0L) {
            this.metaDigestWithDataType = this.tableName.hashCode() + this.columnNames.size();

            for (ColumnDefinition cd : this.columnList) {
               this.metaDigestWithDataType = this.metaDigestWithDataType + (cd.getColumnName().hashCode() + cd.getDataType().hashCode() + cd.index());
            }
         }
      } catch (Exception var3) {
         OUT.log(Level.WARNING, "Exception occurred while constructing meta digest of a table: " + this.tableName, (Throwable)var3);
      }

      return this.metaDigestWithDataType;
   }

   public void resetMetaDigest() {
      this.metaDigest = 0L;
      this.metaDigestWithDataType = 0L;

      for (ColumnDefinition column : this.columnList) {
         column.resetMetaDigest();
      }
   }

   public boolean isParticipatedInArchival() {
      return this.isParticipatedInArchival;
   }

   public void setArchivalTable(boolean isParticipated) {
      this.isParticipatedInArchival = isParticipated;
   }

   public String getDynamicColumnType() {
      return this.dcType;
   }

   public void setDynamicColumnType(String dcType) {
      this.dcType = dcType;
   }

   public List<String> getDynamicColumnNames() {
      return this.dynamicColumnNames;
   }

   public List<ColumnDefinition> getDynamicColumnList() {
      return this.dynamicColumnList;
   }

   public void addPhysicalColumn(String columnName) {
      if (!this.physicalColumnNames.contains(columnName)) {
         this.physicalColumnNames.add(columnName);
      }
   }

   public void removePhysicalColumn(String columnName) {
      if (this.physicalColumnNames.contains(columnName)) {
         this.physicalColumnNames.remove(columnName);
      }
   }

   public List<String> getPhysicalColumns() {
      return this.physicalColumnNames;
   }

   public JSONObject toJSON() throws JSONException {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("tablename", this.tableName);
      jsonObject.put("template", this.template);
      jsonObject.put("displayname", this.displayName);
      jsonObject.put("issystem", this.isSystem);
      jsonObject.put("createtable", this.createTable);
      jsonObject.put("dctype", this.dcType);
      JSONArray jsonArray = new JSONArray();

      for (ColumnDefinition cd : this.columnList) {
         jsonArray.put(cd.toJSON());
      }

      jsonObject.put("columns", jsonArray);
      if (this.primaryKey != null) {
         jsonObject.put("primarykey", this.primaryKey.toJSON());
      }

      if (this.foreignKeyList != null) {
         jsonArray = new JSONArray();

         for (ForeignKeyDefinition fk : this.foreignKeyList) {
            jsonArray.put(fk.toJSON());
         }

         jsonObject.put("foreignkeys", jsonArray);
      }

      if (this.uniqueKeyList != null) {
         jsonArray = new JSONArray();

         for (UniqueKeyDefinition uk : this.uniqueKeyList) {
            jsonArray.put(uk.toJSON());
         }

         jsonObject.put("uniquekeys", jsonArray);
      }

      if (this.indexList != null) {
         jsonArray = new JSONArray();

         for (IndexDefinition ik : this.indexList) {
            jsonArray.put(ik.toJSON());
         }

         jsonObject.put("indexes", jsonArray);
      }

      jsonObject.put("description", this.description);
      return jsonObject;
   }

   public String getPiiKey() {
      if (this.piiKey != null) {
         return this.piiKey;
      } else {
         this.piiKey = this.tableName + ".pii";
         return this.piiKey;
      }
   }
}
