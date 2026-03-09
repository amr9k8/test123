package com.manageengine.adssp.server.reports;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportSchedulerHandler {
   private static Logger logger = Logger.getLogger(ReportSchedulerHandler.class.getName());
   public static final String SSP_REPORTS_SCHEDULER = "SSPReportsScheduler";
   public static final String REPORT_SCHEDULER_MODULE = "ReportScheduler";
   public static final String USER_REP = "1";
   public static final String AUDIT_REP = "2";
   public static final String ENROLL_REP = "3";
   public static final Long PWD_EXPIRY_REP = 2L;
   public static final Long ACC_EXPIRY_REP = 4L;
   public static final Long NON_ENROLL_REP = 105L;
   public static final Long ENROLLED_USER_REP = 104L;
   public static String categoryClasses = "{1:\"com.adventnet.sym.adsm.common.server.taskengine.ScheduleUserReps\", 2:\"com.adventnet.sym.adsm.common.server.taskengine.ScheduleSSPReps\", 3:\"com.adventnet.sym.adsm.common.server.taskengine.ScheduleSSPReps\"}";
   public static String[] columnHeaderNames = new String[]{
      "adssp.common.text.scheduler_name",
      "adssp.reports.common.text.description",
      "adssp.common.text.report_names",
      "adssp.common.text.schedule_frequency",
      "adssp.admin.schedulelist.column.schedule_next_run",
      "adssp.common.text.notification_email_address",
      "adssp.configuration.tech_side_heading"
   };
   public static String auditPeriod = "[{\"CLIENT_VALUE\":\"adssp.report.common.select_element_client_text_today\",\"SERVER_VALUE\":\"today\"},{\"CLIENT_VALUE\":\"adssp.report.common.select_element_client_text_yesterday\",\"SERVER_VALUE\":\"yesterday\"},{\"CLIENT_VALUE\":\"adssp.report.common.select_element_client_text_this_week\",\"SERVER_VALUE\":\"thisWeek\"},{\"CLIENT_VALUE\":\"adssp.report.common.select_element_client_text_last_7_days\",\"SERVER_VALUE\":\"Last_7_Days\"},{\"CLIENT_VALUE\":\"adssp.report.common.select_element_client_text_last_week\",\"SERVER_VALUE\":\"lastWeek\"},{\"CLIENT_VALUE\":\"adssp.report.common.select_element_client_text_this_month\",\"SERVER_VALUE\":\"thisMonth\"},{\"CLIENT_VALUE\":\"adssp.report.common.select_element_client_text_last_30_days\",\"SERVER_VALUE\":\"Last_30_Days\"},{\"CLIENT_VALUE\":\"adssp.report.common.select_element_client_text_last_month\",\"SERVER_VALUE\":\"lastMonth\"}]";

   public static JSONObject getSchedulerProps(Long scheduleId, Long loginId) {
      return (JSONObject)getSchedulersProps(scheduleId, loginId, new JSONObject()).get(0);
   }

   public static ArrayList getSchedulersProps(Long loginId, JSONObject requestObj) {
      return getSchedulersProps(null, loginId, requestObj);
   }

   public static ArrayList getSchedulersProps(Long scheduleId, Long loginId, JSONObject requestObj) {
      ArrayList schedulersProps = new ArrayList();

      try {
         String searchString = requestObj.optString("SEARCH_STRING", "");
         String sortColumnName = requestObj.optString("SORT_COLUMN_NAME", "SCHEDULE_NAME");
         boolean isAscending = requestObj.optBoolean("IS_ASCENDING", true);
         JSONObject navigationDetails = requestObj.optJSONObject("NAVIGATION_DETAILS");
         boolean isLoginIdExist = loginId != null;
         Criteria crit = null;
         if (ADSSPRoleHandler.isDefaultAdmin(loginId)) {
            loginId = null;
         }

         Criteria loginCrit = new Criteria(Column.getColumn("SSPReportsScheduler", "LOGIN_ID"), loginId, 0);
         Criteria schCrit = new Criteria(Column.getColumn("SSPReportsScheduler", "SCHEDULE_ID"), scheduleId, 0);
         if (loginId != null) {
            crit = loginCrit;
         }

         if (scheduleId != null) {
            crit = crit != null ? crit.and(schCrit) : schCrit;
         }

         SelectQuery query = new SelectQueryImpl(new Table("SSPReportsScheduler"));
         query.addJoin(new Join(new Table("SSPReportsScheduler"), new Table("Schedule"), new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
         query.addJoin(new Join(new Table("SSPReportsScheduler"), new Table("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         if (!searchString.equalsIgnoreCase("")) {
            Criteria searchcrit = new Criteria(Column.getColumn("Schedule", "SCHEDULE_NAME"), QueryUtil.mickeyCriteriaEscape(searchString), 12, false);
            crit = crit != null ? crit.and(searchcrit) : searchcrit;
         }

         if (!sortColumnName.equalsIgnoreCase("")) {
            query.addSortColumn(new SortColumn(Column.getColumn("Schedule", sortColumnName), isAscending));
         }

         query.setCriteria(crit);
         if (navigationDetails != null && navigationDetails.length() != 0) {
            int totalRecords = QueryUtil.getQueryResultCount(query);
            CommonUtil.getRangeforNavData(navigationDetails, totalRecords);
            query.setRange(new Range(navigationDetails.getInt("START_COUNT"), navigationDetails.getInt("RECORDS_PER_PAGE")));
         }

         query.addSelectColumn(Column.getColumn("SSPReportsScheduler", "*"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         query.addSelectColumn(Column.getColumn("AaaLogin", "DOMAINNAME"));
         query.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_NAME"));
         Connection connection = null;
         DataSet dataSet = null;

         try {
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();
            dataSet = relationalAPI.executeQuery(query, connection);

            while (dataSet.next()) {
               Long schId = (Long)dataSet.getValue("SCHEDULE_ID");
               JSONObject props = new JSONObject();
               props.put("SCHEDULE_ID", schId);
               props.put("CREATED_TIME", dataSet.getValue("CREATED_TIME"));
               props.put("MODIFIED_TIME", dataSet.getValue("MODIFIED_TIME"));
               props.put("LOGIN_ID", (Long)dataSet.getValue("LOGIN_ID"));
               if (ADSSPRoleHandler.isADSSPUser((Long)dataSet.getValue("LOGIN_ID"))) {
                  String domainName = (String)dataSet.getValue("DOMAINNAME");
                  domainName = !StringUtil.isEmpty(domainName) ? CommonUtil.adSelfServiceUserDomainNameTranslation(domainName) : null;
                  props.put("TECHNICIAN_NAME", (String)dataSet.getValue("NAME") + "(" + domainName + ")");
               } else {
                  props.put(
                     "TECHNICIAN_NAME",
                     (String)dataSet.getValue("NAME")
                        + "("
                        + DomainHandler.getDomainData("DOMAIN_NAME", (String)dataSet.getValue("DOMAINNAME"), "DOMAIN_DISPLAY_NAME")
                        + ")"
                  );
               }

               SchedulerHandler.getInstance();
               props = SchedulerHandler.getSchedulerProps(schId, props, true);
               if (isLoginIdExist) {
                  props.put("STORAGE_PATH", FileUtil.maskInstallationDirectory(props.optString("STORAGE_PATH")));
               } else {
                  props.put("STORAGE_PATH", props.optString("STORAGE_PATH"));
               }

               schedulersProps.add(props);
            }
         } catch (Exception var23) {
            logger.log(Level.SEVERE, ":: Exception in the getSchedulersProps ::" + var23.getMessage(), (Throwable)var23);
         } finally {
            DBUtil.closeQuietly(connection, dataSet);
         }
      } catch (Exception var25) {
         logger.log(Level.SEVERE, ":: Exception in the getSchedulersProps ::" + var25.getMessage(), (Throwable)var25);
      }

      return schedulersProps;
   }

   public static void setSchedulerProps(HttpServletRequest request, JSONObject requestObj) throws Exception {
      try {
         Long loginId = (Long)requestObj.get("ADMP_SESSION_LOGIN_ID");
         DataObject obj = CommonUtil.getPersistence().constructDataObject();
         JSONObject scheduleProps = new JSONObject();
         ArrayList reportIds = new ArrayList();
         String nAdmin = requestObj.optString("NOTIFY_ADMIN", "false");
         String nManager = requestObj.optString("NOTIFY_MANAGER", "false");
         String catId = requestObj.optString("REPORT_CATEGORY");
         String[] repIds = requestObj.optString("SELECTED_REPORTS").split(",");

         for (String repId : repIds) {
            int reportId = Integer.parseInt(repId);
            if (reportId == 109 && !ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.SQA_REPORT)) {
               throw new ADSSPException("adssp.login.permission_denied_contact_admin");
            }

            reportIds.add((long)reportId);
         }

         Long scheduleId = Long.parseLong(requestObj.optString("SCHEDULE_ID"));
         Criteria scheduleCrit = new Criteria(Column.getColumn("SSPReportsScheduler", "SCHEDULE_ID"), scheduleId, 0);
         DataObject scheduleObj = CommonUtil.getPersistence().get("SSPReportsScheduler", scheduleCrit);
         if (!scheduleObj.isEmpty()) {
            Row r = scheduleObj.getRow("SSPReportsScheduler");
            loginId = (Long)r.get("LOGIN_ID");
         }

         Long createdTime = Long.parseLong(requestObj.optString("CREATED_TIME", "0"));
         SchedulerHandler.getInstance();
         Long taskId = SchedulerHandler.getTaskID("com.manageengine.adssp.server.taskengine.ScheduleReportsTask");
         String schType = requestObj.optString("SCHEDULE_TYPE");
         Long timeOfDay = Long.parseLong(requestObj.optString("TIME_OF_DAY"));
         Long minOfHour = Long.parseLong(requestObj.optString("MINS_OF_HOUR"));
         scheduleProps.put("LOGIN_ID", loginId);
         scheduleProps.put("TASK_ID", taskId);
         scheduleProps.put("SCHEDULE_ID", scheduleId);
         scheduleProps.put("CREATED_TIME", scheduleId.equals(0) ? System.currentTimeMillis() : createdTime);
         scheduleProps.put("SCHEDULE_NAME", requestObj.optString("SCHEDULE_NAME"));
         scheduleProps.put("DESCRIPTION", requestObj.optString("DESCRIPTION"));
         scheduleProps.put("SCHEDULE_TYPE", schType);
         scheduleProps.put("DATE_OF_MONTH", Integer.parseInt(requestObj.optString("DATE_OF_MONTH", "1")));
         scheduleProps.put("DAY_OF_WEEK", Integer.parseInt(requestObj.optString("DAY_OF_WEEK", "1")));
         scheduleProps.put("TIME_OF_DAY", timeOfDay);
         scheduleProps.put("MINS_OF_HOUR", minOfHour);
         scheduleProps.put("ADMIN_STATUS", Integer.parseInt(requestObj.optString("ADMIN_STATUS")));
         scheduleProps.put("NOTIFY_ADMIN", nAdmin);
         scheduleProps.put("NOTIFY_MANAGER", nManager);
         if (nAdmin.equals("true") || nManager.equals("true")) {
            scheduleProps.put("EMAIL_ID", requestObj.optString("EMAIL_ID"));
            scheduleProps.put("STORAGE_PATH", FileUtil.unmaskInstallationDir(requestObj.optString("STORAGE_PATH")));
            scheduleProps.put("FILE_FORMAT", requestObj.optString("FILE_FORMAT"));
            scheduleProps.put("ATTACHMENT_TYPE", requestObj.optString("ATTACHMENT_TYPE"));
            scheduleProps.put("MAIL_SUBJECT", requestObj.optString("ADMIN_MAIL_SUBJECT"));
            scheduleProps.put("MAIL_CONTENT", requestObj.optString("ADMIN_MAIL_CONTENT"));
            scheduleProps.put("ADMIN_MAIL_PRIORITY", requestObj.optString("ADMIN_MAIL_PRIORITY"));
            if (requestObj.optString("MANAGER_MAIL_SUBJECT") != null && requestObj.optString("MANAGER_MAIL_CONTENT") != null) {
               scheduleProps.put("MANAGER_MAIL_SUBJECT", requestObj.optString("MANAGER_MAIL_SUBJECT"));
               scheduleProps.put("MANAGER_MAIL_CONTENT", requestObj.optString("MANAGER_MAIL_CONTENT"));
               scheduleProps.put("MANAGER_FILE_FORMAT", requestObj.optString("MANAGER_FILE_FORMAT"));
               scheduleProps.put("MANAGER_ATTACHMENT_TYPE", requestObj.optString("MANAGER_ATTACHMENT_TYPE"));
            }
         }

         scheduleProps.put("MAPPING_REPORTS", reportIds);
         if (requestObj.has("DOMAINS")) {
            scheduleProps.put("DOMAINS", new JSONArray(requestObj.optString("DOMAINS")));
         }

         JSONObject defTaskProps = new JSONObject();
         defTaskProps.put("REPORT_CATEGORY_ID", catId);
         defTaskProps.put("NOTIFY_ADMIN", nAdmin);
         defTaskProps.put("NOTIFY_MANAGER", nManager);
         defTaskProps.put("TIME_OF_DAY", timeOfDay);
         defTaskProps.put("MINS_OF_HOUR", minOfHour);
         JSONArray selectedReportCategoryList = new JSONArray(requestObj.optString("SELECTED_REPORT_LIST", null));

         for (int sRCL = 0; sRCL < selectedReportCategoryList.length(); sRCL++) {
            JSONArray selectedReportList = selectedReportCategoryList.getJSONObject(sRCL).getJSONArray("REPORT_LIST");

            for (int sRL = 0; sRL < selectedReportList.length(); sRL++) {
               JSONObject selectedReportObj = selectedReportList.getJSONObject(sRL);
               String reportId = selectedReportObj.optString("REPORT_ID", null);
               if (reportId.equalsIgnoreCase(String.valueOf(106)) && StringUtil.isEmpty(ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_STATE"))) {
                  throw new Exception("Identity Verification Failure report not available at the moment.");
               }

               JSONArray scheduleElementsArr = selectedReportObj.optJSONArray("SCHEDULE_ELEMENTS");

               for (int sE = 0; sE < scheduleElementsArr.length(); sE++) {
                  JSONObject schedEleObj = scheduleElementsArr.getJSONObject(sE);
                  defTaskProps.put(
                     schedEleObj.optString("name", null) + "_" + reportId,
                     schedEleObj.has("ELEMENT_VALUE") && schedEleObj.get("ELEMENT_VALUE") != null
                        ? schedEleObj.get("ELEMENT_VALUE")
                        : schedEleObj.get("DEFAULT_VALUE")
                  );
               }
            }
         }

         scheduleProps.put("DEFAULT_TASK_PROPS", defTaskProps);
         scheduleProps.put("SCHEDULER_MODULE", "ReportScheduler");
         SchedulerHandler.getInstance();
         Object schId = SchedulerHandler.updateReportScheduler(request, scheduleProps, false);
         addReportsSchedulerTable(scheduleProps, obj, schId);
         CommonUtil.getPersistence().add(obj);
      } catch (Exception var28) {
         logger.log(Level.SEVERE, ":: Exception in the setSchedulerProps ::" + var28.getMessage(), (Throwable)var28);
         throw new Exception(var28.getMessage());
      }
   }

   public static boolean deleteScheduler(Long scheduleId, Long loginId) {
      boolean isDeleted = false;

      try {
         String domainName = DomainHandler.getDomainName(loginId);
         if (!isReportScheduler(scheduleId)) {
            throw new ADSSPException("adssp.scheduler.common.del_sch_no_privilege");
         }

         Criteria crit = new Criteria(Column.getColumn("SSPReportsScheduler", "SCHEDULE_ID"), scheduleId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPReportsScheduler", "LOGIN_ID"), loginId, 0));
         DataObject obj = DBUtil.getDataObject("SSPReportsScheduler", crit);
         if (!obj.isEmpty() || ADSSPRoleHandler.isDefaultAdmin(loginId)) {
            if (!SchedulerHandler.deleteScheduler(scheduleId, domainName, DomainHandler.getAllowedDomainList(loginId))) {
               SchedulerHandler.changeScheduleOwner("SSPReportsScheduler", crit, "LOGIN_ID", TechnicianUtil.getDefaultAdminLoginId());
            }

            isDeleted = true;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in deleteScheduler ::" + var6.getMessage(), (Throwable)var6);
      }

      return isDeleted;
   }

   public static void addReportsSchedulerTable(JSONObject props, DataObject obj, Object scheduleId) {
      try {
         Row r = new Row("SSPReportsScheduler");
         r.set("SCHEDULE_ID", scheduleId);
         r.set("CREATED_TIME", props.get("CREATED_TIME"));
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         r.set("LOGIN_ID", (Long)props.get("LOGIN_ID"));
         r.set("EXCLUDE_DISABLED_USERS", false);
         r.set("EXCLUDE_SMARTCARD_USERS", false);
         obj.addRow(r);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in addReportsSchedulerTable ::" + var4.getMessage(), (Throwable)var4);
      }
   }

   public static void setAvailableList(HttpServletRequest request, JSONObject requestObj, ArrayList scheduleProps) {
      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

         for (int i = 0; i < scheduleProps.size(); i++) {
            JSONObject props = (JSONObject)scheduleProps.get(i);
            JSONObject inputParams = (JSONObject)props.get("inputParams");
            if (inputParams == null) {
               inputParams = new JSONObject();
            }

            Long schId = (Long)props.get("SCHEDULE_ID");
            String desciption = props.optString("DESCRIPTION", null);
            props.put("DESCRIPTION", !desciption.equals("") ? desciption : "-");
            boolean isEnabled = (Integer)props.get("ADMIN_STATUS") == 3;
            JSONArray rIds = props.optJSONArray("SCHEDULED_REPORT_IDS");
            JSONObject names = rIds != null && rIds.length() > 0 ? SchedulerUtil.getReportNames(rIds) : null;
            String repNames = "-";
            if (names != null && names.length() > 0) {
               repNames = "";
               Iterator it = names.keys();

               while (it.hasNext()) {
                  String id = (String)it.next();
                  String name = rb.getString((String)names.get(id));
                  repNames = repNames + (!repNames.equals("") ? ", " + name : name);
               }
            }

            String nextRun = "-";
            if (((Date)props.get("NEXT_SCHEDULE_TIME")).getTime() != 0L) {
               nextRun = TimeZoneUtil.getTimeInCustomFormat(((Date)props.get("NEXT_SCHEDULE_TIME")).getTime(), requestObj);
            }

            String nAdmin = inputParams.optString("NOTIFY_ADMIN", null);
            String adMail = "true".equals(nAdmin) ? (String)props.get("EMAIL_ID") : "-";
            String technicianName = (String)props.get("TECHNICIAN_NAME");
            new ArrayList();
            JSONObject map = new JSONObject();
            map.put("TIME_OF_DAY", (Long)props.get("TIME_OF_DAY"));
            map.put("TIME_PERIOD", props.optString("TIME_PERIOD", null));
            map.put("SCHEDULE_TYPE", (String)props.get("SCHEDULE_TYPE"));
            map.put("DAY_OF_WEEK", props.optString("DAY_OF_WEEK", null));
            map.put("DATE_OF_MONTH", props.optString("DATE_OF_MONTH", null));
            if (inputParams.has("MINS_OF_HOUR") && inputParams.get("MINS_OF_HOUR") != null) {
               map.put("MINS_OF_HOUR", Long.parseLong((String)inputParams.get("MINS_OF_HOUR")));
               map.put("TIME_OF_DAY", Long.parseLong((String)inputParams.get("TIME_OF_DAY")));
            }

            props.put("REPORT_NAMES", repNames);
            props.put("SCHEDULER_FREQUENCY", SchedulerUtil.getScheduledTimeFormat(request, map));
            props.put("NEXT_RUN_TIME", nextRun);
            props.put("EMAIL_ADDRESS", adMail);
            props.put("TECHNICIAN_NAME", technicianName);
            props.put("IS_ENABLED", isEnabled);
         }
      } catch (Exception var19) {
         logger.log(Level.SEVERE, ":: Exception in the setAvailableList ::" + var19.getMessage(), (Throwable)var19);
      }
   }

   public static void setSelectedReports(JSONArray reportCategList, JSONArray selectedReportMenu, JSONObject reportSchedulerDetails) {
      try {
         JSONArray selectedReports = reportSchedulerDetails.getJSONArray("SCHEDULED_REPORT_IDS");
         JSONObject inputParams = reportSchedulerDetails.getJSONObject("inputParams");

         for (int i = 0; i < reportCategList.length(); i++) {
            JSONObject reportCategListObj = reportCategList.getJSONObject(i);
            JSONArray reportList = reportCategListObj.getJSONArray("REPORT_LIST");
            JSONArray selectedReportList = new JSONArray();

            for (int j = 0; j < reportList.length(); j++) {
               boolean isSelected = false;
               JSONObject reportObj = reportList.getJSONObject(j);
               int k = 0;

               while (true) {
                  if (k < selectedReports.length()) {
                     if (!reportObj.get("REPORT_ID").equals(selectedReports.get(k).toString())) {
                        k++;
                        continue;
                     }

                     isSelected = true;
                  }

                  reportObj.put("IS_SELECTED", isSelected);
                  if (isSelected) {
                     reportCategListObj.put("IS_SELECTED", true);
                     JSONObject reportObjCopy = new JSONObject(reportObj.toString());
                     JSONArray scheduleElementsArr = reportObjCopy.optJSONArray("SCHEDULE_ELEMENTS");
                     setScheduleElementsSelectedValue(reportObjCopy.optString("REPORT_ID", null), scheduleElementsArr, inputParams);
                     reportObjCopy.put("SCHEDULE_ELEMENTS", scheduleElementsArr);
                     selectedReportList.put(reportObjCopy);
                  }
                  break;
               }
            }

            if (reportCategListObj.optBoolean("IS_SELECTED", false)) {
               JSONObject reportMenuObjCopy = new JSONObject(reportCategListObj, JSONObject.getNames(reportCategListObj));
               reportMenuObjCopy.put("REPORT_LIST", selectedReportList);
               selectedReportMenu.put(reportMenuObjCopy);
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, ":: Exception  in the setSelectedReports ::" + var14.getMessage(), (Throwable)var14);
      }
   }

   public static void setScheduleElementsSelectedValue(String reportId, JSONArray scheduleElementsArr, JSONObject inputParams) {
      try {
         for (int sE = 0; sE < scheduleElementsArr.length(); sE++) {
            JSONObject schedEleObj = scheduleElementsArr.getJSONObject(sE);
            Object defValue = inputParams.optString(schedEleObj.optString("name", null) + "_" + reportId, schedEleObj.optString("DEFAULT_VALUE", null));
            if (schedEleObj.get("TYPE").equals("checkbox")) {
               defValue = ((String)defValue).equalsIgnoreCase("true");
            }

            schedEleObj.put("ELEMENT_VALUE", defValue);
            schedEleObj.put("DEFAULT_VALUE", defValue);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in the setScheduleElementsSelectedValue ::" + var6.getMessage(), (Throwable)var6);
      }
   }

   public static void updateSelectedOUs(JSONObject reportSchedulerDetails) {
      try {
         JSONObject selectedOuDetails = new JSONObject();
         JSONArray scheduledDomains = reportSchedulerDetails.getJSONArray("SCHEDULED_DOMAINS");
         JSONObject domainVsOUs = reportSchedulerDetails.optJSONObject("DOMAIN_VS_OUS_DETAILS");

         for (int i = 0; i < scheduledDomains.length(); i++) {
            String domainName = (String)scheduledDomains.get(i);
            JSONArray selectedOus = new JSONArray();
            if (domainVsOUs.has(domainName)) {
               JSONArray selectedOuList = domainVsOUs.optJSONArray(domainName);
               String defaultNamingContext = DomainHandler.getDefaultNamingContext(domainName);
               String domainDNSName = DomainHandler.getDomainDNSName(domainName);

               for (int j = 0; j < selectedOuList.length(); j++) {
                  JSONObject selectedOu = new JSONObject();
                  JSONObject ouDetails = selectedOuList.getJSONObject(j);
                  String ouDn = ouDetails.getString("DISTINGUISHED_NAME");
                  String ouName = StringUtil.getOUName(ouDn);
                  selectedOu.put("NAME", ouName);
                  selectedOu.put("DISTINGUISHED_NAME", ouDn);
                  selectedOu.put("OBJECT_GUID", ouDetails.getString("OBJECT_GUID"));
                  selectedOu.put("OU_PATH", OUUtil.getOUPath(domainName, domainDNSName, defaultNamingContext, ouDn));
                  selectedOus.put(selectedOu);
               }
            }

            selectedOuDetails.put(domainName, selectedOus);
         }

         reportSchedulerDetails.put("SELECTED_OUS", selectedOuDetails);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, ":: Exception in the updateSelectedOUs ::" + var15.getMessage(), (Throwable)var15);
      }
   }

   public static JSONArray getReportList(HttpServletRequest request) {
      JSONArray reportsCategoryArr = new JSONArray();
      DataObject categoryObject = ReportUtil.getReportCategories();
      DataObject reportObject = ReportUtil.getReports(request);
      boolean hideSQAReport = false;
      if (!ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.SQA_REPORT)) {
         hideSQAReport = true;
      }

      try {
         Iterator it = categoryObject.getRows("ADSMReportCategory");

         while (it.hasNext()) {
            JSONObject reportCategory = new JSONObject();
            Row r = (Row)it.next();
            Long category_id = (Long)r.get("REPORT_CATEGORY_ID");
            reportCategory.put("REPORT_CATEGORY_NAME", r.get("REPORT_CATEGORY_NAME"));
            reportCategory.put("REPORT_CATEGORY_ID", category_id.toString());
            JSONObject scheduleElements = getScheduleElements(category_id);
            Column col = new Column("ADSMReports", "SUB_CATEGORY_ID");
            Criteria crit = new Criteria(col, category_id, 0);
            Iterator reports = reportObject.getRows("ADSMReports", crit);
            ArrayList reportList = new ArrayList();

            while (reports.hasNext()) {
               JSONObject reportObj = new JSONObject();
               Row report = (Row)reports.next();
               String reportName = (String)report.get("REPORT_NAME");
               String reportId = ((Integer)report.get("REPORT_ID")).toString();
               if (!reportId.equalsIgnoreCase("112")
                  && (!reportId.equalsIgnoreCase("109") || !hideSQAReport)
                  && (!reportId.equalsIgnoreCase(String.valueOf(106)) || !StringUtil.isEmpty(ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_STATE")))) {
                  JSONArray scheduleElementsArr = new JSONArray();
                  if (scheduleElements.has(reportId)) {
                     scheduleElementsArr = scheduleElements.getJSONArray(reportId);
                  }

                  if (scheduleElements.has("CATEGORY_ELEMENT")) {
                     JSONArray scheduleElementCatElementArr = scheduleElements.getJSONArray("CATEGORY_ELEMENT");

                     for (int i = 0; i < scheduleElementCatElementArr.length(); i++) {
                        scheduleElementsArr.put(scheduleElementCatElementArr.get(i));
                     }
                  }

                  reportObj.put("REPORT_NAME", reportName);
                  reportObj.put("REPORT_ID", reportId);
                  reportObj.put("IS_EDIT", scheduleElementsArr.length() > 0);
                  reportObj.put("SCHEDULE_ELEMENTS", scheduleElementsArr);
                  reportObj.put("CATEGORY_ID", category_id.toString());
                  reportList.add(reportObj);
               }
            }

            reportCategory.put("REPORT_LIST", reportList);
            reportsCategoryArr.put(reportCategory);
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, ":: Exception in the updateSelectedOUs ::" + var21.getMessage(), (Throwable)var21);
      }

      return reportsCategoryArr;
   }

   public static JSONObject getScheduleElements(Long categoryId) {
      JSONObject scheduleElementObj = new JSONObject();

      try {
         String[] tableNames = new String[]{"ScheduleReportElementMap", "ScheduleCategoryElementMap"};

         for (int i = 0; i < tableNames.length; i++) {
            DataObject obj = SchedulerUtil.getScheduleElements(categoryId, tableNames[i]);
            if (!obj.isEmpty()) {
               Iterator catIt = obj.getRows(tableNames[i]);

               while (catIt.hasNext()) {
                  Row catR = (Row)catIt.next();
                  Long eleId = (Long)catR.get("SCHEDULE_ELEMENT_ID");
                  String keyName = "CATEGORY_ELEMENT";
                  if (tableNames[i].equalsIgnoreCase("ScheduleReportElementMap")) {
                     keyName = ((Integer)catR.get("REPORT_ID")).toString();
                  }

                  JSONArray scheduleElementArr = new JSONArray();
                  if (scheduleElementObj.has(keyName)) {
                     scheduleElementArr = scheduleElementObj.getJSONArray(keyName);
                  }

                  JSONObject scheduleElement = new JSONObject();
                  Iterator eleIt = obj.getRows("ScheduleElement", new Criteria(Column.getColumn("ScheduleElement", "SCHEDULE_ELEMENT_ID"), eleId, 0));

                  while (eleIt.hasNext()) {
                     Row eleR = (Row)eleIt.next();
                     scheduleElement.put("TYPE", eleR.get("TYPE"));
                     Object defValue = eleR.get("DEFAULT_VALUE");
                     if (eleR.get("TYPE").equals("checkbox")) {
                        defValue = ((String)defValue).equalsIgnoreCase("true");
                     } else if (eleR.get("TYPE").equals("select")) {
                        Iterator selAttIt = obj.getRows(
                           "ScheduleSelectElementAttr", new Criteria(Column.getColumn("ScheduleSelectElementAttr", "SCHEDULE_ELEMENT_ID"), eleId, 0)
                        );
                        JSONArray auditPeriodArr = new JSONArray();

                        while (selAttIt.hasNext()) {
                           Row selAttR = (Row)selAttIt.next();
                           JSONObject auditPeriodObj = new JSONObject();
                           auditPeriodObj.put("CLIENT_VALUE", selAttR.get("CLIENT_VALUE"));
                           auditPeriodObj.put("SERVER_VALUE", selAttR.get("SERVER_VALUE"));
                           auditPeriodArr.put(auditPeriodObj);
                        }

                        scheduleElement.put("SELECT_OPTIONS", auditPeriodArr);
                     }

                     scheduleElement.put("DEFAULT_VALUE", defValue);
                     scheduleElement.put("ELEMENT_VALUE", defValue);
                     Iterator attIt = obj.getRows("ScheduleElementAttr", new Criteria(Column.getColumn("ScheduleElementAttr", "SCHEDULE_ELEMENT_ID"), eleId, 0));

                     while (attIt.hasNext()) {
                        Row attR = (Row)attIt.next();
                        scheduleElement.put((String)attR.get("ATTRNAME"), attR.get("ATTRVALUE"));
                     }
                  }

                  scheduleElementArr.put(scheduleElement);
                  scheduleElementObj.put(keyName, scheduleElementArr);
               }
            }
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, ":: Exception in the getScheduleElements ::" + var18.getMessage(), (Throwable)var18);
      }

      return scheduleElementObj;
   }

   public static void setInputParams(String reportId, JSONObject inputParams, JSONObject props) {
      try {
         if (props.has("SCHEDULE_ELEMENTS") && props.getJSONObject("SCHEDULE_ELEMENTS") != null) {
            JSONObject scheduleElement = props.getJSONObject("SCHEDULE_ELEMENTS");
            String[] schedElementType = new String[]{reportId, "CATEGORY_ELEMENT"};

            for (int sET = 0; sET < schedElementType.length; sET++) {
               JSONArray scheduleElementArr = scheduleElement.has(schedElementType[sET]) && scheduleElement.get(schedElementType[sET]) != null
                  ? scheduleElement.getJSONArray(schedElementType[sET])
                  : new JSONArray();

               for (int sEA = 0; sEA < scheduleElementArr.length(); sEA++) {
                  JSONObject elementObj = scheduleElementArr.getJSONObject(sEA);
                  String eleName = elementObj.optString("name", null);
                  props.put(eleName, inputParams.optString(eleName + "_" + reportId, elementObj.optString("DEFAULT_VALUE", null)));
                  inputParams.put(eleName, inputParams.optString(eleName + "_" + reportId, elementObj.optString("DEFAULT_VALUE", null)));
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, ":: Exception in the setInputParams ::" + var10.getMessage(), (Throwable)var10);
      }
   }

   public static boolean isReportScheduler(long scheduleID) {
      Criteria criteria = new Criteria(Column.getColumn("SSPReportsScheduler", "SCHEDULE_ID"), scheduleID, 0);
      return DBUtil.isRowExist("SSPReportsScheduler", criteria, PersistenceFactory.SSPPersistenceBean.Cached);
   }
}
