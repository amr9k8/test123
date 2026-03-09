package com.manageengine.ads.fw.common.search.adapters;

import org.json.JSONObject;

public interface LogSearchInitialDataAdapter {
   JSONObject getCustomComponentData(String var1) throws Exception;

   void customiseInitialData(JSONObject var1) throws Exception;
}
