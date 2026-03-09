package com.adventnet.sym.adsm.common.server.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.SchedulerHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ScheduleReportsHandler {
   public static final String SSP_REPORTS_SCHEDULER = "SSPReportsScheduler";
   public static final Long USER_REP = 1L;
   public static final Long AUDIT_REP = 2L;
   public static final Long ENROLL_REP = 3L;
   public static final Long PWD_EXPIRY_REP = 2L;
   public static final Long ACC_EXPIRY_REP = 4L;
   public static final Long NON_ENROLL_REP = 105L;
   public static final Long ENROLLED_USER_REP = 104L;
   public static String categoryClasses = "{"
      + USER_REP
      + ":\"com.adventnet.sym.adsm.common.server.taskengine.ScheduleUserReps\", "
      + AUDIT_REP
      + ":\"com.adventnet.sym.adsm.common.server.taskengine.ScheduleSSPReps\", "
      + ENROLL_REP
      + ":\"com.adventnet.sym.adsm.common.server.taskengine.ScheduleSSPReps\"}";

   public static Hashtable getSchedulerProps(Long scheduleId, Long loginId) {
      return (Hashtable)getSchedulersProps(scheduleId, loginId).get(0);
   }

   public static ArrayList getSchedulersProps(Long loginId) {
      return getSchedulersProps(null, loginId);
   }

   public static ArrayList getSchedulersProps(Long scheduleId, Long loginId) {
      ArrayList schedulersProps = new ArrayList();

      try {
         Criteria crit = null;
         String[] tableList = new String[]{"SSPReportsScheduler", "AaaLogin"};
         ArrayList tableNames = new ArrayList();
         tableNames.addAll(Arrays.asList(tableList));
         if (ADMPRoleHandler.isDefaultAdmin(loginId)) {
            loginId = null;
         }

         Criteria loginCrit = new Criteria(Column.getColumn("SSPReportsScheduler", "LOGIN_ID"), loginId, 0);
         Criteria schCrit = new Criteria(Column.getColumn("SSPReportsScheduler", "SCHEDULE_ID"), scheduleId, 0);
         if (loginId != null) {
            crit = loginCrit;
         }

         if (scheduleId != null) {
            crit = crit != null ? crit.and(schCrit) : schCrit;
         }

         DataObject obj = CommonUtil.getPersistence().get(tableNames, crit);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("SSPReportsScheduler");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Row row = obj.getRow("AaaLogin", new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), (Long)r.get("LOGIN_ID"), 0));
               Long schId = (Long)r.get("SCHEDULE_ID");
               Hashtable props = new Hashtable();
               props.put("SCHEDULE_ID", schId);
               props.put("CREATED_TIME", (Long)r.get("CREATED_TIME"));
               props.put("MODIFIED_TIME", (Long)r.get("MODIFIED_TIME"));
               props.put("EXCLUDE_DISABLED_USERS", r.get("EXCLUDE_DISABLED_USERS"));
               props.put("EXCLUDE_SMARTCARD_USERS", r.get("EXCLUDE_SMARTCARD_USERS"));
               if (ADMPRoleHandler.isADSSPUser((Long)r.get("LOGIN_ID"))) {
                  props.put("TECHNICIAN_NAME", (String)row.get("NAME") + "(" + (String)row.get("DOMAINNAME") + ")");
               } else {
                  props.put(
                     "TECHNICIAN_NAME",
                     (String)row.get("NAME") + "(" + DomainHandler.getDomainData("DOMAIN_NAME", (String)row.get("DOMAINNAME"), "DOMAIN_DISPLAY_NAME") + ")"
                  );
               }

               SchedulerHandler.getInstance();
               props = SchedulerHandler.getSchedulerProps(schId, props, true);
               schedulersProps.add(props);
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return schedulersProps;
   }

   public static void setSchedulerProps(HttpServletRequest request) {
      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Hashtable scheduleProps = new Hashtable();
         ArrayList reportIds = new ArrayList();
         String nAdmin = request.getParameter("NOTIFY_ADMIN") != null ? "true" : "false";
         String nManager = request.getParameter("NOTIFY_MANAGER") != null ? "true" : "false";
         String catId = request.getParameter("REPORT_CATEGORY");
         String[] repIds = request.getParameter("REPORTS").split(",");

         for (String repId : repIds) {
            reportIds.add(Long.parseLong(repId));
         }

         Long scheduleId = Long.parseLong(request.getParameter("SCHEDULE_ID"));
         Criteria scheduleCrit = new Criteria(Column.getColumn("SSPReportsScheduler", "SCHEDULE_ID"), scheduleId, 0);
         DataObject scheduleObj = CommonUtil.getPersistence().get("SSPReportsScheduler", scheduleCrit);
         if (!scheduleObj.isEmpty()) {
            Row r = scheduleObj.getRow("SSPReportsScheduler");
            loginId = (Long)r.get("LOGIN_ID");
         }

         Long createdTime = Long.parseLong(request.getParameter("CREATED_TIME"));
         SchedulerHandler.getInstance();
         Long taskId = SchedulerHandler.getTaskID(new JSONObject(categoryClasses).optString(catId, null));
         String schType = request.getParameter("SCHEDULE_TYPE");
         Long timeOfDay = Long.parseLong(request.getParameter(schType.equalsIgnoreCase("hourly") ? "HOURLY_TIME_OF_DAY" : "TIME_OF_DAY"));
         Long minOfHour = Long.parseLong(request.getParameter(schType.equalsIgnoreCase("hourly") ? "HOURLY_MINS_OF_HOUR" : "MINS_OF_HOUR"));
         scheduleProps.put("LOGIN_ID", loginId);
         scheduleProps.put("TASK_ID", taskId);
         scheduleProps.put("SCHEDULE_ID", scheduleId);
         scheduleProps.put("CREATED_TIME", scheduleId.equals(0) ? System.currentTimeMillis() : createdTime);
         scheduleProps.put("SCHEDULE_NAME", request.getParameter("SCHEDULE_NAME"));
         scheduleProps.put("DESCRIPTION", request.getParameter("DESCRIPTION"));
         scheduleProps.put("SCHEDULE_TYPE", schType);
         scheduleProps.put("DATE_OF_MONTH", Integer.parseInt(request.getParameter("DATE_OF_MONTH")));
         scheduleProps.put("DAY_OF_WEEK", Integer.parseInt(request.getParameter("DAY_OF_WEEK")));
         scheduleProps.put("TIME_OF_DAY", timeOfDay);
         scheduleProps.put("MINS_OF_HOUR", minOfHour);
         scheduleProps.put("ADMIN_STATUS", Integer.parseInt(request.getParameter("ADMIN_STATUS")));
         scheduleProps.put("NOTIFY_ADMIN", nAdmin);
         scheduleProps.put("NOTIFY_MANAGER", nManager);
         if (nAdmin.equals("true") || nManager.equals("true")) {
            scheduleProps.put("EMAIL_ID", request.getParameter("EMAIL_ID"));
            scheduleProps.put("STORAGE_PATH", request.getParameter("STORAGE_PATH"));
            scheduleProps.put("FILE_FORMAT", request.getParameter("FILE_FORMAT"));
            scheduleProps.put("ATTACHMENT_TYPE", request.getParameter("ATTACHMENT_TYPE"));
            scheduleProps.put("MAIL_SUBJECT", request.getParameter("ADMIN_MAIL_SUBJECT"));
            scheduleProps.put("MAIL_CONTENT", request.getParameter("ADMIN_MAIL_CONTENT"));
            if (request.getParameter("MANAGER_MAIL_SUBJECT") != null && request.getParameter("MANAGER_MAIL_CONTENT") != null) {
               scheduleProps.put("MANAGER_MAIL_SUBJECT", request.getParameter("MANAGER_MAIL_SUBJECT"));
               scheduleProps.put("MANAGER_MAIL_CONTENT", request.getParameter("MANAGER_MAIL_CONTENT"));
               scheduleProps.put("MANAGER_FILE_FORMAT", request.getParameter("MANAGER_FILE_FORMAT"));
               scheduleProps.put("MANAGER_ATTACHMENT_TYPE", request.getParameter("MANAGER_ATTACHMENT_TYPE"));
            }
         }

         scheduleProps.put("MAPPING_REPORTS", reportIds);
         scheduleProps.put("EXCLUDE_DISABLED_USERS", request.getParameter("EXCLUDE_DISABLED_USERS") != null ? "true" : "false");
         scheduleProps.put("EXCLUDE_SMARTCARD_USERS", request.getParameter("EXCLUDE_SMARTCARD_USERS") != null ? "true" : "false");
         Hashtable defTaskProps = new Hashtable();
         defTaskProps.put("REPORT_CATEGORY_ID", catId);
         defTaskProps.put("NOTIFY_ADMIN", nAdmin);
         defTaskProps.put("NOTIFY_MANAGER", nManager);
         defTaskProps.put("TIME_OF_DAY", timeOfDay);
         defTaskProps.put("MINS_OF_HOUR", minOfHour);
         if (reportIds.contains(PWD_EXPIRY_REP)) {
            defTaskProps.put("PWD_EXPIRY_DAYS", request.getParameter("PWD_EXPIRY_DAYS"));
         }

         if (reportIds.contains(ACC_EXPIRY_REP)) {
            defTaskProps.put("ACC_EXPIRY_DAYS", request.getParameter("ACC_EXPIRY_DAYS"));
         }

         if (AUDIT_REP.equals(Long.parseLong(catId))) {
            defTaskProps.put("AUDIT_DAYS", request.getParameter("AUDIT_DAYS"));
         }

         if (reportIds.contains(NON_ENROLL_REP)) {
            defTaskProps.put("SHOW_NOTIFIED", request.getParameter("SHOW_NOTIFIED") != null ? "true" : "false");
         }

         scheduleProps.put("DEFAULT_TASK_PROPS", defTaskProps);
         SchedulerHandler.getInstance();
         Object schId = SchedulerHandler.updateReportScheduler(scheduleProps, request, false);
         addReportsSchedulerTable(scheduleProps, obj, schId);
         CommonUtil.getPersistence().add(obj);
      } catch (Exception var20) {
         var20.printStackTrace();
      }
   }

   public static boolean deleteScheduler(Long scheduleId, Long loginId) {
      boolean isDeleted = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPReportsScheduler", "LOGIN_ID"), loginId, 0);
         crit = crit.and(Column.getColumn("SSPReportsScheduler", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPReportsScheduler", crit);
         if (!obj.isEmpty()) {
            SchedulerHandler.getInstance();
            SchedulerHandler.deleteScheduler(scheduleId);
            isDeleted = true;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return isDeleted;
   }

   public static void addReportsSchedulerTable(Hashtable props, DataObject obj, Object scheduleId) {
      try {
         Row r = new Row("SSPReportsScheduler");
         r.set("SCHEDULE_ID", scheduleId);
         r.set("CREATED_TIME", props.get("CREATED_TIME"));
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         r.set("LOGIN_ID", (Long)props.get("LOGIN_ID"));
         r.set("EXCLUDE_DISABLED_USERS", props.get("EXCLUDE_DISABLED_USERS"));
         r.set("EXCLUDE_SMARTCARD_USERS", props.get("EXCLUDE_SMARTCARD_USERS"));
         obj.addRow(r);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
