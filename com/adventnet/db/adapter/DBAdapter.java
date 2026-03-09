package com.adventnet.db.adapter;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.adapter.DataSourceAdapter;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.CreateTableLike;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.zoho.mickey.db.SQLModifier;
import com.zoho.mickey.exception.DataBaseException;
import java.io.IOException;
import java.net.ConnectException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutorService;

public interface DBAdapter extends DataSourceAdapter {
   String JDBC_URL_PROPS_SEPARATOR = "jdbcurl_props_separator";
   String URL_WITHOUT_PROPS = "urlWithoutProps";
   String PROPS_DELIMITER = "url_props_delimiter";
   String URL_PROPS = "urlProps";

   Connection createConnection(String var1, String var2, String var3, String var4) throws SQLException, ClassNotFoundException;

   ResultSetAdapter executeQuery(Statement var1, String var2) throws SQLException;

   ResultSetAdapter executeQuery(PreparedStatement var1) throws SQLException;

   int executeUpdate(Statement var1, String var2) throws SQLException;

   boolean executeDelete(String var1, Criteria var2, Connection var3) throws SQLException, QueryConstructionException;

   int executeUpdate(PreparedStatement var1) throws SQLException;

   boolean execute(Statement var1, String var2) throws SQLException;

   boolean execute(PreparedStatement var1) throws SQLException;

   /** @deprecated */
   List getTables(Connection var1) throws SQLException;

   List getTables(Connection var1, String var2) throws SQLException;

   void dropTable(Statement var1, String var2, boolean var3, List var4) throws SQLException;

   void createTable(Statement var1, String var2, List var3) throws SQLException;

   void createTables(Statement var1, String var2, List var3, List var4) throws SQLException;

   void createTable(Statement var1, TableDefinition var2, List var3) throws SQLException;

   void createTable(Statement var1, TableDefinition var2, String var3, List var4) throws SQLException;

   void alterTable(Connection var1, AlterTableQuery var2) throws SQLException;

   void setSQLGenerator(SQLGenerator var1);

   SQLGenerator getSQLGenerator();

   void setValue(PreparedStatement var1, int var2, int var3, Object var4) throws SQLException;

   void connectTo(Connection var1, String var2) throws SQLException;

   void createDB(Connection var1, String var2, String var3, String var4) throws SQLException;

   String getDefaultDB(Connection var1) throws SQLException;

   String getDBName(Connection var1) throws SQLException;

   void dropAllTables(Connection var1, boolean var2) throws SQLException, MetaDataException;

   void setUpDB(String var1, String var2, String var3) throws IOException, ConnectException;

   boolean createDB(String var1, String var2, String var3) throws IOException;

   void shutDownDB(String var1, String var2, String var3) throws IOException;

   boolean validateVersion(Connection var1);

   void checkDBStatus(String var1);

   SQLException handleSQLException(SQLException var1, Connection var2, boolean var3) throws SQLException;

   int fileBackup(String var1, String var2, List<String> var3, String var4, Properties var5) throws Exception;

   boolean abortBackup() throws Exception;

   Properties getDBProps();

   boolean isActive(Connection var1);

   boolean setPassword(String var1, String var2, Connection var3) throws Exception;

   List getShutDownStrings();

   void handlePreExecute(Connection var1, List<String> var2, List<String> var3) throws Exception;

   void handlePostExecute(Connection var1, List<String> var2, List<String> var3) throws Exception;

   void prepareDatabase(Connection var1) throws DataBaseException;

   void migrateScharDatatype(List<ColumnDefinition> var1) throws SQLException;

   boolean isTablePresentInDB(Connection var1, String var2, String var3) throws SQLException;

   List<AlterTableQuery> getAlterQueryForCopyAllConstraints(CreateTableLike var1, boolean var2) throws Exception;

   List<AlterTableQuery> getATQForRemoveAllConstraints(ArchiveTable var1) throws Exception;

   String getIdentifiersFileName();

   boolean startDB(String var1, String var2, String var3) throws Exception;

   void stopDB(String var1, String var2, String var3) throws Exception;

   boolean isColumnModified(ColumnDefinition var1, ColumnDefinition var2, List<String> var3);

   boolean isIndexModified(IndexDefinition var1, IndexDefinition var2, List<String> var3);

   Map splitConnectionURL(String var1);

   long getApproxRowCount(String var1, DatabaseMetaData var2) throws SQLException;

   List<String> getColumnNamesFromDB(String var1, String var2, DatabaseMetaData var3) throws SQLException;

   boolean isMaxLengthComparable(String var1);

   String getPKNameOfTheTable(String var1, DatabaseMetaData var2) throws SQLException;

   List<String> getPKColumnNameOfTheTable(String var1, DatabaseMetaData var2) throws SQLException;

   void createDB(Connection var1, String var2, String var3, String var4, boolean var5) throws SQLException;

   /** @deprecated */
   Statement createReadOnlyStatement(Connection var1) throws SQLException;

   Statement createStatement(Connection var1, int var2) throws SQLException;

   Statement createStatement(Connection var1) throws SQLException;

   String getTableName(String var1);

   void loadFunctionTemplates() throws Exception;

   boolean isTableNotFoundException(SQLException var1);

   PreparedStatement createInsertStatement(String var1, Connection var2) throws SQLException, MetaDataException, QueryConstructionException;

   PreparedStatement createUpdateStatement(String var1, int[] var2, List<Object> var3, Connection var4) throws SQLException, MetaDataException, QueryConstructionException;

   PreparedStatement createUpdateStatement(UpdateQuery var1, Connection var2) throws SQLException, MetaDataException, QueryConstructionException;

   int[] executeBatch(Statement var1) throws SQLException;

   int[] executeBatch(PreparedStatement var1) throws SQLException;

   void execBulk(BulkLoad var1) throws SQLException, IOException, MetaDataException;

   void addBatch(Object[] var1, BulkLoad var2) throws IOException, SQLException;

   BulkInsertObject createBulkInsertObject(BulkLoad var1) throws IOException, SQLException, QueryConstructionException, MetaDataException;

   void closeBulkInsertObject(BulkLoad var1) throws SQLException, IOException;

   ResultSet getFKMetaData(Connection var1, String var2) throws SQLException;

   ExecutorService getBulkThreadExecutor();

   BackupHandler getBackupHandler();

   RestoreHandler getRestoreHandler();

   List<String> getAllDatabaseNames(Connection var1);

   DBInitializer getDBInitializer();

   boolean isBundledDB();

   String getDBSpecificExceptionSorterName();

   boolean hasPermissionForBackup(Connection var1) throws Exception;

   boolean hasPermissionForRestore(Connection var1) throws Exception;

   long getSizeOfDB(Connection var1);

   String getDBSystemProperty(Connection var1, String var2) throws SQLException, QueryConstructionException;

   void setValue(PreparedStatement var1, int var2, Map<String, Integer> var3, Map<String, Object> var4, String var5) throws SQLException;

   void logDatabaseDetails();

   long getTotalRowCount(Connection var1, String var2) throws SQLException;

   void truncateTable(Statement var1, String var2) throws SQLException;

   String getDBType();

   DCAdapter getDCAdapterForTable(String var1);

   DCAdapter getDCAdapter(String var1);

   SQLModifier getSQLModifier();

   List<String> getTableNamesLike(Connection var1, String var2, String var3) throws SQLException;

   List<String> getColumnNames(Connection var1, String var2, String var3) throws SQLException;

   String getDBSpecificAbortHandlerName();

   int[] executeBatch(Connection var1, String var2, Collection<Object[]> var3) throws SQLException;

   PreparedStatement createPreparedStatement(Connection var1, String var2, Object... var3) throws SQLException;

   PreparedStatement createPreparedStatement(Connection var1, int var2, String var3, Object... var4) throws SQLException;

   boolean changePassword(String var1, String var2, String var3, Connection var4) throws SQLException;

   default boolean isReadOnly(Connection connection) throws Exception {
      throw new UnsupportedOperationException("read only is not handled");
   }

   void setValuesForPreparedStatementSelect(PreparedStatement var1, SelectQuery var2, Object[] var3) throws SQLException, QueryConstructionException;

   default boolean executeAndcheck(Statement statement, String sql) throws SQLException {
      boolean result = this.execute(statement, sql);
      this.check(statement, result);
      return result;
   }

   default void check(Statement statement, boolean isResultSet) throws SQLException {
      while (true) {
         if (isResultSet) {
            ResultSet rs = statement.getResultSet();
            Object var4 = null;
            if (rs != null) {
               if (var4 != null) {
                  try {
                     rs.close();
                  } catch (Throwable var6) {
                     var4.addSuppressed(var6);
                  }
               } else {
                  rs.close();
               }
            }
         } else {
            int updateCount = statement.getUpdateCount();
            if (updateCount == -1) {
               return;
            }
         }

         isResultSet = statement.getMoreResults();
      }
   }

   void setValuesForCriteria(PreparedStatement var1, Criteria var2, Object[] var3, int[] var4) throws SQLException, QueryConstructionException;

   PreparedStatement createInsertPreparedStatement(
      TableDefinition var1, String[] var2, List<Object[]> var3, int var4, InsertQueryImpl.Condition var5, Connection var6, boolean var7
   ) throws QueryConstructionException, SQLException;

   Statement createInsertStatement(String var1, String[] var2, SelectQuery var3, InsertQueryImpl.Condition var4, Connection var5, TableDefinition var6) throws QueryConstructionException, SQLException;
}
