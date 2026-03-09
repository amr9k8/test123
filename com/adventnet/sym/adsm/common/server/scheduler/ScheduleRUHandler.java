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

public class ScheduleRUHandler {
   public static final String SSP_RU_SCHEDULER = "SSPRestrictUsersScheduler";
   public static String taskClass = "com.adventnet.sym.adsm.common.server.taskengine.SchedulerRestrictUsers";
   public static final Long INACTIVE_REP = 301L;
   public static final Long DELETED_REP = 304L;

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
         String[] tableList = new String[]{"SSPRestrictUsersScheduler", "AaaLogin"};
         ArrayList tableNames = new ArrayList();
         tableNames.addAll(Arrays.asList(tableList));
         Criteria loginCrit = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "LOGIN_ID"), loginId, 0);
         Criteria schCrit = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "SCHEDULE_ID"), scheduleId, 0);
         if (loginId != null && !ADMPRoleHandler.isDefaultAdmin(loginId)) {
            crit = loginCrit;
         }

         if (scheduleId != null) {
            crit = crit != null ? crit.and(schCrit) : schCrit;
         }

         DataObject obj = CommonUtil.getPersistence().get(tableNames, crit);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("SSPRestrictUsersScheduler");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Row row = obj.getRow("AaaLogin", new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), (Long)r.get("LOGIN_ID"), 0));
               Long schId = (Long)r.get("SCHEDULE_ID");
               Hashtable props = new Hashtable();
               props.put("SCHEDULE_ID", schId);
               props.put("CREATED_TIME", (Long)r.get("CREATED_TIME"));
               props.put("MODIFIED_TIME", (Long)r.get("MODIFIED_TIME"));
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
         String[] repIds = request.getParameterValues("ACCOUNT_TYPE");

         for (String repId : repIds) {
            reportIds.add(Long.parseLong(repId));
         }

         Long scheduleId = Long.parseLong(request.getParameter("SCHEDULE_ID"));
         Criteria scheduleCrit = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "SCHEDULE_ID"), scheduleId, 0);
         DataObject scheduleObj = CommonUtil.getPersistence().get("SSPRestrictUsersScheduler", scheduleCrit);
         Long createdTime = 0L;
         if (!scheduleObj.isEmpty()) {
            Row r = scheduleObj.getRow("SSPRestrictUsersScheduler");
            loginId = (Long)r.get("LOGIN_ID");
            createdTime = (Long)r.get("CREATED_TIME");
         }

         SchedulerHandler.getInstance();
         Long taskId = SchedulerHandler.getTaskID(taskClass);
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
         if (nAdmin.equals("true")) {
            scheduleProps.put("EMAIL_ID", request.getParameter("EMAIL_ID"));
            scheduleProps.put("STORAGE_PATH", request.getParameter("STORAGE_PATH"));
            scheduleProps.put("FILE_FORMAT", request.getParameter("FILE_FORMAT"));
            scheduleProps.put("ATTACHMENT_TYPE", request.getParameter("ATTACHMENT_TYPE"));
            scheduleProps.put("MAIL_SUBJECT", request.getParameter("ADMIN_MAIL_SUBJECT"));
            scheduleProps.put("MAIL_CONTENT", request.getParameter("ADMIN_MAIL_CONTENT"));
         }

         scheduleProps.put("MAPPING_REPORTS", reportIds);
         Hashtable defTaskProps = new Hashtable();
         defTaskProps.put("NOTIFY_ADMIN", nAdmin);
         defTaskProps.put("TIME_OF_DAY", timeOfDay);
         defTaskProps.put("MINS_OF_HOUR", minOfHour);
         if (reportIds.contains(INACTIVE_REP)) {
            defTaskProps.put("INACTIVE_NO_OF_DAYS", request.getParameter("INACTIVE_NO_OF_DAYS"));
         }

         if (reportIds.contains(DELETED_REP)) {
            defTaskProps.put("DELETE_NO_OF_DAYS", request.getParameter("DELETE_NO_OF_DAYS"));
         }

         scheduleProps.put("DEFAULT_TASK_PROPS", defTaskProps);
         SchedulerHandler.getInstance();
         Object schId = SchedulerHandler.updateReportScheduler(scheduleProps, request, false);
         addReportsSchedulerTable(scheduleProps, obj, schId);
         CommonUtil.getPersistence().add(obj);
      } catch (Exception var18) {
         var18.printStackTrace();
      }
   }

   public static boolean deleteScheduler(Long scheduleId, Long loginId) {
      boolean isDeleted = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "LOGIN_ID"), loginId, 0);
         crit = crit.and(Column.getColumn("SSPRestrictUsersScheduler", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPRestrictUsersScheduler", crit);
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
         Row r = new Row("SSPRestrictUsersScheduler");
         r.set("SCHEDULE_ID", scheduleId);
         r.set("CREATED_TIME", props.get("CREATED_TIME"));
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         r.set("LOGIN_ID", (Long)props.get("LOGIN_ID"));
         obj.addRow(r);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
