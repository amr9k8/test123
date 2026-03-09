package com.adventnet.db.adapter.mssql;

import com.adventnet.db.adapter.BulkInsertObject;
import com.adventnet.db.adapter.DBInitializer;
import com.adventnet.db.adapter.DCAdapter;
import com.adventnet.db.adapter.Jdbc20DBAdapter;
import com.adventnet.db.adapter.RestoreDBParams;
import com.adventnet.db.adapter.ResultSetAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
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
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.internal.AppResources;
import com.microsoft.sqlserver.jdbc.SQLServerBulkCopy;
import com.microsoft.sqlserver.jdbc.SQLServerBulkCopyOptions;
import com.microsoft.sqlserver.jdbc.SQLServerConnection;
import com.zoho.cp.LogicalConnection;
import com.zoho.mickey.api.DataTypeUtil;
import com.zoho.mickey.db.mssql.MssqlSQLModifier;
import com.zoho.mickey.exception.DataBaseException;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Array;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MssqlDBAdapter extends Jdbc20DBAdapter {
   static final transient Logger out = Logger.getLogger(MssqlDBAdapter.class.getName());
   private static final String DEFAULT_MASTERKEY_PASSWORD = "Password123";
   private static final String DEFAULT_CERTIFICATE_NAME = "ZOHO_CERT";
   private static final String DEFAULT_CERTIFICATE_SUB = "Created by ZOHO";
   private static final String DEFAULT_SYMM_KEY_NAME = "ZOHO_SYMM_KEY";
   private static final String DEFAULT_SYMM_KEY_ALGO = "AES_256";
   private static final String DEFAULT_SYMM_KEY_ALTALGO = "TRIPLE_DES";
   private static final String DEFAULT_IDENTITY_VALUE = "ZOHO_Identity_Value";
   private static final String DEFAULT_KEY_SOURCE = "ZOHO_Key_Source";
   private MssqlSQLGenerator mssqlGen = null;
   private MssqlDBInitializer dbInitializer = null;
   private boolean supportFilteredUniqueIndex;
   private MssqlDBAdapter.Mssql2005DBAdapter mssql2005Adapter = new MssqlDBAdapter.Mssql2005DBAdapter();
   private static boolean supportsEncryption = false;
   private static boolean isTextDataTypeDeprecated = false;

   public MssqlDBAdapter() {
      this.dbInitializer = new MssqlDBInitializer();
   }

   public MssqlDBAdapter.Mssql2005DBAdapter getSql2005DBAdapter() {
      return this.mssql2005Adapter;
   }

   @Override
   public void initialize(Properties props) {
      super.initialize(props);
      this.mssqlGen = (MssqlSQLGenerator)this.sqlGen;
      String masterkeyPass = props.getProperty("masterkey.password");
      masterkeyPass = masterkeyPass != null ? masterkeyPass : "Password123";
      String certificateName = props.getProperty("certificate.name");
      certificateName = certificateName != null ? certificateName : "ZOHO_CERT";
      String certificateSub = props.getProperty("certificate.subject");
      certificateSub = certificateSub != null ? certificateSub : "Created by ZOHO";
      String symmkeyName = props.getProperty("symmetrickey.name");
      symmkeyName = symmkeyName != null ? symmkeyName : "ZOHO_SYMM_KEY";
      String symmkeyAlgo = props.getProperty("symmetrickey.algo", "AES_256");
      String symmkeyAlgo_alt = props.getProperty("symmetrickey.altalgo", "TRIPLE_DES");
      String identityValue = props.getProperty("identity.value", "ZOHO_Identity_Value");
      String keySource = props.getProperty("key.source", "ZOHO_Key_Source");
      boolean rowGUIDEnable = Boolean.parseBoolean(props.getProperty("enable.rowguid"));
      boolean treatCharAsNChar = Boolean.parseBoolean(props.getProperty("treat.char.as.nchar", "false"));
      this.mssqlGen.setRowGuidEnable(rowGUIDEnable);
      this.mssqlGen.setCertificateName(certificateName);
      this.mssqlGen.setSymmetricKeyName(symmkeyName);
      this.mssqlGen.setMasterkeyPassword(masterkeyPass);
      this.mssqlGen.setSymmetricKeyAlgorithm(symmkeyAlgo);
      this.mssqlGen.setSymmetricKeyAltAlgorithm(symmkeyAlgo_alt);
      this.mssqlGen.setCertificateSubject(certificateSub);
      this.mssqlGen.setIdentityValue(identityValue);
      this.mssqlGen.setKeySource(keySource);
      if (treatCharAsNChar) {
         this.mssqlGen.treatCharAsNChar();
      }

      this.mssqlGen.setIsDBMigration(this.isDBMigration);
   }

   public void setIsDBMigration(boolean isMigration) {
      this.mssqlGen.setIsDBMigration(isMigration);
   }

   /** @deprecated */
   @Override
   protected ResultSet getTablesFromDB(DatabaseMetaData metaData) throws SQLException {
      return this.getTablesFromDB(metaData, null);
   }

   @Override
   public void dropAllTables(Connection connection, boolean onlyProductTables) throws SQLException, MetaDataException {
      if (onlyProductTables) {
         super.dropAllTables(connection, onlyProductTables);
      } else {
         Statement stmt = null;

         try {
            stmt = connection.createStatement();
            List tableNames = this.getTables(connection, this.getCurrentSchema(connection));
            List<String> templist = new ArrayList<>();
            templist.addAll(tableNames);
            List<String> orderedTables = this.getOrderedTables(connection, tableNames);
            templist.removeAll(orderedTables);
            orderedTables.addAll(templist);
            List tablesNotDropped = null;

            do {
               List var26 = new ArrayList();
               int size = orderedTables.size();
               if (size == 0) {
                  System.out.println("No Tables found in the specified DB.");
               }

               int tablesDropped = 0;

               for (String tableName : orderedTables) {
                  StringBuilder dropSQL = new StringBuilder();

                  try {
                     dropSQL.append(this.sqlGen.getSQLForDrop(tableName, true));
                     this.mssqlGen.appendIfExistsForDropTable(tableName, dropSQL);
                     this.execute(stmt, dropSQL.toString());
                     tablesDropped++;
                     this.printInConsole("Dropped table " + tableName, tablesDropped % 50 == 0);
                  } catch (SQLException var23) {
                     var26.add(tableName);
                  }
               }

               ConsoleOut.println("");
               orderedTables = new ArrayList<>(var26);
            } while (!orderedTables.isEmpty());
         } catch (Exception var24) {
            var24.printStackTrace();
         } finally {
            try {
               if (stmt != null) {
                  stmt.close();
               }
            } catch (Exception var22) {
               var22.printStackTrace();
            }
         }
      }
   }

   private List getOrderedTables(Connection connection, List tables) throws SQLException {
      DatabaseMetaData dbMeta = connection.getMetaData();
      HashMap relationsMap = new HashMap();

      for (int i = 0; i < tables.size(); i++) {
         String tableName = (String)tables.get(i);
         ResultSet rs = null;

         try {
            rs = dbMeta.getExportedKeys(null, null, tableName);

            while (rs.next()) {
               String fkTable = rs.getString("FKTABLE_NAME");
               List relTables = (List)relationsMap.get(tableName);
               if (relTables == null) {
                  relTables = new ArrayList();
               }

               if (!relTables.contains(fkTable)) {
                  relTables.add(fkTable);
               }

               relationsMap.put(tableName, relTables);
            }
         } catch (SQLException var18) {
            var18.printStackTrace();
         } finally {
            if (rs != null) {
               try {
                  rs.close();
               } catch (SQLException var17) {
               }
            }
         }
      }

      return this.constuctList(relationsMap);
   }

   private List constuctList(HashMap relationsMap) {
      List orderedTables = new ArrayList();
      int numTables = relationsMap.size();

      for (String mainTable : relationsMap.keySet()) {
         List relTables = (List)relationsMap.get(mainTable);
         int mainIndex = orderedTables.indexOf(mainTable);

         for (int i = 0; i < relTables.size(); i++) {
            String relTable = (String)relTables.get(i);
            int relIndex = orderedTables.indexOf(relTable);
            if (relIndex == -1 && mainIndex == -1) {
               orderedTables.add(relTable);
            } else if (mainIndex != -1) {
               if (relIndex == -1) {
                  orderedTables.add(mainIndex, relTable);
               } else if (relIndex != -1 && relIndex > mainIndex) {
                  orderedTables.remove(relIndex);
                  orderedTables.add(mainIndex, relTable);
               }
            }
         }

         if (mainIndex == -1) {
            orderedTables.add(mainTable);
         }
      }

      return orderedTables;
   }

   @Override
   protected ResultSet getTablesFromDB(DatabaseMetaData metaData, String schemaName) throws SQLException {
      return metaData.getTables(null, schemaName, "%", new String[]{"TABLE"});
   }

   @Override
   protected String getUniqueKeyName(String ukName) {
      return "";
   }

   @Override
   protected ResultSetAdapter getResultSetAdapter(ResultSet rs) throws SQLException {
      return new MssqlResultSetAdapter(rs);
   }

   @Override
   public void dropTable(Statement stmt, String tableName, boolean cascade, List relatedTables) throws SQLException {
      try {
         String dropSQL = this.sqlGen.getSQLForDrop(tableName, cascade);
         this.execute(stmt, dropSQL);
         List<ForeignKeyDefinition> fkList = null;

         try {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
            if (td == null) {
               out.log(Level.SEVERE, "Unknown table name {0} specified. Dropping triggers ignored. ", tableName);
            } else {
               fkList = td.getForeignKeyList();
            }
         } catch (MetaDataException var8) {
            throw new RuntimeException("Exception occured while getting foreignkeys for the table :: [" + tableName + "]");
         }

         if (fkList != null && fkList.size() > 0) {
            out.log(Level.FINE, "Going to drop the FK as for the tableName :: [{0}]", tableName);
            this.dropTriggers(stmt, fkList);
         }
      } catch (QueryConstructionException var9) {
         SQLException sqle = new SQLException(var9.getMessage());
         sqle.initCause(var9);
         throw sqle;
      }
   }

   @Override
   public void createTable(Statement stmt, String createSQL, List relatedTables) throws SQLException {
      this.execute(stmt, createSQL);
   }

   @Override
   public void createTable(Statement stmt, TableDefinition tabDefn, String createTableOptions, List relatedTables) throws SQLException {
      super.createTable(stmt, tabDefn, createTableOptions, relatedTables);
      List fkList = tabDefn.getForeignKeyList();
      if (!tabDefn.creatable()) {
         out.log(Level.INFO, "Not creating the FK/UK triggers for the table :: [{0}], since it is specified as CREATETABLE false.", tabDefn.getTableName());
      } else {
         if (fkList != null) {
            this.createTriggers(stmt, fkList, null);
         }

         List uniqueKeys = tabDefn.getUniqueKeys();
         if (!this.supportFilteredUniqueIndex && uniqueKeys != null) {
            this.mssql2005Adapter.createTriggersForUK(stmt, tabDefn, uniqueKeys, true);
         }
      }
   }

   @Override
   public void createTables(Statement stmt, String schemaName, List tableDefnList, List tablesPresent) throws SQLException {
      super.createTables(stmt, schemaName, tableDefnList, tablesPresent);
      int size = tableDefnList.size();

      for (int i = 0; i < size; i++) {
         TableDefinition tDef = (TableDefinition)tableDefnList.get(i);
         if (!tDef.creatable()) {
            out.log(
               Level.INFO,
               "createTables :: Not creating the FK triggers for the table :: [{0}], since it is specified as CREATETABLE false.",
               tDef.getTableName()
            );
         } else {
            List fkList = tDef.getForeignKeyList();
            if (fkList != null && !tDef.isTemplate()) {
               this.createTriggers(stmt, fkList, null);
            }
         }
      }
   }

   private void dropUniqueIndexForUK(Statement stmt, TableDefinition tabDefn, List<UniqueKeyDefinition> uniqueKeys) throws SQLException {
      for (UniqueKeyDefinition ukd : uniqueKeys) {
         String tableName = tabDefn.getTableName();

         try {
            String dropIdxSql = this.sqlGen.getSQLForDropIndex(tableName, ukd.getName());
            out.log(Level.FINER, "Dropping index for {0} in table {1} : {2}", new Object[]{ukd.getName(), tableName, dropIdxSql});
            this.execute(stmt, dropIdxSql);
         } catch (QueryConstructionException var8) {
            out.log(Level.WARNING, "Error while getting drop index sql for Unique Constraint {0} in table {1}", new Object[]{ukd.getName(), tableName});
         }
      }
   }

   private void createUniqueIndex(
      Statement stmt, TableDefinition tabDefn, List<UniqueKeyDefinition> uniqueKeys, List<ColumnDefinition> modifiedColDef, Map<String, String> oldColVsNewCol
   ) throws SQLException {
      for (UniqueKeyDefinition ukDef : uniqueKeys) {
         this.createUniqueIndex(stmt, tabDefn, ukDef, modifiedColDef, oldColVsNewCol);
      }
   }

   public void createUniqueIndex(Statement stmt, TableDefinition tableDefinition, UniqueKeyDefinition ukDef) throws SQLException {
      this.createUniqueIndex(stmt, tableDefinition, ukDef, null, null);
   }

   private void createUniqueIndex(
      Statement stmt, TableDefinition tabDefn, UniqueKeyDefinition ukDef, List<ColumnDefinition> modifiedColumnDef, Map<String, String> oldColVsNewCol
   ) throws SQLException {
      String indexName = ukDef.getName();
      String indexStr = ((MssqlSQLGenerator)this.sqlGen).getSQLForCreateUniqueIndex(indexName, tabDefn, ukDef, modifiedColumnDef, oldColVsNewCol);
      out.log(Level.FINE, "Create unique index for unique Key of table {0} SQL constructed is {1}", new Object[]{tabDefn.getTableName(), indexStr});
      this.execute(stmt, indexStr);
   }

   public boolean isUniqueIndexCreated(Statement statement, String tableName, String uniqueKeyName) throws SQLException {
      if (this.supportFilteredUniqueIndex) {
         tableName = this.sqlGen.escapeSpecialCharacters(tableName, 1);
         uniqueKeyName = this.sqlGen.escapeSpecialCharacters(uniqueKeyName, 1);
         String checkIndexExistsSQL = "SELECT OBJECT_NAME(object_id) as table_name, name as index_name, is_unique_constraint, is_unique, is_primary_key FROM sys.indexes WHERE is_unique = 1 AND is_unique_constraint != 1 AND object_id = OBJECT_ID('"
            + tableName
            + "') AND name = '"
            + uniqueKeyName
            + "'";

         boolean var7;
         try (ResultSet rs = statement.executeQuery(checkIndexExistsSQL)) {
            var7 = rs.next();
         }

         return var7;
      } else {
         return false;
      }
   }

   private static List<ForeignKeyDefinition> getReferringFKDefs(String tableName) {
      try {
         List<ForeignKeyDefinition> refFKs = MetaDataUtil.getReferringForeignKeyDefinitions(tableName);
         List<ForeignKeyDefinition> fkds = new ArrayList<>();
         if (refFKs != null && !refFKs.isEmpty()) {
            fkds.addAll(refFKs);
            if (refFKs.stream().filter(fd -> {
               return fd.getMasterTableName().equals(tableName);
            }).findFirst().get() != null) {
               Collections.rotate(fkds, -1);
            }
         }

         return fkds;
      } catch (MetaDataException var3) {
         throw new RuntimeException("Exception occurred while fetching the referring FKDefinitions for the tableName :: [" + tableName + "]", var3);
      }
   }

   private void dropTrigger(Statement stmt, ForeignKeyDefinition removedFK) throws SQLException {
      out.log(Level.FINE, "Entered dropTrigger for the removedFK :: [{0}]", removedFK);
      List<ForeignKeyDefinition> removedFKs = new ArrayList<>();
      removedFKs.add(removedFK);
      this.dropTriggers(stmt, removedFKs);
   }

   private void dropTriggers(Statement stmt, List<ForeignKeyDefinition> removedFKs) throws SQLException {
      List<String> masterTables = new ArrayList<>();

      for (ForeignKeyDefinition removedFK : removedFKs) {
         if ((removedFK.getConstraints() == 1 || removedFK.getConstraints() == 2) && !masterTables.contains(removedFK.getMasterTableName())) {
            masterTables.add(removedFK.getMasterTableName());
         }
      }

      for (String masterTableName : masterTables) {
         List<ForeignKeyDefinition> refFKs = getReferringFKDefs(masterTableName);
         if (!refFKs.removeAll(removedFKs)) {
            throw new RuntimeException(
               "Exception occurred while dropTrigger for the removedFK :: ["
                  + removedFKs
                  + "]. No such ForeignKey found in the referring FKs list ["
                  + refFKs
                  + "] for this master table name"
            );
         }

         String triggerName = this.mssqlGen.getTriggerName(masterTableName);
         String dropTriggerSQL = this.mssqlGen.getSQLForDeleteTrigger(triggerName);
         out.log(Level.FINE, "Drop trigger SQL is {0}", dropTriggerSQL);
         this.execute(stmt, dropTriggerSQL);
         if (refFKs.size() > 0) {
            String createTriggerSQL = this.mssqlGen.getSQLForCreateTrigger(masterTableName, refFKs);
            out.log(Level.FINE, "Create trigger SQL constructed is {0}", createTriggerSQL);
            this.execute(stmt, createTriggerSQL);
         }
      }
   }

   private void createTrigger(Statement stmt, ForeignKeyDefinition addedFK, Map<String, String> oldVsNewTableName) throws SQLException {
      if (addedFK.getConstraints() == 1 || addedFK.getConstraints() == 2) {
         String masterTableName = addedFK.getMasterTableName();
         List refFKs = getReferringFKDefs(masterTableName);
         if (!refFKs.contains(addedFK)) {
            refFKs.add(addedFK);
         }

         String dropTriggerSQL = this.mssqlGen.getSQLForDeleteTrigger(this.mssqlGen.getTriggerName(masterTableName));
         out.log(Level.FINE, "Drop trigger SQL is : {0}", dropTriggerSQL);
         this.execute(stmt, dropTriggerSQL);
         String createTriggerSQL = this.mssqlGen.getSQLForCreateTrigger(masterTableName, refFKs, oldVsNewTableName);
         out.log(Level.FINE, "Create trigger SQL constructed is : {0}", createTriggerSQL);
         this.execute(stmt, createTriggerSQL);
      }
   }

   private void reCreateTrigger(Statement stmt, String oldTableName, String newTableName) throws SQLException, MetaDataException {
      TableDefinition td = MetaDataUtil.getTableDefinitionByName(oldTableName);
      if (td == null && oldTableName.startsWith("__")) {
         td = MetaDataUtil.getTableDefinitionByName(oldTableName.substring(2, oldTableName.length()));
      }

      List<ForeignKeyDefinition> fks = td.getForeignKeyList();
      if (fks != null) {
         Map<String, String> oldVsNewTableName = new HashMap<>();
         oldVsNewTableName.put(td.getTableName(), newTableName);
         this.createTriggers(stmt, fks, oldVsNewTableName);
      }

      List refFKs = getReferringFKDefs(td.getTableName());
      if (!refFKs.isEmpty()) {
         String dropTriggerSQL = this.mssqlGen.getSQLForDeleteTrigger(this.mssqlGen.getTriggerName(oldTableName));
         out.log(Level.FINE, "Drop trigger SQL is : {0}", dropTriggerSQL);
         this.execute(stmt, dropTriggerSQL);
         String createTriggerSQL = this.mssqlGen.getSQLForCreateTrigger(newTableName, refFKs);
         out.log(Level.FINE, "Create trigger SQL constructed is : {0}", createTriggerSQL);
         this.execute(stmt, createTriggerSQL);
      }
   }

   public void createTriggers(Statement stmt, List<ForeignKeyDefinition> addedFKs, Map<String, String> oldVsNewTableName) throws SQLException {
      for (ForeignKeyDefinition addedFK : addedFKs) {
         this.createTrigger(stmt, addedFK, oldVsNewTableName);
      }
   }

   @Override
   public void setValue(PreparedStatement ps, int columnIndex, int sqlType, Object value) throws SQLException {
      if (value == null) {
         ps.setObject(columnIndex, null, sqlType);
      } else if (sqlType == 2004 && value != null) {
         if (value instanceof InputStream) {
            try {
               InputStream stream = (InputStream)value;
               ps.setBinaryStream(columnIndex, stream, stream.available());
            } catch (IOException var6) {
               throw new SQLException(var6.getMessage());
            }
         } else if (value instanceof String) {
            ps.setBytes(columnIndex, ((String)value).getBytes());
         } else {
            ps.setBytes(columnIndex, (byte[])value);
         }
      } else if (sqlType == 92 && value != null) {
         if (value instanceof Time || value instanceof String) {
            value = "1900-01-01 " + value;
         }

         ps.setObject(columnIndex, value);
      } else {
         super.setValue(ps, columnIndex, sqlType, value);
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
         this.execute(stmt, "CREATE DATABASE " + dbName);
      } finally {
         stmt.close();
      }
   }

   @Override
   public String getDefaultDB(Connection connection) throws SQLException {
      String url = connection.getMetaData().getURL();
      String defaultDBName;
      if (url.toUpperCase(Locale.ENGLISH).contains("DATABASENAME")) {
         int index = url.toUpperCase(Locale.ENGLISH).indexOf("DATABASENAME");
         String dbName = url.substring(index + 13, url.length());
         defaultDBName = dbName.indexOf(";") != -1 ? dbName.substring(0, dbName.indexOf(";")) : dbName;
      } else {
         Map map = this.splitConnectionURL(url);
         defaultDBName = (String)map.get("DBName");
      }

      return defaultDBName;
   }

   @Override
   public String getDBName(Connection connection) throws SQLException {
      return connection.getCatalog();
   }

   @Override
   protected int getBatchFailureIndex(BatchUpdateException bue) {
      int[] updateCounts = bue.getUpdateCounts();
      return updateCounts != null ? updateCounts.length : -1;
   }

   public boolean isEncryptionSupported() {
      return supportsEncryption;
   }

   public boolean isFilteredUniqueIndexSupported() {
      return this.supportFilteredUniqueIndex;
   }

   public boolean isTextDataTypeDeprecated() {
      return isTextDataTypeDeprecated;
   }

   @Override
   public void prepareDatabase(Connection conn) throws DataBaseException {
      this.prepareDatabase(conn, true);
   }

   public void prepareDatabase(Connection conn, boolean createKey) throws DataBaseException {
      Statement stmt = null;

      try {
         boolean versionGrt2000 = true;
         DatabaseMetaData metaData = conn.getMetaData();
         int version = metaData.getDatabaseMajorVersion();
         this.supportFilteredUniqueIndex = version > 9;

         try {
            Properties sqlModifierProperties = new Properties();
            sqlModifierProperties.put("dbVersion", new Integer(version));
            this.getSQLModifier().initialize(sqlModifierProperties);
            if (version >= 11 && AppResources.USE_OFFSETANDFETCH_FOR_RANGE) {
               ((MssqlSQLGenerator)this.sqlGen).setSupportForOffsetAndFetch(true);
            }
         } catch (Exception var79) {
            out.log(Level.SEVERE, "Issue occurred while initializing sqlModifier version", (Throwable)var79);
         }

         if (this.supportFilteredUniqueIndex) {
            ((MssqlSQLGenerator)this.sqlGen).setSupportFilteredUniqueIndex(true);
         }

         versionGrt2000 = version > 8;
         if (versionGrt2000) {
            supportsEncryption = versionGrt2000;
            isTextDataTypeDeprecated = versionGrt2000;
            ((MssqlSQLGenerator)this.sqlGen).deprecateTextDataType();
            ((MssqlSQLGenerator)this.sqlGen).setSupportsEncryption(supportsEncryption);
         }

         if (supportsEncryption) {
            stmt = conn.createStatement();
            boolean created = this.createMasterKey(stmt, createKey);
            this.createCertificate(stmt, createKey);
            this.createSymmetricKey(stmt, createKey);
            if (created) {
               out.log(Level.INFO, "Master Key Created");

               try {
                  this.executeAndcheck(stmt, this.mssqlGen.getSQLForOpenSymmetricKey());
               } catch (SQLException var78) {
                  throw new DataBaseException(1011, var78);
               }

               this.testMasterKey(stmt);
            } else {
               try {
                  out.log(Level.INFO, "Master Key is already Created");
                  this.executeAndcheck(stmt, this.mssqlGen.getSQLForOpenSymmetricKey());
                  this.testMasterKey(stmt);
               } catch (SQLException var77) {
                  out.log(Level.INFO, "Master Key is already created but not associated to Service Master Key");

                  try {
                     this.executeAndcheck(stmt, this.mssqlGen.getSQLForOpenMasterKey());
                  } catch (SQLException var76) {
                     throw new DataBaseException(1004, var76);
                  }

                  try {
                     this.executeAndcheck(stmt, this.mssqlGen.getSQLToAssociateMKWithSMK());
                  } catch (SQLException var75) {
                     throw new DataBaseException(1005, var75);
                  }

                  try {
                     this.executeAndcheck(stmt, this.mssqlGen.getSQLForOpenSymmetricKey());
                  } catch (SQLException var74) {
                     throw new DataBaseException(1011, var74);
                  }

                  this.testMasterKey(stmt);
               }
            }
         }
      } catch (SQLException var84) {
         out.log(Level.SEVERE, "Error during database preparation", (Throwable)var84);
         throw new DataBaseException(var84);
      } finally {
         if (stmt != null) {
            try {
               stmt.close();
            } catch (SQLException var70) {
               throw new DataBaseException(1017, var70);
            }
         }
      }

      String sql = this.mssqlGen.getSQLToRetrieveConnectionDetails();

      try (
         Statement statement = conn.createStatement();
         ResultSet rs = statement.executeQuery(sql);
      ) {
         if (rs.next()) {
            out.log(Level.INFO, "Connection Auth Scheme:: {0}", rs.getString("auth_scheme"));
         } else {
            out.log(Level.INFO, "No connection related information is present.");
         }
      } catch (SQLException var83) {
         out.log(Level.WARNING, var83.getMessage(), (Throwable)var83);
      }
   }

   private void testMasterKey(Statement stmt) throws SQLException, DataBaseException {
      ResultSet rs = null;

      try {
         if (!stmt.executeQuery(this.mssqlGen.getSelectSQLForOpenSymmetricKey()).next()) {
            throw new DataBaseException(1011, "Opening of symmetric key failed");
         }

         rs = stmt.executeQuery(this.mssqlGen.getSelectSQLForEncryptDecrytData());
         if (!rs.next() || !rs.getBoolean(1)) {
            throw new SQLException("data is not encrypted or decrypted properly");
         }

         this.executeAndcheck(stmt, this.mssqlGen.getSQLForCloseSymmetricKey());
      } catch (SQLException var7) {
         throw var7;
      } finally {
         if (rs != null) {
            rs.close();
         }
      }
   }

   private boolean createMasterKey(Statement stmt, boolean createKey) throws SQLException, DataBaseException {
      ResultSet rs = null;

      boolean e;
      try {
         rs = stmt.executeQuery(this.mssqlGen.getSelectSQLForDefaultSymmetricKeys());
         boolean isAlreadyCreated = rs.next();
         if (isAlreadyCreated || !createKey) {
            if (!isAlreadyCreated && !createKey) {
               throw new DataBaseException(1002, "Master key has not been created!!");
            }

            return false;
         }

         try {
            out.log(Level.INFO, "Going to create the master key");
            this.executeAndcheck(stmt, this.mssqlGen.getSQLForCreateMasterKey());
            e = true;
         } catch (SQLException var9) {
            throw new DataBaseException(1003, var9);
         }
      } finally {
         if (rs != null) {
            rs.close();
         }
      }

      return e;
   }

   private void createSymmetricKey(Statement stmt, boolean createKey) throws SQLException, DataBaseException {
      ResultSet rs = null;

      try {
         rs = stmt.executeQuery(this.mssqlGen.getSelectSQLForSymmetricKey());
         boolean isAlreadyCreated = rs.next();
         if (!isAlreadyCreated && createKey) {
            try {
               this.executeAndcheck(stmt, this.mssqlGen.getSQLForCreateSymmetricKey(true));
            } catch (SQLException var12) {
               throw new DataBaseException(1010, var12);
            }
         } else if (!isAlreadyCreated && !createKey) {
            throw new DataBaseException(1009, "Symmetric key has not been created!!");
         }
      } catch (SQLException var13) {
         try {
            this.executeAndcheck(stmt, this.mssqlGen.getSQLForCreateSymmetricKey(false));
         } catch (SQLException var11) {
            throw new DataBaseException(1010, var11);
         }
      } finally {
         if (rs != null) {
            rs.close();
         }
      }
   }

   private void createCertificate(Statement stmt, boolean createCertificate) throws SQLException, DataBaseException {
      ResultSet rs = null;

      try {
         rs = stmt.executeQuery(this.mssqlGen.getSelectSQLForCertificate());
         boolean isAlreadyCreated = rs.next();
         if (!isAlreadyCreated && createCertificate) {
            try {
               this.executeAndcheck(stmt, this.mssqlGen.getSQLForCreateCertificate(this.getTimeForExpiry(stmt)));
            } catch (SQLException var9) {
               throw new DataBaseException(1007, var9);
            }
         } else if (!isAlreadyCreated && !createCertificate) {
            throw new DataBaseException(1006, "Certificate has not been created!!");
         }
      } finally {
         if (rs != null) {
            rs.close();
         }
      }
   }

   private Date getTimeForExpiry(Statement stmt) throws SQLException, DataBaseException {
      Object var5;
      try (ResultSet rs = stmt.executeQuery("select DATEADD(year, 10, GETDATE()) as datetime;")) {
         if (!rs.next()) {
            throw new DataBaseException(1007, "Unable to get the expiry time for certificate");
         }

         Date date = rs.getDate(1);
         var5 = date;
      }

      return (Date)var5;
   }

   @Override
   public void handlePreExecute(Connection conn, List<String> tableNames, List<String> columnNames) throws Exception {
      out.log(Level.FINE, "PreExecute called for tables {0} and columns {1}", new Object[]{tableNames, columnNames});
      if (supportsEncryption && columnNames != null && columnNames.size() > 0) {
         Statement stmt = null;

         try {
            stmt = conn.createStatement();
            this.executeAndcheck(stmt, this.mssqlGen.getSQLForOpenSymmetricKey());
         } finally {
            if (stmt != null) {
               stmt.close();
            }
         }
      }
   }

   @Override
   public void handlePostExecute(Connection conn, List<String> tableNames, List<String> columnNames) throws Exception {
      out.log(Level.FINE, "PostExecute called for tables {0} and columns {1}", new Object[]{tableNames, columnNames});
      if (supportsEncryption && columnNames != null && columnNames.size() > 0) {
         Statement stmt = null;

         try {
            stmt = conn.createStatement();
            this.executeAndcheck(stmt, this.mssqlGen.getSQLForCloseSymmetricKey());
         } finally {
            if (stmt != null) {
               stmt.close();
            }
         }
      }
   }

   @Override
   public Map splitConnectionURL(String databaseURL) {
      Map mapProperties = this.getURLProps(databaseURL);
      Properties props = new Properties();
      StringTokenizer stk = new StringTokenizer(databaseURL, "//", false);
      stk.nextToken();
      String tok = stk.nextToken();
      stk = new StringTokenizer(tok, ";", false);
      tok = stk.nextToken();
      String hostName = null;
      String portStr = "1433";
      if (tok.indexOf(":") < 0) {
         hostName = tok;
      } else {
         StringTokenizer stk1 = new StringTokenizer(tok, ":", false);
         hostName = stk1.nextToken();
         portStr = stk1.nextToken();
      }

      int port = 1433;

      try {
         port = Integer.parseInt(portStr);
      } catch (Exception var11) {
         var11.printStackTrace();
         System.out.println("Exception occured while finding the port, hence taking the default port 1433.");
      }

      while (stk.hasMoreTokens()) {
         String[] s = stk.nextToken().split("=");
         String value = s.length == 2 ? s[1] : "";
         props.setProperty(s[0], value);
      }

      props.setProperty("Server", hostName);
      props.setProperty("Port", port + "");
      if (databaseURL.startsWith("jdbc:jtds:sqlserver")) {
         String urlWithoutProps = (String)mapProperties.get("urlWithoutProps");
         String[] s = urlWithoutProps.split("/");
         props.put("DBName", s[s.length - 1]);
      }

      if (props.containsKey("databaseName")) {
         props.put("DBName", props.getProperty("databaseName"));
      } else if (props.containsKey("DatabaseName")) {
         props.put("DBName", props.getProperty("DatabaseName"));
      }

      mapProperties.put("properties", props);
      mapProperties.putAll(props);
      return mapProperties;
   }

   @Override
   protected String getDelimiterForURLProps() {
      return ";";
   }

   @Override
   protected String getInitCharForURLProps() {
      return this.getDelimiterForURLProps();
   }

   @Override
   public boolean validateVersion(Connection c) {
      try {
         String collation_string = null;
         boolean isCS = true;
         Statement s = null;
         ResultSet rs = null;

         try {
            s = c.createStatement();
            rs = s.executeQuery("SELECT convert(varchar(MAX),DATABASEPROPERTYEX('" + this.getDBName(c) + "', 'Collation')) AS 'Database Level Collation'");

            while (rs.next()) {
               collation_string = rs.getString(1);
            }

            rs.close();
            if (collation_string == null || collation_string.equals("")) {
               rs = s.executeQuery("SELECT convert(varchar(MAX),SERVERPROPERTY('Collation')) AS 'Server Level Collation'");

               while (rs.next()) {
                  collation_string = rs.getString(1);
               }

               rs.close();
            }
         } finally {
            if (s != null) {
               s.close();
            }
         }

         isCS = collation_string.indexOf("_CS_") >= 0;
         ((MssqlSQLGenerator)this.sqlGen).setCollation(collation_string);
         String toggle_collation_string = this.getToggleCollation(c, collation_string);
         ((MssqlSQLGenerator)this.sqlGen).setToggleCollation(toggle_collation_string);
         return super.validateVersion(c);
      } catch (Exception var10) {
         var10.printStackTrace();
         return false;
      }
   }

   private String getToggleCollation(Connection conn, String collationStr) throws SQLException {
      out.log(Level.INFO, "Incoming collation string is {0}", collationStr);
      String toggle_collation_string = collationStr;
      ResultSet rs = null;
      PreparedStatement pstmt = null;

      try {
         String collationSQL = "select * from ::fn_helpcollations() where name = ?";
         pstmt = conn.prepareStatement(collationSQL);
         pstmt.setString(1, collationStr);
         rs = pstmt.executeQuery();
         if (rs.next()) {
            String description = rs.getString(2);
            String[] splitDes = description.split(",");
            String caseSensitivity = splitDes[1].trim();
            boolean isCaseInSensitiveCollation = caseSensitivity.equalsIgnoreCase("case-insensitive");
            ((MssqlSQLGenerator)this.sqlGen).setIsDBCaseSensitive(!isCaseInSensitiveCollation);
            if (isCaseInSensitiveCollation) {
               collationStr = collationStr.replaceAll("_CI_", "_CS_");
               collationStr = collationStr.replaceAll("_A(I|S)", "\\_A%");
            } else {
               boolean isBinaryCollation = collationStr.indexOf("_BIN") > 0;
               if (isBinaryCollation) {
                  collationStr = collationStr.replaceAll("_BIN[2]*", "\\_CI\\_%");
               } else {
                  collationStr = collationStr.replaceAll("_CS_", "_CI_");
                  collationStr = collationStr.replaceAll("_A(I|S)", "\\_A%");
               }
            }
         }

         out.log(Level.INFO, "Collation String constructed is {0}", collationStr);
         rs.close();
         pstmt.close();
         String collationNameSQL = "select name from ::fn_helpcollations() where name like ?";
         pstmt = conn.prepareStatement(collationNameSQL);
         pstmt.setString(1, collationStr);
         rs = pstmt.executeQuery();
         if (rs.next()) {
            toggle_collation_string = rs.getString(1);
         } else {
            out.log(Level.WARNING, "Could not find the toggling collation for {0}", collationStr);
         }
      } catch (Exception var15) {
         out.log(Level.WARNING, "Exception while finding the toggle collation string for collation {0}", collationStr);
         var15.printStackTrace();
      } finally {
         if (rs != null) {
            rs.close();
         }

         if (pstmt != null) {
            pstmt.close();
         }
      }

      out.log(Level.INFO, "The Toggle collation string is {0}", toggle_collation_string);
      return toggle_collation_string;
   }

   private void postAlterTable(Connection con, Statement statement, AlterTableQuery atq) throws SQLException, MetaDataException, QueryConstructionException {
      TableDefinition tDef = null;

      try {
         tDef = MetaDataUtil.getTableDefinitionByName(atq.getTableName());
      } catch (MetaDataException var15) {
         SQLException sqe = new SQLException(var15.getMessage());
         sqe.initCause(var15);
         throw sqe;
      }

      List<UniqueKeyDefinition> ukDefs = new ArrayList<>();
      Map<String, String> oldColNameVsNewColName = new HashMap<>();

      for (AlterOperation alterOper : atq.getAlterOperations()) {
         Object alterObject = alterOper.getAlterObject();
         int operation = alterOper.getOperationType();
         if ((operation == 6 || operation == 14) && !alterOper.isDisableTriggerCreation()) {
            ForeignKeyDefinition fkDefn = (ForeignKeyDefinition)alterObject;
            this.createTrigger(statement, fkDefn, null);
         } else if (operation == 4) {
            UniqueKeyDefinition ukDef = (UniqueKeyDefinition)alterOper.getAlterObject();
            if (this.mssqlGen.isTriggerForUK(alterOper, atq)) {
               ukDefs.add(ukDef);
            } else if (this.supportFilteredUniqueIndex && ((MssqlSQLGenerator)this.sqlGen).isAddColumnAndAddUK(alterOper, atq)) {
               String sql = ((MssqlSQLGenerator)this.sqlGen).getSQLForCreateUniqueIndex(atq, alterOper, tDef, ukDef);
               this.execute(statement, sql);
            }
         } else if (operation == 1) {
            ColumnDefinition colDef = (ColumnDefinition)alterOper.getAlterObject();
            if (colDef.getUniqueValueGeneration() != null && alterOper.fillUVHValues()) {
               ColumnDefinition newCol = new ColumnDefinition();
               newCol.setColumnName("_" + colDef.getColumnName() + "_");
               newCol.setTableName(atq.getTableName());
               newCol.setNullable(colDef.isNullable());
               newCol.setDataType(colDef.getDataType());
               this.executeAndcheck(statement, this.mssqlGen.getSQLForAddUVHColumn(newCol));
               this.executeAndcheck(statement, this.mssqlGen.getSQLForUpdateColumn(atq.getTableName(), colDef.getColumnName(), newCol.getColumnName()));
               AlterTableQuery aq = new AlterTableQueryImpl(atq.getTableName());
               aq.removeColumn(newCol.getColumnName());
               String dropQuery = this.mssqlGen.getSQLForAlterTable(aq);
               this.executeAndcheck(statement, dropQuery);
            }
         } else if (operation == 2) {
            TableDefinition td = MetaDataUtil.getTableDefinitionByName(atq.getTableName());
            ColumnDefinition colDef = (ColumnDefinition)alterOper.getAlterObject();
            if (!this.supportFilteredUniqueIndex && td.getUniqueKeys() != null) {
               for (UniqueKeyDefinition uk : td.getUniqueKeys()) {
                  if (uk.getColumns().contains(colDef.getColumnName()) && colDef.isNullable() && uk.getColumns().size() == 1) {
                     ukDefs.add(uk);
                  }
               }
            }
         } else if (this.supportFilteredUniqueIndex && operation == 12) {
            String oldColumnName = ((String[])alterObject)[0];
            String newColumnName = ((String[])alterObject)[1];
            TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(atq.getTableName());
            this.checkForColumnExistsInUKForColumnRename(oldColumnName, tableDefinition, ukDefs);
            oldColNameVsNewColName.put(oldColumnName, newColumnName);
         } else if (operation == 13) {
            String newTableName = (String)alterOper.getAlterObject();
            this.reCreateTrigger(statement, atq.getTableName(), newTableName);
         }
      }

      if (0 != ukDefs.size()) {
         if (this.supportFilteredUniqueIndex) {
            this.createUniqueIndex(statement, tDef, ukDefs, Collections.emptyList(), oldColNameVsNewColName);
         } else {
            this.mssql2005Adapter.createTriggersForUK(statement, tDef, ukDefs, false);
         }
      }
   }

   private void preAlterTable(Connection con, Statement statement, AlterTableQuery atq) throws Exception {
      String tableName = atq.getTableName();
      List<UniqueKeyDefinition> ukDefs = new ArrayList<>();
      List<String> modEncryptedColQueries = new ArrayList<>();
      TableDefinition tDef = null;

      try {
         tDef = MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (MetaDataException var20) {
         SQLException sqle = new SQLException(var20.getMessage());
         sqle.initCause(var20);
         throw sqle;
      }

      List<AlterOperation> alterOperations = atq.getAlterOperations();
      int aoSize = atq.getAlterOperations().size();

      for (int i = 0; i < aoSize; i++) {
         AlterOperation ao = alterOperations.get(i);
         AlterOperation alterOper = ao;
         if (atq.isRevert()) {
            alterOper = this.mssqlGen.getAlterOperationForRevert(ao);
         }

         Object alterObject = alterOper.getAlterObject();
         int operation = alterOper.getOperationType();
         String colName = null;
         if (operation != 3 && operation != 2) {
            if (this.supportFilteredUniqueIndex && operation == 12) {
               String oldColumnName = ((String[])alterObject)[0];
               this.checkForColumnExistsInUKForColumnRename(oldColumnName, tDef, ukDefs);
            } else if (operation != 7 && operation != 14) {
               if (operation == 5 && this.mssqlGen.isTriggerForUK(alterOper, atq)) {
                  ukDefs.add(tDef.getUniqueKeyDefinitionByName((String)alterOper.getAlterObject()));
               }
            } else {
               String fkName;
               if (operation == 7) {
                  fkName = (String)alterObject;
               } else {
                  fkName = ((ForeignKeyDefinition)alterObject).getName();
               }

               ForeignKeyDefinition removedFKDefn = null;

               try {
                  removedFKDefn = MetaDataUtil.getTableDefinitionByName(tableName).getForeignKeyDefinitionByName(fkName);
                  List<String> indexNames = this.getAllIndexNamesInTable(tableName, con);
                  out.log(Level.INFO, "indexNames :: {0} for the table :: [{1}]", new Object[]{indexNames, tableName});
                  String fkIdxName = this.mssqlGen.getIndexName(removedFKDefn.getName());
                  if (!indexNames.contains(fkIdxName)) {
                     ao.handleIndexForFK = false;
                  }
               } catch (MetaDataException var21) {
                  SQLException sqle = new SQLException(var21.getMessage());
                  sqle.initCause(var21);
                  throw sqle;
               }

               this.dropTrigger(statement, removedFKDefn);
            }
         } else {
            if (operation == 3) {
               colName = (String)alterObject;
            } else {
               ColumnDefinition colDef = (ColumnDefinition)alterObject;
               colName = colDef.getColumnName();
            }

            String defConstraintName = this.getDefValConstraintName(tableName, colName, statement);
            ao.setDefaultValueConstraintName(defConstraintName);
         }

         if (this.mssqlGen.isEncrptedModifyColumn(ao) && !this.mssqlGen.isNewDataTypeBinary(ao)) {
            if (this.getTotalRowCount(con, tableName) > 0L) {
               this.handleEncryptedModifyColumn(modEncryptedColQueries, ao, i);
            } else {
               ColumnDefinition colDef = (ColumnDefinition)ao.getAlterObject();
               AlterTableQuery dropAndAddColQuery = new AlterTableQueryImpl(tableName);
               dropAndAddColQuery.removeColumn(colDef.getColumnName());
               dropAndAddColQuery.getAlterOperations().get(0).setDefaultValueConstraintName(ao.getDefaultValueConstraintName());
               dropAndAddColQuery.addColumn(colDef);
               modEncryptedColQueries.add(this.mssqlGen.getSQLForAlterTable(dropAndAddColQuery));
            }
         } else if (this.mssqlGen.isNewDataTypeBinary(ao)) {
            ColumnDefinition colDef = (ColumnDefinition)ao.getAlterObject();
            ColumnDefinition sourceColumnDefn = tDef.getColumnDefinitionByName(colDef.getColumnName());
            if (!sourceColumnDefn.getDataType().equals("BLOB")
               && !sourceColumnDefn.getDataType().equals("SBLOB")
               && (
                  sourceColumnDefn.getDataType().equals("CHAR")
                     || sourceColumnDefn.getDataType().equals("SCHAR")
                     || sourceColumnDefn.getDataType().equals("NCHAR")
               )) {
               this.handleBinaryModifyColumn(con, colDef);
            }
         }
      }

      if (0 != ukDefs.size()) {
         if (this.supportFilteredUniqueIndex) {
            this.dropUniqueIndexForUK(statement, tDef, ukDefs);
         } else {
            this.mssql2005Adapter.dropTriggerForUK(statement, tDef, ukDefs);
         }
      }

      for (String query : modEncryptedColQueries) {
         out.log(Level.INFO, "Going to execute {0}", query);
         this.executeAndcheck(statement, query);
      }
   }

   private void checkForColumnExistsInUKForColumnRename(String columnName, TableDefinition tableDefinition, List<UniqueKeyDefinition> uniqueKeyDefinitions) {
      ColumnDefinition colDef = tableDefinition.getColumnDefinitionByName(columnName);
      if (colDef.isNullable() && tableDefinition.getUniqueKeys() != null) {
         for (UniqueKeyDefinition ukd : tableDefinition.getUniqueKeys()) {
            if (ukd.getColumns().contains(columnName)) {
               uniqueKeyDefinitions.add(ukd);
            }
         }
      }
   }

   private void handleEncryptedModifyColumn(List<String> queries, AlterOperation modifyOperation, int index) throws QueryConstructionException {
      try {
         String tableName = modifyOperation.getTableName();
         ColumnDefinition modColDef = (ColumnDefinition)modifyOperation.getAlterObject();
         modColDef = (ColumnDefinition)modColDef.clone();
         String oldColName = modColDef.getColumnName();
         String newColName = "MOD__" + index;
         modColDef.setColumnName(newColName);
         modColDef.setNullable(true);
         modColDef.setUnique(false);
         AlterTableQueryImpl aq = new AlterTableQueryImpl(tableName);
         aq.addColumn(modColDef);
         queries.add(this.sqlGen.getSQLForAlterTable(aq));
         queries.add(this.mssqlGen.getSQLForOpenSymmetricKey());
         ColumnDefinition oldColDef = this.mssqlGen.getColumnIgnoreException(tableName, oldColName);
         queries.add(this.mssqlGen.getSQLForColumnValueCopy(oldColDef, modColDef));
         queries.add(this.mssqlGen.getSQLForCloseSymmetricKey());
         aq = new AlterTableQueryImpl(tableName);
         aq.removeColumn(oldColName);
         aq.getAlterOperations().get(0).setDefaultValueConstraintName(modifyOperation.getDefaultValueConstraintName());
         queries.add(this.sqlGen.getSQLForAlterTable(aq));
         aq = new AlterTableQueryImpl(tableName);
         aq.renameColumn(newColName, oldColName);
         queries.add(this.sqlGen.getSQLForAlterTable(aq));
      } catch (Exception var10) {
         throw new QueryConstructionException("MODIFY_COLUMN_ENCRYPT_EXCEPTION", var10);
      }
   }

   private void handleBinaryModifyColumn(Connection con, ColumnDefinition modColDef) throws QueryConstructionException {
      try (Statement stmt = con.createStatement()) {
         String tableName = modColDef.getTableName();
         TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(tableName);
         modColDef = (ColumnDefinition)modColDef.clone();
         String oldColName = modColDef.getColumnName();
         String newColName = "MOD_TEMP";
         modColDef.setColumnName(newColName);
         modColDef.setNullable(true);
         modColDef.setUnique(false);
         AlterTableQueryImpl aq = new AlterTableQueryImpl(tableName);
         aq.addColumn(modColDef);
         this.executeAndcheck(stmt, this.sqlGen.getSQLForAlterTable(aq));
         this.executeAndcheck(stmt, this.mssqlGen.getSQLForOpenSymmetricKey());
         this.updateColumnsWithBinaryValue(con, modColDef, tableDefinition.getColumnDefinitionByName(oldColName));
         this.executeAndcheck(stmt, this.mssqlGen.getSQLForCloseSymmetricKey());
         aq = new AlterTableQueryImpl(tableName);
         aq.removeColumn(oldColName);
         this.executeAndcheck(stmt, this.sqlGen.getSQLForAlterTable(aq));
         aq = new AlterTableQueryImpl(tableName);
         aq.renameColumn(newColName, oldColName);
         this.executeAndcheck(stmt, this.sqlGen.getSQLForAlterTable(aq));
      } catch (Exception var20) {
         throw new QueryConstructionException("MODIFY_BINARY_COLUMN_EXCEPTION", var20);
      }
   }

   void updateColumnsWithBinaryValue(Connection con, ColumnDefinition dstColDefn, ColumnDefinition srcColDefn) throws SQLException, DataAccessException, MetaDataException, QueryConstructionException, CloneNotSupportedException {
      String tableName = dstColDefn.getTableName();
      TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(tableName);
      String sColName = srcColDefn.getColumnName();
      List<String> pkColumns = tableDefinition.getPrimaryKey().getColumnList();
      SelectQuery query = new SelectQueryImpl(new Table(tableName));
      Column srcColumn = new Column(tableName, sColName);
      query.addSelectColumn(srcColumn);

      for (String pkColumn : pkColumns) {
         query.addSelectColumn(new Column(tableName, pkColumn));
      }

      QueryUtil.setDataType(query);
      String selectSQL = this.mssqlGen.getSQLForSelect(query);

      try (
         Statement stmt = con.createStatement();
         ResultSet rs = stmt.executeQuery(selectSQL);
         DataSet ds = new DataSet(new ResultSetAdapter(rs), query, RelationalAPI.getSelectColumns(query), stmt);
      ) {
         String updateSql = this.mssqlGen.getUpdateSQLForColumn(tableName, dstColDefn, pkColumns);

         try (PreparedStatement ps = con.prepareStatement(updateSql)) {
            while (ds.next()) {
               this.setValue(ps, 1, 2004, ds.getValue(1));

               for (int i = 2; i < pkColumns.size() + 2; i++) {
                  ColumnDefinition pkColumnDefn = tableDefinition.getColumnDefinitionByName(pkColumns.get(i - 2));
                  this.setValue(ps, i, pkColumnDefn.getSQLType(), ds.getValue(i));
               }

               ps.addBatch();
            }

            this.executeBatch(ps);
         }
      }
   }

   private List<String> getAllIndexNamesInTable(String tableName, Connection conn) throws SQLException {
      DatabaseMetaData meta = conn.getMetaData();
      List<String> indexNames = new ArrayList<>();
      ResultSet rs = null;

      try {
         rs = meta.getIndexInfo(null, null, tableName, false, true);

         while (rs.next()) {
            String indexName = rs.getString("INDEX_NAME");
            if (indexName != null) {
               indexNames.add(indexName);
            }
         }
      } finally {
         if (rs != null) {
            rs.close();
         }
      }

      return indexNames;
   }

   @Override
   public void alterTable(Connection connection, AlterTableQuery alterTableQuery) throws SQLException {
      try {
         int operationType = alterTableQuery.getAlterOperations().get(0).getOperationType();
         DCAdapter dcAdapter = null;
         if (operationType == 19 || operationType == 20 || operationType == 22 || operationType == 21) {
            dcAdapter = this.getDCAdapterForTable(alterTableQuery.getTableName());
            if (dcAdapter == null) {
               throw new MetaDataException("No dynamic column handler defined");
            }
         }

         this.validateAlterTableQuery(connection, alterTableQuery);
         switch (alterTableQuery.getAlterOperations().get(0).getOperationType()) {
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
               String alterSQL = null;
               boolean isCommitRequired = false;
               boolean isExecuted = false;
               alterTableQuery = this.mssqlGen.getModifiedATQ(alterTableQuery);
               Statement statement = null;

               try {
                  if (connection.getAutoCommit()) {
                     isCommitRequired = true;
                     connection.setAutoCommit(false);
                  }

                  statement = connection.createStatement();
                  this.preAlterTable(connection, statement, alterTableQuery);
                  alterSQL = this.mssqlGen.getSQLForAlterTable(alterTableQuery);

                  for (AlterOperation ao : alterTableQuery.getAlterOperations()) {
                     operationType = ao.getOperationType();
                     if (operationType == 8 || operationType == 7 || operationType == 17 || operationType == 14) {
                        String constraintNameMeta;
                        if (operationType == 8 || operationType == 7) {
                           constraintNameMeta = (String)ao.getAlterObject();
                        } else if (operationType == 14) {
                           constraintNameMeta = ((ForeignKeyDefinition)ao.getAlterObject()).getName();
                        } else {
                           constraintNameMeta = ((Object[])ao.getAlterObject())[0].toString();
                        }

                        if (constraintNameMeta.length() > 29) {
                           String constraintNameInDB = this.getConstraintNameFromDB(connection, ao);
                           out.log(
                              Level.INFO,
                              "Constraint name [{0}] is replaced to actual constraint name as created in DB [{1}]",
                              new Object[]{constraintNameMeta, constraintNameInDB}
                           );
                           alterSQL = alterSQL.replaceFirst(
                              this.mssqlGen.getConstraintName(constraintNameMeta), this.mssqlGen.getConstraintName(constraintNameInDB)
                           );
                        }
                     }
                  }

                  out.log(Level.FINE, "Alter query going to execute ::: [{0}]", alterSQL);
                  if (alterSQL != null && alterSQL.trim().length() > 0) {
                     this.executeAndcheck(statement, alterSQL);
                  }

                  this.postAlterTable(connection, statement, alterTableQuery);
                  if (isCommitRequired) {
                     connection.commit();
                     connection.setAutoCommit(true);
                  }

                  isExecuted = true;
               } catch (Exception var19) {
                  out.log(Level.SEVERE, "Problem while executing ALTER SQL in DB. \n" + var19.getMessage(), (Throwable)var19);
                  throw var19;
               } finally {
                  if (isCommitRequired && !isExecuted) {
                     connection.rollback();
                  }

                  if (statement != null) {
                     statement.close();
                  }
               }
         }
      } catch (MetaDataException var21) {
         throw new IllegalArgumentException(var21);
      } catch (Exception var22) {
         SQLException sqle = new SQLException(var22.getMessage());
         sqle.initCause(var22);
         throw sqle;
      }
   }

   private String getDefValConstraintName(String tableName, String columnName, Statement s) throws SQLException {
      String sql = this.mssqlGen.getSQLToFetchDefValConstraintName(tableName, columnName);
      String defConstraintName = null;
      ResultSet rs = null;

      try {
         out.log(Level.FINE, "alterTable :: Going to execute the SQL :: [{0}]", sql);
         rs = s.executeQuery(sql);

         while (rs.next()) {
            defConstraintName = rs.getString(2);
         }
      } finally {
         if (rs != null) {
            rs.close();
         }
      }

      return defConstraintName;
   }

   private String getConstraintNameFromDB(Connection connection, AlterOperation alterOperation) throws SQLException {
      int operation = alterOperation.getOperationType();
      String tableName = alterOperation.getTableName();
      PreparedStatement selectStatement = null;
      Statement statement = null;
      ResultSet rs = null;
      String constraintName = null;

      try {
         switch (operation) {
            case 7:
            case 14:
               String fkConsName = null;
               if (operation == 14) {
                  fkConsName = ((ForeignKeyDefinition)alterOperation.getAlterObject()).getName();
               } else {
                  fkConsName = (String)alterOperation.getAlterObject();
               }

               List<String> fkColumnList = null;

               try {
                  fkColumnList = MetaDataUtil.getForeignKeyDefinitionByName(fkConsName).getFkColumns();
               } catch (MetaDataException var18) {
                  throw new SQLException("Exception occured while fetching [" + fkConsName + "] FKColumns");
               }

               String sql = this.mssqlGen.getSQLForGetColIDFromSysObjectTable(tableName, fkColumnList);
               out.log(Level.INFO, "Going to execute :: {0}", sql);
               statement = connection.createStatement();
               rs = statement.executeQuery(sql);
               Map<String, Integer> columnVsColId = new HashMap<>();

               while (rs.next()) {
                  String columnName = rs.getString("name");
                  int colId = rs.getInt("colid");
                  columnVsColId.put(columnName, colId);
               }

               this.safeClose(rs);
               sql = this.mssqlGen.getSQLForGetConstraintName(alterOperation);
               selectStatement = connection.prepareStatement(sql);

               for (int index = 1; index <= fkColumnList.size(); index++) {
                  String columnName = fkColumnList.get(index - 1);
                  selectStatement.setInt(index, columnVsColId.get(columnName));
               }

               rs = selectStatement.executeQuery();

               while (rs.next()) {
                  constraintName = rs.getString(1);
               }

               out.log(Level.INFO, "Returning constraint name :: {0}", constraintName);
               return constraintName;
            case 8:
            case 17:
               String sql = this.mssqlGen.getSQLForGetConstraintName(alterOperation);
               selectStatement = connection.prepareStatement(sql);
               selectStatement.setString(1, tableName);
               rs = selectStatement.executeQuery();

               while (rs.next()) {
                  constraintName = rs.getString(1);
               }

               out.log(Level.INFO, "Returning constraint name :: {0}", constraintName);
               return constraintName;
            default:
               throw new SQLException("Unnown Operation[" + operation + "] specified to get original constraint name");
         }
      } finally {
         this.safeClose(rs);
         this.safeClose(selectStatement);
         this.safeClose(statement);
      }
   }

   @Override
   public boolean abortBackup() throws Exception {
      throw new RuntimeException("Abort Backup has to be implemented db specifically");
   }

   public int restoreDB(RestoreDBParams rdbp) throws Exception {
      throw new RuntimeException("Restore DB has to be implemented db specifically");
   }

   @Override
   public int fileBackup(String backupDir, String backupFileName, List<String> directoriesToBeArchived, String versionHandlerName, Properties prefProps) throws Exception {
      throw new RuntimeException("BackUp dir has to be implemented db specifically");
   }

   @Override
   protected String getErrorCodeTableName() {
      return "MsSQLErrorCode";
   }

   @Override
   protected boolean isMigrateSCHARRequired(ColumnDefinition colDef) {
      return colDef.getMaxLength() <= 4000;
   }

   @Override
   public boolean isColumnModified(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, List<String> changedAttributes) {
      if (changedAttributes.contains("data-type")
         && this.mssqlGen.isCharTreatedAsNChar()
         && (
            oldColumnDefinition.getDataType().equals("CHAR") && newColumnDefinition.getDataType().equals("NCHAR")
               || oldColumnDefinition.getDataType().equals("NCHAR") && newColumnDefinition.getDataType().equals("CHAR")
         )) {
         out.log(Level.INFO, "CHAR/NCHAR to NCHAR/CHAR data-type change is skipped.");
         changedAttributes.remove("data-type");
      }

      return changedAttributes.contains("data-type") ? true : super.isColumnModified(oldColumnDefinition, newColumnDefinition, changedAttributes);
   }

   @Override
   public String getTableName(String schemaString) {
      String retStr = super.getTableName(schemaString);
      if (schemaString != null) {
         retStr = retStr.replace('[', ' ').replace(']', ' ').trim();
      }

      return retStr;
   }

   @Override
   public boolean isTableNotFoundException(SQLException sqle) {
      return sqle.getErrorCode() == 208 && "S0002".equals(sqle.getSQLState());
   }

   @Override
   public BulkInsertObject createBulkInsertObject(BulkLoad bulk) throws IOException, SQLException, QueryConstructionException, MetaDataException {
      BulkInsertObject bio = new BulkInsertObject();
      if (MetaDataUtil.getTableDefinitionByName(bulk.getTableName()) != null) {
         super.loadColumnDetails(bulk, bio, null);
      } else {
         super.loadColumnDetailsFromDB(bulk, bio, bulk.getConnection().getMetaData());
      }

      String sql = BulkLoadStatementGenerator.getBulkSQL(bulk, bio, this.getSQLGenerator());
      PreparedStatement ps = bulk.getConnection().prepareStatement(sql);
      bio.setBulkObject(ps);
      bio.setSQL(sql);
      return bio;
   }

   @Override
   public void closeBulkInsertObject(BulkLoad bulk) throws SQLException, IOException {
      if (!bulk.timerHaltInvoked && bulk.counter > 0L) {
         ((PreparedStatement)bulk.getBulkInsertObject().getBulkObject()).executeBatch();
         bulk.counter = 0L;
      }

      ((PreparedStatement)bulk.getBulkInsertObject().getBulkObject()).close();
      this.postExecuteHandle(bulk);
   }

   @Override
   public void addBatch(Object[] rowLvlByteValues, BulkLoad bulk) throws IOException, SQLException {
      if (bulk.counter == 1L) {
         this.preExecuteHandle(bulk);
      }

      int sqlType = 0;

      try {
         int skipCount = 0;

         for (int index = 1; index <= rowLvlByteValues.length; index++) {
            String colDataType = bulk.getBulkInsertObject().getColTypeNames().get(index - 1);
            if (DataTypeUtil.isUDT(colDataType) && !DataTypeManager.getDataTypeDefinition(colDataType).getMeta().processInput()) {
               skipCount++;
            } else {
               Object objArrValue = rowLvlByteValues[index - 1];
               if (DataTypeUtil.isUDT(colDataType)) {
                  DataTypeDefinition dataDef = DataTypeManager.getDataTypeDefinition(colDataType);
                  if (dataDef.getDTAdapter("mssql") == null) {
                     throw new IllegalArgumentException("DTAdapter not defined for type :: " + colDataType);
                  }

                  sqlType = dataDef.getDTAdapter("mssql").getJavaSQLType();
               } else {
                  sqlType = bulk.getBulkInsertObject().getColTypes().get(index - 1);
               }

               this.setValue((PreparedStatement)bulk.getBulkInsertObject().getBulkObject(), index - skipCount, sqlType, objArrValue);
            }
         }

         ((PreparedStatement)bulk.getBulkInsertObject().getBulkObject()).addBatch();
         if (bulk.counter >= bulk.psBatchSize) {
            ((PreparedStatement)bulk.getBulkInsertObject().getBulkObject()).executeBatch();
            bulk.counter = 0L;
         }
      } catch (SQLException var9) {
         var9.printStackTrace();
         throw var9;
      } catch (Exception var10) {
         var10.printStackTrace();
         bulk.getBulkInsertObject().setError(var10);
      }
   }

   @Override
   public void execBulk(BulkLoad bulk) throws SQLException, IOException {
      bulk.getBulkInsertObject().setIsReadyToWrite(Boolean.TRUE);
   }

   private void preExecuteHandle(BulkLoad bulk) throws SQLException {
      List<String> tableNames = new ArrayList<>();
      tableNames.add(bulk.getTableName());

      try {
         this.handlePreExecute(bulk.getConnection(), tableNames, bulk.getBulkInsertObject().getColNames());
         bulk.setCloseKey(Boolean.TRUE);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   private void postExecuteHandle(BulkLoad bulk) throws SQLException {
      if (bulk.canCloseKey()) {
         List<String> tableNames = new ArrayList<>();
         tableNames.add(bulk.getTableName());

         try {
            this.handlePostExecute(bulk.getConnection(), tableNames, bulk.getBulkInsertObject().getColNames());
         } catch (Exception var4) {
            var4.printStackTrace();
         }

         out.log(Level.INFO, "Bulk Load Operation Completed!!!");
      }
   }

   @Override
   protected String getBackupHandlerClassName() {
      return MssqlBackupHandler.class.getName();
   }

   @Override
   protected String getRestoreHandlerClassName() {
      return MssqlRestoreHandler.class.getName();
   }

   @Override
   public SQLException handleSQLException(SQLException sqle, Connection conn, boolean isWrite) throws SQLException {
      for (Throwable cause = sqle; cause != null; cause = cause.getCause()) {
         if (cause instanceof SQLException && "08S01".equalsIgnoreCase(((SQLException)cause).getSQLState())) {
            SQLException sqlcause = (SQLException)cause;
            ConsoleOut.println("SQLServer DB Server is not running in the specified port");
            ConsoleOut.println("Check that the hostname and port are correct and SQLserver is accepting connections");
         }
      }

      return super.handleSQLException(sqle, conn, isWrite);
   }

   @Override
   public DBInitializer getDBInitializer() {
      return this.dbInitializer;
   }

   @Override
   public String getDBSpecificExceptionSorterName() {
      return "com.adventnet.db.adapter.mssql.MssqlExceptionSorter";
   }

   protected void checkSanityOfBackupFile(Connection conn, String file) throws SQLException {
      String query = "RESTORE VERIFYONLY  FROM DISK=?";

      try (PreparedStatement ps = this.createPreparedStatement(conn, query, file)) {
         out.log(Level.FINE, ps.toString());
         this.execute(ps);
      }
   }

   protected void alterDatabase(Connection conn, String state) throws SQLException {
      String query = "ALTER DATABASE [" + this.dbInitializer.getDBName() + "] SET " + state;
      out.log(Level.FINE, query);

      try (PreparedStatement ps = this.createPreparedStatement(conn, query)) {
         this.execute(ps);
      }
   }

   @Override
   public boolean hasPermissionForBackup(Connection conn) throws Exception {
      return this.isDBBackupOperator(conn) || this.isOwner(conn) || this.isSysAdmin(conn);
   }

   @Override
   public boolean hasPermissionForRestore(Connection conn) throws Exception {
      return this.isDBCreator(conn) || this.isSysAdmin(conn);
   }

   protected boolean hasPermissionForAlterDatabase(Connection conn) throws SQLException, QueryConstructionException {
      return this.isOwner(conn) || this.isDBCreator(conn) || this.isSysAdmin(conn);
   }

   private boolean isOwner(Connection conn) throws SQLException, QueryConstructionException {
      return this.isMemberRole(conn, "db_owner");
   }

   private boolean isDBBackupOperator(Connection conn) throws SQLException, QueryConstructionException {
      return this.isMemberRole(conn, "db_backupoperator");
   }

   private boolean isDBCreator(Connection conn) throws SQLException, QueryConstructionException {
      return this.isServerRole(conn, "dbcreator");
   }

   private boolean isSysAdmin(Connection conn) throws SQLException, QueryConstructionException {
      return this.isServerRole(conn, "sysadmin");
   }

   private boolean isMemberRole(Connection conn, String role) throws SQLException, QueryConstructionException {
      boolean result = false;
      String query = "IF IS_MEMBER ('" + role + "') = 1 SELECT 'true' ELSE SELECT 'false'";
      out.log(Level.FINE, query);

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query);
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         if (rs.next()) {
            result = rs.getBoolean(1);
         } else {
            out.log(Level.WARNING, "No information is obtained for " + role);
         }
      }

      out.log(Level.FINE, "Permission for " + role + " is : " + result);
      return result;
   }

   private boolean isServerRole(Connection conn, String role) throws SQLException, QueryConstructionException {
      boolean result = false;
      String query = "IF IS_SRVROLEMEMBER ('" + role + "') = 1 SELECT 'true' ELSE SELECT 'false';";
      out.log(Level.FINE, query);

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query);
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         if (rs.next()) {
            result = rs.getBoolean(1);
         } else {
            out.log(Level.WARNING, "No information is obtained for " + role);
         }
      }

      out.log(Level.FINE, "Permission for " + role + " is : " + result);
      return result;
   }

   @Override
   public String getDBSystemProperty(Connection conn, String property) throws SQLException, QueryConstructionException {
      String result = null;
      String query = "SELECT CONVERT(VARCHAR(MAX), SERVERPROPERTY('" + property + "'))";
      out.log(Level.FINE, query);

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query);
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         if (rs.next()) {
            result = rs.getString(1);
         } else {
            out.log(Level.WARNING, "No information is obtained for " + property);
         }
      }

      return result;
   }

   protected String getMssqlDBProperty(Connection conn, String property) throws SQLException, QueryConstructionException {
      String query = "SELECT CONVERT(VARCHAR, DATABASEPROPERTYEX('" + this.dbInitializer.getDBName() + "', '" + property + "'))";
      out.log(Level.FINE, query);
      String result = null;

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query);
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         rs.next();
         result = rs.getString(1);
      }

      return result;
   }

   @Override
   public long getSizeOfDB(Connection conn) {
      String size = "-1";
      String query = "EXEC sp_spaceused";
      out.log(Level.FINE, query);

      try (
         PreparedStatement ps = this.createPreparedStatement(conn, query);
         ResultSetAdapter rs = this.executeQuery(ps);
      ) {
         if (rs.next()) {
            size = rs.getString(2);
         } else {
            out.log(Level.WARNING, "The size of the database cannot be obtained");
         }
      } catch (Exception var36) {
         var36.printStackTrace();
      }

      return this.convertIntoBytes(size);
   }

   private long convertIntoBytes(String sizeOfDB) {
      if (sizeOfDB.contains(" ")) {
         String[] string = sizeOfDB.split(" ");
         double size = Double.parseDouble(string[0]);
         if (string[1].equalsIgnoreCase("TB")) {
            size *= Math.pow(1024.0, 4.0);
         } else if (string[1].equalsIgnoreCase("GB")) {
            size *= Math.pow(1024.0, 3.0);
         } else if (string[1].equalsIgnoreCase("MB")) {
            size *= Math.pow(1024.0, 2.0);
         } else if (string[1].equalsIgnoreCase("KB")) {
            size *= 1024.0;
         }

         return (long)size;
      } else {
         return Long.parseLong(sizeOfDB);
      }
   }

   @Override
   public void logDatabaseDetails() {
      try {
         Map<String, String> map = this.dbInitializer.getDBFilesLocation();
         StringBuilder sb = new StringBuilder();
         sb.append("There are " + map.size() + " files. [");

         for (String key : map.keySet()) {
            if (map.get(key).equalsIgnoreCase("ROWS")) {
               sb.append("Data file : " + key);
            } else {
               sb.append("Log file : " + key);
            }

            sb.append(",  ");
         }

         sb.append("]");
         out.log(Level.INFO, "DB Version      :: " + this.dbInitializer.getVersion());
         out.log(Level.INFO, "DB Architecture :: " + this.dbInitializer.getDBArchitecture());
         out.log(Level.INFO, sb.toString());
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   @Override
   public String getDBSpecificSQLModifierName() throws Exception {
      return MssqlSQLModifier.class.getName();
   }

   @Override
   public String getDBType() {
      return "mssql";
   }

   @Override
   public String getDBSpecificAbortHandlerName() {
      return null;
   }

   @Override
   public boolean changePassword(String userName, String oldPassword, String newPassword, Connection c) throws SQLException {
      throw new SQLException("ChangePassword can be invoked for the database which has been bundled with the product!!");
   }

   public List<String> getDependentTableNamesFromTrigger(Connection conn, String triggerName) throws SQLException {
      String sql = this.mssqlGen.getSQLToGetDependentTableNamesFromTrigger(triggerName);
      List<String> tableNames = new ArrayList<>();

      try (
         Statement stmt = conn.createStatement();
         ResultSet rs = stmt.executeQuery(sql);
      ) {
         while (rs.next()) {
            tableNames.add(rs.getString(1));
         }
      }

      return tableNames;
   }

   public void doBulkCopy(Connection connection, String tableName, ResultSet resultSet) throws SQLException {
      SQLServerBulkCopyOptions options = new SQLServerBulkCopyOptions();
      options.setBulkCopyTimeout(60000);
      options.setKeepIdentity(true);
      options.setKeepNulls(true);
      options.setBatchSize(50);
      this.doBulkCopy(connection, tableName, resultSet, options);
   }

   @Override
   protected PreparedStatement setPreparedStatement(PreparedStatement statement, Object... args) throws SQLException {
      for (int i = 0; i < args.length; i++) {
         int index = i + 1;
         if (args[i] instanceof Integer) {
            statement.setInt(index, (Integer)args[i]);
         } else if (args[i] instanceof Float) {
            statement.setFloat(index, (Float)args[i]);
         } else if (args[i] instanceof Long) {
            statement.setLong(index, (Long)args[i]);
         } else if (args[i] instanceof Boolean) {
            statement.setBoolean(index, (Boolean)args[i]);
         } else if (args[i] instanceof Double) {
            statement.setDouble(index, (Double)args[i]);
         } else if (args[i] instanceof java.sql.Date) {
            statement.setDate(index, (java.sql.Date)args[i]);
         } else if (args[i] instanceof Time) {
            statement.setString(index, args[i].toString());
         } else if (args[i] instanceof Timestamp) {
            statement.setTimestamp(index, (Timestamp)args[i]);
         } else if (args[i] instanceof InputStream) {
            statement.setBinaryStream(index, (InputStream)args[i]);
         } else {
            statement.setObject(index, args[i]);
         }
      }

      return statement;
   }

   public void doBulkCopy(Connection connection, String tableName, ResultSet resultSet, SQLServerBulkCopyOptions options) throws SQLException {
      SQLServerConnection sqlServerConnection = (SQLServerConnection)((LogicalConnection)connection).getPhysicalConnection();
      SQLServerBulkCopy bulkCopy = new SQLServerBulkCopy(sqlServerConnection);
      Throwable var7 = null;

      try {
         bulkCopy.setBulkCopyOptions(options);
         bulkCopy.setDestinationTableName(this.sqlGen.getDBSpecificTableName(tableName));
         bulkCopy.writeToServer(resultSet);
      } catch (Throwable var16) {
         var7 = var16;
         throw var16;
      } finally {
         if (bulkCopy != null) {
            if (var7 != null) {
               try {
                  bulkCopy.close();
               } catch (Throwable var15) {
                  var7.addSuppressed(var15);
               }
            } else {
               bulkCopy.close();
            }
         }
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
            String datatype = cri.getColumn().getDataType();
            Column column = cri.getColumn();
            boolean useType = true;
            if (datatype != null) {
               if (DataTypeUtil.isUDT(datatype)) {
                  DataTypeDefinition dtd = DataTypeManager.getDataTypeDefinition(column.getDataType());
                  type = dtd.getDTAdapter(this.getDBType()).getJavaSQLTypeForCriteriaValue();

                  try {
                     dtd.getMeta().validateCriteriaInput(column, value, cri.getComparator(), cri.isCaseSensitive());
                  } catch (Exception var18) {
                     throw new QueryConstructionException("Exception while validating criteria input: " + var18);
                  }

                  try {
                     ColumnDefinition cd = column.getDefinition();
                     if (cd != null && comparator != 14 && comparator != 15) {
                        value = dtd.getDTTransformer(this.getDBType()).transform(cd.getTableName(), cd.getColumnName(), value, cd.getDataType());
                     }
                  } catch (Exception var17) {
                     throw new QueryConstructionException("Exception while transforming data.", var17);
                  }
               } else {
                  if (datatype.equals("CHAR")) {
                     type = 1;
                  }

                  if (datatype.equals("DATE") || datatype.equals("DATETIME") || datatype.equals("TIMESTAMP")) {
                     useType = false;
                  }

                  if (type == 6 && (comparator == 0 || comparator == 1)) {
                     type = 1;
                  }
               }
            }

            if (comparator != 14 && comparator != 15) {
               value = this.sqlGen.getValueString(value.toString(), cri.getColumn(), cri.getComparator(), true, cri.isCaseSensitive());
               if (useType) {
                  ps.setObject((int)(indices[1]++), value, type);
               } else {
                  ps.setObject((int)(indices[1]++), value);
               }
            } else {
               if (Array.getLength(value) != 2) {
                  throw new QueryConstructionException("BETWEEN or NOT_BETWEEN comparator should have an array input with length 2.");
               }

               Object from = Array.get(value, 0);
               Object to = Array.get(value, 1);
               if (datatype != null && DataTypeUtil.isUDT(datatype)) {
                  DataTypeDefinition dtd = DataTypeManager.getDataTypeDefinition(column.getDataType());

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
                  } catch (Exception var15) {
                     throw new QueryConstructionException("Exception while transforming data.", var15);
                  }
               } else {
                  from = this.sqlGen.getValueString(Array.get(value, 0).toString(), cri.getColumn(), cri.getComparator(), true, cri.isCaseSensitive());
                  to = this.sqlGen.getValueString(Array.get(value, 1).toString(), cri.getColumn(), cri.getComparator(), true, cri.isCaseSensitive());
               }

               if (useType) {
                  ps.setObject((int)(indices[1]++), from, type);
               } else {
                  ps.setObject((int)(indices[1]++), from);
               }

               if (useType) {
                  ps.setObject((int)(indices[1]++), to, type);
               } else {
                  ps.setObject((int)(indices[1]++), to);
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

   public class Mssql2005DBAdapter {
      public void createTriggersForUK(Statement stmt, TableDefinition tabDefn, List<UniqueKeyDefinition> uniqueKeys, boolean validate) throws SQLException {
         for (UniqueKeyDefinition ukDef : uniqueKeys) {
            this.createTriggersForUK(stmt, tabDefn, ukDef, validate);
         }
      }

      public void createTriggersForUK(Statement stmt, TableDefinition tabDefn, UniqueKeyDefinition ukDef, boolean validate) throws SQLException {
         String tableName = tabDefn.getTableName();
         String triggerName = tableName + "_" + ukDef.getName();
         String dropTriggerSql = ((MssqlSQLGenerator)MssqlDBAdapter.this.sqlGen).getSQLForDeleteTrigger(triggerName);
         MssqlDBAdapter.out.log(Level.FINER, "Drop trigger SQL is {0}", dropTriggerSql);
         MssqlDBAdapter.this.execute(stmt, dropTriggerSql);
         String triggerStr = ((MssqlSQLGenerator)MssqlDBAdapter.this.sqlGen)
            .getSql2005Generator()
            .getSQLCreateTriggerForUK(triggerName, tabDefn, ukDef, validate);
         if (triggerStr != null) {
            MssqlDBAdapter.out
               .log(Level.FINER, "Create trigger for unique Key of table {0} SQL constructed is {1}", new Object[]{tabDefn.getTableName(), triggerStr});
            MssqlDBAdapter.this.execute(stmt, triggerStr);
            this.createIndexUKDefinition(tabDefn, ukDef, stmt);
         }
      }

      private void createIndexUKDefinition(TableDefinition tabDef, UniqueKeyDefinition ukd, Statement statement) throws SQLException {
         IndexDefinition idx = new IndexDefinition();
         idx.setName(ukd.getName());
         List columns = ukd.getColumns();

         for (int i = 0; i < columns.size(); i++) {
            ColumnDefinition cd = tabDef.getColumnDefinitionByName((String)columns.get(i));
            if (cd == null) {
               cd = new ColumnDefinition();
               cd.setColumnName((String)columns.get(i));
            }

            idx.addIndexColumnDefinition(new IndexColumnDefinition(cd));
         }

         try {
            String indexDefStr = MssqlDBAdapter.this.sqlGen.getSQLForIndex(tabDef.getTableName(), idx);
            MssqlDBAdapter.out
               .log(Level.FINER, "Creating a new index for {0} in table {1} : {2}", new Object[]{ukd.getName(), tabDef.getTableName(), indexDefStr});
            MssqlDBAdapter.this.execute(statement, indexDefStr);
         } catch (QueryConstructionException var8) {
            MssqlDBAdapter.out
               .log(Level.WARNING, "Error during index creation for Unique Constraint {0} in table {1}", new Object[]{ukd.getName(), tabDef.getTableName()});
         }
      }

      public void dropTriggerForUK(Statement stmt, TableDefinition tabDefn, List uniqueKeys) throws SQLException {
         int ukSize = uniqueKeys.size();

         for (int i = 0; i < ukSize; i++) {
            UniqueKeyDefinition ukd = (UniqueKeyDefinition)uniqueKeys.get(i);
            String tableName = tabDefn.getTableName();

            try {
               String dropIdxSql = MssqlDBAdapter.this.sqlGen.getSQLForDropIndex(tableName, ukd.getName());
               MssqlDBAdapter.out.log(Level.FINER, "Dropping for {0} in table {1} : {2}", new Object[]{ukd.getName(), tableName, dropIdxSql});
               MssqlDBAdapter.this.execute(stmt, dropIdxSql);
            } catch (QueryConstructionException var10) {
               MssqlDBAdapter.out
                  .log(Level.WARNING, "Error during index creation for Unique Constraint {0} in table {1}", new Object[]{ukd.getName(), tableName});
            }

            String triggerName = tableName + "_" + ukd.getName();
            String dropTriggerSql = ((MssqlSQLGenerator)MssqlDBAdapter.this.sqlGen).getSQLForDeleteTrigger(triggerName);
            MssqlDBAdapter.out.log(Level.FINER, "Drop trigger SQL is {0}", dropTriggerSql);
            MssqlDBAdapter.this.execute(stmt, dropTriggerSql);
         }
      }
   }
}
