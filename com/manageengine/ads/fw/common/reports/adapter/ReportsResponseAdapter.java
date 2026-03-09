package com.manageengine.ads.fw.common.reports.adapter;

import com.adventnet.persistence.DataObject;
import org.json.JSONObject;

public interface ReportsResponseAdapter {
   JSONObject getModifiedResponse(JSONObject var1, JSONObject var2) throws Exception;

   JSONObject getModifiedResponse(JSONObject var1, DataObject var2, JSONObject var3) throws Exception;
}
