package com.manageengine.ads.fw.common.scheduleexport;

import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.export.adapter.ExportStartChecker;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.scheduleexport.adapter.ScheduleExportModuleAdapter;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ScheduleExportHandler {
   private static final boolean IGNORE_DEMO_CHECK = Boolean.parseBoolean(ObjectFactory.getServiceProperty("ads.schedule_export.ignore_demo_check", "false"));

   public static void createSchedule(JSONObject reqJSONObject) throws Exception {
      String module = reqJSONObject.getString("MODULE");
      ExportStartChecker exportStartChecker = (ExportStartChecker)ObjectFactory.getInstance().getImpl("EXPORT_START_CHECKER_IMPL_CLASS", true);
      if (exportStartChecker != null && !exportStartChecker.canStartExport(new JSONObject().put("EXPORT_MODULE", module))) {
         throw BaseStatusCode.getBaseStatusCode(65535, exportStartChecker.getstatusMsg());
      } else {
         ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
            .getImpl(module + "_" + "SCHEDULE_EXPORT_IMPL_CLASS");
         scheduleExportModuleAdapter.createSchedule(reqJSONObject);
      }
   }

   public static void editSchedule(JSONObject reqJSONObject) throws Exception {
      long scheduleId = reqJSONObject.getLong("SCHEDULE_ID");
      String module = ScheduleExportUtil.getModuleName(scheduleId);
      ExportStartChecker exportStartChecker = (ExportStartChecker)ObjectFactory.getInstance().getImpl("EXPORT_START_CHECKER_IMPL_CLASS", true);
      if (exportStartChecker != null && !exportStartChecker.canStartExport(new JSONObject().put("EXPORT_MODULE", module))) {
         throw BaseStatusCode.getBaseStatusCode(65535, exportStartChecker.getstatusMsg());
      } else {
         ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
            .getImpl(module + "_" + "SCHEDULE_EXPORT_IMPL_CLASS");
         scheduleExportModuleAdapter.updateSchedule(reqJSONObject);
      }
   }

   public static void enableOrDisableSchedule(JSONObject reqJSONObject) throws Exception {
      boolean enableOrDisable = reqJSONObject.getBoolean("STATUS");
      JSONArray scheduleIds = reqJSONObject.getJSONArray("SCHEDULE_IDS");
      String module = ScheduleExportUtil.getModuleName(scheduleIds.getLong(0));
      ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
         .getImpl(module + "_" + "SCHEDULE_EXPORT_IMPL_CLASS");
      scheduleExportModuleAdapter.enableOrDisableSchedules(scheduleIds, enableOrDisable);
   }

   public static void deleteSchedule(JSONObject reqJSONObject) throws Exception {
      JSONArray scheduleIds = reqJSONObject.getJSONArray("SCHEDULE_IDS");
      String module = ScheduleExportUtil.getModuleName(scheduleIds.getLong(0));
      ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
         .getImpl(module + "_" + "SCHEDULE_EXPORT_IMPL_CLASS");
      scheduleExportModuleAdapter.deleteSchedules(scheduleIds);
   }

   public static JSONObject getScheduleDetails(JSONObject reqJSONObject) throws Exception {
      long scheduleId = reqJSONObject.getLong("SCHEDULE_ID");
      String module = ScheduleExportUtil.getModuleName(scheduleId);
      ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
         .getImpl(module + "_" + "SCHEDULE_EXPORT_IMPL_CLASS");
      return scheduleExportModuleAdapter.getScheduleDetails(scheduleId);
   }

   public static JSONObject getInitialData() throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      JSONObject result = new JSONObject();
      JSONArray arrayObj = new JSONArray();

      for (ScheduleExportConstants.ExportTimeRange exportTimeRange : ScheduleExportConstants.ExportTimeRange.values()) {
         JSONObject jsonObj = new JSONObject();
         jsonObj.put("SERVER_VALUE", exportTimeRange.ordinal());
         jsonObj.put("CLIENT_VALUE", rb.getString(exportTimeRange.exportTimeRange));
         arrayObj.put(jsonObj);
      }

      result.put("exportTimeRange", arrayObj);
      arrayObj = new JSONArray();

      for (ScheduleExportConstants.ExportFrequency exportFrequency : ScheduleExportConstants.ExportFrequency.values()) {
         JSONObject jsonObj = new JSONObject();
         jsonObj.put("SERVER_VALUE", exportFrequency.ordinal());
         jsonObj.put("CLIENT_VALUE", rb.getString(exportFrequency.frequency));
         arrayObj.put(jsonObj);
      }

      result.put("exportFrequency", arrayObj);
      arrayObj = new JSONArray();

      for (ScheduleExportConstants.Days days : ScheduleExportConstants.Days.values()) {
         JSONObject jsonObj = new JSONObject();
         jsonObj.put("SERVER_VALUE", days.ordinal() + 1);
         jsonObj.put("CLIENT_VALUE", rb.getString(days.day));
         arrayObj.put(jsonObj);
      }

      result.put("days", arrayObj);
      arrayObj = new JSONArray();

      for (ScheduleExportConstants.ExportFormat exportFormat : ScheduleExportConstants.ExportFormat.values()) {
         JSONObject jsonObj = new JSONObject();
         jsonObj.put("SERVER_VALUE", exportFormat.ordinal() + 1);
         jsonObj.put("CLIENT_VALUE", rb.getString(exportFormat.format));
         arrayObj.put(jsonObj);
      }

      result.put("exportFormat", arrayObj);
      JSONArray hourlyArr = new JSONArray();
      JSONArray dailyArr = new JSONArray();
      JSONArray weeklyArr = new JSONArray();
      JSONArray monthlyArr = new JSONArray();

      for (ScheduleExportConstants.ExportTimeRange exportTimeRange : ScheduleExportConstants.ExportTimeRange.values()) {
         JSONObject jsonObj = new JSONObject();
         if (exportTimeRange.ordinal() == 0 || exportTimeRange.ordinal() == 1) {
            jsonObj.put("SERVER_VALUE", exportTimeRange.ordinal());
            jsonObj.put("CLIENT_VALUE", rb.getString(exportTimeRange.exportTimeRange));
            hourlyArr.put(jsonObj);
         }

         if (exportTimeRange.ordinal() == 2 || exportTimeRange.ordinal() == 3) {
            jsonObj.put("SERVER_VALUE", exportTimeRange.ordinal());
            jsonObj.put("CLIENT_VALUE", rb.getString(exportTimeRange.exportTimeRange));
            dailyArr.put(jsonObj);
         }

         if (exportTimeRange.ordinal() == 4 || exportTimeRange.ordinal() == 5) {
            jsonObj.put("SERVER_VALUE", exportTimeRange.ordinal());
            jsonObj.put("CLIENT_VALUE", rb.getString(exportTimeRange.exportTimeRange));
            weeklyArr.put(jsonObj);
         }

         if (exportTimeRange.ordinal() == 6 || exportTimeRange.ordinal() == 7) {
            jsonObj.put("SERVER_VALUE", exportTimeRange.ordinal());
            jsonObj.put("CLIENT_VALUE", rb.getString(exportTimeRange.exportTimeRange));
            monthlyArr.put(jsonObj);
         }
      }

      result.put("hourlyTimeRange", hourlyArr);
      result.put("dailyTimeRange", dailyArr);
      result.put("weeklyTimeRange", weeklyArr);
      result.put("monthlyTimeRange", monthlyArr);
      return result;
   }

   public static void downloadExport(ClientRequestHandler requestHandler, HttpServletResponse response) throws Exception {
      if (!IGNORE_DEMO_CHECK && CommonUtil.isDemo()) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         String module = requestHandler.getRequestParameter("MODULE");
         ScheduleExportModuleAdapter scheduleExportModuleAdapter = (ScheduleExportModuleAdapter)ObjectFactory.getInstance()
            .getImpl(module + "_SCHEDULE_EXPORT_IMPL_CLASS");
         JSONObject downloadParams = new JSONObject();
         downloadParams.put("requestHandler", requestHandler);
         downloadParams.put("response", response);
         downloadParams.put("scheduleAdapter", scheduleExportModuleAdapter);
         scheduleExportModuleAdapter.downloadExport(downloadParams);
      }
   }
}
