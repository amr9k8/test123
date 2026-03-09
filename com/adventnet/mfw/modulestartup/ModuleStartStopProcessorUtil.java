package com.adventnet.mfw.modulestartup;

import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.Xml2DoConverter;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ModuleStartStopProcessorUtil {
   private static final Logger LOG = Logger.getLogger(ModuleStartStopProcessorUtil.class.getName());
   private static HashMap processorMap = new HashMap();
   private static HashMap processorVsModulenameMap = new HashMap();
   private static String server_home = AppResources.SERVER_HOME;
   private static LinkedHashMap<String, ArrayList<String>> moduleVsProcessorListMap = new LinkedHashMap<>();

   public static void loadModuleStartupProcessor(String moduleName) throws Exception {
      String moduleStartupProcessorFileName = server_home + "/conf/" + moduleName + "/module-startstop-processors.xml";
      File moduleStartupProcessorFile = new File(moduleStartupProcessorFileName);
      LOG.log(Level.INFO, "Loading the module-startstop-processors.xml ::" + moduleStartupProcessorFile);
      ArrayList<String> processorList = new ArrayList<>();
      if (!moduleStartupProcessorFile.exists()) {
         LOG.log(Level.INFO, "No module-startstop-processor specified for the module" + moduleName);
      } else {
         DataObject moduleStartupProcessorDO = Xml2DoConverter.transform(
            new URL(URLDecoder.decode(moduleStartupProcessorFile.toURI().toURL().toExternalForm(), "UTF-8"))
         );
         List tableNames = moduleStartupProcessorDO.getTableNames();
         Iterator moduleStartupProcessorIterator = moduleStartupProcessorDO.getRows("ModuleStartStopProcessor");

         while (moduleStartupProcessorIterator.hasNext()) {
            Row moduleStartupProcessorRow = (Row)moduleStartupProcessorIterator.next();
            String moduleStartupProcessorName = (String)moduleStartupProcessorRow.get("PROCESSOR_NAME");
            ModuleStartStopProcessor moduleStartupProcessor = (ModuleStartStopProcessor)Class.forName((String)moduleStartupProcessorRow.get("CLASSNAME"))
               .newInstance();
            moduleStartupProcessor.initialize();
            processorList.add(moduleStartupProcessorName);
            processorMap.put(moduleStartupProcessorName, moduleStartupProcessor);
            processorVsModulenameMap.put(moduleStartupProcessorName, moduleName);
         }

         moduleVsProcessorListMap.put(moduleName, processorList);
      }
   }

   public static void execute_preStartProcesses(String moduleName) {
      try {
         loadModuleStartupProcessor(moduleName);
         if (moduleVsProcessorListMap.containsKey(moduleName)) {
            for (String moduleStartupProcessorName : moduleVsProcessorListMap.get(moduleName)) {
               printName("ModulePreStartProcess :: " + moduleName + "::" + moduleStartupProcessorName);
               ModuleStartStopProcessor processor = (ModuleStartStopProcessor)processorMap.get(moduleStartupProcessorName);
               processor.preStartProcess();
               printPreStartStatus(moduleName + "::" + moduleStartupProcessorName, " STARTED ");
            }
         }
      } catch (Throwable var4) {
         throw new RuntimeException("ModuleStartupProcessor Prevoke execution failed", var4);
      }
   }

   public static void execute_postStartProcesses(String moduleName) {
      try {
         if (moduleVsProcessorListMap.containsKey(moduleName)) {
            for (String moduleStartupProcessorName : moduleVsProcessorListMap.get(moduleName)) {
               printName("ModulePostStartProcess:: " + moduleName + "::" + moduleStartupProcessorName);
               ModuleStartStopProcessor processor = (ModuleStartStopProcessor)processorMap.get(moduleStartupProcessorName);
               processor.postStartProcess();
               printPostStartStatus(moduleName + "::" + moduleStartupProcessorName, " STARTED ");
            }
         }
      } catch (Throwable var4) {
         throw new RuntimeException("ModuleStartupProcessor Post invoke execution failed", var4);
      }
   }

   public static void execute_stopProcesses() {
      if (!moduleVsProcessorListMap.values().isEmpty()) {
         ConsoleOut.println("Stopping Module processors");
         ConsoleOut.println("");
      }

      ArrayList<String> moduleList = new ArrayList<>();
      moduleVsProcessorListMap.values().forEach(obj -> {
         moduleList.addAll(obj);
      });
      ListIterator<String> li = moduleList.listIterator(moduleList.size());

      while (li.hasPrevious()) {
         try {
            String moduleStartupProcessorName = li.previous();
            String moduleName = (String)processorVsModulenameMap.get(moduleStartupProcessorName);
            ModuleStartStopProcessor processor = (ModuleStartStopProcessor)processorMap.get(moduleStartupProcessorName);
            processor.stopProcess();
            printStopStatus(moduleName + "::" + moduleStartupProcessorName);
         } catch (Throwable var5) {
            LOG.log(Level.SEVERE, var5.getMessage());
         }
      }
   }

   private static void printName(String name) {
      for (int i = 1; i <= 5; i++) {
         ConsoleOut.print(" ");
      }

      ConsoleOut.print(name);
   }

   private static void printPreStartStatus(String name, String status) {
      String temp = "ModulePreStartProcess :: ";

      for (int i = temp.length() + name.length(); i < 45; i++) {
         ConsoleOut.print(" ");
      }

      ConsoleOut.println("[" + status + "]");
   }

   private static void printPostStartStatus(String name, String status) {
      String temp = "ModulePostStartProcess:: ";

      for (int i = temp.length() + name.length(); i < 45; i++) {
         ConsoleOut.print(" ");
      }

      ConsoleOut.println("[" + status + "]");
   }

   private static void printStopStatus(String name) {
      ConsoleOut.print("ModuleStopProcess:: " + name);

      for (int i = 1; i <= 5; i++) {
         ConsoleOut.print(" ");
      }

      ConsoleOut.println("[ STOPPED ]");
   }
}
