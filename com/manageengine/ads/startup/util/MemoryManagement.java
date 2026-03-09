package com.manageengine.ads.startup.util;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;
import org.tanukisoftware.wrapper.WrapperManager;

public class MemoryManagement {
   protected static Logger logger = Logger.getLogger("StartLog");

   private static boolean changeMemConfg(String processFileStr, String containsStr, String replaceStr) {
      boolean ret = false;
      boolean backUp = false;
      File processFile = new File(processFileStr);
      String productHome = System.getProperty("product.home");
      String backUpDirStr = productHome + File.separator + "backUp";
      File backUpDir = new File(backUpDirStr);
      if (!backUpDir.exists()) {
         boolean ex = backUpDir.mkdir();
      }

      if (FileUtil.isEveryThingOk(backUpDir) && FileUtil.isEveryThingOk(processFile) && FileUtil.copy(processFileStr, backUpDirStr)) {
         backUp = true;
      }

      if (backUp && FileUtil.isEveryThingOk(processFile)) {
         try {
            List<String> lines = FileUtils.readLines(processFile);
            StringBuilder wholeFile = new StringBuilder();

            for (String s : lines) {
               String line = s.trim();
               if (line.startsWith(containsStr)) {
                  line = replaceStr;
               }

               wholeFile.append(line).append("\r\n");
            }

            FileUtils.write(processFile, wholeFile);
            ret = true;
         } catch (Exception var14) {
            logger.log(Level.INFO, "Exception:");
            var14.printStackTrace();
            logger.log(Level.INFO, "Restore the backup file:");
            String source = backUpDirStr + File.separator + processFile.getName();
            String dest = processFile.getParent();
            if (FileUtil.copy(source, dest)) {
               logger.log(Level.INFO, "Sucessfully Restored");
            }
         }
      }

      return ret;
   }

   private static String getBuildProcessorArchitecture() {
      String processorArchitecture = null;

      try {
         String fileHome = System.getProperty("server.home") + File.separator + "conf";
         Properties installProp = new Properties();
         File installFile = new File(fileHome + File.separator + "product.conf");
         if (installFile.exists()) {
            installProp.load(new FileInputStream(installFile));
            processorArchitecture = installProp.getProperty("product.processor_architecture");
            if (processorArchitecture == null) {
               installProp.setProperty("product.processor_architecture", "32");
               installProp.store(new FileOutputStream(installFile), null);
               processorArchitecture = "32";
               logger.info("Newly Added 'product.processor_architecture=32' property in 'product.conf' file.");
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return processorArchitecture;
   }

   public static void checkMemoryConfg() {
      String productHome = System.getProperty("product.home");
      File memOutFile = new File(productHome + File.separator + "logs" + File.separator + "memOut.txt");
      boolean out = isOutOfMemory();
      if (out) {
         logger.log(Level.INFO, " Out of Memory Exception Occurs,going to increase java heap space");
         long ramSize = getSystemRamSizeinMB();
         if (ramSize != 0L) {
            logger.log(Level.INFO, "System ram size " + ramSize + " MB");
            long oneThirdMem = ramSize / 3L;
            long currentMemValue = getCurrentMemoryInWrapper();
            String customHeapMemory = ObjectFactory.getServiceProperty("ads.startup.memorymanagement.custom_wrapper_heap_memory");
            long memValue;
            if (StrUtil.isNullOrEmpty(customHeapMemory)) {
               memValue = oneThirdMem;
            } else {
               memValue = currentMemValue + Long.parseLong(customHeapMemory);
            }

            String processorArch = getBuildProcessorArchitecture();
            if (processorArch != null) {
               if ("32".equals(processorArch.trim())) {
                  if (memValue > 1000L) {
                     memValue = 1000L;
                  }
               } else if ("64".equals(processorArch.trim())) {
                  if (memValue > oneThirdMem) {
                     memValue = oneThirdMem;
                  }
               } else {
                  logger.log(Level.INFO, "SEVERE ERROR - Wrong value found in processor architecture from product.conf file ");
                  memValue = 1000L;
               }
            } else {
               logger.log(Level.INFO, " SEVERE ERROR - Processor Architecture can't be NULL in product.conf file ");
               memValue = 1000L;
            }

            long diff = memValue - currentMemValue;
            if (diff < 50L) {
               logger.log(Level.INFO, "Current Memory Settings are OK");
               logger.log(Level.INFO, "memOutFile delete status : " + memOutFile.delete());
               return;
            }

            String memValueStr = String.valueOf(memValue);
            logger.log(Level.INFO, "memValueStr " + memValueStr);
            String wrapperConfFile = productHome + File.separator + "conf" + File.separator + "wrapper.conf";
            String containsStr = "wrapper.java.maxmemory";
            String replaceStr = "wrapper.java.maxmemory = " + memValueStr;
            boolean isWrapperConfigChanged = changeMemConfg(wrapperConfFile, containsStr, replaceStr);
            if (isWrapperConfigChanged) {
               logger.log(Level.INFO, "Wrapper.conf successfully configured ");
               logger.log(Level.INFO, "memOutFile delete status : " + memOutFile.delete());
               logger.log(Level.INFO, "To affect the changed memory configurations,forcing new wrapper to restart the JVM ");
               WrapperManager.restart();
            } else {
               logger.log(Level.INFO, "Wrapper.conf configuration failed");
            }
         } else {
            logger.log(Level.INFO, "Current Memory Settings are OK");
         }
      } else {
         logger.log(Level.INFO, "Out of Memory Exception Not occurs");
      }
   }

   private static native long GetSystemRAMSizeInBytes();

   public static long getSystemRamSizeinMB() {
      logger.log(Level.INFO, "getSystemRAMSizeInBytes");
      long ramSize = GetSystemRAMSizeInBytes();
      logger.log(Level.INFO, "GetSystemRAMSizeInBytes: " + ramSize);
      if (ramSize != 0L) {
         ramSize /= 1048576L;
      }

      return ramSize;
   }

   public static boolean isOutOfMemory() {
      boolean ret = false;
      String productHome = System.getProperty("product.home");
      logger.log(Level.INFO, "productHome: " + productHome);
      String processFileStr1 = productHome + File.separator + "logs" + File.separator + "memOut.txt";
      logger.log(Level.INFO, "processFileStr1: " + processFileStr1);
      File processFile1 = new File(processFileStr1);
      if (processFile1.exists()) {
         logger.log(Level.INFO, "Out of memory file exist,so java heap exceed the limit on previous start");
         ret = true;
      }

      return ret;
   }

   public static long getCurrentMemoryInWrapper() {
      logger.log(Level.INFO, "Checking current memory settings");
      String productHome = System.getProperty("product.home");
      String processFileStr = productHome + File.separator + "conf" + File.separator + "wrapper.conf";
      long currentMem = 0L;

      try {
         List<String> lines = FileUtils.readLines(new File(processFileStr));
         String processStr = "";

         for (String s : lines) {
            String line = s.trim();
            if (line.startsWith("wrapper.java.maxmemory")) {
               processStr = line;
            }
         }

         String confSizeStr = processStr.substring(processStr.indexOf(61) + 1).trim();
         currentMem = Long.parseLong(confSizeStr);
         logger.log(Level.INFO, "Current size: " + currentMem);
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return currentMem;
   }

   static {
      try {
         System.loadLibrary("ManageEngineADSStartup");
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
