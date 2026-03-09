package com.manageengine.ads.fw.common.incident.export.design;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.FontSelector;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import com.manageengine.ads.fw.common.export.itext.design.DefaultITextDesign;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentITextDesign extends DefaultITextDesign {
   private int defaultDetailsColumns = 3;
   private ADSResourceBundle resourceBundle;
   public static final String INCIDENT_DETAILS = "details";
   public static final String INCIDENT_DATA = "data";
   public static final String EXPORT_TAB = "tab";
   public static final String PARAMS = "params";
   public static final String WIDTH = "width";
   public static final String DETAIL_FIELDS = "detailFields";
   public static final String FULL_DATA = "fullData";
   public static final String TAB_SPACE = "    ";
   public long exportedCount = 0L;

   @Override
   public void handleCustomItemType(Document document, Font font, ExportItem exportItem, PdfWriter pdfWriter) throws Exception {
      if ("details".equals(exportItem.getType())) {
         this.populateIncidentDetails(document, exportItem, this.defaultDetailsColumns);
      } else if ("data".equals(exportItem.getType())) {
         this.populateIncidentData(document, exportItem);
      }
   }

   protected void populateIncidentData(Document document, ExportItem exportItem) throws Exception {
      DataSource dataSource = exportItem.getDataSource();
      JSONObject paramDetails = exportItem.getParams();
      Map<String, ArrayList<PdfPTable>> fullDataTable = new HashMap<>();

      while (dataSource != null && dataSource.hasNext()) {
         JSONObject nextObj = (JSONObject)dataSource.next();
         String tab = nextObj.getString("tab");
         JSONArray data = nextObj.getJSONArray("data");
         if (data.length() > 0) {
            long exportId = exportItem.getParams().optJSONObject("details").optLong("EXPORT_ID");
            if (this.exportedCount == 0L) {
               this.exportedCount = ObjectFactory.getInstance().getExportAdapter().getCompletedCount(exportId);
            }

            JSONArray paramArr = paramDetails.optJSONArray("params");
            JSONObject widthObj = paramDetails.optJSONObject("width");
            this.addTitle(document, this.getResolvedText(tab));
            int[] widths = new int[paramArr.length()];
            PdfPTable headerTable = new PdfPTable(paramArr.length());
            headerTable.setWidthPercentage(100.0F);
            PdfPTable valueTable = new PdfPTable(paramArr.length());
            valueTable.setWidthPercentage(100.0F);

            for (int j = 0; j < paramArr.length(); j++) {
               String key = paramArr.optString(j);
               widths[j] = this.getCellWidth(key, widthObj);
               if (j == 0 && IncidentITextDesign.ExportType.EVIDENCE.name().equals(tab)) {
                  headerTable.addCell(this.getCell(8, this.getResolvedText(key), new Color(255, 255, 255), new Color(53, 68, 76), 0, null, "profile1"));
               } else {
                  headerTable.addCell(this.getCell(8, this.getResolvedText(key), new Color(255, 255, 255), new Color(53, 68, 76), 0, null));
               }
            }

            headerTable.setWidths(widths);
            headerTable.setSplitLate(false);
            document.add(headerTable);
            valueTable.setWidths(widths);

            for (int i = 0; i < data.length(); i++) {
               JSONObject tabData = data.getJSONObject(i);

               for (int jx = 0; jx < paramArr.length(); jx++) {
                  String key = paramArr.optString(jx);
                  String value = tabData.optString(key).replaceAll("\t", "    ");
                  valueTable.addCell(this.handleValueExport(key, value, tab, tabData, widthObj, i));
               }
            }

            valueTable.setSplitLate(false);
            document.add(valueTable);
            if (IncidentITextDesign.ExportType.EVIDENCE.name().equals(tab)) {
               fullDataTable = this.fillFullData(data, paramDetails, document);
            }

            this.exportedCount++;
            ObjectFactory.getInstance().getExportAdapter().updateExportedEntries(exportId, this.exportedCount);
         }
      }

      this.handleFullData(fullDataTable, document);
   }

   protected Map<String, ArrayList<PdfPTable>> fillFullData(JSONArray data, JSONObject paramDetails, Document document) throws Exception {
      ArrayList<PdfPTable> fullDataTable = new ArrayList<>();

      for (int i = 0; i < data.length(); i++) {
         PdfPTable table = new PdfPTable(2);
         table.setWidthPercentage(100.0F);
         table.setWidths(new float[]{147.5F, 345.0F});
         JSONObject tabData = data.getJSONObject(i);
         JSONArray params = paramDetails.optJSONArray("detailFields");

         for (int j = 0; j < params.length(); j++) {
            String key = params.optString(j);
            String value = tabData.optString(key).replaceAll("\t", "    ");
            table.addCell(this.getCell(this.getResolvedText(key), 1, new Color(228, 228, 228), j == 0 ? tabData.optString("INCIDENT_UUID") : null));
            table.addCell(this.getCell(value, 1, new Color(228, 228, 228)));
         }

         table.setSplitLate(false);
         fullDataTable.add(table);
      }

      Map<String, ArrayList<PdfPTable>> result = new HashMap<>();
      result.put("fullData", fullDataTable);
      return result;
   }

   protected void handleFullData(Map<String, ArrayList<PdfPTable>> fullDataTable, Document document) throws Exception {
      int detailCount = 1;

      for (PdfPTable table : fullDataTable.get("fullData")) {
         document.newPage();
         this.addTitle(document, this.getResolvedText("ads.incident.export.alert_heading") + " " + detailCount++);
         document.add(table);
      }
   }

   protected void populateIncidentDetails(Document document, ExportItem exportItem, int columnLength) throws Exception {
      DataSource dataSource = exportItem.getDataSource();

      while (dataSource != null && dataSource.hasNext()) {
         JSONObject data = (JSONObject)dataSource.next();
         JSONArray keyList = data.optJSONArray("INCIDENT_KEY_LIST");
         List<String> keys = new ArrayList<>();

         for (int i = 0; i < keyList.length(); i++) {
            String key = keyList.optString(i);
            if (data.has(key)) {
               keys.add(key);
               if (keys.size() % columnLength == 0) {
                  this.addDetailsTable(document, keys, data);
                  keys = new ArrayList<>();
               }
            }
         }

         this.addDetailsTable(document, keys, data);
      }
   }

   protected void addDetailsTable(Document document, List<String> keys, JSONObject data) throws Exception {
      int width = 100 / keys.size();
      int[] widths = new int[keys.size()];
      Arrays.fill(widths, width);
      PdfPTable headerTable = new PdfPTable(keys.size());
      headerTable.setWidthPercentage(100.0F);
      headerTable.setWidths(widths);
      PdfPTable valueTable = new PdfPTable(keys.size());
      valueTable.setWidthPercentage(100.0F);
      valueTable.setWidths(widths);

      for (String key : keys) {
         headerTable.addCell(this.getCell(9, this.getResolvedText(key), 15.0F, 5.0F, 0.0F, 2.0F, new Color(102, 102, 102), new Color(243, 245, 249), 0, null));
         if (key.equals("ads.incident.name")) {
            valueTable.addCell(
               this.getCell(1, 1, 9, "", 15.0F, 5.0F, 0.0F, 10.0F, new Color(0, 0, 0), new Color(243, 245, 249), "profile1", null, data.optString(key), 0, null)
            );
         } else {
            valueTable.addCell(this.getCell(9, data.optString(key), 15.0F, 5.0F, 0.0F, 10.0F, new Color(0, 0, 0), new Color(243, 245, 249), 0, null));
         }
      }

      headerTable.completeRow();
      headerTable.setSplitLate(false);
      valueTable.completeRow();
      valueTable.setSplitLate(false);
      document.add(headerTable);
      document.add(valueTable);
   }

   protected PdfPCell getCell(String text) throws Exception {
      return this.getCell(8, text, new Color(0, 0, 0));
   }

   protected PdfPCell getCell(String text, Color bgColor) throws Exception {
      return this.getCell(8, text, new Color(0, 0, 0), bgColor);
   }

   protected PdfPCell getCell(String text, int border, Color borderColor) throws Exception {
      return this.getCell(text, null, border, borderColor);
   }

   protected PdfPCell getCell(String text, int border, Color borderColor, String destination) throws Exception {
      return this.getCell(1, 1, 8, text, 5.0F, 5.0F, 0.0F, 10.0F, new Color(0, 0, 0), null, null, destination, null, border, borderColor);
   }

   protected PdfPCell getCell(String text, Color bgColor, int border, Color borderColor) throws Exception {
      return this.getCell(1, 1, 8, text, 5.0F, 5.0F, 0.0F, 10.0F, new Color(0, 0, 0), bgColor, null, null, null, border, borderColor);
   }

   protected PdfPCell getCell(int fontSize, String text, Color fontColor, Color bgColor, int border, Color borderColor) throws Exception {
      return this.getCell(1, 1, fontSize, text, 5.0F, 5.0F, 0.0F, 10.0F, fontColor, bgColor, null, null, null, border, borderColor);
   }

   protected PdfPCell getCell(int fontSize, String text, Color fontColor, Color bgColor, int border, Color borderColor, String destination) throws Exception {
      return this.getCell(1, 1, fontSize, text, 5.0F, 5.0F, 0.0F, 10.0F, fontColor, bgColor, null, destination, null, border, borderColor);
   }

   protected PdfPCell getCell(int fontSize, String text, Color fontColor) throws Exception {
      return this.getCell(fontSize, text, 5.0F, 5.0F, 0.0F, 10.0F, fontColor);
   }

   protected PdfPCell getCell(int fontSize, String text, Color fontColor, Color bgColor) throws Exception {
      return this.getCell(fontSize, text, 5.0F, 5.0F, 0.0F, 10.0F, fontColor, bgColor);
   }

   protected PdfPCell getCell(int fontSize, String text, float leftPadding, float rightPadding, float topPadding, float bottomPadding, Color fontColor) throws Exception {
      return this.getCell(fontSize, text, leftPadding, rightPadding, topPadding, bottomPadding, fontColor, null, null, null, null);
   }

   protected PdfPCell getCell(
      int fontSize, String text, float leftPadding, float rightPadding, float topPadding, float bottomPadding, Color fontColor, Color bgColor
   ) throws Exception {
      return this.getCell(fontSize, text, leftPadding, rightPadding, topPadding, bottomPadding, fontColor, bgColor, null, null, null);
   }

   protected PdfPCell getCell(
      int fontSize,
      String text,
      float leftPadding,
      float rightPadding,
      float topPadding,
      float bottomPadding,
      Color fontColor,
      Color bgColor,
      int border,
      Color borderColor
   ) throws Exception {
      return this.getCell(1, 1, fontSize, text, leftPadding, rightPadding, topPadding, bottomPadding, fontColor, bgColor, null, null, null, border, borderColor);
   }

   protected PdfPCell getCell(
      int fontSize,
      String text,
      float leftPadding,
      float rightPadding,
      float topPadding,
      float bottomPadding,
      Color fontColor,
      Color bgColor,
      String source,
      String destination,
      String linkText
   ) throws Exception {
      return this.getCell(1, 1, fontSize, text, leftPadding, rightPadding, topPadding, bottomPadding, fontColor, bgColor, source, destination, linkText);
   }

   protected PdfPCell getCell(
      int rowSpan,
      int colSpan,
      int fontSize,
      String text,
      float leftPadding,
      float rightPadding,
      float topPadding,
      float bottomPadding,
      Color fontColor,
      Color bgColor,
      String source,
      String destination,
      String linkText
   ) throws Exception {
      return this.getCell(
         rowSpan, colSpan, fontSize, text, leftPadding, rightPadding, topPadding, bottomPadding, fontColor, bgColor, source, destination, linkText, 1, null
      );
   }

   protected PdfPCell getCell(
      int rowSpan,
      int colSpan,
      int fontSize,
      String text,
      float leftPadding,
      float rightPadding,
      float topPadding,
      float bottomPadding,
      Color fontColor,
      Color bgColor,
      String source,
      String destination,
      String linkText,
      int border,
      Color borderColor
   ) throws Exception {
      PdfPCell cell = new PdfPCell();
      cell.setRowspan(rowSpan);
      cell.setColspan(colSpan);
      FontSelector selector = this.getFontSelector(fontSize, fontColor);
      this.font.setSize(fontSize);
      this.font.setColor(fontColor);
      cell.setPaddingLeft(leftPadding);
      cell.setPaddingRight(rightPadding);
      cell.setPaddingTop(topPadding);
      cell.setPaddingBottom(bottomPadding);
      cell.setHorizontalAlignment(0);
      cell.setVerticalAlignment(5);
      if (border == 0) {
         cell.setBorder(0);
      }

      if (bgColor != null) {
         cell.setBackgroundColor(bgColor);
      }

      if (borderColor != null) {
         cell.setBorderColor(borderColor);
      }

      cell.setLeading(1.0F, 1.5F);
      Paragraph paragraph = new Paragraph(selector.process(text));
      if (source != null || destination != null) {
         if (source != null) {
            selector = this.getFontSelector(fontSize, new Color(20, 135, 182));
            if (linkText == null) {
               linkText = "    #Details";
            }

            text = linkText;
         }

         for (Object chunk : selector.process(text).getChunks()) {
            Chunk link = (Chunk)chunk;
            if (source != null) {
               link.setLocalGoto(source);
            } else {
               link.setLocalDestination(destination);
            }

            paragraph.add(link);
         }
      }

      cell.addElement(paragraph);
      return cell;
   }

   protected PdfPCell handleValueExport(String key, String value, String tab, JSONObject tabData, JSONObject widthObj, int count) throws Exception {
      return this.getCell(value, 1, new Color(228, 228, 228));
   }

   @Override
   public void addTitle(Document document, String title) throws Exception {
      PdfPTable headTable = new PdfPTable(1);
      headTable.setWidthPercentage(100.0F);
      headTable.setWidths(new int[]{100});
      headTable.addCell(this.getCell(9, title, 15.0F, 5.0F, 30.0F, 10.0F, new Color(0, 0, 0), null, 0, null));
      headTable.completeRow();
      document.add(headTable);
   }

   protected String getResolvedText(String text) throws Exception {
      if (this.resourceBundle == null) {
         this.resourceBundle = I18N.getInstance().getBundle();
      }

      return this.resourceBundle.getString(text);
   }

   protected int getCellWidth(String key, JSONObject widthObj) {
      int width = 100;
      if (widthObj != null) {
         width = Integer.parseInt(widthObj.optString(key));
      }

      return width;
   }

   public static enum ExportType {
      EVIDENCE,
      NOTES,
      ACTIVITY;
   }
}
