package com.adventnet.sym.adsm.common.server.admin;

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
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.DBUtil;
import java.sql.Connection;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;

public class AgentSchedulerHandler {
   private static Logger logger = Logger.getLogger(AgentSchedulerHandler.class.getName());
   public static final String INSTALL_GINA_TASK = new String("adssp.xml.taskflow.gina_installation");
   public static final String CUSTOM_GINA_TASK = new String("adssp.xml.taskflow.gina_cusotmization");
   public static final String REM_ENROL_TASK = new String("adssp.xml.taskflow.enrollment_reminder");
   public static String[] ginacustomOptions = new String[]{
      "AGENT_ID",
      "FRAME_TEXT",
      "BUTTON_TEXT",
      "ICON",
      "SHOW_ADSSP_TILE",
      "SHOW_ADSSP_LINK",
      "SHOW_SELECTED_TILE",
      "INSTALL_WITH",
      "RESTRICT_BAD_CERT",
      "PPE_POPUP"
   };

   public static Properties updateCustomTexts(DynaValidatorForm bean, String path) {
      Properties returnProps = new Properties();

      try {
         Criteria crit = new Criteria(new Column("SSPASCustomValues", "AGENT_ID"), bean.get("AGENT_ID"), 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPASCustomValues", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPASCustomValues");
            if (path == null || path.equals("")) {
               path = (String)r.get("ICON");
            }

            for (String customOption : ginacustomOptions) {
               if (customOption.equals("ICON")) {
                  r.set("ICON", path);
               } else {
                  returnProps.put(customOption, bean.get(customOption));
                  r.set(customOption, bean.get(customOption));
               }
            }

            obj.updateRow(r);
         } else {
            Row r = new Row("SSPASCustomValues");

            for (String customOptionx : ginacustomOptions) {
               if (customOptionx.equals("ICON")) {
                  returnProps.put("ICON", path);
                  r.set("ICON", path);
               } else {
                  returnProps.put(customOptionx, bean.get(customOptionx));
                  r.set(customOptionx, bean.get(customOptionx));
               }
            }

            obj.addRow(r);
         }

         CommonUtil.getPersistenceLite().update(obj);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return returnProps;
   }

   public static void setMachineLogonTFA(Boolean winTFA, Boolean bypass) {
      try {
         Criteria crit = new Criteria(new Column("SSPASCustomValues", "AGENT_ID"), "-1", 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPASCustomValues", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPASCustomValues");
            r.set("WINDOWS_LOGON_TFA", winTFA);
            r.set("BYPASS_ADSSPSERVER_UNREACH", bypass);
            obj.updateRow(r);
         }

         CommonUtil.getPersistence().update(obj);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void setTitleIcon(String imagePath) {
      try {
         Criteria crit = new Criteria(new Column("SSPASCustomValues", "AGENT_ID"), "-1", 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPASCustomValues", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPASCustomValues");
            r.set("TITLE_ICON", imagePath);
            obj.updateRow(r);
         }

         CommonUtil.getPersistence().update(obj);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void deleteScheduler(Long agentId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPASDomainOUs", "AGENT_ID"), agentId, 0);
         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static Long getScheduleId(String configTableName, String critColumnName, Object critColumnValue) {
      Long scheduledId = new Long(0L);

      try {
         Criteria crit = new Criteria(Column.getColumn(configTableName, critColumnName), critColumnValue, 0);
         DataObject dObj = CommonUtil.getPersistence().get(configTableName, crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow(configTableName);
            scheduledId = (Long)r.get("SCHEDULE_ID");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return scheduledId;
   }

   public static void populateMDMSchedulers(String domainName) {
      String[] schedulerNames = new String[]{
         "ads.configuration.mdm.schedulers.notification_scheduler",
         "ads.configuration.mdm.schedulers.installation_scheduler",
         "ads.configuration.mdm.schedulers.status_update.scheduler",
         "ads.configuration.mdm.schedulers.sync_app_status.external"
      };
      String[] schedulerDesc = new String[]{
         "ads.configuration.mdm.schedulers.notification_scheduler.desc",
         "ads.configuration.mdm.schedulers.installation_scheduler.desc",
         "ads.configuration.mdm.schedulers.status_update_scheduler.desc",
         "ads.configuration.mdm.schedulers.sync_app_status_scheduler.desc"
      };
      String[] taskNames = new String[]{"MADNotificationTask", "MADInstallationTask", "MADStatusUpdateTask", "MADStatusUpdateTaskExternal"};
      Long[] timeOfDay = new Long[]{14L, 8L, 4L, 2L};

      try {
         logger.log(Level.INFO, "Populating MDM Schedulers for the domain " + domainName + " ...");
         SchedulerHandler sHandler = SchedulerHandler.getInstance();

         for (int i = 0; i < schedulerNames.length; i++) {
            Hashtable scheduleProps = new Hashtable();
            scheduleProps.put("SCHEDULE_NAME", schedulerNames[i] + "_" + domainName);
            scheduleProps.put("DESCRIPTION", schedulerDesc[i]);
            scheduleProps.put("SCHEDULE_TYPE", "Daily");
            scheduleProps.put("TIME_OF_DAY", timeOfDay[i]);
            scheduleProps.put("ADMIN_STATUS", new Integer(4));
            Long taskId = getTaskIDByName(taskNames[i]);
            Object scheduleId = createDomainSchedule(domainName, taskId, scheduleProps, "SSPMASConfiguration");
            logger.log(
               Level.INFO,
               "MDM Scheduler configured for the AgentTask " + taskNames[i] + " with scheduleId " + scheduleId.toString() + " under the domain : " + domainName
            );
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static Object createDomainSchedule(String domainName, Long taskId, Hashtable scheduleProps, String configTable) {
      Object scheduleId = null;

      try {
         SchedulerHandler sHandler = SchedulerHandler.getInstance();
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         scheduleId = SchedulerHandler.addSchedule(obj, scheduleProps, taskId);
         Row r = new Row(configTable);
         r.set("SCHEDULE_ID", scheduleId);
         r.set("DOMAIN_NAME", domainName);
         obj.addRow(r);
         CommonUtil.getPersistence().add(obj);
         logger.log(Level.INFO, "New domain schedule " + scheduleId + " created for the domain " + domainName);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return scheduleId;
   }

   public static void deleteMDMSchedulers(String domainName) {
      String tableName = new String("SSPMASConfiguration");

      try {
         logger.log(Level.INFO, "Deleting MDM Schedulers for the domain " + domainName + " ...");
         SchedulerHandler sHandler = SchedulerHandler.getInstance();
         Criteria crit = new Criteria(new Column(tableName, "DOMAIN_NAME"), domainName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, crit);
         if (!dataObject.isEmpty()) {
            Iterator<Row> rowIt = dataObject.getRows(tableName);

            while (rowIt.hasNext()) {
               Row row = rowIt.next();
               Long agentId = (Long)row.get("AGENT_ID");
               Long scheduleId = (Long)row.get("SCHEDULE_ID");
               deleteMobileScheduler(agentId, domainName);
               SchedulerHandler.deleteScheduler(scheduleId);
            }

            CommonUtil.getPersistence().delete(crit);
         }

         DeleteQuery deleteQuery = new DeleteQueryImpl("ADSMPMNotifiedUsers");
         crit = new Criteria(new Column("ADSMPMNotifiedUsers", "DOMAIN_NAME"), domainName, 0);
         deleteQuery.setCriteria(crit);
         CommonUtil.getPersistenceLite().delete(deleteQuery);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void deleteMobileScheduler(Long agentId, String domainName) {
      try {
         Criteria crit = new Criteria(new Column("SSPMASDomainOUs", "AGENT_ID"), agentId, 0);
         crit = crit.and(new Criteria(new Column("SSPMASDomainOUs", "DOMAIN_NAME"), domainName, 0));
         CommonUtil.getPersistence().delete(crit);
         logger.log(Level.INFO, "All OUs configured for AgentID " + agentId + " under the domain : " + domainName + "has been deleted");
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Long getTaskIDByName(String taskName) {
      Long taskId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("TaskEngine_Task", "TASK_NAME"), taskName, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("TaskEngine_Task", crit);
         Row r = dataObj.getRow("TaskEngine_Task");
         taskId = (Long)r.get("TASK_ID");
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return taskId;
   }

   public static Properties getExternalStatusSchedulerDetails(String domainName) {
      DataSet dataSet = null;
      Connection connection = null;
      Properties schProps = new Properties();

      try {
         String configTableName = new String("SSPMASConfiguration");
         String taskName = new String("MADStatusUpdateTaskExternal");
         Table configTable = new Table(configTableName);
         SelectQuery query = new SelectQueryImpl(configTable);
         query.addSelectColumn(Column.getColumn("SSPMASConfiguration", "AGENT_ID"));
         query.addSelectColumn(Column.getColumn("SSPMASConfiguration", "SCHEDULE_ID"));
         query.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_NAME"));
         query.addSelectColumn(Column.getColumn("Schedule", "DESCRIPTION"));
         query.addSelectColumn(Column.getColumn("TaskEngine_Task", "TASK_ID"));
         Criteria crit = new Criteria(Column.getColumn(configTableName, "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(Column.getColumn("TaskEngine_Task", "TASK_NAME"), taskName, 0));
         query.setCriteria(crit);
         Join join1 = new Join(configTableName, "Schedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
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
      } catch (Exception var21) {
         var21.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var20) {
            var20.printStackTrace();
         }
      }

      return schProps;
   }

   public static void getAgentSchedulerDetails(HttpServletRequest request, DynaValidatorForm bean) {
      getAgentSchedulerDetails(request, bean, "SSPASDomainOUs");
   }

   public static void getAgentSchedulerDetails(HttpServletRequest request, DynaValidatorForm bean, String configTableName) {
      DataSet dataSet = null;
      Connection connection = null;
      Long agentId = Long.parseLong(request.getParameter("agentId"));
      Long scheduleId = Long.parseLong(request.getParameter("scheduleId"));

      try {
         bean.set("AGENT_ID", agentId);
         bean.set("SCHEDULE_ID", scheduleId);
         SelectQuery selQuery = new SelectQueryImpl(new Table("Schedule"));
         Join scheduleJoin = new Join("Schedule", "Scheduled_Task", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         Join taskJoin = new Join("Scheduled_Task", "TaskEngine_Task", new String[]{"TASK_ID"}, new String[]{"TASK_ID"}, 2);
         selQuery.addJoin(scheduleJoin);
         selQuery.addJoin(taskJoin);
         selQuery.addSelectColumn(new Column(null, "*"));
         Criteria crit = new Criteria(new Column("Schedule", "SCHEDULE_ID"), scheduleId, 0);
         selQuery.setCriteria(crit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQuery, connection);
         new String();
         if (dataSet.next()) {
            String taskName = (String)dataSet.getValue("TASK_NAME");
            if (configTableName.equals("SSPMASDomainOUs")) {
               request.setAttribute("SCHEDULE_DISP_NAME", getMDMSchedulerDisplayName(taskName));
            }

            bean.set("SCHEDULE_NAME", (String)dataSet.getValue("SCHEDULE_NAME"));
            bean.set("DESCRIPTION", (String)dataSet.getValue("DESCRIPTION"));
            bean.set("TASK_NAME", taskName);
            bean.set("TASK_ID", (Long)dataSet.getValue("TASK_ID"));
         }

         setSchedulerProps(bean, scheduleId);
         Table configTable = new Table(configTableName);
         SelectQuery query = new SelectQueryImpl(configTable);
         ArrayList domainList = (ArrayList)bean.get("domainList");
         String[] domains = new String[domainList.size()];

         for (int i = 0; i < domainList.size(); i++) {
            Properties p = (Properties)domainList.get(i);
            domains[i] = p.getProperty("DOMAIN_NAME");
         }

         crit = new Criteria(Column.getColumn(configTableName, "AGENT_ID"), agentId, 0);
         crit = crit.and(new Criteria(Column.getColumn(configTableName, "DOMAIN_NAME"), domains, 8));
         query.setCriteria(crit);
         query.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dObj = CommonUtil.getPersistence().get(query);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows(configTableName);
            if (configTableName.equals("SSPMASDomainOUs")) {
               Hashtable domainOUList = new Hashtable();
               Hashtable domainGroupList = new Hashtable();

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  String domainDN = DomainUtil.getDomainDN((ArrayList)bean.get("domainList"), (String)r.get("DOMAIN_NAME"));
                  String objValue = (String)r.get("OBJECT_VALUE");
                  Boolean isOU = r.get("OBJECT_CLASS").toString().equals("OU");
                  ArrayList list = isOU ? (ArrayList)domainOUList.get(domainDN) : (ArrayList)domainGroupList.get(domainDN);
                  list = list == null ? new ArrayList() : list;
                  if (!list.contains(objValue)) {
                     list.add(objValue);
                  }

                  if (isOU) {
                     domainOUList.put(domainDN, list);
                  } else {
                     domainGroupList.put(domainDN, list);
                  }
               }

               bean.set("domainOUList", domainOUList);
               bean.set("domainGroupList", domainGroupList);
            } else {
               Hashtable domainOUList = new Hashtable();

               while (it.hasNext()) {
                  Row rx = (Row)it.next();
                  String domainDNx = DomainUtil.getDomainDN((ArrayList)bean.get("domainList"), (String)rx.get("DOMAIN_NAME"));
                  String dn = (String)rx.get("OU_DN");
                  ArrayList listx = (ArrayList)domainOUList.get(domainDNx);
                  if (listx == null) {
                     listx = new ArrayList();
                  }

                  if (!listx.contains(dn)) {
                     listx.add(dn);
                  }

                  domainOUList.put(domainDNx, listx);
               }

               bean.set("domainOUList", domainOUList);
            }
         }
      } catch (Exception var34) {
         var34.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var33) {
            var33.printStackTrace();
         }
      }
   }

   public static String getMDMSchedulerDisplayName(String taskName) {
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

   public static void setSchedulerProps(DynaValidatorForm bean, Long scheduleId) {
      try {
         Criteria crit = new Criteria(new Column("Periodic", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Periodic", crit);
         Row row = null;
         if (!obj.isEmpty()) {
            row = obj.getFirstRow("Periodic");
            if ("Minutes".equalsIgnoreCase((String)row.get("UNIT_OF_TIME"))) {
               bean.set("TIME_PERIOD", (Long)row.get("TIME_PERIOD") / 60L);
               bean.set("HOURLY_MINS_OF_HOUR", (Long)row.get("TIME_PERIOD") % 60L);
            } else {
               bean.set("TIME_PERIOD", row.get("TIME_PERIOD"));
               bean.set("HOURLY_MINS_OF_HOUR", 5L);
            }

            bean.set("SCHEDULE_TYPE", "hourly");
         } else {
            crit = new Criteria(new Column("Calendar", "SCHEDULE_ID"), scheduleId, 0);
            obj = CommonUtil.getPersistence().get("Calendar", crit);
            row = obj.getFirstRow("Calendar");
            if ("Minutes".equalsIgnoreCase((String)row.get("UNIT_OF_TIME"))) {
               bean.set("TIME_OF_DAY", (Long)row.get("TIME_OF_DAY") / 60L);
               bean.set("MINS_OF_HOUR", (Long)row.get("TIME_OF_DAY") % 60L);
            } else {
               bean.set("TIME_OF_DAY", row.get("TIME_OF_DAY"));
               bean.set("MINS_OF_HOUR", 0L);
            }

            Integer dayOfWeek = (Integer)row.get("DAY_OF_WEEK");
            Integer dateOfMonth = (Integer)row.get("DATE_OF_MONTH");
            if (dayOfWeek != -1) {
               bean.set("DAY_OF_WEEK", dayOfWeek);
               bean.set("SCHEDULE_TYPE", "weekly");
            } else if (dateOfMonth != -1) {
               bean.set("DATE_OF_MONTH", dateOfMonth);
               bean.set("SCHEDULE_TYPE", "monthly");
            } else {
               bean.set("SCHEDULE_TYPE", "daily");
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void updateEnrollRemainder(Object scheduledId, HttpServletRequest request, Properties prop) {
      try {
         HttpSession session = request.getSession();
         Long loginId = prop != null && !prop.isEmpty() ? (Long)prop.get("LOGIN_ID") : (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long schCreatedTime = prop != null && !prop.isEmpty() ? (Long)prop.get("CREATED_TIME") : System.currentTimeMillis();
         Boolean enforceValue = request.getParameter("ENFORCE") != null;
         Long policyId = new Long(request.getParameter("POLICIES"));
         String enrollText = request.getParameter("ENROLL_UI_TEXT");
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("SSPEnrollmentLogonScript");
         r.set("SCHEDULE_ID", scheduledId);
         r.set("POLICY_ID", policyId);
         r.set("ENROLL_UI_TEXT", enrollText);
         r.set("ENFORCE", enforceValue);
         r.set("CREATED_TIME", schCreatedTime);
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         r.set("LOGIN_ID", loginId);
         obj.addRow(r);
         CommonUtil.getPersistence().add(obj);
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static Properties getEnrollRemainderDetails(Long schId) {
      Properties prop = new Properties();

      try {
         Criteria schCrit = new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "SCHEDULE_ID"), schId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPEnrollmentLogonScript", schCrit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("SSPEnrollmentLogonScript");
            prop.put("POLICY_ID", r.get("POLICY_ID"));
            prop.put("ENROLL_UI_TEXT", r.get("ENROLL_UI_TEXT"));
            prop.put("ENFORCE", r.get("ENFORCE"));
            prop.put("CREATED_TIME", r.get("CREATED_TIME"));
            prop.put("LOGIN_ID", r.get("LOGIN_ID"));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return prop;
   }

   public static void updateASConfiguration(Object scheduleId, DynaValidatorForm bean, HttpServletRequest request) {
      try {
         Long agentId = (Long)bean.get("AGENT_ID");
         deleteScheduler(agentId);
         String taskName = (String)bean.get("TASK_NAME");
         Criteria crit = new Criteria(new Column("SSPASConfiguration", "AGENT_ID"), agentId, 0);
         DataObject asConfobj = CommonUtil.getPersistence().get("SSPASConfiguration", crit);
         Row asConfig = asConfobj.getFirstRow("SSPASConfiguration");
         asConfig.set("SCHEDULE_ID", scheduleId);
         asConfobj.updateRow(asConfig);
         CommonUtil.getPersistence().update(asConfobj);
         asConfobj = CommonUtil.getPersistence().constructDataObject();
         if (taskName.equals(REM_ENROL_TASK)) {
            crit = new Criteria(new Column("SSPASCustomValues", "AGENT_ID"), new Long(-1L), 0);
            DataObject asCustomobj = CommonUtil.getPersistence().get("SSPASCustomValues", crit);
            Row customRow = asCustomobj.getFirstRow("SSPASCustomValues");
            customRow.set("ENROLL_UI_TEXT", (String)bean.get("ENROLL_UI_TEXT"));
            customRow.set("ENROLL_URL", (String)bean.get("ENROLL_URL"));
            customRow.set("NET_SHARE_PATH", (String)bean.get("NET_SHARE_PATH"));
            asCustomobj.updateRow(customRow);
            CommonUtil.getPersistence().update(asCustomobj);
            Long[] policyIds = (Long[])bean.get("POLICIES");

            for (Long policyId : policyIds) {
               Row remEnrlRow = new Row("SSPASPolicies");
               remEnrlRow.set("AGENT_ID", (Long)bean.get("AGENT_ID"));
               remEnrlRow.set("POLICY_ID", policyId);
               asConfobj.addRow(remEnrlRow);
            }
         } else {
            ArrayList selectedDomainList = new ArrayList();
            String[] ar = request.getParameterValues("domains");
            if (ar != null) {
               selectedDomainList = new ArrayList<>(Arrays.asList(ar));
            }

            Properties ouGuidsProp = new Properties();
            Hashtable selDomainAndOUs = new Hashtable();
            Hashtable domainOUList = (Hashtable)bean.get("domainOUList");
            ArrayList domainList = (ArrayList)bean.get("domainList");

            for (int j = 0; j < domainList.size(); j++) {
               Properties props = (Properties)domainList.get(j);
               String dn = (String)props.get("DEFAULT_NAMING_CONTEXT");
               if (selectedDomainList.contains(dn)) {
                  getOUGuids((ArrayList)props.get("ouList"), ouGuidsProp);
                  ouGuidsProp.put(dn, (String)props.get("OBJECT_GUID"));
                  ArrayList list = (ArrayList)domainOUList.get(dn);
                  logger.log(Level.INFO, "List : " + list + " : For DN : " + dn);
                  if (list == null || list.isEmpty()) {
                     list = new ArrayList();
                     list.add(dn);
                  } else if (list.contains(dn) && list.size() != 1) {
                     list.remove(dn);
                  }

                  ArrayList ouList = new ArrayList();

                  for (int i = 0; i < list.size(); i++) {
                     String ouName = (String)list.get(i);
                     String domainName = (String)props.get("DOMAIN_NAME");
                     Row r = new Row("SSPASDomainOUs");
                     r.set("AGENT_ID", agentId);
                     r.set("OBJECT_GUID", ouGuidsProp.getProperty(ouName));
                     r.set("DOMAIN_NAME", domainName);
                     if (!ouList.contains(ouName)) {
                        ouList.add(ouName);
                     }

                     r.set("OU_DN", ouName);
                     asConfobj.addRow(r);
                  }

                  selDomainAndOUs.put((String)props.get("DOMAIN_NAME"), ouList);
               }
            }

            if (taskName.equals(CUSTOM_GINA_TASK)) {
               AgentSchedulerUtil.addToPendingTable(agentId, selDomainAndOUs);
            }
         }

         CommonUtil.getPersistenceLite().add(asConfobj);
      } catch (Exception var23) {
         var23.printStackTrace();
      }
   }

   public static void getOUGuids(ArrayList ouList, Properties ouGuidsProp) {
      try {
         new Properties();

         for (int x = 0; x < ouList.size(); x++) {
            Properties e = (Properties)ouList.get(x);
            ouGuidsProp.put(e.get("DISTINGUISHED_NAME"), e.get("OBJECT_GUID"));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static ArrayList getTaskSchedulers(DynaValidatorForm bean) {
      ArrayList<Properties> scheduleConfigList = new ArrayList<>();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         String configTableName = new String("SSPASConfiguration");
         SelectQuery selQuery = new SelectQueryImpl(new Table("Schedule"));
         Join scheduleJoin = new Join("Schedule", configTableName, new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         Join taskInputJoin = new Join("Schedule", "Task_Input", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join calendarJoin = new Join("Schedule", "Calendar", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join periodicJoin = new Join("Schedule", "Periodic", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join schTaskJoin = new Join("Schedule", "Scheduled_Task", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join taskJoin = new Join("Scheduled_Task", "TaskEngine_Task", new String[]{"TASK_ID"}, new String[]{"TASK_ID"}, 1);
         selQuery.addSortColumn(new SortColumn(new Column("SSPASConfiguration", "AGENT_ID"), true));
         selQuery.addJoin(scheduleJoin);
         selQuery.addJoin(taskInputJoin);
         selQuery.addJoin(calendarJoin);
         selQuery.addJoin(periodicJoin);
         selQuery.addJoin(schTaskJoin);
         selQuery.addJoin(taskJoin);
         selQuery.addSelectColumn(new Column("SSPASConfiguration", "AGENT_ID"));
         selQuery.addSelectColumn(new Column("Schedule", "SCHEDULE_ID"));
         selQuery.addSelectColumn(new Column("Schedule", "SCHEDULE_NAME"));
         selQuery.addSelectColumn(new Column("Schedule", "DESCRIPTION"));
         selQuery.addSelectColumn(new Column("Task_Input", "SCHEDULE_TIME"));
         selQuery.addSelectColumn(new Column("Calendar", "TIME_OF_DAY"));
         selQuery.addSelectColumn(new Column("Calendar", "UNIT_OF_TIME"));
         selQuery.addSelectColumn(new Column("Calendar", "DAY_OF_WEEK"));
         selQuery.addSelectColumn(new Column("Calendar", "DATE_OF_MONTH"));
         selQuery.addSelectColumn(new Column("Calendar", "REPEAT_FREQUENCY"));
         selQuery.addSelectColumn(new Column("Periodic", "TIME_PERIOD"));
         selQuery.addSelectColumn(new Column("Periodic", "UNIT_OF_TIME"));
         selQuery.addSelectColumn(new Column("Scheduled_Task", "ADMIN_STATUS"));
         selQuery.addSelectColumn(new Column("Scheduled_Task", "TASK_ID"));
         selQuery.addSelectColumn(new Column("TaskEngine_Task", "TASK_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQuery, connection);

         while (dataSet.next()) {
            Properties taskProps = new Properties();
            Long agentId = (Long)dataSet.getValue("AGENT_ID");
            taskProps.put("AGENT_ID", agentId);
            taskProps.put("SCHEDULE_ID", (Long)dataSet.getValue("SCHEDULE_ID"));
            taskProps.put("SCHEDULE_NAME", (String)dataSet.getValue("SCHEDULE_NAME"));
            taskProps.put("DESCRIPTION", (String)dataSet.getValue("DESCRIPTION"));
            HashMap prop = new HashMap();
            prop.put("TIME_OF_DAY", (Long)dataSet.getValue("TIME_OF_DAY"));
            prop.put("C_UNIT_OF_TIME", (String)dataSet.getValue(7));
            prop.put("DAY_OF_WEEK", (Integer)dataSet.getValue("DAY_OF_WEEK"));
            prop.put("DATE_OF_MONTH", (Integer)dataSet.getValue("DATE_OF_MONTH"));
            Long timePeriod = (Long)dataSet.getValue("TIME_PERIOD");
            prop.put("TIME_PERIOD", timePeriod);
            if (timePeriod != null && timePeriod != -1L) {
               prop.put("SCHEDULE_TYPE", "Hourly");
            } else {
               prop.put("SCHEDULE_TYPE", (String)dataSet.getValue("REPEAT_FREQUENCY"));
            }

            prop.put("P_UNIT_OF_TIME", (String)dataSet.getValue(12));
            taskProps.put("SCHEDULED_AT", prop);
            taskProps.put("SCHEDULE_STATUS", (Integer)dataSet.getValue("ADMIN_STATUS"));
            taskProps.put("DOMAINS", getTaskDomains(agentId));
            scheduleConfigList.add(taskProps);
         }
      } catch (Exception var25) {
         var25.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var24) {
            var24.printStackTrace();
         }
      }

      return scheduleConfigList;
   }

   public static String getTaskDomains(Long agentId) {
      String domains = new String("...");

      try {
         Table domainOU = new Table("SSPASDomainOUs");
         SelectQueryImpl sq = new SelectQueryImpl(domainOU);
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"));
         Join join = new Join(domainOU, Table.getTable("ADSMDomainConfiguration"), new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 1);
         sq.addJoin(join);
         Criteria crit = new Criteria(Column.getColumn("SSPASDomainOUs", "AGENT_ID"), agentId, 0);
         sq.setCriteria(crit);
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DISPLAY_NAME"));
         DataObject dObj = CommonUtil.getPersistence().get(sq);
         if (!dObj.isEmpty()) {
            Iterator iter = dObj.getRows("ADSMDomainConfiguration");

            while (iter.hasNext()) {
               Row filterRow = (Row)iter.next();
               String domainName = (String)filterRow.get("DOMAIN_DISPLAY_NAME");
               if (domains.equals("...")) {
                  domains = domainName;
               } else if (domains.indexOf(domainName) != 0 && domains.indexOf(new String("," + domainName)) == -1) {
                  domains = domains + "," + domainName;
               }
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return domains;
   }

   public static String getPolicies(Long schId) {
      String policies = new String("...");
      DataSet dataSet = null;
      Connection connection = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(new Table("SSPEnrollmentLogonScript"));
         Criteria crit = new Criteria(new Column("SSPEnrollmentLogonScript", "SCHEDULE_ID"), schId, 0);
         selQuery.setCriteria(crit);
         Join policyJoin = new Join("SSPEnrollmentLogonScript", "PolicyConfiguration", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 2);
         selQuery.addJoin(policyJoin);
         selQuery.addSelectColumn(new Column("PolicyConfiguration", "POLICY_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQuery, connection);

         while (dataSet.next()) {
            String policyName = (String)dataSet.getValue("POLICY_NAME");
            if (policies != null && !policies.equals("...")) {
               policies = policies + "," + policyName;
            } else {
               policies = policyName;
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (Exception var16) {
            var16.printStackTrace();
         }
      }

      return policies;
   }

   public static void fillDetailsForEnrollReminder(DynaValidatorForm bean, HttpServletRequest request, Criteria crit) {
      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("SSPEnrollmentLogonScript"));
         Join scheduleJoin = new Join("SSPEnrollmentLogonScript", "Schedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         selQuery.addJoin(scheduleJoin);
         selQuery.setCriteria(crit);
         selQuery.addSelectColumn(new Column(null, "*"));
         DataObject dObj = CommonUtil.getPersistence().get(selQuery);
         if (!dObj.isEmpty()) {
            Properties prop = new Properties();
            Row scheduleRow = dObj.getRow("Schedule");
            Row policyRow = dObj.getRow("SSPEnrollmentLogonScript");
            request.setAttribute("SELECTED_POLICY", policyRow.get("POLICY_ID"));
            request.setAttribute("ENROLL_UI_TEXT", policyRow.get("ENROLL_UI_TEXT"));
            request.setAttribute("ENFORCE", policyRow.get("ENFORCE"));
            prop.setProperty("SCHEDULE_NAME", (String)scheduleRow.get("SCHEDULE_NAME"));
            prop.setProperty("DESCRIPTION", (String)scheduleRow.get("DESCRIPTION"));
            prop.setProperty("SCHEDULE_ID", Long.toString((Long)policyRow.get("SCHEDULE_ID")));
            request.setAttribute("schduleProps", prop);
            setSchedulerProps(bean, (Long)policyRow.get("SCHEDULE_ID"));
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static ArrayList getEnrollReminderSchedulerDetails(String domainName) {
      ArrayList scheduleConfigList = new ArrayList();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         String configTableName = new String("SSPEnrollmentLogonScript");
         SelectQuery selQuery = new SelectQueryImpl(new Table("Schedule"));
         Join scheduleJoin = new Join("Schedule", configTableName, new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
         Join calendarJoin = new Join("Schedule", "Calendar", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join periodicJoin = new Join("Schedule", "Periodic", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join schTaskJoin = new Join("Schedule", "Scheduled_Task", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join taskJoin = new Join("Scheduled_Task", "TaskEngine_Task", new String[]{"TASK_ID"}, new String[]{"TASK_ID"}, 1);
         Join taskInputJoin = new Join("Schedule", "Task_Input", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join policyJoin = new Join(configTableName, "PolicyConfiguration", new String[]{"POLICY_ID"}, new String[]{"POLICY_ID"}, 1);
         selQuery.addJoin(scheduleJoin);
         selQuery.addJoin(calendarJoin);
         selQuery.addJoin(periodicJoin);
         selQuery.addJoin(schTaskJoin);
         selQuery.addJoin(taskJoin);
         selQuery.addJoin(taskInputJoin);
         selQuery.addJoin(policyJoin);
         if (domainName != null && !"ADSelfService Plus Authentication".equals(domainName)) {
            Criteria crit = new Criteria(new Column("PolicyConfiguration", "DOMAIN_NAME"), domainName, 0);
            selQuery.setCriteria(crit);
         }

         selQuery.addSelectColumn(new Column("Schedule", "SCHEDULE_ID"));
         selQuery.addSelectColumn(new Column("Schedule", "SCHEDULE_NAME"));
         selQuery.addSelectColumn(new Column("Schedule", "DESCRIPTION"));
         selQuery.addSelectColumn(new Column("Calendar", "TIME_OF_DAY"));
         selQuery.addSelectColumn(new Column("Calendar", "UNIT_OF_TIME"));
         selQuery.addSelectColumn(new Column("Calendar", "DAY_OF_WEEK"));
         selQuery.addSelectColumn(new Column("Calendar", "DATE_OF_MONTH"));
         selQuery.addSelectColumn(new Column("Calendar", "REPEAT_FREQUENCY"));
         selQuery.addSelectColumn(new Column("Periodic", "TIME_PERIOD"));
         selQuery.addSelectColumn(new Column("Periodic", "UNIT_OF_TIME"));
         selQuery.addSelectColumn(new Column("Task_Input", "ADMIN_STATUS"));
         selQuery.addSelectColumn(new Column("Task_Input", "SCHEDULE_TIME"));
         selQuery.addSelectColumn(new Column("PolicyConfiguration", "POLICY_NAME"));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQuery, connection);

         while (dataSet.next()) {
            HashMap prop = new HashMap();
            prop.put("SCHEDULE_ID", (Long)dataSet.getValue("SCHEDULE_ID"));
            prop.put("SCHEDULE_NAME", (String)dataSet.getValue("SCHEDULE_NAME"));
            prop.put("DESCRIPTION", (String)dataSet.getValue("DESCRIPTION"));
            prop.put("ADMIN_STATUS", (Integer)dataSet.getValue("ADMIN_STATUS"));
            prop.put("TIME_OF_DAY", (Long)dataSet.getValue("TIME_OF_DAY"));
            prop.put("DAY_OF_WEEK", (Integer)dataSet.getValue("DAY_OF_WEEK"));
            prop.put("DATE_OF_MONTH", (Integer)dataSet.getValue("DATE_OF_MONTH"));
            Long timePeriod = (Long)dataSet.getValue("TIME_PERIOD");
            prop.put("TIME_PERIOD", timePeriod);
            if (timePeriod != null && timePeriod != -1L) {
               prop.put("SCHEDULE_TYPE", "Hourly");
            } else {
               prop.put("SCHEDULE_TYPE", (String)dataSet.getValue("REPEAT_FREQUENCY"));
            }

            prop.put("C_UNIT_OF_TIME", (String)dataSet.getValue(5));
            prop.put("P_UNIT_OF_TIME", (String)dataSet.getValue(10));
            prop.put("NEXT_SCHEDULE_TIME", (Timestamp)dataSet.getValue("SCHEDULE_TIME"));
            scheduleConfigList.add(prop);
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return scheduleConfigList;
   }
}
