package com.manageengine.adssp.server.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class RestrictUsersSchedulerHandler {
   private static Logger logger = Logger.getLogger(RestrictUsersSchedulerHandler.class.getName());
   public static final String SSP_RU_SCHEDULER = "SSPRestrictUsersScheduler";
   public static String taskClass = "com.manageengine.adssp.server.taskengine.RestrictUsersTask";
   public static final Long INACTIVE_REP = 301L;
   public static final Long DELETED_REP = 304L;
   public static final String RESTRICT_SCHEDULER_MODULE = "RestrictScheduler";

   public static JSONObject getSchedulerProps(Long scheduleId, Long loginId, boolean fetchObjectMapping) {
      JSONObject scheduleProps = new JSONObject();

      try {
         scheduleProps = (JSONObject & JSONObject)getSchedulersProps(scheduleId, loginId, fetchObjectMapping).get(0);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return scheduleProps;
   }

   public static JSONArray getSchedulersProps(Long loginId, boolean fetchObjectMapping) {
      return getSchedulersProps(null, loginId, fetchObjectMapping);
   }

   public static JSONArray getSchedulersProps(Long scheduleId, Long loginId, boolean fetchObjectMapping) {
      JSONArray schedulersProps = new JSONArray();

      try {
         Criteria crit = null;
         String[] tableList = new String[]{"SSPRestrictUsersScheduler", "AaaLogin"};
         ArrayList tableNames = new ArrayList();
         tableNames.addAll(Arrays.asList(tableList));
         Criteria loginCrit = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "LOGIN_ID"), loginId, 0);
         Criteria schCrit = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "SCHEDULE_ID"), scheduleId, 0);
         if (loginId != null && !ADSSPRoleHandler.isDefaultAdmin(loginId)) {
            crit = loginCrit;
         }

         if (scheduleId != null) {
            crit = crit != null ? crit.and(schCrit) : schCrit;
         }

         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(tableNames, crit);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("SSPRestrictUsersScheduler");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Row row = obj.getRow("AaaLogin", new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), (Long)r.get("LOGIN_ID"), 0));
               Long schId = (Long)r.get("SCHEDULE_ID");
               JSONObject props = new JSONObject();
               props.put("SCHEDULE_ID", schId);
               props.put("CREATED_TIME", (Long)r.get("CREATED_TIME"));
               props.put("MODIFIED_TIME", (Long)r.get("MODIFIED_TIME"));
               if (ADSSPRoleHandler.isADSSPUser((Long)r.get("LOGIN_ID"))) {
                  String domainName = (String)row.get("DOMAINNAME");
                  domainName = !StringUtil.isEmpty(domainName)
                     ? com.manageengine.adssp.server.util.CommonUtil.adSelfServiceUserDomainNameTranslation(domainName)
                     : null;
                  props.put("TECHNICIAN_NAME", (String)row.get("NAME") + "(" + domainName + ")");
               } else {
                  props.put(
                     "TECHNICIAN_NAME",
                     (String)row.get("NAME") + "(" + DomainHandler.getDomainData("DOMAIN_NAME", (String)row.get("DOMAINNAME"), "DOMAIN_DISPLAY_NAME") + ")"
                  );
               }

               SchedulerHandler.getInstance();
               props = SchedulerHandler.getSchedulerProps(schId, props, fetchObjectMapping);
               JSONObject inputParams = props.getJSONObject("inputParams");
               if (!inputParams.has("INACTIVE_NO_OF_DAYS")) {
                  inputParams.put("INACTIVE_NO_OF_DAYS", 7);
               }

               if (!inputParams.has("DELETE_NO_OF_DAYS")) {
                  inputParams.put("DELETE_NO_OF_DAYS", 7);
               }

               if (!inputParams.has("NOTIFY_ADMIN")) {
                  inputParams.put("NOTIFY_ADMIN", "false");
               }

               if (props.has("STORAGE_PATH") && scheduleId != null && loginId != null) {
                  props.put("STORAGE_PATH", FileUtil.maskInstallationDirectory(props.getString("STORAGE_PATH")));
               }

               schedulersProps.put(props);
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return schedulersProps;
   }

   public static void setSchedulerProps(HttpServletRequest request, JSONObject requestObj) throws Exception {
      try {
         Long loginId = requestObj.getLong("LOGIN_ID");
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         JSONObject scheduleProps = new JSONObject();
         JSONArray reportIds = new JSONArray();
         String nAdmin = requestObj.optString("NOTIFY_ADMIN", "false");
         StringTokenizer token = new StringTokenizer(requestObj.optString("ACCOUNT_TYPE", null), ",");

         while (token.hasMoreTokens()) {
            reportIds.put(Long.parseLong((String)token.nextElement()));
         }

         Long scheduleId = Long.parseLong(request.getParameter("SCHEDULE_ID"));
         Criteria scheduleCrit = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "SCHEDULE_ID"), scheduleId, 0);
         DataObject scheduleObj = CommonUtil.getPersistence(new boolean[0]).get("SSPRestrictUsersScheduler", scheduleCrit);
         Long createdTime = 0L;
         if (!scheduleObj.isEmpty()) {
            Row r = scheduleObj.getRow("SSPRestrictUsersScheduler");
            loginId = (Long)r.get("LOGIN_ID");
            createdTime = (Long)r.get("CREATED_TIME");
         }

         Long timeOfDay = requestObj.getLong("TIME_OF_DAY");
         Long minOfHour = requestObj.getLong("MINS_OF_HOUR");
         SchedulerHandler.getInstance();
         Long taskId = SchedulerHandler.getTaskID(taskClass);
         String schType = requestObj.optString("SCHEDULE_TYPE", null);
         scheduleProps.put("LOGIN_ID", loginId);
         scheduleProps.put("TASK_ID", taskId);
         scheduleProps.put("SCHEDULE_ID", scheduleId);
         scheduleProps.put("CREATED_TIME", scheduleId.equals(0) ? System.currentTimeMillis() : createdTime);
         scheduleProps.put("SCHEDULE_NAME", requestObj.optString("SCHEDULE_NAME", null));
         scheduleProps.put("DESCRIPTION", requestObj.optString("DESCRIPTION"));
         scheduleProps.put("SCHEDULE_TYPE", schType);
         scheduleProps.put("DATE_OF_MONTH", requestObj.optInt("DATE_OF_MONTH"));
         scheduleProps.put("DAY_OF_WEEK", requestObj.optInt("DAY_OF_WEEK"));
         scheduleProps.put("DOMAINS", new JSONArray(requestObj.optString("DOMAINS", null)));
         scheduleProps.put("TIME_OF_DAY", timeOfDay);
         scheduleProps.put("MINS_OF_HOUR", minOfHour);
         scheduleProps.put("ADMIN_STATUS", requestObj.optInt("ADMIN_STATUS"));
         scheduleProps.put("NOTIFY_ADMIN", nAdmin);
         if (nAdmin.equals("true")) {
            scheduleProps.put("EMAIL_ID", requestObj.optString("EMAIL_ID"));
            scheduleProps.put("STORAGE_PATH", FileUtil.unmaskInstallationDir(requestObj.optString("STORAGE_PATH")));
            scheduleProps.put("FILE_FORMAT", requestObj.optString("FILE_FORMAT"));
            scheduleProps.put("ATTACHMENT_TYPE", requestObj.optString("ATTACHMENT_TYPE"));
            scheduleProps.put("ADMIN_MAIL_PRIORITY", requestObj.optString("ADMIN_MAIL_PRIORITY"));
            scheduleProps.put("MAIL_SUBJECT", requestObj.optString("ADMIN_MAIL_SUBJECT"));
            scheduleProps.put("MAIL_CONTENT", requestObj.optString("ADMIN_MAIL_CONTENT"));
         }

         scheduleProps.put("MAPPING_REPORTS", reportIds);
         Hashtable defTaskProps = new Hashtable();
         defTaskProps.put("NOTIFY_ADMIN", nAdmin);
         defTaskProps.put("TIME_OF_DAY", timeOfDay);
         defTaskProps.put("MINS_OF_HOUR", minOfHour);
         if (requestObj.has("INACTIVE_NO_OF_DAYS")) {
            defTaskProps.put("INACTIVE_NO_OF_DAYS", requestObj.getInt("INACTIVE_NO_OF_DAYS"));
         }

         if (requestObj.has("DELETE_NO_OF_DAYS")) {
            defTaskProps.put("DELETE_NO_OF_DAYS", requestObj.getInt("DELETE_NO_OF_DAYS"));
         }

         scheduleProps.put("DEFAULT_TASK_PROPS", defTaskProps);
         scheduleProps.put("SCHEDULER_MODULE", "RestrictScheduler");
         SchedulerHandler.getInstance();
         Object schId = SchedulerHandler.updateReportScheduler(request, scheduleProps, false);
         addReportsSchedulerTable(scheduleProps, obj, schId);
         CommonUtil.getPersistence(new boolean[0]).add(obj);
      } catch (Exception var18) {
         var18.printStackTrace();
         throw var18;
      }
   }

   public static boolean deleteScheduler(Long scheduleId, Long loginId) {
      boolean isDeleted = false;

      try {
         String domainName = DomainHandler.getDomainName(loginId);
         Criteria crit = new Criteria(Column.getColumn("SSPRestrictUsersScheduler", "LOGIN_ID"), loginId, 0);
         crit = crit.and(Column.getColumn("SSPRestrictUsersScheduler", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = DBUtil.getDataObject("SSPRestrictUsersScheduler", crit);
         if (obj.isEmpty() && !ADSSPRoleHandler.isDefaultAdmin(loginId)) {
            throw new ADSSPException("adssp.scheduler.common.del_sch_no_privilege");
         }

         if (!SchedulerHandler.deleteScheduler(scheduleId, domainName, DomainHandler.getAllowedDomainList(loginId))) {
            SchedulerHandler.changeScheduleOwner("SSPRestrictUsersScheduler", crit, "LOGIN_ID", TechnicianUtil.getDefaultAdminLoginId());
         }

         isDeleted = true;
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in deleteScheduler ::" + var6.getMessage(), (Throwable)var6);
      }

      return isDeleted;
   }

   public static void addReportsSchedulerTable(JSONObject props, DataObject obj, Object scheduleId) {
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
