package com.adventnet.db.migration.adapter;

import com.adventnet.db.archive.TableArchiverUtil;
import com.adventnet.db.migration.fkgraph.HierarchyProcessor;
import com.adventnet.db.migration.handler.DBMigrationHandlerFactory;
import com.adventnet.db.migration.handler.DBMigrationPrePostHandler;
import com.adventnet.db.migration.handler.DCMigrationHandler;
import com.adventnet.db.migration.report.DBMigrationStatusUpdater;
import com.adventnet.db.migration.task.DBMigrationTask;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.util.CreateSchema;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.SchemaBrowserUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.sql.DataSource;

public class DBMigrationAdapter implements DBMAdapter {
   private static final Logger LOGGER = Logger.getLogger(DBMigrationAdapter.class.getName());
   ExecutorService migrationWorkerPool = null;
   DBMigrationHandlerFactory handlerFactory = null;
   HierarchyProcessor hierarchyProcessor = null;
   CreateSchema createSchema = null;

   @Override
   public void initialize(DBMigrationHandlerFactory handlerFactory) throws Exception {
      this.handlerFactory = handlerFactory;
      this.migrationWorkerPool = Executors.newFixedThreadPool(handlerFactory.getWorkerPoolSize());
   }

   private List<Long> getTableIDsOfDC(String givendcType, Statement stmt) throws DataAccessException, MetaDataException, QueryConstructionException, SQLException {
      List<Long> tableIds = new ArrayList<>();
      Map<String, Map<String, List<ColumnDefinition>>> map = SchemaBrowserUtil.getAllDynamicColumnDetails();
      Map<String, List<ColumnDefinition>> childMap = map.get(givendcType);
      List<String> tableNames = new ArrayList<>();
      if (childMap.size() > 0) {
         for (String tabName : childMap.keySet()) {
            tableNames.add(tabName);
         }

         Criteria criteria = new Criteria(new Column("TableDetails", "TABLE_NAME"), tableNames.toArray(), 8);
         DataObject dobj = DataAccess.get("TableDetails", criteria);
         Iterator itr = dobj.getRows("TableDetails");
         Row row = null;

         while (itr.hasNext()) {
            row = (Row)itr.next();
            tableIds.add((Long)row.get(1));
         }
      }

      LOGGER.info("fetched table id:: " + tableIds);
      return tableIds;
   }

   private void flushDestinationDBConnections() throws Exception {
      DataSourceManager.flushDataSource(DBMigrationUtil.getDestDBType().toString().toLowerCase(Locale.ENGLISH));
   }

   @Override
   public void migrateDataBase(DataSource srcDataSource, DataSource destDataSource) throws Exception {
      try {
         for (DBMigrationPrePostHandler preHandler : DBMigrationHandlerFactory.getPrePostHandlers()) {
            preHandler.preHandle();
         }

         Connection destConn = null;
         Statement stmt = null;

         try {
            destConn = DBMigrationUtil.getDestConnection();
            stmt = destConn.createStatement();
            Map<String, DCMigrationHandler> dcmHandlers = DBMigrationHandlerFactory.getDCMHandlers();

            for (String dcType : dcmHandlers.keySet()) {
               DCMigrationHandler preHandler = dcmHandlers.get(dcType);
               preHandler.preInvokeForDynamicColumns(DBMigrationUtil.getDestDBAdapter(), destConn, this.getTableIDsOfDC(dcType, stmt));
            }

            this.createSchema = new CreateSchema(destDataSource);
            this.createSchemaAndMigrateTable(this.createSchema);
            this.handlerFactory.getProgressNotifier().printMessage("Going to create FKs for tables in DatabaseSchema.conf");
            this.createSchemaConfTableConstraints(this.createSchema);
            this.shutdownWorkerPool(false);
            dcmHandlers = DBMigrationHandlerFactory.getDCMHandlers();

            for (String dcType : dcmHandlers.keySet()) {
               DCMigrationHandler postHandler = dcmHandlers.get(dcType);
               postHandler.postInvokeForDynamicColumns(DBMigrationUtil.getDestDBAdapter(), destConn, this.getTableIDsOfDC(dcType, stmt));
            }
         } finally {
            if (stmt != null) {
               stmt.close();
            }

            if (destConn != null) {
               destConn.close();
            }
         }

         this.flushDestinationDBConnections();

         for (DBMigrationPrePostHandler postHandler : DBMigrationHandlerFactory.getPrePostHandlers()) {
            postHandler.postHandle();
         }
      } catch (Exception var13) {
         this.handlerFactory.getProgressNotifier().printMessage("\nStopping all running tasks forcibly");
         DBMigrationStatusUpdater.migrationFailed();
         this.handlerFactory.getProgressNotifier().migrationStopped();
         this.shutdownWorkerPool(true);
         throw var13;
      }
   }

   private List<String> removeProcessedTables(List<String> allTableNameFromSourceDB, List<String> tableNamesToBeIgnored) {
      Set<String> tableNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      tableNames.addAll(allTableNameFromSourceDB);
      tableNames.removeAll(tableNamesToBeIgnored);
      List<String> tablesToBeMigrated = new ArrayList<>();
      tablesToBeMigrated.addAll(tableNames);
      return tablesToBeMigrated;
   }

   @Override
   public void migrateTablesExcept(List<String> tableNamesToBeIgnored) throws Exception {
      List<String> allTableNameFromSourceDB = this.getAllTableNameFromSourceDB();
      this.removeSkippedTableNames(allTableNameFromSourceDB);
      allTableNameFromSourceDB = this.removeProcessedTables(allTableNameFromSourceDB, tableNamesToBeIgnored);
      this.migrateTables(allTableNameFromSourceDB, true);
   }

   @Override
   public void migrateTables(List<String> tableNames) throws Exception {
      try {
         this.migrateTables(tableNames, false);
         this.shutdownWorkerPool(false);
         this.flushDestinationDBConnections();

         for (DBMigrationPrePostHandler postHandler : DBMigrationHandlerFactory.getPrePostHandlers()) {
            postHandler.postHandle();
         }
      } catch (Exception var4) {
         this.handlerFactory.getProgressNotifier().printMessage("\nStopping all running tasks forcibly");
         DBMigrationStatusUpdater.migrationFailed();
         this.handlerFactory.getProgressNotifier().migrationStopped();
         this.shutdownWorkerPool(true);
         throw var4;
      }
   }

   protected void migrateTables(List<String> tableNames, boolean skipPreHandlers) throws Exception {
      if (!skipPreHandlers) {
         for (DBMigrationPrePostHandler preHandler : DBMigrationHandlerFactory.getPrePostHandlers()) {
            preHandler.preHandle();
         }
      }

      tableNames = Collections.unmodifiableList(tableNames);
      this.handlerFactory.getProgressNotifier().migrationStarted();
      this.handlerFactory.getProgressNotifier().initialize(tableNames, tableNames.size());
      DBMigrationRetryQueryQueue.initialize();
      LOGGER.info("List of table name to be migrated..." + tableNames);
      this.handlerFactory.getProgressNotifier().startedLevel1Process();
      this.createTableAndMigrateData(tableNames);
      this.waitForTaskCompletion();
      this.handlerFactory.getProgressNotifier().completedLevel1Process();
      this.handlerFactory.getProgressNotifier().startedLevel2Process();
      this.createAllFKConstraints(tableNames);
      this.waitForTaskCompletion();
      this.executeAllRetryQueriesOfMickeyTable();
      this.waitForTaskCompletion();
      this.handlerFactory.getProgressNotifier().completedLevel2Process();
      this.handlerFactory.getProgressNotifier().printMessage("\nTotal no of FKs retries attempted ::: " + DBMigrationRetryQueryQueue.getTotalRetryFKCount());
   }

   public static List<String> tablesToBeMigrated() throws SQLException {
      Connection con = null;
      List<String> allTableNames = null;

      try {
         con = DBMigrationUtil.getDestConnection();
         allTableNames = DBMigrationUtil.getDestDBAdapter().getTables(con);

         for (String sysTable : DBMigrationStatusUpdater.getSystemTableNames()) {
            allTableNames.remove(sysTable);
            allTableNames.remove(sysTable.toLowerCase(Locale.ENGLISH));
         }
      } catch (Exception var7) {
         LOGGER.severe("Exception while fetching tableNames from destination database. " + var7.getMessage());
      } finally {
         if (con != null) {
            con.close();
         }
      }

      return allTableNames;
   }

   public void createArchiveTable(String tableName, TableDefinition tableDef) throws Exception {
      LOGGER.info("Going to create Archive table ::: " + tableName);
      this.submitTaskInWorkerPool(
         new DBMigrationTask(
            tableName,
            tableDef.getTableName(),
            (TableDefinition)tableDef.cloneWithoutFK(),
            DBMigrationTask.ARCHIVE_TABLE.LEVEL1,
            this.migrationWorkerPool,
            this.handlerFactory
         )
      );
   }

   @Override
   public void createMickeyTable(String tableName, TableDefinition tableDef) throws Exception {
      LOGGER.info("Going to create table ::: " + tableName);
      this.submitTaskInWorkerPool(new DBMigrationTask(tableName, tableDef, DBMigrationTask.MICKEY_TABLE.LEVEL1, this.migrationWorkerPool, this.handlerFactory));
   }

   @Override
   public void createMickeyTableConstraints(String tableName, TableDefinition tableDef) throws Exception {
      LOGGER.info("Going to create constraint for table ::: " + tableName);
      this.submitTaskInWorkerPool(new DBMigrationTask(tableName, tableDef, DBMigrationTask.MICKEY_TABLE.LEVEL2, this.migrationWorkerPool, this.handlerFactory));
   }

   @Override
   public void createNonMickeyTable(String tableName) {
      this.submitTaskInWorkerPool(new DBMigrationTask(tableName, DBMigrationTask.NON_MICKEY_TABLE.LEVEL1, this.migrationWorkerPool, this.handlerFactory));
   }

   @Override
   public void createNonMickeyTableConstraints(String tableName) {
      LOGGER.info("Trying to create constraints for non mickey tables.");
      this.submitTaskInWorkerPool(new DBMigrationTask(tableName, DBMigrationTask.NON_MICKEY_TABLE.LEVEL2, this.migrationWorkerPool, this.handlerFactory));
   }

   private void createSchemaAndMigrateTable(CreateSchema createSchema) throws Exception {
      List<String> createdTableList = this.createSchemaConfTable(createSchema);
      LOGGER.info("Tables handled by database_schema.conf ::: " + createdTableList);
      this.migrateTablesExcept(createdTableList);
      this.createContraints(createSchema);
   }

   @Override
   public List<String> createSchemaConfTable(CreateSchema createSchema) throws Exception {
      Set<String> moduleNames = MetaDataUtil.getAllModuleNames();
      Queue<String> createdTableList = new ConcurrentLinkedQueue<>();

      for (String moduleName : moduleNames) {
         this.createSchemaConfTable(moduleName, createSchema, createdTableList);
      }

      this.waitForTaskCompletion();
      return new ArrayList<>(createdTableList);
   }

   public void createContraints(CreateSchema createSchema) throws Exception {
      for (String moduleName : MetaDataUtil.getAllModuleNames()) {
         LOGGER.info("Processing DatabaseSchema.conf constraints for module " + moduleName);
         this.submitTaskInWorkerPool(
            new DBMigrationTask(
               moduleName, createSchema, DBMigrationTask.DATABASE_SCHEMA_CONF.LEVEL1, this.migrationWorkerPool, null, true, this.handlerFactory
            )
         );
      }

      this.waitForTaskCompletion();
   }

   protected void createSchemaConfTable(String moduleName, CreateSchema createSchema, Queue<String> createdTableNames) {
      LOGGER.info("Processing DatabaseSchema.conf for module " + moduleName);
      this.submitTaskInWorkerPool(
         new DBMigrationTask(
            moduleName, createSchema, DBMigrationTask.DATABASE_SCHEMA_CONF.LEVEL1, this.migrationWorkerPool, createdTableNames, false, this.handlerFactory
         )
      );
   }

   @Override
   public void createSchemaConfTableConstraints(CreateSchema createSchema) throws Exception {
      for (String moduleName : MetaDataUtil.getAllModuleNames()) {
         LOGGER.info("Processing DatabaseSchema.conf for module " + moduleName);
         this.createSchemaConfTableConstraints(moduleName, createSchema);
      }

      this.waitForTaskCompletion();
   }

   @Override
   public void createSchemaConfTableConstraints(String moduleName, CreateSchema createSchema) {
      this.submitTaskInWorkerPool(
         new DBMigrationTask(moduleName, createSchema, DBMigrationTask.DATABASE_SCHEMA_CONF.LEVEL2, this.migrationWorkerPool, null, false, this.handlerFactory)
      );
   }

   @Override
   public boolean isSkippedTable(String tableName) {
      return this.handlerFactory.getSkippedTableList().contains(tableName);
   }

   protected void createTableAndMigrateData(List<String> tableNameList) throws Exception {
      int i = 1;

      for (String tabName : tableNameList) {
         String tableName = this.getDefinedTableName(tabName);
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
         LOGGER.info("isTableDefinition identified for table - " + tableName + " ::: " + (tableDef != null));
         if (tableDef != null) {
            if (tableDef.isTemplate() && (!tableDef.isTemplate() || tableName.equalsIgnoreCase(tableDef.getTableName()))) {
               LOGGER.info("Template table physically not created, hence ignoring template table [" + tabName + "].");
            } else {
               this.createMickeyTable(tableName, tableDef);
            }
         } else if (TableArchiverUtil.isArchiveTableExists(tableName)) {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(TableArchiverUtil.getActualTable(tableName));
            if (td == null) {
               throw new MetaDataException("Original table can not be found for the archive table:: " + tableName);
            }

            this.createArchiveTable(tableName, td);
            DBMigrationUtil.addArchiveTable(tableName);
         } else if (this.handlerFactory.processNonMickeyTables() && tableName != null && tableName.equalsIgnoreCase(tabName)) {
            LOGGER.info("Couldn't find TableDefinition for table [" + tabName + "], hence adding table name to non mickey table list.");
            this.createNonMickeyTable(tabName);
         } else {
            LOGGER.severe("Ignoring NON_MICKEY_TABLE " + tabName + " from migration.");
            this.handlerFactory.getProgressNotifier().completedLevel1(tableName);
         }
      }
   }

   protected void createAllFKConstraints(List<String> tableNameList) throws Exception {
      Set<String> submittedNames = new TreeSet<>();
      Boolean fkHierarchy = this.handlerFactory.getConfigurationAsBoolean("create.order.fk.hierarchy");
      String dbSpecificFKGraphProp = "create.order." + DBMigrationUtil.getDestDBType().toString().toLowerCase(Locale.ENGLISH) + ".fk.hierarchy";
      if (this.handlerFactory.getConfiguration(dbSpecificFKGraphProp) != null) {
         fkHierarchy = this.handlerFactory.getConfigurationAsBoolean(dbSpecificFKGraphProp);
      }

      if (fkHierarchy) {
         this.hierarchyProcessor = new HierarchyProcessor(tableNameList, DBMigrationUtil.getSrcDataSource(), DBMigrationUtil.getSrcDBAdapter());
         LOGGER.info("create.order.fk.hierarchy is true");
         this.handlerFactory
            .getProgressNotifier()
            .printMessage("Foreign key creation happening based on tables hierarchy. This may take some time. Please wait.\n");
         LOGGER.info("FK creation will be processed based on the tables hierarchy order.");

         for (Set<String> nextMatrixRowElements : this.hierarchyProcessor.getLevels()) {
            this.processFKContraints(nextMatrixRowElements, submittedNames);
            this.waitForTaskCompletion();
         }

         List<String> unProcessedNames = new ArrayList<>(tableNameList);
         unProcessedNames.removeAll(submittedNames);
         this.processFKContraints(unProcessedNames, submittedNames);
      } else {
         this.processFKContraints(tableNameList, submittedNames);
      }
   }

   protected void processFKContraints(Collection<String> tableNames, Set<String> submittedNames) throws Exception {
      List<String> archivedTableNames = DBMigrationUtil.getArchiveTables();

      for (String tabName : tableNames) {
         String tableName = this.getDefinedTableName(tabName);
         if (!submittedNames.contains(tableName)) {
            TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
            submittedNames.add(tableName);
            if (tableDef == null || tableDef.isTemplate() && tableName.equals(tableDef.getTableName())) {
               if (!archivedTableNames.contains(tableName)) {
                  if (this.handlerFactory.processNonMickeyTables()) {
                     this.createNonMickeyTableConstraints(tableName);
                  } else {
                     LOGGER.severe("Ignoring NON_MICKEY_TABLE " + tabName + " from FK creation.");
                     this.handlerFactory.getProgressNotifier().completedLevel2(tableName);
                  }
               }
            } else {
               this.createMickeyTableConstraints(tableName, tableDef);
            }
         }
      }
   }

   protected void executeAllRetryQueriesOfMickeyTable() throws InterruptedException, CloneNotSupportedException, MetaDataException, ExecutionException {
      Set<String> tableNamesHasFKRetryQuries = DBMigrationRetryQueryQueue.getTableNamesHasFKRetryQuries();
      LOGGER.info("List of table names which needs FK triggers ::: " + tableNamesHasFKRetryQuries);

      for (String tableName : tableNamesHasFKRetryQuries) {
         LOGGER.info("Going to create trigger for table ::: " + tableName);
         this.submitTaskInWorkerPoolAndWait(
            new DBMigrationTask(
               tableName,
               MetaDataUtil.getTableDefinitionByName(tableName),
               DBMigrationTask.MICKEY_TABLE.CREATE_FK_TRIGGER,
               this.migrationWorkerPool,
               this.handlerFactory
            )
         );
      }

      this.waitForTaskCompletion();
      Map<String, Queue<ForeignKeyDefinition>> retryFKQueue = DBMigrationRetryQueryQueue.getRetryFKQueue();

      for (String tableName : retryFKQueue.keySet()) {
         this.submitTaskInWorkerPoolAndWait(
            new DBMigrationTask(
               tableName,
               MetaDataUtil.getTableDefinitionByName(tableName),
               DBMigrationTask.MICKEY_TABLE.RETRY_FAILED_FK,
               this.migrationWorkerPool,
               this.handlerFactory
            )
         );
      }

      for (String tableName : DBMigrationRetryQueryQueue.getTableNamesHasFKIndexRetryQuries()) {
         this.submitTaskInWorkerPool(
            new DBMigrationTask(
               tableName,
               MetaDataUtil.getTableDefinitionByName(tableName),
               DBMigrationTask.MICKEY_TABLE.CREATE_FK_INDEX,
               this.migrationWorkerPool,
               this.handlerFactory
            )
         );
      }

      this.waitForTaskCompletion();
   }

   protected void removeSkippedTableNames(List<String> tableNameList) throws QueryConstructionException, SQLException {
      Set<String> tableSkipList = this.handlerFactory.getSkippedTableList();
      if (!tableSkipList.isEmpty()) {
         LOGGER.info("Skipping tables [" + tableSkipList + "] from DBMigration process");
         List<String> tablesToBeRemoved = new ArrayList<>();

         for (String tabName : tableNameList) {
            Iterator<String> itr = tableSkipList.iterator();

            while (itr.hasNext()) {
               String tabPattern = itr.next().trim();
               Pattern pattern = Pattern.compile(tabPattern, 2);
               if (pattern.matcher(tabName).matches()) {
                  tablesToBeRemoved.add(tabName);
                  break;
               }
            }
         }

         tableNameList.removeAll(tablesToBeRemoved);
         this.handlerFactory.addToSkipList(tablesToBeRemoved);
      }
   }

   protected void submitTaskInWorkerPool(DBMigrationTask task) {
      this.migrationWorkerPool.submit(task);
   }

   protected Boolean submitTaskInWorkerPoolAndWait(DBMigrationTask task) throws InterruptedException, ExecutionException {
      return this.migrationWorkerPool.submit(task).get();
   }

   @Override
   public void waitForTaskCompletion() throws InterruptedException {
      LOGGER.info("Waiting for Task completion");
      int threshold = 0;

      while (((ThreadPoolExecutor)this.migrationWorkerPool).getActiveCount() != 0 || ((ThreadPoolExecutor)this.migrationWorkerPool).getQueue().size() != 0) {
         this.checkForPoolShutdown();
         if (threshold % 30 == 0) {
            LOGGER.info("Total no of active workers ::: " + ((ThreadPoolExecutor)this.migrationWorkerPool).getActiveCount());
            LOGGER.info("Total no of pending tasks  ::: " + ((ThreadPoolExecutor)this.migrationWorkerPool).getQueue().size());
            threshold = 0;
         }

         threshold++;
         Thread.sleep(1000L);
      }

      this.checkForPoolShutdown();
   }

   private void checkForPoolShutdown() throws InterruptedException {
      if (this.migrationWorkerPool.isShutdown()) {
         String awaitTime = this.handlerFactory.getConfiguration("shutdown.await.time", "30");
         this.migrationWorkerPool.awaitTermination(Long.parseLong(awaitTime), TimeUnit.SECONDS);
         throw new InterruptedException("WorkerPOOL execution terminated forcibly...");
      }
   }

   @Override
   public void shutdownWorkerPool(boolean forcibly) throws Exception {
      if (!forcibly) {
         this.migrationWorkerPool.shutdown();
         this.waitForWorkerPoolShutdown();
      } else {
         this.migrationWorkerPool.shutdownNow();
      }
   }

   protected void waitForWorkerPoolShutdown() throws InterruptedException {
      while (!this.migrationWorkerPool.isTerminated()) {
         Thread.sleep(1000L);
      }
   }

   private String getDefinedTableName(String tableName) {
      try {
         return MetaDataUtil.getDefinedTableName(tableName);
      } catch (MetaDataException var3) {
         return tableName;
      }
   }

   private List<String> getAllTableNameFromSourceDB() throws MetaDataException, DataAccessException, SQLException {
      Connection conn = null;

      List var3;
      try {
         conn = DBMigrationUtil.getSrcConnection();
         List<String> tableNameList = DBMigrationUtil.getSrcDBAdapter().getTables(conn);
         var3 = tableNameList;
      } finally {
         if (conn != null) {
            conn.close();
         }
      }

      return var3;
   }
}
