package com.manageengine.adssp.client.mfa;

import com.manageengine.adssp.client.selfservice.pss.PasswordSelfServiceServlet;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentAPIHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.endpoint.MachineMFAHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OWAMFAHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_COMPONENT;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_FEATURES;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mfa.RedirectException;
import com.manageengine.adssp.server.mfa.MFAConstants.MFAAccessModule;
import com.manageengine.adssp.server.mfa.MFAConstants.MachineMFAUsageScenario;
import com.manageengine.adssp.server.mfa.authenticators.DUOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.SSPMobileAppAuthenticator;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceController;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.io.IOException;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import sun.misc.BASE64Decoder;

public class MFAServlet {
   private static Logger logger = Logger.getLogger(MFAServlet.class.getName());
   private static volatile MFAServlet instance = null;

   public static MFAServlet getInstance() {
      if (instance == null) {
         synchronized (MFAServlet.class) {
            if (instance == null) {
               instance = new MFAServlet();
            }
         }
      }

      return instance;
   }

   public void doAuthenticate(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException, JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         if (request.getAttribute("init") != null) {
            requestObject.put("init", request.getAttribute("init"));
         }

         MFAUtil.parseRequestForMFA(request, requestObject);
         if (request.getUserPrincipal() == null
            || !StringUtil.isEmpty((String)request.getSession(false).getAttribute("mfa_transaction_id"))
               && "TWOFACTOR".equalsIgnoreCase((String)request.getSession().getAttribute("PSS_OPERATION"))) {
            if (request.getSession().getAttribute("MFA_CLIENT_PROPS") == null) {
               if (MobileUtil.isMobileForward(request)) {
                  request.getRequestDispatcher("/m/mSessionExpiry").forward(request, response);
                  return;
               }

               responseObject.put("LOAD", "N/A");
               responseObject.put("REPLACE_LOCATION", request.getContextPath() + "/AccountSession.cc");
            } else {
               String operation = (String)request.getSession().getAttribute("PSS_OPERATION");
               if (requestObject.optBoolean("init") && operation != null && !operation.equalsIgnoreCase("TWOFACTOR")) {
                  PasswordSelfServiceServlet.getInstance().getCustomLayoutTexts(request, responseObject);
               }

               MFAController.doAuthenticate(requestObject, responseObject);
               responseObject.put("IS_RTL", UserUtil.isRTLEnabled(request));
            }
         } else {
            responseObject.put("LOAD", "N/A");
            responseObject.put("REPLACE_LOCATION", request.getContextPath() + "/authorization.do");
         }
      } catch (RedirectException var6) {
         var6.doRedirect(request, response);
         return;
      } catch (Exception var7) {
         responseObject.put("eSTATUS", var7.getMessage());
         logger.log(Level.SEVERE, "doAuthenticate : Exception - " + var7.getMessage());
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void checkStatus(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException, JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         JSONObject mfaProps = (JSONObject)request.getSession().getAttribute("MFA_PROPS");
         if (requestObject.has("checkAuthStatus") && mfaProps != null && mfaProps.has("REQUEST_ID")) {
            SSPMobileAppAuthenticator.checkOneAuthStatus(mfaProps.optString("REQUEST_ID", null), responseObject);
            if (responseObject.optString("ONE_AUTH_STATUS").equalsIgnoreCase("deny")) {
               mfaProps.put("IS_AUTH_DENIED", true);
            }
         } else if (requestObject.optBoolean("deleteRequest")) {
            Boolean clearSession = !requestObject.optBoolean("IS_NATIVE_APP");
            PasswordSelfServiceController.invalidateSession(request.getSession(), clearSession, null);
         } else if (requestObject.optBoolean("getFIDOAuthStatus") || requestObject.optBoolean("clearFIDOAuthTransaction")) {
            HttpSession session = request.getSession();

            try {
               if (requestObject.optBoolean("getFIDOAuthStatus")) {
                  FIDOAuthenticator.getFIDOAuthStatus(session, responseObject);
               }

               if (responseObject.has("eSTATUS") || requestObject.optBoolean("clearFIDOAuthTransaction")) {
                  FIDOAuthenticator.clearFIDOAuthTransaction(session, responseObject);
               }
            } catch (Exception var8) {
               responseObject.put("eSTATUS", var8.getMessage());
               logger.log(Level.SEVERE, "getFIDOAuthStatus : Exception - " + var8);
            }

            com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
         }
      } catch (Exception var9) {
         responseObject.put("eSTATUS", var9.getMessage());
         logger.log(Level.SEVERE, var9.getMessage());
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void parseRequest(HttpServletRequest request, JSONObject requestObject) {
      try {
         requestObject.put("IS_NATIVE_APP", MobileUtil.isNativeApp(request));
         requestObject.put("IS_MOBILE", MobileUtil.isMobileForward(request));
         requestObject.put("IS_MOBILE_ACCESS", MobileUtil.isMobileAccess(request));
         requestObject.put("MOBILE_PROVIDER", MobileUtil.getMobileProvider(request));
         requestObject.put("USER_AGENT", request.getHeader("User-Agent"));
         requestObject.put("IS_MFA_SUPPORTED", MobileUtil.isMFASupportedApp(request));
         requestObject.put("NON_SUPPORTED_LIST", MobileUtil.getNonSupportedList(request));
         requestObject.put("SESSION", request.getSession());
         requestObject.put("IP_ADDRESS", com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request));
         requestObject.put("HOST", request.getRemoteHost());
         requestObject.put("REQUEST_URI", request.getRequestURI());
         requestObject.put("APP_VERSION", request.getHeader("App-Version"));
         requestObject.put("SERVER_PORT", request.getServerPort());
         requestObject.put("REQUEST_SCHEME", request.getScheme());
         requestObject.put("CONTEXT_PATH", request.getContextPath());
         requestObject.put("REQUEST_URL", CommonUtil.getRequestURL(request));
         requestObject.put("IS_NATIVE_ADSQA_SUPPORT", MobileUtil.isADSQASupported(request));
         if (!"true".equalsIgnoreCase(requestObject.optString("init"))
            && (
               !MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID.equals(requestObject.optLong("CHOSEN_AUTH_ID"))
                  || request.getAttribute("javax.servlet.request.X509Certificate") == null
            )) {
            requestObject.remove("javax.servlet.request.X509Certificate");
         } else {
            requestObject.put("CLIENT_AUTH_CERT", request.getAttribute("javax.servlet.request.X509Certificate"));
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "parseRequest : Exception - " + var4.getMessage());
      }
   }

   public void checkForTFA(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      String typeOfOS = request.getParameter("OS");
      String version = request.getParameter("version");
      int[] versionMapInt = LogonAgentInstallationHandler.parseAgentVersion(version);
      boolean isResponseChangedAgent = LogonAgentInstallationHandler.isAgentVersionSupported(
         versionMapInt, typeOfOS, new int[]{5, 8, 0}, new int[]{2, 2, 0}, new int[]{1, 4, 0}
      );
      boolean isEnforceEnabledAgent = LogonAgentInstallationHandler.isAgentVersionSupported(
         versionMapInt, typeOfOS, new int[]{5, 10, 0}, new int[]{2, 4, 0}, new int[]{1, 7, 0}
      );
      String result = isResponseChangedAgent ? "MFA_STATUS=BYPASS_MFA" : "FALSE";
      String machineMFAUsageScenario = request.getParameter("mfaUsageScenario");
      Integer mfaUsageScenarioBitVal = MFAUtil.getBitValueForScenario(machineMFAUsageScenario);
      boolean isEMFALicenseRequired = false;

      try {
         boolean isInputValid = getUserDetails(request, requestObject);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String machineName = request.getParameter("machineName");
         String enforceErrMessage = "";
         if (!isInputValid) {
            if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_DEVICE_BASED_MFA)
               && MachineMFAHandler.isEnforced(machineName, requestObject.optString("MACHINE_DOMAIN_NAME"))) {
               enforceErrMessage = "MFA_STATUS_MSG=" + MFAUtil.processMFAResult("", rb);
               result = isEnforceEnabledAgent
                  ? "MFA_STATUS=DENY_LOGIN||" + enforceErrMessage + "||"
                  : (isResponseChangedAgent ? "MFA_STATUS=BYPASS_MFA" : "FALSE");
            }
         } else {
            CommonUtil.parseRequest(request, requestObject);
            requestObject.put("MFA_MODULE_NAME", "LOGON");
            requestObject.put("MFA_ENDPOINT_NAME", "MACHINE");
            requestObject.put(
               "IS_MFA_ENFORCED",
               LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_DEVICE_BASED_MFA)
                  && MachineMFAHandler.isEnforced(LogonAgentAPIHandler.getCurrentAgentId())
                  && MFAUtil.isMachineMFAEnabledForUsageScenario(mfaUsageScenarioBitVal)
            );
            String preAuthResult = this.isMFAConfiguredUser(requestObject);
            if ("MFA_NOT_ENABLED_FOR_USAGE_SCENARIO".equals(preAuthResult)) {
               result = isEnforceEnabledAgent ? "MFA_STATUS=MFA_DISABLED" : (isResponseChangedAgent ? "MFA_STATUS=BYPASS_MFA" : "FALSE");
            } else {
               String userName = requestObject.optString("user_name");
               String domainName = requestObject.optString("domain_name");
               String auditType = MFAUtil.getSystemMFAAuditType(typeOfOS, machineMFAUsageScenario);
               boolean isAuditRequired = false;
               String machineDomainName = requestObject.has("MACHINE_DOMAIN_NAME") ? requestObject.optString("MACHINE_DOMAIN_NAME") : domainName;
               Long policyId = requestObject.optLong("PolicyId");
               Long userLoginId = requestObject.optLong("LOGIN_ID");
               Integer machineMFATrustedScenarioVal = mfaUsageScenarioBitVal != null
                     && mfaUsageScenarioBitVal == MachineMFAUsageScenario.RDP_CLIENT.getBitValue()
                  ? mfaUsageScenarioBitVal
                  : null;
               boolean isEnforceCheckNeeded = false;
               if (preAuthResult.equals("TRUE")) {
                  if (!StringUtil.isEmpty(machineName)
                     && !MFAUtil.getRequiredPCValue(policyId, "ENDPOINT_MFA_TRUST_VALIDITY", "SSPSecurity").equals("0")
                     && MFAUtil.isSystemTrustedForMFA(
                        userName, domainName, (String)request.getSession().getAttribute("UNIQUE_MAPPING_ID"), machineMFATrustedScenarioVal
                     )
                     && !MachineMFAHandler.isMFAEnforcedEvenTrusted(machineName, machineDomainName)) {
                     logger.log(Level.INFO, "Machine trusted, bypassing MFA for the user with LoginID : " + userLoginId + ", from the machine: " + machineName);
                     result = isEnforceEnabledAgent ? "MFA_STATUS=BYPASS_TRUSTED" : (isResponseChangedAgent ? "MFA_STATUS=BYPASS_MFA" : "FALSE");
                  } else {
                     JSONArray enrollmentModules = new JSONArray();
                     JSONObject enrollmodule = new JSONObject();
                     int noOfFactors = MFAUtil.getRequiredPCValues(policyId, new JSONArray().put("SYSTEM_MFA_NO_OF_FACTORS"), "SSPSecurity")
                        .optInt("SYSTEM_MFA_NO_OF_FACTORS", 1);
                     JSONArray userTFAProps = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGON", "MACHINE", true);
                     enrollmodule.put("NO_OF_FACTORS", noOfFactors);
                     enrollmodule.put("MODULE_ID", MFAAccessModule.MACHINE_LOGIN_MODULE_ID);
                     enrollmodule.put("AUTH_DETAILS", userTFAProps);
                     enrollmentModules.put(enrollmodule);
                     requestObject.put("ENROLL_MODULES", enrollmentModules);
                     requestObject.put("UNSUPPORTED_ENROLL_METHODS", new JSONArray().put(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID));
                     requestObject.put("LICENSE_COMPONENT", LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
                     EnrollmentToken enrollmentToken = new EnrollmentToken(userLoginId, policyId, userName, domainName, requestObject);
                     userLoginId = enrollmentToken.getLoginId();
                     if (!enrollmentToken.isEnrolled()) {
                        int systemMFAUnEnrolledAction = MFAUtil.getRequiredPCValues(
                              policyId, new JSONArray().put("SYSTEM_MFA_UNENROLLED_ACTION"), "SSPSecurity"
                           )
                           .optInt("SYSTEM_MFA_UNENROLLED_ACTION");
                        if (systemMFAUnEnrolledAction == 3) {
                           isEnforceCheckNeeded = true;
                           if (!"Linux".equals(typeOfOS)) {
                              isEMFALicenseRequired = true;
                           }

                           enforceErrMessage = rb.getString("adssp.configuration.mfa.computer.error.mfa_not_enrolled");
                           isAuditRequired = true;
                           logger.log(Level.INFO, "User not enrolled for SYSTEM MFA - Force enroll the user");
                           result = isResponseChangedAgent ? "MFA_STATUS=FORCE_ENROLL" : "TRUE";
                        } else if (systemMFAUnEnrolledAction == 2) {
                           isEnforceCheckNeeded = true;
                           enforceErrMessage = rb.getString("adssp.configuration.mfa.computer.error.mfa_not_enrolled");
                           isAuditRequired = true;
                           logger.log(Level.INFO, "User not enrolled for SYSTEM MFA - Allow the User Login - MFA Bypass occurs");
                           result = isResponseChangedAgent ? "MFA_STATUS=BYPASS_MFA" : "FALSE";
                        } else {
                           logger.log(Level.INFO, "User not enrolled for SYSTEM MFA - Deny the User Login process");
                           result = isResponseChangedAgent ? "MFA_STATUS=ALLOW_MFA" : "TRUE";
                        }
                     } else {
                        isEMFALicenseRequired = true;
                        result = isResponseChangedAgent ? "MFA_STATUS=ALLOW_MFA" : "TRUE";
                     }
                  }
               } else if (preAuthResult.equals("ACCOUNT_BLOCKED")) {
                  result = "MFA_STATUS=DENY_LOGIN||MFA_STATUS_MSG=" + rb.getString("adssp.security.que.rp.ua.page.account.blocked_state") + "||";
                  String auditMsg = "adssp.reports.audit_report.user_attempts.error.user_blocked";
                  AuditAPI.getInstance()
                     .addUserAttemptsAuditLog(
                        request.getRemoteAddr(), SelfServiceUtil.getSSPAccessMode(requestObject), userName, domainName, auditType, auditMsg, -1, policyId
                     );
               } else if (!preAuthResult.equals("FALSE")) {
                  isEnforceCheckNeeded = true;
                  enforceErrMessage = MFAUtil.processMFAResult(preAuthResult, rb);
               }

               boolean isMachineEnforced = LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_DEVICE_BASED_MFA)
                  && MachineMFAHandler.isEnforced(machineName, machineDomainName);
               if (isEnforceCheckNeeded && isMachineEnforced) {
                  logger.log(Level.INFO, "Restricting MFA Bypass/Force Enroll due to Enforcement at Endpoint ");
                  enforceErrMessage = "MFA_STATUS_MSG=" + enforceErrMessage;
                  result = isEnforceEnabledAgent
                     ? "MFA_STATUS=DENY_LOGIN||" + enforceErrMessage + "||"
                     : (isResponseChangedAgent ? "MFA_STATUS=ALLOW_MFA" : "TRUE");
                  if (isAuditRequired) {
                     String auditMsg = "adssp.reports.audit_report.user_attempts.error.mfa_notenrolled";
                     AuditAPI.getInstance()
                        .addUserAttemptsAuditLog(
                           request.getRemoteAddr(), SelfServiceUtil.getSSPAccessMode(requestObject), userName, domainName, auditType, auditMsg, -1, policyId
                        );
                  }
               } else if (isEMFALicenseRequired) {
                  try {
                     MFAUtil.consumeEMFALicenseIfNot(userLoginId, userName, domainName);
                  } catch (ADSSPException var33) {
                     logger.log(Level.INFO, "MFAServlet :: checkForTFA : Error occured during license consumption");
                     if (isMachineEnforced) {
                        result = isEnforceEnabledAgent
                           ? "MFA_STATUS=DENY_LOGIN||" + enforceErrMessage + "||"
                           : (isResponseChangedAgent ? "MFA_STATUS=ALLOW_MFA" : "TRUE");
                     }

                     enforceErrMessage = MFAUtil.processMFAResult("INSUFFICIENT_USER_LICENSE", rb);
                  }
               }
            }
         }

         response.getWriter().println(result);
      } catch (Exception var34) {
         logger.log(Level.SEVERE, "checkForTFA : Exception - " + var34.getMessage());
      }
   }

   public void doPreAuth(HttpServletRequest request, HttpServletResponse response) throws ServletException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObj = new JSONObject();
      JSONObject registryValue = new JSONObject();
      String typeOfOS = request.getParameter("OS");
      String result = "bypass";
      String statusMessage = "";
      String statusCode = "";
      boolean isMFAEnforced = false;
      boolean isEMFALicenseRequired = false;

      try {
         boolean isInputValid = LogonAgentAPIHandler.getUserDetails(request, requestObject);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         String machineName = request.getParameter("machineName");
         String version = request.getParameter("version");
         int[] versionMapInt = LogonAgentInstallationHandler.parseAgentVersion(version);
         Integer mfaUsageScenarioBitVal = MFAUtil.getBitValueForScenario(request.getParameter("mfaUsageScenario"));
         Long userLoginId = null;
         if (!isInputValid) {
            if (LogonAgentAPIHandler.isFeatureEnabled(LICENSE_FEATURES.ENDPOINT_MACHINE_DEVICE_BASED_MFA)
               && MachineMFAHandler.isEnforced(LogonAgentAPIHandler.getCurrentAgentId())
               && StringUtil.isEmpty(requestObject.optString("DOMAIN_NAME"))
               && !request.getParameter("mfaUsageScenario").equalsIgnoreCase("RDP_CLIENT")) {
               statusCode = MFAUtil.getMFAErrorCode("");
               statusMessage = rb.getString(MFAUtil.getMFAErrorMsg(statusCode));
               result = "deny";
            }
         } else {
            CommonUtil.parseRequest(request, requestObject);
            requestObject.put("MFA_MODULE_NAME", "LOGON");
            requestObject.put("MFA_ENDPOINT_NAME", "MACHINE");
            String currentAgentId = LogonAgentAPIHandler.getCurrentAgentId();
            isMFAEnforced = MachineMFAHandler.isEnforced(currentAgentId);
            requestObject.put(
               "IS_MFA_ENFORCED",
               LogonAgentAPIHandler.isFeatureEnabled(LICENSE_FEATURES.ENDPOINT_MACHINE_DEVICE_BASED_MFA)
                  && isMFAEnforced
                  && MFAUtil.isMachineMFAEnabledForUsageScenario(mfaUsageScenarioBitVal)
            );
            String preAuthResult = this.isMFAConfiguredUser(requestObject);
            boolean isLocalUserAccount = requestObject.optBoolean("isLocalUserAccount");
            if ("MFA_NOT_ENABLED_FOR_USAGE_SCENARIO".equalsIgnoreCase(preAuthResult)) {
               result = "bypass";
               statusMessage = "Bypass Permitted since MFA not Enabled for this Scenario";
            } else if (!isLocalUserAccount
               || !Long.valueOf(requestObject.optLong("LOGIN_ID")).equals(0L)
               || !preAuthResult.equalsIgnoreCase("deny") && !preAuthResult.equalsIgnoreCase("bypass")) {
               String userName = requestObject.optString("user_name");
               String domainName = requestObject.optString("domain_name");
               String auditType = MFAUtil.getSystemMFAAuditType(typeOfOS, requestObject.optString("mfaUsageScenario"));
               boolean isAuditRequired = false;
               Long policyId = requestObject.optLong("PolicyId");
               userLoginId = requestObject.optLong("LOGIN_ID");
               boolean isEnforceCheckNeeded = false;
               if (preAuthResult.equals("TRUE")) {
                  requestObject.put("UNIQUE_MAPPING_ID", request.getSession().getAttribute("UNIQUE_MAPPING_ID"));
                  if (MachineMFAHandler.isMFARequestTrusted(requestObject)) {
                     logger.log(Level.INFO, "Machine trusted, bypassing MFA for the user with LoginID : " + userLoginId + ", from the machine: " + machineName);
                     result = "bypass";
                     statusCode = MFAUtil.getMFAErrorCode("MACHINE_TRUSTED");
                     statusMessage = "MFA Bypass at Endpoint since Machine Trusted By User";
                  } else {
                     JSONArray enrollmentModules = new JSONArray();
                     JSONObject enrollmodule = new JSONObject();
                     int noOfFactors = MFAUtil.getRequiredPCValues(policyId, new JSONArray().put("SYSTEM_MFA_NO_OF_FACTORS"), "SSPSecurity")
                        .optInt("SYSTEM_MFA_NO_OF_FACTORS", 1);
                     JSONArray userTFAProps = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGON", "MACHINE", true);
                     enrollmodule.put("NO_OF_FACTORS", noOfFactors);
                     enrollmodule.put("MODULE_ID", MFAAccessModule.MACHINE_LOGIN_MODULE_ID);
                     enrollmodule.put("AUTH_DETAILS", userTFAProps);
                     JSONObject copyOfEnrollModule = new JSONObject(enrollmodule.toMap());

                     try {
                        MFAUtil.handleLogonAgentCompatibilityForEnrollmentModule(
                           typeOfOS, version, MachineMFAHandler.MACHINE_MFA_SUPPORTED_AUTHS_MAP, enrollmodule
                        );
                     } catch (Exception var46) {
                        logger.log(Level.INFO, "Agent not upgraded to use configured authenticator. Redirecting to not enrolled page.");
                        JSONUtil.mergeJSON(copyOfEnrollModule, enrollmodule, false);
                     }

                     enrollmentModules.put(enrollmodule);
                     if (LogonAgentAPIHandler.isFeatureEnabled(LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA)) {
                        Boolean isOfflineMfaEnabled = LogonAgentInstallationHandler.isAgentVersionSupported(
                           versionMapInt, typeOfOS, new int[]{6, 3, 0}, null, new int[]{3, 0, 0}
                        );
                        if (isOfflineMfaEnabled) {
                           JSONArray offlineMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(
                              policyId, requestObject, true, "OFFLINE_LOGIN", "MACHINE", true
                           );
                           if (offlineMfaAuthDetails.length() > 0) {
                              JSONObject offlineEnrollmodule = new JSONObject();
                              int offlineNoOfFactors = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "NO_OF_FACTORS", "SSPOfflineMFASettings"));
                              offlineEnrollmodule.put("NO_OF_FACTORS", offlineNoOfFactors);
                              offlineEnrollmodule.put("MODULE_ID", MFAAccessModule.OFFLINE_LOGIN_MODULE_ID);
                              offlineEnrollmodule.put("AUTH_DETAILS", offlineMfaAuthDetails);
                              JSONObject copyOfOfflineEnrollmodule = new JSONObject(offlineEnrollmodule.toMap());

                              try {
                                 MFAUtil.handleLogonAgentCompatibilityForEnrollmentModule(
                                    typeOfOS, version, MachineMFAHandler.OFFLINE_MFA_SUPPORTED_AUTHS_MAP, offlineEnrollmodule
                                 );
                              } catch (Exception var45) {
                                 logger.log(Level.INFO, "Agent not upgraded to use configured authenticator. Redirecting to not enrolled page.");
                                 JSONUtil.mergeJSON(copyOfOfflineEnrollmodule, offlineEnrollmodule, false);
                              }

                              enrollmentModules.put(offlineEnrollmodule);
                           }
                        }
                     } else {
                        logger.log(Level.INFO, "MFAServlet :: doPreAuth : feature is not allowed for the current license : Offline MFA ");
                     }

                     requestObject.put("ENROLL_MODULES", enrollmentModules);
                     requestObject.put("UNSUPPORTED_ENROLL_METHODS", new JSONArray().put(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID));
                     requestObject.put("LICENSE_COMPONENT", LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
                     EnrollmentToken enrollmentToken = new EnrollmentToken(userLoginId, policyId, userName, domainName, requestObject);
                     JSONObject policyValues = MFAUtil.getRequiredPCValues(
                        policyId, new JSONArray().put("SYSTEM_MFA_PARTIAL_ENROLL_ACTION").put("SYSTEM_MFA_UNENROLLED_ACTION"), "SSPSecurity"
                     );
                     int systemMFAPartialEnrollAction = policyValues.optInt("SYSTEM_MFA_PARTIAL_ENROLL_ACTION");
                     int systemMFAUnEnrolledAction = policyValues.optInt("SYSTEM_MFA_UNENROLLED_ACTION");
                     Boolean isUserPartiallyEnrolled = systemMFAPartialEnrollAction != 0
                        && enrollmentToken.isPartiallyEnrolled()
                        && !enrollmentToken.isEnrolled();
                     userLoginId = enrollmentToken.getLoginId();
                     if (isUserPartiallyEnrolled) {
                        if (systemMFAPartialEnrollAction == 3) {
                           if (!"Linux".equals(typeOfOS)) {
                              isEMFALicenseRequired = true;
                           }

                           statusMessage = rb.getString("adssp.configuration.mfa.computer.error.mfa_not_enrolled");
                           isAuditRequired = true;
                           logger.log(Level.INFO, "User partially enrolled for SYSTEM MFA - Force enroll the user");
                           result = "enroll";
                        } else if (systemMFAPartialEnrollAction == 1) {
                           logger.log(Level.INFO, "User partially enrolled for SYSTEM MFA - Deny the User Login process");
                           result = "allow";
                        }
                     } else if (!enrollmentToken.isEnrolled()) {
                        if (!isLocalUserAccount && systemMFAUnEnrolledAction == 3) {
                           if (!"Linux".equals(typeOfOS)) {
                              isEMFALicenseRequired = true;
                           }

                           isEnforceCheckNeeded = true;
                           statusMessage = rb.getString("adssp.configuration.mfa.computer.error.mfa_not_enrolled");
                           isAuditRequired = true;
                           logger.log(Level.INFO, "User not enrolled for SYSTEM MFA - Force enroll the user");
                           result = "enroll";
                        } else if (systemMFAUnEnrolledAction == 2) {
                           isEnforceCheckNeeded = true;
                           statusMessage = rb.getString("adssp.configuration.mfa.computer.error.mfa_not_enrolled");
                           isAuditRequired = true;
                           logger.log(Level.INFO, "User not enrolled for SYSTEM MFA - Allow the User Login - MFA Bypass occurs");
                           result = "bypass";
                        } else {
                           logger.log(Level.INFO, "User not enrolled for SYSTEM MFA - Deny the User Login process");
                           result = "allow";
                        }
                     } else {
                        isEMFALicenseRequired = true;
                        result = "allow";
                     }
                  }
               } else if (preAuthResult.equals("ACCOUNT_BLOCKED")) {
                  result = "deny";
                  String auditMsg = "adssp.reports.audit_report.user_attempts.error.user_blocked";
                  AuditAPI.getInstance()
                     .addUserAttemptsAuditLog(
                        request.getRemoteAddr(), SelfServiceUtil.getSSPAccessMode(requestObject), userName, domainName, auditType, auditMsg, -1, policyId
                     );
                  statusMessage = rb.getString("adssp.security.que.rp.ua.page.account.blocked_state");
               } else if (!preAuthResult.equals("FALSE")) {
                  isEnforceCheckNeeded = true;
                  statusCode = MFAUtil.getMFAErrorCode(preAuthResult);
                  statusMessage = rb.getString(MFAUtil.getMFAErrorMsg(statusCode));
               }

               boolean isMachineEnforced = LogonAgentAPIHandler.isFeatureEnabled(LICENSE_FEATURES.ENDPOINT_MACHINE_DEVICE_BASED_MFA)
                  && MachineMFAHandler.isEnforced(LogonAgentAPIHandler.getCurrentAgentId());
               if (isEnforceCheckNeeded && isMachineEnforced) {
                  logger.log(Level.INFO, "Restricting MFA Bypass/Force Enroll due to Enforcement at Endpoint ");
                  result = "deny";
                  if (isAuditRequired) {
                     String auditMsg = "adssp.reports.audit_report.user_attempts.error.mfa_notenrolled";
                     AuditAPI.getInstance()
                        .addUserAttemptsAuditLog(
                           request.getRemoteAddr(), SelfServiceUtil.getSSPAccessMode(requestObject), userName, domainName, auditType, auditMsg, -1, policyId
                        );
                  }
               } else if (isEMFALicenseRequired) {
                  try {
                     MFAUtil.consumeEMFALicenseIfNot(userLoginId, userName, domainName);
                  } catch (ADSSPException var47) {
                     logger.log(Level.INFO, "MFAServlet :: doPreAuth : Error occured during license consumption");
                     if (isMachineEnforced) {
                        result = "deny";
                     }

                     statusCode = MFAUtil.getMFAErrorCode("INSUFFICIENT_USER_LICENSE");
                     statusMessage = rb.getString(MFAUtil.getMFAErrorMsg(statusCode));
                  }
               }
            } else {
               statusCode = MFAUtil.getMFAErrorCode("");
               statusMessage = rb.getString(MFAUtil.getMFAErrorMsg(statusCode));
               result = preAuthResult;
            }
         }

         boolean isMFAModLicensed = LogonAgentAPIHandler.isFeatureEnabled(LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA);
         responseObj.put("is_mfa_licensed", String.valueOf(isMFAModLicensed));
         Boolean isUserLicensedForEMFA = userLoginId != null && userLoginId > 0L
            ? LicenseComponentUtil.isUserLicensedForComponent(userLoginId, LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId())
            : false;
         if (!isUserLicensedForEMFA) {
            OfflineMFAHandler.removeUserEnrollment(userLoginId, LogonAgentAPIHandler.getCurrentAgentId());
         }

         JSONArray enrolledUsersList = OfflineMFAHandler.getEnrolledUserList(LogonAgentAPIHandler.getCurrentAgentId());
         if (enrolledUsersList != null) {
            responseObj.put("offline_enrolled_users_list", enrolledUsersList);
         }

         if (ADSSPPersUtil.isRegistrySyncEnabled()
            && LogonAgentInstallationHandler.isAgentVersionSupported(versionMapInt, typeOfOS, new int[]{6, 12, 0}, new int[]{3, 5, 0}, new int[]{3, 5, 0})) {
            registryValue = MachineMFAHandler.getRegistrySyncValues(typeOfOS);
            String isMFAEnforcedParam = "Windows".equalsIgnoreCase(typeOfOS)
               ? "IsMFAEnforced"
               : ("macOS".equalsIgnoreCase(typeOfOS) ? "IS_MFA_ENFORCED" : "isMFAEnforced");
            registryValue.put(isMFAEnforcedParam, Boolean.toString(isMFAEnforced));
         }
      } catch (Exception var48) {
         logger.log(Level.SEVERE, "doPreAuth : Exception - " + var48.getMessage());
      } finally {
         responseObj.put("result", result);
         responseObj.put("status_msg", statusMessage);
         responseObj.put("status_code", statusCode);
         responseObj.put("REGISTRY_VALUES", registryValue);
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObj.toString());
      }
   }

   private static boolean getUserDetails(HttpServletRequest request, JSONObject requestObject) throws JSONException, IOException {
      String loginName = request.getParameter("loginName");
      String domain = request.getParameter("domain");
      String machineDomain = request.getParameter("machineDomainName");
      byte[] decodedDomain = new BASE64Decoder().decodeBuffer(domain);
      String domainName = new String(decodedDomain);
      byte[] decodedName = new BASE64Decoder().decodeBuffer(loginName);
      String userName = new String(decodedName);
      boolean isInputValid = false;
      if (!StringUtil.isEmpty(userName)) {
         if (userName.contains("@") || userName.contains("\\")) {
            Hashtable h = UserUtil.getLogonNameFromUPN(userName);
            userName = (String)h.get("userName");
            domainName = (String)h.get("domainName");
         }

         JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
         domainName = domainDetails.has("DOMAIN_NAME") ? domainDetails.optString("DOMAIN_NAME", null) : "";
         isInputValid = !StringUtil.isEmpty(userName) && !StringUtil.isEmpty(domainName);
      }

      if (isInputValid) {
         requestObject.put("user_name", userName);
         requestObject.put("domain_name", domainName);
      }

      if (machineDomain != null) {
         byte[] decodedMachineDomain = new BASE64Decoder().decodeBuffer(machineDomain);
         String machineDomainName = new String(decodedMachineDomain);
         if (!machineDomainName.isEmpty()) {
            JSONObject domainDetails = DomainHandler.getDomainDetails(machineDomainName);
            machineDomainName = domainDetails.has("DOMAIN_NAME") ? domainDetails.optString("DOMAIN_NAME", null) : machineDomainName;
            requestObject.put("MACHINE_DOMAIN_NAME", machineDomainName);
         }
      }

      return isInputValid;
   }

   public String isMFAConfiguredUser(JSONObject requestObject) throws Exception {
      String result = "FALSE";
      String userName = requestObject.getString("user_name");
      boolean isLocalUserAccount = requestObject.optBoolean("isLocalUserAccount");
      String domainName = requestObject.getString("domain_name");
      String licenseErrorMsg = "";
      Boolean isUserAllowedForMFA = false;
      Long userLoginId = UserUtil.getLoginId(userName, domainName);

      try {
         isUserAllowedForMFA = MFAUtil.isEMFALicensed(userLoginId);
      } catch (ADSSPException var18) {
         licenseErrorMsg = var18.getMessage();
      }

      if (isUserAllowedForMFA) {
         String objectGUID = "";
         JSONObject policyObj = new JSONObject();
         if (isLocalUserAccount) {
            policyObj.put("policyId", PolicyHandler.getLocalUserPolicyID());
         } else {
            policyObj = PolicyHandler.checkPermission(domainName, userName);
            objectGUID = UserUtil.getReqUserAttribute(userName, domainName, "OBJECT_GUID");
         }

         if (!isLocalUserAccount && PolicyHandler.isUserRestricted(objectGUID)) {
            result = "ACCOUNT_RESTRICTED";
            logger.log(Level.INFO, "MFAServlet :: isMFAConfiguredUser : Restricted User Account");
         } else if (policyObj != null && !policyObj.has("eSTATUS") && policyObj.has("policyId")) {
            Long policyId = policyObj.getLong("policyId");
            String mfaModuleName = requestObject.optString("MFA_MODULE_NAME", null);
            String mfaEndpointName = requestObject.optString("MFA_ENDPOINT_NAME", null);
            requestObject.put("PolicyId", policyId);
            JSONArray mfaConfigProps = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, mfaModuleName, mfaEndpointName, true);
            boolean isMFAConfigured = mfaConfigProps != null && mfaConfigProps.length() > 0;
            Integer mfaUsageScenarioBitVal = MFAUtil.getBitValueForScenario(requestObject.optString("mfaUsageScenario"));
            boolean isMFAEnabledForScenario = requestObject.optBoolean("IS_MFA_ENFORCED", true)
               || isMFAConfigured && MFAUtil.isMachineMFAEnabledForUsageScenario(policyId, mfaUsageScenarioBitVal);
            if (isMFAEnabledForScenario) {
               if (isLocalUserAccount && userLoginId == null) {
                  result = requestObject.optBoolean("IS_MFA_ENFORCED", true) ? "deny" : "bypass";
                  logger.log(Level.INFO, "MFAServlet :: isMFAConfiguredUser : Local user account is not available in Server. MFA will be " + result);
               } else if (isMFAConfigured) {
                  if (MFAUtil.isUserBlocked(policyId, userLoginId)) {
                     result = "ACCOUNT_BLOCKED";
                     logger.log(Level.INFO, "MFAServlet :: isMFAConfiguredUser : User Account is Blocked");
                  } else {
                     result = "TRUE";
                  }
               } else {
                  result = "MFA_NOT_CONFIGURED";
                  logger.log(Level.INFO, "MFAServlet :: isMFAConfiguredUser : MFA not configured for user policy");
               }
            } else {
               result = "MFA_NOT_ENABLED_FOR_USAGE_SCENARIO";
               logger.log(Level.INFO, "MFAServlet :: isMFAConfiguredUser : MFA not enabled for this usage scenario");
            }
         } else if (policyObj == null || policyObj.has("eSTATUS")) {
            result = "AD_UNREACHABLE";
            logger.log(
               Level.INFO,
               "MFAServlet :: isMFAConfiguredUser : "
                  + (
                     policyObj != null && policyObj.has("eSTATUS")
                        ? policyObj.optString("eSTATUS", null)
                        : "PolicyHandler.checkPermission failed with error or no policyId"
                  )
            );
         } else if (requestObject.has("IS_MFA_ENFORCED") && !requestObject.optBoolean("IS_MFA_ENFORCED")) {
            result = "MFA_NOT_ENABLED_FOR_USAGE_SCENARIO";
            logger.log(Level.INFO, "MFAServlet :: isMFAConfiguredUser : User not part of any policy and MFA not enabled for this usage scenario");
         } else {
            result = "MFA_NOT_CONFIGURED";
            logger.log(Level.INFO, "MFAServlet :: isMFAConfiguredUser : User not part of any policy");
         }
      } else if ("EMFA_ADDON_NOT_PURCHASED".equalsIgnoreCase(licenseErrorMsg)) {
         result = "INSUFFICIENT_PRODUCT_LICENSE";
      } else {
         result = "INSUFFICIENT_USER_LICENSE";
      }

      requestObject.put("LOGIN_ID", userLoginId != null && userLoginId > 0L ? userLoginId : 0L);
      return result;
   }

   public void checkForOWAMFA(HttpServletRequest request, HttpServletResponse response) throws ServletException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         String moduleVersion = request.getParameter("version");
         int[] versionMapInt = OWAMFAHandler.parseModuleVersion(moduleVersion);
         int[] supportedMapInt = new int[]{1, 5, 0, 0};
         boolean isModuleVersionSupported = OWAMFAHandler.isModuleVersionSupported(versionMapInt, supportedMapInt);
         if (!isModuleVersionSupported && !OWAMFAHandler.isDeprecatedAPIsRestricted() || isModuleVersionSupported && OWAMFAHandler.isAPIAuthorized(request)) {
            String result = "FALSE";
            boolean isInputValid = getUserDetails(request, requestObject);
            if (isInputValid) {
               CommonUtil.parseRequest(request, requestObject);
               requestObject.put("MFA_MODULE_NAME", "LOGIN");
               requestObject.put("MFA_ENDPOINT_NAME", "OWA");
               result = this.isMFAConfiguredUser(requestObject);
               String userName = requestObject.optString("user_name");
               String domainName = requestObject.optString("domain_name");
               Long policyId = requestObject.optLong("PolicyId");
               Long userLoginId = requestObject.optLong("LOGIN_ID");
               if (result.equalsIgnoreCase("ACCOUNT_BLOCKED")) {
                  logger.log(Level.INFO, "OWA Blocked for the user: " + StringUtil.maskValue(userName) + "@" + StringUtil.maskValue(domainName));
                  result = "TRUE";
               } else if (result.equals("TRUE")) {
                  String trustCookie = request.getParameter("ADSSPTrustCookie");
                  if (!StringUtil.isEmpty(trustCookie)
                     && !MFAUtil.getRequiredPCValue(policyId, "OWA_MFA_TRUST_VALIDITY", "SSPSecurity").equals("0")
                     && OWAMFAHandler.isValidMFATrustPresent(request, userName, domainName, trustCookie)) {
                     logger.log(Level.INFO, "OWA browser trusted, bypassing MFA for the user: " + userName + "@" + domainName);
                     result = "FALSE";
                  } else {
                     JSONArray enrollmentModules = new JSONArray();
                     JSONObject enrollmodule = new JSONObject();
                     JSONObject colValues = MFAUtil.getRequiredPCValues(
                        policyId, new JSONArray().put("OWA_MFA_NO_OF_FACTORS").put("OWA_MFA_BYPASS_NOTENROLLED"), "SSPSecurity"
                     );
                     int noOfFactors = colValues.optInt("OWA_MFA_NO_OF_FACTORS", 1);
                     Boolean isMFABypassForNotEnrolled = colValues.optBoolean("OWA_MFA_BYPASS_NOTENROLLED");
                     JSONArray userTFAProps = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "OWA", true);
                     enrollmodule.put("NO_OF_FACTORS", noOfFactors);
                     enrollmodule.put("MODULE_ID", MFAAccessModule.OWA_LOGIN_MODULE_ID);
                     enrollmodule.put("AUTH_DETAILS", userTFAProps);
                     enrollmentModules.put(enrollmodule);
                     requestObject.put("ENROLL_MODULES", enrollmentModules);
                     requestObject.put(
                        "UNSUPPORTED_ENROLL_METHODS",
                        new JSONArray().put(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID).put(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID)
                     );
                     requestObject.put("LICENSE_COMPONENT", LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
                     EnrollmentToken enrollmentToken = new EnrollmentToken(userLoginId, policyId, userName, domainName, requestObject);
                     userLoginId = enrollmentToken.getLoginId();
                     Boolean isEnrollmentAllowed = isMFABypassForNotEnrolled && enrollmentToken.isPartiallyEnrolled() && enrollmentToken.isAbleToEnroll();
                     if (enrollmentToken.isEnrolled() || isEnrollmentAllowed) {
                        try {
                           MFAUtil.consumeEMFALicenseIfNot(userLoginId, userName, domainName);
                        } catch (ADSSPException var25) {
                           logger.log(
                              Level.INFO,
                              "MFAServlet :: checkForOWAMFA : Error occured during license consumption - bypassing MFA for the user: "
                                 + userName
                                 + "@"
                                 + domainName
                           );
                           result = "FALSE";
                        }
                     } else if (isMFABypassForNotEnrolled) {
                        result = "FALSE";
                        logger.log(
                           Level.INFO,
                           "OWA MFA - Bypassing MFA for not enrolled user - User Name : "
                              + StringUtil.maskValue(userName)
                              + "@"
                              + StringUtil.maskValue(domainName)
                        );
                     } else {
                        logger.log(
                           Level.INFO,
                           "OWA MFA - User is Not Enrolled/Partially Enrolled and the account is denied for Enrollment Action - User Name : "
                              + StringUtil.maskValue(userName)
                              + "@"
                              + StringUtil.maskValue(domainName)
                        );
                     }
                  }
               } else {
                  result = "FALSE";
               }
            }

            responseObject.put("status", result);
         } else {
            responseObject.put("status", isModuleVersionSupported ? "API_AUTH_FAILED" : "TRUE");
         }

         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var26) {
         logger.log(Level.SEVERE, "checkForOWAMFA : Exception - " + var26.getMessage());
      }
   }

   public void checkDuoV4Status(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException, JSONException {
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession();

      try {
         responseObject.put("DUO_V4_AUTH_STATUS", DUOAuthenticator.hasDuoV4Response(session));
      } catch (Exception var6) {
         responseObject.put("eSTATUS", var6.getMessage());
         logger.log(Level.SEVERE, "checkDuoV4Status : Exception - " + var6);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void clearDuoV4Status(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException, JSONException {
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession();

      try {
         DUOAuthenticator.clearDuoV4State(session);
      } catch (Exception var6) {
         responseObject.put("eSTATUS", var6.getMessage());
         logger.log(Level.SEVERE, "clearDuoV4Status : Exception - " + var6);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void ping(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObject = new JSONObject();

      try {
         responseObject.put("sSTATUS", "success");
         responseObject.put("time", System.currentTimeMillis());
      } catch (Exception var5) {
         responseObject.put("eSTATUS", var5.getMessage());
         logger.log(Level.SEVERE, "ping : Exception - " + var5);
      }

      CommonUtil.setResponseJSON(request, response, responseObject);
   }
}
