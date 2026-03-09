package com.manageengine.ads.fw.onpremise.reports.schedule.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.util.CalendarRowConfig;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.reports.ReportsConstants;
import com.manageengine.ads.fw.common.reports.adapter.ReportsAdapter;
import com.manageengine.ads.fw.common.reports.adapter.ReportsScheduleAdapter;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.onpremise.export.schedule.ExportScheduleUtil;
import com.manageengine.ads.fw.onpremise.reports.schedule.task.ReportsScheduleTask;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportsScheduleHandler {
   private static final Logger LOGGER = Logger.getLogger(ReportsScheduleHandler.class.getName());
   private static final Persistence PERSISTENCE_LITE = CommonUtil.getPersistenceLite();

   public static void enableDisableSchedules(Long userId, JSONObject requestJSON) throws BaseStatusCode {
      try {
         if (CommonUtil.isDemo()) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         } else if (requestJSON.has("EXPORT_IDS") && requestJSON.has("IS_ENABLED")) {
            JSONArray exportIdArray = requestJSON.getJSONArray("EXPORT_IDS");
            boolean isEnabled = requestJSON.getBoolean("IS_ENABLED");
            if (ExportScheduleUtil.isActionAllowed(exportIdArray, userId)) {
               ArrayList<String> scheduleNames = ExportScheduleUtil.enableDisableSchedules(exportIdArray, isEnabled);
               ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
               if (reportsAdapter != null) {
                  reportsAdapter.addScheduleAuditEntry(
                     isEnabled ? ReportsConstants.AuditConstants.ENABLED : ReportsConstants.AuditConstants.DISABLED, scheduleNames
                  );
               }
            } else {
               throw BaseStatusCode.getBaseStatusCode(7426);
            }
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static void deleteSchedule(Long userId, JSONObject request) throws BaseStatusCode {
      try {
         if (CommonUtil.isDemo()) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         } else if (request.has("EXPORT_IDS")) {
            JSONArray exportIdArray = request.getJSONArray("EXPORT_IDS");
            if (ExportScheduleUtil.isActionAllowed(exportIdArray, userId)) {
               ArrayList<String> scheduleNames = ExportScheduleUtil.deleteExportSchedule(exportIdArray);
               ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
               if (reportsAdapter != null) {
                  reportsAdapter.addScheduleAuditEntry(ReportsConstants.AuditConstants.DELETED, scheduleNames);
               }
            } else {
               throw BaseStatusCode.getBaseStatusCode(7426);
            }
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static JSONObject addOrUpdateSchedule(Long userId, JSONObject reqJSONObject, Locale locale) throws BaseStatusCode {
      if (CommonUtil.isDemo()) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         JSONObject response = new JSONObject();

         try {
            JSONObject request = reqJSONObject.getJSONObject("SCHEDULE_REQUEST_PARAMS");
            boolean isAddSchedule = reqJSONObject.getString("OPERATION").equals("ADD_SCHEDULE");
            DataObject dobj = null;
            JSONObject additionalParams = request.getJSONObject("ADDITIONAL_PARAMS");
            if (additionalParams.has("RUN_ON_WEEKDAYS")) {
               JSONArray daysOfWeek = additionalParams.getJSONArray("RUN_ON_WEEKDAYS");
               int[] array = new int[daysOfWeek.length()];

               for (int index = 0; index < daysOfWeek.length(); index++) {
                  array[index] = daysOfWeek.getInt(index);
               }

               request.put("FREQUENCY", SchedulerUtil.Frequency.WEEKLY.ordinal());
               JSONObject timeJSON = request.getJSONObject("TIME");
               Arrays.sort(array);
               int daysOfWeekValue = CalendarRowConfig.encodeDaysOfWeek(array);
               LOGGER.log(Level.FINE, "Setting days of week : {0}", daysOfWeekValue);
               timeJSON.put("DAY_OF_WEEK", daysOfWeekValue);
               request.put("TIME", timeJSON);
            }

            request.put("SCHEDULE_CLASS", ReportsScheduleTask.class.getCanonicalName());
            if (isAddSchedule) {
               request.put("TABLE_NAME", "ADS_SCHEDULED_REPORTS_TABLE");
               request.put("REQ_UNIQUE_ID", request.getString("REQ_UNIQUE_ID"));
               dobj = ExportScheduleUtil.getNewScheduleDO(request, userId, locale);
            } else {
               request.put("REQ_UNIQUE_ID", request.getString("REQ_UNIQUE_ID"));
               if (!ExportScheduleUtil.isActionAllowed(request.getLong("EXPORT_ID"), userId)) {
                  throw BaseStatusCode.getBaseStatusCode(7426);
               }

               dobj = ExportScheduleUtil.getUpdatedScheduleDO(request);
            }

            try {
               SchedulerUtil.getScheduler().updateSchedule(dobj);
            } catch (Exception var13) {
               var13.printStackTrace();
               throw BaseStatusCode.getBaseStatusCode(65535);
            }

            Row scheduleRow = dobj.getRow("ExportScheduleConfigurations");
            Long exportId = (Long)scheduleRow.get("EXPORT_ID");
            configureGroupElementMapping(exportId, request.getJSONObject("SELECTED_ELEMENTS"));
            configureReportsMapping(exportId, request.getJSONObject("SELECTED_REPORTS"), userId);
            response.put("EXPORT_ID", exportId);
            ReportsAdapter reportsAdapter = ReportsFactory.getInstance().getReportsAdapter();
            if (reportsAdapter != null) {
               ArrayList<String> scheduleNames = new ArrayList<>();
               scheduleNames.add(request.getString("SCHEDULE_DISPLAY_NAME"));
               reportsAdapter.addScheduleAuditEntry(
                  isAddSchedule ? ReportsConstants.AuditConstants.ADDED : ReportsConstants.AuditConstants.MODIFIED, scheduleNames
               );
               if (isAddSchedule) {
                  reportsAdapter.addMetrackerReportScheduleEntry(request.getJSONObject("SELECTED_REPORTS"));
               }
            }

            return response;
         } catch (BaseStatusCode var14) {
            throw var14;
         } catch (Exception var15) {
            var15.printStackTrace();
            throw BaseStatusCode.getBaseStatusCode(65535);
         }
      }
   }

   private static void configureGroupElementMapping(Long exportId, JSONObject selectedElements) throws Exception {
      ReportsScheduleAdapter scheduleAdapter = ReportsFactory.getInstance().getScheduleReportDataAdapter();
      if (scheduleAdapter != null) {
         scheduleAdapter.saveGroupElementsMapping(exportId, selectedElements);
      }
   }

   private static void configureReportsMapping(Long exportId, JSONObject selectedReportsJSON, Long userId) throws Exception {
      ReportsScheduleAdapter scheduleAdapter = ReportsFactory.getInstance().getScheduleReportDataAdapter();
      if (scheduleAdapter != null) {
         scheduleAdapter.saveReportsMapping(exportId, selectedReportsJSON, userId);
      }
   }

   public static JSONObject getExportDetails(Long userId, JSONObject reqJSONObject) throws BaseStatusCode {
      try {
         JSONObject request = reqJSONObject.getJSONObject("SCHEDULE_REQUEST_PARAMS");
         Long exportId = request.optLong("EXPORT_ID");
         if (exportId != 0L) {
            if (ExportScheduleUtil.isActionAllowed(exportId, userId)) {
               SelectQuery selectQuery = ExportScheduleUtil.getScheduleQuery(exportId);
               DataObject dobj = DBHandler.getPersistenceLiteObject().get(selectQuery);
               return ExportScheduleUtil.getScheduleInfo(dobj);
            } else {
               throw BaseStatusCode.getBaseStatusCode(7426);
            }
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (DataAccessException var7) {
         var7.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (Exception var8) {
         var8.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static JSONObject getReportScheduleInfo(Long userId, JSONObject reqJSONObject) throws BaseStatusCode {
      JSONObject result = new JSONObject();

      try {
         JSONObject request = null;
         request = reqJSONObject.getJSONObject("SCHEDULE_REQUEST_PARAMS");
         Long exportId = request.optLong("EXPORT_ID");
         if (ExportScheduleUtil.isActionAllowed(exportId, userId)) {
            JSONArray reportIds = new JSONArray();
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
            selectQuery.addJoin(new Join("ExportScheduleConfigurations", "FwReportsVsExportSchedule", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 1));
            selectQuery.addSelectColumn(Column.getColumn(null, "*"));
            selectQuery.setCriteria(new Criteria(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"), exportId, 0));
            DataObject dObj = DBHandler.getPersistenceLiteObject().get(selectQuery);
            Iterator<?> reportIterator = dObj.getRows("FwReportsVsExportSchedule");

            while (reportIterator.hasNext()) {
               Row row = (Row)reportIterator.next();
               reportIds.put(row.get("REPORT_ID"));
            }

            result.put("REPORT_DETAILS", reportIds);
            ReportsScheduleAdapter scheduleAdapter = ReportsFactory.getInstance().getScheduleReportDataAdapter();
            if (scheduleAdapter != null) {
               JSONObject jsonObject = scheduleAdapter.getGroupElementsMapping(exportId);
               result = JSONUtil.mergeJSONObject(jsonObject, result);
            }
         }

         return result;
      } catch (Exception var11) {
         var11.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static JSONObject getGroupElementData() throws BaseStatusCode {
      try {
         ReportsScheduleAdapter scheduleAdapter = ReportsFactory.getInstance().getScheduleReportDataAdapter();
         return scheduleAdapter != null ? new JSONObject().put("GROUP_ELEMENT_DATA", scheduleAdapter.getGroupElementData()) : null;
      } catch (Exception var1) {
         var1.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }
}
