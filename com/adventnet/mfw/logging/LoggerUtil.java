package com.adventnet.mfw.logging;

import com.adventnet.mfw.Starter;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LoggerUtil {
   private static Logger LOGGER = Logger.getLogger(LoggerUtil.class.getName());
   private static String server_home = AppResources.SERVER_HOME;

   public static void setLoggerLevel(String loggerName, Level level, boolean persistLevel) {
      ClassLoader currentLoader = Thread.currentThread().getContextClassLoader();

      try {
         Logger.getLogger(loggerName).setLevel(level);
         ClassLoader tempClassLoader = currentLoader;

         while (tempClassLoader != ClassLoader.getSystemClassLoader()) {
            tempClassLoader = tempClassLoader.getParent();
            Thread.currentThread().setContextClassLoader(tempClassLoader);
            Logger.getLogger(loggerName).setLevel(level);
         }

         if (persistLevel) {
            persistNewLoggerLevel(loggerName, level);
            LOGGER.info("New logger level persisted...");
         }
      } finally {
         Thread.currentThread().setContextClassLoader(currentLoader);
      }
   }

   public static List<Logger> getLogger(String loggerName) {
      List<Logger> loggerList = new ArrayList<>();
      ClassLoader currentLoader = Thread.currentThread().getContextClassLoader();

      try {
         ClassLoader tempClassLoader = currentLoader;

         while (tempClassLoader != ClassLoader.getSystemClassLoader()) {
            List<String> loggerNames = LogManager.getLoggingMXBean().getLoggerNames();
            if (loggerNames.contains(loggerName)) {
               loggerList.add(Logger.getLogger(loggerName));
            }

            tempClassLoader = tempClassLoader.getParent();
            Thread.currentThread().setContextClassLoader(tempClassLoader);
         }
      } finally {
         Thread.currentThread().setContextClassLoader(currentLoader);
      }

      return Collections.unmodifiableList(loggerList);
   }

   public static Set<Logger> getAllLoggers(Pattern pattern) {
      Set<Logger> loggers = new HashSet<>();
      ClassLoader currentLoader = Thread.currentThread().getContextClassLoader();

      try {
         ClassLoader tempClassLoader = currentLoader;

         while (tempClassLoader != ClassLoader.getSystemClassLoader()) {
            for (String loggerName : LogManager.getLoggingMXBean().getLoggerNames()) {
               if (pattern != null) {
                  Matcher matcher = pattern.matcher(loggerName);
                  if (matcher.matches()) {
                     addLoggerToSet(loggers, loggerName);
                  }
               } else {
                  addLoggerToSet(loggers, loggerName);
               }
            }

            tempClassLoader = tempClassLoader.getParent();
            Thread.currentThread().setContextClassLoader(tempClassLoader);
         }
      } finally {
         Thread.currentThread().setContextClassLoader(currentLoader);
      }

      return Collections.unmodifiableSet(loggers);
   }

   private static void addLoggerToSet(Set<Logger> loggers, String loggerName) {
      for (Logger logger : getLogger(loggerName)) {
         if (!loggers.contains(logger)) {
            loggers.add(logger);
         }
      }
   }

   private static void persistNewLoggerLevel(String loggerName, Level level) {
      String serverHome = server_home;
      String dynamicPropertyFilePath = buildString(serverHome, File.separator, "conf", File.separator, "dynamic-logging.properties");
      File dynamicPropFile = new File(dynamicPropertyFilePath);
      InputStream dynamicFileIPStream = null;
      OutputStream dynamicPropOPStream = null;
      Properties prop = new Properties();

      try {
         if (dynamicPropFile.exists()) {
            dynamicFileIPStream = new FileInputStream(dynamicPropertyFilePath);
            prop.load(dynamicFileIPStream);
         }

         prop.setProperty(loggerName + ".level", level.toString());
         dynamicPropOPStream = new FileOutputStream(dynamicPropertyFilePath);
         prop.store(dynamicPropOPStream, "Dynamic logging properties");
      } catch (IOException var21) {
         Logger.getLogger(LoggerUtil.class.getName()).log(Level.SEVERE, null, var21);
      } finally {
         try {
            if (dynamicFileIPStream != null) {
               dynamicFileIPStream.close();
            }
         } catch (IOException var20) {
            LOGGER.log(Level.SEVERE, null, var20);
         }

         try {
            if (dynamicPropOPStream != null) {
               dynamicPropOPStream.close();
            }
         } catch (IOException var19) {
            LOGGER.log(Level.SEVERE, null, var19);
         }
      }
   }

   private static String buildString(String... strArray) {
      StringBuilder strBuff = new StringBuilder();

      for (String string : strArray) {
         strBuff.append(string);
      }

      return strBuff.toString();
   }

   public static void initLog(String name) throws Exception {
      initLog(name, Configuration.getLong("log.file.rotate.size", 10485760L), false);
   }

   public static void initLog(String name, boolean ignoreDateInFileName) throws Exception {
      initLog(name, Long.valueOf(System.getProperty("log.file.rotate.size", "10485760")), ignoreDateInFileName);
   }

   public static void disableLogger() throws Exception {
      File logPropFile = File.createTempFile("log", ".prop", new File(server_home, "conf"));
      logPropFile.deleteOnExit();
      System.setProperty("java.util.logging.config.file", logPropFile.getCanonicalPath());
      Properties props = new Properties();
      String loggerClass = "java.util.logging.FileHandler";
      props.setProperty(".handlers", loggerClass);
      props.setProperty("handlers", loggerClass);
      props.setProperty(loggerClass + ".level", "OFF");

      try (OutputStream os = Files.newOutputStream(logPropFile.toPath())) {
         props.store(os, null);
      }

      LogsArchiver.flushHandlersInfo();
      LogManager.getLogManager().readConfiguration();
      LOGGER = Logger.getLogger(LoggerUtil.class.getName());
      logPropFile.delete();
      System.setProperty("log.enabled", "true");
   }

   public static void initLog(String name, long fileSplitSize, boolean ignoreDateInFileName) throws Exception {
      String homeDir = server_home;
      String logPropName = homeDir + "/conf/" + name + "log.props";
      System.setProperty("java.util.logging.config.file", logPropName);
      Properties props = new Properties();
      props.setProperty(".handlers", "com.adventnet.mfw.logging.ExtendedJDKFileHandler");
      props.setProperty("handlers", "com.adventnet.mfw.logging.ExtendedJDKFileHandler");
      props.setProperty("com.adventnet.mfw.logging.ExtendedJDKFileHandler.level", "INFO");
      File logFolder = new File(homeDir + "/logs");
      String logFileName = null;
      if (ignoreDateInFileName) {
         logFileName = logFolder.getCanonicalPath() + File.separator + name + "log_%g.txt";
      } else {
         DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd");
         Date date = new Date();
         logFileName = logFolder.getCanonicalPath() + File.separator + name + "log_" + dateFormat.format(date) + "_%g.txt";
      }

      props.setProperty("com.adventnet.mfw.logging.ExtendedJDKFileHandler.pattern", logFileName);
      props.setProperty("com.adventnet.mfw.logging.ExtendedJDKFileHandler.formatter", "com.adventnet.mfw.logging.DefaultFormatter");
      props.setProperty("com.adventnet.mfw.logging.ExtendedJDKFileHandler.limit", String.valueOf(fileSplitSize));
      props.setProperty("com.adventnet.mfw.logging.ExtendedJDKFileHandler.count", "10");
      props.setProperty("com.adventnet.mfw.logging.ExtendedJDKFileHandler.append", "true");
      FileOutputStream fos = null;
      InputStream in = null;

      try {
         fos = new FileOutputStream(logPropName);
         props.store(fos, "Logger for " + name);
         in = new FileInputStream(logPropName);
         LogsArchiver.flushHandlersInfo();
         LogManager.getLogManager().readConfiguration();
         LOGGER = Logger.getLogger(LoggerUtil.class.getName());
         System.setOut(new Starter.SysLogStream(true));
         System.setErr(new Starter.SysLogStream(false));
      } finally {
         if (in != null) {
            in.close();
         }

         if (fos != null) {
            fos.close();
         }

         File logProp = new File(logPropName);
         logProp.delete();
         System.setProperty("log.enabled", "true");
      }
   }

   public static boolean reloadLoggingProperties() throws Exception {
      LOGGER.info("Reinitializing logging.properties");
      String serverHome = server_home;
      String staticLogginPropLoc = System.getProperty("java.util.logging.config.file");
      String dynamicPropertyFilePath = buildString(serverHome, File.separator, "conf", File.separator, "dynamic-logging.properties");
      File dynamicPropFile = new File(dynamicPropertyFilePath);
      boolean isReloaded = false;
      if (dynamicPropFile.exists()) {
         InputStream staticFileIPStream = null;
         InputStream dynamicFileIPSream = null;
         InputStream mergedFileIPStream = null;
         OutputStream mergedFileOPStream = null;
         String mergedPropertyFilePath = buildString(serverHome, File.separator, "conf", File.separator, "merged-logging.properties");

         try {
            String staticPropertyFilePath = buildString(staticLogginPropLoc);
            File mergedPropFile = new File(mergedPropertyFilePath);
            if (mergedPropFile.exists()) {
               mergedPropFile.delete();
            }

            staticFileIPStream = new FileInputStream(staticPropertyFilePath);
            dynamicFileIPSream = new FileInputStream(dynamicPropertyFilePath);
            Properties prop = new Properties();
            prop.load(staticFileIPStream);
            prop.load(dynamicFileIPSream);
            mergedFileOPStream = new FileOutputStream(mergedPropertyFilePath);
            prop.store(mergedFileOPStream, "Merged logging properties");
            LOGGER.log(Level.INFO, "Properties files merged. Merged file created at ::: {0}", mergedPropertyFilePath);
            InputStream var28 = new FileInputStream(mergedPropertyFilePath);
            LogsArchiver.flushHandlersInfo();
            LogManager.getLogManager().reset();
            LogManager.getLogManager().readConfiguration(var28);
            LOGGER = Logger.getLogger(LoggerUtil.class.getName());
            LOGGER.info("logging.properties reinitialized by merged-logging.properties file...");
            isReloaded = true;
         } catch (Exception var26) {
            throw var26;
         } finally {
            try {
               if (staticFileIPStream != null) {
                  staticFileIPStream.close();
               }
            } catch (IOException var25) {
               LOGGER.log(Level.SEVERE, null, var25);
            }

            try {
               if (dynamicFileIPSream != null) {
                  dynamicFileIPSream.close();
               }
            } catch (IOException var24) {
               LOGGER.log(Level.SEVERE, null, var24);
            }

            try {
               if (mergedFileOPStream != null) {
                  mergedFileOPStream.close();
               }
            } catch (IOException var23) {
               LOGGER.log(Level.SEVERE, null, var23);
            }

            File mergedFile = new File(mergedPropertyFilePath);
            if (mergedFile.exists()) {
               mergedFile.delete();
            }
         }
      } else {
         LOGGER.info(dynamicPropertyFilePath);
         LOGGER.info("dynamic-logging.properties not exist hence reinitialize logger properties ignored");
      }

      return isReloaded;
   }
}
