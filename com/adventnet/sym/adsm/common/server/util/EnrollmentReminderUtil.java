package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.reports.enrollment.EnrollHandler;
import com.adventnet.taskengine.Scheduler;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;

public class EnrollmentReminderUtil {
   private static Logger logger = Logger.getLogger(EnrollmentReminderUtil.class.toString());

   public static String setOUsForPolicy(Long policyId, ArrayList<String> ouList) {
      String domainName = null;
      Criteria crit = new Criteria(Column.getColumn("PolicyCriteria", "POLICY_ID"), policyId, 0);

      try {
         DataObject dataObj = CommonUtil.getPersistence().get("PolicyCriteria", crit);
         if (!dataObj.isEmpty()) {
            Iterator iter = dataObj.getRows("PolicyCriteria");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               ouList.add((String)row.get("DISTINGUISHED_NAME"));
               if (domainName == null) {
                  domainName = (String)row.get("DOMAIN_NAME");
               }
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return domainName;
   }

   public static void updateCalendarTable(Long schedId) {
      try {
         logger.log(Level.INFO, "updateCalendarTable method invoked");
         Criteria criteria = new Criteria(Column.getColumn("Calendar", "SCHEDULE_ID"), schedId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("Calendar", criteria);
         if (!dataObject.isEmpty()) {
            Row calendarRow = dataObject.getRow("Calendar");
            Calendar currentTime = Calendar.getInstance();
            Long tempScheduleTime = new Long(currentTime.get(11) * 60 * 60 + currentTime.get(12) * 60 + currentTime.get(13) + 5);
            logger.log(Level.INFO, "Current Time :: " + currentTime + " and tempScheduleTime :: " + tempScheduleTime + " :: MONTH : " + currentTime.get(2));
            calendarRow.set("DATE_OF_MONTH", currentTime.get(5));
            calendarRow.set("MONTH_OF_YEAR", currentTime.get(2));
            calendarRow.set("YEAR_OF_DECADE", currentTime.get(1));
            calendarRow.set("REPEAT_FREQUENCY", "None");
            calendarRow.set("DAY_OF_WEEK", -1);
            calendarRow.set("SKIP_FREQUENCY", 0);
            calendarRow.set("UNIT_OF_TIME", "Seconds");
            calendarRow.set("TIME_OF_DAY", tempScheduleTime);
            calendarRow.set("TZ", TimeZone.getDefault().getID());
            dataObject.updateRow(calendarRow);
            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      logger.log(Level.INFO, "updateCalendarTable method Ends");
   }

   public static ArrayList getPolicyWithEnrollRem() {
      ArrayList policies = new ArrayList();

      try {
         SelectQuery selQuery = new SelectQueryImpl(new Table("SSPEnrollmentLogonScript"));
         Join scheduleJoin = new Join("SSPEnrollmentLogonScript", "Schedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         Join taskIDJoin = new Join("Schedule", "Scheduled_Task", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         selQuery.addJoin(scheduleJoin);
         selQuery.addJoin(taskIDJoin);
         selQuery.addSelectColumn(new Column(null, "*"));
         RelationalAPI relApi = RelationalAPI.getInstance();
         Criteria crit = new Criteria(Column.getColumn("Scheduled_Task", "ADMIN_STATUS"), 3, 0);
         selQuery.setCriteria(crit);
         DataObject dObj = CommonUtil.getPersistence().get(selQuery);
         Iterator it = dObj.get("SSPEnrollmentLogonScript", "POLICY_ID");

         while (it.hasNext()) {
            policies.add((Long)it.next());
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return policies;
   }

   public static void addUsersSIDInDO(List<Long> policyIds, String domainName, DataObject inputDO, Object instanceId) {
      logger.log(Level.INFO, "addUsersSIDInDO method invoked");
      Connection conn = null;
      DataSet dataSet = null;
      String[] selectColumns = new String[]{"SID_STRING", "OBJECT_GUID", "DN_STRING", "PRIMARY_GROUP_ID"};

      try {
         conn = RelationalAPI.getInstance().getConnection();
         dataSet = EnrollHandler.getDSForNonEnrolled(conn, domainName, null, true, selectColumns);

         while (dataSet.next()) {
            ArrayList groupsDN = GroupUtil.getAllGroupsOfUser(domainName, dataSet.getString("OBJECT_GUID"), dataSet.getString("PRIMARY_GROUP_ID"));
            Hashtable hash = PolicyHandler.checkUserPermission(domainName, dataSet.getString("DN_STRING").toLowerCase(), groupsDN);
            if ((Boolean)hash.get("status") && policyIds.contains((Long)hash.get("policyId"))) {
               Row defInputRow = new Row("Default_Task_Input");
               defInputRow.set("INSTANCE_ID", instanceId);
               defInputRow.set("VARIABLE_NAME", dataSet.getValue("SID_STRING"));
               defInputRow.set("VARIABLE_VALUE", domainName);

               try {
                  inputDO.addRow(defInputRow);
               } catch (Exception var15) {
                  logger.log(Level.FINE, "User has already added for this scheduler");
                  var15.printStackTrace();
               }
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      } finally {
         DBUtil.closeQuietly(conn, dataSet);
      }

      logger.log(Level.INFO, "addUsersSIDInDO method ends");
   }

   public static synchronized void callScheduleTask(DataObject inputDO, Long scheduleId) {
      try {
         updateCalendarTable(scheduleId);
         Scheduler scheduler = (Scheduler)BeanUtil.lookup("Scheduler");
         scheduler.scheduleTask("adssp.admin.customization.remove_script_path", "adssp.xml.taskflow.remove_script_path", inputDO);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void addScriptPath(String domainName, Hashtable policyMap, Long agentAuditId) {
      DataSet dataSet = null;
      Connection conn = null;
      String[] selectColumns = new String[]{"SID_STRING", "OBJECT_GUID", "DN_STRING", "PRIMARY_GROUP_ID"};

      try {
         conn = RelationalAPI.getInstance().getConnection();
         dataSet = EnrollHandler.getDSForNonEnrolled(conn, domainName, null, true, selectColumns);

         while (dataSet.next()) {
            ArrayList groupsDN = GroupUtil.getAllGroupsOfUser(domainName, dataSet.getString("OBJECT_GUID"), dataSet.getString("PRIMARY_GROUP_ID"));
            Hashtable hash = PolicyHandler.checkUserPermission(domainName, dataSet.getString("DN_STRING").toLowerCase(), groupsDN);
            Enumeration e = policyMap.keys();

            while (e.hasMoreElements()) {
               Long policyId = (Long)e.nextElement();
               if ((Boolean)hash.get("status") && ((Long)hash.get("policyId")).equals(policyId)) {
                  String updateStatus = ADHandler.setScriptPath(domainName, dataSet.getString("SID_STRING"), "ADSelfService_Enroll.hta");
                  logger.log(Level.INFO, "Set script path for " + dataSet.getString("DN_STRING") + " Status : " + updateStatus);
                  AgentSchedulerUtil.addToAuditActionResult(dataSet.getString("OBJECT_GUID"), agentAuditId, updateStatus);
               }
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      } finally {
         DBUtil.closeQuietly(conn, dataSet);
      }
   }
}
