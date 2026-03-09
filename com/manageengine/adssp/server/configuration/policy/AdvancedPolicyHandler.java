package com.manageengine.adssp.server.configuration.policy;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.adssp.server.admin.IntegrationHandler;
import com.manageengine.adssp.server.admin.SDPCloudHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.common.FileAttachmentHandler;
import com.manageengine.adssp.server.configuration.layout.ModificationRuleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.dcconfiguration.DCConfigUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.authenticators.SQAAuthenticator;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceConstants;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TabCustomization;
import java.io.File;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class AdvancedPolicyHandler {
   private static Logger logger = Logger.getLogger(AdvancedPolicyHandler.class.getName());
   public static final long RESET_PWD_MAIL_NOTIFICATION_ID = 1L;
   public static final long UNLOCK_ACC_MAIL_NOTIFICATION_ID = 2L;
   public static final long CHANGE_PWD_MAIL_NOTIFICATION_ID = 3L;
   public static final long RP_VC_EMAIL_NOTIFICATION_ID = 4L;
   public static final long RP_VC_MOBILE_NOTIFICATION_ID = 5L;
   public static final long RESET_PWD_SMS_NOTIFICATION_ID = 6L;
   public static final long UNLOCK_ACC_SMS_NOTIFICATION_ID = 7L;
   public static final long CHANGE_PWD_SMS_NOTIFICATION_ID = 8L;
   public static final long RESET_PWD_PUSH_NOTIFICATION_ID = 10L;
   public static final long UNLOCK_ACC_PUSH_NOTIFICATION_ID = 11L;
   public static final long CHANGE_PWD_PUSH_NOTIFICATION_ID = 12L;
   public static final long ADMIN_NOTIFICATION_ID = 9L;
   public static final long RESET_OPERATION_ID = 1L;
   public static final long UNLOCK_OPERATION_ID = 2L;
   public static final long ENROLLMENT_MAIL_NOTIFICATION_ID = 13L;
   public static final long ENROLLMENT_SMS_NOTIFICATION_ID = 14L;
   public static final long SELF_UPDATE_MAIL_NOTIFICATION_ID = 15L;
   public static final long SELF_UPDATE_SMS_NOTIFICATION_ID = 16L;
   public static final long BLOCKED_USER_MAIL_NOTIFICATION_ID = 17L;
   public static final long BLOCKED_USER_SMS_NOTIFICATION_ID = 18L;
   public static final long ENROLLMENT_PUSH_NOTIFICATION_ID = 19L;
   public static final long BLOCKED_USER_PUSH_NOTIFICATION_ID = 20L;
   public static final long TICKET_GENERATION_ID = 21L;
   public static final long TFA_EMAIL_VERIFICATION_CODE_ID = 22L;
   public static final long TFA_SMS_VERIFICATION_CODE_ID = 23L;
   public static final long WIN_TFA_EMAIL_VERIFICATION_CODE_ID = 24L;
   public static final long WIN_TFA_SMS_VERIFICATION_CODE_ID = 25L;
   public static final long SSO_APPS_MFA_EMAIL_VERIFICATION_CODE_ID = 26L;
   public static final long SSO_APPS_MFA_SMS_VERIFICATION_CODE_ID = 27L;
   public static final long OWA_MFA_EMAIL_VERIFICATION_CODE_ID = 28L;
   public static final long OWA_MFA_SMS_VERIFICATION_CODE_ID = 29L;
   public static final long VPN_MFA_EMAIL_NOTIFICATION_ID = 30L;
   public static final long VPN_MFA_SMS_NOTIFICATION_ID = 31L;
   public static final long ADMIN_FAILURE_NOTIFICATION_ID = 32L;
   public static final long SDP_CLOUD_TICKET_GENERATION_ID = 33L;
   public static final long ENROLLMENT_ACTION_BIT_VALUES = 7L;
   public static final long ADMIN_NOTIFICATION_TYPE_BIT_VALUES = 31L;
   public static final long ADMIN_FAILURE_NOTIFICATION_TYPE_BIT_VALUES = 63L;
   public static final long SDP_NOTIFICATION_TYPES_BIT_VALUE = 63L;
   public static final long SDP_CLOUD_NOTIFICATION_TYPES_BIT_VALUE = 63L;
   public static final long UA_VC_EMAIL_NOTIFICATION_ID = 34L;
   public static final long UA_VC_MOBILE_NOTIFICATION_ID = 35L;
   public static final long VPN_SECURE_LINK_NOTIFICATION_ID = 36L;
   public static final long UNBLOCKED_USER_MAIL_NOTIFICATION_ID = 37L;
   public static final long UNBLOCKED_USER_SMS_NOTIFICATION_ID = 38L;
   public static final long UNBLOCKED_USER_PUSH_NOTIFICATION_ID = 39L;
   static Long[] operationIds = new Long[]{1L, 2L};
   static String[] operationModules = new String[]{"RESET", "UNLOCK"};
   public static final String[] DIRECT_MAPPING_TABLES = new String[]{"SSPSecurity", "SSPBlocking", "SSPPolicyGeneral"};
   public static String policyMailNotify = "{1: adssp.reports.audit_report.notification_delivery_report.reset_password_notificaiton,2:adssp.reports.audit_report.notification_delivery_report.unlock_account_notificaiton,3:adssp.reports.audit_report.notification_delivery_report.change_password_notificaiton,4:adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton,9:adssp.reports.audit_report.notification_delivery_report.mail_to_admin, 32: adssp.reports.audit_report.notification_delivery_report.mail_to_admin, 13:adssp.reports.audit_report.notification_delivery_report.enrollment_ack_notification,15:adssp.reports.audit_report.notification_delivery_report.self_update_ack_notification,17:adssp.admin.policies.policy_config.blocked_notification,21:adssp.reports.audit_report.notification_delivery_report.sdp_ticket,22:adssp.reports.audit_report.notification_delivery_report.vc_login,24:adssp.reports.audit_report.notification_delivery_report.vc_login,26:adssp.reports.audit_report.notification_delivery_report.vc_login,28:adssp.reports.audit_report.notification_delivery_report.vc_login,30:adssp.reports.audit_report.notification_delivery_report.vc_login,34:adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton,36:adssp.reports.audit_report.notification_delivery_report.vc_secure_link,37:adssp.admin.policies.policy_config.unblocked_notification}";
   public static String policySMSNotify = "{5: adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton,6: adssp.reports.audit_report.notification_delivery_report.reset_password_notificaiton, 7:adssp.reports.audit_report.notification_delivery_report.unlock_account_notificaiton, 8:adssp.reports.audit_report.notification_delivery_report.change_password_notificaiton,14:adssp.reports.audit_report.notification_delivery_report.enrollment_ack_notification,16:adssp.reports.audit_report.notification_delivery_report.self_update_ack_notification,18:adssp.admin.policies.policy_config.blocked_notification,23:adssp.reports.audit_report.notification_delivery_report.vc_login,25:adssp.reports.audit_report.notification_delivery_report.vc_login,27:adssp.reports.audit_report.notification_delivery_report.vc_login,29:adssp.reports.audit_report.notification_delivery_report.vc_login,31:adssp.reports.audit_report.notification_delivery_report.vc_login,35:adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton,38:adssp.admin.policies.policy_config.unblocked_notification}";
   public static String policyPNNotify = "{10: adssp.reports.audit_report.notification_delivery_report.reset_password_notificaiton, 11:adssp.reports.audit_report.notification_delivery_report.unlock_account_notificaiton, 12:adssp.reports.audit_report.notification_delivery_report.change_password_notificaiton,19:adssp.reports.audit_report.notification_delivery_report.enrollment_ack_notification,20:adssp.admin.policies.policy_config.blocked_notification,39:adssp.admin.policies.policy_config.unblocked_notification}";
   public static final String[] OTHER_TABLES = new String[]{
      "PolicyConfiguration", "PolicyNotifications", "SSPCustomScript", "SSPPasswordPolicy", "SSPPolicyDetails", "SSPPolicies", "SSPTabSettings"
   };
   public static final ArrayList<Long> VERIFICATION_MAIL_SMS_NOTIFY_IDS = new ArrayList<>(Arrays.asList(4L, 5L, 34L, 35L));
   public static final String ADMIN_NOTIFICATION_TYPES = "ADMIN_NOTIFICATION_TYPES";
   public static final String ADMIN_FAILURE_NOTIFICATION_TYPES = "ADMIN_FAILURE_NOTIFICATION_TYPES";
   public static final String ENROLLMENT_MAIL_NOTIFICATION_TYPES = "ENROLLMENT_MAIL_NOTIFICATION_TYPES";
   public static final String ENROLLMENT_SMS_NOTIFICATION_TYPES = "ENROLLMENT_SMS_NOTIFICATION_TYPES";
   public static final String ENROLLMENT_PUSH_NOTIFICATION_TYPES = "ENROLLMENT_PUSH_NOTIFICATION_TYPES";
   public static final String SDP_NOTIFICATION_TYPES = "SDP_NOTIFICATION_TYPES";
   public static final String SDP_CLOUD_NOTIFICATION_TYPES = "SDP_CLOUD_NOTIFICATION_TYPES";
   public static final String RESET_PASSWORD = "RESET_PASSWORD";
   public static final String UNLOCK_ACCOUNT = "UNLOCK_ACCOUNT";
   public static final String CHANGE_PASSWORD = "CHANGE_PASSWORD";
   public static final String ENROLLMENT = "ENROLLMENT";
   public static final String SELF_UPDATE = "SELF_UPDATE";
   public static final String BLOCKED_USER = "BLOCKED_USER";
   public static final String UNBLOCKED_USER = "UNBLOCKED_USER";
   public static final String NEW_USER_ENROLLMENT = "NEW_USER_ENROLLMENT";
   public static final String ENROLLMENT_MODIFICATION = "ENROLLMENT_MODIFICATION";
   public static final String DISENROLLMENT = "DISENROLLMENT";
   public static final JSONObject NOTIFICATION_PROPS = new JSONObject(
      "{ADMIN_NOTIFICATION_TYPES:9,ADMIN_FAILURE_NOTIFICATION_TYPES:32,ENROLLMENT_MAIL_NOTIFICATION_TYPES:13,ENROLLMENT_SMS_NOTIFICATION_TYPES:14,ENROLLMENT_PUSH_NOTIFICATION_TYPES:19,SDP_NOTIFICATION_TYPES:21,SDP_CLOUD_NOTIFICATION_TYPES:33}"
   );
   private static final String MAIL_ATTACHMENT_PATH = "mail_attachments\\\\notification\\\\";
   public static final String POLICY_NOTIFICATIONS_TABLE = "PolicyNotifications";
   public static final String POLICY_NOTIFICATIONS_PROPS_TABLE = "PolicyNotificationsProps";
   public static final String HIDE_CAPTCHA_DETAILS = "HIDE_CAPTCHA_DETAILS";
   public static final String RESET_PASSWORD_CAPTCHA = "RESET_PASSWORD_CAPTCHA";
   public static final String UNLOCK_ACCOUNT_CAPTCHA = "UNLOCK_ACCOUNT_CAPTCHA";
   public static final String CHANGE_PASSWORD_CAPTCHA = "CHANGE_PASSWORD_CAPTCHA";
   public static final String ENABLE_SSO_AUTO_LAUNCH = "ENABLE_SSO_AUTO_LAUNCH";
   public static final String SSO_AUTO_LAUNCH_ORIGIN = "SSO_AUTO_LAUNCH_ORIGIN";
   public static final String SSO_APP_AUTO_LAUNCH_STATUS = "SSO_APP_AUTO_LAUNCH_STATUS";
   public static ArrayList<String> allowedSSPSecurityTableColumns = new ArrayList<>(
      Arrays.asList(
         "POLICY_ID",
         "UA_WHILE_RP",
         "CHANGE_PWD_NEXT_LOGON",
         "HIDE_CAPTCHA_SELFSERVICE",
         "SEND_AUTO_GEN_PWD",
         "PREVENT_COPY_PASTE",
         "ENABLE_RETRY",
         "SHOW_DOMAIN_INFO",
         "PASSWORD_STRENGTH",
         "ENFORCE_PWD_HIS",
         "ONLY_PWD_EXPIRED",
         "HIDE_OLD_PWD"
      )
   );
   public static String sspSecurityTable = "SSPSecurity";
   public static ArrayList<String> allowedSSPBlockingTableColumns = new ArrayList<>(
      Arrays.asList(
         "POLICY_ID",
         "UNBLOCK_MODE",
         "MAX_ATTEMPTS",
         "RESET_ATTEMPTS",
         "BLOCKING_DURATION",
         "PREVENT_RU",
         "PREVENT_RP_LIMIT",
         "PREVENT_RP_DAYS",
         "PREVENT_RP_DAYS",
         "PREVENT_UA_LIMIT",
         "PREVENT_UA_DAYS"
      )
   );
   public static String sspBlocking = "SSPBlocking";

   public static String getRequiredPCValue(Long policyId, String columnName, String tableName) {
      String ret = "";

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         DataObject obj = DBUtil.getPersistence().get(tableName, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow(tableName);
            if (r.get(columnName) != null) {
               ret = r.get(columnName).toString();
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getRequiredPCValue", (Throwable)var7);
      }

      return ret;
   }

   public static void addAPCRows(Long policyId) {
      try {
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();
         List<String> actionNamesList = new ArrayList<>();
         Row sspSecRow = new Row("SSPSecurity");
         sspSecRow.set("POLICY_ID", policyId);
         sspSecRow.set("RP_SESSION_EXPIRY_TIME", new Long(5L));
         sspSecRow.set("RP_SESSION_EXPIRY", new Long(1L));
         sspSecRow.set("UA_SESSION_EXPIRY_TIME", new Long(5L));
         sspSecRow.set("UA_SESSION_EXPIRY", new Long(1L));
         sspSecRow.set("PRODUCT_MFA_SESSION_EXPIRY_TIME", new Long(5L));
         sspSecRow.set("PRODUCT_MFA_SESSION_EXPIRY", new Long(1L));
         sspSecRow.set("SYSTEM_MFA_SESSION_EXPIRY_TIME", new Long(2L));
         sspSecRow.set("SYSTEM_MFA_SESSION_EXPIRY", new Long(1L));
         sspSecRow.set("OWA_MFA_SESSION_EXPIRY_TIME", new Long(2L));
         sspSecRow.set("OWA_MFA_SESSION_EXPIRY", new Long(1L));
         sspSecRow.set("VPN_MFA_SESSION_EXPIRY_TIME", new Long(2L));
         sspSecRow.set("VPN_MFA_SESSION_EXPIRY", new Long(1L));
         dataObject.addRow(sspSecRow);
         actionNamesList.add(PrivilegeAuthorizer.PERMISSION.valueOf("BACKUP_CODE").getActionName());
         Long[] notificationIds = new Long[]{
            1L,
            2L,
            3L,
            4L,
            5L,
            34L,
            35L,
            6L,
            7L,
            8L,
            9L,
            32L,
            21L,
            10L,
            11L,
            12L,
            13L,
            14L,
            15L,
            16L,
            17L,
            18L,
            19L,
            20L,
            22L,
            23L,
            24L,
            25L,
            26L,
            27L,
            28L,
            29L,
            30L,
            31L,
            36L,
            33L,
            37L,
            38L,
            39L
         };
         String[] notificationType = new String[]{
            "Reset Password",
            "Unlock Account",
            "Change Password",
            "RP_VERIFICATION_CODE_MAIL",
            "RP_VERIFICATION_CODE_MOBILE",
            "UA_VERIFICATION_CODE_MAIL",
            "UA_VERIFICATION_CODE_MOBILE",
            "Reset Password",
            "Unlock Account",
            "Change Password",
            "Admin Notification",
            "Admin Failure Notification",
            "Ticket Generation",
            "Reset Password",
            "Unlock Account",
            "Change Password",
            "Enrollment Acknowledgement",
            "Enrollment Acknowledgement",
            "Self Update",
            "Self Update",
            "Blocked User",
            "Blocked User",
            "Enrollment Acknowledgement",
            "Blocked User",
            "LOGON_TFA_MAIL",
            "LOGON_TFA_MOBILE",
            "WIN_TFA_MAIL",
            "WIN_TFA_MOBILE",
            "SSO_APPS_MFA_MAIL",
            "SSO_APPS_MFA_MOBILE",
            "OWA_MFA_MAIL",
            "OWA_MFA_MOBILE",
            "VPN_MFA_MAIL",
            "VPN_MFA_MOBILE",
            "VPN_SECURE_LINK",
            "SDP Cloud Ticket Generation",
            "Unblock User Mail",
            "Unblock User SMS",
            "Unblock User Push"
         };
         String[] subject = new String[]{
            "adssp.admin.policies.policy_config.apc_notify_rp_subject",
            "adssp.admin.policies.policy_config.apc_notify_ua_subject",
            "adssp.admin.policies.policy_config.apc_notify_cp_subject",
            "adssp.admin.policies.policy_config.apc_notify_rp_verify_code_subject",
            "adssp.admin.policies.policy_config.apc_notify_rp_verify_code_subject",
            "adssp.admin.policies.policy_config.apc_notify_ua_verify_code_subject",
            "adssp.admin.policies.policy_config.apc_notify_ua_verify_code_subject",
            "adssp.admin.policies.policy_config.apc_notify_rp_subject",
            "adssp.admin.policies.policy_config.apc_notify_ua_subject",
            "adssp.admin.policies.policy_config.apc_notify_cp_subject",
            "adssp.admin.policies.policy_config.apc_notify_admin_subject",
            "adssp.admin.policies.policy_config.apc_notify_admin_failure_subject",
            "Ticket Subject",
            "adssp.admin.policies.policy_config.apc_notify_rp_subject",
            "adssp.admin.policies.policy_config.apc_notify_ua_subject",
            "adssp.admin.policies.policy_config.apc_notify_cp_subject",
            "adssp.admin.policies.policy_config.aidv_enr_sub",
            "adssp.admin.policies.policy_config.aidv_enr_mob_sub",
            "adssp.reports.audit_report.notification_delivery_report.self_update_ack_notification",
            "adssp.reports.audit_report.notification_delivery_report.self_update_ack_notification",
            "adssp.reports.audit_report.notification_delivery_report.block_user_notification",
            "adssp.reports.audit_report.notification_delivery_report.block_user_notification",
            "adssp.reports.filter.enrollment_notification_ack",
            "adssp.reports.audit_report.notification_delivery_report.block_user_notification",
            "adssp.login.tfa.email_verification_subject",
            "adssp.login.tfa.email_verification_subject",
            "adssp.configuration.mfa.advanced.win_tfa_mail_subject",
            "adssp.configuration.mfa.advanced.win_tfa_mail_subject",
            "adssp.login.sso_apps_mfa.email_verification_subject",
            "adssp.login.sso_apps_mfa.email_verification_subject",
            "adssp.configuration.mfa.advanced.owa_mfa_mail_subject",
            "adssp.configuration.mfa.advanced.owa_mfa_mail_subject",
            "adssp.configuration.mfa.advanced.vpn_mfa_mail_subject",
            "adssp.configuration.mfa.advanced.vpn_mfa_mail_subject",
            "adssp.configuration.mfa.advanced.vpn_mfa_secure_link_subject",
            "SDP Cloud Ticket Subject",
            "adssp.reports.audit_report.notification_delivery_report.unblock_user_notification",
            "adssp.reports.audit_report.notification_delivery_report.unblock_user_notification",
            "adssp.reports.audit_report.notification_delivery_report.unblock_user_notification"
         };
         String[] mailContent = new String[]{
            "adssp.admin.policies.policy_config.apc_notify_rp_body",
            "adssp.admin.policies.policy_config.apc_notify_ua_body",
            "adssp.admin.policies.policy_config.apc_notify_cp_body",
            "adssp.admin.policies.policy_config.apc_notify_rp_mail_verify_code_body",
            "adssp.admin.policies.policy_config.apc_notify_rp_sms_verify_code_body",
            "adssp.admin.policies.policy_config.apc_notify_ua_mail_verify_code_body",
            "adssp.admin.policies.policy_config.apc_notify_ua_sms_verify_code_body",
            "adssp.admin.policies.policy_config.apc_sms_notify_rp_body",
            "adssp.admin.policies.policy_config.apc_sms_notify_ua_body",
            "adssp.admin.policies.policy_config.apc_sms_notify_cp_body",
            "adssp.admin.policies.policy_config.apc_notify_admin_body_new",
            "adssp.admin.policies.policy_config.apc_notify_admin_failure_body_new",
            "{\n\"request\": {\n\"subject\": \"%action%\",\n\"description\": \"%action%\",\n\"requester\": {\n\"name\": \"%displayName%\"\n},\n\"technician\": {\n\"name\": \"ADSSP Technician\"\n},\n\"status\": {\n\"name\": \"Open\"\n}\n}\n}",
            "adssp.admin.policies.policy_config.apc_sms_notify_rp_body",
            "adssp.admin.policies.policy_config.apc_sms_notify_ua_body",
            "adssp.admin.policies.policy_config.apc_sms_notify_cp_body",
            "adssp.admin.policies.policy_config.aidv_enr_cont",
            "adssp.admin.policies.policy_config.aidv_enr_mob_cont",
            "adssp.admin.policies.policy_config.aidv_self_update_content",
            "adssp.admin.policies.policy_config.aidv_self_update_content_sms",
            "adssp.admin.policies.policy_config.aidv_user_blcoked_content",
            "adssp.admin.policies.policy_config.aidv_user_blcoked_content_sms",
            "adssp.admin.policies.policy_config.aidv_enr_mob_cont",
            "adssp.admin.policies.policy_config.aidv_user_blcoked_content_sms",
            "adssp.login.tfa.email_verification_message",
            "adssp.login.tfa.sms_verification_message",
            "adssp.configuration.mfa.advanced.win_tfa_mail_content",
            "adssp.configuration.mfa.advanced.win_tfa_mobile_content",
            "adssp.login.sso_apps_mfa.email_verification_message",
            "adssp.login.sso_apps_mfa.sms_verification_message",
            "adssp.configuration.mfa.advanced.owa_mfa_mail_content",
            "adssp.configuration.mfa.advanced.owa_mfa_mobile_content",
            "adssp.configuration.mfa.advanced.vpn_mfa_mail_content",
            "adssp.configuration.mfa.advanced.vpn_mfa_mobile_content",
            "adssp.configuration.mfa.advanced.vpn_mfa_secure_link_content",
            "{\n\"request\": {\n\"subject\": \"%action%\",\n\"description\": \"%action%\",\n\"requester\": {\n\"name\": \"%displayName%\"\n},\n\"status\": {\n\"name\": \"Open\"\n}\n}\n}",
            "adssp.admin.policies.policy_config.aidv_user_unblcoked_content_mail",
            "adssp.admin.policies.policy_config.aidv_user_unblcoked_content_sms",
            "adssp.admin.policies.policy_config.aidv_user_unblcoked_content_push"
         };
         String[] sendVia = new String[]{
            "MAIL",
            "MAIL",
            "MAIL",
            "MAIL",
            "SMS",
            "MAIL",
            "SMS",
            "SMS",
            "SMS",
            "SMS",
            "MAIL",
            "MAIL",
            "MAIL",
            "PushNotification",
            "PushNotification",
            "PushNotification",
            "MAIL",
            "SMS",
            "MAIL",
            "SMS",
            "MAIL",
            "SMS",
            "PushNotification",
            "PushNotification",
            "MAIL",
            "SMS",
            "MAIL",
            "SMS",
            "MAIL",
            "SMS",
            "MAIL",
            "SMS",
            "MAIL",
            "SMS",
            "MAIL",
            "MAIL",
            "MAIL",
            "SMS",
            "PushNotification"
         };
         Long[] enabled = new Long[]{
            0L,
            0L,
            0L,
            1L,
            1L,
            1L,
            1L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            0L,
            1L,
            1L,
            1L,
            1L,
            1L,
            1L,
            1L,
            1L,
            1L,
            1L,
            1L,
            0L,
            0L,
            0L,
            0L
         };
         addCommonRows(dataObject, policyId, notificationIds, notificationType, subject, mailContent, sendVia, enabled);
         Row row = new Row("SSPPolicies");
         row.set("POLICYCONFIG_ID", policyId);
         row.set("POLICY_ID", SchedulerHandler.RESET_TASK_ID);
         row.set("POLICY_NAME", "Reset Password Policy");
         dataObject.addRow(row);
         row = new Row("SSPPolicies");
         row.set("POLICYCONFIG_ID", policyId);
         row.set("POLICY_ID", SchedulerHandler.UNLOCK_TASK_ID);
         row.set("POLICY_NAME", "UnLockOut Policy");
         dataObject.addRow(row);
         row = new Row("SSPPolicyDetails");
         row.set("POLICYCONFIG_ID", policyId);
         row.set("POLICY_ID", SchedulerHandler.RESET_TASK_ID);
         row.set("PROPERTY_NAME", "pwdValue");
         row.set("PROPERTY_VALUE", "%logonName%");
         dataObject.addRow(row);
         Criteria crit = new Criteria(Column.getColumn("SSPQASettings", "POLICY_ID"), policyId, 0);
         DataObject obj = DBUtil.getPersistence().get("SSPQASettings", crit);
         if (obj.isEmpty()) {
            Row sspQARow = new Row("SSPQASettings");
            sspQARow.set("POLICY_ID", policyId);
            dataObject.addRow(sspQARow);
         }

         SQAAuthenticator.addQuestionDetails(policyId);

         for (int i = 0; i < operationIds.length; i++) {
            Row sspCustomRow = new Row("SSPCustomScript");
            sspCustomRow.set("POLICY_ID", policyId);
            sspCustomRow.set("OPERATION_ID", operationIds[i]);
            dataObject.addRow(sspCustomRow);
         }

         createPwdPolicyRows(policyId, dataObject);
         Row sspPolGenRow = new Row("SSPPolicyGeneral");
         sspPolGenRow.set("POLICY_ID", policyId);
         sspPolGenRow.set("PWD_SYNC_ON_SUCCESS", "1");
         sspPolGenRow.set("UNLOCK_SYNC_ON_SUCCESS", "1");
         dataObject.addRow(sspPolGenRow);
         actionNamesList.add(PrivilegeAuthorizer.PERMISSION.valueOf("PERSONALIZE").getActionName());
         JSONObject tabDetails = TabCustomization.getDUTabs();
         Iterator keys = tabDetails.keys();

         while (keys.hasNext()) {
            JSONObject json = (JSONObject)tabDetails.get((String)keys.next());
            Long priority = (Long)json.get("PRIORITY");
            Long tabId = (Long)json.get("TAB_ID");
            if (!TabCustomization.PERSONALIZE_TAB_ID.equals(tabId) && !TabCustomization.UNAVAILABLE_TAB_ID.equals(tabId)) {
               Row sspTabs = new Row("SSPTabSettings");
               sspTabs.set("POLICY_ID", policyId);
               sspTabs.set("TAB_ID", tabId);
               sspTabs.set("TAB_DISPLAY_NAME", (String)json.get("TAB_DISPLAY_NAME"));
               sspTabs.set("PRIORITY", priority);
               sspTabs.set("IS_DEFAULT", priority.equals(1L));
               dataObject.addRow(sspTabs);
            }
         }

         DBUtil.getPersistence().add(dataObject);
         PrivilegeAuthorizer.Handler.updatePolicyPermissions(policyId, actionNamesList);
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception in addAPCRows", (Throwable)var20);
      }

      MFAAdvancedConfigHandler.addRows(policyId);
   }

   public static void addCommonRows(
      DataObject dataObject,
      Long policyId,
      Long[] notificationIds,
      String[] notificationType,
      String[] subject,
      String[] mailContent,
      String[] sendVia,
      Long[] enabled
   ) throws Exception {
      Row sspBlockRow = new Row("SSPBlocking");
      sspBlockRow.set("POLICY_ID", policyId);
      sspBlockRow.set("UNBLOCK_MODE", 1);
      sspBlockRow.set("MAX_ATTEMPTS", 5);
      sspBlockRow.set("RESET_ATTEMPTS", 30);
      sspBlockRow.set("BLOCKING_DURATION", 30);
      dataObject.addRow(sspBlockRow);
      Row sspOfflineMFARow = new Row("SSPOfflineMFASettings");
      sspOfflineMFARow.set("POLICY_ID", policyId);
      dataObject.addRow(sspOfflineMFARow);

      for (int i = 0; i < notificationIds.length; i++) {
         Row polNotificationRow = new Row("PolicyNotifications");
         polNotificationRow.set("POLICY_ID", policyId);
         polNotificationRow.set("NOTIFICATION_ID", notificationIds[i]);
         polNotificationRow.set("NOTIFICATION_TYPE", notificationType[i]);
         polNotificationRow.set("SUBJECT", subject[i]);
         String content = mailContent[i];
         if (PolicyHandler.isLocalUserPolicyID(policyId)) {
            HttpServletRequest request = SecurityUtil.getCurrentRequest();
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            content = rb.getString(content);
            if ("MAIL".equalsIgnoreCase(sendVia[i])) {
               content = content.replaceAll("\\n", "<br>");
               content = CommonUtil.removeUnsafeScripts(content);
               content = content.replaceAll("<br />", "<br>");
            }
         }

         polNotificationRow.set("MAIL_CONTENT", content);
         polNotificationRow.set("SEND_VIA", sendVia[i]);
         polNotificationRow.set("ENABLED", enabled[i]);
         dataObject.addRow(polNotificationRow);
         if (notificationIds[i] == 33L
            || notificationIds[i] == 21L
            || notificationIds[i] == 9L
            || notificationIds[i] == 32L
            || notificationIds[i] == 13L
            || notificationIds[i] == 14L
            || notificationIds[i] == 19L) {
            Row policyNotifyPropsRow = new Row("PolicyNotificationsProps");
            policyNotifyPropsRow.set("UNIQUE_ID", polNotificationRow.get("UNIQUE_ID"));
            if (notificationIds[i] == 9L) {
               policyNotifyPropsRow.set("PROP_NAME", "ADMIN_NOTIFICATION_TYPES");
               policyNotifyPropsRow.set("PROP_VALUE", 31L);
            } else if (notificationIds[i] == 32L) {
               policyNotifyPropsRow.set("PROP_NAME", "ADMIN_FAILURE_NOTIFICATION_TYPES");
               policyNotifyPropsRow.set("PROP_VALUE", 63L);
            } else if (notificationIds[i] == 21L) {
               policyNotifyPropsRow.set("PROP_NAME", "SDP_NOTIFICATION_TYPES");
               policyNotifyPropsRow.set("PROP_VALUE", 63L);
            } else if (notificationIds[i] == 33L) {
               policyNotifyPropsRow.set("PROP_NAME", "SDP_CLOUD_NOTIFICATION_TYPES");
               policyNotifyPropsRow.set("PROP_VALUE", 63L);
            } else {
               if (notificationIds[i] == 13L) {
                  policyNotifyPropsRow.set("PROP_NAME", "ENROLLMENT_MAIL_NOTIFICATION_TYPES");
               } else if (notificationIds[i] == 14L) {
                  policyNotifyPropsRow.set("PROP_NAME", "ENROLLMENT_SMS_NOTIFICATION_TYPES");
               } else if (notificationIds[i] == 19L) {
                  policyNotifyPropsRow.set("PROP_NAME", "ENROLLMENT_PUSH_NOTIFICATION_TYPES");
               }

               policyNotifyPropsRow.set("PROP_VALUE", 7L);
            }

            dataObject.addRow(policyNotifyPropsRow);
         }
      }
   }

   public static void addLocalUserAPCRows(Long policyId) {
      try {
         DataObject dataObject = DBUtil.getPersistence().constructDataObject();
         Row sspSecRow = new Row("SSPSecurity");
         sspSecRow.set("POLICY_ID", policyId);
         sspSecRow.set("SYSTEM_MFA_SESSION_EXPIRY", new Long(1L));
         sspSecRow.set("BACKUP_VERIFICATION_CODE_ENABLED", new Long(0L));
         sspSecRow.set("DENY_DUPLICATE_EMAILID_ENROLLMENT", true);
         sspSecRow.set("DENY_DUPLICATE_MOBILENO_ENROLLMENT", true);
         dataObject.addRow(sspSecRow);
         Long[] notificationIds = new Long[]{13L, 14L, 24L, 25L, 17L, 18L, 37L, 38L};
         String[] notificationType = new String[]{
            "Enrollment Acknowledgement",
            "Enrollment Acknowledgement",
            "WIN_TFA_MAIL",
            "WIN_TFA_MOBILE",
            "Blocked User",
            "Blocked User",
            "Unblock User Mail",
            "Unblock User SMS"
         };
         String[] subject = new String[]{
            "adssp.admin.policies.policy_config.aidv_enr_sub",
            "adssp.admin.policies.policy_config.aidv_enr_mob_sub",
            "adssp.configuration.mfa.advanced.win_tfa_mail_subject",
            "adssp.configuration.mfa.advanced.win_tfa_mail_subject",
            "adssp.reports.audit_report.notification_delivery_report.block_user_notification",
            "adssp.reports.audit_report.notification_delivery_report.block_user_notification",
            "adssp.reports.audit_report.notification_delivery_report.unblock_user_notification",
            "adssp.reports.audit_report.notification_delivery_report.unblock_user_notification"
         };
         String[] mailContent = new String[]{
            "adssp.admin.policies.policy_config.aidv_enr_cont",
            "adssp.admin.policies.policy_config.aidv_enr_mob_cont",
            "adssp.configuration.mfa.advanced.win_tfa_mail_content",
            "adssp.configuration.mfa.advanced.win_tfa_mobile_content",
            "adssp.admin.policies.policy_config.aidv_user_blcoked_content",
            "adssp.admin.policies.policy_config.aidv_user_blcoked_content_sms",
            "adssp.admin.policies.policy_config.aidv_user_unblcoked_content_mail",
            "adssp.admin.policies.policy_config.aidv_user_unblcoked_content_sms"
         };
         String[] sendVia = new String[]{"MAIL", "SMS", "MAIL", "SMS", "MAIL", "SMS", "MAIL", "SMS"};
         Long[] enabled = new Long[]{0L, 0L, 1L, 1L, 1L, 1L, 1L, 1L};
         addCommonRows(dataObject, policyId, notificationIds, notificationType, subject, mailContent, sendVia, enabled);
         Row sspPCModulesRow = new Row("SSPPCPOLICYVSMODULES");
         sspPCModulesRow.set("POLICY_ID", policyId);
         sspPCModulesRow.set("PC_MODULE_ID", MFAAdvancedConfigHandler.SSPPC_VERFICATION_CODE_MODULE_ID);
         sspPCModulesRow.set("FLAG_BIT_VALS", MFAAdvancedConfigHandler.SSPPC_TECHNICIAN_FLAG_BIT_VALUE);
         dataObject.addRow(sspPCModulesRow);
         DBUtil.getPersistence().add(dataObject);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in addLocalUserAPCRows", (Throwable)var10);
      }
   }

   public static void createPwdPolicyRows(Long policyId, DataObject dataObject) {
      try {
         String[][] policyPropsValues = new String[][]{
            {"Strong", "8", "1", "1", "1", "1", "2", "1", "5"},
            {"Good", "6", "1", "1", "1", "1", "2", "1"},
            {"Weak", "5"},
            {"Too Short", "4"},
            {"Custom", "8", "1", "1", "1", "1", "2", "1", "5", "-1", "3", "qwerty,asdf,1234"}
         };
         String[] policyProps = new String[]{
            "LEVEL_NAME",
            "MIN_LEN",
            "NO_OF_SPL_CHARS",
            "UPPER_CASE",
            "LOWER_CASE",
            "NUMERAL_REQ",
            "PREVENT_REPEATED_CHARS",
            "PALINDROME_REQ",
            "PREVENT_CHARS_FRM_NAME",
            "MAX_LEN",
            "START_WITH_ALPHA",
            "EXCLUDED_WORDS"
         };
         new Row();

         for (int i = 0; i < policyPropsValues.length; i++) {
            Row sspPwdPolRow = new Row("SSPPasswordPolicy");
            sspPwdPolRow.set("POLICY_ID", policyId);

            for (int j = 0; j < policyPropsValues[i].length; j++) {
               String columnType = sspPwdPolRow.getColumnType(policyProps[j]);
               Object columnValue = MetaDataUtil.convert(policyPropsValues[i][j], columnType);
               sspPwdPolRow.set(policyProps[j], columnValue);
            }

            dataObject.addRow(sspPwdPolRow);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in createPwdPolicyRows", (Throwable)var9);
      }
   }

   public static JSONObject getAPCDetails(Long policyId, ADSSPResourceBundle rb) {
      JSONObject apcDetails = new JSONObject();
      ArrayList tableNames = new ArrayList();
      tableNames.addAll(Arrays.asList(DIRECT_MAPPING_TABLES));
      tableNames.addAll(Arrays.asList(OTHER_TABLES));
      ArrayList arrayList = new ArrayList();
      arrayList.add("SSPTabSettings");

      try {
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         DataObject dataObject = DBUtil.getPersistence().get(tableNames, arrayList, crit);
         if (!dataObject.isEmpty()) {
            for (int i = 0; i < DIRECT_MAPPING_TABLES.length; i++) {
               Row r = dataObject.getFirstRow(DIRECT_MAPPING_TABLES[i]);
               if (r != null) {
                  if (DIRECT_MAPPING_TABLES[i].equals(sspSecurityTable)) {
                     for (String sspSecurityColumn : allowedSSPSecurityTableColumns) {
                        apcDetails.put(sspSecurityColumn, r.get(sspSecurityColumn));
                     }
                  } else if (DIRECT_MAPPING_TABLES[i].equals(sspBlocking)) {
                     for (String sspBlockingColumn : allowedSSPBlockingTableColumns) {
                        apcDetails.put(sspBlockingColumn, r.get(sspBlockingColumn));
                     }
                  } else {
                     List columnList = r.getColumns();

                     for (int j = 0; j < columnList.size(); j++) {
                        String column = (String)columnList.get(j);
                        apcDetails.put(column, r.get(column));
                     }
                  }
               }
            }

            Row polConfRow = dataObject.getFirstRow("PolicyConfiguration");
            String domainName = (String)polConfRow.get("DOMAIN_NAME");
            JSONArray captchaDetails = getSelfServiceCaptchaDetails(apcDetails.getLong("HIDE_CAPTCHA_SELFSERVICE"));
            apcDetails.put("HIDE_CAPTCHA_DETAILS", captchaDetails);
            JSONArray notificationTypes = constructNotificationDetails();
            apcDetails.put("NOTIFICATION_TYPES", notificationTypes);
            JSONObject notificationDetails = new JSONObject();
            Iterator it = dataObject.getRows("PolicyNotifications");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               List columnList = row.getColumns();
               Long nId = (Long)row.get("NOTIFICATION_ID");
               if (!VERIFICATION_MAIL_SMS_NOTIFY_IDS.contains(nId)) {
                  for (int j = 0; j < columnList.size(); j++) {
                     String column = (String)columnList.get(j);
                     String colVal = rb.getString(row.get(column) != null ? row.get(column).toString() : "");
                     if (column.equalsIgnoreCase("MAIL_ATT_PATH")) {
                        setMailAttachments(notificationDetails, colVal, nId);
                     } else if (!nId.equals(21L)
                        && !nId.equals(33L)
                        && "MAIL".equalsIgnoreCase((String)row.get("SEND_VIA"))
                        && column.equalsIgnoreCase("MAIL_CONTENT")) {
                        colVal = colVal.replaceAll("\\n", "<br>");
                        colVal = CommonUtil.removeUnsafeScripts(colVal);
                        colVal = colVal.replaceAll("<br />", "<br>");
                     }

                     notificationDetails.put(
                        ((nId.equals(33L) || nId.equals(21L)) && column.equalsIgnoreCase("MAIL_CONTENT") ? "SDP_CONTENT" : column) + "_" + nId, colVal
                     );
                  }
               }
            }

            if (!notificationDetails.has("NOTIFICATION_ID_9")) {
               addAdminNotificationDetails(policyId, notificationDetails, rb);
            }

            JSONObject adsMailProp = MailHandler.getMailSettings();
            if (((String)notificationDetails.get("MAIL_ID_9")).equals("") && adsMailProp.has("ADMIN_MAIL_ID") && adsMailProp.get("ADMIN_MAIL_ID") != null) {
               notificationDetails.put("MAIL_ID_9", adsMailProp.get("ADMIN_MAIL_ID"));
            }

            if (((String)notificationDetails.get("MAIL_ID_32")).equals("") && adsMailProp.has("ADMIN_MAIL_ID") && adsMailProp.get("ADMIN_MAIL_ID") != null) {
               notificationDetails.put("MAIL_ID_32", adsMailProp.get("ADMIN_MAIL_ID"));
            }

            apcDetails.put("NOTIFICATION_DETAILS", notificationDetails);
            JSONObject sdpServerDetails = IntegrationHandler.getAddOnList("ManageEngine ServiceDesk Plus");
            String technicianKey = com.manageengine.ads.fw.util.CommonUtil.getProductParamValue(
               com.manageengine.ads.fw.util.CommonUtil.getProductId("ManageEngine ServiceDesk Plus"), "TECHNICIAN_KEY"
            );
            String sdpAPIUrl = "#";
            if (sdpServerDetails != null && technicianKey != null) {
               sdpAPIUrl = com.manageengine.ads.fw.util.CommonUtil.constructURL(
                     sdpServerDetails.optString("PROTOCOL", null),
                     sdpServerDetails.optString("HOST", null),
                     (Integer)sdpServerDetails.get("PORT"),
                     "",
                     "/SetUpWizard.do?forwardTo=apidoc"
                  )
                  .toString();
            }

            apcDetails.put("SDP_API_URL", sdpAPIUrl);
            apcDetails.put("IS_SDP_CLOUD_INTEGRATED", SDPCloudHandler.isSDPCloudIntegrated());
            apcDetails.put("CUSTOM_LDAP_ATTRIBUTES", ReportAttributeHandler.getInstance().getFieldList());
            SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyNotifications"));
            sq.addJoin(new Join("PolicyNotifications", "PolicyNotificationsProps", new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2));
            Criteria cr = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
            sq.setCriteria(cr);
            sq.addSelectColumn(Column.getColumn("PolicyNotificationsProps", "*"));
            DataObject obj = DataAccess.get(sq);
            if (!obj.isEmpty()) {
               JSONObject notificationProps = new JSONObject();
               Iterator iter = obj.getRows("PolicyNotificationsProps");

               while (iter.hasNext()) {
                  Row row = (Row)iter.next();
                  String propName = (String)row.get("PROP_NAME");
                  Long propValue = (Long)row.get("PROP_VALUE");
                  notificationProps.put(propName, getEnabledNotificationTypes(propValue, propName));
               }

               apcDetails.put("NOTIFICATION_PROPS", notificationProps);
            }

            for (int ix = 0; ix < operationIds.length; ix++) {
               Criteria cri = new Criteria(Column.getColumn("SSPCustomScript", "OPERATION_ID"), operationIds[ix], 0);
               Row row = dataObject.getRow("SSPCustomScript", cri);
               String isEnabled = "0";
               String script = "";
               if (row != null) {
                  isEnabled = (String)row.get("IS_ENABLED");
                  script = row.get("SCRIPT_COMMAND") != null ? (String)row.get("SCRIPT_COMMAND") : script;
               }

               apcDetails.put("IS_CUSTOM_SCRIPT_ENABLED_" + operationModules[ix], isEnabled);
               apcDetails.put("SCRIPT_COMMAND_" + operationModules[ix], script);
            }

            Iterator iterator = dataObject.getRows("SSPPolicies");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Long policyConfigId = (Long)row.get("POLICY_ID");
               String jsonKey = policyConfigId.equals(SchedulerHandler.UNLOCK_TASK_ID) ? "UNLOCK" : "RESET";
               String isAutomaticSet = !((String)row.get("AUTOMATIC")).equals("1") && !((String)row.get("AUTOMATIC")).equals("true") ? "0" : "1";
               apcDetails.put("AUTOMATIC_" + jsonKey, isAutomaticSet);
               if (isAutomaticSet.equals("1")) {
                  SchedulerHandler.getInstance();
                  SchedulerHandler.fillSchedulerPolicy(policyId, policyConfigId, apcDetails);
               } else {
                  apcDetails.put("SCHEDULE_TYPE_" + jsonKey, "daily");
                  apcDetails.put("TIME_OF_DAY_" + jsonKey, 0);
                  apcDetails.put("MINS_OF_HOUR_" + jsonKey, 0);
               }
            }

            Row sspPolDetailsRow = dataObject.getFirstRow("SSPPolicyDetails");
            if (sspPolDetailsRow != null) {
               String pwdValue = (String)sspPolDetailsRow.get("PROPERTY_VALUE");
               String propName = (String)sspPolDetailsRow.get("PROPERTY_NAME");
               if (propName.equals("pwdValue") && (pwdValue == null || pwdValue.equals(""))) {
                  pwdValue = "%logonName%";
               }

               apcDetails.put("PWD_TYPE", propName);
               apcDetails.put("PWD_VALUE", pwdValue);
            }

            ArrayList dcList = DCConfigUtil.getDCNames(domainName);
            apcDetails.put("DC_LIST", dcList);
            String specificDomainSelection = "0";
            if ("1".equals(apcDetails.get("UPDATE_ALL_DC"))) {
               apcDetails.put("SELECTED_DCS_FOR_RU", dcList);
               specificDomainSelection = "1";
            } else {
               JSONArray selectedDCsForRU = getDCsToBeUpdatedForRU(policyId);
               if (selectedDCsForRU.length() > 0) {
                  specificDomainSelection = "1";
               }

               apcDetails.put("SELECTED_DCS_FOR_RU", selectedDCsForRU);
            }

            apcDetails.put("SYNC_SPECIFIC_DCS", specificDomainSelection);
            String scheduleDefaultData = "{\"SCHEDULE_RESET\":\"daily\",\"TIME_OF_DAY_RESET\":0,\"MINS_OF_HOUR_RESET\":0}";
            JSONObject tabDetails = TabCustomization.getTabDetails(policyId, rb);
            apcDetails.put("TAB_DETAILS", tabDetails.toJSONArray(tabDetails.names()));
            getPolicyCriteriaFilterData(apcDetails, rb);
            apcDetails.put("POLICY_LDAP_CRITERIA", getPolicyLDAPCriteria(policyId));
            apcDetails.put("ATTACHMENT_FILES_LIMIT", ADSSPPersUtil.getSyMParameter("ATTACHMENT_FILES_LIMIT"));
         }
      } catch (Exception var25) {
         logger.log(Level.SEVERE, "Exception in getAPCDetails", (Throwable)var25);
      }

      return apcDetails;
   }

   public static JSONArray getSelfServiceCaptchaDetails(Long currentBitValue) {
      JSONArray hideCaptchaDetails = new JSONArray();

      try {
         JSONObject captchaBitValues = getSelfServiceCaptchaBitValues();
         Iterator<String> keys = captchaBitValues.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            JSONObject captchaDetails = new JSONObject();
            switch (key) {
               case "RESET_PASSWORD_CAPTCHA":
                  captchaDetails.put("SERVER_VALUE", key);
                  captchaDetails.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_security_reset_password_captcha_page");
                  captchaDetails.put("ORDER", 0);
                  break;
               case "UNLOCK_ACCOUNT_CAPTCHA":
                  captchaDetails.put("SERVER_VALUE", key);
                  captchaDetails.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_security_unlock_account_captcha_page");
                  captchaDetails.put("ORDER", 1);
                  break;
               case "CHANGE_PASSWORD_CAPTCHA":
                  captchaDetails.put("SERVER_VALUE", key);
                  captchaDetails.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_security_change_password_captcha_page");
                  captchaDetails.put("ORDER", 2);
            }

            captchaDetails.put("HIDE_CAPTCHA_ENABLED", (captchaBitValues.getLong(key) & currentBitValue) != 0L);
            hideCaptchaDetails.put(captchaDetails.getInt("ORDER"), captchaDetails);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage());
      }

      return hideCaptchaDetails;
   }

   public static JSONObject getSelfServiceCaptchaBitValues() {
      JSONObject captchaBitValue = new JSONObject();

      try {
         captchaBitValue.put("RESET_PASSWORD_CAPTCHA", PasswordSelfServiceConstants.RESET_PAGE_CAPTCHA_VALUE);
         captchaBitValue.put("UNLOCK_ACCOUNT_CAPTCHA", PasswordSelfServiceConstants.UNLOCK_PAGE_CAPTCHA_VALUE);
         captchaBitValue.put("CHANGE_PASSWORD_CAPTCHA", PasswordSelfServiceConstants.CHANGE_PASSWORD_PAGE_CAPTCHA_VALUE);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, var2.getMessage());
      }

      return captchaBitValue;
   }

   public static JSONArray getDCsToBeUpdatedForRU(Long policyID) {
      JSONArray arr = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPolicyDCMapping", "POLICY_ID"), policyID, 0);
         DataObject obj = DBUtil.getPersistence().get("SSPPolicyDCMapping", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPPolicyDCMapping");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               arr.put(r.get("DC_NAME"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getDCsToBeUpdatedForRU", (Throwable)var6);
      }

      return arr;
   }

   public static ArrayList setDCsToBeUpdatedForRU(Long policyID, JSONArray dcList) {
      ArrayList arr = new ArrayList();

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPolicyDCMapping", "POLICY_ID"), policyID, 0);
         DBUtil.getPersistence().delete(crit);
         DataObject obj = DBUtil.getPersistence().constructDataObject();

         for (int i = 0; i < dcList.length(); i++) {
            Row r = new Row("SSPPolicyDCMapping");
            r.set("POLICY_ID", policyID);
            r.set("DC_NAME", dcList.getString(i));
            obj.addRow(r);
         }

         DBUtil.getPersistence().add(obj);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in setDCsToBeUpdatedForRU", (Throwable)var7);
      }

      return arr;
   }

   private static void addAdminNotificationDetails(Long policyId, JSONObject jsonObject, ADSSPResourceBundle rb) {
      try {
         Criteria crit = null;
         DataObject object = CommonUtil.getPersistence().get("PolicyNotifications", crit);
         Row polNotificationRow = new Row("PolicyNotifications");
         polNotificationRow.set("POLICY_ID", policyId);
         polNotificationRow.set("NOTIFICATION_ID", 9L);
         polNotificationRow.set("NOTIFICATION_TYPE", "Admin Notification");
         polNotificationRow.set("SUBJECT", "adssp.admin.policies.policy_config.apc_notify_admin_subject");
         polNotificationRow.set("MAIL_CONTENT", "adssp.admin.policies.policy_config.apc_notify_admin_body");
         polNotificationRow.set("SEND_VIA", "MAIL");
         polNotificationRow.set("ENABLED", new Long(0L));
         object.addRow(polNotificationRow);
         DBUtil.getPersistence().update(object);
         jsonObject.put("SUBJECT_9", rb.getString("adssp.admin.policies.policy_config.apc_notify_admin_subject"));
         jsonObject.put("MAIL_CONTENT_9", rb.getString("adssp.admin.policies.policy_config.apc_notify_admin_body"));
         jsonObject.put("ENABLED_9", 0);
         jsonObject.put("MAIL_ID_9", "");
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in addAdminNotificationDetails", (Throwable)var6);
      }
   }

   public static JSONArray constructNotificationDetails() {
      JSONArray notification = new JSONArray();
      String[] notifyTypes = new String[]{
         "RESET_PWD", "UNLOCK_ACC", "CHANGE_PWD", "ENROLLMENT", "SELF_UPDATE", "BLOCKED_USER", "UNBLOCKED_USER", "ADMIN_NOTIFICATION"
      };

      try {
         for (String notifyType : notifyTypes) {
            JSONObject details = new JSONObject();
            switch (notifyType) {
               case "RESET_PWD":
                  details.put("NOTIFICATION_DISPLAY_NAME", "adssp.common.text.reset_pwd");
                  details.put("NOTIFICATION_TYPE", notifyType);
                  details.put("IS_ACTIVE", true);
                  details.put("MAIL_NOTIFICATION_ID", 1L);
                  details.put("SMS_NOTIFICATION_ID", 6L);
                  details.put("PUSH_NOTIFICATION_ID", 10L);
                  break;
               case "CHANGE_PWD":
                  details.put("NOTIFICATION_DISPLAY_NAME", "adssp.admin.policies.policy_config.apc_notify_change_pwd");
                  details.put("NOTIFICATION_TYPE", notifyType);
                  details.put("IS_ACTIVE", false);
                  details.put("MAIL_NOTIFICATION_ID", 3L);
                  details.put("SMS_NOTIFICATION_ID", 8L);
                  details.put("PUSH_NOTIFICATION_ID", 12L);
                  break;
               case "UNLOCK_ACC":
                  details.put("NOTIFICATION_DISPLAY_NAME", "adssp.common.text.unlock");
                  details.put("NOTIFICATION_TYPE", notifyType);
                  details.put("IS_ACTIVE", false);
                  details.put("MAIL_NOTIFICATION_ID", 2L);
                  details.put("SMS_NOTIFICATION_ID", 7L);
                  details.put("PUSH_NOTIFICATION_ID", 11L);
                  break;
               case "ENROLLMENT":
                  details.put("NOTIFICATION_DISPLAY_NAME", "adssp.admin.policies.policy_config.aidv_enrollment");
                  details.put("NOTIFICATION_TYPE", notifyType);
                  details.put("IS_ACTIVE", false);
                  details.put("MAIL_NOTIFICATION_ID", 13L);
                  details.put("SMS_NOTIFICATION_ID", 14L);
                  details.put("PUSH_NOTIFICATION_ID", 19L);
                  break;
               case "SELF_UPDATE":
                  details.put("NOTIFICATION_DISPLAY_NAME", "adssp.admin.policies.policy_config.self_update_heading");
                  details.put("NOTIFICATION_TYPE", notifyType);
                  details.put("IS_ACTIVE", false);
                  details.put("MAIL_NOTIFICATION_ID", 15L);
                  details.put("SMS_NOTIFICATION_ID", 16L);
                  break;
               case "BLOCKED_USER":
                  details.put("NOTIFICATION_DISPLAY_NAME", "adssp.admin.policies.policy_config.aidv_user_blcoked");
                  details.put("NOTIFICATION_TYPE", notifyType);
                  details.put("IS_ACTIVE", false);
                  details.put("MAIL_NOTIFICATION_ID", 17L);
                  details.put("SMS_NOTIFICATION_ID", 18L);
                  details.put("PUSH_NOTIFICATION_ID", 20L);
                  break;
               case "UNBLOCKED_USER":
                  details.put("NOTIFICATION_DISPLAY_NAME", "adssp.admin.policies.policy_config.aidv_user_unblcoked");
                  details.put("NOTIFICATION_TYPE", notifyType);
                  details.put("IS_ACTIVE", false);
                  details.put("MAIL_NOTIFICATION_ID", 37L);
                  details.put("SMS_NOTIFICATION_ID", 38L);
                  details.put("PUSH_NOTIFICATION_ID", 39L);
                  break;
               case "ADMIN_NOTIFICATION":
                  details.put("NOTIFICATION_DISPLAY_NAME", "adssp.admin.policies.policy_config.apc_notify_admin");
                  details.put("NOTIFICATION_TYPE", notifyType);
                  details.put("IS_ACTIVE", false);
                  details.put("MAIL_NOTIFICATION_ID", 9L);
                  details.put("MAIL_FAILURE_NOTIFICATION_ID", 32L);
                  details.put("TICKET_GENERATION_ID", 21L);
                  details.put("SDP_CLOUD_TICKET_GENERATION_ID", 33L);
            }

            notification.put(details);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in constructNotificationDetails", (Throwable)var9);
      }

      return notification;
   }

   public static void getPolicyCriteriaFilterData(JSONObject apcDetails, ADSSPResourceBundle rb) {
      try {
         JSONArray relationalOperators = ModificationRuleHandler.getMRRelationalOperators(rb);
         JSONArray attributeData = ReportAttributeHandler.getInstance().getCustomFieldList();
         JSONObject filterConditions = new JSONObject();
         JSONObject filterAttributes = new JSONObject();
         JSONObject filterLDAPAttributes = new JSONObject();

         for (int i = 0; i < relationalOperators.length(); i++) {
            JSONObject eachData = relationalOperators.getJSONObject(i);
            filterConditions.put(eachData.optString("REL_OPERATOR_NAME", null), eachData.optString("DISPLAY_NAME", null));
         }

         apcDetails.put("FILTER_CONDITIONS", filterConditions);

         for (int i = 0; i < attributeData.length(); i++) {
            JSONObject eachData = attributeData.getJSONObject(i);
            filterAttributes.put(eachData.optString("TITLE", null), eachData.optString("DISPLAY_NAME", null));
            filterLDAPAttributes.put(eachData.optString("TITLE", null), eachData.optString("LDAP_NAME", null));
         }

         apcDetails.put("FILTER_ATTRIBUTES", filterAttributes);
         apcDetails.put("FILTER_LDAP_ATTRIBUTES", filterLDAPAttributes);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getPolicyCriteriaFilterData", (Throwable)var9);
      }
   }

   public static JSONArray getPolicyLDAPCriteria(Long policyID) {
      JSONArray conditionsList = new JSONArray();

      try {
         Criteria condcrit = new Criteria(Column.getColumn("SSPPolicyLDAPCriteria", "POLICY_ID"), policyID, 0);
         DataObject obj = DBUtil.getPersistence().get("SSPPolicyLDAPCriteria", condcrit);
         Iterator conditionItr = obj.getRows("SSPPolicyLDAPCriteria");

         while (conditionItr.hasNext()) {
            JSONObject condition = new JSONObject();
            Row r = (Row)conditionItr.next();
            condition.put("CONDITION_ID", (Long)r.get("CONDITION_ID"));
            condition.put("FILTER_ATTRIBUTE", (String)r.get("ATTRIB_LDAP_NAME"));
            condition.put("FILTER_CONDITION", (String)r.get("RELATIONAL_OPERATOR"));
            condition.put("FILTER_VALUE", (String)r.get("ATTRIB_VALUE"));
            condition.put("CRITERIA_CONDITION", (String)r.get("LOGICAL_OPERATOR"));
            condition.put("ORDER_ID", (Long)r.get("ORDER_ID"));
            condition.put("POLICY_ID", (Long)r.get("POLICY_ID"));
            conditionsList.put(condition);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getPolicyLDAPCriteria", (Throwable)var7);
      }

      return conditionsList;
   }

   public static JSONObject setAPCDetails(JSONObject requestObject, ADSSPResourceBundle rb) {
      JSONObject status = new JSONObject();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Long policyId = requestObject.getLong("POLICY_ID");
         JSONArray policyCriteria = requestObject.getJSONArray("POLICY_LDAP_CRITERIA");
         setPolicyLDAPCriteria(policyCriteria, policyId);
         ArrayList tableNames = new ArrayList();
         tableNames.addAll(Arrays.asList(DIRECT_MAPPING_TABLES));
         tableNames.addAll(Arrays.asList(OTHER_TABLES));
         ArrayList arrayList = new ArrayList();
         arrayList.add("SSPTabSettings");
         Criteria crit = new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0);
         DataObject dataObject = DBUtil.getPersistence().get(tableNames, arrayList, crit);

         for (int i = 0; i < DIRECT_MAPPING_TABLES.length; i++) {
            Row r = dataObject.getFirstRow(DIRECT_MAPPING_TABLES[i]);
            if (r != null) {
               List columnList = null;
               if (DIRECT_MAPPING_TABLES[i].equals(sspSecurityTable)) {
                  columnList = allowedSSPSecurityTableColumns;
               } else if (DIRECT_MAPPING_TABLES[i].equals(sspBlocking)) {
                  columnList = allowedSSPBlockingTableColumns;
               } else {
                  columnList = r.getColumns();
               }

               for (int j = 1; j < columnList.size(); j++) {
                  String column = (String)columnList.get(j);
                  String value = requestObject.optString(column);
                  if (value != null) {
                     String columnType = r.getColumnType(column);
                     if (columnType.equalsIgnoreCase("BIGINT")) {
                        value = String.valueOf(Integer.parseInt(value));
                     }

                     r.set(column, MetaDataUtil.convert(value, columnType));
                  }
               }

               dataObject.updateRow(r);
            }
         }

         Long hideCaptchaBitValue = getEnabledSelfServiceCaptchaBitValue(requestObject.getJSONArray("HIDE_CAPTCHA_DETAILS"));
         MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", new JSONObject("{\"HIDE_CAPTCHA_SELFSERVICE\":" + hideCaptchaBitValue + "}"));
         PrivilegeAuthorizer.Handler.setPrivilegeAccess(
            PrivilegeAuthorizer.PERMISSION.PERSONALIZE, policyId, !requestObject.optString("HIDE_PERSONALIZE").equals("1")
         );
         ArrayList<String> processedBufferIDs = new ArrayList<>();
         JSONObject attachedFiles = new JSONObject();
         JSONObject notificationDetails = requestObject.getJSONObject("NOTIFICATION_DETAILS");
         LinkedHashMap<Long, Long> blockNotificationMap = new LinkedHashMap<>();
         blockNotificationMap.put(37L, 17L);
         blockNotificationMap.put(38L, 18L);
         blockNotificationMap.put(39L, 20L);
         Iterator it = dataObject.getRows("PolicyNotifications");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            if (row != null) {
               Long nId = (Long)row.get("NOTIFICATION_ID");
               if (!VERIFICATION_MAIL_SMS_NOTIFY_IDS.contains(nId)) {
                  List columnList = row.getColumns();

                  for (int jx = 0; jx < columnList.size(); jx++) {
                     String column = (String)columnList.get(jx);
                     String value = (nId.equals(33L) || nId.equals(21L)) && column.equalsIgnoreCase("MAIL_CONTENT")
                        ? notificationDetails.optString("SDP_CONTENT_" + nId, null)
                        : notificationDetails.optString(column + "_" + nId, null);
                     if (column.equalsIgnoreCase("ENABLED") && (nId.equals(37L) || nId.equals(38L) || nId.equals(39L))) {
                        value = notificationDetails.optString(column + "_" + blockNotificationMap.get(nId), null);
                     }

                     if (value != null) {
                        String columnType = row.getColumnType(column);
                        Object columnValue = MetaDataUtil.convert(value, columnType);
                        if (column.equals("MAIL_ATT_PATH")) {
                           String sourcePath = "";
                           String destinationPath = "";
                           JSONArray savedFilesArray = notificationDetails.optJSONArray("ATTACHED_FILES_ARRAY_" + nId, new JSONArray());
                           String prevMailAttPath = (String)row.get(column);
                           String sourceFolder = FileAttachmentHandler.getBufferTableData((String)columnValue, loginId);
                           String destinationFolder = StringUtil.isEmpty(prevMailAttPath)
                              ? null
                              : prevMailAttPath.replace("mail_attachments\\\\notification\\\\", "");
                           if (!StringUtil.isEmpty(sourceFolder)) {
                              if (StringUtil.isEmpty(destinationFolder)) {
                                 destinationFolder = sourceFolder;
                              }

                              sourcePath = "temp\\\\mail_attachments\\\\" + sourceFolder;
                              destinationPath = "mail_attachments\\\\notification\\\\" + destinationFolder;
                              FileAttachmentHandler.moveTempFileToMailAttachDirectory(sourcePath, destinationPath);
                              processedBufferIDs.add((String)columnValue);
                           } else if (!StringUtil.isEmpty(destinationFolder) && !savedFilesArray.isEmpty()) {
                              destinationPath = "mail_attachments\\\\notification\\\\" + destinationFolder;
                           }

                           if (!savedFilesArray.isEmpty()) {
                              attachedFiles.put(destinationFolder, savedFilesArray);
                           }

                           row.set(column, destinationPath);
                        } else {
                           row.set(column, columnValue);
                        }
                     }
                  }
               }

               dataObject.updateRow(row);
            }
         }

         FileAttachmentHandler.removeUnusedMailAttachments("notification", attachedFiles);
         FileAttachmentHandler.deleteBufferEntries(processedBufferIDs, loginId);
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyNotifications"));
         sq.addJoin(new Join("PolicyNotifications", "PolicyNotificationsProps", new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2));
         Criteria cr = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
         sq.setCriteria(cr);
         sq.addSelectColumn(Column.getColumn("PolicyNotificationsProps", "*"));
         DataObject obj = DataAccess.get(sq);
         if (!obj.isEmpty()) {
            JSONObject notificationProps = requestObject.getJSONObject("NOTIFICATION_PROPS");
            Iterator iter = obj.getRows("PolicyNotificationsProps");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               if (row != null) {
                  String propName = (String)row.get("PROP_NAME");
                  row.set("PROP_VALUE", getEnabledNotificationTypesBitValue(notificationProps.getJSONArray(propName), propName));
                  obj.updateRow(row);
               }
            }

            DataAccess.update(obj);
         }

         JSONArray tabDetails = requestObject.getJSONArray("TAB_DETAILS");
         JSONObject tabProp = TabCustomization.getDUTabs();

         for (int ix = 0; ix < tabDetails.length(); ix++) {
            JSONObject tabObject = tabDetails.getJSONObject(ix);
            Long tabId = tabObject.getLong("TAB_ID");
            boolean isDefault = tabObject.optString("IS_DEFAULT").equalsIgnoreCase("true") || tabObject.optString("IS_DEFAULT").equalsIgnoreCase("1");
            Criteria cri = new Criteria(Column.getColumn("SSPTabSettings", "TAB_ID"), tabId, 0);
            Row row = dataObject.getRow("SSPTabSettings", cri);
            if (row != null) {
               row.set("PRIORITY", tabObject.getLong("PRIORITY"));
               row.set("IS_DEFAULT", isDefault);
               dataObject.updateRow(row);
            } else {
               row = new Row("SSPTabSettings");
               row.set("POLICY_ID", policyId);
               row.set("TAB_ID", tabId);
               row.set("PRIORITY", new Long(ix));
               row.set("IS_DEFAULT", isDefault);
               row.set("TAB_DISPLAY_NAME", (String)((JSONObject)tabProp.get(Long.toString(tabId))).get("TAB_DISPLAY_NAME"));
               dataObject.addRow(row);
            }
         }

         for (int ixx = 0; ixx < operationIds.length; ixx++) {
            String scriptCommand = requestObject.optString("SCRIPT_COMMAND_" + operationModules[ixx], null);
            String isCustomScriptEnabled = requestObject.optString("IS_CUSTOM_SCRIPT_ENABLED_" + operationModules[ixx], null);
            boolean isEnabled = isCustomScriptEnabled != null && isCustomScriptEnabled.equalsIgnoreCase("1");
            if (isEnabled && scriptCommand != null && !scriptCommand.isEmpty()) {
               JSONObject validationResult = validateCustomScript(scriptCommand);
               if (!validationResult.getBoolean("IS_VALID")) {
                  String errorMessage = validationResult.getString("ERROR");
                  return status.put("eSTATUS", rb.getString(errorMessage));
               }
            }

            Criteria cri = new Criteria(Column.getColumn("SSPCustomScript", "OPERATION_ID"), operationIds[ixx], 0);
            Row row = dataObject.getRow("SSPCustomScript", cri);
            if (row == null) {
               row = new Row("SSPCustomScript");
               row.set("POLICY_ID", policyId);
               row.set("OPERATION_ID", operationIds[ixx]);
               dataObject.addRow(row);
            }

            row.set("IS_ENABLED", MetaDataUtil.convert(isCustomScriptEnabled, row.getColumnType("IS_ENABLED")));
            if (isEnabled) {
               row.set("SCRIPT_COMMAND", scriptCommand == null ? "" : StringUtil.decodeURIComponent(scriptCommand));
            }

            dataObject.updateRow(row);
         }

         String[] var10000 = new String[]{"AUTOMATIC_", "SCHEDULE_", "TIME_OF_DAY_", "DAY_OF_WEEK_", "DATE_OF_MONTH_", "MINS_OF_HOUR_"};
         String autoRP = requestObject.optString("AUTOMATIC_RESET", null);
         String autoUA = requestObject.optString("AUTOMATIC_UNLOCK", null);
         setAutomaticVals(autoRP, autoUA, policyId);
         if (autoRP.equals("1")) {
            String pwdProp = requestObject.optString("PWD_TYPE", null);
            crit = new Criteria(Column.getColumn("SSPPolicyDetails", "POLICYCONFIG_ID"), policyId, 0);
            Row r4 = dataObject.getRow("SSPPolicyDetails", crit);
            if (pwdProp.equalsIgnoreCase("customPwd")) {
               r4.set("PROPERTY_VALUE", "");
            } else {
               String pwdValue = requestObject.optString("PWD_VALUE", null);
               r4.set("PROPERTY_VALUE", pwdValue);
            }

            r4.set("PROPERTY_NAME", pwdProp);
            dataObject.updateRow(r4);
            SchedulerHandler.getInstance().updatePolicyScheduler(requestObject.getJSONObject("SCHEDULE_PROPS_RESET"), policyId, SchedulerHandler.RESET_TASK_ID);
         } else {
            SchedulerHandler.getInstance().deletePolicyScheduler(policyId, SchedulerHandler.RESET_TASK_ID);
         }

         if (autoUA.equals("1")) {
            SchedulerHandler.getInstance()
               .updatePolicyScheduler(requestObject.getJSONObject("SCHEDULE_PROPS_UNLOCK"), policyId, SchedulerHandler.UNLOCK_TASK_ID);
         } else {
            SchedulerHandler.getInstance().deletePolicyScheduler(policyId, SchedulerHandler.UNLOCK_TASK_ID);
         }

         if (requestObject.optString("SYNC_SPECIFIC_DCS").equals("0") || requestObject.optString("UPDATE_ALL_DC").equals("1")) {
            Criteria policyDCMapcrit = new Criteria(Column.getColumn("SSPPolicyDCMapping", "POLICY_ID"), policyId, 0);
            DBUtil.getPersistence().delete(policyDCMapcrit);
         } else if (requestObject.optString("SYNC_SPECIFIC_DCS").equals("1") && requestObject.optString("UPDATE_ALL_DC").equals("0")) {
            setDCsToBeUpdatedForRU(policyId, requestObject.getJSONArray("SELECTED_DCS_FOR_RU"));
         }

         DBUtil.getPersistence().update(dataObject);
         PolicyHandler.auditPolicyModifier(policyId);
         status.put(
            "sSTATUS",
            rb.getString("adssp.domain_user.my_info.update_photo.success") + " " + StringUtil.encodeURIComponent(requestObject.optString("POLICY_NAME", null))
         );
      } catch (Exception var30) {
         logger.log(Level.SEVERE, "Exception in setAPCDetails", (Throwable)var30);
      }

      return status;
   }

   public static Long getEnabledSelfServiceCaptchaBitValue(JSONArray hideCaptchaDetails) {
      Long hideCaptchaEnabledBitVal = 0L;

      try {
         JSONObject captchaBitValues = getSelfServiceCaptchaBitValues();

         for (int i = 0; i < hideCaptchaDetails.length(); i++) {
            JSONObject captchaDetails = hideCaptchaDetails.getJSONObject(i);
            String key = captchaDetails.optString("SERVER_VALUE", null);
            if (captchaDetails.getBoolean("HIDE_CAPTCHA_ENABLED")) {
               hideCaptchaEnabledBitVal = hideCaptchaEnabledBitVal | captchaBitValues.getLong(key);
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return hideCaptchaEnabledBitVal;
   }

   public static void setPolicyLDAPCriteria(JSONArray conditionsArr, Long policyID) {
      try {
         deletePolicyLDAPAttributes(policyID);
         DataObject ruleObj = DBUtil.getPersistence().constructDataObject();

         for (int i = 0; i < conditionsArr.length(); i++) {
            JSONObject condition = conditionsArr.getJSONObject(i);
            if (condition.has("FILTER_ATTRIBUTE")) {
               Row condRow = new Row("SSPPolicyLDAPCriteria");
               condRow.set("ATTRIB_LDAP_NAME", (String)condition.get("FILTER_ATTRIBUTE"));
               condRow.set("RELATIONAL_OPERATOR", (String)condition.get("FILTER_CONDITION"));
               condRow.set("ATTRIB_VALUE", (String)condition.get("FILTER_VALUE"));
               condRow.set("LOGICAL_OPERATOR", (String)condition.get("CRITERIA_CONDITION"));
               condRow.set("ORDER_ID", condition.getLong("ORDER_ID"));
               condRow.set("POLICY_ID", policyID);
               ruleObj.addRow(condRow);
            }
         }

         DBUtil.getPersistence().update(ruleObj);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in setPolicyLDAPCriteria", (Throwable)var6);
      }
   }

   public static void deletePolicyLDAPAttributes(long policyid) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPPolicyLDAPCriteria", "POLICY_ID"), policyid, 0);
         DBUtil.getPersistence().delete(crit);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in deletePolicyLDAPAttributes", (Throwable)var3);
      }
   }

   public static void setAutomaticVals(String reset, String unlock, Long policyConfigId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPPolicies", "POLICYCONFIG_ID"), policyConfigId, 0);
         DataObject dataObject = DBUtil.getPersistence().get("SSPPolicies", c);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("SSPPolicies");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String columnType = r.getColumnType("AUTOMATIC");
               if (((Long)r.get("POLICY_ID")).equals(SchedulerHandler.UNLOCK_TASK_ID)) {
                  Object columnValue = MetaDataUtil.convert(unlock, columnType);
                  r.set("AUTOMATIC", columnValue);
               } else if (((Long)r.get("POLICY_ID")).equals(SchedulerHandler.RESET_TASK_ID)) {
                  Object columnValue = MetaDataUtil.convert(reset, columnType);
                  r.set("AUTOMATIC", columnValue);
               }

               dataObject.updateRow(r);
            }

            DBUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in setAutomaticVals", (Throwable)var9);
      }
   }

   public static JSONObject getCustomScriptValues(Long policyId, Long operationId) {
      JSONObject ret = new JSONObject();

      try {
         String tableName = "SSPCustomScript";
         Criteria crit = new Criteria(Column.getColumn(tableName, "POLICY_ID"), policyId, 0);
         crit = crit.and(new Criteria(Column.getColumn(tableName, "OPERATION_ID"), operationId, 0));
         DataObject obj = DBUtil.getPersistence().get(tableName, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getRow(tableName);
            String script = (String)r.get("SCRIPT_COMMAND");
            ret.put("isEnabled", r.get("IS_ENABLED"));
            ret.put("scriptCommand", script != null ? script : "");
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getCustomScriptValues", (Throwable)var8);
      }

      return ret;
   }

   public static String getDomainName(Long policyId) {
      Connection connection = null;
      DataSet dataSet = null;
      String domainName = "";

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyConfiguration"));
         sq.addJoin(
            new Join(
               Table.getTable("PolicyConfiguration"), Table.getTable("ADSMDomainConfiguration"), new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2
            )
         );
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "POLICY_ID"));
         sq.addSelectColumn(Column.getColumn("PolicyConfiguration", "DOMAIN_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_FLAT_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DNS_NAME"));
         sq.setCriteria(new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), policyId, 0));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);
         if (dataSet.next()) {
            domainName = "{'DOMAIN_NAME':'"
               + (String)dataSet.getValue("DOMAIN_NAME")
               + "', 'DOMAIN_FLAT_NAME':'"
               + (String)dataSet.getValue("DOMAIN_FLAT_NAME")
               + "', 'POLICY_ID':'"
               + (Long)dataSet.getValue("POLICY_ID")
               + "', 'DOMAIN_DNS_NAME':'"
               + (String)dataSet.getValue("DOMAIN_DNS_NAME")
               + "'}";
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getDomainName", (Throwable)var9);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return domainName;
   }

   public static boolean isHidePersonalizationEnabled(String loginName, String domainName) {
      boolean hidePersonalize = false;

      try {
         Long policyId = PolicyHandler.getPolicyId(domainName, loginName);
         hidePersonalize = isHidePersonalizationEnabledForPolicy(policyId);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isHidePersonalizationEnabled", (Throwable)var4);
      }

      return hidePersonalize;
   }

   public static boolean isHidePersonalizationEnabled(Long loginId) {
      boolean hidePersonalize = false;

      try {
         Long policyId = PolicyHandler.getPolicyId(loginId);
         hidePersonalize = isHidePersonalizationEnabledForPolicy(policyId);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in isHidePersonalizationEnabled", (Throwable)var3);
      }

      return hidePersonalize;
   }

   public static boolean isHidePersonalizationEnabledForPolicy(Long policyId) {
      if (policyId != null) {
         String personalizeVal = getRequiredPCValue(policyId, "HIDE_PERSONALIZE", "SSPPolicyGeneral");
         return StringUtil.isEmpty(personalizeVal) ? false : new Long(personalizeVal).equals(1L);
      } else {
         return false;
      }
   }

   public static JSONObject validateCustomScript(String scriptCommand) {
      String IS_VALID = "IS_VALID";
      String ERROR = "ERROR";
      JSONObject validationResult = new JSONObject();
      String scriptFileName = scriptCommand.split(" ")[0];
      String[] reservedWindowsFileNameCharacters = new String[]{"<", ">", ":", "\"", "/", "\\", "|", "?", "*"};
      boolean containsInvalidCharacters = Arrays.stream(reservedWindowsFileNameCharacters).parallel().anyMatch(scriptFileName::contains);
      if (containsInvalidCharacters) {
         return validationResult.put(IS_VALID, false).put(ERROR, "adssp.config.policy.config.advanced.alert.script_invalid_file_name");
      } else if (scriptFileName.contains("..")) {
         return validationResult.put(IS_VALID, false).put(ERROR, "adssp.config.policy.config.advanced.alert.script_no_double_dots");
      } else if (!scriptFileName.contains(".")) {
         return validationResult.put(IS_VALID, false).put(ERROR, "adssp.config.policy.config.advanced.alert.script_no_extension_provided");
      } else {
         List<String> allowedExtensions = Arrays.asList("vbs", "ps1");
         String[] splitScript = scriptFileName.split("\\.");
         String extension = splitScript[splitScript.length - 1];
         if (!allowedExtensions.contains(extension)) {
            return validationResult.put(IS_VALID, false).put(ERROR, "adssp.config.policy.config.advanced.alert.script_invalid_extension");
         } else {
            int noOfDoubleQuotes = StringUtils.countMatches(scriptCommand, "\"");
            int noOfEscapedDoubleQuotes = StringUtils.countMatches(scriptCommand, "\\\"");
            int noOfUnEscapedDoubleQuotes = noOfDoubleQuotes - noOfEscapedDoubleQuotes;
            return noOfUnEscapedDoubleQuotes % 2 != 0
               ? validationResult.put(IS_VALID, false).put(ERROR, "adssp.config.policy.config.advanced.alert.script_unbalanced_double_quotes")
               : validationResult.put(IS_VALID, true);
         }
      }
   }

   private static void setMailAttachments(JSONObject props, String mailPath, Long notificationId) {
      try {
         JSONArray tmpFilesArray = new JSONArray();
         if (!mailPath.equals("")) {
            mailPath = new File(System.getProperty("server.home")).getAbsolutePath().replaceFirst("\\\\bin\\\\..", "\\\\webapps\\\\adssp\\\\" + mailPath);

            try {
               File cpFile = new File(mailPath);
               File[] fList = cpFile.listFiles();

               for (int j = 0; j < fList.length; j++) {
                  JSONObject tmFiles = new JSONObject();
                  String attachName = fList[j].getName();
                  long fileSize = fList[j].length();
                  tmFiles.put("CLIENT_FILE_NAME", attachName);
                  tmFiles.put("ATTACHMENT_SIZE", fileSize);
                  tmFiles.put("SERVER_FILE_NAME", attachName);
                  tmFiles.put("FOLDER_NAME", props.optString("FOLDER_NAME_" + notificationId, null));
                  tmpFilesArray.put(tmFiles);
               }
            } catch (Exception var11) {
               logger.log(Level.INFO, "Invalid mail_attr_path ");
            }
         }

         if (tmpFilesArray.length() != 0) {
            props.put("MAIL_ATT_FILES_" + notificationId, tmpFilesArray);
         } else {
            JSONArray attFiles = new JSONArray();
            props.put("MAIL_ATT_FILES_" + notificationId, attFiles);
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage());
      }
   }

   public static JSONArray getEnabledNotificationTypes(Long currentBitValue, String notificationType) {
      JSONArray notificationDetailsArray = new JSONArray();

      try {
         JSONObject defaultNotifyTypeBitValues = getDefaultAPCBitValues(notificationType);
         Iterator<String> keys = defaultNotifyTypeBitValues.keys();

         while (keys.hasNext()) {
            String key = keys.next();
            JSONObject notifyDetailsObj = new JSONObject();
            if (!notificationType.equals("ADMIN_NOTIFICATION_TYPES")
               && !notificationType.equals("ADMIN_FAILURE_NOTIFICATION_TYPES")
               && !notificationType.equals("SDP_NOTIFICATION_TYPES")
               && !notificationType.equals("SDP_CLOUD_NOTIFICATION_TYPES")) {
               if (!notificationType.equals("ENROLLMENT_MAIL_NOTIFICATION_TYPES")
                  && !notificationType.equals("ENROLLMENT_SMS_NOTIFICATION_TYPES")
                  && !notificationType.equals("ENROLLMENT_PUSH_NOTIFICATION_TYPES")) {
                  break;
               }

               switch (key) {
                  case "NEW_USER_ENROLLMENT":
                     notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_enroll_newuser");
                     notifyDetailsObj.put("ORDER", 0);
                     break;
                  case "ENROLLMENT_MODIFICATION":
                     notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_enroll_modification");
                     notifyDetailsObj.put("ORDER", 1);
                     break;
                  case "DISENROLLMENT":
                     notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_enroll_disenrollment");
                     notifyDetailsObj.put("ORDER", 2);
               }
            } else {
               getAdminNotificationTypes(key, notifyDetailsObj);
            }

            notifyDetailsObj.put("SERVER_VALUE", (defaultNotifyTypeBitValues.getLong(key) & currentBitValue) != 0L);
            notifyDetailsObj.put("KEY", key);
            notificationDetailsArray.put(notifyDetailsObj.getInt("ORDER"), notifyDetailsObj);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, var9.getMessage());
      }

      return notificationDetailsArray;
   }

   public static void getAdminNotificationTypes(String key, JSONObject notifyDetailsObj) {
      switch (key) {
         case "RESET_PASSWORD":
            notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_reset_password_notification");
            notifyDetailsObj.put("ORDER", 0);
            notifyDetailsObj.put("MAIL_NID", 1L);
            break;
         case "UNLOCK_ACCOUNT":
            notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_unlock_account_notification");
            notifyDetailsObj.put("ORDER", 1);
            notifyDetailsObj.put("MAIL_NID", 2L);
            break;
         case "CHANGE_PASSWORD":
            notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_change_password_notification");
            notifyDetailsObj.put("ORDER", 2);
            notifyDetailsObj.put("MAIL_NID", 3L);
            break;
         case "ENROLLMENT":
            notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_enrollment_notification");
            notifyDetailsObj.put("ORDER", 3);
            notifyDetailsObj.put("MAIL_NID", 13L);
            break;
         case "SELF_UPDATE":
            notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_self_update_notification");
            notifyDetailsObj.put("ORDER", 4);
            notifyDetailsObj.put("MAIL_NID", 15L);
            break;
         case "BLOCKED_USER":
            notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_blocked_user_notification");
            notifyDetailsObj.put("ORDER", 5);
            notifyDetailsObj.put("MAIL_NID", 17L);
            break;
         case "UNBLOCKED_USER":
            notifyDetailsObj.put("CLIENT_VALUE", "adssp.admin.policies.policy_config.apc_unblocked_user_notification");
            notifyDetailsObj.put("ORDER", 6);
            notifyDetailsObj.put("MAIL_NID", 37L);
      }
   }

   public static Long getEnabledNotificationTypesBitValue(JSONArray notificationTypes, String type) {
      Long notificationTypesBitValue = 0L;

      try {
         JSONObject defaultNotificationTypesBitValues = getDefaultAPCBitValues(type);

         for (int i = 0; i < notificationTypes.length(); i++) {
            JSONObject notifyDetails = notificationTypes.getJSONObject(i);
            String key = notifyDetails.optString("KEY", null);
            if (notifyDetails.getBoolean("SERVER_VALUE")) {
               notificationTypesBitValue = notificationTypesBitValue | defaultNotificationTypesBitValues.getLong(key);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage());
      }

      return notificationTypesBitValue;
   }

   public static JSONObject getDefaultAPCBitValues(String notificationType) {
      JSONObject defaultBitValue = new JSONObject();

      try {
         if (notificationType.equals("ADMIN_NOTIFICATION_TYPES")
            || notificationType.equals("ADMIN_FAILURE_NOTIFICATION_TYPES")
            || notificationType.equals("SDP_NOTIFICATION_TYPES")
            || notificationType.equals("SDP_CLOUD_NOTIFICATION_TYPES")) {
            defaultBitValue.put("RESET_PASSWORD", 1);
            defaultBitValue.put("UNLOCK_ACCOUNT", 2);
            defaultBitValue.put("CHANGE_PASSWORD", 4);
            defaultBitValue.put("ENROLLMENT", 8);
            defaultBitValue.put("SELF_UPDATE", 16);
            if (!notificationType.equals("ADMIN_NOTIFICATION_TYPES")) {
               defaultBitValue.put("BLOCKED_USER", 32);
            }
         } else if (notificationType.equals("ENROLLMENT_MAIL_NOTIFICATION_TYPES")
            || notificationType.equals("ENROLLMENT_SMS_NOTIFICATION_TYPES")
            || notificationType.equals("ENROLLMENT_PUSH_NOTIFICATION_TYPES")) {
            defaultBitValue.put("NEW_USER_ENROLLMENT", 1);
            defaultBitValue.put("ENROLLMENT_MODIFICATION", 2);
            defaultBitValue.put("DISENROLLMENT", 4);
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage());
      }

      return defaultBitValue;
   }

   public static Boolean isEnableNotificationType(Long policyId, String notificationType, String action) {
      Boolean isEnable = false;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicyNotifications"));
         sq.addJoin(new Join("PolicyNotifications", "PolicyNotificationsProps", new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2));
         Criteria cr = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
         cr = cr.and(new Criteria(Column.getColumn("PolicyNotificationsProps", "PROP_NAME"), notificationType, 0));
         sq.setCriteria(cr);
         sq.addSelectColumn(Column.getColumn("PolicyNotificationsProps", "*"));
         DataObject obj = DataAccess.get(sq);
         if (!obj.isEmpty()) {
            Row row = obj.getRow("PolicyNotificationsProps");
            if (row.get("PROP_VALUE") != null) {
               Long bitValue = (Long)row.get("PROP_VALUE");
               JSONArray bitValueArray = getEnabledNotificationTypes(bitValue, notificationType);
               if (!bitValueArray.isEmpty()) {
                  for (int i = 0; i < bitValueArray.length(); i++) {
                     JSONObject tempJson = (JSONObject)bitValueArray.get(i);
                     if (tempJson.get("KEY").equals(action)) {
                        isEnable = (Boolean)tempJson.get("SERVER_VALUE");
                        break;
                     }
                  }
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage());
      }

      return isEnable;
   }

   public static ArrayList<String> getSavedFolders() {
      return getSavedFolders(null);
   }

   public static ArrayList<String> getSavedFolders(Long policyId) {
      ArrayList<String> savedFolders = new ArrayList<>();

      try {
         Criteria criteria = null;
         if (policyId != null) {
            criteria = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
         }

         DataObject obj = DBUtil.getPersistence().get("PolicyNotifications", criteria);
         Iterator iterator = obj.getRows("PolicyNotifications");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String path = (String)row.get("MAIL_ATT_PATH");
            if (path != null) {
               String[] filePath = path.split("\\\\");
               String folderName = filePath[filePath.length - 1];
               savedFolders.add(folderName);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getSavedFolders method ", (Throwable)var9);
      }

      return savedFolders;
   }
}
