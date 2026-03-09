package com.adventnet.sym.adsm.common.server.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.SchedulerHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;

public class ScheduleQAFetcher {
   public static String taskClass = "com.adventnet.sym.adsm.common.server.taskengine.SQAFetcher";

   public static Hashtable getSchedulerDetails(HttpServletRequest request) {
      Hashtable hash = new Hashtable();
      Long verId = Long.parseLong(request.getParameter("VERIFICATION_ID"));
      Long schedulerId = getSchedulerId(verId);
      if (schedulerId != null) {
         SchedulerHandler.fillSQASchedulerDetails(schedulerId, hash);
      } else {
         hash.put("NO_SCHEDULER_FOUND", "true");
         hash.put("ADMIN_STATUS", 4L);
         hash.put("SCHEDULE_TYPE", "daily");
         hash.put("TIME_OF_DAY", 0L);
         hash.put("MINS_OF_HOUR", 0L);
      }

      return hash;
   }

   public static Hashtable setSchedulerDetails(HttpServletRequest request) {
      Hashtable props = new Hashtable();
      Long verId = Long.parseLong(request.getParameter("VERIFICATION_ID"));

      try {
         Hashtable hash = new Hashtable();
         Long schedulerId = getSchedulerId(verId);
         String isEnabled = request.getParameter("IS_ENABLED");
         Long adminStatus = isEnabled.equals("true") ? 3L : 4L;
         hash.put("ADMIN_STATUS", adminStatus);
         hash.put("SCHEDULE_NAME", "SQAFetcher_" + verId);
         hash.put("DESCRIPTION", "Scheduler to fetch Ques and Ans from DB");
         if (schedulerId != null) {
            SchedulerHandler.fillSchedulerProps(hash, request);
            SchedulerHandler.fillDefaultTaskInput(schedulerId, hash);
            Properties taskId = SchedulerHandler.updateScheduler(hash);
         } else {
            Long taskId = SchedulerHandler.getTaskID(taskClass);
            DataObject obj = CommonUtil.getPersistence().constructDataObject();
            SchedulerHandler.fillSchedulerProps(hash, request);
            Object schId = SchedulerHandler.addScheduler(hash, taskId);
            setSchedulerId(verId, schId);
         }

         props.put("status", "sucess");
         props.put("statusMsg", "adssp.configuration.quick_enrollment.sqa_fetcher.update_success");
         props.put("IS_ENABLED", isEnabled);
      } catch (Exception var10) {
         var10.printStackTrace();
         props.put("status", "sucess");
         props.put("statusMsg", "adssp.configuration.quick_enrollment.sqa_fetcher.update_success");
         props.put("IS_ENABLED", getSchedulerDetails(request).get("ADMIN_STATUS").equals(3L) ? "true" : "false");
      }

      return props;
   }

   public static Long getSchedulerId(Long verId) {
      Long scheduleId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSQAVerification", "VERIFICATION_ID"), verId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSQAVerification", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPSQAVerification");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               scheduleId = (Long)r.get("SCHEDULE_ID");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return scheduleId;
   }

   public static void setSchedulerId(Long verId, Object schId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSQAVerification", "VERIFICATION_ID"), verId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSQAVerification", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPSQAVerification");
            r.set("SCHEDULE_ID", schId);
            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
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
         var7.printStackTrace();
      }

      return adminStatus;
   }
}
