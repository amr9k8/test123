package com.adventnet.db.migration.report;

import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.migration.handler.DBMigrationHandlerFactory;
import com.adventnet.db.migration.notifier.ProgressNotifier;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.util.QueryUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DBMigrationStatusUpdater {
   private static final String DBM_PROCESS_STATS_TABLENAME = "DBMProcessStats";
   private static boolean isRetry = false;
   private static final Logger LOGGER = Logger.getLogger(DBMigrationStatusUpdater.class.getName());
   private static Map<String, DBMTableStatus> checkPointStatus = new ConcurrentHashMap<>();
   private static Map<String, DBMigrationStatusSummary> summaryMap = new ConcurrentHashMap<>();
   private static ProgressNotifier notifier = null;
   private static Queue<String> skippedTableNames = new ConcurrentLinkedQueue<>();
   private static boolean genSummary = false;
   private static List<String> systemTables = new ArrayList<>();

   public static void initialize(DBMigrationHandlerFactory handlerFactory) throws MetaDataException, SQLException, QueryConstructionException, InstantiationException, IllegalAccessException, ClassNotFoundException {
      notifier = handlerFactory.getProgressNotifier();
      String configuration = handlerFactory.getConfiguration("migration.summary.generate");
      genSummary = handlerFactory.getConfigurationAsBoolean("migration.summary.generate");
      createStatsTable(handlerFactory);
      systemTables.add("DBMProcessStats");
      systemTables.add("DBMStatus");
   }

   public static boolean isRetry() {
      return isRetry;
   }

   public static boolean proceedLevel1(String tableName) {
      boolean level1Completed = getResumeCheckPoint(tableName).isLevel1Completed();
      if (level1Completed) {
         notifyLevelCompletion(tableName, true);
      }

      return !level1Completed;
   }

   public static boolean proceedLevel2(String tableName, boolean notifyIfCompleted) {
      boolean tableSkipped = getResumeCheckPoint(tableName).isTableSkipped();
      boolean level2Completed = getResumeCheckPoint(tableName).isLevel2Completed();
      if (tableSkipped) {
         LOGGER.warning("Table creation skipped for table " + tableName + ". Hence ignoring level2 process.");
      }

      if (level2Completed && notifyIfCompleted) {
         notifyLevelCompletion(tableName, false);
      }

      return !level2Completed;
   }

   public static boolean isConstraintCreated(String tableName, String constraintName) {
      return getResumeCheckPoint(tableName).getLevel1CompletedKeysList().contains(constraintName)
         || getResumeCheckPoint(tableName).getLevel2CompletedKeysList().contains(constraintName);
   }

   public static boolean setTaskStartTime(String tableName) {
      DBMTableStatus resumeCheckPoint = getResumeCheckPoint(tableName);
      DBMigrationStatusSummary dbMigrationStatusSummary = summaryMap.get(tableName);
      if (dbMigrationStatusSummary == null) {
         dbMigrationStatusSummary = new DBMigrationStatusSummary(tableName);
         summaryMap.put(tableName, dbMigrationStatusSummary);
      }

      dbMigrationStatusSummary.setTaskStartTime();
      return true;
   }

   public static void setTaskEndTime(String tableName) {
      summaryMap.get(tableName).setTaskEndTime();
   }

   public static void setDataPopulationStartTime(String tableName) {
      summaryMap.get(tableName).setDataPopulationStartTime();
   }

   public static void setDataPopulationEndTime(String tableName) {
      summaryMap.get(tableName).setDataPopulationEndTime();
   }

   public static DBMigrationStatusUpdater.OperationStatus setTableCreationStartTime(String tableName) {
      DBMTableStatus resumeCheckPoint = getResumeCheckPoint(tableName);
      if (resumeCheckPoint.isTableSkipped()) {
         LOGGER.info("Tablecreation process skipped for table " + tableName);
         skippedTableNames.add(tableName);
         return DBMigrationStatusUpdater.OperationStatus.SKIPPED;
      } else if (!resumeCheckPoint.isLevel1Completed() && !resumeCheckPoint.isTableCreated()) {
         summaryMap.get(tableName).setTableCreationStartTime();
         notifier.startedProcessingTable(tableName);
         return DBMigrationStatusUpdater.OperationStatus.PROCEED;
      } else {
         LOGGER.info("Tablecreation process already completed for table " + tableName + " during previous migration.");
         notifier.startedProcessingTable(tableName);
         return DBMigrationStatusUpdater.OperationStatus.COMPLETED;
      }
   }

   public static Queue<String> getSkippedTableCreationList() {
      return skippedTableNames;
   }

   public static void setTableCreationEndTime(String tableName, Connection destConnection) throws QueryConstructionException, SQLException {
      getResumeCheckPoint(tableName).setTableCreated(true);
      summaryMap.get(tableName).setTableCreationEndTime();
      getResumeCheckPoint(tableName).addEntryInStatusTable(destConnection);
   }

   public static void markStartTimeForCreateConstraint(String tableName, String constraintName, boolean isTrigger) {
      summaryMap.get(tableName).markStartTimeForCreateConstraint(constraintName, isTrigger);
   }

   public static void markEndTimeForCreateConstraint(String tableName, String constraintName, boolean isLevel1, Connection destConnection) throws QueryConstructionException, SQLException {
      summaryMap.get(tableName).markEndTimeForCreateConstraint(constraintName);
      getResumeCheckPoint(tableName).updateStatusDetails(constraintName, destConnection, isLevel1);
   }

   public static void skipConstraintCreation(String tableName, String constraintName, boolean isLevel1, Connection destConnection) throws QueryConstructionException, SQLException {
      String columnName = null;
      String valueStr = null;
      LOGGER.warning("Adding skipped Constraint creation entry for " + tableName + " constraint name: " + constraintName);
      DBMTableStatus resumeCheckPoint = getResumeCheckPoint(tableName);
      resumeCheckPoint.appendConstraintKeyName(constraintName);
      columnName = "SKIPPED_CONSTRAINT_NAMES";
      valueStr = resumeCheckPoint.getSkippedConstraintKeys();
      resumeCheckPoint.updateStatusDetails(columnName, valueStr, destConnection);
   }

   public static void updateLevelSatusForDataBaseSchemaConf(String tableName, boolean isLevel1, Connection destConnection) throws QueryConstructionException, SQLException {
      LOGGER.info("Updating " + (isLevel1 ? "LEVEL1_STATUS" : "LEVEL2_STATUS") + " for table " + tableName);
      DBMTableStatus resumeCheckPoint = getResumeCheckPoint(tableName);
      if (isLevel1) {
         resumeCheckPoint.setLevel1Status(true);
      } else {
         resumeCheckPoint.setLevel2Status(true);
      }

      resumeCheckPoint.updateStatusDetails(isLevel1 ? "LEVEL1_STATUS" : "LEVEL2_STATUS", Boolean.TRUE, destConnection);
   }

   public static void updateLevelSatus(String tableName, boolean isLevel1, Connection destConnection) throws QueryConstructionException, SQLException {
      LOGGER.info("Updating " + (isLevel1 ? "LEVEL1_STATUS" : "LEVEL2_STATUS") + " for table " + tableName);
      DBMTableStatus resumeCheckPoint = getResumeCheckPoint(tableName);
      if (isLevel1) {
         resumeCheckPoint.setLevel1Status(true);
      } else {
         resumeCheckPoint.setLevel2Status(true);
      }

      resumeCheckPoint.updateStatusDetails(isLevel1 ? "LEVEL1_STATUS" : "LEVEL2_STATUS", Boolean.TRUE, destConnection);
      notifyLevelCompletion(tableName, isLevel1);
   }

   private static void notifyLevelCompletion(String tableName, boolean isLevel1) {
      if (isLevel1) {
         notifier.completedLevel1(tableName);
      } else {
         notifier.completedLevel2(tableName);
         notifier.completedProcessingTable(tableName);
      }
   }

   public static void generateSummaryReport() {
      if (genSummary) {
         for (String key : summaryMap.keySet()) {
            DBMigrationStatusSummary get = summaryMap.get(key);
            LOGGER.info(get.toString());
         }
      }
   }

   protected static void createStatsTable(DBMigrationHandlerFactory handlerFactory) throws MetaDataException, SQLException, QueryConstructionException {
      boolean isDisableResume = handlerFactory.getConfigurationAsBoolean("migration.resume.disable");
      LOGGER.info("isResume disabled :: " + isDisableResume);
      Connection destConnection = null;
      Connection srcConnection = null;
      Statement statement = null;
      DataSet ds = null;

      try {
         destConnection = DBMigrationUtil.getDestConnection();
         boolean tablePresentInDB = DBMigrationUtil.getDestDBAdapter().isTablePresentInDB(destConnection, null, "DBMStatus");
         if (tablePresentInDB) {
            LOGGER.log(Level.INFO, "DBMStatus is present in destination...");
            SelectQuery sq = new SelectQueryImpl(Table.getTable("DBMStatus"));
            sq.addSelectColumn(Column.getColumn(null, "*"));
            statement = destConnection.createStatement();
            ds = RelationalAPI.getInstance().executeQuery(DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getSQLForSelect(sq), destConnection);
            List<String> dbmStatusColumns = DBMigrationUtil.getDestDBAdapter().getColumnNames(destConnection, null, "DBMStatus");
            LOGGER.info("the cols in dest dbmstatus are : " + dbmStatusColumns);
            LOGGER.info("value is : " + dbmStatusColumns.stream().anyMatch("status"::equalsIgnoreCase));
            if (ds.next()) {
               LOGGER.log(Level.INFO, "data exists!");
               if (dbmStatusColumns.stream().anyMatch("status"::equalsIgnoreCase)
                  && ds.getAsString("STATUS") != null
                  && ds.getAsString("STATUS").equalsIgnoreCase("completed")) {
                  LOGGER.info("Given destination database is already a migrated one. Please try with new database ;)");
                  throwException("\nGiven destination database is already migrated one. Please try with new database ;)");
               }
            } else if (!dbmStatusColumns.stream().anyMatch("status"::equalsIgnoreCase)) {
               LOGGER.info("Given destination database is already a migrated one. Please try with new database ;)");
               throwException("\nGiven destination database is already migrated one. Please try with new database ;)");
            }
         }

         boolean isprocessStatTableExists = DBMigrationUtil.getDestDBAdapter().isTablePresentInDB(destConnection, null, "DBMProcessStats");
         if (!isDisableResume && isprocessStatTableExists) {
            LOGGER.info("Previous migration terminated abruptly, resuming DB migration.");
            notifier.printMessage("Previous migration terminated abruptly, resuming DB migration.");
            srcConnection = DBMigrationUtil.getSrcConnection();
            if (!DBMigrationUtil.getSrcDBAdapter().isTablePresentInDB(srcConnection, null, "DBMStatus")) {
               throwException(
                  "\nIt seems that, the product server started after previous migration. Hence migration resume stopped. Please retry with new destination database."
               );
            }

            isRetry = true;
            MetaDataUtil.addTableDefinition("Persistence", getStatusTableDef());
            SelectQuery sQuery = new SelectQueryImpl(Table.getTable("DBMProcessStats"));
            sQuery.addSelectColumn(Column.getColumn(null, "*"));
            LOGGER.info("Fetching checkpoints....");
            LOGGER.info("Fetching checkpoint query " + sQuery);
            statement = destConnection.createStatement();
            ds = executeQuery(DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getSQLForSelect(sQuery), statement);
            generateResumeCheckPoint(ds);
         } else {
            List tables = DBMigrationUtil.getDestDBAdapter().getTables(destConnection);
            boolean isDBEmpty = tables.isEmpty();
            LOGGER.info("tables present:: " + tables);
            if (!isDBEmpty) {
               if (!isprocessStatTableExists) {
                  notifier.printMessage("Destination DB is not empty!!! Please retry with new database.");
                  throw new IllegalArgumentException("Destination DB is not empty!!! Please retry with new database.");
               }

               notifier.printMessage("Forcefully reinitializing destination database.");
               DBMigrationUtil.getDestDBAdapter().dropAllTables(destConnection, false);
            }

            TableDefinition td = getStatusTableDef();
            DBMigrationUtil.getDestDBAdapter().createTable(destConnection.createStatement(), td, null);
            LOGGER.info("DBMProcessStats created");
            MetaDataUtil.addTableDefinition("Persistence", td);
         }
      } finally {
         if (ds != null) {
            ds.close();
         }

         if (statement != null) {
            statement.close();
         }

         if (destConnection != null) {
            destConnection.close();
         }

         if (srcConnection != null) {
            srcConnection.close();
         }
      }
   }

   private static void throwException(String errorMessage) {
      notifier.printMessage(errorMessage);
      throw new IllegalArgumentException(errorMessage);
   }

   public static void migrationFailed() {
      isRetry = true;
   }

   private static DataSet executeQuery(String sql, Statement stmt) throws SQLException, QueryConstructionException {
      if (sql == null) {
         throw new QueryConstructionException("SQL String cannot be NULL");
      } else {
         LOGGER.log(Level.FINE, "Select Query to be executed: " + sql);
         ResultSetAdapter rs = DBMigrationUtil.getDestDBAdapter().executeQuery(stmt, sql);
         return new DataSet(rs, stmt);
      }
   }

   private static TableDefinition getStatusTableDef() throws MetaDataException {
      TableDefinition td = new TableDefinition();
      PrimaryKeyDefinition pk = new PrimaryKeyDefinition();
      td.setTableName("DBMProcessStats");
      ColumnDefinition colDef = new ColumnDefinition();
      colDef.setColumnName("TABLE_NAME");
      colDef.setDataType("CHAR");
      colDef.setMaxLength(255);
      td.addColumnDefinition(colDef);
      pk.setTableName(td.getTableName());
      pk.setName(td.getTableName() + "_PK");
      pk.addColumnName("TABLE_NAME");
      td.setPrimaryKey(pk);
      ColumnDefinition c1 = new ColumnDefinition();
      c1.setColumnName("LEVEL1_QUERY_KEYS");
      c1.setDataType("CHAR");
      c1.setMaxLength(-1);
      c1.setNullable(true);
      td.addColumnDefinition(c1);
      ColumnDefinition c2 = new ColumnDefinition();
      c2.setColumnName("LEVEL1_STATUS");
      c2.setDataType("BOOLEAN");
      c2.setNullable(false);
      c2.setDefaultValue(false);
      td.addColumnDefinition(c2);
      ColumnDefinition c3 = new ColumnDefinition();
      c3.setColumnName("LEVEL2_QUERY_KEYS");
      c3.setDataType("CHAR");
      c3.setMaxLength(-1);
      c3.setNullable(true);
      td.addColumnDefinition(c3);
      ColumnDefinition c4 = new ColumnDefinition();
      c4.setColumnName("LEVEL2_STATUS");
      c4.setDataType("BOOLEAN");
      c4.setNullable(false);
      c4.setDefaultValue(false);
      td.addColumnDefinition(c4);
      ColumnDefinition c5 = new ColumnDefinition();
      c5.setColumnName("SKIPPED_PROCESS_TABLE");
      c5.setDataType("BOOLEAN");
      c5.setNullable(false);
      c5.setDefaultValue(false);
      td.addColumnDefinition(c5);
      ColumnDefinition c6 = new ColumnDefinition();
      c6.setColumnName("SKIPPED_CONSTRAINT_NAMES");
      c6.setDataType("CHAR");
      c6.setMaxLength(-1);
      c6.setNullable(true);
      td.addColumnDefinition(c6);
      td.setModuleName("Persistence");
      return td;
   }

   protected static void generateResumeCheckPoint(DataSet ds) throws SQLException {
      notifier.printMessage("Locating migration resume checkpoint...");

      while (ds.next()) {
         String tableName = ds.getAsString("TABLE_NAME");
         DBMTableStatus status = new DBMTableStatus(tableName);
         status.setTableCreated(true);
         status.setEntryAddedInTable(true);
         status.setLevel1KeyNames(ds.getAsString("LEVEL1_QUERY_KEYS"));
         status.setLevel2KeyNames(ds.getAsString("LEVEL2_QUERY_KEYS"));
         status.setLevel1Status(ds.getAsBoolean("LEVEL1_STATUS"));
         status.setLevel2Status(ds.getAsBoolean("LEVEL2_STATUS"));
         status.setSkipTableCreation(ds.getAsBoolean("SKIPPED_PROCESS_TABLE"));
         checkPointStatus.put(tableName, status);
      }
   }

   public static DBMTableStatus getResumeCheckPoint(String tableName) {
      DBMTableStatus status = checkPointStatus.get(tableName);
      if (status == null) {
         for (String key : checkPointStatus.keySet()) {
            if (tableName.toLowerCase(Locale.ENGLISH).equals(key.toLowerCase(Locale.ENGLISH))) {
               status = checkPointStatus.get(key);
            }
         }

         status = status == null ? new DBMTableStatus(tableName) : status;
         checkPointStatus.put(tableName, status);
      }

      return status;
   }

   public static boolean isAlreadyMigrated(String tableName) {
      DBMTableStatus status = checkPointStatus.get(tableName);
      if (status != null) {
         if (status.isLevel1Completed() && status.isLevel2Completed()) {
            LOGGER.log(Level.WARNING, "Table [{0}] already migrated during previous migration try, hence skipping migration", tableName);
            return true;
         }

         LOGGER.log(Level.WARNING, "Previous migration for table [{0}] is incomplete, hence resuming migration.", tableName);
      }

      return false;
   }

   public static void skipTableCreation(Collection<String> tableNames) throws QueryConstructionException, SQLException {
      Connection destConnection = null;

      try {
         destConnection = DBMigrationUtil.getDestConnection();

         for (String tableName : tableNames) {
            skipTableCreation(tableName, destConnection);
         }
      } finally {
         if (destConnection != null) {
            destConnection.close();
         }
      }
   }

   public static void skipTableCreation(String tableName, Connection destConnection) throws QueryConstructionException, SQLException {
      LOGGER.warning("Adding skipped table entry for " + tableName);
      DBMTableStatus resumeCheckPoint = getResumeCheckPoint(tableName);
      resumeCheckPoint.setSkipTableCreation(true);
      resumeCheckPoint.addEntryInStatusTable(destConnection);
      List<String> columnNames = Arrays.asList("SKIPPED_PROCESS_TABLE", "LEVEL1_STATUS", "LEVEL2_STATUS");
      Map<String, Object> columnVsValue = new HashMap<>();
      columnVsValue.put("SKIPPED_PROCESS_TABLE", Boolean.TRUE);
      columnVsValue.put("LEVEL1_STATUS", Boolean.TRUE);
      columnVsValue.put("LEVEL2_STATUS", Boolean.TRUE);
      resumeCheckPoint.updateStatusDetails(columnNames, columnVsValue, destConnection);
   }

   public static void updateMetaDataForSkippedOperations(Connection destConnection) throws QueryConstructionException, SQLException {
      Statement statement = null;

      try {
         statement = destConnection.createStatement();
         SelectQuery sQuery = new SelectQueryImpl(Table.getTable("DBMProcessStats"));
         sQuery.addSelectColumn(Column.getColumn("DBMProcessStats", "TABLE_NAME"));
         Criteria criteria = new Criteria(Column.getColumn("DBMProcessStats", "SKIPPED_PROCESS_TABLE"), true, 0);
         List<Table> tabList = new ArrayList<>();
         tabList.add(Table.getTable("DBMProcessStats"));
         QueryUtil.setTypeForCriteria(criteria, tabList);
         sQuery.setCriteria(criteria);
         DerivedColumn skippedTables = new DerivedColumn("TABLE_NAME", sQuery);
         String updateSQL = DBMigrationUtil.getDestDBAdapter()
            .getSQLGenerator()
            .getSQLForDelete("TableDetails", new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), skippedTables, 8));
         int executeUpdate = statement.executeUpdate(updateSQL);
         LOGGER.info(updateSQL);
         LOGGER.warning("MetaData in TableDetails table updated for skipped tables. Updated rows :: " + executeUpdate);
      } finally {
         if (statement != null) {
            statement.close();
         }
      }
   }

   public static List<String> getSystemTableNames() {
      return systemTables;
   }

   public static void reinitializeStatus() {
      DBMTableStatus.initialize();
      checkPointStatus.clear();
      isRetry = false;
      summaryMap.clear();
      notifier = null;
      skippedTableNames = new ConcurrentLinkedQueue<>();
      genSummary = false;
      systemTables = new ArrayList<>();
   }

   public static enum OperationStatus {
      SKIPPED,
      PROCEED,
      COMPLETED;
   }
}
