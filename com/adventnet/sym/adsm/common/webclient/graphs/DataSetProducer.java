package com.adventnet.sym.adsm.common.webclient.graphs;

import org.jfree.data.category.CategoryDataset;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;
import org.jfree.data.general.PieDataset;
import org.json.JSONObject;

public class DataSetProducer {
   public PieDataset producePieDataset(JSONObject dataModel) {
      DefaultPieDataset dataSet = new DefaultPieDataset();

      try {
         JSONObject graphData = dataModel.getJSONObject("GRAPH_DATA");
         JSONObject reportsCount = graphData.getJSONObject("REPORT_COUNTS");
         JSONObject reportsOrder = graphData.getJSONObject("REPORT_ORDER");

         for (int i = 1; i <= reportsCount.length(); i++) {
            String key = reportsOrder.optString(Integer.toString(i), null);
            dataSet.setValue(key, reportsCount.getInt(key));
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return dataSet;
   }

   public CategoryDataset produceBarDataset(JSONObject dataModel) {
      DefaultCategoryDataset dataSet = new DefaultCategoryDataset();

      try {
         JSONObject graphData = dataModel.getJSONObject("GRAPH_DATA");
         JSONObject reportsCount = graphData.getJSONObject("REPORT_COUNTS");
         JSONObject reportsOrder = graphData.getJSONObject("REPORT_ORDER");

         for (int i = 1; i <= reportsCount.length(); i++) {
            String key = reportsOrder.optString(Integer.toString(i), null);
            dataSet.addValue(reportsCount.getInt(key), key, key);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return dataSet;
   }
}
