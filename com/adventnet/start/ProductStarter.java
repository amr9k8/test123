package com.adventnet.start;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ProductStarter {
   protected static TrayIconInfoParser trayIconInfoParser;
   private boolean previousProcessEnded;
   protected static Logger logger = null;
   HashMap invokeClassMap = new HashMap();

   public ProductStarter(String processInfoFileName) throws Exception {
      logger = Logger.getLogger("StartLog");
      trayIconInfoParser = new TrayIconInfoParser(processInfoFileName);
   }

   protected void executeProcess(String processName) {
      ArrayList commands = trayIconInfoParser.getProcessInfo(processName);
      Iterator ite = commands.iterator();

      while (ite.hasNext()) {
         this.previousProcessEnded = false;
         Properties commandAttrs = (Properties)ite.next();

         try {
            String command = commandAttrs.getProperty("OriginalCommand");
            Properties additionalParams = (Properties)commandAttrs.get("AdditionalParams");
            String type = commandAttrs.getProperty("Type");
            String opProc = commandAttrs.getProperty("OutputProcesser");
            logger.log(Level.INFO, "CHECKING FOR OUTPUT PROCESSOR, PROCESS IS " + opProc + " COMMAND IS :::" + command);
            OutputProcesser userOutProc = null;
            if (opProc != null && !opProc.equalsIgnoreCase("")) {
               userOutProc = (OutputProcesser)Class.forName(opProc).newInstance();
               boolean canIStart = !userOutProc.hasProcessStarted(additionalParams);
               if (!canIStart) {
                  if (processName.equalsIgnoreCase("StartADSSPService") || processName.equalsIgnoreCase("StartADSSPConsole")) {
                     logger.log(Level.INFO, "PROCESSNAME MATCHED");
                     this.executeProcess("StartADSSPClient");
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
               } else {
                  process = Runtime.getRuntime().exec(command);
               }

               if (opProc != null) {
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
                        ProductStarter.this.previousProcessEnded = true;
                     }

                     @Override
                     public void endStringReached() {
                        ProductStarter.this.previousProcessEnded = true;
                     }

                     @Override
                     public boolean hasProcessStarted(Properties additionalParams) {
                        return true;
                     }
                  };
                  insr.addOutputProcesser(userOutProc);
                  errsr.addOutputProcesser(userOutProc);
                  insr.addOutputProcesser(op);
                  errsr.addOutputProcesser(op);
                  insr.startReading();
                  errsr.startReading();

                  while (true) {
                     if (!this.previousProcessEnded) {
                        try {
                           Thread.sleep(100L);
                           continue;
                        } catch (InterruptedException var17) {
                        }
                     }

                     insr.removeOutputProcesser(op);
                     errsr.removeOutputProcesser(op);
                     insr.removeOutputProcesser(userOutProc);
                     errsr.removeOutputProcesser(userOutProc);
                     break;
                  }
               }
            } else if (type.equals("InvokeClass")) {
               this.executeClass(command.trim(), additionalParams);
            }
         } catch (Exception var18) {
            logger.log(Level.WARNING, var18.getMessage());
            var18.printStackTrace();
         }
      }
   }

   public void executeClass(String invokeClassStr, Properties additionalParams) {
      try {
         com.manageengine.ads.startup.process.InvokeClass invokeClass = (com.manageengine.ads.startup.process.InvokeClass)this.invokeClassMap
            .get(invokeClassStr);
         if (invokeClass == null) {
            invokeClass = (com.manageengine.ads.startup.process.InvokeClass)Class.forName(invokeClassStr).newInstance();
            this.invokeClassMap.put(invokeClassStr, invokeClass);
         }

         invokeClass.executeProgram(additionalParams, new String[0]);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void main(String[] args) throws Exception {
      StartupUtil.getInstance().initSystemStreams("startout");
      if (args.length < 2) {
         logger.log(Level.INFO, "Useage : java ProductStarter <Process name> <relative path of conf file from 'product.home' system property>");
         System.exit(0);
      }

      if (args.length > 1) {
         String productHome = System.getProperty("product.home");
         if (productHome == null) {
            logger.log(Level.INFO, "Set 'product.home' system property.");
            System.exit(0);
         }

         String processInfoFileName = productHome + File.separator + args[0];
         if (!new File(processInfoFileName).exists()) {
            logger.log(Level.INFO, "Wrong ProcessInfo conf File. Using default ProcessInfo File " + processInfoFileName);
            processInfoFileName = productHome + File.separator + "conf/TrayIconInfo.xml";
         }

         ProductStarter emst = new ProductStarter(processInfoFileName);
         if ("StartADSSPConsole".equalsIgnoreCase(args[1]) && com.manageengine.ads.startup.util.StartupUtil.isHAEnabled()) {
            emst.executeProcess("StartADSSPClient");
         } else {
            emst.executeProcess(args[1]);
         }

         System.exit(0);
      }
   }
}
