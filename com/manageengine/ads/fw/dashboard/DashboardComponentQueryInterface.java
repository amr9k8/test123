package com.manageengine.ads.fw.dashboard;

import com.adventnet.ds.query.SelectQuery;
import org.json.JSONObject;

public interface DashboardComponentQueryInterface {
   SelectQuery formQuery(JSONObject var1) throws Exception;

   JSONObject getData(JSONObject var1) throws Exception;

   void formatData(JSONObject var1, JSONObject var2);
}
