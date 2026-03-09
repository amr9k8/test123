package com.manageengine.ads.fw.common.export;

import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.export.itext.ITextHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.CompressionLevel;
import net.lingala.zip4j.model.enums.CompressionMethod;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.json.JSONObject;

public class ExportManager {
   private static final Logger LOGGER = Logger.getLogger(ExportManager.class.getName());

   public static boolean export(Long exportId) {
      ExportData exportData = null;
      boolean isExportStatus = true;

      try {
         ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
         JSONObject exportDetails = exportAdapter.getExportParams(exportId);
         String exportModule = exportDetails.optString("EXPORT_MODULE", null);
         updateExportStatus(exportId, null, "INITIALIZING");
         exportData = (ExportData)ObjectFactory.getInstance().getImpl(exportModule + "_EXPORT_IMPL_CLASS", true);
         exportData.init(exportId, exportDetails);
         if (!exportData.isExportcomplete()) {
            setOutputStream(exportData);
            if (!exportAdapter.getExportStatus(exportId).equals("CANCELLING")) {
               updateExportStatus(exportId, exportData, "EXPORTING");
            }

            String type = exportData.getType();
            if ("csv".equals(type)) {
               ITextHandler.exportAsCSV(exportData);
            } else if ("pdf".equals(type)) {
               ITextHandler.exportAsPdf(exportData);
            }

            exportData.completeModuleExport();
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occurred during export", (Throwable)var15);
         updateExportStatus(exportId, null, "FAILED");
         isExportStatus = false;
      } finally {
         if (exportData != null && exportData.getOutputStream() != null) {
            try {
               exportData.getOutputStream().close();
            } catch (Exception var14) {
               LOGGER.log(Level.SEVERE, "Exception occurred while closing outputStream", (Throwable)var14);
            }
         }

         if (isExportStatus) {
            updateExportStatus(exportId, exportData, "COMPLETED");
         }
      }

      return isExportStatus;
   }

   private static void updateExportStatus(Long exportId, ExportData exportData, String status) {
      try {
         if (exportData != null) {
            ObjectFactory.getInstance().getExportAdapter().updateExportStatus(exportId, status, exportData.getOutFileName(), exportData.getStartedTime());
         } else {
            ObjectFactory.getInstance().getExportAdapter().updateExportStatus(exportId, status);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating status", (Throwable)var4);
      }
   }

   public static void setOutputStream(ExportData exportData) throws Exception {
      if (exportData.getOutputStream() == null) {
         if (exportData.getOutFileName() == null) {
            SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
            String outputFileName = ObjectFactory.getServiceProperty("ads.export.output_dir", "")
               + exportData.getExportName().replace(" ", "_")
               + "_"
               + dateFormat.format(new Date(exportData.getStartedTime()))
               + "_!"
               + UUID.randomUUID()
               + "."
               + exportData.getType();
            if ("csv".equals(exportData.getType()) && (exportData.isSeparateFilesRequired() || exportData.isPasswordProtected())) {
               outputFileName = outputFileName.replace(".csv", ".zip");
            }

            exportData.setOutFileName(outputFileName);
         }

         exportData.setOutputStream(ObjectFactory.getInstance().getFileAdapter().writeUserFile(exportData.getOutFileName()));
      }
   }

   public static ZipParameters getZipParams(String fileName, String password) throws Exception {
      ZipParameters zipParams = new ZipParameters();
      zipParams.setCompressionMethod(CompressionMethod.DEFLATE);
      zipParams.setCompressionLevel(CompressionLevel.NORMAL);
      zipParams.setFileNameInZip(ExportHandler.formReadableFileName(fileName));
      if (password != null) {
         zipParams.setEncryptFiles(true);
         zipParams.setEncryptionMethod(EncryptionMethod.ZIP_STANDARD);
      }

      return zipParams;
   }
}
