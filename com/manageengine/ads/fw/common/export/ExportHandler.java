package com.manageengine.ads.fw.common.export;

import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.export.adapter.ExportStartChecker;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.io.File;
import java.util.Locale;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class ExportHandler {
   private static ExportHandler instance = null;

   private ExportHandler() {
   }

   public static synchronized ExportHandler getInstance() {
      if (instance == null) {
         instance = new ExportHandler();
      }

      return instance;
   }

   public JSONObject export(long userId, Locale locale, JSONObject exportDetails) throws Exception {
      JSONObject response = new JSONObject();
      exportDetails.put("USER_ID", userId);
      exportDetails.put("LOCALE", locale);
      ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
      ExportStartChecker productExportStartChecker = (ExportStartChecker)ObjectFactory.getInstance().getImpl("EXPORT_START_CHECKER_IMPL_CLASS", true);
      if (productExportStartChecker != null && !productExportStartChecker.canStartExport(exportDetails)) {
         response.put("STATUS", productExportStartChecker.getStatusCode());
         String statusMsg = productExportStartChecker.getstatusMsg();
         if (statusMsg != null) {
            response.put("STATUS_MSG", productExportStartChecker.getstatusMsg());
         }

         return response;
      } else {
         String exportModule = exportDetails.optString("EXPORT_MODULE");
         if (!StringUtil.isNullOrEmpty(exportModule)) {
            ExportStartChecker moduleExportStartChecker = (ExportStartChecker)ObjectFactory.getInstance()
               .getImpl(exportModule + "_" + "EXPORT_START_CHECKER_IMPL_CLASS", true);
            if (moduleExportStartChecker != null && !moduleExportStartChecker.canStartExport(exportDetails)) {
               response.put("STATUS", moduleExportStartChecker.getStatusCode());
               String statusMsg = moduleExportStartChecker.getstatusMsg();
               if (statusMsg != null) {
                  response.put("STATUS_MSG", moduleExportStartChecker.getstatusMsg());
               }

               return response;
            }
         }

         long exportId = exportAdapter.addToHistory(userId, exportDetails);
         if (exportId == -1L) {
            response.put("STATUS", 2);
            response.put("STATUS_MSG", "ads.export.threshold_reached");
            return response;
         } else {
            exportAdapter.setExportParams(exportId, exportDetails);
            boolean status = exportAdapter.scheduleExport(userId, exportId, exportDetails.optBoolean("IS_CHILD_EXPORT", false));
            if (status) {
               response.put("STATUS", 1);
               response.put("STATUS_MSG", "ads.export.started");
            } else {
               response.put("STATUS", 0);
               response.put("STATUS_MSG", "ads.export.failed");
            }

            return response;
         }
      }
   }

   public JSONArray removeHistory(JSONObject exportDetails, Long userId) throws Exception {
      Long exportId = exportDetails.optLong("EXPORT_ID", 0L);
      ObjectFactory.getInstance().getExportAdapter().remove(exportId, userId);
      return this.history(exportDetails.optLong("limit", 5L), userId);
   }

   public boolean removeAll(Long userId) throws Exception {
      return ObjectFactory.getInstance().getExportAdapter().removeAll(userId);
   }

   public JSONArray history(Long limit, Long userId) throws Exception {
      return ObjectFactory.getInstance().getExportAdapter().getHistory(userId, limit);
   }

   public JSONObject history(Long limit, long offset, String exportStatus, Long userId) throws Exception {
      return ObjectFactory.getInstance().getExportAdapter().getHistory(userId, limit, exportStatus, offset);
   }

   public void cancelExport(JSONObject reqJSONObject) throws Exception {
      long exportId = reqJSONObject.optLong("EXPORT_ID");
      ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
      String currentStatus = exportAdapter.getExportStatus(exportId);
      if (!"FAILED".equals(currentStatus) && !"COMPLETED".equals(currentStatus) && !"STOPPED".equals(currentStatus)) {
         exportAdapter.updateExportStatus(exportId, "CANCELLING");
      }
   }

   public static String formReadableFileName(String fileName) throws Exception {
      ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
      String readableFileName = exportAdapter.formReadableFileName(fileName);
      if (readableFileName != null) {
         return readableFileName;
      } else {
         String pattern = Pattern.quote(File.separator);
         fileName = fileName.split(pattern)[fileName.split(pattern).length - 1];
         return fileName.contains("_!") ? fileName.substring(0, fileName.lastIndexOf("!") - 1) + fileName.substring(fileName.indexOf(".")) : fileName;
      }
   }

   public static JSONObject getExportSetting(Long exportEntityID, Long userID) throws Exception {
      ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
      JSONObject exportSetting = exportAdapter.getExportSetting(exportEntityID, userID);
      if (exportSetting.length() < 1) {
         exportSetting.put("EXPORT_DESCRIPTION", exportAdapter.getDefaultDescription(exportEntityID));
         exportSetting.put("LOGO_IN_ALL_HEADERS", exportAdapter.getDefaultLogoInHeadersSetting(exportEntityID));
      }

      return exportSetting;
   }

   public static String getExportName(Long exportId) {
      try {
         ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
         return exportAdapter.getExportParams(exportId).getString("EXPORT_NAME");
      } catch (Exception var2) {
         return exportId.toString();
      }
   }

   public static void addUpdateExportSetting(JSONObject reqJSONObject, Long userID) throws Exception {
      ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
      exportAdapter.addUpdateExportSetting(reqJSONObject, userID);
   }
}
