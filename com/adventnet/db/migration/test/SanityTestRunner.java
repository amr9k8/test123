package com.adventnet.db.migration.test;

import com.adventnet.db.migration.handler.DBMigrationHandlerFactory;
import com.adventnet.db.migration.notifier.ProgressNotifier;
import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class SanityTestRunner {
   Map<String, String> diffMap = new HashMap<>();
   private static final Logger LOGGER = Logger.getLogger(SanityTestRunner.class.getName());
   ExecutorService runnerPool = Executors.newFixedThreadPool(10);
   private List<String> archiveTables = new ArrayList<>();

   public SanityTestRunner(DBMigrationHandlerFactory.SanityTestConf sanityTestConf) throws Exception {
      try {
         List<String> moduleNames = sanityTestConf.getModuleNames();

         for (String moduleName : moduleNames) {
            Map<String, String> runSanityTestForModule = this.runSanityTestForModule(moduleName, sanityTestConf.getExcludeTablePatterns());
            this.diffMap.putAll(runSanityTestForModule);
         }

         List<String> tablePatterns = sanityTestConf.getTablePatterns();
         List<TableDefinition> tableDefinitions = new ArrayList<>();

         for (String tabName : tablePatterns) {
            TableDefinition tableDefinitionByName = MetaDataUtil.getTableDefinitionByName(tabName);
            if (tableDefinitionByName != null) {
               tableDefinitions.add(tableDefinitionByName);
            } else {
               for (TableDefinition tableDefinition : MetaDataUtil.getTableDefinitions()) {
                  if (!moduleNames.contains(tableDefinition.getModuleName()) && tableDefinition.getTableName().matches(tabName)) {
                     tableDefinitions.add(tableDefinition);
                  }
               }
            }
         }

         ProgressNotifier newProgressNotifier = DBMigrationUtil.getHandlerFactory().getNewProgressNotifier();
         newProgressNotifier.printMessage("Running sanity test for defined tables...");
         Map<String, String> tablesDiff = this.runSanityTestForModule(tableDefinitions, newProgressNotifier);
         this.diffMap.putAll(tablesDiff);
         newProgressNotifier = DBMigrationUtil.getHandlerFactory().getNewProgressNotifier();
         newProgressNotifier.printMessage("Running sanity test for Non Mickey tables...");
         List<String> nonMickeyTables = new ArrayList<>();
         List<String> nonMickeyTableAndArchiveTableList = new ArrayList<>(DBMigrationUtil.getNonMickeyTables());
         this.archiveTables = DBMigrationUtil.getArchiveTables();
         nonMickeyTableAndArchiveTableList.addAll(this.archiveTables);
         new HashMap();

         for (String tabNamex : tablePatterns) {
            if (nonMickeyTableAndArchiveTableList.contains(tabNamex)) {
               nonMickeyTables.add(tabNamex);
            } else {
               for (String nonMickeyTabName : nonMickeyTableAndArchiveTableList) {
                  Pattern pattern = Pattern.compile(tabNamex, 2);
                  if (pattern.matcher(nonMickeyTabName).matches()) {
                     nonMickeyTables.add(nonMickeyTabName);
                  }
               }
            }
         }

         Map<String, String> var25 = this.runSanityTestForNonMickeyTables(nonMickeyTables, newProgressNotifier, sanityTestConf.getExcludeTablePatterns());
         this.diffMap.putAll(var25);
         printDiff(this.diffMap, newProgressNotifier);
         newProgressNotifier.printMessage("\nSanity test status :: " + (!this.diffMap.isEmpty() ? "FAILED\n" : "PASSED\n"));
      } catch (Exception var15) {
         var15.printStackTrace();
         ProgressNotifier newProgressNotifier = DBMigrationUtil.getHandlerFactory().getNewProgressNotifier();
         newProgressNotifier.printMessage("\nSanity test status :: FAILED\n");
         newProgressNotifier.printMessage("Exception occured while running Sanity test.");
         throw var15;
      }
   }

   public Map<String, String> runSanityTestForNonMickeyTables(List<String> nonMickeyTableNames, ProgressNotifier notifier, List<String> excludeTablePatterns) throws Exception {
      Map<String, String> diffMap = new ConcurrentHashMap<>();
      notifier.initialize(new ArrayList<>(), nonMickeyTableNames.size());

      for (String tabName : nonMickeyTableNames) {
         if (!this.isTableToBeExcluded(tabName, excludeTablePatterns)) {
            this.runSanityTestForTable(tabName, notifier, diffMap);
         } else {
            notifier.startedProcessingTable(tabName);
            LOGGER.warning("Table [" + tabName + "] is skipped by configuration, hence skipping sanity test.");
            notifier.completedProcessingTable(tabName);
         }
      }

      this.waitForTaskCompletion();
      return Collections.unmodifiableMap(diffMap);
   }

   public Map<String, String> getSanityDiff() {
      return this.diffMap;
   }

   public Map<String, String> runSanityTestForModule(String moduleName, List<String> excludeTablePatterns) throws Exception {
      ProgressNotifier notifier = DBMigrationUtil.getHandlerFactory().getNewProgressNotifier();
      notifier.printMessage("Running sanity test for module " + moduleName);
      DataDictionary dataDictionary = MetaDataUtil.getDataDictionary(moduleName);
      if (dataDictionary == null) {
         LOGGER.warning("data-dictionary is not found for the module " + moduleName + ". Hence skipped.");
         return new ConcurrentHashMap<>();
      } else if (excludeTablePatterns.isEmpty()) {
         return this.runSanityTestForModule(dataDictionary.getTableDefinitions(), notifier);
      } else {
         List<TableDefinition> tablesToBeTested = new ArrayList<>();

         for (TableDefinition tabDef : dataDictionary.getTableDefinitions()) {
            if (!this.isTableToBeExcluded(tabDef.getTableName(), excludeTablePatterns)) {
               tablesToBeTested.add(tabDef);
            }
         }

         return this.runSanityTestForModule(tablesToBeTested, notifier);
      }
   }

   private boolean isTableToBeExcluded(String tableName, List<String> excludeTablePatterns) {
      if (excludeTablePatterns.contains(tableName)) {
         return true;
      } else {
         for (String pattern : excludeTablePatterns) {
            if (tableName.matches(pattern)) {
               return true;
            }
         }

         return false;
      }
   }

   public Map<String, String> runSanityTestForModule(List<TableDefinition> tableDefinitions, ProgressNotifier notifier) throws Exception {
      Map<String, String> moduleDiffMap = new ConcurrentHashMap<>();
      notifier.initialize(new ArrayList<>(), tableDefinitions.size());

      for (TableDefinition tableDefinition : tableDefinitions) {
         if (!DBMigrationUtil.getHandlerFactory().getSkippedTableList().contains(tableDefinition.getTableName())
            && tableDefinition.creatable()
            && !tableDefinition.isTemplate()) {
            this.runSanityTestForTable(tableDefinition.getTableName(), notifier, moduleDiffMap);
         } else {
            notifier.startedProcessingTable(tableDefinition.getTableName());
            LOGGER.warning("Table [" + tableDefinition.getTableName() + "] is skipped by configuration, hence skipping sanity test.");
            notifier.completedProcessingTable(tableDefinition.getTableName());
         }
      }

      this.waitForTaskCompletion();
      return Collections.unmodifiableMap(moduleDiffMap);
   }

   public void runSanityTestForTable(String tableName, ProgressNotifier notifier, Map<String, String> diffMap) throws MetaDataException {
      this.submitTaskInWorkerPool(new SanityTestTask(tableName, notifier, diffMap, this.runnerPool, this.archiveTables.contains(tableName)));
   }

   protected void submitTaskInWorkerPool(SanityTestTask task) {
      this.runnerPool.submit(task);
   }

   public void waitForTaskCompletion() throws InterruptedException {
      LOGGER.info("Waiting for Task completion");

      while (((ThreadPoolExecutor)this.runnerPool).getActiveCount() != 0) {
         if (this.runnerPool.isShutdown()) {
            throw new InterruptedException("Runner pool execution terminated forcibly...");
         }

         LOGGER.info("Total no of active workers ::: " + ((ThreadPoolExecutor)this.runnerPool).getActiveCount());
         Thread.sleep(1000L);
      }

      if (this.runnerPool.isShutdown()) {
         throw new InterruptedException("Runner pool execution terminated forcibly...");
      }
   }

   public void shutdownWorkerPool(boolean forcibly) throws Exception {
      if (!forcibly) {
         this.runnerPool.shutdown();
         this.waitForWorkerPoolShutdown();
      } else {
         this.runnerPool.shutdownNow();
      }
   }

   protected void waitForWorkerPoolShutdown() throws InterruptedException {
      while (!this.runnerPool.isTerminated()) {
         Thread.sleep(1000L);
      }
   }

   private static void printDiff(Map<String, String> diffMap, ProgressNotifier notifier) {
      if (!diffMap.isEmpty()) {
         notifier.printMessage("Please refer logs for sanity test diff report.");
         LOGGER.severe("Sanity test diff");

         for (String key : diffMap.keySet()) {
            LOGGER.info(key + " :: " + diffMap.get(key));
         }
      }
   }
}
