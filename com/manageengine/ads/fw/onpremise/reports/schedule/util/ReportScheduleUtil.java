package com.manageengine.ads.fw.onpremise.reports.schedule.util;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.reports.adapter.ReportsScheduleAdapter;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import java.util.ArrayList;
import java.util.Locale;
import org.joda.time.DateTime;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportScheduleUtil {
   public static void populateExportDetails(Row exportRow, JSONObject exportDetails) throws JSONException {
      exportDetails.put("ADDITIONAL_PARAMS", (String)exportRow.get("ADDITIONAL_PARAMS"));
      exportDetails.put("EXPORT_TYPE", (String)exportRow.get("EXPORT_FORMAT"));
      exportDetails.put("IS_SCHEDULED", true);
      exportDetails.put("EXPORT_ID", (Long)exportRow.get("EXPORT_ID"));
      exportDetails.put("EXPORT_NAME", (String)exportRow.get("SCHEDULE_DISPLAY_NAME"));
      exportDetails.put("EXPORT_MODULE", "REPORT");
      exportDetails.put("LOCALE", Locale.getDefault());
   }

   public static JSONObject getTimeJSON(Long actualScheduleTime, Integer exportTimeType) throws JSONException {
      JSONObject timeJSON = new JSONObject();
      DateTime end = new DateTime(actualScheduleTime).withSecondOfMinute(0).withMillisOfSecond(0);
      DateTime start;
      switch (exportTimeType) {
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

      timeJSON.put("startTime", start.getMillis());
      timeJSON.put("endTime", end.getMillis());
      return timeJSON;
   }

   public static void postProcessExport(JSONObject exportDetails) throws Exception {
      ReportsScheduleAdapter scheduleAdapter = ReportsFactory.getInstance().getScheduleReportDataAdapter();
      if (scheduleAdapter != null) {
         scheduleAdapter.postProcessExport(exportDetails);
      }
   }

   public static void updateExportHistory(Long exportId, ArrayList<String> attachFiles, Long exportStartTime, Long exportEndTime) throws DataAccessException {
      DataObject dataObject = DataAccess.constructDataObject();
      Row historyTableRow = new Row("ExportScheduleHistory");

      for (String filePath : attachFiles) {
         historyTableRow.set("DOWNLOAD_PATH", filePath);
         historyTableRow.set("EXPORT_ID", exportId);
         historyTableRow.set("EXPORT_START_TIME", exportStartTime);
         historyTableRow.set("EXPORT_END_TIME", exportEndTime);
         dataObject.addRow(historyTableRow);
      }

      DataAccess.add(dataObject);
   }
}
