package com.manageengine.adssp.server.configuration.autoenrollment.csv;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.scheduler.SchedulerUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class CSVEnrollmentSchedulerHandler {
   public static final String SSP_ENROLLMENT_SCHEDULER = "SSPAutoEnrollmentScheduler";
   public static final String TASK_CLASS = "com.adventnet.sym.adsm.common.server.taskengine.AutoEnrollment";

   public static JSONObject getSchedulerProps(Long scheduleId, Long loginId) {
      return getSchedulersProps(scheduleId, loginId).optJSONObject(0);
   }

   public static JSONArray getSchedulersProps(Long loginId) {
      return getSchedulersProps(null, loginId);
   }

   public static JSONArray getSchedulersProps(Long scheduleId, Long loginId) {
      JSONArray schedulersProps = new JSONArray();

      try {
         Criteria crit = null;
         ArrayList tableNames = new ArrayList();
         tableNames.add("SSPAutoEnrollmentScheduler");
         tableNames.add("AaaLogin");
         if (loginId != null && !ADSSPRoleHandler.isDefaultAdmin(loginId)) {
            crit = new Criteria(Column.getColumn("SSPAutoEnrollmentScheduler", "LOGIN_ID"), loginId, 0);
         }

         if (scheduleId != null) {
            Criteria schCrit = new Criteria(Column.getColumn("SSPAutoEnrollmentScheduler", "SCHEDULE_ID"), scheduleId, 0);
            crit = crit != null ? crit.and(schCrit) : schCrit;
         }

         DataObject obj = CommonUtil.getPersistence().get(tableNames, crit);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("SSPAutoEnrollmentScheduler");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Long schId = (Long)r.get("SCHEDULE_ID");
               Row row = obj.getRow("AaaLogin", new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), r.get("LOGIN_ID"), 0));
               JSONObject scheduleProps = new JSONObject();
               scheduleProps.put("SCHEDULE_ID", schId);
               scheduleProps.put("CREATED_TIME", r.get("CREATED_TIME"));
               scheduleProps.put("MODIFIED_TIME", r.get("MODIFIED_TIME"));
               scheduleProps.put("LOGIN_ID", r.get("LOGIN_ID"));
               scheduleProps.put("FILE_PATH", r.get("FILE_PATH"));
               scheduleProps.put("IMPORT_COLUMNS", r.get("IMPORT_COLUMNS"));
               scheduleProps.put("OVERWRITE", r.get("OVERWRITE"));
               scheduleProps.put("QUESTION_ID", r.get("QUESTION_ID"));
               scheduleProps.put("FILE_ENCODING", r.get("FILE_ENCODING"));
               if (ADSSPRoleHandler.isADSSPUser((Long)r.get("LOGIN_ID"))) {
                  String domainName = (String)row.get("DOMAINNAME");
                  domainName = !StringUtil.isEmpty(domainName) ? CommonUtil.adSelfServiceUserDomainNameTranslation(domainName) : null;
                  scheduleProps.put("TECHNICIAN_NAME", row.get("NAME") + " (" + domainName + ")");
               } else {
                  scheduleProps.put(
                     "TECHNICIAN_NAME", row.get("NAME") + " (" + DomainUtil.getDomainData((String)row.get("DOMAINNAME"), "DOMAIN_DISPLAY_NAME") + ")"
                  );
               }

               SchedulerHandler.getInstance();
               scheduleProps = SchedulerHandler.getSchedulerProps(schId, scheduleProps, true);
               schedulersProps.put(scheduleProps);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return schedulersProps;
   }

   public static ArrayList<String> getScheduleIds(JSONArray policyArray) throws Exception {
      ArrayList<String> policyIdsList = new ArrayList<>();
      ArrayList<String> scheduleIdList = new ArrayList<>();

      for (int i = 0; i < policyArray.length(); i++) {
         policyIdsList.add(policyArray.optString(i));
      }

      Criteria c = new Criteria(Column.getColumn("SSPSchedulerPolicyMapping", "POLICY_ID"), policyIdsList.toArray(), 8, false);
      DataObject obj = CommonUtil.getPersistence().get("SSPSchedulerPolicyMapping", c);
      if (!obj.isEmpty()) {
         Iterator it = obj.getRows("SSPSchedulerPolicyMapping");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            scheduleIdList.add(r.get("SCHEDULE_ID").toString());
         }
      }

      return scheduleIdList;
   }

   public static void deleteScheduler(Long scheduleId, Long loginId) throws Exception {
      Criteria crit = new Criteria(Column.getColumn("SSPAutoEnrollmentScheduler", "LOGIN_ID"), loginId, 0);
      crit = crit.and(Column.getColumn("SSPAutoEnrollmentScheduler", "SCHEDULE_ID"), scheduleId, 0);
      DataObject obj = CommonUtil.getPersistence().get("SSPAutoEnrollmentScheduler", crit);
      if (!obj.isEmpty()) {
         SchedulerHandler.getInstance();
         SchedulerHandler.deleteScheduler(scheduleId);
      } else {
         throw new ADSSPException("adssp.scheduler.common.del_sch_no_privilege");
      }
   }

   public static void deleteScheduler(String domainName) throws Exception {
      deleteScheduler(PolicyHandler.getDomainPolicyIDs(domainName));
   }

   public static void deleteScheduler(JSONArray policyArray) throws Exception {
      try {
         ArrayList<String> scheduleIdList = getScheduleIds(policyArray);
         Long loginId = AuthUtil.getUserCredential().getLoginId();

         for (int i = 0; i < scheduleIdList.size(); i++) {
            deleteScheduler(Long.valueOf(scheduleIdList.get(i)), loginId);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void setSchedulerProps(JSONObject requestObject) throws Exception {
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      Long scheduleId = requestObject.optLong("SCHEDULE_ID");
      Long createdTime = System.currentTimeMillis();
      SchedulerHandler.getInstance();
      Long taskId = SchedulerHandler.getTaskID("com.adventnet.sym.adsm.common.server.taskengine.AutoEnrollment");
      if (!scheduleId.equals(0L)) {
         Criteria scheduleCrit = new Criteria(Column.getColumn("SSPAutoEnrollmentScheduler", "SCHEDULE_ID"), scheduleId, 0);
         DataObject scheduleObj = CommonUtil.getPersistenceLite().get("SSPAutoEnrollmentScheduler", scheduleCrit);
         if (!scheduleObj.isEmpty()) {
            Row r = scheduleObj.getRow("SSPAutoEnrollmentScheduler");
            loginId = (Long)r.get("LOGIN_ID");
            createdTime = (Long)r.get("CREATED_TIME");
         }
      }

      String schType = requestObject.optString("SCHEDULE_TYPE");
      Long timeOfDay = requestObject.optLong("TIME_OF_DAY");
      Long minOfHour = requestObject.optLong("MINS_OF_HOUR");
      List<Long> policyIds = new ArrayList<>();
      if (requestObject.has("POLICY_ID")) {
         policyIds.add(requestObject.optLong("POLICY_ID"));
      }

      JSONObject scheduleProps = new JSONObject();
      scheduleProps.put("LOGIN_ID", loginId);
      scheduleProps.put("TASK_ID", taskId);
      scheduleProps.put("SCHEDULE_ID", scheduleId);
      scheduleProps.put("CREATED_TIME", createdTime);
      scheduleProps.put("SCHEDULE_NAME", requestObject.optString("SCHEDULE_NAME", null));
      scheduleProps.put("DESCRIPTION", requestObject.optString("DESCRIPTION"));
      scheduleProps.put("SCHEDULE_TYPE", schType);
      scheduleProps.put("DATE_OF_MONTH", requestObject.optInt("DATE_OF_MONTH", 1));
      scheduleProps.put("DAY_OF_WEEK", requestObject.optInt("DAY_OF_WEEK", 1));
      scheduleProps.put("TIME_OF_DAY", timeOfDay);
      scheduleProps.put("MINS_OF_HOUR", minOfHour);
      scheduleProps.put("ADMIN_STATUS", SchedulerUtil.ADMIN_STATUS_ENABLE);
      scheduleProps.put("FILE_PATH", requestObject.optString("FILE_PATH", null));
      scheduleProps.put("IMPORT_COLUMNS", requestObject.optString("IMPORT_COLUMNS", null));
      scheduleProps.put("OVERWRITE", requestObject.optBoolean("IS_OVERWRITE") ? 1 : 0);
      scheduleProps.put("QUESTION_ID", requestObject.optString("QUESTION_ID", "1"));
      scheduleProps.put("MAPPING_POLICIES", policyIds);
      scheduleProps.put("FILE_ENCODING", requestObject.optString("FILE_ENCODING", StandardCharsets.UTF_8.toString()));
      JSONObject defTaskProps = new JSONObject();
      defTaskProps.put("TIME_OF_DAY", timeOfDay);
      defTaskProps.put("MINS_OF_HOUR", minOfHour);
      scheduleProps.put("DEFAULT_TASK_PROPS", defTaskProps);
      SchedulerHandler.getInstance();
      Object schId = SchedulerHandler.updateReportScheduler(null, scheduleProps, false);
      DataObject obj = CommonUtil.getPersistence().constructDataObject();
      addReportsSchedulerTable(scheduleProps, obj, schId);
      CommonUtil.getPersistence().add(obj);
   }

   public static void addReportsSchedulerTable(JSONObject props, DataObject obj, Object scheduleId) {
      try {
         Row r = new Row("SSPAutoEnrollmentScheduler");
         r.set("SCHEDULE_ID", scheduleId);
         r.set("CREATED_TIME", props.get("CREATED_TIME"));
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         r.set("LOGIN_ID", props.get("LOGIN_ID"));
         r.set("FILE_PATH", props.get("FILE_PATH"));
         r.set("IMPORT_COLUMNS", props.get("IMPORT_COLUMNS"));
         r.set("OVERWRITE", props.get("OVERWRITE"));
         r.set("QUESTION_ID", props.get("QUESTION_ID"));
         r.set("FILE_ENCODING", props.get("FILE_ENCODING"));
         obj.addRow(r);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
