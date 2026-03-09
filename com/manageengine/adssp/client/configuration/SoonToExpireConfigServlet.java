package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Criteria;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.SoonToExpireHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.sms.SMSHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class SoonToExpireConfigServlet {
   private static Logger logger = Logger.getLogger(SoonToExpireConfigServlet.class.getName());
   private static volatile SoonToExpireConfigServlet instance = null;

   public static SoonToExpireConfigServlet getInstance() {
      if (instance == null) {
         synchronized (SoonToExpireConfigServlet.class) {
            if (instance == null) {
               instance = new SoonToExpireConfigServlet();
            }
         }
      }

      return instance;
   }

   private SoonToExpireConfigServlet() {
   }

   public void getAllScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject returnObj = new JSONObject();
         JSONArray domainList = DomainHandler.getDomainListObject();
         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.parseLong(request.getParameter("SCHEDULE_ID")) : null;
         returnObj.put("CONFIGURED_DOMAINS", domainList);
         JSONObject navigationDetails = new JSONObject("{\"START_COUNT\":1,\"END_COUNT\":10,\"RECORDS_PER_PAGE\":10,\"PAGE_NAVIGATION\":1}");
         if (request.getParameter("NAVIGATION_DETAILS") != null) {
            navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
         }

         JSONObject searchDetails = new JSONObject();
         if (request.getParameter("SEARCH_DETAILS") != null) {
            searchDetails = new JSONObject(request.getParameter("SEARCH_DETAILS"));
         }

         JSONObject sortDetails = new JSONObject();
         if (request.getParameter("SORTING_DETAILS") != null) {
            sortDetails = new JSONObject(request.getParameter("SORTING_DETAILS"));
         }

         searchDetails.put("SCHEDULE_ID", scheduleId);
         SoonToExpireHandler.getInstance();
         returnObj.put("SCHEDULE_DETAILS", SoonToExpireHandler.getSTENotificationProps(searchDetails, navigationDetails, sortDetails));
         returnObj.put("TOTAL_RECORDS", SoonToExpireHandler.totalRecords());
         returnObj.put("IS_MAIL_CONFIGURED", MailHandler.isMailConfigured());
         returnObj.put("IS_SMS_CONFIGURED", SMSHandler.isSMSConfigured());
         returnObj.put("SCHEDULE_PERIODS_LIST", SchedulerUtil.getScheduleTimePeriods());
         returnObj.put("ATTACHMENT_FILES_LIMIT", ADSSPPersUtil.getSyMParameter("ATTACHMENT_FILES_LIMIT"));
         JSONObject mailSettings = MailHandler.getMailSettings();
         String adminMail = mailSettings.has("ADMIN_MAIL_ID") ? mailSettings.optString("ADMIN_MAIL_ID", null) : "";
         returnObj.put("ADMIN_MAIL_ID", adminMail);
         JSONObject accessUrlProps = AccessURLHandler.getAccessURLProperties();
         String context = accessUrlProps.optString("CONTEXT");
         if (context.equals("")) {
            context = CommonUtil.getContextPathFromServerXml();
         }

         context = context != null ? context.trim() : "";
         accessUrlProps.put("CONTEXT", context);
         accessUrlProps.put("SHOW_HTTPS_ALERT_FOR_GINA", LogonAgentInstallationHandler.getComputersCount("INSTALLED") > 0);
         accessUrlProps.put("GINA_HTTP_ALERT_MESSAGE", "adssp.admin.connection.access_url_alert_gina_with_http");
         accessUrlProps.put("IS_FIDO_AUTH_ENABLED", FIDOAuthenticator.isAnyFIDOConfigEnabled());
         accessUrlProps.put(
            "FIDO_RP_ID", (String)DBUtil.getColumnValue("SSPFIDOConfiguration", "RELYING_PARTY_IDENTIFIER", (Criteria)null, new SSPPersistenceBean[0])
         );
         returnObj.put("ACCESS_URL_PROPS", accessUrlProps);
         String auditHome = new File(System.getProperty("server.home")).getAbsolutePath();
         auditHome = auditHome.replaceFirst("\\\\bin\\\\..", "\\\\audit-data");
         returnObj.put("AUDIT_STORAGE_PATH", FileUtil.maskInstallationDirectory(auditHome));
         returnObj.put("CUSTOM_LDAP_ATTRIBUTES", ReportAttributeHandler.getInstance().getFieldList());
         returnObj.put("SHOW_EXPORT_FIELD", ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.REPORTS_MAIL_EXPORT));
         returnObj.put("NAVIGATION_DETAILS", navigationDetails);
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in getAllScheduleDetails method ", (Throwable)var14);
      }
   }

   public void getScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject returnObj = new JSONObject();
         JSONArray domainList = DomainHandler.getDomainListObject();
         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.parseLong(request.getParameter("SCHEDULE_ID")) : null;
         if (!SoonToExpireHandler.isSTEPSchedule(scheduleId)) {
            returnObj.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
            com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
            throw new ADSSPException("adssp.reports.schedule_reports.no_privilege_status");
         }

         returnObj.put("CONFIGURED_DOMAINS", domainList);
         JSONObject navigationDetails = new JSONObject("{\"START_COUNT\":1,\"END_COUNT\":10,\"RECORDS_PER_PAGE\":10,\"PAGE_NAVIGATION\":1}");
         if (request.getParameter("NAVIGATION_DETAILS") != null) {
            navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
         }

         JSONObject searchDetails = new JSONObject();
         if (request.getParameter("SEARCH_DETAILS") != null) {
            searchDetails = new JSONObject(request.getParameter("SEARCH_DETAILS"));
         }

         JSONObject sortDetails = new JSONObject();
         if (request.getParameter("SORTING_DETAILS") != null) {
            sortDetails = new JSONObject(request.getParameter("SORTING_DETAILS"));
         }

         searchDetails.put("SCHEDULE_ID", scheduleId);
         SoonToExpireHandler.getInstance();
         returnObj.put(
            "SCHEDULE_DETAILS",
            SoonToExpireHandler.removeUnsafeScriptInSTEPSchedulerProps(
               request, SoonToExpireHandler.getSTENotificationProps(searchDetails, navigationDetails, sortDetails, true)
            )
         );
         returnObj.put("TOTAL_RECORDS", SoonToExpireHandler.totalRecords());
         returnObj.put("IS_MAIL_CONFIGURED", MailHandler.isMailConfigured());
         returnObj.put("IS_SMS_CONFIGURED", SMSHandler.isSMSConfigured());
         returnObj.put("SCHEDULE_PERIODS_LIST", SchedulerUtil.getScheduleTimePeriods());
         JSONObject mailSettings = MailHandler.getMailSettings();
         String adminMail = mailSettings.has("ADMIN_MAIL_ID") ? mailSettings.optString("ADMIN_MAIL_ID", null) : "";
         returnObj.put("ADMIN_MAIL_ID", adminMail);
         JSONObject accessUrlProps = AccessURLHandler.getAccessURLProperties();
         accessUrlProps.put("SHOW_HTTPS_ALERT_FOR_GINA", LogonAgentInstallationHandler.getComputersCount("INSTALLED") > 0);
         accessUrlProps.put("GINA_HTTP_ALERT_MESSAGE", "adssp.admin.connection.access_url_alert_gina_with_http");
         returnObj.put("ACCESS_URL_PROPS", accessUrlProps);
         String auditHome = new File(System.getProperty("server.home")).getAbsolutePath();
         auditHome = auditHome.replaceFirst("\\\\bin\\\\..", "\\\\audit-data");
         returnObj.put("AUDIT_STORAGE_PATH", FileUtil.maskInstallationDirectory(auditHome));
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in getScheduleDetails method ", (Throwable)var13);
      }
   }

   public void createOrUpdate(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject statusJson = new JSONObject();

      try {
         String isCreate = request.getParameter("IS_CREATE");
         JSONObject stepParams = new JSONObject(request.getParameter("STEP_PROPS"));
         Long scheduleId = Long.parseLong(stepParams.optString("SCHEDULE_ID", null));
         String scheduleName = stepParams.optString("SCHEDULE_NAME", null);
         JSONArray domains = new JSONArray(stepParams.optString("DOMAINS"));
         if (PrivilegeAuthorizer.isAuthorizedDomains(domains) && (scheduleId == 0L || SoonToExpireHandler.isSTEPSchedule(scheduleId))) {
            if (SchedulerHandler.isSchedulerNameExist(scheduleId, scheduleName)) {
               statusJson.put("eSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_exists");
            } else {
               SoonToExpireHandler.saveSTENotificationProps(stepParams, request);
               String sStatus = "adssp.admin.policies.scheduler.soon_to_expire_success_updated";
               if ("true".equals(isCreate)) {
                  sStatus = "adssp.admin.policies.scheduler.soon_to_expire_success_created";
               }

               statusJson.put("sSTATUS", sStatus);
            }
         } else {
            statusJson.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
         }
      } catch (Exception var10) {
         statusJson.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "Exception in createOrUpdate method ", (Throwable)var10);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, statusJson.toString());
   }

   public void enableDisable(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject returnObj = new JSONObject();
         Long scheduleId = Long.parseLong(request.getParameter("SCHEDULE_ID"));
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         List<String> authorizedDomains = DomainHandler.getAllowedDomainList(loginId);
         if (SchedulerHandler.containsAuthorizedDomains(scheduleId, authorizedDomains) && SoonToExpireHandler.isSTEPSchedule(scheduleId)) {
            SchedulerHandler.getInstance();
            SchedulerHandler.enableDisable(scheduleId);
         } else {
            returnObj.put("eSTATUS", "adssp.reports.schedule_reports.no_privilege_status");
         }

         JSONObject navigationDetails = new JSONObject("{\"START_COUNT\":1,\"END_COUNT\":10,\"RECORDS_PER_PAGE\":10,\"PAGE_NAVIGATION\":1}");
         if (request.getParameter("NAVIGATION_DETAILS") != null) {
            navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
         }

         JSONObject searchDetails = new JSONObject();
         if (request.getParameter("SEARCH_DETAILS") != null) {
            searchDetails = new JSONObject(request.getParameter("SEARCH_DETAILS"));
         }

         JSONObject sortDetails = new JSONObject();
         if (request.getParameter("SORTING_DETAILS") != null) {
            sortDetails = new JSONObject(request.getParameter("SORTING_DETAILS"));
         }

         JSONArray steProps = SoonToExpireHandler.getSTENotificationProps(searchDetails, navigationDetails, sortDetails);
         returnObj.put("SCHEDULE_DETAILS", steProps);
         returnObj.put("TOTAL_RECORDS", SoonToExpireHandler.totalRecords());
         if (!returnObj.has("eSTATUS")) {
            returnObj.put("sSTATUS", "adssp.reports.schedule_reports.scheduler_status_changed");
         }

         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in enableDisable method ", (Throwable)var11);
      }
   }

   public void deleteSchedule(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         Long scheduleId = Long.parseLong(request.getParameter("SCHEDULE_ID"));
         JSONObject returnObj = new JSONObject();
         if (!SoonToExpireHandler.isSTEPSchedule(scheduleId)) {
            returnObj.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
            com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         SoonToExpireHandler.getInstance();
         SoonToExpireHandler.deleteScheduler(scheduleId);
         JSONObject navigationDetails = new JSONObject("{\"START_COUNT\":1,\"END_COUNT\":10,\"RECORDS_PER_PAGE\":10,\"PAGE_NAVIGATION\":1}");
         if (request.getParameter("NAVIGATION_DETAILS") != null) {
            navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
         }

         JSONObject searchDetails = new JSONObject();
         if (request.getParameter("SEARCH_DETAILS") != null) {
            searchDetails = new JSONObject(request.getParameter("SEARCH_DETAILS"));
         }

         JSONObject sortDetails = new JSONObject();
         if (request.getParameter("SORTING_DETAILS") != null) {
            sortDetails = new JSONObject(request.getParameter("SORTING_DETAILS"));
         }

         JSONArray steProps = SoonToExpireHandler.getSTENotificationProps(searchDetails, navigationDetails, sortDetails);
         returnObj.put("SCHEDULE_DETAILS", steProps);
         returnObj.put("TOTAL_RECORDS", SoonToExpireHandler.totalRecords());
         returnObj.put("NAVIGATION_DETAILS", navigationDetails);
         returnObj.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_deleted");
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in deleteSchedule method ", (Throwable)var10);
      }
   }

   public void run(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String status = "success";

      try {
         Long scheduleId = Long.parseLong(request.getParameter("SCHEDULE_ID"));
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         List<String> authorizedDomains = DomainHandler.getAllowedDomainList(loginId);
         if (!SoonToExpireHandler.isSTEPSchedule(scheduleId) || !SchedulerHandler.containsAuthorizedDomains(scheduleId, authorizedDomains)) {
            responseObj.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
            com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         SchedulerHandler.getInstance().removeAsyncSchedulerEntry(scheduleId.toString());
         status = rb.getString(SchedulerHandler.getInstance().run(scheduleId));
         responseObj.put("sSTATUS", status);
         JSONObject navigationDetails = new JSONObject("{\"START_COUNT\":1,\"END_COUNT\":10,\"RECORDS_PER_PAGE\":10,\"PAGE_NAVIGATION\":1}");
         if (request.getParameter("NAVIGATION_DETAILS") != null) {
            navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
         }

         JSONObject searchDetails = new JSONObject();
         if (request.getParameter("SEARCH_DETAILS") != null) {
            searchDetails = new JSONObject(request.getParameter("SEARCH_DETAILS"));
         }

         JSONObject sortDetails = new JSONObject();
         if (request.getParameter("SORTING_DETAILS") != null) {
            sortDetails = new JSONObject(request.getParameter("SORTING_DETAILS"));
         }

         JSONArray steProps = SoonToExpireHandler.getSTENotificationProps(searchDetails, navigationDetails, sortDetails, true);
         responseObj.put("SCHEDULE_DETAILS", steProps);
         responseObj.put("TOTAL_RECORDS", SoonToExpireHandler.totalRecords());
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
      } catch (Exception var13) {
         status = rb.getString(var13.getMessage());
         if (status.equalsIgnoreCase(var13.getMessage())) {
            status = rb.getString("adssp.common.text.failure");
         }

         responseObj.put("eSTATUS", status);
         logger.log(Level.SEVERE, "Exception in run method ", (Throwable)var13);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void getReportDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String uuId = request.getParameter("UNIQUE_GENERATION_ID");
         JSONObject navigationDetails = new JSONObject(request.getParameter("NAVIGATION_DETAILS"));
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         List<String> authorizedDomains = DomainHandler.getAllowedDomainList(loginId);
         navigationDetails.put("AUTHORIZED_DOMAINS", authorizedDomains);
         JSONObject obj = SoonToExpireHandler.getPasswordExpReportDetails(uuId, navigationDetails, "SSPSTEMailAudit", authorizedDomains);
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, obj.toString());
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getReportDetails method ", (Throwable)var8);
      }
   }
}
