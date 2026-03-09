package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.BulkInsertObject;
import com.adventnet.db.adapter.DCSQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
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
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CommonTableExpression;
import com.adventnet.ds.query.CreateTableLike;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.LocaleColumn;
import com.adventnet.ds.query.Operation;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.mickey.api.DataTypeUtil;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PostgresSQLGenerator extends Ansi92SQLGenerator {
   private static final Logger OUT = Logger.getLogger(PostgresSQLGenerator.class.getName());
   private String encryptionAlgo = null;
   private String encryptionS2kMode = null;
   private String extensionSchema = null;
   private float version = -1.0F;

   public PostgresSQLGenerator() {
      this.dbType = "postgres";
   }

   @Override
   protected String getCascadeString() {
      return "CASCADE";
   }

   protected void setVersion(Float shortVersion) {
      this.version = shortVersion;
   }

   @Override
   public String getSQLForOnDuplicateCondition(String tableName, String[] columnNames, InsertQueryImpl.Condition onDuplicateCondition) throws QueryConstructionException {
      String OnDuplicateSQL = null;
      if (onDuplicateCondition == InsertQueryImpl.Condition.ON_DUPLICATE_PK_UPDATE) {
         String updateSQL = " ON CONFLICT (";

         List<String> pkCols;
         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            pkCols = td.getPrimaryKey().getColumnList();

            for (int i = 0; i < pkCols.size(); i++) {
               updateSQL = updateSQL + this.getDBSpecificColumnName(pkCols.get(i));
               if (i != pkCols.size() - 1) {
                  updateSQL = updateSQL + ", ";
               }
            }
         } catch (MetaDataException var10) {
            throw new QueryConstructionException("Exception while fetching metadata info of table " + tableName, var10);
         }

         updateSQL = updateSQL + ") DO UPDATE SET ";

         for (int ix = 0; ix < columnNames.length; ix++) {
            String columnName = columnNames[ix];
            if (!pkCols.contains(columnName)) {
               columnName = this.getDBSpecificColumnName(columnName);
               updateSQL = updateSQL + columnName + " = EXCLUDED." + columnName;
               if (ix != columnNames.length - 1) {
                  updateSQL = updateSQL + ", ";
               }
            }
         }

         OnDuplicateSQL = updateSQL;
      } else if (onDuplicateCondition == InsertQueryImpl.Condition.ON_DUPLICATE_PK_IGNORE) {
         String updateSQL = " ON CONFLICT (";

         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            List<String> pkCols = td.getPrimaryKey().getColumnList();

            for (int ixx = 0; ixx < pkCols.size(); ixx++) {
               updateSQL = updateSQL + this.getDBSpecificColumnName(pkCols.get(ixx));
               if (ixx != pkCols.size() - 1) {
                  updateSQL = updateSQL + ", ";
               }
            }
         } catch (MetaDataException var9) {
            throw new QueryConstructionException("Exception while fetching metadata info of table " + tableName, var9);
         }

         updateSQL = updateSQL + ") DO NOTHING";
         OnDuplicateSQL = updateSQL;
      }

      return OnDuplicateSQL;
   }

   @Override
   public String getSQLForPreparedStmtSelect(Query query, Query originalQuery) throws QueryConstructionException {
      SelectQueryImpl sq = (SelectQueryImpl)originalQuery;
      String sql = sq.getPreparedStatementSQL().getPostgresSQL();
      if (sql == null) {
         sql = super.getSQLForSelect(query);
         sq.getPreparedStatementSQL().setPostgresSQL(sql);
         sq.makeImmutable();
      }

      return sql;
   }

   @Override
   public String getSQLForDelete(DeleteQuery query) throws QueryConstructionException {
      String tableName = query.getTableName();
      StringBuilder buff = new StringBuilder();

      try {
         int numOfRows = query.getLimit();
         Criteria criteria = query.getCriteria();
         List<Join> joins = query.getJoins();
         if (joins.isEmpty() && numOfRows <= 0) {
            return this.getSQLForDelete(tableName, criteria);
         } else {
            buff.append("DELETE FROM ");
            buff.append(this.getDBSpecificTableName(tableName));
            List sortcolumns = query.getSortColumns();
            StringBuilder pkBuffer = new StringBuilder(100);
            List pkcolList = MetaDataUtil.getTableDefinitionByName(tableName).getPrimaryKey().getColumnList();
            int colSize = pkcolList.size();
            SelectQuery sQuery = new SelectQueryImpl(Table.getTable(tableName));
            String columnName = null;

            for (int i = 0; i < colSize; i++) {
               if (i > 0) {
                  pkBuffer.append(", ");
               }

               columnName = (String)pkcolList.get(i);
               Column column = Column.getColumn(tableName, columnName);
               sQuery.addSelectColumn(column);
               String colName = this.getDBSpecificColumnName(columnName);
               pkBuffer.append(colName);
            }

            String pkcols = pkBuffer.toString();
            sQuery.setCriteria(criteria);
            if (!joins.isEmpty()) {
               if (numOfRows > 0) {
                  throw new QueryConstructionException("ORDER BY and LIMIT cannot be used with JOIN");
               }

               for (Join join : joins) {
                  sQuery.addJoin(join);
               }
            }

            if (numOfRows > 0) {
               sQuery.addSortColumns(sortcolumns);
               Range range = new Range(1, numOfRows);
               sQuery.setRange(range);
            }

            buff.append(" WHERE (" + pkcols + ") IN (");
            buff.append(this.getSQLForSelectQuery(sQuery));
            buff.append(")");
            List<CommonTableExpression> cteList = query.getCteList();
            if (!cteList.isEmpty()) {
               buff.insert(0, this.getSQLForCTE(cteList));
            }

            return buff.toString();
         }
      } catch (MetaDataException var16) {
         throw new QueryConstructionException("Exception occurred while fetching the MetaData Information for constructing delete sql :: " + var16);
      }
   }

   /** @deprecated */
   @Override
   public String getSQLForUpdate(List tableList, Map newValues, Criteria criteria, List joins) throws QueryConstructionException {
      Table targetTable = (Table)tableList.get(0);
      String targetTableName = targetTable.getTableName();
      return this.getSQLForUpdate(targetTableName, newValues, criteria, joins);
   }

   @Override
   public String getSQLforUpdate(UpdateQuery updateQuery) throws QueryConstructionException {
      return this.getSQLforUpdate(updateQuery, updateQuery.getUpdateColumns());
   }

   @Override
   public String getSQLforUpdate(UpdateQuery updateQuery, Map mapValues) throws QueryConstructionException {
      List<Table> tableList = updateQuery.getTableList();
      Table targetTable = tableList.get(0);
      String targetTableName = targetTable.getTableName();
      List<Join> joins = updateQuery.getJoins();
      Criteria criteria = updateQuery.getCriteria();
      if (targetTableName == null) {
         throw new QueryConstructionException("Table name can not be null");
      } else {
         String updateSQL;
         if (joins != null && !joins.isEmpty()) {
            StringBuilder updateBuffer = new StringBuilder(100);
            String setSQL = this.getUpdateColumnsSQL(targetTableName, mapValues);
            updateBuffer.append("UPDATE ");
            updateBuffer.append(this.getDBSpecificTableName(targetTableName));
            updateBuffer.append(" SET ");
            updateBuffer.append(setSQL);
            StringBuilder fromBuffer = new StringBuilder(300);
            StringBuilder whereBuffer = new StringBuilder(300);
            fromBuffer.append(" FROM ");

            for (int i = 0; i < joins.size(); i++) {
               Join join = joins.get(i);
               String baseTableName = join.getBaseTableName();
               String baseTableNameAlias = join.getBaseTableAlias();
               if (baseTableNameAlias != null && !baseTableName.equals(baseTableNameAlias)) {
                  baseTableName = baseTableNameAlias;
               }

               String joinCriteria = this.getJoinCriteriaString(join, null, tableList);
               if (baseTableName.equalsIgnoreCase(targetTableName)) {
                  if (i > 0) {
                     fromBuffer.append(" , ");
                     whereBuffer.append(" AND ");
                  }

                  fromBuffer.append(this.getJoinReferencedTableString(join));
                  whereBuffer.append(joinCriteria);
               } else {
                  fromBuffer.append(this.getJoinString(join));
                  fromBuffer.append(this.getJoinReferencedTableString(join));
                  fromBuffer.append(" ON ");
                  fromBuffer.append(joinCriteria);
               }
            }

            updateBuffer.append(fromBuffer.toString());
            String updateCriteria = this.formWhereClause(criteria, false, tableList);
            updateBuffer.append(" WHERE (");
            if (updateCriteria != null) {
               updateBuffer.append(whereBuffer.toString());
               updateBuffer.append(" AND ");
               updateBuffer.append(updateCriteria);
            } else {
               updateBuffer.append(whereBuffer.toString());
            }

            updateBuffer.append(")");
            String sql = updateBuffer.toString();
            updateSQL = sql;
         } else {
            updateSQL = this.getSQLForUpdate(targetTableName, mapValues, criteria);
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
      String targetTableName = tableName;
      if (tableName == null) {
         throw new QueryConstructionException("Table name can not be null");
      } else {
         StringBuilder updateBuffer = new StringBuilder(100);
         String setSQL = this.getUpdateColumnsSQL(tableName, newValues);
         updateBuffer.append("UPDATE ");
         updateBuffer.append(this.getDBSpecificTableName(tableName));
         updateBuffer.append(" SET ");
         updateBuffer.append(setSQL);
         if (joins != null && !joins.isEmpty()) {
            StringBuilder fromBuffer = new StringBuilder(300);
            StringBuilder whereBuffer = new StringBuilder(300);
            fromBuffer.append(" FROM ");

            for (int i = 0; i < joins.size(); i++) {
               Join join = (Join)joins.get(i);
               String baseTableName = join.getBaseTableName();
               String baseTableNameAlias = join.getBaseTableAlias();
               if (baseTableNameAlias != null && !baseTableName.equals(baseTableNameAlias)) {
                  baseTableName = baseTableNameAlias;
               }

               String joinCriteria = this.getJoinCriteriaString(join, null, null);
               if (baseTableName.equalsIgnoreCase(targetTableName)) {
                  if (i > 0) {
                     fromBuffer.append(" , ");
                     whereBuffer.append(" AND ");
                  }

                  fromBuffer.append(this.getJoinReferencedTableString(join));
                  whereBuffer.append(joinCriteria);
               } else {
                  fromBuffer.append(this.getJoinString(join));
                  fromBuffer.append(this.getJoinReferencedTableString(join));
                  fromBuffer.append(" ON ");
                  fromBuffer.append(joinCriteria);
               }
            }

            updateBuffer.append(fromBuffer.toString());
            String updateCriteria = this.formWhereClause(criteria, false, null);
            updateBuffer.append(" WHERE (");
            if (updateCriteria != null) {
               updateBuffer.append(whereBuffer.toString());
               updateBuffer.append(" AND ");
               updateBuffer.append(updateCriteria);
            } else {
               updateBuffer.append(whereBuffer.toString());
            }

            updateBuffer.append(")");
            return updateBuffer.toString();
         } else {
            return this.getSQLForUpdate(tableName, newValues, criteria);
         }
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

         lockSQL = lockSQL + " " + tableList.get(i) + " READ";
      }

      return lockSQL;
   }

   @Override
   public String getSQLForLock(String tableName) throws QueryConstructionException {
      return "LOCK TABLE " + tableName + " READ";
   }

   @Override
   protected String getDefaultValue(String dataType, Object defVal, ColumnDefinition colDef) throws QueryConstructionException {
      if (DataTypeUtil.isEDT(dataType)) {
         dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
      }

      if (defVal == null) {
         return null;
      } else {
         String defaultValue = String.valueOf(defVal);
         String retVal = "";
         return dataType.equals("BOOLEAN") ? Boolean.valueOf(defaultValue).toString() : super.getDefaultValue(dataType, defVal, colDef);
      }
   }

   @Override
   protected String processColumnDefn(ColumnDefinition colDefn) throws QueryConstructionException {
      String retString = super.processColumnDefn(colDefn);
      String dataType = colDefn.getDataType();
      if (DataTypeManager.getDataTypeDefinition(dataType) != null) {
         String baseType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
         if (baseType != null) {
            dataType = baseType;
         }
      }

      int maxLength = colDefn.getMaxLength();
      DataTypeDefinition dataDef = DataTypeManager.getDataTypeDefinition(dataType);
      if (("CHAR".equals(dataType) || "NCHAR".equals(dataType) || DataTypeUtil.isUDT(dataType) && dataDef.getMeta().processCheckConstraint())
         && maxLength != -1) {
         String tableName = colDefn.getTableName();
         String columnName = colDefn.getColumnName();
         if (maxLength == 0) {
            maxLength = 50;
         }

         retString = retString + this.getSQLForMaxSizeCheckConstraint(tableName, columnName, maxLength);
      }

      return retString;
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
      if (!dataType.equals("CHAR") && !dataType.equals("NCHAR")) {
         if (dataType.equals("SCHAR")) {
            dataTypeStr = "BYTEA";
         } else if (dataType.equals("INTEGER")) {
            if (maxLength == 0) {
               int var7 = 10;
            }

            dataTypeStr = "INT";
         } else if (dataType.equals("BIGINT")) {
            if (maxLength == 0) {
               int var8 = 19;
            }

            dataTypeStr = "BIGINT";
         } else if (dataType.equals("TINYINT")) {
            dataTypeStr = "SMALLINT";
         } else if (dataType.equals("BLOB") || dataType.equals("SBLOB")) {
            dataTypeStr = "BYTEA";
         } else if (dataType.equals("BOOLEAN")) {
            dataTypeStr = "BOOLEAN";
         } else if (dataType.equals("DOUBLE")) {
            dataTypeStr = "DOUBLE PRECISION";
         } else if (dataType.equals("FLOAT")) {
            dataTypeStr = "REAL";
         } else if (dataType.equals("DECIMAL")) {
            dataTypeStr = dataType + "(" + (maxLength == 0 ? 16 : maxLength) + ", " + (precision == 0 ? 4 : precision) + ")";
         } else if (dataType.equals("DATETIME")) {
            dataTypeStr = "TIMESTAMP";
         } else if (dataType.equals("DCJSON")) {
            dataTypeStr = "JSONB";
         } else if (DataTypeUtil.isUDT(dataType)) {
            if (DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()) != null) {
               dataTypeStr = DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()).getDBDataType(colDef);
            } else {
               dataTypeStr = super.getDBDataType(colDef);
            }
         } else {
            dataTypeStr = super.getDBDataType(colDef);
         }
      } else if (this.version >= 14.0F) {
         dataTypeStr = "\"" + this.extensionSchema + "\".CITEXT";
      } else {
         dataTypeStr = "CITEXT";
      }

      return dataTypeStr;
   }

   private static TableDefinition getTableDefinition(String tableName) throws QueryConstructionException {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var2) {
         throw new QueryConstructionException(var2.getMessage());
      }
   }

   @Override
   protected void appendStringForAlterOperation(TableDefinition td, AlterOperation ao, StringBuilder buffer) throws QueryConstructionException {
      int operation = ao.getOperationType();
      if (operation != 10 && operation != 11) {
         Object alterObject = ao.getAlterObject();
         switch (operation) {
            case 1:
               ColumnDefinition colDefx = (ColumnDefinition)alterObject;
               buffer.append(" ADD ");
               buffer.append(this.getDBSpecificColumnName(colDefx.getColumnName()));
               buffer.append(" ");
               this.appendColumnAttributes(operation, colDefx, buffer);
               String dataType = colDefx.getDataType();
               if (DataTypeUtil.isEDT(dataType)) {
                  dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
               }

               DataTypeDefinition dataDef = DataTypeManager.getDataTypeDefinition(dataType);
               if (("CHAR".equals(dataType) || "NCHAR".equals(dataType) || DataTypeUtil.isUDT(dataType) && dataDef.getMeta().processCheckConstraint())
                  && colDefx.getMaxLength() != -1) {
                  String tableName = ao.getTableName();
                  int maxLength = colDefx.getMaxLength();
                  if (maxLength == 0) {
                     maxLength = 50;
                  }

                  buffer.append(", ADD");
                  buffer.append(this.getSQLForMaxSizeCheckConstraint(tableName, colDefx.getColumnName(), maxLength));
               }
               break;
            case 2:
               ColumnDefinition colDef = (ColumnDefinition)alterObject;
               int startIndexOfAlter = buffer.length();
               buffer.append(" ALTER ");
               buffer.append(" ");
               buffer.append(this.getDBSpecificColumnName(colDef.getColumnName()));
               buffer.append(" TYPE ");
               buffer.append(this.getDBDataType(colDef));
               this.appendStringForDataTypeConvert(colDef, buffer);
               this.appendColumnAttributes(operation, colDef, buffer);
               if (DataTypeUtil.isUDT(colDef.getDataType())) {
                  ColumnDefinition oldCD = td.getColumnDefinitionByName(colDef.getColumnName());
                  int endIndexOfAlter = buffer.length();
                  String alterSQL = buffer.substring(startIndexOfAlter, endIndexOfAlter);
                  buffer.delete(startIndexOfAlter, endIndexOfAlter);
                  buffer.append(
                     DataTypeManager.getDataTypeDefinition(colDef.getDataType())
                        .getDTSQLGenerator(this.getDBType())
                        .getAlterSQLforModifyColumn(alterSQL, oldCD, colDef)
                  );
               }
               break;
            case 3:
               buffer.append(" DROP COLUMN ");
               buffer.append(this.getDBSpecificColumnName((String)alterObject));
               break;
            case 4:
            default:
               super.appendStringForAlterOperation(td, ao, buffer);
               break;
            case 5:
            case 7:
            case 8:
               String delConstraintName = (String)alterObject;
               buffer.append(" DROP CONSTRAINT ");
               if (operation == 5) {
                  buffer.append("IF EXISTS ");
               }

               buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? delConstraintName : ao.getActualConstraintName()));
               break;
            case 6:
               ForeignKeyDefinition fkDef = (ForeignKeyDefinition)alterObject;
               buffer.append(" ADD CONSTRAINT ");
               buffer.append(this.getConstraintName(fkDef.getName()));
               buffer.append(" FOREIGN KEY ");
               this.setColumnNamesFromList(fkDef.getFkColumns(), buffer, null);
               buffer.append(" REFERENCES ");
               buffer.append(this.getDBSpecificTableName(fkDef.getMasterTableName()));
               this.setColumnNamesFromList(fkDef.getFkRefColumns(), buffer, null);
               buffer.append(" ");
               buffer.append(this.getStringConstraint(fkDef.getConstraints()));
               break;
            case 9:
               PrimaryKeyDefinition pkDef = (PrimaryKeyDefinition)alterObject;
               buffer.append(" ADD CONSTRAINT ");
               buffer.append(this.getConstraintName(pkDef.getName()));
               buffer.append(" PRIMARY KEY ");
               this.setColumnNamesFromList(pkDef.getColumnList(), buffer, null);
            case 10:
            case 11:
               break;
            case 12:
               buffer.append(" RENAME COLUMN ");
               String renColName_Old = ((String[])alterObject)[0];
               String renColName_New = ((String[])alterObject)[1];
               buffer.append(this.getDBSpecificColumnName(renColName_Old));
               buffer.append(" TO ");
               buffer.append(this.getDBSpecificColumnName(renColName_New));
               break;
            case 13:
               String newTableName = (String)alterObject;
               buffer.append(" RENAME TO ");
               buffer.append(this.getDBSpecificTableName(newTableName));
               break;
            case 14:
               ForeignKeyDefinition fk = (ForeignKeyDefinition)alterObject;
               buffer.append(" DROP CONSTRAINT ");
               buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? fk.getName() : ao.getActualConstraintName()));
               buffer.append("; ");
               IndexDefinition indxDef = this.getIndexDefForFK(fk);
               ForeignKeyDefinition oldfkDef = td.getForeignKeyDefinitionByName(fk.getName());
               List<String> pkList = td.getPrimaryKey().getColumnList();
               List<String> oldfkList = oldfkDef.getFkColumns();
               List<String> fkList = fk.getFkColumns();
               if (!oldfkList.equals(fkList)) {
                  if (!oldfkList.equals(pkList)) {
                     buffer.append(this.getSQLForDropIndex(ao.getTableName(), indxDef.getName()));
                     buffer.append("; ");
                  }

                  if (!fkList.equals(pkList)) {
                     buffer.append(this.getSQLForIndex(ao.getTableName(), indxDef));
                     buffer.append(";");
                  }
               }

               buffer.append("ALTER TABLE ");
               buffer.append(this.getDBSpecificTableName(ao.getTableName()));
               buffer.append(" ADD CONSTRAINT ");
               buffer.append(this.getConstraintName(fk.getName()));
               buffer.append(" FOREIGN KEY ");
               this.setColumnNamesFromList(fk.getFkColumns(), buffer, null);
               buffer.append(" REFERENCES ");
               buffer.append(this.getDBSpecificTableName(fk.getMasterTableName()));
               this.setColumnNamesFromList(fk.getFkRefColumns(), buffer, null);
               buffer.append(" ");
               buffer.append(this.getStringConstraint(fk.getConstraints()));
               buffer.append(";");
               break;
            case 15:
               UniqueKeyDefinition uk = (UniqueKeyDefinition)alterObject;
               buffer.append(" DROP CONSTRAINT ");
               buffer.append("IF EXISTS ");
               buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? uk.getName() : ao.getActualConstraintName()));
               buffer.append(";ALTER TABLE ");
               buffer.append(this.getDBSpecificTableName(ao.getTableName()));
               buffer.append(super.getSQLForAddUniqueKey(uk));
               break;
            case 16:
               IndexDefinition idx = (IndexDefinition)alterObject;
               buffer.append(this.getSQLForDropIndex(ao.getTableName(), ao.getActualConstraintName() == null ? idx.getName() : ao.getActualConstraintName()));
               buffer.append(";");
               buffer.append(this.getSQLForIndex(ao.getTableName(), idx));
               buffer.append(";");
               break;
            case 17:
               String oldPKName = ((Object[])alterObject)[0].toString();
               PrimaryKeyDefinition pk = (PrimaryKeyDefinition)((Object[])alterObject)[1];
               buffer.append(" DROP CONSTRAINT ");
               buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? oldPKName : ao.getActualConstraintName()));
               buffer.append(";ALTER TABLE ");
               buffer.append(this.getDBSpecificTableName(ao.getTableName()));
               buffer.append(" ADD CONSTRAINT ");
               buffer.append(this.getConstraintName(pk.getName()));
               buffer.append(" PRIMARY KEY ");
               this.setColumnNamesFromList(pk.getColumnList(), buffer, null);
         }
      }
   }

   @Override
   protected void appendBooleanValue(StringBuilder sb, Object value) {
      sb.append((Boolean)value ? "true" : "false");
   }

   @Override
   public String getSQLForAlterTable(AlterTableQuery alterTableQuery) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder();
      TableDefinition td = alterTableQuery.getTableDefinition();
      List<AlterOperation> alterOperations = alterTableQuery.getAlterOperations();
      boolean isRevert = alterTableQuery.isRevert();

      for (AlterOperation ao : alterOperations) {
         if (ao.getOperationType() == 11 && !isRevert || ao.getOperationType() == 10 && isRevert) {
            String indexName = !isRevert ? (String)ao.getAlterObject() : (String)this.getAlterOperationForRevert(ao).getAlterObject();
            buffer.append(this.getSQLForDropIndex(ao.getTableName(), indexName));
            buffer.append("; ");
         } else if (ao.getOperationType() == 7) {
            String fkName = (String)ao.getAlterObject();
            ForeignKeyDefinition fkDef = td.getForeignKeyDefinitionByName(fkName);
            List<String> pkList = td.getPrimaryKey().getColumnList();
            List<String> fkList = fkDef.getFkColumns();
            if (!fkList.equals(pkList)) {
               IndexDefinition indxDef = this.getIndexDefForFK(fkDef);
               this.appendStringForFKIndex(buffer, ao.getTableName(), indxDef, ao.getOperationType(), alterTableQuery.isRevert());
               buffer.append("; ");
            }
         }
      }

      String returnedQuery = super.getSQLForAlterTable(alterTableQuery);
      buffer.append(returnedQuery);

      for (AlterOperation aox : alterOperations) {
         int operation = aox.getOperationType();
         String tableName = aox.getTableName();
         if (operation == 10 && !isRevert || operation == 11 && isRevert) {
            IndexDefinition indexDef = !isRevert
               ? (IndexDefinition)aox.getAlterObject()
               : (IndexDefinition)this.getAlterOperationForRevert(aox).getAlterObject();
            buffer.append("; ");
            buffer.append(this.getSQLForIndex(tableName, indexDef));
         } else if (operation == 6) {
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)aox.getAlterObject();
            List<String> pkList = td.getPrimaryKey().getColumnList();
            List<String> fkList = fkDef.getFkColumns();
            if (!fkList.equals(pkList)) {
               IndexDefinition indxDef = this.getIndexDefForFK(fkDef);
               buffer.append("; ");
               this.appendStringForFKIndex(buffer, alterTableQuery.getTableName(), indxDef, operation, alterTableQuery.isRevert());
            }
         } else if (operation == 1) {
            ColumnDefinition colDef = (ColumnDefinition)aox.getAlterObject();
            if (colDef.getUniqueValueGeneration() != null && aox.fillUVHValues()) {
               buffer.append("; ");
               buffer.append(this.getSQLForCreateSequence(tableName));
               buffer.append("; ALTER TABLE ");
               buffer.append(this.getDBSpecificTableName(tableName));
               buffer.append(" ADD ");
               buffer.append(this.getDBSpecificColumnName("_" + colDef.getColumnName() + "_"));
               buffer.append(" ");
               buffer.append(this.getDBDataType(colDef));
               buffer.append(" DEFAULT NEXTVAL('");
               buffer.append(tableName);
               buffer.append("_SEQ'); UPDATE ");
               buffer.append(this.getDBSpecificTableName(tableName));
               buffer.append(" SET ");
               buffer.append(this.getDBSpecificColumnName(colDef.getColumnName()));
               buffer.append("=");
               buffer.append(this.getDBSpecificColumnName("_" + colDef.getColumnName() + "_"));
               buffer.append("; ALTER TABLE ");
               buffer.append(this.getDBSpecificTableName(tableName));
               buffer.append(" DROP COLUMN ");
               buffer.append(this.getDBSpecificColumnName("_" + colDef.getColumnName() + "_"));
               buffer.append(";");
               buffer.append(this.getSQLForDropSequence(tableName));
            }
         } else if (aox.getOperationType() == 8) {
            PrimaryKeyDefinition pkDef = td.getPrimaryKey();
            List<String> pkColList = pkDef.getColumnList();
            List<String> pkList = new ArrayList<>();

            for (String colName : pkColList) {
               pkList.add(this.getDBSpecificColumnName(colName));
            }

            if (!td.getForeignKeyList().isEmpty()) {
               for (ForeignKeyDefinition fkDef : td.getForeignKeyList()) {
                  IndexDefinition indexDef = this.getIndexDefForFK(fkDef);
                  List<String> fkList = fkDef.getFkColumns();
                  if (pkList.equals(fkList)) {
                     StringBuilder subBuffer = new StringBuilder();
                     this.appendStringForFKIndex(subBuffer, aox.getTableName(), indexDef, aox.getOperationType(), alterTableQuery.isRevert());
                     if (!subBuffer.toString().isEmpty()) {
                        if (!buffer.toString().trim().endsWith(";")) {
                           buffer.append("; ");
                        }

                        buffer.append(subBuffer.toString());
                     }
                  }
               }
            }
         } else if (aox.getOperationType() == 9) {
            PrimaryKeyDefinition pkDef = (PrimaryKeyDefinition)aox.getAlterObject();
            List<String> pkColList = pkDef.getColumnList();
            List<String> pkList = new ArrayList<>();

            for (String colName : pkColList) {
               pkList.add(this.getDBSpecificColumnName(colName));
            }

            if (!td.getForeignKeyList().isEmpty()) {
               for (ForeignKeyDefinition fkDefx : td.getForeignKeyList()) {
                  IndexDefinition indexDef = this.getIndexDefForFK(fkDefx);
                  List<String> fkList = fkDefx.getFkColumns();
                  if (pkList.equals(fkList)) {
                     StringBuilder subBuffer = new StringBuilder();
                     this.appendStringForFKIndex(subBuffer, aox.getTableName(), indexDef, aox.getOperationType(), alterTableQuery.isRevert());
                     if (!subBuffer.toString().isEmpty()) {
                        if (!buffer.toString().trim().endsWith(";")) {
                           buffer.append("; ");
                        }

                        buffer.append(subBuffer.toString());
                     }
                  }
               }
            }
         } else if (aox.getOperationType() == 17) {
            if (buffer.length() > 0) {
               buffer.append("; ");
            }

            PrimaryKeyDefinition pk = (PrimaryKeyDefinition)((Object[])aox.getAlterObject())[1];
            List<String> oldpkColList = td.getPrimaryKey().getColumnList();
            List<String> oldpkList = new ArrayList<>();

            for (String colName : oldpkColList) {
               oldpkList.add(this.getDBSpecificColumnName(colName));
            }

            List<String> pkColList = pk.getColumnList();
            List<String> pkList = new ArrayList<>();

            for (String colName : pkColList) {
               pkList.add(this.getDBSpecificColumnName(colName));
            }

            if (!oldpkList.equals(pkList) && !td.getForeignKeyList().isEmpty()) {
               for (ForeignKeyDefinition fkDeftn : td.getForeignKeyList()) {
                  IndexDefinition indexDef = this.getIndexDefForFK(fkDeftn);
                  List<String> fkList = fkDeftn.getFkColumns();
                  if (oldpkList.equals(fkList)) {
                     StringBuilder subBuffer = new StringBuilder();
                     this.appendStringForFKIndex(subBuffer, aox.getTableName(), indexDef, 8, alterTableQuery.isRevert());
                     if (!subBuffer.toString().isEmpty()) {
                        if (!buffer.toString().trim().endsWith(";")) {
                           buffer.append("; ");
                        }

                        buffer.append(subBuffer.toString());
                     }
                  }

                  if (pkList.equals(fkList)) {
                     StringBuilder subBuffer = new StringBuilder();
                     this.appendStringForFKIndex(subBuffer, aox.getTableName(), indexDef, 9, alterTableQuery.isRevert());
                     if (!subBuffer.toString().isEmpty()) {
                        if (!buffer.toString().trim().endsWith(";")) {
                           buffer.append("; ");
                        }

                        buffer.append(subBuffer.toString());
                        if (!buffer.toString().trim().endsWith(";")) {
                           buffer.append("; ");
                        }
                     }
                  }
               }
            }
         }
      }

      return buffer.toString();
   }

   private String getSQLForCreateSequence(String tableName) {
      String sequenceName = tableName + "_SEQ";
      StringBuilder buffer = new StringBuilder();
      buffer.append("CREATE SEQUENCE ");
      buffer.append(sequenceName);
      return buffer.toString();
   }

   private String getSQLForDropSequence(String tableName) {
      String sequenceName = tableName + "_SEQ";
      StringBuilder buffer = new StringBuilder();
      buffer.append("DROP SEQUENCE ");
      buffer.append(sequenceName);
      return buffer.toString();
   }

   @Override
   public String getDBSpecificColumnName(String columnName) {
      if (columnName.equals("*")) {
         return columnName;
      } else {
         columnName = columnName.replaceAll("\"", "\"\"");
         return !isAutoQuoteEnabled && !columnName.contains("\"") && !columnName.contains("--") && !this.isKeyWord(columnName)
            ? columnName
            : "\"" + columnName + "\"";
      }
   }

   @Override
   public String getDBSpecificTableName(String tableName) {
      this.validateTableAlias(tableName);
      if (this.isKeyWord(tableName)) {
         if (PersistenceInitializer.isMDS()) {
            int index = tableName.indexOf("__");
            if (index > 0) {
               tableName = tableName.substring(index + 2);
            }
         }

         return "\"" + tableName + "\"";
      } else {
         return !isAutoQuoteEnabled && (isAutoQuoteEnabled || !this.isKeyWord(tableName)) ? tableName : "\"" + tableName + "\"";
      }
   }

   private void validateTableAlias(String tableAlias) {
      if (tableAlias.contains("--") || tableAlias.contains(";") || tableAlias.contains("\\")) {
         throw new IllegalArgumentException("Table alias cannot have characters ::( -- , ; , \\)");
      }
   }

   @Override
   public String getDBSpecificEncryptionString(Column column, String value) {
      if (column.isEncrypted()) {
         String dataType = column.getDefinition().getDataType();
         if (DataTypeUtil.isUDT(dataType)) {
            return DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()).getDTSpecificEncryptionString(column, value);
         } else {
            if (DataTypeUtil.isEDT(dataType)) {
               dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
            }

            String schema = this.version >= 14.0F ? "\"" + this.extensionSchema + "\"." : "";
            String encryptFunctionName = schema + (dataType.equals("SBLOB") ? "pgp_sym_encrypt_bytea" : "pgp_sym_encrypt");
            return encryptFunctionName
               + "("
               + value
               + ",'"
               + this.getKey()
               + "','s2k-mode="
               + this.getEncryptionS2kMode()
               + ", cipher-algo="
               + this.getEncryptionAlgorithm()
               + "')";
         }
      } else {
         return value;
      }
   }

   @Override
   public String getDBSpecificDecryptionString(Column column, String value) {
      if (column.isEncrypted()) {
         String dataType = column.getDefinition().getDataType();
         if (DataTypeUtil.isUDT(dataType)) {
            return DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()).getDTSpecificDecryptionString(column, value);
         } else {
            if (DataTypeUtil.isEDT(dataType)) {
               dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
            }

            return this.getDecryptSQL(value, dataType);
         }
      } else {
         return value;
      }
   }

   @Override
   public String getDecryptSQL(String value, String dataType) {
      if (DataTypeUtil.isUDT(dataType)) {
         return DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.dbType).getDTSpecificDecryptionString(null, value);
      } else {
         String schema = this.version >= 14.0F ? "\"" + this.extensionSchema + "\"." : "";
         String encryptFunctionName = dataType.equals("SBLOB") ? schema + "pgp_sym_decrypt_bytea" : schema + "pgp_sym_decrypt";
         return encryptFunctionName + "(" + value + ",'" + this.getKey() + "','cipher-algo=" + this.getEncryptionAlgorithm() + "')";
      }
   }

   private String convertToBinaryString(String decryptSQL) {
      if (decryptSQL.indexOf("pgp_sym_decrypt_bytea(") == -1) {
         StringBuilder decryptSQLBuilder = new StringBuilder();
         decryptSQLBuilder.append("convert_to(");
         decryptSQLBuilder.append(decryptSQL);
         decryptSQLBuilder.append(", 'UTF-8')");
         return decryptSQLBuilder.toString();
      } else {
         return decryptSQL;
      }
   }

   @Override
   public String getSQLForCreateArchiveTable(CreateTableLike cloneTdleDetails, String createTableOptions, boolean isPush) throws QueryConstructionException {
      TableDefinition tb = cloneTdleDetails.getTableDefinition();
      ArchiveTable tableToBeCloned = cloneTdleDetails.getArchiveTable();
      String tableNameToBeCreated = isPush ? tableToBeCloned.getArchiveTableName() : tableToBeCloned.getInvisibleTableName();
      StringBuilder buff = new StringBuilder();
      buff.append(super.getSQLForCreateArchiveTable(cloneTdleDetails, createTableOptions, isPush));
      List<ColumnDefinition> dyColDefs = new ArrayList<>();
      if (!isPush) {
         for (ColumnDefinition cd : tb.getColumnList()) {
            if ((cd.getDataType().equals("CHAR") || cd.getDataType().equals("NCHAR")) && cd.getMaxLength() != -1) {
               if (cd.isDynamic()) {
                  dyColDefs.add(cd);
               } else {
                  buff.append("; ALTER TABLE ");
                  buff.append(this.getDBSpecificTableName(tableNameToBeCreated));
                  buff.append(" ADD ");
                  buff.append(this.getSQLForMaxSizeCheckConstraint(tableToBeCloned.getTableName(), cd.getColumnName(), cd.getMaxLength()));
               }
            }
         }

         if (!dyColDefs.isEmpty()) {
            String dcSql = this.getDCSQLGenerator(tb.getDynamicColumnType()).getSQLForArchiveTableCheckConstraint(tableNameToBeCreated, dyColDefs);
            if (dcSql != null) {
               buff.append(dcSql);
            }
         }
      }

      return buff.toString();
   }

   protected String getSQLForAlterMaxSizeCheckConstraint(AlterTableQuery alterTableQuery, Map columnNameVsconstraintName) throws QueryConstructionException {
      String tableName = alterTableQuery.getTableName();
      TableDefinition td = getTableDefinition(tableName);
      StringBuilder buffer = new StringBuilder();
      if (td != null) {
         for (AlterOperation ao : alterTableQuery.getAlterOperations()) {
            int operation = ao.getOperationType();
            Object alterObject = ao.getAlterObject();
            if (operation == 13) {
               String newTableName = (String)alterObject;

               for (ColumnDefinition cd : td.getColumnList()) {
                  if ((
                        cd.getDataType().equals("CHAR")
                           || cd.getDataType().equals("NCHAR")
                           || DataTypeUtil.isUDT(cd.getDataType())
                              && DataTypeManager.getDataTypeDefinition(cd.getDataType()).getMeta().processCheckConstraint()
                     )
                     && cd.getMaxLength() != -1) {
                     String dbConstraintName = null;
                     if (columnNameVsconstraintName.containsKey(cd.getColumnName().toLowerCase())) {
                        dbConstraintName = columnNameVsconstraintName.get(cd.getColumnName().toLowerCase()).toString();
                     }

                     String newCheckConstraintName = this.getMaxSizeCheckConstraintName(newTableName, cd.getColumnName());
                     if (dbConstraintName != null && !dbConstraintName.equalsIgnoreCase(newCheckConstraintName)) {
                        this.appendStringForRenameCheckConstraint(buffer, newTableName, dbConstraintName, newCheckConstraintName);
                     }
                  }
               }
            }

            if (operation == 12) {
               String renColName_Old = ((String[])alterObject)[0];
               String renColName_New = ((String[])alterObject)[1];
               ColumnDefinition colDef = td.getColumnDefinitionByName(renColName_Old);
               if (colDef != null
                  && (
                     colDef.getDataType().equals("CHAR")
                        || colDef.getDataType().equals("NCHAR")
                        || DataTypeUtil.isUDT(colDef.getDataType())
                           && DataTypeManager.getDataTypeDefinition(colDef.getDataType()).getMeta().processCheckConstraint()
                  )
                  && colDef != null
                  && colDef.getMaxLength() != -1) {
                  String dbConstraintNamex = null;
                  if (columnNameVsconstraintName.containsKey(renColName_Old.toLowerCase())) {
                     dbConstraintNamex = columnNameVsconstraintName.get(renColName_Old.toLowerCase()).toString();
                  }

                  String newCheckConstraintName = this.getMaxSizeCheckConstraintName(tableName, renColName_New);
                  if (dbConstraintNamex != null && !dbConstraintNamex.equalsIgnoreCase(newCheckConstraintName)) {
                     this.appendStringForRenameCheckConstraint(buffer, tableName, dbConstraintNamex, newCheckConstraintName);
                  }
               }
            }

            if (operation == 2) {
               ColumnDefinition colDef = (ColumnDefinition)alterObject;
               ColumnDefinition oldCD = td.getColumnDefinitionByName(colDef.getColumnName());
               String newDataType = colDef.getDataType();
               DataTypeDefinition newTypeDef = null;
               if (DataTypeUtil.isUDT(newDataType)) {
                  newTypeDef = DataTypeManager.getDataTypeDefinition(newDataType);
               }

               if (DataTypeUtil.isEDT(newDataType)) {
                  newDataType = DataTypeManager.getDataTypeDefinition(newDataType).getBaseType();
               }

               String oldDataType = oldCD.getDataType();
               DataTypeDefinition oldTypeDef = null;
               if (DataTypeUtil.isUDT(oldDataType)) {
                  oldTypeDef = DataTypeManager.getDataTypeDefinition(oldDataType);
               }

               if (DataTypeUtil.isEDT(oldDataType)) {
                  oldDataType = DataTypeManager.getDataTypeDefinition(oldDataType).getBaseType();
               }

               if ("CHAR".equals(oldDataType) || "NCHAR".equals(oldDataType) || oldTypeDef != null && oldTypeDef.getMeta().processCheckConstraint()) {
                  boolean isNewTypeCHAR = "CHAR".equals(newDataType) || "NCHAR".equals(newDataType);
                  boolean isNewTypeCHAR_with_maxlen_changed = isNewTypeCHAR && colDef.getMaxLength() != oldCD.getMaxLength();
                  if ((!isNewTypeCHAR || isNewTypeCHAR_with_maxlen_changed) && oldCD.getMaxLength() != -1) {
                     String dbConstraintNamexx = null;
                     if (columnNameVsconstraintName.containsKey(colDef.getColumnName().toLowerCase())) {
                        dbConstraintNamexx = columnNameVsconstraintName.get(colDef.getColumnName().toLowerCase()).toString();
                     }

                     if (dbConstraintNamexx != null) {
                        buffer.append(" , DROP CONSTRAINT IF EXISTS ");
                        buffer.append(dbConstraintNamexx);
                     }
                  }

                  if (isNewTypeCHAR_with_maxlen_changed && colDef.getMaxLength() != -1) {
                     buffer.append(" , ADD");
                     buffer.append(this.getSQLForMaxSizeCheckConstraint(td.getTableName(), colDef.getColumnName(), colDef.getMaxLength()));
                  }
               } else if (("CHAR".equals(newDataType) || "NCHAR".equals(newDataType) || newTypeDef != null && newTypeDef.getMeta().processCheckConstraint())
                  && colDef.getMaxLength() != -1) {
                  int maxLength = colDef.getMaxLength();
                  if (("CHAR".equals(newDataType) || "NCHAR".equals(newDataType)) && maxLength == 0) {
                     maxLength = 50;
                  }

                  buffer.append(" , ADD");
                  buffer.append(this.getSQLForMaxSizeCheckConstraint(td.getTableName(), colDef.getColumnName(), maxLength));
               }
            }
         }
      }

      return buffer.toString();
   }

   private void appendStringForRenameCheckConstraint(StringBuilder buffer, String tableName, String oldConstraintName, String newConstraintName) {
      buffer.append(" ; ALTER TABLE ");
      buffer.append(this.getDBSpecificTableName(tableName));
      buffer.append(" RENAME CONSTRAINT ");
      buffer.append(oldConstraintName);
      buffer.append(" TO ");
      buffer.append(newConstraintName);
   }

   @Override
   protected String getConstraintName(String constraintName) {
      return !isAutoQuoteEnabled && (isAutoQuoteEnabled || !this.isKeyWord(constraintName)) ? constraintName : "\"" + constraintName + "\"";
   }

   protected String getMaxSizeCheckConstraintName(String tableName, String columnName) {
      String columnHashcode = String.valueOf(columnName.hashCode()).replace("-", "");
      String checkConstraintName = tableName + "_" + columnHashcode + "_C";
      return !checkConstraintName.trim().contains(" ") || !isAutoQuoteEnabled && !this.isKeyWord(tableName) && !this.isKeyWord(columnName)
         ? checkConstraintName
         : "\"" + checkConstraintName + "\"";
   }

   protected String getSQLForMaxSizeCheckConstraint(String tableName, String columnName, int maxSize) {
      StringBuilder sb = new StringBuilder();
      sb.append(" CONSTRAINT ");
      sb.append(this.getMaxSizeCheckConstraintName(tableName, columnName));
      sb.append(" CHECK (LENGTH(");
      sb.append(this.getDBSpecificColumnName(columnName));
      sb.append(") <= ");
      sb.append(maxSize);
      sb.append(")");
      return sb.toString();
   }

   @Override
   protected String getSimpleDateFormatStringFor(int type) throws QueryConstructionException {
      switch (type) {
         case 91:
            return "yyyy-MM-dd";
         case 92:
            return "HH:mm:ss.SSS";
         case 93:
            return "yyyy-MM-dd HH:mm:ss.SSS";
         default:
            throw new QueryConstructionException("Unknow type [" + type + "] received here");
      }
   }

   @Override
   protected void handleCaseSensitive(Function function, StringBuilder colBuffer, boolean caseSensitive) {
      if ((function.getType() == 12 || function.getType() == 1) && caseSensitive) {
         colBuffer.append(" ::TEXT");
      }
   }

   @Override
   protected String getDBSpecificValueString(String valueStr, Column column, int type, int comparator, boolean isCaseSensitive, String characterset) {
      if (DataTypeUtil.isUDT(type)) {
         return DataTypeManager.getDataTypeDefinition(type)
            .getDTSQLGenerator(this.getDBType())
            .handleCaseSensitive(valueStr, isCaseSensitive, column.isEncrypted(), Ansi92SQLGenerator.Clause.WHERE);
      } else if (!this.isNumeric(type) || comparator != 2 && comparator != 3) {
         if ((type == 1 || type == 12 || type == 2004 || comparator == 2 || comparator == 3)
            && (
               comparator == 0
                  || comparator == 1
                  || comparator == 14
                  || comparator == 15
                  || comparator == 8
                  || comparator == 9
                  || comparator == 4
                  || comparator == 5
                  || comparator == 6
                  || comparator == 7
            )) {
            if (isCaseSensitive && !column.isEncrypted()) {
               return valueStr + "::TEXT";
            } else {
               return (column.isEncrypted() || !column.isEncrypted() && type == 2004) && !isCaseSensitive ? "UPPER(" + valueStr + ")" : valueStr;
            }
         } else if (comparator != 2 && comparator != 3) {
            return isCaseSensitive || !this.isCharType(type) || comparator != 22 && comparator != 23 ? valueStr : "UPPER(" + valueStr + ")";
         } else {
            if (!isCaseSensitive
               && type != 2004
               && (column.getDataType() == null || !column.getDataType().equals("CHAR") && !column.getDataType().equals("NCHAR"))) {
               valueStr = "UPPER(" + valueStr + ")";
            }

            return valueStr;
         }
      } else {
         if (type == 3 || type == 6 || type == 8) {
            char decimalPt = this.getDecimalSeparator();
            valueStr = valueStr.replace(decimalPt, '.');
         }

         return valueStr;
      }
   }

   @Override
   protected String getValue(Object value, boolean isCaseSensitive) {
      return value.toString();
   }

   @Override
   protected String getValueStringForBoolean(String valueStr) throws QueryConstructionException {
      String vStr = valueStr.trim();
      if ("true".equalsIgnoreCase(vStr) || "1".equals(vStr) || "t".equalsIgnoreCase(vStr)) {
         return "true";
      } else if (!"false".equalsIgnoreCase(vStr) && !"0".equals(vStr) && !"f".equalsIgnoreCase(vStr)) {
         throw new QueryConstructionException("Improper value [" + valueStr + "] set for BOOLEAN column", 1);
      } else {
         return "false";
      }
   }

   @Override
   protected String lhsOfCriterion(Column column, boolean caseSensitive, int comparator, List<Table> derivedTableList) throws QueryConstructionException {
      String retVal = super.lhsOfCriterion(column, caseSensitive, comparator, derivedTableList);
      int type = column.getType();
      if ((!this.isDate(type) && !this.isNumeric(type) || !this.isWildCardSupportedComparator(comparator)) && (type != 6 || comparator != 0 && comparator != 1)
         )
       {
         if (column.getType() == 2004 && !this.isWildCardSupportedComparator(comparator)) {
            retVal = "convert_from(" + retVal + ", pg_client_encoding())";
         }

         return retVal;
      } else {
         return this.stringFunction(column, null, caseSensitive);
      }
   }

   @Override
   protected void modifyAndFormCriteria(
      Column column, StringBuilder whereBuffer, String lhString, String rhString, Object value, boolean isCaseSensitive, int comparator
   ) throws QueryConstructionException {
      int type = column.getType();
      if (type != 16 && !rhString.trim().equals("IS NULL") && !rhString.trim().equals("IS NOT NULL")) {
         if (this.isNumeric(column.getType()) && (comparator == 20 || comparator == 21 || comparator == 22 || comparator == 23)) {
            rhString = value instanceof Column ? this.stringFunction(column, rhString, false) : "'" + rhString + "'";
         }

         if ((comparator == 20 || comparator == 21 || comparator == 22 || comparator == 23) && this.isNumeric(type)) {
            lhString = this.stringFunction(column, null, false);
         }

         if (comparator == 20 || comparator == 21) {
            lhString = (comparator == 20 ? "LEFT( " : "RIGHT( ") + lhString + " , LENGTH( " + rhString + " ))" + (!isCaseSensitive ? "::citext" : "");
         }

         if (comparator == 22 || comparator == 23) {
            if (value.toString().equals(rhString)) {
               rhString = (!isCaseSensitive ? "UPPER(" : "") + rhString + ")";
            }

            lhString = "POSITION( " + rhString + " in " + (!isCaseSensitive ? "UPPER(" : "") + lhString + (!isCaseSensitive ? "))" : ")");
         }
      }

      super.modifyAndFormCriteria(column, whereBuffer, lhString, rhString, value, isCaseSensitive, comparator);
   }

   @Override
   protected String rhsOfCriterion(Column column, int comparator, Object value, boolean isCaseSensitive, String lhString, List<Table> derivedTableList) throws QueryConstructionException {
      if (comparator != 24 && comparator != 25) {
         StringBuilder rhsBuffer = new StringBuilder();
         boolean convertToString = false;
         if (column.getType() == 6 && (comparator == 0 || comparator == 1)) {
            comparator = comparator == 0 ? 2 : 3;
            convertToString = true;
         }

         boolean isExpression = column instanceof Function || column instanceof Operation;
         String valueStr = this.getValue(
            value, column, comparator, isCaseSensitive && !isExpression, lhString, derivedTableList, Ansi92SQLGenerator.Clause.WHERE
         );
         if (convertToString && value instanceof Column) {
            rhsBuffer.append(this.stringFunction(column, valueStr, isCaseSensitive));
         } else {
            rhsBuffer.append(valueStr);
         }

         return rhsBuffer.toString();
      } else {
         return "";
      }
   }

   @Override
   protected String appendEscapeString(String valueStr, Column column, int comparator) {
      if (valueStr.indexOf(this.getEscapeStr()) != -1 && column.getType() != 2004 && comparator != 2 && comparator != 3) {
         String escapeStr = this.getEscapeStringForSlash();
         if (escapeStr != null) {
            return valueStr + escapeStr;
         }
      }

      return valueStr;
   }

   @Override
   protected String escapeDBWildCard(String valueStr, int type, int comparator) throws QueryConstructionException {
      if (!this.isWildCardSupportedForNumbers() && this.isNumeric(type)) {
         throw new QueryConstructionException("Wild card characters are not  allowed in numeric fields:" + valueStr);
      } else {
         if (type != 2004 || comparator != 2 && comparator != 3) {
            valueStr = valueStr.replace(String.valueOf(this.getWildCardForChar()), String.valueOf(this.getEscapeCharacter()) + this.getWildCardForChar());
         } else {
            valueStr = valueStr.replace(
               String.valueOf(this.getWildCardForChar()), this.getEscapeCharacter() + String.valueOf(this.getEscapeCharacter()) + this.getWildCardForChar()
            );
         }

         return valueStr.replace(String.valueOf(this.getWildCardForString()), String.valueOf(this.getEscapeCharacter()) + this.getWildCardForString());
      }
   }

   private String stringFunction(Column column, String sqlString, boolean caseSensitive) throws QueryConstructionException {
      int type = column.getType();
      if (!this.isDate(type) && !this.isNumeric(type)) {
         throw new QueryConstructionException("String function not supported for other than Numeric/Date");
      } else {
         ColumnDefinition colDef = column.getDefinition();
         StringBuilder strBuff = new StringBuilder();
         int maxLength = 0;
         int precision = 0;
         strBuff.append("TO_CHAR(");
         if (sqlString == null) {
            strBuff.append(this.processSimpleColumn(column, caseSensitive, null, Ansi92SQLGenerator.Clause.WHERE));
         } else {
            strBuff.append(sqlString);
         }

         strBuff.append(",'");
         if (this.isNumeric(type) && colDef != null) {
            strBuff.append("FM");
            maxLength = colDef.getMaxLength();
            precision = colDef.getPrecision();
         }

         if (maxLength == 0) {
            strBuff.append(this.getGeneratedPattern(type));
         } else {
            strBuff.append(this.generatePattern(maxLength, precision));
         }

         strBuff.append("')");
         return strBuff.toString();
      }
   }

   private String generatePattern(int max, int precision) {
      StringBuilder strBuff = new StringBuilder();

      for (int i = 0; i < max; i++) {
         strBuff.append("9");
      }

      if (precision == 0) {
         return strBuff.toString();
      } else {
         strBuff.append(".");

         for (int i = 0; i < precision; i++) {
            strBuff.append("9");
         }

         return strBuff.toString();
      }
   }

   private String getGeneratedPattern(int type) throws QueryConstructionException {
      switch (type) {
         case -6:
            return "99999";
         case -5:
            return "9999999999999999999";
         case 3:
         case 6:
         case 8:
            return "999999999999999.9999";
         case 4:
            return "9999999999";
         case 91:
            return "YYYY-MM-DD";
         case 92:
            return "HH24:MI:SS.MS";
         case 93:
            return "YYYY-MM-DD HH24:MI:SS.MS";
         default:
            OUT.log(Level.WARNING, "No pattern available for given datatype");
            throw new QueryConstructionException("Template pattern not available for given DataType");
      }
   }

   private char getDecimalSeparator() {
      NumberFormat format = NumberFormat.getInstance();
      return ((DecimalFormat)format).getDecimalFormatSymbols().getDecimalSeparator();
   }

   private boolean isDate(int type) {
      return type == 91 || type == 92 || type == 93;
   }

   @Override
   protected void appendColumnAttributes(int operation, ColumnDefinition colDef, StringBuilder buffer) throws QueryConstructionException {
      if (operation == 1) {
         super.appendColumnAttributes(operation, colDef, buffer);
      } else if (operation == 2 || operation == 21) {
         buffer.append(", ALTER ");
         if (colDef.getDefaultValue() != null) {
            buffer.append(this.getDBSpecificColumnName(colDef.getColumnName()));
            buffer.append(" SET DEFAULT ");
            buffer.append(this.getDefaultValue(colDef.getDataType(), colDef.getDefaultValue(), colDef));
         } else {
            buffer.append(this.getDBSpecificColumnName(colDef.getColumnName()));
            buffer.append(" DROP DEFAULT ");
         }

         buffer.append(", ALTER ");
         if (colDef.isNullable() && !colDef.isKey()) {
            buffer.append(this.getDBSpecificColumnName(colDef.getColumnName()));
            buffer.append(" DROP NOT NULL ");
         } else {
            buffer.append(this.getDBSpecificColumnName(colDef.getColumnName()));
            buffer.append(" SET NOT NULL ");
         }
      }
   }

   private void appendStringForFKIndex(StringBuilder buffer, String tableName, IndexDefinition indexDef, int operation, boolean isRevert) throws QueryConstructionException {
      if ((operation != 6 || isRevert) && (operation != 7 || !isRevert)) {
         if (operation == 7 && !isRevert || operation == 6 && isRevert) {
            buffer.append(this.getSQLForDropIndex(tableName, indexDef.getName()));
         }
      } else {
         buffer.append(this.getSQLForIndex(tableName, indexDef));
      }

      if ((operation != 9 || !isRevert) && (operation != 8 || isRevert)) {
         if (operation == 8 && isRevert || operation == 9 && !isRevert) {
            buffer.append(this.getSQLForDropIndex(tableName, indexDef.getName()));
         }
      } else {
         buffer.append(this.getSQLForIndex(tableName, indexDef));
      }
   }

   void setEncryptionAlgorithm(String algoName) {
      OUT.log(Level.FINE, "Encryption algorithm used :: [{0}]", algoName);
      this.encryptionAlgo = algoName;
   }

   String getEncryptionAlgorithm() {
      return this.encryptionAlgo;
   }

   void setEncryptionS2kMode(String mode) {
      OUT.log(Level.FINE, "Encryption s2k-mode used :: [{0}]", mode);
      this.encryptionS2kMode = mode;
   }

   void setExtensionSchema(String schema) {
      OUT.log(Level.FINE, "Extension schema used :: [{0}]", schema);
      this.extensionSchema = schema;
   }

   String getEncryptionS2kMode() {
      return this.encryptionS2kMode;
   }

   @Override
   public String getSQLForDropIndex(String tableName, String indexName) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder();
      buffer.append("DROP INDEX ");
      buffer.append(this.getConstraintName(indexName));
      return buffer.toString();
   }

   @Override
   protected void appendSeperatorForAlterOperation(StringBuilder buffer, AlterOperation prevOperation, AlterOperation ao) throws QueryConstructionException {
      int operation = ao.getOperationType();
      if (buffer.length() == 0 && operation != 10 && operation != 11 && operation != 16) {
         String tableName = ao.getTableName();
         buffer.append("ALTER TABLE ");
         buffer.append(this.getDBSpecificTableName(tableName));
         buffer.append(" ");
      } else if (operation != 10 && operation != 11 && operation != 16) {
         buffer.append(", ");
      } else if (buffer.length() != 0) {
         return;
      }
   }

   protected void appendStringForAlterColumnDataEncryption(ColumnDefinition newColDef, StringBuilder strBuff) throws QueryConstructionException {
      try {
         String tableName = newColDef.getTableName();
         String columnName = newColDef.getColumnName();
         boolean isAlreadyEncryptedCol = this.isCurrentlyEncrypted(tableName, columnName);
         if (newColDef.isEncryptedColumn() && !isAlreadyEncryptedCol) {
            Column column = new Column(tableName, columnName);
            column.setDefinition(newColDef);
            strBuff.append(" USING ");
            strBuff.append(this.getDBSpecificEncryptionString(column, this.getDBSpecificColumnName(newColDef.getColumnName())));
         } else if (!newColDef.isEncryptedColumn() && isAlreadyEncryptedCol) {
            Column column = Column.getColumn(newColDef.getTableName(), newColDef.getColumnName());
            strBuff.append(" USING ");
            strBuff.append(this.getDBSpecificDecryptionString(column, this.getDBSpecificColumnName(newColDef.getColumnName())));
         }
      } catch (MetaDataException var7) {
         throw new QueryConstructionException("Exception occured during appendStringForDataEncryption", var7);
      }
   }

   protected void appendStringForDataTypeConvert(ColumnDefinition newColDef, StringBuilder sb) throws QueryConstructionException {
      try {
         String tableName = newColDef.getTableName();
         String columnName = newColDef.getColumnName();
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td != null && td.getColumnDefinitionByName(columnName) != null) {
            ColumnDefinition oldColDef = td.getColumnDefinitionByName(columnName);
            String newDataType = newColDef.getDataType();
            String oldDataType = oldColDef.getDataType();
            DataTypeDefinition dataTypeDef = DataTypeManager.getDataTypeDefinition(newDataType);
            boolean isNewTypeUDT = false;
            if (DataTypeUtil.isUDT(newDataType)) {
               String usingSQL = dataTypeDef.getDTSQLGenerator(this.getDBType()).getUsingSQLforModifyColumn(oldColDef, newColDef);
               if (usingSQL != null) {
                  sb.append(" USING " + usingSQL);
               }

               isNewTypeUDT = true;
            }

            DataTypeDefinition oldDataTypeDef = DataTypeManager.getDataTypeDefinition(oldDataType);
            if (DataTypeUtil.isUDT(oldDataType)) {
               String usingSQL = oldDataTypeDef.getDTSQLGenerator(this.getDBType()).getUsingSQLforModifyColumn(oldColDef, newColDef);
               if (usingSQL != null) {
                  sb.append(" USING " + usingSQL);
               }
            }

            boolean isAlreadyEncryptedCol = this.isCurrentlyEncrypted(tableName, columnName);
            Column column = new Column(tableName, columnName);
            if (newColDef.isEncryptedColumn() && !isAlreadyEncryptedCol) {
               column.setDefinition(newColDef);
               sb.append(" USING ");
               String dbSpecificColumnName = this.getDBSpecificColumnName(newColDef.getColumnName());
               if (newColDef.getDataType().equals("SBLOB")) {
                  if (oldDataType.equals("CHAR") || oldDataType.equals("NCHAR")) {
                     dbSpecificColumnName = this.convertToBinaryString(dbSpecificColumnName);
                  }

                  dbSpecificColumnName = dbSpecificColumnName + "::BYTEA";
               }

               sb.append(this.getDBSpecificEncryptionString(column, dbSpecificColumnName));
            } else if (!newColDef.isEncryptedColumn() && isAlreadyEncryptedCol) {
               column.setDefinition(oldColDef);
               sb.append(" USING ");
               String decryptString = this.getDBSpecificDecryptionString(column, this.getDBSpecificColumnName(newColDef.getColumnName()));
               sb.append(newColDef.getDataType().equals("BLOB") ? this.convertToBinaryString(decryptString) : decryptString);
               if (newColDef.getDataType().equals("BLOB")) {
                  sb.append(":: BYTEA");
               }
            } else {
               if (!oldDataType.equals(newDataType) && !oldDataType.equals("SCHAR") && !oldDataType.equals("SBLOB") && newDataType.equals("BLOB")) {
                  sb.append(" USING ");
                  String dbSpecificColumnName = this.getDBSpecificColumnName(columnName);
                  if (oldDataType.equals("CHAR") || oldDataType.equals("NCHAR")) {
                     dbSpecificColumnName = this.convertToBinaryString(dbSpecificColumnName);
                  }

                  sb.append(dbSpecificColumnName);
                  sb.append("::BYTEA");
               }
            }
         }
      } catch (MetaDataException var15) {
         throw new QueryConstructionException("Exception occured during appendStringForDataEncryption", var15);
      }
   }

   @Override
   protected void appendSelectQuery(StringBuilder buff, ArchiveTable arcTable, SelectQuery query, boolean isPush) throws QueryConstructionException {
      if (query == null) {
         buff.append(" ( ");
         buff.append("TABLE ");
         buff.append(this.getDBSpecificTableName(isPush ? arcTable.getTableName() : arcTable.getArchiveTableName()));
         buff.append(" )");
         buff.append(" WITH NO DATA ");
      } else {
         super.appendSelectQuery(buff, arcTable, query, isPush);
      }
   }

   @Override
   protected void processColumn(
      Column column, StringBuilder columnBuffer, boolean caseSensitive, List<Table> derivedTableList, Ansi92SQLGenerator.Clause columnBelongsToClause
   ) throws QueryConstructionException {
      if (!isAutoQuoteEnabled) {
         String processColString = this.getDBSpecificColumnString(derivedTableList, column);
         if (processColString != null) {
            if (column.getDataType() != null) {
               columnBuffer.append(
                  this.handleCaseSensitive(
                     this.getDBSpecificDecryptionString(column, processColString),
                     caseSensitive,
                     column.getDataType(),
                     column.isEncrypted(),
                     columnBelongsToClause
                  )
               );
            } else {
               columnBuffer.append(
                  this.handleCaseSensitive(
                     this.getDBSpecificDecryptionString(column, processColString), caseSensitive, column.getType(), column.isEncrypted(), columnBelongsToClause
                  )
               );
            }

            return;
         }
      }

      super.processColumn(column, columnBuffer, caseSensitive, derivedTableList, columnBelongsToClause);
   }

   @Override
   protected String processSimpleColumn(Column column, boolean caseSensitive, List<Table> derivedTableList, Ansi92SQLGenerator.Clause columnBelongsToClause) {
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
      if (tableName != null) {
         String retVal = this.getDBSpecificColumnString(derivedTableList, column);
         if (retVal != null) {
            retVal = this.getDBSpecificDecryptionString(column, retVal);
            if (column.getDataType() != null) {
               return this.handleCaseSensitive(retVal, caseSensitive, column.getDataType(), column.isEncrypted(), columnBelongsToClause);
            }

            return this.handleCaseSensitive(retVal, caseSensitive, column.getType(), column.isEncrypted(), columnBelongsToClause);
         }
      }

      return super.processSimpleColumn(column, caseSensitive, derivedTableList, columnBelongsToClause);
   }

   @Override
   protected String handleCaseSensitive(String retVal, boolean isCaseSensitive, int type, boolean isEncrypted, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      if (DataTypeUtil.isUDT(type)) {
         return DataTypeManager.getDataTypeDefinition(type)
            .getDTSQLGenerator(this.getDBType())
            .handleCaseSensitive(retVal, isCaseSensitive, isEncrypted, columnBelongsToClause);
      } else if ((columnBelongsToClause == Ansi92SQLGenerator.Clause.WHERE || columnBelongsToClause == Ansi92SQLGenerator.Clause.SELECT)
         && isCaseSensitive
         && (type == 12 || type == 1)
         && !isEncrypted) {
         return retVal + "::TEXT";
      } else {
         return columnBelongsToClause == Ansi92SQLGenerator.Clause.WHERE && !isCaseSensitive && isEncrypted && type != 2004 ? "UPPER(" + retVal + ")" : retVal;
      }
   }

   private String getDBSpecificColumnString(List<Table> derivedTableList, Column column) {
      if (!isAutoQuoteEnabled && this.isAliasedColumnOfDerivedTable(derivedTableList, column.getTableAlias(), column.getColumnName())) {
         String columnName = column.getColumnName();
         return this.getDBSpecificTableName(column.getTableAlias()) + "." + this.getDBSpecificColumnAlias(columnName);
      } else {
         return null;
      }
   }

   private Table getDerivedTable(List<Table> derivedTableList, String tableAlias) {
      if (derivedTableList != null && !derivedTableList.isEmpty()) {
         for (Table table : derivedTableList) {
            if (table.getTableAlias() != null && table.getTableAlias().equals(tableAlias)) {
               return table;
            }
         }
      }

      return null;
   }

   @Override
   protected String getDBSpecificColumnAlias(String columnAlias) {
      columnAlias = columnAlias.replaceAll("\"", "\"\"");
      return "\"" + columnAlias + "\"";
   }

   @Override
   protected void processSortColumnForNullsOrder(boolean isAscending, Boolean isNullsFirst, String colName, StringBuilder sortColBuffer) {
      if (isAscending == isNullsFirst) {
         sortColBuffer.append(isNullsFirst ? " NULLS FIRST" : " NULLS LAST");
      }
   }

   @Override
   protected StringBuilder appendNulls(Column col, List<Table> derivedTableList, StringBuilder orderByBuffer, String nullsSortOrder) throws QueryConstructionException {
      DerivedTable dertable = (DerivedTable)this.getDerivedTable(derivedTableList, col.getTableAlias());
      if (dertable != null) {
         SelectQuery sq = (SelectQuery)dertable.getSubQuery();
         List<Column> columnList = sq.getSelectColumns();
         Column sortColumn = null;

         for (Column c : columnList) {
            if (c.getColumnAlias().equals(col.getColumnName())) {
               sortColumn = (Column)c.clone();
               break;
            }
         }

         if (sortColumn == null) {
            throw new QueryConstructionException("Sort Column is not selected in the inner query");
         }

         this.appendNulls(sortColumn, sq.getDerivedTables(), orderByBuffer, nullsSortOrder);
      } else if (col.getDefinition() == null || col.getDefinition().isNullable() && !col.getDefinition().isKey()) {
         orderByBuffer.append(" ").append(nullsSortOrder).append(" ");
      } else {
         orderByBuffer.append(" ");
      }

      return orderByBuffer;
   }

   public String getSQLForGetCitextColumnLength() {
      return "select t.relname as tablename, c.attname as columnname, cons.conname as constraintname, ltrim(rtrim(split_part(pg_get_constraintdef(cons.oid),'<=', 2), ')'),' ') as maxsize from pg_class t inner join pg_attribute c on t.oid = c.attrelid inner join pg_constraint cons on c.attnum = ANY(cons.conkey) and t.oid = cons.conrelid where cons.contype = 'c' and t.relname ilike ?;";
   }

   @Override
   public String createTempTableSQL(String tableName) {
      return "create temporary table " + tableName + "_temp (like " + tableName + ")";
   }

   @Override
   public String insertSQLForTemp(String tableName) {
      return "insert into " + tableName + " (select * from " + tableName + "_temp)";
   }

   @Override
   public String getBulkSql(BulkLoad bulk, BulkInsertObject bio) throws MetaDataException, SQLException, QueryConstructionException {
      StringBuilder sql = new StringBuilder("");
      sql.append("COPY ");
      sql.append(this.getDBSpecificTableName(bulk.isArchivedTable() ? bulk.getArchivedTableName() : bulk.getTableName()));
      if (bulk.createTempTable) {
         sql.append("_temp");
      }

      sql.append(" (");
      String columnDataType = null;
      int skipCount = 0;

      for (int i = 0; i < bio.getColNames().size(); i++) {
         columnDataType = bio.getColTypeNames().get(i);
         if (DataTypeUtil.isEDT(columnDataType)) {
            columnDataType = DataTypeManager.getDataTypeDefinition(columnDataType).getBaseType();
         }

         if (DataTypeUtil.isUDT(columnDataType) && !DataTypeManager.getDataTypeDefinition(columnDataType).getMeta().processInput()) {
            skipCount++;
         } else {
            sql.append(this.getDBSpecificColumnName(bio.getColNames().get(i)));
            if (i < bio.getColNames().size() - skipCount) {
               sql.append(",");
            }
         }
      }

      if (sql.toString().endsWith(",")) {
         sql.deleteCharAt(sql.toString().lastIndexOf(","));
      }

      sql.append(") FROM STDIN DELIMITER E'\\t'");
      return sql.toString();
   }

   @Override
   public String formBulkUpdateSql(BulkLoad bulk) throws MetaDataException {
      StringBuilder updateSql = new StringBuilder("");
      int i = 0;

      try {
         if (MetaDataUtil.getTableDefinitionByName(bulk.getTableName()) != null) {
            for (String colName : bulk.getBulkInsertObject().getColNames()) {
               if (MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(colName) != null
                  && MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(colName).isEncryptedColumn()) {
                  updateSql.append(" UPDATE ");
                  updateSql.append(this.getDBSpecificTableName(bulk.isArchivedTable() ? bulk.getArchivedTableName() : bulk.getTableName()));
                  if (bulk.createTempTable) {
                     updateSql.append("_temp");
                  }

                  updateSql.append(" SET ");
                  updateSql.append(this.getDBSpecificColumnName(colName));
                  updateSql.append(" = ");
                  Column column = Column.getColumn(bulk.getTableName(), colName);
                  ColumnDefinition colDef = MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(colName);
                  String dataType = bulk.getBulkInsertObject().getColTypeNames().get(i);
                  if (DataTypeUtil.isEDT(dataType)) {
                     dataType = DataTypeManager.getDataTypeDefinition(dataType).getBaseType();
                  }

                  colName = this.getDBSpecificColumnName(colName);
                  if (dataType.equalsIgnoreCase("SCHAR")) {
                     colDef.setDataType("SCHAR");
                     colName = "convert_from(" + colName + ",'utf8')";
                  }

                  column.setDefinition(colDef);
                  String encryptStr = this.getDBSpecificEncryptionString(column, colName);
                  updateSql.append(encryptStr);
                  updateSql.append("; ");
               }

               i++;
            }
         }
      } catch (MetaDataException var10) {
         OUT.log(Level.INFO, "Meta Data Exception ::", (Throwable)var10);
         throw var10;
      }

      return updateSql.toString();
   }

   @Override
   protected void appendDeleteJoinAndCriteria(Join join, Criteria criteria, StringBuilder deleteBuffer) throws QueryConstructionException {
      try {
         if (join != null) {
            SelectQuery sQuery = new SelectQueryImpl(Table.getTable(join.getBaseTableName(), join.getBaseTableAlias()));
            List<String> columnList = MetaDataUtil.getTableDefinitionByName(join.getBaseTableName()).getPrimaryKey().getColumnList();
            Criteria cri = null;

            for (String columnName : columnList) {
               Column column = Column.getColumn(join.getBaseTableName(), columnName);
               sQuery.addSelectColumn(column);
               cri = cri == null ? new Criteria(column, Column.getColumn("sq", columnName), 0) : cri.and(column, Column.getColumn("sq", columnName), 0);
            }

            sQuery.setCriteria(criteria);
            sQuery.addJoin(join);
            deleteBuffer.append(" USING (");
            deleteBuffer.append(this.getSQLForSelect(sQuery));
            deleteBuffer.append(") AS ").append(this.getDBSpecificTableName(" sq "));
            String whereClause = this.formWhereClause(cri, false, null);
            if (whereClause != null) {
               deleteBuffer.append(" WHERE ");
               deleteBuffer.append(whereClause);
            }
         } else {
            String whereClause = this.formWhereClause(criteria, false, null);
            if (whereClause != null) {
               deleteBuffer.append(" WHERE ");
               deleteBuffer.append(whereClause);
            }
         }
      } catch (MetaDataException var10) {
         throw new QueryConstructionException("Exception while fetching metadata for table :: " + join.getBaseTableName());
      }
   }

   void setAutoQuote(boolean enable) {
      isAutoQuoteEnabled = enable;
   }

   void addReservedKeyWords(Set<String> keyWords) {
      this.reservedKeyWords.addAll(keyWords);
   }

   @Override
   public String getSchemaQuery() {
      return "SELECT CURRENT_SCHEMA()";
   }

   @Override
   public String getSQLWithHiddenEncryptionKey(String query) {
      String key = String.valueOf(this.getKey());
      int index = query.indexOf("pgp_sym_encrypt");
      if (index == -1) {
         index = query.indexOf("pgp_sym_decrypt");
      }

      if (index != -1) {
         index = query.indexOf('\'' + key + '\'', index);
         if (index != -1) {
            query = query.replace('\'' + key + '\'', '\'' + new String(new char[key.length()]).replaceAll("\u0000", "*") + '\'');
         }
      }

      return query;
   }

   @Override
   public String getSQLForIndex(String tableName, IndexDefinition iDef) throws QueryConstructionException {
      StringJoiner indexString = new StringJoiner(" ");
      StringJoiner columnString = new StringJoiner(",", "(", ")");
      indexString.add("CREATE INDEX").add(this.getConstraintName(iDef.getName())).add("ON").add(this.getDBSpecificTableName(tableName));
      String indexProps = null;
      DCSQLGenerator dcSqlGenerator = null;
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var13) {
         throw new QueryConstructionException(var13.getMessage(), var13);
      }

      if (td != null && td.getDynamicColumnType() != null) {
         dcSqlGenerator = this.getDCSQLGenerator(td.getDynamicColumnType());
      }

      for (IndexColumnDefinition icd : iDef.getColumnDefnitions()) {
         String dataType = icd.getDataType();
         indexProps = this.getIndexPropString(icd.isAscending());
         DataTypeDefinition udt = dataType != null ? DataTypeManager.getDataTypeDefinition(dataType) : null;
         if (udt != null && udt.getMeta() != null) {
            String indexStr = udt.getDTSQLGenerator(this.getDBType()).getSQLForIndexColumn(icd);
            if (indexStr != null) {
               columnString.add(indexStr);
               continue;
            }
         }

         indexProps = this.getIndexPropString(icd.isAscending(), icd.isNullsFirst());
         if (td != null && dcSqlGenerator != null) {
            columnString.add(String.join("", "(", dcSqlGenerator.getDCSpecificColumnName(td.getTableName(), icd.getColumnName()), ")", indexProps));
         } else {
            columnString.add(this.getDBSpecificColumnName(icd.getColumnName()) + indexProps);
         }
      }

      indexString.add(columnString.toString());
      return indexString.toString();
   }

   private String getIndexPropString(Boolean ascending, Boolean nullsFirst) {
      StringJoiner indexProps = new StringJoiner(" ", " ", " ");
      if (!ascending) {
         indexProps.add("desc");
      }

      if (nullsFirst == null) {
         indexProps.add("");
      } else if (ascending && nullsFirst) {
         indexProps.add("nulls first");
      } else if (!ascending && !nullsFirst) {
         indexProps.add("nulls last");
      }

      return indexProps.toString();
   }

   @Override
   public String getSQLForCreateTable(TableDefinition tabDefn, String createTableOptions) throws QueryConstructionException {
      String tableName = tabDefn.getTableName();
      List colDefnList = new ArrayList();
      if (tabDefn.getPhysicalColumns() != null && !tabDefn.getPhysicalColumns().isEmpty()) {
         for (Object cd : tabDefn.getColumnList()) {
            if (!((ColumnDefinition)cd).isDynamic()) {
               colDefnList.add(cd);
            }
         }
      } else {
         colDefnList = tabDefn.getColumnList();
      }

      List uniqueCols = new ArrayList();
      int colSize = colDefnList.size();
      if (colSize == 0) {
         throw new QueryConstructionException("The given TableDefinition doesn't have column informations which is mandatory to form Create SQL.");
      } else {
         StringBuilder createBuffer = new StringBuilder(600);
         createBuffer.append("CREATE TABLE ");
         createBuffer.append(this.getDBSpecificTableName(tableName));
         createBuffer.append(" (");

         for (int i = 0; i < colSize; i++) {
            if (i > 0) {
               createBuffer.append(", ");
            }

            ColumnDefinition colDefn = (ColumnDefinition)colDefnList.get(i);
            if (colDefn.isUnique()) {
               uniqueCols.add(colDefn);
            }

            String colStr = this.processColumnDefn(colDefn);
            createBuffer.append(colStr);
         }

         String primaryStr = this.processPKDefn(tabDefn);
         String foreignKey = this.processFKDefn(tabDefn);
         String uniqueKeyStr = this.processUniqueKeys(tabDefn);
         if (primaryStr != null) {
            createBuffer.append(", ");
            createBuffer.append(primaryStr);
         }

         if (foreignKey != null && foreignKey.trim().length() != 0) {
            createBuffer.append(", ");
            createBuffer.append(foreignKey);
         }

         if (uniqueKeyStr != null && !uniqueKeyStr.trim().equals("")) {
            createBuffer.append(", ");
            createBuffer.append(uniqueKeyStr);
         }

         createBuffer.append(")");
         this.appendCreateIndexForCreateTable(createBuffer, tabDefn, null);
         String toReturn = createBuffer.toString();
         OUT.log(Level.FINEST, "The create table string is {0} ", toReturn);
         return toReturn;
      }
   }

   protected String checkConstraintName(String tableName, String columnName) {
      columnName = columnName.replaceAll("\"", "\"\"");
      return tableName + "_" + columnName + "_C";
   }

   String maskSensitiveMessages(String message) {
      return message == null ? null : message.replaceAll("pgp_sym_[^(]*\\(('[^']*'|[^,]*),('[^']*')(,('[^']*'))?\\)", "******************");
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
   protected String formSelectClause(List columnsList, List caseSensitiveColumns, SelectQuery sq) throws QueryConstructionException {
      if (columnsList != null && columnsList.size() != 0) {
         StringBuilder selectClause = new StringBuilder(250);
         int columnsLength = columnsList.size();

         for (int i = 0; i < columnsLength; i++) {
            Column column = (Column)columnsList.get(i);
            if (sq != null && sq.getLockStatus() && column.getFunction() != 0) {
               throw new QueryConstructionException("SELECT FOR UPDATE cannot be given for select query having aggregate function");
            }

            StringBuilder colBuffer = new StringBuilder(40);
            this.processColumn(
               column,
               colBuffer,
               caseSensitiveColumns.contains(column),
               sq == null ? null : sq.getDerivedTables(),
               sq != null && ((SelectQueryImpl)sq).isSubQuery() ? Ansi92SQLGenerator.Clause.WHERE : Ansi92SQLGenerator.Clause.SELECT
            );
            selectClause.append(colBuffer.toString());
            this.getAliasedColumn(column, selectClause);
            if (i + 1 < columnsLength) {
               selectClause.append(", ");
            }
         }

         return selectClause.toString();
      } else {
         throw new QueryConstructionException("Select columns not given");
      }
   }

   @Override
   protected String getSQL(SelectQuery query, String selectClause, String whereClause, String orderByClause) throws QueryConstructionException {
      StringBuilder selectBuffer = new StringBuilder(500);
      selectBuffer.append("SELECT ");
      if (query.isDistinct()) {
         if (query.getLockStatus()) {
            throw new QueryConstructionException("SELECT FOR UPDATE cannot be given for select query having DISTINCT keyword");
         }

         selectBuffer.append("DISTINCT ");
      }

      selectBuffer.append(selectClause);
      selectBuffer.append(" FROM ");
      List tablesList = query.getTableList();
      List<Join> joins = query.getJoins();
      String fromString = this.getFromClause(tablesList, joins, query.getDerivedTables(), query.getIndexHintMap(), query.getLockStatus());
      if (fromString == null) {
         return null;
      } else {
         selectBuffer.append(fromString);
         whereClause = this.getWhereClause(whereClause, tablesList, joins);
         if (whereClause != null) {
            selectBuffer.append(" WHERE ");
            selectBuffer.append(whereClause);
         }

         String groupByClause = this.getGroupByClause(query.getGroupByColumns(), query.getDerivedTables(), query.getSelectColumns());
         if (groupByClause != null
            || (groupByClause = this.getGroupByClause(query.getGroupByClause(), query.getDerivedTables(), query.getSelectColumns())) != null) {
            List groupByColumns = query.getGroupByColumns().size() > 0 ? query.getGroupByColumns() : query.getGroupByClause().getGroupByColumns();
            this.validateGroupByColumns(query, groupByColumns);
            if (query.getLockStatus()) {
               throw new QueryConstructionException("SELECT FOR UPDATE cannot be given for select query having GROUP BY clause");
            }

            selectBuffer.append(' ');
            selectBuffer.append(groupByClause);
         }

         orderByClause = null != orderByClause ? orderByClause : this.getOrderByClause(query.getSortColumns(), query.getSelectColumns(), null, null);
         if (orderByClause != null) {
            selectBuffer.append(orderByClause);
         }

         return selectBuffer.toString();
      }
   }

   @Override
   protected String lhsOfCriterion_ForAggrColumn(Column column, List<Table> derivedTableList, boolean caseSensitive, List selectColumns, int comparator) throws QueryConstructionException {
      StringBuilder colBuffer = new StringBuilder(40);
      if (column instanceof Function) {
         Function func = (Function)column;
         this.processFunction(func, colBuffer);
         this.handleCaseSensitive(func, colBuffer, caseSensitive);
      } else if (column instanceof Operation) {
         this.processOperation((Operation)column, colBuffer);
      } else {
         this.processColumn(column, colBuffer, caseSensitive, derivedTableList, Ansi92SQLGenerator.Clause.WHERE);
      }

      int type = column.getType();
      if (comparator != 20 && comparator != 21 && comparator != 22 && comparator != 23 || type != 91 && type != 93 && type != 92) {
         return colBuffer.toString();
      } else {
         throw new UnsupportedOperationException(
            "BEGIN_WITH, FINISH_WITH, CONSISTS_OF, NOT_CONSISTS_OF comparators are not supported for DATE, TIME, TIMESTAMP types"
         );
      }
   }

   @Override
   protected String getSQLForSelectQuery(SelectQuery query) throws QueryConstructionException {
      String sql = super.getSQLForSelectQuery(query);
      if (query.containsSubQuery()) {
         for (DerivedTable dt : query.getDerivedTables()) {
            if (dt.getSubQuery() instanceof UnionQuery && query.getLockStatus()) {
               throw new QueryConstructionException("SELECT FOR UPDATE is not allowed with UNION/INTERSECT/EXCEPT");
            }
         }
      }

      if (query.getLockStatus()) {
         sql = sql.concat(this.getLockKeyword());
      }

      OUT.fine(sql);
      return sql;
   }

   protected String getLockKeyword() {
      return " FOR UPDATE ";
   }

   @Override
   protected String getUnionSQL(Query query) throws QueryConstructionException {
      if (query instanceof SelectQuery && ((SelectQuery)query).getLockStatus()) {
         throw new QueryConstructionException("SELECT FOR UPDATE is not allowed with UNION/INTERSECT/EXCEPT");
      } else {
         return super.getUnionSQL(query);
      }
   }
}
