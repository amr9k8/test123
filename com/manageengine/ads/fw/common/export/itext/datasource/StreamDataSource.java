package com.manageengine.ads.fw.common.export.itext.datasource;

import com.manageengine.ads.fw.common.export.itext.ExportDataList;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import org.json.JSONArray;
import org.json.JSONObject;

public class StreamDataSource implements DataSource {
   private int index;
   private long totalCount;
   private JSONArray fileNames = new JSONArray();
   private BufferedReader reader;
   private Object nextObject;
   private ExportDataList dataList;

   @Override
   public void init(int id, long exportId, ExportDataList dataList) throws Exception {
      this.dataList = dataList;
      this.fileNames = dataList.getNextList();
      this.totalCount = dataList.getTotalCount();
   }

   @Override
   public boolean hasNext() throws Exception {
      String str;
      if (this.reader != null && (str = this.reader.readLine()) != null) {
         this.nextObject = new JSONObject(str);
         return true;
      } else {
         return this.loadNextReader();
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
   public void handleTermination() throws Exception {
      if (this.reader != null) {
         this.reader.close();
         this.reader = null;
      }
   }

   public void setTotalCount(long totalCount) {
      this.totalCount = totalCount;
   }

   private boolean loadNextReader() throws Exception {
      if (this.reader != null) {
         this.reader.close();
         this.reader = null;
      }

      if (this.index < this.fileNames.length()) {
         String fileName = this.fileNames.optString(this.index++);
         this.reader = new BufferedReader(new InputStreamReader(ObjectFactory.getInstance().getFileAdapter().readUserFile(fileName)));
         String str;
         if ((str = this.reader.readLine()) != null) {
            this.nextObject = new JSONObject(str);
            return true;
         }
      }

      return false;
   }

   public JSONArray getFileNames() {
      return this.fileNames;
   }

   public void setFileNames(JSONArray fileNames) {
      this.fileNames = fileNames;
   }

   public ExportDataList getDataList() {
      return this.dataList;
   }

   public void setDataList(ExportDataList dataList) {
      this.dataList = dataList;
   }
}
