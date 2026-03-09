package com.manageengine.adssp.server.mail;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.instanotification.InstaNotificationHandler;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.license.alarm.LicenseUsageHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.alarm.DownTimeAlarm;
import com.manageengine.ads.fw.onpremise.alarm.ServerUpTimeAlarm;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.EnrollmentNotifyHandler;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.mail.Address;
import javax.mail.AuthenticationFailedException;
import javax.mail.MessagingException;
import javax.mail.SendFailedException;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;
import org.json.JSONArray;
import org.json.JSONObject;

public class MailServerHandler {
   private static volatile MailServerHandler instance = null;
   public static final String[] MAIL_PARAMS = new String[]{
      "SERVER_NAME", "PORT", "FROM_MAIL_ID", "USER_NAME", "PASSWORD", "CONNECTION_SECURITY_ID", "ADMIN_MAIL_ID"
   };
   private static final Logger LOGGER = Logger.getLogger(MailServerHandler.class.getName());

   public static MailServerHandler getInstance() {
      if (instance == null) {
         synchronized (MailServerHandler.class) {
            if (instance == null) {
               instance = new MailServerHandler();
            }
         }
      }

      return instance;
   }

   private MailServerHandler() {
   }

   public static JSONObject getMailSettings() {
      JSONObject mailSettings = new JSONObject();

      try {
         mailSettings = MailHandler.getSettings();
         if (mailSettings.has("SERVER_NAME") && mailSettings.get("SERVER_NAME") != null) {
            if (mailSettings.has("PASSWORD")) {
               mailSettings.put("PASSWORD", "");
            }

            if (!mailSettings.has("CONNECTION_SECURITY_ID")) {
               mailSettings.put("CONNECTION_SECURITY_ID", 0);
               mailSettings.put("CONNECTION_SECURITY", "NONE");
            }
         } else {
            String mailServer = "";
            DataObject o = CommonUtil.getPersistence(new boolean[0]).get("ADSMExchangeServers", (Criteria)null);
            if (!o.isEmpty()) {
               Row r = o.getFirstRow("ADSMExchangeServers");
               mailServer = (String)r.get("SERVER_NAME");
               if (mailServer.indexOf("/") > 0) {
                  mailServer = mailServer.substring(mailServer.lastIndexOf("/") + 1);
               }
            }

            String[] ar = new String[]{mailServer, "25", "", "", "", "", ""};

            for (int i = 0; i < MAIL_PARAMS.length; i++) {
               mailSettings.put(MAIL_PARAMS[i], ar[i]);
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getMailSettings::" + var5.getMessage(), (Throwable)var5);
      }

      return mailSettings;
   }

   public static JSONObject getNotificationSettings() {
      JSONObject notificationSettings = new JSONObject();

      try {
         notificationSettings.put("ENABLE_UP_AND_DOWNTIME_ALARM", isUpAndDowntimeAlarmEnabled("MAIL"));
         notificationSettings.put("ENABLE_UP_AND_DOWNTIME_ALARM_SMS", isUpAndDowntimeAlarmEnabled("SMS"));
         notificationSettings.put("ENABLE_LICENSE_EXPIRY", SchedulerUtil.getTaskInputAdminStatus("LicenseExpirySchedule") == 3);
         notificationSettings.put("ENABLE_NOTIFY_SECONDARY", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("NOTIFY_SECONDARY")));
         notificationSettings.put("ENABLE_NOTIFY_SECONDARY_MOBILE", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("NOTIFY_SECONDARY_MOBILE")));
         notificationSettings.put("ADMIN_MOBILE_NO", ADSSPPersUtil.getSyMParameter("ADMIN_MOBILE_NO"));
         JSONObject usageCount = LicenseUsageHandler.getUsageCount("DomainUsers");
         JSONArray notifyUnusedLicLimit = usageCount != null && usageCount.has("DomainUsers") ? usageCount.getJSONArray("DomainUsers") : new JSONArray("[-1]");
         notificationSettings.put("NOTIFY_UNUSED_LICENSE_LIMIT", notifyUnusedLicLimit);
         notificationSettings.put("NOTIFY_LIC_EXPIRY_DAYS", getNotifyDaysJSON());
         notificationSettings.put("PURCHASED_LICENSE_COUNT", LicenseUtil.getPurchasedUserCountForSSPR());
         setInstaNotificationSettings(notificationSettings);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getNotificationSettings::" + var3.getMessage(), (Throwable)var3);
      }

      return notificationSettings;
   }

   public static void setMailSettings(Locale locale, JSONObject mailSettings) throws Exception {
      JSONObject savedMailSettings = MailHandler.getMailSettings();
      Boolean isChanged = savedMailSettings.length() > 0 ? checkForChanges(savedMailSettings, mailSettings) : true;
      if (isChanged) {
         SendMailAPI.getInstance().stopSMTPConnection();
         sendTestMail(locale, mailSettings);
         if (!mailSettings.has("PASSWORD")) {
            mailSettings.put("PASSWORD", "");
         }

         if (!mailSettings.has("USER_NAME")) {
            mailSettings.put("USER_NAME", "");
         }

         MailHandler.setMailSettings(mailSettings, new boolean[0]);
      }
   }

   public static void setNotificationSettings(JSONObject notificationSettings) throws Exception {
      String adminMobileNo = notificationSettings.optString("ADMIN_MOBILE_NO", null);
      boolean enableUpAndDownTimeAlarm = Boolean.parseBoolean(notificationSettings.optString("ENABLE_UP_AND_DOWNTIME_ALARM", null));
      boolean downtimeAlarmSms = Boolean.parseBoolean(notificationSettings.optString("ENABLE_UP_AND_DOWNTIME_ALARM_SMS", null));
      if (downtimeAlarmSms) {
         if (StringUtil.isEmpty(adminMobileNo)) {
            throw new Exception("adssp.admin.notification_settings.adminmobile_empty");
         }

         if (EnrollmentNotifyHandler.MOBILE_REGEX.matches(adminMobileNo)) {
            ADSSPPersUtil.updateSyMParameter("ADMIN_MOBILE_NO", adminMobileNo);
         }
      }

      updateUpAndDowntimeAlarm("MAIL", enableUpAndDownTimeAlarm);
      DownTimeAlarm.setCrashMailConfig("IS_MAIL_ENABLED", notificationSettings.optString("ENABLE_UP_AND_DOWNTIME_ALARM", "false"));
      updateUpAndDowntimeAlarm("SMS", downtimeAlarmSms);
      DownTimeAlarm.setCrashMailConfig("IS_SMS_ENABLED", notificationSettings.optString("ENABLE_UP_AND_DOWNTIME_ALARM_SMS", "false"));
      String[] instantNotificationKeys = new String[]{"INSTANT_NOTIFICATION_STATUS", "INSTA_NOTIFICATION_TYPES_STATUS", "EVENT_NOTIFICATION_STATUS"};
      JSONObject instantNotificationSettings = JSONUtil.filterKeysFromJsonObject(notificationSettings, instantNotificationKeys);
      updateInstaNotificationSettings(instantNotificationSettings);
      boolean shouldNotifyLicenseExpiry = notificationSettings.optString("ENABLE_LICENSE_EXPIRY", "").equals("true");
      SchedulerUtil.setTaskInputAdminStatus("LicenseExpirySchedule", shouldNotifyLicenseExpiry ? 3 : 4);
      if (shouldNotifyLicenseExpiry) {
         if (notificationSettings.has("NOTIFY_LIC_EXPIRY_DAYS")) {
            JSONArray licenseExpiryDays = new JSONArray("[" + notificationSettings.getString("NOTIFY_LIC_EXPIRY_DAYS") + "]");
            LicenseManager.setLicenseExpiryDays(licenseExpiryDays);
         }

         if (notificationSettings.has("NOTIFY_UNUSED_LICENSE_LIMIT") && !notificationSettings.getString("NOTIFY_UNUSED_LICENSE_LIMIT").equals("")) {
            JSONArray usageCount = new JSONArray("[" + notificationSettings.getString("NOTIFY_UNUSED_LICENSE_LIMIT").trim() + "]");
            JSONObject usageJson = new JSONObject();
            usageJson.put("DomainUsers", usageCount);
            LicenseUsageHandler.setUsageCount(usageJson);
         }
      } else {
         LicenseUsageHandler.setUsageCount(new JSONObject("{\"DomainUsers\":[-1]}"));
      }

      ADSSPPersUtil.updateSyMParameter(
         "NOTIFY_SECONDARY", String.valueOf(Boolean.parseBoolean(notificationSettings.optString("ENABLE_NOTIFY_SECONDARY", null)))
      );
      ADSSPPersUtil.updateSyMParameter(
         "NOTIFY_SECONDARY_MOBILE", String.valueOf(Boolean.parseBoolean(notificationSettings.optString("ENABLE_NOTIFY_SECONDARY_MOBILE", null)))
      );
   }

   public static void sendTestMail(Locale locale, JSONObject mailSettings) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
      if (mailSettings.optString("USER_NAME").length() > 0 && mailSettings.optString("PASSWORD").length() == 0) {
         JSONObject savedMailSettings = MailHandler.getMailSettings();
         if (savedMailSettings.has("PASSWORD")) {
            mailSettings.put("PASSWORD", savedMailSettings.optString("PASSWORD"));
         }
      }

      String adminMailIds = mailSettings.optString("ADMIN_MAIL_ID", null);
      String[] mailIds = adminMailIds.split(",");

      try {
         JSONObject testMailProps = new JSONObject();
         testMailProps.put("TO_ADDRESSES", mailSettings.optString("ADMIN_MAIL_ID", null));
         testMailProps.put("SUBJECT", rb.getString("adssp.admin.server_settings.mail_settings.subject"));
         testMailProps.put(
            "MESSAGE",
            mailSettings.has("IS_TEST_MAIL")
               ? rb.getString("adssp.admin.server_settings.mail_settings.test_message")
               : rb.getString("adssp.admin.server_settings.mail_settings.message")
         );
         testMailProps.put("ENABLE_HTML_FORMAT", true);
         if (!com.manageengine.adssp.server.util.CommonUtil.isDevelopmentMode()) {
            MailAction.sendMail(testMailProps, mailSettings);

            for (int i = 0; i < mailIds.length; i++) {
               String mailId = mailIds[i];
               AuditAPI.notifyDeliveryReport(
                  mailId,
                  "ADSelfService Plus Authentication",
                  "",
                  "adssp.admin.server_settings.test_mail_notification",
                  "adssp.reports.audit_report.notification_delivery_report.category.admin",
                  "adssp.reports.audit_report.notification_delivery_report.mail",
                  "adssp.common.text.success",
                  mailId
               );
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, ":: Exception in the sendTestMail::" + var11.getMessage(), (Throwable)var11);
         String response = handleSendFailedException(var11);

         for (String mailId : mailIds) {
            AuditAPI.notifyDeliveryReport(
               mailId,
               "ADSelfService Plus Authentication",
               "",
               "adssp.admin.server_settings.test_mail_notification",
               "adssp.reports.audit_report.notification_delivery_report.category.admin",
               "adssp.reports.audit_report.notification_delivery_report.mail",
               response,
               mailId
            );
         }

         JSONObject serverResponse = new JSONObject();
         serverResponse.put("responseMsg", var11.getMessage());
         throw new Exception(serverResponse.toString());
      }
   }

   public static Boolean checkForChanges(JSONObject savedMailSettings, JSONObject newMailSettings) {
      Boolean changedConfig = false;

      try {
         for (int i = 0; i < MAIL_PARAMS.length; i++) {
            String key = MAIL_PARAMS[i];
            if (!savedMailSettings.optString(key).equals(newMailSettings.optString(key))) {
               changedConfig = true;
               break;
            }
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the checkForChanges::" + var5.getMessage(), (Throwable)var5);
      }

      return changedConfig;
   }

   public static Boolean isUpAndDowntimeAlarmEnabled(String notificationMode) {
      try {
         JSONObject downTimeSettings = com.manageengine.ads.fw.alarm.DownTimeAlarm.getDownTimeSettings(CommonUtil.getProductName(), notificationMode);
         JSONObject upTimeSettings = ServerUpTimeAlarm.getUpTimeSettings(CommonUtil.getProductName(), notificationMode);
         return downTimeSettings != null && downTimeSettings.getBoolean("IS_ENABLED") && upTimeSettings != null && upTimeSettings.getBoolean("IS_ENABLED");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, ":: Exception in the isUpAndDowntimeAlarmEnabled::" + var3.getMessage(), (Throwable)var3);
         return false;
      }
   }

   public static void updateUpAndDowntimeAlarm(String notificationMode, boolean isEnabled) {
      try {
         JSONObject notificationSettings = new JSONObject();
         notificationSettings.put("IS_ENABLED", isEnabled);
         notificationSettings.put("PRODUCT_NAME", CommonUtil.getProductName());
         notificationSettings.put("NOTIFICATION_MODE", notificationMode);
         com.manageengine.ads.fw.alarm.DownTimeAlarm.updateDownTimeSettings(notificationSettings, notificationMode);
         ServerUpTimeAlarm.updateServerUpTimeSettings(notificationSettings, notificationMode);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateUpAndDowntimeAlarm::" + var3.getMessage(), (Throwable)var3);
      }
   }

   public static JSONArray getNotifyDaysJSON() {
      JSONArray jArr = new JSONArray();

      try {
         Criteria cri = new Criteria(Column.getColumn("ADSLicenseExpiration", "IS_ENABLED"), true, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSLicenseExpiration", cri);
         Iterator it = obj.getRows("ADSLicenseExpiration");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            jArr.put(r.get("DAYS"));
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getNotifyDaysJSON::" + var5.getMessage(), (Throwable)var5);
      }

      return jArr;
   }

   public static void setInstaNotificationSettings(JSONObject serverSettings) {
      try {
         JSONArray allNotifyTypes = InstaNotificationHandler.getAllNotificationTypes();
         JSONObject instantNotifyTypes = new JSONObject();
         JSONObject eventNotifyTypes = new JSONObject();
         boolean isInstantNotifyEnabled = false;
         boolean isEventNotifyEnabled = false;
         new JSONObject();
         new JSONArray();

         for (int i = 0; i < allNotifyTypes.length(); i++) {
            JSONObject notifyObj = allNotifyTypes.getJSONObject(i);
            if (notifyObj.has("NOTIFICATION_PARENT_NAME")) {
               if (notifyObj.optString("NOTIFICATION_PARENT_NAME", null).equalsIgnoreCase("Event Notification")) {
                  if (notifyObj.getBoolean("IS_ENABLED")) {
                     isEventNotifyEnabled = true;
                  }

                  eventNotifyTypes.put(notifyObj.optString("ID", null), notifyObj.getBoolean("IS_ENABLED"));
               } else {
                  if (notifyObj.getBoolean("IS_ENABLED")) {
                     isInstantNotifyEnabled = true;
                  }

                  instantNotifyTypes.put(notifyObj.optString("ID", null), notifyObj.getBoolean("IS_ENABLED"));
               }
            }
         }

         boolean isScheduleEnabled = SchedulerHandler.getTaskInputAdminStatus("InstaNotification") == 3;
         serverSettings.put("EVENT_NOTIFICATION_TYPES", eventNotifyTypes);
         serverSettings.put("INSTANT_NOTIFICATION_TYPES", instantNotifyTypes);
         serverSettings.put("EVENT_NOTIFICATION_STATUS", isScheduleEnabled && isEventNotifyEnabled);
         serverSettings.put("INSTANT_NOTIFICATION_STATUS", isScheduleEnabled && isInstantNotifyEnabled);
         serverSettings.put("INSTA_NOTIFICATION_TYPES_STATUS", JSONUtil.mergeJSON(eventNotifyTypes, new JSONObject(String.valueOf(instantNotifyTypes)), false));
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setInstaNotificationSettings::" + var10.getMessage(), (Throwable)var10);
      }
   }

   public static void updateInstaNotificationSettings(JSONObject serverSettings) {
      try {
         boolean isScheduleEnabled = serverSettings.optBoolean("INSTANT_NOTIFICATION_STATUS") || serverSettings.optBoolean("EVENT_NOTIFICATION_STATUS");
         SchedulerHandler.setTaskInputAdminStatus("InstaNotification", isScheduleEnabled ? 3 : 4);
         JSONObject instaNotifySettings = new JSONObject();
         setInstaNotificationSettings(instaNotifySettings);
         JSONObject oldNotifyStatus = instaNotifySettings.getJSONObject("INSTA_NOTIFICATION_TYPES_STATUS");
         JSONObject updatedNotifyStatus = serverSettings.getJSONObject("INSTA_NOTIFICATION_TYPES_STATUS");
         Iterator<String> it = oldNotifyStatus.keys();

         while (it.hasNext()) {
            String notifyId = it.next();
            boolean oldNotifyValue = oldNotifyStatus.getBoolean(notifyId);
            boolean updatedNotifyValue = updatedNotifyStatus.getBoolean(notifyId);
            if (oldNotifyValue != updatedNotifyValue) {
               InstaNotificationHandler.updateNotificationTypeDetails(updatedNotifyStatus);
               break;
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, ":: Exception in the updateInstaNotificationSettings::" + var9.getMessage(), (Throwable)var9);
      }
   }

   public static JSONObject getServerResponse(Exception e, String message) {
      JSONObject serverResponse = new JSONObject();

      try {
         serverResponse.put("isResponseFailure", true);
         serverResponse.put("isTroubleShooingExists", false);
         Throwable cause = e.getCause();
         String errorMessage = e.getMessage();
         if (message != null && !message.equals("")) {
            errorMessage = message;
         }

         String errorCauseMsg = cause != null && cause.getMessage() != null ? cause.getMessage() : "";
         Pattern errCodePtn = Pattern.compile("[0-9]{3}\\s\\d\\.\\d\\.\\d\\d?");
         Matcher matcher = errCodePtn.matcher(errorMessage);
         String errorCode = "";
         String responseMsg = "";
         if (matcher.find()) {
            errorCode = matcher.group();
            errorMessage = errorMessage.substring(10, errorMessage.length() - 1);
            setTrobleShootingSteps(errorCode, errorMessage, serverResponse);
         } else if (!errorCauseMsg.equals("")) {
            matcher = errCodePtn.matcher(errorCauseMsg);
            if (matcher.find()) {
               errorCauseMsg = errorCauseMsg.substring(10, errorCauseMsg.length() - 1);
               errorCode = matcher.group();
               setTrobleShootingSteps(errorCode, errorCauseMsg, serverResponse);
            }
         }

         if (errorCode.equals("")) {
            setTrobleShootingSteps(errorMessage, errorCauseMsg, serverResponse);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getServerResponse::" + e.getMessage(), (Throwable)e);
      }

      return serverResponse;
   }

   public static void setTrobleShootingSteps(String error, String message, JSONObject serverResponse) {
      new JSONArray();
      Connection conn = null;
      Statement stmt = null;
      ResultSet rs = null;
      RelationalAPI relationalAPI = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         boolean hasErrorInDB = false;
         JSONArray troubleShootingsSteps = new JSONArray();
         String errorCodeQuery = "select * from SSPErrorCodeDetails where '"
            + StringUtil.queryEscape(error)
            + "' like CONCAT(SERVER_ERROR_CODE,'%') and NOTIFICATION_TYPE='MAIL'";
         String finalCrit = errorCodeQuery + " and SERVER_ERROR_MESSAGE like '%" + StringUtil.queryEscape(message) + "%'";
         conn = RelationalAPI.getInstance().getConnection();
         stmt = conn.createStatement(1004, 1007);
         rs = QueryUtil.executeQuery("Searching ERROR Code along with ERROR Message in DataBase ", stmt, finalCrit);
         if (rs.next()) {
            rs = QueryUtil.executeQuery("Searching ERROR Code along with ERROR Message in DataBase ", stmt, finalCrit);
         } else {
            finalCrit = errorCodeQuery + " and '" + StringUtil.queryEscape(message) + "' like CONCAT('%',SERVER_ERROR_MESSAGE,'%')";
            rs = QueryUtil.executeQuery("Searching ERROR Code along with ERROR Message in DataBase ", stmt, finalCrit);
            if (rs.next()) {
               rs = QueryUtil.executeQuery("Searching ERROR Code along with ERROR Message in DataBase ", stmt, finalCrit);
            } else {
               rs = QueryUtil.executeQuery("Searching ERROR Code alone in DataBase ", stmt, errorCodeQuery);
            }
         }

         while (rs.next()) {
            hasErrorInDB = true;
            String errorDes = rs.getString("ERROR_DESCRIPTION");
            if (!serverResponse.has("responseMsg")) {
               serverResponse.put("responseMsg", errorDes);
            }

            String providerType = rs.getString("PROVIDER_TYPE");
            JSONObject errorJSON = new JSONObject();
            errorJSON.put("tBHeader", providerType);
            errorJSON.put("tBHeaderMsg", StringUtil.encodeURIComponent(message.replaceAll("\n", " ")));
            errorJSON.put("tBMsg", errorDes);
            JSONArray tbSteps = new JSONArray();
            String sspErrorCode = rs.getString("SSP_ERROR_CODE");
            SelectQuery query = new SelectQueryImpl(Table.getTable("SSPErrorTrobleshootingStep"));
            query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "ERROR_CODE"));
            query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "STEPS_ID"));
            query.addSelectColumn(Column.getColumn("SSPErrorTrobleshootingStep", "TROUBLESHOOTING_STEP"));
            SortColumn sortCol = new SortColumn(Column.getColumn("SSPErrorTrobleshootingStep", "STEPS_ID"), true);
            query.addSortColumn(sortCol);
            Criteria errorCodeCrit = new Criteria(Column.getColumn("SSPErrorTrobleshootingStep", "ERROR_CODE"), sspErrorCode, 0, false);
            query.setCriteria(errorCodeCrit);
            DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(query);
            if (!obj.isEmpty()) {
               Iterator it = obj.getRows("SSPErrorTrobleshootingStep");

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  String tb = (String)r.get("TROUBLESHOOTING_STEP");
                  tbSteps.put(rb.getString(tb));
               }
            } else {
               tbSteps.put("SMTP Error Code : " + error);
            }

            errorJSON.put("tbSteps", tbSteps);
            troubleShootingsSteps.put(errorJSON);
         }

         if (hasErrorInDB) {
            serverResponse.put("isTroubleShooingExists", hasErrorInDB);
            serverResponse.put("troubleShootingsSteps", troubleShootingsSteps);
         } else {
            serverResponse.put("isTroubleShooingExists", hasErrorInDB);
            serverResponse.put("responseMsg", error);
         }
      } catch (Exception var28) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setTrobleShootingSteps::" + var28.getMessage(), (Throwable)var28);
      } finally {
         QueryUtil.safeClose(rs, stmt, conn);
      }
   }

   private static String handleSendFailedException(Exception mex) throws Exception {
      Hashtable auditProps = new Hashtable();
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      LOGGER.log(Level.SEVERE, "The Error occurs in the SendFailedException.");
      Exception ex = mex;
      boolean resend = false;
      String errorCode = null;

      do {
         if (!(ex instanceof SendFailedException)) {
            if (ex instanceof IOException) {
               auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_network_failure") + " : [" + ex.getMessage() + "]");
               LOGGER.log(Level.SEVERE, "Network Failure or Mail Server Down " + ex.getMessage(), (Throwable)ex);
               if (!resend) {
                  LOGGER.log(Level.SEVERE, "Resending in Network Failure " + ex.getMessage(), (Throwable)ex);
                  resend = true;
               }
            } else if (ex instanceof AuthenticationFailedException) {
               String errorMessage = "adssp.admin.server_settings.mail.username_pwd";
               if (ex.getMessage().contains("basic authentication is disabled")) {
                  errorMessage = "adssp.admin.server_settings.mail.basic_auth_disable";
               }

               if (ex.getMessage().contains("SmtpClientAuthentication is disabled for the Mailbox")) {
                  errorMessage = "adssp.admin.server_settings.mail.smtp_authentication_disabled";
               }

               auditProps.put("STATUS", rb.getString(errorMessage));
               LOGGER.log(Level.SEVERE, "Authentication Failed : " + ex.getMessage(), (Throwable)ex);
            } else if (ex instanceof MessagingException) {
               Throwable cause = ex.getCause();
               if (ex.getMessage() != null && ex.getMessage().toLowerCase().contains("response: -1")) {
                  auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.server_or_port_not_smtp"));
               } else if (cause != null && cause.getMessage() != null && cause.getMessage().contains("Connection timed out: connect")) {
                  auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.server_or_port_not_smtp"));
               } else if (cause != null
                  && cause.getMessage() != null
                  && cause.getMessage()
                     .contains("sun.security.provider.certpath.SunCertPathBuilderException: unable to find valid certification path to requested target")) {
                  auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.not_trusted_smtp_cert"));
               } else if (cause == null || !(cause instanceof SSLHandshakeException) && !(cause instanceof SSLException)) {
                  if (cause != null && cause instanceof SocketTimeoutException) {
                     auditProps.put("STATUS", rb.getString("adssp.admin.mailserver.sockettimeout"));
                  } else if (cause != null && cause instanceof UnknownHostException) {
                     auditProps.put("STATUS", cause.getMessage());
                     errorCode = "Unknown SMTP host";
                  } else if (cause != null && cause instanceof ConnectException && cause.getMessage().contains("Connection refused: connect")) {
                     auditProps.put("STATUS", cause.getMessage());
                     errorCode = "Connection refused: connect";
                  } else if (cause != null && cause.getMessage() != null) {
                     auditProps.put("STATUS", cause.getMessage());
                  } else {
                     auditProps.put("STATUS", ex.getMessage());
                  }
               } else {
                  auditProps.put("STATUS", rb.getString("adssp.admin.mailserver.sslhandshakeerror"));
               }

               LOGGER.log(Level.SEVERE, "The exception is :" + ex.getMessage(), (Throwable)ex);
            } else {
               auditProps.put("STATUS", rb.getString("ads.common.text.unexpected_error"));
               LOGGER.log(Level.SEVERE, "The exception is :" + ex.getMessage(), (Throwable)ex);
            }
            break;
         }

         new StringBuffer();
         SendFailedException sfex = (SendFailedException)ex;
         Address[] invalid = sfex.getInvalidAddresses();
         if (invalid != null) {
            auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_invalid_email_id"));
            LOGGER.log(Level.SEVERE, "InvalidAddresses :: " + invalid);
            break;
         }

         Address[] validUnsent = sfex.getValidUnsentAddresses();
         if (validUnsent != null) {
            LOGGER.log(Level.INFO, "ValidUnsentAddresses :: " + validUnsent);
            if (!resend && validUnsent.length > 0) {
               LOGGER.log(Level.INFO, "Resending in Valid Unsent Address");
               resend = true;
            }
         }

         Address[] validSent = sfex.getValidSentAddresses();
         if (validSent != null) {
            LOGGER.log(Level.INFO, "ValidSentAddresses :: " + validSent);
         }

         if (validUnsent == null && validSent == null && invalid == null && sfex.getMessage().indexOf("Could not connect to SMTP host") != -1) {
            auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_could_not_connect_smtp_host"));
            if (!resend) {
               LOGGER.log(Level.SEVERE, "Resending in Could not connect to SMTP host " + ex.getMessage(), (Throwable)ex);
               resend = true;
            }

            LOGGER.log(Level.SEVERE, "Could not connect to SMTP host error occurs" + ex.getMessage(), (Throwable)ex);
            break;
         }

         if (ex.getMessage().contains("Unknown SMTP host")) {
            auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_network_failure"));
            LOGGER.log(Level.SEVERE, "Network Failure or Mail Server Down " + ex.getMessage(), (Throwable)ex);
            if (!resend) {
               LOGGER.log(Level.SEVERE, "Resending in Network Failure " + ex.getMessage(), (Throwable)ex);
               resend = true;
            }
            break;
         }

         if (ex.getMessage().contains("AuthenticationFailedException")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.productsettings.serversettings.wrong_authentication"));
            LOGGER.log(Level.SEVERE, "Authentication given is mismatch with mail server " + ex.getMessage(), (Throwable)ex);
            break;
         }

         if (ex.getMessage().contains("Unrecognized SSL message")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.productsettings.serversettings.secure_connection"));
            LOGGER.log(Level.SEVERE, "Secure Connection enabled" + ex.getMessage(), (Throwable)ex);
            break;
         }

         if (ex.getMessage().contains("Invalid domain name")) {
            auditProps.put("STATUS", rb.getString("adssp.reports.ste_delivery_rep_invalid_domain_name"));
            LOGGER.log(Level.SEVERE, "Sending mail failed : " + ex.getMessage(), (Throwable)ex);
            break;
         }

         if (ex.getMessage().contains("Must issue a STARTTLS command first")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.mail.start_tls"));
            LOGGER.log(Level.SEVERE, "Must issue a STARTTLS command first : " + ex.getMessage(), (Throwable)ex);
            break;
         }

         if (ex.getMessage().contains("SendAsDenied")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.mail.send_as_denied"));
            LOGGER.log(Level.SEVERE, "Sending mail from address failed: : " + ex.getMessage(), (Throwable)ex);
            break;
         }

         if (ex.getMessage().contains("Authentication Required")) {
            auditProps.put("STATUS", rb.getString("adssp.admin.server_settings.mailsettings.error_description25"));
            LOGGER.log(Level.SEVERE, "Authentication Required : " + ex.getMessage(), (Throwable)ex);
            break;
         }

         if (ex.getMessage() != null) {
            auditProps.put("STATUS", rb.getString("ads.common.text.unexpected_error"));
            LOGGER.log(Level.SEVERE, "Unknown exception occured : " + ex.getMessage(), (Throwable)ex);
            break;
         }
      } while (ex != null);

      return errorCode != null ? errorCode : (String)auditProps.get("STATUS");
   }
}
