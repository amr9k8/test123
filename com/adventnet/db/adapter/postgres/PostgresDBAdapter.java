package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.BulkInsertObject;
import com.adventnet.db.adapter.DBInitializer;
import com.adventnet.db.adapter.DCAdapter;
import com.adventnet.db.adapter.Jdbc20DBAdapter;
import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.BulkLoadStatementGenerator;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.ErrorCodes;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.zoho.conf.Configuration;
import com.zoho.cp.LogicalConnection;
import com.zoho.framework.io.DataBufferStream;
import com.zoho.mickey.api.DataTypeUtil;
import com.zoho.mickey.db.postgres.PostgresSQLModifier;
import com.zoho.mickey.exception.DataBaseException;
import com.zoho.mickey.tools.CreateDBUser;
import com.zoho.mickey.tools.postgres.CreatePostgresDBUser;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.net.ConnectException;
import java.nio.file.Paths;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;
import org.postgresql.copy.CopyManager;
import org.postgresql.core.BaseConnection;

public class PostgresDBAdapter extends Jdbc20DBAdapter {
   DefaultPostgresDBInitializer pgInitializer = null;
   private static final Logger OUT = Logger.getLogger(PostgresDBAdapter.class.getName());
   private static final String SEPARATOR = File.separator;
   private static final String DEFAULT_ENCRYPT_ALGO = "aes256";
   private static final String DEFAULT_ENCRYPT_S2KMODE = "1";
   private static final String DEFAULT_EXTENSION_SCHEMA = "public";
   protected Set<String> reservedKeyWords = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
   private Class<?> resultSetAdapterClass = null;
   private String extensionSchema = "public";
   private static final byte[] NULL = "\\N".getBytes();
   private static final byte[] APPEND_HEX = "\\\\x".getBytes();
   private static final char[] HEXARRAY = "0123456789ABCDEF".toCharArray();

   private void initDBInitializer(Properties props) {
      if (this.pgInitializer == null) {
         String dbInitializerClassName = props.getProperty("dbinitializer", null);
         if (dbInitializerClassName != null && !dbInitializerClassName.equals("")) {
            OUT.log(Level.INFO, "DBInitializer class name specified ::: {0}", dbInitializerClassName);

            try {
               this.pgInitializer = (DefaultPostgresDBInitializer)Thread.currentThread()
                  .getContextClassLoader()
                  .loadClass(dbInitializerClassName)
                  .newInstance();
            } catch (Exception var4) {
               OUT.log(
                  Level.SEVERE, "Exception occured while initializing DBInitializer :::: {0} \n Exception : {1}", new Object[]{dbInitializerClassName, var4}
               );
            }
         } else {
            this.pgInitializer = new DefaultPostgresDBInitializer();
         }

         this.pgInitializer.initialize(props);
      }
   }

   @Override
   public void initialize(Properties props) {
      super.initialize(props);
      isAutoQuoteEnabled = Boolean.valueOf(props.getProperty("AUTO_QUOTE_IDENTIFIERS", "false"));
      ((PostgresSQLGenerator)this.sqlGen).setAutoQuote(isAutoQuoteEnabled);
      if (!isAutoQuoteEnabled) {
         this.reservedKeyWords.addAll(this.getListFromIdentifierFile());
         ((PostgresSQLGenerator)this.sqlGen).addReservedKeyWords(this.reservedKeyWords);
      }

      PostgresSQLGenerator pgsqlGen = (PostgresSQLGenerator)this.sqlGen;
      String encryptAlgo = props.getProperty("encryption.algo", "aes256");
      pgsqlGen.setEncryptionAlgorithm(encryptAlgo);
      String encryptS2kMode = props.getProperty("encryption.s2kmode", "1");
      pgsqlGen.setEncryptionS2kMode(encryptS2kMode);
      String extensionSchema = props.getProperty("extension.schema", "public");
      this.extensionSchema = extensionSchema;
      pgsqlGen.setExtensionSchema(extensionSchema);
      String dbServiceName = props.getProperty("dbservicename", null);
      this.initDBInitializer(props);
      if (dbServiceName != null) {
         DefaultPostgresDBInitializer.dbServiceName = dbServiceName;
      }

      PostgresConfUtil.setDBInitializer(this.pgInitializer);
      if (props.getProperty("db.default.authmode", "md5").equalsIgnoreCase("trust")) {
         throw new IllegalArgumentException("Default Auth Mode cannot be trust");
      } else {
         PostgresConfUtil.setDefaultAuthMode(props.getProperty("db.default.authmode", "md5"));
         String resultSetAdapter = props.getProperty("resultsetadapter", "com.adventnet.db.adapter.postgres.PostgresResultSetAdapter");

         try {
            this.resultSetAdapterClass = Thread.currentThread().getContextClassLoader().loadClass(resultSetAdapter);
         } catch (ClassNotFoundException var9) {
            var9.printStackTrace();
            OUT.log(Level.SEVERE, "Error while loading class: " + resultSetAdapter);
         }
      }
   }

   @Override
   protected void setDefaultDBHome() {
      System.setProperty("db.home", SERVER_HOME + SEPARATOR + "pgsql");
   }

   /** @deprecated */
   @Override
   protected ResultSet getTablesFromDB(DatabaseMetaData metaData) throws SQLException {
      return this.getTablesFromDB(metaData, metaData.getUserName());
   }

   @Override
   protected ResultSet getTablesFromDB(DatabaseMetaData metaData, String schemaName) throws SQLException {
      return metaData.getTables(null, null, "%", new String[]{"TABLE"});
   }

   @Override
   public void dropTable(Statement stmt, String tableName, boolean cascade, List relatedTables) throws SQLException {
      try {
         String dropSQL = this.sqlGen.getSQLForDrop(tableName, cascade);
         this.execute(stmt, dropSQL);
      } catch (QueryConstructionException var6) {
         throw new SQLException(var6.getMessage());
      }
   }

   public void dropTable(Statement stmt, String tableName, boolean ifExists, boolean cascade, List relatedTables) throws SQLException {
      try {
         String dropSQL = this.sqlGen.getSQLForDrop(tableName, ifExists, cascade);
         this.execute(stmt, dropSQL);
      } catch (QueryConstructionException var7) {
         throw new SQLException(var7.getMessage());
      }
   }

   @Override
   public void createTable(Statement stmt, String createSQL, List relatedTables) throws SQLException {
      OUT.log(Level.FINER, "In PostgresDBAdapter createSQL : {0}", createSQL);
      this.execute(stmt, createSQL);
   }

   @Override
   public void createTable(Statement stmt, TableDefinition tabDefn, String createTableOptions, List relatedTables) throws SQLException {
      if (!tabDefn.creatable()) {
         OUT.log(Level.INFO, "Not creating the table :: [{0}], since it is specified as CREATETABLE false.", tabDefn.getTableName());
      } else {
         try {
            String createSQL = this.sqlGen.getSQLForCreateTable(tabDefn, createTableOptions);
            this.createTable(stmt, createSQL, relatedTables);
            if (tabDefn.getPhysicalColumns() != null && !tabDefn.getPhysicalColumns().isEmpty()) {
               List<ColumnDefinition> dyCols = new ArrayList<>(tabDefn.getDynamicColumnList().size());

               for (int i = 0; i < tabDefn.getDynamicColumnList().size(); i++) {
                  dyCols.add(new ColumnDefinition());
               }

               Collections.copy(dyCols, tabDefn.getDynamicColumnList());

               for (ColumnDefinition cd : dyCols) {
                  tabDefn.removeColumnDefinition(cd.getColumnName());
               }

               for (ColumnDefinition cd : dyCols) {
                  AlterTableQuery atq = new AlterTableQueryImpl(tabDefn.getTableName());
                  atq.addDynamicColumn(cd);
                  atq.setTableDefinition(tabDefn);
                  this.alterTable(stmt.getConnection(), atq);
                  tabDefn.addColumnDefinition(cd);
               }
            }
         } catch (QueryConstructionException var10) {
            throw new SQLException(var10.getMessage());
         }
      }
   }

   @Override
   protected String getUniqueKeyName(String ukName) {
      return ukName;
   }

   @Override
   public void alterTable(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      boolean isCommitRequired = false;
      boolean isExececuted = false;
      Statement statement = null;

      try {
         int operationType = alterTableQuery.getAlterOperations().get(0).getOperationType();
         DCAdapter dcAdapter = null;
         if (operationType != 19 && operationType != 20 && operationType != 22 && operationType != 21 && operationType != 18) {
            if (!connection.getAutoCommit()) {
               throw new SQLException("Cannot excute AlterTableQuery in the transaction block");
            }

            connection.setAutoCommit(false);
            isCommitRequired = true;
         } else if (operationType != 18) {
            dcAdapter = this.getDCAdapterForTable(alterTableQuery.getTableName());
            if (dcAdapter == null) {
               throw new MetaDataException("No dynamic column handler defined");
            }
         }

         this.validateAlterTableQuery(connection, alterTableQuery);
         switch (operationType) {
            case 18:
               this.handleTableAttributesChange(connection, alterTableQuery.getAlterOperations().get(0));
               break;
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
               StringBuilder alterSQL = new StringBuilder();
               alterSQL.append(this.sqlGen.getSQLForAlterTable(alterTableQuery));
               Map columnVsConstraintName = this.getCitextColumnVsConstraintName(alterTableQuery.getTableName(), connection);
               String alterCheckConstraintSql = ((PostgresSQLGenerator)this.sqlGen)
                  .getSQLForAlterMaxSizeCheckConstraint(alterTableQuery, columnVsConstraintName);
               OUT.log(Level.FINE, "checkConstraint change query :: {0}", alterCheckConstraintSql);
               alterSQL.append(alterCheckConstraintSql);
               this.checkForDuplicateUK(connection, alterTableQuery, alterSQL);
               OUT.log(Level.FINE, "Going to exceute alter sql  :: {0}", alterSQL);
               statement = connection.createStatement();
               this.executeAndcheck(statement, alterSQL.toString());
               if (isCommitRequired) {
                  connection.commit();
                  connection.setAutoCommit(true);
               }

               isExececuted = true;
         }
      } catch (MetaDataException var15) {
         throw new IllegalArgumentException(var15);
      } catch (Exception var16) {
         SQLException sqle = new SQLException(var16.getMessage());
         sqle.initCause(var16);
         throw sqle;
      } finally {
         if (statement != null) {
            statement.close();
         }

         if (!isExececuted && isCommitRequired) {
            connection.rollback();
            connection.setAutoCommit(true);
         }
      }
   }

   protected void checkForDuplicateUK(Connection c, AlterTableQuery atq, StringBuilder alterSQL) throws SQLException, MetaDataException, QueryConstructionException {
      for (AlterOperation ao : atq.getAlterOperations()) {
         if (ao.getOperationType() == 5) {
            String ukName = (String)ao.getAlterObject();
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(atq.getTableName());
            List<UniqueKeyDefinition> uks = td.getUniqueKeys();
            if (uks != null) {
               UniqueKeyDefinition actualUK = td.getUniqueKeyDefinitionByName(ukName);
               if (actualUK != null) {
                  for (UniqueKeyDefinition uk : uks) {
                     if (uk.getColumns().equals(actualUK.getColumns()) && !uk.getName().equals(ukName)) {
                        DatabaseMetaData metaData = c.getMetaData();
                        String dbSpecificTableName = this.sqlGen.getDBSpecificTableName(atq.getTableName());
                        if (dbSpecificTableName.equals(atq.getTableName())) {
                           dbSpecificTableName = dbSpecificTableName.toLowerCase(Locale.ENGLISH);
                        }

                        boolean isUKPresentInDB = false;
                        ResultSet rs = null;

                        try {
                           rs = metaData.getIndexInfo(null, null, dbSpecificTableName, true, true);

                           while (rs.next()) {
                              String constrintName = rs.getString("INDEX_NAME");
                              if (constrintName.equalsIgnoreCase(uk.getName())) {
                                 isUKPresentInDB = true;
                                 break;
                              }
                           }
                        } finally {
                           if (rs != null) {
                              rs.close();
                           }
                        }

                        if (!isUKPresentInDB) {
                           OUT.log(
                              Level.INFO,
                              "Creating duplicate UK(\"{0}\"), which not exists in DB now, as this UK not got created during table creation(Hint : duplicate UK constraint).",
                              uk.getName()
                           );
                           AlterTableQuery newAtq = new AlterTableQueryImpl(atq.getTableName());
                           newAtq.addUniqueKey(uk);
                           alterSQL.append(";");
                           alterSQL.append(this.sqlGen.getSQLForAlterTable(newAtq));
                           break;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   public void connectTo(Connection connection, String dbName) throws SQLException {
      connection.setCatalog(dbName);
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String passWord) throws SQLException {
      Statement stmt = connection.createStatement();

      try {
         this.execute(stmt, "CREATE DATABASE \"" + dbName + "\"");
      } finally {
         stmt.close();
      }
   }

   @Override
   public String getDefaultDB(Connection connection) throws SQLException {
      String url = connection.getMetaData().getURL();
      return url.substring(url.lastIndexOf("/") + 1, url.length());
   }

   @Override
   public String getDBName(Connection connection) throws SQLException {
      return connection.getCatalog();
   }

   @Override
   protected ResultSetAdapter getResultSetAdapter(ResultSet rs) throws SQLException {
      ResultSetAdapter ra = null;

      try {
         ra = (ResultSetAdapter)this.resultSetAdapterClass.getConstructor(ResultSet.class).newInstance(rs);
      } catch (NoSuchMethodException var4) {
         var4.printStackTrace();
         throw new SQLException("Error while getting constructor for class: " + this.resultSetAdapterClass, var4);
      } catch (InstantiationException | IllegalAccessException | InvocationTargetException var5) {
         var5.printStackTrace();
         throw new SQLException("Error while getting instance of class: " + this.resultSetAdapterClass, var5);
      }

      ra.setRangeHandled(true);
      return ra;
   }

   @Override
   public Map splitConnectionURL(String connectionURL) {
      Map properties = super.splitConnectionURL(connectionURL);
      if (properties.get("Port") == null) {
         properties.put("Port", new Integer(5432));
      }

      return properties;
   }

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, int sqlType, Object value) throws SQLException {
      try {
         if (sqlType == 2004) {
            if (value != null && value instanceof InputStream) {
               InputStream stream = (InputStream)value;
               ps.setBinaryStream(columnIndex, stream, stream.available());
            } else if (value instanceof String) {
               ps.setBytes(columnIndex, ((String)value).getBytes());
            } else {
               ps.setBytes(columnIndex, (byte[])value);
            }
         } else if (value != null && !(value instanceof Column)) {
            ps.setObject(columnIndex, value, sqlType);
         } else {
            super.setValue(ps, columnIndex, sqlType, value);
         }
      } catch (IOException var7) {
         SQLException sqle = new SQLException(var7.getMessage());
         sqle.initCause(var7);
         throw sqle;
      }
   }

   @Override
   public void dropAllTables(Connection connection, boolean onlyProductTables) throws SQLException, MetaDataException {
      if (onlyProductTables) {
         super.dropAllTables(connection, onlyProductTables);
      } else {
         List tables = new ArrayList(this.getTables(connection));
         if (tables.size() > 0) {
            List tablesNotDropped = null;
            Statement stmt = null;

            try {
               stmt = connection.createStatement();

               do {
                  List var23 = new ArrayList();
                  int size = tables.size();

                  for (int k = 0; k < size; k++) {
                     String tableName = (String)tables.get(k);
                     String dropSQL = null;

                     try {
                        dropSQL = this.sqlGen.getSQLForDrop(tableName, true);
                        this.execute(stmt, dropSQL);
                        this.printInConsole("Dropped table " + tableName, k % 50 == 0 && k != 0);
                     } catch (SQLException var20) {
                        var23.add(tableName);
                     }
                  }

                  ConsoleOut.println("");
                  tables = new ArrayList(var23);
               } while (tables.size() != 0);
            } catch (Exception var21) {
               var21.printStackTrace();
            } finally {
               try {
                  if (stmt != null) {
                     stmt.close();
                  }
               } catch (Exception var19) {
                  var19.printStackTrace();
               }
            }
         } else {
            OUT.info("No Tables found in the specified DB.");
         }
      }
   }

   @Override
   public DBInitializer getDBInitializer() {
      return this.pgInitializer;
   }

   @Override
   public boolean startDB(String connectionURL, String userName, String password) throws Exception {
      Map properties = this.splitConnectionURL(connectionURL);
      String host = (String)properties.get("Server");
      Integer port = (Integer)properties.get("Port");
      this.pgInitializer.checkForPgIsReadybinary();
      return this.getDBInitializer().startDBServer(port, host, userName, password);
   }

   @Override
   public void setUpDB(String connectionURL, String userName, String password) throws IOException {
      Map properties = this.splitConnectionURL(connectionURL);
      String host = (String)properties.get("Server");
      Integer port = (Integer)properties.get("Port");
      String dbName = (String)properties.get("DBName");
      String postgresConfFilePath = this.buildString(this.pgInitializer.dbhome, File.separator, "data", File.separator, "postgresql.conf");
      String dbParamsFile = PersistenceInitializer.getDBParamsFilePath();
      if (this.pgInitializer.hasDBService()) {
         int portInPostgresConf = this.getPortFromPostgresConf(postgresConfFilePath);
         if (port != portInPostgresConf) {
            throw new IOException(
               "The port ["
                  + port
                  + "] specified in "
                  + dbParamsFile
                  + " is different from "
                  + postgresConfFilePath
                  + " port ["
                  + portInPostgresConf
                  + "]. Please correct the port"
            );
         }
      }

      this.pgInitializer.checkForPgIsReadybinary();
      this.pgInitializer = (DefaultPostgresDBInitializer)this.getDBInitializer();
      boolean serverRunning = this.pgInitializer.checkServerStatus(host, port, userName);
      if (serverRunning) {
         try {
            this.pgInitializer.validateDataDirectory(host, port, userName, password);
            OUT.log(Level.INFO, "DB server already running in :: {0}", this.pgInitializer.dbhome);

            try {
               this.createVersionFile(port, host, userName, password, "postgres");
            } catch (IOException var15) {
               OUT.log(Level.INFO, "Problem while creating version file");
            }

            return;
         } catch (Exception var16) {
            if (Configuration.getString("useAvailableDBPort", "false").equals("false")) {
               throw new ConnectException("Unable to start Postgres server on port " + port + ", since another instance of postgres is running in this port.");
            }

            port = DBInitializer.checkAndChangeDBPort(PersistenceInitializer.getDBParamsFilePath(), -1);
            System.setProperty("generate.dbparams", "true");
            this.startAndCheckDBServer(connectionURL, userName, password, port);

            try {
               this.createVersionFile(port, host, userName, password, "postgres");
            } catch (IOException var14) {
               OUT.log(Level.INFO, "Problem while creating version file");
            }
         }
      } else {
         this.startAndCheckDBServer(connectionURL, userName, password, port);

         try {
            String newPassword = PersistenceInitializer.getDBProps(PersistenceInitializer.getDBParamsFilePath()).getProperty("password");
            this.createVersionFile(port, host, userName, newPassword, "postgres");
         } catch (Exception var13) {
            OUT.log(Level.INFO, "Problem while creating version file");
         }
      }
   }

   protected void startAndCheckDBServer(String connectionURL, String userName, String password, int port) throws IOException {
      Map properties = this.splitConnectionURL(connectionURL);
      String host = (String)properties.get("Server");
      this.pgInitializer.startDBServer(port, host, userName, password);
      if (PostgresConfUtil.isDefaultModeTrust("127.0.0.1/32", "all")) {
         throw new IllegalArgumentException("Auth Mode cannot be trust. Kindly change and restart");
      } else {
         boolean generate = Boolean.parseBoolean(System.getProperty("gen.db.password", "true"));
         String generatedPassword = PersistenceUtil.generateRandomPassword();
         String superUserKey = "superuser_pass";
         String superUserPassword = this.getDBProps().getProperty(superUserKey);

         try {
            Map connectionURLProps = this.splitConnectionURL(connectionURL);
            String dbReadyToAcceptConnection = connectionURL.replaceAll((String)connectionURLProps.get("DBName"), "template1");
            if (superUserPassword != null && !superUserPassword.isEmpty()) {
               superUserPassword = PersistenceUtil.getDBPasswordProvider(this.getDBType()).getPassword(superUserPassword);

               try (Connection connection = DriverManager.getConnection(dbReadyToAcceptConnection, "postgres", superUserPassword)) {
                  if (this.isRole(connection, "rolcanlogin", userName)) {
                     OUT.log(Level.SEVERE, "Role {0} already exists", userName);
                     if (userName.equalsIgnoreCase(password) && generate) {
                        try (Connection connection1 = DriverManager.getConnection(dbReadyToAcceptConnection, userName, password)) {
                           this.changePassword(userName, password, generatedPassword, connection1);
                        }

                        System.setProperty("generate.dbparams", "true");
                        password = generatedPassword;
                        this.dbProps.setProperty("password", generatedPassword);
                        String encryptedPassword = PersistenceUtil.getDBPasswordProvider(this.getDBType()).getEncryptedPassword(generatedPassword);
                        if (!PersistenceUtil.updatePasswordInDBConf(encryptedPassword)) {
                           throw new IOException("Exception occurred while writing new password to database_params.conf");
                        }
                     }
                  } else {
                     String newPassword = password;
                     if (generate && userName.equalsIgnoreCase(password)) {
                        newPassword = PersistenceUtil.generateRandomPassword();
                     }

                     String dbUserCreatorClassName = null;
                     Properties postgresProps = PersistenceInitializer.getConfigurationProps("postgres");
                     if (postgresProps != null) {
                        dbUserCreatorClassName = postgresProps.getProperty("dbusercreator");
                     }

                     if (dbUserCreatorClassName == null) {
                        dbUserCreatorClassName = CreatePostgresDBUser.class.getName();
                     }

                     CreateDBUser createDBUser = (CreateDBUser)Thread.currentThread().getContextClassLoader().loadClass(dbUserCreatorClassName).newInstance();
                     createDBUser.createUser(this, dbReadyToAcceptConnection, "postgres", superUserPassword, userName, newPassword, "default", null);
                     if (generate) {
                        System.setProperty("generate.dbparams", "true");
                        String encryptedPassword = PersistenceUtil.getDBPasswordProvider(this.getDBType()).getEncryptedPassword(newPassword);
                        if (!PersistenceUtil.updatePasswordInDBConf(encryptedPassword)) {
                           throw new IOException("Exception occurred while writing new password to database_params.conf");
                        }
                     }

                     password = newPassword;
                     this.dbProps.setProperty("password", newPassword);
                  }
               }
            } else if (userName.equalsIgnoreCase(password) && generate) {
               try (Connection connectionx = DriverManager.getConnection(dbReadyToAcceptConnection, userName, password)) {
                  this.changePassword(userName, password, generatedPassword, connectionx);
               }

               System.setProperty("generate.dbparams", "true");
               password = generatedPassword;
               this.dbProps.setProperty("password", generatedPassword);
               String encryptedPassword = PersistenceUtil.getDBPasswordProvider(this.getDBType()).getEncryptedPassword(generatedPassword);
               if (!PersistenceUtil.updatePasswordInDBConf(encryptedPassword)) {
                  throw new IOException("Exception occurred while writing new password to database_params.conf");
               }
            }
         } catch (Exception var69) {
            throw new IOException(var69.getMessage(), var69);
         }

         boolean dbReadyToAcceptConnection = this.pgInitializer.isDBReadyToAcceptConnection(port, host, userName, password);
         OUT.log(Level.INFO, "isDBReadyToAcceptConnection returns ::: {0}", dbReadyToAcceptConnection);
         if (!dbReadyToAcceptConnection) {
            throw new IOException("Problem while starting database. Please check pgsql/data/pg_log/ for more details.");
         } else {
            OUT.info("Database server sucessfully started.");
         }
      }
   }

   @Override
   public boolean createDB(String connectionURL, String userName, String password) throws IOException {
      boolean createDB = false;
      Map properties = this.splitConnectionURL(connectionURL);
      String host = (String)properties.get("Server");
      Integer port = (Integer)properties.get("Port");
      String dbName = (String)properties.get("DBName");
      createDB = this.pgInitializer.createDB(port, host, userName, password, dbName);
      OUT.log(Level.INFO, "createDB returns ::: {0}", createDB);
      return createDB;
   }

   @Override
   public void shutDownDB(String connectionURL, String userName, String password) throws IOException {
      Map properties = this.splitConnectionURL(connectionURL);
      Integer port = (Integer)properties.get("Port");
      String host = (String)properties.get("Server");
      if (this.pgInitializer != null) {
         this.pgInitializer.stopDBServer(port, host, userName, password);
      }
   }

   @Override
   public boolean validateVersion(Connection con) {
      try {
         DatabaseMetaData dbm = con.getMetaData();
         OUT.log(Level.INFO, "Postgres version ::: {0}", dbm.getDatabaseProductVersion());
         Float dbVer = new Float(dbm.getDatabaseMajorVersion() + "." + dbm.getDatabaseMinorVersion());
         if (dbVer >= new Float("10")) {
            if (this.isBundledDB() && this.isSuperUser(con)) {
               OUT.log(Level.SEVERE, "The given user is a super user. Try connecting with a normal user.");
               ConsoleOut.println("The given user is a super user. Try connecting with a normal user.");
               return false;
            }

            return super.validateVersion(con);
         }

         OUT.log(
            Level.SEVERE,
            "Trying to connect to an incompatible version, PostgreSQL {0}, Only PostgreSQL versions 10 and above are supported",
            dbm.getDatabaseProductVersion()
         );
         ConsoleOut.println(
            "Trying to connect to an incompatible version, PostgreSQL "
               + dbm.getDatabaseProductVersion()
               + " Only PostgreSQL versions 10 and above are supported"
         );
      } catch (QueryConstructionException | SQLException var4) {
         var4.printStackTrace();
      }

      return false;
   }

   private String buildString(String... args) {
      StringBuilder buffer = new StringBuilder();

      for (String str : args) {
         buffer.append(str);
      }

      return buffer.toString();
   }

   @Override
   public void migrateScharDatatype(List<ColumnDefinition> columnDefinitions) throws SQLException {
   }

   @Override
   public String getIdentifiersFileName() {
      return "pgsql_identifiers.txt";
   }

   @Override
   public void prepareDatabase(Connection conn) throws DataBaseException {
      this.checkAndCreatePostgresExtensions(conn);

      try {
         DatabaseMetaData dbm = conn.getMetaData();
         float shortVersion = new Float(dbm.getDatabaseMajorVersion() + "." + dbm.getDatabaseMinorVersion());
         ((PostgresSQLGenerator)this.sqlGen).setVersion(shortVersion);
      } catch (Exception var4) {
         throw new DataBaseException(1015, var4);
      }
   }

   public void checkAndCreatePostgresExtensions(Connection conn) throws DataBaseException {
      OUT.info("Going to create postgres extensions if not exists ...");

      try (Statement statement = conn.createStatement()) {
         DatabaseMetaData dbm = conn.getMetaData();
         float shortVersion = new Float(dbm.getDatabaseMajorVersion() + "." + dbm.getDatabaseMinorVersion());
         String schema = shortVersion >= 14.0F ? this.extensionSchema : "pg_catalog";
         String username = conn.getMetaData().getUserName();
         if (shortVersion >= 14.0F && !this.extensionSchema.equals("public")) {
            OUT.log(Level.INFO, "Creating Schema if not exists");
            String createSchema = "CREATE SCHEMA IF NOT EXISTS \"" + this.extensionSchema + "\"";
            this.executeAndcheck(statement, createSchema);
            if (!username.equals("postgres") && this.isBundledDB()) {
               String getSearchPath = "SHOW search_path";

               try (ResultSet rs = statement.executeQuery(getSearchPath)) {
                  rs.next();
                  String searchPath = rs.getString(1);
                  String[] searchArray = searchPath.replace(",", "").split(" ");
                  if (Arrays.stream(searchArray).noneMatch(val -> {
                     return val.equals(this.extensionSchema);
                  })) {
                     OUT.log(Level.INFO, "Setting schema in search_path");
                     searchPath = searchPath + ", \"" + this.extensionSchema + "\"";
                     File pgExtConfFile = Paths.get(System.getProperty("db.home"), "ext_conf", "zzframework_ext.conf").toFile();
                     StringBuilder buffer = new StringBuilder();
                     if (pgExtConfFile.exists()) {
                        try (BufferedReader br = new BufferedReader(new FileReader(pgExtConfFile))) {
                           for (String str = br.readLine(); str != null; str = br.readLine()) {
                              buffer.append(str).append("\n");
                           }
                        }
                     } else {
                        OUT.log(Level.INFO, "Creating new file {0}, isCreated :: {1}", new Object[]{pgExtConfFile, pgExtConfFile.createNewFile()});
                     }

                     buffer.append("search_path='").append(searchPath).append("'\n");

                     try (BufferedWriter bw = new BufferedWriter(new FileWriter(pgExtConfFile))) {
                        bw.write(buffer.toString());
                     }

                     PostgresConfUtil.reloadConf();
                  }
               }
            }
         }

         String createExtnSQL = null;
         String isExists = "select 'exists' from pg_extension where extname = 'pgcrypto'";

         try (ResultSet rsx = statement.executeQuery(isExists)) {
            if (!rsx.next()) {
               createExtnSQL = "CREATE EXTENSION IF NOT EXISTS \"pgcrypto\" SCHEMA \"" + schema + "\"";
               this.executeAndcheck(statement, createExtnSQL);
            }
         }

         isExists = "select 'exists' from pg_extension where extname = 'citext'";

         try (ResultSet rsxx = statement.executeQuery(isExists)) {
            if (!rsxx.next()) {
               createExtnSQL = "CREATE EXTENSION IF NOT EXISTS \"citext\" SCHEMA \"" + schema + "\"";
               this.executeAndcheck(statement, createExtnSQL);
            }
         }

         isExists = "select 'exists' from pg_extension where extname = 'pgadmin'";
         DatabaseMetaData databaseMetaData = conn.getMetaData();

         try (ResultSet rsxxx = statement.executeQuery(isExists)) {
            if (databaseMetaData.getDatabaseMajorVersion() >= 10 && this.isBundledDB() && !rsxxx.next()) {
               createExtnSQL = "CREATE EXTENSION IF NOT EXISTS \"pgadmin\" SCHEMA \"" + schema + "\"";
               this.executeAndcheck(statement, createExtnSQL);
            }
         }
      } catch (Exception var236) {
         OUT.severe("Unable to create extensions in postgres.");
         var236.printStackTrace();
         throw new DataBaseException(1013, var236);
      }
   }

   @Override
   protected String getErrorCodeTableName() {
      return "PgSQLErrorCode";
   }

   @Override
   protected int getErrorCode(SQLException sqle) {
      Map<Object, ErrorCodes.AdventNetErrorCode> errorCodeMap = this.getErrorCodeMap();
      if (errorCodeMap == null) {
         return sqle.getErrorCode();
      } else {
         ErrorCodes.AdventNetErrorCode ec = errorCodeMap.get(sqle.getSQLState());
         if (ec != null && "ER_NO_REFERENCED_ROW".equals(ec.getErrorString())) {
            String message = sqle.getMessage();
            if (message != null && message.indexOf("update or delete") >= 0) {
               ec = ErrorCodes.getAdventNetErrorCode("ER_ROW_IS_REFERENCED");
            }
         }

         return ec == null ? sqle.getErrorCode() : ec.getErrorCode();
      }
   }

   private int getPortFromPostgresConf(String postgresConfFilePath) throws IOException {
      File postgresConf = new File(postgresConfFilePath);
      int portInConfFile = 5432;
      FileInputStream fis = null;

      try {
         if (!postgresConf.exists()) {
            throw new IOException(postgresConfFilePath + " doesn't exist. Please check whether the Postgres data directory is initialized");
         }

         fis = new FileInputStream(postgresConf);
         Properties props = new Properties();
         props.load(fis);
         String portStr = props.getProperty("port");
         if (portStr == null) {
            OUT.log(Level.INFO, "port not specified in {0} returning default port 5432", postgresConfFilePath);
         } else {
            int hashIndex = portStr.indexOf("#");
            if (hashIndex != -1) {
               portStr = portStr.substring(0, hashIndex);
            }

            try {
               portInConfFile = Integer.parseInt(portStr.trim());
            } catch (NumberFormatException var12) {
               OUT.log(Level.SEVERE, "Invalid port specified in {0}", postgresConfFilePath);
               OUT.info(var12.toString());
            }
         }
      } finally {
         if (fis != null) {
            fis.close();
         }
      }

      return portInConfFile;
   }

   @Override
   public boolean isColumnModified(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, List<String> changedAttributes) {
      if (!changedAttributes.contains("data-type")
         || oldColumnDefinition.getDataType().equals("CHAR") && newColumnDefinition.getDataType().equals("NCHAR")
         || oldColumnDefinition.getDataType().equals("NCHAR") && newColumnDefinition.getDataType().equals("CHAR")) {
         return !changedAttributes.contains("max-size")
               || !newColumnDefinition.getDataType().equals("CHAR") && !newColumnDefinition.getDataType().equals("NCHAR")
            ? super.isColumnModified(oldColumnDefinition, newColumnDefinition, changedAttributes)
            : true;
      } else {
         return true;
      }
   }

   @Override
   public boolean isIndexModified(IndexDefinition oldIndexDefinition, IndexDefinition newIndexDefinition, List<String> changedAttributes) {
      if (changedAttributes != null && !changedAttributes.isEmpty()) {
         boolean isChanged = changedAttributes.stream().anyMatch(changedAttribute -> {
            return changedAttribute.startsWith("index-column");
         });
         if (isChanged) {
            return true;
         } else {
            isChanged = changedAttributes.stream().anyMatch(changedAttribute -> {
               return changedAttribute.startsWith("isAscending of");
            });
            if (isChanged) {
               return true;
            } else {
               isChanged = changedAttributes.stream().anyMatch(changedAttribute -> {
                  return changedAttribute.startsWith("isNullsFirst of");
               });
               if (isChanged) {
                  List<IndexColumnDefinition> oldIcdList = oldIndexDefinition.getColumnDefnitions();
                  List<IndexColumnDefinition> newIcdList = newIndexDefinition.getColumnDefnitions();

                  for (int i = 0; i < oldIcdList.size(); i++) {
                     Boolean isOrderAscInOldIndex = oldIcdList.get(i).isAscending();
                     Boolean isOrderAscInNewIndex = newIcdList.get(i).isAscending();
                     Boolean isNullsFirstInOldIndex = oldIcdList.get(i).isNullsFirst();
                     Boolean isNullsFirstInNewIndex = newIcdList.get(i).isNullsFirst();
                     if (isOrderAscInOldIndex && isNullsFirstInOldIndex == null) {
                        isNullsFirstInOldIndex = false;
                     } else if (!isOrderAscInOldIndex && isNullsFirstInOldIndex == null) {
                        isNullsFirstInOldIndex = true;
                     }

                     if (isOrderAscInNewIndex && isNullsFirstInNewIndex == null) {
                        isNullsFirstInNewIndex = false;
                     } else if (!isOrderAscInNewIndex && isNullsFirstInNewIndex == null) {
                        isNullsFirstInNewIndex = true;
                     }

                     if (isNullsFirstInOldIndex != isNullsFirstInNewIndex) {
                        return true;
                     }
                  }
               }

               return false;
            }
         }
      } else {
         return false;
      }
   }

   @Override
   public long getApproxRowCount(String tableName, DatabaseMetaData metaData) throws SQLException {
      return super.getApproxRowCount(
         !isAutoQuoteEnabled && (isAutoQuoteEnabled || !this.reservedKeyWords.contains(tableName)) ? tableName.toLowerCase(Locale.ENGLISH) : tableName,
         metaData
      );
   }

   @Override
   public String getPKNameOfTheTable(String tableName, DatabaseMetaData metaData) throws SQLException {
      return super.getPKNameOfTheTable(
         !isAutoQuoteEnabled && (isAutoQuoteEnabled || !this.reservedKeyWords.contains(tableName)) ? tableName.toLowerCase(Locale.ENGLISH) : tableName,
         metaData
      );
   }

   public Map<String, String> getCitextColumnVsMaxSize(String tableName, Connection connection) throws SQLException {
      PreparedStatement prepareStatement = null;
      ResultSet rs = null;

      Map var6;
      try {
         prepareStatement = connection.prepareStatement(((PostgresSQLGenerator)this.sqlGen).getSQLForGetCitextColumnLength());
         prepareStatement.setString(1, tableName);
         Map<String, String> columnNameVsMaxSize = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
         rs = prepareStatement.executeQuery();

         while (rs.next()) {
            columnNameVsMaxSize.put(rs.getString("columnname"), rs.getString("maxsize"));
         }

         var6 = Collections.unmodifiableMap(columnNameVsMaxSize);
      } finally {
         if (rs != null) {
            rs.close();
         }

         if (prepareStatement != null) {
            prepareStatement.close();
         }
      }

      return var6;
   }

   public Map<String, String> getCitextColumnVsConstraintName(String tableName, Connection connection) throws SQLException {
      PreparedStatement prepareStatement = null;
      ResultSet rs = null;

      Map var6;
      try {
         prepareStatement = connection.prepareStatement(((PostgresSQLGenerator)this.sqlGen).getSQLForGetCitextColumnLength());
         prepareStatement.setString(1, tableName);
         Map<String, String> columnNameVsconstraintName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
         rs = prepareStatement.executeQuery();

         while (rs.next()) {
            columnNameVsconstraintName.put(rs.getString("columnname"), rs.getString("constraintname"));
         }

         var6 = Collections.unmodifiableMap(columnNameVsconstraintName);
      } finally {
         if (rs != null) {
            rs.close();
         }

         if (prepareStatement != null) {
            prepareStatement.close();
         }
      }

      return var6;
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String password, boolean ignoreIfExists) throws SQLException {
      ResultSet catalogs = null;
      Statement stmt = null;

      try {
         boolean isDBExists = false;
         stmt = connection.createStatement();
         catalogs = stmt.executeQuery("select datname from pg_database");

         while (catalogs.next()) {
            if (dbName.equals(catalogs.getString("datname"))) {
               isDBExists = true;
               break;
            }
         }

         if (!isDBExists) {
            this.createDB(connection, dbName, userName, password);
            OUT.info("DataBase " + dbName + " successfully created...");
         } else {
            OUT.severe("DataBase " + dbName + " already exists...");
         }

         return;
      } catch (SQLException var12) {
         if (!ignoreIfExists || !"42P04".equals(var12.getSQLState())) {
            throw var12;
         }

         OUT.warning("DataBase " + dbName + " already exists...");
      } finally {
         if (catalogs != null) {
            catalogs.close();
         }

         if (stmt != null) {
            stmt.close();
         }
      }
   }

   @Override
   public boolean isTableNotFoundException(SQLException sqle) {
      return sqle.getErrorCode() == 0 && "42P01".equals(sqle.getSQLState());
   }

   @Override
   public BulkInsertObject createBulkInsertObject(BulkLoad bulk) throws IOException, SQLException, QueryConstructionException, MetaDataException {
      DataBufferStream dbs = new DataBufferStream(bulk.getBuffersize());
      BulkInsertObject bio = new BulkInsertObject(dbs);
      if (MetaDataUtil.getTableDefinitionByName(bulk.getTableName()) != null) {
         this.loadColumnDetails(bulk, bio, null);
         this.checkForEncryptedColumns(bulk, bio);
      } else {
         this.loadColumnDetailsFromDB(bulk, bio, bulk.getConnection().getMetaData());
      }

      bio.setSQL(BulkLoadStatementGenerator.getBulkSQL(bulk, bio, this.getSQLGenerator()));
      return bio;
   }

   private void checkForEncryptedColumns(BulkLoad bulk, BulkInsertObject bio) {
      for (String colTypeName : bio.getColTypeNames()) {
         String localColTypeName = colTypeName;
         if (DataTypeUtil.isEDT(colTypeName)) {
            localColTypeName = DataTypeManager.getDataTypeDefinition(colTypeName).getBaseType();
         }

         if (localColTypeName.equalsIgnoreCase("SCHAR") || localColTypeName.equalsIgnoreCase("SBLOB")) {
            bulk.containsEncryptedColumns = true;
            break;
         }
      }
   }

   @Override
   public void loadColumnDetails(BulkLoad bulk, BulkInsertObject bio, String schema) throws SQLException, MetaDataException {
      super.loadColumnDetails(bulk, bio, schema);
   }

   @Override
   public void loadColumnDetailsFromDB(BulkLoad bulk, BulkInsertObject bio, DatabaseMetaData metaData) throws SQLException {
      ResultSet rs = null;
      int index = 1;
      int[] recomputedIndices = null;

      try {
         rs = metaData.getColumns(null, null, bulk.getTableName().toLowerCase(Locale.ENGLISH), null);
         List<Integer> columnTypesDB = new ArrayList<>();
         List<String> columnNamesDB = new ArrayList<>();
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

   public String escapeString(String str) {
      try {
         str = StringUtils.replaceEach(str, new String[]{"\t", "\n", "\r", "\\", "\u0000"}, new String[]{"\\t", "\\n", "\\r", "\\\\", ""});
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return str;
   }

   @Override
   public void addBatch(Object[] rowLvlByteValues, BulkLoad bulk) throws IOException, SQLException {
      String colDataType = "";
      boolean dataExist = Boolean.FALSE;
      boolean prevAppend = Boolean.FALSE;
      DataBufferStream dataBufferStream = (DataBufferStream)bulk.getBulkInsertObject().getBulkObject();

      for (int index = 0; index < rowLvlByteValues.length; index++) {
         Object value = rowLvlByteValues[index];
         colDataType = bulk.getBulkInsertObject().getColTypeNames().get(index);
         if (DataTypeUtil.isEDT(colDataType)) {
            colDataType = DataTypeManager.getDataTypeDefinition(colDataType).getBaseType();
         }

         if (DataTypeUtil.isUDT(colDataType) && !DataTypeManager.getDataTypeDefinition(colDataType).getMeta().processInput()) {
            if (dataExist) {
               prevAppend = Boolean.TRUE;
            }

            dataExist = Boolean.FALSE;
         } else {
            if (index != 0 && dataExist || prevAppend) {
               dataBufferStream.getOutputStream().write(9);
            }

            if (null == value) {
               dataBufferStream.getOutputStream().write(NULL);
            } else if (value instanceof String
               && (
                  colDataType.equalsIgnoreCase("SCHAR")
                     || colDataType.equalsIgnoreCase("NCHAR")
                     || colDataType.equalsIgnoreCase("CHAR")
                     || colDataType.equalsIgnoreCase("VARCHAR")
                     || colDataType.equalsIgnoreCase("TEXT")
                     || colDataType.equalsIgnoreCase("NTEXT")
                     || colDataType.equalsIgnoreCase("LONGTEXT")
                     || colDataType.equalsIgnoreCase("CITEXT")
               )) {
               if (colDataType.equalsIgnoreCase("SCHAR")) {
                  this.getBytesForObjectAndEscape(((String)value).getBytes(), dataBufferStream);
               } else {
                  dataBufferStream.getOutputStream().write(this.escapeString((String)value).getBytes());
               }
            } else if (colDataType.equals("DCJSON")) {
               dataBufferStream.getOutputStream().write(this.escapeString(value.toString()).getBytes());
            } else if (bulk.getBulkInsertObject().getColTypes().get(index) == 2004) {
               this.getBytesForObjectAndEscape(value, dataBufferStream);
            } else if (DataTypeUtil.isUDT(colDataType)) {
               dataBufferStream.getOutputStream().write(DataTypeManager.getDataTypeDefinition(colDataType).getDTAdapter(this.getDBType()).getBytes(value));
            } else {
               dataBufferStream.getOutputStream().write(super.getBytesForObject(value));
            }

            dataExist = Boolean.TRUE;
         }
      }

      dataBufferStream.getOutputStream().write(13);
   }

   @Override
   public void execBulk(BulkLoad bulk) throws SQLException, IOException, MetaDataException {
      String updateSql = "";
      Statement state = null;

      label140: {
         try {
            if (!bulk.getBulkInsertObject().exceptionCaused.get() && bulk.createTempTable) {
               String createSQL = this.sqlGen.createTempTableSQL(bulk.isArchivedTable() ? bulk.getArchivedTableName() : bulk.getTableName());
               state = bulk.getConnection().createStatement();
               this.dropTable(state, (bulk.isArchivedTable() ? bulk.getArchivedTableName() : bulk.getTableName()) + "_temp", true, false, null);
               this.createTable(state, createSQL, null);
            }
            break label140;
         } catch (Throwable var18) {
            OUT.log(Level.FINE, "Exception occured ??? [{0}]", bulk.getBulkInsertObject().exceptionCaused.get());
            if (!bulk.getBulkInsertObject().exceptionCaused.get()) {
               var18.printStackTrace();
            }
         } finally {
            try {
               if (null != state) {
                  state.close();
               }
            } catch (Exception var15) {
               var15.printStackTrace();
               bulk.getBulkInsertObject().setError(var15);
            }
         }

         return;
      }

      try {
         bulk.getBulkInsertObject().setIsReadyToWrite(Boolean.TRUE);
         OUT.fine("Exec Bulk has been started!!!");
         CopyManager copy = new CopyManager((BaseConnection)((LogicalConnection)bulk.getConnection()).getPhysicalConnection());
         long copiedRows = copy.copyIn(bulk.getBulkInsertObject().getSQL(), ((DataBufferStream)bulk.getBulkInsertObject().getBulkObject()).getInputStream());
         if (bulk.getBulkInsertObject().exceptionCaused.get()) {
            OUT.info("An exception occured!!! Hence terminating stream for table " + bulk.getTableName() + "!!!");
            return;
         }

         OUT.log(Level.INFO, "Bulk Load Operation Completed for the table:: " + bulk.getTableName() + " and the row count is :: " + copiedRows);
      } catch (Throwable var17) {
         var17.printStackTrace();
         Exception exp = new Exception(var17);
         bulk.getBulkInsertObject().setError(exp);
         OUT.fine("Constructed Exception >>>");
         return;
      }

      try {
         if (!bulk.getBulkInsertObject().exceptionCaused.get()) {
            if (bulk.containsEncryptedColumns) {
               updateSql = BulkLoadStatementGenerator.getBulkUpdateSQL(bulk, bulk.getBulkInsertObject(), this.getSQLGenerator());
               OUT.info("Going to execute bulk update sql for table: " + bulk.getTableName() + " is " + updateSql);
               this.executeBulkUpdate(bulk.getConnection(), updateSql);
            }

            if (bulk.createTempTable) {
               this.executeInsertFromTempTable(bulk.getConnection(), bulk.isArchivedTable() ? bulk.getArchivedTableName() : bulk.getTableName());
            }
         }
      } catch (Throwable var16) {
         var16.printStackTrace();
         Exception exp = new Exception(var16.getMessage());
         bulk.getBulkInsertObject().setError(exp);
      }
   }

   private int executeBulkUpdate(Connection conn, String sql) throws SQLException {
      Statement statement = null;

      try {
         statement = conn.createStatement();
         statement.executeUpdate(sql);
      } catch (SQLException var12) {
         OUT.log(Level.INFO, "Exception while executing BULK UPDATE:: [{0}]", var12.getMessage());
         var12.printStackTrace();
         throw var12;
      } finally {
         try {
            if (null != statement) {
               statement.close();
            }
         } catch (SQLException var11) {
            var11.printStackTrace();
         }
      }

      return 1;
   }

   private boolean executeInsertFromTempTable(Connection conn, String tableName) throws SQLException {
      Statement statement = null;

      try {
         statement = conn.createStatement();
         String executeInsertFromTemp = this.sqlGen.insertSQLForTemp(tableName);
         this.execute(statement, executeInsertFromTemp);
      } finally {
         if (null != statement) {
            statement.close();
         }
      }

      return true;
   }

   private void getBytesForObjectAndEscape(Object value, DataBufferStream dbs) throws SQLException, IOException {
      dbs.getOutputStream().write(APPEND_HEX);
      if (value instanceof InputStream) {
         streamBytea((InputStream)value, dbs.getOutputStream());
      }

      if (value instanceof byte[]) {
         streamBytea((byte[])value, dbs.getOutputStream());
      }
   }

   private static void streamBytea(InputStream stream, OutputStream encodingWriter) throws IOException {
      byte[] bytes = new byte[3072];
      int read = -1;

      while (true) {
         if (stream.available() > bytes.length) {
            read = stream.read(bytes, 0, bytes.length);
         } else {
            bytes = new byte[stream.available()];
            read = stream.read(bytes, 0, stream.available());
         }

         if (read == -1) {
            return;
         }

         streamBytea(bytes, encodingWriter);
      }
   }

   private static void streamBytea(byte[] bytes, OutputStream encodingWriter) throws IOException {
      encodingWriter.write(getEncodedBytes(bytes));
   }

   private static byte[] getEncodedBytes(byte[] bytes) {
      int v = 0;
      char[] hexChars = new char[bytes.length * 2];

      for (int j = 0; j < bytes.length; j++) {
         v = bytes[j] & 255;
         hexChars[j * 2] = HEXARRAY[v >>> 4];
         hexChars[j * 2 + 1] = HEXARRAY[v & 15];
      }

      try {
         return new String(hexChars).getBytes("ISO8859-1");
      } catch (UnsupportedEncodingException var5) {
         throw new IllegalArgumentException(var5);
      }
   }

   @Override
   public boolean isBundledDB() {
      if (this.isBundledDB == null) {
         boolean isBundled = false;
         if (!this.isLoopbackAddress()) {
            OUT.log(Level.INFO, "isBundled :: {0}", isBundled);
         } else if (!new File(System.getProperty("db.home") + File.separator + "bin").exists()) {
            OUT.log(Level.INFO, "psql not found at :: {0}", new File(System.getProperty("db.home") + File.separator + "bin"));
            OUT.log(Level.INFO, "isBundled :: {0}", isBundled);
         } else {
            try {
               Properties dbProps = this.getDBProps();
               String username = dbProps.getProperty("username");
               String password = dbProps.getProperty("password", "");
               String url = dbProps.getProperty("url");
               if (url.contains("?")) {
                  url = url.substring(0, url.indexOf("?"));
               }

               Map properties = this.splitConnectionURL(url);
               String host = (String)properties.get("Server");
               Integer port = (Integer)properties.get("Port");
               Process p = this.pgInitializer.executeCommand(port, host, username, password, "postgres", "SHOW data_directory");
               p.waitFor();
               String line = null;
               String dataDirectory = new File(System.getProperty("db.home") + File.separator + "data").getCanonicalPath();

               try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                  while ((line = bufferedReader.readLine()) != null && line.indexOf("\\") == -1 && line.indexOf("/") == -1) {
                  }

                  if (line != null) {
                     OUT.log(Level.INFO, "DB Home from DB:: {0}", new File(line.trim()).getCanonicalPath());
                  }

                  OUT.log(Level.INFO, "DB Home from Props :: {0}", dataDirectory);
               }

               if (line != null && dataDirectory.equals(new File(line.trim()).getCanonicalPath())) {
                  isBundled = true;
               } else {
                  isBundled = false;
               }

               try (BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(p.getErrorStream()))) {
                  while ((line = bufferedReader.readLine()) != null) {
                     OUT.log(Level.WARNING, "ErrorStream :: {0}", line);
                  }
               }

               OUT.log(Level.INFO, "isBundled :: {0}", isBundled);
            } catch (Exception var42) {
               var42.printStackTrace();
            }
         }

         this.isBundledDB = isBundled;
      }

      return this.isBundledDB;
   }

   @Override
   protected String getBackupHandlerClassName() {
      return PostgresBackupHandler.class.getName();
   }

   @Override
   protected String getRestoreHandlerClassName() {
      return PostgresRestoreHandler.class.getName();
   }

   @Override
   public ResultSet getFKMetaData(Connection connection, String tableName) throws SQLException {
      return connection.getMetaData()
         .getImportedKeys(
            connection.getCatalog(),
            this.getCurrentSchema(connection),
            tableName != null ? (this.reservedKeyWords.contains(tableName) ? tableName : tableName.toLowerCase(Locale.ENGLISH)) : tableName
         );
   }

   @Override
   public SQLException handleSQLException(SQLException sqle, Connection connection, boolean isWrite) throws SQLException {
      for (Throwable cause = sqle; cause != null; cause = cause.getCause()) {
         if (cause instanceof SQLException && "08004".equalsIgnoreCase(((SQLException)cause).getSQLState())) {
            SQLException sqlcause = (SQLException)cause;
            ConsoleOut.println("Postgres DB Server is not running in the specified port");
            ConsoleOut.println("Check that the hostname and port are correct and Postgres server is accepting connections");
         }
      }

      return super.handleSQLException(this.maskMessage(sqle), connection, isWrite);
   }

   private SQLException maskMessage(SQLException sqle) {
      if (sqle == null || Configuration.getString("development.mode", "false").equalsIgnoreCase("true")) {
         return sqle;
      } else if (sqle instanceof BatchUpdateException) {
         String maskedString = ((PostgresSQLGenerator)this.sqlGen).maskSensitiveMessages(sqle.getMessage());
         BatchUpdateException maskedSqlException = new BatchUpdateException(
            maskedString, sqle.getSQLState(), sqle.getErrorCode(), ((BatchUpdateException)sqle).getUpdateCounts()
         );
         maskedSqlException.initCause(sqle.getCause());
         maskedSqlException.setNextException(this.maskMessage(sqle.getNextException()));
         return maskedSqlException;
      } else if (sqle.getNextException() instanceof SQLException) {
         String maskedString = ((PostgresSQLGenerator)this.sqlGen).maskSensitiveMessages(sqle.getMessage());
         SQLException maskedSqlException = new SQLException(maskedString, sqle.getSQLState(), sqle.getErrorCode(), sqle.getCause());
         maskedSqlException.setNextException(this.maskMessage(sqle.getNextException()));
         return maskedSqlException;
      } else {
         return sqle;
      }
   }

   @Override
   public List<String> getColumnNamesFromDB(String tableName, String columnPattern, DatabaseMetaData metaData) throws SQLException {
      return super.getColumnNamesFromDB(tableName.toLowerCase(Locale.ENGLISH), columnPattern, metaData);
   }

   @Override
   public String getDBSpecificExceptionSorterName() {
      return "com.adventnet.db.adapter.postgres.PostgresExceptionSorter";
   }

   protected List<String> getListFromIdentifierFile() {
      String dbKeyWords = "all, analyse, analyze, and, any, array, as, asc, asymmetric, both, case, cast, check, collate, column, constraint, create, current_catalog, current_date, current_role, current_time, current_timestamp, current_user, default, deferrable, desc, distinct, do, else, end, except, false, fetch, for, foreign, from, grant, group, having, in, initially, intersect, into, lateral, leading, limit, localtime, localtimestamp, not, null, offset, on, only, or, order, placing, primary, references, returning, select, session_user, some, symmetric, table, then, to, trailing, true, union, unique, user, using, variadic, when, where, window, with";
      List<String> dbreservedKeyWords = Arrays.asList(dbKeyWords.split(","));
      List<String> keyWordList = new ArrayList<>();
      BufferedReader br = null;
      String fileName = null;

      try {
         for (int i = 0; i < dbreservedKeyWords.size(); i++) {
            keyWordList.add(dbreservedKeyWords.get(i).trim());
         }

         fileName = this.getIdentifiersFileName();
         File identifierFile = new File(SERVER_HOME + File.separator + "conf" + File.separator + fileName);
         if (identifierFile.exists()) {
            br = new BufferedReader(new FileReader(identifierFile));

            String keyWord;
            while ((keyWord = br.readLine()) != null) {
               if (!keyWord.startsWith("#")) {
                  keyWordList.add(keyWord.trim());
               }
            }
         } else {
            OUT.log(Level.WARNING, "Identifier [{0}] file not exist for this database", fileName);
         }
      } catch (IOException var18) {
         OUT.log(Level.WARNING, "{0} file not exist", fileName);
      } catch (UnsupportedOperationException var19) {
         OUT.warning("AUTO_QUOTE_IDENTIFIERS not supported for this DB...");
      } finally {
         try {
            if (br != null) {
               br.close();
            }
         } catch (IOException var17) {
            OUT.log(Level.FINE, "Exception while closing input stream", (Throwable)var17);
         }
      }

      return keyWordList;
   }

   public void createVersionFile(int port, String host, String userName, String passwd, String dbName) throws IOException {
      File versionFile = new File(System.getProperty("db.home") + File.separator + "bin" + File.separator + "PG_ARCH");
      if (versionFile.exists()) {
         OUT.log(Level.INFO, "Postgres Architecture file already exists");
      } else {
         String versionQuery = "SELECT version()";
         BufferedReader ipBuf = null;

         try {
            List<String> otherArgs = new ArrayList<>();
            otherArgs.add("-t");
            Process p = this.pgInitializer.executeCommand(port, host, userName, passwd, dbName, versionQuery, otherArgs);
            ipBuf = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String version = ipBuf.readLine();
            OUT.log(Level.INFO, "version :: {0}", version);
            if (version == null) {
               try (BufferedReader erBuf = new BufferedReader(new InputStreamReader(p.getErrorStream()))) {
                  OUT.log(Level.SEVERE, "Error while executing version command :: {0}", erBuf.readLine());
                  throw new IOException("Error while executing version command");
               }
            }

            version = version.substring(version.lastIndexOf(",") + 1).replace("-bit", "").trim();
            if (!versionFile.exists()) {
               versionFile.createNewFile();
            }

            FileWriter fw = new FileWriter(versionFile);
            BufferedWriter bw = new BufferedWriter(fw);
            bw.write(version + "\n");
            bw.close();
            OUT.log(Level.INFO, "Postgres Architecture file created successfully at :: {0}", versionFile.getCanonicalPath());
         } finally {
            if (ipBuf != null) {
               try {
                  ipBuf.close();
               } catch (IOException var30) {
                  var30.printStackTrace();
               }
            }
         }
      }
   }

   @Override
   public boolean hasPermissionForBackup(Connection conn) throws Exception {
      return this.hasPermissionForBackupAndRestore(conn);
   }

   @Override
   public boolean hasPermissionForRestore(Connection conn) throws Exception {
      return this.hasPermissionForBackupAndRestore(conn);
   }

   private boolean hasPermissionForBackupAndRestore(Connection conn) throws SQLException, QueryConstructionException {
      boolean result = true;
      if (!this.isSuperUser(conn)) {
         if (!this.isDBRoleInherited(conn)) {
            OUT.log(Level.SEVERE, "User dosent have superuser permission & also dosent inherit parents properties, so backup cannot be initiated");
            result = false;
         } else {
            OUT.log(Level.INFO, "Database has superuser permission to perform backup");
            result = true;
         }
      } else {
         OUT.log(Level.WARNING, "User dosent have superuser permission, but assuming its parent has permission and performing backup");
         result = true;
      }

      return result;
   }

   private boolean isDBRoleInherited(Connection conn) throws SQLException, QueryConstructionException {
      return this.isRole(conn, "rolinherit", null);
   }

   protected boolean isSuperUser(Connection conn) throws SQLException, QueryConstructionException {
      return this.isRole(conn, "rolsuper", null);
   }

   public boolean isRole(Connection conn, String roleType, String roleName) throws SQLException {
      String query = "SELECT " + roleType + " FROM pg_roles WHERE rolname = ";
      if (roleName != null && !roleName.isEmpty()) {
         query = query + "?";
      } else {
         query = query + "current_user";
         roleName = null;
      }

      try (PreparedStatement ps = conn.prepareStatement(query)) {
         if (roleName != null) {
            ps.setString(1, roleName);
         }

         try (ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
               return rs.getBoolean(1);
            }
         }
      }

      return false;
   }

   @Override
   public long getSizeOfDB(Connection conn) {
      long size = -1L;
      DataSet ds = null;
      String query = "SELECT pg_database_size('" + this.getDBProps().getProperty("DBName") + "')";

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query);
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         if (rs.next()) {
            size = rs.getLong(1);
         } else {
            OUT.log(Level.WARNING, "The size of the database cannot be obtained");
         }
      } catch (Exception var38) {
         var38.printStackTrace();
      }

      return size;
   }

   @Override
   public String getDBSystemProperty(Connection conn, String property) throws SQLException, QueryConstructionException {
      String value = null;
      if (!this.isSuperUser(conn) && !this.hasPrivilegeForConfig(conn)) {
         OUT.log(Level.SEVERE, "Could not obtain data directory information because of the lack of super user permission");
      } else {
         String query = "SHOW " + property;
         OUT.log(Level.FINE, query);

         try (
            PreparedStatement ps = this.createPreparedStatement(conn, query);
            ResultSetAdapter rs = this.executeQuery(ps);
         ) {
            if (rs.next()) {
               value = rs.getString(1);
            } else {
               OUT.log(Level.WARNING, "Could not fetch the result for the property : " + property + ".");
            }
         }
      }

      return value;
   }

   protected boolean hasPrivilegeForConfig(Connection conn) throws SQLException, QueryConstructionException {
      DatabaseMetaData databaseMetaData = conn.getMetaData();
      if (databaseMetaData.getDatabaseMajorVersion() >= 10) {
         String sql = "select rolname from pg_roles join pg_auth_members on pg_roles.oid = pg_auth_members.roleid where pg_auth_members.member = (select oid from pg_roles c where c.rolname = current_user)";

         try (
            PreparedStatement ps = this.createPreparedStatement(conn, sql);
            ResultSetAdapter rs = this.executeQuery(ps);
         ) {
            while (rs.next()) {
               String role = rs.getString(1);
               if (role.equalsIgnoreCase("pg_read_all_settings") || role.equalsIgnoreCase("pg_monitor")) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   @Override
   public String getDBType() {
      return "postgres";
   }

   @Override
   public List<String> getPKColumnNameOfTheTable(String tableName, DatabaseMetaData metaData) throws SQLException {
      return super.getPKColumnNameOfTheTable(tableName.toLowerCase(Locale.ENGLISH), metaData);
   }

   @Override
   public String getDBSpecificSQLModifierName() throws Exception {
      return PostgresSQLModifier.class.getName();
   }

   @Override
   public String getDBSpecificAbortHandlerName() {
      return null;
   }

   @Override
   public boolean changePassword(String userName, String oldPassword, String newPassword, Connection c) throws SQLException {
      if (!this.isBundledDB()) {
         throw new SQLException("ChangePassword can be invoked for the database which has been bundled with the product!!");
      } else if (oldPassword != null && oldPassword.equals(newPassword)) {
         OUT.log(Level.WARNING, "old and new password is same for the user {0}", userName);
         return false;
      } else {
         newPassword = newPassword.replace("'", "''");
         OUT.log(Level.WARNING, "Changing default password for user {0}", userName);

         String version;
         try {
            version = this.getDBInitializer().getVersion();
         } catch (Exception var60) {
            throw new SQLException("Exception while getting postgres database version: " + var60);
         }

         OUT.info("Going to change database password for the user: " + userName);
         OUT.fine("postgres version is " + version);
         version = version.substring(0, version.lastIndexOf("."));
         if (Float.valueOf(version) < 10.0F) {
            String query = "ALTER USER " + userName + " WITH ENCRYPTED PASSWORD '" + newPassword + "'";

            try (Statement stmt = c.createStatement()) {
               OUT.log(Level.FINE, "Going to execute statement :: [{0}]", new Object[]{query.replace(newPassword, "*********")});
               stmt.executeUpdate(query);
               OUT.log(Level.FINE, "Executed statement :: [{0}]", new Object[]{query.replace(newPassword, "*********")});
            } catch (SQLException var65) {
               OUT.severe("Problem while setting new password.");
               throw var65;
            }
         } else {
            String sql = "SELECT change_password('" + newPassword + "'::TEXT)";
            OUT.log(Level.FINE, "Going to execute statement :: [{0}]", new Object[]{sql.replace(newPassword, "*********")});

            try (
               Statement statement = c.createStatement();
               ResultSet resultSet = statement.executeQuery(sql);
            ) {
               resultSet.next();
               if (!resultSet.getBoolean(1)) {
                  OUT.severe("Password is not changed in database.");
                  throw new SQLException("Password is not changed in database.");
               }
            }
         }

         return true;
      }
   }

   @Override
   public boolean isReadOnly(Connection connection) throws Exception {
      if (connection == null) {
         throw new SQLException("provided connection object is invalid");
      } else {
         String sql = "SELECT pg_is_in_recovery()";

         try (
            PreparedStatement ps = this.createPreparedStatement(connection, sql);
            ResultSetAdapter rs = this.executeQuery(ps);
         ) {
            rs.next();
            return rs.getBoolean(1);
         } catch (Exception var36) {
            OUT.log(Level.SEVERE, "Exception occurred while obtaining mode of the database");
            throw var36;
         }
      }
   }

   @Override
   public List<String> getTableNamesLike(Connection con, String schemaName, String tableNameLike) throws SQLException {
      List<String> tableNames = super.getTableNamesLike(con, schemaName, tableNameLike);
      if (tableNames == null || tableNames.isEmpty()) {
         tableNames = super.getTableNamesLike(con, schemaName, tableNameLike.toLowerCase(Locale.ENGLISH));
      }

      return tableNames;
   }

   @Override
   public List<String> getColumnNames(Connection con, String schemaName, String tableName) throws SQLException {
      List<String> columnNames = super.getColumnNames(con, schemaName, tableName);
      if (columnNames == null || columnNames.isEmpty()) {
         columnNames = super.getColumnNames(con, schemaName, tableName.toLowerCase(Locale.ENGLISH));
      }

      return columnNames;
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
            String datatype = cri.getColumn().getDataType();
            if (datatype != null && datatype.equals("CHAR")) {
               type = 1111;
            }

            if (type == 6 && (comparator == 0 || comparator == 1)) {
               type = 1;
            }

            if (comparator != 14 && comparator != 15) {
               if (datatype != null && DataTypeUtil.isUDT(column.getDataType())) {
                  DataTypeDefinition dtd = DataTypeManager.getDataTypeDefinition(column.getDataType());

                  try {
                     dtd.getMeta().validateCriteriaInput(column, value, cri.getComparator(), cri.isCaseSensitive());
                  } catch (Exception var15) {
                     throw new QueryConstructionException("Exception while validating criteria input: " + var15);
                  }

                  try {
                     type = dtd.getDTAdapter(this.getDBType()).getJavaSQLTypeForCriteriaValue();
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
               if (datatype != null && DataTypeUtil.isUDT(datatype)) {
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
}
