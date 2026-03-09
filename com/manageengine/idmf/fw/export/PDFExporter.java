package com.manageengine.idmf.fw.export;

import com.adventnet.iam.xss.IAMEncoder;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.awt.Color;
import java.io.File;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Logger;
import net.sf.jasperreports.engine.JRElement;
import net.sf.jasperreports.engine.JRExporter;
import net.sf.jasperreports.engine.JRExporterParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignElement;
import net.sf.jasperreports.engine.design.JRDesignExpression;
import net.sf.jasperreports.engine.design.JRDesignImage;
import net.sf.jasperreports.engine.design.JRDesignParameter;
import net.sf.jasperreports.engine.design.JRDesignStaticText;
import net.sf.jasperreports.engine.design.JRDesignTextField;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.export.JRPdfExporter;
import net.sf.jasperreports.engine.export.JRPdfExporterParameter;
import net.sf.jasperreports.engine.type.ModeEnum;
import net.sf.jasperreports.engine.type.StretchTypeEnum;
import net.sf.jasperreports.engine.type.VerticalAlignEnum;
import net.sf.jasperreports.engine.xml.JRXmlLoader;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class PDFExporter extends IDMReportExporter {
   private static final Logger LOGGER = Logger.getLogger(PDFExporter.class.getName());
   private static final int MAX_BATCH_COUNT = 5000;
   ArrayList<String[]> valuesArray = new ArrayList<>();
   LinkedHashMap<Integer, Integer> colIndexVsWidth = null;
   JRExportList jrExportList = null;
   private int currentJasperPage = 0;
   private int exportedPages = 0;
   private String chartSVG;
   private String fileStoragePath;
   private Map<String, String> prms = new HashMap<>();

   private static int normalize(JSONArray extraProperties) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      int maxLength = 0;

      for (int i = 0; i < extraProperties.length(); i++) {
         JSONObject extraProperty = extraProperties.getJSONObject(i);
         Iterator it = extraProperty.keys();

         while (it.hasNext()) {
            String key = rb.getString((String)it.next());
            maxLength = maxLength > key.length() ? maxLength : key.length();
         }
      }

      return maxLength;
   }

   @Override
   public void onStart(IDMReportExporter.ExportConfig exporter) throws Exception {
      super.onStart(exporter);
      this.jrExportList = new JRExportList();
      this.chartSVG = this.exportChart();
      String basePath = new File(IDMExportHandler.getBasePath()).getPath();
      if (!new File(basePath + File.separator + "export_temp").exists()) {
         FileUtils.forceMkdir(new File(basePath + File.separator + "export_temp"));
      }

      this.fileStoragePath = basePath + File.separator + "export_temp" + File.separator + exporter.getExportId().toString();
   }

   @Override
   public void onNext(Object[] values) throws Exception {
      super.onNext(values);
      this.valuesArray.add(this.handleData(values));
      if (this.valuesArray.size() == 5000) {
         this.constructJasperForCurrentBatch();
      }
   }

   private void constructJasperForCurrentBatch() throws Exception {
      if (!this.valuesArray.isEmpty()) {
         this.calculateWidth();
         JasperDesign jasperDesign = JRXmlLoader.load(IDMReportExporter.ExportConfig.JRXML_MODEL);
         JRDesignBand titleBand = (JRDesignBand)jasperDesign.getTitle();
         JRDesignBand pageHeader = (JRDesignBand)jasperDesign.getPageHeader();
         JRDesignBand columnHeaderBand = (JRDesignBand)jasperDesign.getColumnHeader();
         JRDesignBand detailBand = (JRDesignBand)jasperDesign.getDetail();
         JRDesignBand footerBand = (JRDesignBand)jasperDesign.getPageFooter();
         pageHeader.setHeight(60);
         Properties properties = new Properties();
         properties.put("TITLE", this.rb.getString(this.exporter.title));
         properties.put("EXS_LOGO_IN_ALL_HEADER", this.exporter.excludeLogoInAllHeaders ? "TRUE" : "FALSE");
         int pageWidth = JRDesignUtil.calculateTotalWidth(this.colIndexVsWidth) + this.exportReportColumns.length() * 5 * 2 + 60;
         jasperDesign.setPageWidth(pageWidth);
         this.setFooter(footerBand, pageWidth);
         this.setTitle(
            jasperDesign,
            titleBand,
            pageWidth,
            properties.getProperty("TITLE"),
            properties,
            this.exporter.headerProperties,
            this.exporter.excludeLogoInAllHeaders
         );
         if (this.exportedPages <= 0) {
            properties.put("EXS_LOGO_IN_ALL_HEADER", "FALSE");
            properties.setProperty("IS_FIRST_BATCH", "TRUE");
         } else {
            JRElement[] elements = titleBand.getElements();

            for (int i = 0; i < elements.length; i++) {
               titleBand.removeElement((JRDesignElement)elements[i]);
            }

            titleBand.setHeight(0);
            properties.setProperty("IS_FIRST_BATCH", "FALSE");
         }

         if (this.chartSVG != null) {
            properties.put("PRINT_CHART", "TRUE");
            properties.put("CHART_PATH", this.chartSVG);
         } else {
            properties.put("PRINT_CHART", "FALSE");
         }

         this.setLogo(pageHeader, this.exporter.excludeLogoInAllHeaders);
         JRDesignUtil.fillBand(this.colIndexVsWidth, jasperDesign, columnHeaderBand, detailBand, this.exporter);
         JasperReport jasperReport = JasperCompileManager.compileReport(jasperDesign);
         properties.put("EXPORTED_PAGES", this.exportedPages);
         if (this.exporter.getLogoPath() != null) {
            properties.put("EXS_LOGO_PATH", new File(this.exporter.getLogoPath()).getCanonicalPath());
         }

         File tempFile = new File(this.fileStoragePath);
         String jprintPath = tempFile.getPath() + this.currentJasperPage + ".jrprint";
         properties.putAll(this.prms);
         JasperFillManager.fillReportToFile(jasperReport, jprintPath, properties, new ReportJRDataSource(this.valuesArray, this.exporter));
         this.jrExportList.add(jprintPath);
         this.currentJasperPage++;
         JasperPrint jprint = (JasperPrint)this.jrExportList.get(this.jrExportList.size() - 1);
         this.exportedPages = this.exportedPages + jprint.getPages().size();
         this.valuesArray = new ArrayList<>();
      }
   }

   private void calculateWidth() throws Exception {
      if (this.colIndexVsWidth == null) {
         this.colIndexVsWidth = JRDesignUtil.calculateWidth(this.exporter.exportReportColumns, 9, this.valuesArray);
      }
   }

   @Override
   public void onComplete() throws Exception {
      if (this.exporter.isEmpty) {
         this.valuesArray.add(new String[]{this.rb.getString("ads.reports.table.no_data_to_display")});
         this.exporter.exportReportColumns = new JSONArray();
         this.exporter.exportReportColumns.put(new JSONObject().put("FIELD_DISPLAY_NAME", ""));
      }

      this.constructJasperForCurrentBatch();
      OutputStream output = this.exporter.outputStream;
      JRExporter pdfExporter = new JRPdfExporter();
      if (this.exporter.isPasswordProtected) {
         pdfExporter.setParameter(JRPdfExporterParameter.IS_ENCRYPTED, Boolean.TRUE);
         pdfExporter.setParameter(JRPdfExporterParameter.IS_128_BIT_KEY, Boolean.TRUE);
         pdfExporter.setParameter(JRPdfExporterParameter.USER_PASSWORD, this.exporter.getPassword());
         pdfExporter.setParameter(JRPdfExporterParameter.OWNER_PASSWORD, this.exporter.getPassword());
         pdfExporter.setParameter(JRPdfExporterParameter.PERMISSIONS, 2068);
      }

      pdfExporter.setParameter(JRExporterParameter.JASPER_PRINT_LIST, this.jrExportList);
      pdfExporter.setParameter(JRPdfExporterParameter.FORCE_LINEBREAK_POLICY, Boolean.TRUE);
      pdfExporter.setParameter(JRExporterParameter.OUTPUT_STREAM, output);
      pdfExporter.setParameter(JRPdfExporterParameter.METADATA_TITLE, this.exporter.getTitle());
      pdfExporter.exportReport();
      this.jrExportList.deleteJRFiles();
      this.exporter.deleteTempLogoFile();
      output.close();
      if (this.chartSVG != null) {
         this.chartSVG = null;
      }

      super.onComplete();
   }

   public void onException(Exception e) {
      this.jrExportList.deleteJRFiles();
   }

   private void setTitle(
      JasperDesign jasperDesign, JRDesignBand titleBand, int pageWidth, String titleText, Properties properties, JSONArray extraProperties, boolean excludeLogo
   ) throws Exception {
      int height = 100;
      JRDesignTextField title = (JRDesignTextField)titleBand.getElementByKey("title");
      if (excludeLogo) {
         title.setY(40);
      } else {
         title.setY(50);
         height += 30;
      }

      title.setX((pageWidth - 60 - JRDesignUtil.getWidthForText(titleText, title.getFontSize())) / 2);
      title.setWidth(JRDesignUtil.getWidthForText(titleText, 14));
      if (extraProperties != null && extraProperties.length() != 0) {
         int maxLength = JRDesignUtil.getWidthForLength(normalize(extraProperties), title.getFont().getFontSize());

         for (int i = 0; i < extraProperties.length(); i++) {
            JSONObject extraProperty = extraProperties.getJSONObject(i);
            Iterator it = extraProperty.keys();

            while (it.hasNext()) {
               String key = (String)it.next();
               String value = extraProperty.getString(key);
               JRDesignStaticText property = JRDesignUtil.getJRDesignStaticText(
                  10, height, pageWidth, 30, null, new Color(255, 255, 255), new Color(0, 0, 0), (byte)1, (byte)2
               );
               property.setText(IAMEncoder.encodeHTML(this.rb.getString(key)));
               titleBand.addElement(property);
               int allowedsize = pageWidth - maxLength - 30;
               int valueHeight = 20 + 10 * JRDesignUtil.splitStrings(this.rb.getString(value), allowedsize, property.getFontSize()).size();
               JRDesignTextField valueTxt = JRDesignUtil.getJRDesignTextField(
                  maxLength, height, pageWidth - maxLength - 30, valueHeight, null, null, null, (byte)1, (byte)2, true
               );
               JRDesignUtil.setText(valueTxt, "$P{Prop-" + this.rb.getString(key) + "}");
               JRDesignParameter parameter = new JRDesignParameter();
               parameter.setName("Prop-" + this.rb.getString(key));
               valueTxt.setStretchWithOverflow(false);
               valueTxt.setStretchType(StretchTypeEnum.NO_STRETCH);
               valueTxt.setForecolor(Color.BLACK);
               valueTxt.setMode(ModeEnum.OPAQUE);
               valueTxt.setVerticalAlignment(VerticalAlignEnum.TOP);
               valueTxt.setFontSize(property.getFontSize());
               parameter.setValueClass(String.class);
               parameter.setForPrompting(false);
               jasperDesign.addParameter(parameter);
               titleBand.addElement(valueTxt);
               this.prms.put("Prop-" + this.rb.getString(key), " : " + this.rb.getString(value));
               height += valueHeight;
            }
         }
      }

      JRDesignImage chart = (JRDesignImage)titleBand.getElementByKey("chart");
      if (this.chartSVG != null) {
         chart.setX(pageWidth / 2 - 210 - 50);
         chart.setY(height + 15);
         height += 285;
      } else {
         chart.setHeight(0);
         titleBand.removeElement(chart);
      }

      titleBand.setHeight(height);
   }

   private void setFooter(JRDesignBand footerBand, int pageWidth) {
      JRDesignTextField pageNumber = (JRDesignTextField)footerBand.getElementByKey("pageNumber");
      pageNumber.setHeight(20);
      pageNumber.setX((pageWidth - 60) / 2 + 10);
      JRDesignStaticText pageNumberText = (JRDesignStaticText)footerBand.getElementByKey("pageNumberText");
      pageNumberText.setX((pageWidth - 60) / 2 - 40);
      pageNumberText.setHeight(20);
      footerBand.setHeight(20);
   }

   private void setLogo(JRDesignBand pageHeader, boolean excludeLogo) {
      if (excludeLogo) {
         JRDesignImage logo = (JRDesignImage)pageHeader.getElementByKey("logo");
         logo.setHeight(0);
         pageHeader.removeElement(logo);
         pageHeader.setHeight(0);
      }

      JRDesignExpression jrDesignExpression = new JRDesignExpression();
      jrDesignExpression.setValueClass(Boolean.class);
      jrDesignExpression.setText(
         "new Boolean(($P{EXS_LOGO_IN_ALL_HEADER}).equals(\"TRUE\")||(($V{PAGE_NUMBER}).equals(1)&&($P{IS_FIRST_BATCH}).equals(\"TRUE\"))?Boolean.FALSE:Boolean.TRUE)"
      );
      pageHeader.setPrintWhenExpression(jrDesignExpression);
   }
}
