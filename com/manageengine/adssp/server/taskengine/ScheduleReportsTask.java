package com.manageengine.adssp.server.taskengine;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportSchedulerHandler;
import com.manageengine.adssp.server.reports.export.ReportExporter;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ScheduleReportsTask implements Task {
   private static final Logger REPORT_LOGGER = Logger.getLogger(ScheduleReportsTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         REPORT_LOGGER.log(Level.INFO, "Scheduling the Reports Starting............");
         Long scheduleId = taskContext.getScheduleID();
         JSONObject props = ReportSchedulerHandler.getSchedulerProps(scheduleId, null);
         props.put("EXPORT", Boolean.TRUE);
         props.put("IS_SCHEDULER", Boolean.TRUE);
         props.put("SEND_REPORT_MAIL", false);
         props.put("DIRECTORY_NAME", "ScheduleReports_");
         props.put("DIRECTORY_PATH", "");
         props.put("moduleName", "report").put("scheduleName", SchedulerHandler.getSchedulerProp(String.valueOf(scheduleId), "SCHEDULE_NAME"));
         JSONObject inputParams = (JSONObject)props.get("inputParams");
         JSONArray reportIds = (JSONArray)props.get("SCHEDULED_REPORT_IDS");
         JSONObject categoryIdVSReportId = ReportHandler.getCategoryIdVSReportId(reportIds);
         Iterator<String> keys = categoryIdVSReportId.keys();

         while (keys.hasNext()) {
            String categoryId = keys.next();
            JSONArray reportIdArr = categoryIdVSReportId.optJSONArray(categoryId);
            props.put("SCHEDULED_REPORT_IDS", reportIdArr);
            if (props.has("EXPORT_REPORT_NAMES")) {
               props.remove("EXPORT_REPORT_NAMES");
            }

            JSONObject scheduleElements = ReportSchedulerHandler.getScheduleElements(Long.parseLong(categoryId));
            props.put("SCHEDULE_ELEMENTS", scheduleElements);
            if (categoryId.equals("2")) {
               ReportHandler.executeAuditReport(props);
            } else if (categoryId.equals(String.valueOf(3)) || categoryId.equals(String.valueOf(5)) || categoryId.equals(String.valueOf(4))) {
               ReportHandler.executeAuditReport(props);

               for (String key : JSONObject.getNames(inputParams)) {
                  props.put(key, inputParams.get(key));
               }

               ReportHandler.executeEnrollReport(props);
            } else if (categoryId.equals("1")) {
               ReportHandler.executeReport(props);
            }
         }

         String attachType = props.getString("ATTACHMENT_TYPE");
         boolean isRepAvail = props.optBoolean("IS_REPORT_AVAILABLE", false);
         String fileFormat = props.optString("FILE_FORMAT");
         String directoryPath = props.getString("DIRECTORY_PATH");
         if (isRepAvail) {
            ReportExporter.checkAndProtectReportAttachment(props, directoryPath, attachType, fileFormat);
         }

         String notifyAdmin = (String)inputParams.get("NOTIFY_ADMIN");
         if (notifyAdmin == null) {
            notifyAdmin = (String)props.get("NOTIFY_ADMIN");
         }

         if ("true".equals(notifyAdmin)) {
            props.put("DOMAIN_LIST", props.get("SCHEDULED_DOMAINS").toString());
            JSONObject adminMailProps = new JSONObject(props.toString());
            adminMailProps.put("actionName", "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_report")
               .put("scheduleName", SchedulerHandler.getSchedulerProp(String.valueOf(scheduleId), "SCHEDULE_NAME"))
               .put("DOMAIN_NAME", "ADSelfService Plus Authentication");
            ReportHandler.mailToAdmin(adminMailProps, isRepAvail);
         }

         REPORT_LOGGER.log(Level.INFO, "Scheduling the Report Ending............");
      } catch (Exception var15) {
         REPORT_LOGGER.log(Level.SEVERE, "Error in Scheduling the Reports : " + var15.getMessage());
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   @Override
   public String toString() {
      return "ScheduleReports";
   }
}
