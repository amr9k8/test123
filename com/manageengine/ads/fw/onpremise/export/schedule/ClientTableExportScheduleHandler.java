package com.manageengine.ads.fw.onpremise.export.schedule;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.util.CalendarRowConfig;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import java.util.Arrays;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClientTableExportScheduleHandler {
   private static final Logger LOGGER = Logger.getLogger(ClientTableExportScheduleHandler.class.getName());

   public static void addOrUpdateSchedule(Long userId, JSONObject request, Locale locale, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         JSONObject additionalParams = request.optJSONObject("ADDITIONAL_PARAMS");
         if (additionalParams != null && additionalParams.has("RUN_ON_WEEKDAYS")) {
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

         String scheduleClass = request.optString("SCHEDULE_CLASS", ClientTableExportScheduleTask.class.getCanonicalName());
         request.put("SCHEDULE_CLASS", scheduleClass);
         request.put("SCHEDULE_NAME", request.getString("SCHEDULE_DISPLAY_NAME"));
         DataObject dobj;
         if (request.getString("OPERATION").equals("CREATE")) {
            request.put("UNIQUE_ID", request.getString("REQ_UNIQUE_ID"));
            if (request.optString("EMAIL_SUBJECT", "").isEmpty()) {
               request.put("EMAIL_SUBJECT", request.getString("SCHEDULE_DISPLAY_NAME"));
            }

            dobj = ExportScheduleUtil.getNewScheduleDO(request, userId, locale);
         } else {
            if (!ExportScheduleUtil.isActionAllowed(request.getLong("EXPORT_ID"), userId)) {
               throw BaseStatusCode.getBaseStatusCode(7426);
            }

            dobj = ExportScheduleUtil.getUpdatedScheduleDO(request);
         }

         SchedulerUtil.getScheduler().updateSchedule(dobj);
         Row scheduleRow = dobj.getRow("ExportScheduleConfigurations");
         JSONObject response = new JSONObject();
         response.put("EXPORT_ID", scheduleRow.get("EXPORT_ID"));
         responseBuilder.setResponse(response);
      } catch (BaseStatusCode var10) {
         var10.printStackTrace();
         throw var10;
      } catch (JSONException var11) {
         var11.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7427);
      } catch (Exception var12) {
         var12.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7429);
      }

      responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
   }

   public static void deleteSchedule(Long userId, JSONObject request, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         if (request.has("EXPORT_IDS")) {
            JSONArray exportIdArray = request.getJSONArray("EXPORT_IDS");
            if (ExportScheduleUtil.isActionAllowed(exportIdArray, userId)) {
               ExportScheduleUtil.deleteExportSchedule(exportIdArray);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            } else {
               throw BaseStatusCode.getBaseStatusCode(7426);
            }
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (JSONException var4) {
         var4.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static void getScheduleInfo(Long userId, Long exportID, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         if (ExportScheduleUtil.isActionAllowed(exportID, userId)) {
            SelectQuery selectQuery = ExportScheduleUtil.getScheduleQuery(exportID);
            DataObject dobj = CommonUtil.getPersistence().get(selectQuery);
            JSONObject scheduleDetails = ExportScheduleUtil.getScheduleInfo(dobj);
            responseBuilder.addKeyPair("SCHEDULE_DETAILS", scheduleDetails);
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
         } else {
            throw BaseStatusCode.getBaseStatusCode(7426);
         }
      } catch (JSONException var6) {
         var6.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7427);
      } catch (DataAccessException var7) {
         var7.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static void enableDisableSchedule(Long userId, JSONObject request, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         if (request.has("EXPORT_IDS") && request.has("STATUS")) {
            JSONArray exportIdArray = request.getJSONArray("EXPORT_IDS");
            boolean isEnabled = request.getString("STATUS").equals("ENABLE");
            if (ExportScheduleUtil.isActionAllowed(exportIdArray, userId)) {
               ExportScheduleUtil.enableDisableSchedules(exportIdArray, isEnabled);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            } else {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            }
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (JSONException var5) {
         var5.printStackTrace();
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }
}
