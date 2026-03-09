package com.adventnet.db.schema.analyze;

import com.adventnet.db.schema.analyze.notifier.SchemaAnalyzerProgressNotifier;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.tree.ConfTree;
import com.zoho.conf.tree.ConfTreeBuilder;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Logger;

public class SchemaComparatorConfiguration {
   static String confFilePath = AppResources.SERVER_HOME + File.separator + "conf" + File.separator + "schema_analyzer.conf";
   private static final Logger LOGGER = Logger.getLogger(SchemaComparatorConfiguration.class.getName());
   static ConfTree confTree = null;
   private static List<SchemaComparatorPrePostHandler> prePostHandlers = new ArrayList<>();
   private static SchemaComparatorHandler compHandler = null;
   private static boolean checkAbandonedRows = false;
   private static SchemaAnalyzerProgressNotifier notifier = null;
   private static int workerPoolSize = 10;
   private static boolean isMetaDataToBeLoadedFromXML = true;

   public SchemaComparatorConfiguration(Properties props) throws Exception {
      confTree = ((ConfTreeBuilder)ConfTreeBuilder.confTree().withConfigurations(props)).build();
      LOGGER.info("configurations:: " + confTree);
      this.initializeVariables();
   }

   private void initializeVariables() throws Exception {
      String prePostHandlersClasses = this.getConfigurationValue("schema.comparator.prepost.handlers");
      if (prePostHandlersClasses != null) {
         for (String handlerClass : prePostHandlersClasses.split(",")) {
            prePostHandlers.add((SchemaComparatorPrePostHandler)Class.forName(handlerClass).newInstance());
         }
      }

      String dbName = PersistenceInitializer.getConfigurationValue("dbName");
      String compHandlerClass = this.getConfigurationValue(dbName + ".schema.comparator.handler");
      if (compHandlerClass != null) {
         compHandler = (SchemaComparatorHandler)Class.forName(compHandlerClass).newInstance();
      } else {
         compHandlerClass = this.getConfigurationValue("schema.comparator.handler");
         if (compHandlerClass != null) {
            compHandler = (SchemaComparatorHandler)Class.forName(compHandlerClass).newInstance();
         }
      }

      if (compHandler == null && PersistenceInitializer.onSAS()) {
         compHandler = (SchemaComparatorHandler)Class.forName("com.adventnet.db.schema.analyze.ZohoSchemaComparatorHandler").newInstance();
      }

      String confStr = this.getConfigurationValue("check.abandoned.rows");
      if (confStr != null) {
         checkAbandonedRows = Boolean.valueOf(confStr);
      }

      notifier = this.getNewProgressNotifier();
      String size = this.getConfigurationValue("worker.pool.size");
      if (size != null) {
         workerPoolSize = Integer.parseInt(size);
      }

      String configVal = this.getConfigurationValue("load.metadata.from.ddxml");
      if (configVal == null) {
         isMetaDataToBeLoadedFromXML = true;
      } else {
         isMetaDataToBeLoadedFromXML = Boolean.valueOf(configVal);
      }
   }

   public SchemaComparatorConfiguration() throws Exception {
      File schemaComparatorConf = new File(System.getProperty("schema.comparator.config.file.path", confFilePath));
      if (!schemaComparatorConf.exists()) {
         LOGGER.info("schema_analyzer.conf file not found...");
      } else {
         confTree = ((ConfTreeBuilder)ConfTreeBuilder.confTree().fromConfFile(confFilePath)).build();
         LOGGER.info("schema_analyzer.conf file is initialized");
         LOGGER.info("configurations:: " + confTree);
      }

      this.initializeVariables();
   }

   public SchemaAnalyzerProgressNotifier getNewProgressNotifier() throws InstantiationException, IllegalAccessException, ClassNotFoundException {
      String notifierClassName = this.getConfigurationValue("schema.analyzer.notifier");
      return (SchemaAnalyzerProgressNotifier)Class.forName(
            notifierClassName != null ? notifierClassName.trim() : "com.adventnet.db.schema.analyze.notifier.ConsoleProgressBar"
         )
         .newInstance();
   }

   public SchemaAnalyzerProgressNotifier getProgressNotifier() {
      return notifier;
   }

   public void setProgressNotifier(SchemaAnalyzerProgressNotifier notifierObj) {
      notifier = notifierObj;
   }

   public List<SchemaComparatorPrePostHandler> getPrePostHandlers() {
      return prePostHandlers;
   }

   public void addToSchemaComparatorPrePostHandler(SchemaComparatorPrePostHandler handler) {
      prePostHandlers.add(handler);
   }

   public void setSchemaComparatorPrePostHandler(List<SchemaComparatorPrePostHandler> handlers) {
      prePostHandlers = handlers;
   }

   public SchemaComparatorHandler getSchemaComparatorHandler() {
      return compHandler;
   }

   public void setSchemaComparatorHandler(SchemaComparatorHandler handler) {
      compHandler = handler;
   }

   public String getConfigurationValue(String config) {
      return confTree == null ? null : confTree.get(config);
   }

   public boolean getConfigurationValueAsBoolean(String config) {
      String confStr = confTree == null ? null : confTree.get(config);
      return confStr == null ? Boolean.FALSE : Boolean.valueOf(confStr);
   }

   public boolean isAbandonedRowsCheckEnabled() {
      return checkAbandonedRows;
   }

   public void enableAbandonedRowsCheck() {
      checkAbandonedRows = true;
   }

   public void disableAbandonedRowsCheck() {
      checkAbandonedRows = false;
   }

   public int getWorkerPoolSize() {
      return workerPoolSize;
   }

   public void setWorkerPoolSize(int size) {
      workerPoolSize = size;
   }

   public boolean isMetaDataToBeLoadedFromDDXml() {
      return isMetaDataToBeLoadedFromXML;
   }

   public void disableMetaDataLoadingFromXML() {
      isMetaDataToBeLoadedFromXML = false;
   }

   public void enableMetaDataLoadingFromXML() {
      isMetaDataToBeLoadedFromXML = true;
   }
}
