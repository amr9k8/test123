package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.persistence.PersistenceInitializer;
import java.util.Properties;

public class AlterOperation {
   Object alterObject = null;
   private int operationType = 0;
   private String tableName = null;
   private boolean fillUVHValues = false;
   private boolean needToDropConstraint = false;
   private boolean avoidMaxSizeReduction = false;
   public boolean handleIndexForFK = true;
   private String defValConsName = null;
   private String actualConstraintName = null;
   private boolean disableTriggerCreation = false;
   private boolean ignoreFKIndexCreation = false;
   boolean isGeneratorNameNeedToBeRenamed = false;

   public boolean handleIndexForFK() {
      return this.handleIndexForFK;
   }

   public void setFillUVHValue(boolean condition) {
      this.fillUVHValues = condition;
   }

   public boolean fillUVHValues() {
      return this.fillUVHValues;
   }

   public void setDefaultValueConstraintName(String defValConsName) {
      this.defValConsName = defValConsName;
   }

   public String getDefaultValueConstraintName() {
      return this.defValConsName;
   }

   public String getTableName() {
      return this.tableName;
   }

   public int getOperationType() {
      return this.operationType;
   }

   public Object getAlterObject() {
      return this.alterObject;
   }

   public AlterOperation(String tableName, int operationType, Object altObject) {
      this.tableName = tableName;
      this.operationType = operationType;
      this.alterObject = altObject;
      if (PersistenceInitializer.onSAS()) {
         this.validate();
      }
   }

   /** @deprecated */
   public AlterOperation(String tableName, int operationType) {
      this.operationType = operationType;
      this.tableName = tableName;
      switch (this.operationType) {
         case 1:
         case 2:
            ColumnDefinition colDef = new ColumnDefinition();
            colDef.setTableName(tableName);
            this.alterObject = colDef;
            break;
         case 3:
         case 5:
         case 7:
         case 8:
         case 11:
         case 13:
            this.alterObject = "";
            break;
         case 4:
         case 15:
            this.alterObject = new UniqueKeyDefinition();
            break;
         case 6:
         case 14:
            ForeignKeyDefinition fkDef = new ForeignKeyDefinition();
            fkDef.setSlaveTableName(tableName);
            this.alterObject = fkDef;
            break;
         case 9:
            this.alterObject = new PrimaryKeyDefinition();
            break;
         case 10:
         case 16:
            this.alterObject = new IndexDefinition();
            break;
         case 12:
            this.alterObject = new String[2];
            break;
         case 17:
            this.alterObject = new Object[2];
      }
   }

   public void validate() {
      switch (this.operationType) {
         case 1:
         case 2:
         case 19:
         case 21:
            ColumnDefinition colDef = (ColumnDefinition)this.alterObject;
            AlterTableQueryImpl.checkString(colDef.getColumnName(), "COLUMN_NAME", this.operationType);
            AlterTableQueryImpl.checkString(colDef.getDataType(), "DATA_TYPE", this.operationType);
            if (colDef.getDataType().equals("DECIMAL") && colDef.getMaxLength() - colDef.getPrecision() < 2) {
               throw new IllegalArgumentException(
                  "Decimal column ["
                     + colDef.getColumnName()
                     + "] cannot have the maxLength as ["
                     + colDef.getMaxLength()
                     + "] and precision as ["
                     + colDef.getPrecision()
                     + "]"
               );
            }
            break;
         case 3:
         case 20:
            AlterTableQueryImpl.checkString((String)this.alterObject, "COLUMN_NAME", this.operationType);
            break;
         case 4:
         case 15:
            UniqueKeyDefinition ukDef = (UniqueKeyDefinition)this.alterObject;
            AlterTableQueryImpl.checkString(ukDef.getName(), "CONSTRAINT_NAME", this.operationType);
            AlterTableQueryImpl.validateColNames(ukDef.getColumns(), "UNIQUE_COLUMNS", this.operationType);
            break;
         case 5:
         case 7:
         case 8:
         case 11:
            AlterTableQueryImpl.checkString((String)this.alterObject, "CONSTRAINT_NAME", this.operationType);
            break;
         case 6:
         case 14:
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)this.alterObject;
            AlterTableQueryImpl.checkString(fkDef.getName(), "CONSTRAINT_NAME", this.operationType);
            AlterTableQueryImpl.validateColNames(fkDef.getFkColumns(), "FK_LOCAL_COLUMNS", this.operationType);
            AlterTableQueryImpl.validateColNames(fkDef.getFkRefColumns(), "FK_REFERENCE_COLUMNS", this.operationType);
            AlterTableQueryImpl.checkString(fkDef.getMasterTableName(), "MASTER_TABLE_NAME", this.operationType);
            AlterTableQueryImpl.validateFKConstraint(fkDef.getConstraints());
            AlterTableQueryImpl.validateFKColums(fkDef.getForeignKeyColumns());
            break;
         case 9:
         case 17:
            PrimaryKeyDefinition pkDef;
            if (this.operationType == 9) {
               pkDef = (PrimaryKeyDefinition)this.alterObject;
            } else {
               pkDef = (PrimaryKeyDefinition)((Object[])this.alterObject)[1];
            }

            AlterTableQueryImpl.checkString(pkDef.getName(), "CONSTRAINT_NAME", this.operationType);
            AlterTableQueryImpl.validateColNames(pkDef.getColumnList(), "PK_COLUMNS", this.operationType);
            break;
         case 10:
         case 16:
            IndexDefinition idxDef = (IndexDefinition)this.alterObject;
            AlterTableQueryImpl.checkString(idxDef.getName(), "CONSTRAINT_NAME", this.operationType);
            AlterTableQueryImpl.validateColNames(idxDef.getColumns(), "INDEX_COLUMNS", this.operationType);
            break;
         case 12:
         case 22:
            String[] renColStrs = (String[])this.alterObject;
            AlterTableQueryImpl.checkString(renColStrs[0], "OLD_COLUMN_NAME", this.operationType);
            AlterTableQueryImpl.checkString(renColStrs[1], "NEW_COLUMN_NAME", this.operationType);
            break;
         case 13:
            String newTbName = (String)this.alterObject;
            AlterTableQueryImpl.checkString(newTbName, "NEW_TABLE_NAME", this.operationType);
            break;
         case 18:
            Properties tableProp = (Properties)this.alterObject;
            if (tableProp.isEmpty()) {
               throw new IllegalArgumentException("No Properties were set to modify the attributes of table \"" + this.tableName + "\".");
            }
            break;
         default:
            throw new IllegalArgumentException("Received an unknown operationType [" + this.operationType + "]");
      }
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("operationType=[");
      sb.append(AlterTableQueryImpl.getOperationString(this.operationType));
      switch (this.operationType) {
         case 1:
         case 2:
         case 3:
         case 4:
         case 5:
         case 6:
         case 7:
         case 8:
         case 9:
         case 10:
         case 11:
         case 13:
         case 14:
         case 15:
         case 16:
         case 19:
         case 20:
         case 21:
            sb.append("] alterObject=[");
            sb.append(this.alterObject);
            sb.append("]");
            break;
         case 12:
         case 22:
            sb.append("] oldName=[");
            sb.append(((String[])this.alterObject)[0]);
            sb.append("] newName=[");
            sb.append(((String[])this.alterObject)[1]);
            sb.append("]");
            break;
         case 17:
            sb.append("] oldPKName=[");
            sb.append(((Object[])this.alterObject)[0]);
            sb.append("] alterObject=[");
            sb.append(((Object[])this.alterObject)[1]);
            sb.append("]");
         case 18:
      }

      return sb.toString();
   }

   public String getActualConstraintName() {
      return this.actualConstraintName;
   }

   public void setActualConstraintName(String actualConsName) {
      this.actualConstraintName = actualConsName;
   }

   void setIsConstraintNeedToBeDropped(boolean needToDropConstraint) {
      this.needToDropConstraint = needToDropConstraint;
   }

   boolean isConstarintsNeedToBeDropped() {
      return this.needToDropConstraint;
   }

   public void ignoreMaxSizeReduction() {
      this.avoidMaxSizeReduction = true;
   }

   public boolean isMaxSizeReductionIgnored() {
      return this.avoidMaxSizeReduction;
   }

   public boolean isDisableTriggerCreation() {
      return this.disableTriggerCreation;
   }

   public void setDisableTriggerCreation(boolean disableTriggerCreation) {
      this.disableTriggerCreation = disableTriggerCreation;
   }

   public boolean isIgnoreFKIndexCreation() {
      return this.ignoreFKIndexCreation;
   }

   public void setIgnoreFKIndexCreation(boolean ignoreFKIndexCreation) {
      this.ignoreFKIndexCreation = ignoreFKIndexCreation;
   }

   public boolean isGeneratorNameNeedToBeRenamed() {
      return this.isGeneratorNameNeedToBeRenamed;
   }
}
