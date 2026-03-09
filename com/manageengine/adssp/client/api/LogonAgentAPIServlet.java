package com.manageengine.adssp.client.api;

import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.mfa.MFAServlet;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentAPIHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.endpoint.MachineMFAHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler.EnforceLoginPPEScenario;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.login.util.LoginUtil;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mfa.MFAConstants.BlockingModule;
import com.manageengine.adssp.server.mfa.MFAConstants.MFAAccessModule;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.Hashtable;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LogonAgentAPIServlet {
   private static Logger logger = Logger.getLogger(LogonAgentAPIServlet.class.getName());
   private static volatile LogonAgentAPIServlet instance = null;

   public static LogonAgentAPIServlet getInstance() {
      if (instance == null) {
         synchronized (LogonAgentAPIServlet.class) {
            if (instance == null) {
               instance = new LogonAgentAPIServlet();
            }
         }
      }

      return instance;
   }

   public static void generateAccessKey(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      String result = "";

      try {
         String machineName = request.getParameter("machineName");
         String domainName = request.getParameter("domainName");
         String agentVersion = request.getParameter("version");
         String osType = request.getParameter("osType");
         boolean isDomainMachine = request.getParameter("isDomainMachine") != null ? Boolean.parseBoolean(request.getParameter("isDomainMachine")) : true;
         logger.log(
            Level.INFO, "Going to generate Access Key for the machine - " + machineName + " , domainName - " + domainName + ", Agent version - " + agentVersion
         );
         if (!StringUtil.isEmpty(domainName) && !StringUtil.isEmpty(machineName)) {
            String agentId = "";
            if (isDomainMachine) {
               domainName = DomainHandler.getMatchingDomainName(domainName);
               if (DomainHandler.isDomainExist(domainName)) {
                  agentId = LogonAgentAPIHandler.updateAgentComputerDetails(machineName, domainName, agentVersion, osType, agentId);
               } else {
                  logger.log(Level.SEVERE, "LogonAgentAPIServlet :: generateAccessKey : Domain is not available.");
                  result = "DOMAIN_NOT_AVAILABLE";
               }
            } else if (ADSSPPersUtil.isLocalUserFeatureEnabled()) {
               Long osId = 0L;
               if (!StringUtil.isEmpty(request.getParameter("OS_NAME"))) {
                  String osName = request.getParameter("OS_NAME").trim();
                  osId = LogonAgentInstallationHandler.getOsId(osName);
               }

               agentId = LogonAgentAPIHandler.addNonDomainJoinedAgentComputerDetails(machineName, domainName, agentVersion, osType, osId, agentId);
            } else {
               logger.log(Level.SEVERE, "LogonAgentAPIServlet :: generateAccessKey : Local User Settings not enabled.");
               result = "DOMAIN_NOT_AVAILABLE";
            }

            if (!StringUtil.isEmpty(agentId)) {
               JSONObject accessKeyDetails = new JSONObject();
               accessKeyDetails.put("agent_id", agentId);
               accessKeyDetails.put("agent_access_key", LogonAgentUtils.encryptKey(LogonAgentUtils.getAccessKey(agentId)));
               responseObject.put("agent_props", accessKeyDetails);
               result = "success";
            }
         }
      } catch (Exception var15) {
         result = "failure";
         logger.log(Level.SEVERE, "LogonAgentAPIServlet :: getAccessKey : Exception - ", var15.getMessage());
      } finally {
         responseObject.put("result", result);
         CommonUtil.setResponseJSON(response, responseObject.toString());
         logger.log(Level.INFO, "Exiting method: generateAccessKey");
      }
   }

   public void validatePPE(HttpServletRequest request, HttpServletResponse response) throws Exception {
      logger.fine("Entering method: validatePPE");
      JSONObject responseObject = new JSONObject();
      String domainName = request.getParameter("domainName");
      final JSONObject result = LogonAgentAPIHandler.validateUserForPPE(request.getParameter("loginName"), domainName);
      String password = "";
      String status = "failure";
      String statusMsg = "";

      try {
         if ("success".equalsIgnoreCase(result.optString("STATUS"))) {
            final Long policyId = result.getLong("POLICY_ID");
            final String loginName = result.optString("LOGIN_NAME", null);
            logger.log(Level.INFO, String.valueOf(policyId));
            if (request.getParameter("isSSLEnabled") != null) {
               password = request.getParameter("password");
               JSONObject ppeResult = new JSONObject();
               String usageScenario = request.getParameter("pwdVerificationScenario");
               if (usageScenario == null
                  || "CHANGE_PWD".equalsIgnoreCase(usageScenario)
                  || PPEHandler.isForceCpEnabledForUsageScenario(EnforceLoginPPEScenario.MACHINE_LOGIN.getBitValue(), policyId)) {
                  String agentId = request.getHeader("Authorization").split(" ")[1].split(":")[0];
                  password = usageScenario != null ? LogonAgentUtils.getDecryptedText(password, LogonAgentUtils.getAccessKey(agentId)) : password;
                  ppeResult = PPEHandler.getPwdPolicyResultForAgent(password, "", policyId, loginName, request);
                  if ("MACHINE_LOGIN".equalsIgnoreCase(usageScenario) && !ppeResult.getBoolean("pwdCheckResult")) {
                     (new Thread() {
                        @Override
                        public void run() {
                           PPEHandler.enforceCPForMachine(loginName, result.optString("DOMAIN_NAME", ""), result.optString("objectSID", ""), policyId);
                        }
                     }).start();
                  }
               }

               JSONObject checkResult = new JSONObject();
               checkResult.put("HIBPCheckResult", ppeResult.optString("isHIBPSatified", null));
               checkResult.put("PPECheckResult", ppeResult.optString("isPPESatisfied", null));
               checkResult.put("PWDCheckResult", ppeResult.optString("pwdCheckResult", null));
               responseObject.put("ppe_props", checkResult);
               status = "success";
            } else if (request.getParameter("hData") != null) {
               password = SecurityHandler.decryptSecureHashes(request.getParameter("uniqueID"), request.getParameter("hSecKey"), request.getParameter("hData"));
               if (!StringUtil.isEmpty(password)) {
                  JSONObject ppeResult = PPEHandler.getPwdPolicyResultForAgent(password, "", policyId, loginName, request);
                  JSONObject checkResult = new JSONObject();
                  checkResult.put("HIBPCheckResult", ppeResult.optString("isHIBPSatified", null));
                  checkResult.put("PPECheckResult", ppeResult.optString("isPPESatisfied", null));
                  checkResult.put("PWDCheckResult", ppeResult.optString("pwdCheckResult", null));
                  responseObject.put("ppe_props", checkResult);
                  status = "success";
               } else {
                  statusMsg = "INTERNAL_ERROR";
               }
            } else {
               statusMsg = "INTERNAL_ERROR";
            }
         } else {
            statusMsg = result.optString("STATUS_MSG");
         }
      } catch (Exception var17) {
         statusMsg = "EXCEPTION";
         logger.log(Level.SEVERE, "LogonAgentAPIServlet :: validatePPE : Exception - ", var17.getMessage());
      } finally {
         logger.fine("Exiting method: validatePPE");
      }

      responseObject.put("result", status);
      responseObject.put("status_msg", statusMsg);
      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getPasswordPolicy(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      String domainName = request.getParameter("domainName");
      JSONObject result = LogonAgentAPIHandler.validateUserForPPE(request.getParameter("loginName"), domainName);
      String status = "failure";
      String statusMsg = "";

      try {
         logger.log(Level.INFO, "getPwdPolicy :: DomainName :: " + result.optString("DOMAIN_NAME"));
         if ("success".equalsIgnoreCase(result.optString("STATUS"))) {
            Long policyId = result.getLong("POLICY_ID");
            logger.log(Level.INFO, "getPwdPolicy :: POLICYID - " + policyId);
            if (PPEHandler.getPwdPolicyForAgent(policyId) != null) {
               String pwdPolicyDetails = LogonAgentAPIHandler.getCustomTextForPPE(PPEHandler.getPwdPolicyForAgent(policyId), policyId, request)
                  + "||isHIBPEnabled="
                  + PPEHandler.isHIBPEnabled()
                  + "||";
               JSONObject ppeProps = new JSONObject();
               ppeProps.put("PWD_POLICY_DETAILS", pwdPolicyDetails);
               JSONArray ldapValuesArray = new JSONArray();
               if (PPEHandler.extractPwdPolicyValue(pwdPolicyDetails, "PREVENT_CHARS_FRM_NAME_POS_G") != -1
                  && PPEHandler.extractPwdPolicyValue(pwdPolicyDetails, "PREVENT_CHARS_FRM_NAME") != 0) {
                  ldapValuesArray = PPEHandler.getPpeParams(policyId, result.optString("LOGIN_NAME"), "PPE_CONS_CHAR_RULE_LDAP_ATTRIBUTE");
               }

               ppeProps.put("CUSTOM_LDAP_ATTR_VALUES", ldapValuesArray);
               status = "success";
               responseObject.put("ppe_props", ppeProps);
            }
         } else {
            statusMsg = result.optString("STATUS_MSG");
         }
      } catch (Exception var15) {
         statusMsg = "EXCEPTION";
         logger.log(Level.SEVERE, "LogonAgentAPIServlet :: getPwdPolicy : Exception - ", var15.getMessage());
      } finally {
         logger.info("Exiting method: getPasswordPolicy");
      }

      responseObject.put("result", status);
      responseObject.put("status_msg", statusMsg);
      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getPPEDictionaryDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      JSONObject result = LogonAgentAPIHandler.validateUserForPPE(request.getParameter("loginName"), request.getParameter("domainName"));
      String status = "failure";
      String statusMsg = "";

      try {
         logger.log(Level.INFO, "getDictDetails :: Agent is requesting for dictionary");
         if ("success".equalsIgnoreCase(result.optString("STATUS"))) {
            Long policyId = result.optLong("POLICY_ID");
            logger.log(Level.INFO, "getDictDetails :: POLICYID - " + policyId);
            responseObject.put("ppe_props", new JSONObject().put("DICT_DETAILS", LogonAgentAPIHandler.getDictFileForAgent(policyId)));
            status = "success";
         } else {
            statusMsg = result.optString("STATUS_MSG");
         }
      } catch (Exception var11) {
         statusMsg = "EXCEPTION";
         logger.log(Level.SEVERE, "LogonAgentAPIServlet :: getDictDetails : Exception - ", var11.getMessage());
      } finally {
         logger.info("Exiting method: getPPEDictionaryDetails");
      }

      responseObject.put("result", status);
      responseObject.put("status_msg", statusMsg);
      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getEncryptionKey(HttpServletRequest request, HttpServletResponse response) throws Exception {
      logger.fine("Entering method: getEncryptionKey");
      JSONObject responseObject = new JSONObject();
      String result = "failure";
      String statusMsg = "";

      try {
         JSONObject encrypDetails = SecurityHandler.generateServerRSAKey();
         String encryptedAgentUID = request.getParameter("encryptedUID");
         String agentPublicKey = request.getParameter("APUB");
         String encryptedUIDHash = SecurityHandler.getEncryptedRSAText(encryptedAgentUID, encrypDetails.optString("PRIVATE_KEY"), 1);
         String encryptedServerPublicKey = SecurityHandler.getEncryptedRSAText(encrypDetails.optString("PUBLIC_KEY"), agentPublicKey, 0);
         responseObject.put("UNIQUE_ID", encrypDetails.optString("UNIQUE_ID"));
         responseObject.put("encryptedUIDHash", encryptedUIDHash);
         responseObject.put("encryptedServerPublicKey", encryptedServerPublicKey);
         result = "success";
      } catch (Exception var14) {
         statusMsg = "EXCEPTION";
         logger.log(Level.SEVERE, "LogonAgentAPIServlet :: getDictDetails : Exception - ", var14.getMessage());
      } finally {
         logger.fine("Exiting method: getEncryptionKey");
      }

      responseObject.put("result", result);
      responseObject.put("status_msg", statusMsg);
      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void loadwebclient(HttpServletRequest request, HttpServletResponse response) throws Exception {
      logger.fine("Inside method: loadWebClient");
      HttpSession session = request.getSession();
      Locale locale = ResourceBundleMgr.getInstance().getUserLocale(request);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(locale);
      String errMsg = "";
      boolean showFakeMFA = false;
      if (MFAUtil.isNewSystemMFARequest(request, session)) {
         String login_status = "TWO_FACTOR";
         LogonAgentUtils.setSystemMFASession(request, session);
         String machineName = (String)session.getAttribute("machineName");
         Boolean isLocalUser = request.getParameter("domainName").equalsIgnoreCase(machineName);
         String loginName = request.getParameter("userName");
         String domainName = isLocalUser ? "localusers.domain" : request.getParameter("domainName");
         String password = !StringUtil.isEmpty(request.getParameter("password")) ? request.getParameter("password") : "";
         if (!StringUtil.isEmpty(loginName) && !StringUtil.isEmpty(domainName)) {
            new StringBuilder().append(loginName).append("@").append(domainName).toString();
         } else {
            String var10000 = "";
         }

         if (loginName.contains("@") || loginName.contains("\\")) {
            Hashtable h = UserUtil.getUserNameAndDomainName(loginName, domainName);
            loginName = (String)h.get("userName");
            domainName = (String)h.get("domainName");
            if (loginName.contains("@")) {
               int atIndex = loginName.indexOf("@");
               domainName = loginName.substring(atIndex + 1);
               loginName = loginName.substring(0, atIndex);
            }
         }

         domainName = DomainHandler.getMatchingDomainName(domainName);
         loginName = loginName.toLowerCase();
         session.setAttribute("IS_LOCAL_USER_MFA", isLocalUser);
         request.setAttribute("LOGIN_NAME", loginName);
         request.setAttribute("DOMAIN_NAME", domainName);
         session.setAttribute("DOMAIN_NAME", domainName);
         session.setAttribute("LOGIN_NAME", loginName);
         session.setAttribute("USER_SID", isLocalUser && request.getParameter("userSID") != null ? request.getParameter("userSID") : "");
         boolean isMachineMFAEnforced = false;
         if (!StringUtil.isEmpty(machineName)) {
            isMachineMFAEnforced = MachineMFAHandler.isEnforced(LogonAgentAPIHandler.getCurrentAgentId());
         }

         boolean isMFAModuleLicensed = LicenseManager.getInstance().isModuleLicensed("ENDPOINT_MFA");
         if (!isMFAModuleLicensed
            || !isLocalUser && PolicyHandler.isUserRestricted(UserUtil.getReqUserAttribute(loginName, domainName, "OBJECT_GUID")) && isMachineMFAEnforced) {
            request.setAttribute("ERROR_TYPE", "adssp.configuration.mfa.computer.error.mfa_not_configured_title");
            request.setAttribute("ERROR_MSG", MFAUtil.processMFAResult("ACCOUNT_RESTRICTED", rb));
            request.setAttribute("ON_CLICK_FUNC", LogonAgentAPIHandler.getMFAResultFunction(session));
            session.invalidate();
            request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
            return;
         }

         Hashtable userDetails = new Hashtable();
         boolean isUserEnumerationEnabled = ADSSPPersUtil.isUserEnumerationEnabled();
         logger.log(Level.INFO, "Prevent UserEnumeration Enabled Status :: " + isUserEnumerationEnabled);
         if (!isLocalUser) {
            try {
               userDetails = ADMPADAuthenticator.isValidDomainUser(loginName, domainName);
            } catch (LoginException var44) {
               errMsg = var44.getMessage();
               if ((!errMsg.equalsIgnoreCase("USER_NOT_FOUND") || !isUserEnumerationEnabled)
                  && !errMsg.equalsIgnoreCase("adssp.login.common.error.permission_denied")
                  && (
                     !errMsg.equalsIgnoreCase("adssp.login.common.error.permission_denied_restrict")
                        || !isUserEnumerationEnabled
                        || !ADSSPPersUtil.isUserEnumerationForced()
                  )) {
                  request.setAttribute("ERROR_TYPE", "adssp.configuration.mfa.computer.error.mfa_ad_unreach_err_title");
                  request.setAttribute("ERROR_MSG", MFAUtil.processMFAResult("AD_UNREACHABLE", rb));
                  request.setAttribute("ON_CLICK_FUNC", LogonAgentAPIHandler.getMFAResultFunction(session));
                  session.invalidate();
                  request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
                  return;
               }

               logger.log(Level.INFO, "set FakeMFA :: true");
               showFakeMFA = true;
            }

            if (userDetails.get("eSTATUS") != null && !showFakeMFA) {
               logger.log(Level.INFO, "Error While getting the Policy Details :: " + userDetails.get("eSTATUS"));
               request.setAttribute("SYSTEM_MFA_RESULT", "FAILURE");
               request.setAttribute("SYSTEM_MFA_ERROR_MSG", (String)userDetails.get("eSTATUS"));
               request.getRequestDispatcher("/MachineMFAResponse.cc").forward(request, response);
               return;
            }
         }

         String agentId = LogonAgentAPIHandler.getCurrentAgentId();
         Boolean isOfflineMfaEnabled = session.getAttribute("isOfflineMfaEnabled") != null ? (Boolean)session.getAttribute("isOfflineMfaEnabled") : false;
         if (showFakeMFA) {
            request.setAttribute("ERROR_TYPE", "adssp.configuration.mfa.computer.error.mfa_not_configured_title");
            request.setAttribute("ERROR_MSG", "adssp.configuration.mfa.computer.error.mfa_not_configured");
            request.setAttribute("ON_CLICK_FUNC", LogonAgentAPIHandler.getMFAResultFunction(session));
            session.invalidate();
            request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
            return;
         }

         JSONObject requestObject = new JSONObject();
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         MFAServlet.getInstance().parseRequest(request, requestObject);
         String no_of_factor_name = "SYSTEM_MFA_NO_OF_FACTORS";
         Long userLoginId = UserUtil.getLoginId(loginName, domainName);
         userLoginId = userLoginId != null ? userLoginId : 0L;
         session.setAttribute("ADMP_SESSION_LOGIN_ID", userLoginId);
         final Long policyId = isLocalUser ? PolicyHandler.getLocalUserPolicyID() : (Long)userDetails.get("policyId");
         session.setAttribute("POLICY_ID", policyId);
         JSONArray tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGON", "MACHINE", true);
         String typeOfOS = MFAUtil.getSystemMFATypeFromSession(session);
         String version = requestObject.optString("version", null);
         if (tfaAuthDetails.length() > 0) {
            JSONArray enrollmentModules = new JSONArray();
            JSONObject enrollmodule = new JSONObject();
            JSONObject colValues = MFAUtil.getRequiredPCValues(
               policyId,
               new JSONArray()
                  .put(no_of_factor_name)
                  .put("SYSTEM_MFA_SESSION_EXPIRY_TIME")
                  .put("SYSTEM_MFA_SESSION_EXPIRY")
                  .put("HIDE_CAPTCHA")
                  .put("SYSTEM_MFA_UNENROLLED_ACTION")
                  .put("SYSTEM_MFA_PARTIAL_ENROLL_ACTION")
                  .put("SKIP_CHOOSE_RECIPIENT"),
               "SSPSecurity"
            );
            int noOfFactors = colValues.optInt(no_of_factor_name, 1);
            String sessionExpiryTime = colValues.get("SYSTEM_MFA_SESSION_EXPIRY").equals("1") ? (String)colValues.get("SYSTEM_MFA_SESSION_EXPIRY_TIME") : "-1";
            enrollmodule.put("NO_OF_FACTORS", noOfFactors);
            enrollmodule.put("MODULE_ID", MFAAccessModule.MACHINE_LOGIN_MODULE_ID);
            enrollmodule.put("AUTH_DETAILS", tfaAuthDetails);

            try {
               MFAUtil.handleLogonAgentCompatibilityForEnrollmentModule(typeOfOS, version, MachineMFAHandler.MACHINE_MFA_SUPPORTED_AUTHS_MAP, enrollmodule);
            } catch (ADSSPException var43) {
               request.setAttribute("ERROR_TYPE", "adssp.reports.audit.licensedusers.statmsg_not_enrolled_user");
               request.setAttribute("ERROR_MSG", "adssp.login.common.error.partially_enrolled_unsupported_authenticator");
               request.setAttribute("ON_CLICK_FUNC", LogonAgentAPIHandler.getMFAResultFunction(session));
               String userName = (String)session.getAttribute("LOGIN_NAME");
               String userDomainName = (String)session.getAttribute("DOMAIN_NAME");
               if (!StringUtil.isEmpty(userName) && !StringUtil.isEmpty(userDomainName)) {
                  String auditType = MFAUtil.getSystemMFAAuditType(session);
                  String auditMsg = "adssp.login.common.error.partially_enrolled_unsupported_authenticator";
                  AuditAPI.getInstance()
                     .addUserAttemptsAuditLog(
                        com.manageengine.adssp.server.util.CommonUtil.getIPAddress(request),
                        LogonAgentAPIHandler.getAccessMode(session),
                        userName,
                        userDomainName,
                        auditType,
                        auditMsg,
                        -1,
                        (Long)session.getAttribute("POLICY_ID")
                     );
               } else {
                  logger.log(
                     Level.INFO, "Unable to add user attempts audit log for unsupported authenticator enrollment module. User name or domain name is null."
                  );
               }

               session.invalidate();
               request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
               return;
            }

            enrollmentModules.put(enrollmodule);
            if (isOfflineMfaEnabled) {
               JSONArray offlineMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "OFFLINE_LOGIN", "MACHINE", true);
               if (offlineMfaAuthDetails.length() > 0) {
                  JSONObject offlineEnrollmodule = new JSONObject();
                  int offlineNoOfFactors = Integer.parseInt(MFAUtil.getRequiredPCValue(policyId, "NO_OF_FACTORS", "SSPOfflineMFASettings"));
                  offlineEnrollmodule.put("NO_OF_FACTORS", offlineNoOfFactors);
                  offlineEnrollmodule.put("MODULE_ID", MFAAccessModule.OFFLINE_LOGIN_MODULE_ID);
                  offlineEnrollmodule.put("AUTH_DETAILS", offlineMfaAuthDetails);

                  try {
                     MFAUtil.handleLogonAgentCompatibilityForEnrollmentModule(
                        typeOfOS, version, MachineMFAHandler.OFFLINE_MFA_SUPPORTED_AUTHS_MAP, offlineEnrollmodule
                     );
                  } catch (ADSSPException var42) {
                     request.setAttribute("ERROR_TYPE", "adssp.reports.audit.licensedusers.statmsg_not_enrolled_user");
                     request.setAttribute("ERROR_MSG", "adssp.login.common.error.partially_enrolled_unsupported_authenticator");
                     request.setAttribute("ON_CLICK_FUNC", LogonAgentAPIHandler.getMFAResultFunction(session));
                     String userName = (String)session.getAttribute("LOGIN_NAME");
                     String userDomainName = (String)session.getAttribute("DOMAIN_NAME");
                     if (!StringUtil.isEmpty(userName) && !StringUtil.isEmpty(userDomainName)) {
                        String auditType = MFAUtil.getSystemMFAAuditType(session);
                        String auditMsg = "adssp.login.common.error.partially_enrolled_unsupported_authenticator";
                        AuditAPI.getInstance()
                           .addUserAttemptsAuditLog(
                              com.manageengine.adssp.server.util.CommonUtil.getIPAddress(request),
                              LogonAgentAPIHandler.getAccessMode(session),
                              userName,
                              userDomainName,
                              auditType,
                              auditMsg,
                              -1,
                              (Long)session.getAttribute("POLICY_ID")
                           );
                     } else {
                        logger.log(
                           Level.INFO,
                           "Unable to add user attempts audit log for unsupported authenticator enrollment module. User name or domain name is null."
                        );
                     }

                     session.invalidate();
                     request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
                     return;
                  }

                  enrollmentModules.put(offlineEnrollmodule);
               }
            }

            requestObject.put("ENROLL_MODULES", enrollmentModules);
            requestObject.put("UNSUPPORTED_ENROLL_METHODS", new JSONArray().put(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID));
            EnrollmentToken enrollmentToken = new EnrollmentToken(userLoginId, policyId, requestObject);
            session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
            session.setAttribute("MFA_PROPS", null);
            int systemMFAUnEnrolledAction = colValues.optInt("SYSTEM_MFA_UNENROLLED_ACTION");
            int systemMFAPartialEnrollAction = colValues.optInt("SYSTEM_MFA_PARTIAL_ENROLL_ACTION");
            Boolean isUserPartiallyEnrolled = systemMFAPartialEnrollAction != 0 && enrollmentToken.isPartiallyEnrolled() && !enrollmentToken.isEnrolled();
            Boolean isEnrollmentAllowed = enrollmentToken.isAbleToEnroll()
               && !StringUtil.isEmpty(loginName)
               && (!StringUtil.isEmpty(password) || isLocalUser)
               && !StringUtil.isEmpty(domainName);
            isEnrollmentAllowed = isEnrollmentAllowed && (isUserPartiallyEnrolled ? systemMFAPartialEnrollAction == 3 : systemMFAUnEnrolledAction == 3);
            if (!enrollmentToken.isEnrolled()) {
               if (isEnrollmentAllowed) {
                  session.setAttribute("IS_SYSTEM_MFA_ENROLLMENT", true);
               } else {
                  if (isEnrollmentAllowed || !isUserEnumerationEnabled || !ADSSPPersUtil.isUserEnumerationForced()) {
                     request.setAttribute("ERROR_TYPE", "adssp.reports.audit.licensedusers.statmsg_not_enrolled_user");
                     request.setAttribute("ERROR_MSG", "adssp.login.system_mfa.tfa_not_configured");
                     request.setAttribute("ON_CLICK_FUNC", LogonAgentAPIHandler.getMFAResultFunction(session));
                     String userName = (String)session.getAttribute("LOGIN_NAME");
                     String userDomainName = (String)session.getAttribute("DOMAIN_NAME");
                     if (!StringUtil.isEmpty(userName) && !StringUtil.isEmpty(userDomainName)) {
                        String auditType = MFAUtil.getSystemMFAAuditType(session);
                        String auditMsg = "adssp.reports.audit_report.user_attempts.error.mfa_notenrolled";
                        AuditAPI.getInstance()
                           .addUserAttemptsAuditLog(
                              com.manageengine.adssp.server.util.CommonUtil.getIPAddress(request),
                              LogonAgentAPIHandler.getAccessMode(session),
                              userName,
                              userDomainName,
                              auditType,
                              auditMsg,
                              -1,
                              (Long)session.getAttribute("POLICY_ID")
                           );
                     } else {
                        logger.log(
                           Level.INFO,
                           "Unable to add user attempts audit log for unsupported authenticator enrollment module. User name or domain name is null."
                        );
                     }

                     session.invalidate();
                     request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
                     return;
                  }

                  logger.log(Level.INFO, "User is Not Enrolled/Partially Enrolled and the account is denied for Enrollment Action, set FakeMFA :: true");
                  showFakeMFA = true;
               }
            }

            if ((enrollmentToken.isEnrolled() || enrollmentToken.isPartiallyEnrolled() || !isEnrollmentAllowed) && !showFakeMFA) {
               final Long userId = userLoginId;
               (new Thread() {
                  @Override
                  public void run() {
                     try {
                        EnrollmentHandler.getProductEnrollmentToken(userId, policyId, new JSONObject());
                     } catch (Exception var2) {
                        LogonAgentAPIServlet.logger.log(Level.SEVERE, "Error Updating the user enrollment status :: Exception - " + var2.getMessage());
                     }
                  }
               }).start();
            }

            Boolean isModuleEnabled = MFAUtil.isModuleEnabled(policyId, BlockingModule.EPMACHINE_MFA.getBitValue());
            session.setAttribute("IS_MODULE_BLOCKING_ENABLED", isModuleEnabled);
            session.setAttribute("BLOCKING_MODULE_TYPE", BlockingModule.EPMACHINE_MFA.getBitValue());
            if (enrollmentToken.isPartiallyEnrolled() && !showFakeMFA) {
               requestObject.put("POLICY_ID", policyId);
               requestObject.put("MFA_NO_OF_FACTORS", noOfFactors);
               requestObject.put("ERROR_API", request.getContextPath() + "/MachineMFAResponse.cc");
               requestObject.put("REDIRECT_TO", request.getContextPath() + "/MachineMFAResponse.cc");
               requestObject.put("machineDomainName", (String)session.getAttribute("machineDomainName"));
               requestObject.put("machineName", (String)session.getAttribute("machineName"));
               JSONObject mfaProps = LogonAgentAPIHandler.getMachineMFAProps(enrollmentToken, requestObject, colValues);
               mfaProps.put("IS_REDIRECT", !Boolean.valueOf(String.valueOf(session.getAttribute("IS_SYSTEM_MFA_ENROLLMENT"))));
               session.setAttribute("MFA_CLIENT_PROPS", mfaProps);
               session.setAttribute("PSS_OPERATION", "TWOFACTOR");
               session.setAttribute("SESSION_EXPIRY_TIME", sessionExpiryTime);
               login_status = "TWO_FACTOR";
            } else {
               if (isEnrollmentAllowed) {
                  JSONObject authResult = new JSONObject();
                  LoginUtil.authenticate(enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), password, authResult);
                  if (authResult.optString("STATUS").equals("SUCCESS")) {
                     enrollmentToken.setEnrollAllowed(true);
                     session.setAttribute("SESSION_EXPIRY_TIME", sessionExpiryTime);
                     session.setAttribute("IS_PASSWORD_VERIFIED_FOR_ENROLLMENT", true);
                     session.setAttribute("PSS_OPERATION", "enrollment");
                     if (isOfflineMfaEnabled && agentId != null) {
                        session.setAttribute("CURRENT_LOGON_AGENT_ID", agentId);
                     }

                     response.sendRedirect(request.getContextPath() + "/accounts/authVerify?operation=enrollment&isGina=true");
                     return;
                  }

                  logger.log(
                     Level.INFO, "AD authentication failed for the user ::" + enrollmentToken.getLoginName() + " domain::" + enrollmentToken.getDomainName()
                  );
                  if (Boolean.valueOf(ADSSPPersUtil.getSyMParameter("DENY_LOGIN_MACHINE_MFA_ENROLLMENT_CREDENTIALS_MISMATCH"))) {
                     logger.log(Level.INFO, "Deny the system login eventhough AD auth failed");
                     request.setAttribute("ERROR_TYPE", "adssp.reports.audit.licensedusers.statmsg_not_enrolled_user");
                     request.setAttribute("ERROR_MSG", "adssp.login.system_mfa.tfa_not_configured");
                     request.setAttribute("ON_CLICK_FUNC", LogonAgentAPIHandler.getMFAResultFunction(session));
                     session.invalidate();
                     request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
                     return;
                  }

                  logger.log(Level.INFO, "Allow the system login eventhough AD auth failed");
                  String sysMfaKey = (String)session.getAttribute("SYSTEM_MFA_KEY");
                  request.setAttribute("SYSTEM_MFA_RESULT", "SUCCESS");
                  request.setAttribute("SYSTEM_MFA_KEY", sysMfaKey);
                  request.setAttribute("SYSTEM_MFA_ERROR_MSG", login_status);
                  request.getRequestDispatcher("/MachineMFAResponse.cc").forward(request, response);
                  return;
               }

               if (!showFakeMFA) {
                  request.setAttribute("ERROR_TYPE", "adssp.reports.audit.licensedusers.statmsg_not_enrolled_user");
                  request.setAttribute("ERROR_MSG", "adssp.login.system_mfa.tfa_not_configured");
                  request.setAttribute("ON_CLICK_FUNC", LogonAgentAPIHandler.getMFAResultFunction(session));
                  session.invalidate();
                  request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
                  return;
               }
            }
         } else {
            if (!isUserEnumerationEnabled || !ADSSPPersUtil.isUserEnumerationForced()) {
               if (isMachineMFAEnforced) {
                  logger.log(Level.INFO, "Machine MFA Enforced and MFA not configured for user account, denying System Login");
                  request.setAttribute("ERROR_TYPE", "adssp.configuration.mfa.computer.error.mfa_not_configured_title");
                  request.setAttribute("ERROR_MSG", MFAUtil.processMFAResult("MFA_NOT_CONFIGURED", rb));
                  request.setAttribute("ON_CLICK_FUNC", LogonAgentAPIHandler.getMFAResultFunction(session));
                  session.invalidate();
                  request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
                  return;
               }

               logger.log(Level.INFO, "Allow the system login ,account is not configured for Multi-Factor Authentication.");
               String sysMfaKey = (String)session.getAttribute("SYSTEM_MFA_KEY");
               request.setAttribute("SYSTEM_MFA_RESULT", "SUCCESS");
               request.setAttribute("SYSTEM_MFA_KEY", sysMfaKey);
               request.setAttribute("SYSTEM_MFA_ERROR_MSG", login_status);
               request.getRequestDispatcher("/MachineMFAResponse.cc").forward(request, response);
               return;
            }

            logger.log(Level.INFO, "User is not configured for Multi-Factor Authentication, set FakeMFA :: true");
            showFakeMFA = true;
         }

         if (!"TWO_FACTOR".equals(login_status) && !showFakeMFA) {
            session.invalidate();
            request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
         } else {
            if (showFakeMFA) {
               logger.log(Level.INFO, "Constructing Fake MFA Props Start");
               requestObject = new JSONObject();
               no_of_factor_name = (String)request.getAttribute("LOGIN_NAME");
               requestObject.put("DOMAIN_USER_NAME", no_of_factor_name);
               requestObject.put("SELECTED_DOMAIN", request.getAttribute("DECODED_DOMAIN_NAME"));
               requestObject.put("SESSION", session);
               session.setAttribute("PSS_OPERATION", "TWOFACTOR");
               MFAController.constructMFAPropsForInvalidUser(requestObject);
               session.setAttribute("MFA_CLIENT_PROPS", new JSONObject());
               String auditMsg = "adssp.reports.audit_report.user_attempts.error.invalid_not_enrolled";
               if (errMsg.equalsIgnoreCase("USER_NOT_FOUND")) {
                  auditMsg = "adssp.account.common.invalid.user";
               }

               String auditType = MFAUtil.getSystemMFAAuditType(session);
               AuditAPI.getInstance()
                  .addUserAttemptsAuditLog(
                     com.manageengine.adssp.server.util.CommonUtil.getIPAddress(request),
                     LogonAgentAPIHandler.getAccessMode(session),
                     no_of_factor_name,
                     (String)request.getAttribute("DOMAIN_NAME"),
                     auditType,
                     auditMsg,
                     -1,
                     (Long)session.getAttribute("POLICY_ID")
                  );
               logger.log(Level.INFO, "Constructing Fake MFA Props End");
            }

            if (isOfflineMfaEnabled && agentId != null) {
               session.setAttribute("CURRENT_LOGON_AGENT_ID", agentId);
            }

            response.sendRedirect(request.getContextPath() + "/accounts/authVerify?operation=twoFactor&isGina=true");
         }
      } else {
         session.invalidate();
         request.getRequestDispatcher("/jsp/endpoint/Error.jsp").forward(request, response);
      }
   }

   public void updateStatus(HttpServletRequest request, HttpServletResponse response) throws Exception {
      logger.fine("Entering method: updateStatus");
      String status = request.getParameter("status");
      String machineName = request.getParameter("machineName");
      String domainName = request.getParameter("domainName");
      String result = "failure";
      JSONObject responseObject = new JSONObject();

      try {
         if (!StringUtil.isEmpty(domainName)) {
            domainName = DomainHandler.getMatchingDomainName(domainName);
         }

         if (status.equals("uninstall")) {
            result = LogonAgentAPIHandler.removeAgentComputerDetails(LogonAgentAPIHandler.getCurrentAgentId()) ? "success" : "failure";
            logger.log(
               Level.INFO,
               "updateStatus :: Going to remove the Agent details from AgentComputerDetails - machineName :"
                  + machineName
                  + " and domainName: "
                  + domainName
                  + " Status:"
                  + result
            );
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "updateStatus :: Exception - " + var12.getMessage());
      } finally {
         logger.fine("Exiting method: updateStatus");
      }

      responseObject.put("result", result);
      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void doMFAPreAuth(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         logger.fine("Entering method: doMFAPreAuth");
         MFAServlet.getInstance().doPreAuth(request, response);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "doMFAPreAuth :: Exception - " + var7.getMessage());
      } finally {
         logger.fine("Exiting method: doMFAPreAuth");
      }
   }

   public void addOfflineEnrollment(HttpServletRequest request, HttpServletResponse response) throws Exception {
      logger.fine("Entering method: addOfflineEnrollment");
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession(false);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONObject mfaClientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
      JSONObject enrollmentStatus = (JSONObject)session.getAttribute("ENROLLMENT_STATUS");
      Boolean isPasswordVerified = session.getAttribute("IS_PASSWORD_VERIFIED_FOR_ENROLLMENT") != null
         ? (Boolean)session.getAttribute("IS_PASSWORD_VERIFIED_FOR_ENROLLMENT")
         : false;
      if ((MFAUtil.hasWinTFASession(session) || MFAUtil.hasMacTFASession(session))
         && (
            mfaClientProps != null && mfaClientProps.has("MFA_STATUS") && mfaClientProps.optJSONObject("MFA_STATUS").optString("STATUS").equals("SUCCESS")
               || enrollmentStatus != null && enrollmentStatus.optString("STATUS").equals("SUCCESS") && isPasswordVerified
         )) {
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         Long userLoginId = enrollmentToken.getLoginId();
         if (userLoginId != null) {
            String userSID = session.getAttribute("USER_SID") != null ? (String)session.getAttribute("USER_SID") : "";
            OfflineMFAHandler.addEnrollment(userLoginId, (String)session.getAttribute("CURRENT_LOGON_AGENT_ID"), userSID);
            responseObject.put("IS_ENROLLED", true);
            responseObject.put(
               "ACCESS_TOKEN", OfflineMFAHandler.generateUserEnrollmentAccessToken(userLoginId, (String)session.getAttribute("CURRENT_LOGON_AGENT_ID"))
            );
         } else {
            logger.log(Level.SEVERE, "LogonAgentAPIServlet :: addEnrollmentData : unauthorized access, cannot find logged user id");
            responseObject.put("eStatus", rb.getString("adssp.mfa.endpoint.api.status_msg.invalid_authorization"));
         }
      } else {
         logger.log(
            Level.SEVERE,
            "LogonAgentAPIServlet :: addEnrollmentData : cannot add offline devices without authorization because either MFAStatus is "
               + mfaClientProps.optJSONObject("MFA_STATUS").optString("STATUS")
               + " or Enrollment Status is "
               + enrollmentStatus.optString("STATUS")
         );
         responseObject.put("eStatus", rb.getString("adssp.mfa.endpoint.api.status_msg.invalid_authorization"));
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
      logger.fine("Exiting method: addOfflineEnrollment");
   }

   public void getOfflineEnrollment(HttpServletRequest request, HttpServletResponse response) throws Exception {
      logger.info("Entering method: getOfflineEnrollment");
      JSONObject responseObject = new JSONObject();
      long startTime = System.currentTimeMillis();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(new Locale("en", "US"));

      try {
         String agentId = LogonAgentAPIHandler.getCurrentAgentId();
         String accessToken = request.getParameter("DATA_ACCESS_TOKEN");
         Boolean isValidRequest = false;
         if (!StringUtil.isEmpty(accessToken)) {
            Long loginId = OfflineMFAHandler.validateDataAccessToken(agentId, accessToken);
            if (loginId != null) {
               JSONObject userProps = new JSONObject();
               UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"NAME", "DOMAINNAME"}, userProps);
               userProps.put("LOGIN_ID", loginId);
               JSONObject userData = OfflineMFAHandler.getEnrollmentData(userProps, agentId, rb);
               if (userData != null) {
                  responseObject.put("OFFLINE_MFA_DATA", userData);
                  OfflineMFAHandler.updateLastSyncedTime(loginId, agentId);
               }

               isValidRequest = true;
            } else {
               String errorMsg = MFAUtil.getMFAErrorCode("DATA_ACCESS_TOKEN_EXPIRED") + "-" + rb.getString(MFAUtil.getMFAErrorMsg("DATA_ACCESS_TOKEN_EXPIRED"));
               responseObject.put("INTERNAL_ERROR", errorMsg);
               logger.log(Level.SEVERE, "LogonAgentAPIServlet :: getOfflineEnrollment : user access token is invalid or expired");
            }
         } else {
            isValidRequest = true;
            logger.log(Level.SEVERE, "LogonAgentAPIServlet :: getOfflineEnrollment : user access token is not present in the request");
         }

         JSONArray enrolledUsersList = OfflineMFAHandler.getEnrolledUserList(agentId);
         if (enrolledUsersList != null && isValidRequest) {
            responseObject.put("ENROLLED_USERS_LIST", enrolledUsersList);
         }
      } catch (Exception var16) {
         String errorMsg = MFAUtil.getMFAErrorCode("UNEXPECTED_ERROR") + "-" + rb.getString(MFAUtil.getMFAErrorMsg("UNEXPECTED_ERROR"));
         responseObject.put("INTERNAL_ERROR", errorMsg);
         logger.log(Level.SEVERE, "LogonAgentAPIServlet :: getOfflineEnrollment : Exception - ", (Throwable)var16);
      } finally {
         logger.log(Level.INFO, "LogonAgentAPIServlet :: getOfflineEnrollment : Total time taken [ms]: " + (System.currentTimeMillis() - startTime));
         CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }
}
