package com.manageengine.ads.fw.common.export.itext.design;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.html.simpleparser.ChainedProperties;
import com.lowagie.text.html.simpleparser.FactoryProperties;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.FontSelector;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPCellEvent;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEvent;
import com.lowagie.text.pdf.PdfWriter;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class DefaultITextDesign implements ITextDesign {
   private static final String REPORT_NAME = "ads.export.reportName";
   private static final String REPORT_GROUP_NAME = "ads.export.reportGroupName";
   private static final String REPORT_CATEGORY_NAME = "ads.export.reportCategoryName";
   private static final String SIDE_HEADER_NAME = "ads.export.sideHeaderName";
   private static final String FOOTER_NAME = "ads.export.footerName";
   private static final String NO_DATA = "ads.export.noData";
   public static final String TABLE_TYPE_LINEAR = "linear";
   public static final String TABLE_TYPE_BILINEAR = "bilinear";
   public static final String PARAM_REPORT_NAME = "reportName";
   public static final String PARAM_REPORT_GROUP_NAME = "reportGroupName";
   public static final String PARAM_REPORT_CATEGORY_NAME = "reportCategoryName";
   public static final String PARAM_INDEX_IMAGE_PATH = "indexImagePath";
   public static final String PARAM_INDEX_TABLE_VALUES = "tableValues";
   public static final String PARAM_INDEX_TOP_TABLE_VALUES = "topTableValues";
   public static final String PARAM_TABLE_TYPE = "tableType";
   public static final String PARAM_HEADERS = "headers";
   public static final String PARAM_ADD_PAGE_BREAK = "addPageBreak";
   public static final String PARAM_PRINT_SIDEHEADER_FOOTER = "ads.export.print_side_header_footer";
   public static final String PARAM_I18N_TABLE_HEADERS = "i18nTableHeaders";
   private static final String SEPERATOR_COLON = ":";
   public Font font = new Font(1);
   private ADSResourceBundle resourceBundle;
   private boolean breakBilinearCellOnLimitExceed = false;
   private int breakBilinearCellExceedLength = 150;
   private List<String> skippableEmptyFields = new ArrayList<>();
   private List<String> formatableHtmlFields = new ArrayList<>();
   private static final Logger LOGGER = Logger.getLogger(DefaultITextDesign.class.getName());
   public static final Pattern HTML_TAGS_SPLIT_PATTERN = Pattern.compile("([^<]*)?(<.*?>.*?</.*?>)?");
   public static final Pattern HTML_TAG_EXTRACT_PATTERN = Pattern.compile("<(.*?)>(.*?)</(.*?)>");

   protected FontSelector getFontSelector(int fontSize, Color color) throws Exception {
      FontSelector selector = null;
      String key = fontSize + "-" + color.getRed() + color.getGreen() + color.getBlue();
      if (!FONT_SELECTOR_MAP.containsKey(key)) {
         selector = new FontSelector();
         Font enFont = new Font(1);
         enFont.setSize(fontSize);
         enFont.setColor(color);
         selector.addFont(enFont);
         String[] fontsList = FONTS.split(",");

         for (int i = 0; i < fontsList.length; i += 2) {
            BaseFont baseFont = BaseFont.createFont(fontsList[i], fontsList[i + 1], true);
            Font font = new Font(baseFont);
            font.setSize(fontSize);
            font.setColor(color);
            selector.addFont(font);
         }

         FONT_SELECTOR_MAP.put(key, selector);
      } else {
         selector = (FontSelector)FONT_SELECTOR_MAP.get(key);
      }

      return selector;
   }

   @Override
   public PdfPageEvent getPageEventHandler(JSONObject params) {
      return new DefaultPageEventHandler(this.font, params.optString("reportName"));
   }

   @Override
   public void fillIndexPage(Document document, PdfWriter pdfWriter, JSONObject indexParams) throws Exception {
      document.newPage();
      PdfContentByte canvas = pdfWriter.getDirectContent();
      canvas.saveState();
      PdfPTable headTable = new PdfPTable(3);
      headTable.setTotalWidth(document.getPageSize().getWidth() - 250.0F - 20.0F);
      headTable.setWidths(new int[]{60, 10, 120});
      headTable.addCell(this.getCellForIndexPage(this.i18nText("ads.export.reportName")));
      headTable.addCell(this.getCellForIndexPage(":"));
      headTable.addCell(this.getCellForIndexPage(indexParams.optString("reportName")));
      if (indexParams.has("reportGroupName")) {
         headTable.addCell(this.getCellForIndexPage(this.i18nText("ads.export.reportGroupName")));
         headTable.addCell(this.getCellForIndexPage(" : "));
         headTable.addCell(this.getCellForIndexPage(indexParams.optString("reportGroupName")));
      }

      if (indexParams.has("reportCategoryName")) {
         headTable.addCell(this.getCellForIndexPage(this.i18nText("ads.export.reportCategoryName")));
         headTable.addCell(this.getCellForIndexPage(" : "));
         headTable.addCell(this.getCellForIndexPage(indexParams.optString("reportCategoryName")));
      }

      JSONArray topRows = indexParams.optJSONArray("topTableValues");
      if (topRows != null) {
         this.addRows(topRows, headTable);
      }

      headTable.completeRow();
      headTable.writeSelectedRows(0, -1, 250.0F, 700.0F, canvas);
      if (indexParams.optBoolean("ads.export.print_side_header_footer")) {
         PdfPTable sideHeadTable = new PdfPTable(1);
         sideHeadTable.setTotalWidth(136.0F);
         sideHeadTable.setWidths(new int[]{66});
         PdfPCell sideTableCell = this.getCellForSideHeader(this.i18nText("ads.export.sideHeaderName"));
         sideTableCell.setFixedHeight(document.getPageSize().getHeight() - 80.0F);
         sideHeadTable.addCell(sideTableCell);
         sideHeadTable.completeRow();
         sideHeadTable.writeSelectedRows(0, -1, 22.0F, document.getPageSize().getHeight() - 40.0F, canvas);
         PdfPTable footerTable = new PdfPTable(1);
         footerTable.setTotalWidth(document.getPageSize().getWidth() - 60.0F);
         footerTable.setWidths(new int[]{300});
         footerTable.addCell(this.getCellForFooter(this.i18nText("ads.export.footerName")));
         footerTable.completeRow();
         footerTable.writeSelectedRows(0, -1, 30.0F, 57.0F + footerTable.getRowHeight(0), canvas);
      }

      if (indexParams.has("tableValues")) {
         JSONArray tableValues = indexParams.optJSONArray("tableValues");
         if (tableValues != null && tableValues.length() > 0) {
            PdfPTable table = new PdfPTable(3);
            table.setTotalWidth(document.getPageSize().getWidth() - 250.0F - 20.0F);
            table.setWidths(new int[]{40, 4, 116});
            this.addRows(tableValues, table);
            table.completeRow();
            table.writeSelectedRows(0, -1, 250.0F, 300.0F, canvas);
         }
      }

      canvas.restoreState();
      Image image = Image.getInstance(indexParams.optString("indexImagePath"));
      image.setAlignment(1);
      image.scaleAbsolute(document.getPageSize().getWidth() - 60.0F, document.getPageSize().getHeight() - 80.0F);
      document.add(image);
   }

   @Override
   public void addTitle(Document document, ExportItem exportItem, PdfWriter pdfWriter) throws Exception {
      if ("ITEM_IMAGE".equals(exportItem.getType())) {
         float y = pdfWriter.getVerticalPosition(false);
         if (y - 280.0F - 50.0F - 56.0F < 0.0F) {
            document.newPage();
         }
      }

      this.addTitle(document, exportItem.getTitle());
   }

   public void addRows(JSONArray tableValues, PdfPTable table) throws Exception {
      for (int i = 0; i < tableValues.length(); i++) {
         JSONObject keyValuePair = tableValues.getJSONObject(i);
         String key = (String)keyValuePair.keys().next();
         if (key != null) {
            table.addCell(this.getCellForIndexPage(key));
            table.addCell(this.getCellForIndexPage(":"));
            table.addCell(this.getCellForIndexPage(keyValuePair.optString(key)));
         }
      }
   }

   @Override
   public void addTitle(Document document, String title) throws Exception {
      PdfPTable headTable = new PdfPTable(1);
      headTable.setWidthPercentage(100.0F);
      headTable.setWidths(new int[]{100});
      headTable.addCell(this.getHeaderCell(10, title));
      headTable.completeRow();
      document.add(headTable);
      this.addNewLine(document);
   }

   @Override
   public void addImageToDocument(Document document, PdfWriter pdfWriter, java.awt.Image inputImage, JSONObject params) throws Exception {
      float y = pdfWriter.getVerticalPosition(false);
      if (y - 280.0F - 50.0F < 0.0F) {
         document.newPage();
      }

      Image image = Image.getInstance(inputImage, Color.YELLOW);
      image.setAlignment(1);
      image.scaleAbsolute(400.0F, 280.0F);
      document.add(image);
      if (params != null && params.optBoolean("addPageBreak")) {
         document.newPage();
      } else {
         this.addNewLine(document);
      }
   }

   @Override
   public PdfPTable initNewTable(Document document, JSONObject params) throws Exception {
      String tableType = params.optString("tableType", "linear");
      if ("linear".equals(tableType)) {
         JSONObject headers = params.optJSONObject("headers");
         PdfPTable pdfPTable = new PdfPTable(headers.length() + 1);
         pdfPTable.setWidthPercentage(100.0F);
         int[] widths = new int[headers.length() + 1];
         widths[0] = 5;
         PdfPCell cell = this.getHeaderCell(5, "#");
         cell.setBorderWidthLeft(0.0F);
         cell.setHorizontalAlignment(1);
         pdfPTable.addCell(cell);

         for (int i = 1; i <= headers.length(); i++) {
            widths[i] = 95 / headers.length();
            String key = headers.optString(String.valueOf(i));
            if (params.optBoolean("i18nTableHeaders", true)) {
               key = this.i18nText(key.toUpperCase());
            }

            cell = this.getHeaderCell(8, key);
            if (i == headers.length() - 1) {
               cell.setBorderWidthRight(0.0F);
            }

            pdfPTable.addCell(cell);
         }

         pdfPTable.setSplitLate(false);
         pdfPTable.completeRow();
         pdfPTable.setWidths(widths);
         pdfPTable.setHeaderRows(1);
         return pdfPTable;
      } else {
         return null;
      }
   }

   @Override
   public void populateTable(PdfPTable table, Document document, PdfWriter pdfWriter, JSONObject params, int index, JSONObject values) throws Exception {
      String tableType = params.optString("tableType", "linear");
      JSONObject headers = params.optJSONObject("headers");
      if ("linear".equals(tableType)) {
         this.handleLinearTable(document, table, index, headers, values);
      } else if ("bilinear".equals(tableType)) {
         this.handleBilinearTable(document, index, headers, values, params);
      }
   }

   @Override
   public void completeTable(PdfPTable table, Document document, PdfWriter pdfWriter, JSONObject params) throws Exception {
      if (table != null) {
         document.add(table);
         table.flushContent();
         pdfWriter.flush();
      }

      if (params.optBoolean("addPageBreak")) {
         document.newPage();
      } else {
         this.addNewLine(document);
      }
   }

   @Override
   public void fillWithNoData(Document document) throws Exception {
      Font font = this.getFont();
      font.setSize(20.0F);
      font.setColor(new Color(199, 7, 7));
      Paragraph paragraph = new Paragraph("\n\n" + this.i18nText("ads.export.noData") + "\n\n", font);
      paragraph.setAlignment(1);
      document.add(paragraph);
   }

   @Override
   public void setFont(Font font) {
      this.font = font;
   }

   @Override
   public Font getFont() {
      return this.font.getBaseFont() != null ? new Font(this.font.getBaseFont()) : FontFactory.getFont(this.font.getFamilyname());
   }

   @Override
   public void handleCustomItemType(Document document, Font font, ExportItem exportItem, PdfWriter pdfWriter) throws Exception {
   }

   public void handleLinearTable(Document document, PdfPTable table, int index, JSONObject headers, JSONObject values) throws Exception {
      PdfPCell cell = this.getValueCell(5, String.valueOf(index));
      cell.setHorizontalAlignment(1);
      table.addCell(cell);

      for (int i = 1; i <= headers.length(); i++) {
         table.addCell(this.getValueCell(8, values.optString(headers.getString(String.valueOf(i)))));
      }

      table.completeRow();
      document.add(table);
      table.flushContent();
   }

   public void handleBilinearTable(Document document, int index, JSONObject headers, JSONObject values, JSONObject params) throws Exception {
      PdfPTable table = new PdfPTable(5);
      table.setWidthPercentage(100.0F);
      table.setWidths(new int[]{6, 9, 35, 15, 35});
      PdfPCell cell = this.getHeaderCell(5, String.valueOf(index));
      cell.setHorizontalAlignment(1);
      cell.setBorderWidthTop(0.0F);
      cell.setBorderWidthLeft(0.0F);
      table.addCell(cell);
      int availableCols = 4;

      for (int pos = 1; pos <= headers.length(); pos++) {
         String key = headers.optString(String.valueOf(pos));
         String value = values.optString(key);
         if (!value.isEmpty() && !value.equalsIgnoreCase("-") || !this.skippableEmptyFields.contains(key)) {
            String text = key;
            if (params.optBoolean("i18nTableHeaders", true)) {
               text = this.i18nText(key.toUpperCase());
            }

            cell = this.getHeaderCell(8, text);
            cell.setBorderWidthLeft(0.0F);
            cell.setBorderWidthTop(0.0F);
            cell.setBorderWidthBottom(pos == headers.length() - 1 ? 0.0F : 1.0F);
            table.addCell(cell);
            availableCols -= cell.getColspan();
            if (this.formatableHtmlFields.contains(key)) {
               cell = this.getFormattedCell(value);
            } else {
               cell = this.getValueCell(8, value);
            }

            if (this.breakBilinearCellOnLimitExceed) {
               JSONObject limitExceedStatus = this.getLimitExceedStatus(pos, headers, values);
               cell.setColspan(this.calculateColSpanValue(availableCols, limitExceedStatus));
            } else if (pos == headers.length()) {
               cell.setColspan(availableCols);
            }

            table.addCell(cell);
            availableCols -= cell.getColspan();
            if (availableCols == 0) {
               table.completeRow();
               document.add(table);
               table.flushContent();
               table = new PdfPTable(4);
               table.setWidthPercentage(100.0F);
               table.setWidths(new int[]{15, 35, 15, 35});
               availableCols = 4;
            }
         }
      }

      table.setSplitLate(false);
      table.completeRow();
      document.add(table);
      table.flushContent();
      this.addNewLine(document);
   }

   private PdfPCell getFormattedCell(String value) throws Exception {
      FactoryProperties factoryProperties = new FactoryProperties();
      ChainedProperties chainedProperties = new ChainedProperties();
      chainedProperties.addToChain("size", new HashMap<>(Collections.singletonMap("size", "8.0")));
      PdfPCell cell = this.getValueCell(8, "");
      List<StringBuffer> splitStrings = this.getHtmlTagSplitStrings(value);
      Paragraph para = FactoryProperties.createParagraph(chainedProperties);

      for (StringBuffer text : splitStrings) {
         String propertyKey = this.getStyleProp(text, chainedProperties);
         Chunk chunk = factoryProperties.createChunk(text.toString(), chainedProperties);
         para.add(chunk);
         if (!propertyKey.isEmpty()) {
            chainedProperties.removeChain(propertyKey);
         }
      }

      cell.addElement(para);
      return cell;
   }

   private String getStyleProp(StringBuffer text, ChainedProperties chainedProperties) {
      Matcher matcher = HTML_TAG_EXTRACT_PATTERN.matcher(text);
      String tag = "";
      String propertyKey = "";
      if (matcher.find() && matcher.group(1).equalsIgnoreCase(matcher.group(3))) {
         tag = matcher.group(1).toUpperCase();
         text.replace(0, text.length(), matcher.group(2));
      }

      switch (tag) {
         case "STRONG":
         case "B":
            propertyKey = "b";
            break;
         case "I":
            propertyKey = "i";
            break;
         case "U":
            propertyKey = "u";
            break;
         case "S":
            propertyKey = "s";
      }

      if (!propertyKey.isEmpty()) {
         chainedProperties.addToChain(propertyKey, new HashMap(Collections.singletonMap(propertyKey, null)));
      }

      return propertyKey;
   }

   private List<StringBuffer> getHtmlTagSplitStrings(String value) {
      Matcher matcher = HTML_TAGS_SPLIT_PATTERN.matcher(value);
      List<StringBuffer> splitStrings = new ArrayList<>();

      while (matcher.find()) {
         for (int i = 1; i <= matcher.groupCount(); i++) {
            String chunk = matcher.group(i);
            if (chunk != null && !chunk.isEmpty()) {
               splitStrings.add(new StringBuffer(chunk));
            }
         }
      }

      return splitStrings;
   }

   private int calculateColSpanValue(int availableCols, JSONObject limitExceedStatus) {
      int colSpanValue = 1;
      if (limitExceedStatus.optBoolean("currentCell")) {
         colSpanValue = 3;
      } else if (limitExceedStatus.optBoolean("nextCell") || limitExceedStatus.optBoolean("isLastCell")) {
         colSpanValue = availableCols;
      }

      return colSpanValue;
   }

   private JSONObject getLimitExceedStatus(int currentPosition, JSONObject headers, JSONObject values) {
      JSONObject limitExceedStatus = new JSONObject();
      limitExceedStatus.put("currentCell", values.optString(headers.optString(String.valueOf(currentPosition))).length() > this.breakBilinearCellExceedLength);
      if (currentPosition < values.length()) {
         String nextCellHeader = headers.optString(String.valueOf(currentPosition + 1));
         String nextCellValue = values.optString(nextCellHeader);
         int i = 2;

         Boolean isLastCell;
         for (isLastCell = headers.length() == currentPosition;
            this.skippableEmptyFields.contains(nextCellHeader) && (nextCellValue.isEmpty() || nextCellValue.equalsIgnoreCase("-"));
            i++
         ) {
            if (currentPosition + i > values.length()) {
               isLastCell = true;
               break;
            }

            nextCellHeader = headers.optString(String.valueOf(currentPosition + i));
            nextCellValue = values.optString(nextCellHeader);
         }

         limitExceedStatus.put("isLastCell", isLastCell);
         limitExceedStatus.put("nextCell", nextCellValue.length() > this.breakBilinearCellExceedLength);
      } else {
         limitExceedStatus.put("isLastCell", true);
      }

      return limitExceedStatus;
   }

   public String i18nText(String text) throws Exception {
      if (this.resourceBundle == null) {
         this.resourceBundle = I18N.getInstance().getBundle();
      }

      return this.resourceBundle.handleGetObject(text).toString();
   }

   protected void addNewLine(Document document) throws DocumentException {
      document.add(new Paragraph("\n"));
   }

   private PdfPCell getCellForSideHeader(String text) {
      PdfPCell cell = new PdfPCell();
      Font font1 = this.getFont();
      font1.setSize(66.0F);
      font1.setColor(163, 172, 179);
      font1.setStyle(1);
      cell.setPhrase(new Phrase(text, font1));
      cell.setBorder(0);
      cell.setHorizontalAlignment(1);
      cell.setVerticalAlignment(5);
      cell.setRotation(90);
      return cell;
   }

   private PdfPCell getCellForFooter(String text) {
      PdfPCell cell = new PdfPCell();
      Font font1 = this.getFont();
      font1.setSize(9.0F);
      font1.setColor(0, 0, 0);
      cell.setPhrase(new Phrase(text, font1));
      cell.setBorder(0);
      cell.setHorizontalAlignment(2);
      cell.setVerticalAlignment(5);
      cell.setPaddingRight(15.0F);
      return cell;
   }

   protected PdfPCell getCellForIndexPage(String text) throws Exception {
      PdfPCell cell = new PdfPCell();
      FontSelector selector = this.getFontSelector(9, new Color(0, 0, 0));
      cell.setBorder(0);
      cell.setMinimumHeight(20.0F);
      cell.setLeading(1.0F, 1.5F);
      cell.setHorizontalAlignment(0);
      cell.setVerticalAlignment(1);
      Paragraph paragraph = new Paragraph(selector.process(text));
      cell.addElement(paragraph);
      return cell;
   }

   protected PdfPCell getHeaderCell(int fontSize, String text) throws Exception {
      return this.getCell(true, fontSize, text);
   }

   protected PdfPCell getValueCell(int fontSize, String text) throws Exception {
      return this.getCell(false, fontSize, text);
   }

   private PdfPCell getCell(boolean isHeader, int fontSize, String text) throws Exception {
      PdfPCell cell = new PdfPCell();
      FontSelector selector = this.getFontSelector(fontSize, new Color(0, 0, 0));
      cell.setPhrase(selector.process(text));
      cell.setBorderColor(new Color(200, 200, 200));
      if (isHeader) {
         cell.setBackgroundColor(new Color(213, 213, 213));
         cell.setCellEvent(new DefaultITextDesign.CustomHeaderBorder());
      }

      cell.setLeading(1.0F, 1.5F);
      cell.setPadding(5.0F);
      cell.setPaddingTop(0.0F);
      cell.setHorizontalAlignment(0);
      cell.setVerticalAlignment(5);
      return cell;
   }

   public void fillTitlePage(Document document, PdfWriter pdfWriter, JSONObject indexParams, String destination, String[] title) throws Exception {
      document.newPage();
      PdfContentByte canvas = pdfWriter.getDirectContent();
      canvas.saveState();
      this.setPageTitle(document, canvas, destination, title);
      if (indexParams.has("tableValues")) {
         JSONArray tableValues = indexParams.optJSONArray("tableValues");
         if (tableValues != null && tableValues.length() > 0) {
            PdfPTable table = new PdfPTable(3);
            table.setTotalWidth(document.getPageSize().getWidth() - 250.0F - 20.0F);
            table.setWidths(new int[]{40, 4, 116});
            this.addRows(tableValues, table);
            table.completeRow();
            table.writeSelectedRows(0, -1, 60.0F, 540.0F, canvas);
         }
      }

      canvas.restoreState();
      Image image = Image.getInstance(indexParams.optString("indexImagePath"));
      image.setAlignment(1);
      image.scaleAbsolute(document.getPageSize().getWidth() - 60.0F, document.getPageSize().getHeight() - 80.0F);
      document.add(image);
   }

   public void setPageTitle(Document document, PdfContentByte canvas, String destination, String[] text) throws Exception {
      if (text.length > 0) {
         PdfPTable table = new PdfPTable(1);
         table.setTotalWidth(document.getPageSize().getWidth() - 100.0F - 20.0F);
         Paragraph paragraph = new Paragraph();
         PdfPCell cell = new PdfPCell();
         cell.setBorder(0);
         cell.setMinimumHeight(20.0F);
         cell.setLeading(1.0F, 1.5F);
         cell.setHorizontalAlignment(0);
         cell.setVerticalAlignment(1);
         Font font = this.getFont();
         font.setSize(30.0F);
         font.setColor(new Color(61, 126, 160));
         Chunk textChunk;
         if (destination == null) {
            textChunk = new Chunk(this.i18nText(text[0]) + " ", font);
         } else {
            textChunk = new Chunk(this.i18nText(text[0]) + " ", font);
            textChunk.setLocalDestination(destination);
         }

         paragraph.add(textChunk);
         if (text.length > 1) {
            for (int i = 1; i < text.length; i++) {
               font = this.getFont();
               font.setSize(30.0F);
               font.setColor(new Color(53, 68, 76));
               textChunk = new Chunk(this.i18nText(text[i]) + " ", font);
               paragraph.add(textChunk);
            }
         }

         font = this.getFont();
         font.setSize(30.0F);
         font.setColor(new Color(226, 153, 17));
         textChunk = new Chunk("|", font);
         paragraph.add(textChunk);
         cell.addElement(paragraph);
         table.addCell(cell);
         table.completeRow();
         table.writeSelectedRows(0, -1, 57.0F, 585.0F, canvas);
      }
   }

   public void setBreakBilinearCellOnLimitExceed(boolean breakBilinearCellOnLimitExceed) {
      this.breakBilinearCellOnLimitExceed = breakBilinearCellOnLimitExceed;
   }

   public void setBreakBilinearCellExceedLength(int breakBilinearCellExceedLength) {
      this.breakBilinearCellExceedLength = breakBilinearCellExceedLength;
   }

   public void addSkippableEmptyFields(List<String> skippableEmptyFields) {
      this.skippableEmptyFields.addAll(skippableEmptyFields);
   }

   public void addFormatableHtmlFields(List<String> formatableHtmlFields) {
      this.formatableHtmlFields.addAll(formatableHtmlFields);
   }

   public class CustomHeaderBorder implements PdfPCellEvent {
      public void cellLayout(PdfPCell pdfPCell, Rectangle rectangle, PdfContentByte[] pdfContentBytes) {
         PdfContentByte canvas = pdfContentBytes[2];
         canvas.saveState();
         canvas.setColorStroke(new Color(255, 255, 255));
         float width = 0.5F;
         canvas.setLineWidth(width);
         canvas.moveTo(rectangle.getRight() - width, rectangle.getTop() - width);
         canvas.lineTo(rectangle.getLeft() + width, rectangle.getTop() - width);
         canvas.moveTo(rectangle.getRight() - width, rectangle.getBottom() + width);
         canvas.lineTo(rectangle.getLeft() + width, rectangle.getBottom() + width);
         canvas.moveTo(rectangle.getRight() - width, rectangle.getTop() - width);
         canvas.lineTo(rectangle.getRight() - width, rectangle.getBottom() + width);
         canvas.moveTo(rectangle.getLeft() + width, rectangle.getTop() - width);
         canvas.lineTo(rectangle.getLeft() + width, rectangle.getBottom() + width);
         canvas.stroke();
         canvas.restoreState();
      }
   }
}
