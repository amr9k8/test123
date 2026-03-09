package com.manageengine.ads.fw.common.scheduleexport.adapter;

import com.adventnet.persistence.DataObject;
import org.json.JSONArray;
import org.json.JSONObject;

public interface ScheduleExportModuleAdapter {
   long createSchedule(JSONObject var1) throws Exception;

   void enableOrDisableSchedules(JSONArray var1, boolean var2) throws Exception;

   void deleteSchedules(JSONArray var1) throws Exception;

   long updateSchedule(JSONObject var1) throws Exception;

   long getIdToReadAndWriteFile() throws Exception;

   void scheduleExportPostAction(long var1, String var3, DataObject var4, JSONObject var5) throws Exception;

   void deleteUserCreatedSchedules(JSONArray var1) throws Exception;

   JSONObject getExportedFiles(long var1, long var3, DataObject var5) throws Exception;

   JSONObject getScheduleDetails(long var1) throws Exception;

   void downloadExport(JSONObject var1) throws Exception;

   void removeScheduleHistoryFiles(JSONArray var1, boolean var2) throws Exception;
}
