package com.manageengine.ads.fw.onpremise.compliance.schedule;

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
import com.manageengine.ads.fw.common.compliance.common.ComplianceUtil;
import com.manageengine.ads.fw.common.export.ExportHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.onpremise.export.OnPremExportImpl;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.joda.time.DateTime;
import org.json.JSONObject;

public class ComplianceScheduleTask implements Task {
   private static final Logger LOGGER = Logger.getLogger(ComplianceScheduleTask.class.getName());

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
               JSONObject additionalParamsJSON = new JSONObject(additionalParams);
               if (additionalParamsJSON.has("POLICY_ID")) {
                  Long policyId = additionalParamsJSON.getLong("POLICY_ID");
                  Criteria policyCriteria = new Criteria(Column.getColumn("CompliancePolicy", "POLICY_ID"), policyId, 0);
                  DataObject dataObject = CommonUtil.getPersistence().get("CompliancePolicy", policyCriteria);
                  Row compliancePolicyRow = dataObject.getRow("CompliancePolicy");
                  Long layoutId = (Long)compliancePolicyRow.get("LAYOUT_ID");
                  Long userId = (Long)exportRow.get("USER_ID");
                  AuthUtil.setUserCredential(OnPremExportImpl.getUserCredential(userId));
                  boolean isAnalysisSupported = ComplianceUtil.isAnalysisSupported(compliancePolicyRow, null, userId, null);
                  boolean isSecurityPosture = (Boolean)compliancePolicyRow.get("IS_SECURITY_POSTURE");
                  Long exportID = (Long)exportRow.get("EXPORT_ID");
                  JSONObject exportDetails = new JSONObject();
                  exportDetails.put("LAYOUT_ID", layoutId);
                  exportDetails.put("USER_ID", userId);
                  exportDetails.put("POLICY_ID", policyId);
                  if (additionalParamsJSON.has("EXPORT_TYPE") && additionalParamsJSON.get("EXPORT_TYPE").equals("REPORT_SUMMARY")) {
                     if (!isSecurityPosture && !isAnalysisSupported) {
                        exportDetails.put("EXPORT_MODE", 4);
                     } else {
                        exportDetails.put("EXPORT_MODE", 6);
                     }
                  } else if (!isSecurityPosture && !isAnalysisSupported) {
                     exportDetails.put("EXPORT_MODE", 0);
                  } else {
                     exportDetails.put("EXPORT_MODE", 7);
                  }

                  exportDetails.put("EXPORT_TYPE", (String)exportRow.get("EXPORT_FORMAT"));
                  exportDetails.put("ADDITIONAL_PARAMS", additionalParamsJSON);
                  JSONObject exportDataJSON = JSONUtil.rowToJSON(exportRow);
                  JSONObject timeJSON = new JSONObject();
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

                  exportDataJSON.put("EXPORT_START_TIME", start.getMillis());
                  timeJSON.put("startDate", start.getMillis());
                  exportDataJSON.put("EXPORT_END_TIME", end.getMillis());
                  timeJSON.put("endDate", end.getMillis());
                  JSONObject dateJSON = new JSONObject();
                  dateJSON.put("DATE", timeJSON);
                  JSONObject userPersonalizeDetails = PersonalizeUtil.getPersonalizeSettings(userId);
                  if (userPersonalizeDetails.has("TIME_ZONE")) {
                     String timeZoneId = userPersonalizeDetails.optString("TIME_ZONE", null);
                     TimeZone timeZone = TimeZone.getTimeZone(timeZoneId);
                     exportDetails.put("TIME_ZONE", timeZone);
                  }

                  exportDetails.put("criteria", dateJSON);
                  exportDetails.put("IS_SCHEDULED", true);
                  exportDetails.put("EXPORT_ID", exportID);
                  exportDetails.put("EXPORT_NAME", (String)exportRow.get("SCHEDULE_DISPLAY_NAME"));
                  exportDetails.put("EXPORT_MODULE", !isSecurityPosture && !isAnalysisSupported ? "COMPLIANCE" : "COMPLIANCE_ANALYZER");
                  exportDataJSON.put("SCHEDULE_EXPORT_ID", exportID);
                  exportDetails.put("SCHEDULE_EXPORT_DATA", exportDataJSON);
                  exportDetails.put("UNIQUE_ID", scheduleId);
                  LOGGER.log(Level.INFO, "Compliance Schedule Task Started for Export {0} for User {1}", new Object[]{exportID, userId});
                  ExportHandler.getInstance().export(userId, ObjectFactory.getInstance().getUserAdapter().getLocale(userId), exportDetails);
               }
            }
         }
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, "JSON Exception occurred in ComplianceScheduleTask.executeTask method ", (Throwable)var27);
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
