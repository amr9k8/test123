package com.adventnet.sym.adsm.common.webclient.graphs;

import org.jfree.chart.urls.CategoryURLGenerator;
import org.jfree.chart.urls.PieURLGenerator;
import org.jfree.data.category.CategoryDataset;
import org.jfree.data.general.PieDataset;
import org.json.JSONObject;

public class URLGenerator implements CategoryURLGenerator, PieURLGenerator {
   private JSONObject reportUrls = null;
   int pieIndex = 0;

   public URLGenerator(JSONObject dataModel) {
      try {
         JSONObject graphData = dataModel.getJSONObject("GRAPH_DATA");
         this.reportUrls = graphData.getJSONObject("REPORT_URLS");
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public String generateURL(CategoryDataset dataSet, int series, int category) {
      String url = null;

      try {
         String key = (String)dataSet.getColumnKey(series);
         url = this.reportUrls.optString(key, null);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return url;
   }

   public String generateURL(PieDataset dataSet, Comparable section, int index) {
      String url = null;

      try {
         String key = (String)dataSet.getKey(this.pieIndex);
         url = this.reportUrls.optString(key, null);
         this.pieIndex = index + 1;
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return url;
   }
}
