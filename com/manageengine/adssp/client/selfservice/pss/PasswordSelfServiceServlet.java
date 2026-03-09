package com.manageengine.adssp.client.selfservice.pss;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.selfservice.ChangePasswordServlet;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.api.session.SessionFactory;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.mfa.AuthFactorToken;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mfa.RedirectException;
import com.manageengine.adssp.server.mfa.MFAConstants.MFAAccessModule;
import com.manageengine.adssp.server.mfa.api.MFAAPIController;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants.SecureQRState;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceController;
import com.manageengine.adssp.server.selfservice.securelink.SecureLinkHandler;
import com.manageengine.adssp.server.selfservice.securelink.SendSecureLink;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class PasswordSelfServiceServlet extends HttpServlet {
   private static Logger logger = Logger.getLogger(PasswordSelfServiceServlet.class.getName());
   private static volatile PasswordSelfServiceServlet instance = null;
   String[] customLayoutTexts = new String[]{
      "url-reset-header",
      "url-reset-footer",
      "url-unlock-header",
      "url-unlock-footer",
      "url-validateuser-header",
      "url-validateuser-footer",
      "url-resetpassword-header",
      "url-resetpassword-footer",
      "url-unlockaccount-header",
      "url-unlockaccount-footer",
      "url-resetresult-header",
      "url-resetresult-footer"
   };

   public static PasswordSelfServiceServlet getInstance() {
      if (instance == null) {
         synchronized (PasswordSelfServiceServlet.class) {
            if (instance == null) {
               instance = new PasswordSelfServiceServlet();
            }
         }
      }

      return instance;
   }

   public void initApplication(HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();
      String operation = (String)session.getAttribute("PSS_OPERATION");
      Boolean isLoadediniFrame = request.getParameter("IS_SUBFRAME_REQUEST") != null ? Boolean.valueOf(request.getParameter("IS_SUBFRAME_REQUEST")) : false;
      session.setAttribute("IS_SUBFRAME_REQUEST", isLoadediniFrame);
      if (operation == null) {
         operation = "";
      }

      if (operation.equalsIgnoreCase("reset") || operation.equalsIgnoreCase("unlock")) {
         request.getRequestDispatcher("/ServletAPI/accounts/selfservice?init=true").forward(request, response);
      } else if (operation.equalsIgnoreCase("twoFactor")) {
         request.getRequestDispatcher("/ServletAPI/accounts/mfa?init=true").forward(request, response);
      } else if (operation.equalsIgnoreCase("enrollment")) {
         request.getRequestDispatcher("/ServletAPI/accounts/enrollment").forward(request, response);
      } else if (operation.equalsIgnoreCase("umcp")) {
         ChangePasswordServlet.getInstance().getChangePasswordProps(request, response);
      } else if (operation.equalsIgnoreCase("disclaimer")) {
         this.processDisclaimerRequest(request, response);
      } else {
         String isGina = request.getParameter("isGina");
         if (isGina == null) {
            isGina = "false";
         }

         String url = request.getContextPath() + (isGina.equalsIgnoreCase("true") ? "/AccountSession.cc?isGina=yes" : "/authorization.do");
         JSONObject responseObject = new JSONObject();
         responseObject.put("LOAD", "N/A");
         responseObject.put("REPLACE_LOCATION", url);
         session.invalidate();
         CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }

   public JSONObject getPSSProps(HttpServletRequest request) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         this.parseRequest(request, requestObject);
         PasswordSelfServiceController.getEnterUserPageDetails(requestObject, responseObject);
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return responseObject;
   }

   public void validateUser(HttpServletRequest request, HttpServletResponse response, JSONObject requestObject, JSONObject responseObject) throws Exception {
      String pssError = "";

      try {
         HttpSession session = request.getSession();
         if (request.getSession().getAttribute("PSS_PROPS") != null) {
            String digest = (String)session.getAttribute("SIMPLE_CAPCHA_SESSION_KEY");
            session.invalidate();
            session = request.getSession();
            session.setAttribute("SIMPLE_CAPCHA_SESSION_KEY", digest);
            requestObject.put("SESSION", request.getSession());
         }

         session.setAttribute("PSS_OPERATION", requestObject.optString("OPERATION"));
         session.setAttribute("IS_GINA", false);
         PasswordSelfServiceController.getPSSProps(requestObject, responseObject);
         PasswordSelfServiceController.doSelfService(request, requestObject, responseObject);
         session = request.getSession();
         if (session.getAttribute("PSS_ERROR") != null) {
            pssError = (String)session.getAttribute("PSS_ERROR");
         }
      } catch (Exception var8) {
         if (!(var8 instanceof RedirectException) && !var8.getMessage().equalsIgnoreCase("REDIRECT_TO_MFA")) {
            var8.printStackTrace();
            pssError = var8.getMessage();
         }
      }

      if (pssError != null && pssError.length() > 0) {
         if (pssError.equalsIgnoreCase("adssp.reset_unlock.accounts.username.error_invalid_not_enrolled")) {
            pssError = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
         }

         request.getSession().setAttribute("SELF_SERVICE_ERROR", true);
         request.getSession().setAttribute("SELF_SERVICE_ERROR_MESSAGE", pssError);
         if (requestObject.has("isFromEndUserPage")) {
            response.sendRedirect(request.getContextPath() + "/showLogin.cc?action=authenticationFailed&logoutFromSSO=true");
         } else if (!requestObject.optBoolean("IS_NATIVE_APP")) {
            response.sendRedirect(request.getContextPath() + "/adminLogin.cc");
         }
      } else if (requestObject.has("isFromEndUserPage")) {
         response.sendRedirect(request.getContextPath() + "/showLogin.cc?action=redirectToMFA&logoutFromSSO=true");
      } else {
         if (requestObject.optBoolean("IS_NATIVE_APP")) {
            throw new Exception("REDIRECT_TO_MFA");
         }

         response.sendRedirect(request.getContextPath() + "/accounts/authVerify?operation=" + request.getSession().getAttribute("PSS_OPERATION"));
      }
   }

   public void doAction(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         Boolean isGina = (Boolean)request.getSession().getAttribute("IS_GINA");
         String moduleName = isGina != null && isGina ? "WinLogonExtension" : "PasswordSelfService";
         if (!LicenseManager.getInstance().isModuleLicensed(moduleName)) {
            logger.log(Level.WARNING, "Module Not Licensed");
            if (MobileUtil.isMobileRequest(request)) {
               response.sendRedirect(request.getContextPath() + "/LicenseError.cc");
               return;
            }

            if (MobileUtil.isNativeApp(request)) {
               responseObject.put("eStatus", "adssp.login.freetool.domain_user_login");
               return;
            }

            responseObject.put("LOAD", "N/A");
            responseObject.put("REPLACE_LOCATION", request.getContextPath() + "/LicenseError.cc");
         } else if (request.getUserPrincipal() != null) {
            responseObject.put("LOAD", "N/A");
            responseObject.put("REPLACE_LOCATION", request.getContextPath() + "/authorization.do");
         } else {
            com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
            this.parseRequest(request, requestObject);
            if (requestObject.has("NEW_PASSWORD")) {
               requestObject.put("NEW_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("NEW_PASSWORD", null)));
            }

            if (requestObject.has("OLD_PASSWORD")) {
               requestObject.put("OLD_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("OLD_PASSWORD", null)));
            }

            String[] hosts = request.getParameterValues("hostlist");
            if (requestObject.optBoolean("IS_MOBILE") && hosts != null && hosts.length > 0) {
               JSONArray hostlist = new JSONArray();

               for (String host : hosts) {
                  hostlist.put(host);
               }

               requestObject.put("hostlist", StringUtil.encodeURIComponent(hostlist.toString()));
            }

            logger.log(Level.INFO, "Passing control to PasswordSelfServiceHandler");
            JSONObject mfaProps = (JSONObject)request.getSession().getAttribute("MFA_PROPS");
            if (!requestObject.has("isFromLoginPage") && !requestObject.has("isFromEndUserPage")
               || !requestObject.has("OPERATION")
               || mfaProps != null && mfaProps.optBoolean("SKIP_CHOOSE_RECIPIENT") && requestObject.optBoolean("IS_NATIVE_APP")) {
               if (requestObject.has("operation") && request.getSession().getAttribute("PSS_OPERATION") == null) {
                  request.getSession().setAttribute("PSS_OPERATION", request.getParameter("operation"));
                  if (request.getSession().getAttribute("IS_GINA") == null) {
                     request.getSession()
                        .setAttribute("IS_GINA", request.getParameter("isGina") != null && request.getParameter("isGina").equalsIgnoreCase("true"));
                  }
               }

               PasswordSelfServiceController.doSelfService(request, requestObject, responseObject);
            } else {
               this.validateUser(request, response, requestObject, responseObject);
            }

            if (requestObject.optBoolean("init")) {
               this.getCustomLayoutTexts(request, responseObject);
            }
         }

         SelfServiceUtil.removeSecureValues(responseObject);
      } catch (RedirectException var17) {
         var17.doRedirect(request, response);
      } catch (Exception var18) {
         if (var18.getMessage().equalsIgnoreCase("REDIRECT_TO_MFA")) {
            request.setAttribute("init", true);
            request.getRequestDispatcher("/ServletAPI/accounts/mfa").forward(request, response);
            return;
         }

         if (var18 instanceof ADSSPException && "DEMO_RESTRICTION".equals(((ADSSPException)var18).getErrorCode())) {
            responseObject.put("eSTATUS_KEY", "adssp.common.exception.demo_mode_failure");
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            responseObject.put("eSTATUS", rb.getString("adssp.common.exception.demo_mode_failure"));
         }
      } finally {
         if (requestObject.optBoolean("IS_NATIVE_APP") && responseObject.has("SHOW_DOMAIN")) {
            responseObject.put("SHOW_DOMAIN", String.valueOf(responseObject.optBoolean("SHOW_DOMAIN")));
         }
      }

      com.manageengine.adssp.server.util.CommonUtil.setResponseJSON(request, response, responseObject);
   }

   public void getCustomLayoutTexts(HttpServletRequest request, JSONObject responseObject) {
      try {
         JSONObject customLayout = new JSONObject();

         for (String layoutName : this.customLayoutTexts) {
            customLayout.put(layoutName, ClientUtil.readCustomLayoutText(layoutName, request));
         }

         responseObject.put("CUSTOM_LAYOUT", customLayout);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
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
         requestObject.put("IS_NATIVE_ADSQA_SUPPORT", MobileUtil.isADSQASupported(request));
         requestObject.put("SEND_LOGIN_ID", !MobileUtil.isThisFeatureSupported(request, 161L, 157L));
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public void secureLinkAction(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      String token = request.getParameter("Token");
      String operation = request.getParameter("operation");
      AuditAPI auditAPI = AuditAPI.getInstance();

      try {
         JSONObject requestObject = new JSONObject();
         request.setAttribute("init", true);
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         String ua = request.getHeader("User-Agent").toLowerCase();
         boolean isMobile = MobileUtil.isUserAgentMobile(ua);
         if (isMobile) {
            requestObject.put("IS_MOBILE", true);
         }

         if (token != null) {
            if (!SecureLinkHandler.isTokenExists(token, operation)) {
               this.expireSecureLinkSession(request, response, isMobile, operation);
            } else {
               JSONObject params = SecureLinkHandler.getSecureLinkParams(token, operation);
               JSONObject secureLinkParams = new JSONObject(params.get("PARAMS").toString());
               if (SendSecureLink.validateLink(request, secureLinkParams)) {
                  request.getSession().setAttribute("PSS_OPERATION", operation);
                  if (secureLinkParams.has("mfa_transaction_id")) {
                     String mfaTransId = secureLinkParams.optString("mfa_transaction_id");
                     Boolean isFIDOSecureLinkMode = secureLinkParams.optString("FIDO_SECURE_QR_STATE")
                        .equalsIgnoreCase(SecureQRState.LINK_GENERATED.getStringValue());
                     JSONObject sessionMFAProps = SessionFactory.getSession(mfaTransId);
                     MFAAPIController.setMFASessionInHttpSession(requestObject, sessionMFAProps);
                     HttpSession session = (HttpSession)requestObject.get("SESSION");
                     JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
                     if (sessionMFAProps != null) {
                        if (isFIDOSecureLinkMode) {
                           mfaProps.put("IS_REDIRECT", !isMobile);
                           request.getSession().setAttribute("FIDO_SECURE_QR_STATE", SecureQRState.LINK_ACCESSED.getStringValue());
                        }

                        request.getSession().setAttribute("mfa_transaction_id", mfaTransId);
                        request.getSession().setAttribute("PSS_OPERATION", operation);
                        String redirectUrl = "/accounts/authVerify?operation=" + operation;
                        if (isMobile) {
                           try {
                              session.setAttribute("isMobile", true);
                              EnrollmentToken enrollmentToken = isFIDOSecureLinkMode && session.getAttribute("ENROLLMENT_TOKEN") != null
                                 ? (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN")
                                 : new EnrollmentToken(sessionMFAProps.optString("ENROLLMENT_TOKEN", null));
                              if (!isFIDOSecureLinkMode) {
                                 SelfServiceUtil.checkMobileSiteUnsupportedAuths(enrollmentToken, mfaProps.optInt("TOTAL_NO_OF_FACTORS", 1));
                              }

                              Set<Long> enrolledAuths = enrollmentToken.getEnrolledAuths();
                              List<Long> unsupportedAuths = new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MOBILE_METHODS));
                              enrolledAuths.removeAll(unsupportedAuths);
                              mfaProps.put("MANDATORY_AUTHS", enrollmentToken.getMandatoryEnrolledAuths());
                              mfaProps.put("OPTIONAL_AUTHS", enrollmentToken.getOptionalEnrolledAuths());
                              if (!sessionMFAProps.has("IS_FIDO_MACHINE_MFA_ENROLLMENT")) {
                                 MFAController.constructFactorAuthToken(enrollmentToken, mfaProps, requestObject);
                              }
                           } catch (RedirectException | ADSSPException var25) {
                              String status = "FAILURE";
                              if ("adssp.login.common.error.partially_enrolled_unsupported_authenticator".equalsIgnoreCase(var25.getMessage())) {
                                 status = "UNSUPPORTED_PLATFORM";
                                 auditAPI.addUserAttemptsAuditLog(
                                    request.getRemoteAddr(),
                                    SelfServiceUtil.getSSPAccessMode(requestObject),
                                    mfaProps.optString("DOMAIN_USER_NAME"),
                                    mfaProps.optString("DOMAIN_NAME"),
                                    "adssp.reports.audit_report.user_attempts.type_vpn_login_text",
                                    "adssp.login.common.error.partially_enrolled_unsupported_authenticator",
                                    0,
                                    mfaProps.optLong("POLICY_ID")
                                 );
                              }

                              MFAController.setMFAClientResponse("MFA_STATUS", status, var25.getMessage(), requestObject, false);
                              throw new RedirectException(mfaProps.optString("ERROR_API", null));
                           }

                           if ("ENROLLMENT".equalsIgnoreCase(operation)) {
                              throw new RedirectException("/ServletAPI/accounts/enrollment");
                           }

                           redirectUrl = "/m/mMFA?operation=" + operation;
                        }

                        response.sendRedirect(request.getContextPath() + redirectUrl);
                        return;
                     }

                     this.expireSecureLinkSession(request, response, isMobile, operation);
                  } else if (secureLinkParams.optBoolean("IS_FROM_WORK_FLOW")) {
                     Long policyId = (Long)((HttpSession)requestObject.get("SESSION")).getAttribute("POLICY_ID");
                     auditAPI.addUserAttemptsAuditLog(
                        request.getRemoteAddr(),
                        SelfServiceUtil.getSSPAccessMode(requestObject),
                        secureLinkParams.optString("DOMAIN_USER_NAME"),
                        secureLinkParams.optString("DOMAIN_NAME"),
                        "adssp.reports.audit_report.user_attempts.type_secure_link",
                        "",
                        1,
                        policyId
                     );
                     this.constructPSSFields(request, secureLinkParams);
                  } else {
                     JSONObject pssProps = new JSONObject(secureLinkParams.get("PSS_PROPS").toString());
                     if (isMobile) {
                        pssProps.remove("IS_FROM_LOGIN_PAGE");
                        if (pssProps.optBoolean("IS_PARTIAL_ENROLLMENT")) {
                           isMobile = false;
                        }
                     }

                     request.getSession().setAttribute("PSS_PROPS", pssProps);
                     if (pssProps.get("LOGIN_ID") != null) {
                        Long loginId = Long.parseLong(pssProps.get("LOGIN_ID").toString());
                        ResourceBundleMgr.getInstance().setLocale(loginId, request, response);
                     }

                     JSONObject mfaProps = new JSONObject(secureLinkParams.get("MFA_PROPS").toString());
                     mfaProps.put("CHOOSE_VERIFICATION", false);
                     mfaProps.put("IS_EMAIL_SECURE_LINK", true);
                     JSONArray enrollmentModules = new JSONArray();
                     if (operation.equalsIgnoreCase("unlock")) {
                        JSONArray mfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(
                           pssProps.getLong("POLICY_ID"), requestObject, true, "RESET_PASSWORD", "PRODUCT", true
                        );
                        int noOfFactors = MFAUtil.getRequiredPCValues(pssProps.getLong("POLICY_ID"), new JSONArray().put("RP_MFA_NO_OF_FACTORS"), "SSPSecurity")
                           .optInt("RP_MFA_NO_OF_FACTORS", 1);
                        enrollmentModules.put(
                           new JSONObject()
                              .put("MODULE_ID", MFAAccessModule.RESET_MODULE_ID)
                              .put("NO_OF_FACTORS", noOfFactors)
                              .put("AUTH_DETAILS", mfaAuthDetails)
                        );
                     } else if (operation.equalsIgnoreCase("reset")) {
                        JSONArray mfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(
                           pssProps.getLong("POLICY_ID"), requestObject, true, "UNLOCK_ACCOUNT", "PRODUCT", true
                        );
                        int noOfFactors = MFAUtil.getRequiredPCValues(pssProps.getLong("POLICY_ID"), new JSONArray().put("UA_MFA_NO_OF_FACTORS"), "SSPSecurity")
                           .optInt("UA_MFA_NO_OF_FACTORS", 1);
                        enrollmentModules.put(
                           new JSONObject()
                              .put("MODULE_ID", MFAAccessModule.UNLOCK_MODULE_ID)
                              .put("NO_OF_FACTORS", noOfFactors)
                              .put("AUTH_DETAILS", mfaAuthDetails)
                        );
                     }

                     requestObject.put("ENROLL_MODULES", enrollmentModules);
                     requestObject.put("UNSUPPORTED_ENROLL_METHODS", Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MFA_ENROLL_METHODS));
                     requestObject.put("RESPONSE_API", "/ServletAPI/accounts/selfservice");
                     String excludePolicyMismatch = ADSSPPersUtil.getSyMParameter("EXCLUDE_POLICY_MISMATCH");
                     Long loginId = mfaProps.getLong("LOGIN_ID");
                     Long policyId = mfaProps.getLong("POLICY_ID");
                     if ((StringUtil.isEmpty(excludePolicyMismatch) || !excludePolicyMismatch.equalsIgnoreCase("true"))
                        && !PolicyHandler.isUserExistsInPolicy(loginId, policyId)) {
                        logger.log(Level.SEVERE, "Policy Mismatch Detected. Exiting Secure Link Access.");
                        auditAPI.addUserAttemptsAuditLog(
                           request.getRemoteAddr(),
                           SelfServiceUtil.getSSPAccessMode(requestObject),
                           pssProps.optString("DOMAIN_USER_NAME"),
                           pssProps.optString("DOMAIN_NAME"),
                           "adssp.reports.audit_report.user_attempts.type_secure_link",
                           "adssp.reports.secure_link.policy_mismatch",
                           -1,
                           policyId
                        );
                        request.setAttribute("CUSTOM_ERROR_MESSAGE", "adssp.reports.secure_link.policy_mismatch_end_user_info");
                        this.expireSecureLinkSession(request, response, isMobile, operation);
                        return;
                     }

                     auditAPI.addUserAttemptsAuditLog(
                        request.getRemoteAddr(),
                        SelfServiceUtil.getSSPAccessMode(requestObject),
                        pssProps.optString("DOMAIN_USER_NAME"),
                        pssProps.optString("DOMAIN_NAME"),
                        "adssp.reports.audit_report.user_attempts.type_secure_link",
                        "",
                        1,
                        policyId
                     );
                     EnrollmentToken enrollmentTokenx = new EnrollmentToken(mfaProps.getLong("LOGIN_ID"), policyId, requestObject);
                     request.getSession().setAttribute("ENROLLMENT_TOKEN", enrollmentTokenx);
                     request.getSession().setAttribute("MFA_PROPS", mfaProps);
                     request.getSession().setAttribute("MFA_CLIENT_PROPS", new JSONObject(secureLinkParams.get("MFA_CLIENT_PROPS").toString()));
                     request.getSession().setAttribute("MFA_ACCESS_AUDIT_ID", secureLinkParams.optLong("MFA_ACCESS_AUDIT_ID"));
                     request.getSession().setAttribute("IS_AUDIT_INITIATED", secureLinkParams.optBoolean("IS_AUDIT_INITIATED"));
                     JSONObject mfaAuditInitEventData = secureLinkParams.optJSONObject("MFA_INIT_EVENT_DATA");
                     request.getSession().setAttribute("MFA_INIT_EVENT_DATA", mfaAuditInitEventData);
                     String authAuditTable = MFAAudit.getAuthAuditLookupTableName(
                        secureLinkParams.optBoolean("IS_META_TABLE_EXISTS"), secureLinkParams.optLong("LAST_LOOKUP_TABLE_TIME")
                     );
                     request.getSession()
                        .setAttribute("MFA_ACCESS_AUTH_AUDIT_TABLE", StringUtil.isEmpty(authAuditTable) ? "SSPAuthenticatorAudit" : authAuditTable);
                     String accessMode = MFAUtil.getAccessMode(requestObject);
                     if (!accessMode.equalsIgnoreCase(mfaProps.optString("ACCESS_MODE")) && mfaProps.optInt("MFA_NO_OF_FACTORS") > 0) {
                        if (requestObject.optBoolean("IS_MOBILE")) {
                           Set<Long> enrolledAuths = enrollmentTokenx.getEnrolledAuths();
                           List<Long> unsupportedAuths = new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MOBILE_METHODS));
                           enrolledAuths.removeAll(unsupportedAuths);
                        }

                        ArrayList<Long> verifiedAuthList = com.manageengine.adssp.server.util.CommonUtil.jsonArrayToArrayListLong(
                           mfaProps.getJSONArray("VERIFIED_AUTHENTICATORS")
                        );
                        Set<Long> enrolledAuths = enrollmentTokenx.getEnrolledAuths();
                        enrolledAuths.removeAll(verifiedAuthList);
                        mfaProps.put("MANDATORY_AUTHS", enrollmentTokenx.getMandatoryEnrolledAuths());
                        mfaProps.put("OPTIONAL_AUTHS", enrollmentTokenx.getOptionalEnrolledAuths());
                        MFAController.constructFactorAuthToken(enrollmentTokenx, mfaProps, requestObject);
                        JSONArray authTokenList = mfaProps.getJSONArray("AUTH_FACTOR_TOKEN");
                        mfaProps.put("AUTH_FACTOR_TOKEN", authTokenList);
                     } else {
                        JSONArray authFactorToken = mfaProps.getJSONArray("AUTH_FACTOR_TOKEN");
                        JSONArray newAuthTokenArray = new JSONArray();

                        for (int i = 0; i < authFactorToken.length(); i++) {
                           AuthFactorToken authFactorToken1 = new AuthFactorToken(authFactorToken.getString(i));
                           if (authFactorToken1.authenticatorId != MFAConfigurationHandler.MAIL_VERIFICATION_ID) {
                              newAuthTokenArray.put(authFactorToken1);
                           }
                        }

                        mfaProps.put("AUTH_FACTOR_TOKEN", newAuthTokenArray);
                     }

                     if (secureLinkParams.has("MFA_STATUS")) {
                        request.getSession().setAttribute("MFA_STATUS", new JSONObject(secureLinkParams.get("MFA_STATUS").toString()));
                     }
                  }

                  if (isMobile) {
                     response.sendRedirect(
                        request.getContextPath()
                           + "/m/mSelfService?operation="
                           + (secureLinkParams.optString("OPERATION", null).equalsIgnoreCase("reset") ? "Reset" : "UnLock")
                     );
                  } else {
                     response.sendRedirect(
                        request.getContextPath()
                           + "/accounts/authVerify?operation="
                           + (secureLinkParams.optString("OPERATION", null).equalsIgnoreCase("reset") ? "Reset" : "UnLock")
                     );
                  }
               } else {
                  this.expireSecureLinkSession(request, response, isMobile, operation);
               }
            }
         } else {
            this.expireSecureLinkSession(request, response, isMobile, operation);
         }
      } catch (RedirectException var26) {
         var26.doRedirect(request, response);
         return;
      } catch (Exception var27) {
         var27.printStackTrace();
      }
   }

   private void expireSecureLinkSession(HttpServletRequest request, HttpServletResponse response, boolean isMobile, String operation) throws Exception {
      request.getSession().invalidate();
      if (isMobile) {
         request.getRequestDispatcher("/mSessionExpiry.do").forward(request, response);
      } else {
         request.setAttribute("TokenExpire", "true");
         request.setAttribute("Operation", operation != null ? operation : "");
         request.getRequestDispatcher("/jsp/accounts/SessionExpire.jsp").forward(request, response);
      }
   }

   private void constructPSSFields(HttpServletRequest request, JSONObject secureLinkParams) throws Exception {
      HttpSession session = request.getSession();
      JSONObject requestObject = new JSONObject();
      com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
      this.parseRequest(request, requestObject);
      PasswordSelfServiceController.getPSSProps(requestObject, new JSONObject());
      JSONObject pssProps = (JSONObject)request.getSession().getAttribute("PSS_PROPS");
      String domainName = secureLinkParams.optString("DOMAIN_NAME", null);
      String userName = secureLinkParams.optString("DOMAIN_USER_NAME", null);
      PasswordSelfServiceController.validateUser(userName, domainName, secureLinkParams.optString("OPERATION", null), pssProps, requestObject);
      pssProps.put("SECURE_LINK", true);
      pssProps.put("OPERATION", secureLinkParams.optString("OPERATION", null));
      pssProps.put("IS_VALID_USER", true);
      pssProps.put("IS_GINA", false);
      pssProps.put("CAPTCHA_EUL_VERIFIED", true);
      session.setAttribute("PSS_PROPS", pssProps);
   }

   public void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      if (request.getRequestURI().contains("/secureLink")) {
         this.secureLinkAction(request, response);
      }
   }

   public void selfServiceApproval(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject params = new JSONObject();
         String operation = request.getParameter("ACTION_TO_PERFORM");
         if (!operation.equalsIgnoreCase("reset") && !operation.equalsIgnoreCase("unlock")) {
            response.getWriter().println("error");
         } else {
            JSONObject domainDetails = DomainHandler.getDomainDetails(request.getParameter("DOMAIN_NAME"));
            String userDN = request.getParameter("USER_DN");
            params.put("DOMAIN_NAME", domainDetails.optString("DOMAIN_NAME", null));
            params.put("DOMAIN_USER_NAME", request.getParameter("USERNAME"));
            params.put("OPERATION", operation);
            params.put("OBJECT_SID", request.getParameter("OBJECT_SID"));
            params.put("OBJECT_GUID", request.getParameter("OBJECT_GUID"));
            if (userDN == null || userDN.length() == 0 || userDN.equals("null")) {
               userDN = UserUtil.getUserDNFrmAD(request.getParameter("DOMAIN_NAME"), request.getParameter("USERNAME"));
            }

            params.put("USER_DN", userDN);
            params.put("IS_FROM_WORK_FLOW", true);
            response.setContentType("application/json");
            response.getWriter().println(SendSecureLink.sendSecureLink(params));
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public void processDisclaimerRequest(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject responseObject = new JSONObject();
         String disclaimerStatus = request.getParameter("Disclaimer");
         String operation = (String)request.getSession().getAttribute("PSS_OPERATION");
         JSONObject authStatus = (JSONObject)request.getSession().getAttribute("AUTH_STATUS");
         String domainName = null;
         String logonName = null;
         if (request.getUserPrincipal() != null) {
            domainName = AuthUtil.getUserCredential().getDomainName();
            logonName = AuthUtil.getUserCredential().getLoginName();
         } else if (authStatus != null) {
            domainName = authStatus.optString("DOMAIN_NAME");
            logonName = authStatus.optString("LOGIN_NAME");
         }

         if (operation != null && operation.equalsIgnoreCase("disclaimer") && domainName != null && logonName != null) {
            Long loginId = UserUtil.getLoginId(logonName, domainName);
            if (disclaimerStatus != null && "update".equalsIgnoreCase(disclaimerStatus)) {
               UserUtil.updateUserDislaimerStatus(loginId, true);
               responseObject.put("LOAD", "N/A");
               if (request.getUserPrincipal() != null) {
                  responseObject.put("REPLACE_LOCATION", request.getContextPath() + "/");
               } else {
                  responseObject.put("REPLACE_LOCATION", request.getContextPath() + "/j_security_check");
                  responseObject.put(
                     "REDIRECT_TO_QUERY_PARAMS",
                     "j_username="
                        + URLEncoder.encode(logonName, "UTF-8").replace("+", "%20")
                        + "&j_password="
                        + URLEncoder.encode(domainName, "UTF-8").replace("+", "%20")
                        + "&domainName="
                        + URLEncoder.encode(domainName, "UTF-8").replace("+", "%20")
                        + "&AUTHRULE_NAME=RSAAuthenticator"
                  );
                  responseObject.put("IS_FORM_SUBMIT", true);
               }

               request.getSession().setAttribute("DISCLAIMER_ACCEPTED", true);
            } else {
               if (request.getUserPrincipal() != null) {
                  responseObject.put("IS_AUTH_USER", true);
               }

               SelfServiceUtil.getUserDisclaimerDetails(responseObject);
            }

            Long policyId = (Long)request.getSession().getAttribute("POLICY_ID");
            JSONObject colValues = policyId != null
               ? MFAUtil.getRequiredPCValues(policyId, new JSONArray(new Object[]{"SHOW_DOMAIN_INFO"}), "SSPSecurity")
               : null;
            if (policyId == null || colValues.optString("SHOW_DOMAIN_INFO").equals("1")) {
               String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
               responseObject.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
            }

            responseObject.put("OPERATION", operation.toLowerCase());
            responseObject.put("DISCLAIMER_POST_URL", "/ServletAPI/accounts/disclaimer");
            JSONObject welcomeNameJson = PersonalizeHandler.getUserDisplayName(loginId);
            responseObject.put("WELCOME_NAME", welcomeNameJson.optString("WELCOME_NAME"));
         } else {
            responseObject.put("LOAD", "N/A");
            responseObject.put("REPLACE_LOCATION", request.getContextPath() + "/showLogin.cc?action=authenticationRequired");
         }

         if (responseObject.has("REPLACE_LOCATION") && MobileUtil.isMobileForward(request)) {
            request.setAttribute("RESPONSE", responseObject);
            request.getRequestDispatcher("/jsp/mobile/mapp/passwordselfservice/accounts/CommonLoginForm.jsp").forward(request, response);
            return;
         }

         CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }
}
