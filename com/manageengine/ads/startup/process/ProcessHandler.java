package com.manageengine.ads.startup.process;

import com.adventnet.mfw.Starter;
import com.manageengine.ads.startup.util.MemoryManagement;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.tanukisoftware.wrapper.WrapperManager;

public class ProcessHandler {
   protected ProcessInfoParser processInfoParser;
   private Properties processProperties;
   private boolean previousProcessEnded;
   protected static Logger logger = null;
   HashMap invokeClassMap = new HashMap();

   public Properties getProcessProperties() {
      return this.processProperties;
   }

   public ProcessHandler(String processInfoFileName) {
      if (logger == null) {
         logger = Logger.getLogger("StartLog");
      }

      try {
         String productHome = System.getProperty("product.home");
         processInfoFileName = productHome + File.separator + processInfoFileName;
         File file = new File(processInfoFileName);
         if (!file.exists()) {
            logger.log(Level.INFO, "Absolute file Path Tray Icon: " + file.getAbsolutePath());
            logger.log(Level.INFO, "Wrong ProcessInfo conf File. Using default ProcessInfo File " + processInfoFileName);
            processInfoFileName = productHome + File.separator + "conf/ProcessInfo.xml";
         }

         this.processInfoParser = new ProcessInfoParser(processInfoFileName);
         this.processProperties = this.processInfoParser.getProcessProperties();
      } catch (Exception var4) {
         logger.log(Level.INFO, "Problem with Process Info File");
         var4.printStackTrace();
      }
   }

   public void executeProcess(String... args) {
      String processName = args[0];
      if (logger == null) {
         logger = Logger.getLogger("StartLog");
      }

      Properties currentProcessProperties = this.processInfoParser.getProcessProperties(processName);
      String isMainProcess = currentProcessProperties.getProperty("MainProcess");
      logger.log(Level.INFO, "processName: " + processName);
      if (isMainProcess != null && isMainProcess.equalsIgnoreCase("true")) {
         logger.log(Level.INFO, "Starts checking Memory Configurations");
         MemoryManagement.checkMemoryConfg();
         logger.log(Level.INFO, "Finished checking Memory Configurations");
      }

      ArrayList commands = this.processInfoParser.getProcessInfo(processName);
      logger.log(Level.INFO, "commands: " + commands);
      Iterator ite = commands.iterator();

      while (ite.hasNext()) {
         this.previousProcessEnded = false;
         Properties commandAttrs = (Properties)ite.next();

         try {
            String command = commandAttrs.getProperty("OriginalCommand");
            Properties additionalParams = (Properties)commandAttrs.get("AdditionalParams");
            if (args.length > 2) {
               additionalParams.setProperty("ProductName", args[1]);
               additionalParams.setProperty("TargetLocation", args[2]);
               if (args.length > 4) {
                  additionalParams.setProperty("StartupMode", args[3]);
                  additionalParams.setProperty("MenuId", args[4]);
               } else if (args.length > 3) {
                  additionalParams.setProperty("StartupMode", args[3]);
                  additionalParams.setProperty("MenuId", "");
               } else {
                  additionalParams.setProperty("StartupMode", "console");
                  additionalParams.setProperty("MenuId", "");
               }
            }

            String type = commandAttrs.getProperty("Type");
            String executionDecider = commandAttrs.getProperty("ExecutionDecider");
            String alternateProcess = commandAttrs.getProperty("AlternateProcess");
            logger.log(Level.INFO, "CHECKING FOR ExecutionDecider, PROCESS IS " + executionDecider + " COMMAND IS :::" + command);
            ExecutionDecider executionDeciderObj = null;
            if (executionDecider != null && !executionDecider.equalsIgnoreCase("")) {
               executionDeciderObj = (ExecutionDecider)Class.forName(executionDecider).newInstance();
               boolean canExecute = executionDeciderObj.canExecute(additionalParams);
               if (!canExecute) {
                  if (alternateProcess != null && !alternateProcess.equalsIgnoreCase("")) {
                     this.executeProcess(alternateProcess);
                  }
                  continue;
               }
            }

            if (type == null || type.equals("RunProcess")) {
               ArrayList envVarVect = (ArrayList)commandAttrs.get("EnvironmentVariables");
               logger.log(Level.INFO, "Executing command \n " + command + " \n with the environment variables " + envVarVect);
               int envVarSize = envVarVect.size();
               Process process = null;
               if (envVarSize > 0) {
                  String[] envVars = new String[envVarSize];
                  int i = 0;
                  Iterator enu1 = envVarVect.iterator();

                  while (enu1.hasNext()) {
                     envVars[i++] = enu1.next().toString();
                  }

                  process = Runtime.getRuntime().exec(command, envVars);
               } else if (additionalParams.getProperty("TargetLocation") != null) {
                  command = command + " \"" + additionalParams.getProperty("TargetLocation") + "\"";
                  if (!additionalParams.getProperty("MenuId").equalsIgnoreCase("ShutDownServer")) {
                     command = command + " \"" + additionalParams.getProperty("StartupMode") + "\"";
                  }

                  logger.log(Level.INFO, "Command: " + command);
                  process = Runtime.getRuntime().exec(command, null, new File(additionalParams.getProperty("TargetLocation")));
               } else {
                  process = Runtime.getRuntime().exec(command);
               }

               if (executionDeciderObj != null) {
                  StreamReader insr = new StreamReader(process, true);
                  StreamReader errsr = new StreamReader(process, false);
                  OutputProcesser op = new OutputProcesser() {
                     @Override
                     public boolean processOutput(String op) {
                        return false;
                     }

                     @Override
                     public boolean processError(String op) {
                        return false;
                     }

                     @Override
                     public void terminated() {
                        ProcessHandler.this.previousProcessEnded = true;
                     }

                     @Override
                     public void endStringReached() {
                        ProcessHandler.this.previousProcessEnded = true;
                     }
                  };
                  insr.addOutputProcesser(op);
                  errsr.addOutputProcesser(op);
                  insr.startReading();
                  errsr.startReading();

                  while (true) {
                     if (!this.previousProcessEnded) {
                        try {
                           Thread.sleep(100L);
                           continue;
                        } catch (InterruptedException var21) {
                        }
                     }

                     insr.removeOutputProcesser(op);
                     errsr.removeOutputProcesser(op);
                     break;
                  }
               }
            } else if (type.equals("InvokeClass")) {
               this.executeClass(command.trim(), additionalParams);
            } else if (type.equals("ExecuteProcess")) {
               this.executeProcess(command);
            }
         } catch (Exception var22) {
            logger.log(Level.WARNING, var22.getMessage());
            var22.printStackTrace();
         }
      }
   }

   public void executeClass(String invokeClassStr, Properties additionalParams) {
      try {
         InvokeClass invokeClass = (InvokeClass)this.invokeClassMap.get(invokeClassStr);
         if (invokeClass == null) {
            invokeClass = (InvokeClass)Class.forName(invokeClassStr).newInstance();
            this.invokeClassMap.put(invokeClassStr, invokeClass);
         }

         invokeClass.executeProgram(additionalParams, new String[0]);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void main(String[] args) throws Exception {
      logger = Logger.getLogger("StartLog");
      StartupUtil.getInstance().initSystemStreams("startout");
      if (args.length > 2) {
         logger.log(Level.FINE, "Arguments passed to ProcessHandler.main: " + Arrays.toString((Object[])args));
         String[] appCtlargs = Arrays.copyOfRange(args, 2, args.length);
         Starter.main(appCtlargs);
      } else {
         if (args.length < 2) {
            logger.log(Level.INFO, "Useage : java ProductStarter <Process name> <relative path of conf file from 'product.home' system property>");
            System.exit(0);
         } else {
            String productHome = System.getProperty("product.home");
            logProductDetails(productHome);
            ProcessHandler emst = new ProcessHandler(args[0]);
            Properties processProperties = emst.processInfoParser.getProcessProperties(args[1]);
            String exitOnCompletion = processProperties.getProperty("ExitOnCompletion");
            String mainProcess = processProperties.getProperty("MainProcess");
            if (mainProcess != null && mainProcess.equalsIgnoreCase("true") && checkAlreadyRunning(productHome)) {
               WrapperManager.log(5, "Another Instance Running");
               System.exit(0);
            }

            try {
               if (isActiveMigrationRunning()) {
                  WrapperManager.log(5, "Migration is in Progress. Please wait until it completes.");
                  logger.log(Level.SEVERE, "Migration is in Progress. Please wait until it completes.");
                  System.exit(0);
               }
            } catch (Exception var7) {
               logger.log(Level.INFO, "", (Throwable)var7);
            }

            emst.executeProcess(args[1]);
            if (exitOnCompletion == null || !exitOnCompletion.equalsIgnoreCase("false")) {
               System.exit(0);
            }
         }
      }
   }

   private static void logProductDetails(String homeDir) {
      try {
         String productInfoLocation = homeDir + File.separator + "conf";
         Properties productProperties = new Properties();
         productProperties.load(new FileInputStream(new File(productInfoLocation, "product.conf")));
         logger.log(Level.INFO, "Product Name :" + productProperties.getProperty("product.name"));
         logger.log(Level.INFO, "Product Version :" + productProperties.getProperty("product.version"));
         logger.log(Level.INFO, "Build Number :" + productProperties.getProperty("product.build_number"));
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   private static boolean checkAlreadyRunning(String homeDir) {
      try {
         FileChannel fChannel = new RandomAccessFile(new File(homeDir, "bin" + File.separator + "product.lock"), "rw").getChannel();
         return fChannel.tryLock() == null;
      } catch (Exception var2) {
         var2.printStackTrace();
         return true;
      }
   }

   private static boolean isActiveMigrationRunning() {
      String status = null;

      try {
         String confFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "Migration.lock";
         File migrationFile = new File(confFile);
         if (migrationFile.exists()) {
            FileReader in = new FileReader(confFile);
            Properties props = new Properties();
            props.load(in);
            status = props.getProperty("Migration");
            in.close();
         }

         if (status != null && status.equalsIgnoreCase("Started")) {
            return true;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception with Checking Currently is there any active Migration ", (Throwable)var5);
      }

      return false;
   }
}
