package com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter;

import org.json.JSONArray;
import org.json.JSONObject;

public interface PerfCounterProductHandler {
   boolean checkIfScheduleAllowed(long var1);

   String[] getCategoryOrder();

   String getCategoryWidth(String var1);

   JSONObject getAlertJson(String var1);

   JSONObject getCurrentAttrGraphJSON(JSONObject var1);

   JSONObject convertTrendAttrToGraphJSON(JSONArray var1, String var2);
}
