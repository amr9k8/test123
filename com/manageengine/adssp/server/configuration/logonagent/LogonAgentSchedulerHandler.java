package com.manageengine.adssp.server.configuration.logonagent;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerUtil;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogonAgentSchedulerHandler {
   public static Logger logger = Logger.getLogger(LogonAgentInstallationHandler.class.getName());
   public static final String GINA_INSTALL_SCHEDULE = "adssp.configuration.admin_tools.gina_install_scheduler_title";
   public static final String GINA_CUSTOM_SCHEDULE = "adssp.configuration.admin_tools.gina_custom_scheduler_title";
   public static final String LOGON_AGENT_CONFIG_TABLE = "SSPASConfiguration";
   public static final String LOGON_AGENT_OU_GROUP_CONFIG_TABLE = "SSPASDomainOUs";
   private static final String AGENT_TABLE = new String("AgentComputerDetails");
   public static final String CUSTOM_GINA_TASK_NAME = "adssp.xml.taskflow.gina_cusotmization";
   public static final String GINA_INSTALL_SCHEDULE_TASK_NAME = "adssp.xml.taskflow.gina_installation";

   public static void populateLogonAgentSchedulers(String domainName) {
      String[] schedulerNames = new String[]{
         "adssp.configuration.admin_tools.gina_install_scheduler_title", "adssp.configuration.admin_tools.gina_custom_scheduler_title"
      };
      String[] schedulerDesc = new String[]{
         "adssp.configuration.admin_tools.gina_install_scheduler_desc_with_vpn", "adssp.configuration.admin_tools.gina_custom_scheduler_desc_with_vpn"
      };
      String[] taskNames = new String[]{"adssp.xml.taskflow.gina_installation", "adssp.xml.taskflow.gina_cusotmization"};
      Long[] timeOfDay = new Long[]{4L, 8L};

      try {
         SchedulerHandler.populateASCustomValues();
         logger.log(Level.INFO, "Populating LogonAgent Schedulers for the domain " + domainName + " ...");

         for (int i = 0; i < schedulerNames.length; i++) {
            JSONObject scheduleProps = new JSONObject();
            scheduleProps.put("SCHEDULE_NAME", schedulerNames[i] + "_" + domainName);
            scheduleProps.put("DESCRIPTION", schedulerDesc[i]);
            scheduleProps.put("SCHEDULE_TYPE", "Daily");
            scheduleProps.put("TIME_OF_DAY", timeOfDay[i]);
            scheduleProps.put("MINS_OF_HOUR", 0L);
            scheduleProps.put("ADMIN_STATUS", new Integer(4));
            Long taskId = SchedulerHandler.getTaskIDByName(taskNames[i]);
            Object scheduleId = SchedulerHandler.createDomainSchedule(domainName, taskId, scheduleProps, "SSPASConfiguration");
            if (schedulerNames[i].equalsIgnoreCase("adssp.configuration.admin_tools.gina_install_scheduler_title")) {
               Long logonAgentScheduleId = (Long)DBUtil.getColumnValue(
                  "Schedule", "SCHEDULE_ID", new Criteria(new Column("Schedule", "SCHEDULE_NAME"), schedulerNames[i] + "_" + domainName, 0)
               );
               populateMailNotificationDetails(logonAgentScheduleId);
            }

            logger.log(
               Level.INFO,
               "LogonAgent Scheduler configured for the AgentTask "
                  + taskNames[i]
                  + " with scheduleId "
                  + scheduleId.toString()
                  + " under the domain : "
                  + domainName
            );
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static void populateMailNotificationDetails(Object scheduleId) {
      try {
         JSONObject agentScheduleNotificationObj = new JSONObject();
         agentScheduleNotificationObj.put("MAIL_SUBJECT", "adssp.configuration.admin_tools.logonagent.scheduler.sch_mail_settings_sub");
         agentScheduleNotificationObj.put("MAIL_CONTENT", "adssp.configuration.admin_tools.logonagent.scheduler.sch_mail_settings_msg_html");
         agentScheduleNotificationObj.put("ADMIN_MAIL_PRIORITY", "Medium");
         agentScheduleNotificationObj.put("FILE_FORMAT", "HTML");
         agentScheduleNotificationObj.put("ATTACHMENT_TYPE", "FILE");
         agentScheduleNotificationObj.put("STORAGE_PATH", FileUtil.getFolderPath("audit-data"));
         JSONObject mailSettings = MailHandler.getMailSettings();
         if (mailSettings.has("ADMIN_MAIL_ID")) {
            agentScheduleNotificationObj.put("EMAIL_ID", (String)mailSettings.get("ADMIN_MAIL_ID"));
         }

         DataObject dObj = DBUtil.getPersistence().constructDataObject();
         SchedulerHandler.setSchedulerNotification(agentScheduleNotificationObj, dObj, scheduleId);
         logger.log(Level.INFO, "Adding the Default mail notification details, to the table SSPSchedulerNotification");
         JSONObject defaultTaskProps = new JSONObject();
         defaultTaskProps.put("NOTIFY_ADMIN", false);
         defaultTaskProps.put("INSTANCE_ID", SchedulerHandler.getInstanceId((Long)scheduleId));
         SchedulerHandler.setDefaultTaskInput(defaultTaskProps, dObj);
         DBUtil.getPersistence().add(dObj);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in populateMailNotificationDetails method :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static void deleteLogonAgentSchedulers(String domainName) {
      String tableName = new String("SSPASConfiguration");

      try {
         logger.log(Level.INFO, "Deleting LogonAgent Schedulers for the domain " + domainName + " ...");
         Criteria crit = new Criteria(new Column(tableName, "DOMAIN_NAME"), domainName, 0);
         DataObject dataObject = DBUtil.getPersistence().get(tableName, crit);
         if (!dataObject.isEmpty()) {
            Iterator<Row> rowIt = dataObject.getRows(tableName);

            while (rowIt.hasNext()) {
               Row row = rowIt.next();
               Long agentId = (Long)row.get("AGENT_ID");
               Long scheduleId = (Long)row.get("SCHEDULE_ID");
               clearLogonAgentSchedulerConfig(agentId, domainName);
               SchedulerHandler.deleteScheduler(scheduleId);
            }

            DBUtil.getPersistence().delete(crit);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void clearLogonAgentSchedulerConfig(Long agentId, String domainName) {
      try {
         Criteria crit = new Criteria(new Column("SSPASDomainOUs", "AGENT_ID"), agentId, 0);
         crit = crit.and(new Criteria(new Column("SSPASDomainOUs", "DOMAIN_NAME"), domainName, 0));
         DBUtil.getPersistence().delete(crit);
         logger.log(Level.INFO, "All OUs configured for LogonAgentID " + agentId + " under the domain : " + domainName + "has been deleted");
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static JSONArray getLogonAgentSchedulers(HttpServletRequest request, String domainName) {
      JSONArray logonAgentSchedArr = new JSONArray();

      try {
         Criteria logonASConfigCrit = new Criteria(Column.getColumn("SSPASConfiguration", "DOMAIN_NAME"), domainName, 0);
         DataObject logonASConfigDataObj = DBUtil.getPersistenceLite().get("SSPASConfiguration", logonASConfigCrit);
         if (!logonASConfigDataObj.isEmpty()) {
            Iterator it = logonASConfigDataObj.getRows("SSPASConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long scheduleId = (Long)r.get("SCHEDULE_ID");
               JSONObject logonAgentSchedProps = new JSONObject();
               SchedulerHandler.fillSchedulerDetails(scheduleId, logonAgentSchedProps);
               logonAgentSchedProps.put("SCHEDULE_ID", scheduleId);
               logonAgentSchedProps.put("DOMAIN_NAME", domainName);
               logonAgentSchedProps.put("TECHNICIAN_NAME", r.get("TECHNICIAN_NAME"));
               logonAgentSchedProps.put("SCHEDULE_FREQUENCY", SchedulerUtil.getScheduledTimeFormat(request, logonAgentSchedProps));
               logonAgentSchedProps.put(
                  "IS_ENABLED",
                  logonAgentSchedProps.optInt("ADMIN_STATUS") == com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil.ADMIN_STATUS_ENABLE
               );
               logonAgentSchedProps.put(
                  "SCHEDULE_DISPLAY_NAME",
                  logonAgentSchedProps.optString("SCHEDULE_NAME").indexOf("adssp.configuration.admin_tools.gina_install_scheduler_title") == 0
                     ? "adssp.configuration.admin_tools.gina_install_scheduler_title"
                     : "adssp.configuration.admin_tools.gina_custom_scheduler_title"
               );
               logonAgentSchedArr.put(logonAgentSchedProps);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return logonAgentSchedArr;
   }

   public static boolean isAuthorizedForLogonAgentScheduler(Long scheduleId, JSONArray criteriaDetails) {
      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("SSPASConfiguration"));
         selectQuery.addSelectColumn(Column.getColumn("SSPASConfiguration", "DOMAIN_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("SSPASConfiguration", "AGENT_ID"));
         Join join = new Join("SSPASConfiguration", "Schedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         selectQuery.addJoin(join);
         Criteria criteria = new Criteria(Column.getColumn("SSPASConfiguration", "SCHEDULE_ID"), scheduleId, 0);

         for (int i = 0; i < criteriaDetails.length(); i++) {
            JSONObject criteriaDetail = criteriaDetails.getJSONObject(i);
            criteria = criteria.and(
               new Criteria(Column.getColumn(criteriaDetail.getString("TABLE_NAME"), criteriaDetail.getString("COLUMN_NAME")), criteriaDetail.get("VALUE"), 0)
            );
         }

         selectQuery.setCriteria(criteria);
         DataObject logonASConfigDataObj = DBUtil.getPersistenceLite().get(selectQuery);
         if (!logonASConfigDataObj.isEmpty()) {
            Row logonASConfigRow = logonASConfigDataObj.getFirstRow("SSPASConfiguration");
            String domainName = (String)logonASConfigRow.get("DOMAIN_NAME");
            if (PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
               return true;
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in the isAuthorizedForLogonAgentScheduler ::" + var8.getMessage(), (Throwable)var8);
      }

      return false;
   }

   public static JSONObject getLogonAgentSchedulerDetails(Long scheduleId) throws Exception {
      JSONObject logonAgentSchedProps = new JSONObject();
      Criteria logonASConfigCrit = new Criteria(Column.getColumn("SSPASConfiguration", "SCHEDULE_ID"), scheduleId, 0);
      DataObject logonASConfigDataObj = DBUtil.getPersistenceLite().get("SSPASConfiguration", logonASConfigCrit);
      if (logonASConfigDataObj.isEmpty()) {
         logger.log(Level.SEVERE, "LogonAgentSchedulerHandler:: getLogonAgentSchedulerDetails : schedule id is invalid");
         throw new ADSSPException("adssp.login.permission_denied_contact_admin");
      } else {
         Row logonASConfigRow = logonASConfigDataObj.getFirstRow("SSPASConfiguration");
         String domainName = (String)logonASConfigRow.get("DOMAIN_NAME");
         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            logger.log(Level.SEVERE, "LogonAgentSchedulerHandler:: getLogonAgentSchedulerDetails : Uunauthorized domain");
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         } else {
            Long agentId = (Long)logonASConfigRow.get("AGENT_ID");
            SchedulerHandler.fillSchedulerDetails(scheduleId, logonAgentSchedProps);
            boolean isInstallScheduler = logonAgentSchedProps.optString("SCHEDULE_NAME")
                  .indexOf("adssp.configuration.admin_tools.gina_install_scheduler_title")
               == 0;
            logonAgentSchedProps.put("SCHEDULE_ID", scheduleId);
            logonAgentSchedProps.put("AGENT_ID", agentId);
            logonAgentSchedProps.put("DOMAIN_NAME", domainName);
            logonAgentSchedProps.put(
               "SCHEDULE_DISPLAY_NAME",
               isInstallScheduler
                  ? "adssp.configuration.admin_tools.gina_install_scheduler_title"
                  : "adssp.configuration.admin_tools.gina_custom_scheduler_title"
            );
            logonAgentSchedProps.put(
               "SELECTED_DOMAIN_DETAILS", DomainUtil.getDomainGenDetails("NAME", domainName, new String[]{"DISTINGUISHED_NAME", "NAME", "OBJECT_GUID"})
            );
            logonAgentSchedProps.put("IS_INSTALLATION_SCHEDULER", isInstallScheduler);
            logonAgentSchedProps.put("INHERIT_CHILD_OUS", logonASConfigRow.get("INHERIT_CHILD_OUS"));
            ArrayList<String> ouList = new ArrayList<>();
            JSONArray selectedOuProps = new JSONArray();
            Criteria crit = new Criteria(Column.getColumn("SSPASDomainOUs", "AGENT_ID"), agentId, 0);
            crit = crit.and(new Criteria(Column.getColumn("SSPASDomainOUs", "DOMAIN_NAME"), domainName, 0));
            DataObject dObj = DBUtil.getPersistenceLite().get("SSPASDomainOUs", crit);
            if (!dObj.isEmpty()) {
               Iterator itr = dObj.getRows("SSPASDomainOUs");
               String defaultNamingContext = DomainHandler.getDefaultNamingContext(domainName);
               String domainDNSName = DomainHandler.getDomainDNSName(domainName);

               while (itr.hasNext()) {
                  JSONObject ouObj = new JSONObject();
                  Row row = (Row)itr.next();
                  String dn = (String)row.get("OU_DN");
                  if (!ouList.contains(dn)) {
                     ouObj.put("DISTINGUISHED_NAME", dn);
                     ouObj.put("OBJECT_GUID", row.get("OBJECT_GUID"));
                     ouObj.put("NAME", StringUtil.getOUName(dn));
                     ouObj.put("OU_PATH", OUUtil.getOUPath(domainName, domainDNSName, defaultNamingContext, dn));
                     selectedOuProps.put(ouObj);
                     ouList.add(dn);
                  }
               }
            }

            if (selectedOuProps.isEmpty()) {
               selectedOuProps.put(logonAgentSchedProps.get("SELECTED_DOMAIN_DETAILS"));
            }

            logonAgentSchedProps.put("SELECTED_OUS", selectedOuProps);
            SchedulerHandler.fillDefaultTaskInput(scheduleId, logonAgentSchedProps);
            if (isInstallScheduler) {
               JSONObject inputParams = logonAgentSchedProps.getJSONObject("inputParams");
               boolean notifyAdmin = Boolean.valueOf(
                  inputParams.has("NOTIFY_ADMIN") ? inputParams.optString("NOTIFY_ADMIN", null) : logonAgentSchedProps.optString("NOTIFY_ADMIN", "false")
               );
               inputParams.put("NOTIFY_ADMIN", notifyAdmin);
               JSONObject notificationDetails = new JSONObject();
               Criteria schedNotificationCrit = new Criteria(new Column("SSPSchedulerNotification", "SCHEDULE_ID"), scheduleId, 0);
               if (!DBUtil.isRowExist("SSPSchedulerNotification", schedNotificationCrit)) {
                  populateMailNotificationDetails(scheduleId);
               }

               SchedulerHandler.fillSchedulerNotification(scheduleId, notificationDetails);
               if (!notificationDetails.has("EMAIL_ID") || notificationDetails.get("EMAIL_ID") == null || notificationDetails.get("EMAIL_ID").equals("")) {
                  String adminMailId = "";
                  JSONObject mailSettings = MailHandler.getMailSettings();
                  if (mailSettings.has("ADMIN_MAIL_ID")) {
                     adminMailId = mailSettings.optString("ADMIN_MAIL_ID");
                  }

                  notificationDetails.put("EMAIL_ID", adminMailId);
               }

               if (notificationDetails.has("STORAGE_PATH")) {
                  notificationDetails.put("STORAGE_PATH", FileUtil.maskInstallationDirectory(notificationDetails.getString("STORAGE_PATH")));
               }

               notificationDetails.remove("SCHEDULE_ID");
               logonAgentSchedProps.put("NOTIFICATION_DETAILS", notificationDetails);
               logonAgentSchedProps.put("IS_MAIL_CONFIGURED", MailHandler.isMailConfigured());
            }

            return logonAgentSchedProps;
         }
      }
   }

   public static void updateLogonAgentConfiguration(JSONObject requestObj) {
      try {
         Long agentId = requestObj.optLong("AGENT_ID");
         String domainName = requestObj.optString("DOMAIN_NAME");
         Long scheduleId = requestObj.optLong("SCHEDULE_ID");
         JSONArray selectedOUs = new JSONArray(requestObj.optString("SELECTED_OU_DETAILS"));
         boolean inheritChildOus = requestObj.optBoolean("INHERIT_CHILD_OUS", true);
         Long taskId = SchedulerHandler.getTaskId(scheduleId);
         String taskName = SchedulerHandler.getTaskName(taskId);
         String notifyAdmin = requestObj.optString("NOTIFY_ADMIN", "false");
         JSONObject inputParams = new JSONObject();
         if (!taskName.equals("adssp.xml.taskflow.gina_cusotmization")) {
            inputParams.put("NOTIFY_ADMIN", notifyAdmin);
         }

         JSONObject schedulerProps = new JSONObject();
         schedulerProps.put("SCHEDULE_NAME", requestObj.optString("SCHEDULE_NAME"));
         schedulerProps.put("SCHEDULE_TYPE", requestObj.optString("SCHEDULE_TYPE"));
         schedulerProps.put("TIME_OF_DAY", requestObj.optString("TIME_OF_DAY"));
         schedulerProps.put("MINS_OF_HOUR", requestObj.optString("MINS_OF_HOUR"));
         schedulerProps.put("DAY_OF_WEEK", requestObj.optString("DAY_OF_WEEK"));
         schedulerProps.put("DATE_OF_MONTH", requestObj.optString("DATE_OF_MONTH"));
         schedulerProps.put("inputParams", inputParams);
         SchedulerHandler.updateScheduler(schedulerProps);
         deleteConfiguredOUs(agentId);
         Hashtable selDomainAndOUs = new Hashtable();
         DataObject asOUConfobj = DBUtil.getPersistence().constructDataObject();
         ArrayList ouList = new ArrayList();

         for (int i = 0; i < selectedOUs.length(); i++) {
            JSONObject ouObj = selectedOUs.getJSONObject(i);
            String ouName = ouObj.optString("DISTINGUISHED_NAME", null);
            Row r = new Row("SSPASDomainOUs");
            r.set("AGENT_ID", agentId);
            r.set("OBJECT_GUID", ouObj.optString("OBJECT_GUID", null));
            r.set("DOMAIN_NAME", domainName);
            if (!ouList.contains(ouName)) {
               ouList.add(ouName);
            }

            r.set("OU_DN", ouName);
            asOUConfobj.addRow(r);
         }

         JSONObject ouData = new JSONObject();
         ouData.put("OU_LIST", ouList);
         ouData.put("INHERIT_CHILD_OUS", inheritChildOus);
         selDomainAndOUs.put(domainName, ouData);
         if (taskName.equals("adssp.xml.taskflow.gina_cusotmization")) {
            addToPendingTable(agentId, selDomainAndOUs);
         }

         if (!taskName.equals("adssp.xml.taskflow.gina_cusotmization") && Boolean.valueOf(notifyAdmin)) {
            Criteria schedNotificationCrit = new Criteria(new Column("SSPSchedulerNotification", "SCHEDULE_ID"), scheduleId, 0);
            DBUtil.delete(schedNotificationCrit);
            JSONObject notificationObj = new JSONObject(requestObj.optString("NOTIFICATION_DETAILS"));
            notificationObj.put("STORAGE_PATH", FileUtil.unmaskInstallationDir(notificationObj.optString("STORAGE_PATH")));
            SchedulerHandler.setSchedulerNotification(notificationObj, asOUConfobj, scheduleId);
         }

         DBUtil.getPersistence().add(asOUConfobj);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         String technicianName = UserUtil.getSamAccountNameByLoginId(loginId);
         JSONObject updateParams = new JSONObject();
         updateParams.put("TECHNICIAN_NAME", technicianName);
         updateParams.put("INHERIT_CHILD_OUS", inheritChildOus);
         updateTechnician(scheduleId, updateParams);
      } catch (Exception var18) {
         logger.log(Level.INFO, "Exception occurred in updateLogonAgentConfiguration...", (Throwable)var18);
      }
   }

   public static void populatecustomGinaTaskForAllDomain() {
      try {
         Long taskId = SchedulerHandler.getTaskIDByName("adssp.xml.taskflow.gina_cusotmization");
         Criteria taskCriteria = new Criteria(Column.getColumn("Task_Input", "TASK_ID"), taskId, 0);
         DataObject dObj = DBUtil.getPersistence().get("Task_Input", taskCriteria);
         if (!dObj.isEmpty()) {
            Iterator itr = dObj.getRows("Task_Input");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               Long scheduleId = (Long)row.get("SCHEDULE_ID");
               int adminStatus = SchedulerHandler.getAdminStatus(Long.valueOf(scheduleId));
               if (adminStatus == 3) {
                  populatecustomGinaTask(scheduleId, "adssp.xml.taskflow.gina_cusotmization");
               }
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void populatecustomGinaTask(Long scheduleId, String taskName) {
      try {
         Criteria logonASConfigCrit = new Criteria(Column.getColumn("SSPASConfiguration", "SCHEDULE_ID"), scheduleId, 0);
         DataObject logonASConfigDataObj = DBUtil.getPersistenceLite().get("SSPASConfiguration", logonASConfigCrit);
         Hashtable selDomainAndOUs = new Hashtable();
         if (!logonASConfigDataObj.isEmpty()) {
            Row r = logonASConfigDataObj.getFirstRow("SSPASConfiguration");
            Long agentId = (Long)r.get("AGENT_ID");
            String domainName = (String)r.get("DOMAIN_NAME");
            boolean inheritChildOus = (Boolean)r.get("INHERIT_CHILD_OUS");
            Criteria crit = new Criteria(Column.getColumn("SSPASDomainOUs", "AGENT_ID"), agentId, 0);
            DataObject dObj = DBUtil.getPersistenceLite().get("SSPASDomainOUs", crit);
            ArrayList ouList = new ArrayList();
            if (dObj.isEmpty()) {
               Hashtable domDet = DomainUtil.getDomainGenDetails("NAME", domainName, new String[]{"DISTINGUISHED_NAME", "NAME", "OBJECT_GUID"});
               Row row = new Row("SSPASDomainOUs");
               row.set("AGENT_ID", agentId);
               row.set("DOMAIN_NAME", domainName);
               row.set("OBJECT_GUID", (String)domDet.get("OBJECT_GUID"));
               row.set("OU_DN", (String)domDet.get("DISTINGUISHED_NAME"));
               dObj.addRow(row);
               DBUtil.getPersistenceLite().add(dObj);
            } else {
               Iterator itr = dObj.getRows("SSPASDomainOUs");

               while (itr.hasNext()) {
                  Row row = (Row)itr.next();
                  String dn = (String)row.get("OU_DN");
                  if (!ouList.contains(dn)) {
                     ouList.add(dn);
                  }
               }
            }

            JSONObject ouData = new JSONObject();
            ouData.put("OU_LIST", ouList);
            ouData.put("INHERIT_CHILD_OUS", inheritChildOus);
            selDomainAndOUs.put(domainName, ouData);
            if (taskName.equals("adssp.xml.taskflow.gina_cusotmization")) {
               addToPendingTable(agentId, selDomainAndOUs);
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   public static void deleteConfiguredOUs(Long agentId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPASDomainOUs", "AGENT_ID"), agentId, 0);
         DBUtil.getPersistence().delete(crit);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static void addToPendingTable(Long agentId, Hashtable domainOUSelected) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPASPendingComputers", "AGENT_ID"), agentId, 0);
         DBUtil.getPersistence().delete(c);
         Enumeration domainSelectedName = domainOUSelected.keys();

         while (domainSelectedName.hasMoreElements()) {
            DataObject pendTblDObj = DBUtil.getPersistence().constructDataObject();
            String domainName = (String)domainSelectedName.nextElement();
            String tableName = DomainUtil.getDomainComputerTableName(domainName);
            SelectQuery selQuery = new SelectQueryImpl(Table.getTable(tableName));
            selQuery.addSelectColumn(Column.getColumn(tableName, "OBJECT_GUID"));
            selQuery.addSelectColumn(Column.getColumn(tableName, "DN_STRING"));
            JSONObject ouData = (JSONObject)domainOUSelected.get(domainName);
            JSONArray ouList = ouData.optJSONArray("OU_LIST");
            boolean inheritChildOus = ouData.optBoolean("INHERIT_CHILD_OUS", true);
            if (inheritChildOus) {
               ArrayList ous = OUUtil.getParentOUs(JSONUtil.getArrayListFromJson(ouList));
               ouList = new JSONArray(ous);
            }

            Criteria successCrit = new Criteria(Column.getColumn(AGENT_TABLE, "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0);
            successCrit = successCrit.or(new Criteria(Column.getColumn(AGENT_TABLE, "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 0));
            Criteria ouCriteria = OUUtil.getOUCriteria(tableName, new JSONArray(ouList), inheritChildOus);
            Join join = new Join(tableName, AGENT_TABLE, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
            selQuery.addJoin(join);
            Criteria finalCrit = ouCriteria != null ? ouCriteria.and(successCrit) : successCrit;
            selQuery.setCriteria(finalCrit);
            DataObject dataObject = DBUtil.getPersistence().get(selQuery);
            Iterator iterator = dataObject.getRows(tableName);

            while (iterator.hasNext()) {
               Row pendingRow = new Row("SSPASPendingComputers");
               Row r = (Row)iterator.next();
               pendingRow.set("AGENT_ID", agentId);
               pendingRow.set("COMPUTER_DN", (String)r.get("DN_STRING"));
               pendingRow.set("OBJECT_GUID", (String)r.get("OBJECT_GUID"));
               pendTblDObj.addRow(pendingRow);
            }

            DBUtil.getPersistenceLite().add(pendTblDObj);
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }
   }

   public static void updateTechnician(Long scheduleId, JSONObject updateColumnVsValue) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPASConfiguration", "SCHEDULE_ID"), scheduleId, 0);
         DataObject dObj = DBUtil.getPersistence().get("SSPASConfiguration", criteria);
         Row row = dObj.getFirstRow("SSPASConfiguration");
         updateColumnVsValue.keySet().forEach(columnName -> {
            row.set(columnName, updateColumnVsValue.get(columnName));
         });
         dObj.updateRow(row);
         if (!dObj.isEmpty()) {
            DBUtil.getPersistence().update(dObj);
         }
      } catch (Exception var5) {
         logger.log(Level.WARNING, "Exception in updateTechnician :" + var5);
      }
   }

   public static boolean isAgentInstallSchedulerEnabled() {
      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("Task_Input"));
         Join taskJoin = new Join("Task_Input", "TaskEngine_Task", new String[]{"TASK_ID"}, new String[]{"TASK_ID"}, 2);
         Join agentJoin = new Join("Task_Input", "SSPASConfiguration", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         Criteria criteria = new Criteria(new Column("Task_Input", "ADMIN_STATUS"), 3, 0);
         criteria = criteria.and(new Criteria(new Column("TaskEngine_Task", "TASK_NAME"), "adssp.xml.taskflow.gina_installation", 0));
         selectQuery.setCriteria(criteria);
         selectQuery.addJoin(taskJoin);
         selectQuery.addJoin(agentJoin);
         selectQuery.addSelectColumn(Column.getColumn("Task_Input", "INSTANCE_ID"));
         return !DBUtil.getPersistence().get(selectQuery).isEmpty();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isAgentInstallSchedulerEnabled :" + var4.getMessage(), (Throwable)var4);
         return false;
      }
   }

   public static boolean isAgentInstallScheduler(Long schedulerId) {
      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("Task_Input"));
         Join taskJoin = new Join("Task_Input", "TaskEngine_Task", new String[]{"TASK_ID"}, new String[]{"TASK_ID"}, 2);
         Criteria criteria = new Criteria(new Column("Task_Input", "SCHEDULE_ID"), schedulerId, 0);
         criteria = criteria.and(new Criteria(new Column("TaskEngine_Task", "TASK_NAME"), "adssp.xml.taskflow.gina_installation", 0));
         selectQuery.setCriteria(criteria);
         selectQuery.addJoin(taskJoin);
         selectQuery.addSelectColumn(Column.getColumn("Task_Input", "INSTANCE_ID"));
         return !DBUtil.getPersistence().get(selectQuery).isEmpty();
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isAgentInstallScheduler :" + var4.getMessage(), (Throwable)var4);
         return false;
      }
   }
}
