package com.adventnet.db.persistence.metadata.parser;

import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.StandAlone;
import com.adventnet.persistence.util.DCManager;
import com.zoho.framework.utils.FileUtils;
import java.io.File;
import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class CmdDDResolver implements StandAlone {
   private static final Logger LOGGER = Logger.getLogger(CmdDDResolver.class.getName());
   private Map<Integer, String> moduleOrderVsModules = new TreeMap<>();
   private String confDir;
   private CmdDDResolver.DDFileInfo ddFileInfo = new CmdDDResolver.DDFileInfo();
   private boolean validateDDFileAlone = true;
   private boolean fromCmd = true;

   public static CmdDDResolver getInstance() {
      return new CmdDDResolver();
   }

   private void callWarningResolver(List<String> modulesToBeRegenerated) throws Exception {
      String modName = "";
      String fileName = "";
      String ddXmlDir = null;
      URL fileURL = null;

      try {
         String serverDir = Paths.get(this.confDir).toFile().getParent();
         String metaDDEntry = "com/adventnet/db/persistence/metadata/conf/meta-dd.xml";
         String persDDEntry = "com/adventnet/db/persistence/metadata/conf/data-dictionary.xml";
         File persistenceJarFile = Paths.get(serverDir, "lib", "AdvPersistence.jar").toFile();
         PersistenceInitializer.loadPersistenceConfigurations();
         DataTypeManager.initialize(null);
         DCManager.initialize();
         if (persistenceJarFile.exists() && FileUtils.isExistsInJar(persistenceJarFile.getCanonicalPath(), metaDDEntry)) {
            String metaDD = "jar:file:" + persistenceJarFile.getCanonicalPath() + "!/" + metaDDEntry;
            fileName = metaDDEntry;
            modName = "MetaPersistence";
            URL metaURL = new URL(metaDD);
            this.ddFileInfo.addScannedFiles();
            DataDictionaryParser dp = this.getParsedDD(DataDictionaryParser.getDocument(metaURL, null), null);
            List<TableDefinition> metaTableList = new ArrayList<>();
            if (MetaDataUtil.getAllModuleNames().contains(modName)) {
               metaTableList = MetaDataUtil.getDataDictionary(modName).getTableDefinitions();
               MetaDataUtil.removeDataDictionaryConfiguration(modName);
            }

            MetaDataUtil.addDataDictionaryConfiguration(this.getDataDictionary(metaTableList, dp.getDataDictionary()));
            fileName = "";
            modName = "";
            if (this.getWarnings(metaURL, null) > 0) {
               this.ddFileInfo.addFilesWithWarnings(metaURL);
            }
         }

         if (persistenceJarFile.exists() && FileUtils.isExistsInJar(persistenceJarFile.getCanonicalPath(), persDDEntry)) {
            String persistenceDD = "jar:file:" + persistenceJarFile.getCanonicalPath() + "!/" + persDDEntry;
            fileName = persDDEntry;
            modName = "Persistence";
            URL persURL = new URL(persistenceDD);
            this.ddFileInfo.addScannedFiles();
            DataDictionaryParser dpx = this.getParsedDD(DataDictionaryParser.getDocument(persURL, null), null);
            List<TableDefinition> persTableList = new ArrayList<>();
            if (MetaDataUtil.getAllModuleNames().contains(modName)) {
               persTableList = MetaDataUtil.getDataDictionary(modName).getTableDefinitions();
               MetaDataUtil.removeDataDictionaryConfiguration(modName);
            }

            MetaDataUtil.addDataDictionaryConfiguration(this.getDataDictionary(persTableList, dpx.getDataDictionary()));
            fileName = "";
            modName = "";
            if (this.getWarnings(persURL, null) > 0) {
               this.ddFileInfo.addFilesWithWarnings(persURL);
            }
         }

         List<String> modulesRegenerated = new ArrayList<>();

         for (String moduleName : this.moduleOrderVsModules.values()) {
            if (!modulesRegenerated.containsAll(modulesToBeRegenerated)) {
               File dataDicFile = Paths.get(this.confDir, moduleName, "data-dictionary.xml").toFile();
               File ddFile = Paths.get(this.confDir, moduleName, "dd-files.xml").toFile();
               DataDictionary dd = new DataDictionary(moduleName, true);
               List<TableDefinition> tabDefList = new ArrayList<>();
               if (MetaDataUtil.getAllModuleNames().contains(moduleName) && !moduleName.equals("Persistence") && !moduleName.equals("MetaPersistence")) {
                  tabDefList = MetaDataUtil.getDataDictionary(moduleName).getTableDefinitions();
                  MetaDataUtil.removeDataDictionaryConfiguration(moduleName);
               }

               if (ddFile.exists()) {
                  Document fileDocument = this.getDocument(ddFile);
                  NodeList confList = fileDocument.getElementsByTagName("ConfFile");
                  DataDictionaryParser parser = null;
                  DataDictionaryParser resolvedDDParser = null;

                  for (int confIndex = 0; confIndex < confList.getLength(); confIndex++) {
                     Node confNode = confList.item(confIndex);
                     File file = Paths.get(this.confDir, moduleName, confNode.getAttributes().getNamedItem("url").getNodeValue()).toFile();
                     if (file.exists()) {
                        if (MetaDataUtil.getAllModuleNames().contains(moduleName)) {
                           MetaDataUtil.removeDataDictionaryConfiguration(moduleName);
                        }

                        modName = moduleName;
                        fileName = file.getName();
                        fileURL = file.toURI().toURL();
                        ddXmlDir = file.getParentFile().toString();
                        this.ddFileInfo.addScannedFiles();
                        parser = this.getParsedDD(file, ddXmlDir, dd);
                        if (this.fromCmd) {
                           ConsoleOut.println("Validating the data-dictionary file " + file.getName() + " in the module " + moduleName);
                        } else {
                           LOGGER.log(Level.INFO, "Validating the data-dictionary file {0} in the module {1}", new Object[]{file.getName(), moduleName});
                        }

                        MetaDataUtil.addDataDictionaryConfiguration(parser.getDataDictionary());
                        if (modulesToBeRegenerated.contains(moduleName)) {
                           if (!this.validateDDFileAlone) {
                              File resolvedDDFile = this.resolve(moduleName, file, parser.getErrorInfo());
                              if (resolvedDDFile != null) {
                                 if (resolvedDDParser == null) {
                                    resolvedDDParser = this.getParsedDD(resolvedDDFile, ddXmlDir, null);
                                 }

                                 dd = resolvedDDParser.getDataDictionary();
                              } else {
                                 dd = parser.getDataDictionary();
                              }
                           }

                           modulesRegenerated.add(moduleName);
                        } else {
                           dd = parser.getDataDictionary();
                        }

                        modName = "";
                        fileName = "";
                        fileURL = null;
                        ddXmlDir = null;
                        if (this.getWarnings(file.toURI().toURL(), file.getParentFile().toString()) > 0) {
                           this.ddFileInfo.addFilesWithWarnings(file.toURI().toURL());
                        }
                     }
                  }

                  this.reloadDD(moduleName, tabDefList, dd);
               } else if (dataDicFile.exists()) {
                  modName = moduleName;
                  fileName = dataDicFile.getName();
                  fileURL = dataDicFile.toURI().toURL();
                  ddXmlDir = dataDicFile.getParentFile().toString();
                  boolean isFileResolved = false;
                  this.ddFileInfo.addScannedFiles();
                  DataDictionaryParser parser = this.getParsedDD(dataDicFile, ddXmlDir, dd);
                  if (this.fromCmd) {
                     ConsoleOut.println("Validating the data-dictionary file " + dataDicFile.getName() + " in the module " + moduleName);
                  } else {
                     LOGGER.log(Level.INFO, "Validating the data-dictionary file {0} in the module {1}", new Object[]{dataDicFile.getName(), moduleName});
                  }

                  MetaDataUtil.addDataDictionaryConfiguration(this.getDataDictionary(tabDefList, parser.getDataDictionary()));
                  if (modulesToBeRegenerated.contains(moduleName)) {
                     if (!this.validateDDFileAlone) {
                        File resolvedDDFile = this.resolve(moduleName, dataDicFile, parser.getErrorInfo());
                        isFileResolved = true;
                        if (resolvedDDFile != null) {
                           dd = this.getParsedDD(resolvedDDFile, ddXmlDir, null).getDataDictionary();
                        } else {
                           dd = parser.getDataDictionary();
                           isFileResolved = false;
                        }
                     }

                     modulesRegenerated.add(moduleName);
                  } else {
                     dd = parser.getDataDictionary();
                  }

                  modName = "";
                  fileName = "";
                  fileURL = null;
                  ddXmlDir = null;
                  if (this.getWarnings(dataDicFile.toURI().toURL(), dataDicFile.getParentFile().toString()) > 0) {
                     this.ddFileInfo.addFilesWithWarnings(dataDicFile.toURI().toURL());
                  }

                  if (isFileResolved) {
                     this.reloadDD(moduleName, tabDefList, dd);
                  }
               } else if (modulesToBeRegenerated.contains(moduleName)) {
                  if (this.fromCmd) {
                     ConsoleOut.println("No data-dictionary files exists in module " + moduleName + " to validate/resolve.");
                  } else {
                     LOGGER.log(Level.INFO, "No data-dictionary files exists in module {0} to validate/resolve.", moduleName);
                  }

                  modulesRegenerated.add(moduleName);
               }
            }
         }
      } catch (Exception var25) {
         String exceptionMsg = "Some Exception occured.Kindly check the logs.";
         if (!modName.isEmpty() && !fileName.isEmpty() && fileURL != null) {
            this.ddFileInfo.addFilesWithExceptions(fileURL);
            if (this.getWarnings(fileURL, ddXmlDir) > 0) {
               this.ddFileInfo.addFilesWithWarnings(fileURL);
            }

            exceptionMsg = "Exception occurred in module " + modName + " in the data-dictionary file " + fileName + ".Kindly check the logs.";
         }

         LOGGER.log(Level.SEVERE, exceptionMsg, (Throwable)var25);
         if (!this.fromCmd) {
            throw new Exception(exceptionMsg);
         }

         ConsoleOut.println(exceptionMsg);
      }
   }

   private void reloadDD(String moduleName, List<TableDefinition> tabDefList, DataDictionary dd) throws Exception {
      MetaDataUtil.removeDataDictionaryConfiguration(moduleName);
      MetaDataUtil.addDataDictionaryConfiguration(this.getDataDictionary(tabDefList, dd));
   }

   private int getWarnings(URL dataDicFileURL, String ddXmlDir) throws Exception {
      return DataDictionaryParser.getErrorInfo(dataDicFileURL, true, ddXmlDir).getWarnings().size();
   }

   private DataDictionary getDataDictionary(List<TableDefinition> tabDefList, DataDictionary dd) throws Exception {
      if (tabDefList != null && dd != null) {
         for (TableDefinition td : tabDefList) {
            if (dd.getTableDefinitionByName(td.getTableName()) == null) {
               dd.addTableDefinition(td);
            }
         }
      }

      return dd;
   }

   public synchronized void validateDDFiles(String confDir, List<String> modulesToBeValidated) throws Exception {
      Path modulePath = Paths.get(confDir, "module.xml");
      File moduleFile = modulePath.toFile();
      if (!moduleFile.exists()) {
         throw new Exception("Module file(module.xml) doesnot exist in the given path " + moduleFile.getAbsolutePath());
      } else {
         this.initialize(moduleFile);
         this.confDir = confDir;
         this.validateDDFileAlone = true;
         this.fromCmd = false;
         if (modulesToBeValidated == null || modulesToBeValidated.isEmpty()) {
            LOGGER.info("modulesToBeValidated list is given as null or empty so taking all the modules in the module.xml file.");
            if (modulesToBeValidated == null) {
               modulesToBeValidated = new ArrayList<>();
            }

            modulesToBeValidated.addAll(this.moduleOrderVsModules.values());
         }

         for (String moduleName : modulesToBeValidated) {
            if (!this.moduleOrderVsModules.containsValue(moduleName)) {
               throw new Exception("The module " + moduleName + " doesnot exist");
            }
         }

         this.callWarningResolver(modulesToBeValidated);
         this.ddFileInfo.printSummary();
      }
   }

   private DataDictionaryParser getParsedDD(File file, String ddXmlDir, DataDictionary dd) throws Exception {
      Document document = DataDictionaryParser.getDocument(file.toURI().toURL(), ddXmlDir);
      return this.getParsedDD(document, dd);
   }

   private DataDictionaryParser getParsedDD(Document ddFileDoc, DataDictionary dd) throws Exception {
      boolean skipException = !this.validateDDFileAlone;
      DataDictionaryParser parser = new DataDictionaryParser(ddFileDoc, null, skipException);
      parser.parseDocument(dd);
      return parser;
   }

   private File resolve(String moduleName, File file, DDErrorInfo err) throws Exception {
      List<DDErrorInfo.DDWarningInfo> war = err.getWarnings();
      File copyFile = new File(file.getAbsolutePath() + ".old");
      if (war.size() > 0) {
         if (!this.isWarningsExist(war, "CLW04", "CLW05")) {
            FileUtils.copyFile(file, copyFile);
            if (copyFile.exists()) {
               LOGGER.log(
                  Level.INFO,
                  "Successfully created the backup of file {0}  in the name in {1} in the path {2}",
                  new Object[]{file.getName(), copyFile.getName(), file.getAbsolutePath()}
               );
            }

            ConsoleOut.println("Starting to resolve the warnings for the file " + file.getName() + " in the module " + moduleName);
            DDRegenerator.build().withDDFile(file).fixWarnings();
            ConsoleOut.println("Warnings Resolved  for file " + file.getName() + " in the module " + moduleName);
            if (!this.isWarningsExist(DataDictionaryParser.getErrorInfo(file, true).getWarnings(), "CLW04", "CLW05")) {
               this.ddFileInfo.addFilesWithWarningsResolved(file.toURI().toURL());
               ConsoleOut.println("Checkout the warnings existed for data-dictionary file " + file.getName() + " for module " + moduleName + " in logs");
            } else {
               ConsoleOut.println(
                  "Warnings that will not be auto-resolved exists in data-dictionary file "
                     + file.getName()
                     + " for module "
                     + moduleName
                     + " exists.Check the logs."
               );
            }

            LOGGER.log(Level.INFO, "Warnings exist in file:  {0}  for Module {1}", new Object[]{file.getName(), moduleName});
            war.forEach(w -> {
               LOGGER.log(Level.INFO, w.getWarning());
            });
            return file;
         }

         ConsoleOut.println(
            "Warnings that will not be auto-resolved exists in data-dictionary file "
               + file.getName()
               + " for module "
               + moduleName
               + " exists.Check the logs."
         );
         LOGGER.log(Level.INFO, "Warnings exist in file:  {0}  for Module {1}", new Object[]{file.getName(), moduleName});
         war.forEach(w -> {
            LOGGER.log(Level.INFO, w.getWarning());
         });
      } else if (war.size() == 0) {
         ConsoleOut.println("No Warnings exist for Module " + moduleName + " for file " + file.getName());
      }

      return null;
   }

   private boolean isWarningsExist(List<DDErrorInfo.DDWarningInfo> war, String... warningsCode) throws Exception {
      List<String> warningsCodeList = Arrays.asList(warningsCode);
      int warningSize = 0;
      if (war.size() > 0) {
         for (DDErrorInfo.DDWarningInfo warInfo : war) {
            if (warningsCodeList.contains(warInfo.getWarningCode().getValidationCode())) {
               warningSize++;
            }
         }

         return war.size() == warningSize;
      } else {
         return false;
      }
   }

   private void cleanUp(List<String> moduleNames) {
      ConsoleOut.println("Starting cleanup of data-dictionary backup Files....");
      LOGGER.log(Level.INFO, "Starting cleanup of data-dictionary backup Files....");
      boolean isFileDeleted = false;
      int noofFiles = 0;
      int noofFilesDeleted = 0;
      int noOfFilesFailedToDelete = 0;
      Scanner scan = new Scanner(System.in);

      for (String moduleName : moduleNames) {
         File backupFilePath = Paths.get(this.confDir, moduleName).toFile();
         File[] filteredBackupFiles = backupFilePath.listFiles(backUpfile -> {
            return backUpfile.getName().endsWith(".old");
         });
         if (filteredBackupFiles != null) {
            for (File file : filteredBackupFiles) {
               if (file.isFile()) {
                  ConsoleOut.println(
                     "Are you sure to delete all the backup files present in the module "
                        + moduleName
                        + "? All the backup files ending with name .old in the module will be deleted. [yes/no]?"
                  );
                  String promptString = scan.nextLine();

                  for (boolean isCorrectInput = promptString != null && (promptString.equalsIgnoreCase("yes") || promptString.equalsIgnoreCase("no"));
                     !isCorrectInput;
                     isCorrectInput = promptString != null && (promptString.equalsIgnoreCase("yes") || promptString.equalsIgnoreCase("no"))
                  ) {
                     ConsoleOut.println(
                        "Are you sure to delete all the backup files present in the module "
                           + moduleName
                           + "? All the backup files ending with name .old in the module will be deleted. [yes/no]?"
                     );
                     promptString = scan.nextLine();
                  }

                  if (promptString.equalsIgnoreCase("no")) {
                     ConsoleOut.println("Skipping the deletion of backup files for the module " + moduleName);
                     break;
                  }

                  noofFiles++;
                  isFileDeleted = file.delete();
                  if (isFileDeleted) {
                     ConsoleOut.println("BackUp Data-Dictionary File " + file.getName() + " exists for module " + moduleName + " is deleted successfully");
                     noofFilesDeleted++;
                  } else {
                     ConsoleOut.println("BackUp Data-Dictionary File " + file.getName() + " exists for the module " + moduleName + " deletion is failed.");
                     noOfFilesFailedToDelete++;
                  }
               }
            }
         } else {
            ConsoleOut.println("No Backup Data-Dictionary files exist for the module " + moduleName);
         }
      }

      scan.close();
      ConsoleOut.println("Deleting Backup file process completed.");
      ConsoleOut.println("\n");
      ConsoleOut.println("---------Summary of Backup Data-Dictionary files deleted-------");
      ConsoleOut.println("\n");
      ConsoleOut.println("1. Number of backup files available for deletion : " + noofFiles);
      ConsoleOut.println("2. Number of backup files successfully deleted : " + noofFilesDeleted);
      ConsoleOut.println("3. Number of backup files failed to delete : " + noOfFilesFailedToDelete);
      ConsoleOut.println("\n");
   }

   @Override
   public void runStandAlone(String... args) throws Exception {
      ConsoleOut.println("\n");

      try {
         String[] arged = null;
         File moduleFile = null;
         boolean cleanUpFlag = false;
         boolean isConfDirectoryPresent = false;
         boolean isModulesGiven = false;
         this.validateArgs(args);
         ConsoleOut.println("------------------The resolveDDFile.sh/resolveDDFile.bat script file invoked-----------------------");
         ConsoleOut.println("\n");

         for (int argsIndex = 0; argsIndex < args.length; argsIndex++) {
            if (args[argsIndex].equals("-d")) {
               isConfDirectoryPresent = true;
               this.confDir = args[++argsIndex];
               moduleFile = Paths.get(this.confDir, "module.xml").toFile();
               if (!moduleFile.exists()) {
                  throw new Exception("Give a valid conf directory path where module.xml file exists as argument");
               }

               ConsoleOut.println("The conf directory where module.xml resides is : " + this.confDir);
            }

            if (args[argsIndex].equals("-m")) {
               isModulesGiven = true;
               if (argsIndex + 1 < args.length
                  && !args[argsIndex + 1].isEmpty()
                  && !args[argsIndex + 1].equals("-d")
                  && !args[argsIndex + 1].equals("-c")
                  && !args[argsIndex + 1].equals("-r")) {
                  if (args[argsIndex + 1].contains(",")) {
                     arged = args[argsIndex + 1].split(",");
                  } else {
                     arged = new String[]{args[argsIndex + 1].trim()};
                  }
               }
            }

            if (args[argsIndex].equals("-c")) {
               cleanUpFlag = true;
            }

            if (args[argsIndex].equals("-r")) {
               this.validateDDFileAlone = false;
            }
         }

         if (!isConfDirectoryPresent) {
            throw new Exception("Kindly provide the conf switch (-d) and conf directory path where module.xml file exists");
         }

         if (!isModulesGiven) {
            throw new Exception(
               "Kindly provide the module switch(-m) and names of modules if data-dictionary files of specific modules needed to be resolved or nothing if data-dictionary files of all modules needed to be resolved"
            );
         }

         this.initialize(moduleFile);
         if (arged == null) {
            if (cleanUpFlag) {
               LOGGER.log(Level.INFO, "CleanUp of Backup Data-Dictionary files is started for all the modules....");
               ConsoleOut.println("CleanUp of Backup Data-Dictionary files is started for all the modules.....");
               List<String> modulesToBeCleanedUp = this.moduleOrderVsModules.values().stream().collect(Collectors.toList());
               ConsoleOut.println("The modules given for backup data-dictionary files cleanup...." + String.join(",", modulesToBeCleanedUp));
               this.cleanUp(modulesToBeCleanedUp);
            } else {
               ConsoleOut.println(
                  "Since the Modules for which Data-Dictionary xml files to be validated/resolved is given as Empty proceeding with validating/resolving the data-dictionary files of all modules"
               );
               List<String> modulesToBeResolved = this.moduleOrderVsModules.values().stream().collect(Collectors.toList());
               ConsoleOut.println("The modules given for validating/resolving the data-dictionary files...." + String.join(",", modulesToBeResolved));
               this.callWarningResolver(modulesToBeResolved);
               this.ddFileInfo.printSummary();
            }
         } else if (cleanUpFlag) {
            LOGGER.log(Level.INFO, "CleanUp of Backup Data-Dictionary files is started for the given modules.....");
            ConsoleOut.println("CleanUp of Backup Data-Dictionary files is started for the given modules.....");

            for (int i = 0; i < arged.length; i++) {
               if (!this.moduleOrderVsModules.containsValue(arged[i])) {
                  throw new Exception("The given module " + arged[i] + " doesnot exist");
               }
            }

            ConsoleOut.println("The modules given for backup data-dictionary files cleanup...." + String.join(",", arged));
            this.cleanUp(Arrays.asList(arged));
         } else {
            for (int ix = 0; ix < arged.length; ix++) {
               if (!this.moduleOrderVsModules.containsValue(arged[ix])) {
                  throw new Exception("The given module " + arged[ix] + " doesnot exist");
               }
            }

            ConsoleOut.println("The modules given for validating/resolving the data-dictionary files...." + String.join(",", arged));
            this.callWarningResolver(Arrays.asList(arged));
            this.ddFileInfo.printSummary();
         }
      } catch (Exception var8) {
         ConsoleOut.println("Some Exception occured.Kindly check the logs.");
         LOGGER.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }
   }

   private void validateArgs(String... args) {
      if (args == null) {
         ConsoleOut.println("No arguments given.Kindly provide the necessary arguments.Refer HELP.");
         this.displayHelp();
         System.exit(0);
      }

      if (args.length >= 3 && args.length <= 6) {
         List<String> argList = Arrays.asList(args);
         if (!argList.contains("-d")
            || Collections.frequency(argList, "-d") > 1
            || argList.indexOf("-d") == args.length - 1
            || argList.get(argList.indexOf("-d") + 1).equals("-m")
            || argList.get(argList.indexOf("-d") + 1).equals("-c")
            || argList.get(argList.indexOf("-d") + 1).equals("-r")) {
            ConsoleOut.println("The command given is incorrect.Kindly refer HELP.");
            this.displayHelp();
            System.exit(0);
         }

         if (!argList.contains("-m") || Collections.frequency(argList, "-m") > 1) {
            ConsoleOut.println("The command given is incorrect.Kindly refer HELP.");
            this.displayHelp();
            System.exit(0);
         }

         if (Collections.frequency(argList, "-c") > 1) {
            ConsoleOut.println("The command given is incorrect.Kindly refer HELP.");
            this.displayHelp();
            System.exit(0);
         }

         if (Collections.frequency(argList, "-r") > 1) {
            ConsoleOut.println("The command given is incorrect.Kindly refer HELP.");
            this.displayHelp();
            System.exit(0);
         }

         if (argList.contains("-r") && argList.contains("-c")) {
            ConsoleOut.println("The command given is incorrect.Kindly refer HELP.");
            this.displayHelp();
            System.exit(0);
         }
      } else {
         ConsoleOut.println("The command given is incorrect.Kindly refer HELP.");
         this.displayHelp();
         System.exit(0);
      }
   }

   private void displayHelp() {
      ConsoleOut.println("\n");
      ConsoleOut.println("-------------HELP---------------");
      ConsoleOut.println("\n");
      ConsoleOut.println("\n");
      ConsoleOut.println("The command to be executed should be in the form :");
      ConsoleOut.println("\n");
      ConsoleOut.println("resolveDDFile.bat/resolveDDFile.sh -d (confDir) -m (Optional List of Modules) -r/-c (Optional)");
      ConsoleOut.println("\n");
      ConsoleOut.println(
         "-d                         -          This switch denotes the confDir path where module.xml file resides in your build.So the next argument should be a valid confDir path where module.xml file resides in your build."
      );
      ConsoleOut.println("\n");
      ConsoleOut.println(
         "(confDir)                  -         The directory path where module.xml file resides in your build.This argument should be given next to the -d switch."
      );
      ConsoleOut.println("\n");
      ConsoleOut.println(
         "-m                         -        This switch denotes the modules for which the data-dictionary xml files should be validated/resolved."
      );
      ConsoleOut.println("\n");
      ConsoleOut.println(
         "(Optional List of Modules  -        This argument can be a single Module or more than one module separated by commas.If no modules is specified then the data-dictionary xml's will be validated for all the modules."
      );
      ConsoleOut.println("\n");
      ConsoleOut.println(
         "-c                         -        This is an optional switch to clean or delete the backup data-dictionary xml files ending with name '.old' .Before resolving the warnings in a data-dictionary file  the specific file is taken as backup as filename.old.To delete those files you can use this switch."
      );
      ConsoleOut.println("\n");
      ConsoleOut.println(
         "-r                         -        This is an optional switch to resolve the warnings of data-dictionary xml files for the given modules.This switch should not be present along with -c switch."
      );
      ConsoleOut.println("\n");
      ConsoleOut.println(
         "Note :  Only 6 arguments will be allowed after giving the script name in cmd/Terminal(resolveDDFile.sh/resolveDDFile.bat). The -d (confDir) -m (Optional List of Modules) are mandatory switches.If optional switch -c is given then the backup data-dictionary files will be removed if exist for the given modules.If the optional switch -r is specified then the data-dictionary files will be validated and the warnings of those files will be resolved for the given modules.If both the switches are not given then the data-dictionary xml files will only be validated for the given modules."
      );
      ConsoleOut.println("\n");
   }

   private void initialize(File moduleFile) throws Exception {
      Document moduleDocument = this.getDocument(moduleFile);
      NodeList moduleList = moduleDocument.getElementsByTagName("Module");

      for (int i = 0; i < moduleList.getLength(); i++) {
         Node module = moduleList.item(i);
         NamedNodeMap modAttributes = module.getAttributes();
         int moduleOrder = Integer.parseInt(modAttributes.getNamedItem("moduleorder").getNodeValue());
         String moduleName = modAttributes.getNamedItem("modulename").getNodeValue();
         this.moduleOrderVsModules.put(moduleOrder, moduleName);
      }
   }

   private Document getDocument(File file) throws Exception {
      return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file);
   }

   @Override
   public void startDB() throws Exception {
   }

   @Override
   public void startServer() throws Exception {
   }

   @Override
   public void stopDB() throws Exception {
   }

   @Override
   public void loadModule(String arg0) throws Exception {
   }

   @Override
   public void populateServerStatus() throws Exception {
   }

   @Override
   public void postPopulation() throws Exception {
   }

   @Override
   public void prePopulation() throws Exception {
   }

   private class DDFileInfo {
      List<URL> filesWithWarnings;
      List<URL> filesWithExcAndWarnings;
      List<URL> filesWithExceptions;
      List<URL> filesWithWarningsResolved;
      int noOfScannedFiles = 0;

      private DDFileInfo() {
      }

      private void addFilesWithWarnings(URL ddFileURL) {
         if (this.filesWithWarnings == null) {
            this.filesWithWarnings = new ArrayList<>();
         }

         if (!this.filesWithWarnings.contains(ddFileURL)) {
            this.filesWithWarnings.add(ddFileURL);
         }
      }

      private void addFilesWithExceptions(URL ddFileURL) {
         if (this.filesWithExceptions == null) {
            this.filesWithExceptions = new ArrayList<>();
         }

         if (!this.filesWithExceptions.contains(ddFileURL)) {
            this.filesWithExceptions.add(ddFileURL);
         }
      }

      private void addFilesWithWarningsResolved(URL ddFileURL) {
         if (this.filesWithWarningsResolved == null) {
            this.filesWithWarningsResolved = new ArrayList<>();
         }

         if (!this.filesWithWarningsResolved.contains(ddFileURL)) {
            this.filesWithWarningsResolved.add(ddFileURL);
         }
      }

      private void addScannedFiles() {
         this.noOfScannedFiles++;
      }

      private int getFilesWithExceptions() {
         return this.filesWithExceptions != null ? this.filesWithExceptions.size() : 0;
      }

      private int getFilesWithWarnings() {
         return this.filesWithWarnings != null ? this.filesWithWarnings.size() : 0;
      }

      private int getFilesWithExcAndWarnings() {
         if (this.filesWithExceptions != null && this.filesWithWarnings != null) {
            this.filesWithExcAndWarnings = this.filesWithWarnings.stream().distinct().filter(url -> {
               return this.filesWithExceptions.contains(url);
            }).collect(Collectors.toList());
         }

         return this.filesWithExcAndWarnings != null ? this.filesWithExcAndWarnings.size() : 0;
      }

      private int getFilesWithWarningsResolved() {
         return this.filesWithWarningsResolved != null ? this.filesWithWarningsResolved.size() : 0;
      }

      private int getScannedFiles() {
         return this.noOfScannedFiles;
      }

      private void printSummary() {
         int filesWithExcAndWarnings = this.getFilesWithExcAndWarnings();
         if (CmdDDResolver.this.fromCmd) {
            ConsoleOut.println("\n");
            ConsoleOut.println(" ----------  Summary of the Data-Dictionary Files validated After Invoking resolveDDFile script from cmd/Terminal  -----------");
            ConsoleOut.println("\n");
            ConsoleOut.println("1. Number of Data-Dictionary files Read : " + this.getScannedFiles());
            ConsoleOut.println(
               "2. Number of Data-Dictionary files With Exceptions Alone for the given modules : " + (this.getFilesWithExceptions() - filesWithExcAndWarnings)
            );
            ConsoleOut.println(
               "3. Number of Data-Dictionary files With Warnings Alone for the given modules : " + (this.getFilesWithWarnings() - filesWithExcAndWarnings)
            );
            ConsoleOut.println("4. Number of Data-Dictionary files With Exceptions And Warnings for the given modules : " + filesWithExcAndWarnings);
            ConsoleOut.println("5. Number of Data-Dictionary files With Warnings Resolved for the given modules : " + this.getFilesWithWarningsResolved());
            ConsoleOut.println("\n");
         } else {
            CmdDDResolver.LOGGER.log(Level.INFO, "\n");
            CmdDDResolver.LOGGER.log(Level.INFO, " ----------  Summary of the Data-Dictionary Files validated  -----------");
            CmdDDResolver.LOGGER.log(Level.INFO, "\n");
            CmdDDResolver.LOGGER.log(Level.INFO, "1. Number of Data-Dictionary files Read : {0}", this.getScannedFiles());
            CmdDDResolver.LOGGER
               .log(
                  Level.INFO,
                  "2. Number of Data-Dictionary files With Exceptions Alone for the given modules : {0}",
                  this.getFilesWithExceptions() - filesWithExcAndWarnings
               );
            CmdDDResolver.LOGGER
               .log(
                  Level.INFO,
                  "3. Number of Data-Dictionary files With Warnings Alone for the given modules : {0}",
                  this.getFilesWithWarnings() - filesWithExcAndWarnings
               );
            CmdDDResolver.LOGGER
               .log(Level.INFO, "4. Number of Data-Dictionary files With Exceptions And Warnings for the given modules : {0}", filesWithExcAndWarnings);
            CmdDDResolver.LOGGER
               .log(Level.INFO, "5. Number of Data-Dictionary files With Warnings Resolved for the given modules : {0}", this.getFilesWithWarningsResolved());
            CmdDDResolver.LOGGER.log(Level.INFO, "\n");
         }
      }
   }
}
