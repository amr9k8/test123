package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.scheduler.SchedulerUtil;
import com.adventnet.sym.adsm.common.server.taskengine.SchedulerConfiguration;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.util.ScheduleUtil;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.AuditMgmtUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.OUUtil;
import java.io.File;
import java.net.URLDecoder;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class SchedulerHandler {
   private static JSONObject asyncSchedulers = new JSONObject();
   private static SchedulerHandler instance = null;
   private static final Logger LOGMSG = Logger.getLogger(SchedulerHandler.class.getName());
   public static final Long RESET_TASK_ID = getTaskID("com.manageengine.adssp.server.taskengine.PwdExpiredTask");

   public static SchedulerHandler getInstance() {
      if (instance == null) {
         synchronized (SchedulerHandler.class) {
            instance = new SchedulerHandler();
         }
      }

      return instance;
   }

   public void removeAsyncSchedulerEntry(String scheduleId) {
      try {
         if (asyncSchedulers.has(scheduleId)) {
            asyncSchedulers.remove(scheduleId);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public boolean isSchedulerRunning(String scheduleId, String className) {
      boolean isRunning = false;

      try {
         if (asyncSchedulers.has(scheduleId.toString())) {
            if (className == null || className != null && className.equals("")) {
               Criteria crit = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
               DataObject taskDO = CommonUtil.getPersistence().get(new ArrayList<>(Arrays.asList("TaskEngine_Task", "Scheduled_Task")), crit);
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
         var7.printStackTrace();
         isRunning = false;
      }

      return isRunning;
   }

   public void deletePolicyScheduler(Long policyId, Long taskId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SchedulerConfiguration", "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SchedulerConfiguration", "TASK_ID"), taskId, 0));
         DataObject dataObj = CommonUtil.getPersistence().get("SchedulerConfiguration", crit);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("SchedulerConfiguration");
            Long scheduleId = (Long)row.get("SCHEDULE_ID");
            Criteria c = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 0);
            CommonUtil.getPersistence().delete(c);
            CommonUtil.getPersistence().delete(crit);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static Object updateReportScheduler(Hashtable scheduleProps, HttpServletRequest request) {
      return updateReportScheduler(scheduleProps, request, true);
   }

   public static Object updateReportScheduler(Hashtable scheduleProps, HttpServletRequest request, boolean updateOUs) {
      new Long(-1L);

      Object newSchId;
      try {
         new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), scheduleProps.get("SCHEDULE_NAME"), 0);
         Long scheduleId = (Long)scheduleProps.get("SCHEDULE_ID");
         deleteScheduler(scheduleId);
         Long taskId = (Long)scheduleProps.get("TASK_ID");
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         newSchId = addSchedule(obj, scheduleProps, taskId);
         if (request.getParameterValues("DOMAINS") != null) {
            setSchedulerDomainsAndOUs(request, obj, newSchId);
         }

         ArrayList reportIds = (ArrayList)scheduleProps.get("MAPPING_REPORTS");
         if (reportIds != null && !reportIds.isEmpty()) {
            setSchedulerReportsMapping(reportIds, obj, newSchId);
         }

         ArrayList policyIds = (ArrayList)scheduleProps.get("MAPPING_POLICIES");
         if (policyIds != null && !policyIds.isEmpty()) {
            setSchedulerPolicyMapping(policyIds, obj, newSchId);
         }

         if ("true".equals(scheduleProps.get("NOTIFY_ADMIN")) || "true".equals(scheduleProps.get("NOTIFY_MANAGER"))) {
            setSchedulerNotification(scheduleProps, obj, newSchId);
         }

         CommonUtil.getPersistence().add(obj);
      } catch (Exception var10) {
         var10.printStackTrace();
         newSchId = new Long(-1L);
      }

      return newSchId;
   }

   public static Object addSchedule(DataObject obj, Hashtable scheduleProps, Long taskId) {
      Object scheduleId = new Long(-1L);

      try {
         Row scheduleRow = new Row("Schedule");
         scheduleRow.set("SCHEDULE_NAME", (String)scheduleProps.get("SCHEDULE_NAME"));
         String desc = (String)scheduleProps.get("DESCRIPTION");
         if (desc.length() > 150) {
            desc = desc.substring(0, 150);
            scheduleProps.put("DESCRIPTION", desc);
         }

         scheduleRow.set("DESCRIPTION", desc);
         obj.addRow(scheduleRow);
         scheduleId = scheduleRow.get("SCHEDULE_ID");
         String unitOfTime = "Hours";
         Long timeOfDay = (Long)scheduleProps.get("TIME_OF_DAY");
         Long minOfHour = (Long)scheduleProps.get("MINS_OF_HOUR");
         if (minOfHour != null && !minOfHour.equals(0L)) {
            timeOfDay = timeOfDay * 60L + minOfHour;
            unitOfTime = "Minutes";
         }

         String type = (String)scheduleProps.get("SCHEDULE_TYPE");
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
               calendarRow.set("DAY_OF_WEEK", scheduleProps.get("DAY_OF_WEEK"));
               calendarRow.set("REPEAT_FREQUENCY", "Weekly");
            } else if (type.equalsIgnoreCase("monthly")) {
               calendarRow.set("DATE_OF_MONTH", scheduleProps.get("DATE_OF_MONTH"));
               calendarRow.set("REPEAT_FREQUENCY", "Monthly");
            } else {
               calendarRow.set("REPEAT_FREQUENCY", "Daily");
            }

            obj.addRow(calendarRow);
         }

         addScheduledTask(obj, scheduleId, taskId, scheduleProps);
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return scheduleId;
   }

   public static void addScheduledTask(DataObject obj, Object scheduleId, Long taskId, Hashtable scheduleProps) {
      try {
         Row scheduledTask = new Row("Scheduled_Task");
         scheduledTask.set("SCHEDULE_ID", scheduleId);
         scheduledTask.set("TASK_ID", taskId);
         scheduledTask.set("TRANSACTION_TIME", new Integer(-1));
         Boolean skipMissedSchedule = scheduleProps.containsKey("SKIP_MISSED_SCHEDULE") ? (Boolean)scheduleProps.get("SKIP_MISSED_SCHEDULE") : Boolean.FALSE;
         scheduledTask.set("SKIP_MISSED_SCHEDULE", skipMissedSchedule);
         scheduledTask.set("ADMIN_STATUS", new Integer(3));
         scheduledTask.set("AUDIT_FLAG", true);
         obj.addRow(scheduledTask);
         Row taskInput = new Row("Task_Input");
         taskInput.set("SCHEDULE_ID", scheduleId);
         taskInput.set("TASK_ID", taskId);
         taskInput.set("ADMIN_STATUS", scheduleProps.get("ADMIN_STATUS"));
         Long time = ScheduleUtil.calculateNextScheduleTime(obj, new Long(-1L), false);
         taskInput.set("SCHEDULE_TIME", new Timestamp(time));
         obj.addRow(taskInput);
         Hashtable defaultTaskProps = (Hashtable)scheduleProps.get("DEFAULT_TASK_PROPS");
         if (defaultTaskProps != null) {
            defaultTaskProps.put("INSTANCE_ID", taskInput.get("INSTANCE_ID"));
            setDefaultTaskInput(defaultTaskProps, obj);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void addScheduleConfiguration(DataObject obj, Long policyId, Object scheduleId, Long taskId) {
      try {
         Criteria c = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("PolicyConfiguration", c);
         Row r = dataObj.getFirstRow("PolicyConfiguration");
         Row row = new Row("SchedulerConfiguration");
         row.set("POLICY_ID", policyId);
         row.set("SCHEDULE_ID", scheduleId);
         row.set("TASK_ID", taskId);
         row.set("DOMAIN_NAME", (String)r.get("DOMAIN_NAME"));
         obj.addRow(row);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public boolean isSoonToExpireTask(Long taskId) {
      boolean ret = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("TaskEngine_Task", "TASK_ID"), taskId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("TaskEngine_Task", crit);
         Row r = dataObj.getRow("TaskEngine_Task");
         String className = (String)r.get("CLASS_NAME");
         if (className.equals("com.adventnet.sym.adsm.common.server.taskengine.SoonToPwdExpTask")) {
            ret = true;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return ret;
   }

   public static Long getTaskID(String className) {
      Long taskId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("TaskEngine_Task", "CLASS_NAME"), className, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("TaskEngine_Task", crit);
         Row r = dataObj.getRow("TaskEngine_Task");
         taskId = (Long)r.get("TASK_ID");
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return taskId;
   }

   public static Hashtable getSchedulerProps(Long scheduleId, Hashtable props) {
      return getSchedulerProps(scheduleId, props, false);
   }

   public static Hashtable getSchedulerProps(Long scheduleId, Hashtable props, boolean fetchObjectMapping) {
      try {
         fillSchedulerDetails(scheduleId, props);
         fillDefaultTaskInput(scheduleId, props);
         JSONObject jsonProps = new JSONObject();
         if (props.containsKey("inputParams")) {
            jsonProps.put("inputParams", new JSONObject(props.get("inputParams")));
         }

         if (props.containsKey("GROUP_SELECTION")) {
            jsonProps.put("GROUP_SELECTION", props.get("GROUP_SELECTION"));
         }

         if (props.containsKey("SCHEDULED_DOMAINS")) {
            jsonProps.put("SCHEDULED_DOMAINS", props.get("SCHEDULED_DOMAINS"));
         }

         if (fetchObjectMapping) {
            com.manageengine.adssp.server.scheduler.SchedulerHandler.fillSchedulerDomainsAndOUs(scheduleId, jsonProps);
         } else {
            com.manageengine.adssp.server.scheduler.SchedulerHandler.fillSchedulerDomainDetails(scheduleId, jsonProps);
         }

         for (String key : jsonProps.keySet()) {
            if (!key.equalsIgnoreCase("inputParams")) {
               props.put(key, jsonProps.get(key));
            }
         }

         fillSchedulerPolicyMapping(scheduleId, props);
         String notifyAdmin = (String)((Hashtable)props.get("inputParams")).get("NOTIFY_ADMIN");
         if (notifyAdmin == null) {
            notifyAdmin = (String)props.get("NOTIFY_ADMIN");
         }

         if (!"true".equals(notifyAdmin) && !"true".equals((String)props.get("NOTIFY_MANAGER"))) {
            Properties mailProp = ADSMPersUtil.getMailServerSettings();
            if (mailProp.get("ADMIN_MAIL_ID") != null) {
               props.put("EMAIL_ID", (String)mailProp.get("ADMIN_MAIL_ID"));
            }
         } else {
            fillSchedulerNotification(scheduleId, props);
         }

         fillSchedulerReportsMapping(scheduleId, props);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return props;
   }

   public static void fillSchedulerDetails(Long scheduleId, Hashtable props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Schedule", crit);
         new Row();
         if (obj.isEmpty()) {
            return;
         }

         Row row = obj.getFirstRow("Schedule");
         props.put("SCHEDULE_NAME", (String)row.get("SCHEDULE_NAME"));
         props.put("DESCRIPTION", (String)row.get("DESCRIPTION"));
         crit = new Criteria(Column.getColumn("Periodic", "SCHEDULE_ID"), scheduleId, 0);
         obj = CommonUtil.getPersistence().get("Periodic", crit);
         if (!obj.isEmpty()) {
            row = obj.getFirstRow("Periodic");
            props.put("TIME_OF_DAY", row.get("TIME_PERIOD"));
            props.put("SCHEDULE_TYPE", "hourly");
         } else {
            crit = new Criteria(Column.getColumn("Calendar", "SCHEDULE_ID"), scheduleId, 0);
            obj = CommonUtil.getPersistence().get("Calendar", crit);
            if (!obj.isEmpty()) {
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
         }

         crit = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         obj = CommonUtil.getPersistence().get("Task_Input", crit);
         if (!obj.isEmpty()) {
            row = obj.getFirstRow("Task_Input");
            props.put("NEXT_SCHEDULE_TIME", (Timestamp)row.get("SCHEDULE_TIME"));
            props.put("ADMIN_STATUS", (Integer)row.get("ADMIN_STATUS"));
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void fillSchedulerNotification(Long scheduleId, Hashtable props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerNotification", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSchedulerNotification", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("SSPSchedulerNotification");

            for (Object object : r.getColumns()) {
               String cN = (String)object;
               if (r.get(cN) != null) {
                  props.put(cN, r.get(cN));
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void setSchedulerNotification(Hashtable props, DataObject obj, Object scheduleId) {
      try {
         Row r = new Row("SSPSchedulerNotification");

         for (Object object : r.getColumns()) {
            String cName = (String)object;
            Object cVal = props.get(cName);
            if ("SCHEDULE_ID".equals(cName)) {
               cVal = scheduleId;
            }

            if (cVal != null) {
               r.set(cName, cVal);
            }
         }

         obj.addRow(r);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void fillDefaultTaskInput(Long scheduleId, Hashtable props) {
      try {
         SelectQuery query = new SelectQueryImpl(new Table("Default_Task_Input"));
         query.addJoin(new Join(new Table("Default_Task_Input"), new Table("Task_Input"), new String[]{"INSTANCE_ID"}, new String[]{"INSTANCE_ID"}, 2));
         Criteria crit = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         query.setCriteria(crit);
         query.addSelectColumn(Column.getColumn("Default_Task_Input", "INSTANCE_ID"));
         query.addSelectColumn(Column.getColumn("Default_Task_Input", "VARIABLE_NAME"));
         query.addSelectColumn(Column.getColumn("Default_Task_Input", "VARIABLE_VALUE"));
         DataObject obj = CommonUtil.getPersistence().get(query);
         Hashtable inputParams = new Hashtable();
         Iterator it = obj.getRows("Default_Task_Input");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String key = (String)r.get("VARIABLE_NAME");
            String value = (String)r.get("VARIABLE_VALUE");
            inputParams.put(key, value);
         }

         props.put("inputParams", inputParams);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static void setDefaultTaskInput(Hashtable defaultTaskProps, DataObject obj) {
      try {
         Enumeration enu = defaultTaskProps.keys();

         while (enu.hasMoreElements()) {
            Row defaultTaskInput = new Row("Default_Task_Input");
            String propertyName = (String)enu.nextElement();
            defaultTaskInput.set("INSTANCE_ID", defaultTaskProps.get("INSTANCE_ID"));
            defaultTaskInput.set("VARIABLE_NAME", propertyName);
            defaultTaskInput.set("VARIABLE_VALUE", defaultTaskProps.get(propertyName));
            obj.addRow(defaultTaskInput);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void setSchedulerDomainsAndOUs(HttpServletRequest request, DataObject obj, Object scheduleId) {
      try {
         String[] domainList = request.getParameterValues("DOMAINS");
         String[] repIds = request.getParameterValues("ACCOUNT_TYPE");

         for (int i = 0; i < domainList.length; i++) {
            String domainName = domainList[i];
            if (request.getParameter(domainName) != null) {
               boolean dontInheritOU = Boolean.valueOf(request.getParameter(domainName + "_DONT_INHERIT_OU"));
               Row r = new Row("SSPSchedulerReportOUs");
               r.set("SCHEDULE_ID", scheduleId);
               r.set("DOMAIN_NAME", domainName);
               r.set("DONT_INHERIT_OUS", dontInheritOU);
               obj.addRow(r);
               if (request.getParameter(domainName + "_hidden_grps") != null) {
                  JSONObject grpsJson = new JSONObject(request.getParameter(domainName + "_hidden_grps"));
                  String[] objTypeArr = new String[]{"group", "ou"};

                  for (String objType : objTypeArr) {
                     if (grpsJson.has(objType)) {
                        JSONObject grpObj = grpsJson.getJSONObject(objType);
                        Iterator objIterator = grpObj.keys();
                        if (objType.equalsIgnoreCase("OU")) {
                           ArrayList ouGuidList = new ArrayList();
                           String domainGuid = request.getParameter(domainName + "_OBJECT_GUID");
                           String dn = request.getParameter(domainName + "_DN");
                           if (domainGuid == null) {
                              domainGuid = DomainUtil.getDomainGenDetails("NAME", domainName, new String[]{"OBJECT_GUID"}).get("OBJECT_GUID").toString();
                           }

                           if (grpObj.has(domainGuid)) {
                              if (dn == null) {
                                 dn = DomainHandler.getDefaultNamingContext(domainName);
                              }

                              ouGuidList.add(dn);
                              objIterator = ouGuidList.iterator();
                           } else {
                              while (objIterator.hasNext()) {
                                 ouGuidList.add((String)objIterator.next());
                              }

                              Criteria c = new Criteria(
                                 Column.getColumn("ADSMOUDetails", "OBJECT_GUID"), ouGuidList.toArray(new String[ouGuidList.size()]), 8, false
                              );
                              objIterator = OUUtil.getOUList(domainName, c).iterator();
                           }
                        }

                        while (objIterator.hasNext()) {
                           Row grpRow = new Row("SSPSchRepObjects");
                           grpRow.set("CONFIG_ID", r.get("CONFIG_ID"));
                           grpRow.set("OBJECT_CLASS", objType.toUpperCase());
                           grpRow.set("OBJECT_VALUE", (String)objIterator.next());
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
                     ouRow.set("OBJECT_VALUE", StrUtil.decodeURIComponent(ouList[j]));
                     obj.addRow(ouRow);
                  }
               } else {
                  Row ouRow = new Row("SSPSchRepObjects");
                  ouRow.set("CONFIG_ID", r.get("CONFIG_ID"));
                  ouRow.set("OBJECT_CLASS", "OU");
                  ouRow.set("OBJECT_VALUE", StrUtil.decodeURIComponent(request.getParameter(domainName)));
                  obj.addRow(ouRow);
               }

               if (!StrUtil.isEmpty(request.getParameter(domainName + "_COMPLIST"))
                  && Arrays.asList(repIds).contains(RestrictUsersHandler.SERVICE_ACCOUNTS_REP_ID.toString())) {
                  String compList = StrUtil.htmlUnescape(request.getParameter(domainName + "_COMPLIST"));
                  JSONObject compsJson = new JSONObject(URLDecoder.decode(compList, "UTF-8"));
                  String objTypex = "computer";
                  if (compsJson.has(objTypex)) {
                     JSONObject grpObj = compsJson.getJSONObject(objTypex);
                     Iterator objIterator = grpObj.keys();

                     while (objIterator.hasNext()) {
                        Row compRow = new Row("SSPSchRepObjects");
                        compRow.set("CONFIG_ID", r.get("CONFIG_ID"));
                        compRow.set("OBJECT_CLASS", objTypex.toUpperCase());
                        compRow.set("OBJECT_VALUE", StrUtil.decodeURIComponent((String)objIterator.next()));
                        obj.addRow(compRow);
                     }
                  }
               }
            }
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }
   }

   public static void fillSchedulerReportsMapping(Long scheduleId, Hashtable props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerReportMapping", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSchedulerReportMapping", crit);
         if (!obj.isEmpty()) {
            ArrayList repIds = new ArrayList();
            ArrayList repNames = new ArrayList();
            Iterator iterator = obj.getRows("SSPSchedulerReportMapping");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Integer repId = (Integer)r.get("REPORT_ID");
               repIds.add(repId);
               String reportName = ReportHandler.getSSPReportName(repId.toString());
               if (props.containsKey("SCHEDULED_DOMAINS") && !AuditMgmtUtil.USER_ATTEMPTS_IDS.contains(repId.toString())) {
                  ArrayList domains = (ArrayList)props.get("SCHEDULED_DOMAINS");

                  for (int i = 0; i < domains.size(); i++) {
                     StringBuffer reportAttachName = new StringBuffer(reportName);
                     String domainName = (String)domains.get(i);
                     reportAttachName.append("_").append(domainName);
                     if (props.containsKey("FILE_FORMAT")) {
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
         var15.printStackTrace();
      }
   }

   public static void setSchedulerReportsMapping(ArrayList reportIds, DataObject obj, Object scheduleId) {
      try {
         for (int i = 0; i < reportIds.size(); i++) {
            Long reportId = (Long)reportIds.get(i);
            Row reportMapRow = new Row("SSPSchedulerReportMapping");
            reportMapRow.set("SCHEDULE_ID", scheduleId);
            reportMapRow.set("REPORT_ID", reportId);
            obj.addRow(reportMapRow);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void fillSchedulerPolicyMapping(Long scheduleId, Hashtable props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerPolicyMapping", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSchedulerPolicyMapping", crit);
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
         var7.printStackTrace();
      }
   }

   public static void setSchedulerPolicyMapping(ArrayList policyIds, DataObject obj, Object scheduleId) {
      try {
         for (int i = 0; i < policyIds.size(); i++) {
            Long policyId = (Long)policyIds.get(i);
            Row policyMapRow = new Row("SSPSchedulerPolicyMapping");
            policyMapRow.set("SCHEDULE_ID", scheduleId);
            policyMapRow.set("POLICY_ID", policyId);
            obj.addRow(policyMapRow);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void deleteScheduler(Long scheduleId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 0);
         DataObject o = CommonUtil.getPersistence().get("Schedule", crit);
         if (!o.isEmpty()) {
            CommonUtil.getPersistence().delete(crit);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void deleteTechnicianSchedulers(Long loginId) {
      try {
         if (loginId == null) {
            return;
         }

         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get(new ArrayList<>(Arrays.asList("AaaLogin", "SSPRestrictUsersScheduler", "SSPReportsScheduler")), crit);
         LOGMSG.log(Level.INFO, "DO : " + obj);
         if (!obj.isEmpty()) {
            ArrayList scheduleIds = new ArrayList();
            String[] tableNames = new String[]{"SSPRestrictUsersScheduler", "SSPReportsScheduler"};

            for (String tableName : tableNames) {
               Iterator iterator = obj.getRows(tableName);

               while (iterator.hasNext()) {
                  Row r = (Row)iterator.next();
                  scheduleIds.add((Long)r.get("SCHEDULE_ID"));
               }
            }

            Criteria criteria = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleIds.toArray(), 8);
            CommonUtil.getPersistence().delete(criteria);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static Boolean isSchedulerNameExist(Long scheduleId, String scheduleName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), scheduleName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 1));
         DataObject o = CommonUtil.getPersistence().get("Schedule", crit);
         if (!o.isEmpty()) {
            return true;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return false;
   }

   public static void enableDisable(Long scheduleId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Task_Input", crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("Task_Input");
            int status = (Integer)r.get("ADMIN_STATUS");
            byte var6;
            if (status == 3) {
               var6 = 4;
            } else {
               var6 = 3;
            }

            r.set("ADMIN_STATUS", Integer.valueOf(var6));
            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static String enableDisableScheduler(String scheduleId) {
      String image = "";

      try {
         Criteria c = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Task_Input", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("Task_Input");
            Integer adminStatus = (Integer)r.get("ADMIN_STATUS");
            if (adminStatus == 3) {
               r.set("ADMIN_STATUS", new Integer(4));
               image = "disableIcon";
            } else if (adminStatus == 4) {
               r.set("ADMIN_STATUS", new Integer(3));
               image = "enableIcon";
            }

            obj.updateRow(r);
            CommonUtil.getPersistence().update(obj);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return image;
   }

   public static ArrayList getOUs(Long taskId, String domainName, String scheduleName) {
      ArrayList containerList = new ArrayList();

      try {
         Long scheduleId = 0L;
         Criteria schCrit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), scheduleName, 0);
         DataObject schObj = CommonUtil.getPersistence().get("Schedule", schCrit);
         if (!schObj.isEmpty()) {
            Row schRow = schObj.getFirstRow("Schedule");
            scheduleId = (Long)schRow.get("SCHEDULE_ID");
            Criteria crit = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "TASK_ID"), taskId, 0);
            crit = crit.and(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleId, 0));
            crit = crit.and(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DOMAIN_NAME"), domainName, 0));
            DataObject obj = CommonUtil.getPersistence().get("SSPSchedulerReportOUs", crit);
            if (!obj.isEmpty()) {
               Iterator it = obj.getRows("SSPSchedulerReportOUs");

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  String dn = (String)r.get("OU_DISTINGUISHED_NAME");
                  containerList.add(dn);
               }
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return containerList;
   }

   public static String makeDirectory(String scheduleName, String filePath) {
      String dir = "";

      try {
         Long time = System.currentTimeMillis();
         Date date = new Date(time);
         String dateFormat = "MMMddyyyy";
         String timeFormat = "hh-mm-ss";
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
         var14.printStackTrace();
      }

      return dir;
   }

   public static Object addScheduler(Hashtable scheduleProps, Long taskId) {
      Object scheduleId = new Long(-1L);

      try {
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         scheduleId = addSchedule(obj, scheduleProps, taskId);
         CommonUtil.getPersistence().update(obj);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return scheduleId;
   }

   public Object updateMobileScheduler(Hashtable scheduleProps, HttpServletRequest request) {
      Object newSchId = new Long(-1L);

      try {
         Long scheduleId = (Long)scheduleProps.get("SCHEDULE_ID");
         deleteScheduler(scheduleId);
         Long taskId = (Long)scheduleProps.get("TASK_ID");
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         newSchId = addSchedule(obj, scheduleProps, taskId);
         CommonUtil.getPersistence().add(obj);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return newSchId;
   }

   public static Properties updateScheduler(Hashtable hash) {
      Properties resProp = new Properties();

      try {
         Long scheduleId = -1L;
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), (String)hash.get("SCHEDULE_NAME"), 0);
         DataObject obj = CommonUtil.getPersistence().get("Schedule", crit);
         LOGMSG.log(Level.INFO, "DO : " + obj);
         if (!obj.isEmpty()) {
            new Long(-1L);
            Row scheduleRow = obj.getFirstRow("Schedule");
            scheduleId = (Long)scheduleRow.get("SCHEDULE_ID");
            Criteria calendarCriteria = new Criteria(Column.getColumn("Calendar", "SCHEDULE_ID"), scheduleId, 0);
            Criteria periodCriteria = new Criteria(Column.getColumn("Periodic", "SCHEDULE_ID"), scheduleId, 0);
            DataObject calendarObj = CommonUtil.getPersistence().get("Calendar", calendarCriteria);
            DataObject periodObj = CommonUtil.getPersistence().get("Periodic", periodCriteria);
            Row r = null;
            String scheduleType = (String)hash.get("SCHEDULE_TYPE");
            LOGMSG.log(Level.INFO, "SCH_TYPE : " + scheduleType + " :: MAP :: " + hash);
            String unitOfTime = "Hours";
            Long timeOfDay = (Long)hash.get("TIME_OF_DAY");
            Long minOfHour = (Long)hash.get("MINS_OF_HOUR");
            if (minOfHour != null && !minOfHour.equals(0L)) {
               timeOfDay = timeOfDay * 60L + minOfHour;
               unitOfTime = "Minutes";
            }

            Long nextRun;
            if ("Hourly".equalsIgnoreCase(scheduleType)) {
               CommonUtil.getPersistence().delete(calendarCriteria);
               if (periodObj.isEmpty()) {
                  r = new Row("Periodic");
                  r.set("SCHEDULE_ID", scheduleId);
                  r.set("UNIT_OF_TIME", unitOfTime);
                  r.set("TIME_PERIOD", timeOfDay);
                  periodObj.addRow(r);
               } else {
                  r = periodObj.getFirstRow("Periodic");
                  r.set("TIME_PERIOD", timeOfDay);
                  periodObj.updateRow(r);
               }

               nextRun = ScheduleUtil.calculateNextScheduleTime(periodObj, new Long(-1L), false);
               CommonUtil.getPersistence().update(periodObj);
            } else {
               Integer dayOfWeek = (Integer)hash.get("DAY_OF_WEEK");
               Integer dateOfMonth = (Integer)hash.get("DATE_OF_MONTH");
               CommonUtil.getPersistence().delete(periodCriteria);
               if (calendarObj.isEmpty()) {
                  r = new Row("Calendar");
                  r.set("SCHEDULE_ID", scheduleId);
                  r.set("UNIT_OF_TIME", unitOfTime);
                  r.set("REPEAT_FREQUENCY", scheduleType);
                  r.set("TIME_OF_DAY", timeOfDay);
                  SchedulerConfiguration.fillCalendarProperties(scheduleType, dayOfWeek, dateOfMonth, r);
                  calendarObj.addRow(r);
               } else {
                  r = calendarObj.getFirstRow("Calendar");
                  r.set("REPEAT_FREQUENCY", scheduleType);
                  r.set("TIME_OF_DAY", timeOfDay);
                  r.set("UNIT_OF_TIME", unitOfTime);
                  SchedulerConfiguration.fillCalendarProperties(scheduleType, dayOfWeek, dateOfMonth, r);
                  calendarObj.updateRow(r);
               }

               nextRun = ScheduleUtil.calculateNextScheduleTime(calendarObj, new Long(-1L), false);
               CommonUtil.getPersistence().update(calendarObj);
            }

            Criteria c = new Criteria(Column.getColumn("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
            DataObject taskInpObj = CommonUtil.getPersistence().get("Task_Input", c);
            if (!taskInpObj.isEmpty()) {
               Row schTaskRow = taskInpObj.getFirstRow("Task_Input");
               Long adminStatus = (Long)hash.get("ADMIN_STATUS");
               schTaskRow.set("ADMIN_STATUS", adminStatus);
               schTaskRow.set("SCHEDULE_TIME", new Timestamp(nextRun));
               taskInpObj.updateRow(schTaskRow);
               CommonUtil.getPersistence().update(taskInpObj);
            }
         }

         resProp.put("SCHEDULE_ID", scheduleId);
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      return resProp;
   }

   public static void fillSchedulerProps(Hashtable hash, HttpServletRequest request) {
      String schType = request.getParameter("SCHEDULE_TYPE");
      hash.put("SCHEDULE_TYPE", schType);
      Long timeOfDay = Long.parseLong(request.getParameter("TIME_OF_DAY"));
      Long minOfHours = Long.parseLong(request.getParameter("MINS_OF_HOUR"));
      hash.put("TIME_OF_DAY", timeOfDay);
      hash.put("MINS_OF_HOUR", minOfHours);
      if (schType.equalsIgnoreCase("weekly")) {
         hash.put("DAY_OF_WEEK", Integer.parseInt(request.getParameter("DAY_OF_WEEK")));
      } else if (schType.equalsIgnoreCase("monthly")) {
         hash.put("DATE_OF_MONTH", Integer.parseInt(request.getParameter("DATE_OF_MONTH")));
      }
   }

   public static void fillSQASchedulerDetails(Long scheduleId, Hashtable props) {
      try {
         Criteria crit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = CommonUtil.getPersistence().get("Schedule", crit);
         Row row = obj.getFirstRow("Schedule");
         props.put("SCHEDULE_NAME", (String)row.get("SCHEDULE_NAME"));
         props.put("DESCRIPTION", (String)row.get("DESCRIPTION"));
         crit = new Criteria(Column.getColumn("Periodic", "SCHEDULE_ID"), scheduleId, 0);
         obj = CommonUtil.getPersistence().get("Periodic", crit);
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
            obj = CommonUtil.getPersistence().get("Calendar", crit);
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
         obj = CommonUtil.getPersistence().get("Task_Input", crit);
         row = obj.getFirstRow("Task_Input");
         props.put("NEXT_SCHEDULE_TIME", (Timestamp)row.get("SCHEDULE_TIME"));
         props.put("ADMIN_STATUS", (Integer)row.get("ADMIN_STATUS"));
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public String run(Long scheduleId) {
      String status = "success";

      try {
         String className = "";
         Criteria crit = new Criteria(Column.getColumn("Scheduled_Task", "SCHEDULE_ID"), scheduleId, 0);
         DataObject taskDO = CommonUtil.getPersistence().get(new ArrayList<>(Arrays.asList("TaskEngine_Task", "Scheduled_Task")), crit);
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
            LOGMSG.log(Level.INFO, "No task class found for the schedule Id : " + scheduleId);
            status = "adssp.common.text.failure";
         }
      } catch (Exception var8) {
         var8.printStackTrace();
         status = var8.getMessage();
      }

      return status;
   }

   public static Properties getForceStatus(String userName, String domainName, Boolean skipPolicySelection) {
      Properties prop = new Properties();
      boolean resultStatus = false;
      Long policyId = -1L;

      try {
         Properties userPro = UserUtil.getUserObjectDetails(
            userName, domainName, new String[]{"distinguishedName", "objectGUID", "memberOf", "primaryGroupID", "objectSID"}, true
         );
         String userDN = ((String)((ArrayList)userPro.get("distinguishedName")).get(0)).toLowerCase();
         String objGUID = (String)((ArrayList)userPro.get("objectGUID")).get(0);
         String primaryGroup = GroupUtil.getPrimaryGroup(domainName, (String)((ArrayList)userPro.get("primaryGroupID")).get(0));
         ArrayList userGroups = (ArrayList)userPro.get("memberOf");
         if (primaryGroup != null) {
            userGroups.add(primaryGroup);
         }

         Hashtable userProps = PolicyHandler.checkUserPermission(domainName, userDN, userGroups);
         Boolean status = (Boolean)userProps.get("status");
         boolean isUserRestrict = PolicyHandler.isUserRestricted(objGUID);
         if (!isUserRestrict && status) {
            policyId = (Long)userProps.get("policyId");
            Long loginId = ADMPUserHandler.getLoginId(userName, domainName);
            if (loginId == null) {
               try {
                  LicenseUtil.isUserCountExceeded();
                  loginId = 0L;
               } catch (Exception var23) {
                  prop.put("licenseLimitExceeded", true);
                  prop.put("status", resultStatus);
                  prop.put("policyId", policyId);
                  return prop;
               }
            }

            EnrollmentToken productEnrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, userName, domainName, policyId, new JSONObject());
            if (loginId == 0L) {
               loginId = productEnrollmentToken.getLoginId();
            }

            if (resultStatus = !productEnrollmentToken.isEnrolled()) {
               if (skipPolicySelection) {
                  resultStatus = EnrollmentHandler.isEnrollmentEnabled(policyId, loginId);
               } else {
                  try {
                     SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("Task_Input"));
                     sq.addSelectColumn(Column.getColumn("Task_Input", "*"));
                     Join join = new Join("Task_Input", "SSPEnrollmentLogonScript", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2);
                     sq.addJoin(join);
                     Criteria crit = new Criteria(Column.getColumn("SSPEnrollmentLogonScript", "POLICY_ID"), policyId, 0, false);
                     sq.setCriteria(crit);
                     DataObject dataObj = CommonUtil.getPersistence().get(sq);
                     if (!dataObj.isEmpty()) {
                        Row row = dataObj.getFirstRow("Task_Input");
                        int adminStatus = (Integer)row.get("ADMIN_STATUS");
                        if (adminStatus == SchedulerUtil.ADMIN_STATUS_DISABLE) {
                           resultStatus = false;
                        }
                     } else {
                        resultStatus = false;
                     }
                  } catch (Exception var22) {
                     var22.printStackTrace();
                  }
               }

               if (resultStatus && !productEnrollmentToken.containsEnrollableAuths()) {
                  resultStatus = false;
                  prop.put("isUserCanCompleteEnrollment", false);
               }
            }
         } else {
            resultStatus = false;
         }
      } catch (Exception var24) {
         resultStatus = false;
         var24.printStackTrace();
      }

      LOGMSG.log(
         Level.INFO,
         "userName : "
            + userName
            + " | domainName : "
            + domainName
            + " | skipPolicySelection : "
            + skipPolicySelection
            + " | Should force to enroll? : "
            + resultStatus
      );
      prop.put("status", resultStatus);
      prop.put("policyId", policyId);
      return prop;
   }

   public static void deleteScheduleDomainMapping(Long scheduleId) {
      try {
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), scheduleId, 0));
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static Long createSchedule(String scheduleName, String description) {
      Long scheduleId = 0L;

      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("Schedule");
         r.set("SCHEDULE_NAME", scheduleName);
         r.set("DESCRIPTION", description);
         dataObject.addRow(r);
         CommonUtil.getPersistence().add(dataObject);
         scheduleId = (Long)r.get("SCHEDULE_ID");
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return scheduleId;
   }

   public static JSONArray getDontInheritOUsList(long schId) {
      JSONArray domainlist = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSchedulerReportOUs", "SCHEDULE_ID"), schId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPSchedulerReportOUs", "DONT_INHERIT_OUS"), true, 0));
         DataObject obj = CommonUtil.getPersistence().get("SSPSchedulerReportOUs", crit);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("SSPSchedulerReportOUs");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               domainlist.put((String)r.get("DOMAIN_NAME"));
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return domainlist;
   }
}
