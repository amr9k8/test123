package com.manageengine.ads.fw.common.search.adapters;

import com.manageengine.ads.fw.common.search.SearchRequest;
import org.json.JSONObject;

public interface LogSearchDataRetrievalAdapter {
   JSONObject getClientData(SearchRequest var1) throws Exception;

   JSONObject getExportData(SearchRequest var1) throws Exception;
}
