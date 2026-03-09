package com.adventnet.ds.adapter.mds;

import com.adventnet.db.adapter.BackupHandler;
import com.adventnet.db.adapter.BulkInsertObject;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.DBInitializer;
import com.adventnet.db.adapter.DCAdapter;
import com.adventnet.db.adapter.RestoreHandler;
import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.adapter.SQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.DataSourceManager;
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
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MDSAdapter implements DBAdapter {
   private static final Logger LOGGER = Logger.getLogger(MDSAdapter.class.getName());
   private static final int DEFAULT_FETCH_SIZE = 200;
   private String name = null;

   public DBAdapter getDBAdapter() {
      try {
         HashMap hashMap = DBThreadLocal.get();
         String dsName = hashMap != null ? (String)hashMap.get("dsName") : "default";
         DataSourceManager.getInstance();
         DBAdapter dbAdapter = (DBAdapter)DataSourceManager.getDSAdapter(dsName);
         if (dbAdapter == null) {
            Properties dataSourceProps = PersistenceInitializer.getConfigurationProps("DataSourcePlugIn");
            String adapterType = dataSourceProps.getProperty("DefaultDSAdapter");
            Properties adapterProps = PersistenceInitializer.getConfigurationProps(adapterType);
            adapterProps.setProperty("DSName", dsName);
            dbAdapter = PersistenceInitializer.createDBAdapter(adapterProps);
            dbAdapter.initialize(adapterProps);
         }

         return dbAdapter;
      } catch (Exception var7) {
         throw new RuntimeException("Cannot able to resolve the appropriate DSAdapter for this request.");
      }
   }

   @Override
   public void cleanUp(MDSContext context) throws DataSourceException {
      this.getDBAdapter().cleanUp(context);
   }

   @Override
   public void connectTo(Connection connection, String dbName) throws SQLException {
      this.getDBAdapter().connectTo(connection, dbName);
   }

   @Override
   public Connection createConnection(String url, String userName, String password, String driver) throws SQLException, ClassNotFoundException {
      return this.getDBAdapter().createConnection(url, userName, password, driver);
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String passWord) throws SQLException {
      this.getDBAdapter().createDB(connection, dbName, userName, passWord);
   }

   @Override
   public void createTable(Statement stmt, TableDefinition tabDefn, List relatedTables) throws SQLException {
      this.getDBAdapter().createTable(stmt, tabDefn, relatedTables);
   }

   @Override
   public void createTable(Statement stmt, TableDefinition tabDefn, String createTableOptions, List relatedTables) throws SQLException {
      this.getDBAdapter().createTable(stmt, tabDefn, createTableOptions, relatedTables);
   }

   @Override
   public void createTable(Statement stmt, String createSQL, List relatedTables) throws SQLException {
      this.getDBAdapter().createTable(stmt, createSQL, relatedTables);
   }

   @Override
   public void createTables(Statement stmt, String schemaName, List tabDefn, List tablesPresent) throws SQLException {
      this.getDBAdapter().createTables(stmt, schemaName, tabDefn, tablesPresent);
   }

   @Override
   public void dropTable(Statement stmt, String tableName, boolean cascade, List relatedTables) throws SQLException {
      this.getDBAdapter().dropTable(stmt, tableName, cascade, relatedTables);
   }

   @Override
   public boolean execute(Statement stmt, String sql) throws SQLException {
      return this.getDBAdapter().execute(stmt, sql);
   }

   @Override
   public ResultSetAdapter executeQuery(PreparedStatement pstmt) throws SQLException {
      return this.getDBAdapter().executeQuery(pstmt);
   }

   @Override
   public DataSet executeQuery(MDSContext context, Query query) throws DataSourceException {
      return this.getDBAdapter().executeQuery(context, query);
   }

   @Override
   public ResultSetAdapter executeQuery(Statement stmt, String sql) throws SQLException {
      return this.getDBAdapter().executeQuery(stmt, sql);
   }

   @Override
   public int executeUpdate(PreparedStatement pstmt) throws SQLException {
      return this.getDBAdapter().executeUpdate(pstmt);
   }

   @Override
   public int executeUpdate(Statement stmt, String sql) throws SQLException {
      return this.getDBAdapter().executeUpdate(stmt, sql);
   }

   @Override
   public SQLGenerator getSQLGenerator() {
      return this.getDBAdapter().getSQLGenerator();
   }

   @Override
   public List getTables(Connection con) throws SQLException {
      return this.getDBAdapter().getTables(con);
   }

   @Override
   public void initForExecution(MDSContext context) throws DataSourceException {
      this.getDBAdapter().initForExecution(context);
   }

   @Override
   public void initialize(Properties props) {
   }

   @Override
   public String getName() {
      return this.name;
   }

   @Override
   public void setSQLGenerator(SQLGenerator sqlGen) {
      this.getDBAdapter().setSQLGenerator(sqlGen);
   }

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, int sqlType, Object value) throws SQLException {
      this.getDBAdapter().setValue(ps, columnIndex, sqlType, value);
   }

   @Override
   public List getTables(Connection con, String schemaName) throws SQLException {
      return this.getDBAdapter().getTables(con, schemaName);
   }

   @Override
   public String getDefaultDB(Connection connection) throws SQLException {
      return this.getDBAdapter().getDefaultDB(connection);
   }

   @Override
   public String getDBName(Connection connection) throws SQLException {
      HashMap hashMap = DBThreadLocal.get();
      return hashMap != null
         ? ((String)hashMap.get("dbName") != null ? (String)hashMap.get("dbName") : this.getDefaultDB(connection))
         : this.getDBAdapter().getDBName(connection);
   }

   @Override
   public void alterTable(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      this.getDBAdapter().alterTable(connection, alterTableQuery);
   }

   @Override
   public void dropAllTables(Connection connection, boolean onlyProductTables) throws SQLException, MetaDataException {
      this.getDBAdapter().dropAllTables(connection, onlyProductTables);
   }

   @Override
   public void setUpDB(String connectionURL, String userName, String password) throws IOException {
      this.getDBAdapter().setUpDB(connectionURL, userName, password);
   }

   @Override
   public void shutDownDB(String connectionURL, String userName, String password) throws IOException, ConnectException {
      this.getDBAdapter().shutDownDB(connectionURL, userName, password);
   }

   @Override
   public boolean createDB(String connectionURL, String userName, String password) throws IOException {
      return this.getDBAdapter().createDB(connectionURL, userName, password);
   }

   @Override
   public boolean validateVersion(Connection con) {
      return this.getDBAdapter().validateVersion(con);
   }

   @Override
   public void checkDBStatus(String url) {
   }

   @Override
   public void prepareDatabase(Connection conn) throws DataBaseException {
      this.getDBAdapter().prepareDatabase(conn);
   }

   @Override
   public boolean abortBackup() throws Exception {
      return this.getDBAdapter().abortBackup();
   }

   @Override
   public Properties getDBProps() {
      return this.getDBAdapter().getDBProps();
   }

   @Override
   public boolean isActive(Connection c) {
      return this.getDBAdapter().isActive(c);
   }

   @Override
   public boolean setPassword(String userName, String currentPassword, Connection c) throws Exception {
      return this.getDBAdapter().setPassword(userName, currentPassword, c);
   }

   @Override
   public List getShutDownStrings() {
      return this.getDBAdapter().getShutDownStrings();
   }

   @Override
   public void handlePreExecute(Connection conn, List<String> tableNames, List<String> columns) throws Exception {
      this.getDBAdapter().handlePreExecute(conn, tableNames, columns);
   }

   @Override
   public void handlePostExecute(Connection conn, List<String> tableNames, List<String> columns) throws Exception {
      this.getDBAdapter().handlePostExecute(conn, tableNames, columns);
   }

   @Override
   public void migrateScharDatatype(List<ColumnDefinition> columnDefinitions) throws SQLException {
      this.getDBAdapter().migrateScharDatatype(columnDefinitions);
   }

   @Override
   public boolean isTablePresentInDB(Connection c, String schemaName, String tableName) throws SQLException {
      return this.getDBAdapter().isTablePresentInDB(c, schemaName, tableName);
   }

   @Override
   public List<AlterTableQuery> getAlterQueryForCopyAllConstraints(CreateTableLike cloneTableDetails, boolean copyOnlyFK) throws Exception {
      return this.getDBAdapter().getAlterQueryForCopyAllConstraints(cloneTableDetails, copyOnlyFK);
   }

   @Override
   public List<AlterTableQuery> getATQForRemoveAllConstraints(ArchiveTable table) throws Exception {
      return this.getDBAdapter().getATQForRemoveAllConstraints(table);
   }

   @Override
   public int fileBackup(String backupDir, String backupFileName, List<String> directoriesToBeArchived, String versionHandlerName, Properties prefProps) throws Exception {
      return this.getDBAdapter().fileBackup(backupDir, backupFileName, directoriesToBeArchived, versionHandlerName, prefProps);
   }

   @Override
   public String getIdentifiersFileName() {
      return this.getDBAdapter().getIdentifiersFileName();
   }

   @Override
   public SQLException handleSQLException(SQLException sqle, Connection connection, boolean isWrite) throws SQLException {
      return this.getDBAdapter().handleSQLException(sqle, connection, isWrite);
   }

   @Override
   public boolean startDB(String connectionURL, String userName, String password) throws Exception {
      return this.getDBAdapter().startDB(connectionURL, userName, password);
   }

   @Override
   public void stopDB(String connectionURL, String userName, String password) throws Exception {
      this.getDBAdapter().stopDB(connectionURL, userName, password);
   }

   @Override
   public boolean isColumnModified(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, List<String> changedAttributes) {
      return this.getDBAdapter().isColumnModified(oldColumnDefinition, newColumnDefinition, changedAttributes);
   }

   @Override
   public boolean isIndexModified(IndexDefinition oldIndexDefinition, IndexDefinition newIndexDefinition, List<String> changedAttributes) {
      return this.getDBAdapter().isIndexModified(oldIndexDefinition, newIndexDefinition, changedAttributes);
   }

   @Override
   public Map splitConnectionURL(String databaseURL) {
      return this.getDBAdapter().splitConnectionURL(databaseURL);
   }

   @Override
   public long getApproxRowCount(String tableName, DatabaseMetaData metaData) throws SQLException {
      return this.getDBAdapter().getApproxRowCount(tableName, metaData);
   }

   @Override
   public boolean isMaxLengthComparable(String dataType) {
      return this.getDBAdapter().isMaxLengthComparable(dataType);
   }

   @Override
   public String getPKNameOfTheTable(String tableName, DatabaseMetaData metaData) throws SQLException {
      return this.getDBAdapter().getPKNameOfTheTable(tableName, metaData);
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String password, boolean ignoreIfExists) throws SQLException {
      this.getDBAdapter().createDB(connection, dbName, userName, password, ignoreIfExists);
   }

   @Override
   public Statement createStatement(Connection conn, int fetchsize) throws SQLException {
      return this.getDBAdapter().createStatement(conn, fetchsize);
   }

   @Override
   public Statement createStatement(Connection conn) throws SQLException {
      return this.getDBAdapter().createStatement(conn);
   }

   @Override
   public String getTableName(String schemaString) {
      return this.getDBAdapter().getTableName(schemaString);
   }

   @Override
   public void loadFunctionTemplates() throws Exception {
      this.getDBAdapter().loadFunctionTemplates();
   }

   @Override
   public boolean isTableNotFoundException(SQLException sqle) {
      return this.getDBAdapter().isTableNotFoundException(sqle);
   }

   @Override
   public int[] executeBatch(Statement stmt) throws SQLException {
      return this.getDBAdapter().executeBatch(stmt);
   }

   @Override
   public int[] executeBatch(PreparedStatement prstmt) throws SQLException {
      return this.getDBAdapter().executeBatch(prstmt);
   }

   @Override
   public void addBatch(Object[] rowLvlByteValues, BulkLoad bulk) throws IOException, SQLException {
      this.getDBAdapter().addBatch(rowLvlByteValues, bulk);
   }

   @Override
   public void execBulk(BulkLoad bulk) throws SQLException, IOException, MetaDataException {
      this.getDBAdapter().execBulk(bulk);
   }

   @Override
   public BulkInsertObject createBulkInsertObject(BulkLoad bulk) throws IOException, SQLException, QueryConstructionException, MetaDataException {
      return this.getDBAdapter().createBulkInsertObject(bulk);
   }

   @Override
   public void closeBulkInsertObject(BulkLoad bulk) throws SQLException, IOException {
      this.getDBAdapter().closeBulkInsertObject(bulk);
   }

   @Override
   public ExecutorService getBulkThreadExecutor() {
      return this.getDBAdapter().getBulkThreadExecutor();
   }

   @Override
   public BackupHandler getBackupHandler() {
      LOGGER.log(Level.SEVERE, "Backup not supported for MDS");
      return null;
   }

   @Override
   public List<String> getAllDatabaseNames(Connection c) {
      return this.getDBAdapter().getAllDatabaseNames(c);
   }

   @Override
   public RestoreHandler getRestoreHandler() {
      LOGGER.log(Level.SEVERE, "Restore not supported for MDS");
      return null;
   }

   @Override
   public DBInitializer getDBInitializer() {
      return this.getDBAdapter().getDBInitializer();
   }

   @Override
   public boolean isBundledDB() {
      return this.getDBAdapter().isBundledDB();
   }

   @Override
   public ResultSet getFKMetaData(Connection connection, String tableName) throws SQLException {
      return this.getDBAdapter().getFKMetaData(connection, tableName);
   }

   @Override
   public List<String> getColumnNamesFromDB(String tableName, String columnPattern, DatabaseMetaData metaData) throws SQLException {
      return this.getDBAdapter().getColumnNamesFromDB(tableName, columnPattern, metaData);
   }

   @Override
   public String getDBSpecificExceptionSorterName() {
      return this.getDBAdapter().getDBSpecificExceptionSorterName();
   }

   @Override
   public PreparedStatement createInsertStatement(String tableName, Connection conn) throws SQLException, MetaDataException, QueryConstructionException {
      return this.getDBAdapter().createInsertStatement(tableName, conn);
   }

   @Override
   public PreparedStatement createUpdateStatement(String tableName, int[] changedIndexes, List<Object> rowValues, Connection conn) throws SQLException, MetaDataException, QueryConstructionException {
      return this.getDBAdapter().createUpdateStatement(tableName, changedIndexes, rowValues, conn);
   }

   @Override
   public PreparedStatement createUpdateStatement(UpdateQuery query, Connection conn) throws SQLException, MetaDataException, QueryConstructionException {
      return this.getDBAdapter().createUpdateStatement(query, conn);
   }

   @Override
   public boolean executeDelete(String tableName, Criteria cri, Connection conn) throws SQLException, QueryConstructionException {
      return this.getDBAdapter().executeDelete(tableName, cri, conn);
   }

   @Override
   public boolean hasPermissionForBackup(Connection conn) throws Exception {
      return this.getDBAdapter().hasPermissionForBackup(conn);
   }

   @Override
   public boolean hasPermissionForRestore(Connection conn) throws Exception {
      return this.getDBAdapter().hasPermissionForRestore(conn);
   }

   @Override
   public long getSizeOfDB(Connection conn) {
      return this.getDBAdapter().getSizeOfDB(conn);
   }

   @Override
   public String getDBSystemProperty(Connection conn, String property) throws SQLException, QueryConstructionException {
      return this.getDBAdapter().getDBSystemProperty(conn, property);
   }

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, Map<String, Integer> sqlTypes, Map<String, Object> value, String dcType) throws SQLException {
      this.getDBAdapter().setValue(ps, columnIndex, sqlTypes, value, dcType);
   }

   @Override
   public void logDatabaseDetails() {
      this.getDBAdapter().logDatabaseDetails();
   }

   @Override
   public List<String> getPKColumnNameOfTheTable(String tableName, DatabaseMetaData metaData) throws SQLException {
      return this.getDBAdapter().getPKColumnNameOfTheTable(tableName, metaData);
   }

   @Override
   public long getTotalRowCount(Connection connection, String tableName) throws SQLException {
      return this.getDBAdapter().getTotalRowCount(connection, tableName);
   }

   @Override
   public void truncateTable(Statement stmt, String tableName) throws SQLException {
      this.getDBAdapter().truncateTable(stmt, tableName);
   }

   @Override
   public String getDBType() {
      return this.getDBAdapter().getDBType();
   }

   @Override
   public DCAdapter getDCAdapterForTable(String tableName) {
      return this.getDBAdapter().getDCAdapterForTable(tableName);
   }

   @Override
   public DCAdapter getDCAdapter(String dcType) {
      return this.getDBAdapter().getDCAdapter(dcType);
   }

   @Override
   public SQLModifier getSQLModifier() {
      return this.getDBAdapter().getSQLModifier();
   }

   @Override
   public List<String> getTableNamesLike(Connection c, String schemaName, String tableNamePattern) throws SQLException {
      return this.getDBAdapter().getTableNamesLike(c, schemaName, tableNamePattern);
   }

   @Override
   public List<String> getColumnNames(Connection c, String schemaName, String tableName) throws SQLException {
      return this.getDBAdapter().getColumnNames(c, schemaName, tableName);
   }

   @Override
   public String getDBSpecificAbortHandlerName() {
      return this.getDBAdapter().getDBSpecificAbortHandlerName();
   }

   @Override
   public int[] executeBatch(Connection connection, String query, Collection<Object[]> args) throws SQLException {
      return this.getDBAdapter().executeBatch(connection, query, args);
   }

   @Override
   public boolean execute(PreparedStatement stmt) throws SQLException {
      return this.getDBAdapter().execute(stmt);
   }

   @Override
   public PreparedStatement createPreparedStatement(Connection conn, String query, Object... args) throws SQLException {
      return this.getDBAdapter().createPreparedStatement(conn, query, args);
   }

   @Override
   public PreparedStatement createPreparedStatement(Connection conn, int fetchsize, String query, Object... args) throws SQLException {
      return this.getDBAdapter().createPreparedStatement(conn, fetchsize, query, args);
   }

   @Override
   public boolean changePassword(String userName, String oldPassword, String newPassword, Connection c) throws SQLException {
      return this.getDBAdapter().changePassword(userName, oldPassword, newPassword, c);
   }

   @Override
   public boolean isReadOnly(Connection connection) throws Exception {
      return this.getDBAdapter().isReadOnly(connection);
   }

   @Override
   public Statement createReadOnlyStatement(Connection conn) throws SQLException {
      return this.getDBAdapter().createReadOnlyStatement(conn);
   }

   @Override
   public void setValuesForPreparedStatementSelect(PreparedStatement ps, SelectQuery sq, Object[] values) throws SQLException, QueryConstructionException {
      this.getDBAdapter().setValuesForPreparedStatementSelect(ps, sq, values);
   }

   @Override
   public void setValuesForCriteria(PreparedStatement ps, Criteria cri, Object[] values, int[] indices) throws SQLException, QueryConstructionException {
      this.getDBAdapter().setValuesForCriteria(ps, cri, values, indices);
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
      return this.getDBAdapter().createInsertPreparedStatement(td, columnNames, values, numOfRows, onDuplicateCondition, conn, hasDifferentPatternRowValues);
   }

   @Override
   public Statement createInsertStatement(
      String tableName, String[] columnNames, SelectQuery query, InsertQueryImpl.Condition condition, Connection conn, TableDefinition td
   ) throws QueryConstructionException, SQLException {
      return this.getDBAdapter().createInsertStatement(tableName, columnNames, query, condition, conn, td);
   }
}
