package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import java.util.Date;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LogonScriptEnrollmentServlet {
   private static Logger logger = Logger.getLogger(LogonScriptEnrollmentServlet.class.getName());
   private static volatile LogonScriptEnrollmentServlet instance = null;
   public static final String[] COLUMN_HEADER_NAMES = new String[]{
      "adssp.common.text.actions",
      "adssp.common.text.scheduler_name",
      "adssp.reports.common.text.description",
      "adssp.common.text.policy_name",
      "adssp.common.text.schedule_frequency",
      "adssp.admin.schedulelist.column.schedule_next_run"
   };

   public static LogonScriptEnrollmentServlet getInstance() {
      if (instance == null) {
         synchronized (LogonScriptEnrollmentServlet.class) {
            if (instance == null) {
               instance = new LogonScriptEnrollmentServlet();
            }
         }
      }

      return instance;
   }

   public void getAllSchedulers(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         String domainName = DomainHandler.getDomainName(loginId);
         responseObject.put("HEADER_DETAILS", COLUMN_HEADER_NAMES);
         JSONArray schedulersDetails = AgentSchedulerHandler.getEnrollReminderSchedulerDetails(domainName);
         JSONArray allSchedulersGeneralDetails = new JSONArray();

         for (int i = 0; i < schedulersDetails.length(); i++) {
            JSONObject schedulerProp = schedulersDetails.getJSONObject(i);
            JSONObject scheduleGeneralProp = new JSONObject();
            Long scheduleId = schedulerProp.optLong("SCHEDULE_ID");
            scheduleGeneralProp.put("IS_ENABLED", schedulerProp.optInt("ADMIN_STATUS") == 3);
            scheduleGeneralProp.put("SCHEDULE_ID", scheduleId);
            scheduleGeneralProp.put("SCHEDULE_NAME", schedulerProp.optString("SCHEDULE_NAME"));
            scheduleGeneralProp.put("DESCRIPTION", schedulerProp.optString("DESCRIPTION"));
            scheduleGeneralProp.put("POLICY_NAME", AgentSchedulerHandler.getPolicies(scheduleId));
            scheduleGeneralProp.put("SCHEDULE_FREQUENCY", SchedulerUtil.getScheduledTimeFormat(request, schedulerProp));
            String nextRun = "...";
            if (schedulerProp.has("NEXT_SCHEDULE_TIME")) {
               Date nextRunDate = (Date)schedulerProp.get("NEXT_SCHEDULE_TIME");
               if (nextRunDate.getTime() != 0L) {
                  nextRun = TimeZoneUtil.getTimeInCustomFormat(nextRunDate.getTime(), requestObject);
               }
            }

            scheduleGeneralProp.put("NEXT_SCHEDULE_TIME", nextRun);
            allSchedulersGeneralDetails.put(scheduleGeneralProp);
         }

         responseObject.put("SCHEDULERS_DETAILS", allSchedulersGeneralDetails);
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         JSONArray enrollmentEnabledPolicies = PolicyHandler.getAllPoliciesWithEnrollPermission();
         JSONObject schedulerProp;
         if (requestObject.has("SCHEDULE_ID")) {
            Long schedulerId = requestObject.optLong("SCHEDULE_ID");
            if (!PrivilegeAuthorizer.isAuthorizedForPolicy(
               AgentSchedulerHandler.getEnrollRemainderDetails(schedulerId, new String[]{"POLICY_ID"}).optLong("POLICY_ID", -1L)
            )) {
               throw new ADSSPException("adssp.login.common.error.permission_denied");
            }

            schedulerProp = AgentSchedulerHandler.fillDetailsForEnrollReminder(requestObject.optLong("SCHEDULE_ID"));
            schedulerProp.put("SCHEDULE_FREQUENCY", SchedulerUtil.getScheduledTimeFormat(requestObject, schedulerProp));
         } else {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
            schedulerProp = new JSONObject();
            schedulerProp.put("WINDOW_TITLE", rb.getString("adssp.configurtion.quick_enrollment.enrollment_reminder.window_title"));
            schedulerProp.put("ENROLL_UI_TEXT", rb.getString("adssp.config.management.agent_scheduler.default_ui_text"));
            schedulerProp.put("ENROLL_BUTTON_TEXT", rb.getString("adssp.configurtion.quick_enrollment.enrollment_reminder.enroll_button_text"));
            schedulerProp.put("CANCEL_BUTTON_TEXT", rb.getString("adssp.configurtion.quick_enrollment.enrollment_reminder.cancel_button_text"));
            schedulerProp.put("CLOSE_BUTTON_TEXT", rb.getString("adssp.common.text.close"));
            schedulerProp.put("LOADING_TEXT", rb.getString("ads.common.text.loading"));
            schedulerProp.put("ENFORCE", false);
            if (enrollmentEnabledPolicies.length() > 0) {
               Long policyId = enrollmentEnabledPolicies.getJSONObject(0).optLong("POLICY_ID");
               schedulerProp.put("POLICY_ID", policyId);
            }
         }

         if (schedulerProp.has("POLICY_ID")) {
            boolean isSavedPolicyPresent = false;

            for (int i = 0; i < enrollmentEnabledPolicies.length(); i++) {
               JSONObject enrollmentEnabledPolicy = enrollmentEnabledPolicies.getJSONObject(i);
               if (enrollmentEnabledPolicy.optLong("POLICY_ID") == schedulerProp.optLong("POLICY_ID")) {
                  isSavedPolicyPresent = true;
                  break;
               }
            }

            if (!isSavedPolicyPresent) {
               JSONObject policyObject = new JSONObject();
               policyObject.put("POLICY_ID", schedulerProp.optLong("POLICY_ID"));
               policyObject.put("POLICY_NAME", PolicyHandler.getPolicyName(schedulerProp.optLong("POLICY_ID")));
               enrollmentEnabledPolicies.put(policyObject);
            }
         }

         responseObject.put("ENROLLMENT_ENABLED_POLICIES", enrollmentEnabledPolicies);
         responseObject.put("SCHEDULE_DETAILS", schedulerProp);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, ":: Exception in the getScheduleDetails ::" + var10.getMessage(), (Throwable)var10);
         responseObject.put("eSTATUS", var10.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void saveScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Long policyId = requestObject.optLong("POLICY_ID");
         if (!requestObject.has("SCHEDULE_ID")) {
            requestObject.put("SCHEDULE_ID", 0L);
            requestObject.put("ADMIN_STATUS", 3);
         }

         if (!requestObject.has("DESCRIPTION")) {
            requestObject.put("DESCRIPTION", "");
         }

         Long scheduleId = requestObject.optLong("SCHEDULE_ID");
         String scheduleName = requestObject.optString("SCHEDULE_NAME", null);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
         if (!requestObject.optString("SCHEDULE_NAME").trim().isEmpty() && policyId > 0L) {
            if (!SchedulerHandler.isSchedulerNameExist(scheduleId, scheduleName)) {
               if (!AgentSchedulerHandler.isPolicyConfiguredForReminder(policyId, scheduleId)) {
                  if (AgentSchedulerHandler.isUserAllowedToConfigurePolicy(loginId, policyId)) {
                     requestObject.put("TASK_ID", SchedulerHandler.getTaskID("com.adventnet.sym.adsm.common.server.taskengine.RemindToEnroll"));
                     requestObject.put("ADMIN_STATUS", 3);
                     JSONObject enrollmentReminderDetails = AgentSchedulerHandler.getEnrollRemainderDetails(scheduleId, new String[0]);
                     logger.log(Level.INFO, "The schedule props before update :: " + enrollmentReminderDetails);
                     Object newScheduleId = SchedulerHandler.updateReportScheduler(request, requestObject, false);
                     logger.log(Level.INFO, "Enrollment Reminder Sceduler is Id " + scheduleId);
                     AgentSchedulerHandler.updateEnrollRemainder(newScheduleId, requestObject, enrollmentReminderDetails);
                     AgentSchedulerUtil.writeScriptFile();
                     Properties prop = AgentSchedulerUtil.copyScriptFile(policyId);
                     if ("error".equals(prop.get("MSG_STATUS"))) {
                        responseObject.put("AUTO_CLOSE", false);
                        responseObject.put("wSTATUS", rb.getString((String)prop.get("MESSAGE")) + " - " + prop.get("DOMAIN_NAME"));
                     } else {
                        responseObject.put("sSTATUS", "adssp.common.scheduler.config_success");
                     }
                  } else {
                     responseObject.put("eSTATUS", "adssp.config.quick_enrollment.logon_script.permission_denied");
                  }
               } else {
                  responseObject.put("eSTATUS", "adssp.common.selected_policy_configured");
               }
            } else {
               responseObject.put("eSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_exists");
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, ":: Exception in the saveScheduleDetails ::" + var13.getMessage(), (Throwable)var13);
         responseObject.put("eSTATUS", var13.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void toggleScheduleState(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         if (requestObject.has("SCHEDULE_ID")) {
            Long scheduleId = requestObject.optLong("SCHEDULE_ID");
            if (!PrivilegeAuthorizer.isAuthorizedForPolicy(
               AgentSchedulerHandler.getEnrollRemainderDetails(scheduleId, new String[]{"POLICY_ID"}).optLong("POLICY_ID", -1L)
            )) {
               throw new ADSSPException("adssp.login.common.error.permission_denied");
            }

            SchedulerHandler.enableDisable(requestObject.optLong("SCHEDULE_ID"));
            JSONObject schedulerProps = new JSONObject();
            SchedulerHandler.fillSchedulerDetails(scheduleId, schedulerProps);
            String nextRun = "-";
            if (((Date)schedulerProps.get("NEXT_SCHEDULE_TIME")).getTime() != 0L) {
               nextRun = TimeZoneUtil.getTimeInCustomFormat(((Date)schedulerProps.get("NEXT_SCHEDULE_TIME")).getTime(), requestObject);
            }

            responseObject.put("NEXT_RUN_TIME", nextRun);
            responseObject.put("sSTATUS", "adssp.admin.dashboard_updater.scheduler_status_changed");
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in the toggleScheduleState ::" + var8.getMessage(), (Throwable)var8);
         responseObject.put("eSTATUS", var8.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void deleteSchedule(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         if (requestObject.has("SCHEDULE_ID")) {
            Long scheduleId = requestObject.optLong("SCHEDULE_ID");
            if (!PrivilegeAuthorizer.isAuthorizedForPolicy(
               AgentSchedulerHandler.getEnrollRemainderDetails(scheduleId, new String[]{"POLICY_ID"}).optLong("POLICY_ID", -1L)
            )) {
               throw new ADSSPException("adssp.login.common.error.permission_denied");
            }

            AgentSchedulerHandler.deleteEnrollmentReminder(scheduleId);
            responseObject.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_deleted");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in the deleteSchedule ::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
