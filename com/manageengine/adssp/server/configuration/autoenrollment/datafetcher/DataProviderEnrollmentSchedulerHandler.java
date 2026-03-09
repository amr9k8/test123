package com.manageengine.adssp.server.configuration.autoenrollment.datafetcher;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.scheduler.SchedulerUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class DataProviderEnrollmentSchedulerHandler {
   public static final String TASK_CLASS = "com.adventnet.sym.adsm.common.server.taskengine.SQAFetcher";
   private static final Logger LOGGER = Logger.getLogger(DataProviderEnrollmentSchedulerHandler.class.getName());

   public static JSONObject getSchedulerDetails(Long verificationId) throws JSONException {
      JSONObject scheduleDetails = new JSONObject();
      Long schedulerId = verificationId != null ? getSchedulerId(verificationId) : null;
      if (schedulerId != null) {
         SchedulerHandler.fillSchedulerDetails(schedulerId, scheduleDetails);
         scheduleDetails.put("IS_ENABLED", scheduleDetails.optInt("ADMIN_STATUS") == SchedulerUtil.ADMIN_STATUS_ENABLE);
      } else {
         scheduleDetails.put("NO_SCHEDULER_FOUND", "true");
         scheduleDetails.put("ADMIN_STATUS", 4L);
         scheduleDetails.put("IS_ENABLED", false);
         scheduleDetails.put("SCHEDULE_TYPE", "daily");
         scheduleDetails.put("TIME_OF_DAY", 0L);
         scheduleDetails.put("MINS_OF_HOUR", 0L);
      }

      return scheduleDetails;
   }

   public static Long getSchedulerId(Long verId) {
      Long scheduleId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSQAVerification", "VERIFICATION_ID"), verId, 0);
         DataObject obj = CommonUtil.getPersistenceLite().get("SSPSQAVerification", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPSQAVerification");
            scheduleId = (Long)r.get("SCHEDULE_ID");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getSchedulerId:: " + var5.getMessage(), (Throwable)var5);
      }

      return scheduleId;
   }

   public static Integer getAdminStatus(Long verId) {
      Integer adminStatus = 4;

      try {
         new Hashtable();
         Long scheduleId = getSchedulerId(verId);
         Criteria crit = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Task_Input", crit);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("Task_Input");
            adminStatus = (Integer)row.get("ADMIN_STATUS");
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getAdminStatus:: " + var7.getMessage(), (Throwable)var7);
      }

      return adminStatus;
   }

   public static void setSchedulerDetails(JSONObject requestObject) {
      Long verId = requestObject.optLong("VERIFICATION_ID");

      try {
         JSONObject scheduleDetails = new JSONObject();
         Long schedulerId = getSchedulerId(verId);
         Long adminStatus = requestObject.optBoolean("IS_ENABLED") ? 3L : 4L;
         scheduleDetails.put("ADMIN_STATUS", adminStatus);
         scheduleDetails.put("SCHEDULE_NAME", "SQAFetcher_" + verId);
         scheduleDetails.put("DESCRIPTION", "Scheduler to fetch Ques and Ans from DB");
         String scheduleType = requestObject.optString("SCHEDULE_TYPE");
         scheduleDetails.put("TIME_OF_DAY", requestObject.optLong("TIME_OF_DAY"));
         scheduleDetails.put("MINS_OF_HOUR", requestObject.optLong("MINS_OF_HOUR"));
         scheduleDetails.put("SCHEDULE_TYPE", scheduleType);
         if (scheduleType.equalsIgnoreCase("weekly")) {
            scheduleDetails.put("DAY_OF_WEEK", requestObject.optInt("DAY_OF_WEEK"));
         } else if (scheduleType.equalsIgnoreCase("monthly")) {
            scheduleDetails.put("DATE_OF_MONTH", requestObject.optInt("DATE_OF_MONTH"));
         }

         if (requestObject.optBoolean("IS_ENABLED")) {
            scheduleDetails.put("DEFAULT_TASK_PROPS", new JSONObject().put("LOGIN_ID", AuthUtil.getUserCredential().getLoginId()));
         }

         if (schedulerId != null) {
            if (requestObject.optBoolean("IS_ENABLED")) {
               SchedulerHandler.fillDefaultTaskInput(schedulerId, scheduleDetails);
               SchedulerHandler.updateScheduler(scheduleDetails);
            } else {
               SchedulerHandler.disableScheduler(schedulerId);
            }
         } else if (requestObject.optBoolean("IS_ENABLED")) {
            Long taskId = SchedulerHandler.getTaskID("com.adventnet.sym.adsm.common.server.taskengine.SQAFetcher");
            DataObject obj = CommonUtil.getPersistence().constructDataObject();
            Object schId = SchedulerHandler.addSchedule(obj, scheduleDetails, taskId);
            CommonUtil.getPersistence().add(obj);
            setSchedulerId(verId, schId);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setSchedulerDetails:: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void setSchedulerId(Long verificationId, Object scheduleId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSQAVerification", "VERIFICATION_ID"), verificationId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSQAVerification", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPSQAVerification");
            r.set("SCHEDULE_ID", scheduleId);
            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setSchedulerId:: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static JSONObject getDataFetcherDetails(Long verificationId, String... columnsToBeFetched) {
      try {
         Criteria criteria = new Criteria(
            Column.getColumn(
               DataProviderEnrollmentSchedulerHandler.SSP_SQA_VERIFICATION_TABLE.TABLE_NAME.getName(),
               DataProviderEnrollmentSchedulerHandler.SSP_SQA_VERIFICATION_TABLE.VERIFICATION_ID.getName()
            ),
            verificationId,
            0
         );
         Row row = DBUtil.getFirstRow(DataProviderEnrollmentSchedulerHandler.SSP_SQA_VERIFICATION_TABLE.TABLE_NAME.getName(), criteria);
         if (row != null) {
            return columnsToBeFetched != null && columnsToBeFetched.length != 0
               ? DBUtil.getRowAsJSON(row, Arrays.asList(columnsToBeFetched))
               : DBUtil.getRowAsJSON(row);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDataFetcherDetails:: " + var4.getMessage(), (Throwable)var4);
      }

      return new JSONObject();
   }

   public static enum SSP_SQA_VERIFICATION_TABLE {
      TABLE_NAME("SSPSQAVerification"),
      VERIFICATION_ID("VERIFICATION_ID");

      private final String name;

      private SSP_SQA_VERIFICATION_TABLE(String value) {
         this.name = value;
      }

      public String getName() {
         return this.name;
      }
   }
}
