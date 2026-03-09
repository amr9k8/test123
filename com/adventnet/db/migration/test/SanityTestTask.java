package com.adventnet.db.migration.test;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.archive.TableArchiverUtil;
import com.adventnet.db.migration.handler.DBMigrationHandlerFactory;
import com.adventnet.db.migration.handler.NonMickeyTableHandlerUtil;
import com.adventnet.db.migration.notifier.ProgressNotifier;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.logging.Logger;
import org.apache.commons.io.IOUtils;
import org.json.JSONObject;

public class SanityTestTask implements Callable<Void> {
   private Logger logger;
   private String tableName;
   private ProgressNotifier notifier;
   private ExecutorService pool;
   private Map<String, String> diffMap;
   private List<String> selectColumns = new ArrayList<>();
   private TableDefinition tableDef;
   private SelectQuery sQuery = null;
   private boolean isArchiveTable = false;
   private String liveTableName = null;

   public SanityTestTask(String tableName, ProgressNotifier notifier, Map<String, String> diffMap, ExecutorService pool, boolean isArchiveTable) {
      if (tableName == null) {
         throw new IllegalArgumentException("Table name cannot be null");
      } else {
         this.tableName = tableName;
         this.notifier = notifier;
         this.pool = pool;
         this.diffMap = diffMap;
         this.isArchiveTable = isArchiveTable;
         this.liveTableName = tableName;
         this.logger = Logger.getLogger(tableName);
      }
   }

   public Void call() throws Exception {
      try {
         this.tableDef = MetaDataUtil.getTableDefinitionByName(this.tableName);
         this.notifier.startedProcessingTable(this.tableName);
         if (!this.tableName.equals("DBMProcessStats") && !this.tableName.equals("SeqGenState")) {
            if (this.tableDef != null) {
               this.compareTableData();
            } else if (this.isArchiveTable) {
               this.liveTableName = TableArchiverUtil.getActualTable(this.tableName);
               this.tableDef = (TableDefinition)MetaDataUtil.getTableDefinitionByName(this.liveTableName).cloneWithoutFK();
               this.tableDef.setTableName(this.tableName);
               this.compareArchiveTableData();
            } else {
               this.compareNonMickeyTableData();
            }
         }

         this.notifier.completedProcessingTable(this.tableName);
         return null;
      } catch (Throwable var2) {
         this.logger.severe("Exception occurred while running sanity test: " + var2.getMessage());
         var2.printStackTrace();
         this.pool.shutdown();
         throw new Exception(var2);
      }
   }

   protected void compareArchiveTableData() throws Exception {
      Connection srcConnection = null;
      Connection destConnection = null;
      DataSet dataFromSrcDB = null;
      DataSet dataFromDestDB = null;

      try {
         srcConnection = DBMigrationUtil.getSrcConnection();
         srcConnection.setAutoCommit(false);
         destConnection = DBMigrationUtil.getDestConnection();
         destConnection.setAutoCommit(false);
         SelectQuery selectQuery = this.getSelectQuery();
         RelationalAPI.getInstance().setDataType(selectQuery);
         this.logger.info("SelectQuery used for sanity test ::: " + selectQuery);
         dataFromSrcDB = this.getTableData(selectQuery, srcConnection, DBMigrationUtil.getSrcDBAdapter());
         dataFromDestDB = this.getTableData(selectQuery, destConnection, DBMigrationUtil.getDestDBAdapter());
         boolean compareTableData = this.compareTableData(dataFromSrcDB, dataFromDestDB);
         this.logger.info("Compare result for table " + this.tableName + " :: " + compareTableData);
      } catch (Exception var10) {
         throw new Exception("Exception occured while running sanity test for table " + this.tableName, var10);
      } finally {
         if (dataFromSrcDB != null) {
            dataFromSrcDB.close();
         }

         if (srcConnection != null) {
            srcConnection.setAutoCommit(true);
            srcConnection.close();
         }

         if (dataFromDestDB != null) {
            dataFromDestDB.close();
         }

         if (destConnection != null) {
            destConnection.setAutoCommit(true);
            destConnection.close();
         }
      }
   }

   protected void compareTableData() throws Exception {
      Connection srcConnection = null;
      Connection destConnection = null;
      DataSet dataFromSrcDB = null;
      DataSet dataFromDestDB = null;
      boolean srcauto_commit = false;
      boolean destauto_commit = false;

      try {
         srcConnection = DBMigrationUtil.getSrcConnection();
         srcauto_commit = srcConnection.getAutoCommit();
         if (srcauto_commit) {
            srcConnection.setAutoCommit(false);
         }

         destConnection = DBMigrationUtil.getDestConnection();
         destauto_commit = destConnection.getAutoCommit();
         if (destauto_commit) {
            destConnection.setAutoCommit(false);
         }

         SelectQuery selectQuery = this.getSelectQuery();
         if (selectQuery != null) {
            selectQuery = (SelectQuery)RelationalAPI.getInstance().getModifiedQuery(selectQuery);
            RelationalAPI.getInstance().setDataType(selectQuery);
            this.logger.info("SelectQuery used for sanity test ::: " + selectQuery);
            dataFromSrcDB = this.getTableData(selectQuery, srcConnection, DBMigrationUtil.getSrcDBAdapter());
            dataFromDestDB = this.getTableData(selectQuery, destConnection, DBMigrationUtil.getDestDBAdapter());
            boolean compareTableData = this.compareTableData(dataFromSrcDB, dataFromDestDB);
            this.logger.info("Compare result for table " + this.tableName + " :: " + compareTableData);
         }
      } catch (Exception var12) {
         throw new Exception("Exception occured while running sanity test for table " + this.tableName, var12);
      } finally {
         if (dataFromSrcDB != null) {
            dataFromSrcDB.close();
         }

         if (srcConnection != null) {
            if (srcauto_commit) {
               srcConnection.setAutoCommit(true);
            }

            srcConnection.close();
         }

         if (dataFromDestDB != null) {
            dataFromDestDB.close();
         }

         if (destConnection != null) {
            if (destauto_commit) {
               destConnection.setAutoCommit(true);
            }

            destConnection.close();
         }
      }
   }

   protected void compareNonMickeyTableData() throws Exception {
      Connection srcConnection = null;
      Connection destConnection = null;
      DataSet dataFromSrcDB = null;
      DataSet dataFromDestDB = null;
      boolean src_auto_commit = false;
      boolean dest_auto_commit = false;

      try {
         this.logger.info("comparing non mickey table data: " + this.tableName);
         srcConnection = DBMigrationUtil.getSrcConnection();
         src_auto_commit = srcConnection.getAutoCommit();
         if (src_auto_commit) {
            srcConnection.setAutoCommit(false);
         }

         destConnection = DBMigrationUtil.getDestConnection();
         dest_auto_commit = destConnection.getAutoCommit();
         if (dest_auto_commit) {
            destConnection.setAutoCommit(false);
         }

         dataFromSrcDB = this.getTableDataForNonMickeyTable(
            this.getSelectSQLForNonMickeyTable(srcConnection, DBMigrationUtil.getSrcDBAdapter(), DBMigrationUtil.getSrcDBType().toString()),
            srcConnection,
            DBMigrationUtil.getSrcDBAdapter()
         );
         dataFromDestDB = this.getTableDataForNonMickeyTable(
            this.getSelectSQLForNonMickeyTable(destConnection, DBMigrationUtil.getDestDBAdapter(), DBMigrationUtil.getDestDBType().toString()),
            destConnection,
            DBMigrationUtil.getDestDBAdapter()
         );
         if (dataFromSrcDB.getColumnCount() != dataFromDestDB.getColumnCount()) {
            this.logger
               .severe(
                  "Select Columns count do not match for the table "
                     + this.tableName
                     + " in source & destination database. Source("
                     + DBMigrationUtil.getSrcDBType()
                     + ") has "
                     + dataFromSrcDB.getColumnCount()
                     + " Columns.  But Destination("
                     + DBMigrationUtil.getDestDBType()
                     + ") has "
                     + dataFromDestDB.getColumnCount()
                     + " columns."
               );
            throw new Exception(
               "Select Columns count do not match for the table "
                  + this.tableName
                  + " in source & destination database. Source("
                  + DBMigrationUtil.getSrcDBType()
                  + ") has "
                  + dataFromSrcDB.getColumnCount()
                  + " Columns.  But Destination("
                  + DBMigrationUtil.getDestDBType()
                  + ") has "
                  + dataFromDestDB.getColumnCount()
                  + " columns."
            );
         }

         boolean compareTableData = this.compareTableData(dataFromSrcDB, dataFromDestDB);
         this.logger.info("Compare result for table " + this.tableName + " :: " + compareTableData);
      } catch (Exception var11) {
         throw new Exception("Exception occured while running sanity test for table " + this.tableName, var11);
      } finally {
         if (dataFromSrcDB != null) {
            dataFromSrcDB.close();
         }

         if (srcConnection != null) {
            if (src_auto_commit) {
               srcConnection.setAutoCommit(true);
            }

            srcConnection.close();
         }

         if (dataFromDestDB != null) {
            dataFromDestDB.close();
         }

         if (destConnection != null) {
            if (dest_auto_commit) {
               destConnection.setAutoCommit(true);
            }

            destConnection.close();
         }
      }
   }

   protected String getSelectSQLForNonMickeyTable(Connection conn, DBAdapter dba, String dbName) throws Exception {
      String selectSQL = NonMickeyTableHandlerUtil.getSQLForSelect(this.tableName, dbName);
      if (selectSQL != null) {
         return selectSQL;
      } else {
         DBMigrationHandlerFactory.SanityTestConf sanityTestConf = DBMigrationUtil.getHandlerFactory().getSanityTestConf();
         this.sQuery = new SelectQueryImpl(Table.getTable(this.tableName));
         List<String> tableColumns = sanityTestConf.getTableColumns(this.tableName);
         if (tableColumns == null || tableColumns.isEmpty()) {
            tableColumns = dba.getColumnNamesFromDB(this.tableName, null, conn.getMetaData());
         }

         for (String columnName : tableColumns) {
            this.sQuery.addSelectColumn(new Column(this.tableName, columnName));
         }

         this.selectColumns = tableColumns;

         for (String pkColName : RelationalAPI.getInstance().getDBAdapter().getPKColumnNameOfTheTable(this.tableName, conn.getMetaData())) {
            this.sQuery.addSortColumn(new SortColumn(new Column(this.tableName, pkColName), true));
         }

         selectSQL = dba.getSQLGenerator().getSQLForSelect(this.sQuery);
         this.logger.info("sqlForSelect ::: " + selectSQL);
         return selectSQL;
      }
   }

   protected SelectQuery getSelectQuery() throws Exception {
      DBMigrationHandlerFactory.SanityTestConf sanityTestConf = DBMigrationUtil.getHandlerFactory().getSanityTestConf();
      if (this.isArchiveTable) {
         this.sQuery = new SelectQueryImpl(new ArchiveTable(this.liveTableName, this.liveTableName, this.tableName, this.liveTableName, null, null));
      } else {
         this.sQuery = new SelectQueryImpl(Table.getTable(this.tableName));
      }

      List<String> tableColumns = sanityTestConf.getTableColumns(this.tableName);
      if (tableColumns != null && !tableColumns.isEmpty()) {
         this.logger.info("Configured select column " + tableColumns);

         for (String columnName : tableColumns) {
            this.sQuery.addSelectColumn(Column.getColumn(this.liveTableName, columnName));
         }

         this.selectColumns = tableColumns;
      } else {
         List<String> tableColumnsTypes = sanityTestConf.getTableColumnsTypes(this.tableName);
         this.logger.info("Configured select column types :: " + tableColumnsTypes);
         if (tableColumnsTypes != null && !tableColumnsTypes.isEmpty()) {
            for (ColumnDefinition colDef : this.tableDef.getColumnList()) {
               if (tableColumnsTypes.contains(colDef.getDataType())) {
                  this.sQuery.addSelectColumn(Column.getColumn(this.liveTableName, colDef.getColumnName()));
                  this.selectColumns.add(colDef.getColumnName());
               }
            }
         } else {
            List<String> colNameList = this.tableDef.getColumnNames();

            for (String colName : colNameList) {
               this.sQuery.addSelectColumn(new Column(this.liveTableName, colName));
            }

            this.selectColumns = colNameList;
         }
      }

      if (this.selectColumns.isEmpty()) {
         return null;
      } else {
         for (String column : this.tableDef.getPrimaryKey().getColumnList()) {
            this.sQuery.addSortColumn(new SortColumn(Column.getColumn(this.liveTableName, column), true, true));
         }

         sanityTestConf.invokeHandler(this.sQuery);
         return this.sQuery;
      }
   }

   protected DataSet getTableDataForNonMickeyTable(String sql, Connection conn, DBAdapter dba) throws SQLException, QueryConstructionException {
      this.logger.info("sqlForSelect ::: " + sql);
      Statement stmt = dba.createStatement(conn, 0);
      ResultSetAdapter rs = dba.executeQuery(stmt, sql);
      return new DataSet(rs, stmt);
   }

   protected DataSet getTableData(String sql, Connection conn, DBAdapter dba) throws SQLException, QueryConstructionException {
      this.logger.info("sqlForSelect ::: " + sql);
      Statement stmt = dba.createStatement(conn, 0);
      ResultSetAdapter rs = dba.executeQuery(stmt, sql);
      return new DataSet(rs, this.sQuery, RelationalAPI.getSelectColumns(this.sQuery), stmt);
   }

   protected DataSet getTableData(SelectQuery sQuery, Connection conn, DBAdapter dba) throws SQLException, QueryConstructionException {
      return this.getTableData(dba.getSQLGenerator().getSQLForSelect(sQuery), conn, dba);
   }

   protected boolean compareTableData(DataSet srcData, DataSet destData) throws Exception {
      if (srcData != null && destData != null) {
         while (srcData.next() && destData.next()) {
            if (!this.compareRowCells(srcData, destData)) {
               return false;
            }
         }

         return true;
      } else {
         this.diffMap.put(this.tableName, "{src_dataset_isnull:" + (srcData != null) + "}{dst_dataset_isnull:" + (destData != null) + "}");
         return false;
      }
   }

   protected boolean compareRowCells(DataSet srcData, DataSet destData) throws Exception {
      JSONObject jsonObj = new JSONObject();

      for (String columnName : this.selectColumns) {
         if (!this.isEquals(srcData.getValue(columnName), destData.getValue(columnName))) {
            StringBuilder strBuff = new StringBuilder("{");
            if (MetaDataUtil.getTableDefinitionByName(this.tableName) != null) {
               for (String colName : MetaDataUtil.getTableDefinitionByName(this.tableName).getPrimaryKey().getColumnList()) {
                  strBuff.append(colName).append("=").append(srcData.getValue(colName)).append(",");
               }
            } else {
               Connection con = DBMigrationUtil.getSrcConnection();

               try {
                  for (String pkCol : RelationalAPI.getInstance().getDBAdapter().getPKColumnNameOfTheTable(this.tableName, con.getMetaData())) {
                     strBuff.append(pkCol).append("=").append(srcData.getValue(pkCol)).append(",");
                  }
               } finally {
                  if (con != null) {
                     con.close();
                  }
               }
            }

            strBuff.append("diff_column=").append(columnName);
            strBuff.append("}");
            jsonObj.put("tablename", this.tableName);
            jsonObj.put("columnname", columnName);
            jsonObj.put("sourcevalue", srcData.getValue(columnName));
            jsonObj.put("destvalue", destData.getValue(columnName));
            if (!DBMigrationUtil.getHandlerFactory().getSanityTestConf().isDiffIgnorable(this.tableName, jsonObj)) {
               this.diffMap.put(this.tableName, strBuff.toString());
               return false;
            }
         }
      }

      return true;
   }

   protected boolean isEquals(Object srcVal, Object dstVal) throws IOException {
      if (srcVal instanceof InputStream && dstVal instanceof InputStream) {
         return IOUtils.contentEquals((InputStream)srcVal, (InputStream)dstVal);
      } else {
         return srcVal == null ? dstVal == null : srcVal.equals(dstVal);
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object call() throws Exception {
      return this.call();
   }
}
