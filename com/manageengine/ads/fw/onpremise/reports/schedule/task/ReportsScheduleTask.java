package com.manageengine.ads.fw.onpremise.reports.schedule.task;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.common.export.ExportManager;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.export.adapter.ExportStartChecker;
import com.manageengine.ads.fw.common.reports.adapter.ReportsScheduleAdapter;
import com.manageengine.ads.fw.common.reports.util.ReportsFactory;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.onpremise.export.ExportHistory;
import com.manageengine.ads.fw.onpremise.export.ExportStatusUpdater;
import com.manageengine.ads.fw.onpremise.reports.schedule.util.ReportScheduleUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ReportsScheduleTask implements Task {
   private static final Logger LOGGER = Logger.getLogger(ReportsScheduleTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         Long scheduleId = taskContext.getScheduleID();
         LOGGER.log(Level.INFO, "Scheduled export request for schedule id {0}", new Object[]{scheduleId});
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
         selectQuery.addJoin(
            new Join(
               Table.getTable("ExportScheduleConfigurations"),
               Table.getTable("FwReportsVsExportSchedule"),
               new String[]{"EXPORT_ID"},
               new String[]{"EXPORT_ID"},
               1
            )
         );
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"), scheduleId, 0);
         selectQuery.setCriteria(criteria);
         DataObject exportDO = CommonUtil.getPersistence().get(selectQuery);
         if (exportDO != null && exportDO.containsTable("ExportScheduleConfigurations")) {
            Row exportRow = exportDO.getRow("ExportScheduleConfigurations");
            JSONObject exportDetails = new JSONObject();
            exportDetails.put("IS_CHILD_EXPORT", true);
            Long userId = (Long)exportRow.get("USER_ID");
            exportDetails.put("USER_ID", userId);
            ReportScheduleUtil.populateExportDetails(exportRow, exportDetails);
            JSONObject userPersonalizeDetails = PersonalizeUtil.getPersonalizeSettings(userId);
            if (userPersonalizeDetails.has("TIME_ZONE")) {
               String timeZoneId = userPersonalizeDetails.optString("TIME_ZONE", null);
               exportDetails.put("TIME_ZONE", timeZoneId);
            } else {
               exportDetails.put("TIME_ZONE", TimeZone.getDefault().getID());
            }

            exportDetails.put("EXPORT_TYPE", exportRow.get("EXPORT_FORMAT"));
            exportDetails.put("DATE", ReportScheduleUtil.getTimeJSON(taskContext.getActualScheduleTime(), (Integer)exportRow.get("EXPORT_TIME_TYPE")));
            JSONObject additionalCriteria = new JSONObject();
            JSONObject timeRangeFilters = new JSONObject();
            ReportsScheduleAdapter scheduleAdapter = ReportsFactory.getInstance().getScheduleReportDataAdapter();
            if (scheduleAdapter != null) {
               additionalCriteria = scheduleAdapter.getScheduleAdditionalCriteria(scheduleId);
               timeRangeFilters = scheduleAdapter.getTimeRangeFilters(scheduleId);
            }

            if (timeRangeFilters.length() > 0) {
               exportDetails.put("DATE_TIME_FILTER", timeRangeFilters);
            }

            exportDetails.put("CRITERIA", additionalCriteria);
            exportDetails.put("UNIQUE_ID", scheduleId);
            exportDetails.put("IS_SCHEDULED", true);
            ExportAdapter exportAdapter = ObjectFactory.getInstance().getExportAdapter();
            ExportStartChecker exportStartChecker = (ExportStartChecker)ObjectFactory.getInstance().getImpl("EXPORT_START_CHECKER_IMPL_CLASS", true);
            if (exportStartChecker != null && !exportStartChecker.canStartExport(exportDetails)) {
               LOGGER.log(Level.INFO, "Export Stopped at Export Start Checker.  ExportStartChecker Status code : " + exportStartChecker.getStatusCode());
               return;
            }

            long exportId = exportAdapter.addToHistory(userId, exportDetails);
            if (exportId == -1L) {
               LOGGER.log(Level.INFO, "Export Threshold Reached.  Export Stopped");
               return;
            }

            exportAdapter.setExportParams(exportId, exportDetails);
            Iterator<?> exportToReportIt = exportDO.getRows("FwReportsVsExportSchedule");
            Long exportStartTime = System.currentTimeMillis();
            boolean isEmptyReports = true;
            ArrayList<String> exportedFileList = new ArrayList<>();
            ArrayList<String> exportedReports = new ArrayList<>();
            AuthUtil.setUserCredential(new Credential(userId, null, null, null, null, null, null, null, null, null, null));

            while (exportToReportIt.hasNext()) {
               Row reportIdRow = (Row)exportToReportIt.next();
               Long reportId = (Long)reportIdRow.get("REPORT_ID");
               exportDetails.put("REPORTID", reportId);
               String reportName = ReportsUtil.getReportName(reportId);
               LOGGER.log(
                  Level.INFO,
                  "Export started for Report :: {0}[{1}] in Schedule :: {2}[{3}]",
                  new Object[]{reportName, reportId, exportRow.get("SCHEDULE_DISPLAY_NAME"), scheduleId}
               );
               exportDetails.put("EXPORT_NAME", reportName);
               ExportManager.export(exportId);
               ExportStatusUpdater exportStatusUpdater = ExportHistory.getInstance().get(exportId);
               if (exportStatusUpdater.getExportStatus() == ExportStatusUpdater.EXPORT_STATUS.COMPLETED) {
                  exportedFileList.add(exportStatusUpdater.getFilePath());
                  exportedReports.add(reportName);
               }

               long exportedCount = exportStatusUpdater.getTotalEntries();
               LOGGER.log(
                  Level.INFO,
                  "Export completed for Report :: {0}[{1}] in Schedule :: {2}[{3}]",
                  new Object[]{reportName, reportId, exportRow.get("SCHEDULE_DISPLAY_NAME"), scheduleId}
               );
               LOGGER.log(Level.INFO, "Total number of logs exported :: {0}", new Object[]{exportedCount});
               if (exportedCount > 0L) {
                  isEmptyReports = false;
               }
            }

            exportDetails.put("SCHEDULE_DISPLAY_NAME", exportRow.get("SCHEDULE_DISPLAY_NAME"));
            exportDetails.put("EXPORTED_FILES", exportedFileList);
            exportDetails.put("EXPORTED_REPORTS", exportedReports);
            exportDetails.put("IS_EMPTY_REPORT", isEmptyReports);
            exportDetails.put("EXPORT_START_TIME", exportStartTime);
            exportDetails.put("EXPORT_END_TIME", System.currentTimeMillis());
            exportDetails.put("EMAIL_ADDRESS", exportRow.get("EMAIL_ADDRESS"));
            exportDetails.put("EMAIL_SUBJECT", exportRow.get("EMAIL_SUBJECT"));
            ReportScheduleUtil.postProcessExport(exportDetails);
         }
      } catch (Exception var28) {
         var28.printStackTrace();
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
