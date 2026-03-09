package com.manageengine.ads.fw.onpremise.logretention;

import com.adventnet.persistence.DataObject;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogRetentionHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void enableDisableSchedule(boolean status) {
      try {
         Long productId = CommonUtil.getProductId();
         CommonUtil.setProductParamValue(productId.toString(), "ENABLE_LOG_RETENTION", String.valueOf(status));
         Long scheduleID = PersistenceUtil.getIDByNameForSchedule("LogRetentionSchedule");
         JSONArray scheduleIDs = new JSONArray();
         scheduleIDs.put(scheduleID);
         SchedulerUtil.enableDisableSchedule(scheduleIDs, status);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   public static void updateLogRetentionPeriod(String retentionPeriod) {
      try {
         Long scheduleID = PersistenceUtil.getIDByNameForSchedule("LogRetentionSchedule");
         Properties schedulerDetails = new Properties();
         schedulerDetails.put("REPEAT_FREQUENCY", "Hourly");
         schedulerDetails.put("TIME_PERIOD", retentionPeriod);
         schedulerDetails.put("UNIT_OF_TIME", "Hours");
         schedulerDetails.put("EXECUTE_IMMEDIATELY", "true");
         com.manageengine.ads.fw.util.SchedulerUtil.deleteScheduleRow(scheduleID);
         com.manageengine.ads.fw.util.SchedulerUtil.createScheduleRow(scheduleID, "LogRetentionSchedule", "Schedule for log retention");
         com.manageengine.ads.fw.util.SchedulerUtil.createPeriodicRow(scheduleID, schedulerDetails);
         com.manageengine.ads.fw.util.SchedulerUtil.createScheduledTaskRow("LogRetentionSchedule", "LogRetentionTask");
         com.manageengine.ads.fw.util.SchedulerUtil.updateScheduledTask(scheduleID);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   public static int getLogRetentionPeriod() {
      int retentionPeriod = 180;

      try {
         Long scheduleID = PersistenceUtil.getIDByNameForSchedule("LogRetentionSchedule");
         new JSONObject();
         DataObject schedulerDO = com.manageengine.ads.fw.util.SchedulerUtil.getSchedulerSettings(scheduleID);
         if (!schedulerDO.isEmpty()) {
            JSONObject schedulerTable = JSONUtil.getTableFirstRowAsJSON(schedulerDO, "Periodic");
            retentionPeriod = schedulerTable.optInt("TIME_PERIOD") / 24;
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      return retentionPeriod;
   }

   public static void deleteOldArchive() {
      FileReader in = null;

      try {
         int retentionPeriod = getLogRetentionPeriod();
         String homeDir = System.getProperty("server.home");
         String logFile = homeDir + File.separator + "conf" + File.separator + "logging.properties";
         String defaultArchiveDir = homeDir + File.separator + "logs" + File.separator + "archive";
         in = new FileReader(logFile);
         Properties prop = new Properties();
         prop.load(in);
         in.close();
         String[] handlers = prop.getProperty("handlers").split(",");
         ArrayList<String> dirList = new ArrayList<>();

         for (String handler : handlers) {
            String dir = LogManager.getLogManager().getProperty(handler + ".archive.dir");
            dir = dir != null ? dir.trim() : defaultArchiveDir;
            if (!dirList.contains(dir)) {
               dirList.add(dir);
               File archiveDir = new File(dir);
               if (archiveDir.exists() && archiveDir.list().length != 0) {
                  File[] files = archiveDir.listFiles();

                  for (File file : files) {
                     int diff = (int)((new Date().getTime() - file.lastModified()) / 86400000L);
                     if (diff >= retentionPeriod) {
                        file.delete();
                     }
                  }
               }
            }
         }
      } catch (Exception var28) {
         logger.log(Level.INFO, " ", (Throwable)var28);
      } finally {
         try {
            if (in != null) {
               in.close();
            }
         } catch (Exception var27) {
            var27.printStackTrace();
         }
      }
   }
}
