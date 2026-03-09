package com.manageengine.ads.fw.common.search.adapters;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import org.json.JSONArray;
import org.json.JSONObject;

public interface SearchCustomizationAdapter {
   long getNumOFEntriesToBeExported() throws Exception;

   String getRowsPerPage() throws Exception;

   Long getTopNRowsRange() throws Exception;

   void formatSearchResponse(JSONArray var1, JSONObject var2) throws Exception;

   boolean isViewField(String var1) throws Exception;

   boolean showLogtype(String var1) throws Exception;

   void postProcessPredefinedFields(JSONArray var1, JSONObject var2, JSONObject var3) throws Exception;

   void sendShareSearchNotification(JSONArray var1, JSONArray var2, JSONArray var3, JSONArray var4, String var5, long var6, boolean var8) throws Exception;

   void sendDeleteSearchNotification(JSONArray var1, JSONArray var2, long var3, String var5, long var6) throws Exception;

   JSONObject translateToAlertCriteria(String var1) throws Exception;

   default Criteria getFilteredLogFormatCriteria(boolean isPredefined) throws Exception {
      return new Criteria(Column.getColumn("ADSLogTypes", "IS_PREDEFINED"), isPredefined, 0);
   }
}
