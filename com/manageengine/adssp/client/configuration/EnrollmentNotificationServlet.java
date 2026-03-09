package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.EnrollmentNotifyHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class EnrollmentNotificationServlet {
   private static Logger logger = Logger.getLogger(EnrollmentNotificationServlet.class.getName());
   private static volatile EnrollmentNotificationServlet instance = null;
   private static final String[] COLUMN_HEADER_NAMES = new String[]{
      "adssp.common.text.actions",
      "adssp.common.text.scheduler_name",
      "adssp.reports.common.text.description",
      "adssp.common.text.domain_or_policy_names",
      "adssp.common.text.schedule_frequency",
      "adssp.configuration.tech_side_heading"
   };

   public static EnrollmentNotificationServlet getInstance() {
      if (instance == null) {
         synchronized (EnrollmentNotificationServlet.class) {
            if (instance == null) {
               instance = new EnrollmentNotificationServlet();
            }
         }
      }

      return instance;
   }

   public void getNotificationDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObject = new JSONObject();
      JSONObject requestObject = new JSONObject();

      try {
         HttpSession session = request.getSession();
         CommonUtil.parseRequest(request, requestObject);
         EnrollmentNotifyHandler.getNotificationDetails(requestObject, responseObject);
         JSONObject mailNotificationDetails = responseObject.getJSONObject("MAIL_NOTIFICATION_DETAILS");
         mailNotificationDetails.put("NOTIFICATION_MSG", CommonUtil.removeUnsafeScripts(request, mailNotificationDetails.getString("NOTIFICATION_MSG")));
         responseObject.put("MAIL_NOTIFICATION_DETAILS", mailNotificationDetails);
         JSONObject selectedOUs = (JSONObject)request.getSession().getAttribute("ENROLLMENT_NOTIFIER_DOMAIN_VS_OUS");
         if (selectedOUs == null) {
            selectedOUs = new JSONObject();
            session.setAttribute("ENROLLMENT_NOTIFIER_DOMAIN_VS_OUS", selectedOUs);
         }

         if (session.getAttribute("ENROLLMENT_NOTIFIER_SELECTED_DOMAIN") != null) {
            responseObject.put("SELECTED_VALUE", request.getSession().getAttribute("ENROLLMENT_NOTIFIER_SELECTED_DOMAIN"));
         }

         JSONArray domains = responseObject.getJSONArray("DOMAINS");

         for (int i = 0; i < domains.length(); i++) {
            JSONObject domain = domains.getJSONObject(i);
            boolean inheritChildOus = true;
            JSONObject ouDetails;
            JSONArray ousArray;
            if (selectedOUs.has(domain.optString("DOMAIN_NAME", null))) {
               ouDetails = selectedOUs.getJSONObject(domain.optString("DOMAIN_NAME", null));
               ousArray = ouDetails.getJSONArray("OUS_ARRAY");
               inheritChildOus = ouDetails.optBoolean("INHERIT_CHILD_OUS");
            } else {
               ouDetails = new JSONObject();
               ousArray = new JSONArray();
               ouDetails.put("IS_ALL_OU_SELECTED", true);
            }

            ouDetails.put("OUS_ARRAY", ousArray);
            ouDetails.put("INHERIT_CHILD_OUS", inheritChildOus);
            domain.put("OU_DETAILS", ouDetails);
         }

         JSONObject accessURLProps = AccessURLHandler.getAccessURLProperties();
         String context = accessURLProps.optString("CONTEXT");
         if (context.equals("")) {
            context = com.adventnet.sym.adsm.common.server.util.CommonUtil.getContextPathFromServerXml();
         }

         context = context != null ? context.trim() : "";
         accessURLProps.put("CONTEXT", context);
         accessURLProps.put("SHOW_HTTPS_ALERT_FOR_GINA", LogonAgentInstallationHandler.getComputersCount("INSTALLED") > 0);
         accessURLProps.put("GINA_HTTP_ALERT_MESSAGE", "adssp.admin.connection.access_url_alert_gina_with_http");
         responseObject.put("ACCESS_URL_PROPS", accessURLProps);
      } catch (Exception var14) {
         responseObject.put("eSTATUS", var14.getMessage());
         logger.log(Level.SEVERE, ":: Exception in the getNotificationDetails ::" + var14.getMessage(), (Throwable)var14);
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void sendEnrollmentNotification(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObject = new JSONObject();
      JSONObject requestObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         String message = requestObject.optString("MESSAGE");
         String subject = requestObject.optString("SUBJECT");
         String target = requestObject.optString("SELECTED_VALUE", null);
         String targetMode = requestObject.optString("SELECTION_TYPE", null);
         String mailList = "";
         String mobileNos = "";
         String domainName = null;
         ArrayList ousList = null;
         ArrayList policyIds = null;
         Boolean dontInheritChildOus = false;
         if (targetMode.equalsIgnoreCase("policy")) {
            Long policyId = Long.parseLong(target);
            dontInheritChildOus = "1".equals(MFAUtil.getRequiredPCValue(policyId, "DONT_INHERIT_OUS", "SSPPolicyGeneral"));
            if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
               throw new Exception("ads.restapi.error.user_not_authorized");
            }

            domainName = AdvancedPolicyHandler.getRequiredPCValue(policyId, "DOMAIN_NAME", "PolicyConfiguration");
            policyIds = new ArrayList();
            policyIds.add(policyId);
         } else if (targetMode.equalsIgnoreCase("domains")) {
            domainName = target;
            if (!PrivilegeAuthorizer.isAuthorizedDomain(target)) {
               throw new Exception("ads.restapi.error.user_not_authorized");
            }

            JSONObject domainVsOUs = null;
            if (requestObject.has("DOMAIN_VS_OUS")) {
               domainVsOUs = new JSONObject(requestObject.optString("DOMAIN_VS_OUS", null));
               dontInheritChildOus = !domainVsOUs.getJSONObject(target).optBoolean("INHERIT_CHILD_OUS", true);
               if (domainVsOUs.has(target)) {
                  JSONArray ousArray = domainVsOUs.getJSONObject(target).optJSONArray("OUS_ARRAY");
                  if (ousArray != null && !ousArray.isEmpty()) {
                     ousList = new ArrayList();

                     for (int i = 0; i < ousArray.length(); i++) {
                        ousList.add(ousArray.getJSONObject(i).optString("DISTINGUISHED_NAME", null));
                     }
                  }
               }
            }

            request.getSession().setAttribute("ENROLLMENT_NOTIFIER_DOMAIN_VS_OUS", domainVsOUs);
            request.getSession().setAttribute("ENROLLMENT_NOTIFIER_SELECTED_DOMAIN", target);
         } else {
            mailList = requestObject.optString("MAIL_ADDRESSES", null);
            mobileNos = requestObject.optString("MOBILE_NUMBERS").replaceAll("\n", "").replaceAll("\r", "");
            domainName = "ADSelfService Plus Authentication";
         }

         int mode = requestObject.optInt("MODE");
         JSONObject statusJSON = null;
         if (mode == 1) {
            statusJSON = EnrollmentNotifyHandler.sendEnrollmentPNReq(domainName, subject, message, targetMode, ousList, policyIds, dontInheritChildOus);
         } else if (mode != 0) {
            if (mode == 2) {
               message = URLDecoder.decode(message, "UTF-8");
               statusJSON = EnrollmentNotifyHandler.sendEnrollmentMobileReq(domainName, message, targetMode, mobileNos, ousList, policyIds, dontInheritChildOus);
            }
         } else {
            Properties mailProp = ServerUtil.getMailServerSettings();
            Properties mailConfig = new Properties();

            for (String str : ServerUtil.MAIL_PARAMS) {
               mailConfig.put(str, mailProp.get(str));
            }

            mailConfig.put("IMG_ATTACHMENT", "true");
            statusJSON = EnrollmentNotifyHandler.sendEnrollmentMailReq(
               domainName, mailConfig, subject, message, targetMode, mailList, ousList, policyIds, dontInheritChildOus
            );
         }

         if (statusJSON != null) {
            String statusType = statusJSON.optString("STATUS_TYPE").equalsIgnoreCase("FAILURE") ? "eSTATUS" : "sSTATUS";
            if (statusType.equals("sSTATUS")) {
               String statusMessage = statusJSON.optString("MESSAGE", "");
               if (target.equalsIgnoreCase("mailusers")) {
                  statusMessage = "adssp.common.text.mail_triggered_successfully";
               } else if (target.equalsIgnoreCase("mobileusers")) {
                  statusMessage = "adssp.common.text.sms_triggered_successfully";
               }

               responseObject.put(statusType, statusMessage);
            } else {
               responseObject.put(statusType, statusJSON.optString("MESSAGE"));
            }
         }

         if (!subject.isEmpty() && !message.isEmpty()) {
            EnrollmentNotifyHandler.setNotificationMessage(subject, message, mode);
         }
      } catch (Exception var23) {
         responseObject.put("eSTATUS", var23.getMessage());
         logger.log(Level.SEVERE, ":: Exception in the sendEnrollmentNotification ::" + var23.getMessage(), (Throwable)var23);
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void getAllSchedulers(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         responseObject.put("HEADER_DETAILS", COLUMN_HEADER_NAMES);
         JSONArray schedulersProp = EnrollmentNotifyHandler.getSchedulersProps(loginId);
         JSONArray allSchedulersGeneralDetails = new JSONArray();
         JSONObject domNameVSDomDispName = DomainUtil.getDomainNameVSDomainDispNameMap();

         for (int i = 0; i < schedulersProp.length(); i++) {
            JSONObject schedulerProp = schedulersProp.optJSONObject(i);
            JSONObject scheduleGeneralDetails = new JSONObject();
            scheduleGeneralDetails.put("SCHEDULE_ID", schedulerProp.optString("SCHEDULE_ID"));
            scheduleGeneralDetails.put("SCHEDULE_NAME", schedulerProp.optString("SCHEDULE_NAME"));
            scheduleGeneralDetails.put("DESCRIPTION", schedulerProp.optString("DESCRIPTION"));
            scheduleGeneralDetails.put("IS_ENABLED", schedulerProp.optInt("ADMIN_STATUS") == 3);
            scheduleGeneralDetails.put("TECHNICIAN_NAME", schedulerProp.optString("TECHNICIAN_NAME"));
            JSONArray policyIds = schedulerProp.optJSONArray("SCHEDULED_POLICY_IDS");
            JSONArray domainPolicies = new JSONArray();
            StringBuilder domainPoliciesString = new StringBuilder();
            if (policyIds != null) {
               scheduleGeneralDetails.put("NOTIFICATION_TO", "POLICY");
               String policyName = "";

               for (int j = 0; j < policyIds.length(); j++) {
                  if (j > 0) {
                     domainPoliciesString.append(", ");
                  }

                  policyName = PolicyHandler.getPolicyName(policyIds.optLong(j));
                  domainPoliciesString.append(policyName);
                  domainPolicies.put(policyName);
               }
            } else {
               JSONArray domains = schedulerProp.getJSONArray("SCHEDULED_DOMAINS");
               String domainName = "";
               String domainDispName = "";
               if (domains != null) {
                  scheduleGeneralDetails.put("NOTIFICATION_TO", "DOMAIN");

                  for (int j = 0; j < domains.length(); j++) {
                     if (j > 0) {
                        domainPoliciesString.append(", ");
                     }

                     domainName = domains.getString(j);
                     domainDispName = domNameVSDomDispName.optString(domainName, domainName);
                     domainPolicies.put(domainDispName);
                     domainPoliciesString.append(domainDispName);
                  }
               }
            }

            scheduleGeneralDetails.put("SCHEDULE_FREQUENCY", SchedulerUtil.getScheduledTimeFormat(requestObject, schedulerProp));
            scheduleGeneralDetails.put("DOMAIN_POLICIES_STRING", domainPoliciesString.toString());
            scheduleGeneralDetails.put("DOMAIN_POLICIES", domainPolicies);
            allSchedulersGeneralDetails.put(scheduleGeneralDetails);
         }

         responseObject.put("SCHEDULERS_DETAILS", allSchedulersGeneralDetails);
      } catch (Exception var19) {
         logger.log(Level.SEVERE, ":: Exception in the getAllSchedulers ::" + var19.getMessage(), (Throwable)var19);
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void deleteSchedule(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         if (requestObject.has("SCHEDULE_ID")) {
            EnrollmentNotifyHandler.deleteScheduler(requestObject.optLong("SCHEDULE_ID"), AuthUtil.getUserCredential().getLoginId());
            responseObject.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_deleted");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in the deleteSchedule::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void toggleScheduleState(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long schedulerId = requestObject.optLong("SCHEDULE_ID");
         if (!SchedulerHandler.isScheduleModificationAllowed(schedulerId, "SSPEnrollmentScheduler")) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         if (schedulerId != 0L) {
            SchedulerHandler.enableDisable(requestObject.optLong("SCHEDULE_ID"));
            responseObject.put("sSTATUS", "adssp.admin.dashboard_updater.scheduler_status_changed");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in the toggleScheduleState::" + var6.getMessage(), (Throwable)var6);
         responseObject.put("eSTATUS", var6.getMessage());
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void getScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long scheduleId = requestObject.optLong("SCHEDULE_ID");
         if (!SchedulerHandler.isScheduleModificationAllowed(scheduleId, "SSPEnrollmentScheduler")) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         JSONArray enrollmentEnabledPolicies = PolicyHandler.getAllPoliciesWithEnrollPermission();
         JSONObject schedulerProp;
         if (scheduleId > 0L) {
            schedulerProp = EnrollmentNotifyHandler.getSchedulerProps(scheduleId, AuthUtil.getUserCredential().getLoginId());
            if (schedulerProp != null) {
               schedulerProp.put("SCHEDULE_FREQUENCY", SchedulerUtil.getScheduledTimeFormat(requestObject, schedulerProp));
               if (!schedulerProp.has("PUSH_CONTENT")) {
                  schedulerProp.put("PUSH_CONTENT", schedulerProp.optString("MAIL_CONTENT", null));
                  schedulerProp.put("PUSH_SUBJECT", schedulerProp.optString("MAIL_SUBJECT", null));
               }

               int notifyVia = schedulerProp.optInt("NOTIFY_VIA");
               schedulerProp.put("IS_PUSH_ENABLED", (notifyVia & 4) == 4);
               schedulerProp.put("IS_MAIL_ENABLED", (notifyVia & 1) == 1);
               schedulerProp.put("IS_SMS_ENABLED", (notifyVia & 2) == 2);
            }
         } else {
            ADSSPResourceBundle resourceBundle = ResourceBundleMgr.getInstance().getBundle(requestObject);
            schedulerProp = new JSONObject();
            schedulerProp.put("MAIL_SUBJECT", resourceBundle.getString("adssp.admin.policies.enroll_settings.from_enroll_req"));
            schedulerProp.put("MAIL_CONTENT", resourceBundle.getString("adssp.admin.policies.enroll_settings.mail_body"));
            schedulerProp.put(
               "PUSH_SUBJECT",
               resourceBundle.getString("adssp.configuration.admin_tool.quick_enroll.enrollment_notification.push_notification.text.subject_mobile_push")
            );
            schedulerProp.put(
               "PUSH_CONTENT",
               resourceBundle.getString("adssp.configuration.admin_tool.quick_enroll.enrollment_notification.push_notification.text.message_mobile_push")
            );
            schedulerProp.put("SMS_CONTENT", resourceBundle.getString("adssp.admin.policies.enroll_settings.sms_content"));
            schedulerProp.put("DOMAIN_VS_DONT_INHERIT_OUS", new ArrayList());
         }

         String mailServer = ServerUtil.getMailServerSettings().getProperty("MAIL_SERVER");
         responseObject.put("IS_MAIL_SERVER_CONFIGURED", mailServer != null && !"".equals(mailServer));
         if (schedulerProp.has("SCHEDULED_POLICY_IDS") && schedulerProp.getJSONArray("SCHEDULED_POLICY_IDS").length() > 0) {
            JSONArray scheduledPolicies = schedulerProp.getJSONArray("SCHEDULED_POLICY_IDS");

            for (int i = 0; i < scheduledPolicies.length(); i++) {
               Long policyId = scheduledPolicies.optLong(i);
               boolean isSavedPolicyPresent = false;

               for (int j = 0; j < enrollmentEnabledPolicies.length(); j++) {
                  JSONObject enrollmentEnabledPolicy = enrollmentEnabledPolicies.getJSONObject(j);
                  if (enrollmentEnabledPolicy.optLong("POLICY_ID") == policyId) {
                     isSavedPolicyPresent = true;
                     break;
                  }
               }

               if (!isSavedPolicyPresent) {
                  JSONObject policyObject = new JSONObject();
                  policyObject.put("POLICY_ID", policyId);
                  policyObject.put("POLICY_NAME", PolicyHandler.getPolicyName(policyId));
                  enrollmentEnabledPolicies.put(policyObject);
               }
            }
         }

         schedulerProp.put("MAIL_CONTENT", CommonUtil.removeUnsafeScripts(request, schedulerProp.getString("MAIL_CONTENT")));
         responseObject.put("ENROLLMENT_ENABLED_POLICIES", enrollmentEnabledPolicies);
         responseObject.put("SCHEDULE_DETAILS", schedulerProp);
         responseObject.put("DOMAINS", DomainHandler.getDomainListObject());
         JSONObject accessURLProps = AccessURLHandler.getAccessURLProperties();
         accessURLProps.put("SHOW_HTTPS_ALERT_FOR_GINA", LogonAgentInstallationHandler.getComputersCount("INSTALLED") > 0);
         accessURLProps.put("GINA_HTTP_ALERT_MESSAGE", "adssp.admin.connection.access_url_alert_gina_with_http");
         responseObject.put("ACCESS_URL_PROPS", accessURLProps);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, ":: Exception in the getScheduleDetails::" + var15.getMessage(), (Throwable)var15);
         responseObject.put("eSTATUS", var15.getMessage());
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void saveScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         String notificationFilter = requestObject.optString("NOTIFICATION_FILTER");
         Long schedulerId = requestObject.optLong("SCHEDULE_ID");
         if (notificationFilter.equalsIgnoreCase("DOMAIN")) {
            JSONArray domains = new JSONArray(requestObject.optString("DOMAINS"));
            if (!PrivilegeAuthorizer.isAuthorizedDomains(domains)) {
               throw new ADSSPException("adssp.login.permission_denied_contact_admin");
            }
         } else if (notificationFilter.equalsIgnoreCase("POLICY")) {
            JSONArray policies = new JSONArray(requestObject.optString("SCHEDULED_POLICY_IDS"));
            if (!PrivilegeAuthorizer.isAuthorizedForPolicy(JSONUtil.toLongArray(policies))) {
               throw new ADSSPException("adssp.login.permission_denied_contact_admin");
            }
         }

         if (!SchedulerHandler.isScheduleModificationAllowed(schedulerId, "SSPEnrollmentScheduler")) {
            throw new ADSSPException("adssp.login.permission_denied_contact_admin");
         }

         if (!requestObject.optString("SCHEDULE_NAME").trim().isEmpty()) {
            if (!SchedulerHandler.isSchedulerNameExist(requestObject.optLong("SCHEDULE_ID"), requestObject.optString("SCHEDULE_NAME", null))) {
               EnrollmentNotifyHandler.setSchedulerProps(request, requestObject);
               responseObject.put(
                  "sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_" + (requestObject.optLong("SCHEDULE_ID") == 0L ? "created" : "updated")
               );
            } else {
               responseObject.put("eSTATUS", "adssp_admin_policies_scheduler_soon_to_expire_scheduler_name_exist");
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in the saveScheduleDetails::" + var8.getMessage(), (Throwable)var8);
         responseObject.put("eSTATUS", var8.getMessage());
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }
}
