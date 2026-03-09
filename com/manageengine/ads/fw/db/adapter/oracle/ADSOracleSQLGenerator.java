package com.manageengine.ads.fw.db.adapter.oracle;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.Ansi92SQLGenerator.Clause;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSOracleSQLGenerator extends Ansi92SQLGenerator {
   private static final Logger LOGGER = Logger.getLogger(ADSOracleSQLGenerator.class.getName());

   public String formSelectSQLWithRange(String sql, Range range) throws QueryConstructionException {
      if (sql == null) {
         throw new QueryConstructionException("Incoming SQL String is null");
      } else if (range == null) {
         throw new QueryConstructionException("Incoming Range Object is null");
      } else {
         int startIndex = range.getStartIndex();
         int numOfRows = range.getNumberOfObjects();
         StringBuilder buff = new StringBuilder();
         if (startIndex == 1 && numOfRows == 0) {
            return sql;
         } else {
            buff.append("SELECT * FROM (SELECT RANGE_QRY.*, ROWNUM r FROM (");
            buff.append(sql);
            buff.append(") RANGE_QRY ");
            if (numOfRows > 0) {
               buff.append("WHERE ROWNUM < " + (startIndex + numOfRows));
            }

            buff.append(") WHERE r >= " + startIndex);
            return buff.toString();
         }
      }
   }

   protected void getAliasedColumn(SelectQuery selectQuery, Column column, StringBuilder buffer) {
      String columnAlias = column.getColumnAlias();
      String columnName = column.getColumnName();
      if ((columnAlias == null || columnName == null || columnName.equals(columnAlias)) && (column.getFunction() == 0 || columnAlias == null)) {
         String tableAlias = column.getTableAlias();
         if (selectQuery != null && tableAlias != null) {
            List tableList = selectQuery.getTableList();
            tableAlias = this.getTableNameByAlias(tableList, tableAlias);
         }

         Object tableID = null;
         Object columnID = null;

         try {
            TableDefinition tDef = MetaDataUtil.getTableDefinitionByName(tableAlias);
            tableID = tDef.getTableID();
            ColumnDefinition cDef = tDef.getColumnDefinitionByName(column.getColumnName());
            columnID = cDef.getColumnID();
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Either ColumnID or TableID Not Present For {0} {1}", new String[]{column.getColumnName(), tableAlias});
         }

         if (tableID == null || columnID == null) {
            return;
         }

         columnAlias = tableID + ":" + columnID;
         buffer.append(" AS ");
         buffer.append("\"");
         buffer.append(columnAlias);
         buffer.append("\"");
      } else {
         buffer.append(" AS ");
         buffer.append("\"");
         buffer.append(columnAlias);
         buffer.append("\"");
      }
   }

   private String getTableNameByAlias(List tableList, String tableAlias) {
      for (int i = 0; i < tableList.size(); i++) {
         Table table = (Table)tableList.get(i);
         if (table.getTableAlias().equals(tableAlias)) {
            return table.getTableName();
         }
      }

      return tableAlias;
   }

   protected String getCascadeString() {
      return "CASCADE CONSTRAINTS";
   }

   public String getSQLForLock(List tableList) throws QueryConstructionException {
      throw new UnsupportedOperationException("OracleSQLGenerator: Lock SQL generation not supported for multiple tables");
   }

   public String getSQLForLock(String tableName) throws QueryConstructionException {
      return "LOCK TABLE " + tableName + " IN SHARE MODE";
   }

   public String getDBDataType(ColumnDefinition colDef) throws QueryConstructionException {
      String dataType = colDef.getDataType();
      int maxLength = colDef.getMaxLength();
      int precision = colDef.getPrecision();
      if (!colDef.isKey() && !colDef.isUnique()) {
         boolean var8 = false;
      } else {
         boolean var10000 = true;
      }

      String dataTypeStr = null;
      if (!dataType.equals("CHAR") && !dataType.equals("SCHAR") && !dataType.equals("NCHAR")) {
         if (dataType.equals("BOOLEAN")) {
            dataTypeStr = "CHAR(1)";
         } else if (dataType.equals("BIGINT")) {
            if (maxLength == 0 || maxLength > 19) {
               maxLength = 19;
            }

            dataTypeStr = "NUMBER(" + maxLength + ")";
         } else if (dataType.equals("INTEGER")) {
            if (maxLength == 0 || maxLength > 10) {
               maxLength = 10;
            }

            dataTypeStr = "NUMBER(" + maxLength + ")";
         } else if (dataType.equals("TINYINT")) {
            if (maxLength == 0) {
               maxLength = 4;
            }

            dataTypeStr = "NUMBER(" + maxLength + ")";
         } else if (dataType.equals("DOUBLE")) {
            dataTypeStr = "DOUBLE PRECISION";
         } else if (dataType.equals("DECIMAL")) {
            dataTypeStr = "NUMBER(" + (maxLength == 0 ? 16 : maxLength) + ", " + (precision == 0 ? 4 : precision) + ")";
         } else if (!dataType.equals("DATETIME") && !dataType.equals("TIMESTAMP") && !dataType.equals("TIME")) {
            dataTypeStr = super.getDBDataType(colDef);
         } else {
            dataTypeStr = "TIMESTAMP";
         }
      } else {
         if (maxLength == 0) {
            maxLength = 50;
         } else if (maxLength > 255 || maxLength < 0) {
            maxLength = 4000;
         }

         if (dataType.equals("NCHAR")) {
            dataTypeStr = "NVARCHAR2(" + maxLength + ")";
         } else {
            dataTypeStr = "VARCHAR(" + maxLength + ")";
         }
      }

      return dataTypeStr;
   }

   protected String getDefaultValue(String dataType, Object defVal) {
      String retVal = "";
      if (!dataType.equals("INTEGER")
         && !dataType.equals("BIGINT")
         && !dataType.equals("CHAR")
         && !dataType.equals("SCHAR")
         && !dataType.equals("NCHAR")
         && !dataType.equals("DATE")
         && !dataType.equals("DATETIME")
         && !dataType.equals("TIMESTAMP")
         && !dataType.equals("TIME")
         && !dataType.equals("FLOAT")
         && !dataType.equals("DOUBLE")
         && !dataType.equals("TINYINT")) {
         if (dataType.equals("BOOLEAN")) {
            if (String.valueOf(defVal).equals("true")) {
               retVal = "'1'";
            } else {
               retVal = "'0'";
            }
         }
      } else {
         if (dataType.equals("DATE")) {
            defVal = this.getDateString(91, defVal);
         }

         if (dataType.equals("DATETIME") || dataType.equals("TIMESTAMP") || dataType.equals("TIME")) {
            defVal = this.getDateString(93, defVal);
         }

         retVal = "'" + String.valueOf(defVal) + "'";
      }

      return retVal;
   }

   public String getSQLForAlterTable(AlterTableQuery alterTableQuery) throws QueryConstructionException {
      throw new QueryConstructionException("AlterTable not imlemented for Oracle database ::");
   }

   protected void appendStringForAlterOperation(AlterOperation ao, StringBuilder buffer) throws QueryConstructionException {
      String tableName = ao.getTableName();
      int operation = ao.getOperationType();
      Object alterObject = ao.getAlterObject();
      new ColumnDefinition();
   }

   public String getDBSpecificColumnName(String columnName) {
      return columnName.equals("*") ? columnName : columnName;
   }

   public String getDBSpecificTableName(String tableName) {
      return tableName;
   }

   protected String getConstraintName(String constraintName) {
      if (constraintName.length() > 30) {
         throw new IllegalArgumentException("The constraint name in Oracle DB should not be more than 30 characters.");
      } else {
         return constraintName;
      }
   }

   protected String getDateString(int type, Object value) {
      if (type == 91 && value != null && value instanceof Date) {
         SimpleDateFormat sdf = new SimpleDateFormat("dd-MMM-yyyy");
         return sdf.format((Date)value);
      } else if (type == 92 && value != null && value instanceof Date) {
         SimpleDateFormat sdf = new SimpleDateFormat("dd-MMM-yyyy hh:mm:ss a");
         return sdf.format((Date)value);
      } else if (type == 93 && value != null && value instanceof Date) {
         SimpleDateFormat sdf = new SimpleDateFormat("dd-MMM-yyyy hh:mm:ss.SSS a");
         return sdf.format((Date)value);
      } else {
         return value.toString();
      }
   }

   protected void processNonNumericColumn(Object value, Column column, StringBuilder valueBuffer) {
      int type = column.getType();
      String valueStr = value.toString();
      valueBuffer.append("'");
      if (valueStr.length() != 0 || type != 1 && type != 12) {
         valueBuffer.append(valueStr);
      } else {
         valueBuffer.append("${{empty}}");
      }

      valueBuffer.append("'");
   }

   protected void appendCreateIndexForCreateTable(StringBuilder buffer, TableDefinition tabDefn, String createTableOptions) throws QueryConstructionException {
   }

   protected String handleCaseSensitive(String retVal, boolean isCaseSensitive, int type, boolean isEncrypted, Clause columnBelongsToClause) {
      return isCaseSensitive || columnBelongsToClause != Clause.SELECT || type != 12 && type != 1
         ? super.handleCaseSensitive(retVal, isCaseSensitive, type, isEncrypted, columnBelongsToClause)
         : retVal;
   }
}
