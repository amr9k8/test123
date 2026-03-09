package com.manageengine.ads.fw.dashboard.modules;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.layout.ComponentGenerator;
import com.manageengine.ads.fw.dashboard.DashboardWidgetTypes;
import com.manageengine.ads.fw.dashboard.constants.ChartConstants;
import com.manageengine.ads.fw.dashboard.util.DashboardUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChartComponentGenerator implements ComponentGenerator {
   @Override
   public JSONObject generate(JSONObject jsonObject, ADSResourceBundle... adsResourceBundles) {
      JSONObject responseObject = new JSONObject();
      JSONArray processedModelList = new JSONArray();
      Long componentId = jsonObject.optLong("COMP_ID");
      String clientComponentName = componentId != 0L ? DashboardUtil.getClientComponentName(componentId) : null;
      if (jsonObject.optBoolean("MULTI_CHART")) {
         this.processGraphModelForMultiChart(jsonObject, processedModelList);
         responseObject.put("NAME", clientComponentName != null ? clientComponentName : DashboardWidgetTypes.getMultiChartComponentName());
         responseObject.put("DATA", processedModelList);
      } else {
         JSONObject processedModel = new JSONObject();
         this.processGraphModelForSingleChart(jsonObject, processedModel);
         if (jsonObject.has("CUSTOM_GRAPH_DATA")) {
            JSONUtil.mergeJSON(jsonObject.getJSONObject("CUSTOM_GRAPH_DATA"), processedModel, true);
         }

         responseObject.put("DATA", processedModel);
         responseObject.put("NAME", clientComponentName != null ? clientComponentName : DashboardWidgetTypes.CHART.getDefaultClientComponentName());
      }

      responseObject.put("responseType", "JSON");
      return responseObject;
   }

   private void processSeriesDataFor3DChart(JSONArray chartRows, JSONArray series) {
      for (int x = 0; x < chartRows.length(); x++) {
         JSONObject seriesObject = new JSONObject();
         JSONArray seriesdataArray = chartRows.getJSONArray(x).getJSONArray(1);
         String zValue = chartRows.getJSONArray(x).getString(2);
         seriesObject.put("data", seriesdataArray);
         seriesObject.put("name", zValue);
         seriesObject.put("color", ChartConstants.CHART_COLORS.getString(x));
         series.put(seriesObject);
      }
   }

   private void processSeriesDataFor2DChart(JSONArray chartRows, JSONArray series, String color, String type, JSONObject chartObject) {
      JSONObject seriesObject = new JSONObject();
      seriesObject.put("data", chartRows);
      seriesObject.put("color", color);
      seriesObject.put("name", chartObject.getJSONArray("COLUMNS").get(1));
      seriesObject.put("showInLegend", false);
      if (type.equals("pie") || type.equals("donut")) {
         seriesObject.put("showInLegend", true);
      }

      series.put(seriesObject);
   }

   private void setDefaultChartProperties(JSONObject processedModel, String type, boolean isMultiChart) {
      JSONObject chart = new JSONObject();
      chart.put("backgroundColor", "transparent");
      if (isMultiChart) {
         chart.put("height", 270);
      }

      chart.put("type", type);
      chart.put("zoomType", "xy");
      processedModel.put("chart", chart);
      processedModel.put("USE_OFFSET_HEIGHT", true);
      JSONObject credits = new JSONObject();
      credits.put("enabled", false);
      processedModel.put("credits", credits);
      processedModel.put("handleEmptyState", true);
      JSONObject legend = new JSONObject();
      legend.put("align", "right");
      legend.put("itemMarginBottom", 5);
      legend.put("itemMarginTop", 5);
      legend.put("layout", "vertical");
      legend.put("verticalAlign", "middle");
      JSONObject title = new JSONObject();
      JSONObject style = new JSONObject();
      style.put("display", "none");
      title.put("style", style);
      processedModel.put("title", title);
      processedModel.put("legend", legend);
   }

   private boolean is3DChart(JSONObject chartObject) {
      return chartObject.getJSONArray("ROWS").getJSONArray(0).length() > 2;
   }

   private void handlePlotOptionsForNonLinearGraphs(String type, JSONObject processedModel, JSONObject plotOptions) {
      JSONObject pie = new JSONObject();
      pie.put("allowPointSelect", true);
      pie.put("colors", ChartConstants.CHART_COLORS);
      pie.put("cursor", "pointer");
      JSONObject dataLabels = new JSONObject();
      dataLabels.put("enabled", false);
      pie.put("dataLabels", dataLabels);
      pie.put("showInLegend", true);
      if (type.equalsIgnoreCase("donut")) {
         processedModel.getJSONObject("chart").put("type", "pie");
         pie.put("innerSize", "50%");
      }

      plotOptions.put("pie", pie);
   }

   private void handlePlotOptionsForLinearGraphs(String type, JSONObject plotOptions) {
      JSONObject typeChart = new JSONObject();
      typeChart.put("maxPointWidth", 30);
      typeChart.put("minPointLength", 3);
      plotOptions.put(type, typeChart);
   }

   private void processGraphModelForMultiChart(JSONObject jsonObject, JSONArray proccessedModelList) {
      String type = jsonObject.optString("type");
      String color = jsonObject.optString("color");
      jsonObject.remove("type");
      jsonObject.remove("color");
      jsonObject.remove("MULTI_CHART");
      new JSONObject();

      for (int r = 0; r < jsonObject.length() && jsonObject.has(String.valueOf(r)); r++) {
         JSONObject chartObject = jsonObject.getJSONObject(String.valueOf(r));
         JSONObject processedModel = new JSONObject();
         this.setDefaultChartProperties(processedModel, type, true);
         JSONArray chartRows = chartObject.getJSONArray("ROWS");
         boolean is3DChart = this.is3DChart(chartObject);
         JSONArray series = new JSONArray();
         if (is3DChart) {
            this.processSeriesDataFor3DChart(chartRows, series);
         } else {
            this.processSeriesDataFor2DChart(chartRows, series, color, type, chartObject);
         }

         processedModel.put("series", series);
         JSONObject xAxis = new JSONObject();
         JSONObject titleX = new JSONObject();
         titleX.put("text", chartObject.getJSONArray("COLUMNS").get(0));
         xAxis.put("title", titleX);
         xAxis.put("minRange", 0);
         if (!is3DChart) {
            xAxis.put("type", "category");
         } else {
            JSONArray categories = chartRows.getJSONArray(0).getJSONArray(0);
            xAxis.put("categories", categories);
         }

         processedModel.put("xAxis", xAxis);
         JSONObject yAxis = new JSONObject();
         yAxis.put("type", "logarithmic");
         JSONObject titleY = new JSONObject();
         titleY.put("align", "middle");
         titleY.put("text", chartObject.getJSONArray("COLUMNS").get(1));
         yAxis.put("title", titleY);
         processedModel.put("yAxis", yAxis);
         JSONObject plotOptions = new JSONObject();
         if (!is3DChart) {
            if (!type.equalsIgnoreCase("pie") && !type.equalsIgnoreCase("donut")) {
               this.handlePlotOptionsForLinearGraphs(type, plotOptions);
            } else {
               this.handlePlotOptionsForNonLinearGraphs(type, processedModel, plotOptions);
            }
         } else if (!type.equalsIgnoreCase("pie") || !type.equalsIgnoreCase("donut")) {
            this.handlePlotOptionsForLinearGraphs(type, plotOptions);
         }

         processedModel.put("plotOptions", plotOptions);
         processedModel.put("clientComponent", DashboardWidgetTypes.CHART.getDefaultClientComponentName());
         if (chartObject.has("CUSTOM_GRAPH_DATA")) {
            JSONUtil.mergeJSON(chartObject.getJSONObject("CUSTOM_GRAPH_DATA"), processedModel, true);
         }

         proccessedModelList.put(processedModel);
      }
   }

   private void processGraphModelForSingleChart(JSONObject jsonObject, JSONObject processedModel) {
      JSONArray chartRows = jsonObject.getJSONArray("ROWS");
      boolean is3DChart = this.is3DChart(jsonObject);
      String type = jsonObject.optString("type");
      this.setDefaultChartProperties(processedModel, type, false);
      JSONArray series = new JSONArray();
      if (is3DChart) {
         for (int x = 0; x < chartRows.length(); x++) {
            JSONObject seriesObject = new JSONObject();
            JSONArray seriesdataArray = chartRows.getJSONArray(x).getJSONArray(1);
            String zValue = chartRows.getJSONArray(x).getString(2);
            seriesObject.put("data", seriesdataArray);
            seriesObject.put("name", zValue);
            seriesObject.put("color", ChartConstants.CHART_COLORS.getString(x));
            if (chartRows.getJSONArray(x).length() > 3) {
               JSONObject customOptions = chartRows.getJSONArray(x).getJSONObject(3);
               seriesObject = com.manageengine.ads.fw.common.util.JSONUtil.appendJSON(seriesObject, customOptions);
            }

            series.put(seriesObject);
         }
      } else {
         JSONObject seriesObject = new JSONObject();
         seriesObject.put("data", chartRows);
         seriesObject.put("color", jsonObject.optString("color"));
         seriesObject.put("name", jsonObject.getJSONArray("COLUMNS").get(1));
         seriesObject.put("showInLegend", false);
         if (jsonObject.optString("type").equals("pie") || jsonObject.optString("type").equals("donut")) {
            seriesObject.put("showInLegend", true);
         }

         if (jsonObject.has("CUSTOM_LABELS")) {
            seriesObject.put("labels", jsonObject.getJSONArray("CUSTOM_LABELS"));
         }

         series.put(seriesObject);
      }

      processedModel.put("series", series);
      JSONObject title = new JSONObject();
      JSONObject style = new JSONObject();
      style.put("display", "none");
      title.put("style", style);
      JSONObject labels = new JSONObject();
      processedModel.put("title", title);
      if (type.equalsIgnoreCase("bar")) {
         JSONObject textStyle = new JSONObject();
         textStyle.put("textOverflow", "ellipsis");
         labels.put("style", textStyle);
      }

      JSONObject xAxis = new JSONObject();
      JSONObject titleX = new JSONObject();
      titleX.put("text", jsonObject.getJSONArray("COLUMNS").get(0));
      xAxis.put("title", titleX);
      xAxis.put("labels", labels);
      if (!is3DChart) {
         xAxis.put("type", "category");
      } else {
         JSONArray categories = chartRows.getJSONArray(0).getJSONArray(0);
         xAxis.put("categories", categories);
      }

      xAxis.put("title", titleX);
      xAxis.put("min", 0);
      xAxis.put("minRange", 0);
      processedModel.put("xAxis", xAxis);
      JSONObject yAxis = new JSONObject();
      yAxis.put("type", "logarithmic");
      yAxis.put("min", 0);
      JSONObject titleY = new JSONObject();
      titleY.put("align", "middle");
      titleY.put("text", jsonObject.getJSONArray("COLUMNS").get(1));
      yAxis.put("title", titleY);
      processedModel.put("yAxis", yAxis);
      JSONObject plotOptions = new JSONObject();
      if (!is3DChart) {
         if (!jsonObject.optString("type").equalsIgnoreCase("pie") && !jsonObject.optString("type").equalsIgnoreCase("donut")) {
            this.handlePlotOptionsForLinearGraphs(type, plotOptions);
         } else {
            this.handlePlotOptionsForNonLinearGraphs(type, processedModel, plotOptions);
         }
      } else if (!jsonObject.optString("type").equalsIgnoreCase("column") && !jsonObject.optString("type").equalsIgnoreCase("bar")) {
         JSONObject line = new JSONObject();
         line.put("maxPointWidth", 30);
         plotOptions.put("line", line);
      } else {
         this.handlePlotOptionsForLinearGraphs(type, plotOptions);
      }

      processedModel.put("plotOptions", plotOptions);
   }
}
