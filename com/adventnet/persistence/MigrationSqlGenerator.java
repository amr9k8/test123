package com.adventnet.persistence;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.SQLGenerator;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataAccess;
import com.adventnet.db.persistence.metadata.parser.DataDictionaryParser;
import com.adventnet.db.persistence.metadata.util.ISUMetaDataInfo;
import com.adventnet.db.persistence.metadata.util.LocalMetaDataInfo;
import com.adventnet.db.persistence.metadata.util.MetaDataInfo;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.adventnet.persistence.xml.DynamicValueHandlerRepositry;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.sas.container.AppResources;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MigrationSqlGenerator {
   private static final Logger LOGGER = Logger.getLogger(MigrationSqlGenerator.class.getName());
   private static SQLGenerator sqlGenClass = null;
   private static boolean skip_mickey_modules = Boolean.parseBoolean(System.getProperty("skip.mickey.modules", "true"));
   private static boolean loadMickeyMetadata = Boolean.getBoolean("load.mickey.metadata");
   private static List<String> mickeyModules = new ArrayList<>();
   static Set<String> ignoreTablesInDOXML = new HashSet<>();

   public static void generateSQLsForDOXML(StringBuilder sb, String doXMLFileName, List<File> dvhFiles) throws Exception {
      Iterator<Row> iterator = null;
      LOGGER.log(Level.INFO, "Going to generate INSERT SQLs for the do-xml :: [{0}]", doXMLFileName);
      DataObject data = Xml2DoConverter.transform(doXMLFileName);
      DynamicValueHandlerRepositry dvhRep = new DynamicValueHandlerRepositry();
      dvhRep.parse(DataDictionary.class.getResource("conf/dynamic-value-handlers.xml"));
      LOGGER.log(Level.INFO, "Loaded persistence dynamic-value-handlers.xml");

      for (File dvhFile : dvhFiles) {
         dvhRep.parse(new URL(URLDecoder.decode(dvhFile.toURI().toURL().toExternalForm(), "UTF-8")));
         LOGGER.log(Level.INFO, "Loaded the dynamic-value-handlers.xml :: " + dvhFile);
      }

      List<String> tableNames = data.getTableNames();
      List<String> sortedTableNames = PersistenceUtil.sortTables(tableNames);
      StringBuilder colBuffer = new StringBuilder();
      StringBuilder valBuffer = new StringBuilder();

      for (String tableName : sortedTableNames) {
         if (ignoreTablesInDOXML.contains(tableName)) {
            LOGGER.log(Level.INFO, "Not generating DOSQLs for the table :: [{0}]", tableName);
         } else {
            List<String> columnNames = MetaDataUtil.getTableDefinitionByName(tableName).getColumnNames();
            iterator = data.getRows(tableName);

            while (iterator.hasNext()) {
               colBuffer.setLength(0);
               valBuffer.setLength(0);
               Row row = iterator.next();
               List dirtyColumnIndices = row.getChangedColumnIndices();
               boolean appendComma = false;

               for (int i = 0; i < columnNames.size(); i++) {
                  int colIdx = i + 1;
                  Object value = row.get(colIdx);
                  String columnName = columnNames.get(i);
                  if (dirtyColumnIndices.contains(colIdx) || value instanceof UniqueValueHolder) {
                     if (appendComma) {
                        colBuffer.append(", ");
                        valBuffer.append(", ");
                     }

                     colBuffer.append("`");
                     colBuffer.append(columnName);
                     colBuffer.append("`");
                     if (value instanceof UniqueValueHolder) {
                        String genName = ((UniqueValueHolder)value).getGeneratorName();
                        valBuffer.append("'UVG::");
                        valBuffer.append(genName);
                        valBuffer.append("::");
                        valBuffer.append(value);
                        valBuffer.append("'");
                     } else if (isDVHColumn(tableName, columnName)) {
                        valBuffer.append("'DVH::");
                        valBuffer.append(columnName);
                        valBuffer.append("::");
                        valBuffer.append(value);
                        valBuffer.append("::DVH'");
                     } else {
                        valBuffer.append("'");
                        valBuffer.append(value);
                        valBuffer.append("'");
                     }

                     appendComma = true;
                  }
               }

               StringBuilder revBuffer = new StringBuilder();
               List<String> pkCols = row.getPKColumns();

               for (int ix = 0; ix < pkCols.size(); ix++) {
                  if (ix > 0) {
                     revBuffer.append(" AND ");
                  }

                  String columnName = pkCols.get(ix);
                  revBuffer.append("`");
                  revBuffer.append(columnName);
                  revBuffer.append("` = ");
                  Object value = row.get(ix + 1);
                  if (value instanceof UniqueValueHolder) {
                     String genName = ((UniqueValueHolder)value).getGeneratorName();
                     revBuffer.append("'UVG::");
                     revBuffer.append(genName);
                     revBuffer.append("::");
                     revBuffer.append(value);
                     revBuffer.append("'");
                  } else if (isDVHColumn(tableName, columnName)) {
                     revBuffer.append("'DVH::");
                     revBuffer.append(columnName);
                     revBuffer.append("::");
                     revBuffer.append(value);
                     revBuffer.append("::DVH'");
                  } else {
                     revBuffer.append("'");
                     revBuffer.append(value);
                     revBuffer.append("'");
                  }
               }

               sb.append("INSTALL $ INSERT INTO `");
               sb.append(tableName);
               sb.append("` (");
               sb.append(colBuffer.toString());
               sb.append(") VALUES (");
               sb.append(valBuffer.toString());
               sb.append(")\nREVERT  $ DELETE FROM `");
               sb.append(tableName);
               sb.append("` WHERE ");
               sb.append(revBuffer.toString());
               sb.append("\n\n");
            }
         }
      }
   }

   public static void generateSql(StringBuilder sb, String fileName, boolean isAppend) throws Exception {
      File sqlFileObj = new File(fileName);
      File parentDir = sqlFileObj.getParentFile();
      if (!parentDir.isDirectory()) {
         parentDir.mkdirs();
      }

      OutputStream sqlFileWrite = null;
      PrintStream printStream = null;

      try {
         sqlFileWrite = new FileOutputStream(sqlFileObj, isAppend);
         printStream = new PrintStream(sqlFileWrite);
         printStream.append(sb.toString());
      } finally {
         if (printStream != null) {
            printStream.close();
         }

         if (sqlFileWrite != null) {
            sqlFileWrite.close();
         }
      }
   }

   private static boolean isDVHColumn(String tableName, String columnName) {
      return DynamicValueHandlerRepositry.getDVHandlerTemplate(tableName, columnName) != null;
   }

   private static File getDDFile(String baseDir, String moduleName) throws Exception {
      File ddFile = new File(baseDir + File.separator + "conf" + File.separator + moduleName + File.separator + "dd-files.xml");
      if (!ddFile.exists()) {
         ddFile = new File(baseDir + File.separator + "conf" + File.separator + moduleName + File.separator + "data-dictionary.xml");
      }

      return ddFile;
   }

   private static void initializeDDs(String productHome, String ppmHome, List<File> latestDDFiles, List<File> dvhFiles, String sqlGenClassName, String dsname) throws Exception {
      LOGGER.log(Level.INFO, "Entered the method initializeDDs");
      URL metaDDURL = DataDictionary.class.getResource("conf/meta-dd.xml");
      MetaDataAccess.loadDataDictionary(metaDDURL, false);
      URL persDDURL = DataDictionary.class.getResource("conf/data-dictionary.xml");
      MetaDataAccess.loadDataDictionary(persDDURL, false);
      LOGGER.log(Level.INFO, "Loaded persistence module DD successfully.");
      String existingModuleXML = productHome + File.separator + "conf" + File.separator + "module.xml";
      String latestModuleXML = ppmHome + File.separator + "conf" + File.separator + "module.xml";
      boolean latestModuleXMLExists = new File(latestModuleXML).exists();
      DataObject moduleDO = Xml2DoConverter.transform(existingModuleXML);
      Iterator<Row> iterator = moduleDO.getRows("Module");
      List<URL> newListOfExtendedDDFiles = new ArrayList<>();
      List<URL> oldListOfExtendedDDFiles = new ArrayList<>();

      while (iterator.hasNext()) {
         Row row = iterator.next();
         String moduleName = (String)row.get(3);
         if ((!moduleName.equalsIgnoreCase("SAS") && !moduleName.equalsIgnoreCase("Scheduler") || !Boolean.getBoolean("skip.sas.modules"))
            && (loadMickeyMetadata || !skip_mickey_modules || !mickeyModules.contains(moduleName))) {
            File newConfFilePath = new File(ppmHome + File.separator + "conf" + File.separator + moduleName + File.separator + "extended_dd.attr");
            if (newConfFilePath.exists() && newConfFilePath.isFile()) {
               newListOfExtendedDDFiles.add(new URL(URLDecoder.decode(newConfFilePath.toURI().toURL().toExternalForm(), "UTF-8")));
            }

            File oldConfFilePath = new File(productHome + File.separator + "conf" + File.separator + moduleName + File.separator + "extended_dd.attr");
            if (oldConfFilePath.exists() && oldConfFilePath.isFile()) {
               oldListOfExtendedDDFiles.add(new URL(URLDecoder.decode(oldConfFilePath.toURI().toURL().toExternalForm(), "UTF-8")));
            }

            String dvhFileStr = File.separator + "conf" + File.separator + moduleName + File.separator + "dynamic-value-handlers.xml";
            File existingDDFile = getDDFile(productHome, moduleName);
            if (existingDDFile.exists()) {
               MetaDataAccess.loadDataDictionary(new URL(URLDecoder.decode(existingDDFile.toURI().toURL().toExternalForm(), "UTF-8")), false);
               LOGGER.log(Level.INFO, "Loaded the data-dictionary :: [{0}]", existingDDFile);
            }

            if (!latestModuleXMLExists) {
               addDDFilesintoList(moduleName, latestDDFiles, ppmHome);
               addDVHFiles(dvhFiles, productHome, ppmHome, dvhFileStr);
            }
         }
      }

      MetaDataUtil.loadCustomAttributes(oldListOfExtendedDDFiles, true, false);
      ISUMetaDataInfo.forNewAttributes = true;
      MetaDataUtil.loadCustomAttributes(newListOfExtendedDDFiles, true, false);
      ISUMetaDataInfo.forNewAttributes = false;
      if (latestModuleXMLExists) {
         moduleDO = Xml2DoConverter.transform(latestModuleXML);
         iterator = moduleDO.getRows("Module");

         while (iterator.hasNext()) {
            Row row = iterator.next();
            String moduleName = (String)row.get(3);
            if ((!moduleName.equalsIgnoreCase("SAS") && !moduleName.equalsIgnoreCase("Scheduler") || !Boolean.getBoolean("skip.sas.modules"))
               && (loadMickeyMetadata || !skip_mickey_modules || !mickeyModules.contains(moduleName))) {
               String dvhFileStrx = File.separator + "conf" + File.separator + moduleName + File.separator + "dynamic-value-handlers.xml";
               addDDFilesintoList(moduleName, latestDDFiles, ppmHome);
               addDVHFiles(dvhFiles, productHome, ppmHome, dvhFileStrx);
            }
         }
      }

      String dsAdapter = PersistenceInitializer.getConfigurationValue("DSAdapter");
      Properties dbadapter = PersistenceInitializer.getConfigurationProps(dsname != null ? dsname : dsAdapter);
      DBAdapter dbadap = (DBAdapter)Thread.currentThread().getContextClassLoader().loadClass(dbadapter.getProperty("dbadapter")).newInstance();
      if (sqlGenClassName != null) {
         sqlGenClass = (SQLGenerator)Thread.currentThread().getContextClassLoader().loadClass(sqlGenClassName).newInstance();
         dbadap.setSQLGenerator(sqlGenClass);
         sqlGenClass.setKey(PersistenceInitializer.getConfigurationValue("ECTag"));
      }

      dbadap.initialize(dbadapter);
   }

   private static void addDDFilesintoList(String moduleName, List latestDDFiles, String ppmHome) throws Exception {
      if (loadMickeyMetadata && !mickeyModules.contains(moduleName) || !loadMickeyMetadata) {
         File latestDDFile = getDDFile(ppmHome, moduleName);
         if (latestDDFile.exists()) {
            latestDDFiles.add(latestDDFile);
         }
      }
   }

   private static void removeDDsFromMetaData(String productHome, String ppmHome) throws Exception {
      String oldconf_dir = productHome + File.separator + "conf";
      String oldModuleXML = oldconf_dir + File.separator + "module.xml";
      DataObject old_moduleDO = Xml2DoConverter.transform(oldModuleXML);
      String newconf_dir = ppmHome + File.separator + "conf";
      String newModuleXML = newconf_dir + File.separator + "module.xml";
      DataObject new_moduleDO = Xml2DoConverter.transform(newModuleXML);
      removeDDsFromMetaData(oldconf_dir, old_moduleDO);
      removeDDsFromMetaData(newconf_dir, new_moduleDO);
      MetaDataUtil.clearConstrainsMap();
   }

   private static void removeDDsFromMetaData(String conf_dir, DataObject moduleDO) throws Exception {
      List<String> metaNames = new ArrayList<>();
      Iterator<Row> iterator = moduleDO.getRows("Module");

      while (iterator.hasNext()) {
         Row row = iterator.next();
         String moduleName = (String)row.get(3);
         if ((!moduleName.equalsIgnoreCase("SAS") && !moduleName.equalsIgnoreCase("Scheduler") || !Boolean.getBoolean("skip.sas.modules"))
            && (loadMickeyMetadata || !skip_mickey_modules || !mickeyModules.contains(moduleName))) {
            metaNames.add(moduleName);
         }
      }

      for (int i = metaNames.size() - 1; i >= 0; i--) {
         String module_dir = conf_dir + File.separator + metaNames.get(i);
         File module = new File(module_dir);
         File ddfiles = new File(module_dir + "/dd-files.xml");
         File ddxml = new File(module_dir + "/data-dictionary.xml");
         if (metaNames.get(i).equals("Persistence") || module.isDirectory() && (ddfiles.exists() || ddxml.exists())) {
            LOGGER.log(Level.INFO, "removeDataDictionaryConfiguration :: [{0}]", metaNames.get(i));
            if (MetaDataUtil.getDataDictionary(metaNames.get(i)) != null) {
               MetaDataUtil.removeDataDictionaryConfiguration(metaNames.get(i));
            }
         }
      }

      if (MetaDataUtil.getDataDictionary("MetaPersistence") != null) {
         MetaDataUtil.removeDataDictionaryConfiguration("MetaPersistence");
      }
   }

   private static void addDVHFiles(List<File> dvhFiles, String productHome, String ppmHome, String dvhFileStr) {
      File dvhFile = new File(ppmHome + dvhFileStr);
      if (!dvhFile.exists()) {
         dvhFile = new File(productHome + dvhFileStr);
      }

      if (dvhFile.exists()) {
         dvhFiles.add(dvhFile);
      }
   }

   public static StringBuilder getQueries(String[] args) throws Exception {
      String serverHome = args[0];
      String ppmHome = args[1];
      String sqlGenName = args[2];
      String dsname = args[3];
      String doXMLFileName = null;
      if (args.length > 4) {
         doXMLFileName = args[4];
      }

      LOGGER.log(
         Level.INFO,
         "serverHome :: [{0}], ppmHome :: [{1}], sqlGenName :: [{2}], dsname :: [{3}], doXMLFileName :: [{4}]",
         new Object[]{serverHome, ppmHome, sqlGenName, dsname, doXMLFileName}
      );
      List<File> latestDDFiles = new ArrayList<>();
      List<File> dvhFiles = new ArrayList<>();
      PersistenceInitializer.loadPersistenceForSqlCreation();
      LOGGER.log(Level.INFO, "Loading UDTs from directory :: {0}", ppmHome + File.separator + "conf" + File.separator + "udt");
      File propFile = new File(ppmHome + File.separator + "conf" + File.separator + "app.properties");
      if (propFile.exists()) {
         try (FileInputStream fis = new FileInputStream(propFile)) {
            Properties appProps = new Properties();
            appProps.load(fis);
            String propName = "ignore.udt.on.misconfiguration";
            String ignoreUdtOnMisConfig = appProps.getProperty(propName);
            if (ignoreUdtOnMisConfig != null) {
               AppResources.setProperty(propName, ignoreUdtOnMisConfig);
            }

            String propName1 = "generate.multiao.in.single.atq";
            String enableMultiOp = appProps.getProperty(propName1);
            if (enableMultiOp != null) {
               AppResources.setProperty(propName1, enableMultiOp);
            }

            String propName2 = "allow.index.for.blob";
            String allowBlobIndex = appProps.getProperty(propName2);
            if (allowBlobIndex != null) {
               AppResources.setProperty(propName2, allowBlobIndex);
            }
         }
      }

      DataTypeManager.initialize(ppmHome + File.separator + "conf" + File.separator + "udt");
      initializeDDs(serverHome, ppmHome, latestDDFiles, dvhFiles, sqlGenName, dsname);
      DataModelUpdateUtil.initSQLGenerator(sqlGenClass);
      StringBuilder queries = new StringBuilder();
      if (doXMLFileName == null) {
         queries = generateDDQueries(queries, latestDDFiles);
      } else {
         queries = generateDOQueries(queries, doXMLFileName, dvhFiles);
      }

      removeDDsFromMetaData(serverHome, ppmHome);
      LOGGER.log(Level.INFO, "Finished.");
      return queries;
   }

   private static StringBuilder generateDDQueries(StringBuilder sb, List<File> latestDDFiles) throws Exception {
      sb.append("\n-- INSTALL and REVERT queries of data-dictionary changes\n");
      MetaDataInfo newMetaDataInfo = new LocalMetaDataInfo();
      URL metaDDURL = DataDictionary.class.getResource("conf/meta-dd.xml");
      newMetaDataInfo.addDataDictionaryConfiguration(DataDictionaryParser.getDataDictionary(metaDDURL));
      URL persDDURL = DataDictionary.class.getResource("conf/data-dictionary.xml");
      newMetaDataInfo.addDataDictionaryConfiguration(DataDictionaryParser.getDataDictionary(persDDURL));
      LOGGER.log(Level.INFO, "Loaded persistence module DD successfully in the new build's localmetadatainfo.");

      for (File latestDDFile : latestDDFiles) {
         LOGGER.log(Level.INFO, "Going to generate the DD diff for the data-dictionary :: [{0}]", latestDDFile);
         DataDictionary latestDD = DataDictionaryParser.getDataDictionary(new URL(URLDecoder.decode(latestDDFile.toURI().toURL().toExternalForm(), "UTF-8")));
         newMetaDataInfo.addDataDictionaryConfiguration(latestDD);
         DataDictionary oldDD = MetaDataUtil.getDataDictionary(latestDD.getName());
         DataModelUpdateUtil.generateChangesForDD(oldDD, latestDD, sb);
      }

      return sb;
   }

   private static StringBuilder generateDOQueries(StringBuilder sb, String doXMLFileName, List<File> dvhFiles) throws Exception {
      if (doXMLFileName != null && new File(doXMLFileName).exists()) {
         sb.append("\n-- INSTALL and REVERT queries of the newly added entries of the do-xml :: ");
         sb.append(doXMLFileName);
         sb.append("\n\n");
         generateSQLsForDOXML(sb, doXMLFileName, dvhFiles);
      }

      return sb;
   }

   public static void main(String[] args) throws Exception {
      if (args.length < 3) {
         LOGGER.log(Level.INFO, "Three parameters are required to use this tool.\n1. SQLGenerator class name.\n2. Product Home.\n3. PPM Home");
      } else {
         String sqlGenClassName = args[0];
         String serverHome = args[1];
         String ppmHome = args[2];
         String doXMLFileName = null;
         if (args.length > 3) {
            doXMLFileName = args[3];
         }

         LOGGER.log(
            Level.INFO,
            "sqlGenerator Class :: [{0}], serverHome :: [{1}], ppmHome :: [{2}], doXMLFileName :: [{3}]",
            new Object[]{sqlGenClassName, serverHome, ppmHome, doXMLFileName}
         );
         AppResources.setProperty("server.home", serverHome);
         List<File> latestDDFiles = new ArrayList<>();
         List<File> dvhFiles = new ArrayList<>();
         PersistenceInitializer.loadPersistenceForSqlCreation();
         String udtFilePath = ppmHome + File.separator + "conf" + File.separator + "udt";
         LOGGER.log(Level.INFO, "Loading UDTs from directory :: {0}", udtFilePath);
         DataTypeManager.initialize(udtFilePath);
         initializeDDs(serverHome, ppmHome, latestDDFiles, dvhFiles, sqlGenClassName, null);
         DataModelUpdateUtil.initSQLGenerator(sqlGenClass);
         StringBuilder sb = new StringBuilder();
         sb = generateDDQueries(sb, latestDDFiles);
         String writeToFile = serverHome + File.separator + "isu" + File.separator + "dd-changes.sql";
         generateSql(sb, writeToFile, false);
         if (doXMLFileName != null && new File(doXMLFileName).exists()) {
            sb = new StringBuilder();
            sb = generateDOQueries(sb, doXMLFileName, dvhFiles);
            writeToFile = serverHome + File.separator + "isu" + File.separator + "do-changes.sql";
            generateSql(sb, writeToFile, true);
         }

         LOGGER.log(Level.INFO, "Finished.");
      }
   }

   static {
      ignoreTablesInDOXML.add("ConfFile");
      ignoreTablesInDOXML.add("UVHValues");
      mickeyModules.add("CustomView");
      mickeyModules.add("ClientFramework");
      mickeyModules.add("ClientComponents");
   }
}
