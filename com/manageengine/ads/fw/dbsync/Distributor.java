package com.manageengine.ads.fw.dbsync;

import org.json.JSONArray;
import org.json.JSONObject;

public interface Distributor {
   JSONArray fetchEvents(Long var1, String var2);

   JSONArray fetchEvents(Long var1, String var2, int var3);

   JSONObject checkAndDistribute(Long var1, JSONObject var2);
}
