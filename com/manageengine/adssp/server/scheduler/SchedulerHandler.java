package com.manageengine.adssp.server.scheduler;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.internal.SchedulerBean;
import com.adventnet.taskengine.util.ScheduleUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.net.URLDecoder;
import java.sql.Connection;
import java.sql.Timestamp;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.digest.DigestUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class SchedulerHandler {
   private static Logger logger = Logger.getLogger(SchedulerHandler.class.getName());
   private static JSONObject asyncSchedulers = new JSONObject();
   private static SchedulerHandler instance = null;
   public static final Long UNLOCK_TASK_ID = getTaskID("com.manageengine.adssp.server.taskengine.LockedOutTask");
   public static final Long RESET_TASK_ID = getTaskID("com.manageengine.adssp.server.taskengine.PwdExpiredTask");
   public static final String GINA_INSTALL_SCHEDULE = "adssp.configuration.admin_tools.gina_install_scheduler_title";
   public static final String GINA_CUSTOM_SCHEDULE = "adssp.configuration.admin_tools.gina_custom_scheduler_title";
   public static final Integer RESTRICTED_USER_REP_ID = new Integer(306);
   public static final Integer SERVICE_ACCOUNTS_REP_ID = new Integer(307);
   public static final Integer ADMIN_STATUS_ENABLED = new Integer(3);
   public static final Integer ADMIN_STATUS_DISABLED = new Integer(4);
   public static final List USER_ATTEMPTS_IDS = Arrays.asList("111");
   public static final String SSP_SCHEDULER_REPORT_OUS = "SSPSchedulerReportOUs";
   public static final String SSP_SCHEDULER_REPORT_OBJECTS = "SSPSchRepObjects";
   public static final String SSP_SCHEDULER_NOTIFICATION = "SSPSchedulerNotification";
   public static final String SCHEDULE_ID = "SCHEDULE_ID";
   public static final String SCHEDULE_NAME = "SCHEDULE_NAME";
   public static final String DOMAIN_NAME = "DOMAIN_NAME";
   public static final String CONFIG_ID = "CONFIG_ID";
   public static final String OBJECT_CLASS = "OBJECT_CLASS";
   public static final String OBJECT_VALUE = "OBJECT_VALUE";
   public static final String OBJECT_VALUE_HASH = "OBJECT_VALUE_HASH";
   private static String[] schedulerName = new String[]{
      "adssp.xml.schedule.name.adupdate",
      "adssp.xml.schedule.name.dashboard_lockedoutuser",
      "adssp.xml.schedule.name.dashboard_pwdexpireduser",
      "adssp.xml.schedule.name.dashboard_soontoexpireuser"
   };
   private static String[] taskNames = new String[]{
      "reports.name.update_ad_objects", "reports.name.locked_out_reports", "reports.name.pwd_expired_reports", "reports.name.soon_to_expire_reports"
   };
   private static final ArrayList<String> DOMAIN_BASED_SCHEDULERS = new ArrayList<>(
      Arrays.asList("EnrollmentScheduler", "ReportScheduler", "RestrictScheduler", "SoonToExpire")
   );

   public static SchedulerHandler getInstance() {
      if (instance == null) {
         synchronized (SchedulerHandler.class) {
            instance = new SchedulerHandler();
         }
      }

      return instance;
   }

   public static Object updateReportScheduler(HttpServletRequest request, JSONObject scheduleProps) {
      return updateReportScheduler(request, scheduleProps, true);
   }

   public static Object updateReportScheduler(HttpServletRequest request, JSONObject scheduleProps, boolean updateOUs) {
      new Long(-1L);

      Object newSchId;
      try {
         new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), scheduleProps.get("SCHEDULE_NAME"), 0);
         Long scheduleId = scheduleProps.getLong("SCHEDULE_ID");
         Long taskId = scheduleProps.getLong("TASK_ID");
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         newSchId = addSchedule(obj, scheduleProps, taskId);
         if (scheduleProps.has("DOMAINS") && scheduleProps.get("DOMAINS") != null) {
            setSchedulerDomainsAndOUs(request, obj, newSchId, scheduleProps.getJSONArray("DOMAINS"));
         }

         JSONArray reportIds = scheduleProps.optJSONArray("MAPPING_REPORTS");
         if (reportIds != null && reportIds.length() != 0) {
            setSchedulerReportsMapping(reportIds, obj, newSchId);
         }

         JSONArray policyIds = scheduleProps.optJSONArray("MAPPING_POLICIES");
         if (policyIds != null && policyIds.length() != 0) {
            setSchedulerPolicyMapping(policyIds, obj, newSchId);
         }

         Boolean notifyAdmin = scheduleProps.optBoolean("NOTIFY_ADMIN");
         Boolean notifyManager = scheduleProps.optBoolean("NOTIFY_MANAGER");
         if (notifyAdmin || notifyManager) {
            setSchedulerNotification(scheduleProps, obj, newSchId);
         }

         DataObject dO = null;
         String schedulerModule = StringUtil.isEmpty((String)scheduleProps.opt("SCHEDULER_MODULE")) ? "" : scheduleProps.optString("SCHEDULER_MODULE");
         if (DOMAIN_BASED_SCHEDULERS.contains(schedulerModule) && !ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())) {
            String domainName = DomainHandler.getDomainName(AuthUtil.getUserCredential().getLoginId());
            Criteria crit = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleId, 0);
            crit = crit.and(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DOMAIN_NAME"), domainName, 1));
            SelectQuery sq = new SelectQueryImpl(Table.getTable("SSPSchedulerReportOUs"));
            Join join = new Join("SSPSchedulerReportOUs", "SSPSchRepObjects", new String[]{"CONFIG_ID"}, new String[]{"CONFIG_ID"}, 2);
            sq.addJoin(join);
            sq.setCriteria(crit);
            sq.addSelectColumn(Column.getColumn("SSPSchedulerReportOUs", "*"));
            sq.addSelectColumn(Column.getColumn("SSPSchRepObjects", "*"));
            dO = CommonUtil.getPersistence(new boolean[0]).get(sq);
            if (!dO.isEmpty()) {
               Iterator it = dO.getRows("SSPSchedulerReportOUs");

               while (it.hasNext()) {
                  Row row = (Row)it.next();
                  row.set("SCHEDULE_ID", newSchId);
                  dO.updateRow(row);
               }
            }
         }

         deleteScheduler(scheduleId);
         CommonUtil.getPersistence(new boolean[0]).add(obj);
         if (dO != null) {
            CommonUtil.getPersistence(new boolean[0]).add(dO);
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception in updateReportScheduler method :: " + var20.getMessage(), (Throwable)var20);
         newSchId = -1L;
      }

      return newSchId;
   }

   public static Object addSchedule(DataObject obj, JSONObject scheduleProps, Long taskId) {
      Object scheduleId = new Long(-1L);

      try {
         Row scheduleRow = new Row("Schedule");
         scheduleRow.set("SCHEDULE_NAME", scheduleProps.optString("SCHEDULE_NAME", null));
         String desc = scheduleProps.optString("DESCRIPTION", "");
         if (desc.length() > 150) {
            desc = desc.substring(0, 150);
            scheduleProps.put("DESCRIPTION", desc);
         }

         scheduleRow.set("DESCRIPTION", desc);
         obj.addRow(scheduleRow);
         scheduleId = scheduleRow.get("SCHEDULE_ID");
         String unitOfTime = "Hours";
         Long timeOfDay = scheduleProps.optLong("TIME_OF_DAY", 0L);
         Long minOfHour = scheduleProps.optLong("MINS_OF_HOUR", 0L);
         if (minOfHour != null && !minOfHour.equals(0L)) {
            timeOfDay = timeOfDay * 60L + minOfHour;
            unitOfTime = "Minutes";
         }

         String type = scheduleProps.optString("SCHEDULE_TYPE", null);
         if (type.equalsIgnoreCase("hourly")) {
            Row periodicRow = new Row("Periodic");
            periodicRow.set("SCHEDULE_ID", scheduleId);
            periodicRow.set("TIME_PERIOD", timeOfDay);
            periodicRow.set("UNIT_OF_TIME", unitOfTime);
            obj.addRow(periodicRow);
         } else {
            Row calendarRow = new Row("Calendar");
            calendarRow.set("SCHEDULE_ID", scheduleId);
            calendarRow.set("TIME_OF_DAY", timeOfDay);
            calendarRow.set("UNIT_OF_TIME", unitOfTime);
            if (type.equalsIgnoreCase("weekly")) {
               calendarRow.set("DAY_OF_WEEK", scheduleProps.getInt("DAY_OF_WEEK"));
               calendarRow.set("REPEAT_FREQUENCY", "Weekly");
            } else if (type.equalsIgnoreCase("monthly")) {
               calendarRow.set("DATE_OF_MONTH", scheduleProps.getInt("DATE_OF_MONTH"));
               calendarRow.set("REPEAT_FREQUENCY", "Monthly");
            } else {
               calendarRow.set("REPEAT_FREQUENCY", "Daily");
            }

            obj.addRow(calendarRow);
         }

         addScheduledTask(obj, scheduleId, taskId, scheduleProps);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in addSchedule method :: " + var11.getMessage(), (Throwable)var11);
      }

      return scheduleId;
   }

   public static void addScheduledTask(DataObject obj, Object scheduleId, Long taskId, JSONObject scheduleProps) {
      try {
         Row scheduledTask = new Row("Scheduled_Task");
         scheduledTask.set("SCHEDULE_ID", scheduleId);
         scheduledTask.set("TASK_ID", taskId);
         scheduledTask.set("TRANSACTION_TIME", new Integer(-1));
         Boolean skipMissedSchedule = scheduleProps.has("SKIP_MISSED_SCHEDULE") ? scheduleProps.getBoolean("SKIP_MISSED_SCHEDULE") : Boolean.FALSE;
         scheduledTask.set("SKIP_MISSED_SCHEDULE", skipMissedSchedule);
         scheduledTask.set("ADMIN_STATUS", new Integer(3));
         scheduledTask.set("AUDIT_FLAG", true);
         obj.addRow(scheduledTask);
         Row taskInput = new Row("Task_Input");
         taskInput.set("SCHEDULE_ID", scheduleId);
         taskInput.set("TASK_ID", taskId);
         taskInput.set("ADMIN_STATUS", scheduleProps.getInt("ADMIN_STATUS"));
         Long time = ScheduleUtil.calculateNextScheduleTime(obj, new Long(-1L), false);
         taskInput.set("SCHEDULE_TIME", new Timestamp(time));
         obj.addRow(taskInput);
         if (scheduleProps.has("DEFAULT_TASK_PROPS") && !scheduleProps.isNull("DEFAULT_TASK_PROPS")) {
            JSONObject defaultTaskProps = scheduleProps.getJSONObject("DEFAULT_TASK_PROPS");
            defaultTaskProps.put("INSTANCE_ID", taskInput.get("INSTANCE_ID"));
            setDefaultTaskInput(defaultTaskProps, obj);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in addScheduledTask method :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void deleteScheduler(Long scheduleId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 0);
         DBUtil.deleteRow("Schedule", crit);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in deleteScheduler method :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static void deleteScheduler(Long scheduleId, List<String> authorizedDomains) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DOMAIN_NAME"), authorizedDomains.toArray(), 8));
         DBUtil.deleteRow("SSPSchedulerReportOUs", crit);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in deleteScheduler method :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static Long getTaskID(String className) {
      Long taskId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("TaskEngine_Task", "CLASS_NAME"), className, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("TaskEngine_Task", crit);
         Row r = dataObj.getRow("TaskEngine_Task");
         taskId = (Long)r.get("TASK_ID");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getTaskID method :: " + var5.getMessage(), (Throwable)var5);
      }

      return taskId;
   }

   public static void setSchedulerDomainsAndOUs(HttpServletRequest request, DataObject obj, Object scheduleId, JSONArray json) {
      try {
         JSONObject domainProps = new JSONObject(request.getParameter("DOMAIN_PROPS"));
         ArrayList<String> reportIds = new ArrayList<>();
         if (request.getParameter("ACCOUNT_TYPE") != null) {
            StringTokenizer token = new StringTokenizer(request.getParameter("ACCOUNT_TYPE"), ",");

            while (token.hasMoreElements()) {
               reportIds.add((String)token.nextElement());
            }
         }

         for (int i = 0; i < json.length(); i++) {
            String domainName = json.getString(i);
            if (domainProps.has(domainName)) {
               JSONObject domainParams = domainProps.getJSONObject(domainName);
               Row r = new Row("SSPSchedulerReportOUs");
               r.set("SCHEDULE_ID", scheduleId);
               r.set("DOMAIN_NAME", domainName);
               if (domainParams.has("DONT_INHERIT_OUs")) {
                  r.set("DONT_INHERIT_OUS", domainParams.getBoolean("DONT_INHERIT_OUs"));
               }

               obj.addRow(r);
               if (domainParams.has("DOMAIN_SELECTED_OUS_GROUPS")) {
                  JSONObject grpsJson = domainParams.getJSONObject("DOMAIN_SELECTED_OUS_GROUPS");
                  String[] objTypeArr = new String[]{"group", "ou"};

                  for (String objType : objTypeArr) {
                     if (grpsJson.has(objType)) {
                        JSONArray grpObj;
                        if (objType.equalsIgnoreCase("OU")) {
                           JSONObject ouObj = grpsJson.optJSONObject(objType);
                           grpObj = ouObj.optJSONArray("OU_DN_LIST");
                        } else {
                           grpObj = grpsJson.getJSONArray(objType);
                        }

                        ArrayList ouList = com.manageengine.adssp.server.util.CommonUtil.jsonArrayToArrayList(grpObj);

                        for (String object : new HashSet(ouList)) {
                           Row grpRow = new Row("SSPSchRepObjects");
                           grpRow.set("CONFIG_ID", r.get("CONFIG_ID"));
                           grpRow.set("OBJECT_CLASS", objType.toUpperCase());
                           grpRow.set("OBJECT_VALUE", object);
                           grpRow.set("OBJECT_VALUE_HASH", DigestUtils.sha512Hex(object));
                           obj.addRow(grpRow);
                        }
                     }
                  }
               } else if (request.getParameter(domainName + "_OULIST") != null) {
                  String[] ouList = request.getParameterValues(domainName + "_OULIST");

                  for (int j = 0; j < ouList.length; j++) {
                     Row ouRow = new Row("SSPSchRepObjects");
                     ouRow.set("CONFIG_ID", r.get("CONFIG_ID"));
                     ouRow.set("OBJECT_CLASS", "OU");
                     String objectValue = StringUtil.decodeURIComponent(ouList[j]);
                     ouRow.set("OBJECT_VALUE", objectValue);
                     ouRow.set("OBJECT_VALUE_HASH", DigestUtils.sha512Hex(objectValue));
                     obj.addRow(ouRow);
                  }
               } else {
                  Row ouRow = new Row("SSPSchRepObjects");
                  ouRow.set("CONFIG_ID", r.get("CONFIG_ID"));
                  ouRow.set("OBJECT_CLASS", "OU");
                  String objectValue = StringUtil.decodeURIComponent(request.getParameter(domainName));
                  ouRow.set("OBJECT_VALUE", objectValue);
                  ouRow.set("OBJECT_VALUE_HASH", DigestUtils.sha512Hex(objectValue));
                  obj.addRow(ouRow);
               }

               if (reportIds.contains(SERVICE_ACCOUNTS_REP_ID.toString())) {
                  JSONObject compsJson = null;
                  if (domainParams.has("DOMAIN_SELECTED_COMPUTERS")) {
                     compsJson = domainParams.getJSONObject("DOMAIN_SELECTED_COMPUTERS");
                  } else if (!StringUtil.isEmpty(request.getParameter(domainName + "_COMPLIST"))) {
                     String compList = StringUtil.htmlUnescape(request.getParameter(domainName + "_COMPLIST"));
                     compsJson = new JSONObject(URLDecoder.decode(compList, "UTF-8"));
                  }

                  String objTypex = "computer";
                  if (compsJson.has(objTypex)) {
                     JSONArray comObj = compsJson.getJSONArray(objTypex);

                     for (int k = 0; k < comObj.length(); k++) {
                        Row compRow = new Row("SSPSchRepObjects");
                        compRow.set("CONFIG_ID", r.get("CONFIG_ID"));
                        compRow.set("OBJECT_CLASS", objTypex.toUpperCase());
                        String objectValue = StringUtil.decodeURIComponent((String)comObj.get(k));
                        compRow.set("OBJECT_VALUE", objectValue);
                        compRow.set("OBJECT_VALUE_HASH", DigestUtils.sha512Hex(objectValue));
                        obj.addRow(compRow);
                     }
                  }
               }
            }
         }
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "Exception in setSchedulerDomainsAndOUs method :: " + var22.getMessage(), (Throwable)var22);
      }
   }

   public static void setSchedulerReportsMapping(JSONArray reportIds, DataObject obj, Object scheduleId) {
      try {
         for (int i = 0; i < reportIds.length(); i++) {
            Long reportId = (Long)reportIds.get(i);
            Row reportMapRow = new Row("SSPSchedulerReportMapping");
            reportMapRow.set("SCHEDULE_ID", scheduleId);
            reportMapRow.set("REPORT_ID", reportId);
            obj.addRow(reportMapRow);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in setSchedulerReportsMapping method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void setSchedulerPolicyMapping(JSONArray policyIds, DataObject obj, Object scheduleId) {
      try {
         for (int i = 0; i < policyIds.length(); i++) {
            Long policyId = (Long)policyIds.get(i);
            Row policyMapRow = new Row("SSPSchedulerPolicyMapping");
            policyMapRow.set("SCHEDULE_ID", scheduleId);
            policyMapRow.set("POLICY_ID", policyId);
            obj.addRow(policyMapRow);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in setSchedulerPolicyMapping method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void setSchedulerNotification(JSONObject props, DataObject obj, Object scheduleId) {
      try {
         Row r = new Row("SSPSchedulerNotification");

         for (Object object : r.getColumns()) {
            String cName = (String)object;
            Object cVal = props.has(cName) ? props.get(cName) : null;
            if ("SCHEDULE_ID".equals(cName)) {
               cVal = scheduleId;
            }

            if (cVal != null) {
               r.set(cName, cVal);
            }
         }

         obj.addRow(r);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in setSchedulerNotification method :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void setDefaultTaskInput(JSONObject defaultTaskProps, DataObject obj) {
      try {
         Iterator keys = defaultTaskProps.keys();

         while (keys.hasNext()) {
            Row defaultTaskInput = new Row("Default_Task_Input");
            String propertyName = (String)keys.next();
            defaultTaskInput.set("INSTANCE_ID", defaultTaskProps.get("INSTANCE_ID"));
            defaultTaskInput.set("VARIABLE_NAME", propertyName);
            defaultTaskInput.set("VARIABLE_VALUE", defaultTaskProps.get(propertyName));
            obj.addRow(defaultTaskInput);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in setDefaultTaskInput method :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public boolean isSchedulerRunning(String scheduleId, String className) {
      boolean isRunning = false;

      try {
         if (asyncSchedulers.has(scheduleId.toString())) {
            if (className == null || className != null && className.equals("")) {
               Criteria crit = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
               DataObject taskDO = CommonUtil.getPersistence(new boolean[0]).get(new ArrayList<>(Arrays.asList("TaskEngine_Task", "Scheduled_Task")), crit);
               if (!taskDO.isEmpty()) {
                  Row r = taskDO.getRow("TaskEngine_Task");
                  if (r != null) {
                     className = r.get("CLASS_NAME").toString();
                  }
               }
            }

            if (asyncSchedulers.optString(scheduleId.toString(), null).equals(className)) {
               return true;
            }
         }

         this.removeAsyncSchedulerEntry(scheduleId);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in isSchedulerRunning method :: " + var7.getMessage(), (Throwable)var7);
         isRunning = false;
      }

      return isRunning;
   }

   public void removeAsyncSchedulerEntry(String scheduleId) {
      try {
         if (asyncSchedulers.has(scheduleId)) {
            asyncSchedulers.remove(scheduleId);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in removeAsyncSchedulerEntry method :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static JSONObject getSchedulerProps(Long scheduleId, JSONObject props) {
      return getSchedulerProps(scheduleId, props, false);
   }

   public static JSONObject getSchedulerProps(Long scheduleId, JSONObject props, boolean fetchObjectMapping) {
      try {
         fillSchedulerDetails(scheduleId, props);
         fillDefaultTaskInput(scheduleId, props);
         if (fetchObjectMapping) {
            fillSchedulerDomainsAndOUs(scheduleId, props);
         } else {
            fillSchedulerDomainDetails(scheduleId, props);
         }

         fillSchedulerPolicyMapping(scheduleId, props);
         JSONObject inputParams = props.getJSONObject("inputParams");
         String notifyAdmin = inputParams.has("NOTIFY_ADMIN") ? inputParams.optString("NOTIFY_ADMIN", null) : props.optString("NOTIFY_ADMIN", "false");
         String notifyManager = inputParams.has("NOTIFY_MANAGER") ? inputParams.optString("NOTIFY_MANAGER", null) : props.optString("NOTIFY_MANAGER", "false");
         if (!"true".equals(notifyAdmin) && !"true".equals(notifyManager)) {
            Properties mailProp = ServerUtil.getMailServerSettings();
            if (mailProp.get("ADMIN_MAIL_ID") != null) {
               props.put("EMAIL_ID", (String)mailProp.get("ADMIN_MAIL_ID"));
            }
         } else {
            fillSchedulerNotification(scheduleId, props);
         }

         fillSchedulerReportsMapping(scheduleId, props);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getSchedulerProps method :: " + var7.getMessage(), (Throwable)var7);
      }

      return props;
   }

   public static void fillSchedulerDetails(Long scheduleId, JSONObject props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("Schedule", crit);
         Row row = obj.getFirstRow("Schedule");
         props.put("SCHEDULE_NAME", (String)row.get("SCHEDULE_NAME"));
         props.put("DESCRIPTION", (String)row.get("DESCRIPTION"));
         crit = new Criteria(Column.getColumn("Periodic", "SCHEDULE_ID"), scheduleId, 0);
         obj = CommonUtil.getPersistence(new boolean[0]).get("Periodic", crit);
         if (!obj.isEmpty()) {
            row = obj.getFirstRow("Periodic");
            if ("Minutes".equalsIgnoreCase((String)row.get("UNIT_OF_TIME"))) {
               props.put("TIME_OF_DAY", (Long)row.get("TIME_PERIOD") / 60L);
               props.put("MINS_OF_HOUR", (Long)row.get("TIME_PERIOD") % 60L);
            } else {
               props.put("TIME_OF_DAY", row.get("TIME_PERIOD"));
            }

            props.put("SCHEDULE_TYPE", "hourly");
         } else {
            crit = new Criteria(Column.getColumn("Calendar", "SCHEDULE_ID"), scheduleId, 0);
            obj = CommonUtil.getPersistence(new boolean[0]).get("Calendar", crit);
            row = obj.getFirstRow("Calendar");
            if ("Minutes".equalsIgnoreCase((String)row.get("UNIT_OF_TIME"))) {
               props.put("TIME_OF_DAY", (Long)row.get("TIME_OF_DAY") / 60L);
               props.put("MINS_OF_HOUR", (Long)row.get("TIME_OF_DAY") % 60L);
            } else {
               props.put("TIME_OF_DAY", row.get("TIME_OF_DAY"));
            }

            Integer dayOfWeek = (Integer)row.get("DAY_OF_WEEK");
            Integer dateOfMonth = (Integer)row.get("DATE_OF_MONTH");
            if (dayOfWeek != -1) {
               props.put("DAY_OF_WEEK", dayOfWeek);
               props.put("SCHEDULE_TYPE", "weekly");
            } else if (dateOfMonth != -1) {
               props.put("DATE_OF_MONTH", dateOfMonth);
               props.put("SCHEDULE_TYPE", "monthly");
            } else {
               props.put("SCHEDULE_TYPE", "daily");
            }
         }

         crit = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         obj = CommonUtil.getPersistence(new boolean[0]).get("Task_Input", crit);
         if (!obj.isEmpty()) {
            row = obj.getFirstRow("Task_Input");
            props.put("NEXT_SCHEDULE_TIME", (Timestamp)row.get("SCHEDULE_TIME"));
            props.put("ADMIN_STATUS", (Integer)row.get("ADMIN_STATUS"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in fillSchedulerDetails method :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static JSONObject getSchedulerDefaultTaskInputs(Long scheduleId) {
      JSONObject defaultTaskInputValue = new JSONObject();

      try {
         SelectQuery query = new SelectQueryImpl(new Table("Default_Task_Input"));
         query.addJoin(new Join(new Table("Default_Task_Input"), new Table("Task_Input"), new String[]{"INSTANCE_ID"}, new String[]{"INSTANCE_ID"}, 2));
         Criteria crit = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         query.setCriteria(crit);
         query.addSelectColumn(Column.getColumn("Default_Task_Input", "INSTANCE_ID"));
         query.addSelectColumn(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"));
         query.addSelectColumn(Column.getColumn("Default_Task_Input", "VARIABLE_VALUE"));
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(query);
         Iterator it = obj.getRows("Default_Task_Input");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String key = (String)r.get("VARIABLE_NAME");
            String value = (String)r.get("VARIABLE_VALUE");
            defaultTaskInputValue.put(key, value);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getSchedulerDefaultTaskInputs method :: " + var9.getMessage(), (Throwable)var9);
      }

      return defaultTaskInputValue;
   }

   public static void fillDefaultTaskInput(Long scheduleId, JSONObject props) {
      try {
         props.put("inputParams", getSchedulerDefaultTaskInputs(scheduleId));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in fillDefaultTaskInput method :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static void fillSchedulerDomainsAndOUs(Long scheduleId, JSONObject props) {
      try {
         JSONObject inputs = props.getJSONObject("inputParams");
         JSONObject domainDispNames = new JSONObject();
         Long loginId = AuthUtil.getUserCredential() != null ? AuthUtil.getUserCredential().getLoginId() : TechnicianUtil.getDefaultAdminLoginId();
         boolean dashBoardScheduler = inputs != null && inputs.has("UpdateDashBoard") && "true".equals(inputs.get("UpdateDashBoard"));
         JSONArray domainVsDontInheritOUs = getDontInheritOUsList(scheduleId);
         props.put("DOMAIN_VS_DONT_INHERIT_OUS", domainVsDontInheritOUs);
         if (dashBoardScheduler) {
            JSONObject domains = DomainHandler.getConfiguredDomains();
            JSONObject domainVsItems = new JSONObject();
            List<String> domainList = new ArrayList<>();
            Iterator domainIterator = domains.keys();

            while (domainIterator.hasNext()) {
               String distinName = (String)domainIterator.next();
               JSONObject p = (JSONObject)domains.get(distinName);
               String domainName = p.optString("DOMAIN_NAME");
               String defaultNamingContext = p.optString("DEFAULT_NAMING_CONTEXT");
               ArrayList itemList = new ArrayList();
               itemList.add(defaultNamingContext);
               domainVsItems.putOpt(domainName, itemList);
               domainList.add(domainName);
            }

            props.putOpt("DOMAIN_VS_OUS", domainVsItems);
            props.put("SCHEDULED_DOMAINS", domainList);
            return;
         }

         String[] objClsArray = new String[]{"OU", "GROUP", "COMPUTER"};
         String[] keyArray = new String[]{"DOMAIN_VS_OUS", "DOMAIN_VS_GROUPS", "DOMAIN_VS_COMPUTERS"};
         Criteria schCrit = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleId, 0);
         if (!ADSSPRoleHandler.isADSSPUser(loginId)) {
            List<String> authorizedDomains = DomainHandler.getAllowedDomainList(loginId);
            schCrit = schCrit.and(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DOMAIN_NAME"), authorizedDomains.toArray(), 8));
         }

         DataObject sObj = CommonUtil.getPersistence(new boolean[0]).get(new ArrayList<>(Arrays.asList("SSPSchedulerReportOUs", "SSPSchRepObjects")), schCrit);

         for (int i = 0; i < objClsArray.length; i++) {
            JSONObject domainVsItems = new JSONObject();
            List<String> domainList = new ArrayList<>();
            List<String> domainDispList = new ArrayList<>();
            ArrayList itemList = new ArrayList();
            String objClass = objClsArray[i];
            String propKey = keyArray[i];
            if (props.has("GROUP_SELECTION") || !objClass.equalsIgnoreCase("GROUP")) {
               Iterator iterator = sObj.getRows("SSPSchedulerReportOUs");

               while (iterator.hasNext()) {
                  Row r = (Row)iterator.next();
                  String domainName = (String)r.get("DOMAIN_NAME");
                  Criteria c = new Criteria(Column.getColumn("SSPSchRepObjects", "CONFIG_ID"), r.get("CONFIG_ID"), 0);
                  c = c.and(new Criteria(Column.getColumn("SSPSchRepObjects", "OBJECT_CLASS"), objClass, 0, false));
                  Iterator it = sObj.getRows("SSPSchRepObjects", c);

                  while (it.hasNext()) {
                     Row objRow = (Row)it.next();
                     String uniqueId = (String)objRow.get("OBJECT_VALUE");
                     if (!domainList.contains(domainName)) {
                        if (itemList.size() > 0) {
                           domainVsItems.putOpt(domainList.get(domainList.size() - 1), itemList);
                        }

                        domainList.add(domainName);
                        itemList = new ArrayList();
                     }

                     itemList.add(uniqueId);
                  }
               }

               if (itemList.size() > 0) {
                  domainVsItems.putOpt(domainList.get(domainList.size() - 1), itemList);
               }

               props.putOpt(propKey, domainVsItems);
               if (props.has("SCHEDULED_DOMAINS")) {
                  JSONArray domList = props.getJSONArray("SCHEDULED_DOMAINS");

                  for (int j = 0; j < domList.length(); j++) {
                     if (!domainList.contains(domList.get(j))) {
                        if (!domainDispNames.has(domList.getString(j))) {
                           domainDispNames.put(domList.getString(j), DomainHandler.getDomainData("DOMAIN_NAME", domList.getString(j), "DOMAIN_DISPLAY_NAME"));
                        }

                        domainDispList.add(domainDispNames.optString(domList.getString(j), null));
                        domainList.add(domList.getString(j));
                     }
                  }
               }

               props.put("SCHEDULED_DOMAINS", domainList);
               props.put("SCHEDULED_DOMAINS_DISP_NAME", domainDispList);
            }
         }

         JSONObject domainVsComps = props.getJSONObject("DOMAIN_VS_COMPUTERS");
         JSONObject domainVsItemDetails = new JSONObject();
         if (domainVsComps != null) {
            Iterator keys = domainVsComps.keys();

            while (keys.hasNext()) {
               String key = (String)keys.next();
               ArrayList guidList = (ArrayList)domainVsComps.get(key);
               String table = DomainUtil.getDomainComputerTableName(key);
               Criteria crit = new Criteria(Column.getColumn(table, "OBJECT_GUID"), guidList.toArray(new String[guidList.size()]), 8);
               DataObject compDO = CommonUtil.getPersistence(new boolean[0]).get(table, crit);
               if (!compDO.isEmpty()) {
                  Iterator compIterator = compDO.getRows(table);
                  ArrayList computerList = new ArrayList();

                  while (compIterator.hasNext()) {
                     JSONObject itemDetails = new JSONObject();
                     Row compRow = (Row)compIterator.next();
                     itemDetails.put("OBJECT_GUID", (String)compRow.get("OBJECT_GUID"));
                     itemDetails.put("OBJECT_NAME", (String)compRow.get("NAME"));
                     itemDetails.put("OBJECT_CLASS", "computer");
                     computerList.add(itemDetails);
                  }

                  domainVsItemDetails.putOpt(key, computerList);
               }
            }

            props.putOpt("DOMAIN_VS_COMPDETAILS", domainVsItemDetails);
         }

         JSONObject domainVsOus = props.getJSONObject("DOMAIN_VS_OUS");
         JSONObject domainVsOusDetails = new JSONObject();
         Hashtable domainDNMap = new Hashtable();
         if (domainVsOus != null) {
            for (Iterator keys = domainVsOus.keys(); keys.hasNext(); props.putOpt("DOMAIN_VS_OUS_DETAILS", domainVsOusDetails)) {
               String domainName = (String)keys.next();
               if (!domainDNMap.containsKey(domainName)) {
                  String domainDN = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DEFAULT_NAMING_CONTEXT");
                  domainDNMap.put(domainName, domainDN);
               }

               ArrayList ouDNList = (ArrayList)domainVsOus.get(domainName);
               Criteria crit = new Criteria(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"), ouDNList.toArray(new String[ouDNList.size()]), 8);
               DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMOUDetails", crit);
               Iterator iter = obj.getRows("ADSMOUDetails");

               while (iter.hasNext()) {
                  Row row = (Row)iter.next();
                  String ouDN = (String)row.get("DISTINGUISHED_NAME");
                  String ouName = (String)row.get("NAME");
                  String objGUID = (String)row.get("OBJECT_GUID");
                  if (!domainVsOusDetails.has(domainName)) {
                     domainVsOusDetails.putOpt(domainName, new JSONArray());
                  }

                  JSONArray prevList = (JSONArray)domainVsOusDetails.get(domainName);
                  JSONObject jObj = new JSONObject();
                  jObj.put("DISTINGUISHED_NAME", ouDN);
                  jObj.put("NAME", ouName);
                  jObj.put("OBJECT_GUID", objGUID);
                  prevList.put(jObj);
               }

               String domainDN = (String)domainDNMap.get(domainName);
               if (ouDNList.contains(domainDN)) {
                  if (!domainVsOusDetails.has(domainName)) {
                     domainVsOusDetails.putOpt(domainName, new JSONArray());
                  }

                  JSONArray prevList = (JSONArray)domainVsOusDetails.get(domainName);
                  JSONObject jObj = new JSONObject();
                  jObj.put("DISTINGUISHED_NAME", domainDN);
                  jObj.put("OBJECT_GUID", DomainHandler.getDomainGUID(domainName));
                  prevList.put(jObj);
               }
            }
         }

         JSONObject domainVsGroups = props.has("DOMAIN_VS_GROUPS") ? props.getJSONObject("DOMAIN_VS_GROUPS") : null;
         JSONObject domainVsGroupsDetails = new JSONObject();
         if (domainVsGroups != null) {
            Iterator keys = domainVsGroups.keys();

            while (keys.hasNext()) {
               String domainNamex = (String)keys.next();
               String tableName = DomainUtil.getDomainGroupTableName(domainNamex);
               ArrayList groupGUIDList = (ArrayList)domainVsGroups.get(domainNamex);
               Criteria crit = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), groupGUIDList.toArray(new String[groupGUIDList.size()]), 8);
               DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(tableName, crit);
               Iterator iter = obj.getRows(tableName);

               while (iter.hasNext()) {
                  Row row = (Row)iter.next();
                  String objGUID = (String)row.get("OBJECT_GUID");
                  String displayName = (String)row.get("DISPLAY_NAME");
                  if (!domainVsGroupsDetails.has(domainNamex)) {
                     domainVsGroupsDetails.putOpt(domainNamex, new JSONArray());
                  }

                  JSONArray prevList = (JSONArray)domainVsGroupsDetails.get(domainNamex);
                  JSONObject jObj = new JSONObject();
                  jObj.put("DISPLAY_NAME", displayName);
                  jObj.put("OBJECT_GUID", objGUID);
                  prevList.put(jObj);
               }

               props.putOpt("DOMAIN_VS_GROUPS_DETAILS", domainVsGroupsDetails);
            }
         }
      } catch (Exception var30) {
         logger.log(Level.SEVERE, "Exception in fillSchedulerDomainsAndOUs method :: " + var30.getMessage(), (Throwable)var30);
      }
   }

   public static void fillSchedulerPolicyMapping(Long scheduleId, JSONObject props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerPolicyMapping", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPSchedulerPolicyMapping", crit);
         if (!obj.isEmpty()) {
            ArrayList policyIds = new ArrayList();
            Iterator iterator = obj.getRows("SSPSchedulerPolicyMapping");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               policyIds.add((Long)r.get("POLICY_ID"));
            }

            props.put("SCHEDULED_POLICY_IDS", policyIds);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in fillSchedulerPolicyMapping method :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static void fillSchedulerNotification(Long scheduleId, JSONObject props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerNotification", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPSchedulerNotification", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("SSPSchedulerNotification");

            for (Object object : r.getColumns()) {
               String cN = (String)object;
               props.put(cN, r.get(cN));
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in fillSchedulerNotification method :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void fillSchedulerReportsMapping(Long scheduleId, JSONObject props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerReportMapping", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPSchedulerReportMapping", crit);
         if (!obj.isEmpty()) {
            ArrayList repIds = new ArrayList();
            ArrayList repNames = new ArrayList();
            Iterator iterator = obj.getRows("SSPSchedulerReportMapping");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Integer repId = (Integer)r.get("REPORT_ID");
               repIds.add(repId);
               String reportName = ReportHandler.getSSPReportName(repId.toString());
               if (props.has("SCHEDULED_DOMAINS") && !USER_ATTEMPTS_IDS.contains(repId.toString())) {
                  JSONArray domains = (JSONArray)props.get("SCHEDULED_DOMAINS");

                  for (int i = 0; i < domains.length(); i++) {
                     StringBuffer reportAttachName = new StringBuffer(reportName);
                     String domainName = (String)domains.get(i);
                     reportAttachName.append("_").append(domainName);
                     if (props.has("FILE_FORMAT")) {
                        String fileFormat = props.get("FILE_FORMAT").toString().toLowerCase();
                        if (fileFormat.indexOf("csv") != -1) {
                           fileFormat = "csv";
                        }

                        reportAttachName.append(".").append(fileFormat);
                     }

                     repNames.add(reportAttachName.toString());
                  }
               } else {
                  repNames.add(reportName.toString());
               }
            }

            props.put("SCHEDULED_REPORT_IDS", repIds);
            props.put("EXPORT_REPORT_NAMES", repNames);
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in fillSchedulerReportsMapping method :: " + var15.getMessage(), (Throwable)var15);
      }
   }

   public static Integer enableDisable(Long scheduleId) {
      Integer currentStatus = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         Criteria schCrit = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0])
            .get(Arrays.asList("Task_Input", "Scheduled_Task"), Arrays.asList("Task_Input"), (Criteria)null);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("Task_Input", crit);
            currentStatus = (Integer)r.get("ADMIN_STATUS");
            if (currentStatus == 3) {
               currentStatus = 4;
            } else {
               currentStatus = 3;
            }

            SchedulerBean sB = new SchedulerBean();
            sB.setTaskInputAdminStatus((Long)r.get("INSTANCE_ID"), currentStatus);
            Row row = obj.getRow("Scheduled_Task", schCrit);
            sB.setScheduledTaskAdminStatus(scheduleId, (Long)row.get("TASK_ID"), currentStatus);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in enableDisable method :: " + var8.getMessage(), (Throwable)var8);
      }

      return currentStatus;
   }

   public static void disableScheduler(Long scheduleId) {
      long taskId = 0L;

      try {
         taskId = getTaskId(Long.valueOf(scheduleId));
         SchedulerBean sB = new SchedulerBean();
         sB.setScheduledTaskAdminStatus(scheduleId, taskId, 4);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in disableScheduler method :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static long getTaskId(long scheduleId) {
      long taskId = 0L;

      try {
         Criteria c = new Criteria(new Column("TASK_INPUT", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("TASK_INPUT", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("TASK_INPUT");
            taskId = (Long)r.get("TASK_ID");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getTaskId method :: " + var7.getMessage(), (Throwable)var7);
      }

      return taskId;
   }

   public static String getTaskName(long taskId) {
      String taskName = "";

      try {
         Criteria c = new Criteria(new Column("TaskEngine_Task", "TASK_ID"), taskId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("TaskEngine_Task", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("TaskEngine_Task");
            taskName = (String)r.get("TASK_NAME");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getTaskName method :: " + var6.getMessage(), (Throwable)var6);
      }

      return taskName;
   }

   public static Boolean isSchedulerNameExist(Long scheduleId, String scheduleName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), scheduleName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 1));
         DataObject o = CommonUtil.getPersistence(new boolean[0]).get("Schedule", crit);
         if (!o.isEmpty()) {
            return true;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isSchedulerNameExist method :: " + var4.getMessage(), (Throwable)var4);
      }

      return false;
   }

   public String run(Long scheduleId) {
      String status = "success";

      try {
         String className = "";
         Criteria crit = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
         DataObject taskDO = CommonUtil.getPersistence(new boolean[0]).get(new ArrayList<>(Arrays.asList("TaskEngine_Task", "Scheduled_Task")), crit);
         if (!taskDO.isEmpty()) {
            Row r = taskDO.getRow("TaskEngine_Task");
            if (r != null) {
               className = r.get("CLASS_NAME").toString();
            }
         }

         Properties taskProps = new Properties();
         taskProps.setProperty("SCHEDULE_ID", scheduleId.toString());
         if (!className.equals("")) {
            if (!this.isSchedulerRunning(scheduleId.toString(), className)) {
               Scheduler s = (Scheduler)BeanUtil.lookup("Scheduler");
               s.executeAsynchronously(className, 10L, taskProps, (Row)null, new Integer(-1));
               asyncSchedulers.put(scheduleId.toString(), className);
            } else {
               status = "adssp.config.step.scheduler_already_started";
            }
         } else {
            status = "adssp.common.text.failure";
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in run method :: " + var8.getMessage(), (Throwable)var8);
         status = var8.getMessage();
      }

      return status;
   }

   public static void deleteScheduleDomainMapping(Long scheduleId) {
      try {
         CommonUtil.getPersistence(new boolean[0]).delete(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleId, 0));
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in deleteScheduleDomainMapping method :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   public static ArrayList getTaskSchedulers(String varName, String taskName) {
      ArrayList<Properties> scheduleConfigList = new ArrayList<>();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(new Table("Schedule"));
         Join taskInputJoin = new Join("Schedule", "Task_Input", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join calendarJoin = new Join("Schedule", "Calendar", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join periodicJoin = new Join("Schedule", "Periodic", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join schTaskJoin = new Join("Schedule", "Scheduled_Task", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 1);
         Join taskJoin = new Join("Scheduled_Task", "TaskEngine_Task", new String[]{"TASK_ID"}, new String[]{"TASK_ID"}, 1);
         Join defTask = new Join("Task_Input", "Default_Task_Input", new String[]{"INSTANCE_ID"}, new String[]{"INSTANCE_ID"}, 1);
         selQuery.addJoin(taskInputJoin);
         selQuery.addJoin(calendarJoin);
         selQuery.addJoin(periodicJoin);
         selQuery.addJoin(schTaskJoin);
         selQuery.addJoin(taskJoin);
         selQuery.addJoin(defTask);
         selQuery.addSelectColumn(new Column("Schedule", "SCHEDULE_ID"));
         selQuery.addSelectColumn(new Column("Schedule", "SCHEDULE_NAME"));
         selQuery.addSelectColumn(new Column("Schedule", "DESCRIPTION"));
         selQuery.addSelectColumn(new Column("Calendar", "TIME_OF_DAY"));
         selQuery.addSelectColumn(new Column("Calendar", "DAY_OF_WEEK"));
         selQuery.addSelectColumn(new Column("Calendar", "DATE_OF_MONTH"));
         selQuery.addSelectColumn(new Column("Calendar", "REPEAT_FREQUENCY"));
         selQuery.addSelectColumn(new Column("Periodic", "TIME_PERIOD"));
         selQuery.addSelectColumn(new Column("Scheduled_Task", "ADMIN_STATUS"));
         selQuery.addSelectColumn(new Column("Scheduled_Task", "TASK_ID"));
         selQuery.addSelectColumn(new Column("TaskEngine_Task", "TASK_NAME"));
         selQuery.addSelectColumn(new Column("Default_Task_Input", "VARIABLE_VALUE"));
         selQuery.addSelectColumn(new Column("Periodic", "UNIT_OF_TIME"));
         selQuery.addSelectColumn(new Column("Calendar", "UNIT_OF_TIME"));
         Criteria crit = new Criteria(new Column("Default_Task_Input", "VARIABLE_NAME"), varName, 0);
         Criteria criteria = crit.and(new Criteria(new Column("TaskEngine_Task", "TASK_NAME"), taskName, 0));
         selQuery.setCriteria(criteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(selQuery, connection);

         while (dataSet.next()) {
            Properties taskProps = new Properties();
            taskProps.put("SCHEDULE_ID", (Long)dataSet.getValue("SCHEDULE_ID"));
            taskProps.put("SCHEDULE_NAME", (String)dataSet.getValue("SCHEDULE_NAME"));
            taskProps.put("DESCRIPTION", (String)dataSet.getValue("DESCRIPTION"));
            taskProps.put("TASK_ID", (Long)dataSet.getValue("TASK_ID"));
            HashMap prop = new HashMap();
            prop.put("DAY_OF_WEEK", (Integer)dataSet.getValue("DAY_OF_WEEK"));
            prop.put("DATE_OF_MONTH", (Integer)dataSet.getValue("DATE_OF_MONTH"));
            Long timePeriod = (Long)dataSet.getValue("TIME_PERIOD");
            prop.put("TIME_PERIOD", timePeriod);
            if (timePeriod != null && timePeriod != -1L) {
               prop.put("SCHEDULE_TYPE", "Hourly");
               if ("Minutes".equalsIgnoreCase((String)dataSet.getValue(13))) {
                  prop.put("TIME_PERIOD", (Long)dataSet.getValue("TIME_PERIOD") / 60L);
                  prop.put("HOURLY_MINS_OF_HOUR", (Long)dataSet.getValue("TIME_PERIOD") % 60L);
               } else {
                  prop.put("TIME_PERIOD", (Long)dataSet.getValue("TIME_PERIOD"));
               }
            } else {
               prop.put("SCHEDULE_TYPE", (String)dataSet.getValue("REPEAT_FREQUENCY"));
               if ("Minutes".equalsIgnoreCase((String)dataSet.getValue(14))) {
                  prop.put("TIME_OF_DAY", (Long)dataSet.getValue("TIME_OF_DAY") / 60L);
                  prop.put("MINS_OF_HOUR", (Long)dataSet.getValue("TIME_OF_DAY") % 60L);
               } else {
                  prop.put("TIME_OF_DAY", (Long)dataSet.getValue("TIME_OF_DAY"));
               }
            }

            taskProps.put("SCHEDULED_AT", prop);
            taskProps.put("SCHEDULE_STATUS", (Integer)dataSet.getValue("ADMIN_STATUS"));
            String backupLocation = (String)dataSet.getValue("VARIABLE_VALUE");
            if (backupLocation == null) {
               backupLocation = new File(System.getProperty("server.home")).getAbsolutePath();
               backupLocation = backupLocation.replaceFirst("\\\\bin\\\\..", "\\\\Backup");
            }

            backupLocation = FileUtil.maskInstallationDirectory(backupLocation);
            taskProps.put("BACKUP_LOCATION", backupLocation);
            scheduleConfigList.add(taskProps);
         }
      } catch (Exception var35) {
         logger.log(Level.SEVERE, "Exception in getTaskSchedulers method :: " + var35.getMessage(), (Throwable)var35);
      } finally {
         try {
            if (connection != null) {
               try {
                  connection.close();
               } catch (Exception var33) {
                  logger.log(Level.SEVERE, "Exception in getTaskSchedulers method :: " + var33.getMessage(), (Throwable)var33);
               }
            }

            if (dataSet != null) {
               try {
                  dataSet.close();
               } catch (Exception var32) {
                  logger.log(Level.SEVERE, "Exception in getTaskSchedulers method :: " + var32.getMessage(), (Throwable)var32);
               }
            }
         } catch (Exception var34) {
            logger.log(Level.SEVERE, "Exception in getTaskSchedulers method :: " + var34.getMessage(), (Throwable)var34);
         }
      }

      return scheduleConfigList;
   }

   public static String makeDirectory(String scheduleName, String filePath) {
      String dir = "";

      try {
         Long time = System.currentTimeMillis();
         Date date = new Date(time);
         String dateFormat = "MMMddyyyy";
         String timeFormat = "hh-mm-ss-SSS";
         SimpleDateFormat simpleDateFormat = new SimpleDateFormat(dateFormat);
         String formattedCurrentDate = simpleDateFormat.format(date);
         SimpleDateFormat simpleTimeFormat = new SimpleDateFormat(timeFormat);
         String formattedCurrentTime = simpleTimeFormat.format(date);
         scheduleName = scheduleName.replaceAll(" ", "");
         String tempDir = "reports" + File.separator + formattedCurrentDate + File.separator + scheduleName + formattedCurrentTime;
         dir = filePath + File.separator + tempDir;
         File f = new File(dir);
         if (!f.exists()) {
            boolean isCustomDirCreated = f.mkdirs();
            if (!isCustomDirCreated) {
               dir = ".." + File.separator + "audit-data" + File.separator + tempDir;
               f = new File(dir);
               if (!f.exists()) {
                  f.mkdirs();
               }
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in makeDirectory method :: " + var14.getMessage(), (Throwable)var14);
      }

      return dir;
   }

   public static void updateScheduleStatus(String domName, Long scheduleId, String statusMsg) {
      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row r = new Row("SSPSchedulerReportOUs");
         r.set("SCHEDULE_ID", scheduleId);
         r.set("DOMAIN_NAME", domName);
         r.set("LAST_SCHEDULE_STATUS", statusMsg);
         dObj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(dObj);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in updateScheduleStatus method :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static void populateTaskSchedulers(String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPASConfiguration", "AGENT_ID"), null, 1);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("SSPASConfiguration", crit);
         if (!dObj.isEmpty()) {
            return;
         }

         logger.log(Level.INFO, "Populating the values for TaskScheduler");
         String[] schedulerNames = new String[]{
            "adssp.configuration.admin_tools.gina_install_scheduler_title", "adssp.configuration.admin_tools.gina_custom_scheduler_title"
         };

         for (String schedulerName : schedulerNames) {
            Criteria criter = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0);
            DataObject schObj = CommonUtil.getPersistence(new boolean[0]).get("Schedule", criter);
            if (!schObj.isEmpty()) {
               Row sr = schObj.getFirstRow("Schedule");
               Row cR = new Row("SSPASConfiguration");
               cR.set("SCHEDULE_ID", (Long)sr.get("SCHEDULE_ID"));
               dObj.addRow(cR);
            }
         }

         populateASCustomValues();
         CommonUtil.getPersistence(new boolean[0]).add(dObj);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in populateTaskSchedulers method ::" + var12.getMessage(), (Throwable)var12);
      }
   }

   public static void populateASCustomValues() {
      try {
         Long agentId = -1L;
         DataObject dObj = CommonUtil.getPersistence(new boolean[0])
            .get("SSPASCustomValues", new Criteria(Column.getColumn("SSPASCustomValues", "AGENT_ID"), agentId, 0));
         if (dObj.isEmpty()) {
            logger.log(Level.INFO, "Adding the Default server name, port name, protocol, Frame text, custom text etc., to the table SSPASCustomValues");
            Row customRow = new Row("SSPASCustomValues");
            customRow.set("AGENT_ID", agentId);
            customRow.set("FRAME_TEXT", "adssp.config.management.gina_custom.def_frame_text");
            customRow.set("BUTTON_TEXT", "adssp.config.management.gina_custom.def_button_text");
            customRow.set("SHOW_ADSSP_TILE", "true");
            customRow.set("SHOW_SELECTED_TILE", "true");
            dObj.addRow(customRow);
            CommonUtil.getPersistence(new boolean[0]).add(dObj);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in populateASCustomValues method :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static void populateDashBoardScheduler(String domainName, Long loginId) {
      try {
         Properties p = DomainHandler.getConfiguredValues(domainName, loginId);
         String dn = (String)p.get("DEFAULT_NAMING_CONTEXT");

         for (int i = 0; i < taskNames.length; i++) {
            String scheduleName = schedulerName[i];
            Criteria criter = new Criteria(new Column("Schedule", "SCHEDULE_NAME"), scheduleName, 0);
            DataObject schObj = CommonUtil.getPersistence(new boolean[0]).get("Schedule", criter);
            if (!schObj.isEmpty()) {
               Row sr = schObj.getFirstRow("Schedule");
               Long scheduleId = (Long)sr.get("SCHEDULE_ID");
               Criteria c = new Criteria(new Column("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleId, 0);
               c = c.and(new Criteria(new Column("SSPSchedulerReportOUs", "DOMAIN_NAME"), "", 1));
               DataObject dob = CommonUtil.getPersistence(new boolean[0]).get("SSPSchedulerReportOUs", c);
               if (dob.isEmpty()) {
                  enableDashBoardScheduler(taskNames[i], scheduleName);
               }

               Criteria cri = new Criteria(new Column("SSPSchedulerReportOUs", "DOMAIN_NAME"), domainName, 0);
               Iterator itr = dob.getRows("SSPSchedulerReportOUs", cri);
               if (!itr.hasNext()) {
                  logger.log(Level.INFO, "Updating the SSPSchedulerReportOUs table for the scheduler :" + scheduleName);
                  DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
                  Row ur = new Row("SSPSchedulerReportOUs");
                  ur.set("SCHEDULE_ID", scheduleId);
                  ur.set("DOMAIN_NAME", domainName);
                  dObj.addRow(ur);
                  Row r = new Row("SSPSchRepObjects");
                  r.set("CONFIG_ID", ur.get("CONFIG_ID"));
                  r.set("OBJECT_CLASS", "OU");
                  r.set("OBJECT_VALUE", dn);
                  r.set("OBJECT_VALUE_HASH", DigestUtils.sha512Hex(dn));
                  dObj.addRow(r);
                  CommonUtil.getPersistence(new boolean[0]).add(dObj);
               }
            }
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception in populateDashBoardScheduler method :: " + var17.getMessage(), (Throwable)var17);
      }
   }

   public static void enableDashBoardScheduler(String taskName, String scheduleName) {
      try {
         Scheduler scheduler = (Scheduler)BeanUtil.lookup("Scheduler");
         int status = scheduler.getScheduledTaskAdminStatus(scheduleName, taskName);
         logger.log(Level.INFO, "Schedule Status :::" + status);
         if (status == 4) {
            Criteria c = new Criteria(new Column("Schedule", "SCHEDULE_NAME"), scheduleName, 0);
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("Schedule", c);
            if (!dataObj.isEmpty()) {
               Row schRow = dataObj.getFirstRow("Schedule");
               Long scheduleId = (Long)schRow.get("SCHEDULE_ID");
               Criteria crit = new Criteria(new Column("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
               DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("Scheduled_Task", crit);
               if (!dObj.isEmpty()) {
                  Row r = dObj.getFirstRow("Scheduled_Task");
                  r.set("ADMIN_STATUS", new Integer(3));
                  dObj.updateRow(r);
                  CommonUtil.getPersistence(new boolean[0]).update(dObj);
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in enableDashBoardScheduler method :: " + var11.getMessage(), (Throwable)var11);
      }
   }

   public static JSONObject updateScheduler(JSONObject scheduleDetails) throws Exception {
      JSONObject resProp = new JSONObject();

      try {
         Long scheduleId = -1L;
         Long nextScheduleTime = -1L;
         Criteria crit = new Criteria(new Column("Schedule", "SCHEDULE_NAME"), scheduleDetails.optString("SCHEDULE_NAME", null), 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("Schedule", crit);
         if (!obj.isEmpty()) {
            Row scheduleRow = obj.getFirstRow("Schedule");
            scheduleId = (Long)scheduleRow.get("SCHEDULE_ID");
            JSONObject defaultInputParams = scheduleDetails.has("inputParams") ? scheduleDetails.getJSONObject("inputParams") : null;
            Criteria calendarCriteria = new Criteria(new Column("Calendar", "SCHEDULE_ID"), scheduleId, 0);
            Criteria periodCriteria = new Criteria(new Column("Periodic", "SCHEDULE_ID"), scheduleId, 0);
            DataObject calendarObj = CommonUtil.getPersistence(new boolean[0]).get("Calendar", calendarCriteria);
            DataObject periodObj = CommonUtil.getPersistence(new boolean[0]).get("Periodic", periodCriteria);
            String scheduleType = scheduleDetails.optString("SCHEDULE_TYPE", null);
            logger.log(Level.INFO, "Scheduler Name : " + scheduleDetails.optString("SCHEDULE_NAME", null) + ", Scheduler Type : " + scheduleType);
            String unitOfTime = "Hours";
            Long timeOfDay = scheduleDetails.getLong("TIME_OF_DAY");
            if ("Hourly".equalsIgnoreCase(scheduleType)) {
               CommonUtil.getPersistence(new boolean[0]).delete(calendarCriteria);
               Long minOfHour = scheduleDetails.optLong("MINS_OF_HOUR", scheduleDetails.optLong("HOURLY_MINS_OF_HOUR", -1L));
               if (!minOfHour.equals(-1L)) {
                  unitOfTime = "Minutes";
                  timeOfDay = timeOfDay * 60L + minOfHour;
                  scheduleDetails.put("TIME_OF_DAY", timeOfDay);
               }

               if (periodObj.isEmpty()) {
                  Row r = new Row("Periodic");
                  r.set("SCHEDULE_ID", scheduleId);
                  r.set("UNIT_OF_TIME", unitOfTime);
                  r.set("TIME_PERIOD", scheduleDetails.getLong("TIME_OF_DAY"));
                  periodObj.addRow(r);
               } else {
                  Row r = periodObj.getFirstRow("Periodic");
                  r.set("UNIT_OF_TIME", unitOfTime);
                  r.set("TIME_PERIOD", scheduleDetails.getLong("TIME_OF_DAY"));
                  periodObj.updateRow(r);
               }

               nextScheduleTime = updateTime(periodObj, scheduleId, defaultInputParams);
               CommonUtil.getPersistence(new boolean[0]).update(periodObj);
            } else {
               Long minOfHourx = scheduleDetails.optLong("MINS_OF_HOUR", 0L);
               if (minOfHourx != null && !minOfHourx.equals(0L)) {
                  timeOfDay = timeOfDay * 60L + minOfHourx;
                  unitOfTime = "Minutes";
               }

               Integer dayOfWeek = scheduleDetails.optInt("DAY_OF_WEEK");
               Integer dateOfMonth = scheduleDetails.optInt("DATE_OF_MONTH");
               CommonUtil.getPersistence(new boolean[0]).delete(periodCriteria);
               if (calendarObj.isEmpty()) {
                  Row r = new Row("Calendar");
                  r.set("SCHEDULE_ID", scheduleId);
                  r.set("UNIT_OF_TIME", unitOfTime);
                  r.set("REPEAT_FREQUENCY", scheduleType);
                  r.set("TIME_OF_DAY", timeOfDay);
                  fillCalendarProperties(scheduleType, dayOfWeek, dateOfMonth, r);
                  calendarObj.addRow(r);
               } else {
                  Row r = calendarObj.getFirstRow("Calendar");
                  r.set("REPEAT_FREQUENCY", scheduleType);
                  r.set("TIME_OF_DAY", timeOfDay);
                  r.set("UNIT_OF_TIME", unitOfTime);
                  fillCalendarProperties(scheduleType, dayOfWeek, dateOfMonth, r);
                  calendarObj.updateRow(r);
               }

               nextScheduleTime = updateTime(calendarObj, scheduleId, defaultInputParams);
               CommonUtil.getPersistence(new boolean[0]).update(calendarObj);
            }

            Criteria c = new Criteria(new Column("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
            DataObject schTaskObj = CommonUtil.getPersistence(new boolean[0]).get("Scheduled_Task", c);
            if (!schTaskObj.isEmpty()) {
               Row schTaskRow = schTaskObj.getFirstRow("Scheduled_Task");
               Integer adminStatus = (Integer)schTaskRow.get("ADMIN_STATUS");
               if (adminStatus == 4) {
                  SchedulerBean sB = new SchedulerBean();
                  sB.setScheduledTaskAdminStatus(scheduleId, getTaskId(scheduleId), 3);
               }
            }

            Criteria cr = new Criteria(new Column("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
            DataObject taskInputObj = CommonUtil.getPersistence(new boolean[0]).get("Task_Input", cr);
            if (!taskInputObj.isEmpty()) {
               Row taskInputRow = taskInputObj.getFirstRow("Task_Input");
               Integer adminStatus = (Integer)taskInputRow.get("ADMIN_STATUS");
               if (adminStatus == 4) {
                  SchedulerBean sB = new SchedulerBean();
                  sB.setTaskInputAdminStatus(getInstanceId(scheduleId), 3);
               }
            }
         }

         return resProp;
      } catch (DataAccessException var23) {
         logger.log(Level.SEVERE, " :: Exception in updateScheduler method :: " + var23.getMessage(), (Throwable)var23);
         throw new Exception("DB Exception occured");
      }
   }

   public static Long updateTime(DataObject dObj, Long scheduleId, JSONObject defaultInputParams) {
      Long nextScheduleTime = -1L;

      try {
         DataObject taskInputObj = CommonUtil.getPersistence(new boolean[0])
            .get("Task_Input", new Criteria(new Column("Task_Input", "SCHEDULE_ID"), scheduleId, 0));
         if (!taskInputObj.isEmpty()) {
            Row taskInputRow = taskInputObj.getFirstRow("Task_Input");
            Long instanceId = (Long)taskInputRow.get("INSTANCE_ID");
            Date prevTime = (Date)taskInputRow.get("SCHEDULE_TIME");
            nextScheduleTime = ScheduleUtil.calculateNextScheduleTime(dObj, -1L, false);
            logger.log(Level.INFO, "New Time : " + new Timestamp(nextScheduleTime));
            taskInputRow.set("SCHEDULE_TIME", new Timestamp(nextScheduleTime));
            taskInputObj.updateRow(taskInputRow);
            CommonUtil.getPersistence(new boolean[0]).update(taskInputObj);
            if (defaultInputParams != null) {
               Iterator keysIterator = defaultInputParams.keys();

               while (keysIterator.hasNext()) {
                  String key = (String)keysIterator.next();
                  String value = (String)defaultInputParams.get(key);
                  Criteria criter = new Criteria(new Column("Default_Task_Input", "INSTANCE_ID"), instanceId, 0);
                  criter = criter.and(new Criteria(new Column("Default_Task_Input", "VARIABLE_NAME"), key, 0));
                  DataObject defaultTIObj = CommonUtil.getPersistence(new boolean[0]).get("Default_Task_Input", criter);
                  Row defaultTIRow = defaultTIObj.getFirstRow("Default_Task_Input");
                  defaultTIRow.set("VARIABLE_VALUE", value);
                  defaultTIObj.updateRow(defaultTIRow);
                  CommonUtil.getPersistence(new boolean[0]).update(defaultTIObj);
               }
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in updateTime method :: " + var14.getMessage(), (Throwable)var14);
      }

      return nextScheduleTime;
   }

   public static void fillCalendarProperties(String scheduleType, Integer dayOfWeek, Integer dateOfMonth, Row r) {
      try {
         if ("Daily".equalsIgnoreCase(scheduleType)) {
            r.set("DAY_OF_WEEK", -1);
            r.set("DATE_OF_MONTH", -1);
         } else if ("Weekly".equalsIgnoreCase(scheduleType)) {
            r.set("DAY_OF_WEEK", dayOfWeek);
            r.set("DATE_OF_MONTH", -1);
         } else if ("Monthly".equalsIgnoreCase(scheduleType)) {
            r.set("DAY_OF_WEEK", -1);
            r.set("DATE_OF_MONTH", dateOfMonth);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in fillCalendarProperties method :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static ArrayList getDefaultSchedulerProps() {
      return getSchedulerProps(schedulerName);
   }

   public static Properties getSchedulerProps(String schedulerName) {
      String[] schedulersName = new String[]{schedulerName};
      return (Properties)getSchedulerProps(schedulersName).get(0);
   }

   public static ArrayList getSchedulerProps(String[] schedulersName) {
      ArrayList<Properties> scheduleList = new ArrayList<>();

      try {
         String[] tableNames = new String[]{"ADSMDomainConfiguration", "SSPSchedulerReportOUs"};
         List<String> tableList = Arrays.asList(tableNames);
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         DataObject dO = CommonUtil.getPersistence(new boolean[0])
            .get(QueryConstructor.get(tableList, isLeftJoins, DomainUtil.getCriteriaForLicensedDomains()));
         String domainName = "";
         ArrayList domainList = new ArrayList();
         ArrayList domDisplayList = new ArrayList();
         Iterator itr = dO.getRows("ADSMDomainConfiguration");

         while (itr.hasNext()) {
            Row r = (Row)itr.next();
            String domDisplayName = (String)r.get("DOMAIN_DISPLAY_NAME");
            if (!domainName.equals("")) {
               domainName = domainName + ", ";
            }

            domainName = domainName + domDisplayName;
            domDisplayList.add(domDisplayName);
            domainList.add((String)r.get("DOMAIN_NAME"));
         }

         String[] schTables = new String[]{"Schedule", "Calendar", "Periodic", "Scheduled_Task", "Task_Input", "Default_Task_Input"};
         List<String> schTableList = Arrays.asList(schTables);
         isLeftJoins = new boolean[schTableList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulersName, 8);
         SelectQuery sq = QueryConstructor.get(schTableList, isLeftJoins, crit);
         sq.addSortColumn(new SortColumn(Column.getColumn("Schedule", "SCHEDULE_ID"), true));
         DataObject schObj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         Iterator itrx = schObj.getRows("Schedule");

         while (itrx.hasNext()) {
            Properties p = new Properties();
            Row r = (Row)itrx.next();
            ArrayList statusList = new ArrayList();
            p.put("SCHEDULE_NAME", (String)r.get("SCHEDULE_NAME"));
            Long scheduleId = (Long)r.get("SCHEDULE_ID");
            p.put("SCHEDULE_ID", scheduleId);
            long scheduleTime = ((Date)schObj.getValue(
                  "Task_Input", "SCHEDULE_TIME", new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0)
               ))
               .getTime();
            p.put("SCHEDULE_TIME", scheduleTime);
            HashMap prop = new HashMap();
            Row calRow = schObj.getRow("Calendar", new Criteria(Column.getColumn("Calendar", "SCHEDULE_ID"), scheduleId, 0));
            if (calRow != null) {
               prop.put("TIME_OF_DAY", (Long)calRow.get("TIME_OF_DAY"));
               prop.put("C_UNIT_OF_TIME", (String)calRow.get("UNIT_OF_TIME"));
               prop.put("DAY_OF_WEEK", (Integer)calRow.get("DAY_OF_WEEK"));
               prop.put("DATE_OF_MONTH", (Integer)calRow.get("DATE_OF_MONTH"));
            }

            prop.put(
               "P_UNIT_OF_TIME", (String)schObj.getValue("Periodic", "UNIT_OF_TIME", new Criteria(Column.getColumn("Periodic", "SCHEDULE_ID"), scheduleId, 0))
            );
            Long timePeriod = (Long)schObj.getValue("Periodic", "TIME_PERIOD", new Criteria(Column.getColumn("Periodic", "SCHEDULE_ID"), scheduleId, 0));
            prop.put("TIME_PERIOD", timePeriod);
            if (timePeriod != null && timePeriod != -1L) {
               prop.put("SCHEDULE_TYPE", "Hourly");
               if ("Minutes".equalsIgnoreCase((String)prop.get("P_UNIT_OF_TIME"))) {
                  prop.put("CUSTOM_TIME_PERIOD", timePeriod / 60L);
                  prop.put("HOURLY_MINS_OF_HOUR", timePeriod % 60L);
               } else {
                  prop.put("CUSTOM_TIME_PERIOD", timePeriod);
               }
            } else if (calRow != null) {
               prop.put("SCHEDULE_TYPE", (String)calRow.get("REPEAT_FREQUENCY"));
               if ("Minutes".equalsIgnoreCase((String)prop.get("C_UNIT_OF_TIME"))) {
                  prop.put("CUSTOM_TIME_OF_DAY", (Long)calRow.get("TIME_OF_DAY") / 60L);
                  prop.put("MINS_OF_HOUR", (Long)calRow.get("TIME_OF_DAY") % 60L);
               } else {
                  prop.put("CUSTOM_TIME_OF_DAY", (Long)calRow.get("TIME_OF_DAY"));
               }
            }

            p.put("SCHEDULED_AT", prop);
            Long instanceId = (Long)schObj.getValue("Task_Input", "INSTANCE_ID", new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0));
            Hashtable ht = new Hashtable();
            Iterator ite = schObj.getRows("Default_Task_Input", new Criteria(Column.getColumn("Default_Task_Input", "INSTANCE_ID"), instanceId, 0));

            while (ite.hasNext()) {
               Row defaultRow = (Row)ite.next();
               String key = (String)defaultRow.get("VARIABLE_NAME");
               String value = (String)defaultRow.get("VARIABLE_VALUE");
               ht.put(key, value);
            }

            p.put("inputParams", ht);
            Integer adminStatus = (Integer)schObj.getValue(
               "Scheduled_Task", "ADMIN_STATUS", new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0)
            );
            p.put("ADMIN_STATUS", Integer.compare(adminStatus, ADMIN_STATUS_ENABLED) == 0 ? "ENABLED" : "DISABLED");

            for (int i = 0; i < domainList.size(); i++) {
               Criteria schCrit = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DOMAIN_NAME"), domainList.get(i), 0);
               schCrit = schCrit.and(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleId, 0));
               Row schRow = dO.getRow("SSPSchedulerReportOUs", schCrit);
               String statusValue = "";
               if (schRow != null && schRow.get("LAST_SCHEDULE_STATUS") != null) {
                  statusValue = (String)schRow.get("LAST_SCHEDULE_STATUS");
               }

               Hashtable errMap = new Hashtable();
               errMap.put(domDisplayList.get(i), statusValue);
               statusList.add(errMap);
            }

            p.put("LAST_STATUS", statusList);
            p.put("DOMAIN_NAME", domainName);
            scheduleList.add(p);
         }
      } catch (Exception var32) {
         logger.log(Level.SEVERE, "Exception in getSchedulerProps method :: " + var32.getMessage(), (Throwable)var32);
      }

      logger.log(Level.INFO, "Returning the schedule list ::: " + scheduleList);
      return scheduleList;
   }

   public static void setTaskInputAdminStatus(String schedulerName, int status) {
      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("Schedule");
         tableList.add("Scheduled_Task");
         tableList.add("Task_Input");
         Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0);
         DataObject tasks = CommonUtil.getPersistence(new boolean[0]).get(tableList, c);
         if (!tasks.isEmpty() && tasks.size("Task_Input") == 1) {
            Row r = tasks.getRow("Task_Input");
            r.set("ADMIN_STATUS", status);
            tasks.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(tasks);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in setTaskInputAdminStatus method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static int getTaskInputAdminStatus(String schedulerName) {
      int status = -1;

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("Schedule");
         tableList.add("Scheduled_Task");
         tableList.add("Task_Input");
         Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0);
         DataObject tasks = CommonUtil.getPersistence(new boolean[0]).get(tableList, c);
         if (!tasks.isEmpty() && tasks.size("Task_Input") == 1) {
            Row r = tasks.getRow("Task_Input");
            status = (Integer)r.get("ADMIN_STATUS");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getTaskInputAdminStatus method :: " + var6.getMessage(), (Throwable)var6);
      }

      return status;
   }

   public static Object createDomainSchedule(String domainName, Long taskId, JSONObject scheduleProps, String configTable) {
      Object scheduleId = null;

      try {
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         scheduleId = addSchedule(obj, scheduleProps, taskId);
         Row r = new Row(configTable);
         r.set("SCHEDULE_ID", scheduleId);
         r.set("DOMAIN_NAME", domainName);
         obj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(obj);
         logger.log(Level.INFO, "New domain schedule " + scheduleId + " created for the domain " + domainName);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in createDomainSchedule method :: " + var7.getMessage(), (Throwable)var7);
      }

      return scheduleId;
   }

   public static Long getTaskIDByName(String taskName) {
      Long taskId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("TaskEngine_Task", "TASK_NAME"), taskName, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("TaskEngine_Task", crit);
         Row r = dataObj.getRow("TaskEngine_Task");
         taskId = (Long)r.get("TASK_ID");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getTaskIDByName method :: " + var5.getMessage(), (Throwable)var5);
      }

      return taskId;
   }

   public static JSONArray getDontInheritOUsList(long schId) {
      JSONArray domainlist = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), schId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DONT_INHERIT_OUS"), true, 0));
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPSchedulerReportOUs", crit);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("SSPSchedulerReportOUs");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               domainlist.put((String)r.get("DOMAIN_NAME"));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getDontInheritOUsList method :: " + var7.getMessage(), (Throwable)var7);
      }

      return domainlist;
   }

   public static String getScheduledTimeFormat(HttpServletRequest request, HashMap prop) {
      String scheduledAt = "";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long timeOfDay = (Long)prop.get("TIME_OF_DAY");
         Integer dayOfWeek = (Integer)prop.get("DAY_OF_WEEK");
         Integer dateOfMonth = (Integer)prop.get("DATE_OF_MONTH");
         String repeatFreq = (String)prop.get("SCHEDULE_TYPE");
         String unitOfTimeP = (String)prop.get("P_UNIT_OF_TIME");
         String unitOfTimeC = (String)prop.get("C_UNIT_OF_TIME");
         Long timePeriod = (Long)prop.get("TIME_PERIOD");
         Long minutes = prop.get("MINS_OF_HOUR") == null ? 0L : (Long)prop.get("MINS_OF_HOUR");
         if (timePeriod == null) {
            timePeriod = timeOfDay;
         }

         if ("Hourly".equalsIgnoreCase(repeatFreq)) {
            if ("Minutes".equalsIgnoreCase(unitOfTimeP)) {
               minutes = timePeriod % 60L;
               timePeriod = timePeriod / 60L;
            }
         } else if ("Minutes".equalsIgnoreCase(unitOfTimeC)) {
            minutes = timeOfDay % 60L;
            timeOfDay = timeOfDay / 60L;
         }

         if ("Hourly".equalsIgnoreCase(repeatFreq)) {
            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.hourly_status.txt"), timePeriod, minutes);
         }

         if ("Daily".equalsIgnoreCase(repeatFreq)) {
            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.daily_status.txt"), timeOfDay, minutes);
         }

         if ("Weekly".equalsIgnoreCase(repeatFreq)) {
            String dayOfWeekVal = "";
            switch (dayOfWeek) {
               case 1:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.sunday");
                  break;
               case 2:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.monday");
                  break;
               case 3:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.tuesday");
                  break;
               case 4:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.wednesday");
                  break;
               case 5:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.thursday");
                  break;
               case 6:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.friday");
                  break;
               case 7:
                  dayOfWeekVal = rb.getString("adssp.admin.common.text.saturday");
            }

            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.weekly_status.txt"), dayOfWeekVal, timeOfDay, minutes);
         }

         if ("Monthly".equalsIgnoreCase(repeatFreq)) {
            return MessageFormat.format(rb.getString("adssp.admin.schedulelists.monthly_status.txt"), dateOfMonth.toString(), timeOfDay, minutes);
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in getScheduledTimeFormat method :: " + var13.getMessage(), (Throwable)var13);
      }

      return scheduledAt;
   }

   public static String changeAdminStatus(String scheduleId) {
      String image = "";
      long taskId = 0L;

      try {
         SchedulerBean sB = new SchedulerBean();
         taskId = getTaskId(Long.valueOf(scheduleId));
         int adminStatus = getAdminStatus(Long.valueOf(scheduleId));
         if (adminStatus == 3) {
            sB.setScheduledTaskAdminStatus(Long.valueOf(scheduleId), taskId, 4);
            image = "disableIcon";
         } else if (adminStatus == 4) {
            sB.setScheduledTaskAdminStatus(Long.valueOf(scheduleId), taskId, 3);
            image = "enableIcon";
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in changeAdminStatus method :: " + var6.getMessage(), (Throwable)var6);
      }

      return image;
   }

   public static int getAdminStatus(long scheduleId) {
      int adminStatus = 0;

      try {
         Criteria c = new Criteria(new Column("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("Scheduled_Task", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("Scheduled_Task");
            adminStatus = Integer.parseInt(String.valueOf(r.get("ADMIN_STATUS")));
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getAdminStatus method :: " + var6.getMessage(), (Throwable)var6);
      }

      return adminStatus;
   }

   public static void fillSchedulerPolicy(Long policyId, Long taskId, JSONObject json) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SchedulerConfiguration", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SchedulerConfiguration", "TASK_ID"), taskId, 0));
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SchedulerConfiguration", crit);
         Row row = obj.getFirstRow("SchedulerConfiguration");
         Long scheduleId = (Long)row.get("SCHEDULE_ID");
         crit = new Criteria(Column.getColumn("Periodic", "SCHEDULE_ID"), scheduleId, 0);
         obj = CommonUtil.getPersistence(new boolean[0]).get("Periodic", crit);
         if (!obj.isEmpty()) {
            row = obj.getFirstRow("Periodic");
            String type = (String)row.get("UNIT_OF_TIME");
            String setType = "hourly";
            Long timeOfDay = (Long)row.get("TIME_PERIOD");
            Long hours = 0L;
            if (type.equalsIgnoreCase("minutes")) {
               setType = "minutes";
               Long day = timeOfDay / 60L;
               hours = timeOfDay % 60L;
               timeOfDay = day;
            }

            if (taskId.equals(UNLOCK_TASK_ID)) {
               json.put("SCHEDULE_TYPE_UNLOCK", "hourly");
               json.put("TIME_OF_DAY_UNLOCK", timeOfDay);
               json.put("MINS_OF_HOUR_UNLOCK", type.equalsIgnoreCase("minutes") ? hours : 0L);
            } else {
               json.put("SCHEDULE_TYPE_RESET", "hourly");
               json.put("TIME_OF_DAY_RESET", timeOfDay);
               json.put("MINS_OF_HOUR_RESET", type.equalsIgnoreCase("minutes") ? hours : 0L);
            }
         } else {
            crit = new Criteria(Column.getColumn("Calendar", "SCHEDULE_ID"), scheduleId, 0);
            obj = CommonUtil.getPersistence(new boolean[0]).get("Calendar", crit);
            row = obj.getFirstRow("Calendar");
            Integer dayOfWeek = (Integer)row.get("DAY_OF_WEEK");
            Integer dateOfMonth = (Integer)row.get("DATE_OF_MONTH");
            if (dayOfWeek != -1) {
               if (taskId.equals(UNLOCK_TASK_ID)) {
                  json.put("SCHEDULE_TYPE_UNLOCK", "weekly");
                  json.put("DAY_OF_WEEK_UNLOCK", dayOfWeek);
               } else {
                  json.put("SCHEDULE_TYPE_RESET", "weekly");
                  json.put("DAY_OF_WEEK_RESET", dayOfWeek);
               }
            } else if (dateOfMonth != -1) {
               if (taskId.equals(UNLOCK_TASK_ID)) {
                  json.put("SCHEDULE_TYPE_UNLOCK", "monthly");
                  json.put("DATE_OF_MONTH_UNLOCK", dateOfMonth);
               } else {
                  json.put("SCHEDULE_TYPE_RESET", "monthly");
                  json.put("DATE_OF_MONTH_RESET", dateOfMonth);
               }
            } else if (taskId.equals(UNLOCK_TASK_ID)) {
               json.put("SCHEDULE_TYPE_UNLOCK", "daily");
            } else {
               json.put("SCHEDULE_TYPE_RESET", "daily");
            }

            String typex = (String)row.get("UNIT_OF_TIME");
            Long timeOfDayx = (Long)row.get("TIME_OF_DAY");
            Long hoursx = 0L;
            if (typex.equalsIgnoreCase("minutes")) {
               Long day = timeOfDayx / 60L;
               hoursx = timeOfDayx % 60L;
               timeOfDayx = day;
            }

            if (taskId.equals(UNLOCK_TASK_ID)) {
               json.put("TIME_OF_DAY_UNLOCK", timeOfDayx);
               json.put("MINS_OF_HOUR_UNLOCK", typex.equalsIgnoreCase("minutes") ? hoursx : 0L);
            } else {
               json.put("TIME_OF_DAY_RESET", timeOfDayx);
               json.put("MINS_OF_HOUR_RESET", typex.equalsIgnoreCase("minutes") ? hoursx : 0L);
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in fillSchedulerPolicy method :: " + var13.getMessage(), (Throwable)var13);
      }
   }

   public void updatePolicyScheduler(JSONObject scheduleProps, Long policyId, Long taskId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SchedulerConfiguration", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SchedulerConfiguration", "TASK_ID"), taskId, 0));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SchedulerConfiguration", crit);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("SchedulerConfiguration");
            Long scheduleId = (Long)row.get("SCHEDULE_ID");
            Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 0);
            CommonUtil.getPersistence(new boolean[0]).delete(c);
            CommonUtil.getPersistence(new boolean[0]).update(dataObj);
         }

         if (taskId.equals(UNLOCK_TASK_ID)) {
            scheduleProps.put("SCHEDULE_NAME", "LockedOutScheduler_" + policyId);
            scheduleProps.put("DESCRIPTION", "Takes a database incremental backup.");
         } else {
            scheduleProps.put("SCHEDULE_NAME", "PwdExpiredScheduler_" + policyId);
            scheduleProps.put("DESCRIPTION", "Report Scheduled Task");
         }

         scheduleProps.put("POLICY_ID", policyId);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         this.addSchedulePolicy(obj, scheduleProps, taskId);
         CommonUtil.getPersistence(new boolean[0]).add(obj);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in updatePolicyScheduler method :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public void addSchedulePolicy(DataObject obj, JSONObject scheduleProps, Long taskId) {
      try {
         Row scheduleRow = new Row("Schedule");
         scheduleRow.set("SCHEDULE_NAME", scheduleProps.get("SCHEDULE_NAME").toString());
         scheduleRow.set("DESCRIPTION", scheduleProps.get("DESCRIPTION").toString());
         obj.addRow(scheduleRow);
         Object scheduleId = scheduleRow.get("SCHEDULE_ID");
         String type = scheduleProps.optString("SCHEDULE_TYPE", null);
         String unitOfTime = "Hours";
         Long timeOfDay = scheduleProps.optLong("TIME_OF_DAY", 0L);
         Long minOfHour = scheduleProps.optLong("MINS_OF_HOUR", 0L);
         if (minOfHour != null && !minOfHour.equals(0L)) {
            timeOfDay = timeOfDay * 60L + minOfHour;
            unitOfTime = "Minutes";
         }

         if (type.equals("hourly")) {
            Row periodicRow = new Row("Periodic");
            periodicRow.set("SCHEDULE_ID", scheduleId);
            periodicRow.set("TIME_PERIOD", timeOfDay);
            periodicRow.set("UNIT_OF_TIME", unitOfTime);
            obj.addRow(periodicRow);
         } else {
            Row calendarRow = new Row("Calendar");
            calendarRow.set("SCHEDULE_ID", scheduleId);
            calendarRow.set("TIME_OF_DAY", timeOfDay);
            calendarRow.set("UNIT_OF_TIME", unitOfTime);
            if (type.equals("weekly")) {
               calendarRow.set("DAY_OF_WEEK", scheduleProps.getInt("DAY_OF_WEEK"));
               calendarRow.set("REPEAT_FREQUENCY", "Weekly");
            } else if (type.equals("monthly")) {
               calendarRow.set("DATE_OF_MONTH", scheduleProps.getInt("DATE_OF_MONTH"));
               calendarRow.set("REPEAT_FREQUENCY", "Monthly");
            } else {
               calendarRow.set("REPEAT_FREQUENCY", "Daily");
            }

            obj.addRow(calendarRow);
         }

         scheduleProps.put("ADMIN_STATUS", new Integer(3));
         addScheduledTask(obj, scheduleId, taskId, scheduleProps);
         addScheduleConfiguration(obj, (Long)scheduleProps.get("POLICY_ID"), scheduleId, taskId);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in addSchedulePolicy method :: " + var11.getMessage(), (Throwable)var11);
      }
   }

   public static void addScheduleConfiguration(DataObject obj, Long policyId, Object scheduleId, Long taskId) {
      try {
         Criteria c = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("PolicyConfiguration", c);
         Row r = dataObj.getFirstRow("PolicyConfiguration");
         Row row = new Row("SchedulerConfiguration");
         row.set("POLICY_ID", policyId);
         row.set("SCHEDULE_ID", scheduleId);
         row.set("TASK_ID", taskId);
         row.set("DOMAIN_NAME", (String)r.get("DOMAIN_NAME"));
         obj.addRow(row);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in addScheduleConfiguration method :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public void deletePolicyScheduler(Long policyId, Long taskId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SchedulerConfiguration", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SchedulerConfiguration", "TASK_ID"), taskId, 0));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SchedulerConfiguration", crit);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("SchedulerConfiguration");
            Long scheduleId = (Long)row.get("SCHEDULE_ID");
            Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 0);
            CommonUtil.getPersistence(new boolean[0]).delete(c);
            CommonUtil.getPersistence(new boolean[0]).delete(crit);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in deletePolicyScheduler method :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static Long createSchedule(String scheduleName, String description) {
      Long scheduleId = 0L;

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row r = new Row("Schedule");
         r.set("SCHEDULE_NAME", scheduleName);
         r.set("DESCRIPTION", description);
         dataObject.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         scheduleId = (Long)r.get("SCHEDULE_ID");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in createSchedule method :: " + var5.getMessage(), (Throwable)var5);
      }

      return scheduleId;
   }

   public static void changeTechnicianSchedulerProps(String domainName, String[] usersName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         crit = crit.and(Column.getColumn("AaaLogin", "NAME"), usersName, 8, false);
         changeTechnicianSchedulerProps(crit);
         deleteTechnicianEmbedDashboard(domainName, usersName);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in changeTechnicianSchedulerProps method :: " + var3.getMessage(), (Throwable)var3);
      }
   }

   public static void changeTechnicianSchedulerProps(Long loginId) {
      try {
         if (loginId == null) {
            return;
         }

         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         changeTechnicianSchedulerProps(crit);
         deleteTechnicianEmbedDashboard(loginId);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in changeTechnicianSchedulerProps method :: " + var2.getMessage(), (Throwable)var2);
      }
   }

   private static void changeTechnicianSchedulerProps(Criteria criteria) {
      try {
         Table baseTable = new Table("AaaLogin");
         SelectQuery sq = new SelectQueryImpl(baseTable);
         sq.setCriteria(criteria);
         sq.addJoin(new Join("AaaLogin", "SSPEnrollmentScheduler", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
         sq.addJoin(new Join("AaaLogin", "SSPReportsScheduler", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
         sq.addJoin(new Join("AaaLogin", "SSPRestrictUsersScheduler", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
         sq.addJoin(new Join("AaaLogin", "SSPAutoEnrollmentScheduler", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1));
         sq.addSelectColumn(Column.getColumn("SSPEnrollmentScheduler", "*"));
         sq.addSelectColumn(Column.getColumn("SSPReportsScheduler", "*"));
         sq.addSelectColumn(Column.getColumn("SSPRestrictUsersScheduler", "*"));
         sq.addSelectColumn(Column.getColumn("SSPAutoEnrollmentScheduler", "*"));
         DataObject obj = com.manageengine.adssp.server.db.util.DBUtil.getPersistence().get(sq);
         logger.log(Level.INFO, "DO : " + obj);
         if (!obj.isEmpty()) {
            String[] tableNames = new String[]{"SSPEnrollmentScheduler", "SSPReportsScheduler", "SSPRestrictUsersScheduler", "SSPAutoEnrollmentScheduler"};

            for (String tableName : tableNames) {
               Iterator iterator = obj.getRows(tableName);

               while (iterator.hasNext()) {
                  Row r = (Row)iterator.next();
                  Long scheduleId = (Long)r.get("SCHEDULE_ID");
                  Criteria cr = new Criteria(Column.getColumn(tableName, "SCHEDULE_ID"), scheduleId, 0, false);
                  changeScheduleOwner(tableName, cr, "LOGIN_ID", TechnicianUtil.getDefaultAdminLoginId());
               }
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in changeTechnicianSchedulerProps method :: " + var13.getMessage(), (Throwable)var13);
      }
   }

   public static void deleteTechnicianEmbedDashboard(String domainName, String[] usersName) {
      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "USER_ID"));
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         crit = crit.and(Column.getColumn("AaaLogin", "NAME"), usersName, 8, false);
         selectQuery.setCriteria(crit);
         DerivedColumn userId = new DerivedColumn("USER_ID", selectQuery);
         userId.setDataType("BIGINT");
         Criteria criteria = new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "USER_ID"), userId, 8);
         CommonUtil.getPersistence(new boolean[0]).delete(criteria);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in deleteTechnicianEmbedDashboard method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void deleteTechnicianEmbedDashboard(Long loginId) {
      try {
         if (loginId != null) {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
            selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "USER_ID"));
            selectQuery.setCriteria(new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0));
            DerivedColumn userId = new DerivedColumn("USER_ID", selectQuery);
            userId.setDataType("BIGINT");
            Criteria criteria = new Criteria(Column.getColumn("ADSEmbedDashboardDetails", "USER_ID"), userId, 8);
            CommonUtil.getPersistence(new boolean[0]).delete(criteria);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in deleteTechnicianEmbedDashboard method :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static Long getInstanceId(Long scheduleId) {
      Long instanceId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("TASK_INPUT", "SCHEDULE_ID"), scheduleId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("TASK_INPUT", crit);
         Row r = dataObj.getRow("TASK_INPUT");
         instanceId = (Long)r.get("INSTANCE_ID");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getInstanceId method ", (Throwable)var5);
      }

      return instanceId;
   }

   public static void fillPolicyContainers(Long scheduleId, JSONObject props) {
      JSONObject domainOUMap = new JSONObject();
      JSONObject domainGroupMap = new JSONObject();

      try {
         ArrayList ouList = new ArrayList();
         ArrayList groupList = new ArrayList();
         String domainName = "";
         Long policyId = null;
         Criteria c = new Criteria(new Column("SchedulerConfiguration", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SchedulerConfiguration", c);
         Row r = obj.getRow("SchedulerConfiguration");
         policyId = (Long)r.get("POLICY_ID");
         c = new Criteria(new Column("PolicyCriteria", "POLICY_ID"), policyId, 0);
         obj = CommonUtil.getPersistence(new boolean[0]).get("PolicyCriteria", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("PolicyCriteria");

            while (it.hasNext()) {
               r = (Row)it.next();
               domainName = (String)r.get("DOMAIN_NAME");
               if ("OU".equalsIgnoreCase((String)r.get("OBJECT_CLASS"))) {
                  ouList.add((String)r.get("DISTINGUISHED_NAME"));
               } else {
                  groupList.add((String)r.get("OBJECT_GUID"));
               }
            }

            domainOUMap.putOpt(domainName, ouList);
            domainGroupMap.putOpt(domainName, groupList);
         }

         props.putOpt("DOMAIN_VS_OUS", domainOUMap);
         props.putOpt("DOMAIN_VS_GROUPS", domainGroupMap);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in fillPolicyContainers method :: " + var12.getMessage(), (Throwable)var12);
      }
   }

   public static boolean isScheduleModificationAllowed(Long schedulerId, String tableName) {
      return isScheduleModificationAllowed(schedulerId, AuthUtil.getUserCredential().getLoginId(), tableName);
   }

   public static boolean isScheduleModificationAllowed(Long schedulerId, Long loginId, String tableName) {
      try {
         if (schedulerId != null && schedulerId != 0L && !ADSSPRoleHandler.isDefaultAdmin(loginId)) {
            Criteria crit = new Criteria(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
            crit = crit.and(Column.getColumn(tableName, "SCHEDULE_ID"), schedulerId, 0);
            Row row = DBUtil.getRowFromTable(tableName, crit);
            return row != null;
         } else {
            return true;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "::Exception in isAllowedToModifyScheduler :: " + var5.getMessage(), (Throwable)var5);
         return false;
      }
   }

   public static boolean containsUnAuthorizedDomains(Long scheduleId) {
      return containsUnAuthorizedDomains(scheduleId, DomainHandler.getAllowedDomainList(AuthUtil.getUserCredential().getLoginId()));
   }

   public static boolean containsUnAuthorizedDomains(Long scheduleId, List<String> authorizedDomains) {
      return checkSchedulerAuthorizationForDomain(scheduleId, authorizedDomains, false);
   }

   public static boolean deleteScheduler(Long scheduleId, String requesterDomain, List<String> authorizedDomains) {
      if (!"ADSelfService Plus Authentication".equals(requesterDomain) && containsUnAuthorizedDomains(scheduleId, authorizedDomains)) {
         deleteScheduler(scheduleId, authorizedDomains);
         return false;
      } else {
         deleteScheduler(scheduleId);
         return true;
      }
   }

   public static void changeScheduleOwner(String tableName, Criteria criteria, String columnName, Long columnValue) {
      try {
         DBUtil.updateRow(tableName, criteria, new JSONObject().put(columnName, columnValue));
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in changeScheduleOwner method :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   public static void fillSchedulerDomainDetails(Long scheduleId, JSONObject props) {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("SSPSchedulerReportOUs"));
         Criteria criteria = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleId, 0);
         query.addSelectColumn(Column.getColumn("SSPSchedulerReportOUs", "CONFIG_ID"));
         query.addSelectColumn(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"));
         query.addSelectColumn(Column.getColumn("SSPSchedulerReportOUs", "DOMAIN_NAME"));
         query.setDistinct(true);
         query.setCriteria(criteria);
         DataObject dataObject = com.manageengine.adssp.server.db.util.DBUtil.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            List<String> domainList = new ArrayList<>();
            List<String> domainDisplayList = new ArrayList<>();
            Iterator iterator = dataObject.getRows("SSPSchedulerReportOUs");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               String domainName = (String)r.get("DOMAIN_NAME");
               domainList.add(domainName);
               domainDisplayList.add(DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME"));
            }

            props.put("SCHEDULED_DOMAINS", domainList);
            props.put("SCHEDULED_DOMAINS_DISP_NAME", domainDisplayList);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception..", (Throwable)var10);
      }
   }

   public static String getSchedulerProp(String scheduleId, String columnName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), Long.valueOf(scheduleId), 0);
         Row row = DBUtil.getRowFromTable("Schedule", crit);
         if (row != null) {
            return (String)row.get(columnName);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in getSchedulerProp method :: " + var4.getMessage(), (Throwable)var4);
      }

      return null;
   }

   public static JSONObject getTaskInputProps(long schedulerId, String... columnsToBeFetched) {
      try {
         Criteria criteria = new Criteria(new Column("Task_Input", "SCHEDULE_ID"), schedulerId, 0);
         Row row = com.manageengine.adssp.server.db.util.DBUtil.getFirstRow("Task_Input", criteria);
         if (row != null) {
            return columnsToBeFetched != null && columnsToBeFetched.length != 0
               ? com.manageengine.adssp.server.db.util.DBUtil.getRowAsJSON(row, Arrays.asList(columnsToBeFetched))
               : com.manageengine.adssp.server.db.util.DBUtil.getRowAsJSON(row);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in the getTaskInputProps ::" + var5.getMessage(), (Throwable)var5);
      }

      return new JSONObject();
   }

   public static boolean containsAuthorizedDomains(long scheduleID, List<String> authorizedDomains) {
      return checkSchedulerAuthorizationForDomain(scheduleID, authorizedDomains, true);
   }

   private static boolean checkSchedulerAuthorizationForDomain(long scheduleID, List<String> domainList, boolean isAuthorized) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleID, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DOMAIN_NAME"), domainList.toArray(), isAuthorized ? 8 : 9));
         return com.manageengine.adssp.server.db.util.DBUtil.isRowExist("SSPSchedulerReportOUs", crit, PersistenceFactory.SSPPersistenceBean.Cached);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in checkSchedulerAuthorizationForDomain method :: " + var5.getMessage(), (Throwable)var5);
         return false;
      }
   }

   public static Long getSchedulerID(String schedulerName) {
      try {
         Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), schedulerName, 0);
         DataObject dataObject = com.manageengine.adssp.server.db.util.DBUtil.getPersistence().get("Schedule", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getRow("Schedule");
            return (Long)r.get("SCHEDULE_ID");
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in getDBBackupScheduleID method.", (Throwable)var4);
      }

      return null;
   }

   public static Long getScheduleId(TaskContext taskContext) {
      Long scheduleId = taskContext.getScheduleID();

      try {
         if (scheduleId == null) {
            Iterator it = taskContext.getDefaultTaskInputs();

            while (it.hasNext()) {
               Row r = (Row)it.next();
               logger.log(Level.INFO, "Row : " + r);
               if (r != null && r.get("VARIABLE_NAME").toString().equalsIgnoreCase("SCHEDULE_ID") && r.get("VARIABLE_VALUE") != null) {
                  scheduleId = Long.parseLong(r.get("VARIABLE_VALUE").toString());
               }
            }

            if (scheduleId == null) {
               throw new Exception("Schedule Id is null");
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in getScheduleId method :: " + var4.getMessage(), (Throwable)var4);
      }

      return scheduleId;
   }

   public void addRunningScheduleId(String scheduleId, String className) {
      try {
         if (!asyncSchedulers.has(scheduleId)) {
            asyncSchedulers.put(scheduleId, className);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in addRunningScheduleId method :: " + var4.getMessage(), (Throwable)var4);
      }
   }
}
