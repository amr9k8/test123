package com.adventnet.persistence;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.util.CreateSchema;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.mfw.ConfPopulator;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.mfw.ServerFailureException;
import com.adventnet.mfw.Starter;
import com.adventnet.mfw.modulestartup.ModuleStartStopProcessorUtil;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.conf.Configuration;
import com.zoho.mickey.startup.MEServer;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ConcurrentStartupUtil {
   private static final Logger LOGGER = Logger.getLogger(ConcurrentStartupUtil.class.getName());
   private static final String TABLECREATION = "tableCreation";
   private static final String FKCREATION = "fkconstraint";
   private static final String MODULEPOPULATION = "modulePopulation";
   protected static ExecutorService creationThreadPool = null;
   private static ExecutorService dataPopulationThreadPool = null;
   private static CreateSchema createSchema = null;
   private static Set skippedTables = new HashSet();
   private static Set createdTables = new HashSet();
   private static Set completedModules = new HashSet();
   private static HashMap moduleVsModuleLevel = new HashMap();
   private static Map<Integer, Set> modulelevels = new TreeMap<>();
   private static boolean isConcurrentModulesEnabled = false;
   private static boolean isConcurrentTableCreationEnabled = false;
   private static boolean isConcurrentFKCreationEnabled = false;
   private static boolean isCalledFromStartup = false;
   private static String server_home = AppResources.SERVER_HOME;

   public static void initializeConcurrentStartupUtil() {
      createSchema = new CreateSchema();
      initializeExecutor();
      isCalledFromStartup = true;
   }

   public static void cleanup() {
      try {
         LOGGER.log(Level.FINER, "Shutting down the executors");
         shutdownWorkerPool(false, creationThreadPool);
         shutdownWorkerPool(false, dataPopulationThreadPool);
      } catch (InterruptedException var1) {
         var1.printStackTrace();
      }
   }

   private static void loadAllDBSchemas() throws IOException, PersistenceException, SQLException {
      for (String moduleName : MetaDataUtil.getAllModuleNames()) {
         String moduleDir = new File(System.getProperty("server.dir") + "/conf/" + moduleName).getCanonicalPath();
         String schemaFileName = moduleDir + "/" + PersistenceInitializer.getConfigurationValue("DBName") + "/DatabaseSchema.conf";
         loadDBSchema(schemaFileName);
      }
   }

   private static void loadDBSchema(String schemaFileName) throws PersistenceException, SQLException, IOException {
      File schemaFile = new File(schemaFileName);
      if (schemaFile.exists()) {
         InputStream stream = null;

         try {
            LOGGER.log(Level.INFO, "Loading schemaFileName :: {0}", schemaFileName);
            stream = new FileInputStream(schemaFile);
            createSchema.create(true, false, stream);
         } finally {
            if (stream != null) {
               stream.close();
            }
         }
      }
   }

   private static void loadCreatedTables() throws SQLException {
      LOGGER.log(Level.FINE, "loading created tables");
      ResultSet tableSet = null;
      Connection con = null;

      try {
         con = RelationalAPI.getInstance().getConnection();
         DatabaseMetaData metaData = con.getMetaData();
         tableSet = metaData.getTables(null, null, "%", new String[]{"TABLE"});

         while (tableSet.next()) {
            createdTables.add(tableSet.getString(3).toLowerCase(Locale.ENGLISH));
         }

         LOGGER.log(Level.FINE, "Tables already present in db {0}", createdTables);
      } finally {
         if (tableSet != null) {
            tableSet.close();
         }

         if (con != null) {
            con.close();
         }
      }
   }

   private static void createTable(TableDefinition td) throws CloneNotSupportedException {
      if (td == null || !createdTables.contains(td.getTableName().toLowerCase(Locale.ENGLISH)) && !td.isTemplate()) {
         creationThreadPool.submit(
            new ConcurrentStartupUtil.ConcurrentStartupTask(td.getModuleName(), (TableDefinition)td.cloneWithoutFK(), td, "tableCreation")
         );
      } else {
         LOGGER.log(Level.FINE, "table {0} creation skipped", td.getTableName());
         skippedTables.add(td.getTableName());
      }
   }

   private static void createTablesParallely() throws MetaDataException, CloneNotSupportedException, SQLException {
      loadCreatedTables();
      TableDefinition td = null;
      Enumeration e = MetaDataUtil.getAllTableDefinitions();

      while (e.hasMoreElements()) {
         td = (TableDefinition)e.nextElement();
         createTable(td);
      }
   }

   private static void addFKConstraint(TableDefinition td) throws QueryConstructionException, SQLException {
      RelationalAPI api = RelationalAPI.getInstance();
      List<ForeignKeyDefinition> fkList = td.getForeignKeyList();
      if (fkList != null && !fkList.isEmpty()) {
         for (ForeignKeyDefinition fkDef : fkList) {
            AlterTableQuery addFk = new AlterTableQueryImpl(td.getTableName());
            addFk.addForeignKey(fkDef);
            api.alterTable(addFk);
         }
      }
   }

   private static void createFK(TableDefinition td) throws QueryConstructionException, SQLException {
      if (td != null && !skippedTables.contains(td.getTableName()) && td.creatable()) {
         if (isConcurrentFKCreationEnabled()) {
            creationThreadPool.submit(new ConcurrentStartupUtil.ConcurrentStartupTask(td.getModuleName(), td, td, "fkconstraint"));
         } else {
            addFKConstraint(td);
         }
      }
   }

   private static void createFKConstraints() throws QueryConstructionException, SQLException, MetaDataException {
      TableDefinition td = null;
      Enumeration e = MetaDataUtil.getAllTableDefinitions();
      LOGGER.log(Level.FINE, "Creating FK's for tables. Parallel FK Creation: {0}", new Object[]{isConcurrentFKCreationEnabled()});

      while (e.hasMoreElements()) {
         td = (TableDefinition)e.nextElement();
         createFK(td);
      }
   }

   public static boolean concurrentModuleCreation() throws ServerFailureException {
      LOGGER.log(Level.INFO, "Parallel Table Creation option is enabled");
      loadMetadata();
      validateModuleLevel();
      createAllTables();
      return isConcurrentModulePopulation() ? populateModules() : false;
   }

   protected static void createTables(String moduleName) throws Exception {
      DataDictionary dd = MetaDataUtil.getDataDictionary(moduleName);
      if (dd == null) {
         LOGGER.log(Level.INFO, "Skipping {0} module for parallelTableCreation", moduleName);
      } else {
         List<TableDefinition> tableDefList = dd.getTableDefinitions();

         for (TableDefinition td : tableDefList) {
            createTable(td);
         }

         waitForCreation();

         for (TableDefinition td : tableDefList) {
            createFK(td);
         }

         waitForCreation();
      }
   }

   private static void loadMetadata() throws ServerFailureException {
      try {
         String moduleFile = server_home + File.separator + "conf" + File.separator + "module.xml";
         DataObject dobj = Xml2DoConverter.transform(moduleFile);
         LOGGER.log(Level.FINER, "module Do: {0}", dobj);
         Iterator it = dobj.getRows("Module");
         long start = System.currentTimeMillis();

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String moduleName = r.get("MODULENAME").toString();
            String moduleDir = server_home + File.separator + "conf" + File.separator + moduleName;
            LOGGER.log(Level.FINEST, "DD loading for " + moduleDir);
            String ddFileName = moduleDir + "/dd-files.xml";
            File ddFile = new File(ddFileName);
            if (!ddFile.exists()) {
               ddFileName = moduleDir + "/data-dictionary.xml";
               ddFile = new File(ddFileName);
            }

            if (ddFile.exists()) {
               PersistenceInitializer.loadDDintoMetada(moduleName, moduleDir, ddFile);
            }
         }

         long end = System.currentTimeMillis();
         LOGGER.log(Level.FINE, "meta data loading tinme" + (end - start));
      } catch (Exception var10) {
         throw new ServerFailureException(10010, "Metadata loading failed while Concurrent server startup", var10);
      }
   }

   private static void createAllTables() throws ServerFailureException {
      try {
         long start_tot = System.currentTimeMillis();
         String outStr = "Creating Tables and schemas ::";
         ConsoleOut.print(outStr);
         LOGGER.log(Level.INFO, "Creating Schemas");
         long start = System.currentTimeMillis();
         loadAllDBSchemas();
         long end = System.currentTimeMillis();
         LOGGER.log(Level.FINE, "Schema creation time {0}", new Object[]{end - start});
         ((MEServer)Starter.getServerInstance()).setSplashMessage("Creating Schemas...", 5);
         LOGGER.log(Level.INFO, "Creating Tables");
         start = System.currentTimeMillis();
         createTablesParallely();
         waitForCreation();
         end = System.currentTimeMillis();
         LOGGER.log(Level.FINE, "table creation time" + (end - start));
         ((MEServer)Starter.getServerInstance()).setSplashMessage("Creating Tables...", 15);
         LOGGER.log(Level.INFO, "Creating Schema FK's");
         start = System.currentTimeMillis();
         createSchema.createFKConstraints();
         end = System.currentTimeMillis();
         LOGGER.log(Level.FINE, "Schema FKcreation time" + (end - start));
         ((MEServer)Starter.getServerInstance()).setSplashMessage("Creating Constraints...", 20);
         LOGGER.log(Level.INFO, "Creating FK's");
         start = System.currentTimeMillis();
         createFKConstraints();
         waitForCreation();
         end = System.currentTimeMillis();
         LOGGER.log(Level.FINE, "FKcreation time" + (end - start));
         ((MEServer)Starter.getServerInstance()).setSplashMessage("Creating Constraints...", 30);
         long end_tot = System.currentTimeMillis();
         printStatus(outStr, "COMPLETED");
         LOGGER.log(Level.INFO, "Total creation time" + (end_tot - start_tot));
      } catch (Exception var16) {
         throw new ServerFailureException(10012, "Table Creation failed Concurrent server startup", var16);
      } finally {
         try {
            shutdownWorkerPool(false, creationThreadPool);
         } catch (InterruptedException var15) {
            var15.printStackTrace();
         }
      }
   }

   private static boolean populateModules() throws ServerFailureException {
      try {
         Map moduleLevelMap = getModulesVsLevelmap();
         int progressRate = 30 / moduleLevelMap.size();
         int progress = 30;
         long start = System.currentTimeMillis();
         long totalPopulationTime = 0L;

         for (Object key : moduleLevelMap.keySet()) {
            Integer level = (Integer)key;
            Set<String> modules = (Set<String>)moduleLevelMap.get(level);
            long start1 = System.currentTimeMillis();

            for (String moduleName : modules) {
               LOGGER.log(Level.INFO, "Going to populate Module {0} Level {1}", new Object[]{level, moduleName});
               populateModule(moduleName);
               ConsoleOut.print(moduleName);
               printStatus(moduleName, "POPULATED_PARALLELY");
            }

            waitForPopulation();
            addCompletedModule(modules);
            long end1 = System.currentTimeMillis();
            LOGGER.log(Level.INFO, "Level {0} Population time {1} ", new Object[]{level, end1 - start1});
            ((MEServer)Starter.getServerInstance()).setSplashMessage("Initializing modules of level " + level + "...", progress);
            progress += progressRate;
         }

         long end = System.currentTimeMillis();
         totalPopulationTime = end - start;
         LOGGER.log(Level.INFO, "Total module population time Parallely {0}", new Object[]{totalPopulationTime});
         return true;
      } catch (Exception var15) {
         throw new ServerFailureException(10013, "Module population failed while concurrent server startup", var15);
      }
   }

   private static void populateModule(String moduleName) throws IOException {
      LOGGER.log(Level.INFO, "Population for module " + moduleName + " pulled inside the queue");
      dataPopulationThreadPool.submit(new ConcurrentStartupUtil.ConcurrentStartupTask(moduleName, "modulePopulation"));
   }

   private static final void initializeExecutor() {
      int threadPoolSize = Configuration.getInteger("concurrent.tablecreation.threads", Runtime.getRuntime().availableProcessors());
      creationThreadPool = Executors.newFixedThreadPool(threadPoolSize);
      dataPopulationThreadPool = Executors.newFixedThreadPool(threadPoolSize);
      LOGGER.log(Level.FINE, "Initialized table creation thread pool with size ::: {0} threads", threadPoolSize);
   }

   private static void waitForCreation() throws InterruptedException {
      waitForTaskCompletion(creationThreadPool);
   }

   private static void waitForPopulation() throws InterruptedException {
      waitForTaskCompletion(dataPopulationThreadPool);
   }

   private static final void waitForTaskCompletion(ExecutorService pool) throws InterruptedException {
      LOGGER.log(Level.FINE, "Waiting for Task completion");
      int threshold = 0;

      while (
         ((ThreadPoolExecutor)pool).getActiveCount() != 0
            || ((ThreadPoolExecutor)pool).getQueue().size() != 0
            || ((ThreadPoolExecutor)pool).getTaskCount() != ((ThreadPoolExecutor)pool).getCompletedTaskCount()
      ) {
         checkForPoolShutdown(pool);
         if (threshold % 30 == 0) {
            LOGGER.log(Level.FINE, "Total no of active workers ::: " + ((ThreadPoolExecutor)pool).getActiveCount());
            LOGGER.log(Level.FINE, "Total no of pending tasks  ::: " + ((ThreadPoolExecutor)pool).getQueue().size());
            LOGGER.log(Level.FINE, "Total no of submitted tasks  ::: " + ((ThreadPoolExecutor)pool).getTaskCount());
            LOGGER.log(Level.FINE, "Total no of completed tasks  ::: " + ((ThreadPoolExecutor)pool).getCompletedTaskCount());
            threshold = 0;
         }

         threshold++;
         Thread.sleep(100L);
      }

      checkForPoolShutdown(pool);
   }

   private static final void shutdownWorkerPool(boolean forcibly, ExecutorService executorPool) throws InterruptedException {
      if (!forcibly) {
         executorPool.shutdown();
         waitForWorkerPoolShutdown(executorPool);
      } else {
         executorPool.shutdownNow();
      }
   }

   private static void waitForWorkerPoolShutdown(ExecutorService executorPool) throws InterruptedException {
      while (!executorPool.isTerminated()) {
         Thread.sleep(1000L);
      }
   }

   private static final void checkForPoolShutdown(ExecutorService executorPool) throws InterruptedException {
      if (executorPool.isShutdown()) {
         throw new InterruptedException("WorkerPOOL execution terminated forcibly...");
      }
   }

   public static Map getParentModules() throws MetaDataException {
      long start = System.currentTimeMillis();
      Map<String, Set<String>> hierarchyMap = new HashMap<>();

      for (String module : MetaDataUtil.getAllDataDictionarNames()) {
         hierarchyMap.put(module, new HashSet<>());
      }

      for (TableDefinition td : MetaDataUtil.getTableDefinitions()) {
         String tableName = td.getTableName();
         String moduleName = td.getModuleName();

         for (String child : MetaDataUtil.getSlaveTableNames(tableName)) {
            String childModule = MetaDataUtil.getTableDefinitionByName(child).getModuleName();
            if (!childModule.equals(moduleName)) {
               hierarchyMap.get(childModule).add(moduleName);
            }
         }
      }

      long end = System.currentTimeMillis();
      LOGGER.log(Level.FINER, "FK Hierarchy Map construction. Map :{0}  Duration : {1}", new Object[]{hierarchyMap, end - start});
      return hierarchyMap;
   }

   private static Set getModuleNamesUptoLevel(Integer level) {
      Set<String> modules = new HashSet<>();

      for (int i = 1; i < level; i++) {
         modules.addAll(modulelevels.get(i));
      }

      return modules;
   }

   private static void validateModuleLevel() throws ServerFailureException {
      try {
         long start = System.currentTimeMillis();
         Map hierarchyMap = getParentModules();

         for (String moduleName : hierarchyMap.keySet()) {
            if (!moduleName.equals("MetaPersistence") && !moduleName.equals("Persistence")) {
               Set fkDependency = (Set)hierarchyMap.get(moduleName);
               Set userDefinedDependency = getModuleNamesUptoLevel(getModuleLevel(moduleName));
               LOGGER.log(
                  Level.FINER, "module Name [ {0} ] FKDependency {1} userDefinedDependency {2}", new Object[]{moduleName, fkDependency, userDefinedDependency}
               );
               if (userDefinedDependency.containsAll(fkDependency)) {
                  LOGGER.log(Level.FINER, "Module [ {0} ] level is definied correctly", new Object[]{moduleName});
               } else {
                  LOGGER.log(
                     Level.WARNING,
                     "Module level specified is incorrect. Dependent modules for module [ {0} ] should be atleast {1} where specified is {2}",
                     new Object[]{moduleName, fkDependency, userDefinedDependency}
                  );
               }
            }
         }

         long end = System.currentTimeMillis();
         LOGGER.log(Level.INFO, "Validating Module Level compelted. Duration: {0} ", new Object[]{end - start});
      } catch (MetaDataException var8) {
         var8.printStackTrace();
         throw new ServerFailureException(10011, "Module level validationg failed during Concurrent server startup", var8);
      }
   }

   private static void printStatus(String str, String msg) {
      String out = "";

      for (int i = str.length(); i < 50; i++) {
         out = out + " ";
      }

      out = out + "[ " + msg + " ]";
      ConsoleOut.println(out);
   }

   public static boolean isModuleCompleted(String moduleName) {
      return moduleName != null && completedModules.contains(moduleName);
   }

   private static void addCompletedModule(Set moduleNames) {
      completedModules.addAll(moduleNames);
   }

   private static Set getCompletedModules() {
      return completedModules;
   }

   public static void setModuleLevel(String moduleName, Integer level) {
      moduleVsModuleLevel.put(moduleName, level);
      Set set = modulelevels.get(level);
      if (set == null) {
         set = new HashSet();
      }

      set.add(moduleName);
      modulelevels.put(level, set);
   }

   private static Set getModules(Integer level) {
      return modulelevels.get(level);
   }

   private static Map getModulesVsLevelmap() {
      return modulelevels;
   }

   public static Integer getModuleLevel(String moduleName) {
      Integer level = (Integer)moduleVsModuleLevel.get(moduleName);
      if (level == null) {
         LOGGER.log(Level.WARNING, "Unknown module {0} name specified", new Object[]{moduleName});
         return -1;
      } else {
         return level;
      }
   }

   public static boolean isConcurrentTableCreationEnabled() {
      return isConcurrentTableCreationEnabled;
   }

   public static boolean isConcurrentTableCreation() {
      String dbName = PersistenceInitializer.getConfigurationValue("DBName");
      return dbName == null ? false : !dbName.equalsIgnoreCase("mysql") && isConcurrentTableCreationEnabled && isCalledFromStartup;
   }

   public static boolean isConcurrentModulesEnabled() {
      return isConcurrentModulesEnabled;
   }

   public static boolean isConcurrentModulePopulation() {
      String dbName = PersistenceInitializer.getConfigurationValue("DBName");
      return dbName == null ? false : dbName.equalsIgnoreCase("postgres") && isConcurrentTableCreation() && isConcurrentModulesEnabled;
   }

   private static boolean isConcurrentFKCreationEnabled() {
      return PersistenceInitializer.getConfigurationValue("DBName").equalsIgnoreCase("postgres") && isConcurrentFKCreationEnabled;
   }

   static void setConcurrentModulePopulation(boolean isEnabled) {
      isConcurrentModulesEnabled = isEnabled;
   }

   static {
      isConcurrentTableCreationEnabled = Configuration.getBoolean("concurrent.tablecreation");
      isConcurrentFKCreationEnabled = Configuration.getBoolean("concurrent.fkcreation");
      setConcurrentModulePopulation(Configuration.getBoolean("concurrent.modulepopulation"));
   }

   private static class ConcurrentStartupTask implements Callable<Boolean> {
      private String moduleName;
      private TableDefinition clone_td;
      private TableDefinition orig_td;
      private String operation;

      public ConcurrentStartupTask(String moduleName, TableDefinition clone_td, TableDefinition orig_td, String oper) {
         this.moduleName = moduleName;
         this.clone_td = clone_td;
         this.orig_td = orig_td;
         this.operation = oper;
      }

      public ConcurrentStartupTask(String moduleName, String oper) {
         this.moduleName = moduleName;
         this.operation = oper;
      }

      public Boolean call() throws Exception {
         try {
            if (this.operation.equalsIgnoreCase("tableCreation")) {
               ConcurrentStartupUtil.LOGGER
                  .log(Level.FINE, "Creatingg table module name: [ {0} ] tableName: [ {1} ] ", new Object[]{this.moduleName, this.clone_td.getTableName()});
               RelationalAPI.getInstance().createTable(this.clone_td, null, null);
            } else if (this.operation.equalsIgnoreCase("fkconstraint")) {
               ConcurrentStartupUtil.LOGGER
                  .log(
                     Level.FINE, "Creating FKConstraint module name: [ {0} ] tableName: [ {1} ] ", new Object[]{this.moduleName, this.clone_td.getTableName()}
                  );
               this.createFKConstraint();
            } else if (this.operation.equalsIgnoreCase("modulePopulation")) {
               ConcurrentStartupUtil.LOGGER.info("Population data for module: " + this.moduleName);
               this.populate(this.moduleName);
            }
         } catch (Exception var2) {
            ConcurrentStartupUtil.LOGGER
               .log(Level.INFO, "Error while creating {0} for table {1} module {2}", new Object[]{this.operation, this.orig_td.getTableName(), this.moduleName});
            var2.printStackTrace();
            ConcurrentStartupUtil.creationThreadPool.shutdownNow();
            throw var2;
         }

         return true;
      }

      private void createFKConstraint() throws QueryConstructionException, SQLException {
         ConcurrentStartupUtil.addFKConstraint(this.orig_td);
      }

      private void populate(String moduleName) throws Exception {
         try {
            ModuleStartStopProcessorUtil.execute_preStartProcesses(moduleName);
            long start = System.currentTimeMillis();
            PersistenceInitializer.addEntryInModuleTable(moduleName, null);
            String moduleDir = new File(System.getProperty("server.dir") + "/conf/" + moduleName).getCanonicalPath();
            PersistenceInitializer.loadDVHConf(moduleDir);
            PersistenceInitializer.loadPersonality(moduleName, moduleDir);

            try {
               ConfPopulator.populate(moduleDir, moduleName);
               long end = System.currentTimeMillis();
               ConcurrentStartupUtil.LOGGER
                  .log(Level.INFO, "Concurrent Conf population Module Name :[ " + moduleName + " ] Duration :[ " + (end - start) + " ]");
            } catch (Exception var7) {
               var7.printStackTrace();
               throw var7;
            }

            ModuleStartStopProcessorUtil.execute_postStartProcesses(moduleName);
         } catch (Exception var8) {
            Exception newException = new Exception("Exception while Populating Module " + moduleName);
            newException.initCause(var8);
            ConcurrentStartupUtil.dataPopulationThreadPool.shutdownNow();
            throw newException;
         }
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object call() throws Exception {
         return this.call();
      }
   }
}
