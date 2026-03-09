package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AlterTableQueryImpl implements AlterTableQuery {
   private static final Logger LOGGER = Logger.getLogger(AlterTableQueryImpl.class.getName());
   private boolean hasMultipleAlterations = false;
   private List<AlterOperation> alterOperations = new ArrayList<>();
   private AlterOperation ao = null;
   private TableDefinition td = null;
   private String tableName = null;
   private boolean isExec = true;
   private boolean isValid = true;
   List<String> fkLocCols = new ArrayList<>();
   List<String> fkRefCols = new ArrayList<>();
   private boolean isRevert = false;

   public AlterTableQueryImpl(String tableName) {
      this.tableName = tableName;
      this.hasMultipleAlterations = true;

      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td != null) {
            this.setTableDefinition(td);
         }
      } catch (MetaDataException var3) {
         throw new IllegalArgumentException("Exception while getting table definition of table : " + tableName);
      }
   }

   public AlterTableQueryImpl(Table table, String tablename) {
      this.tableName = tablename;
      this.hasMultipleAlterations = true;

      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(table.getTableName());
         if (td != null) {
            this.setTableDefinition(td);
         }
      } catch (MetaDataException var4) {
         throw new IllegalArgumentException("Exception while getting table definition of table : " + this.tableName);
      }
   }

   /** @deprecated */
   public AlterTableQueryImpl(String tableName, int operationType) {
      this.tableName = tableName;
      this.alterOperations.add(new AlterOperation(tableName, operationType));
      this.ao = this.alterOperations.get(0);
      this.isValid = false;

      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td != null) {
            this.setTableDefinition(td);
         }
      } catch (MetaDataException var4) {
         throw new IllegalArgumentException("Exception while getting table definition of table : " + tableName);
      }
   }

   /** @deprecated */
   public AlterTableQueryImpl(String tableName, String columnName, int operationType) {
      this(tableName, operationType);
      this.setColumnName(columnName);
   }

   private void initTD(String tableName) {
      try {
         TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
         if (tabDef == null) {
            throw new IllegalArgumentException("No such tableName [" + tableName + "] defined");
         } else {
            this.td = tabDef;
         }
      } catch (Exception var3) {
         throw new IllegalArgumentException("Exception occurred while fetching the TableDefinition for the tableName :: [" + tableName + "]", var3);
      }
   }

   @Deprecated
   @Override
   public void setPrecision(int decimalPlaces) {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            ((ColumnDefinition)this.ao.getAlterObject()).setPrecision(decimalPlaces);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setPrecision(decimalPlaces) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public int getPrecision() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).getPrecision();
         default:
            throw new IllegalArgumentException("getPrecision() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation");
      }
   }

   @Override
   public String getTableName() {
      return this.tableName;
   }

   @Deprecated
   @Override
   public int getOperationType() {
      this.checkForMultipleOperations();
      return this.alterOperations.get(0).getOperationType();
   }

   @Deprecated
   @Override
   public void setColumnName(String columnName) {
      this.checkForMultipleOperations();
      checkString(columnName, "COLUMN_NAME", this.ao.getOperationType());
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            ((ColumnDefinition)this.ao.getAlterObject()).setColumnName(columnName);
            break;
         case 3:
            this.ao.alterObject = columnName;
            break;
         case 12:
            ((String[])this.ao.getAlterObject())[0] = columnName;
            break;
         default:
            throw new IllegalArgumentException(
               "setColumnName(columnName) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }

      this.isValid = false;
   }

   @Deprecated
   @Override
   public String getColumnName() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).getColumnName();
         case 3:
            return (String)this.ao.getAlterObject();
         case 12:
            return ((String[])this.ao.getAlterObject())[0];
         default:
            throw new IllegalArgumentException(
               "getColumnName() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setNewColumnName(String newColumnName) {
      this.checkForMultipleOperations();
      checkString(newColumnName, "NEW_COLUMN_NAME", this.ao.getOperationType());
      switch (this.ao.getOperationType()) {
         case 12:
            ((String[])this.ao.getAlterObject())[1] = newColumnName;
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setNewColumnName(newColumnName) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public String getNewColumnName() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 12:
            return ((String[])this.ao.getAlterObject())[1];
         default:
            throw new IllegalArgumentException(
               "getNewColumnName(newColumnName) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setDataType(String dataType) {
      this.checkForMultipleOperations();
      checkString(dataType, "DATA_TYPE", this.ao.getOperationType());
      MetaDataUtil.getJavaSQLType(dataType);
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            ColumnDefinition cd = (ColumnDefinition)this.ao.getAlterObject();
            cd.setDataType(dataType);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setDataType(dataType) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public String getDataType() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).getDataType();
         default:
            throw new IllegalArgumentException("getDataType() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation");
      }
   }

   @Deprecated
   @Override
   public void setMaxLength(int maxLength) {
      this.checkForMultipleOperations();
      validateMaxLength(maxLength);
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            ((ColumnDefinition)this.ao.getAlterObject()).setMaxLength(maxLength);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setMaxLength(maxLength) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public int getMaxLength() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).getMaxLength();
         default:
            throw new IllegalArgumentException("getMaxLength() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation");
      }
   }

   @Deprecated
   @Override
   public void setNullable(boolean nullable) {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            ((ColumnDefinition)this.ao.getAlterObject()).setNullable(nullable);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setNullable(nullable) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public boolean isNullable() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).isNullable();
         default:
            throw new IllegalArgumentException("isNullable() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation");
      }
   }

   @Deprecated
   @Override
   public void setUnique(boolean unique) {
      this.checkForMultipleOperations();
      if (unique) {
         switch (this.ao.getOperationType()) {
            case 1:
               throw new IllegalArgumentException(
                  "setUnique(true) method cannot be invoked for ["
                     + getOperationString(this.ao.getOperationType())
                     + "] operation, instead use addColumn(newColumnDefinition, ukName) method."
               );
            case 2:
               throw new IllegalArgumentException(
                  "setUnique(true) method cannot be invoked for ["
                     + getOperationString(this.ao.getOperationType())
                     + "] operation, instead use modifyColumn(existingColName, newColumnDefinition, ukName) method."
               );
         }
      }
   }

   @Deprecated
   @Override
   public boolean isUnique() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).isUnique();
         default:
            throw new IllegalArgumentException("isUnique() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation");
      }
   }

   @Deprecated
   @Override
   public void setDefaultValue(Object defaultValue) {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            try {
               ((ColumnDefinition)this.ao.getAlterObject()).setDefaultValue(defaultValue);
            } catch (MetaDataException var3) {
               throw new IllegalArgumentException(var3);
            }

            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setDefaultValue(defaultValue) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public Object getDefaultValue() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).getDefaultValue();
         default:
            throw new IllegalArgumentException(
               "getDefaultValue() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setConstraintName(String constraintName) {
      this.checkForMultipleOperations();
      checkString(constraintName, "CONSTRAINT_NAME", this.ao.getOperationType());
      switch (this.ao.getOperationType()) {
         case 1:
            throw new UnsupportedOperationException("This API is no longer supported, Please use the alternate API addColumn(newColDef, constraintName)");
         case 2:
            throw new UnsupportedOperationException(
               "This API is no longer supported, Please use the alternate API modifyColumn(columnName, newColDef, constraintName)"
            );
         case 3:
         default:
            throw new IllegalArgumentException(
               "setConstraintName cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
         case 4:
            ((UniqueKeyDefinition)this.ao.getAlterObject()).setName(constraintName);
            break;
         case 5:
         case 7:
         case 8:
         case 11:
            this.ao.alterObject = constraintName;
            break;
         case 6:
            ((ForeignKeyDefinition)this.ao.getAlterObject()).setName(constraintName);
            break;
         case 9:
            ((PrimaryKeyDefinition)this.ao.getAlterObject()).setName(constraintName);
            break;
         case 10:
            ((IndexDefinition)this.ao.getAlterObject()).setName(constraintName);
      }

      this.isValid = false;
   }

   @Deprecated
   @Override
   public void setFKConstraint(int fkConstraint) {
      this.checkForMultipleOperations();
      validateFKConstraint(fkConstraint);
      switch (this.ao.getOperationType()) {
         case 6:
            ((ForeignKeyDefinition)this.ao.getAlterObject()).setConstraints(fkConstraint);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setFKConstraints(fkConstraint) cannot be invoked/used for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   private void addFKColDefs() {
      if (this.fkLocCols.size() > 0 && this.fkLocCols.size() == this.fkRefCols.size()) {
         ForeignKeyDefinition fkDef = (ForeignKeyDefinition)this.ao.getAlterObject();

         for (int i = 0; i < this.fkLocCols.size(); i++) {
            ColumnDefinition lc = new ColumnDefinition();
            lc.setColumnName(this.fkLocCols.get(i));
            ColumnDefinition rc = new ColumnDefinition();
            rc.setColumnName(this.fkRefCols.get(i));
            ForeignKeyColumnDefinition fkcd = new ForeignKeyColumnDefinition();
            fkcd.setLocalColumnDefinition(lc);
            fkcd.setReferencedColumnDefinition(rc);
            fkDef.addForeignKeyColumns(fkcd);
         }
      } else {
         throw new IllegalArgumentException(
            "Either/Both FKLocalColumn ["
               + this.fkLocCols
               + "] and FKReferenceColumns ["
               + this.fkRefCols
               + "] is not set (or) the number of columns in both the lists are of different sizes."
         );
      }
   }

   @Deprecated
   @Override
   public void setFKLocalColumns(List<String> localColumnNames) {
      this.checkForMultipleOperations();
      validateColNames(localColumnNames, "FK_LOCAL_COLUMNS", this.ao.getOperationType());
      switch (this.ao.getOperationType()) {
         case 6:
            if (this.fkLocCols.size() > 0) {
               throw new IllegalArgumentException("FKLocalColumns has already been set as " + this.fkLocCols + ", hence cannot be reset");
            }

            this.fkLocCols.addAll(localColumnNames);
            if (this.fkRefCols.size() > 0) {
               this.addFKColDefs();
            }

            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setFKConstraints(fkConstraint) cannot be invoked/used for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setFKMasterTableName(String masterTableName) {
      this.checkForMultipleOperations();
      checkString(masterTableName, "MASTER_TABLE_NAME", this.ao.getOperationType());
      switch (this.ao.getOperationType()) {
         case 6:
            ((ForeignKeyDefinition)this.ao.getAlterObject()).setMasterTableName(masterTableName);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setMasterTableName(masterTableName) cannot be invoked/used for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setFKReferenceColumns(List<String> referenceColumnNames) {
      this.checkForMultipleOperations();
      validateColNames(referenceColumnNames, "FK_REFERENCE_COLUMNS", this.ao.getOperationType());
      switch (this.ao.getOperationType()) {
         case 6:
            if (this.fkRefCols.size() > 0) {
               throw new IllegalArgumentException("FKRefCols has already been set as " + this.fkRefCols + ", hence cannot be reset.");
            }

            this.fkRefCols.addAll(referenceColumnNames);
            if (this.fkLocCols.size() > 0) {
               this.addFKColDefs();
            }

            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setFKConstraints(fkConstraint) cannot be invoked/used for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   static void validateFKConstraint(int fkConstraint) {
      switch (fkConstraint) {
         case 0:
         case 1:
         case 2:
         case 3:
            return;
         default:
            throw new IllegalArgumentException("A ForeignKey constraint can be of only 4 types, check the javadoc of ForeignKeyDefinition");
      }
   }

   static void validateColNames(List<String> colNames, String msg, int operationType) {
      if (colNames != null && !colNames.isEmpty()) {
         for (String cName : colNames) {
            if (cName == null || cName.trim().length() == 0) {
               throw new IllegalArgumentException(
                  "A Column name in the " + msg + " in the AlterOperation " + getOperationString(operationType) + " cannot be null or empty"
               );
            }
         }
      } else {
         throw new IllegalArgumentException("The " + msg + " in the AlterOperation " + getOperationString(operationType) + " cannot be null or empty.");
      }
   }

   static void validateMaxLength(int maxLength) {
      if (maxLength <= 0) {
         throw new IllegalArgumentException("MaxLength of a column cannot be less than or equal to zero");
      }
   }

   static void checkString(String s, String msg, int operationType) {
      if (s == null || s.trim().length() == 0) {
         throw new IllegalArgumentException(
            "Invalid value [" + s + "] set for [" + msg + "] in the alter operation [" + getOperationString(operationType) + "]"
         );
      }
   }

   @Override
   public void validate() throws QueryConstructionException {
      if (this.alterOperations.isEmpty()) {
         throw new IllegalArgumentException("No AlterOperations has been performed in this AlterTableQuery object :: " + this.toString());
      } else if (!this.isValid) {
         this.initTD(this.tableName);
         if (this.hasMultipleAlterations) {
            for (int index = 0; index < this.alterOperations.size(); index++) {
               AlterOperation alterOperation = this.alterOperations.get(index);
               alterOperation.validate();
               switch (alterOperation.getOperationType()) {
                  case 1:
                     if (((ColumnDefinition)alterOperation.getAlterObject()).isDynamic()) {
                        throw new IllegalArgumentException("Cannot add dynamic columns via AlterTableQuery.ADD_COLUMN");
                     }

                     this.validateIsUnique((ColumnDefinition)alterOperation.getAlterObject());
                     break;
                  case 2:
                  case 21:
                     ColumnDefinition modifiedColumnDefinition = (ColumnDefinition)alterOperation.getAlterObject();
                     ColumnDefinition oldColumnDefinition = this.td.getColumnDefinitionByName(modifiedColumnDefinition.getColumnName());
                     if (oldColumnDefinition == null) {
                        throw new QueryConstructionException(
                           "No column with this name [" + modifiedColumnDefinition.getColumnName() + "] found in this table [" + this.td.getTableName() + "]"
                        );
                     }

                     this.validateModifyColumn(oldColumnDefinition, modifiedColumnDefinition, alterOperation);
                     break;
                  case 3:
                     if (this.td != null
                        && this.td.getColumnDefinitionByName((String)alterOperation.getAlterObject()) != null
                        && this.td.getColumnDefinitionByName((String)alterOperation.getAlterObject()).isDynamic()) {
                        throw new IllegalArgumentException("Cannot delete dynamic columns via AlterTableQuery.DELETE_COLUMN");
                     }

                     int addedAoperations = this.handleConstraints((String)alterOperation.getAlterObject(), alterOperation.isConstarintsNeedToBeDropped());
                     index += addedAoperations;
                     break;
                  case 4:
                     this.checkForDuplicateUK((UniqueKeyDefinition)alterOperation.getAlterObject());
                  case 5:
                  case 6:
                  case 10:
                  case 11:
                  case 12:
                  case 13:
                  case 17:
                  default:
                     break;
                  case 7:
                     this.validateForRemoveFK((String)alterOperation.getAlterObject());
                     break;
                  case 8:
                     String delPKName = (String)alterOperation.getAlterObject();
                     this.validateForDelPK(delPKName);
                     break;
                  case 9:
                     this.validateForAddPK((PrimaryKeyDefinition)alterOperation.getAlterObject());
                     break;
                  case 14:
                     String fkName = ((ForeignKeyDefinition)alterOperation.getAlterObject()).getName();
                     if (this.td.getForeignKeyDefinitionByName(fkName) == null) {
                        throw new IllegalArgumentException("No foreign-key exists with name \"" + fkName + "\" to modify in table \"" + this.tableName + "\".");
                     }
                     break;
                  case 15:
                     String ukName = ((UniqueKeyDefinition)alterOperation.getAlterObject()).getName();
                     if (this.td.getUniqueKeyDefinitionByName(ukName) == null) {
                        throw new IllegalArgumentException("No Unique-key exists with name \"" + ukName + "\" to modify in table \"" + this.tableName + "\".");
                     }
                     break;
                  case 16:
                     String idxName = ((IndexDefinition)alterOperation.getAlterObject()).getName();
                     if (this.td.getIndexDefinitionByName(idxName) == null) {
                        throw new IllegalArgumentException("No Index exists with name \"" + idxName + "\" to modify in table \"" + this.tableName + "\".");
                     }
                     break;
                  case 18:
                     Properties tableProp = (Properties)alterOperation.getAlterObject();
                     this.validateTableAttributeChange(tableProp);
                     break;
                  case 19:
                     ((ColumnDefinition)alterOperation.getAlterObject()).setDynamic(true);
                     this.validateIsUnique((ColumnDefinition)alterOperation.getAlterObject());
                     break;
                  case 20:
                     if (this.td != null
                        && this.td.getColumnDefinitionByName((String)alterOperation.getAlterObject()) != null
                        && !this.td.getColumnDefinitionByName((String)alterOperation.getAlterObject()).isDynamic()) {
                        throw new IllegalArgumentException("Cannot delete normal columns via AlterTableQuery.DELETE_DYNAMIC_COLUMN");
                     }

                     int addedAoperations = this.handleConstraints((String)alterOperation.getAlterObject(), alterOperation.isConstarintsNeedToBeDropped());
                     index += addedAoperations;
               }
            }
         } else {
            switch (this.ao.getOperationType()) {
               case 1:
                  this.ao.validate();
                  this.validateIsUnique((ColumnDefinition)this.ao.getAlterObject());
                  break;
               case 2:
                  this.ao.validate();
                  ColumnDefinition modifiedColumnDefinition = (ColumnDefinition)this.ao.getAlterObject();
                  ColumnDefinition oldColumnDefinition = this.td.getColumnDefinitionByName(modifiedColumnDefinition.getColumnName());
                  if (oldColumnDefinition == null) {
                     throw new QueryConstructionException(
                        "No column with this name [" + modifiedColumnDefinition.getColumnName() + "] found in this table [" + this.td.getTableName() + "]"
                     );
                  }

                  this.validateModifyColumn(oldColumnDefinition, modifiedColumnDefinition, this.ao);
                  break;
               case 3:
                  this.ao.validate();
                  this.handleConstraints((String)this.ao.getAlterObject(), this.ao.isConstarintsNeedToBeDropped());
                  break;
               case 4:
                  this.ao.validate();
                  this.checkForDuplicateUK((UniqueKeyDefinition)this.ao.getAlterObject());
                  break;
               case 5:
               case 8:
               case 9:
               case 10:
               case 11:
               default:
                  this.ao.validate();
                  break;
               case 6:
               case 12:
                  this.ao.validate();
                  break;
               case 7:
                  this.ao.validate();
                  this.validateForRemoveFK((String)this.ao.getAlterObject());
            }
         }

         this.isValid = true;
      }
   }

   private void validateModifyColumn(ColumnDefinition oldColumnDefinition, ColumnDefinition modifiedColumnDefinition, AlterOperation ao) throws QueryConstructionException {
      if (!oldColumnDefinition.isUnique() && modifiedColumnDefinition.isUnique()) {
         this.validateIsUnique(modifiedColumnDefinition);
      }

      if (oldColumnDefinition.getUniqueValueGeneration() != null && modifiedColumnDefinition.getUniqueValueGeneration() != null) {
         String oldGeneratorName = oldColumnDefinition.getUniqueValueGeneration().getGeneratorName();
         String newGeneratorName = modifiedColumnDefinition.getUniqueValueGeneration().getGeneratorName();
         if (!oldGeneratorName.equals(newGeneratorName)) {
            ao.isGeneratorNameNeedToBeRenamed = true;
            checkString(newGeneratorName, "NEW_GENERATOR_NAME", ao.getOperationType());
         }
      }
   }

   private void validateIsUnique(ColumnDefinition cd) throws QueryConstructionException {
      if (cd.getColumnName().equalsIgnoreCase("DYJSONCOL")) {
         throw new IllegalArgumentException("Column Name cannot be DYJSONCOL. This name is used for internal purpose");
      } else {
         if (cd.isUnique()) {
            cd.setUnique(false);
            List<UniqueKeyDefinition> ukDefs = this.td.getUniqueKeys();
            int uks = ukDefs == null ? 0 : ukDefs.size();
            UniqueKeyDefinition ukDef = new UniqueKeyDefinition();
            String ukName = this.tableName + "_UK";

            while (this.td.getUniqueKeyDefinitionByName(ukName + uks) != null) {
               uks++;
            }

            ukName = ukName + uks;
            ukDef.setName(ukName);
            ukDef.addColumn(cd.getColumnName());
            this.addUniqueKey(ukDef);
         }
      }
   }

   private void validateTableAttributeChange(Properties tableProp) throws QueryConstructionException {
      for (String key : tableProp.keySet()) {
         if (!key.equals("description")
            && !key.equals("display-name")
            && !key.equals("createtable")
            && !key.equals("template")
            && !key.equals("modulename")
            && !key.equals("dc-type")) {
            throw new QueryConstructionException("Unknown attribute [\"" + key + "\"], is marked for modification in table properties.");
         }
      }

      if (!tableProp.containsKey("createtable") && !tableProp.containsKey("template") && !tableProp.containsKey("dc-type")) {
         if (this.isExec) {
            throw new QueryConstructionException(
               "Since changes in table's "
                  + tableProp.keySet()
                  + " attribute won't require any DB level changes, set isExecutable attribute as false in the constructed AlterTable query."
            );
         }
      } else if (!this.isExec) {
         LOGGER.log(
            Level.SEVERE,
            "Changes in table''s {0} attribute requires DB level changes, but isExecutable attribute is set as false in the constructed AlterTable query.",
            tableProp.keySet()
         );
      }
   }

   @Deprecated
   @Override
   public String getConstraintName() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 4:
            return ((UniqueKeyDefinition)this.ao.getAlterObject()).getName();
         case 5:
            return (String)this.ao.getAlterObject();
         case 6:
            return ((ForeignKeyDefinition)this.ao.getAlterObject()).getName();
         case 7:
            return (String)this.ao.getAlterObject();
         case 8:
            return (String)this.ao.getAlterObject();
         case 9:
            return ((PrimaryKeyDefinition)this.ao.getAlterObject()).getName();
         case 10:
            return ((IndexDefinition)this.ao.getAlterObject()).getName();
         case 11:
            return (String)this.ao.getAlterObject();
         default:
            throw new IllegalArgumentException(
               "getConstraintName() cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public int getFKConstraint() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 6:
            return ((ForeignKeyDefinition)this.ao.getAlterObject()).getConstraints();
         default:
            throw new IllegalArgumentException(
               "getFKConstraint() cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public List<String> getFKLocalColumns() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 6:
            return this.fkLocCols;
         default:
            throw new IllegalArgumentException(
               "getFKLocalColumns() cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public List<String> getFKReferenceColumns() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 6:
            return this.fkRefCols;
         default:
            throw new IllegalArgumentException(
               "getFKReferenceColumns() cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public String getFKMasterTableName() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 6:
            return ((ForeignKeyDefinition)this.ao.getAlterObject()).getMasterTableName();
         default:
            throw new IllegalArgumentException(
               "getMasterTableName() cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public List<String> getUniqueCols() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 4:
            return ((UniqueKeyDefinition)this.ao.getAlterObject()).getColumns();
         default:
            throw new IllegalArgumentException("getUniqueCols() cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation");
      }
   }

   @Deprecated
   @Override
   public void setUniqueCols(List<String> columnNames) {
      this.checkForMultipleOperations();
      validateColNames(columnNames, "UNIQUE_COLS", this.ao.getOperationType());
      switch (this.ao.getOperationType()) {
         case 4:
            for (String columnName : columnNames) {
               ((UniqueKeyDefinition)this.ao.getAlterObject()).addColumn(columnName);
            }

            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException("getUniqueCols() cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation");
      }
   }

   @Override
   public boolean isValid() {
      return this.isValid;
   }

   @Deprecated
   @Override
   public boolean isBidirectional() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 6:
            return ((ForeignKeyDefinition)this.ao.getAlterObject()).isBidirectional();
         default:
            throw new IllegalArgumentException(
               "isBidirectional() cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setBidirectional(boolean isbidirectional) {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 6:
            ((ForeignKeyDefinition)this.ao.getAlterObject()).setBidirectional(isbidirectional);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setBidirectional() cannot be used/invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public AllowedValues getAllowedValues() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).getAllowedValues();
         default:
            throw new IllegalArgumentException(
               "getAllowedValues() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setAllowedValues(AllowedValues alValues) {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            ((ColumnDefinition)this.ao.getAlterObject()).setAllowedValues(alValues);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setAllowedValues(allowedValues) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public String getDisplayName() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).getDisplayName();
         default:
            throw new IllegalArgumentException(
               "getDisplayName() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setDisplayName(String dispName) {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            ((ColumnDefinition)this.ao.getAlterObject()).setDisplayName(dispName);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setDisplayName(dispName) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public UniqueValueGeneration getUniqueValueGeneration() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).getUniqueValueGeneration();
         default:
            throw new IllegalArgumentException(
               "getUniqueValueGeneration() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setUniqueValueGeneration(UniqueValueGeneration uvg) {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            ((ColumnDefinition)this.ao.getAlterObject()).setUniqueValueGeneration(uvg);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setUniqueValueGeneration(uvg) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   public static String getOperationString(int operationType) {
      switch (operationType) {
         case 1:
            return "ADD COLUMN";
         case 2:
            return "MODIFY COLUMN";
         case 3:
            return "DELETE COLUMN";
         case 4:
            return "ADD UNIQUE KEY";
         case 5:
            return "DELETE UNIQUE KEY";
         case 6:
            return "ADD FOREIGN KEY";
         case 7:
            return "DELETE FOREIGN KEY";
         case 8:
            return "DELETE PRIMARY KEY";
         case 9:
            return "ADD PRIMARY KEY";
         case 10:
            return "ADD INDEX";
         case 11:
            return "DELETE_INDEX";
         case 12:
            return "RENAME COLUMN";
         case 13:
            return "RENAME TABLE";
         case 14:
            return "MODIFY FOREIGN KEY";
         case 15:
            return "MODIFY UNIQUE KEY";
         case 16:
            return "MODIFY INDEX";
         case 17:
            return "MODIFY PRIMARY KEY";
         case 18:
            return "MODIFY TABLE ATTRIBUTES";
         case 19:
            return "ADD DYNAMIC COLUMN";
         case 20:
            return "DELETE DYNAMIC COLUMN";
         case 21:
            return "MODIFY DYNAMIC COLUMN";
         case 22:
            return "RENAME DYNAMIC COLUMN";
         default:
            return "NONE";
      }
   }

   @Override
   public String toString() {
      StringBuffer buffer = new StringBuffer("\n<AlterTableQuery TABLE_NAME=\"");
      buffer.append(this.tableName);
      buffer.append("\">");
      int index = 1;

      for (AlterOperation alterOperation : this.alterOperations) {
         buffer.append("\n\t<AlterOperation-");
         buffer.append(index++);
         buffer.append(" ");
         buffer.append(alterOperation);
         buffer.append("/>");
      }

      buffer.append("\n</AlterTableQuery>");
      return buffer.toString();
   }

   @Deprecated
   @Override
   public String getDescription() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            return ((ColumnDefinition)this.ao.getAlterObject()).getDescription();
         default:
            throw new IllegalArgumentException(
               "getDescription() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setDescription(String descrip) {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 1:
         case 2:
            ((ColumnDefinition)this.ao.getAlterObject()).setDescription(descrip);
            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setDescription(descrip) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public void setIndexColumns(List<String> columnNames) {
      this.checkForMultipleOperations();
      validateColNames(columnNames, "INDEX_COLUMNS", 10);
      switch (this.ao.getOperationType()) {
         case 10:
            for (String columnName : columnNames) {
               ColumnDefinition cd = new ColumnDefinition();
               cd.setColumnName(columnName);
               ((IndexDefinition)this.ao.getAlterObject()).addIndexColumnDefinition(new IndexColumnDefinition(cd));
            }

            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setIndexColumns(columnNames) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public List<String> getIndexColumns() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 10:
            return ((IndexDefinition)this.ao.getAlterObject()).getColumns();
         default:
            throw new IllegalArgumentException(
               "getIndexColumns() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Deprecated
   @Override
   public List<String> getPKColumns() {
      this.checkForMultipleOperations();
      switch (this.ao.getOperationType()) {
         case 9:
            return ((PrimaryKeyDefinition)this.ao.getAlterObject()).getColumnList();
         default:
            throw new IllegalArgumentException("getPKColumns() method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation");
      }
   }

   @Deprecated
   @Override
   public void setPKColumns(List<String> columnNames) {
      this.checkForMultipleOperations();
      validateColNames(columnNames, "PK_COLUMN_NAMES", 9);
      switch (this.ao.getOperationType()) {
         case 9:
            for (String columnName : columnNames) {
               ((PrimaryKeyDefinition)this.ao.getAlterObject()).addColumnName(columnName);
            }

            this.isValid = false;
            return;
         default:
            throw new IllegalArgumentException(
               "setPKColumns(columnNames) method cannot be invoked for [" + getOperationString(this.ao.getOperationType()) + "] operation"
            );
      }
   }

   @Override
   public void setIsExecutable(boolean isExecutable) {
      this.isExec = isExecutable;
   }

   @Override
   public boolean isExecutable() {
      return this.isExec;
   }

   @Override
   public void addColumn(ColumnDefinition colDef) throws QueryConstructionException {
      this.checkIfSupported("addColumn(colDef)");
      if (colDef.isUnique()) {
         throw new IllegalArgumentException("To Add a unique column, use the alternate addColumn(colDef, uniqueKeyName) API");
      } else {
         colDef.setTableName(this.tableName);
         AlterOperation alterOperation = new AlterOperation(this.tableName, 1, colDef);
         this.alterOperations.add(alterOperation);
         this.isValid = false;
      }
   }

   @Override
   public void addColumn(ColumnDefinition colDef, String ukName) throws QueryConstructionException {
      this.checkIfSupported("addColumn(colDef, ukName)");
      if (colDef.isUnique()) {
         colDef.setUnique(false);
         this.addColumn(colDef);
         UniqueKeyDefinition ukDef = new UniqueKeyDefinition();
         ukDef.setName(ukName);
         ukDef.addColumn(colDef.getColumnName());
         this.addUniqueKey(ukDef);
      } else {
         LOGGER.log(Level.WARNING, "To add a non-unique column, use the alternate addColumn(colDef) API.");
         this.addColumn(colDef);
      }

      this.isValid = false;
   }

   @Override
   public void renameColumn(String existingColumnName, String newColumnName) throws QueryConstructionException {
      this.checkIfSupported("renameColumn(existingColumnName, newColumnName)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 12, new String[]{existingColumnName, newColumnName});
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void renameDynamicColumn(String existingColumnName, String newColumnName) throws QueryConstructionException {
      this.checkIfSupported("renameColumn(existingColumnName, newColumnName)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 22, new String[]{existingColumnName, newColumnName});
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   private int handleConstraints(String columnName, boolean dropConstraints) throws QueryConstructionException {
      int extraOperations = 0;
      if (this.td.getPrimaryKey().getColumnList().contains(columnName)) {
         throw new UnsupportedOperationException("Column(s) [" + columnName + "] participating in a Primary key cannot be dropped.");
      } else {
         if (this.td.getIndexes() != null) {
            for (IndexDefinition idx : this.td.getIndexes()) {
               if (idx.getColumns().contains(columnName)) {
                  if (!dropConstraints) {
                     throw new QueryConstructionException(
                        "An Index ["
                           + idx
                           + "] is defined based on this column. This column cannot be dropped unless its dependent constraints/indexes are dropped."
                     );
                  }

                  this.dropIndex(idx.getName());
                  extraOperations++;
               }
            }
         }

         for (ForeignKeyDefinition fkd : this.td.getForeignKeyList()) {
            if (fkd.getFkColumns().contains(columnName)) {
               if (!dropConstraints) {
                  throw new QueryConstructionException(
                     "A ForeignKey ["
                        + fkd
                        + "] is defined based on this column. This column cannot be dropped unless its dependent constraints/indexes are dropped."
                  );
               }

               this.removeForeignKey(fkd.getName());
               extraOperations++;
            }
         }

         if (this.td.getUniqueKeys() != null) {
            for (UniqueKeyDefinition uk : this.td.getUniqueKeys()) {
               if (uk.getColumns().contains(columnName)) {
                  if (!dropConstraints) {
                     throw new QueryConstructionException(
                        "An UniqueKey ["
                           + uk
                           + "] is defined based on this column. This column cannot be dropped unless its dependent constraints/indexes are dropped."
                     );
                  }

                  this.removeUniqueKey(uk.getName());
                  extraOperations++;
               }
            }
         }

         return extraOperations;
      }
   }

   @Override
   public void removeColumn(String columnName) throws QueryConstructionException {
      this.removeColumn(columnName, false);
   }

   @Override
   public void removeColumn(String columnName, boolean dropDependentConstraints) throws QueryConstructionException {
      this.checkIfSupported("removeColumn(columnName)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 3, columnName);
      alterOperation.setIsConstraintNeedToBeDropped(dropDependentConstraints);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void modifyColumn(String columnName, ColumnDefinition newColDef) throws QueryConstructionException {
      this.checkIfSupported("modifyColumn(columnName, newColDef)");
      if (columnName != null && columnName.equals(newColDef.getColumnName())) {
         newColDef.setTableName(this.tableName);
         AlterOperation alterOperation = new AlterOperation(this.tableName, 2, newColDef);
         this.alterOperations.add(alterOperation);
         this.isValid = false;
      } else {
         throw new IllegalArgumentException(
            "Given columnName [" + columnName + "] and the columnName in newColumnDefinition [" + newColDef + "] should be same."
         );
      }
   }

   @Override
   public void modifyColumn(String columnName, ColumnDefinition newColDef, String ukName) throws QueryConstructionException {
      this.checkIfSupported("modifyColumn(columnName, newColDef, ukName)");
      if (columnName != null && columnName.equals(newColDef.getColumnName())) {
         this.modifyColumn(columnName, newColDef);
         if (newColDef.isUnique()) {
            UniqueKeyDefinition ukDef = new UniqueKeyDefinition();
            ukDef.setName(ukName);
            ukDef.addColumn(columnName);
            this.addUniqueKey(ukDef);
         } else {
            LOGGER.log(
               Level.WARNING, "Since the uniqueness is set to false in newColumnDefinition [" + newColDef + "], the given ukName [" + ukName + "] is not used."
            );
         }

         this.isValid = false;
      } else {
         throw new IllegalArgumentException(
            "Given columnName [" + columnName + "] and the columnName in newColumnDefinition [" + newColDef + "] should be same."
         );
      }
   }

   private void validateForDelPK(String delPKName) throws QueryConstructionException {
      if (!this.td.getPrimaryKey().getName().equals(delPKName)) {
         throw new QueryConstructionException(
            "The constraint-name given in the modify PK :: ["
               + delPKName
               + "] should be same as that in the TableDefinition's PK :: ["
               + this.td.getPrimaryKey()
               + "]"
         );
      } else {
         try {
            List fks = MetaDataUtil.getReferringForeignKeyDefinitions(this.tableName);
            if (fks != null) {
               for (Object o : fks) {
                  ForeignKeyDefinition fk = (ForeignKeyDefinition)o;

                  for (String colName : this.td.getPrimaryKey().getColumnList()) {
                     if (fk.getFkRefColumns().contains(colName)) {
                        throw new QueryConstructionException(
                           "This column [" + colName + "] is being referred by this FK [" + fk + "], hence this PK cannot be modified."
                        );
                     }
                  }
               }
            }
         } catch (MetaDataException var8) {
            throw new QueryConstructionException("Exception occurred while validating for modifyPrimaryKey");
         }
      }
   }

   private void validateForAddPK(PrimaryKeyDefinition pkDef) throws QueryConstructionException {
      if (!this.td.getPrimaryKey().getName().equals(pkDef.getName())) {
         throw new QueryConstructionException(
            "The constraint-name given in the modify PK :: ["
               + pkDef.getName()
               + "] should be same as that in the TableDefinition's PK :: ["
               + this.td.getPrimaryKey()
               + "]"
         );
      } else {
         validateColNames(pkDef.getColumnList(), "PRIMARY_KEY_COLUMN_NAMES", 8);
      }
   }

   @Override
   public void addPrimaryKey(PrimaryKeyDefinition pkDef) throws QueryConstructionException {
      this.checkIfSupported("addPrimaryKey(pkDef)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 9, pkDef);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void removePrimaryKey(String oldPKName) throws QueryConstructionException {
      this.checkIfSupported("removePrimaryKey(pkDef)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 8, oldPKName);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void modifyPrimaryKey(PrimaryKeyDefinition pkDef) throws QueryConstructionException {
      this.initTD(this.tableName);
      this.modifyPrimaryKey(this.td.getPrimaryKey().getName(), pkDef);
   }

   @Override
   public void modifyPrimaryKey(String oldPKName, PrimaryKeyDefinition pkDef) throws QueryConstructionException {
      this.checkIfSupported("modifyPrimaryKey(pkDef)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 17, new Object[]{oldPKName, pkDef});
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void modifyForeignKey(ForeignKeyDefinition fkDef) {
      this.checkIfSupported("modifyForeignKey(fkDef)");
      fkDef.setSlaveTableName(this.tableName);
      AlterOperation alterOperation = new AlterOperation(this.tableName, 14, fkDef);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void modifyUniqueKey(UniqueKeyDefinition ukDef) {
      this.checkIfSupported("modifyUniqueKey(ukDef)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 15, ukDef);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void modifyIndex(IndexDefinition idxDef) {
      this.checkIfSupported("modifyIndex(idxDef)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 16, idxDef);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   private void checkForDuplicateUK(UniqueKeyDefinition ukDef) throws QueryConstructionException {
      if (this.isSameElements(this.td.getPrimaryKey().getColumnList(), ukDef.getColumns())) {
         throw new QueryConstructionException("Primary Key is defined for the same set of columns, hence this UK cannot be added :: " + ukDef);
      } else {
         if (this.td.getUniqueKeys() != null) {
            for (UniqueKeyDefinition uk : this.td.getUniqueKeys()) {
               if (this.isSameElements(uk.getColumns(), ukDef.getColumns())) {
                  throw new QueryConstructionException(
                     "Already a Unique Key [" + uk + "] is defined for the same set of columns, hence this UK cannot be added :: " + ukDef
                  );
               }
            }
         }
      }
   }

   private boolean isSameElements(List<String> cols1, List<String> cols2) {
      if (cols1.size() != cols2.size()) {
         return false;
      } else {
         for (int index = 0; index < cols1.size(); index++) {
            if (!cols1.get(index).equals(cols2.get(index))) {
               return false;
            }
         }

         return true;
      }
   }

   @Override
   public void addUniqueKey(UniqueKeyDefinition ukDef) throws QueryConstructionException {
      this.checkIfSupported("addUniqueKey(ukDef)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 4, ukDef);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void removeUniqueKey(String ukName) throws QueryConstructionException {
      this.checkIfSupported("removeUniqueKey(ukName)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 5, ukName);
      this.alterOperations.add(0, alterOperation);
      this.isValid = false;
   }

   @Override
   public void addForeignKey(ForeignKeyDefinition fkDef) throws QueryConstructionException {
      this.checkIfSupported("addForeignKey(fkDef)");
      fkDef.setSlaveTableName(this.tableName);
      AlterOperation alterOperation = new AlterOperation(this.tableName, 6, fkDef);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   private void validateForRemoveFK(String fkName) throws QueryConstructionException {
      try {
         if (PersonalityConfigurationUtil.isFKPartOfPersonality(fkName)) {
            throw new QueryConstructionException(
               "This foreign key cannot be removed, since the ForeignKey ["
                  + fkName
                  + "] of the table ["
                  + this.tableName
                  + "] is participating in the personality."
            );
         }
      } catch (DataAccessException var3) {
         throw new QueryConstructionException("Exception occurred while check whether this foreignkey participates in any personality", var3);
      }
   }

   @Override
   public void removeForeignKey(String fkName) throws QueryConstructionException {
      this.checkIfSupported("removeForeignKey(fkName)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 7, fkName);
      this.alterOperations.add(0, alterOperation);
      this.isValid = false;
   }

   @Override
   public void addIndex(IndexDefinition idxDef) throws QueryConstructionException {
      this.checkIfSupported("addIndex(idxDef)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 10, idxDef);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void dropIndex(String idxName) throws QueryConstructionException {
      this.checkIfSupported("dropIndex(idxName)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 11, idxName);
      this.alterOperations.add(0, alterOperation);
      this.isValid = false;
   }

   @Override
   public void renameTable(String newTableName) throws QueryConstructionException {
      this.checkIfSupported("renameTable(newTableName)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 13, newTableName);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   @Override
   public void setRevertFlag(boolean revertFlag) {
      this.isRevert = revertFlag;
   }

   @Override
   public boolean isRevert() {
      return this.isRevert;
   }

   private void checkIfSupported(String methodName) {
      if (!this.hasMultipleAlterations) {
         throw new UnsupportedOperationException(
            "This "
               + methodName
               + " API cannot be used on a AlterTableQuery object which is constructed using a deprecated constructor. Please use the other constructor which has the tableName alone as the argument."
         );
      }
   }

   @Override
   public List<AlterOperation> getAlterOperations() {
      return this.alterOperations;
   }

   private void checkForMultipleOperations() {
      if (this.alterOperations.size() > 1) {
         throw new IllegalStateException(
            "This AlterTableQuery object has multiple Alter Operations, hence old deprecated AlterTableQuery APIs are not allowed."
         );
      } else {
         this.ao = this.alterOperations.get(0);
      }
   }

   @Override
   public void setTableDefinition(TableDefinition tableDefinition) {
      this.td = tableDefinition;
      if (!this.tableName.equals(this.td.getTableName()) && this.tableName.equalsIgnoreCase(this.td.getTableName())) {
         this.tableName = this.td.getTableName();
      }
   }

   @Override
   public void modifyTableAttributes(Properties tableProp) {
      this.checkIfSupported("modifyTableAttributes(tableProp)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 18, tableProp);
      this.alterOperations.add(0, alterOperation);
      this.isValid = false;
   }

   @Override
   public void addDynamicColumn(ColumnDefinition colDef) throws QueryConstructionException {
      this.checkIfSupported("addDynamicColumn(colDef)");
      if (this.alterOperations.size() != 0) {
         throw new QueryConstructionException("Multiple operations are not supported along with addDynamicColumn");
      } else {
         colDef.setTableName(this.tableName);
         AlterOperation alterOperation = new AlterOperation(this.tableName, 19, colDef);
         this.alterOperations.add(alterOperation);
         this.isValid = false;
      }
   }

   @Override
   public void modifyDynamicColumn(String columnName, ColumnDefinition newColDef) throws QueryConstructionException {
      this.checkIfSupported("modifyDynamicColumn(columnName, newColDef)");
      if (columnName != null && columnName.equals(newColDef.getColumnName())) {
         newColDef.setTableName(this.tableName);
         AlterOperation alterOperation = new AlterOperation(this.tableName, 21, newColDef);
         this.alterOperations.add(alterOperation);
         this.isValid = false;
      } else {
         throw new IllegalArgumentException(
            "Given columnName [" + columnName + "] and the columnName in newColumnDefinition [" + newColDef + "] should be same."
         );
      }
   }

   @Override
   public void removeDynamicColumn(String columnName) throws QueryConstructionException {
      this.removeDynamicColumn(columnName, false);
   }

   @Override
   public void removeDynamicColumn(String columnName, boolean dropDependentConstraints) throws QueryConstructionException {
      this.checkIfSupported("removeDynamicColumn(columnName)");
      AlterOperation alterOperation = new AlterOperation(this.tableName, 20, columnName);
      alterOperation.setIsConstraintNeedToBeDropped(dropDependentConstraints);
      this.alterOperations.add(alterOperation);
      this.isValid = false;
   }

   static void validateFKColums(List fkColDefs) {
      for (Object fkCol : fkColDefs) {
         ForeignKeyColumnDefinition fkcoldef = (ForeignKeyColumnDefinition)fkCol;
         if (fkcoldef.getLocalColumnDefinition().isDynamic()) {
            throw new IllegalArgumentException("Local Column cannot be a dynamic column");
         }

         if (fkcoldef.getReferencedColumnDefinition().isDynamic()) {
            throw new IllegalArgumentException("Referenced Column cannot be a dynamic column");
         }
      }
   }

   @Override
   public TableDefinition getTableDefinition() {
      return this.td;
   }
}
