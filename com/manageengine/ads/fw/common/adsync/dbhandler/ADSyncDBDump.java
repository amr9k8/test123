package com.manageengine.ads.fw.common.adsync.dbhandler;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.adsync.handler.ADSyncDBDumpInterface;
import com.manageengine.ads.fw.common.adsync.util.ADSyncUtil;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSyncDBDump {
   private static final Logger LOGGER = Logger.getLogger(ADSyncDBDump.class.getName());

   private static void lock(String key) throws Exception {
      if (key == null) {
         throw new Exception("locking key canot be null ,something went wrong");
      } else {
         int count = 0;

         while (CacheHandler.containsKey(key)) {
            Thread.sleep(1000L);
            if (++count > 45) {
               LOGGER.log(Level.WARNING, "Thread is holded for more than a :" + count + " seconds ,so the thread is going to be released");
               unlock(key);
            }
         }

         LOGGER.log(Level.INFO, "Thread is holded for " + count + " seconds");
         CacheHandler.put(key, count);
      }
   }

   private static void unlock(String key) throws Exception {
      if (key == null) {
         throw new Exception("locking key canot be null ,something went wrong");
      } else {
         CacheHandler.removeCache(key);
      }
   }

   public static void dbDump(String key, List<String> sql) throws Exception {
      if (key != null && sql != null && !sql.isEmpty()) {
         Connection connection = null;
         Statement statement = null;

         try {
            lock(key);
            connection = DBHandler.getRelationalAPI().getConnection();
            statement = connection.createStatement();

            for (String s : sql) {
               LOGGER.info("SQL query for  " + key + " is " + s);
               Integer count = statement.executeUpdate(s);
               LOGGER.info("Upserted Rows Count   " + count);
            }
         } catch (Exception var10) {
            LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var10);
            throw new Exception("data dumping failed with exception ");
         } finally {
            unlock(key);
            if (connection != null) {
               connection.close();
            }

            if (statement != null) {
               statement.close();
            }
         }
      } else {
         throw new Exception("key or sql list is null sql :" + sql.toString());
      }
   }

   public static void dbDumpForBaseTable(DataObject dataObject, Long domainId, String primaryColumn) throws Exception {
      if (dataObject == null || domainId == null || primaryColumn == null) {
         throw new Exception("every parameter should have a value to run the task");
      } else if (dataObject.isEmpty()) {
         LOGGER.log(Level.INFO, "empty data objects found");
      } else {
         List<String> tableNames = dataObject.getTableNames();
         RelationalAPI relationalAPI = ObjectFactory.getInstance().getDBAdapter().getRelationalApi();

         try (Connection connection = relationalAPI.getConnection()) {
            for (String tableName : tableNames) {
               Map majorColumn = new HashMap();
               String currTableName = tableName;
               majorColumn.put(Column.getColumn(tableName, primaryColumn), QueryConstants.PREPARED_STMT_CONST);
               majorColumn.put(Column.getColumn(tableName, "OBJECT_GUID"), QueryConstants.PREPARED_STMT_CONST);
               majorColumn.put(Column.getColumn(tableName, "DOMAIN_ID"), QueryConstants.PREPARED_STMT_CONST);
               String insertQuery = relationalAPI.getInsertSQL(tableName, majorColumn);
               String mssqlTempTable = "MSSQL_TEMP" + Math.abs(new Random().nextLong());
               if (DBUtilHandler.getDBServerName().equalsIgnoreCase("mssql")) {
                  currTableName = mssqlTempTable;
                  insertQuery = relationalAPI.getInsertSQL(mssqlTempTable, majorColumn);
                  createTempTableForMSSql(mssqlTempTable, primaryColumn);
               }

               StringBuilder insertQueryWithOnDuplicateCond = new StringBuilder(insertQuery);
               insertQueryWithOnDuplicateCond.append(getDuplicationCriteria(primaryColumn, tableName));

               try (PreparedStatement preparedStatement = connection.prepareStatement(insertQueryWithOnDuplicateCond.toString())) {
                  Iterator iterator = dataObject.getRows(tableName);

                  while (iterator.hasNext()) {
                     Row row = (Row)iterator.next();
                     preparedStatement.setLong(1, Long.parseLong(row.get(primaryColumn).toString()));
                     preparedStatement.setString(2, row.get("OBJECT_GUID").toString());
                     preparedStatement.setLong(3, domainId);
                     preparedStatement.addBatch();
                  }

                  String key = domainId + "_" + currTableName;

                  try {
                     lock(key);
                     relationalAPI.executeBatch(preparedStatement);
                  } finally {
                     unlock(key);
                  }

                  if (DBUtilHandler.getDBServerName().equalsIgnoreCase("mssql")) {
                     String mssqlKey = domainId + "_" + tableName;
                     String insertSql = ADSyncUtil.getQueryGeneratorClass()
                        .getInsertQuery(tableName, mssqlTempTable, Arrays.asList(primaryColumn, "OBJECT_GUID", "DOMAIN_ID"), primaryColumn, null);
                     ArrayList<String> sqlList = new ArrayList<>();
                     sqlList.add(insertSql);
                     dbDump(mssqlKey, sqlList);
                     ADSyncDBDumpInterface dbDumpInterface = (ADSyncDBDumpInterface)ObjectFactory.getInstance().getImpl("ADSYNC_DBHANDLER", true);
                     dbDumpInterface.dropTableIfPossible(mssqlTempTable);
                  }
               }
            }
         }
      }
   }

   public static void dbDumpForBaseTable(
      DataObject dataObject,
      String baseTableName,
      ArrayList<String> cTables,
      Long domainId,
      Hashtable<String, ArrayList<String>> guidList,
      String primaryColumn
   ) throws Exception {
      if (dataObject == null || domainId == null || primaryColumn == null || cTables == null || baseTableName == null || guidList == null) {
         throw new Exception("every parameter should have a value to run the task");
      } else if (dataObject.isEmpty()) {
         LOGGER.log(Level.INFO, "empty data object found");
      } else {
         String currTable = baseTableName;
         RelationalAPI relationalAPI = ObjectFactory.getInstance().getDBAdapter().getRelationalApi();
         Map majorColumn = new HashMap();
         majorColumn.put(Column.getColumn(baseTableName, primaryColumn), QueryConstants.PREPARED_STMT_CONST);
         majorColumn.put(Column.getColumn(baseTableName, "OBJECT_GUID"), QueryConstants.PREPARED_STMT_CONST);
         majorColumn.put(Column.getColumn(baseTableName, "DOMAIN_ID"), QueryConstants.PREPARED_STMT_CONST);
         String insertQuery = relationalAPI.getInsertSQL(baseTableName, majorColumn);
         String mssqlTempTable = "MSSQL_TEMP" + Math.abs(new Random().nextLong());
         if (DBUtilHandler.getDBServerName().equalsIgnoreCase("mssql")) {
            insertQuery = relationalAPI.getInsertSQL(mssqlTempTable, majorColumn);
            createTempTableForMSSql(mssqlTempTable, primaryColumn);
            currTable = mssqlTempTable;
         }

         StringBuilder insertQueryWithOnDuplicateCond = new StringBuilder(insertQuery);
         insertQueryWithOnDuplicateCond.append(getDuplicationCriteria(primaryColumn, baseTableName));
         Connection connection = relationalAPI.getConnection();
         PreparedStatement preparedStatement = connection.prepareStatement(insertQueryWithOnDuplicateCond.toString());

         try {
            ArrayList<String> childTables = (ArrayList<String>)cTables.clone();
            ArrayList list = new ArrayList();

            for (String table : cTables) {
               if (guidList.containsKey(table)) {
                  list.removeAll(guidList.get(table));
                  list.addAll(guidList.get(table));
               } else {
                  childTables.remove(table);
               }
            }

            for (Object guid : list) {
               Object uvh = null;
               Iterator sqlList = childTables.iterator();

               while (true) {
                  if (sqlList.hasNext()) {
                     String childTable = (String)sqlList.next();
                     Criteria uvhCriteria = new Criteria(Column.getColumn(childTable, "OBJECT_GUID"), guid.toString(), 0);
                     Row childRow = dataObject.getRow(childTable, uvhCriteria);
                     if (childRow == null) {
                        continue;
                     }

                     uvh = childRow.get(primaryColumn);
                  }

                  if (uvh != null) {
                     preparedStatement.setLong(1, Long.parseLong(uvh.toString()));
                     preparedStatement.setString(2, guid.toString());
                     preparedStatement.setLong(3, domainId);
                     preparedStatement.addBatch();
                  }
                  break;
               }
            }

            String key = domainId + "_" + currTable;

            try {
               lock(key);
               relationalAPI.executeBatch(preparedStatement);
            } finally {
               unlock(key);
            }

            if (DBUtilHandler.getDBServerName().equalsIgnoreCase("mssql")) {
               String mssqlkey = domainId + "_" + baseTableName;
               String insertSql = ADSyncUtil.getQueryGeneratorClass()
                  .getInsertQuery(baseTableName, mssqlTempTable, Arrays.asList(primaryColumn, "OBJECT_GUID", "DOMAIN_ID"), primaryColumn, null);
               ArrayList<String> sqlList = new ArrayList<>();
               sqlList.add(insertSql);
               dbDump(mssqlkey, sqlList);
               ADSyncDBDumpInterface dbDumpInterface = (ADSyncDBDumpInterface)ObjectFactory.getInstance().getImpl("ADSYNC_DBHANDLER", true);
               dbDumpInterface.dropTableIfPossible(mssqlTempTable);
            }
         } finally {
            if (connection != null) {
               connection.close();
            }

            if (preparedStatement != null) {
               preparedStatement.close();
            }
         }
      }
   }

   private static String getDuplicationCriteria(String primaryColumn, String tableName) {
      String DBName = DBUtilHandler.getDBServerName();
      StringBuilder duplicationCriteria = new StringBuilder();
      if (DBName.equalsIgnoreCase("mysql")) {
         duplicationCriteria.append(" ON DUPLICATE KEY UPDATE ");
         duplicationCriteria.append(primaryColumn).append(" = ").append(primaryColumn);
      } else if (DBName.equalsIgnoreCase("postgres")) {
         duplicationCriteria.append(" ON CONFLICT (").append(primaryColumn).append(") DO UPDATE ");
         duplicationCriteria.append(" SET ").append(primaryColumn).append(" = ").append(tableName).append(".").append(primaryColumn);
      }

      return duplicationCriteria.toString();
   }

   private static void createTempTableForMSSql(String mssqlTempTable, String primaryColumn) throws Exception {
      if (MetaDataUtil.getTableDefinitionByName(mssqlTempTable) != null) {
         throw new MetaDataException("table already exists");
      } else {
         ADSyncDBDumpInterface dbDumpInterface = (ADSyncDBDumpInterface)ObjectFactory.getInstance().getImpl("ADSYNC_DBHANDLER", true);
         TableDefinition tempTableDef = new TableDefinition();
         tempTableDef.setTableName(mssqlTempTable);
         ColumnDefinition tempColDef1 = new ColumnDefinition();
         tempColDef1.setColumnName(primaryColumn);
         tempColDef1.setDataType("BIGINT");
         tempTableDef.addColumnDefinition(tempColDef1);
         ColumnDefinition tempColDef2 = new ColumnDefinition();
         tempColDef2.setColumnName("DOMAIN_ID");
         tempColDef2.setDataType("BIGINT");
         ColumnDefinition tempColDef3 = new ColumnDefinition();
         tempColDef3.setColumnName("OBJECT_GUID");
         tempColDef3.setDataType("CHAR");
         tempColDef3.setMaxLength(50);
         tempTableDef.addColumnDefinition(tempColDef3);
         tempTableDef.addColumnDefinition(tempColDef2);
         PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
         pkDef.setName(mssqlTempTable + "_pk");
         pkDef.addColumnName(primaryColumn);
         pkDef.setTableName(mssqlTempTable);
         tempTableDef.setPrimaryKey(pkDef);
         tempTableDef.setModuleName("adsf");
         dbDumpInterface.createTableIfPossible("adsf", tempTableDef, "TYPE=MyISAM");
      }
   }

   public static void update(List updateQueries) throws SQLException {
      Connection conn = null;
      Statement stmt = null;

      try {
         RelationalAPI relapi = DBHandler.getRelationalAPI();
         conn = relapi.getConnection();
         stmt = conn.createStatement();

         for (Object query : updateQueries) {
            UpdateQuery updateQuery = (UpdateQuery)query;
            String tableName = updateQuery.getTableName();
            Criteria criteria = updateQuery.getCriteria();
            Map values = updateQuery.getUpdateColumns();
            String updatesql = relapi.getUpdateSQL(tableName, values, criteria);
            if (updatesql != null) {
               stmt.addBatch(updatesql);
            }
         }

         relapi.executeBatch(stmt);
      } catch (QueryConstructionException | SQLException var14) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var14);
      } finally {
         if (stmt != null) {
            stmt.close();
         }

         if (conn != null) {
            conn.close();
         }
      }
   }
}
