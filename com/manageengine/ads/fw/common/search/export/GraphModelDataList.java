package com.manageengine.ads.fw.common.search.export;

import com.manageengine.ads.fw.common.export.itext.DefaultExportDataList;
import com.manageengine.ads.fw.common.search.SearchHandler;
import com.manageengine.ads.fw.common.search.SearchRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class GraphModelDataList extends DefaultExportDataList {
   public GraphModelDataList(JSONObject exportDetails) {
      this.setExportParams(exportDetails);
   }

   @Override
   public JSONArray getNextList() throws Exception {
      JSONArray list = new JSONArray();
      SearchRequest searchRequest = new SearchRequest(this.getExportParams(), null, 2);
      SearchHandler searchHandler = new SearchHandler();
      JSONObject result = searchHandler.handle(searchRequest, true);
      if (result.has("IMAGE")) {
         list.put(result.get("IMAGE"));
      }

      this.setDataFillCompleted();
      return list;
   }
}
