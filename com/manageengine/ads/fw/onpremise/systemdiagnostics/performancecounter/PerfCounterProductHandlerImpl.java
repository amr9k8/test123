package com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.systemdiagnostics.GenericHandlerUtil;
import com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.util.PerfCounterUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class PerfCounterProductHandlerImpl implements PerfCounterProductHandler {
   private static final Logger LOGGER = Logger.getLogger(PerfCounterProductHandlerImpl.class.getName());

   @Override
   public boolean checkIfScheduleAllowed(long configCategoryId) {
      return true;
   }

   @Override
   public String[] getCategoryOrder() {
      return null;
   }

   @Override
   public String getCategoryWidth(String displayName) {
      return null;
   }

   @Override
   public JSONObject getAlertJson(String attrName) {
      return null;
   }

   @Override
   public JSONObject getCurrentAttrGraphJSON(JSONObject pcDetails) {
      if (!pcDetails.isNull("SYSTEM_PERCENT_USED")) {
         pcDetails.put("GRAPH_DATA", GenericHandlerUtil.getGaugeParams(pcDetails.getInt("SYSTEM_PERCENT_USED"), 170, -40, -35));
         pcDetails.remove("SYSTEM_PERCENT_USED");
      }

      return pcDetails;
   }

   @Override
   public JSONObject convertTrendAttrToGraphJSON(JSONArray trend, String attributeName) {
      JSONObject pcDetails = new JSONObject();
      JSONArray defaultColors = new JSONArray()
         .put("#0091CC")
         .put("#00D0A1")
         .put("#ED3DBB")
         .put("#AA24F1")
         .put("#FFB738")
         .put("#08AC3F")
         .put("#DB3E45")
         .put("#A5D8FC")
         .put("#00CCE9")
         .put("#FFA412")
         .put("#816EC2")
         .put("#D300ED")
         .put("#FF49CE")
         .put("#1DCB92")
         .put("#F3C100")
         .put("#8B5158")
         .put("#484848");

      try {
         DataObject doo = PerfCounterUtil.getCategoryDOWithCri(attributeName);

         for (int index = 0; index < trend.length(); index++) {
            JSONObject arrVal = trend.getJSONObject(index);
            Criteria criteria = new Criteria(Column.getColumn("FwPerfCounterCategories", "CATEGORY_NAME"), arrVal.getString("name"), 0);
            String name = (String)doo.getRow("FwPerfCounterCategories", criteria).get("CATEGORY_DESCRIPTION");
            if (arrVal.getString("name").equals("SYSTEM_USAGE")) {
               arrVal.put("type", "spline");
            }

            arrVal.put("name", I18N.getInstance().getBundle().getString(name));
            arrVal.put("color", defaultColors.get(index % defaultColors.length()));
         }

         JSONArray categories = GenericHandlerUtil.getChartCategories(trend, true);
         pcDetails.put("chartData", GenericHandlerUtil.getGraphData(trend, categories, "column", attributeName));
      } catch (Exception var10) {
         LOGGER.log(Level.WARNING, "Exception during convertTrendDataToGraphJSON: {0}", new Object[]{var10.getMessage()});
      }

      return pcDetails;
   }
}
