package com.manageengine.adssp.server.reports.export;

import com.manageengine.adssp.server.configuration.logonagent.LogonAgentConstants;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.dataprovider.AuditReportDataProvider;
import com.manageengine.adssp.server.reports.dataprovider.BlockedUsersHistoryAuditDataProvider;
import com.manageengine.adssp.server.reports.dataprovider.EnrollReportDataProvider;
import com.manageengine.adssp.server.reports.dataprovider.NotifyAuditReportDataProvider;
import com.manageengine.adssp.server.reports.dataprovider.ReportDataProvider;
import com.manageengine.adssp.server.reports.dataprovider.ReportDataProviderInterface;
import com.manageengine.adssp.server.reports.dataprovider.RestrictedUsersDataProvider;
import com.manageengine.adssp.server.reports.dataprovider.SecurityQAReportDataProvider;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.HtmlUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.ZipUtility;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.AesKeyStrength;
import net.lingala.zip4j.model.enums.CompressionLevel;
import net.lingala.zip4j.model.enums.CompressionMethod;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRElement;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRExporter;
import net.sf.jasperreports.engine.JRExporterParameter;
import net.sf.jasperreports.engine.JRPrintPage;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignElement;
import net.sf.jasperreports.engine.design.JRDesignReportFont;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.export.JRCsvExporter;
import net.sf.jasperreports.engine.export.JRCsvExporterParameter;
import net.sf.jasperreports.engine.export.JRGraphics2DExporter;
import net.sf.jasperreports.engine.export.JRGraphics2DExporterParameter;
import net.sf.jasperreports.engine.export.JRHtmlExporter;
import net.sf.jasperreports.engine.export.JRHtmlExporterParameter;
import net.sf.jasperreports.engine.export.JRPdfExporter;
import net.sf.jasperreports.engine.export.JRPdfExporterParameter;
import net.sf.jasperreports.engine.export.JRTextExporterParameter;
import net.sf.jasperreports.engine.export.JRXlsExporter;
import net.sf.jasperreports.engine.export.JRXlsExporterParameter;
import net.sf.jasperreports.engine.export.ooxml.JRXlsxExporter;
import net.sf.jasperreports.engine.xml.JRXmlLoader;
import org.json.JSONObject;

public class ReportExporter {
   private static final Logger OUT = Logger.getLogger(ReportExporter.class.getName());
   private static ReportExporter reportExporter;
   public static final String EXPORT_DIRECTORY_PREFIX = System.getProperty("server.home") + File.separator + "temp" + File.separator + "export";

   private ReportExporter() {
   }

   public static ReportExporter getInstance() {
      if (reportExporter == null) {
         reportExporter = new ReportExporter();
      }

      return reportExporter;
   }

   public void exportAsJpeg(JasperPrint print, String reportId, HttpServletResponse response) throws Exception {
      JRExporter exporter = new JRGraphics2DExporter();
      BufferedImage bufferedImage = new BufferedImage(500, 350, 1);
      exporter.setParameter(JRExporterParameter.JASPER_PRINT, print);
      exporter.setParameter(JRExporterParameter.OUTPUT_STREAM, response.getOutputStream());
      exporter.setParameter(JRExporterParameter.OUTPUT_FILE_NAME, "ChassisImg.jpg");
      exporter.setParameter(JRGraphics2DExporterParameter.GRAPHICS_2D, bufferedImage.createGraphics());
   }

   private synchronized String getTempDirectoryForExport() {
      String newExportDirectory = EXPORT_DIRECTORY_PREFIX + File.separator + System.currentTimeMillis();
      File storageDir = new File(newExportDirectory);
      if (!storageDir.exists()) {
         storageDir.mkdirs();
      }

      return newExportDirectory;
   }

   private void exportAsEncryptedZip(String password, String fileDirectory, String fileName, HttpServletResponse response) throws Exception {
      String zipName = "ADSSPReports.zip";
      String zipPath = fileDirectory + ".zip";
      response.setContentType("application/zip");
      response.setHeader("content-disposition", "attachment;filename=" + URLEncoder.encode(zipName, "UTF-8").replace("+", "%20"));

      try {
         createEncryptedZip(Arrays.asList(new File(fileName)), password, zipPath);
         FileUtil.deleteDirectory(String.valueOf(new File(fileDirectory)));
         Files.copy(Paths.get(zipPath), response.getOutputStream());
      } catch (Exception var11) {
         OUT.log(Level.SEVERE, "Exception in exportAsEncryptedZip method :: " + var11.getMessage(), (Throwable)var11);
      } finally {
         new File(zipPath).delete();
      }
   }

   public static void createEncryptedZip(List<File> filesToZip, String password, String zipFileName) throws Exception {
      try {
         ZipFile zipFile = new ZipFile(zipFileName);
         Throwable var4 = null;

         try {
            ZipParameters zp = new ZipParameters();
            setZipParams(zp);
            zipFile.setPassword(password.toCharArray());

            for (File file : filesToZip) {
               zipFile.addFile(file, zp);
            }
         } catch (Throwable var16) {
            var4 = var16;
            throw var16;
         } finally {
            if (zipFile != null) {
               if (var4 != null) {
                  try {
                     zipFile.close();
                  } catch (Throwable var15) {
                     var4.addSuppressed(var15);
                  }
               } else {
                  zipFile.close();
               }
            }
         }
      } catch (Exception var18) {
         OUT.log(Level.SEVERE, "Exception in createEncryptedZip method :: " + var18.getMessage(), (Throwable)var18);
      }
   }

   private static void setZipParams(ZipParameters zp) {
      zp.setCompressionMethod(CompressionMethod.DEFLATE);
      zp.setCompressionLevel(CompressionLevel.NORMAL);
      zp.setEncryptFiles(true);
      boolean isZipCryptoEnabled = ADSSPPersUtil.getSymParamInBool("ENABLE_ZIP_CRYPTO");
      if (isZipCryptoEnabled) {
         zp.setEncryptionMethod(EncryptionMethod.ZIP_STANDARD);
      } else {
         zp.setEncryptionMethod(EncryptionMethod.AES);
         zp.setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256);
      }
   }

   public void exportAsHtml(JasperPrint print, String reportId, HttpServletResponse response, HttpSession session, boolean isPrintableView) throws Exception {
      String exportType = reportId + ".html";
      String password = "";
      Map imagesMap = (Map)session.getAttribute("IMAGES_MAP");
      if (imagesMap == null) {
         imagesMap = new HashMap();
      }

      response.reset();
      if (!isPrintableView && !StringUtil.isEmpty(password = ExportPasswordProvider.getPassword(TechnicianUtil.getDefaultAdminLoginId()))) {
         String exportDirectory = this.getTempDirectoryForExport();
         String fileName = exportDirectory + File.separator + exportType;
         File file = new File(fileName);

         try (OutputStream outputStream = new FileOutputStream(file)) {
            this.exportAsHTMLToStream(print, outputStream, imagesMap);
         }

         HtmlUtil.replaceBase64Image(exportDirectory + File.separator + reportId + ".html");
         this.exportAsEncryptedZip(password, exportDirectory, fileName, response);
      } else {
         response.setContentType("text/html");

         try (OutputStream outputStream = response.getOutputStream()) {
            this.exportAsHTMLToStream(print, outputStream, imagesMap);
         }
      }

      session.setAttribute("IMAGES_MAP", imagesMap);
   }

   private void exportAsHTMLToStream(JasperPrint print, OutputStream outputStream, Map imagesMap) throws Exception {
      this.removeBlankPage(print.getPages());
      JRExporter exporter = new JRHtmlExporter();
      exporter.setParameter(JRExporterParameter.JASPER_PRINT, print);
      exporter.setParameter(JRHtmlExporterParameter.IMAGES_URI, "/jrimage?image=");
      exporter.setParameter(JRHtmlExporterParameter.IMAGES_MAP, imagesMap);
      exporter.setParameter(JRHtmlExporterParameter.IS_WHITE_PAGE_BACKGROUND, Boolean.FALSE);
      exporter.setParameter(JRHtmlExporterParameter.IS_USING_IMAGES_TO_ALIGN, Boolean.FALSE);
      exporter.setParameter(JRExporterParameter.OUTPUT_STREAM, outputStream);
      exporter.exportReport();
      outputStream.flush();
   }

   public void exportAsXls(JasperPrint print, String reportId, HttpServletResponse response) throws Exception {
      String exportType = ".xls";
      String password = ExportPasswordProvider.getPassword(TechnicianUtil.getDefaultAdminLoginId());
      String reportFileNameEncoded = URLEncoder.encode(reportId, "UTF-8");
      response.reset();
      if (StringUtil.isEmpty(password)) {
         response.setContentType("application/xls");
         response.setHeader("content-disposition", "inline;filename=" + reportFileNameEncoded + exportType);

         try (OutputStream outputStream = response.getOutputStream()) {
            this.exportAsXlsToStream(print, outputStream);
         }
      } else {
         String exportDirectory = this.getTempDirectoryForExport();
         String fileName = exportDirectory + File.separator + reportFileNameEncoded + exportType;
         File file = new File(fileName);

         try (OutputStream outputStream = new FileOutputStream(file)) {
            this.exportAsXlsToStream(print, outputStream);
         }

         this.exportAsEncryptedZip(password, exportDirectory, fileName, response);
      }
   }

   private void exportAsXlsToStream(JasperPrint print, OutputStream outputStream) throws Exception {
      JRExporter exporter = new JRXlsExporter();
      exporter.setParameter(JRExporterParameter.JASPER_PRINT, print);
      exporter.setParameter(JRXlsExporterParameter.IS_DETECT_CELL_TYPE, Boolean.TRUE);
      exporter.setParameter(JRXlsExporterParameter.IS_WHITE_PAGE_BACKGROUND, Boolean.TRUE);
      exporter.setParameter(JRXlsExporterParameter.IS_REMOVE_EMPTY_SPACE_BETWEEN_ROWS, Boolean.TRUE);
      exporter.setParameter(JRExporterParameter.OUTPUT_STREAM, outputStream);
      exporter.exportReport();
      outputStream.flush();
   }

   public void exportAsXlsx(JasperPrint print, String reportId, HttpServletResponse response) throws Exception {
      String exportType = ".xlsx";
      String password = ExportPasswordProvider.getPassword(TechnicianUtil.getDefaultAdminLoginId());
      String reportFileNameEncoded = URLEncoder.encode(reportId, "UTF-8");
      response.reset();
      if (StringUtil.isEmpty(password)) {
         response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
         response.setHeader("content-disposition", "inline;filename=" + reportFileNameEncoded + exportType);

         try (OutputStream outputStream = response.getOutputStream()) {
            this.exportAsXlsxToStream(print, outputStream);
         }
      } else {
         String exportDirectory = this.getTempDirectoryForExport();
         String fileName = exportDirectory + File.separator + reportFileNameEncoded + exportType;
         File file = new File(fileName);

         try (OutputStream outputStream = new FileOutputStream(file)) {
            this.exportAsXlsxToStream(print, outputStream);
         }

         this.exportAsEncryptedZip(password, exportDirectory, fileName, response);
      }
   }

   private void exportAsXlsxToStream(JasperPrint print, OutputStream outputStream) throws Exception {
      JRExporter exporter = new JRXlsxExporter();
      exporter.setParameter(JRExporterParameter.JASPER_PRINT, print);
      exporter.setParameter(JRXlsExporterParameter.IS_DETECT_CELL_TYPE, Boolean.TRUE);
      exporter.setParameter(JRXlsExporterParameter.IS_WHITE_PAGE_BACKGROUND, Boolean.TRUE);
      exporter.setParameter(JRXlsExporterParameter.IS_REMOVE_EMPTY_SPACE_BETWEEN_ROWS, Boolean.TRUE);
      exporter.setParameter(JRExporterParameter.OUTPUT_STREAM, outputStream);
      exporter.exportReport();
      outputStream.flush();
   }

   public void exportAsPdf(JasperPrint print, String reportId, HttpServletResponse response, HttpServletRequest request) throws Exception {
      try (OutputStream outputStream = response.getOutputStream()) {
         Locale locale = ResourceBundleMgr.getInstance().getClientLocale(request);
         response.setContentType("application/pdf");
         String reportFileNameEncoded = URLEncoder.encode(reportId, "UTF-8");
         response.setHeader("content-disposition", "attachment; filename=" + reportFileNameEncoded + ".pdf");
         this.exportAsPdfToStream(print, outputStream, locale);
      } catch (Exception var19) {
         OUT.log(Level.SEVERE, "Exception in exportAsPdf method :: " + var19.getMessage(), (Throwable)var19);
      }
   }

   public void exportAsPdfToStream(JasperPrint print, OutputStream output, Locale locale) throws JRException, IOException {
      this.removeBlankPage(print.getPages());
      JRDesignReportFont font = (JRDesignReportFont)JRDesignUtil.getPDFExporterFont(locale, true);
      JRExporter exporter = new JRPdfExporter();
      exporter.setParameter(JRPdfExporterParameter.CHARACTER_ENCODING, font.getPdfEncoding());
      print.setDefaultFont(font);
      exporter.setParameter(JRExporterParameter.JASPER_PRINT, print);
      exporter.setParameter(JRPdfExporterParameter.FORCE_LINEBREAK_POLICY, Boolean.TRUE);
      exporter.setParameter(JRExporterParameter.OUTPUT_STREAM, output);
      Long defaultAdminLoginId = TechnicianUtil.getDefaultAdminLoginId();
      String password = ExportPasswordProvider.getPassword(defaultAdminLoginId);
      if (!password.isEmpty()) {
         exporter.setParameter(JRPdfExporterParameter.OWNER_PASSWORD, password);
         exporter.setParameter(JRPdfExporterParameter.USER_PASSWORD, password);
         exporter.setParameter(JRPdfExporterParameter.IS_ENCRYPTED, Boolean.TRUE);
      }

      exporter.exportReport();
      output.flush();
   }

   public void exportAsCsv(JasperPrint print, String designFileName, HttpServletResponse response) throws Exception {
      String exportType = ".csv";
      String password = ExportPasswordProvider.getPassword(TechnicianUtil.getDefaultAdminLoginId());
      String reportFileNameEncoded = URLEncoder.encode(designFileName, "UTF-8");
      response.reset();
      if (StringUtil.isEmpty(password)) {
         response.setContentType("application/msexcel-comma");
         response.setHeader("content-disposition", "attachment;filename=" + URLEncoder.encode(reportFileNameEncoded + exportType, "UTF-8").replace("+", "%20"));

         try (OutputStream outputStream = response.getOutputStream()) {
            this.exportAsCsvToStream(print, outputStream);
         }
      } else {
         String exportDirectory = this.getTempDirectoryForExport();
         String fileName = exportDirectory + File.separator + reportFileNameEncoded + exportType;
         File file = new File(fileName);

         try (OutputStream outputStream = new FileOutputStream(file)) {
            this.exportAsCsvToStream(print, outputStream);
         }

         this.exportAsEncryptedZip(password, exportDirectory, fileName, response);
      }
   }

   private void exportAsCsvToStream(JasperPrint print, OutputStream outputStream) throws Exception {
      JRExporter exporter = new JRCsvExporter();
      exporter.setParameter(JRExporterParameter.JASPER_PRINT, print);
      exporter.setParameter(JRCsvExporterParameter.FIELD_DELIMITER, ",");
      exporter.setParameter(JRCsvExporterParameter.RECORD_DELIMITER, "\n");
      exporter.setParameter(JRExporterParameter.CHARACTER_ENCODING, System.getProperty("file.encoding"));
      exporter.setParameter(JRTextExporterParameter.CHARACTER_WIDTH, new Integer(200));
      exporter.setParameter(JRTextExporterParameter.CHARACTER_HEIGHT, new Integer(50));
      OUT.log(Level.INFO, "Export CSV Using JVM Encoding : " + System.getProperty("file.encoding"));
      exporter.setParameter(JRExporterParameter.OUTPUT_STREAM, outputStream);
      exporter.exportReport();
      outputStream.flush();
   }

   public void exportAsPdf(JasperPrint print, String toolID, Long schedule_id, String dir) throws Exception {
      try (OutputStream outputStream = new FileOutputStream(new File(dir + File.separator + toolID + ".pdf"))) {
         ResourceBundleMgr rbm = ResourceBundleMgr.getInstance();
         Long localeId = rbm.getUserLocaleId(1L);
         Locale locale = rbm.getLocale(localeId);
         this.exportAsPdfToStream(print, outputStream, locale);
      } catch (Exception var20) {
         OUT.log(Level.SEVERE, "Exception in exportAsPdf method :: " + var20.getMessage(), (Throwable)var20);
      }
   }

   public void exportAsCSV(JasperPrint print, String toolID, Long schedule_id, String dir) throws Exception {
      try (OutputStream outputStream = new FileOutputStream(new File(dir + File.separator + toolID + ".csv"))) {
         this.exportAsCsvToStream(print, outputStream);
      }
   }

   public void exportAsHTML(JasperPrint print, String toolID, Long schedule_id, String dir) throws Exception {
      try (OutputStream outputStream = new FileOutputStream(dir + File.separator + toolID + ".html")) {
         HashMap imagesMap = new HashMap();
         this.exportAsHTMLToStream(print, outputStream, imagesMap);
      } catch (Exception var18) {
         OUT.log(Level.SEVERE, "::Exception message in exportAsHTML ::" + var18.getMessage(), (Throwable)var18);
      }

      HtmlUtil.replaceBase64Image(dir + File.separator + toolID + ".html");
   }

   public void exportAsXLS(JasperPrint print, String toolID, Long schedule_id, String dir) throws Exception {
      try (OutputStream outputStream = new FileOutputStream(new File(dir + File.separator + toolID + ".xls"))) {
         this.exportAsXlsToStream(print, outputStream);
      }
   }

   public void exportAsXLSx(JasperPrint print, String toolID, Long schedule_id, String dir) throws Exception {
      try (OutputStream outputStream = new FileOutputStream(new File(dir + File.separator + toolID + ".xlsx"))) {
         this.exportAsXlsxToStream(print, outputStream);
      }
   }

   public static void protectFilesWithPassword(String password, String dir) throws Exception {
      try {
         String zipFileName = dir + File.separator + "adssp-reports.zip";
         File directory = new File(dir);
         File[] files = directory.listFiles();
         if (files != null) {
            createEncryptedZip(Arrays.asList(files), password, zipFileName);

            for (File file : files) {
               com.manageengine.ads.fw.util.FileUtil.deleteFile(file);
            }
         }
      } catch (Exception var9) {
         OUT.log(Level.SEVERE, "Exception in protectFilesWithPassword method :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void checkAndProtectReportAttachment(JSONObject props, String dir, String attachType, String fileFormat) throws Exception {
      Long defaultAdminLoginId = TechnicianUtil.getDefaultAdminLoginId();
      String password = ExportPasswordProvider.getPassword(defaultAdminLoginId);
      if ("ZIP".equals(attachType) && password.isEmpty()) {
         ZipUtility.addtoZip(dir, "adssp-reports.zip", true);
         props.put("ATTACHMENT_TYPE", "ZIP");
      } else if (!password.isEmpty() && (!"PDF".equalsIgnoreCase(fileFormat) || "ZIP".equals(attachType))) {
         protectFilesWithPassword(password, dir);
         props.put("ATTACHMENT_TYPE", "ZIP");
      }
   }

   private void removeBlankPage(List<JRPrintPage> pages) {
      try {
         Iterator<JRPrintPage> i = pages.iterator();

         while (i.hasNext()) {
            JRPrintPage page = i.next();
            if (page.getElements().size() == 0) {
               i.remove();
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public JasperPrint getReport(String bpath, String dFile, Map reportParams, JRDataSource jrds) throws Exception {
      JasperPrint print = new JasperPrint();

      try {
         OUT.log(Level.INFO, " Get Report with FIle Name : " + dFile + ", and Report Params :  " + reportParams + ", Data Source : " + jrds);
         String compileFileName = bpath + "resources" + File.separator + "jasperxml" + File.separator + "jasper" + File.separator + dFile + ".jasper";
         print = JasperFillManager.fillReport(compileFileName, reportParams, jrds);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return print;
   }

   private ReportDataProviderInterface getReportDataProvider(JSONObject requestObject, HttpServletRequest request) {
      ReportDataProvider reportProvider = null;
      String reportId = requestObject.optString("REPORT_ID", null);
      Object var5;
      if (reportId.equalsIgnoreCase(String.valueOf(110)) || reportId.equalsIgnoreCase(String.valueOf(119))) {
         var5 = new NotifyAuditReportDataProvider(requestObject, request);
      } else if (reportId.equals("104")
         || reportId.equals("105")
         || reportId.equals("107")
         || reportId.equals("115")
         || reportId.equals("116")
         || reportId.equals("117")) {
         var5 = new EnrollReportDataProvider(requestObject, request);
      } else if (reportId.equals("109")) {
         var5 = new SecurityQAReportDataProvider(request, requestObject);
      } else if (reportId.equals("306")) {
         var5 = new RestrictedUsersDataProvider(requestObject, request);
      } else if (reportId.equals("401") || reportId.equals(String.valueOf(402))) {
         var5 = new LogonAgentInstallationHandler().new GinaReportDataProvider(requestObject, request);
      } else if (reportId.equals(String.valueOf(120))) {
         var5 = new BlockedUsersHistoryAuditDataProvider(requestObject, request, true);
      } else {
         var5 = new AuditReportDataProvider(requestObject, request);
      }

      return (ReportDataProviderInterface)var5;
   }

   public ReportDataProviderInterface getReportDataProvider(String reportId, JSONObject props) {
      ReportDataProvider reportProvider = null;
      Object var4;
      if (reportId.equals("104")
         || reportId.equals("105")
         || reportId.equals("107")
         || reportId.equals("115")
         || reportId.equals("116") | reportId.equals("117")) {
         var4 = new EnrollReportDataProvider(reportId, props);
      } else if (reportId.equals("109")) {
         var4 = new SecurityQAReportDataProvider(props);
      } else if (reportId.equals("110") || reportId.equals("119")) {
         var4 = new NotifyAuditReportDataProvider(reportId, props);
      } else if (reportId.equals(String.valueOf(120))) {
         var4 = new BlockedUsersHistoryAuditDataProvider(props);
      } else if (LogonAgentConstants.AGENT_INSTALLATION_REPORT_IDS.contains(reportId)) {
         var4 = new LogonAgentInstallationHandler().new GinaReportDataProvider(props);
      } else {
         var4 = new AuditReportDataProvider(reportId, props);
      }

      return (ReportDataProviderInterface)var4;
   }

   public JasperPrint getReportsPrintObject(String reportId, String reportType, HashMap inputParams, ArrayList list) {
      try {
         String reportFileName = (String)inputParams.get("JESPA_FILE_NAME");
         ArrayList attributeList = ReportAttributeHandler.getInstance().getViewColumn(Integer.parseInt(reportId), (String)inputParams.get("domainName"), true);
         String basePath = (String)inputParams.get("BASE_PATH");
         reportFileName = basePath + "resources" + File.separator + "jasperreports" + File.separator + "jrxml" + File.separator + reportFileName;
         Hashtable multipleValuesSids = new Hashtable();
         ReportJRDataSource dataSource = new ReportJRDataSource(list, multipleValuesSids);
         JasperDesign jasperDesign = JRXmlLoader.load(reportFileName);
         if (reportType.toLowerCase().indexOf("xls") != -1 || reportType.toLowerCase().indexOf("csv") != -1) {
            JRDesignBand titleBand = (JRDesignBand)jasperDesign.getTitle();
            JRElement[] titleBandElements = titleBand.getElements();

            for (int i = 0; i < titleBandElements.length; i++) {
               titleBand.removeElement((JRDesignElement)titleBandElements[i]);
            }

            titleBand.setHeight(0);
            JRDesignBand pageHeaderBand = (JRDesignBand)jasperDesign.getPageHeader();
            JRElement[] pageHeaderBandElements = pageHeaderBand.getElements();

            for (int i = 0; i < pageHeaderBandElements.length; i++) {
               pageHeaderBand.removeElement((JRDesignElement)pageHeaderBandElements[i]);
            }

            pageHeaderBand.setHeight(0);
            JRDesignBand pageFooterBand = (JRDesignBand)jasperDesign.getPageFooter();
            JRElement[] pageFooterBandElements = pageFooterBand.getElements();

            for (int i = 0; i < pageFooterBandElements.length; i++) {
               pageFooterBand.removeElement((JRDesignElement)pageFooterBandElements[i]);
            }

            pageFooterBand.setHeight(0);
            inputParams.put("IS_IGNORE_PAGINATION", Boolean.TRUE);
         } else if (reportType.toLowerCase().indexOf("html") != -1 || reportType.toLowerCase().indexOf("pdf") != -1) {
            inputParams.put("IS_IGNORE_PAGINATION", Boolean.FALSE);
         }

         JRDesignBand coloumnHeaderBand = (JRDesignBand)jasperDesign.getColumnHeader();
         JRDesignBand detailBand = (JRDesignBand)jasperDesign.getDetail();
         Hashtable columnWidths = JRDesignUtil.calculateWidth(attributeList, list, multipleValuesSids, reportType, (HttpServletRequest)null);
         JRDesignUtil.fillBand(columnWidths, jasperDesign, coloumnHeaderBand, detailBand, attributeList, reportType);
         JasperReport jasperReport = JasperCompileManager.compileReport(jasperDesign);
         return JasperFillManager.fillReport(jasperReport, inputParams, dataSource);
      } catch (Exception var19) {
         OUT.log(Level.INFO, "Exception in getReportsPrint Method  ", (Throwable)var19);
         return null;
      }
   }

   public void generateReport(HttpServletRequest request, HttpServletResponse response, String reportId, String reportType, JSONObject requestObject) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      new JSONObject();

      try {
         String basepath = request.getSession().getServletContext().getRealPath("/");
         Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
         String domainName = CommonUtil.isADSSPDomain(request.getParameter("DOMAIN_NAME"))
            ? rb.getString("adssp.common.text.adssp_authentication")
            : request.getParameter("DOMAIN_NAME");
         boolean isInheritChildOUs = ReportHandler.isChildOUsInherited(loginId, Long.valueOf(reportId), domainName);
         requestObject.put("DONT_INHERIT_OUS", !isInheritChildOUs);
         ReportDataProvider reportProvider = (ReportDataProvider)this.getReportDataProvider(requestObject, request);
         if (!reportProvider.isDataAvailable()) {
            return;
         }

         JRDataSource jrds = reportProvider.getJRDataSource();
         HashMap reportParams = (HashMap)reportProvider.getReportParams();
         reportType = reportType.toLowerCase();
         reportParams.put("reportType", reportType);
         reportParams.put("REPORT_ID", reportId);
         reportParams.put("reportId", reportId);
         reportParams.put("GENERATED_AT", CommonUtil.getLocalizedString(TimeZoneUtil.getTimeInCustomFormat(new Date().getTime(), requestObject)));
         if (reportId.equalsIgnoreCase("110")) {
            String schedulerName = request.getParameter("SCHEDULER_NAME") != null && !request.getParameter("SCHEDULER_NAME").equalsIgnoreCase("")
               ? request.getParameter("SCHEDULER_NAME")
               : "";
            reportParams.put("SCHEDULER_NAME", schedulerName);
         }

         Locale locale = ResourceBundleMgr.getInstance().getBundle(request).getLocale();
         String userLang = locale.getLanguage();
         reportParams.put("reportLan", userLang);
         if (reportId != null) {
            String computersType = requestObject.optString("COMPUTERS_TYPE");
            JSONObject exportSettings = ReportExportUtil.getExportSettings(
               reportType, Integer.valueOf(computersType.equalsIgnoreCase("ERROR") ? "402" : reportId)
            );
            reportParams.put("EXS_LOGO_PATH", exportSettings.get("EXS_LOGO_PATH"));
            reportParams.put("EXS_LOGO_IN_ALL_HEADER", exportSettings.get("EXS_LOGO_IN_ALL_HEADER"));
            reportParams.put("EXS_DESCRIPTION", exportSettings.get("EXS_DESCRIPTION"));
            if (rb.getString(exportSettings.optString("EXS_DESCRIPTION", null)) != null) {
               reportParams.put("EXS_DESCRIPTION", rb.getString(exportSettings.optString("EXS_DESCRIPTION", null)));
            }
         }

         String designFileName = reportProvider.getDesignFileName();
         request.setAttribute("TITLE", reportParams.get("title"));
         if (reportType.toLowerCase().indexOf("xls") != -1 || reportType.toLowerCase().indexOf("csv") != -1) {
            reportParams.put("IS_IGNORE_PAGINATION", Boolean.TRUE);
         } else if (reportType.toLowerCase().indexOf("html") != -1 || reportType.toLowerCase().indexOf("pdf") != -1) {
            reportParams.put("IS_IGNORE_PAGINATION", Boolean.FALSE);
         }

         OUT.log(Level.INFO, "basepath :" + basepath);
         OUT.log(Level.INFO, "jrds :" + jrds);
         OUT.log(Level.INFO, "reportParams :" + reportParams);
         OUT.log(Level.INFO, "designFileName :" + designFileName);
         String exportFileName = "ADSSPReport";
         String reportFileName = "ADSSPReports";
         if (request.getAttribute("reportFileName") != null) {
            reportFileName = (String)request.getAttribute("reportFileName");
         }

         new JasperPrint();
         if (!StringUtil.isEmpty(domainName)) {
            reportParams.put("domainNameHeader", rb.getString("adssp.common.text.domain_name"));
            reportParams.put("domainName", domainName);
         }

         if (reportId.equals(String.valueOf(116)) && CommonUtil.isLocalUserDomain(domainName)) {
            reportParams.put("NAME", rb.getString("adssp.configuration.tech_name"));
         }

         JasperPrint print;
         if (reportId.equals(String.valueOf(110)) && requestObject.optBoolean("IS_LAST_RUN_REPORT", false)) {
            print = this.getReport(basepath, designFileName, reportParams, jrds);
         } else if (ReportHandler.isDynamicExportedReport(reportId)) {
            reportParams.put("BASE_PATH", request.getSession().getServletContext().getRealPath("/"));
            reportParams.put("JESPA_FILE_NAME", designFileName);
            ArrayList list = (ArrayList)reportProvider.getList();
            print = this.getReportsPrintObject(reportId, reportType, reportParams, list);
         } else {
            print = this.getReport(basepath, designFileName, reportParams, jrds);
         }

         if (request.getAttribute("STORAGE_PATH") != null) {
            String dir = (String)request.getAttribute("STORAGE_PATH");
            ReportExportUtil.exportAs(reportType, print, reportFileName, null, dir);
         } else if (reportType.toLowerCase().indexOf("pdf") != -1) {
            response.reset();
            this.exportAsPdf(print, exportFileName, response, request);
            OUT.log(Level.INFO, "Export pdf completed successfully");
         } else if (reportType.toLowerCase().indexOf("jpg") != -1) {
            this.exportAsJpeg(print, exportFileName, response);
         } else if (reportType.toLowerCase().indexOf("html") != -1) {
            boolean isPrintableView = Boolean.parseBoolean(request.getParameter("PRINTABLE_VIEW"));
            this.exportAsHtml(print, exportFileName, response, request.getSession(), isPrintableView);
            OUT.log(Level.INFO, "Export html completed successfully");
         } else if (reportType.toLowerCase().indexOf("xlsx") != -1) {
            this.exportAsXlsx(print, exportFileName, response);
            OUT.log(Level.INFO, "Export XLSX completed successfully");
         } else if (reportType.toLowerCase().indexOf("xls") != -1) {
            this.exportAsXls(print, exportFileName, response);
            OUT.log(Level.INFO, "Export XLS completed successfully");
         } else if (reportType.toLowerCase().indexOf("csv") != -1) {
            this.exportAsCsv(print, exportFileName, response);
            OUT.log(Level.INFO, "Export CSV completed successfully");
         } else {
            OUT.log(Level.INFO, "Unrecognized report format " + reportType);
         }
      } catch (Exception var22) {
         OUT.log(Level.WARNING, "Exception occured while exporting" + var22);
         var22.printStackTrace();
      }
   }
}
