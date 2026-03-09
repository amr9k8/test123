package com.manageengine.adssp.server.reports.enrollment;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.ds.query.Operation.operationType;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.mobile.pushnotification.PushNotificationConstants;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.MultiFactAuthenticatorInterface;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.license.LicenseReportHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserAccountControlUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.net.URLDecoder;
import java.sql.Connection;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Vector;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.transaction.TransactionManager;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class EnrollmentReportHandler implements PushNotificationConstants {
   private static Logger logger = Logger.getLogger(EnrollmentReportHandler.class.getName());
   public static final String PUSH_REG_REPORT_ID = "115";
   public static final String NON_ENROLL_REPORT_ID = "105";
   public static final String OFFLINE_MFA_ENROLL_REPORT_ID = "116";
   public static final String FIDO_ENROLL_REPORT_ID = "117";
   public static final String SECURITY_QA_REPORT_ID = "109";
   public static final String RESTRICTED_USERS_REPORT_ID = "306";
   public static final String LOGON_AGENT_INSTALLATION_REPORT_ID = "401";
   public static final String LICENSE_REPORT = "107";
   public static final int[] PUSH_REG_DEVICE_COLUMNS_ID = new int[]{1001, 1002, 1003, 1004, 1005, 1006, 1007};
   public static final String[] PUSH_REG_DEVICE_COLUMNS = new String[]{
      "SAM_ACCOUNT_NAME", "DOMAINNAME", "MAPP_PLATFORM", "DEVICE_MODEL", "DEVICE_OS_VERSION", "MAPP_STATUS", "DEVICE_INSTALLATION_ID"
   };
   public static final String[] PUSH_REG_DEVICE_COLUMNS_DISPLAY = new String[]{
      "adssp.reports.common.text.audit_login_name",
      "adssp.common.text.domain_name",
      "adssp.reports.audit_report.push_device_platform",
      "adssp.reports.audit_report.push_device_productName",
      "adssp.reports.audit_report.push_device_osVersion",
      "adssp.reports.enroll_report.push_device_status",
      "DEVICE_INSTALLATION_ID"
   };
   public static final String[] PUSH_REG_DEVICE_SEARCH_COLUMNS = new String[]{PUSH_REG_DEVICE_COLUMNS[0]};
   public static final String[] PUSH_REG_DEVICE_FILTER_COLUMNS = new String[]{PUSH_REG_DEVICE_COLUMNS[4], PUSH_REG_DEVICE_COLUMNS[5]};
   public static final int[] PUSH_REG_DEVICE_FILTER_COLUMNS_TYPES = new int[]{1, 1, 1, 1, 1, 1, 1};
   public static final boolean[] PUSH_REG_DEVICE_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true, false};
   public static final boolean[] PUSH_REG_DEVICE_SORT_COLUMNS = new boolean[]{true, true, true, true, true, true, false};
   public static final String PUSH_REG_DEVICE_TYPE = "[{CLIENT_VALUE:\"adssp.common.text.all\",SERVER_VALUE:\"all\"},{CLIENT_VALUE:\"adssp.reports.audit_report.notification.android\",SERVER_VALUE:\"Android\"},{CLIENT_VALUE:\"adssp.reports.audit_report.notification.ios\",SERVER_VALUE:\"IOS\"}]";
   public static final String ENROLL_REPORT_ID = "104";
   public static final long SQA_ENROLLED = 2L;
   public static final long VC_SEC_EMAIL_ENROLLED = 4L;
   public static final long VC_SEC_MOBILE_ENROLLED = 8L;
   public static final long GA_ENROLLED = 16L;
   public static final long DUO_ENROLLED = 32L;
   public static final long RSA_ENROLLED = 64L;
   public static final long RADIUS_ENROLLED = 128L;
   public static final long PN_ENROLLED = 256L;
   public static final long FP_ENROLLED = 512L;
   public static final long QR_ENROLLED = 1024L;
   public static final long TOTP_ENROLLED = 2048L;
   public static final long SAML_IDP_ENROLLED = 4096L;
   public static final long AD_QUES_ENROLLED = 8192L;
   public static final long MS_AUTH_ENROLLED = 16384L;
   public static final long YK_AUTH_ENROLLED = 32768L;
   public static final long ZOHO_ONE_AUTH_ENROLLED = 65536L;
   public static final long SCA_ENROLLED = 131072L;
   public static final long CUSTOM_TOTP_AUTH_ENROLLED = 262144L;
   public static final long AZURE_NPS_MFA_ENROLLED = 524288L;
   public static final long FIDO_AUTH_ENROLLED = 1048576L;
   public static final long ALL_ENROLLMENT_TYPES = 2097150L;
   public static final long[] ENROLLMENT_TYPE_IDS = new long[]{
      2097150L, 2L, 4L, 8L, 16L, 16384L, 524288L, 65536L, 32768L, 32L, 64L, 128L, 256L, 512L, 1024L, 2048L, 4096L, 8192L, 131072L, 262144L, 1048576L
   };
   public static final String[] ENROLLMENT_TYPE_NAMES = new String[]{
      "adssp.reports.enrolled_rep_all_authenticators",
      "adssp.reports.enrolled_rep.sqa",
      "adssp.reports.enrolled_rep.mail_verification_code",
      "adssp.reports.enrolled_rep.mob_verification_code",
      "adssp.domain_user.enrollment.auth.heading",
      "adssp.reports.common.text_ms_auth",
      "adssp.domain.enrollment.azure_nps_mfa.heading",
      "adssp.reports.common.text_zoho_one_auth",
      "adssp.reports.common.text_yk_auth",
      "adssp.admin.policies.identity_verify.authenticator_duo",
      "adssp.login.tfa.rsa_heading",
      "adssp.login.tfa.radius_heading",
      "adssp.enrollment.push_notification_auth.heading",
      "adssp.enrollment.finger_print_auth.heading",
      "adssp.enrollment.qr_code_auth.heading",
      "adssp.enrollment.totp_auth.heading",
      "adssp.enrollment.saml_idp_auth.heading",
      "adssp.enrollment.AD_questions",
      "adssp.reports.common.text_sca_auth",
      "adssp.reports.common.text_custom_totp_auth",
      "adssp.enrollment.fido_auth.heading"
   };
   public static final long[] ENROLLMENT_AUTHENTICATORS_ID = new long[]{
      0L,
      MFAConfigurationHandler.SQA_VERIFICATION_ID,
      MFAConfigurationHandler.MAIL_VERIFICATION_ID,
      MFAConfigurationHandler.SMS_VERIFICATION_ID,
      MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
      MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID,
      MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.DUO_VERIFICATION_ID,
      MFAConfigurationHandler.RSA_VERIFICATION_ID,
      MFAConfigurationHandler.RADIUS_VERIFICATION_ID,
      MFAConfigurationHandler.PN_VERIFICATION_ID,
      MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID,
      MFAConfigurationHandler.QR_CODE_VERIFICATION_ID,
      MFAConfigurationHandler.TOTP_VERIFICATION_ID,
      MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID,
      MFAConfigurationHandler.AD_SQA_VERIFICATION_ID,
      MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID,
      MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID
   };
   public static final long[] LOCAL_USER_ENROLLMENT_TYPE_IDS = new long[]{2097150L, 2L, 4L, 8L, 16L, 16384L, 65536L, 32L, 262144L, 64L};
   public static final String[] LOCAL_USER_ENROLLMENT_TYPE_NAMES = new String[]{
      "adssp.reports.enrolled_rep_all_authenticators",
      "adssp.reports.enrolled_rep.sqa",
      "adssp.reports.enrolled_rep.mail_verification_code",
      "adssp.reports.enrolled_rep.mob_verification_code",
      "adssp.domain_user.enrollment.auth.heading",
      "adssp.reports.common.text_ms_auth",
      "adssp.reports.common.text_zoho_one_auth",
      "adssp.admin.policies.identity_verify.authenticator_duo",
      "adssp.reports.common.text_custom_totp_auth",
      "adssp.login.tfa.rsa_heading"
   };
   public static final long[] SSP_ENROLLMENT_TYPE_IDS = new long[]{2097150L, 2L, 4L, 8L, 16L, 16384L, 65536L, 32768L, 32L, 64L, 262144L, 1048576L};
   public static final String[] SSP_ENROLLMENT_TYPE_NAMES = new String[]{
      "adssp.reports.enrolled_rep_all_authenticators",
      "adssp.reports.enrolled_rep.sqa",
      "adssp.reports.enrolled_rep.mail_verification_code",
      "adssp.reports.enrolled_rep.mob_verification_code",
      "adssp.domain_user.enrollment.auth.heading",
      "adssp.reports.common.text_ms_auth",
      "adssp.reports.common.text_zoho_one_auth",
      "adssp.reports.common.text_yk_auth",
      "adssp.admin.policies.identity_verify.authenticator_duo",
      "adssp.login.tfa.rsa_heading",
      "adssp.reports.common.text_custom_totp_auth",
      "adssp.enrollment.fido_auth.heading"
   };
   public static final long[] SSP_ENROLLMENT_AUTHENTICATORS_ID = new long[]{
      0L,
      MFAConfigurationHandler.SQA_VERIFICATION_ID,
      MFAConfigurationHandler.MAIL_VERIFICATION_ID,
      MFAConfigurationHandler.SMS_VERIFICATION_ID,
      MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID,
      MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.DUO_VERIFICATION_ID,
      MFAConfigurationHandler.RSA_VERIFICATION_ID,
      MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID,
      MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID
   };
   public static final Long[] AUTO_ENROLLMENT_TYPE_AUTHS = new Long[]{64L, 128L, 4096L, 8192L, 131072L, 524288L};
   public static final String[] DISENROLL_ATTRIBUTES = new String[]{"SAM_ACCOUNT_NAME", "MOBILE_NUMBER", "E_MAIL", "SECONDARY_EMAIL", "SECONDARY_MOBILE"};
   public static JSONObject disenrollSampleData = null;
   public static final String[] USERS_TABLE_COLUMNS = new String[]{
      "SAM_ACCOUNT_NAME",
      "DISPLAY_NAME",
      "E_MAIL",
      "MOBILE_NUMBER",
      "OU_NAME",
      "ENROLLED_TIME",
      "MODIFIED_TIME",
      "TOTP_AUTH_NAME",
      "REGISTRATION_STATUS",
      "DN_STRING",
      "CREATION_TIME",
      "MODIFIED_TIME",
      "MAILBOX_STORE",
      "MAILBOX_SERVER",
      "MAIL_NICK_NAME",
      "NAME",
      "PSO_RESULTANT",
      "PRIMARY_GROUP_ID",
      "USER_ACCOUNT_CONTROL",
      "ACCOUNT_EXPIRY_DATE",
      "LAST_LOGON_TIMESTAMP",
      "SID_STRING",
      "OBJECT_GUID"
   };
   public static final String[] ENROLL_FILTER_COLUMNS = new String[]{USERS_TABLE_COLUMNS[7]};
   public static final String[] TIME_FORMAT_LDAP_VALUES = new String[]{
      "logonHours",
      "whenCreated",
      "whenChanged",
      "lastLogonTimestamp",
      "pwdLastSet",
      "lastLogon",
      "lockoutTime",
      "lastLogoff",
      "badPasswordTime",
      "accountExpires"
   };
   public static final String[] ADSSP_DISENROLL_ATTRIBUTES = new String[]{"NAME", "SECONDARY_EMAIL", "SECONDARY_MOBILE"};
   public static final String[] SSP_ENROLL_COLUMNS = new String[]{
      "NAME",
      "ENROLLED_TIME",
      "MODIFIED_TIME",
      "TOTP_AUTH_NAME",
      "REGISTRATION_STATUS",
      "SECONDARY_EMAIL",
      "SECONDARY_MOBILE",
      "ENROLLMENT_TYPE",
      "MFA_BACKUP_CODE"
   };
   public static final String[] SSP_ENROLL_COLUMNS_DISPLAY = new String[]{
      "adssp.configuration.tech_name",
      "adssp.reports.enroll_rep.enroll.head_enrolled_time",
      "adssp.reports.enroll_rep.enroll.head_modified_time",
      "adssp.reports.enroll_rep.enroll.totp_auth_name",
      "adssp.reports.enroll_rep.enroll.registration_status",
      "adssp.reports.enroll_rep.secondary_mail",
      "adssp.reports.enroll_rep.secondary_mobile",
      "addsp.reports.common.text.users_enrolled_authenticators",
      "adssp.mfa.admin.backupcode.backup_code.generate_btn"
   };
   public static final int[] SSP_ENROLL_COLUMNS_ID = new int[]{1401, 1402, 1403, 1404, 1405, 2052, 2053, 1406, 1407};
   public static final String[] SSP_ENROLL_SEARCH_COLUMNS = new String[]{SSP_ENROLL_COLUMNS[0], SSP_ENROLL_COLUMNS[5], SSP_ENROLL_COLUMNS[6]};
   public static final String[] SSP_ENROLL_FILTER_COLUMNS = new String[]{SSP_ENROLL_COLUMNS[0]};
   public static final int[] SSP_ENROLL_FILTER_COLUMNS_TYPES = new int[]{1, 3, 3, 1, 1};
   public static final boolean[] SSP_ENROLL_VISIBLE_COLUMNS = new boolean[]{true, true, true, true, true, true, true, true, true};
   public static final boolean[] SSP_ENROLL_SORT_COLUMNS = new boolean[]{true, true, true, false, true, true, true, false, false};
   public static final String UAC_ENABLED = "Enabled";
   public static final String UAC_DISABLED = "Disabled";

   public static JSONObject getEnrollmentData(HttpServletRequest request, JSONObject requestObj, boolean export) {
      HttpSession session = request.getSession();
      JSONObject resultData = new JSONObject();

      try {
         String reportId = requestObj.optString("REPORT_ID");
         String generateAction = requestObj.optString("ACTION", null);
         if (!reportId.equals("104")) {
            if (reportId.equals("115") && generateAction != null && generateAction.equalsIgnoreCase("deleteEnrolledDevice")) {
               return deleteEnrolledDevice(requestObj);
            }

            getUsersData(request, requestObj, resultData, export);
         } else {
            String isInitialize = requestObj.optString("IS_INITIALIZE", "false");
            Long loginId = ADSSPUserHandler.getUserLoginId(request);
            String defaultDomainName = DomainHandler.getDefaultDomain(loginId);
            Hashtable userHash = ADSSPUserHandler.getUser(loginId);
            String technicianName = (String)userHash.get("NAME");
            requestObj.put("LOGIN_ID", loginId);
            Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(request.getParameter("DOMAIN_NAME"));
            boolean isADSSPDomain = CommonUtil.isADSSPDomain(requestObj.optString("DOMAIN_NAME"));
            boolean isADSSPUser = ADSSPRoleHandler.isADSSPUser(loginId);
            if (isADSSPUser) {
               requestObj.put("addSSPDomain", true);
            }

            if (ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)session.getAttribute("ROLES"))) {
               requestObj.put("addLocalUserDomain", true);
            }

            long[] selectedEnrollmentTypeArr;
            if (requestObj.has("SELECTED_ENROLLMENT_TYPES_ARRAY") && !requestObj.optString("SELECTED_ENROLLMENT_TYPES_ARRAY", "").equals("")) {
               String[] selectedEnrollmentTypeStrArr = requestObj.optString("SELECTED_ENROLLMENT_TYPES_ARRAY").split(",");
               selectedEnrollmentTypeArr = new long[selectedEnrollmentTypeStrArr.length];
               int i = 0;

               for (String enrollmentType : selectedEnrollmentTypeStrArr) {
                  selectedEnrollmentTypeArr[i] = Long.parseLong(enrollmentType);
                  i++;
               }
            } else if (isADSSPDomain) {
               selectedEnrollmentTypeArr = SSP_ENROLLMENT_TYPE_IDS;
            } else if (isLocalUserDomain) {
               selectedEnrollmentTypeArr = LOCAL_USER_ENROLLMENT_TYPE_IDS;
            } else {
               selectedEnrollmentTypeArr = ENROLLMENT_TYPE_IDS;
            }

            String[] selectedEnrollmentStatusArr;
            if (requestObj.has("SELECTED_ENROLLMENT_STATUS_ARRAY") && !requestObj.optString("SELECTED_ENROLLMENT_STATUS_ARRAY", "").equals("")) {
               selectedEnrollmentStatusArr = requestObj.optString("SELECTED_ENROLLMENT_STATUS_ARRAY").split(",");
            } else {
               selectedEnrollmentStatusArr = new String[]{"SELECT_PARTIALLY_ENROLLED_USERS", "SELECT_FULLY_ENROLLED_USERS"};
            }

            long selectedEnrollmaentTypes = EnrolledUsersReportUtil.getSelectedEnrollmentTypes(selectedEnrollmentTypeArr);
            EnrolledUsersReportUtil.setSelectedEnrollmentTypes(selectedEnrollmentStatusArr, requestObj);
            requestObj.put("SELECTED_ENROLLMENT_TYPES", selectedEnrollmaentTypes);
            boolean isAdminMFAEnabled = MFAConfigurationHandler.getIdentityDetails(
                     PolicyHandler.getTechnicianPolicyID(), new JSONObject(), true, "LOGIN", "PRODUCT", true
                  )
                  .length()
               != 0;
            boolean isLocalUserMFAEnabled = MFAConfigurationHandler.getIdentityDetails(
                     PolicyHandler.getLocalUserPolicyID(), new JSONObject(), true, "LOGON", "MACHINE", true
                  )
                  .length()
               != 0;
            if ((isADSSPDomain && isAdminMFAEnabled || isLocalUserDomain && isLocalUserMFAEnabled || !isADSSPDomain && !isLocalUserDomain)
               && MFAAdvancedConfigHandler.isBackupVerificationCodeEnabled(
                  request.getParameter("DOMAIN_NAME") != null && !request.getParameter("DOMAIN_NAME").equals("")
                     ? request.getParameter("DOMAIN_NAME")
                     : defaultDomainName
               )) {
               requestObj.put("IS_BACKUP_CODE_ENABLED", ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.GENERATE_BACKUP_CODE_ACTION));
            }

            if (!requestObj.optString("SEARCH_CRITERIA", "").equalsIgnoreCase("")) {
               ArrayList searchList = getUsersData(request, requestObj, new JSONObject(), true);
               requestObj.put("SEARCH_VIEW_OBJECTS", searchList);
            }

            if (isInitialize.equalsIgnoreCase("true")) {
               session.setAttribute("SELECTED_USERS", new ArrayList());
               session.setAttribute("REJECTED_USERS", new ArrayList());
               session.setAttribute("SELECT_ALL", false);
            } else if (generateAction == null || !generateAction.equals("selectAllEnrolledUsers") && !generateAction.equals("deselectAllEnrolledUsers")) {
               if (generateAction != null && generateAction.equalsIgnoreCase("getEnrolledUsersSelectedList")) {
                  resultData = getEnrolledUsersSelectedList(request, requestObj);
                  resultData.put("SELECTED_USERS_COUNT", ReportUtil.getSelectedObjCount(request, resultData));
                  resultData.put("CURRENT_VIEW_SELECTED_USERS_COUNT", getCurrentViewSelectedObjCount(request, resultData, requestObj));
                  return resultData;
               }

               if (generateAction != null && (generateAction.equalsIgnoreCase("disEnroll") || generateAction.equalsIgnoreCase("removeLicenseForEnrolledUsers"))
                  )
                {
                  if (generateAction.equalsIgnoreCase("removeLicenseForEnrolledUsers")
                     && !ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.DELETE_USER_ACTION)) {
                     return resultData.put("eSTATUS", "adssp.common.error.access_denied");
                  }

                  resultData = disenrollListOfUsers(request, requestObj);
                  session.setAttribute("SELECT_ALL", false);
                  return resultData;
               }

               if (generateAction != null && generateAction.equalsIgnoreCase("getEnrolledUsersFromCsv")) {
                  return getEnrolledUsersFromList(request, requestObj);
               }

               if (generateAction != null && generateAction.equalsIgnoreCase("getDisEnrolledUsers")) {
                  return getSelectedDisenrollUsersList(request, requestObj);
               }

               if (generateAction == null || !generateAction.equalsIgnoreCase("disEnroll")) {
                  ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
               }
            } else {
               selectOrDeSelectAllUsers(request, requestObj, generateAction);
               if (((String)userHash.get("DOMAIN_NAME")).equalsIgnoreCase(requestObj.optString("DOMAIN_NAME"))) {
                  ((ArrayList)session.getAttribute("SELECTED_USERS")).remove(technicianName);
               }

               if (isADSSPDomain) {
                  ArrayList users = (ArrayList)session.getAttribute("SELECTED_USERS");
                  if (users.contains(TechnicianUtil.getDefaultAdminName())) {
                     ((ArrayList)session.getAttribute("SELECTED_USERS")).remove(TechnicianUtil.getDefaultAdminName());
                  }
               }
            }

            getUsersData(request, requestObj, resultData, export);
            if (generateAction.equalsIgnoreCase("selectAllEnrolledUsers") && resultData.optBoolean("IS_TECHNICIAN_IN_RESULT", false)) {
               ((ArrayList)session.getAttribute("REJECTED_USERS")).add(technicianName);
            }

            if (generateAction.equalsIgnoreCase("selectAllEnrolledUsers")
               && resultData.optBoolean("IS_DEFAULT_ADMIN_IN_RESULT", false)
               && !ADSSPRoleHandler.isDefaultAdmin(loginId)) {
               ((ArrayList)session.getAttribute("REJECTED_USERS")).add("admin");
            }

            if (requestObj.optString("SEARCH_CRITERIA").equals("")) {
               request.getSession().setAttribute("TOTAL_COUNT", resultData.getInt("TOTALCOUNT"));
            }

            ReportUtil.updateSelectedList(request, resultData);
            resultData.put("ENROLLMENT_TYPE_OPTIONS", EnrolledUsersReportUtil.getEnrollmentFilterOptions(requestObj.optString("DOMAIN_NAME")));
            resultData.put(
               "DISENROLLMENT_TYPE_OPTIONS",
               EnrolledUsersReportUtil.getEnrollmentFilterOptions(requestObj.optString("DOMAIN_NAME"), AUTO_ENROLLMENT_TYPE_AUTHS)
            );
            resultData.put("SELECTED_ENROLLMENT_TYPES_ARRAY", selectedEnrollmentTypeArr);
            resultData.put(
               "ALL_ENROLLMENT_TYPES_ARRAY",
               resultData.optBoolean("IS_ADSSP_DOMAIN") ? SSP_ENROLLMENT_TYPE_IDS : (isLocalUserDomain ? LOCAL_USER_ENROLLMENT_TYPE_IDS : ENROLLMENT_TYPE_IDS)
            );
            resultData.put("SELECTED_ENROLLMENT_STATUS_ARRAY", selectedEnrollmentStatusArr);
            resultData.put("ALL_ENROLLMENT_TYPES", 2097150L);
            resultData.put("SELECTED_USERS_COUNT", ReportUtil.getSelectedObjCount(request, resultData));
            resultData.put("CURRENT_VIEW_SELECTED_USERS_COUNT", getCurrentViewSelectedObjCount(request, resultData, requestObj));
            int totalCount = resultData.getInt("TOTALCOUNT");
            boolean isTechnicianInResult = resultData.optBoolean("IS_TECHNICIAN_IN_RESULT", false);
            boolean isDefaultAdminInResult = resultData.optBoolean("IS_DEFAULT_ADMIN_IN_RESULT", false);
            boolean selectField = totalCount > 0 && (totalCount != 1 || !isTechnicianInResult);
            if (isADSSPDomain && totalCount >= 1 && isDefaultAdminInResult && !ADSSPRoleHandler.isDefaultAdmin(loginId)) {
               selectField = totalCount == 1 ? false : totalCount != 2 || !isTechnicianInResult || !isDefaultAdminInResult;
               totalCount--;
            }

            resultData.put("SELECT_ALL_COUNT", isTechnicianInResult ? totalCount - 1 : totalCount);
            resultData.put("SELECT_ALL_FIELD", selectField);
            resultData.put("SELECT_FIELD", selectField);
            resultData.put("LOGGED_ON_USER_NAME", technicianName);
         }
      } catch (Exception var25) {
         var25.printStackTrace();
      }

      return resultData;
   }

   public static JSONObject getSelectedDisenrollUsersList(HttpServletRequest request, JSONObject requestObj) {
      JSONObject result = new JSONObject();
      int startIndex = requestObj.optInt("FROM_INDEX", 0) - 1;
      int numOfObjects = requestObj.optInt("RANGE", 25);
      int endIndex = startIndex + numOfObjects;
      ArrayList usersToBeDisEnrolledList = (ArrayList)request.getSession().getAttribute("DISENROLL_USERS_SAM_NAMES");
      JSONObject usersToBeDisEnrolledListProp = (JSONObject)request.getSession().getAttribute("DISENROLL_USERS_OBJECT");
      if (requestObj.has("USERS")
         && !requestObj.optString("USERS").isEmpty()
         && requestObj.has("USERS_DISENROLL_SELECTED_STATUS_ARR")
         && !requestObj.optString("USERS_DISENROLL_SELECTED_STATUS_ARR").isEmpty()) {
         JSONArray usersList = new JSONArray(requestObj.optString("USERS"));
         JSONArray usersIsSelectedArr = new JSONArray(requestObj.optString("USERS_DISENROLL_SELECTED_STATUS_ARR"));
         EnrolledUsersReportUtil.setSelectedUsers(usersToBeDisEnrolledListProp, usersList, usersIsSelectedArr);
      }

      if (requestObj.has("SEARCH_STRING") && !StringUtil.isEmpty(requestObj.optString("SEARCH_STRING"))) {
         ArrayList searchStringList = new ArrayList();
         String searchString = requestObj.optString("SEARCH_STRING");

         for (int i = 0; i < usersToBeDisEnrolledList.size(); i++) {
            String userName = (String)usersToBeDisEnrolledList.get(i);
            if (StringUtils.containsIgnoreCase(userName, searchString)) {
               searchStringList.add(userName);
            }
         }

         usersToBeDisEnrolledList = searchStringList;
      }

      EnrolledUsersReportUtil.getDisEnrolledUsers(
         usersToBeDisEnrolledList, usersToBeDisEnrolledListProp, result, new JSONObject().put("START_INDEX", startIndex).put("END_INDEX", endIndex)
      );
      result.put("TOTALCOUNT", usersToBeDisEnrolledList.size());
      return result;
   }

   public static ArrayList getUsersData(HttpServletRequest request, JSONObject requestObj, JSONObject resultData, boolean export) {
      HttpSession session = request.getSession();
      ArrayList list = new ArrayList();

      try {
         JSONObject requestData = (JSONObject)session.getAttribute("ENROLLMENT_REPORT_REQUEST_DATA");
         Long loginId = ADSSPUserHandler.getUserLoginId(request);
         Hashtable userHash = ADSSPUserHandler.getUser(loginId);
         String technicianName = (String)userHash.get("NAME");
         String technicianDomainName = (String)userHash.get("DOMAIN_NAME");
         if (CommonUtil.isADSSPDomain(technicianDomainName)) {
            technicianName = "";
         }

         JSONObject reportDet = new JSONObject();
         String reportId = requestObj.optString("REPORT_ID");
         reportDet.put("REPORT_ID", reportId);
         String domainName = requestObj.has("DOMAIN_NAME") ? requestObj.optString("DOMAIN_NAME", null) : null;
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         Boolean isNonADDomain = CommonUtil.isNonADDomain(domainName);
         JSONObject domainDetails = new JSONObject();
         if (StringUtil.isEmpty(domainName) || CommonUtil.isADDomain(domainName) || !ADSSPRoleHandler.isADSSPUser(loginId) && !isLocalUserDomain) {
            ReportUtil.fillDomainDetails(requestObj, domainDetails);
            domainName = (String)domainDetails.get("DOMAIN_NAME");
         }

         reportDet.put("DOMAIN_NAME", domainName);
         JSONArray columnList = getServerColumnList(reportId, reportDet);
         JSONArray ouArray = domainDetails.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         boolean inheritChildOus = ReportHandler.isChildOUsInherited(loginId, Long.valueOf(reportId), domainName);
         reportDet.put("INHERIT_CHILD_OUS", inheritChildOus);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = inheritChildOus ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         reportDet.put("OU_LIST", ouList);
         reportDet.put("FILTER", requestData.optString("PUSH_REG_DEVICE_TYPE", "all"));
         String sortColumn = isNonADDomain ? "NAME" : "SAM_ACCOUNT_NAME";
         JSONObject sortingProp = null;
         if (requestObj.has("SORT_COLUMN_ATTRIB_ID") && Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null)) != -1) {
            sortColumn = requestObj.optString("SORT_COLUMN_ATTRIB_ID", null);
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_ID", sortColumn);
         } else {
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_COLUMN_NAME", sortColumn);
         }

         sortColumn = sortingProp.optString("ATTRIB_COLUMN_NAME", null);
         String searchString = requestObj.optString("SEARCH_CRITERIA", "");
         if (!searchString.equalsIgnoreCase("")) {
            searchString = ReportHandler.convertSearchString(searchString, columnList);
         }

         reportDet.put("SEARCH_STRING", searchString);
         reportDet.put("SORT_COLUMN", sortColumn);
         reportDet.put("EXPORT", export);
         String startIndexStr = requestObj.optString("FROM_INDEX", null);
         int startIndex = startIndexStr == null ? 0 : Integer.parseInt(startIndexStr);
         reportDet.put("START_INDEX", startIndex);
         String numOfObjectsStr = requestObj.optString("RANGE", null);
         int numOfObjects = numOfObjectsStr == null ? 25 : Integer.parseInt(numOfObjectsStr);
         reportDet.put("NO_OF_OBJECTS", numOfObjects);
         reportDet.put("ASCENDING", requestObj.optBoolean("IS_ASCENDING", true));
         Boolean showNotified = requestData.optBoolean("SHOW_NOTIFIED", false) ? Boolean.TRUE : Boolean.FALSE;
         reportDet.put("SHOW_NOTIFIED", showNotified);
         Long selectedEnrollmentTypes = requestData.optString("SELECTED_ENROLLMENT_TYPES", null) == null
            ? 2097150L
            : new Long(requestData.optLong("SELECTED_ENROLLMENT_TYPES"));
         reportDet.put("SELECTED_ENROLLMENT_TYPES", selectedEnrollmentTypes);
         Boolean showPartiallyEnrolled = requestData.has("SELECT_PARTIALLY_ENROLLED_USERS")
            ? Boolean.valueOf(requestData.optBoolean("SELECT_PARTIALLY_ENROLLED_USERS"))
            : false;
         Boolean showFullyEnrolled = requestData.has("SELECT_FULLY_ENROLLED_USERS")
            ? Boolean.valueOf(requestData.optBoolean("SELECT_FULLY_ENROLLED_USERS"))
            : false;
         if (!showPartiallyEnrolled && !showFullyEnrolled) {
            showFullyEnrolled = true;
            showPartiallyEnrolled = true;
         }

         reportDet.put("SELECT_PARTIALLY_ENROLLED_USERS", showPartiallyEnrolled);
         reportDet.put("SELECT_FULLY_ENROLLED_USERS", showFullyEnrolled);
         reportDet.put("LOGIN_USER_NAME", AuthUtil.getUserCredential().getLoginName());
         String filters = requestObj.optString("FILTER_ARRAY");
         reportDet.put("FILTER_ARRAY", filters);
         reportDet.put("REPORT_TYPE", requestObj.optString("REPORT_TYPE", ""));
         int records = 0;
         if (!reportId.equals("104")) {
            if (reportId.equals("105")) {
               records = NonEnrolledUsersReportUtil.getNonEnrolledUsersCount(reportDet);
               if (records != 0) {
                  list = NonEnrolledUsersReportUtil.getNonEnrolledUsersList(reportDet, requestObj);
               }
            } else {
               records = getPushRegisteredDevicesCount(reportDet);
               if (records != 0) {
                  list = getPushRegisteredDevicesList(reportDet);
               }
            }
         } else {
            records = EnrolledUsersReportUtil.getEnrolledUsersCount(reportDet);
            if (records != 0) {
               boolean isLoginUserUserInResult = EnrolledUsersReportUtil.getNoOfDomainUserInResult(
                     domainName, new String[]{CommonUtil.isADSSPDomain(domainName) ? AuthUtil.getUserCredential().getLoginName() : technicianName}, reportDet
                  )
                  > 0;
               if (isNonADDomain) {
                  list = EnrolledUsersReportUtil.getEnrolledADSSPUsersList(reportDet, requestObj);
                  if (LicenseReportHandler.isEnrolledUser(loginId) && isLoginUserUserInResult) {
                     resultData.put("IS_TECHNICIAN_IN_RESULT", true);
                  }

                  resultData.put("IS_DEFAULT_ADMIN_IN_RESULT", reportDet.optBoolean("IS_DEFAULT_ADMIN_IN_RESULT", false) && !isLocalUserDomain);
               } else {
                  list = EnrolledUsersReportUtil.getEnrolledUsersList(reportDet, requestObj);
                  if (domainName.equals(technicianDomainName) && LicenseReportHandler.isEnrolledUser(loginId) && isLoginUserUserInResult) {
                     resultData.put("IS_TECHNICIAN_IN_RESULT", true);
                  }
               }
            }

            resultData.put("SELECT_ALL", (Boolean)session.getAttribute("SELECT_ALL"));
         }

         ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
         resultData.put("DOMAIN_NAME", domainName);
         resultData.put("IS_ADSSP_DOMAIN", CommonUtil.isADSSPDomain(domainName));
         resultData.put("TOTALCOUNT", records);
         resultData.put("SEARCH_CRITERIA", requestObj.optString("SEARCH_CRITERIA", ""));
         resultData.put("SORT_COLUMN_ATTRIB_ID", Integer.parseInt(sortingProp.optString("ATTRIB_ID", null)));
         resultData.put("SHOW_NOTIFIED", showNotified);
         resultData.put("SELECTED_ENROLLMENT_TYPES", selectedEnrollmentTypes);
         resultData.put("RESULTLIST", list);
         resultData.put("COLUMN_LIST", columnList);
         resultData.put("PUSH_REG_DEVICE_TYPE", requestObj.optString("PUSH_REG_DEVICE_TYPE", "all"));
         resultData.put(
            "PUSH_REG_DEVICE_TYPE_FILTER",
            new JSONArray(
               "[{CLIENT_VALUE:\"adssp.common.text.all\",SERVER_VALUE:\"all\"},{CLIENT_VALUE:\"adssp.reports.audit_report.notification.android\",SERVER_VALUE:\"Android\"},{CLIENT_VALUE:\"adssp.reports.audit_report.notification.ios\",SERVER_VALUE:\"IOS\"}]"
            )
         );
      } catch (Exception var35) {
         var35.printStackTrace();
      }

      return list;
   }

   public static ArrayList getUsers(JSONObject props) {
      ArrayList list = new ArrayList();

      try {
         String reportId = (String)props.get("REPORT_ID");
         String domainName = (String)props.get("DOMAIN_NAME");
         JSONArray ouArray = props.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         boolean excludeChildOus = props.has("DOMAIN_VS_DONT_INHERIT_OUS") && JSONUtil.hasObject(props.getJSONArray("DOMAIN_VS_DONT_INHERIT_OUS"), domainName);
         if (ouArray != null && !ouArray.isEmpty()) {
            ouList = excludeChildOus ? JSONUtil.getArrayListFromJson(ouArray) : OUUtil.getParentOUs(ouArray);
         }

         Boolean showNotified = props.has("SHOW_NOTIFIED") && props.get("SHOW_NOTIFIED") != null && Boolean.parseBoolean((String)props.get("SHOW_NOTIFIED"));
         JSONObject reportDetails = new JSONObject();
         reportDetails.put("REPORT_ID", reportId);
         reportDetails.put("DOMAIN_NAME", domainName);
         reportDetails.put("COLUMN_LIST", getServerColumnList(reportId, reportDetails));
         reportDetails.put("OU_LIST", ouList);
         reportDetails.put("SHOW_NOTIFIED", showNotified);
         reportDetails.put("SORT_COLUMN", "SAM_ACCOUNT_NAME");
         reportDetails.put("EXPORT", true);
         reportDetails.put("ASCENDING", true);
         reportDetails.put("SEARCH_STRING", "");
         reportDetails.put("FILTER", "all");
         reportDetails.put("REPORT_TYPE", props.optString("FILE_FORMAT", "-"));
         reportDetails.put("INHERIT_CHILD_OUS", !excludeChildOus);
         switch (reportId) {
            case "104":
               reportDetails.put("SELECT_FULLY_ENROLLED_USERS", props.get("SELECT_FULLY_ENROLLED_USERS"));
               reportDetails.put("SELECT_PARTIALLY_ENROLLED_USERS", props.get("SELECT_PARTIALLY_ENROLLED_USERS"));
               list = EnrolledUsersReportUtil.getEnrolledUsersList(reportDetails, new JSONObject().put("LOGIN_ID", props.optLong("LOGIN_ID")));
               break;
            case "105":
               list = NonEnrolledUsersReportUtil.getNonEnrolledUsersList(reportDetails, null);
               break;
            case "115":
               list = getPushRegisteredDevicesList(reportDetails);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return list;
   }

   public static JSONObject getEnrolledUsersFromList(HttpServletRequest request, JSONObject requestObj) {
      JSONObject result = new JSONObject();

      try {
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         String disenrollAttribute = requestObj.optString("DISENROLL_BASEDON", null);
         String fileEncoding = requestObj.optString("FILE_ENCODING", null);
         if (domainName != null && disenrollAttribute != null && fileEncoding != null) {
            File csvFile = FileUtil.getFileFromRequest(request, "disenrollmentFile");
            Boolean isADDomain = CommonUtil.isADDomain(domainName);
            if (csvFile != null) {
               JSONArray csvFileData = EnrolledUsersReportUtil.getDisenrollHeaderData(disenrollAttribute);
               domainName = StringUtil.decodeURIComponent(domainName);
               Hashtable csvData = ReportUtil.getListFromCSV(csvFile, fileEncoding, true, 5000);
               Vector headerVector = (Vector)csvData.get("HeaderVector");
               if (headerVector != null && ((String)headerVector.get(0)).equalsIgnoreCase(csvFileData.getString(0))) {
                  List csvList = (ArrayList)csvData.get("CsvList");
                  if (csvList != null && csvList.size() != 0) {
                     JSONObject reportData = new JSONObject();
                     reportData.put("DOMAIN_NAME", domainName);
                     if (isADDomain) {
                        reportData.put("SORT_COLUMN", "SAM_ACCOUNT_NAME");
                     } else {
                        reportData.put("SORT_COLUMN", "NAME");
                     }

                     reportData.put("ASCENDING", Boolean.TRUE);
                     reportData.put("SEARCH_STRING", "");
                     reportData.put("EXPORT", Boolean.TRUE);
                     reportData.put("SHOW_NOTIFIED", Boolean.FALSE);
                     JSONObject domainDetails = new JSONObject();
                     if (isADDomain) {
                        ReportUtil.fillDomainDetails(requestObj, domainDetails);
                     }

                     JSONArray ouArray = domainDetails.optJSONArray("OU_LIST");
                     ArrayList ouList = new ArrayList();
                     if (ouArray != null && ouArray.length() > 0) {
                        ouList = OUUtil.getParentOUs(ouArray);
                     }

                     reportData.put("OU_LIST", ouList);
                     Long selectedEnrollmentTypes = request.getParameter("SELECTED_ENROLLMENT_TYPES") == null
                        ? 2097150L
                        : new Long(request.getParameter("SELECTED_ENROLLMENT_TYPES"));
                     reportData.put("SELECTED_ENROLLMENT_TYPES", selectedEnrollmentTypes);
                     Long loginId = ADSSPUserHandler.getUserLoginId(request);
                     reportData.put("disenrollTechnicianID", loginId);
                     reportData.put("SELECT_PARTIALLY_ENROLLED_USERS", true);
                     reportData.put("SELECT_FULLY_ENROLLED_USERS", true);
                     reportData.put("DISENROLL_BASEDON", disenrollAttribute);
                     reportData.put("COLUMN_LIST", ReportUtil.getEnrollmentReportColumnList(reportData, requestObj.optString("REPORT_ID")));
                     List enrolledUsersList = null;
                     List var21 = EnrolledUsersReportUtil.getEnrolledUsersListForDisenroll(reportData);
                     if (var21 != null && var21.size() > 0) {
                        return EnrolledUsersReportUtil.getUsersForDisenrollment(request, disenrollAttribute, csvList, var21, domainName);
                     }

                     result.put("eSTATUS", "adssp.reports.enroll_rep.disenroll.no_enrolled_users");
                  } else {
                     result.put("eSTATUS", "adssp.reports.enroll_rep.disenroll.invalid_csv_data");
                  }
               } else {
                  result.put("eSTATUS", "adssp.reports.enroll_rep.disenroll.invalid_csv_header");
               }
            } else {
               result.put("eSTATUS", "adssp.config.quick_enrollment.csv_empty");
            }
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return result;
   }

   public static JSONObject getEnrolledUsersSelectedList(HttpServletRequest request, JSONObject requestObj) {
      JSONObject resultData = new JSONObject();

      try {
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         ReportUtil.checkAndSetSelectedObjectGUIDs(request, requestObj);
         boolean selectAllUsers = (Boolean)request.getSession().getAttribute("SELECT_ALL");
         logger.log(Level.INFO, "manual disenroll");
         logger.log(Level.INFO, "selectAllUsers : " + selectAllUsers);
         Long loginId = ADSSPUserHandler.getUserLoginId(request);
         Hashtable userHash = ADSSPUserHandler.getUser(loginId);
         String technicianName = (String)userHash.get("NAME");
         String technicianDomainName = (String)userHash.get("DOMAIN_NAME");
         logger.log(Level.INFO, "technicianName : " + technicianName + " technicianDomainName : " + technicianDomainName);
         ArrayList selectedSIDs;
         boolean isIn;
         if (selectAllUsers) {
            selectedSIDs = (ArrayList)request.getSession().getAttribute("REJECTED_USERS");
            logger.log(Level.INFO, "selectedSIDs : " + selectedSIDs.toString());
            isIn = false;
            if (domainName.equals(technicianDomainName) && !selectedSIDs.contains(technicianName)) {
               selectedSIDs.add(technicianName);
            }
         } else {
            selectedSIDs = (ArrayList)request.getSession().getAttribute("SELECTED_USERS");
            logger.log(Level.INFO, "selectedSIDs : " + selectedSIDs.toString());
            isIn = true;
         }

         String[] usersToDelete = selectedSIDs.toArray(new String[selectedSIDs.size()]);
         Long selectedEnrollmentTypes = request.getParameter("PRE_SELECTED_ENROLLMENT_TYPES") == null
            ? 2097150L
            : new Long(request.getParameter("PRE_SELECTED_ENROLLMENT_TYPES"));
         JSONObject reportData = new JSONObject();
         reportData.put("SELECT_FULLY_ENROLLED_USERS", requestObj.optBoolean("SELECT_FULLY_ENROLLED_USERS", false));
         reportData.put("SELECT_PARTIALLY_ENROLLED_USERS", requestObj.optBoolean("SELECT_PARTIALLY_ENROLLED_USERS", false));
         JSONObject domainDetails = new JSONObject();
         if (CommonUtil.isADDomain(domainName)) {
            ReportUtil.fillDomainDetails(requestObj, domainDetails);
         }

         JSONArray ouArray = domainDetails.optJSONArray("OU_LIST");
         ArrayList ouList = new ArrayList();
         if (ouArray != null && ouArray.length() > 0) {
            ouList = OUUtil.getParentOUs(ouArray);
         }

         reportData.put("OU_LIST", ouList);
         reportData.put("DOMAIN_NAME", domainName);
         selectedSIDs = getDisenrollListOfUsers(domainName, usersToDelete, selectedEnrollmentTypes, reportData, isIn, loginId);
         JSONObject userParamMap = new JSONObject();
         if (selectedSIDs.size() > 0) {
            Collections.sort(selectedSIDs);
         }

         for (int i = 0; i < selectedSIDs.size(); i++) {
            String tempUserSam = (String)selectedSIDs.get(i);
            JSONObject userParamsObj = new JSONObject();
            userParamsObj.put("SAM_ACCOUNT_NAME", tempUserSam);
            userParamsObj.put("IS_SELECTED", true);
            userParamMap.put(tempUserSam, userParamsObj);
         }

         if (userParamMap.length() > 0) {
            request.getSession().setAttribute("DISENROLL_USERS_SAM_NAMES", selectedSIDs);
            request.getSession().setAttribute("DISENROLL_USERS_OBJECT", userParamMap);
            EnrolledUsersReportUtil.getDisEnrolledUsers(selectedSIDs, userParamMap, resultData, new JSONObject().put("START_INDEX", 0).put("END_INDEX", 25));
            resultData.put("TOTALCOUNT", selectedSIDs.size());
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return resultData;
   }

   public static JSONObject disenrollListOfUsers(HttpServletRequest request, JSONObject requestObj) {
      JSONObject resultData = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         Long loginId = ADSSPUserHandler.getUserLoginId(request);
         String action = requestObj.optString("ACTION", null);
         if (domainName != null && !domainName.equals("") && action != null) {
            domainName = StringUtil.decodeURIComponent(domainName);
            String[] selectedDisEnrollAuthArray = requestObj.optString("SELECTED_DISENROLLMENT_TYPES_ARRAY").split(",");
            JSONObject reqHostDetails = CommonUtil.getHostDetails(com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request));
            JSONObject reportData = new JSONObject();
            reportData.put("SELECT_FULLY_ENROLLED_USERS", true);
            reportData.put("SELECT_PARTIALLY_ENROLLED_USERS", true);
            reportData.put("SELECTED_DISENROLL_AUTH_TYPES", selectedDisEnrollAuthArray);
            reportData.put("LOGIN_ID", loginId);
            reportData.put("USER_AGENT", request.getHeader("User-Agent"));
            reportData.put("IP_ADDRESS", reqHostDetails.optString("ip"));
            reportData.put("HOST", reqHostDetails.optString("host"));
            reportData.put("INITIATED_BY", AuthUtil.getUserCredential().getLoginName());
            reportData.put("INITIATER_DOMAIN_NAME", AuthUtil.getUserCredential().getDomainName());
            reportData.put("DIS_ENROLL_MODULE_NAME", "ADMIN_DISENROLLMENT");
            Long selectedEnrollmentTypes = 0L;
            String[] selectedDisEnrollmentTypeStrArr = (String[])reportData.get("SELECTED_DISENROLL_AUTH_TYPES");
            if (selectedDisEnrollmentTypeStrArr == null || selectedDisEnrollmentTypeStrArr.length == 0) {
               throw new Exception("Authenticators list to disenroll cannot not be empty.");
            }

            List<Long> autoEnrollmentAuthList = Arrays.asList(AUTO_ENROLLMENT_TYPE_AUTHS);

            for (String disEnrollmentType : selectedDisEnrollmentTypeStrArr) {
               Long authType = Long.parseLong(disEnrollmentType);
               if (autoEnrollmentAuthList.contains(authType)) {
                  throw new Exception("INVALID REQUEST");
               }

               if (authType == 2097150L) {
                  selectedEnrollmentTypes = 2097150L;
                  break;
               }

               selectedEnrollmentTypes = selectedEnrollmentTypes + authType;
            }

            ArrayList usersToBeDisEnrolledList = (ArrayList)request.getSession().getAttribute("DISENROLL_USERS_SAM_NAMES");
            JSONObject usersToBeDisEnrolledObject = (JSONObject)request.getSession().getAttribute("DISENROLL_USERS_OBJECT");
            ArrayList selectedUsersList = new ArrayList();
            if (requestObj.has("USERS")
               && !requestObj.optString("USERS").isEmpty()
               && requestObj.has("USERS_DISENROLL_SELECTED_STATUS_ARR")
               && !requestObj.optString("USERS_DISENROLL_SELECTED_STATUS_ARR").isEmpty()) {
               JSONArray usersList = new JSONArray(requestObj.optString("USERS"));
               JSONArray usersIsSelectedArr = new JSONArray(requestObj.optString("USERS_DISENROLL_SELECTED_STATUS_ARR"));
               EnrolledUsersReportUtil.setSelectedUsers(usersToBeDisEnrolledObject, usersList, usersIsSelectedArr);
            }

            for (int i = 0; i < usersToBeDisEnrolledList.size(); i++) {
               String samName = (String)usersToBeDisEnrolledList.get(i);
               if (usersToBeDisEnrolledObject.getJSONObject(samName).optBoolean("IS_SELECTED")) {
                  selectedUsersList.add(samName);
               }
            }

            if (CommonUtil.isADSSPDomain(domainName) && !ADSSPRoleHandler.isADSSPUser(loginId)) {
               resultData.put("eSTATUS", rb.getString("adssp.common.error.access_denied"));
            } else {
               if (CommonUtil.isADSSPDomain(domainName) && selectedUsersList.contains(TechnicianUtil.getDefaultAdminName())) {
                  selectedUsersList.remove(TechnicianUtil.getDefaultAdminName());
               }

               String[] usersToBeDisEnrolled = selectedUsersList.toArray(new String[0]);
               if (usersToBeDisEnrolled.length > 0 && action.equalsIgnoreCase("removeLicenseForEnrolledUsers")) {
                  request.getSession().setAttribute("SELECTED_USERS", selectedUsersList);
                  processDisEnrollment(domainName, usersToBeDisEnrolled, 2097150L, reportData, requestObj.optLong("LOGIN_ID"), true);
                  resultData = LicenseReportHandler.deleteLicensedUsers(request, requestObj);
                  resultData.put(
                     "sSTATUS", MessageFormat.format(rb.getString("adssp.reports.enroll_rep.disenroll.remove.license.status"), usersToBeDisEnrolled.length)
                  );
               } else if (usersToBeDisEnrolled.length > 0) {
                  processDisEnrollment(domainName, usersToBeDisEnrolled, selectedEnrollmentTypes, reportData, requestObj.optLong("LOGIN_ID"));
                  request.setAttribute("isDisenrolled", usersToBeDisEnrolled.length);
                  logger.log(Level.INFO, "CSV Disenroll Count : " + usersToBeDisEnrolled.length);
                  resultData.put(
                     "sSTATUS",
                     MessageFormat.format(
                        rb.getString("adssp.reports.enroll_rep.disenroll.status"), usersToBeDisEnrolled.length - reportData.optInt("FAILED_USERS_COUNT")
                     )
                  );
                  EnrolledUsersReportUtil.writeDisEnrollDataToLog(
                     domainName,
                     usersToBeDisEnrolled,
                     rb.getString("adssp.reports.enroll_rep.disenroll.audit.bulk_action"),
                     rb.getString("adssp.reports.enroll_rep.disenroll.audit.status")
                  );
               } else {
                  resultData.put("eSTATUS", "adssp.common.text.no_users_found");
               }
            }
         }
      } catch (Exception var18) {
         if ("INVALID REQUEST".equalsIgnoreCase(var18.getMessage())) {
            resultData.put("eSTATUS", "adssp.common.invalid_request_param");
         }

         logger.log(Level.SEVERE, "", (Throwable)var18);
      }

      return resultData;
   }

   public static void selectOrDeSelectAllUsers(HttpServletRequest request, JSONObject requestObj, String generateAction) {
      try {
         HttpSession session = request.getSession();
         boolean removeRejectedUsers = true;
         Boolean isAllUsersSelected = true;
         String listToBeEmptied = "REJECTED_USERS";
         List removalUserList;
         List addUserList;
         if (generateAction.equals("selectAllEnrolledUsers")) {
            removalUserList = (ArrayList)session.getAttribute("REJECTED_USERS");
            addUserList = (ArrayList)session.getAttribute("SELECTED_USERS");
            removeRejectedUsers = (Boolean)session.getAttribute("SELECT_ALL");
         } else {
            removalUserList = (ArrayList)session.getAttribute("SELECTED_USERS");
            addUserList = (ArrayList)session.getAttribute("REJECTED_USERS");
            isAllUsersSelected = false;
            listToBeEmptied = "SELECTED_USERS";
            removeRejectedUsers = !(Boolean)session.getAttribute("SELECT_ALL");
         }

         if (!requestObj.optString("SEARCH_CRITERIA", "").equals("")) {
            JSONArray searchList = requestObj.getJSONArray("SEARCH_VIEW_OBJECTS");
            if (removeRejectedUsers) {
               if (!CommonUtil.isADSSPDomain(requestObj.getString("DOMAIN_NAME"))) {
                  for (int i = 0; i < searchList.length(); i++) {
                     String samAccName = ((JSONObject)searchList.get(i)).optString("SAM_ACCOUNT_NAME", null);
                     removalUserList.remove(samAccName);
                  }
               } else {
                  for (int i = 0; i < searchList.length(); i++) {
                     String name = ((JSONObject)searchList.get(i)).optString("NAME", null);
                     removalUserList.remove(name);
                  }
               }
            } else if (!CommonUtil.isADSSPDomain(requestObj.getString("DOMAIN_NAME"))) {
               for (int i = 0; i < searchList.length(); i++) {
                  String samAccName = ((JSONObject)searchList.get(i)).optString("SAM_ACCOUNT_NAME", null);
                  if (!addUserList.contains(samAccName)) {
                     addUserList.add(samAccName);
                  }
               }
            } else {
               for (int ix = 0; ix < searchList.length(); ix++) {
                  String name = ((JSONObject)searchList.get(ix)).optString("NAME", null);
                  if (!addUserList.contains(name)) {
                     addUserList.add(name);
                  }
               }
            }
         } else {
            session.setAttribute("SELECT_ALL", isAllUsersSelected);
            session.setAttribute(listToBeEmptied, new ArrayList());
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static void processDisEnrollment(String domainName, String[] users, Long selectedEnrollmentTypes, JSONObject reportData, Long loginID) throws Exception {
      processDisEnrollment(domainName, users, selectedEnrollmentTypes, reportData, loginID, false);
   }

   public static void processDisEnrollment(
      String domainName, String[] users, Long selectedEnrollmentTypes, JSONObject reportData, Long loginID, boolean deleteLicense
   ) throws Exception {
      ExecutorService executors = Executors.newFixedThreadPool(5);
      int disEnrollfailedUsersCount = 0;

      try {
         int limit = 500;
         ArrayList<Future<JSONObject>> futureArrayList = new ArrayList<>();

         for (int start = 0; start < users.length; start += limit) {
            int end = Math.min(users.length, start + limit);
            Future<JSONObject> future = executors.submit(
               new EnrollmentReportHandler.DisEnrollAction(reportData, domainName, selectedEnrollmentTypes, users, start, end, loginID, deleteLicense)
            );
            futureArrayList.add(future);
         }

         for (Future future : futureArrayList) {
            JSONObject result = (JSONObject)future.get();
            if (result.optString("STATUS").equals("FAILED")) {
               disEnrollfailedUsersCount += result.optInt("FAILED_USERS_COUNT");
            }
         }

         executors.shutdown();
         reportData.put("FAILED_USERS_COUNT", disEnrollfailedUsersCount);
         logger.log(Level.INFO, "DisEnrollment failed users count :: " + disEnrollfailedUsersCount);
      } catch (Exception var13) {
         executors.shutdown();
         logger.log(Level.SEVERE, "", (Throwable)var13);
      }
   }

   public static void updateEnrollmentTypeValue(String tableName, String updateColumnName, Object updateValue, Criteria criteria) throws Exception {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl(tableName);
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn(updateColumnName, updateValue);
         CommonUtil.getPersistence().update(updateQuery);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in updateEnrollmentTypeValue ", (Throwable)var5);
         throw var5;
      }
   }

   public static void updateDisEnrollmentValue(long disEnrollBitValue, String tableName, String columnName, DerivedColumn userIDColumn) {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl(tableName);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "USER_LOGIN_ID"), userIDColumn, 8);
         updateQuery.setCriteria(criteria);
         Column andOperatorColumn = Column.createFunction("AND_OPERATOR", new Object[]{Column.getColumn(tableName, columnName), disEnrollBitValue});
         andOperatorColumn.setType(-5);
         Column resultColumn = Column.createOperation(operationType.SUBTRACT, Column.getColumn(tableName, columnName), andOperatorColumn);
         resultColumn.setType(-5);
         updateQuery.setUpdateColumn(columnName, resultColumn);
         CommonUtil.getPersistence().update(updateQuery);
         updateEnrollmentTypeValue(
            "SSPUserPropertyMap", "REGISTRATION_STATUS", new Integer(0), new Criteria(Column.getColumn("SSPUserPropertyMap", "ENROLLMENT_TYPE"), 0, 0)
         );
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in Method updateDisEnrollmentValue :: ", (Throwable)var9);
      }
   }

   public static ArrayList getDisenrollListOfUsers(
      String domainName, String[] users, Long selectedEnrollmentTypes, JSONObject reportData, boolean isIN, Long loginId
   ) {
      ArrayList selectedSIDs = new ArrayList();

      try {
         String usersTableName = DomainUtil.getDomainUserTableName(domainName);
         SelectQuery selQuery = new SelectQueryImpl(new Table("AaaLogin"));
         selQuery.addJoin(
            new Join(Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2)
         );
         if (CommonUtil.isADDomain(domainName)) {
            selQuery.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable(usersTableName), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2));
         }

         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         crit = crit.and(EnrolledUsersReportUtil.getAllStatusSelectedEnrollmentTypesCrit(selectedEnrollmentTypes, reportData));
         int queryConstant = isIN ? 8 : 9;
         JSONArray ouList = reportData.optJSONArray("OU_LIST");
         if (ouList.length() > 0) {
            crit = crit.and(OUUtil.getOUCriteria(usersTableName, ouList, true));
         }

         crit = crit.and(Column.getColumn("AaaLogin", "NAME"), users, queryConstant, false);
         crit = crit.and(Column.getColumn("AaaLogin", "LOGIN_ID"), new Object[]{loginId}, 9, false);
         if (CommonUtil.isADSSPDomain(domainName)) {
            crit = crit.and(Column.getColumn("AaaLogin", "NAME"), new Object[]{"admin"}, 9, false);
         }

         selQuery.setCriteria(crit);
         selQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         DataObject dobj = CommonUtil.getPersistence().get(selQuery);
         if (!dobj.isEmpty()) {
            Iterator it = dobj.getRows("AaaLogin");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               selectedSIDs.add(row.get("NAME"));
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return selectedSIDs;
   }

   public static String generateDisenrollSampleCsv(String disenrollAttribute) {
      FileOutputStream fos = null;
      OutputStreamWriter osr = null;
      BufferedWriter out = null;
      String path = null;

      try {
         JSONArray csvFileData = EnrolledUsersReportUtil.getDisenrollHeaderData(disenrollAttribute);
         if (csvFileData != null) {
            String productHomeDir = System.getProperty("server.home");
            String filePath = productHomeDir
               + File.separator
               + "webapps"
               + File.separator
               + "adssp"
               + File.separator
               + "html"
               + File.separator
               + "disenrollSample.csv";
            fos = new FileOutputStream(filePath);
            osr = new OutputStreamWriter(fos, System.getProperty("file.encoding"));
            out = new BufferedWriter(osr);

            for (int i = 0; i < csvFileData.length(); i++) {
               if (FileUtil.isWritePermitted(new File(filePath).getCanonicalPath(), FileUtil.WHITE_LISTED_FILE_PATHS.ENROLLMENT_REPORT)) {
                  out.write(csvFileData.getString(i));
                  out.newLine();
               }
            }

            path = "/html/disenrollSample.csv";
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         CommonUtil.closeResources(out, osr, fos);
      }

      return path;
   }

   private static int getCurrentViewSelectedObjCount(HttpServletRequest request, JSONObject responseObj, JSONObject requestObj) {
      int selectedObjCount = 0;
      HttpSession session = request.getSession();

      try {
         if (!requestObj.optString("SEARCH_CRITERIA", "").equals("")) {
            JSONArray searchViewObjects = requestObj.optJSONArray("SEARCH_VIEW_OBJECTS");
            if (searchViewObjects.length() > 0) {
               if (session.getAttribute("SELECT_ALL") != null && !(Boolean)session.getAttribute("SELECT_ALL")) {
                  ArrayList<String> selectedUsers = session.getAttribute("SELECTED_USERS") != null
                     ? (ArrayList)session.getAttribute("SELECTED_USERS")
                     : new ArrayList<>();
                  if (!CommonUtil.isADSSPDomain(requestObj.getString("DOMAIN_NAME"))) {
                     for (int i = 0; i < searchViewObjects.length(); i++) {
                        if (selectedUsers.contains(((JSONObject)searchViewObjects.get(i)).optString("SAM_ACCOUNT_NAME", null))) {
                           selectedObjCount++;
                        }
                     }
                  } else {
                     for (int ix = 0; ix < searchViewObjects.length(); ix++) {
                        if (selectedUsers.contains(((JSONObject)searchViewObjects.get(ix)).optString("NAME", null))) {
                           selectedObjCount++;
                        }
                     }
                  }
               } else {
                  ArrayList<String> rejectedUsers = session.getAttribute("REJECTED_USERS") != null
                     ? (ArrayList)session.getAttribute("REJECTED_USERS")
                     : new ArrayList<>();
                  if (!CommonUtil.isADSSPDomain(requestObj.getString("DOMAIN_NAME"))) {
                     for (int ixx = 0; ixx < searchViewObjects.length(); ixx++) {
                        if (!rejectedUsers.contains(((JSONObject)searchViewObjects.get(ixx)).optString("SAM_ACCOUNT_NAME", null))) {
                           selectedObjCount++;
                        }
                     }
                  } else {
                     for (int ixxx = 0; ixxx < searchViewObjects.length(); ixxx++) {
                        if (!rejectedUsers.contains(((JSONObject)searchViewObjects.get(ixxx)).optString("NAME", null))) {
                           selectedObjCount++;
                        }
                     }
                  }
               }
            }
         } else {
            selectedObjCount = (Integer)responseObj.get("SELECTED_USERS_COUNT");
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return selectedObjCount;
   }

   public static Criteria getSearchCriteria(String searchByTable, String searchString) {
      Criteria searchCrit = null;
      String[] splittedStr = searchString.split(Pattern.quote("||"));

      for (String param : splittedStr) {
         String[] arr = param.split("=", 2);
         String searchColumn = arr[0];
         arr[1] = URLDecoder.decode(arr[1]);
         Criteria crit = null;
         if ("SECONDARY_EMAIL".equals(arr[0])) {
            crit = new Criteria(
               Column.getColumn("SECONDARY_MAIL_TABLE", "REGISTERED_CONTACT_VALUE"), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false
            );
         } else if ("SECONDARY_MOBILE".equals(arr[0])) {
            crit = new Criteria(
               Column.getColumn("SECONDARY_MOBILE_TABLE", "REGISTERED_CONTACT_VALUE"), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false
            );
         } else if ("USER_ACCOUNT_CONTROL".equals(arr[0])) {
            if ("Enabled".equalsIgnoreCase(arr[1])) {
               crit = UserAccountControlUtil.getCriteriaForEnabledUsers(searchByTable);
            } else if ("Disabled".equalsIgnoreCase(arr[1])) {
               crit = UserAccountControlUtil.getCriteriaForDisabledUsers(searchByTable);
            } else {
               crit = UserAccountControlUtil.getCriteriaForEnabledUsers(searchByTable).or(UserAccountControlUtil.getCriteriaForDisabledUsers(searchByTable));
            }
         } else if ("PRIMARY_GROUP_ID".equals(arr[0])) {
            crit = new Criteria(Column.getColumn(searchByTable, "DISPLAY_NAME"), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false);
         } else {
            crit = new Criteria(Column.getColumn(searchByTable, searchColumn), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false);
         }

         if (searchCrit != null) {
            searchCrit = searchCrit.and(crit);
         } else {
            searchCrit = crit;
         }
      }

      return searchCrit;
   }

   public static JSONArray getServerColumnList(String reportId) throws Exception {
      return getServerColumnList(reportId, null);
   }

   public static JSONArray getServerColumnList(String reportId, JSONObject reportDet) throws Exception {
      JSONArray columnList = new JSONArray();
      if (CommonUtil.isNonADDomain(reportDet.optString("DOMAIN_NAME", ""))) {
         if ("104".equals(reportId)) {
            List secondaryAttributes = new ArrayList();

            for (int i = 0; i < SSP_ENROLL_COLUMNS.length; i++) {
               JSONObject columnObj = new JSONObject();
               columnObj.put("ATTRIB_ID", SSP_ENROLL_COLUMNS_ID[i]);
               columnObj.put("ATTRIB_DISP_NAME", SSP_ENROLL_COLUMNS_DISPLAY[i]);
               columnObj.put("ATTRIB_COLUMN_NAME", SSP_ENROLL_COLUMNS[i]);
               columnObj.put("SHOW_SEARCH", Arrays.asList(SSP_ENROLL_SEARCH_COLUMNS).contains(SSP_ENROLL_COLUMNS[i]));
               columnObj.put("IS_FILTER_COLUMN", Arrays.asList(SSP_ENROLL_FILTER_COLUMNS).contains(SSP_ENROLL_COLUMNS[i]));
               columnObj.put("IS_SORTABLE", SSP_ENROLL_SORT_COLUMNS[i]);
               columnObj.put("IS_VISIBLE", SSP_ENROLL_VISIBLE_COLUMNS[i]);
               columnList.put(columnObj);
               if (SSP_ENROLL_COLUMNS[i].equalsIgnoreCase("SECONDARY_EMAIL") || SSP_ENROLL_COLUMNS[i].equalsIgnoreCase("SECONDARY_MOBILE")) {
                  secondaryAttributes.add(SSP_ENROLL_COLUMNS[i]);
               }
            }

            reportDet.putOpt("SECONDARY_ATTRIBUTES", secondaryAttributes);
         }
      } else {
         if ("104".equals(reportId) || "105".equals(reportId)) {
            return ReportUtil.getEnrollmentReportColumnList(reportDet, reportId);
         }

         if ("115".equals(reportId)) {
            for (int ix = 0; ix < PUSH_REG_DEVICE_COLUMNS.length; ix++) {
               JSONObject columnObj = new JSONObject();
               columnObj.put("ATTRIB_ID", PUSH_REG_DEVICE_COLUMNS_ID[ix]);
               columnObj.put("ATTRIB_DISP_NAME", PUSH_REG_DEVICE_COLUMNS_DISPLAY[ix]);
               columnObj.put("ATTRIB_COLUMN_NAME", PUSH_REG_DEVICE_COLUMNS[ix]);
               columnObj.put("COLUMN_TYPE", PUSH_REG_DEVICE_FILTER_COLUMNS_TYPES[ix]);
               columnObj.put("SHOW_SEARCH", Arrays.asList(PUSH_REG_DEVICE_SEARCH_COLUMNS).contains(PUSH_REG_DEVICE_COLUMNS[ix]));
               columnObj.put("IS_FILTER_COLUMN", Arrays.asList(PUSH_REG_DEVICE_FILTER_COLUMNS).contains(PUSH_REG_DEVICE_COLUMNS[ix]));
               columnObj.put("IS_SORTABLE", PUSH_REG_DEVICE_SORT_COLUMNS[ix]);
               columnObj.put("IS_VISIBLE", PUSH_REG_DEVICE_VISIBLE_COLUMNS[ix]);
               columnList.put(columnObj);
            }
         }
      }

      return columnList;
   }

   public static int getPushRegisteredDevicesCount(JSONObject reportData) {
      int count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTableName = DomainUtil.getDomainUserTableName(domainName);
         SelectQuery sQuery = getSQForPushRegisteredDevices(usersTableName, reportData);
         Column col = new Column(null, "*").count();
         sQuery.addSelectColumn(col);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         logger.log(Level.INFO, "getNonEnrolledUserCount method called");
         dataSet = relAPI.executeQuery(sQuery, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }

         logger.log(Level.INFO, "Total Push Registered Devices :: " + count + " ::For Domain :: " + domainName);
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static ArrayList getPushRegisteredDevicesList(JSONObject reportData) {
      ArrayList list = new ArrayList();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         logger.log(Level.INFO, "getPushRegisteredDevicesList method called");
         Boolean isExport = reportData.optBoolean("EXPORT", false);
         String exportType = reportData.optString("REPORT_TYPE");
         connection = RelationalAPI.getInstance().getConnection();
         dataSet = getDSForPushRegisteredDevices(connection, reportData);

         while (dataSet.next()) {
            JSONObject p = new JSONObject();

            for (String str : PUSH_REG_DEVICE_COLUMNS) {
               String val = dataSet.getString(str);
               if (val == null) {
                  val = "";
               }

               p.put(str, val);
            }

            if (isExport) {
               CommonUtil.escapeFormulaInjectionInJson(p, exportType);
            }

            list.add(p);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static DataSet getDSForPushRegisteredDevices(Connection connection, JSONObject reportData) {
      DataSet dataSet = null;

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String usersTableName = DomainUtil.getDomainUserTableName(domainName);
         SelectQuery sQuery = getSQForPushRegisteredDevices(usersTableName, reportData);
         RelationalAPI r = RelationalAPI.getInstance();
         sQuery.addSelectColumn(new Column(usersTableName, "SAM_ACCOUNT_NAME"));
         sQuery.addSelectColumn(new Column("AaaLogin", "DOMAINNAME"));
         sQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sQuery.addSelectColumn(new Column("ADSMobileRegistration", "DEVICE_INSTALLATION_ID"));
         sQuery.addSelectColumn(new Column("ADSMobileApplications", "MAPP_PLATFORM"));
         sQuery.addSelectColumn(new Column("ADSMobileRegistration", "DEVICE_MODEL"));
         sQuery.addSelectColumn(new Column("ADSMobileRegistration", "DEVICE_OS_VERSION"));
         sQuery.addSelectColumn(new Column("ADSMobileRegistration", "MAPP_STATUS"));
         if (!(Boolean)reportData.get("EXPORT")) {
            int startIndex = (Integer)reportData.get("START_INDEX");
            int numOfObjects = (Integer)reportData.get("NO_OF_OBJECTS");
            sQuery.setRange(new Range(startIndex, numOfObjects));
         }

         String sortColumn = (String)reportData.get("SORT_COLUMN");
         if (sortColumn != null) {
            String table = usersTableName;
            if (sortColumn.equalsIgnoreCase("MAPP_PLATFORM")) {
               table = "ADSMobileApplications";
            } else if (sortColumn.equalsIgnoreCase("DEVICE_MODEL") || sortColumn.equals("DEVICE_OS_VERSION") || sortColumn.equalsIgnoreCase("MAPP_STATUS")) {
               table = "ADSMobileRegistration";
            } else if (sortColumn.equalsIgnoreCase("DOMAINNAME")) {
               table = "AaaLogin";
            }

            sQuery.addSortColumn(new SortColumn(Column.getColumn(table, sortColumn), (Boolean)reportData.get("ASCENDING")));
         }

         dataSet = RelationalAPI.getInstance().executeQuery(sQuery, connection);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return dataSet;
   }

   public static SelectQuery getSQForPushRegisteredDevices(String usersTable, JSONObject reportData) {
      SelectQuery sQuery = new SelectQueryImpl(Table.getTable("ADSMobileRegistration"));

      try {
         String domainName = (String)reportData.get("DOMAIN_NAME");
         String searchString = (String)reportData.get("SEARCH_STRING");
         JSONArray ouList = reportData.optJSONArray("OU_LIST");
         String filter = (String)reportData.get("FILTER");
         sQuery.addJoin(new Join(Table.getTable("ADSMobileRegistration"), Table.getTable("AaaLogin"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         if (domainName != null) {
            sQuery.addJoin(new Join(Table.getTable("AaaLogin"), Table.getTable(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2));
         }

         sQuery.addJoin(
            new Join(Table.getTable("ADSMobileRegistration"), Table.getTable("ADSMobileApplications"), new String[]{"MAPP_ID"}, new String[]{"MAPP_ID"}, 2)
         );
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         if (ouList.length() > 0) {
            crit = crit.and(OUUtil.getOUCriteria(usersTable, ouList, reportData.optBoolean("INHERIT_CHILD_OUS", true)));
         }

         if (filter != null && !filter.equals("") && filter.equalsIgnoreCase("Android")) {
            crit = crit.and(new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_ID"), 1, 0, false));
         } else if (filter != null && !filter.equals("") && filter.equalsIgnoreCase("IOS")) {
            crit = crit.and(new Criteria(Column.getColumn("ADSMobileRegistration", "MAPP_ID"), 2, 0, false));
         }

         if (searchString != null && !searchString.equals("")) {
            crit = crit.and(getSearchCriteria(usersTable, searchString));
         }

         sQuery.setCriteria(crit);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return sQuery;
   }

   public static JSONObject deleteEnrolledDevice(JSONObject requestObj) throws Exception {
      JSONObject resultObj = new JSONObject();

      try {
         String deviceUniqueID = requestObj.optString("DEVICE_INSTALLATION_ID");
         if (deviceUniqueID != null) {
            addPushDisenrollAudit(deviceUniqueID, requestObj);
            PNEnrollmentHandler.removeOldTokenEntry(deviceUniqueID);
            MobileOneAuthHandler.disenrollForPushNotification(deviceUniqueID);
            resultObj.put("sSTATUS", "adssp.common.text.success_deleted");
         } else {
            resultObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         }
      } catch (Exception var3) {
         resultObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         var3.printStackTrace();
      }

      return resultObj;
   }

   public static void addPushDisenrollAudit(String deviceUniqueID, JSONObject requestObj) {
      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         Criteria removeCriteria = new Criteria(new Column("ADSMobileRegistration", "DEVICE_INSTALLATION_ID"), deviceUniqueID, 0);
         DataObject appRegdataObject = CommonUtil.getPersistence().get("ADSMobileRegistration", removeCriteria);
         if (!appRegdataObject.isEmpty()) {
            Iterator it = appRegdataObject.getRows("ADSMobileRegistration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               JSONObject jsonLog = new JSONObject();
               jsonLog.put("DEVICE_MODEL", (String)r.get("DEVICE_MODEL"));
               jsonLog.put("ACTION_NAME", rb.getString("adssp.reports.push_notify_rep.push_notification_enrollment"));
               DataObject obj = CommonUtil.getPersistence().get("AaaLogin", new Criteria(new Column("AaaLogin", "LOGIN_ID"), (Long)r.get("LOGIN_ID"), 0));
               Iterator it1 = obj.getRows("AaaLogin");

               while (it1.hasNext()) {
                  Row r1 = (Row)it1.next();
                  jsonLog.put("NAME", r1.get("NAME"));
                  jsonLog.put("DOMAIN_NAME", r1.get("DOMAINNAME"));
               }

               jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime(requestObj, null));
               jsonLog.put("STATUS", rb.getString("adssp.reports.push_notify_rep.push_notify_removed"));
               LogForwarderAPI.getInstance().sendMessage(jsonLog);
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   static class DisEnrollAction implements Callable<JSONObject> {
      private long selectedDisEnrollTypeArray;
      private String[] users;
      private String domainName;
      private Long loginID;
      private int startIndex;
      private int endIndex;
      private JSONObject disEnrollData;
      private boolean deleteLicense;

      public DisEnrollAction(
         JSONObject disEnrollData, String domainName, Long selectedEnrollmentTypes, String[] users, int start, int end, Long loginID, boolean deleteLicense
      ) {
         this.domainName = domainName;
         this.selectedDisEnrollTypeArray = selectedEnrollmentTypes;
         this.users = users;
         this.startIndex = start;
         this.endIndex = end;
         this.loginID = loginID;
         this.deleteLicense = deleteLicense;
         this.disEnrollData = disEnrollData;
      }

      public JSONObject call() throws Exception {
         JSONObject resultObj = new JSONObject();
         TransactionManager transactionManager = DataAccess.getTransactionManager();
         String[] usersToDisenroll = Arrays.copyOfRange(this.users, this.startIndex, this.endIndex);

         try {
            transactionManager.begin();
            DerivedColumn userIdsColumn = MFAUtil.getDerivedColumnForDisenrollment(this.domainName, usersToDisenroll, this.loginID);
            disEnrollListOfUsers(
               this.disEnrollData, this.domainName, this.selectedDisEnrollTypeArray, usersToDisenroll, userIdsColumn, this.loginID, this.deleteLicense
            );
            transactionManager.commit();
            resultObj.put("STATUS", "SUCCESS");
         } catch (Exception var5) {
            transactionManager.rollback();
            resultObj.put("STATUS", "FAILED").put("FAILED_USERS_COUNT", usersToDisenroll.length);
         }

         return resultObj;
      }

      private static void disEnrollListOfUsers(
         JSONObject disEnrollData,
         String domainName,
         Long selectedEnrollmentTypes,
         String[] userToDisenroll,
         DerivedColumn userIDColumn,
         Long loginID,
         boolean isDeleteLicense
      ) throws Exception {
         try {
            JSONObject authIDsVsAuthClassNames = MFAConfigurationHandler.getAuthenticatorDetails();
            long[] enrollmentTypeIds = CommonUtil.isADSSPDomain(domainName)
               ? (long[])EnrollmentReportHandler.SSP_ENROLLMENT_TYPE_IDS.clone()
               : (long[])EnrollmentReportHandler.ENROLLMENT_TYPE_IDS.clone();
            long[] enrollmentAuthIds = CommonUtil.isADSSPDomain(domainName)
               ? (long[])EnrollmentReportHandler.SSP_ENROLLMENT_AUTHENTICATORS_ID.clone()
               : (long[])EnrollmentReportHandler.ENROLLMENT_AUTHENTICATORS_ID.clone();
            disEnrollData.put("MFA_ENROLLMENT_AUDIT_TYPE_ID", MFAAudit.getMFAAuditTypeId("DisEnroll"));
            disEnrollData.put(
               "MFA_ENROLLMENT_MODULE_ID",
               MFAAudit.getMFAEnrollmentModuleId(disEnrollData.optString("DIS_ENROLL_MODULE_NAME"), MFAAudit.getMFAAccessEndPointID("PRODUCT"))
            );
            disEnrollData.put("MFA_ENROLLMENT_ACCESS_MODE_ID", MFAAudit.getMFAAccessModeId("Desktop"));
            disEnrollData.put("USERS_VS_ENROLLMENT_TYPE", EnrolledUsersReportUtil.getUsersEnrollmentTypeValue(userToDisenroll, domainName));

            for (int i = 1; i < enrollmentTypeIds.length; i++) {
               if ((enrollmentTypeIds[i] & selectedEnrollmentTypes) == enrollmentTypeIds[i]) {
                  String authenticatorClassName = authIDsVsAuthClassNames.optJSONObject(String.valueOf(enrollmentAuthIds[i])).optString("AUTHENTICATOR_CLASS");
                  MultiFactAuthenticatorInterface mfaObject = (MultiFactAuthenticatorInterface)Class.forName(authenticatorClassName)
                     .getConstructor(null)
                     .newInstance(null);
                  mfaObject.disEnroll(domainName, userToDisenroll, true, loginID, enrollmentTypeIds[i], disEnrollData);
               }
            }

            if (!isDeleteLicense) {
               if (selectedEnrollmentTypes.equals(2097150L)) {
                  EnrollmentReportHandler.updateEnrollmentTypeValue(
                     "SSPUserPropertyMap",
                     "ENROLLMENT_TYPE",
                     new Long(0L),
                     new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), userIDColumn, 8)
                  );
                  EnrollmentReportHandler.updateEnrollmentTypeValue(
                     "SSPUserPropertyMap", "REGISTRATION_STATUS", new Integer(0), new Criteria(Column.getColumn("SSPUserPropertyMap", "ENROLLMENT_TYPE"), 0, 0)
                  );
                  MFAUtil.clearMFATrustDetails(domainName, userToDisenroll, true);
                  MFAUtil.clearMFABackUpCodeDetails(domainName, userToDisenroll);
               } else {
                  EnrollmentReportHandler.updateDisEnrollmentValue(selectedEnrollmentTypes, "SSPUserPropertyMap", "ENROLLMENT_TYPE", userIDColumn);
               }

               OfflineMFAHandler.removeDisenrolledUserEnrollment(userIDColumn);
            }
         } catch (Exception var13) {
            EnrollmentReportHandler.logger.log(Level.SEVERE, "Exception in disEnrollListOfUsers method ", (Throwable)var13);
            throw new Exception("Exception in Disenroll Action.");
         }
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object call() throws Exception {
         return this.call();
      }
   }
}
