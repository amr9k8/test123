package com.manageengine.ads.fw.onpremise.export.schedule;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.common.export.ExportHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.util.Locale;
import java.util.TimeZone;
import org.joda.time.DateTime;
import org.json.JSONObject;

public class ClientTableExportScheduleTask implements Task {
   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         Long scheduleId = taskContext.getScheduleID();
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
         selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "*"));
         Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"), scheduleId, 0);
         selectQuery.setCriteria(criteria);
         DataObject exportDO = CommonUtil.getPersistence().get(selectQuery);
         if (exportDO != null && exportDO.containsTable("ExportScheduleConfigurations")) {
            Row exportRow = exportDO.getRow("ExportScheduleConfigurations");
            if (exportRow != null) {
               String additionalParams = (String)exportRow.get("ADDITIONAL_PARAMS");
               JSONObject additionalParamsJSON = additionalParams != null ? new JSONObject(additionalParams) : new JSONObject();
               Long userId = (Long)exportRow.get("USER_ID");
               JSONObject customStructure = new JSONObject();
               customStructure.put("UNIQUE_ID", exportRow.get("REQ_UNIQUE_ID"));
               customStructure.put("REQUEST_PARAMS", additionalParamsJSON);
               additionalParamsJSON.put("CUSTOM_STRUCTURE", customStructure);
               additionalParamsJSON.put("EXPORT_TYPE", exportRow.get("EXPORT_FORMAT"));
               JSONObject exportDataJSON = JSONUtil.rowToJSON(exportRow);
               DateTime end = new DateTime(taskContext.getActualScheduleTime()).withSecondOfMinute(0).withMillisOfSecond(0);
               DateTime start;
               switch (exportRow.get("EXPORT_TIME_TYPE")) {
                  case 0:
                     end = end.withMinuteOfHour(0);
                     start = end.minusHours(1);
                     end = end.minusSeconds(1);
                     break;
                  case 1:
                     start = end.minusHours(1);
                     break;
                  case 2:
                     end = end.withHourOfDay(0).withMinuteOfHour(0);
                     start = end.minusDays(1);
                     end = end.minusSeconds(1);
                     break;
                  case 3:
                     start = end.minusDays(1);
                     break;
                  case 4:
                     end = end.minusWeeks(1).withDayOfWeek(7).withHourOfDay(0).withMinuteOfHour(0);
                     start = end.minusDays(7);
                     break;
                  case 5:
                     start = end.minusWeeks(1);
                     break;
                  case 6:
                     end = end.withDayOfMonth(1).withHourOfDay(0).withMinuteOfHour(0);
                     start = end.minusMonths(1);
                     end = end.minusSeconds(1);
                     break;
                  case 7:
                     start = end.minusMonths(1);
                     break;
                  default:
                     start = end;
               }

               additionalParamsJSON.put("EXPORT_START_TIME", start.getMillis());
               additionalParamsJSON.put("EXPORT_END_TIME", end.getMillis());
               JSONObject date = new JSONObject();
               date.put("startDate", start.getMillis());
               date.put("endDate", end.getMillis());
               additionalParamsJSON.put("DATE", date);
               JSONObject userPersonalizeDetails = PersonalizeUtil.getPersonalizeSettings(userId);
               if (userPersonalizeDetails.has("TIME_ZONE")) {
                  String timeZoneId = userPersonalizeDetails.getString("TIME_ZONE");
                  TimeZone timeZone = TimeZone.getTimeZone(timeZoneId);
                  additionalParamsJSON.put("TIME_ZONE", timeZone);
               }

               additionalParamsJSON.put("IS_SCHEDULED", true);
               Long exportID = (Long)exportRow.get("EXPORT_ID");
               additionalParamsJSON.put("EXPORT_ID", exportID);
               additionalParamsJSON.put("TABLE_NAME", exportRow.get("TABLE_NAME"));
               AuthUtil.setUserCredential(new Credential(userId, null, null, null, null, null, null, null, null, null, null));
               additionalParamsJSON.put("EXPORT_NAME", exportRow.get("SCHEDULE_DISPLAY_NAME"));
               additionalParamsJSON.put("SCHEDULE_EXPORT_ID", exportID);
               additionalParamsJSON.put("SCHEDULE_EXPORT_DATA", exportDataJSON);
               additionalParamsJSON.put("USER_ID", userId);
               this.customizeRequest(exportID, additionalParamsJSON);
               this.export(userId, exportID, additionalParamsJSON);
            }
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }
   }

   public void export(Long userId, Long exportID, JSONObject request) throws Exception {
      ExportHandler.getInstance().export(userId, Locale.getDefault(), request);
   }

   protected void customizeRequest(Long exportID, JSONObject request) {
   }

   public void stopTask() throws TaskExecutionException {
   }
}
