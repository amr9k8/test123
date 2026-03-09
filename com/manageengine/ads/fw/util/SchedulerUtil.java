package com.manageengine.ads.fw.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.util.CalendarRowConfig;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SchedulerUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void deleteScheduleRow(Long scheduleID) {
      try {
         DataObject dob = CommonUtil.getPersistence(new boolean[0]).get("Schedule", new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleID, 0));
         if (!dob.isEmpty()) {
            dob.deleteRows("Schedule", (Criteria)null);
            CommonUtil.getPersistence(new boolean[0]).update(dob);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   public static void createCalenderRow(Long scheduleID, Properties schedulerDetails) {
      try {
         Persistence p = CommonUtil.getPersistence(new boolean[0]);
         DataObject taskInputDO = p.constructDataObject();
         CalendarRowConfig calRowConf = new CalendarRowConfig();
         String repeatFrequency = (String)schedulerDetails.get("REPEAT_FREQUENCY");
         if (repeatFrequency.equalsIgnoreCase("MONTHLY")) {
            calRowConf.setDates(new int[]{Integer.parseInt((String)schedulerDetails.get("DATE_OF_MONTH"))});
         } else if (repeatFrequency.equalsIgnoreCase("WEEKLY")) {
            calRowConf.setDaysOfWeek(new int[]{Integer.parseInt((String)schedulerDetails.get("DAY_OF_WEEK"))});
         }

         if (schedulerDetails.containsKey("TIME_ZONE")) {
            calRowConf.setTimeZone(schedulerDetails.getProperty("TIME_ZONE"));
         }

         calRowConf.setScheduleType(repeatFrequency);
         calRowConf.setExecutionTime(Integer.parseInt((String)schedulerDetails.get("HOURS")), Integer.parseInt((String)schedulerDetails.get("MINUTES")), 0);
         Row r = calRowConf.toCalendarRow();
         r.set("SCHEDULE_ID", scheduleID);
         taskInputDO.addRow(r);
         p.add(taskInputDO);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Error in creating a row in calendar", (Throwable)var7);
      }
   }

   public static void createPeriodicRow(Long scheduleID, Properties schedulerDetails) {
      try {
         Persistence p = CommonUtil.getPersistence(new boolean[0]);
         DataObject taskInputDO = p.constructDataObject();
         String repeatFrequency = schedulerDetails.getProperty("REPEAT_FREQUENCY");
         Row row = new Row("Periodic");
         if ("Hourly".equalsIgnoreCase(repeatFrequency)) {
            row.set(1, scheduleID);
            row.set(4, Long.parseLong(schedulerDetails.get("TIME_PERIOD").toString()));
            row.set(5, schedulerDetails.get("UNIT_OF_TIME").toString());
            row.set(6, Boolean.parseBoolean(schedulerDetails.get("EXECUTE_IMMEDIATELY").toString()));
            taskInputDO.addRow(row);
            p.add(taskInputDO);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in creating a row in periodic", (Throwable)var6);
      }
   }

   public static void createScheduleRow(Long scheduleID, String scheduleName, String scheduleDescription) {
      try {
         Persistence p = CommonUtil.getPersistence(new boolean[0]);
         DataObject taskInputDO = p.constructDataObject();
         Row r = new Row("Schedule");
         r.set("SCHEDULE_ID", scheduleID);
         r.set("SCHEDULE_NAME", scheduleName);
         r.set("DESCRIPTION", scheduleDescription);
         taskInputDO.addRow(r);
         p.add(taskInputDO);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in creating a row in schedule", (Throwable)var6);
      }
   }

   public static void createScheduledTaskRow(String scheduleName, String taskName) {
      try {
         Persistence p = CommonUtil.getPersistence(new boolean[0]);
         DataObject taskInputDO = p.constructDataObject();
         Scheduler s = (Scheduler)BeanUtil.lookup("Scheduler");
         Row taskInputRow = new Row("Task_Input");
         taskInputDO.addRow(taskInputRow);
         s.scheduleTask(scheduleName, taskName, taskInputDO);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in creating a row in Task_Input table", (Throwable)var6);
      }
   }

   public static void createDefaultTaskInputRow(Long instanceID, String key, String value) {
      try {
         JSONObject rowDataAsJSON = new JSONObject();
         rowDataAsJSON.put("INSTANCE_ID", instanceID);
         rowDataAsJSON.put("VARIABLE_NAME", key);
         rowDataAsJSON.put("VARIABLE_VALUE", value);
         DBUtil.addRow("Default_Task_Input", rowDataAsJSON);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }
   }

   public static DataObject getSchedulerSettings(Long scheduleID) {
      DataObject sdob = null;

      try {
         sdob = PersistenceUtil.getSchedule(scheduleID, true);
      } catch (Exception var3) {
         logger.log(Level.INFO, " ", (Throwable)var3);
      }

      return sdob;
   }

   public static void createScheduledTaskRetry(long scheduleID, long taskID) {
      try {
         Persistence p = CommonUtil.getPersistence(new boolean[0]);
         DataObject symParamDO = p.constructDataObject();
         Row symParamRow = new Row("ScheduledTask_Retry");
         symParamRow.set("SCHEDULE_ID", scheduleID);
         symParamRow.set("TASK_ID", taskID);
         symParamRow.set("RETRY_COUNT", 5);
         symParamRow.set("RETRY_TIME_PERIOD", 15L);
         symParamRow.set("RETRY_UNIT_OF_TIME", "minutes");
         symParamRow.set("RETRY_FACTOR", 1);
         symParamDO.addRow(symParamRow);
         CommonUtil.getPersistence(new boolean[0]).update(symParamDO);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Error in updating scheduler_retry handler settings into DB", (Throwable)var7);
      }
   }

   public static void updateScheduledTask(long scheduleID) {
      try {
         Persistence p = CommonUtil.getPersistence(new boolean[0]);
         Criteria c = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleID, 0);
         DataObject dObj = p.get("Scheduled_Task", c);
         Row r = dObj.getRow("Scheduled_Task");
         r.set("TRANSACTION_TIME", -1);
         r.set("RETRY_HANDLER", "com.adventnet.taskengine.internal.DefaultScheduleRetryHandler");
         dObj.updateRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(dObj);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in updating scheduler_retry handler settings into DB", (Throwable)var6);
      }
   }

   public static Object getScheduleTime(Long scheduleID) {
      Object scheduleTime = null;

      try {
         Persistence p = CommonUtil.getPersistence(new boolean[0]);
         Criteria c = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleID, 0);
         DataObject dObj = p.get("Task_Input", c);
         if (!dObj.isEmpty()) {
            Row r = dObj.getRow("Task_Input");
            scheduleTime = r.get("SCHEDULE_TIME");
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in getting Schedule Time from DB", (Throwable)var6);
      }

      return scheduleTime;
   }

   public static Long getScheduleID(String scheduleName) {
      Long scheduleID = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), scheduleName, 0);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("Schedule", criteria);
         if (!dObj.isEmpty()) {
            Row row = dObj.getRow("Schedule");
            scheduleID = (Long)row.get("SCHEDULE_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return scheduleID;
   }

   public static Long getInstanceID(String scheduleName) {
      Long instanceID = null;

      try {
         Criteria criteria = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), getScheduleID(scheduleName), 0);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("Task_Input", criteria);
         if (!dObj.isEmpty()) {
            Row row = dObj.getRow("Task_Input");
            instanceID = (Long)row.get("INSTANCE_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      return instanceID;
   }
}
