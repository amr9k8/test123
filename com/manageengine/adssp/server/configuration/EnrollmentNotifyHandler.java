package com.manageengine.adssp.server.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.reports.enrollment.EnrollHandler;
import com.adventnet.sym.adsm.common.server.util.EnrollmentNotificationUtil;
import com.adventnet.sym.adsm.common.server.util.FormatUtil;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.mobile.pushnotification.PushNotificationConstants;
import com.manageengine.ads.fw.mobile.pushnotification.SendPushNotification;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.SecondaryAttributesHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.common.LHSMenuHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.enrollment.NonEnrolledUsersReportUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.sms.SMSHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.zoho.security.api.wrapper.PatternMatcherWrapper;
import java.sql.Connection;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class EnrollmentNotifyHandler implements PushNotificationConstants {
   private static final Logger LOGGER = Logger.getLogger(EnrollmentNotifyHandler.class.getName());
   public static final String SSP_ENROLLMENT_SCHEDULER = "SSPEnrollmentScheduler";
   public static final String NOTIFICATION_TEXT_TABLE = "SSPEnrollmentNotificationText";
   public static final String TASK_CLASS = "com.manageengine.adssp.server.taskengine.EnrollmentNotificationTask";
   public static final int MAIL_NOTIFICATION = 0;
   public static final int SMS_NOTIFICATION = 2;
   public static final int PUSH_NOTIFICATION = 1;
   public static final int NOTIFY_VIA_PUSH = 4;
   public static final int NOTIFY_VIA_SMS = 2;
   public static final int NOTIFY_VIA_MAIL = 1;
   public static final PatternMatcherWrapper MAIL_REGEX = new PatternMatcherWrapper(
      "^[a-zA-Z0-9]([\\w\\-\\.\\+\\']*)@([\\w\\-\\.]*)(\\.[a-zA-Z]{2,8}(\\.[a-zA-Z]{2}){0,2})$"
   );
   public static final PatternMatcherWrapper MOBILE_REGEX = new PatternMatcherWrapper("[0-9+\\(\\-) ]+");
   public static final String ENROLLMENT_SCHEDULER_MODULE = "EnrollmentScheduler";
   public static final String NOTIFY_MODE = "NOTIFY_MODE";

   public static void auditProcess(JSONArray notifiedUserList, Hashtable notificationProps) throws Exception {
      Hashtable auditProps = new Hashtable();
      int length = notifiedUserList.length();

      for (int i = 0; i < length; i++) {
         Properties p = new Properties();
         JSONObject userProp = notifiedUserList.getJSONObject(i);
         String mDeviceToken = userProp.optString("DEVICE_TOKEN", null);
         p.put("NAME", userProp.optString("NAME", null));
         p.put("DOMAIN_NAME", userProp.optString("DOMAIN_NAME", null));
         p.put("STATUS", userProp.optString("STATUS", null));
         p.put("MAIL_SENT_TIME", userProp.getLong("SENT_TIME"));
         p.put("DELIVERED_TIME", userProp.getLong("DELIVERED_TIME"));
         p.put("ACTION_NAME", notificationProps.get("ACTION_NAME").toString());
         if (!notificationProps.containsKey("UNIQUE_GENERATION_ID") || LicenseUtil.isFreeToolModule()) {
            notificationProps.put("UNIQUE_GENERATION_ID", "0");
         }

         p.put("UNIQUE_GENERATION_ID", notificationProps.get("UNIQUE_GENERATION_ID").toString());
         p.put("NOTIFICATION_TYPE", getNotifyType(userProp.optString("PROVIDER_NAME", null)));
         JSONObject sentToObject = new JSONObject();
         AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, userProp.optString("STATUS"), userProp.optString("DEVICE_MODEL"));
         p.put("NOTIFICATION_SENT_TO", sentToObject);
         p.put("SCHEDULE_NAME", notificationProps.getOrDefault("SCHEDULE_NAME", ""));
         if (notificationProps.get("SCHEDULE_ID") != null) {
            p.put("SCHEDULE_ID", (Long)notificationProps.get("SCHEDULE_ID"));
         }

         if (notificationProps.get("MAIL_SENT_TIME") != null) {
            p.put("MAIL_SENT_TIME", (Long)notificationProps.get("MAIL_SENT_TIME"));
         }

         auditProps.put(mDeviceToken, p);
      }

      if (!auditProps.isEmpty()) {
         if (!notificationProps.get("NOTIFICATION_FROM").toString().equals("QUICK_ENROLLMENT")
            && !notificationProps.get("NOTIFICATION_FROM").toString().equals("MFA_NOTIFICATION")) {
            SoonToExpireHandler.addSTEPushNotificationDeliveryReport(auditProps);
         } else {
            AuditAPI.addNotificationAuditLogs(auditProps);
         }
      }
   }

   public static String getNotifyType(String providerName) {
      String notificationtype = "";

      try {
         if (providerName.equalsIgnoreCase("ANDROID")) {
            notificationtype = "adssp.reports.audit_report.notification_delivery_report.android.push_notification";
         } else {
            notificationtype = "adssp.reports.audit_report.notification_delivery_report.ios.push_notification";
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getNotifyType", (Throwable)var3);
      }

      return notificationtype;
   }

   public static String getMachineDomainNames() {
      String ADSM_DOMAIN_CONFIGURATION = "ADSMDomainConfiguration";
      String domainNames = "";

      try {
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainConfiguration", (Criteria)null);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSMDomainConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               domainNames = domainNames + r.get("DOMAIN_NAME") + " ";
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getMachineDomainNames method :: " + var5.getMessage(), (Throwable)var5);
      }

      return domainNames;
   }

   public static void getNotificationDetails(JSONObject requestObject, JSONObject responseObject) throws Exception {
      DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPEnrollmentNotificationText", (Criteria)null);
      JSONObject pushNotificationText = new JSONObject();
      JSONObject mailNotificationText = new JSONObject();
      JSONObject smsNotificationText = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      pushNotificationText.put(
         "NOTIFICATION_MSG", rb.getString("adssp.configuration.admin_tool.quick_enroll.enrollment_notification.push_notification.text.message_mobile_push")
      );
      pushNotificationText.put(
         "SUBJECT", rb.getString("adssp.configuration.admin_tool.quick_enroll.enrollment_notification.push_notification.text.subject_mobile_push")
      );
      mailNotificationText.put("NOTIFICATION_MSG", rb.getString("adssp.admin.policies.enroll_settings.mail_body"));
      mailNotificationText.put("SUBJECT", rb.getString("adssp.admin.policies.enroll_settings.from_enroll_req"));
      smsNotificationText.put("NOTIFICATION_MSG", rb.getString("adssp.admin.policies.enroll_settings.sms_content"));
      if (!obj.isEmpty()) {
         Iterator notifyTextIterator = obj.getRows("SSPEnrollmentNotificationText");

         while (notifyTextIterator.hasNext()) {
            Row notifyTextRow = (Row)notifyTextIterator.next();
            int notifyMode = Integer.parseInt(String.valueOf(notifyTextRow.get("NOTIFY_MODE")));
            boolean isContentPresent = notifyTextRow.get("NOTIFICATION_MSG") != null;
            boolean isSubjectPresent = notifyTextRow.get("SUBJECT") != null;
            if (notifyMode == 1 && isSubjectPresent && isContentPresent) {
               pushNotificationText.put("NOTIFICATION_MSG", rb.getString(notifyTextRow.get("NOTIFICATION_MSG").toString()));
               pushNotificationText.put("SUBJECT", rb.getString(notifyTextRow.get("SUBJECT").toString()));
            } else if (notifyMode == 0 && isSubjectPresent && isContentPresent) {
               mailNotificationText.put("NOTIFICATION_MSG", rb.getString(notifyTextRow.get("NOTIFICATION_MSG").toString()));
               mailNotificationText.put("SUBJECT", rb.getString(notifyTextRow.get("SUBJECT").toString()));
            } else if (notifyMode == 2 && isContentPresent) {
               smsNotificationText.put("NOTIFICATION_MSG", rb.getString(notifyTextRow.get("NOTIFICATION_MSG").toString()));
            }
         }
      }

      responseObject.put("MAIL_NOTIFICATION_DETAILS", mailNotificationText);
      responseObject.put("PUSH_NOTIFICATION_DETAILS", pushNotificationText);
      responseObject.put("SMS_NOTIFICATION_DETAILS", smsNotificationText);
      responseObject.put("ENROLLMENT_ENABLED_POLICIES", PolicyHandler.getAllPoliciesWithEnrollPermission());
      responseObject.put("DOMAINS", DomainHandler.getDomainListObject());
      responseObject.put("SELECTED_VALUE", DomainHandler.getDefaultDomain(AuthUtil.getUserCredential().getLoginId()));
      responseObject.put("NOTIFICATION_TYPE", "0");
      responseObject.put("DONT_INHERIT_OUS", false);
   }

   public static void setNotificationMessage(String subject, String message, int mode) {
      try {
         DBUtil.delete("SSPEnrollmentNotificationText", "NOTIFY_MODE", mode, 0);
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();
         Row row = new Row("SSPEnrollmentNotificationText");
         row.set("SUBJECT", subject);
         row.set("NOTIFICATION_MSG", message);
         row.set("NOTIFY_MODE", mode);
         dataObject.addRow(row);
         DBUtil.getPersistence().add(dataObject);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in setNotificationMessage", (Throwable)var5);
      }
   }

   public static JSONObject getSchedulerProps(Long scheduleId, Long loginId) {
      return getSchedulersProps(scheduleId, loginId).optJSONObject(0);
   }

   public static JSONArray getSchedulersProps(Long loginId) {
      return getSchedulersProps(null, loginId);
   }

   public static JSONArray getSchedulersProps(Long scheduleId, Long loginId) {
      JSONArray schedulersProps = new JSONArray();

      try {
         Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
         Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
         Criteria crit = null;
         String[] tableList = new String[]{"SSPEnrollmentScheduler", "AaaLogin"};
         ArrayList tableNames = new ArrayList();
         tableNames.addAll(Arrays.asList(tableList));
         if (loginId != null && !ADSSPRoleHandler.isDefaultAdmin(loginId)) {
            crit = new Criteria(Column.getColumn("SSPEnrollmentScheduler", "LOGIN_ID"), loginId, 0);
         }

         if (scheduleId != null) {
            Criteria schCrit = new Criteria(Column.getColumn("SSPEnrollmentScheduler", "SCHEDULE_ID"), scheduleId, 0);
            crit = crit != null ? crit.and(schCrit) : schCrit;
         }

         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(tableNames, crit);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("SSPEnrollmentScheduler");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               Long schId = (Long)r.get("SCHEDULE_ID");
               Row row = obj.getRow("AaaLogin", new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), r.get("LOGIN_ID"), 0));
               JSONObject props = new JSONObject();
               props.put("SCHEDULE_ID", schId);
               props.put("CREATED_TIME", r.get("CREATED_TIME"));
               props.put("MODIFIED_TIME", r.get("MODIFIED_TIME"));
               props.put("LOGIN_ID", r.get("LOGIN_ID"));
               props.put("MAIL_SUBJECT", r.get("MAIL_SUBJECT"));
               props.put("MAIL_CONTENT", r.get("MAIL_CONTENT"));
               props.put("PUSH_SUBJECT", r.get("PUSH_SUBJECT"));
               props.put("PUSH_CONTENT", r.get("PUSH_CONTENT"));
               props.put(
                  "SMS_CONTENT",
                  com.manageengine.adssp.server.util.CommonUtil.getValueFromRowOrPropertyFile(
                     r, "SMS_CONTENT", "adssp.admin.policies.enroll_settings.sms_content", rb
                  )
               );
               props.put("NOTIFY_VIA", r.get("NOTIFY_VIA"));
               if (ADSSPRoleHandler.isADSSPUser((Long)r.get("LOGIN_ID"))) {
                  String domainName = (String)row.get("DOMAINNAME");
                  domainName = !StringUtil.isEmpty(domainName)
                     ? com.manageengine.adssp.server.util.CommonUtil.adSelfServiceUserDomainNameTranslation(domainName)
                     : null;
                  props.put("TECHNICIAN_NAME", row.get("NAME") + " (" + domainName + ")");
               } else {
                  props.put("TECHNICIAN_NAME", row.get("NAME") + " (" + DomainUtil.getDomainData((String)row.get("DOMAINNAME"), "DOMAIN_DISPLAY_NAME") + ")");
               }

               SchedulerHandler.getInstance();
               props = SchedulerHandler.getSchedulerProps(schId, props, true);
               schedulersProps.put(props);
            }
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception in getSchedulersProps", (Throwable)var16);
      }

      return schedulersProps;
   }

   public static void deleteScheduler(Long scheduleId, Long loginId) throws Exception {
      String domainName = DomainHandler.getDomainName(loginId);
      Criteria crit = new Criteria(Column.getColumn("SSPEnrollmentScheduler", "LOGIN_ID"), loginId, 0);
      crit = crit.and(Column.getColumn("SSPEnrollmentScheduler", "SCHEDULE_ID"), scheduleId, 0);
      DataObject obj = DBUtil.getDataObject("SSPEnrollmentScheduler", crit);
      if (!obj.isEmpty()) {
         if (!SchedulerHandler.deleteScheduler(scheduleId, domainName, DomainHandler.getAllowedDomainList(loginId))) {
            SchedulerHandler.changeScheduleOwner("SSPEnrollmentScheduler", crit, "LOGIN_ID", TechnicianUtil.getDefaultAdminLoginId());
         }
      } else {
         throw new ADSSPException("adssp.scheduler.common.del_sch_no_privilege");
      }
   }

   public static void setSchedulerProps(HttpServletRequest request, JSONObject requestObject) throws Exception {
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      Long scheduleId = requestObject.optLong("SCHEDULE_ID");
      Long createdTime = System.currentTimeMillis();
      SchedulerHandler.getInstance();
      Long taskId = SchedulerHandler.getTaskID("com.manageengine.adssp.server.taskengine.EnrollmentNotificationTask");
      if (!scheduleId.equals(0L)) {
         Criteria scheduleCrit = new Criteria(Column.getColumn("SSPEnrollmentScheduler", "SCHEDULE_ID"), scheduleId, 0);
         DataObject scheduleObj = CommonUtil.getPersistence(new boolean[0]).get("SSPEnrollmentScheduler", scheduleCrit);
         if (!scheduleObj.isEmpty()) {
            Row r = scheduleObj.getRow("SSPEnrollmentScheduler");
            loginId = (Long)r.get("LOGIN_ID");
            createdTime = (Long)r.get("CREATED_TIME");
         }
      }

      String schType = requestObject.optString("SCHEDULE_TYPE");
      Long timeOfDay = requestObject.optLong("TIME_OF_DAY");
      Long minOfHour = requestObject.optLong("MINS_OF_HOUR");
      List<Long> policyIds = new ArrayList<>();
      if (requestObject.has("SCHEDULED_POLICY_IDS")) {
         JSONArray ids = new JSONArray(requestObject.optString("SCHEDULED_POLICY_IDS"));

         for (int i = 0; i < ids.length(); i++) {
            policyIds.add(ids.optLong(i));
         }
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
      scheduleProps.put("ADMIN_STATUS", 3);
      scheduleProps.put("MAIL_SUBJECT", requestObject.optString("MAIL_SUBJECT", null));
      scheduleProps.put("MAIL_CONTENT", requestObject.optString("MAIL_CONTENT", null));
      scheduleProps.put("PUSH_SUBJECT", requestObject.optString("PUSH_SUBJECT", null));
      scheduleProps.put("PUSH_CONTENT", requestObject.optString("PUSH_CONTENT", null));
      scheduleProps.put("SMS_CONTENT", requestObject.optString("SMS_CONTENT", null));
      scheduleProps.put("MAPPING_POLICIES", policyIds);
      scheduleProps.put("NOTIFY_VIA", requestObject.optInt("NOTIFY_VIA"));
      if (requestObject.has("DOMAINS")) {
         scheduleProps.put("DOMAINS", new JSONArray(requestObject.optString("DOMAINS")));
      }

      JSONObject defTaskProps = new JSONObject();
      defTaskProps.put("NOTIFICATION_FILTER", requestObject.optString("NOTIFICATION_FILTER", null));
      defTaskProps.put("TIME_OF_DAY", timeOfDay);
      defTaskProps.put("MINS_OF_HOUR", minOfHour);
      scheduleProps.put("DEFAULT_TASK_PROPS", defTaskProps);
      scheduleProps.put("SCHEDULER_MODULE", "EnrollmentScheduler");
      SchedulerHandler.getInstance();
      Object schId = SchedulerHandler.updateReportScheduler(request, scheduleProps, false);
      DataObject obj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
      updateEnrollmentSchedulerTable(scheduleProps, obj, schId);
      CommonUtil.getPersistence(new boolean[0]).add(obj);
   }

   public static void updateEnrollmentSchedulerTable(JSONObject props, DataObject obj, Object scheduleId) {
      try {
         Row r = new Row("SSPEnrollmentScheduler");
         r.set("SCHEDULE_ID", scheduleId);
         r.set("CREATED_TIME", props.get("CREATED_TIME"));
         r.set("MODIFIED_TIME", System.currentTimeMillis());
         r.set("LOGIN_ID", props.get("LOGIN_ID"));
         r.set("MAIL_SUBJECT", props.get("MAIL_SUBJECT"));
         r.set("MAIL_CONTENT", props.get("MAIL_CONTENT"));
         r.set("PUSH_SUBJECT", props.get("PUSH_SUBJECT"));
         r.set("PUSH_CONTENT", props.get("PUSH_CONTENT"));
         r.set("SMS_CONTENT", props.get("SMS_CONTENT"));
         r.set("NOTIFY_VIA", props.get("NOTIFY_VIA"));
         obj.addRow(r);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in updateEnrollmentSchedulerTable", (Throwable)var4);
      }
   }

   public static JSONObject sendEnrollmentMobileReq(
      String domainName, String mobileText, String toAddress, String mobileNos, ArrayList ouList, ArrayList policyIds, Boolean dontInheritChildOUs
   ) {
      return sendEnrollmentMobileReq(domainName, mobileText, toAddress, mobileNos.split(","), ouList, policyIds, false, dontInheritChildOUs, "");
   }

   public static JSONObject sendEnrollmentMobileReq(
      String domainName,
      String mobileText,
      String toAddress,
      String[] mobileNos,
      ArrayList ouList,
      ArrayList policyIds,
      Boolean isScheduler,
      Boolean dontInheritChildOUs,
      String scheduleName
   ) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      String message = MessageFormat.format(
         rb.getString("adssp.common.text.sms_sent_success_check_notification").replace("{0}", String.valueOf(LHSMenuHandler.getReportMenuID(110))),
         "4413477363710"
      );
      String statusType = "success";
      JSONObject responseJSON = new JSONObject();
      Properties mobileProp = new Properties();

      try {
         new Hashtable();
         ArrayList userList = new ArrayList();
         ArrayList inValidMobileNos = new ArrayList();
         ArrayList invalidMobileNoProp = new ArrayList();
         Boolean notifySecondaryMobie = ADSSPPersUtil.getSymParamInBool("NOTIFY_SECONDARY_MOBILE");
         mobileProp.put("notifyType", "adssp.reports.audit_report.notification_delivery_report.sms");
         mobileProp.put("type", "mobile");
         mobileProp.put("notifySecondary", notifySecondaryMobie);
         mobileProp.put("scheduleName", scheduleName);
         List validMobileNos = new ArrayList();
         if (!toAddress.equals("users") && !toAddress.equals("domains")) {
            if (!policyIds.isEmpty()) {
               Hashtable var29 = getUsersList(domainName, ouList, policyIds, mobileProp, dontInheritChildOUs);
               userList.addAll((ArrayList)var29.get("userList"));
               inValidMobileNos.addAll((ArrayList)var29.get("noContactId"));
               invalidMobileNoProp.addAll((ArrayList)var29.get("noContactProp"));
            }

            if (userList.size() == 0 && inValidMobileNos.size() == 0) {
               message = "adssp.admin.policies.import_ans.no_users_found";
               statusType = "failure";
            }
         } else if (toAddress.equals("users")) {
            for (String mobileNo : mobileNos) {
               if (MOBILE_REGEX.matches(mobileNo)) {
                  Properties p = new Properties();
                  ArrayList mobile = new ArrayList();
                  mobile.add(mobileNo);
                  p.put("contact", mobile);
                  p.put("samAccountName", mobileNo);
                  p.put("objectGUID", mobileNo);
                  p.put("notifyType", "adssp.reports.audit_report.notification_delivery_report.sms");
                  p.put("actionName", "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton");
                  if (!validMobileNos.contains(mobileNo)) {
                     userList.add(p);
                     validMobileNos.add(mobileNo);
                  }
               } else {
                  inValidMobileNos.add(mobileNo);
                  message = "adssp.reports.ste_delivery_rep_invalid_mobile_number";
                  statusType = "failure";
               }
            }
         } else {
            Hashtable var28 = getUsersList(domainName, ouList, policyIds, mobileProp, dontInheritChildOUs);
            userList = (ArrayList)var28.get("userList");
            inValidMobileNos = (ArrayList)var28.get("noContactId");
            invalidMobileNoProp = (ArrayList)var28.get("noContactProp");
            Boolean status = (Boolean)var28.get("statusMessage");
            if (userList.size() == 0 && inValidMobileNos.size() == 0 && status != null && !status) {
               message = "adssp.admin.policies.send_enroll_notif_user_not_permitted";
               statusType = "failure";
            } else if (userList.size() == 0 && inValidMobileNos.size() == 0) {
               message = "adssp.admin.policies.import_ans.sel_container_empty";
               statusType = "failure";
            }
         }

         if (inValidMobileNos.size() != 0 && inValidMobileNos.size() != inValidMobileNos.size() + userList.size()) {
            message = MessageFormat.format(
               rb.getString("adssp.admin.policies.import_ans.resultant_sms_sent"), inValidMobileNos.size(), invalidMobileNoProp.size() + userList.size()
            );
            if (!toAddress.equals("users")) {
               String reportLink = MessageFormat.format(
                  rb.getString("adssp.configuration.admin_tool.quick_enroll.enrollment_notification_sent")
                     .replace("{0}", String.valueOf(LHSMenuHandler.getReportMenuID(110))),
                  "4413477363710"
               );
               message = message + "||" + reportLink;
            }
         } else if (inValidMobileNos.size() != 0 && inValidMobileNos.size() == inValidMobileNos.size() + userList.size()) {
            message = "adssp.admin.policies.import_ans.sel_cont_empty_mobile";
            statusType = "failure";
         }

         if (userList.size() != 0) {
            SMSHandler.getInstance().sendSMSNotification(userList, mobileText, domainName);
         }

         if (!statusType.equalsIgnoreCase("failure") || isScheduler) {
            Hashtable auditLogs = new Hashtable();

            for (int k = 0; k < invalidMobileNoProp.size(); k++) {
               Properties p = (Properties)invalidMobileNoProp.get(k);
               String objectGUID = (String)p.get("objectGUID");
               Properties auditProps = new Properties();
               auditProps.put("ACTION_NAME", (String)p.get("actionName"));
               auditProps.put("DOMAIN_NAME", domainName);
               auditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.sms");
               auditProps.put("MAIL_SENT_TIME", System.currentTimeMillis());
               auditProps.put("STATUS", "adssp.reports.delivery_rep_invalid_contact.sms");
               auditProps.put("NAME", p.get("samAccountName"));
               auditProps.put("SCHEDULE_NAME", scheduleName);
               auditLogs.put(objectGUID, auditProps);
               if (k % 500 == 0) {
                  AuditAPI.getInstance();
                  AuditAPI.addNotificationAuditLogs(auditLogs);
                  auditLogs = new Hashtable();
               }
            }

            if (auditLogs.size() > 0) {
               AuditAPI.getInstance();
               AuditAPI.addNotificationAuditLogs(auditLogs);
            }
         }

         responseJSON.put("MESSAGE", message);
         responseJSON.put("STATUS_TYPE", statusType);
         return responseJSON;
      } catch (Exception var27) {
         Exception e = var27;
         LOGGER.log(Level.SEVERE, "Exception in sendEnrollmentMobileReq", (Throwable)var27);

         try {
            responseJSON.put("MESSAGE", e.getMessage());
            responseJSON.put("STATUS_TYPE", "failure");
         } catch (JSONException var26) {
            LOGGER.log(Level.SEVERE, "JSONException in sendEnrollmentMobileReq", (Throwable)var26);
         }

         return responseJSON;
      }
   }

   public static JSONObject sendEnrollmentMailReq(
      String domainName,
      Properties mailConfig,
      String subject,
      String mailText,
      String toAddress,
      String mailList,
      ArrayList ouList,
      ArrayList policyIds,
      Boolean dontInheritChildOUs
   ) {
      return sendEnrollmentMailReq(domainName, mailConfig, subject, mailText, toAddress, mailList, ouList, policyIds, false, dontInheritChildOUs);
   }

   public static JSONObject sendEnrollmentMailReq(
      String domainName,
      Properties mailConfig,
      String subject,
      String mailText,
      String toAddress,
      String mailList,
      ArrayList ouList,
      ArrayList policyIds,
      Boolean isScheduler,
      Boolean dontInheritChildOUs
   ) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      String message = MessageFormat.format(
         rb.getString("adssp.common.text.mail_sent_success_check_notification").replace("{0}", String.valueOf(LHSMenuHandler.getReportMenuID(110))),
         "4413477363710"
      );
      String statusType = "success";
      JSONObject responseJSON = new JSONObject();
      Properties mailProp = new Properties();

      try {
         new Hashtable();
         ArrayList userList = new ArrayList();
         ArrayList noMailId = new ArrayList();
         ArrayList noMailIdProp = new ArrayList();
         ArrayList validMailList = new ArrayList();
         String[] props = new String[]{"contact", "name", "objectGUID"};
         Boolean notifySecondaryMail = "true".equals(ADSSPPersUtil.getSyMParameter("NOTIFY_SECONDARY"));
         mailProp.put("notifyType", "adssp.reports.audit_report.notification_delivery_report.mail");
         mailProp.put("type", "mail");
         mailProp.put("notifySecondary", notifySecondaryMail);
         mailProp.put("scheduleName", mailConfig.getOrDefault("SCHEDULE_NAME", ""));
         if (!toAddress.equals("users") && !toAddress.equals("domains")) {
            new Hashtable();
            new ArrayList();
            if (!policyIds.isEmpty()) {
               Hashtable var28 = getUsersList(domainName, ouList, policyIds, mailProp, dontInheritChildOUs);
               userList.addAll((ArrayList)var28.get("userList"));
               noMailId.addAll((ArrayList)var28.get("noContactId"));
               noMailIdProp.addAll((ArrayList)var28.get("noContactProp"));
            }

            if (userList.size() == 0 && noMailId.size() == 0) {
               message = "adssp.admin.policies.import_ans.no_users_found";
               statusType = "failure";
            }
         } else if (toAddress.equals("users")) {
            StringTokenizer stToken = new StringTokenizer(mailList, ",");

            while (stToken.hasMoreTokens()) {
               String mailId = stToken.nextToken();
               if (MAIL_REGEX.matches(mailId)) {
                  Properties p = new Properties();
                  ArrayList mail = new ArrayList();
                  mail.add(mailId);
                  p.put(props[0], mail);
                  p.put(props[1], mailId);
                  p.put(props[2], mailId);
                  p.put("notifyType", "adssp.reports.audit_report.notification_delivery_report.mail");
                  p.put("actionName", "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton");
                  if (!validMailList.contains(mailId)) {
                     userList.add(p);
                     validMailList.add(mailId);
                  }

                  noMailId = new ArrayList();
                  noMailIdProp = new ArrayList();
               } else {
                  message = "adssp.reports.delivery_rep_invalid_email_id";
                  statusType = "failure";
               }
            }
         } else {
            Hashtable e = getUsersList(domainName, ouList, policyIds, mailProp, dontInheritChildOUs);
            userList = (ArrayList)e.get("userList");
            noMailId = (ArrayList)e.get("noContactId");
            noMailIdProp = (ArrayList)e.get("noContactProp");
            Boolean status = (Boolean)e.get("statusMessage");
            if (userList.size() == 0 && noMailId.size() == 0 && status != null && !status) {
               message = "adssp.admin.policies.send_enroll_notif_user_not_permitted";
               statusType = "failure";
            } else if (userList.size() == 0 && noMailId.size() == 0) {
               message = "adssp.admin.policies.import_ans.sel_container_empty";
               statusType = "failure";
            }
         }

         if (noMailId.size() != 0 && noMailId.size() != noMailId.size() + userList.size()) {
            message = MessageFormat.format(
               rb.getString("adssp.admin.policies.import_ans.resultant_emails_sent"), noMailId.size(), noMailId.size() + userList.size()
            );
            if (!toAddress.equals("users")) {
               String reportLink = MessageFormat.format(
                  rb.getString("adssp.configuration.admin_tool.quick_enroll.enrollment_notification_sent")
                     .replace("{0}", String.valueOf(LHSMenuHandler.getReportMenuID(110))),
                  "4413477363710"
               );
               message = message + "||" + reportLink;
            }
         } else if (noMailId.size() != 0 && noMailId.size() == noMailId.size() + userList.size()) {
            message = "adssp.admin.policies.import_ans.sel_cont_empty";
            statusType = "failure";
         }

         if (userList.size() != 0) {
            SendMailAPI.getInstance().sendNotification(domainName, mailConfig, subject, mailText, userList);
            EnrollmentNotificationUtil.addToEnrollDeliveryStatus(userList, domainName);
         }

         if (!statusType.equalsIgnoreCase("failure") || isScheduler) {
            Hashtable auditLogs = new Hashtable();

            for (int k = 0; k < noMailIdProp.size(); k++) {
               Properties p = (Properties)noMailIdProp.get(k);
               String objectGUID = (String)p.get("objectGUID");
               Properties auditProps = new Properties();
               auditProps.put("ACTION_NAME", (String)p.get("actionName"));
               auditProps.put("DOMAIN_NAME", domainName);
               auditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
               auditProps.put("MAIL_SENT_TIME", System.currentTimeMillis());
               auditProps.put("STATUS", "adssp.reports.delivery_rep_invalid_contact.email");
               auditProps.put("SCHEDULE_NAME", mailConfig.getOrDefault("SCHEDULE_NAME", ""));
               auditProps.put("NAME", p.get("samAccountName"));
               auditLogs.put(objectGUID, auditProps);
               if (k % 500 == 0) {
                  AuditAPI.getInstance();
                  AuditAPI.addNotificationAuditLogs(auditLogs);
                  auditLogs = new Hashtable();
               }
            }

            if (auditLogs.size() > 0) {
               AuditAPI.getInstance();
               AuditAPI.addNotificationAuditLogs(auditLogs);
            }
         }

         responseJSON.put("MESSAGE", message);
         responseJSON.put("STATUS_TYPE", statusType);
         return responseJSON;
      } catch (Exception var27) {
         responseJSON.put("MESSAGE", var27.getMessage());
         responseJSON.put("STATUS_TYPE", "failure");
         LOGGER.log(Level.SEVERE, "Exception in sendEnrollmentMailReq", (Throwable)var27);
         return responseJSON;
      }
   }

   private static Hashtable getUsersList(String domainName, ArrayList ouList, ArrayList policyIds, Properties contactTypeProp, Boolean dontInheritChildOUs) throws Exception {
      String[] attribList = new String[]{"OBJECT_GUID", "NAME", "E_MAIL", "MAIL_NICK_NAME", "SAM_ACCOUNT_NAME", "DN_STRING", "PRIMARY_GROUP_ID"};
      Hashtable hash = new Hashtable();
      ArrayList list = new ArrayList();
      ArrayList noContactId = new ArrayList();
      ArrayList noContactProp = new ArrayList();
      ArrayList groupList = null;
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList<String> objGUIDLists = new ArrayList<>();
      if (policyIds != null) {
         ouList = null;

         for (int j = 0; j < policyIds.size(); j++) {
            Long policyId = (Long)policyIds.get(j);
            Hashtable policyDet = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.getPolicyCriteria(policyId, domainName);
            ArrayList tempOUList = (ArrayList)policyDet.get("OU");
            ArrayList tempGroupList = (ArrayList)policyDet.get("GROUP");
            if (ouList == null) {
               ouList = tempOUList;
            } else {
               ouList.addAll(tempOUList);
            }

            if (groupList == null) {
               groupList = tempGroupList;
            } else {
               groupList.addAll(tempGroupList);
            }
         }
      }

      try {
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = EnrollHandler.getDSForNonEnrolled(connection, domainName, ouList, !dontInheritChildOUs, groupList, attribList);
         Boolean notifySecondary = (Boolean)contactTypeProp.get("notifySecondary");
         String type = (String)contactTypeProp.get("type");
         String notificationKeyType = (String)contactTypeProp.get("notifyType");
         String scheduleName = (String)contactTypeProp.getOrDefault("scheduleName", "");
         ArrayList primaryContact = new ArrayList();
         ArrayList secondaryContact = new ArrayList();
         Boolean status = null;

         while (dataSet.next()) {
            String objGUID = dataSet.getString("OBJECT_GUID");
            if (!objGUIDLists.contains(objGUID)) {
               objGUIDLists.add(objGUID);
               status = false;
               ArrayList groupsDN = GroupUtil.getAllGroupsOfUser(domainName, dataSet.getString("OBJECT_GUID"), dataSet.getString("PRIMARY_GROUP_ID"));
               Hashtable userHash = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.checkUserPermission(
                  domainName, dataSet.getString("DN_STRING").toLowerCase(), groupsDN
               );
               if (policyIds == null && (Boolean)userHash.get("status") || policyIds != null && !policyIds.isEmpty() && (Boolean)userHash.get("status")) {
                  Properties p = new Properties();
                  String samAccName = dataSet.getString("SAM_ACCOUNT_NAME");
                  p.put("name", dataSet.getString("NAME"));
                  p.put("samAccountName", samAccName);
                  p.put("objectGUID", dataSet.getString("OBJECT_GUID"));
                  p.put("notifyType", notificationKeyType);
                  p.put("actionName", "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton");
                  p.put("scheduleName", scheduleName);
                  if (type.equals("mail")) {
                     Properties properties = SecondaryAttributesHandler.getNotificationAttributes(
                        dataSet.getString("SAM_ACCOUNT_NAME"), domainName, "MAIL", false
                     );
                     handleNativeError(properties);
                     primaryContact = properties.get("MAIL_IDS") != null ? (ArrayList)properties.get("MAIL_IDS") : new ArrayList();
                     secondaryContact = UserUtil.getUserSecondaryMailIds(samAccName, domainName);
                  } else if (type.equals("mobile")) {
                     Properties properties = SecondaryAttributesHandler.getNotificationAttributes(samAccName, domainName, "MOBILE", false);
                     handleNativeError(properties);
                     primaryContact = properties.get("MOBILE_NUMBERS") != null ? (ArrayList)properties.get("MOBILE_NUMBERS") : new ArrayList();
                     secondaryContact = UserUtil.getUserSecondaryMobileNos(samAccName, domainName);
                  }

                  Boolean isPrimaryContactAbsent = true;
                  if (!primaryContact.isEmpty()) {
                     isPrimaryContactAbsent = false;
                     p.put("contact", primaryContact);
                  }

                  if (notifySecondary && !secondaryContact.isEmpty()) {
                     isPrimaryContactAbsent = false;
                     p.put("secContact", secondaryContact);
                  }

                  if (isPrimaryContactAbsent) {
                     noContactId.add(dataSet.getString("NAME"));
                     noContactProp.add(p);
                  } else {
                     list.add(p);
                  }
               }

               if ((Boolean)userHash.get("status")) {
                  status = true;
               }
            }
         }

         hash.put("userList", list);
         hash.put("noContactId", noContactId);
         hash.put("noContactProp", noContactProp);
         if (status != null) {
            hash.put("statusMessage", status);
         }
      } catch (NativeException var31) {
         LOGGER.log(Level.SEVERE, "Issues with AD Please contact administrator, Exception in getUsersList", (Throwable)var31);
         throw new Exception(var31.getExceptionMsg());
      } catch (Exception var32) {
         LOGGER.log(Level.SEVERE, "Exception in getUsersList", (Throwable)var32);
         throw new Exception("adssp.common.text.failure");
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return hash;
   }

   public static void handleNativeError(Properties properties) throws NativeException {
      if (properties.containsKey("eSTATUS")) {
         String errorMsg = (String)properties.get("eSTATUS");
         if (errorMsg.equalsIgnoreCase("adssp.error.native.domainutil.servers_not_operational")) {
            throw new NativeException("SEVERE", "-1", "adssp.error.native.domainutil.servers_not_operational", "");
         }
      }
   }

   public static JSONObject sendEnrollmentPNReq(
      String domainName, String subject, String pushText, String toAddress, ArrayList ouList, ArrayList policyIds, Boolean dontInheritChildOUs
   ) {
      String message = "adssp.common.text.mail_sent_success";
      String statusType = "success";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONObject responseJSON = new JSONObject();

      try {
         pushText = StringUtil.decodeURIComponent(pushText);
         ArrayList userList = new ArrayList();
         if (toAddress.equals("domains")) {
            userList = getMobPNUsersList(domainName, ouList, policyIds, dontInheritChildOUs);
            if (userList.size() == 0) {
               message = "adssp.admin.policies.import_ans.sel_container_empty_for_pn_config_users";
               statusType = "failure";
            }
         } else {
            new Hashtable();
            new ArrayList();
            if (!policyIds.isEmpty()) {
               userList = getMobPNUsersList(domainName, ouList, policyIds, dontInheritChildOUs);
            }

            if (userList.size() == 0) {
               message = "adssp.admin.policies.import_ans.pn_config_no_users_found";
               statusType = "failure";
            }
         }

         LOGGER.log(Level.INFO, "User List Size : " + userList.size() + " : OU List : " + ouList);
         responseJSON.put("MESSAGE", message);
         responseJSON.put("STATUS_TYPE", statusType);
         ArrayList mobUserList = new ArrayList();

         for (int i = 0; i < userList.size(); i++) {
            Properties p = (Properties)userList.get(i);
            Long loginId = (Long)p.get("LOGIN_ID");
            if (loginId != null) {
               mobUserList.add(loginId);
            }
         }

         JSONObject customAttribs = new JSONObject();
         customAttribs.put("NA", 1);
         new JSONObject();

         try {
            if (toAddress.equals("domains")) {
               message = "adssp.admin.policies.import_ans.sel_container_empty_for_pn_config_users";
            } else {
               message = "adssp.admin.policies.import_ans.pn_config_no_users_found";
            }

            String messageType = "failure";
            if (mobUserList.size() > 0) {
               int noOfNonEnrolledPNuser = PNEnrollmentHandler.getUniqueLoginIdCount(mobUserList);
               LOGGER.log(Level.INFO, "No. of Users to be notified : " + noOfNonEnrolledPNuser);
               Long sentTime = System.currentTimeMillis();
               JSONObject returnValueJSON = SendPushNotification.getInstance()
                  .sendBulkNotification(subject, pushText, customAttribs, mobUserList, getMachineDomainNames());
               Hashtable notificationProps = new Hashtable();
               notificationProps.put("ACTION_NAME", "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton");
               notificationProps.put("NOTIFICATION_FROM", "QUICK_ENROLLMENT");
               LOGGER.log(Level.INFO, "Push Notification : response -" + returnValueJSON);
               int mobileDataLength = returnValueJSON.getInt("PN_SENT_DEVICE_COUNT");
               returnValueJSON.remove("PN_SENT_DEVICE_COUNT");
               String returnValue = returnValueJSON.get("STATUS") + "";
               returnValueJSON.remove("STATUS");
               message = MessageFormat.format(
                  rb.getString("adssp.configuration.admin_tool.quick_enroll.enrollment_notification.push_notification.text.result_push_sent"),
                  mobileDataLength,
                  noOfNonEnrolledPNuser
               );
               if (returnValue.equals("success")) {
                  JSONArray notifiedUserList = returnValueJSON.getJSONArray("DELIVERY_DETAILS");
                  auditProcess(notifiedUserList, notificationProps);
                  returnValueJSON.remove("DELIVERY_DETAILS");
                  messageType = "success";
                  String reportLink = MessageFormat.format(
                     rb.getString("adssp.configuration.admin_tool.quick_enroll.enrollment_notification_sent")
                        .replace("{0}", String.valueOf(LHSMenuHandler.getReportMenuID(110))),
                     "4413477363710"
                  );
                  message = message + "||" + reportLink;
                  Iterator it = returnValueJSON.keys();
                  String statusKey = "";

                  while (it.hasNext()) {
                     statusKey = (String)it.next();
                     message = message + "||" + returnValueJSON.get(statusKey);
                     if (statusKey.contains("_AUTHENTICATION_FAILURE")) {
                        messageType = "failure";
                     }
                  }

                  LOGGER.log(Level.INFO, "Push Notification : message -" + message);
               } else {
                  message = returnValue;
                  messageType = "failure";
                  LOGGER.log(Level.INFO, "Push Notification : message -" + returnValue);
               }

               LOGGER.log(Level.INFO, "Push Notification : Total Users - " + noOfNonEnrolledPNuser + " & Push Configured - " + mobileDataLength);
            }

            responseJSON.put("MESSAGE", message);
            responseJSON.put("STATUS_TYPE", messageType);
         } catch (Exception var27) {
            responseJSON.put("MESSAGE", "adssp.login.common.error.exception_occured");
            responseJSON.put("STATUS_TYPE", "failure");
            LOGGER.log(Level.SEVERE, "Exception in sendEnrollmentPNReq", (Throwable)var27);
         }

         if (userList.size() != 0 && mobUserList.size() != 0) {
            EnrollmentNotificationUtil.addToEnrollDeliveryStatus(getUniqueUserObjectGUID(userList), domainName);
         }

         return responseJSON;
      } catch (Exception var28) {
         try {
            responseJSON.put("MESSAGE", "adssp.common.text.failure");
            responseJSON.put("STATUS_TYPE", "failure");
         } catch (JSONException var26) {
            LOGGER.log(Level.SEVERE, "Exception in json", (Throwable)var26);
         }

         LOGGER.log(Level.SEVERE, "Exception in sendEnrollmentPNReq", (Throwable)var28);
         return responseJSON;
      }
   }

   public static void sendEnrollmentPNReqPerDevice(
      String domainName,
      String subject,
      String mailText,
      String toAddress,
      ArrayList ouList,
      ArrayList policyIds,
      int notificationAction,
      Boolean dontInheritChildOUs,
      String scheduleName
   ) {
      String message = "adssp.common.text.mail_sent_success";
      String statusType = "success";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONObject responseJSON = new JSONObject();

      try {
         mailText = StringUtil.decodeURIComponent(mailText);
         ArrayList mobUserList = new ArrayList();
         ArrayList userList = new ArrayList();
         if (toAddress.equals("domains")) {
            userList = getMobPNUsersList(domainName, ouList, policyIds, dontInheritChildOUs);
            if (userList.size() == 0) {
               message = "adssp.admin.policies.import_ans.sel_container_empty";
               statusType = "failure";
            }
         } else {
            new ArrayList();
            if (!policyIds.isEmpty()) {
               userList = getMobPNUsersList(domainName, ouList, policyIds, dontInheritChildOUs);
            }

            if (userList.size() == 0) {
               message = "adssp.admin.policies.import_ans.no_users_found";
               statusType = "failure";
            }
         }

         LOGGER.log(Level.INFO, "User List Size : " + userList.size() + " : OU List : " + ouList);
         responseJSON.put("MESSAGE", message);
         responseJSON.put("STATUS_TYPE", statusType);

         for (int i = 0; i < userList.size(); i++) {
            Properties p = (Properties)userList.get(i);
            Long loginId = (Long)p.get("LOGIN_ID");
            if (loginId != null) {
               mobUserList.add(loginId);
            }
         }

         JSONObject pnUserProps = new JSONObject();
         if (userList.size() > 0) {
            formatMessage(userList, domainName, mailText, subject, notificationAction, pnUserProps);
         }

         String[] userLoginIds = JSONObject.getNames(pnUserProps);
         if (userLoginIds != null) {
            Long[] loginIds = new Long[userLoginIds.length];

            for (int ix = 0; ix < userLoginIds.length; ix++) {
               loginIds[ix] = Long.valueOf(userLoginIds[ix]);
            }

            LOGGER.log(Level.INFO, "No. of Users to be notified : " + loginIds.length);
            if (loginIds.length > 0) {
               Long sentTime = System.currentTimeMillis();
               JSONObject returnValueJSON = SendPushNotification.getInstance().sendNotification(loginIds, pnUserProps, mobUserList, getMachineDomainNames());
               Hashtable notificationProps = new Hashtable();
               notificationProps.put("ACTION_NAME", "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton");
               notificationProps.put("NOTIFICATION_FROM", "QUICK_ENROLLMENT");
               notificationProps.put("SCHEDULE_NAME", scheduleName);
               LOGGER.log(Level.INFO, responseJSON.toString());
               String returnValue = returnValueJSON.get("STATUS") + "";
               returnValueJSON.remove("STATUS");
               if (returnValue.equals("success")) {
                  JSONArray notifiedUserList = returnValueJSON.getJSONArray("DELIVERY_DETAILS");
                  auditProcess(notifiedUserList, notificationProps);
               }
            }
         }

         if (userList.size() != 0) {
            EnrollmentNotificationUtil.addToEnrollDeliveryStatus(getUniqueUserObjectGUID(userList), domainName);
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception in sendEnrollmentPNReqPerDevice", (Throwable)var23);
      }
   }

   private static ArrayList getMobPNUsersList(String domainName, ArrayList ouList, ArrayList policyIds, Boolean dontInheritChildOUs) {
      String[] attribList = new String[]{"NAME", "SAM_ACCOUNT_NAME", "PRIMARY_GROUP_ID"};
      ArrayList pnConfiglist = new ArrayList();
      ArrayList groupList = null;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         connection = RelationalAPI.getInstance().getConnection();

         for (int j = 0; policyIds != null && j < policyIds.size(); j++) {
            Long policyId = (Long)policyIds.get(j);
            Hashtable policyDet = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.getPolicyCriteria(policyId, domainName);
            ArrayList tempOUList = (ArrayList)policyDet.get("OU");
            ArrayList tempGroupList = (ArrayList)policyDet.get("GROUP");
            if (ouList == null) {
               ouList = tempOUList;
            } else {
               ouList.addAll(tempOUList);
            }

            if (groupList == null) {
               groupList = tempGroupList;
            } else {
               groupList.addAll(tempGroupList);
            }
         }

         dataSet = NonEnrolledUsersReportUtil.getDSNonEnrolledPNConfigUsers(connection, domainName, ouList, groupList, false, dontInheritChildOUs, attribList);

         while (dataSet.next()) {
            ArrayList groupsDN = GroupUtil.getAllGroupsOfUser(domainName, dataSet.getString("OBJECT_GUID"), dataSet.getString("PRIMARY_GROUP_ID"));
            Hashtable userHash = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.checkUserPermission(
               domainName, dataSet.getString("DN_STRING").toLowerCase(), groupsDN
            );
            if (policyIds == null && (Boolean)userHash.get("status") || policyIds != null && !policyIds.isEmpty() && (Boolean)userHash.get("status")) {
               Properties p = new Properties();
               p.put("name", dataSet.getString("NAME"));
               p.put("LOGIN_ID", dataSet.getLong("LOGIN_ID"));
               p.put("samAccountName", dataSet.getString("SAM_ACCOUNT_NAME"));
               p.put("objectGUID", dataSet.getString("OBJECT_GUID"));
               pnConfiglist.add(p);
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getMobPNUsersList", (Throwable)var17);
      } finally {
         com.adventnet.sym.adsm.common.server.util.DBUtil.closeQuietly(connection, dataSet);
      }

      return pnConfiglist;
   }

   private static void formatMessage(ArrayList list, String domainName, String message, String subject, int notificationAction, JSONObject pnUserProps) throws Exception {
      int len = list.size();
      String formatedMessage = "";
      String formatedSubject = "";

      for (int i = 0; i < len; i++) {
         Properties p = (Properties)list.get(i);
         Hashtable keyPairValue = new Hashtable();
         String name = (String)p.get("name");
         keyPairValue.put("userName", name);
         keyPairValue.put("accessURL", AccessURLHandler.getAccessURL());
         String objectGUID = (String)p.get("objectGUID");
         if (!StringUtil.isEmpty(objectGUID)) {
            formatedMessage = FormatUtil.getNameFormats(domainName, message, objectGUID, "objectGUID", keyPairValue);
            formatedSubject = FormatUtil.getNameFormats(domainName, subject, objectGUID, "objectGUID", keyPairValue);
         } else {
            formatedMessage = FormatUtil.getNameFormats(domainName, message, keyPairValue);
            formatedSubject = FormatUtil.getNameFormats(domainName, subject, keyPairValue);
         }

         JSONObject customAttribs = new JSONObject();
         customAttribs.put("NA", notificationAction);
         JSONObject messageBody = PNEnrollmentHandler.getMessageBody(formatedSubject, formatedMessage, customAttribs);
         pnUserProps.put(p.get("LOGIN_ID") + "", messageBody);
      }
   }

   public static ArrayList getUniqueUserObjectGUID(ArrayList userList) {
      ArrayList uniqueUserList = new ArrayList();

      for (int i = 0; i < userList.size(); i++) {
         String objectGUID = "";
         Properties p = null;

         try {
            p = (Properties)userList.get(i);
            objectGUID = (String)p.get("objectGUID");
            if (objectGUID == null) {
               continue;
            }
         } catch (Exception var9) {
            LOGGER.log(Level.SEVERE, "Exception in getUniqueUserObjectGUID", (Throwable)var9);
         }

         int flag = 0;

         for (int j = 0; j < uniqueUserList.size(); j++) {
            Properties subP = (Properties)uniqueUserList.get(j);
            String tempObjectGuid = (String)subP.get("objectGUID");
            if (objectGUID.equals(tempObjectGuid)) {
               break;
            }

            flag++;
         }

         if (flag == uniqueUserList.size()) {
            uniqueUserList.add(p);
         }
      }

      return uniqueUserList;
   }
}
