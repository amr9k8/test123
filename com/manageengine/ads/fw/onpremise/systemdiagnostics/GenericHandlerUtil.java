package com.manageengine.ads.fw.onpremise.systemdiagnostics;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.GaugeGraphGenerator;
import java.text.DecimalFormat;
import java.text.MessageFormat;
import java.util.HashSet;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class GenericHandlerUtil {
   private static final Logger LOGGER = Logger.getLogger(GenericHandlerUtil.class.getName());

   public static double convertBytesToGB(long bytes) {
      return bytes / 1.0737418E9F;
   }

   public static double convertBytesToMB(long bytes) {
      return bytes / 1048576.0;
   }

   public static double convertMBToGB(double mBytes) {
      return mBytes / 1024.0;
   }

   public static String convertSizeForDisplay(String inputData, String decFormat) {
      try {
         float size = Float.parseFloat(inputData);
         double b = size;
         double k = size / 1024.0;
         double m = size / 1024.0 / 1024.0;
         double g = size / 1024.0 / 1024.0 / 1024.0;
         double t = size / 1024.0 / 1024.0 / 1024.0 / 1024.0;
         DecimalFormat byteFormat = new DecimalFormat("0");
         DecimalFormat dec = new DecimalFormat(decFormat);
         String hrSize = null;
         if (t > 1.0) {
            hrSize = dec.format(t).concat(" TB");
         } else if (g > 1.0) {
            hrSize = dec.format(g).concat(" GB");
         } else if (m > 1.0) {
            hrSize = dec.format(m).concat(" MB");
         } else if (k > 1.0) {
            hrSize = dec.format(k).concat(" KB");
         } else {
            hrSize = byteFormat.format(b).concat(" Bytes");
         }

         return hrSize;
      } catch (Exception var16) {
         return inputData;
      }
   }

   public static String getGaugeWarningStatus(int value) {
      if (value <= 40) {
         return "NO_ALERT";
      } else {
         return value <= 80 ? "ALERT_MEDIUM" : "ALERT_HIGH";
      }
   }

   public static JSONObject getGaugeParams(int gaugeValue, int height, int marginBottom, int marginTop) {
      GaugeGraphGenerator gauge = new GaugeGraphGenerator(gaugeValue);

      try {
         gauge.setOptions("chart", "height", new JSONObject().put("height", height));
         gauge.setOptions("chart", "marginBottom", new JSONObject().put("marginBottom", marginBottom));
         gauge.setOptions("chart", "marginTop", new JSONObject().put("marginTop", marginTop));
      } catch (JSONException var6) {
         LOGGER.log(Level.WARNING, "Exception occurred in getGaugeParams", (Throwable)var6);
      }

      return gauge.getJSONData();
   }

   public static JSONArray getChartCategories(JSONArray trend, boolean isNoOfCatCommon) {
      JSONArray categories = new JSONArray();
      if (isNoOfCatCommon) {
         JSONArray rows = trend.getJSONObject(0).getJSONArray("data");

         for (int i = 0; i < rows.length(); i++) {
            categories.put(((JSONObject)rows.get(i)).get("name"));
         }
      } else {
         int flag = 0;

         for (int i = 0; i < trend.length(); i++) {
            if (trend.getJSONObject(i).getJSONArray("data").length() != 0) {
               JSONArray rows = trend.getJSONObject(i).getJSONArray("data");

               for (int j = 0; j < rows.length(); j++) {
                  categories.put(((JSONObject)rows.get(j)).get("name"));
                  flag = 1;
               }

               if (flag == 1) {
                  break;
               }
            }
         }
      }

      return categories;
   }

   public static String getGraphYLabel(String attrName) {
      String res;
      try {
         ADSResourceBundle bundle = I18N.getInstance().getBundle();
         switch (attrName) {
            case "CPU_USAGE":
               res = MessageFormat.format(bundle.getString("ads.common.cpu.notation"), "(%)");
               break;
            case "MEMORY_USAGE":
               res = MessageFormat.format(bundle.getString("ads.common.ram.notation"), "(MB)");
               break;
            default:
               res = bundle.getString(attrName);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, "Exception occurred in getGraphYLabel", (Throwable)var5);
         res = attrName;
      }

      return res;
   }

   public static JSONObject populateGraphData(JSONObject jsonObject) throws Exception {
      JSONObject returnObj = new JSONObject();
      JSONArray seriesData = jsonObject.getJSONArray("SERIESDATA");
      JSONArray categories = jsonObject.getJSONArray("CATEGORIES");
      Object graphType = jsonObject.get("GRAPH_TYPE");
      String xLabel = jsonObject.optString("XLABEL", null);
      String yLabel = jsonObject.optString("YLABEL", null);
      returnObj.put(
         "xAxis",
         new JSONObject()
            .put("categories", categories)
            .put("title", new JSONObject().put("text", I18N.getInstance().getBundle().getString(xLabel)))
            .put("labels", new JSONObject().put("callBackFunction", "formatter"))
      );
      returnObj.put("credits", new JSONObject().put("enabled", false));
      returnObj.put("title", new JSONObject().put("style", new JSONObject().put("display", "none")));
      returnObj.put("chart", new JSONObject().put("type", graphType).put("zoomType", "xy").put("backgroundColor", "transparent"));
      returnObj.put(
         "legend",
         new JSONObject().put("itemMarginTop", 5).put("itemMarginBottom", 5).put("useHTML", true).put("callBackFunction", "matrixChartLabelFormatter")
      );
      returnObj.put(
         "yAxis", new JSONObject().put("allowDecimals", false).put("title", new JSONObject().put("text", I18N.getInstance().getBundle().getString(yLabel)))
      );
      returnObj.put("series", seriesData);
      returnObj.put("plotOptions", new JSONObject().put(String.valueOf(graphType), new JSONObject().put("maxPointWidth", 30)));
      returnObj.put("handleEmptyState", true);
      returnObj.put("lang", new JSONObject().put("thousandsSep", ""));
      returnObj.put("tooltip", new JSONObject().put("style", new JSONObject().put("width", "100%")));
      if (jsonObject.getBoolean("IS_STACKED") && !graphType.equals("area")) {
         returnObj.getJSONObject("plotOptions").put("series", new JSONObject().put("stacking", "normal"));
      } else if (jsonObject.getBoolean("IS_LOGARITHMIC")) {
         returnObj.getJSONObject("yAxis").put("type", "logarithmic").put("startOnTick", false);
      }

      return returnObj;
   }

   public static JSONObject getGraphData(JSONArray trend, JSONArray categories, String chartType, String attrName) {
      JSONObject graphData = new JSONObject();

      try {
         graphData.put("SERIESDATA", trend);
         graphData.put("CATEGORIES", categories);
         graphData.put("XLABEL", "Time");
         graphData.put("GRAPH_TYPE", chartType);
         graphData.put("IS_LOGARITHMIC", false);
         graphData.put("YLABEL", getGraphYLabel(attrName));
         if (chartType.equals("line")) {
            graphData.put("IS_STACKED", false);
            graphData = populateGraphData(graphData);
            graphData.getJSONObject("legend").put("enabled", true);
            graphData.getJSONObject("plotOptions").put("series", new JSONObject().put("marker", new JSONObject().put("symbol", "circle"))).remove("line");
            graphData.getJSONObject("xAxis").put("crosshair", new JSONObject().put("width", "1").put("color", "#cccccc"));
         } else if (chartType.equals("area")) {
            graphData.put("IS_STACKED", false);
            graphData = populateGraphData(graphData);
            graphData.getJSONObject("legend").put("symbolRadius", 0);
         } else {
            graphData.put("IS_STACKED", true);
            graphData = populateGraphData(graphData);
            graphData.getJSONObject("plotOptions").getJSONObject("series").put("borderWidth", "0");
            graphData.getJSONObject("legend").put("symbolRadius", 0);
         }

         graphData.getJSONObject("chart").put("height", 258).put("spacingBottom", -12).put("marginBottom", 75);
         graphData.getJSONObject("xAxis").remove("title");
         graphData.put(
            "tooltip",
            new JSONObject()
               .put("shared", true)
               .put("enabled", true)
               .put("useHTML", true)
               .put("padding", 0)
               .put("borderWidth", 0)
               .put("format", new JSONObject().put("callBackFunction", "stackedColumnTTFormatter"))
         );
         graphData.put("isGraphLiveReloadNeeded", true);
      } catch (Exception var6) {
         LOGGER.log(Level.WARNING, "Exception occurred in getGraphData", (Throwable)var6);
      }

      return graphData;
   }

   public static HashSet<String> getCategoriesImplList(String tableName) {
      HashSet<String> list = new HashSet<>();

      try {
         DataObject dataObject = DBHandler.getPersistenceObject().get(tableName, (Criteria)null);
         Iterator itr = dataObject.getRows(tableName);

         while (itr.hasNext()) {
            Row r = (Row)itr.next();
            String impl = (String)r.get("CATEGORY_IMPLEMENTATION");
            if (impl != null) {
               list.add(impl);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.WARNING, "Exception during getCategoriesImplList", var6.getMessage());
      }

      return list;
   }
}
