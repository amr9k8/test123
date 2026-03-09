package com.manageengine.adssp.server.reports;

import com.manageengine.adssp.server.reports.audit.BlockedUsersHistoryAuditReportHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class AuditMgmtUtil {
   private static volatile AuditMgmtUtil handle = null;
   public static final long ENROLLMENT_NOTIFICATION = 2L;
   public static final long PWD_EXPIRE_NOTIFICATION = 4L;
   public static final long ACC_EXPIRE_NOTIFICATION = 8L;
   public static final long PWD_EXPIRED_NOTIFICATION = 33554432L;
   public static final long RP_NOTIFICATION = 16L;
   public static final long UA_NOTIFICATION = 32L;
   public static final long CP_NOTIFICATION = 64L;
   public static final long VC_NOTIFICATION = 128L;
   public static final long MAIL_TO_ADMIN_NOTIFICATION = 256L;
   public static final long ACC_EXPIRED_NOTIFICATION = 67108864L;
   public static final long VC_LOGIN_NOTIFICATION = 268435456L;
   public static final long ENROLLMENT_ACKNOWLEDGEMENT_NOTIFICATION = 2147483648L;
   public static final long SELF_UPDATE_NOTIFICATION = 4294967296L;
   public static final long BLOCKED_USER_NOTIFICATION = 8589934592L;
   public static final long MFA_NOTIFICATION = 4398046511104L;
   public static final long SMARTCARD_LOGIN = 17592186044416L;
   public static final long SUCCESS = 512L;
   public static final long FAILURE = 1024L;
   public static final long CHANGE_PASSWORD = 35184372088832L;
   public static final long USER_MUST_CHANGE_PASSWORD = 70368744177664L;
   public static final long MAIL = 2048L;
   public static final long SMS = 4096L;
   public static final long MOBILE = 4194304L;
   public static final long SELF_SERVED = 8192L;
   public static final long AUTOMATIC = 16384L;
   public static final long SECURITY_QA = 32768L;
   public static final long VERIFICATION_CODE = 65536L;
   public static final long GOOGLE_AUTHENTICATOR = 2097152L;
   public static final long RSA_SECURID = 34359738368L;
   public static final long RADIUS_AUTHENTICATOR = 68719476736L;
   public static final long PUSH_AUTHENTICATOR = 274877906944L;
   public static final long FINGER_PRINT_AUTHENTICATOR = 549755813888L;
   public static final long QR_CODE_AUTHENTICATOR = 1099511627776L;
   public static final long TOTP_AUTHENTICATOR = 2199023255552L;
   public static final long SAML_IDP_AUTHENTICATOR = 1125899906842624L;
   public static final long AD_SECURITY_QA = 2251799813685248L;
   public static final long MICROSOFT_AUTHENTICATOR = 576460752303423488L;
   public static final long YUBIKEY_AUTHENTICATOR = 4611686018427387904L;
   public static final long FIDO_AUTHENTICATOR = 4611686018427387804L;
   public static final long MANUAL_LOGIN = 131072L;
   public static final long SSO_LOGIN = 262144L;
   public static final long RP = 524288L;
   public static final long UA = 1048576L;
   public static final long RSA_LOGIN = 1073741824L;
   public static final long VC_LOGIN = 134217728L;
   public static final long DUOWEB_LOGIN = 536870912L;
   public static final long RADIUS_LOGIN = 17179869184L;
   public static final long MOBILE_AUTO_LOGIN = 137438953472L;
   public static final long SAML_SSO_LOGIN = 8796093022208L;
   public static final long WIN_LOG_TFA = 140737488355328L;
   public static final long SAML_IDP_SSO_LOGIN = 281474976710656L;
   public static final long SAML_SP_SSO_LOGIN = 562949953421312L;
   public static final long SECURITY_QA_LOGIN = 4503599627370496L;
   public static final long GOOGLE_AUTH_LOGIN = 9007199254740992L;
   public static final long PUSH_AUTH_LOGIN = 18014398509481984L;
   public static final long FINGER_PRINT_AUTH_LOGIN = 36028797018963968L;
   public static final long QR_CODE_AUTH_LOGIN = 72057594037927936L;
   public static final long TOTP_AUTH_LOGIN = 144115188075855872L;
   public static final long AD_SECURITY_QA_LOGIN = 288230376151711744L;
   public static final long MICROSOFT_AUTHENTICATOR_LOGIN = 1152921504606846976L;
   public static final long MAC_LOGIN_TFA = 2305843009213693952L;
   public static final long YUBIKEY_AUTHENTICATOR_LOGIN = 1L;
   public static final long LINUX_LOGIN_TFA = 2L;
   public static final long OAUTH_SSO_LOGIN = 4L;
   public static final long ANDROID_NOTIFICATION = 8388608L;
   public static final long IOS_NOTIFICATION = 16777216L;
   public static final String PWD_EXPIRY_NOTIFICATION_TYPE = "adssp.reports.audit_report.notification_delivery_report.password_expire_notificaiton";
   public static final String ACC_EXPIRY_NOTIFICATION_TYPE = "adssp.reports.audit_report.notification_delivery_report.account_expire_notificaiton";
   public static final long[] USR_ATTEMPTS_IDS = new long[]{
      131072L, 262144L, 1073741824L, 134217728L, 536870912L, 17179869184L, 137438953472L, 524288L, 1048576L
   };
   public static final String[] USER_ATTEMPTS = new String[]{
      "adssp.reports.audit_report.user_attempts.type_manual_login_text",
      "adssp.reports.audit_report.user_attempts.type_ntlm_login_text",
      "adssp.reports.audit_report.user_attempts.type_rsa_login_text",
      "adssp.reports.audit_report.user_attempts.type_vc_login_text",
      "adssp.reports.audit_report.user_attempts.type_duoweb_login_text",
      "adssp.reports.audit_report.user_attempts.type_radius_login_text",
      "adssp.reports.audit_report.user_attempts.type_mob_auto_login",
      "adssp.reports.audit_report.user_attempts.type_reset_password",
      "adssp.reports.audit_report.user_attempts.type_unlock_account"
   };
   public static final long[] IDENTITY_VERIFICATION_IDS = new long[]{
      32768L, 65536L, 2097152L, 34359738368L, 68719476736L, 274877906944L, 549755813888L, 1099511627776L, 2199023255552L
   };
   public static final String[] IDENTITY_VERIFICATION = new String[]{
      "adssp.reports.common.text_security_que",
      "adssp.reports.common.text_verification_code",
      "adssp.reports.common.text_google_auth",
      "adssp.login.tfa.rsa_heading",
      "adssp.login.tfa.radius_heading",
      "adssp.enrollment.push_notification_auth.heading",
      "adssp.enrollment.finger_print_auth.heading",
      "adssp.enrollment.qr_code_auth.heading",
      "adssp.enrollment.totp_auth.heading"
   };
   public static final long[] MAIL_IDS = new long[]{
      2L, 4L, 33554432L, 8L, 67108864L, 16L, 32L, 64L, 128L, 256L, 268435456L, 2147483648L, 4294967296L, 8589934592L, 4398046511104L
   };
   public static final String[] MAIL_ACTIONS = new String[]{
      "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton",
      "adssp.reports.audit_report.notification_delivery_report.password_expire_notificaiton",
      "adssp.reports.audit_report.notification_delivery_report.password_expired_notificaiton",
      "adssp.reports.audit_report.notification_delivery_report.account_expire_notificaiton",
      "adssp.reports.audit_report.notification_delivery_report.account_expired_notification",
      "adssp.reports.audit_report.notification_delivery_report.reset_password_notificaiton",
      "adssp.reports.audit_report.notification_delivery_report.unlock_account_notificaiton",
      "adssp.reports.audit_report.notification_delivery_report.change_password_notificaiton",
      "adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton",
      "adssp.reports.audit_report.notification_delivery_report.mail_to_admin",
      "adssp.reports.audit_report.notification_delivery_report.vc_login",
      "adssp.reports.audit_report.notification_delivery_report.enrollment_ack_notification",
      "adssp.reports.audit_report.notification_delivery_report.self_update_ack_notification",
      "adssp.reports.audit_report.notification_delivery_report.block_user_notification",
      "adssp.reports.audit_report.notification_delivery_report.mfa_notificaiton"
   };
   public static final long[] PUSH_NOTIFICATION_IDS = new long[]{8388608L, 16777216L};
   public static final String[] PUSH_NOTIFICATION_DEVICES = new String[]{
      "adssp.reports.audit_report.notification.android", "adssp.reports.audit_report.notification.ios"
   };
   public static final long[] STATUS_IDS = new long[]{512L, 1024L};
   public static final String[] STATUS = new String[]{"adssp.common.text.success", "adssp.common.text.failure"};
   public static final long[] DELEGATE_IDS = new long[]{8192L, 16384L};
   public static final String[] DELEGATIONS = new String[]{"adssp.common.text.self", "adssp.common.text.automatic"};
   public static final long[] RPUA_TYPE_IDS = new long[]{8192L, 16384L};
   public static final String[] RPUA_TYPES = new String[]{"adssp.common.text.self", "adssp.common.text.automatic"};
   public static final String[] RP_DB_TEXT = new String[]{"audit.action.reset_pwd", "audit.action.automatic_reset_pwd"};
   public static final String[] UA_DB_TEXT = new String[]{"audit.action.unlocked", "audit.action.automatic_unlock"};
   public static final long[] CHANGE_PWD_TYPE_IDS = new long[]{35184372088832L, 70368744177664L};
   public static final String[] CHANGE_PWD_TYPES = new String[]{"audit.action.change_pwd", "adssp.audit.change_pwd.umcp"};
   public static final long[] NOTIFICATION_IDS = new long[]{2048L, 4096L, 4194304L};
   public static final String[] NOTIFICATIONS = new String[]{
      "adssp.reports.audit_report.notification_delivery_report.mail",
      "adssp.reports.audit_report.notification_delivery_report.sms",
      "adssp.reports.audit_report.notification_delivery_report.push_notification"
   };
   public static final String[] NOTIFICATIONS_CONDITION = new String[]{
      "adssp.reports.audit_report.notification_delivery_report.mail",
      "adssp.reports.audit_report.notification_delivery_report.sms",
      "adssp.reports.audit_report.notification_delivery_report.android.push_notification",
      "adssp.reports.audit_report.notification_delivery_report.ios.push_notification"
   };
   public static JSONObject auditTables = null;
   public static JSONObject sspAudit = null;
   public static JSONObject sspNotificationAudit = null;
   public static JSONObject sspUserAttemptsAudit = null;
   public static JSONObject sspSTEMailAudit = null;
   public static JSONObject sspMFAEnrollmentAudit = null;
   public static JSONObject sspMFAAudit = null;
   public static JSONObject sspAuthenticatorAudit = null;
   public static JSONObject sspBlockedUsersAuit = null;
   public static JSONObject idmfAppAccessAudit = null;
   public static JSONObject sspAppAccessDetails = null;
   public static JSONObject sspAppUserProvisionDetails = null;
   public static final String RPUA_FILTER = "26112";
   public static final String NOTIFY_FILTER = "4413477363710";
   public static final String MISC_FILTER = "1536";
   public static final String CHANGE_PWD_FILTER = "105553116268032";
   public static final String ID_VERIFICATION_FILTER = "4226250014720";
   public static final String USER_ATTEMPTS_FILTER = "26544644687360";
   public static final List RPUA_REPORT_IDS = Arrays.asList("101", "102");
   public static final List UA_REPORT_IDS = Arrays.asList("102");
   public static final List RP_REPORT_IDS = Arrays.asList("101");
   public static final List NOTIFY_REPORT_IDS = Arrays.asList("110");
   public static final List MISC_REPORT_IDS = Arrays.asList("103");
   public static final List CHANGE_PWD_IDS = Arrays.asList("108");
   public static final List ID_VERIFICATION_REPORT_IDS = Arrays.asList("106");
   public static final List USER_ATTEMPTS_IDS = Arrays.asList("111");
   public static final List APPLICATION_ACCESS_IDS = Arrays.asList("113");
   public static final List USER_PROVISIONING_IDS = Arrays.asList("114");
   public static final List MFA_TRUST_REPORT_IDS = Arrays.asList("136", "137");
   public static final int[] NOTIFY_UI_COLUMNS_ID = new int[]{201, 202, 203, 204, 205, 206, 207, 208, 209, 210, 211};
   public static final String[] NOTIFY_UI_COLUMNS = new String[]{
      "NAME",
      "TIME",
      "ACTION_NAME",
      "NOTIFICATION_CATEGORY",
      "NOTIFICATION_TYPE",
      "NOTIFICATION_SENT_TO",
      "DOMAIN_NAME",
      "SENT_COUNT",
      "ERROR_MESSAGE",
      "SCHEDULE_NAME",
      "SHOW_ATTEMPTS"
   };
   public static final String[] NOTIFY_UI_COLUMNS_DISP = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.reports.common.text.audit_sent_on",
      "adssp.reports.audit_rep.column.action_name",
      "adssp.reports.audit_rep.column.category_name",
      "adssp.reports.audit_rep.column.notify_type",
      "adssp.reports.audit_rep.column.notification_sent_to",
      "adssp.common.text.domain_name",
      "adssp.reports.notify_audit_rep.column.count",
      "adssp.common.text.delivery_status",
      "adssp.reports.notify.audit_rep.column.scheduler_report",
      ""
   };
   public static final String[] NOTIFY_UI_SEARCH_COLUMNS = new String[]{NOTIFY_UI_COLUMNS[0]};
   public static final String[] NOTIFY_UI_FILTER_COLUMNS = new String[]{
      NOTIFY_UI_COLUMNS[0], NOTIFY_UI_COLUMNS[2], NOTIFY_UI_COLUMNS[3], NOTIFY_UI_COLUMNS[4], NOTIFY_UI_COLUMNS[8], NOTIFY_UI_COLUMNS[9]
   };
   public static final int[] NOTIFY_UI_FILTER_COLUMNS_TYPES = new int[]{1, 3, 10, 10, 10, 1, 1, 0, 7, 1, 1};
   public static final boolean[] NOTIFY_UI_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true, true, true, true, true, true};
   public static final boolean[] NOTIFY_UI_SORT_COLUMNS = new boolean[]{true, true, true, true, true, false, true, true, false, true, true};
   public static final int[] RP_UI_COLUMNS_ID = new int[]{301, 302, 303, 304, 305, 306, 307, 308};
   public static final String[] RP_UI_COLUMNS = new String[]{"NAME", "TIME", "HOST_WITH_IP", "DOMAIN_NAME", "NO_OF_ATTEMPT", "TYPE", "ERROR_MESSAGE"};
   public static final String[] RP_UI_COLUMNS_DISP = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.reports.common.text.time",
      "adssp.reports.common.text.audit_from_adress",
      "adssp.common.text.domain_name",
      "adssp.reports.audit_report.total_attempt",
      "adssp.common.text.type",
      "adssp.reports.common.text.status",
      ""
   };
   public static final String[] RP_UI_SEARCH_COLUMNS = new String[]{RP_UI_COLUMNS[0], RP_UI_COLUMNS[2]};
   public static final String[] RP_UI_FILTER_COLUMNS = new String[]{RP_UI_COLUMNS[5], RP_UI_COLUMNS[6]};
   public static final int[] RP_UI_FILTER_COLUMNS_TYPES = new int[]{1, 3, 1, 1, 0, 10, 7, 1};
   public static final boolean[] RP_UI_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true, true, true};
   public static final boolean[] RP_UI_SORT_COLUMNS = new boolean[]{true, true, true, true, true, true, false, true};
   public static final int[] UA_UI_COLUMNS_ID = new int[]{401, 402, 403, 404, 405, 406, 407, 408};
   public static final String[] UA_UI_COLUMNS = new String[]{"NAME", "TIME", "HOST_WITH_IP", "DOMAIN_NAME", "NO_OF_ATTEMPT", "TYPE", "ERROR_MESSAGE"};
   public static final String[] UA_UI_COLUMNS_DISP = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.reports.common.text.time",
      "adssp.reports.common.text.audit_from_adress",
      "adssp.common.text.domain_name",
      "adssp.reports.audit_report.total_attempt",
      "adssp.common.text.type",
      "adssp.reports.common.text.status",
      ""
   };
   public static final String[] UA_UI_SEARCH_COLUMNS = new String[]{UA_UI_COLUMNS[0], UA_UI_COLUMNS[2]};
   public static final String[] UA_UI_FILTER_COLUMNS = new String[]{UA_UI_COLUMNS[5], UA_UI_COLUMNS[6]};
   public static final int[] UA_UI_FILTER_COLUMNS_TYPES = new int[]{1, 3, 1, 1, 0, 10, 7, 1};
   public static final boolean[] UA_UI_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true, true, true};
   public static final boolean[] UA_UI_SORT_COLUMNS = new boolean[]{true, true, true, true, true, true, false, true};
   public static final int[] MISC_UI_COLUMNS_ID = new int[]{501, 502, 503, 504, 505, 506, 507};
   public static final String[] MISC_UI_COLUMNS = new String[]{"NAME", "TIME", "HOST_WITH_IP", "DOMAIN_NAME", "NO_OF_ATTEMPT", "ERROR_MESSAGE"};
   public static final String[] MISC_UI_COLUMNS_DISP = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.reports.common.text.time",
      "adssp.reports.common.text.audit_from_adress",
      "adssp.common.text.domain_name",
      "adssp.reports.audit_report.total_attempt",
      "adssp.reports.common.text.status",
      ""
   };
   public static final String[] MISC_UI_SEARCH_COLUMNS = new String[]{MISC_UI_COLUMNS[0], MISC_UI_COLUMNS[2]};
   public static final String[] MISC_UI_FILTER_COLUMNS = new String[]{MISC_UI_COLUMNS[5]};
   public static final int[] MISC_UI_FILTER_COLUMNS_TYPES = new int[]{1, 3, 1, 1, 0, 7, 1};
   public static final boolean[] MISC_UI_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true, true};
   public static final boolean[] MISC_UI_SORT_COLUMNS = new boolean[]{true, true, true, true, true, false, true};
   public static final int[] ID_VERIFICATION_UI_COLUMNS_ID = new int[]{601, 602, 603, 604, 605, 606, 607};
   public static final String[] ID_VERIFICATION_UI_COLUMNS = new String[]{"NAME", "TIME", "HOST_WITH_IP", "DOMAIN_NAME", "TYPE", "NO_OF_ATTEMPT"};
   public static final String[] ID_VERIFICATION_UI_COLUMNS_DISP = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.reports.common.text.time",
      "adssp.reports.common.text.audit_from_adress",
      "adssp.common.text.domain_name",
      "adssp.common.text.identity_type",
      "adssp.reports.audit_report.total_attempt",
      ""
   };
   public static final String[] ID_VERIFICATION_UI_SEARCH_COLUMNS = new String[]{ID_VERIFICATION_UI_COLUMNS[0], ID_VERIFICATION_UI_COLUMNS[2]};
   public static final String[] ID_VERIFICATION_UI_FILTER_COLUMNS = new String[]{ID_VERIFICATION_UI_COLUMNS[4]};
   public static final int[] ID_VERIFICATION_UI_FILTER_COLUMNS_TYPES = new int[]{1, 3, 1, 1, 10, 0, 1};
   public static final boolean[] ID_VERIFICATION_UI_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true, true};
   public static final boolean[] ID_VERIFICATION_UI_SORT_COLUMNS = new boolean[]{true, true, true, true, true, true, true};
   public static final int[] CP_UI_COLUMNS_ID = new int[]{701, 702, 703, 704, 705, 706, 707, 708};
   public static final String[] CP_UI_COLUMNS = new String[]{"NAME", "TIME", "HOST_WITH_IP", "DOMAIN_NAME", "NO_OF_ATTEMPT", "TYPE", "ERROR_MESSAGE"};
   public static final String[] CP_UI_COLUMNS_DISP = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.reports.common.text.time",
      "adssp.reports.common.text.audit_from_adress",
      "adssp.common.text.domain_name",
      "adssp.reports.audit_report.total_attempt",
      "adssp.common.text.type",
      "adssp.reports.common.text.status",
      ""
   };
   public static final String[] CP_UI_SEARCH_COLUMNS = new String[]{CP_UI_COLUMNS[0], CP_UI_COLUMNS[2]};
   public static final String[] CP_UI_FILTER_COLUMNS = new String[]{CP_UI_COLUMNS[5], CP_UI_COLUMNS[6]};
   public static final int[] CP_UI_FILTER_COLUMNS_TYPES = new int[]{1, 3, 1, 1, 0, 10, 7, 1};
   public static final boolean[] CP_UI_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true, true, true};
   public static final boolean[] CP_UI_SORT_COLUMNS = new boolean[]{true, true, true, true, true, true, false, true};
   public static final String[] AUDIT_QUERY_COLUMNS = new String[]{
      "LOGIN_ID", "USER_ID", "NAME", "DOMAIN_NAME", "ERROR_MESSAGE", "HOST", "IP", "TYPE", "STATUS", "TIME", "NO_OF_ATTEMPT"
   };
   public static final String[] NOTIFY_AUDIT_QUERY_COLUMNS = new String[]{
      "DOMAIN_NAME",
      "STATUS",
      "ERROR_MESSAGE",
      "TIME",
      "SENT_COUNT",
      "ACTION_NAME",
      "NOTIFICATION_CATEGORY",
      "NAME",
      "NOTIFICATION_TYPE",
      "NOTIFICATION_SENT_TO",
      "SCHEDULE_NAME"
   };
   public static final String[] USER_ATTEMPTS_QUERY_COLUMNS = new String[]{
      "LOGIN_NAME", "DOMAIN_NAME", "HOST", "IP", "TIME", "TYPE", "STATUS", "ERROR_MESSAGE", "NO_OF_ATTEMPT"
   };
   public static final String IDENTITY_VERIFICATION_FAILURES_TYPES = "'audit.action.security_ques','audit.action.verification_code','audit.action.authenticator_code','audit.action.ms_authenticator_code','audit.action.rsa_authentication','audit.action.radius_authentication','audit.action.mobile_app_auth.push','audit.action.mobile_app_auth.finger_print','audit.action.mobile_app_auth.qr_code','audit.action.mobile_app_auth.totp','audit.action.saml_idp_authentication','audit.action.ad_security_ques','audit.action.yk_authenticator_code','audit.action.zoho_one_authenticator_code','audit.action.backup_verification_code','audit.action.custom_totp_authenticator_code','audit.action.azure_nps_mfa', 'audit.action.fido_auth'";
   public static final String[] MFA_USAGE_AUTH_DETAILS_COLUMNS = new String[]{
      "AUTHENTICATOR_ID", "AUTHENTICATOR_CONFIG_NAME", "TIME", "ACCESS_MODE_DISPLAY_NAME", "ACCESS_IP", "ACCESS_HOST_NAME", "STATUS_TYPE", "STATUS_MESSAGE"
   };
   public static final int[] APPLICATION_ACCESS_UI_COLUMNS_ID = new int[]{801, 802, 803, 804, 805, 806, 807, 808, 809, 810, 811};
   public static final String[] APPLICATION_ACCESS_UI_COLUMNS = new String[]{
      "NAME",
      "TIME",
      "HOST_WITH_IP",
      "DOMAIN_NAME",
      "POLICY_NAME",
      "APPLICATION_NAME",
      "MODULE",
      "IS_IDP_INITIATED",
      "NO_OF_ATTEMPT",
      "ERROR_MESSAGE",
      "SHOW_ATTEMPTS"
   };
   public static final String[] APPLICATION_ACCESS_UI_COLUMNS_DISP = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.reports.audit_report.column.accessedTime",
      "adssp.reports.audit_report.column.accessedFrom",
      "adssp.common.text.domain_name",
      "adssp.common.text.policy_name",
      "adssp.reports.audit_report.application_name",
      "adssp.reports.audit_report.module",
      "adssp.reports.audit_report.initiatedFlow",
      "adssp.reports.audit_report.total_attempt",
      "adssp.reports.common.text.status",
      ""
   };
   public static final String[] APPLICATION_ACCESS_UI_SEARCH_COLUMNS = new String[]{
      APPLICATION_ACCESS_UI_COLUMNS[0], APPLICATION_ACCESS_UI_COLUMNS[2], APPLICATION_ACCESS_UI_COLUMNS[4], APPLICATION_ACCESS_UI_COLUMNS[5]
   };
   public static final String[] APPLICATION_ACCESS_UI_FILTER_COLUMNS = new String[]{
      APPLICATION_ACCESS_UI_COLUMNS[0],
      APPLICATION_ACCESS_UI_COLUMNS[4],
      APPLICATION_ACCESS_UI_COLUMNS[5],
      APPLICATION_ACCESS_UI_COLUMNS[6],
      APPLICATION_ACCESS_UI_COLUMNS[7],
      APPLICATION_ACCESS_UI_COLUMNS[9]
   };
   public static final int[] APPLICATION_ACCESS_UI_FILTER_COLUMNS_TYPES = new int[]{1, 3, 1, 1, 1, 1, 10, 10, 0, 7, 1};
   public static final boolean[] APPLICATION_ACCESS_UI_VISIBLE_COLUMNS = new boolean[]{true, true, true, false, true, true, true, true, true, true, true};
   public static final boolean[] APPLICATION_ACCESS_UI_SORT_COLUMNS = new boolean[]{true, true, true, false, true, true, true, false, true, false, true};
   public static final boolean[] APPLICATION_ACCESS_UI_EXPORT_COLUMNS = new boolean[]{true, true, true, false, true, true, true, true, false, true, false};
   public static final int[] USER_PROVISIONING_UI_COLUMNS_ID = new int[]{901, 902, 903, 904, 905, 906, 907, 908, 909, 910};
   public static final String[] USER_PROVISIONING_UI_COLUMNS = new String[]{
      "NAME",
      "TIME",
      "HOST_WITH_IP",
      "DOMAIN_NAME",
      "POLICY_NAME",
      "APPLICATION_NAME",
      "PROVISION_OPERATION",
      "NO_OF_ATTEMPT",
      "ERROR_MESSAGE",
      "SHOW_ATTEMPTS"
   };
   public static final String[] USER_PROVISIONING_UI_COLUMNS_DISP = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.reports.common.text.time",
      "adssp.reports.common.text.audit_from_adress",
      "adssp.common.text.domain_name",
      "adssp.common.text.policy_name",
      "adssp.reports.audit_report.application_name",
      "adssp.reports.audit_report.provision_operation",
      "adssp.reports.audit_report.total_attempt",
      "adssp.reports.common.text.status",
      ""
   };
   public static final String[] USER_PROVISIONING_UI_SEARCH_COLUMNS = new String[]{
      USER_PROVISIONING_UI_COLUMNS[0], USER_PROVISIONING_UI_COLUMNS[2], USER_PROVISIONING_UI_COLUMNS[4], USER_PROVISIONING_UI_COLUMNS[5]
   };
   public static final String[] USER_PROVISIONING_UI_FILTER_COLUMNS = new String[]{
      USER_PROVISIONING_UI_COLUMNS[0], USER_PROVISIONING_UI_COLUMNS[4], USER_PROVISIONING_UI_COLUMNS[5], USER_PROVISIONING_UI_COLUMNS[8]
   };
   public static final int[] USER_PROVISIONING_UI_FILTER_COLUMNS_TYPES = new int[]{1, 3, 1, 1, 1, 1, 10, 0, 7, 1};
   public static final boolean[] USER_PROVISIONING_UI_VISIBLE_COLUMNS = new boolean[]{true, true, true, false, true, true, false, true, true, true};
   public static final boolean[] USER_PROVISIONING_UI_SORT_COLUMNS = new boolean[]{true, true, true, false, true, true, false, true, false, true};
   public static final boolean[] USER_PROVISIONING_UI_EXPORT_COLUMNS = new boolean[]{true, true, true, false, true, true, false, false, true, false};
   public static final String[] APPLICATION_ACCESS_QUERY_COLUMNS = new String[]{
      "NAME", "DOMAIN_NAME", "HOST", "IP", "TIME", "POLICY_NAME", "APPLICATION_NAME", "MODULE", "IS_IDP_INITIATED", "STATUS", "ERROR_MESSAGE", "NO_OF_ATTEMPT"
   };
   public static final String[] USER_PROVISIONING_QUERY_COLUMNS = new String[]{
      "NAME", "DOMAIN_NAME", "HOST", "IP", "TIME", "POLICY_NAME", "APPLICATION_NAME", "PROVISION_OPERATION", "STATUS", "ERROR_MESSAGE", "NO_OF_ATTEMPT"
   };
   public static final String SSP_AUDIT = "SSPAudit";
   public static final ArrayList<Integer> AUTH_DETAILS_AVAILABLE_REPORTS = new ArrayList<>(Arrays.asList(131, 132, 133));
   private static final Logger LOGGER = Logger.getLogger(AuditMgmtUtil.class.getName());

   public String getDefAuditFilter(String reportId) {
      return USER_ATTEMPTS_IDS.contains(reportId)
         ? "26544644687360"
         : (
            NOTIFY_REPORT_IDS.contains(reportId)
               ? "4413477363710"
               : (
                  RPUA_REPORT_IDS.contains(reportId)
                     ? "26112"
                     : (ID_VERIFICATION_REPORT_IDS.contains(reportId) ? "4226250014720" : (CHANGE_PWD_IDS.contains(reportId) ? "105553116268032" : "1536"))
               )
         );
   }

   public static AuditMgmtUtil getInstance() {
      if (handle == null) {
         synchronized (AuditMgmtUtil.class) {
            if (handle == null) {
               handle = new AuditMgmtUtil();
            }
         }
      }

      return handle;
   }

   private AuditMgmtUtil() {
      try {
         if (auditTables != null) {
            return;
         }

         final JSONObject TIME = new JSONObject("{'type':BIGINT, \t'desc':'Time at which created',\t\t\t'default':0}");
         final JSONObject HOST = new JSONObject("{'type':NCHAR,\t'desc':'Machine Name', \t      \t\t\t'length':255,\t\t'default':NULL}");
         final JSONObject IP = new JSONObject("{'type':NCHAR,\t'desc':'IP', \t\t       \t\t\t'length':100,\t\t'default':NULL}");
         final JSONObject TYPE = new JSONObject("{'type':NCHAR,\t'desc':'Type of the Action',       \t\t'length':100,\t\t'default':NULL}");
         final JSONObject ACCESS_MODE = new JSONObject("{'type':NCHAR,\t'desc':'Access Mode',   \t       \t\t'length':20 }");
         final JSONObject NAME = new JSONObject("{'type':NCHAR,\t'desc':'Name of the user',       \t\t'length':50,\t\t'default':NULL}");
         final JSONObject DOMAIN_NAME = new JSONObject("{'type':NCHAR,\t'desc':'Domain Name', \t      \t\t\t'length':250,\t\t'default':NULL}");
         final JSONObject ERROR_MESSAGE = new JSONObject("{'type':NCHAR,\t'desc':'Message at the failure',   \t\t'length':2000}");
         final JSONObject SCHEDULE_NAME = new JSONObject("{'type':NCHAR,\t'desc':'Name of the scheduler/report',   \t\t'length':255 }");
         final JSONObject UNIQUE_GENERATION_ID = new JSONObject(
            "{'type':NCHAR,\t'desc':'A unique id for each report generation.',   \t\t'length':255,   'default':0,    'nullable':false}"
         );
         final JSONObject DELIVERED_TIME = new JSONObject("{'type':BIGINT,\t'desc':'At what time mail deliverd',\t\t'default':0,\t\t'nullable':false}");
         final JSONObject LOGIN_ID = new JSONObject("{'type':BIGINT,\t'desc':'Login ID of User', \t\t\t'default':0,\t\t'nullable':false}");
         final JSONObject USER_ID = new JSONObject("{'type':BIGINT,\t'desc':'Target User', \t       \t\t\t'default':0,\t\t'nullable':false}");
         final JSONObject LOGIN_NAME = new JSONObject("{'type':NCHAR,\t'desc':'Login Name used to login', \t\t'length':255,\t\t'nullable':false}");
         final JSONObject NOTIFICATION_TYPE = new JSONObject("{'type':NCHAR,\t'desc':'Type of the notification', \t\t'length':200, \t\t'nullable':false}");
         final JSONObject ACTION_NAME = new JSONObject("{'type':NCHAR,\t'desc':'For which action mail has been sent',\t'length':200, \t\t'nullable':false}");
         final JSONObject STATUS = new JSONObject(
            "{'type':INTEGER,\t'desc':'Status of the Action - Boolean values 0 : failure, 1 : Success','nullable':false,'default':0}"
         );
         final JSONObject POLICY_NAME = new JSONObject("{'type':NCHAR,\t'desc':'Policy name of user',\t'length':250}");
         final JSONObject CA_RULE_NAME = new JSONObject("{'type':NCHAR,\t'desc':'Conditional Access Rule if Applied',\t'length':250}");
         final JSONObject OBJECT_GUID = new JSONObject("{'type':NCHAR,        'desc':'GUID of user',  'length':200,           'nullable':true}");
         final JSONObject TIME_STE = new JSONObject(
            "{'type':BIGINT,       'desc':'Time at which created',                 'default':-1,      'nullable':false}"
         );
         final JSONObject DELIVERED_TIME_STE = new JSONObject(
            "{'type':BIGINT,       'desc':'Time at which delivered',                       'default':-1,   'nullable':false}"
         );
         final JSONObject NAME_STE = new JSONObject(
            "{'type':NCHAR,        'desc':'Name of the user',                      'length':255,           'default':'--', 'nullable':false }"
         );
         final JSONObject NOTIFICATION_TYPE_STE = new JSONObject(
            "{'type':NCHAR,        'desc':'Notification Type',                     'length':255,           'default':'adssp.reports.audit_report.notification_delivery_report.mail', 'nullable':true}"
         );
         final JSONObject ACTION_NAME_STE = new JSONObject(
            "{'type':NCHAR,        'desc':'For which action mail has been sent',   'length':255, 'default':'adssp.reports.audit_report.notification_delivery_report.password_expire_notificaiton',                 'nullable':true}"
         );
         final JSONObject NOTIFICATION_CATEGORY = new JSONObject(
            "{'type':NCHAR,        'desc':'For which action mail has been sent',   'length':255, 'default':'adssp.reports.audit_report.notification_delivery_report.category.enduser',                 'nullable':true}"
         );
         final JSONObject NOTIFICATION_SENT_TO = new JSONObject(
            "{'type':SCHAR,\t'desc':'To store which mailIds or mobileNumbers or devices got notified based on their notification type. Currently mailIds only supported.', \t'length':-1}"
         );
         final JSONObject AUDIT_ID = new JSONObject("{'type':BIGINT, desc':'Audit Id performed MFA action', 'nullable':false}");
         final JSONObject AUDIT_TYPE_ID = new JSONObject(
            "{'type':INTEGER, desc':'Id for [Identity Verification, Enroll, Dis_enroll, BackupCode Generation, BackupCode Verification] '}"
         );
         final JSONObject MODULE_ID = new JSONObject("{'type':INTEGER, desc':'Id for mfa module types (e.g)(RP/UA/Login) '}");
         final JSONObject ENROLLED_BY = new JSONObject(
            "{'type':NCHAR,\t'desc':'login Name of the user who did enrollment/disenrollment action', \t'nullable':false}"
         );
         final JSONObject ENROLLED_BY_DOMAIN_NAME = new JSONObject("{'type':NCHAR,\t'desc':'Name of the domain for enrolled by users',     'length':250}");
         final JSONObject ACCESS_MODE_ID = new JSONObject("{'type':INTEGER,\t'desc':'ID of the MFAAccessMode.', \t'nullable':false}");
         final JSONObject USER_AGENT = new JSONObject("{'type':NCHAR,\t'desc':'browser user agent name',\t'length':1000, \t'nullable':false}");
         final JSONObject MFA_AUDIT_TIME = new JSONObject("{'type':BIGINT, \t'desc':'Time at which audited',\t\t\t'default':0}");
         final JSONObject MFA_AUDIT_HOST = new JSONObject("{'type':NCHAR,\t'desc':'MFA attempted from host name ', \t 'length':255 }");
         final JSONObject MFA_AUDIT_IP = new JSONObject("{'type':NCHAR,\t'desc':'IP', \t\t       \t\t\t'length':250,\t\t'default':NULL}");
         final JSONObject MFA_STATUS_MESSAGE = new JSONObject("{'type':NCHAR,\t'desc':'audit status message.', 'length':2000}");
         final JSONObject AUTHENTICATOR_ID = new JSONObject("{'type':BIGINT, desc':'Authenticator ID for the performed MFA action', 'nullable':false}");
         final JSONObject AUTHENTICATOR_CONFIG_NAME = new JSONObject("{'type':NCHAR, desc':'Name of the authenticator ', 'length':250, 'nullable':false}");
         final JSONObject BLOCKED_TIME = new JSONObject(
            "{'type': BIGINT,      'desc':'It indicates the time in milliseconds in which the user is blocked',     'nullable':false}"
         );
         final JSONObject UNBLOCK_TIME = new JSONObject(
            "{'type': BIGINT,      'desc':'It indicates the time in milliseconds in which the user is unblocked',       'nullable':false}"
         );
         final JSONObject BAD_ATTEMPTS_COUNT = new JSONObject(
            "{'type': TINYINT,      'desc':'Number of bad attempts made by user in-order to get the account locked',     'nullable':false}"
         );
         final JSONObject ATTEMPTS_RESET_TIME = new JSONObject(
            "{'type':BIGINT,\t'desc':'Indicates the failure attempts count reset time',  'nullable':false,  'default':0}"
         );
         final JSONObject UNBLOCKED_BY = new JSONObject(
            "{'type':NCHAR,\t'desc':'The technician who unblocked the user (if the value is null, then user is automatically unblocked after blocked time)', 'length':500,\t'nullable': true}"
         );
         final JSONObject BLOCKED_USER_POLICY_NAME = new JSONObject("{'type':NCHAR,\t'desc':'The policy based on which the user is blocked',     'length':250}");
         final JSONObject ACCESS_ID = new JSONObject("{'type':BIGINT,  'desc':'Unique key of the table.',  'nullable':false, 'unique':true}");
         final JSONObject APP_CONFIG_ID = new JSONObject(
            "{'type':BIGINT,  'desc':'Foriegn key which maps to app in IDMFAppConfig table.',     'nullable':false}"
         );
         final JSONObject MODULE = new JSONObject("{'type':NCHAR,  'desc':'SSO Module whether using SAML or OAuth/OpenId Connect.',    'length':255}");
         final JSONObject ACCESS_STATUS = new JSONObject("{'type':BOOLEAN, 'desc':'Whether the application access was successful or failure'}");
         final JSONObject REMARKS = new JSONObject("{'type':NCHAR, 'desc':'Whether the application access was successful or failure',  'length':2000}");
         final JSONObject CLIENT_DETAILS = new JSONObject("{'type':BLOB,   'desc':'Client details like ip, os, browser_agent.'}");
         final JSONObject IS_IDP_INITIATED = new JSONObject("{'type':BOOLEAN,  'desc':'Whether SP or IDP initiated flow was used to access the app.'}");
         final JSONObject USER_NAME = new JSONObject("{'type':NCHAR,  'desc':'Login Name used to login',      'length':250}");
         final JSONObject TIME_STAMP = new JSONObject("{'type':BIGINT,  'desc':'Time at which created'}");
         final JSONObject POLICY_ID = new JSONObject("{'type':BIGINT,   'desc':'Policy ID of User',         'nullable':false,  'unique':false}");
         final JSONObject APPLICATION_NAME = new JSONObject("{'type':NCHAR,    'desc':'Application Name',                  'length':250}");
         final JSONObject IS_SUCCESS = new JSONObject("{'type':BOOLEAN,  'desc':'User provisioning status.', 'nullable':true, 'default':false}");
         final JSONObject STATUS_MESSAGE = new JSONObject("{'type':NCHAR, 'desc':'User provisioning status Message',  'length':250}");
         final JSONObject PROVISION_OPERATION = new JSONObject("{'type':BIGINT,  'desc':'Provisioning operation bit. CREATE Operation - 1', 'unique':false}");
         sspAudit = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("LOGIN_ID", LOGIN_ID);
                     this.put("USER_ID", USER_ID);
                     this.put("HOST", HOST);
                     this.put("IP", IP);
                     this.put("TIME", TIME);
                     this.put("TYPE", TYPE);
                     this.put("STATUS", STATUS);
                     this.put("ERROR_MESSAGE", ERROR_MESSAGE);
                     this.put("ACCESS_MODE", ACCESS_MODE);
                  }
               });
               this.put("INDEX", new String[]{"HOST", "IP"});
               this.put("PK", new String("AUDIT_ID"));
            }
         };
         sspNotificationAudit = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("NAME", NAME);
                     this.put("DOMAIN_NAME", DOMAIN_NAME);
                     this.put("NOTIFICATION_TYPE", NOTIFICATION_TYPE);
                     this.put("NOTIFICATION_SENT_TO", NOTIFICATION_SENT_TO);
                     this.put("ACTION_NAME", ACTION_NAME);
                     this.put("NOTIFICATION_CATEGORY", NOTIFICATION_CATEGORY);
                     this.put("TIME", TIME);
                     this.put("DELIVERED_TIME", DELIVERED_TIME);
                     this.put("ERROR_MESSAGE", ERROR_MESSAGE);
                     this.put("SCHEDULE_NAME", SCHEDULE_NAME);
                  }
               });
               this.put("INDEX", new String[]{"NAME", "DOMAIN_NAME", "NOTIFICATION_TYPE", "ACTION_NAME"});
               this.put("PK", new String("AUDIT_ID"));
            }
         };
         sspUserAttemptsAudit = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("LOGIN_NAME", LOGIN_NAME);
                     this.put("DOMAIN_NAME", DOMAIN_NAME);
                     this.put("HOST", HOST);
                     this.put("IP", IP);
                     this.put("TIME", TIME);
                     this.put("TYPE", TYPE);
                     this.put("STATUS", STATUS);
                     this.put("ERROR_MESSAGE", ERROR_MESSAGE);
                     this.put("ACCESS_MODE", ACCESS_MODE);
                     this.put("POLICY_NAME", POLICY_NAME);
                     this.put("CA_RULE_NAME", CA_RULE_NAME);
                  }
               });
               this.put("INDEX", new String[]{"LOGIN_NAME", "TYPE"});
               this.put("PK", new String("AUDIT_ID"));
            }
         };
         sspMFAEnrollmentAudit = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("NAME", NAME);
                     this.put("DOMAIN_NAME", DOMAIN_NAME);
                     this.put("POLICY_NAME", POLICY_NAME);
                     this.put("ENROLLED_BY", ENROLLED_BY);
                     this.put("ENROLLED_BY_DOMAIN_NAME", ENROLLED_BY_DOMAIN_NAME);
                     this.put("AUDIT_TYPE_ID", AUDIT_TYPE_ID);
                     this.put("MODULE_ID", MODULE_ID);
                     this.put("AUTHENTICATOR_ID", AUTHENTICATOR_ID);
                     this.put("AUTHENTICATOR_CONFIG_NAME", AUTHENTICATOR_CONFIG_NAME);
                     this.put("ACCESS_MODE_ID", ACCESS_MODE_ID);
                     this.put("TIME", MFA_AUDIT_TIME);
                     this.put("ACCESS_IP", MFA_AUDIT_IP);
                     this.put("ACCESS_HOST_NAME", MFA_AUDIT_HOST);
                     this.put("USER_AGENT", USER_AGENT);
                     this.put("SCHEDULE_NAME", SCHEDULE_NAME);
                     this.put("STATUS_TYPE", STATUS);
                     this.put("STATUS_MESSAGE", MFA_STATUS_MESSAGE);
                  }
               });
               this.put("INDEX", new String[]{"NAME", "DOMAIN_NAME"});
               this.put("PK", new String("AUDIT_ID"));
            }
         };
         sspMFAAudit = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("NAME", NAME);
                     this.put("DOMAIN_NAME", DOMAIN_NAME);
                     this.put("POLICY_NAME", POLICY_NAME);
                     this.put("AUDIT_TYPE_ID", AUDIT_TYPE_ID);
                     this.put("ENDPOINT_MODULE_ID", MODULE_ID);
                     this.put("ACCESS_MODE_ID", ACCESS_MODE_ID);
                     this.put("TIME", MFA_AUDIT_TIME);
                     this.put("ACCESS_IP", MFA_AUDIT_IP);
                     this.put("ACCESS_HOST_NAME", MFA_AUDIT_HOST);
                     this.put("USER_AGENT", USER_AGENT);
                     this.put("STATUS_TYPE", STATUS);
                     this.put("STATUS_MESSAGE", MFA_STATUS_MESSAGE);
                  }
               });
               this.put("INDEX", new String[]{"NAME", "DOMAIN_NAME"});
               this.put("PK", new String("AUDIT_ID"));
            }
         };
         sspAuthenticatorAudit = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("AUDIT_ID", AUDIT_ID);
                     this.put("AUTHENTICATOR_ID", AUTHENTICATOR_ID);
                     this.put("AUTHENTICATOR_CONFIG_NAME", AUTHENTICATOR_CONFIG_NAME);
                     this.put("TIME", TIME);
                     this.put("ACCESS_MODE_ID", ACCESS_MODE_ID);
                     this.put("ACCESS_IP", MFA_AUDIT_IP);
                     this.put("ACCESS_HOST_NAME", MFA_AUDIT_HOST);
                     this.put("USER_AGENT", USER_AGENT);
                     this.put("STATUS_TYPE", STATUS);
                     this.put("STATUS_MESSAGE", MFA_STATUS_MESSAGE);
                  }
               });
               this.put("INDEX", new String[]{"AUDIT_ID", "AUTHENTICATOR_CONFIG_NAME"});
               this.put("FK", new String[][]{{"SSPMFAAudit", "AUDIT_ID", "AUDIT_ID"}});
               this.put("PK", new String("AUTH_AUDIT_ID"));
            }
         };
         sspSTEMailAudit = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("USER_UNIQUE_ID", USER_ID);
                     this.put("OBJECT_GUID", OBJECT_GUID);
                     this.put("NAME", NAME_STE);
                     this.put("DOMAIN_NAME", DOMAIN_NAME);
                     this.put("NOTIFICATION_TYPE", NOTIFICATION_TYPE_STE);
                     this.put("NOTIFICATION_SENT_TO", NOTIFICATION_SENT_TO);
                     this.put("NOTIFICATION_CATEGORY", NOTIFICATION_CATEGORY);
                     this.put("ACTION_NAME", ACTION_NAME_STE);
                     this.put("TIME", TIME_STE);
                     this.put("DELIVERED_TIME", DELIVERED_TIME_STE);
                     this.put("STATUS", STATUS);
                     this.put("ERROR_MESSAGE", ERROR_MESSAGE);
                     this.put("UNIQUE_GENERATION_ID", UNIQUE_GENERATION_ID);
                     this.put("SCHEDULE_NAME", SCHEDULE_NAME);
                  }
               });
               this.put("INDEX", new String[0]);
               this.put("FK", new String[][]{{"SSPSTEDeliveryStatus", "USER_UNIQUE_ID", "USER_UNIQUE_ID"}});
               this.put("PK", new String("AUDIT_ID"));
            }
         };
         sspBlockedUsersAuit = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.NAME.getName(), LOGIN_NAME);
                     this.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.POLICY_NAME.getName(), BLOCKED_USER_POLICY_NAME);
                     this.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.DOMAIN_NAME.getName(), DOMAIN_NAME);
                     this.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BLOCKED_TIME.getName(), BLOCKED_TIME);
                     this.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCK_TIME.getName(), UNBLOCK_TIME);
                     this.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.BAD_ATTEMPTS_COUNT.getName(), BAD_ATTEMPTS_COUNT);
                     this.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.UNBLOCKED_BY.getName(), UNBLOCKED_BY);
                     this.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.ATTEMPTS_RESET_TIME.getName(), ATTEMPTS_RESET_TIME);
                  }
               });
               this.put("INDEX", new String[]{"LOGIN_NAME", "DOMAIN_NAME", "BLOCKED_TIME"});
               this.put("PK", "AUDIT_ID");
            }
         };
         idmfAppAccessAudit = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("APP_CONFIG_ID", APP_CONFIG_ID);
                     this.put("APPLICATION_NAME", APPLICATION_NAME);
                     this.put("USER_ID", USER_ID);
                     this.put("USER_NAME", USER_NAME);
                     this.put("MODULE", MODULE);
                     this.put("TIMESTAMP", TIME_STAMP);
                     this.put("ACCESS_STATUS", ACCESS_STATUS);
                     this.put("REMARKS", REMARKS);
                     this.put("CLIENT_DETAILS", CLIENT_DETAILS);
                     this.put("IS_IDP_INITIATED", IS_IDP_INITIATED);
                     this.put("HOST", HOST);
                     this.put("IP", IP);
                  }
               });
               this.put("INDEX", new String[0]);
               this.put("PK", "ACCESS_ID");
            }
         };
         sspAppAccessDetails = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("ACCESS_ID", ACCESS_ID);
                     this.put("DOMAIN_NAME", DOMAIN_NAME);
                     this.put("POLICY_ID", POLICY_ID);
                     this.put("POLICY_NAME", POLICY_NAME);
                     this.put("TIMESTAMP", TIME_STAMP);
                  }
               });
               this.put("INDEX", new String[0]);
               this.put("FK", new String[][]{{"IDMFAppAccessAudit", "ACCESS_ID", "ACCESS_ID"}});
               this.put("PK", "UNIQUE_ID");
            }
         };
         sspAppUserProvisionDetails = new JSONObject() {
            {
               this.put("COLUMNS", new JSONObject() {
                  {
                     this.put("APP_CONFIG_ID", APP_CONFIG_ID);
                     this.put("APPLICATION_NAME", APPLICATION_NAME);
                     this.put("DOMAIN_NAME", DOMAIN_NAME);
                     this.put("POLICY_ID", POLICY_ID);
                     this.put("POLICY_NAME", POLICY_NAME);
                     this.put("LOGIN_ID", LOGIN_ID);
                     this.put("LOGIN_NAME", LOGIN_NAME);
                     this.put("IS_SUCCESS", IS_SUCCESS);
                     this.put("STATUS", STATUS_MESSAGE);
                     this.put("TIMESTAMP", TIME_STAMP);
                     this.put("PROVISION_OPERATION", PROVISION_OPERATION);
                     this.put("ACCESS_MODE", ACCESS_MODE);
                     this.put("IP", IP);
                     this.put("HOST", HOST);
                  }
               });
               this.put("INDEX", new String[0]);
               this.put("PK", "UNIQUE_ID");
            }
         };
         auditTables = new JSONObject() {
            {
               this.put("SSPAUDIT", AuditMgmtUtil.sspAudit);
               this.put("SSPNOTIFICATIONAUDIT", AuditMgmtUtil.sspNotificationAudit);
               this.put("SSPUSERATTEMPTSAUDIT", AuditMgmtUtil.sspUserAttemptsAudit);
               this.put("SSPSTEMAILAUDIT", AuditMgmtUtil.sspSTEMailAudit);
               this.put(BlockedUsersHistoryAuditReportHandler.BLOCKED_USERS_HISTORY_AUDIT_TABLE.getTableName().toUpperCase(), AuditMgmtUtil.sspBlockedUsersAuit);
               this.put("SSPMFAAUDIT", AuditMgmtUtil.sspMFAAudit);
               this.put("SSPMFAENROLLMENTAUDIT", AuditMgmtUtil.sspMFAEnrollmentAudit);
               this.put("SSPAUTHENTICATORAUDIT", AuditMgmtUtil.sspAuthenticatorAudit);
               this.put("IDMFAPPACCESSAUDIT", AuditMgmtUtil.idmfAppAccessAudit);
               this.put("SSPAPPACCESSDETAILS", AuditMgmtUtil.sspAppAccessDetails);
               this.put("SSPAPPUSERPROVISIONDETAILS", AuditMgmtUtil.sspAppUserProvisionDetails);
            }
         };
      } catch (Exception var61) {
         LOGGER.log(Level.SEVERE, "Exception ", (Throwable)var61);
      }
   }

   public String[] getColList(String tableName) {
      try {
         if (auditTables == null) {
            return null;
         }

         if (auditTables.has(tableName)) {
            JSONObject auditTable = (JSONObject)auditTables.get(tableName);
            return JSONObject.getNames(auditTable.getJSONObject("COLUMNS"));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting columnList", (Throwable)var3);
      }

      return null;
   }
}
