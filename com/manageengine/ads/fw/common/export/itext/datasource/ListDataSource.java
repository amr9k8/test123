package com.manageengine.ads.fw.common.export.itext.datasource;

import com.manageengine.ads.fw.common.export.itext.ExportDataList;
import org.json.JSONArray;

public class ListDataSource implements DataSource {
   private int index;
   private long totalCount;
   private ExportDataList dataList;
   private JSONArray list = new JSONArray();
   private Object nextObject;

   @Override
   public void init(int id, long exportId, ExportDataList dataList) throws Exception {
      this.dataList = dataList;
      this.list = dataList.getNextList();
      this.totalCount = dataList.getTotalCount();
   }

   @Override
   public boolean hasNext() throws Exception {
      if (this.index < this.list.length()) {
         this.nextObject = this.list.get(this.index++);
         return true;
      } else {
         return this.loadNextList();
      }
   }

   @Override
   public Object next() {
      return this.nextObject;
   }

   @Override
   public long getTotalCount() {
      return this.totalCount;
   }

   @Override
   public void handleTermination() {
      this.list = null;
   }

   private boolean loadNextList() throws Exception {
      if (!this.dataList.isDataFillCompleted()) {
         this.list = this.dataList.getNextList();
         if (this.list.length() > 0) {
            this.index = 0;
            this.nextObject = this.list.opt(this.index++);
            return true;
         }
      }

      return false;
   }

   public JSONArray getList() {
      return this.list;
   }
}
