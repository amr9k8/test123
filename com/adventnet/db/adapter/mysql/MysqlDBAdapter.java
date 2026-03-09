package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.DBInitializer;
import com.adventnet.db.adapter.DCAdapter;
import com.adventnet.db.adapter.Jdbc20DBAdapter;
import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.CaseExpression;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CreateTableLike;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import com.zoho.cp.LogicalConnection;
import com.zoho.framework.io.DataBufferStream;
import com.zoho.framework.utils.OSCheckUtil;
import com.zoho.mickey.api.DataTypeUtil;
import com.zoho.mickey.db.mysql.MysqlSQLModifier;
import com.zoho.mickey.exception.DataBaseException;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Hex;

public class MysqlDBAdapter extends Jdbc20DBAdapter {
   static MySqlDBInitializer mysInitializer = null;
   private Class<?> resultSetAdapterClass = null;
   private static final Logger OUT = Logger.getLogger(MysqlDBAdapter.class.getName());
   private static final byte[] NULL = "\\N".getBytes();
   private static final byte[] TRUE = "1".getBytes();
   private static final byte[] FALSE = "0".getBytes();
   private static final int[] MYSQL_ACCESS_DENIED_ERROR_CODES = new int[]{1044, 1045, 1142, 1143, 1227, 1370, 1698};
   protected boolean readOnlyMode = Boolean.getBoolean("app.readonly.mode");

   @Override
   public void initialize(Properties props) {
      super.initialize(props);
      String resultSetAdapter = props.getProperty("resultsetadapter", "com.adventnet.db.adapter.mysql.MysqlResultSetAdapter");

      try {
         this.resultSetAdapterClass = Thread.currentThread().getContextClassLoader().loadClass(resultSetAdapter);
      } catch (ClassNotFoundException var4) {
         var4.printStackTrace();
         OUT.log(Level.SEVERE, "Error while loading class: " + resultSetAdapter);
      }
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

   @Override
   public void createTable(Statement stmt, String createSQL, List relatedTables) throws SQLException {
      this.execute(stmt, createSQL);
   }

   @Override
   protected String getUniqueKeyName(String ukName) {
      return ukName;
   }

   @Override
   public void connectTo(Connection connection, String dbName) throws SQLException {
      connection.setCatalog(dbName);
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String passWord) throws SQLException {
      Statement stmt = connection.createStatement();

      try {
         this.execute(stmt, "CREATE DATABASE " + dbName);
      } finally {
         stmt.close();
      }
   }

   @Override
   public String getDefaultDB(Connection connection) throws SQLException {
      String url = connection.getMetaData().getURL();
      return url.substring(url.lastIndexOf("/") + 1, url.indexOf(63) > 0 ? url.lastIndexOf(63) : url.length());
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
   public void disableForeignKeyChecks(Statement stmt) throws SQLException {
      this.executeAndcheck(stmt, "set SESSION FOREIGN_KEY_CHECKS = 0");
   }

   @Override
   public void dropAllTables(Connection connection, boolean onlyProductTables) throws SQLException, MetaDataException {
      if (onlyProductTables) {
         super.dropAllTables(connection, onlyProductTables);
      } else {
         Statement stmt = null;

         try {
            stmt = connection.createStatement();
            this.disableForeignKeyChecks(stmt);
            List tableNames = this.getTables(connection, this.getDefaultDB(connection));
            int size = tableNames.size();
            if (size == 0) {
               System.out.println("No Tables found in the specified DB.");
            }

            for (int k = 0; k < size; k++) {
               String tableName = (String)tableNames.get(k);
               String dropSQL = null;

               try {
                  dropSQL = this.sqlGen.getSQLForDrop(tableName, true);
                  this.execute(stmt, dropSQL);
                  this.printInConsole("Dropped table " + tableName, k % 50 == 0 && k != 0);
               } catch (SQLException var19) {
                  System.err.println("Exception occured while dropping table " + tableName);
                  System.err.println("SQL executed is: " + dropSQL);
                  throw var19;
               }
            }

            ConsoleOut.println("");
         } catch (Exception var20) {
            var20.printStackTrace();
         } finally {
            try {
               if (stmt != null) {
                  stmt.close();
               }
            } catch (Exception var18) {
               var18.printStackTrace();
            }
         }
      }
   }

   @Override
   public Map splitConnectionURL(String connectionURL) {
      Map properties = super.splitConnectionURL(connectionURL);
      if (properties.get("Port") == null) {
         properties.put("Port", new Integer(3306));
      }

      return properties;
   }

   @Override
   public DBInitializer getDBInitializer() {
      if (mysInitializer == null) {
         mysInitializer = new MySqlDBInitializer();
      }

      return mysInitializer;
   }

   @Override
   public void setUpDB(String connectionURL, String userName, String password) throws IOException, ConnectException {
      Map properties = this.splitConnectionURL(connectionURL);
      String host = (String)properties.get("Server");
      Integer port = (Integer)properties.get("Port");
      this.getDBInitializer();
      int retryStartDB = new Integer(Configuration.getString("retry.startdb", "1"));
      if (Configuration.getString("isDBRunning", "false").equals("false")) {
         int i = 0;
         i = 0;

         while (i < retryStartDB && !mysInitializer.startDBServer(port, host, userName, password)) {
            i++;
         }

         if (i == retryStartDB) {
            throw new ConnectException("Trying to start MySQL server failed ");
         }

         try {
            if (userName.equals(password) && Boolean.parseBoolean(System.getProperty("gen.db.password", "true"))) {
               connectionURL = connectionURL.replaceAll((String)properties.get("DBName"), "mysql");
               String generatedPassword = PersistenceUtil.generateRandomPassword();

               try (Connection connection = DriverManager.getConnection(connectionURL, userName, password)) {
                  this.changePassword(userName, password, generatedPassword, connection);
               }

               System.setProperty("generate.dbparams", "true");
               this.dbProps.setProperty("password", generatedPassword);
               String encryptedPassword = PersistenceUtil.getDBPasswordProvider(this.getDBType()).getEncryptedPassword(generatedPassword);
               if (!PersistenceUtil.updatePasswordInDBConf(encryptedPassword)) {
                  throw new IOException("Exception occurred while writing new password to database_params.conf");
               }
            }
         } catch (Exception var23) {
            throw new IOException(var23.getMessage(), var23);
         }
      } else {
         System.out.println("MysqlDB not started since isDBRunning is not set to false.");
      }
   }

   @Override
   public boolean createDB(String connectionURL, String userName, String password) throws IOException {
      boolean createDB = false;
      Map properties = this.splitConnectionURL(connectionURL);
      String host = (String)properties.get("Server");
      Integer port = (Integer)properties.get("Port");
      String dbName = (String)properties.get("DBName");
      if (mysInitializer != null) {
         createDB = mysInitializer.createDB(port, host, userName, password, dbName);
      }

      return createDB;
   }

   @Override
   public void shutDownDB(String connectionURL, String userName, String password) throws IOException {
      Map properties = this.splitConnectionURL(connectionURL);
      Integer port = (Integer)properties.get("Port");
      String host = (String)properties.get("Server");
      if (mysInitializer != null) {
         mysInitializer.stopDBServer(port, host, userName, password);
      }
   }

   @Override
   public boolean isIndexModified(IndexDefinition oldIndexDefinition, IndexDefinition newIndexDefinition, List<String> changedAttributes) {
      if (changedAttributes != null && !changedAttributes.isEmpty()) {
         if (changedAttributes.stream().anyMatch(changedAttribute -> {
            return changedAttribute.startsWith("index-column");
         })) {
            return true;
         } else {
            if (changedAttributes.stream().anyMatch(changedAttribute -> {
               return changedAttribute.startsWith("size of");
            })) {
               List<IndexColumnDefinition> oldIcdList = oldIndexDefinition.getColumnDefnitions();
               List<IndexColumnDefinition> newIcdList = newIndexDefinition.getColumnDefnitions();

               for (int i = 0; i < oldIcdList.size(); i++) {
                  if (oldIcdList.get(i).getSize() != newIcdList.get(i).getSize()) {
                     return true;
                  }
               }
            }

            return false;
         }
      } else {
         return false;
      }
   }

   @Override
   public boolean validateVersion(Connection con) {
      boolean hasCollation = true;
      boolean versionChk = false;
      String chkToken = null;

      try {
         DatabaseMetaData dbm = con.getMetaData();
         int majorVersion = dbm.getDatabaseMajorVersion();
         int minorVersion = dbm.getDatabaseMinorVersion();
         OUT.log(Level.INFO, "getDatabaseMajorVersion :: [{0}] and getDatabaseMinorVersion :: [{1}]", new Object[]{majorVersion, minorVersion});
         if (majorVersion >= 4) {
            if (majorVersion == 4 && minorVersion == 0) {
               hasCollation = false;
            }

            versionChk = super.validateVersion(con);
         } else {
            ConsoleOut.println(
               "Trying to connect to a incompatible MySQL " + dbm.getDatabaseProductVersion() + " Only MySQL versions 4.0 and above are supported"
            );
         }
      } catch (SQLException var8) {
         var8.printStackTrace();
      }

      ((MysqlSQLGenerator)this.sqlGen).setSupportsCollation(hasCollation);
      return !hasCollation ? versionChk : versionChk;
   }

   @Override
   public void prepareDatabase(Connection con) throws DataBaseException {
      Statement stmt = null;
      ResultSet rs = null;

      try {
         stmt = con.createStatement();
         String sql = "SHOW CREATE DATABASE `" + this.getDBName(con) + "`";
         rs = stmt.executeQuery(sql);
         String charset = null;
         String createDBStr = null;

         while (rs.next()) {
            createDBStr = rs.getString(2);
            StringTokenizer stk = new StringTokenizer(createDBStr.substring(createDBStr.indexOf("CHARACTER SET")), "CHARACTER SET", false);
            if (stk.hasMoreTokens()) {
               charset = stk.nextToken();
            }
         }

         System.out.println("DEFAULT CHARACTER SET IS [" + charset + "]");
         rs.close();
         String collation_name = null;
         if (createDBStr.contains("COLLATE")) {
            createDBStr = createDBStr.substring(createDBStr.indexOf("COLLATE"));
            String tmp = createDBStr.replace("COLLATE ", "");
            collation_name = tmp.substring(0, tmp.indexOf(32));
            OUT.log(Level.INFO, "DATABASE COLLATION IS [{0}]", collation_name);
         }

         String default_collation_name = null;
         sql = "SELECT * FROM INFORMATION_SCHEMA.COLLATIONS WHERE COLLATION_NAME LIKE ? and IS_DEFAULT = ?";

         try (PreparedStatement ps = this.createPreparedStatement(con, sql, new String("%" + charset + "%"), new String("Yes"))) {
            rs = this.executeQuery(ps);
            if (rs.next()) {
               default_collation_name = rs.getString("COLLATION_NAME");
            }
         }

         if (collation_name == null) {
            collation_name = default_collation_name;
         }

         OUT.log(Level.INFO, "DEFAULT COLLATION IS [{0}]", default_collation_name);
         boolean isCS = collation_name.indexOf("_ci") < 0;
         MysqlSQLGenerator.collationName = collation_name;
         ((MysqlSQLGenerator)this.sqlGen).setCollation(charset + (isCS ? (charset.indexOf("_") >= 0 ? "_ci" : "_general_ci") : "_bin"));
         ((MysqlSQLGenerator)this.sqlGen).setCollationForEncryptedCols(collation_name);
         ((MysqlSQLGenerator)this.sqlGen).setIsDBCaseSensitive(isCS);
         ((MysqlSQLGenerator)this.sqlGen).setDefaultCharacterSet(charset);
      } catch (SQLException var40) {
         throw new DataBaseException(1014, var40);
      } finally {
         if (rs != null) {
            try {
               rs.close();
            } catch (Exception var36) {
               var36.printStackTrace();
            }
         }

         if (stmt != null) {
            try {
               stmt.close();
            } catch (Exception var35) {
               var35.printStackTrace();
            }
         }
      }
   }

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, int sqlType, Object value) throws SQLException {
      try {
         if (value == null) {
            ps.setNull(columnIndex, sqlType);
         } else if (!(value instanceof Column) && !(value instanceof CaseExpression)) {
            if (sqlType == 16 && value instanceof String) {
               if (!AppResources.TRANSFORM_NUMERIC_VALUE_TO_BOOLEAN
                  || !((String)value).trim().equalsIgnoreCase("0") && !((String)value).trim().equalsIgnoreCase("1")) {
                  ps.setObject(columnIndex, Boolean.valueOf((String)value));
               } else {
                  ps.setObject(columnIndex, value);
               }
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
         statement = connection.createStatement();
         List<String> alterSQLs = new ArrayList<>();

         for (AlterOperation ao : alterTableQuery.getAlterOperations()) {
            TableDefinition td = alterTableQuery.getTableDefinition();
            AlterTableQuery alterQuery = new AlterTableQueryImpl(ao.getTableName());
            if (td != null) {
               alterQuery.setTableDefinition(td);
            }

            switch (ao.getOperationType()) {
               case 1:
                  ColumnDefinition coldDef = (ColumnDefinition)ao.getAlterObject();
                  alterQuery.addColumn(coldDef);
                  alterQuery.getAlterOperations().get(0).setFillUVHValue(ao.fillUVHValues());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  if (coldDef.getUniqueValueGeneration() != null && ao.fillUVHValues()) {
                     AlterTableQuery var39 = new AlterTableQueryImpl(ao.getTableName());
                     if (td != null) {
                        var39.setTableDefinition(td);
                     }

                     var39.modifyColumn(coldDef.getColumnName(), coldDef);
                     alterSQLs.add(this.sqlGen.getSQLForAlterTable(var39));
                     AlterTableQuery var40 = new AlterTableQueryImpl(ao.getTableName());
                     if (td != null) {
                        var40.setTableDefinition(td);
                     }

                     var40.removeUniqueKey(coldDef.getColumnName());
                     alterSQLs.add(this.sqlGen.getSQLForAlterTable(var40));
                  }
                  break;
               case 2:
                  ColumnDefinition cd = (ColumnDefinition)ao.getAlterObject();
                  alterQuery.modifyColumn(cd.getColumnName(), cd);
                  List<String> updateSqls = this.sqlGen.getUpdateSQLForModifyColumnDataEncryption(alterQuery);
                  String updateSQL = null;
                  if (!updateSqls.isEmpty()) {
                     updateSQL = updateSqls.get(0);
                  }

                  if (updateSQL != null && updateSQL.contains("AES_DECRYPT")) {
                     alterSQLs.add(updateSQL);
                     updateSQL = null;
                  }

                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  if (updateSQL != null) {
                     alterSQLs.add(updateSQL);
                  }
                  break;
               case 3:
                  alterQuery.removeColumn(ao.getAlterObject().toString());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 4:
                  alterQuery.addUniqueKey((UniqueKeyDefinition)ao.getAlterObject());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 5:
                  alterQuery.removeUniqueKey(ao.getAlterObject().toString());
                  alterQuery.getAlterOperations().get(0).setActualConstraintName(ao.getActualConstraintName());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 6:
                  alterQuery.addForeignKey((ForeignKeyDefinition)ao.getAlterObject());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 7:
                  alterQuery.removeForeignKey(ao.getAlterObject().toString());
                  alterQuery.getAlterOperations().get(0).setActualConstraintName(ao.getActualConstraintName());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 8:
                  alterQuery.removePrimaryKey(ao.getAlterObject().toString());
                  alterQuery.getAlterOperations().get(0).setActualConstraintName(ao.getActualConstraintName());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 9:
                  PrimaryKeyDefinition pkDef = (PrimaryKeyDefinition)ao.getAlterObject();
                  alterQuery.addPrimaryKey(pkDef);
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 10:
                  alterQuery.addIndex((IndexDefinition)ao.getAlterObject());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 11:
                  alterQuery.dropIndex(ao.getAlterObject().toString());
                  alterQuery.getAlterOperations().get(0).setActualConstraintName(ao.getActualConstraintName());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 12:
                  String[] renameColumns = (String[])ao.getAlterObject();
                  alterQuery.renameColumn(renameColumns[0], renameColumns[1]);
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 13:
                  alterQuery.renameTable(ao.getAlterObject().toString());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  break;
               case 14:
                  ForeignKeyDefinition fk = (ForeignKeyDefinition)ao.getAlterObject();
                  alterQuery.removeForeignKey(fk.getName());
                  alterQuery.getAlterOperations().get(0).setActualConstraintName(ao.getActualConstraintName());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  AlterTableQuery var38 = new AlterTableQueryImpl(ao.getTableName());
                  if (td != null) {
                     var38.setTableDefinition(td);
                  }

                  var38.addForeignKey(fk);
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(var38));
                  break;
               case 15:
                  UniqueKeyDefinition uk = (UniqueKeyDefinition)ao.getAlterObject();
                  alterQuery.removeUniqueKey(uk.getName());
                  alterQuery.getAlterOperations().get(0).setActualConstraintName(ao.getActualConstraintName());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  AlterTableQuery var37 = new AlterTableQueryImpl(ao.getTableName());
                  if (td != null) {
                     var37.setTableDefinition(td);
                  }

                  var37.addUniqueKey(uk);
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(var37));
                  break;
               case 16:
                  IndexDefinition idx = (IndexDefinition)ao.getAlterObject();
                  alterQuery.dropIndex(idx.getName());
                  alterQuery.getAlterOperations().get(0).setActualConstraintName(ao.getActualConstraintName());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  AlterTableQuery var36 = new AlterTableQueryImpl(ao.getTableName());
                  if (td != null) {
                     var36.setTableDefinition(td);
                  }

                  var36.addIndex(idx);
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(var36));
                  break;
               case 17:
                  Object[] obj = (Object[])ao.getAlterObject();
                  alterQuery = new AlterTableQueryImpl(ao.getTableName());
                  if (td != null) {
                     alterQuery.setTableDefinition(td);
                  }

                  alterQuery.removePrimaryKey(obj[0].toString());
                  alterQuery.getAlterOperations().get(0).setActualConstraintName(ao.getActualConstraintName());
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(alterQuery));
                  AlterTableQuery var35 = new AlterTableQueryImpl(ao.getTableName());
                  if (td != null) {
                     var35.setTableDefinition(td);
                  }

                  PrimaryKeyDefinition pk = (PrimaryKeyDefinition)obj[1];
                  var35.addPrimaryKey(pk);
                  alterSQLs.add(this.sqlGen.getSQLForAlterTable(var35));
                  break;
               case 18:
                  this.handleTableAttributesChange(connection, ao);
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
                  throw new IllegalArgumentException("Unknown Operation type specified in AlterOperation");
            }
         }

         for (String alterSQL : alterSQLs) {
            OUT.log(Level.FINE, "Going to execute :: " + alterSQL);
            this.execute(statement, alterSQL);
         }

         if (isCommitRequired) {
            connection.commit();
            connection.setAutoCommit(true);
         }

         isExececuted = true;
      } catch (MetaDataException var28) {
         throw new IllegalArgumentException(var28);
      } catch (Exception var29) {
         SQLException sqle = new SQLException(var29.getMessage());
         sqle.initCause(var29);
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

   @Override
   public List<AlterTableQuery> getAlterQueryForCopyAllConstraints(CreateTableLike cloneTableDetails, boolean copyOnlyFK) throws Exception {
      if (!copyOnlyFK) {
         return super.getAlterQueryForCopyAllConstraints(cloneTableDetails, copyOnlyFK);
      } else {
         boolean processed = false;
         TableDefinition tabDef = cloneTableDetails.getCloneTableDefinition();
         if (tabDef == null) {
            throw new QueryConstructionException("Table definition cannot be null");
         } else {
            String tableName = tabDef.getTableName();
            List<AlterTableQuery> query = new ArrayList<>();
            List<ForeignKeyDefinition> fkDefList = tabDef.getForeignKeyList();
            AlterTableQuery altQuery = new AlterTableQueryImpl(tableName);

            for (ForeignKeyDefinition foreignKeyDefinition : fkDefList) {
               processed = true;
               altQuery.dropIndex(foreignKeyDefinition.getName() + "_IDX");
            }

            if (processed) {
               query.add(altQuery);
            }

            AlterTableQuery addQuery = new AlterTableQueryImpl(tableName);
            List<ForeignKeyDefinition> fkList = tabDef.getForeignKeyList();
            if (fkList != null) {
               for (ForeignKeyDefinition fkDef : fkList) {
                  processed = true;
                  addQuery.addForeignKey(fkDef);
               }
            }

            if (processed) {
               query.add(addQuery);
            }

            OUT.fine("query returned ::: " + query);
            return query;
         }
      }
   }

   @Override
   protected void setDefaultDBHome() {
      System.setProperty("db.home", SERVER_HOME + File.separator + "mysql");
   }

   @Override
   protected String getErrorCodeTableName() {
      return "MySQLErrorCode";
   }

   @Override
   protected boolean isMigrateSCHARRequired(ColumnDefinition colDef) {
      return colDef.getMaxLength() <= 255;
   }

   @Override
   protected int getFetchSize() {
      return Integer.MIN_VALUE;
   }

   @Override
   public void createDB(Connection connection, String dbName, String userName, String password, boolean ignoreIfExists) throws SQLException {
      try {
         super.createDB(connection, dbName, userName, password, ignoreIfExists);
      } catch (SQLException var7) {
         if (ignoreIfExists && var7.getErrorCode() == 1007) {
            OUT.warning("DataBase " + dbName + " already exists...");
         } else {
            throw var7;
         }
      }
   }

   @Override
   public boolean isTableNotFoundException(SQLException sqle) {
      return sqle.getErrorCode() == 1146 && "42S02".equals(sqle.getSQLState());
   }

   @Override
   public void addBatch(Object[] rowLvlByteValues, BulkLoad bulk) throws IOException, SQLException {
      String colDataType = "";
      DataBufferStream dataBufferStream = (DataBufferStream)bulk.getBulkInsertObject().getBulkObject();

      for (int index = 0; index < rowLvlByteValues.length; index++) {
         Object value = rowLvlByteValues[index];
         colDataType = bulk.getBulkInsertObject().getColTypeNames().get(index);
         if (DataTypeUtil.isEDT(colDataType)) {
            colDataType = DataTypeManager.getDataTypeDefinition(colDataType).getBaseType();
         }

         if (!DataTypeUtil.isUDT(colDataType) || DataTypeManager.getDataTypeDefinition(colDataType).getMeta().processInput()) {
            if (null == value) {
               dataBufferStream.getOutputStream().write(NULL);
            } else if (colDataType.equalsIgnoreCase("NCHAR")
               || colDataType.equalsIgnoreCase("SCHAR")
               || colDataType.equalsIgnoreCase("CHAR")
               || colDataType.equalsIgnoreCase("VARCHAR")
               || colDataType.equalsIgnoreCase("TEXT")
               || colDataType.equalsIgnoreCase("NTEXT")
               || colDataType.equalsIgnoreCase("LONGTEXT")) {
               dataBufferStream.getOutputStream().write(Hex.encodeHexString(super.getBytesForObject(value)).getBytes());
            } else if (!colDataType.equalsIgnoreCase("BLOB") && !colDataType.equalsIgnoreCase("LONGBLOB") && !colDataType.equalsIgnoreCase("SBLOB")) {
               if (colDataType.equalsIgnoreCase("BOOLEAN") || colDataType.equalsIgnoreCase("TINYINT")) {
                  String defaultValue = "";
                  if (value instanceof Short) {
                     defaultValue = Short.toString((Short)value);
                     value = defaultValue.getBytes();
                     if (defaultValue.length() > 1) {
                        OUT.fine("Writing TinyInt Value ! Value not a boolean.." + value);
                     }

                     dataBufferStream.getOutputStream().write((byte[])value);
                  } else {
                     if (value instanceof String) {
                        defaultValue = String.valueOf(value);
                     } else if (value instanceof Boolean) {
                        defaultValue = Boolean.toString((Boolean)value);
                     } else if (value instanceof byte[]) {
                        defaultValue = new String((byte[])value);
                     }

                     if (defaultValue.equalsIgnoreCase("true")
                        || defaultValue.equalsIgnoreCase("1")
                        || defaultValue.equalsIgnoreCase("t")
                        || defaultValue.equalsIgnoreCase("y")
                        || defaultValue.equalsIgnoreCase("yes")) {
                        value = TRUE;
                     } else if (!defaultValue.equalsIgnoreCase("false")
                        && !defaultValue.equalsIgnoreCase("0")
                        && !defaultValue.equalsIgnoreCase("f")
                        && !defaultValue.equalsIgnoreCase("n")
                        && !defaultValue.equalsIgnoreCase("no")) {
                        value = super.getBytesForObject(value);
                     } else {
                        value = FALSE;
                     }

                     dataBufferStream.getOutputStream().write((byte[])value);
                  }
               } else if (DataTypeUtil.isUDT(colDataType)) {
                  dataBufferStream.getOutputStream().write(DataTypeManager.getDataTypeDefinition(colDataType).getDTAdapter(this.getDBType()).getBytes(value));
               } else {
                  dataBufferStream.getOutputStream().write(super.getBytesForObject(value));
               }
            } else {
               if (value instanceof InputStream) {
                  streamBytea((InputStream)value, dataBufferStream.getOutputStream());
               }

               if (value instanceof byte[]) {
                  streamBytea((byte[])value, dataBufferStream.getOutputStream());
               }

               if (value instanceof String) {
                  streamBytea(((String)value).getBytes(), dataBufferStream.getOutputStream());
               }
            }

            if (index != rowLvlByteValues.length - 1) {
               dataBufferStream.getOutputStream().write(9);
            }
         }
      }

      dataBufferStream.getOutputStream().write(13);
   }

   private static void streamBytea(InputStream stream, OutputStream encodingWriter) throws IOException {
      byte[] bytes = new byte[3072];
      int read = -1;

      while (stream.read(bytes, 0, bytes.length) != -1) {
         encodingWriter.write(Hex.encodeHexString(bytes).getBytes());
      }
   }

   private static void streamBytea(byte[] bytes, OutputStream encodingWriter) throws IOException {
      encodingWriter.write(Hex.encodeHexString(bytes).getBytes());
   }

   @Override
   public void execBulk(BulkLoad bulk) throws SQLException, IOException, MetaDataException {
      Statement statement = null;

      try {
         bulk.getBulkInsertObject().setIsReadyToWrite(Boolean.TRUE);
         OUT.fine("Exec Bulk has been started!!!");
         statement = ((LogicalConnection)bulk.getConnection()).getPhysicalConnection().createStatement();
         ((com.mysql.jdbc.Statement)statement).setLocalInfileInputStream(((DataBufferStream)bulk.getBulkInsertObject().getBulkObject()).getInputStream());
         statement.execute(bulk.getBulkInsertObject().getSQL());
         OUT.fine("Exec Bulk has been terminated!!!");
         OUT.log(Level.INFO, "Bulk Load Operation Completed!!!");
      } catch (Throwable var12) {
         var12.printStackTrace();
         SQLException sqe = new SQLException(var12.getMessage());
         sqe.initCause(var12);
         bulk.getBulkInsertObject().setError(sqe);
         throw sqe;
      } finally {
         try {
            if (statement != null) {
               statement.close();
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }
   }

   @Override
   public boolean isBundledDB() {
      if (this.isBundledDB == null) {
         boolean isBundled = false;
         if (!this.isLoopbackAddress()) {
            OUT.log(Level.INFO, "isBundled :: {0}", isBundled);
         } else if (!new File(System.getProperty("db.home") + File.separator + "bin").exists()) {
            OUT.log(Level.INFO, "mysql not found at :: {0}", new File(System.getProperty("db.home") + File.separator + "bin"));
            OUT.log(Level.INFO, "isBundled :: {0}", isBundled);
         } else {
            try {
               List<String> commandList = new ArrayList<>();
               String dbhome = System.getProperty("db.home").replace("/", File.separator);
               boolean isWindows = OSCheckUtil.isWindows(OSCheckUtil.getOS());
               String mysqlPath = dbhome + File.separator + "bin" + File.separator + (isWindows ? "mysql.exe" : "mysql");
               if (!new File(mysqlPath).exists()) {
                  OUT.log(Level.INFO, "mysql binary path :: {0}", mysqlPath);
                  throw new IOException("mysql binary does not exists. Make sure whether the Mysql DB bundled with the product.");
               }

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
               String tmpHome = dbhome + File.separator + "tmp";
               commandList.add(mysqlPath);
               String myCnf = System.getProperty("db.home") + File.separator + "bin" + File.separator + "my.cnf";
               if (new File(myCnf).exists()) {
                  commandList.add("--defaults-file=" + myCnf);
               } else {
                  commandList.add("--no-defaults");
               }

               commandList.add("--port=" + port);
               if (!isWindows) {
                  if (!new File(tmpHome + File.separator + "mysql.sock").exists()) {
                     commandList.add("--host=" + InetAddress.getByName(host).getHostAddress());
                  } else {
                     if (!host.equals("localhost")) {
                        commandList.add("-h");
                        commandList.add(host);
                     }

                     commandList.add("--socket=" + new File(tmpHome + File.separator + "mysql.sock").getCanonicalPath());
                  }
               }

               commandList.add("--user=" + username);
               commandList.add("--password=" + password);
               commandList.add("--default-character-set=utf8");
               commandList.add("-e");
               commandList.add("SHOW VARIABLES LIKE 'datadir'");
               int size = commandList.size();
               String[] commandToExecute = commandList.toArray(new String[size]);
               Process p = Runtime.getRuntime().exec(commandToExecute);
               commandList.set(commandList.indexOf("--password=" + password), "--password=*******");
               OUT.log(Level.FINE, "Command to be executed {0} ", commandList);
               String dataDir = null;
               BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(p.getInputStream()));
               String line = null;

               while ((line = bufferedReader.readLine()) != null) {
                  if (line.indexOf("datadir") != -1) {
                     line = line.replace("|", "");
                     line = line.replace("\t", "");
                     line = line.replace("datadir", "");
                     dataDir = line.trim();
                     break;
                  }
               }

               String dataDirectory = new File(System.getProperty("db.home") + File.separator + "data").getCanonicalPath();
               if (dataDir != null) {
                  OUT.log(Level.INFO, "DB Home from DB:: {0}", new File(dataDir.trim()).getCanonicalPath());
               }

               OUT.log(Level.INFO, "DB Home from Props :: {0}", dataDirectory);
               if (dataDir != null && dataDirectory.equals(new File(dataDir.trim()).getCanonicalPath())) {
                  isBundled = true;
               } else {
                  isBundled = false;
               }
            } catch (IOException var22) {
               var22.printStackTrace();
            }
         }

         this.isBundledDB = isBundled;
      }

      return this.isBundledDB;
   }

   @Override
   protected String getBackupHandlerClassName() {
      return MysqlBackupHandler.class.getName();
   }

   @Override
   protected String getRestoreHandlerClassName() {
      return MysqlRestoreHandler.class.getName();
   }

   @Override
   public SQLException handleSQLException(SQLException sqle, Connection connection, boolean isWrite) throws SQLException {
      int errorCode = this.getErrorCode(sqle);
      if (this.readOnlyMode && (Arrays.binarySearch(MYSQL_ACCESS_DENIED_ERROR_CODES, errorCode) >= 0 || connection.isReadOnly()) && isWrite) {
         OUT.log(Level.FINEST, "Ignoring the AccessDenied exception from the mysql server ", (Throwable)sqle);
      } else {
         for (Throwable cause = sqle; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException && "08S01".equalsIgnoreCase(((SQLException)cause).getSQLState())) {
               SQLException sqlcause = (SQLException)cause;
               ConsoleOut.println("Mysql DB Server is not running in the specified port.");
               ConsoleOut.println("Check that the hostname and port are correct and Mysql server is accepting connections");
            }
         }
      }

      return super.handleSQLException(sqle, connection, isWrite);
   }

   @Override
   public String getDBSpecificExceptionSorterName() {
      return "com.adventnet.db.adapter.mysql.MysqlExceptionSorter";
   }

   @Override
   protected void validateAlterTableQuery(Connection connection, AlterTableQuery atq) throws SQLException, QueryConstructionException {
      super.validateAlterTableQuery(connection, atq);
      TableDefinition td = null;

      try {
         td = MetaDataUtil.getTableDefinitionByName(atq.getTableName());
      } catch (MetaDataException var13) {
         throw new QueryConstructionException("Exception occurred while fetching the tableDefinition for the tableName :: [" + atq.getTableName() + "]", var13);
      }

      for (AlterOperation ao : atq.getAlterOperations()) {
         Object alterObject = ao.getAlterObject();
         switch (ao.getOperationType()) {
            case 12:
            case 22:
               String[] names = (String[])alterObject;
               String existingColumnName = names[0];
               String newColumnName = names[1];

               for (ForeignKeyDefinition fk : td.getForeignKeyList()) {
                  if (fk.getFkColumns().contains(existingColumnName)) {
                     throw new QueryConstructionException("This column cannot be renamed since it is participated in foreign-key :: " + fk);
                  }
               }

               try {
                  List<ForeignKeyDefinition> fks = MetaDataUtil.getReferringForeignKeyDefinitions(atq.getTableName());
                  if (fks != null) {
                     for (ForeignKeyDefinition fkDef : fks) {
                        if (fkDef.getFkRefColumns().contains(existingColumnName)) {
                           throw new QueryConstructionException("This column cannot be renamed since it is being referred by other tables :: " + fks);
                        }
                     }
                  }
               } catch (MetaDataException var14) {
                  throw new QueryConstructionException(
                     "Exception occurred while validating for renaming column from :: [" + existingColumnName + "] to [" + newColumnName + "]", var14
                  );
               }
         }
      }
   }

   @Override
   public boolean hasPermissionForBackup(Connection conn) throws Exception {
      String[] previlages = new String[]{"Select_priv", "Lock_tables_priv", "Event_priv"};
      int count = previlages.length;
      String selectStatement = "";

      for (String prev : previlages) {
         selectStatement = selectStatement + prev + ',';
      }

      selectStatement = selectStatement.subSequence(0, selectStatement.lastIndexOf(44)).toString();
      boolean[] userTable = new boolean[count];
      boolean[] dbTable = new boolean[count];
      userTable = this.checkInUserTable(conn, selectStatement, count);
      dbTable = this.checkInDBTable(conn, selectStatement, count);
      boolean result = true;

      for (int i = 0; i < count; i++) {
         result = result && (userTable[i] || dbTable[i]);
      }

      return result;
   }

   @Override
   public boolean hasPermissionForRestore(Connection conn) throws Exception {
      String[] previlages = new String[]{"Insert_priv", "Drop_priv", "Create_priv"};
      int count = previlages.length;
      String selectStatement = "";

      for (String prev : previlages) {
         selectStatement = selectStatement + prev + ',';
      }

      selectStatement = selectStatement.subSequence(0, selectStatement.lastIndexOf(44)).toString();
      boolean[] userTable = new boolean[count];
      boolean[] dbTable = new boolean[count];
      userTable = this.checkInUserTable(conn, selectStatement, count);
      dbTable = this.checkInDBTable(conn, selectStatement, count);
      boolean result = true;

      for (int i = 0; i < count; i++) {
         result = result && (userTable[i] || dbTable[i]);
      }

      return result;
   }

   private boolean[] checkInDBTable(Connection conn, String selectStatement, int count) throws SQLException, QueryConstructionException {
      boolean[] result = new boolean[count];
      String query = "SELECT " + selectStatement + " FROM mysql.db WHERE db = ? and User = (SELECT LEFT(CURRENT_USER(),LOCATE('@',CURRENT_USER()) - 1))";

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query, this.getDBProps().getProperty("DBName"));
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         OUT.log(Level.INFO, ps.toString());
         if (rs.next()) {
            for (int i = 0; i < count; i++) {
               result[i] = rs.getBoolean(i + 1);
            }
         }
      }

      return result;
   }

   private boolean[] checkInUserTable(Connection conn, String selectStatement, int count) throws SQLException, QueryConstructionException {
      boolean[] result = new boolean[count];
      String query = "SELECT " + selectStatement + " FROM mysql.user WHERE User = (SELECT LEFT(CURRENT_USER(),LOCATE('@',CURRENT_USER()) - 1));";

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query);
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         if (rs.next()) {
            for (int i = 0; i < count; i++) {
               result[i] = rs.getBoolean(i + 1);
            }
         }
      }

      return result;
   }

   @Override
   public long getSizeOfDB(Connection conn) {
      long size = -1L;
      String query = "SELECT SUM(data_length + index_length) FROM information_schema.tables WHERE table_schema = '"
         + this.getDBProps().getProperty("DBName")
         + "'";

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query, this.getDBProps().getProperty("DBName"));
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         OUT.log(Level.FINE, ps.toString());
         if (rs.next()) {
            String databaseSize = rs.getString(1);
            if (databaseSize != null && !databaseSize.equals("")) {
               size = Long.parseLong(databaseSize);
            } else {
               OUT.log(Level.WARNING, "The database must be empty. So size of the database cannot be obtained.");
            }
         } else {
            OUT.log(Level.WARNING, "The size of the database cannot be obtained");
         }
      } catch (Exception var37) {
         var37.printStackTrace();
      }

      return size;
   }

   @Override
   public String getDBSystemProperty(Connection conn, String property) throws SQLException, QueryConstructionException {
      DataSet ds = null;
      String result = null;
      String query = "SHOW VARIABLES WHERE variable_name = ?";

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query, property);
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         OUT.log(Level.FINE, ps.toString());
         if (rs.next()) {
            result = rs.getString(2);
         }
      }

      return result;
   }

   @Override
   protected String getDBSpecificSQLModifierName() throws Exception {
      return MysqlSQLModifier.class.getName();
   }

   @Override
   public String getDBType() {
      return "mysql";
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

   @Override
   public boolean changePassword(String userName, String oldPassword, String newPassword, Connection c) throws SQLException {
      if (!this.isBundledDB()) {
         throw new SQLException("ChangePassword can be invoked for the database which has been bundled with the product!!");
      } else if (oldPassword.equals(newPassword)) {
         OUT.log(Level.WARNING, "old and new password is same for the user {0}", userName);
         return false;
      } else {
         newPassword = newPassword.replace("'", "''");
         OUT.info("Going to change database password for the user: " + userName);
         String query = "update mysql.user set Password = password('" + newPassword + "')";
         String query1 = "flush privileges";
         Statement stmt = null;
         boolean result = false;

         try {
            ((MySqlDBInitializer)this.getDBInitializer()).invalidateCommandTemplate();
            stmt = c.createStatement();
            stmt.executeUpdate(query);
            OUT.log(Level.FINE, "Executed statement :: [{0}]", new Object[]{query.replace(newPassword, "***********")});
            stmt.executeUpdate(query1);
            OUT.log(Level.FINE, "Executed statement :: [{0}]", new Object[]{query1});
            result = true;
         } catch (SQLException var13) {
            result = false;
            throw var13;
         } finally {
            if (stmt != null) {
               stmt.close();
            }
         }

         return result;
      }
   }

   @Override
   public boolean startDB(String connectionURL, String userName, String password) throws Exception {
      Map properties = this.splitConnectionURL(connectionURL);
      String host = (String)properties.get("Server");
      Integer port = (Integer)properties.get("Port");
      return this.getDBInitializer().startDBServer(port, host, userName, password);
   }

   private List<String> getCharacterSetColumnsOfTable(String tableName, String[] columnNames) throws QueryConstructionException {
      try {
         if (!MetaDataUtil.isAttributePresentFor(tableName)) {
            return null;
         }
      } catch (MetaDataException var10) {
         OUT.log(Level.SEVERE, "Exception occurred while getting attributes of table.");
         throw new QueryConstructionException("Exception occurred while getting attributes of table: " + tableName, var10);
      }

      int colSize = columnNames.length;
      List<String> charactersetCols = null;

      for (int i = 1; i <= colSize; i++) {
         String columnName = columnNames[i - 1];
         String characterSet = null;

         try {
            characterSet = MetaDataUtil.getAttribute(tableName + "." + columnName + ".characterset-" + this.getDBType());
         } catch (MetaDataException var9) {
            OUT.log(Level.SEVERE, "Exception occurred while getting characterset and collation.");
            throw new QueryConstructionException("Exception occurred while getting charcaterset and collation for column: " + columnName, var9);
         }

         if (characterSet != null) {
            if (charactersetCols == null) {
               charactersetCols = new ArrayList<>();
            }

            charactersetCols.add(columnName);
         }
      }

      return charactersetCols;
   }

   @Override
   protected Map<Column, Object> getInsertColumnsMapOfRow(TableDefinition td, String[] columnNames, Object[] rowValues) throws QueryConstructionException {
      List<String> charactersetCols = this.getCharacterSetColumnsOfTable(td.getTableName(), columnNames);
      LinkedHashMap insertColumnsMap = new LinkedHashMap();

      for (int i = 0; i < columnNames.length; i++) {
         String columnName = columnNames[i];
         Column column = Column.getColumn(td.getTableName(), columnName);
         ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
         column.setDefinition(cd);
         column.setDataType(cd.getDataType());
         Object value = rowValues[i];
         if (charactersetCols != null && charactersetCols.contains(columnName) && value == null) {
            insertColumnsMap.put(column, "PreparedStatementIgnoreCharacterset");
         } else if (value instanceof Function) {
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
      return conn.prepareStatement(insertSQL);
   }
}
