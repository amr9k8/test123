package com.manageengine.idmf.fw.export;

import com.adventnet.ds.query.DataSet;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.io.BufferedWriter;
import java.io.OutputStream;
import java.sql.Connection;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IDMExportHandler {
   Connection connection = null;
   DataSet dataSet = null;
   private static Logger logger = Logger.getLogger(IDMExportHandler.class.getName());
   private static final IDMExportTaskInterface EXPORT_TASK_ADAPTER;

   public static String getBasePath() {
      return EXPORT_TASK_ADAPTER.getBasePath();
   }

   public static String getLogoPath(String... logoFileName) {
      return EXPORT_TASK_ADAPTER.getLogoPath(logoFileName);
   }

   public static void deleteLogoFile() {
      EXPORT_TASK_ADAPTER.deleteLogoFile();
   }

   public static OutputStream getOutputStreamObj(JSONObject ouptputParams) {
      return EXPORT_TASK_ADAPTER.getOutputStreamObj(ouptputParams);
   }

   public static void setCurrentUserID(long userID) {
      EXPORT_TASK_ADAPTER.setCurrentUserID(userID);
   }

   public static JSONObject getDateTimeFormat() {
      return EXPORT_TASK_ADAPTER.getDateTimeFormat();
   }

   public static JSONArray getExportCustomHeaders(JSONObject exportParams) {
      return EXPORT_TASK_ADAPTER.getExportCustomHeaders(exportParams);
   }

   public static void fillHTMLNoData(BufferedWriter bw, HTMLExporter exporter) {
      EXPORT_TASK_ADAPTER.fillHTMLNoData(bw, exporter);
   }

   public void export(JSONObject exportParams, IDMReportExporter.ExportConfig exportConfig) throws Exception {
      IDMExportInterface.DataProvider dataProvider = (IDMExportInterface.DataProvider)ObjectFactory.getInstance()
         .getImpl("EXPORT_DATA_PROVIDER", new boolean[]{true});
      ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
      IDMExportInterface.DataHandler dataHandler = (IDMExportInterface.DataHandler)ObjectFactory.getInstance()
         .getImpl("EXPORT_DATA_HANDLER", new boolean[]{true});
      dataProvider.init(exportParams);
      exportConfig.dataProvider = dataProvider;
      exportConfig.exportAdapter = exportAdapter;
      exportConfig.dataHandler = dataHandler;
      exportConfig.setExportReportColumns(dataProvider.getExportColumns(exportParams));
      exportConfig.setExportType(exportParams.getString("TYPE"));
      exportConfig.setChartSVG(exportParams.optString("SVG", null));
      JSONObject exportSettings = exportParams.has("EXPORT_SETTINGS") ? exportParams.optJSONObject("EXPORT_SETTINGS") : new JSONObject();
      if (exportSettings.has("EXPORT_DESCRIPTION")) {
         exportConfig.addHeaderProperty("idmf.report.export.common.description", exportSettings.getString("EXPORT_DESCRIPTION"));
      }

      exportConfig.setExcludeLogoInAllHeaders(!exportSettings.optBoolean("LOGO_IN_ALL_HEADERS"));
      exportConfig.addHeaderProperty("idmf.report.export.common.generated_at", IDMCommonUtil.convertDateToTimeZone((Long)exportParams.get("STARTEDTIME")));
      JSONArray customHeaders = getExportCustomHeaders(exportParams);
      if (customHeaders != null) {
         for (int i = 0; i < customHeaders.length(); i++) {
            JSONObject jobj = customHeaders.getJSONObject(i);
            Iterator<String> itr = jobj.keys();
            String key = itr.next();
            exportConfig.addHeaderProperty(key, jobj.getString(key));
         }
      }

      exportConfig.setTitle(exportParams.optString("EXPORT_TILE"));
      exportConfig.setReportName(exportParams.optString("REPORTNAME"));
      dataProvider.constructSelectQuery(exportParams);
      exportAdapter.updateExportStatus(exportConfig.getExportId(), "EXPORTING");
      exportConfig.export();
   }

   static {
      IDMExportTaskInterface exportTaskAdapter = null;

      try {
         exportTaskAdapter = IDMAPIFactory.getExportTaskImpl();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error while initialising EXPORT_TASK_ADAPTER :: ", (Throwable)var5);
      } finally {
         EXPORT_TASK_ADAPTER = exportTaskAdapter;
      }
   }
}
