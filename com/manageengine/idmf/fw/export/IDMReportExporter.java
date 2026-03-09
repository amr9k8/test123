package com.manageengine.idmf.fw.export;

import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.Closeable;
import java.io.File;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class IDMReportExporter {
   private static final Logger LOGGER = Logger.getLogger(IDMReportExporter.class.getName());
   private static final ArrayList<String> DATEFIELDS = new ArrayList<>(
      Arrays.asList(
         "TIMESTAMP",
         "CREATED_TIME",
         "SUSPENDED_TIME",
         "MODIFIED_TIME",
         "LAST_LOGIN",
         "LOGON_TIME",
         "INITIAL_ASSIGNED_TIME",
         "LAST_ACTIVITY",
         "DELETED_TIME",
         "REASSIGNED_TIME"
      )
   );
   private static final int UPDATE_INTERVAL = Integer.parseInt(ObjectFactory.getServiceProperty("ads.export.update_interval_on_percentage", "10"));
   protected ADSResourceBundle rb;
   public IDMReportExporter.ExportConfig exporter;
   public ExportAdapter exportAdapter;
   public JSONArray exportReportColumns;
   public int exportedRows = 0;
   public int rowCount = 0;

   public static boolean isNull(Object val) {
      return val == null || val instanceof String && (((String)val).isEmpty() || ((String)val).trim().isEmpty());
   }

   public void onStart(IDMReportExporter.ExportConfig exporter) throws Exception {
      this.rb = I18N.getInstance().getBundle();
      this.exporter = exporter;
      this.exportReportColumns = exporter.exportReportColumns;
      this.exportAdapter = exporter.exportAdapter;
   }

   public void onNext(Object[] values) throws Exception {
      this.rowCount++;
      this.exportedRows++;
      if (this.rowCount < this.exporter.getTotalCount() && this.rowCount % UPDATE_INTERVAL == 0) {
         LOGGER.log(Level.INFO, "Updating updateExportedEntries in next on condition ");
         this.exportAdapter.updateExportedEntries(this.exporter.getExportId(), this.exportedRows);
      }
   }

   public void onComplete() throws Exception {
      this.exportAdapter.updateExportedEntries(this.exporter.getExportId(), this.exportedRows);
   }

   public String[] handleData(Object[] values) throws Exception {
      String[] customValues = new String[this.exportReportColumns.length()];
      String exportType = this.exporter.exportType.getFileExtension();
      String lineSeperator = this.exporter.exportType.getExportTypeLineSeparator();
      if (this.exportAdapter != null) {
         for (int i = 0; i < this.exportReportColumns.length(); i++) {
            JSONObject exportColumn = this.exportReportColumns.getJSONObject(i);
            String dataString = this.exporter
               .dataHandler
               .handleValue(exportColumn.getString("FIELD_NAME"), exportColumn.getString("FIELD_DISPLAY_NAME"), values[i], this.exporter);
            if (!exportType.equalsIgnoreCase("html")) {
               dataString = dataString.replaceAll("\\$line_sep\\$", lineSeperator);
            }

            customValues[i] = dataString;
         }
      } else {
         for (int i = 0; i < this.exportReportColumns.length(); i++) {
            Object val = values[i];
            String dataString = isNull(val) ? "-" : (val instanceof String ? (String)val : val.toString());
            if (!exportType.equalsIgnoreCase("html")) {
               dataString = dataString.replaceAll("\\$line_sep\\$", lineSeperator);
            }

            customValues[i] = dataString;
         }
      }

      return customValues;
   }

   public String exportChart() {
      return JRDesignUtil.exportSVGAsImage(this.exporter.chartSVG, this.exporter.exportId);
   }

   public void safeClose(Closeable closeable) {
      if (closeable != null) {
         try {
            closeable.close();
         } catch (Exception var3) {
         }
      }
   }

   public static class ExportConfig {
      private static final Logger LOGGER = Logger.getLogger(IDMReportExporter.ExportConfig.class.getName());
      public static final String JRXML_MODEL = new File(IDMExportHandler.getBasePath()).getPath()
         + File.separator
         + "jrxml"
         + File.separator
         + "IDMJasperDesign.xml";
      public Long exportId;
      public Integer totalCount;
      public String title;
      public String reportName;
      public String description;
      public JSONArray headerProperties = new JSONArray();
      public boolean excludeLogoInAllHeaders = true;
      private String chartSVG = null;
      private static String logoPath = null;
      public JSONArray exportReportColumns = new JSONArray();
      public IDMReportExporter.ExportConstants.ExportType exportType;
      public IDMExportInterface.DataProvider dataProvider;
      public IDMExportInterface.DataHandler dataHandler;
      public ExportAdapter exportAdapter;
      private IDMReportExporter reportExporter;
      private String uniqueFileName;
      public Boolean isPasswordProtected = false;
      private String password;
      public OutputStream outputStream;
      public Boolean isEmpty = false;

      public IDMReportExporter.ExportConfig setExportId(Long exportId) {
         this.exportId = exportId;
         return this;
      }

      public IDMReportExporter.ExportConfig setTitle(String title) {
         this.title = title;
         return this;
      }

      public IDMReportExporter.ExportConfig setReportName(String reportName) {
         this.reportName = reportName;
         return this;
      }

      public IDMReportExporter.ExportConfig setDescription(String description) {
         this.description = description;
         return this;
      }

      public IDMReportExporter.ExportConfig setExportReportColumns(JSONArray exportReportColumns) {
         this.exportReportColumns = exportReportColumns;
         return this;
      }

      public IDMReportExporter.ExportConfig setExportType(String extension) {
         this.exportType = IDMReportExporter.ExportConstants.ExportType.getExportTypeFromExtension(extension);
         return this;
      }

      public IDMReportExporter.ExportConfig setExcludeLogoInAllHeaders(boolean excludeLogoInAllHeaders) {
         this.excludeLogoInAllHeaders = excludeLogoInAllHeaders;
         return this;
      }

      public IDMReportExporter.ExportConfig setChartSVG(String chartSVG) throws Exception {
         this.chartSVG = chartSVG;
         return this;
      }

      public IDMReportExporter.ExportConfig setLogoPath(String logoPath) {
         IDMReportExporter.ExportConfig.logoPath = logoPath;
         return this;
      }

      public IDMReportExporter.ExportConfig setOutputStream(OutputStream outputStream) throws Exception {
         this.outputStream = outputStream;
         return this;
      }

      public IDMReportExporter.ExportConfig setTotalCount(Integer totalCount) {
         this.totalCount = totalCount;
         return this;
      }

      public void setUniqueFileName(String fileName) {
         this.uniqueFileName = fileName;
      }

      public void setPassword(String password) {
         this.isPasswordProtected = true;
         this.password = password;
      }

      public IDMReportExporter.ExportConfig addHeaderProperty(String key, String value) {
         try {
            this.headerProperties.put(new JSONObject().put(key, value));
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, var4.getMessage());
         }

         return this;
      }

      public Long getExportId() {
         return this.exportId;
      }

      public String getTitle() {
         return this.title;
      }

      public String getReportName() {
         return this.reportName;
      }

      public String getDescription() {
         return this.description;
      }

      public IDMReportExporter getReportExporter() {
         return this.reportExporter;
      }

      public JSONArray getExportReportColumns() {
         return this.exportReportColumns;
      }

      public String getLogoPath() {
         return IDMExportHandler.getLogoPath();
      }

      public void deleteTempLogoFile() {
         IDMExportHandler.deleteLogoFile();
      }

      public String getChartSVG() {
         return this.chartSVG;
      }

      public OutputStream getOutputStream() {
         return this.outputStream;
      }

      public Integer getTotalCount() {
         return this.totalCount;
      }

      public String getUniqueFileName() {
         return this.uniqueFileName;
      }

      public String getPassword() {
         return this.password;
      }

      public void export() throws Exception {
         try {
            if (this.reportExporter == null) {
               switch (this.exportType) {
                  case CSV:
                     this.reportExporter = new CSVExporter();
                     break;
                  case XLS:
                     this.reportExporter = new XLSExporter();
                     break;
                  case HTML:
                     this.reportExporter = new HTMLExporter();
                     break;
                  default:
                     this.reportExporter = new PDFExporter();
               }
            }

            this.reportExporter.onStart(this);
            this.dataProvider.onStart(this);
         } catch (Exception var2) {
            LOGGER.log(Level.SEVERE, "Error occurred in exporter : " + var2.getMessage(), (Throwable)var2);
            throw new Exception(var2);
         }
      }
   }

   public static class ExportConstants {
      public static enum ExportType {
         PDF,
         HTML,
         CSV,
         XLS;

         public static IDMReportExporter.ExportConstants.ExportType getExportTypeFromExtension(String extension) {
            if (extension == null) {
               return PDF;
            } else {
               extension = extension.toLowerCase();
               if (extension.endsWith("csv")) {
                  return CSV;
               } else if (extension.endsWith("xls")) {
                  return XLS;
               } else {
                  return extension.endsWith("html") ? HTML : PDF;
               }
            }
         }

         public static String getExportTypeLineSeparator(String extension) {
            if (extension == null) {
               return "\n";
            } else {
               extension = extension.toLowerCase();
               if (extension.endsWith("csv")) {
                  return ";";
               } else if (extension.endsWith("xls")) {
                  return ";";
               } else {
                  return extension.endsWith("html") ? "</br>" : "\n";
               }
            }
         }

         public String getExportTypeLineSeparator() {
            String extension = this.getFileExtension();
            return getExportTypeLineSeparator(extension);
         }

         public String getFileExtension() {
            return this.toString().toLowerCase();
         }

         public void setResponseHeader(HttpServletResponse response, String fileName) {
            response.reset();
            String var3 = this.getFileExtension();
            switch (var3) {
               case "csv":
                  response.setContentType("application/msexcel-comma");
                  response.setHeader("content-disposition", "attachment;filename=\"" + fileName + "\"");
                  break;
               case "pdf":
                  response.setContentType("application/pdf");
                  response.setHeader("content-disposition", "attachment;filename=\"" + fileName + "\"");
                  break;
               case "xls":
                  response.setContentType("application/xls");
                  response.setHeader("content-disposition", "attachment;filename=\"" + fileName + "\"");
               case "html":
            }
         }
      }
   }
}
