package com.manageengine.ads.fw.onpremise.scheduler.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.adventnet.taskengine.util.ScheduleUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.onpremise.scheduler.config.BaseScheduleImpl;
import com.manageengine.ads.fw.onpremise.scheduler.config.CalendarScheduleImpl;
import com.manageengine.ads.fw.onpremise.scheduler.config.PeriodicScheduleImpl;
import java.sql.Timestamp;
import java.text.DateFormatSymbols;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.joda.time.DateTime;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SchedulerUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static final String HOURS = "Hours";
   public static final String MINUTES = "Minutes";
   public static final String HOURLY = "Hourly";
   public static final String DAILY = "Daily";
   public static final String WEEKLY = "Weekly";
   public static final String MONTHLY = "Monthly";
   public static final String SECONDS = "Seconds";
   public static final String DISABLE = "0";
   public static final String ENABLE = "1";
   public static final Integer ADMIN_STATUS_ENABLE = 3;
   public static final Integer ADMIN_STATUS_DISABLE = 4;
   public static String[] minutes = new String[]{"00", "05", "10", "15", "20", "25", "30", "35", "40", "45", "50", "55"};
   public static Long[] minValues = new Long[]{0L, 5L, 10L, 15L, 20L, 25L, 30L, 35L, 40L, 45L, 50L, 55L};
   public static String[] hourMins = new String[]{"05", "10", "15", "20", "25", "30", "35", "40", "45", "50", "55"};
   public static Long[] hourMinVals = new Long[]{5L, 10L, 15L, 20L, 25L, 30L, 35L, 40L, 45L, 50L, 55L};
   public static String[] hours = new String[]{
      "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23"
   };
   public static Long[] hourValues = new Long[]{1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L, 15L, 16L, 17L, 18L, 19L, 20L, 21L, 22L, 23L};
   public static String[] time = new String[]{
      "00", "01", "02", "03", "04", "05", "06", "07", "08", "09", "10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "20", "21", "22", "23"
   };
   public static Long[] timeValues = new Long[]{0L, 1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L, 15L, 16L, 17L, 18L, 19L, 20L, 21L, 22L, 23L};
   public static String[] days = new String[]{
      "ads.common.text.sunday",
      "ads.common.text.monday",
      "ads.common.text.tuesday",
      "ads.common.text.wednesday",
      "ads.common.text.thursday",
      "ads.common.text.friday",
      "ads.common.text.saturday"
   };
   public static Integer[] dayValues = new Integer[]{1, 2, 3, 4, 5, 6, 7};
   public static String[] date = new String[]{
      "01",
      "02",
      "03",
      "04",
      "05",
      "06",
      "07",
      "08",
      "09",
      "10",
      "11",
      "12",
      "13",
      "14",
      "15",
      "16",
      "17",
      "18",
      "19",
      "20",
      "21",
      "22",
      "23",
      "24",
      "25",
      "26",
      "27",
      "28",
      "29",
      "30",
      "31"
   };
   public static Integer[] dateValues = new Integer[]{
      1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31
   };
   public static String[] frequency = new String[]{"ads.common.text.daily", "ads.common.text.weekly", "ads.common.text.monthly", "ads.common.text.hourly"};
   public static String[] frequencyValues = new String[]{"DAILY", "WEEKLY", "MONTHLY", "HOURLY"};
   public static JSONArray minsArray = new JSONArray();
   public static JSONArray hoursArray = new JSONArray();
   public static JSONArray hourMinsArray = new JSONArray();
   public static JSONArray timeArray = new JSONArray();
   public static JSONArray daysArray = new JSONArray();
   public static JSONArray dateArray = new JSONArray();
   public static JSONArray frequencyArray = new JSONArray();
   private static JSONObject localeVsSchedulerSettings = new JSONObject();
   private static Scheduler scheduler = null;

   public static JSONObject getScheduleTimePeriods() throws Exception {
      return getScheduleTimePeriods(I18NUtil.getDefaultLocale());
   }

   public static JSONObject getScheduleTimePeriods(Locale locale) throws Exception {
      String localeString = locale.toString();
      if (localeVsSchedulerSettings.has(localeString)) {
         return localeVsSchedulerSettings.getJSONObject(localeString);
      } else {
         ADSResourceBundle rb = I18N.getInstance().getBundle(locale);
         minsArray = new JSONArray();
         hoursArray = new JSONArray();
         hourMinsArray = new JSONArray();
         timeArray = new JSONArray();
         daysArray = new JSONArray();
         dateArray = new JSONArray();
         frequencyArray = new JSONArray();

         for (int i = 0; i < minutes.length; i++) {
            JSONObject obj = new JSONObject();
            obj.put("CLIENT_VALUE", minutes[i]);
            obj.put("SERVER_VALUE", minValues[i]);
            minsArray.put(obj);
         }

         for (int i = 0; i < hours.length; i++) {
            JSONObject obj = new JSONObject();
            obj.put("CLIENT_VALUE", hours[i]);
            obj.put("SERVER_VALUE", hourValues[i]);
            hoursArray.put(obj);
         }

         for (int i = 0; i < hourMins.length; i++) {
            JSONObject obj = new JSONObject();
            obj.put("CLIENT_VALUE", hourMins[i]);
            obj.put("SERVER_VALUE", hourMinVals[i]);
            hourMinsArray.put(obj);
         }

         for (int i = 0; i < time.length; i++) {
            JSONObject obj = new JSONObject();
            obj.put("CLIENT_VALUE", time[i]);
            obj.put("SERVER_VALUE", timeValues[i]);
            timeArray.put(obj);
         }

         for (int i = 0; i < days.length; i++) {
            JSONObject obj = new JSONObject();
            obj.put("CLIENT_VALUE", rb.getString(days[i]));
            obj.put("SERVER_VALUE", dayValues[i]);
            daysArray.put(obj);
         }

         for (int i = 0; i < date.length; i++) {
            JSONObject obj = new JSONObject();
            obj.put("CLIENT_VALUE", date[i]);
            obj.put("SERVER_VALUE", dateValues[i]);
            dateArray.put(obj);
         }

         for (int i = 0; i < frequency.length; i++) {
            JSONObject obj = new JSONObject();
            obj.put("CLIENT_VALUE", rb.getString(frequency[i]));
            obj.put("SERVER_VALUE", frequencyValues[i]);
            frequencyArray.put(obj);
         }

         JSONObject timePeriodValues = new JSONObject();
         timePeriodValues.put("MINUTES", minsArray);
         timePeriodValues.put("HOURS", hoursArray);
         timePeriodValues.put("HOUR_MINTUES", hourMinsArray);
         timePeriodValues.put("DAYS", daysArray);
         timePeriodValues.put("DATE", dateArray);
         timePeriodValues.put("TIME", timeArray);
         timePeriodValues.put("FREQUENCY", frequencyArray);
         localeVsSchedulerSettings.put(localeString, timePeriodValues);
         return timePeriodValues;
      }
   }

   public static void populateScheduleTables(JSONObject scheduleProps, DataObject scheduleDO) throws Exception {
      Row scheduleRow = new Row("Schedule");
      if (scheduleProps.has("SCHEDULE_ID")) {
         scheduleRow.set("SCHEDULE_ID", scheduleProps.getLong("SCHEDULE_ID"));
      }

      scheduleRow.set("SCHEDULE_NAME", ((String)scheduleProps.get("SCHEDULE_NAME")).trim());
      scheduleRow.set("DESCRIPTION", scheduleProps.get("DESCRIPTION"));
      scheduleDO.addRow(scheduleRow);
      String frequency = scheduleProps.optString("SCHEDULE_FREQUENCY", null);
      Long timeOfDay = scheduleProps.optLong("TIME_OF_DAY", 1L);
      Long minOfHour = scheduleProps.getLong("MIN_OF_HOUR");
      String unitOfTime = "Hours";
      Long startDate = null;
      if (minOfHour != null) {
         timeOfDay = timeOfDay * 60L + minOfHour;
         unitOfTime = "Minutes";
      }

      if (scheduleProps.has("START_DATE_MILLIS")) {
         startDate = scheduleProps.getLong("START_DATE_MILLIS");
      } else {
         startDate = System.currentTimeMillis() + timeOfDay * 60L * 1000L;
      }

      if (frequency.equalsIgnoreCase("Hourly")) {
         Row periodicRow = new Row("Periodic");
         periodicRow.set("SCHEDULE_ID", scheduleRow.get("SCHEDULE_ID"));
         periodicRow.set("TIME_PERIOD", timeOfDay);
         periodicRow.set("UNIT_OF_TIME", unitOfTime);
         periodicRow.set("START_DATE", new Timestamp(startDate));
         scheduleDO.addRow(periodicRow);
      } else {
         Row calendarRow = new Row("Calendar");
         calendarRow.set("SCHEDULE_ID", scheduleRow.get("SCHEDULE_ID"));
         calendarRow.set("TIME_OF_DAY", timeOfDay);
         calendarRow.set("UNIT_OF_TIME", unitOfTime);
         if (frequency.equalsIgnoreCase("Daily")) {
            calendarRow.set("REPEAT_FREQUENCY", "Daily");
         } else if (frequency.equalsIgnoreCase("Weekly")) {
            calendarRow.set("REPEAT_FREQUENCY", "Weekly");
            calendarRow.set("DAY_OF_WEEK", scheduleProps.getInt("DAY_OF_WEEK"));
         } else if (frequency.equalsIgnoreCase("Monthly")) {
            calendarRow.set("REPEAT_FREQUENCY", "Monthly");
            calendarRow.set("DATE_OF_MONTH", scheduleProps.getInt("DATE_OF_MONTH"));
         }

         scheduleDO.addRow(calendarRow);
      }

      String taskName = scheduleProps.optString("TASK_NAME", null);
      Long taskId = getTaskId(taskName);
      Row taskInputRow = new Row("Task_Input");
      taskInputRow.set("SCHEDULE_ID", scheduleRow.get("SCHEDULE_ID"));
      taskInputRow.set("TASK_ID", taskId);
      Long time = ScheduleUtil.calculateNextScheduleTime(scheduleDO, -1L, false);
      taskInputRow.set("SCHEDULE_TIME", new Timestamp(time));
      scheduleDO.addRow(taskInputRow);
      Row taskRow = new Row("Scheduled_Task");
      taskRow.set("SCHEDULE_ID", scheduleRow.get("SCHEDULE_ID"));
      taskRow.set("AUDIT_FLAG", true);
      taskRow.set("TASK_ID", taskId);
      taskRow.set("TRANSACTION_TIME", -1);
      taskRow.set("SKIP_MISSED_SCHEDULE", true);
      scheduleDO.addRow(taskRow);
   }

   public static void getScheduleTableDetails(Long scheduleId, DataObject dObj, JSONObject scheduleDetails) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      Criteria scheduledTaskCrit = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
      Row scheduledTaskRow = dObj.getRow("Scheduled_Task", scheduledTaskCrit);
      scheduleDetails.put("ENABLED_STATUS", (Integer)scheduledTaskRow.get("ADMIN_STATUS") == 3);
      String scheduleTime = null;
      String frequency = "Hourly";
      String[] daysOfWeek = new DateFormatSymbols().getWeekdays();
      Criteria periodicCrit = new Criteria(Column.getColumn("Periodic", "SCHEDULE_ID"), scheduleId, 0);
      Row periodicRow = dObj.getRow("Periodic", periodicCrit);
      if (periodicRow != null) {
         Long time = (Long)periodicRow.get("TIME_PERIOD");
         Long timeOfDay = 0L;
         Long minOfHour = 0L;
         String unit = (String)periodicRow.get("UNIT_OF_TIME");
         if (unit.equalsIgnoreCase("seconds")) {
            timeOfDay = time / 60L / 60L;
            minOfHour = time / 60L % 60L;
         } else if (unit.equalsIgnoreCase("minutes")) {
            timeOfDay = time / 60L;
            minOfHour = time % 60L;
         } else {
            timeOfDay = time;
         }

         scheduleTime = rb.handleGetObject("ads.sch_rep.sch_time.every_hour", new String[]{"" + timeOfDay, "" + minOfHour});
         scheduleDetails.put("TIME_OF_DAY", timeOfDay);
         scheduleDetails.put("MIN_OF_HOUR", minOfHour);
      } else {
         Criteria calendarCrit = new Criteria(Column.getColumn("Calendar", "SCHEDULE_ID"), scheduleId, 0);
         Row calendarRow = dObj.getRow("Calendar", calendarCrit);
         frequency = (String)calendarRow.get("REPEAT_FREQUENCY");
         Long timeOfDay = (Long)calendarRow.get("TIME_OF_DAY");
         String unitOfTime = (String)calendarRow.get("UNIT_OF_TIME");
         if ("Minutes".equalsIgnoreCase(unitOfTime)) {
            scheduleDetails.put("TIME_OF_DAY", timeOfDay / 60L);
            scheduleDetails.put("MIN_OF_HOUR", timeOfDay % 60L);
         } else if ("Seconds".equalsIgnoreCase(unitOfTime)) {
            timeOfDay = timeOfDay / 60L;
            scheduleDetails.put("TIME_OF_DAY", timeOfDay / 60L);
            scheduleDetails.put("MIN_OF_HOUR", timeOfDay % 60L);
         } else {
            scheduleDetails.put("TIME_OF_DAY", timeOfDay);
            timeOfDay = timeOfDay * 60L;
         }

         if (frequency.equalsIgnoreCase("Daily")) {
            scheduleTime = rb.handleGetObject("ads.sch_rep.sch_time.everyday_at", new String[]{TimeUtil.getHour(timeOfDay)});
         } else if (frequency.equalsIgnoreCase("Weekly")) {
            int dayOfWeek = (Integer)calendarRow.get("DAY_OF_WEEK");
            scheduleTime = rb.handleGetObject("ads.admin.sch_rep.sch_time.everyday_of_week", new String[]{daysOfWeek[dayOfWeek], TimeUtil.getHour(timeOfDay)});
            scheduleDetails.put("DAY_OF_WEEK", dayOfWeek);
         } else if (frequency.equalsIgnoreCase("Monthly")) {
            String dateOfMonth = Integer.toString((Integer)calendarRow.get("DATE_OF_MONTH"));
            scheduleTime = rb.handleGetObject("ads.admin.sch_rep.sch_time.everyday_of_month", new String[]{dateOfMonth, TimeUtil.getHour(timeOfDay)});
            scheduleDetails.put("DATE_OF_MONTH", dateOfMonth);
         }
      }

      scheduleDetails.put("SCHEDULE_TIME", scheduleTime);
      scheduleDetails.put("SCHEDULE_FREQUENCY", frequency.toUpperCase());
   }

   public static void deleteScheduler(Long scheduleId) throws Exception {
      Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 0);
      DataObject o = CommonUtil.getPersistence().get("Schedule", crit);
      if (!o.isEmpty()) {
         CommonUtil.getPersistence().delete(crit);
      }
   }

   public static void changeStatus(Long schedulerId, String status) throws Exception {
      Criteria c = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), schedulerId, 0);
      DataObject dO = CommonUtil.getPersistence().get("Scheduled_Task", c);
      Iterator iter = dO.getRows("Scheduled_Task");

      while (iter.hasNext()) {
         Row r = (Row)iter.next();
         r.set("ADMIN_STATUS", status.equals("0") ? ADMIN_STATUS_DISABLE : ADMIN_STATUS_ENABLE);
         dO.updateRow(r);
      }

      CommonUtil.getPersistence().update(dO);
   }

   public static Long getTaskId(String taskName) throws Exception {
      Criteria crit = new Criteria(Column.getColumn("TaskEngine_Task", "TASK_NAME"), taskName, 0);
      DataObject dO = CommonUtil.getPersistence().get("TaskEngine_Task", crit);
      if (!dO.isEmpty()) {
         Row r = dO.getFirstRow("TaskEngine_Task");
         return (Long)r.get("TASK_ID");
      } else {
         return null;
      }
   }

   public static void setTaskInputAdminStatus(String schedulerName, int status) {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("Schedule");
         tableList.add("Scheduled_Task");
         tableList.add("Task_Input");
         Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0, false);
         DataObject tasks = CommonUtil.getPersistence().get(tableList, c);
         if (!tasks.isEmpty() && tasks.size("Task_Input") == 1) {
            Row r = tasks.getRow("Task_Input");
            r.set("ADMIN_STATUS", status);
            tasks.updateRow(r);
            CommonUtil.getPersistence().update(tasks);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static int getTaskInputAdminStatus(String schedulerName) {
      int status = -1;

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("Schedule");
         tableList.add("Scheduled_Task");
         tableList.add("Task_Input");
         Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0, false);
         DataObject tasks = CommonUtil.getPersistence().get(tableList, c);
         if (!tasks.isEmpty() && tasks.size("Task_Input") == 1) {
            Row r = tasks.getRow("Task_Input");
            status = (Integer)r.get("ADMIN_STATUS");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return status;
   }

   public static void startScheduleNow(Long instanceID) {
      try {
         getScheduler().preponeTask(instanceID);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static void deleteSchedule(JSONArray scheduleIDs) {
      for (int i = 0; i < scheduleIDs.length(); i++) {
         try {
            Long schedule = scheduleIDs.getLong(i);
            DataObject dobj = PersistenceUtil.getSchedule(schedule);
            Criteria criteria = new Criteria(Column.getColumn("TaskEngine_Task", "TASK_NAME"), dobj.getFirstValue("Schedule", "SCHEDULE_NAME"), 0);
            getScheduler().removeSchedule(schedule);
            DataAccess.delete("TaskEngine_Task", criteria);
         } catch (Exception var5) {
            var5.printStackTrace();
         }
      }
   }

   public static void enableDisableSchedule(JSONArray scheduleIds, Boolean status) throws BaseStatusCode {
      try {
         Criteria criteria = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), JSONUtil.toLongArray(scheduleIds), 8);
         DataObject dObj = CommonUtil.getPersistence().get("Task_Input", criteria);
         Iterator iterator = dObj.getRows("Task_Input");
         Scheduler dbScheduler = getScheduler();

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            dbScheduler.setTaskInputAdminStatus((Long)row.get("INSTANCE_ID"), status ? 3 : 4);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7432);
      }
   }

   public static PeriodicScheduleImpl getPeriodicSchedule(Integer frequency, JSONObject request) throws JSONException, BaseStatusCode {
      JSONObject time = request.getJSONObject("TIME");
      PeriodicScheduleImpl periodicSchedule = new PeriodicScheduleImpl(
         request.optString("SCHEDULE_NAME"), getScheduleClass(request.optString("SCHEDULE_CLASS", null))
      );
      if (SchedulerUtil.Frequency.getFrequency(frequency) == SchedulerUtil.Frequency.ONCE) {
         Date date = new Date(time.getLong("SCHEDULE_AT"));
         periodicSchedule.setTimePeriod(100L);
         periodicSchedule.setUnitsOfTime(BaseScheduleImpl.UnitofTime.SECONDS);
         periodicSchedule.setInitialScheduleTime(date);
         periodicSchedule.setStartDate(date);
         periodicSchedule.setEndDate(date);
      } else {
         DateTime date = new DateTime(new Date());
         if (SchedulerUtil.Frequency.getFrequency(frequency) == SchedulerUtil.Frequency.EVERY) {
            periodicSchedule.setTimePeriod(time.getLong("EVERY_MINUTES"));
            periodicSchedule.setUnitsOfTime(BaseScheduleImpl.UnitofTime.MINUTES);
         } else {
            if (SchedulerUtil.Frequency.getFrequency(frequency) == SchedulerUtil.Frequency.HOURLY) {
               periodicSchedule.setTimePeriod(1L);
            } else {
               periodicSchedule.setTimePeriod(24L);
               date = date.withHourOfDay(time.getInt("HOURS"));
            }

            date = date.withMinuteOfHour(time.getInt("MINUTES"));
            date = date.withSecondOfMinute(0).withMillisOfSecond(0);
            periodicSchedule.setUnitsOfTime(BaseScheduleImpl.UnitofTime.HOURS);
         }

         periodicSchedule.setInitialScheduleTime(date.toDate());
         periodicSchedule.setStartDate(date.toDate());
      }

      periodicSchedule.setSkipMissedSchedule(true);
      return periodicSchedule;
   }

   public static CalendarScheduleImpl getCalendarSchedule(Integer frequency, JSONObject request) throws JSONException, BaseStatusCode {
      JSONObject time = request.getJSONObject("TIME");
      CalendarScheduleImpl calendarSchedule = new CalendarScheduleImpl(
         request.optString("SCHEDULE_NAME"), getScheduleClass(request.optString("SCHEDULE_CLASS", null))
      );
      if (SchedulerUtil.Frequency.getFrequency(frequency) == SchedulerUtil.Frequency.WEEKLY) {
         calendarSchedule.setRepeatFrequency(CalendarScheduleImpl.RepeatFrequency.WEEKLY);
         calendarSchedule.setDayOfWeek(time.getInt("DAY_OF_WEEK"));
      } else {
         calendarSchedule.setRepeatFrequency(CalendarScheduleImpl.RepeatFrequency.MONTHLY);
         calendarSchedule.setDateOfMonth(time.getInt("DATE_OF_MONTH"));
      }

      Long secondsOfDay = time.getInt("HOURS") * 3600L + time.getInt("MINUTES") * 60L;
      calendarSchedule.setTimeOfDay(secondsOfDay);
      calendarSchedule.setUnitsOfTime(BaseScheduleImpl.UnitofTime.SECONDS);
      calendarSchedule.setSkipMissedSchedule(true);
      return calendarSchedule;
   }

   private static String getScheduleClass(String className) throws BaseStatusCode {
      try {
         Class.forName(className);
         return className;
      } catch (ClassNotFoundException var2) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static Scheduler getScheduler() {
      if (scheduler == null) {
         try {
            scheduler = (Scheduler)BeanUtil.lookup("Scheduler");
         } catch (Exception var1) {
            var1.printStackTrace();
         }
      }

      return scheduler;
   }

   public static void updateScheduleTime(Criteria criteria, Long time) {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("Schedule");
         tableList.add("Scheduled_Task");
         tableList.add("Task_Input");
         DataObject tasks = CommonUtil.getPersistence().get(tableList, criteria);
         logger.log(Level.INFO, tasks.getRow("Schedule").get("SCHEDULE_NAME") + " Scheduler dataObject " + tasks);
         if (!tasks.isEmpty() && tasks.size("Task_Input") == 1) {
            Row r = tasks.getRow("Task_Input");
            Timestamp timeInTable = (Timestamp)r.get("SCHEDULE_TIME");
            Timestamp t = new Timestamp(time);
            boolean timeToBeUpdated = timeInTable == null || t.before(timeInTable);
            logger.log(Level.INFO, "Time to be updated " + t + "\n Time from table : " + timeInTable + " \n Is time to be updated earlier : " + timeToBeUpdated);
            if (timeToBeUpdated) {
               logger.log(Level.INFO, "Updating " + t + " to " + "SCHEDULE_TIME");
               r.set("SCHEDULE_TIME", t);
               tasks.updateRow(r);
               CommonUtil.getPersistence().update(tasks);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void updateScheduleTime(String schedulerName, Long time) {
      Criteria criteria = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0, false);
      updateScheduleTime(criteria, time);
   }

   public static void updateScheduleTime(long scheduleID, Long time) {
      Criteria criteria = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleID, 0);
      updateScheduleTime(criteria, time);
   }

   public static Long getScheduleID(String scheduleName) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("Schedule"));
      selectQuery.addSelectColumn(Column.getColumn("Schedule", "*"));
      selectQuery.setCriteria(new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), scheduleName, 0));
      DataObject scheduleDO = DataAccess.get(selectQuery);
      return !scheduleDO.isEmpty() ? (Long)scheduleDO.getFirstRow("Schedule").get("SCHEDULE_ID") : null;
   }

   public static enum Frequency {
      ONCE(0),
      HOURLY(1),
      DAILY(2),
      WEEKLY(3),
      MONTHLY(4),
      EVERY(5);

      private int value;

      private Frequency(int value) {
         this.value = value;
      }

      public static SchedulerUtil.Frequency getFrequency(int freqValue) {
         switch (freqValue) {
            case 0:
               return ONCE;
            case 1:
               return HOURLY;
            case 2:
               return DAILY;
            case 3:
               return WEEKLY;
            case 4:
               return MONTHLY;
            case 5:
               return EVERY;
            default:
               return null;
         }
      }

      public int getValue() {
         return this.value;
      }

      public boolean isPeriodic() {
         return this.value < 3 || this.value == 5;
      }
   }
}
