package com.adventnet.db.adapter;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.archive.TableArchiverUtil;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.persistence.metadata.util.TemplateMetaHandler;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.adapter.DataSourceException;
import com.adventnet.ds.adapter.MDSContext;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.BulkLoadStatementGenerator;
import com.adventnet.ds.query.CaseExpression;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CreateTableLike;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.ErrorCodes;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.util.DCManager;
import com.zoho.framework.io.DataBufferStream;
import com.zoho.framework.utils.archive.ZipUtils;
import com.zoho.mickey.api.DataTypeUtil;
import com.zoho.mickey.db.SQLModifier;
import com.zoho.mickey.exception.DataBaseException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class Jdbc20DBAdapter implements DBAdapter {
   private static final Logger OUT = Logger.getLogger(Jdbc20DBAdapter.class.getName());
   private static final int DEFAULT_FETCH_SIZE = 200;
   protected SQLGenerator sqlGen = null;
   protected DataSource datasource = null;
   protected String CONNECTION_KEY = "db_connection";
   boolean checkForDBAlive = false;
   protected boolean isDBMigration = false;
   protected boolean isDBMigDestDB = false;
   protected Boolean isBundledDB = null;
   List shutDownStrings = null;
   protected static boolean isAutoQuoteEnabled = false;
   protected Properties dbProps = null;
   protected BackupHandler backupHandler = null;
   protected static final String SERVER_HOME = AppResources.SERVER_HOME;
   protected RestoreHandler restoreHandler = null;
   private Map<String, DCAdapter> dcTypeVsAdapter = null;
   protected Map<String, HashSet<String>> convertibleDataTypes = new HashMap<>();
   private Class<?> resultSetAdapterClass = null;
   private SQLModifier sqlModifier = null;
   private String name = null;
   private ExecutorService bulkExecutorThreadPool = null;
   protected boolean readOnlyMode = Boolean.getBoolean("app.readonly.mode");
   private static final int BUFFER = 2048;

   protected void initializeConvertibleDataTypes() {
      HashSet<String> set = new HashSet<>();
      set.add("TINYINT");
      set.add("INTEGER");
      set.add("CHAR");
      set.add("NCHAR");
      set.add("SCHAR");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("BOOLEAN", set);
      set = new HashSet<>();
      set.add("INTEGER");
      set.add("BIGINT");
      set.add("FLOAT");
      set.add("DOUBLE");
      set.add("DECIMAL");
      set.add("CHAR");
      set.add("NCHAR");
      set.add("SCHAR");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("TINYINT", set);
      set = new HashSet<>();
      set.add("BIGINT");
      set.add("FLOAT");
      set.add("DOUBLE");
      set.add("DECIMAL");
      set.add("CHAR");
      set.add("NCHAR");
      set.add("SCHAR");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("INTEGER", set);
      set = new HashSet<>();
      set.add("DOUBLE");
      set.add("CHAR");
      set.add("NCHAR");
      set.add("SCHAR");
      set.add("DATETIME");
      set.add("TIMESTAMP");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("BIGINT", set);
      set = new HashSet<>();
      set.add("DOUBLE");
      set.add("CHAR");
      set.add("NCHAR");
      set.add("SCHAR");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("FLOAT", set);
      set = new HashSet<>();
      set.add("CHAR");
      set.add("NCHAR");
      set.add("SCHAR");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("DOUBLE", set);
      set = new HashSet<>();
      set.add("CHAR");
      set.add("NCHAR");
      set.add("SCHAR");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("DECIMAL", set);
      set = new HashSet<>();
      set.add("NCHAR");
      set.add("SCHAR");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("CHAR", set);
      set = new HashSet<>();
      set.add("CHAR");
      set.add("SCHAR");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("NCHAR", set);
      set = new HashSet<>();
      set.add("CHAR");
      set.add("NCHAR");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("SCHAR", set);
      set = new HashSet<>();
      set.add("DATETIME");
      set.add("TIMESTAMP");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("DATE", set);
      set = new HashSet<>();
      set.add("BIGINT");
      set.add("TIMESTAMP");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("DATETIME", set);
      set = new HashSet<>();
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("TIME", set);
      set = new HashSet<>();
      set.add("BIGINT");
      set.add("DATETIME");
      set.add("BLOB");
      set.add("SBLOB");
      this.convertibleDataTypes.put("TIMESTAMP", set);
      set = new HashSet<>();
      set.add("SBLOB");
      this.convertibleDataTypes.put("BLOB", set);
      set = new HashSet<>();
      set.add("BLOB");
      this.convertibleDataTypes.put("SBLOB", set);
   }

   public Jdbc20DBAdapter() {
   }

   public Jdbc20DBAdapter(SQLGenerator sqlGen) {
      this.sqlGen = sqlGen;
   }

   @Override
   public void initialize(Properties props) {
      if (null == this.bulkExecutorThreadPool) {
         this.bulkExecutorThreadPool = Executors.newCachedThreadPool();
      }

      if (System.getProperty("db.home") == null || System.getProperty("db.home").equals("")) {
         this.setDefaultDBHome();
      }

      try {
         this.dbProps = props;
         this.initDCAdapters();
         this.initializeConvertibleDataTypes();
         this.name = props.getProperty("DSName");
         if (this.sqlGen == null) {
            String sqlGenClass = props.getProperty("SQLGeneratorName");
            this.sqlGen = (SQLGenerator)Thread.currentThread().getContextClassLoader().loadClass(sqlGenClass).newInstance();
            this.sqlGen.initDCSQLGenerators();
         }

         if (this.sqlModifier == null) {
            String sqlModifierName = props.getProperty("sqlmodifier") != null ? props.getProperty("sqlmodifier") : this.getDBSpecificSQLModifierName();
            this.sqlModifier = (SQLModifier)Thread.currentThread().getContextClassLoader().loadClass(sqlModifierName).newInstance();
         } else {
            OUT.log(Level.WARNING, "SQLModifier has been already initialized for this JVM.");
         }

         ((Ansi92SQLGenerator)this.sqlGen).initializeSQLModifier(this.sqlModifier);
         ((Ansi92SQLGenerator)this.sqlGen).zeroValues.add("0000-00-00");
         ((Ansi92SQLGenerator)this.sqlGen).zeroValues.add("00:00:00");
         ((Ansi92SQLGenerator)this.sqlGen).zeroValues.add("0000-00-00 00:00:00");
         this.loadFunctionTemplates();
         this.CONNECTION_KEY = this.CONNECTION_KEY + this.name;
         this.isDBMigration = Boolean.valueOf(props.getProperty("db.migration", "false"));
         this.isDBMigDestDB = Boolean.valueOf(props.getProperty("db.migration.dest", "false"));
         OUT.info("isDBMigration running :: " + this.isDBMigration);
         OUT.info("isDBMigration dest DB :: " + this.isDBMigDestDB);
      } catch (Exception var4) {
         var4.printStackTrace();
         OUT.log(Level.SEVERE, "Error while trying to instantiate SQLGenerator :: {0}", (Throwable)var4);
      }

      try {
         if (this.name != null) {
            this.datasource = DataSourceManager.getDataSource(this.name);
         }

         this.CONNECTION_KEY = this.CONNECTION_KEY + this.name;
         this.resultSetAdapterClass = Thread.currentThread().getContextClassLoader().loadClass("com.adventnet.db.adapter.ResultSetAdapter");
      } catch (Exception var3) {
         OUT.log(Level.SEVERE, "Exception occured while initializing datasource.");
         OUT.log(Level.FINE, "{0}", (Throwable)var3);
      }
   }

   @Override
   public ExecutorService getBulkThreadExecutor() {
      return this.bulkExecutorThreadPool;
   }

   protected void setDefaultDBHome() {
   }

   @Override
   public String getName() {
      return this.name;
   }

   @Override
   public Connection createConnection(String url, String userName, String password, String driver) throws SQLException, ClassNotFoundException {
      Thread.currentThread().getContextClassLoader().loadClass(driver);
      Connection conn = DriverManager.getConnection(url, userName, password);
      StringBuilder buff = new StringBuilder();
      buff.append("Connection created ").append("\n\tURL : ").append(url).append("\n\tUSERNAME : ").append(userName).append("\n\tDRIVER : ").append(driver);
      OUT.log(Level.FINE, buff.toString());
      return conn;
   }

   @Override
   public ResultSetAdapter executeQuery(Statement stmt, String sql) throws SQLException {
      try {
         ResultSet rs = stmt.executeQuery(sql);
         OUT.log(Level.FINE, "DBAdapter.executeQuery(Statement,String): Query executed is :\n{0}", sql);
         return this.getResultSetAdapter(rs);
      } catch (SQLException var4) {
         OUT.log(Level.FINE, "DBAdapter.executeQuery(Statement,String): Exception while executing Query :\n{0}", sql);
         OUT.log(Level.FINE, "", (Throwable)var4);
         SQLException sqle = this.handleSQLException(var4, stmt.getConnection(), false);
         if (Objects.nonNull(sqle)) {
            throw sqle;
         } else {
            return null;
         }
      }
   }

   @Override
   public ResultSetAdapter executeQuery(PreparedStatement pstmt) throws SQLException {
      try {
         ResultSet rs = pstmt.executeQuery();
         OUT.log(Level.FINE, "DBAdapter.executeQuery(PreparedStatement): PreparedStatement executed  : {0}", pstmt.toString());
         return this.getResultSetAdapter(rs);
      } catch (SQLException var3) {
         OUT.log(Level.FINE, "DBAdapter.executeQuery(PreparedStatement): Exception while executing PreparedStatement:{0} ", pstmt.toString());
         OUT.log(Level.FINE, "", (Throwable)var3);
         SQLException sqle = this.handleSQLException(var3, pstmt.getConnection(), false);
         if (Objects.nonNull(sqle)) {
            throw sqle;
         } else {
            return null;
         }
      }
   }

   @Override
   public int executeUpdate(Statement stmt, String sql) throws SQLException {
      try {
         int updateCount = stmt.executeUpdate(sql);
         OUT.log(Level.FINE, "DBAdapter.executeUpdate(): Query executed is :{0}", sql);
         return updateCount;
      } catch (SQLException var4) {
         OUT.log(Level.FINE, "DBAdapter.executeUpdate(): Exception while executing Query :{0} ", sql);
         OUT.log(Level.FINE, "", (Throwable)var4);
         SQLException sqle = this.handleSQLException(var4, stmt.getConnection(), true);
         if (Objects.nonNull(sqle)) {
            throw sqle;
         } else {
            return 0;
         }
      }
   }

   @Override
   public int executeUpdate(PreparedStatement pstmt) throws SQLException {
      try {
         int updateCount = pstmt.executeUpdate();
         OUT.log(Level.FINE, "DBAdapter.executeUpdate(PreparedStatement): PreparedStatement executed  :{0}", pstmt);
         return updateCount;
      } catch (SQLException var3) {
         OUT.log(Level.FINE, "Exception while executing PreparedStatement: {0}", new Object[]{pstmt});
         OUT.log(Level.FINE, "", (Throwable)var3);
         SQLException sqle = this.handleSQLException(var3, pstmt.getConnection(), true);
         if (Objects.nonNull(sqle)) {
            throw sqle;
         } else {
            return 0;
         }
      }
   }

   @Override
   public boolean execute(Statement stmt, String sql) throws SQLException {
      boolean executed = false;

      try {
         executed = stmt.execute(sql);
         OUT.log(Level.FINE, "DBAdapter.execute(Statement,String): Query executed is :\n{0}", sql);
         return executed;
      } catch (SQLException var5) {
         OUT.log(Level.FINE, "DBAdapter.execute(Statement,String): Exception while executing Query :\n{0}", new Object[]{sql});
         OUT.log(Level.FINE, "", (Throwable)var5);
         SQLException sqle = this.handleSQLException(var5, stmt.getConnection(), true);
         if (Objects.nonNull(sqle)) {
            throw sqle;
         } else {
            return false;
         }
      }
   }

   /** @deprecated */
   @Override
   public List getTables(Connection con) throws SQLException {
      return this.getTables(con, this.getCurrentSchema(con));
   }

   protected String getCurrentSchema(Connection conn) throws SQLException {
      String schemaQuery = this.sqlGen.getSchemaQuery();
      if (schemaQuery != null) {
         Statement statement = null;
         ResultSet rs = null;

         String var6;
         try {
            String schemaName = null;
            statement = conn.createStatement();
            rs = statement.executeQuery(schemaQuery);
            if (rs.next()) {
               schemaName = rs.getString(1);
            }

            OUT.info("Current schema name :: " + schemaName);
            var6 = schemaName;
         } finally {
            if (rs != null) {
               rs.close();
            }

            if (statement != null) {
               statement.close();
            }
         }

         return var6;
      } else {
         return null;
      }
   }

   @Override
   public List getTables(Connection con, String schemaName) throws SQLException {
      List<String> tableList = new ArrayList<>();
      DatabaseMetaData metaData = con.getMetaData();
      ResultSet rs = null;

      Object var6;
      try {
         if (!PersistenceInitializer.onSAS()) {
            rs = this.getTablesFromDB(metaData, this.getDBName(con), schemaName);
         } else {
            rs = this.getTablesFromDB(metaData, schemaName);
         }

         while (rs.next()) {
            tableList.add(rs.getString("TABLE_NAME"));
         }

         var6 = tableList;
      } finally {
         if (rs != null) {
            rs.close();
         }
      }

      return (List)var6;
   }

   @Override
   public List<String> getTableNamesLike(Connection con, String schemaName, String tableNameLike) throws SQLException {
      List<String> tableList = new ArrayList<>();
      DatabaseMetaData metaData = con.getMetaData();
      ResultSet rs = null;

      try {
         rs = this.getTablesFromDB(metaData, null, schemaName, tableNameLike);

         while (rs.next()) {
            tableList.add(rs.getString("TABLE_NAME"));
         }
      } finally {
         if (rs != null) {
            rs.close();
         }
      }

      return tableList;
   }

   @Override
   public List<String> getColumnNames(Connection con, String schemaName, String tableName) throws SQLException {
      List<String> tableList = new ArrayList<>();
      DatabaseMetaData metaData = con.getMetaData();
      ResultSet rs = null;

      try {
         rs = this.getColumnNamesFromDB(metaData, schemaName, tableName);

         while (rs.next()) {
            tableList.add(rs.getString("COLUMN_NAME"));
         }
      } finally {
         if (rs != null) {
            rs.close();
         }
      }

      return tableList;
   }

   @Override
   public void dropTable(Statement stmt, String tableName, boolean cascade, List relatedTable) throws SQLException {
      throw new UnsupportedOperationException("Jdbc20DBAdapter: Dropping table not supported.");
   }

   @Override
   public void truncateTable(Statement stmt, String tableName) throws SQLException {
      try {
         String truncateSQL = this.sqlGen.getSQLForTruncate(tableName);
         this.execute(stmt, truncateSQL);
      } catch (QueryConstructionException var4) {
         throw new SQLException(var4.getMessage());
      }
   }

   @Override
   public void setSQLGenerator(SQLGenerator sqlGen) {
      this.sqlGen = sqlGen;
      this.sqlGen.initDCSQLGenerators();
   }

   @Override
   public SQLGenerator getSQLGenerator() {
      return this.sqlGen;
   }

   @Override
   public void createTable(Statement stmt, String createSQL, List relatedTables) throws SQLException {
      this.execute(stmt, createSQL);
   }

   @Override
   public void createTables(Statement stmt, String schemaName, List tableDefnList, List tablesPresent) throws SQLException {
      int size = tableDefnList.size();

      for (int i = 0; i < size; i++) {
         TableDefinition tDef = (TableDefinition)tableDefnList.get(i);
         String tableName = tDef.getTableName();
         if (this.isTablePresentInDB(stmt.getConnection(), schemaName, tableName)) {
            OUT.log(Level.FINE, "Table {0} already exists", tableName);
         } else if (tDef.isTemplate()) {
            OUT.log(Level.INFO, "Table {0} is a template-table. Ignoring it", tableName);
         } else {
            try {
               this.createTable(stmt, tDef, null);
            } catch (SQLException var10) {
               OUT.log(Level.SEVERE, "Exception while creating the table [{0}]", tableName);
               throw var10;
            }
         }
      }
   }

   @Override
   public boolean isTablePresentInDB(Connection c, String schemaName, String tableName) throws SQLException {
      boolean isExist = this.isTableExists(c, schemaName, tableName);
      return !isExist ? this.isTableExists(c, schemaName, tableName.toLowerCase(Locale.ENGLISH)) : isExist;
   }

   public boolean isTableExists(Connection c, String schemaName, String tableName) throws SQLException {
      ResultSet tableSet = null;
      boolean isExist = false;
      DatabaseMetaData metaData = c.getMetaData();

      try {
         tableSet = metaData.getTables(null, PersistenceInitializer.onSAS() ? schemaName : null, tableName, new String[]{"TABLE"});
         isExist = tableSet.next();
         OUT.log(Level.FINE, "is table [{0}] already exists {1}", new Object[]{tableName, isExist});
      } finally {
         if (tableSet != null) {
            tableSet.close();
         }
      }

      return isExist;
   }

   protected int getBatchFailureIndex(BatchUpdateException bue) {
      int[] updateCounts = bue.getUpdateCounts();
      if (updateCounts != null) {
         int length = updateCounts.length;

         for (int j = 0; j < length; j++) {
            if (updateCounts[j] == -3) {
               return j;
            }
         }
      }

      return -1;
   }

   @Override
   public void createTable(Statement stmt, TableDefinition tabDefn, List relatedTables) throws SQLException {
      this.createTable(stmt, tabDefn, null, relatedTables);
   }

   @Override
   public void createTable(Statement stmt, TableDefinition tabDefn, String createTableOptions, List relatedTables) throws SQLException {
      if (!tabDefn.creatable()) {
         OUT.log(Level.INFO, "Not creating the table :: [{0}], since it is specified as CREATETABLE false.", tabDefn.getTableName());
      } else {
         try {
            String createSQL = this.sqlGen.getSQLForCreateTable(tabDefn, createTableOptions);
            this.createTable(stmt, createSQL, relatedTables);
         } catch (QueryConstructionException var6) {
            throw new SQLException(var6.getMessage());
         }
      }
   }

   protected void createIndex(Statement stmt, TableDefinition tDef) throws SQLException {
      try {
         String tableName = tDef.getTableName();
         List indexes = tDef.getIndexes();
         if (indexes != null) {
            int indSize = indexes.size();

            for (int j = 0; j < indSize; j++) {
               IndexDefinition id = (IndexDefinition)indexes.get(j);
               if (!tDef.isUnique(id.getColumns())) {
                  String indexSQL = this.sqlGen.getSQLForIndex(tDef.getTableName(), id);
                  OUT.log(Level.FINER, "Index SQL for table {0} and index {1} is {2}", new Object[]{tableName, id.getName(), indexSQL});
                  stmt.executeUpdate(indexSQL);
               }
            }
         }
      } catch (QueryConstructionException var9) {
         throw new SQLException(var9.getMessage());
      }
   }

   /** @deprecated */
   protected ResultSet getTablesFromDB(DatabaseMetaData metaData) throws SQLException {
      return this.getTablesFromDB(metaData, metaData.getUserName());
   }

   protected ResultSet getTablesFromDB(DatabaseMetaData metaData, String schemaName) throws SQLException {
      return this.getTablesFromDB(metaData, null, schemaName);
   }

   protected ResultSet getTablesFromDB(DatabaseMetaData metaData, String catalog, String schamePattern) throws SQLException {
      return this.getTablesFromDB(metaData, catalog, schamePattern, null);
   }

   protected ResultSet getTablesFromDB(DatabaseMetaData metaData, String catalog, String schamePattern, String tableName) throws SQLException {
      if (tableName == null) {
         tableName = "%";
      } else {
         tableName = tableName + "%";
      }

      return metaData.getTables(PersistenceInitializer.onSAS() ? null : catalog, schamePattern, tableName, new String[]{"TABLE"});
   }

   protected ResultSetAdapter getResultSetAdapter(ResultSet rs) throws SQLException {
      ResultSetAdapter ra = null;

      try {
         return (ResultSetAdapter)this.resultSetAdapterClass.getConstructor(ResultSet.class).newInstance(rs);
      } catch (NoSuchMethodException var4) {
         var4.printStackTrace();
         throw new SQLException("Error while getting constructor for class: " + this.resultSetAdapterClass, var4);
      } catch (InstantiationException | IllegalAccessException | InvocationTargetException var5) {
         var5.printStackTrace();
         throw new SQLException("Error while getting instance of class: " + this.resultSetAdapterClass, var5);
      }
   }

   @Override
   public void initForExecution(MDSContext context) throws DataSourceException {
      if (context == null) {
         throw new DataSourceException("Context passed for initForExecution is NULL");
      } else {
         Connection con = null;

         try {
            con = this.datasource.getConnection();
         } catch (SQLException var4) {
            throw new DataSourceException(var4.getMessage(), var4);
         }

         context.add(this.CONNECTION_KEY, con);
      }
   }

   @Override
   public void cleanUp(MDSContext context) throws DataSourceException {
      OUT.log(Level.FINER, " MDSContext [{0}] :{1}", new Object[]{this.CONNECTION_KEY, context});
      if (context == null) {
         throw new DataSourceException("Context passed to cleanUp is NULL");
      } else {
         Connection con = (Connection)this.getFromContext(context, this.CONNECTION_KEY);

         try {
            if (con != null) {
               con.close();
               OUT.log(Level.FINER, " DEBUG Jdbc20DBAdapter Connection closed is  {0}", con);
            }
         } catch (SQLException var4) {
            throw new DataSourceException(var4.getMessage(), var4);
         }
      }
   }

   private Object getFromContext(MDSContext context, Object key) {
      return context.get(key);
   }

   @Override
   public DataSet executeQuery(MDSContext context, Query query) throws DataSourceException {
      Connection conn = (Connection)this.getFromContext(context, this.CONNECTION_KEY);
      return this.processQuery(conn, query);
   }

   protected DataSet processQuery(Connection con, Query query) throws DataSourceException {
      DataSet ds = null;

      try {
         QueryUtil.setDataType(query);
         String sql = this.sqlGen.getSQLForSelect(query);
         Statement stmt = con.createStatement();
         ResultSetAdapter rsAdapter = this.executeQuery(stmt, sql);
         if (query instanceof SelectQuery) {
            SelectQuery select = (SelectQuery)query;
            ds = new DataSet(rsAdapter, select, select.getSelectColumns(), stmt);
         }

         return ds;
      } catch (SQLException var8) {
         throw new DataSourceException(var8.getMessage());
      } catch (QueryConstructionException var9) {
         throw new DataSourceException(var9.getMessage());
      }
   }

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, int sqlType, Object value) throws SQLException {
      try {
         if (value == null) {
            ps.setNull(columnIndex, sqlType);
         } else if (!(value instanceof Column) && !(value instanceof CaseExpression)) {
            if (sqlType == 91) {
               if (value instanceof Date) {
                  value = new java.sql.Date(((Date)value).getTime());
               }

               ps.setObject(columnIndex, value);
            } else {
               ps.setObject(columnIndex, value);
            }
         }
      } catch (SQLException var6) {
         OUT.log(Level.FINER, "Exception in setValue {0}", (Throwable)var6);
         SQLException sqle = this.handleSQLException(var6, ps.getConnection(), true);
         if (Objects.nonNull(sqle)) {
            throw sqle;
         }
      }
   }

   @Override
   public void connectTo(Connection connection, String dbName) throws SQLException {
      throw new UnsupportedOperationException("No specific implementation common to all DBs. Hence use respective DBAdapter");
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String passWord) throws SQLException {
      throw new UnsupportedOperationException("No specific implementation common to all DBs. Hence use respective DBAdapter");
   }

   @Override
   public String getDefaultDB(Connection connection) throws SQLException {
      throw new UnsupportedOperationException("No specific implementation common to all DBs. Hence use respective DBAdapter");
   }

   @Override
   public String getDBName(Connection connection) throws SQLException {
      throw new UnsupportedOperationException("No specific implementation common to all DBs. Hence use respective DBAdapter");
   }

   protected String getUniqueKeyName(String ukName) {
      throw new UnsupportedOperationException("This implementation cannot be common to all DBs. Hence use respective DBAdapter");
   }

   @Override
   public void alterTable(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      try {
         this.validateAlterTableQuery(connection, alterTableQuery);
         int operationType = alterTableQuery.getAlterOperations().get(0).getOperationType();
         DCAdapter dcAdapter = null;
         if (operationType == 19 || operationType == 20 || operationType == 21 || operationType == 22) {
            dcAdapter = this.getDCAdapterForTable(alterTableQuery.getTableName());
            if (dcAdapter == null) {
               throw new MetaDataException("No dynamic column handler defined");
            }
         }

         switch (operationType) {
            case 19:
               dcAdapter.preAlterTable(connection, alterTableQuery);
               dcAdapter.addDynamicColumn(connection, alterTableQuery);
               break;
            case 20:
               dcAdapter.preAlterTable(connection, alterTableQuery);
               dcAdapter.deleteDynamicColumn(connection, alterTableQuery);
               break;
            case 21:
               dcAdapter.preAlterTable(connection, alterTableQuery);
               dcAdapter.modifyDynamicColumn(connection, alterTableQuery);
               break;
            case 22:
               dcAdapter.preAlterTable(connection, alterTableQuery);
               dcAdapter.renameDynamicColumn(connection, alterTableQuery);
               break;
            default:
               String alterSQL = this.sqlGen.getSQLForAlterTable(alterTableQuery);
               Statement statement = null;

               try {
                  statement = connection.createStatement();
                  this.executeAndcheck(statement, alterSQL);
               } finally {
                  if (statement != null) {
                     statement.close();
                  }
               }
         }
      } catch (QueryConstructionException var12) {
         throw new IllegalArgumentException(var12);
      } catch (MetaDataException var13) {
         throw new IllegalArgumentException(var13);
      }
   }

   protected void handleTableAttributesChange(Connection con, AlterOperation ao) throws MetaDataException, SQLException {
      if (ao.getOperationType() == 18) {
         String tableName = ao.getTableName();
         Properties tableProp = (Properties)ao.getAlterObject();
         TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
         if (tableProp.containsKey("template")) {
            throw new IllegalArgumentException("\"template\" attribute change not permitted for table, \"" + tableName + "\".");
         }

         if (tableProp.containsKey("createtable")) {
            boolean createTable = Boolean.valueOf(tableProp.getProperty("createtable"));
            Statement st = null;

            try {
               st = con.createStatement();
               if (createTable) {
                  OUT.info("Going to create table [" + tableName + "] in DB, since createtable attribute is changed to true.");
                  td.setCreateTable(true);
                  this.createTable(st, td, null, null);
               } else {
                  OUT.info("Going to drop table [" + tableName + "] from DB, since createtable attribute is changed to false.");
                  this.dropTable(st, tableName, false, null);
               }
            } finally {
               if (st != null) {
                  st.close();
               }
            }
         }

         if (tableProp.containsKey("dc-type")) {
            String oldDCType = td.getDynamicColumnType();
            String newDCType = tableProp.getProperty("dc-type");
            if (oldDCType != null && !oldDCType.equals("nodc") && (newDCType.isEmpty() || newDCType.equals("nodc"))) {
               DCAdapter dcAdapter = this.getDCAdapter(oldDCType);
               if (dcAdapter == null) {
                  throw new MetaDataException("No dynamic column handler defined");
               }

               OUT.info("Going to delete All dynamic columns of \"" + tableName + "\" table.");
               dcAdapter.deleteAllDynamicColumns(con, tableName);
            }
         }
      }
   }

   public void disableForeignKeyChecks(Statement stmt) throws SQLException {
   }

   protected void dropTableDetailsFK(Connection connection) throws SQLException {
      AlterTableQuery atq = new AlterTableQueryImpl("TableDetails", 7);
      atq.setConstraintName("Appl_id");
      this.alterTable(connection, atq);
   }

   @Override
   public void dropAllTables(Connection connection, boolean onlyProductTables) throws SQLException, MetaDataException {
      Statement stmt = null;

      try {
         stmt = connection.createStatement();
         this.disableForeignKeyChecks(stmt);
         List tableNames = onlyProductTables ? this.getAllProductTablesFromDB(connection) : this.getTables(connection, this.getDefaultDB(connection));
         if (onlyProductTables) {
            tableNames = PersistenceUtil.sortTables(tableNames);
            tableNames.addAll(TableArchiverUtil.getAllArchivedTables());
         }

         OUT.log(Level.FINE, "tableNames :: {0}", tableNames);
         if (tableNames.contains("TableDetails") || tableNames.contains("tabledetails") || tableNames.contains("TABLEDETAILS")) {
            int size = tableNames.size();
            if (size == 0) {
               ConsoleOut.println("No tables pertaining to this product exists in the DB.");
               OUT.log(Level.INFO, "No tables pertaining to this product exists in the DB.");
            } else {
               tableNames.add(0, "TableDetails");
               size++;

               for (int k = size - 1; k >= 0; k--) {
                  String tableName = (String)tableNames.get(k);
                  if (tableName.equals("TableDetails") && k != 0) {
                     this.dropTableDetailsFK(connection);
                  } else {
                     String dropSQL = null;

                     try {
                        dropSQL = this.sqlGen.getSQLForDrop(tableName, true);
                        this.execute(stmt, dropSQL);
                        if (!tableName.equals("TableDetails")) {
                           String deleteSQL = this.sqlGen
                              .getSQLForDelete("TableDetails", new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), tableName, 0));
                           this.execute(stmt, deleteSQL);
                        }

                        this.printInConsole("Dropped table " + tableName, k % 50 == 0 && k != 0);
                     } catch (SQLException var20) {
                        ConsoleOut.println("Exception occured while dropping table " + tableName);
                        ConsoleOut.println("SQL executed is: " + dropSQL);
                     }
                  }
               }

               ConsoleOut.println("");
            }

            return;
         }

         ConsoleOut.println("\nNo Tables found in the specified DB.");
         OUT.log(Level.INFO, "\nNo Tables found in the specified DB.");
      } catch (QueryConstructionException var21) {
         throw new IllegalArgumentException("Query Cannot be formed for fetching the tableList from TableDetails Table.");
      } catch (DataAccessException var22) {
         throw new MetaDataException(var22.getMessage());
      } finally {
         try {
            if (stmt != null) {
               stmt.close();
            }
         } catch (Exception var19) {
            var19.printStackTrace();
         }
      }
   }

   protected void printInConsole(String message, boolean isNextLine) {
      if (!this.isDBMigration || !this.isDBMigDestDB) {
         ConsoleOut.println(message);
      } else if (isNextLine) {
         ConsoleOut.println(".");
      } else {
         ConsoleOut.print(".");
      }
   }

   @Override
   public void setUpDB(String connectionURL, String userName, String password) throws IOException, ConnectException {
      OUT.log(Level.FINE, "Start DBServer operation is not supported ");
   }

   @Override
   public void shutDownDB(String connectionURL, String userName, String password) throws IOException {
      OUT.log(Level.FINE, "Stop DBServer operation is not supported ");
   }

   @Override
   public boolean createDB(String connectionURL, String userName, String password) throws IOException {
      return true;
   }

   @Override
   public boolean validateVersion(Connection con) {
      for (String dcType : this.dcTypeVsAdapter.keySet()) {
         this.dcTypeVsAdapter.get(dcType).validateVersion(con);
      }

      DataTypeManager.validateDataTypes(con, this.getDBType());
      return true;
   }

   protected Map<Object, ErrorCodes.AdventNetErrorCode> getErrorCodeMap() {
      return ErrorCodes.getErrorCodeMap(this.getErrorCodeTableName());
   }

   protected String getErrorCodeTableName() {
      throw new UnsupportedOperationException("getErrorCodeTableName should be implemented specific to the DBAdapter");
   }

   protected int getErrorCode(SQLException sqle) {
      Map<Object, ErrorCodes.AdventNetErrorCode> errorCodeMap = this.getErrorCodeMap();
      if (errorCodeMap == null) {
         return sqle.getErrorCode();
      } else {
         Object ec = errorCodeMap.get(sqle.getErrorCode());
         return ec == null ? sqle.getErrorCode() : ((ErrorCodes.AdventNetErrorCode)ec).getErrorCode();
      }
   }

   protected void safeClose(ResultSet rs) {
      if (rs != null) {
         try {
            rs.close();
         } catch (SQLException var3) {
            OUT.log(Level.INFO, "Exception while closing resultset {0}", (Throwable)var3);
         }
      }
   }

   protected void safeClose(Statement stmt) {
      if (stmt != null) {
         try {
            stmt.close();
         } catch (SQLException var3) {
            OUT.log(Level.INFO, "Exception while closing statement {0}", (Throwable)var3);
         }
      }
   }

   protected void safeClose(Connection conn) {
      if (conn != null) {
         try {
            conn.close();
         } catch (SQLException var3) {
            OUT.log(Level.INFO, "Exception while closing connection {0}", (Throwable)var3);
         }
      }
   }

   @Override
   public Map splitConnectionURL(String databaseURL) {
      if (databaseURL == null) {
         return new HashMap();
      } else {
         Map mapProperties = null;
         if (!PersistenceInitializer.onSAS()) {
            mapProperties = this.getURLProps(databaseURL);
         } else {
            mapProperties = new HashMap();
         }

         String server = null;
         String fileName = null;
         int port = 0;
         String DB_PROTOCOL = "jdbc:";
         if (databaseURL.startsWith(DB_PROTOCOL)) {
            databaseURL = databaseURL.substring(DB_PROTOCOL.length());
            int nextIndex = databaseURL.indexOf(":");
            databaseURL = databaseURL.substring(nextIndex + 1);
         }

         databaseURL = databaseURL.trim();
         char hostSepChar;
         char portSepChar;
         if (databaseURL.startsWith("//")) {
            databaseURL = databaseURL.substring(2);
            hostSepChar = '/';
            portSepChar = ':';
         } else {
            hostSepChar = ':';
            portSepChar = '/';
         }

         int sep = databaseURL.indexOf(hostSepChar);
         if (sep <= 0) {
            return mapProperties;
         } else {
            server = databaseURL.substring(0, sep);
            fileName = databaseURL.substring(sep + 1);
            if (fileName.indexOf("?") != -1) {
               fileName = fileName.substring(0, fileName.indexOf("?"));
            }

            int portSep = server.indexOf(portSepChar);
            if (portSep > 0) {
               port = Integer.parseInt(server.substring(portSep + 1));
               server = server.substring(0, portSep);
               mapProperties.put("Port", new Integer(port));
            }

            mapProperties.put("Server", server);
            mapProperties.put("DBName", fileName);
            return mapProperties;
         }
      }
   }

   protected String getDelimiterForURLProps() {
      return "&";
   }

   protected String getInitCharForURLProps() {
      return "?";
   }

   protected Map getURLProps(String databaseURL) {
      Map mapProperties = new HashMap();
      String[] arr = databaseURL.split(this.getInitCharForURLProps().equals("?") ? "\\?" : this.getInitCharForURLProps(), 2);
      mapProperties.put("jdbcurl_props_separator", this.getInitCharForURLProps());
      mapProperties.put("urlWithoutProps", arr[0]);
      String delimiter = this.getDelimiterForURLProps();
      mapProperties.put("url_props_delimiter", delimiter);
      if (arr.length != 2) {
         return mapProperties;
      } else {
         String[] props = arr[1].split(delimiter);
         Properties p = new Properties();

         for (int i = 0; i < props.length; i++) {
            String[] pair = props[i].split("=");
            String value = null;
            if (pair.length != 2) {
               OUT.log(Level.WARNING, "Value is empty for the property {0}", pair[0]);
               value = "";
            }

            value = pair[1];
            p.put(pair[0], value);
         }

         mapProperties.put("urlProps", p);
         return mapProperties;
      }
   }

   @Override
   public SQLException handleSQLException(SQLException sqle, Connection connection, boolean isWrite) throws SQLException {
      if (this.readOnlyMode && isWrite) {
         OUT.log(Level.FINEST, "Ignoring the SQLException from the DB server for a write operation, as connection is set to read-only ", (Throwable)sqle);
         return null;
      } else {
         int advErrorCode = this.getErrorCode(sqle);
         SQLException newSqle = null;
         if (sqle instanceof BatchUpdateException) {
            newSqle = new BatchUpdateException(sqle.getMessage(), sqle.getSQLState(), advErrorCode, ((BatchUpdateException)sqle).getUpdateCounts());
         } else {
            newSqle = new SQLException(sqle.getMessage(), sqle.getSQLState(), advErrorCode);
         }

         newSqle.initCause(sqle);
         newSqle.setStackTrace(sqle.getStackTrace());
         if (sqle.getNextException() != null) {
            newSqle.setNextException(sqle.getNextException());
         }

         throw newSqle;
      }
   }

   @Override
   public void checkDBStatus(String url) {
   }

   @Override
   public boolean abortBackup() throws Exception {
      return this.getBackupHandler().abortBackup();
   }

   @Override
   public Properties getDBProps() {
      Properties properties = this.dbProps;
      String url = properties.getProperty("url");
      if (url != null && url.contains("?")) {
         url = url.substring(0, url.indexOf("?"));
         if (url.contains("\\$port")) {
            url.replaceAll("\\$port", properties.getProperty("port"));
         }
      }

      Map prop = this.splitConnectionURL(PersistenceInitializer.getTemplatesReplacedUrl(this.dbProps));
      OUT.log(Level.INFO, "splitConnectionURL :: {0}", prop);
      properties.putAll(prop);
      return properties;
   }

   @Override
   public boolean isActive(Connection c) {
      try (Statement s = c.createStatement()) {
         return s.execute("SELECT 1");
      } catch (Exception var16) {
         OUT.log(Level.INFO, "Exception : {0}", var16.getMessage());
         return false;
      }
   }

   @Deprecated
   @Override
   public boolean setPassword(String userName, String currentPassword, Connection c) throws Exception {
      throw new RuntimeException("Implementation should be DB Specific.");
   }

   @Override
   public List getShutDownStrings() {
      if (this.shutDownStrings == null) {
         this.shutDownStrings = new ArrayList();
         Properties dbProps = PersistenceInitializer.getDefaultDBProps();
         Enumeration e = dbProps.propertyNames();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            if (key.toLowerCase().startsWith("shutdown.string")) {
               this.shutDownStrings.add(dbProps.getProperty(key));
            }
         }

         OUT.log(Level.INFO, "shutDownStrings :: {0}", this.shutDownStrings);
         this.checkForDBAlive = this.shutDownStrings.size() > 0;
      }

      return this.shutDownStrings;
   }

   @Override
   public void handlePreExecute(Connection conn, List<String> tableNames, List<String> columnNames) throws Exception {
   }

   @Override
   public void handlePostExecute(Connection conn, List<String> tableNames, List<String> columnNames) throws Exception {
   }

   @Override
   public void prepareDatabase(Connection conn) throws DataBaseException {
   }

   protected void validateAlterTableQuery(Connection connection, AlterTableQuery atq) throws SQLException, QueryConstructionException {
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(atq.getTableName());
      } catch (MetaDataException var20) {
         throw new QueryConstructionException("Exception occurred while fetching the tableDefinition for the tableName :: [" + atq.getTableName() + "]", var20);
      }

      for (AlterOperation ao : atq.getAlterOperations()) {
         switch (ao.getOperationType()) {
            case 1:
            case 19:
               ColumnDefinition addColDef = (ColumnDefinition)ao.getAlterObject();
               long totalRowCount = this.getTotalRowCount(connection, ao.getTableName());
               if (totalRowCount > 0L) {
                  ao.setFillUVHValue(true);
               }

               if (!addColDef.isNullable() && addColDef.getDefaultValue() == null && totalRowCount > 0L) {
                  throw new QueryConstructionException(
                     "It is not possible to add a non-nullable column ["
                        + addColDef.getColumnName()
                        + "] without a default value to a table ["
                        + ao.getTableName()
                        + "] which contains some data"
                  );
               }
               break;
            case 2:
            case 21:
               ColumnDefinition modColDef = (ColumnDefinition)ao.getAlterObject();
               String columnName = modColDef.getColumnName();
               ColumnDefinition existingColDef = td.getColumnDefinitionByName(columnName);
               String oldDataType = existingColDef.getDataType();
               long nullCount = this.getNullCount(connection, ao.getTableName(), columnName);
               long totalCount = this.getTotalRowCount(connection, ao.getTableName());
               long notNullCount = totalCount - nullCount;
               if (notNullCount > 0L) {
                  boolean isDataTypeChanged = !modColDef.getDataType().equals(oldDataType);
                  if (!DataTypeUtil.isUDT(modColDef.getDataType()) && !DataTypeUtil.isUDT(oldDataType)) {
                     if (isDataTypeChanged && DataTypeManager.getDataTypes().contains(modColDef.getDataType())) {
                        throw new QueryConstructionException(
                           "Datatype ["
                              + oldDataType
                              + "] of the column ["
                              + td.getTableName()
                              + "."
                              + columnName
                              + "] cannot be changed to EDT datatype ["
                              + modColDef.getDataType()
                              + "] when the column is not empty."
                        );
                     }

                     if (isDataTypeChanged
                        && this.convertibleDataTypes.get(oldDataType) != null
                        && !this.convertibleDataTypes.get(oldDataType).contains(modColDef.getDataType())) {
                        throw new QueryConstructionException(
                           "Datatype ["
                              + oldDataType
                              + "] of the column ["
                              + td.getTableName()
                              + "."
                              + columnName
                              + "] can be changed to ["
                              + modColDef.getDataType()
                              + "] only when the column is empty or when the new datatype is convertible. See the convertableDataTypes for "
                              + oldDataType
                              + " :: "
                              + this.convertibleDataTypes.get(oldDataType)
                        );
                     }
                  } else {
                     if (DataTypeUtil.isUDT(modColDef.getDataType())) {
                        DataTypeManager.getDataType(modColDef.getDataType()).getDTAdapter(this.getDBType()).validateAlterOperation(connection, ao);
                     }

                     if (DataTypeUtil.isUDT(oldDataType)) {
                        DataTypeManager.getDataType(oldDataType).getDTAdapter(this.getDBType()).validateAlterOperation(connection, ao);
                     }
                  }

                  if (!isDataTypeChanged && (oldDataType.equals("CHAR") || oldDataType.equals("NCHAR") || oldDataType.equals("DECIMAL"))) {
                     if (existingColDef.getMaxLength() > modColDef.getMaxLength() && modColDef.getMaxLength() > 0) {
                        if (!ao.isMaxSizeReductionIgnored()) {
                           throw new QueryConstructionException(
                              "MaxLength of the column ["
                                 + td.getTableName()
                                 + "."
                                 + columnName
                                 + "] - ["
                                 + existingColDef.getMaxLength()
                                 + "] cannot be reduced to ["
                                 + modColDef.getMaxLength()
                                 + "] when it contains some data"
                           );
                        }

                        modColDef.setMaxLength(existingColDef.getMaxLength());
                     }

                     if (existingColDef.getMaxLength() == -1 && modColDef.getMaxLength() > -1) {
                        if (!ao.isMaxSizeReductionIgnored()) {
                           throw new QueryConstructionException(
                              "MaxLength of the column ["
                                 + td.getTableName()
                                 + "."
                                 + columnName
                                 + "] cannot be increased to ["
                                 + modColDef.getMaxLength()
                                 + "] from -1, when it contains some data"
                           );
                        }

                        modColDef.setMaxLength(existingColDef.getMaxLength());
                     }
                  }
               }

               if (existingColDef.isNullable() && !modColDef.isNullable() && nullCount > 0L) {
                  throw new QueryConstructionException("This column [" + columnName + "] has some null values, hence it cannot be modified as not-null.");
               }
         }
      }
   }

   protected int getNullCount(Connection connection, String tableName, String columnName) throws SQLException {
      Statement s = null;
      ResultSet rs = null;

      int var7;
      try {
         s = connection.createStatement();
         String countSQL = this.sqlGen.getSQLForCount(tableName, new Criteria(new Column(tableName, columnName), null, 0));
         rs = s.executeQuery(countSQL);
         var7 = rs.next() ? rs.getInt(1) : 0;
      } catch (QueryConstructionException var11) {
         throw new SQLException(var11.getMessage(), var11);
      } finally {
         this.safeClose(rs);
         this.safeClose(s);
      }

      return var7;
   }

   @Override
   public long getTotalRowCount(Connection connection, String tableName) throws SQLException {
      Statement s = null;
      ResultSet rs = null;

      long var6;
      try {
         s = connection.createStatement();
         String countSQL = this.sqlGen.getSQLForCount(tableName, null);
         rs = s.executeQuery(countSQL);
         var6 = rs.next() ? rs.getLong(1) : 0L;
      } catch (QueryConstructionException var11) {
         throw new SQLException(var11.getMessage(), var11);
      } finally {
         this.safeClose(rs);
         this.safeClose(s);
      }

      return var6;
   }

   @Override
   public void migrateScharDatatype(List<ColumnDefinition> columnDefinitions) throws SQLException {
      Connection conn = this.datasource.getConnection();

      try {
         for (ColumnDefinition oldColDef : columnDefinitions) {
            String tableName = oldColDef.getTableName();
            if (this.isMigrateSCHARRequired(oldColDef)) {
               OUT.log(Level.INFO, "Going to migrate SCHAR column in [{0}.{1}]", new Object[]{tableName, oldColDef.getColumnName()});
               AlterTableQueryImpl aq = new AlterTableQueryImpl(tableName);
               aq.modifyColumn(oldColDef.getColumnName(), oldColDef);
               this.alterTable(conn, aq);
            } else {
               OUT.log(Level.INFO, "SCHAR column datatype migration ignored for [{0}.{1}]", new Object[]{tableName, oldColDef.getColumnName()});
            }
         }
      } catch (QueryConstructionException var10) {
         SQLException sqle = new SQLException(var10.getMessage());
         sqle.initCause(var10);
         throw sqle;
      } finally {
         this.safeClose(conn);
      }
   }

   protected boolean isMigrateSCHARRequired(ColumnDefinition colDef) {
      return false;
   }

   @Override
   public List<AlterTableQuery> getAlterQueryForCopyAllConstraints(CreateTableLike cloneTableDetails, boolean copyOnlyFK) throws Exception {
      TableDefinition tabDef = cloneTableDetails.getCloneTableDefinition();
      if (tabDef == null) {
         throw new QueryConstructionException("Table definition cannot be null");
      } else {
         List<AlterTableQuery> query = new ArrayList<>();
         String tableName = tabDef.getTableName();
         AlterTableQuery addQuery = new AlterTableQueryImpl(cloneTableDetails.getArchiveTable(), tableName);
         addQuery.setTableDefinition(tabDef);
         TableDefinition tdWithoutConstraints = (TableDefinition)tabDef.clone();
         boolean isProcessed = false;
         PrimaryKeyDefinition pkDef = tabDef.getPrimaryKey();
         List<ForeignKeyDefinition> fkList = tabDef.getForeignKeyList();
         if (fkList != null && !fkList.isEmpty()) {
            isProcessed = true;

            for (ForeignKeyDefinition fkDef : fkList) {
               addQuery.addForeignKey(fkDef);
               tdWithoutConstraints.removeForeignKey(fkDef.getName());
            }
         }

         List<UniqueKeyDefinition> ukList = tabDef.getUniqueKeys();
         if (ukList != null && !ukList.isEmpty()) {
            isProcessed = true;

            for (UniqueKeyDefinition ukDef : ukList) {
               addQuery.addUniqueKey(ukDef);
               tdWithoutConstraints.removeUniqueKey(ukDef.getName());
            }
         }

         List<IndexDefinition> idxDefList = tabDef.getIndexes();
         if (idxDefList != null && !idxDefList.isEmpty()) {
            isProcessed = true;

            for (IndexDefinition idxDef : idxDefList) {
               addQuery.addIndex(idxDef);
               tdWithoutConstraints.removeIndex(idxDef.getName());
            }
         }

         AlterTableQuery addPK = new AlterTableQueryImpl(cloneTableDetails.getArchiveTable(), tableName);
         addPK.addPrimaryKey(pkDef);
         addPK.setTableDefinition(tdWithoutConstraints);
         query.add(addPK);
         if (isProcessed) {
            query.add(addQuery);
         }

         return query;
      }
   }

   @Override
   public List<AlterTableQuery> getATQForRemoveAllConstraints(ArchiveTable table) throws MetaDataException, QueryConstructionException, CloneNotSupportedException {
      List<AlterTableQuery> query = new ArrayList<>();
      AlterTableQuery removeQuery = new AlterTableQueryImpl(table, table.getArchiveTableName());
      boolean isProcessed = false;
      TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(table.getTableName());
      TableDefinition tdWithoutConstraints = (TableDefinition)tabDef.clone();
      if (tabDef == null) {
         throw new QueryConstructionException("Unknown table name [" + table.getTableName() + "] specified");
      } else {
         List<ForeignKeyDefinition> fkList = tabDef.getForeignKeyList();
         if (fkList != null && !fkList.isEmpty()) {
            isProcessed = true;

            for (ForeignKeyDefinition fkDef : fkList) {
               removeQuery.removeForeignKey(fkDef.getName());
               tdWithoutConstraints.removeForeignKey(fkDef.getName());
            }
         }

         List<UniqueKeyDefinition> ukList = tabDef.getUniqueKeys();
         if (ukList != null && !ukList.isEmpty()) {
            isProcessed = true;

            for (UniqueKeyDefinition ukDef : ukList) {
               removeQuery.removeUniqueKey(ukDef.getName());
               tdWithoutConstraints.removeUniqueKey(ukDef.getName());
            }
         }

         List<IndexDefinition> idxDefList = tabDef.getIndexes();
         if (idxDefList != null && !idxDefList.isEmpty()) {
            isProcessed = true;

            for (IndexDefinition idxDef : idxDefList) {
               removeQuery.dropIndex(idxDef.getName());
               tdWithoutConstraints.removeIndex(idxDef.getName());
            }
         }

         PrimaryKeyDefinition pkDef = tabDef.getPrimaryKey();
         AlterTableQuery removePK = new AlterTableQueryImpl(table, table.getArchiveTableName());
         removePK.removePrimaryKey(pkDef.getName());
         removePK.setTableDefinition(tdWithoutConstraints);
         if (isProcessed) {
            query.add(removeQuery);
         }

         query.add(removePK);
         return query;
      }
   }

   /** @deprecated */
   protected List<String> getAllProductTablesFromDB(Connection connection) throws SQLException, QueryConstructionException, MetaDataException {
      Statement stmt = null;
      ResultSet rs = null;
      List<String> tableList = new ArrayList<>();
      boolean isNewConn = false;

      try {
         if (connection == null) {
            connection = RelationalAPI.getInstance().getConnection();
            isNewConn = true;
         }

         stmt = connection.createStatement();
         SelectQuery sq = new SelectQueryImpl(Table.getTable("TableDetails"));
         sq.addSelectColumn(Column.getColumn("TableDetails", "TABLE_NAME"));
         sq.addSortColumn(new SortColumn(Column.getColumn("TableDetails", "TABLE_ORDER"), true));
         String sqlString = this.sqlGen.getSQLForSelect(sq);
         rs = stmt.executeQuery(sqlString);

         while (rs.next()) {
            String tableName = rs.getString(1);
            TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
            if (tableDef.isTemplate()) {
               TemplateMetaHandler tmh = MetaDataUtil.getTemplateHandler(tableDef.getModuleName());
               tableList.addAll(tmh.getTemplateInstancesForReInitialize(tableName));
            } else if (tableDef.creatable()) {
               tableList.add(tableName);
            }
         }
      } finally {
         try {
            if (rs != null) {
               rs.close();
            }

            if (stmt != null) {
               stmt.close();
            }

            if (isNewConn && connection != null) {
               connection.close();
            }
         } catch (Exception var16) {
            var16.printStackTrace();
         }
      }

      return tableList;
   }

   protected void zip(String path) throws Exception {
      List<String> dirs = new ArrayList<>();
      dirs.add(path);
      this.zip(path + ".zip", dirs);
   }

   protected void zip(String zipFileName, List<String> directoriesToBeArchived) throws Exception {
      this.zip(zipFileName, directoriesToBeArchived, false, null);
   }

   protected void zip(String zipFileName, List<String> directoriesToBeArchived, boolean zipSubDirs, Properties prefProps) throws Exception {
      ZipUtils.zip(zipFileName, directoriesToBeArchived, zipSubDirs, prefProps);
   }

   protected void unZip(String src, String dst) throws Exception {
      ZipUtils.unZip(src, dst);
   }

   protected boolean isFileExistsInZip(String zipNameWithFullPath, String entryNameWithPackage) throws Exception {
      return ZipUtils.isFileExistsInZip(zipNameWithFullPath, entryNameWithPackage);
   }

   @Override
   public String getIdentifiersFileName() {
      throw new UnsupportedOperationException("Not supported yet.");
   }

   @Override
   public DBInitializer getDBInitializer() {
      throw new UnsupportedOperationException("Not supported for this DB.");
   }

   @Override
   public boolean startDB(String connectionURL, String userName, String password) throws Exception {
      Map properties = this.splitConnectionURL(connectionURL);
      String host = (String)properties.get("Server");
      Integer port = (Integer)properties.get("Port");
      return this.getDBInitializer().startDBServer(port, host, userName, password);
   }

   @Override
   public void stopDB(String connectionURL, String userName, String password) throws Exception {
      Map properties = this.splitConnectionURL(connectionURL);
      String host = (String)properties.get("Server");
      Integer port = (Integer)properties.get("Port");
      this.getDBInitializer().stopDBServer(port, host, userName, password);
   }

   @Override
   public boolean isColumnModified(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, List<String> changedAttributes) {
      boolean isExecutable = true;
      if (changedAttributes.contains("data-type")
         && (
            oldColumnDefinition.getDataType().equals("CHAR") && newColumnDefinition.getDataType().equals("NCHAR")
               || oldColumnDefinition.getDataType().equals("NCHAR") && newColumnDefinition.getDataType().equals("CHAR")
         )) {
         OUT.log(Level.INFO, "CHAR/NCHAR to NCHAR/CHAR data-type change is skipped.");
         changedAttributes.remove("data-type");
      }

      if (changedAttributes.contains("max-size")) {
         String newDataType = newColumnDefinition.getDataType();
         if (!newDataType.equals("BOOLEAN")
            && !newDataType.equals("DATE")
            && !newDataType.equals("DATETIME")
            && !newDataType.equals("TIME")
            && !newDataType.equals("TIMESTAMP")
            && !newDataType.equals("BLOB")
            && !newDataType.equals("SBLOB")
            && !newDataType.equals("TINYINT")) {
            try {
               String oldDBDataType = this.sqlGen.getDBDataType(oldColumnDefinition);
               String newDBDataType = this.sqlGen.getDBDataType(newColumnDefinition);
               if (oldDBDataType.equals(newDBDataType)) {
                  changedAttributes.remove("max-size");
               }
            } catch (QueryConstructionException var8) {
               throw new IllegalArgumentException(var8);
            }
         } else {
            OUT.log(Level.INFO, "max-size change is skipped.");
            changedAttributes.remove("max-size");
         }
      }

      if (!changedAttributes.contains("data-type")
         && !changedAttributes.contains("max-size")
         && !changedAttributes.contains("precision")
         && !changedAttributes.contains("default-value")
         && !changedAttributes.contains("nullable")
         && !changedAttributes.contains("unique")) {
         isExecutable = false;
      }

      return isExecutable;
   }

   @Override
   public boolean isIndexModified(IndexDefinition oldIndexDefinition, IndexDefinition newIndexDefinition, List<String> changedAttributes) {
      return Optional.ofNullable(changedAttributes).orElse(Collections.emptyList()).stream().anyMatch(changedAttribute -> {
         return changedAttribute.startsWith("index-column") || changedAttribute.startsWith("isAscending of");
      });
   }

   protected int getFetchSize() {
      return 200;
   }

   @Override
   public Statement createStatement(Connection conn) throws SQLException {
      Statement stmt = conn.createStatement();
      stmt.setFetchSize(200);
      return stmt;
   }

   @Override
   public boolean execute(PreparedStatement stmt) throws SQLException {
      boolean executed = false;

      try {
         return stmt.execute();
      } catch (SQLException var4) {
         OUT.log(Level.FINE, "DBAdapter.execute(Statement): Exception while executing Query :\n", (Throwable)var4);
         SQLException sqle = this.handleSQLException(var4, stmt.getConnection(), true);
         if (Objects.nonNull(sqle)) {
            throw sqle;
         } else {
            return false;
         }
      }
   }

   @Override
   public PreparedStatement createPreparedStatement(Connection conn, String query, Object... args) throws SQLException {
      PreparedStatement statement = conn.prepareStatement(query);
      statement.setFetchSize(200);
      return this.setPreparedStatement(statement, args);
   }

   protected PreparedStatement setPreparedStatement(PreparedStatement statement, Object... args) throws SQLException {
      for (int i = 0; i < args.length; i++) {
         if (args[i] instanceof InputStream) {
            statement.setBinaryStream(i + 1, (InputStream)args[i]);
         } else {
            statement.setObject(i + 1, args[i]);
         }
      }

      return statement;
   }

   @Override
   public PreparedStatement createPreparedStatement(Connection conn, int fetchsize, String query, Object... args) throws SQLException {
      PreparedStatement ps = conn.prepareStatement(query, 1003, 1007);
      ps = this.setPreparedStatement(ps, args);
      fetchsize = fetchsize <= 0 ? this.getFetchSize() : fetchsize;
      ps.setFetchSize(fetchsize);
      return ps;
   }

   @Override
   public int[] executeBatch(Connection connection, String query, Collection<Object[]> args) throws SQLException {
      int[] var17;
      try (PreparedStatement stmt = connection.prepareStatement(query)) {
         for (Object[] a : args) {
            this.setPreparedStatement(stmt, a).addBatch();
         }

         var17 = stmt.executeBatch();
      }

      return var17;
   }

   @Override
   public Statement createStatement(Connection conn, int fetchsize) throws SQLException {
      Statement stmt = conn.createStatement(1003, 1007);
      fetchsize = fetchsize <= 0 ? this.getFetchSize() : fetchsize;
      stmt.setFetchSize(fetchsize);
      return stmt;
   }

   @Override
   public long getApproxRowCount(String tableName, DatabaseMetaData metaData) throws SQLException {
      ResultSet rs = null;
      long rowCount = -1L;

      try {
         rs = metaData.getIndexInfo(null, null, tableName, true, true);
         String pkNameOfTheTable = this.getPKNameOfTheTable(tableName, metaData);

         while (rs.next()) {
            String indexName = rs.getString("INDEX_NAME");
            if (indexName != null && rs.getString("INDEX_NAME").equals(pkNameOfTheTable)) {
               rowCount = rs.getLong("CARDINALITY");
               break;
            }
         }
      } finally {
         if (rs != null) {
            rs.close();
         }
      }

      return rowCount;
   }

   @Override
   public String getPKNameOfTheTable(String tableName, DatabaseMetaData metaData) throws SQLException {
      ResultSet primaryKey = null;

      String var4;
      try {
         primaryKey = metaData.getPrimaryKeys(null, null, tableName);
         if (!primaryKey.next()) {
            return null;
         }

         var4 = primaryKey.getString("PK_NAME");
      } finally {
         if (primaryKey != null) {
            primaryKey.close();
         }
      }

      return var4;
   }

   @Override
   public List<String> getPKColumnNameOfTheTable(String tableName, DatabaseMetaData metaData) throws SQLException {
      ResultSet primaryKey = null;

      Object var5;
      try {
         List<String> pkCol = new ArrayList<>();
         primaryKey = metaData.getPrimaryKeys(null, null, tableName);

         while (primaryKey.next()) {
            pkCol.add(primaryKey.getString("COLUMN_NAME"));
         }

         var5 = pkCol;
      } finally {
         if (primaryKey != null) {
            primaryKey.close();
         }
      }

      return (List<String>)var5;
   }

   @Override
   public boolean isMaxLengthComparable(String dataType) {
      if (dataType == null) {
         throw new IllegalArgumentException("datatype value can't be null.");
      } else {
         return "VARCHAR".equals(dataType.toUpperCase(Locale.ENGLISH));
      }
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String password, boolean ignoreIfExists) throws SQLException {
      ResultSet catalogs = null;

      try {
         boolean isDBExists = false;
         catalogs = connection.getMetaData().getCatalogs();

         while (catalogs.next()) {
            if (dbName.equals(catalogs.getString("TABLE_CAT"))) {
               OUT.warning("DataBase already exists. Hence ignoring database creation.");
               isDBExists = true;
               break;
            }
         }

         if (!isDBExists) {
            this.createDB(connection, dbName, userName, password);
            OUT.info("DataBase " + dbName + " successfully created...");
         }
      } finally {
         if (catalogs != null) {
            catalogs.close();
         }
      }
   }

   @Override
   public String getTableName(String schemaString) {
      String retStr = null;
      if (schemaString != null) {
         String[] split = schemaString.split("\\.");
         retStr = split[split.length - 1].trim();
      }

      return retStr;
   }

   @Override
   public void loadFunctionTemplates() throws Exception {
      if (!PersistenceInitializer.getConfigurationList("sql_function_pattern_file").isEmpty()) {
         throw new UnsupportedOperationException("Common Configuration for sql_funtion_pattern is not supported, Instead use dbspecific sql_function_pattern ");
      } else {
         List<String> fileNames = PersistenceInitializer.getConfigurationList(PersistenceInitializer.getConfigurationValue("DBName"));
         File patternFile = null;
         FileInputStream fis = null;
         Properties functionTemplates = new Properties();

         for (String fileName : fileNames) {
            if (fileName != null && !fileName.trim().equals("")) {
               try {
                  patternFile = new File(SERVER_HOME + File.separator + fileName);
                  if (patternFile.exists()) {
                     OUT.log(Level.INFO, "Loading the function patterns from the file :: [{0}]", patternFile);
                     fis = new FileInputStream(patternFile);
                     functionTemplates.load(fis);
                     this.sqlGen.setFunctionTemplates(functionTemplates);
                  } else {
                     OUT.log(Level.SEVERE, "File not found at the specified Path :: [{0}]", patternFile);
                     ConsoleOut.println(
                        "Function Patterns file has been set in persistence-configurations.xml but not found at the specified path::"
                           + patternFile.getAbsolutePath()
                           + ". Either remove the property or add file at the specified path"
                     );
                  }
               } catch (Exception var11) {
                  OUT.log(Level.SEVERE, "Exception occurred while parsing the file :: [{0}]", patternFile);
                  throw var11;
               } finally {
                  if (fis != null) {
                     fis.close();
                  }
               }

               OUT.log(Level.FINE, "function templates :: {0} ", functionTemplates);
            }
         }
      }
   }

   @Override
   public BackupHandler getBackupHandler() {
      try {
         if (this.backupHandler == null) {
            String backupHandlerClass = null;
            if (this.dbProps == null) {
               backupHandlerClass = this.getBackupHandlerClassName();
            } else {
               backupHandlerClass = this.getDBProps().getProperty("backuphandler", this.getBackupHandlerClassName());
            }

            if (backupHandlerClass != null && !backupHandlerClass.equals("")) {
               this.backupHandler = (BackupHandler)Thread.currentThread().getContextClassLoader().loadClass(backupHandlerClass).newInstance();
               ((AbstractBackupHandler)this.backupHandler).initDBAdapter(this);
               ((AbstractBackupHandler)this.backupHandler).initDBInitializer(this.getDBInitializer());
               ((AbstractBackupHandler)this.backupHandler).initSQLGenerator(this.sqlGen);
               ((AbstractBackupHandler)this.backupHandler).initDataSource(this.datasource);
               ((AbstractBackupHandler)this.backupHandler).initialize(this.getDBProps());
            }
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return this.backupHandler;
   }

   @Override
   public List<String> getAllDatabaseNames(Connection c) {
      List<String> dbNames = new ArrayList<>();
      ResultSet rs = null;

      try {
         rs = c.getMetaData().getCatalogs();

         while (rs.next()) {
            dbNames.add(rs.getString(1));
         }
      } catch (SQLException var13) {
         var13.printStackTrace();
      } finally {
         try {
            if (rs != null) {
               rs.close();
            }
         } catch (SQLException var12) {
            var12.printStackTrace();
         }
      }

      return dbNames;
   }

   @Override
   public boolean isTableNotFoundException(SQLException sqle) {
      throw new UnsupportedOperationException("No default implementation.");
   }

   @Override
   public int[] executeBatch(PreparedStatement prstmt) throws SQLException {
      if (prstmt == null) {
         throw new SQLException("preparedstatement is null");
      } else {
         SQLException sqlException = null;

         try {
            return prstmt.executeBatch();
         } catch (BatchUpdateException var4) {
            sqlException = this.handleSQLException(var4, null, false);
         } catch (SQLException var5) {
            sqlException = this.handleSQLException(var5, null, false);
         }

         if (Objects.nonNull(sqlException)) {
            throw sqlException;
         } else {
            return null;
         }
      }
   }

   @Override
   public int[] executeBatch(Statement stmt) throws SQLException {
      if (stmt == null) {
         throw new SQLException("Statement is null");
      } else {
         SQLException sqlException = null;

         try {
            return stmt.executeBatch();
         } catch (BatchUpdateException var4) {
            sqlException = this.handleSQLException(var4, null, false);
         } catch (SQLException var5) {
            sqlException = this.handleSQLException(var5, null, false);
         }

         if (Objects.nonNull(sqlException)) {
            throw sqlException;
         } else {
            return null;
         }
      }
   }

   @Override
   public void execBulk(BulkLoad bulk) throws SQLException, IOException, MetaDataException {
      OUT.log(Level.FINE, "execBulk is not supported !!!");
   }

   @Override
   public void addBatch(Object[] rowLvlByteValues, BulkLoad bulk) throws IOException, SQLException {
      OUT.log(Level.FINE, "addBatch is not supported !!!");
   }

   @Override
   public BulkInsertObject createBulkInsertObject(BulkLoad bulk) throws IOException, SQLException, QueryConstructionException, MetaDataException {
      DataBufferStream dbs = new DataBufferStream(bulk.getBuffersize());
      BulkInsertObject bio = new BulkInsertObject(dbs);
      if (MetaDataUtil.getTableDefinitionByName(bulk.getTableName()) != null) {
         this.loadColumnDetails(bulk, bio, null);
      } else {
         this.loadColumnDetailsFromDB(bulk, bio, bulk.getConnection().getMetaData());
      }

      bio.setSQL(BulkLoadStatementGenerator.getBulkSQL(bulk, bio, this.getSQLGenerator()));
      return bio;
   }

   @Override
   public void closeBulkInsertObject(BulkLoad bulk) throws SQLException, IOException {
      ((DataBufferStream)bulk.getBulkInsertObject().getBulkObject()).getOutputStream().flush();
      ((DataBufferStream)bulk.getBulkInsertObject().getBulkObject()).getOutputStream().close();
   }

   public void loadColumnDetails(BulkLoad bulk, BulkInsertObject bio, String schema) throws SQLException, MetaDataException {
      try {
         if (null == MetaDataUtil.getTableDefinitionByName(bulk.getTableName())) {
            throw new MetaDataException("Table present is not Mickey Based!!!");
         } else {
            List<String> newColumns = bulk.getColumnNames();
            List<String> columnNames = new ArrayList<>();
            List<String> colTypeNames = new ArrayList<>();
            List<Integer> colTypes = new ArrayList<>();
            List<String> dynamicColumns = new ArrayList<>();
            int indexVal = 1;
            int index = 0;
            int[] recomputedIndices = new int[bulk.getColumnNames().size()];

            for (String columnName : newColumns) {
               if (MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(columnName) != null
                  && MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(columnName).isDynamic()) {
                  dynamicColumns.add(columnName);
               } else {
                  columnNames.add(columnName);
                  colTypeNames.add(MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(columnName).getDataType());
                  colTypes.add(MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getColumnDefinitionByName(columnName).getSQLType());
                  recomputedIndices[index] = indexVal++;
               }

               index++;
            }

            bio.setColNames(columnNames);
            bio.setColTypeNames(colTypeNames);
            bio.setColTypes(colTypes);
            if (!dynamicColumns.isEmpty()) {
               if (MetaDataUtil.getTableDefinitionByName(bulk.getTableName()) == null
                  || MetaDataUtil.getTableDefinitionByName(bulk.getTableName()).getDynamicColumnType() == null) {
                  throw new MetaDataException("Dynamic Column Handler not defined for table :: " + bulk.getTableName());
               }

               this.getDCAdapterForTable(bulk.getTableName()).loadDynamicColumnDetails(bio, bulk, dynamicColumns, recomputedIndices, indexVal);
            }

            bulk.setRecomputedIndices(recomputedIndices);
            OUT.log(Level.FINE, "Loaded datatype from MetaData!!!");
         }
      } catch (MetaDataException var14) {
         throw var14;
      }
   }

   public void loadColumnDetailsFromDB(BulkLoad bulk, BulkInsertObject bio, DatabaseMetaData metaData) throws SQLException {
      ResultSet rs = null;
      int index = 1;
      int[] recomputedIndices = null;

      try {
         rs = metaData.getColumns(null, null, bulk.getTableName(), null);
         List<String> columnNamesDB = new ArrayList<>();
         List<Integer> columnTypesDB = new ArrayList<>();
         List<String> columnTypeNamesDB = new ArrayList<>();

         while (rs.next()) {
            columnTypesDB.add(rs.getInt("DATA_TYPE"));
            columnNamesDB.add(rs.getString("COLUMN_NAME"));
            columnTypeNamesDB.add(rs.getString("TYPE_NAME"));
         }

         if (bulk.getColumnNames() != null) {
            bio.setColNames(bulk.getColumnNames());
         } else {
            bio.setColNames(columnNamesDB);
            bulk.setColumnNames(columnNamesDB);
         }

         bio.setColTypeNames(columnTypeNamesDB);
         bio.setColTypes(columnTypesDB);
         recomputedIndices = new int[bulk.getColumnNames().size()];

         for (String columnName : bio.getColNames()) {
            recomputedIndices[bulk.getColumnNames().indexOf(columnName)] = index++;
         }

         bulk.setRecomputedIndices(recomputedIndices);
      } finally {
         if (rs != null) {
            rs.close();
         }
      }
   }

   public byte[] getBytesForObject(Object value) throws SQLException, IOException {
      if (value instanceof Integer) {
         return Integer.toString((Integer)value).getBytes();
      } else if (value instanceof Long) {
         return Long.toString((Long)value).getBytes();
      } else if (value instanceof Short) {
         return Short.toString((Short)value).getBytes();
      } else if (value instanceof BigDecimal) {
         return Double.toString(((BigDecimal)value).doubleValue()).getBytes();
      } else if (value instanceof Boolean) {
         return String.valueOf((Boolean)value).getBytes();
      } else if (value instanceof byte[]) {
         return (byte[])value;
      } else if (value instanceof Date) {
         return ((Date)value).toString().getBytes();
      } else if (value instanceof Time) {
         return ((Time)value).toString().getBytes();
      } else if (value instanceof Double) {
         return Double.toString((Double)value).getBytes();
      } else if (value instanceof Float) {
         return Float.toString((Float)value).getBytes();
      } else if (value instanceof String) {
         return ((String)value).getBytes();
      } else if (value instanceof Timestamp) {
         return ((Timestamp)value).toString().getBytes();
      } else {
         OUT.log(Level.FINE, "Unsupported Type :: Input Value : [{0}], hence returning NULL", value);
         return "\\N".getBytes();
      }
   }

   @Override
   public int fileBackup(String backupDir, String backupFileName, List<String> directoriesToBeArchived, String versionHandlerName, Properties prefProps) throws Exception {
      return this.getBackupHandler()
         .doFileBackup(backupDir, backupFileName, directoriesToBeArchived, versionHandlerName, prefProps)
         .getBackupStatus()
         .getValue();
   }

   public boolean getIsAutoQuoteEnabled() {
      return isAutoQuoteEnabled;
   }

   @Override
   public RestoreHandler getRestoreHandler() {
      try {
         if (this.restoreHandler == null) {
            String restoreHandlerClass = null;
            if (this.dbProps == null) {
               restoreHandlerClass = this.getRestoreHandlerClassName();
            } else {
               restoreHandlerClass = this.getDBProps().getProperty("restorehandler", this.getRestoreHandlerClassName());
            }

            if (restoreHandlerClass != null && !restoreHandlerClass.equals("")) {
               this.restoreHandler = (RestoreHandler)Thread.currentThread().getContextClassLoader().loadClass(restoreHandlerClass).newInstance();
               ((AbstractRestoreHandler)this.restoreHandler).initDBAdapter(this);
               ((AbstractRestoreHandler)this.restoreHandler).initDBInitializer(this.getDBInitializer());
               ((AbstractRestoreHandler)this.restoreHandler).initSQLGenerator(this.sqlGen);
               ((AbstractRestoreHandler)this.restoreHandler).initDataSource(this.datasource);
               ((AbstractRestoreHandler)this.restoreHandler).initialize(this.getDBProps());
            }
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return this.restoreHandler;
   }

   @Override
   public boolean isBundledDB() {
      return false;
   }

   public boolean isLoopbackAddress() {
      InetAddress specifiedAddress = null;

      try {
         specifiedAddress = InetAddress.getByName(this.getDBProps().getProperty("Server"));
      } catch (UnknownHostException var3) {
         var3.printStackTrace();
      }

      return specifiedAddress == null || specifiedAddress.isLoopbackAddress();
   }

   protected String getBackupHandlerClassName() {
      throw new UnsupportedOperationException("No Specific Backup Handler");
   }

   protected String getRestoreHandlerClassName() {
      throw new UnsupportedOperationException("No Specific Restore Handler");
   }

   @Override
   public ResultSet getFKMetaData(Connection connection, String tableName) throws SQLException {
      return connection.getMetaData().getImportedKeys(connection.getCatalog(), this.getCurrentSchema(connection), tableName);
   }

   protected ResultSet getColumnNamesFromDB(DatabaseMetaData metaData, String schemaName, String tableName) throws SQLException {
      return metaData.getColumns(null, schemaName, tableName, "%");
   }

   @Override
   public List<String> getColumnNamesFromDB(String tableName, String columnPattern, DatabaseMetaData metaData) throws SQLException {
      ResultSet rs = null;

      Object var7;
      try {
         String escapedTableName = tableName.replace("_", metaData.getSearchStringEscape() + "_");
         rs = metaData.getColumns(null, null, escapedTableName, columnPattern);
         List<String> columnNamesDB = new ArrayList<>();

         while (rs.next()) {
            columnNamesDB.add(rs.getString(4));
         }

         var7 = columnNamesDB;
      } finally {
         if (rs != null) {
            rs.close();
         }
      }

      return (List<String>)var7;
   }

   @Override
   public String getDBSpecificExceptionSorterName() {
      return "com.adventnet.db.adapter.BaseExceptionSorter";
   }

   @Override
   public PreparedStatement createInsertStatement(String tableName, Connection conn) throws MetaDataException, QueryConstructionException, SQLException {
      String insertSQL = this.sqlGen.getSQLForBatchInsert(tableName);
      PreparedStatement ps = null;
      if (insertSQL != null) {
         ps = conn.prepareStatement(insertSQL);
      }

      return ps;
   }

   @Override
   public PreparedStatement createUpdateStatement(String tableName, int[] changedIndexes, List<Object> rowValues, Connection conn) throws SQLException, MetaDataException, QueryConstructionException {
      String updateSQL = this.sqlGen.getSQLForBatchUpdate(tableName, changedIndexes, rowValues);
      PreparedStatement ps = null;
      if (updateSQL != null) {
         ps = conn.prepareStatement(updateSQL);
      }

      return ps;
   }

   @Override
   public PreparedStatement createUpdateStatement(UpdateQuery query, Connection conn) throws SQLException, MetaDataException, QueryConstructionException {
      DCAdapter dcAdapter = this.getDCAdapterForTable(query.getTableName());
      UpdateQuery modifiedQuery = null;
      if (dcAdapter != null) {
         modifiedQuery = dcAdapter.getModifiedUpdateQuery(query);
      } else {
         modifiedQuery = query;
      }

      String updateSQL = this.sqlGen.getSQLForBatchUpdate(modifiedQuery);
      PreparedStatement ps = null;
      if (updateSQL != null) {
         ps = conn.prepareStatement(updateSQL);
      }

      return ps;
   }

   @Override
   public boolean executeDelete(String tableName, Criteria cri, Connection conn) throws SQLException, QueryConstructionException {
      String deleteSQL = null;
      Statement stmt = null;

      boolean var7;
      try {
         List tabList = new ArrayList();
         tabList.add(Table.getTable(tableName));
         QueryUtil.setTypeForCriteria(cri, tabList);
         deleteSQL = this.sqlGen.getSQLForDelete(tableName, cri);
         if (deleteSQL == null) {
            return false;
         }

         OUT.log(Level.FINEST, "Executing delete SQL: {0}", deleteSQL);
         stmt = conn.createStatement();
         var7 = this.executeUpdate(stmt, deleteSQL) > 0;
      } finally {
         if (stmt != null) {
            stmt.close();
         }
      }

      return var7;
   }

   @Override
   public boolean hasPermissionForBackup(Connection conn) throws Exception {
      throw new UnsupportedOperationException("This method is not implemented for the current DB. This should be implemented DB specifically");
   }

   @Override
   public boolean hasPermissionForRestore(Connection conn) throws Exception {
      throw new UnsupportedOperationException("This method is not implemented for the current DB. This should be implemented DB specifically");
   }

   @Override
   public long getSizeOfDB(Connection conn) {
      throw new UnsupportedOperationException("This method is not implemented for the current DB. This should be implemented DB specifically");
   }

   @Override
   public String getDBSystemProperty(Connection conn, String property) throws SQLException, QueryConstructionException {
      throw new UnsupportedOperationException("This method is not implemented for the current DB. This should be implemented DB specifically");
   }

   protected void initDCAdapters() {
      this.dcTypeVsAdapter = new HashMap<>();
      List<String> dcTypes = DCManager.getDCTypes();

      for (int i = 0; i < dcTypes.size(); i++) {
         Properties p = DCManager.getProps(dcTypes.get(i) + "." + this.getDBType());
         if (p != null && p.getProperty("dcadapter") != null) {
            DCAdapter dcAdapter = null;

            try {
               dcAdapter = (DCAdapter)Thread.currentThread().getContextClassLoader().loadClass(p.getProperty("dcadapter")).newInstance();
            } catch (ClassNotFoundException var6) {
               throw new IllegalArgumentException(var6.getMessage(), var6);
            } catch (Exception var7) {
               var7.printStackTrace();
               OUT.log(Level.SEVERE, "Error while trying to instantiate DCAdapter for dc type :: {0} with exception {1}", new Object[]{dcTypes.get(i), var7});
            }

            dcAdapter.initDBAdapter(this);
            this.dcTypeVsAdapter.put(dcTypes.get(i), dcAdapter);
         }
      }
   }

   @Override
   public DCAdapter getDCAdapterForTable(String tableName) {
      return this.getDCAdapter(this.getDCTypeForTable(tableName));
   }

   protected String getDCTypeForTable(String tableName) {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName).getDynamicColumnType();
      } catch (MetaDataException var3) {
         throw new IllegalArgumentException("Problem while fetching dynamic column type for given table :: " + tableName, var3);
      }
   }

   @Override
   public DCAdapter getDCAdapter(String dcType) {
      return dcType == null ? null : this.dcTypeVsAdapter.get(dcType);
   }

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, Map<String, Integer> sqlTypes, Map<String, Object> value, String dcType) throws SQLException {
      if (dcType != null) {
         this.getDCAdapter(dcType).setValue(ps, columnIndex, sqlTypes, value);
      } else {
         this.setValue(ps, columnIndex, sqlTypes.get(sqlTypes.keySet().iterator().next()), value);
      }
   }

   @Override
   public void logDatabaseDetails() {
      DBInitializer dbInitializer = this.getDBInitializer();

      try {
         OUT.log(Level.INFO, "DB Version            :: " + dbInitializer.getVersion());
         OUT.log(Level.INFO, "DB Architecture       :: " + dbInitializer.getDBArchitecture());
         OUT.log(Level.INFO, "DB Data Directory     :: " + dbInitializer.getDBDataDirectory());
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   @Override
   public String getDBType() {
      return "";
   }

   protected String getDBSpecificSQLModifierName() throws Exception {
      throw new UnsupportedOperationException("JDBCAdapter :: No Specific SQLModifier");
   }

   @Override
   public SQLModifier getSQLModifier() {
      return this.sqlModifier;
   }

   @Override
   public String getDBSpecificAbortHandlerName() {
      return null;
   }

   @Override
   public boolean changePassword(String userName, String oldPassword, String newPassword, Connection c) throws SQLException {
      throw new RuntimeException("Implementation should be DB Specific.");
   }

   @Override
   public boolean isReadOnly(Connection connection) throws Exception {
      return false;
   }

   @Override
   public Statement createReadOnlyStatement(Connection conn) throws SQLException {
      return this.createStatement(conn, 0);
   }

   @Override
   public void setValuesForPreparedStatementSelect(PreparedStatement ps, SelectQuery sq, Object[] values) throws SQLException, QueryConstructionException {
      int[] indices = new int[]{-999, -999};
      Object[] criValues = null;
      if (PersistenceInitializer.onSAS()) {
         int length = values.length + 4;
         criValues = new Object[length];
         int index = values.length;
         Map userDataRange = new HashMap();
         this.sqlGen.fillUserDataRange(userDataRange);
         Object globalStartId = userDataRange.get("global_start_id");
         Object globalEndId = userDataRange.get("global_end_id");
         Object sasStartId = userDataRange.get("sas_start_id");
         Object sasEndId = userDataRange.get("sas_end_id");
         criValues[index++] = sasStartId;
         criValues[index++] = sasEndId;
         criValues[index++] = globalStartId;
         criValues[index++] = globalEndId;
      } else {
         criValues = values;
      }

      this.setValuesForCriteria(ps, sq.getCriteria(), criValues, indices);
      if (criValues.length > indices[0]) {
         throw new IllegalArgumentException("The number of values given are more than prepared statement constants.");
      }
   }

   @Override
   public void setValuesForCriteria(PreparedStatement ps, Criteria cri, Object[] values, int[] indices) throws SQLException, QueryConstructionException {
      if (indices[0] == -999) {
         indices[0] = 0;
         indices[1] = 1;
      }

      if (cri.getLeftCriteria() == null && cri.getRightCriteria() == null) {
         if (cri.getValue() == QueryConstants.PREPARED_STMT_CONST) {
            if (indices[0] > values.length - 1) {
               throw new IllegalArgumentException("The number of values given are less than prepared statement constants.");
            }

            Object value = values[indices[0]++];
            int comparator = cri.getComparator();
            int type = cri.getColumn().getType();
            Column column = cri.getColumn();
            String datatype = column.getDataType();
            if (datatype != null && datatype.equals("CHAR")) {
               type = 1;
            }

            if (type == 6 && (comparator == 0 || comparator == 1)) {
               type = 1;
            }

            if (comparator != 14 && comparator != 15) {
               if (datatype != null && DataTypeUtil.isUDT(column.getDataType())) {
                  DataTypeDefinition dtd = DataTypeManager.getDataTypeDefinition(column.getDataType());
                  type = dtd.getDTAdapter(this.getDBType()).getJavaSQLTypeForCriteriaValue();

                  try {
                     dtd.getMeta().validateCriteriaInput(column, value, cri.getComparator(), cri.isCaseSensitive());
                  } catch (Exception var15) {
                     throw new QueryConstructionException("Exception while validating criteria input: " + var15);
                  }

                  try {
                     ColumnDefinition cd = column.getDefinition();
                     if (cd != null) {
                        value = dtd.getDTTransformer(this.getDBType()).transform(cd.getTableName(), cd.getColumnName(), value, cd.getDataType());
                     }
                  } catch (Exception var14) {
                     throw new QueryConstructionException("Exception while transforming data.", var14);
                  }
               }

               value = this.sqlGen.getValueString(value.toString(), cri.getColumn(), cri.getComparator(), true, cri.isCaseSensitive());
               ps.setObject((int)(indices[1]++), value, type);
            } else {
               if (Array.getLength(value) != 2) {
                  throw new QueryConstructionException("BETWEEN or NOT_BETWEEN comparator should have an array input with length 2.");
               }

               Object from = Array.get(value, 0);
               Object to = Array.get(value, 1);
               if (datatype != null && DataTypeUtil.isUDT(column.getDataType())) {
                  DataTypeDefinition dtd = DataTypeManager.getDataTypeDefinition(column.getDataType());
                  type = dtd.getDTAdapter(this.getDBType()).getJavaSQLTypeForCriteriaValue();

                  try {
                     dtd.getMeta().validateCriteriaInput(column, value, cri.getComparator(), cri.isCaseSensitive());
                  } catch (Exception var16) {
                     throw new QueryConstructionException("Exception while validating criteria input: " + var16);
                  }

                  try {
                     ColumnDefinition cd = column.getDefinition();
                     if (cd != null) {
                        from = dtd.getDTTransformer(this.getDBType()).transform(cd.getTableName(), cd.getColumnName(), from, cd.getDataType());
                        to = dtd.getDTTransformer(this.getDBType()).transform(cd.getTableName(), cd.getColumnName(), to, cd.getDataType());
                     }
                  } catch (Exception var17) {
                     throw new QueryConstructionException("Exception while transforming data.", var17);
                  }

                  ps.setObject((int)(indices[1]++), from, type);
                  ps.setObject((int)(indices[1]++), to, type);
               } else {
                  from = this.sqlGen.getValueString(Array.get(value, 0).toString(), cri.getColumn(), cri.getComparator(), true, cri.isCaseSensitive());
                  to = this.sqlGen.getValueString(Array.get(value, 1).toString(), cri.getColumn(), cri.getComparator(), true, cri.isCaseSensitive());
                  ps.setObject((int)(indices[1]++), from, type);
                  ps.setObject((int)(indices[1]++), to, type);
               }
            }
         }
      } else {
         if (cri.getLeftCriteria() != null) {
            this.setValuesForCriteria(ps, cri.getLeftCriteria(), values, indices);
         }

         if (cri.getRightCriteria() != null) {
            this.setValuesForCriteria(ps, cri.getRightCriteria(), values, indices);
         }
      }
   }

   @Override
   public PreparedStatement createInsertPreparedStatement(
      TableDefinition td,
      String[] columnNames,
      List<Object[]> rowsValues,
      int numOfRows,
      InsertQueryImpl.Condition onDuplicateCondition,
      Connection conn,
      boolean hasDifferentPatternRowValues
   ) throws QueryConstructionException, SQLException {
      List<Map<Column, Object>> insertColumnsMapList = new ArrayList<>(numOfRows);
      Map<Column, Object> insertColumnsMap = null;

      for (Object[] eachrowValues : rowsValues) {
         if (hasDifferentPatternRowValues || insertColumnsMap == null) {
            insertColumnsMap = this.getInsertColumnsMapOfRow(td, columnNames, eachrowValues);
            insertColumnsMapList.add(insertColumnsMap);
         }
      }

      if (!hasDifferentPatternRowValues) {
         insertColumnsMapList.add(insertColumnsMap);
      }

      String insertSQL = this.sqlGen
         .getSQLForInsert(td.getTableName(), columnNames, insertColumnsMapList, numOfRows, onDuplicateCondition, hasDifferentPatternRowValues);
      OUT.log(Level.FINE, "SQL of Insert for PreparedStatement: {0}", insertSQL);
      return conn.prepareStatement(insertSQL);
   }

   protected Map<Column, Object> getInsertColumnsMapOfRow(TableDefinition td, String[] columnNames, Object[] rowValues) throws QueryConstructionException {
      LinkedHashMap insertColumnsMap = new LinkedHashMap();

      for (int i = 0; i < columnNames.length; i++) {
         String columnName = columnNames[i];
         Column column = Column.getColumn(td.getTableName(), columnName);
         ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
         column.setDefinition(cd);
         column.setDataType(cd.getDataType());
         Object value = rowValues[i];
         if (value instanceof Function) {
            Map<String, Object> valueType = new HashMap<>();
            valueType.put("ValueType", "PreparedStatement");
            valueType.put("ActualValue", value);
            insertColumnsMap.put(column, valueType);
         } else {
            insertColumnsMap.put(column, QueryConstants.PREPARED_STMT_CONST);
         }
      }

      return insertColumnsMap;
   }

   @Override
   public Statement createInsertStatement(
      String tableName, String[] columnNames, SelectQuery query, InsertQueryImpl.Condition condition, Connection conn, TableDefinition td
   ) throws QueryConstructionException, SQLException {
      String insertSQL = this.sqlGen.getSQLForInsert(tableName, columnNames, query, condition, td);
      Statement stmt = conn.createStatement();
      stmt.addBatch(insertSQL);
      return stmt;
   }
}
