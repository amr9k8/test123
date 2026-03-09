package com.manageengine.adssp.server.api;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.SelectQuery;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.MDMDataSource;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.onpremise.scheduler.util.SchedulerUtil;
import com.manageengine.ads.fw.ssl.ADSURLConnection;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.scheduler.MDMSchedulerHandler;
import com.manageengine.adssp.server.scheduler.SchedulerHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.HttpsURLConnection;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class MDMDataSourceAPI implements MDMDataSource {
   private static Logger logger = Logger.getLogger(MDMDataSourceAPI.class.getName());

   public JSONArray getDomainList(Long loginId) {
      JSONArray domainDetails = new JSONArray();

      try {
         JSONObject domains = DomainHandler.getDomainsAndOUs(loginId, false);
         JSONArray domainList = (JSONArray)domains.opt("domainList");

         for (int i = 0; i < domainList.length(); i++) {
            JSONObject domainProp = (JSONObject)domainList.opt(i);
            String domainName = domainProp.optString("DOMAIN_NAME", null);
            String domainGuid = domainProp.optString("OBJECT_GUID", null);
            String defaultDomain = domainProp.optString("IS_DEFAULT_DOMAIN", null);
            String domainDisplayName = domainProp.optString("DOMAIN_DISPLAY_NAME", null);
            String defaultNamingContext = domainProp.optString("DEFAULT_NAMING_CONTEXT", null);
            JSONObject tempJson = new JSONObject();
            tempJson.put("DOMAIN_NAME", domainName);
            tempJson.put("OBJECT_GUID", domainGuid);
            tempJson.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
            tempJson.put("DEFAULT_NAMING_CONTEXT", defaultNamingContext);
            tempJson.put("IS_DEFAULT_DOMAIN", Boolean.parseBoolean(defaultDomain));
            domainDetails.put(tempJson);
         }
      } catch (Exception var13) {
         logger.log(Level.WARNING, "Exception in getDomainList :" + var13.toString());
         logger.log(Level.WARNING, Arrays.toString((Object[])var13.getStackTrace()));
      }

      return domainDetails;
   }

   public JSONObject getSchedulerDetails(HttpServletRequest request) {
      JSONObject mdmSchedulersDetails = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Boolean isInitialLoad = requestObj.opt("domainName") == null;
         String domainName = isInitialLoad ? DomainHandler.getDefaultDomain(loginId) : requestObj.optString("domainName", null);
         if (!isInitialLoad && !PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
            mdmSchedulersDetails.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
            return mdmSchedulersDetails;
         }

         logger.log(Level.INFO, "Fetching MDM scheduler details for the domain: " + domainName);
         if (isInitialLoad) {
            mdmSchedulersDetails.put("DOMAIN_LIST", this.getDomainList(loginId));
         }

         JSONArray schedulerConfigList = MDMSchedulerHandler.getMDMSchedulersTaskDetails(domainName, null, requestObj);
         mdmSchedulersDetails.put("MDM_SCHEDULER_LIST", schedulerConfigList);
         mdmSchedulersDetails.put("SCHEDULE_PERIODS_LIST", SchedulerUtil.getScheduleTimePeriods(ResourceBundleMgr.getInstance().getClientLocale(request)));
         mdmSchedulersDetails.put("IS_MAIL_SERVER_CONFIGURED", MailHandler.isMailConfigured());
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getMDMSchedulerDetails :" + var9.getMessage(), (Throwable)var9);
      }

      return mdmSchedulersDetails;
   }

   public JSONObject saveSchedulerDetails(HttpServletRequest request) {
      JSONObject status = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         JSONObject requestObj = new JSONObject();
         CommonUtil.parseRequest(request, requestObj);
         JSONObject inputProps = new JSONObject(requestObj.optString("SCHEDULE_CONFIG_PROPS", null));
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         Long scheduleId = inputProps.getLong("SCHEDULE_ID");
         String domainName = inputProps.optString("DOMAIN_NAME", null);
         String schedulerDomainName = MDMSchedulerHandler.getMDMSchedulerProps(scheduleId, "DOMAIN_NAME").optString("DOMAIN_NAME", "");
         if (!PrivilegeAuthorizer.isAuthorizedDomain(schedulerDomainName) || !schedulerDomainName.equals(domainName)) {
            status.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
            return status;
         }

         HashMap scheduleProps = new HashMap();
         scheduleProps.put("SCHEDULE_ID", scheduleId);
         scheduleProps.put("AGENT_ID", inputProps.getLong("AGENT_ID"));
         scheduleProps.put("SCHEDULE_NAME", inputProps.optString("SCHEDULE_NAME", null));
         scheduleProps.put("DESCRIPTION", inputProps.optString("DESCRIPTION", null));
         scheduleProps.put("ADMIN_STATUS", new Integer(3));
         scheduleProps.put("TASK_ID", inputProps.getLong("TASK_ID"));
         scheduleProps.put("TECHNICIAN_NAME", UserUtil.getSamAccountNameByLoginId(loginId));
         JSONObject timeProps = inputProps.getJSONObject("SCHEDULE_TIME_PROPS");
         String schType = timeProps.optString("SCHEDULE_TYPE", null);
         if ("Hourly".equalsIgnoreCase(schType)) {
            scheduleProps.put("TIME_OF_DAY", timeProps.optLong("TIME_PERIOD"));
            scheduleProps.put("MINS_OF_HOUR", timeProps.optLong("HOURLY_MINS_OF_HOUR"));
         } else {
            scheduleProps.put("TIME_OF_DAY", timeProps.optLong("TIME_OF_DAY"));
            scheduleProps.put("MINS_OF_HOUR", timeProps.optLong("MINS_OF_HOUR"));
            scheduleProps.put("DAY_OF_WEEK", timeProps.optInt("DAY_OF_WEEK"));
            scheduleProps.put("DATE_OF_MONTH", timeProps.optInt("DATE_OF_MONTH"));
         }

         scheduleProps.put("SCHEDULE_TYPE", schType);
         scheduleProps.put("DOMAIN_NAME", domainName);
         scheduleProps.put("DOMAIN_DEFAULT_NAMING_CONTEXT", DomainHandler.getDefaultNamingContext(domainName));
         scheduleProps.put("SELECTED_OUS", inputProps.optJSONArray("SELECTED_OUS"));
         scheduleProps.put("SELECTED_GROUPS", inputProps.optJSONArray("SELECTED_GROUPS"));
         String taskName = inputProps.optString("TASK_NAME", null);
         if (taskName.equalsIgnoreCase("MADStatusUpdateTask") && IOSProfileConfigHandler.isExternalMDMServerConfigured()) {
            Map inbuiltSyncSchedulerProps = MDMSchedulerHandler.getExternalStatusSchedulerDetails(inputProps.optString("DOMAIN_NAME", null));
            HashMap clonedScheduleProps = (HashMap)scheduleProps.clone();
            clonedScheduleProps.put("SCHEDULE_ID", (Long)inbuiltSyncSchedulerProps.get("SCHEDULE_ID"));
            clonedScheduleProps.put("SCHEDULE_NAME", inbuiltSyncSchedulerProps.get("SCHEDULE_NAME"));
            clonedScheduleProps.put("DESCRIPTION", inbuiltSyncSchedulerProps.get("DESCRIPTION"));
            clonedScheduleProps.put("TASK_ID", (Long)inbuiltSyncSchedulerProps.get("TASK_ID"));
            clonedScheduleProps.put("AGENT_ID", (Long)inbuiltSyncSchedulerProps.get("AGENT_ID"));
            Long timeOfDay = (Long)scheduleProps.get("TIME_OF_DAY");
            timeOfDay = timeOfDay - 1L >= 0L ? timeOfDay - 1L : 24L + (timeOfDay - 1L);
            clonedScheduleProps.put("TIME_OF_DAY", timeOfDay);
            if (!MDMSchedulerHandler.updateScheduler(clonedScheduleProps)) {
               return status.put("eSTATUS", rb.getString("adssp.config.admin_tools.helpdesk.update_failed"));
            }
         }

         if (!MDMSchedulerHandler.updateScheduler(scheduleProps)) {
            status.put("eSTATUS", rb.getString("adssp.config.admin_tools.helpdesk.update_failed"));
         } else {
            status.put("sSTATUS", rb.getString("adssp.common.text.success_update"));
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception in saveSchedulerDetails :" + var17.getMessage(), (Throwable)var17);
      }

      return status;
   }

   public JSONObject enableDisableScheduler(HttpServletRequest request) {
      JSONObject status = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         Long scheduleId = request.getParameter("SCHEDULE_ID") != null ? Long.parseLong(request.getParameter("SCHEDULE_ID")) : new Long(-1L);
         if (!PrivilegeAuthorizer.isAuthorizedDomain(MDMSchedulerHandler.getMDMSchedulerProps(scheduleId, "DOMAIN_NAME").optString("DOMAIN_NAME", ""))) {
            status.put("eSTATUS", "adssp.login.permission_denied_contact_admin");
            return status;
         }

         Integer currentAdminStatus = SchedulerHandler.enableDisable(scheduleId);
         if (currentAdminStatus != null) {
            String technicianName = MDMSchedulerHandler.updateTechnician(scheduleId);
            status.put("CURRENT_ADMIN_STATUS", currentAdminStatus);
            status.put("UPDATED_TECHNICAN", technicianName);
            status.put("sSTATUS", rb.getString("adssp.common.text.success_update"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in enableDisableScheduler :" + var7.getMessage(), (Throwable)var7);
      }

      return status;
   }

   public void disableMDMSchedulers() {
      MDMSchedulerHandler.disableMDMSchedulers();
   }

   public String getTimeinCustomFormat(Long time, HttpServletRequest request) {
      JSONObject requestObj = new JSONObject();
      CommonUtil.parseRequest(request, requestObj);
      return TimeZoneUtil.getTimeInCustomFormat(time, requestObj);
   }

   public SelectQuery getSQForUsers(Hashtable props) {
      return UserUtil.getSQForUsersList(props);
   }

   public ArrayList<Properties> getUsersList(Hashtable queryData) {
      return UserUtil.getUsersList(queryData);
   }

   public JSONObject getAccessUrlProps() {
      JSONObject serverProps = new JSONObject();

      try {
         serverProps = AccessURLHandler.getAccessURLProperties();
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return serverProps;
   }

   public String getDefaultDomainName() {
      return DomainHandler.getDefaultDomainName();
   }

   public boolean isAuthorizedDomains(JSONArray domains) {
      return PrivilegeAuthorizer.isAuthorizedDomains(domains);
   }

   public HashMap<String, String> getCustomConfigurationEntries() {
      HashMap<String, String> entries = new HashMap<>();

      try {
         JSONObject mobileSettings = MobileUtil.getMobileAppSettings();
         boolean isSSLPinningEnabled = mobileSettings.optBoolean("FORCE_SSL_PINNING", false);
         if (isSSLPinningEnabled) {
            String includeCertDetailsInMdm = ADSSPPersUtil.getSyMParameter("INCLUDE_CERT_DETAILS_IN_MDM");
            boolean canIncludeCertDetailsInMdm = StringUtil.isEmpty(includeCertDetailsInMdm) ? true : Boolean.parseBoolean(includeCertDetailsInMdm);
            if (canIncludeCertDetailsInMdm) {
               JSONObject props = AccessURLHandler.getAccessURLProperties();
               String accessURL = AccessURLHandler.computeAccessURL(props);
               String certificate = this.getCertificateString(accessURL);
               entries.put("sslCertificate", certificate);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getCustomConfigurationEntries :: " + var9.getMessage(), (Throwable)var9);
      }

      return entries;
   }

   public String getCertificateString(String accessURL) {
      try {
         HttpsURLConnection connection = (HttpsURLConnection)ADSURLConnection.openADSURLConnection(accessURL);
         connection.connect();
         Certificate[] cert = connection.getServerCertificates();
         X509Certificate[] untrustedCerts = Arrays.copyOf(cert, cert.length, X509Certificate[].class);
         String certificate = Base64.getEncoder().encodeToString(untrustedCerts[0].getEncoded());
         connection.disconnect();
         return certificate;
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getCertificateString :: " + var6.getMessage(), (Throwable)var6);
         return null;
      }
   }
}
