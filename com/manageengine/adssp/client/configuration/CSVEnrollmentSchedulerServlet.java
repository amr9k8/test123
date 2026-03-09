package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.sym.adsm.common.server.reports.AuditReportHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.SerializationUtil;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.autoenrollment.csv.CSVEnrollmentSchedulerHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.authenticators.SQAAuthenticator;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.jgroups.Address;
import org.jgroups.Message;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CSVEnrollmentSchedulerServlet {
   private static Logger logger = Logger.getLogger(CSVEnrollmentSchedulerServlet.class.getName());
   private static volatile CSVEnrollmentSchedulerServlet instance = null;
   public static final String[] COLUMN_HEADER_NAMES = new String[]{
      "adssp.common.text.actions",
      "adssp.common.text.scheduler_name",
      "adssp.reports.common.text.description",
      "adssp.common.text.policy_name",
      "adssp.configuration.auto_enroll.import_columns.label",
      "adssp.common.text.schedule_frequency",
      "adssp.common.text.technician_name.label"
   };

   public static CSVEnrollmentSchedulerServlet getInstance() {
      if (instance == null) {
         synchronized (CSVEnrollmentSchedulerServlet.class) {
            if (instance == null) {
               instance = new CSVEnrollmentSchedulerServlet();
            }
         }
      }

      return instance;
   }

   public void getAllSchedulers(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         responseObject.put("HEADER_DETAILS", COLUMN_HEADER_NAMES);
         JSONArray schedulersProp = CSVEnrollmentSchedulerHandler.getSchedulersProps(loginId);
         JSONArray allSchedulersGeneralDetails = new JSONArray();

         for (int i = 0; i < schedulersProp.length(); i++) {
            JSONObject schedulerProp = schedulersProp.optJSONObject(i);
            JSONObject scheduleGeneralDetails = new JSONObject();
            scheduleGeneralDetails.put("SCHEDULE_ID", schedulerProp.optString("SCHEDULE_ID"));
            scheduleGeneralDetails.put("SCHEDULE_NAME", schedulerProp.optString("SCHEDULE_NAME"));
            scheduleGeneralDetails.put("DESCRIPTION", schedulerProp.optString("DESCRIPTION"));
            scheduleGeneralDetails.put("IS_ENABLED", schedulerProp.optInt("ADMIN_STATUS") == SchedulerUtil.ADMIN_STATUS_ENABLE);
            scheduleGeneralDetails.put("TECHNICIAN_NAME", schedulerProp.optString("TECHNICIAN_NAME"));
            JSONArray policyIds = schedulerProp.optJSONArray("SCHEDULED_POLICY_IDS");
            if (policyIds != null && policyIds.length() > 0) {
               StringBuilder policyNames = new StringBuilder();

               for (int j = 0; j < policyIds.length(); j++) {
                  if (j > 0) {
                     policyNames.append(", ");
                  }

                  JSONObject policyProps = PolicyHandler.getPolicyConfigProps(policyIds.optLong(j));
                  policyNames.append(policyProps.optString("POLICY_NAME"));
                  scheduleGeneralDetails.put(
                     "IMPORT_COLUMNS", getImportColumn(schedulerProp.optLong("IMPORT_COLUMNS"), requestObject, Long.parseLong(policyIds.optString(j)))
                  );
               }

               scheduleGeneralDetails.put("POLICY_NAME", policyNames.toString());
            }

            scheduleGeneralDetails.put(
               "SCHEDULE_FREQUENCY", com.manageengine.adssp.server.scheduler.SchedulerUtil.getScheduledTimeFormat(requestObject, schedulerProp)
            );
            allSchedulersGeneralDetails.put(scheduleGeneralDetails);
         }

         responseObject.put("SCHEDULERS_DETAILS", allSchedulersGeneralDetails);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, ":: Exception in getAllSchedulers ::" + var15.getMessage(), (Throwable)var15);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getQuestions(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         Long policyId = requestObject.optLong("POLICY_ID");
         JSONObject customTotpDetails = getCustomTotpConfigDetails(policyId);
         if (customTotpDetails != null && !customTotpDetails.isEmpty()) {
            responseObject.put("CUSTOM_TOTP_DETAILS", customTotpDetails);
         }

         responseObject.put("QUESTIONS_LIST", SQAAuthenticator.getQuestionDetails(policyId));
         responseObject.put("QUESTION_ID", SQAAuthenticator.getDefaultQuestionId(policyId).toString());
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in getQuestions ::" + var7.getMessage(), (Throwable)var7);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void toggleScheduleState(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         Criteria criteria = new Criteria(Column.getColumn("SSPAutoEnrollmentScheduler", "SCHEDULE_ID"), requestObject.optLong("SCHEDULE_ID"), 0);
         Long loginId = (Long)DBUtil.getColumnValue("SSPAutoEnrollmentScheduler", "LOGIN_ID", criteria, new SSPPersistenceBean[0]);
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(PolicyHandler.getPolicyId(loginId))) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         if (requestObject.has("SCHEDULE_ID")) {
            SchedulerHandler.enableDisable(requestObject.optLong("SCHEDULE_ID"));
            responseObject.put("sSTATUS", "adssp.admin.dashboard_updater.scheduler_status_changed");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in toggleScheduleState ::" + var7.getMessage(), (Throwable)var7);
         responseObject.put("eSTATUS", var7.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void deleteSchedule(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         Criteria criteria = new Criteria(Column.getColumn("SSPAutoEnrollmentScheduler", "SCHEDULE_ID"), requestObject.optLong("SCHEDULE_ID"), 0);
         Long loginId = (Long)DBUtil.getColumnValue("SSPAutoEnrollmentScheduler", "LOGIN_ID", criteria, new SSPPersistenceBean[0]);
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(PolicyHandler.getPolicyId(loginId))) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         if (requestObject.has("SCHEDULE_ID")) {
            CSVEnrollmentSchedulerHandler.deleteScheduler(requestObject.optLong("SCHEDULE_ID"), AuthUtil.getUserCredential().getLoginId());
            responseObject.put("sSTATUS", "adssp.admin.policies.scheduler.soon_to_expire_success_deleted");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in deleteSchedule ::" + var7.getMessage(), (Throwable)var7);
         responseObject.put("eSTATUS", var7.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void saveScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(requestObject.optLong("POLICY_ID"))) {
            throw new Exception("adssp.common.error.not_authorized.title");
         }

         if (!requestObject.optString("SCHEDULE_NAME").trim().isEmpty()) {
            if (!SchedulerHandler.isSchedulerNameExist(requestObject.optLong("SCHEDULE_ID"), requestObject.optString("SCHEDULE_NAME", null))) {
               if (requestObject.has("POLICY_ID") && requestObject.has("IMPORT_COLUMNS") && requestObject.has("FILE_PATH")) {
                  String filePath = requestObject.optString("FILE_PATH", null);
                  boolean filePathStatus = true;
                  if (ClusterUtil.isClusteringEnabled()) {
                     filePathStatus = checkFilePath(filePath);
                  }

                  if (filePathStatus) {
                     CSVEnrollmentSchedulerHandler.setSchedulerProps(requestObject);
                     responseObject.put(
                        "sSTATUS",
                        "adssp.admin.policies.scheduler.soon_to_expire_success_" + (requestObject.optLong("SCHEDULE_ID") == 0L ? "created" : "updated")
                     );
                  } else {
                     responseObject.put(
                        "eSTATUS",
                        MessageFormat.format(
                           I18N.getInstance().getBundle().getString("ads.clustering.enabled.file_path_not_exist_in_sch_node"), ClusterUtil.getSchedulerNode()
                        )
                     );
                  }
               }
            } else {
               responseObject.put("eSTATUS", "adssp_admin_policies_scheduler_soon_to_expire_scheduler_name_exist");
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, ":: Exception in saveScheduleDetails ::" + var7.getMessage(), (Throwable)var7);
         responseObject.put("eSTATUS", var7.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   private static boolean checkFilePath(String filePath) {
      boolean res = false;

      try {
         if (!ClusterUtil.isSchedulerNode()) {
            HashMap<String, Object> data = ClusterUtil.constructData("CHECK_AUTO_ENROLL_FILE_PATH");
            data.put("PATH", filePath);
            Address schedulerAddr = ClusterManager.getInstance().getAddress(ClusterUtil.getSchedulerNode());
            Message msg = ClusterManager.getInstance().sendMessage(data, schedulerAddr, -1L);
            Map<String, Object> map = SerializationUtil.deserailize(msg.getBuffer());
            res = (Boolean)map.get("RESPONSE_DATA");
         } else {
            res = filePath != null && new File(filePath).exists();
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in checkFilePath ::" + var6.getMessage(), (Throwable)var6);
      }

      return res;
   }

   public void getScheduleDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         JSONArray enrollmentEnabledPolicies = PolicyHandler.getAllPoliciesWithEnrollPermission(true);
         JSONObject schedulerProp;
         if (requestObject.has("SCHEDULE_ID")) {
            schedulerProp = CSVEnrollmentSchedulerHandler.getSchedulerProps(requestObject.optLong("SCHEDULE_ID"), AuthUtil.getUserCredential().getLoginId());
            schedulerProp.put("IMPORT_COLUMNS", getImportColumn(schedulerProp.optLong("IMPORT_COLUMNS"), false));
            JSONArray policyIds = schedulerProp.optJSONArray("SCHEDULED_POLICY_IDS");
            if (policyIds != null && policyIds.length() > 0) {
               schedulerProp.put("POLICY_ID", policyIds.optLong(0));
            }

            schedulerProp.put("SCHEDULE_FREQUENCY", com.manageengine.adssp.server.scheduler.SchedulerUtil.getScheduledTimeFormat(requestObject, schedulerProp));
            responseObject.put("QUESTIONS_LIST", SQAAuthenticator.getQuestionDetails(schedulerProp.optLong("POLICY_ID")));
         } else {
            schedulerProp = new JSONObject();
            schedulerProp.put("IMPORT_COLUMNS", getImportColumn(2L, false));
            schedulerProp.put("FILE_ENCODING", "UTF-8");
            schedulerProp.put("OVERWRITE", false);
            if (enrollmentEnabledPolicies.length() > 0) {
               Long policyId = enrollmentEnabledPolicies.getJSONObject(0).optLong("POLICY_ID");
               Long defaultPolicyId = PolicyHandler.getDefaultDomainPolicyID();
               String defaultDomain = DomainHandler.getDefaultDomain();

               for (int i = 0; i < enrollmentEnabledPolicies.length(); i++) {
                  if (enrollmentEnabledPolicies.optJSONObject(i).optString("DOMAIN_NAME").equalsIgnoreCase(defaultDomain)) {
                     policyId = enrollmentEnabledPolicies.optJSONObject(i).optLong("POLICY_ID");
                  }

                  if (enrollmentEnabledPolicies.optJSONObject(i).optLong("POLICY_ID") == defaultPolicyId) {
                     policyId = defaultPolicyId;
                     break;
                  }
               }

               schedulerProp.put("POLICY_ID", policyId);
               responseObject.put("QUESTIONS_LIST", SQAAuthenticator.getQuestionDetails(policyId));
               responseObject.put("QUESTION_ID", SQAAuthenticator.getDefaultQuestionId(policyId).toString());
            }
         }

         if (schedulerProp.has("POLICY_ID")) {
            boolean isSavedPolicyPresent = false;

            for (int i = 0; i < enrollmentEnabledPolicies.length(); i++) {
               JSONObject enrollmentEnabledPolicy = enrollmentEnabledPolicies.getJSONObject(i);
               if (schedulerProp.optLong("POLICY_ID") == enrollmentEnabledPolicy.optLong("POLICY_ID")) {
                  isSavedPolicyPresent = true;
                  break;
               }
            }

            if (!isSavedPolicyPresent) {
               JSONObject policyObject = new JSONObject();
               JSONObject policyProps = PolicyHandler.getPolicyConfigProps(schedulerProp.optLong("POLICY_ID"));
               policyObject.put("POLICY_ID", schedulerProp.optLong("POLICY_ID"));
               policyObject.put("POLICY_NAME", policyProps.optString("POLICY_NAME"));
               enrollmentEnabledPolicies.put(policyObject);
            }
         }

         JSONObject customTotpDetails = getCustomTotpConfigDetails(schedulerProp.optLong("POLICY_ID"));
         if (customTotpDetails != null && !customTotpDetails.isEmpty()) {
            responseObject.put("CUSTOM_TOTP_DETAILS", customTotpDetails);
         }

         responseObject.put("ENROLLMENT_ENABLED_POLICIES", enrollmentEnabledPolicies);
         responseObject.put("SCHEDULE_DETAILS", schedulerProp);
         responseObject.put("SUPPORTED_CHARSETS", com.manageengine.adssp.server.util.CommonUtil.SUPPORTED_CHARSETS);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, ":: Exception in getScheduleDetails ::" + var11.getMessage(), (Throwable)var11);
         responseObject.put("eSTATUS", var11.getMessage());
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public static List<String> getImportColumn(long importValue, boolean getDisplayName) {
      List<String> importColumns = new ArrayList<>();
      Long[] filters = new Long[]{1L, 2L, 4L, 8L, 16L, 32L, 64L, 128L, 256L};
      String[] filterEquivalentDisplayStrings = new String[]{
         "adssp.configuration.auto_enroll.question_with_answer",
         "adssp.configuration.auto_enroll.answers",
         "adssp.configuration.auto_enroll.mobile",
         "adssp.configuration.auto_enroll.email_id",
         "adssp.login.tfa.duoweb_heading",
         "adssp.config.quick_enroll.import_types.google_auth_secret",
         "adssp.config.quick_enroll.import_types.ms_auth_secret",
         "adssp.config.quick_enroll.import_types.zoho_auth_secret",
         "adssp.config.quick_enroll.import_types.custom_totp_auth_secret"
      };
      String[] filterEquivalentStrings = new String[]{
         "question", "answer", "mobile", "mail", "duo", "googleauth secret key", "microsoftauth secret key", "zohooneauth secret key", "customtotp secret key"
      };

      for (int i = 0; i < filters.length; i++) {
         if ((i != 1 || !AuditReportHandler.isFilterEnabled(filters[0], importValue)) && AuditReportHandler.isFilterEnabled(filters[i], importValue)) {
            importColumns.add(getDisplayName ? filterEquivalentDisplayStrings[i] : filterEquivalentStrings[i]);
         }
      }

      return importColumns;
   }

   public static String getImportColumn(long importValue, JSONObject requestObject, Long policyId) {
      StringBuilder importColumn = new StringBuilder();
      ADSSPResourceBundle resourceBundle = ResourceBundleMgr.getInstance().getBundle(requestObject);
      List<String> importColumns = getImportColumn(importValue, true);

      for (int i = 0; i < importColumns.size(); i++) {
         if (i > 0) {
            importColumn.append(", ");
         }

         if (importColumns.get(i).equals("adssp.config.quick_enroll.import_types.custom_totp_auth_secret")) {
            JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0]);
            importColumn.append(MessageFormat.format(resourceBundle.getString(importColumns.get(i)), configDetails.optString("AUTHENTICATOR_NAME")));
         } else {
            importColumn.append(resourceBundle.getString(importColumns.get(i)));
         }
      }

      return importColumn.toString();
   }

   public static JSONObject getCustomTotpConfigDetails(Long policyId) {
      JSONObject customTotpDetails = new JSONObject();
      JSONObject configDetails = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[]{true});
      if (configDetails != null && !configDetails.isEmpty()) {
         customTotpDetails.put("DISPLAY_NAME", configDetails.optString("AUTHENTICATOR_NAME"));
         customTotpDetails.put("IS_HARDWARE_TOKEN", configDetails.getBoolean("IS_HARDWARE_TOKEN"));
      }

      return customTotpDetails;
   }
}
