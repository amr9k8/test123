package com.manageengine.adssp.client.header;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.sso.cookie.SSOutHandler;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.adssp.client.support.SupportServlet;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.admin.SDPCloudHandler;
import com.manageengine.adssp.server.api.idmf.IDMApplicationsDataProviderImpl;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.Handler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.PERMISSION;
import com.manageengine.adssp.server.common.LHSMenuHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.export.ExportPasswordProvider;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.sms.SMSHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TabCustomization;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class HeaderElements {
   private static volatile HeaderElements instance = null;
   private static Logger logger = Logger.getLogger(HeaderElements.class.getName());

   public static HeaderElements getInstance() {
      if (instance == null) {
         synchronized (HeaderElements.class) {
            if (instance == null) {
               instance = new HeaderElements();
            }
         }
      }

      return instance;
   }

   private HeaderElements() {
   }

   public void getHeaderElements(HttpServletRequest request, HttpServletResponse response) {
      JSONObject returnObj = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (loginId != null && request.getUserPrincipal() != null) {
            ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
            Long policyId = null;
            if (ADSSPRoleHandler.isTechnician(adsspRoles)) {
               boolean isRegistered = ADSSPPersUtil.getSyMParameter("FREE_TOOL_REG_MAIL") != null;
               boolean isFullVerEnabled = LicenseUtil.isALLFeaturesEnabled();
               returnObj.put("IS_REGISTERED", isRegistered);
               returnObj.put("IS_FULL_VER_ENABLED", isFullVerEnabled);
               returnObj.put("IS_RATED", SupportServlet.isRated());
               returnObj.put("IS_MAIL_CONFIGURED", MailHandler.isMailConfigured());
               returnObj.put("IS_SMS_CONFIGURED", SMSHandler.isSMSConfigured());
               returnObj.put("LICENSE_DETAILS", LicenseUtil.getLicenseDetails(request));
               if (adsspRoles.contains("Super Admin") && !LicenseUtil.isFreeToolModule()) {
                  String forceAdminPopup = ADSSPPersUtil.getSyMParameter("FORCE_ADMIN_POPUP");
                  if (forceAdminPopup != null && !"false".equalsIgnoreCase(forceAdminPopup)) {
                     returnObj.put("FORCE_ADMIN_POPUP", forceAdminPopup);
                  }
               }

               Credential cred = AuthUtil.getUserCredential();
               String domainName = cred.getDomainName();
               if (!domainName.equalsIgnoreCase("ADSelfService Plus Authentication") && !adsspRoles.contains("Super Admin") && adsspRoles.contains("Operator")) {
                  policyId = (Long)session.getAttribute("POLICY_ID");
               }

               returnObj.put("IS_REPORT_PASSWORD_PROTECTED", ExportPasswordProvider.isPasswordSet(TechnicianUtil.getDefaultAdminLoginId()));
            } else {
               policyId = (Long)session.getAttribute("POLICY_ID");
            }

            if (policyId != null) {
               returnObj.put("HIDE_PERSONALIZE", AdvancedPolicyHandler.isHidePersonalizationEnabledForPolicy(policyId));
            }

            returnObj.put("PERSONALIZE_DATA", PersonalizeHandler.getPersonalizeSettings(loginId));
            if (session.getAttribute("photoAttrib") == null) {
               session.setAttribute("photoAttrib", "thumbnailPhoto");
            }

            if (policyId == null) {
               policyId = (Long)session.getAttribute("POLICY_ID");
            }

            String isAutoLaunchEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "ENABLE_SSO_AUTO_LAUNCH", "SSPPolicyGeneral");
            if (isAutoLaunchEnabled.equals("1")) {
               Boolean isTFASkippedUser = Boolean.valueOf(String.valueOf(session.getAttribute("IS_TFA_SKIPPED_USER")));
               Boolean isHTAForceEnroll = Boolean.parseBoolean((String)request.getSession().getAttribute("isForceEnrollment"));
               Long moduleId = MFAAdvancedConfigHandler.getModuleId("ENROLLMENT");
               Long bitValue = MFAAdvancedConfigHandler.getModuleBitValue(moduleId, policyId);
               boolean forceEnrollEnabled = false;
               if ((bitValue & 1L) == 1L) {
                  forceEnrollEnabled = true;
               }

               boolean ssoAutoLaunchPaused = session.getAttribute("HOLD_SSO_AUTO_LAUNCH") != null
                  ? (Boolean)session.getAttribute("HOLD_SSO_AUTO_LAUNCH")
                  : false;
               if (isTFASkippedUser || forceEnrollEnabled) {
                  JSONObject mfaReqObject = new JSONObject();
                  MFAUtil.parseRequestForMFA(request, mfaReqObject);
                  EnrollmentToken enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, mfaReqObject);
                  if (enrollmentToken != null && !enrollmentToken.isEnrolled()) {
                     session.setAttribute("HOLD_SSO_AUTO_LAUNCH", true);
                     ssoAutoLaunchPaused = true;
                  } else {
                     session.removeAttribute("HOLD_SSO_AUTO_LAUNCH");
                     ssoAutoLaunchPaused = false;
                  }
               }

               if (!isHTAForceEnroll && !isTFASkippedUser && (forceEnrollEnabled || !ssoAutoLaunchPaused)) {
                  IDMApplicationsInterface applicationsInterface = new IDMApplicationsDataProviderImpl();
                  boolean isSSOConfiguredForEntity = applicationsInterface.isSSOConfiguredForEntity(loginId);
                  if (isSSOConfiguredForEntity) {
                     String autoLaunchPath = AdvancedPolicyHandler.getRequiredPCValue(policyId, "SSO_AUTO_LAUNCH_ORIGIN", "SSPPolicyGeneral");
                     boolean ssoAutoLaunchCompleted = session.getAttribute("SSO_APP_AUTO_LAUNCH_STATUS") != null
                        ? (Boolean)session.getAttribute("SSO_APP_AUTO_LAUNCH_STATUS")
                        : false;
                     if (isAutoLaunchEnabled.equals("1") && !ssoAutoLaunchCompleted) {
                        returnObj.put("SSO_AUTO_LAUNCH_ORIGIN", autoLaunchPath);
                     }
                  }
               }
            }

            String profilePhotoPath = CommonUtil.getProfilePhotoPath(request);
            if (!StringUtil.isEmpty(profilePhotoPath)) {
               returnObj.put("PHOTO_PATH", profilePhotoPath);
            }
         } else {
            Long policyIdx = null;
            Boolean hidePersonalize = false;
            if (loginId == null) {
               String loginName = (String)session.getAttribute("LOGIN_NAME");
               String domainName = (String)session.getAttribute("DOMAIN_NAME");
               if (loginName != null && domainName != null) {
                  loginId = UserUtil.getLoginId(loginName, domainName);
                  policyIdx = (Long)session.getAttribute("POLICY_ID");
               }
            }

            if (loginId == null) {
               EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
               if (enrollmentToken != null) {
                  loginId = enrollmentToken.getLoginId();
                  policyIdx = enrollmentToken.getPolicyId();
               }
            }

            if (policyIdx != null) {
               hidePersonalize = new Long(AdvancedPolicyHandler.getRequiredPCValue(policyIdx, "HIDE_PERSONALIZE", "SSPPolicyGeneral")).equals(1L);
            }

            JSONObject personalizeSettings = new JSONObject();
            JSONObject rebrandingSettings = PersonalizeHandler.getThemeProps(!hidePersonalize && loginId != null ? loginId : 1L);
            personalizeSettings.put("FLAT_UI_THEME", rebrandingSettings.optString("FLAT_UI_THEME"));
            personalizeSettings.put("THEME_COLOR", rebrandingSettings.optString("THEME_COLOR"));
            personalizeSettings.put("FLAT_UI_CSS", rebrandingSettings.optString("FLAT_UI_CSS"));
            JSONObject logoProps = ADSSPPersUtil.getLogoProps();
            personalizeSettings.put("LOGO_PATH", logoProps.optString("LOGO_PATH"));
            personalizeSettings.put("LOGO_WIDTH", logoProps.optString("LOGO_WIDTH"));
            personalizeSettings.put("LOGO_HEIGHT", logoProps.optString("LOGO_HEIGHT"));
            personalizeSettings.put("TITLE", logoProps.optString("TITLE"));
            personalizeSettings.put("FAVICON_PATH", logoProps.optString("FAVICON_PATH"));
            returnObj.put("PERSONALIZE_DATA", personalizeSettings);
         }

         DirectorySearchHandler dirSearchInstance = DirectorySearchHandler.getInstance();
         Long searchProfileId = dirSearchInstance.getPolicySearchProfileId((Long)session.getAttribute("POLICY_ID"));
         if (searchProfileId == null && ADSSPRoleHandler.isADSSPUser(loginId)) {
            searchProfileId = 1L;
         } else if (loginId == null && dirSearchInstance.isAnanomousESearchEnabled(1L)) {
            searchProfileId = 1L;
         }

         Boolean isUserLicensed = loginId == null || LicenseUtil.isUserLicensedForSSPR(loginId);
         Boolean isDirectorySearchEnabled = searchProfileId != null ? dirSearchInstance.isSearchProfileEnabled(searchProfileId) && isUserLicensed : false;
         returnObj.put("DIRECTORY_SEARCH_ENABLED", isDirectorySearchEnabled);
         if (isDirectorySearchEnabled) {
            returnObj.put("SEARCH_BOX_PROPS", dirSearchInstance.getSearchBoxPropsForEnabled());
         }

         returnObj.put("IS_ORG_CHART_ENABLED", dirSearchInstance.isOrgChartEnabled(searchProfileId) && isUserLicensed);
         returnObj.put("SHOW_DS_IN_LOGIN_PAGE", isDirectorySearchEnabled && dirSearchInstance.getReqValues("SHOW_ON_LOGIN_PAGE", searchProfileId).equals("1"));
         returnObj.put("HIDE_HELP", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("HIDE_DU_HELP")));
         returnObj.put(
            "HIDE_MOBILE_ACCESS",
            Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("HIDE_MACCESS_BUTTON"))
               || request.getUserPrincipal() == null && ADSSPRoleHandler.isADSSPUser(loginId)
         );
         returnObj.put("IS_FREETOOL", LicenseUtil.isFreeToolModule());
         returnObj.put("IS_BACK_TO_FREETOOL_ENABLED", LicenseManager.getInstance().isFreeTool());
         returnObj.put("IS_RTL", UserUtil.isRTLEnabled(request));
         returnObj.put("IS_DEMO", com.manageengine.ads.fw.util.CommonUtil.isDemo());
         returnObj.put("IS_SSOUT_ENABLED", SSOutHandler.isSSOutEnabled());
         returnObj.put(
            "IS_MFA_BACKUP_CODES_ENABLED",
            "1".equals(AdvancedPolicyHandler.getRequiredPCValue((Long)session.getAttribute("POLICY_ID"), "BACKUP_VERIFICATION_CODE_ENABLED", "SSPSecurity"))
         );
         returnObj.put("BUILD_NUMBER", com.manageengine.ads.fw.util.CommonUtil.getBuildNumber());
         returnObj.put("PRODUCT_VERSION", com.manageengine.ads.fw.util.CommonUtil.getProductVerion());
         returnObj.put("IS_SSL_ENABLED", SSLHandler.isSSLEnabled());
         returnObj.put("IS_HTTPS_ENABLED_IN_ACCESS_URL", AccessURLHandler.isHttpsEnabled());
         returnObj.put(
            "IS_EMFA_USER_UNITS_ENABLED",
            LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0
               || Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("IS_EMFA_USER_UNITS_ENABLED"))
         );
         Boolean isEnrollHTA = session.getAttribute("isForceEnrollment") != null
            ? Boolean.valueOf(session.getAttribute("isForceEnrollment").toString())
            : false;
         returnObj.put("IS_HTA_SSP_IFRAME", isEnrollHTA);
         returnObj.put("BLOCKED_USER_REPORT_MENU_ID", LHSMenuHandler.getReportMenuID(112));
         returnObj.put("ENROLLED_USERS_REPORT_MENU_ID", LHSMenuHandler.getReportMenuID(104));
         returnObj.put("LICENSED_USERS_REPORT_MENU_ID", LHSMenuHandler.getReportMenuID(107));
         String migrationStatus = ADSSPPersUtil.getSyMParameter("MIGRATE_IDVF_STATE");
         returnObj.put("REDIRECT_TO_MFA_FAILURE_REPORT", StringUtil.isEmpty(migrationStatus));
         Boolean isClientEncryptionEnabled = ClientEncryptionHandler.isEnabled(true);
         returnObj.put("PII_CLIENT_ENCRYPTION_ENABLED", isClientEncryptionEnabled);
         if (isClientEncryptionEnabled) {
            returnObj.put("PII_CLIENT_ENCRYPTION_PUBLIC_KEY", ClientEncryptionHandler.getPublicKey());
            returnObj.put("PII_CLIENT_ENCRYPTION_AES_KEY", ClientEncryptionHandler.getAESSecretKey());
         }

         Properties productDetails = LicenseUtil.getProductDetails();
         returnObj.put("IS_OEM_REBRANDING_ENABLED", productDetails.getProperty("product.rebranding_enabled", "false"));
         returnObj.put("OEM_REBRANDING_PRODUCT_NAME", productDetails.getProperty("product.rebranding_name", ""));
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var19) {
         logger.log(Level.SEVERE, ":: Exception in the getHeaderElements:: " + var19.getMessage(), (Throwable)var19);
      }
   }

   public void getIntegratedProductDetails(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         HttpSession session = request.getSession(false);
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (loginId != null && request.getUserPrincipal() != null) {
            ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
            if (ADSSPRoleHandler.isTechnician(adsspRoles)) {
               boolean isAnyProductIntegrated = false;
               JSONArray integratedProductsArray = JSONUtil.sortJSONArray(JumpToHandler.getProductSettingsWOP(request));

               for (int i = 0; i < integratedProductsArray.length(); i++) {
                  JSONObject productData = integratedProductsArray.getJSONObject(i);
                  boolean isIntegrated = productData.optBoolean("IS_INTEGRATED");
                  if (isIntegrated && !isAnyProductIntegrated) {
                     isAnyProductIntegrated = true;
                  }

                  if (isAnyProductIntegrated && productData.has("IS_INTEGRATED")) {
                     try {
                        JumpToHandler.testConnection(productData, false);
                        integratedProductsArray.getJSONObject(i).put("SERVER_STATUS", "up");
                     } catch (Exception var15) {
                        integratedProductsArray.getJSONObject(i).put("SERVER_STATUS", "down");
                     }
                  }

                  boolean isEnabled = productData.optBoolean("IS_ENABLED");
                  boolean isPrimaryProduct = productData.optBoolean("IS_PRIMARY_PRODUCT");
                  boolean showProduct = isEnabled && (isPrimaryProduct || isIntegrated);
                  integratedProductsArray.getJSONObject(i).put("SHOW_PRODUCT", showProduct);
               }

               responseObject.put("INTEGRATED_PRODUCTS", integratedProductsArray);
            }
         }

         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var16) {
         logger.log(Level.SEVERE, ":: Exception in the getIntegratedProductDetails:: " + var16.getMessage(), (Throwable)var16);
      }
   }

   public void getDSHeaderElements(HttpServletRequest request, HttpServletResponse response) {
      JSONObject returnObj = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         DirectorySearchHandler dirSearchInstance = DirectorySearchHandler.getInstance();
         Long searchProfileId = dirSearchInstance.getPolicySearchProfileId((Long)session.getAttribute("POLICY_ID"));
         if (searchProfileId == null && ADSSPRoleHandler.isADSSPUser(loginId)) {
            searchProfileId = 1L;
         }

         if (loginId == null && dirSearchInstance.isAnanomousESearchEnabled(1L)) {
            searchProfileId = 1L;
         }

         Boolean isDirectorySearchEnabled = searchProfileId == null
            ? false
            : dirSearchInstance.isSearchProfileEnabled(searchProfileId) && (loginId == null || LicenseUtil.isUserLicensedForSSPR(loginId));
         returnObj.put("DIRECTORY_SEARCH_ENABLED", isDirectorySearchEnabled);
         if (isDirectorySearchEnabled) {
            returnObj.put("SEARCH_BOX_PROPS", dirSearchInstance.getSearchBoxPropsForEnabled());
         }

         returnObj.put("IS_ORG_CHART_ENABLED", isDirectorySearchEnabled && dirSearchInstance.isOrgChartEnabled(searchProfileId));
         returnObj.put("SHOW_DS_IN_LOGIN_PAGE", isDirectorySearchEnabled && dirSearchInstance.getReqValues("SHOW_ON_LOGIN_PAGE", searchProfileId).equals("1"));
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var9) {
         logger.log(Level.SEVERE, ":: Exception in the getDSHeaderElements:: " + var9.getMessage(), (Throwable)var9);
      }
   }

   public void getMainTabs(HttpServletRequest request, HttpServletResponse response) {
      JSONObject returnObj = new JSONObject();
      JSONObject requestObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         HttpSession session = request.getSession();
         ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         JSONArray availableTabs;
         if (adsspRoles.contains("SelfService Portal") && adsspRoles.size() == 1) {
            Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
            availableTabs = (JSONArray)aaaDetails.get("AVAILABLE_SS_TABS");
            request.getSession().setAttribute("IS_DOMAIN_USER", true);
            this.addOrRemoveApplicationsTab(availableTabs, policyId, loginId, request);
         } else {
            Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
            availableTabs = (JSONArray)aaaDetails.get("AVAILABLE_TABS");
            returnObj.put("IS_DOMAIN_USER_TECNICIAN", false);
            String domainName = (String)session.getAttribute("DOMAIN_NAME");
            if (ADSSPRoleHandler.isDomainUserTechnician(loginId, domainName, adsspRoles)) {
               if (!LicenseUtil.isFreeToolModule()) {
                  JSONArray selfServiceTabs = (JSONArray)aaaDetails.get("AVAILABLE_SS_TABS");
                  this.addOrRemoveApplicationsTab(selfServiceTabs, policyId, loginId, request);
                  returnObj.put("SELFSERVICE_TABS", selfServiceTabs);
               }

               returnObj.put("IS_DOMAIN_USER_TECNICIAN", true);
            }
         }

         if (ADSSPRoleHandler.isOperator(adsspRoles) || ADSSPRoleHandler.isSuperAdmin(adsspRoles)) {
            LHSMenuHandler.setLHSMenusInSession(request);
         }

         returnObj.put("MAIN_TABS", availableTabs);
         returnObj.put("IS_ADMIN_USER", loginId == 1L);
         returnObj.put("IS_SUPER_ADMIN", adsspRoles.contains("Super Admin"));
         returnObj.put("IS_OPERATOR", adsspRoles.contains("Operator"));
         returnObj.put("IS_FREETOOL", LicenseUtil.isFreeToolModule());
         returnObj.put("CONTEXT", request.getContextPath() != null ? request.getContextPath() : "");
         returnObj.put("IS_CLUSTERING_ENABLED", ClusterUtil.isClusteringEnabled());
         returnObj.put("IS_CLUSTER_FILE_UPDATE_ALLOWED", ClusterUtil.isFileUpdateAllowed());
         returnObj.put("IS_REQ_FROM_CLUSTER", ClusterUtil.isRequestFromLoadBalancer(request));
         returnObj.put("IS_CLUSTER_PRIMARY", ClusterUtil.isClusteringEnabled() && ClusterUtil.isPrimaryNode());
         returnObj.put("ALLOW_OAUTH_RESP_TYPE_SETTINGS", ADSSPPersUtil.getSymParamInBool("ALLOW_OAUTH_RESP_TYPE_SETTINGS"));
         JSONObject delegatedAction = new JSONObject();
         delegatedAction.put("IS_GINA", ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.LOGIN_AGENT_CUSTOMIZE_MANAGE_ACTION));
         delegatedAction.put("IS_CCU", ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.CACHED_CREDENTIAL_ACTION));
         delegatedAction.put("IS_LICENSE_MGMT", ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.LICENCE_MANAGEMENT_MENU));
         returnObj.put("ALLOWED_ACTIONS", delegatedAction);
         if (ClusterUtil.isClusteringEnabled()) {
            JSONObject details = com.manageengine.ads.fw.util.CommonUtil.getServerDetails();
            returnObj.put("NODE_HOST", details.optString("HOST_NAME").toLowerCase());
            returnObj.put("NODE_PROTOCOL", details.optString("PROTOCOL").toLowerCase());
            returnObj.put("NODE_PORT", details.optString("PORT").toLowerCase());
            returnObj.put("CLUSTER_PRIMARY_URL", ClusterUtil.getPrimaryUrl() + request.getContextPath());
         }

         returnObj.put("IS_ADSSP_USER", ADSSPRoleHandler.isADSSPUser(loginId));
         MFAUtil.parseRequestForMFA(request, requestObject);
         EnrollmentToken enrollmentToken = policyId != null ? EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, requestObject) : null;
         if (enrollmentToken != null && EnrollmentHandler.isEnrollmentEnabled(enrollmentToken.getPolicyId(), enrollmentToken.getLoginId())) {
            returnObj.put("IS_ENROLLED", enrollmentToken.isEnrolled());
            returnObj.put("IS_PARTIALLY_ENROLLED", enrollmentToken.isPartiallyEnrolled());
            returnObj.put("IS_ENROLLMENT_ENABLED", true);
            returnObj.put("IS_SYSTEM_MFA", MFAUtil.hasSystemMFASession(session));
            returnObj.put(
               "IS_TFA_SKIPPED_USER",
               request.getSession().getAttribute("IS_TFA_SKIPPED_USER") != null ? request.getSession().getAttribute("IS_TFA_SKIPPED_USER") : false
            );
            JSONObject enrollmentConfig = MFAAdvancedConfigHandler.getModuleFlagValues((Long)request.getSession().getAttribute("POLICY_ID"), "ENROLLMENT");
            returnObj.put("FORCE_ENROLLMENT", enrollmentConfig.optString("FORCE_ENROLLMENT").equalsIgnoreCase("1"));
            if (Boolean.valueOf(String.valueOf(session.getAttribute("HIDE_ENROLLMENT_TAB"))) && enrollmentToken.isEnrolled()) {
               Handler.addOrRemovePermission((Hashtable)session.getAttribute("ADMP_AAA_DETAILS"), PERMISSION.ENROLLMENT, false);
               ADSSPRoleHandler.removeFromAvailableTabs(TabCustomization.ENROLLMENT_TAB_ID, availableTabs);
            }
         } else {
            returnObj.put("IS_ENROLLMENT_ENABLED", false);
         }

         if (returnObj.optBoolean("IS_TFA_SKIPPED_USER")) {
            returnObj.put("FORCE_ENROLLMENT", true);
         }

         request.getSession().setAttribute("FORCE_ENROLLMENT", returnObj.optBoolean("FORCE_ENROLLMENT"));
         if (request.getSession().getAttribute("FORCE_UPDATE") != null) {
            returnObj.put("FORCE_UPDATE", ((String)request.getSession().getAttribute("FORCE_UPDATE")).equalsIgnoreCase("true"));
         }

         String sdpProductName = "ManageEngine ServiceDesk Plus";
         boolean isSDPIntegrated = com.manageengine.ads.fw.util.CommonUtil.isProductIntegrated(sdpProductName);
         returnObj.put("IS_SDP_INTEGRATED", isSDPIntegrated);
         if (isSDPIntegrated) {
            JSONObject productSettings = JumpToHandler.getProductSettings(sdpProductName);
            String key = (String)productSettings.keys().next();
            String url = productSettings.optJSONObject(key).optString("URL");
            returnObj.put("SDP_URL", url);
         }

         boolean isSPDCloudIntegrated = SDPCloudHandler.isSDPCloudIntegrated();
         returnObj.put("IS_SDP_CLOUD_INTEGRATED", isSPDCloudIntegrated);
         if (isSPDCloudIntegrated) {
            Long productId = com.manageengine.ads.fw.util.CommonUtil.getProductId("ManageEngine ServiceDesk Plus Cloud");
            String dataCenter = com.manageengine.ads.fw.util.CommonUtil.getProductParamValue(productId, "DATA_CENTER");
            String sdpCloudURL = new JSONObject(
                  com.manageengine.ads.fw.util.CommonUtil.getProductParamValue(
                     com.manageengine.ads.fw.util.CommonUtil.getProductId(), "SDPONDEMAND_DOMAIN_API_URLS"
                  )
               )
               .optString(dataCenter);
            returnObj.put("SDP_CLOUD_URL", sdpCloudURL);
         }

         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, returnObj.toString());
      } catch (Exception var18) {
         logger.log(Level.SEVERE, ":: Exception in the getMainTabs:: " + var18.getMessage(), (Throwable)var18);
      }
   }

   public void getLHSMenus(HttpServletRequest request, HttpServletResponse response) {
      try {
         String tabName = request.getParameter("TAB_NAME");
         JSONObject lhsMenus = LHSMenuHandler.getLHSMenus(request, response, tabName);
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, lhsMenus.toString());
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "::Exception in getLHSMenus::" + var5.getMessage(), (Throwable)var5);
      }
   }

   public void getChildActions(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject responseObj = new JSONObject();
         String actionName = request.getParameter("ACTION_NAME");
         List childActions = TechnicianHandler.getChildActionNames(request, actionName);
         responseObj.putOpt("CHILD_ACTIONS", childActions);
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "::Exception in getChildActions::", (Throwable)var6);
      }
   }

   public void addOrRemoveApplicationsTab(JSONArray availableTabs, Long policyId, Long loginId, HttpServletRequest request) {
      try {
         HttpSession session = request.getSession();
         boolean isApplicationTabPresent = false;

         for (int index = 0; index < availableTabs.length(); index++) {
            JSONObject tab = availableTabs.getJSONObject(index);
            if (TabCustomization.LINK_ACCOUNT_TAB_ID.equals(tab.optLong("SELF_SERVICE_TAB_ID"))) {
               isApplicationTabPresent = true;
               break;
            }
         }

         JSONArray configuredAppUserAccounts = LicenseComponentUtil.getLicensedAppList(loginId, ADSSPUserHandler.getLogonUserDetails(loginId));
         boolean hideApplicationTab = !AdvancedPolicyHandler.getRequiredPCValue(policyId, "HIDE_APPLICATION_TAB", "SSPPolicyGeneral").equals("0");
         if (hideApplicationTab) {
            for (int indexx = 0; indexx < configuredAppUserAccounts.length(); indexx++) {
               JSONObject appAccount = configuredAppUserAccounts.getJSONObject(indexx);
               String iamModule = appAccount.optString("MODULES", null).toUpperCase();
               if (iamModule.contains("SSO")
                  || iamModule.contains("BOOKMARK")
                  || iamModule.contains("PASSWORD_SYNC") && !appAccount.getBoolean("IS_AUTO_LINKING_ENABLED")) {
                  hideApplicationTab = false;
                  break;
               }
            }
         }

         if ((hideApplicationTab || configuredAppUserAccounts.length() == 0) && isApplicationTabPresent) {
            Handler.addOrRemovePermission((Hashtable)session.getAttribute("ADMP_AAA_DETAILS"), PERMISSION.IAM_DOMAIN_USER_ACCESS, false);
            ADSSPRoleHandler.removeFromAvailableTabs(TabCustomization.LINK_ACCOUNT_TAB_ID, availableTabs);
         }

         if (configuredAppUserAccounts.length() > 0 && !isApplicationTabPresent && !hideApplicationTab) {
            Handler.addOrRemovePermission((Hashtable)session.getAttribute("ADMP_AAA_DETAILS"), PERMISSION.IAM_DOMAIN_USER_ACCESS, true);
            ADSSPRoleHandler.addToAvailableTabs(policyId, TabCustomization.LINK_ACCOUNT_TAB_ID, availableTabs);
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in addOrRemoveApplicationsTab " + var12.getMessage(), (Throwable)var12);
      }
   }
}
