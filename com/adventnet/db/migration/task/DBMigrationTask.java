package com.adventnet.db.migration.task;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.mssql.MssqlDBAdapter;
import com.adventnet.db.adapter.mssql.MssqlSQLGenerator;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.migration.adapter.DBMigrationRetryQueryQueue;
import com.adventnet.db.migration.handler.DBMigrationHandler;
import com.adventnet.db.migration.handler.DBMigrationHandlerFactory;
import com.adventnet.db.migration.handler.NonMickeyTablesMigrationHandler;
import com.adventnet.db.migration.report.DBMigrationStatusUpdater;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.util.CreateSchema;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.template.TemplateUtil;
import com.zoho.cp.LogicalConnection;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DBMigrationTask implements Callable<Boolean> {
   private Logger logger = null;
   private String tableName = null;
   private String moduleName = null;
   private CreateSchema createSchema = null;
   private TaskType taskType = null;
   private TableDefinition tableDef = null;
   private TableDefinition templateTableDef = null;
   private ExecutorService executerPool = null;
   private Queue<String> tablesCreatedUsingSchemaConf = null;
   private DBMigrationHandlerFactory handlerFactory = null;
   boolean waitForStatusUpdate = false;
   private String liveTableName = null;
   private boolean createContraints;

   public DBMigrationTask(String tabName, TableDefinition tabDef, TaskType type, ExecutorService workerPool, DBMigrationHandlerFactory handlerFactory) throws CloneNotSupportedException, MetaDataException {
      this.executerPool = workerPool;
      this.tableName = tabName;
      this.initializeLogger(this.tableName);
      this.taskType = type;
      this.setTableDefinition(tabDef);
      this.handlerFactory = handlerFactory;
   }

   public DBMigrationTask(
      String tabName, String liveTableName, TableDefinition tabDef, TaskType type, ExecutorService workerPool, DBMigrationHandlerFactory handlerFactory
   ) throws CloneNotSupportedException, MetaDataException {
      this.executerPool = workerPool;
      this.tableName = tabName;
      this.liveTableName = liveTableName;
      this.initializeLogger(this.tableName);
      this.taskType = type;
      this.setTableDefinition(tabDef);
      this.handlerFactory = handlerFactory;
   }

   public DBMigrationTask(
      String module,
      CreateSchema cSchema,
      TaskType type,
      ExecutorService workerPool,
      Queue<String> createdTableNames,
      boolean createContraints,
      DBMigrationHandlerFactory handlerFactory
   ) {
      this.executerPool = workerPool;
      this.createSchema = cSchema;
      this.moduleName = module;
      this.initializeLogger(module + "_DatabaseSchema");
      this.taskType = type;
      this.tablesCreatedUsingSchemaConf = createdTableNames;
      this.createContraints = createContraints;
      this.handlerFactory = handlerFactory;
   }

   public DBMigrationTask(String tabName, TaskType type, ExecutorService workerPool, DBMigrationHandlerFactory handlerFactory) {
      this.executerPool = workerPool;
      this.tableName = tabName;
      this.initializeLogger(this.tableName);
      this.taskType = type;
      this.handlerFactory = handlerFactory;
   }

   private void initializeLogger(String loggerName) {
      this.logger = Logger.getLogger(loggerName);
   }

   private void setTableDefinition(TableDefinition tabDef) throws CloneNotSupportedException, MetaDataException {
      try {
         if (tabDef.isTemplate()) {
            String templateName = MetaDataUtil.getTemplateHandler(tabDef.getModuleName()).getTemplateName(this.tableName);
            String instanceId = this.tableName.substring(templateName.length() + 1, this.tableName.length());
            this.templateTableDef = tabDef;
            this.logger.info("tableName ::: " + this.tableName + "\t templateName ::: " + templateName + "\t instanceId ::: " + instanceId);
            this.tableDef = TemplateUtil.createTableDefnForTemplateInstance(this.templateTableDef, instanceId);
            this.tableName = this.tableDef.getTableName();
            this.logger.fine("Template table definition ::: " + this.tableDef);
         } else {
            this.tableDef = tabDef;
         }

         this.moduleName = this.tableDef.getModuleName();
      } catch (NullPointerException var4) {
         this.logger.log(Level.SEVERE, "Exception while initializing TableDefinition " + this.tableName, (Throwable)var4);
         throw var4;
      }
   }

   public Boolean call() throws Exception {
      Connection srcConnection = null;
      Connection destConnection = null;

      try {
         srcConnection = DBMigrationUtil.getSrcConnection();
         destConnection = DBMigrationUtil.getDestConnection();
         if (this.taskType instanceof DBMigrationTask.MICKEY_TABLE) {
            this.migrateMickeyTable(srcConnection, destConnection);
         } else if (this.taskType instanceof DBMigrationTask.DATABASE_SCHEMA_CONF) {
            this.migrateSchemaConfTables(srcConnection, destConnection);
         } else if (this.taskType instanceof DBMigrationTask.NON_MICKEY_TABLE) {
            this.migrateNonMickeyTables(srcConnection, destConnection);
         } else {
            if (!(this.taskType instanceof DBMigrationTask.ARCHIVE_TABLE)) {
               this.logger.severe("Unknown TaskType " + this.taskType + " Specifide...");
               throw new IllegalArgumentException("Unknown TaskType " + this.taskType + " Specifide...");
            }

            this.migrateArchiveTables(srcConnection, destConnection);
         }

         this.logger.info("..............Migration " + this.taskType + " completed...............");
      } catch (Exception var8) {
         this.logger.log(Level.SEVERE, "Exception occured while migrating table " + this.tableName, (Throwable)var8);
         var8.printStackTrace();
         this.executerPool.shutdownNow();
         String awaitTime = this.handlerFactory.getConfiguration("shutdown.await.time", "30");
         this.executerPool.awaitTermination(Long.parseLong(awaitTime), TimeUnit.SECONDS);
         throw var8;
      } finally {
         if (srcConnection != null) {
            srcConnection.close();
         }

         if (destConnection != null) {
            destConnection.close();
         }
      }

      return Boolean.TRUE;
   }

   protected void migrateArchiveTables(Connection srcConnection, Connection destConnection) throws Exception {
      Statement statement = null;

      try {
         DBMigrationStatusUpdater.setTaskStartTime(this.tableName);
         boolean isResumeProcess = Boolean.FALSE;
         if (this.taskType == DBMigrationTask.ARCHIVE_TABLE.LEVEL1) {
            this.handlerFactory.getProgressNotifier().startedLevel1(this.tableName);
            this.logger.log(Level.INFO, "Started processing create table ::: {0}", this.tableName);
            statement = destConnection.createStatement();
            if (!DBMigrationStatusUpdater.proceedLevel1(this.tableName)) {
               this.logger.log(Level.WARNING, "LEVEL1 process for {0} is already completed during previous installation, hence ignoring.", this.tableName);
               DBMigrationStatusUpdater.updateLevelSatus(this.tableName, true, destConnection);
            } else {
               DBMigrationStatusUpdater.OperationStatus status = DBMigrationStatusUpdater.setTableCreationStartTime(this.tableName);
               this.logger.log(Level.INFO, "Status returned {0}", status);
               if (DBMigrationStatusUpdater.OperationStatus.SKIPPED == status) {
                  this.logger.log(Level.WARNING, "{0} creation skipped.", new Object[]{this.tableName});
                  DBMigrationStatusUpdater.skipTableCreation(this.tableName, destConnection);
                  DBMigrationStatusUpdater.updateLevelSatus(this.tableName, true, destConnection);
               } else {
                  if (DBMigrationStatusUpdater.OperationStatus.COMPLETED == status) {
                     isResumeProcess = Boolean.TRUE;
                     this.logger
                        .log(Level.WARNING, "{0} is already created during previous installation, hence ignoring table creation process", this.tableName);
                  } else {
                     boolean createTable = this.createMickeyTable(statement);
                     if (!createTable) {
                        this.handlerFactory.addToSkipList(this.tableName);
                        DBMigrationStatusUpdater.skipTableCreation(this.tableName, destConnection);
                        this.logger.warning("Table migration skipped for table " + this.tableName);
                        return;
                     }

                     DBMigrationStatusUpdater.setTableCreationEndTime(this.tableName, destConnection);
                  }

                  DBMigrationStatusUpdater.setDataPopulationStartTime(this.tableName);
                  this.migrateArchiveTableData(srcConnection, destConnection, isResumeProcess);
                  DBMigrationStatusUpdater.setDataPopulationEndTime(this.tableName);
                  this.logger.info("Updating status for table [" + this.tableName + "] after completion of " + this.taskType);
                  DBMigrationStatusUpdater.updateLevelSatus(this.tableName, true, destConnection);
               }
            }
         }
      } finally {
         if (statement != null) {
            statement.close();
         }

         if (!destConnection.getAutoCommit()) {
            destConnection.commit();
            destConnection.setAutoCommit(true);
         }
      }
   }

   protected void migrateArchiveTableData(Connection srcConnection, Connection destConnection, boolean isResume) throws Exception {
      if (this.handlerFactory.ignoreTableData(this.tableName)) {
         this.logger.warning("Table data migration skipped using configuration.");
      } else {
         this.logger.log(Level.INFO, "Migrating table data from source DB to destination DB for the table {0}", this.tableName);
         DBMigrationHandler rowHanlder = this.handlerFactory.getMigrationHandler(this.moduleName, this.tableName, DBMigrationHandlerFactory.HandlerLevel.ROW);
         this.logger.info("isRowHanlder defined for table " + this.tableName + " :::  " + (rowHanlder != null));
         if (rowHanlder == null && this.canUseMssqlBulkLoad(destConnection) && !this.hasEncryptedColumm()) {
            this.migrateArchiveTableDataWithBulkCopy(srcConnection, destConnection, isResume);
         } else {
            ArchiveTable archiveTable = new ArchiveTable(this.liveTableName, this.liveTableName, this.tableName, this.liveTableName, null, null);
            SelectQuery sQuery = new SelectQueryImpl(archiveTable);
            List<String> colNamesList = this.tableDef.getColumnNames();

            for (int i = 0; i < colNamesList.size(); i++) {
               sQuery.addSelectColumn(new Column(this.liveTableName, colNamesList.get(i)));
            }

            for (String columnName : MetaDataUtil.getTableDefinitionByName(this.liveTableName).getPrimaryKey().getColumnList()) {
               sQuery.addSortColumn(new SortColumn(Column.getColumn(this.liveTableName, columnName), true));
            }

            if (isResume) {
               Long count = DBMigrationUtil.getDestDBAdapter().getTotalRowCount(destConnection, this.tableName);
               this.logger.info("Total no of rows populated during previous try :: " + count);
               if (count > 0L) {
                  sQuery.setRange(new Range(count.intValue() + 1, -99));
               }
            }

            DataSet tableData = null;
            BulkLoad loadDatabuff = null;
            boolean auto_commit = false;

            try {
               long approxRowCount = DBMigrationUtil.getDestDBAdapter().getApproxRowCount(this.tableName, destConnection.getMetaData());
               if (rowHanlder != null) {
                  rowHanlder.preInvokeForFetchdata(sQuery);
               }

               RelationalAPI.getInstance().setDataType(sQuery);
               String selectSQL = DBMigrationUtil.getSrcDBAdapter().getSQLGenerator().getSQLForSelect(sQuery);
               this.logger.log(Level.INFO, "SelectQuery ::: {0}", selectSQL);
               auto_commit = srcConnection.getAutoCommit();
               if (auto_commit) {
                  srcConnection.setAutoCommit(false);
               }

               tableData = RelationalAPI.getInstance().executeQuery(sQuery, srcConnection, 0);
               this.logger.fine("Constructing prepared statement");
               long migratedRows = 0L;
               boolean isTableDataMigrated = Boolean.FALSE;
               loadDatabuff = new BulkLoad(this.liveTableName, this.tableName, destConnection, DBMigrationUtil.getDestDBAdapter());
               loadDatabuff.createTempTable(false);
               int batchSizeForTable = this.handlerFactory.getBatchSizeForTable(this.tableName);
               loadDatabuff.setBatchSize(batchSizeForTable);
               loadDatabuff.setBufferSize(10);
               loadDatabuff.setDBName(DBMigrationUtil.getDestDBType().toString().toLowerCase(Locale.ENGLISH));
               List<String> colNames = this.getSelectColumnNames(sQuery);
               if (rowHanlder != null && rowHanlder.getSelectColumns(sQuery) != null) {
                  loadDatabuff.setColumnNames(rowHanlder.getSelectColumns(sQuery));
                  colNames = rowHanlder.getSelectColumns(sQuery);
               }

               while (tableData.next()) {
                  isTableDataMigrated = Boolean.TRUE;
                  Row row = null;
                  List<Column> cols = sQuery.getSelectColumns();

                  for (int i = 0; i < cols.size(); i++) {
                     Column column = cols.get(i);
                     if (rowHanlder == null) {
                        loadDatabuff.setObject(column.getColumnIndex(), tableData.getValue(i + 1));
                     } else {
                        if (row == null) {
                           row = new Row(this.tableDef.getTableName());
                        }

                        row.set(column.getColumnName(), tableData.getValue(column.getColumnName()));
                     }
                  }

                  if (rowHanlder != null) {
                     Row returnedRow = rowHanlder.preInvokeForInsert(row);
                     if (returnedRow == null) {
                        this.logger.warning("Row skipped " + row);
                        continue;
                     }

                     row = returnedRow;

                     for (int ix = 0; ix < colNames.size(); ix++) {
                        loadDatabuff.setObject(ix + 1, row.get(colNames.get(ix)));
                     }
                  }

                  migratedRows++;
                  loadDatabuff.flush();
                  this.handlerFactory.getProgressNotifier().migratedRows(this.tableName, approxRowCount, migratedRows);
               }

               this.logger.info(isTableDataMigrated ? "Table data migrated to destination DB and row count is::" + migratedRows : "No rows found");
               loadDatabuff.close();
            } catch (SQLException var29) {
               this.logger.log(Level.SEVERE, "Exception occured while migration data from source to destination ", (Throwable)var29);
               throw var29;
            } catch (Throwable var30) {
               if (loadDatabuff != null) {
                  try {
                     loadDatabuff.forceClose();
                  } catch (Exception var28) {
                  }
               }

               throw new Exception("Exception occured while migrating table data", var30);
            } finally {
               if (tableData != null) {
                  tableData.close();
               }

               if (auto_commit) {
                  srcConnection.setAutoCommit(true);
               }
            }
         }
      }
   }

   protected void migrateArchiveTableDataWithBulkCopy(Connection srcConnection, Connection destConnection, boolean isResume) throws Exception {
      ArchiveTable archiveTable = new ArchiveTable(this.liveTableName, this.liveTableName, this.tableName, this.liveTableName, null, null);
      SelectQuery sQuery = new SelectQueryImpl(archiveTable);
      List<String> colNamesList = this.tableDef.getColumnNames();

      for (int i = 0; i < colNamesList.size(); i++) {
         sQuery.addSelectColumn(new Column(this.liveTableName, colNamesList.get(i)));
      }

      for (String columnName : MetaDataUtil.getTableDefinitionByName(this.liveTableName).getPrimaryKey().getColumnList()) {
         sQuery.addSortColumn(new SortColumn(Column.getColumn(this.liveTableName, columnName), true));
      }

      if (isResume) {
         Long count = DBMigrationUtil.getDestDBAdapter().getTotalRowCount(destConnection, this.tableName);
         this.logger.info("Total no of rows populated during previous try :: " + count);
         if (count > 0L) {
            sQuery.setRange(new Range(count.intValue() + 1, -99));
         }
      }

      MssqlDBAdapter mssqlDBAdapter = (MssqlDBAdapter)DBMigrationUtil.getDestDBAdapter();
      boolean autoCommit = srcConnection.getAutoCommit();
      if (autoCommit) {
         srcConnection.setAutoCommit(false);
      }

      try (Statement stmt = DBMigrationUtil.getSrcDBAdapter().createStatement(srcConnection, 0)) {
         String selectSQL = RelationalAPI.getInstance().getSelectSQL(sQuery);
         this.logger.log(Level.INFO, "SelectQuery ::: {0}", selectSQL);

         try (ResultSet rs = stmt.executeQuery(selectSQL)) {
            if (rs.isBeforeFirst()) {
               try (ResultSet extdResultSet = ExtdResultSetForBulkCopy.of(rs, this.tableDef)) {
                  mssqlDBAdapter.doBulkCopy(destConnection, this.tableName, extdResultSet);
               }
            } else {
               this.logger.log(Level.INFO, "No Data for [{0}]", this.tableName);
            }
         }
      } finally {
         if (autoCommit) {
            srcConnection.setAutoCommit(true);
         }
      }
   }

   protected void migrateMickeyTable(Connection srcConnection, Connection destConnection) throws Exception {
      Statement statement = null;

      try {
         DBMigrationStatusUpdater.setTaskStartTime(this.tableName);
         boolean isResumeProcess = Boolean.FALSE;
         if (this.taskType == DBMigrationTask.MICKEY_TABLE.LEVEL1) {
            this.handlerFactory.getProgressNotifier().startedLevel1(this.tableName);
            this.logger.log(Level.INFO, "Started processing create table ::: {0}", this.tableName);
            statement = destConnection.createStatement();
            if (!DBMigrationStatusUpdater.proceedLevel1(this.tableName)) {
               this.logger.log(Level.WARNING, "LEVEL1 process for {0} is already completed during previous installation, hence ignoring.", this.tableName);
               DBMigrationStatusUpdater.updateLevelSatus(this.tableName, true, destConnection);
               return;
            }

            DBMigrationStatusUpdater.OperationStatus status = DBMigrationStatusUpdater.setTableCreationStartTime(this.tableName);
            this.logger.log(Level.INFO, "Status returned {0}", status);
            if (DBMigrationStatusUpdater.OperationStatus.SKIPPED == status) {
               this.logger.log(Level.WARNING, "{0} creation skipped.", new Object[]{this.tableName});
               DBMigrationStatusUpdater.skipTableCreation(this.tableName, destConnection);
               DBMigrationStatusUpdater.updateLevelSatus(this.tableName, true, destConnection);
               return;
            }

            if (DBMigrationStatusUpdater.OperationStatus.COMPLETED == status) {
               isResumeProcess = Boolean.TRUE;
               this.logger.log(Level.WARNING, "{0} is already created during previous installation, hence ignoring table creation process", this.tableName);
            } else {
               boolean createTable = false;

               try {
                  createTable = this.createMickeyTable(statement);
               } catch (Exception var14) {
                  if (this.handlerFactory.getConfigurationAsBoolean("migration.resume.disable")) {
                     throw var14;
                  }

                  boolean isTablePresent = DBMigrationUtil.getDestDBAdapter().isTablePresentInDB(destConnection, destConnection.getSchema(), this.tableName);
                  if (!isTablePresent) {
                     throw var14;
                  }

                  createTable = true;
               }

               if (!createTable) {
                  this.handlerFactory.addToSkipList(this.tableName);
                  DBMigrationStatusUpdater.skipTableCreation(this.tableName, destConnection);
                  this.logger.warning("Table migration skipped for table " + this.tableName);
                  return;
               }

               DBMigrationStatusUpdater.setTableCreationEndTime(this.tableName, destConnection);
            }

            DBMigrationStatusUpdater.setDataPopulationStartTime(this.tableName);
            this.migrateMickeyTableData(srcConnection, destConnection, isResumeProcess);
            DBMigrationStatusUpdater.setDataPopulationEndTime(this.tableName);
            if (!DBMigrationUtil.getDestDBType().equals("mysql")) {
               this.createConstraintsInDestTable(destConnection);
            }

            this.logger.info("Updating status for table [" + this.tableName + "] after completion of " + this.taskType);
            DBMigrationStatusUpdater.updateLevelSatus(this.tableName, true, destConnection);
         } else if (this.taskType == DBMigrationTask.MICKEY_TABLE.LEVEL2) {
            if (!DBMigrationStatusUpdater.proceedLevel2(this.tableName, true)) {
               this.logger
                  .log(Level.WARNING, "{0} is already created during previous installation, hence ignoring create FK in LEVEL2 processes", this.tableName);
               return;
            }

            this.handlerFactory.getProgressNotifier().startedLevel2(this.tableName);
            this.logger.info("Started processing FK constraints for table :::: " + this.tableName);
            this.createAllFKConstraintsInTable(
               destConnection, this.handlerFactory.getMigrationHandler(this.moduleName, this.tableName, DBMigrationHandlerFactory.HandlerLevel.TABLE)
            );
            if (!this.waitForStatusUpdate) {
               this.logger.info("1 Updating status for table [" + this.tableName + "] after completion of " + this.taskType);
               DBMigrationStatusUpdater.updateLevelSatus(this.tableName, false, destConnection);
            }
         } else if (this.taskType == DBMigrationTask.MICKEY_TABLE.RETRY_FAILED_FK) {
            Queue<ForeignKeyDefinition> queue = DBMigrationRetryQueryQueue.getRetryFKQueue().get(this.tableName);
            this.logger.info("Started processing retry FK constraints for table :::: " + this.tableName);

            for (ForeignKeyDefinition foreignKeyDefinition : queue) {
               this.logger.info("Retrying FK constraint creation :::: " + foreignKeyDefinition.getName());
               this.createFKConstraint(foreignKeyDefinition, destConnection, null);
            }

            if (!DBMigrationRetryQueryQueue.hasAnyPendingFKTriggerRequest(this.tableName) && DBMigrationRetryQueryQueue.getFKIndexes(this.tableName).isEmpty()) {
               this.logger.info("2 Updating status for table [" + this.tableName + "] after completion of " + this.taskType);
               DBMigrationStatusUpdater.updateLevelSatus(this.tableName, false, destConnection);
            }
         } else if (this.taskType == DBMigrationTask.MICKEY_TABLE.CREATE_FK_TRIGGER) {
            this.logger.info("Started processing FK trigger creations...");
            String createTriggerSQL = ((MssqlSQLGenerator)DBMigrationUtil.getDestDBAdapter().getSQLGenerator())
               .getSQLForCreateTrigger(this.tableName, MetaDataUtil.getReferringForeignKeyDefinitions(this.tableName));
            DBMigrationStatusUpdater.markStartTimeForCreateConstraint(this.tableName, this.tableName + "_Trigger", true);
            statement = destConnection.createStatement();
            this.executeQuery(statement, createTriggerSQL);
            DBMigrationStatusUpdater.markEndTimeForCreateConstraint(this.tableName, this.tableName + "_Trigger", true, destConnection);
            List<String> fkTriggerRequester = DBMigrationRetryQueryQueue.getFKTriggerRequesterNames(this.tableName);
            this.logger.info("fkTriggerRequester ::: " + fkTriggerRequester.toString());
            DBMigrationRetryQueryQueue.processedFKTriggerCreation(this.tableName);

            for (String requesterName : fkTriggerRequester) {
               DBMigrationRetryQueryQueue.servedFKTriggerRequest(requesterName);
               if (!DBMigrationRetryQueryQueue.hasAnyPendingFKTriggerRequest(requesterName)
                  && DBMigrationUtil.getDestDBType() == DBMigrationUtil.DBType.MSSQL
                  && DBMigrationRetryQueryQueue.getFKIndexes(requesterName).isEmpty()
                  && DBMigrationRetryQueryQueue.getRetryFKQueue().isEmpty()) {
                  this.logger.info("Updating status for requester table [" + this.tableName + "] after completion of " + this.taskType);
                  this.logger.info("3 Updateting FK trigger reqester [" + requesterName + "] status ");
                  DBMigrationStatusUpdater.updateLevelSatus(requesterName, false, destConnection);
               }
            }
         } else if (this.taskType == DBMigrationTask.MICKEY_TABLE.CREATE_FK_INDEX) {
            List<IndexDefinition> fkIndexes = DBMigrationRetryQueryQueue.getFKIndexes(this.tableName);
            List<String> pkList = this.tableDef.getPrimaryKey().getColumnList();
            List<IndexDefinition> duplicateFKIndexes = new ArrayList<>();

            for (IndexDefinition idx : fkIndexes) {
               List<String> fkCols = idx.getColumns();
               if (fkCols.equals(pkList)) {
                  duplicateFKIndexes.add(idx);
               }
            }

            for (IndexDefinition idxx : duplicateFKIndexes) {
               fkIndexes.remove(idxx);
            }

            this.createAllIndexes(fkIndexes, destConnection, null);
            DBMigrationStatusUpdater.updateLevelSatus(this.tableName, false, destConnection);
         }

         DBMigrationStatusUpdater.setTaskEndTime(this.tableName);
      } finally {
         if (statement != null) {
            statement.close();
         }

         if (!destConnection.getAutoCommit()) {
            destConnection.commit();
            destConnection.setAutoCommit(true);
         }
      }
   }

   protected boolean createMickeyTable(Statement statement) throws Exception {
      String moduleName = this.tableDef.getModuleName();
      DBMigrationHandler handler = this.handlerFactory.getMigrationHandler(moduleName, this.tableName, DBMigrationHandlerFactory.HandlerLevel.TABLE);
      if (handler != null) {
         boolean proceed = handler.processTable(this.tableName);
         this.logger.log(Level.INFO, "process table returns ::: {0} for table [{1}] in the module [{2}]", new Object[]{proceed, this.tableName, moduleName});
         if (!proceed) {
            if (this.handlerFactory.canSkippableTable(this.tableName)) {
               this.logger.log(Level.INFO, "Skipping table migration for the table {0}", this.tableName);
               return false;
            }

            throw new IllegalArgumentException("Permission denied. Tables which is defined in the data-dictionary.xml cannot be skipped.");
         }

         this.logger.log(Level.INFO, "Creating table structure in destination table for table {0}", this.tableName);
         handler.preInvokeForCreateTable(this.tableName);
      }

      this.logger.info("Creating table structure in destination DB");
      TableDefinition td = null;
      if (this.taskType == DBMigrationTask.ARCHIVE_TABLE.LEVEL1) {
         this.tableDef = this.cloneTableWithoutConstraint();
         this.tableDef.setTableName(this.tableName);
         td = this.tableDef;
      } else if (DBMigrationUtil.getDestDBType().equals("mysql")) {
         td = (TableDefinition)this.tableDef.cloneWithoutFK();
      } else {
         td = this.cloneTableWithoutConstraint();
      }

      DBMigrationUtil.getDestDBAdapter().createTable(statement, td, null);
      this.logger.info("Table structure created successfully in destination DB");
      if (handler != null) {
         handler.postInvokeForCreateTable(this.tableName);
      }

      return true;
   }

   private List<String> getSelectColumnNames(SelectQuery sQuery) {
      List<String> colNames = new ArrayList<>();

      for (Column col : sQuery.getSelectColumns()) {
         colNames.add(col.getColumnName());
      }

      return colNames;
   }

   protected void migrateMickeyTableDataWithBulkCopy(Connection srcConnection, Connection destConnection, boolean isResume) throws Exception {
      SelectQuery sQuery = new SelectQueryImpl(Table.getTable(this.tableName));
      sQuery.addSelectColumn(Column.getColumn(null, "*"));

      for (String columnName : this.tableDef.getPrimaryKey().getColumnList()) {
         sQuery.addSortColumn(new SortColumn(Column.getColumn(this.tableName, columnName), true));
      }

      if (isResume) {
         Long count = DBMigrationUtil.getDestDBAdapter().getTotalRowCount(destConnection, this.tableName);
         this.logger.info("Total no of rows populated during previous try :: " + count);
         if (count > 0L) {
            sQuery.setRange(new Range(count.intValue() + 1, -99));
         }
      }

      MssqlDBAdapter mssqlDBAdapter = (MssqlDBAdapter)DBMigrationUtil.getDestDBAdapter();
      boolean autoCommit = srcConnection.getAutoCommit();
      if (autoCommit) {
         srcConnection.setAutoCommit(false);
      }

      try (Statement stmt = DBMigrationUtil.getSrcDBAdapter().createStatement(srcConnection, 0)) {
         String selectSQL = RelationalAPI.getInstance().getSelectSQL(sQuery);
         this.logger.log(Level.INFO, "SelectQuery ::: {0}", selectSQL);

         try (ResultSet rs = stmt.executeQuery(selectSQL)) {
            if (rs.isBeforeFirst()) {
               try (ResultSet extdResultSet = ExtdResultSetForBulkCopy.of(rs, this.tableDef)) {
                  mssqlDBAdapter.doBulkCopy(destConnection, this.tableName, extdResultSet);
               }
            } else {
               this.logger.log(Level.INFO, "No Data for [{0}]", this.tableName);
            }
         }
      } finally {
         if (autoCommit) {
            srcConnection.setAutoCommit(true);
         }
      }
   }

   private boolean hasEncryptedColumm() {
      for (ColumnDefinition cd : this.tableDef.getColumnList()) {
         if (cd.isEncryptedColumn()) {
            return true;
         }
      }

      return false;
   }

   private boolean canUseMssqlBulkLoad(Connection connection) {
      return DBMigrationUtil.getDestDBAdapter() instanceof MssqlDBAdapter
         && ((LogicalConnection)connection).getPhysicalConnection().getClass().getName().equalsIgnoreCase("com.microsoft.sqlserver.jdbc.SQLServerConnection");
   }

   protected void migrateMickeyTableData(Connection srcConnection, Connection destConnection, boolean isResume) throws Exception {
      if (this.handlerFactory.ignoreTableData(this.tableName)) {
         this.logger.warning("Table data migration skipped using configuration.");
      } else {
         this.logger.log(Level.INFO, "Migrating table data from source DB to destination DB for the table {0}", this.tableName);
         DBMigrationHandler rowHanlder = this.handlerFactory
            .getMigrationHandler(this.moduleName, this.tableDef.getTableName(), DBMigrationHandlerFactory.HandlerLevel.ROW);
         this.logger.info("isRowHanlder defined for table " + this.tableName + " :::  " + (rowHanlder != null));
         if (rowHanlder == null && this.canUseMssqlBulkLoad(destConnection) && !this.hasEncryptedColumm()) {
            this.migrateMickeyTableDataWithBulkCopy(srcConnection, destConnection, isResume);
         } else {
            SelectQuery sQuery = new SelectQueryImpl(Table.getTable(this.tableDef.getTableName()));
            sQuery.addSelectColumn(Column.getColumn(null, "*"));

            for (String columnName : this.tableDef.getPrimaryKey().getColumnList()) {
               sQuery.addSortColumn(new SortColumn(Column.getColumn(this.tableDef.getTableName(), columnName), true));
            }

            if (isResume) {
               Long count = DBMigrationUtil.getDestDBAdapter().getTotalRowCount(destConnection, this.tableName);
               this.logger.info("Total no of rows populated during previous try :: " + count);
               if (count > 0L) {
                  sQuery.setRange(new Range(count.intValue() + 1, -99));
               }
            }

            DataSet tableData = null;
            BulkLoad loadDatabuff = null;
            boolean auto_commit = false;

            try {
               long approxRowCount = DBMigrationUtil.getDestDBAdapter().getApproxRowCount(this.tableName, destConnection.getMetaData());
               sQuery = (SelectQuery)RelationalAPI.getInstance().getModifiedQuery(sQuery);
               if (rowHanlder != null) {
                  rowHanlder.preInvokeForFetchdata(sQuery);
               }

               String selectSQL = RelationalAPI.getInstance().getSelectSQL(sQuery);
               this.logger.log(Level.INFO, "SelectQuery ::: {0}", selectSQL);
               auto_commit = srcConnection.getAutoCommit();
               if (auto_commit) {
                  srcConnection.setAutoCommit(false);
               }

               tableData = RelationalAPI.getInstance().executeQuery(sQuery, srcConnection, 0);
               this.logger.fine("Constructing prepared statement");
               long migratedRows = 0L;
               boolean isTableDataMigrated = Boolean.FALSE;
               loadDatabuff = new BulkLoad(this.tableName, destConnection, DBMigrationUtil.getDestDBAdapter());
               loadDatabuff.createTempTable(false);
               int batchSizeForTable = this.handlerFactory.getBatchSizeForTable(this.tableName);
               loadDatabuff.setBatchSize(batchSizeForTable);
               loadDatabuff.setBufferSize(10);
               loadDatabuff.setDBName(DBMigrationUtil.getDestDBType().toString().toLowerCase(Locale.ENGLISH));
               List<String> colNames = this.getSelectColumnNames(sQuery);
               if (rowHanlder != null && rowHanlder.getSelectColumns(sQuery) != null) {
                  loadDatabuff.setColumnNames(rowHanlder.getSelectColumns(sQuery));
                  colNames = rowHanlder.getSelectColumns(sQuery);
               }

               while (tableData.next()) {
                  isTableDataMigrated = Boolean.TRUE;
                  Row row = null;
                  List<Column> cols = sQuery.getSelectColumns();

                  for (int i = 0; i < cols.size(); i++) {
                     Column column = cols.get(i);
                     if (rowHanlder == null) {
                        loadDatabuff.setObject(column.getColumnIndex(), tableData.getValue(i + 1));
                     } else {
                        if (row == null) {
                           row = new Row(this.tableDef.getTableName());
                        }

                        row.set(column.getColumnName(), tableData.getValue(column.getColumnName()));
                     }
                  }

                  if (rowHanlder != null) {
                     Row returnedRow = rowHanlder.preInvokeForInsert(row);
                     if (returnedRow == null) {
                        this.logger.warning("Row skipped " + row);
                        continue;
                     }

                     row = returnedRow;

                     for (int ix = 0; ix < colNames.size(); ix++) {
                        loadDatabuff.setObject(ix + 1, row.get(colNames.get(ix)));
                     }
                  }

                  migratedRows++;
                  loadDatabuff.flush();
                  this.handlerFactory.getProgressNotifier().migratedRows(this.tableName, approxRowCount, migratedRows);
               }

               this.logger.info(isTableDataMigrated ? "Table data migrated to destination DB and row count is::" + migratedRows : "No rows found");
               loadDatabuff.close();
            } catch (SQLException var27) {
               this.logger.log(Level.SEVERE, "Exception occured while migration data from source to destination ", (Throwable)var27);
               throw var27;
            } catch (Throwable var28) {
               if (loadDatabuff != null) {
                  try {
                     loadDatabuff.forceClose();
                  } catch (Exception var26) {
                  }
               }

               throw new Exception("Exception occured while migrating table data", var28);
            } finally {
               if (tableData != null) {
                  tableData.close();
               }

               if (auto_commit) {
                  srcConnection.setAutoCommit(true);
               }
            }
         }
      }
   }

   public void createConstraintsInDestTable(Connection destConn) throws Exception {
      this.createAllIndexes(
         this.tableDef.getIndexes(),
         destConn,
         this.handlerFactory.getMigrationHandler(this.moduleName, this.tableName, DBMigrationHandlerFactory.HandlerLevel.TABLE)
      );
      this.createPrimaryKey(
         this.tableDef.getPrimaryKey(),
         destConn,
         this.handlerFactory.getMigrationHandler(this.moduleName, this.tableName, DBMigrationHandlerFactory.HandlerLevel.TABLE)
      );
      this.createAllUniqueKeys(
         this.tableDef.getUniqueKeys(),
         destConn,
         this.handlerFactory.getMigrationHandler(this.moduleName, this.tableName, DBMigrationHandlerFactory.HandlerLevel.TABLE)
      );
   }

   private void createAllIndexes(List<IndexDefinition> idxDefList, Connection destConn, DBMigrationHandler handler) throws QueryConstructionException, SQLException {
      if (idxDefList != null && !idxDefList.isEmpty()) {
         for (IndexDefinition idxDef : idxDefList) {
            if (DBMigrationStatusUpdater.isConstraintCreated(this.tableName, idxDef.getName())) {
               this.logger.log(Level.WARNING, "Index {0} is already created during previous installation, hence ignoring this index", idxDef.getName());
            } else {
               this.logger.log(Level.INFO, "Creating Index[{0}] in {1}", new Object[]{idxDef.getName(), this.tableName});
               DBMigrationStatusUpdater.markStartTimeForCreateConstraint(this.tableName, idxDef.getName(), false);

               try {
                  AlterTableQuery addIdxQuery = new AlterTableQueryImpl(this.tableName);
                  addIdxQuery.addIndex(idxDef);
                  DBMigrationUtil.getDestDBAdapter().alterTable(destConn, addIdxQuery);
               } catch (Exception var21) {
                  if (this.handlerFactory.getConfigurationAsBoolean("migration.resume.disable")) {
                     throw var21;
                  }

                  boolean isIndexCreated = false;

                  try (ResultSet iRS = destConn.getMetaData()
                        .getIndexInfo(
                           destConn.getCatalog(),
                           destConn.getSchema(),
                           DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getDBSpecificTableName(this.tableName),
                           false,
                           true
                        )) {
                     while (iRS != null && iRS.next()) {
                        if (idxDef.getName().equalsIgnoreCase(iRS.getString("INDEX_NAME"))) {
                           isIndexCreated = true;
                           break;
                        }
                     }
                  }

                  if (!isIndexCreated) {
                     throw var21;
                  }
               }

               DBMigrationStatusUpdater.markEndTimeForCreateConstraint(this.tableName, idxDef.getName(), true, destConn);
            }
         }
      }
   }

   private void createPrimaryKey(PrimaryKeyDefinition pkDef, Connection destConn, DBMigrationHandler handler) throws SQLException, QueryConstructionException, CloneNotSupportedException, MetaDataException, DataAccessException {
      this.logger.log(Level.INFO, "Creating PK[{0}] in {1}", new Object[]{pkDef.getName(), this.tableName});
      if (DBMigrationStatusUpdater.isConstraintCreated(this.tableName, pkDef.getName())) {
         this.logger.log(Level.WARNING, "PK {0} is already created during previous installation, hence ignoring this PK", pkDef.getName());
      } else {
         DBMigrationStatusUpdater.markStartTimeForCreateConstraint(this.tableName, pkDef.getName(), false);

         try {
            AlterTableQuery addPK = new AlterTableQueryImpl(this.tableName, 9);
            addPK.setConstraintName(pkDef.getName());
            addPK.setPKColumns(pkDef.getColumnList());
            addPK.setTableDefinition(this.cloneTableWithoutConstraint());
            DBMigrationUtil.getDestDBAdapter().alterTable(destConn, addPK);
         } catch (Exception var19) {
            if (!this.handlerFactory.getConfigurationAsBoolean("migration.resume.disable")) {
               try (ResultSet pkRS = destConn.getMetaData()
                     .getPrimaryKeys(
                        destConn.getCatalog(),
                        destConn.getSchema(),
                        DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getDBSpecificTableName(this.tableName)
                     )) {
                  do {
                     if (pkRS == null || !pkRS.next()) {
                        throw var19;
                     }
                  } while (!pkDef.getName().equalsIgnoreCase(pkRS.getString("PK_NAME")));

                  DBMigrationStatusUpdater.markEndTimeForCreateConstraint(this.tableName, pkDef.getName(), true, destConn);
               }

               return;
            }

            throw var19;
         }

         DBMigrationStatusUpdater.markEndTimeForCreateConstraint(this.tableName, pkDef.getName(), true, destConn);
      }
   }

   private void createAllUniqueKeys(List<UniqueKeyDefinition> ukList, Connection destConn, DBMigrationHandler handler) throws SQLException, QueryConstructionException {
      if (ukList != null && !ukList.isEmpty()) {
         for (UniqueKeyDefinition ukDef : ukList) {
            this.logger.log(Level.INFO, "Creating UK[{0}] in {1}", new Object[]{ukDef.getName(), this.tableName});
            if (DBMigrationStatusUpdater.isConstraintCreated(this.tableName, ukDef.getName())) {
               this.logger.log(Level.WARNING, "UK {0} is already created during previous installation, hence ignoring this UK", ukDef.getName());
            } else {
               DBMigrationStatusUpdater.markStartTimeForCreateConstraint(this.tableName, ukDef.getName(), false);

               try {
                  AlterTableQuery addUk = new AlterTableQueryImpl(this.tableName);
                  addUk.addUniqueKey(ukDef);
                  DBMigrationUtil.getDestDBAdapter().alterTable(destConn, addUk);
               } catch (Exception var21) {
                  if (this.handlerFactory.getConfigurationAsBoolean("migration.resume.disable")) {
                     throw var21;
                  }

                  boolean isUkCreated = false;

                  try (ResultSet ukRS = destConn.getMetaData()
                        .getIndexInfo(
                           destConn.getCatalog(),
                           destConn.getSchema(),
                           DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getDBSpecificTableName(this.tableName),
                           true,
                           true
                        )) {
                     while (ukRS != null && ukRS.next()) {
                        if (ukDef.getName().equalsIgnoreCase(ukRS.getString("INDEX_NAME"))) {
                           isUkCreated = true;
                           break;
                        }
                     }
                  }

                  if (!isUkCreated) {
                     throw var21;
                  }
               }

               DBMigrationStatusUpdater.markEndTimeForCreateConstraint(this.tableName, ukDef.getName(), true, destConn);
            }
         }
      }
   }

   private void createAllFKConstraintsInTable(Connection destConn, DBMigrationHandler handler) throws Exception {
      List<ForeignKeyDefinition> fkList = this.tableDef.getForeignKeyList();
      if (fkList != null && !fkList.isEmpty()) {
         for (ForeignKeyDefinition fkDef : fkList) {
            if (DBMigrationStatusUpdater.isConstraintCreated(this.tableName, fkDef.getName())) {
               this.logger.log(Level.WARNING, "FK {0} is already created during previous installation, hence ignoring this FK", fkDef.getName());
            } else {
               this.createFKConstraint(fkDef, destConn, handler);
            }
         }
      }
   }

   private void createFKConstraint(ForeignKeyDefinition fkDef, Connection destConn, DBMigrationHandler handler) throws Exception {
      AlterTableQuery addFk = new AlterTableQueryImpl(this.tableName);
      addFk.addForeignKey(fkDef);
      if (DBMigrationUtil.getDestDBType() == DBMigrationUtil.DBType.MSSQL) {
         AlterOperation operation = addFk.getAlterOperations().get(0);
         operation.setIgnoreFKIndexCreation(true);
         if (fkDef.getConstraints() == 1 || fkDef.getConstraints() == 2) {
            operation.setDisableTriggerCreation(true);
            List<ForeignKeyDefinition> refFKs = MetaDataUtil.getReferringForeignKeyDefinitions(fkDef.getMasterTableName());
            if (refFKs != null && !refFKs.isEmpty()) {
               if (this.taskType != DBMigrationTask.MICKEY_TABLE.RETRY_FAILED_FK) {
                  DBMigrationRetryQueryQueue.addToFKTriggerQueue(fkDef.getMasterTableName(), this.tableName);
               }

               this.waitForStatusUpdate = true;
               this.logger
                  .info(fkDef.getName() + " trigger creation postponed. Adding FK trigger creation request for table [" + fkDef.getMasterTableName() + "]");
            }
         }

         this.logger.info("FKIndex creation process added in a retry queue for " + fkDef.getName());
         if (this.taskType != DBMigrationTask.MICKEY_TABLE.RETRY_FAILED_FK) {
            DBMigrationRetryQueryQueue.addToFKIndexQueue(
               this.tableName, ((Ansi92SQLGenerator)DBMigrationUtil.getDestDBAdapter().getSQLGenerator()).getIndexDefForFK(fkDef)
            );
         }
      }

      try {
         DBMigrationStatusUpdater.markStartTimeForCreateConstraint(this.tableName, fkDef.getName(), false);
         DBMigrationUtil.getDestDBAdapter().alterTable(destConn, addFk);
         DBMigrationStatusUpdater.markEndTimeForCreateConstraint(this.tableName, fkDef.getName(), false, destConn);
      } catch (SQLException var21) {
         this.logger.warning("Exception occured while creating FK consraint" + fkDef);
         this.logger.severe("Failed alter SQL " + DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getSQLForAlterTable(addFk));
         Boolean isFKCreationFailed = true;
         if (handler != null && DBMigrationHandler.Operation.RETRY == handler.handleException(addFk, var21, destConn)) {
            DBMigrationRetryQueryQueue.addToFKRetryQuery(this.tableName, fkDef);
            this.waitForStatusUpdate = true;
            isFKCreationFailed = false;
         }

         if (isFKCreationFailed && this.handlerFactory.getConfigurationAsBoolean("migration.resume.disable")) {
            throw var21;
         }

         boolean isFkCreatedPhysically = false;

         try (ResultSet fkRS = DBMigrationUtil.getDestDBAdapter()
               .getFKMetaData(destConn, DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getDBSpecificTableName(this.tableName))) {
            while (fkRS != null && fkRS.next()) {
               if (fkDef.getName().equalsIgnoreCase(fkRS.getString("FK_NAME"))) {
                  isFkCreatedPhysically = true;
                  break;
               }
            }
         }

         if (!isFkCreatedPhysically && isFKCreationFailed) {
            throw var21;
         }

         DBMigrationStatusUpdater.markEndTimeForCreateConstraint(this.tableName, fkDef.getName(), false, destConn);
      }
   }

   protected TableDefinition cloneTableWithoutConstraint() throws CloneNotSupportedException, MetaDataException, DataAccessException, SQLException, QueryConstructionException {
      this.logger.log(Level.INFO, "Cloning table structure :::: {0}", this.tableDef.getTableName());
      TableDefinition newTableDef = new TableDefinition();
      newTableDef.setTableName(this.tableDef.getTableName());

      for (Object colDefObj : this.tableDef.getColumnList()) {
         ColumnDefinition colDef = (ColumnDefinition)((ColumnDefinition)colDefObj).clone();
         if (colDef.isKey()) {
            colDef.setNullable(false);
         }

         newTableDef.addColumnDefinition(colDef);
      }

      this.logger.info("Returning cloned table structure");
      return newTableDef;
   }

   private void migrateSchemaConfTables(Connection srcConnection, Connection destConnection) throws Exception {
      String newModuleName = null;
      boolean isResumeProcess = Boolean.FALSE;
      if (this.taskType == DBMigrationTask.DATABASE_SCHEMA_CONF.LEVEL1) {
         if (!this.createContraints) {
            this.logger.info("Going to read DatabaseSchema.conf for module " + this.moduleName);
            newModuleName = this.createSchema.readDataBaseSchema(this.moduleName, DBMigrationUtil.getDestDBType().toString().toLowerCase(Locale.ENGLISH));
            if (newModuleName == null) {
               return;
            }

            this.logger.info("Going to create schemas in DatabaseSchema.conf for module " + this.moduleName);
            this.handlerFactory.getProgressNotifier().printMessage("Going to create schemas in DatabaseSchema.conf for module " + this.moduleName);
            this.moduleName = newModuleName;
            String summaryObjID = this.moduleName + "_dbschema_conf";
            DBMigrationStatusUpdater.setTaskStartTime(summaryObjID);
            if (!DBMigrationStatusUpdater.proceedLevel1(summaryObjID)) {
               this.logger.log(Level.WARNING, "LEVEL1 process for {0} is already completed during previous installation, hence ignoring.", summaryObjID);
               DBMigrationStatusUpdater.updateLevelSatus(summaryObjID, true, destConnection);
               return;
            }

            DBMigrationStatusUpdater.OperationStatus status = DBMigrationStatusUpdater.setTableCreationStartTime(summaryObjID);
            if (DBMigrationStatusUpdater.OperationStatus.COMPLETED == status) {
               isResumeProcess = Boolean.TRUE;
            }

            this.handlerFactory.getProgressNotifier().startedLevel1(summaryObjID);
            this.createSchema.createSchemas(this.moduleName, true, false, false, destConnection, null);
            DBMigrationStatusUpdater.setTableCreationEndTime(summaryObjID, destConnection);
            List<String> schemaConfCreatedTableNames = this.createSchema.getSchemaConfCreatedTableNames(this.moduleName);
            if (schemaConfCreatedTableNames != null) {
               DBMigrationStatusUpdater.setDataPopulationStartTime(summaryObjID);

               for (String processedTabName : schemaConfCreatedTableNames) {
                  this.tableName = DBMigrationUtil.getDestDBAdapter().getTableName(processedTabName);
                  DBMigrationStatusUpdater.setTaskStartTime(this.tableName);
                  DBMigrationStatusUpdater.setTableCreationStartTime(this.tableName);
                  DBMigrationStatusUpdater.setTableCreationEndTime(this.tableName, destConnection);
                  this.tableDef = MetaDataUtil.getTableDefinitionByName(this.tableName);
                  DBMigrationStatusUpdater.setDataPopulationStartTime(this.tableName);
                  if (this.tableDef != null) {
                     this.migrateMickeyTableData(srcConnection, destConnection, isResumeProcess);
                  } else {
                     this.migrateNonMickeyTableData(
                        srcConnection,
                        destConnection,
                        this.handlerFactory.getNonMickeyMigrationHandler(processedTabName, DBMigrationHandlerFactory.HandlerLevel.TABLE),
                        isResumeProcess
                     );
                     DBMigrationUtil.addNonMickeyTable(this.tableName);
                  }

                  DBMigrationStatusUpdater.setDataPopulationEndTime(this.tableName);
                  DBMigrationStatusUpdater.updateLevelSatusForDataBaseSchemaConf(this.tableName, true, destConnection);
                  DBMigrationStatusUpdater.updateLevelSatusForDataBaseSchemaConf(this.tableName, false, destConnection);
                  DBMigrationStatusUpdater.setTaskEndTime(this.tableName);
                  this.tablesCreatedUsingSchemaConf.add(this.tableName);
                  this.tableName = null;
               }

               DBMigrationStatusUpdater.setDataPopulationEndTime(summaryObjID);
            }

            DBMigrationStatusUpdater.updateLevelSatusForDataBaseSchemaConf(summaryObjID, true, destConnection);
            DBMigrationStatusUpdater.setTaskEndTime(summaryObjID);
         } else {
            this.moduleName = this.createSchema.getModuleNameFromDataBaseSchemaConf(this.moduleName);
            if (this.moduleName != null) {
               this.handlerFactory
                  .getProgressNotifier()
                  .printMessage("Going to create schema constraints in DatabaseSchema.conf for module " + this.moduleName);
               String summaryObjIDx = this.moduleName + "_dbschema_conf";
               DBMigrationStatusUpdater.setTaskStartTime(summaryObjIDx);
               this.logger.info("Going to all constraints in DatabaseSchema.conf for module " + this.moduleName);
               this.createSchema.createSchemas(this.moduleName, false, true, false, destConnection, null);
               this.logger.info("Updating status for table [" + summaryObjIDx + "] after completion of " + this.taskType);
               DBMigrationStatusUpdater.updateLevelSatusForDataBaseSchemaConf(summaryObjIDx, true, destConnection);
               DBMigrationStatusUpdater.setTaskEndTime(summaryObjIDx);
            }
         }
      } else if (this.taskType == DBMigrationTask.DATABASE_SCHEMA_CONF.LEVEL2) {
         this.moduleName = this.createSchema.getModuleNameFromDataBaseSchemaConf(this.moduleName);
         if (this.moduleName != null) {
            String summaryObjIDx = this.moduleName + "_dbschema_conf";
            if (!DBMigrationStatusUpdater.proceedLevel2(summaryObjIDx, false)) {
               return;
            }

            this.handlerFactory.getProgressNotifier().startedLevel2(summaryObjIDx);
            DBMigrationStatusUpdater.setTaskStartTime(summaryObjIDx);
            this.createSchema.createSchemas(this.moduleName, false, false, true, destConnection, null);
            this.logger.info("Updating status for table [" + summaryObjIDx + "] after completion of " + this.taskType);
            DBMigrationStatusUpdater.updateLevelSatusForDataBaseSchemaConf(summaryObjIDx, false, destConnection);
            DBMigrationStatusUpdater.setTaskEndTime(summaryObjIDx);
         }
      }
   }

   private void migrateNonMickeyTables(Connection srcConnection, Connection destConnection) throws Exception {
      Statement statement = null;
      boolean isResumeProcess = Boolean.FALSE;

      try {
         DBMigrationStatusUpdater.setTaskStartTime(this.tableName);
         NonMickeyTablesMigrationHandler nonMickeyTableHandler = this.handlerFactory
            .getNonMickeyMigrationHandler(this.tableName, DBMigrationHandlerFactory.HandlerLevel.TABLE);
         statement = destConnection.createStatement();
         if (this.taskType == DBMigrationTask.NON_MICKEY_TABLE.LEVEL1) {
            if (!nonMickeyTableHandler.processTable(this.tableName)) {
               this.logger.log(Level.WARNING, "{0} creation skipped by handler.", new Object[]{this.tableName});
               DBMigrationStatusUpdater.updateLevelSatus(this.tableName, true, destConnection);
               DBMigrationStatusUpdater.skipTableCreation(this.tableName, destConnection);
               return;
            }

            DBMigrationStatusUpdater.OperationStatus status = DBMigrationStatusUpdater.setTableCreationStartTime(this.tableName);
            if (DBMigrationStatusUpdater.OperationStatus.SKIPPED == status) {
               this.logger.log(Level.WARNING, "{0} creation skipped.", new Object[]{this.tableName});
               DBMigrationStatusUpdater.updateLevelSatus(this.tableName, true, destConnection);
               DBMigrationStatusUpdater.skipTableCreation(this.tableName, destConnection);
               return;
            }

            if (DBMigrationStatusUpdater.OperationStatus.COMPLETED == status) {
               isResumeProcess = Boolean.TRUE;
               this.logger.log(Level.WARNING, "{0} is already created during previous migration, hence ignoring table creation process", this.tableName);
               return;
            }

            this.handlerFactory.getProgressNotifier().startedLevel1(this.tableName);
            String sqlForCreateTable = nonMickeyTableHandler.getSQLForCreateTable(this.tableName);
            if (sqlForCreateTable == null) {
               throw new IllegalArgumentException("Invalid create table query returned [" + sqlForCreateTable + "] for NON_MICKEY table " + this.tableName);
            }

            nonMickeyTableHandler.preInvokeForCreateTable(this.tableName, sqlForCreateTable);
            DBMigrationUtil.getDestDBAdapter().execute(statement, sqlForCreateTable);
            DBMigrationStatusUpdater.setTableCreationEndTime(this.tableName, destConnection);
            nonMickeyTableHandler.postInvokeForCreateTable(this.tableName);
            DBMigrationStatusUpdater.setDataPopulationStartTime(this.tableName);
            this.migrateNonMickeyTableData(srcConnection, destConnection, nonMickeyTableHandler, isResumeProcess);
            DBMigrationStatusUpdater.setDataPopulationEndTime(this.tableName);
            this.createAllConstratintsForNonMickeyTable(nonMickeyTableHandler, statement);
            this.logger.info("Updating status for table [" + this.tableName + "] after completion of " + this.taskType);
            DBMigrationStatusUpdater.updateLevelSatus(this.tableName, true, destConnection);
            DBMigrationUtil.addNonMickeyTable(this.tableName);
         } else if (this.taskType == DBMigrationTask.NON_MICKEY_TABLE.LEVEL2) {
            if (!DBMigrationStatusUpdater.proceedLevel2(this.tableName, false)) {
               return;
            }

            this.handlerFactory.getProgressNotifier().startedLevel2(this.tableName);
            this.createAllFKConstratintsForNonMickeyTable(nonMickeyTableHandler, statement);
            this.logger.info("Updating status for table [" + this.tableName + "] after completion of " + this.taskType);
            DBMigrationStatusUpdater.updateLevelSatus(this.tableName, false, destConnection);
         }

         DBMigrationStatusUpdater.setTaskEndTime(this.tableName);
      } finally {
         if (statement != null) {
            statement.close();
         }
      }
   }

   protected void migrateNonMickeyTableData(
      Connection srcConnection, Connection destConnection, NonMickeyTablesMigrationHandler nonMickeyTableHandler, boolean isResume
   ) throws Exception {
      if (this.handlerFactory.ignoreTableData(this.tableName)) {
         this.logger.warning("Table data migration skipped using configuration for the table:: " + this.tableName);
      } else {
         boolean auto_commit = false;
         boolean isTableDataMigrated = Boolean.FALSE;
         BulkLoad loadDatabuff = null;
         if (nonMickeyTableHandler != null) {
            this.logger.info("NonMickeyTableHandler " + nonMickeyTableHandler.getHandlerName() + " is defined for the table: " + this.tableName);
         }

         try {
            List<String> columnNames = nonMickeyTableHandler.getSelectColumns(this.tableName);
            String sqlForSelect = null;
            if (nonMickeyTableHandler != null) {
               sqlForSelect = nonMickeyTableHandler.getSQLForSelect(this.tableName, columnNames, isResume);
               this.logger.info("sqlForSelect ::: " + sqlForSelect);
            }

            if (sqlForSelect == null) {
               throw new IllegalArgumentException("Invalid select query returned [" + sqlForSelect + "] for NON_MICKEY table " + this.tableName);
            } else if (this.canUseMssqlBulkLoad(destConnection)) {
               this.migrateNonMickeyTableDataWithBulkCopy(srcConnection, destConnection, sqlForSelect);
            } else {
               DataSet tableRecords = null;
               PreparedStatement ps = null;
               Statement srcStatement = null;
               long migratedRows = 0L;

               try {
                  long approxRowCount = DBMigrationUtil.getDestDBAdapter().getApproxRowCount(this.tableName, destConnection.getMetaData());
                  auto_commit = srcConnection.getAutoCommit();
                  if (auto_commit) {
                     srcConnection.setAutoCommit(false);
                  }

                  tableRecords = RelationalAPI.getInstance().executeQuery(sqlForSelect, srcConnection, 0);
                  loadDatabuff = new BulkLoad(this.tableName, destConnection, DBMigrationUtil.getDestDBAdapter());
                  loadDatabuff.createTempTable(false);
                  int batchSizeForTable = this.handlerFactory.getBatchSizeForTable(this.tableName);
                  loadDatabuff.setBatchSize(batchSizeForTable);
                  loadDatabuff.setBufferSize(10);
                  loadDatabuff.setDBName(DBMigrationUtil.getDestDBType().toString().toLowerCase(Locale.ENGLISH));
                  loadDatabuff.setColumnNames(columnNames);

                  while (tableRecords.next()) {
                     isTableDataMigrated = Boolean.TRUE;

                     for (int i = 0; i < columnNames.size(); i++) {
                        loadDatabuff.setObject(columnNames.get(i), tableRecords.getValue(columnNames.get(i)));
                     }

                     migratedRows++;
                     loadDatabuff.flush();
                     this.handlerFactory.getProgressNotifier().migratedRows(this.tableName, approxRowCount, migratedRows);
                  }

                  this.logger
                     .info(
                        isTableDataMigrated
                           ? "Non Mickey Table " + this.tableName + " data migrated to destination DB"
                           : "No rows found for NonMickey table " + this.tableName
                     );
                  loadDatabuff.close();
               } finally {
                  if (tableRecords != null) {
                     tableRecords.close();
                  }

                  if (srcStatement != null) {
                     srcStatement.close();
                  }

                  if (ps != null) {
                     ps.close();
                  }

                  if (auto_commit) {
                     srcConnection.setAutoCommit(true);
                  }
               }
            }
         } catch (Exception var25) {
            if (loadDatabuff != null) {
               try {
                  loadDatabuff.forceClose();
               } catch (Exception var23) {
               }
            }

            this.logger.severe("Exception ocurred while migrating non mickey table: " + var25.getMessage());
            var25.printStackTrace();
            throw new Exception("Exception occured while migrating table data", var25);
         }
      }
   }

   protected void migrateNonMickeyTableDataWithBulkCopy(Connection srcConnection, Connection destConnection, String selectSQL) throws Exception {
      List<String> destDataTypes = new ArrayList<>();
      DatabaseMetaData dbmd = destConnection.getMetaData();

      try (ResultSet rs = dbmd.getColumns(null, null, this.tableName, null)) {
         while (rs.next()) {
            destDataTypes.add(rs.getString("TYPE_NAME"));
         }
      }

      boolean autoCommit = srcConnection.getAutoCommit();
      if (autoCommit) {
         srcConnection.setAutoCommit(false);
      }

      try (
         Statement stmt = DBMigrationUtil.getSrcDBAdapter().createStatement(srcConnection, 0);
         ResultSet rs = stmt.executeQuery(selectSQL);
         ResultSet extdResultSet = ExtdResultSetForBulkCopy.of(rs, destDataTypes);
      ) {
         MssqlDBAdapter mssqlDBAdapter = (MssqlDBAdapter)DBMigrationUtil.getDestDBAdapter();
         mssqlDBAdapter.doBulkCopy(destConnection, this.tableName, extdResultSet);
      } finally {
         if (autoCommit) {
            srcConnection.setAutoCommit(true);
         }
      }
   }

   private void createAllConstratintsForNonMickeyTable(NonMickeyTablesMigrationHandler nonMickeyTableHandler, Statement destStatement) throws SQLException {
      String sqlForCreateIndex = nonMickeyTableHandler.getSQLForCreateIndex(this.tableName);
      this.logger.info("Creating indexes for table " + this.tableName);
      if (sqlForCreateIndex != null) {
         nonMickeyTableHandler.preInvokeForCreateIndex(this.tableName, sqlForCreateIndex);
         destStatement.execute(sqlForCreateIndex);
         nonMickeyTableHandler.postInvokeForCreateIndex(this.tableName, sqlForCreateIndex);
      }

      this.logger.info("Creating PK for table " + this.tableName);
      String sqlForCreatePrimaryKey = nonMickeyTableHandler.getSQLForCreatePrimaryKey(this.tableName);
      if (sqlForCreatePrimaryKey != null) {
         nonMickeyTableHandler.preInvokeForCreatePK(this.tableName, sqlForCreatePrimaryKey);
         destStatement.execute(sqlForCreatePrimaryKey);
         nonMickeyTableHandler.postInvokeForCreatePK(this.tableName, sqlForCreatePrimaryKey);
      }

      this.logger.info("Creating UKs for table " + this.tableName);
      String sqlForCreateUniqueKey = nonMickeyTableHandler.getSQLForCreateUniqueKey(this.tableName);
      if (sqlForCreateUniqueKey != null) {
         nonMickeyTableHandler.preInvokeForCreateUK(this.tableName, sqlForCreateUniqueKey);
         destStatement.execute(sqlForCreateUniqueKey);
         nonMickeyTableHandler.postInvokeForCreateUK(this.tableName, sqlForCreateUniqueKey);
      }
   }

   private void createAllFKConstratintsForNonMickeyTable(NonMickeyTablesMigrationHandler nonMickeyTableHandler, Statement destStatement) throws SQLException {
      String sqlForCreateFK = nonMickeyTableHandler.getSQLForCreateForeignKey(this.tableName);
      this.logger.info("Creating FK for table " + this.tableName);
      if (sqlForCreateFK != null) {
         nonMickeyTableHandler.preInvokeForCreateFK(this.tableName, sqlForCreateFK);
         destStatement.execute(sqlForCreateFK);
         nonMickeyTableHandler.postInvokeForCreateFK(this.tableName, sqlForCreateFK);
      }
   }

   protected void executeQuery(Statement stmt, String sqlString) throws SQLException {
      this.logger.info("Going to execute query ::: " + sqlString);
      DBMigrationUtil.getDestDBAdapter().execute(stmt, sqlString);
   }

   private PreparedStatement getPreparedStatemetForTable(TableDefinition tableDef, Connection destConnection) throws QueryConstructionException, SQLException {
      Map<Column, Object> columnValueMap = new LinkedHashMap<>();

      for (String columnName : tableDef.getColumnNames()) {
         columnValueMap.put(Column.getColumn(tableDef.getTableName(), columnName), QueryConstants.PREPARED_STMT_CONST);
      }

      String insertSQL = DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getSQLForInsert(tableDef.getTableName(), columnValueMap);
      this.logger.log(Level.FINE, "Constructed insert sql ::: {0}", insertSQL);
      return destConnection.prepareStatement(insertSQL);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object call() throws Exception {
      return this.call();
   }

   public static enum ARCHIVE_TABLE implements TaskType {
      LEVEL1;

      @Override
      public int getOrdinal() {
         return 0;
      }
   }

   public static enum DATABASE_SCHEMA_CONF implements TaskType {
      LEVEL1,
      LEVEL2;

      @Override
      public int getOrdinal() {
         return 0;
      }
   }

   public static enum MICKEY_TABLE implements TaskType {
      LEVEL1,
      LEVEL2,
      CREATE_FK_TRIGGER,
      CREATE_FK_INDEX,
      RETRY_FAILED_FK;

      @Override
      public int getOrdinal() {
         return 0;
      }
   }

   public static enum NON_MICKEY_TABLE implements TaskType {
      LEVEL1,
      LEVEL2;

      @Override
      public int getOrdinal() {
         return 0;
      }
   }
}
