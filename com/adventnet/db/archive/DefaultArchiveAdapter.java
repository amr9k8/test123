package com.adventnet.db.archive;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CreateTableLike;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.InvalidTransactionException;
import javax.transaction.SystemException;
import javax.transaction.Transaction;

public class DefaultArchiveAdapter implements ArchiveAdapter {
   static final Logger LOGGER = Logger.getLogger(DefaultArchiveAdapter.class.getName());
   private static DBAdapter dbAdapter;
   private StorageAdapter storageAdap = null;
   private List<String> currentlyRunningTables = new ArrayList<>();
   private Set<String> archiveEnabledTableNames = new TreeSet<>();

   public DBAdapter getDBAdapter() {
      if (dbAdapter == null) {
         dbAdapter = RelationalAPI.getInstance().getDBAdapter();
      }

      return dbAdapter;
   }

   @Override
   public void moveArchivedTable(List<String> tableNamesToBeMoved) throws Exception {
      if (this.storageAdap != null) {
         this.storageAdap.moveArchiveTables(tableNamesToBeMoved);
      }
   }

   @Override
   public void cleanUpArchiveTables(List<String> tableNamesToBeDeleted) throws Exception {
      if (this.storageAdap != null) {
         this.storageAdap.cleanUpTables(tableNamesToBeDeleted);
      }
   }

   @Override
   public int startArchive(ArchivePolicyInfo policy) throws Exception {
      LOGGER.log(Level.INFO, "Defined policy :::: {0}", policy.toString());
      Long policyId = policy.getArchivePolicyID();
      if (this.isArchiveNotificationEnabled(policy.getArchivePolicyID())) {
         TableArchiverUtil.getPolicy(policyId).getNotificationHandler().startedArchiving(true);
         TableArchiverUtil.getPolicy(policyId).getNotificationHandler().currentRunningPolicy(policy);
      }

      String criteriaString = policy.getCriteriaString();
      String mode = policy.getArchiveMode();
      String liveTableName = policy.getTableName();
      Long threshold = policy.getThreshold();
      boolean proceed = this.checkThreshold(liveTableName, threshold);
      if (!proceed) {
         LOGGER.info("Threshold level not reached...");
         if (this.isArchiveNotificationEnabled(policyId)) {
            TableArchiverUtil.getPolicy(policyId).getNotificationHandler().completedArchiving(true, 3, null);
         }

         return 3;
      } else {
         Connection conn = RelationalAPI.getInstance().getConnection();
         ArchiveTableInfo arcTabInfo = null;

         byte tableNameVsArchiveTable;
         try {
            List<String> tableNamesToBeArchived = this.getAllRelatedTableNames(liveTableName);
            arcTabInfo = new ArchiveTableInfo(policy, tableNamesToBeArchived);
            Map<String, ArchiveTable> tableNameVsArchiveTablex = arcTabInfo.getArchiveMap();
            if (this.isArchiveNotificationEnabled(policyId)) {
               TableArchiverUtil.getPolicy(policyId).getNotificationHandler().tableNamesToBeArchived(tableNamesToBeArchived);
               TableArchiverUtil.getPolicy(policyId).getNotificationHandler().archiveMap(tableNameVsArchiveTablex);
            }

            LOGGER.info(tableNamesToBeArchived.toString());
            this.startedArchiving(liveTableName);
            DataObject archiveTableDetails = null;
            if (mode.equals("PULL")) {
               this.executeQueriesToPull(conn, liveTableName, criteriaString, tableNamesToBeArchived, tableNameVsArchiveTablex, policyId);
               archiveTableDetails = arcTabInfo.updateDetails();
            } else {
               if (!mode.equals("PUSH")) {
                  throw new Exception("Invalid archive mode specified... ");
               }

               if (criteriaString == null || criteriaString.length() == 0) {
                  throw new IllegalArgumentException("Criteria string cannot be null for mode PUSH");
               }

               this.executeQueriesToPush(conn, liveTableName, criteriaString, tableNamesToBeArchived, tableNameVsArchiveTablex, policyId);
               archiveTableDetails = arcTabInfo.updateDetails();
            }

            this.moveArchivedTable(arcTabInfo.getListOfArchivedTableNames());
            if (TableArchiverUtil.isArchiveRotationEnabled() && policy.getRotationCount() > 0) {
               LOGGER.log(Level.INFO, "Archive Rotation enabled..going to delete tables :" + this.rotateTables(policy).toString());
               this.deleteArchiveTable(this.rotateTables(policy));
            }

            if (this.isArchiveNotificationEnabled(policyId)) {
               TableArchiverUtil.getPolicy(policyId).getNotificationHandler().completedArchiving(true, 1, archiveTableDetails);
            }

            return 1;
         } catch (Exception var23) {
            var23.printStackTrace();
            if (this.isArchiveNotificationEnabled(policyId)) {
               TableArchiverUtil.getPolicy(policyId).getNotificationHandler().completedArchiving(false, 2, null);
            }

            tableNameVsArchiveTable = 2;
         } finally {
            this.completedArchiving(liveTableName);

            try {
               if (conn != null) {
                  conn.close();
               }
            } catch (Exception var22) {
               LOGGER.info("Error during connection close...");
               var22.printStackTrace();
            }
         }

         return tableNameVsArchiveTable;
      }
   }

   @Override
   public void deleteArchiveTable(List<String> tablesToBeDeleted) throws Exception {
      if (!tablesToBeDeleted.isEmpty()) {
         if (this.storageAdap != null) {
            this.storageAdap.cleanUpTables(tablesToBeDeleted);
         }

         List<String> queryList = new ArrayList<>();
         Connection conn = RelationalAPI.getInstance().getConnection();

         try {
            Criteria cri = new Criteria(Column.getColumn("ArchiveTableDetails", "ARCHIVED_TABLENAME"), tablesToBeDeleted.toArray(), 8);
            queryList.add(this.getDBAdapter().getSQLGenerator().getSQLForDelete("ArchiveTableDetails", cri));

            for (String tableName : tablesToBeDeleted) {
               queryList.add(this.getDBAdapter().getSQLGenerator().getSQLForDrop(tableName, false));
            }

            this.executeAllQueries(conn, queryList);
         } catch (Exception var15) {
            LOGGER.log(Level.INFO, "Error occured in rotating the archive tables..");
            var15.printStackTrace();
         } finally {
            try {
               if (conn != null) {
                  conn.close();
               }
            } catch (Exception var14) {
               var14.printStackTrace();
            }
         }
      }
   }

   private void executeAndNotify(Connection conn, Object query, String tableName, Long policyId) throws Exception {
      List queryList = new ArrayList();
      queryList.add(query);
      if (this.isArchiveNotificationEnabled(policyId)) {
         TableArchiverUtil.getPolicy(policyId).getNotificationHandler().processTable(tableName);
         this.executeAllQueries(conn, queryList);
         TableArchiverUtil.getPolicy(policyId).getNotificationHandler().finishedTable(tableName);
      } else {
         this.executeAllQueries(conn, queryList);
      }
   }

   private void executeQueriesToPush(
      Connection conn,
      String liveTableName,
      String criteriaString,
      List<String> tableNamesToBeArchived,
      Map<String, ArchiveTable> tableNameVsArchiveTable,
      Long policyId
   ) throws Exception {
      List<String> childTablesOfLiveTable = MetaDataUtil.getAllSlaveTableNames(liveTableName);
      Criteria cri = this.formArchiveCriteria(liveTableName, criteriaString);
      boolean isEmptyTableClone = cri == null;
      ArchiveTable arcTable = tableNameVsArchiveTable.get(liveTableName);
      Map<String, ArchiveTable> arcMap = new HashMap<>();
      arcMap.put(liveTableName, arcTable);
      List<String> tableList = new ArrayList<>();
      tableList.add(liveTableName);
      SelectQuery sQueryToGetLiveData = null;
      if (!isEmptyTableClone) {
         sQueryToGetLiveData = QueryConstructor.get(tableList, cri);
      }

      CreateTableLike cloneTableDetails = new CreateTableLike(liveTableName, sQueryToGetLiveData, tableNameVsArchiveTable, true);
      this.executeAndNotify(
         conn,
         this.getDBAdapter().getSQLGenerator().getSQLForCreateArchiveTable(cloneTableDetails, null, true),
         tableNameVsArchiveTable.get(liveTableName).getArchiveTableName(),
         policyId
      );
      this.executeAndNotify(conn, this.getDBAdapter().getSQLGenerator().getSQLForDelete(liveTableName, cri), liveTableName, policyId);

      for (String childTableName : childTablesOfLiveTable) {
         List<String> masterTablesOfSlave = MetaDataUtil.getMasterTableNames(childTableName);
         List<String> parentTablesOfChild = new ArrayList<>();

         for (String masterTabName : masterTablesOfSlave) {
            if (childTablesOfLiveTable.contains(masterTabName) || liveTableName.equals(masterTabName)) {
               parentTablesOfChild.add(masterTabName);
            }
         }

         String cloneTableQuery = this.cloneTableStructureToPushData(childTableName, parentTablesOfChild, tableNameVsArchiveTable);
         this.executeAndNotify(conn, cloneTableQuery, childTableName, policyId);
      }
   }

   protected void executeQueriesToPull(
      Connection conn,
      String liveTableName,
      String criteriaString,
      List<String> tableNamesToBeArchived,
      Map<String, ArchiveTable> tableNameVsArchiveTable,
      Long policyId
   ) throws Exception {
      List queryList = new ArrayList();
      List<String> childTablesOfLiveTable = MetaDataUtil.getAllSlaveTableNames(liveTableName);
      queryList.addAll(this.getQueriesToRenameTables(tableNamesToBeArchived, tableNameVsArchiveTable));
      this.executeAllQueries(conn, queryList);
      String archiveTableName = tableNameVsArchiveTable.get(liveTableName).getArchiveTableName();
      Criteria cri = this.formArchiveCriteria(archiveTableName, criteriaString);
      Table table = new Table(liveTableName, archiveTableName);
      List tableList = new ArrayList();
      tableList.add(table);
      QueryUtil.setTypeForCriteria(cri, tableList);
      boolean isEmptyTableClone = cri == null;
      LOGGER.log(Level.INFO, "isOnlyTableClone ::: {0}", isEmptyTableClone);
      List<String> tableName = new ArrayList<>();
      tableName.add(liveTableName);
      SelectQuery sQueryToGetLiveData = null;
      if (!isEmptyTableClone) {
         sQueryToGetLiveData = QueryConstructor.get(tableName, cri, tableNameVsArchiveTable);
      }

      CreateTableLike mainTableClone = new CreateTableLike(liveTableName, sQueryToGetLiveData, tableNameVsArchiveTable, true);
      this.executeAndNotify(
         conn,
         this.getDBAdapter().getSQLGenerator().getSQLForCreateArchiveTable(mainTableClone, null, false),
         tableNameVsArchiveTable.get(liveTableName).getArchiveTableName(),
         policyId
      );

      for (String childTableName : childTablesOfLiveTable) {
         String cloneTableQuery = null;
         if (isEmptyTableClone) {
            cloneTableQuery = this.cloneTableStructureAndPullData(childTableName, Collections.EMPTY_LIST, tableNameVsArchiveTable, isEmptyTableClone);
         } else {
            List<String> masterTablesOfSlave = MetaDataUtil.getMasterTableNames(childTableName);
            List<String> parentTablesOfChild = new ArrayList<>();

            for (String masterTabName : masterTablesOfSlave) {
               if (childTablesOfLiveTable.contains(masterTabName) || liveTableName.equals(masterTabName)) {
                  parentTablesOfChild.add(masterTabName);
               }
            }

            cloneTableQuery = this.cloneTableStructureAndPullData(childTableName, parentTablesOfChild, tableNameVsArchiveTable, isEmptyTableClone);
         }

         this.executeAndNotify(conn, cloneTableQuery, childTableName, policyId);
      }

      queryList = new ArrayList();

      for (int index = childTablesOfLiveTable.size() - 1; index >= 0; index--) {
         String childTable = childTablesOfLiveTable.get(index);
         queryList.addAll(this.getDBAdapter().getATQForRemoveAllConstraints(tableNameVsArchiveTable.get(childTable)));
      }

      queryList.addAll(this.getDBAdapter().getATQForRemoveAllConstraints(tableNameVsArchiveTable.get(liveTableName)));
      queryList.addAll(this.handleCopyConstraintQuery(liveTableName, tableNameVsArchiveTable, isEmptyTableClone));

      for (String childTable : childTablesOfLiveTable) {
         queryList.addAll(this.handleCopyConstraintQuery(childTable, tableNameVsArchiveTable, isEmptyTableClone));
      }

      queryList.addAll(this.getQueriesToVisibleTables(tableNamesToBeArchived, tableNameVsArchiveTable));
      this.executeAllQueries(conn, queryList);
   }

   private List<AlterTableQuery> getQueriesToRenameTables(List<String> tableNameList, Map<String, ArchiveTable> tableNameVsArchiveTable) throws QueryConstructionException {
      List<AlterTableQuery> qryList = new ArrayList<>();

      for (String tableName : tableNameList) {
         ArchiveTable table = tableNameVsArchiveTable.get(tableName);
         AlterTableQuery renameQuery = new AlterTableQueryImpl(table.getTableName());
         renameQuery.renameTable(table.getArchiveTableName());
         qryList.add(renameQuery);
      }

      return qryList;
   }

   private List<String> getQueriesToVisibleTables(List<String> tableNamesToBeRenamed, Map<String, ArchiveTable> tableNameVsArchiveTable) throws QueryConstructionException {
      List<String> qryList = new ArrayList<>();

      for (String tableName : tableNamesToBeRenamed) {
         AlterTableQuery renameQuery = new AlterTableQueryImpl(
            tableNameVsArchiveTable.get(tableName), tableNameVsArchiveTable.get(tableName).getInvisibleTableName()
         );
         renameQuery.renameTable(tableName);
         qryList.add(this.getSQLStringForAlterQuery(renameQuery));
      }

      return qryList;
   }

   private String cloneTableStructureAndPullData(
      String tableNameToBeCreated, List<String> tableNamesToBeJoined, Map<String, ArchiveTable> tableNameVsArchiveTable, boolean isEmptyClone
   ) throws Exception {
      List<String> tableNames = new ArrayList<>();
      SelectQuery selectSQL = null;
      List<String> archivedTableNames = new ArrayList<>();

      for (String joinTableName : tableNamesToBeJoined) {
         archivedTableNames.add(tableNameVsArchiveTable.get(joinTableName).getArchiveTableAlias());
      }

      if (!isEmptyClone) {
         tableNames.addAll(tableNamesToBeJoined);
         tableNames.add(tableNameToBeCreated);
         selectSQL = QueryConstructor.get(tableNames, (Criteria)null, tableNameVsArchiveTable);

         for (Column column : selectSQL.getSelectColumns()) {
            if (archivedTableNames.contains(column.getTableAlias())) {
               selectSQL.removeSelectColumn(column);
            }
         }
      }

      CreateTableLike cloneTableDetails = new CreateTableLike(tableNameToBeCreated, selectSQL, tableNameVsArchiveTable, true);
      return this.getDBAdapter().getSQLGenerator().getSQLForCreateArchiveTable(cloneTableDetails, (String)null, false);
   }

   private String cloneTableStructureToPushData(
      String tableNameToBeQueried, List<String> tableNamesToBeJoined, Map<String, ArchiveTable> tableNameVsArchiveTable
   ) throws Exception {
      List<String> tableNames = new ArrayList<>();
      tableNames.addAll(tableNamesToBeJoined);
      tableNames.add(tableNameToBeQueried);
      SelectQuery selectSQL = QueryConstructor.get(tableNames, (Criteria)null);

      for (Column column : selectSQL.getSelectColumns()) {
         if (tableNamesToBeJoined.contains(column.getTableAlias())) {
            selectSQL.removeSelectColumn(column);
         }
      }

      CreateTableLike cloneTableDetails = new CreateTableLike(tableNameToBeQueried, selectSQL, tableNameVsArchiveTable, true);
      return this.getDBAdapter().getSQLGenerator().getSQLForCreateArchiveTable(cloneTableDetails, null, true);
   }

   protected Criteria formArchiveCriteria(String tableName, String criteriaString) {
      if (criteriaString != null && criteriaString.length() != 0) {
         String criStr = criteriaString.replace("$", tableName);
         return new Criteria(criStr);
      } else {
         return null;
      }
   }

   protected void executeAllQueries(Connection connection, List queryList) throws SQLException, QueryConstructionException {
      boolean isCommitRequired = false;
      boolean isExecuted = false;
      if (connection.getAutoCommit()) {
         isCommitRequired = true;
         connection.setAutoCommit(false);
      }

      Statement statement = null;

      try {
         statement = connection.createStatement();

         for (Object sql : queryList) {
            LOGGER.log(Level.INFO, "Going to execute ::: {0}", sql);
            if (sql instanceof String) {
               if (sql != null && sql.toString().length() != 0) {
                  dbAdapter.executeAndcheck(statement, sql.toString());
               }
            } else if (sql instanceof AlterTableQuery) {
               String atqStr = this.getSQLStringForAlterQuery((AlterTableQuery)sql);
               LOGGER.log(Level.INFO, "Going to execute ::: {0}", atqStr);
               dbAdapter.executeAndcheck(statement, atqStr);
            }
         }

         if (isCommitRequired) {
            connection.commit();
            connection.setAutoCommit(true);
         }

         isExecuted = true;
      } catch (SQLException var12) {
         throw var12;
      } finally {
         if (isCommitRequired && !isExecuted) {
            connection.rollback();
         }

         if (statement != null) {
            statement.close();
         }
      }
   }

   protected String getSQLStringForAlterQuery(AlterTableQuery atq) throws QueryConstructionException {
      return this.getDBAdapter().getSQLGenerator().getSQLForAlterTable(atq);
   }

   private List<AlterTableQuery> handleCopyConstraintQuery(String tableName, Map<String, ArchiveTable> tableNameVsArchiveTable, boolean isEmptyTableClone) throws Exception {
      CreateTableLike cloneTableDetails = new CreateTableLike(tableName, null, tableNameVsArchiveTable, true);
      return this.getDBAdapter().getAlterQueryForCopyAllConstraints(cloneTableDetails, isEmptyTableClone);
   }

   @Override
   public void setStorageAdapter(StorageAdapter storageAdapter) throws Exception {
      this.storageAdap = storageAdapter;
   }

   private boolean checkThreshold(String tableName, Long threshold) throws SQLException, QueryConstructionException {
      if (threshold != null && threshold != 0L) {
         SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
         Column count = Column.getColumn(null, "*").count();
         count.setColumnAlias("ROW_COUNT");
         query.addSelectColumn(count);
         Connection connection = null;
         DataSet ds = null;
         Long rowCount = 0L;

         try {
            connection = RelationalAPI.getInstance().getConnection();
            ds = RelationalAPI.getInstance().executeQuery(query, connection);
            if (ds.next()) {
               rowCount = ds.getLong(count.getColumnAlias());
            }
         } finally {
            try {
               if (ds != null) {
                  ds.close();
               }
            } catch (Exception var17) {
               var17.printStackTrace();
            }

            try {
               if (connection != null) {
                  connection.close();
               }
            } catch (Exception var16) {
               var16.printStackTrace();
            }
         }

         return rowCount >= threshold;
      } else {
         return true;
      }
   }

   @Override
   public boolean isArchiveFailedTable(SQLException sqle, String tableName) {
      if (this.isArchiveRunning(tableName)) {
         LOGGER.warning("Table Archiving is running");
         return false;
      } else {
         return this.getDBAdapter().isTableNotFoundException(sqle);
      }
   }

   @Override
   public void restoreUnArchivedInvisibleTable(String tableName, Connection conn, SQLException sqle) {
      try {
         if (this.isArchiveFailedTable(sqle, tableName) && this.getArchiveEnabledTableNames().contains(tableName)) {
            LOGGER.warning("restoreUnArchivedInvisibleTable is running for " + tableName);
            this.restoreUnArchivedInvisibleTable(tableName, conn);
         }
      } catch (Throwable var5) {
         LOGGER.info("Error Occured in restoreUnArchivedInvisibleTable :: " + var5.getMessage());
      }
   }

   private void restoreUnArchivedInvisibleTable(String tableName, Connection conn) {
      if (this.isArchiveRunning(tableName)) {
         LOGGER.warning("Table archive is running for the table " + tableName + ", hence ignoring restore process");
      } else {
         try {
            for (String tabName : this.getAllRelatedTableNames(tableName)) {
               this.restoreTableIfNotExist(tabName, conn);
            }
         } catch (MetaDataException var5) {
            LOGGER.fine("Exception occured while restoring unarchived invisible tablename :: " + var5.getMessage());
         } catch (DataAccessException var6) {
            LOGGER.fine("Exception occured while restoring unarchived invisible tablename :: " + var6.getMessage());
         } catch (SQLException var7) {
            LOGGER.fine("Exception occured while restoring unarchived invisible tablename :: " + var7.getMessage());
         } catch (QueryConstructionException var8) {
            LOGGER.fine("Exception occured while restoring unarchived invisible tablename :: " + var8.getMessage());
         }
      }
   }

   private void restoreTableIfNotExist(String tabName, Connection conn) throws SQLException, QueryConstructionException {
      LOGGER.warning("Restoring table _" + tabName);
      AlterTableQuery rename = new AlterTableQueryImpl(Table.getTable(tabName), "__" + tabName);
      rename.renameTable(tabName);
      Transaction suspendedTrans = null;

      try {
         suspendedTrans = DataAccess.getTransactionManager().getTransaction();
         if (suspendedTrans != null) {
            DataAccess.getTransactionManager().suspend();
         }

         Connection newConn = null;

         try {
            newConn = suspendedTrans != null ? RelationalAPI.getInstance().getConnection() : conn;
            if (!this.getDBAdapter().isTablePresentInDB(newConn, null, tabName) && this.getDBAdapter().isTablePresentInDB(newConn, null, "__" + tabName)) {
               LOGGER.fine("isTransactionSuspended ? " + (suspendedTrans != null) + " :: isAutoCommit ? " + conn.getAutoCommit());
               this.getDBAdapter().alterTable(newConn, rename);
            } else {
               LOGGER.warning("Table exists :: " + tabName);
            }
         } finally {
            if (suspendedTrans != null) {
               try {
                  if (newConn != null) {
                     newConn.close();
                  }
               } catch (SQLException var15) {
                  var15.printStackTrace();
               }

               DataAccess.getTransactionManager().resume(suspendedTrans);
            }
         }
      } catch (SystemException var17) {
         LOGGER.warning("Restoring unarchived table failed " + tabName);
         var17.printStackTrace();
      } catch (InvalidTransactionException var18) {
         LOGGER.warning("Restoring unarchived table failed " + tabName);
         var18.printStackTrace();
      } catch (IllegalStateException var19) {
         LOGGER.warning("Restoring unarchived table failed " + tabName);
         var19.printStackTrace();
      }
   }

   @Override
   public boolean isArchiveRunning(String tableName) {
      return this.currentlyRunningTables.contains(tableName);
   }

   protected void startedArchiving(String tableName) {
      this.currentlyRunningTables.add(tableName);
   }

   protected void completedArchiving(String tableName) {
      this.currentlyRunningTables.remove(tableName);
   }

   protected List<String> getAllRelatedTableNames(String liveTableName) throws MetaDataException, DataAccessException {
      List<String> tableNamesToBeArchived = new ArrayList<>();
      tableNamesToBeArchived.add(liveTableName);
      tableNamesToBeArchived.addAll(MetaDataUtil.getAllSlaveTableNames(liveTableName));
      return PersistenceUtil.sortTables(tableNamesToBeArchived);
   }

   public Set<String> getArchiveEnabledTableNames() {
      this.addArchiveEnabledTableNames();
      LOGGER.fine("Table archiving enabled tables :: " + this.archiveEnabledTableNames);
      return this.archiveEnabledTableNames;
   }

   private void addArchiveEnabledTableNames() {
      try {
         String tableName = "";
         List<ArchivePolicyInfo> policyList = TableArchiverUtil.getAllPolicies();
         if (policyList != null) {
            for (ArchivePolicyInfo policy : policyList) {
               if ((tableName = policy.getTableName()) != null) {
                  this.archiveEnabledTableNames.addAll(this.getAllRelatedTableNames(tableName));
               }
            }
         } else {
            LOGGER.info("Policy list is not initialised in TableArchiverUtil");
         }
      } catch (MetaDataException var5) {
         LOGGER.info("Error Occured in getting Archive enabled table names.");
         var5.printStackTrace();
      } catch (DataAccessException var6) {
         LOGGER.info("Error Occured in getting Archive enabled table names.");
         var6.printStackTrace();
      }
   }

   @Override
   public boolean isArchiveNotificationEnabled(Long policyID) throws Exception {
      return TableArchiverUtil.getPolicy(policyID) != null && TableArchiverUtil.getPolicy(policyID).getNotificationHandler() != null;
   }

   @Override
   public void restoreFromArchive(String archiveTable, Criteria criteriaString) throws Exception {
      SelectQuery sQuery = null;
      StringBuffer buff = null;
      Connection conn = null;
      RelationalAPI relapi = RelationalAPI.getInstance();

      try {
         if (!TableArchiverUtil.isArchiveTableExists(archiveTable)) {
            throw new DataAccessException("Archive table specified is not present in the db..");
         }

         conn = relapi.getConnection();
         String actualTable = TableArchiverUtil.getActualTable(archiveTable);
         List<String> columnNamesDB_archiveTable = this.getDBAdapter().getColumnNamesFromDB(archiveTable, null, conn.getMetaData());
         List<String> columnNamesDB_actualTable = this.getDBAdapter().getColumnNamesFromDB(actualTable, null, conn.getMetaData());
         if (!this.compareDbVsMetaDataColumnNames(columnNamesDB_archiveTable, columnNamesDB_actualTable)) {
            throw new DataAccessException("Restore Failed..Table schema of the archive and actual table are different");
         }

         List<String> tableList = new ArrayList<>();
         tableList.add(archiveTable);
         sQuery = QueryConstructor.get(tableList, criteriaString);
         buff = new StringBuffer();
         buff.append("INSERT INTO ");
         buff.append(actualTable);
         buff.append(" ");
         buff.append(this.getDBAdapter().getSQLGenerator().getSQLForSelect(sQuery));
         LOGGER.log(Level.INFO, "Going to restore data from archive table [ {0} ]", archiveTable);
         List<String> queryList = new ArrayList<>();
         queryList.add(buff.toString());
         this.executeAllQueries(conn, queryList);
         queryList = new ArrayList<>();
         queryList.add(this.getDBAdapter().getSQLGenerator().getSQLForDelete(archiveTable, criteriaString));
         this.executeAllQueries(conn, queryList);
      } catch (SQLException var21) {
         LOGGER.log(Level.INFO, "Error Occured in restoring data");
         throw var21;
      } catch (DataAccessException var22) {
         LOGGER.log(Level.INFO, "Error Occured in restoring data");
         throw var22;
      } finally {
         try {
            if (conn != null) {
               conn.close();
            }
         } catch (Exception var20) {
            var20.printStackTrace();
         }
      }
   }

   private boolean compareDbVsMetaDataColumnNames(List<String> columnNamesDB, List<String> columnNames) {
      if (columnNamesDB.size() != columnNames.size()) {
         return false;
      } else {
         for (String Col : columnNames) {
            if (!this.checkCaseInsensitiveColumn(columnNamesDB, Col)) {
               return false;
            }
         }

         return true;
      }
   }

   private boolean checkCaseInsensitiveColumn(List<String> columnNamesDB, String col) {
      for (String dbCol : columnNamesDB) {
         if (col.equalsIgnoreCase(dbCol)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public DataSet getArchiveData(String archiveTable, Criteria cri, Connection conn) throws Exception {
      SelectQuery sQuery = null;

      try {
         if (this.storageAdap != null) {
            return this.storageAdap.getArchiveData(archiveTable, cri);
         } else {
            String actualTable = TableArchiverUtil.getActualTable(archiveTable);
            List<String> tableList = new ArrayList<>();
            tableList.add(actualTable);
            Map<String, ArchiveTable> arcMap = new HashMap<>();
            arcMap.put(actualTable, new ArchiveTable(actualTable, archiveTable, null));
            sQuery = QueryConstructor.get(tableList, cri, arcMap);
            return this.getArchiveData(sQuery, conn);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Error occured in getting archive data");
         var8.printStackTrace();
         return null;
      }
   }

   @Override
   public DataSet getArchiveData(SelectQuery query, Connection conn) throws Exception {
      RelationalAPI relapi = RelationalAPI.getInstance();
      DataSet ds = null;

      try {
         if (this.storageAdap != null) {
            return this.storageAdap.getArchiveData(query);
         }

         new ArrayList();
         String sql = this.getDBAdapter().getSQLGenerator().getSQLForSelect(query);
         ds = relapi.executeQuery(sql, conn);
      } catch (Exception var7) {
         LOGGER.log(Level.INFO, "Error occured in getting archive data");
         var7.printStackTrace();
         ds = null;
      }

      return ds;
   }

   private List<String> rotateTables(ArchivePolicyInfo policy) throws Exception {
      List<String> tablesToBeDeleted = new ArrayList<>();
      DataSet dataSet = null;
      Connection conn = null;

      Object var15;
      try {
         int count = TableArchiverUtil.getArchivedTableCount(policy.getArchivePolicyID());
         conn = RelationalAPI.getInstance().getConnection();
         SelectQuery dateSql = new SelectQueryImpl(Table.getTable("ArchiveTableDetails"));
         Column col = new Column("ArchiveTableDetails", "ARCHIVED_DATE");
         col.setColumnAlias("Archiveddate");
         dateSql.addSelectColumn(col.distinct());
         Criteria c1 = new Criteria(Column.getColumn("ArchiveTableDetails", "ARCHIVE_POLICY_ID"), policy.getArchivePolicyID(), 0);
         dateSql.addSortColumn(new SortColumn(col, false));
         dateSql.setCriteria(c1);
         dateSql.setRange(new Range(policy.getRotationCount() + 1, count));
         ArrayList<String> dateList = new ArrayList<>();
         dataSet = RelationalAPI.getInstance().executeQuery(dateSql, conn);

         while (dataSet.next()) {
            dateList.add(dataSet.getAsString(1));
         }

         SelectQuery tableSql = new SelectQueryImpl(Table.getTable("ArchiveTableDetails"));
         Criteria c2 = new Criteria(Column.getColumn("ArchiveTableDetails", "ARCHIVE_POLICY_ID"), policy.getArchivePolicyID(), 0);
         tableSql.addSelectColumn(Column.getColumn(null, "*"));
         Criteria cri = new Criteria(Column.getColumn("ArchiveTableDetails", "ARCHIVED_DATE"), dateList.toArray(), 8);
         cri = cri.and(c2);
         tableSql.setCriteria(cri);
         DataObject dobj = DataAccess.get(tableSql);
         Iterator itr = dobj.getRows("ArchiveTableDetails");

         while (itr.hasNext()) {
            tablesToBeDeleted.add((String)((Row)itr.next()).get(4));
         }

         var15 = tablesToBeDeleted;
      } catch (Exception var27) {
         var27.printStackTrace();
         throw var27;
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var26) {
            var26.printStackTrace();
         }

         try {
            if (conn != null) {
               conn.close();
            }
         } catch (Exception var25) {
            var25.printStackTrace();
         }
      }

      return (List<String>)var15;
   }

   @Override
   public void restoreUnArchivedInvisibleTable(Collection<Table> tableList, Connection conn, SQLException sqle) {
      if (tableList != null) {
         List<String> restoredTables = new ArrayList<>();

         for (Table tableIns : tableList) {
            String tableName = tableIns.getTableName();
            if (!restoredTables.contains(tableName)) {
               this.restoreUnArchivedInvisibleTable(tableIns.getTableName(), conn, sqle);
               restoredTables.add(tableName);
            }
         }
      }
   }
}
