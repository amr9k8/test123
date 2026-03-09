package com.manageengine.ads.fw.common.scheduler;

import com.adventnet.persistence.Row;
import java.util.HashMap;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public interface SchedulerAdapter {
   JSONObject addPeriodicRepetitiveSchedule(JSONObject var1, HashMap<String, String> var2) throws Exception;

   JSONObject addCalenderRepetitiveSchedule(JSONObject var1, HashMap<String, String> var2) throws Exception;

   JSONObject addOneTimeSchedule(JSONObject var1, HashMap<String, String> var2) throws Exception;

   JSONObject addOneTimeSchedule(JSONObject var1, HashMap<String, String> var2, boolean var3) throws Exception;

   JSONObject forceAddOneTimeSchedule(JSONObject var1, HashMap<String, String> var2) throws Exception;

   void updatePeriodicRepetitiveSchedule(Long var1, JSONObject var2) throws Exception;

   void updatePeriodicRepetitiveSchedule(Long[] var1, JSONObject var2) throws Exception;

   void updateCalenderRepetitiveSchedule(Long var1, JSONObject var2) throws Exception;

   void deleteSchedule(JSONArray var1) throws Exception;

   JSONArray enableOrDisableSchedule(JSONArray var1, Boolean var2) throws Exception;

   void preProcessJob(Row var1, HashMap<String, String> var2) throws Exception;

   void bulkAddOneTimeJobs(List<JSONObject> var1, String var2) throws Exception;

   JSONArray bulkAddOneTimeJobs(List<JSONObject> var1, List<HashMap<String, String>> var2, String var3) throws Exception;

   void updateOneTimeJob(Long var1, JSONObject var2) throws Exception;

   JSONArray bulkAddPeriodicRepetitiveSchedule(List<JSONObject> var1, List<HashMap<String, String>> var2, String var3) throws Exception;

   JSONArray bulkAddCalendarRepetitiveSchedule(List<JSONObject> var1, List<HashMap<String, String>> var2, String var3) throws Exception;

   Long getNextScheduleTime(Long var1) throws Exception;
}
