package com.manageengine.ads.fw.common.export.itext;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import org.json.JSONObject;

public abstract class DefaultExportDataList implements ExportDataList {
   private boolean isFilled = false;
   private JSONObject exportParams = new JSONObject();
   private long totalCount = 0L;
   protected boolean isTotalCountPresent;
   protected long startFrom = 1L;
   protected static final int FETCH_LIMIT = Integer.parseInt(ObjectFactory.getServiceProperty("ads.export.max_fetch_limit", "5000"));
   protected static final long MAX_ENTRIES = Long.parseLong(ObjectFactory.getServiceProperty("ads.export.max_entries_limit", "100000"));

   public DefaultExportDataList() {
   }

   public DefaultExportDataList(JSONObject exportDetails) throws Exception {
      this(1, exportDetails);
   }

   public DefaultExportDataList(int id, JSONObject exportDetails) throws Exception {
      this.setExportParams(exportDetails);
      if (exportDetails.has("FETCH_DETAILS")) {
         JSONObject fetchDetails = new JSONObject(exportDetails.getString("FETCH_DETAILS")).optJSONObject(String.valueOf(id));
         if (fetchDetails != null) {
            this.startFrom = fetchDetails.optLong("fetchedCount");
            this.setTotalCount(fetchDetails.optLong("totalCount"));
            this.isTotalCountPresent = true;
         }
      }
   }

   @Override
   public long getTotalCount() {
      return this.totalCount;
   }

   @Override
   public void setTotalCount(long totalCount) {
      this.totalCount = totalCount;
   }

   @Override
   public JSONObject getExportParams() {
      return this.exportParams;
   }

   @Override
   public void setExportParams(JSONObject exportParams) {
      this.exportParams = exportParams;
   }

   @Override
   public boolean isDataFillCompleted() {
      return this.isFilled;
   }

   @Override
   public void setDataFillCompleted() {
      this.isFilled = true;
   }
}
