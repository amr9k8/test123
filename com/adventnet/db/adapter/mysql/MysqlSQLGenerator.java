package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.BulkInsertObject;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.CaseExpression;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CommonTableExpression;
import com.adventnet.ds.query.CreateTableLike;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.IndexHintClause;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.LocaleColumn;
import com.adventnet.ds.query.Operation;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.conf.Configuration;
import com.zoho.mickey.api.DataTypeUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MysqlSQLGenerator extends Ansi92SQLGenerator {
   private static final Logger OUT = Logger.getLogger(MysqlSQLGenerator.class.getName());
   static String collationName = null;
   protected String collationString = "collate utf8_general_ci";
   protected String collationStringForEncryptedCols = "collate utf8_general_ci";
   protected boolean isDBCaseSensitive = true;
   protected String defaultCharacterSet = null;
   protected boolean hasCollation = true;

   public void setSupportsCollation(boolean hasCollation) {
      this.hasCollation = hasCollation;
      OUT.log(Level.INFO, "hasCollation :: [{0}]", this.hasCollation);
   }

   public void setCollation(String collationStr) {
      this.collationString = " COLLATE " + collationStr;
      OUT.log(Level.INFO, "collationString :: [{0}]", this.collationString);
   }

   public void setCollationForEncryptedCols(String collationStr) {
      this.collationStringForEncryptedCols = " COLLATE " + collationStr;
      OUT.log(Level.INFO, "collationStringForEncryptedCols :: [{0}]", this.collationString);
   }

   public void setIsDBCaseSensitive(boolean isDBCaseSensitive) {
      this.isDBCaseSensitive = isDBCaseSensitive;
      OUT.log(Level.INFO, "isDBCaseSensitive :: [{0}]", this.isDBCaseSensitive);
   }

   public void setDefaultCharacterSet(String defaultCharacterSet) {
      this.defaultCharacterSet = defaultCharacterSet;
      OUT.log(Level.INFO, "defaultCharacterSet :: [{0}]", defaultCharacterSet);
   }

   public MysqlSQLGenerator() {
      this.dbType = "mysql";
   }

   @Override
   public String getSQLForOnDuplicateCondition(String tableName, String[] columnNames, InsertQueryImpl.Condition onDuplicateCondition) throws QueryConstructionException {
      String OnDuplicateSQL = null;
      if (onDuplicateCondition == InsertQueryImpl.Condition.ON_DUPLICATE_PK_UPDATE) {
         String updateSQL = " ON DUPLICATE KEY UPDATE ";

         List<String> pkCols;
         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            pkCols = td.getPrimaryKey().getColumnList();
         } catch (MetaDataException var10) {
            throw new QueryConstructionException("Exception while fetching metadata info of table " + tableName, var10);
         }

         for (int i = 0; i < columnNames.length; i++) {
            String columnName = columnNames[i];
            if (!pkCols.contains(columnName)) {
               columnName = this.getDBSpecificColumnName(columnName);
               updateSQL = updateSQL + columnName + " = values(" + columnName + ")";
               if (i != columnNames.length - 1) {
                  updateSQL = updateSQL + ", ";
               }
            }
         }

         OnDuplicateSQL = updateSQL;
      } else if (onDuplicateCondition == InsertQueryImpl.Condition.ON_DUPLICATE_PK_IGNORE) {
         String updateSQL = " ON DUPLICATE KEY UPDATE ";

         List<String> pkCols;
         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            pkCols = td.getPrimaryKey().getColumnList();
         } catch (MetaDataException var9) {
            throw new QueryConstructionException("Exception while fetching metadata info of table " + tableName, var9);
         }

         for (int ix = 0; ix < columnNames.length; ix++) {
            String columnName = columnNames[ix];
            if (pkCols.contains(columnName)) {
               columnName = this.getDBSpecificColumnName(columnName);
               updateSQL = updateSQL + columnName + " = values(" + columnName + ")";
               break;
            }
         }

         OnDuplicateSQL = updateSQL;
      }

      return OnDuplicateSQL;
   }

   @Override
   public String getSQLForPreparedStmtSelect(Query query, Query originalQuery) throws QueryConstructionException {
      SelectQueryImpl sq = (SelectQueryImpl)originalQuery;
      String sql = sq.getPreparedStatementSQL().getMysqlSQL();
      if (sql == null) {
         sql = super.getSQLForSelect(query);
         sq.getPreparedStatementSQL().setMysqlSQL(sql);
         sq.makeImmutable();
      }

      return sql;
   }

   @Override
   public String getSQLForDelete(DeleteQuery query) throws QueryConstructionException {
      String tableName = query.getTableName();
      Criteria criteria = query.getCriteria();
      List<Join> joins = query.getJoins();
      int numOfRows = query.getLimit();
      StringBuilder buff = new StringBuilder();
      buff.append("DELETE FROM ");
      buff.append(this.getDBSpecificTableName(tableName));
      if (!joins.isEmpty()) {
         if (numOfRows < 0) {
            buff.append(" USING ");
            buff.append(this.formJoinString(joins, Collections.emptyList())).append(" ");
            if (criteria != null) {
               String whereClause = this.formCriteriaForDelete(criteria);
               if (whereClause != null) {
                  buff.append(whereClause);
               }
            }

            List<CommonTableExpression> cteList = query.getCteList();
            if (!cteList.isEmpty()) {
               buff.insert(0, this.getSQLForCTE(cteList));
            }

            return buff.toString();
         } else {
            throw new QueryConstructionException("ORDER BY and LIMIT cannot be used with JOIN");
         }
      } else {
         String deleteSQL = this.formCriteriaForDelete(criteria);
         if (deleteSQL != null) {
            buff.append(deleteSQL);
         }

         if (numOfRows > 0) {
            List sortcolumns = query.getSortColumns();
            List selectCols = new ArrayList();
            List iscaseSenCols = new ArrayList();
            String orderbySQL = this.getOrderByClause(sortcolumns, selectCols, null, iscaseSenCols);
            if (orderbySQL != null) {
               buff.append(orderbySQL);
            }

            buff.append(" LIMIT ");
            buff.append(numOfRows);
         }

         return buff.toString();
      }
   }

   @Override
   protected String getColumnNameForUpdateSetClause(Column column) {
      String tableName = column.getTableAlias();
      String columnName = column.getColumnName();
      return tableName != null
         ? this.getDBSpecificTableName(tableName) + "." + this.getDBSpecificColumnName(columnName)
         : this.getDBSpecificColumnName(columnName);
   }

   /** @deprecated */
   @Override
   public String getSQLForUpdate(List tableList, Map newValues, Criteria criteria, List joins) throws QueryConstructionException {
      Table baseTable = (Table)tableList.get(0);
      String tableName = baseTable.getTableName();
      return this.getSQLForUpdate(tableName, newValues, criteria, joins);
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
            updateBuffer.append(this.formJoinString(joins, null));
            updateBuffer.append(" SET ");
            updateBuffer.append(setSQL);
            if (whereClause != null) {
               updateBuffer.append(" WHERE (");
               updateBuffer.append(whereClause);
               updateBuffer.append(")");
            }

            String sql = updateBuffer.toString();
            OUT.log(Level.FINE, "MysqlSQLGenerator.getSQLForUpdateQuery(): SQL formed is : {0}", sql);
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
   public String getSQLForUpdate(String tableName, Map newValues, Criteria criteria, List joins) throws QueryConstructionException {
      if (tableName == null) {
         throw new QueryConstructionException("Table name can not be null");
      } else {
         StringBuilder updateBuffer = new StringBuilder(100);
         String setSQL = this.getUpdateColumnsSQL(tableName, newValues);
         String whereClause = this.formWhereClause(criteria, false, null);
         updateBuffer.append("UPDATE ");
         String joinString = joins != null && !joins.isEmpty() ? this.formJoinString(joins, null) : this.getDBSpecificTableName(tableName);
         updateBuffer.append(joinString);
         updateBuffer.append(" SET ");
         updateBuffer.append(setSQL);
         if (whereClause != null) {
            updateBuffer.append(" WHERE (");
            updateBuffer.append(whereClause);
            updateBuffer.append(")");
         }

         String sql = updateBuffer.toString();
         OUT.log(Level.FINE, "MysqlSQLGenerator.getSQLForUpdateQuery(): SQL formed is : {0}", sql);
         return sql;
      }
   }

   @Override
   protected String getJoinString(Join join) {
      return join.isOptimized() ? " STRAIGHT_JOIN " : super.getJoinString(join);
   }

   @Override
   protected String formSelectClause(List columnsList, List caseSensitiveColumns, SelectQuery sq) throws QueryConstructionException {
      if (columnsList != null && !columnsList.isEmpty()) {
         StringBuilder selectClause = new StringBuilder(250);
         int columnsLength = columnsList.size();
         String columnString = null;

         for (int i = 0; i < columnsLength; i++) {
            Column column = (Column)columnsList.get(i);
            StringBuilder colBuffer = new StringBuilder(40);
            boolean caseSensitive = false;
            this.processColumn(
               column, colBuffer, caseSensitiveColumns.contains(column), sq == null ? null : sq.getDerivedTables(), Ansi92SQLGenerator.Clause.SELECT
            );
            selectClause.append(colBuffer.toString());
            this.getAliasedColumn(sq, column, selectClause);
            if (i + 1 < columnsLength) {
               selectClause.append(",");
            }
         }

         return selectClause.toString();
      } else {
         throw new QueryConstructionException("Select columns not given");
      }
   }

   @Override
   public String getSQLForLock(List tableList) throws QueryConstructionException {
      String lockSQL = "LOCK TABLES";
      int tabSize = tableList.size();

      for (int i = 0; i < tabSize; i++) {
         if (i != 0) {
            lockSQL = lockSQL + ",";
         }

         lockSQL = lockSQL + " " + this.getDBSpecificTableName((String)tableList.get(i)) + " READ";
      }

      return lockSQL;
   }

   @Override
   public String getSQLForLock(String tableName) throws QueryConstructionException {
      return "LOCK TABLE " + this.getDBSpecificTableName(tableName) + " READ";
   }

   @Override
   protected void appendCreateIndexForCreateTable(StringBuilder buffer, TableDefinition tabDefn, String createTableOptions) throws QueryConstructionException {
      PrimaryKeyDefinition pkd = tabDefn.getPrimaryKey();
      List<String> pkColumnList = pkd.getColumnList();
      List fkList = tabDefn.getForeignKeyList();
      List idxDefs = tabDefn.getIndexes();
      if (fkList == null && idxDefs == null) {
         buffer.append(createTableOptions == null ? " ENGINE = InnoDB" : createTableOptions);
      } else {
         buffer.deleteCharAt(buffer.length() - 1);
         if (fkList != null) {
            int size = fkList.size();

            for (int i = 0; i < size; i++) {
               ForeignKeyDefinition fkDefn = (ForeignKeyDefinition)fkList.get(i);
               List<String> fkColumnList = fkDefn.getFkColumns();
               if (!fkColumnList.equals(pkColumnList)) {
                  String fkIdxStr = this.getForeignKeyIndex(fkDefn, i);
                  buffer.append(",");
                  buffer.append(fkIdxStr);
               }
            }
         }

         if (idxDefs != null) {
            int size = idxDefs.size();

            for (int ix = 0; ix < size; ix++) {
               String idxStr = this.getStringForIndexDefinition((IndexDefinition)idxDefs.get(ix), tabDefn);
               buffer.append(",").append(idxStr);
            }
         }

         buffer.append(")");
         buffer.append(createTableOptions == null ? " ENGINE = InnoDB" : createTableOptions);
      }
   }

   private String getStringForIndexDefinition(IndexDefinition idxDef, TableDefinition td) {
      StringJoiner indexString = new StringJoiner(" ");
      StringJoiner columnString = new StringJoiner(",", "(", ")");
      String indexProps = "";
      indexString.add("INDEX").add(this.getConstraintName(idxDef.getName()));

      for (IndexColumnDefinition icd : idxDef.getColumnDefnitions()) {
         String dataType = td.getColumnDefinitionByName(icd.getColumnName()).getDataType();
         String columnName = icd.getColumnName();
         indexProps = this.getIndexPropString(icd.isAscending());
         DataTypeDefinition udt = dataType != null ? DataTypeManager.getDataTypeDefinition(dataType) : null;
         if (udt != null && udt.getMeta() != null) {
            String indexStr = udt.getDTSQLGenerator(this.getDBType()).getSQLForIndexColumn(icd);
            if (indexStr != null) {
               columnString.add(indexStr);
            } else {
               columnString.add(String.join("", this.getDBSpecificColumnName(columnName), indexProps));
            }
         } else {
            String size = "";
            if (icd.getSize() != -1) {
               size = String.join("", "(", String.valueOf(idxDef.getSize(columnName)), ")");
            }

            columnString.add(String.join("", this.getDBSpecificColumnName(columnName), size, indexProps));
         }
      }

      indexString.add(columnString.toString());
      return indexString.toString();
   }

   @Override
   public String getSQLForCreateTable(TableDefinition tabDefn, String createTableOptions) throws QueryConstructionException {
      if (createTableOptions == null || createTableOptions.trim().length() == 0) {
         createTableOptions = " ENGINE=INNODB";
      }

      return super.getSQLForCreateTable(tabDefn, createTableOptions);
   }

   @Override
   protected void addUniqueKeyName(StringBuilder buffer, String ukName) throws QueryConstructionException {
      buffer.append(" " + ukName);
   }

   @Override
   protected String getDefaultValue(String dataType, Object defVal, ColumnDefinition colDef) throws QueryConstructionException {
      if (defVal == null) {
         return null;
      } else {
         if (DataTypeUtil.isEDT(dataType)) {
            dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
         }

         String retVal = "";
         if (dataType.equals("INTEGER")
            || dataType.equals("BIGINT")
            || dataType.equals("CHAR")
            || dataType.equals("SCHAR")
            || dataType.equals("NCHAR")
            || dataType.equals("DATE")
            || dataType.equals("DATETIME")
            || dataType.equals("TIMESTAMP")
            || dataType.equals("TIME")
            || dataType.equals("FLOAT")
            || dataType.equals("DOUBLE")
            || dataType.equals("DECIMAL")
            || dataType.equals("TINYINT")) {
            retVal = "'" + this.escapeSpecialCharacters(String.valueOf(defVal), 12) + "'";
         } else if (dataType.equals("BOOLEAN")) {
            String defaultValue = String.valueOf(defVal);
            if (!defaultValue.equalsIgnoreCase("true")
               && !defaultValue.equalsIgnoreCase("1")
               && !defaultValue.equalsIgnoreCase("t")
               && !defaultValue.equalsIgnoreCase("y")
               && !defaultValue.equalsIgnoreCase("yes")) {
               retVal = "0";
            } else {
               retVal = "1";
            }
         } else if (DataTypeUtil.isUDT(dataType)) {
            retVal = DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()).getDefaultValue(defVal);
         }

         String characterSet = null;

         try {
            characterSet = MetaDataUtil.getAttribute(colDef.getTableName() + "." + colDef.getColumnName() + ".characterset-mysql");
         } catch (MetaDataException var7) {
            OUT.log(Level.SEVERE, "Exception occurred while getting characterset and collation.");
            throw new QueryConstructionException("Exception occurred while getting charcaterset and collation for column: " + colDef.getColumnName(), var7);
         }

         return this.appendCharacterSetForValue(retVal, characterSet);
      }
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
      boolean keyOrUnique = colDef.isKey() || colDef.isUnique();
      String dataTypeStr = null;
      if (dataType.equals("BOOLEAN")) {
         return "TINYINT(1)";
      } else {
         if (dataType.equals("SCHAR")) {
            dataTypeStr = "BLOB";
         } else if (!dataType.equals("CHAR") && !dataType.equals("NCHAR")) {
            if (dataType.equals("INTEGER")) {
               if (maxLength <= 0 || maxLength > 10) {
                  OUT.log(
                     Level.WARNING,
                     "maxLength of a INTEGER column ["
                        + colDef.getTableName()
                        + "."
                        + colDef.getColumnName()
                        + "] cannot be ["
                        + maxLength
                        + "], hence it is considered as [10]."
                  );
                  maxLength = 10;
               }

               dataTypeStr = "INT(" + maxLength + ")";
            } else if (dataType.equals("BIGINT")) {
               if (maxLength <= 0 || maxLength > 19) {
                  OUT.log(
                     Level.WARNING,
                     "maxLength of a BIGINT column ["
                        + colDef.getTableName()
                        + "."
                        + colDef.getColumnName()
                        + "] cannot be ["
                        + maxLength
                        + "], hence it is considered as [19]."
                  );
                  maxLength = 19;
               }

               dataTypeStr = "BIGINT(" + maxLength + ")";
            } else if (dataType.equals("FLOAT") || dataType.equals("DOUBLE")) {
               dataTypeStr = dataType;
            } else if (dataType.equals("DECIMAL")) {
               dataTypeStr = dataType + "(" + (maxLength == 0 ? 16 : maxLength) + ", " + (precision == 0 ? 2 : precision) + ")";
            } else if (dataType.equals("TINYINT")) {
               if (maxLength == 0) {
                  maxLength = 4;
               }

               dataTypeStr = "TINYINT(" + maxLength + ")";
            } else if (!dataType.equals("BLOB") && !dataType.equals("SBLOB")) {
               if (DataTypeUtil.isUDT(dataType)) {
                  if (DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()) != null) {
                     dataTypeStr = DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()).getDBDataType(colDef);
                  } else {
                     dataTypeStr = super.getDBDataType(colDef);
                  }
               } else {
                  dataTypeStr = super.getDBDataType(colDef);
               }
            } else if (maxLength > 65535) {
               dataTypeStr = "LONGBLOB";
            } else {
               dataTypeStr = "BLOB";
            }
         } else {
            if (maxLength == 0) {
               maxLength = 50;
            }

            if (maxLength <= 255 && maxLength != -1) {
               dataTypeStr = "VARCHAR(" + maxLength + ")";
            } else {
               if (keyOrUnique) {
                  throw new QueryConstructionException("Key or Unique Column size can not be -1 or more than 255 characters");
               }

               if (maxLength > 65535) {
                  dataTypeStr = "LONGTEXT";
               } else {
                  dataTypeStr = "TEXT";
               }
            }
         }

         String characterSet = null;
         String collation = null;

         try {
            characterSet = MetaDataUtil.getAttribute(colDef.getTableName() + "." + colDef.getColumnName() + ".characterset-mysql");
            collation = MetaDataUtil.getAttribute(colDef.getTableName() + "." + colDef.getColumnName() + ".collation-mysql");
         } catch (MetaDataException var10) {
            OUT.log(Level.SEVERE, "Exception occurred while getting characterset and collation.");
            throw new QueryConstructionException("Exception occurred while getting charcaterset and collation for column: " + colDef.getColumnName(), var10);
         }

         if (characterSet != null) {
            dataTypeStr = dataTypeStr + " CHARACTER SET " + characterSet;
         }

         if (collation != null) {
            dataTypeStr = dataTypeStr + " COLLATE " + collation;
         }

         return dataTypeStr;
      }
   }

   @Override
   protected void appendSeperatorForAlterOperation(StringBuilder buffer, AlterOperation prevOperation, AlterOperation currentOperation) throws QueryConstructionException {
      if (buffer.length() == 0) {
         buffer.append("ALTER TABLE ");
         buffer.append(this.getDBSpecificTableName(currentOperation.getTableName()));
      } else if (buffer.length() > 0) {
         buffer.append(", ");
      }
   }

   @Override
   protected void appendStringForAlterOperation(TableDefinition td, AlterOperation ao, StringBuilder buffer) throws QueryConstructionException {
      this.appendStringForAlterOperation(td, ao, buffer, false, null);
   }

   protected void appendStringForAlterOperation(TableDefinition td, AlterOperation ao, StringBuilder buffer, boolean isRevert, AlterOperation oldAO) throws QueryConstructionException {
      String tableName = ao.getTableName();
      int operationType = ao.getOperationType();
      Object alterObject = ao.getAlterObject();
      switch (operationType) {
         case 1:
            ColumnDefinition colDef = (ColumnDefinition)alterObject;
            if (colDef.getUniqueValueGeneration() != null && ao.fillUVHValues()) {
               buffer.append(" ADD ");
               buffer.append(this.getDBSpecificColumnName(colDef.getColumnName()));
               buffer.append(" ");
               this.appendColumnAttributes(operationType, colDef, buffer);
               buffer.append(" AUTO_INCREMENT UNIQUE");
            } else {
               super.appendStringForAlterOperation(td, ao, buffer);
            }
            break;
         case 2:
         case 3:
         case 4:
         case 11:
         default:
            super.appendStringForAlterOperation(td, ao, buffer);
            break;
         case 5:
            buffer.append(" DROP INDEX ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? (String)alterObject : ao.getActualConstraintName()));
            break;
         case 6:
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)alterObject;
            List<String> pkList = td.getPrimaryKey().getColumnList();
            List<String> fkList = fkDef.getFkColumns();
            if (!pkList.equals(fkList)) {
               buffer.append(" ADD INDEX ");
               buffer.append(this.getDBSpecificColumnName(fkDef.getName() + "_IDX"));
               this.setColumnNamesFromList(fkDef.getFkColumns(), buffer, null);
               buffer.append(", ");
            }

            buffer.append(super.getSQLForAddForeignKey(fkDef));
            break;
         case 7:
            String delFKName = (String)alterObject;
            buffer.append(" DROP FOREIGN KEY ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? delFKName : ao.getActualConstraintName()));
            List<String> pkListx = td.getPrimaryKey().getColumnList();
            if (isRevert || !td.getForeignKeyList().isEmpty()) {
               ForeignKeyDefinition fDefxx = isRevert ? (ForeignKeyDefinition)oldAO.getAlterObject() : td.getForeignKeyDefinitionByName(delFKName);
               List<String> idListx = fDefxx.getFkColumns();
               if (!pkListx.equals(idListx)) {
                  buffer.append(", DROP INDEX ");
                  buffer.append(this.getDBSpecificColumnName(delFKName + "_IDX"));
               }
            }
            break;
         case 8:
            PrimaryKeyDefinition pkD = isRevert ? (PrimaryKeyDefinition)oldAO.getAlterObject() : td.getPrimaryKey();
            List<String> pkList = pkD.getColumnList();
            if (!td.getForeignKeyList().isEmpty()) {
               for (ForeignKeyDefinition fDef : td.getForeignKeyList()) {
                  IndexDefinition indexDefx = this.getIndexDefForFK(fDef);
                  List<String> idListx = fDef.getFkColumns();
                  if (pkList.equals(idListx)) {
                     buffer.append(this.getSQLForIndex(ao.getTableName(), indexDefx, false));
                     buffer.append(" , ");
                  }
               }
            }

            buffer.append(" DROP PRIMARY KEY");
            break;
         case 9:
            PrimaryKeyDefinition pkDef = (PrimaryKeyDefinition)alterObject;
            buffer.append(" ADD PRIMARY KEY ");
            buffer.append(this.getConstraintName(pkDef.getName()));
            this.setColumnNamesFromList(pkDef.getColumnList(), buffer, null);
            List<String> pkList = pkDef.getColumnList();
            if (!td.getForeignKeyList().isEmpty()) {
               for (ForeignKeyDefinition fDefx : td.getForeignKeyList()) {
                  List<String> idListx = fDefx.getFkColumns();
                  if (pkList.equals(idListx)) {
                     buffer.append(", DROP INDEX ");
                     buffer.append(this.getDBSpecificColumnName(fDefx.getName() + "_IDX"));
                  }
               }
            }
            break;
         case 10:
            if (PersistenceInitializer.onSAS()) {
               buffer.append(this.getSQLForIndex(ao.getTableName(), (IndexDefinition)alterObject, false));
            } else {
               IndexDefinition idxDef = (IndexDefinition)alterObject;
               buffer.append("ADD INDEX ");
               buffer.append(this.getConstraintName(idxDef.getName()));
               buffer.append(" ");
               this.setColumnNamesFromList(idxDef.getColumns(), buffer, tableName);
            }
            break;
         case 12:
            buffer.append(" CHANGE ");
            String renColName_Old = ((String[])alterObject)[0];
            String renColName_New = ((String[])alterObject)[1];
            buffer.append(this.getDBSpecificColumnName(renColName_Old));
            buffer.append(" ");
            buffer.append(this.getDBSpecificColumnName(renColName_New));
            buffer.append(" ");
            ColumnDefinition renColDef = null;
            renColDef = td.getColumnDefinitionByName(renColName_Old);
            this.appendColumnAttributes(operationType, renColDef, buffer);
            break;
         case 13:
            buffer.append(" RENAME ");
            buffer.append(this.getDBSpecificTableName((String)alterObject));
            break;
         case 14:
            ForeignKeyDefinition fk = (ForeignKeyDefinition)alterObject;
            buffer.append(" DROP FOREIGN KEY ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? fk.getName() : ao.getActualConstraintName()));
            ForeignKeyDefinition oldfkDef = td.getForeignKeyDefinitionByName(fk.getName());
            List<String> pkList = td.getPrimaryKey().getColumnList();
            List<String> oldfkList = oldfkDef.getFkColumns();
            List<String> fkList = fk.getFkColumns();
            if (!oldfkList.equals(fkList)) {
               if (!oldfkList.equals(pkList)) {
                  buffer.append(", DROP INDEX ");
                  buffer.append(this.getDBSpecificColumnName((ao.getActualConstraintName() == null ? fk.getName() : ao.getActualConstraintName()) + "_IDX"));
               }

               buffer.append("; ALTER TABLE ");
               buffer.append(this.getDBSpecificTableName(tableName));
               if (!fkList.equals(pkList)) {
                  buffer.append(" ADD INDEX ");
                  buffer.append(this.getDBSpecificColumnName(fk.getName() + "_IDX"));
                  this.setColumnNamesFromList(fk.getFkColumns(), buffer, null);
                  buffer.append(", ");
               }
            } else {
               buffer.append("; ALTER TABLE ");
               buffer.append(this.getDBSpecificTableName(tableName));
            }

            buffer.append(super.getSQLForAddForeignKey(fk));
            break;
         case 15:
            UniqueKeyDefinition uk = (UniqueKeyDefinition)alterObject;
            buffer.append(" DROP INDEX ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? uk.getName() : ao.getActualConstraintName()));
            buffer.append("; ALTER TABLE ");
            buffer.append(this.getDBSpecificTableName(tableName));
            buffer.append(super.getSQLForAddUniqueKey(uk));
            break;
         case 16:
            IndexDefinition idx = (IndexDefinition)alterObject;
            buffer.append(" DROP INDEX ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? idx.getName() : ao.getActualConstraintName()));
            buffer.append("; ALTER TABLE ");
            buffer.append(this.getDBSpecificTableName(tableName));
            buffer.append("ADD INDEX ");
            buffer.append(this.getConstraintName(idx.getName()));
            buffer.append(" ");
            this.setColumnNamesFromList(idx.getColumns(), buffer, tableName);
            break;
         case 17:
            PrimaryKeyDefinition pk = (PrimaryKeyDefinition)((Object[])alterObject)[1];
            buffer.append(" DROP PRIMARY KEY; ALTER TABLE ");
            buffer.append(this.getDBSpecificTableName(tableName));
            PrimaryKeyDefinition oldpkD = isRevert ? (PrimaryKeyDefinition)oldAO.getAlterObject() : td.getPrimaryKey();
            List<String> oldPKList = oldpkD.getColumnList();
            List<String> pkList = pk.getColumnList();
            if (!oldPKList.equals(pkList) && !td.getForeignKeyList().isEmpty()) {
               for (ForeignKeyDefinition fDef : td.getForeignKeyList()) {
                  IndexDefinition indexDef = this.getIndexDefForFK(fDef);
                  List<String> idList = fDef.getFkColumns();
                  if (oldPKList.equals(idList)) {
                     buffer.append(this.getSQLForIndex(ao.getTableName(), indexDef, false));
                     buffer.append(" , ");
                  }

                  if (pkList.equals(idList)) {
                     buffer.append("DROP INDEX ");
                     buffer.append(this.getDBSpecificColumnName(fDef.getName() + "_IDX"));
                     buffer.append(" , ");
                  }
               }
            }

            buffer.append(" ADD PRIMARY KEY ");
            buffer.append(this.getConstraintName(pk.getName()));
            this.setColumnNamesFromList(pk.getColumnList(), buffer, null);
      }
   }

   private String getForeignKeyIndex(ForeignKeyDefinition fkDefn, int index) {
      StringBuilder fkIdxBuffer = new StringBuilder();
      String constraintName = this.getConstraintName(fkDefn.getName());
      fkIdxBuffer.append("INDEX ");
      fkIdxBuffer.append(constraintName.substring(0, constraintName.lastIndexOf("`")));
      fkIdxBuffer.append("_IDX`");
      fkIdxBuffer.append(" (");
      List fkCols = fkDefn.getForeignKeyColumns();
      int size = fkCols.size();

      for (int i = 0; i < size; i++) {
         if (i != 0) {
            fkIdxBuffer.append(",");
         }

         ForeignKeyColumnDefinition fkColDefn = (ForeignKeyColumnDefinition)fkCols.get(i);
         String colName = fkColDefn.getLocalColumnDefinition().getColumnName();
         fkIdxBuffer.append(this.getDBSpecificColumnName(colName));
      }

      fkIdxBuffer.append(")");
      return fkIdxBuffer.toString();
   }

   @Override
   protected String lhsOfCriterion(Column column, boolean caseSensitive, int comparator, List<Table> derivedTableList) throws QueryConstructionException {
      if (!(column instanceof Function)
         && !(column instanceof Operation)
         && column.getColumn() == null
         && !(column instanceof DerivedColumn)
         && !(column instanceof CaseExpression)) {
         StringBuilder colBuffer = new StringBuilder(40);
         int type = column.getType();
         if (comparator != 20 && comparator != 21 && comparator != 22 && comparator != 23 || type != 91 && type != 93 && type != 92) {
            colBuffer.append(this.processSimpleColumn(column, false, null, null));
            return colBuffer.toString();
         } else {
            throw new UnsupportedOperationException(
               "BEGIN_WITH, FINISH_WITH, CONSISTS_OF, NOT_CONSISTS_OF comparators are not supported for DATE, TIME, TIMESTAMP types"
            );
         }
      } else {
         return super.lhsOfCriterion(column, caseSensitive, comparator, derivedTableList);
      }
   }

   @Override
   protected void modifyAndFormCriteria(
      Column column, StringBuilder whereBuffer, String lhString, String rhString, Object value, boolean isCaseSensitive, int comparator
   ) throws QueryConstructionException {
      int type = column.getType();
      if (type != 16 && !rhString.trim().equals("IS NULL") && !rhString.trim().equals("IS NOT NULL")) {
         if (comparator == 20 || comparator == 21) {
            if (type == 6 || type == 8 || type == 3) {
               rhString = this.convertToString(column, rhString);
            }

            lhString = (comparator == 20 ? "LEFT( " : "RIGHT( ") + lhString + " , CHAR_LENGTH( " + rhString + " ))";
            if (type == 6 || type == 8 || type == 3) {
               lhString = this.convertToString(column, lhString);
            }
         }

         if (comparator == 22 || comparator == 23) {
            lhString = "LOCATE( " + rhString + "," + lhString + " )";
         }
      }

      super.modifyAndFormCriteria(column, whereBuffer, lhString, rhString, value, isCaseSensitive, comparator);
   }

   private String convertToString(Column column, String colString) {
      return "CAST( " + colString + " AS CHAR )";
   }

   @Override
   protected String processSimpleColumn(Column column, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      return this.processSimpleColumn(column, true, null, columnBelongsToClause);
   }

   @Override
   protected String processSimpleColumn(Column column, boolean caseSensitive, List<Table> derivedTableList, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      int type = column.getType();
      String retVal = null;
      String tableName = column.getTableAlias();
      String columnName = column.getColumnName();
      if (column instanceof LocaleColumn) {
         tableName = ((LocaleColumn)column).getColumn().getTableAlias();
         columnName = ((LocaleColumn)column).getColumn().getColumnName();
      }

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

      if (tableName != null) {
         if (this.isAliasedColumnOfDerivedTable(derivedTableList, tableName, columnName)) {
            retVal = this.getDBSpecificTableName(tableName) + "." + this.getDBSpecificColumnAlias(columnName);
         } else {
            retVal = this.getDBSpecificTableName(tableName) + "." + this.getDBSpecificColumnName(columnName);
         }

         if (column instanceof LocaleColumn) {
            LocaleColumn lc = (LocaleColumn)column;
            if (null != getCollationString(lc.getLocale())) {
               String collationString = " COLLATE " + getCollationString(lc.getLocale());
               retVal = retVal + collationString;
            }
         }
      } else {
         retVal = this.getDBSpecificColumnName(columnName);
         if (column instanceof LocaleColumn) {
            LocaleColumn lc = (LocaleColumn)column;
            if (null != getCollationString(lc.getLocale())) {
               String collationString = " COLLATE " + getCollationString(lc.getLocale());
               retVal = retVal + collationString;
            }
         }
      }

      retVal = this.getDBSpecificDecryptionString(column, retVal);
      boolean isExpression = column instanceof Function || column instanceof Operation;
      if (column.getDataType() != null && DataTypeUtil.isUDT(column.getDataType()) && !isExpression) {
         return DataTypeManager.getDataTypeDefinition(column.getDataType())
            .getDTSQLGenerator(this.getDBType())
            .handleCaseSensitive(retVal, caseSensitive, column.isEncrypted(), columnBelongsToClause);
      } else if ((!this.hasCollation || PersistenceInitializer.onSAS()) && caseSensitive && (type == 12 || type == 1) && !isExpression) {
         return "BINARY " + retVal;
      } else if (this.hasCollation
         && columnBelongsToClause == Ansi92SQLGenerator.Clause.SELECT
         && !column.isEncrypted()
         && (type == 12 || type == 1)
         && !isExpression) {
         return caseSensitive
            ? retVal
               + (
                  !this.isDBCaseSensitive
                     ? this.collationString
                        + (column.getColumnName().equals(column.getColumnAlias()) ? " AS " + this.getDBSpecificColumnAlias(column.getColumnAlias()) : "")
                     : ""
               )
            : retVal
               + (
                  this.isDBCaseSensitive
                     ? this.collationString
                        + (column.getColumnName().equals(column.getColumnAlias()) ? " AS " + this.getDBSpecificColumnAlias(column.getColumnAlias()) : "")
                     : ""
               );
      } else {
         return retVal;
      }
   }

   public static String getCollationString(Locale locale) {
      List<String> list = new ArrayList<>();
      String languageName = locale.getDisplayLanguage();
      list.add("swedish");
      list.add("polish");
      list.add("turkish");
      list.add("spanish");
      list.add("czech");
      list.add("danish");
      list.add("hungarian");
      list.add("lithuanian");
      list.add("icelandic");
      list.add("latvian");
      list.add("romanian");
      list.add("slovenian");
      list.add("estonian");
      list.add("slovak");
      list.add("spanish2");
      list.add("roman");
      list.add("persian");
      list.add("esperanto");
      list.add("sinhala");
      return list.contains(languageName.toLowerCase(Locale.ENGLISH)) ? "utf8_" + languageName.toLowerCase(Locale.ENGLISH) + "_ci" : null;
   }

   @Override
   protected String getOrderByClause(List sortColumns, List selectColumns, List<Table> derivedTableList, List<Column> isCaseSensitive) throws QueryConstructionException {
      if (sortColumns.isEmpty()) {
         return null;
      } else {
         StringBuilder orderByBuffer = new StringBuilder(100);
         orderByBuffer.append(" ORDER BY ");
         int sortColsSize = sortColumns.size();

         for (int i = 0; i < sortColsSize; i++) {
            StringBuilder sortColBuffer = new StringBuilder();
            SortColumn sortCol = (SortColumn)sortColumns.get(i);
            if (sortCol.isCaseSensitive()) {
               isCaseSensitive.add(sortCol.getColumn());
            }

            if (sortCol == SortColumn.NULL_COLUMN) {
               sortColBuffer.append(" NULL");
               if (i + 1 < sortColsSize) {
                  sortColBuffer.append(", ");
               }

               orderByBuffer.append((CharSequence)sortColBuffer);
            } else {
               this.processSortColumn(sortCol, sortColBuffer, selectColumns, derivedTableList);
               boolean ascending = sortCol.isAscending();
               Boolean isNullsFirst = sortCol.isNullsFirst();
               if (!ascending) {
                  sortColBuffer.append(" DESC");
               }

               if (isNullsFirst != null) {
                  StringBuilder colNameForOrderBy = new StringBuilder();
                  this.processSortColumn(sortCol, colNameForOrderBy, Collections.EMPTY_LIST, derivedTableList);
                  this.processSortColumnForNullsOrder(ascending, isNullsFirst, colNameForOrderBy.toString(), sortColBuffer);
               }

               orderByBuffer.append((CharSequence)sortColBuffer);
               if (i + 1 < sortColsSize) {
                  orderByBuffer.append(", ");
               }
            }
         }

         return orderByBuffer.toString();
      }
   }

   @Override
   protected void processSortColumnForNullsOrder(boolean isAscending, Boolean isNullsFirst, String colName, StringBuilder sortColBuffer) {
      if (isAscending != isNullsFirst) {
         sortColBuffer.insert(0, colName + (isNullsFirst ? " IS NOT NULL, " : " IS NULL, "));
      }
   }

   @Override
   protected String appendCharacterSetForValue(String value, String characterSet) {
      return characterSet != null ? "_" + characterSet + " " + value : value;
   }

   @Override
   protected String escapeBackSlash(String value) {
      if (value.indexOf(this.getEscapeCharacter()) != -1) {
         String toReplace = String.valueOf(this.getEscapeCharacter());
         OUT.log(Level.FINEST, "Before: To Replace {0}", toReplace);
         if (toReplace.equals("\\")) {
            toReplace = "\\\\";
         }

         String replaceString = toReplace + toReplace;
         OUT.log(Level.FINEST, "After: To Replace {0}", toReplace);
         OUT.log(Level.FINEST, "Replacement algo from {0} to {1}", new String[]{toReplace, replaceString});
         String valueStr = value.replaceAll(toReplace, replaceString);
         OUT.log(Level.FINEST, "Value Str {0}", valueStr);
         return valueStr;
      } else {
         return value;
      }
   }

   @Override
   protected String getDBSpecificValueString(String valueStr, Column column, int type, int comparator, boolean isCaseSensitive, String characterSet) {
      if (!this.isNumeric(type)) {
         if (DataTypeUtil.isUDT(type)) {
            valueStr = DataTypeManager.getDataTypeDefinition(type)
               .getDTSQLGenerator(this.getDBType())
               .handleCaseSensitive(valueStr, isCaseSensitive, column.isEncrypted(), Ansi92SQLGenerator.Clause.WHERE);
            valueStr = this.appendCharacterSetForValue(valueStr, characterSet);
         } else if (!PersistenceInitializer.onSAS()) {
            StringBuilder buffer = new StringBuilder();
            if (this.hasCollation && !(column instanceof LocaleColumn)) {
               buffer.append(" _");
               buffer.append(this.defaultCharacterSet);
               buffer.append(" ");
               buffer.append(valueStr);
               buffer.append(" ");
               if ((column.getType() == 1 || column.getType() == 12 || column.getType() == 2004 && column.isEncrypted())
                  && this.isDBCaseSensitive != isCaseSensitive) {
                  buffer.append(this.collationString);
               } else if (column.getType() == 2004 && !column.isEncrypted() && !isCaseSensitive) {
                  buffer.append(this.collationString.replace("_bin", "_general_ci"));
               } else if (this.isDBCaseSensitive && isCaseSensitive && column.isEncrypted()) {
                  buffer.append(this.collationStringForEncryptedCols);
               }

               return buffer.toString();
            }
         } else {
            valueStr = this.appendCharacterSetForValue(valueStr, characterSet);
            if (isCaseSensitive && (type == 12 || type == 1)) {
               valueStr = " BINARY " + valueStr;
            }
         }
      }

      return valueStr;
   }

   @Override
   protected String getEscapeStringForSlash() {
      return " ESCAPE '" + this.getEscapeStr() + "'";
   }

   @Override
   protected char getEscapeCharacter() {
      return '\\';
   }

   @Override
   protected String getEscapeStr() {
      return this.getEscapeCharacter() + String.valueOf(this.getEscapeCharacter());
   }

   @Override
   public String getDBSpecificColumnName(String columnName) {
      columnName = columnName.replaceAll("`", "``");
      return columnName != null && columnName.equals("*") ? columnName : "`" + columnName + "`";
   }

   @Override
   protected String getDBSpecificColumnAlias(String columnAlias) {
      return this.getDBSpecificColumnName(columnAlias);
   }

   @Override
   public String getDBSpecificTableName(String tableName) {
      this.validateTableAlias(tableName);
      tableName = tableName.replaceAll("`", "``");
      return "`" + tableName + "`";
   }

   private void validateTableAlias(String tableAlias) {
      if (!Configuration.getBoolean("newValidateTableAlias", "false")) {
         if (tableAlias.contains("\\")) {
            throw new IllegalArgumentException("Table alias cannot have characters ::( \\ )");
         }
      } else if (tableAlias.contains("--") || tableAlias.contains(";") || tableAlias.contains("\\")) {
         throw new IllegalArgumentException("Table alias cannot have characters ::( -- , ; , \\)");
      }
   }

   @Override
   protected String getConstraintName(String constraintName) {
      return "`" + constraintName + "`";
   }

   @Override
   public String getDBSpecificEncryptionString(Column column, String value) {
      if (column.isEncrypted()) {
         if (DataTypeUtil.isUDT(column.getDataType())) {
            return DataTypeManager.getDataTypeDefinition(column.getDataType()).getDTSQLGenerator(this.getDBType()).getDTSpecificEncryptionString(column, value);
         } else {
            return column.isEncrypted() ? "AES_ENCRYPT(" + value + ", '" + this.getKey() + "')" : value;
         }
      } else {
         return value;
      }
   }

   @Override
   public String getDBSpecificDecryptionString(Column column, String value) {
      if (column.isEncrypted()) {
         return DataTypeUtil.isUDT(column.getDataType())
            ? DataTypeManager.getDataTypeDefinition(column.getDataType()).getDTSQLGenerator(this.dbType).getDTSpecificDecryptionString(column, value)
            : "CONVERT( " + this.getDecryptSQL(value, column.getDataType()) + " USING " + this.defaultCharacterSet + ")";
      } else {
         return value;
      }
   }

   @Override
   public String getDecryptSQL(String value, String dataType) {
      return DataTypeUtil.isUDT(dataType)
         ? DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.dbType).getDTSpecificDecryptionString(null, value)
         : "AES_DECRYPT(" + value + ", '" + this.getKey() + "')";
   }

   @Override
   protected String getValue(Object value, boolean isCaseSensitive) {
      return value.toString();
   }

   @Override
   public List<String> getUpdateSQLForModifyColumnDataEncryption(AlterTableQuery alterTableQuery) throws QueryConstructionException {
      List<String> updateQueries = new ArrayList<>();

      try {
         for (AlterOperation ao : alterTableQuery.getAlterOperations()) {
            if (ao.getOperationType() == 2) {
               StringBuilder strBuff = null;
               ColumnDefinition newColDef = (ColumnDefinition)ao.getAlterObject();
               String tableName = newColDef.getTableName();
               String columnName = newColDef.getColumnName();
               boolean isAlreadyEncryptedCol = this.isCurrentlyEncrypted(tableName, columnName);
               if (!newColDef.isEncryptedColumn() || !isAlreadyEncryptedCol) {
                  if (newColDef.isEncryptedColumn() || isAlreadyEncryptedCol) {
                     strBuff = new StringBuilder();
                     strBuff.append("UPDATE ");
                     strBuff.append(this.getDBSpecificTableName(tableName));
                     strBuff.append(" SET ");
                     strBuff.append(this.getDBSpecificColumnName(columnName));
                     strBuff.append(" = ");
                  }

                  if (newColDef.isEncryptedColumn() && !isAlreadyEncryptedCol) {
                     Column column = new Column(tableName, columnName);
                     column.setDefinition(newColDef);
                     strBuff.append(this.getDBSpecificEncryptionString(column, this.getDBSpecificColumnName(newColDef.getColumnName())));
                  } else if (!newColDef.isEncryptedColumn() && isAlreadyEncryptedCol) {
                     Column column = new Column(tableName, columnName);
                     column.setDefinition(MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(columnName));
                     strBuff.append(this.getDBSpecificDecryptionString(column, this.getDBSpecificColumnName(newColDef.getColumnName())));
                  }

                  if (strBuff != null) {
                     updateQueries.add(strBuff.toString());
                  }
               }
            }
         }

         return updateQueries;
      } catch (MetaDataException var12) {
         throw new QueryConstructionException("Exception occured during appendStringForDataEncryption", var12);
      }
   }

   @Override
   protected void appendCreateTableOptions(StringBuilder buff, String createTableOptions) {
      buff.append(createTableOptions == null ? " ENGINE = InnoDB" : createTableOptions);
   }

   @Override
   public String getSQLForCreateArchiveTable(CreateTableLike cloneTdleDetails, String createTableOptions, boolean isPush) throws QueryConstructionException {
      SelectQuery selectQry = cloneTdleDetails.getSelectQuery();
      if (selectQry != null) {
         return super.getSQLForCreateArchiveTable(cloneTdleDetails, createTableOptions, isPush);
      } else {
         ArchiveTable tableToBeCloned = cloneTdleDetails.getArchiveTable();
         StringBuilder buff = new StringBuilder();
         buff.append("CREATE TABLE ");
         String tableNameToBeCreated = isPush ? tableToBeCloned.getArchiveTableName() : tableToBeCloned.getInvisibleTableName();
         buff.append(this.getDBSpecificTableName(tableNameToBeCreated));
         buff.append(" LIKE ");
         buff.append(this.getDBSpecificTableName(tableToBeCloned.getArchiveTableName()));
         return buff.toString();
      }
   }

   @Override
   public String getBulkSql(BulkLoad bulk, BulkInsertObject bio) throws MetaDataException {
      StringBuilder sql = new StringBuilder("");
      StringBuilder setSql = new StringBuilder("");
      int noOfCols = 0;
      int i = 1;
      int scharCount = 0;
      sql.append("LOAD DATA LOCAL INFILE 'd:/file.dat' INTO TABLE ");
      sql.append(this.getDBSpecificTableName(bulk.isArchivedTable() ? bulk.getArchivedTableName() : bulk.getTableName()));
      sql.append(" FIELDS TERMINATED BY '\\t' LINES TERMINATED BY '\\r'");
      noOfCols = bio.getColNames().size();
      String hexString = "";
      String encryptStr = "";
      sql.append(" (");
      String columnDataType = "";

      for (String colName : bio.getColNames()) {
         columnDataType = bio.getColTypeNames().get(i++ - 1);
         if (DataTypeUtil.isEDT(columnDataType)) {
            columnDataType = DataTypeManager.getDataTypeDefinition(columnDataType).getBaseType();
         }

         if (columnDataType.equalsIgnoreCase("BLOB")
            || columnDataType.equalsIgnoreCase("LONGBLOB")
            || columnDataType.equalsIgnoreCase("SBLOB")
            || columnDataType.equalsIgnoreCase("NCHAR")
            || columnDataType.equalsIgnoreCase("SCHAR")
            || columnDataType.equalsIgnoreCase("CHAR")
            || columnDataType.equalsIgnoreCase("VARCHAR")
            || columnDataType.equalsIgnoreCase("TEXT")
            || columnDataType.equalsIgnoreCase("NTEXT")
            || columnDataType.equalsIgnoreCase("LONGTEXT")) {
            if (scharCount++ > 0) {
               setSql.append(", ");
            }

            sql.append("@");
            sql.append(colName);
            setSql.append(this.getDBSpecificColumnName(colName));
            setSql.append("=");
            hexString = "UNHEX(@" + colName + ")";
            if (!columnDataType.equalsIgnoreCase("SBLOB") && !columnDataType.equalsIgnoreCase("SCHAR")) {
               setSql.append(hexString);
            } else {
               OUT.log(Level.FINE, "Handling of Mickey Based Tables (Includes Encryption)");
               Column column = Column.getColumn(bulk.getTableName(), colName);
               ColumnDefinition colDef = MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(colName);
               column.setDefinition(colDef);
               encryptStr = this.getDBSpecificEncryptionString(column, hexString);
               setSql.append(encryptStr);
            }
         } else if (DataTypeUtil.isUDT(columnDataType)) {
            if (!DataTypeManager.getDataTypeDefinition(columnDataType).getMeta().processInput()) {
               continue;
            }

            OUT.log(Level.FINE, "Handling of Mickey Based Tables (Includes Encryption for UDT)");
            if (scharCount++ > 0) {
               setSql.append(", ");
            }

            sql.append("@");
            sql.append(colName);
            setSql.append(this.getDBSpecificColumnName(colName));
            setSql.append("=");
            hexString = "@" + colName;
            Column column = Column.getColumn(bulk.getTableName(), colName);
            ColumnDefinition colDef = MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(colName);
            column.setDefinition(colDef);
            encryptStr = this.getDBSpecificEncryptionString(column, hexString);
            setSql.append(encryptStr);
         } else {
            sql.append(this.getDBSpecificColumnName(colName));
         }

         sql.append(", ");
      }

      String formedSQL = sql.toString().trim();
      int pos = formedSQL.lastIndexOf(",");
      int length = formedSQL.length();
      if (formedSQL.endsWith(",") && pos == length - 1) {
         sql = sql.delete(sql.lastIndexOf(","), sql.length());
      }

      sql.append(") ");
      if (scharCount > 0) {
         sql.append("SET " + setSql.toString());
      }

      return sql.toString();
   }

   @Override
   protected void appendDeleteJoin(StringBuilder buff, Join join) throws QueryConstructionException {
      List<Join> joins = Arrays.asList(join);
      buff.append(" USING ");
      buff.append(this.formJoinString(joins, Collections.emptyList())).append(" ");
   }

   @Override
   protected String formCountSqlForGroupBy(String constructedSQL, String countSqlWithoutGroupBy, String groupByColumns) {
      return "select COUNT(DISTINCT " + groupByColumns + " ) " + countSqlWithoutGroupBy;
   }

   @Override
   public String getSQLWithHiddenEncryptionKey(String query) {
      String key = this.getKey();
      int index = query.indexOf("AES_DECRYPT");
      if (index == -1) {
         index = query.indexOf("AES_ENCRYPT");
      }

      if (index != -1) {
         index = query.indexOf('\'' + key + '\'', index);
         if (index != -1) {
            query = query.replace('\'' + key + '\'', '\'' + new String(new char[key.length()]).replaceAll("\u0000", "*") + '\'');
         }
      }

      return query;
   }

   void resetCollation() {
      this.collationString = "collate ";
      this.collationString = this.collationString
         + this.defaultCharacterSet
         + (this.isDBCaseSensitive ? (this.defaultCharacterSet.indexOf("_") >= 0 ? "_ci" : "_general_ci") : "_bin");
      this.collationStringForEncryptedCols = "collate " + collationName;
   }

   @Override
   public String getSQLForIndex(String tableName, IndexDefinition iDef) throws QueryConstructionException {
      return this.getSQLForIndex(tableName, iDef, true);
   }

   @Override
   public String getSQLForIndex(String tableName, IndexDefinition iDef, boolean createIndex) throws QueryConstructionException {
      StringJoiner indexString = new StringJoiner(" ");
      String idxQryStr = createIndex
         ? "CREATE INDEX " + this.getConstraintName(iDef.getName()) + " ON " + this.getDBSpecificTableName(tableName)
         : " ADD INDEX " + this.getConstraintName(iDef.getName());
      indexString.add(idxQryStr);
      indexString.add(this.getSQLForIndex(iDef));
      return indexString.toString();
   }

   private String getSQLForIndex(IndexDefinition iDef) throws QueryConstructionException {
      StringJoiner columnString = new StringJoiner(",", "(", ")");
      String indexProps = null;

      for (IndexColumnDefinition icd : iDef.getColumnDefnitions()) {
         String dataType = icd.getDataType();
         String columnName = icd.getColumnName();
         indexProps = this.getIndexPropString(icd.isAscending());
         DataTypeDefinition udt = dataType != null ? DataTypeManager.getDataTypeDefinition(dataType) : null;
         if (udt != null && udt.getMeta() != null) {
            String indexStr = udt.getDTSQLGenerator(this.getDBType()).getSQLForIndexColumn(icd);
            if (indexStr != null) {
               columnString.add(indexStr);
            } else {
               columnString.add(String.join("", this.getDBSpecificColumnName(columnName), indexProps));
            }
         } else {
            String size = "";
            if (iDef.getSize(columnName) != -1) {
               size = String.join("", "(", String.valueOf(iDef.getSize(columnName)), ")");
            }

            columnString.add(String.join("", this.getDBSpecificColumnName(columnName), size, indexProps));
         }
      }

      return columnString.toString();
   }

   private void validataIndexHint(String tableName, List<IndexHintClause> hintList) throws QueryConstructionException {
      boolean isUseIndexIdentified = false;
      boolean isForceIndexIdentified = false;
      IndexHintClause idxHint = null;

      for (int i = 0; i < hintList.size(); i++) {
         idxHint = hintList.get(i);
         if (idxHint.getIndexHint().equals("use")) {
            isUseIndexIdentified = true;
         } else if (idxHint.getIndexHint().equals("force")) {
            isForceIndexIdentified = true;
            if (idxHint.getIndexes() == null || idxHint.getIndexes().isEmpty()) {
               throw new QueryConstructionException("Index name list has to be given for FORCE index:: " + idxHint);
            }
         } else if (idxHint.getIndexHint().equals("ignore") && (idxHint.getIndexes() == null || idxHint.getIndexes().isEmpty())) {
            throw new QueryConstructionException("Index name list has to be given for IGNORE index:: " + idxHint);
         }
      }

      if (isUseIndexIdentified && isForceIndexIdentified) {
         throw new QueryConstructionException("Force Index and Use Index cannot be given for the same table " + tableName);
      }
   }

   @Override
   protected String formIndexHintSQL(Table table, List<IndexHintClause> hintList) throws QueryConstructionException {
      StringBuilder sb = new StringBuilder(300);
      if (hintList != null && !hintList.isEmpty()) {
         this.validataIndexHint(table.getTableName(), hintList);
         IndexHintClause idxHint = null;

         for (int i = 0; i < hintList.size(); i++) {
            idxHint = hintList.get(i);
            this.constructSQLForIndexHint(idxHint, sb);
         }

         return sb.toString();
      } else {
         return null;
      }
   }

   private String getIndexHintForClauseSQL(SelectQuery.Clause idxFor) {
      if (idxFor == null) {
         return null;
      } else if (idxFor.equals("join")) {
         return " FOR JOIN";
      } else if (idxFor.equals("orderby")) {
         return " FOR ORDER BY";
      } else {
         return idxFor.equals("groupby") ? " FOR GROUP BY" : null;
      }
   }

   private void appendIndexesNames(List<String> idxNames, StringBuilder sb) {
      sb.append(" ( ");

      for (int i = 0; i < idxNames.size(); i++) {
         if (i != 0) {
            sb.append(" , ");
         }

         sb.append("`" + idxNames.get(i) + "`");
      }

      sb.append(" ) ");
   }

   private String getIndexHint(IndexHintClause idxHint) {
      String cons = null;
      if (idxHint.getIndexHint().equals("use")) {
         cons = " USE";
      } else if (idxHint.getIndexHint().equals("force")) {
         cons = " FORCE";
      } else if (idxHint.getIndexHint().equals("ignore")) {
         cons = " IGNORE";
      }

      if (idxHint.isKey()) {
         cons = cons + " KEY";
      } else {
         cons = cons + " INDEX";
      }

      return cons;
   }

   private void constructSQLForIndexHint(IndexHintClause idxHint, StringBuilder sb) {
      String idxHintForSQL = null;
      new ArrayList();
      sb.append(this.getIndexHint(idxHint));
      idxHintForSQL = this.getIndexHintForClauseSQL(idxHint.getIndexHintFor());
      if (idxHintForSQL != null) {
         sb.append(idxHintForSQL);
      }

      List<String> indexNames = idxHint.getIndexes();
      this.appendIndexesNames(indexNames, sb);
   }

   @Override
   protected void getAliasedColumn(SelectQuery sq, Column column, StringBuilder buffer) throws QueryConstructionException {
      String columnAlias = column.getColumnAlias();
      if (columnAlias != null) {
         this.validateColumnAlias(columnAlias);
      }

      super.getAliasedColumn(sq, column, buffer);
   }

   private void validateColumnAlias(String columnAlias) throws QueryConstructionException {
      if (columnAlias.contains("\\")) {
         throw new QueryConstructionException("Column alias cannot have characters ::( \\ )");
      }
   }

   @Override
   protected String getFromClause(List tablesList, List joins, List<Table> derivedTableList, Map<Table, List<IndexHintClause>> indexHintMap, boolean lockStatus) throws QueryConstructionException {
      if (tablesList == null || tablesList.isEmpty()) {
         throw new QueryConstructionException("Tables from which the columns have to be selected is not given");
      } else if (joins != null && !joins.isEmpty()) {
         return this.formJoinString(joins, derivedTableList, indexHintMap);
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

         if (indexHintMap != null) {
            String indexHintSQL = this.formIndexHintSQL(mainTable, indexHintMap.get(mainTable));
            if (indexHintSQL != null) {
               fromBuffer.append(indexHintSQL);
            }
         }

         return fromBuffer.toString();
      }
   }

   @Override
   public String formJoinString(List joins, List<Table> derivedTableList, Map<Table, List<IndexHintClause>> indexHintMap) throws QueryConstructionException {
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
      }

      if (indexHintMap != null) {
         String indexHintSQL = this.formIndexHintSQL(t_base, indexHintMap.get(t_base));
         if (indexHintSQL != null) {
            fromBuffer.append(indexHintSQL);
         }
      }

      for (int i = 0; i < joins.size(); i++) {
         Join join = (Join)joins.get(i);
         fromBuffer.append(this.getJoinString(join));
         fromBuffer.append(this.getJoinReferencedTableString(join, indexHintMap));
         fromBuffer.append(" ON ");
         fromBuffer.append(this.getJoinCriteriaString(join, actualBaseTableName, derivedTableList));
      }

      return fromBuffer.toString();
   }

   @Override
   protected String getJoinReferencedTableString(Join join, Map<Table, List<IndexHintClause>> indexHintMap) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder(super.getJoinReferencedTableString(join, null));
      Table referencedTable = join.getReferencedTable();
      if (indexHintMap != null) {
         String indexHintSQL = this.formIndexHintSQL(referencedTable, indexHintMap.get(referencedTable));
         if (indexHintSQL != null) {
            buffer.append(indexHintSQL);
         }
      }

      return buffer.toString();
   }

   @Override
   protected String getSQLForSelectQuery(SelectQuery query) throws QueryConstructionException {
      String sql = super.getSQLForSelectQuery(query);
      if (query.getLockStatus()) {
         sql = sql.concat(this.getLockKeyword());
      }

      OUT.fine(sql);
      return sql;
   }

   @Override
   public String getSQLForCTE(List<CommonTableExpression> ctelist) throws QueryConstructionException {
      throw new QueryConstructionException("MySQL prior to version 8.0 doesnt support the WITH clause");
   }

   protected String getLockKeyword() {
      return " FOR UPDATE ";
   }
}
