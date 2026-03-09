package com.adventnet.db.migration.handler;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public class DefaultNonMickeyTablesHandler implements NonMickeyTablesMigrationHandler {
   private static final Logger LOGGER = Logger.getLogger(DefaultNonMickeyTablesHandler.class.getName());
   private String handlerName = null;

   @Override
   public final void setHandlerName(String name) {
      this.handlerName = name;
   }

   @Override
   public final String getHandlerName() {
      return this.handlerName;
   }

   @Override
   public void initialize() throws IOException {
   }

   @Override
   public boolean processTable(String tableName) {
      return true;
   }

   @Override
   public String getSQLForCreateTable(String tableName) {
      String createSQL = NonMickeyTableHandlerUtil.getSQLForCreate(tableName, DBMigrationUtil.getDestDBType().toString());
      LOGGER.info("create tableString for table " + tableName + " ::: " + createSQL);
      return createSQL;
   }

   @Override
   public void preInvokeForCreateTable(String tableName, String createSQL) {
   }

   @Override
   public List<String> getSelectColumns(String tableName) throws SQLException {
      Connection srcConn = null;

      List<String> columnNames;
      try {
         srcConn = DBMigrationUtil.getSrcConnection();
         columnNames = DBMigrationUtil.getSrcDBAdapter().getColumnNamesFromDB(tableName, null, srcConn.getMetaData());
      } finally {
         if (srcConn != null) {
            srcConn.close();
         }
      }

      return columnNames;
   }

   @Override
   public String getSQLForSelect(String tableName, List<String> columnNames, boolean isResumeEnabled) throws QueryConstructionException, SQLException {
      Connection conn = null;
      Connection srcConn = null;

      String sQuery;
      try {
         String selectSQL = NonMickeyTableHandlerUtil.getSQLForSelect(tableName, DBMigrationUtil.getSrcDBType().toString());
         if (selectSQL == null) {
            conn = DBMigrationUtil.getDestConnection();
            srcConn = DBMigrationUtil.getSrcConnection();
            SelectQuery sQueryx = new SelectQueryImpl(Table.getTable(tableName));

            for (String columnName : columnNames) {
               sQueryx.addSelectColumn(new Column(tableName, columnName));
            }

            for (String pkColName : RelationalAPI.getInstance().getDBAdapter().getPKColumnNameOfTheTable(tableName, srcConn.getMetaData())) {
               sQueryx.addSortColumn(new SortColumn(new Column(tableName, pkColName), true));
            }

            if (isResumeEnabled) {
               Long count = DBMigrationUtil.getDestDBAdapter().getTotalRowCount(conn, tableName);
               if (count > 0L) {
                  LOGGER.info("No of rows migrated previously: " + count);
                  sQueryx.setRange(new Range(count.intValue() + 1, -99));
               }
            }

            return DBMigrationUtil.getSrcDBAdapter().getSQLGenerator().getSQLForSelect(sQueryx);
         }

         sQuery = selectSQL;
      } finally {
         if (conn != null) {
            conn.close();
         }

         if (srcConn != null) {
            srcConn.close();
         }
      }

      return sQuery;
   }

   public void preInvokeForFetchdata(String tableName, String selectQuery) {
   }

   @Override
   public String getSQLForInsertQuery(String tableName, List<String> columnNames) throws QueryConstructionException {
      Map<Column, Object> columnValueMap = new LinkedHashMap<>();

      for (String columnName : columnNames) {
         columnValueMap.put(Column.getColumn(tableName, columnName), QueryConstants.PREPARED_STMT_CONST);
      }

      return DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getSQLForInsert(tableName, columnValueMap);
   }

   @Override
   public Map<String, Integer> getSQLTypesForInsert(String tableName, ResultSetMetaData metaData) throws SQLException {
      Map<String, Integer> columnVsType = new HashMap<>();

      for (int index = 1; index <= metaData.getColumnCount(); index++) {
         columnVsType.put(metaData.getColumnName(index), metaData.getColumnType(index));
      }

      return columnVsType;
   }

   @Override
   public void setValueForInsert(String tableName, PreparedStatement ps, String columnName, int columnIndex, int sqlType, Map<String, Object> allColumnValues) throws SQLException {
      LOGGER.info("Row value for " + tableName + " ::: " + allColumnValues);
      DBMigrationUtil.getDestDBAdapter().setValue(ps, columnIndex, sqlType, allColumnValues.get(columnName));
   }

   @Override
   public String getSQLForCreateIndex(String tableName) {
      return NonMickeyTableHandlerUtil.getSQLForIndexKey(tableName, DBMigrationUtil.getDestDBType().toString());
   }

   @Override
   public void preInvokeForCreateIndex(String tableName, String alterSQLForCreateIndex) {
   }

   @Override
   public void postInvokeForCreateIndex(String tableName, String alterSQLForCreateIndex) {
   }

   @Override
   public String getSQLForCreatePrimaryKey(String tableName) {
      return NonMickeyTableHandlerUtil.getSQLForPrimaryKey(tableName, DBMigrationUtil.getDestDBType().toString());
   }

   @Override
   public void preInvokeForCreatePK(String tableName, String alterSQLForCreatePK) {
   }

   @Override
   public void postInvokeForCreatePK(String tableName, String alterSQLForCreatePK) {
   }

   @Override
   public String getSQLForCreateUniqueKey(String tableName) {
      return NonMickeyTableHandlerUtil.getSQLForUniqueKey(tableName, DBMigrationUtil.getDestDBType().toString());
   }

   @Override
   public void preInvokeForCreateUK(String tableName, String alterSQLForCreateUK) {
   }

   @Override
   public void postInvokeForCreateUK(String tableName, String alterSQLForCreateUK) {
   }

   @Override
   public String getSQLForCreateForeignKey(String tableName) {
      return NonMickeyTableHandlerUtil.getSQLForForeignKey(tableName, DBMigrationUtil.getDestDBType().toString());
   }

   @Override
   public void preInvokeForCreateFK(String tableName, String alterSQLForCreateFK) {
   }

   @Override
   public void postInvokeForCreateFK(String tableName, String alterSQLForCreateFK) {
   }

   @Override
   public void postInvokeForCreateTable(String tableName) {
   }

   @Override
   public boolean revertOnFailure() {
      return true;
   }
}
