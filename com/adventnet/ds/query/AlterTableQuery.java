package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.AllowedValues;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import java.util.List;
import java.util.Properties;

public interface AlterTableQuery {
   int ADD_COLUMN = 1;
   int MODIFY_COLUMN = 2;
   int DELETE_COLUMN = 3;
   int ADD_UNIQUE_KEY = 4;
   int DELETE_UNIQUE_KEY = 5;
   int ADD_FOREIGN_KEY = 6;
   int DELETE_FOREIGN_KEY = 7;
   /** @deprecated */
   int DELETE_PRIMARY_KEY = 8;
   /** @deprecated */
   int ADD_PRIMARY_KEY = 9;
   int ADD_INDEX = 10;
   int DELETE_INDEX = 11;
   int RENAME_COLUMN = 12;
   int RENAME_TABLE = 13;
   int MODIFY_FOREIGN_KEY = 14;
   int MODIFY_UNIQUE_KEY = 15;
   int MODIFY_INDEX = 16;
   int MODIFY_PRIMARY_KEY = 17;
   int MODIFY_TABLE_ATTRIBUTES = 18;
   int ADD_DYNAMIC_COLUMN = 19;
   int DELETE_DYNAMIC_COLUMN = 20;
   int MODIFY_DYNAMIC_COLUMN = 21;
   int RENAME_DYNAMIC_COLUMN = 22;

   /** @deprecated */
   int getOperationType();

   String getTableName();

   /** @deprecated */
   String getColumnName();

   /** @deprecated */
   String getNewColumnName();

   /** @deprecated */
   String getDescription();

   /** @deprecated */
   String getDataType();

   /** @deprecated */
   Object getDefaultValue();

   /** @deprecated */
   int getMaxLength();

   /** @deprecated */
   boolean isNullable();

   /** @deprecated */
   boolean isUnique();

   boolean isValid();

   /** @deprecated */
   String getConstraintName();

   /** @deprecated */
   int getFKConstraint();

   /** @deprecated */
   List<String> getFKLocalColumns();

   /** @deprecated */
   List<String> getFKReferenceColumns();

   /** @deprecated */
   String getFKMasterTableName();

   /** @deprecated */
   List<String> getUniqueCols();

   /** @deprecated */
   boolean isBidirectional();

   /** @deprecated */
   List<String> getIndexColumns();

   /** @deprecated */
   List<String> getPKColumns();

   /** @deprecated */
   AllowedValues getAllowedValues();

   /** @deprecated */
   String getDisplayName();

   /** @deprecated */
   UniqueValueGeneration getUniqueValueGeneration();

   /** @deprecated */
   void setPKColumns(List<String> var1);

   /** @deprecated */
   void setIndexColumns(List<String> var1);

   /** @deprecated */
   void setColumnName(String var1);

   /** @deprecated */
   void setNewColumnName(String var1);

   /** @deprecated */
   void setDescription(String var1);

   /** @deprecated */
   void setMaxLength(int var1);

   /** @deprecated */
   void setDataType(String var1);

   /** @deprecated */
   void setNullable(boolean var1);

   /** @deprecated */
   void setAllowedValues(AllowedValues var1);

   /** @deprecated */
   void setDisplayName(String var1);

   /** @deprecated */
   void setUniqueValueGeneration(UniqueValueGeneration var1);

   /** @deprecated */
   void setUnique(boolean var1);

   /** @deprecated */
   void setDefaultValue(Object var1);

   /** @deprecated */
   void setUniqueCols(List<String> var1);

   /** @deprecated */
   void setConstraintName(String var1);

   /** @deprecated */
   void setFKConstraint(int var1);

   /** @deprecated */
   void setFKLocalColumns(List<String> var1);

   /** @deprecated */
   void setFKReferenceColumns(List<String> var1);

   /** @deprecated */
   void setFKMasterTableName(String var1);

   /** @deprecated */
   void setBidirectional(boolean var1);

   void validate() throws QueryConstructionException;

   void setIsExecutable(boolean var1);

   boolean isExecutable();

   /** @deprecated */
   int getPrecision();

   /** @deprecated */
   void setPrecision(int var1);

   void addColumn(ColumnDefinition var1) throws QueryConstructionException;

   void addColumn(ColumnDefinition var1, String var2) throws QueryConstructionException;

   void renameColumn(String var1, String var2) throws QueryConstructionException;

   void removeColumn(String var1) throws QueryConstructionException;

   void removeColumn(String var1, boolean var2) throws QueryConstructionException;

   void modifyColumn(String var1, ColumnDefinition var2) throws QueryConstructionException;

   void modifyColumn(String var1, ColumnDefinition var2, String var3) throws QueryConstructionException;

   void modifyPrimaryKey(PrimaryKeyDefinition var1) throws QueryConstructionException;

   void modifyPrimaryKey(String var1, PrimaryKeyDefinition var2) throws QueryConstructionException;

   void modifyForeignKey(ForeignKeyDefinition var1);

   void modifyUniqueKey(UniqueKeyDefinition var1);

   void modifyIndex(IndexDefinition var1);

   void addUniqueKey(UniqueKeyDefinition var1) throws QueryConstructionException;

   void removeUniqueKey(String var1) throws QueryConstructionException;

   void addForeignKey(ForeignKeyDefinition var1) throws QueryConstructionException;

   void removeForeignKey(String var1) throws QueryConstructionException;

   void addIndex(IndexDefinition var1) throws QueryConstructionException;

   void dropIndex(String var1) throws QueryConstructionException;

   void renameTable(String var1) throws QueryConstructionException;

   List<AlterOperation> getAlterOperations();

   void setRevertFlag(boolean var1);

   boolean isRevert();

   void setTableDefinition(TableDefinition var1);

   TableDefinition getTableDefinition();

   void modifyTableAttributes(Properties var1);

   void addPrimaryKey(PrimaryKeyDefinition var1) throws QueryConstructionException;

   void removePrimaryKey(String var1) throws QueryConstructionException;

   void addDynamicColumn(ColumnDefinition var1) throws QueryConstructionException;

   void modifyDynamicColumn(String var1, ColumnDefinition var2) throws QueryConstructionException;

   void renameDynamicColumn(String var1, String var2) throws QueryConstructionException;

   void removeDynamicColumn(String var1) throws QueryConstructionException;

   void removeDynamicColumn(String var1, boolean var2) throws QueryConstructionException;
}
