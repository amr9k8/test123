package com.manageengine.ads.fw.common.compliance.reporter.formatter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.reporter.constants.ComplianceConstants;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceDataFormatter {
   private static final Logger LOGGER = Logger.getLogger(ComplianceDataFormatter.class.getName());
   private static ComplianceDataFormatter instance;

   ComplianceDataFormatter() {
   }

   public static synchronized ComplianceDataFormatter getInstance() {
      if (instance == null) {
         instance = new ComplianceDataFormatter();
      }

      return instance;
   }

   public JSONObject formatGraphData(JSONObject reportData, Locale locale) {
      JSONObject returnJSON = new JSONObject();

      try {
         JSONObject requestJSON = null;
         ADSResourceBundle rb = null;

         try {
            rb = I18N.getInstance().getBundle(locale);
         } catch (Exception var27) {
            LOGGER.log(Level.SEVERE, "Exception in getting resource bundle", (Throwable)var27);
         }

         if (reportData.has("request")) {
            requestJSON = reportData.getJSONObject("request");
         }

         if (reportData.has("STATUS")) {
            returnJSON.put(
               "DATA",
               "<p class='fwdash-not-integrated'><i class='no-data-icon'></i><span>"
                  + (rb != null ? rb.getString(reportData.optString("STATUS_MESSAGE", null)) : reportData.optString("STATUS_MESSAGE", null))
                  + "</span></p>"
            );
            returnJSON.put("NAME", "html-component");
         } else if (!reportData.optBoolean("DATA_EXISTS")) {
            if (reportData.has("CUSTOM_MESSAGE")) {
               returnJSON.put(
                  "DATA",
                  "<table><tbody><tr><td height='250'><i class='no-data-icon' style='margin-right:10px'></i></td><td><span class='text-lg'>"
                     + ComplianceUtils.getMessage(locale, reportData.optString("CUSTOM_MESSAGE"))
                     + "</td></tr></tbody></table>"
               );
               returnJSON.put("NAME", "html-component");
            } else {
               returnJSON.put(
                  "DATA",
                  "<table><tbody><tr><td height='250'><i class='no-data-icon' style='margin-right:10px'></i></td><td><span class='text-lg'>"
                     + ComplianceUtils.getMessage(locale, "ads.compliance.no_data")
                     + "</td></tr></tbody></table>"
               );
               returnJSON.put("NAME", "html-component");
            }
         } else {
            String chartType = requestJSON.optString("GRAPH_TYPE", "BAR");
            if (requestJSON.has("GROUP_ID")) {
               Long componentId = requestJSON.getLong("GROUP_ID");
               Criteria criteria = new Criteria(Column.getColumn("ComplianceReportGroup", "COMPONENT_ID"), componentId, 0);
               DataObject dataObject = ComplianceUtils.getReportDO(criteria);
               if (dataObject != null && dataObject.containsTable("ComplianceReportGroup")) {
                  Row complianceReportGroup = dataObject.getRow("ComplianceReportGroup");
                  chartType = (String)complianceReportGroup.get("GRAPH_TYPE");
               }
            } else if (requestJSON.has("REPORT_ID")) {
               Long reportId = requestJSON.getLong("REPORT_ID");
               Criteria criteria = new Criteria(Column.getColumn("ComplianceReportDetails", "REPORT_ID"), reportId, 0);
               DataObject dataObject = ComplianceUtils.getReportDO(criteria);
               if (dataObject != null && dataObject.containsTable("ComplianceReportGraphDetails")) {
                  Row complianceReportGroup = dataObject.getRow("ComplianceReportGraphDetails");
                  chartType = (String)complianceReportGroup.get("REPORT_GRAPH_TYPE");
               }
            }

            ComplianceDataFormatter.GraphOptions graphOptions = ComplianceDataFormatter.GraphOptions.getGraphOptions(chartType);
            HashMap<String, String> chartColorMap = new HashMap<>();
            this.getColorMap(requestJSON, chartColorMap);
            JSONObject xAxisJSON = new JSONObject();
            JSONArray seriesJSONArray = new JSONArray();
            JSONObject seriesInnerJSON = new JSONObject();
            JSONArray categoriesArray = new JSONArray();
            JSONArray dataArray = new JSONArray();
            JSONObject dataJSON = this.getGraphAlignmentData(graphOptions, rb);
            JSONArray reportGroupDataArray = reportData.optJSONArray("RESPONSE_DATA");
            JSONObject multiColumnDataObject = new JSONObject();
            ArrayList<String> categoryList = new ArrayList<>();

            for (int i = 0; i < reportGroupDataArray.length(); i++) {
               JSONObject reportJSON = reportGroupDataArray.getJSONObject(i);
               JSONObject dataObject = new JSONObject();
               String graphFieldName = null;
               String graphColor = null;
               if (reportJSON.has("REPORT_NAME")) {
                  graphFieldName = reportJSON.optString("REPORT_NAME", null);
               } else if (reportJSON.has("FIELD")) {
                  graphFieldName = reportJSON.optString("FIELD", null);
               }

               if (graphFieldName != null && chartColorMap.containsKey(graphFieldName)) {
                  graphColor = chartColorMap.get(graphFieldName);
               } else {
                  graphColor = "#47a6dc";
               }

               if (rb != null) {
                  graphFieldName = rb.getString(graphFieldName);
               }

               if (requestJSON.has("LAYOUT_ID") && reportJSON.has("REPORT_ID") && reportJSON.has("COUNT")) {
                  dataObject.put("chartClickData", this.getChartClickData(requestJSON, reportJSON));
               }

               if (graphOptions != ComplianceDataFormatter.GraphOptions.COLUMN
                  && graphOptions != ComplianceDataFormatter.GraphOptions.BAR
                  && graphOptions != ComplianceDataFormatter.GraphOptions.PIE) {
                  if (graphOptions == ComplianceDataFormatter.GraphOptions.MULTI_BAR || graphOptions == ComplianceDataFormatter.GraphOptions.MULTI_COLUMN) {
                     String legend = reportJSON.optString("Y_COLUMN", null);
                     if (!categoryList.contains(reportJSON.optString("Y_COLUMN", null))) {
                        categoryList.add(rb.getString(reportJSON.optString("Y_COLUMN", null)));
                     }

                     String yColumn = rb.getString(reportJSON.optString("X_COLUMN", null));
                     JSONObject countJson = null;
                     if (multiColumnDataObject.has(yColumn)) {
                        countJson = multiColumnDataObject.getJSONObject(yColumn);
                     } else {
                        countJson = new JSONObject();
                     }

                     if (reportJSON.has("COUNT")) {
                        JSONObject singleArr = new JSONObject();
                        singleArr.put("y", reportJSON.opt("COUNT"));
                        if (requestJSON.has("LAYOUT_ID") && reportJSON.has("REPORT_ID")) {
                           singleArr.put("chartClickData", this.getChartClickData(requestJSON, reportJSON));
                        }

                        countJson.put(rb.getString(legend), singleArr);
                     } else {
                        countJson.put(legend, new JSONObject());
                     }

                     multiColumnDataObject.put(yColumn, countJson);
                  }
               } else {
                  if (graphOptions == ComplianceDataFormatter.GraphOptions.PIE) {
                     dataObject.put("name", graphFieldName);
                  } else {
                     categoriesArray.put(graphFieldName);
                  }

                  dataObject.put("color", graphColor);
                  if (reportJSON.has("COUNT")) {
                     String count = reportJSON.opt("COUNT").toString();
                     if (count.contains(".")) {
                        Float parsedCount = Float.parseFloat(count);
                        dataObject.put("y", parsedCount);
                        JSONObject tooltipJSON = new JSONObject();
                        tooltipJSON.put("pointFormat", "{series.name} : {point.y:.2f}");
                        dataJSON.put("tooltip", tooltipJSON);
                     } else {
                        Integer countInt = Integer.parseInt(count);
                        if (countInt != 0) {
                           dataObject.put("y", countInt);
                        } else {
                           dataObject.put("y", JSONObject.NULL);
                        }
                     }
                  } else {
                     dataObject.put("y", 0);
                  }
               }

               if (graphOptions != ComplianceDataFormatter.GraphOptions.MULTI_BAR && graphOptions != ComplianceDataFormatter.GraphOptions.MULTI_COLUMN) {
                  dataArray.put(dataObject);
               }
            }

            if (graphOptions == ComplianceDataFormatter.GraphOptions.MULTI_COLUMN || graphOptions == ComplianceDataFormatter.GraphOptions.MULTI_BAR) {
               categoriesArray = JSONUtil.getJSONArray(categoryList);
               JSONArray keysArray = multiColumnDataObject.names();

               for (int i = 0; i < keysArray.length(); i++) {
                  JSONObject dataObjectx = new JSONObject();
                  String key = keysArray.optString(i, null);
                  JSONObject countJsonx = multiColumnDataObject.getJSONObject(key);
                  JSONArray countArray = new JSONArray();

                  for (int j = 0; j < categoriesArray.length() / keysArray.length(); j++) {
                     if (countJsonx.has(categoriesArray.optString(j, null))) {
                        countArray.put(countJsonx.getJSONObject(categoriesArray.optString(j, null)));
                     } else {
                        countArray.put(new JSONObject());
                     }
                  }

                  dataObjectx.put("name", key);
                  dataObjectx.put("data", countArray);
                  dataArray.put(dataObjectx);
               }

               seriesJSONArray = dataArray;
               xAxisJSON.put("categories", categoriesArray);
               xAxisJSON.put("crosshair", true);
               dataJSON.put("xAxis", xAxisJSON);
            }

            if (graphOptions == ComplianceDataFormatter.GraphOptions.PIE
               || graphOptions == ComplianceDataFormatter.GraphOptions.COLUMN
               || graphOptions == ComplianceDataFormatter.GraphOptions.BAR) {
               seriesInnerJSON.put("data", dataArray);
               if (reportData.has("COLUMN")) {
                  seriesInnerJSON.put("name", reportData.get("COLUMN"));
               } else {
                  seriesInnerJSON.put("name", "");
               }

               seriesInnerJSON.put("colorByPoint", true);
               seriesInnerJSON.put("maxPointWidth", 35);
               if (graphOptions != ComplianceDataFormatter.GraphOptions.PIE) {
                  JSONObject dataLablesJson = new JSONObject();
                  dataLablesJson.put("rotation", -90);
                  dataLablesJson.put("align", "right");
                  dataLablesJson.put("format", "{point.y:.1f}");
                  dataLablesJson.put("y", "10");
                  JSONObject styleJSON = new JSONObject();
                  styleJSON.put("fontSize", "13px");
                  styleJSON.put("fontFamily", "Verdana, sans-serif");
                  styleJSON.put("textOverflow", "ellipsis");
                  dataLablesJson.put("style", styleJSON);
                  seriesInnerJSON.put("dataLabels", dataLablesJson);
               }

               seriesJSONArray.put(seriesInnerJSON);
            }

            if (graphOptions == ComplianceDataFormatter.GraphOptions.COLUMN || graphOptions == ComplianceDataFormatter.GraphOptions.BAR) {
               xAxisJSON.put("type", "category");
               JSONObject lableJson = new JSONObject();
               lableJson.put("rotation", 0);
               JSONObject styleJson = new JSONObject();
               styleJson.put("fontSize", "10px");
               styleJson.put("fontFamily", "Verdana, sans-serif");
               styleJson.put("textOverflow", "ellipsis");
               lableJson.put("style", styleJson);
               xAxisJSON.put("labels", lableJson);
               xAxisJSON.put("categories", categoriesArray);
               dataJSON.put("xAxis", xAxisJSON);
            }

            dataJSON.put("series", seriesJSONArray);
            returnJSON.put("DATA", dataJSON);
            returnJSON.put("NAME", "chart-component");
         }

         if (reportData.has("IS_ON_DEMAND_REPORT_GENERATED")) {
            ComplianceConstants.OnDemandReportStatus onDemandReportStatus = ComplianceConstants.OnDemandReportStatus.NOT_STARTED;
            if (reportData.has("REPORT_STATUS")) {
               String reportStatus = reportData.optString("REPORT_STATUS", null);
               onDemandReportStatus = ComplianceConstants.OnDemandReportStatus.getOnDemandReportStatus(reportStatus.trim());
            }

            if (onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.RUNNING)
               || onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.STARTED)) {
               returnJSON.put("CHECK_FOR_COMPLETION", true);
               returnJSON.put("CHECK_INTERVAL", 5000);
               returnJSON.put(
                  "DATA",
                  "<table><tbody><tr><td height='250'><i class='no-data-icon' style='margin-right:10px'></i></td><td>"
                     + ComplianceUtils.getMessage(locale, onDemandReportStatus.getMessageString())
                     + "</td></tr></tbody></table>"
               );
               returnJSON.put("NAME", "html-component");
            } else if (onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.NOT_STARTED)) {
               returnJSON.put("CHECK_FOR_COMPLETION", false);
               returnJSON.put(
                  "DATA",
                  "<table><tbody><tr><td height=\"250\"><i class=\"no-data-icon\" style=\"margin-right:10px\"></i></td><td>"
                     + ComplianceUtils.getMessage(locale, onDemandReportStatus.getMessageString())
                     + "</td></tr></tbody></table>"
               );
               returnJSON.put("NAME", "html-component");
            } else if (onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.FAILED)
               || onDemandReportStatus.equals(ComplianceConstants.OnDemandReportStatus.COMPLETED)) {
               returnJSON.put("CHECK_FOR_COMPLETION", false);
            }

            returnJSON.put("IS_ON_DEMAND_REPORT", true);
         }

         returnJSON.put("responseType", "JSON");
         returnJSON.put("IS_GRAPH_AVAILABLE", true);
      } catch (Exception var28) {
         LOGGER.log(Level.SEVERE, "Exception in formatGraphData", (Throwable)var28);
      }

      return returnJSON;
   }

   public JSONObject formatReportTableData(JSONObject reportData) {
      return reportData;
   }

   public JSONObject formatReportGraphData(JSONObject reportData, Locale locale) {
      return this.formatGraphData(reportData, locale);
   }

   public Properties formatRequestParameters(JSONObject requestData) throws BaseStatusCode {
      if (requestData.has("VIEW_FIELDS")) {
         try {
            JSONArray viewFields = requestData.getJSONArray("VIEW_FIELDS");
            JSONArray viewFieldsArray = new JSONArray();

            for (int i = 0; i < viewFields.length(); i++) {
               JSONObject viewFieldObject = viewFields.getJSONObject(i);
               viewFieldsArray.put(viewFieldObject.optString("FIELD_NAME", null));
            }

            requestData.put("VIEW_FIELDS", viewFieldsArray);
         } catch (JSONException var6) {
            LOGGER.log(Level.SEVERE, "Exception in formatRequestParameters", (Throwable)var6);
         }
      }

      return new Properties();
   }

   public JSONObject getGraphAlignmentData(ComplianceDataFormatter.GraphOptions graphOptions, ADSResourceBundle adsResourceBundle) {
      JSONObject dataRequiredForGraph = new JSONObject();
      JSONObject creditsJSON = new JSONObject();
      JSONObject titleJSON = new JSONObject();
      JSONObject titleStyleJSON = new JSONObject();
      JSONObject yAxisJSON = new JSONObject();
      JSONObject yAxisTitleJSON = new JSONObject();

      try {
         JSONObject chartJSON = new JSONObject();
         if (graphOptions.equals(ComplianceDataFormatter.GraphOptions.COLUMN) || graphOptions.equals(ComplianceDataFormatter.GraphOptions.BAR)) {
            chartJSON.put("height", "280");
            titleJSON.put("text", "");
            creditsJSON.put("enabled", false);
            dataRequiredForGraph.put("credits", creditsJSON);
            yAxisTitleJSON.put("text", adsResourceBundle.getString("ads.compliance.graph.count"));
            yAxisJSON.put("title", yAxisTitleJSON);
            yAxisJSON.put("min", 0);
            dataRequiredForGraph.put("yAxis", yAxisJSON);
            JSONObject legendJSON = new JSONObject();
            legendJSON.put("enabled", false);
            dataRequiredForGraph.put("legend", legendJSON);
         } else if (graphOptions.equals(ComplianceDataFormatter.GraphOptions.MULTI_BAR)
            || graphOptions.equals(ComplianceDataFormatter.GraphOptions.MULTI_COLUMN)) {
            titleStyleJSON.put("display", "none");
            titleJSON.put("style", titleStyleJSON);
            creditsJSON.put("enabled", false);
            dataRequiredForGraph.put("credits", creditsJSON);
            yAxisTitleJSON.put("text", adsResourceBundle.getString("ads.compliance.graph.count"));
            yAxisJSON.put("gridLineWidth", 0);
            yAxisJSON.put("min", 0);
            yAxisJSON.put("title", yAxisTitleJSON);
            yAxisJSON.put("lineWidth", 1);
            dataRequiredForGraph.put("yAxis", yAxisJSON);
            JSONObject legendJSON = new JSONObject();
            legendJSON.put("symbolHeight", 10);
            legendJSON.put("symbolWidth", 10);
            legendJSON.put("symbolRadius", 0);
            legendJSON.put("x", -20);
            legendJSON.put("y", -100);
            legendJSON.put("floating", false);
            legendJSON.put("itemMarginTop", 5);
            legendJSON.put("itemMarginBottom", 5);
            JSONObject itemStyleJSON = new JSONObject();
            itemStyleJSON.put("squareSymbol", true);
            itemStyleJSON.put("font", "8px");
            itemStyleJSON.put("color", "#000");
            itemStyleJSON.put("fontWeight", "normal");
            legendJSON.put("itemStyle", itemStyleJSON);
            JSONObject itemHiddenStyle = new JSONObject();
            itemHiddenStyle.put("color", "#444");
            legendJSON.put("itemHiddenStyle", itemHiddenStyle);
            dataRequiredForGraph.put("legend", legendJSON);
         }

         if (graphOptions == ComplianceDataFormatter.GraphOptions.MULTI_COLUMN) {
            chartJSON.put("type", "column");
         } else if (graphOptions == ComplianceDataFormatter.GraphOptions.MULTI_BAR) {
            chartJSON.put("type", "bar");
         } else {
            chartJSON.put("type", graphOptions.getValue().toLowerCase());
         }

         if (graphOptions.equals(ComplianceDataFormatter.GraphOptions.PIE)) {
            JSONObject tooltipJSON = new JSONObject();
            tooltipJSON.put("pointFormat", ": {point.y}");
            dataRequiredForGraph.put("tooltip", tooltipJSON);
            chartJSON.put("plotBackgroundColor", "");
            chartJSON.put("plotBorderWidth", "");
            chartJSON.put("plotShadow", false);
            titleJSON.put("text", "");
            JSONObject pie = new JSONObject();
            pie.put("allowPointSelect", true);
            pie.put("cursor", "pointer");
            pie.put("showInLegend", true);
            JSONObject dataLabels = new JSONObject();
            dataLabels.put("enabled", false);
            pie.put("dataLabels", dataLabels);
            JSONObject plotOptions = new JSONObject();
            plotOptions.put("pie", pie);
            dataRequiredForGraph.put("plotOptions", plotOptions);
            JSONObject legendJSON = new JSONObject();
            legendJSON.put("symbolHeight", 10);
            legendJSON.put("symbolWidth", 10);
            legendJSON.put("symbolRadius", 0);
            legendJSON.put("x", -20);
            legendJSON.put("y", -100);
            legendJSON.put("floating", false);
            legendJSON.put("itemMarginTop", 5);
            legendJSON.put("itemMarginBottom", 5);
            JSONObject itemStyleJSON = new JSONObject();
            itemStyleJSON.put("squareSymbol", true);
            itemStyleJSON.put("font", "8px");
            itemStyleJSON.put("color", "#000");
            itemStyleJSON.put("fontWeight", "normal");
            legendJSON.put("itemStyle", itemStyleJSON);
            JSONObject itemHiddenStyle = new JSONObject();
            itemHiddenStyle.put("color", "#444");
            legendJSON.put("itemHiddenStyle", itemHiddenStyle);
            dataRequiredForGraph.put("legend", legendJSON);
         }

         dataRequiredForGraph.put("chart", chartJSON);
         if (graphOptions != ComplianceDataFormatter.GraphOptions.PIE) {
            JSONObject column = new JSONObject();
            column.put("pointPadding", 0.2);
            column.put("borderWidth", 0);
            JSONObject plotOptions = new JSONObject();
            plotOptions.put("column", column);
            dataRequiredForGraph.put("plotOptions", plotOptions);
         }

         dataRequiredForGraph.put("title", titleJSON);
         dataRequiredForGraph.put("chartClickAction", true);
      } catch (JSONException var17) {
         LOGGER.log(Level.SEVERE, "Exception in getGraphAlignmentData", (Throwable)var17);
      }

      return dataRequiredForGraph;
   }

   private void getColorMap(JSONObject requestJSON, HashMap<String, String> responseMap) throws JSONException {
      JSONArray reportArray = requestJSON.optJSONArray("REPORT_LIST");
      if (reportArray != null && reportArray.length() > 0) {
         for (int i = 0; i < reportArray.length(); i++) {
            JSONObject reportData = reportArray.optJSONObject(i);
            if (reportData != null && reportData.has("GRAPH_COLOUR") && reportData.has("REPORT_NAME")) {
               responseMap.put(reportData.optString("REPORT_NAME", ""), reportData.optString("GRAPH_COLOUR", null));
            }
         }
      }
   }

   private JSONObject getChartClickData(JSONObject requestJSON, JSONObject reportJSON) throws JSONException {
      JSONObject chartClickData = new JSONObject();
      chartClickData.put("route", "compliance.reports");
      chartClickData.put(
         "routerParams", new JSONObject().put("policyId", requestJSON.get("POLICY_ID").toString()).put("reportId", reportJSON.get("REPORT_ID").toString())
      );
      return chartClickData;
   }

   public static enum GraphOptions {
      COLUMN("COLUMN"),
      PIE("PIE"),
      MULTI_COLUMN("MULTI_COLUMN"),
      MULTI_BAR("MULTI_BAR"),
      BAR("BAR");

      String value;

      private GraphOptions(String value) {
         this.value = value;
      }

      static ComplianceDataFormatter.GraphOptions getGraphOptions(String value) {
         if (value != null) {
            if (value.equalsIgnoreCase(PIE.getValue())) {
               return PIE;
            }

            if (value.equalsIgnoreCase(BAR.getValue())) {
               return BAR;
            }

            if (value.equalsIgnoreCase(MULTI_COLUMN.getValue())) {
               return MULTI_COLUMN;
            }

            if (value.equalsIgnoreCase(MULTI_BAR.getValue())) {
               return MULTI_BAR;
            }
         }

         return COLUMN;
      }

      String getValue() {
         return this.value;
      }
   }
}
