package com.manageengine.ads.fw.common.search.adapters;

import com.manageengine.ads.fw.common.search.SearchRequest;
import java.util.List;
import java.util.Map;
import org.json.JSONObject;

public interface LogSearchFormattingAdapter {
   void modifyLogField(JSONObject var1, SearchRequest var2, Map var3, JSONObject var4, Boolean var5) throws Exception;

   void postProcessResponseResult(SearchRequest var1, List<Object> var2);
}
