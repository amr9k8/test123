package com.manageengine.idmf.fw.export;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Logger;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.apache.commons.lang3.StringEscapeUtils;
import org.json.JSONObject;

public class HTMLExporter extends IDMReportExporter {
   private FileWriter fw;
   private BufferedWriter bw;
   private int rowItr = 0;
   private int pageNumber = 0;
   ArrayList<String[]> valuesArray = new ArrayList<>();
   LinkedHashMap<Integer, Integer> colIndexVsWidth = null;
   private static final Logger LOGGER = Logger.getLogger(HTMLExporter.class.getName());

   @Override
   public void onStart(IDMReportExporter.ExportConfig exporter) throws Exception {
      super.onStart(exporter);
      if (exporter.isPasswordProtected) {
         ZipOutputStream zos = new ZipOutputStream(exporter.getOutputStream(), exporter.getPassword().toCharArray());
         zos.putNextEntry(IDMExportUtil.getZipParams(exporter.getReportName(), exporter.getPassword(), exporter.exportType.getFileExtension()));
         this.bw = new BufferedWriter(new OutputStreamWriter(zos));
      } else {
         this.bw = new BufferedWriter(new OutputStreamWriter(exporter.getOutputStream()));
      }

      this.openHtml();
      this.writeTitle();
      this.writeProperties();
      this.drawChart();
   }

   private void drawChart() throws Exception {
      String chartSVG = this.exporter.getChartSVG();
      if (chartSVG != null) {
         chartSVG = chartSVG.replace("â\u0080¦", "...")
            .replace("rgba(249, 249, 249, .85)", "none")
            .replace("rgba(192,192,192,0.0001)", "none")
            .replace("clip-path=\"url(", "clip-path-dummy=\"url(")
            .replace("clip-path='url(", "clip-path-dummy='url(")
            .replace("â\u0080", "");
         this.bw
            .write(
               "<div style=\"width:auto;height: 300px;margin:0 auto;text-align:center ;float:none\" align=\"middle\" class=\"chart\">" + chartSVG + "</div>"
            );
      }
   }

   private void writeProperties() throws IOException, Exception {
      if (this.exporter.headerProperties != null && this.exporter.headerProperties.length() != 0) {
         this.bw.write("<div>");
         this.bw.write("<dl>");

         for (int i = 0; i < this.exporter.headerProperties.length(); i++) {
            JSONObject headerProperty = this.exporter.headerProperties.getJSONObject(i);
            Iterator it = headerProperty.keys();

            while (it.hasNext()) {
               String key = (String)it.next();
               this.bw.write("<dt>" + this.rb.getString(key) + "</dt>");
               this.bw.write("<dd> : " + StringEscapeUtils.escapeHtml4(this.rb.getString(headerProperty.getString(key))) + "</dd>");
            }
         }

         this.bw.write("</dl>");
         this.bw.write("</div>");
      }
   }

   private void writeTitle() throws IOException, Exception {
      this.bw.write("<p class=\"title\">" + this.rb.getString(this.exporter.title) + "</p><br>");
   }

   private void writeHeader() throws IOException, Exception {
      this.bw.write("<tr>");
      this.calculateWidth();

      for (int i = 0; i < this.exporter.exportReportColumns.length(); i++) {
         int width = this.colIndexVsWidth.get(i);
         JSONObject exportColumn = this.exporter.exportReportColumns.getJSONObject(i);
         this.bw.write("<th style=\"width:" + width + "px\">" + this.rb.getString(exportColumn.getString("FIELD_DISPLAY_NAME")) + "</th>");
      }

      this.bw.write("</tr>");
   }

   private void openHtml() throws IOException {
      StringBuilder style = new StringBuilder();
      if (this.exporter.getLogoPath() != null) {
         String logoContent = JRDesignUtil.getBase64Image(this.exporter.getLogoPath());
         style.append(".logo{background:url(").append("data:image/bmp;base64," + logoContent).append(")}\n");
      }

      style.append(
         " body {font-family: \"Open Sans\",Helvetica Neue,Helvetica,Arial,sans-serif; line-height: 1.42857143; color: #000; font-size: 12px; background-color: #fff; width: 100%; } table{display: table; table-layout: fixed; border-collapse: separate; border-spacing: 2px; border-color: grey; border-collapse: collapse; border-spacing: 0; width: 96%; margin:2%; max-width: 96%; margin-bottom: 18px; } th{background: #4d5c64; color: #fff; font-weight: 400; border-width: 0!important; text-align: left; padding: 10px; line-height: 1.6; vertical-align: top; } td {padding: 10px; line-height: 1.6; border-bottom: 1px solid #ddd; word-wrap: break-word;} .page{text-align: center; } .title{text-align: center; font-weight:bold; font-size: 15px; } dt, dd {font-size: 13px; margin-left: 3%; margin-bottom: 10px; } dt { float: left; clear: left; font-weight: bold; width: 10%;} dd { float: left; } .logo{clear: both; float: left; display: block; position: relative; margin:1% 1% 1% 2%;width:200px} .chart{clear: both;float: left;display: block;position: relative; margin: 1% 1% 1% 2%; width: 200px;}"
      );
      this.bw
         .write(
            "<!DOCTYPE html> <html lang=\"en\"><head><meta http-equiv=\"Content-Type\" content=\"text/html; charset=UTF-8\"> <title>"
               + this.exporter.getTitle()
               + "</title> <style>"
               + style
               + "</style> </head> <body>"
         );
      if (this.exporter.getLogoPath() != null) {
         this.bw.write("<div class=\"logo\" style=\"float:none;width:250px;height:50px;background-repeat: no-repeat;background-size: contain;\"></div>");
      }
   }

   @Override
   public void onNext(Object[] values) throws Exception {
      super.onNext(values);
      String[] customValues = this.handleData(values);
      this.valuesArray.add(customValues);
      if (++this.rowItr % 25 == 0) {
         this.printPage();
         this.valuesArray = new ArrayList<>();
      }
   }

   private void printPage() throws Exception {
      this.openTable();
      this.writeHeader();

      for (int i = 0; i < this.valuesArray.size(); i++) {
         String[] values = this.valuesArray.get(i);
         this.bw.write("<tr>");

         for (int j = 0; j < this.exporter.exportReportColumns.length(); j++) {
            this.bw.write(this.getWrappedContent("td", values[j]));
         }

         this.bw.write("</tr>");
      }

      this.closeTable();
      this.setPageNumber();
   }

   private void calculateWidth() throws Exception {
      if (this.colIndexVsWidth == null) {
         this.colIndexVsWidth = JRDesignUtil.calculateWidth(this.exporter.exportReportColumns, 12, this.valuesArray);
      }
   }

   private void openTable() throws IOException {
      if (!this.exporter.excludeLogoInAllHeaders && this.exporter.getLogoPath() != null && this.pageNumber != 0) {
         this.bw.write("<div class=\"logo\" style=\"float:none;width:250px;height:50px;background-repeat: no-repeat;background-size: contain;\"></div>");
      }

      this.bw.write("<table>");
   }

   private void closeTable() throws IOException {
      this.bw.write("</table>");
   }

   @Override
   public void onComplete() throws Exception {
      if (++this.rowItr % 25 != 0) {
         this.printPage();
         this.valuesArray = new ArrayList<>();
      }

      if (this.exporter.isEmpty) {
         IDMExportHandler.fillHTMLNoData(this.bw, this);
      }

      this.closeHtml();
      this.safeClose(this.bw);
      super.onComplete();
   }

   private void setPageNumber() throws IOException {
      this.bw.write(this.getWrappedContent("p", "Page : " + Integer.toString(++this.pageNumber), new HashMap<String, String>() {
         {
            this.put("class", "page");
         }
      }));
      this.bw.write("</br></br></br></br></br>");
   }

   public String getWrappedContent(String tag, String content) {
      return "<" + tag + ">" + StringEscapeUtils.escapeHtml4(content).replaceAll("\\$line_sep\\$", "<br>") + "</" + tag + ">";
   }

   public String getWrappedContent(String tag, String content, Map<String, String> properties) {
      StringBuilder sb = new StringBuilder();
      if (properties != null && !properties.isEmpty()) {
         sb.append("<").append(tag);

         for (Entry<String, String> stringStringEntry : properties.entrySet()) {
            sb.append(" ");
            sb.append(stringStringEntry.getKey()).append("=\"");
            sb.append(stringStringEntry.getValue()).append("\"");
         }

         sb.append(">");
         sb.append(content);
         sb.append("</").append(tag).append(">");
         return sb.toString();
      } else {
         return this.getWrappedContent(tag, content);
      }
   }

   private void closeHtml() throws IOException {
      this.bw.write("</body></html>");
   }
}
