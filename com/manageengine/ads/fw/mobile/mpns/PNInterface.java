package com.manageengine.ads.fw.mobile.mpns;

import org.json.JSONArray;
import org.json.JSONObject;

public interface PNInterface {
   JSONObject sendNotification(JSONArray var1, JSONObject var2, JSONObject var3) throws Exception;
}
