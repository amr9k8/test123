package com.adventnet.persistence;

import com.adventnet.cp.MultiDSUtil;
import com.adventnet.db.adapter.AbstractRestoreHandler;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.SQLGenerator;
import com.adventnet.db.adapter.WrappedDBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.archive.ArchiveAdapter;
import com.adventnet.db.archive.StorageAdapter;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataAccess;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.parser.DataDictionaryParser;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.util.CreateSchema;
import com.adventnet.ds.DSUtil;
import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.DataSourcePlugIn;
import com.adventnet.ds.DefaultDataSourcePlugIn;
import com.adventnet.ds.adapter.mds.MDSDataSourcePlugIn;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.ConfPopulator;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.mfw.service.ServiceUtil;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.internal.Operation;
import com.adventnet.persistence.internal.OperationHandlerConfiguration;
import com.adventnet.persistence.internal.SequenceGeneratorRepository;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import com.adventnet.persistence.util.DCManager;
import com.adventnet.persistence.xml.DynamicValueHandlerRepositry;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.conf.Configuration;
import com.zoho.framework.utils.crypto.CryptoUtil;
import com.zoho.framework.utils.crypto.EnDecryptUtil;
import com.zoho.mickey.api.SQLStringAPI;
import com.zoho.mickey.exception.PasswordException;
import com.zoho.toolkit.commons.crypto.EnDecrypt;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLDecoder;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.apache.commons.lang3.StringUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

public class PersistenceInitializer {
   private static final Logger OUT = Logger.getLogger(PersistenceInitializer.class.getName());
   private static RelationalAPI relationalapi = null;
   private static boolean isInitialized = false;
   private static HashMap<String, String> confNameVsValue = new HashMap<>();
   private static HashMap<String, List<String>> confNameVsList = new HashMap<>();
   private static HashMap<String, Properties> confNameVsProps = new HashMap<>();
   private static Properties dbProps = null;
   private static DataObject defaultDSDO = null;
   private static CreateSchema createSchema = null;
   private static DataSourcePlugIn dsPlugIn = null;
   private static boolean onSAS = false;
   private static boolean isMDS = false;
   private static DBAdapter dbadapter = null;
   private static DataSource ds = null;
   private static boolean coldStart = false;
   private static String server_home = AppResources.SERVER_HOME;
   private static List<String> databases = new ArrayList<>();
   private static int dbConfigCount = 0;
   private static boolean startDBServer = false;
   public static final List<String> ERRORCODETABLENAMES = new ArrayList<>();
   static PersistencePreprocessor preprocess = null;
   private static final HashSet<String> ENCRYPTEDKEYS = getEncryptedKeys();
   private static Map moduleNameVsModuleID = null;

   private PersistenceInitializer() {
   }

   public static Properties getDBProps() throws Exception {
      Properties props = new Properties();
      String url = Configuration.getString("db.url");
      if (url.indexOf("${product.home}") >= 0) {
         String replaceStr = new File(server_home).getCanonicalPath();
         replaceStr = replaceStr.replaceAll("\\\\", "/");
         url = url.replaceAll("\\$\\{product.home\\}", replaceStr);
      }

      props.setProperty("url", url);
      props.setProperty("username", Configuration.getString("db.username", ""));
      props.setProperty("password", CryptoUtil.decrypt(Configuration.getString("db.password", "")));
      props.setProperty("drivername", Configuration.getString("db.drivername"));
      props.setProperty("minsize", Configuration.getString("db.minsize", "1"));
      props.setProperty("maxsize", Configuration.getString("db.maxsize", "5"));
      props.setProperty("transaction_isolation", Configuration.getString("db.transaction.isolation", "TRANSACTION_READ_COMMITTED"));
      props.setProperty("additional_properties", Configuration.getString("db.additional.properties", ""));
      props.setProperty("port", Configuration.getString("db.port", "3306"));
      props.setProperty("schemaname", Configuration.getString("db.schemaname", "jbossdb"));
      props.setProperty("dbname", Configuration.getString("db.name", "mysql"));
      props.setProperty("organizationname", Configuration.getString("db.organizationname", "sas.zohocrm.com"));
      props.setProperty(
         "exceptionsorterclassname", Configuration.getString("db.exception.sorter.classname", "com.adventnet.sas.provisioning.db.DBExceptionSorter")
      );
      props.setProperty("criteriaproviderclassname", Configuration.getString("db.criteria.provider.classname", "com.adventnet.sas.signup.SASCriteriaProvider"));
      props.setProperty("run_scheduler_lb", Boolean.toString(Configuration.getBoolean("db.run.scheduler.lb", "true")));
      props.setProperty("scheduler_lb_interval", Configuration.getString("db.scheduler.lb.interval", "600"));
      props.setProperty("readonlyslave", Boolean.toString(Configuration.getBoolean("db.readonly.slave", "false")));
      props.setProperty("useRedisForSASThreadLocal", Configuration.getString("db.use.redis.for.sasthreadlocal", ""));
      props.setProperty("ukmodules", Configuration.getString("db.ukmodules", ""));
      props.setProperty("ignoreMysqlExceptionForAudit", Configuration.getString("db.ignore.mysqlexception.foraudit", ""));
      props.setProperty("nonPropagatedTables", Configuration.getString("db.nonpropagated.tables", ""));
      props.setProperty("nonPropagatedModules", Configuration.getString("db.nonpropagated.modules", ""));
      props.setProperty("dbadapter", Configuration.getString("db.adapter", ""));
      props.setProperty("sqlgenerator", Configuration.getString("db.sqlgenerator", ""));
      return props;
   }

   public static List<String> getDatabases() {
      return databases;
   }

   public static int getMWSRConfigCount() {
      return dbConfigCount;
   }

   public static Properties getDBProps(DataObject dsDO) throws Exception {
      Properties props = new Properties();
      Row dsRow = dsDO.getRow("DataSource");
      Row dsAdapterRow = dsDO.getRow("DBAdapter");
      String url = (String)dsAdapterRow.get(4);
      props.setProperty("url", url);
      String userName = (String)dsAdapterRow.get(5);
      props.setProperty("username", userName);
      String password = (String)dsAdapterRow.get(6);
      if (password == null) {
         password = "";
      }

      props.setProperty("password", password);
      String driverName = (String)dsAdapterRow.get(3);
      props.setProperty("drivername", driverName);
      Integer minSize = (Integer)dsAdapterRow.get(8);
      if (minSize == null || minSize < 1) {
         minSize = new Integer(1);
      }

      props.setProperty("minsize", minSize.toString());
      Integer maxSize = (Integer)dsAdapterRow.get(9);
      if (maxSize == null || maxSize < 1) {
         maxSize = new Integer(5);
      }

      props.setProperty("maxsize", maxSize.toString());
      String transIsolationLevel = dsAdapterRow.get(7) != null ? (String)dsAdapterRow.get(7) : "TRANSACTION_READ_COMMITTED";
      props.setProperty("transaction_isolation", transIsolationLevel);
      String sqlGenClass = (String)dsAdapterRow.get(2);
      props.setProperty("sqlgenerator", sqlGenClass);
      String dsName = (String)dsRow.get(2);
      props.setProperty("DSName", dsName);
      String dbadapterClass = (String)dsRow.get(3);
      props.setProperty("dbadapter", dbadapterClass);
      Object isActive = dsRow.get("ISACTIVE");
      if (isActive != null) {
         props.setProperty("isactive", isActive.toString());
      }

      return props;
   }

   public static DBAdapter createDBAdapter(Properties props) throws Exception {
      String dbAdapterClass = props.getProperty("dbadapter");
      String sqlGenClass = props.getProperty("sqlgenerator");
      DBAdapter dbadap = (DBAdapter)Thread.currentThread().getContextClassLoader().loadClass(dbAdapterClass).newInstance();
      if (sqlGenClass != null && !sqlGenClass.equals("")) {
         SQLGenerator sqlGen = (SQLGenerator)Thread.currentThread().getContextClassLoader().loadClass(sqlGenClass).newInstance();
         dbadap.setSQLGenerator(sqlGen);
         sqlGen.setKey(getConfigurationValue("ECTag"));
      }

      return dbadap;
   }

   public static DBAdapter createMultiDBAdapters() throws Exception {
      DBAdapter wDBAdapter = new WrappedDBAdapter();

      for (String db : databases) {
         Properties adapterProps = getConfigurationProps(db);
         adapterProps.setProperty("DSName", "RelationalAPI");
         ((WrappedDBAdapter)wDBAdapter).addDBAdapter(createDBAdapter(adapterProps));
      }

      return wDBAdapter;
   }

   public static ArchiveAdapter createArchiveAdapter(Properties props) throws Exception {
      String arcAdapterClass = props == null
         ? "com.adventnet.db.archive.DefaultArchiveAdapter"
         : props.getProperty("archiveadapter", "com.adventnet.db.archive.DefaultArchiveAdapter");
      String storageAdapterClass = props != null ? props.getProperty("storageadapter") : null;
      OUT.log(Level.INFO, "Archive Adapter class ::: {0}", arcAdapterClass);
      OUT.log(Level.INFO, "Storage Adapter class ::: {0}", storageAdapterClass);
      ArchiveAdapter arcAdap = (ArchiveAdapter)Thread.currentThread().getContextClassLoader().loadClass(arcAdapterClass).newInstance();
      if (storageAdapterClass != null && !storageAdapterClass.equals("")) {
         StorageAdapter storegeAdapter = (StorageAdapter)Thread.currentThread().getContextClassLoader().loadClass(storageAdapterClass).newInstance();
         arcAdap.setStorageAdapter(storegeAdapter);
      }

      return arcAdap;
   }

   public static String getDBParamsFilePath() {
      String confCustomPath = Configuration.getString("databaseparams.file");
      String sysCustomPath = System.getProperty("databaseparams.file");
      String customPath = sysCustomPath != null && !sysCustomPath.isEmpty() ? sysCustomPath : confCustomPath;
      if (customPath != null) {
         OUT.log(Level.INFO, "Reading {0} ", customPath);
         return customPath;
      } else {
         String dbName = getConfigurationValue("DBName");
         String path = server_home + File.separator + "conf" + File.separator;
         String dbSpecificFilePath = path + dbName + "_database_params.conf";
         String defaultFilePath = path + "database_params.conf";
         if (new File(dbSpecificFilePath).exists()) {
            OUT.log(Level.INFO, "Reading {0} ", dbSpecificFilePath);
            return dbSpecificFilePath;
         } else {
            OUT.log(Level.INFO, "Reading {0} ", defaultFilePath);
            return defaultFilePath;
         }
      }
   }

   public static Properties getDBProps(String propFileName) throws Exception {
      if (!new File(propFileName).exists()) {
         return dbProps;
      } else {
         FileInputStream fis = new FileInputStream(new File(propFileName));
         Properties props = new Properties();
         props.load(fis);
         fis.close();
         String url = props.getProperty("url");
         if (url.indexOf("${product.home}") >= 0) {
            String replaceStr = new File(server_home).getCanonicalPath();
            replaceStr = replaceStr.replaceAll("\\\\", "/");
            url = url.replaceAll("\\$\\{product.home\\}", replaceStr);
         }

         props.setProperty("url", url);
         String userName = props.getProperty("username");
         String password = props.getProperty("password");
         String superuserPassword = props.getProperty("superuser_pass");
         password = getDBPassword(props);
         password = password == null ? "" : password;
         props.setProperty("password", password);
         if (superuserPassword != null) {
            props.setProperty("superuser_pass", PersistenceUtil.getDBPasswordProvider().getPassword(superuserPassword));
         }

         props.setProperty("drivername", Configuration.getString("drivername", props.getProperty("drivername")));
         int minSize = props.getProperty("minsize") != null ? Integer.parseInt(props.getProperty("minsize")) : 1;
         if (minSize == 1) {
            props.setProperty("minsize", String.valueOf(minSize));
         }

         int maxSize = props.getProperty("maxsize") != null ? Integer.parseInt(props.getProperty("maxsize")) : 5;
         if (maxSize == 5) {
            props.setProperty("maxsize", String.valueOf(maxSize));
         }

         if (props.getProperty("transaction_isolation") != null) {
            getIsolationLevel(props.getProperty("transaction_isolation"));
         } else {
            byte var10000 = 2;
         }

         return props;
      }
   }

   public static DataObject getDataSourceDO(Properties props) throws Exception {
      DataObject dsDO = new WritableDataObject();
      Row dsRow = new Row("DataSource");
      dsRow.set(2, "default");
      dsRow.set(3, props.getProperty("dbadapter"));
      dsRow.set(4, "Default DataSource.");
      dsDO.addRow(dsRow);
      Row dsAdapterRow = new Row("DBAdapter");
      dsAdapterRow.set(1, dsRow.get(1));
      dsAdapterRow.set(2, props.getProperty("sqlgenerator"));
      dsAdapterRow.set(3, props.getProperty("drivername"));
      dsAdapterRow.set(4, props.getProperty("url"));
      dsAdapterRow.set(5, props.getProperty("username"));
      dsAdapterRow.set(6, props.getProperty("password"));
      dsAdapterRow.set(9, new Integer(props.getProperty("maxsize")));
      dsAdapterRow.set(8, new Integer(props.getProperty("minsize")));
      dsAdapterRow.set(7, new Integer(getIsolationLevel(props.getProperty("transaction_isolation"))));
      dsDO.addRow(dsAdapterRow);
      return dsDO;
   }

   public static synchronized void initialize(String confFileDir) throws Exception {
      loadPersistenceConfigurations();
      initializeDBAndPers(confFileDir);
   }

   public static void initialize(ConfigurationParser parser) throws Exception {
      dbProps = parser.getDBProperties();
      initialize((String)null);
   }

   public static void initializeDBAndDBProps(ConfigurationParser parser) throws Exception {
      dbProps = parser.getDBProperties();
      initializeDB(null);
   }

   public static void initializeDBAndPers(String confFileDir) throws Exception {
      if (!isInitialized) {
         try {
            initializeDB(confFileDir);
         } catch (Exception var4) {
            Exception newException = new Exception("Exception while initializing DB.");
            newException.initCause(var4);
            throw newException;
         }

         try {
            initializePersistence();
         } catch (Exception var3) {
            Exception newException = new Exception("Exception while initializing Persistence Module.");
            newException.initCause(var3);
            throw newException;
         }

         isInitialized = true;
         ds = null;
         dbadapter = null;
      }
   }

   public static synchronized void initializeRelationalAPI(String confFileDir) throws Exception {
      loadPersistenceConfigurations();
      onSAS = getConfigurationValue("onSAS").equalsIgnoreCase("true");
      if (!onSAS) {
         FileInputStream fis = null;
         Properties props = new Properties();

         try {
            File file = new File(getDBParamsFilePath());
            if (file.exists()) {
               fis = new FileInputStream(file);
               props.load(fis);
               fis.close();
            }
         } catch (FileNotFoundException var17) {
            throw var17;
         } finally {
            if (fis != null) {
               fis.close();
            }
         }

         databases.clear();
         if (getConfigurationValue("EnableMWSR") != null && getConfigurationValue("EnableMWSR").equals("true")) {
            if (getConfigurationValue("DSAdapter").equals("mds")) {
               printErrorMsgAndHalt("MDS cannot be enabled when MWSR is enabled.");
            }

            databases.add(getConfigurationValue("DSAdapter"));
            if (Configuration.getBoolean("development.mode")) {
               if (props.containsKey("postgres.url")) {
                  if (getConfigurationValue("DSAdapter").equals("postgres")) {
                     printErrorMsgAndHalt(
                        "Postgres is a default database. So the paramaters for that database will be taken from properties url,username and so on. There should not be any additional properties for postgres like 'postgres.url', 'postgres.username' and so on."
                     );
                  } else {
                     databases.add("postgres");
                  }
               }

               if (props.containsKey("mysql.url")) {
                  if (getConfigurationValue("DSAdapter").equals("mysql")) {
                     printErrorMsgAndHalt(
                        "Mysql is a default database. So the paramaters for that database will be taken from properties url,username and so on. There should not be any additional properties for mysql like 'mysql.url', 'mysql.username' and so on."
                     );
                  } else {
                     databases.add("mysql");
                  }
               }

               if (props.containsKey("mssql.url")) {
                  if (getConfigurationValue("DSAdapter").equals("mssql")) {
                     printErrorMsgAndHalt(
                        "Mssql is a default database. So the paramaters for that database will be taken from properties url,username and so on. There should not be any additional properties for mssql like 'mssql.url', 'mssql.username' and so on."
                     );
                  } else {
                     databases.add("mssql");
                  }
               }
            } else {
               OUT.log(Level.SEVERE, "Development mode should be set while using MWSR");
               ConsoleOut.println("Development mode should be set while using MWSR");
               System.exit(1);
            }
         } else if (getConfigurationValue("DSAdapter").equals("mds")) {
            databases.add(getConfigurationProps("DataSourcePlugIn").getProperty("DefaultDSAdapter"));
         } else {
            databases.add(getConfigurationValue("DSAdapter"));
         }

         DCManager.initialize();
      }

      OUT.log(Level.INFO, "Loading UDTs from directory :: {0}", server_home + File.separator + "conf" + File.separator + "udt");
      DataTypeManager.initialize(null);
      dbConfigCount = databases.size();
      DataDictionaryParser.setValueForOnSAS(onSAS);
      DataDictionaryParser.setTablesWithoutUVGColsInPK(getConfigurationList("TablesWithoutUVGColsInPK"));
      loadDBParams();
      String dataSourcePlugInClass = null;
      Properties dataSourceProps = getConfigurationProps("DataSourcePlugIn");
      Properties backupRestoreProps = getConfigurationProps("BackupRestore");
      String config = getConfigurationValue("MonitoringConfiguration");
      String adapterType = getConfigurationValue("DSAdapter");
      MultiDSUtil.setDefaultDB(adapterType);
      Properties adapterProps = getConfigurationProps(adapterType);
      adapterProps.setProperty("DSName", "RelationalAPI");
      dbProps.putAll(adapterProps);
      if (getConfigurationValue("EnableMWSR") != null && getConfigurationValue("EnableMWSR").equals("true")) {
         dataSourcePlugInClass = getConfigurationValue("MWSRDataSourcePlugIn");
      } else {
         dataSourcePlugInClass = getConfigurationValue("DataSourcePlugIn");
      }

      if (getConfigurationValue("EnableMWSR") == null || !getConfigurationValue("EnableMWSR").equals("true") || DBMigrationUtil.isDBMigrationRunning()) {
         dbadapter = createDBAdapter(adapterProps);
      } else if (Configuration.getBoolean("development.mode")) {
         dbadapter = createMultiDBAdapters();
      } else {
         OUT.log(Level.SEVERE, "Development mode should be set to true while using MWSR");
         ConsoleOut.println("Development mode should be set to true while using MWSR");
         System.exit(1);
      }

      if (dbProps.getProperty("exceptionsorterclassname") == null) {
         dbProps.setProperty("exceptionsorterclassname", dbadapter.getDBSpecificExceptionSorterName());
      }

      String url = dbProps.getProperty("url");
      if (url.contains("$port")) {
         url = getTemplatesReplacedUrl(dbProps);
      }

      Map map = dbadapter.splitConnectionURL(url);
      if (StringUtils.isEmpty(dbProps.getProperty("host"))) {
         dbProps.setProperty("host", (String)map.get("Server"));
      }

      if (dataSourceProps != null) {
         dbProps.putAll(dataSourceProps);
      }

      if (backupRestoreProps != null) {
         dbProps.putAll(backupRestoreProps);
      }

      dbProps.setProperty("DSAdapter", adapterType);
      PersistenceInitializer.dsPlugIn = createDataSourcePlugIn(dataSourcePlugInClass, dbProps);
      isMDS = PersistenceInitializer.dsPlugIn instanceof MDSDataSourcePlugIn;
      DataAccess.setTransactionManager(PersistenceInitializer.dsPlugIn.getTxManager());
      ds = PersistenceInitializer.dsPlugIn.getDataSource();
      ArchiveAdapter archiveAdap = createArchiveAdapter(getConfigurationProps("archive"));
      Properties confProps = new Properties();
      String isStream = confNameVsValue.get("StreamingResultSet") != null ? confNameVsValue.get("StreamingResultSet") : "true";
      confProps.setProperty("StreamingResultSet", isStream);
      relationalapi = new RelationalAPI(dbadapter, ds, archiveAdap, confProps);
      String dbchClassName = getConfigurationValue("DBCrashHandler");
      if (dbchClassName != null) {
         relationalapi.setDBCrashHandlerClassName(dbchClassName);
         OUT.log(Level.SEVERE, "DBCrashHandler [{0}] has been set to RelationalAPI.", dbchClassName);
      }

      DataSourceManager.addDataSource("RelationalAPI", ds, dbadapter, PersistenceInitializer.dsPlugIn);
      dbadapter.initialize(dbProps);
      new SQLStringAPI(dbadapter.getSQLModifier());
      if (!DSUtil.setDSPlugIn(PersistenceInitializer.dsPlugIn)) {
         throw new Exception("DataSourcePlugIn is already initialized");
      } else {
         OUT.log(Level.INFO, "DataSourcePlugIn is initialized successfully");
         DataSourceManager.initializeDSTypes(dbProps);
         if (DataSourceManager.isDataSourceTypeDefined("additional")) {
            Properties additionalDataSourceProps = getConfigurationProps("AdditionalDataSources");
            String dsPlugIn = additionalDataSourceProps != null && additionalDataSourceProps.getProperty("additional") != null
               ? additionalDataSourceProps.getProperty("additional")
               : "com.zoho.mickey.datasource.AdditionalDataSourcePlugIn";
            DataSourceManager.addAdditionalDataSources("additional", dbProps, dsPlugIn);
         }
      }
   }

   public static synchronized void initializeDB(String confFileDir) throws Exception {
      initializeRelationalAPI(confFileDir);
      startDB();
      if (Configuration.getString("useAvailableDBPort", "false").equals("true")) {
         ArchiveAdapter archiveAdap = createArchiveAdapter(getConfigurationProps("archive"));
         Properties confProps = new Properties();
         String isStream = confNameVsValue.get("StreamingResultSet") != null ? confNameVsValue.get("StreamingResultSet") : "true";
         confProps.setProperty("StreamingResultSet", isStream);
         relationalapi = new RelationalAPI(dbadapter, ds, archiveAdap, confProps);
         DataSourceManager.addDataSource("RelationalAPI", ds, dbadapter, dsPlugIn);
         dbadapter.initialize(dbProps);
      }

      DataAccess.setDataSource(ds);
      checkAndPrepareDatabase(dbadapter, ds);
      dbadapter.logDatabaseDetails();
   }

   public static void checkAndPrepareDatabase(DBAdapter dbadapter, DataSource ds) throws Exception {
      dbadapter.checkDBStatus(getTemplatesReplacedUrl(dbadapter.getDBProps()));
      Connection conn = null;

      try {
         conn = ds.getConnection();
         dbadapter.prepareDatabase(conn);
      } finally {
         try {
            if (conn != null) {
               conn.close();
            }
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      }
   }

   private static void initializePersistence() throws Exception {
      if (onSAS()) {
         try {
            URL dynValURL = DataDictionary.class.getResource("conf/dynamic-value-handlers.xml");
            DynamicValueHandlerRepositry dynValRep = new DynamicValueHandlerRepositry();
            dynValRep.parse(dynValURL);
            MetaDataUtil.loadSchemaTemplates("Persistence");
            List<String> moduleNames = getModuleNames();
            List<URL> listOfExtendedDDFiles = new ArrayList<>();

            for (String moduleName : moduleNames) {
               File confFilePath = new File(server_home + File.separator + "conf" + File.separator + moduleName + File.separator + "extended_dd.attr");
               if (confFilePath.exists() && confFilePath.isFile()) {
                  listOfExtendedDDFiles.add(new URL(URLDecoder.decode(confFilePath.toURI().toURL().toExternalForm(), "UTF-8")));
               }
            }

            MetaDataUtil.loadCustomAttributes(listOfExtendedDDFiles, true, true);
            URL metaDDURL = DataDictionary.class.getResource("conf/meta-dd.xml");
            DataDictionary metaDD = MetaDataAccess.loadDataDictionary(metaDDURL, false);
            URL persDDURL = DataDictionary.class.getResource("conf/data-dictionary.xml");
            DataDictionary persDD = MetaDataAccess.loadDataDictionary(persDDURL, false);
            Connection c = null;

            try {
               c = RelationalAPI.getInstance().getConnection();
               List tables = RelationalAPI.getInstance().getDBAdapter().getTables(c);
               coldStart = !tables.contains("ServerStatus") && !tables.contains("serverstatus");
            } finally {
               if (c != null) {
                  c.close();
               }
            }

            String udtLocation = server_home + File.separator + "conf" + File.separator + "udt";
            OUT.log(Level.INFO, "Loading UDTs from directory :: {0}", udtLocation);
            DataTypeManager.initialize(null);

            try {
               c = RelationalAPI.getInstance().getConnection();
            } finally {
               try {
                  if (c != null) {
                     c.close();
                  }
               } catch (Exception var49) {
                  OUT.log(Level.SEVERE, "{0}", (Throwable)var49);
               }
            }

            if (isColdStart()) {
               DataAccess.createTables(metaDD.getName());
               DataAccess.createTables(persDD.getName());
            }

            initializeSeqGenerator();
            initializePreprocessor();
            preprocess.preReady();
            SchemaBrowserUtil.setReady(true);
            preprocess.postReady();
            preprocess.preMetaDataFetch();
            if (isColdStart()) {
               String[] names = MetaDataUtil.getAllDataDictionarNames();

               for (int i = 0; i < names.length; i++) {
                  DataDictionary dataDic = MetaDataUtil.getDataDictionary(names[i]);

                  try {
                     SchemaBrowserUtil.addSBApplicationsForDD(dataDic);
                  } catch (Exception var52) {
                     OUT.log(Level.INFO, "Error while populating Schema data during persistence initialization :" + var52, (Throwable)var52);
                     throw var52;
                  }
               }
            }

            preprocess.postMetaDataFetch();
            preprocess.prePersonalityFetch();
            URL persURL = DataDictionary.class.getResource("conf/personality-configuration.xml");
            DataObject pcDO = PersonalityConfigurationUtil.initializePersonalityConfiguration(persDD.getName(), persURL);
            if (isColdStart()) {
               List<String> idxTabNames = new ArrayList<>();
               Iterator idxTbIterator = pcDO.getRows("TableDetails");

               while (idxTbIterator.hasNext()) {
                  Row row = (Row)idxTbIterator.next();
                  String tableName = (String)row.get("TABLE_NAME");
                  idxTabNames.add(tableName);
               }

               DataAccess.createTables(idxTabNames);
            }

            preprocess.postPersonalityFetch();
         } catch (Exception var56) {
            OUT.log(Level.SEVERE, "transaction has rolled back since error has encountered : ", (Throwable)var56);
            OUT.log(Level.INFO, "transaction has rolled back since error has encountered");
            throw var56;
         }

         createSchema = new CreateSchema();
         Operation.setOperationHandler("OperationHandler");
         loadErrorCodes(new File(server_home + File.separator + "conf" + File.separator + "Persistence" + File.separator + "error-codes.xml").getAbsolutePath());
      } else {
         try {
            URL dynValURL = DataDictionary.class.getResource("conf/dynamic-value-handlers.xml");
            DynamicValueHandlerRepositry dynValRep = new DynamicValueHandlerRepositry();
            dynValRep.parse(dynValURL);
            MetaDataUtil.loadSchemaTemplates("Persistence");
            List<String> moduleNames = getModuleNames();
            List<URL> listOfExtendedDDFiles = new ArrayList<>();

            for (String moduleNamex : moduleNames) {
               File confFilePath = new File(server_home + File.separator + "conf" + File.separator + moduleNamex + File.separator + "extended_dd.attr");
               if (confFilePath.exists() && confFilePath.isFile()) {
                  listOfExtendedDDFiles.add(new URL(URLDecoder.decode(confFilePath.toURI().toURL().toExternalForm(), "UTF-8")));
               }
            }

            MetaDataUtil.loadCustomAttributes(listOfExtendedDDFiles, true, true);
            URL metaDDURL = DataDictionary.class.getResource("conf/meta-dd.xml");
            DataDictionary metaDD = MetaDataAccess.loadDataDictionary(metaDDURL, false);
            Connection c = null;

            try {
               c = RelationalAPI.getInstance().getConnection();
               coldStart = !RelationalAPI.getInstance().getDBAdapter().isTablePresentInDB(c, null, "SeqGenState");
            } finally {
               try {
                  if (c != null) {
                     c.close();
                  }
               } catch (Exception var48) {
                  var48.printStackTrace();
               }
            }

            String persDDName = null;
            if (!isColdStart()) {
               loadModule("Persistence");
               URL persURL = DataDictionary.class.getResource("conf/personality-configuration.xml");
               OUT.log(Level.INFO, "persURL :: {0}", persURL);
               PersonalityConfigurationUtil.initializePersonalityConfiguration("Persistence", persURL);
               initializeSeqGenerator();
               initializePreprocessor();
            } else {
               URL persDDURL = DataDictionary.class.getResource("conf/data-dictionary.xml");
               DataDictionary persDD = MetaDataAccess.loadDataDictionary(persDDURL, false);
               persDDName = persDD.getName();
               if (ConcurrentStartupUtil.isConcurrentTableCreation()) {
                  OUT.log(Level.FINER, "Parallely creating persistence tables");
                  ConcurrentStartupUtil.createTables(metaDD.getName());
                  ConcurrentStartupUtil.createTables(persDD.getName());
               } else {
                  DataAccess.createTables(metaDD.getName());
                  DataAccess.createTables(persDD.getName());
               }

               initializeSeqGenerator();
               initializePreprocessor();
               if (null != preprocess) {
                  preprocess.preReady();
               }

               SchemaBrowserUtil.setReady(true);
               if (null != preprocess) {
                  preprocess.postReady();
                  preprocess.preMetaDataFetch();
               }

               String[] names = MetaDataUtil.getAllDataDictionarNames();

               for (int i = 0; i < names.length; i++) {
                  DataDictionary dataDic = MetaDataUtil.getDataDictionary(names[i]);
                  DataAccess.getTransactionManager().begin();

                  try {
                     DataAccess.addDataDictionary(dataDic);
                     DataAccess.getTransactionManager().commit();
                  } catch (Exception var50) {
                     OUT.log(Level.INFO, "Error while populating Schema data during persistence initialization :: {0} ", new Object[]{var50});
                     DataAccess.getTransactionManager().rollback();
                     throw var50;
                  }
               }

               if (null != preprocess) {
                  preprocess.postMetaDataFetch();
                  preprocess.prePersonalityFetch();
               }

               URL persURL = DataDictionary.class.getResource("conf/personality-configuration.xml");
               DataObject pcDO = PersonalityConfigurationUtil.initializePersonalityConfiguration(persDD.getName(), persURL);
               if (onSAS() && isColdStart()) {
                  List<String> idxTabNames = new ArrayList<>();
                  Iterator idxTbIterator = pcDO.getRows("TableDetails");

                  while (idxTbIterator.hasNext()) {
                     Row row = (Row)idxTbIterator.next();
                     String tableName = (String)row.get("TABLE_NAME");
                     idxTabNames.add(tableName);
                  }

                  DataAccess.createTables(idxTabNames);
               }

               if (null != preprocess) {
                  preprocess.postPersonalityFetch();
               }
            }
         } catch (Exception var54) {
            var54.printStackTrace();
            OUT.log(Level.INFO, "transaction has rolled back since error has encountered");
            throw var54;
         }

         initializeCreateSchema();
         Operation.setOperationHandler("OperationHandler");
         loadErrorCodes(new File(server_home + File.separator + "conf" + File.separator + "Persistence" + File.separator + "error-codes.xml").getAbsolutePath());
      }
   }

   public static List<String> getModuleNames() throws SAXException, IOException, ParserConfigurationException {
      List<String> moduleNames = new ArrayList<>();
      File moduleXml = new File(server_home + File.separator + "conf" + File.separator + "module.xml");
      Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(moduleXml);
      NodeList nList = doc.getDocumentElement().getChildNodes();
      TreeMap<Integer, String> moduleOrderVsModuleName = new TreeMap<>();

      for (int temp = 0; temp < nList.getLength(); temp++) {
         Node nNode = nList.item(temp);
         if (nNode.getNodeType() == 1) {
            Element eElement = (Element)nNode;
            moduleOrderVsModuleName.put(Integer.parseInt(eElement.getAttribute("moduleorder")), eElement.getAttribute("modulename"));
         }
      }

      for (Integer key : moduleOrderVsModuleName.keySet()) {
         moduleNames.add(moduleOrderVsModuleName.get(key));
      }

      return moduleNames;
   }

   public static void loadErrorCodes(String absoluteFilePath) throws DataAccessException {
      OUT.log(Level.INFO, "Going to loadErrorCodes :: [{0}]", absoluteFilePath);
      DataObject errorCodesDO = null;

      try {
         errorCodesDO = Xml2DoConverter.transform(absoluteFilePath);
         ((WritableDataObject)errorCodesDO).clearOperations();
         OUT.log(Level.FINE, "errorCodesDO :: {0}", errorCodesDO);
      } catch (Exception var11) {
         var11.printStackTrace();
         throw new DataAccessException(var11);
      }

      List<String> tableNames = errorCodesDO.getTableNames();
      if (tableNames.contains("AdventNetErrorCode")) {
         for (String errCodeTbName : ERRORCODETABLENAMES) {
            if (!ERRORCODETABLENAMES.contains(errCodeTbName)) {
               OUT.log(Level.WARNING, "Ignoring to process the tableName :: [{0}]", errCodeTbName);
            } else {
               Map<Object, ErrorCodes.AdventNetErrorCode> errorCodeMap = ErrorCodes.errorCodesMap.get(errCodeTbName);
               if (errorCodeMap == null) {
                  errorCodeMap = new HashMap<>();
                  ErrorCodes.errorCodesMap.put(errCodeTbName, errorCodeMap);
               }

               Iterator iterator = errorCodesDO.getRows(errCodeTbName);

               while (iterator.hasNext()) {
                  Row row = (Row)iterator.next();
                  Integer advErrorCode = (Integer)errorCodesDO.getRow("AdventNetErrorCode", row).get(2);
                  Object dbSpecErrCode = row.get("ERRORCODE");
                  ErrorCodes.AdventNetErrorCode ae = null;
                  if ("AdventNetErrorCode".equals(errCodeTbName)) {
                     ae = new ErrorCodes.AdventNetErrorCode();
                     ae.errorCode = advErrorCode;
                     ae.errorMessage = (String)errorCodesDO.getRow("AdventNetErrorCode", row).get(4);
                     ae.errorString = (String)errorCodesDO.getRow("AdventNetErrorCode", row).get(3);
                     if (ErrorCodes.advErrStr_Vs_ErrCode.get(ae.errorString) != null) {
                        OUT.log(Level.SEVERE, "Already an AdventNetErrorcode [{0}] has been defined, hence over-writing it", dbSpecErrCode);
                     }

                     ErrorCodes.advErrStr_Vs_ErrCode.put(ae.errorString, ae);
                  } else {
                     ae = ErrorCodes.getErrorCodeMap("AdventNetErrorCode").get(advErrorCode);
                  }

                  if (errorCodeMap.containsKey(dbSpecErrCode)) {
                     OUT.log(Level.SEVERE, "Already an errorcode [{0}] has been defined, hence over-writing it", dbSpecErrCode);
                  }

                  errorCodeMap.put(dbSpecErrCode, ae);
               }
            }
         }
      } else {
         OUT.log(Level.WARNING, "This dataObject :: {0} does not contain any AdventNetErrorCode row entries, hence it is ignored.", errorCodesDO);
      }

      OUT.log(Level.INFO, "ErrorCodes :: {0}", ErrorCodes.errorCodesMap);
   }

   static void initializeSeqGenerator() throws Exception {
      Properties seqGenProps = getConfigurationProps("SeqGenTypeVsClass");
      SequenceGeneratorRepository.put("INTEGER", seqGenProps.getProperty("INTEGER"));
      SequenceGeneratorRepository.put("BIGINT", seqGenProps.getProperty("BIGINT"));
   }

   static void initializeCreateSchema() {
      createSchema = new CreateSchema();
   }

   static boolean initializePreprocessor() throws Exception {
      String preprocessor = getConfigurationValue("Preprocessor");
      if (preprocessor != null && !preprocessor.equals("")) {
         preprocess = (PersistencePreprocessor)Thread.currentThread().getContextClassLoader().loadClass(preprocessor).newInstance();
         preprocess.initialize(coldStart);
         OUT.log(Level.INFO, "Preprocessor :: [{0}] has been instantiated and initialized.", preprocessor);
      } else {
         if (!onSAS()) {
            OUT.log(Level.INFO, "No Preprocessor found.");
            return false;
         }

         preprocessor = "com.adventnet.persistence.PersistencePreprocessorImpl";
         OUT.log(Level.INFO, "No Preprocessor found. so : using the default." + preprocessor);
         preprocess = (PersistencePreprocessor)Thread.currentThread().getContextClassLoader().loadClass(preprocessor).newInstance();
         preprocess.initialize(coldStart);
      }

      return true;
   }

   private static void decryptPersistenceConfigurationParams() throws Exception {
      if (confNameVsProps.containsKey("mssql")) {
         Properties decryptedProps = new Properties();
         Properties sqlProps = confNameVsProps.get("mssql");

         for (Object sqlProp : sqlProps.keySet()) {
            String propValue = sqlProps.getProperty((String)sqlProp);
            if (PersistenceUtil.getEncryptedSqlServerProps().contains(sqlProp)) {
               decryptedProps.setProperty((String)sqlProp, CryptoUtil.decrypt(propValue));
            } else {
               decryptedProps.setProperty((String)sqlProp, propValue);
            }
         }

         confNameVsProps.put("mssql", decryptedProps);
      }

      for (String propName : confNameVsValue.keySet()) {
         if (PersistenceUtil.getEncryptedConfigurations().contains(propName)) {
            String propValue = confNameVsValue.get(propName);
            if (null != propValue) {
               confNameVsValue.put(propName, CryptoUtil.decrypt(propValue.toString()));
            }
         }
      }
   }

   public static void loadDBParams() throws Exception {
      onSAS = getConfigurationValue("onSAS").equalsIgnoreCase("true");
      if (!onSAS) {
         String dbParamsFileName = getDBParamsFilePath();
         dbProps = getDBProps(dbParamsFileName);
      } else {
         dbProps = getDBProps();
      }

      dbProps.setProperty("DSName", "default");
      OUT.log(Level.INFO, "Driver Name :: {0}", dbProps.getProperty("drivername"));
      OUT.log(Level.INFO, "Connection URL :: {0}", dbProps.getProperty("url"));
      OUT.log(Level.INFO, "Username :: {0}", dbProps.getProperty("username"));
      OUT.log(Level.INFO, "Min Size :: {0}", dbProps.getProperty("minsize"));
      OUT.log(Level.INFO, "Max Size :: {0}", dbProps.getProperty("maxsize"));
      OUT.log(Level.INFO, "Transaction Isolation :: {0}", dbProps.getProperty("transaction_isolation"));
   }

   static void loadPersistenceForSqlCreation() throws Exception {
      loadPersistenceConfigurations(Configuration.getString("app.home") + "/conf/Persistence/persistence-configurations.xml");
   }

   public static void loadPersistenceConfigurations() throws Exception {
      String fileName = server_home + "/conf/Persistence/persistence-configurations.xml";
      ConfigurationParser parser = new ConfigurationParser(fileName);
      loadPersistenceConfigurations(parser);
   }

   public static void loadPersistenceConfigurations(ConfigurationParser parser) throws Exception {
      try {
         confNameVsValue.putAll(parser.getConfigurationValues());
         confNameVsProps.putAll(parser.getConfigurationProps());
         confNameVsList.putAll(parser.getConfigurationList());
         loadEnDecryptInstances();
         Properties props = getConfigurationProps(getConfigurationValue("DBName"));
         if (!props.containsKey("dbadapter") || !props.containsKey("sqlgenerator")) {
            throw new IllegalArgumentException(
               "dbadapter/sqlgenerator entries are missing. You may have mentioned replace=\"true\" in extended configuration file and missed dbadapter/sqlgenerator entries in it"
            );
         }

         decryptPersistenceConfigurationParams();
         if (confNameVsValue.get("onSAS") == null) {
            confNameVsValue.put("onSAS", "false");
         }

         if (confNameVsValue.get("segmented") == null) {
            confNameVsValue.put("segmented", "false");
         }

         if (confNameVsValue.get("ReadOnly") == null) {
            confNameVsValue.put("ReadOnly", "false");
         }

         if (Configuration.getString("StartDBServer") == null || Configuration.getString("StartDBServer").equals("")) {
            System.setProperty("StartDBServer", confNameVsValue.get("StartDBServer"));
         }

         OperationHandlerConfiguration.load(parser);
      } catch (Exception var2) {
         OUT.log(Level.WARNING, "Problem while reading persistence-configuration.xml", (Throwable)var2);
      }
   }

   static void loadPersistenceConfigurations(String fileName) throws Exception {
      try {
         ConfigurationParser parser = new ConfigurationParser(fileName);
         confNameVsValue.putAll(parser.getConfigurationValues());
         confNameVsProps.putAll(parser.getConfigurationProps());
         confNameVsList.putAll(parser.getConfigurationList());
         Object cryptClass = confNameVsValue.get("cryptClass");
         if (null == cryptClass) {
            cryptClass = "com.zoho.framework.utils.crypto.EnDecryptImpl";
         }

         if (null != cryptClass) {
            EnDecrypt cryptInstance = EnDecryptUtil.newEnDecryptInstance((String)cryptClass);
            CryptoUtil.setEnDecryptInstance(cryptInstance);
            decryptPersistenceConfigurationParams(confNameVsValue);
         }

         if (confNameVsValue.get("onSAS") == null) {
            confNameVsValue.put("onSAS", "false");
         }

         if (Configuration.getString("StartDBServer") == null || Configuration.getString("StartDBServer").equals("")) {
            System.setProperty("StartDBServer", confNameVsValue.get("StartDBServer"));
         }

         startDBServer = confNameVsValue.get("StartDBServer") == "true";
      } catch (Exception var4) {
         OUT.log(Level.WARNING, "Problem while reading persistence-configuration.xml", (Throwable)var4);
      }
   }

   private static HashSet<String> getEncryptedKeys() {
      HashSet<String> encryptedKeys = new HashSet<>();
      encryptedKeys.add("ECTag");
      encryptedKeys.add("masterkey.password");
      encryptedKeys.add("certificate.name");
      encryptedKeys.add("certificate.subject");
      encryptedKeys.add("symmetrickey.name");
      return encryptedKeys;
   }

   private static void decryptPersistenceConfigurationParams(HashMap confMap) throws Exception {
      for (Object prop : confMap.keySet()) {
         String propName = prop.toString();
         if (ENCRYPTEDKEYS.contains(propName)) {
            String propValue = (String)confMap.get(prop);
            if (null != propValue) {
               confMap.put(propName, CryptoUtil.decrypt(propValue));
            }
         }
      }
   }

   private static void loadEnDecryptInstances() throws Exception {
      try {
         String defaultCryptClass = "com.zoho.framework.utils.crypto.EnDecryptAES256Impl";
         String defaultAlgo = "aes256";
         String cryptAlgo = confNameVsValue.get("cryptAlgo");
         cryptAlgo = cryptAlgo == null ? defaultAlgo : cryptAlgo;
         if (cryptAlgo.equals("des")) {
            throw new IllegalArgumentException("DES Algorithm not supported");
         }

         Properties cryptClasses = confNameVsProps.get("cryptClass");
         String cryptClass = cryptClasses == null ? defaultCryptClass : cryptClasses.getProperty(cryptAlgo);
         if (null == cryptClass) {
            cryptClass = defaultCryptClass;
            cryptAlgo = defaultAlgo;
         }

         confNameVsValue.put("cryptAlgo", cryptAlgo);
         EnDecryptUtil.initializeEnDecryption();
         EnDecrypt cryptInstance = EnDecryptUtil.newEnDecryptInstance(cryptClass);
         CryptoUtil.setEnDecryptInstance(cryptInstance);
      } catch (Exception var6) {
         OUT.log(Level.WARNING, "Problem while initializing EnDecrypt instances", (Throwable)var6);
      }
   }

   private static boolean reInitDSPlugin() throws Exception {
      if (!System.getProperty("generate.dbparams", "false").equals("true") && !System.getProperty("ha.dbparams.updated", "false").equals("true")) {
         return false;
      } else {
         String dbParamsFileName = getDBParamsFilePath();
         Properties props = getDBProps(dbParamsFileName);
         dbProps.putAll(props);
         dsPlugIn.initialize(dbProps);
         ds = dsPlugIn.getDataSource();
         DataSourceManager.removeDataSource("RelationalAPI");
         DataSourceManager.addDataSource("RelationalAPI", ds, dbadapter, dsPlugIn);
         dbadapter.initialize(dbProps);
         ArchiveAdapter archiveAdap = createArchiveAdapter(getConfigurationProps("archive"));
         Properties confProps = new Properties();
         String isStream = confNameVsValue.get("StreamingResultSet") != null ? confNameVsValue.get("StreamingResultSet") : "true";
         confProps.setProperty("StreamingResultSet", isStream);
         relationalapi = new RelationalAPI(dbadapter, ds, archiveAdap, confProps);
         System.setProperty("generate.dbparams", "false");
         System.setProperty("ha.dbparams.updated", "false");
         return true;
      }
   }

   public static void startDB() throws Exception {
      startDB(dbadapter, dbProps, ds);
   }

   public static void startDB(DBAdapter dbAdapter, Properties dbProperties, DataSource dataSource) throws Exception {
      String startDB = getConfigurationValue("StartDBServer");
      if ((
            startDB == null
               || !startDB.equalsIgnoreCase("true")
               || !"true".equalsIgnoreCase(System.getProperty("StartDBServer"))
               || dbProperties.getProperty("StartDBServer") != null
         )
         && !Boolean.valueOf(dbProperties.getProperty("StartDBServer", "false"))) {
         createDestinationDataBase(dbProperties);
         if (dataSource == null && dbAdapter == null) {
            dbProperties.setProperty("DSPlugIn", DefaultDataSourcePlugIn.class.getName());
            DataSourceManager.addDataSource(dbProperties);
            dataSource = DataSourceManager.getDataSource(dbProperties.getProperty("DSName"));
            dbAdapter = (DBAdapter)DataSourceManager.getDSAdapter(dbProperties.getProperty("DSName"));
         }

         dbAdapter.checkDBStatus(getTemplatesReplacedUrl(dbProperties));
         if (Configuration.getString("check.db.version", "true").equals("true")) {
            Connection con = null;
            boolean versionChk = true;

            try {
               con = dataSource.getConnection();
               versionChk = dbAdapter.validateVersion(con);
            } catch (SQLException var23) {
               dbAdapter.handleSQLException(var23, con, false);
               throw var23;
            } finally {
               try {
                  if (con != null) {
                     con.close();
                  }
               } catch (Exception var22) {
                  OUT.log(Level.INFO, "Exception while closing connection{0}", var22.getMessage());
               }
            }

            if (!versionChk) {
               printErrorMsgAndHalt("Version Check failed");
            }
         }

         if (!AbstractRestoreHandler.doRestoreSanityTesting()) {
            throw new RuntimeException("Error while previous restore. DB is inconsistent or corrupted");
         }
      } else {
         if (!AbstractRestoreHandler.doRestoreSanityTesting()) {
            throw new RuntimeException("Error while previous restore. DB is inconsistent or corrupted");
         }

         String dbHome = dbProperties.getProperty("db.home", System.getProperty("db.home"));
         File dbFolder = new File(dbHome).getAbsoluteFile();
         if (!dbFolder.exists() || !dbFolder.isDirectory()) {
            throw new PersistenceException("No DB is bundled with this product.");
         }

         String url = getTemplatesReplacedUrl(dbProperties);
         String userName = dbProperties.getProperty("username");
         String password = dbProperties.getProperty("password");
         if (password == null || password.trim().length() == 0) {
            throw new IllegalArgumentException("Database password cannot be null / empty!!");
         }

         try {
            if (dbAdapter == null) {
               dbAdapter = createDBAdapter(dbProperties);
               dbAdapter.initialize(dbProperties);
            }

            dbAdapter.setUpDB(url, userName, password);
            if (reInitDSPlugin()) {
               dataSource = DataSourceManager.getDataSource(dbProperties.getProperty("DSName"));
               password = dbAdapter.getDBProps().getProperty("password");
               dbProperties.setProperty("password", password);
            }

            url = getTemplatesReplacedUrl(dbProperties);
            boolean createDB = dbAdapter.createDB(url, userName, password);
            if (dataSource == null) {
               dbProperties.setProperty("DSPlugIn", DefaultDataSourcePlugIn.class.getName());
               DataSourceManager.addDataSource(dbProperties);
               dataSource = DataSourceManager.getDataSource(dbProperties.getProperty("DSName"));
               dbAdapter = (DBAdapter)DataSourceManager.getDSAdapter(dbProperties.getProperty("DSName"));
            }

            if (!createDB) {
               throw new RuntimeException("Database creation failed. Stopping the Server. Please refer logs for more information");
            }

            if (Configuration.getString("check.db.version", "true").equals("true")) {
               Connection con = dataSource.getConnection();
               boolean versionChk = dbAdapter.validateVersion(con);

               try {
                  if (null != con) {
                     con.close();
                  }
               } catch (Exception var26) {
                  var26.printStackTrace();
               }

               if (!versionChk) {
                  throw new RuntimeException("Version Check failed");
               }
            }
         } catch (Exception var27) {
            String message = var27.getMessage();
            OUT.log(Level.SEVERE, message, (Throwable)var27);

            try {
               dbAdapter.shutDownDB(url, userName, password);
            } catch (Exception var25) {
               String excmessage = var25.getMessage();
               OUT.log(Level.SEVERE, excmessage, (Throwable)var25);
            }

            printErrorMsgAndHalt(message);
         }
      }
   }

   public static String getTemplatesReplacedUrl(Properties dbProperties) {
      String url = dbProperties.getProperty("url");
      String propValue = dbProperties.getProperty("host", "localhost");
      if (propValue != null) {
         url = url.replaceAll("\\$host", propValue);
      }

      propValue = dbProperties.getProperty("port");
      if (propValue != null) {
         url = url.replaceAll("\\$port", propValue);
      }

      propValue = dbProperties.getProperty("schemaname");
      if (propValue != null) {
         url = url.replaceAll("\\$dbName", propValue);
      }

      OUT.info("Template replaced url :: " + url);
      return url;
   }

   public static void stopDB() throws Exception {
      if (RelationalAPI.getInstance() != null) {
         stopDB(dbProps, RelationalAPI.getInstance().getDBAdapter());
      } else {
         OUT.info("RelationalAPI is not initialized yet..call to stopDB() fails");
      }
   }

   public static void stopDB(Properties dbProperties, DBAdapter dbAdapter) throws Exception {
      if (getConfigurationValue("StartDBServer").equalsIgnoreCase("true") && "true".equalsIgnoreCase(System.getProperty("StartDBServer"))
         || Boolean.valueOf(dbProperties.getProperty("StartDBServer", "false"))) {
         OUT.info("Going to stop the DBServer");
         String url = getTemplatesReplacedUrl(dbProperties);
         String userName = dbProperties.getProperty("username");
         String password = dbProperties.getProperty("password") != null ? dbProperties.getProperty("password") : "";
         dbAdapter.shutDownDB(url, userName, password);
      }
   }

   private static void printErrorMsgAndHalt(String msg) throws Exception {
      OUT.log(Level.SEVERE, "Problem while starting Database due to:" + msg);
      ConsoleOut.println(msg);
      throw new RuntimeException(msg);
   }

   public static boolean isColdStart() {
      return coldStart;
   }

   public static boolean onSAS() {
      return onSAS;
   }

   public static void loadModule(String moduleName, boolean loadDVH) throws Exception {
      String confFileDir = new File(server_home + "/conf/" + moduleName).getCanonicalPath();
      loadModule(moduleName, loadDVH, confFileDir);
   }

   public static void loadModule(String moduleName, boolean loadDVH, boolean loadPersonality) throws Exception {
      String confFileDir = new File(server_home + "/conf/" + moduleName).getCanonicalPath();
      loadModule(moduleName, loadDVH, confFileDir, loadPersonality);
   }

   public static void loadModule(String moduleName) throws Exception {
      loadModule(moduleName, true);
   }

   public static void loadModule(String moduleName, String moduleDir) throws Exception {
      loadModule(moduleName, true, moduleDir);
   }

   /** @deprecated */
   public static void loadModule(String moduleName, boolean loadDVH, String moduleDir) throws Exception {
      loadModule(moduleName, loadDVH, moduleDir, true);
   }

   public static void loadModule(String moduleName, boolean loadDVH, String moduleDir, boolean loadPersonality) throws Exception {
      if (!onSAS()) {
         DataDictionary dd = null;
         if (MetaDataUtil.getDataDictionary(moduleName) == null && (moduleName.equals("Persistence") || SchemaBrowserUtil.isDDExists(moduleName))) {
            dd = SchemaBrowserUtil.getDataDictionary(moduleName);
            OUT.log(Level.INFO, "loaded the module dd :: {0}", moduleName);
         }

         if (dd != null) {
            MetaDataUtil.addDataDictionaryConfiguration(dd);
         }
      }

      if (isColdStart() && onSAS()) {
         addModule(moduleName, moduleDir, null);
      } else if (onSAS() && !isColdStart()) {
         loadDD(moduleName, moduleDir);
      }

      if (!isColdStart() || !onSAS()) {
         if (loadDVH) {
            loadDVHConf(moduleDir);
         }

         if (loadPersonality) {
            loadPersonality(moduleName, moduleDir);
         }
      }
   }

   public static void addModule(String moduleName) throws Exception {
      File module = new File(server_home + "/conf/" + moduleName);
      if (module.isDirectory()) {
         String confFileDir = module.getCanonicalPath();
         addModule(moduleName, confFileDir, null);
      } else {
         throw new Exception(moduleName + " Module does not exsist in conf directory");
      }
   }

   public static void addModule(String moduleName, String existingModule) throws Exception {
      String confFileDir = new File(server_home + "/conf/" + moduleName).getCanonicalPath();
      addModule(moduleName, confFileDir, existingModule);
   }

   private static void addModule(String moduleName, String moduleDir, String existingModule) throws Exception {
      addEntryInModuleTable(moduleName, existingModule);
      MetaDataUtil.loadSchemaTemplates(moduleName);
      if (!ConcurrentStartupUtil.isConcurrentTableCreation()) {
         loadDBSchema(moduleDir);
         loadDD(moduleName, moduleDir);
      }

      loadDVHConf(moduleDir);
      loadPersonality(moduleName, moduleDir);

      try {
         ConfPopulator.populate(moduleDir, moduleName);
      } catch (Exception var4) {
         OUT.log(Level.INFO, "Exception while populating Module {0} :: {1} ", new Object[]{moduleName, var4});
         throw var4;
      }
   }

   protected static void addEntryInModuleTable(String moduleName, String existingModule) throws Exception {
      if (getModuleId(moduleName) == null) {
         if (existingModule == null) {
            SelectQuery sq = new SelectQueryImpl(Table.getTable("Module"));
            sq.addSelectColumn(Column.getColumn(null, "*"));
            sq.addSortColumn(new SortColumn(Column.getColumn("Module", "MODULEORDER"), false));
            DataObject moduleDO = DataAccess.get(sq);
            Iterator iterator = moduleDO.getRows("Module", new Criteria(Column.getColumn("Module", "MODULENAME"), moduleName, 0));
            if (!iterator.hasNext()) {
               Row row = new Row("Module");
               row.set("MODULENAME", moduleName);
               row.set("MODULEORDER", new Integer(new Integer(moduleDO.getRow("Module").get("MODULEORDER").toString()) + 10));
               moduleDO.addRow(row);
               DataAccess.update(moduleDO);
               moduleNameVsModuleID.put(moduleName, row.get(1));
            }
         } else {
            SelectQuery sq = new SelectQueryImpl(Table.getTable("Module"));
            sq.addSelectColumn(Column.getColumn(null, "*"));
            DataObject moduleDO = DataAccess.get(sq);
            Iterator iterator = moduleDO.getRows("Module", new Criteria(Column.getColumn("Module", "MODULENAME"), moduleName, 0));
            if (!iterator.hasNext()) {
               Row existingRow = moduleDO.getRow("Module", new Criteria(Column.getColumn("Module", "MODULENAME"), existingModule, 0));
               if (existingRow == null) {
                  throw new IllegalArgumentException("Module " + existingModule + " not found when adding [" + moduleName + "] after this.");
               }

               UpdateQuery uq = new UpdateQueryImpl("Module");
               Column c = Column.createOperation(com.adventnet.ds.query.Operation.operationType.ADD, Column.getColumn("Module", "MODULEORDER"), 10);
               c.setDataType("INTEGER");
               uq.setUpdateColumn("MODULEORDER", c);
               uq.setCriteria(new Criteria(Column.getColumn("Module", "MODULEORDER"), existingRow.get("MODULEORDER"), 5));
               DataAccess.update(uq);
               DataObject newDO = new WritableDataObject();
               Row row = new Row("Module");
               row.set("MODULENAME", moduleName);
               row.set("MODULEORDER", new Integer(new Integer(existingRow.get("MODULEORDER").toString()) + 10));
               newDO.addRow(row);
               DataAccess.add(newDO);
               moduleNameVsModuleID.put(moduleName, row.get(1));
            }
         }
      }
   }

   private static String getDBSpecificSQL(String sql) {
      String dbName = getConfigurationValue("DBName");
      if (dbName.equalsIgnoreCase("postgres") || dbName.equalsIgnoreCase("firebird")) {
         return sql.replaceAll("`", "\"");
      } else {
         return !dbName.equalsIgnoreCase("oracle") && !dbName.equalsIgnoreCase("mssql") ? sql : sql.replaceAll("`", "");
      }
   }

   public static void loadBeans(String confFileDir) throws Exception {
      String beanFileName = confFileDir + File.separator + "bean.xml";
      File beanFile = new File(beanFileName);
      OUT.info("Loading the bean.xml File :: " + beanFile);
      if (beanFile.exists()) {
         DataObject beanDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(beanFile.toURI().toURL().toExternalForm(), "UTF-8")));
         BeanUtil.addBeans(beanDO);
      }
   }

   public static void loadServices(String confFileDir) throws Exception {
      String serviceFileName = confFileDir + File.separator + "service.xml";
      File serviceFile = new File(serviceFileName);
      OUT.info("Loading the sevice.xml File :: " + serviceFile);
      if (serviceFile.exists()) {
         DataObject serviceDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(serviceFile.toURI().toURL().toExternalForm(), "UTF-8")));
         ServiceUtil.addServices(serviceDO);
      }
   }

   public static int getIsolationLevel(String value) {
      if (value.trim().equalsIgnoreCase("TRANSACTION_READ_COMMITTED")) {
         return 2;
      } else if (value.trim().equalsIgnoreCase("TRANSACTION_READ_UNCOMMITTED")) {
         return 1;
      } else if (value.trim().equalsIgnoreCase("TRANSACTION_REPEATABLE_READ")) {
         return 4;
      } else {
         return value.trim().equalsIgnoreCase("TRANSACTION_SERIALIZABLE") ? 8 : 2;
      }
   }

   public static RelationalAPI getRelAPI() {
      return relationalapi;
   }

   public static void loadDBSchema(String moduleDir) throws Exception {
      String dbName = confNameVsValue.get("DBName");
      String schemaFileName = moduleDir + "/" + dbName + "/DatabaseSchema.conf";
      File schemaFile = new File(schemaFileName);
      if (schemaFile.exists()) {
         InputStream stream = null;

         try {
            OUT.info("schemaFileName :: " + schemaFileName);
            stream = new FileInputStream(schemaFile);
            createSchema.createSchemas(true, false, stream);
         } finally {
            if (stream != null) {
               stream.close();
            }
         }
      }
   }

   protected static DataDictionary loadDDintoMetada(String moduleName, String moduleDir, File ddFile) throws Exception {
      return loadDDintoMetada(moduleName, moduleDir, new URL(URLDecoder.decode(ddFile.toURI().toURL().toExternalForm(), "UTF-8")));
   }

   public static DataDictionary loadDDintoMetada(String moduleName, String moduleDir, URL ddURL) throws Exception {
      DataDictionary dataDictionary = null;
      DataAccess.getTransactionManager().begin();

      try {
         dataDictionary = MetaDataAccess.loadDataDictionary(ddURL, false, moduleName);
         if (!moduleName.equals(dataDictionary.getName())) {
            throw new DataAccessException(
               "Module Name :: {" + moduleName + "} and the DataDictionary Name :: {" + dataDictionary.getName() + "} should be same"
            );
         } else {
            DataAccess.getTransactionManager().commit();
            return dataDictionary;
         }
      } catch (Exception var5) {
         OUT.log(Level.INFO, "Exception while loading DataDictionary {0} :: {1} ", new Object[]{moduleName, var5});
         DataAccess.getTransactionManager().rollback();
         throw var5;
      }
   }

   public static DataDictionary loadDD(String moduleName, String moduleDir) throws Exception {
      return loadDD(moduleName, moduleDir, true);
   }

   public static DataDictionary loadDD(String moduleName, String moduleDir, boolean createTable) throws Exception {
      DataDictionary dataDictionary = null;
      OUT.log(Level.FINEST, "DD loading for " + moduleDir);
      String ddFileName = moduleDir + "/dd-files.xml";
      File ddFile = new File(ddFileName);
      if (!ddFile.exists()) {
         ddFileName = moduleDir + "/data-dictionary.xml";
         ddFile = new File(ddFileName);
      }

      if (ddFile.exists()) {
         dataDictionary = loadDDintoMetada(moduleName, moduleDir, ddFile);
         if (createTable) {
            DataAccess.createTables(moduleName);
         }
      }

      return dataDictionary;
   }

   public static void loadPersonality(String moduleName, String moduleDir) throws Exception {
      String pcFileName = moduleDir + "/personality-configuration.xml";
      File pcFile = new File(pcFileName);
      if (pcFile.exists()) {
         DataObject pcData = PersonalityConfigurationUtil.initializePersonalityConfiguration(
            moduleName, new URL(URLDecoder.decode(pcFile.toURI().toURL().toExternalForm(), "UTF-8"))
         );
         if (onSAS()) {
            List<String> idxTabNames = new ArrayList<>();
            Iterator<Row> idxTbIterator = pcData.getRows("TableDetails");

            while (idxTbIterator.hasNext()) {
               Row row = idxTbIterator.next();
               String tableName = (String)row.get("TABLE_NAME");
               idxTabNames.add(tableName);
            }

            if (isColdStart()) {
               DataAccess.createTables(idxTabNames);
            }
         }
      }
   }

   public static void loadDVHConf(String moduleDir) throws Exception {
      OUT.log(Level.FINEST, "In loadDVHConf input conf dir {0}", moduleDir);
      File file = new File(moduleDir + "/dynamic-value-handlers.xml");
      if (file.exists()) {
         OUT.log(Level.FINEST, "DynamicValueHandler File exists!");
         URL url = new URL(URLDecoder.decode(file.toURI().toURL().toExternalForm(), "UTF-8"));
         DynamicValueHandlerRepositry rep = new DynamicValueHandlerRepositry();
         rep.parse(url);
         OUT.log(Level.FINEST, "Successfully parsed the DynamicValueHandler.xml file");
      } else {
         OUT.log(Level.FINEST, "DynamicValueHandler File does not exist!");
      }
   }

   public static String getConfigurationValue(String confName) {
      return confNameVsValue.get(confName);
   }

   public static Properties getConfigurationProps(String confName) {
      Properties props = confNameVsProps.get(confName);
      if (props != null) {
         Properties retProps = new Properties();
         retProps.putAll(props);
         String versionHandler = getConfigurationValue("VersionHandler");
         if (versionHandler != null) {
            retProps.setProperty("VersionHandler", versionHandler);
         }

         if (!confName.equals("AdditionalDataSources")) {
            String appendQuote = getConfigurationValue("AUTO_QUOTE_IDENTIFIERS");
            retProps.setProperty("AUTO_QUOTE_IDENTIFIERS", appendQuote != null ? appendQuote : "false");
         }

         return retProps;
      } else {
         return null;
      }
   }

   public static Properties getProps(String confName) {
      Properties props = confNameVsProps.get(confName);
      if (props != null) {
         Properties retProps = new Properties();
         retProps.putAll(props);
         return retProps;
      } else {
         return null;
      }
   }

   public static List getConfigurationList(String confName) {
      List list = confNameVsList.get(confName);
      return list == null ? new ArrayList() : new ArrayList(list);
   }

   public static boolean isMDS() {
      return isMDS;
   }

   public static DataObject getDefaultDSDO() throws Exception {
      if (defaultDSDO == null) {
         Properties databaseProps = new Properties();
         databaseProps.putAll(dbProps);
         String defDSAdap = databaseProps.getProperty("DefaultDSAdapter");
         if (defDSAdap != null) {
            databaseProps.putAll(getConfigurationProps(defDSAdap));
         }

         defaultDSDO = getDataSourceDO(databaseProps);
      }

      return defaultDSDO;
   }

   public static Properties getDefaultDBProps() {
      Properties props = new Properties();
      props.putAll(dbProps);
      String defDSAdap = props.getProperty("DefaultDSAdapter");
      if (defDSAdap != null) {
         props.putAll(getConfigurationProps(defDSAdap));
      }

      return props;
   }

   public static DataSource createDataSource(Properties props) throws Exception {
      String className = dsPlugIn.getDataSourcePlugInImplClass();
      DataSourcePlugIn dsPlug = (DataSourcePlugIn)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
      dsPlug.initialize(props);
      return dsPlug.getDataSource();
   }

   public static DataSourcePlugIn createDataSourcePlugIn(String plugInClassName, Properties dsProps) throws Exception {
      DataSourcePlugIn tempDSPlugIn = (DataSourcePlugIn)Thread.currentThread().getContextClassLoader().loadClass(plugInClassName).newInstance();
      tempDSPlugIn.initialize(dsProps);
      return tempDSPlugIn;
   }

   public static DataSourcePlugIn createDataSourcePlugIn(Properties props) throws Exception {
      String className = dsPlugIn.getDataSourcePlugInImplClass();
      DataSourcePlugIn dsPlug = (DataSourcePlugIn)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
      dsPlug.initialize(props);
      return dsPlug;
   }

   public static void removeModule(String moduleName) throws Exception {
      removeModule(moduleName, true);
   }

   public static void removeModule(String moduleName, boolean validate) throws Exception {
      DataDictionary dd = MetaDataUtil.getDataDictionary(moduleName);
      if (dd == null) {
         throw new DataAccessException("No such module with the name : " + moduleName);
      } else {
         if (validate) {
            List tableDefns = dd.getTableDefinitions();
            int size = tableDefns.size();

            for (int i = 0; i < size; i++) {
               TableDefinition tabDef = (TableDefinition)tableDefns.get(i);
               String masterTableName = tabDef.getTableName();
               List slaveTableNames = MetaDataUtil.getSlaveTableNames(masterTableName);

               for (int j = 0; j < slaveTableNames.size(); j++) {
                  String slaveTableName = (String)slaveTableNames.get(j);
                  TableDefinition slaveTableDef = MetaDataUtil.getTableDefinitionByName(slaveTableName);
                  String slaveModuleName = slaveTableDef.getModuleName();
                  if (!slaveModuleName.equals(moduleName)) {
                     throw new IllegalArgumentException(
                        "Module ["
                           + moduleName
                           + "] cannot be removed because table ["
                           + masterTableName
                           + "] was refered by ["
                           + slaveTableName
                           + "] in module ["
                           + slaveModuleName
                           + "]"
                     );
                  }
               }
            }
         }

         DataAccess.getTransactionManager().begin();

         try {
            PersonalityConfigurationUtil.removePersonalityConfiguration(moduleName, onSAS);
            String confFileDir = new File(server_home + File.separator + "conf" + File.separator + moduleName).getCanonicalPath();
            String confFileName = "conf-files.xml";
            File confFile = new File(confFileDir + File.separator + confFileName);
            if (confFile.exists()) {
               DataObject dataObject = Xml2DoConverter.transform(confFile.getAbsolutePath());
               if (!dataObject.isEmpty()) {
                  DataAccess.fillGeneratedValues(dataObject);
                  dataObject.sortRows("ConfFile", new SortColumn(Column.getColumn("ConfFile", "FILEID"), false));
                  Iterator iterator = dataObject.getRows("ConfFile");

                  while (iterator.hasNext()) {
                     Row row = (Row)iterator.next();
                     String fileToBeDeleted = (String)row.get("URL");
                     fileToBeDeleted = server_home + fileToBeDeleted.substring(fileToBeDeleted.indexOf("/conf"));
                     removeXml(fileToBeDeleted, moduleName);
                  }
               }
            }

            DataAccess.delete(new Criteria(Column.getColumn("Module", "MODULENAME"), moduleName, 0));
            DataAccess.delete(new Criteria(Column.getColumn("ConfFile", "URL"), "*/conf/" + moduleName + "/*", 2));
            DataAccess.getTransactionManager().commit();
            DataAccess.dropTables(moduleName);
         } catch (Exception var13) {
            OUT.log(Level.INFO, "Exception while removing Module {0} :: {1} ", new Object[]{moduleName, var13});
            DataAccess.getTransactionManager().rollback();
            throw var13;
         }

         if (moduleNameVsModuleID != null) {
            moduleNameVsModuleID.remove(moduleName);
         }
      }
   }

   @Deprecated
   public static HashMap getPatternValues(String urlLocation) throws Exception {
      return SchemaBrowserUtil.getPatternValues(urlLocation);
   }

   public static void removeXml(String fileToBeDeleted) throws Exception {
      removeXml(fileToBeDeleted, null);
   }

   private static void removeXml(String fileToBeDeleted, String moduleName) throws Exception {
      DataDictionary dd = null;
      if (moduleName != null) {
         dd = MetaDataUtil.getDataDictionary(moduleName);
      }

      String realFile = fileToBeDeleted.substring(fileToBeDeleted.indexOf("/conf"));
      Map patternValues = getPatternValues(realFile);
      DataObject data = Xml2DoConverter.transform(
         new URL(URLDecoder.decode(new File(new File(fileToBeDeleted).getAbsolutePath()).toURI().toURL().toExternalForm(), "UTF-8")), true, patternValues
      );
      WritableDataObject newDO = (WritableDataObject)data.clone();
      newDO.clearOperations();
      List tableNames = PersistenceUtil.sortTables(newDO.getTableNames());

      for (int i = tableNames.size() - 1; i >= 0; i--) {
         String tableName = (String)tableNames.get(i);
         if (dd == null || dd.getTableDefinitionByName(tableName) == null) {
            Iterator iterator = data.getRows(tableName);

            while (iterator.hasNext()) {
               newDO.deleteRow((Row)iterator.next());
            }
         }
      }

      DataAccess.update(newDO);
      DataAccess.delete("ConfFile", new Criteria(Column.getColumn("ConfFile", "URL"), "*" + realFile, 2));
   }

   public static Object getData(String selectSQL, int fetchIndex) throws Exception {
      Connection c = null;
      Statement stmt = null;
      ResultSet rs = null;

      Object e;
      try {
         c = ds.getConnection();
         stmt = c.createStatement();
         rs = stmt.executeQuery(selectSQL);
         if (!rs.next()) {
            return null;
         }

         Object ret = rs.getObject(fetchIndex);
         e = ret;
      } finally {
         if (rs != null) {
            try {
               rs.close();
            } catch (Exception var22) {
            }
         }

         if (stmt != null) {
            try {
               stmt.close();
            } catch (Exception var21) {
            }
         }

         if (c != null) {
            try {
               c.close();
            } catch (Exception var20) {
               var20.printStackTrace();
            }
         }
      }

      return e;
   }

   public static Long getModuleId(String moduleName) throws DataAccessException {
      if (moduleNameVsModuleID == null) {
         moduleNameVsModuleID = new HashMap();
         DataObject moduleDO = DataAccess.get("Module", (Criteria)null);
         Iterator iterator = moduleDO.getRows("Module");

         while (iterator.hasNext()) {
            Row moduleRow = (Row)iterator.next();
            moduleNameVsModuleID.put(moduleRow.get("MODULENAME"), moduleRow.get(1));
         }
      }

      return (Long)moduleNameVsModuleID.get(moduleName);
   }

   public static void initializeMickey(boolean loadDVH) throws Exception {
      initializeMickey(loadDVH, true);
   }

   public static void initializeMickey(boolean loadDVH, boolean loadPersonality) throws Exception {
      String confFileDir = server_home + File.separator + "conf" + File.separator;
      initializePersistence();

      for (String moduleName : (ArrayList)getAllModulesFromDB()) {
         loadModule(moduleName, loadDVH, loadPersonality);
      }
   }

   private static List<String> getAllModulesFromDB() {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("Module"));
      sq.addSelectColumn(Column.getColumn(null, "*"));
      sq.addSortColumn(new SortColumn(Column.getColumn("Module", "MODULEORDER"), true));
      ArrayList<String> moduleNames = new ArrayList<>();

      try {
         DataObject moduleDO = DataAccess.get(sq);
         Iterator iterator = moduleDO.getRows("Module", (Criteria)null);

         while (iterator.hasNext()) {
            Row curRow = (Row)iterator.next();
            moduleNames.add((String)curRow.get("MODULENAME"));
         }
      } catch (DataAccessException var5) {
         var5.printStackTrace();
      }

      return moduleNames;
   }

   protected static void createDestinationDataBase(Properties props) throws Exception {
      OUT.fine("Destination DB props :: " + props);
      if (props.getProperty("create.db", "false").equalsIgnoreCase("false")) {
         OUT.info("create.db is :: " + props.getProperty("create.db"));
      } else {
         Properties prop = new Properties();
         prop.putAll(props);
         DataSource dataSource = null;
         Connection conn = null;
         String dummyDsName = "Dummy";

         try {
            DBAdapter adapter = createDBAdapter(prop);
            Map urlProps = adapter.splitConnectionURL(props.getProperty("url"));
            OUT.fine("Connection properties :: " + urlProps);
            String defaultDBName = (String)urlProps.get("DBName");
            String databaseURL = props.getProperty("url");
            String defaultURL = "";
            if (databaseURL.contains(";databaseName=" + defaultDBName)) {
               defaultURL = databaseURL.replaceFirst(";databaseName=" + defaultDBName, "");
            } else {
               StringBuilder dburlBuilder = new StringBuilder(databaseURL);
               int ind = databaseURL.contains("?") ? databaseURL.indexOf("?") : (databaseURL.contains(";") ? databaseURL.indexOf(";") : databaseURL.length());
               if (props.getProperty("dest.db.type") != null && props.getProperty("dest.db.type").equals("postgres")) {
                  dburlBuilder.replace(databaseURL.lastIndexOf("/") + 1, ind, "postgres");
               } else {
                  dburlBuilder.replace(databaseURL.lastIndexOf("/") + 1, ind, "");
               }

               defaultURL = dburlBuilder.toString();
            }

            prop.put("url", defaultURL);
            prop.put("DSName", dummyDsName);
            OUT.fine("DefaultDB props :: " + prop);
            prop.setProperty("DSPlugIn", DefaultDataSourcePlugIn.class.getName());
            prop.setProperty("host", (String)urlProps.get("Server"));
            if (prop.getProperty("exceptionsorterclassname") == null) {
               prop.setProperty("exceptionsorterclassname", adapter.getDBSpecificExceptionSorterName());
            }

            DataSourcePlugIn dsPlugin = createDataSourcePlugIn(prop.getProperty("DSPlugIn"), prop);
            dataSource = dsPlugin.getDataSource();
            conn = dataSource.getConnection();
            String dbName = prop.getProperty("dest.create.db.name", (String)urlProps.get("DBName"));
            OUT.info("Going to create new database " + dbName + " in destination database.");
            adapter.createDB(conn, dbName, prop.getProperty("username"), prop.getProperty("password"), true);
            if (!dbName.equals((String)urlProps.get("DBName"))) {
               String replacedUrl = props.getProperty("url").replace((String)urlProps.get("DBName"), dbName);
               props.put("url", replacedUrl);
            }
         } catch (Exception var20) {
            OUT.severe("Exception occured while creating destination DB :( ");
            OUT.severe(var20.getMessage());
            throw var20;
         } finally {
            try {
               if (conn != null) {
                  conn.close();
               }

               if (dataSource != null) {
                  DataSourceManager.destroyDataSource(dummyDsName, false);
               }
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }
      }
   }

   public static void resetMickey(boolean unloadPersonality) throws Exception {
      resetMickey(AppResources.SERVER_HOME, unloadPersonality);
   }

   public static void resetMickey(String productHome, boolean unloadPersonality) throws Exception {
      String conf_dir = productHome + File.separator + "conf";
      String existingModuleXML = conf_dir + File.separator + "module.xml";
      DataObject moduleDO = Xml2DoConverter.transform(existingModuleXML);
      Iterator<Row> iterator = moduleDO.getRows("Module");
      List<String> metaNames = new ArrayList<>();

      while (iterator.hasNext()) {
         Row row = iterator.next();
         metaNames.add((String)row.get(3));
      }

      if (unloadPersonality) {
         OUT.log(Level.INFO, "Unloading All Personalities");
         PersonalityConfigurationUtil.unloadAllPersonalities();
      }

      for (int i = metaNames.size() - 1; i >= 0; i--) {
         String module_dir = conf_dir + File.separator + metaNames.get(i);
         File module = new File(module_dir);
         File ddfiles = new File(module_dir + File.separator + "dd-files.xml");
         File ddxml = new File(module_dir + File.separator + "data-dictionary.xml");
         if (metaNames.get(i).equals("Persistence") || module.isDirectory() && (ddfiles.exists() || ddxml.exists())) {
            OUT.log(Level.INFO, "Unloading Module :: [{0}]", metaNames.get(i));
            MetaDataUtil.removeDataDictionaryConfiguration(metaNames.get(i));
         }
      }

      OUT.log(Level.INFO, "Unloading Module :: MetaPersistence");
      MetaDataUtil.removeDataDictionaryConfiguration("MetaPersistence");
      OUT.log(Level.INFO, "Unloading DataTypes");
      DataTypeManager.unload();
      OUT.log(Level.INFO, "Unloading custom attributes");
      MetaDataUtil.removeCustomAttributeConfigurations();
   }

   private static String getDBPassword(Properties dbProps) throws PasswordException, PersistenceException {
      Properties props = new Properties();
      props.putAll(dbProps);
      return PersistenceUtil.getDBPasswordProvider().getPassword(props);
   }

   static {
      ERRORCODETABLENAMES.add("AdventNetErrorCode");
      ERRORCODETABLENAMES.add("MySQLErrorCode");
      ERRORCODETABLENAMES.add("PgSQLErrorCode");
      ERRORCODETABLENAMES.add("MsSQLErrorCode");
   }
}
