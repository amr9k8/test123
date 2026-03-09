package com.manageengine.adssp.server.reports;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.security.PasswordGenerator;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.mobile.pushnotification.SendPushNotification;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.RestrictUsersHandler;
import com.manageengine.adssp.server.admin.SecondaryAttributesHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.EnrollmentNotifyHandler;
import com.manageengine.adssp.server.configuration.SoonToExpireHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentConstants;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.api.RecordWriter;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.audit.MFAAuditConstants;
import com.manageengine.adssp.server.nativeapi.SelfServiceActionExecutor;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.reports.audit.BlockedUsersHistoryAuditReportHandler;
import com.manageengine.adssp.server.reports.audit.BlockedUsersReportHandler;
import com.manageengine.adssp.server.reports.audit.MFATrustReportHandler;
import com.manageengine.adssp.server.reports.audit.NotificationAuditQueue;
import com.manageengine.adssp.server.reports.enrollment.EnrollmentReportHandler;
import com.manageengine.adssp.server.reports.enrollment.FIDOCredentialsReportHandler;
import com.manageengine.adssp.server.reports.enrollment.OfflineMFAReportHandler;
import com.manageengine.adssp.server.reports.export.ReportExportUtil;
import com.manageengine.adssp.server.reports.export.ReportExporter;
import com.manageengine.adssp.server.reports.license.LicenseReportHandler;
import com.manageengine.adssp.server.reports.listener.AbstractListener;
import com.manageengine.adssp.server.reports.sqa.SecurityQAReportHandler;
import com.manageengine.adssp.server.reports.util.PasswordAgeUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.sms.SMSHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.FormatUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.NonADHandler;
import java.io.File;
import java.io.IOException;
import java.net.URLDecoder;
import java.sql.Connection;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.digest.DigestUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ReportHandler {
   private static final Logger LOGGER = Logger.getLogger(ReportHandler.class.getName());
   private static int[] reportIds = new int[]{1, 2, 3};
   public static final ArrayList<Integer> ADSSP_DOMAIN_AVAILABLE_REPORT_IDS = new ArrayList<>(Arrays.asList(131, 130, 104, 136, 134, 118, 110, 119));
   public static final ArrayList<Integer> ADSSP_DOMAIN_EXPORT_AVAILABLE_REPORT_IDS = new ArrayList<>(Arrays.asList(131, 130, 136, 134, 118, 120, 110, 119));
   public static final ArrayList<Integer> LOCAL_USER_AVAILABLE_REPORT_IDS = new ArrayList<>(Arrays.asList(131, 130, 104, 137, 134, 118, 110, 132));
   public static final ArrayList<Integer> LOCAL_USER_EXPORT_AVAILABLE_REPORT_IDS = new ArrayList<>(
      Arrays.asList(131, 130, 137, 134, 118, 120, 110, 132, 401, 116)
   );
   public static final String[] LOCAL_USER_NOT_AVAIL_FILTER_OPTIONS = new String[]{
      "adssp.mfa.module.reset_password",
      "adssp.mfa.module.unlock_account ",
      "adssp.mfa.module.adssp_login_mfa",
      "adssp.mfa.module.vpn_login_mfa",
      "adssp.mfa.module.owa_login_mfa",
      "adssp.mfa.module.sso_login_mfa",
      "adssp.mfa.module.unlock_account",
      "adssp.mfa.access_mode.mac_agent",
      "adssp.mfa.access_mode.linux_agent",
      "adssp.mfa.access_mode.ios_napp",
      "adssp.mfa.access_mode.android_napp",
      "adssp.mfa.access_mode.mobile_site",
      "adssp.mfa.access_mode.vpn_radiusapp",
      "adssp.mfa.module.mobile_site.dis_enrollment",
      "adssp.mfa.module.enrollment.self.dis_enrollment",
      "adssp.configuration.mfa.endpoint.vpn_mfa.arch_diag.label.primary_auth",
      "adssp.mfa.module.machine.rdp_client_mfa",
      "adssp.mfa.module.enrollment.self.enrollment"
   };
   public static final String[] LOCAL_USER_NOT_AVAILABLE_AUTH_LISTS = new String[]{
      "adssp.login.tfa.radius_heading",
      "adssp.enrollment.push_notification_auth.heading",
      "adssp.enrollment.finger_print_auth.heading",
      "adssp.enrollment.qr_code_auth.heading",
      "adssp.enrollment.totp_auth.heading",
      "adssp.enrollment.saml_idp_auth.heading",
      "adssp.enrollment.AD_questions",
      "adssp.domain_user.enrollment.smart_card.heading",
      "adssp.domain.enrollment.azure_nps_mfa.heading",
      "adssp.enrollment.fido_auth.heading",
      "adssp.domain_user.enrollment.yubikey_auth.heading"
   };
   public static final String[] FILTERS_OPTION_NOT_AVAIL_FOR_ADSSP = new String[]{
      "adssp.mfa.module.enrollment.csv_enrollment",
      "adssp.mfa.module.enrollment.db_enrollment",
      "adssp.mfa.module.reset_password",
      "adssp.mfa.module.unlock_account ",
      "adssp.mfa.module.machine_login_mfa",
      "adssp.mfa.module.vpn_login_mfa",
      "adssp.mfa.module.owa_login_mfa",
      "adssp.mfa.module.sso_login_mfa",
      "adssp.mfa.module.unlock_account",
      "adssp.mfa.access_mode.windows_agent",
      "adssp.mfa.access_mode.mac_agent",
      "adssp.mfa.access_mode.linux_agent",
      "adssp.mfa.access_mode.ios_napp",
      "adssp.mfa.access_mode.android_napp",
      "adssp.mfa.access_mode.mobile_site",
      "adssp.mfa.access_mode.vpn_radiusapp",
      "adssp.mfa.module.machine.uac_mfa",
      "adssp.mfa.module.machine.rdp_mfa",
      "adssp.mfa.module.machine.rdp_client_mfa",
      "adssp.mfa.module.machine.unlock_mfa"
   };
   public static final String[] ADSSP_NOT_AVAILABLE_AUTH_LISTS = new String[]{
      "adssp.login.tfa.radius_heading",
      "adssp.enrollment.push_notification_auth.heading",
      "adssp.enrollment.finger_print_auth.heading",
      "adssp.enrollment.qr_code_auth.heading",
      "adssp.enrollment.totp_auth.heading",
      "adssp.enrollment.saml_idp_auth.heading",
      "adssp.enrollment.AD_questions",
      "adssp.domain_user.enrollment.smart_card.heading",
      "adssp.domain.enrollment.azure_nps_mfa.heading"
   };
   public static final String[] MFA_TRUSTED_MACHINE_EXCLUDE_FITLERS = new String[]{
      "adssp.mfa.module.machine_login_mfa", "adssp.mfa.module.machine.uac_mfa", "adssp.mfa.module.machine.rdp_mfa", "adssp.mfa.module.machine.unlock_mfa"
   };
   private static final String OBJECT_GUID = "OBJECT_GUID";
   private static final String DISTINGUISHED_NAME = "DISTINGUISHED_NAME";

   public static JSONObject getReportData(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject reportData = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);
      HttpSession session = request.getSession();
      Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
      String reportcategory = getReportCategory(reportId);
      boolean setCommonProperties = true;
      String domainName = requestObject.optString("DOMAIN_NAME", "");
      boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
      boolean isInheritChildOUs = false;
      Long loginId = (Long)requestObject.opt("ADMP_SESSION_LOGIN_ID");
      if (domainName.isEmpty() || CommonUtil.isADDomain(domainName) && !DomainHandler.isDomainExist(domainName)) {
         domainName = DomainHandler.getDefaultDomain(loginId);
      }

      if (CommonUtil.isADDomain(domainName)) {
         isInheritChildOUs = isChildOUsInherited(loginId, (long)reportId.intValue(), domainName);
         reportData.put("DONT_INHERIT_OUS", !isInheritChildOUs);
         requestObject.put("DONT_INHERIT_OUS", !isInheritChildOUs);
      }

      if ("AuditReports".equalsIgnoreCase(reportcategory)) {
         if (112 == reportId) {
            reportData = BlockedUsersReportHandler.getBlockedUsersData(request, requestObject);
            setCommonProperties = false;
         } else if (AuditMgmtUtil.MFA_TRUST_REPORT_IDS.contains(String.valueOf(reportId))) {
            reportData = MFATrustReportHandler.getMFATrustUsersData(request, requestObject);
         } else if (120 == reportId) {
            reportData = BlockedUsersHistoryAuditReportHandler.getBlockedUserAuditData(requestObject, false);
         } else {
            if (106 == reportId && StringUtil.isEmpty(ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_STATE"))) {
               throw new Exception("adssp.login.permission_denied_contact_admin");
            }

            reportData = AuditReportHandler.getAuditData(requestObject, false);
         }
      } else if ("EnrollmentReports".equalsIgnoreCase(reportcategory)) {
         session.setAttribute("ENROLLMENT_REPORT_REQUEST_DATA", requestObject);
         if (107 == reportId) {
            reportData = LicenseReportHandler.getLicensedUsersData(request, requestObject, false);
            reportData.put("LICENSE_INFO", LicenseUtil.getLicenseInfo());
         } else if (109 == reportId) {
            if (!ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.SQA_REPORT)) {
               reportData.put("ERROR_MESSAGE", "adssp.common.text.no_data");
               LOGGER.log(Level.INFO, "Permission Denied to access the security question & answer report.");
            } else {
               reportData = SecurityQAReportHandler.getUsersSecurityQAData(request, requestObject, false);
            }
         } else if (116 == reportId) {
            reportData = OfflineMFAReportHandler.getDeviceEnrollmentData(request, requestObject, false);
         } else if (117 == reportId) {
            reportData = FIDOCredentialsReportHandler.handleReportAction(request, requestObject, false);
         } else {
            reportData = EnrollmentReportHandler.getEnrollmentData(request, requestObject, false);
            String generateAction = requestObject.optString("ACTION");
            if (generateAction.equalsIgnoreCase("getEnrolledUsersFromCsv")) {
               setCommonProperties = false;
            }
         }
      } else if ("AgentReports".equalsIgnoreCase(reportcategory)) {
         if (reportId != 403 && reportId != 404) {
            reportData = AgentReportHandler.getAgentReportData(requestObject, false);
         } else {
            reportData = AuditReportHandler.getAuditData(requestObject, false);
         }
      } else if ("ADReports".equalsIgnoreCase(reportcategory)) {
         reportData = generateADReports(request, requestObject);
      }

      reportData.put("REPORT_CATEGORY", reportcategory);
      reportData.put("DOMAIN_NAME", requestObject.optString("DOMAIN_NAME", ""));
      reportData.put("LOGGED_ON_USER_NAME", AuthUtil.getUserCredential().getLoginName());
      reportData.put("LOGIN_USER_DOMAIN_NAME", AuthUtil.getUserCredential().getDomainName());
      reportData.put("IS_LOCAL_USER_DOMAIN", isLocalUserDomain);
      setUIFields(request, reportId, reportcategory, reportData, requestObject);
      reportData.put("REPORT_DESCRIPTION", getReportDescription(reportId, requestObject));
      reportData.put("REPORT_ID", reportId);
      if (setCommonProperties) {
         setResponseObj(request, requestObject, reportData);
      }

      reportData.put("DONT_INHERIT_OUS", !isInheritChildOUs);
      return reportData;
   }

   public static void setResponseObj(HttpServletRequest request, JSONObject requestObj, JSONObject responseObj) {
      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         Long loginId = (Long)requestObj.opt("ADMP_SESSION_LOGIN_ID");
         String defaultDomainName = DomainHandler.getDefaultDomain(loginId);
         String selectedDomainName = StringUtil.isEmpty(requestObj.optString("DOMAIN_NAME")) ? defaultDomainName : requestObj.optString("DOMAIN_NAME");
         JSONArray configuredDomains = DomainHandler.getDomainListObject();
         if (requestObj.optBoolean("addSSPDomain", false)) {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            JSONObject domainProp = new JSONObject();
            domainProp.put("CLIENT_VALUE", rb.getString("adssp.common.text.adssp_authentication"));
            domainProp.put("SERVER_VALUE", "ADSelfService Plus Authentication");
            domainProp.put("DOMAIN_NAME", "ADSelfService Plus Authentication");
            domainProp.put("IS_DEFAULT_DOMAIN", "false");
            domainProp.put("DEFAULT_NAMING_CONTEXT", "ADSelfService Plus Authentication");
            configuredDomains.put(domainProp);
         }

         if (requestObj.optBoolean("addLocalUserDomain")) {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            JSONObject domainProp = new JSONObject();
            domainProp.put("CLIENT_VALUE", rb.getString("adssp.common.text.adssp.local_user_authentication"));
            domainProp.put("SERVER_VALUE", "localusers.domain");
            domainProp.put("DOMAIN_NAME", "localusers.domain");
            domainProp.put("IS_DEFAULT_DOMAIN", "false");
            domainProp.put("DEFAULT_NAMING_CONTEXT", "localusers.domain");
            configuredDomains.put(domainProp);
         }

         responseObj.put("CONFIGURED_DOMAINS", configuredDomains);
         responseObj.put("EXPORT_SETTINGS", ReportExportUtil.getExportSettings("", reportId));
         responseObj.put(
            "SELECTED_DOMAIN_OUS_PROPS",
            RestrictUsersHandler.setSelectedOus(loginId, requestObj.getInt("REPORT_ID"), DomainHandler.getDomainListObject(selectedDomainName))
         );
         responseObj.put("IS_MAIL_CONFIGURED", MailHandler.isMailConfigured());
         String domainName = request.getParameter("DOMAIN_NAME") != null ? request.getParameter("DOMAIN_NAME") : "";
         if (domainName.isEmpty() || CommonUtil.isADDomain(domainName) && !DomainHandler.isDomainExist(domainName)) {
            domainName = DomainHandler.getDefaultDomainName();
         }

         responseObj.put("SELECTED_DOMAIN", domainName);
         responseObj.put(
            "SELECTED_DOMAIN_DN",
            DomainHandler.getDomainData(
               "DOMAIN_NAME",
               request.getParameter("DOMAIN_NAME") != null && !request.getParameter("DOMAIN_NAME").equals("")
                  ? request.getParameter("DOMAIN_NAME")
                  : defaultDomainName,
               "DEFAULT_NAMING_CONTEXT"
            )
         );
         responseObj.put("DEFAULT_DOMAIN", defaultDomainName);
         responseObj.put("DEFAULT_DOMAIN_DN", DomainHandler.getDomainData("DOMAIN_NAME", defaultDomainName, "DEFAULT_NAMING_CONTEXT"));
         JSONObject mailSettings = MailHandler.getMailSettings();
         String adminMail = "";
         if (mailSettings.has("ADMIN_MAIL_ID")) {
            adminMail = mailSettings.optString("ADMIN_MAIL_ID", null);
         }

         responseObj.put("ADMIN_MAIL_ID", adminMail);
         responseObj.put("STORAGE_PATH", FileUtil.maskInstallationDirectory(FileUtil.getFolderPath("audit-data")));
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in setResponseObj method :: " + var11.getMessage(), (Throwable)var11);
      }
   }

   private static JSONObject generateADReports(HttpServletRequest request, JSONObject requestObj) throws ServletException, IOException {
      JSONObject responseObj = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         String domainName = requestObj.optString("DOMAIN_NAME", "");
         if (domainName.equalsIgnoreCase("")) {
            domainName = DomainHandler.getDefaultDomain();
         }

         Integer reportId = Integer.parseInt(requestObj.optString("REPORT_ID", null));
         Integer previousReportId = (Integer)session.getAttribute("previousReportId");
         String previousDomainName = (String)session.getAttribute("previousDomainName");
         String action = requestObj.optString("ACTION", null) != null ? requestObj.optString("ACTION", null) : "";
         Long generationId = 0L;
         Long time = 0L;
         ReportUtil.setReportOUMapping(requestObj, loginId, domainName);
         String domainDN = DomainUtil.getDomainData(requestObj.optString("DOMAIN_NAME", null), "DEFAULT_NAMING_CONTEXT");
         String[] domainsDN = new String[]{domainDN};
         JSONObject domains = DomainHandler.getDomainsAndOUs(loginId, true, domainName);
         requestObj.put("dnDomainNameMap", domains.get("dnDomainNameMap"));
         requestObj.put("domains", domainsDN);
         if (reportId != null && reportId != 0) {
            try {
               if (previousReportId != null && !reportId.equals(previousReportId) || previousDomainName != null && !domainName.equals(previousDomainName)) {
                  initializeListener(request);
               }

               AbstractListener listener = (AbstractListener)request.getSession().getAttribute("REPORT_LISTENER");
               if ("GENERATE".equalsIgnoreCase(action)) {
                  if (!"".equals(request.getParameter("GENERATION_ID"))) {
                     listener.setGenerationId(request);
                  } else {
                     listener = initializeListener(request);
                     listener.start(reportId, request, requestObj);
                  }

                  responseObj.put("GENERATION_ID", listener.getGenerationId());
                  responseObj.put("IS_GENERATING", !listener.isCompletedAction());
               } else if (listener != null && "STOP".equalsIgnoreCase(action)) {
                  listener.setGenerationId(request);
                  listener.stop(request);
                  responseObj.put("IS_GENERATING", false);
               } else if (listener == null && action.equalsIgnoreCase("")) {
                  listener = initializeListener(request);
               }

               if (listener.getGenerationId() != null) {
                  generationId = listener.getGenerationId();
                  ArrayList attributeList = ReportAttributeHandler.getInstance().getViewColumn(reportId);
                  String nextAction = "showList";
                  listener.setReportRows(request, requestObj, attributeList, nextAction);
                  if (request.getAttribute("errorMsg") != null) {
                     responseObj.put("ERROR_MESSAGE", request.getAttribute("errorMsg"));
                  }

                  responseObj.put("RESULTLIST", request.getAttribute("RESULT") != null ? (ArrayList)request.getAttribute("RESULT") : new ArrayList());
                  responseObj.put(
                     "TOTALCOUNT",
                     !listener.isCompletedAction()
                        ? listener.getResultCount()
                        : (request.getAttribute("RECORDS_COUNT") != null ? request.getAttribute("RECORDS_COUNT") : 0)
                  );
                  JSONArray columnList = new JSONArray(attributeList);
                  ReportUtil.setSearchCriteriaInColumnList(requestObj.optString("SEARCH_CRITERIA"), columnList);
                  responseObj.put("COLUMN_LIST", columnList);
                  int sortColAttId = -1;
                  if (requestObj.has("SORT_COLUMN_ATTRIB_ID") && Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null)) != -1) {
                     sortColAttId = Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null));
                  } else {
                     JSONObject defSortObj = listener.getDefaultSortingObj(attributeList);
                     sortColAttId = Integer.parseInt(defSortObj.optString("ATTRIB_ID", null));
                  }

                  responseObj.put("SORT_COLUMN_ATTRIB_ID", sortColAttId);
                  Row r = getGeneratedReportDetails(generationId, loginId);
                  time = (Long)r.get("CREATION_TIME");
                  String genTime = CommonUtil.getLocalizedString(TimeZoneUtil.getTimeInCustomFormat(time, requestObj));
                  responseObj.put("GENERATED_TIME", genTime);
                  responseObj.put("INPUT_PARAMS", getReportParams(listener.getGenerationId()));
                  session.setAttribute("REPORT_BEAN", requestObj);
               }

               session.setAttribute("previousReportId", reportId);
               session.setAttribute("previousDomainName", domainName);
            } catch (Exception var22) {
               LOGGER.log(Level.SEVERE, "Exception in generateADReports method :: " + var22.getMessage(), (Throwable)var22);
            }
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception in generateADReports method :: " + var23.getMessage(), (Throwable)var23);
      }

      return responseObj;
   }

   public static void executeAuditReport(JSONObject props) {
      try {
         Boolean isRepAvail = false;
         JSONObject inputs = props.optJSONObject("inputParams");
         JSONArray reportIds = (JSONArray)props.get("SCHEDULED_REPORT_IDS");

         for (int i = 0; i < reportIds.length(); i++) {
            int reportId = reportIds.optInt(i);
            String reportcategory = getReportCategory(reportId);
            if (reportcategory.equalsIgnoreCase("AuditReports") || "AgentReports".equalsIgnoreCase(reportcategory)) {
               props.put("REPORT_ID", String.valueOf(reportId));
               ReportSchedulerHandler.setInputParams(String.valueOf(reportId), inputs, props);
               if (!AuditMgmtUtil.MFA_TRUST_REPORT_IDS.contains(String.valueOf(reportId))
                  && !LogonAgentConstants.AGENT_INSTALLATION_REPORT_IDS.contains(String.valueOf(reportId))) {
                  JSONObject periods = SchedulerUtil.getDurationPeriod((String)inputs.get("AUDIT_DAYS"));
                  props.put("FROM_TIME", periods.get("FROM_TIME"));
                  props.put("TO_TIME", periods.get("TO_TIME"));
               }

               if (AuditMgmtUtil.USER_ATTEMPTS_IDS.contains(Integer.valueOf(reportId).toString())) {
                  ReportTaskInterface listener = getListener(reportId);
                  Boolean isRepExported = listener.exportSSPReports(props);
                  if (!isRepAvail) {
                     isRepAvail = isRepExported;
                  }

                  listener.shutDownQueue();
               } else {
                  JSONObject domains = props.getJSONObject("DOMAIN_VS_OUS");
                  Iterator itr = domains.keys();

                  while (itr.hasNext()) {
                     String domainName = (String)itr.next();
                     ArrayList conList = (ArrayList)domains.get(domainName);
                     props.put("DOMAIN_NAME", domainName);
                     props.put("OU_LIST", conList);
                     props.put(
                        "INHERIT_CHILD_OUS",
                        !props.has("DOMAIN_VS_DONT_INHERIT_OUS") || !JSONUtil.hasObject(props.getJSONArray("DOMAIN_VS_DONT_INHERIT_OUS"), domainName)
                     );
                     ReportTaskInterface listener = getListener(reportId);
                     Boolean isRepExported = listener.exportSSPReports(props);
                     if (!isRepAvail) {
                        isRepAvail = isRepExported;
                     }

                     listener.shutDownQueue();
                  }
               }
            }
         }

         if (isRepAvail) {
            props.put("IS_REPORT_AVAILABLE", isRepAvail);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in executeAuditReport method :: " + var13.getMessage(), (Throwable)var13);
      }
   }

   public static void executeLogonAgentScheduleAuditReport(JSONObject props) {
      try {
         Boolean isRepAvail = false;
         JSONArray reportIds = (JSONArray)props.get("SCHEDULED_REPORT_IDS");

         for (int i = 0; i < reportIds.length(); i++) {
            int reportId = (Integer)reportIds.get(i);
            props.put("REPORT_ID", Integer.valueOf(reportId).toString());
            ReportTaskInterface listener = getListener(reportId);
            Boolean isRepExported = listener.exportSSPReports(props);
            if (!isRepAvail) {
               isRepAvail = isRepExported;
            }

            listener.shutDownQueue();
         }

         if (isRepAvail) {
            props.put("IS_REPORT_AVAILABLE", isRepAvail);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in executeLogonAgentScheduleAuditReport method :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static void executeEnrollReport(JSONObject props) {
      try {
         Boolean isRepAvail = false;
         JSONObject inputs = (JSONObject)props.get("inputParams");
         JSONArray reportIds = (JSONArray)props.get("SCHEDULED_REPORT_IDS");

         for (int i = 0; i < reportIds.length(); i++) {
            int reportId = (Integer)reportIds.get(i);
            String reportcategory = getReportCategory(reportId);
            if (reportcategory.equalsIgnoreCase("EnrollmentReports")) {
               Long loginId = props.getLong("LOGIN_ID");
               if (reportId == 109 && !ADSSPRoleHandler.isDefaultAdmin(loginId)) {
                  ArrayList adsspRoles = TechnicianUtil.getRolesForId(loginId);
                  ArrayList actions = TechnicianUtil.getActionIdsOfRoles(adsspRoles);
                  if (!actions.contains(TechnicianHandler.SQA_REPORT)) {
                     continue;
                  }
               }

               ReportSchedulerHandler.setInputParams(String.valueOf(reportId), inputs, props);
               props.put("REPORT_ID", Integer.valueOf(reportId).toString());
               if ("104".equals(Integer.toString(reportId))) {
                  props.put("SELECT_FULLY_ENROLLED_USERS", true);
                  props.put("SELECT_PARTIALLY_ENROLLED_USERS", true);
               }

               JSONObject domains = props.getJSONObject("DOMAIN_VS_OUS");
               Iterator itr = domains.keys();

               while (itr.hasNext()) {
                  String domainName = (String)itr.next();
                  ArrayList conList = (ArrayList)domains.get(domainName);
                  props.put("DOMAIN_NAME", domainName);
                  props.put("OU_LIST", conList);
                  ReportTaskInterface listener = getListener(reportId);
                  Boolean isRepExported = listener.exportSSPReports(props);
                  if (!isRepAvail) {
                     isRepAvail = isRepExported;
                  }

                  listener.shutDownQueue();
               }
            }
         }

         if (isRepAvail) {
            props.put("IS_REPORT_AVAILABLE", isRepAvail);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception in executeEnrollReport method :: " + var14.getMessage(), (Throwable)var14);
      }
   }

   public static void executeDomainReports(String domain, Long loginId) {
      executeDomainReports(domain, loginId, reportIds);
   }

   public static void executeDomainReports(String domain, Long loginId, int[] reportIds) {
      try {
         JSONObject props = new JSONObject();
         props.put("SCHEDULE_ID", new Long(-1L));
         ArrayList repIds = new ArrayList();

         for (int rId : reportIds) {
            repIds.add(rId);
         }

         props.put("SCHEDULED_REPORT_IDS", repIds);
         JSONObject domains = DomainUtil.getContainersForExecuteReport(domain);
         props.putOpt("DOMAIN_VS_OUS", domains);
         Hashtable inputs = new Hashtable();
         inputs.put("UpdateDashBoard", "true");
         props.put("inputParams", inputs);
         executeReport(props);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in executeDomainReports method :: " + var9.getMessage(), (Throwable)var9);
      }
   }

   private static ReportTaskInterface getListener(int reportId) {
      ReportTaskInterface listener = null;

      try {
         DataObject obj = getReportDetails(reportId);
         Row r = obj.getFirstRow("ADSMReports");
         String className = (String)r.get("CLASS_NAME");
         String reportName = (String)r.get("REPORT_NAME");
         Class classToInvoke = Class.forName(className.trim());
         listener = (ReportTaskInterface)classToInvoke.newInstance();
         listener.init(r);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getListener method :: " + var7.getMessage(), (Throwable)var7);
      }

      return listener;
   }

   public static AbstractListener initializeListener(HttpServletRequest request) throws Exception {
      try {
         Integer reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         DataObject dO = getReportDetails(reportId);
         Row row = dO.getFirstRow("ADSMReports");
         String className = (String)row.get("CLASS_NAME");
         Class classToInvoke = Class.forName(className.trim());
         AbstractListener listener = (AbstractListener)classToInvoke.newInstance();
         listener.init(request, row);
         request.getSession().setAttribute("REPORT_LISTENER", listener);
         return listener;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in initializeListener method :: " + var7.getMessage(), (Throwable)var7);
         return null;
      }
   }

   public static JSONArray getPreviousAttempts(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject(request.getParameter("RECORD_DATA"));
      String reportId = String.valueOf(request.getParameter("REPORT_ID"));
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      if (loginId != null) {
         requestObject.put("ADMP_SESSION_LOGIN_ID", loginId);
      }

      Locale locale = ResourceBundleMgr.getInstance().getClientLocale(request);
      requestObject.put("LOCALE", locale);
      String reportType = AuditReportHandler.getAuditCategoryType(reportId);
      if (reportType.equalsIgnoreCase("")) {
         return new JSONArray();
      } else {
         Properties moreRowProps = new Properties();
         if ("USER_ATTEMPTS".equalsIgnoreCase(reportType)) {
            moreRowProps.put("LOGIN_NAME", StringUtil.htmlUnescape(requestObject.optString("LOGIN_NAME")));
            moreRowProps.put("DOMAIN_NAME", requestObject.optString("DOMAIN_NAME"));
            moreRowProps.put("HOST", requestObject.optString("HOST"));
            moreRowProps.put("IP", requestObject.optString("IP"));
            moreRowProps.put("AUDIT_TYPE", requestObject.optString("TYPE"));
            moreRowProps.put("POLICY_NAME", requestObject.optString("POLICY_NAME"));
            moreRowProps.put("CA_RULE_NAME", requestObject.optString("CA_RULE_NAME"));
         } else if (reportType.equalsIgnoreCase("NOTIFICATION")) {
            moreRowProps.put("ACTION_NAME", requestObject.optString("ACTION_NAME"));
            moreRowProps.put("NOTIFICATION_TYPE", requestObject.optString("NOTIFICATION_TYPE"));
            moreRowProps.put("NAME", StringUtil.htmlUnescape(requestObject.optString("NAME")));
            moreRowProps.put("DOMAIN_NAME", requestObject.optString("DOMAIN_NAME"));
            String scheduleName = requestObject.optString("SCHEDULE_NAME");
            String notificationCategory = requestObject.optString("NOTIFICATION_CATEGORY");
            moreRowProps.put("SCHEDULE_NAME", "-".equalsIgnoreCase(scheduleName) ? "" : scheduleName);
            moreRowProps.put("NOTIFICATION_CATEGORY", "-".equalsIgnoreCase(notificationCategory) ? "" : notificationCategory);
         } else if ("MFA_ENROLLMENT".equalsIgnoreCase(reportType) || "MFA_USAGE".equalsIgnoreCase(reportType)) {
            moreRowProps.put("NAME", requestObject.optString("NAME"));
            moreRowProps.put("ACCESS_HOST_NAME", requestObject.optString("ACCESS_HOST_NAME"));
            moreRowProps.put("ACCESS_IP", requestObject.optString("ACCESS_IP", ""));
            moreRowProps.put("AUTHENTICATOR_CONFIG_NAME", requestObject.optString("AUTHENTICATOR_CONFIG_NAME"));
            moreRowProps.put("ACCESS_MODE_DISPLAY_NAME", requestObject.optString("ACCESS_MODE_DISPLAY_NAME"));
            moreRowProps.put("MODULE_DISPLAY_NAME", requestObject.optString("MODULE_DISPLAY_NAME"));
         } else if (reportType.equalsIgnoreCase("APPLICATION_ACCESS")) {
            moreRowProps.put("NAME", requestObject.optString("NAME"));
            moreRowProps.put("POLICY_NAME", requestObject.optString("POLICY_NAME"));
            moreRowProps.put("APPLICATION_NAME", requestObject.optString("APPLICATION_NAME"));
            moreRowProps.put("HOST", requestObject.optString("HOST"));
            moreRowProps.put("MODULE", requestObject.optString("MODULE"));
            moreRowProps.put("IS_IDP_INITIATED", requestObject.optString("IS_IDP_INITIATED").equalsIgnoreCase("idm.iamapps.custom.saml.idp_sso"));
            moreRowProps.put("IP", requestObject.optString("IP"));
         } else if (reportType.equalsIgnoreCase("USER_PROVISIONING")) {
            moreRowProps.put("NAME", requestObject.optString("NAME"));
            moreRowProps.put("POLICY_NAME", requestObject.optString("POLICY_NAME"));
            moreRowProps.put("APPLICATION_NAME", requestObject.optString("APPLICATION_NAME"));
            moreRowProps.put("HOST", requestObject.optString("HOST"));
            moreRowProps.put("IP", requestObject.optString("IP"));
         } else {
            if (reportType.equalsIgnoreCase("BLOCKED_USERS_HISTORY")) {
               return BlockedUsersHistoryAuditReportHandler.getPreviousAttempts(requestObject);
            }

            moreRowProps.put("LOGIN_ID", requestObject.optString("LOGIN_ID"));
            moreRowProps.put("USER_ID", requestObject.optString("USER_ID"));
            moreRowProps.put("HOST", requestObject.optString("HOST"));
            moreRowProps.put("IP", requestObject.optString("IP"));
            moreRowProps.put("AUDIT_TYPE", requestObject.optString("TYPE"));
         }

         return AuditReportHandler.getPreviousAttempts(moreRowProps, reportType, requestObject);
      }
   }

   public static void updateUserVsReportOUMapping(Long loginId, int reportId, JSONObject domainOUList, boolean inheritChildOu) {
      try {
         String tableName = "SSPReportOUMapping";
         ArrayList domains = new ArrayList();
         if (reportId > 300 && reportId <= 309) {
            reportId = 306;
         }

         DataObject dataObj = DBUtil.getPersistence().constructDataObject();
         Iterator<String> keys = domainOUList.keys();
         String domainName = null;

         while (keys.hasNext()) {
            String key = keys.next();
            domainName = key;
            domains.add(key);
            JSONObject domainSelectedOus = domainOUList.getJSONObject(key);
            JSONArray ouArray = domainSelectedOus.optJSONArray("OU_DN_LIST");
            ArrayList ouList = CommonUtil.jsonArrayToArrayList(ouArray);

            for (String ouDN : new HashSet(ouList)) {
               Row r = new Row(tableName);
               r.set("LOGIN_ID", loginId);
               r.set("REPORT_ID", reportId);
               r.set("DOMAIN_NAME", key);
               r.set("OU_DN", ouDN);
               r.set("OU_DN_HASH", DigestUtils.sha512Hex(ouDN));
               dataObj.addRow(r);
            }
         }

         Criteria c = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domains.toArray(new String[domains.size()]), 8);
         c = c.and(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         c = c.and(Column.getColumn(tableName, "REPORT_ID"), reportId, 0);
         LOGGER.log(Level.FINE, "Deleting rows with Criteria : " + c);
         DBUtil.getPersistence().delete(c);
         DBUtil.getPersistence().update(dataObj);
         updateReportOUInheritMapping(loginId, (long)reportId, domainName, inheritChildOu);
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception occurred in updateUserVsReportOUMapping method :", (Throwable)var17);
      }
   }

   public static void removeUserVsReportOUMapping(Long loginId, int reportId, String domainName, String toBeRemoveOUDN, boolean removeAll) {
      try {
         String tableName = "SSPReportOUMapping";
         if (reportId > 300 && reportId < 309) {
            reportId = 306;
         }

         Criteria c = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         c = c.and(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         c = c.and(Column.getColumn(tableName, "REPORT_ID"), reportId, 0);
         if (!removeAll) {
            c = c.and(Column.getColumn(tableName, "OU_DN"), toBeRemoveOUDN, 0);
         }

         LOGGER.log(Level.FINE, "Deleting rows with Criteria : " + c);
         DBUtil.getPersistence().delete(c);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in removeUserVsReportOUMapping method :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static JSONObject getReportDomainOus(int reportId, JSONArray configuredDomains) {
      JSONObject selectedDomainOus = new JSONObject();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();

         for (int i = 0; i < configuredDomains.length(); i++) {
            JSONObject domainProp = configuredDomains.getJSONObject(i);
            String domainName = domainProp.optString("DOMAIN_NAME", null);
            HashMap<String, String> ouListMap = getUserVsReportOUMapping(loginId, reportId, domainName);
            if (!ouListMap.isEmpty()) {
               selectedDomainOus.put(domainName, ouListMap.values());
            } else {
               selectedDomainOus.put(domainName, new ArrayList());
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getReportDomainOus method :: " + var8.getMessage(), (Throwable)var8);
      }

      return selectedDomainOus;
   }

   public static HashMap<String, String> getUserVsReportOUMapping(Long loginId, int reportId, String domainName) {
      LinkedHashMap<String, String> ouMap = new LinkedHashMap<>();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         if (reportId > 300 && reportId < 305) {
            reportId = 306;
         }

         String tableName = "SSPReportOUMapping";
         SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
         Join join = new Join(
            Table.getTable(tableName),
            Table.getTable("ADSMOUDetails"),
            new String[]{"OU_DN", "DOMAIN_NAME"},
            new String[]{"DISTINGUISHED_NAME", "DOMAIN_NAME"},
            2
         );
         query.addJoin(join);
         Criteria c = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         c = c.and(Column.getColumn(tableName, "LOGIN_ID"), loginId, 0);
         c = c.and(Column.getColumn(tableName, "REPORT_ID"), reportId, 0);
         query.setCriteria(c);
         query.addSelectColumn(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"));
         query.addSelectColumn(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSMOUDetails", "CANONICAL_NAME"), true));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            ouMap.put((String)dataSet.getValue("OBJECT_GUID"), (String)dataSet.getValue("DISTINGUISHED_NAME"));
         }

         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSMDomainGeneralDetails"));
         join = new Join(Table.getTable("ADSMDomainGeneralDetails"), Table.getTable(tableName), new String[]{"DISTINGUISHED_NAME"}, new String[]{"OU_DN"}, 2);
         selectQuery.addJoin(join);
         selectQuery.setCriteria(c);
         selectQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "OBJECT_GUID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMDomainGeneralDetails", "DISTINGUISHED_NAME"));
         DataObject dataObject = DBUtil.getPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMDomainGeneralDetails");
            ouMap.put((String)row.get("OBJECT_GUID"), (String)row.get("DISTINGUISHED_NAME"));
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getUserVsReportOUMapping method :: " + var17.getMessage(), (Throwable)var17);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return ouMap;
   }

   public static Hashtable executeReport(JSONObject props) {
      Hashtable result = new Hashtable();

      try {
         Boolean isRepAvail = false;
         JSONObject mgrPrevProp = new JSONObject();
         JSONArray reportIds = props.getJSONArray("SCHEDULED_REPORT_IDS");
         Long scheduleId = (Long)props.get("SCHEDULE_ID");
         JSONObject inputs = props.getJSONObject("inputParams");
         String filePath = props.optString("STORAGE_PATH");
         boolean isDashUpdater = inputs == null || inputs.has("UpdateDashBoard") && "true".equals(inputs.get("UpdateDashBoard"));
         String fileFormat = "";
         String attachType = "";
         JSONObject jsonObj = new JSONObject();
         jsonObj.put("1", "com.manageengine.adssp.server.reports.listener.LockedOutUsersListener");
         jsonObj.put("2", "com.manageengine.adssp.server.reports.listener.SoonToPasswordExpireListener");
         jsonObj.put("3", "com.manageengine.adssp.server.reports.listener.PwdExpiredUsersListener");
         jsonObj.put("4", "com.manageengine.adssp.server.reports.listener.SoonToExpireListener");
         jsonObj.put("5", "com.manageengine.adssp.server.reports.listener.ExpiredUsersListener");
         String notifyAdmin = inputs.optString("NOTIFY_ADMIN", null);
         if (notifyAdmin == null) {
            notifyAdmin = props.has("NOTIFY_ADMIN") ? props.optString("NOTIFY_ADMIN", null) : "false";
         }

         String notifyManager = inputs.optString("NOTIFY_MANAGER", null);
         if (notifyManager == null) {
            notifyManager = props.has("NOTIFY_MANAGER") ? props.optString("NOTIFY_MANAGER", null) : "false";
         }

         String uuid = UUID.randomUUID().toString();
         props.put("UNIQUE_GENERATION_ID", uuid);
         String dir = props.has("DIRECTORY_PATH") ? props.optString("DIRECTORY_PATH", "") : "";
         ArrayList repNames = new ArrayList();

         for (int i = 0; i < reportIds.length(); i++) {
            int reportId = (Integer)reportIds.get(i);
            JSONArray domainList = props.optJSONArray("SCHEDULED_DOMAINS");
            JSONObject domainVsOus = props.optJSONObject("DOMAIN_VS_OUS");
            JSONObject domainVsGroups = props.optJSONObject("DOMAIN_VS_GROUPS");
            JSONObject domainVsComputers = props.optJSONObject("DOMAIN_VS_COMPDETAILS");
            JSONArray domainVsDontInheritOUs = props.optJSONArray("DOMAIN_VS_DONT_INHERIT_OUS");
            if (props.has("notifyMgrProps")) {
               props.remove("notifyMgrProps");
            }

            ReportSchedulerHandler.setInputParams(String.valueOf(reportId), inputs, props);
            DataObject obj = getReportDetails(reportId);
            Row r = obj.getFirstRow("ADSMReports");
            String className = (String)r.get("CLASS_NAME");
            Boolean isFreeTool = LicenseUtil.isFreeToolModule();
            if (isFreeTool) {
               String repId = Integer.toString(reportId);
               className = jsonObj.optString(repId, null);
            }

            String reportName = (String)r.get("REPORT_NAME");
            Class classToInvoke = Class.forName(className.trim());
            ReportTaskInterface listener = (ReportTaskInterface)classToInvoke.newInstance();
            listener.init(r);
            repNames.add(reportName);
            if (domainList == null || domainList.length() == 0) {
               domainList = new JSONArray();
               Iterator it = domainVsOus.keys();

               while (it.hasNext()) {
                  domainList.put((String)it.next());
               }
            }

            for (int k = 0; k < domainList.length(); k++) {
               String domainDN = "";
               String domainName = domainList.getString(k);
               if (isDashUpdater) {
                  domainDN = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DEFAULT_NAMING_CONTEXT");
               }

               if (!"dnDomainNameMap".equals(domainName)) {
                  JSONObject dnDomainNameMap = new JSONObject();
                  ArrayList conList = new ArrayList();
                  if (domainVsOus != null && domainVsOus.has(domainName)) {
                     conList = (ArrayList)domainVsOus.opt(domainName);
                  }

                  if (domainVsGroups != null && domainVsGroups.has(domainName)) {
                     ArrayList itemList = (ArrayList)domainVsGroups.get(domainName);
                     if ("".equals(domainDN)) {
                        domainDN = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DEFAULT_NAMING_CONTEXT");
                     }

                     List<String> grpDNList = new ArrayList<>();
                     String table = DomainUtil.getDomainGroupTableName(domainName);
                     Criteria crit = new Criteria(Column.getColumn(table, "OBJECT_GUID"), itemList.toArray(new String[itemList.size()]), 8);
                     DataObject grpDO = DBUtil.getPersistence().get(table, crit);
                     if (!grpDO.isEmpty()) {
                        grpDNList = new ArrayList<>();
                        Iterator grpIterator = grpDO.getRows(table);

                        while (grpIterator.hasNext()) {
                           Row grpRow = (Row)grpIterator.next();
                           grpDNList.add((String)grpRow.get("DN_STRING"));
                        }
                     }

                     if (grpDNList.size() > 0) {
                        conList.add("memberOf");
                        dnDomainNameMap.put(domainDN, domainName);
                        Properties grpProps = new Properties();
                        grpProps.setProperty("containerDN", domainDN);
                        grpProps.put("filterValues", grpDNList);
                        Properties searchFilters = new Properties();
                        searchFilters.put("memberOf", grpProps);
                        inputs.put("searchFilters", searchFilters);
                     }
                  }

                  if (isDashUpdater || conList.size() == 1 && conList.contains(domainDN)) {
                     HashMap<String, String> techOuListMap = getUserVsReportOUMapping(1L, reportId, domainName);
                     if (!techOuListMap.isEmpty()) {
                        ArrayList<String> techOuList = new ArrayList<>(techOuListMap.values());
                        ArrayList cloneConList = new ArrayList();
                        cloneConList.addAll(conList);
                        conList.clear();
                        conList.addAll(techOuList);
                        domainVsOus.putOpt(domainName, cloneConList);
                     }
                  }

                  if (domainVsComputers != null && domainVsComputers.has(domainName)) {
                     ArrayList detailsList = (ArrayList)domainVsComputers.get(domainName);
                     if (detailsList != null) {
                        List<String> compList = new ArrayList<>();

                        for (int m = 0; m < detailsList.size(); m++) {
                           JSONObject compDetail = (JSONObject)detailsList.get(m);
                           compList.add(compDetail.optString("OBJECT_NAME", null));
                        }

                        inputs.put("COMPUTER_LIST", compList);
                     }
                  } else {
                     inputs.put("COMPUTER_LIST", new ArrayList());
                  }

                  for (int j = 0; j < conList.size(); j++) {
                     dnDomainNameMap.put((String)conList.get(j), domainName);
                  }

                  if (domainVsDontInheritOUs != null && domainVsDontInheritOUs.length() > 0) {
                     inputs.put("DOMAIN_VS_DONT_INHERIT_OUS", domainVsDontInheritOUs);
                  }

                  inputs.put("REPORT_NAME", reportName);
                  inputs.put("DOMAIN_NAME", domainName);
                  listener.executeTask(conList, dnDomainNameMap, inputs);
                  Long generationId = listener.getGenerationId();
                  ArrayList guidList = listener.getGuidList();
                  Integer resultCount = listener.getResultCount();
                  if (isDashUpdater) {
                     String statusMsg = listener.getErrorMessage() != null ? listener.getErrorMessage() : "adssp.admin.schedulelist.column.status_msg_success";
                     if (scheduleId != -1L) {
                        SchedulerHandler.updateScheduleStatus(domainName, scheduleId, statusMsg);
                     }

                     if (resultCount != -1) {
                        updateResultCount(domainName, reportName, resultCount, generationId);
                     }
                  }

                  Hashtable statusProps = new Hashtable();
                  if (props.has("NOTIFY_USERS") && "true".equals(props.get("NOTIFY_USERS"))) {
                     props.put(
                        "ACTION_NAME",
                        reportName.equals("adssp.xml.reports.soon_to_expire_pwd")
                           ? "adssp.reports.audit_report.notification_delivery_report.password_expire_notificaiton"
                           : (
                              reportName.equals("adssp.xml.reports.pwd_expired")
                                 ? "adssp.reports.audit_report.notification_delivery_report.password_expired_notificaiton"
                                 : (
                                    reportName.equals("adssp.xml.reports.soon_to_expire_acc")
                                       ? "adssp.reports.audit_report.notification_delivery_report.account_expire_notificaiton"
                                       : "adssp.reports.audit_report.notification_delivery_report.account_expired_notification"
                                 )
                           )
                     );
                     props.put(
                        "MANAGER_ACTION_NAME",
                        reportName.equals("adssp.xml.reports.soon_to_expire_pwd")
                           ? "adssp.reports.audit_report.notification_delivery_report.password_expire_delivery_notificaiton"
                           : (
                              reportName.equals("adssp.xml.reports.pwd_expired")
                                 ? "adssp.reports.audit_report.notification_delivery_report.password_expired_delivery_notificaiton"
                                 : (
                                    reportName.equals("adssp.xml.reports.soon_to_expire_acc")
                                       ? "adssp.reports.audit_report.notification_delivery_report.account_expire_delivery_notificaiton"
                                       : "adssp.reports.audit_report.notification_delivery_report.account_expired_delivery_notificaiton"
                                 )
                           )
                     );
                     mailToUser(reportId, generationId, domainName, props, statusProps);
                     Long mailSentTime = System.currentTimeMillis();
                     SoonToExpireHandler.updateLastRunTimeAndUUID(scheduleId, mailSentTime, uuid);
                     statusProps.put("MINUS_ONE", "true");
                  } else if (!isDashUpdater && "true".equals(notifyManager) && (reportId == 4 || reportId == 5)) {
                     JSONObject notifyMgrProps = listener.getUserManagerProps(reportId, generationId, domainName, props);
                     props.putOpt("notifyMgrProps", notifyMgrProps);
                  }

                  if (props.has("RESTRICT_USERS") && "true".equals((String)props.get("RESTRICT_USERS")) && guidList.size() > 0) {
                     RestrictUsersHandler.addUserToRestrict(guidList, domainName, reportId);
                  }

                  if (resultCount != -1 && !isDashUpdater && "true".equals(notifyAdmin)) {
                     if (dir.equals("")) {
                        String dirName = props.has("DIRECTORY_NAME") ? props.optString("DIRECTORY_NAME", null) : "";
                        if (dirName == null) {
                           dirName = "";
                        }

                        dir = SchedulerHandler.makeDirectory(dirName, filePath);
                        props.put("DIRECTORY_PATH", dir);
                     }

                     props.put("DOMAIN_NAME", domainName);
                     Boolean isRepExported = listener.exportReport(reportId, generationId, scheduleId, new Long(1L), listener, props, statusProps);
                     if (!isRepAvail) {
                        isRepAvail = isRepExported;
                     }
                  }

                  if ("true".equalsIgnoreCase(notifyManager) && props.has("notifyMgrProps")) {
                     JSONObject notifyMgrProps = props.optJSONObject("notifyMgrProps");
                     ArrayList mgrDNList = new ArrayList();
                     Iterator iterator = notifyMgrProps.keys();

                     while (iterator.hasNext()) {
                        mgrDNList.add(iterator.next());
                     }

                     if (mgrDNList != null && mgrDNList.size() > 0) {
                        String resultTableName = "ADSMUserReportResult";

                        for (String dn : mgrDNList) {
                           JSONObject mgrMailProps = new JSONObject(props.toString());
                           JSONObject managerPropObject = notifyMgrProps.optJSONObject(dn);
                           ArrayList userguidList = (ArrayList)managerPropObject.opt("OBJECT_GUID");
                           ArrayList mailAttributes = SecondaryAttributesHandler.getAttributes(domainName, "MAIL");
                           mailAttributes.add("objectGUID");
                           mailAttributes.add("sAMAccountName");
                           Properties domainProperties = DomainHandler.getConfiguredValues(domainName, new Long(1L));
                           String rootDomainDN = (String)domainProperties.get("ROOT_DOMAIN_NAMING_CONTEXT");
                           ArrayList forestDomains = DomainHandler.getForestDomains(rootDomainDN, new Long(1L));
                           Properties mgrProps = new Properties();

                           for (int f = 0; f < forestDomains.size() && mgrProps.size() <= 0; f++) {
                              Properties dProps = (Properties)forestDomains.get(f);
                              String domName = (String)dProps.get("DOMAIN_NAME");
                              Properties domProperties = DomainHandler.getConfiguredValues(domName, new Long(1L));
                              mgrProps = UserUtil.getObjValList(dn, domProperties, mailAttributes, "distinguishedName");
                              if (mgrProps.size() > 0) {
                                 mgrProps.put("domainName", domName);
                              }
                           }

                           ArrayList guid = (ArrayList)mgrProps.get("objectGUID");
                           ArrayList samAccnt = (ArrayList)mgrProps.get("sAMAccountName");
                           mgrProps.remove("objectGUID");
                           JSONArray mailIds = new JSONArray();

                           for (int j = 0; j < mailAttributes.size(); j++) {
                              String attributeKey = (String)mailAttributes.get(j);
                              ArrayList attributeValue = (ArrayList)mgrProps.get(attributeKey);
                              if (attributeValue != null) {
                                 for (int p = 0; p < attributeValue.size(); p++) {
                                    String value = (String)attributeValue.get(p);
                                    if (StringUtil.isValidEmailID(value)) {
                                       mailIds.put(value);
                                    }
                                 }
                              }
                           }

                           if (mailIds != null && mailIds.length() != 0 && userguidList.size() > 0) {
                              Hashtable reportProps = new Hashtable();
                              reportProps.put("REPORT_ID", reportId);
                              reportProps.put("LOGIN_ID", new Long(1L));
                              reportProps.put("DOMAIN_NAME", domainName);
                              reportProps.put("DESCRIPTION", (String)r.get("DESCRIPTION"));
                              reportProps.put("STATUS", new Long(0L));
                              Long genId = addReportGenerationDetails(reportProps);
                              addSIDReportResult(genId, resultTableName, userguidList);
                              updateReportGenerationDetails(genId, 1, (String)r.get("DESCRIPTION"), new Long(1L));
                              String dirName = (String)mgrMailProps.get("DIRECTORY_NAME");
                              if (dirName == null) {
                                 dirName = "";
                              }

                              String objGuid = (String)guid.get(0);
                              String samName = (String)samAccnt.get(0);
                              String mgrDomName = (String)mgrProps.get("domainName");
                              dir = "";
                              mgrMailProps.put("DOMAIN_NAME", domainName);
                              if ((reportId == 2 || reportId == 3 || reportId == 4 || reportId == 5) && mgrPrevProp.has(dn)) {
                                 dir = mgrPrevProp.getJSONObject(dn).optString("DIRECTORY_PATH", null);
                                 mgrMailProps.put("DIRECTORY_PATH", dir);
                              }

                              if (dir.equals("")) {
                                 dir = SchedulerHandler.makeDirectory(dirName + "_" + mgrDomName + "_" + samName + "_", filePath);
                                 mgrMailProps.put("DIRECTORY_PATH", dir);
                              }

                              if (mgrMailProps.has("MANAGER_FILE_FORMAT") && mgrMailProps.has("MANAGER_ATTACHMENT_TYPE")) {
                                 mgrMailProps.put("FILE_FORMAT", (String)mgrMailProps.get("MANAGER_FILE_FORMAT"));
                                 mgrMailProps.put("ATTACHMENT_TYPE", (String)mgrMailProps.get("MANAGER_ATTACHMENT_TYPE"));
                              }

                              Boolean isRepExported = listener.exportReport(reportId, genId, scheduleId, new Long(1L), listener, mgrMailProps, statusProps);
                              fileFormat = mgrMailProps.optString("FILE_FORMAT");
                              attachType = mgrMailProps.getString("ATTACHMENT_TYPE");
                              if (isRepExported) {
                                 if (reportId != 2 && reportId != 3 && reportId != 4 && reportId != 5) {
                                    for (int jx = 0; jx < mailIds.length(); jx++) {
                                       String mailId = (String)mailIds.get(jx);
                                       mgrMailProps.put("EMAIL_ID", mailId)
                                          .put("actionName", props.optString("MANAGER_ACTION_NAME"))
                                          .put("schedulerName", props.get("scheduleName"));
                                       if (isRepAvail) {
                                          ReportExporter.checkAndProtectReportAttachment(props, dir, attachType, fileFormat);
                                       }

                                       mailToAdmin(mgrMailProps, isRepExported);
                                       if ("adssp.common.text.mail_sent_success".equals(mgrMailProps.get("MAIL_STATUS"))) {
                                          break;
                                       }
                                    }
                                 } else if (!mgrPrevProp.has(dn)) {
                                    mgrMailProps.put("EMAIL_ID_LIST", mailIds);
                                    mgrMailProps.put("MANAGER_ACTION_NAME", managerPropObject.opt("MANAGER_ACTION_NAME"));
                                    if (mgrMailProps.has("MANAGER_MAIL_SUBJECT") && mgrMailProps.has("MANAGER_MAIL_CONTENT")) {
                                       mgrMailProps.put("MAIL_SUBJECT", (String)mgrMailProps.get("MANAGER_MAIL_SUBJECT"));
                                       mgrMailProps.put("MAIL_CONTENT", (String)mgrMailProps.get("MANAGER_MAIL_CONTENT"));
                                    }

                                    mgrPrevProp.put(dn, mgrMailProps);
                                 }
                              }
                           }
                        }
                     }
                  }

                  Properties resultProps = new Properties();
                  resultProps.put("GENERATION_ID", generationId);
                  result.put(domainName, resultProps);
               }
            }

            listener.shutDownQueue();
         }

         Iterator keys = mgrPrevProp.keys();

         while (keys.hasNext()) {
            String key = (String)keys.next();
            JSONObject mgrMailProps = mgrPrevProp.getJSONObject(key);
            mgrMailProps.put("DN", key);
            mgrMailProps.put("EXPORT_REPORT_NAMES", repNames);
            JSONArray mailIds = (JSONArray)mgrMailProps.get("EMAIL_ID_LIST");

            for (int jx = 0; jx < mailIds.length(); jx++) {
               String mailIdx = (String)mailIds.get(jx);
               mgrMailProps.put("EMAIL_ID", mailIdx);
               String dirPath = mgrMailProps.getString("DIRECTORY_PATH");
               if (isRepAvail) {
                  ReportExporter.checkAndProtectReportAttachment(mgrMailProps, dirPath, attachType, fileFormat);
               }

               mgrMailProps.put("scheduleName", props.get("scheduleName")).put("actionName", mgrMailProps.optString("MANAGER_ACTION_NAME"));
               mailToAdmin(mgrMailProps, true);
               if (mgrMailProps.has("MAIL_STATUS") && "adssp.common.text.mail_sent_success".equals(mgrMailProps.get("MAIL_STATUS"))) {
                  break;
               }
            }
         }

         if ("true".equals(notifyAdmin) && props.optBoolean("SEND_REPORT_MAIL", true)) {
            fileFormat = props.optString("FILE_FORMAT");
            attachType = props.getString("ATTACHMENT_TYPE");
            String dirPathx = props.getString("DIRECTORY_PATH");
            if (isRepAvail) {
               ReportExporter.checkAndProtectReportAttachment(props, dirPathx, attachType, fileFormat);
            }

            props.put("EXPORT_REPORT_NAMES", repNames)
               .put("DOMAIN_NAME", "ADSelfService Plus Authentication")
               .put("scheduleName", props.get("scheduleName"))
               .put("actionName", "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_" + props.get("moduleName"))
               .put("DOMAIN_LIST", ((JSONArray)props.get("SCHEDULED_DOMAINS")).toString());
            JSONObject adminMailProps = new JSONObject(props.toString());
            mailToAdmin(adminMailProps, isRepAvail);
         }

         if (isRepAvail) {
            props.put("IS_REPORT_AVAILABLE", isRepAvail);
         }
      } catch (Exception var66) {
         LOGGER.log(Level.SEVERE, "Exception in executeReport method :: " + var66.getMessage(), (Throwable)var66);
      }

      return result;
   }

   public static DataObject getReportDetails(Object reportId) {
      DataObject dataObj = null;

      try {
         Column col = Column.getColumn("ADSMReports", "REPORT_ID");
         Criteria criteria = new Criteria(col, Long.parseLong(reportId.toString()), 0);
         dataObj = DBUtil.getPersistence().get("ADSMReports", criteria);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getReportDetails method :: " + var4.getMessage(), (Throwable)var4);
      }

      return dataObj;
   }

   public static void updateResultCount(String domainName, String propertyName, Integer count, Long generationId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSMHomeProps", "DOMAIN_NAME"), domainName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSMHomeProps", "PROPERTY_NAME"), propertyName, 0));
         DataObject obj = DBUtil.getPersistence().get("ADSMHomeProps", c);
         Row r = new Row("ADSMHomeProps");
         r.set("DOMAIN_NAME", domainName);
         r.set("PROPERTY_NAME", propertyName);
         r.set("RESULT_COUNT", count);
         if (generationId != null) {
            r.set("REPORT_GENERATION_ID", generationId);
         }

         if (!obj.isEmpty()) {
            obj.updateRow(r);
         } else {
            obj.addRow(r);
         }

         DBUtil.getPersistence().update(obj);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in updateResultCount method :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   public static void mailToAdmin(JSONObject mailProps, Boolean isRepAvail) {
      try {
         if (!Boolean.valueOf(ADSSPPersUtil.getSyMParameter("DONT_NOTIFY_IF_NO_REPORT")) || isRepAvail) {
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
            String adMailId = (String)mailProps.get("EMAIL_ID");
            String[] mailIds = adMailId.split(",");
            int successCount = 0;
            HashMap map = new HashMap();
            String sub = (String)mailProps.get("MAIL_SUBJECT");
            String msg = (String)mailProps.get("MAIL_CONTENT");
            String dir = mailProps.optString("DIRECTORY_PATH");
            String attType = "";
            if (dir != null && !dir.equals("")) {
               attType = (String)mailProps.get("ATTACHMENT_TYPE");
            }

            String priority = (String)mailProps.get("ADMIN_MAIL_PRIORITY");
            String domainName = mailProps.optString("DOMAIN_NAME", "");
            String reportName = mailProps.optString("SCHEDULE_NAME");
            if (!isRepAvail) {
               msg = "adssp.reports.common.scheduler.no_report_available";
               attType = "";
            }

            JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
            SimpleDateFormat simpleDateFormat = (SimpleDateFormat)dateFormatMap.get("simpleDateFormat");
            Date currentdate = new Date(System.currentTimeMillis());
            String scheduleTime = simpleDateFormat.format(currentdate);
            Hashtable keyPairValue = new Hashtable();
            keyPairValue.put("reportName", rb.getString(reportName));
            keyPairValue.put("dateTime", TimeZoneUtil.getTimeInCustomFormat(System.currentTimeMillis(), dateFormatMap, rb));
            keyPairValue.put("scheduleTime", scheduleTime);
            if (mailProps.has("MACRO_KEY_VALUES")) {
               JSONObject macroObj = (JSONObject)mailProps.get("MACRO_KEY_VALUES");
               Iterator macroItr = macroObj.keys();

               while (macroItr.hasNext()) {
                  String macroKey = (String)macroItr.next();
                  keyPairValue.put(macroKey, String.valueOf(macroObj.get(macroKey)));
               }
            }

            msg = FormatUtil.getNameFormats(domainName, msg, keyPairValue);
            sub = FormatUtil.getNameFormats(domainName, sub, keyPairValue);
            map.put("MAIL_SUBJECT", sub);
            map.put("MAIL_CONTENT", msg);
            map.put("ATTACHMENT_TYPE", attType);
            map.put("DIRECTORY_PATH", dir);
            map.put("IMG_ATTACHMENT", "true");
            map.put("IMG_CONTENT", mailProps.optString("IMG_CONTENT", "../image_links"));
            map.put("IMG_DIRECTORY_PATH", mailProps.optString("IMG_DIRECTORY_PATH", SendMailAPI.DEFAULT_MAIL_IMAGE_STORAGE_LOCATION));
            map.put("MAIL_PRIORITY", priority);
            map.put("DOMAIN_NAME", domainName != null ? domainName : "");
            if (mailProps.has("DOMAIN_LIST")) {
               map.put("DOMAIN_LIST", mailProps.get("DOMAIN_LIST"));
            } else {
               map.put("DOMAIN_LIST", "");
            }

            map.put("MAIL_SENT_TIME", System.currentTimeMillis());
            map.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
            map.put("ACTION_NAME", mailProps.optString("actionName", "adssp.reports.audit_report.notification_delivery_report.mail_to_admin"));
            map.put("SCHEDULE_NAME", mailProps.optString("scheduleName", ""));
            if (mailProps.has("EXPORT_REPORT_NAMES") && mailProps.get("EXPORT_REPORT_NAMES") != null) {
               JSONArray tmp = (JSONArray)mailProps.get("EXPORT_REPORT_NAMES");
               ArrayList exportReportNames = new ArrayList();

               for (int i = 0; i < tmp.length(); i++) {
                  exportReportNames.add(tmp.get(i));
               }

               map.put("EXPORT_REPORT_NAMES", exportReportNames);
            }

            String mailStatus = "adssp.common.text.mail_sent_success";
            String distinguishedName = mailProps.optString("DN");
            Object objectGuid = null;
            Object managerName = null;
            boolean isAdmin = true;
            if (!"".equalsIgnoreCase(distinguishedName)) {
               JSONObject managerProps = mailProps.getJSONObject("notifyMgrProps");
               JSONObject managerObj = managerProps.getJSONObject(distinguishedName);
               objectGuid = ((JSONArray)managerObj.opt("OBJECT_GUID")).get(0);
               managerName = ((JSONArray)managerObj.opt("NAME")).get(0);
               isAdmin = false;
            }

            for (int i = 0; i < mailIds.length; i++) {
               Hashtable statusProps = new Hashtable();
               String mail = mailIds[i];
               if (StringUtil.isValidEmailID(mail)) {
                  if (isAdmin) {
                     objectGuid = mail;
                     managerName = mail;
                  }

                  map.put("MAIL_IDS", new String[]{mail});
                  map.put("NAME", managerName);
                  map.put("OBJECT_GUID", objectGuid);
                  Properties mailServerProp = ServerUtil.getMailServerSettings();
                  mailServerProp.put("HTML_FORMAT", "true");
                  JSONObject sentToObject = new JSONObject();
                  mailStatus = SendMailAPI.getInstance().sendMail(map, statusProps, mailServerProp);
                  AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, mailStatus, mail);
                  if ("adssp.common.text.mail_sent_success".equals(mailStatus)) {
                     successCount++;
                  } else {
                     mailProps.put("FAIL_REASON", mailStatus);
                  }

                  Hashtable auditProps = (Hashtable)statusProps.get(objectGuid);
                  auditProps.put("NOTIFICATION_SENT_TO", sentToObject);
                  auditProps.put(
                     "NOTIFICATION_CATEGORY",
                     isAdmin
                        ? "adssp.reports.audit_report.notification_delivery_report.category.admin"
                        : "adssp.reports.audit_report.notification_delivery_report.category.manager"
                  );
                  AuditAPI.getInstance();
                  AuditAPI.addNotificationAuditLogs(statusProps);
               }
            }

            if (mailIds.length == 1) {
               mailProps.put("MAIL_STATUS", mailStatus);
            } else if (successCount < mailIds.length) {
               mailStatus = MessageFormat.format(rb.getString("adssp.reports.multiple_mails.status"), successCount, mailIds.length);
               mailProps.put("MAIL_STATUS", mailStatus + "" + mailProps.get("FAIL_REASON"));
            } else {
               mailProps.put("MAIL_STATUS", "adssp.common.text.mail_sent_success");
            }
         }
      } catch (Exception var30) {
         LOGGER.log(Level.SEVERE, "Exception in mailToAdmin method :: " + var30.getMessage(), (Throwable)var30);
      }
   }

   public static Long addReportGenerationDetails(Hashtable reportProps) {
      Long ret = null;

      try {
         DataObject dataObj = DBUtil.getPersistence().constructDataObject();
         Row r = new Row("ADSMObjectGenerationDetails");
         r.set("LOGIN_ID", reportProps.get("LOGIN_ID"));
         r.set("REPORT_ID", reportProps.get("REPORT_ID"));
         r.set("CREATION_TIME", new Long(System.currentTimeMillis()));
         r.set("STATUS", reportProps.get("STATUS"));
         r.set("REPORT_GENERATION_NAME", new Date().toString());
         r.set("DESCRIPTION", reportProps.get("DESCRIPTION"));
         r.set("DOMAIN_NAME", reportProps.get("DOMAIN_NAME"));
         dataObj.addRow(r);
         DBUtil.getPersistence().add(dataObj);
         ret = (Long)r.get("REPORT_GENERATION_ID");
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in addReportGenerationDetails method :: " + var4.getMessage(), (Throwable)var4);
      }

      return ret;
   }

   public static void addSIDReportResult(Long generationId, String resultTableName, ArrayList guids) {
      RecordWriter writer = new RecordWriter(resultTableName);
      writer.writeData(generationId, guids);
      writer.flush();
   }

   public static void updateReportGenerationDetails(Long generationId, int status, String desc, Long loginId) {
      try {
         Column col = Column.getColumn("ADSMObjectGenerationDetails", "REPORT_GENERATION_ID");
         Criteria criteria = new Criteria(col, generationId, 0);
         DataObject dataObj = DBUtil.getPersistence().get("ADSMObjectGenerationDetails", criteria);
         Row r = dataObj.getRow("ADSMObjectGenerationDetails");
         r.set("STATUS", new Long(status));
         r.set("DESCRIPTION", desc);
         r.set("LOGIN_ID", loginId);
         dataObj.updateRow(r);
         DBUtil.getPersistence().update(dataObj);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in updateReportGenerationDetails method :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
   public static void mailToUser(Integer reportId, Long generationId, String domainName, JSONObject notifyMailProps, Hashtable updateStatus) throws JSONException {
      Hashtable mailUpdateStatus = new Hashtable();
      NotificationAuditQueue nAMailQueue = new NotificationAuditQueue();
      NotificationAuditQueue nASMSQueue = new NotificationAuditQueue();
      JSONObject notifyMgrProps = new JSONObject();
      JSONObject pnUserProps = new JSONObject();
      JSONObject pnUserGUIDMap = new JSONObject();
      Long maxExpireDay = (Long)notifyMailProps.get("MAX_CONFIG_DAYS");
      String notifyMgr = (String)notifyMailProps.get("NOTIFY_MANAGER");
      Boolean isFreeTool = LicenseUtil.isFreeToolModule();
      boolean var110 = false /* VF: Semaphore variable */;

      label1725: {
         try {
            var110 = true;
            Connection var125 = null;
            DataSet var127 = null;
            Properties var129 = null;
            Long var131 = (Long)notifyMailProps.get("MAIL_SENT_TIME");
            String var133 = (String)notifyMailProps.get("UNIQUE_GENERATION_ID");

            label1600: {
               try {
                  int notifyVia = Integer.parseInt(notifyMailProps.get("NOTIFY_VIA").toString());
                  ArrayList notifyModes = SoonToExpireHandler.getInstance().getselectedNotifyModes(notifyVia);
                  Long schTypeId = (Long)notifyMailProps.get("SCHEDULE_TYPE_ID");
                  String nEnroll = (String)notifyMailProps.get("NOTIFY_ENROLLED");
                  String excludeDisabledUsers = (String)notifyMailProps.get("EXCLUDE_DISABLED_USERS");
                  String excludeSmartcardUsers = (String)notifyMailProps.get("EXCLUDE_SMARTCARD_USERS");
                  String notifyFailureReattempt = (String)notifyMailProps.get("RETRY_NOTIFICATION");
                  Long nTypeId = (Long)notifyMailProps.get("NOTIFY_TYPE_ID");
                  String actionName = (String)notifyMailProps.get("ACTION_NAME");
                  String expiresTodayOnly = (String)notifyMailProps.get("EXPIRES_TODAY_ONLY");
                  String poolName = (String)notifyMailProps.get("POOL_NAME");
                  Boolean isSynchronous = "default".equalsIgnoreCase(poolName);
                  String reportName = (String)notifyMailProps.get("SCHEDULE_NAME");
                  String accessURL = AccessURLHandler.getAccessURL();
                  ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                  HashMap<String, Object> configuredMacros = new HashMap<>();
                  HashMap<String, Object> configuredCAMacros = new HashMap<>();
                  HashMap<String, Object> messageMacro = new HashMap<>();
                  HashMap<String, Object> subjectMacro = new HashMap<>();
                  HashMap<String, Object> messageCAMacro = new HashMap<>();
                  HashMap<String, Object> subjectCAMacro = new HashMap<>();
                  if (reportId != 3 && reportId != 5) {
                     if (schTypeId == 3L) {
                        for (Long mExpireDays = maxExpireDay; mExpireDays >= 0L; mExpireDays = mExpireDays - 1L) {
                           if (notifyMailProps.optString(mExpireDays.toString(), null) != null) {
                              JSONObject onSpecificNotifyMailProps = notifyMailProps.getJSONObject(mExpireDays.toString());
                              HashMap onSpecificMessageMacro = FormatUtil.getConfiguredMacros(onSpecificNotifyMailProps.optString("USER_MAIL_CONTENT"));
                              HashMap onSpecificSubjectMacro = FormatUtil.getConfiguredMacros(onSpecificNotifyMailProps.optString("USER_MAIL_SUBJECT"));
                              HashMap onSpecificMessageCAMacro = FormatUtil.getConfiguredCAMacros(onSpecificNotifyMailProps.optString("USER_MAIL_CONTENT"));
                              HashMap onSpecificSubjectCAMacro = FormatUtil.getConfiguredCAMacros(onSpecificNotifyMailProps.optString("USER_MAIL_SUBJECT"));
                              onSpecificNotifyMailProps.put("MESSAGE_MACRO", onSpecificMessageMacro);
                              onSpecificNotifyMailProps.put("SUBJECT_MACRO", onSpecificSubjectMacro);
                              onSpecificNotifyMailProps.put("MESSAGE_CA_MACRO", onSpecificMessageCAMacro);
                              onSpecificNotifyMailProps.put("SUBJECT_CA_MACRO", onSpecificSubjectCAMacro);
                              configuredMacros.putAll(onSpecificMessageMacro);
                              configuredMacros.putAll(onSpecificSubjectMacro);
                              configuredCAMacros.putAll(onSpecificMessageCAMacro);
                              configuredCAMacros.putAll(onSpecificSubjectCAMacro);
                           }
                        }
                     } else {
                        messageMacro = FormatUtil.getConfiguredMacros(notifyMailProps.optString("USER_MAIL_CONTENT"));
                        messageCAMacro.putAll(FormatUtil.getConfiguredCAMacros(notifyMailProps.optString("USER_MAIL_CONTENT")));
                        subjectMacro = FormatUtil.getConfiguredMacros(notifyMailProps.optString("USER_MAIL_SUBJECT"));
                        subjectCAMacro.putAll(FormatUtil.getConfiguredCAMacros(notifyMailProps.optString("USER_MAIL_SUBJECT")));
                     }
                  } else {
                     if (!notifyMailProps.has("EXPIRED_MAIL_CONTENT")) {
                        notifyMailProps.put(
                           "EXPIRED_MAIL_CONTENT",
                           reportId == 3
                              ? rb.getString("adssp.reports.pwd_expired_notification.mail_content")
                              : rb.getString("adssp.reports.pwd_expired_notification.mail_content")
                        );
                     }

                     if (!notifyMailProps.has("EXPIRED_MAIL_SUBJECT")) {
                        notifyMailProps.put(
                           "EXPIRED_MAIL_SUBJECT",
                           reportId == 3
                              ? rb.getString("adssp.reports.acc_expired_notification.mail_subject")
                              : rb.getString("adssp.reports.acc_expired_notification.mail_content")
                        );
                     }

                     messageMacro = FormatUtil.getConfiguredMacros(notifyMailProps.optString("EXPIRED_MAIL_CONTENT"));
                     messageCAMacro.putAll(FormatUtil.getConfiguredCAMacros(notifyMailProps.optString("EXPIRED_MAIL_CONTENT")));
                     subjectMacro = FormatUtil.getConfiguredMacros(notifyMailProps.optString("EXPIRED_MAIL_SUBJECT"));
                     subjectCAMacro.putAll(FormatUtil.getConfiguredCAMacros(notifyMailProps.optString("EXPIRED_MAIL_SUBJECT")));
                  }

                  if (!messageMacro.isEmpty()) {
                     notifyMailProps.put("MESSAGE_MACRO", messageMacro);
                     configuredMacros.putAll(messageMacro);
                  }

                  if (!subjectMacro.isEmpty()) {
                     notifyMailProps.put("SUBJECT_MACRO", subjectMacro);
                     configuredMacros.putAll(subjectMacro);
                  }

                  if (!messageCAMacro.isEmpty()) {
                     notifyMailProps.put("MESSAGE_CA_MACRO", messageCAMacro);
                     configuredCAMacros.putAll(messageCAMacro);
                  }

                  if (!subjectCAMacro.isEmpty()) {
                     notifyMailProps.put("SUBJECT_CA_MACRO", subjectCAMacro);
                     configuredCAMacros.putAll(subjectCAMacro);
                  }

                  Table resultTable = Table.getTable("ADSMUserReportResult");
                  SelectQuery query = new SelectQueryImpl(resultTable);
                  Join join = new Join(resultTable, Table.getTable("ADSMUserGeneralDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
                  Join join1 = new Join(resultTable, Table.getTable("ADSMUserAccountDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
                  Join join2 = new Join(
                     Table.getTable("ADSMUserGeneralDetails"),
                     Table.getTable("AaaLogin"),
                     new String[]{"SAM_ACCOUNT_NAME", "DOMAIN_NAME"},
                     new String[]{"NAME", "DOMAINNAME"},
                     1
                  );
                  query.addJoin(join);
                  query.addJoin(join1);
                  query.addJoin(join2);
                  if (nEnroll.equals("true")) {
                     Join join3 = new Join(
                        Table.getTable("AaaLogin"), Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 2
                     );
                     query.addJoin(join3);
                  }

                  ArrayList adsmUGDColumns = new ArrayList<>(
                     Arrays.asList("DISPLAY_NAME", "SAM_ACCOUNT_NAME", "EMAIL_ADDRESS", "OBJECT_GUID", "MOBILE", "MANAGER")
                  );
                  query.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
                  query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "DISPLAY_NAME"));
                  query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"));
                  query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "EMAIL_ADDRESS"));
                  query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"));
                  query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "MOBILE"));
                  query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "MANAGER"));
                  query.addSelectColumn(Column.getColumn("ADSMUserAccountDetails", "DAYS_TO_EXPIRE_PASSWORD"));
                  query.addSelectColumn(Column.getColumn("ADSMUserAccountDetails", "ACCOUNT_EXPIRY_DATE"));
                  query.addSelectColumn(Column.getColumn("ADSMUserAccountDetails", "PASSWORD_EXPIRY_DATE"));

                  for (String macro : configuredMacros.keySet()) {
                     if (!adsmUGDColumns.contains(macro)) {
                        query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", ((Properties)configuredMacros.get(macro)).getProperty("COLUMN_NAME")));
                     }
                  }

                  if (!configuredCAMacros.isEmpty()) {
                     Join cAJoin = new Join(resultTable, Table.getTable("ADSMUserCustomDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
                     query.addJoin(cAJoin);

                     for (String macrox : configuredCAMacros.keySet()) {
                        query.addSelectColumn(
                           Column.getColumn(
                              "ADSMUserCustomDetails",
                              ReportAttributeHandler.getColumnName(((Properties)configuredCAMacros.get(macrox)).getProperty("COLUMN_NAME").toUpperCase())
                           )
                        );
                     }
                  }

                  query.addSortColumn(new SortColumn(Column.getColumn("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"), true));
                  Criteria cri = new Criteria(Column.getColumn("ADSMUserReportResult", "REPORT_GENERATION_ID"), generationId, 0);
                  if ("true".equals(excludeDisabledUsers)) {
                     cri = cri.and(new Criteria(Column.getColumn("ADSMUserGeneralDetails", "ACCOUNT_STATUS"), "adssp.admin.common.text.disabled", 1));
                  }

                  if ("true".equals(excludeSmartcardUsers)) {
                     cri = cri.and(new Criteria(Column.getColumn("ADSMUserGeneralDetails", "SMARTCARD_USER"), "adssp.admin.common.text.enabled", 1));
                  }

                  query.setCriteria(cri);
                  RelationalAPI relationalAPI = RelationalAPI.getInstance();
                  var125 = relationalAPI.getConnection();
                  var127 = relationalAPI.executeQuery(query, var125);
                  ArrayList finalReport = new ArrayList();
                  JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);

                  while (var127.next()) {
                     try {
                        JSONObject userNotifyProps = notifyMailProps;
                        String manager = (String)var127.getValue("MANAGER");
                        String objectGuid = (String)var127.getValue("OBJECT_GUID");
                        String name = (String)var127.getValue("SAM_ACCOUNT_NAME");
                        String noOfDays = (String)var127.getValue("DAYS_TO_EXPIRE_PASSWORD");
                        String pwdExpDate = String.valueOf(var127.getValue("PASSWORD_EXPIRY_DATE"));
                        long time = Long.valueOf(pwdExpDate);
                        String formattedDate = TimeZoneUtil.getTimeInCustomFormat(time, dateFormatMap, rb);
                        boolean accExpired = false;
                        if (nTypeId == 2L && reportId != 3) {
                           Long accExpDate = CommonUtil.getSystemTimeFromFileTime((Long)var127.getValue("ACCOUNT_EXPIRY_DATE"));
                           noOfDays = PasswordAgeUtil.getNoOfDaysToExpire(accExpDate != 0L ? accExpDate - 1000L : 0L);
                           formattedDate = TimeZoneUtil.getTimeInCustomFormat(accExpDate, dateFormatMap, rb);
                        } else if ((reportId == 2 || reportId == 3) && (Long)var127.getValue("ACCOUNT_EXPIRY_DATE") != 0L) {
                           Long accExpDate = CommonUtil.getSystemTimeFromFileTime((Long)var127.getValue("ACCOUNT_EXPIRY_DATE"));
                           String noOfDaysToExpire = PasswordAgeUtil.getNoOfDaysToExpire(accExpDate != 0L ? accExpDate - 1000L : 0L);
                           accExpired = noOfDaysToExpire.equalsIgnoreCase("0") || noOfDaysToExpire.equalsIgnoreCase("-1");
                        }

                        if (!accExpired
                           && (
                              reportId == 3
                                 || reportId == 5
                                 || noOfDays.equals("0")
                                 || noOfDays.equals("-1")
                                 || !String.valueOf(maxExpireDay).equalsIgnoreCase(noOfDays)
                           )) {
                           boolean notifyManager = notifyMgr.equalsIgnoreCase("true") && manager != null && !manager.equals("-");
                           boolean alreadyMailSent = false;
                           boolean alreadySMSSent = false;
                           boolean alreadyPNSent = false;
                           Long scheduleId = (Long)notifyMailProps.get("SCHEDULE_ID");
                           JSONObject deliveryStatus = new JSONObject();
                           Hashtable auditProps = new Hashtable();
                           auditProps.put("NAME", name);
                           auditProps.put("DOMAIN_NAME", domainName);
                           auditProps.put("ACTION_NAME", actionName);
                           auditProps.put("OBJECT_GUID", objectGuid);
                           auditProps.put("MAIL_SENT_TIME", var131);
                           auditProps.put("UNIQUE_GENERATION_ID", var133);
                           auditProps.put("SCHEDULE_NAME", SchedulerHandler.getSchedulerProp(String.valueOf(scheduleId), "SCHEDULE_NAME"));
                           noOfDays = noOfDays != null && !noOfDays.equalsIgnoreCase("-") ? noOfDays : "-1";
                           String days = noOfDays;
                           Long nxtConfDay = Long.parseLong(noOfDays);
                           if (reportId != 3 && reportId != 5 && schTypeId == 3L) {
                              if (notifyMailProps.optString(noOfDays, null) != null) {
                                 userNotifyProps = notifyMailProps.getJSONObject(noOfDays);
                              } else {
                                 do {
                                    nxtConfDay = nxtConfDay + 1L;
                                 } while (userNotifyProps.optString(nxtConfDay.toString(), null) == null);

                                 userNotifyProps = userNotifyProps.getJSONObject(nxtConfDay.toString());
                              }
                           }

                           if (!"true".equalsIgnoreCase(notifyFailureReattempt) && nxtConfDay != Long.parseLong(noOfDays) && reportId != 3 && reportId != 5) {
                              notifyManager = false;
                              finalReport.add(objectGuid);
                           } else {
                              String message = reportId != 3 && reportId != 5
                                 ? (String)userNotifyProps.get("USER_MAIL_CONTENT")
                                 : (String)userNotifyProps.get("EXPIRED_MAIL_CONTENT");
                              String subject = reportId != 3 && reportId != 5
                                 ? (String)userNotifyProps.get("USER_MAIL_SUBJECT")
                                 : (String)userNotifyProps.get("EXPIRED_MAIL_SUBJECT");
                              String mailPriority = reportId != 3 && reportId != 5
                                 ? (String)userNotifyProps.get("MAIL_PRIORITY")
                                 : (String)userNotifyProps.get("EXPIRED_MAIL_PRIORITY");
                              String mailAttachment = reportId != 3 && reportId != 5
                                 ? (String)userNotifyProps.get("MAIL_ATT_PATH")
                                 : (String)userNotifyProps.get("EXPIRED_MAIL_ATT_PATH");
                              if (noOfDays.equalsIgnoreCase("-1")) {
                                 noOfDays = "adssp.reports.adreport.status.expired";
                              } else if (noOfDays.equalsIgnoreCase("0")) {
                                 noOfDays = "adssp.reports.adreport.status.expires_today";
                              }

                              Hashtable<String, Object> keyPairValue = new Hashtable<>();
                              String[] propKey = new String[]{"noOfDays", "dateTime", "reportName", "accessURL", "domainName"};
                              String[] propValue = new String[]{rb.getString(noOfDays), formattedDate, reportName, accessURL, domainName};

                              for (int i = 0; i < propKey.length; i++) {
                                 JSONObject prop = new JSONObject();
                                 prop.put("DATA_VALUE", propValue[i]);
                                 keyPairValue.put(propKey[i], prop);
                              }

                              String[] macroTypeArr = new String[]{"MESSAGE_MACRO", "SUBJECT_MACRO", "MESSAGE_CA_MACRO", "SUBJECT_CA_MACRO"};

                              for (String macroType : macroTypeArr) {
                                 if (userNotifyProps.has(macroType)) {
                                    JSONObject macroObj = (JSONObject)userNotifyProps.get(macroType);

                                    for (String macrox : macroObj.keySet()) {
                                       JSONObject attrObj = macroObj.getJSONObject(macrox);
                                       String colName = ReportAttributeHandler.getColumnName(attrObj.getString("COLUMN_NAME"));
                                       if (var127.getValue(colName) != null) {
                                          attrObj.put("DATA_VALUE", var127.getValue(colName));
                                          keyPairValue.put(macrox, attrObj);
                                       } else {
                                          attrObj.put("DATA_VALUE", " ");
                                          keyPairValue.put(macrox, attrObj);
                                       }
                                    }
                                 }
                              }

                              message = FormatUtil.getNameFormats(message, keyPairValue, rb);
                              if (subject.contains("%")) {
                                 subject = FormatUtil.getNameFormats(subject, keyPairValue, rb);
                              }

                              LOGGER.log(Level.FINE, "message:=>" + message);
                              LOGGER.log(Level.FINE, "subject:=>" + subject);
                              Boolean checkAlrdySent = "true".equalsIgnoreCase(notifyFailureReattempt) && nxtConfDay != Long.parseLong(days)
                                 || nxtConfDay == Long.parseLong(days);
                              Boolean ignoreAlrdySent = isSynchronous || schTypeId == 3L && nxtConfDay != Long.parseLong(days);
                              if (notifyModes.contains("MAIL")) {
                                 String status = "";
                                 if (ignoreAlrdySent) {
                                    if (checkAlrdySent) {
                                       SoonToExpireHandler.getInstance();
                                       alreadyMailSent = SoonToExpireHandler.isAlreadyMailSent(
                                          objectGuid, nxtConfDay - Long.parseLong(days), var131, actionName
                                       );
                                    } else {
                                       alreadyMailSent = true;
                                    }
                                 }

                                 if (alreadyMailSent) {
                                    Hashtable mailAuditProps = new Hashtable(auditProps);
                                    mailAuditProps.put("STATUS", "adssp.reports.ste_delivery_rep_mail_already_sent");
                                    mailAuditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
                                    mailUpdateStatus.put(objectGuid, mailAuditProps);
                                 } else {
                                    Properties userProps = SecondaryAttributesHandler.getNotificationAttributes(name, domainName, "MAIL", false);
                                    ArrayList mailIds = (ArrayList)userProps.get("MAIL_IDS") != null ? (ArrayList)userProps.get("MAIL_IDS") : new ArrayList();
                                    String notifySec = ADSSPPersUtil.getSyMParameter("NOTIFY_SECONDARY");
                                    Boolean notifyAll = "true".equals(notifySec);
                                    Boolean isInvalidMailId = true;
                                    String tempStatus = "";
                                    HashMap map = new HashMap(auditProps);
                                    map.put("MAIL_SUBJECT", subject);
                                    map.put("MAIL_CONTENT", message);
                                    map.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
                                    map.put("MAIL_PRIORITY", mailPriority);
                                    map.put("MAIL_ATT_PATH", mailAttachment);
                                    map.put("ATTACHMENT_TYPE", "IMAGE");
                                    map.put("IMG_ATTACHMENT", "true");
                                    map.put("IMG_CONTENT", userNotifyProps.optString("IMG_CONTENT", "../image_links"));
                                    map.put(
                                       "IMG_DIRECTORY_PATH", userNotifyProps.optString("IMG_DIRECTORY_PATH", SendMailAPI.DEFAULT_MAIL_IMAGE_STORAGE_LOCATION)
                                    );
                                    if (var129 == null) {
                                       var129 = ServerUtil.getMailServerSettings();
                                       var129.put("HTML_FORMAT", "true");
                                    }

                                    JSONObject sentToObject = new JSONObject();
                                    if (mailIds != null && mailIds.size() != 0) {
                                       for (int j = 0; j < mailIds.size(); j++) {
                                          String mailId = (String)mailIds.get(j);
                                          if (StringUtil.isValidEmailID(mailId)) {
                                             isInvalidMailId = false;
                                             map.put("MAIL_IDS", new String[]{mailId});
                                             String result = SendMailAPI.getInstance().sendMail(map, mailUpdateStatus, var129);
                                             tempStatus = "adssp.common.text.mail_sent_success".equals(result) ? "adssp.common.text.success" : result;
                                             AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, tempStatus, mailId);
                                             if (result.equals("adssp.common.text.mail_sent_success") && !notifyAll) {
                                                break;
                                             }
                                          }
                                       }
                                    }

                                    Long loginId = ADSSPUserHandler.getLoginId(name, domainName);
                                    JSONArray secMailIds = UserUtil.getMailMobileData(loginId, "MAIL", false);
                                    if (notifyAll && !isFreeTool && loginId != null) {
                                       int noOfSecMailIDs = secMailIds.length();
                                       if (noOfSecMailIDs > 0) {
                                          for (int i = 0; i < noOfSecMailIDs; i++) {
                                             JSONObject email = secMailIds.getJSONObject(i);
                                             String mailId = email.optString("REGISTERED_CONTACT_VALUE");
                                             if (StringUtil.isValidEmailID(mailId) && !mailIds.contains(mailId)) {
                                                isInvalidMailId = false;
                                                map.put("MAIL_IDS", new String[]{mailId});
                                                String result = SendMailAPI.getInstance().sendMail(map, mailUpdateStatus, var129);
                                                tempStatus = "adssp.common.text.mail_sent_success".equals(result) ? "adssp.common.text.success" : result;
                                                AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, tempStatus, mailId);
                                             }
                                          }
                                       }
                                    }

                                    boolean isContactEmpty = mailIds.isEmpty() && secMailIds.isEmpty();
                                    if (isInvalidMailId) {
                                       Hashtable mailAuditProps = new Hashtable(auditProps);
                                       mailAuditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
                                       mailAuditProps.put(
                                          "STATUS",
                                          isContactEmpty
                                             ? "adssp.reports.delivery_rep_invalid_contact.email"
                                             : "adssp.reports.ste_delivery_rep_invalid_email_id"
                                       );
                                       mailUpdateStatus.put(objectGuid, mailAuditProps);
                                    } else if (!tempStatus.isEmpty()) {
                                       Hashtable mailAuditProps = (Hashtable)mailUpdateStatus.get(objectGuid);
                                       mailAuditProps.put("NOTIFICATION_SENT_TO", sentToObject);
                                       mailAuditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
                                       mailAuditProps.put("STATUS", tempStatus);
                                       mailUpdateStatus.put(objectGuid, mailAuditProps);
                                    }

                                    Hashtable mailAuditProps = (Hashtable)mailUpdateStatus.get(objectGuid);
                                    mailAuditProps.put("UNIQUE_GENERATION_ID", var133);
                                    mailUpdateStatus.put(objectGuid, mailAuditProps);
                                 }

                                 nAMailQueue.addToQueue(objectGuid, (Hashtable)mailUpdateStatus.get(objectGuid));
                                 deliveryStatus.put("MAIL", String.valueOf(((Hashtable)mailUpdateStatus.get(objectGuid)).get("STATUS")));
                                 mailUpdateStatus.remove(objectGuid);
                              }

                              if (notifyModes.contains("SMS")) {
                                 String type = SMSHandler.getSMSProviderType();
                                 if (ignoreAlrdySent) {
                                    if (checkAlrdySent) {
                                       SoonToExpireHandler.getInstance();
                                       alreadySMSSent = SoonToExpireHandler.isAlreadySMSSent(objectGuid, nxtConfDay - Long.parseLong(days), var131, actionName);
                                    } else {
                                       alreadySMSSent = true;
                                    }
                                 }

                                 Hashtable smsAuditProps = new Hashtable(auditProps);
                                 if (alreadySMSSent) {
                                    smsAuditProps.put("STATUS", "adssp.reports.ste_delivery_rep_sms_already_sent");
                                    smsAuditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.sms");
                                 } else {
                                    smsAuditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.sms");
                                    String result = "adssp.common.text.success";
                                    Properties userPropsx = SecondaryAttributesHandler.getNotificationAttributes(name, domainName, "MOBILE");
                                    Boolean notifySecondaryMobie = ADSSPPersUtil.getSymParamInBool("NOTIFY_SECONDARY_MOBILE");
                                    ArrayList secondaryMobileNos = UserUtil.getUserSecondaryMobileNos(name, domainName);
                                    ArrayList mobileNos = userPropsx.get("MOBILE_NUMBERS") != null
                                       ? (ArrayList)userPropsx.get("MOBILE_NUMBERS")
                                       : new ArrayList();
                                    String smsMessage = message.replace("<br>", "\r\n");
                                    smsMessage = smsMessage.replace("<br />", "\r\n");
                                    String newMessage = smsMessage.replaceAll("<[^>]+>", "");
                                    newMessage = newMessage.replace("&nbsp;", " ");
                                    Boolean isInvalidMobNo = true;
                                    JSONObject sentToObjectx = new JSONObject();
                                    if (!mobileNos.isEmpty()) {
                                       for (int jx = 0; jx < mobileNos.size(); jx++) {
                                          String mobile = (String)mobileNos.get(jx);
                                          if (!mobile.equals("") && StringUtil.isValidMobileNo(mobile)) {
                                             isInvalidMobNo = false;

                                             try {
                                                result = SMSHandler.sendSMS(mobile, newMessage);
                                                if (result != null && result.equals("adssp.common.text.smssent")) {
                                                   result = "adssp.common.text.success";
                                                   AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObjectx, result, mobile);
                                                   smsAuditProps.put("DELIVERED_TIME", System.currentTimeMillis());
                                                   if (!notifySecondaryMobie) {
                                                      break;
                                                   }
                                                } else if (!type.equalsIgnoreCase("SMTP")) {
                                                   JSONObject serverResponseDetails = SMSHandler.getServerResponse(result, type);
                                                   result = serverResponseDetails.optString("responseMsg", null);
                                                   AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObjectx, result, mobile);
                                                }
                                             } catch (Exception var119) {
                                                result = "adssp.reports.audit_rep.common.failure";
                                                LOGGER.log(Level.SEVERE, "Exception in ReportHandler  mailToUser:type:MAIL: ", (Throwable)var119);
                                             }
                                          }
                                       }
                                    }

                                    if (notifySecondaryMobie) {
                                       for (Object secMobileNo : secondaryMobileNos) {
                                          if (!mobileNos.contains(secMobileNo) && StringUtil.isValidMobileNo((String)secMobileNo)) {
                                             try {
                                                isInvalidMobNo = false;
                                                result = SMSHandler.sendSMS((String)secMobileNo, newMessage);
                                                AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObjectx, result, (String)secMobileNo);
                                                if (result != null && result.equals("adssp.common.text.smssent")) {
                                                   result = "adssp.common.text.success";
                                                   smsAuditProps.put("DELIVERED_TIME", System.currentTimeMillis());
                                                } else if (!type.equalsIgnoreCase("SMTP")) {
                                                   JSONObject serverResponseDetails = SMSHandler.getServerResponse(result, type);
                                                   result = serverResponseDetails.optString("responseMsg", null);
                                                   AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObjectx, result, (String)secMobileNo);
                                                }
                                             } catch (Exception var118) {
                                                result = "adssp.reports.audit_rep.common.failure";
                                                LOGGER.log(Level.SEVERE, "Exception in ReportHandler  mailToUser:type->SMS: ", (Throwable)var118);
                                             }
                                          }
                                       }
                                    }

                                    if (isInvalidMobNo) {
                                       result = "adssp.reports.ste_delivery_rep_invalid_mobile_number";
                                       if (mobileNos.isEmpty() && secondaryMobileNos.isEmpty()) {
                                          result = "adssp.reports.delivery_rep_invalid_contact.sms";
                                       }
                                    }

                                    smsAuditProps.put("NOTIFICATION_SENT_TO", sentToObjectx);
                                    smsAuditProps.put("STATUS", result);
                                    smsAuditProps.put("NOTIFICATION_SENT_TO", sentToObjectx);
                                 }

                                 nASMSQueue.addToQueue(objectGuid, smsAuditProps);
                                 deliveryStatus.put("SMS", String.valueOf(smsAuditProps.get("STATUS")));
                              }

                              if (notifyModes.contains("PushNotification") && !LicenseUtil.isFreeToolModule()) {
                                 new Hashtable(auditProps);
                                 if (var127.getValue("LOGIN_ID") != null
                                    && !String.valueOf(var127.getValue("LOGIN_ID")).equals("")
                                    && PNEnrollmentHandler.isUserConfigPN(Long.valueOf(var127.getValue("LOGIN_ID") + ""))) {
                                    pnUserGUIDMap.put(name, objectGuid);
                                    if (ignoreAlrdySent) {
                                       if (checkAlrdySent) {
                                          SoonToExpireHandler.getInstance();
                                          alreadyPNSent = SoonToExpireHandler.isAlreadyPNSent(objectGuid, nxtConfDay - Long.parseLong(days), var131, actionName);
                                       } else {
                                          alreadyPNSent = true;
                                       }
                                    }

                                    if (alreadyPNSent) {
                                       deliveryStatus.put("PushNotification", "adssp.reports.ste_delivery_rep_pn_already_sent");
                                    } else {
                                       int notificationId = 2;
                                       if (nTypeId == 2L) {
                                          notificationId = 4;
                                       }

                                       String newMessagex = message.replaceAll("(?s)<[^>]*>(\\s*<[^>]*>)*", " ");
                                       newMessagex = newMessagex.replaceAll("&lt;", "<");
                                       newMessagex = newMessagex.replaceAll("&gt;", ">");
                                       newMessagex = newMessagex.replace("&nbsp;", " ");
                                       JSONObject customAttribs = new JSONObject();
                                       customAttribs.put("NA", notificationId);
                                       JSONObject pnMessageContainer = PNEnrollmentHandler.getMessageBody(subject, newMessagex, customAttribs);
                                       pnUserProps.put(var127.getAsString("LOGIN_ID"), pnMessageContainer);
                                    }
                                 } else {
                                    deliveryStatus.put("PushNotification", "adssp.reports.ste_delivery_rep_pn_not_configured");
                                 }
                              }

                              if (deliveryStatus.length() > 0) {
                                 updateStatus.put(objectGuid, deliveryStatus);
                              }
                           }

                           if (notifyManager) {
                              ArrayList attrList = new ArrayList<>(Arrays.asList("manager,sAMAccountName".split(",")));
                              Properties userPropsxx = UserUtil.getObjectDetails(objectGuid, domainName, attrList, true);
                              if ((ArrayList)userPropsxx.get("manager") != null) {
                                 String managerDN = (String)((ArrayList)userPropsxx.get("manager")).get(0);
                                 JSONObject managerProp = notifyMgrProps.optJSONObject(managerDN, new JSONObject());
                                 ArrayList mngdGuidList = (ArrayList)managerProp.opt("OBJECT_GUID");
                                 if (mngdGuidList == null) {
                                    mngdGuidList = new ArrayList();
                                 }

                                 if (!mngdGuidList.contains(objectGuid)) {
                                    mngdGuidList.add(objectGuid);
                                 }

                                 Properties managerDetails = UserUtil.getUserObjectDetails(managerDN, domainName, attrList);
                                 ArrayList managerName = (ArrayList)managerDetails.get("sAMAccountName");
                                 managerProp.putOpt("OBJECT_GUID", mngdGuidList);
                                 managerProp.putOpt("NAME", managerName);
                                 managerProp.putOpt("MANAGER_ACTION_NAME", notifyMailProps.optString("MANAGER_ACTION_NAME"));
                                 notifyMgrProps.putOpt(managerDN, managerProp);
                              }
                           }
                        } else {
                           finalReport.add(objectGuid);
                        }
                     } catch (Exception var120) {
                        LOGGER.log(Level.SEVERE, "Exception in ReportHandler mailToUser", (Throwable)var120);
                     }
                  }

                  if (notifyModes.contains("PushNotification") && !LicenseUtil.isFreeToolModule()) {
                     String[] userLoginIds = JSONObject.getNames(pnUserProps);
                     if (userLoginIds != null) {
                        ArrayList<Long> mobUserList = new ArrayList<>();
                        Long[] loginIds = new Long[userLoginIds.length];

                        for (int ix = 0; ix < userLoginIds.length; ix++) {
                           if (userLoginIds[ix] != null) {
                              loginIds[ix] = Long.valueOf(userLoginIds[ix]);
                              mobUserList.add(loginIds[ix]);
                           }
                        }

                        if (loginIds.length > 0) {
                           JSONObject returnValueJSON = SendPushNotification.getInstance()
                              .sendNotification(loginIds, pnUserProps, mobUserList, EnrollmentNotifyHandler.getMachineDomainNames());
                           Hashtable notificationProps = new Hashtable();
                           notificationProps.put("ACTION_NAME", actionName);
                           notificationProps.put("NOTIFICATION_FROM", "SOON_TO_EXPIRE");
                           notificationProps.put("UNIQUE_GENERATION_ID", var133);
                           notificationProps.put("MAIL_SENT_TIME", var131);
                           returnValueJSON.remove("STATUS");
                           if (returnValueJSON.has("DELIVERY_DETAILS")) {
                              JSONArray notifiedUserList = returnValueJSON.getJSONArray("DELIVERY_DETAILS");
                              notificationProps.put("SCHEDULE_NAME", reportName);
                              EnrollmentNotifyHandler.auditProcess(notifiedUserList, notificationProps);
                              if (notifiedUserList.length() > 0) {
                                 for (int index = 0; index < notifiedUserList.length(); index++) {
                                    JSONObject notifiedUser = notifiedUserList.getJSONObject(index);
                                    String userName = notifiedUser.optString("NAME", null);
                                    String objectGUID = pnUserGUIDMap.optString(userName, null);
                                    if (objectGUID != null && !objectGUID.equals("")) {
                                       JSONObject deliveryStatusx = new JSONObject();
                                       if (updateStatus.get(objectGUID) != null) {
                                          deliveryStatusx = (JSONObject)updateStatus.get(objectGUID);
                                       }

                                       deliveryStatusx.put("PushNotification", notifiedUser.optString("STATUS", null));
                                       updateStatus.put(objectGUID, deliveryStatusx);
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }

                  if (finalReport.size() > 0) {
                     String[] delUsers = finalReport.toArray(new String[finalReport.size()]);
                     Criteria c = new Criteria(Column.getColumn("ADSMUserReportResult", "REPORT_GENERATION_ID"), generationId, 0, false);
                     c = c.and(new Criteria(Column.getColumn("ADSMUserReportResult", "OBJECT_GUID"), delUsers, 8, false));
                     DBUtil.getPersistence().delete(c);
                  }
                  break label1600;
               } catch (Exception var121) {
                  LOGGER.log(Level.SEVERE, "Exception in ReportHandler  mailToUser: ", (Throwable)var121);
               } finally {
                  DBUtil.closeQuietly(var125, var127);
               }

               var110 = false;
               break label1725;
            }

            var110 = false;
            break label1725;
         } catch (Exception var123) {
            LOGGER.log(Level.SEVERE, "Exception in mailToUser method :: " + var123.getMessage(), (Throwable)var123);
            var110 = false;
         } finally {
            if (var110) {
               nAMailQueue.shutDown();
               nASMSQueue.shutDown();
               if (notifyMgr.equalsIgnoreCase("true")) {
                  notifyMailProps.putOpt("notifyMgrProps", notifyMgrProps);
               }

               String[] keyArr = new String[]{"MESSAGE_MACRO", "SUBJECT_MACRO", "MESSAGE_CA_MACRO", "SUBJECT_CA_MACRO"};
               String[] var99 = keyArr;
               int var100 = keyArr.length;
               int var101 = 0;

               while (true) {
                  if (var101 >= var100) {
                     ;
                  } else {
                     String key = var99[var101];
                     if (notifyMailProps.has(key)) {
                        notifyMailProps.remove(key);
                     }

                     var101++;
                  }
               }
            }
         }

         nAMailQueue.shutDown();
         nASMSQueue.shutDown();
         if (notifyMgr.equalsIgnoreCase("true")) {
            notifyMailProps.putOpt("notifyMgrProps", notifyMgrProps);
         }

         String[] keyArr = new String[]{"MESSAGE_MACRO", "SUBJECT_MACRO", "MESSAGE_CA_MACRO", "SUBJECT_CA_MACRO"};

         for (String key : keyArr) {
            if (notifyMailProps.has(key)) {
               notifyMailProps.remove(key);
            }
         }

         return;
      }

      nAMailQueue.shutDown();
      nASMSQueue.shutDown();
      if (notifyMgr.equalsIgnoreCase("true")) {
         notifyMailProps.putOpt("notifyMgrProps", notifyMgrProps);
      }

      String[] keyArr = new String[]{"MESSAGE_MACRO", "SUBJECT_MACRO", "MESSAGE_CA_MACRO", "SUBJECT_CA_MACRO"};

      for (String keyx : keyArr) {
         if (notifyMailProps.has(keyx)) {
            notifyMailProps.remove(keyx);
         }
      }
   }

   public static String getSSPReportName(String reportIdStr) {
      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         String tableName = "ADSMReports";
         String reportName = (String)DBUtil.getColumnValue(
            tableName, "REPORT_NAME", new Criteria(Column.getColumn(tableName, "REPORT_ID"), Integer.parseInt(reportIdStr), 0)
         );
         return rb.getString(reportName);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, " Exception in getSSPReportName method ::", (Throwable)var4);
         return "ADSSPReport";
      }
   }

   public static Long getRecentlyGeneratedReports(Integer reportId, Long loginId) {
      Long ret = null;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSMObjectGenerationDetails"));
         sq.addSelectColumn(Column.getColumn("ADSMObjectGenerationDetails", "REPORT_GENERATION_ID"));
         Column col = Column.getColumn("ADSMObjectGenerationDetails", "REPORT_ID");
         Criteria criteria = new Criteria(col, reportId, 0);
         Column col1 = Column.getColumn("ADSMObjectGenerationDetails", "LOGIN_ID");
         criteria = criteria.and(new Criteria(col1, loginId, 0));
         Column column = Column.getColumn("ADSMObjectGenerationDetails", "CREATION_TIME");
         SortColumn sortCol = new SortColumn(column, false);
         sq.addSortColumn(sortCol);
         sq.setCriteria(criteria);
         DataObject dataObj = DBUtil.getPersistence().get(sq);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getRow("ADSMObjectGenerationDetails");
            ret = (Long)r.get("REPORT_GENERATION_ID");
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception in getRecentlyGeneratedReports method :: " + var11.getMessage(), (Throwable)var11);
      }

      return ret;
   }

   public static Long getRecentlyGeneratedReports(String domainName, Integer reportId, Long loginId) {
      Long ret = null;

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSMObjectGenerationDetails"));
         Criteria c = new Criteria(Column.getColumn("ADSMObjectGenerationDetails", "DOMAIN_NAME"), domainName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSMObjectGenerationDetails", "REPORT_ID"), reportId, 0));
         c = c.and(new Criteria(Column.getColumn("ADSMObjectGenerationDetails", "LOGIN_ID"), loginId, 0));
         query.setCriteria(c);
         query.addSelectColumn(Column.getColumn("ADSMObjectGenerationDetails", "REPORT_GENERATION_ID"));
         Column column = Column.getColumn("ADSMObjectGenerationDetails", "CREATION_TIME");
         SortColumn sortCol = new SortColumn(column, false);
         query.addSortColumn(sortCol);
         query.setCriteria(c);
         DataObject dataObj = DBUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getRow("ADSMObjectGenerationDetails");
            ret = (Long)r.get("REPORT_GENERATION_ID");
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception in getRecentlyGeneratedReports method :: " + var10.getMessage(), (Throwable)var10);
      }

      return ret;
   }

   public static Properties getAttributeProp(Integer attributeId, ArrayList list) {
      Properties p = null;

      for (int i = 0; i < list.size(); i++) {
         if (((Properties)list.get(i)).get("ATTRIB_ID").equals(attributeId)) {
            p = (Properties)list.get(i);
         }
      }

      return p;
   }

   public static Integer getSIDReportCount(Long generationId, String resultTableName) {
      return getSIDReportCount(generationId, resultTableName, null);
   }

   public static Integer getSIDReportCount(Long generationId, String resultTableName, Criteria c) {
      Connection connection = null;
      DataSet dataSet = null;
      Integer ret = null;

      try {
         Column countColumn = Column.getColumn(null, "*");
         Criteria crit = new Criteria(Column.getColumn(resultTableName, "REPORT_GENERATION_ID"), generationId, 0);
         if (c != null) {
            crit = crit.and(c);
         }

         SelectQuery sq = new SelectQueryImpl(Table.getTable(resultTableName));
         sq.addSelectColumn(countColumn.count());
         sq.setCriteria(crit);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            ret = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getSIDReportCount method :: " + var13.getMessage(), (Throwable)var13);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return ret;
   }

   public static void getMultipleValues(ArrayList attributeList, Hashtable multipleValuesSids) {
      getMultipleValues(attributeList, multipleValuesSids, "OBJECT_GUID");
   }

   public static void getMultipleValues(ArrayList attributeList, Hashtable multipleValuesSids, String tableKey) {
      try {
         ArrayList checkList = new ArrayList();

         for (int i = 0; i < attributeList.size(); i++) {
            Properties attributeProp = (Properties)attributeList.get(i);
            Integer relationalType = (Integer)attributeProp.get("RELATIONAL_TYPE");
            if (!relationalType.equals(new Integer(0))) {
               String tableName = attributeProp.getProperty("TABLE_NAME");
               String columnName = attributeProp.getProperty("ATTRIB_COLUMN_NAME");
               Integer attributeId = (Integer)attributeProp.get("ATTRIB_ID");
               if (!checkList.contains(tableName)) {
                  SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
                  String[] guids = new String[multipleValuesSids.size()];
                  int j = 0;

                  for (Enumeration e = multipleValuesSids.keys(); e.hasMoreElements(); j++) {
                     guids[j] = (String)e.nextElement();
                  }

                  Criteria crit = new Criteria(Column.getColumn(tableName, tableKey), guids, 8);
                  sq.setCriteria(crit);
                  sq.addSelectColumn(Column.getColumn(tableName, "*"));
                  DataObject dataObj = DBUtil.getPersistence().get(sq);
                  if (!dataObj.isEmpty()) {
                     Iterator it = dataObj.getRows(tableName);

                     while (it.hasNext()) {
                        Row r = (Row)it.next();
                        String s = (String)r.get(tableKey);
                        ArrayList tableValues = getTableAttributes(attributeList, tableName);
                        Hashtable attributeIds = (Hashtable)multipleValuesSids.get(s);

                        for (int k = 0; k < tableValues.size(); k++) {
                           Properties props = (Properties)tableValues.get(k);
                           ArrayList values = (ArrayList)attributeIds.get((Integer)props.get("ATTRIB_ID"));
                           if (values == null) {
                              values = new ArrayList();
                              attributeIds.put((Integer)props.get("ATTRIB_ID"), values);
                           }

                           values.add(r.get((String)props.get("COLUMN_NAME")));
                        }
                     }
                  }

                  checkList.add(tableName);
               }
            }
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception in getMultipleValues method :: " + var23.getMessage(), (Throwable)var23);
      }
   }

   public static Row getGeneratedReportDetails(Long generationId, Long loginId) {
      Row desc = null;

      try {
         Column col = Column.getColumn("ADSMObjectGenerationDetails", "REPORT_GENERATION_ID");
         Criteria criteria = new Criteria(col, generationId, 0);
         DataObject dataObj = DBUtil.getPersistence().get("ADSMObjectGenerationDetails", criteria);
         desc = dataObj.getRow("ADSMObjectGenerationDetails");
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getGeneratedReportDetails method :: " + var6.getMessage(), (Throwable)var6);
      }

      return desc;
   }

   public static void getCustomizedMultipleValues(Hashtable multipleValuesSids) {
      Enumeration e = multipleValuesSids.keys();

      while (e.hasMoreElements()) {
         Object guid = e.nextElement();
         Hashtable colVsValues = (Hashtable)multipleValuesSids.get(guid);
         Enumeration e1 = colVsValues.keys();

         while (e1.hasMoreElements()) {
            Integer attributeId = (Integer)e1.nextElement();
            ArrayList values = (ArrayList)colVsValues.get(attributeId);
            colVsValues.put(attributeId, values);
         }
      }
   }

   public static ArrayList getTableAttributes(ArrayList attributeList, String tableName) {
      ArrayList tableValues = new ArrayList();

      try {
         String baseTable = "ADSMAttributeDetails";
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(baseTable));
         sq.addSelectColumn(Column.getColumn(baseTable, "*"));
         sq.setCriteria(new Criteria(Column.getColumn(baseTable, "TABLE_NAME"), tableName, 0));
         DataObject obj = DBUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows(baseTable);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Properties p = new Properties();
               p.put("ATTRIB_ID", (Integer)r.get("ATTRIB_ID"));
               p.put("COLUMN_NAME", (String)r.get("ATTRIB_COLUMN_NAME"));
               tableValues.add(p);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception in getTableAttributes method :: " + var9.getMessage(), (Throwable)var9);
      }

      return tableValues;
   }

   public static String sendReportMail(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      String status = "adssp.common.text.mail_sent_success";
      JSONObject requestObject = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);
      String dir = requestObject.optString("STORAGE_PATH", null);
      dir = FileUtil.unmaskInstallationDir(dir);
      String[] params = new String[]{"MAIL_IDS", "AD_SUB", "AD_MSG", "PRIORITY"};
      String[] keys = new String[]{"EMAIL_ID", "MAIL_SUBJECT", "MAIL_CONTENT", "ADMIN_MAIL_PRIORITY"};
      JSONObject mailProps = new JSONObject();

      for (int i = 0; i < params.length; i++) {
         mailProps.put(keys[i], requestObject.optString(params[i], null));
      }

      String fileFormat = requestObject.optString("FILE_FORMAT", null);
      requestObject.put("REPORT_TYPE", fileFormat);
      String reportIdStr = requestObject.optString("REPORT_ID", null);
      Integer reportId = Integer.parseInt(reportIdStr);
      String isZip = requestObject.optString("IS_ZIP", null);
      mailProps.put("ATTACHMENT_TYPE", "FILE");
      String fileName = "ADSSPReports";
      DataObject obj = getReportDetails(reportId);
      Row r = obj.getFirstRow("ADSMReports");
      if (reportId >= 10 && (reportId <= 300 || reportId >= 310 || reportId == 306)) {
         if (reportId == 306) {
            String[] domains = request.getParameterValues("domains");
            if (domains != null && domains.length > 0) {
               JSONObject domainOUList = (JSONObject)requestObject.get("domainOUList");
               request.setAttribute("ouList", (JSONArray)domainOUList.get(domains[0]));
            }
         }

         String domainName = requestObject.optString("DOMAIN_NAME", null);
         fileName = getSSPReportName(reportIdStr) + (domainName != null && !"111".equals(reportIdStr) ? "_" + domainName : "");
         if (fileName.contains("/")) {
            fileName = fileName.replace("/", "_");
         }

         request.setAttribute("reportFileName", fileName);
         dir = SchedulerHandler.makeDirectory(fileName, dir);
         request.setAttribute("STORAGE_PATH", dir);
         mailProps.put("STORAGE_PATH", dir);
         ReportExporter.getInstance().generateReport(request, response, reportIdStr, fileFormat, requestObject);
         String reportName = (String)r.get("REPORT_NAME");
         mailProps.put("SCHEDULE_NAME", rb.getString(reportName));
      } else {
         new JSONObject();
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         AbstractListener listener = (AbstractListener)session.getAttribute("REPORT_LISTENER");
         Long generationId = listener.getGenerationId();
         Map inputParams = getReportParams(generationId);
         Row row = getGeneratedReportDetails(generationId, loginId);
         if (reportId != null) {
            JSONObject attachmentType = ReportExportUtil.getExportSettings(fileFormat, reportId);
            inputParams.put("EXS_LOGO_PATH", attachmentType.get("EXS_LOGO_PATH"));
            inputParams.put("EXS_LOGO_IN_ALL_HEADER", attachmentType.get("EXS_LOGO_IN_ALL_HEADER"));
            inputParams.put("reportType", fileFormat);
            String exsDescription = attachmentType.optString("EXS_DESCRIPTION", null);
            inputParams.put("EXS_DESCRIPTION", exsDescription);
            inputParams.put(
               "date", ((SimpleDateFormat)TimeZoneUtil.getCustomDateFormat(requestObject).get("simpleDateFormat")).format(new Date(System.currentTimeMillis()))
            );
            if (rb.getString(exsDescription) != null) {
               if (reportId == 2) {
                  String STEPDays = "7";
                  String STEPDomain = "";
                  if (inputParams.get("STEPDays") != null) {
                     STEPDays = (String)inputParams.get("STEPDays");
                  }

                  if (requestObject.has("DOMAIN_NAME")) {
                     STEPDomain = requestObject.optString("DOMAIN_NAME", null);
                  }

                  exsDescription = MessageFormat.format(rb.getString(exsDescription), STEPDays, STEPDomain);
                  if (exsDescription.indexOf("%days%") != -1) {
                     exsDescription = exsDescription.replace("%days%", STEPDays);
                  }

                  if (exsDescription.indexOf("%domainName%") != -1) {
                     exsDescription = exsDescription.replace("%domainName%", STEPDomain);
                  }

                  inputParams.put("EXS_DESCRIPTION", exsDescription);
               } else {
                  inputParams.put("EXS_DESCRIPTION", rb.getString(exsDescription));
               }
            }
         }

         ArrayList attributelist = null;
         attributelist = ReportAttributeHandler.getInstance().getViewColumn(reportId);

         for (int i = 0; i < attributelist.size(); i++) {
            if (((String)((Properties)attributelist.get(i)).get("ATTRIB_COLUMN_NAME")).equals("LOGON_HOURS")) {
               attributelist.remove(i);
            }
         }

         if (fileFormat == null) {
            fileFormat = "";
         }

         String reportFileName = (String)r.get("REPORT_FILE_NAME");
         String reportName = (String)r.get("REPORT_NAME");
         String basepath = request.getSession().getServletContext().getRealPath("/");
         reportFileName = basepath + "resources" + File.separator + "jasperreports" + File.separator + "jrxml" + File.separator + reportFileName;
         request.setAttribute("reportFileName", fileName);
         dir = SchedulerHandler.makeDirectory(fileName, dir);
         request.setAttribute("STORAGE_PATH", dir);
         listener.exportReport(reportFileName, fileFormat, attributelist, inputParams, request, response, "true");
         mailProps.put("SCHEDULE_NAME", rb.getString(reportName));
      }

      mailProps.put("DIRECTORY_PATH", dir);
      String attachmentType = isZip.equalsIgnoreCase("true") ? "ZIP" : "FILE";
      ReportExporter.checkAndProtectReportAttachment(mailProps, dir, attachmentType, fileFormat);
      mailProps.put("actionName", "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_sendmail")
         .put("scheduleName", mailProps.get("SCHEDULE_NAME"))
         .put("DOMAIN_NAME", "ADSelfService Plus Authentication");
      mailToAdmin(mailProps, true);
      LOGGER.log(Level.INFO, "mailProps in MailReportAction" + mailProps);
      if (!mailProps.optString("MAIL_STATUS").equalsIgnoreCase("adssp.common.text.mail_sent_success")) {
         throw new Exception(mailProps.optString("MAIL_STATUS"));
      } else {
         return status;
      }
   }

   public static void exportReport(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);
         Integer reportId = Integer.parseInt(requestObject.optString("REPORT_ID", null));
         String reportIdStr = requestObject.optString("REPORT_ID", null);
         String reportType = requestObject.optString("REPORT_TYPE", null);
         requestObject.put("LOGIN_ID", AuthUtil.getUserCredential().getLoginId());
         if (reportId != 1 && reportId != 2 && reportId != 3) {
            ReportExporter.getInstance().generateReport(request, response, reportIdStr, reportType, requestObject);
         } else {
            HttpSession session = request.getSession();
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            AbstractListener listener = (AbstractListener)session.getAttribute("REPORT_LISTENER");
            Long generationId = listener.getGenerationId();
            Row row = getGeneratedReportDetails(generationId, loginId);
            Long time = (Long)row.get("CREATION_TIME");
            Map inputParams = getReportParams(generationId);
            inputParams.put("date", ((SimpleDateFormat)TimeZoneUtil.getCustomDateFormat(requestObject).get("simpleDateFormat")).format(new Date(time)));
            if (reportId != null) {
               JSONObject exportSettings = ReportExportUtil.getExportSettings(reportType, reportId);
               inputParams.put("EXS_LOGO_PATH", exportSettings.get("EXS_LOGO_PATH"));
               inputParams.put("EXS_LOGO_IN_ALL_HEADER", exportSettings.get("EXS_LOGO_IN_ALL_HEADER"));
               inputParams.put("reportType", reportType);
               String exsDescription = exportSettings.optString("EXS_DESCRIPTION", null);
               inputParams.put("EXS_DESCRIPTION", exsDescription);
               if (rb.getString(exsDescription) != null) {
                  if (reportId == 2) {
                     String STEPDays = "7";
                     String STEPDomain = "";
                     if (inputParams.get("STEPDays") != null) {
                        STEPDays = (String)inputParams.get("STEPDays");
                     }

                     if (requestObject.optString("DOMAIN_NAME", null) != null) {
                        STEPDomain = requestObject.optString("DOMAIN_NAME", null);
                     }

                     exsDescription = MessageFormat.format(rb.getString(exsDescription), STEPDays, STEPDomain);
                     if (exsDescription.indexOf("%days%") != -1) {
                        exsDescription = exsDescription.replace("%days%", STEPDays);
                     }

                     if (exsDescription.indexOf("%domainName%") != -1) {
                        exsDescription = exsDescription.replace("%domainName%", STEPDomain);
                     }

                     inputParams.put("EXS_DESCRIPTION", exsDescription);
                  } else {
                     inputParams.put("EXS_DESCRIPTION", rb.getString(exsDescription));
                  }
               }
            }

            ArrayList attributelist = ReportAttributeHandler.getInstance().getViewColumn(reportId);

            for (int i = 0; i < attributelist.size(); i++) {
               if (((String)((Properties)attributelist.get(i)).get("ATTRIB_COLUMN_NAME")).equals("LOGON_HOURS")) {
                  attributelist.remove(i);
               }
            }

            if (reportType == null) {
               reportType = "";
            }

            DataObject obj = getReportDetails(reportId);
            Row r = obj.getFirstRow("ADSMReports");
            String reportFileName = (String)r.get("REPORT_FILE_NAME");
            String basepath = request.getSession().getServletContext().getRealPath("/");
            reportFileName = basepath + "resources" + File.separator + "jasperreports" + File.separator + "jrxml" + File.separator + reportFileName;
            listener.exportReport(reportFileName, reportType, attributelist, inputParams, request, response, "true");
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception in exportReport method :: " + var19.getMessage(), (Throwable)var19);
      }
   }

   public static void getMultipleValuesFromJSON(ArrayList attributeList, Hashtable multipleValuesSids, String tableKey) {
      try {
         ArrayList checkList = new ArrayList();

         for (int i = 0; i < attributeList.size(); i++) {
            JSONObject attributeProp = (JSONObject)attributeList.get(i);
            Integer relationalType = (Integer)attributeProp.get("RELATIONAL_TYPE");
            if (!relationalType.equals(new Integer(0))) {
               String tableName = attributeProp.optString("TABLE_NAME");
               String columnName = attributeProp.optString("ATTRIB_COLUMN_NAME");
               Integer attributeId = (Integer)attributeProp.get("ATTRIB_ID");
               if (!checkList.contains(tableName)) {
                  SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
                  String[] guids = new String[multipleValuesSids.size()];
                  int j = 0;

                  for (Enumeration e = multipleValuesSids.keys(); e.hasMoreElements(); j++) {
                     guids[j] = (String)e.nextElement();
                  }

                  Criteria crit = new Criteria(Column.getColumn(tableName, tableKey), guids, 8);
                  sq.setCriteria(crit);
                  sq.addSelectColumn(Column.getColumn(tableName, "*"));
                  DataObject dataObj = DBUtil.getPersistence().get(sq);
                  if (!dataObj.isEmpty()) {
                     Iterator it = dataObj.getRows(tableName);

                     while (it.hasNext()) {
                        Row r = (Row)it.next();
                        String s = (String)r.get(tableKey);
                        ArrayList tableValues = getTableAttributes(attributeList, tableName);
                        Hashtable attributeIds = (Hashtable)multipleValuesSids.get(s);

                        for (int k = 0; k < tableValues.size(); k++) {
                           Properties props = (Properties)tableValues.get(k);
                           ArrayList values = (ArrayList)attributeIds.get((Integer)props.get("ATTRIB_ID"));
                           if (values == null) {
                              values = new ArrayList();
                              attributeIds.put((Integer)props.get("ATTRIB_ID"), values);
                           }

                           values.add(r.get((String)props.get("COLUMN_NAME")));
                        }
                     }
                  }

                  checkList.add(tableName);
               }
            }
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception in getMultipleValuesFromJSON method :: " + var23.getMessage(), (Throwable)var23);
      }
   }

   public static JSONArray getColumnDataFilterOptions(HttpServletRequest request, Long colId) {
      JSONArray filterOptions = new JSONArray();

      try {
         int reportId = Integer.parseInt(request.getParameter("REPORT_ID"));
         String domainName = request.getParameter("DOMAIN_NAME") != null ? request.getParameter("DOMAIN_NAME") : "";
         boolean isADSSPDomain = CommonUtil.isADSSPDomain(domainName);
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         String tableName = "SSPReportFilterOptions";
         String serverKeycolumn = "FILTER_OPTION_VALUE";
         String clientKeycolumn = "FILTER_OPTION_DISPLAY_KEY";
         Criteria crit = new Criteria(Column.getColumn(tableName, "COLUMN_ID"), colId, 0);
         crit = crit.and(new Criteria(Column.getColumn(tableName, "REPORT_ID"), reportId, 0));
         if (isADSSPDomain) {
            if (2204L != colId && 2304L != colId && 2600L != colId) {
               crit = crit.and(new Criteria(Column.getColumn(tableName, serverKeycolumn), FILTERS_OPTION_NOT_AVAIL_FOR_ADSSP, 9));
            } else {
               crit = crit.and(new Criteria(Column.getColumn(tableName, serverKeycolumn), ADSSP_NOT_AVAILABLE_AUTH_LISTS, 9));
            }
         }

         if (isLocalUserDomain) {
            if (2204L != colId && 2304L != colId && 2600L != colId) {
               if (reportId == 130 || reportId == 134 || reportId == 112 && 5004L == colId) {
                  crit = crit.and(
                     new Criteria(Column.getColumn(tableName, reportId == 112 ? clientKeycolumn : serverKeycolumn), LOCAL_USER_NOT_AVAIL_FILTER_OPTIONS, 9)
                  );
               } else {
                  crit = crit.and(new Criteria(Column.getColumn(tableName, serverKeycolumn), LOCAL_USER_NOT_AVAIL_FILTER_OPTIONS, 9));
                  crit = crit.and(new Criteria(Column.getColumn(tableName, serverKeycolumn), new String[]{"adssp.mfa.access_mode.desktop"}, 9));
               }
            } else {
               crit = crit.and(new Criteria(Column.getColumn(tableName, serverKeycolumn), LOCAL_USER_NOT_AVAILABLE_AUTH_LISTS, 9));
            }
         }

         if (2902L == colId) {
            String[] filter = new String[]{
               "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_password_expire_notificaiton",
               "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_account_expire_notificaiton"
            };
            crit = crit.and(new Criteria(Column.getColumn(tableName, serverKeycolumn), filter, isADSSPDomain ? 8 : 9));
         } else if (2702L == colId && reportId == 137) {
            crit = crit.and(new Criteria(Column.getColumn(tableName, serverKeycolumn), MFA_TRUSTED_MACHINE_EXCLUDE_FITLERS, 9));
         } else if (3502L == colId) {
            String[] filter;
            if (isADSSPDomain) {
               filter = new String[]{
                  "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton",
                  "adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton",
                  "adssp.reports.audit_report.notification_delivery_report.vc_login",
                  "adssp.reports.audit_report.notification_delivery_report.backup_code_notificaiton",
                  "adssp.admin.server_settings.test_mail_notification",
                  "adssp.admin.server_settings.test_sms_notification",
                  "adssp.reports.audit_report.notification_delivery_report.clickatell_credit_notification",
                  "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_restrictuser",
                  "adssp.reports.audit_report.notification_delivery_report.mail_to_admin_gina"
               };
            } else if (isLocalUserDomain) {
               filter = new String[]{
                  "adssp.reports.audit_report.notification_delivery_report.enrollment_ack_notification",
                  "adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton",
                  "adssp.reports.audit_report.notification_delivery_report.vc_login",
                  "adssp.reports.audit_report.notification_delivery_report.block_user_notification",
                  "adssp.reports.audit_report.notification_delivery_report.unblock_user_notification",
                  "adssp.admin.policies.policy_config.blocked_notification",
                  "adssp.admin.policies.policy_config.unblocked_notification"
               };
            } else {
               filter = new String[]{
                  "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton",
                  "adssp.reports.audit_report.notification_delivery_report.verification_code_notificaiton",
                  "adssp.reports.audit_report.notification_delivery_report.vc_login",
                  "adssp.reports.audit_report.notification_delivery_report.vc_secure_link",
                  "adssp.reports.audit_report.notification_delivery_report.unlock_account_notificaiton",
                  "adssp.reports.audit_report.notification_delivery_report.self_update_ack_notification",
                  "adssp.reports.audit_report.notification_delivery_report.reset_password_notificaiton",
                  "adssp.reports.audit_report.notification_delivery_report.mail_to_manager_step",
                  "adssp.reports.audit_report.notification_delivery_report.enrollment_ack_notification",
                  "adssp.reports.audit_report.notification_delivery_report.change_password_notificaiton",
                  "adssp.admin.policies.policy_config.blocked_notification",
                  "adssp.admin.policies.policy_config.unblocked_notification",
                  "adssp.mdm.installation.notification_name",
                  "adssp.reports.audit_report.notification_delivery_report.mail_to_admin",
                  "adssp.reports.audit_report.notification_delivery_report.mfa_notificaiton"
               };
            }

            crit = crit.and(new Criteria(Column.getColumn(tableName, serverKeycolumn), filter, 8));
         }

         if (3503L == colId && isLocalUserDomain) {
            String[] filter = new String[]{
               "adssp.reports.audit_report.notification_delivery_report.mail", "adssp.reports.audit_report.notification_delivery_report.sms"
            };
            crit = crit.and(new Criteria(Column.getColumn(tableName, serverKeycolumn), filter, 8));
         }

         SortColumn sort = new SortColumn(new Column(tableName, "FILTER_OPTION_DISPLAY_KEY"), true);
         SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
         sq.addSelectColumn(Column.getColumn(tableName, "*"));
         sq.setCriteria(crit);
         if (sort != null) {
            sq.addSortColumn(sort);
         }

         DataObject dataObj = DBUtil.getPersistence().get(sq);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows(tableName);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               JSONObject filterOptionsObj = new JSONObject();
               filterOptionsObj.put("SERVER_VALUE", r.get(serverKeycolumn));
               filterOptionsObj.put("CLIENT_VALUE", r.get(clientKeycolumn));
               filterOptions.put(filterOptionsObj);
            }

            if (2702L == colId && reportId == 137) {
               JSONObject filterOptionsObj = new JSONObject();
               filterOptionsObj.put("SERVER_VALUE", "adssp.mfa.module.machine.mfa");
               filterOptionsObj.put("CLIENT_VALUE", "adssp.mfa.module.machine.mfa");
               filterOptions.put(filterOptionsObj);
            }
         }
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, "Exception in getColumnDataFilterOptions method :: " + var17.getMessage(), (Throwable)var17);
      }

      return filterOptions;
   }

   public static JSONObject getSortingProp(JSONArray list, String propertyName, String propertyValue) {
      JSONObject sortingProp = new JSONObject();

      try {
         for (int i = 0; i < list.length(); i++) {
            JSONObject p = (JSONObject)list.get(i);
            String columnName = (String)p.get("ATTRIB_COLUMN_NAME");
            int id = (Integer)p.get("ATTRIB_ID");
            if (i == 0) {
               sortingProp.put("ATTRIB_ID", id);
               sortingProp.put("ATTRIB_COLUMN_NAME", columnName);
            }

            if (String.valueOf(p.get(propertyName)).equalsIgnoreCase(propertyValue)) {
               sortingProp.put("ATTRIB_ID", id);
               sortingProp.put("ATTRIB_COLUMN_NAME", columnName);
               break;
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getSortingProp method :: " + var8.getMessage(), (Throwable)var8);
      }

      return sortingProp;
   }

   public static String getReportCategory(int reportId) {
      String reportCategory = "AuditReports";

      try {
         if (reportId == 1 || reportId == 2 || reportId == 3 || 308 == reportId) {
            reportCategory = "ADReports";
         } else if (reportId == 101
            || reportId == 102
            || reportId == 103
            || reportId == 106
            || reportId == 108
            || reportId == 110
            || reportId == 111
            || reportId == 112
            || reportId == 130
            || reportId == 131
            || reportId == 132
            || reportId == 133
            || reportId == 119
            || reportId == 136
            || 137 == reportId
            || reportId == 134
            || 118 == reportId
            || 403 == reportId
            || 404 == reportId
            || reportId == 120
            || 113 == reportId
            || 114 == reportId) {
            reportCategory = "AuditReports";
         } else if (reportId != 401 && reportId != 402 && reportId != 403 && reportId != 404) {
            reportCategory = "EnrollmentReports";
         } else {
            reportCategory = "AgentReports";
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in getReportCategory method :: " + var3.getMessage(), (Throwable)var3);
      }

      return reportCategory;
   }

   public static String convertSearchString(String searchString, JSONArray columnList) {
      if (searchString != null && searchString != "") {
         String[] splittedStr = searchString.split(Pattern.quote("||"));

         for (String param : splittedStr) {
            String columnName = "";
            String[] arr = param.split("=", 2);
            columnName = getColumnName(columnList, arr[0].substring("SEARCH_".length()));
            searchString = searchString.replace(arr[0], columnName);
         }
      }

      return searchString;
   }

   public static String getColumnName(JSONArray columnList, String columnId) {
      try {
         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnListObj = columnList.getJSONObject(i);
            if (columnListObj.getInt("ATTRIB_ID") == Integer.parseInt(columnId)) {
               return columnListObj.optString("ATTRIB_COLUMN_NAME", null);
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception in getColumnName method :: " + var4.getMessage(), (Throwable)var4);
      }

      return "";
   }

   public static JSONObject getCategoryIdVSReportId(JSONArray reportIds) {
      JSONObject categoryIdVSReportId = new JSONObject();

      try {
         for (int i = 0; i < reportIds.length(); i++) {
            DataObject obj = getReportDetails((Integer)reportIds.get(i));
            Row r = obj.getFirstRow("ADSMReports");
            String categoryId = String.valueOf((Long)r.get("SUB_CATEGORY_ID"));
            JSONArray reportIdArr = categoryIdVSReportId.optJSONArray(categoryId);
            if (reportIdArr == null) {
               reportIdArr = new JSONArray();
            }

            reportIdArr.put(reportIds.get(i));
            categoryIdVSReportId.put(categoryId, reportIdArr);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getCategoryIdVSReportId method :: " + var7.getMessage(), (Throwable)var7);
      }

      return categoryIdVSReportId;
   }

   public static ArrayList getCategoryIds(ArrayList reportIds) {
      ArrayList categoryIds = new ArrayList();

      try {
         for (int i = 0; i < reportIds.size(); i++) {
            DataObject obj = getReportDetails(reportIds.get(i));
            Row r = obj.getFirstRow("ADSMReports");
            Long categoryId = (Long)r.get("SUB_CATEGORY_ID");
            if (!categoryIds.contains(categoryId)) {
               categoryIds.add(categoryId);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getCategoryIds method :: " + var6.getMessage(), (Throwable)var6);
      }

      return categoryIds;
   }

   public static void setUIFields(HttpServletRequest request, int reportId, String reportcategory, JSONObject reportData, JSONObject requestObject) {
      try {
         HttpSession session = request.getSession();
         boolean allowDisEnroll = ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.DISENROLL_USER_ACTION);
         boolean allowDeleteLicUser = ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.DELETE_USER_ACTION);
         boolean showScheduleReportOption = ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.REPORTS_SCHEDULERS_ACION);
         boolean allowOfflineDisEnroll = ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.DISENROLL_OFFLINE_USER_ACTION);
         boolean allowDeleteTrust = ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.DELETE_MFA_TRUST);
         boolean allowUnblock = ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.UNBLOCK_USER_ACTION);
         boolean showReportMoreOption = ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.REPORTS_MAIL_EXPORT);
         boolean allowFIDOCredentialsDisEnroll = ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.DISENROLL_FIDO_CREDENTIALS_ACTION);
         reportData.put("SHOW_DOMAIN_FIELD", true);
         reportData.put("SHOW_OU_FIELD", true);
         reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", showScheduleReportOption);
         reportData.put("SHOW_EXPORT_FIELD", showReportMoreOption);
         reportData.put("SHOW_MORE_FIELD", showReportMoreOption);
         reportData.put("SHOW_GENERATE_BUTTON_FIELD", true);
         reportData.put("SHOW_STOP_BUTTON_FIELD", false);
         reportData.put("TECHNICIAN_SELF_ACTION_ALLOWED", false);
         reportData.put("SHOW_MIGRATION_POPUP", false);
         Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(reportData.optString("DOMAIN_NAME"));
         Boolean isNonADDomain = CommonUtil.isNonADDomain(reportData.optString("DOMAIN_NAME", ""));
         if ("AuditReports".equalsIgnoreCase(reportcategory)) {
            String reportType = AuditReportHandler.getAuditCategoryType(String.valueOf(reportId));
            reportData.put("SHOW_DATE_FIELD", true);
            reportData.put("SHOW_FILTER_FIELD", true);
            reportData.put("SHOW_CUSTOMIZE_COLUMN_FIELD", reportId != 112 && reportId != 120);
            if (reportId == 111) {
               reportData.put("SHOW_DOMAIN_FIELD", false);
            } else if (reportId == 110) {
               reportData.put("SHOW_OU_FIELD", !CommonUtil.isADSSPDomain(reportData.optString("DOMAIN_NAME", "")));
               if (CommonUtil.isADSSPDomain(reportData.optString("DOMAIN_NAME", ""))) {
                  reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
               }
            } else if (reportId == 106) {
               String migrationStatus = ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_STATE");
               String mfaFailureCreatedTimeStr = ADSSPPersUtil.getSyMParameter("MFA_FAILURE_REPORT_CREATED_TIME");
               Calendar calendar = Calendar.getInstance();
               calendar.setTimeInMillis(System.currentTimeMillis());
               calendar.add(2, -3);
               long mfaFailureReportCreatedTime = StringUtil.isEmpty(mfaFailureCreatedTimeStr) ? 0L : Long.valueOf(mfaFailureCreatedTimeStr);
               boolean isMigrationNotStarted = MFAAuditConstants.MigrationProcessStatus.YET_TO_START.getStatusMessage().equalsIgnoreCase(migrationStatus);
               reportData.put("IS_MIGRATION_NOT_STARTED", isMigrationNotStarted && mfaFailureReportCreatedTime >= calendar.getTimeInMillis());
               reportData.put("IS_MIGRATION_RUNNING", MFAAudit.isMigrationRunning());
               reportData.put("SHOW_BACK_OPTION", true);
            } else if (reportId == 112) {
               reportData.put("SHOW_DOMAIN_FIELD", false);
               reportData.put("SHOW_OU_FIELD", !PolicyHandler.getTechnicianPolicyID().equals(reportData.optLong("POLICY_ID")));
               reportData.put("SELECT_FIELD", reportData.optBoolean("UNBLOCK_FIELD", false) ? allowUnblock : reportData.optBoolean("UNBLOCK_FIELD", false));
               reportData.put("SHOW_DATE_FIELD", false);
               reportData.put("SHOW_FILTER_FIELD", true);
               reportData.put("SHOW_POLICY_FIELD", true);
               reportData.put("SHOW_UNBLOCK_USER_FIELD", true);
               reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
               reportData.put("SHOW_EXPORT_FIELD", false);
               reportData.put("SHOW_MORE_FIELD", false);
               reportData.put("SHOW_BLOCKED_USER_HISTORY_BUTTON", true);
            } else if (reportId == 120) {
               reportData.put("SHOW_OU_FIELD", false);
               reportData.put("SELECT_FIELD", false);
               reportData.put("SELECT_ALL_FIELD", false);
               reportData.put("SHOW_FILTER_FIELD", false);
               reportData.put("SHOW_BACK_OPTION", true);
            } else if (reportId == 136 || 137 == reportId) {
               int totalCount = reportData.optInt("TOTALCOUNT");
               int totalTechnicianCount = reportData.optInt("TOTAL_TECHNICIAN_COUNT");
               boolean selectField = (totalCount <= 0 || totalCount != totalTechnicianCount) && totalCount != 0 && allowDeleteTrust;
               reportData.put("SELECT_FIELD", selectField);
               reportData.put("SHOW_DATE_FIELD", false);
               reportData.put("SHOW_FILTER_FIELD", true);
               reportData.put("SHOW_DELETE_TRUST_FIELD", allowDeleteTrust);
               reportData.put("SHOW_CUSTOMIZE_COLUMN_FIELD", true);
               reportData.put("TECHNICIAN_SELF_ACTION_ALLOWED", true);
            }

            if (CommonUtil.isADSSPDomain(reportData.optString("DOMAIN_NAME", ""))) {
               reportData.put("SHOW_OU_FIELD", false);
               reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
               reportData.put("SHOW_EXPORT_FIELD", showReportMoreOption && ADSSP_DOMAIN_EXPORT_AVAILABLE_REPORT_IDS.contains(reportId));
               reportData.put("SHOW_MORE_FIELD", showReportMoreOption && ADSSP_DOMAIN_EXPORT_AVAILABLE_REPORT_IDS.contains(reportId));
            }

            if (isLocalUserDomain) {
               reportData.put("SHOW_OU_FIELD", false);
               reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
               reportData.put("SHOW_EXPORT_FIELD", showReportMoreOption && LOCAL_USER_EXPORT_AVAILABLE_REPORT_IDS.contains(reportId));
               reportData.put("SHOW_MORE_FIELD", showReportMoreOption && LOCAL_USER_EXPORT_AVAILABLE_REPORT_IDS.contains(reportId));
            }
         } else if ("EnrollmentReports".equalsIgnoreCase(reportcategory)) {
            if (reportId == 107) {
               reportData.put("DELETE_LICENSE_FIELD", allowDeleteLicUser);
               reportData.put("SHOW_LICENSE_USER_TYPE_FIELD", true);
               reportData.put("SHOW_LICENSE_INFO_FIELD", true);
               if (reportData.optBoolean("IS_USER_DISCLAIMER_ENABLED", false) && !isLocalUserDomain) {
                  reportData.put("RESET_DISCLAIMER_FIELD", allowDeleteLicUser);
               }

               if (isNonADDomain) {
                  reportData.put("SHOW_OU_FIELD", false);
                  reportData.put("SHOW_LICENSE_USER_TYPE_FIELD", true);
                  reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
                  reportData.put("SHOW_EXPORT_FIELD", false);
                  reportData.put("SHOW_MORE_FIELD", false);
               }

               if (!allowDeleteLicUser) {
                  reportData.put("SELECT_FIELD", false);
                  reportData.put("SELECT_ALL_FIELD", false);
               }
            } else if (reportId == 105) {
               reportData.put("SHOW_CUSTOMIZE_COLUMN_FIELD", !reportData.optBoolean("IS_ADSSP_DOMAIN"));
               reportData.put("SHOW_NOTIFIED_USERS_ONLY_FIELD", true);
               reportData.put("SHOW_NOTIFIED_USERS_ONLY_FIELD", true);
            } else if (reportId == 104) {
               reportData.put("SHOW_CUSTOMIZE_COLUMN_FIELD", !reportData.optBoolean("IS_ADSSP_DOMAIN") && !reportData.getBoolean("IS_LOCAL_USER_DOMAIN"));
               reportData.put("DISENROLL_FIELD", allowDisEnroll);
               reportData.put("DELETE_LICENSE_FIELD_IN_DISENROLL", allowDeleteLicUser);
               if (CommonUtil.isADSSPDomain(reportData.optString("DOMAIN_NAME", ""))) {
                  reportData.put("DELETE_LICENSE_FIELD_IN_DISENROLL", false);
               }

               if (!allowDisEnroll) {
                  reportData.put("SELECT_FIELD", false);
                  reportData.put("SELECT_ALL_FIELD", false);
               }

               if (isNonADDomain) {
                  reportData.put("SHOW_OU_FIELD", false);
                  reportData.put("SHOW_MORE_FIELD", false);
                  reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
                  reportData.put("SHOW_EXPORT_FIELD", false);
               }
            } else if (reportId == 116) {
               reportData.put("OFFLINE_DISENROLL_FIELD", allowOfflineDisEnroll);
               if (!allowOfflineDisEnroll) {
                  reportData.put("SELECT_FIELD", false);
                  reportData.put("SELECT_ALL_FIELD", false);
               }

               if (isLocalUserDomain) {
                  reportData.put("SHOW_OU_FIELD", false);
                  reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
               }
            } else if (reportId == 115) {
               reportData.put("SHOW_PUSH_REG_DEVICE_TYPE_FIELD", true);
               reportData.put("DELETE_FIELD", true);
            } else if (reportId == 109) {
               if (isNonADDomain) {
                  reportData.put("SHOW_OU_FIELD", false);
                  reportData.put("SHOW_MORE_FIELD", false);
                  reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
                  reportData.put("SHOW_EXPORT_FIELD", false);
               }
            } else if (reportId == 117) {
               reportData.put("SHOW_FILTER_FIELD", true);
               reportData.put("FIDO_CREDENTIAL_DISENROLL_FIELD", allowFIDOCredentialsDisEnroll);
               int totalCount = reportData.optInt("TOTALCOUNT");
               int totalTechnicianCount = reportData.optInt("TOTAL_TECHNICIAN_COUNT");
               boolean selectField = (totalCount <= 0 || totalCount != totalTechnicianCount) && totalCount != 0 && allowFIDOCredentialsDisEnroll;
               reportData.put("SELECT_FIELD", selectField);
               if (CommonUtil.isADSSPDomain(reportData.optString("DOMAIN_NAME", ""))) {
                  reportData.put("SHOW_OU_FIELD", false);
                  reportData.put("SHOW_MORE_FIELD", false);
                  reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
                  reportData.put("SHOW_EXPORT_FIELD", false);
               }
            }
         } else if ("AgentReports".equalsIgnoreCase(reportcategory)) {
            reportData.put("SHOW_FILTER_FIELD", true);
            if (isLocalUserDomain) {
               reportData.put("SHOW_OU_FIELD", false);
               reportData.put("SHOW_SCHEDULE_REPORTS_FIELD", false);
            }
         } else if ("ADReports".equalsIgnoreCase(reportcategory)) {
            reportData.put("SHOW_STOP_BUTTON_FIELD", true);
            reportData.put("SHOW_CUSTOMIZE_COLUMN_FIELD", true);
            if (reportId == 2) {
               reportData.put("SHOW_STEP_DATE_FIELD", true);
               reportData.put("SHOW_EXCLUDE_FIELD", true);
            } else if (reportId == 3) {
               reportData.put("SHOW_EXCLUDE_FIELD", true);
            }
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception in setUIFields method :: " + var23.getMessage(), (Throwable)var23);
      }
   }

   public static String getReportDescription(Integer reportId, JSONObject requestObj) {
      String reportDescription = "";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObj);
      HttpSession session = (HttpSession)requestObj.opt("SESSION");
      boolean isOperator = ADSSPRoleHandler.isOperator((ArrayList)session.getAttribute("ROLES"));

      try {
         DataObject obj = getReportDetails(reportId);
         Row r = obj.getFirstRow("ADSMReports");
         reportDescription = (String)r.get("DESCRIPTION");
         if (reportId == 2 || reportId == 3) {
            reportDescription = rb.getString(reportDescription)
               + " "
               + (!isOperator ? rb.getString("adssp.reports.notify_users_before_expire_text_details") : "");
         }

         if (reportId == 113 && Integer.parseInt(ADSSPPersUtil.getSyMParameter("ORIGIN_BUILD_NUMBER")) < 6307) {
            reportDescription = "adssp.xml.reports.desc_application_access_report_info";
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in getReportDescription method :: " + var8.getMessage(), (Throwable)var8);
      }

      return reportDescription;
   }

   public static HashMap getReportParams(Long generationId) {
      HashMap reportParams = new HashMap();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPReportParams", "REPORT_GENERATION_ID"), generationId, 0);
         DataObject obj = DBUtil.getPersistence().get("SSPReportParams", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("SSPReportParams");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               reportParams.put((String)r.get("PARAM_NAME"), (String)r.get("PARAM_VALUE"));
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in getReportParams method :: " + var6.getMessage(), (Throwable)var6);
      }

      return reportParams;
   }

   public static void updateReportParams(Hashtable params, Long generationId) {
      try {
         DataObject dObj = DBUtil.getPersistence().constructDataObject();

         for (String key : params.keySet()) {
            String value = (String)params.get(key);
            if (value != null && !"".equals(value)) {
               Row r = new Row("SSPReportParams");
               r.set("REPORT_GENERATION_ID", generationId);
               r.set("PARAM_NAME", key);
               r.set("PARAM_VALUE", value);
               dObj.addRow(r);
               DBUtil.getPersistence().add(dObj);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception in updateReportParams method :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static String getMailFromAddress() {
      String fromAddress = "SelfService@noreply.com";

      try {
         Properties mailProp = ServerUtil.getMailServerSettings();
         fromAddress = (String)mailProp.get("FROM_ADDRESS");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in getMailFromAddress method :: " + var2.getMessage(), (Throwable)var2);
      }

      return fromAddress;
   }

   public static void resetPassword(Long generationId, Long scheduleId) {
      try {
         Long loginId = new Long(1L);
         IDMAPIFactory.getInstance();
         Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
         Boolean isCustomPwd = true;
         Long policyId = null;
         String statusMessage = "";
         Integer statusId = 1;
         Boolean isProceedSS = true;
         Criteria c = new Criteria(Column.getColumn("SchedulerConfiguration", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = DBUtil.getPersistence().get("SchedulerConfiguration", c);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("SchedulerConfiguration");
            policyId = (Long)r.get("POLICY_ID");
         }

         JSONObject hash = PolicyHandler.getPolicyInfo(policyId, SchedulerHandler.RESET_TASK_ID);
         String automatic = "0";
         JSONObject policyProps = new JSONObject();
         if (hash.length() > 0) {
            Row policy = (Row)hash.get("policy");
            automatic = (String)policy.get("AUTOMATIC");
            if (hash.has("policyProps")) {
               policyProps = hash.getJSONObject("policyProps");
            }
         }

         if (automatic.equalsIgnoreCase("1")) {
            JSONArray colNames = new JSONArray();
            colNames.put("CHANGE_PWD_AFTER_ARP");
            colNames.put("UPDATE_ALL_DC");
            JSONObject generalValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPPolicyGeneral");
            String cPANLogon = generalValues.optString("CHANGE_PWD_AFTER_ARP");
            String allDC = generalValues.optString("UPDATE_ALL_DC");
            String logonName = "";
            String domainName = "";
            Connection connection = null;
            DataSet dataSet = null;

            try {
               Table resultTable = Table.getTable("ADSMUserReportResult");
               SelectQuery query = new SelectQueryImpl(resultTable);
               Join join = new Join(resultTable, Table.getTable("ADSMUserGeneralDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
               Join join1 = new Join(resultTable, Table.getTable("ADSMUserAccountDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
               query.addJoin(join);
               query.addJoin(join1);
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "DOMAIN_NAME"));
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "SID_STRING"));
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"));
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "DISTINGUISHED_NAME"));
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"));
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "EMAIL_ADDRESS"));
               query.setCriteria(new Criteria(Column.getColumn("ADSMUserReportResult", "REPORT_GENERATION_ID"), generationId, 0));
               RelationalAPI relationalAPI = RelationalAPI.getInstance();
               connection = relationalAPI.getConnection();
               dataSet = relationalAPI.executeQuery(query, connection);
               String fromAddress = getMailFromAddress();

               while (dataSet.next()) {
                  isProceedSS = true;
                  domainName = (String)dataSet.getValue("DOMAIN_NAME");
                  String sid = (String)dataSet.getValue("SID_STRING");
                  logonName = (String)dataSet.getValue("SAM_ACCOUNT_NAME");
                  JSONObject userProps = PolicyHandler.checkPermission(domainName, logonName);
                  Long userPolicyId = (Long)userProps.get("policyId");
                  JSONObject pwdCheckResult = new JSONObject();
                  Boolean isValidPassword = true;
                  if (userPolicyId.equals(policyId)) {
                     String guid = (String)dataSet.getValue("OBJECT_GUID");
                     String password = "";
                     statusMessage = "";
                     if (policyProps.optString("PWD_TYPE").equalsIgnoreCase("pwdValue")) {
                        String pwdValue = policyProps.optString("PWD_VALUE", null);
                        password = FormatUtil.getNameFormats(domainName, pwdValue, guid, "objectGUID", new Hashtable());
                     } else {
                        password = PasswordGenerator.generatePassword(policyId, logonName, domainName);
                        isCustomPwd = false;
                        pwdCheckResult = PPEHandler.validatePasswordPolicy(password, "", policyId, logonName);
                        isValidPassword = pwdCheckResult.optBoolean("pwdCheckResult");
                     }

                     Hashtable userDetails = new Hashtable();
                     userDetails.put("USER_DN", (String)dataSet.getValue("DISTINGUISHED_NAME"));
                     userDetails.put("OBJECT_GUID", guid);
                     userDetails.put("USER_NAME", logonName);
                     userDetails.put("USER_SID", sid);
                     userDetails.put("DOMAIN_NAME", domainName);
                     userDetails.put("PASSWORD", password);
                     userDetails.put("ENFORCE_PWD_HIS", "0");
                     userDetails.put("POLICY_ID", policyId);
                     JSONObject nonADStatus = new JSONObject();
                     Hashtable keyPairValue = new Hashtable();
                     StringBuffer resetSuccessHosts = new StringBuffer();
                     StringBuffer resetFailureHosts = new StringBuffer();
                     keyPairValue.put("password", password);
                     ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                     JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
                     keyPairValue.put("dateTime", TimeZoneUtil.getTimeInCustomFormat(System.currentTimeMillis(), dateFormatMap, rb));
                     keyPairValue.put("forceNotificationIds", new ArrayList<>(Arrays.asList(PolicyNotifications.RESET_PASSWORD_MAIL)));
                     Long userloginId = 0L;
                     DataObject accountDO = ADAuthHandler.getAccountDO(logonName, domainName, "SYSTEM");
                     if (accountDO != null && !accountDO.isEmpty()) {
                        userloginId = ADSSPUserHandler.getLoginId(logonName, domainName);
                     } else {
                        LOGGER.log(Level.INFO, "Login id doesnt exists");

                        try {
                           userloginId = ADSSPUserHandler.addDomainUser(logonName, domainName, LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId());
                           accountDO = ADAuthHandler.getAccountDO(logonName, domainName, "SYSTEM");
                        } catch (Exception var59) {
                           isProceedSS = false;
                           LOGGER.log(Level.SEVERE, "Exception in ReportHandler  resetPassword: ", (Throwable)var59);
                        }
                     }

                     if (userloginId == null) {
                        userloginId = UserUtil.getUserId(logonName, domainName);
                     }

                     if (isProceedSS) {
                        try {
                           try {
                              LicenseUtil.consumeSSPRLicenseIfNot(userloginId);
                           } catch (Exception var57) {
                              throw new Exception(rb.getString("adssp.exception.java.license.emfa_purchase_restrict_array"));
                           }

                           if (!isCustomPwd && !isValidPassword) {
                              throw new Exception(pwdCheckResult.optString("statusMsg", null));
                           }

                           SelfServiceActionExecutor.resetPassword(loginId, userDetails, allDC, userloginId);
                           statusMessage = "adssp.common.text.success";
                           resetSuccessHosts.append(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"));
                           statusId = 1;
                           if (cPANLogon.equals("1")) {
                              SelfServiceActionExecutor.changePwdAtNextLogon(domainName, loginId, logonName, sid, allDC);
                           }

                           nonADStatus = NonADHandler.resetPassword(logonName, policyId, (String)userDetails.get("PASSWORD"), userloginId, dirTypeId);
                        } catch (Exception var58) {
                           try {
                              String isPSOnSuccessEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "PWD_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
                              if (statusMessage.equalsIgnoreCase("") && isPSOnSuccessEnabled.equals("0") && isValidPassword) {
                                 nonADStatus = NonADHandler.resetPassword(logonName, policyId, (String)userDetails.get("PASSWORD"), userloginId, dirTypeId);
                              }
                           } catch (Exception var56) {
                              LOGGER.log(Level.SEVERE, "Exception in ReportHandler  resetPassword: ", (Throwable)var56);
                           }

                           statusId = 0;
                           statusMessage = var58.getMessage();
                           LOGGER.log(Level.SEVERE, "Exception in ReportHandler  resetPassword: ", (Throwable)var58);
                        }

                        SelfServiceUtil.appendNonADSuccessHosts(nonADStatus, resetSuccessHosts);
                        if (resetSuccessHosts.length() > 0) {
                           keyPairValue.put("accounts", resetSuccessHosts.toString());
                           keyPairValue.put("hostName", "-");
                           keyPairValue.put("ipAddress", "-");
                           ArrayList nIds = new ArrayList();
                           nIds.add(PolicyNotifications.RESET_PASSWORD_MAIL);
                           nIds.add(PolicyNotifications.RESET_PASSWORD_SMS);
                           nIds.add(new Long(10L));
                           PolicyNotifications.sendNotification(domainName, logonName, policyId, nIds, keyPairValue);
                           keyPairValue.put("action", rb.getString("adssp.notification.actio.reset_pwd_admin"));
                           keyPairValue.put("actionPhrase", rb.getString("adssp.notification.actio.reset_pwd_admin"));
                           PolicyNotifications.sendMailToAdmin(domainName, logonName, policyId, keyPairValue, "RESET_PASSWORD", true);
                        }

                        if (!statusMessage.equals("adssp.common.text.success")) {
                           resetFailureHosts.append(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"));
                        }

                        SelfServiceUtil.appendNonADFailureHosts(nonADStatus, resetFailureHosts);
                        if (!statusMessage.equals("adssp.common.text.success") || resetFailureHosts.length() > 0) {
                           Hashtable failureKeyPair = new Hashtable();
                           failureKeyPair.put("dateTime", TimeZoneUtil.getTimeInCustomFormat(System.currentTimeMillis(), dateFormatMap, rb));
                           failureKeyPair.put("hostName", "-");
                           failureKeyPair.put("ipAddress", "-");
                           failureKeyPair.put("action", rb.getString("adssp.notification.actio.reset_pwd_admin"));
                           failureKeyPair.put("actionPhrase", rb.getString("adssp.notification.actio.reset_pwd_fail_admin"));
                           failureKeyPair.put("accounts", resetFailureHosts.toString());
                           PolicyNotifications.sendMailToAdmin(domainName, logonName, policyId, failureKeyPair, "RESET_PASSWORD", false);
                        }

                        try {
                           AuditAPI.getInstance()
                              .addAuditLog(
                                 loginId,
                                 UserUtil.getUserId(logonName, domainName),
                                 "audit.action.automatic_reset_pwd",
                                 System.currentTimeMillis(),
                                 "localhost",
                                 "127.0.0.1",
                                 new Hashtable(),
                                 statusId,
                                 statusMessage
                              );
                           SelfServiceUtil.addPwdSyncAudit(
                              loginId,
                              UserUtil.getUserId(logonName, domainName),
                              "audit.action.automatic_reset_pwd",
                              "localhost",
                              "127.0.0.1",
                              null,
                              nonADStatus
                           );
                        } catch (Exception var55) {
                           LOGGER.log(Level.SEVERE, "Exception in ReportHandler  resetPassword: ", (Throwable)var55);
                        }
                     }
                  }
               }
            } catch (Exception var60) {
               LOGGER.log(Level.SEVERE, "Exception in ReportHandler  resetPassword: ", (Throwable)var60);
            } finally {
               DBUtil.closeQuietly(connection, dataSet);
            }
         }
      } catch (Exception var62) {
         LOGGER.log(Level.SEVERE, "Exception in resetPassword method :: " + var62.getMessage(), (Throwable)var62);
      }
   }

   public static void unlockUser(Long generationId, Long scheduleId) {
      try {
         Long loginId = new Long(1L);
         IDMAPIFactory.getInstance();
         Long dirTypeId = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
         Long policyId = null;
         String statusMessage = "";
         Integer statusId = 1;
         Boolean isProceedSS = true;
         Criteria c = new Criteria(Column.getColumn("SchedulerConfiguration", "SCHEDULE_ID"), scheduleId, 0);
         DataObject obj = DBUtil.getPersistence().get("SchedulerConfiguration", c);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("SchedulerConfiguration");
            policyId = (Long)r.get("POLICY_ID");
         }

         JSONObject hash = PolicyHandler.getPolicyInfo(policyId, SchedulerHandler.UNLOCK_TASK_ID);
         String automatic = "0";
         if (hash != null) {
            Row policy = (Row)hash.get("policy");
            automatic = (String)policy.get("AUTOMATIC");
         }

         if (automatic.equalsIgnoreCase("1")) {
            Connection connection = null;
            DataSet dataSet = null;
            String domainName = "";
            JSONArray colNames = new JSONArray();
            colNames.put("UPDATE_ALL_DC");
            JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPPolicyGeneral");
            String allDC = colValues.optString("UPDATE_ALL_DC");

            try {
               Table resultTable = Table.getTable("ADSMUserReportResult");
               SelectQuery query = new SelectQueryImpl(resultTable);
               Join join = new Join(resultTable, Table.getTable("ADSMUserGeneralDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
               Join join1 = new Join(resultTable, Table.getTable("ADSMUserAccountDetails"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
               query.addJoin(join);
               query.addJoin(join1);
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "DOMAIN_NAME"));
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "SID_STRING"));
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"));
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "DISTINGUISHED_NAME"));
               query.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"));
               query.setCriteria(new Criteria(Column.getColumn("ADSMUserReportResult", "REPORT_GENERATION_ID"), generationId, 0));
               RelationalAPI relationalAPI = RelationalAPI.getInstance();
               connection = relationalAPI.getConnection();
               dataSet = relationalAPI.executeQuery(query, connection);
               String fromAddress = getMailFromAddress();
               JSONObject nonADStatus = new JSONObject();

               while (dataSet.next()) {
                  statusMessage = "";
                  domainName = (String)dataSet.getValue("DOMAIN_NAME");
                  isProceedSS = true;
                  Hashtable userDetails = new Hashtable();
                  userDetails.put("DOMAIN_NAME", domainName);
                  userDetails.put("USER_DN", (String)dataSet.getValue("DISTINGUISHED_NAME"));
                  String logonName = (String)dataSet.getValue("SAM_ACCOUNT_NAME");
                  JSONObject userProps = PolicyHandler.checkPermission(domainName, logonName);
                  Long userPolicyId = (Long)userProps.get("policyId");
                  if (userPolicyId.equals(policyId)) {
                     userDetails.put("USER_SID", (String)dataSet.getValue("SID_STRING"));
                     userDetails.put("USER_NAME", (String)dataSet.getValue("SAM_ACCOUNT_NAME"));
                     Hashtable keyPairValue = new Hashtable();
                     StringBuffer unlockSuccessHosts = new StringBuffer();
                     StringBuffer unlockFailureHosts = new StringBuffer();
                     ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                     JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
                     keyPairValue.put("dateTime", TimeZoneUtil.getTimeInCustomFormat(System.currentTimeMillis(), dateFormatMap, rb));
                     if (!Boolean.valueOf(ADSSPPersUtil.getSyMParameter("DONT_FORCE_UNLOCK_ACC_MAIL"))) {
                        keyPairValue.put("forceNotificationIds", new ArrayList<>(Arrays.asList(PolicyNotifications.UNLOCK_ACCOUNT_MAIL)));
                     }

                     Long userloginId = 0L;
                     DataObject accountDO = ADAuthHandler.getAccountDO(logonName, domainName, "SYSTEM");
                     if (accountDO != null && !accountDO.isEmpty()) {
                        userloginId = ADSSPUserHandler.getLoginId(logonName, domainName);
                     } else {
                        LOGGER.log(Level.INFO, "Login id doesnt exists");

                        try {
                           userloginId = ADSSPUserHandler.addDomainUser(logonName, domainName, LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId());
                           accountDO = ADAuthHandler.getAccountDO(logonName, domainName, "SYSTEM");
                        } catch (Exception var51) {
                           isProceedSS = false;
                           LOGGER.log(Level.SEVERE, "Exception in ReportHandler  unlockUser: ", (Throwable)var51);
                        }
                     }

                     if (isProceedSS) {
                        try {
                           try {
                              LicenseUtil.consumeSSPRLicenseIfNot(userloginId);
                           } catch (Exception var49) {
                              throw new Exception(rb.getString("adssp.exception.java.license.emfa_purchase_restrict_array"));
                           }

                           SelfServiceActionExecutor.unlockUser(loginId, allDC, userDetails);
                           statusMessage = "adssp.common.text.success";
                           unlockSuccessHosts.append(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"));
                           statusId = 1;
                           nonADStatus = NonADHandler.unlockUser((String)userDetails.get("USER_NAME"), policyId, userloginId, dirTypeId);
                        } catch (Exception var50) {
                           statusMessage = var50.getMessage();
                           statusId = 0;

                           try {
                              String isULSOnSuccessEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "UNLOCK_SYNC_ON_SUCCESS", "SSPPolicyGeneral");
                              if (statusMessage.equalsIgnoreCase("") && isULSOnSuccessEnabled.equals("0")) {
                                 nonADStatus = NonADHandler.unlockUser((String)userDetails.get("USER_NAME"), policyId, userloginId, dirTypeId);
                              }
                           } catch (Exception var48) {
                              LOGGER.log(Level.SEVERE, "Exception in ReportHandler  unlockUser: ", (Throwable)var48);
                           }

                           LOGGER.log(Level.SEVERE, "Exception in ReportHandler  unlockUser: ", (Throwable)var50);
                        }

                        SelfServiceUtil.appendNonADSuccessHosts(nonADStatus, unlockSuccessHosts);
                        if (unlockSuccessHosts.length() > 0) {
                           keyPairValue.put("accounts", unlockSuccessHosts.toString());
                           keyPairValue.put("hostName", "-");
                           keyPairValue.put("ipAddress", "-");
                           ArrayList nIds = new ArrayList();
                           nIds.add(PolicyNotifications.UNLOCK_ACCOUNT_MAIL);
                           nIds.add(PolicyNotifications.UNLOCK_ACCOUNT_SMS);
                           nIds.add(new Long(11L));
                           PolicyNotifications.sendNotification(domainName, logonName, policyId, nIds, keyPairValue);
                           keyPairValue.put("action", rb.getString("adssp.notification.actio.unlock_acc_admin"));
                           keyPairValue.put("actionPhrase", rb.getString("adssp.notification.actio.unlock_acc_admin"));
                           PolicyNotifications.sendMailToAdmin(domainName, logonName, policyId, keyPairValue, "UNLOCK_ACCOUNT", true);
                        }

                        if (!statusMessage.equals("adssp.common.text.success")) {
                           unlockFailureHosts.append(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"));
                        }

                        SelfServiceUtil.appendNonADFailureHosts(nonADStatus, unlockFailureHosts);
                        if (!statusMessage.equals("adssp.common.text.success") || unlockFailureHosts.length() > 0) {
                           Hashtable failureKeyPair = new Hashtable();
                           failureKeyPair.put("dateTime", TimeZoneUtil.getTimeInCustomFormat(System.currentTimeMillis(), dateFormatMap, rb));
                           failureKeyPair.put("hostName", "-");
                           failureKeyPair.put("ipAddress", "-");
                           failureKeyPair.put("action", rb.getString("adssp.notification.actio.unlock_acc_admin"));
                           failureKeyPair.put("actionPhrase", rb.getString("adssp.notification.actio.unlock_acc_fail_admin"));
                           failureKeyPair.put("accounts", unlockFailureHosts.toString());
                           PolicyNotifications.sendMailToAdmin(domainName, logonName, policyId, failureKeyPair, "UNLOCK_ACCOUNT", false);
                        }

                        try {
                           AuditAPI.getInstance()
                              .addAuditLog(
                                 loginId,
                                 UserUtil.getUserId((String)userDetails.get("USER_NAME"), domainName),
                                 "audit.action.automatic_unlock",
                                 System.currentTimeMillis(),
                                 "localhost",
                                 "127.0.0.1",
                                 new Hashtable(),
                                 statusId,
                                 statusMessage
                              );
                           SelfServiceUtil.addPwdSyncAudit(
                              loginId,
                              UserUtil.getUserId((String)userDetails.get("USER_NAME"), domainName),
                              "audit.action.automatic_unlock",
                              "localhost",
                              "127.0.0.1",
                              null,
                              nonADStatus
                           );
                        } catch (Exception var47) {
                           LOGGER.log(Level.SEVERE, "Exception in ReportHandler  unlockUser: ", (Throwable)var47);
                        }
                     }
                  }
               }
            } catch (Exception var52) {
               LOGGER.log(Level.SEVERE, "Exception in unlockUser method :: " + var52.getMessage(), (Throwable)var52);
            } finally {
               DBUtil.closeQuietly(connection, dataSet);
            }
         }
      } catch (Exception var54) {
         LOGGER.log(Level.SEVERE, "Exception in unlockUser method :: " + var54.getMessage(), (Throwable)var54);
      }
   }

   public static boolean isAllowedToDelete(String domainName, String[] usersToDelete, HttpServletRequest request) {
      if (CommonUtil.isADSSPDomain(domainName)) {
         return false;
      } else {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (ADSSPRoleHandler.isADSSPUser(loginId)) {
            return true;
         } else {
            Hashtable userHash = ADSSPUserHandler.getUser(loginId);
            String loginUserName = (String)userHash.get("NAME");

            for (String userName : usersToDelete) {
               if (userName.equals(loginUserName)) {
                  return false;
               }
            }

            return true;
         }
      }
   }

   public static String getExportDesignFileName(String reportID) {
      try {
         return (String)DBUtil.getColumnValue(
            "ADSMReports", "REPORT_FILE_NAME", new Criteria(Column.getColumn("ADSMReports", "REPORT_ID"), Integer.parseInt(reportID), 0)
         );
      } catch (Exception var2) {
         return "showAllUsersReport.xml";
      }
   }

   public static boolean isDynamicExportedReport(String reportID) {
      return "showAllUsersReport.xml".equalsIgnoreCase(getExportDesignFileName(reportID));
   }

   public static JSONObject getSearchCriteriaAsJSON(JSONArray columnList, String searchString) {
      JSONObject searchCriteriaObject = new JSONObject();
      String[] splittedSearchString = searchString.split(Pattern.quote("||"));

      for (String param : splittedSearchString) {
         String[] searchArr = param.split("=", 2);
         searchArr[1] = URLDecoder.decode(searchArr[1]);
         String columnName = getColumnName(columnList, searchArr[0].substring("SEARCH_".length()));
         searchCriteriaObject.put(columnName, searchArr[1]);
      }

      return searchCriteriaObject;
   }

   public static boolean isAuthroizedDomainForExport(String domainName, Integer reportId) {
      boolean isDomainAuthorized = PrivilegeAuthorizer.isAuthorizedDomain(domainName);
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      boolean isReportAllowedForExport = ADSSPRoleHandler.isADSSPUser(loginId)
         && CommonUtil.isADSSPDomain(domainName)
         && ADSSP_DOMAIN_EXPORT_AVAILABLE_REPORT_IDS.contains(reportId);
      boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
      return isLocalUserDomain && isDomainAuthorized && LOCAL_USER_EXPORT_AVAILABLE_REPORT_IDS.contains(reportId)
         || !isLocalUserDomain && isDomainAuthorized
         || isReportAllowedForExport;
   }

   public static void updateReportOUInheritMapping(Long loginId, Long reportID, String domainName, boolean inheritChildOu) {
      try {
         Criteria reportIdCriteria = new Criteria(Column.getColumn("SSPOuDontInheritMapping", "REPORT_ID"), reportID, 0);
         reportIdCriteria = reportIdCriteria.and(new Criteria(Column.getColumn("SSPOuDontInheritMapping", "LOGIN_ID"), loginId, 0));
         reportIdCriteria = reportIdCriteria.and(new Criteria(Column.getColumn("SSPOuDontInheritMapping", "DOMAIN_NAME"), domainName, 0));
         DataObject dataObject = DBUtil.getDataObject("SSPOuDontInheritMapping", reportIdCriteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPOuDontInheritMapping");
            row.set("INHERIT_CHILD_OUS", inheritChildOu);
            dataObject.updateRow(row);
         } else {
            Row row = new Row("SSPOuDontInheritMapping");
            row.set("LOGIN_ID", loginId);
            row.set("REPORT_ID", reportID);
            row.set("DOMAIN_NAME", domainName);
            row.set("INHERIT_CHILD_OUS", inheritChildOu);
            dataObject.addRow(row);
         }

         DBUtil.getPersistence().update(dataObject);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static boolean isChildOUsInherited(Long loginId, Long reportId, String domainName) throws Exception {
      ArrayList<String> configuredDomains = new ArrayList<>();
      configuredDomains.add(domainName);
      return !getDontInheritedDomains(loginId, reportId, configuredDomains).contains(domainName);
   }

   public static ArrayList<String> getDontInheritedDomains(Long loginId, Long reportId, ArrayList<String> configuredDomains) throws Exception {
      Criteria reportIdCriteria = new Criteria(Column.getColumn("SSPOuDontInheritMapping", "REPORT_ID"), reportId, 0);
      reportIdCriteria = reportIdCriteria.and(new Criteria(Column.getColumn("SSPOuDontInheritMapping", "LOGIN_ID"), loginId, 0));
      reportIdCriteria = reportIdCriteria.and(new Criteria(Column.getColumn("SSPOuDontInheritMapping", "INHERIT_CHILD_OUS"), false, 0));
      reportIdCriteria = reportIdCriteria.and(new Criteria(Column.getColumn("SSPOuDontInheritMapping", "DOMAIN_NAME"), configuredDomains.toArray(), 8));
      DataObject dataObject = DBUtil.getDataObject("SSPOuDontInheritMapping", reportIdCriteria);
      ArrayList<String> dontInheritedDomains = new ArrayList<>();
      if (!dataObject.isEmpty()) {
         Iterator rowItr = dataObject.getRows("SSPOuDontInheritMapping");

         while (rowItr.hasNext()) {
            Row row = (Row)rowItr.next();
            dontInheritedDomains.add((String)row.get("DOMAIN_NAME"));
         }
      }

      return dontInheritedDomains;
   }

   public static ArrayList getDontInheritedDomains(long loginId, int reportId, JSONArray configuredDomains) throws Exception {
      ArrayList<String> configuredDomainsList = new ArrayList<>();

      for (int i = 0; i < configuredDomains.length(); i++) {
         JSONObject domainProp = configuredDomains.getJSONObject(i);
         String domainName = domainProp.optString("DOMAIN_NAME", null);
         configuredDomainsList.add(domainName);
      }

      return getDontInheritedDomains(loginId, (long)reportId, configuredDomainsList);
   }
}
