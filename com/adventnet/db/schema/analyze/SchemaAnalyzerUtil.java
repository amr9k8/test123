package com.adventnet.db.schema.analyze;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.parser.DataDictionaryParser;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.SchemaBrowserUtil;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.db.model.DataBase;
import com.zoho.db.model.DataBaseBuilder;
import com.zoho.mickey.exception.PasswordException;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.net.URL;
import java.net.URLDecoder;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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
import org.json.JSONArray;
import org.json.JSONObject;

public class SchemaAnalyzerUtil {
   private static final Logger LOGGER = Logger.getLogger(SchemaAnalyzerUtil.class.getName());
   private static boolean isMickeyInitialized = false;
   private static SchemaComparatorConfiguration config = null;
   private static SchemaComparatorObject comparatorObj = null;
   private static DataBase destDB;
   private static DataBase srcDB;
   private static String serverPath = AppResources.SERVER_HOME;
   private static DataSource dataSource;
   private static DBAdapter dbAdapter;
   private static SchemaAnalyzerUtil.DBType srcDBType = SchemaAnalyzerUtil.DBType.OTHERS;
   private static SchemaAnalyzerUtil.DBType destDBType = SchemaAnalyzerUtil.DBType.OTHERS;

   public static void generateDiffForMetaDataVsDB() throws Exception {
      generateDiffForMetaDataVsDB(getConfiguration());
   }

   public static void generateDiffForMetaDataVsDB(SchemaComparatorConfiguration configObj) throws Exception {
      Map<String, JSONArray> diff = null;

      try {
         diff = compare(null, null, SchemaComparator.ComparatorType.METADATA_VS_DATABASE, configObj);
         writeDiffToFile(diff);
      } catch (Throwable var3) {
         LOGGER.severe("Exception occurred while generating diff:: " + var3.getMessage());
         var3.printStackTrace();
         throw var3;
      }
   }

   private static void initializeDataSource() {
      dataSource = DataSourceManager.getDataSource("default");
      dbAdapter = (DBAdapter)DataSourceManager.getDSAdapter("default");
      if (dataSource == null) {
         dataSource = DataSourceManager.getDataSource("RelationalAPI");
         dbAdapter = (DBAdapter)DataSourceManager.getDSAdapter("RelationalAPI");
      }
   }

   private static void addDestDBServerProps(String destDB, Properties props) throws Exception {
      boolean startDestDB = getConfiguration().getConfigurationValueAsBoolean("start.dest." + destDB + ".server");
      props.setProperty("StartDBServer", String.valueOf(startDestDB));
      if (startDestDB) {
         String dbHome = getConfiguration().getConfigurationValue("dest.db." + destDB + ".dir");
         if (dbHome == null) {
            throw new IllegalArgumentException("start.dest." + destDB + ".server configuration requires dest.db." + destDB + ".dir (data directory path)");
         }

         props.setProperty("db.home", dbHome);
      }

      props.setProperty("is.dest.db", "true");
   }

   public static void generateDiffForDBVsDB(String destDB, Properties destDBProps) throws Exception {
      generateDiffForDBVsDB(destDB, destDBProps, getConfiguration());
   }

   public static void generateDiffForDBVsDB(String destDB, Properties destDBProps, SchemaComparatorConfiguration configObj) throws Exception {
      Map<String, JSONArray> diff = null;

      try {
         diff = compare(destDB, destDBProps, SchemaComparator.ComparatorType.DATABASE_VS_DATABASE, configObj);
         writeDiffToFile(diff);
      } catch (Throwable var5) {
         LOGGER.severe("Exception occurred while generating diff:: " + var5.getMessage());
         var5.printStackTrace();
         throw var5;
      }
   }

   public static Map<String, JSONArray> compare() throws Exception {
      return compare(null, null, SchemaComparator.ComparatorType.METADATA_VS_DATABASE, getConfiguration());
   }

   public static Map<String, JSONArray> compare(SchemaComparatorConfiguration configObj) throws Exception {
      return compare(null, null, SchemaComparator.ComparatorType.METADATA_VS_DATABASE, configObj);
   }

   public static Map<String, JSONArray> compare(String destinationDBType, Properties destdbProps) throws Exception {
      return compare(destinationDBType, destdbProps, SchemaComparator.ComparatorType.DATABASE_VS_DATABASE, getConfiguration());
   }

   public static Map<String, JSONArray> compare(String destinationDBType, Properties destdbProps, SchemaComparatorConfiguration configObj) throws Exception {
      return compare(destinationDBType, destdbProps, SchemaComparator.ComparatorType.DATABASE_VS_DATABASE, configObj);
   }

   private static SchemaAnalyzerUtil.DBType initSrcDBType() {
      String sourceDB = PersistenceInitializer.getConfigurationValue("DBName");
      if (sourceDB != null && sourceDB.equalsIgnoreCase("mds")) {
         LOGGER.log(Level.INFO, "mds ::: {0}", PersistenceInitializer.getConfigurationProps("DataSourcePlugIn"));
         sourceDB = PersistenceInitializer.getConfigurationProps("DataSourcePlugIn").getProperty("DefaultDSAdapter");
      }

      setSrcDBType(sourceDB);
      return srcDBType;
   }

   protected static Map<String, JSONArray> compare(
      String destinationDBType, Properties destdbProps, SchemaComparator.ComparatorType operation, SchemaComparatorConfiguration configObj
   ) throws Exception {
      DBAdapter destDBAdapter = null;
      SchemaAnalyzer analyzer = new SchemaAnalyzer();

      Map var20;
      try {
         config = configObj;
         System.setProperty("gen.db.password", "false");
         if (operation == SchemaComparator.ComparatorType.DATABASE_VS_DATABASE) {
            addDestDBServerProps(destinationDBType, destdbProps);
            setDestDBType(destinationDBType);
            LOGGER.log(Level.INFO, " Latest Db Props :{0}", destdbProps);
         }

         LOGGER.log(Level.INFO, "initialize mickey in schema analyser");
         initializeSetup();
         initializeDataSource();
         SchemaAnalyzerUtil.DBType srcDBType = initSrcDBType();
         LOGGER.log(Level.INFO, "sourceDB ::: {0}", srcDBType);
         LOGGER.log(Level.INFO, "destDB ::: {0}", destinationDBType);
         SchemaComparatorHandler handler = config.getSchemaComparatorHandler();

         for (SchemaComparatorPrePostHandler prePostHandler : config.getPrePostHandlers()) {
            prePostHandler.preHandle();
         }

         if (operation.equals(SchemaComparator.ComparatorType.DATABASE_VS_DATABASE)) {
            LOGGER.log(Level.INFO, "Destination DB initialize begin");
            SchemaAnalyzerUtil.DBType destDBType = getDBType(destinationDBType);
            updateEncryptedPassword(destdbProps);
            destdbProps.setProperty("DSName", destinationDBType);
            destdbProps.putAll(PersistenceInitializer.getConfigurationProps(destinationDBType));
            PersistenceInitializer.startDB(null, destdbProps, null);
            destdbProps.put("shutdown.db", "true");
            DataSource destDataSource = DataSourceManager.getDataSource(destinationDBType);
            destDBAdapter = (DBAdapter)DataSourceManager.getDSAdapter(destinationDBType);
            LOGGER.log(Level.INFO, "Db props", destdbProps);
            comparatorObj = SchemaComparatorBuilder.config()
               .setSrcDataSource(dataSource)
               .setDestDataSource(destDataSource)
               .setSrcDBAdapter(dbAdapter)
               .setDestDBAdapter(destDBAdapter)
               .withSrcDBType(srcDBType)
               .withDestDBType(destDBType)
               .usingSchemaComparatorHandler(handler)
               .withComparatorType(SchemaComparator.ComparatorType.DATABASE_VS_DATABASE)
               .build();
         } else {
            comparatorObj = SchemaComparatorBuilder.config()
               .setSrcDataSource(dataSource)
               .setSrcDBAdapter(dbAdapter)
               .withSrcDBType(srcDBType)
               .usingSchemaComparatorHandler(handler)
               .withComparatorType(SchemaComparator.ComparatorType.METADATA_VS_DATABASE)
               .build();
         }

         Map<String, JSONArray> diff = analyzer.analyzeSchema(comparatorObj);

         for (SchemaComparatorPrePostHandler prePostHandler : config.getPrePostHandlers()) {
            prePostHandler.postHandle();
         }

         var20 = diff;
      } finally {
         try {
            PersistenceInitializer.stopDB();
            if (destdbProps != null && destdbProps.getProperty("StartDBServer") != null && destdbProps.getProperty("StartDBServer").equals("true")) {
               PersistenceInitializer.stopDB(destdbProps, destDBAdapter);
            }
         } catch (Throwable var16) {
            LOGGER.severe("Exception occurred :: " + var16.getMessage());
            var16.printStackTrace();
         }
      }

      return var20;
   }

   public static void writeDiffToFile(Map<String, JSONArray> diff) throws Exception {
      BufferedWriter buf = null;
      BufferedWriter diffbuf = null;

      try {
         String dirPath = getConfiguration().getConfigurationValue("diff.file.dir.path");
         if (dirPath == null) {
            dirPath = serverPath + File.separator + "logs" + File.separator + "db_difftool";
         }

         File diffFile = new File(dirPath + File.separator + "diff.txt");
         if (diff.size() > 0) {
            LOGGER.info("Going to write diff.txt in the location:: " + dirPath + File.separator + "diff.txt");
            diffFile.getParentFile().mkdirs();
            diffFile.createNewFile();
            buf = new BufferedWriter(new FileWriter(diffFile));
            String format = "%-20s %-25s %-25s %-35s %-20s %-20s \n";

            for (Object key : diff.keySet()) {
               buf.write("\n");
               buf.write("Table Name: " + key.toString());
               buf.write("\n");
               buf.write(String.format(format, "ModuleName", "TableName", "Name", "DiffType", "Source", "Destination"));
               JSONArray jsonArr = diff.get(key);

               for (int i = 0; i < jsonArr.length(); i++) {
                  JSONObject obj = (JSONObject)jsonArr.get(i);
                  buf.write(
                     String.format(
                        format,
                        obj.getString("modulename"),
                        obj.getString("tablename"),
                        obj.getString("name"),
                        obj.getString("difftype"),
                        obj.get("source"),
                        obj.get("destination")
                     )
                  );
               }

               buf.flush();
            }
         } else if (diffFile.exists()) {
            diffFile.delete();
         }
      } finally {
         if (buf != null) {
            buf.close();
         }

         if (diffbuf != null) {
            diffbuf.close();
         }
      }
   }

   private static List<String> getModuleNames(String confPath) throws Exception {
      ArrayList<String> moduleNames = new ArrayList<>();
      DataObject module = Xml2DoConverter.transform(
         new URL(URLDecoder.decode(new File(confPath + File.separator + "module.xml").toURI().toURL().toExternalForm(), "UTF-8"))
      );
      SortColumn col = new SortColumn("Module", "MODULEORDER", true);
      module.sortRows("Module", col);
      Iterator iterator = module.getRows("Module", (Criteria)null);

      while (iterator.hasNext()) {
         Row curRow = (Row)iterator.next();
         moduleNames.add((String)curRow.get("MODULENAME"));
      }

      return moduleNames;
   }

   protected static void initializeMetaData() throws Exception {
      if (isMickeyInitialized) {
         LOGGER.log(Level.INFO, "Metadata has already been initialized!! hence ignoring!!");
      } else {
         if (!getConfiguration().isMetaDataToBeLoadedFromDDXml()) {
            PersistenceInitializer.initializeMickey(false);
         } else {
            URL url = null;
            String confPath = serverPath + File.separator + "conf";
            SchemaBrowserUtil.setReady(false);
            if (!PersistenceInitializer.onSAS()) {
               String libPath = System.getProperty("external.lib.path");
               if (libPath != null) {
                  url = new URL("jar:file:" + libPath + "/AdvPersistence.jar!/com/adventnet/db/persistence/metadata/conf/meta-dd.xml");
                  MetaDataUtil.addDataDictionaryConfiguration(DataDictionaryParser.getDataDictionary(url));
                  url = new URL("jar:file:" + libPath + "/AdvPersistence.jar!/com/adventnet/db/persistence/metadata/conf/data-dictionary.xml");
                  MetaDataUtil.addDataDictionaryConfiguration(DataDictionaryParser.getDataDictionary(url));
               } else {
                  url = DataDictionary.class.getResource("conf/meta-dd.xml");
                  MetaDataUtil.addDataDictionaryConfiguration(DataDictionaryParser.getDataDictionary(url));
                  url = DataDictionary.class.getResource("conf/data-dictionary.xml");
                  MetaDataUtil.addDataDictionaryConfiguration(DataDictionaryParser.getDataDictionary(url));
               }
            }

            List<String> moduleNames = getModuleNames(confPath);

            for (int i = 0; i < moduleNames.size(); i++) {
               if (!moduleNames.get(i).equalsIgnoreCase("Persistence")) {
                  String moduleDir = confPath + File.separator + moduleNames.get(i);
                  PersistenceInitializer.loadDD(moduleNames.get(i), moduleDir, false);
                  PersistenceInitializer.loadPersonality(moduleNames.get(i), moduleDir);
               }
            }

            SchemaBrowserUtil.setReady(true);
            isMickeyInitialized = true;
         }
      }
   }

   private static void initializeSetup() throws Exception {
      PersistenceInitializer.initializeDB(serverPath + File.separator + "conf");
      getConfiguration();
      initializeMetaData();
   }

   private static void updateEncryptedPassword(Properties props) throws PasswordException, PersistenceException {
      String pass = props.getProperty("password");
      if (pass != null) {
         String decryptedPass = PersistenceUtil.getDBPasswordProvider(getDestDBType().toString().toLowerCase(Locale.ENGLISH)).getPassword(props);
         props.put("password", decryptedPass != null ? decryptedPass : pass);
      }
   }

   public static SchemaAnalyzerUtil.DBType getDBType(String dbName) {
      return SchemaAnalyzerUtil.DBType.MYSQL.equals(dbName)
         ? SchemaAnalyzerUtil.DBType.MYSQL
         : (
            SchemaAnalyzerUtil.DBType.MSSQL.equals(dbName)
               ? SchemaAnalyzerUtil.DBType.MSSQL
               : (
                  SchemaAnalyzerUtil.DBType.POSTGRES.equals(dbName)
                     ? SchemaAnalyzerUtil.DBType.POSTGRES
                     : (SchemaAnalyzerUtil.DBType.FIREBIRD.equals(dbName) ? SchemaAnalyzerUtil.DBType.FIREBIRD : SchemaAnalyzerUtil.DBType.OTHERS)
               )
         );
   }

   public static SchemaComparatorConfiguration getConfiguration() throws Exception {
      if (config == null) {
         config = new SchemaComparatorConfiguration();
      }

      return config;
   }

   public static DataBase getDatabaseInstance(DBAdapter adapter, Connection connection, DataSource dataSource) throws Exception {
      String srcSchema = getSchema(adapter.getSQLGenerator().getSchemaQuery(), connection);
      return ((DataBaseBuilder)((DataBaseBuilder)((DataBaseBuilder)DataBaseBuilder.dataBase().withSchema(srcSchema)).usingDataSource(dataSource))
            .withWorkerPoolSize(getConfiguration().getWorkerPoolSize()))
         .scan();
   }

   protected static String getSchema(String schemaQuery, Connection connection) throws SQLException, QueryConstructionException {
      if (schemaQuery == null) {
         return null;
      } else {
         ResultSet executeQuery = null;
         Statement stmt = null;

         try {
            stmt = connection.createStatement();
            executeQuery = stmt.executeQuery(schemaQuery);
            if (executeQuery.next()) {
               return executeQuery.getString(1);
            }
         } finally {
            if (executeQuery != null) {
               executeQuery.close();
            }

            if (stmt != null) {
               stmt.close();
            }
         }

         return null;
      }
   }

   public static Connection getSrcConnection() throws SQLException {
      return comparatorObj.getSrcDataSource().getConnection();
   }

   public static Connection getDestConnection() throws SQLException {
      return comparatorObj.getDestDataSource().getConnection();
   }

   public static DBAdapter getSrcDBAdapter() {
      return comparatorObj.getSrcDBAdapter();
   }

   public static DBAdapter getDestDBAdapter() {
      return comparatorObj.getDestDBAdapter();
   }

   public static DataBase getSrcDB() {
      return srcDB;
   }

   protected static void setSrcDB(DataBase srcDb) {
      srcDB = srcDb;
   }

   public static DataBase getDestDB() {
      return destDB;
   }

   protected static void setDestDB(DataBase destDb) {
      destDB = destDb;
   }

   public static Connection getConnection() throws SQLException {
      return comparatorObj.getDataSource().getConnection();
   }

   public static DBAdapter getDBAdapter() {
      return comparatorObj.getDBAdapter();
   }

   public static DataBase getDataBase() {
      return srcDB;
   }

   protected static void setDataBase(DataBase db) {
      srcDB = db;
   }

   private static String getActualTableName(String tabName, String schemaName, Connection conn) throws SQLException {
      String sql = "select tablename from pg_tables where (tablename like lower(?) or tablename like ?) and schemaname=?";

      String var6;
      try (DataSet ds = RelationalAPI.getInstance().executeQuery(conn, sql, tabName, tabName, schemaName)) {
         if (!ds.next()) {
            return tabName;
         }

         var6 = ds.getAsString(1);
      }

      return var6;
   }

   public static boolean isDiffExists(List<String> tableNames) throws Exception {
      return isDiffExists(tableNames, null, false, SchemaComparator.ComparatorType.METADATA_VS_DATABASE);
   }

   public static boolean isDiffExists(List<String> tableNames, SchemaComparator.ComparatorType type) throws Exception {
      return isDiffExists(tableNames, null, false, type);
   }

   public static boolean isDiffExists(
      List<String> tableNames, SchemaComparatorConfiguration confObj, boolean exitOnFirstDiff, SchemaComparator.ComparatorType type
   ) throws Exception {
      boolean isDiffExists = false;
      initializeDataSource();
      if (confObj == null) {
         config = getConfiguration();
      } else {
         config = confObj;
      }

      SchemaAnalyzerUtil.DBType dbType = initSrcDBType();
      LOGGER.log(Level.INFO, "sourceDB ::: {0}", dbType);

      try (Connection conn = dataSource.getConnection()) {
         String schema = getSchema(dbAdapter.getSQLGenerator().getSchemaQuery(), conn);
         LOGGER.log(Level.INFO, "Schema ::: {0}", schema);
         List<String> actualTableNames = new ArrayList<>();
         if (tableNames != null && tableNames.size() > 0) {
            for (String tableName : tableNames) {
               if (dbType.equals("postgres")) {
                  actualTableNames.add(getActualTableName(tableName, schema, conn));
               } else {
                  actualTableNames.add(tableName);
               }
            }
         } else {
            Set<String> set = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            set.addAll(RelationalAPI.getInstance().getTables(schema));
            List<TableDefinition> tds = MetaDataUtil.getTableDefinitions();

            for (int i = 0; i < tds.size(); i++) {
               if (!set.contains(tds.get(i).getTableName())) {
                  if (dbType.equals("postgres")) {
                     set.add(getActualTableName(tds.get(i).getTableName(), schema, conn));
                  } else {
                     set.add(tds.get(i).getTableName());
                  }
               }
            }

            actualTableNames.addAll(set);
         }

         comparatorObj = SchemaComparatorBuilder.config()
            .setSrcDataSource(dataSource)
            .setSrcDBAdapter(dbAdapter)
            .withSrcDBType(dbType)
            .WithTableNames(actualTableNames)
            .usingSchemaComparatorHandler(getConfiguration().getSchemaComparatorHandler())
            .withComparatorType(type)
            .exitOnFirstDiff(exitOnFirstDiff)
            .build();
         SchemaAnalyzer sa = new SchemaAnalyzer();
         Map<String, JSONArray> diffMap = sa.analyzeSchema(comparatorObj);
         if (!diffMap.isEmpty()) {
            isDiffExists = true;
         }
      }

      return isDiffExists;
   }

   public static Map<String, JSONArray> getTableNameVsDiffMap() {
      return comparatorObj == null ? null : comparatorObj.getTableVsDiffMap();
   }

   public static void setSrcDBType(String dbName) {
      srcDBType = getDBType(dbName);
   }

   public static void setDestDBType(String dbName) {
      destDBType = getDBType(dbName);
   }

   public static SchemaAnalyzerUtil.DBType getSrcDBType() {
      return srcDBType;
   }

   public static SchemaAnalyzerUtil.DBType getDestDBType() {
      return destDBType;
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
