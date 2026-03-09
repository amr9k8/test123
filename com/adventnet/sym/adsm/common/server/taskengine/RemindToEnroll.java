package com.adventnet.sym.adsm.common.server.taskengine;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.scheduler.SchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.EnrollmentReminderUtil;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.adssp.server.mfa.MFAConstants.MFAAccessModule;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RemindToEnroll implements Task {
   private static Logger out = Logger.getLogger(RemindToEnroll.class.getName());
   private static final int[] MODULE_IDS = new int[]{
      MFAAccessModule.PRODUCT_LOGIN_MODULE_ID,
      MFAAccessModule.SSO_LOGIN_MODULE_ID,
      MFAAccessModule.MACHINE_LOGIN_MODULE_ID,
      MFAAccessModule.VPN_LOGIN_MODULE_ID,
      MFAAccessModule.OWA_LOGIN_MODULE_ID,
      MFAAccessModule.OFFLINE_LOGIN_MODULE_ID
   };

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         out.log(Level.INFO, "RemindToEnroll called");
         Long scheduleId = taskContext.getScheduleID();
         Long agentAuditId = GinaUtil.addToAgentAuditActions(new Long(-1L), "SCHED_REM_ENROLL");
         getUsersAndSetScript(scheduleId, agentAuditId, true, true);
         Row auditRow = taskContext.getAuditRow();
         Long scheduleAuditId = (Long)auditRow.get("AUDIT_ID");
         AgentSchedulerUtil.mapAgentAuditAction(new Long(-1L), scheduleAuditId, agentAuditId);
         out.log(Level.INFO, "RemindToEnroll Finished");
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public void stopTask() throws TaskExecutionException {
   }

   public static void getUsersAndSetScript(Long schedOrPolicyId, Long agentAuditId, Boolean isSetPath, Boolean isScheudleId) {
      DataSet dataSet = null;
      Connection connection = null;
      new Long(-1L);

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("PolicyCriteria"));
         Criteria finalCrit = null;
         if (isScheudleId) {
            Join polCritJoin = new Join("PolicyCriteria", "SSPEnrollmentLogonScript", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
            Join polConfigJoin = new Join("PolicyCriteria", "PolicyConfiguration", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
            query.addJoin(polConfigJoin);
            query.addJoin(polCritJoin);
            query.addJoin(new Join("PolicyConfiguration", "SSPMFASettings", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1));
            finalCrit = new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "SCHEDULE_ID"), schedOrPolicyId, 0);
            Criteria criteria = new Criteria(Column.getColumn("PolicyConfiguration", "RESET_PASSWORD"), true, 0);
            criteria = criteria.or(new Criteria(Column.getColumn("PolicyConfiguration", "UNLOCK_ACCOUNT"), true, 0));
            Criteria moduleCriteria = new Criteria(Column.getColumn("SSPMFASettings", "MODULE_ID"), MODULE_IDS, 8);
            criteria = criteria.or(new Criteria(Column.getColumn("SSPMFASettings", "IS_ENABLED"), true, 0).and(moduleCriteria));
            finalCrit = finalCrit.and(criteria);
         } else {
            finalCrit = new Criteria(Column.getColumn("PolicyCriteria", "POLICY_ID"), schedOrPolicyId, 0);
         }

         Join domainGuidJoin = new Join("PolicyCriteria", "ADSMDomainGeneralDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         Join ouGuidJoin = new Join("PolicyCriteria", "ADSMOUDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         query.addJoin(domainGuidJoin);
         query.addJoin(ouGuidJoin);
         query.setCriteria(finalCrit);
         query.addSelectColumn(Column.getColumn(null, "*"));
         RelationalAPI rApi = RelationalAPI.getInstance();
         connection = rApi.getConnection();
         dataSet = rApi.executeQuery(query, connection);
         Hashtable ouTable = new Hashtable();
         int count = 0;

         while (dataSet.next()) {
            count++;
            String domainName = (String)dataSet.getValue("DOMAIN_NAME");
            Long policyId = (Long)dataSet.getValue("POLICY_ID");
            Hashtable policyMap = (Hashtable)ouTable.get(domainName);
            Hashtable objectMaps = new Hashtable();
            if (policyMap == null || policyMap.get(policyId) == null) {
               if (policyMap == null) {
                  policyMap = new Hashtable();
               }

               objectMaps.put("OU", new ArrayList());
               objectMaps.put("GROUP", new ArrayList());
               policyMap.put(policyId, objectMaps);
            }

            objectMaps = (Hashtable)policyMap.get(policyId);
            ArrayList ouList = (ArrayList)objectMaps.get("OU");
            ArrayList groupList = (ArrayList)objectMaps.get("GROUP");
            if ("OU".equalsIgnoreCase((String)dataSet.getValue("OBJECT_CLASS"))) {
               ouList.add((String)dataSet.getValue("DISTINGUISHED_NAME"));
               objectMaps.put("OU", ouList);
            } else {
               groupList.add((String)dataSet.getValue("DISTINGUISHED_NAME"));
               objectMaps.put("GROUP", groupList);
            }

            policyMap.put(policyId, objectMaps);
            ouTable.put(domainName, policyMap);
         }

         if (count == 0 && isScheudleId && isSetPath) {
            out.log(Level.INFO, "Disabling Enrollment Reminder Scheduler as it is not Enrollment Enabled Policy");
            disableScheduler(schedOrPolicyId.toString());
         }

         Enumeration e = ouTable.keys();

         while (e.hasMoreElements()) {
            String keyName = (String)e.nextElement();
            Hashtable policyMapx = (Hashtable)ouTable.get(keyName);
            EnrollmentReminderUtil.addScriptPath(keyName, policyMapx, agentAuditId);
         }
      } catch (Exception var32) {
         var32.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (Exception var31) {
            var31.printStackTrace();
         }

         try {
            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var30) {
            var30.printStackTrace();
         }
      }
   }

   public static void disableScheduler(String scheduleId) {
      try {
         Criteria c = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Task_Input", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("Task_Input");
            r.set("ADMIN_STATUS", SchedulerUtil.ADMIN_STATUS_DISABLE);
            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
            out.log(Level.INFO, "Scheduler Disabled for " + scheduleId);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }
}
