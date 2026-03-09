package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.TechnicianUtil;
import com.manageengine.ads.fw.api.JSONAPIUtil;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.sso.NTLMHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import jespa.http.HttpSecurityService;
import org.json.JSONArray;
import org.json.JSONObject;

public class FilterHandler {
   private static Logger logger = Logger.getLogger("AuthorizationLogger");
   private static FilterHandler handler = null;
   private static Properties uRLVsActionIds = null;
   private JSONObject domainVsService = new JSONObject();
   public static String serviceUnavailableUrl = "ServiceUnAvailable.do?selectedService=unAvailable&selectedTab=selectedService";
   public final String[] defaultAllowedURLs = new String[]{
      "/404.do",
      "/ServletAPI/i18n/getI18NKeys",
      "/ServletAPI/header/getHeaderElements",
      "/ServletAPI/accounts/enrollment",
      "/ServletAPI/accounts/selfservice",
      "/ServletAPI/accounts/umcp",
      "/ServletAPI/accounts/mfa",
      "/ServletAPI/accounts/checkStatus",
      "/ServletAPI/accounts/initApplication",
      "/ServletAPI/accounts/checkDuoV4Status",
      "/ServletAPI/accounts/clearDuoV4Status",
      "/showLogin.cc",
      "/adminLogin.cc",
      "/errorPage.cc",
      "/AccountsSignOut.cc",
      "/UnAuthAction.cc",
      "/OrgChartLink.cc",
      "/authorization.do",
      "/logout.do",
      "/errorPage.do",
      "/AgentStatusUpdate.cc",
      "/MachineMFAResponse.cc",
      "/AgentPasswordSelfService.cc",
      "/UserMustChangePwd.cc",
      "/CheckEnrollment.cc",
      "/mSessionExpiry.do",
      "/m/mMFA",
      "/AccountSession.cc",
      "/LicenseError.cc",
      "/ServletAPI/mfa/radius/preauth",
      "/ServletAPI/mfa/radius/auth",
      "/ServletAPI/mfa/radius/authstatus",
      "/ServletAPI/accounts/login",
      "/samlError.cc",
      "/EPMFAErrorPage.cc",
      "/SecureLinkMFAResponse.cc",
      "/ServletAPI/accounts/ping"
   };
   public final String[] freeToolAllowedURLs = new String[]{
      "/404.do",
      "/ServletAPI",
      "/showLogin.cc",
      "/adminLogin.cc",
      "/SSOutAction.do",
      "/authorization.do",
      "/LiveChat.do",
      "/LanguageList.cc",
      "/AppsHome.do",
      "/AppsPane.do",
      "/JumpToAction.do",
      "/errorPage.do",
      "/logout.do",
      "/LicenseError.cc",
      "/webclient/index.html",
      "/RestAPI/WC/Clustering",
      "/RestAPI",
      "/RestAPI/WC/Notification",
      "/RestAPI/WC/OAuthSetting",
      "/RestAPI/WC/MailSettings",
      "/RestAPI/WC/AutoBackupAction",
      "/RestAPI/WC/GetTableData",
      "/RestAPI/WC/PushNotification"
   };
   public final String[] empSearchURLs = new String[]{
      "/EmpSearch.cc",
      "/unAuth/EmployeeSearch",
      "/ServletAPI/DirSearch/initSearch",
      "/ServletAPI/DirSearch/showResult",
      "/ServletAPI/DirSearch/stopSearch",
      "/m/mSearch"
   };
   public final String[] orgChartURLs = new String[]{
      "/unAuth/OrganizationChart",
      "/ServletAPI/DirSearch/organizationChart/getAllManagers",
      "/ServletAPI/DirSearch/organizationChart/getDirectReports",
      "/ServletAPI/DirSearch/organizationChart/getUserProperties"
   };
   public final String[] dashboardURLs = new String[]{"/ServletAPI/dashboard/loadDashboardContainer", "/ServletAPI/dashboard/loadAllDashboardContainers"};
   public final String[] allowedDemoPostURLwithoutRestriction = new String[]{
      "/ServletAPI/popup/getGroupAndOu",
      "/ServletAPI/popup/getTreeViewOu",
      "/ServletAPI/dashboard/loadDashboardContainer",
      "/ServletAPI/support/FeedbackAPIs/getFeedbackStatus",
      "/ServletAPI/support/FeedbackAPIs/updateFeedbackSettings",
      "/ServletAPI/support/FeedbackAPIs/attachLogs",
      "/ServletAPI/support/FeedbackAPIs/checkConnectivity",
      "/ServletAPI/support/FeedbackAPIs/submitForm",
      "/ServletAPI/reportsData/getReportDets",
      "/ServletAPI/admin/SmardCardSettings/getSmartCardConfig",
      "/ServletAPI/admin/LangCustomization/getResources",
      "/ServletAPI/admin/LangCustomization/getParams",
      "/ServletAPI/admin/LangCustomization/getModifiedText",
      "/ServletAPI/admin/LangCustomization/getParentText",
      "/ServletAPI/admin/RestrictUsers/getToBeRestrictedUsers",
      "/ServletAPI/admin/RestrictUsers/getRestrictedUsers",
      "/ServletAPI/configuration/logonAgent/getComputers",
      "/ServletAPI/Reports/printableView",
      "/ServletAPI/reports/Reports/exportReport",
      "/ServletAPI/admin/RestrictUsers/exportReport",
      "/ServletAPI/admin/LangCustomization/getInitValues",
      "/api/json/idmappAdvancedConfigurations",
      "/api/json/idmapps",
      "/api/json/idmappCategories",
      "/api/json/idmappPolicyDetails",
      "/api/json/idmappConfigurations/getIDPConfigDetails",
      "/api/json/idmappAccountLinkings/getAccountMappingDetails",
      "/api/json/idmappConfigurations",
      "/api/json/idmappAccountLinkings",
      "/ServletAPI/admin/PersonalizeSettings/getPersonalizeSettings",
      "/api/json/{id}",
      "/api/json/conditionalAccess/accessPolicies/addPatternFactor",
      "/api/json/conditionalAccess/accessPolicies/removePatternFactor",
      "/ServletAPI/configuration/csvEnrollment/generateSampleCSV",
      "/ServletAPI/admin/SSLTool/generateCSR",
      "/ServletAPI/reports/generateSampleCSV",
      "/ServletAPI/Menu/getChildActions",
      "/ServletAPI/Reports/getPreviousAttempts",
      "/api/json/conditionalAccess/accessGeneralDetails"
   };
   public final String[] restrictedDemoGetURLs = new String[]{
      "/ServletAPI/configuration/downloadNPSExtension",
      "/ServletAPI/configuration/downloadOWAIISModule",
      "/ServletAPI/configuration/logonAgent/getInstallationKey",
      "/ServletAPI/configuration/logonAgent/regenerateInstallationKey",
      "/ServletAPI/configuration/logonAgent/downloadWindowsVBScript"
   };
   public final String[] whitelistedMobURLs = new String[]{
      "/m",
      "/m/",
      "/m/home",
      "/m/mSearch",
      "/m/mAuthorization.do",
      "/m/mLogin",
      "/m/mErrorPage",
      "/m/mSessionExpiry",
      "/m/mDeviceEnrollment",
      "/m/mMFARecovery",
      "/m/mSelfChangePassword",
      "/m/mEnrollment",
      "/m/mLogout",
      "/m/mDisclaimer",
      "/m/mSelfService",
      "/m/mMFA",
      "/m/mLoginAction",
      "/m/mUserMustChangePwd"
   };
   public final String[] nonEnrollmentAllowedURLS = new String[]{
      "/ServletAPI/selfservice/personalize/setUserPersonalizeSettings", "/ServletAPI/selfservice/personalize/restoreDefaults"
   };

   public static FilterHandler getInstance() {
      if (handler == null) {
         synchronized (FilterHandler.class) {
            if (handler == null) {
               handler = new FilterHandler();
            }
         }
      }

      return handler;
   }

   private FilterHandler() {
   }

   public boolean isAuthorizedURL(String path, HttpServletRequest servletReq) {
      if (path.endsWith(".cc")) {
         path.replace(".cc", ".do");
      }

      if (uRLVsActionIds == null) {
         uRLVsActionIds = TechnicianUtil.getURLVsActionIds();
      }

      String actionIdOfPath = uRLVsActionIds.getProperty(path);
      if (actionIdOfPath != null) {
         if (PrivilegeAuthorizer.isAuthorizedAccess(servletReq, path, Long.valueOf(actionIdOfPath))) {
            return true;
         } else {
            logger.log(Level.INFO, "Not Authorized URL :: " + path);
            return false;
         }
      } else {
         return true;
      }
   }

   public Hashtable getESAndOCProps(Long spId) {
      Hashtable ESAndOCProps = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject dataObj = CommonUtil.getCachedPersistence().get("ADSMSearchProfile", crit);
         Row row = dataObj.getFirstRow("ADSMSearchProfile");
         ESAndOCProps.put("IS_ENABLED", row.get("IS_ENABLED"));
         ESAndOCProps.put("SHOW_ON_LOGIN_PAGE", row.get("SHOW_ON_LOGIN_PAGE"));
         ESAndOCProps.put("ENABLE_OU_CHART", row.get("ENABLE_OU_CHART"));
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return ESAndOCProps;
   }

   public boolean isAuthorizedURLBL(String path, HttpServletRequest request) throws Exception {
      List<String> empSearchURLsList = Arrays.asList(this.empSearchURLs);
      List<String> orgChartURLsList = Arrays.asList(this.orgChartURLs);
      List<String> dashboardURLsList = Arrays.asList(this.dashboardURLs);
      boolean isAuthorized = false;
      Hashtable searchProfile = this.getESAndOCProps(1L);
      Boolean showOnLoginPage = ((String)searchProfile.get("SHOW_ON_LOGIN_PAGE")).equals("1") && ((String)searchProfile.get("IS_ENABLED")).equals("1");
      if (orgChartURLsList.contains(path)) {
         String isOCEnabled = (String)searchProfile.get("ENABLE_OU_CHART");
         if (isOCEnabled.equals("1") && showOnLoginPage) {
            isAuthorized = true;
         }
      } else if (empSearchURLsList.contains(path)) {
         String isESEnabled = (String)searchProfile.get("IS_ENABLED");
         if (isESEnabled.equals("1") && showOnLoginPage) {
            isAuthorized = true;
         }
      } else if (dashboardURLsList.contains(path)) {
         isAuthorized = true;
      } else if (path.equals("/LanguageList.cc") || path.contains("/SSOSAMLAuthenticator.cc") || path.contains("iamapps/ssologout")) {
         isAuthorized = true;
      } else if (path.contains("iamapps/ssologin") || path.contains("/sso/oauth")) {
         isAuthorized = true;
      } else if (path.contains("/ServletAPI/accounts/disclaimer") || path.contains("/m/mDisclaimer")) {
         isAuthorized = getInstance().isAuthorizedURL(path, request);
      }

      return isAuthorized;
   }

   public HttpSecurityService getNTLMService(String domain) {
      HttpSecurityService service = null;

      try {
         String domainName = "";
         JSONObject domainDetails = DomainHandler.getDomainDetails(domain);
         if (domainDetails.has("DOMAIN_NAME")) {
            domainName = domainDetails.optString("DOMAIN_NAME", null);
         }

         if (this.domainVsService.has(domain) && NTLMHandler.isNTLMEnabled(domainName)) {
            service = (HttpSecurityService)this.domainVsService.get(domain);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return service;
   }

   public void setNTLMService(String domain, HttpSecurityService service) {
      try {
         if (this.domainVsService.has(domain)) {
            try {
               ((HttpSecurityService)this.domainVsService.get(domain)).destroy();
            } catch (Exception var4) {
               logger.log(Level.INFO, "Exception in destroying jespa service : " + var4.getMessage());
            }

            this.domainVsService.remove(domain);
         }

         if (service != null) {
            this.domainVsService.put(domain, service);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public List<String> getAllowedURLsList() {
      List defaultAllowedURLsList = new ArrayList<>(Arrays.asList(getInstance().defaultAllowedURLs));
      if (com.manageengine.adssp.server.util.CommonUtil.isDemo()) {
         defaultAllowedURLsList.add("/LogonLayout.do");
      }

      return defaultAllowedURLsList;
   }

   public boolean isModifyActionRestricted(String path, HttpServletRequest request, HttpServletResponse response) throws Exception {
      boolean isDeny = false;
      String httpMethod = request.getMethod();
      Boolean isModifyAction = httpMethod.equalsIgnoreCase("POST") || httpMethod.equalsIgnoreCase("DELETE") || httpMethod.equalsIgnoreCase("PATCH");
      if (isModifyAction) {
         if (com.manageengine.ads.fw.util.CommonUtil.isDemo() && !this.isModifyActionsAllowedForDemoSite(path, request)) {
            throw new ADSSPException("Demo mode write access", "DEMO_RESTRICTION");
         }

         HttpSession reqSession = request.getSession();
         Boolean isDomainUser = (Boolean)reqSession.getAttribute("IS_DOMAIN_USER");
         Boolean checkRestriction = path.startsWith("/ServletAPI/selfservice/");
         if (isDomainUser != null && isDomainUser && checkRestriction) {
            JSONObject errorDetails = new JSONObject();
            EnrollmentToken productEnrollmentToken = (EnrollmentToken)reqSession.getAttribute("ENROLLMENT_TOKEN");
            List<String> allowedURLsForNonEnrolledUsers = Arrays.asList(this.nonEnrollmentAllowedURLS);
            if (!allowedURLsForNonEnrolledUsers.contains(path)) {
               isDeny = SelfServiceUtil.isUserActionRestricted(reqSession, path, errorDetails);
            }

            if (!isDeny && (path.equals("/ServletAPI/selfservice/editEnrollmentData") || path.equals("/ServletAPI/selfservice/enrollment"))) {
               String authIdStr = request.getParameter("AUTH_ID");
               if (authIdStr != null) {
                  try {
                     Long authId = Long.valueOf(authIdStr);
                     if (!productEnrollmentToken.getEnabledAuths().contains(authId)) {
                        errorDetails.put("errorMessage", "INVALID AUTH_ID");
                        isDeny = true;
                     }
                  } catch (Exception var15) {
                     var15.printStackTrace();
                  }
               }
            }

            if (isDeny) {
               com.manageengine.ads.fw.util.CommonUtil.setResponseText(
                  response, new JSONObject().put("eSTATUS", errorDetails.optString("errorMessage")).toString()
               );
            }
         }
      } else if (httpMethod.equalsIgnoreCase("GET")) {
         List<String> restrictedURLs = Arrays.asList(this.restrictedDemoGetURLs);
         if (com.manageengine.ads.fw.util.CommonUtil.isDemo() && restrictedURLs.contains(path)) {
            throw new ADSSPException("Demo mode write access", "DEMO_RESTRICTION");
         }
      }

      return isDeny;
   }

   public boolean isModifyActionsAllowedForDemoSite(String path, HttpServletRequest request) throws Exception {
      boolean isAllowed = false;
      List<String> allowedPostURLs = Arrays.asList(this.allowedDemoPostURLwithoutRestriction);
      if (allowedPostURLs.contains(path)) {
         isAllowed = true;
      } else if (!path.equals("/ServletAPI/admin/PersonalizeSettings/getDisplaySettings")
         && !path.equals("/api/json/idmappSsoConfigurations")
         && !path.equals("/api/json/idmappOauthConfigurations")) {
         if (path.equals("/ServletAPI/selfservice/editEnrollmentData") && request.getParameterMap().size() <= 2) {
            isAllowed = true;
         } else if (path.startsWith("/api/json/conditionalAccess/accessPolicies") && "GET".equals(request.getHeader("X-HTTP-Method-Override"))) {
            isAllowed = true;
         }
      } else {
         isAllowed = true;
      }

      return isAllowed;
   }

   public JSONObject getAPIsVsLicenseEditionMap() {
      JSONObject apiVsLicEditionMapping = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("APIsVsLicenseScopes", (Criteria)null);
         Iterator iterator = dataObject.getRows("APIsVsLicenseScopes");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            apiVsLicEditionMapping.put(String.valueOf(row.get("API_ID")), row.get("LICENSE_SCOPES"));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return apiVsLicEditionMapping;
   }

   public JSONObject getAPIsMapping() {
      JSONObject apiMapping = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("ADSProductAPIs", (Criteria)null);
         Iterator iterator = dataObject.getRows("ADSProductAPIs");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            apiMapping.put((String)row.get("API_URL"), row.get("API_ID"));
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return apiMapping;
   }

   public boolean isAllowedForInstalledLicenseEdition(String urlPath, JSONObject apiMapping, JSONObject apiVsLicEditionMapping) {
      boolean isAllowed = true;

      try {
         String apiId = apiMapping.optString(urlPath, null);
         if (apiId != null) {
            long licenseEdition = apiVsLicEditionMapping.optLong(apiId, 7L);
            boolean isEnterpriseLicensed = LicenseUtil.isEAEnabled();
            if (LicenseUtil.isFreeToolModule() && (licenseEdition & 1L) != 1L) {
               isAllowed = false;
            } else if (!isEnterpriseLicensed && licenseEdition == 15L) {
               isAllowed = false;
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return isAllowed;
   }

   public boolean isJSONAPIRestricted(String path, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String[] disAllowed_URLS = new String[]{"/api/json/idmappConfigurations/{id}", "/api/json/idmappAccountLinkings/{id}"};
      String[] disAllowed_URLS_With_Data = new String[]{"/api/json/idmappConfigurations", "/api/json/{id}"};
      List<String> disAllowedWithDataList = Arrays.asList(disAllowed_URLS_With_Data);
      if (com.manageengine.ads.fw.util.CommonUtil.isDemo()) {
         boolean isRestricted = false;

         for (String url : disAllowed_URLS) {
            if (path.startsWith(url)) {
               isRestricted = true;
            }
         }

         if (disAllowedWithDataList.contains(path) && JSONAPIUtil.getRequest((SecurityRequestWrapper)request).has("data")) {
            isRestricted = true;
         }

         if (isRestricted) {
            response.setStatus(403);
            JSONObject resp = new JSONObject();
            JSONArray errorsArray = new JSONArray();
            errorsArray.put(JSONAPIUtil.getBaseErrorObject("idm.common.exception.demo_mode_failure"));
            resp.put("errors", errorsArray);
            JSONAPIUtil.setResponseJSON(response, resp);
            throw new ADSSPException("Demo mode write access", "DEMO_RESTRICTION");
         }
      }

      return false;
   }

   public boolean isAuthorizedMobURL(HttpServletRequest request) {
      try {
         ServletContext applicationContext = request.getSession().getServletContext();
         String applicationContextContextPath = applicationContext.getContextPath();
         String requestURI = request.getRequestURI().substring(applicationContextContextPath.length());

         for (int i = 0; i < this.whitelistedMobURLs.length; i++) {
            if (this.whitelistedMobURLs[i].equals(requestURI)) {
               return true;
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isAuthorizedMobURL method : " + var6.getMessage());
      }

      return false;
   }
}
