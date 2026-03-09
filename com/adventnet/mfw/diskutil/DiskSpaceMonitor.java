package com.adventnet.mfw.diskutil;

import com.adventnet.persistence.internal.AppResources;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.Properties;
import java.util.Timer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DiskSpaceMonitor {
   private Timer diskSpaceMonitorScheduler = new Timer();
   static final Logger LOGGER = Logger.getLogger(DiskSpaceMonitor.class.getName());
   private static String server_home = AppResources.SERVER_HOME;

   public void createDiskSpaceSchedule(
      String path,
      long lowerLimit,
      long upperLimit,
      DiskSpaceMonitorConstants.SPACEUNIT byteType,
      long period,
      DiskSpaceMonitorConstants.TIMEUNIT periodType,
      DiskSpaceMonitorHandler handler
   ) throws Exception {
      String[] pathArr = path.split(",");

      for (String pathToCheck : pathArr) {
         if (!this.isValidFilePath(pathToCheck)) {
            throw new FileNotFoundException("The DiskSpaceMonitoring path {" + pathToCheck + "} specified in system_properties.conf file is not valid. ");
         }
      }

      this.diskSpaceMonitorScheduler
         .schedule(
            new DiskSpaceMonitorTask(this.toBytes(byteType, lowerLimit), this.toBytes(byteType, upperLimit), path, handler),
            0L,
            this.toMillis(periodType, period)
         );
   }

   public void createDiskSpaceSchedule(
      String path,
      long upperLimit,
      DiskSpaceMonitorConstants.SPACEUNIT byteType,
      long period,
      DiskSpaceMonitorConstants.TIMEUNIT periodType,
      DiskSpaceMonitorHandler handler
   ) throws Exception {
      this.createDiskSpaceSchedule(path, 0L, upperLimit, byteType, period, periodType, handler);
   }

   public void createDiskSpaceSchedule(String path, long lowerLimit, long upperLimit, long period, DiskSpaceMonitorHandler handler) throws Exception {
      this.createDiskSpaceSchedule(
         path, lowerLimit, upperLimit, DiskSpaceMonitorConstants.SPACEUNIT.MB, period, DiskSpaceMonitorConstants.TIMEUNIT.SECONDS, handler
      );
   }

   public void createDiskSpaceSchedule(String path, long upperLimit, long period, DiskSpaceMonitorHandler handler) throws Exception {
      this.createDiskSpaceSchedule(path, upperLimit, DiskSpaceMonitorConstants.SPACEUNIT.MB, period, DiskSpaceMonitorConstants.TIMEUNIT.SECONDS, handler);
   }

   public void cancelDiskSpaceScheduler() {
      if (this.diskSpaceMonitorScheduler != null) {
         this.diskSpaceMonitorScheduler.cancel();
         this.diskSpaceMonitorScheduler.purge();
      }
   }

   public void createDiskSpaceScheduleFromProps(Properties props) throws Exception {
      try {
         long lowerLimit = Long.parseLong(props.getProperty("diskcheck.min", "100"));
         long upperLimit = Long.parseLong(props.getProperty("diskcheck.max", "200"));
         long period = Long.parseLong(props.getProperty("diskcheck.period", "30"));
         String periodTypeStr = props.getProperty("diskcheck.periodtype", "mins");
         DiskSpaceMonitorConstants.TIMEUNIT periodType = periodTypeStr.equalsIgnoreCase("secs")
            ? DiskSpaceMonitorConstants.TIMEUNIT.SECONDS
            : (
               periodTypeStr.equalsIgnoreCase("mins")
                  ? DiskSpaceMonitorConstants.TIMEUNIT.MINUTES
                  : (periodTypeStr.equalsIgnoreCase("hrs") ? DiskSpaceMonitorConstants.TIMEUNIT.HOURS : DiskSpaceMonitorConstants.TIMEUNIT.SECONDS)
            );
         String byteTypeStr = props.getProperty("diskcheck.bytetype", "mb");
         DiskSpaceMonitorConstants.SPACEUNIT byteType = byteTypeStr.equalsIgnoreCase("mb")
            ? DiskSpaceMonitorConstants.SPACEUNIT.MB
            : (byteTypeStr.equalsIgnoreCase("gb") ? DiskSpaceMonitorConstants.SPACEUNIT.GB : DiskSpaceMonitorConstants.SPACEUNIT.MB);
         boolean isDbHomePresent = false;
         if (Boolean.getBoolean("db.home") && this.isValidFilePath(System.getProperty("db.home"))) {
            isDbHomePresent = true;
         }

         String path = props.getProperty("diskcheck.path");
         if (path == null) {
            path = server_home;
            if (isDbHomePresent) {
               path = path + "," + System.getProperty("db.home");
            }
         }

         String handlerClass = props.getProperty("diskcheck.handler", null);
         DiskSpaceMonitorHandler handler = null;
         if (handlerClass != null) {
            handler = (DiskSpaceMonitorHandler)Thread.currentThread().getContextClassLoader().loadClass(handlerClass).newInstance();
         }

         this.createDiskSpaceSchedule(path, lowerLimit, upperLimit, byteType, period, periodType, handler);
      } catch (Exception var16) {
         var16.printStackTrace();
         throw var16;
      }
   }

   private long toBytes(DiskSpaceMonitorConstants.SPACEUNIT byteType, long upperLimit) {
      return byteType.equals(DiskSpaceMonitorConstants.SPACEUNIT.BYTES)
         ? upperLimit
         : (
            byteType.equals(DiskSpaceMonitorConstants.SPACEUNIT.MB)
               ? upperLimit * 1024L * 1024L
               : (byteType.equals(DiskSpaceMonitorConstants.SPACEUNIT.GB) ? upperLimit * 1024L * 1024L * 1024L : 0L)
         );
   }

   private long toMillis(DiskSpaceMonitorConstants.TIMEUNIT periodType, long period) {
      return periodType.equals(DiskSpaceMonitorConstants.TIMEUNIT.MILLIS)
         ? period
         : (
            periodType.equals(DiskSpaceMonitorConstants.TIMEUNIT.SECONDS)
               ? period * 1000L
               : (
                  periodType.equals(DiskSpaceMonitorConstants.TIMEUNIT.MINUTES)
                     ? period * 1000L * 60L
                     : (periodType.equals(DiskSpaceMonitorConstants.TIMEUNIT.HOURS) ? period * 1000L * 60L * 60L : 0L)
               )
         );
   }

   private boolean isValidFilePath(String path) {
      try {
         return new File(path).exists();
      } catch (SecurityException var3) {
         LOGGER.log(Level.INFO, "Does not have read permission to access the specified path");
         throw var3;
      }
   }
}
