package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentSchedulerHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class LogonAgentSchedulerServlet {
   private static Logger logger = Logger.getLogger(LogonAgentSchedulerServlet.class.getName());
   public static final String[] COLUMN_HEADER_NAMES = new String[]{
      "adssp.common.text.actions",
      "adssp.common.text.scheduler_name",
      "adssp.common.text.domain_name",
      "adssp.reports.common.text.description",
      "adssp.common.text.schedule_frequency",
      "adssp.common.text.technician_name.label"
   };
   private static volatile LogonAgentSchedulerServlet instance = null;

   public static LogonAgentSchedulerServlet getInstance() {
      if (instance == null) {
         synchronized (LogonAgentSchedulerServlet.class) {
            if (instance == null) {
               instance = new LogonAgentSchedulerServlet();
            }
         }
      }

      return instance;
   }

   public void getAllSchedulers(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObj = new JSONObject();

      try {
         Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
         String domainName;
         if (request.getParameter("SELECTED_DOMAIN") != null && !request.getParameter("SELECTED_DOMAIN").equals("")) {
            domainName = request.getParameter("SELECTED_DOMAIN");
         } else {
            domainName = DomainHandler.getDefaultDomain(loginId);
         }

         JSONArray logonAgentSchedulerArr = LogonAgentSchedulerHandler.getLogonAgentSchedulers(request, domainName);
         responseObj.put("SCHEDULER_LIST", logonAgentSchedulerArr);
         responseObj.put("DOMAIN_LIST", DomainHandler.getDomainListObject());
         responseObj.put("SELECTED_DOMAIN", domainName);
         responseObj.put("HEADER_DETAILS", COLUMN_HEADER_NAMES);
         responseObj.put("IS_SCHEDULER_ACTION_PERMITTED", LogonAgentInstallationHandler.isRemoteActionLicensed());
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
      }

      CommonUtil.setResponseJSON(request, response, responseObj);
   }

   public void toggleScheduleState(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObject = new JSONObject();

      try {
         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.parseLong(request.getParameter("SCHEDULE_ID")) : new Long(-1L);
         boolean isAgentInstallScheduler = LogonAgentSchedulerHandler.isAgentInstallScheduler(scheduleId);
         responseObject.put("IS_AGENT_INSTALL_SCHEDULER", isAgentInstallScheduler);
         if (!AccessURLHandler.isHttpsEnabled()
            && isAgentInstallScheduler
            && SchedulerHandler.getTaskInputProps(scheduleId, new String[]{"ADMIN_STATUS"}).optInt("ADMIN_STATUS") != SchedulerHandler.ADMIN_STATUS_ENABLED) {
            responseObject.put("SHOW_ENABLE_HTTPS_MESSAGE", true);
            throw new ADSSPException("adssp.configuration.gina.gina_install_scheduler.enable_https");
         }

         if (!LogonAgentInstallationHandler.isRemoteActionLicensed()
            || !LogonAgentSchedulerHandler.isAuthorizedForLogonAgentScheduler(scheduleId, new JSONArray())) {
            throw new ADSSPException("adssp.common.error.access_denied");
         }

         Integer currentAdminStatus = SchedulerHandler.enableDisable(scheduleId);
         if (currentAdminStatus != null) {
            Long loginId = AuthUtil.getUserCredential().getLoginId();
            String technicianName = UserUtil.getSamAccountNameByLoginId(loginId);
            JSONObject updateParams = new JSONObject();
            updateParams.put("TECHNICIAN_NAME", technicianName);
            LogonAgentSchedulerHandler.updateTechnician(scheduleId, updateParams);
            Long taskId = SchedulerHandler.getTaskId(scheduleId);
            String taskName = SchedulerHandler.getTaskName(taskId);
            if (currentAdminStatus == 3) {
               LogonAgentSchedulerHandler.populatecustomGinaTask(scheduleId, taskName);
            }

            responseObject.put("IS_ENABLED", currentAdminStatus);
            responseObject.put("UPDATED_TECHNICAN", technicianName);
            responseObject.put("sSTATUS", "adssp.common.text.success_update");
         } else {
            responseObject.put("eSTATUS", "adssp.config.admin_tools.helpdesk.update_failed");
         }
      } catch (ADSSPException var12) {
         logger.log(Level.SEVERE, "::Exception message::" + var12.getMessage(), (Throwable)var12);
         responseObject.put("eSTATUS", var12.getMessage());
      } catch (Exception var13) {
         logger.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
         responseObject.put("eSTATUS", "adssp.config.admin_tools.helpdesk.update_failed");
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObject = new JSONObject();

      try {
         if (!LogonAgentInstallationHandler.isRemoteActionLicensed()) {
            throw new ADSSPException("adssp.common.error.access_denied");
         }

         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.parseLong(request.getParameter("SCHEDULE_ID")) : new Long(-1L);
         JSONObject schedulerProp = LogonAgentSchedulerHandler.getLogonAgentSchedulerDetails(scheduleId);
         responseObject.put("SCHEDULE_DETAILS", schedulerProp);
         responseObject.put("IS_AGENT_INSTALL_SCHEDULER", LogonAgentSchedulerHandler.isAgentInstallScheduler(scheduleId));
      } catch (ADSSPException var6) {
         logger.log(Level.SEVERE, "::Exception message::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
         responseObject.put("eSTATUS", var7.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void saveScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.parseLong(request.getParameter("SCHEDULE_ID")) : new Long(-1L);
         boolean isAgentInstallScheduler = LogonAgentSchedulerHandler.isAgentInstallScheduler(scheduleId);
         responseObject.put("IS_AGENT_INSTALL_SCHEDULER", isAgentInstallScheduler);
         if (isAgentInstallScheduler && !AccessURLHandler.isHttpsEnabled()) {
            responseObject.put("SHOW_ENABLE_HTTPS_MESSAGE", true);
            throw new ADSSPException("adssp.configuration.gina.gina_install_scheduler.enable_https");
         }

         JSONArray schedulerCriteria = new JSONArray();
         schedulerCriteria.put(
            new JSONObject().put("COLUMN_NAME", "SCHEDULE_NAME").put("VALUE", requestObject.optString("SCHEDULE_NAME", "")).put("TABLE_NAME", "Schedule")
         );
         schedulerCriteria.put(
            new JSONObject().put("COLUMN_NAME", "DOMAIN_NAME").put("VALUE", requestObject.optString("DOMAIN_NAME", "")).put("TABLE_NAME", "SSPASConfiguration")
         );
         schedulerCriteria.put(
            new JSONObject().put("COLUMN_NAME", "AGENT_ID").put("VALUE", requestObject.optLong("AGENT_ID", -1L)).put("TABLE_NAME", "SSPASConfiguration")
         );
         if (!LogonAgentInstallationHandler.isRemoteActionLicensed()
            || !LogonAgentSchedulerHandler.isAuthorizedForLogonAgentScheduler(scheduleId, schedulerCriteria)) {
            throw new Exception("adssp.login.common.error.permission_denied");
         }

         LogonAgentSchedulerHandler.updateLogonAgentConfiguration(requestObject);
         responseObject.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_updated");
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
         responseObject.put("eSTATUS", var8.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
