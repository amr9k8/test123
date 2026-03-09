package com.manageengine.ads.fw.common.logsourceconfig;

import com.manageengine.ads.fw.common.queryexecutor.QueryExecutor;
import java.util.Map;
import org.json.JSONObject;

public interface SearchTopLeastDataHandlerAdapter {
   Map<String, String> getObjFieldMap(String var1);

   void setAggregation(QueryExecutor var1, long var2, String var4);

   String getOnClickValue(JSONObject var1, String var2, Map<String, String> var3);
}
