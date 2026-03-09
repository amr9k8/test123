package com.manageengine.ads.fw.common.export.itext;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.manageengine.ads.fw.common.export.ExportData;
import com.manageengine.ads.fw.common.export.ExportHandler;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.export.itext.datasource.DataSource;
import com.manageengine.ads.fw.common.export.itext.design.ITextDesign;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.awt.Image;
import java.io.OutputStream;
import java.util.List;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.CompressionLevel;
import net.lingala.zip4j.model.enums.CompressionMethod;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.json.JSONObject;

public class ITextHandler {
   public static final String EXPORT_ITEM_TYPE_IMAGE = "ITEM_IMAGE";
   public static final String EXPORT_ITEM_TYPE_TABLE = "ITEM_TABLE";
   private static final String NO_DATA = "ads.export.noData";
   private static final String KEY_PDF_FONT = "ads.export.pdf_font";
   private static final String KEY_PDF_ENCODING = "ads.export.pdf_encoding";
   private static final String KEY_CSV_ENCODING = "csv.encoding";
   private static final String DEFAULT_CSV_ENCODING = "UTF-8";
   private static final int UPDATE_INTERVAL_PERCENTAGE = Integer.parseInt(ObjectFactory.getServiceProperty("ads.export.update_interval_on_percentage", "1"));

   public static void exportAsPdf(ExportData exportData) throws Exception {
      long totalEntries = exportData.getTotalEntries();
      long updateInterval = Math.min(totalEntries * UPDATE_INTERVAL_PERCENTAGE / 100L, 10000L);
      updateInterval = updateInterval > 0L ? updateInterval : 1L;
      Document document = null;
      OutputStream outputStream = null;
      ITextDesign design = exportData.getDesign();

      try {
         List<ExportItem> exportItems = exportData.getExportItems();
         outputStream = exportData.getOutputStream();
         document = new Document(exportData.getPage());
         PdfWriter pdfWriter = PdfWriter.getInstance(document, outputStream);
         if (!exportData.getIsMultiReportExport()) {
            String password = exportData.getPassword();
            if (password != null) {
               pdfWriter.setEncryption(password.getBytes(), password.getBytes(), 2068, 2);
               pdfWriter.createXmpMetadata();
            }
         }

         document.setMargins(20.0F, 20.0F, 40.0F, 50.0F);
         document.open();
         JSONObject indexParams = exportData.getIndexPageParams();
         Font font = new Font(1);
         String pdfFont = CommonUtil.getProductParamValue("ads.export.pdf_font", i18nText("ads.export.pdf_font"));
         if (!pdfFont.equalsIgnoreCase("ads.export.pdf_font")) {
            String pdfEncoding = CommonUtil.getProductParamValue("ads.export.pdf_encoding", i18nText("ads.export.pdf_encoding"));
            BaseFont baseFont = BaseFont.createFont(pdfFont, pdfEncoding, false);
            font = new Font(baseFont);
         }

         design.setFont(font);
         pdfWriter.setPageEvent(design.getPageEventHandler(indexParams));
         design.fillIndexPage(document, pdfWriter, indexParams);
         long exportedEntries = 0L;
         ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
         boolean isStopped = "CANCELLING".equals(exportAdapter.getExportStatus(exportData.getExportId()));
         if (!isStopped && exportItems != null && exportItems.size() > 0) {
            for (ExportItem exportItem : exportItems) {
               if (exportItem.getTitle() != null) {
                  design.addTitle(document, exportItem, pdfWriter);
               }

               if ("ITEM_IMAGE".equals(exportItem.getType())) {
                  DataSource dataSource = exportItem.getDataSource();
                  if (dataSource != null && dataSource.hasNext()) {
                     design.addImageToDocument(document, pdfWriter, (Image)dataSource.next(), exportItem.getParams());
                  } else {
                     design.fillWithNoData(document);
                  }
               } else if (!"ITEM_TABLE".equals(exportItem.getType())) {
                  design.handleCustomItemType(document, font, exportItem, pdfWriter);
               } else {
                  DataSource dataSource = exportItem.getDataSource();
                  if (dataSource != null && dataSource.getTotalCount() != 0L) {
                     JSONObject params = exportItem.getParams();
                     PdfPTable table = design.initNewTable(document, params);

                     for (int index = 0;
                        !isStopped && dataSource.hasNext() && (totalEntries == 0L || exportedEntries < totalEntries);
                        isStopped = isStopped || ObjectFactory.getInstance().getExportAdapter().shouldStopExport(exportData.getStartedTime())
                     ) {
                        JSONObject values = (JSONObject)dataSource.next();
                        design.populateTable(table, document, pdfWriter, params, ++index, values);
                        if (++exportedEntries % updateInterval == 0L && exportData.isupdateExportEntries()) {
                           pdfWriter.flush();
                           isStopped = ObjectFactory.getInstance().getExportAdapter().updateExportedEntries(exportData.getExportId(), exportedEntries);
                        }
                     }

                     dataSource.handleTermination();
                     design.completeTable(table, document, pdfWriter, params);
                  } else {
                     design.fillWithNoData(document);
                  }
               }
            }

            if (exportData.isupdateExportEntries()) {
               ObjectFactory.getInstance().getExportAdapter().updateExportedEntries(exportData.getExportId(), exportedEntries);
            }
         } else {
            design.fillWithNoData(document);
         }
      } finally {
         if (document != null) {
            document.close();
         }

         exportData.setOutputStream(null);
      }
   }

   private static void generateCsv(OutputStream outputStream, ExportData exportData, List<ExportItem> exportItems) throws Exception {
      long totalEntries = exportData.getTotalEntries();
      long updateInterval = Math.min(totalEntries * UPDATE_INTERVAL_PERCENTAGE / 100L, 10000L);
      updateInterval = updateInterval > 0L ? updateInterval : 1L;
      String csvEncoding = i18nText("csv.encoding");
      if (csvEncoding.equalsIgnoreCase("csv.encoding")) {
         csvEncoding = "UTF-8";
      }

      long exportedEntries = 0L;
      boolean isStopped = false;
      if (exportItems != null && exportItems.size() > 0) {
         for (int itemIndex = 0; !isStopped && itemIndex < exportItems.size(); itemIndex++) {
            ExportItem exportItem = exportItems.get(itemIndex);
            if (exportData.isSeparateFilesRequired() && itemIndex > 0) {
               ((ZipOutputStream)outputStream).putNextEntry(getZipParams(exportData, itemIndex));
            }

            if (exportItem.getTitle() != null) {
               outputStream.write((exportItem.getTitle() + "\n").getBytes(csvEncoding));
            }

            DataSource dataSource = exportItem.getDataSource();
            if (dataSource != null && dataSource.getTotalCount() != 0L) {
               for (int index = 0;
                  !isStopped && dataSource.hasNext() && (totalEntries == 0L || index <= totalEntries);
                  isStopped = isStopped || ObjectFactory.getInstance().getExportAdapter().shouldStopExport(exportData.getStartedTime())
               ) {
                  JSONObject values = (JSONObject)dataSource.next();
                  if (exportItem.isIndexNeeded()) {
                     outputStream.write(("\"" + (index == 0 ? "#" : index) + "\",").getBytes(csvEncoding));
                  }

                  outputStream.write(values.optString("data").getBytes(csvEncoding));
                  outputStream.write("\n".getBytes(csvEncoding));
                  if (index != 0 || exportItem.isCustomDesign()) {
                     exportedEntries++;
                  }

                  index++;
                  if (exportedEntries != 0L && exportedEntries % updateInterval == 0L && exportData.isupdateExportEntries()) {
                     isStopped = ObjectFactory.getInstance().getExportAdapter().updateExportedEntries(exportData.getExportId(), exportedEntries);
                  }
               }

               outputStream.write("\n".getBytes(csvEncoding));
            } else {
               outputStream.write("\"".getBytes(csvEncoding));
               outputStream.write(i18nText("ads.export.noData").getBytes(csvEncoding));
               outputStream.write("\"\n".getBytes(csvEncoding));
            }

            if (exportData.isSeparateFilesRequired()) {
               ((ZipOutputStream)outputStream).closeEntry();
            }
         }

         if (exportData.isupdateExportEntries()) {
            ObjectFactory.getInstance().getExportAdapter().updateExportedEntries(exportData.getExportId(), exportedEntries);
         }
      } else {
         outputStream.write(i18nText("ads.export.noData").getBytes(csvEncoding));
      }
   }

   public static void exportAsCSV(ExportData exportData) throws Exception {
      List<ExportItem> exportItems = exportData.getExportItems();
      if ((!exportData.isPasswordProtected() || exportData.getIsMultiReportExport()) && !exportData.isSeparateFilesRequired()) {
         generateCsv(exportData.getOutputStream(), exportData, exportItems);
      } else {
         ZipOutputStream zout = exportData.isPasswordProtected()
            ? new ZipOutputStream(exportData.getOutputStream(), exportData.getPassword().toCharArray())
            : new ZipOutputStream(exportData.getOutputStream());
         zout.putNextEntry(getZipParams(exportData, exportData.isSeparateFilesRequired() ? 0 : -1));
         generateCsv(zout, exportData, exportItems);
         zout.flush();
         zout.close();
      }
   }

   private static ZipParameters getZipParams(ExportData exportData) throws Exception {
      return getZipParams(exportData, -1);
   }

   private static ZipParameters getZipParams(ExportData exportData, int itemIndex) throws Exception {
      String fileName = ExportHandler.formReadableFileName(
         itemIndex == -1
            ? exportData.getOutFileName().replace(".zip", ".csv")
            : exportData.getExportItems().get(itemIndex).getTitle().replace(" ", "_") + ".csv"
      );
      ZipParameters zipParams = new ZipParameters();
      zipParams.setCompressionMethod(CompressionMethod.DEFLATE);
      zipParams.setCompressionLevel(CompressionLevel.NORMAL);
      zipParams.setFileNameInZip(fileName);
      if (exportData.isPasswordProtected()) {
         zipParams.setEncryptFiles(true);
         zipParams.setEncryptionMethod(EncryptionMethod.ZIP_STANDARD);
      }

      return zipParams;
   }

   private static String i18nText(String text) throws Exception {
      return I18N.getInstance().getBundle().handleGetObject(text).toString();
   }
}
