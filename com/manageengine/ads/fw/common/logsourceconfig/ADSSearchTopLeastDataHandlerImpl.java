package com.manageengine.ads.fw.common.logsourceconfig;

import com.manageengine.ads.fw.common.queryexecutor.QueryExecutor;
import java.util.Map;
import org.json.JSONObject;

public class ADSSearchTopLeastDataHandlerImpl implements SearchTopLeastDataHandlerAdapter {
   @Override
   public Map<String, String> getObjFieldMap(String field) {
      return null;
   }

   @Override
   public void setAggregation(QueryExecutor queryExecutor, long limit, String aggregationParam) {
      queryExecutor.setAggregation(limit, aggregationParam);
   }

   @Override
   public String getOnClickValue(JSONObject zlResponseValue, String field, Map<String, String> hostIDMap) {
      return null;
   }
}
