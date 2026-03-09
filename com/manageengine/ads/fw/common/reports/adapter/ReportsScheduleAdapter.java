package com.manageengine.ads.fw.common.reports.adapter;

import com.adventnet.persistence.DataAccessException;
import org.json.JSONException;
import org.json.JSONObject;

public interface ReportsScheduleAdapter {
   void saveGroupElementsMapping(Long var1, JSONObject var2) throws JSONException, DataAccessException;

   void saveReportsMapping(Long var1, JSONObject var2, Long var3) throws JSONException, DataAccessException;

   JSONObject getGroupElementsMapping(Long var1) throws DataAccessException, JSONException;

   JSONObject getScheduleAdditionalCriteria(Long var1) throws DataAccessException, JSONException;

   void postProcessExport(JSONObject var1) throws Exception;

   JSONObject getTimeRangeFilters(Long var1) throws Exception;

   JSONObject getGroupElementData() throws Exception;
}
