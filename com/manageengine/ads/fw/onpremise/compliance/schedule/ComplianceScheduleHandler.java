package com.manageengine.ads.fw.onpremise.compliance.schedule;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.util.CalendarRowConfig;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.reporter.util.ComplianceUtils;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.export.schedule.ExportScheduleUtil;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ComplianceScheduleHandler {
   private static final Logger LOGGER = Logger.getLogger(ComplianceScheduleHandler.class.getName());

   public static void addOrUpdateSchedule(Long userId, JSONObject requestJSON, Locale locale, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         JSONObject request = requestJSON.getJSONObject("SCHEDULE_REQUEST_PARAMS");
         Long policyID = Long.parseLong(request.optString("POLICY_ID", null));
         if (!ComplianceDBUtil.isSourceConfigured(
            ComplianceDBUtil.isSourceConfiguredDataObject(new Criteria(Column.getColumn("CompliancePolicy", "POLICY_ID"), policyID, 0)), null
         )) {
            responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7427));
            responseBuilder.setCustomStatusMsg("ads.compliance.schedule.no_sources_configured");
            return;
         }

         request.put("SCHEDULE_DISPLAY_NAME", request.getString("SCHEDULE_NAME"));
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

         request.put("SCHEDULE_CLASS", ComplianceScheduleTask.class.getCanonicalName());
         if (request.optString("OPERATION").equals("CREATE")) {
            if (request.optString("EMAIL_SUBJECT", "").isEmpty()) {
               request.put("EMAIL_SUBJECT", I18N.getInstance().getBundle().getString("ads.compliance.schedule.default_mail_subject"));
            }

            request.put("TABLE_NAME", "COMPLIANCE_SCHEDULE");
            request.put("REQ_UNIQUE_ID", "CompliancePolicy : " + request.optString("POLICY_ID", null));
            dobj = ExportScheduleUtil.getNewScheduleDO(request, userId, locale);
            ComplianceUtils.auditComplianceChange(
               new ArrayList<>(Arrays.asList(request.getString("SCHEDULE_DISPLAY_NAME"))), ComplianceUtils.AuditActionType.ADDED, true
            );
         } else {
            request.put("REQ_UNIQUE_ID", "CompliancePolicy : " + request.optString("POLICY_ID", null));
            dobj = ExportScheduleUtil.getUpdatedScheduleDO(request);
            ComplianceUtils.auditComplianceChange(
               new ArrayList<>(Arrays.asList(request.getString("SCHEDULE_DISPLAY_NAME"))), ComplianceUtils.AuditActionType.UPDATED, true
            );
         }

         SchedulerUtil.getScheduler().updateSchedule(dobj);
         Row scheduleRow = dobj.getRow("ExportScheduleConfigurations");
         JSONObject response = new JSONObject();
         response.put("EXPORT_ID", (Long)scheduleRow.get("EXPORT_ID"));
         responseBuilder.setResponse(response);
      } catch (BaseStatusCode var12) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ComplianceScheduleHandler.addOrUpdateSchedule method ", (Throwable)var12);
         throw var12;
      } catch (JSONException var13) {
         LOGGER.log(Level.SEVERE, "JSON Exception occurred in ComplianceScheduleHandler.addOrUpdateSchedule method ", (Throwable)var13);
         throw BaseStatusCode.getBaseStatusCode(7427);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ComplianceScheduleHandler.addOrUpdateSchedule method ", (Throwable)var14);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }

      responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
   }

   public static void deleteSchedule(Long userId, JSONObject requestJSON, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         JSONObject request = requestJSON.getJSONObject("SCHEDULE_REQUEST_PARAMS");
         if (request.has("EXPORT_IDS")) {
            JSONArray exportIdArray = request.getJSONArray("EXPORT_IDS");
            if (ExportScheduleUtil.isActionAllowed(exportIdArray, userId)) {
               ArrayList<String> scheduleNames = ExportScheduleUtil.getScheduleNameForExportID(exportIdArray);
               ExportScheduleUtil.deleteExportSchedule(exportIdArray);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
               ComplianceUtils.auditComplianceChange(scheduleNames, ComplianceUtils.AuditActionType.DELETED, true);
            } else {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            }
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (DataAccessException | JSONException var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ComplianceScheduleHandler.deleteSchedule method ", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static void getScheduleInfo(Long userId, JSONObject requestJSON, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         JSONObject request = requestJSON.getJSONObject("SCHEDULE_REQUEST_PARAMS");
         if (request.has("EXPORT_ID")) {
            Long exportId = request.getLong("EXPORT_ID");
            if (ExportScheduleUtil.isActionAllowed(exportId, userId)) {
               SelectQuery selectQuery = ExportScheduleUtil.getScheduleQuery(exportId);
               DataObject dobj = CommonUtil.getPersistence().get(selectQuery);
               JSONObject scheduleDetails = ExportScheduleUtil.getScheduleInfo(dobj);
               responseBuilder.addKeyPair("SCHEDULE_DETAILS", scheduleDetails);
               responseBuilder.addKeyPair("COMPLIANCE_DETAILS", getScheduleInfo(dobj));
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
            } else {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            }
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (JSONException var8) {
         LOGGER.log(Level.SEVERE, "JSON Exception occurred in ComplianceScheduleHandler.getScheduleInfo method ", (Throwable)var8);
         throw BaseStatusCode.getBaseStatusCode(7427);
      } catch (DataAccessException var9) {
         LOGGER.log(Level.SEVERE, "DataAccess Exception occurred in ComplianceScheduleHandler.getScheduleInfo method ", (Throwable)var9);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   private static JSONObject getScheduleInfo(DataObject dataObject) throws BaseStatusCode {
      try {
         Row row = dataObject.getRow("ExportScheduleConfigurations");
         String additionalParams = (String)row.get("ADDITIONAL_PARAMS");
         JSONObject additionalParamsJSON = new JSONObject(additionalParams);
         if (additionalParamsJSON.has("POLICY_ID")) {
            return additionalParamsJSON;
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (JSONException var4) {
         LOGGER.log(Level.SEVERE, "JSON Exception occurred in ComplianceScheduleHandler.getScheduleInfo method ", (Throwable)var4);
         throw BaseStatusCode.getBaseStatusCode(7427);
      } catch (DataAccessException var5) {
         LOGGER.log(Level.SEVERE, "DataAccess Exception occurred in ComplianceScheduleHandler.getScheduleInfo method ", (Throwable)var5);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   public static void enableDisableSchedule(Long userId, JSONObject requestJSON, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         JSONObject request = requestJSON.getJSONObject("SCHEDULE_REQUEST_PARAMS");
         if (request.has("EXPORT_IDS") && request.has("IS_ENABLED")) {
            JSONArray exportIdArray = request.getJSONArray("EXPORT_IDS");
            boolean isEnabled = request.getBoolean("IS_ENABLED");
            if (ExportScheduleUtil.isActionAllowed(exportIdArray, userId)) {
               ExportScheduleUtil.enableDisableSchedules(exportIdArray, isEnabled);
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(0));
               ComplianceUtils.auditComplianceChange(
                  ExportScheduleUtil.getScheduleNameForExportID(exportIdArray),
                  isEnabled ? ComplianceUtils.AuditActionType.ENABLED : ComplianceUtils.AuditActionType.DISABLED,
                  true
               );
            } else {
               responseBuilder.setStatus(BaseStatusCode.getBaseStatusCode(7426));
            }
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      } catch (DataAccessException | JSONException var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ComplianceScheduleHandler.enableDisableSchedule method ", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static void deleteScheduleOnComplianceDelete(Long policyID) {
      JSONArray exportIDs = new JSONArray();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
         selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"));
         Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "TABLE_NAME"), "COMPLIANCE_SCHEDULE", 0);
         Criteria criteria2 = new Criteria(Column.getColumn("ExportScheduleConfigurations", "ADDITIONAL_PARAMS"), "*\"POLICY_ID\":" + policyID + "*", 2);
         criteria2 = criteria2.or(
            new Criteria(Column.getColumn("ExportScheduleConfigurations", "ADDITIONAL_PARAMS"), "*\"POLICY_ID\":\"" + policyID + "\"*", 2)
         );
         criteria = criteria.and(criteria2);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         Iterator iterator = dataObject.getRows("ExportScheduleConfigurations");

         while (iterator.hasNext()) {
            Row configTableRow = (Row)iterator.next();
            exportIDs.put(configTableRow.get("EXPORT_ID"));
         }

         if (exportIDs.length() > 0) {
            ExportScheduleUtil.deleteExportSchedule(exportIDs);
         }
      } catch (BaseStatusCode | DataAccessException var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred in ComplianceScheduleHandler.deleteScheduleOnComplianceDelete method ", (Throwable)var8);
      }
   }
}
