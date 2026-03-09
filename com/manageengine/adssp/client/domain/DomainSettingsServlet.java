package com.manageengine.adssp.client.domain;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.Handler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.PERMISSION;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainOperations;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class DomainSettingsServlet {
   private static Logger logger = Logger.getLogger(DomainSettingsServlet.class.getName());
   private static volatile DomainSettingsServlet instance = null;

   public static DomainSettingsServlet getInstance() {
      if (instance == null) {
         synchronized (DomainSettingsServlet.class) {
            if (instance == null) {
               instance = new DomainSettingsServlet();
            }
         }
      }

      return instance;
   }

   private DomainSettingsServlet() {
   }

   public void getDomainSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject domainDetails = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         String message = null;
         if (DomainHandler.startDomainDiscovery()) {
            message = rb.getString("adssp.layout.domain_setting.status.discovery_progress");
         }

         domainDetails.put("IS_AUTHENTICATION_REQUIRED", "false");
         ArrayList list = DomainHandler.getConfiguredList(loginId);
         domainDetails.put("DOMAIN_DETAILS", list);
         String operation = "init";
         domainDetails.put("operation", operation);
         if (message != null) {
            domainDetails.put("message", message);
         }

         domainDetails.put("SCHEDULE_PERIODS_LIST", SchedulerUtil.getScheduleTimePeriods());
         domainDetails.put("SCHEDULER_PROPS", this.getADSyncSchedulerDetails());
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getDomainSettings" + var9.getMessage(), (Throwable)var9);
      }

      CommonUtil.setResponseJSON(response, domainDetails.toString());
   }

   public void setDefaultDomain(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject json = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String message = rb.getString("adssp.domain_settings.default_domain_change_failed");

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         if (!ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())) {
            throw new ADSSPException(rb.getString("adssp.login.common.error.permission_denied"));
         }

         if (!DomainHandler.setDefaultDomain(domainName, new boolean[0])) {
            throw new ADSSPException(message);
         }

         message = MessageFormat.format(rb.getString("adssp.domain_settings.default_domain_changed"), domainName);
         json.put("sSTATUS", message);
      } catch (ADSSPException var7) {
         logger.log(Level.SEVERE, ":: Exception in the setDefaultDomain::" + var7.getMessage());
         json.put("eSTATUS", var7.getMessage());
      } catch (Exception var8) {
         json.put("eSTATUS", message);
         logger.log(Level.SEVERE, "Exception in getDomainSettings" + var8.getMessage(), (Throwable)var8);
      }

      CommonUtil.setResponseJSON(response, json.toString());
   }

   public void deleteDomain(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject json = new JSONObject();
      String message = "";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         if (!ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId())) {
            throw new Exception(rb.getString("adssp.login.common.error.permission_denied"));
         }

         if (DomainHandler.deleteDomain(domainName)) {
            json.put("sSTATUS", rb.getString("adssp.layout.domain_setting.status.deleted"));
         } else {
            json.put("eSTATUS", rb.getString("adssp.layout.domain_setting.status.problem_deleting"));
         }
      } catch (ADSSPException var7) {
         message = var7.getMessage(request);
         logger.log(Level.SEVERE, ":: Exception in the deleteDomain::" + var7.getMessage());
         json.put("eSTATUS", message);
         request.setAttribute("errHandler", "1");
      } catch (Exception var8) {
         message = var8.getMessage();
         json.put("eSTATUS", message);
         request.setAttribute("errHandler", "1");
      }

      CommonUtil.setResponseJSON(response, json.toString());
   }

   public void refreshDomain(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject json = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONArray selectedUpdates = new JSONArray(request.getParameter("UPDATE_PARAMS"));
      String message = rb.getString("adssp.layout.domain_setting.status.refresh_processed");
      String domainName = request.getParameter("DOMAIN_NAME");

      try {
         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.common.error.permission_denied");
         }

         DomainHandler.updateDomain(domainName, 1L, selectedUpdates);
         json.put("sSTATUS", message);
      } catch (ADSSPException var9) {
         logger.log(Level.SEVERE, ":: Exception in the refreshDomain::" + var9.getMessage());
         json.put("eSTATUS", var9.getMessage());
      } catch (Exception var10) {
         json.put("eSTATUS", var10.getMessage());
      }

      CommonUtil.setResponseJSON(response, json.toString());
   }

   public void editDisplayName(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject json = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String statusMessage = rb.getString("adssp.domain_settings.domain_display_name_change_failed");

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         String domainDisplayName = request.getParameter("DOMAIN_DISPLAY_NAME");
         if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.common.error.permission_denied");
         }

         DomainHandler.updateDomainConfigParam(domainName, "DOMAIN_DISPLAY_NAME", domainDisplayName);
         statusMessage = MessageFormat.format(rb.getString("adssp.domain_settings.domain_display_name_changed"), domainName);
         json.put("sSTATUS", statusMessage);
      } catch (ADSSPException var8) {
         logger.log(Level.SEVERE, ":: Exception in the editDisplayName::" + var8.getMessage());
         json.put("eSTATUS", var8.getMessage());
      } catch (Exception var9) {
         json.put("eSTATUS", statusMessage);
         logger.log(Level.SEVERE, "Exception in editDisplayName" + var9.getMessage(), (Throwable)var9);
      }

      CommonUtil.setResponseJSON(response, json.toString());
   }

   public void discoverDCs(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject json = new JSONObject();
      JSONArray finalDCList = new JSONArray();

      try {
         String domainName = request.getParameter("DOMAIN_NAME");
         if (!ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId()) && !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.common.error.permission_denied");
         }

         Boolean isdcListEmpty = false;
         String dcsString = request.getParameter("DCS");
         JSONArray dcs = new JSONArray();
         if (!"".equals(dcsString)) {
            dcs = new JSONArray(dcsString);
         }

         ArrayList dcList = null;
         dcList = ADHandler.GetDCName(domainName);
         if (dcList != null && !dcList.isEmpty()) {
            for (int i = 0; i < dcList.size(); i++) {
               JSONObject temp = new JSONObject();
               Boolean isAdded = false;
               String dcName = (String)dcList.get(i);
               temp.put("DC_NAME", dcName);

               for (int j = 0; j < dcs.length(); j++) {
                  String dc = (String)dcs.get(j);
                  if (dc.equalsIgnoreCase(dcName)) {
                     isAdded = true;
                  }
               }

               temp.put("IS_ADDED", isAdded);
               finalDCList.put(temp);
            }
         } else {
            isdcListEmpty = true;
         }

         json.put("IS_DCLIST_EMPTY", isdcListEmpty);
         json.put("ALL_DC_LIST", finalDCList);
      } catch (ADSSPException var16) {
         logger.log(Level.SEVERE, ":: Exception in the discoverDCs::" + var16.getMessage());
         json.put("eSTATUS", var16.getMessage());
      } catch (Exception var17) {
         json.put("STATUS", var17.getMessage());
         logger.log(Level.SEVERE, "Exception in discoverDCs" + var17.getMessage(), (Throwable)var17);
      }

      CommonUtil.setResponseJSON(response, json.toString());
   }

   public void updateDomainDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject json = new JSONObject();
      String message = "";

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String operation = request.getParameter("OPERATION");
         JSONObject domainProps = new JSONObject(request.getParameter("DOMAIN_PROPS"));
         Long loginId = 1L;
         String errHandler = "0";
         String userName = "";
         String userPwd = "";
         if ("true".equals(domainProps.optString("IS_AUTHENTICATION_REQUIRED", null))) {
            userName = domainProps.optString("USER_DISTINGUISHED_NAME", null);
            userPwd = domainProps.optString("PASSWORD", null);
            userPwd = ClientEncryptionHandler.getPlainText(userPwd);
         }

         String domainName = domainProps.optString("DOMAIN_NAME", null);
         Properties prop = new Properties();
         prop.put("DOMAIN_NAME", domainName);
         prop.put("USER_DISTINGUISHED_NAME", userName);
         prop.put("PASSWORD", userPwd);
         prop.put("IS_AUTHENTICATION_REQUIRED", domainProps.optString("IS_AUTHENTICATION_REQUIRED", null));
         Properties selectedDomain = DomainHandler.getSelectedDomain(loginId);
         if (!ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId()) && !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            throw new ADSSPException("adssp.login.common.error.permission_denied");
         }

         if (selectedDomain.getProperty("IS_DEFAULT_DOMAIN") != null && !selectedDomain.getProperty("IS_DEFAULT_DOMAIN").equalsIgnoreCase("false")) {
            prop.put("IS_DEFAULT_DOMAIN", "false");
         } else {
            prop.put("IS_DEFAULT_DOMAIN", "true");
         }

         ArrayList dcList = new ArrayList();
         JSONArray dcListJson = domainProps.getJSONArray("DOMAIN_CONTROLLERS_NAME");

         for (int k = 0; k < dcListJson.length(); k++) {
            String dcName = dcListJson.getString(k);
            dcList.add(dcName);
         }

         prop.put("DOMAIN_CONTROLLER_LIST", dcList);

         try {
            if ("add".equals(operation)) {
               Boolean empSearchEnabledBfrDomAddition = Handler.isAllowedAction(PERMISSION.DIR_SEARCH);
               if (DomainHandler.addDomainDetails(prop, new boolean[0])) {
                  if (!empSearchEnabledBfrDomAddition && Handler.isAllowedAction(PERMISSION.DIR_SEARCH)) {
                     Handler.addOrRemovePermission(request, PERMISSION.DIR_ORG_CHART, true);
                     Handler.addOrRemovePermission(request, PERMISSION.DIR_SEARCH, true);
                  }

                  message = rb.getString("adssp.layout.domain_setting.status.domain_added");
                  json.put("sSTATUS", message);
               } else {
                  message = rb.getString("adssp.layout.domain_setting.status.problem_adding");
                  json.put("eSTATUS", message);
               }
            } else {
               Properties p = DomainHandler.getConfiguredValues(domainName, loginId);
               prop.put("IS_DEFAULT_DOMAIN", p.get("IS_DEFAULT_DOMAIN"));
               prop.put("DOMAIN_DISPLAY_NAME", p.get("DOMAIN_DISPLAY_NAME"));
               if (!DomainHandler.updateDomainDetails(prop, new boolean[0])) {
                  message = rb.getString("adssp.layout.domain_setting.status.problem_updating");
                  json.put("eSTATUS", message);
               } else {
                  Hashtable adsyncResults = DomainOperations.getADSyncResults("user", (String)p.get("DEFAULT_NAMING_CONTEXT"));
                  String[] selectedUpdates = new String[]{"Exchange", "Policy"};
                  if (((String)prop.get("MESSAGE")).equalsIgnoreCase("Success") && adsyncResults.get("COOKIE_VALUE") == null
                     || adsyncResults.get("COOKIE_VALUE").equals("")) {
                     selectedUpdates = new String[]{"Exchange", "Policy", "Others", "Computers", "Group", "OU"};
                  }

                  JSONArray selUpdate = new JSONArray(selectedUpdates);
                  DomainHandler.updateDomain(domainName, loginId, selUpdate);
                  message = rb.getString("adssp.layout.domain_setting.status.updated_success");
                  json.put("sSTATUS", message);
               }
            }
         } catch (ADSSPException var21) {
            message = var21.getMessage(request);
            String message_key = var21.getMessage();
            int no = LicenseUtil.getPurchasedDomains();
            if ("adssp.login.common.error.license_limit_exceeded".equals(message_key)) {
               message = MessageFormat.format(message, no);
            }

            json.put("eSTATUS", message);
            logger.log(Level.SEVERE, "::Exception in the updateDomainDetails::" + message);
            if (!message_key.equals("adssp.domain.common.error.exception_domain_exist")) {
               json.put("TROUBLESHOOT_ACTION", new JSONArray(new Object[]{"domainSettingTroubleshoot"}));
               json.put("TROUBLESHOOT_TEXT", new JSONArray(new Object[]{rb.getString("adssp.common.text.troubleshoot")}));
            }

            json.put("AUTO_CLOSE", false);
            errHandler = "1";
         } catch (Exception var22) {
            logger.log(Level.SEVERE, "Exception in updateDomainDetails" + var22.getMessage(), (Throwable)var22);
            message = rb.getString(var22.getMessage());
            logger.log(Level.SEVERE, "::Exception in the updateDomainDetails::" + message);
            json.put("eSTATUS", message);
            json.put("TROUBLESHOOT_ACTION", new JSONArray(new Object[]{"domainSettingTroubleshoot"}));
            json.put("TROUBLESHOOT_TEXT", new JSONArray(new Object[]{rb.getString("adssp.common.text.troubleshoot")}));
            json.put("AUTO_CLOSE", false);
            errHandler = "1";
         }

         request.setAttribute("errHandler", errHandler);
      } catch (Exception var23) {
         json.put("eSTATUS", var23.getMessage());
         logger.log(Level.SEVERE, "Exception in updateDomainDetails" + var23.getMessage(), (Throwable)var23);
      }

      CommonUtil.setResponseJSON(response, json.toString());
   }

   public JSONObject getADSyncSchedulerDetails() throws Exception {
      JSONObject schProps = new JSONObject();

      try {
         ArrayList scheduleList = SchedulerHandler.getDefaultSchedulerProps();

         for (int i = 0; i < scheduleList.size(); i++) {
            Properties p = (Properties)scheduleList.get(i);
            String adminStatus = (String)p.get("ADMIN_STATUS");
            String schName = (String)p.get("SCHEDULE_NAME");
            if (schName.equalsIgnoreCase("adssp.xml.schedule.name.adupdate")) {
               HashMap map = (HashMap)p.get("SCHEDULED_AT");
               Long timeOfDay = (Long)map.get("TIME_OF_DAY");
               Long timePeriod = (Long)map.get("TIME_PERIOD");
               if (timeOfDay != null) {
                  String repeatFreq = (String)map.get("SCHEDULE_TYPE");
                  schProps.put("SCHEDULE_TYPE", repeatFreq);
                  schProps.put("TIME_OF_DAY", timeOfDay);
               } else if (timePeriod != null) {
                  if ("adssp.xml.schedule.name.adupdate".equalsIgnoreCase(schName)) {
                     timePeriod = (Long)map.get("TIME_PERIOD") / 60L;
                     schProps.put("HOURLY_MINS_OF_HOUR", (Long)map.get("TIME_PERIOD") % 60L);
                  }

                  schProps.put("SCHEDULE_TYPE", "Hourly");
                  schProps.put("TIME_PERIOD", timePeriod);
               }

               Integer dayOfWeek = (Integer)map.get("DAY_OF_WEEK");
               Integer dateOfMonth = (Integer)map.get("DATE_OF_MONTH");
               if (dayOfWeek != null) {
                  schProps.put("DAY_OF_WEEK", dayOfWeek);
               }

               if (dateOfMonth != null) {
                  schProps.put("DATE_OF_MONTH", dateOfMonth);
               }

               schProps.put("SCHEDULE_NAME", schName);
               schProps.put("IS_ENABLED", adminStatus.equals("ENABLED"));
               schProps.put("SCHEDULE_ID", p.get("SCHEDULE_ID"));
               break;
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in getADSyncSchedulerDetails" + var12.getMessage(), (Throwable)var12);
      }

      return schProps;
   }

   public void saveADSyncScheduler(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject json = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject map = new JSONObject();
         String scheduleId = request.getParameter("SCHEDULE_ID");
         JSONObject scheduleProps = new JSONObject(request.getParameter("SCHEDULE_PROPS"));
         String isEnabled = scheduleProps.optString("IS_ENABLED", null);
         if ("true".equals(isEnabled)) {
            String schType = scheduleProps.optString("SCHEDULE_TYPE", null);
            String schName = scheduleProps.optString("SCHEDULE_NAME", null);
            map.put("SCHEDULE_NAME", schName);
            map.put("SCHEDULE_TYPE", schType);
            map.put("DAY_OF_WEEK", Integer.valueOf(scheduleProps.optString("DAY_OF_WEEK", null)));
            map.put("DATE_OF_MONTH", Integer.valueOf(scheduleProps.optString("DATE_OF_MONTH", null)));
            if ("Hourly".equalsIgnoreCase(schType)) {
               map.put("TIME_OF_DAY", Long.valueOf(scheduleProps.optString("TIME_PERIOD", null)));
               map.put("HOURLY_MINS_OF_HOUR", Long.valueOf(scheduleProps.optString("HOURLY_MINS_OF_HOUR", null)));
            } else {
               map.put("TIME_OF_DAY", Long.valueOf(scheduleProps.optString("TIME_OF_DAY", null)));
            }

            SchedulerHandler.updateScheduler(map);
         } else {
            SchedulerHandler.disableScheduler(Long.parseLong(scheduleId));
         }

         json.put("sSTATUS", rb.getString("adssp.common.text.success_update"));
      } catch (Exception var11) {
         json.put("eSTATUS", var11.getMessage());
         logger.log(Level.SEVERE, "Exception in saveADSyncScheduler" + var11.getMessage(), (Throwable)var11);
      }

      CommonUtil.setResponseJSON(response, json.toString());
   }

   public void updateLocalUserDirectory(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();
      boolean autoCloseStatus = true;

      try {
         if (ADSSPRoleHandler.isDefaultAdmin()) {
            String isLocalUserDomainEnabled = request.getParameter("CSV_DIRECTORY_ENABLED");
            if (!Boolean.parseBoolean(isLocalUserDomainEnabled)) {
               DomainHandler.removeLocalUserDomain();
            } else {
               if (PolicyHandler.isAlreadyExists(PolicyHandler.getLocalUserPolicyName(), 0L)) {
                  throw new ADSSPException("adssp.configuration.selfservice.mfa.local_user_mfa.policy_name_already_in_use");
               }

               PolicyHandler.addLocalUserPolicy();
               responseObject.put("REDIRECT_LOCAL_USER_POLICY", true);
               responseObject.put("LOCAL_USER_POLICY_ID", PolicyHandler.getLocalUserPolicyID());
            }

            ADSSPPersUtil.updateSyMParameter("IS_LOCAL_USER_FEATURE_ENABLED", isLocalUserDomainEnabled);
            autoCloseStatus = !Boolean.parseBoolean(isLocalUserDomainEnabled);
            responseObject.put(
               "sSTATUS",
               Boolean.parseBoolean(isLocalUserDomainEnabled)
                  ? "adssp.configuration.selfservice.mfa.local_user_mfa.enable_local_mfa_status"
                  : "adssp.configuration.selfservice.mfa.local_user_mfa.disable_local_mfa_status"
            );
         } else {
            responseObject.put("eSTATUS", "adssp.login.common.error.permission_denied");
         }
      } catch (ADSSPException var6) {
         logger.log(Level.SEVERE, "Exception in localUserDirectory::" + var6.getMessage());
         responseObject.put("eSTATUS", var6.getMessage());
      } catch (Exception var7) {
         responseObject.put("eSTATUS", "adssp.common.text.unexpected_error");
         logger.log(Level.SEVERE, "Exception in localUserDirectory ::" + var7.getMessage(), (Throwable)var7);
      }

      responseObject.put("AUTO_CLOSE", autoCloseStatus);
      CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
