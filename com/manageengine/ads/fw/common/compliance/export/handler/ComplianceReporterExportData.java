package com.manageengine.ads.fw.common.compliance.export.handler;

import com.manageengine.ads.fw.common.compliance.export.design.ComplianceReporterItextDesign;
import com.manageengine.ads.fw.common.export.ExportManager;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.lingala.zip4j.io.outputstream.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceReporterExportData extends ComplianceExportData {
   private static final Logger LOGGER = Logger.getLogger(ComplianceReporterExportData.class.getName());

   @Override
   public void init(Long exportId, JSONObject requestObject) throws Exception {
      super.init(exportId, requestObject);
      this.setExportFolder(ObjectFactory.getServiceProperty("export.output_dir", ""));
      this.setExportName(requestObject.optString("EXPORT_NAME"));
      this.setDesign(new ComplianceReporterItextDesign());
      this.setExportModule(requestObject.optString("EXPORT_MODULE"));
      JSONObject dateJson = new JSONObject(requestObject.optString("criteria", new JSONObject().toString()));
      this.setDateInfo(dateJson.getJSONObject("DATE"));
      this.setExportMode(requestObject.optInt("EXPORT_MODE", 3));

      try {
         this.setupdateExportEntries(false);
         this.populateReportExportData(requestObject, this.getExportMode(), false);
         this.exportAdapter.updateExportStatus(this.getExportId(), "EXPORTING", this.getExportFileName(), this.getStartedTime());
         if (this.getExportMode() != 4 && this.getExportMode() != 5) {
            if (this.isSameProduct()) {
               String outputFileName = this.getExportFolder() + this.getExportFileName() + ".zip";
               LOGGER.log(Level.INFO, "Compliance Export outputFileName - {0}", outputFileName);
               this.setOutputStream(ObjectFactory.getInstance().getFileAdapter().writeUserFile(outputFileName));
               this.setOutFileName(outputFileName);
            }

            this.createZipForIndividualReports(this.getExportMode() != 3);
            if (this.getExportMode() == 3
               || this.exportAdapter.getExportStatus(this.getExportId()).equals("CANCELLING")
               || this.exportAdapter.getExportStatus(this.getExportId()).equals("STOPPED")) {
               this.setExportcomplete(true);
               return;
            }

            if (this.isSameProduct()) {
               this.zipOutputStream = (ZipOutputStream)this.getOutputStream();
               this.zipOutputStream.closeEntry();
               this.zipOutputStream
                  .putNextEntry(ExportManager.getZipParams(this.resourceBundle.getString("ads.complance.overview") + "." + this.getType(), this.getPassword()));
            } else {
               this.setOutFileName(this.getExportFolder() + this.resourceBundle.getString("ads.complance.overview") + "." + this.getType());
               LOGGER.log(Level.INFO, "Compliance Export outputFileName - {0}", this.getOutFileName());
            }

            if (this.exportAdapter.getExportStatus(this.getExportId()).equals("CANCELLING")) {
               return;
            }

            this.setReportOverviewExportData();
         } else {
            this.setReportOverviewExportData();
            String outputFileName = this.getExportFolder() + this.getExportFileName() + ".zip";
            LOGGER.log(Level.INFO, "Compliance Export outputFileName - {0}", outputFileName);
            if (this.isPasswordProtected()) {
               this.zipOutputStream = new ZipOutputStream(
                  ObjectFactory.getInstance().getFileAdapter().writeUserFile(outputFileName), this.getPassword().toCharArray()
               );
            } else {
               this.zipOutputStream = new ZipOutputStream(ObjectFactory.getInstance().getFileAdapter().writeUserFile(outputFileName));
            }

            this.zipOutputStream
               .putNextEntry(ExportManager.getZipParams(this.resourceBundle.getString("ads.complance.overview") + "." + this.getType(), this.getPassword()));
            this.setOutputStream(this.zipOutputStream);
            this.setOutFileName(outputFileName);
         }

         if (this.getType().equals("csv")) {
            this.setPassword(null);
         }
      } catch (Exception var7) {
         try {
            this.exportAdapter.updateExportStatus(this.getExportId(), "FAILED");
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Exception occurred while closing Stream", (Throwable)var7);
         }

         LOGGER.log(Level.SEVERE, String.format("Exception occurred during Compliance Export | Export ID : %s", exportId), (Throwable)var7);
         throw new Exception("FAILED");
      }
   }

   @Override
   public JSONObject getIndexParams() {
      JSONObject jsonObject = new JSONObject();
      if ("pdf".equalsIgnoreCase(this.getType())) {
         JSONArray tableValues = new JSONArray();
         tableValues.put(
            new JSONObject()
               .put(
                  this.resourceBundle.getString("ads.compliance.export.fromTime"),
                  this.getDateTimefromSeconds(this.getExportUnixTime("startDate", "startTime"))
               )
         );
         tableValues.put(
            new JSONObject()
               .put(this.resourceBundle.getString("ads.compliance.export.toTime"), this.getDateTimefromSeconds(this.getExportUnixTime("endDate", "endTime")))
         );
         tableValues.put(
            new JSONObject().put(this.resourceBundle.getString("ads.compliance.export.generateTime"), this.getDateTimefromSeconds(this.getStartedTime()))
         );
         jsonObject.put("tableValues", tableValues);
         jsonObject.put("reportName", super.getExportName());
         jsonObject.put("indexImagePath", System.getProperty("server.home") + File.separator + ObjectFactory.getServiceProperty("export.main_image", ""));
         return jsonObject;
      } else {
         return jsonObject;
      }
   }
}
