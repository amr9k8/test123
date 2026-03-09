package com.adventnet.memalloc;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MemoryConfig {
   private static Logger logger = Logger.getLogger("StartLog");

   private static native long GetSystemRAMSizeInBytes();

   public static void checkMemoryConfg() {
      logger.log(Level.INFO, " Out of Memory Exception Occurs,going to increase java heap space");
      String productHome = System.getProperty("product.home");
      long ramSize = getSystemRamSizeinMB();
      logger.log(Level.INFO, "System RAM Size" + ramSize);
      long canBeSetMem = ramSize / 3L;
      canBeSetMem = canBeSetMem < 1024L ? canBeSetMem : 1024L;
      if (ramSize != 0L && !isAlreadySet(canBeSetMem)) {
         String memValueStr = new Long(canBeSetMem).toString();
         logger.log(Level.INFO, "memValueStr " + memValueStr);
         String filePath = productHome + File.separator + "conf" + File.separator + "wrapper.conf";
         logger.log(Level.INFO, "filePath: " + filePath);
         String findStr = "wrapper.java.maxmemory";
         String replaceStr = "wrapper.java.maxmemory = " + memValueStr;
         changeMemConfg(filePath, findStr, replaceStr);
         filePath = productHome + File.separator + "bin" + File.separator + "run.bat";
         logger.log(Level.INFO, "filePath: " + filePath);
         findStr = "set JAVA_OPTS=%JAVA_OPTS% -Xmx";
         replaceStr = "set JAVA_OPTS=%JAVA_OPTS% -Xmx" + memValueStr + "m";
         changeMemConfg(filePath, findStr, replaceStr);
      } else {
         logger.log(Level.INFO, "Current Memory Settings are OK");
      }
   }

   private static boolean isAlreadySet(long currMemSize) {
      boolean ret = false;
      logger.log(Level.INFO, "Checking current memory settings");
      String productHome = System.getProperty("product.home");
      String processFileStr = productHome + File.separator + "conf" + File.separator + "wrapper.conf";
      FileReader inputFileReader = null;

      try {
         File processFile = new File(processFileStr);
         inputFileReader = new FileReader(processFile);
         BufferedReader bufReader = new BufferedReader(inputFileReader);
         String confText = "";
         String containsStr = "wrapper.java.maxmemory";

         while ((confText = bufReader.readLine()) != null && !confText.contains(containsStr)) {
         }

         String confSizeStr = confText.substring(confText.indexOf(61) + 1).trim();
         long confSize = new Long(confSizeStr);
         logger.log(Level.INFO, "Max Memory set in wrapper.conf is " + confSize);
         long diff = currMemSize - confSize;
         if (diff < 50L) {
            ret = true;
         }

         bufReader.close();
      } catch (Exception var23) {
         var23.printStackTrace();
      } finally {
         try {
            if (inputFileReader != null) {
               inputFileReader.close();
            }
         } catch (Exception var22) {
            var22.printStackTrace();
         }
      }

      return ret;
   }

   private static void changeMemConfg(String processFileStr, String containsStr, String replaceStr) {
      boolean backUp = false;
      File processFile = new File(processFileStr);
      FileReader inputFileReader = null;
      String productHome = System.getProperty("SERVER_HOME");
      String backUpDirStr = productHome + File.separator + "backUp";
      File backUpDir = new File(backUpDirStr);
      if (!backUpDir.exists()) {
         boolean e = backUpDir.mkdir();
      }

      if (FileUtil.isEveryThingOk(backUpDir) && FileUtil.isEveryThingOk(processFile) && FileUtil.copy(processFileStr, backUpDirStr)) {
         backUp = true;
      }

      if (backUp && FileUtil.isEveryThingOk(processFile)) {
         try {
            inputFileReader = new FileReader(processFile);
            BufferedReader bfre = new BufferedReader(inputFileReader);
            String fileStr = null;
            String wholefile = "";

            while ((fileStr = bfre.readLine()) != null) {
               if (fileStr.contains(containsStr)) {
                  fileStr = replaceStr;
               }

               wholefile = wholefile + fileStr + "\r\n";
            }

            bfre.close();
            inputFileReader.close();
            FileWriter outFileWriter = new FileWriter(processFile);
            outFileWriter.write(wholefile);
            outFileWriter.close();
            logger.log(Level.INFO, processFileStr + " is successfully updated : ");
         } catch (Exception var21) {
            var21.printStackTrace();
            logger.log(Level.INFO, "Restoring the backup file:");
            String source = backUpDirStr + File.separator + processFile.getName();
            String dest = processFile.getParent();
            if (FileUtil.copy(source, dest)) {
               logger.log(Level.INFO, "Sucessfully Restored");
            }
         } finally {
            try {
               if (inputFileReader != null) {
                  inputFileReader.close();
               }
            } catch (Exception var20) {
               var20.printStackTrace();
            }
         }
      }
   }

   public static long getSystemRamSizeinMB() {
      logger.log(Level.INFO, "getSystemRAMSizeInBytes");
      long ramSize = GetSystemRAMSizeInBytes();
      logger.log(Level.INFO, "GetSystemRAMSizeInBytes: " + ramSize);
      if (ramSize != 0L) {
         ramSize /= 1048576L;
      }

      return ramSize;
   }

   public static void main(String[] args) {
      logger.log(Level.INFO, " Rewriting wrapper.conf...... ");
      checkMemoryConfg();
   }

   static {
      try {
         logger.log(Level.INFO, "Loading Library ADSMStarter");
         System.loadLibrary("ADSMStarter");
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception while loading ADSMStarter");
         var1.printStackTrace();
      }
   }
}
