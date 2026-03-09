package com.adventnet.db.migration.util;

import com.adventnet.cp.WrappedDataSource;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.WrappedDBAdapter;
import com.adventnet.db.adapter.mssql.MssqlDBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.migration.adapter.DBMAdapter;
import com.adventnet.db.migration.handler.DBMigrationHandlerFactory;
import com.adventnet.db.migration.report.DBMigrationStatusUpdater;
import com.adventnet.db.migration.test.SanityTestRunner;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.util.DCManager;
import com.zoho.mickey.exception.PasswordException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class DBMigrationUtil {
   private static DBMigrationUtil.DBType destDBType = DBMigrationUtil.DBType.OTHERS;
   private static DBMigrationUtil.DBType srcDBType = DBMigrationUtil.DBType.OTHERS;
   private static DataSource srcDataSource = null;
   private static DataSource destDataSource = null;
   private static DBAdapter srcDBAdapter = null;
   private static DBAdapter destDBAdapter = null;
   private static final Logger LOGGER = Logger.getLogger(DBMigrationUtil.class.getName());
   private static DBMAdapter dbmAdapter = null;
   private static boolean isMickeyInitialized = false;
   private static DBMigrationHandlerFactory handlerFactory = null;
   private static SanityTestRunner runner;
   private static boolean isDBMigrationRunning = false;
   private static List<String> nonMickeyTables = new ArrayList<>();
   private static List<String> archiveTables = new ArrayList<>();

   public static void addNonMickeyTable(String tabName) {
      nonMickeyTables.add(tabName);
   }

   public static List<String> getNonMickeyTables() {
      return nonMickeyTables;
   }

   public static void addArchiveTable(String tabName) {
      archiveTables.add(tabName);
   }

   public static List<String> getArchiveTables() {
      return archiveTables;
   }

   public static void migrateTables(String destinationDB, Properties destDBProperties) throws Throwable {
      System.setProperty("db.migration", "true");
      setDBMigrationRunning(true);
      Properties destDBProps = new Properties();
      destDBProps.putAll(destDBProperties);
      boolean isPreInitialized = isMickeyInitialized;
      LOGGER.warning("Preinitialized database server ::: " + isPreInitialized);

      try {
         initializeMickeyForMigration(destinationDB, destDBProps);
      } catch (Exception var12) {
         stopDataBase(destDBProps);
         String message = var12.getMessage();
         if (message != null && message.contains("database is already migrated one")) {
            return;
         }

         setDBMigrationRunning(false);
         throw var12;
      }

      try {
         dbmAdapter.migrateDataBase(srcDataSource, getDestDataSource());
         runSanityTest();
         DBMigrationStatusUpdater.updateMetaDataForSkippedOperations(getDestConnection());
      } catch (Throwable var10) {
         notifyMessage("\n\nException occured while migrating database. Refer logs for more details.");
         throw var10;
      } finally {
         LOGGER.info("Generating task execution summary.");
         notifyMessage("\nGenerating migration summary.");
         DBMigrationStatusUpdater.generateSummaryReport();
         if (!isPreInitialized) {
            stopDataBase(destDBProps);
         } else {
            LOGGER.warning("Preinitialized database server, hence ignoring stop database.");
         }

         setDBMigrationRunning(false);
      }
   }

   public static Connection getDestConnection() throws SQLException {
      try {
         return getDestDataSource().getConnection();
      } catch (SQLException var1) {
         notifyMessage("Exception occured while getting destination DB connction.");
         notifyMessage("Please make sure destination DB is reachable (or) respective JDBC driver present in lib directory\n");
         throw var1;
      }
   }

   public static DBAdapter getDestDBAdapter() {
      return destDBAdapter;
   }

   public static Connection getSrcConnection() throws SQLException {
      try {
         return srcDataSource.getConnection();
      } catch (SQLException var1) {
         notifyMessage("Exception occured while getting SourceDB connction.");
         notifyMessage("Please make sure source DB is reachable\n");
         throw var1;
      }
   }

   public static DataSource getSrcDataSource() {
      return srcDataSource;
   }

   public static DBAdapter getSrcDBAdapter() {
      return srcDBAdapter;
   }

   public static DBMAdapter getMigrationAdapter() {
      return dbmAdapter;
   }

   public static DBMigrationUtil.DBType getDestDBType() {
      return destDBType;
   }

   public static DBMigrationUtil.DBType getSrcDBType() {
      return srcDBType;
   }

   private static void validateDestinationDB(String destDBName) {
      if (destDBType == DBMigrationUtil.DBType.OTHERS) {
         notifyMessage("Invalid destination database [" + destDBName + "] type specified, type name should be either mysql/postgres/mssql/firebird");
      }
   }

   private static DBMigrationUtil.DBType getDBType(String dbName) {
      return DBMigrationUtil.DBType.MYSQL.equals(dbName)
         ? DBMigrationUtil.DBType.MYSQL
         : (
            DBMigrationUtil.DBType.MSSQL.equals(dbName)
               ? DBMigrationUtil.DBType.MSSQL
               : (
                  DBMigrationUtil.DBType.POSTGRES.equals(dbName)
                     ? DBMigrationUtil.DBType.POSTGRES
                     : (DBMigrationUtil.DBType.FIREBIRD.equals(dbName) ? DBMigrationUtil.DBType.FIREBIRD : DBMigrationUtil.DBType.OTHERS)
               )
         );
   }

   private static String getSourceDBType() {
      String sourceDB = PersistenceInitializer.getConfigurationValue("DSAdapter");
      if (sourceDB != null && sourceDB.equalsIgnoreCase("mds")) {
         LOGGER.log(Level.INFO, "mds ::: {0}", PersistenceInitializer.getConfigurationProps("DataSourcePlugIn"));
         sourceDB = PersistenceInitializer.getConfigurationProps("DataSourcePlugIn").getProperty("DefaultDSAdapter");
      }

      return sourceDB;
   }

   private static void validateDCMigrationProps() {
      for (String dcType : DCManager.getDCTypes()) {
         Properties p = DCManager.getProps(dcType + "." + getDestDBType().toString().toLowerCase(Locale.ENGLISH));
         if (p == null) {
            throw new IllegalArgumentException(
               "dynamic-column-types.props is not defined for the dctype " + dcType + "." + getDestDBType().toString().toLowerCase(Locale.ENGLISH)
            );
         }

         if (p.getProperty("dcmhandler") == null) {
            throw new IllegalArgumentException(
               "dcmhandler property for the dctype " + dcType + " is not defined for the dbtype " + getDestDBType().toString().toLowerCase(Locale.ENGLISH)
            );
         }
      }

      for (String dcType : DCManager.getDCTypes()) {
         Properties px = DCManager.getProps(dcType + "." + getSrcDBType().toString().toLowerCase(Locale.ENGLISH));
         if (px == null) {
            throw new IllegalArgumentException(
               "dynamic-column-types.props is not defined for the dctype " + dcType + "." + getSrcDBType().toString().toLowerCase(Locale.ENGLISH)
            );
         }

         if (px.getProperty("dcmhandler") == null) {
            throw new IllegalArgumentException(
               "dcmhandler property for the dctype " + dcType + " is not defined for the dbtype " + getSrcDBType().toString().toLowerCase(Locale.ENGLISH)
            );
         }
      }
   }

   public static void initializeMickeyForMigration(String destinationDB, Properties dbProps) throws Exception {
      setDBMigrationRunning(true);
      System.setProperty("gen.db.password", "false");
      if (isMickeyInitialized) {
         LOGGER.warning("Mickey server already initialized. Hence ignoring startup request.");
         dbmAdapter.initialize(handlerFactory);
      } else {
         destDBType = getDBType(destinationDB);
         validateDestinationDB(destinationDB);
         PersistenceInitializer.initializeDB(System.getProperty("server.conf"));
         String sourceDB = getSourceDBType();
         LOGGER.log(Level.INFO, "sourceDB ::: {0}", sourceDB);
         LOGGER.log(Level.INFO, "destDB ::: {0}", destinationDB);
         PersistenceInitializer.initializeMickey(false);
         srcDBType = getDBType(sourceDB);
         srcDataSource = DataSourceManager.getDataSource("default");
         srcDBAdapter = (DBAdapter)DataSourceManager.getDSAdapter("default");
         if (srcDataSource == null) {
            srcDataSource = DataSourceManager.getDataSource("RelationalAPI");
            srcDBAdapter = (DBAdapter)DataSourceManager.getDSAdapter("RelationalAPI");
         }

         updateEncryptedPassword(dbProps);
         addDSProps(dbProps, destinationDB);
         addDestDBProps(dbProps, destinationDB);
         PersistenceInitializer.startDB(null, dbProps, null);
         dbProps.put("shutdown.db", "true");
         destDataSource = DataSourceManager.getDataSource(destinationDB);
         destDBAdapter = (DBAdapter)DataSourceManager.getDSAdapter(destinationDB);
         validateDCMigrationProps();
         DBMigrationStatusUpdater.initialize(getHandlerFactory());
         getHandlerFactory().getProgressNotifier().printMessage("Migrating data from " + getSrcDBType() + " --to--> " + getDestDBType());
         String adapterClassName = getHandlerFactory().getConfiguration("dbmigration.adapter.class");
         dbmAdapter = (DBMAdapter)Class.forName(adapterClassName != null ? adapterClassName.trim() : "com.adventnet.db.migration.adapter.DBMigrationAdapter")
            .newInstance();
         dbmAdapter.initialize(getHandlerFactory());
         isMickeyInitialized = true;
      }
   }

   private static void initializeDBMigrationAdapter() throws Exception {
      String adapterClassName = getHandlerFactory().getConfiguration("dbmigration.adapter.class");
      dbmAdapter = (DBMAdapter)Class.forName(adapterClassName != null ? adapterClassName.trim() : "com.adventnet.db.migration.adapter.DBMigrationAdapter")
         .newInstance();
      dbmAdapter.initialize(getHandlerFactory());
   }

   public static void dbMigrationForMWSR() throws Exception {
      Iterator<String> databases = PersistenceInitializer.getDatabases().iterator();
      String default_db = PersistenceInitializer.getConfigurationValue("DSAdapter");
      srcDBType = getDBType(default_db);
      srcDataSource = ((WrappedDataSource)RelationalAPI.getInstance().getDataSource()).getDataSource(0);
      srcDBAdapter = ((WrappedDBAdapter)RelationalAPI.getInstance().getDBAdapter()).getDBAdapter(0);

      while (databases.hasNext()) {
         String destDB = databases.next();

         try {
            if (!default_db.equals(destDB)) {
               destDBType = getDBType(destDB);
               destDBAdapter = ((WrappedDBAdapter)RelationalAPI.getInstance().getDBAdapter())
                  .getDBAdapter(PersistenceInitializer.getDatabases().indexOf(destDB));
               if (destDB.equals("mssql")) {
                  ((MssqlDBAdapter)destDBAdapter).setIsDBMigration(true);
               }

               destDataSource = ((WrappedDataSource)RelationalAPI.getInstance().getDataSource())
                  .getDataSource(PersistenceInitializer.getDatabases().indexOf(destDB));
               if (!destDBAdapter.isTablePresentInDB(getDestConnection(), null, "DBMStatus")) {
                  DBMigrationStatusUpdater.initialize(getHandlerFactory());
                  getHandlerFactory().getProgressNotifier().printMessage("Migrating data from " + default_db + " --to--> " + destDB);
                  initializeDBMigrationAdapter();
                  dbmAdapter.migrateDataBase(srcDataSource, getDestDataSource());
                  runSanityTest();
                  DBMigrationStatusUpdater.updateMetaDataForSkippedOperations(getDestConnection());
                  if (destDB.equals("mssql")) {
                     ((MssqlDBAdapter)destDBAdapter).setIsDBMigration(false);
                  }

                  MetaDataUtil.removeTableDefinition("DBMProcessStats");
                  handlerFactory = null;
                  destDBType = null;
                  destDBAdapter = null;
                  dbmAdapter = null;
                  destDataSource = null;
                  DBMigrationStatusUpdater.reinitializeStatus();
                  DBMigrationHandlerFactory.reinitialize();
               }
            }
         } catch (Exception var4) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occured while migrating to "
                  + destDB
                  + ".\nPlease analyze the problem or remove "
                  + destDB
                  + " configurations in database_params.conf and try again."
            );
            ConsoleOut.println(
               "Exception occured while migrating to "
                  + destDB
                  + ".\nPlease analyze the problem or remove "
                  + destDB
                  + " configurations in database_params.conf and try again."
            );
            throw var4;
         }
      }
   }

   private static void stopDataBase(Properties destDBProps) throws Exception {
      if (Boolean.getBoolean("shutdown.db") || Boolean.valueOf(destDBProps.getProperty("shutdown.db", "false"))) {
         LOGGER.info("Shutting down source database.");
         PersistenceInitializer.stopDB();
         if (destDBProps.getProperty("StartDBServer", "false").equalsIgnoreCase("true")) {
            LOGGER.info("Shutting down destination database.");
            System.setProperty("stopscript", "true");
            PersistenceInitializer.stopDB(destDBProps, getDestDBAdapter());
         }
      }
   }

   private static void updateEncryptedPassword(Properties props) throws PasswordException, PersistenceException {
      String pass = props.getProperty("password");
      if (pass != null) {
         String decryptedPass = PersistenceUtil.getDBPasswordProvider(getDestDBType().toString().toLowerCase(Locale.ENGLISH)).getPassword(props);
         if (pass.equals(decryptedPass)) {
            Properties passProps = new Properties();
            passProps.put("password", pass);
            passProps.put("CryptTag", "MLITE_ENCRYPT_DECRYPT");
            decryptedPass = PersistenceUtil.getDBPasswordProvider(getDestDBType().toString().toLowerCase(Locale.ENGLISH)).getPassword(passProps);
         }

         props.put("password", decryptedPass != null ? decryptedPass : pass);
      }

      String superuser_pass = props.getProperty("superuser_pass");
      if (superuser_pass != null) {
         String decryptedSUPass = PersistenceUtil.getDBPasswordProvider(getDestDBType().toString().toLowerCase(Locale.ENGLISH)).getPassword(superuser_pass);
         if (superuser_pass.equals(decryptedSUPass)) {
            Properties suProps = new Properties();
            suProps.put("password", superuser_pass);
            suProps.put("CryptTag", "MLITE_ENCRYPT_DECRYPT");
            decryptedSUPass = PersistenceUtil.getDBPasswordProvider(getDestDBType().toString().toLowerCase(Locale.ENGLISH)).getPassword(suProps);
         }

         props.put("superuser_pass", decryptedSUPass != null ? decryptedSUPass : superuser_pass);
      }
   }

   private static void addDSProps(Properties prop, String destDB) {
      prop.setProperty("DSName", destDB);
      prop.setProperty("db.migration", "true");
      prop.setProperty("db.migration.dest", "true");
      prop.putAll(PersistenceInitializer.getConfigurationProps(destDB));
   }

   private static void addDestDBProps(Properties dbProps, String destinationDB) throws Exception {
      Boolean startDBServer = Boolean.valueOf(getHandlerFactory().getConfiguration("start.dest." + destinationDB + ".server", "false"));
      dbProps.put("StartDBServer", Boolean.toString(startDBServer));
      LOGGER.info("Start destination database server ::: " + startDBServer);
      String dbHome = getHandlerFactory().getConfiguration("dest.db." + destinationDB + ".dir");
      if (startDBServer) {
         if (dbHome == null) {
            notifyMessage("dest.db." + destinationDB + ".dir configuration not specified for destination database.");
            throw new IllegalArgumentException("start.dest." + destinationDB + ".server configuration requires dest.db." + destinationDB + ".dir");
         }

         dbProps.put("db.home", dbHome);
      }

      dbProps.put("create.db", Boolean.toString(getHandlerFactory().createDestDB()));
      String dbName = getHandlerFactory().getConfiguration("dest.create.db.name");
      if (dbName != null) {
         dbProps.put("dest.create.db.name", dbName);
      }

      dbProps.setProperty("is.dest.db", "true");
      dbProps.setProperty("dest.db.type", getDestDBType().toString().toLowerCase(Locale.ENGLISH));
   }

   public static DBMigrationHandlerFactory getHandlerFactory() throws Exception {
      if (!isMickeyInitialized && handlerFactory == null) {
         handlerFactory = new DBMigrationHandlerFactory();
      }

      return handlerFactory;
   }

   private static void notifyMessage(String message) {
      try {
         getHandlerFactory().getProgressNotifier().printMessage(message);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static void runSanityTest() throws Exception {
      Connection srcConnection = null;
      Connection destConnection = null;

      try {
         String format = "%-70s:%5d";
         notifyMessage("Running sanity test.");
         runner = new SanityTestRunner(handlerFactory.getSanityTestConf());
         destConnection = getDestConnection();
         srcConnection = getSrcConnection();
         Set<String> srcDBTables = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
         Set<String> destDBTables = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
         srcDBTables.addAll(getSrcDBAdapter().getTables(srcConnection));
         destDBTables.addAll(getDestDBAdapter().getTables(destConnection));
         int systemTabInSrcDB = getNoOfSystemTablesAvailable(srcDBTables);
         LOGGER.info(
            String.format(
               format,
               "Total no of tables in source DB excluding DBM tables [" + srcDBTables.size() + "-" + systemTabInSrcDB + "] ",
               srcDBTables.size() - systemTabInSrcDB
            )
         );
         int systemTabInDstDB = getNoOfSystemTablesAvailable(destDBTables);
         LOGGER.info(
            String.format(
               format,
               "Total no of tables in Destination DB excluding DBM tables [" + destDBTables.size() + "-" + systemTabInDstDB + "] ",
               destDBTables.size() - systemTabInDstDB
            )
         );
         LOGGER.info(
            String.format(
               format,
               "Total no of tables skipped during migration excluding system tables  ",
               srcDBTables.size() - systemTabInSrcDB - (destDBTables.size() - systemTabInDstDB)
            )
         );
      } catch (Exception var10) {
         notifyMessage("\nException occured while running sanity test. Please refer logs for more details.");
      } finally {
         if (srcConnection != null) {
            srcConnection.close();
         }

         if (destConnection != null) {
            destConnection.close();
         }
      }
   }

   private static int getNoOfSystemTablesAvailable(Set<String> tableNames) {
      int tableCount = 0;

      for (String tableName : DBMigrationStatusUpdater.getSystemTableNames()) {
         if (tableNames.contains(tableName)) {
            tableCount++;
         }
      }

      return tableCount;
   }

   public static Map<String, String> getSanityDiff() {
      return runner != null ? runner.getSanityDiff() : null;
   }

   public static boolean isDBMigrationRunning() {
      return isDBMigrationRunning;
   }

   protected static void setDBMigrationRunning(boolean isDBMigrationRunning) {
      DBMigrationUtil.isDBMigrationRunning = isDBMigrationRunning;
   }

   public static DataSource getDestDataSource() {
      return destDataSource;
   }

   public static enum DBType {
      OTHERS("others"),
      MYSQL("mysql"),
      POSTGRES("postgres"),
      MSSQL("mssql"),
      FIREBIRD("firebird");

      String dbName = null;

      private DBType(String name) {
         this.dbName = name;
      }

      public boolean equals(String name) {
         return this.dbName.equalsIgnoreCase(name);
      }
   }
}
