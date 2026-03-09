package com.adventnet.db.api;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.DBCrashHandler;
import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.adapter.SQLGenerator;
import com.adventnet.db.archive.ArchiveAdapter;
import com.adventnet.db.archive.TableArchiverUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.util.SelectQueryStringUtil;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.ResultSetHandler;
import com.adventnet.ds.adapter.mds.DBThreadLocal;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CommonTableExpression;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import java.io.File;
import java.io.FileOutputStream;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Timer;
import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import org.apache.commons.lang3.StringUtils;

public class RelationalAPI {
   private static DataSource dataSource;
   private static RelationalAPI relapi;
   private static final boolean haltjvm = Configuration.getBoolean("haltjvm.on.dbcrash");
   private DBAdapter dbAdapter = null;
   private String dbCrashHandlerClassName = null;
   private boolean isStream = true;
   private SQLGenerator sqlGen = null;
   private ArchiveAdapter arcAdapter = null;
   private static Logger miscErr = Logger.getLogger(RelationalAPI.class.getName());
   private static String server_home = AppResources.SERVER_HOME;
   private boolean checkForDBAlive = false;

   public RelationalAPI(DBAdapter dbadapter, DataSource dataSource, ArchiveAdapter archiveAdapter, Properties confProps) {
      this.dbAdapter = dbadapter;
      RelationalAPI.dataSource = dataSource;
      relapi = this;
      this.arcAdapter = archiveAdapter;
      if (!PersistenceInitializer.onSAS()) {
         this.checkForDBAlive = dbadapter.getShutDownStrings().size() > 0;
      }

      this.isStream = Boolean.parseBoolean(confProps.getProperty("StreamingResultSet"));
   }

   public DBAdapter getDBAdapter() {
      return this.dbAdapter;
   }

   public ArchiveAdapter getArchiveAdapter() {
      return this.arcAdapter;
   }

   public void setDBCrashHandlerClassName(String dbchClassName) {
      this.dbCrashHandlerClassName = dbchClassName;
   }

   public String getDBCrashHandlerClassName() {
      return this.dbCrashHandlerClassName;
   }

   public static RelationalAPI getInstance() {
      return relapi;
   }

   private void closeConnection(Connection conn) {
      try {
         if (conn != null) {
            conn.close();
         }
      } catch (Exception var3) {
         miscErr.log(Level.FINEST, "Exception occured while closing a connection", (Throwable)var3);
      }
   }

   private void closeStatement(Statement stmt) {
      try {
         if (stmt != null) {
            stmt.close();
         }
      } catch (Exception var3) {
         miscErr.log(Level.FINEST, "Exception occured while closing a statement", (Throwable)var3);
      }
   }

   public DataSource getDataSource() {
      return dataSource;
   }

   public Connection getConnection() throws SQLException {
      return dataSource.getConnection();
   }

   public Connection getConnection(String dsName) throws SQLException {
      DataSource ds = DataSourceManager.getDataSource(dsName);
      if (ds == null) {
         throw new SQLException("Given DataSource name: " + dsName + " is not configured");
      } else {
         return ds.getConnection();
      }
   }

   public String getInsertSQL(String tableName, Map values) throws QueryConstructionException {
      return this.dbAdapter.getSQLGenerator().getSQLForInsert(tableName, values);
   }

   public PreparedStatement getInsertPreparedStatement(
      TableDefinition td,
      String[] columnNames,
      List<Object[]> values,
      int numOfRows,
      InsertQueryImpl.Condition onDuplicateCondition,
      Connection conn,
      boolean hasDifferentPatternRowValues
   ) throws QueryConstructionException, SQLException {
      return this.dbAdapter.createInsertPreparedStatement(td, columnNames, values, numOfRows, onDuplicateCondition, conn, hasDifferentPatternRowValues);
   }

   public Statement getInsertStatement(
      String tableName, String[] columnNames, SelectQuery query, InsertQueryImpl.Condition condition, Connection conn, TableDefinition td
   ) throws QueryConstructionException, SQLException {
      return this.dbAdapter.createInsertStatement(tableName, columnNames, query, condition, conn, td);
   }

   public String getUpdateSQL(String tableName, Map newValues, Criteria criteria) throws QueryConstructionException {
      List tabList = new ArrayList();
      tabList.add(Table.getTable(tableName));
      QueryUtil.setTypeForUpdateColumns(tabList, newValues, criteria);
      return this.dbAdapter.getSQLGenerator().getSQLForUpdate(tableName, newValues, criteria);
   }

   public String getUpdateSQL(UpdateQuery query) throws QueryConstructionException {
      List<CommonTableExpression> cteList = query.getCteList();
      if (!cteList.isEmpty()) {
         for (CommonTableExpression cte : cteList) {
            this.getModifiedQuery(cte.getQuery());
         }
      }

      QueryUtil.setDataTypeForUpdateQuery(query);
      return this.dbAdapter.getSQLGenerator().getSQLforUpdate(query);
   }

   public String getDeleteSQL(String tableName, Criteria criteria) throws QueryConstructionException {
      List tabList = new ArrayList();
      tabList.add(Table.getTable(tableName));
      QueryUtil.setTypeForCriteria(criteria, tabList);
      return this.dbAdapter.getSQLGenerator().getSQLForDelete(tableName, criteria);
   }

   public String getDeleteSQL(DeleteQuery query) throws QueryConstructionException {
      DeleteQuery clonedQuery = query;
      if (query instanceof DeleteQueryImpl) {
         clonedQuery = (DeleteQuery)((DeleteQueryImpl)query).clone();
      }

      List<CommonTableExpression> cteList = clonedQuery.getCteList();
      if (!cteList.isEmpty()) {
         for (CommonTableExpression cte : cteList) {
            this.getModifiedQuery(cte.getQuery());
         }
      }

      QueryUtil.setDataTypeForDeleteQuery(clonedQuery);
      return this.dbAdapter.getSQLGenerator().getSQLForDelete(clonedQuery);
   }

   public String getSelectSQL(Query query) throws QueryConstructionException {
      Query modified = this.getModifiedQuery((Query)query.clone());
      modified.processDataType();
      return this.getSQLString(modified);
   }

   private String getSQLString(Query query) throws QueryConstructionException {
      return this.dbAdapter.getSQLGenerator().getSQLForSelect(query);
   }

   public String getGroupBySQLString(String[] columns, Criteria havingCriteria) throws QueryConstructionException {
      if (this.dbAdapter == null) {
         throw new QueryConstructionException("DB Adapter is not initialized");
      } else {
         return this.dbAdapter.getSQLGenerator().formGroupByString(columns, havingCriteria);
      }
   }

   public String getOrderBySQLString(String[] columns, boolean[] isAscending) throws QueryConstructionException {
      if (this.dbAdapter == null) {
         throw new QueryConstructionException("DB Adapter is not initialized");
      } else {
         return this.dbAdapter.getSQLGenerator().formOrderByString(columns, isAscending);
      }
   }

   public String getCreateTableSQL(TableDefinition tabDefn) throws QueryConstructionException {
      return this.dbAdapter.getSQLGenerator().getSQLForCreateTable(tabDefn);
   }

   public void dropTable(String tableName, boolean cascade, List relatedTables) throws SQLException {
      TableDefinition td = getTableDefinition(tableName);
      if (td != null && !td.creatable()) {
         miscErr.log(Level.INFO, "Not dropping the table :: [{0}], since it is specified as CREATABLE false.", tableName);
      } else {
         Connection conn = null;
         Statement stmt = null;

         try {
            conn = this.getConnection();
            stmt = conn.createStatement();
            this.dbAdapter.dropTable(stmt, tableName, cascade, relatedTables);
         } finally {
            this.closeStatement(stmt);
            this.closeConnection(conn);
         }
      }
   }

   public void truncateTable(String tableName) throws SQLException {
      TableDefinition td = getTableDefinition(tableName);
      if (td != null && !td.creatable()) {
         miscErr.log(Level.INFO, "Not Truncating the table :: [{0}], since it is specified as CREATABLE false.", tableName);
      } else {
         Connection conn = null;
         Statement stmt = null;

         try {
            conn = this.getConnection();
            stmt = conn.createStatement();
            this.dbAdapter.truncateTable(stmt, tableName);
         } finally {
            this.closeStatement(stmt);
            this.closeConnection(conn);
         }
      }
   }

   public List getTables(String schemaName) throws SQLException {
      Connection conn = null;
      List tableList = null;

      try {
         conn = this.getConnection();
         tableList = this.dbAdapter.getTables(conn, schemaName);
      } finally {
         this.closeConnection(conn);
      }

      return tableList;
   }

   public List getTables() throws SQLException {
      return this.getTables(null);
   }

   public void createTable(String createSQL, List relatedTables) throws SQLException {
      Connection conn = null;
      Statement stmt = null;

      try {
         conn = this.getConnection();
         stmt = conn.createStatement();
         this.dbAdapter.createTable(stmt, createSQL, relatedTables);
      } finally {
         this.closeStatement(stmt);
         this.closeConnection(conn);
      }
   }

   public void createTables(String schemaName, List tableDefn, List tablesPresent) throws SQLException {
      Connection conn = null;
      Statement stmt = null;

      try {
         conn = this.getConnection();
         stmt = conn.createStatement();
         this.dbAdapter.createTables(stmt, schemaName, tableDefn, tablesPresent);
      } finally {
         this.closeStatement(stmt);
         this.closeConnection(conn);
      }
   }

   public void createTable(TableDefinition tabDefn, List relatedTables) throws SQLException {
      this.createTable(tabDefn, null, relatedTables);
   }

   public void createTable(TableDefinition tabDefn, String createTableOptions, List relatedTables) throws SQLException {
      Connection conn = null;
      Statement stmt = null;
      if (!tabDefn.creatable()) {
         miscErr.log(Level.INFO, "Not creating the table :: [{0}], since it is specified as CREATABLE false.", tabDefn.getTableName());
      } else {
         try {
            conn = this.getConnection();
            stmt = conn.createStatement();
            this.dbAdapter.createTable(stmt, tabDefn, createTableOptions, relatedTables);
         } finally {
            this.closeStatement(stmt);
            this.closeConnection(conn);
         }
      }
   }

   public void alterTable(AlterTableQuery alterTableQuery) throws SQLException {
      Connection connection = null;
      Statement stmt = null;

      try {
         if (alterTableQuery.getAlterOperations().size() != 1) {
            for (AlterOperation ao : alterTableQuery.getAlterOperations()) {
               if (ao.getOperationType() == 19 || ao.getOperationType() == 20 || ao.getOperationType() == 21 || ao.getOperationType() == 22) {
                  throw new IllegalArgumentException("Only one alter operation is allowed for dynamic columns");
               }
            }
         }

         connection = this.getConnection();
         stmt = connection.createStatement();
         TableDefinition td = getTableDefinition(alterTableQuery.getTableName());
         if (alterTableQuery.getAlterOperations().get(0).getOperationType() == 18
            || td == null
            || td.creatable()
            || this.dbAdapter.isTablePresentInDB(connection, null, alterTableQuery.getTableName())) {
            this.dbAdapter.alterTable(connection, alterTableQuery);
            return;
         }

         miscErr.info("Not Altering the table :: [" + td.getTableName() + "], since it is specified as CREATABLE false and table not exists in DB.");
      } finally {
         this.closeStatement(stmt);
         this.closeConnection(connection);
      }
   }

   public DataSet executePreparedStmtSelect(SelectQuery sq, Connection conn, Object[] values) throws SQLException, QueryConstructionException {
      String sql = null;
      Query modified = null;
      SelectQueryImpl query = (SelectQueryImpl)sq;
      SelectQueryImpl.PreparedStatementSQL psSQL = query.getPreparedStatementSQL();
      if (!query.isImmutable() && psSQL.getMysqlSQL() == null && psSQL.getMssqlSQL() == null && psSQL.getPostgresSQL() == null) {
         this.setDataType(query);
         modified = this.getModifiedQuery((Query)query.clone());
         modified.processDataType();
         psSQL.setProcessedQuery((SelectQuery)modified);
      } else {
         modified = psSQL.getProcessedQuery();
      }

      sql = this.dbAdapter.getSQLGenerator().getSQLForPreparedStmtSelect(modified, sq);
      PreparedStatement pstmt = conn.prepareStatement(sql);
      this.setValuesForPreparedStatementSelect(pstmt, (SelectQuery)modified, values);
      ResultSetAdapter rs = this.dbAdapter.executeQuery(pstmt);
      return new DataSet(rs, modified, getSelectColumns(modified), pstmt);
   }

   public void setValuesForPreparedStatementSelect(PreparedStatement ps, SelectQuery sq, Object[] values) throws SQLException, QueryConstructionException {
      this.dbAdapter.setValuesForPreparedStatementSelect(ps, sq, values);
   }

   public DataSet executeQuery(PreparedStatement prstmt, List selectColumns) throws SQLException {
      DataSet ds = null;
      if (prstmt == null) {
         throw new SQLException("PreparedStatement is null.");
      } else {
         ResultSetAdapter rs = this.dbAdapter.executeQuery(prstmt);
         return new DataSet(rs, selectColumns);
      }
   }

   public DataSet executeQuery(PreparedStatement prstmt, Query query) throws SQLException {
      try {
         this.setDataType(query);
      } catch (QueryConstructionException var7) {
         throw new SQLException(var7.getMessage());
      }

      DataSet ds = null;
      if (prstmt == null) {
         throw new SQLException("PreparedStatement is null.");
      } else {
         ResultSetAdapter rs = this.dbAdapter.executeQuery(prstmt);

         try {
            return new DataSet(rs, query, getSelectColumns(query), null);
         } catch (QueryConstructionException var6) {
            throw new SQLException(var6.getMessage());
         }
      }
   }

   public DataSet executeReadOnlyStatement(Connection connection, String query) throws SQLException, QueryConstructionException {
      return FilterReadOnlyQueries.isReadOnly(query) ? this.executeQuery(query, connection) : null;
   }

   public int executeUpdate(PreparedStatement prstmt) throws SQLException {
      int result = 0;
      if (prstmt == null) {
         throw new SQLException("preparedstatement is null");
      } else {
         return this.dbAdapter.executeUpdate(prstmt);
      }
   }

   public void execute(String sqlString) throws SQLException {
      Connection con = null;

      try {
         try {
            con = dataSource.getConnection();
         } catch (Exception var7) {
            throw new SQLException("Exception while fetching connection :" + var7.getMessage(), var7);
         }

         if (con == null) {
            miscErr.log(Level.WARNING, "Connection object is null");
            throw new SQLException("Connection object is null");
         }

         this.execute(con, sqlString);
      } finally {
         this.closeConnection(con);
      }
   }

   public void execute(Connection conn, String sqlString) throws SQLException {
      try (Statement stmt = conn.createStatement()) {
         this.dbAdapter.executeAndcheck(stmt, sqlString);
      }
   }

   public boolean execute(Connection connection, String query, Object... args) throws SQLException {
      boolean var6;
      try (PreparedStatement ps = this.dbAdapter.createPreparedStatement(connection, query, args)) {
         var6 = this.dbAdapter.execute(ps);
      }

      return var6;
   }

   public int[] executeBatch(PreparedStatement prstmt) throws SQLException {
      int[] retVal = null;
      if (prstmt == null) {
         throw new SQLException("preparedstatement is null");
      } else {
         try {
            retVal = prstmt.executeBatch();
         } catch (BatchUpdateException var4) {
            this.handleException(var4, prstmt.getConnection());
         } catch (SQLException var5) {
            this.handleException(var5, prstmt.getConnection());
         }

         return retVal;
      }
   }

   public int[] executeBatch(Connection connection, String query, Collection<Object[]> args) throws SQLException {
      return this.dbAdapter.executeBatch(connection, query, args);
   }

   public int[] executeBatch(Statement stmt) throws SQLException {
      return this.dbAdapter.executeBatch(stmt);
   }

   private SQLException handleException(SQLException sqle, Connection conn) throws SQLException {
      return this.dbAdapter.handleSQLException(sqle, conn, true);
   }

   public DataSet executeQuery(Query query, Connection conn, String selectSQL) throws SQLException {
      Statement stmt = this.dbAdapter.createStatement(conn);
      return this.executeQuery(query, stmt, selectSQL);
   }

   private DataSet executeQuery(Query query, Statement stmt, String selectSQL) throws SQLException {
      try {
         this.setDataType(query);
      } catch (QueryConstructionException var8) {
         throw new SQLException(var8.getMessage());
      }

      ResultSetAdapter rs = this.dbAdapter.executeQuery(stmt, selectSQL);
      DataSet ds = null;

      try {
         return new DataSet(rs, query, getSelectColumns(query), stmt);
      } catch (QueryConstructionException var7) {
         throw new SQLException(var7.getMessage());
      }
   }

   public DataSet executeQuery(Connection connection, String query, Object... args) throws SQLException {
      PreparedStatement ps = this.dbAdapter.createPreparedStatement(connection, query, args);
      ResultSetAdapter rs = this.dbAdapter.executeQuery(ps);
      return new DataSet(rs, ps);
   }

   public int executeUpdate(Connection connection, String query, Object... args) throws SQLException {
      int var6;
      try (PreparedStatement ps = this.dbAdapter.createPreparedStatement(connection, query, args)) {
         var6 = this.executeUpdate(ps);
      }

      return var6;
   }

   public DataSet executeQuery(Query query, Connection conn) throws SQLException, QueryConstructionException {
      this.setDataType(query);
      Query modQuery = this.getModifiedQuery((Query)query.clone());
      Statement stmt = this.dbAdapter.createStatement(conn);
      modQuery.processDataType();
      String selectSQL = this.getSQLString(modQuery);

      try {
         ResultSetAdapter rs = this.dbAdapter.executeQuery(stmt, selectSQL);
         return new DataSet(rs, modQuery, getSelectColumns(modQuery), stmt);
      } catch (SQLException var9) {
         SQLException sqle = var9;

         try {
            if (TableArchiverUtil.isArchiveEnabled()) {
               if (query != null && query instanceof SelectQuery) {
                  this.getArchiveAdapter().restoreUnArchivedInvisibleTable(((SelectQuery)query).getTableList(), conn, sqle);
               } else if (query != null && query instanceof UnionQuery) {
                  this.getArchiveAdapter().restoreUnArchivedInvisibleTable(((UnionQuery)query).getTableList(), conn, sqle);
               }
            }
         } catch (Exception var8) {
            miscErr.info("Exception from Archive handling...");
            var8.printStackTrace();
         }

         throw var9;
      }
   }

   public DataSet executeQuery(Query query, Connection conn, int fetchsize) throws SQLException, QueryConstructionException {
      this.setDataType(query);
      Query modQuery = this.getModifiedQuery((Query)query.clone());
      modQuery.processDataType();
      String selectSQL = this.getSQLString(modQuery);
      return this.isStream ? this.executeQuery(modQuery, conn, fetchsize, selectSQL) : this.executeQuery(modQuery, conn, selectSQL);
   }

   /** @deprecated */
   public DataSet executeReadOnlyQuery(Query query, Connection conn) throws SQLException, QueryConstructionException {
      return this.executeQuery(query, conn, 0);
   }

   private DataSet executeQuery(Query query, Connection conn, int fetchsize, String selectSQL) throws SQLException, QueryConstructionException {
      if (selectSQL == null) {
         throw new QueryConstructionException("SQL String cannot be NULL");
      } else {
         Statement stmt = this.dbAdapter.createStatement(conn, fetchsize);
         ResultSetAdapter rs = null;

         try {
            if (conn.getAutoCommit()) {
               throw new QueryConstructionException(" Please start a transaction before excuting the query");
            }

            rs = this.dbAdapter.executeQuery(stmt, selectSQL);
         } catch (SQLException var10) {
            SQLException sqle = var10;

            try {
               if (TableArchiverUtil.isArchiveEnabled()) {
                  if (query instanceof SelectQuery) {
                     this.getArchiveAdapter().restoreUnArchivedInvisibleTable(((SelectQuery)query).getTableList(), conn, sqle);
                  } else if (query instanceof UnionQuery) {
                     this.getArchiveAdapter().restoreUnArchivedInvisibleTable(((UnionQuery)query).getTableList(), conn, sqle);
                  }
               }
            } catch (Exception var9) {
               var9.printStackTrace();
            }

            throw var10;
         }

         return query != null ? new DataSet(rs, query, getSelectColumns(query), stmt) : new DataSet(rs, stmt);
      }
   }

   private DataSet executeQueryusingPreparedStatement(Connection connection, int fetchsize, String selectSQL, Object... args) throws SQLException, QueryConstructionException {
      if (selectSQL == null) {
         throw new QueryConstructionException("SQL String cannot be NULL");
      } else {
         PreparedStatement ps = null;
         ResultSetAdapter rs = null;

         try {
            if (!connection.getAutoCommit()) {
               ps = this.dbAdapter.createPreparedStatement(connection, fetchsize, selectSQL, args);
               rs = this.dbAdapter.executeQuery(ps);
               return new DataSet(rs, ps);
            } else {
               throw new QueryConstructionException("Please start a transaction before excuting the query");
            }
         } catch (SQLException var8) {
            throw var8;
         }
      }
   }

   public DataSet executeQueryWithKey(String queryKey, Connection conn) throws SQLException, QueryConstructionException {
      String sql = SelectQueryStringUtil.replaceAllTemplatesForKey(queryKey);
      return this.executeQuery(sql, conn);
   }

   public DataSet executeQueryWithKey(String queryKey, Object[] templateValues, Connection conn) throws SQLException, QueryConstructionException {
      String sql = SelectQueryStringUtil.replaceAllTemplatesForKey(queryKey, templateValues);
      return this.executeQuery(sql, conn);
   }

   public DataSet executeQueryWithKey(String queryKey, Map templateValues, Connection conn) throws SQLException, QueryConstructionException {
      this.dbAdapter.getSQLGenerator().fillUserDataRange(templateValues);
      String sql = SelectQueryStringUtil.replaceAllTemplatesForKey(queryKey, templateValues);
      return this.executeQuery(sql, conn);
   }

   /** @deprecated */
   public ResultSet executeQueryForSQL(String sql, Map templateValues, Connection conn) throws SQLException, QueryConstructionException {
      Statement stmt = conn.createStatement();
      return this.executeQueryForSQL(sql, templateValues, stmt);
   }

   public ResultSet executeQueryForSQL(String sql, Map templateValues, Statement stmt) throws SQLException, QueryConstructionException {
      this.dbAdapter.getSQLGenerator().fillUserDataRange(templateValues);
      String sqlString = SelectQueryStringUtil.replaceAllTemplatesForSQL(sql, templateValues);
      return stmt.executeQuery(sqlString);
   }

   public DataSet executeQuery(String sql, Connection conn) throws SQLException, QueryConstructionException {
      if (sql == null) {
         throw new QueryConstructionException("SQL String cannot be NULL");
      } else {
         miscErr.log(Level.FINE, "Select Query to be executed: " + sql);
         Statement stmt = this.dbAdapter.createStatement(conn);
         ResultSetAdapter rs = this.dbAdapter.executeQuery(stmt, sql);
         return new DataSet(rs, stmt);
      }
   }

   public DataSet executeQuery(String sql, Connection conn, int fetchsize) throws SQLException, QueryConstructionException {
      return this.isStream ? this.executeQuery(null, conn, fetchsize, sql) : this.executeQuery(sql, conn);
   }

   /** @deprecated */
   public DataSet executeReadOnlyQuery(String sql, Connection conn) throws SQLException, QueryConstructionException {
      return this.executeQuery(sql, conn, 0);
   }

   public DataSet executeQuery(Connection connection, int fetchsize, String query, Object... args) throws SQLException, QueryConstructionException {
      return this.isStream ? this.executeQueryusingPreparedStatement(connection, fetchsize, query, args) : this.executeQuery(connection, query, args);
   }

   public Query getModifiedQuery(Query query) throws QueryConstructionException {
      if (query instanceof UnionQuery) {
         UnionQuery current = (UnionQuery)query;
         Query leftQuery = current.getLeftQuery();
         Query rightQuery = current.getRightQuery();
         if (leftQuery != null) {
            this.getModifiedQuery(leftQuery);
         }

         if (rightQuery != null) {
            this.getModifiedQuery(rightQuery);
         }
      } else if (query instanceof SelectQuery) {
         SelectQuery currentSelect = (SelectQuery)query;
         List selectCols = currentSelect.getSelectColumns();
         List tempCols = new ArrayList();
         int selSize = selectCols.size();
         List tableList = currentSelect.getTableList();
         int colIndex = -1;

         for (int i = 0; i < tableList.size(); i++) {
            Table selectTable = (Table)tableList.get(i);
            if (selectTable instanceof DerivedTable) {
               DerivedTable subQTable = (DerivedTable)selectTable;
               this.getModifiedQuery(subQTable.getSubQuery());
            }

            if (selectTable instanceof CommonTableExpression) {
               CommonTableExpression cte = (CommonTableExpression)selectTable;
               this.getModifiedQuery(cte.getQuery());
               if (i == 0 && !cte.getColumns().isEmpty() && cte.getQuery().getSelectColumns().size() != cte.getColumns().size()) {
                  if (cte.getQuery().getSelectColumns().size() > cte.getColumns().size()) {
                     throw new QueryConstructionException(cte.getCTEName().concat(" has more columns than were specified in the column list"));
                  }

                  throw new QueryConstructionException(cte.getCTEName().concat(" has fewer columns than were specified in the column list"));
               }
            }
         }

         for (int i = 0; i < selSize; i++) {
            Column col = (Column)selectCols.get(i);
            if (col.getColumnName() == null) {
               tempCols.add(col);
            } else if (col.getColumnName().equals("*")) {
               if (col.getTableAlias() == null && selSize > 1) {
                  throw new QueryConstructionException(
                     "When the table alias is specified as null in a column, then there should be only one column added as select column in select query"
                  );
               }

               List currList = getRespectiveColList(col, tableList);
               if (currList != null) {
                  colIndex = tempCols.indexOf(col);
                  if (colIndex == -1) {
                     colIndex = tempCols.size();
                  }

                  currentSelect.removeSelectColumn(col);
                  currentSelect.addSelectColumns(currList, colIndex);
                  tempCols.addAll(currList);
               }
            } else {
               tempCols.add(col);
            }
         }

         if (AppResources.PROCESS_REMOVE_COLUMN_INSTANTLY.equalsIgnoreCase("false")) {
            currentSelect.processRemoveColumns();
         }
      }

      return query;
   }

   public static List getSelectColumns(Query query) throws QueryConstructionException {
      List retColumns = new ArrayList();
      List selectCols = null;
      List tableList = null;
      if (query instanceof UnionQuery) {
         selectCols = ((UnionQuery)query).getSelectColumns();
         tableList = ((UnionQuery)query).getTableList();
      } else if (query instanceof SelectQuery) {
         selectCols = ((SelectQuery)query).getSelectColumns();
         tableList = ((SelectQuery)query).getTableList();
      }

      int selSize = selectCols.size();

      for (int i = 0; i < selSize; i++) {
         Column currCol = (Column)selectCols.get(i);
         if (currCol.getColumnName() == null) {
            retColumns.add(currCol);
         } else if (currCol.getColumnName().equals("*")) {
            List respectiveList = getRespectiveColList(currCol, tableList);
            if (respectiveList != null) {
               retColumns.addAll(respectiveList);
            }
         } else {
            retColumns.add(currCol);
         }
      }

      return retColumns;
   }

   private static List getRespectiveColList(Column currCol, List tableList) throws QueryConstructionException {
      List metaCols = null;
      if (currCol.getTableAlias() == null) {
         return getColumnsFromMetaData(tableList);
      } else {
         List singleTabList = new ArrayList();
         singleTabList.add(getTable(tableList, currCol));
         return getColumnsFromMetaData(singleTabList);
      }
   }

   private static List getColumnsFromMetaData(List tabList) throws QueryConstructionException {
      int tabSize = tabList.size();
      List list = new ArrayList();

      for (int i = 0; i < tabSize; i++) {
         Table table = (Table)tabList.get(i);
         if (table instanceof DerivedTable) {
            List subqueryColumns = getSelectColumns(((DerivedTable)table).getSubQuery());
            List newColsList = new ArrayList(subqueryColumns.size());

            for (int j = 0; j < subqueryColumns.size(); j++) {
               Column subqCol = (Column)subqueryColumns.get(j);
               String subqColAlias = subqCol.getColumnAlias();
               if (subqColAlias == null) {
                  subqColAlias = subqCol.getColumnName();
               }

               Column newCol = new Column(table.getTableAlias(), subqColAlias);
               newColsList.add(newCol);
            }

            list.addAll(newColsList);
         } else if (!(table instanceof CommonTableExpression)) {
            TableDefinition tabDefn = getTableDefinition(table.getTableName());
            if (tabDefn == null) {
               throw new IllegalArgumentException(
                  "Check whether the tablename [" + table.getTableName() + "] is correct or the respective data-dictionary has been loaded."
               );
            }

            List colList = tabDefn.getColumnList();
            processColumnDefn(colList, list, table);
         } else {
            List newColsList;
            if (((CommonTableExpression)table).getColumns().isEmpty()) {
               List CTEColumns = getSelectColumns(((CommonTableExpression)table).getQuery());
               newColsList = new ArrayList(CTEColumns.size());

               for (int j = 0; j < CTEColumns.size(); j++) {
                  Column subqCol = (Column)CTEColumns.get(j);
                  String subqColAlias = subqCol.getColumnAlias();
                  if (subqColAlias == null) {
                     subqColAlias = subqCol.getColumnName();
                  }

                  Column newCol = new Column(table.getTableAlias(), subqColAlias);
                  newColsList.add(newCol);
               }
            } else {
               List CTEColumns = ((CommonTableExpression)table).getColumns();
               newColsList = new ArrayList(CTEColumns.size());

               for (int j = 0; j < CTEColumns.size(); j++) {
                  Column subqCol = new Column(((CommonTableExpression)table).getCTEName(), (String)CTEColumns.get(j));
                  String subqColAlias = subqCol.getColumnAlias();
                  if (subqColAlias == null) {
                     subqColAlias = subqCol.getColumnName();
                  }

                  Column newCol = new Column(table.getTableAlias(), subqColAlias);
                  newColsList.add(newCol);
               }
            }

            list.addAll(newColsList);
         }
      }

      return list.size() > 0 ? list : null;
   }

   private static void processColumnDefn(List colList, List retList, Table table) {
      String tableAlias = null;
      if (table instanceof ArchiveTable) {
         tableAlias = ((ArchiveTable)table).getArchiveTableAlias();
      } else {
         tableAlias = table.getTableAlias();
      }

      int colSize = colList.size();

      for (int i = 0; i < colSize; i++) {
         ColumnDefinition currentDefn = (ColumnDefinition)colList.get(i);
         String columnName = currentDefn.getColumnName();
         if (columnName != null) {
            retList.add(Column.getColumn(tableAlias, columnName));
         }
      }
   }

   public void setDataType(Query query) throws QueryConstructionException {
      QueryUtil.setDataType(query);
   }

   private static Table getTable(List tableList, Column column) throws QueryConstructionException {
      String tableAlias = column.getTableAlias();
      int tableSize = tableList.size();

      for (int i = 0; i < tableSize; i++) {
         Table table = (Table)tableList.get(i);
         if (table.getTableAlias().equals(tableAlias)) {
            return table;
         }

         if (table instanceof ArchiveTable && ((ArchiveTable)table).getArchiveTableAlias().equals(tableAlias)) {
            return table;
         }
      }

      throw new QueryConstructionException("Table alias " + column.getTableAlias() + " specified in Column " + column + " is invalid");
   }

   private static TableDefinition getTableDefinition(String tableName) {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var2) {
         throw new RuntimeException(var2.getMessage(), var2);
      }
   }

   public void logAndHalt() {
      this.logAndHalt(0);
   }

   public void logAndHalt(int seconds) {
      if (seconds < 0) {
         seconds = 0;
      }

      new Timer().schedule(new RelationalAPI.HaltTask(), seconds * 1000);
   }

   public void setValue(PreparedStatement ps, int columnIndex, int sqlType, Object value) throws SQLException {
      this.dbAdapter.setValue(ps, columnIndex, sqlType, value);
   }

   public void createTables(String dataSourceName, List tableNames) throws QueryConstructionException, SQLException {
      DBThreadLocal.set(dataSourceName);
      this.createTables(tableNames);
   }

   private void createTables(List tableNames) throws QueryConstructionException, SQLException {
      Connection c = null;

      try {
         c = this.getConnection();

         for (String tableName : tableNames) {
            try {
               TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
               this.createTable(td, new ArrayList());
            } catch (MetaDataException var9) {
               throw new QueryConstructionException("No Such tableName :: [" + tableName + "]");
            }
         }
      } finally {
         this.closeConnection(c);
      }
   }

   public void createTables(List dataSourceNames, List tableNames) throws QueryConstructionException, SQLException {
      for (String dataSourceName : dataSourceNames) {
         this.createTables(dataSourceName, tableNames);
      }
   }

   public PreparedStatement createInsertStatement(String tableName, Connection conn) throws MetaDataException, QueryConstructionException, SQLException {
      return this.dbAdapter.createInsertStatement(tableName, conn);
   }

   public PreparedStatement createUpdateStatement(String tableName, int[] changedIndexes, List<Object> rowValues, Connection conn) throws MetaDataException, QueryConstructionException, SQLException {
      return this.dbAdapter.createUpdateStatement(tableName, changedIndexes, rowValues, conn);
   }

   public PreparedStatement createUpdateStatement(UpdateQuery query, Connection conn) throws MetaDataException, QueryConstructionException, SQLException {
      QueryUtil.setDataTypeForUpdateQuery(query);
      return this.dbAdapter.createUpdateStatement(query, conn);
   }

   public boolean executeDelete(String tableName, Criteria cri, Connection conn) throws SQLException, QueryConstructionException {
      return this.dbAdapter.executeDelete(tableName, cri, conn);
   }

   public <T extends ResultSetHandler> T executeQuery(Class<T> rsHandlerClass, String pStmtSql, Connection conn, Object... values) throws SQLException {
      PreparedStatement pStmt = null;
      ResultSetAdapter rsAdapter = null;
      if (null == conn) {
         miscErr.warning("Expecting connection!!! Returning null.");
         return null;
      } else {
         ResultSetHandler var8;
         try {
            pStmt = conn.prepareStatement(pStmtSql);

            for (int i = 0; i < values.length; i++) {
               pStmt.setObject(i + 1, values[i]);
            }

            rsAdapter = this.dbAdapter.executeQuery(pStmt);
            ResultSetHandler rsHandler = this.getResultSetHandlerObj(rsHandlerClass);
            rsHandler.populate(rsAdapter.getResultSet());
            var8 = rsHandler;
         } finally {
            try {
               if (rsAdapter != null) {
                  rsAdapter.close();
               }
            } catch (Exception var15) {
               miscErr.log(Level.SEVERE, "Exception while Execute query", (Throwable)var15);
            }

            PersistenceUtil.safeClose(pStmt);
         }

         return (T)var8;
      }
   }

   public <T extends ResultSetHandler> T executeQuery(Class<T> rsHandlerClass, String pStmtSql, Object... values) throws SQLException {
      Connection conn = null;

      ResultSetHandler var5;
      try {
         conn = this.getConnection();
         var5 = this.executeQuery(rsHandlerClass, pStmtSql, conn, values);
      } finally {
         PersistenceUtil.safeClose(conn);
      }

      return (T)var5;
   }

   private ResultSetHandler getResultSetHandlerObj(Class rsHandlerClass) throws SQLException {
      try {
         Object rsHandlerObj = rsHandlerClass.newInstance();
         if (rsHandlerObj instanceof ResultSetHandler) {
            return (ResultSetHandler)rsHandlerObj;
         } else {
            IllegalArgumentException rootExp = new IllegalArgumentException(
               rsHandlerClass.getName() + " should implement the interface " + ResultSetHandler.class.getName()
            );
            SQLException sqlExp = new SQLException(rootExp.getMessage(), null, -9999);
            sqlExp.initCause(rootExp);
            throw sqlExp;
         }
      } catch (InstantiationException var5) {
         SQLException sqlExp = new SQLException(var5.getMessage(), null, -9999);
         sqlExp.initCause(var5);
         throw sqlExp;
      } catch (IllegalAccessException var6) {
         SQLException sqlExpx = new SQLException(var6.getMessage(), null, -9999);
         sqlExpx.initCause(var6);
         throw sqlExpx;
      }
   }

   public int executeUpdate(String pStmtSql, Object... values) throws SQLException {
      int var5;
      try (Connection conn = this.getConnection()) {
         var5 = this.executeUpdate(conn, pStmtSql, values);
      }

      return var5;
   }

   public void setValue(PreparedStatement ps, int columnIndex, Map<String, Integer> sqlTypes, Map<String, Object> value, String dcType) throws SQLException {
      this.dbAdapter.setValue(ps, columnIndex, sqlTypes, value, dcType);
   }

   static {
      miscErr.log(Level.SEVERE, "haltjvm.on.dbcrash is set to [{0}]", haltjvm);
   }

   class HaltTask extends TimerTask {
      @Override
      public void run() {
         DBCrashHandler dbch = null;
         if (!StringUtils.isEmpty(RelationalAPI.this.dbCrashHandlerClassName)) {
            try {
               dbch = (DBCrashHandler)Thread.currentThread().getContextClassLoader().loadClass(RelationalAPI.this.dbCrashHandlerClassName).newInstance();
            } catch (Exception var24) {
               RelationalAPI.miscErr.log(Level.WARNING, "Exception occurred while instantiating class", (Throwable)var24);
            }
         }

         if (dbch == null) {
            dbch = () -> {
            };
         }

         if (!dbch.isDBConnectionRestored()) {
            RelationalAPI.miscErr
               .log(Level.SEVERE, "Going to call preHandleForSystemHalt of the DBCrashHandler [{0}]", RelationalAPI.this.dbCrashHandlerClassName);
            dbch.preHandleForSystemHalt();
            RelationalAPI.miscErr
               .log(Level.SEVERE, "Finished invoking preHandleForSystemHalt of the DBCrashHandler [{0}]", RelationalAPI.this.dbCrashHandlerClassName);
            if (RelationalAPI.haltjvm) {
               int haltCode = 1978;

               try {
                  haltCode = Configuration.getInteger("abnormal.exitcode", 1978);
               } catch (Exception var23) {
                  var23.printStackTrace();
               }

               RelationalAPI.miscErr.log(Level.SEVERE, "");
               RelationalAPI.miscErr.log(Level.SEVERE, "DB is not running ...");
               RelationalAPI.miscErr.log(Level.SEVERE, "");
               FileOutputStream fs = null;

               try {
                  fs = new FileOutputStream(new File(RelationalAPI.server_home + "/logs/dbcrash.txt"), true);
                  StringBuffer sb = new StringBuffer();
                  sb.append("TIME :: " + new Date(System.currentTimeMillis()) + "\n");
                  sb.append(
                     "Either database is not running or it has been restarted. Hence shutting down the server with the errorcode :: " + haltCode + " ...\n\n"
                  );
                  fs.write(sb.toString().getBytes());
               } catch (Exception var22) {
                  ConsoleOut.println("Exception occured while writing into dbcrash.txt");
                  RelationalAPI.miscErr.log(Level.SEVERE, "Exception occured while writing into dbcrash.txt");
                  var22.printStackTrace();

                  try {
                     Thread.sleep(5000L);
                  } catch (Exception var21) {
                  }
               } finally {
                  if (fs != null) {
                     try {
                        fs.close();
                     } catch (Exception var20) {
                     }
                  }

                  try {
                     Thread.sleep(5000L);
                  } catch (Exception var19) {
                  }
               }

               Runtime.getRuntime().halt(haltCode);
            }
         }
      }
   }
}
