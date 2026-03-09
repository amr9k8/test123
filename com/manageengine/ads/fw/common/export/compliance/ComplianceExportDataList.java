package com.manageengine.ads.fw.common.export.compliance;

import com.manageengine.ads.fw.common.export.itext.ExportDataList;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceExportDataList implements ExportDataList {
   JSONArray dataList = null;
   boolean isDatafillComplete = false;

   public ComplianceExportDataList(JSONArray dataList) {
      this.dataList = dataList;
   }

   @Override
   public JSONObject getExportParams() {
      return null;
   }

   @Override
   public void setExportParams(JSONObject exportParams) {
   }

   @Override
   public boolean isDataFillCompleted() {
      return this.isDatafillComplete;
   }

   @Override
   public void setDataFillCompleted() {
      this.isDatafillComplete = true;
   }

   @Override
   public long getTotalCount() {
      return this.dataList.length();
   }

   @Override
   public void setTotalCount(long totalCount) {
   }

   @Override
   public JSONArray getNextList() {
      this.setDataFillCompleted();
      return this.dataList;
   }
}
