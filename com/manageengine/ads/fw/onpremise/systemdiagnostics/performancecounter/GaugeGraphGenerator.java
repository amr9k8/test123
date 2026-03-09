package com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class GaugeGraphGenerator {
   private static final Logger LOGGER = Logger.getLogger(GaugeGraphGenerator.class.getName());
   private int gaugeValue;
   private int numTicks = 10;
   private int pieSpacing = 10;
   private JSONArray defaultColors = new JSONArray()
      .put("#4B9A30")
      .put("#65BC47")
      .put("#92C83E")
      .put("#CFDD26")
      .put("#F7C50F")
      .put("#F7A70F")
      .put("#F77A0F")
      .put("#F74D0F")
      .put("#CC3A1A")
      .put("#8E230C");
   private JSONObject data;

   public GaugeGraphGenerator(int gaugeValue) {
      this.gaugeValue = gaugeValue;
      this.data = this.getDefaultOptions();
   }

   public GaugeGraphGenerator(int gaugeValue, int numTicks, int pieSpacing, JSONArray tickPositions, JSONArray colors) {
      this.gaugeValue = gaugeValue;
      this.numTicks = numTicks;
      this.pieSpacing = pieSpacing;
      this.defaultColors = colors;
      this.data = this.getDefaultOptions();
      this.setTickValues(tickPositions);
   }

   public JSONObject getJSONData() {
      return this.data;
   }

   public JSONObject getDefaultOptions() {
      JSONObject data = new JSONObject();

      try {
         data.put("credits", new JSONObject().put("enabled", false));
         data.put(
            "chart",
            new JSONObject()
               .put("backgroundColor", JSONObject.NULL)
               .put("plotBackgroundColor", JSONObject.NULL)
               .put("plotBorderWidth", 0)
               .put("plotShadow", false)
         );
         data.put("title", new JSONObject().put("style", new JSONObject().put("display", "none")));
         data.put("tooltip", new JSONObject().put("backgroundColor", "#000000").put("borderWidth", 0));
         data.put("plotOptions", this.getPlotOptions());
         data.put("pane", this.getPaneOptions());
         data.put("xAxis", new JSONObject().put("title", new JSONObject().put("display", "none")).put("labels", new JSONObject().put("style", "none")));
         data.put("yAxis", this.getYAxisOptions());
         data.put("series", this.getSeriesData());
         data.put("exporting", new JSONObject().put("enabled", false));
      } catch (JSONException var3) {
         LOGGER.log(Level.WARNING, "Exception occurred in getDefaultOptions", (Throwable)var3);
      }

      return data;
   }

   public void setTickValues(JSONArray tickPosistions) {
      try {
         this.data.getJSONObject("yAxis").getJSONArray("tickPosistions").put(tickPosistions);
      } catch (JSONException var3) {
         LOGGER.log(Level.WARNING, "Exception occurred in setTickValues", (Throwable)var3);
      }
   }

   public void setSeriesData(JSONArray typeSeriesData, String type) throws JSONException {
      JSONArray series = this.data.getJSONArray("series");

      for (int index = 0; index < series.length(); index++) {
         JSONObject individualSeries = series.getJSONObject(index);
         if (individualSeries.get("type").equals(type)) {
            individualSeries.put("data", typeSeriesData);
         }
      }
   }

   public void setGaugeTooltip(JSONObject tooltip) throws JSONException {
      this.data.getJSONObject("gauge").put("tooltip", tooltip);
   }

   public void setYAxisOptions(String key, JSONObject value) throws JSONException {
      this.data.getJSONObject("yAxis").put(key, value);
   }

   public void setOptions(String parentKey, String key, JSONObject value) throws JSONException {
      if (!key.equals("series")) {
         this.data.getJSONObject(parentKey).put(key, value.get(key));
      }
   }

   public JSONArray getSeriesData() throws JSONException {
      JSONArray series = new JSONArray();
      JSONObject firstSeries = new JSONObject();
      JSONArray data = new JSONArray();
      firstSeries.put("type", "pie").put("innerSize", "75%");

      for (int div = 0; div < this.numTicks; div++) {
         JSONObject donutSerie = new JSONObject();
         donutSerie.put("y", this.pieSpacing);
         donutSerie.put("color", this.defaultColors.get(div));
         data.put(donutSerie);
      }

      firstSeries.put("data", data);
      series.put(firstSeries);
      JSONObject secondSeries = new JSONObject();
      secondSeries.put("type", "gauge");
      secondSeries.put("data", new JSONArray().put(this.gaugeValue));
      series.put(secondSeries);
      return series;
   }

   public JSONObject getYAxisOptions() throws JSONException {
      JSONObject yAxis = new JSONObject();
      yAxis.put("title", new JSONObject().put("display", "none")).put("labels", new JSONObject().put("style", "none"));
      yAxis.put("offset", 100);
      yAxis.put("lineWidth", 0);
      yAxis.put("min", -3);
      yAxis.put("max", 103);
      yAxis.put("minorTickLength", 0);
      yAxis.put("tickWidth", 0);
      yAxis.put("tickPositions", new JSONArray().put(0).put(10).put(20).put(30).put(40).put(50).put(60).put(70).put(80).put(90).put(100));
      yAxis.put("labels", new JSONObject().put("enabled", true).put("callBackFunction", "gaugeFormatter").put("style", new JSONObject().put("color", "black")));
      return yAxis;
   }

   public JSONObject getPaneOptions() throws JSONException {
      JSONObject pane = new JSONObject();
      pane.put("center", new JSONArray().put("50%").put("75%")).put("size", "50%").put("startAngle", -90).put("endAngle", 90);
      pane.put(
         "background",
         new JSONObject().put("borderWidth", 0).put("backgroundColor", "none").put("innerRadius", "60%").put("outerRadius", "70%").put("shape", "arc")
      );
      return pane;
   }

   public JSONObject getPlotOptions() throws JSONException {
      JSONObject plotOptions = new JSONObject();
      JSONObject pie = new JSONObject();
      pie.put("enableMouseTracking", false).put("borderWidth", "0").put("dataLabels", new JSONObject().put("enabled", false));
      pie.put("startAngle", -90);
      pie.put("endAngle", 90);
      pie.put("center", new JSONArray().put("50%").put("75%"));
      plotOptions.put("pie", pie);
      JSONObject gauge = new JSONObject();
      gauge.put("stickyTracking", false).put("dataLabels", new JSONObject().put("enabled", false));
      gauge.put("tooltip", new JSONObject().put("valueSuffix", "%").put("pointFormat", "<b style=\"color:#ffffff\">{point.y}</b>"));
      gauge.put(
         "dial",
         new JSONObject()
            .put("radius", "165%")
            .put("backgroundColor", "#000000")
            .put("borderColor", "black")
            .put("borderWidth", 1)
            .put("baseWidth", 10)
            .put("topWidth", 1)
            .put("baseLength", "0%")
            .put("rearLength", "0%")
      );
      gauge.put("pivot", new JSONObject().put("radius", 10).put("borderWidth", 8).put("borderColor", "#000000").put("backgroundColor", "white"));
      plotOptions.put("gauge", gauge);
      return plotOptions;
   }
}
