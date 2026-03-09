package com.adventnet.db.adapter;

import com.adventnet.cp.ClientFilter;
import com.adventnet.cp.MultiDSUtil;
import com.adventnet.cp.WrappedConnection;
import com.adventnet.cp.WrappedPreparedStatement;
import com.adventnet.cp.WrappedStatement;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.adapter.DataSourceException;
import com.adventnet.ds.adapter.MDSContext;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.CreateTableLike;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.PersistenceInitializer;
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
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WrappedDBAdapter implements DBAdapter {
   static Logger OUT = Logger.getLogger(WrappedDBAdapter.class.getName());
   private int i;
   private DBAdapter[] dbAdapters = new DBAdapter[3];

   public WrappedDBAdapter() {
      this.i = 0;

      for (int i = 0; i < 3; i++) {
         this.dbAdapters[i] = null;
      }
   }

   public void addDBAdapter(DBAdapter adapter) {
      this.dbAdapters[this.i++] = adapter;
   }

   public DBAdapter getDBAdapter(int i) {
      return this.dbAdapters[i];
   }

   private int getIndexOfReadDBAdapter() {
      Integer readDBIndex = ClientFilter.getThreadLocalDB();
      return readDBIndex != null && MultiDSUtil.isMultiDataSourceEnabled() ? readDBIndex : 0;
   }

   private DBAdapter getReadDBAdapter() {
      return this.dbAdapters[this.getIndexOfReadDBAdapter()];
   }

   private DBAdapter getDefaultDBAdapter() {
      return this.dbAdapters[0];
   }

   private int checkResult(int[] r) {
      for (int i = 1; i < PersistenceInitializer.getDatabases().size(); i++) {
         if (r[i] != r[0]) {
            OUT.log(Level.INFO, "Default database result is: " + r[0] + " while " + PersistenceInitializer.getDatabases().get(i) + " result is: " + r[i]);
         }
      }

      return r[0];
   }

   private boolean compareBooleanResult(boolean[] r) {
      for (int i = 1; i < PersistenceInitializer.getDatabases().size(); i++) {
         if (r[i] != r[0]) {
            OUT.log(Level.INFO, "Default database result is: " + r[0] + " while " + PersistenceInitializer.getDatabases().get(i) + " result is: " + r[i]);
         }
      }

      return r[0];
   }

   private int[] checkBatchResult(int[][] r) {
      for (int i = 1; i < PersistenceInitializer.getDatabases().size(); i++) {
         if (!Arrays.equals(r[i], r[0])) {
            OUT.log(
               Level.INFO,
               "Default database result is: "
                  + Arrays.toString(r[0])
                  + " while "
                  + PersistenceInitializer.getDatabases().get(i)
                  + " result is: "
                  + Arrays.toString(r[i])
            );
         }
      }

      return r[0];
   }

   @Override
   public void initialize(Properties props) {
      for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
         this.dbAdapters[i].initialize(props);
      }
   }

   @Override
   public void initForExecution(MDSContext context) throws DataSourceException {
      this.getDefaultDBAdapter().initForExecution(context);
   }

   @Override
   public void cleanUp(MDSContext context) throws DataSourceException {
      this.getDefaultDBAdapter().cleanUp(context);
   }

   @Override
   public void dropTable(Statement stmt, String tableName, boolean cascade, List relatedTables) throws SQLException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            this.dbAdapters[i].dropTable(((WrappedStatement)stmt).getStatement(i), tableName, cascade, relatedTables);
         }
      } else {
         this.getDefaultDBAdapter().dropTable(((WrappedStatement)stmt).getStatement(0), tableName, cascade, relatedTables);
      }
   }

   @Override
   public void createTable(Statement stmt, String createSQL, List relatedTables) throws SQLException {
      try {
         this.getDefaultDBAdapter().createTable(stmt, createSQL, relatedTables);
      } catch (SQLException var6) {
         SQLException sqle = new SQLException(
            PersistenceInitializer.getDatabases().get(0) + " " + var6.getMessage(), var6.getSQLState(), var6.getErrorCode(), var6
         );
         OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var6);
         throw sqle;
      }
   }

   @Override
   public void createTables(Statement stmt, String schemaName, List tabDefn, List tablesPresent) throws SQLException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               this.dbAdapters[i].createTables(((WrappedStatement)stmt).getStatement(i), schemaName, tabDefn, tablesPresent);
            } catch (SQLException var9) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var9.getMessage(), var9.getSQLState(), var9.getErrorCode(), var9
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var9);
               throw sqle;
            }
         }
      } else {
         try {
            this.getDefaultDBAdapter().createTables(((WrappedStatement)stmt).getStatement(0), schemaName, tabDefn, tablesPresent);
         } catch (SQLException var8) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var8.getMessage(), var8.getSQLState(), var8.getErrorCode(), var8
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var8);
            throw sqle;
         }
      }
   }

   @Override
   public void createTable(Statement stmt, TableDefinition tabDefn, List relatedTables) throws SQLException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               this.dbAdapters[i].createTable(((WrappedStatement)stmt).getStatement(i), tabDefn, relatedTables);
            } catch (SQLException var8) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var8.getMessage(), var8.getSQLState(), var8.getErrorCode(), var8
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var8);
               throw sqle;
            }
         }
      } else {
         try {
            this.getDefaultDBAdapter().createTable(((WrappedStatement)stmt).getStatement(0), tabDefn, relatedTables);
         } catch (SQLException var7) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var7.getMessage(), var7.getSQLState(), var7.getErrorCode(), var7
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var7);
            throw sqle;
         }
      }
   }

   @Override
   public void createTable(Statement stmt, TableDefinition tabDefn, String createTableOptions, List relatedTables) throws SQLException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               this.dbAdapters[i].createTable(((WrappedStatement)stmt).getStatement(i), tabDefn, createTableOptions, relatedTables);
            } catch (SQLException var9) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var9.getMessage(), var9.getSQLState(), var9.getErrorCode(), var9
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var9);
               throw sqle;
            }
         }
      } else {
         try {
            this.getDefaultDBAdapter().createTable(((WrappedStatement)stmt).getStatement(0), tabDefn, createTableOptions, relatedTables);
         } catch (SQLException var8) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var8.getMessage(), var8.getSQLState(), var8.getErrorCode(), var8
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var8);
            throw sqle;
         }
      }
   }

   @Override
   public void alterTable(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               this.dbAdapters[i].alterTable(((WrappedConnection)connection).getConnection(i), alterTableQuery);
            } catch (SQLException var7) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var7.getMessage(), var7.getSQLState(), var7.getErrorCode(), var7
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var7);
               throw sqle;
            }
         }
      } else {
         try {
            this.getDefaultDBAdapter().alterTable(((WrappedConnection)connection).getConnection(0), alterTableQuery);
         } catch (SQLException var6) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var6.getMessage(), var6.getSQLState(), var6.getErrorCode(), var6
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var6);
            throw sqle;
         }
      }
   }

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, int sqlType, Object value) throws SQLException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            this.dbAdapters[i].setValue(((WrappedPreparedStatement)ps).getPreparedStatement(i), columnIndex, sqlType, value);
         }
      } else {
         this.getDefaultDBAdapter().setValue(((WrappedPreparedStatement)ps).getPreparedStatement(0), columnIndex, sqlType, value);
      }
   }

   @Override
   public void connectTo(Connection connection, String dbName) throws SQLException {
      this.getDefaultDBAdapter().connectTo(((WrappedConnection)connection).getConnection(0), dbName);
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String passWord) throws SQLException {
      this.getDefaultDBAdapter().createDB(connection, dbName, userName, passWord);
   }

   @Override
   public String getDefaultDB(Connection connection) throws SQLException {
      return this.getDefaultDBAdapter().getDefaultDB(connection);
   }

   @Override
   public String getDBName(Connection connection) throws SQLException {
      return this.getReadDBAdapter().getDBName(connection);
   }

   @Override
   public void dropAllTables(Connection connection, boolean onlyProductTables) throws SQLException, MetaDataException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               this.dbAdapters[i].dropAllTables(((WrappedConnection)connection).getConnection(i), onlyProductTables);
            } catch (SQLException var7) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var7.getMessage(), var7.getSQLState(), var7.getErrorCode(), var7
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var7);
               throw sqle;
            }
         }
      } else {
         try {
            this.getDefaultDBAdapter().dropAllTables(((WrappedConnection)connection).getConnection(0), onlyProductTables);
         } catch (SQLException var6) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var6.getMessage(), var6.getSQLState(), var6.getErrorCode(), var6
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var6);
            throw sqle;
         }
      }
   }

   @Override
   public void setUpDB(String connectionURL, String userName, String password) throws IOException, ConnectException {
      this.getDefaultDBAdapter().setUpDB(connectionURL, userName, password);
   }

   @Override
   public boolean createDB(String connectionURL, String userName, String password) throws IOException {
      return this.getDefaultDBAdapter().createDB(connectionURL, userName, password);
   }

   @Override
   public void shutDownDB(String connectionURL, String userName, String password) throws IOException {
      this.getDefaultDBAdapter().shutDownDB(connectionURL, userName, password);
   }

   @Override
   public boolean validateVersion(Connection con) {
      WrappedConnection wc = (WrappedConnection)con;
      boolean result = true;

      for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
         result = result && this.dbAdapters[i].validateVersion(wc.getConnection(i));
      }

      return result;
   }

   @Override
   public void checkDBStatus(String url) {
      this.getDefaultDBAdapter().checkDBStatus(url);
   }

   @Override
   public SQLException handleSQLException(SQLException sqle, Connection connection, boolean isWrite) throws SQLException {
      return this.getDefaultDBAdapter().handleSQLException(sqle, null, false);
   }

   @Override
   public int fileBackup(String backupDir, String backupFileName, List<String> directoriesToBeArchived, String versionHandlerName, Properties prefProps) throws Exception {
      return this.getDefaultDBAdapter().fileBackup(backupDir, backupFileName, directoriesToBeArchived, versionHandlerName, prefProps);
   }

   @Override
   public boolean abortBackup() throws Exception {
      return this.getDefaultDBAdapter().abortBackup();
   }

   @Override
   public Properties getDBProps() {
      return this.getDefaultDBAdapter().getDBProps();
   }

   @Override
   public boolean isActive(Connection c) {
      if (!MultiDSUtil.isMultiDataSourceEnabled()) {
         return this.getDefaultDBAdapter().isActive(((WrappedConnection)c).getConnection(0));
      } else {
         WrappedConnection wc = (WrappedConnection)c;
         boolean result = true;

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            result = result && this.dbAdapters[i].isActive(wc.getConnection(i));
         }

         return result;
      }
   }

   @Override
   public boolean setPassword(String userName, String currentPassword, Connection c) throws Exception {
      return this.getDefaultDBAdapter().setPassword(userName, currentPassword, c);
   }

   @Override
   public List getShutDownStrings() {
      return this.getDefaultDBAdapter().getShutDownStrings();
   }

   @Override
   public void handlePreExecute(Connection conn, List<String> tableNames, List<String> columns) throws Exception {
      WrappedConnection wc = (WrappedConnection)conn;
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            this.dbAdapters[i].handlePreExecute(wc.getConnection(i), tableNames, columns);
         }
      } else {
         this.getDefaultDBAdapter().handlePreExecute(wc.getConnection(0), tableNames, columns);
      }
   }

   @Override
   public void handlePostExecute(Connection conn, List<String> tableNames, List<String> columns) throws Exception {
      WrappedConnection wc = (WrappedConnection)conn;
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            this.dbAdapters[i].handlePostExecute(wc.getConnection(i), tableNames, columns);
         }
      } else {
         this.getDefaultDBAdapter().handlePostExecute(wc.getConnection(0), tableNames, columns);
      }
   }

   @Override
   public void prepareDatabase(Connection conn) throws DataBaseException {
      WrappedConnection wc = (WrappedConnection)conn;

      for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
         this.dbAdapters[i].prepareDatabase(wc.getConnection(i));
      }
   }

   @Override
   public void migrateScharDatatype(List<ColumnDefinition> columnDefinitions) throws SQLException {
      this.getDefaultDBAdapter().migrateScharDatatype(columnDefinitions);
   }

   @Override
   public boolean isTablePresentInDB(Connection c, String schemaName, String tableName) throws SQLException {
      return this.getDefaultDBAdapter().isTablePresentInDB(c, schemaName, tableName);
   }

   @Override
   public List<AlterTableQuery> getAlterQueryForCopyAllConstraints(CreateTableLike cloneTableDetails, boolean copyOnlyFK) throws Exception {
      return this.getReadDBAdapter().getAlterQueryForCopyAllConstraints(cloneTableDetails, copyOnlyFK);
   }

   @Override
   public List<AlterTableQuery> getATQForRemoveAllConstraints(ArchiveTable table) throws Exception {
      return this.getReadDBAdapter().getATQForRemoveAllConstraints(table);
   }

   @Override
   public String getIdentifiersFileName() {
      return this.getDefaultDBAdapter().getIdentifiersFileName();
   }

   @Override
   public boolean startDB(String connectionURL, String userName, String password) throws Exception {
      return this.getDefaultDBAdapter().startDB(connectionURL, userName, password);
   }

   @Override
   public void stopDB(String connectionURL, String userName, String password) throws Exception {
      this.getDefaultDBAdapter().stopDB(connectionURL, userName, password);
   }

   @Override
   public boolean isColumnModified(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, List<String> changedAttributes) {
      return this.getReadDBAdapter().isColumnModified(oldColumnDefinition, newColumnDefinition, changedAttributes);
   }

   @Override
   public boolean isIndexModified(IndexDefinition oldIndexDefinition, IndexDefinition newIndexDefinition, List<String> changedAttributes) {
      return this.getReadDBAdapter().isIndexModified(oldIndexDefinition, newIndexDefinition, changedAttributes);
   }

   @Override
   public Map splitConnectionURL(String databaseURL) {
      return this.getDefaultDBAdapter().splitConnectionURL(databaseURL);
   }

   @Override
   public long getApproxRowCount(String tableName, DatabaseMetaData metaData) throws SQLException {
      return this.getReadDBAdapter().getApproxRowCount(tableName, metaData);
   }

   @Override
   public List<String> getColumnNamesFromDB(String tableName, String columnPattern, DatabaseMetaData metaData) throws SQLException {
      return this.getReadDBAdapter().getColumnNamesFromDB(tableName, columnPattern, metaData);
   }

   @Override
   public boolean isMaxLengthComparable(String dataType) {
      return this.getReadDBAdapter().isMaxLengthComparable(dataType);
   }

   @Override
   public String getPKNameOfTheTable(String tableName, DatabaseMetaData metaData) throws SQLException {
      return this.getReadDBAdapter().getPKNameOfTheTable(tableName, metaData);
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String password, boolean ignoreIfExists) throws SQLException {
      this.getDefaultDBAdapter().createDB(connection, dbName, userName, password, ignoreIfExists);
   }

   @Override
   public Statement createStatement(Connection conn, int fetchsize) throws SQLException {
      return this.getReadDBAdapter().createStatement(conn, fetchsize);
   }

   @Override
   public Statement createStatement(Connection conn) throws SQLException {
      Statement stmt = new WrappedStatement();
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         WrappedConnection wc = (WrappedConnection)conn;

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            ((WrappedStatement)stmt).addStatement(this.dbAdapters[i].createStatement(wc.getConnection(i)));
         }
      } else {
         ((WrappedStatement)stmt).addStatement(this.getDefaultDBAdapter().createStatement(conn));
      }

      return stmt;
   }

   @Override
   public String getTableName(String schemaString) {
      return this.getReadDBAdapter().getTableName(schemaString);
   }

   @Override
   public void loadFunctionTemplates() throws Exception {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            this.dbAdapters[i].loadFunctionTemplates();
         }
      } else {
         this.getDefaultDBAdapter().loadFunctionTemplates();
      }
   }

   @Override
   public boolean isTableNotFoundException(SQLException sqle) {
      return this.getDefaultDBAdapter().isTableNotFoundException(sqle);
   }

   @Override
   public int[] executeBatch(Statement stmt) throws SQLException {
      if (!MultiDSUtil.isMultiDataSourceEnabled()) {
         try {
            return this.getDefaultDBAdapter().executeBatch(((WrappedStatement)stmt).getStatement(0));
         } catch (SQLException var7) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var7.getMessage(), var7.getSQLState(), var7.getErrorCode(), var7
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var7);
            throw sqle;
         }
      } else {
         int[][] result = new int[3][];

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               result[i] = this.dbAdapters[i].executeBatch(((WrappedStatement)stmt).getStatement(i));
            } catch (SQLException var6) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var6.getMessage(), var6.getSQLState(), var6.getErrorCode(), var6
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var6);
               throw sqle;
            }
         }

         return this.checkBatchResult(result);
      }
   }

   @Override
   public int[] executeBatch(PreparedStatement pstmt) throws SQLException {
      if (!MultiDSUtil.isMultiDataSourceEnabled()) {
         try {
            return this.getDefaultDBAdapter().executeBatch(((WrappedPreparedStatement)pstmt).getPreparedStatement(0));
         } catch (SQLException var7) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var7.getMessage(), var7.getSQLState(), var7.getErrorCode(), var7
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var7);
            throw sqle;
         }
      } else {
         int[][] result = new int[3][];

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               result[i] = this.dbAdapters[i].executeBatch(((WrappedPreparedStatement)pstmt).getPreparedStatement(i));
            } catch (SQLException var6) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var6.getMessage(), var6.getSQLState(), var6.getErrorCode(), var6
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var6);
               throw sqle;
            }
         }

         return this.checkBatchResult(result);
      }
   }

   @Override
   public void execBulk(BulkLoad bulk) throws SQLException, IOException, MetaDataException {
      try {
         this.getDefaultDBAdapter().execBulk(bulk);
      } catch (SQLException var4) {
         SQLException sqle = new SQLException(
            PersistenceInitializer.getDatabases().get(0) + " " + var4.getMessage(), var4.getSQLState(), var4.getErrorCode(), var4
         );
         OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var4);
         throw sqle;
      }
   }

   @Override
   public void addBatch(Object[] rowLvlByteValues, BulkLoad bulk) throws IOException, SQLException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            this.dbAdapters[i].addBatch(rowLvlByteValues, bulk);
         }
      } else {
         this.getDefaultDBAdapter().addBatch(rowLvlByteValues, bulk);
      }
   }

   @Override
   public BulkInsertObject createBulkInsertObject(BulkLoad bulk) throws IOException, SQLException, QueryConstructionException, MetaDataException {
      return this.getDefaultDBAdapter().createBulkInsertObject(bulk);
   }

   @Override
   public void closeBulkInsertObject(BulkLoad bulk) throws SQLException, IOException {
      this.getDefaultDBAdapter().closeBulkInsertObject(bulk);
   }

   @Override
   public ResultSet getFKMetaData(Connection connection, String tableName) throws SQLException {
      return this.getReadDBAdapter().getFKMetaData(connection, tableName);
   }

   @Override
   public ExecutorService getBulkThreadExecutor() {
      return this.getDefaultDBAdapter().getBulkThreadExecutor();
   }

   @Override
   public BackupHandler getBackupHandler() {
      return this.getDefaultDBAdapter().getBackupHandler();
   }

   @Override
   public RestoreHandler getRestoreHandler() {
      return this.getDefaultDBAdapter().getRestoreHandler();
   }

   @Override
   public List<String> getAllDatabaseNames(Connection c) {
      return this.getReadDBAdapter().getAllDatabaseNames(c);
   }

   @Override
   public DBInitializer getDBInitializer() {
      return this.getDefaultDBAdapter().getDBInitializer();
   }

   @Override
   public boolean isBundledDB() {
      return this.getDefaultDBAdapter().isBundledDB();
   }

   @Override
   public String getDBSpecificExceptionSorterName() {
      return this.getReadDBAdapter().getDBSpecificExceptionSorterName();
   }

   @Override
   public DataSet executeQuery(MDSContext context, Query query) throws DataSourceException {
      return this.getDefaultDBAdapter().executeQuery(context, query);
   }

   @Override
   public String getName() {
      return this.getDefaultDBAdapter().getName();
   }

   @Override
   public Connection createConnection(String url, String userName, String password, String driver) throws SQLException, ClassNotFoundException {
      return this.getDefaultDBAdapter().createConnection(url, userName, password, driver);
   }

   @Override
   public ResultSetAdapter executeQuery(Statement stmt, String sql) throws SQLException {
      try {
         return this.getReadDBAdapter().executeQuery(stmt, sql);
      } catch (SQLException var5) {
         SQLException sqle = new SQLException(
            PersistenceInitializer.getDatabases().get(this.getIndexOfReadDBAdapter()) + " " + var5.getMessage(), var5.getSQLState(), var5.getErrorCode(), var5
         );
         OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadDBAdapter()), (Throwable)var5);
         throw sqle;
      }
   }

   @Override
   public ResultSetAdapter executeQuery(PreparedStatement pstmt) throws SQLException {
      try {
         return this.getReadDBAdapter().executeQuery(pstmt);
      } catch (SQLException var4) {
         SQLException sqle = new SQLException(
            PersistenceInitializer.getDatabases().get(this.getIndexOfReadDBAdapter()) + " " + var4.getMessage(), var4.getSQLState(), var4.getErrorCode(), var4
         );
         OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadDBAdapter()), (Throwable)var4);
         throw sqle;
      }
   }

   @Override
   public int executeUpdate(Statement stmt, String sql) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equals("insert") && !first_word.equals("update") && !first_word.equals("delete")) {
         try {
            return this.getReadDBAdapter().executeUpdate(((WrappedStatement)stmt).getStatement(this.getIndexOfReadDBAdapter()), sql);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadDBAdapter()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadDBAdapter()), (Throwable)var9);
            throw sqle;
         }
      } else if (!MultiDSUtil.isMultiDataSourceEnabled()) {
         try {
            return this.getDefaultDBAdapter().executeUpdate(((WrappedStatement)stmt).getStatement(0), sql);
         } catch (SQLException var11) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var11.getMessage(), var11.getSQLState(), var11.getErrorCode(), var11
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var11);
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               result[i] = this.dbAdapters[i].executeUpdate(((WrappedStatement)stmt).getStatement(i), sql);
            } catch (SQLException var10) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var10);
               throw sqle;
            }
         }

         return this.checkResult(result);
      }
   }

   @Override
   public int executeUpdate(PreparedStatement pstmt) throws SQLException {
      if (!MultiDSUtil.isMultiDataSourceEnabled()) {
         try {
            return this.getDefaultDBAdapter().executeUpdate(((WrappedPreparedStatement)pstmt).getPreparedStatement(0));
         } catch (SQLException var7) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var7.getMessage(), var7.getSQLState(), var7.getErrorCode(), var7
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var7);
            throw sqle;
         }
      } else {
         int[] result = new int[3];

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               result[i] = this.dbAdapters[i].executeUpdate(((WrappedPreparedStatement)pstmt).getPreparedStatement(i));
            } catch (SQLException var6) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var6.getMessage(), var6.getSQLState(), var6.getErrorCode(), var6
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var6);
               throw sqle;
            }
         }

         return this.checkResult(result);
      }
   }

   @Override
   public boolean execute(Statement stmt, String sql) throws SQLException {
      String[] split = sql.split(" ", 2);
      String first_word = split[0];
      if (!first_word.equals("insert") && !first_word.equals("update") && !first_word.equals("delete")) {
         try {
            return this.getReadDBAdapter().execute(((WrappedStatement)stmt).getStatement(this.getIndexOfReadDBAdapter()), sql);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(this.getIndexOfReadDBAdapter()) + " " + var9.getMessage(),
               var9.getSQLState(),
               var9.getErrorCode(),
               var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(this.getIndexOfReadDBAdapter()), (Throwable)var9);
            throw sqle;
         }
      } else if (!MultiDSUtil.isMultiDataSourceEnabled()) {
         try {
            return this.getDefaultDBAdapter().execute(((WrappedStatement)stmt).getStatement(0), sql);
         } catch (SQLException var11) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var11.getMessage(), var11.getSQLState(), var11.getErrorCode(), var11
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var11);
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               result[i] = this.dbAdapters[i].execute(((WrappedStatement)stmt).getStatement(i), sql);
            } catch (SQLException var10) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var10);
               throw sqle;
            }
         }

         return this.compareBooleanResult(result);
      }
   }

   @Override
   public List getTables(Connection con) throws SQLException {
      return this.getReadDBAdapter().getTables(con);
   }

   @Override
   public List getTables(Connection con, String schemaName) throws SQLException {
      return this.getReadDBAdapter().getTables(con, schemaName);
   }

   @Override
   public void setSQLGenerator(SQLGenerator sqlGen) {
      this.getReadDBAdapter().setSQLGenerator(sqlGen);
   }

   @Override
   public SQLGenerator getSQLGenerator() {
      return this.getReadDBAdapter().getSQLGenerator();
   }

   @Override
   public PreparedStatement createInsertStatement(String tableName, Connection conn) throws SQLException, MetaDataException, QueryConstructionException {
      PreparedStatement pstmt = new WrappedPreparedStatement();
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            ((WrappedPreparedStatement)pstmt)
               .addPreparedStatement(this.dbAdapters[i].createInsertStatement(tableName, ((WrappedConnection)conn).getConnection(i)));
         }
      } else {
         ((WrappedPreparedStatement)pstmt)
            .addPreparedStatement(this.getDefaultDBAdapter().createInsertStatement(tableName, ((WrappedConnection)conn).getConnection(0)));
      }

      return pstmt;
   }

   @Override
   public PreparedStatement createUpdateStatement(String tableName, int[] changedIndexes, List<Object> rowValues, Connection conn) throws SQLException, MetaDataException, QueryConstructionException {
      PreparedStatement pstmt = new WrappedPreparedStatement();
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            ((WrappedPreparedStatement)pstmt)
               .addPreparedStatement(this.dbAdapters[i].createUpdateStatement(tableName, changedIndexes, rowValues, ((WrappedConnection)conn).getConnection(i)));
         }
      } else {
         ((WrappedPreparedStatement)pstmt)
            .addPreparedStatement(
               this.getDefaultDBAdapter().createUpdateStatement(tableName, changedIndexes, rowValues, ((WrappedConnection)conn).getConnection(0))
            );
      }

      return pstmt;
   }

   @Override
   public PreparedStatement createUpdateStatement(UpdateQuery query, Connection conn) throws SQLException, MetaDataException, QueryConstructionException {
      PreparedStatement pstmt = new WrappedPreparedStatement();
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            ((WrappedPreparedStatement)pstmt).addPreparedStatement(this.dbAdapters[i].createUpdateStatement(query, ((WrappedConnection)conn).getConnection(i)));
         }
      } else {
         ((WrappedPreparedStatement)pstmt)
            .addPreparedStatement(this.getDefaultDBAdapter().createUpdateStatement(query, ((WrappedConnection)conn).getConnection(0)));
      }

      return pstmt;
   }

   @Override
   public boolean executeDelete(String tableName, Criteria cri, Connection conn) throws SQLException, QueryConstructionException {
      if (!MultiDSUtil.isMultiDataSourceEnabled()) {
         try {
            return this.getDefaultDBAdapter().executeDelete(tableName, cri, ((WrappedConnection)conn).getConnection(0));
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var9.getMessage(), var9.getSQLState(), var9.getErrorCode(), var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var9);
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               result[i] = this.dbAdapters[i].executeDelete(tableName, cri, ((WrappedConnection)conn).getConnection(i));
            } catch (SQLException var8) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var8.getMessage(), var8.getSQLState(), var8.getErrorCode(), var8
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var8);
               throw sqle;
            }
         }

         return this.compareBooleanResult(result);
      }
   }

   @Override
   public boolean hasPermissionForBackup(Connection conn) throws Exception {
      return this.getDefaultDBAdapter().hasPermissionForBackup(conn);
   }

   @Override
   public boolean hasPermissionForRestore(Connection conn) throws Exception {
      return this.getDefaultDBAdapter().hasPermissionForRestore(conn);
   }

   @Override
   public long getSizeOfDB(Connection conn) {
      return this.getDefaultDBAdapter().getSizeOfDB(conn);
   }

   @Override
   public String getDBSystemProperty(Connection conn, String property) throws SQLException, QueryConstructionException {
      return this.getDefaultDBAdapter().getDBSystemProperty(conn, property);
   }

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, Map<String, Integer> sqlTypes, Map<String, Object> value, String dcType) throws SQLException {
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               this.dbAdapters[i].setValue(((WrappedPreparedStatement)ps).getPreparedStatement(i), columnIndex, sqlTypes, value, dcType);
            } catch (SQLException var10) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var10);
               throw sqle;
            }
         }
      } else {
         try {
            this.getDefaultDBAdapter().setValue(((WrappedPreparedStatement)ps).getPreparedStatement(0), columnIndex, sqlTypes, value, dcType);
         } catch (SQLException var9) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var9.getMessage(), var9.getSQLState(), var9.getErrorCode(), var9
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var9);
            throw sqle;
         }
      }
   }

   @Override
   public void logDatabaseDetails() {
      for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
         this.dbAdapters[i].logDatabaseDetails();
      }
   }

   @Override
   public List<String> getPKColumnNameOfTheTable(String tableName, DatabaseMetaData metaData) throws SQLException {
      return this.getReadDBAdapter().getPKColumnNameOfTheTable(tableName, metaData);
   }

   @Override
   public long getTotalRowCount(Connection connection, String tableName) throws SQLException {
      return this.getDefaultDBAdapter().getTotalRowCount(connection, tableName);
   }

   @Override
   public void truncateTable(Statement stmt, String tableName) throws SQLException {
      this.getDefaultDBAdapter().truncateTable(stmt, tableName);
   }

   @Override
   public String getDBType() {
      return this.getDefaultDBAdapter().getDBType();
   }

   @Override
   public DCAdapter getDCAdapterForTable(String tableName) {
      return this.getDefaultDBAdapter().getDCAdapterForTable(tableName);
   }

   @Override
   public DCAdapter getDCAdapter(String dcType) {
      return this.getDefaultDBAdapter().getDCAdapter(dcType);
   }

   @Override
   public SQLModifier getSQLModifier() {
      return this.getDefaultDBAdapter().getSQLModifier();
   }

   @Override
   public List<String> getTableNamesLike(Connection c, String schemaName, String tableNamePattern) throws SQLException {
      return this.getDefaultDBAdapter().getTableNamesLike(c, schemaName, tableNamePattern);
   }

   @Override
   public List<String> getColumnNames(Connection c, String schemaName, String tableName) throws SQLException {
      return this.getDefaultDBAdapter().getColumnNames(c, schemaName, tableName);
   }

   @Override
   public String getDBSpecificAbortHandlerName() {
      return this.getDefaultDBAdapter().getDBSpecificAbortHandlerName();
   }

   @Override
   public boolean changePassword(String userName, String oldPassword, String newPassword, Connection c) throws SQLException {
      return this.getDefaultDBAdapter().changePassword(userName, oldPassword, newPassword, c);
   }

   @Override
   public boolean isReadOnly(Connection connection) throws Exception {
      return this.getDefaultDBAdapter().isReadOnly(connection);
   }

   @Override
   public boolean execute(PreparedStatement stmt) throws SQLException {
      WrappedPreparedStatement wps = (WrappedPreparedStatement)stmt;
      if (!MultiDSUtil.isMultiDataSourceEnabled()) {
         try {
            return this.getDefaultDBAdapter().execute(wps.getPreparedStatement(0));
         } catch (SQLException var8) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var8.getMessage(), var8.getSQLState(), var8.getErrorCode(), var8
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var8);
            throw sqle;
         }
      } else {
         boolean[] result = new boolean[3];

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               result[i] = this.dbAdapters[i].execute(wps.getPreparedStatement(i));
            } catch (SQLException var7) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var7.getMessage(), var7.getSQLState(), var7.getErrorCode(), var7
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var7);
               throw sqle;
            }
         }

         return this.compareBooleanResult(result);
      }
   }

   @Override
   public int[] executeBatch(Connection connection, String query, Collection<Object[]> args) throws SQLException {
      WrappedConnection wc = (WrappedConnection)connection;
      if (!MultiDSUtil.isMultiDataSourceEnabled()) {
         try {
            return this.getDefaultDBAdapter().executeBatch(wc.getConnection(0), query, args);
         } catch (SQLException var10) {
            SQLException sqle = new SQLException(
               PersistenceInitializer.getDatabases().get(0) + " " + var10.getMessage(), var10.getSQLState(), var10.getErrorCode(), var10
            );
            OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(0), (Throwable)var10);
            throw sqle;
         }
      } else {
         int[][] result = new int[3][];

         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            try {
               result[i] = this.dbAdapters[i].executeBatch(wc.getConnection(i), query, args);
            } catch (SQLException var9) {
               SQLException sqle = new SQLException(
                  PersistenceInitializer.getDatabases().get(i) + " " + var9.getMessage(), var9.getSQLState(), var9.getErrorCode(), var9
               );
               OUT.log(Level.SEVERE, "Exception while executing in " + PersistenceInitializer.getDatabases().get(i), (Throwable)var9);
               throw sqle;
            }
         }

         return this.checkBatchResult(result);
      }
   }

   @Override
   public PreparedStatement createPreparedStatement(Connection conn, String query, Object... args) throws SQLException {
      WrappedConnection wc = (WrappedConnection)conn;
      WrappedPreparedStatement pstmt = new WrappedPreparedStatement();
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            pstmt.addPreparedStatement(this.dbAdapters[i].createPreparedStatement(wc.getConnection(i), query, args));
         }
      } else {
         pstmt.addPreparedStatement(this.getDefaultDBAdapter().createPreparedStatement(wc.getConnection(0), query, args));
      }

      return pstmt;
   }

   @Override
   public PreparedStatement createPreparedStatement(Connection conn, int fetchsize, String query, Object... args) throws SQLException {
      WrappedConnection wc = (WrappedConnection)conn;
      WrappedPreparedStatement pstmt = new WrappedPreparedStatement();
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            pstmt.addPreparedStatement(this.dbAdapters[i].createPreparedStatement(wc.getConnection(i), fetchsize, query, args));
         }
      } else {
         pstmt.addPreparedStatement(this.getDefaultDBAdapter().createPreparedStatement(wc.getConnection(0), fetchsize, query, args));
      }

      return pstmt;
   }

   @Override
   public Statement createReadOnlyStatement(Connection conn) throws SQLException {
      return this.getReadDBAdapter().createReadOnlyStatement(conn);
   }

   @Override
   public void setValuesForPreparedStatementSelect(PreparedStatement ps, SelectQuery sq, Object[] values) throws SQLException, QueryConstructionException {
      this.getReadDBAdapter().setValuesForPreparedStatementSelect(ps, sq, values);
   }

   @Override
   public void setValuesForCriteria(PreparedStatement ps, Criteria cri, Object[] values, int[] indices) throws SQLException, QueryConstructionException {
      this.getReadDBAdapter().setValuesForCriteria(ps, cri, values, indices);
   }

   @Override
   public PreparedStatement createInsertPreparedStatement(
      TableDefinition td,
      String[] columnNames,
      List<Object[]> values,
      int numOfRows,
      InsertQueryImpl.Condition onDuplicateCondition,
      Connection conn,
      boolean hasDifferentPatternRowValues
   ) throws QueryConstructionException, SQLException {
      WrappedConnection wc = (WrappedConnection)conn;
      WrappedPreparedStatement pstmt = new WrappedPreparedStatement();
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            pstmt.addPreparedStatement(
               this.dbAdapters[i]
                  .createInsertPreparedStatement(td, columnNames, values, numOfRows, onDuplicateCondition, wc.getConnection(i), hasDifferentPatternRowValues)
            );
         }
      } else {
         pstmt.addPreparedStatement(
            this.getDefaultDBAdapter()
               .createInsertPreparedStatement(td, columnNames, values, numOfRows, onDuplicateCondition, wc.getConnection(0), hasDifferentPatternRowValues)
         );
      }

      return pstmt;
   }

   @Override
   public Statement createInsertStatement(
      String tableName, String[] columnNames, SelectQuery query, InsertQueryImpl.Condition condition, Connection conn, TableDefinition td
   ) throws QueryConstructionException, SQLException {
      WrappedConnection wc = (WrappedConnection)conn;
      WrappedStatement stmt = new WrappedStatement();
      if (MultiDSUtil.isMultiDataSourceEnabled()) {
         for (int i = 0; i < PersistenceInitializer.getDatabases().size(); i++) {
            stmt.addStatement(this.dbAdapters[i].createInsertStatement(tableName, columnNames, query, condition, wc.getConnection(i), td));
         }
      } else {
         stmt.addStatement(this.getDefaultDBAdapter().createInsertStatement(tableName, columnNames, query, condition, wc.getConnection(0), td));
      }

      return stmt;
   }
}
