package com.manageengine.adssp.client.selfservice;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.common.webclient.LoginUtil;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.oauth.AuthRequestIBuilder;
import com.manageengine.ads.fw.oauth.OAuthState;
import com.manageengine.ads.fw.oauth.token.Token;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_FEATURES;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.selfservice.provision.UserProvisioningHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.client.IDMAppsAPI;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppConfigurationHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.NonADHandler;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.office365.Office365Handler;
import java.io.PrintWriter;
import java.io.UnsupportedEncodingException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class IAMApplicationsServlet {
   private static Logger logger = Logger.getLogger(IAMApplicationsServlet.class.getName());
   private static volatile IAMApplicationsServlet instance = null;
   private static final String OAUTH_LINK_ACCOUNT_REDIRECT_API = "/LinkAccountCallback";
   private static final String OAUTH_LINK_ACCOUNT_REQUEST_API = "/ServletAPI/selfService/IAMApps/linkAccountUsingOauth";
   private Office365Handler office365Handler = new Office365Handler();

   public static IAMApplicationsServlet getInstance() {
      if (instance == null) {
         synchronized (IAMApplicationsServlet.class) {
            if (instance == null) {
               instance = new IAMApplicationsServlet();
            }
         }
      }

      return instance;
   }

   public boolean doPreValidations(HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      if (!LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_SSO_APPLICATION)) {
         response.sendError(403);
      } else {
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         JSONObject permit = PolicyHandler.getUserPermissionsfromPId(policyId, loginId);
         if (permit != null) {
            policyId = (Long)permit.get("POLICY_ID");
            Boolean iamAccounts = (Boolean)permit.get("MAPPED_APP_ACCOUNTS");
            if (iamAccounts && policyId != null) {
               String appId = request.getParameter("APP_ID");
               String appConfigId = request.getParameter("APP_CONFIG_ID");
               if (appId == null && appConfigId == null) {
                  return true;
               }

               JSONArray mappedAppList = LicenseComponentUtil.getLicensedAppList(loginId, ADSSPUserHandler.getLogonUserDetails(loginId));

               for (int i = 0; i < mappedAppList.length(); i++) {
                  JSONObject mappedAppObj = mappedAppList.getJSONObject(i);
                  String app_id = mappedAppObj.optString("APP_ID", null);
                  String app_config_id = mappedAppObj.optString("APP_CONFIG_ID", null);
                  if (appId != null && app_id.equals(appId) && app_config_id.equals(appConfigId)) {
                     return true;
                  }

                  if (app_config_id.equals(appConfigId)) {
                     return true;
                  }
               }

               response.sendError(404);
               return false;
            }

            response.sendError(404);
            return false;
         }

         response.sendError(404);
      }

      return false;
   }

   public void getIAMApps(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (this.doPreValidations(request, response)) {
         JSONObject responseObj = new JSONObject();

         try {
            HttpSession session = request.getSession();
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            JSONObject permit = LoginUtil.getUserPermissions(loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"));
            Long policyId = (Long)permit.get("POLICY_ID");
            JSONArray mappedAppList = LicenseComponentUtil.getLicensedAppList(loginId, ADSSPUserHandler.getLogonUserDetails(loginId));
            boolean ssoAutoLaunchCompleted = session.getAttribute("SSO_APP_AUTO_LAUNCH_STATUS") != null
               ? (Boolean)session.getAttribute("SSO_APP_AUTO_LAUNCH_STATUS")
               : false;
            boolean ssoAutoLaunchPaused = session.getAttribute("HOLD_SSO_AUTO_LAUNCH") != null ? (Boolean)session.getAttribute("HOLD_SSO_AUTO_LAUNCH") : false;
            if (ssoAutoLaunchPaused) {
               EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
               if (enrollmentToken != null && enrollmentToken.isEnrolled()) {
                  session.removeAttribute("HOLD_SSO_AUTO_LAUNCH");
                  ssoAutoLaunchPaused = false;
               }
            }

            if (!ssoAutoLaunchCompleted && !ssoAutoLaunchPaused) {
               String isAutoLaunchEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "ENABLE_SSO_AUTO_LAUNCH", "SSPPolicyGeneral");
               responseObj.put("IS_AUTO_LAUNCH_ENABLED", isAutoLaunchEnabled.equals("1"));
               if (responseObj.optBoolean("IS_AUTO_LAUNCH_ENABLED")) {
                  UserProvisioningHandler.handleBulkUserProvisioning(request, mappedAppList, loginId, policyId);
                  session.setAttribute("SSO_APP_AUTO_LAUNCH_STATUS", true);
                  session.removeAttribute("HOLD_SSO_AUTO_LAUNCH");
               }
            }

            responseObj.put("MAPPED_APP_LIST", mappedAppList);
         } catch (Exception var12) {
            logger.log(Level.SEVERE, "Error occured while fetching IAM App Details :: " + var12.getMessage());
         }

         CommonUtil.setResponseJSON(response, responseObj.toString());
      }
   }

   private String getUserDetails(String accessToken) throws Exception {
      String apiUrl = "https://graph.microsoft.com/v1.0/me";

      try {
         JSONObject response = new JSONObject(this.office365Handler.executeEndpoint(accessToken, apiUrl));
         return response.optString("userPrincipalName");
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Error while fetching user details :: " + var4.getMessage());
         throw var4;
      }
   }

   private static String parseCodeResponse(HttpServletRequest request) throws Exception {
      if (request.getParameter("code") != null) {
         return request.getParameter("code");
      } else if (request.getParameter("error") != null) {
         String error = request.getParameter("error");
         String description = request.getParameter("error_description");
         throw new Exception(error + "::" + description);
      } else {
         throw new Exception("Error occurred");
      }
   }

   public void linkAccountOAuthCallBack(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String state = request.getParameter("state");
      String status = "Failed";

      try {
         JSONObject azurePSStateCatch = com.manageengine.adssp.server.util.CommonUtil.getOAuthSessionState(state);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (azurePSStateCatch.isEmpty() || azurePSStateCatch.optLong("LOGIN_ID") != loginId) {
            throw new Exception("Unknown state or state expired");
         }

         String authorizationCode = parseCodeResponse(request);
         JSONObject credentialJson = this.getAppConfigParams(azurePSStateCatch.optLong("APP_CONFIG_ID"));
         credentialJson.put("additionalURLParams", new JSONObject().put("code", authorizationCode));
         credentialJson.put("grant_type", "authorization_code");
         credentialJson.put("scope", "User.Read");
         credentialJson.put("environment", "AzureCloud");
         String requestUrl = ProxyUtil.getRequestURL(request).toString();
         String protocol = request.getScheme();
         if (credentialJson.optString("AZURE_AUTHENTICATION_TYPE").equalsIgnoreCase("CLIENT_CREDENTIAL") && protocol.equalsIgnoreCase("https")) {
            credentialJson.put("redirectUri", requestUrl);
         }

         Token token = this.office365Handler.getAccessToken(credentialJson);
         String userPrincipalName = this.getUserDetails(token.getAccessToken());
         String requestUserName = azurePSStateCatch.optString("DATA");
         if (!StrUtil.isEmpty(userPrincipalName)) {
            if (requestUserName.equals(userPrincipalName)) {
               azurePSStateCatch.put("USER_NAME", requestUserName);
               IDMAPIFactory.getInstance();
               IDMAPIFactory.getIdmApplicationsImpl().linkAccount(azurePSStateCatch);
               logger.log(Level.INFO, "Account linked successfully");
               status = "Success";
            } else {
               logger.log(Level.INFO, "Mentioned username and login username are not same");
               status = "Mismatch";
            }
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Error while process the OAuth response :: ", (Throwable)var20);
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.updateOAuthSessionState(state, "STATUS", status);
         response.setContentType("text/html");
         String html = "<script>";
         html = html + "if(window.opener!=null)";
         html = html + "window.close();";
         html = html + "</script>";
         PrintWriter PW = null;
         PW = response.getWriter();
         PW.write(html);
         PW.close();
      }
   }

   private String getUserName(String userName, String domain) {
      if (!StrUtil.isValidEmailID(userName)) {
         userName = userName + "@" + domain;
      }

      return userName;
   }

   public void linkAccountUsingOauth(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObj = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      String hostName = request.getParameter("HOST_NAME");

      try {
         if (this.doPreValidations(request, response)) {
            String requestUrl = ProxyUtil.getRequestURL(request).toString();
            requestUrl = requestUrl.replace("/ServletAPI/selfService/IAMApps/linkAccountUsingOauth", "/LinkAccountCallback");
            String protocol = request.getScheme();
            String appConfigIdStr = request.getParameter("APP_CONFIG_ID");
            HttpSession session = request.getSession();
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            String userName = request.getParameter("USERNAME");
            userName = this.getUserName(userName, hostName);
            long appConfigId = Long.parseLong(appConfigIdStr);
            JSONObject host = new JSONObject();
            host.put("APP_CONFIG_ID", appConfigId);
            host.put("LOGIN_ID", loginId);
            host.put("DATA", userName);
            Long sessionExpiryTime = System.currentTimeMillis() + 300000L;
            String state = com.manageengine.adssp.server.util.CommonUtil.createOAuthSessionState(host, sessionExpiryTime);
            JSONObject appConfigParams = this.getAppConfigParams(appConfigId);
            String redirectUri = null;
            OAuthState oAuthState;
            if (appConfigParams.optString("AZURE_AUTHENTICATION_TYPE").equalsIgnoreCase("CLIENT_CREDENTIAL") && protocol.equalsIgnoreCase("https")) {
               oAuthState = new OAuthState(state);
               redirectUri = requestUrl;
            } else {
               oAuthState = new OAuthState(state, requestUrl);
            }

            responseObj.put("redirectUrl", this.getAzureLoginUrl(redirectUri, appConfigParams, oAuthState));
            responseObj.put("uuid", state);
            responseObj.put("sSTATUS", "Redirection url");
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Error in linkAccountUsingOauth :: ", (Throwable)var20);
         responseObj.put("eSTATUS", MessageFormat.format(rb.getString("adssp.nonad.pwdsync.link_account.account_not_linked"), hostName));
      }

      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   private JSONObject getAppConfigParams(Long appConfigId) {
      JSONObject appConfigParams = IDMAppHandler.getConfigProps(appConfigId);
      if (appConfigParams.optString("AZURE_AUTHENTICATION_TYPE").equalsIgnoreCase("PASS_AUTH")) {
         Criteria userPatternCriteria = new Criteria(new Column("ADSSPAzureApplications", "DISPLAY_NAME"), "AZURE_PS_ACCOUNT_GLOBAL", 0);
         Row row = DBUtil.getFirstRow("ADSSPAzureApplications", userPatternCriteria);
         appConfigParams.put("CLIENT_ID", row.get("CLIENT_ID"));
         appConfigParams.put("CLIENT_SECRET", row.get("CLIENT_SECRET"));
         appConfigParams.put("TENANT_ID", row.get("TENANT_ID"));
      }

      return this.office365Handler.getCredentials(appConfigParams);
   }

   private String getAzureLoginUrl(String redirectUri, JSONObject configJson, OAuthState state) throws UnsupportedEncodingException {
      String[] params = new String[]{configJson.optString("TENANT_ID")};
      BaseCredential oauth2Cred = CredentialHandler.getCustomCredential(configJson);
      AuthRequestIBuilder authRequest = new AuthRequestIBuilder("AzureCloud", oauth2Cred, params);
      authRequest.setState(state);
      if (!StrUtil.isEmpty(redirectUri)) {
         authRequest.setRedirectUri(redirectUri);
      }

      authRequest.setScope("User.Read");
      return authRequest.toString();
   }

   public void getOAuthAccountLinkStatus(HttpServletRequest request, HttpServletResponse response) {
      String uuid = request.getParameter("UUID");
      JSONObject azureCatchDeatils = com.manageengine.adssp.server.util.CommonUtil.getOAuthSessionState(uuid);
      String linkedStatus = azureCatchDeatils.optString("STATUS");
      String hostName = request.getParameter("HOST_NAME");
      JSONObject responseObj = new JSONObject();
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      if (linkedStatus.equalsIgnoreCase("Success")) {
         try {
            responseObj.put("MAPPED_APP_LIST", LicenseComponentUtil.getLicensedAppList(loginId, ADSSPUserHandler.getLogonUserDetails(loginId)));
            responseObj.put("sSTATUS", MessageFormat.format(rb.getString("adssp.domainuser.selfservice.linkaccounts.account_linking_success"), hostName));
         } catch (Exception var12) {
            responseObj.put("eSTATUS", MessageFormat.format(rb.getString("adssp.nonad.pwdsync.link_account.account_not_linked"), hostName));
            logger.log(Level.SEVERE, "Exception while linking the user :: ", var12.getMessage());
         }
      } else if (linkedStatus.equalsIgnoreCase("Mismatch")) {
         responseObj.put("eSTATUS", "adssp.nonad.pwdsync.link_account.account_not_same");
      } else {
         responseObj.put("eSTATUS", MessageFormat.format(rb.getString("adssp.nonad.pwdsync.link_account.account_not_linked"), hostName));
      }

      com.manageengine.adssp.server.util.CommonUtil.deleteOAuthSessionState(uuid);
      CommonUtil.setResponseJSON(response, responseObj.toString());
   }

   public void linkAccountUsingPass(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (this.doPreValidations(request, response)) {
         JSONObject responseObj = new JSONObject();

         try {
            if (request.getParameter("USERNAME") != null && request.getParameter("PASSWORD") != null) {
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
               HttpSession session = request.getSession();
               Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
               String hostName = request.getParameter("HOST_NAME");
               String appConfigIdStr = request.getParameter("APP_CONFIG_ID");
               long appConfigId = Long.parseLong(appConfigIdStr);
               String appId = request.getParameter("APP_ID");
               String userName = request.getParameter("USERNAME");
               String password = request.getParameter("PASSWORD");
               password = ClientEncryptionHandler.getPlainText(password);
               new JSONObject();
               JSONObject host = IDMAppConfigurationHandler.getAppConfigDetails(appConfigId);
               host.put("APP_CONFIG_ID", appConfigId);
               host.put("LOGIN_ID", loginId);
               host.put("ADMIN_USER_NAME", host.optString("USER_NAME"));
               host.put("ADMIN_PASSWORD", host.optString("PASSWORD"));
               host.put("USER_NAME", userName);
               host.put("PASSWORD", password);
               host.put("APP_ID", appId);
               if (NonADHandler.connectAccount(host)) {
                  try {
                     IDMAPIFactory.getInstance();
                     IDMAPIFactory.getIdmApplicationsImpl().linkAccount(host);
                     JSONObject permit = LoginUtil.getUserPermissions(
                        loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups")
                     );
                     Long policyId = (Long)permit.get("POLICY_ID");
                     responseObj.put("MAPPED_APP_LIST", LicenseComponentUtil.getLicensedAppList(loginId, ADSSPUserHandler.getLogonUserDetails(loginId)));
                     responseObj.put("sSTATUS", MessageFormat.format(rb.getString("adssp.nonad.pwdsync.link_account.account_linked"), hostName));
                  } catch (Exception var17) {
                     responseObj.put("eSTATUS", MessageFormat.format(rb.getString("adssp.nonad.pwdsync.link_account.account_not_linked"), hostName));
                  }
               }
            } else {
               responseObj.put("eSTATUS", "adssp.nonad.pwdsync.link_account.cannot_be_null");
            }
         } catch (Exception var18) {
            String eMsg = var18.getMessage();
            if (StringUtil.isValidJSON(eMsg)) {
               JSONObject errorMsg = new JSONObject(eMsg);
               eMsg = IDMAppsAPI.setIDMErrorMessage(errorMsg.optString("ERROR_CODE", null));
               responseObj.put("eSTATUS", eMsg);
            } else {
               responseObj.put("eSTATUS", eMsg);
            }

            var18.printStackTrace();
         }

         CommonUtil.setResponseJSON(response, responseObj.toString());
      }
   }

   public void linkAccountUsingOTP(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (this.doPreValidations(request, response)) {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         JSONObject responseObj = new JSONObject();
         String hostName = request.getParameter("HOST_NAME");

         try {
            if (request.getParameter("USERNAME") != null) {
               HttpSession session = request.getSession();
               Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
               String appConfigIdStr = request.getParameter("APP_CONFIG_ID");
               long appConfigId = Long.parseLong(appConfigIdStr);
               String appId = request.getParameter("APP_ID");
               String userName = request.getParameter("USERNAME");
               String verificationCode = request.getParameter("VERIFICATION_CODE");
               verificationCode = ClientEncryptionHandler.getPlainText(verificationCode);
               new JSONObject();
               JSONObject host = IDMAppConfigurationHandler.getAppConfigDetails(appConfigId);
               host.put("APP_CONFIG_ID", appConfigId);
               host.put("LOGIN_ID", loginId);
               host.put("USER_NAME", userName);
               host.put("APP_ID", appId);
               long var10000;
               if (request.getParameter("DIRECTORY_TYPE_ID") != null) {
                  var10000 = Long.parseLong(request.getParameter("DIRECTORY_TYPE_ID"));
               } else {
                  IDMAPIFactory.getInstance();
                  var10000 = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
               }

               Long dirTypeId = var10000;
               host.put("IS_AUTO_LINKING_ENABLED", (Boolean)IDMAttributeHandler.getAccMappingProperty(appConfigId, dirTypeId, "IS_AUTO_LINKING_ENABLED"));
               if (session.getAttribute("LINKED_ACC_VERIFY_NAME" + appConfigIdStr) == null) {
                  responseObj.put("eSTATUS", "adssp.domainuser.selfservice.linkaccounts.email_not_found");
               } else {
                  String status = verifyCode(request, Long.parseLong(verificationCode), hostName);
                  if (!status.equals("success")) {
                     responseObj.put("eSTATUS", status);
                  } else {
                     IDMAPIFactory.getInstance();
                     IDMAPIFactory.getIdmApplicationsImpl().linkAccount(host);
                     JSONObject permit = LoginUtil.getUserPermissions(
                        loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups")
                     );
                     Long policyId = (Long)permit.get("POLICY_ID");
                     responseObj.put("MAPPED_APP_LIST", LicenseComponentUtil.getLicensedAppList(loginId, ADSSPUserHandler.getLogonUserDetails(loginId)));
                     responseObj.put(
                        "sSTATUS", MessageFormat.format(rb.getString("adssp.domainuser.selfservice.linkaccounts.account_linking_success"), hostName)
                     );
                  }
               }
            } else {
               responseObj.put("eSTATUS", "adssp.nonad.pwdsync.link_account.cannot_be_null");
            }
         } catch (NumberFormatException var19) {
            responseObj.put("eSTATUS", "adssp.user.applications.link_account.otp_error");
            var19.printStackTrace();
         } catch (Exception var20) {
            responseObj.put("eSTATUS", MessageFormat.format(rb.getString("adssp.nonad.pwdsync.link_account.account_not_linked"), hostName));
            var20.printStackTrace();
         }

         CommonUtil.setResponseJSON(response, responseObj.toString());
      }
   }

   public void unlinkAccount(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (this.doPreValidations(request, response)) {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         JSONObject responseObj = new JSONObject();
         String hostName = request.getParameter("HOST_NAME");

         try {
            HttpSession session = request.getSession();
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            String appConfigIdStr = request.getParameter("APP_CONFIG_ID");
            long appConfigId = Long.parseLong(appConfigIdStr);
            IDMAPIFactory.getInstance();
            IDMAPIFactory.getIdmApplicationsImpl().unLinkAccount(loginId, appConfigId);
            JSONObject permit = LoginUtil.getUserPermissions(loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"));
            Long policyId = (Long)permit.get("POLICY_ID");
            session.setAttribute("LINKED_ACC_VERIFY_CODE" + appConfigIdStr, null);
            session.setAttribute("LINKED_ACC_VERIFY_NAME" + appConfigIdStr, null);
            responseObj.put("MAPPED_APP_LIST", LicenseComponentUtil.getLicensedAppList(loginId, ADSSPUserHandler.getLogonUserDetails(loginId)));
            responseObj.put("sSTATUS", MessageFormat.format(rb.getString("adssp.nonad.pwdsync.link_account.account_unlinked"), hostName));
         } catch (Exception var13) {
            responseObj.put("eSTATUS", MessageFormat.format(rb.getString("adssp.nonad.pwdsync.link_account.account_not_unlinked"), hostName));
            var13.printStackTrace();
         }

         CommonUtil.setResponseJSON(response, responseObj.toString());
      }
   }

   public void sendVerificationCode(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (this.doPreValidations(request, response)) {
         JSONObject responseObj = new JSONObject();

         try {
            HttpSession session = request.getSession();
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            String verifyCode = MFAConfigurationHandler.generateVerificationCode((Long)session.getAttribute("POLICY_ID"), rb);
            String hostName = request.getParameter("HOST_NAME");
            String appConfigId = request.getParameter("APP_CONFIG_ID");
            String userName = request.getParameter("USERNAME");
            JSONObject host = IDMAppConfigurationHandler.getAppConfigDetails(Long.parseLong(appConfigId));
            Long appId = Long.parseLong(request.getParameter("APP_ID"));
            host.put("APP_ID", appId);
            host.put("APP_CONFIG_ID", appConfigId);
            host.put("END_USER_NAME", userName);
            host.put("USER_NAME", (String)host.opt("USER_NAME"));
            host.put("PASSWORD", (String)host.opt("PASSWORD"));
            long var10000;
            if (request.getParameter("DIRECTORY_TYPE_ID") != null) {
               var10000 = Long.parseLong(request.getParameter("DIRECTORY_TYPE_ID"));
            } else {
               IDMAPIFactory.getInstance();
               var10000 = IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId();
            }

            Long dirTypeId = var10000;
            host.put(
               "IS_AUTO_LINKING_ENABLED", (Boolean)IDMAttributeHandler.getAccMappingProperty(Long.parseLong(appConfigId), dirTypeId, "IS_AUTO_LINKING_ENABLED")
            );
            JSONObject userDetails = NonADHandler.getUserDetails(host);
            String userEmail = userDetails.optString("Email", null);
            if (userEmail != null && userEmail != "") {
               session.setAttribute("LINKED_ACC_VERIFY_CODE" + appConfigId, verifyCode);
               session.setAttribute("LINKED_ACC_VERIFY_NAME" + appConfigId, userName);
               Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
               Properties domainDetails = ADAuthHandler.getLoginUserDetails(loginId);
               String loginName = domainDetails.getProperty("LOGIN_NAME");
               String appName = rb.getString((String)IDMAppHandler.getAppDetails(appId, "DISPLAY_NAME"));
               String subject = MessageFormat.format(rb.getString("adssp.domain_user.selfservice.link_accounts.mail.subject"), appName);
               String content = MessageFormat.format(rb.getString("adssp.domain_user.selfservice.link_accounts.mail.content"), loginName, appName, verifyCode);
               HashMap map = new HashMap();
               map.put("MAIL_SUBJECT", subject);
               map.put("MAIL_CONTENT", content);
               map.put("MAIL_IDS", new String[]{userEmail});
               Properties mailServerProp = ServerUtil.getMailServerSettings();
               mailServerProp.put("HTML_FORMAT", "true");
               logger.log(Level.INFO, "Sending mail to " + userEmail);
               logger.log(Level.FINE, "Verification Code is " + verifyCode);
               String statusMessage = SendMailAPI.getInstance().sendMail(map, new Hashtable(), mailServerProp);
               if (statusMessage.equals("adssp.common.text.mail_sent_success")) {
                  responseObj.put("sSTATUS", "adssp.domain_user.selfservice.link_accounts.mail.sent_success");
               } else {
                  responseObj.put("eSTATUS", "adssp.admin.server_settings.failed_to_send_mail");
               }
            } else {
               responseObj.put("eSTATUS", "adssp.domainuser.selfservice.linkaccounts.mail_not_found_in_provider");
            }
         } catch (Exception var24) {
            String errMsg = var24.getMessage();
            if (!errMsg.contains("user_not_found") && !errMsg.contains("user_not_avil")) {
               responseObj.put("eSTATUS", "adssp.admin.server_settings.failed_to_send_mail");
            } else {
               responseObj.put("eSTATUS", errMsg);
            }

            var24.printStackTrace();
         }

         CommonUtil.setResponseJSON(response, responseObj.toString());
      }
   }

   public static String verifyCode(HttpServletRequest request, Long userCode, String domainName) {
      String status = "failure";

      try {
         HttpSession session = request.getSession();
         String appConfigId = request.getParameter("APP_CONFIG_ID");
         Long verifyCodeForEmail = Long.parseLong((String)session.getAttribute("LINKED_ACC_VERIFY_CODE" + appConfigId));
         String regName = (String)session.getAttribute("LINKED_ACC_VERIFY_NAME" + appConfigId);
         String userName = request.getParameter("USERNAME");
         if (!userName.equalsIgnoreCase(regName)) {
            status = "adssp.domainuser.selfservice.linkaccounts.code_not_found_expiry";
         } else if (!verifyCodeForEmail.equals(userCode)) {
            status = "adssp.domainuser.selfservice.linkaccounts.verify_code_invalid";
         } else {
            status = "success";
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return status;
   }

   public void handleUserProvisioning(HttpServletRequest request, HttpServletResponse response) throws Exception {
      if (this.doPreValidations(request, response)) {
         JSONObject responseObj = new JSONObject();

         try {
            HttpSession session = request.getSession();
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            JSONObject permit = LoginUtil.getUserPermissions(loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"));
            Long policyId = (Long)permit.get("POLICY_ID");
            Long appConfigId = Long.parseLong(request.getParameter("APP_CONFIG_ID"));
            if (IDMEntityMappedAppsHandler.isAppAssignedForEntity(loginId, appConfigId)) {
               Properties userProps = ADAuthHandler.getLoginUserDetails(loginId);
               String loginName = userProps.getProperty("LOGIN_NAME");
               String domainName = userProps.getProperty("LOGIN_DOMAIN_NAME");
               UserProvisioningHandler.initiateUserProvisioning(request, appConfigId, loginId, policyId, loginName, domainName, true);
            } else {
               logger.log(Level.SEVERE, "Application not assigned to user. Please contact your administrator.");
               responseObj.put("eSTATUS", "adssp.common.error.not_authorized.title");
            }
         } catch (Exception var12) {
            logger.log(Level.SEVERE, "Exception in handleUserProvisioning method " + var12.getMessage(), (Throwable)var12);
            responseObj.put("eSTATUS", "adssp.common.text.unexpected_error");
         }

         CommonUtil.setResponseJSON(response, responseObj.toString());
      }
   }
}
