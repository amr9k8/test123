package com.manageengine.ads.fw.onpremise.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.scheduler.SchedulerAdapter;
import com.manageengine.ads.fw.onpremise.scheduler.config.BaseScheduleImpl;
import com.manageengine.ads.fw.onpremise.scheduler.config.CalendarScheduleImpl;
import com.manageengine.ads.fw.onpremise.scheduler.config.PeriodicScheduleImpl;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class OnPremSchedulerImpl implements SchedulerAdapter {
   private JSONObject getPeriodicRepetition(JSONObject params, HashMap<String, String> defaultInputs) throws Exception {
      JSONObject result = new JSONObject();
      JSONObject time = params.getJSONObject("TIME");
      time.put("EVERY_MINUTES", time.opt("MINUTES"));
      PeriodicScheduleImpl periodicScheduleImpl = SchedulerUtil.getPeriodicSchedule(params.getInt("FREQUENCY"), params);
      if (params.has("END_DATE")) {
         periodicScheduleImpl.setEndDate((Date)params.get("END_DATE"));
      }

      if (params.has("START_DATE")) {
         periodicScheduleImpl.setStartDate((Date)params.get("START_DATE"));
      }

      if (params.has("TIME_PERIOD")) {
         periodicScheduleImpl.setTimePeriod(params.getLong("TIME_PERIOD"));
      }

      if (params.has("EXECUTE_IMMEDIATELY")) {
         periodicScheduleImpl.setExecuteImediately(params.getBoolean("EXECUTE_IMMEDIATELY"));
      }

      if (params.has("INITIAL_SCHEDULE_TIME")) {
         periodicScheduleImpl.setInitialScheduleTime((Date)params.get("INITIAL_SCHEDULE_TIME"));
      }

      if (params.has("SKIP_MISSED_SCHEDULE")) {
         periodicScheduleImpl.setSkipMissedSchedule(params.getBoolean("SKIP_MISSED_SCHEDULE"));
      }

      if (params.has("UNITS_OF_TIME")) {
         periodicScheduleImpl.setUnitsOfTime((BaseScheduleImpl.UnitofTime)params.get("UNITS_OF_TIME"));
      }

      if (params.has("DEPENDENT_DO")) {
         periodicScheduleImpl.addDependentDO((DataObject)params.get("DEPENDENT_DO"));
      }

      periodicScheduleImpl.createSchedule();
      if (defaultInputs != null) {
         periodicScheduleImpl.setDefaultTaskInput(defaultInputs);
      }

      result.put("ConfigRow", periodicScheduleImpl.getConfigRow());
      result.put("EndDate", periodicScheduleImpl.getEndDate());
      result.put("StartDate", periodicScheduleImpl.getStartDate());
      result.put("TimePeriod", periodicScheduleImpl.getTimePeriod());
      result.put("ScheduledDataObject", periodicScheduleImpl.getDataObject());
      result.put("InitialScheduleTime", periodicScheduleImpl.getInitialScheduleTime());
      result.put("ScheduleExecutor", periodicScheduleImpl.getScheduleExecutor());
      result.put("ScheduleId", periodicScheduleImpl.getScheduleId());
      result.put("UnitsOfTime", periodicScheduleImpl.getUnitsOfTime());
      result.put("JobCreated", true);
      return result;
   }

   @Override
   public JSONObject addPeriodicRepetitiveSchedule(JSONObject params, HashMap<String, String> defaultInputs) throws Exception {
      return this.getPeriodicRepetition(params, defaultInputs);
   }

   @Override
   public JSONObject forceAddOneTimeSchedule(JSONObject params, HashMap<String, String> defaultInputs) throws Exception {
      return this.getPeriodicRepetition(params, defaultInputs);
   }

   @Override
   public JSONObject addOneTimeSchedule(JSONObject params, HashMap<String, String> defaultInputs, boolean forceAdd) throws Exception {
      return this.getPeriodicRepetition(params, defaultInputs);
   }

   @Override
   public JSONObject addCalenderRepetitiveSchedule(JSONObject params, HashMap<String, String> defaultInputs) throws Exception {
      JSONObject result = new JSONObject();
      CalendarScheduleImpl calendarScheduleImpl = SchedulerUtil.getCalendarSchedule(params.getInt("FREQUENCY"), params);
      if (defaultInputs != null) {
         calendarScheduleImpl.setDefaultTaskInput(defaultInputs);
      }

      if (params.has("EXECUTE_IMMEDIATELY")) {
         calendarScheduleImpl.setExecuteImediately(params.getBoolean("EXECUTE_IMMEDIATELY"));
      }

      if (params.has("INITIAL_SCHEDULE_TIME")) {
         calendarScheduleImpl.setInitialScheduleTime((Date)params.get("INITIAL_SCHEDULE_TIME"));
      }

      if (params.has("SKIP_MISSED_SCHEDULE")) {
         calendarScheduleImpl.setSkipMissedSchedule(params.getBoolean("SKIP_MISSED_SCHEDULE"));
      }

      if (params.has("UNITS_OF_TIME")) {
         calendarScheduleImpl.setUnitsOfTime((BaseScheduleImpl.UnitofTime)params.get("UNITS_OF_TIME"));
      }

      if (params.has("DEPENDENT_DO")) {
         calendarScheduleImpl.addDependentDO((DataObject)params.get("DEPENDENT_DO"));
      }

      calendarScheduleImpl.createSchedule();
      result.put("ConfigRow", calendarScheduleImpl.getConfigRow());
      result.put("ScheduledDataObject", calendarScheduleImpl.getDataObject());
      result.put("InitialScheduleTime", calendarScheduleImpl.getInitialScheduleTime());
      result.put("ScheduleExecutor", calendarScheduleImpl.getScheduleExecutor());
      result.put("ScheduleId", calendarScheduleImpl.getScheduleId());
      result.put("UnitsOfTime", calendarScheduleImpl.getUnitsOfTime());
      result.put("JobCreated", true);
      return result;
   }

   @Override
   public JSONObject addOneTimeSchedule(JSONObject params, HashMap<String, String> defaultInputs) throws Exception {
      return this.getPeriodicRepetition(params, defaultInputs);
   }

   @Override
   public void deleteSchedule(JSONArray scheduleIds) {
      SchedulerUtil.deleteSchedule(scheduleIds);
   }

   @Override
   public JSONArray enableOrDisableSchedule(JSONArray scheduleIds, Boolean status) throws Exception {
      SchedulerUtil.enableDisableSchedule(scheduleIds, status);
      return null;
   }

   @Override
   public void preProcessJob(Row taskEngineJobRow, HashMap<String, String> defaultInputs) throws Exception {
   }

   @Override
   public void bulkAddOneTimeJobs(List<JSONObject> scheduleInputs, String threadPool) throws Exception {
   }

   @Override
   public JSONArray bulkAddOneTimeJobs(List<JSONObject> scheduleInputs, List<HashMap<String, String>> defaultInputs, String threadPool) throws Exception {
      JSONArray results = new JSONArray();

      for (int i = 0; i < scheduleInputs.size(); i++) {
         JSONObject result = this.getPeriodicRepetition(scheduleInputs.get(i), defaultInputs.get(i));
         results.put(result);
      }

      return results;
   }

   @Override
   public void updatePeriodicRepetitiveSchedule(Long scheduleId, JSONObject params) throws Exception {
      this.updatePeriodicRepetitiveSchedule(new Criteria(new Column("Schedule", "SCHEDULE_ID"), scheduleId, 0), params);
   }

   @Override
   public void updatePeriodicRepetitiveSchedule(Long[] scheduleIds, JSONObject params) throws Exception {
      this.updatePeriodicRepetitiveSchedule(new Criteria(new Column("Schedule", "SCHEDULE_ID"), scheduleIds, 8), params);
   }

   @Override
   public void updateCalenderRepetitiveSchedule(Long scheduleId, JSONObject params) throws Exception {
      Persistence persistence = DBHandler.getPersistenceObject();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("Schedule"));
      selectQuery.addSelectColumn(new Column("Schedule", "*"));
      selectQuery.addJoin(new Join("Schedule", "Calendar", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
      selectQuery.addSelectColumn(new Column("Calendar", "*"));
      selectQuery.setCriteria(new Criteria(new Column("Schedule", "SCHEDULE_ID"), scheduleId, 0));
      DataObject dataObject = persistence.get(selectQuery);
      Row calendarRow = dataObject.getRow("Calendar");
      JSONObject time = params.getJSONObject("TIME");
      int minutes = time.optInt("MINUTES");
      int hour = time.optInt("HOUR");
      int frequency = params.getInt("FREQUENCY");
      calendarRow.set("DATE_OF_MONTH", -1);
      calendarRow.set("DAY_OF_WEEK", -1);
      if (SchedulerUtil.Frequency.getFrequency(frequency) == SchedulerUtil.Frequency.DAILY) {
         calendarRow.set("REPEAT_FREQUENCY", CalendarScheduleImpl.RepeatFrequency.DAILY);
      } else if (SchedulerUtil.Frequency.getFrequency(frequency) == SchedulerUtil.Frequency.WEEKLY) {
         calendarRow.set("REPEAT_FREQUENCY", CalendarScheduleImpl.RepeatFrequency.WEEKLY);
         calendarRow.set("DAY_OF_WEEK", time.getInt("DAY_OF_WEEK"));
      } else {
         calendarRow.set("REPEAT_FREQUENCY", CalendarScheduleImpl.RepeatFrequency.MONTHLY);
         calendarRow.set("DATE_OF_MONTH", time.getInt("DATE_OF_MONTH"));
      }

      calendarRow.set("TIME_OF_DAY", hour * 3600L + minutes * 60L);
      dataObject.updateRow(calendarRow);
      SchedulerUtil.getScheduler().updateSchedule(dataObject);
   }

   private void updatePeriodicRepetitiveSchedule(Criteria criteria, JSONObject params) throws Exception {
      Persistence persistence = DBHandler.getPersistenceObject();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("Schedule"));
      selectQuery.addSelectColumn(new Column("Schedule", "*"));
      selectQuery.addJoin(new Join("Schedule", "Periodic", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
      selectQuery.addSelectColumn(new Column("Periodic", "*"));
      selectQuery.setCriteria(criteria);
      DataObject dataObject = persistence.get(selectQuery);
      Row periodicRow = dataObject.getRow("Periodic");
      JSONObject time = params.getJSONObject("TIME");
      long minutes = time.optLong("MINUTES");
      long hour = time.optLong("HOUR");
      if (minutes == 0L) {
         periodicRow.set("TIME_PERIOD", hour);
         periodicRow.set("UNIT_OF_TIME", "Hours");
      } else {
         periodicRow.set("TIME_PERIOD", hour * 60L + minutes);
         periodicRow.set("UNIT_OF_TIME", "Minutes");
      }

      dataObject.updateRow(periodicRow);
      SchedulerUtil.getScheduler().updateSchedule(dataObject);
   }

   @Override
   public void updateOneTimeJob(Long scheduleId, JSONObject params) throws Exception {
      this.updatePeriodicRepetitiveSchedule(new Criteria(new Column("Schedule", "SCHEDULE_ID"), scheduleId, 8), params);
   }

   @Override
   public Long getNextScheduleTime(Long jobId) throws Exception {
      return null;
   }

   @Override
   public JSONArray bulkAddPeriodicRepetitiveSchedule(List<JSONObject> params, List<HashMap<String, String>> defaultInputs, String threadPool) throws Exception {
      JSONArray results = new JSONArray();

      for (int i = 0; i < params.size(); i++) {
         JSONObject result = this.getPeriodicRepetition(params.get(i), defaultInputs.get(i));
         results.put(result);
      }

      return results;
   }

   @Override
   public JSONArray bulkAddCalendarRepetitiveSchedule(List<JSONObject> params, List<HashMap<String, String>> defaultInputs, String threadPool) throws Exception {
      JSONArray results = new JSONArray();

      for (int i = 0; i < params.size(); i++) {
         JSONObject result = this.addCalenderRepetitiveSchedule(params.get(i), defaultInputs.get(i));
         results.put(result);
      }

      return results;
   }
}
