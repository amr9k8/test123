package com.manageengine.idmf.fw.export;

import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.io.BufferedWriter;
import java.io.OutputStream;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMAbstractExportTaskImpl implements IDMExportTaskInterface {
   private static final Logger LOGGER = Logger.getLogger(IDMAbstractExportTaskImpl.class.getName());

   @Override
   public String getBasePath() {
      return null;
   }

   @Override
   public String getLogoPath(String... logoFileName) {
      return null;
   }

   @Override
   public void deleteLogoFile() {
   }

   @Override
   public OutputStream getOutputStreamObj(JSONObject ouptputParams) {
      return null;
   }

   @Override
   public void setCurrentUserID(long userID) {
   }

   @Override
   public JSONObject getDateTimeFormat() {
      return PersonalizeUtil.getDateTimeFormat(UserHandler.getUserId());
   }

   @Override
   public JSONArray getExportCustomHeaders(JSONObject exportParams) {
      return null;
   }

   @Override
   public void fillHTMLNoData(BufferedWriter bw, HTMLExporter exporter) {
      try {
         bw.write("<tr>");
         bw.write(
            "<td colspan=\""
               + exporter.exportReportColumns.length()
               + "\" style=\"text-align:center;\"><h3>"
               + exporter.rb.getString("ads.reports.table.no_data_to_display")
               + "</h3></td>"
         );
         bw.write("</tr>");
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occured while setting empty data :: ", (Throwable)var4);
      }
   }
}
