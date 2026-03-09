package com.manageengine.adssp.server.scheduler;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.mobile.mobilemanager.enrollment.DeviceEnrollHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.ApplicationHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.DeviceHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.PushManager;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.digest.DigestUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class MDMSchedulerHandler {
   private static Logger logger = Logger.getLogger(MDMSchedulerHandler.class.getName());
   public static final String CONFIG_TABLE = "SSPMASConfiguration";
   public static final String DOMAIN_NAME = "DOMAIN_NAME";
   public static final String OU_GROUP_CONFIG_TABLE = "SSPMASDomainOUs";
   public static final String NOTIFICATION_TASK_NAME = "MADNotificationTask";
   public static final String INSTALLATION_TASK_NAME = "MADInstallationTask";
   public static final String STATUS_UPDATE_TASK_NAME = "MADStatusUpdateTask";
   public static final String INBUILT_SYNC_EXTERNAL_TASK_NAME = "MADStatusUpdateTaskExternal";
   public static final String NOTIFICATION_SCHEDULER_NAME = "ads.configuration.mdm.schedulers.notification_scheduler";
   public static final String INSTALLATION_SCHEDULER_NAME = "ads.configuration.mdm.schedulers.installation_scheduler";
   public static final String STATUS_UPDATE_SCHEDULER_NAME = "ads.configuration.mdm.schedulers.status_update.scheduler";
   public static final String INBUILT_SYNC_EXTERNAL_SCHEDULER_NAME = "ads.configuration.mdm.schedulers.sync_app_status.external";

   public static void populateMDMSchedulers(String domainName) {
      String[] schedulerNames = new String[]{
         "ads.configuration.mdm.schedulers.notification_scheduler",
         "ads.configuration.mdm.schedulers.installation_scheduler",
         "ads.configuration.mdm.schedulers.status_update.scheduler",
         "ads.configuration.mdm.schedulers.sync_app_status.external"
      };
      String[] taskNames = new String[]{"MADNotificationTask", "MADInstallationTask", "MADStatusUpdateTask", "MADStatusUpdateTaskExternal"};
      String[] schedulerDesc = new String[]{
         "ads.configuration.mdm.schedulers.notification_scheduler.desc",
         "ads.configuration.mdm.schedulers.installation_scheduler.desc",
         "ads.configuration.mdm.schedulers.status_update_scheduler.desc",
         "ads.configuration.mdm.schedulers.sync_app_status_scheduler.desc"
      };
      Long[] timeOfDay = new Long[]{14L, 8L, 4L, 2L};

      try {
         logger.log(Level.INFO, "Populating MDM Schedulers for the domain " + domainName);

         for (int i = 0; i < schedulerNames.length; i++) {
            JSONObject scheduleProps = new JSONObject();
            scheduleProps.put("SCHEDULE_NAME", schedulerNames[i] + "_" + domainName);
            scheduleProps.put("DESCRIPTION", schedulerDesc[i]);
            scheduleProps.put("SCHEDULE_TYPE", "Daily");
            scheduleProps.put("TIME_OF_DAY", timeOfDay[i]);
            scheduleProps.put("MINS_OF_HOUR", 0L);
            scheduleProps.put("ADMIN_STATUS", new Integer(4));
            Long taskId = SchedulerHandler.getTaskIDByName(taskNames[i]);
            Object scheduleId = SchedulerHandler.createDomainSchedule(domainName, taskId, scheduleProps, "SSPMASConfiguration");
            logger.log(
               Level.INFO,
               "MDM Scheduler configured for the AgentTask " + taskNames[i] + " with scheduleId " + scheduleId.toString() + " under the domain : " + domainName
            );
         }
      } catch (Exception var9) {
         logger.log(Level.WARNING, "Exception in populateMDMSchedulers :" + var9.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var9.getStackTrace()));
      }
   }

   public static void deleteMDMSchedulers(String domainName) {
      try {
         logger.log(Level.INFO, "Deleting MDM Schedulers for the domain " + domainName + " ...");
         Criteria crit = new Criteria(new Column("SSPMASConfiguration", "DOMAIN_NAME"), domainName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMASConfiguration", crit);
         if (!dataObject.isEmpty()) {
            Iterator<Row> rowIt = dataObject.getRows("SSPMASConfiguration");

            while (rowIt.hasNext()) {
               Row row = rowIt.next();
               Long agentId = (Long)row.get("AGENT_ID");
               Long scheduleId = (Long)row.get("SCHEDULE_ID");
               clearMDMSchedulerConfig(agentId, domainName);
               SchedulerHandler.deleteScheduler(scheduleId);
            }

            CommonUtil.getPersistence().delete(crit);
         }

         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSMPMNotifiedUsers");
         crit = new Criteria(new Column("ADSMPMNotifiedUsers", "DOMAIN_NAME"), domainName, 0);
         deleteQuery.setCriteria(crit);
         CommonUtil.getPersistenceLite().delete(deleteQuery);
      } catch (Exception var7) {
         logger.log(Level.WARNING, "Exception in deleteMDMSchedulers :" + var7.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var7.getStackTrace()));
      }
   }

   public static void clearMDMSchedulerConfig(Long agentId, String domainName) {
      try {
         Criteria crit = new Criteria(new Column("SSPMASDomainOUs", "AGENT_ID"), agentId, 0);
         crit = crit.and(new Criteria(new Column("SSPMASDomainOUs", "DOMAIN_NAME"), domainName, 0));
         CommonUtil.getPersistence().delete(crit);
         logger.log(Level.INFO, "All OUs configured for AgentID " + agentId + " under the domain : " + domainName + "has been deleted");
      } catch (Exception var3) {
         logger.log(Level.WARNING, "Exception in clearMDMSchedulerConfig :" + var3.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var3.getStackTrace()));
      }
   }

   public static JSONArray getMDMSchedulersTaskDetails(String domainName, Long agentIdCri, JSONObject requestObj) throws Exception {
      JSONArray scheduleTasksList = new JSONArray();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObj);
         SelectQuery selQuery = new SelectQueryImpl(new Table("Schedule"));
         Join scheduleJoin = new Join("Schedule", "SSPMASConfiguration", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         Join taskInputJoin = new Join("Schedule", "Task_Input", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join calendarJoin = new Join("Schedule", "Calendar", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join periodicJoin = new Join("Schedule", "Periodic", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join schTaskJoin = new Join("Schedule", "Scheduled_Task", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join taskJoin = new Join("Scheduled_Task", "TaskEngine_Task", new String[]{"TASK_ID"}, new String[]{"TASK_ID"}, 1);
         selQuery.addSortColumn(new SortColumn(Column.getColumn("SSPMASConfiguration", "AGENT_ID"), true));
         selQuery.addJoin(scheduleJoin);
         selQuery.addJoin(taskInputJoin);
         selQuery.addJoin(calendarJoin);
         selQuery.addJoin(periodicJoin);
         selQuery.addJoin(schTaskJoin);
         selQuery.addJoin(taskJoin);
         Criteria cri = new Criteria(new Column("SSPMASConfiguration", "DOMAIN_NAME"), domainName, 0);
         selQuery.setCriteria(cri);
         if (agentIdCri != null) {
            cri = cri.and(new Criteria(new Column("SSPMASConfiguration", "AGENT_ID"), agentIdCri, 0));
            selQuery.setCriteria(cri);
         } else {
            cri = cri.and(new Criteria(new Column("TaskEngine_Task", "TASK_NAME"), "MADStatusUpdateTaskExternal", 1));
            selQuery.setCriteria(cri);
         }

         selQuery.addSelectColumn(Column.getColumn("SSPMASConfiguration", "AGENT_ID"));
         selQuery.addSelectColumn(Column.getColumn("SSPMASConfiguration", "TECHNICIAN_NAME"));
         selQuery.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_ID"));
         selQuery.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_NAME"));
         selQuery.addSelectColumn(Column.getColumn("Schedule", "DESCRIPTION"));
         selQuery.addSelectColumn(Column.getColumn("Task_Input", "SCHEDULE_TIME"));
         selQuery.addSelectColumn(Column.getColumn("Calendar", "TIME_OF_DAY"));
         selQuery.addSelectColumn(Column.getColumn("Calendar", "UNIT_OF_TIME"));
         selQuery.addSelectColumn(Column.getColumn("Calendar", "DAY_OF_WEEK"));
         selQuery.addSelectColumn(Column.getColumn("Calendar", "DATE_OF_MONTH"));
         selQuery.addSelectColumn(Column.getColumn("Calendar", "REPEAT_FREQUENCY"));
         selQuery.addSelectColumn(Column.getColumn("Periodic", "TIME_PERIOD"));
         selQuery.addSelectColumn(Column.getColumn("Periodic", "UNIT_OF_TIME"));
         selQuery.addSelectColumn(Column.getColumn("Task_Input", "ADMIN_STATUS"));
         selQuery.addSelectColumn(Column.getColumn("Scheduled_Task", "TASK_ID"));
         selQuery.addSelectColumn(Column.getColumn("TaskEngine_Task", "TASK_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQuery, connection);

         while (dataSet.next()) {
            JSONObject taskProps = new JSONObject();
            Long agentId = (Long)dataSet.getValue("AGENT_ID");
            String technicianName = (String)dataSet.getValue("TECHNICIAN_NAME");
            taskProps.put("AGENT_ID", agentId);
            taskProps.put("TECHNICIAN_NAME", technicianName);
            taskProps.put("SCHEDULE_ID", (Long)dataSet.getValue("SCHEDULE_ID"));
            taskProps.put("SCHEDULE_NAME", getDisplayName((String)dataSet.getValue("TASK_NAME")));
            taskProps.put("DESCRIPTION", rb.getString((String)dataSet.getValue("DESCRIPTION")));
            taskProps.put("TASK_ID", (Long)dataSet.getValue("TASK_ID"));
            taskProps.put("TASK_NAME", (String)dataSet.getValue("TASK_NAME"));
            taskProps.put("SCHEDULE_STATUS", (Integer)dataSet.getValue("ADMIN_STATUS"));
            JSONObject prop = new JSONObject();
            Long timePeriod = (Long)dataSet.getValue("TIME_PERIOD");
            prop.put("TIME_PERIOD", timePeriod);
            String scheduleType = timePeriod != null && timePeriod != -1L ? "Hourly" : (String)dataSet.getValue("REPEAT_FREQUENCY");
            prop.put("SCHEDULE_TYPE", scheduleType);
            if ("Hourly".equalsIgnoreCase(scheduleType)) {
               prop.put("DAY_OF_WEEK", 1);
               prop.put("DATE_OF_MONTH", 1);
               prop.put("C_UNIT_OF_TIME", "");
               prop.put("TIME_OF_DAY", "");
            } else {
               prop.put("DAY_OF_WEEK", dataSet.getValue("DAY_OF_WEEK") != -1 ? (Integer)dataSet.getValue("DAY_OF_WEEK") : 1);
               prop.put("DATE_OF_MONTH", dataSet.getValue("DATE_OF_MONTH") != -1 ? (Integer)dataSet.getValue("DATE_OF_MONTH") : 1);
               prop.put("C_UNIT_OF_TIME", dataSet.getValue(8));
               prop.put("TIME_OF_DAY", dataSet.getValue("TIME_OF_DAY"));
            }

            prop.put("P_UNIT_OF_TIME", dataSet.getValue(13));
            taskProps.put("SCHEDULE_FREQUENCY", SchedulerUtil.getScheduledTimeFormat(requestObj, prop));
            prop = new JSONObject();
            if ("Hourly".equalsIgnoreCase(scheduleType)) {
               prop.put("DAY_OF_WEEK", 1);
               prop.put("DATE_OF_MONTH", 1);
            } else {
               prop.put("DAY_OF_WEEK", dataSet.getValue("DAY_OF_WEEK") != -1 ? (Integer)dataSet.getValue("DAY_OF_WEEK") : 1);
               prop.put("DATE_OF_MONTH", dataSet.getValue("DATE_OF_MONTH") != -1 ? (Integer)dataSet.getValue("DATE_OF_MONTH") : 1);
            }

            if (timePeriod != null && timePeriod != -1L) {
               prop.put("SCHEDULE_TYPE", "HOURLY");
               if ("Minutes".equalsIgnoreCase((String)dataSet.getValue(13))) {
                  prop.put("TIME_PERIOD", (Long)dataSet.getValue("TIME_PERIOD") / 60L);
                  prop.put("HOURLY_MINS_OF_HOUR", (Long)dataSet.getValue("TIME_PERIOD") % 60L);
               } else {
                  prop.put("TIME_PERIOD", (Long)dataSet.getValue("TIME_PERIOD"));
               }
            } else {
               prop.put("SCHEDULE_TYPE", ((String)dataSet.getValue("REPEAT_FREQUENCY")).toUpperCase());
               if ("Minutes".equalsIgnoreCase(String.valueOf(dataSet.getValue(8)))) {
                  prop.put("TIME_OF_DAY", (Long)dataSet.getValue("TIME_OF_DAY") / 60L);
                  prop.put("MINS_OF_HOUR", (Long)dataSet.getValue("TIME_OF_DAY") % 60L);
               } else {
                  prop.put("TIME_OF_DAY", (Long)dataSet.getValue("TIME_OF_DAY"));
               }
            }

            taskProps.put("SCHEDULED_AT", prop);
            String nextRun = "-";
            Date nextRunDate = (Date)dataSet.getValue("SCHEDULE_TIME");
            if (nextRunDate.getTime() != 0L) {
               nextRun = TimeZoneUtil.getTimeInCustomFormat(nextRunDate.getTime(), requestObj);
            }

            taskProps.put("NEXT_SCHEDULE_TIME", nextRun);
            taskProps.put("IS_CONFIGURED", isSchedulerConfigured(agentId));
            JSONObject selectedObjs = getSelectedObjects(agentId, domainName);
            taskProps.put("SELECTED_OU_DN_LIST", selectedObjs.opt("SELECTED_OU_DN_LIST"));
            taskProps.put("SELECTED_GROUP_GUID_LIST", selectedObjs.opt("SELECTED_GROUP_GUID_LIST"));
            taskProps.put("SELECTED_OU_DETAILS", selectedObjs.optJSONArray("SELECTED_OU_DETAILS"));
            taskProps.put("SELECTED_GROUP_DETAILS", selectedObjs.optJSONArray("SELECTED_GROUP_DETAILS"));
            scheduleTasksList.put(taskProps);
         }
      } catch (Exception var32) {
         logger.log(Level.WARNING, "Exception in getMDMSchedulersTaskDetails :" + var32.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var32.getStackTrace()));
         throw var32;
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var31) {
            logger.log(Level.WARNING, "Exception while closing connection :" + var31.toString());
            logger.log(Level.WARNING, Arrays.toString((Object[])var31.getStackTrace()));
         }
      }

      return scheduleTasksList;
   }

   private static String getDisplayName(String taskName) {
      String schedulerName = "";
      if (taskName.equalsIgnoreCase("MADNotificationTask")) {
         schedulerName = "ads.configuration.mdm.schedulers.notification_scheduler";
      } else if (taskName.equalsIgnoreCase("MADInstallationTask")) {
         schedulerName = "ads.configuration.mdm.schedulers.installation_scheduler";
      } else if (taskName.equalsIgnoreCase("MADStatusUpdateTask")) {
         schedulerName = "ads.configuration.mdm.schedulers.status_update.scheduler";
      } else if (taskName.equalsIgnoreCase("MADStatusUpdateTaskExternal")) {
         schedulerName = "ads.configuration.mdm.schedulers.sync_app_status.external";
      }

      return schedulerName;
   }

   public static Boolean isSchedulerConfigured(Long agentId) {
      Boolean isConfigured = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPMASDomainOUs", "AGENT_ID"), agentId, 0);
         DataObject dObj = CommonUtil.getPersistence().get("SSPMASDomainOUs", crit);
         if (!dObj.isEmpty()) {
            isConfigured = true;
         }
      } catch (Exception var4) {
         logger.log(Level.WARNING, "Exception in isSchedulerConfigured :" + var4.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
      }

      return isConfigured;
   }

   public static Map getExternalStatusSchedulerDetails(String domainName) {
      DataSet dataSet = null;
      Connection connection = null;
      Map schProps = new HashMap();

      try {
         String taskName = new String("MADStatusUpdateTaskExternal");
         SelectQuery query = new SelectQueryImpl(new Table("SSPMASConfiguration"));
         query.addSelectColumn(Column.getColumn("SSPMASConfiguration", "AGENT_ID"));
         query.addSelectColumn(Column.getColumn("SSPMASConfiguration", "SCHEDULE_ID"));
         query.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_NAME"));
         query.addSelectColumn(Column.getColumn("Schedule", "DESCRIPTION"));
         query.addSelectColumn(Column.getColumn("TaskEngine_Task", "TASK_ID"));
         Criteria crit = new Criteria(Column.getColumn("SSPMASConfiguration", "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("TaskEngine_Task", "TASK_NAME"), taskName, 0));
         query.setCriteria(crit);
         Join join1 = new Join("SSPMASConfiguration", "Schedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         Join join2 = new Join("Schedule", "Scheduled_Task", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         Join join3 = new Join("Scheduled_Task", "TaskEngine_Task", new String[]{"TASK_ID"}, new String[]{"TASK_ID"}, 2);
         query.addJoin(join1);
         query.addJoin(join2);
         query.addJoin(join3);
         RelationalAPI rApi = RelationalAPI.getInstance();
         connection = rApi.getConnection();
         dataSet = rApi.executeQuery(query, connection);
         if (dataSet.next()) {
            schProps.put("SCHEDULE_ID", (Long)dataSet.getValue("SCHEDULE_ID"));
            schProps.put("AGENT_ID", (Long)dataSet.getValue("AGENT_ID"));
            schProps.put("SCHEDULE_NAME", (String)dataSet.getValue("SCHEDULE_NAME"));
            schProps.put("DESCRIPTION", (String)dataSet.getValue("DESCRIPTION"));
            schProps.put("TASK_ID", (Long)dataSet.getValue("TASK_ID"));
         }
      } catch (Exception var19) {
         logger.log(Level.WARNING, "Exception in getExternalStatusSchedulerDetails :" + var19.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var19.getStackTrace()));
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var18) {
            logger.log(Level.WARNING, "Exception while closing connection :" + var18.toString());
            logger.log(Level.WARNING, Arrays.toString((Object[])var18.getStackTrace()));
         }
      }

      return schProps;
   }

   private static JSONObject getSelectedObjects(Long agentId, String domainName) {
      JSONObject selectedObjs = new JSONObject();
      ArrayList ouDNList = new ArrayList();
      ArrayList groupGUIDList = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQueryImpl selQuery = new SelectQueryImpl(Table.getTable("SSPMASDomainOUs"));
         Criteria crit = new Criteria(Column.getColumn("SSPMASDomainOUs", "AGENT_ID"), agentId, 0, false);
         selQuery.addSelectColumn(Column.getColumn(null, "*"));
         selQuery.setCriteria(crit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQuery, connection);

         while (dataSet.next()) {
            String objValue = (String)dataSet.getValue("OBJECT_VALUE");
            if ("OU".equalsIgnoreCase((String)dataSet.getValue("OBJECT_CLASS"))) {
               ouDNList.add(objValue);
            } else {
               groupGUIDList.add(objValue);
            }
         }

         selectedObjs.put("SELECTED_OU_DN_LIST", ouDNList);
         selectedObjs.put("SELECTED_GROUP_GUID_LIST", groupGUIDList);
         JSONArray selectedOUDetails = new JSONArray();
         String domainDN = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DEFAULT_NAMING_CONTEXT");
         if (ouDNList.contains(domainDN)) {
            JSONObject jObj = new JSONObject();
            jObj.put("DISTINGUISHED_NAME", domainDN);
            selectedOUDetails.put(jObj);
         } else {
            Criteria ouCrit = new Criteria(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"), ouDNList.toArray(new String[ouDNList.size()]), 8);
            DataObject obj = CommonUtil.getPersistence().get("ADSMOUDetails", ouCrit);
            Iterator iter = obj.getRows("ADSMOUDetails");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               String ouDN = (String)row.get("DISTINGUISHED_NAME");
               String ouName = (String)row.get("NAME");
               String objGUID = (String)row.get("OBJECT_GUID");
               JSONObject jObj = new JSONObject();
               jObj.put("DISTINGUISHED_NAME", ouDN);
               jObj.put("NAME", ouName);
               jObj.put("OBJECT_GUID", objGUID);
               selectedOUDetails.put(jObj);
            }
         }

         selectedObjs.put("SELECTED_OU_DETAILS", selectedOUDetails);
         String tableName = DomainUtil.getDomainGroupTableName(domainName);
         JSONArray selectedGroupDetails = new JSONArray();
         Criteria groupCrit = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), groupGUIDList.toArray(new String[groupGUIDList.size()]), 8);
         DataObject obj = CommonUtil.getPersistence().get(tableName, groupCrit);
         Iterator iter = obj.getRows(tableName);

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            String objGUID = (String)row.get("OBJECT_GUID");
            String displayName = (String)row.get("DISPLAY_NAME");
            JSONObject jObj = new JSONObject();
            jObj.put("DISPLAY_NAME", displayName);
            jObj.put("OBJECT_GUID", objGUID);
            selectedGroupDetails.put(jObj);
         }

         selectedObjs.put("SELECTED_GROUP_DETAILS", selectedGroupDetails);
      } catch (Exception var33) {
         logger.log(Level.WARNING, "Exception in getSelectedObjects :" + var33.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var33.getStackTrace()));
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var32) {
               var32.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var31) {
               var31.printStackTrace();
            }
         }
      }

      return selectedObjs;
   }

   public static Boolean updateScheduler(HashMap scheduleProps) {
      Boolean isUpdateSuccess = false;

      try {
         Long scheduleId = (Long)scheduleProps.get("SCHEDULE_ID");
         SchedulerHandler.deleteScheduler(scheduleId);
         Long taskId = (Long)scheduleProps.get("TASK_ID");
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         scheduleProps.put("SCHEDULE_NAME", scheduleProps.get("SCHEDULE_NAME") + "_" + scheduleProps.get("DOMAIN_NAME"));
         Object newSchId = SchedulerHandler.addSchedule(obj, new JSONObject(scheduleProps), taskId);
         CommonUtil.getPersistence().add(obj);
         String domainName = (String)scheduleProps.get("DOMAIN_NAME");
         String domainDefaultNamingContext = (String)scheduleProps.get("DOMAIN_DEFAULT_NAMING_CONTEXT");
         Long agentId = (Long)scheduleProps.get("AGENT_ID");
         clearMDMSchedulerConfig(agentId, domainName);
         Criteria crit = new Criteria(Column.getColumn("SSPMASConfiguration", "AGENT_ID"), agentId, 0);
         DataObject masConfobj = CommonUtil.getPersistence().get("SSPMASConfiguration", crit);
         Row masConfig = masConfobj.getFirstRow("SSPMASConfiguration");
         scheduleId = (Long)((UniqueValueHolder)newSchId).getValue();
         masConfig.set("SCHEDULE_ID", scheduleId);
         masConfig.set("TECHNICIAN_NAME", (String)scheduleProps.get("TECHNICIAN_NAME"));
         masConfobj.updateRow(masConfig);
         CommonUtil.getPersistence().update(masConfobj);
         ArrayList ouList = scheduleProps.get("SELECTED_OUS") != null
            ? CommonUtil.jsonArrayToArrayList((JSONArray)scheduleProps.get("SELECTED_OUS"))
            : new ArrayList();
         ArrayList groupList = scheduleProps.get("SELECTED_GROUPS") != null
            ? CommonUtil.jsonArrayToArrayList((JSONArray)scheduleProps.get("SELECTED_GROUPS"))
            : new ArrayList();
         if (ouList.isEmpty() && groupList.isEmpty()) {
            ouList.add(domainDefaultNamingContext);
         } else if (ouList.contains(domainDefaultNamingContext) && ouList.size() != 1) {
            ouList.remove(domainDefaultNamingContext);
         }

         masConfobj = CommonUtil.getPersistence().constructDataObject();

         for (String ouDn : new HashSet(ouList)) {
            Row r = new Row("SSPMASDomainOUs");
            r.set("AGENT_ID", agentId);
            r.set("DOMAIN_NAME", domainName);
            r.set("OBJECT_VALUE", ouDn);
            r.set("OBJECT_VALUE_HASH", DigestUtils.sha512Hex(ouDn));
            masConfobj.addRow(r);
         }

         if (!groupList.isEmpty()) {
            for (String groupGuid : new HashSet(groupList)) {
               Row r = new Row("SSPMASDomainOUs");
               r.set("AGENT_ID", agentId);
               r.set("OBJECT_VALUE", groupGuid);
               r.set("OBJECT_VALUE_HASH", DigestUtils.sha512Hex(groupGuid));
               r.set("DOMAIN_NAME", domainName);
               r.set("OBJECT_CLASS", "Group");
               masConfobj.addRow(r);
            }
         }

         CommonUtil.getPersistence().add(masConfobj);
         isUpdateSuccess = true;
      } catch (Exception var19) {
         logger.log(Level.WARNING, "Exception in updateScheduler :" + var19);
         isUpdateSuccess = false;
      }

      return isUpdateSuccess;
   }

   public static String updateTechnician(Long scheduleId) {
      String technicianName = null;

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         technicianName = UserUtil.getSamAccountNameByLoginId(loginId);
         Criteria crit = new Criteria(Column.getColumn("SSPMASConfiguration", "SCHEDULE_ID"), scheduleId, 0);
         DataObject dObj = CommonUtil.getPersistence().get("SSPMASConfiguration", crit);
         Row row = dObj.getFirstRow("SSPMASConfiguration");
         row.set("TECHNICIAN_NAME", technicianName);
         dObj.updateRow(row);
         CommonUtil.getPersistence().update(dObj);
      } catch (Exception var6) {
         logger.log(Level.WARNING, "Exception in updateTechnician :" + var6.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }

      return technicianName;
   }

   public static void disableMDMSchedulers() {
      try {
         DataObject dataObject = CommonUtil.getPersistence().get("SSPMASConfiguration", (Criteria)null);
         Iterator iter = dataObject.getRows("SSPMASConfiguration");

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            Long scheduleId = (Long)row.get("SCHEDULE_ID");
            SchedulerHandler.disableScheduler(scheduleId);
            row.set("TECHNICIAN_NAME", "-");
            dataObject.updateRow(row);
         }

         CommonUtil.getPersistence().update(dataObject);
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPMASDomainOUs");
         CommonUtil.getPersistenceLite().delete(deleteQuery);
      } catch (Exception var4) {
         logger.log(Level.WARNING, "Exception in disableMDMSchedulers :" + var4.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
      }
   }

   private static Hashtable getOUListForScheduler(Long scheduleId) throws Exception {
      DataSet dataSet = null;
      Connection connection = null;
      Hashtable ouTable = new Hashtable();

      try {
         String configTableName = new String("SSPMASConfiguration");
         Table configTable = new Table(configTableName);
         SelectQuery query = new SelectQueryImpl(configTable);
         query.addSelectColumn(Column.getColumn("SSPMASDomainOUs", "DOMAIN_NAME"));
         query.addSelectColumn(Column.getColumn("SSPMASDomainOUs", "OBJECT_VALUE"));
         query.addSelectColumn(Column.getColumn(configTableName, "AGENT_ID"));
         Criteria crit = new Criteria(Column.getColumn(configTableName, "SCHEDULE_ID"), scheduleId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPMASDomainOUs", "OBJECT_CLASS"), "OU", 0));
         query.setCriteria(crit);
         Join configFilterJoin = new Join(configTableName, "SSPMASDomainOUs", new String[]{"AGENT_ID"}, new String[]{"AGENT_ID"}, 2);
         query.addJoin(configFilterJoin);
         RelationalAPI rApi = RelationalAPI.getInstance();
         connection = rApi.getConnection();
         dataSet = rApi.executeQuery(query, connection);
         new Long(-1L);

         while (dataSet.next()) {
            Long agentId = (Long)dataSet.getValue("AGENT_ID");
            String domainName = (String)dataSet.getValue("DOMAIN_NAME");
            ArrayList ouList = (ArrayList)ouTable.get(domainName);
            if (ouList == null) {
               ouList = new ArrayList();
            }

            String domainDN = DomainHandler.getDomainDetails(domainName).optString("DEFAULT_NAMING_CONTEXT", null);
            String ouDN = (String)dataSet.getValue("OBJECT_VALUE");
            if (!domainDN.equalsIgnoreCase(ouDN)) {
               ouList.add(ouDN);
            }

            ouTable.put(domainName, ouList);
         }
      } catch (Exception var18) {
         var18.printStackTrace();
      } finally {
         if (dataSet != null) {
            dataSet.close();
         }

         if (connection != null) {
            connection.close();
         }
      }

      return ouTable;
   }

   private static Hashtable getGroupListForScheduler(Long scheduleId) throws Exception {
      DataSet dataSet = null;
      Connection connection = null;
      Hashtable groupTable = new Hashtable();

      try {
         String configTableName = new String("SSPMASConfiguration");
         Table configTable = new Table(configTableName);
         SelectQuery query = new SelectQueryImpl(configTable);
         Join configFilterJoin = new Join(configTableName, "SSPMASDomainOUs", new String[]{"AGENT_ID"}, new String[]{"AGENT_ID"}, 2);
         query.addJoin(configFilterJoin);
         Criteria crit = new Criteria(Column.getColumn(configTableName, "SCHEDULE_ID"), scheduleId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPMASDomainOUs", "OBJECT_CLASS"), "Group", 0));
         query.setCriteria(crit);
         query.addSelectColumn(Column.getColumn("SSPMASDomainOUs", "DOMAIN_NAME"));
         query.addSelectColumn(Column.getColumn("SSPMASDomainOUs", "OBJECT_VALUE"));
         query.addSelectColumn(Column.getColumn(configTableName, "AGENT_ID"));
         RelationalAPI rApi = RelationalAPI.getInstance();
         connection = rApi.getConnection();
         dataSet = rApi.executeQuery(query, connection);
         new Long(-1L);

         while (dataSet.next()) {
            Long agentId = (Long)dataSet.getValue("AGENT_ID");
            String domainName = (String)dataSet.getValue("DOMAIN_NAME");
            String groupGuid = (String)dataSet.getValue("OBJECT_VALUE");
            ArrayList groupList = (ArrayList)groupTable.get(domainName);
            if (groupList == null) {
               groupList = new ArrayList();
            }

            groupList.add(groupGuid);
            groupTable.put(domainName, groupList);
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      } finally {
         if (dataSet != null) {
            dataSet.close();
         }

         if (connection != null) {
            connection.close();
         }
      }

      return groupTable;
   }

   public static String[] getUsersByOuGroups(Hashtable ouTable, Hashtable groupTable, String domainName) {
      String[] userNames = null;

      try {
         Enumeration oe = ouTable.keys();
         Enumeration ge = groupTable.keys();
         if (oe.hasMoreElements() || ge.hasMoreElements()) {
            Hashtable queryData = new Hashtable();
            if (oe.hasMoreElements()) {
               queryData.put("OU_LIST", (ArrayList)ouTable.get(domainName));
            }

            if (ge.hasMoreElements()) {
               queryData.put("GROUP_GUID_LIST", (ArrayList)groupTable.get(domainName));
            }

            queryData.put("DOMAIN_NAME", domainName);
            queryData.put("START_INDEX", -1);
            queryData.put("NUM_OF_OBJECTS", -1);
            ArrayList<Properties> userList = UserUtil.getUsersList(queryData);
            userNames = new String[userList.size()];
            int i = 0;

            for (Properties p : userList) {
               String samName = p.getProperty("SAM_ACCOUNT_NAME");
               userNames[i++] = samName;
            }

            return userNames;
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return userNames;
   }

   public static void updateInstallationStatus(Long scheduleId) {
      try {
         Hashtable ouTable = getOUListForScheduler(scheduleId);
         Hashtable groupTable = getGroupListForScheduler(scheduleId);
         String domainName = getDomainFromOUGroupList(ouTable, groupTable);
         String[] userList = getUsersByOuGroups(ouTable, groupTable, domainName);
         if (userList != null && domainName != null && userList.length > 0) {
            ApplicationHandler.syncAppsToDomain(userList, domainName);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void syncAppStatusExternalMDM(Long scheduleId) {
      try {
         Hashtable ouTable = getOUListForScheduler(scheduleId);
         Hashtable groupTable = getGroupListForScheduler(scheduleId);
         String domainName = getDomainFromOUGroupList(ouTable, groupTable);
         String[] userList = getUsersByOuGroups(ouTable, groupTable, domainName);
         if (userList != null && domainName != null && userList.length > 0) {
            PushManager.syncAppStatusExternalMDM(userList, domainName);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void installAppsTask(Long scheduleId) {
      try {
         Hashtable ouTable = getOUListForScheduler(scheduleId);
         Hashtable groupTable = getGroupListForScheduler(scheduleId);
         String domainName = getDomainFromOUGroupList(ouTable, groupTable);
         String[] userList = getUsersByOuGroups(ouTable, groupTable, domainName);
         if (userList != null && domainName != null && userList.length > 0) {
            DeviceHandler.pushAppsToDomain(userList, domainName);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void sendMailTask(Long scheduleId) {
      try {
         Hashtable ouTable = getOUListForScheduler(scheduleId);
         Hashtable groupTable = getGroupListForScheduler(scheduleId);
         Enumeration oe = ouTable.keys();
         Enumeration ge = groupTable.keys();
         if (oe.hasMoreElements() || ge.hasMoreElements()) {
            String keyName = oe.hasMoreElements() ? (String)oe.nextElement() : (String)ge.nextElement();
            Hashtable results = retrieveMailList(keyName, (ArrayList<String>)ouTable.get(keyName), (ArrayList<String>)groupTable.get(keyName));
            if (results != null) {
               JSONArray usrArr = (JSONArray)results.get("USER_DETAILS");
               ADSResourceBundle rb = I18N.getInstance().getBundle(ResourceBundleMgr.getInstance().getServerLocale());
               JSONObject params = new JSONObject();
               params.put("FEATURE_NAME", "MDM_NOTIFICATION");
               params.put("SCHEDULE_NAME", "ads.configuration.mdm.schedulers.notification_scheduler");
               JSONObject mailResponse = DeviceEnrollHandler.sendMailUsers(usrArr, keyName, params, rb);
               if (mailResponse.has("error")) {
                  DeviceHandler.addNotifiedUsers(usrArr, keyName, (String[])results.get("USER_GUIDS"), (String)mailResponse.get("error"));
               } else {
                  JSONArray jArr = (JSONArray)mailResponse.get("USER_MAIL_STATUS");
                  DeviceHandler.addNotifiedUsers(jArr, keyName, (String[])results.get("USER_GUIDS"));
               }
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static Hashtable retrieveMailList(String domainName, ArrayList<String> ouList, ArrayList<String> groupList) {
      Hashtable results = new Hashtable();

      try {
         logger.log(Level.INFO, "Retrieving mail list for the domain: " + domainName);
         Boolean notifyAll = "true".equals(ADSSPPersUtil.getSyMParameter("NOTIFY_SECONDARY"));
         String domainUserTable = DomainUtil.getDomainUserTableName(domainName);
         Table domainTable = Table.getTable(domainUserTable);
         SelectQuery selQuery = new SelectQueryImpl(domainTable);
         selQuery.addSelectColumn(Column.getColumn(null, "*"));
         DeviceHandler.setConfiguredDevicesFilter(domainName, "not_configured", selQuery);
         Join join = new Join(domainTable, Table.getTable("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selQuery.addJoin(join);
         Criteria criteria = new Criteria(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"), null, 0);
         ouList = ouList != null ? OUUtil.getParentOUs(ouList) : new ArrayList<>();
         Criteria filterCrit = null;

         for (int x = 0; x < ouList.size(); x++) {
            if (filterCrit == null) {
               filterCrit = new Criteria(Column.getColumn(domainUserTable, "DN_STRING"), QueryUtil.mickeyCriteriaEscape(ouList.get(x)), 11, false);
            } else {
               filterCrit = filterCrit.or(
                  new Criteria(Column.getColumn(domainUserTable, "DN_STRING"), QueryUtil.mickeyCriteriaEscape(ouList.get(x)), 11, false)
               );
            }
         }

         if (groupList != null && !groupList.isEmpty()) {
            Join grpJoin = new Join(
               Table.getTable(domainUserTable), Table.getTable("ADSMGroupMembers"), new String[]{"OBJECT_GUID"}, new String[]{"GROUP_MEMBER_OBJECTGUID"}, 1
            );
            selQuery.addJoin(grpJoin);
            Criteria grpCrit = new Criteria(Column.getColumn("ADSMGroupMembers", "OBJECT_GUID"), groupList.toArray(), 8, false);
            filterCrit = filterCrit == null ? grpCrit : filterCrit.or(grpCrit);
            Criteria grpTableCrit = new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "OBJECT_GUID"), groupList.toArray(), 8, false);
            grpTableCrit = grpTableCrit.and(new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "DOMAIN_NAME"), domainName, 0, false));
            filterCrit = filterCrit == null ? grpTableCrit : filterCrit.or(grpTableCrit);
            Column c = Column.createFunction("CONCAT", new Object[]{"%", Column.getColumn(domainUserTable, "PRIMARY_GROUP_ID")});
            c.setType(-15);
            Join grpTableJoin = new Join(
               Table.getTable(domainUserTable),
               Table.getTable("ADSMGroupGeneralDetails"),
               new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "SID_STRING"), c, 2),
               1
            );
            selQuery.addJoin(grpTableJoin);
         }

         criteria = filterCrit != null ? criteria.and(filterCrit) : criteria;
         selQuery.setCriteria(selQuery.getCriteria() != null ? selQuery.getCriteria().and(criteria) : criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selQuery);
         ArrayList<String> mailIDs = new ArrayList<>();
         ArrayList<String> usrGuids = new ArrayList<>();
         JSONArray usrArr = new JSONArray();
         Iterator iter = dataObject.getRows(domainUserTable);

         while (iter.hasNext()) {
            Row row = (Row)iter.next();
            String samAccountName = (String)row.get("SAM_ACCOUNT_NAME");
            String email = (String)row.get("E_MAIL");
            if (email != null && !email.equals("")) {
               String[] mailIds = email.split(",");
               if (!notifyAll) {
                  email = DeviceEnrollHandler.getFirstValidMailID(mailIds);
                  mailIds = email.split(",");
               }

               Set<String> emailSet = new LinkedHashSet<>();

               for (String s : mailIds) {
                  emailSet.add(s);
               }

               email = "";

               for (String s : emailSet) {
                  if (!email.equals("")) {
                     email = email + ",";
                  }

                  email = email + s;
               }

               JSONObject usrObj = new JSONObject();
               mailIDs.add(row.get("E_MAIL").toString());
               usrGuids.add((String)row.get("OBJECT_GUID"));
               usrObj.put("USER_NAME", samAccountName);
               usrObj.put("OBJECT_GUID", (String)row.get("OBJECT_GUID"));
               usrObj.put("DOMAIN_NAME", domainName);
               usrObj.put("E_MAIL", email);
               usrArr.put(usrObj);
            }
         }

         String[] usrGuid = new String[usrArr.length()];
         usrGuids.toArray(usrGuid);
         results.put("USER_GUIDS", usrGuid);
         results.put("MAILING_LIST", mailIDs);
         results.put("USER_DETAILS", usrArr);
      } catch (Exception var25) {
         var25.printStackTrace();
      }

      return results;
   }

   public static boolean sendApnsCertExpiredMail() {
      boolean isMailSuccess = false;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(ResourceBundleMgr.getInstance().getServerLocale());
         isMailSuccess = DeviceEnrollHandler.sendApnsCertExpiredMail(rb);
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return isMailSuccess;
   }

   private static String getDomainFromOUGroupList(Hashtable ouTable, Hashtable groupTable) throws Exception {
      Enumeration domainEnum = ouTable.keys();
      if (domainEnum.hasMoreElements()) {
         return (String)domainEnum.nextElement();
      } else {
         domainEnum = groupTable.keys();
         return domainEnum.hasMoreElements() ? (String)domainEnum.nextElement() : null;
      }
   }

   public static JSONObject getMDMSchedulerProps(long schedulerId, String... columnsToBeFetched) {
      try {
         Criteria criteria = new Criteria(new Column("SSPMASConfiguration", "SCHEDULE_ID"), schedulerId, 0);
         Row row = DBUtil.getFirstRow("SSPMASConfiguration", criteria);
         if (row != null) {
            return columnsToBeFetched != null && columnsToBeFetched.length != 0
               ? DBUtil.getRowAsJSON(row, Arrays.asList(columnsToBeFetched))
               : DBUtil.getRowAsJSON(row);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in the getDomainNameForScheduler ::" + var5.getMessage(), (Throwable)var5);
      }

      return new JSONObject();
   }
}
