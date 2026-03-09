package com.manageengine.ads.fw.common.adsync.querygenerator;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.CaseExpression;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SQLGenerator implements QueryGenerator {
   private static final Logger LOGGER = Logger.getLogger(SQLGenerator.class.getName());
   public static String escape_string = "\"";
   private String delimiter = "\t";
   public static String[] chars = new String[]{"\t", "\\", "\""};
   public static final String INVALID_CHAR = "-";

   @Override
   public String loadDataQuery(
      String tableName, String columnOrder, String filePath, String fieldTerminator, String lineTerminator, String encloseChar, String escapeChar
   ) throws SQLException {
      return null;
   }

   @Override
   public String getUpdateQuery(
      String targetTableName, String tempTableName, List<String> columns, List<String> primaryColumns, List<String> otherjoinColumns, Criteria criteria
   ) throws Exception {
      try {
         if (primaryColumns != null && !primaryColumns.isEmpty()) {
            List<String> primaryColumnsCopy = new ArrayList<>(primaryColumns);
            TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tempTableName);

            try {
               PrimaryKeyDefinition primaryKeyDefinition = tableDef.getPrimaryKey();
               List<String> primaryColumnsFromMetaData = primaryKeyDefinition.getColumnList();
               primaryColumnsCopy.retainAll(primaryColumnsFromMetaData);
               if (primaryColumnsCopy.isEmpty()) {
                  throw new RuntimeException(
                     "primary columns didnt match ,Given PkColumn : " + primaryColumns + " Actual pkColumn " + primaryKeyDefinition.getColumnList().toString()
                  );
               }
            } catch (Exception var19) {
               LOGGER.log(Level.SEVERE, "Exception occured ", (Throwable)var19);
               throw new RuntimeException("given column is not pk");
            }

            UpdateQuery updateQuery = new UpdateQueryImpl(targetTableName);
            if (otherjoinColumns == null) {
               otherjoinColumns = new ArrayList<>();
            }

            primaryColumnsCopy.removeAll(otherjoinColumns);
            primaryColumnsCopy.addAll(otherjoinColumns);
            Join join = new Join(targetTableName, tempTableName, primaryColumns.toArray(new String[0]), primaryColumnsCopy.toArray(new String[0]), 2);
            updateQuery.addJoin(join);

            for (String column : columns) {
               if (!primaryColumnsCopy.contains(column)) {
                  ColumnDefinition colDef = tableDef.getColumnDefinitionByName(column);
                  String dataType = colDef.getDataType();
                  String columnName = colDef.getColumnName();
                  Column tempTableColumn = Column.getColumn(tempTableName, columnName);
                  tempTableColumn.setDataType(colDef.getDataType());
                  Column targetTableColumn = Column.getColumn(targetTableName, columnName);
                  targetTableColumn.setDataType(colDef.getDataType());
                  CaseExpression caseExpression = new CaseExpression(columnName);
                  if (("BIGINT".equalsIgnoreCase(dataType) || "INTEGER".equalsIgnoreCase(dataType)) && !"GROUPTYPE".equalsIgnoreCase(columnName)) {
                     caseExpression.addWhen(new Criteria(tempTableColumn, -1, 4), tempTableColumn);
                  } else {
                     caseExpression.addWhen(new Criteria(tempTableColumn, null, 1), tempTableColumn);
                  }

                  caseExpression.elseVal(targetTableColumn);
                  updateQuery.setUpdateColumn(columnName, caseExpression);
               }
            }

            if (criteria != null) {
               updateQuery.setCriteria(criteria);
            }

            return ObjectFactory.getInstance().getDBAdapter().getRelationalApi().getUpdateSQL(updateQuery);
         } else {
            throw new RuntimeException("primary column cannot be empty");
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting update sql query : ", (Throwable)var20);
         throw new Exception("update query generation is stopped");
      }
   }

   @Override
   public String getInsertQuery(String targetTableName, String tempTableName, List<String> columns, String primaryColumn, Criteria otherCriteria) throws Exception {
      StringBuilder stringBuilder = new StringBuilder();
      stringBuilder.append("INSERT INTO ").append(targetTableName).append("(");
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tempTableName));
      Join join = new Join(tempTableName, targetTableName, new String[]{primaryColumn}, new String[]{primaryColumn}, 1);
      selectQuery.addJoin(join);
      Criteria criteria = new Criteria(Column.getColumn(targetTableName, primaryColumn), null, 0);
      if (otherCriteria != null) {
         criteria = criteria.and(otherCriteria);
      }

      selectQuery.setCriteria(criteria);

      for (int i = 0; i < columns.size(); i++) {
         if (i != 0) {
            stringBuilder.append(",");
         }

         stringBuilder.append(columns.get(i));
         selectQuery.addSelectColumn(Column.getColumn(tempTableName, columns.get(i)));
      }

      stringBuilder.append(" )");
      String selectSql = ObjectFactory.getInstance().getDBAdapter().getRelationalApi().getSelectSQL(selectQuery);
      stringBuilder.append(" ").append(selectSql);
      return stringBuilder.toString();
   }

   @Override
   public String getDBNullValue() {
      return "\\N";
   }

   @Override
   public String getEscapedString(Object value) {
      if (value != null) {
         if (value instanceof String) {
            for (String s : chars) {
               if (value.toString().contains(s)) {
                  if (s.equalsIgnoreCase("\\")) {
                     value = value.toString().replaceAll("\\\\", "\\\\\\\\");
                  } else {
                     value = value.toString().replaceAll(s, "\\\\" + s);
                  }
               }
            }
         }
      } else {
         value = "-";
      }

      return escape_string + value + escape_string;
   }

   @Override
   public String getMDCUpdateQuery(String targetTableName, String tempTableName, List<String> columns, String primaryColumn, Criteria criteria) throws Exception {
      try {
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tempTableName);
         if (primaryColumn == null) {
            throw new RuntimeException("primary column cannot be empty");
         } else {
            ArrayList<String> primaryColumns = new ArrayList<>();
            primaryColumns.add(primaryColumn);

            try {
               PrimaryKeyDefinition primaryKeyDefinition = tableDef.getPrimaryKey();
               List<String> primaryColumnsFromMetaData = primaryKeyDefinition.getColumnList();
               primaryColumns.retainAll(primaryColumnsFromMetaData);
               if (primaryColumn.isEmpty()) {
                  throw new RuntimeException(
                     "primary columns didnt match ,Given PkColumn : " + primaryColumns + " Actual pkColumn " + primaryKeyDefinition.getColumnList().toString()
                  );
               }
            } catch (Exception var17) {
               throw new RuntimeException("given column is not pk");
            }

            UpdateQuery updateQuery = new UpdateQueryImpl(targetTableName);
            if (criteria != null) {
               updateQuery.setCriteria(criteria);
            }

            Join join = new Join(targetTableName, tempTableName, primaryColumns.toArray(new String[0]), primaryColumns.toArray(new String[0]), 2);
            updateQuery.addJoin(join);

            for (String column : columns) {
               if (!primaryColumns.contains(column)) {
                  ColumnDefinition colDef = tableDef.getColumnDefinitionByName(column);
                  String columnName = colDef.getColumnName();
                  Column targetTableColumn = Column.getColumn(targetTableName, columnName);
                  targetTableColumn.setDataType(colDef.getDataType());
                  Column tempTableColumn = Column.getColumn(tempTableName, columnName);
                  tempTableColumn.setDataType(colDef.getDataType());
                  if (!"LOGON_COUNT".equalsIgnoreCase(columnName)
                     && !"BAD_PASSWORD_COUNT".equalsIgnoreCase(columnName)
                     && !"LAST_LOGON_TIME".equalsIgnoreCase(columnName)
                     && !"LAST_LOGON_TIMESTAMP".equalsIgnoreCase(columnName)
                     && !"BAD_PASSWORD_TIME".equalsIgnoreCase(columnName)) {
                     updateQuery.setUpdateColumn(columnName, tempTableColumn);
                  } else {
                     CaseExpression caseExpression = new CaseExpression(columnName);
                     caseExpression.addWhen(new Criteria(targetTableColumn, tempTableColumn, 7), tempTableColumn);
                     caseExpression.elseVal(targetTableColumn);
                     updateQuery.setUpdateColumn(columnName, caseExpression);
                  }
               }
            }

            return ObjectFactory.getInstance().getDBAdapter().getRelationalApi().getUpdateSQL(updateQuery);
         }
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var18);
         throw new Exception("update query generation is stopped");
      }
   }

   @Override
   public void dumpDatainTable(String sql, String filePath) throws Exception {
   }

   @Override
   public String getFieldDelimiter() {
      return this.delimiter;
   }

   @Override
   public String getFileEncoding() {
      return System.getProperty("file.encoding");
   }
}
