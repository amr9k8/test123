package com.adventnet.db.migration.report;

import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.zoho.cp.LogicalConnection;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

final class DBMTableStatus {
   private static final Logger LOGGER = Logger.getLogger(DBMTableStatus.class.getName());
   static final String DBM_PROCESS_STATS_TABLENAME = "DBMProcessStats";
   private static String insertSQL = null;
   private static Map<String, String> updateSQLMap = new ConcurrentHashMap<>();
   private String tableName = null;
   private boolean level1Status = false;
   private boolean level2Status = false;
   private List<String> level1QueryKeys = new ArrayList<>();
   private List<String> level2QueryKeys = new ArrayList<>();
   private boolean isTableCreated = false;
   private boolean isTableSkipped = false;
   private List<String> skippedConstraintNames = new ArrayList<>();
   private boolean isEntryAddedInTable = false;

   public static void initialize() {
      insertSQL = null;
      updateSQLMap = new ConcurrentHashMap<>();
   }

   protected DBMTableStatus(String tabName) {
      this.tableName = tabName;
   }

   protected String getLevel1CompletedKeys() {
      return this.level1QueryKeys.toString();
   }

   protected List<String> getLevel1CompletedKeysList() {
      return this.level1QueryKeys;
   }

   protected List<String> getSkippedConstraintNames() {
      return this.skippedConstraintNames;
   }

   protected void appendConstraintKeyName(String querykey) {
      this.skippedConstraintNames.add(querykey);
   }

   protected String getSkippedConstraintKeys() {
      return this.skippedConstraintNames.toString();
   }

   protected String getLevel2CompletedKeys() {
      return this.level2QueryKeys.toString();
   }

   protected List<String> getLevel2CompletedKeysList() {
      return this.level2QueryKeys;
   }

   protected void appendLevel1KeyName(String querykey) {
      this.level1QueryKeys.add(querykey);
   }

   protected void appendLevel2KeyName(String querykey) {
      this.level2QueryKeys.add(querykey);
   }

   protected void setLevel1KeyNames(String fetchedString) {
      this.splitAndAddToList(this.level1QueryKeys, fetchedString);
   }

   protected void setLevel2KeyNames(String fetchedString) {
      this.splitAndAddToList(this.level2QueryKeys, fetchedString);
   }

   private void splitAndAddToList(List<String> list, String keyString) {
      if (keyString != null) {
         for (String string : keyString.split("[,\\[\\]]")) {
            list.add(string.trim());
         }
      }
   }

   protected void setLevel1Status(boolean level1Status) {
      this.level1Status = level1Status;
   }

   protected void setLevel2Status(boolean level2Status) {
      this.level2Status = level2Status;
   }

   protected void setTableCreated(boolean isTableCreated) {
      this.isTableCreated = isTableCreated;
   }

   protected void setSkipTableCreation(boolean isSkipped) {
      this.isTableSkipped = isSkipped;
   }

   protected boolean isTableSkipped() {
      return this.isTableSkipped;
   }

   protected boolean isTableCreated() {
      return this.isTableCreated;
   }

   protected boolean isLevel1Completed() {
      return this.level1Status;
   }

   protected boolean isLevel2Completed() {
      return this.level2Status;
   }

   protected synchronized void addEntryInStatusTable(Connection destConnection) throws QueryConstructionException, SQLException {
      if (this.isEntryAddedInTable()) {
         LOGGER.warning("Adding skip entry ignored for table " + this.tableName + ". Entry already exists in DB");
      } else {
         PreparedStatement preparedStatementForStatusInsert = null;
         boolean isAutoCommitTrue = destConnection.getAutoCommit();
         int transactionIsolation = destConnection.getTransactionIsolation();

         try {
            if (isAutoCommitTrue) {
               destConnection.setAutoCommit(false);
            }

            ((LogicalConnection)destConnection).getPhysicalConnection().setTransactionIsolation(8);
            preparedStatementForStatusInsert = this.getPreparedStatementForStatusInsert(destConnection);
            preparedStatementForStatusInsert.setString(1, this.tableName);
            preparedStatementForStatusInsert.execute();
            destConnection.commit();
            this.setEntryAddedInTable(true);
         } catch (SQLException var9) {
            destConnection.rollback();
            var9.printStackTrace();
            throw var9;
         } finally {
            if (preparedStatementForStatusInsert != null) {
               preparedStatementForStatusInsert.close();
            }

            if (isAutoCommitTrue) {
               destConnection.setAutoCommit(isAutoCommitTrue);
            }

            ((LogicalConnection)destConnection).getPhysicalConnection().setTransactionIsolation(transactionIsolation);
         }
      }
   }

   protected void updateStatusDetails(Object value, Connection destConnection, boolean isLevel1) throws QueryConstructionException, SQLException {
      String columnName = null;
      String valueStr = null;
      if (isLevel1) {
         this.appendLevel1KeyName((String)value);
         columnName = "LEVEL1_QUERY_KEYS";
         valueStr = this.level1QueryKeys.toString();
      } else {
         this.appendLevel2KeyName((String)value);
         columnName = "LEVEL2_QUERY_KEYS";
         valueStr = this.level2QueryKeys.toString();
      }

      this.updateStatusDetails(columnName, valueStr, destConnection);
   }

   protected synchronized void updateStatusDetails(String columnName, Object value, Connection destConnection) throws QueryConstructionException, SQLException {
      List<String> columnNames = new ArrayList<>();
      columnNames.add(columnName);
      Map<String, Object> columnVsValue = new HashMap<>();
      columnVsValue.put(columnName, value);
      this.updateStatusDetails(columnNames, columnVsValue, destConnection);
   }

   protected synchronized void updateStatusDetails(List<String> columnNames, Map<String, Object> columnVsValue, Connection destConnection) throws QueryConstructionException, SQLException {
      PreparedStatement preparedStatementForStatusUpdate = null;
      boolean isAutoCommitTrue = destConnection.getAutoCommit();

      try {
         if (isAutoCommitTrue) {
            destConnection.setAutoCommit(false);
         }

         preparedStatementForStatusUpdate = this.getPreparedStatementForStatusUpdate(destConnection, columnNames);
         int i = 1;

         for (String column : columnVsValue.keySet()) {
            preparedStatementForStatusUpdate.setObject(i, columnVsValue.get(column));
            i++;
         }

         preparedStatementForStatusUpdate.setString(i, this.tableName);
         preparedStatementForStatusUpdate.execute();
         destConnection.commit();
      } catch (SQLException var12) {
         destConnection.rollback();
         var12.printStackTrace();
         throw var12;
      } finally {
         if (preparedStatementForStatusUpdate != null) {
            preparedStatementForStatusUpdate.close();
         }

         if (isAutoCommitTrue) {
            destConnection.setAutoCommit(isAutoCommitTrue);
         }
      }
   }

   protected PreparedStatement getPreparedStatementForStatusInsert(Connection destConnection) throws QueryConstructionException, SQLException {
      if (insertSQL == null) {
         Map<Column, Object> columnValueMap = new LinkedHashMap<>();
         columnValueMap.put(Column.getColumn("DBMProcessStats", "TABLE_NAME"), QueryConstants.PREPARED_STMT_CONST);
         insertSQL = DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getSQLForInsert("DBMProcessStats", columnValueMap);
         LOGGER.log(Level.INFO, "Constructed insert sql ::: {0}", insertSQL);
      }

      return destConnection.prepareStatement(insertSQL);
   }

   protected PreparedStatement getPreparedStatementForStatusUpdate(Connection destConnection, List<String> columnNames) throws QueryConstructionException, SQLException {
      String updateSQL = updateSQLMap.get(columnNames.toString());
      if (updateSQL == null) {
         Map<Column, Object> columnValueMap = new LinkedHashMap<>();

         for (String columnName : columnNames) {
            columnValueMap.put(Column.getColumn("DBMProcessStats", columnName), QueryConstants.PREPARED_STMT_CONST);
         }

         Criteria criteria = new Criteria(Column.getColumn("DBMProcessStats", "TABLE_NAME"), QueryConstants.PREPARED_STMT_CONST, 0);
         updateSQL = DBMigrationUtil.getDestDBAdapter().getSQLGenerator().getSQLForUpdate("DBMProcessStats", columnValueMap, criteria);
         LOGGER.log(Level.INFO, "Constructed insert sql ::: {0}", updateSQL);
         updateSQLMap.put(columnNames.toString(), updateSQL);
      }

      return destConnection.prepareStatement(updateSQL);
   }

   public boolean isEntryAddedInTable() {
      return this.isEntryAddedInTable;
   }

   public void setEntryAddedInTable(boolean isEntryAddedInTable) {
      this.isEntryAddedInTable = isEntryAddedInTable;
   }
}
