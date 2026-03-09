package com.manageengine.adssp.server.login;

import com.adventnet.sym.adsm.common.server.admin.authentication.Authenticator;
import com.adventnet.sym.adsm.common.server.util.CaptchaUtil;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainTokenRegistry;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.login.util.LoginUtil;
import com.manageengine.adssp.server.login.validators.ADAccountValidator;
import com.manageengine.adssp.server.login.validators.AccountValidator;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.HtmlUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.net.URLEncoder;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LoginController {
   private static Logger logger = Logger.getLogger(LoginController.class.getName());

   public static void login(HttpServletRequest request, JSONObject requestObject, JSONObject responseObj) throws Exception {
      String loginName = requestObject.optString("loginName");
      String domainName = DomainTokenRegistry.getDomainNameForToken(requestObject.optString("domainName"));
      Boolean isNativeApp = MobileUtil.isNativeApp(request);
      String requestedDomainName = domainName;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      Boolean isSSOAppsLogin = MFAUtil.hasSSOAPPSMFASession(request);
      boolean isPwdlessLoginEnabledForAnyPolicy = false;
      LicenseComponentUtil.LICENSE_FEATURES passwordlessFeature = LicenseComponentUtil.LICENSE_FEATURES.PASSWORDLESS_APPLICATION_MFA;
      if (LicenseComponentUtil.isFeatureLicensed(passwordlessFeature)) {
         isPwdlessLoginEnabledForAnyPolicy = MFAUtil.hasSSOAPPSMFASession(request)
            ? MFAUtil.isSSOAppsPwdlessLoginEnabledForAnyPolicy()
            : MFAUtil.isProductPwdlessLoginEnabledForAnyPolicy();
      } else {
         logger.log(Level.INFO, "LogonAgentAPIServlet :: login : feature is not allowed for the current license : " + passwordlessFeature.getFeatureName());
      }

      try {
         logger.log(Level.INFO, "hasSSOAPPSMFASession :: " + MFAUtil.hasSSOAPPSMFASession(request));
         if (request.getParameter("j_password") == null) {
            CaptchaUtil.verifyCaptchaOnLogin(loginName, domainName, request);
         }

         String welcomeName = loginName;
         LoginUtil.clearAuthnCriticalSessionData();
         if (!"ADSelfService Plus Authentication".equals(domainName)
            && !loginName.startsWith(".\\")
            && isPwdlessLoginEnabledForAnyPolicy
            && (LicenseComponentUtil.isFeatureLicensed(LicenseComponentUtil.LICENSE_FEATURES.ENDPOINT_SSO_MFA) || !isSSOAppsLogin)) {
            Long userLoginId = ADSSPUserHandler.getLoginId(loginName, domainName);
            Long userPolicyId = null;
            if (userLoginId != null) {
               userPolicyId = PolicyHandler.getPolicyId(userLoginId);
               if (userPolicyId != null && MFAUtil.isUserBlocked(userPolicyId, userLoginId)) {
                  throw new Exception("adssp.security.que.rp.ua.page.account.blocked_state");
               }
            }

            AccountValidator validator = new ADAccountValidator(loginName, domainName);
            validator.validate();
            boolean validateFakeMFA = false;
            String errMsg = "";
            if (!StringUtil.isEmpty(validator.getErrorMessage())) {
               validateFakeMFA = true;
               errMsg = validator.getErrorMessage();
            }

            Long loginUserId = validator.getLoginId();
            boolean isSSOAppsModuleLicensed = false;
            LicenseManager licenseManager = LicenseManager.getInstance();
            if (isSSOAppsLogin) {
               try {
                  isSSOAppsModuleLicensed = licenseManager.getLicenseProductVersion(null) >= 6.0
                     ? MFAUtil.isEMFALicensed(loginUserId)
                     : LicenseManager.getInstance().isModuleLicensed("CLOUD_APPS_MFA");
               } catch (ADSSPException var49) {
                  logger.log(Level.SEVERE, "Endpoint License Exception ", (Throwable)var49);
               }
            }

            if (validator.isAccountValid() && loginUserId != null) {
               welcomeName = PersonalizeHandler.getUserDisplayName(loginUserId).optString("WELCOME_NAME", loginName);
            }

            if (((ADAccountValidator)validator).getPolicyId() == null && !validateFakeMFA && ADSSPRoleHandler.isDomainUserTechnician(loginUserId)) {
               responseObj.put("WELCOME_NAME", welcomeName);
               responseObj.put("LOGIN_STATUS", "PASSWORD");
            } else if (validator.isAccountValid() && validator.isLoginAllowed() && !validateFakeMFA) {
               loginName = ((ADAccountValidator)validator).getLoginName();
               domainName = ((ADAccountValidator)validator).getDomainName();
               if (new Authenticator().userLoggedOnCount(loginName, domainName) > 0) {
                  validateFakeMFA = true;
                  errMsg = "adssp.login.common.error.user_already_loggedin";
               } else {
                  Long policyId = ((ADAccountValidator)validator).getPolicyId();
                  HttpSession session = (HttpSession)requestObject.get("SESSION");
                  MFAUtil.parseRequestForMFA(request, requestObject);
                  if (new Authenticator().userLoggedOnCount(loginName, domainName) > 0) {
                     throw new LoginException("adssp.login.common.error.user_already_loggedin");
                  }

                  logger.log(Level.INFO, "isSSOAppsLogin :: " + isSSOAppsLogin);
                  Boolean isPwdlessLoginEnabled = MFAUtil.getRequiredPCValues(
                        policyId, new JSONArray().put(isSSOAppsLogin ? "SSO_APPS_MFA_PWDLESS_LOGIN" : "PRODUCT_MFA_PWDLESS_LOGIN"), "SSPSecurity"
                     )
                     .optBoolean(isSSOAppsLogin ? "SSO_APPS_MFA_PWDLESS_LOGIN" : "PRODUCT_MFA_PWDLESS_LOGIN");
                  if (isPwdlessLoginEnabled) {
                     try {
                        if (licenseManager.getLicenseProductVersion(null) >= 6.0) {
                           loginUserId = MFAUtil.consumeEMFALicenseIfNot(loginUserId, loginName, domainName);
                        } else if (loginUserId == null || loginUserId <= 0L) {
                           try {
                              loginUserId = ADSSPUserHandler.addDomainUser(loginName, domainName, LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId());
                              logger.log(
                                 Level.INFO,
                                 "consumeEMFALicense - Product license consumed for the userName ::" + StringUtil.maskValue(loginName) + "@" + domainName
                              );
                           } catch (Exception var48) {
                              logger.log(
                                 Level.SEVERE,
                                 "Error in adding user to product license :: " + StringUtil.maskValue(loginName) + "@" + domainName,
                                 (Throwable)var48
                              );
                              throw new ADSSPException("PRODUCT_LICENSE_LIMIT_EXCEEDED");
                           }
                        }
                     } catch (Exception var50) {
                        logger.log(
                           Level.SEVERE, "LoginController  :: login : Error occured during license consumption for password-less login -" + var50.getMessage()
                        );
                        isPwdlessLoginEnabled = false;
                     }
                  }

                  if (isPwdlessLoginEnabled && !new Long(0L).equals(loginUserId) && (!isSSOAppsLogin || isSSOAppsModuleLicensed)) {
                     try {
                        LicenseUtil.consumeDefaultUserLicenseIfNot(
                           loginUserId, isSSOAppsLogin ? LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() : null
                        );
                     } catch (Exception var47) {
                        throw new LoginException("adssp.exception.java.license.license_exceeded_contact_admin");
                     }

                     int moduleID = isSSOAppsLogin ? MFAConstants.MFAAccessModule.SSO_LOGIN_MODULE_ID : MFAConstants.MFAAccessModule.PRODUCT_LOGIN_MODULE_ID;
                     JSONArray authDetails = MFAConfigurationHandler.getIdentityDetails(
                        policyId, requestObject, false, "LOGIN", isSSOAppsLogin ? "SSO_APPLICATIONS" : "PRODUCT", true
                     );
                     JSONArray colNames = new JSONArray()
                        .put("PRODUCT_MFA_NO_OF_FACTORS")
                        .put("SSO_APPS_MFA_NO_OF_FACTORS")
                        .put("PRODUCT_MFA_SESSION_EXPIRY_TIME")
                        .put("SSO_APPS_MFA_SESSION_EXPIRY_TIME")
                        .put("HIDE_CAPTCHA")
                        .put("PRODUCT_MFA_SESSION_EXPIRY")
                        .put("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY")
                        .put("SSO_APPS_MFA_SKIP_AND_ENROLL")
                        .put("TFA_COOKIE_VALIDITY")
                        .put("SSO_APPS_MFA_TRUST_VALIDITY")
                        .put("SKIP_CHOOSE_RECIPIENT")
                        .put("PRODUCT_MFA_SKIP_AND_ENROLL");
                     JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
                     int noOfFactors = isSSOAppsLogin ? colValues.optInt("SSO_APPS_MFA_NO_OF_FACTORS", 1) : colValues.optInt("PRODUCT_MFA_NO_OF_FACTORS", 1);
                     String sessionExpiryTime = isSSOAppsLogin
                        ? (colValues.optBoolean("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY") ? (String)colValues.get("SSO_APPS_MFA_SESSION_EXPIRY_TIME") : "-1")
                        : (colValues.get("PRODUCT_MFA_SESSION_EXPIRY").equals("1") ? (String)colValues.get("PRODUCT_MFA_SESSION_EXPIRY_TIME") : "-1");
                     EnrollmentToken enrollmentToken = LoginUtil.getLoginEnrollmentToken(
                        loginUserId, policyId, authDetails, moduleID, noOfFactors, requestObject
                     );
                     session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
                     session.setAttribute("MFA_PROPS", null);
                     session.setAttribute("SESSION_EXPIRY_TIME", sessionExpiryTime);
                     boolean isTFAAllowed = true;
                     if (!enrollmentToken.isEnrolled()) {
                        boolean isADSQAEnrolled = enrollmentToken.getEnrolledAuths().contains(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID)
                           && enrollmentToken.getEnrolledAuths().size() == 1;
                        Boolean skipTFAAndEnroll = isSSOAppsLogin
                           ? colValues.optBoolean("SSO_APPS_MFA_SKIP_AND_ENROLL")
                           : colValues.optBoolean("PRODUCT_MFA_SKIP_AND_ENROLL");
                        if (!skipTFAAndEnroll || !enrollmentToken.isAbleToEnroll() || isADSQAEnrolled) {
                           EnrollmentHandler.getProductEnrollmentToken(loginUserId, policyId, new JSONObject());
                           errMsg = "adssp.login.tfa.tfa_not_configured";
                           isTFAAllowed = false;
                        }
                     }

                     if (validator.isPasswordExpired() && !responseObj.optString("LOGIN_STATUS").equalsIgnoreCase("PASSWORD")) {
                        session.setAttribute("PWD_EXPIRED", true);
                     }

                     if (enrollmentToken.isPartiallyEnrolled() && isTFAAllowed) {
                        requestObject.put("SHOW_TRUST", false);
                        String errorApi = "/showLogin.cc?action=authenticationFailed&isFromTFA=true";
                        if (request.getSession().getAttribute("showDomainUserLogin") == "false" && !requestObject.optBoolean("isMobile")) {
                           errorApi = "/authorization.do?action=authenticationFailed&isFromTFA=true";
                        } else if (requestObject.optBoolean("isMobile")) {
                           errorApi = "/m/mAuthorization.do?action=authenticationFailed&isFromTFA=true";
                        }

                        requestObject.put("ERROR_API", errorApi);
                        requestObject.put("MFA_NO_OF_FACTORS", noOfFactors);
                        JSONObject mfaProps = isSSOAppsLogin
                           ? LoginUtil.constructSSOAppsLoginMFAProps(enrollmentToken, requestObject, colValues)
                           : LoginUtil.constructLoginMFAProps(enrollmentToken, requestObject, colValues);
                        session.setAttribute("MFA_CLIENT_PROPS", mfaProps);
                        session.setAttribute("PSS_OPERATION", "twoFactor");
                        Boolean isModuleEnabled = MFAUtil.isModuleEnabled(
                           policyId,
                           isSSOAppsLogin
                              ? MFAConstants.BlockingModule.CLOUD_APPLICATION_MFA.getBitValue()
                              : MFAConstants.BlockingModule.PORTAL_LOGIN_MFA.getBitValue()
                        );
                        session.setAttribute("IS_MODULE_BLOCKING_ENABLED", isModuleEnabled);
                        session.setAttribute(
                           "BLOCKING_MODULE_TYPE",
                           isSSOAppsLogin
                              ? MFAConstants.BlockingModule.CLOUD_APPLICATION_MFA.getBitValue()
                              : MFAConstants.BlockingModule.PORTAL_LOGIN_MFA.getBitValue()
                        );
                        JSONObject authStatus = new JSONObject();
                        authStatus.put("LOGIN_NAME", loginName);
                        authStatus.put("DOMAIN_NAME", domainName);
                        JSONArray authenticators = new JSONArray();
                        authenticators.put("TWO_FACTOR");
                        authStatus.put("AUTHENTICATORS", authenticators);
                        session.setAttribute("AUTH_STATUS", authStatus);
                        if (isNativeApp) {
                           throw new LoginException("REDIRECT_TO_MFA");
                        }

                        String PasswordLessLoginUrl = requestObject.optString("CONTEXT_PATH", "")
                           + (requestObject.optBoolean("IS_MOBILE") ? "/m/mMFA" : "/accounts/authVerify?operation=twoFactor");
                        String params = "LOGIN_NAME=" + URLEncoder.encode(loginName, "UTF-8").replace("+", "%20") + "&DOMAIN_NAME=" + domainName;
                        responseObj.put("LOGIN_STATUS", "PASSWORDLESS");
                        responseObj.put("REDIRECT_URI", PasswordLessLoginUrl);
                        responseObj.put("REDIRECT_URI_PARAMS", params);
                     } else {
                        responseObj.put("WELCOME_NAME", welcomeName);
                        responseObj.put("LOGIN_STATUS", "PASSWORD");
                     }
                  } else {
                     responseObj.put("WELCOME_NAME", welcomeName);
                     responseObj.put("LOGIN_STATUS", "PASSWORD");
                  }
               }
            } else {
               errMsg = validator.getErrorMessage();
            }

            if (validateFakeMFA) {
               boolean isUserEnumerationEnabled = ADSSPPersUtil.isUserEnumerationEnabled();
               if (!errMsg.equalsIgnoreCase("adssp.login.common.error.no_such_account_for_choosen_domain") || !isUserEnumerationEnabled) {
                  logger.log(Level.SEVERE, "ADAccountValidator ErrorMessage : " + errMsg);
                  throw new Exception(errMsg);
               }

               errMsg = "adssp.account.common.invalid.user";
               AuditAPI.getInstance()
                  .addUserAttemptsAuditLog(
                     requestObject.optString("IP_ADDRESS"),
                     SelfServiceUtil.getSSPAccessMode(requestObject),
                     loginName,
                     domainName,
                     "adssp.reports.audit_report.user_attempts.type_manual_login_text",
                     errMsg,
                     0,
                     -1L
                  );
               requestObject.put("DOMAIN_USER_NAME", loginName);
               requestObject.put("SELECTED_DOMAIN", domainName);
               HttpSession sessionx = (HttpSession)requestObject.get("SESSION");
               sessionx.setAttribute("PSS_OPERATION", "twoFactor");
               MFAController.constructMFAPropsForInvalidUser(requestObject);
               sessionx.setAttribute("SESSION_EXPIRY_TIME", 5);
               sessionx.setAttribute("MFA_CLIENT_PROPS", new JSONObject());
               if (isNativeApp) {
                  throw new LoginException("REDIRECT_TO_MFA");
               }

               String PasswordLessLoginUrl = requestObject.optString("CONTEXT_PATH", "")
                  + (MobileUtil.isMobileForward(request) ? "/m/mMFA" : "/accounts/authVerify?operation=twoFactor");
               String params = "LOGIN_NAME=" + URLEncoder.encode(loginName, "UTF-8").replace("+", "%20") + "&DOMAIN_NAME=" + domainName;
               responseObj.put("LOGIN_STATUS", "PASSWORDLESS");
               responseObj.put("REDIRECT_URI", PasswordLessLoginUrl);
               responseObj.put("REDIRECT_URI_PARAMS", params);
            }
         } else {
            responseObj.put("WELCOME_NAME", loginName);
            responseObj.put("LOGIN_STATUS", "PASSWORD");
         }

         if (responseObj.optString("LOGIN_STATUS").equalsIgnoreCase("PASSWORD") && request.getParameter("j_password") != null) {
            if (isNativeApp) {
               throw new Exception("REDIRECT_TO_MOBILE_LOGIN");
            }

            StringBuilder urlParams = new StringBuilder();
            Enumeration<String> params = request.getParameterNames();

            while (params.hasMoreElements()) {
               String paramName = params.nextElement();
               if (!paramName.equalsIgnoreCase("j_password")) {
                  String paramVal = HtmlUtil.htmlUnescape(request.getParameter(paramName));
                  if (("j_username".equalsIgnoreCase(paramName) || "loginName".equalsIgnoreCase(paramName)) && !requestObject.optBoolean("IS_NATIVE_APP")) {
                     paramVal = URLEncoder.encode(paramVal, "UTF-8").replace("+", "%20");
                  }

                  urlParams.append(paramName + "=" + paramVal + "&");
               }
            }

            String reqUrl = MobileUtil.isMobileForward(request) ? "/m/j_security_check" : "/j_security_check";
            responseObj.put("REDIRECT_URI", request.getContextPath() + reqUrl);
            responseObj.put(
               "REDIRECT_URI_PARAMS",
               MobileUtil.isMobileForward(request)
                  ? "loginComponent=AdminLogin&logoutFromSSO=true&formSubmit=DUL&" + urlParams.toString()
                  : urlParams.toString()
            );
         }
      } catch (Exception var51) {
         logger.log(Level.SEVERE, "Exception in LoginController login : " + var51.getMessage());
         if (var51 instanceof LoginException && var51.getMessage().equalsIgnoreCase("REDIRECT_TO_MFA")
            || var51.getMessage().equalsIgnoreCase("REDIRECT_TO_MOBILE_LOGIN")) {
            throw var51;
         }

         String errMsgx = var51.getMessage().startsWith("adssp.")
            ? (
               "adssp.login.common.error.no_such_account_for_choosen_domain".equalsIgnoreCase(var51.getMessage())
                  ? "adssp.login.permission_denied_contact_admin"
                  : var51.getMessage()
            )
            : "adssp.common.text.unexpected_error";
         if (errMsgx.equals("adssp.error.native.domainutil.servers_not_operational")) {
            errMsgx = "adssp.custom.error.text.servers_not_operational";
         }

         String showDomainUserLoginVal = (String)request.getSession().getAttribute("showDomainUserLogin");
         String redUrl = request.getContextPath()
            + (
               requestObject.optBoolean("isMobile")
                  ? "/m/mAuthorization.do"
                  : (showDomainUserLoginVal != null && Boolean.parseBoolean(showDomainUserLoginVal) ? "/showLogin.cc" : "/authorization.do")
            );
         String sso = ADSSPPersUtil.getSyMParameter("SingleSignOn");
         String ssoAuthType = ADSSPPersUtil.getSyMParameter("SSOAuthType");
         if (sso != null && sso.equals("true") && ssoAuthType != null && (ssoAuthType.equals("NTLM") || ssoAuthType.equals("SAML"))) {
            redUrl = redUrl + "?logout=1&logoutFromSSO=true";
         }

         responseObj.put("REDIRECT_URI", redUrl);
         if (LoginUtil.RESTRICTED_ALERT_MSGS.has(errMsgx) && ADSSPPersUtil.isUserEnumerationEnabled() && ADSSPPersUtil.isUserEnumerationForced()) {
            errMsgx = isPwdlessLoginEnabledForAnyPolicy ? "adssp.login.permission_denied_contact_admin" : "adssp.login.common.error.invalid_login";
         }

         responseObj.put("eSTATUS", errMsgx);
         request.getSession().setAttribute("LOGIN_STATUS_MSG", rb.getString(errMsgx));
      } finally {
         if (responseObj.optString("LOGIN_STATUS").equalsIgnoreCase("PASSWORDLESS") || responseObj.has("eSTATUS")) {
            if (StringUtil.isEmpty(domainName)) {
               if (StringUtil.isEmpty(requestedDomainName)) {
                  Hashtable userData = UserUtil.getLogonNameFromUPN(loginName);
                  if (!StringUtil.isEmpty((String)userData.get("domainName"))) {
                     loginName = (String)userData.get("userName");
                     domainName = (String)userData.get("domainName");
                  }
               } else {
                  domainName = requestedDomainName;
               }
            }

            String status = responseObj.has("eSTATUS") ? "failure" : "success";
            if (status.equalsIgnoreCase("failure")) {
               String statusMsg = "adssp.login.permission_denied_contact_admin".equalsIgnoreCase(responseObj.optString("eSTATUS"))
                  ? "adssp.login.common.error.no_such_account_for_choosen_domain"
                  : responseObj.optString("eSTATUS");
               AuditAPI.getInstance()
                  .addUserAttemptsAuditLog(
                     requestObject.optString("IP_ADDRESS"),
                     SelfServiceUtil.getSSPAccessMode(requestObject),
                     loginName,
                     domainName,
                     "adssp.reports.audit_report.user_attempts.type_manual_login_text",
                     statusMsg,
                     0,
                     (Long)request.getSession().getAttribute("POLICY_ID")
                  );
            }

            if (!isNativeApp && responseObj.optString("LOGIN_STATUS").equalsIgnoreCase("PASSWORDLESS")
               || !"adssp.custom.error.text.servers_not_operational".equalsIgnoreCase(responseObj.optString("eSTATUS"))) {
               CaptchaUtil.updateLoginStatus(loginName, domainName, request, status);
            }
         }
      }
   }
}
