package com.manageengine.ads.fw.common.search.export;

import com.manageengine.ads.fw.common.export.itext.DefaultExportDataList;
import com.manageengine.ads.fw.common.search.SearchHandler;
import com.manageengine.ads.fw.common.search.SearchRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class TopAndLeastModelDataList extends DefaultExportDataList {
   private boolean isTopData;

   public TopAndLeastModelDataList(JSONObject exportDetails, boolean isTopData) {
      this.setExportParams(exportDetails);
      this.isTopData = isTopData;
   }

   @Override
   public JSONArray getNextList() throws Exception {
      JSONArray array = new JSONArray();
      this.getExportParams().put("IS_TOP_DATA", this.isTopData);
      SearchRequest searchRequest = new SearchRequest(this.getExportParams(), null, 3);
      SearchHandler searchHandler = new SearchHandler();
      JSONObject result = searchHandler.handle(searchRequest, true);
      JSONObject data = this.isTopData ? result.optJSONObject("TOPDATA") : result.optJSONObject("LEASTDATA");
      if (data.has("ROWS")) {
         array = data.getJSONArray("ROWS");
         this.setTotalCount(array.length());
      }

      this.setDataFillCompleted();
      return array;
   }
}
