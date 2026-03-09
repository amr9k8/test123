package com.adventnet.ds.query.template;

import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.persistence.template.TemplateUtil;
import java.util.List;
import java.util.Properties;

public class AlterQueryInstanceWrapper implements AlterTableQuery {
   private AlterTableQuery template_aq = null;
   private String instanceId = null;

   public AlterQueryInstanceWrapper(AlterTableQuery template_aq, String instanceId) {
      this.template_aq = template_aq;
      if (instanceId == null) {
         throw new IllegalArgumentException("InstanceId cannot be NULL");
      } else {
         this.instanceId = instanceId;
      }
   }

   @Override
   public int getOperationType() {
      return this.template_aq.getOperationType();
   }

   @Override
   public String getTableName() {
      return TemplateUtil.getTableName(this.template_aq.getTableName(), this.instanceId);
   }

   @Override
   public String getColumnName() {
      return this.template_aq.getColumnName();
   }

   @Override
   public String getNewColumnName() {
      return this.template_aq.getNewColumnName();
   }

   @Override
   public String getDescription() {
      return this.template_aq.getDescription();
   }

   @Override
   public String getDataType() {
      return this.template_aq.getDataType();
   }

   @Override
   public Object getDefaultValue() {
      return this.template_aq.getDefaultValue();
   }

   @Override
   public int getMaxLength() {
      return this.template_aq.getMaxLength();
   }

   @Override
   public boolean isNullable() {
      return this.template_aq.isNullable();
   }

   @Override
   public boolean isUnique() {
      return this.template_aq.isUnique();
   }

   @Override
   public boolean isValid() {
      return this.template_aq.isValid();
   }

   @Override
   public String getConstraintName() {
      String constName = this.template_aq.getConstraintName();
      if (constName == null) {
         return constName;
      } else {
         switch (this.template_aq.getOperationType()) {
            case 4:
            case 5:
            case 15:
               return TemplateUtil.getUKDefnName(constName, this.instanceId);
            case 6:
            case 7:
            case 14:
               throw new UnsupportedOperationException("FK operations not supported");
            case 8:
            case 9:
            case 17:
               return TemplateUtil.getPKDefnName(constName, this.instanceId);
            case 10:
            case 11:
            case 16:
               return TemplateUtil.getIndexDefnName(constName, this.instanceId);
            case 12:
            case 13:
            default:
               return constName;
         }
      }
   }

   @Override
   public int getFKConstraint() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public List getFKLocalColumns() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public List getFKReferenceColumns() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public String getFKMasterTableName() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public List getUniqueCols() {
      return this.template_aq.getUniqueCols();
   }

   @Override
   public boolean isBidirectional() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public List getIndexColumns() {
      return this.template_aq.getIndexColumns();
   }

   @Override
   public List getPKColumns() {
      return this.template_aq.getPKColumns();
   }

   @Override
   public AllowedValues getAllowedValues() {
      return this.template_aq.getAllowedValues();
   }

   @Override
   public String getDisplayName() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public UniqueValueGeneration getUniqueValueGeneration() {
      return this.template_aq.getUniqueValueGeneration();
   }

   @Override
   public void setIndexColumns(List columnNames) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setPKColumns(List columnNames) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setColumnName(String arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setNewColumnName(String arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setDescription(String arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setMaxLength(int arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setDataType(String arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setNullable(boolean arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setAllowedValues(AllowedValues arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setDisplayName(String arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setUniqueValueGeneration(UniqueValueGeneration arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setUnique(boolean arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setDefaultValue(Object arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setUniqueCols(List columnNames) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setConstraintName(String arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setFKConstraint(int arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setFKLocalColumns(List columnNames) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setFKReferenceColumns(List columnNames) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setFKMasterTableName(String arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setBidirectional(boolean arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void validate() throws QueryConstructionException {
      this.template_aq.validate();
   }

   @Override
   public TableDefinition getTableDefinition() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setTableDefinition(TableDefinition arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setIsExecutable(boolean arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public boolean isExecutable() {
      return this.template_aq.isExecutable();
   }

   @Override
   public int getPrecision() {
      return this.template_aq.getPrecision();
   }

   @Override
   public void setPrecision(int arg0) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void addColumn(ColumnDefinition colDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void renameColumn(String columnName, String newColumnName) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void removeColumn(String columnName) {
      this.removeColumn(columnName, false);
   }

   @Override
   public void removeColumn(String columnName, boolean dropDependentConstraints) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void modifyColumn(String columnName, ColumnDefinition newColDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void modifyPrimaryKey(PrimaryKeyDefinition pkDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void modifyPrimaryKey(String oldPKName, PrimaryKeyDefinition pkDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void modifyForeignKey(ForeignKeyDefinition fkDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void modifyIndex(IndexDefinition idxDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void modifyUniqueKey(UniqueKeyDefinition ukDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void addUniqueKey(UniqueKeyDefinition ukDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void removeUniqueKey(String ukName) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void addForeignKey(ForeignKeyDefinition fkDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void removeForeignKey(String fkName) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void addIndex(IndexDefinition idxDef) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void dropIndex(String idxName) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void renameTable(String newTableName) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public List<AlterOperation> getAlterOperations() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void addColumn(ColumnDefinition colDef, String ukName) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void modifyColumn(String columnName, ColumnDefinition newColDef, String ukName) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void setRevertFlag(boolean revertFlag) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public boolean isRevert() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void modifyTableAttributes(Properties tableProp) {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void addPrimaryKey(PrimaryKeyDefinition pkDef) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void removePrimaryKey(String oldPKName) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void addDynamicColumn(ColumnDefinition colDef) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void removeDynamicColumn(String columnName) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void removeDynamicColumn(String columnName, boolean dropDependentConstraints) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void modifyDynamicColumn(String columnName, ColumnDefinition newColDef) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public void renameDynamicColumn(String existingColumnName, String newColumnName) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported yet.");
   }
}
