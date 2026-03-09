package com.adventnet.db.migration.handler;

import com.adventnet.db.migration.notifier.ProgressNotifier;
import com.adventnet.db.migration.report.DBMigrationStatusUpdater;
import com.adventnet.db.migration.test.SanityTestHandler;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.parser.DataDictionaryParser;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.util.DCManager;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.URL;
import java.net.URLDecoder;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONObject;

public class DBMigrationHandlerFactory {
   private static final Logger LOGGER = Logger.getLogger(DBMigrationHandlerFactory.class.getName());
   private static final List<DBMigrationHandlerFactory.HandlerResponsibility> HANDLER_CHAIN = new ArrayList<>();
   private static final List<DBMigrationHandlerFactory.HandlerResponsibility> NONMICKEY_HANDLER_CHAIN = new ArrayList<>();
   private static final List<DBMigrationPrePostHandler> PRE_POST_HANDLERS = new ArrayList<>();
   private static final Set<String> TABLE_SKIP_LIST = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
   private static final Set<String> IGNORE_TABLEDATA_LIST = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
   private static final Map<String, Integer> TABLENAME_VS_BATCHSIZE = new HashMap<>();
   private static int workerPoolSize = 10;
   private static ProgressNotifier notifier = null;
   private static final Properties PROP = new Properties();
   private static boolean createDB = true;
   private DBMigrationHandlerFactory.SanityTestConf sanityTestConf;
   private boolean ignoreNonMickeyTables = false;
   private NonMickeyTablesMigrationHandler defaultNonMickeyHandler = null;
   private static final Map<String, DCMigrationHandler> DCTYPEVSMIGRATIONHANDLER = new HashMap<>();
   private static String server_home = AppResources.SERVER_HOME;
   private static Set<String> tableNames = null;

   public static void reinitialize() {
      HANDLER_CHAIN.clear();
      NONMICKEY_HANDLER_CHAIN.clear();
      PRE_POST_HANDLERS.clear();
      TABLE_SKIP_LIST.clear();
      IGNORE_TABLEDATA_LIST.clear();
      TABLENAME_VS_BATCHSIZE.clear();
      workerPoolSize = 10;
      notifier = null;
      PROP.clear();
      createDB = true;
   }

   private void overrideWithExtendedProperties() throws FileNotFoundException, IOException {
      FileInputStream fis = null;
      String extendedPropertyFiles = PROP.getProperty("include_if_exists");
      if (extendedPropertyFiles != null) {
         String path = server_home + File.separator + "conf" + File.separator;

         for (String extendedProperty : extendedPropertyFiles.split(",")) {
            File extendedPropertyFile = new File(path + extendedProperty.trim());
            if (extendedPropertyFile.exists()) {
               try {
                  fis = new FileInputStream(extendedPropertyFile);
                  PROP.load(fis);
               } finally {
                  if (fis != null) {
                     fis.close();
                  }
               }
            }
         }
      }
   }

   public DBMigrationHandlerFactory() throws Exception {
      reinitialize();
      this.getTableAllNamesDefinedInDDFiles();
      String path = server_home + File.separator + "conf" + File.separator;
      File migrationConf = new File(path + "db_migration.conf");
      boolean isAcSQLConfigured = false;
      if (!migrationConf.exists()) {
         LOGGER.info("[" + migrationConf.getAbsolutePath() + "] file not found...");
      } else {
         FileInputStream fis = null;

         try {
            fis = new FileInputStream(migrationConf);
            PROP.load(fis);
         } finally {
            if (fis != null) {
               fis.close();
            }
         }

         this.overrideWithExtendedProperties();
         LOGGER.info("loaded props:: " + PROP);
         String handlers = PROP.getProperty("handlers");
         if (handlers != null) {
            List<DBMigrationHandlerFactory.HandlerResponsibility> constChain = new ArrayList<>();
            List<DBMigrationHandlerFactory.HandlerResponsibility> tableChain = new ArrayList<>();
            List<DBMigrationHandlerFactory.HandlerResponsibility> moduleChain = new ArrayList<>();
            List<DBMigrationHandlerFactory.HandlerResponsibility> rowChain = new ArrayList<>();

            for (String handlerName : handlers.split(",")) {
               handlerName = handlerName.trim();
               String handlerClassName = PROP.getProperty(handlerName + ".class");
               if (handlerClassName == null) {
                  throw new IllegalArgumentException("Handler name [" + handlerName + "] specified without class name");
               }

               String tableNames = PROP.getProperty(handlerName + ".table");
               if (tableNames != null) {
                  DBMigrationHandler handler = (DBMigrationHandler)Class.forName(handlerClassName.trim()).newInstance();
                  handler.setHandlerName(handlerName);
                  DBMigrationHandlerFactory.HandlerResponsibility chainNode = new DBMigrationHandlerFactory.HandlerResponsibility(
                     handler, DBMigrationHandlerFactory.HandlerLevel.TABLE
                  );

                  for (String tableName : tableNames.split(",")) {
                     chainNode.addResponsibility(tableName.trim());
                  }

                  LOGGER.info(chainNode.toString());
                  tableChain.add(chainNode);
               }

               String moduleNames = PROP.getProperty(handlerName + ".module");
               if (moduleNames != null) {
                  DBMigrationHandler handler = (DBMigrationHandler)Class.forName(handlerClassName.trim()).newInstance();
                  handler.setHandlerName(handlerName);
                  DBMigrationHandlerFactory.HandlerResponsibility chainNode = new DBMigrationHandlerFactory.HandlerResponsibility(
                     handler, DBMigrationHandlerFactory.HandlerLevel.MODULE
                  );

                  for (String moduleName : moduleNames.split(",")) {
                     chainNode.addResponsibility(moduleName.trim());
                  }

                  LOGGER.info(chainNode.toString());
                  moduleChain.add(chainNode);
               }

               String rowTables = PROP.getProperty(handlerName + ".row");
               if (rowTables != null) {
                  DBMigrationHandler handler = (DBMigrationHandler)Class.forName(handlerClassName.trim()).newInstance();
                  handler.setHandlerName(handlerName);
                  DBMigrationHandlerFactory.HandlerResponsibility chainNode = new DBMigrationHandlerFactory.HandlerResponsibility(
                     handler, DBMigrationHandlerFactory.HandlerLevel.ROW
                  );

                  for (String tableName : rowTables.split(",")) {
                     if (tableName.equals("ACSQLString")) {
                        isAcSQLConfigured = true;
                     }

                     chainNode.addResponsibility(tableName.trim());
                  }

                  LOGGER.info(chainNode.toString());
                  rowChain.add(chainNode);
               }
            }

            HANDLER_CHAIN.addAll(constChain);
            HANDLER_CHAIN.addAll(tableChain);
            HANDLER_CHAIN.addAll(moduleChain);
            HANDLER_CHAIN.addAll(rowChain);
         }

         this.ignoreNonMickeyTables = Boolean.valueOf(PROP.getProperty("nonmickey.table.ignore.all", "false"));
         LOGGER.warning("nonmickey.table.ignore.all :: " + this.ignoreNonMickeyTables);
         if (!this.ignoreNonMickeyTables) {
            String nonMickeyHandlers = PROP.getProperty("nonmickey.handlers");
            if (nonMickeyHandlers != null) {
               for (String handlerName : nonMickeyHandlers.split(",")) {
                  handlerName = handlerName.trim();
                  String handlerClassNamex = PROP.getProperty(handlerName + ".class");
                  if (handlerClassNamex == null) {
                     throw new IllegalArgumentException("Handler name [" + handlerName + "] specified without class name");
                  }

                  String tableNamesx = PROP.getProperty(handlerName + ".table");
                  if (tableNamesx != null) {
                     LOGGER.log(Level.INFO, "Initializing non-mickey table handler class :: {0}", handlerClassNamex);
                     NonMickeyTablesMigrationHandler handler = (NonMickeyTablesMigrationHandler)Class.forName(handlerClassNamex.trim()).newInstance();
                     handler.setHandlerName(handlerName);
                     handler.initialize();
                     DBMigrationHandlerFactory.HandlerResponsibility chainNode = new DBMigrationHandlerFactory.HandlerResponsibility(
                        handler, DBMigrationHandlerFactory.HandlerLevel.TABLE
                     );

                     for (String tableName : tableNamesx.split(",")) {
                        chainNode.addResponsibility(tableName.trim());
                     }

                     LOGGER.info(chainNode.toString());
                     NONMICKEY_HANDLER_CHAIN.add(chainNode);
                  }

                  String rowTables = PROP.getProperty(handlerName + ".row");
                  if (rowTables != null) {
                     LOGGER.log(Level.FINE, "Initializing non-mickey tableRow handler class :: {0}", handlerClassNamex);
                     NonMickeyTablesMigrationHandler handler = (NonMickeyTablesMigrationHandler)Class.forName(handlerClassNamex.trim()).newInstance();
                     handler.setHandlerName(handlerName);
                     handler.initialize();
                     DBMigrationHandlerFactory.HandlerResponsibility chainNode = new DBMigrationHandlerFactory.HandlerResponsibility(
                        handler, DBMigrationHandlerFactory.HandlerLevel.ROW
                     );

                     for (String tableName : rowTables.split(",")) {
                        chainNode.addResponsibility(tableName.trim());
                     }

                     LOGGER.info(chainNode.toString());
                     NONMICKEY_HANDLER_CHAIN.add(chainNode);
                  }
               }
            }
         }

         String ignoreList = PROP.getProperty("migrate.table.ignore");
         if (ignoreList != null) {
            for (String tableName : ignoreList.split(",")) {
               if (!TABLE_SKIP_LIST.contains(tableName) && !tableName.trim().isEmpty()) {
                  TABLE_SKIP_LIST.add(tableName.trim());
               }
            }
         }

         if (!TABLE_SKIP_LIST.isEmpty()) {
            List<String> staticTables = new ArrayList<>();

            for (String tabName : TABLE_SKIP_LIST) {
               if (!this.canSkippableTable(tabName)) {
                  staticTables.add(tabName);
               }
            }

            if (!staticTables.isEmpty()) {
               throw new IllegalArgumentException(
                  "Tables defined in the data-dictionary.xml/dd-files.xml cannot be skipped during DB migration. Following tables can't be skipped."
                     + staticTables
               );
            }
         }

         LOGGER.info("tableSkipList ::: " + TABLE_SKIP_LIST);
         String ignoreDataList = PROP.getProperty("migrate.table.ignore.data");
         if (ignoreDataList != null) {
            for (String tableNamex : ignoreDataList.split(",")) {
               if (!IGNORE_TABLEDATA_LIST.contains(tableNamex) && !tableNamex.trim().isEmpty()) {
                  IGNORE_TABLEDATA_LIST.add(tableNamex.trim());
               }
            }
         }

         TABLENAME_VS_BATCHSIZE.put(
            "default", PROP.getProperty("table.default.batchsize") == null ? 100 : Integer.parseInt(PROP.getProperty("table.default.batchsize"))
         );

         for (Object key : PROP.keySet()) {
            String annotation = (String)key;
            if (annotation.matches("table\\..*\\.batchsize")) {
               String tabNamex = annotation.substring("table.".length(), annotation.indexOf(".batchsize"));
               TABLENAME_VS_BATCHSIZE.put(tabNamex.trim(), Integer.parseInt(PROP.getProperty(annotation)));
            }
         }

         LOGGER.info("tableNameVsBatchSize ::: " + TABLENAME_VS_BATCHSIZE);
         workerPoolSize = Integer.parseInt(PROP.getProperty("dbmigration.workerpool.size", "10"));
         String dbSpecificWorkerPoolSize = PROP.getProperty(
            "dbmigration." + DBMigrationUtil.getDestDBType().toString().toLowerCase(Locale.ENGLISH) + ".workerpool.size"
         );
         if (dbSpecificWorkerPoolSize != null) {
            workerPoolSize = Integer.parseInt(dbSpecificWorkerPoolSize);
         }

         LOGGER.info("workerPoolSize ::: " + workerPoolSize);
         createDB = Boolean.valueOf(PROP.getProperty("create.dest.db", "true"));
      }

      IGNORE_TABLEDATA_LIST.add("DBCredentialsAudit");
      TABLE_SKIP_LIST.add("DBMProcessStats");
      TABLE_SKIP_LIST.add("DBMStatus");
      if (!isAcSQLConfigured) {
         DBMigrationHandler handler = (DBMigrationHandler)Class.forName("com.adventnet.db.migration.handler.ACSQLTableRowHandler").newInstance();
         handler.setHandlerName("ACSQLStringTableRowHandler");
         DBMigrationHandlerFactory.HandlerResponsibility chainNode = new DBMigrationHandlerFactory.HandlerResponsibility(
            handler, DBMigrationHandlerFactory.HandlerLevel.ROW
         );
         chainNode.addResponsibility("ACSQLString");
         HANDLER_CHAIN.add(chainNode);
      }

      if (TABLENAME_VS_BATCHSIZE.get("default") == null) {
         TABLENAME_VS_BATCHSIZE.put("default", 100);
      }

      notifier = this.getNewProgressNotifier();
      NonMickeyTablesMigrationHandler handler = new DefaultNonMickeyTablesHandler();
      handler.setHandlerName("default");
      handler.initialize();
      DBMigrationHandlerFactory.HandlerResponsibility chainNode = new DBMigrationHandlerFactory.HandlerResponsibility(
         handler, DBMigrationHandlerFactory.HandlerLevel.TABLE
      );
      chainNode.addResponsibility(".*");
      LOGGER.info(chainNode.toString());
      this.defaultNonMickeyHandler = handler;
      this.loadSanityConfigurations();
      LOGGER.info("Adding Pre/Post handlers.");
      String prePostHandlerClasses = PROP.getProperty("dbmigration.prepost.handlers");
      List<String> handlerList = new ArrayList<>();
      if (prePostHandlerClasses != null) {
         this.prePostHandlers(prePostHandlerClasses.split(","), handlerList, false);
      }

      this.prePostHandlers(new String[]{"com.adventnet.db.migration.handler.DBMServerCheckPreHandler"}, handlerList, true);
      this.initializeDCMHandlers();
   }

   protected void initializeDCMHandlers() {
      List<String> dcTypes = DCManager.getDCTypes();

      for (int i = 0; i < dcTypes.size(); i++) {
         Properties p = DCManager.getProps(dcTypes.get(i) + "." + DBMigrationUtil.getDestDBType().toString().toLowerCase(Locale.ENGLISH));
         if (p != null && p.getProperty("dcmhandler") != null) {
            DCMigrationHandler dcmHandler = null;

            try {
               dcmHandler = (DCMigrationHandler)Thread.currentThread().getContextClassLoader().loadClass(p.getProperty("dcmhandler")).newInstance();
            } catch (ClassNotFoundException var6) {
               throw new IllegalArgumentException(var6.getMessage(), var6);
            } catch (Exception var7) {
               var7.printStackTrace();
               LOGGER.log(
                  Level.SEVERE, "Error while trying to instantiate DCMHandler for dc type :: {0} with exception {1}", new Object[]{dcTypes.get(i), var7}
               );
            }

            DCTYPEVSMIGRATIONHANDLER.put(dcTypes.get(i), dcmHandler);
         }
      }
   }

   private void prePostHandlers(String[] classes, List<String> existingClasses, boolean append) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      for (String prePostClass : classes) {
         prePostClass = prePostClass.trim();
         if (!existingClasses.contains(prePostClass)) {
            existingClasses.add(prePostClass);
            if (append) {
               getPrePostHandlers().add(0, (DBMigrationPrePostHandler)Class.forName(prePostClass).newInstance());
            } else {
               getPrePostHandlers().add((DBMigrationPrePostHandler)Class.forName(prePostClass).newInstance());
            }
         }
      }
   }

   private void loadSanityConfigurations() throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      String sanityHandlerClass = PROP.getProperty("sanity.test.handler.class");
      if (sanityHandlerClass != null && !sanityHandlerClass.trim().equals("")) {
         this.sanityTestConf = new DBMigrationHandlerFactory.SanityTestConf((SanityTestHandler)Class.forName(sanityHandlerClass.trim()).newInstance());
      } else {
         this.sanityTestConf = new DBMigrationHandlerFactory.SanityTestConf();
      }

      String confProp = PROP.getProperty("sanity.test.table");
      if (confProp != null) {
         for (String tableName : confProp.split(",")) {
            if (!tableName.trim().isEmpty()) {
               this.sanityTestConf.addTablePatterns(tableName.trim());
            }
         }
      }

      confProp = PROP.getProperty("sanity.test.table.exclude");
      if (confProp != null) {
         for (String tableNamex : confProp.split(",")) {
            if (!tableNamex.trim().isEmpty()) {
               this.sanityTestConf.addTableNameToExcludeList(tableNamex.trim());
            }
         }
      }

      confProp = PROP.getProperty("sanity.test.module");
      if (confProp != null) {
         for (String moduleName : confProp.split(",")) {
            if (!moduleName.trim().equals("")) {
               this.sanityTestConf.addModuleName(moduleName.trim());
            }
         }
      }

      confProp = PROP.getProperty("sanity.test.column.types");
      if (confProp != null) {
         for (String type : confProp.split(",")) {
            if (!type.trim().equals("*")) {
               this.sanityTestConf.addColumnTypes(type.trim());
            }
         }
      }

      for (Object key : PROP.keySet()) {
         String pattern = (String)key;
         if (pattern.matches("sanity\\.test\\..*\\.columns")) {
            String tabName = pattern.substring("sanity.test.".length(), pattern.indexOf(".columns"));
            if (!tabName.equals("<tablename>") && !tabName.trim().equals("")) {
               if (this.sanityTestConf.getTableColumnsTypes(tabName) != null && !this.sanityTestConf.getTableColumnsTypes(tabName).isEmpty()) {
                  throw new IllegalArgumentException(
                     "Tablename/Pattern [" + tabName + "] specified in both \"sanity.test.<tablename>.columns.type\" and \"sanity.test.<tablename>.columns\"."
                  );
               }

               this.sanityTestConf.addTableColumns(tabName.trim(), Arrays.asList(PROP.getProperty(pattern).split(", ")));
            }
         } else if (pattern.matches("sanity\\.test\\..*\\.column.types")) {
            String tabName = pattern.substring("sanity.test.".length(), pattern.indexOf(".column.type"));
            if (!tabName.equals("<tablename>") && !tabName.trim().equals("") && !tabName.trim().equals("*")) {
               if (this.sanityTestConf.getTableColumns(tabName) != null && !this.sanityTestConf.getTableColumns(tabName).isEmpty()) {
                  throw new IllegalArgumentException(
                     "Tablename/Pattern [" + tabName + "] specified in both \"sanity.test.<tablename>.columns.type\" and \"sanity.test.<tablename>.columns\"."
                  );
               }

               this.sanityTestConf.addTableColumnTypes(tabName.trim(), Arrays.asList(PROP.getProperty(pattern).split(", ")));
            }
         }
      }

      LOGGER.info("SanityTestConf ::: " + this.sanityTestConf);
   }

   public boolean processNonMickeyTables() {
      return !this.ignoreNonMickeyTables;
   }

   public DBMigrationHandlerFactory.SanityTestConf getSanityTestConf() {
      return this.sanityTestConf;
   }

   public int getBatchSizeForTable(String tableName) {
      Integer batchSize = TABLENAME_VS_BATCHSIZE.get(tableName);
      return batchSize != null ? batchSize : TABLENAME_VS_BATCHSIZE.get("default");
   }

   public int getWorkerPoolSize() {
      return workerPoolSize;
   }

   public String getConfiguration(String configurationName) {
      return PROP.getProperty(configurationName);
   }

   public String getConfiguration(String configurationName, String defaultValue) {
      String retVal = this.getConfiguration(configurationName);
      return retVal != null ? retVal : defaultValue;
   }

   public boolean getConfigurationAsBoolean(String configurationName) {
      String property = PROP.getProperty(configurationName);
      return property == null ? Boolean.FALSE : Boolean.valueOf(property);
   }

   public ProgressNotifier getProgressNotifier() {
      return notifier;
   }

   public ProgressNotifier getNewProgressNotifier() throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      String notifierClassName = this.getConfiguration("dbmigration.notifier");
      return (ProgressNotifier)Class.forName(
            notifierClassName != null ? notifierClassName.trim() : "com.adventnet.db.migration.notifier.ConsoleProgressNotifier"
         )
         .newInstance();
   }

   public boolean createDestDB() {
      return createDB;
   }

   public DBMigrationHandler getMigrationHandler(String moduleName, String tableName, DBMigrationHandlerFactory.HandlerLevel level) {
      for (DBMigrationHandlerFactory.HandlerResponsibility handlerResponsibility : HANDLER_CHAIN) {
         if (handlerResponsibility.getHandlerInfoType().ordinal() >= level.ordinal()) {
            switch (handlerResponsibility.getHandlerInfoType()) {
               case TABLE:
                  if (handlerResponsibility.contains(tableName)) {
                     return handlerResponsibility.getMickeyHandler();
                  }
                  break;
               case MODULE:
                  if (handlerResponsibility.contains(moduleName)) {
                     return handlerResponsibility.getMickeyHandler();
                  }
                  break;
               case ROW:
                  if (handlerResponsibility.contains(tableName)) {
                     return handlerResponsibility.getMickeyHandler();
                  }
            }
         }
      }

      return null;
   }

   public NonMickeyTablesMigrationHandler getNonMickeyMigrationHandler(String tableName, DBMigrationHandlerFactory.HandlerLevel level) {
      for (DBMigrationHandlerFactory.HandlerResponsibility handlerResponsibility : NONMICKEY_HANDLER_CHAIN) {
         if (handlerResponsibility.getHandlerInfoType() == level && handlerResponsibility.contains(tableName)) {
            return handlerResponsibility.getNonMickeyHandler();
         }
      }

      return this.defaultNonMickeyHandler;
   }

   public Set<String> getSkippedTableList() {
      return TABLE_SKIP_LIST;
   }

   public boolean ignoreTableData(String tableName) {
      Boolean isIgnored = IGNORE_TABLEDATA_LIST.contains(tableName);
      if (!isIgnored) {
         for (String key : IGNORE_TABLEDATA_LIST) {
            Pattern pattern = Pattern.compile(key, 2);
            if (pattern.matcher(tableName).matches()) {
               isIgnored = true;
               break;
            }
         }
      }

      return isIgnored;
   }

   public void addToSkipList(String tableName) {
      TABLE_SKIP_LIST.add(tableName);
   }

   public void addToSkipList(List<String> tableNames) throws QueryConstructionException, SQLException {
      TABLE_SKIP_LIST.addAll(tableNames);
      DBMigrationStatusUpdater.skipTableCreation(tableNames);
   }

   private Set<String> getTableAllNamesDefinedInDDFiles() throws Exception {
      if (tableNames == null) {
         tableNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

         try {
            for (Object moduleName : MetaDataUtil.getAllModuleNames()) {
               LOGGER.fine("Processing DD files in module ::: " + moduleName);
               DataDictionary dd = null;
               if (moduleName.equals("Persistence")) {
                  URL url = DataDictionaryParser.class.getResource("/com/adventnet/db/persistence/metadata/conf/data-dictionary.xml");
                  dd = DataDictionaryParser.getDataDictionary(url);
               } else if (moduleName.equals("MetaPersistence")) {
                  URL url = DataDictionaryParser.class.getResource("/com/adventnet/db/persistence/metadata/conf/meta-dd.xml");
                  dd = DataDictionaryParser.getDataDictionary(url);
               } else {
                  String modulePath = server_home + File.separator + "conf" + File.separator + (String)moduleName + File.separator;
                  File ddFile = new File(modulePath + "dd-files.xml");
                  if (!ddFile.exists()) {
                     ddFile = new File(modulePath + "data-dictionary.xml");
                     if (!ddFile.exists()) {
                        LOGGER.fine("DD file not exists in module " + moduleName);
                        continue;
                     }
                  }

                  LOGGER.info("dd url:: " + ddFile.getAbsolutePath());
                  dd = DataDictionaryParser.getDataDictionary(new URL(URLDecoder.decode(ddFile.toURI().toURL().toExternalForm(), "UTF-8")));
               }

               for (Object td : dd.getTableDefinitions()) {
                  tableNames.add(((TableDefinition)td).getTableName());
               }
            }
         } catch (Exception var6) {
            var6.printStackTrace();
            throw var6;
         }
      }

      return tableNames;
   }

   public boolean canSkippableTable(String tableName) {
      return !tableNames.contains(tableName);
   }

   public static List<DBMigrationPrePostHandler> getPrePostHandlers() {
      return PRE_POST_HANDLERS;
   }

   public static Map<String, DCMigrationHandler> getDCMHandlers() {
      return DCTYPEVSMIGRATIONHANDLER;
   }

   public static enum HandlerLevel {
      TABLE,
      MODULE,
      ROW;
   }

   protected class HandlerResponsibility {
      private DBMigrationHandler handler = null;
      private NonMickeyTablesMigrationHandler nonMickeyHandler = null;
      private Set<String> responsibilityIndex = new TreeSet<>();
      private DBMigrationHandlerFactory.HandlerLevel handlerInfoType = null;

      public HandlerResponsibility(DBMigrationHandler handler, DBMigrationHandlerFactory.HandlerLevel handlerInfoType) {
         this.handler = handler;
         this.handlerInfoType = handlerInfoType;
      }

      public HandlerResponsibility(NonMickeyTablesMigrationHandler handler, DBMigrationHandlerFactory.HandlerLevel handlerInfoType) {
         this.nonMickeyHandler = handler;
         this.handlerInfoType = handlerInfoType;
      }

      public void addResponsibility(String responsibility) {
         this.responsibilityIndex.add(responsibility);
      }

      public boolean contains(String keyPattern) {
         boolean contains = this.responsibilityIndex.contains(keyPattern);
         if (!contains) {
            for (String key : this.responsibilityIndex) {
               Pattern pattern = Pattern.compile(key, 2);
               if (pattern.matcher(keyPattern).matches()) {
                  contains = true;
                  break;
               }
            }
         }

         return contains;
      }

      public DBMigrationHandler getMickeyHandler() {
         return this.handler;
      }

      public NonMickeyTablesMigrationHandler getNonMickeyHandler() {
         return this.nonMickeyHandler;
      }

      public DBMigrationHandlerFactory.HandlerLevel getHandlerInfoType() {
         return this.handlerInfoType;
      }

      @Override
      public String toString() {
         String nl = System.getProperty("line.separator");
         StringBuilder strBuff = new StringBuilder();
         strBuff.append("Handler Name\t:: ").append(this.handler != null ? this.handler.getHandlerName() : this.nonMickeyHandler.getHandlerName()).append(nl);
         strBuff.append("Handler for\t:: ").append(this.handlerInfoType).append(nl);
         strBuff.append("Handler property\t:: ").append(this.responsibilityIndex).append(nl);
         return strBuff.toString();
      }
   }

   public class SanityTestConf {
      private List<String> moduleNames = new ArrayList<>();
      private List<String> tablePatterns = new ArrayList<>();
      private Map<String, List<String>> tablenameVsColumns = new HashMap<>();
      private Map<String, List<String>> tablenameVsColumnsTypes = new HashMap<>();
      private List<String> columnTypes = new ArrayList<>();
      private SanityTestHandler sanityTestHandler;
      private List<String> excludeTables = new ArrayList<>();

      @Override
      public String toString() {
         String nl = System.getProperty("line.separator");
         StringBuilder buff = new StringBuilder();
         buff.append("Module names ::: ").append(this.moduleNames).append(nl);
         buff.append("Table names  ::: ").append(this.tablePatterns).append(nl);
         buff.append("tablenameVsColumnsTypes ::: ").append(this.tablenameVsColumnsTypes).append(nl);
         buff.append("tablenameVsColumns \t:: ").append(this.tablenameVsColumns).append(nl);
         buff.append("columnTypes   ::: ").append(this.columnTypes).append(nl);
         buff.append("excludeTables  ::: ").append(this.excludeTables).append(nl);
         return buff.toString();
      }

      public SanityTestConf() {
         this.moduleNames.add("Persistence");
         this.moduleNames.add("MetaPersistence");
      }

      public SanityTestConf(SanityTestHandler handler) {
         this.sanityTestHandler = handler;
      }

      public void invokeHandler(SelectQuery sQuery) {
         if (this.sanityTestHandler != null) {
            this.sanityTestHandler.preInvokeForSelectSQL(sQuery);
         }
      }

      public boolean isDiffIgnorable(String tableName, JSONObject diffObj) {
         return this.sanityTestHandler != null ? this.sanityTestHandler.isDiffIgnorable(tableName, diffObj) : false;
      }

      public List<String> getModuleNames() {
         return this.moduleNames;
      }

      public void addModuleName(String moduleName) {
         this.moduleNames.add(moduleName);
      }

      public List<String> getTablePatterns() {
         return this.tablePatterns;
      }

      public List<String> getExcludeTablePatterns() {
         return this.excludeTables;
      }

      public void addTablePatterns(String tablePattern) {
         this.tablePatterns.add(tablePattern);
      }

      public void addTableNameToExcludeList(String tablePattern) {
         this.excludeTables.add(tablePattern);
      }

      public List<String> getTableColumns(String tableName) {
         List<String> list = this.tablenameVsColumns.get(tableName);
         if (list == null) {
            for (String key : this.tablenameVsColumns.keySet()) {
               if (tableName.matches(key)) {
                  list = this.tablenameVsColumns.get(tableName);
                  break;
               }
            }
         }

         return list;
      }

      public void addTableColumns(String tableName, List<String> tableColumns) {
         if (!tableColumns.isEmpty()) {
            this.tablenameVsColumns.put(tableName, tableColumns);
         }
      }

      public List<String> getTableColumnsTypes(String tableName) {
         List<String> list = this.tablenameVsColumnsTypes.get(tableName);
         if (list == null) {
            for (String key : this.tablenameVsColumnsTypes.keySet()) {
               if (tableName.matches(key)) {
                  list = this.tablenameVsColumnsTypes.get(tableName);
                  break;
               }
            }
         }

         return list != null ? list : this.getColumnTypes();
      }

      public void addTableColumnTypes(String tableName, List<String> tableColumnTypes) {
         if (!tableColumnTypes.isEmpty()) {
            this.tablenameVsColumnsTypes.put(tableName, tableColumnTypes);
         }
      }

      public List<String> getColumnTypes() {
         return this.columnTypes;
      }

      protected void addColumnTypes(String columnType) {
         if ((!columnType.equals("*") || this.columnTypes.isEmpty()) && !this.columnTypes.contains("*")) {
            this.columnTypes.add(columnType);
         } else {
            throw new IllegalArgumentException("Value of the property \"sanity.test.column.types\" should be either '*' or comma seperated columnNames.");
         }
      }
   }

   public static enum SanityTestLevel {
      TABLE,
      MODULE;
   }
}
