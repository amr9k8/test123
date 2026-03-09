package com.manageengine.ads.fw.common.export.itext;

import org.json.JSONArray;

public class JSONArrayBackedDataList extends DefaultExportDataList {
   private final JSONArray dataList;

   public JSONArrayBackedDataList(JSONArray dataList) {
      this.dataList = dataList;
      this.setTotalCount(dataList.length());
   }

   @Override
   public JSONArray getNextList() {
      this.setDataFillCompleted();
      return this.dataList;
   }
}
