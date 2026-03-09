package com.manageengine.ads.fw.common.search.datamodel;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.queryexecutor.QueryExecutor;
import com.manageengine.ads.fw.common.queryexecutor.QueryResult;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.SearchRequest;
import com.manageengine.ads.fw.common.search.adapters.LogSearchFormattingAdapter;
import com.manageengine.ads.fw.common.search.util.SearchUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.TimeUtil;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D.Double;
import java.awt.image.BufferedImage;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.AreaRenderer;
import org.jfree.data.category.DefaultCategoryDataset;
import org.json.JSONArray;
import org.json.JSONObject;

public class GraphDataModel implements SearchDataModel {
   private static final Logger LOGGER = Logger.getLogger(GraphDataModel.class.getName());

   @Override
   public JSONObject getClientData(SearchRequest request) throws Exception {
      return this.getData(request, false);
   }

   @Override
   public JSONObject getExportData(SearchRequest request) throws Exception {
      return this.getData(request, true);
   }

   private JSONObject getData(SearchRequest request, boolean isExportData) throws Exception {
      LogSearchFormattingAdapter searchImpl = SearchDataFactory.getSearchFormattingImpl(true);
      QueryExecutor queryExecutor = SearchDataFactory.getSearchQueryExecutorImpl(false);
      queryExecutor.clear();
      queryExecutor.setLogType(ObjectFactory.getServiceProperty("ads.zlogs.logtype", null));
      String reqCriteria = request.getStringCriteria();
      queryExecutor.setCriteria(reqCriteria);
      if (reqCriteria == null || SearchUtil.couldSearchApiUsed(reqCriteria)) {
         queryExecutor.setApiName("/searchApi");
      }

      queryExecutor.setRange(request.getStartIndex(), 60L);
      queryExecutor.setDate(request.getStartDate(), request.getEndDate());
      queryExecutor.setTimeZone(request.getTimeZone());
      queryExecutor.setDayHours(request.getDayHours());
      String timeSlice = request.getTimeSlice();
      queryExecutor.setTimeSlice(isExportData ? getTimeSliceForImage(timeSlice) : timeSlice);
      String format = getHistogramFormat(timeSlice);
      QueryResult response = queryExecutor.execute();
      if (response.isSuccess()) {
         JSONObject result = response.getContent();
         JSONObject chartData = new JSONObject();
         JSONArray series = null;
         JSONObject seriesData = null;
         List<Object> values = null;
         DefaultCategoryDataset defaultCategoryDataset = null;
         String fieldName = this.getGraphXaxisTitle(timeSlice);
         series = new JSONArray();
         seriesData = new JSONObject();
         List<Object> var30 = new ArrayList();
         seriesData.put("FIELD", "TIME");
         seriesData.put("name", fieldName);
         seriesData.put("timeSlice", timeSlice);
         JSONArray zlResponseValues = result.optJSONArray("tableValues");
         if (zlResponseValues != null) {
            for (int i = 0; i < zlResponseValues.length(); i++) {
               JSONObject zlResponseValue = zlResponseValues.getJSONObject(i);
               String time = roundOfDate(millisecondsToDate(zlResponseValue.getLong("timehisto_raw"), format, request.getTimeZone()), timeSlice);
               long count = zlResponseValue.getLong("count");
               List<Object> value = new ArrayList<>();
               value.add(time);
               value.add(count);
               var30.add(value);
            }
         }

         searchImpl.postProcessResponseResult(request, var30);
         if (isExportData) {
            defaultCategoryDataset = new DefaultCategoryDataset();
            fieldName = I18N.getInstance().getBundle().handleGetObject(fieldName).toString();

            for (Object o : var30) {
               List<Object> value = (List<Object>)o;
               defaultCategoryDataset.addValue((Long)value.get(1), fieldName, value.get(0).toString());
            }

            JFreeChart chart = ChartFactory.createAreaChart(
               null,
               fieldName,
               I18N.getInstance().getBundle().handleGetObject("COUNT").toString(),
               defaultCategoryDataset,
               PlotOrientation.VERTICAL,
               false,
               false,
               false
            );
            CategoryPlot plot = chart.getCategoryPlot();
            plot.setBackgroundPaint(new Color(247, 247, 247));
            plot.setOutlinePaint(Color.WHITE);
            plot.setDomainGridlinePaint(Color.LIGHT_GRAY);
            plot.setRangeGridlinePaint(Color.LIGHT_GRAY);
            AreaRenderer br = (AreaRenderer)plot.getRenderer();
            br.setSeriesPaint(0, Color.green);
            ValueAxis valueAxis = plot.getRangeAxis();
            valueAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
            CategoryAxis axis = plot.getDomainAxis();
            axis.setCategoryLabelPositions(CategoryLabelPositions.createUpRotationLabelPositions(Math.PI / 8));
            axis.setLabelAngle(0.0);
            axis.setTickLabelFont(new Font("SansSerif", 0, 9));
            BufferedImage img = new BufferedImage(500, 300, 1);
            Graphics2D g2 = img.createGraphics();
            chart.draw(g2, new Double(0.0, 0.0, 500.0, 300.0));
            g2.dispose();
            chartData.put("IMAGE", img);
         } else {
            seriesData.putOpt("data", var30);
            series.put(seriesData);
            chartData.put("series", series);
            chartData.put("timeTaken", result.optLong("searchTimeTaken", 0L));
         }

         return chartData;
      } else {
         JSONObject respJson = response.getContent();
         LOGGER.log(Level.INFO, "Result Url : {0}", respJson);
         int statusCode = respJson.optInt("ErrorCode");
         String errorMessage = respJson.optString("Message");
         JSONObject clientResponse = new JSONObject();
         if (statusCode == 100 && "URL_ROLLING_THROTTLES_LIMIT_EXCEEDED".equals(errorMessage)) {
            clientResponse.put("THROTTLES_LIMIT_EXCEEDED", true);
         } else {
            clientResponse.put("showNoDataMessage", true);
         }

         return clientResponse;
      }
   }

   private String getGraphXaxisTitle(String interval) throws Exception {
      ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
      if ("1y".equals(interval)) {
         return adsResourceBundle.getString("ads.common.text.years");
      } else if ("1M".equals(interval)) {
         return adsResourceBundle.getString("ads.common.text.months");
      } else if ("1d".equals(interval)) {
         return adsResourceBundle.getString("ads.common.text.days");
      } else if ("1h".equals(interval)) {
         return adsResourceBundle.getString("ads.common.text.hours");
      } else if ("1m".equals(interval)) {
         return adsResourceBundle.getString("ads.common.text.minutes");
      } else {
         return "1s".equals(interval) ? adsResourceBundle.getString("ads.common.text.seconds") : "TIME";
      }
   }

   private static String millisecondsToDate(long ms, String dateFormat, TimeZone timeZone) {
      Date date = new Date(ms);
      DateFormat formatter = null;
      DateFormat var6 = TimeUtil.getLocaleDateFormatter(dateFormat, I18NUtil.getDefaultLocale());
      var6.setTimeZone(timeZone);
      return var6.format(date);
   }

   private static String getHistogramFormat(String interval) {
      if ("1y".equals(interval)) {
         return "yyyy";
      } else if ("1M".equals(interval)) {
         return "yyyy MMM";
      } else if ("1d".equals(interval)) {
         return "MMM dd";
      } else if ("1h".equals(interval)) {
         return "HH";
      } else if ("1m".equals(interval)) {
         return "HH:mm";
      } else {
         return "1s".equals(interval) ? "HH:mm:ss" : "HH:mm:ss";
      }
   }

   private static String roundOfDate(String date, String timeSlice) {
      if ("1h".equals(timeSlice)) {
         return date + ":00:00";
      } else {
         return "1m".equals(timeSlice) ? date + ":00" : date;
      }
   }

   private static String getTimeSliceForImage(String timeSlice) {
      if ("1d".equals(timeSlice)) {
         timeSlice = "2d";
      } else if ("1h".equals(timeSlice)) {
         timeSlice = "2h";
      } else if ("1m".equals(timeSlice)) {
         timeSlice = "4m";
      } else if ("1s".equals(timeSlice)) {
         timeSlice = "4s";
      }

      return timeSlice;
   }
}
