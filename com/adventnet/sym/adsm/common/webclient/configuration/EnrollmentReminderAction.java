package com.adventnet.sym.adsm.common.webclient.configuration;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.AgentSchedulerHandler;
import com.adventnet.sym.adsm.common.server.admin.LayoutHandler;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.SchedulerHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.scheduler.SchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.webclient.util.ScheduleUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class EnrollmentReminderAction extends DispatchAction {
   Logger logger = Logger.getLogger(EnrollmentReminderAction.class.getName());

   public ActionForward unspecified(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String user = request.getParameter("user");
      String domainFlatName = request.getParameter("domainFlatName");
      String domainDnsName = request.getParameter("domainDNSName");
      if (user != null && domainFlatName != null && domainDnsName != null) {
         request.getSession().setAttribute("isForceEnrollment", "true");
         String domainName = null;
         if (domainDnsName != null && !domainDnsName.equals("")) {
            domainName = DomainHandler.getDomainData("DOMAIN_DNS_NAME", domainDnsName, "DOMAIN_NAME");
         } else {
            domainName = DomainHandler.getDomainData("DOMAIN_FLAT_NAME", domainFlatName, "DOMAIN_NAME");
         }

         if (domainName == null) {
            return mapping.findForward(null);
         } else {
            this.logger.log(Level.INFO, "Checking enroll status for " + user + " of " + domainName);
            Boolean skipPolicySelection = request.getParameter("manualScript") != null && "true".equalsIgnoreCase(request.getParameter("manualScript"));
            Boolean forceEnroll = request.getParameter("forceEnroll") == null || !"false".equalsIgnoreCase(request.getParameter("forceEnroll"));
            Properties forceStatusProp = SchedulerHandler.getForceStatus(user, domainName, skipPolicySelection);
            Boolean status = (Boolean)forceStatusProp.get("status");
            Long policyId = (Long)forceStatusProp.get("policyId");
            Boolean userCountExceeded = forceStatusProp.containsKey("licenseLimitExceeded") ? (Boolean)forceStatusProp.get("licenseLimitExceeded") : false;
            new Properties();
            Properties prop = AgentSchedulerUtil.getScriptDetails(policyId, skipPolicySelection, forceEnroll);
            Boolean enforce = (Boolean)prop.get("ENFORCE");
            response.setContentType("text/xml;charset=UTF-8");
            PrintWriter writer = response.getWriter();
            writer.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
            writer.append("<CheckEnrollment>");
            Long userId = ADSSPUserHandler.getLoginId(user, domainName);
            Boolean isUserBlocked = MFAUtil.isUserBlocked(policyId, userId);
            String loginStatus = (String)request.getSession().getAttribute("login_status");
            if (userCountExceeded) {
               String licenseErrorMessage = "adssp.exception.java.license.limit_exceeded_user_msg";
               writer.append("<license_limit_exceeded>").append("License Limit Exceeded").append("</license_limit_exceeded>");
               writer.append("<license_error>").append(StrUtil.encodeURIComponent(rb.getString(licenseErrorMessage))).append("</license_error>");
            } else if (isUserBlocked) {
               if (loginStatus != null && loginStatus.equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")) {
                  this.logger.log(Level.INFO, "User is Blocked: removing enforcement " + user);
                  writer.append("<status>").append("User Account Blocked").append("</status>");
                  writer.append("<blocking_error>").append(StrUtil.encodeURIComponent(rb.getString(loginStatus))).append("</blocking_error>");
               } else {
                  this.logger.log(Level.INFO, "User Account is in Blocked state: skip enrollment - " + user);
                  writer.append("<status>").append("Skip Enrollment").append("</status>");
               }
            } else if (status) {
               boolean isUserCanCompleteEnrollment = forceStatusProp.get("isUserCanCompleteEnrollment") != null
                  ? (Boolean)forceStatusProp.get("isUserCanCompleteEnrollment")
                  : true;
               writer.append("<status>").append("Non-Enrolled User").append("</status>");
               if (prop.get("ENROLL_UI_TEXT") != null) {
                  writer.append("<enroll_ui_text>")
                     .append(StrUtil.encodeURIComponent(rb.getString((String)prop.get("ENROLL_UI_TEXT"))))
                     .append("</enroll_ui_text>");
               }

               writer.append("<enforce>").append(String.valueOf(enforce && isUserCanCompleteEnrollment)).append("</enforce>");
            } else {
               Boolean enforceSU = false;
               Hashtable MFprop = LayoutHandler.getUserMFDetails(user, domainName, policyId);
               Boolean isAllMFPopulated = (Boolean)MFprop.get("isAllMFPopulated");
               Boolean isMFUpdateForced = (Boolean)MFprop.get("isMFUpdateForced");
               if (!isAllMFPopulated && isMFUpdateForced && enforce) {
                  enforceSU = true;
               }

               writer.append("<enforceSU>").append(String.valueOf(enforceSU)).append("</enforceSU>");
               this.logger.log(Level.INFO, "Gonna remove script path for " + user);
               writer.append("<status>").append("Enrolled User").append("</status>");
               AgentSchedulerUtil.removeScriptPath(domainName, user);
            }

            writer.append("<CUSTOM_TEXTS>");
            if (prop.getProperty("WINDOW_TITLE") != null) {
               writer.append("<WINDOW_TITLE>").append(StrUtil.encodeURIComponent(rb.getString(prop.getProperty("WINDOW_TITLE")))).append("</WINDOW_TITLE>");
            }

            if (prop.getProperty("ENROLL_BUTTON_TEXT") != null) {
               writer.append("<ENROLL_BUTTON_TEXT>")
                  .append(StrUtil.encodeURIComponent(rb.getString(prop.getProperty("ENROLL_BUTTON_TEXT"))))
                  .append("</ENROLL_BUTTON_TEXT>");
               writer.append("<enroll_ui_enroll>")
                  .append(StrUtil.encodeURIComponent(rb.getString((String)prop.get("ENROLL_BUTTON_TEXT"))))
                  .append("</enroll_ui_enroll>");
            }

            if (prop.getProperty("CANCEL_BUTTON_TEXT") != null) {
               writer.append("<CANCEL_BUTTON_TEXT>")
                  .append(StrUtil.encodeURIComponent(rb.getString(prop.getProperty("CANCEL_BUTTON_TEXT"))))
                  .append("</CANCEL_BUTTON_TEXT>");
               writer.append("<enroll_ui_cancel>")
                  .append(StrUtil.encodeURIComponent(rb.getString((String)prop.get("CANCEL_BUTTON_TEXT"))))
                  .append("</enroll_ui_cancel>");
            }

            if (prop.getProperty("CLOSE_BUTTON_TEXT") != null) {
               writer.append("<CLOSE_BUTTON_TEXT>")
                  .append(StrUtil.encodeURIComponent(rb.getString(prop.getProperty("CLOSE_BUTTON_TEXT"))))
                  .append("</CLOSE_BUTTON_TEXT>");
            }

            if (prop.getProperty("LOADING_TEXT") != null) {
               writer.append("<LOADING_TEXT>").append(StrUtil.encodeURIComponent(rb.getString(prop.getProperty("LOADING_TEXT")))).append("</LOADING_TEXT>");
            }

            writer.append("</CUSTOM_TEXTS>");
            writer.append("</CheckEnrollment>");
            writer.close();
            return mapping.findForward(null);
         }
      } else {
         return mapping.findForward(null);
      }
   }

   public ActionForward viewSchedulers(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      ArrayList<Properties> scheduleConfigList = new ArrayList<>();
      String[] columnHeaderNames = new String[]{
         "adssp.common.text.actions",
         "adssp.common.text.scheduler_name",
         "adssp.reports.common.text.description",
         "adssp.common.text.policy_name",
         "adssp.common.text.schedule_frequency",
         "adssp.admin.schedulelist.column.schedule_next_run"
      };

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         String domainName = DomainHandler.getDomainName(loginId);
         ArrayList list = AgentSchedulerHandler.getEnrollReminderSchedulerDetails(domainName);
         if (list.size() != 0) {
            for (int i = 0; i < list.size(); i++) {
               Properties taskProps = new Properties();
               HashMap prop = (HashMap)list.get(i);
               String eDImage = ((Integer)prop.get("ADMIN_STATUS")).equals(SchedulerUtil.ADMIN_STATUS_ENABLE) ? "enableIcon" : "disableIcon";
               Long schId = (Long)prop.get("SCHEDULE_ID");
               ArrayList actions = new ArrayList();
               Hashtable enableDisable = new Hashtable();
               enableDisable.put("TITLE_MSG", "adssp.admin.policies.soon_to_expire_enable_disable_schedule");
               enableDisable.put("JS_FUNCTION", "enableDisable('EnrollmentReminderAction.do','Enrollment','" + schId + "')");
               enableDisable.put("ICON_STYLE", "flLeft curPoint " + eDImage);
               enableDisable.put("ICON_ID", "adminStatusImg_" + schId);
               actions.add(enableDisable);
               Hashtable editItem = new Hashtable();
               editItem.put("TITLE_MSG", "adssp.admin.policies.soon_to_expire_edit_schedule");
               editItem.put(
                  "JS_FUNCTION",
                  "SubmitCsrfForm('EnrollmentReminderAction.do?methodToCall=view&selectedTile=Enrollment&selectedTab=configuration&scheduleId=" + schId + "')"
               );
               editItem.put("ICON_STYLE", "editIcon");
               actions.add(editItem);
               Hashtable deleteItem = new Hashtable();
               deleteItem.put("TITLE_MSG", "adssp.admin.policies.soon_to_expire_del_schedule");
               deleteItem.put(
                  "JS_FUNCTION_ONCLICK",
                  "confirmMsg(jsTitleMsg.adssp_admin_policies_ste_confirm_delete_scheduler,'SubmitCsrfForm','EnrollmentReminderAction.do?methodToCall=deleteScheduler&selectedTile=Enrollment&selectedTab=configuration&scheduleId="
                     + schId
                     + "')"
               );
               deleteItem.put("ICON_STYLE", "deleteSymbol");
               actions.add(deleteItem);
               String nextRun = "...";
               if (((Date)prop.get("NEXT_SCHEDULE_TIME")).getTime() != 0L) {
                  nextRun = TimeZoneUtil.getTimeInCustomFormat(((Date)prop.get("NEXT_SCHEDULE_TIME")).getTime(), request);
               }

               taskProps.put("SCHEDULE_ID", schId);
               taskProps.put(columnHeaderNames[0], actions);
               taskProps.put(columnHeaderNames[1], (String)prop.get("SCHEDULE_NAME"));
               taskProps.put(columnHeaderNames[2], (String)prop.get("DESCRIPTION"));
               taskProps.put(columnHeaderNames[3], AgentSchedulerHandler.getPolicies(schId));
               taskProps.put(columnHeaderNames[4], ScheduleUtil.getScheduledTimeFormat(request, prop));
               taskProps.put(columnHeaderNames[5], nextRun);
               scheduleConfigList.add(taskProps);
            }

            request.setAttribute("SCHEDULED_REPORTS", scheduleConfigList);
            request.setAttribute("AVAIL_HEADER_NAME", "adssp.reports.schedule_reports.header.available_scheduler");
            request.setAttribute("AS_COL_HEADER_NAMES", columnHeaderNames);
            Hashtable backProp = new Hashtable();
            backProp.put("JS_FUNC", "backToList('EnrollmentConfig.do?selectedTab=configuration&selectedTile=Enrollment')");
            backProp.put("ICON_STYLE", "back-button");
            backProp.put("DISPLAY_MSG", "adssp.common.text.back_to_list");
            request.setAttribute("BUTTON_PROP", backProp);
         } else {
            DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("AgentSchedulerBean");
            this.setDefaultValues(bean, mapping, request, 0L);
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return mapping.findForward("schedulePage");
   }

   public ActionForward view(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         HttpSession session = request.getSession();
         DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("AgentSchedulerBean");
         Long scheduleId = request.getParameter("scheduleId") != null ? Long.valueOf(request.getParameter("scheduleId")) : 0L;
         this.setDefaultValues(bean, mapping, request, scheduleId);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return mapping.findForward("schedulePage");
   }

   public ActionForward saveValues(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String message = "adssp.common.scheduler.config_success";
      String msgStatus = "success";
      HttpSession session = request.getSession();
      DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("AgentSchedulerBean");
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      Object scheduleId = "";

      try {
         String msg = this.validateScheduler(request, loginId);
         if ("success".equals(msg)) {
            Hashtable scheduleProps = new Hashtable();
            String schType = request.getParameter("SCHEDULE_TYPE");
            scheduleProps.put("SCHEDULE_NAME", request.getParameter("SCHEDULE_NAME"));
            scheduleProps.put("DESCRIPTION", request.getParameter("DESCRIPTION"));
            scheduleProps.put("SCHEDULE_TYPE", schType);
            scheduleProps.put("DAY_OF_WEEK", bean.get("DAY_OF_WEEK"));
            scheduleProps.put("DATE_OF_MONTH", bean.get("DATE_OF_MONTH"));
            scheduleProps.put("TASK_ID", SchedulerHandler.getTaskID("com.adventnet.sym.adsm.common.server.taskengine.RemindToEnroll"));
            scheduleProps.put("ADMIN_STATUS", SchedulerUtil.ADMIN_STATUS_ENABLE);
            scheduleProps.put("SCHEDULE_ID", Long.parseLong(request.getParameter("scheduleId")));
            Long minOfHour = null;
            Long timeOfDay;
            if ("Hourly".equalsIgnoreCase(schType)) {
               timeOfDay = (Long)bean.get("TIME_PERIOD");
               minOfHour = (Long)bean.get("HOURLY_MINS_OF_HOUR");
            } else {
               timeOfDay = (Long)bean.get("TIME_OF_DAY");
               minOfHour = (Long)bean.get("MINS_OF_HOUR");
            }

            scheduleProps.put("TIME_OF_DAY", timeOfDay);
            scheduleProps.put("MINS_OF_HOUR", minOfHour);
            Long prevScheduleId = Long.parseLong(request.getParameter("scheduleId"));
            Properties enrollProp = AgentSchedulerHandler.getEnrollRemainderDetails(prevScheduleId);
            this.logger.log(Level.INFO, "The schedule props before update :: " + scheduleProps);
            SchedulerHandler.getInstance();
            scheduleId = SchedulerHandler.updateReportScheduler(scheduleProps, request, false);
            this.logger.log(Level.INFO, "Enrollment Reminder Sceduler is Id " + scheduleId);
            Long policyId = new Long(request.getParameter("POLICIES"));
            if (!"-1".equals(scheduleId.toString())) {
               AgentSchedulerHandler.updateEnrollRemainder(scheduleId, request, enrollProp);
               AgentSchedulerUtil.writeScriptFile();
               Properties prop = AgentSchedulerUtil.copyScriptFile(policyId);
               if ("error".equals((String)prop.get("MSG_STATUS"))) {
                  message = rb.getString((String)prop.get("MESSAGE")) + " - " + (String)prop.get("DOMAIN_NAME");
               }
            }

            this.viewSchedulers(mapping, form, request, response);
         } else {
            message = msg;
            msgStatus = "error";
            this.view(mapping, form, request, response);
         }
      } catch (Exception var21) {
         msgStatus = "error";
         var21.printStackTrace();
      }

      request.setAttribute("message", rb.getString(message));
      request.setAttribute("messageType", msgStatus);
      return mapping.findForward("schedulePage");
   }

   public ActionForward enableDisableScheduler(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         String scheduleId = request.getParameter("scheduleId");
         String image = SchedulerHandler.enableDisableScheduler(scheduleId);
         PrintWriter out = response.getWriter();
         out.write(image);
         out.close();
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return mapping.findForward(null);
   }

   public ActionForward deleteScheduler(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String msg = "adssp.admin.policies.scheduler.soon_to_expire_success_deleted";
      String msgStatus = "success";

      try {
         Long scheduleId = Long.parseLong(request.getParameter("scheduleId"));
         Criteria crit = new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "SCHEDULE_ID"), scheduleId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(crit);
      } catch (Exception var9) {
         msg = "adssp.common.text.failure";
         msgStatus = "error";
         var9.printStackTrace();
      }

      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      request.setAttribute("message", rb.getString(msg));
      request.setAttribute("messageType", msgStatus);
      return this.viewSchedulers(mapping, form, request, response);
   }

   private String validateScheduler(HttpServletRequest request, Long loginId) {
      try {
         String scheduleName = request.getParameter("SCHEDULE_NAME");
         Long policyId = Long.parseLong(request.getParameter("POLICIES"));
         Long scheduleId = Long.parseLong(request.getParameter("scheduleId"));
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), scheduleName, 0, false);
         if (scheduleId != 0L) {
            crit = crit.and(new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 1, false));
         }

         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("Schedule", crit);
         if (!obj.isEmpty()) {
            return "adssp.admin.policies.scheduler.soon_to_expire_exists";
         }

         crit = new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "POLICY_ID"), policyId, 0);
         if (scheduleId != 0L) {
            crit = crit.and(new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "SCHEDULE_ID"), scheduleId, 1, false));
         }

         obj = CommonUtil.getPersistence(new boolean[0]).get("SSPEnrollmentLogonScript", crit);
         if (!obj.isEmpty()) {
            return "adssp.common.selected_policy_configured";
         }

         crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         if (!ADMPRoleHandler.isADSSPUser(loginId)) {
            String domainName = DomainHandler.getDomainName(loginId);
            crit = crit.and(new Criteria(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0));
         }

         obj = CommonUtil.getPersistence(new boolean[0]).get("PolicyConfiguration", crit);
         if (obj.isEmpty()) {
            return "adssp.config.quick_enrollment.logon_script.permission_denied";
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return "success";
   }

   private void setDefaultValues(DynaValidatorForm bean, ActionMapping mapping, HttpServletRequest request, Long scheduleId) {
      try {
         String init = request.getParameter("init");
         if (!"true".equalsIgnoreCase(init) && scheduleId != 0L) {
            Criteria crit = new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "SCHEDULE_ID"), new Long(request.getParameter("scheduleId")), 0);
            AgentSchedulerHandler.fillDetailsForEnrollReminder(bean, request, crit);
         } else {
            this.logger.log(Level.INFO, "EnrollmentReminderAction::view::Initialize bean");
            bean.initialize(mapping);
            request.setAttribute("ENROLL_UI_TEXT", "adssp.config.management.agent_scheduler.default_ui_text");
            request.setAttribute("ENFORCE", false);
            bean.set("SCHEDULE_TYPE", "daily");
         }

         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         JSONObject timePeriodValues = ScheduleUtil.getScheduleTimePeriods();
         String[] daysKey = (String[])timePeriodValues.get("days");
         String[] days = new String[daysKey.length];

         for (int i = 0; i < daysKey.length; i++) {
            days[i] = rb.getString(daysKey[i]);
         }

         bean.set("minutes", timePeriodValues.get("minutes"));
         bean.set("minValues", timePeriodValues.get("minValues"));
         bean.set("hourMins", timePeriodValues.get("hourMins"));
         bean.set("hourMinVals", timePeriodValues.get("hourMinVals"));
         bean.set("time", timePeriodValues.get("time"));
         bean.set("timeValues", timePeriodValues.get("timeValues"));
         bean.set("days", days);
         bean.set("dayValues", timePeriodValues.get("dayValues"));
         bean.set("date", timePeriodValues.get("date"));
         bean.set("dateValues", timePeriodValues.get("dateValues"));
         request.setAttribute("AVAIL_POLICIES", PolicyHandler.getPoliciesWithEnrollPermission());
         request.setAttribute("VIEW_SCHEDULER", true);
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }
}
