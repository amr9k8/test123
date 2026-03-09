package com.adventnet.db.adapter;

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
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.GroupByColumn;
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
import com.adventnet.ds.query.Utf8mb4String;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.ds.query1.DeleteSqlObject;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.util.DCManager;
import com.adventnet.swissqlapi.sql.exception.ConvertException;
import com.adventnet.swissqlapi.sql.parser.ParseException;
import com.zoho.mickey.api.DataTypeUtil;
import com.zoho.mickey.db.SQLModifier;
import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.StringJoiner;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class Ansi92SQLGenerator implements SQLGenerator {
   private static final Logger OUT = Logger.getLogger(Ansi92SQLGenerator.class.getName());
   static String stringWildCard = "*";
   static String charWildCard = "?";
   static final Pattern NUMBER_PATTERN = Pattern.compile("((-|\\+)?[0-9]+(\\.[0-9]+)?)+");
   static final Pattern DATE_PATTERN = Pattern.compile("[^a-zA-Z]+");
   static final Pattern TEMPLATE_PATTERN = Pattern.compile("\\$\\s*\\{([^\\}]*)\\s*\\}");
   protected static boolean isAutoQuoteEnabled = false;
   protected Properties functionTemplates = new Properties();
   List<String> zeroValues = new LinkedList<>();
   protected List<String> reservedKeyWords = new ArrayList<>();
   protected String dbType = null;
   private Map<String, DCSQLGenerator> dcTypeVsSQLGenerator = null;
   private SQLModifier sqlModifier = null;
   protected Boolean noAppendForVarchar = Boolean.FALSE;
   boolean isCEContainsSubQuery = false;
   String encrytionKey = null;

   protected void initializeSQLModifier(SQLModifier sqlModi) {
      if (this.sqlModifier == null) {
         this.sqlModifier = sqlModi;
      } else {
         OUT.log(Level.WARNING, "SQLModifier has been already initialized for this JVM.");
      }
   }

   @Override
   public String getSQLForInsert(String tableName, Map values) throws QueryConstructionException {
      if (tableName != null && !tableName.trim().equals("")) {
         if (values != null && !values.isEmpty()) {
            StringBuilder buffer = new StringBuilder(100);
            buffer.append("INSERT INTO ");
            buffer.append(this.getDBSpecificTableName(tableName));
            buffer.append(" (");
            Set keys = values.keySet();
            Map<Column, Object> dyMap = new LinkedHashMap<>();
            String valueBuffer = this.getValueBuffer(tableName, values, dyMap);
            Iterator itr = keys.iterator();

            while (itr.hasNext()) {
               Column column = (Column)itr.next();
               String dataType = column.getDataType();
               if (null != dataType
                  ? !DataTypeUtil.isUDT(dataType) || DataTypeManager.getDataTypeDefinition(dataType).getMeta().processInput()
                  : !DataTypeUtil.isUDT(column.getType()) || DataTypeManager.getDataTypeDefinition(column.getType()).getMeta().processInput()) {
                  if (column.getDefinition() == null || !column.getDefinition().isDynamic()) {
                     String columnName = this.getDBSpecificColumnName(column.getColumnName());
                     buffer.append(columnName);
                     if (itr.hasNext() || !dyMap.isEmpty()) {
                        buffer.append(',');
                     }
                  }
               } else if (!itr.hasNext()) {
                  buffer.deleteCharAt(buffer.lastIndexOf(","));
               }
            }

            if (!dyMap.isEmpty()) {
               this.getDCSQLGeneratorForTable(tableName).getColumnsBufferForInsert(tableName, dyMap, buffer);
            }

            buffer.append(") VALUES (");
            buffer.append(valueBuffer);
            buffer.append(')');
            String returnString = buffer.toString();
            OUT.log(Level.FINE, "Ansi92SQLGenerator.getSQLForInsert(): SQL formed is : \n{0}", returnString);
            return returnString;
         } else {
            throw new QueryConstructionException("Values to be inserted are not given");
         }
      } else {
         throw new QueryConstructionException("Table name should not be null");
      }
   }

   @Override
   public String getSQLForOnDuplicateCondition(String tableName, String[] columnNames, InsertQueryImpl.Condition onDuplicateCondition) throws QueryConstructionException {
      throw new UnsupportedOperationException("This method should be implemented in respective db specific sql generators.");
   }

   @Override
   public String getSQLForInsert(String tableName, String[] columnNames, SelectQuery query, InsertQueryImpl.Condition condition, TableDefinition td) throws QueryConstructionException {
      if (tableName != null && !tableName.trim().equals("")) {
         if (td == null) {
            OUT.log(Level.FINER, "Unknown table {0} specified for constructing SQL", tableName);
            throw new QueryConstructionException("Unknown table " + tableName);
         } else {
            StringBuilder buffer = new StringBuilder(100);
            buffer.append("INSERT INTO ");
            buffer.append(this.getDBSpecificTableName(tableName));
            buffer.append(" (");
            int size = columnNames.length;
            Map<Column, Object> dyMap = new LinkedHashMap<>();
            List<String> insertCols = new ArrayList<>();

            for (int i = 0; i < size; i++) {
               String columnName = columnNames[i];
               Column column = Column.getColumn(tableName, columnName);
               ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
               column.setDefinition(cd);
               column.setDataType(cd.getDataType());
               String dataType = column.getDataType();
               if (DataTypeManager.getDataType(dataType) != null
                  && DataTypeManager.getDataType(dataType).getMeta() != null
                  && !DataTypeManager.getDataType(dataType).getMeta().processInput()) {
                  if (i == size - 1) {
                     buffer.deleteCharAt(buffer.lastIndexOf(","));
                  }
               } else if (column.getDefinition() != null && column.getDefinition().isDynamic()) {
                  dyMap.put(column, null);
               } else {
                  String colName = this.getDBSpecificColumnName(column.getColumnName());
                  insertCols.add(column.getColumnName());
                  buffer.append(colName);
                  if (i != size - 1 || !dyMap.isEmpty()) {
                     buffer.append(',');
                  }
               }
            }

            if (!dyMap.isEmpty()) {
               this.getDCSQLGeneratorForTable(tableName).getColumnsBufferForInsert(tableName, dyMap, buffer);
            }

            buffer.append(") ");
            buffer.append("(");
            String selectSQL = this.getSQLForSelect(query);
            buffer.append(selectSQL + ") ");
            if (condition != null) {
               if (!dyMap.isEmpty()) {
                  insertCols.addAll(this.getDCSQLGeneratorForTable(tableName).getDCColumnNames(dyMap));
               }

               String conditionSQL = this.getSQLForOnDuplicateCondition(tableName, insertCols.toArray(new String[insertCols.size()]), condition);
               buffer.append(conditionSQL);
            }

            return buffer.toString();
         }
      } else {
         throw new QueryConstructionException("Table name should not be null");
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
      String sql = this.getSQLForInsert(tableName, values.get(0));
      String valueBuffer = null;
      Map<Column, Object> dyMap = null;

      for (int j = 1; j < rowCount; j++) {
         if (hasDifferentPatternRowValues || valueBuffer == null) {
            Map<Column, Object> var15 = new LinkedHashMap();
            valueBuffer = this.getValueBuffer(tableName, values.get(j), var15);
         }

         sql = sql + ",(" + valueBuffer + ")";
      }

      List<String> insertCols = new ArrayList<>();
      Set keys = values.get(0).keySet();
      Map<Column, Object> var16 = new LinkedHashMap();

      for (Column column : keys) {
         String dataType = column.getDataType();
         if (DataTypeManager.getDataType(dataType) == null
            || DataTypeManager.getDataType(dataType).getMeta() == null
            || DataTypeManager.getDataType(dataType).getMeta().processInput()) {
            if (column.getDefinition() != null && column.getDefinition().isDynamic()) {
               var16.put(column, values.get(0).get(column));
            } else {
               insertCols.add(column.getColumnName());
            }
         }
      }

      if (onDuplicateCondition != null) {
         if (!var16.isEmpty()) {
            insertCols.addAll(this.getDCSQLGeneratorForTable(tableName).getDCColumnNames(var16));
         }

         String conditionSQL = this.getSQLForOnDuplicateCondition(tableName, insertCols.toArray(new String[insertCols.size()]), onDuplicateCondition);
         sql = sql + conditionSQL;
      }

      return sql;
   }

   protected String getValueBuffer(String tableName, Map values, Map<Column, Object> dyMap) throws QueryConstructionException {
      StringBuilder valueBuffer = new StringBuilder(30);
      Set keys = values.keySet();
      Iterator itr = keys.iterator();

      while (itr.hasNext()) {
         Column column = (Column)itr.next();
         String dataType = column.getDataType();
         if (null != dataType
            ? !DataTypeUtil.isUDT(dataType) || DataTypeManager.getDataTypeDefinition(dataType).getMeta().processInput()
            : !DataTypeUtil.isUDT(column.getType()) || DataTypeManager.getDataTypeDefinition(column.getType()).getMeta().processInput()) {
            Object value = values.get(column);
            if (column.getDefinition() != null && column.getDefinition().isDynamic()) {
               dyMap.put(column, value);
            } else {
               if (value instanceof Map) {
                  String valueType = (String)((Map)value).get("ValueType");
                  Object actualValue = ((Map)value).get("ActualValue");
                  if (actualValue instanceof Function && valueType.equals("PreparedStatement")) {
                     this.processFunction((Function)actualValue, valueBuffer, true, true);
                  }
               } else if (value != null && value.equals("PreparedStatementIgnoreCharacterset")) {
                  valueBuffer.append(this.getDBSpecificEncryptionString(column, "?"));
               } else if (value == QueryConstants.PREPARED_STMT_CONST) {
                  try {
                     String characterSet = MetaDataUtil.getAttribute(tableName + "." + column.getColumnName() + ".characterset-" + this.dbType);
                     if (characterSet != null) {
                        valueBuffer.append(this.getDBSpecificEncryptionString(column, this.appendCharacterSetForValue(" ?", characterSet)));
                     } else {
                        valueBuffer.append(this.getDBSpecificEncryptionString(column, "?"));
                     }
                  } catch (MetaDataException var12) {
                     throw new QueryConstructionException("Exception while getting custom attributes", var12);
                  }
               } else {
                  int type = column.getType();
                  if (type == 1111) {
                     column.setType(12);
                  }

                  if (this.isNumeric(type)) {
                     if (!this.isNumeric(value)) {
                        OUT.log(
                           Level.WARNING,
                           "Column {0} type {1} and value \"{2}\" type {3} mismatch",
                           new Object[]{column, getSQLTypeAsString(type), value, value.getClass()}
                        );
                        throw new QueryConstructionException("Column Type and value doesn't match");
                     }

                     valueBuffer.append(this.escapeSpecialCharacters(value.toString(), type));
                  } else if (dataType != null && MetaDataUtil.getJavaSQLType(dataType) == 16 && value instanceof Boolean) {
                     this.processArgument(valueBuffer, value, true);
                  } else {
                     this.processNonNumericColumn(value, column, valueBuffer);
                  }
               }

               if (itr.hasNext() || !dyMap.isEmpty()) {
                  valueBuffer.append(',');
               }
            }
         } else if (!itr.hasNext()) {
            valueBuffer.deleteCharAt(valueBuffer.lastIndexOf(","));
         }
      }

      if (!dyMap.isEmpty()) {
         this.getDCSQLGeneratorForTable(tableName).getValueBufferForInsert(tableName, dyMap, valueBuffer);
      }

      return valueBuffer.toString();
   }

   protected void processNonNumericColumn(Object value, Column column, StringBuilder valueBuffer) {
      if (value == null) {
         valueBuffer.append(" NULL ");
      } else {
         if (column.isEncrypted()) {
            valueBuffer.append(this.getDBSpecificEncryptionString(column, value.toString()));
         } else {
            valueBuffer.append("'");
            valueBuffer.append(this.escapeSpecialCharacters(value.toString(), column.getType()));
            valueBuffer.append("'");
         }
      }
   }

   @Override
   public String getDBSpecificEncryptionString(Column column, String value) {
      return value;
   }

   @Override
   public String getDBSpecificDecryptionString(Column column, String value) {
      return value;
   }

   @Override
   public String getDecryptSQL(String value, String dataType) {
      return value;
   }

   @Override
   public String getSQLForAlterTable(AlterTableQuery alterTableQuery) throws QueryConstructionException {
      boolean isRevertOperation = alterTableQuery.isRevert();
      StringBuilder buffer = new StringBuilder("");
      AlterOperation prevAlterOperation = null;
      List<Integer> tdRequiredAlterOperations = new ArrayList<>();
      tdRequiredAlterOperations.add(9);
      tdRequiredAlterOperations.add(8);
      tdRequiredAlterOperations.add(17);
      tdRequiredAlterOperations.add(6);
      tdRequiredAlterOperations.add(7);
      tdRequiredAlterOperations.add(14);

      for (AlterOperation currentOperation : alterTableQuery.getAlterOperations()) {
         if (tdRequiredAlterOperations.contains(currentOperation) && alterTableQuery.getTableDefinition() == null) {
            throw new IllegalArgumentException(
               "TD is null for table : " + alterTableQuery.getTableName() + " Please set TableDefinition in given AlterTableQuery : " + alterTableQuery
            );
         }

         this.appendSeperatorForAlterOperation(buffer, prevAlterOperation, currentOperation);
         AlterOperation altOper = currentOperation;
         if (isRevertOperation) {
            altOper = this.getAlterOperationForRevert(currentOperation);
         }

         this.appendStringForAlterOperation(alterTableQuery.getTableDefinition(), altOper, buffer);
         prevAlterOperation = currentOperation;
      }

      return buffer.toString();
   }

   protected void setColumnNamesFromList(List columnNames, StringBuilder buffer, String tableName) {
      DCSQLGenerator dcSqlGenerator = null;
      if (tableName != null) {
         dcSqlGenerator = this.getDCSQLGeneratorForTable(tableName);
      }

      buffer.append(" (");
      Iterator<String> iterator = columnNames.iterator();

      while (iterator.hasNext()) {
         if (dcSqlGenerator != null) {
            if (!dcSqlGenerator.isUniqueKeySupported()) {
               throw new UnsupportedOperationException("Unique Key is not supported for " + this.getDCTypeForTable(tableName));
            }

            buffer.append(dcSqlGenerator.getDCSpecificColumnName(tableName, iterator.next()));
         } else {
            buffer.append(this.getDBSpecificColumnName(iterator.next()));
         }

         if (iterator.hasNext()) {
            buffer.append(", ");
         }
      }

      buffer.append(")");
   }

   @Override
   public String getSQLForDelete(String tableName, Criteria criteria) throws QueryConstructionException {
      return this.getSQLForDelete(tableName, null, criteria);
   }

   @Override
   public String getSQLForDelete(String tableName, Join join, Criteria criteria) throws QueryConstructionException {
      if (tableName == null) {
         throw new QueryConstructionException("Ansi92SQLGenerator.getSQLForDelete(): Table name passed is null");
      } else {
         StringBuilder deleteBuffer = new StringBuilder(100);
         deleteBuffer.append("DELETE FROM ");
         deleteBuffer.append(this.getDBSpecificTableName(tableName));
         this.appendDeleteJoinAndCriteria(join, criteria, deleteBuffer);
         String sql = deleteBuffer.toString();
         OUT.log(Level.FINE, "Ansi92SQLGenerator.getSQLForDelete(): SQL formed is : {0}", sql);
         return sql;
      }
   }

   protected String formCriteriaForDelete(Criteria criteria) throws QueryConstructionException {
      QueryUtil.setTypeForCriteria(criteria);
      String whereClause = this.formWhereClause(criteria, false);
      if (whereClause != null) {
         whereClause = " WHERE " + whereClause;
      }

      return whereClause;
   }

   @Override
   public String getSQLForDelete(DeleteQuery query) throws QueryConstructionException {
      throw new UnsupportedOperationException("Ansi92SQLGEnerator: Delete SQL creation not supported.");
   }

   protected String getColumnNameForUpdateSetClause(Column column) {
      return this.getDBSpecificColumnName(column.getColumnName());
   }

   protected String getUpdateColumnsSQL(String tableName, Map newValues) throws QueryConstructionException {
      if (newValues != null && !newValues.isEmpty()) {
         Map values = new LinkedHashMap();

         try {
            Map<Column, Object> dyVals = new LinkedHashMap<>();

            for (Column col : newValues.keySet()) {
               if (MetaDataUtil.getTableDefinitionByName(tableName) != null
                  && MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(col.getColumnName()) != null
                  && MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(col.getColumnName()).isDynamic()) {
                  dyVals.put(col, newValues.get(col));
               } else {
                  values.put(col, newValues.get(col));
               }
            }

            if (!dyVals.isEmpty()) {
               values.putAll(this.getDCSQLGeneratorForTable(tableName).getModifiedValueForUpdate(tableName, dyVals));
            }
         } catch (MetaDataException var17) {
            throw new QueryConstructionException(var17.getMessage(), var17);
         }

         StringBuilder updateColumnsBuffer = new StringBuilder(100);
         Set keys = values.keySet();
         Iterator itr = keys.iterator();

         while (itr.hasNext()) {
            Column column = (Column)itr.next();
            String columnName = column.getColumnName();
            if (tableName != null && !tableName.equals(column.getTableAlias())) {
               throw new QueryConstructionException("All Columns to be inserted should belong to a single table");
            }

            updateColumnsBuffer.append(this.getColumnNameForUpdateSetClause(column));
            updateColumnsBuffer.append("=");
            Object value = values.get(column);
            if (value == null) {
               updateColumnsBuffer.append("NULL");
            } else if (value instanceof Map) {
               String valueType = (String)((Map)value).get("ValueType");
               Object actualValue = ((Map)value).get("ActualValue");
               if (actualValue instanceof Function && valueType.equals("PreparedStatement")) {
                  this.processFunction((Function)actualValue, updateColumnsBuffer, false, true);
               } else if (actualValue == null && valueType.equals("PreparedStatement")) {
                  updateColumnsBuffer.append(this.getDBSpecificEncryptionString(column, "?"));
               }
            } else if (value == QueryConstants.PREPARED_STMT_CONST) {
               try {
                  String characterSet = MetaDataUtil.getAttribute(tableName + "." + columnName + ".characterset-" + this.dbType);
                  if (characterSet != null) {
                     updateColumnsBuffer.append(this.getDBSpecificEncryptionString(column, this.appendCharacterSetForValue(" ?", characterSet)));
                  } else {
                     updateColumnsBuffer.append(this.getDBSpecificEncryptionString(column, "?"));
                  }
               } catch (MetaDataException var16) {
                  throw new QueryConstructionException("Exception while getting custome attributes", var16);
               }
            } else if (value instanceof DerivedColumn) {
               DerivedColumn dc = (DerivedColumn)value;
               Query subQuery = dc.getSubQuery();
               updateColumnsBuffer.append("( ");
               ((SelectQueryImpl)subQuery).markAsSubQuery();
               String queryStr = this.getSQLForSelect(subQuery);
               ((SelectQueryImpl)subQuery).clearSubQueryFlag();
               updateColumnsBuffer.append(queryStr);
               updateColumnsBuffer.append(") ");
            } else if (value instanceof Column) {
               Column valueColumn = (Column)value;
               if (valueColumn.isEncrypted()) {
                  String retStr = null;
                  if (valueColumn.getTableAlias() != null) {
                     String dbSpecificTableName = this.getDBSpecificTableName(valueColumn.getTableAlias());
                     if (valueColumn.getDefinition() != null && valueColumn.getDefinition().isDynamic()) {
                        DCSQLGenerator dcSQLGenerator = this.getDCSQLGeneratorForTable(valueColumn.getTableAlias());
                        String dcSpecificColumnName = dcSQLGenerator.getDCSpecificColumnName(valueColumn.getColumnAlias());
                        retStr = dcSQLGenerator.getSQLForCast(dbSpecificTableName + "." + dcSpecificColumnName, valueColumn);
                     } else {
                        retStr = dbSpecificTableName + "." + this.getDBSpecificColumnName(valueColumn.getColumnAlias());
                     }
                  } else if (valueColumn.getDefinition() != null && valueColumn.getDefinition().isDynamic()) {
                     DCSQLGenerator dcSQLGenerator = this.getDCSQLGeneratorForTable(valueColumn.getDefinition().getTableName());
                     String dcSpecificColumnName = dcSQLGenerator.getDCSpecificColumnName(valueColumn.getColumnAlias());
                     retStr = dcSQLGenerator.getSQLForCast(dcSpecificColumnName, valueColumn);
                  } else {
                     retStr = this.getDBSpecificColumnName(valueColumn.getColumnAlias());
                  }

                  updateColumnsBuffer.append(retStr);
               } else {
                  this.processColumn(valueColumn, updateColumnsBuffer, false, null, Ansi92SQLGenerator.Clause.WHERE);
               }
            } else {
               String retVal = null;
               int type = column.getType();
               if (column.getDataType() != null && DataTypeUtil.isUDT(column.getDataType())) {
                  try {
                     value = DTTransformationUtil.transform(tableName, columnName, value, column.getDataType(), this.getDBType());
                  } catch (DataAccessException var15) {
                     throw new QueryConstructionException("Exception while transforming data." + var15);
                  }
               }

               if (type == 2004) {
                  throw new QueryConstructionException("Support for BLOB is not provided in UpdateQuery");
               }

               if (type == 16) {
                  retVal = this.getValueStringForBoolean(value.toString());
               } else if (this.isNumeric(type)) {
                  if (!this.isNumeric(value) && !(value instanceof String)) {
                     OUT.log(
                        Level.WARNING,
                        "Column {0} type {1} and value \"{2}\" type {3} mismatch",
                        new Object[]{column, getSQLTypeAsString(type), value, value.getClass()}
                     );
                     throw new QueryConstructionException("Column Type and value doesn't match");
                  }

                  retVal = value.toString();
               } else {
                  retVal = "'" + this.escapeSpecialCharacters(value.toString(), type) + "'";
                  retVal = retVal.replaceAll("\\\\", "\\\\\\\\");
               }

               updateColumnsBuffer.append(this.getDBSpecificEncryptionString(column, retVal));
            }

            if (itr.hasNext()) {
               updateColumnsBuffer.append(", ");
            }
         }

         return updateColumnsBuffer.toString();
      } else {
         String message = "Values to be updated are not given";
         throw new QueryConstructionException(message);
      }
   }

   /** @deprecated */
   @Override
   public String getSQLForUpdate(String tableName, Map newValues, Criteria criteria, List joins) throws QueryConstructionException {
      throw new UnsupportedOperationException("Ansi92SQLGEnerator: Update SQL creation with joins not supported.");
   }

   @Override
   public String getSQLforUpdate(UpdateQuery updateQuery) throws QueryConstructionException {
      return this.getSQLforUpdate(updateQuery, updateQuery.getUpdateColumns());
   }

   @Override
   public String getSQLforUpdate(UpdateQuery updateQuery, Map mapValues) throws QueryConstructionException {
      throw new UnsupportedOperationException("Ansi92SQLGEnerator: Update SQL creation not supported.");
   }

   /** @deprecated */
   @Override
   public String getSQLForUpdate(List tableName, Map newValues, Criteria criteria, List joins) throws QueryConstructionException {
      throw new UnsupportedOperationException("Ansi92SQLGEnerator: Update SQL creation with joins not supported.");
   }

   @Override
   public String getSQLForUpdate(String tableName, Map newValues, Criteria criteria) throws QueryConstructionException {
      if (tableName == null) {
         throw new QueryConstructionException("Table name can not be null");
      } else {
         StringBuilder updateBuffer = new StringBuilder(100);
         String setSQL = this.getUpdateColumnsSQL(tableName, newValues);
         String whereClause = this.formWhereClause(criteria, false, null);
         updateBuffer.append("UPDATE ");
         updateBuffer.append(this.getDBSpecificTableName(tableName));
         updateBuffer.append(" SET ");
         updateBuffer.append(setSQL);
         if (whereClause != null) {
            updateBuffer.append(" WHERE (");
            updateBuffer.append(whereClause);
            updateBuffer.append(")");
         }

         String sql = updateBuffer.toString();
         OUT.log(Level.FINE, "Ansi92SQLGEnerator.getSQLForUpdate(): SQL formed is : {0}", sql);
         return sql;
      }
   }

   @Override
   public String getSQLForSelect(Query query) throws QueryConstructionException {
      if (query instanceof UnionQuery) {
         UnionQuery current = (UnionQuery)query;
         if (!this.validateUnion(current, this.getSelectColumns(current))) {
            throw new QueryConstructionException(
               "Columns that are part of select queries present in this Union Query have different data types. This is not supported"
            );
         } else {
            String unionsql = this.getUnionSQL(query);
            List sortColumns = current.getSortColumns();
            List selectColumns = current.getSelectColumns();
            List<Column> caseSensitiveColumns = new ArrayList<>();
            String orderbyclause = this.getOrderByClause(sortColumns, selectColumns, null, caseSensitiveColumns);
            Range range = current.getRange();
            String checkOrderBy = "order by";
            int index = unionsql.toLowerCase(Locale.ENGLISH).lastIndexOf(checkOrderBy);
            if (index > 0) {
               String modifiedUnionSQL = this.getModifiedUnionSQL(unionsql);
               if (!modifiedUnionSQL.isEmpty()) {
                  unionsql = modifiedUnionSQL;
               }
            }

            unionsql = this.processOrderByandRange(unionsql, orderbyclause, range);
            OUT.fine(unionsql);
            return unionsql;
         }
      } else if (query instanceof SelectQuery) {
         String selectSQL = this.getSQLForSelectQuery((SelectQuery)query);
         List<CommonTableExpression> ctelist = ((SelectQuery)query).getCteList();
         return !ctelist.isEmpty() ? this.getSQLForCTE(ctelist).concat(selectSQL) : selectSQL;
      } else {
         return null;
      }
   }

   protected String getSQLForSelectQuery(SelectQuery query) throws QueryConstructionException {
      String sql = this.processSelectQuery(query);
      Range range = query.getRange();
      if (range != null) {
         sql = this.sqlModifier.getSQLForSelectWithRange(sql, range);
      }

      OUT.fine(sql);
      return sql;
   }

   @Override
   public String getSQLForCTE(List<CommonTableExpression> ctelist) throws QueryConstructionException {
      new ArrayList();
      List<String> cteDefList = this.processCTE(ctelist);
      if (cteDefList.isEmpty()) {
         throw new QueryConstructionException("CTE list is Empty");
      } else {
         String keyword = "WITH ".concat(this.getRecursivekeyword(ctelist));
         return keyword.concat(cteDefList.stream().collect(Collectors.joining(", ")));
      }
   }

   private List<String> processCTE(List<CommonTableExpression> ctelist) throws QueryConstructionException {
      List<String> cteDefList = new ArrayList<>();

      for (CommonTableExpression cte : ctelist) {
         if (cte.getQuery() instanceof UnionQuery) {
            UnionQuery uq = (UnionQuery)cte.getQuery();

            for (SelectQuery sq : this.getSelectQueryList(uq)) {
               if (!sq.getCteList().isEmpty()) {
                  cteDefList.addAll(this.processCTE(sq.getCteList()));
               }
            }

            cteDefList.add(cte.getCTEName().concat(this.getCTEColumnDef(cte.getColumns())).concat(" AS ( ").concat(this.getUnionSQL(uq)).concat(" ) "));
         } else {
            if (((SelectQuery)cte.getQuery()).getTableList().get(0) instanceof CommonTableExpression) {
               cteDefList.addAll(this.processCTE(((SelectQuery)cte.getQuery()).getCteList()));
            }

            cteDefList.add(
               cte.getCTEName()
                  .concat(this.getCTEColumnDef(cte.getColumns()))
                  .concat(" AS ( ")
                  .concat(this.getSQLForSelectQuery((SelectQuery)cte.getQuery()))
                  .concat(" ) ")
            );
         }
      }

      return cteDefList;
   }

   private List<SelectQuery> getSelectQueryList(UnionQuery uq) {
      List<SelectQuery> selectList = new ArrayList<>();
      if (uq.getLeftQuery() != null) {
         if (uq.getLeftQuery() instanceof UnionQuery) {
            selectList.addAll(this.getSelectQueryList((UnionQuery)uq.getLeftQuery()));
         } else {
            selectList.add((SelectQuery)uq.getLeftQuery());
         }
      }

      if (uq.getRightQuery() != null) {
         if (uq.getRightQuery() instanceof UnionQuery) {
            selectList.addAll(this.getSelectQueryList((UnionQuery)uq.getLeftQuery()));
         } else {
            selectList.add((SelectQuery)uq.getRightQuery());
         }
      }

      return selectList;
   }

   protected String getRecursivekeyword(List<CommonTableExpression> ctelist) {
      for (CommonTableExpression cte : ctelist) {
         if (cte.isRecursion()) {
            return "RECURSIVE ";
         }
      }

      return "";
   }

   private String getCTEColumnDef(List<String> colnames) {
      return !colnames.isEmpty() ? colnames.stream().collect(Collectors.joining(", ", " ( ", " )")) : "";
   }

   protected String getModifiedUnionSQL(String unionSQL) {
      return "";
   }

   protected String processOrderByandRange(String unionsql, String orderbyclause, Range range) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder(unionsql);
      if (orderbyclause != null) {
         int periodPosition = orderbyclause.indexOf(".");
         if (periodPosition != -1) {
            buffer.append(" ORDER BY " + orderbyclause.substring(periodPosition + 1));
         } else {
            buffer.append(orderbyclause);
         }
      }

      return range != null ? this.sqlModifier.getSQLForUnionWithRange(buffer.toString(), range) : buffer.toString();
   }

   @Override
   public String getSQLForDrop(String tableName, boolean cascade) throws QueryConstructionException {
      String dropSQL = "DROP TABLE " + this.getDBSpecificTableName(tableName);
      if (cascade) {
         String casecadeStr = this.getCascadeString();
         if (casecadeStr != null) {
            dropSQL = dropSQL + " " + casecadeStr;
         }
      }

      return dropSQL;
   }

   @Override
   public String getSQLForTruncate(String tableName) throws QueryConstructionException {
      return "TRUNCATE TABLE " + this.getDBSpecificTableName(tableName);
   }

   @Override
   public String getSQLForDrop(String tableName, boolean ifExists, boolean cascade) throws QueryConstructionException {
      String dropSQL = "DROP TABLE ";
      if (ifExists) {
         dropSQL = dropSQL + "IF EXISTS ";
      }

      dropSQL = dropSQL + this.getDBSpecificTableName(tableName);
      if (cascade) {
         String casecadeStr = this.getCascadeString();
         if (casecadeStr != null) {
            dropSQL = dropSQL + " " + casecadeStr;
         }
      }

      return dropSQL;
   }

   @Override
   public String getSQLForLock(List tableList) throws QueryConstructionException {
      throw new UnsupportedOperationException("Ansi92SQLGEnerator: Lock SQL creation not supported.");
   }

   @Override
   public String getSQLForLock(String tableName) throws QueryConstructionException {
      throw new UnsupportedOperationException("Ansi92SQLGEnerator: Lock SQL creation not supported.");
   }

   @Override
   public String getSQLForCreateTable(TableDefinition tabDefn) throws QueryConstructionException {
      return this.getSQLForCreateTable(tabDefn, null);
   }

   @Override
   public String getSQLForCreateTable(TableDefinition tabDefn, String createTableOptions) throws QueryConstructionException {
      String tableName = tabDefn.getTableName();
      List colDefnList = tabDefn.getColumnList();
      List<ColumnDefinition> uniqueCols = new ArrayList<>();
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
         this.appendCreateIndexForCreateTable(createBuffer, tabDefn, createTableOptions);
         String toReturn = createBuffer.toString();
         OUT.log(Level.FINEST, "The create table string is {0} ", toReturn);
         return toReturn;
      }
   }

   protected void appendCreateIndexForCreateTable(StringBuilder buffer, TableDefinition tabDefn, String createTableOptions) throws QueryConstructionException {
      String tableName = tabDefn.getTableName();
      List<IndexDefinition> indexDefinitions = tabDefn.getIndexes();
      if (indexDefinitions != null) {
         for (IndexDefinition idxDef : indexDefinitions) {
            buffer.append("; ");
            buffer.append(this.getSQLForIndex(tableName, idxDef));
         }
      }

      List<ForeignKeyDefinition> fkDefList = tabDefn.getForeignKeyList();

      try {
         if (fkDefList != null) {
            PrimaryKeyDefinition pkd = tabDefn.getPrimaryKey();
            if (pkd != null) {
               List<String> pkColumnList = pkd.getColumnList();

               for (ForeignKeyDefinition fkDef : fkDefList) {
                  List<String> fkColumnList = fkDef.getFkColumns();
                  if (!fkColumnList.equals(pkColumnList)) {
                     IndexDefinition indxDef = this.getIndexDefForFK(fkDef);
                     buffer.append("; ");
                     buffer.append(this.getSQLForIndex(tableName, indxDef));
                  }
               }
            }
         }
      } catch (QueryConstructionException var13) {
         throw new QueryConstructionException(var13.getMessage());
      }
   }

   @Override
   public String getSQLForIndex(String tableName, IndexDefinition iDef) throws QueryConstructionException {
      return this.getSQLForIndex(tableName, iDef, true);
   }

   @Override
   public String getSQLForIndex(String tableName, IndexDefinition iDef, boolean createIndex) throws QueryConstructionException {
      StringJoiner indexString = new StringJoiner(" ");
      StringJoiner columnString = new StringJoiner(",", "(", ")");
      String indexProps = "";
      indexString.add("CREATE INDEX").add(this.getConstraintName(iDef.getName())).add("ON").add(this.getDBSpecificTableName(tableName));
      DCSQLGenerator dcSqlGenerator = null;
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var14) {
         throw new QueryConstructionException(var14.getMessage(), var14);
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

         if (td != null && dcSqlGenerator != null) {
            columnString.add(String.join("", dcSqlGenerator.getDCSpecificColumnName(td.getTableName(), icd.getColumnName()), indexProps));
         } else {
            columnString.add(String.join("", this.getDBSpecificColumnName(icd.getColumnName()), indexProps));
         }
      }

      indexString.add(columnString.toString());
      return indexString.toString();
   }

   protected String getIndexPropString(Boolean ascending) {
      return !ascending ? " desc" : "";
   }

   protected String processUniqueKeys(TableDefinition td) throws QueryConstructionException {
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
            List ukCols = ukd.getColumns();
            int ukColSize = ukCols.size();
            String ukColName = null;
            if (ukColSize == 1 && ((String)ukCols.get(0)).equals(pkColumnName)) {
               OUT.log(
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

               buffer.append("CONSTRAINT ");
               buffer.append(this.getConstraintName(ukd.getName()));
               buffer.append(" UNIQUE");
               this.addUniqueKeyName(buffer, this.getConstraintName(ukd.getName()));
               buffer.append("(");
               Iterator cols = ukd.getColumns().iterator();

               while (cols.hasNext()) {
                  String name = (String)cols.next();
                  buffer.append(this.getDBSpecificColumnName(name));
                  if (cols.hasNext()) {
                     buffer.append(",");
                  }
               }

               buffer.append(")");
               first_uniqueKey = false;
            }
         }

         return buffer.toString();
      } else {
         return null;
      }
   }

   protected void addUniqueKeyName(StringBuilder buffer, String ukName) throws QueryConstructionException {
   }

   protected String processColumnDefn(ColumnDefinition colDefn) throws QueryConstructionException {
      StringBuilder colBuffer = new StringBuilder(60);
      String columnName = this.getDBSpecificColumnName(colDefn.getColumnName());
      String dataType = colDefn.getDataType();
      Object defaultVal = colDefn.getDefaultValue();
      boolean nullable = colDefn.isNullable();
      colBuffer.append(columnName);
      colBuffer.append(" ");
      colBuffer.append(this.getDBDataType(colDefn));
      if (defaultVal != null) {
         colBuffer.append(" DEFAULT ").append(this.getDefaultValue(dataType, defaultVal, colDefn));
      }

      if (!nullable) {
         colBuffer.append(" NOT NULL");
      } else {
         this.handleTimeStamp(colDefn, colBuffer);
      }

      return colBuffer.toString();
   }

   protected void handleTimeStamp(ColumnDefinition colDefn, StringBuilder colBuffer) {
   }

   @Override
   public String getDBSpecificColumnName(String columnName) {
      return columnName;
   }

   @Override
   public String getDBSpecificTableName(String tableName) {
      return tableName;
   }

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
            || dataType.equals("TINYINT")
            || dataType.equals("DECIMAL")) {
            retVal = "'" + String.valueOf(defVal) + "'";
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

         return retVal;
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
      if (!colDef.isKey() && !colDef.isUnique()) {
         boolean var9 = false;
      } else {
         boolean var10000 = true;
      }

      String dataTypeStr = null;
      if (!dataType.equals("CHAR") && !dataType.equals("SCHAR") && !dataType.equals("NCHAR")) {
         if (dataType.equals("BOOLEAN")) {
            dataTypeStr = "BIT";
         } else if (dataType.equals("DATE")
            || dataType.equals("DATETIME")
            || dataType.equals("TIME")
            || dataType.equals("TIMESTAMP")
            || dataType.equals("BLOB")) {
            dataTypeStr = dataType;
         } else if (dataType.equals("FLOAT") || dataType.equals("DOUBLE")) {
            dataTypeStr = dataType + (maxLength != 0 ? "(" + (maxLength == 0 ? 10 : maxLength) + ", " + (precision == 0 ? 2 : precision) + ")" : "");
         } else if (dataType.equals("DECIMAL")) {
            dataTypeStr = dataType + "(" + (maxLength == 0 ? 16 : maxLength) + ", " + (precision == 0 ? 4 : precision) + ")";
         } else if (dataType.equals("SBLOB")) {
            dataTypeStr = "BLOB";
         } else if (dataType.equals("TINYINT")) {
            dataTypeStr = "TINYINT";
         } else {
            if (!DataTypeUtil.isUDT(dataType)) {
               throw new QueryConstructionException("UnSupported data type " + dataType + " specified");
            }

            dataTypeStr = DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.getDBType()).getDBDataType(colDef);
         }
      } else {
         if (maxLength == 0) {
            maxLength = 50;
         }

         if (maxLength == -1) {
            dataTypeStr = "TEXT";
         } else {
            dataTypeStr = "VARCHAR(" + maxLength + ")";
         }
      }

      return dataTypeStr;
   }

   protected String processPKDefn(TableDefinition tabDefn) throws QueryConstructionException {
      PrimaryKeyDefinition pkDefn = tabDefn.getPrimaryKey();
      if (pkDefn == null) {
         return null;
      } else {
         StringBuilder pkBuffer = new StringBuilder(100);
         String constName = this.getConstraintName(pkDefn.getName());
         List colList = pkDefn.getColumnList();
         int colSize = colList.size();
         if (colSize == 0) {
            return null;
         } else {
            if (constName != null) {
               pkBuffer.append("CONSTRAINT ");
               pkBuffer.append(constName);
            }

            pkBuffer.append(" PRIMARY KEY (");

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

   protected String processFKDefn(TableDefinition td) throws QueryConstructionException {
      List fkList = td.getForeignKeyList();
      if (fkList != null && !fkList.isEmpty()) {
         StringBuilder fkBuffer = new StringBuilder(200);
         int fkSize = fkList.size();

         for (int i = 0; i < fkSize; i++) {
            ForeignKeyDefinition fkDefn = (ForeignKeyDefinition)fkList.get(i);
            if (i != 0) {
               fkBuffer.append(",");
            }

            fkBuffer.append(this.getSingleFKDefn(fkDefn));
         }

         return fkBuffer.toString();
      } else {
         return null;
      }
   }

   protected String getSingleFKDefn(ForeignKeyDefinition fkDefn) throws QueryConstructionException {
      String constName = this.getConstraintName(fkDefn.getName());
      String masterTabName = fkDefn.getMasterTableName();
      String slaveTabName = fkDefn.getSlaveTableName();
      List fkCols = fkDefn.getForeignKeyColumns();
      int constraints = fkDefn.getConstraints();
      if (fkCols != null && !fkCols.isEmpty()) {
         StringBuilder fkBuffer = new StringBuilder(100);
         StringBuilder refBuffer = new StringBuilder(100);
         if (constName != null) {
            fkBuffer.append("CONSTRAINT ");
            fkBuffer.append(constName);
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

         fkBuffer.append(") REFERENCES ");
         fkBuffer.append(this.getDBSpecificTableName(masterTabName));
         fkBuffer.append(" (");
         fkBuffer.append(refBuffer.toString());
         fkBuffer.append(") ");
         fkBuffer.append(this.getStringConstraint(constraints));
         return fkBuffer.toString();
      } else {
         throw new QueryConstructionException("Foreign Key columns not specified in the ForeignKeyDefinition");
      }
   }

   protected String getConstraintName(String constraintName) throws QueryConstructionException {
      return constraintName;
   }

   protected String getStringConstraint(int constraints) {
      String constraintName = null;
      switch (constraints) {
         case 0:
            constraintName = "";
            break;
         case 1:
            constraintName = "ON DELETE CASCADE";
            break;
         case 2:
            constraintName = "ON DELETE SET NULL";
            break;
         case 3:
            constraintName = "ON DELETE SET DEFAULT";
            break;
         default:
            constraintName = "";
      }

      return constraintName;
   }

   protected String getCascadeString() {
      return null;
   }

   protected String getUnionSQL(Query query) throws QueryConstructionException {
      QueryUtil.setDataType(query);
      if (query instanceof UnionQuery) {
         UnionQuery current = (UnionQuery)query;
         Query leftQuery = current.getLeftQuery();
         Query rightQuery = current.getRightQuery();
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
            String sqlString = null;
            if (retainDuplicateRows) {
               sqlString = leftSQL + " UNION ALL " + rightSQL;
               OUT.log(Level.FINE, "Ansi92SQLGenerator.getSQLForSelect(): SQL formed is : {0}", sqlString);
               return sqlString;
            }

            sqlString = leftSQL + " UNION " + rightSQL;
            OUT.log(Level.FINE, "Ansi92SQLGenerator.getSQLForSelect(): SQL formed is : {0}", sqlString);
            return sqlString;
         }
      } else if (query instanceof SelectQuery) {
         String sqlString = this.getSQLForSelectQuery((SelectQuery)query);
         return "(".concat(sqlString).concat(")");
      }

      return null;
   }

   protected List getSelectColumns(Query query) {
      if (query instanceof UnionQuery) {
         UnionQuery union = (UnionQuery)query;
         return union.getSelectColumns();
      } else if (query instanceof SelectQuery) {
         SelectQuery select = (SelectQuery)query;
         return select.getSelectColumns();
      } else {
         return null;
      }
   }

   protected String processSelectQuery(SelectQuery query) throws QueryConstructionException {
      List<Column> caseSensitiveColumns = new ArrayList<>();
      SelectQuery parentQuery = query.getParent();
      List<Table> derivedTablesList = new ArrayList<>();
      if (parentQuery != null) {
         for (SelectQuery queryRecurssion = query.getParent(); queryRecurssion != null; queryRecurssion = queryRecurssion.getParent()) {
            derivedTablesList.addAll(queryRecurssion.getDerivedTables());
         }
      } else {
         derivedTablesList.addAll(query.getDerivedTables());
      }

      String whereClause = this.formWhereClause(query.getCriteria(), false, caseSensitiveColumns, derivedTablesList, query.getSelectColumns(), false);
      String orderByClause = this.getOrderByClause(query.getSortColumns(), query.getSelectColumns(), query.getDerivedTables(), caseSensitiveColumns);
      String selectClause = this.formSelectClause(query.getSelectColumns(), caseSensitiveColumns, query);
      String sqlString = this.getSQL(query, selectClause, whereClause, orderByClause);
      OUT.log(Level.FINE, "Ansi92SQLGenerator.processSelectQuery(): SQL formed is : {0}", sqlString);
      return sqlString;
   }

   protected boolean validateUnion(UnionQuery query, List selectCols) throws QueryConstructionException {
      Query leftQuery = query.getLeftQuery();
      Query rightQuery = query.getRightQuery();
      boolean leftTrue = false;
      boolean rightTrue = false;
      if (leftQuery instanceof UnionQuery) {
         leftTrue = this.validateUnion((UnionQuery)leftQuery, selectCols);
      }

      if (rightQuery instanceof UnionQuery) {
         rightTrue = this.validateUnion((UnionQuery)rightQuery, selectCols);
      }

      if (leftTrue && rightTrue) {
         return true;
      } else {
         if (leftQuery instanceof SelectQuery) {
            leftTrue = this.checkColsPresence((SelectQuery)leftQuery, selectCols);
         }

         if (rightQuery instanceof SelectQuery) {
            rightTrue = this.checkColsPresence((SelectQuery)rightQuery, selectCols);
         }

         return leftTrue && rightTrue;
      }
   }

   private boolean checkColsPresence(SelectQuery select, List selectCols) throws QueryConstructionException {
      List currentCols = select.getSelectColumns();
      if (currentCols.size() != selectCols.size()) {
         throw new QueryConstructionException(
            "No. of Columns in each SelectQueries that are part of this Union query is different. This is not supported for forming Union query"
         );
      } else {
         int selSize = selectCols.size();

         for (int i = 0; i < selSize; i++) {
            Column selectCol = (Column)selectCols.get(i);
            Column currentCol = (Column)currentCols.get(i);
            if (selectCol.getType() != currentCol.getType()) {
               return false;
            }
         }

         return selSize > 0;
      }
   }

   protected void appendNoLock(StringBuilder selectBuffer) {
   }

   protected String getSQL(SelectQuery query, String selectClause, String whereClause, String orderByClause) throws QueryConstructionException {
      StringBuilder selectBuffer = new StringBuilder(500);
      selectBuffer.append("SELECT ");
      if (query.isDistinct()) {
         selectBuffer.append("DISTINCT ");
      }

      selectBuffer.append(selectClause);
      selectBuffer.append(" FROM ");
      List tablesList = query.getTableList();
      List joins = query.getJoins();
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
            selectBuffer.append(" ");
            selectBuffer.append(groupByClause);
         }

         orderByClause = null != orderByClause ? orderByClause : this.getOrderByClause(query.getSortColumns(), query.getSelectColumns(), null, null);
         if (orderByClause != null) {
            selectBuffer.append(orderByClause);
         }

         return selectBuffer.toString();
      }
   }

   protected void validateGroupByColumns(SelectQuery sq, List grpByCols) throws QueryConstructionException {
      List selectColumns = sq.getSelectColumns();
      List groupByColumns = new ArrayList(grpByCols.size());
      int grpByColSize = grpByCols.size();

      for (int i = 0; i < grpByColSize; i++) {
         Column c = null;
         if (grpByCols.get(i) instanceof GroupByColumn) {
            c = ((GroupByColumn)grpByCols.get(i)).getGroupByColumn();
         } else if (grpByCols.get(i) instanceof Column) {
            c = (Column)grpByCols.get(i);
            if (c.getFunction() != 0) {
               throw new QueryConstructionException("Aggregate functions are not allowed in GROUP BY clause");
            }
         }

         groupByColumns.add(c);
      }

      int selColSize = selectColumns.size();

      for (int i = 0; i < selColSize; i++) {
         Column c = (Column)selectColumns.get(i);
         boolean isFunction = c.getFunction() != 0 || c instanceof Function || c instanceof Operation;
         if (c instanceof CaseExpression) {
            CaseExpression ce = (CaseExpression)c;
            List<CaseExpression.WhenExpr> we = ce.getWhenExpressions();
            isFunction = we.stream()
               .anyMatch(
                  exp -> {
                     if (exp.getExpr() instanceof Criteria) {
                        Criteria crit = (Criteria)exp.getExpr();
                        if (crit.getColumn() != null
                           && (crit.getColumn() instanceof Function || crit.getColumn() instanceof Operation || crit.getColumn().getFunction() != 0)) {
                           return true;
                        }
                     }

                     if (exp.getValue() instanceof Column) {
                        Column critVal = (Column)exp.getValue();
                        if (critVal instanceof Function || critVal instanceof Operation || critVal.getFunction() != 0) {
                           return true;
                        }
                     }

                     return false;
                  }
               );
         }

         if (AppResources.ONLY_FULL_GROUPBY_IN_SELECT && !groupByColumns.contains(c) && !isFunction) {
            throw new QueryConstructionException("column [" + c + "] must appear in the GROUP BY clause or be used in an aggregate function", 51);
         }
      }
   }

   protected String getJoinString(Join join) {
      return join.getJoinType() == 1 ? " LEFT JOIN " : " INNER JOIN ";
   }

   protected String formIndexHintSQL(Table table, List<IndexHintClause> indexHintList) throws QueryConstructionException {
      return null;
   }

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
   public String formJoinString(List joins, List<Table> derivedTableList) throws QueryConstructionException {
      return this.formJoinString(joins, derivedTableList, null);
   }

   protected String getJoinReferencedTableString(Join join) throws QueryConstructionException {
      return this.getJoinReferencedTableString(join, null);
   }

   /** @deprecated */
   protected String getJoinReferencedTableString(Join join, Map<Table, List<IndexHintClause>> indexHintMap) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder(300);
      Table referencedTable = join.getReferencedTable();
      if (referencedTable instanceof DerivedTable) {
         DerivedTable derivedTable = (DerivedTable)referencedTable;
         buffer.append("(");
         String subQuery = this.getSQLForSelect(derivedTable.getSubQuery());
         buffer.append(subQuery);
         buffer.append(") ");
      }

      String referencedTableName = referencedTable instanceof ArchiveTable
         ? ((ArchiveTable)referencedTable).getArchiveTableName()
         : join.getReferencedTableName();
      String referencedTableAlias = referencedTable instanceof ArchiveTable
         ? ((ArchiveTable)referencedTable).getArchiveTableAlias()
         : join.getReferencedTableAlias();
      buffer.append(this.getDBSpecificTableName(referencedTableName));
      if (referencedTableAlias != null && !referencedTableName.equals(referencedTableAlias)) {
         buffer.append(" ");
         buffer.append(this.getDBSpecificTableName(referencedTableAlias));
      }

      if (indexHintMap != null) {
         String indexHintSQL = this.formIndexHintSQL(referencedTable, indexHintMap.get(referencedTable));
         if (indexHintSQL != null) {
            buffer.append(indexHintSQL);
         }
      }

      return buffer.toString();
   }

   protected String getJoinCriteriaString(Join join, List<Table> derivedTableList) throws QueryConstructionException {
      return this.getJoinCriteriaString(join, null, derivedTableList);
   }

   protected String getJoinCriteriaString(Join join, String actualBaseTableName, List<Table> derivedTableList) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder(300);
      List<Table> tableList = new ArrayList<>();
      if (derivedTableList != null) {
         tableList.addAll(derivedTableList);
      }

      Table baseTable = join.getBaseTable();
      String baseTableName = baseTable instanceof ArchiveTable ? ((ArchiveTable)baseTable).getArchiveTableName() : join.getBaseTableName();
      String baseTableNameAlias = baseTable instanceof ArchiveTable ? ((ArchiveTable)baseTable).getArchiveTableAlias() : join.getBaseTableAlias();
      if (actualBaseTableName != null && actualBaseTableName.equals(baseTableNameAlias)) {
         baseTableName = baseTable instanceof ArchiveTable ? ((ArchiveTable)baseTable).getInvisibleTableName() : join.getBaseTableName();
         baseTableNameAlias = baseTable instanceof ArchiveTable ? ((ArchiveTable)baseTable).getInvisibleTableAlias() : join.getBaseTableAlias();
      }

      Table referencedTable = join.getReferencedTable();
      String referencedTableName = referencedTable instanceof ArchiveTable
         ? ((ArchiveTable)referencedTable).getArchiveTableName()
         : join.getReferencedTableName();
      String referencedTableAlias = referencedTable instanceof ArchiveTable
         ? ((ArchiveTable)referencedTable).getArchiveTableAlias()
         : join.getReferencedTableAlias();
      if (baseTable != null) {
         boolean toAdd = true;

         for (Table table : tableList) {
            if (table.getTableAlias().equals(baseTableNameAlias)) {
               toAdd = false;
            }
         }

         if (toAdd) {
            tableList.add(baseTable);
         }
      }

      if (referencedTable != null) {
         boolean toAdd = true;

         for (Table tablex : tableList) {
            if (tablex.getTableAlias().equals(referencedTableAlias)) {
               toAdd = false;
            }
         }

         if (toAdd) {
            tableList.add(referencedTable);
         }
      }

      if (join.getCriteria() == null) {
         for (int j = 0; j < join.getNumberOfColumns(); j++) {
            if (j != 0) {
               buffer.append(" AND ");
            }

            Column baseTableColumn = new Column(baseTableNameAlias, join.getBaseTableColumn(j));
            if (!(baseTable instanceof ArchiveTable)) {
               QueryUtil.setType(baseTableName, baseTableColumn, tableList);
            }

            this.processColumn(baseTableColumn, buffer, true, derivedTableList, Ansi92SQLGenerator.Clause.JOIN);
            buffer.append("=");
            Column referencedTableColumn = new Column(referencedTableAlias, join.getReferencedTableColumn(j));
            if (!(baseTable instanceof ArchiveTable)) {
               QueryUtil.setType(referencedTableName, referencedTableColumn, tableList);
            }

            this.processColumn(referencedTableColumn, buffer, true, derivedTableList, Ansi92SQLGenerator.Clause.JOIN);
         }
      } else {
         buffer.append(this.formWhereClause(join.getCriteria(), false, derivedTableList));
      }

      return buffer.toString();
   }

   public String formJoinString(List joins) throws QueryConstructionException {
      return this.formJoinString(joins, null);
   }

   @Override
   public String formGroupByString(String[] columns, Criteria havingcriteria) throws QueryConstructionException {
      if (columns != null && columns.length != 0) {
         StringBuilder buff = new StringBuilder(100);
         buff.append("GROUP BY ");

         for (int i = 0; i < columns.length; i++) {
            buff.append(columns[i]);
            if (i + 1 < columns.length) {
               buff.append(",");
            }
         }

         if (havingcriteria != null) {
            buff.append(" HAVING ");
            buff.append(this.formWhereClause(havingcriteria, true, null));
         }

         return buff.toString();
      } else {
         OUT.warning("Columns should not be empty in GroupByClause.");
         return null;
      }
   }

   @Override
   public String formOrderByString(String[] columns, boolean[] orders) throws QueryConstructionException {
      if (columns != null && columns.length != 0) {
         if (columns.length != orders.length) {
            OUT.warning("Columns and orders length should be equal in OrderByClause");
            return null;
         } else {
            StringBuilder buff = new StringBuilder(100);
            buff.append("ORDER BY ");

            for (int i = 0; i < columns.length; i++) {
               String colName = columns[i];
               int colPos = -1;

               try {
                  colPos = Integer.parseInt(colName);
               } catch (NumberFormatException var8) {
                  OUT.log(Level.FINEST, "column name is passed.Do nothing");
               }

               colName = colPos > 0 ? colName : this.getDBSpecificColumnName(colName);
               buff.append(colName);
               if (!orders[i]) {
                  buff.append(" DESC");
               }

               if (i + 1 < columns.length) {
                  buff.append(",");
               }
            }

            return buff.toString();
         }
      } else {
         OUT.warning("Columns should not be empty in OrderByClause");
         return null;
      }
   }

   protected String getWhereClause(String whereClause, List allTables, List joins) throws QueryConstructionException {
      return whereClause;
   }

   protected String getGroupByClause(List groupByColumns) throws QueryConstructionException {
      return this.getGroupByClause(groupByColumns, null, null);
   }

   protected String getGroupByClause(List groupByColumns, List<Table> derivedTableList, List selectColumns) throws QueryConstructionException {
      if (groupByColumns != null && groupByColumns.size() != 0) {
         StringBuilder groupByBuffer = new StringBuilder(100);
         groupByBuffer.append(" GROUP BY ");

         for (int i = 0; i < groupByColumns.size(); i++) {
            if (groupByColumns.get(i) instanceof GroupByColumn) {
               GroupByColumn gbc = (GroupByColumn)groupByColumns.get(i);
               Column column = gbc.getGroupByColumn();
               boolean casesensitive = gbc.isCaseSensitive();
               this.processGroupByColumns(gbc, column, groupByBuffer, casesensitive, derivedTableList, Ansi92SQLGenerator.Clause.GROUPBY, selectColumns);
            } else if (groupByColumns.get(i) instanceof Column) {
               Column column = (Column)groupByColumns.get(i);
               this.processColumn(column, groupByBuffer, true, derivedTableList, Ansi92SQLGenerator.Clause.GROUPBY);
            }

            if (i + 1 < groupByColumns.size()) {
               groupByBuffer.append(',');
            }
         }

         return groupByBuffer.toString();
      } else {
         return null;
      }
   }

   private void processGroupByColumns(
      GroupByColumn gbc,
      Column column,
      StringBuilder strbuff,
      boolean casesensitive,
      List<Table> derivedTableList,
      Ansi92SQLGenerator.Clause clause,
      List selectColumns
   ) throws QueryConstructionException {
      if (AppResources.USE_COLALIAS_IN_GROUP_BY) {
         if (column instanceof Function) {
            Function f = (Function)column;
            if (f.getColumnAlias() != null && selectColumns.contains(column)) {
               strbuff.append(this.getDBSpecificColumnAlias(f.getColumnAlias()));
            } else {
               this.processColumn(column, strbuff, casesensitive, derivedTableList, Ansi92SQLGenerator.Clause.GROUPBY);
            }
         } else if (column instanceof Operation) {
            Operation op = (Operation)column;
            if (op.getColumnAlias() != null && selectColumns.contains(column)) {
               strbuff.append(this.getDBSpecificColumnAlias(op.getColumnAlias()));
            } else {
               this.processColumn(column, strbuff, casesensitive, derivedTableList, Ansi92SQLGenerator.Clause.GROUPBY);
            }
         } else {
            this.processColumn(column, strbuff, casesensitive, derivedTableList, Ansi92SQLGenerator.Clause.GROUPBY);
         }
      } else {
         this.processColumn(column, strbuff, casesensitive, derivedTableList, Ansi92SQLGenerator.Clause.GROUPBY);
      }

      if (!gbc.isAscending()) {
         strbuff.append(" DESC");
      }
   }

   protected String getGroupByClause(GroupByClause groupByClause) throws QueryConstructionException {
      return this.getGroupByClause(groupByClause, null);
   }

   @Override
   public String getGroupByClause(GroupByClause groupByClause, List<Table> derivedTableList) throws QueryConstructionException {
      return this.getGroupByClause(groupByClause, derivedTableList, null);
   }

   protected String getGroupByClause(GroupByClause groupByClause, List<Table> derivedTableList, List selectColumns) throws QueryConstructionException {
      if (groupByClause == null) {
         return null;
      } else {
         List groupByColumns = groupByClause.getGroupByColumns();
         if (groupByColumns.isEmpty()) {
            return null;
         } else {
            StringBuilder buff = new StringBuilder(100);
            buff.append("GROUP BY ");
            int noOfGroupByColumns = groupByColumns.size();

            for (int i = 0; i < noOfGroupByColumns; i++) {
               if (groupByColumns.get(i) instanceof GroupByColumn) {
                  GroupByColumn gbc = (GroupByColumn)groupByColumns.get(i);
                  Column column = gbc.getGroupByColumn();
                  boolean casesensitive = gbc.isCaseSensitive();
                  this.processGroupByColumns(gbc, column, buff, casesensitive, derivedTableList, Ansi92SQLGenerator.Clause.GROUPBY, selectColumns);
               } else if (groupByColumns.get(i) instanceof Column) {
                  Column column = (Column)groupByColumns.get(i);
                  this.processColumn(column, buff, true, derivedTableList, Ansi92SQLGenerator.Clause.GROUPBY);
               }

               if (i + 1 < noOfGroupByColumns) {
                  buff.append(',');
               }
            }

            Criteria criteriaForHavingClause = groupByClause.getCriteriaForHavingClause();
            if (criteriaForHavingClause != null) {
               buff.append(" HAVING ");
               buff.append(this.formWhereClause(criteriaForHavingClause, true, derivedTableList, selectColumns));
            }

            return buff.toString();
         }
      }
   }

   protected void processSortColumn(SortColumn sortColumn, StringBuilder buffer, List selectColumns, List<SortColumn> sortColumns, List<Table> derivedTableList) throws QueryConstructionException {
      this.processSortColumn(sortColumn, buffer, selectColumns, derivedTableList);
   }

   protected void processSortColumn(SortColumn sortColumn, StringBuilder buffer, List selectColumns, List<Table> derivedTableList) throws QueryConstructionException {
      int sortColIdx = selectColumns.indexOf(sortColumn.getColumn());
      sortColIdx = sortColIdx != -1 ? sortColIdx + 1 : sortColIdx;
      if (sortColIdx == -1) {
         StringBuilder newBuffer = new StringBuilder();
         if (sortColumn.getColumn() instanceof Function) {
            this.noAppendForVarchar = Boolean.TRUE;
         }

         this.processColumn(sortColumn.getColumn(), newBuffer, sortColumn.isCaseSensitive(), derivedTableList, Ansi92SQLGenerator.Clause.ORDERBY);
         buffer.append(" ").append(newBuffer.toString());
      } else {
         buffer.append(sortColIdx);
      }
   }

   protected String getOrderByClause(List sortColumns, List selectColumns, List<Table> derivedTableList, List<Column> isCaseSensitive) throws QueryConstructionException {
      if (sortColumns.isEmpty()) {
         return null;
      } else {
         StringBuilder orderByBuffer = new StringBuilder(100);
         int sortColsSize = sortColumns.size();

         for (int i = 0; i < sortColsSize; i++) {
            StringBuilder sortColBuffer = new StringBuilder();
            SortColumn sortCol = (SortColumn)sortColumns.get(i);
            if (sortCol.isCaseSensitive()) {
               isCaseSensitive.add(sortCol.getColumn());
            }

            if (sortCol == SortColumn.NULL_COLUMN) {
               OUT.log(Level.WARNING, "ORDER BY NULL is not supported in postgres/mssql DBs hence ignored");
            } else {
               this.processSortColumn(sortCol, sortColBuffer, selectColumns, sortColumns, derivedTableList);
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

         if (orderByBuffer.length() > 0) {
            orderByBuffer = new StringBuilder(" ORDER BY ").append((CharSequence)orderByBuffer);
            return orderByBuffer.toString();
         } else {
            return null;
         }
      }
   }

   protected void processSortColumnForNullsOrder(boolean isAscending, Boolean isNullsFirst, String colName, StringBuilder sortColBuffer) {
   }

   protected StringBuilder appendNulls(Column column, List<Table> derivedTableList, StringBuilder orderByBuffer, String nullsSortOrder) throws QueryConstructionException {
      return orderByBuffer;
   }

   protected boolean isNumeric(Object value) {
      return value instanceof Number;
   }

   protected boolean isNumeric(int type) {
      return type == 12 || type == 1 ? false : type == 4 || type == -5 || type == 6 || type == 8 || type == 2 || type == 3 || type == -6;
   }

   @Override
   public String formWhereClause(Criteria criteria) throws QueryConstructionException {
      if (criteria == null) {
         throw new QueryConstructionException("Criteria object is null");
      } else {
         return this.formWhereClause(criteria, false, null);
      }
   }

   protected String formWhereClause(Criteria criteria, boolean groupByCriteria) throws QueryConstructionException {
      return this.formWhereClause(criteria, groupByCriteria, new ArrayList(1), null, null, false);
   }

   protected String formWhereClause(Criteria criteria, boolean groupByCriteria, List<Table> derivedTableList) throws QueryConstructionException {
      return this.formWhereClause(criteria, groupByCriteria, new ArrayList(1), derivedTableList, null, false);
   }

   private String formWhereClause(Criteria criteria, boolean groupByCriteria, List<Table> derivedTableList, List selectColumns) throws QueryConstructionException {
      return this.formWhereClause(criteria, groupByCriteria, null, derivedTableList, selectColumns, false);
   }

   protected String formWhereClause(
      Criteria criteria, boolean groupByCriteria, List caseSensitiveColumns, List<Table> derivedTableList, List selectColumns, boolean fromCaseExpression
   ) throws QueryConstructionException {
      if (criteria == null) {
         return null;
      } else {
         StringBuilder whereBuffer = new StringBuilder(200);
         this.formWhereClause(criteria, whereBuffer, groupByCriteria, caseSensitiveColumns, derivedTableList, selectColumns, fromCaseExpression);
         String whereClauseStr = String.valueOf(whereBuffer);
         return !whereClauseStr.equals("") && !whereClauseStr.equals("()") ? " ( " + whereClauseStr + " ) " : null;
      }
   }

   private void formWhereClause(
      Criteria criteria,
      StringBuilder whereBuffer,
      boolean groupByCriteria,
      List<String> caseSensitiveColumns,
      List<Table> derivedTableList,
      List selectColumns,
      boolean fromCaseExpression
   ) throws QueryConstructionException {
      OUT.log(Level.FINE, "<ENTER>: Criteria={0}", criteria);
      if (criteria.isNegate()) {
         whereBuffer.append("not ( ");
      }

      Criteria leftCriteria = criteria.getLeftCriteria();
      Criteria rightCriteria = criteria.getRightCriteria();
      if (leftCriteria == null || rightCriteria == null) {
         Column column = criteria.getColumn();
         if (!(criteria.getValue() instanceof QueryConstants.PreparedStmtConstRepr)
            && column.getDataType() != null
            && DataTypeManager.isDataTypeSupported(column.getDataType())
            && DataTypeManager.getDataType(column.getDataType()).getMeta() != null) {
            try {
               DataTypeManager.getDataType(column.getDataType())
                  .getMeta()
                  .validateCriteriaInput(column, criteria.getValue(), criteria.getComparator(), criteria.isCaseSensitive());
            } catch (Exception var15) {
               throw new QueryConstructionException("Exception while validating criteria input: " + var15);
            }
         }

         int comparator = criteria.getComparator();
         String lhString = null;
         if (!groupByCriteria) {
            if (!fromCaseExpression && !(column instanceof LocaleColumn) && column.getColumn() != null) {
               throw new QueryConstructionException("Cannot have aggregate columns in WHERE and JOIN clause :: " + column);
            }

            lhString = this.lhsOfCriterion(column, criteria.isCaseSensitive(), comparator, derivedTableList);
         } else {
            if (column.getColumn() == null) {
               OUT.log(Level.WARNING, "Criter8ia based on Non-Aggregate Columns should be avoided in GroupByHaving Clause");
            }

            lhString = this.lhsOfCriterion_ForAggrColumn(column, derivedTableList, criteria.isCaseSensitive(), selectColumns, comparator);
         }

         if (criteria.getValue() == null || !criteria.getValue().getClass().isArray() || comparator != 2 && comparator != 3) {
            String rhString = this.rhsOfCriterion(column, comparator, criteria.getValue(), criteria.isCaseSensitive(), lhString, derivedTableList);
            this.modifyAndFormCriteria(column, whereBuffer, lhString, rhString, criteria.getValue(), criteria.isCaseSensitive(), comparator);
         } else {
            int type = column.getType();
            String mixed = this.expandMultiValuesForLike(column, type, comparator, criteria.getValue(), criteria.isCaseSensitive(), lhString, derivedTableList);
            whereBuffer.append(mixed);
         }
      } else if (leftCriteria != null) {
         whereBuffer.append("( ");
         this.formWhereClause(leftCriteria, whereBuffer, groupByCriteria, caseSensitiveColumns, derivedTableList, selectColumns, fromCaseExpression);
         whereBuffer.append(" )");
      }

      if (rightCriteria != null) {
         whereBuffer.append(criteria.getOperator());
         whereBuffer.append("( ");
         this.formWhereClause(rightCriteria, whereBuffer, groupByCriteria, caseSensitiveColumns, derivedTableList, selectColumns, fromCaseExpression);
         whereBuffer.append(" )");
      }

      if (criteria.isNegate()) {
         whereBuffer.append(" )");
      }
   }

   protected void modifyAndFormCriteria(
      Column column, StringBuilder whereBuffer, String lhString, String rhString, Object value, boolean isCaseSensitive, int comparator
   ) throws QueryConstructionException {
      String comparatorString = this.getComparatorString(column, comparator, isCaseSensitive, column.getDataType());
      if (comparator == 24 || comparator == 25) {
         whereBuffer.append(comparatorString);
      }

      whereBuffer.append(lhString);
      if (!rhString.trim().equals("IS NULL") && !rhString.trim().equals("IS NOT NULL") && comparator != 24 && comparator != 25) {
         whereBuffer.append(comparatorString);
         if (column.getType() != 16 && (comparator == 22 || comparator == 23)) {
            rhString = "0";
         }
      }

      whereBuffer.append(rhString);
   }

   protected boolean isCharType(int type) {
      return type == 1 || type == -16 || type == -1 || type == -15 || type == -9 || type == 12;
   }

   protected String expandMultiValuesForLike(
      Column column, int type, int comparator, Object value, boolean isCaseSensitive, String lhString, List<Table> derivedTableList
   ) throws QueryConstructionException {
      StringBuilder valStr = new StringBuilder("");
      int len = Array.getLength(value);
      String comparatorOpr = comparator == 2 ? " OR " : " AND ";

      for (int i = 0; i < len; i++) {
         if (!(value instanceof String[]) && !(value instanceof Utf8mb4String[])) {
            throw new QueryConstructionException(
               "Criteria " + this + ". Input array \" " + value.toString() + " \" received, which cannot be used with QueryConstants LIKE/NOT_LIKE"
            );
         }

         Object Value = Array.get(value, i);
         if (i != 0) {
            valStr.append(comparatorOpr);
         }

         String val = this.rhsOfCriterion(column, comparator, Value, isCaseSensitive, lhString, derivedTableList);
         this.modifyAndFormCriteria(column, valStr, lhString, val, Value, isCaseSensitive, comparator);
      }

      return valStr.toString();
   }

   @Override
   public String formSelectClause(List columnsList) throws QueryConstructionException {
      return this.formSelectClause(columnsList, new ArrayList(1), null);
   }

   protected String formSelectClause(List columnsList, List caseSensitiveColumns, SelectQuery sq) throws QueryConstructionException {
      if (columnsList != null && !columnsList.isEmpty()) {
         StringBuilder selectClause = new StringBuilder(250);
         int columnsLength = columnsList.size();

         for (int i = 0; i < columnsLength; i++) {
            Column column = (Column)columnsList.get(i);
            StringBuilder colBuffer = new StringBuilder(40);
            this.processColumn(
               column,
               colBuffer,
               caseSensitiveColumns.contains(column),
               sq == null ? null : sq.getDerivedTables(),
               sq != null && ((SelectQueryImpl)sq).isSubQuery() ? Ansi92SQLGenerator.Clause.WHERE : Ansi92SQLGenerator.Clause.SELECT
            );
            selectClause.append(colBuffer.toString());
            this.getAliasedColumn(sq, column, selectClause);
            if (i + 1 < columnsLength) {
               selectClause.append(", ");
            }
         }

         return selectClause.toString();
      } else {
         throw new QueryConstructionException("Select columns not given");
      }
   }

   protected void getAliasedColumn(Column column, StringBuilder buffer) throws QueryConstructionException {
      this.getAliasedColumn(null, column, buffer);
   }

   protected void getAliasedColumn(SelectQuery sq, Column column, StringBuilder buffer) throws QueryConstructionException {
      String columnAlias = column.getColumnAlias();
      if (columnAlias != null) {
         this.validateColumnAlias(columnAlias);
      }

      String columnName = column.getColumnName();
      if ((columnAlias == null || columnName == null || columnName.equals(columnAlias))
         && (columnAlias == null || column.getFunction() == 0 && !(column instanceof Function) && !(column instanceof Operation))
         && !column.isEncrypted()) {
         if (column.getDefinition() != null && column.getDefinition().isDynamic() && (columnAlias == null || columnName.equals(columnAlias))) {
            buffer.append(" AS ");
            buffer.append(this.getDBSpecificColumnAlias(columnAlias));
         }
      } else {
         buffer.append(" AS ");
         buffer.append(this.getDBSpecificColumnAlias(columnAlias));
      }
   }

   private void validateColumnAlias(String columnAlias) throws QueryConstructionException {
      if (columnAlias.contains("\\")) {
         throw new QueryConstructionException("Column alias cannot have characters ::( \\ )");
      }
   }

   protected boolean isAliasedColumnOfDerivedTable(List<Table> derivedTableList, String tableAlias, String columnName) {
      Table derivedTable = this.getDerivedTable(derivedTableList, tableAlias);
      return derivedTable != null && derivedTable instanceof DerivedTable
         ? this.isAliasedColumnOfDerivedTable(((DerivedTable)derivedTable).getSubQuery(), tableAlias, columnName)
         : false;
   }

   private boolean isAliasedColumnOfDerivedTable(Query query, String tableAlias, String columnName) {
      List<Column> selectColumns = null;
      List<Table> derivedTablesList = null;
      if (query instanceof SelectQuery) {
         SelectQuery sQuery = (SelectQuery)query;
         selectColumns = sQuery.getSelectColumns();
         derivedTablesList = sQuery.getDerivedTables();
      } else if (query instanceof UnionQuery) {
         UnionQuery uQuery = (UnionQuery)query;
         selectColumns = uQuery.getSelectColumns();
         derivedTablesList = uQuery.getDerivedTables();
      }

      for (Column selectColumn : selectColumns) {
         if (selectColumn.getDefinition() == null
            || !selectColumn.getDefinition().isDynamic()
            || (selectColumn.getColumnAlias() != null || !selectColumn.getColumnName().equals(columnName))
               && (selectColumn.getColumnAlias() == null || !selectColumn.getColumnAlias().equals(columnName))) {
            if (selectColumn.getColumnName() != null
               && !selectColumn.getColumnName().equals(selectColumn.getColumnAlias())
               && selectColumn.getColumnAlias().equals(columnName)) {
               OUT.fine("isAliasedColumnOfDerivedTable returning true.");
               return true;
            }

            if (selectColumn.getColumn() != null && selectColumn.getColumnAlias() != null && selectColumn.getColumnAlias().equals(columnName)) {
               OUT.fine("isAliasedColumnOfDerivedTable returning true for DerivedTable aggregate column alias.");
               return true;
            }

            if (selectColumn.getColumnName() == null && selectColumn.getColumnAlias() != null && selectColumn.getColumnAlias().equals(columnName)) {
               OUT.fine("isAliasedColumnOfDerivedTable returning true for DerivedTable function column alias");
               return true;
            }

            if (this.isAliasedColumnOfDerivedTable(derivedTablesList, selectColumn.getTableAlias(), selectColumn.getColumnName())
               && selectColumn.getColumnAlias() != null
               && selectColumn.getColumnAlias().equals(columnName)) {
               OUT.fine("isAliasedColumnOfDerivedTable returning true for nested DerivedTable column alias.");
               return true;
            }

            if (!selectColumn.isEncrypted()
               || (selectColumn.getColumnAlias() != null || !selectColumn.getColumnName().equals(columnName))
                  && (selectColumn.getColumnAlias() == null || !selectColumn.getColumnAlias().equals(columnName))) {
               continue;
            }

            OUT.fine(
               "isAliasedColumnOfDerivedTable returning true for encrypted columns as decrypt function is applied in inner query and it has column alias with column name set"
            );
            return true;
         }

         OUT.fine("isAliasedColumnOfDerivedTable returning true for dynamic column.");
         return true;
      }

      OUT.fine("isAliasedColumnOfDerivedTable returning false ....");
      return false;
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

   protected String getDBSpecificColumnAlias(String columnAlias) {
      return this.getDBSpecificColumnName(columnAlias);
   }

   protected String processSimpleColumn(Column column, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      String tableName = column.getTableAlias();
      String columnName = column.getColumnName();
      String retStr = null;
      if (tableName != null) {
         if (column.getDefinition() != null && column.getDefinition().isDynamic()) {
            retStr = this.getDCSQLGeneratorForTable(tableName)
               .getSQLForCast(
                  this.getDBSpecificTableName(tableName) + "." + this.getDCSQLGeneratorForTable(tableName).getDCSpecificColumnName(columnName), column
               );
         } else {
            retStr = this.getDBSpecificTableName(tableName) + "." + this.getDBSpecificColumnName(columnName);
         }
      } else if (column.getDefinition() != null && column.getDefinition().isDynamic()) {
         retStr = this.getDCSQLGeneratorForTable(column.getDefinition().getTableName())
            .getSQLForCast(this.getDCSQLGeneratorForTable(column.getDefinition().getTableName()).getDCSpecificColumnName(columnName), column);
      } else {
         retStr = this.getDBSpecificColumnName(columnName);
      }

      return this.getDBSpecificDecryptionString(column, retStr);
   }

   protected String processSimpleColumn(Column column, boolean caseSensitive, List<Table> derivedTableList, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      int type = column.getType();
      String retVal = null;
      String tableName = column.getTableAlias();
      String columnName = column.getColumnName();
      if (tableName != null) {
         if (column.getDefinition() != null && column.getDefinition().isDynamic()) {
            if (column.getDefinition().getTableName().equals(tableName)) {
               retVal = this.getDCSQLGeneratorForTable(tableName)
                  .getSQLForCast(
                     this.getDBSpecificTableName(tableName) + "." + this.getDCSQLGeneratorForTable(tableName).getDCSpecificColumnName(columnName), column
                  );
            } else {
               retVal = this.getDCSQLGeneratorForTable(column.getDefinition().getTableName())
                  .getSQLForCast(
                     this.getDBSpecificTableName(tableName)
                        + "."
                        + this.getDCSQLGeneratorForTable(column.getDefinition().getTableName()).getDCSpecificColumnName(columnName),
                     column
                  );
            }
         } else {
            retVal = this.getDBSpecificTableName(tableName) + "." + this.getDBSpecificColumnName(columnName);
         }
      } else if (column.getDefinition() != null && column.getDefinition().isDynamic()) {
         retVal = this.getDCSQLGeneratorForTable(column.getDefinition().getTableName())
            .getSQLForCast(this.getDCSQLGeneratorForTable(column.getDefinition().getTableName()).getDCSpecificColumnName(columnName), column);
      } else {
         retVal = this.getDBSpecificColumnName(columnName);
      }

      retVal = this.getDBSpecificDecryptionString(column, retVal);
      return column.getDataType() != null
         ? this.handleCaseSensitive(retVal, caseSensitive, column.getDataType(), column.isEncrypted(), columnBelongsToClause)
         : this.handleCaseSensitive(retVal, caseSensitive, type, column.isEncrypted(), columnBelongsToClause);
   }

   protected String handleCaseSensitive(String retVal, boolean isCaseSensitive, int type, boolean isEncrypted, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      if (DataTypeUtil.isUDT(type)) {
         return DataTypeManager.getDataTypeDefinition(type)
            .getDTSQLGenerator(this.getDBType())
            .handleCaseSensitive(retVal, isCaseSensitive, isEncrypted, columnBelongsToClause);
      } else {
         return isCaseSensitive || type != 12 && type != 1 ? retVal : "UPPER(" + retVal + ")";
      }
   }

   protected String handleCaseSensitive(
      String retVal, boolean isCaseSensitive, String dataType, boolean isEncrypted, Ansi92SQLGenerator.Clause columnBelongsToClause
   ) {
      return DataTypeUtil.isUDT(dataType)
         ? DataTypeManager.getDataTypeDefinition(dataType)
            .getDTSQLGenerator(this.getDBType())
            .handleCaseSensitive(retVal, isCaseSensitive, isEncrypted, columnBelongsToClause)
         : this.handleCaseSensitive(retVal, isCaseSensitive, MetaDataUtil.getJavaSQLType(dataType), isEncrypted, columnBelongsToClause);
   }

   protected void processColumn(Column column, StringBuilder columnBuffer, List<Table> derivedTableList, Ansi92SQLGenerator.Clause columnBelongsToClause) throws QueryConstructionException {
      this.processColumn(column, columnBuffer, true, derivedTableList, columnBelongsToClause);
   }

   protected void processColumn(
      Column column, StringBuilder columnBuffer, boolean caseSensitive, List<Table> derivedTableList, Ansi92SQLGenerator.Clause columnBelongsToClause
   ) throws QueryConstructionException {
      this.processColumn(column, columnBuffer, caseSensitive, derivedTableList, columnBelongsToClause, false);
   }

   protected void processColumn(
      Column column,
      StringBuilder columnBuffer,
      boolean caseSensitive,
      List<Table> derivedTableList,
      Ansi92SQLGenerator.Clause columnBelongsToClause,
      Boolean isSubQueryAliasNotNeeded
   ) throws QueryConstructionException {
      if (column != null) {
         if (column instanceof DerivedColumn) {
            if (columnBelongsToClause != null
               && (columnBelongsToClause.equals(Ansi92SQLGenerator.Clause.GROUPBY) || columnBelongsToClause.equals(Ansi92SQLGenerator.Clause.WHERE))) {
               isSubQueryAliasNotNeeded = true;
            }

            DerivedColumn dc = (DerivedColumn)column;
            Query subQuery = dc.getSubQuery();
            columnBuffer.append("( ");
            ((SelectQueryImpl)subQuery).markAsSubQuery();
            String queryStr = this.getSQLForSelect(subQuery);
            ((SelectQueryImpl)subQuery).clearSubQueryFlag();
            columnBuffer.append(queryStr);
            columnBuffer.append(") ");
            if (!isSubQueryAliasNotNeeded) {
               columnBuffer.append(this.getDBSpecificColumnName(dc.getColumnName()));
               columnBuffer.append(" ");
            }
         } else if (column instanceof CaseExpression) {
            this.processCaseExpression((CaseExpression)column, columnBuffer);
         } else if (column instanceof Function) {
            this.processFunction((Function)column, columnBuffer, caseSensitive, false);
         } else if (column instanceof Operation) {
            this.processOperation((Operation)column, columnBuffer);
         } else {
            Column subColumn = column.getColumn();
            if (subColumn != null && !(column instanceof LocaleColumn)) {
               this.processColumn(subColumn, columnBuffer, caseSensitive, derivedTableList, columnBelongsToClause);
            } else {
               columnBuffer.append(this.processSimpleColumn(column, caseSensitive, derivedTableList, columnBelongsToClause));
            }

            int function = column.getFunction();
            if (function != 0 && function == 1) {
               columnBuffer.insert(0, "DISTINCT(");
               columnBuffer.append(")");
            } else if (function != 0 && function == 2) {
               columnBuffer.insert(0, "COUNT(");
               columnBuffer.append(")");
            } else if (function != 0 && function == 3) {
               columnBuffer.insert(0, "MIN(");
               columnBuffer.append(")");
            } else if (function != 0 && function == 4) {
               columnBuffer.insert(0, "MAX(");
               columnBuffer.append(")");
            } else if (function != 0 && function == 5) {
               columnBuffer.insert(0, "SUM(");
               columnBuffer.append(")");
            } else if (function != 0 && function == 6) {
               columnBuffer.insert(0, "AVG(");
               columnBuffer.append(")");
            }
         }
      }
   }

   protected String getStringForOperation(Operation.operationType operType) {
      if (operType == Operation.operationType.ADD) {
         return " + ";
      } else if (operType == Operation.operationType.SUBTRACT) {
         return " - ";
      } else if (operType == Operation.operationType.MULTIPLY) {
         return " * ";
      } else {
         return operType == Operation.operationType.DIVIDE ? " / " : " % ";
      }
   }

   protected void processOperation(Operation column, StringBuilder sb) throws QueryConstructionException {
      this.processOperation(column, sb, true);
   }

   protected void processOperation(Operation operation, StringBuilder sb, boolean caseSensitive) throws QueryConstructionException {
      if (!operation.isArgument() && operation.getType() == 1111) {
         throw new QueryConstructionException("Type must be set for the Expression columns and not set for this expression :: [" + operation + "]");
      } else {
         Object lhsArg = operation.getLHSArgument();
         Object rhsArg = operation.getRHSArgument();
         sb.append("(");
         StringBuilder lhs = new StringBuilder();
         StringBuilder rhs = new StringBuilder();
         this.processArgument(lhs, lhsArg, caseSensitive);
         sb.append((CharSequence)lhs);
         sb.append(this.getStringForOperation(operation.getOperation()));
         this.processArgument(rhs, rhsArg, caseSensitive);
         sb.append((CharSequence)rhs);
         sb.append(")");
      }
   }

   protected void processFunction(Function column, StringBuilder sb) throws QueryConstructionException {
      this.processFunction(column, sb, true, false);
   }

   protected void processFunction(Function function, StringBuilder sb, boolean caseSensitive, boolean isForPreparedStatement) throws QueryConstructionException {
      String functionName = function.getFunctionName();
      Object[] args = function.getFunctionArguments();
      String template = this.functionTemplates.getProperty(functionName);
      String returnType = this.functionTemplates.getProperty(functionName + ".TYPE");
      if (function.getType() == 1111 && returnType != null) {
         int type = MetaDataUtil.getJavaSQLType(returnType);
         function.setType(type);
      }

      if (!function.isArgument() && function.getType() == 1111) {
         throw new QueryConstructionException("Type must be set for the Expression columns and not set for this expression :: [" + function + "]");
      } else {
         if (template == null) {
            sb.append(functionName);
            sb.append("(");

            for (int i = 0; i < args.length; i++) {
               if (i > 0) {
                  sb.append(", ");
               }

               this.processArgument(sb, args[i], caseSensitive, isForPreparedStatement);
            }

            sb.append(")");
         } else if (template.contains("(")) {
            Object[] strArgs = this.convertToStrObjectArray(args, caseSensitive, isForPreparedStatement);
            sb.append(MessageFormat.format(template, strArgs));
         } else {
            sb.append("(");
            Object[] strArgs = this.convertToStrObjectArray(args, caseSensitive, isForPreparedStatement);
            sb.append(MessageFormat.format(template, strArgs));
            sb.append(")");
         }
      }
   }

   protected Object[] convertToStrObjectArray(Object[] args, boolean caseSensitive) throws QueryConstructionException {
      return this.convertToStrObjectArray(args, caseSensitive, false);
   }

   protected Object[] convertToStrObjectArray(Object[] args, boolean caseSensitive, boolean isForPreparedStatement) throws QueryConstructionException {
      Object[] strArgs = new String[args.length];

      for (int i = 0; i < args.length; i++) {
         StringBuilder sb = new StringBuilder("");
         this.processArgument(sb, args[i], caseSensitive, isForPreparedStatement);
         strArgs[i] = sb.toString();
         this.noAppendForVarchar = Boolean.FALSE;
      }

      return strArgs;
   }

   protected void processArgument(StringBuilder sb, Object value, boolean caseSensitive) throws QueryConstructionException {
      this.processArgument(sb, value, caseSensitive, false);
   }

   protected void processArgument(StringBuilder sb, Object value, boolean caseSensitive, boolean isForPreparedStatement) throws QueryConstructionException {
      if (value instanceof Query) {
         sb.append("(");
         sb.append(this.getSQLForSelect((Query)value));
         sb.append(")");
      } else if (value instanceof Column) {
         this.processColumn((Column)value, sb, caseSensitive, null, this.noAppendForVarchar ? null : Ansi92SQLGenerator.Clause.WHERE, true);
      } else if (value instanceof Criteria) {
         this.formWhereClause((Criteria)value, sb, caseSensitive, new ArrayList<>(), null, null, false);
      } else if (isForPreparedStatement) {
         if (value instanceof Utf8mb4String) {
            sb.append(this.appendCharacterSetForValue("?", "utf8mb4"));
         } else {
            sb.append(QueryConstants.PREPARED_STMT_CONST);
         }
      } else if (value instanceof Date) {
         sb.append(this.getDateString(93, (Date)value));
      } else if (value instanceof String) {
         sb.append("'");
         sb.append(this.escapeSpecialCharacters(value.toString(), 1));
         sb.append("'");
      } else if (value instanceof Utf8mb4String) {
         sb.append(this.appendCharacterSetForValue("", "utf8mb4"));
         sb.append('\'');
         sb.append(this.escapeSpecialCharacters(value.toString(), 1));
         sb.append('\'');
      } else if (value instanceof Boolean) {
         this.appendBooleanValue(sb, value);
      } else if (value instanceof Integer || value instanceof Long || value instanceof Float || value instanceof Double || value instanceof BigDecimal) {
         sb.append("(");
         sb.append(value.toString());
         sb.append(")");
      } else if (value == null) {
         sb.append(" NULL ");
      } else if (value instanceof Function.ReservedParameter) {
         Function.ReservedParameter dfp = (Function.ReservedParameter)value;
         sb.append(dfp.getParamValue());
      } else {
         sb.append(value.toString());
      }
   }

   protected void appendBooleanValue(StringBuilder sb, Object value) {
      sb.append((Boolean)value ? "1" : "0");
   }

   protected void processCaseExpression(CaseExpression caseExp, StringBuilder columnBuffer) throws QueryConstructionException {
      if (!this.isNonNullValuePresent(caseExp)) {
         throw new IllegalArgumentException(
            "At least one of the result expressions in a CASE specification must be an expression other than the NULL constant."
         );
      } else {
         String columnName = caseExp.getColumnName();
         String tableAlias = caseExp.getTableAlias();
         columnBuffer.append("(CASE ");
         if (columnName == null) {
            throw new QueryConstructionException("Null column can not be provided for CaseExpressions");
         } else {
            if (!columnName.equals("<DUMMY_COLUMN>")) {
               if (caseExp.getCaseColumn().getDefinition() != null && caseExp.getCaseColumn().getDefinition().isDynamic()) {
                  String tableName = caseExp.getCaseColumn().getDefinition().getTableName();
                  if (tableAlias != null) {
                     columnBuffer.append(
                        this.getDCSQLGeneratorForTable(tableName)
                           .getSQLForCast(
                              this.getDBSpecificTableName(tableAlias)
                                 + "."
                                 + this.getDCSQLGeneratorForTable(tableName).getDCSpecificColumnName(tableName, columnName),
                              caseExp.getCaseColumn()
                           )
                     );
                  } else {
                     columnBuffer.append(
                        this.getDCSQLGeneratorForTable(tableName)
                           .getSQLForCast(this.getDCSQLGeneratorForTable(tableName).getDCSpecificColumnName(tableName, columnName), caseExp.getCaseColumn())
                     );
                  }
               } else {
                  if (tableAlias != null) {
                     columnBuffer.append(this.getDBSpecificTableName(tableAlias));
                     columnBuffer.append(".");
                  }

                  columnBuffer.append(this.getDBSpecificColumnName(columnName));
               }
            } else {
               Criteria expr = caseExp.getExpr();
               if (expr != null) {
                  columnBuffer.append(this.formWhereClause(expr, false, new ArrayList(1), null, null, true));
               }
            }

            for (CaseExpression.WhenExpr whenExpr : caseExp.getWhenExpressions()) {
               columnBuffer.append(" WHEN ");
               Object exprx = whenExpr.getExpr();
               if (exprx instanceof Criteria) {
                  columnBuffer.append(this.formWhereClause((Criteria)exprx, false, new ArrayList(1), null, null, true));
               } else if (exprx instanceof Column) {
                  boolean aliasNotNeeded = Boolean.FALSE;
                  if (exprx instanceof DerivedColumn) {
                     aliasNotNeeded = Boolean.TRUE;
                  }

                  Column modifiedColumn = (Column)exprx;
                  this.processColumn(modifiedColumn, columnBuffer, false, null, Ansi92SQLGenerator.Clause.WHERE, aliasNotNeeded);
               } else if (exprx instanceof String || exprx instanceof Date) {
                  columnBuffer.append("'");
                  columnBuffer.append(exprx);
                  columnBuffer.append("'");
               } else if (exprx instanceof Boolean) {
                  columnBuffer.append("'");
                  columnBuffer.append(Boolean.valueOf(exprx.toString()) ? 1 : 0);
                  columnBuffer.append("'");
               } else if (this.isNumeric(exprx)) {
                  columnBuffer.append(exprx);
               } else {
                  columnBuffer.append(exprx);
               }

               columnBuffer.append(" THEN ");
               Object value = whenExpr.getValue();
               if (value instanceof String) {
                  columnBuffer.append("'");
                  columnBuffer.append(value);
                  columnBuffer.append("'");
               } else if (value instanceof Column) {
                  boolean aliasNotNeeded = Boolean.FALSE;
                  if (value instanceof DerivedColumn) {
                     aliasNotNeeded = Boolean.TRUE;
                  }

                  Column modifiedColumn = (Column)whenExpr.getValue();
                  this.processColumn(modifiedColumn, columnBuffer, false, null, Ansi92SQLGenerator.Clause.SELECT, aliasNotNeeded);
               } else if (value instanceof Boolean) {
                  this.processCaseExpressionValue(columnBuffer, (Boolean)value);
               } else {
                  columnBuffer.append(value);
               }
            }

            Object elseVal = caseExp.getElseVal();
            if (elseVal != null) {
               columnBuffer.append(" ELSE ");
               if (elseVal instanceof String) {
                  columnBuffer.append("'");
                  columnBuffer.append(elseVal);
                  columnBuffer.append("'");
               } else if (elseVal instanceof Column) {
                  boolean aliasNotNeeded = Boolean.FALSE;
                  if (elseVal instanceof DerivedColumn) {
                     aliasNotNeeded = Boolean.TRUE;
                  }

                  Column modifiedColumn = (Column)elseVal;
                  this.processColumn(modifiedColumn, columnBuffer, false, null, Ansi92SQLGenerator.Clause.SELECT, aliasNotNeeded);
               } else if (elseVal instanceof Boolean) {
                  this.processCaseExpressionValue(columnBuffer, (Boolean)elseVal);
               } else {
                  columnBuffer.append(elseVal);
               }
            }

            columnBuffer.append(" END ");
            columnBuffer.append(") ");
         }
      }
   }

   private boolean isNonNullValuePresent(CaseExpression caseExp) {
      return caseExp.getElseVal() == null ? caseExp.getWhenExpressions().stream().anyMatch(whenExp -> {
         return whenExp.getValue() != null;
      }) : true;
   }

   protected void processCaseExpressionValue(StringBuilder columnBuffer, Boolean value) {
      columnBuffer.append(value);
   }

   protected void handleCaseSensitive(Function function, StringBuilder colBuffer, boolean caseSensitive) {
   }

   protected String lhsOfCriterion(Column column, boolean caseSensitive, int comparator, List<Table> derivedTableList) throws QueryConstructionException {
      StringBuilder colBuffer = new StringBuilder(40);
      if (column instanceof Function) {
         Function func = (Function)column;
         this.processFunction(func, colBuffer);
         this.handleCaseSensitive(func, colBuffer, caseSensitive);
      } else if (column instanceof Operation) {
         this.processOperation((Operation)column, colBuffer);
      } else if (!(column instanceof DerivedColumn) && column.getColumn() == null && !(column instanceof CaseExpression)) {
         colBuffer.append(this.processSimpleColumn(column, caseSensitive, derivedTableList, Ansi92SQLGenerator.Clause.WHERE));
      } else {
         this.processColumn(column, colBuffer, caseSensitive, derivedTableList, Ansi92SQLGenerator.Clause.WHERE, true);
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

   protected String lhsOfCriterion_ForAggrColumn(Column column, List<Table> derivedTableList, boolean caseSensitive, List selectColumns, int comparator) throws QueryConstructionException {
      StringBuilder colBuffer = new StringBuilder(40);
      if (AppResources.USE_COLALIAS_IN_GROUP_BY) {
         if (column instanceof Function) {
            Function f = (Function)column;
            if (f.getColumnAlias() != null && selectColumns.contains(column)) {
               colBuffer.append(this.getDBSpecificColumnAlias(f.getColumnAlias()));
            } else {
               this.processFunction((Function)column, colBuffer);
               this.handleCaseSensitive(f, colBuffer, caseSensitive);
            }
         } else if (column instanceof Operation) {
            Operation op = (Operation)column;
            if (op.getColumnAlias() != null && selectColumns.contains(column)) {
               colBuffer.append(this.getDBSpecificColumnAlias(op.getColumnAlias()));
            } else {
               this.processOperation((Operation)column, colBuffer);
            }
         } else {
            this.processColumn(column, colBuffer, caseSensitive, derivedTableList, Ansi92SQLGenerator.Clause.WHERE);
         }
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

   protected String rhsOfCriterion(Column column, int comparator, Object value, boolean isCaseSensitive, String lhString, List<Table> derivedTableList) throws QueryConstructionException {
      if (comparator != 24 && comparator != 25) {
         if (column.getType() == 6 && (comparator == 0 || comparator == 1)) {
            comparator = comparator == 0 ? 2 : 3;
         }

         return this.getValue(value, column, comparator, isCaseSensitive, lhString, derivedTableList, Ansi92SQLGenerator.Clause.WHERE);
      } else {
         return "";
      }
   }

   protected String getSimpleDateFormatStringFor(int type) throws QueryConstructionException {
      switch (type) {
         case 91:
            return "yyyy-MM-dd";
         case 92:
            return "HH:mm:ss";
         case 93:
            return "yyyy-MM-dd HH:mm:ss";
         default:
            throw new QueryConstructionException("Unknow type [" + type + "] received here");
      }
   }

   protected String getDateString(int type, Object value) throws QueryConstructionException {
      SimpleDateFormat sdf = null;
      if (value != null && value instanceof Date) {
         switch (type) {
            case 91:
               sdf = new SimpleDateFormat(this.getSimpleDateFormatStringFor(type));
               return sdf.format((Date)value);
            case 92:
               sdf = new SimpleDateFormat(this.getSimpleDateFormatStringFor(type));
               return sdf.format((Date)value);
            case 93:
               sdf = new SimpleDateFormat(this.getSimpleDateFormatStringFor(type));
               return sdf.format((Date)value);
         }
      } else if (value != null && value instanceof String) {
         try {
            Date date = this.getDateValueFromStr((String)value, type);
            sdf = new SimpleDateFormat(this.getSimpleDateFormatStringFor(type));
            return sdf.format(date);
         } catch (IllegalArgumentException var5) {
            throw new QueryConstructionException(
               "Improper value [" + value + "] set for " + getSQLTypeAsString(type) + " column", QueryConstructionException.getErrorCodeForType(type), var5
            );
         }
      }

      throw new QueryConstructionException(
         "Improper value [" + value + "] set for " + getSQLTypeAsString(type) + " column", QueryConstructionException.getErrorCodeForType(type)
      );
   }

   protected Date getDateValueFromStr(String value, int type) {
      switch (type) {
         case 91:
            return java.sql.Date.valueOf(value);
         case 92:
            return Time.valueOf(value);
         case 93:
            return Timestamp.valueOf(value);
         default:
            return null;
      }
   }

   protected String getValue(Object value, boolean isCaseSensitive) {
      String valueStr = "";
      if (isCaseSensitive) {
         valueStr = value.toString();
      } else {
         valueStr = value.toString().toUpperCase();
      }

      return valueStr;
   }

   protected boolean validateDateWithWildcards(int type, int comparator, String date) throws QueryConstructionException {
      Matcher matcher = DATE_PATTERN.matcher(date);
      if (!matcher.matches()) {
         throw new QueryConstructionException(
            "Improper value [" + date + "] set for " + getSQLTypeAsString(type) + " column", QueryConstructionException.getErrorCodeForType(type)
         );
      } else {
         return true;
      }
   }

   protected String appendCharacterSetForValue(String value, String characterSet) {
      return value;
   }

   protected String getValue(
      Object value,
      Column column,
      int comparator,
      boolean isCaseSensitive,
      String lhString,
      List<Table> derivedTableList,
      Ansi92SQLGenerator.Clause columnBelongsToClause
   ) throws QueryConstructionException {
      String characterSet = null;

      try {
         characterSet = MetaDataUtil.getAttribute(column.getTableAlias() + "." + column.getColumnName() + ".characterset-" + this.dbType);
      } catch (MetaDataException var18) {
         throw new QueryConstructionException("Exception while getting custome attributes", var18);
      }

      if (characterSet == null && value instanceof Utf8mb4String) {
         characterSet = "utf8mb4";
      }

      int type = column.getType();
      String valueStr = null;
      if (value == null) {
         if (comparator != 0
            && comparator != 2
            && comparator != 12
            && comparator != 10
            && comparator != 11
            && comparator != 20
            && comparator != 21
            && comparator != 22) {
            if (comparator != 1 && comparator != 3 && comparator != 13 && comparator != 23) {
               throw new QueryConstructionException(
                  "Comparator for criteria when the value is null should be any one of the following : EQUAL | NOT_EQUAL | LIKE | NOT_LIKE | CONTAINS | NOT_CONTAINS"
               );
            }

            valueStr = " IS NOT NULL";
         } else {
            valueStr = " IS NULL";
         }

         return valueStr;
      } else if (value instanceof DerivedColumn) {
         StringBuilder colBuffer = new StringBuilder();
         DerivedColumn dc = (DerivedColumn)value;
         Query subQuery = dc.getSubQuery();
         colBuffer.append("( ");
         if (isCaseSensitive) {
            ((SelectQueryImpl)subQuery).markAsSubQuery();
         }

         String queryStr = this.getSQLForSelect(subQuery);
         ((SelectQueryImpl)subQuery).clearSubQueryFlag();
         colBuffer.append(queryStr);
         colBuffer.append(") ");
         return colBuffer.toString();
      } else if (value instanceof Function) {
         StringBuilder colBuffer = new StringBuilder();
         this.processFunction((Function)value, colBuffer);
         return colBuffer.toString();
      } else if (value instanceof Operation) {
         StringBuilder colBuffer = new StringBuilder();
         this.processOperation((Operation)value, colBuffer);
         return colBuffer.toString();
      } else if (value instanceof CaseExpression) {
         StringBuilder colBuffer = new StringBuilder();
         this.processCaseExpression((CaseExpression)value, colBuffer);
         return colBuffer.toString();
      } else if (value instanceof Column) {
         String retString = this.processSimpleColumn((Column)value, isCaseSensitive, derivedTableList, columnBelongsToClause);
         return comparator != 8 && comparator != 9 ? retString : "(" + retString + ")";
      } else if (comparator != 14 && comparator != 15) {
         if (comparator != 8 && comparator != 9) {
            if (null != column.getDataType() ? DataTypeUtil.isUDT(column.getDataType()) : DataTypeUtil.isUDT(column.getType())) {
               DataTypeDefinition dtd = DataTypeManager.getDataTypeDefinition(column.getDataType());
               Object transformedVal = value;
               if (value instanceof QueryConstants.PreparedStmtConstRepr) {
                  valueStr = value.toString();
               } else {
                  try {
                     if (AppResources.TRANSFORM_UDT_CRITERIA_VALUE) {
                        ColumnDefinition cd = column.getDefinition();
                        if (cd != null) {
                           transformedVal = dtd.getDTTransformer(this.getDBType()).transform(cd.getTableName(), cd.getColumnName(), value, cd.getDataType());
                        }
                     }
                  } catch (Exception var19) {
                     throw new QueryConstructionException("Exception while transforming data.", var19);
                  }

                  valueStr = dtd.getDTSQLGenerator(this.getDBType()).getValue(transformedVal, comparator, isCaseSensitive);
                  valueStr = this.getValueString(valueStr, column, comparator, false, isCaseSensitive);
               }
            } else {
               if (!(value instanceof QueryConstants.PreparedStmtConstRepr)) {
                  valueStr = this.getValueString(value, column, comparator, false, isCaseSensitive);
               } else {
                  valueStr = value.toString();
               }

               if (type == 16 && comparator != 8 && comparator != 9) {
                  return valueStr;
               }
            }

            if (comparator == 12 || comparator == 11 || comparator == 10) {
               comparator = 2;
            }

            if (comparator == 13) {
               comparator = 3;
            }

            if (!(value instanceof QueryConstants.PreparedStmtConstRepr) && (!this.isNumeric(type) || comparator == 2 || comparator == 3)) {
               valueStr = "'" + valueStr + "'";
            }

            valueStr = this.getDBSpecificValueString(valueStr, column, type, comparator, isCaseSensitive, characterSet);
         } else {
            if (value instanceof QueryConstants.PreparedStmtConstRepr) {
               throw new QueryConstructionException("PreparedStmtConstRepr is not supported for comparator IN and NOT_IN.");
            }

            valueStr = this.getValueForIn(value, column, comparator, isCaseSensitive, lhString);
         }

         if (comparator == 2 || comparator == 3) {
            valueStr = this.appendEscapeString(valueStr, column, comparator);
         }

         return valueStr;
      } else {
         StringBuilder retString = new StringBuilder();
         Object from;
         Object to;
         if (value instanceof QueryConstants.PreparedStmtConstRepr) {
            from = value.toString();
            to = value.toString();
         } else {
            from = Array.get(value, 0);
            to = Array.get(value, 1);
         }

         String toCharacterSet = characterSet;
         String fromCharacterSet = characterSet;
         if (from instanceof DerivedColumn) {
            this.processColumn((DerivedColumn)from, retString, isCaseSensitive, derivedTableList, columnBelongsToClause);
         } else if (from instanceof Column) {
            retString.append(this.processSimpleColumn((Column)from, isCaseSensitive, null, columnBelongsToClause));
         } else {
            if (characterSet == null && from instanceof Utf8mb4String) {
               fromCharacterSet = "utf8mb4";
            }

            if (DataTypeUtil.isUDT(column.getDataType())) {
               if (value instanceof QueryConstants.PreparedStmtConstRepr) {
                  retString.append(from);
               } else {
                  DataTypeDefinition dtd = DataTypeManager.getDataTypeDefinition(column.getDataType());

                  try {
                     if (AppResources.TRANSFORM_UDT_CRITERIA_VALUE) {
                        ColumnDefinition cd = column.getDefinition();
                        if (cd != null) {
                           from = dtd.getDTTransformer(this.getDBType()).transform(cd.getTableName(), cd.getColumnName(), from, cd.getDataType());
                        }
                     }
                  } catch (Exception var21) {
                     throw new QueryConstructionException("Exception while transforming data.", var21);
                  }

                  String val = dtd.getDTSQLGenerator(this.getDBType()).getValue(from, comparator, isCaseSensitive);
                  this.warnIfQuoteBackSlashEscaped(from.toString(), val);
                  val = this.getValueString(val, column, comparator, false, isCaseSensitive);
                  if (!this.isNumeric(type)) {
                     val = "'" + val + "'";
                  }

                  val = this.getDBSpecificValueString(val, column, type, comparator, isCaseSensitive, fromCharacterSet);
                  retString.append(val);
               }
            } else {
               String valueString = from.toString();
               if (!valueString.equals("?")) {
                  valueString = this.getValueString(from, column, comparator, false, isCaseSensitive);
                  if (!this.isNumeric(type) || comparator == 2 || comparator == 3) {
                     valueString = "'" + valueString + "'";
                  }
               }

               valueString = this.getDBSpecificValueString(valueString, column, type, comparator, isCaseSensitive, fromCharacterSet);
               retString.append(valueString);
            }
         }

         retString.append(" AND ");
         if (to instanceof DerivedColumn) {
            this.processColumn((DerivedColumn)to, retString, isCaseSensitive, derivedTableList, columnBelongsToClause);
         } else if (to instanceof Column) {
            retString.append(this.processSimpleColumn((Column)to, isCaseSensitive, null, columnBelongsToClause));
         } else {
            if (characterSet == null && from instanceof Utf8mb4String) {
               toCharacterSet = "utf8mb4";
            }

            if (DataTypeUtil.isUDT(column.getDataType())) {
               if (value instanceof QueryConstants.PreparedStmtConstRepr) {
                  retString.append(to);
               } else {
                  DataTypeDefinition dtd = DataTypeManager.getDataTypeDefinition(column.getDataType());

                  try {
                     if (AppResources.TRANSFORM_UDT_CRITERIA_VALUE) {
                        ColumnDefinition cd = column.getDefinition();
                        if (cd != null) {
                           to = dtd.getDTTransformer(this.getDBType()).transform(cd.getTableName(), cd.getColumnName(), to, cd.getDataType());
                        }
                     }
                  } catch (Exception var20) {
                     throw new QueryConstructionException("Exception while transforming data.", var20);
                  }

                  String val = dtd.getDTSQLGenerator(this.getDBType()).getValue(to, comparator, isCaseSensitive);
                  this.warnIfQuoteBackSlashEscaped(to.toString(), val);
                  val = this.getValueString(val, column, comparator, false, isCaseSensitive);
                  if (!this.isNumeric(type)) {
                     val = "'" + val + "'";
                  }

                  val = this.getDBSpecificValueString(val, column, type, comparator, isCaseSensitive, toCharacterSet);
                  retString.append(val);
               }
            } else {
               String valueString = to.toString();
               if (!valueString.equals("?")) {
                  valueString = this.getValueString(to, column, comparator, false, isCaseSensitive);
                  if (!this.isNumeric(type) || comparator == 2 || comparator == 3) {
                     valueString = "'" + valueString + "'";
                  }
               }

               valueString = this.getDBSpecificValueString(valueString, column, type, comparator, isCaseSensitive, toCharacterSet);
               retString.append(valueString);
            }
         }

         OUT.fine("UUID : " + retString);
         return retString.toString();
      }
   }

   private void warnIfQuoteBackSlashEscaped(String oldValue, String newValue) {
      int numOfQuotes = 0;
      int numOfBackSlashes = 0;
      if (oldValue != null) {
         for (int i = 0; i < oldValue.length(); i++) {
            if (oldValue.charAt(i) == '\'') {
               numOfQuotes++;
            } else if (oldValue.charAt(i) == '\\') {
               numOfBackSlashes++;
            }
         }
      }

      int numOfQuotes2 = 0;
      int numOfBackSlashes2 = 0;
      if (numOfQuotes != 0 || numOfBackSlashes != 0) {
         for (int ix = 0; ix < newValue.length(); ix++) {
            if (newValue.charAt(ix) == '\'') {
               numOfQuotes2++;
            } else if (newValue.charAt(ix) == '\\') {
               numOfBackSlashes2++;
            }
         }
      }

      if (numOfQuotes > 0 && numOfQuotes == numOfQuotes2 * 2) {
         OUT.log(Level.WARNING, "Escaping quotes ' is taken care by framework. Please don't escape in any UDT classes.");
      }

      if (numOfBackSlashes > 0 && numOfBackSlashes == numOfBackSlashes2 * 2) {
         OUT.log(Level.WARNING, "Escaping backslash \\ is taken care by framework. Please don't escape in any UDT classes.");
      }
   }

   protected String escapeSquareBracket(String value) throws QueryConstructionException {
      return value;
   }

   protected String appendEscapeString(String valueStr, Column column, int comparator) {
      if (valueStr.indexOf(this.getEscapeStr()) != -1) {
         String escapeStr = this.getEscapeStringForSlash();
         if (escapeStr != null) {
            return valueStr + escapeStr;
         }
      }

      return valueStr;
   }

   protected String getEscapeStringForSlash() {
      return " ESCAPE '" + this.getEscapeStr() + "'";
   }

   protected String escapeDBWildCard(String valueStr, int type, int comparator) throws QueryConstructionException {
      if (!this.isWildCardSupportedForNumbers() && this.isNumeric(type)) {
         throw new QueryConstructionException("Wild card characters are not  allowed in numeric fields:" + valueStr);
      } else {
         valueStr = valueStr.replace(String.valueOf(this.getWildCardForString()), String.valueOf(this.getEscapeCharacter()) + this.getWildCardForString());
         return valueStr.replace(String.valueOf(this.getWildCardForChar()), String.valueOf(this.getEscapeCharacter()) + this.getWildCardForChar());
      }
   }

   protected boolean hasSpecialCharacters(String valueStr, int type) throws QueryConstructionException {
      return type != 12 && type != 1 && type != 2004 ? false : valueStr.indexOf("'") >= 0;
   }

   @Override
   public String escapeSpecialCharacters(String valueStr, int type) {
      return valueStr.replaceAll("'", "''");
   }

   protected char getEscapeCharacter() {
      return '\\';
   }

   protected String getEscapeStr() {
      return String.valueOf(this.getEscapeCharacter());
   }

   /** @deprecated */
   protected String getComparatorString(Column column, int comparator) throws QueryConstructionException {
      return this.getComparatorString(column, comparator, true);
   }

   protected String getComparatorString(Column column, int comparator, boolean isCaseSensitive) throws QueryConstructionException {
      return this.getComparatorString(column, comparator, isCaseSensitive, column.getDataType());
   }

   protected String getComparatorString(Column column, int comparator, boolean isCaseSensitive, String dataType) throws QueryConstructionException {
      int type = column.getType();
      switch (comparator) {
         case 0:
            if (type == 6) {
               return " LIKE ";
            }

            return " = ";
         case 1:
            if (type == 6) {
               return " NOT LIKE ";
            }

            return " != ";
         case 2:
         case 10:
         case 11:
         case 12:
            if (type == 16) {
               return " = ";
            }

            return " LIKE ";
         case 3:
         case 13:
            if (type == 16) {
               return " != ";
            }

            return " NOT LIKE ";
         case 4:
            return " >= ";
         case 5:
            return " > ";
         case 6:
            return " <= ";
         case 7:
            return " < ";
         case 8:
            return " IN ";
         case 9:
            return " NOT IN ";
         case 14:
            return " BETWEEN ";
         case 15:
            return " NOT BETWEEN ";
         case 16:
         case 17:
         case 18:
         case 19:
         default:
            if (DataTypeUtil.isUDT(dataType)) {
               String comparatorString = DataTypeManager.getDataTypeDefinition(dataType).getDTSQLGenerator(this.dbType).getComparatorString(comparator);
               if (comparatorString != null) {
                  return " " + comparatorString + " ";
               }

               throw new QueryConstructionException(
                  "Ansi92SQLGenerator : Invalid comparator specified, Use constants specifiedin com.adventnet.ds.query.QueryConstants"
               );
            }

            throw new QueryConstructionException(
               "Ansi92SQLGenerator : Invalid comparator specified, Use constants specifiedin com.adventnet.ds.query.QueryConstants"
            );
         case 20:
         case 21:
            return " = ";
         case 22:
            if (type == 16) {
               return " = ";
            }

            return " > ";
         case 23:
            if (type == 16) {
               return " != ";
            }

            return " = ";
         case 24:
            return " EXISTS ";
         case 25:
            return " NOT EXISTS ";
      }
   }

   private static void out(String message, int logLevel) {
      OUT.log(Level.FINE, message);
   }

   protected String getDBSpecificValueString(String valueStr, Column column, int type, int comparator, boolean isCaseSensitive, String characterSet) {
      throw new UnsupportedOperationException("This method has to be implemented database specific.");
   }

   @Override
   public String getValueString(Object value, Column column, int comparator, boolean isForPreparedStatement, boolean isCaseSensitive) throws QueryConstructionException {
      int type = column.getType();
      if (comparator != 14 && comparator != 15 && comparator != 8 && comparator != 9) {
         if (value instanceof Date && value != null) {
            return this.getDateString(type, value);
         }
      } else if (type == 91 || type == 93 || type == 92) {
         return this.getDateString(type, value);
      }

      if (type == 16) {
         return this.getValueStringForBoolean(value.toString());
      } else {
         String valueStr = this.getValue(value, isCaseSensitive);
         if (comparator != 12 && comparator != 13) {
            if (comparator != 0 && comparator != 1 && comparator != 5 && comparator != 4 && comparator != 7 && comparator != 6) {
               if (comparator == 11) {
                  if (type == 91 || type == 93 || type == 92) {
                     this.validateDateWithWildcards(type, comparator, valueStr);
                  }

                  valueStr = "*" + valueStr;
                  comparator = 2;
               } else if (comparator == 10) {
                  if (type == 91 || type == 93 || type == 92) {
                     this.validateDateWithWildcards(type, comparator, valueStr);
                  }

                  valueStr = valueStr + "*";
                  comparator = 2;
               }
            } else if ((type == 91 || type == 93 || type == 92) && (!AppResources.IGNORE_SQL_VALIDATION_ON_ZERO_DATE || !this.zeroValues.contains(valueStr))) {
               valueStr = this.getDateString(type, valueStr);
            }
         } else {
            if (type == 91 || type == 93 || type == 92) {
               this.validateDateWithWildcards(type, comparator, valueStr);
            }

            valueStr = "*" + valueStr + "*";
            comparator = 2;
         }

         if (comparator == 2 || comparator == 3) {
            boolean hasWildCard = valueStr.indexOf(stringWildCard) != -1 || valueStr.indexOf(charWildCard) != -1;
            boolean hasDBWildCard = valueStr.indexOf(String.valueOf(this.getWildCardForString())) != -1
               || valueStr.indexOf(String.valueOf(this.getWildCardForChar())) != -1;
            boolean hasSquarebracket = valueStr.indexOf(String.valueOf('[')) != -1;
            if (hasDBWildCard) {
               valueStr = this.escapeDBWildCard(valueStr, type, comparator);
            }

            if (hasWildCard) {
               valueStr = this.replaceWildCards(valueStr, type);
            }

            if (hasSquarebracket) {
               valueStr = this.escapeSquareBracket(valueStr);
            }

            if (type == 91 || type == 93 || type == 92) {
               this.validateDateWithWildcards(type, comparator, valueStr);
            }
         }

         if (!this.isNumeric(type)) {
            if (!isForPreparedStatement) {
               valueStr = valueStr.replace(String.valueOf(this.getEscapeCharacter()), this.getEscapeStr());
            }

            valueStr = this.escapeSpecialCharacters(valueStr, type);
         } else {
            String vStr = valueStr.trim();
            if (vStr.startsWith("${") && vStr.endsWith("}")) {
               if (vStr.matches(TEMPLATE_PATTERN.pattern())) {
                  return vStr;
               }

               throw new QueryConstructionException(
                  "Improper value [" + vStr + "] set for " + getSQLTypeAsString(type) + " column", QueryConstructionException.getErrorCodeForType(type)
               );
            }

            if (comparator != 2 && comparator != 3) {
               this.validateNumericString(vStr, type);
            } else {
               vStr = vStr.replaceAll("%", "");
               vStr = vStr.replaceAll("_", "");
               this.validateNumericString(vStr, type);
            }
         }

         return valueStr;
      }
   }

   protected String getValueStringForBoolean(String valueStr) throws QueryConstructionException {
      String vStr = valueStr.trim();
      if ("true".equalsIgnoreCase(vStr) || "1".equals(vStr) || "t".equalsIgnoreCase(vStr)) {
         return "1";
      } else if (!"false".equalsIgnoreCase(vStr) && !"0".equals(vStr) && !"f".equalsIgnoreCase(vStr)) {
         throw new QueryConstructionException("Improper value [" + valueStr + "] set for BOOLEAN column", 1);
      } else {
         return "0";
      }
   }

   private void validateNumericString(String vStr, int type) throws QueryConstructionException {
      try {
         switch (type) {
            case -6:
               Integer.parseInt(vStr);
               break;
            case -5:
               Long.parseLong(vStr);
            case -4:
            case -3:
            case -2:
            case -1:
            case 0:
            case 1:
            case 2:
            case 5:
            case 7:
            default:
               break;
            case 3:
               new BigDecimal(vStr);
               break;
            case 4:
               Integer.parseInt(vStr);
               break;
            case 6:
               Float.parseFloat(vStr);
               break;
            case 8:
               Double.parseDouble(vStr);
         }
      } catch (NumberFormatException var4) {
         throw new QueryConstructionException(
            "Improper value [" + vStr + "] set for " + getSQLTypeAsString(type) + " column", QueryConstructionException.getErrorCodeForType(type), var4
         );
      }
   }

   private String replaceWildCards(String valueStr, int type) throws QueryConstructionException {
      if (!this.isWildCardSupportedForNumbers() && this.isNumeric(type)) {
         throw new QueryConstructionException("Wild card characters are not  allowed in numeric fields:" + valueStr);
      } else {
         valueStr = this.replaceAll(valueStr, stringWildCard, this.getWildCardForString());
         valueStr = this.replaceAll(valueStr, charWildCard, this.getWildCardForChar());
         valueStr = valueStr.replaceAll("\\\\\\" + stringWildCard, stringWildCard);
         return valueStr.replaceAll("\\\\\\" + charWildCard, charWildCard);
      }
   }

   private String replaceAll(String value, String toBeReplaced, char replacedBy) {
      StringTokenizer tok = new StringTokenizer(value, toBeReplaced, true);
      StringBuilder buffer = new StringBuilder("");

      while (tok.hasMoreTokens()) {
         String oneStr = tok.nextToken();
         if (oneStr.endsWith("\\") && this.countTrailingRepeatedChar(oneStr, "\\") % 2 != 0) {
            if (tok.hasMoreTokens()) {
               oneStr = oneStr + tok.nextToken();
            }
         } else if (oneStr.equals(toBeReplaced)) {
            oneStr = String.valueOf(replacedBy);
         }

         buffer.append(oneStr);
      }

      return buffer.toString();
   }

   private int countTrailingRepeatedChar(String value, String s) {
      StringTokenizer stk = new StringTokenizer(value, s, true);
      int count = 0;

      while (stk.hasMoreTokens()) {
         String tok = stk.nextToken();
         if (tok.equals(s)) {
            count++;
         } else {
            count = 0;
         }
      }

      return count;
   }

   protected char getWildCardForChar() {
      return '_';
   }

   protected char getWildCardForString() {
      return '%';
   }

   protected boolean isWildCardSupportedForNumbers() {
      return true;
   }

   protected String escapeBackSlash(String value) {
      return value;
   }

   protected String getValueForIn(Object value, Column column, int comparator, boolean isCaseSensitive, String lhString) throws QueryConstructionException {
      String characterSet = null;

      try {
         characterSet = MetaDataUtil.getAttribute(column.getTableAlias() + "." + column.getColumnName() + ".characterset-" + this.dbType);
      } catch (MetaDataException var19) {
         throw new QueryConstructionException("Exception while getting custome attributes", var19);
      }

      int valLength = 0;

      try {
         valLength = Array.getLength(value);
      } catch (IllegalArgumentException var18) {
         throw new QueryConstructionException("Value for IN/NOT_IN comparator is not an array");
      }

      boolean containsNull = false;
      if (valLength > 0) {
         int type = column.getType();
         StringBuilder buff = null;
         boolean firstTime = true;

         for (int i = 0; i < valLength; i++) {
            Object currVal = Array.get(value, i);
            if (characterSet == null && currVal instanceof Utf8mb4String) {
               characterSet = "utf8mb4";
            }

            boolean treatNullStringAsNull = Boolean.valueOf(AppResources.TREAT_NULLSTRING_AS_NULL_FOR_INCRITERIA);
            if (currVal != null
               && (
                  !treatNullStringAsNull
                     || treatNullStringAsNull && currVal instanceof String && !((String)currVal).equalsIgnoreCase("null")
                     || !(currVal instanceof String)
               )) {
               if (firstTime) {
                  buff = new StringBuilder(75);
                  buff.append("(");
                  firstTime = false;
               } else {
                  buff.append(",");
               }

               if (DataTypeUtil.isUDT(column.getDataType())) {
                  DataTypeDefinition dtd = DataTypeManager.getDataTypeDefinition(column.getDataType());
                  Object transformedVal = currVal;

                  try {
                     if (AppResources.TRANSFORM_UDT_CRITERIA_VALUE) {
                        ColumnDefinition cd = column.getDefinition();
                        if (cd != null) {
                           transformedVal = dtd.getDTTransformer(this.getDBType()).transform(cd.getTableName(), cd.getColumnName(), currVal, cd.getDataType());
                        }
                     }
                  } catch (Exception var20) {
                     throw new QueryConstructionException("Exception while transforming data.", var20);
                  }

                  currVal = dtd.getDTSQLGenerator(this.getDBType()).getValue(transformedVal, comparator, isCaseSensitive);
                  this.warnIfQuoteBackSlashEscaped(transformedVal.toString(), currVal.toString());
               }

               String strValue = this.getValueString(currVal, column, comparator, false, isCaseSensitive);
               if (!this.isNumeric(type) || comparator == 2 || comparator == 3) {
                  strValue = "'" + strValue + "'";
               }

               strValue = this.getDBSpecificValueString(strValue, column, type, comparator, isCaseSensitive, characterSet);
               buff.append(strValue);
            } else {
               containsNull = true;
            }
         }

         if (buff != null) {
            buff.append(")");
         }

         if (containsNull) {
            OUT.log(
               Level.WARNING,
               "NULL value detected in the list of values for IN/NOT_IN clause for column {0} with given values {1}. Therefore, restructuring the query",
               new Object[]{column, Arrays.asList((Object[])value)}
            );
            if (buff != null) {
               switch (comparator) {
                  case 8:
                     buff.append(" OR ").append(lhString).append(" IS NULL ");
                     break;
                  case 9:
                     buff.append(" AND ").append(lhString).append(" IS NOT NULL ");
               }
            } else {
               int var23 = false;
            }
         }

         if (buff != null) {
            return buff.toString();
         }
      }

      if (!containsNull && AppResources.HANDLE_EMPTYARRAY_FOR_INCRITERIA) {
         return "(NULL)";
      } else {
         switch (comparator) {
            case 8:
               return " IS NULL ";
            case 9:
               return " IS NOT NULL ";
            default:
               return null;
         }
      }
   }

   public static String getSQLTypeAsString(int sqlTypeVal) throws IllegalArgumentException {
      switch (sqlTypeVal) {
         case -6:
         case 2:
         case 4:
         case 5:
            return "INTEGER";
         case -5:
            return "BIGINT";
         case 1:
         case 12:
            return "CHAR";
         case 3:
         case 6:
         case 7:
            return "FLOAT";
         case 8:
            return "DOUBLE";
         case 16:
            return "BOOLEAN";
         case 91:
            return "DATE";
         case 92:
            return "TIME";
         case 93:
            return "TIMESTAMP";
         case 2004:
            return "BLOB";
         default:
            throw new IllegalArgumentException("Unknown type received: " + sqlTypeVal);
      }
   }

   @Override
   public String getKey() {
      return this.encrytionKey;
   }

   @Override
   public void setKey(String key) {
      this.encrytionKey = key;
   }

   @Override
   public void fillUserDataRange(Map keyVsValues) throws QueryConstructionException {
   }

   protected boolean isWildCardSupportedComparator(int comparator) {
      return comparator == 12 || comparator == 13 || comparator == 10 || comparator == 11 || comparator == 2 || comparator == 3;
   }

   protected void appendStringForModifyColumn(TableDefinition td, StringBuilder sb, ColumnDefinition oldCD, ColumnDefinition newCD) throws QueryConstructionException {
      int startIndexOfAlter = sb.length();
      sb.append(this.getStringForModifyColumn());
      sb.append(this.getDBSpecificColumnName(newCD.getColumnName()));
      sb.append(' ');
      this.appendColumnAttributes(2, newCD, sb);
      String newDataType = newCD.getDataType();
      DataTypeDefinition dataTypeDef = DataTypeManager.getDataType(newDataType);
      if (DataTypeUtil.isUDT(newDataType)) {
         int endIndexOfAlter = sb.length();
         String alterSQL = sb.substring(startIndexOfAlter, endIndexOfAlter);
         sb.delete(startIndexOfAlter, endIndexOfAlter);
         sb.append(dataTypeDef.getDTSQLGenerator(this.getDBType()).getAlterSQLforModifyColumn(alterSQL, oldCD, newCD));
      }
   }

   protected String getStringForModifyColumn() {
      return " MODIFY ";
   }

   protected String getStringForDropColumn() {
      return " DROP COLUMN ";
   }

   protected void appendColumnAttributes(int operationType, ColumnDefinition colDef, StringBuilder buffer) throws QueryConstructionException {
      buffer.append(this.getDBDataType(colDef));
      if (colDef.getDefaultValue() != null) {
         buffer.append(" DEFAULT ");
         buffer.append(this.getDefaultValue(colDef.getDataType(), colDef.getDefaultValue(), colDef));
      }

      if (!colDef.isNullable()) {
         buffer.append(" NOT NULL");
      }

      this.handleTimeStamp(colDef, buffer);
   }

   protected void appendStringForAlterOperation(TableDefinition td, AlterOperation ao, StringBuilder buffer) throws QueryConstructionException {
      int operationType = ao.getOperationType();
      Object alterObject = ao.getAlterObject();
      switch (operationType) {
         case 1:
         case 19: {
            ColumnDefinition colDef = (ColumnDefinition)alterObject;
            buffer.append(operationType != 1 && operationType != 19 ? this.getStringForModifyColumn() : " ADD ");
            buffer.append(this.getDBSpecificColumnName(colDef.getColumnName()));
            buffer.append(" ");
            this.appendColumnAttributes(operationType, colDef, buffer);
            break;
         }
         case 2:
         case 21: {
            ColumnDefinition colDef = (ColumnDefinition)alterObject;
            ColumnDefinition oldCD = td.getColumnDefinitionByName(colDef.getColumnName());
            this.appendStringForModifyColumn(td, buffer, oldCD, colDef);
            break;
         }
         case 3:
         case 20:
            buffer.append(this.getStringForDropColumn());
            buffer.append(this.getDBSpecificColumnName((String)alterObject));
            break;
         case 4:
            UniqueKeyDefinition ukDef = (UniqueKeyDefinition)alterObject;
            buffer.append(this.getSQLForAddUniqueKey(ukDef));
            break;
         case 5:
         case 7:
            buffer.append(" DROP CONSTRAINT ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? (String)alterObject : ao.getActualConstraintName()));
            break;
         case 6:
            ForeignKeyDefinition fkDef = (ForeignKeyDefinition)alterObject;
            buffer.append(this.getSQLForAddForeignKey(fkDef));
            break;
         case 8:
         case 9:
         case 12:
         case 13:
         case 17:
         default:
            throw new QueryConstructionException("Unknown/UnImplemented Operation Type : " + operationType);
         case 10:
            IndexDefinition idxDef = (IndexDefinition)alterObject;
            buffer.append(this.getSQLForAddIndex(idxDef, ao.getTableName()));
            break;
         case 11:
            buffer.append(" DROP INDEX ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? (String)alterObject : ao.getActualConstraintName()));
            break;
         case 14:
            ForeignKeyDefinition fk = (ForeignKeyDefinition)alterObject;
            buffer.append(" DROP CONSTRAINT ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? fk.getName() : ao.getActualConstraintName()));
            buffer.append(";ALTER TABLE ");
            buffer.append(this.getDBSpecificTableName(ao.getTableName()));
            buffer.append(this.getSQLForAddForeignKey(fk));
            break;
         case 15:
            UniqueKeyDefinition uk = (UniqueKeyDefinition)alterObject;
            buffer.append(" DROP CONSTRAINT ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? uk.getName() : ao.getActualConstraintName()));
            buffer.append(";ALTER TABLE ");
            buffer.append(this.getDBSpecificTableName(ao.getTableName()));
            buffer.append(this.getSQLForAddUniqueKey(uk));
            break;
         case 16:
            IndexDefinition idx = (IndexDefinition)alterObject;
            buffer.append(" DROP INDEX ");
            buffer.append(this.getConstraintName(ao.getActualConstraintName() == null ? idx.getName() : ao.getActualConstraintName()));
            buffer.append(";ALTER TABLE ");
            buffer.append(this.getDBSpecificTableName(ao.getTableName()));
            buffer.append(this.getSQLForAddIndex(idx, ao.getTableName()));
            break;
         case 18:
            buffer.append(" SET");
            Properties tableProp = (Properties)alterObject;
            Iterator keys = tableProp.keySet().iterator();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               if (key.equals("description")) {
                  String newDesc = tableProp.getProperty(key);
                  buffer.append(" DESCRIPTION ");
                  buffer.append(newDesc.isEmpty() ? "NULL" : newDesc);
               } else if (key.equals("display-name")) {
                  String newDisplayName = tableProp.getProperty(key);
                  buffer.append(" DISPLAYNAME ");
                  buffer.append(newDisplayName);
               } else if (key.equals("createtable")) {
                  boolean createTable = Boolean.valueOf(tableProp.getProperty(key));
                  buffer.append(" CREATETABLE ");
                  buffer.append(createTable);
               } else if (key.equals("modulename")) {
                  String moduleName = tableProp.getProperty(key);
                  buffer.append(" MODULENAME ");
                  buffer.append(moduleName);
               } else if (key.equals("dc-type")) {
                  String newDcType = tableProp.getProperty(key);
                  buffer.append(" DC-TYPE ");
                  buffer.append(newDcType.isEmpty() ? "NULL" : newDcType);
               }

               if (keys.hasNext()) {
                  buffer.append(",");
               }
            }
      }
   }

   public AlterOperation getAlterOperationForRevert(AlterOperation ao) throws QueryConstructionException {
      int operationType = ao.getOperationType();
      Object alterObject = ao.getAlterObject();
      AlterOperation newAO = null;

      try {
         switch (operationType) {
            case 1:
               ColumnDefinition addColDef = (ColumnDefinition)alterObject;
               return new AlterOperation(ao.getTableName(), 3, addColDef.getColumnName());
            case 2: {
               TableDefinition td = null;

               try {
                  td = MetaDataUtil.getTableDefinitionByName(ao.getTableName());
               } catch (MetaDataException var27) {
                  throw new QueryConstructionException("Cannot able to find suitable table definition for table [" + ao.getTableName() + "]");
               }

               ColumnDefinition modColDef = (ColumnDefinition)alterObject;
               ColumnDefinition cdInMetaData = td.getColumnDefinitionByName(modColDef.getColumnName());
               return new AlterOperation(ao.getTableName(), 2, cdInMetaData);
            }
            case 3: {
               String delColName = (String)alterObject;
               ColumnDefinition cdInMetaData = MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getColumnDefinitionByName(delColName);
               return new AlterOperation(ao.getTableName(), 1, cdInMetaData);
            }
            case 4:
               UniqueKeyDefinition ukDef = (UniqueKeyDefinition)alterObject;
               return new AlterOperation(ao.getTableName(), 5, ukDef.getName());
            case 5:
               String delUKName = (String)alterObject;
               UniqueKeyDefinition ukInMetaData = MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getUniqueKeyDefinitionByName(delUKName);
               return new AlterOperation(ao.getTableName(), 4, ukInMetaData);
            case 6:
               ForeignKeyDefinition fkDef = (ForeignKeyDefinition)alterObject;
               return new AlterOperation(ao.getTableName(), 7, fkDef.getName());
            case 7:
               String delFKName = (String)alterObject;
               ForeignKeyDefinition fkInMetaData = MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getForeignKeyDefinitionByName(delFKName);
               return new AlterOperation(ao.getTableName(), 6, fkInMetaData);
            case 8:
               return ao;
            case 9:
               return new AlterOperation(ao.getTableName(), 9, MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getPrimaryKey());
            case 10:
               IndexDefinition idxDef = (IndexDefinition)alterObject;
               return new AlterOperation(ao.getTableName(), 11, idxDef.getName());
            case 11:
               String delIDXName = (String)alterObject;
               IndexDefinition idxInMetaData = MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getIndexDefinitionByName(delIDXName);
               return new AlterOperation(ao.getTableName(), 10, idxInMetaData);
            case 12:
               String[] names = (String[])alterObject;
               return new AlterOperation(ao.getTableName(), 12, new String[]{names[1], names[0]});
            case 13:
            default:
               throw new QueryConstructionException("Unknown/UnImplemented Operation Type : " + operationType);
            case 14:
               ForeignKeyDefinition fk = (ForeignKeyDefinition)alterObject;
               ForeignKeyDefinition oldFK = MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getForeignKeyDefinitionByName(fk.getName());
               return new AlterOperation(ao.getTableName(), 14, oldFK);
            case 15:
               UniqueKeyDefinition uk = (UniqueKeyDefinition)alterObject;
               UniqueKeyDefinition oldUK = MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getUniqueKeyDefinitionByName(uk.getName());
               return new AlterOperation(ao.getTableName(), 15, oldUK);
            case 16:
               IndexDefinition idx = (IndexDefinition)alterObject;
               IndexDefinition oldIdx = MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getIndexDefinitionByName(idx.getName());
               return new AlterOperation(ao.getTableName(), 16, oldIdx);
            case 17:
               PrimaryKeyDefinition oldPK = MetaDataUtil.getTableDefinitionByName(ao.getTableName()).getPrimaryKey();
               return new AlterOperation(ao.getTableName(), 17, new Object[]{((Object[])alterObject)[0], oldPK});
         }
      } catch (MetaDataException var28) {
         throw new QueryConstructionException("Exception occurred while fetching the MetaData Information for the alterOperation :: " + var28);
      }
   }

   protected void appendSeperatorForAlterOperation(StringBuilder buffer, AlterOperation prevOperation, AlterOperation currentOperation) throws QueryConstructionException {
      if (buffer.length() == 0) {
         String tableName = currentOperation.getTableName();
         buffer.append("ALTER TABLE ");
         buffer.append(this.getDBSpecificTableName(tableName));
         buffer.append(" ");
      } else {
         buffer.append(", ");
      }
   }

   @Override
   public String getSQLForDropIndex(String tableName, String indexName) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder();
      buffer.append("DROP INDEX ");
      buffer.append(this.getConstraintName(indexName));
      buffer.append(" ON ");
      buffer.append(this.getDBSpecificTableName(tableName));
      return buffer.toString();
   }

   protected String getSQLForAddForeignKey(ForeignKeyDefinition fkDef) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder();
      buffer.append(" ADD CONSTRAINT ");
      buffer.append(this.getConstraintName(fkDef.getName()));
      buffer.append(" FOREIGN KEY ");
      this.setColumnNamesFromList(fkDef.getFkColumns(), buffer, null);
      buffer.append(" REFERENCES ");
      buffer.append(this.getDBSpecificTableName(fkDef.getMasterTableName()));
      this.setColumnNamesFromList(fkDef.getFkRefColumns(), buffer, null);
      buffer.append(" ");
      buffer.append(this.getStringConstraint(fkDef.getConstraints()));
      return buffer.toString();
   }

   protected String getSQLForAddIndex(IndexDefinition idxDef, String tableName) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder();
      buffer.append(" CREATE INDEX ");
      buffer.append(this.getConstraintName(idxDef.getName()));
      buffer.append(" ON ");
      buffer.append(this.getDBSpecificTableName(tableName));
      buffer.append(" ");
      this.setColumnNamesFromList(idxDef.getColumns(), buffer, tableName);
      return buffer.toString();
   }

   protected String getSQLForAddUniqueKey(UniqueKeyDefinition ukDef) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder();
      buffer.append(" ADD CONSTRAINT ");
      buffer.append(this.getConstraintName(ukDef.getName()));
      buffer.append(" UNIQUE ");
      this.setColumnNamesFromList(ukDef.getColumns(), buffer, null);
      return buffer.toString();
   }

   @Override
   public String getIndexName(String name) {
      return name + "_IDX";
   }

   public IndexDefinition getIndexDefForFK(ForeignKeyDefinition fkDef) {
      IndexDefinition indxDef = new IndexDefinition();
      indxDef.setName(this.getIndexName(fkDef.getName()));

      for (ForeignKeyColumnDefinition fkcd : fkDef.getForeignKeyColumns()) {
         IndexColumnDefinition icd = new IndexColumnDefinition(fkcd.getLocalColumnDefinition());
         indxDef.addIndexColumnDefinition(icd);
      }

      return indxDef;
   }

   protected boolean isCurrentlyEncrypted(String tableName, String columnName) throws MetaDataException {
      return MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(columnName).isEncryptedColumn();
   }

   @Override
   public List<String> getUpdateSQLForModifyColumnDataEncryption(AlterTableQuery alterTableQuery) throws QueryConstructionException {
      throw new QueryConstructionException("No default implementation for MODIFY_COLUMN data encryption");
   }

   @Override
   public String getSQLForCreateArchiveTable(CreateTableLike cloneTdleDetails, String createTableOptions, boolean isPush) throws QueryConstructionException {
      ArchiveTable tableToBeCloned = cloneTdleDetails.getArchiveTable();
      SelectQuery selectQry = cloneTdleDetails.getSelectQuery();
      StringBuilder buff = new StringBuilder();
      buff.append("CREATE TABLE ");
      String tableNameToBeCreated = isPush ? tableToBeCloned.getArchiveTableName() : tableToBeCloned.getInvisibleTableName();
      buff.append(this.getDBSpecificTableName(tableNameToBeCreated));
      this.appendCreateTableOptions(buff, createTableOptions);
      buff.append(" AS ");
      this.appendSelectQuery(buff, tableToBeCloned, selectQry, isPush);
      return buff.toString();
   }

   protected void appendCreateTableOptions(StringBuilder buff, String createTableOptions) {
      OUT.fine("There is no default implementaion for append table options");
   }

   protected void appendSelectQuery(StringBuilder buff, ArchiveTable arcTable, SelectQuery query, boolean isPush) throws QueryConstructionException {
      buff.append(" ( ");
      if (query == null) {
         buff.append(" LIKE ");
         buff.append(this.getDBSpecificTableName(isPush ? arcTable.getTableName() : arcTable.getArchiveTableName()));
      } else {
         String selectSQL = this.getSQLForSelect(query);
         buff.append(selectSQL);
      }

      buff.append(" ) ");
   }

   @Override
   public void setFunctionTemplates(Properties functionTemplates) {
      this.functionTemplates = functionTemplates;
   }

   @Override
   public String getBulkSql(BulkLoad bulk, BulkInsertObject bio) throws MetaDataException, SQLException, QueryConstructionException {
      OUT.log(Level.FINE, "getBulkSql is not supported !!!");
      return "";
   }

   @Override
   public String formBulkUpdateSql(BulkLoad bulk) throws MetaDataException {
      OUT.log(Level.FINE, "formBulkUpdateSql is not supported !!!");
      return "";
   }

   @Override
   public String createTempTableSQL(String tableName) {
      OUT.log(Level.FINE, "createTempTableSQL is not supported !!!");
      return "";
   }

   @Override
   public String insertSQLForTemp(String tableName) {
      OUT.log(Level.FINE, "insertSQLForTemp is not supported !!!");
      return "";
   }

   protected void appendDeleteJoin(StringBuilder buff, Join join) throws QueryConstructionException {
      List<Join> joins = Arrays.asList(join);
      buff.append(" FROM ");
      buff.append(this.formJoinString(joins, Collections.emptyList())).append(" ");
   }

   protected void appendDeleteJoinAndCriteria(Join join, Criteria criteria, StringBuilder deleteBuffer) throws QueryConstructionException {
      if (join != null) {
         this.appendDeleteJoin(deleteBuffer, join);
      }

      String whereClause = this.formWhereClause(criteria, false, null);
      if (whereClause != null) {
         deleteBuffer.append(" WHERE ");
         deleteBuffer.append(whereClause);
      }
   }

   @Override
   public String formCountSQL(String constructedSQL, boolean groupbyused) throws Exception {
      String countSql = constructedSQL.toUpperCase(Locale.ENGLISH);
      int firstIndex = countSql.indexOf(" FROM ");
      int lastIndex = countSql.lastIndexOf(" FROM ");
      int orderByIndex = constructedSQL.lastIndexOf("ORDER BY");
      if (orderByIndex != -1) {
         constructedSQL = constructedSQL.substring(0, orderByIndex);
      }

      if (groupbyused) {
         return "select count(*) from (" + constructedSQL + ") sel";
      } else if (firstIndex != lastIndex) {
         return "select count(*) from (" + constructedSQL + ") sel";
      } else {
         String toReturn = "select count(*) " + constructedSQL.substring(lastIndex);
         int groupByIndex = countSql.lastIndexOf("GROUP BY");
         if (groupByIndex != -1) {
            String countSqlWithoutGroupBy = constructedSQL.substring(lastIndex, groupByIndex);
            int till = orderByIndex != -1 ? orderByIndex : constructedSQL.trim().length();
            String groupByColumns = constructedSQL.substring(groupByIndex + 8, till);
            toReturn = this.formCountSqlForGroupBy(constructedSQL, countSqlWithoutGroupBy, groupByColumns);
         }

         return toReturn;
      }
   }

   protected String formCountSqlForGroupBy(String constructedSQL, String countSqlWithoutGroupBy, String groupByColumns) {
      return groupByColumns.indexOf(",") != -1
         ? "select count(*) from (" + constructedSQL + ") sel"
         : "select COUNT(DISTINCT " + groupByColumns + " ) " + countSqlWithoutGroupBy;
   }

   @Override
   public String getSchemaQuery() {
      return null;
   }

   @Override
   public void initDCSQLGenerators() {
      this.dcTypeVsSQLGenerator = new HashMap<>();
      List<String> dcTypes = DCManager.getDCTypes();

      for (int i = 0; i < dcTypes.size(); i++) {
         Properties p = DCManager.getProps(dcTypes.get(i) + "." + this.getDBType());
         if (p != null && p.getProperty("dcsqlgenerator") != null) {
            DCSQLGenerator dcSqlGenerator = null;

            try {
               dcSqlGenerator = (DCSQLGenerator)Thread.currentThread().getContextClassLoader().loadClass(p.getProperty("dcsqlgenerator")).newInstance();
            } catch (ClassNotFoundException var6) {
               throw new IllegalArgumentException(var6.getMessage(), var6);
            } catch (Exception var7) {
               var7.printStackTrace();
               OUT.log(
                  Level.SEVERE, "Error while trying to instantiate DCSQLGenerator for dc type :: {0} with exception {1}", new Object[]{dcTypes.get(i), var7}
               );
            }

            dcSqlGenerator.initSQLGenerator(this);
            this.dcTypeVsSQLGenerator.put(dcTypes.get(i), dcSqlGenerator);
         }
      }
   }

   @Override
   public DCSQLGenerator getDCSQLGeneratorForTable(String tableName) {
      return this.getDCSQLGenerator(this.getDCTypeForTable(tableName));
   }

   protected String getDCTypeForTable(String tableName) {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName).getDynamicColumnType();
      } catch (MetaDataException var3) {
         throw new IllegalArgumentException("Problem while fetching dynamic column type for given table :: " + tableName, var3);
      }
   }

   @Override
   public DCSQLGenerator getDCSQLGenerator(String dcType) {
      return this.dcTypeVsSQLGenerator.get(dcType);
   }

   @Override
   public String getSQLForBatchInsert(String tableName) throws MetaDataException, QueryConstructionException {
      OUT.entering(Ansi92SQLGenerator.class.getName(), "getSQLForPreparedInsertStatement", tableName);

      String insertSQL;
      try {
         LinkedHashMap insertColumnsMap = new LinkedHashMap();
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (td == null) {
            OUT.log(Level.FINER, "Unknown table {0} specified for constructing SQL", tableName);
            throw new MetaDataException("Unknown table " + tableName);
         }

         List columnNames = td.getColumnNames();
         List encColNames = td.getEncryptedColumnNames();
         int colCount = columnNames.size();

         for (int i = 0; i < colCount; i++) {
            String columnName = (String)columnNames.get(i);
            Column column = Column.getColumn(tableName, columnName);
            ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
            column.setDefinition(cd);
            insertColumnsMap.put(column, QueryConstants.PREPARED_STMT_CONST);
         }

         insertSQL = this.getSQLForInsert(tableName, insertColumnsMap);
      } catch (MetaDataException var12) {
         throw new MetaDataException("Exception occured while getting the table definition for the table " + tableName, var12);
      }

      OUT.exiting(Ansi92SQLGenerator.class.getName(), "getSQLForPreparedInsertStatement", insertSQL);
      return insertSQL;
   }

   @Override
   public String getSQLForBatchUpdate(String tableName, int[] changedIndexes, List<Object> rowValues) throws MetaDataException, QueryConstructionException {
      HashMap values = null;
      Criteria cri = null;

      try {
         OUT.entering(Ansi92SQLGenerator.class.getName(), "getSQLForPreparedUpdateStatement", tableName);
         List columns = MetaDataUtil.getTableDefinitionByName(tableName).getColumnList();
         if (changedIndexes == null) {
            OUT.exiting(Ansi92SQLGenerator.class.getName(), "constructUpdateQuery", null);
            return null;
         }

         int size = changedIndexes.length;
         values = new LinkedHashMap();
         Map<Column, Object> dyVals = new LinkedHashMap<>();

         for (int i = 0; i < size; i++) {
            int index = changedIndexes[i];
            String columnName = ((ColumnDefinition)columns.get(index - 1)).getColumnName();
            Column col = Column.getColumn(tableName, columnName);
            if (MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(col.getColumnName()).isDynamic()) {
               dyVals.put(col, QueryConstants.PREPARED_STMT_CONST);
            } else {
               Object value = rowValues.get(index - 1);
               if (!(value instanceof Function) && value != null) {
                  values.put(col, QueryConstants.PREPARED_STMT_CONST);
               } else {
                  Map<String, Object> valueType = new HashMap<>();
                  valueType.put("ValueType", "PreparedStatement");
                  valueType.put("ActualValue", value);
                  values.put(col, valueType);
               }
            }
         }

         if (!dyVals.isEmpty()) {
            values.putAll(this.getDCSQLGeneratorForTable(tableName).getModifiedValueForUpdate(tableName, dyVals));
         }

         cri = getCriteriaForPreparedStatement(tableName);
         OUT.log(Level.FINER, "For  UpdateSQL tablename {0} values {1}, criteria {2}", new Object[]{tableName, values, cri});
         List tabList = new ArrayList();
         tabList.add(new Table(tableName));
         QueryUtil.setTypeForUpdateColumns(tabList, values, cri);
         OUT.exiting(Ansi92SQLGenerator.class.getName(), "getSQLForPreparedUpdateStatement");
      } catch (DataAccessException var15) {
         throw new MetaDataException("Exception occured while getting the table definition for the table " + tableName, var15);
      }

      return this.getSQLForUpdate(tableName, values, cri);
   }

   @Override
   public String getSQLForBatchUpdate(UpdateQuery query) throws MetaDataException, QueryConstructionException {
      if (query != null) {
         String tableName = query.getTableName();
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         Map values = query.getUpdateColumns();
         Map valuesForPS = new LinkedHashMap();

         for (Column column : values.keySet()) {
            if (values.get(column) instanceof Column) {
               valuesForPS.put(column, values.get(column));
            } else {
               valuesForPS.put(column, QueryConstants.PREPARED_STMT_CONST);
            }

            if (td.getPhysicalColumns().contains(column.getColumnName())) {
               column.setType(QueryUtil.getJavaSQLType(this.getDCSQLGeneratorForTable(tableName).getDCDataType(column.getColumnName())));
            } else {
               String dataType = td.getColumnDefinitionByName(column.getColumnName()).getDataType();
               column.setType(QueryUtil.getJavaSQLType(dataType));
            }
         }

         return this.getSQLforUpdate(query, valuesForPS);
      } else {
         return null;
      }
   }

   protected static Criteria getCriteriaForPreparedStatement(String tableName) throws DataAccessException {
      Criteria criteria = null;
      TableDefinition tabDef = null;

      try {
         tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var8) {
         throw new DataAccessException("Invalid tableName specified " + tableName, var8);
      }

      for (String col : tabDef.getPrimaryKey().getColumnList()) {
         Column column = new Column(tableName, col);
         Object value = QueryConstants.PREPARED_STMT_CONST;
         if (criteria == null) {
            criteria = new Criteria(column, value, 0);
         } else {
            criteria = criteria.and(column, value, 0);
         }
      }

      List<String> dirtywritecheckcols = tabDef.getPKExcludingDirtyWriteCheckColumnNames();
      if (dirtywritecheckcols != null) {
         for (int i = 0; i < dirtywritecheckcols.size(); i++) {
            criteria = criteria.and(Column.getColumn(tableName, dirtywritecheckcols.get(i)), QueryConstants.PREPARED_STMT_CONST, 0);
         }
      }

      return criteria;
   }

   @Override
   public String getSQLWithHiddenEncryptionKey(String query) {
      return query;
   }

   @Override
   public String getSQLForCount(String tableName, Criteria criteria) throws QueryConstructionException {
      List<Table> tableList = new ArrayList<>();
      tableList.add(Table.getTable(tableName));
      QueryUtil.setTypeForCriteria(criteria, tableList);
      StringBuilder sb = new StringBuilder();
      sb.append("SELECT COUNT(*) FROM ");
      sb.append(this.getDBSpecificTableName(tableName));
      if (criteria != null) {
         sb.append(" WHERE ");
         sb.append(this.formWhereClause(criteria));
      }

      return sb.toString();
   }

   void addReservedKeyWords(List<String> keyWords) {
      this.reservedKeyWords.addAll(keyWords);
   }

   protected boolean isKeyWord(String identifier) {
      if (identifier == null || !identifier.trim().contains(" ") && !identifier.contains(".")) {
         for (String reservedkeywords : this.reservedKeyWords) {
            if (reservedkeywords.equalsIgnoreCase(identifier)) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   @Override
   public String processDeleteSQLString(String deleteSqlStr) throws QueryConstructionException {
      if (!PersistenceInitializer.onSAS()) {
         return deleteSqlStr;
      } else {
         try {
            DeleteSqlObject ds = new DeleteSqlObject(deleteSqlStr);
            Map sasMap = this.postamble(ds.getTableNames());
            if (sasMap == null) {
               throw new QueryConstructionException("Problem while doing the SAS scoping. sasMap is null");
            } else {
               ds.setSasMap(sasMap);
               ds.doScoping();
               return ds.getSQL(PersistenceInitializer.getConfigurationValue("DBName"));
            }
         } catch (ParseException var4) {
            throw new QueryConstructionException("Problem while parsing the sql - " + deleteSqlStr, var4);
         } catch (ConvertException var5) {
            throw new QueryConstructionException("Problem while generating the scoped sql - " + deleteSqlStr, var5);
         } catch (DataAccessException var6) {
            throw new QueryConstructionException("DataAcess Exception", var6);
         }
      }
   }

   @Override
   public Map postamble(List<String> tableNames) throws QueryConstructionException {
      throw new UnsupportedOperationException("Not supported for non-SAS platforms");
   }

   @Override
   public String getDBType() {
      return this.dbType;
   }

   @Override
   public String getSQLForPreparedStmtSelect(Query query, Query originalQuery) throws QueryConstructionException {
      throw new UnsupportedOperationException("This method has to be implemented database specific.");
   }

   public static enum Clause {
      SELECT,
      JOIN,
      WHERE,
      GROUPBY,
      ORDERBY;
   }
}
