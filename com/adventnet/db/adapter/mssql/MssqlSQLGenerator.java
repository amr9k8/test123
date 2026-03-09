package com.adventnet.db.adapter.mssql;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.BulkInsertObject;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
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
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CommonTableExpression;
import com.adventnet.ds.query.CreateTableLike;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.IndexHintClause;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.LocaleColumn;
import com.adventnet.ds.query.Operation;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.zoho.conf.Configuration;
import com.zoho.mickey.api.DataTypeUtil;
import java.sql.SQLException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MssqlSQLGenerator extends Ansi92SQLGenerator {
   static final Logger OUT = Logger.getLogger(MssqlSQLGenerator.class.getName());
   protected String collation_string = " COLLATE SQL_Latin1_General_CP1_CI_AS";
   String toggle_collation_string = "COLLATE SQL_Latin1_General_CP1_CS_AS";
   boolean isDBCaseSensitive = true;
   protected boolean isDBMigrationRunning = false;
   private boolean treatCharAsNChar = false;
   private static boolean isTextDataTypeDeprecated = false;
   private boolean supportFilteredUniqueIndex;
   private boolean supportForOffsetAndFetch;
   private MssqlSQLGenerator.Mssql2005SQLGenerator sql2005Gen = new MssqlSQLGenerator.Mssql2005SQLGenerator();
   private MssqlSQLGenerator.Mssql2008SQLGenerator sql2008Gen = new MssqlSQLGenerator.Mssql2008SQLGenerator();
   private boolean supportsEncryption = false;
   private String certificateName = null;
   private String symmKeyName = null;
   private String masterkeyPass = null;
   private String symmkeyAlgo = null;
   private String symmkeyAlgo_alt = null;
   private String certificateSub = null;
   private String identityValue = null;
   private String keySource = null;
   private boolean rowGuidEnable = false;

   @Override
   public String getToggleCollation() {
      return this.toggle_collation_string;
   }

   @Override
   public boolean isDBCS() {
      return this.isDBCaseSensitive;
   }

   void treatCharAsNChar() {
      this.treatCharAsNChar = true;
   }

   public boolean isCharTreatedAsNChar() {
      return this.treatCharAsNChar;
   }

   public void setCollation(String collationStr) {
      this.collation_string = " COLLATE " + collationStr;
      OUT.log(Level.FINE, "collationString :: [{0}]", this.collation_string);
   }

   public void setIsDBCaseSensitive(boolean isDBCaseSensitive) {
      this.isDBCaseSensitive = isDBCaseSensitive;
      OUT.log(Level.FINE, "isDBCaseSensitive :: [{0}]", this.isDBCaseSensitive);
   }

   public void setToggleCollation(String toggleCollation) {
      this.toggle_collation_string = " COLLATE " + toggleCollation;
      OUT.log(Level.FINE, "toggle collation_string :: [{0}]", this.toggle_collation_string);
   }

   public MssqlSQLGenerator() {
      this.dbType = "mssql";
   }

   @Override
   public String getSQLForInsert(String tableName, String[] columnNames, SelectQuery query, InsertQueryImpl.Condition condition, TableDefinition td) throws QueryConstructionException {
      if (condition == null) {
         return super.getSQLForInsert(tableName, columnNames, query, condition, td);
      } else if (td == null) {
         OUT.log(Level.FINER, "Unknown table {0} specified for constructing SQL", tableName);
         throw new QueryConstructionException("Unknown table " + tableName);
      } else {
         List<String> dbSpecificColumnNames = new ArrayList<>();
         int i = 0;
         StringBuilder buffer = new StringBuilder(100);
         buffer.append("MERGE ");
         buffer.append(tableName + " ");
         buffer.append("AS TARGET USING (");
         String selectSQL = this.getSQLForSelect(query);
         buffer.append(selectSQL);
         buffer.append(") AS SOURCE(");
         Map<Column, Object> dyMap = new LinkedHashMap<>();

         for (int inc = 0; inc < columnNames.length; inc++) {
            String columnName = columnNames[inc];
            Column column = Column.getColumn(tableName, columnName);
            ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
            column.setDefinition(cd);
            column.setDataType(cd.getDataType());
            String dataType = column.getDataType();
            if (column.getDefinition() != null && column.getDefinition().isDynamic()) {
               dyMap.put(column, null);
            } else {
               String colName = this.getDBSpecificColumnName(column.getColumnName());
               buffer.append(colName);
               dbSpecificColumnNames.add(colName);
               if (inc != columnNames.length - 1 || !dyMap.isEmpty()) {
                  buffer.append(" ,");
               }
            }
         }

         StringBuilder dyColumnsBuffer = new StringBuilder();
         if (!dyMap.isEmpty()) {
            this.getDCSQLGeneratorForTable(tableName).getColumnsBufferForInsert(tableName, dyMap, dyColumnsBuffer);
            buffer.append((CharSequence)dyColumnsBuffer);

            for (String colName : dyColumnsBuffer.toString().split(",")) {
               dbSpecificColumnNames.add(colName.trim());
            }
         }

         buffer.append(") ");
         String conditionSQL = this.getSQLForOnDuplicateCondition(tableName, dbSpecificColumnNames.toArray(new String[dbSpecificColumnNames.size()]), condition);
         if (conditionSQL != null) {
            buffer.append(conditionSQL);
         }

         buffer.append(";");
         return buffer.toString();
      }
   }

   @Override
   public String getSQLForInsert(
      String tableName,
      String[] columnNames,
      List<Map<Column, Object>> values,
      int rowCount,
      InsertQueryImpl.Condition onDuplicateCondition,
      boolean hasDifferentPatternRowValues
   ) throws QueryConstructionException {
      if (onDuplicateCondition == null) {
         return super.getSQLForInsert(tableName, columnNames, values, rowCount, onDuplicateCondition, hasDifferentPatternRowValues);
      } else {
         List<String> dbSpecificColumnNames = new ArrayList<>();
         StringBuilder buffer = new StringBuilder(100);
         buffer.append("MERGE ");
         buffer.append(tableName + " ");
         buffer.append("AS TARGET USING (VALUES ");
         String valueBuffer = null;
         Map<Column, Object> dyMap = null;

         for (int j = 0; j < rowCount; j++) {
            if (hasDifferentPatternRowValues || valueBuffer == null) {
               dyMap = new LinkedHashMap<>();
               valueBuffer = this.getValueBuffer(tableName, values.get(j), dyMap);
            }

            if (j > 0) {
               buffer.append(",");
            }

            buffer.append("(" + valueBuffer + ")");
         }

         buffer.append(") AS SOURCE(");
         Set keys = values.get(0).keySet();
         Iterator itr = keys.iterator();

         while (itr.hasNext()) {
            Column column = (Column)itr.next();
            if (column.getDefinition() == null || !column.getDefinition().isDynamic()) {
               String colName = this.getDBSpecificColumnName(column.getColumnName());
               buffer.append(colName);
               dbSpecificColumnNames.add(colName);
               if (itr.hasNext() || !dyMap.isEmpty()) {
                  buffer.append(" ,");
               }
            }
         }

         StringBuilder dyColumnsBuffer = new StringBuilder();
         if (!dyMap.isEmpty()) {
            this.getDCSQLGeneratorForTable(tableName).getColumnsBufferForInsert(tableName, dyMap, dyColumnsBuffer);
            buffer.append((CharSequence)dyColumnsBuffer);

            for (String colName : dyColumnsBuffer.toString().split(",")) {
               dbSpecificColumnNames.add(colName.trim());
            }
         }

         buffer.append(") ");
         String conditionSQL = this.getSQLForOnDuplicateCondition(
            tableName, dbSpecificColumnNames.toArray(new String[dbSpecificColumnNames.size()]), onDuplicateCondition
         );
         if (conditionSQL != null) {
            buffer.append(conditionSQL);
         }

         buffer.append(";");
         return buffer.toString();
      }
   }

   @Override
   public String getSQLForOnDuplicateCondition(String tableName, String[] columnNames, InsertQueryImpl.Condition onDuplicateCondition) throws QueryConstructionException {
      String sql = "ON ";

      List<String> pkCols;
      try {
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         pkCols = td.getPrimaryKey().getColumnList();

         for (int i = 0; i < pkCols.size(); i++) {
            String columnName = this.getDBSpecificColumnName(pkCols.get(i));
            sql = sql + "TARGET." + columnName + " = SOURCE." + columnName;
            if (i != pkCols.size() - 1) {
               sql = sql + " AND ";
            }
         }
      } catch (MetaDataException var9) {
         throw new QueryConstructionException("Exception while fetching metadata info of table " + tableName, var9);
      }

      if (onDuplicateCondition == InsertQueryImpl.Condition.ON_DUPLICATE_PK_UPDATE) {
         sql = sql + " WHEN MATCHED THEN UPDATE SET ";

         for (int ix = 0; ix < columnNames.length; ix++) {
            String columnName = columnNames[ix];
            if (!pkCols.contains(columnName)) {
               columnName = this.getDBSpecificColumnName(columnName);
               sql = sql + "TARGET." + columnName + " = SOURCE." + columnName;
               if (ix != columnNames.length - 1) {
                  sql = sql + " ,";
               }
            }
         }
      }

      sql = sql + " WHEN NOT MATCHED BY TARGET THEN INSERT (";

      for (int ixx = 0; ixx < columnNames.length; ixx++) {
         String columnName = this.getDBSpecificColumnName(columnNames[ixx]);
         sql = sql + columnName;
         if (ixx != columnNames.length - 1) {
            sql = sql + " ,";
         }
      }

      sql = sql + ") VALUES (";

      for (int ixxx = 0; ixxx < columnNames.length; ixxx++) {
         String columnName = this.getDBSpecificColumnName(columnNames[ixxx]);
         sql = sql + "SOURCE." + columnName;
         if (ixxx != columnNames.length - 1) {
            sql = sql + " ,";
         }
      }

      return sql + ")";
   }

   @Override
   public String getSQLForLock(List tableList) throws QueryConstructionException {
      throw new UnsupportedOperationException("MssqlSQLGenerator: Lock SQL generation not supported for multiple tables");
   }

   @Override
   public String getSQLForLock(String tableName) throws QueryConstructionException {
      throw new UnsupportedOperationException("FireBirdSQLGenerator: Lock SQL generation not supported in MsSQL");
   }

   private void throwIfInvalidMaxLength(ColumnDefinition colDef) throws QueryConstructionException {
      boolean keyOrUnique = colDef.isKey() || colDef.isUnique();
      String dataType = colDef.getDataType();
      if (keyOrUnique && colDef.getMaxLength() > 4000 && (dataType.equals("CHAR") || dataType.equals("NCHAR") || dataType.equals("SCHAR"))) {
         throw new QueryConstructionException("Key or Unique Column size can not be more than 4000 characters");
      }
   }

   private String getSCHARDataTypeStr(int maxLength, boolean supportsEncryption) throws QueryConstructionException {
      if (supportsEncryption) {
         return "VARBINARY(MAX)";
      } else if (maxLength > 4000) {
         return "TEXT";
      } else {
         return maxLength == 0 ? "VARCHAR(50)" : "VARCHAR(" + maxLength + ")";
      }
   }

   private String getCHARDataTypeStr(int maxLength) throws QueryConstructionException {
      if (maxLength <= 4000 && maxLength != -1) {
         return maxLength == 0 ? "VARCHAR(50)" : "VARCHAR(" + maxLength + ")";
      } else {
         return isTextDataTypeDeprecated ? "VARCHAR(MAX)" : "TEXT";
      }
   }

   private String getNCHARDataTypeStr(int maxLength) throws QueryConstructionException {
      if (maxLength <= 4000 && maxLength != -1) {
         return maxLength == 0 ? "NVARCHAR(50)" : "NVARCHAR(" + maxLength + ")";
      } else {
         return isTextDataTypeDeprecated ? "NVARCHAR(MAX)" : "NTEXT";
      }
   }

   @Override
   protected String appendEscapeString(String valueStr, Column column, int comparator) {
      String escapeStr = this.getEscapeStringForSlash();
      return escapeStr != null ? valueStr + escapeStr : valueStr;
   }

   @Override
   public String getDBDataType(ColumnDefinition colDef) throws QueryConstructionException {
      String dataType = colDef.getDataType();
      if (DataTypeManager.getDataTypeDefinition(dataType) != null) {
         String baseType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
         if (baseType != null) {
            dataType = baseType;
         }
      }

      int maxLength = colDef.getMaxLength();
      int precision = colDef.getPrecision();
      String dataTypeStr = null;
      if (dataType.equals("CHAR") || dataType.equals("NCHAR") || dataType.equals("SCHAR")) {
         this.throwIfInvalidMaxLength(colDef);
      }

      if ("CHAR".equals(dataType) && !this.treatCharAsNChar) {
         return this.getCHARDataTypeStr(maxLength);
      } else if ("SCHAR".equals(dataType)) {
         return this.getSCHARDataTypeStr(maxLength, this.supportsEncryption);
      } else if (!"NCHAR".equals(dataType) && (!"CHAR".equals(dataType) || !this.treatCharAsNChar)) {
         if (dataType.equals("INTEGER")) {
            dataTypeStr = "INT";
         } else if (dataType.equals("BIGINT")) {
            dataTypeStr = "BIGINT";
         } else if (dataType.equals("TINYINT")) {
            dataTypeStr = "TINYINT";
         } else if (dataType.equals("FLOAT")) {
            if (maxLength == 0) {
               maxLength = 14;
            }

            dataTypeStr = "FLOAT (" + maxLength + ") ";
         } else if (dataType.equals("DOUBLE")) {
            dataTypeStr = "DOUBLE PRECISION";
         } else if (dataType.equals("DECIMAL")) {
            dataTypeStr = dataType + "(" + (maxLength == 0 ? 16 : maxLength) + ", " + (precision == 0 ? 4 : precision) + ")";
         } else if (dataType.equals("BLOB") || dataType.equals("SBLOB")) {
            dataTypeStr = "VARBINARY(MAX)";
         } else if (dataType.equals("DATE") || dataType.equals("TIMESTAMP") || dataType.equals("TIME") || dataType.equals("DATETIME")) {
            dataTypeStr = "DATETIME";
         } else if (DataTypeUtil.isUDT(dataType)) {
            if (DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()) != null) {
               dataTypeStr = DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()).getDBDataType(colDef);
            } else {
               dataTypeStr = super.getDBDataType(colDef);
            }
         } else {
            dataTypeStr = super.getDBDataType(colDef);
         }

         return dataTypeStr;
      } else {
         return this.getNCHARDataTypeStr(maxLength);
      }
   }

   private String getDefaultConstraintName(String colName, String constraintName) {
      if (null != constraintName) {
         return constraintName;
      } else {
         StringBuilder sb = new StringBuilder();
         sb.append("DF_");
         sb.append(colName.length() > 4 ? colName.substring(0, 4) : colName);
         sb.append("_");
         sb.append(System.currentTimeMillis());
         return sb.toString();
      }
   }

   String getAlterColumnQuery(AlterOperation ao) throws QueryConstructionException {
      ColumnDefinition colDef = (ColumnDefinition)ao.getAlterObject();
      String tableName = ao.getTableName();
      String colName = colDef.getColumnName();
      String defValConsName = this.getDefaultConstraintName(colName, ao.getDefaultValueConstraintName());
      StringBuilder query = new StringBuilder();
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var17) {
         throw new QueryConstructionException("Error fetching oldColDef", var17);
      }

      ColumnDefinition oldColDef = td.getColumnDefinitionByName(colName);
      PrimaryKeyDefinition pk = td.getPrimaryKey();
      boolean isPKColumn = pk.getColumnList().contains(colName);
      if (isPKColumn) {
         colDef.setNullable(false);
         query.append("ALTER TABLE ").append(this.getDBSpecificTableName(tableName)).append(" ");
         query.append("DROP CONSTRAINT ");
         query.append(this.getConstraintName(ao.getActualConstraintName() == null ? pk.getName() : ao.getActualConstraintName()));
         query.append(';');
      }

      List<UniqueKeyDefinition> uniqueKeys = new ArrayList<>();
      if (td.getUniqueKeys() != null) {
         for (UniqueKeyDefinition uk : td.getUniqueKeys()) {
            if (uk.getColumns().contains(colName)) {
               uniqueKeys.add(uk);
            }
         }
      }

      for (UniqueKeyDefinition ukx : uniqueKeys) {
         query.append(this.getSQLForDropIndex(tableName, ao.getActualConstraintName() == null ? ukx.getName() : ao.getActualConstraintName()));
         query.append(";");
      }

      List<IndexDefinition> indexes = new ArrayList<>();
      if (td.getIndexes() != null) {
         for (IndexDefinition idx : td.getIndexes()) {
            if (idx.getColumns().contains(colName)) {
               indexes.add(idx);
            }
         }
      }

      for (IndexDefinition idxx : indexes) {
         query.append(this.getSQLForDropIndex(tableName, idxx.getName()));
         query.append(";");
      }

      Object oldDefVal = oldColDef.getDefaultValue();
      if (null != oldDefVal || defValConsName.equals(ao.getDefaultValueConstraintName())) {
         query.append(this.getSQLForDropDefValConstraint(tableName, defValConsName));
         query.append(';');
      }

      query.append("ALTER TABLE ").append(this.getDBSpecificTableName(tableName)).append(" ");
      query.append(" ALTER COLUMN ");
      query.append(this.getDBSpecificColumnName(colName));
      query.append(" ");
      this.appendColumnAttributesForAlter(ao.getOperationType(), colDef, query);
      query.append(" ");
      Object newDefVal = colDef.getDefaultValue();
      if (null != newDefVal) {
         query.append(';');
         query.append(this.getSQLForAddDefValConstraint(tableName, colName, defValConsName, colDef.getDataType(), newDefVal));
         query.append(' ');
      }

      if (!uniqueKeys.isEmpty()) {
         query.append(" ; ");
      }

      for (UniqueKeyDefinition ukx : uniqueKeys) {
         query.append(this.getSQLForCreateUniqueIndex(ukx.getName(), td, ukx, Collections.singletonList(colDef), null));
         query.append(";");
      }

      if (isPKColumn) {
         query.append(';');
         query.append("ALTER TABLE ").append(this.getDBSpecificTableName(tableName)).append(" ");
         query.append("ADD CONSTRAINT ");
         query.append(this.getConstraintName(pk.getName()));
         query.append(" PRIMARY KEY ");
         this.setColumnNamesFromList(pk.getColumnList(), query, null);
         query.append(' ');
      }

      for (IndexDefinition idxx : indexes) {
         query.append(this.getSQLForIndex(td.getTableName(), idxx));
         query.append(";");
      }

      return query.toString();
   }

   private void appendColumnAttributesForAlter(int operationType, ColumnDefinition colDef, StringBuilder buffer) throws QueryConstructionException {
      buffer.append(this.getDBDataType(colDef));
      if (!colDef.isNullable()) {
         buffer.append(" NOT NULL");
      }
   }

   private boolean isNewQueryRequired(AlterOperation oldAO, AlterOperation newAO) {
      if (oldAO == null) {
         return true;
      } else if (!this.supportFilteredUniqueIndex || oldAO.getOperationType() != 4 && oldAO.getOperationType() != 5) {
         switch (newAO.getOperationType()) {
            case 2:
            case 4:
            case 5:
            case 10:
            case 11:
            case 12:
            case 13:
               return true;
            case 3:
            case 6:
            case 7:
            case 8:
            case 9:
            default:
               int oldOpType = oldAO.getOperationType();
               int newOpType = newAO.getOperationType();
               return (!this.isAddOperation(oldOpType) || !this.isAddOperation(newOpType))
                  && (!this.isDeleteOperation(oldOpType) || !this.isDeleteOperation(newOpType));
         }
      } else {
         return true;
      }
   }

   @Override
   public String getIndexName(String name) {
      name = String.valueOf(name.hashCode()).replace("-", "_");
      return "IDX_" + name;
   }

   private boolean isAddOperation(int operationType) {
      switch (operationType) {
         case 1:
         case 4:
         case 6:
         case 9:
            return true;
         case 2:
         case 3:
         case 5:
         case 7:
         case 8:
         default:
            return false;
      }
   }

   private boolean isDeleteOperation(int operationType) {
      switch (operationType) {
         case 3:
         case 5:
         case 7:
         case 8:
            return true;
         case 4:
         case 6:
         default:
            return false;
      }
   }

   private void appendAddDropQuery(AlterOperation ao, StringBuilder query) {
      int oType = ao.getOperationType();
      if (this.isAddOperation(oType)) {
         query.append(" ADD ");
      } else if (this.isDeleteOperation(oType)) {
         query.append(" DROP ");
      }
   }

   @Override
   protected void appendSeperatorForAlterOperation(StringBuilder query, AlterOperation prevOperation, AlterOperation currentOperation) throws QueryConstructionException {
      boolean isNew = this.isNewQueryRequired(prevOperation, currentOperation);
      if (isNew && 0 != query.length()) {
         query.append(';');
      }

      switch (currentOperation.getOperationType()) {
         case 2:
         case 10:
         case 11:
         case 12:
         case 13:
         case 16:
            return;
         case 3:
         case 4:
         case 5:
         case 6:
         case 7:
         case 8:
         case 9:
         case 14:
         case 15:
         default:
            if (!this.supportFilteredUniqueIndex || currentOperation.getOperationType() != 4 && currentOperation.getOperationType() != 5) {
               if (isNew) {
                  String tableName = currentOperation.getTableName();
                  query.append("ALTER TABLE ").append(this.getDBSpecificTableName(tableName)).append(' ');
                  this.appendAddDropQuery(currentOperation, query);
               } else {
                  query.append(',');
               }
            }
      }
   }

   protected AlterTableQuery getModifiedATQ(AlterTableQuery aq) {
      AlterTableQuery newAlterTableQuery = new AlterTableQueryImpl(aq.getTableName());
      TableDefinition td = aq.getTableDefinition();
      if (td != null) {
         newAlterTableQuery.setTableDefinition(td);
      }

      for (AlterOperation ao : aq.getAlterOperations()) {
         if (ao.getOperationType() == 15) {
            UniqueKeyDefinition newUK = (UniqueKeyDefinition)ao.getAlterObject();
            AlterOperation deleteUK = new AlterOperation(aq.getTableName(), 5, newUK.getName());
            newAlterTableQuery.getAlterOperations().add(deleteUK);
            AlterOperation addUK = new AlterOperation(aq.getTableName(), 4, newUK);
            newAlterTableQuery.getAlterOperations().add(addUK);
         } else {
            newAlterTableQuery.getAlterOperations().add(ao);
         }
      }

      return newAlterTableQuery;
   }

   @Override
   public String getSQLForAlterTable(AlterTableQuery aq) throws QueryConstructionException {
      aq = this.getModifiedATQ(aq);
      String tableName = aq.getTableName();
      StringBuilder alterSQL = new StringBuilder();
      TableDefinition td = aq.getTableDefinition();

      for (AlterOperation ao : aq.getAlterOperations()) {
         if (ao.getOperationType() == 7) {
            String fkName = (String)ao.getAlterObject();
            if (ao.handleIndexForFK()) {
               ForeignKeyDefinition fkDef = td.getForeignKeyDefinitionByName(fkName);
               List<String> pkList = td.getPrimaryKey().getColumnList();
               List<String> fkList = fkDef.getFkColumns();
               if (!fkList.equals(pkList)) {
                  alterSQL.append(this.getSQLForDropIndex(ao.getTableName(), this.getIndexName(fkName)));
                  alterSQL.append(";");
               }
            }
         }

         if (ao.getOperationType() == 8 && (!ao.isIgnoreFKIndexCreation() || ao.isIgnoreFKIndexCreation() && !this.isDBMigrationRunning)) {
            PrimaryKeyDefinition pkDef = td.getPrimaryKey();
            List<String> pkColList = pkDef.getColumnList();
            List<String> pkList = new ArrayList<>();

            for (String colName : pkColList) {
               pkList.add(this.getDBSpecificColumnName(colName));
            }

            if (!td.getForeignKeyList().isEmpty()) {
               for (ForeignKeyDefinition fkDef : td.getForeignKeyList()) {
                  List<String> fkList = fkDef.getFkColumns();
                  if (pkList.equals(fkList)) {
                     IndexDefinition iDef = this.getIndexDefForFK(fkDef);
                     alterSQL.append(this.getSQLForIndex(tableName, iDef));
                     alterSQL.append(";");
                  }
               }
            }
         }
      }

      boolean isRevertOperation = aq.isRevert();
      AlterOperation prevAlterOperation = null;

      for (AlterOperation currentOperation : aq.getAlterOperations()) {
         if (!this.isPrePostHandlingAlone(currentOperation, aq)) {
            this.appendSeperatorForAlterOperation(alterSQL, prevAlterOperation, currentOperation);
            AlterOperation altOper = currentOperation;
            if (isRevertOperation) {
               altOper = this.getAlterOperationForRevert(currentOperation);
            }

            this.appendStringForAlterOperation(td, altOper, alterSQL);
            prevAlterOperation = currentOperation;
         }
      }

      for (AlterOperation ao : aq.getAlterOperations()) {
         int operation = ao.getOperationType();
         ForeignKeyDefinition fkDefx = null;
         IndexDefinition iDef = null;
         if (operation == 6) {
            fkDefx = (ForeignKeyDefinition)ao.getAlterObject();
            if (!ao.isIgnoreFKIndexCreation() || ao.isIgnoreFKIndexCreation() && !this.isDBMigrationRunning) {
               List<String> pkList = td.getPrimaryKey().getColumnList();
               List<String> fkList = fkDefx.getFkColumns();
               if (!fkList.equals(pkList)) {
                  iDef = this.getIndexDefForFK(fkDefx);
                  OUT.fine("AlterOperation.ignoreFKIndexCreation only supported during DBMigration, hence ignoring this configuration.");
                  alterSQL.append(";");
                  alterSQL.append(this.getSQLForIndex(tableName, iDef));
               }
            }

            alterSQL.append(";");
         } else if (ao.getOperationType() == 9) {
            if (ao.handleIndexForFK()) {
               PrimaryKeyDefinition pkDef = (PrimaryKeyDefinition)ao.getAlterObject();
               List<String> pkColList = pkDef.getColumnList();
               List<String> pkList = new ArrayList<>();

               for (String colName : pkColList) {
                  pkList.add(this.getDBSpecificColumnName(colName));
               }

               if (!td.getForeignKeyList().isEmpty()) {
                  for (ForeignKeyDefinition fkDeftn : td.getForeignKeyList()) {
                     IndexDefinition indexDef = this.getIndexDefForFK(fkDeftn);
                     List<String> fkList = fkDeftn.getFkColumns();
                     if (pkList.equals(fkList)) {
                        alterSQL.append(";");
                        alterSQL.append(this.getSQLForDropIndex(ao.getTableName(), this.getIndexName(fkDeftn.getName())));
                        alterSQL.append(";");
                     }
                  }
               }
            }
         } else if (ao.getOperationType() == 17 && ao.handleIndexForFK()) {
            PrimaryKeyDefinition pkDef = (PrimaryKeyDefinition)((Object[])ao.getAlterObject())[1];
            List<String> oldpkColList = td.getPrimaryKey().getColumnList();
            List<String> oldpkList = new ArrayList<>();

            for (String colName : oldpkColList) {
               oldpkList.add(this.getDBSpecificColumnName(colName));
            }

            List<String> pkColList = pkDef.getColumnList();
            List<String> pkList = new ArrayList<>();

            for (String colName : pkColList) {
               pkList.add(this.getDBSpecificColumnName(colName));
            }

            if (!td.getForeignKeyList().isEmpty()) {
               for (ForeignKeyDefinition fkDeftnx : td.getForeignKeyList()) {
                  IndexDefinition indexDef = this.getIndexDefForFK(fkDeftnx);
                  List<String> fkList = fkDeftnx.getFkColumns();
                  alterSQL.append(";");
                  if (oldpkList.equals(fkList)) {
                     IndexDefinition iDx = this.getIndexDefForFK(fkDefx);
                     alterSQL.append(this.getSQLForIndex(tableName, iDx));
                     alterSQL.append(";");
                  }

                  if (pkList.equals(fkList)) {
                     alterSQL.append(this.getSQLForDropIndex(ao.getTableName(), this.getIndexName(fkDeftnx.getName())));
                     alterSQL.append(";");
                  }
               }
            }
         }
      }

      return alterSQL.toString();
   }

   @Override
   protected void appendColumnAttributes(int operationType, ColumnDefinition colDef, StringBuilder buffer) throws QueryConstructionException {
      super.appendColumnAttributes(operationType, colDef, buffer);
      if (operationType == 1 && colDef.getDefaultValue() != null && colDef.isNullable()) {
         buffer.append(" WITH VALUES");
      }
   }

   @Override
   protected void appendStringForAlterOperation(TableDefinition td, AlterOperation ao, StringBuilder query) throws QueryConstructionException {
      Object alterObject = ao.getAlterObject();
      ColumnDefinition colDef = null;
      int operationType = ao.getOperationType();
      String tableName = ao.getTableName();
      switch (operationType) {
         case 1:
            colDef = (ColumnDefinition)alterObject;
            query.append(this.getDBSpecificColumnName(colDef.getColumnName()));
            query.append(" ");
            this.appendColumnAttributes(operationType, colDef, query);
            query.append(" ");
            break;
         case 2:
            if (this.supportFilteredUniqueIndex) {
               query.append(this.getAlterColumnQuery(ao));
            } else {
               query.append(this.sql2005Gen.getAlterColumnQuery(ao));
            }
            break;
         case 3:
            this.appendStringForDefaultConstraintDrop(ao, query);
            query.append(" COLUMN ");
            query.append(this.getDBSpecificColumnName((String)alterObject));
            query.append(" ");
            break;
         case 4:
            UniqueKeyDefinition ukDef = (UniqueKeyDefinition)alterObject;

            try {
               td = MetaDataUtil.getTableDefinitionByName(tableName);
            } catch (MetaDataException var20) {
               throw new QueryConstructionException(var20.getMessage(), var20);
            }

            if (this.supportFilteredUniqueIndex) {
               query.append(this.getSQLForCreateUniqueIndex(ukDef.getName(), td, ukDef, null, null));
            } else {
               query.append(" CONSTRAINT ");
               query.append(this.getConstraintName(ukDef.getName()));
               query.append(" UNIQUE ");
               this.setColumnNamesFromList(ukDef.getColumns(), query, null);
            }
            break;
         case 5:
            String constraintName = ao.getActualConstraintName() == null ? (String)alterObject : ao.getActualConstraintName();
            if (this.supportFilteredUniqueIndex) {
               query.append(this.getSQLForDropUniqueIndex(tableName, constraintName));
            } else {
               query.append(" CONSTRAINT ");
               query.append(this.getConstraintName(constraintName));
            }
            break;
         case 6:
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)alterObject;
            query.append(" CONSTRAINT ");
            query.append(this.getConstraintName(fkDef.getName()));
            query.append(" FOREIGN KEY ");
            this.setColumnNamesFromList(fkDef.getFkColumns(), query, null);
            query.append(" REFERENCES ");
            query.append(this.getDBSpecificTableName(fkDef.getMasterTableName()));
            this.setColumnNamesFromList(fkDef.getFkRefColumns(), query, null);
            break;
         case 7:
         case 8:
            query.append(" CONSTRAINT ");
            query.append(this.getConstraintName(ao.getActualConstraintName() == null ? (String)alterObject : ao.getActualConstraintName()));
            break;
         case 9:
            PrimaryKeyDefinition pkDef = (PrimaryKeyDefinition)alterObject;
            query.append(" CONSTRAINT ");
            query.append(this.getConstraintName(pkDef.getName()));
            query.append(" PRIMARY KEY ");
            this.setColumnNamesFromList(pkDef.getColumnList(), query, null);
            break;
         case 10:
            query.append(this.getSQLForIndex(ao.getTableName(), (IndexDefinition)ao.getAlterObject()));
            break;
         case 11:
            query.append(this.getSQLForDropIndex(tableName, ao.getActualConstraintName() == null ? (String)ao.getAlterObject() : ao.getActualConstraintName()));
            break;
         case 12:
            query.append(this.getRenameColSql(ao));
            break;
         case 13:
            query.append(this.getRenameTableSql(ao));
            break;
         case 14:
            ForeignKeyDefinition fk = (ForeignKeyDefinition)alterObject;
            query.append(" DROP CONSTRAINT ");
            query.append(this.getConstraintName(ao.getActualConstraintName() == null ? fk.getName() : ao.getActualConstraintName()));
            query.append(";");
            ForeignKeyDefinition oldfkDef = td.getForeignKeyDefinitionByName(fk.getName());
            List<String> pkList = td.getPrimaryKey().getColumnList();
            List<String> oldfkList = oldfkDef.getFkColumns();
            if (!oldfkList.equals(pkList) && ao.handleIndexForFK()) {
               query.append(
                  this.getSQLForDropIndex(tableName, ao.getActualConstraintName() == null ? this.getIndexName(fk.getName()) : ao.getActualConstraintName())
               );
               query.append(";");
            }

            List<String> fkList = fk.getFkColumns();
            if (!fkList.equals(pkList)) {
               IndexDefinition idx = this.getIndexDefForFK(fk);
               query.append(this.getSQLForIndex(ao.getTableName(), idx));
               query.append(";");
            }

            query.append("ALTER TABLE ");
            query.append(this.getDBSpecificTableName(tableName));
            query.append(" ADD CONSTRAINT ");
            query.append(this.getConstraintName(fk.getName()));
            query.append(" FOREIGN KEY ");
            this.setColumnNamesFromList(fk.getFkColumns(), query, null);
            query.append(" REFERENCES ");
            query.append(this.getDBSpecificTableName(fk.getMasterTableName()));
            this.setColumnNamesFromList(fk.getFkRefColumns(), query, null);
            query.append(";");
            break;
         case 15:
         default:
            super.appendStringForAlterOperation(td, ao, query);
            break;
         case 16:
            IndexDefinition idxDef = (IndexDefinition)alterObject;
            query.append(this.getSQLForDropIndex(tableName, ao.getActualConstraintName() == null ? idxDef.getName() : ao.getActualConstraintName()));
            query.append(";");
            query.append(this.getSQLForIndex(ao.getTableName(), idxDef));
            break;
         case 17:
            String oldPKName = ((Object[])alterObject)[0].toString();
            PrimaryKeyDefinition pk = (PrimaryKeyDefinition)((Object[])alterObject)[1];
            query.append(" DROP CONSTRAINT ");
            query.append(this.getConstraintName(ao.getActualConstraintName() == null ? oldPKName : ao.getActualConstraintName()));
            query.append(";ALTER TABLE ");
            query.append(this.getDBSpecificTableName(tableName));
            query.append(" ADD CONSTRAINT ");
            query.append(this.getConstraintName(pk.getName()));
            query.append(" PRIMARY KEY ");
            this.setColumnNamesFromList(pk.getColumnList(), query, null);
      }
   }

   private String getSQLForDropUniqueIndex(String tableName, String constraintName) throws QueryConstructionException {
      return this.getSQLForDropIndex(tableName, constraintName);
   }

   String getSQLForCreateUniqueIndex(AlterTableQuery atq, AlterOperation ao, TableDefinition td, UniqueKeyDefinition ukDef) {
      List<String> ukCols = ukDef.getColumns();
      List<ColumnDefinition> columnDefinitions = new ArrayList<>();

      for (String colName : ukDef.getColumns()) {
         ColumnDefinition cd = td.getColumnDefinitionByName(colName);
         if (cd == null) {
            for (AlterOperation tempAo : atq.getAlterOperations()) {
               if (tempAo.getOperationType() == 1) {
                  ColumnDefinition tepColDef = (ColumnDefinition)tempAo.getAlterObject();
                  if (ukCols.contains(tepColDef.getColumnName()) && tepColDef.isNullable()) {
                     columnDefinitions.add(tepColDef);
                  }
               }
            }
         }
      }

      return this.getSQLForCreateUniqueIndex(ukDef.getName(), td, ukDef, columnDefinitions, null);
   }

   private void appendStringForDefaultConstraintDrop(AlterOperation ao, StringBuilder curQuery) throws QueryConstructionException {
      String consName = ao.getDefaultValueConstraintName();
      if (null != consName) {
         curQuery.append(" CONSTRAINT ");
         curQuery.append(consName);
         curQuery.append(',');
      }
   }

   private String getRenameColSql(AlterOperation ao) throws QueryConstructionException {
      StringBuilder renameColQuery = new StringBuilder();
      String tableName = ao.getTableName();
      Object alterObject = ao.getAlterObject();
      String renColName_Old = ((String[])alterObject)[0];
      String renColName_New = ((String[])alterObject)[1];
      tableName = tableName.replaceAll("'", "''");
      renColName_Old = renColName_Old.replaceAll("'", "''");
      renColName_New = renColName_New.replaceAll("'", "''");
      renameColQuery.append("exec sp_rename '")
         .append(tableName)
         .append('.')
         .append(renColName_Old)
         .append("', '")
         .append(renColName_New)
         .append("', 'COLUMN'");
      return renameColQuery.toString();
   }

   private String getRenameTableSql(AlterOperation ao) {
      StringBuilder renameTableQuery = new StringBuilder();
      String tableName = ao.getTableName();
      Object alterObject = ao.getAlterObject();
      String renTableName_New = (String)alterObject;
      renameTableQuery.append("exec sp_rename '").append(tableName).append("', '").append(renTableName_New).append('\'');
      return renameTableQuery.toString();
   }

   @Override
   protected String getConstraintName(String constraintName) throws QueryConstructionException {
      if (constraintName.length() > 60) {
         throw new QueryConstructionException("ConstraintName should not exceed 60 characters");
      } else {
         return "\"" + constraintName + "\"";
      }
   }

   @Override
   protected String getSimpleDateFormatStringFor(int type) throws QueryConstructionException {
      switch (type) {
         case 91:
            return "yyyyMMdd";
         case 92:
            return "HH:mm:ss.SSS";
         case 93:
            return "yyyyMMdd HH:mm:ss.SSS";
         default:
            throw new QueryConstructionException("Unknow type [" + type + "] received here");
      }
   }

   @Override
   protected String processSelectQuery(SelectQuery query) throws QueryConstructionException {
      List<Column> caseSensitiveColumns = new ArrayList<>();
      String selectClause = this.formSelectClause(query.getSelectColumns(), caseSensitiveColumns, query);
      String whereClause = this.formWhereClause(query.getCriteria(), false, caseSensitiveColumns, query.getDerivedTables(), query.getSelectColumns(), false);
      String orderByClause = this.getOrderByClause(query.getSortColumns(), query.getSelectColumns(), query.getDerivedTables(), caseSensitiveColumns);
      String sqlString = this.getSQL(query, selectClause, whereClause, orderByClause);
      OUT.log(Level.FINE, "MssqlSQLGenerator.processSelectQuery(): SQL formed is : {0}", sqlString);
      return sqlString;
   }

   @Override
   protected String processPKDefn(TableDefinition tabDefn) throws QueryConstructionException {
      PrimaryKeyDefinition pkDefn = tabDefn.getPrimaryKey();
      if (pkDefn == null) {
         return null;
      } else {
         StringBuilder pkBuffer = new StringBuilder(100);
         String constraint = pkDefn.getName();
         List colList = pkDefn.getColumnList();
         int colSize = colList.size();
         if (colSize == 0) {
            return null;
         } else {
            String constName = this.getConstraintName(constraint);
            if (constName != null) {
               pkBuffer.append("CONSTRAINT ").append(constName);
            }

            pkBuffer.append(" PRIMARY KEY CLUSTERED (");

            for (int i = 0; i < colSize; i++) {
               if (i > 0) {
                  pkBuffer.append(", ");
               }

               String colName = this.getDBSpecificColumnName((String)colList.get(i));
               pkBuffer.append(colName);
            }

            pkBuffer.append(")");
            return pkBuffer.toString();
         }
      }
   }

   @Override
   public String getDBSpecificColumnName(String columnName) {
      if (columnName.startsWith("\"")) {
         return columnName;
      } else {
         columnName = columnName.replaceAll("\"", "\"\"");
         return "*".equals(columnName) ? columnName : "\"" + columnName + "\"";
      }
   }

   @Override
   public String getDBSpecificTableName(String tableName) {
      this.validateTableAlias(tableName);
      tableName = tableName.replaceAll("\"", "\"\"");
      return "\"" + tableName + "\"";
   }

   private void validateTableAlias(String tableAlias) {
      if (Configuration.getBoolean("newValidateTableAlias", "false") && (tableAlias.contains("--") || tableAlias.contains(";") || tableAlias.contains("\\"))) {
         throw new IllegalArgumentException("Table alias cannot have characters ::( -- , ; , \\)");
      }
   }

   @Override
   protected String processUniqueKeys(TableDefinition td) throws QueryConstructionException {
      return this.supportFilteredUniqueIndex ? "" : this.sql2005Gen.processUniqueKeys(td);
   }

   @Override
   protected String processFKDefn(TableDefinition td) throws QueryConstructionException {
      List fkList = td.getForeignKeyList();
      if (fkList != null && !fkList.isEmpty()) {
         StringBuilder fkBuffer = new StringBuilder(200);
         int fkSize = fkList.size();
         boolean appendOdc = false;
         if (fkSize == 1) {
            appendOdc = true;
         }

         for (int i = 0; i < fkSize; i++) {
            ForeignKeyDefinition fkDefn = (ForeignKeyDefinition)fkList.get(i);
            if (i != 0) {
               fkBuffer.append(",");
            }

            String singleFkStr = this.getSingleFKDefn(fkDefn);
            fkBuffer.append(singleFkStr);
         }

         return fkBuffer.toString();
      } else {
         return null;
      }
   }

   @Override
   protected String getSingleFKDefn(ForeignKeyDefinition fkDefn) throws QueryConstructionException {
      String fkName = fkDefn.getName();
      String masterTabName = fkDefn.getMasterTableName();
      String slaveTabName = fkDefn.getSlaveTableName();
      List fkCols = fkDefn.getForeignKeyColumns();
      int constraints = fkDefn.getConstraints();
      if (fkCols != null && !fkCols.isEmpty()) {
         StringBuilder fkBuffer = new StringBuilder(100);
         StringBuilder refBuffer = new StringBuilder(100);
         String constName = this.getConstraintName(fkName);
         if (constName != null) {
            fkBuffer.append("CONSTRAINT ").append(constName);
         }

         fkBuffer.append(" FOREIGN KEY (");
         int fkColSize = fkCols.size();

         for (int i = 0; i < fkColSize; i++) {
            if (i != 0) {
               fkBuffer.append(",");
               refBuffer.append(",");
            }

            ForeignKeyColumnDefinition fkColDefn = (ForeignKeyColumnDefinition)fkCols.get(i);
            ColumnDefinition localDefn = fkColDefn.getLocalColumnDefinition();
            ColumnDefinition refDefn = fkColDefn.getReferencedColumnDefinition();
            if (localDefn.getMaxLength() > 250) {
               throw new QueryConstructionException("Exception: FK Column size is greater than 250 for table " + slaveTabName);
            }

            fkBuffer.append(this.getDBSpecificColumnName(localDefn.getColumnName()));
            refBuffer.append(this.getDBSpecificColumnName(refDefn.getColumnName()));
         }

         fkBuffer.append(") REFERENCES ").append(this.getDBSpecificTableName(masterTabName)).append(" (");
         fkBuffer.append(refBuffer.toString()).append(") ");
         return fkBuffer.toString();
      } else {
         throw new QueryConstructionException("Foreign Key columns not specified in the ForeignKeyDefinition");
      }
   }

   public String getSQLForDeleteTrigger(String triggerName) {
      StringBuilder buffer = new StringBuilder();
      buffer.append("if exists (select * from sysobjects where type = 'TR' and name like '");
      buffer.append(triggerName);
      buffer.append("') drop trigger ");
      buffer.append(triggerName);
      return buffer.toString();
   }

   public String getSQLForCreateTrigger(String tableName, List fkDefns) {
      return this.getSQLForCreateTrigger(tableName, fkDefns, null);
   }

   String getSQLForCreateTrigger(String tableName, List fkDefns, Map<String, String> oldVsNewTableName) {
      String triggerName = this.getTriggerName(tableName);
      StringBuilder buffer = new StringBuilder();
      String dbTableName = this.getDBSpecificTableName(tableName);
      buffer.append("create trigger ");
      buffer.append(triggerName);
      buffer.append(" on ");
      buffer.append(dbTableName);
      buffer.append("\ninstead of delete");
      buffer.append("\nas");
      buffer.append("\nbegin");
      List pkCols = null;

      for (int i = 0; i < fkDefns.size(); i++) {
         ForeignKeyDefinition fkDefn = (ForeignKeyDefinition)fkDefns.get(i);
         String slaveTableName = fkDefn.getSlaveTableName();
         String localTbl = oldVsNewTableName != null && oldVsNewTableName.get(slaveTableName) != null ? oldVsNewTableName.get(slaveTableName) : slaveTableName;
         List fkCols = fkDefn.getFkColumns();
         List fkRefCols = fkDefn.getFkRefColumns();
         int size = fkCols.size();
         if (pkCols == null) {
            pkCols = fkRefCols;
         }

         if (fkDefn.getConstraints() == 1) {
            buffer.append("\ndelete from ");
            buffer.append(this.getDBSpecificTableName(localTbl));
         } else {
            if (fkDefn.getConstraints() != 2) {
               continue;
            }

            buffer.append("\nupdate ");
            buffer.append(this.getDBSpecificTableName(localTbl));
            buffer.append(" set ");

            for (int k = 0; k < size; k++) {
               String colName = (String)fkCols.get(k);
               buffer.append(this.getDBSpecificColumnName(colName));
               buffer.append(" = null ");
               if (k != size - 1) {
                  buffer.append(",");
               }
            }
         }

         buffer.append(" where exists ( select * from DELETED where ");

         for (int j = 0; j < size; j++) {
            String colName = (String)fkCols.get(j);
            String refColName = (String)fkRefCols.get(j);
            buffer.append("DELETED.");
            buffer.append(this.getDBSpecificColumnName(refColName));
            buffer.append(" = ");
            buffer.append(this.getDBSpecificTableName(localTbl) + ".");
            buffer.append(this.getDBSpecificColumnName(colName));
            if (j != size - 1) {
               buffer.append(" and ");
            }
         }

         buffer.append(")");
      }

      buffer.append("\ndelete from ");
      buffer.append(dbTableName);
      buffer.append(" where exists ( select * from DELETED where ");
      int sizex = pkCols.size();

      for (int jx = 0; jx < sizex; jx++) {
         buffer.append("DELETED.");
         String colName = (String)pkCols.get(jx);
         buffer.append(this.getDBSpecificColumnName(colName));
         buffer.append(" = ");
         buffer.append(dbTableName + ".");
         buffer.append(this.getDBSpecificColumnName(colName));
         if (jx != sizex - 1) {
            buffer.append(" and ");
         }
      }

      buffer.append(")");
      buffer.append("\nend");
      OUT.log(Level.FINER, "Trigger created for table {0} is {1}", new Object[]{tableName, buffer.toString()});
      return buffer.toString();
   }

   private List<String> getNullableColumns(
      TableDefinition td, UniqueKeyDefinition ukd, List<ColumnDefinition> modifiedColDef, Map<String, String> oldColVsNewCol
   ) {
      List<String> ukColumns = ukd.getColumns();
      List<String> nullableColumnNames = new ArrayList<>();
      List<String> pkColumns = td.getPrimaryKey().getColumnList();

      for (String columnName : ukColumns) {
         ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
         if (cd != null && cd.isNullable() && !pkColumns.contains(cd.getColumnName())) {
            if (oldColVsNewCol != null && oldColVsNewCol.size() > 0) {
               columnName = oldColVsNewCol.getOrDefault(columnName, columnName);
            }

            nullableColumnNames.add(columnName);
         }
      }

      if (modifiedColDef != null) {
         for (ColumnDefinition colDef : modifiedColDef) {
            String modifiedColumnName = colDef.getColumnName();
            if (ukColumns.contains(modifiedColumnName)) {
               if (colDef.isNullable()) {
                  if (!nullableColumnNames.contains(modifiedColumnName)) {
                     nullableColumnNames.add(modifiedColumnName);
                  }
               } else {
                  nullableColumnNames.remove(modifiedColumnName);
               }
               break;
            }
         }
      }

      return nullableColumnNames;
   }

   String getSQLForCreateUniqueIndex(
      String indexName, TableDefinition td, UniqueKeyDefinition ukd, List<ColumnDefinition> modifiedColumnDef, Map<String, String> oldColVsNewCol
   ) {
      List<String> nullableColumnNames = this.getNullableColumns(td, ukd, modifiedColumnDef, oldColVsNewCol);
      String tableName = td.getTableName();
      List<String> columns = ukd.getColumns();
      StringBuilder buf = new StringBuilder("CREATE UNIQUE INDEX ");

      try {
         buf.append(this.getConstraintName(indexName));
      } catch (QueryConstructionException var12) {
         throw new RuntimeException(var12);
      }

      buf.append(" ON ");
      buf.append(this.getDBSpecificTableName(tableName) + "(");
      Iterator<String> itr = columns.iterator();

      while (itr.hasNext()) {
         String colName = itr.next();
         if (oldColVsNewCol != null && oldColVsNewCol.size() > 0) {
            colName = oldColVsNewCol.getOrDefault(colName, colName);
         }

         buf.append(this.getDBSpecificColumnName(colName));
         if (itr.hasNext()) {
            buf.append(",");
         }
      }

      buf.append(")");
      if (!nullableColumnNames.isEmpty()) {
         buf.append(" WHERE ");
         itr = nullableColumnNames.iterator();

         while (itr.hasNext()) {
            buf.append(this.getDBSpecificColumnName(itr.next()) + " IS NOT NULL");
            if (itr.hasNext()) {
               buf.append(" AND ");
            }
         }
      }

      OUT.log(Level.FINE, "Unique Index created for table {0} column {1} is {2}", new Object[]{tableName, oldColVsNewCol, buf.toString()});
      return buf.toString();
   }

   @Override
   protected String processSimpleColumn(Column column, boolean caseSensitive, List<Table> derivedTableList, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      int type = column.getType();
      String retVal = null;
      if (column instanceof Operation) {
         Operation opr = (Operation)column;
         if (opr.getLHSArgument() instanceof Column) {
            column = (Column)opr.getLHSArgument();
         } else if (opr.getRHSArgument() instanceof Column) {
            column = (Column)opr.getRHSArgument();
         }
      }

      if (column instanceof Function) {
         Function func = (Function)column;
         Object[] obj = func.getFunctionArguments();

         for (Object object : obj) {
            if (object instanceof Column) {
               column = (Column)object;
            }
         }
      }

      if (column instanceof LocaleColumn) {
         column = ((LocaleColumn)column).getColumn();
      }

      String tableName = column.getTableAlias();
      String columnName = column.getColumnName();
      if (tableName != null) {
         if (this.isAliasedColumnOfDerivedTable(derivedTableList, tableName, columnName)) {
            retVal = this.getDBSpecificTableName(tableName) + "." + this.getDBSpecificColumnAlias(columnName);
         } else {
            retVal = this.getDBSpecificTableName(tableName) + "." + this.getDBSpecificColumnName(columnName);
         }
      } else {
         retVal = this.getDBSpecificColumnName(columnName);
      }

      return this.getDBSpecificDecryptionString(column, retVal);
   }

   @Override
   protected String handleCaseSensitive(
      String valueStr, boolean isCaseSensitive, int type, boolean isEncrypted, Ansi92SQLGenerator.Clause columnBelongsToClause
   ) {
      if (DataTypeUtil.isUDT(type)) {
         return DataTypeManager.getDataTypeDefinition(type)
            .getDTSQLGenerator(this.getDBType())
            .handleCaseSensitive(valueStr, isCaseSensitive, isEncrypted, columnBelongsToClause);
      } else {
         if (valueStr != null && (type == 1 || type == 12)) {
            String append_Collation = isCaseSensitive == this.isDBCaseSensitive ? "" : this.toggle_collation_string;
            valueStr = valueStr + append_Collation;
         }

         return valueStr;
      }
   }

   @Override
   protected String lhsOfCriterion(Column column, boolean caseSensitive, int comparator, List<Table> derivedTableList) throws QueryConstructionException {
      String valueStr = super.lhsOfCriterion(column, caseSensitive, comparator, derivedTableList);
      return this.handleCaseSensitive(valueStr, caseSensitive, column.getType(), column.isEncrypted(), Ansi92SQLGenerator.Clause.WHERE);
   }

   @Override
   protected String lhsOfCriterion_ForAggrColumn(Column column, List<Table> derivedTableList, boolean caseSensitive, List selectColumns, int comparator) throws QueryConstructionException {
      String valueStr = super.lhsOfCriterion_ForAggrColumn(column, derivedTableList, caseSensitive, selectColumns, comparator);
      return this.handleCaseSensitive(valueStr, caseSensitive, column.getType(), column.isEncrypted(), Ansi92SQLGenerator.Clause.WHERE);
   }

   @Override
   protected void modifyAndFormCriteria(
      Column column, StringBuilder whereBuffer, String lhString, String rhString, Object value, boolean isCaseSensitive, int comparator
   ) throws QueryConstructionException {
      int type = column.getType();
      if (type != 16 && !rhString.trim().equals("IS NULL") && !rhString.trim().equals("IS NOT NULL")) {
         if (type == 8 && (comparator == 20 || comparator == 21) && value instanceof Column) {
            rhString = this.convertToDecimal(column, rhString);
         }

         if (this.isNumeric(type) && (comparator == 22 || comparator == 23 || comparator == 20 || comparator == 21)) {
            if (value instanceof Column) {
               rhString = "CONVERT(VARCHAR, " + rhString + ")";
            } else {
               rhString = "'" + rhString + "'";
            }
         }

         if ((comparator == 20 || comparator == 21 || comparator == 22 || comparator == 23) && type == 8) {
            lhString = this.convertToDecimal(column, lhString);
         }

         if (comparator == 20 || comparator == 21) {
            lhString = (comparator == 20 ? "LEFT( " : "RIGHT( ") + lhString + " , LEN( " + rhString + " ))";
         }

         if (comparator == 22 || comparator == 23) {
            lhString = "CHARINDEX( " + rhString + " ," + lhString + " )";
         }
      }

      super.modifyAndFormCriteria(column, whereBuffer, lhString, rhString, value, isCaseSensitive, comparator);
   }

   private String convertToDecimal(Column column, String colString) {
      int type = column.getType();
      if (type != 8 && type != 6) {
         return colString;
      } else {
         ColumnDefinition colDef = column.getDefinition();
         int maxLength = colDef.getMaxLength();
         int precision = colDef.getPrecision();
         return maxLength == 0
            ? "CONVERT( DECIMAL(15,4), " + colString + ")"
            : "CONVERT( DECIMAL(" + maxLength + "," + (precision != 0 ? precision : 4) + ")," + colString + ")";
      }
   }

   @Override
   protected String getValue(Object value, boolean isCaseSensitive) {
      return value.toString();
   }

   @Override
   protected String getDBSpecificValueString(String valueStr, Column column, int type, int comparator, boolean isCaseSensitive, String characterset) {
      if (DataTypeUtil.isUDT(type)) {
         valueStr = DataTypeManager.getDataTypeDefinition(type)
            .getDTSQLGenerator(this.getDBType())
            .handleCaseSensitive(valueStr, isCaseSensitive, column.isEncrypted(), Ansi92SQLGenerator.Clause.WHERE);
      }

      if (!valueStr.equals("?") && (type == 1 || type == 12)) {
         String dataType = column.getDataType();
         if ("NCHAR".equals(dataType) || "SCHAR".equals(dataType) || "CHAR".equals(dataType) && this.treatCharAsNChar) {
            return "N" + valueStr;
         }
      }

      return valueStr;
   }

   @Override
   public String getSQLForPreparedStmtSelect(Query query, Query originalQuery) throws QueryConstructionException {
      SelectQueryImpl sq = (SelectQueryImpl)originalQuery;
      String sql = sq.getPreparedStatementSQL().getMssqlSQL();
      if (sql == null) {
         sql = super.getSQLForSelect(query);
         sq.getPreparedStatementSQL().setMssqlSQL(sql);
         sq.makeImmutable();
      }

      return sql;
   }

   @Override
   public String getSQLForDelete(DeleteQuery query) throws QueryConstructionException {
      StringBuilder buff = new StringBuilder();
      String tableName = query.getTableName();
      String tabName = this.getDBSpecificTableName(tableName);
      int numOfRows = query.getLimit();
      Criteria criteria = query.getCriteria();
      List<Join> joins = query.getJoins();
      if (!joins.isEmpty()) {
         if (numOfRows <= 0) {
            buff.append("DELETE " + tabName + " FROM ");
            buff.append(this.formJoinString(joins, Collections.emptyList())).append(" ");
            String whereClause = this.formWhereClause(criteria, false, null);
            if (whereClause != null) {
               buff.append(" WHERE ");
               buff.append(whereClause);
            }

            List<CommonTableExpression> cteList = query.getCteList();
            if (!cteList.isEmpty()) {
               buff.insert(0, this.getSQLForCTE(cteList));
            }

            return buff.toString();
         } else {
            throw new QueryConstructionException("ORDER BY and LIMIT cannot be used with JOIN");
         }
      } else if (numOfRows > 0) {
         List sortcolumns = query.getSortColumns();
         String delSQL = "";
         if (!sortcolumns.isEmpty()) {
            SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
            sq.addSelectColumn(Column.getColumn(null, "*"));
            sq.setCriteria(criteria);
            Range range = new Range(1, numOfRows);
            sq.setRange(range);
            sq.addSortColumns(sortcolumns);
            String selectSQL = RelationalAPI.getInstance().getSelectSQL(sq);
            if (this.supportForOffsetAndFetch) {
               delSQL = "WITH ORG_QUERY AS( " + selectSQL + " ) DELETE FROM ORG_QUERY";
            } else {
               delSQL = this.sql2008Gen.formDeleteSQLFromSelectQueryWithRange(selectSQL);
            }

            return delSQL;
         } else {
            throw new QueryConstructionException("Cannot construct range query without 'ORDER BY' clause");
         }
      } else {
         return this.getSQLForDelete(tableName, criteria);
      }
   }

   @Override
   public String getSQLforUpdate(UpdateQuery updateQuery) throws QueryConstructionException {
      return this.getSQLforUpdate(updateQuery, updateQuery.getUpdateColumns());
   }

   @Override
   public String getSQLforUpdate(UpdateQuery updateQuery, Map mapValues) throws QueryConstructionException {
      List<Table> tableList = updateQuery.getTableList();
      Table baseTable = tableList.get(0);
      String tableName = baseTable.getTableName();
      List<Join> joins = updateQuery.getJoins();
      Criteria criteria = updateQuery.getCriteria();
      if (tableName == null) {
         throw new QueryConstructionException("Table name can not be null");
      } else {
         String updateSQL;
         if (joins != null && !joins.isEmpty()) {
            StringBuilder updateBuffer = new StringBuilder(100);
            String setSQL = this.getUpdateColumnsSQL(tableName, mapValues);
            String whereClause = this.formWhereClause(criteria, false, null);
            updateBuffer.append("UPDATE ");
            updateBuffer.append(this.getDBSpecificTableName(tableName));
            updateBuffer.append(" SET ");
            updateBuffer.append(setSQL);
            updateBuffer.append(" FROM ");
            updateBuffer.append(this.formJoinString(joins, null));
            if (whereClause != null) {
               updateBuffer.append(" WHERE (");
               updateBuffer.append(whereClause);
               updateBuffer.append(")");
            }

            String sql = updateBuffer.toString();
            OUT.log(Level.FINE, "MssqlSQLGEnerator.getSQLForUpdateQuery(): SQL formed is : {0}", sql);
            updateSQL = sql;
         } else {
            updateSQL = this.getSQLForUpdate(tableName, mapValues, criteria);
         }

         List<CommonTableExpression> cteList = updateQuery.getCteList();
         if (!cteList.isEmpty()) {
            updateSQL = this.getSQLForCTE(cteList).concat(" ").concat(updateSQL);
         }

         return updateSQL;
      }
   }

   /** @deprecated */
   @Override
   public String getSQLForUpdate(List tableList, Map newValues, Criteria criteria, List joins) throws QueryConstructionException {
      Table baseTable = (Table)tableList.get(0);
      String tableName = baseTable.getTableName();
      if (tableName == null) {
         throw new QueryConstructionException("Table name can not be null");
      } else if (joins != null && !joins.isEmpty()) {
         StringBuilder updateBuffer = new StringBuilder(100);
         String setSQL = this.getUpdateColumnsSQL(tableName, newValues);
         String whereClause = this.formWhereClause(criteria, false, null);
         updateBuffer.append("UPDATE ");
         updateBuffer.append(this.getDBSpecificTableName(tableName));
         updateBuffer.append(" SET ");
         updateBuffer.append(setSQL);
         updateBuffer.append(" FROM ");
         updateBuffer.append(this.formJoinString(joins, null));
         if (whereClause != null) {
            updateBuffer.append(" WHERE (");
            updateBuffer.append(whereClause);
            updateBuffer.append(")");
         }

         String sql = updateBuffer.toString();
         OUT.log(Level.FINE, "MssqlSQLGEnerator.getSQLForUpdateQuery(): SQL formed is : {0}", sql);
         return sql;
      } else {
         return this.getSQLForUpdate(tableName, newValues, criteria);
      }
   }

   @Override
   public String getSQLForDrop(String tableName, boolean cascade) throws QueryConstructionException {
      String dropSQL = " DROP TABLE " + this.getDBSpecificTableName(tableName);
      OUT.log(Level.FINER, "Drop table for table {0} is {1}", new Object[]{tableName, dropSQL});
      return dropSQL;
   }

   void appendIfExistsForDropTable(String tableName, StringBuilder sql) {
      String checkIfUserTbl = "IF Exists (select name from sysobjects where type='U' AND name like '" + tableName + "')";
      sql.insert(0, checkIfUserTbl);
   }

   @Override
   public String getSQLForDrop(String tableName, boolean ifExists, boolean cascade) throws QueryConstructionException {
      StringBuilder dropSQL = new StringBuilder();
      dropSQL.append(this.getSQLForDrop(tableName, true));
      this.appendIfExistsForDropTable(tableName, dropSQL);
      return dropSQL.toString();
   }

   @Override
   public String getDefaultValue(String dataType, Object defVal, ColumnDefinition colDef) throws QueryConstructionException {
      if (!dataType.equals("SCHAR")) {
         return super.getDefaultValue(dataType, defVal, colDef);
      } else {
         return defVal == null ? null : "CONVERT(VARBINARY(255),'" + String.valueOf(defVal) + "')";
      }
   }

   void setRowGuidEnable(boolean flag) {
      this.rowGuidEnable = flag;
   }

   void setIdentityValue(String identityValue) {
      this.identityValue = this.escapeSpecialCharacters(identityValue, 12);
   }

   void setKeySource(String keySource) {
      this.keySource = this.escapeSpecialCharacters(keySource, 12);
   }

   void setCertificateName(String certName) {
      this.certificateName = this.escapeSpecialCharacters(certName, 12);
   }

   void setSymmetricKeyName(String symmKeyName) {
      this.symmKeyName = this.escapeSpecialCharacters(symmKeyName, 12);
   }

   void setMasterkeyPassword(String masterkeyPass) {
      this.masterkeyPass = this.escapeSpecialCharacters(masterkeyPass, 12);
   }

   void setSymmetricKeyAlgorithm(String symmkeyAlgo) {
      this.symmkeyAlgo = this.escapeSpecialCharacters(symmkeyAlgo, 12);
   }

   void setSymmetricKeyAltAlgorithm(String symmkeyAlgo_alt) {
      this.symmkeyAlgo_alt = this.escapeSpecialCharacters(symmkeyAlgo_alt, 12);
   }

   void setCertificateSubject(String certificateSub) {
      this.certificateSub = this.escapeSpecialCharacters(certificateSub, 12);
   }

   void setSupportsEncryption(boolean flag) {
      this.supportsEncryption = flag;
   }

   void deprecateTextDataType() {
      isTextDataTypeDeprecated = true;
   }

   boolean isEncryptionDecryptionRequired(Column column) {
      return column.isEncrypted() && this.supportsEncryption && column.getType() != 2004;
   }

   @Override
   public String getDBSpecificEncryptionString(Column column, String value) {
      if (this.isEncryptionDecryptionRequired(column)) {
         return DataTypeUtil.isUDT(column.getDataType())
            ? DataTypeManager.getDataTypeDefinition(column.getDataType()).getDTSQLGenerator(this.getDBType()).getDTSpecificEncryptionString(column, value)
            : "encryptbykey(key_guid('" + this.symmKeyName + "')," + value + ")";
      } else {
         return value;
      }
   }

   @Override
   public String getDBSpecificDecryptionString(Column column, String value) {
      if (this.isEncryptionDecryptionRequired(column)) {
         return DataTypeUtil.isUDT(column.getDataType())
            ? DataTypeManager.getDataTypeDefinition(column.getDataType()).getDTSQLGenerator(this.getDBType()).getDTSpecificDecryptionString(column, value)
            : "convert(NVARCHAR(4000), " + this.getDecryptSQL(value, column.getDataType()) + " )";
      } else {
         return value;
      }
   }

   @Override
   public String getDecryptSQL(String value, String dataType) {
      return DataTypeUtil.isUDT(dataType)
         ? DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.dbType).getDTSpecificDecryptionString(null, value)
         : " decryptbykeyautocert(cert_id('" + this.certificateName + "'),NULL," + value + ")";
   }

   protected String getSelectSQLForDefaultSymmetricKeys() {
      return "select name from sys.symmetric_keys where name = '##MS_DatabaseMasterKey##'";
   }

   protected String getSQLForCreateMasterKey() {
      return "create master key encryption by password='" + this.masterkeyPass + "'";
   }

   protected String getSQLForOpenMasterKey() {
      return "OPEN MASTER KEY DECRYPTION BY PASSWORD = '" + this.masterkeyPass + "'";
   }

   protected String getSQLToAssociateMKWithSMK() {
      return "ALTER MASTER KEY ADD ENCRYPTION BY SERVICE MASTER KEY";
   }

   protected String getSelectSQLForSymmetricKey() {
      return "select name from sys.symmetric_keys where name = '" + this.symmKeyName + "'";
   }

   protected String getSQLForCreateSymmetricKey(boolean isAES) {
      StringBuilder sb = new StringBuilder();
      sb.append("CREATE SYMMETRIC KEY ").append(this.symmKeyName);
      sb.append(" WITH ALGORITHM = ").append(isAES ? this.symmkeyAlgo : this.symmkeyAlgo_alt);
      sb.append(", KEY_SOURCE = '").append(this.keySource).append("'");
      sb.append(", IDENTITY_VALUE = '").append(this.identityValue).append("'");
      sb.append(" ENCRYPTION BY CERTIFICATE ").append(this.certificateName);
      return sb.toString();
   }

   protected String getSelectSQLForCertificate() {
      return "select name from sys.certificates where name = '" + this.certificateName + "'";
   }

   /** @deprecated */
   protected String getSQLForCreateCertificate() {
      return "CREATE CERTIFICATE " + this.certificateName + " WITH SUBJECT='" + this.certificateSub + "'";
   }

   protected String getSQLForCreateCertificate(Date expiryDate) {
      DateFormat dateFormat = new SimpleDateFormat("yyyyMMdd");
      return "CREATE CERTIFICATE "
         + this.certificateName
         + " WITH SUBJECT='"
         + this.certificateSub
         + "', EXPIRY_DATE = '"
         + dateFormat.format(expiryDate)
         + "'";
   }

   protected String getSQLForOpenSymmetricKey() {
      return "OPEN SYMMETRIC KEY " + this.symmKeyName + " DECRYPTION BY CERTIFICATE " + this.certificateName;
   }

   protected String getSQLForCloseSymmetricKey() {
      return "CLOSE SYMMETRIC KEY " + this.symmKeyName;
   }

   protected String getSelectSQLForOpenSymmetricKey() {
      return "select * from sys.openkeys where database_name = DB_NAME() and key_name = '" + this.symmKeyName + "'";
   }

   protected String getSelectSQLForEncryptDecrytData() {
      return "select case when convert(varchar(50),DECRYPTBYKEY(encryptbykey(KEY_GUID('" + this.symmKeyName + "'),'mickey'))) = 'mickey' then 1 else 0 end";
   }

   @Override
   public String getSQLForCreateTable(TableDefinition tabDefn, String createTableOptions) throws QueryConstructionException {
      StringBuilder createQuery = new StringBuilder(super.getSQLForCreateTable(tabDefn, createTableOptions));
      if (this.supportFilteredUniqueIndex) {
         this.appendCreateUniqueIndexForCreateTable(createQuery, tabDefn);
      }

      if (this.rowGuidEnable) {
         createQuery.insert(createQuery.indexOf("(") + 1, " ROWGUID UNIQUEIDENTIFIER ROWGUIDCOL UNIQUE DEFAULT NEWSEQUENTIALID(), ");
      }

      return createQuery.toString();
   }

   private void appendCreateUniqueIndexForCreateTable(StringBuilder createQuery, TableDefinition tabDefn) {
      List<UniqueKeyDefinition> ukds = tabDefn.getUniqueKeys();
      if (ukds != null) {
         for (UniqueKeyDefinition ukd : ukds) {
            createQuery.append("; ").append(this.getSQLForCreateUniqueIndex(ukd.getName(), tabDefn, ukd, null, null));
         }
      }
   }

   protected String getSQLToFetchDefValConstraintName(String tableName, String columnName) {
      StringBuilder sb = new StringBuilder();
      sb.append(
         "SELECT constid, name, xtype, colid FROM sysconstraints c,sysobjects o WHERE o.id = c.constid AND c.id = (SELECT s.id FROM sysobjects s WHERE xtype = 'U' and name = '"
      );
      sb.append(tableName);
      sb.append("') and xtype = 'D' and colid = (SELECT colid FROM syscolumns WHERE name = '");
      sb.append(columnName);
      sb.append("' and id = (SELECT id FROM sysobjects WHERE xtype = 'U' and name = '");
      sb.append(tableName);
      sb.append("'))");
      return sb.toString();
   }

   protected String getSQLForDropDefValConstraint(String tableName, String constraintName) {
      StringBuilder sb = new StringBuilder();
      sb.append("ALTER TABLE ");
      sb.append(this.getDBSpecificTableName(tableName));
      sb.append(" DROP CONSTRAINT ");
      sb.append(this.getDBSpecificColumnName(constraintName));
      return sb.toString();
   }

   protected String getSQLForAddDefValConstraint(String tableName, String columnName, String constraintName, String dataType, Object defVal) throws QueryConstructionException {
      StringBuilder sb = new StringBuilder();
      sb.append("ALTER TABLE ");
      sb.append(this.getDBSpecificTableName(tableName));
      sb.append(" ADD CONSTRAINT ");
      sb.append(this.getConstraintName(constraintName));
      sb.append(" DEFAULT (");
      sb.append(this.getDefaultValue(dataType, defVal, null));
      sb.append(") FOR ");
      sb.append(this.getDBSpecificColumnName(columnName));
      return sb.toString();
   }

   String getSQLForColumnValueCopy(ColumnDefinition srcColDef, ColumnDefinition dstColDef) {
      String tableName = dstColDef.getTableName();
      String dColName = dstColDef.getColumnName();
      String sColName = srcColDef.getColumnName();
      StringBuilder strBuff = new StringBuilder();
      strBuff.append("UPDATE ");
      strBuff.append(this.getDBSpecificTableName(tableName));
      strBuff.append(" SET ");
      strBuff.append(this.getDBSpecificColumnName(dColName));
      strBuff.append(" = ");
      Column column = new Column(tableName, sColName);
      column.setDefinition(srcColDef);
      if (srcColDef.isEncryptedColumn()) {
         column.setDefinition(srcColDef);
         strBuff.append(this.getDBSpecificDecryptionString(column, this.getDBSpecificColumnName(sColName)));
         column.setDefinition(dstColDef);
      } else {
         column.setDefinition(dstColDef);
         if (srcColDef.getDataType().equals("CHAR") && !this.treatCharAsNChar) {
            strBuff.append(this.getDBSpecificEncryptionString(column, "convert( NVARCHAR(MAX) ,  " + this.getDBSpecificColumnName(sColName) + ")"));
         } else {
            strBuff.append(this.getDBSpecificEncryptionString(column, this.getDBSpecificColumnName(sColName)));
         }
      }

      return strBuff.toString();
   }

   boolean isEncrptedModifyColumn(AlterOperation ao) {
      if (2 != ao.getOperationType()) {
         return false;
      } else {
         ColumnDefinition newColDef = (ColumnDefinition)ao.getAlterObject();
         ColumnDefinition oldColDef = this.getColumnIgnoreException(ao.getTableName(), newColDef.getColumnName());
         String newDataType = newColDef.getDataType();
         String oldDataType = oldColDef.getDataType();
         return !newDataType.equals(oldDataType) && (newDataType.equals("SCHAR") || oldDataType.equals("SCHAR"));
      }
   }

   boolean isNewDataTypeBinary(AlterOperation ao) {
      if (2 != ao.getOperationType()) {
         return false;
      } else {
         ColumnDefinition newColDef = (ColumnDefinition)ao.getAlterObject();
         ColumnDefinition oldColDef = this.getColumnIgnoreException(ao.getTableName(), newColDef.getColumnName());
         String newDataType = newColDef.getDataType();
         String oldDataType = oldColDef.getDataType();
         return !newDataType.equals(oldDataType) && (newDataType.equals("BLOB") || newDataType.equals("SBLOB"));
      }
   }

   boolean isPreAlterHandling(AlterOperation ao) {
      return this.isEncrptedModifyColumn(ao);
   }

   boolean isPostAlterHandling(AlterOperation ao, AlterTableQuery completeQuery) {
      return this.isTriggerForUK(ao, completeQuery) || this.isAddColumnAndAddUK(ao, completeQuery);
   }

   boolean isAddColumnAndAddUK(AlterOperation ao, AlterTableQuery completeQuery) {
      try {
         if (this.supportFilteredUniqueIndex && ao.getOperationType() == 4) {
            UniqueKeyDefinition ukDef = (UniqueKeyDefinition)ao.getAlterObject();
            TableDefinition tdf = MetaDataUtil.getTableDefinitionByName(completeQuery.getTableName());

            for (String colName : ukDef.getColumns()) {
               ColumnDefinition cd = tdf.getColumnDefinitionByName(colName);
               if (cd == null) {
                  for (AlterOperation tempAo : completeQuery.getAlterOperations()) {
                     if (tempAo.getOperationType() == 1) {
                        ColumnDefinition tepColDef = (ColumnDefinition)tempAo.getAlterObject();
                        if (ukDef.getColumns().contains(tepColDef.getColumnName())) {
                           return true;
                        }
                     }
                  }
               }
            }
         }

         return false;
      } catch (MetaDataException var11) {
         throw new RuntimeException(var11);
      }
   }

   public boolean isTriggerForUK(AlterOperation alterOperation, AlterTableQuery completeQuery) {
      return !this.supportFilteredUniqueIndex && this.sql2005Gen.isTriggerForUK(alterOperation, completeQuery);
   }

   boolean isPrePostHandlingAlone(AlterOperation ao, AlterTableQuery completeQuery) {
      return this.isPreAlterHandling(ao) || this.isPostAlterHandling(ao, completeQuery);
   }

   ColumnDefinition getColumnIgnoreException(String tName, String cName) {
      try {
         return MetaDataUtil.getTableDefinitionByName(tName).getColumnDefinitionByName(cName);
      } catch (MetaDataException var4) {
         return null;
      }
   }

   String getSQLForAddUVHColumn(ColumnDefinition cd) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder("ALTER TABLE ");
      buffer.append(this.getDBSpecificTableName(cd.getTableName()));
      buffer.append(" ADD ");
      buffer.append(this.getDBSpecificColumnName(cd.getColumnName()));
      buffer.append(" ");
      buffer.append(this.getDBDataType(cd));
      if (!cd.isNullable()) {
         buffer.append(" NOT NULL");
      }

      buffer.append(" IDENTITY");
      return buffer.toString();
   }

   String getSQLForUpdateColumn(String tableName, String oldColumnName, String newColumnName) {
      StringBuilder buffer = new StringBuilder("UPDATE ");
      buffer.append(this.getDBSpecificTableName(tableName));
      buffer.append(" SET ");
      buffer.append(this.getDBSpecificColumnName(oldColumnName));
      buffer.append(" = ");
      buffer.append(this.getDBSpecificColumnName(newColumnName));
      buffer.append(";");
      return buffer.toString();
   }

   public String getSQLForGetConstraintName(AlterOperation alterOperation) throws SQLException {
      String sql = "";
      int OperationType = alterOperation.getOperationType();
      switch (OperationType) {
         case 7:
         case 14:
            String fkConsName = null;
            if (OperationType == 14) {
               fkConsName = ((ForeignKeyDefinition)alterOperation.getAlterObject()).getName();
            } else {
               fkConsName = (String)alterOperation.getAlterObject();
            }

            StringBuilder strBuff = new StringBuilder();
            strBuff.append("select o.name from sys.sysreferences fk inner join sys.sysobjects o on fk.constid = o.id");
            strBuff.append(" where fk.constid in (select c.constid from sys.sysconstraints c ");
            strBuff.append(" inner join sys.sysobjects o on c.constid = o.id where o.parent_obj =");
            strBuff.append(" (select id from sys.sysobjects where name='");
            strBuff.append(alterOperation.getTableName());
            strBuff.append("') and o.xtype = 'F') and ");

            try {
               int noOfCols = MetaDataUtil.getForeignKeyDefinitionByName(fkConsName).getFkColumns().size();
               strBuff.append(" fk.keycnt = ");
               strBuff.append(noOfCols);

               for (int i = 1; i <= noOfCols; i++) {
                  strBuff.append(" and ");
                  strBuff.append("fk.fkey");
                  strBuff.append(i);
                  strBuff.append(" = ? ");
               }
            } catch (MetaDataException var8) {
               SQLException sqle = new SQLException("Exception during fetch FK column list from FKDefinition");
               sqle.initCause(var8);
               throw sqle;
            }

            sql = strBuff.toString();
            break;
         case 8:
         case 17:
            sql = "select obj.name from sys.sysobjects obj inner join sys.sysobjects parent_obj on obj.parent_obj = parent_obj.id where parent_obj.name=? and obj.xtype='PK';";
            break;
         default:
            throw new SQLException("Unknown operation specified to getConstraintName query");
      }

      return sql;
   }

   public String getSQLForGetColIDFromSysObjectTable(String tableName, List<String> columnNames) {
      StringBuilder strBuff = new StringBuilder();
      strBuff.append("select col.name,col.colid from sys.sysobjects o inner join sys.syscolumns col on o.id = col.id ");
      strBuff.append("where o.name='");
      strBuff.append(tableName);
      strBuff.append("' and col.name IN (");
      boolean appendComma = false;

      for (String columnName : columnNames) {
         if (appendComma) {
            strBuff.append(" , ");
         }

         strBuff.append("'");
         strBuff.append(columnName);
         strBuff.append("'");
         appendComma = true;
      }

      strBuff.append(")");
      return strBuff.toString();
   }

   @Override
   public String getSQLForCreateArchiveTable(CreateTableLike cloneTdleDetails, String createTableOptions, boolean isPush) throws QueryConstructionException {
      SelectQuery selectQry = cloneTdleDetails.getSelectQuery();
      ArchiveTable tableToBeCloned = cloneTdleDetails.getArchiveTable();
      List<ColumnDefinition> coldeflist = cloneTdleDetails.getTableDefinition().getColumnList();
      StringBuilder buff = new StringBuilder();
      buff.append("SELECT ");
      boolean appendComma = false;

      for (ColumnDefinition coldef : coldeflist) {
         if (appendComma) {
            buff.append(", ");
         } else {
            appendComma = true;
         }

         if (isPush) {
            buff.append(this.processSimpleColumn(Column.getColumn(coldef.getTableName(), coldef.getColumnName()), Ansi92SQLGenerator.Clause.SELECT));
         } else {
            buff.append(
               this.processSimpleColumn(Column.getColumn(tableToBeCloned.getArchiveTableName(), coldef.getColumnName()), Ansi92SQLGenerator.Clause.SELECT)
            );
         }
      }

      buff.append(" INTO ");
      String tableNameToBeCreated = isPush ? tableToBeCloned.getArchiveTableName() : tableToBeCloned.getInvisibleTableName();
      buff.append(this.getDBSpecificTableName(tableNameToBeCreated));
      buff.append(" FROM ");
      if (selectQry != null) {
         String selectSQL = this.getSQLForSelect(selectQry);
         selectSQL = selectSQL.substring(selectSQL.indexOf("FROM ") + 5, selectSQL.length());
         buff.append(selectSQL);
      } else {
         String tableNameToBeQueried = isPush ? tableToBeCloned.getTableName() : tableToBeCloned.getArchiveTableName();
         buff.append(this.getDBSpecificTableName(tableNameToBeQueried));
         buff.append(" WHERE 1=2 ");
      }

      return buff.toString();
   }

   @Override
   protected String getDBSpecificColumnAlias(String columnAlias) {
      columnAlias = columnAlias.replaceAll("\"", "\"\"");
      return "\"" + columnAlias + "\"";
   }

   @Override
   protected void getAliasedColumn(SelectQuery sq, Column column, StringBuilder selectClause) throws QueryConstructionException {
      String columnAlias = column.getColumnAlias();
      String columnName = column.getColumnName();
      String tableAlias = column.getTableAlias();
      if ((columnAlias == null || columnName == null || columnName.equals(columnAlias))
         && (column.getFunction() == 0 || columnAlias == null)
         && this.isEncryptionDecryptionRequired(column)) {
         selectClause.append(" AS ");
         selectClause.append(this.getDBSpecificColumnAlias(columnAlias));
      } else {
         super.getAliasedColumn(sq, column, selectClause);
      }
   }

   protected void setIsDBMigration(boolean isDBMigrationRunning) {
      this.isDBMigrationRunning = isDBMigrationRunning;
   }

   @Override
   public String getBulkSql(BulkLoad bulk, BulkInsertObject bio) throws MetaDataException, SQLException, QueryConstructionException {
      LinkedHashMap columnValues = new LinkedHashMap();
      String sql = "";
      if (null != MetaDataUtil.getTableDefinitionByName(bulk.getTableName())) {
         for (String colName : bio.getColNames()) {
            Column column = Column.getColumn(bulk.getTableName(), colName);
            String dataType = bio.getColTypeNames().get(bio.getColNames().indexOf(column.getColumnName()));
            if (!DataTypeUtil.isUDT(dataType) || DataTypeManager.getDataTypeDefinition(dataType).getMeta().processInput()) {
               column.setDataType(dataType);
               QueryUtil.setType(bulk.getTableName(), column);
               columnValues.put(column, QueryConstants.PREPARED_STMT_CONST);
            }
         }
      } else {
         for (String colNamex : bio.getColNames()) {
            Column column = Column.getColumn(bulk.getTableName(), colNamex);
            column.setDataType(bio.getColTypeNames().get(bio.getColNames().indexOf(column.getColumnName())));
            columnValues.put(column, QueryConstants.PREPARED_STMT_CONST);
         }
      }

      if (bulk.isArchivedTable()) {
         sql = this.getInsertSQLForArchiveTable(bulk.getArchivedTableName(), columnValues, bulk.getTableName());
      } else {
         sql = this.getSQLForInsert(bulk.getTableName(), columnValues);
      }

      return sql;
   }

   private String getInsertSQLForArchiveTable(String tableName, Map values, String liveTableName) throws QueryConstructionException {
      if (tableName != null && !tableName.trim().equals("")) {
         if (values != null && !values.isEmpty()) {
            StringBuilder buffer = new StringBuilder(100);
            buffer.append("INSERT INTO ");
            buffer.append(this.getDBSpecificTableName(tableName));
            buffer.append(" (");
            StringBuilder valueBuffer = new StringBuilder(30);
            Set keys = values.keySet();
            Map<Column, Object> dyMap = new LinkedHashMap<>();
            Iterator itr = keys.iterator();

            while (itr.hasNext()) {
               Column column = (Column)itr.next();
               Object value = values.get(column);
               if (column.getDefinition() != null && column.getDefinition().isDynamic()) {
                  dyMap.put(column, value);
               } else {
                  String columnName = this.getDBSpecificColumnName(column.getColumnName());
                  buffer.append(columnName);
                  if (value == QueryConstants.PREPARED_STMT_CONST) {
                     valueBuffer.append(this.getDBSpecificEncryptionString(column, "?"));
                  } else {
                     int type = column.getType();
                     if (this.isNumeric(type)) {
                        if (!this.isNumeric(value)) {
                           OUT.log(
                              Level.WARNING,
                              "Column {0} type {1} and value \"{2}\" type {3} mismatch",
                              new Object[]{column, getSQLTypeAsString(type), value, value.getClass()}
                           );
                           throw new QueryConstructionException("Column Type and value doesn't match");
                        }

                        valueBuffer.append(value.toString());
                     } else {
                        this.processNonNumericColumn(value, column, valueBuffer);
                     }
                  }

                  if (itr.hasNext() || !dyMap.isEmpty()) {
                     buffer.append(",");
                     valueBuffer.append(",");
                  }
               }
            }

            if (!dyMap.isEmpty()) {
               this.getDCSQLGeneratorForTable(liveTableName).getColumnsBufferForInsert(liveTableName, dyMap, buffer);
               this.getDCSQLGeneratorForTable(liveTableName).getValueBufferForInsert(liveTableName, dyMap, valueBuffer);
            }

            buffer.append(") VALUES (");
            buffer.append(valueBuffer.toString());
            buffer.append(")");
            String returnString = buffer.toString();
            OUT.log(Level.FINE, "getInsertSQLForArchiveTable(): SQL formed is : \n{0}", returnString);
            return returnString;
         } else {
            throw new QueryConstructionException("Values to be inserted are not given");
         }
      } else {
         throw new QueryConstructionException("Table name should not be null");
      }
   }

   @Override
   protected void processSortColumn(SortColumn sortColumn, StringBuilder buffer, List selectColumns, List<SortColumn> sortColumns, List<Table> derivedTableList) throws QueryConstructionException {
      if (sortColumn.isCaseSensitive() && (sortColumn.getColumn().getType() == 12 || sortColumn.getColumn().getType() == 1)) {
         int sortColIdx = sortColumns.indexOf(sortColumn);
         if (sortColIdx != -1) {
            int csColumns = 0;

            for (int i = 0; i < sortColIdx; i++) {
               if (sortColumns.get(i).isCaseSensitive() && (sortColumns.get(i).getColumn().getType() == 12 || sortColumns.get(i).getColumn().getType() == 1)) {
                  csColumns++;
               }
            }

            buffer.append(selectColumns.size() + csColumns + 1);
         }
      } else {
         super.processSortColumn(sortColumn, buffer, selectColumns, derivedTableList);
      }
   }

   @Override
   protected String formSelectClause(List columnsList, List caseSensitiveColumns, SelectQuery sq) throws QueryConstructionException {
      StringBuilder buff = new StringBuilder(super.formSelectClause(columnsList, caseSensitiveColumns, sq));
      if (null != sq) {
         for (SortColumn sortColumn : sq.getSortColumns()) {
            if (sortColumn.isCaseSensitive() && (sortColumn.getColumn().getType() == 12 || sortColumn.getColumn().getType() == 1)) {
               buff.append(", CONVERT(VARBINARY(MAX), ").append(this.processSimpleColumn(sortColumn.getColumn(), false, null, null)).append(")");
            }
         }

         buff.append(" ");
      }

      return buff.toString();
   }

   protected String getUpdateSQLForColumn(String tableName, ColumnDefinition updateColumnDefinition, List<String> pkColumns) throws QueryConstructionException {
      String updateColumnName = updateColumnDefinition.getColumnName();
      if (tableName != null && updateColumnName != null) {
         StringBuffer buffer = new StringBuffer();
         buffer.append("UPDATE ");
         buffer.append(this.getDBSpecificTableName(tableName));
         buffer.append("SET ");
         buffer.append(updateColumnName);
         buffer.append(" = ");
         Column column = new Column(tableName, updateColumnName);
         column.setDefinition(updateColumnDefinition);
         buffer.append(this.getDBSpecificEncryptionString(column, "?"));
         if (pkColumns != null) {
            buffer.append(" WHERE ");
            int count = 0;

            for (String pkColumn : pkColumns) {
               if (count != 0) {
                  buffer.append(" , ");
               }

               buffer.append(pkColumn + " = ?");
               count++;
            }
         }

         return buffer.toString();
      } else {
         throw new QueryConstructionException("Expected proper table name and column name to generate Update SQL");
      }
   }

   @Override
   public String getSchemaQuery() {
      return "SELECT SCHEMA_NAME()";
   }

   private Query getLeftMostQuery(Query leftQuery) {
      if (leftQuery instanceof UnionQuery) {
         UnionQuery uq = (UnionQuery)leftQuery;
         leftQuery = uq.getLeftQuery();
         return this.getLeftMostQuery(leftQuery);
      } else {
         return leftQuery;
      }
   }

   private void validateUnionQuery(Query leftQuery, Query rightQuery) throws QueryConstructionException {
      leftQuery = this.getLeftMostQuery(leftQuery);
      if (leftQuery.getSortColumns() != null
         && !leftQuery.getSortColumns().isEmpty()
         && leftQuery.getRange() != null
         && rightQuery.getSortColumns() != null
         && !rightQuery.getSortColumns().isEmpty()
         && rightQuery.getRange() == null) {
         OUT.log(
            Level.SEVERE,
            "UNION operator must have an equal number of expressions in their target lists.  Please check your right query.The SortColumn and Range Expressions is present in the left Query but either SortColumn/Range Expressions are missing from the right query. "
         );
         throw new QueryConstructionException(
            "UNION operator must have an equal number of expressions in their target lists. Please check your right query.The SortColumn and Range Expressions is present in the left Query but either SortColumn/Range Expressions are missing from the right query. "
         );
      } else if (leftQuery.getSortColumns() != null
         && !leftQuery.getSortColumns().isEmpty()
         && leftQuery.getRange() == null
         && rightQuery.getSortColumns() != null
         && !rightQuery.getSortColumns().isEmpty()
         && rightQuery.getRange() != null) {
         OUT.log(
            Level.SEVERE,
            "UNION operator must have an equal number of expressions in their target lists. Please check your left query.The SortColumn and Range Expressions is present in the right Query but either SortColumn/Range Expressions are missing from the left query. "
         );
         throw new QueryConstructionException(
            "UNION operator must have an equal number of expressions in their target lists. Please check your left query.The SortColumn and Range Expressions is present in the right Query but either SortColumn/Range Expressions are missing from the left query. "
         );
      }
   }

   @Override
   protected String getUnionSQL(Query query) throws QueryConstructionException {
      if (query instanceof UnionQuery) {
         UnionQuery current = (UnionQuery)query;
         Query leftQuery = current.getLeftQuery();
         Query rightQuery = current.getRightQuery();
         if (!this.supportForOffsetAndFetch) {
            this.sql2008Gen.modifyUQ(leftQuery, rightQuery);
         } else {
            this.modifyUQ(leftQuery, rightQuery);
         }

         boolean retainDuplicateRows = current.isRetainDuplicateRows();
         String leftSQL = null;
         String rightSQL = null;
         if (leftQuery != null) {
            leftSQL = this.getUnionSQL(leftQuery);
         }

         if (rightQuery != null) {
            rightSQL = this.getUnionSQL(rightQuery);
         }

         if (leftSQL != null && rightSQL != null) {
            String unionString = retainDuplicateRows ? " UNION ALL " : " UNION ";
            String sqlString = leftSQL + unionString + rightSQL;
            OUT.log(Level.FINE, "Ansi92SQLGenerator.getSQLForSelect(): SQL formed is : {0}", sqlString);
            return sqlString;
         }
      } else if (query instanceof SelectQuery) {
         SelectQuery sq = (SelectQuery)query;
         String sqlString = this.getSQLForSelectQuery(sq);
         return "(".concat(sqlString).concat(")");
      }

      return null;
   }

   private void removeSortColumns(Query leftQuery, Query rightQuery) {
      if (leftQuery.getSortColumns() != null && leftQuery.getRange() == null) {
         List sort_cols = leftQuery.getSortColumns();

         for (int i = 0; i < sort_cols.size(); i++) {
            leftQuery.removeSortColumn((SortColumn)sort_cols.get(i));
         }
      }

      if (rightQuery.getSortColumns() != null && rightQuery.getRange() == null) {
         List sort_cols = rightQuery.getSortColumns();

         for (int i = 0; i < sort_cols.size(); i++) {
            rightQuery.removeSortColumn((SortColumn)sort_cols.get(i));
         }
      }
   }

   private void modifyUQ(Query leftQuery, Query rightQuery) throws QueryConstructionException {
      this.removeSortColumns(leftQuery, rightQuery);
      this.validateUnionQuery(leftQuery, rightQuery);
   }

   @Override
   protected String getModifiedUnionSQL(String unionSQL) {
      return !this.supportForOffsetAndFetch ? super.getModifiedUnionSQL(unionSQL) : "SELECT * FROM ( " + unionSQL + ")ORG_QUERY";
   }

   @Override
   protected String getComparatorString(Column column, int comparator, boolean isCaseSensitive) throws QueryConstructionException {
      if (column.getDefinition() != null) {
         String dataType = column.getDefinition().getDataType();
         if (DataTypeUtil.isEDT(dataType)) {
            dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
         }

         if (dataType.equalsIgnoreCase("CHAR") && column.getDefinition().getMaxLength() == -1) {
            if (comparator == 0) {
               return super.getComparatorString(column, 2, isCaseSensitive);
            }

            if (comparator == 1) {
               return super.getComparatorString(column, 3, isCaseSensitive);
            }
         }
      }

      return super.getComparatorString(column, comparator, isCaseSensitive);
   }

   @Override
   protected String escapeSquareBracket(String valueStr) throws QueryConstructionException {
      return valueStr.replace(String.valueOf('['), String.valueOf(this.getEscapeCharacter()) + '[');
   }

   @Override
   protected String processOrderByandRange(String unionsql, String orderbyclause, Range range) throws QueryConstructionException {
      if (orderbyclause == null && range != null) {
         throw new QueryConstructionException("Range Query cannot construct without order by clause");
      } else {
         return super.processOrderByandRange(unionsql, orderbyclause, range);
      }
   }

   @Override
   protected void processSortColumnForNullsOrder(boolean isAscending, Boolean isNullsFirst, String colName, StringBuilder sortColBuffer) {
      boolean isNullsFirstVal = isNullsFirst;
      if (isAscending != isNullsFirstVal) {
         sortColBuffer.insert(0, "CASE WHEN " + colName + (isNullsFirstVal ? " IS NOT NULL " : " IS NULL ") + "THEN 1 ELSE 0 END, ");
      }
   }

   protected String getSQLToGetDependentTableNamesFromTrigger(String triggerName) {
      return "SELECT referenced_entity_name  FROM sys.sql_expression_dependencies AS sed INNER JOIN sys.objects AS o ON sed.referencing_id = o.object_id  WHERE referencing_id = OBJECT_ID(N'"
         + triggerName
         + "')";
   }

   public String getTriggerName(String tableName) {
      return tableName + "_Trigger";
   }

   @Override
   protected void processCaseExpressionValue(StringBuilder columnBuffer, Boolean value) {
      columnBuffer.append(value ? 1 : 0);
   }

   public void setSupportFilteredUniqueIndex(boolean b) {
      this.supportFilteredUniqueIndex = b;
   }

   void setSupportForOffsetAndFetch(boolean b) {
      this.supportForOffsetAndFetch = b;
   }

   public MssqlSQLGenerator.Mssql2005SQLGenerator getSql2005Generator() {
      return this.sql2005Gen;
   }

   protected String getLockKeyword() {
      return " WITH (UPDLOCK) ";
   }

   @Override
   protected String getFromClause(List tablesList, List joins, List<Table> derivedTableList, Map<Table, List<IndexHintClause>> indexHintMap, boolean lockStatus) throws QueryConstructionException {
      if (tablesList == null || tablesList.isEmpty()) {
         throw new QueryConstructionException("Tables from which the columns have to be selected is not given");
      } else if (joins != null && !joins.isEmpty()) {
         return this.formJoinString(joins, derivedTableList, lockStatus);
      } else {
         StringBuilder fromBuffer = new StringBuilder(300);
         Table mainTable = (Table)tablesList.get(0);
         if (mainTable instanceof DerivedTable) {
            DerivedTable derivedTable = (DerivedTable)mainTable;
            fromBuffer.append("(");
            String subQuery = this.getSQLForSelect(derivedTable.getSubQuery());
            fromBuffer.append(subQuery);
            fromBuffer.append(") ");
         }

         String tableName = mainTable instanceof ArchiveTable ? ((ArchiveTable)mainTable).getArchiveTableName() : mainTable.getTableName();
         String tableAlias = mainTable instanceof ArchiveTable ? ((ArchiveTable)mainTable).getArchiveTableAlias() : mainTable.getTableAlias();
         fromBuffer.append(this.getDBSpecificTableName(tableName));
         if (tableAlias != null && !tableName.equals(tableAlias)) {
            fromBuffer.append(" ");
            fromBuffer.append(this.getDBSpecificTableName(tableAlias));
         }

         if (!(mainTable instanceof DerivedTable) && !(mainTable instanceof CommonTableExpression) && lockStatus) {
            fromBuffer.append(this.getLockKeyword());
         }

         return fromBuffer.toString();
      }
   }

   @Override
   protected String getSQLForSelectQuery(SelectQuery query) throws QueryConstructionException {
      String sql = super.getSQLForSelectQuery(query);
      OUT.fine(sql);
      return sql;
   }

   private String formJoinString(List joins, List<Table> derivedTableList, boolean lockStatus) throws QueryConstructionException {
      StringBuilder fromBuffer = new StringBuilder(300);
      Join baseJoin = (Join)joins.get(0);
      Table t_base = baseJoin.getBaseTable();
      String actualBaseTableName = t_base instanceof ArchiveTable ? ((ArchiveTable)t_base).getArchiveTableAlias() : baseJoin.getBaseTableAlias();
      String baseTable1 = t_base instanceof ArchiveTable ? ((ArchiveTable)t_base).getInvisibleTableName() : baseJoin.getBaseTableName();
      String baseTableAlias = t_base instanceof ArchiveTable ? ((ArchiveTable)t_base).getInvisibleTableAlias() : baseJoin.getBaseTableAlias();
      if (t_base instanceof DerivedTable) {
         DerivedTable derivedTable = (DerivedTable)t_base;
         fromBuffer.append("(");
         String subQuery = this.getSQLForSelect(derivedTable.getSubQuery());
         fromBuffer.append(subQuery);
         fromBuffer.append(") ");
         fromBuffer.append(this.getDBSpecificTableName(derivedTable.getTableAlias()));
      } else {
         fromBuffer.append(this.getDBSpecificTableName(baseTable1));
         if (baseTableAlias != null && !baseTable1.equals(baseTableAlias)) {
            fromBuffer.append(' ');
            fromBuffer.append(this.getDBSpecificTableName(baseTableAlias));
         }

         if (!(t_base instanceof CommonTableExpression) && lockStatus) {
            fromBuffer.append(this.getLockKeyword());
         }
      }

      for (int i = 0; i < joins.size(); i++) {
         Join join = (Join)joins.get(i);
         fromBuffer.append(this.getJoinString(join));
         fromBuffer.append(this.getJoinReferencedTableString(join, lockStatus));
         fromBuffer.append(" ON ");
         fromBuffer.append(this.getJoinCriteriaString(join, actualBaseTableName, derivedTableList));
      }

      return fromBuffer.toString();
   }

   private String getJoinReferencedTableString(Join join, boolean lockStatus) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder(super.getJoinReferencedTableString(join));
      Table referencedTable = join.getReferencedTable();
      if (!(referencedTable instanceof DerivedTable) && !(referencedTable instanceof CommonTableExpression) && lockStatus) {
         buffer.append(this.getLockKeyword());
      }

      return buffer.toString();
   }

   @Override
   protected String getRecursivekeyword(List<CommonTableExpression> ctelist) {
      return "";
   }

   protected String getSQLToRetrieveConnectionDetails() {
      return "select * from sys.dm_exec_connections where session_id = @@SPID;";
   }

   public class Mssql2005SQLGenerator {
      String getAlterColumnQuery(AlterOperation ao) throws QueryConstructionException {
         ColumnDefinition colDef = (ColumnDefinition)ao.getAlterObject();
         String tableName = ao.getTableName();
         String colName = colDef.getColumnName();
         String defValConsName = MssqlSQLGenerator.this.getDefaultConstraintName(colName, ao.getDefaultValueConstraintName());
         StringBuilder query = new StringBuilder();
         TableDefinition td = null;

         try {
            td = MetaDataUtil.getTableDefinitionByName(tableName);
         } catch (MetaDataException var17) {
            throw new QueryConstructionException("Error fetching oldColDef", var17);
         }

         ColumnDefinition oldColDef = td.getColumnDefinitionByName(colName);
         PrimaryKeyDefinition pk = td.getPrimaryKey();
         boolean isPKColumn = pk.getColumnList().contains(colName);
         if (isPKColumn) {
            colDef.setNullable(false);
            query.append("ALTER TABLE ").append(MssqlSQLGenerator.this.getDBSpecificTableName(tableName)).append(" ");
            query.append("DROP CONSTRAINT ");
            query.append(MssqlSQLGenerator.this.getConstraintName(ao.getActualConstraintName() == null ? pk.getName() : ao.getActualConstraintName()));
            query.append(';');
         }

         List<UniqueKeyDefinition> uniqueKeys = new ArrayList<>();
         if (td.getUniqueKeys() != null) {
            for (UniqueKeyDefinition uk : td.getUniqueKeys()) {
               if (uk.getColumns().contains(colName)) {
                  uniqueKeys.add(uk);
               }
            }
         }

         for (UniqueKeyDefinition ukx : uniqueKeys) {
            if (oldColDef.isNullable() && ukx.getColumns().size() == 1) {
               String triggerName = tableName + "_" + ukx.getName();
               query.append(MssqlSQLGenerator.this.getSQLForDeleteTrigger(triggerName));
               query.append(";");
               query.append(
                  MssqlSQLGenerator.this.getSQLForDropIndex(tableName, ao.getActualConstraintName() == null ? ukx.getName() : ao.getActualConstraintName())
               );
               query.append(";");
            } else {
               query.append("ALTER TABLE ");
               query.append(MssqlSQLGenerator.this.getDBSpecificTableName(tableName));
               query.append(" DROP CONSTRAINT ");
               query.append(MssqlSQLGenerator.this.getConstraintName(ao.getActualConstraintName() == null ? ukx.getName() : ao.getActualConstraintName()));
               query.append(";");
            }
         }

         List<IndexDefinition> indexes = new ArrayList<>();
         if (td.getIndexes() != null) {
            for (IndexDefinition idx : td.getIndexes()) {
               if (idx.getColumns().contains(colName)) {
                  indexes.add(idx);
               }
            }
         }

         for (IndexDefinition idxx : indexes) {
            query.append(MssqlSQLGenerator.this.getSQLForDropIndex(tableName, idxx.getName()));
            query.append(";");
         }

         Object oldDefVal = oldColDef.getDefaultValue();
         if (null != oldDefVal || defValConsName.equals(ao.getDefaultValueConstraintName())) {
            query.append(MssqlSQLGenerator.this.getSQLForDropDefValConstraint(tableName, defValConsName));
            query.append(';');
         }

         query.append("ALTER TABLE ").append(MssqlSQLGenerator.this.getDBSpecificTableName(tableName)).append(" ");
         query.append(" ALTER COLUMN ");
         query.append(MssqlSQLGenerator.this.getDBSpecificColumnName(colName));
         query.append(" ");
         MssqlSQLGenerator.this.appendColumnAttributesForAlter(ao.getOperationType(), colDef, query);
         query.append(" ");
         Object newDefVal = colDef.getDefaultValue();
         if (null != newDefVal) {
            query.append(';');
            query.append(MssqlSQLGenerator.this.getSQLForAddDefValConstraint(tableName, colName, defValConsName, colDef.getDataType(), newDefVal));
            query.append(' ');
         }

         for (UniqueKeyDefinition ukxx : uniqueKeys) {
            if (ukxx.getColumns().size() > 1 || ukxx.getColumns().size() == 1 && !colDef.isNullable()) {
               query.append(";ALTER TABLE ");
               query.append(MssqlSQLGenerator.this.getDBSpecificTableName(tableName));
               query.append(" ADD CONSTRAINT ");
               query.append(MssqlSQLGenerator.this.getConstraintName(ukxx.getName()));
               query.append(" UNIQUE ");
               MssqlSQLGenerator.this.setColumnNamesFromList(ukxx.getColumns(), query, null);
               query.append(";");
            }
         }

         if (isPKColumn) {
            query.append(';');
            query.append("ALTER TABLE ").append(MssqlSQLGenerator.this.getDBSpecificTableName(tableName)).append(" ");
            query.append("ADD CONSTRAINT ");
            query.append(MssqlSQLGenerator.this.getConstraintName(pk.getName()));
            query.append(" PRIMARY KEY ");
            MssqlSQLGenerator.this.setColumnNamesFromList(pk.getColumnList(), query, null);
            query.append(' ');
         }

         for (IndexDefinition idxx : indexes) {
            query.append(MssqlSQLGenerator.this.getSQLForIndex(td.getTableName(), idxx));
            query.append(";");
         }

         return query.toString();
      }

      String processUniqueKeys(TableDefinition td) throws QueryConstructionException {
         List uniqueKeys = td.getUniqueKeys();
         if (uniqueKeys != null && uniqueKeys.size() > 0) {
            PrimaryKeyDefinition pkDefn = td.getPrimaryKey();
            Iterator it = uniqueKeys.iterator();
            boolean first_uniqueKey = true;
            StringBuilder buffer = new StringBuilder(200);
            List pkCols = pkDefn.getColumnList();
            int pkColSize = pkCols.size();
            String pkColumnName = null;
            if (pkColSize == 1) {
               pkColumnName = (String)pkCols.get(0);
            }

            while (it.hasNext()) {
               UniqueKeyDefinition ukd = (UniqueKeyDefinition)it.next();
               if (this.canCreateUniqueConstraint(td, ukd)) {
                  List ukCols = ukd.getColumns();
                  int ukColSize = ukCols.size();
                  String ukColName = null;
                  if (ukColSize == 1 && ((String)ukCols.get(0)).equals(pkColumnName)) {
                     MssqlSQLGenerator.OUT
                        .log(
                           Level.WARNING,
                           "A column cannot have a unique constraint as true, if it alone participates in the PKDefinition of that tableDefinition. TableName :: {0}, columnName :: {1}",
                           new Object[]{pkDefn.getTableName(), pkColumnName}
                        );
                     String bufferStr = buffer.toString();
                     if (bufferStr.trim().endsWith(",")) {
                        bufferStr = bufferStr.trim();
                        buffer = new StringBuilder(bufferStr.substring(0, bufferStr.length() - 1));
                     }
                  } else {
                     if (!first_uniqueKey) {
                        buffer.append(", ");
                     }

                     buffer.append("CONSTRAINT ").append(MssqlSQLGenerator.this.getConstraintName(ukd.getName()));
                     buffer.append(" UNIQUE NONCLUSTERED ");
                     MssqlSQLGenerator.this.addUniqueKeyName(buffer, ukd.getName());
                     buffer.append("(");
                     Iterator cols = ukd.getColumns().iterator();

                     while (cols.hasNext()) {
                        String name = (String)cols.next();
                        buffer.append(MssqlSQLGenerator.this.getDBSpecificColumnName(name));
                        if (cols.hasNext()) {
                           buffer.append(",");
                        }
                     }

                     buffer.append(")");
                     first_uniqueKey = false;
                  }
               }
            }

            return buffer.toString();
         } else {
            return null;
         }
      }

      public boolean isTriggerForUK(AlterOperation alterOperation, AlterTableQuery completeQuery) {
         if (4 != alterOperation.getOperationType() && 5 != alterOperation.getOperationType()) {
            return false;
         } else {
            String tableName = alterOperation.getTableName();
            TableDefinition tDef = null;

            try {
               tDef = MetaDataUtil.getTableDefinitionByName(tableName);
            } catch (MetaDataException var10) {
               throw new IllegalArgumentException(var10.getMessage(), var10);
            }

            UniqueKeyDefinition ukDef = null;
            if (alterOperation.getAlterObject() instanceof String) {
               String ukName = (String)alterOperation.getAlterObject();
               ukDef = tDef.getUniqueKeyDefinitionByName(ukName);
            } else {
               ukDef = (UniqueKeyDefinition)alterOperation.getAlterObject();
            }

            if (ukDef != null && ukDef.getColumns().size() == 1) {
               ColumnDefinition cd = tDef.getColumnDefinitionByName(ukDef.getColumns().get(0));
               if (cd == null) {
                  for (AlterOperation ao : completeQuery.getAlterOperations()) {
                     if (ao.getOperationType() == 1) {
                        ColumnDefinition colDef = (ColumnDefinition)ao.getAlterObject();
                        if (colDef.getColumnName().equals(ukDef.getColumns().get(0))) {
                           cd = colDef;
                           break;
                        }
                     }
                  }
               }

               if (cd != null) {
                  return cd.isNullable();
               } else {
                  throw new IllegalArgumentException(
                     "Unknoun column name specified " + ukDef.getColumns().get(0) + " in UniqueKeyDefinition " + ukDef.getName()
                  );
               }
            } else {
               return false;
            }
         }
      }

      public boolean canCreateUniqueConstraint(TableDefinition td, UniqueKeyDefinition ukd) {
         List columns = ukd.getColumns();
         if (columns.size() > 1) {
            return true;
         } else {
            String columnName = (String)columns.get(0);
            ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
            return cd != null && !cd.isNullable();
         }
      }

      String getSQLCreateTriggerForUK(String triggerName, TableDefinition td, UniqueKeyDefinition ukd, boolean validate) {
         if (validate && this.canCreateUniqueConstraint(td, ukd)) {
            return null;
         } else {
            String tableName = td.getTableName();
            List columns = ukd.getColumns();
            String columnName = (String)columns.get(0);
            ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
            StringBuilder buf = new StringBuilder("CREATE TRIGGER ");
            buf.append(triggerName);
            buf.append("\n");
            buf.append("\nON ");
            buf.append(tableName);
            buf.append("\n FOR UPDATE,INSERT ");
            buf.append("\nAS ");
            buf.append(" \nIF EXISTS");
            buf.append("\n(SELECT * ");
            buf.append("\nFROM Inserted AS I");
            buf.append("\nJOIN " + tableName + " AS S");
            buf.append("\nON I." + columnName + "= S." + columnName + " AND NOT(" + this.getPKCondition(td, "I", "S") + "))");
            buf.append("\nBEGIN");
            buf.append("\nROLLBACK TRAN");
            buf.append("\nRAISERROR('Duplicate values not permitted',16,1)");
            buf.append("\nEND");
            String triggerStr = buf.toString();
            MssqlSQLGenerator.OUT.log(Level.FINER, "Trigger created for table {0} column {1} is {2}", new Object[]{tableName, columnName, triggerStr});
            return triggerStr;
         }
      }

      private String getPKCondition(TableDefinition td, String lhsTableAlias, String rhsTableAlias) {
         PrimaryKeyDefinition pkd = td.getPrimaryKey();
         if (pkd == null) {
            return null;
         } else {
            List columnNames = pkd.getColumnList();
            StringBuilder pkCon = new StringBuilder();

            for (int i = 0; i < columnNames.size(); i++) {
               String columnName = (String)columnNames.get(i);
               if (i > 0) {
                  pkCon.append(" AND ");
               }

               pkCon.append(" ( ");
               pkCon.append(lhsTableAlias);
               pkCon.append(".");
               pkCon.append(columnName);
               pkCon.append(" = ");
               pkCon.append(rhsTableAlias);
               pkCon.append(".");
               pkCon.append(columnName);
               pkCon.append(")");
            }

            return pkCon.toString();
         }
      }
   }

   private class Mssql2008SQLGenerator {
      private Mssql2008SQLGenerator() {
      }

      private void validateUnionQuery(Query leftQuery, Query rightQuery) throws QueryConstructionException {
         leftQuery = MssqlSQLGenerator.this.getLeftMostQuery(leftQuery);
         if (leftQuery.getSortColumns() != null && leftQuery.getRange() != null && rightQuery.getSortColumns() != null && rightQuery.getRange() == null) {
            MssqlSQLGenerator.OUT
               .log(
                  Level.SEVERE,
                  "UNION operator must have an equal number of expressions in their target lists. Please check your right query.The SortColumn and Range Expressions is present in the left Query but either SortColumn/Range Expressions or both are missing from the right query. "
               );
            throw new QueryConstructionException(
               "UNION operator must have an equal number of expressions in their target lists. Please check your right query.The SortColumn and Range Expressions is present in the left Query but either SortColumn/Range Expressions or both are missing from the right query. "
            );
         } else if (leftQuery.getSortColumns() != null && leftQuery.getRange() == null && rightQuery.getSortColumns() != null && rightQuery.getRange() != null) {
            MssqlSQLGenerator.OUT
               .log(
                  Level.SEVERE,
                  "UNION operator must have an equal number of expressions in their target lists. Please check your left query.The SortColumn and Range Expressions is present in the right Query but either SortColumn/Range Expressions or both are missing from the left query. "
               );
            throw new QueryConstructionException(
               "UNION operator must have an equal number of expressions in their target lists. Please check your left query.The SortColumn and Range Expressions is present in the right Query but either SortColumn/Range Expressions or both are missing from the left query. "
            );
         }
      }

      private String formDeleteSQLFromSelectQueryWithRange(String selectSQL) {
         return selectSQL.replaceFirst("SELECT \\*", "DELETE ORG_QUERY");
      }

      private void modifyUQ(Query leftQuery, Query rightQuery) throws QueryConstructionException {
         this.validateUnionQuery(leftQuery, rightQuery);
         MssqlSQLGenerator.this.removeSortColumns(leftQuery, rightQuery);
      }
   }
}
