package com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.handlers;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.util.PerfCounterUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class PerfCounterFetch {
   private static final Logger LOGGER = Logger.getLogger(PerfCounterFetch.class.getName());

   public static JSONObject fetchCurrentAttribute(String attributeName, boolean isToday) {
      JSONObject pcDetails = new JSONObject();
      if (isToday) {
         pcDetails = PerfCounterUtil.fetchPCMethodInvoker(attributeName, false);
         LOGGER.log(Level.INFO, "{0} current values: {1}", new Object[]{attributeName, pcDetails});
         pcDetails.put("handleEmptyState", false);
      } else {
         pcDetails.put("handleEmptyState", true);
      }

      return pcDetails;
   }

   public static JSONArray fetchAttributeTrend(String attributeName, long[] startAndEndTime) {
      JSONObject pcDetails = new JSONObject();
      JSONArray trend = new JSONArray();

      try {
         DataObject doo = PerfCounterUtil.getCategoryDOWithCri(attributeName);

         for (Iterator categoryIter = doo.getRows("FwPerfCounterCategories"); categoryIter.hasNext(); pcDetails = new JSONObject()) {
            Row categoryRow = (Row)categoryIter.next();
            Row categoryAttributeMapRow = doo.getRow("FwPerfCounterCategoryAttributeMapping", categoryRow);
            Row configCategoryMapRow = doo.getRow("FwPerfCounterConfigCategoryMapping", categoryRow);
            long categoryAttributeId = (Long)categoryAttributeMapRow.get("CATEGORY_ATTRIBUTE_ID");
            long configCategoryId = (Long)configCategoryMapRow.get("CONFIG_CATEGORY_ID");
            pcDetails.put("data", PerfCounterUtil.fetchTrend(categoryAttributeId, configCategoryId, startAndEndTime));
            pcDetails.put("name", categoryRow.get("CATEGORY_NAME"));
            trend.put(pcDetails);
         }

         LOGGER.log(Level.INFO, "{0} Trend values: {1}", new Object[]{attributeName, trend});
      } catch (Exception var13) {
         LOGGER.log(Level.WARNING, "Exception while processing {0} fetchAttributeTrend", new Object[]{attributeName});
         LOGGER.log(Level.WARNING, var13.getMessage(), (Throwable)var13);
      }

      return trend;
   }
}
