package com.manageengine.adssp.client.reports;

import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportSchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Date;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportSchedulerServlet {
   private static Logger logger = Logger.getLogger(ReportSchedulerServlet.class.getName());
   private static volatile ReportSchedulerServlet instance = null;

   public static ReportSchedulerServlet getInstance() {
      if (instance == null) {
         synchronized (ReportSchedulerServlet.class) {
            if (instance == null) {
               instance = new ReportSchedulerServlet();
            }
         }
      }

      return instance;
   }

   private ReportSchedulerServlet() {
   }

   public void getReportSchedulers(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         JSONObject returnObj = new JSONObject();
         JSONObject navigationDetails = new JSONObject("{\"START_COUNT\":1,\"END_COUNT\":10,\"RECORDS_PER_PAGE\":10,\"PAGE_NAVIGATION\":1}");
         if (request.getParameter("NAVIGATION_DETAILS") != null) {
            navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
         }

         requestObject.put("NAVIGATION_DETAILS", navigationDetails);
         ArrayList scheduledList = ReportSchedulerHandler.getSchedulersProps(loginId, requestObject);
         ReportSchedulerHandler.setAvailableList(request, requestObject, scheduledList);
         if (navigationDetails != null) {
            CommonUtil.setEndCntForNavData(navigationDetails, scheduledList.size());
         }

         returnObj.put("SCHEDULED_REPORTS", scheduledList);
         returnObj.put("HEADER_DETAILS", ReportSchedulerHandler.columnHeaderNames);
         returnObj.put("NAVIGATION_DETAILS", navigationDetails);
         returnObj.put("SEARCH_STRING", requestObject.optString("SEARCH_STRING", ""));
         returnObj.put("SORT_COLUMN_NAME", requestObject.optString("SORT_COLUMN_NAME", "SCHEDULE_NAME"));
         returnObj.put("IS_ASCENDING", requestObject.optBoolean("IS_ASCENDING", true));
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var9) {
         logger.log(Level.SEVERE, ":: Exception in the getReportSchedulers ::" + var9.getMessage(), (Throwable)var9);
      }
   }

   public void getReportSchedulerDetails(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      JSONObject returnObj = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         Boolean isMailConfigured = MailHandler.isMailConfigured();
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         JSONObject reportSchedulerDetails = new JSONObject();
         JSONArray configuredDomains = DomainHandler.getDomainListObject();
         Long scheduleId = requestObject.optLong("SCHEDULE_ID");
         if (!SchedulerHandler.isScheduleModificationAllowed(scheduleId, "SSPReportsScheduler")) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         if (scheduleId != 0L) {
            reportSchedulerDetails = ReportSchedulerHandler.getSchedulerProps(scheduleId, loginId);
            reportSchedulerDetails.put("SCHEDULE_NAME", rb.getString(reportSchedulerDetails.optString("SCHEDULE_NAME", "")));
            reportSchedulerDetails.put("DESCRIPTION", rb.getString(reportSchedulerDetails.optString("DESCRIPTION", "")));
         } else {
            reportSchedulerDetails.put("SCHEDULED_DOMAINS", new JSONArray());
            JSONObject domainVsOus = new JSONObject();

            for (int i = 0; i < configuredDomains.length(); i++) {
               JSONObject configuredDomainsObj = configuredDomains.optJSONObject(i);
               domainVsOus.put(configuredDomainsObj.optString("DOMAIN_NAME"), new ArrayList());
            }

            reportSchedulerDetails.put("DOMAIN_VS_OUS", domainVsOus);
            JSONObject inputParams = new JSONObject();
            inputParams.put("NOTIFY_ADMIN", false);
            inputParams.put("NOTIFY_MANAGER", false);
            reportSchedulerDetails.put("inputParams", inputParams);
         }

         ReportSchedulerHandler.updateSelectedOUs(reportSchedulerDetails);
         if (!reportSchedulerDetails.has("MAIL_SUBJECT")) {
            reportSchedulerDetails.put("MAIL_SUBJECT", "adssp.reports.schedule_reports.mail_settings_sub");
            reportSchedulerDetails.put("MAIL_CONTENT", "adssp.reports.schedule_reports.mail_settings_msg_html");
            reportSchedulerDetails.put("ADMIN_MAIL_PRIORITY", "Medium");
            reportSchedulerDetails.put("FILE_FORMAT", "HTML");
            reportSchedulerDetails.put("ATTACHMENT_TYPE", "FILE");
            reportSchedulerDetails.put("STORAGE_PATH", FileUtil.maskInstallationDirectory(FileUtil.getFolderPath("audit-data")));
         }

         if (!reportSchedulerDetails.has("MANAGER_MAIL_SUBJECT")) {
            reportSchedulerDetails.put("MANAGER_MAIL_SUBJECT", "adssp.reports.schedule_reports.mail_settings_mgr_sub");
            reportSchedulerDetails.put("MANAGER_MAIL_CONTENT", "adssp.reports.schedule_reports.mail_settings_mgr_msg_html");
            reportSchedulerDetails.put("MANAGER_FILE_FORMAT", "HTML");
            reportSchedulerDetails.put("MANAGER_ATTACHMENT_TYPE", "FILE");
         }

         if (!reportSchedulerDetails.has("EMAIL_ID") || reportSchedulerDetails.get("EMAIL_ID") == null) {
            reportSchedulerDetails.put("EMAIL_ID", isMailConfigured ? ServerUtil.getMailServerSettings().get("ADMIN_MAIL_ID") : "");
         }

         returnObj.put("SCHEDULE_DETAILS", reportSchedulerDetails);
         returnObj.put("CONFIGURED_DOMAINS", configuredDomains);
         JSONArray reportList = ReportSchedulerHandler.getReportList(request);
         JSONArray selectedReportList = new JSONArray();
         if (reportSchedulerDetails.has("SCHEDULED_REPORT_IDS") && reportSchedulerDetails.getJSONArray("SCHEDULED_REPORT_IDS").length() > 0) {
            ReportSchedulerHandler.setSelectedReports(reportList, selectedReportList, reportSchedulerDetails);
         }

         reportSchedulerDetails.put("MAIL_CONTENT", CommonUtil.removeUnsafeScripts(request, reportSchedulerDetails.optString("MAIL_CONTENT", "")));
         reportSchedulerDetails.put(
            "MANAGER_MAIL_CONTENT", CommonUtil.removeUnsafeScripts(request, reportSchedulerDetails.optString("MANAGER_MAIL_CONTENT", ""))
         );
         returnObj.put("REPORT_LIST", reportList);
         returnObj.put("SELECTED_REPORT_LIST", selectedReportList);
         returnObj.put("IS_MAIL_CONFIGURED", isMailConfigured);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, ":: Exception in the getReportSchedulerDetails::" + var15.getMessage(), (Throwable)var15);
         returnObj.put("eSTATUS", var15.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
   }

   public void saveReportScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         requestObj.put("LOGIN_ID", loginId);
         Long scheduleId = Long.parseLong(requestObj.optString("SCHEDULE_ID", null));
         String scheduleName = requestObj.optString("SCHEDULE_NAME", null);
         JSONArray domains = new JSONArray(requestObj.optString("DOMAINS"));
         if ((scheduleId == 0L || ReportSchedulerHandler.isReportScheduler(scheduleId))
            && PrivilegeAuthorizer.isAuthorizedDomains(domains)
            && SchedulerHandler.isScheduleModificationAllowed(scheduleId, loginId, "SSPReportsScheduler")) {
            if (SchedulerHandler.isSchedulerNameExist(scheduleId, scheduleName)) {
               responseObj.put("eSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_exists");
            } else if (FileUtil.isUNCFilePath(requestObj.optString("STORAGE_PATH")) && !ADSSPRoleHandler.isAdminUser(loginId)) {
               responseObj.put("eSTATUS", "adssp.reports.schedule_reports.storage_path.unc_storage_path");
            } else {
               ReportSchedulerHandler.setSchedulerProps(request, requestObj);
               if (scheduleId == 0L) {
                  responseObj.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_created");
               } else {
                  responseObj.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_updated");
               }
            }
         } else {
            responseObj.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
         }
      } catch (Exception var10) {
         responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, ":: Exception in the getReportSchedulers ::" + var10.getMessage(), (Throwable)var10);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void enableDisableReportScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.valueOf(request.getParameter("SCHEDULE_ID")) : null;
         if (!ReportSchedulerHandler.isReportScheduler(scheduleId) || !SchedulerHandler.isScheduleModificationAllowed(scheduleId, "SSPReportsScheduler")) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         SchedulerHandler.enableDisable(scheduleId);
         JSONObject schedulerProps = new JSONObject();
         SchedulerHandler.fillSchedulerDetails(scheduleId, schedulerProps);
         String nextRun = "-";
         if (((Date)schedulerProps.get("NEXT_SCHEDULE_TIME")).getTime() != 0L) {
            nextRun = TimeZoneUtil.getTimeInCustomFormat(((Date)schedulerProps.get("NEXT_SCHEDULE_TIME")).getTime(), requestObj);
         }

         responseObj.put("NEXT_RUN_TIME", nextRun);
         responseObj.put("sSTATUS", "adssp.admin.dashboard_updater.scheduler_status_changed");
      } catch (Exception var8) {
         responseObj.put("eSTATUS", var8.getMessage());
         logger.log(Level.SEVERE, ":: Exception in the enableDisableReportScheduler::" + var8.getMessage(), (Throwable)var8);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void deleteReportScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         HttpSession localHttpSession = request.getSession();
         Long loginId = (Long)localHttpSession.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.parseLong(request.getParameter("SCHEDULE_ID")) : null;
         boolean isDeleted = ReportSchedulerHandler.deleteScheduler(scheduleId, loginId);
         if (isDeleted) {
            responseObj.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_deleted");
         } else {
            responseObj.put("eSTATUS", "adssp.scheduler.common.del_sch_no_privilege");
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in the deleteReportScheduler ::" + var8.getMessage(), (Throwable)var8);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }
}
