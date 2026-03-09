package com.manageengine.ads.fw.common.compliance.export.design;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Image;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.FontSelector;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEvent;
import com.lowagie.text.pdf.PdfWriter;
import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.export.itext.ExportItem;
import com.manageengine.ads.fw.common.export.itext.datasource.ListDataSource;
import com.manageengine.ads.fw.common.export.itext.design.DefaultITextDesign;
import com.manageengine.ads.fw.common.export.itext.design.DefaultPageEventHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.security.SecurityConstants;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceAnalyzerItextDesign extends DefaultITextDesign {
   private Font pdfFont;
   public static final String STATUS_MANUAL_VERIFICATION = "ads.common.status.manual_verification";
   public static final String SOURCES_FAILED = "ads.compliance.failed_source";
   public static final String SOURCES_NOT_VERIFIED = "ads.compliance.analyzer.status.unable_to_verify";
   public static final Color SOURCE_BG_COLOR = new Color(247, 249, 250);
   public HashMap<String, BufferedImage> imageCache;
   public static final Color BACKGROUND_COLOR = new Color(242, 242, 242);
   private final Locale locale;
   public static String defaultFont = "Helvetica";
   private final ADSResourceBundle resourceBundle;
   private static String iconsPath;
   private static final Logger LOGGER = Logger.getLogger(ComplianceAnalyzerItextDesign.class.getName());
   private static ArrayList<com.lowagie.text.Font> baseFonts;
   private static ArrayList<com.lowagie.text.Font> baseBoldFonts;
   private HashMap<String, FontSelector> fontSelectorCache = new HashMap<>();

   public ComplianceAnalyzerItextDesign(Locale locale) throws Exception {
      this.locale = locale;
      this.resourceBundle = I18N.getInstance().getBundle(this.locale);

      try {
         iconsPath = ObjectFactory.getServiceProperty(
            "ads.compliance.export.icons.path",
            "webapps" + File.separator + "ads" + File.separator + "images" + File.separator + "adsf" + File.separator + "compliance"
         );
         this.imageCache = new HashMap<>();
         this.imageCache.put(ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getDisplayText(), this.getImageFromPath("status-success.png"));
         this.imageCache.put(ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getDisplayText(), this.getImageFromPath("status-failed.png"));
         this.imageCache
            .put(ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getDisplayText(), this.getImageFromPath("status-unable-to-verify.png"));
         this.imageCache.put(ComplianceAnalyzerConstants.ResponseStatusCode.ATTENTION.getDisplayText(), this.getImageFromPath("status-attention.png"));
         this.imageCache
            .put(ComplianceAnalyzerConstants.ResponseStatusCode.MANUAL_VERIFICATION.getDisplayText(), this.getImageFromPath("status-manual-verification.png"));
         this.imageCache.put("ads.compliance.failed_source", this.getImageFromPath("sources-failed.png"));
         this.imageCache.put("ads.compliance.analyzer.status.unable_to_verify", this.getImageFromPath("sources-attention.png"));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception While Initializing Compliance Design for Export ", (Throwable)var3);
      }

      this.checkAndUpdateFonts();
   }

   private BufferedImage getImageFromPath(String fileName) throws IOException, BaseStatusCode {
      File file = SecurityFileUtil.getFile(
         System.getProperty("server.home") + File.separator + iconsPath + File.separator + fileName, SecurityConstants.WHITELISTEDPATHS
      );
      return file.exists() && file.canRead() ? ImageIO.read(file) : new BufferedImage(10, 10, 2);
   }

   @Override
   public void handleCustomItemType(Document document, com.lowagie.text.Font font, ExportItem exportItem, PdfWriter pdfWriter) throws Exception {
      if (exportItem.getType().equalsIgnoreCase("COMPLIANCE_HEADER")) {
         this.handleComplianceHeader(document, exportItem);
      } else if (exportItem.getType().equalsIgnoreCase("COMPLIANCE_ACT")) {
         this.handleComplianceAct(document, exportItem, pdfWriter);
      } else if (exportItem.getType().equalsIgnoreCase("COMPLIANCE_REPORT")) {
         this.handleComplianceReport(document, exportItem, pdfWriter);
      }
   }

   private void handleComplianceReport(Document document, ExportItem exportItem, PdfWriter pdfWriter) throws Exception {
      JSONObject exportParams = exportItem.getParams();
      float y = pdfWriter.getVerticalPosition(false);
      if (y - 50.0F - 130.0F < 0.0F) {
         document.newPage();
      }

      String title = exportParams.getString("TITLE");
      String titleLink = exportParams.getString("TITLE_LINK");
      boolean needBackground = exportParams.optBoolean("TITLE_BACKGROUND", true);
      this.addHeading(document, title, needBackground, titleLink, titleLink != null);
      JSONArray reportWarnings = exportParams.optJSONArray("WARNINGS");
      HashMap<String, String> unavailableProductMap = new HashMap<>();
      ArrayList<Long> componentNotAvailableList = new ArrayList<>();
      List overviewGeneratedGroups = JSONUtil.convertJSONArrayToList(exportParams.getJSONArray("OVERVIEW_GROUPS"));
      if (!JSONUtil.isNullOrEmpty(reportWarnings)) {
         for (int warningIndex = 0; warningIndex < reportWarnings.length(); warningIndex++) {
            JSONObject warningDetails = reportWarnings.optJSONObject(warningIndex).optJSONObject("deviceNotAvailable");
            if (warningDetails != null && warningDetails.has("displayText") && warningDetails.has("PRODUCT_ID")) {
               String displayText = this.resourceBundle.getString(warningDetails.getString("displayText"));
               unavailableProductMap.put(warningDetails.get("PRODUCT_ID").toString() + ComplianceUtils.getCriteriaName(warningDetails), displayText);
            } else if (warningDetails != null && !JSONUtil.isNullOrEmpty(warningDetails.optJSONObject("PRODUCTS"))) {
               JSONObject productVsStatusObject = warningDetails.getJSONObject("PRODUCTS");

               for (String productID : productVsStatusObject.keySet()) {
                  unavailableProductMap.put(productID, productVsStatusObject.getString(productID));
               }
            }

            warningDetails = reportWarnings.optJSONObject(warningIndex).optJSONObject("componentNotAvailable");
            if (warningDetails != null && !JSONUtil.isNullOrEmpty(warningDetails.optJSONArray("products"))) {
               JSONArray products = warningDetails.getJSONArray("products");

               for (int productIndex = 0; productIndex < products.length(); productIndex++) {
                  componentNotAvailableList.add(products.getJSONObject(productIndex).getLong("PRODUCT_ID"));
               }
            }
         }
      }

      ListDataSource listDataSource = (ListDataSource)exportItem.getDataSource();
      PdfPTable pdfPTable = new PdfPTable(2);
      pdfPTable.setWidthPercentage(100.0F);
      pdfPTable.setWidths(new int[]{5, 100});
      pdfPTable.addCell(
         this.getCell(
            0,
            MessageFormat.format(this.resourceBundle.getString("ads.compliance.reports_to_verified"), listDataSource.getTotalCount()),
            10,
            -1,
            true,
            0.0F,
            10.0F,
            10.0F,
            0.0F,
            0,
            new Color(51, 68, 75),
            Color.WHITE,
            2,
            null,
            null,
            true,
            true,
            true,
            true,
            -1.0F,
            false
         )
      );
      pdfPTable.completeRow();
      document.add(pdfPTable);

      while (listDataSource.hasNext()) {
         pdfPTable = new PdfPTable(4);
         pdfPTable.setWidthPercentage(100.0F);
         pdfPTable.setWidths(new int[]{5, 50, 5, 50});
         JSONObject groupData = (JSONObject)listDataSource.next();
         String groupName = groupData.getString("GROUP_NAME").trim();
         String criteria = groupData.getString("CRITERIA_NAME");
         Long productID = groupData.getLong("PRODUCT_ID");
         pdfPTable.addCell(
            this.getCell(
               0,
               groupName,
               10,
               -1,
               false,
               0.0F,
               overviewGeneratedGroups.contains(groupName) ? 5.0F : 0.0F,
               10.0F,
               0.0F,
               0,
               Color.WHITE,
               new Color(0, 158, 254),
               4,
               groupName,
               "back_link_" + groupName,
               true,
               true,
               true,
               false,
               1.0F,
               overviewGeneratedGroups.contains(groupName)
            )
         );
         pdfPTable.completeRow();
         if (unavailableProductMap.containsKey(productID + criteria)) {
            pdfPTable.addCell(
               this.getCell(
                  0,
                  "(" + unavailableProductMap.get(productID + criteria) + ")",
                  8,
                  -1,
                  false,
                  0.0F,
                  5.0F,
                  10.0F,
                  0.0F,
                  0,
                  Color.WHITE,
                  Color.GRAY,
                  4,
                  null,
                  null,
                  true,
                  true,
                  false,
                  false,
                  0.0F,
                  false
               )
            );
            pdfPTable.completeRow();
         } else if (unavailableProductMap.containsKey(productID.toString())) {
            pdfPTable.addCell(
               this.getCell(
                  0,
                  "(" + unavailableProductMap.get(productID.toString()) + ")",
                  8,
                  -1,
                  false,
                  0.0F,
                  5.0F,
                  10.0F,
                  0.0F,
                  0,
                  Color.WHITE,
                  Color.GRAY,
                  4,
                  null,
                  null,
                  true,
                  true,
                  false,
                  false,
                  0.0F,
                  false
               )
            );
            pdfPTable.completeRow();
         } else if (componentNotAvailableList.contains(productID)) {
            pdfPTable.addCell(
               this.getCell(
                  0,
                  "("
                     + CommonUtil.getProductDisplayName(productID)
                     + " "
                     + this.resourceBundle.getString("ads.compliance.report.product_should_be_integrated")
                     + ")",
                  8,
                  -1,
                  false,
                  0.0F,
                  5.0F,
                  10.0F,
                  0.0F,
                  0,
                  Color.WHITE,
                  Color.GRAY,
                  4,
                  null,
                  null,
                  true,
                  true,
                  false,
                  false,
                  0.0F,
                  false
               )
            );
            pdfPTable.completeRow();
         }

         JSONArray reportList = groupData.getJSONArray("REPORT_LIST");

         for (int reportIndex = 0; reportIndex < reportList.length(); reportIndex++) {
            JSONObject reportObject = reportList.getJSONObject(reportIndex);
            boolean isLastRow = reportList.length() / 2 + reportList.length() % 2 == (reportIndex + 1) / 2 + (reportIndex + 1) % 2;
            pdfPTable.addCell(
               this.getCell(
                  0,
                  "-",
                  10,
                  -1,
                  false,
                  0.0F,
                  isLastRow ? 10.0F : 0.0F,
                  0.0F,
                  0.0F,
                  1,
                  Color.WHITE,
                  Color.BLACK,
                  1,
                  null,
                  null,
                  reportIndex % 2 == 0,
                  false,
                  false,
                  isLastRow,
                  1.0F,
                  false
               )
            );
            pdfPTable.addCell(
               this.getCell(
                  0,
                  reportObject.getString("REPORT_NAME"),
                  9,
                  -1,
                  false,
                  0.0F,
                  isLastRow ? 10.0F : 0.0F,
                  0.0F,
                  0.0F,
                  0,
                  Color.WHITE,
                  Color.BLACK,
                  1,
                  null,
                  null,
                  false,
                  reportIndex % 2 == 1,
                  false,
                  isLastRow,
                  1.0F,
                  false
               )
            );
            if (reportIndex % 2 == 0 && reportIndex + 1 == reportList.length()) {
               pdfPTable.addCell(
                  this.getCell(
                     0, "", 10, -1, false, 0.0F, 10.0F, 0.0F, 0.0F, 1, Color.WHITE, Color.BLACK, 1, null, null, false, false, false, true, 1.0F, false
                  )
               );
               pdfPTable.addCell(
                  this.getCell(0, "", 9, -1, false, 0.0F, 10.0F, 0.0F, 0.0F, 0, Color.WHITE, Color.BLACK, 1, null, null, false, true, false, true, 1.0F, false)
               );
            }

            if (reportIndex % 2 == 1 || reportIndex + 1 == reportList.length()) {
               pdfPTable.completeRow();
            }
         }

         pdfPTable.setKeepTogether(true);
         document.add(pdfPTable);
      }
   }

   private void handleComplianceAct(Document document, ExportItem exportItem, PdfWriter pdfWriter) throws DocumentException, IOException {
      JSONObject actDetails = exportItem.getParams();
      if (actDetails.optBoolean("addPageBreak", false)) {
         document.newPage();
      }

      String sourceName = actDetails.optString("SELECTED_SOURCE");
      JSONObject actData = actDetails.optJSONObject("ACT_DATA");
      if (actData != null) {
         String actName = this.resourceBundle.getString(actDetails.optString("ACT_NAME"));
         String actDescription = this.resourceBundle.getString(actDetails.optString("DESCRIPTION"));
         String actResultStatus = ComplianceAnalyzerConstants.ResponseStatusCode.getCode(actData.optInt("STATUS_ID", 7)).getDisplayText();
         String actAnalysisStatus = actData.optString("ANALYSIS_STATUS");
         Image image = Image.getInstance(this.getBadge(actResultStatus, actResultStatus, getColorForStatus(actResultStatus)), BACKGROUND_COLOR);
         image.scaleAbsolute(12.0F * image.getScaledWidth() / image.getScaledHeight(), 12.0F);
         PdfPTable actTileTable = new PdfPTable(3);
         actTileTable.setWidthPercentage(100.0F);
         int badgePercent = (int)Math.ceil(image.getScaledWidth() / 523.0F * 100.0F);
         actTileTable.setWidths(new int[]{(100 - badgePercent) / 2, (100 - badgePercent) / 2, badgePercent});
         actTileTable.addCell(
            this.getCell(
               0,
               actName,
               10,
               -1,
               true,
               3.0F,
               3.0F,
               10.0F,
               3.0F,
               0,
               Color.WHITE,
               null,
               2,
               null,
               "back_link_" + sourceName + actName,
               false,
               false,
               false,
               false,
               -1.0F,
               false
            )
         );
         PdfPCell cell = this.getCell(
            2, null, 10, -1, false, 7.0F, 3.0F, 0.0F, 0.0F, 2, Color.WHITE, null, 1, null, null, false, false, false, false, -1.0F, false
         );
         cell.setFixedHeight(1.0F);
         cell.addElement(image);
         cell.setVerticalAlignment(4);
         actTileTable.addCell(cell);
         actTileTable.completeRow();
         actTileTable.addCell(
            this.getCell(
               0,
               actDescription.replaceAll("<br>", "\n"),
               10,
               -1,
               false,
               5.0F,
               5.0F,
               10.0F,
               3.0F,
               0,
               Color.WHITE,
               null,
               3,
               null,
               null,
               false,
               false,
               false,
               false,
               -1.0F,
               false
            )
         );
         actTileTable.completeRow();
         String actType = actDetails.optString("ACT_TYPE");
         if ("AUTOMATIC".equalsIgnoreCase(actType)) {
            actTileTable.addCell(
               this.getCell(
                  0,
                  this.resourceBundle.getString("ads.compliance.rule.scan_status") + " : " + this.resourceBundle.getString(actAnalysisStatus.toLowerCase()),
                  10,
                  -1,
                  false,
                  3.0F,
                  10.0F,
                  10.0F,
                  3.0F,
                  0,
                  Color.WHITE,
                  Color.DARK_GRAY,
                  3,
                  null,
                  null,
                  false,
                  false,
                  false,
                  false,
                  -1.0F,
                  false
               )
            );
            actTileTable.completeRow();
         } else if ("REPORT".equalsIgnoreCase(actType)) {
            actTileTable.addCell(
               this.getCell(
                  0,
                  this.resourceBundle.getString("ads.compliance.rule.scan_status") + " : " + this.resourceBundle.getString(actAnalysisStatus.toLowerCase()),
                  10,
                  -1,
                  false,
                  3.0F,
                  10.0F,
                  10.0F,
                  3.0F,
                  0,
                  Color.WHITE,
                  Color.DARK_GRAY,
                  1,
                  null,
                  null,
                  false,
                  false,
                  false,
                  false,
                  -1.0F,
                  false
               )
            );
            actTileTable.addCell(
               this.getCell(
                  0,
                  MessageFormat.format(this.resourceBundle.getString("ads.compliance.reports_to_verified"), actData.optJSONArray("REPORT_DATA").length()),
                  9,
                  -1,
                  false,
                  3.0F,
                  10.0F,
                  10.0F,
                  10.0F,
                  2,
                  Color.WHITE,
                  new Color(0, 158, 254),
                  2,
                  sourceName + actName,
                  null,
                  false,
                  false,
                  false,
                  false,
                  -1.0F,
                  true
               )
            );
            actTileTable.completeRow();
         } else if ("DOCUMENT".equalsIgnoreCase(actType)) {
            actTileTable.addCell(
               this.getCell(
                  0,
                  this.resourceBundle.getString("ads.compliance.rule.scan_status") + " : " + this.resourceBundle.getString(actAnalysisStatus.toLowerCase()),
                  10,
                  -1,
                  false,
                  3.0F,
                  10.0F,
                  10.0F,
                  3.0F,
                  0,
                  Color.WHITE,
                  Color.DARK_GRAY,
                  1,
                  null,
                  null,
                  false,
                  false,
                  false,
                  false,
                  -1.0F,
                  false
               )
            );
            if (actData.has("FILE_ID")) {
               actTileTable.addCell(
                  this.getCell(
                     0,
                     this.resourceBundle.getString("ads.compliance.document_uploaded"),
                     9,
                     -1,
                     false,
                     3.0F,
                     10.0F,
                     10.0F,
                     10.0F,
                     2,
                     Color.WHITE,
                     getColorForStatus(ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getDisplayText()),
                     2,
                     null,
                     null,
                     false,
                     false,
                     false,
                     false,
                     -1.0F,
                     false
                  )
               );
            } else {
               actTileTable.addCell(
                  this.getCell(
                     0,
                     this.resourceBundle.getString("ads.compliance.document_not_uploaded"),
                     9,
                     -1,
                     false,
                     3.0F,
                     10.0F,
                     10.0F,
                     10.0F,
                     2,
                     Color.WHITE,
                     getColorForStatus(ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getDisplayText()),
                     2,
                     null,
                     null,
                     false,
                     false,
                     false,
                     false,
                     -1.0F,
                     false
                  )
               );
            }

            actTileTable.completeRow();
         }

         JSONObject sourceData = actData.optJSONObject("STATUS_RESULT_TABLE_LIST");
         boolean isSourceDataAvailable = sourceData != null && (sourceData.optInt("FAILED", 0) > 0 || sourceData.optInt("UNABLE_VERIFY", 0) > 0);
         float y = pdfWriter.getVerticalPosition(false);
         if (y - 50.0F - 200.0F < 0.0F) {
            document.newPage();
         }

         document.add(actTileTable);
         if (isSourceDataAvailable) {
            PdfPTable actSourceTable = new PdfPTable(2);
            actSourceTable.setWidthPercentage(100.0F);
            actSourceTable.setWidths(new int[]{50, 50});
            actSourceTable.addCell(
               this.getCell(
                  1,
                  Image.getInstance(this.getSourcesImage("ads.compliance.failed_source", sourceData.getInt("FAILED")), SOURCE_BG_COLOR),
                  -1,
                  30,
                  false,
                  0.0F,
                  0.0F,
                  0.0F,
                  0.0F,
                  1,
                  SOURCE_BG_COLOR,
                  null,
                  1,
                  sourceData.getInt("FAILED") == 0 ? "" : sourceName + actName,
                  null,
                  false,
                  true,
                  false,
                  false,
                  -1.0F,
                  false
               )
            );
            actSourceTable.addCell(
               this.getCell(
                  1,
                  Image.getInstance(
                     this.getSourcesImage("ads.compliance.analyzer.status.unable_to_verify", sourceData.getInt("UNABLE_VERIFY")), SOURCE_BG_COLOR
                  ),
                  -1,
                  30,
                  false,
                  0.0F,
                  0.0F,
                  0.0F,
                  0.0F,
                  1,
                  SOURCE_BG_COLOR,
                  null,
                  1,
                  sourceData.getInt("UNABLE_VERIFY") == 0 ? "" : sourceName + actName,
                  null,
                  false,
                  false,
                  false,
                  false,
                  -1.0F,
                  false
               )
            );
            actSourceTable.completeRow();
            document.add(actSourceTable);
         }

         this.addNewLine(document);
      }
   }

   private void handleComplianceHeader(Document document, ExportItem exportItem) throws DocumentException, IOException {
      JSONObject exportParams = exportItem.getParams();
      String complianceDescription = exportParams.getString("DESCRIPTION");
      PdfPTable headTable = new PdfPTable(2);
      headTable.setWidthPercentage(100.0F);
      headTable.setWidths(new int[]{40, 60});
      BufferedImage imageGraph = (BufferedImage)exportParams.opt("COMPLIANCE_CHART");
      Image image = Image.getInstance(imageGraph, Color.WHITE);
      PdfPCell cell = this.getCell(1, image, 10, -1, false, 1.0F, 1.0F, 1.0F, 20.0F, 1, null, null, 1, null, null, false, true, false, false, -1.0F, false);
      headTable.addCell(cell);
      cell = this.getCell(
         0,
         this.resourceBundle.getString(complianceDescription),
         9,
         -1,
         false,
         10.0F,
         10.0F,
         10.0F,
         5.0F,
         0,
         null,
         null,
         1,
         null,
         null,
         false,
         false,
         false,
         true,
         2.0F,
         false
      );
      cell.setVerticalAlignment(4);
      cell.setRowspan(2);
      headTable.addCell(cell);
      headTable.completeRow();
      headTable.addCell(
         this.getCell(0, " ", 12, -1, false, 0.0F, 0.0F, 0.0F, 0.0F, 1, BACKGROUND_COLOR, Color.BLACK, 1, null, null, false, false, false, true, 2.0F, false)
      );
      headTable.addCell(
         this.getCell(0, " ", 20, -1, false, 0.0F, 0.0F, 0.0F, 0.0F, 1, BACKGROUND_COLOR, Color.BLACK, 2, null, null, false, false, false, false, 2.0F, false)
      );
      document.add(headTable);
   }

   @Override
   public void setFont(com.lowagie.text.Font font) {
      if (this.font == null) {
         super.setFont(font);
      }
   }

   private void checkAndUpdateFonts() throws IOException, FontFormatException, BaseStatusCode {
      baseFonts = new ArrayList<>();
      baseBoldFonts = new ArrayList<>();
      String latoFontsDirectoryPath = ObjectFactory.getServiceProperty(
         "ads.compliance.export.font_path",
         "webapps" + File.separator + "ads" + File.separator + "styles" + File.separator + "assets" + File.separator + "fonts" + File.separator + "lato"
      );
      com.lowagie.text.Font latoRegularFont = null;
      com.lowagie.text.Font latoBoldFont = null;
      Font latoJavaFont = null;
      File latoFontFile = SecurityFileUtil.getFile(
         System.getProperty("server.home") + File.separator + latoFontsDirectoryPath + File.separator + "Lato-Regular.ttf", SecurityConstants.WHITELISTEDPATHS
      );
      if (latoFontFile.exists()) {
         FontFactory.register(latoFontFile.getCanonicalPath());
         latoRegularFont = FontFactory.getFont("Lato-Regular", "Identity-H", true, 10.0F);
         baseFonts.add(latoRegularFont);
      }

      latoFontFile = SecurityFileUtil.getFile(
         System.getProperty("server.home") + File.separator + latoFontsDirectoryPath + File.separator + "Lato-Semibold.ttf", SecurityConstants.WHITELISTEDPATHS
      );
      if (latoFontFile.exists()) {
         FontFactory.register(latoFontFile.getCanonicalPath());
         latoJavaFont = Font.createFont(0, Files.newInputStream(latoFontFile.toPath())).deriveFont(10.0F);
         latoBoldFont = FontFactory.getFont("Lato-Semibold", "Identity-H", true, 10.0F);
         baseBoldFonts.add(latoBoldFont);
      }

      this.setJavaFont(latoJavaFont != null && this.locale.getLanguage().equalsIgnoreCase("en") ? latoJavaFont : new Font(defaultFont, 1, 10));

      try {
         HashMap<String, String> complianceSupportedFonts = new HashMap<>();
         complianceSupportedFonts.put("STSong-Light", "UniGB-UCS2-H");
         complianceSupportedFonts.put("KozMinPro-Regular", "UniJIS-UCS2-H");
         complianceSupportedFonts.put("Helvetica", "CP1252");

         for (String fontName : complianceSupportedFonts.keySet()) {
            com.lowagie.text.Font baseFont = new com.lowagie.text.Font(BaseFont.createFont(fontName, complianceSupportedFonts.get(fontName), false));
            baseFonts.add(baseFont);
            baseBoldFonts.add(baseFont);
         }
      } catch (DocumentException var10) {
         LOGGER.log(Level.SEVERE, "Exception while setting Fonts ", (Throwable)var10);
      }
   }

   @Override
   public PdfPageEvent getPageEventHandler(JSONObject params) {
      com.lowagie.text.Font pageFont = this.getFont();
      pageFont.setColor(Color.BLACK);
      return new DefaultPageEventHandler(pageFont, params.optString("reportName"), "", null, true);
   }

   private PdfPCell getCell(
      int isText,
      Object object,
      int fontSize,
      int imageHeight,
      boolean isBold,
      float paddingTop,
      float paddingBottom,
      float paddingLeft,
      float paddingRight,
      int horizontalAlignment,
      Color bgColor,
      Color fontColor,
      int colSpan,
      String target,
      String destinationPoint,
      boolean borderLeft,
      boolean borderRight,
      boolean borderTop,
      boolean borderBottom,
      float paragraphSpacing,
      boolean isUnderlined
   ) {
      PdfPCell cell = new PdfPCell();
      String text = null;
      Image image = null;
      if (isText == 0) {
         text = (String)object;
      } else if (isText == 1) {
         image = (Image)object;
      }

      cell.setPaddingTop(paddingTop);
      cell.setPaddingBottom(paddingBottom);
      cell.setPaddingLeft(paddingLeft);
      cell.setPaddingRight(paddingRight);
      cell.setVerticalAlignment(5);
      cell.setHorizontalAlignment(horizontalAlignment);
      cell.setBorder(0);
      if (bgColor != null) {
         cell.setBackgroundColor(bgColor);
      }

      if (colSpan > 1) {
         cell.setColspan(colSpan);
      }

      cell.setBorder(1);
      cell.setBorderWidth(0.0F);
      Color borderColor = new Color(223, 225, 227);
      cell.setBorderColor(borderColor);
      if (borderRight) {
         cell.setBorderWidthRight(0.5F);
      }

      if (borderLeft) {
         cell.setBorderWidthLeft(0.5F);
      }

      if (borderTop) {
         cell.setBorderWidthTop(0.5F);
      }

      if (borderBottom) {
         cell.setBorderWidthBottom(0.5F);
      }

      FontSelector fontSelector = this.getFontSelector(isBold, fontColor, fontSize, isUnderlined ? 4 : -1);
      if (isText == 0) {
         if (target == null && destinationPoint == null) {
            Paragraph para = new Paragraph(fontSelector.process(text));
            para.setAlignment(horizontalAlignment);
            if (paragraphSpacing != -1.0F) {
               para.setSpacingAfter(paragraphSpacing);
            }

            cell.addElement(para);
         } else {
            Paragraph para = new Paragraph();

            for (Object chunk : fontSelector.process(text).getChunks()) {
               Chunk link = (Chunk)chunk;
               if (target != null) {
                  link.setLocalGoto(target);
               }

               if (destinationPoint != null) {
                  link.setLocalDestination(destinationPoint);
               }

               para.add(link);
            }

            para.setAlignment(horizontalAlignment);
            para.setSpacingBefore(0.0F);
            cell.addElement(para);
         }
      } else if (isText == 1) {
         if (target != null) {
            if (imageHeight != -1) {
               image.scaleAbsolute(imageHeight * image.getScaledWidth() / image.getScaledHeight(), imageHeight);
            }

            Chunk ch = new Chunk(image, 0.0F, 0.0F);
            ch.setLocalGoto(target);
            cell.addElement(ch);
         } else {
            cell.setImage(image);
         }
      }

      return cell;
   }

   private void addHeading(Document document, String content, boolean withBackground, String linkText, boolean setBackLink) throws DocumentException {
      PdfPTable table = new PdfPTable(2);
      table.setWidthPercentage(100.0F);
      table.setWidths(new int[]{90, 20});
      table.addCell(
         this.getCell(
            0,
            this.resourceBundle.getString(content),
            11,
            -1,
            true,
            withBackground ? 0.0F : 7.0F,
            10.0F,
            withBackground ? 5.0F : 0.0F,
            0.0F,
            0,
            withBackground ? new Color(51, 68, 75) : BACKGROUND_COLOR,
            withBackground ? Color.WHITE : Color.BLACK,
            1,
            null,
            linkText != null ? linkText : content,
            false,
            false,
            false,
            false,
            -1.0F,
            false
         )
      );
      table.addCell(
         this.getCell(
            0,
            this.resourceBundle.getString(withBackground ? "ads.compliance.pdf.backlink_top" : "ads.compliance.pdf.backlink_summary"),
            8,
            -1,
            true,
            withBackground ? 0.0F : 7.0F,
            10.0F,
            0.0F,
            5.0F,
            2,
            withBackground ? new Color(51, 68, 75) : BACKGROUND_COLOR,
            withBackground ? Color.WHITE : new Color(0, 158, 254),
            1,
            setBackLink ? "back_link_" + (linkText != null ? linkText : content) : "START_OF_PDF",
            linkText != null ? linkText : content,
            false,
            false,
            false,
            false,
            -1.0F,
            true
         )
      );
      table.completeRow();
      document.add(table);
   }

   private FontSelector getFontSelector(boolean isBold, Color fontColor, int fontSize, int fontStyle) {
      String selectorKey = isBold + "-" + fontColor + "-" + fontSize + "-" + fontStyle;
      if (!this.fontSelectorCache.containsKey(selectorKey)) {
         FontSelector selector = new FontSelector();

         for (com.lowagie.text.Font baseFont : isBold ? baseBoldFonts : baseFonts) {
            com.lowagie.text.Font fontElement = new com.lowagie.text.Font(baseFont);
            if (fontStyle != -1) {
               fontElement.setStyle(fontStyle);
            }

            if (fontColor != null) {
               fontElement.setColor(fontColor);
            }

            fontElement.setSize(fontSize);
            selector.addFont(fontElement);
         }

         this.fontSelectorCache.put(selectorKey, selector);
         return selector;
      } else {
         return this.fontSelectorCache.get(selectorKey);
      }
   }

   @Override
   public void fillIndexPage(Document document, PdfWriter pdfWriter, JSONObject indexParams) throws Exception {
      document.newPage();
      PdfContentByte canvas = pdfWriter.getDirectContent();
      canvas.saveState();
      PdfPTable headTable = new PdfPTable(1);
      headTable.setTotalWidth(document.getPageSize().getWidth() - 250.0F - 20.0F);
      headTable.addCell(
         this.getCell(
            0,
            indexParams.getString("reportName"),
            10,
            -1,
            true,
            0.0F,
            0.0F,
            0.0F,
            0.0F,
            0,
            null,
            Color.BLACK,
            1,
            null,
            "START_OF_PDF",
            false,
            false,
            false,
            false,
            0.0F,
            false
         )
      );
      headTable.completeRow();
      headTable.writeSelectedRows(0, -1, 250.0F, 730.0F, canvas);
      if (indexParams.has("tableValues")) {
         JSONArray tableValues = indexParams.optJSONArray("tableValues");
         if (tableValues != null && tableValues.length() > 0) {
            PdfPTable table = new PdfPTable(3);
            table.setTotalWidth(document.getPageSize().getWidth() - 250.0F - 20.0F);
            table.setWidths(new int[]{60, 5, 120});

            for (int i = 0; i < tableValues.length(); i++) {
               JSONObject keyValuePair = tableValues.getJSONObject(i);
               String key = (String)keyValuePair.keys().next();
               if (key != null) {
                  table.addCell(this.getCellForIndexPage(key));
                  table.addCell(this.getCellForIndexPage(":"));
                  table.addCell(this.getCellForIndexPage(keyValuePair.optString(key)));
               }
            }

            JSONArray sources = indexParams.optJSONArray("SELECTED_SOURCE");
            if (sources != null) {
               table.addCell(this.getCellForIndexPage(this.resourceBundle.getString("ads.compliance.selected_source" + (sources.length() > 1 ? "s" : ""))));
               table.addCell(this.getCellForIndexPage(":"));
               PdfPCell cell = this.getCell(
                  2, null, 9, -1, false, 0.0F, 0.0F, 0.0F, 0.0F, 0, null, Color.BLACK, 1, null, null, false, false, false, false, 0.0F, false
               );
               com.lowagie.text.Font font = this.getFont();
               font.setSize(9.0F);
               if (sources.length() > 1) {
                  font.setColor(new Color(62, 116, 122));
                  font.setStyle(4);
               }

               Paragraph paragraph = new Paragraph();

               for (int j = 0; j < sources.length(); j++) {
                  String sourceName = sources.getString(j);
                  Chunk chunk = new Chunk(sourceName, font);
                  chunk.setLocalGoto(sourceName);
                  paragraph.add(chunk);
                  if (j + 1 != sources.length()) {
                     paragraph.add(", ");
                  }
               }

               cell.addElement(paragraph);
               table.addCell(cell);
               table.completeRow();
            }

            table.writeSelectedRows(0, -1, 250.0F, 270.0F, canvas);
         }
      }

      canvas.restoreState();
      document.resetHeader();
      Image image = Image.getInstance(indexParams.optString("indexImagePath"));
      image.scaleAbsolute(document.getPageSize().getWidth(), document.getPageSize().getHeight());
      image.setAbsolutePosition(0.0F, 0.0F);
      document.add(image);
      document.newPage();
   }

   @Override
   protected PdfPCell getCellForIndexPage(String text) {
      return this.getCell(0, text, 10, -1, false, 0.0F, 5.0F, 0.0F, 0.0F, 0, null, Color.BLACK, 1, null, null, false, false, false, false, 0.0F, false);
   }

   public static Color getColorForStatus(String status) {
      if (status.equalsIgnoreCase(ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getDisplayText())) {
         return new Color(125, 187, 91);
      } else if (status.equalsIgnoreCase(ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getDisplayText())) {
         return new Color(163, 163, 163);
      } else if (status.equalsIgnoreCase(ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getDisplayText())) {
         return new Color(225, 82, 79);
      } else if (status.equalsIgnoreCase(ComplianceAnalyzerConstants.ResponseStatusCode.ATTENTION.getDisplayText())) {
         return new Color(251, 144, 69);
      } else {
         return status.equalsIgnoreCase(ComplianceAnalyzerConstants.ResponseStatusCode.MANUAL_VERIFICATION.getDisplayText()) ? new Color(20, 135, 182) : null;
      }
   }

   private BufferedImage getBadge(String icon, String text, Color bgColor) {
      String imageKey = icon + text + bgColor.toString();
      if (!this.imageCache.containsKey(imageKey)) {
         int badgeHeight = 35;
         BufferedImage iconImg = this.getIconImage(icon);
         text = this.resourceBundle.getString(text);
         int iconWidth = iconImg.getWidth();
         int iconHeight = iconImg.getHeight();
         FontMetrics fontMetrics = new BufferedImage(iconWidth + 25 + 5 * text.length(), badgeHeight, 2).getGraphics().getFontMetrics(this.getJavaFont(21));
         BufferedImage img = new BufferedImage(iconWidth + 25 + fontMetrics.stringWidth(text), badgeHeight, 2);
         Graphics2D g2d = img.createGraphics();
         g2d.setPaint(bgColor);
         g2d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
         g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
         g2d.setFont(this.getJavaFont(21));
         g2d.fillRoundRect(0, 0, iconWidth + 25 + fontMetrics.stringWidth(text), badgeHeight, 15, 15);
         g2d.setPaint(Color.WHITE);
         g2d.drawString(text, iconWidth + 17, 24);
         g2d.drawImage(this.getIconImage(icon), null, 10, (badgeHeight - iconHeight) / 2);
         g2d.dispose();
         this.imageCache.put(imageKey, img);
         return img;
      } else {
         return this.imageCache.get(imageKey);
      }
   }

   private BufferedImage getSourcesImage(String sourceType, int value) {
      BufferedImage image = new BufferedImage(640, 70, 2);
      Graphics2D g2d = image.createGraphics();
      g2d.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      Font titleFont = this.getJavaFont(20);
      Font valueFont = this.getJavaFont(23);
      g2d.setPaint(SOURCE_BG_COLOR);
      g2d.fillRect(0, 0, 640, 70);
      g2d.drawImage(this.getIconImage(sourceType), null, 10, 0);
      g2d.setPaint(Color.BLACK);
      FontMetrics fontMetrics = g2d.getFontMetrics(titleFont);
      g2d.setFont(titleFont);
      String displayText = this.resourceBundle.getString(sourceType);
      g2d.drawString(displayText, 625 - fontMetrics.stringWidth(displayText), 30);
      g2d.setFont(valueFont);
      fontMetrics = g2d.getFontMetrics(valueFont);
      g2d.drawString("" + value, 625 - fontMetrics.stringWidth("" + value), 60);
      g2d.dispose();
      return image;
   }

   private BufferedImage getIconImage(String icon) {
      return this.imageCache.get(icon);
   }

   public Font getJavaFont(int size) {
      return this.pdfFont.deriveFont((float)size);
   }

   private void setJavaFont(Font font) {
      this.pdfFont = font;
   }

   @Override
   public PdfPTable initNewTable(Document document, JSONObject params) throws Exception {
      JSONObject headers = params.optJSONObject("headers");
      String prefix = params.optString("I18N_TABLE_HEADER_PREFIX");
      PdfPTable pdfPTable = new PdfPTable(headers.length());
      pdfPTable.setWidthPercentage(100.0F);
      int[] widths = new int[headers.length()];

      for (int i = 1; i <= headers.length(); i++) {
         widths[i - 1] = 100 / headers.length();
         String key = headers.optString(String.valueOf(i));
         if (params.optBoolean("i18nTableHeaders", true)) {
            key = this.resourceBundle.getString(prefix == null ? key.toUpperCase() : prefix + key.toLowerCase());
         }

         PdfPCell cell = this.getCell(
            0,
            key,
            10,
            -1,
            true,
            0.0F,
            10.0F,
            10.0F,
            10.0F,
            0,
            new Color(51, 68, 75),
            Color.WHITE,
            1,
            null,
            null,
            true,
            i == headers.length() - 1,
            true,
            true,
            -1.0F,
            false
         );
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
   }

   @Override
   public void addTitle(Document document, ExportItem exportItem, PdfWriter pdfWriter) throws Exception {
      String title = exportItem.getTitle();
      JSONObject exportParams = exportItem.getParams();
      if (exportItem.getType().equalsIgnoreCase("ITEM_IMAGE")) {
         document.newPage();
      }

      if (exportParams != null) {
         String titleLink = exportParams.optString("TITLE_LINK", null);
         boolean needBackground = exportParams.optBoolean("TITLE_BACKGROUND", true);
         this.addHeading(document, title, needBackground, titleLink, titleLink != null);
      } else {
         this.addHeading(document, title, true, null, false);
      }
   }

   @Override
   public void populateTable(PdfPTable table, Document document, PdfWriter pdfWriter, JSONObject params, int index, JSONObject values) throws Exception {
      JSONObject headers = params.optJSONObject("headers");
      this.handleLinearTable(document, table, index, headers, values, params);
   }

   public void handleLinearTable(Document document, PdfPTable table, int index, JSONObject headers, JSONObject values, JSONObject params) throws DocumentException {
      boolean isCriteriaColumnPresent = params.optBoolean("CRITERIA_COLUMN_PRESENT", false);
      String criteriaColumnDisplayKey = null;
      if (isCriteriaColumnPresent) {
         String criteriaColumnKey = params.getString("CRITERIA_COLUMN_KEY");
         List criteriaColumnValues = JSONUtil.convertJSONArrayToList(params.getJSONArray("CRITERIA_COLUMN_VALUES"));
         criteriaColumnDisplayKey = params.getString("CRITERIA_COLUMN_DISPLAY_KEY");
         if (!criteriaColumnValues.contains(values.optJSONObject(criteriaColumnKey).optString(criteriaColumnKey))) {
            return;
         }
      }

      for (int i = 1; i <= headers.length(); i++) {
         String currentColumn = headers.getString(String.valueOf(i));
         Object value = values.opt(currentColumn);
         if (isCriteriaColumnPresent && value instanceof JSONObject) {
            JSONObject valueJson = (JSONObject)value;
            value = this.resourceBundle.getString(valueJson.getString(criteriaColumnDisplayKey));
         }

         table.addCell(
            this.getCell(
               0, value.toString(), 9, -1, false, 0.0F, 10.0F, 10.0F, 0.0F, 0, Color.WHITE, Color.BLACK, 1, null, null, true, true, false, true, -1.0F, false
            )
         );
      }

      table.completeRow();
      document.add(table);
      table.flushContent();
   }

   @Override
   public void completeTable(PdfPTable table, Document document, PdfWriter pdfWriter, JSONObject params) throws Exception {
      params.put("addPageBreak", false);
      super.completeTable(table, document, pdfWriter, params);
   }

   public static class Constants {
      public static final String ITEM_COMPLIANCE_HEADER = "COMPLIANCE_HEADER";
      public static final String ITEM_COMPLIANCE_ACT = "COMPLIANCE_ACT";
      public static final String ITEM_COMPLIANCE_REPORT = "COMPLIANCE_REPORT";
      public static final String PARAM_COMPLIANCE_CHART = "COMPLIANCE_CHART";
      public static final String PARAM_I18N_TABLE_HEADER_PREFIX = "I18N_TABLE_HEADER_PREFIX";
      public static final String PARAM_TITLE_LINK = "TITLE_LINK";
      public static final String PARAM_TITLE_BACKGROUND = "TITLE_BACKGROUND";
      public static final String CRITERIA_COLUMN_KEY = "CRITERIA_COLUMN_KEY";
      public static final String CRITERIA_COLUMN_PRESENT = "CRITERIA_COLUMN_PRESENT";
      public static final String CRITERIA_COLUMN_DISPLAY_KEY = "CRITERIA_COLUMN_DISPLAY_KEY";
      public static final String CRITERIA_COLUMN_VALUES = "CRITERIA_COLUMN_VALUES";
   }
}
