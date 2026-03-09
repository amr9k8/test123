package com.manageengine.ads.fw.common.export.itext;

import org.json.JSONArray;
import org.json.JSONObject;

public interface ExportDataList {
   JSONObject getExportParams();

   void setExportParams(JSONObject var1);

   boolean isDataFillCompleted();

   void setDataFillCompleted();

   long getTotalCount();

   void setTotalCount(long var1);

   JSONArray getNextList() throws Exception;
}
