package com.manageengine.ads.fw.roboupdate;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.util.CalendarRowConfig;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SchedulerHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void deleteScheduleRow(Long scheduleID) {
      try {
         DataObject dob = CommonUtil.getPersistence().get("Schedule", new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleID, 0));
         if (!dob.isEmpty()) {
            dob.deleteRows("Schedule", (Criteria)null);
            CommonUtil.getPersistence().update(dob);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   public static void createCalenderRow(Long scheduleID, Properties schedulerDetails) {
      try {
         Persistence p = CommonUtil.getPersistence();
         DataObject taskInputDO = p.constructDataObject();
         CalendarRowConfig calRowConf = new CalendarRowConfig();
         String repeatFrequency = (String)schedulerDetails.get("REPEAT_FREQUENCY");
         if (repeatFrequency.equalsIgnoreCase("MONTHLY")) {
            calRowConf.setDates(new int[]{Integer.parseInt((String)schedulerDetails.get("DATE_OF_MONTH"))});
         } else if (repeatFrequency.equalsIgnoreCase("WEEKLY")) {
            calRowConf.setDaysOfWeek(new int[]{Integer.parseInt((String)schedulerDetails.get("DAY_OF_WEEK"))});
         }

         calRowConf.setScheduleType(repeatFrequency);
         calRowConf.setExecutionTime(Integer.parseInt((String)schedulerDetails.get("HOURS")), Integer.parseInt((String)schedulerDetails.get("MINUTES")), 0);
         Row r = calRowConf.toCalendarRow();
         r.set("SCHEDULE_ID", scheduleID);
         taskInputDO.addRow(r);
         p.add(taskInputDO);
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
         logger.log(Level.INFO, "Error in creating a row in calendar");
      }
   }

   public static void createScheduleRow(Long scheduleID, String scheduleName, String scheduleDescription) {
      try {
         Persistence p = CommonUtil.getPersistence();
         DataObject taskInputDO = p.constructDataObject();
         Row r = new Row("Schedule");
         r.set("SCHEDULE_ID", scheduleID);
         r.set("SCHEDULE_NAME", scheduleName);
         r.set("DESCRIPTION", scheduleDescription);
         taskInputDO.addRow(r);
         p.add(taskInputDO);
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
         logger.log(Level.INFO, "Error in creating a row in schedule");
      }
   }

   public static void createScheduledTaskRow(String scheduleName, String taskName) {
      try {
         Persistence p = CommonUtil.getPersistence();
         DataObject taskInputDO = p.constructDataObject();
         Scheduler s = (Scheduler)BeanUtil.lookup("Scheduler");
         Row taskInputRow = new Row("Task_Input");
         taskInputDO.addRow(taskInputRow);
         s.scheduleTask(scheduleName, taskName, taskInputDO);
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
         logger.log(Level.INFO, "Error in creating a row in Task_Input table");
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
}
