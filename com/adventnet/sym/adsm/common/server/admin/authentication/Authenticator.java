package com.adventnet.sym.adsm.common.server.admin.authentication;

import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.RolePrincipal;
import com.adventnet.authentication.UserPrincipal;
import com.adventnet.authentication.callback.DomainCallback;
import com.adventnet.authentication.callback.ServiceCallback;
import com.adventnet.authentication.callback.ServletCallback;
import com.adventnet.authentication.callback.SessionIdCallback;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.security.server.ServerConfig;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.api.idmf.IDMCAPDataProviderImpl;
import com.manageengine.adssp.server.api.idmf.IDMCAPDataProviderImpl.FEATURES;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.Handler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.PERMISSION;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler.MFAModule;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainTokenRegistry;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.login.util.LoginUtil;
import com.manageengine.adssp.server.login.util.LoginUtil.ALLOWED_ALERT_MSGS;
import com.manageengine.adssp.server.login.util.LoginUtil.RESTRICTED_ALERT_MSGS;
import com.manageengine.adssp.server.mfa.MFAConstants.BlockingModule;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPAnalyzer;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import javax.security.auth.Subject;
import javax.security.auth.callback.Callback;
import javax.security.auth.callback.CallbackHandler;
import javax.security.auth.callback.NameCallback;
import javax.security.auth.callback.PasswordCallback;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class Authenticator extends com.adventnet.authentication.lm.Authenticator {
   public String authRule = null;
   public String errMsg = "";
   public String auditType = "";
   public static final String ADSSP_AUTHENTICATION = "ADSelfService Plus Authentication";
   public static final String AUTH_STATE = "AUTH_STATE";
   public static final int INACTIVE = 1;
   public static final int ACTIVE = 2;
   public static final int COMPLETED = 3;
   public static final String AUTH_STATUS = "AUTH_STATUS";
   public static final String AUTHENTICATORS = "AUTHENTICATORS";
   public static final String CURRENT_AUTHENTICATOR = "CURRENT_AUTHENTICATOR";
   public static final String POST_PROCESS = "POST_PROCESS";
   public static final String POST_PROCESS_AUDIT_TYPES = "POST_PROCESS_AUDIT_TYPES";
   public static final String MFA_AUTH_STATUS = "MFA_AUTH_STATUS";
   public static final String ADMPUSERSROLEMAPPING_TABLE = "ADMPUsersRoleMapping";
   public static final String TECHNICIAN_MUST_CHANGE_PWD = "TECHNICIAN_MUST_CHANGE_PWD";
   public static final String[] POST_PROCESS_EXCEPTIONS;
   public boolean needAudit = true;
   public boolean isAPIAuthentication = false;
   public JSONObject authStatus = null;
   public HttpSession session = null;
   public Hashtable sessionHash = null;
   protected String inputUserName = "";
   protected String inputDomainName = "";

   public void initialize(Subject subject, CallbackHandler callbackHandler, Map sharedState, Map options) {
      this.subject = subject;
      this.callbackHandler = callbackHandler;
      logger.log(
         Level.FINEST,
         "intialized with subject : {0}, cbh : {1}, sharedState : {2} & options : {3}",
         new Object[]{subject, callbackHandler, sharedState, options}
      );
   }

   public boolean login() throws LoginException {
      this.needAudit = true;
      this.isAPIAuthentication = false;
      boolean isTFAAudit = false;

      boolean var73;
      try {
         if (this.callbackHandler == null) {
            throw new LoginException("No callbackHandler specified");
         }

         Callback[] callbacks = new Callback[]{
            new NameCallback("Login name : ", "loginname"),
            new PasswordCallback("Password : ", false),
            new ServiceCallback(),
            new ServletCallback(),
            new DomainCallback()
         };

         try {
            this.callbackHandler.handle(callbacks);
            this.loginName = ((NameCallback)callbacks[0]).getName().toLowerCase();
            this.password = new String(((PasswordCallback)callbacks[1]).getPassword());
            this.serviceName = ((ServiceCallback)callbacks[2]).getServiceName();
            this.request = ((ServletCallback)callbacks[3]).getHttpServletRequest();
            this.domainName = DomainTokenRegistry.getDomainNameForToken(((DomainCallback)callbacks[4]).getDomainName());
            logger.log(Level.FINE, "domainName :: [{0}]", this.domainName);
            this.serverHostName = this.request == null ? AuthUtil.getLocalHostName() : this.request.getServerName();
            this.hostName = this.request == null ? this.serverHostName : this.request.getRemoteHost();
            logger.log(Level.FINEST, "loginName obtained via callbacks are : {0}", this.loginName);
            IDMThreadLocal.initialize(this.request);
            if (!new CAPAnalyzer(FEATURES.PRODUCT_ACCESS_RESTRICTION.toString()).checkPermission()) {
               throw new IDMException(IDMErrorCode.ACCESS_DENIED);
            }
         } catch (Exception var52) {
            logger.log(Level.SEVERE, "Error occured while handling callbacks: ", (Throwable)var52);
            throw new LoginException("Error occured while handling callbacks");
         }

         this.errMsg = "";
         this.sessionHash = new Hashtable();
         this.session = this.request.getSession();
         this.authRule = this.request.getParameter("AUTHRULE_NAME");
         if (this.session.getAttribute("AUTH_STATUS") == null) {
            this.session.setAttribute("AUTH_STATUS", new JSONObject());
         }

         this.authStatus = (JSONObject)this.session.getAttribute("AUTH_STATUS");
         if (this.authStatus.has(this.authRule)) {
            JSONObject tfaProviderProp = this.authStatus.getJSONObject(this.authRule);
            String modeName = tfaProviderProp.getJSONArray("MODE_NAMES").getString(0);
            JSONObject tfaProviderMode = tfaProviderProp.getJSONObject("MODES").getJSONObject(modeName);
            this.auditType = tfaProviderMode.optString("AUDIT_TYPE", null);
         }

         if (this.authStatus.has(this.authRule)) {
            this.authStatus.put("CURRENT_AUTHENTICATOR", this.authRule);
            JSONArray authenticators = new JSONArray();
            authenticators.put(this.authRule);
            this.authStatus.put("AUTHENTICATORS", authenticators);
         }

         if (!this.authStatus.has("POST_PROCESS")) {
            this.authStatus.put("POST_PROCESS", new JSONArray());
         }

         if (!this.authStatus.has("POST_PROCESS_AUDIT_TYPES")) {
            this.authStatus.put("POST_PROCESS_AUDIT_TYPES", new JSONObject());
         }

         Boolean authResult = false;
         Boolean isUserDisclaimer = false;
         boolean isForceLoginChangePasswordEnabled = CommonUtil.isRegisteredUser() ? ForcePasswordResetHandler.forceUsersToChangePassword() : false;

         try {
            if (this.authStatus.has("LOGIN_NAME") && this.authStatus.has("DOMAIN_NAME")) {
               String authLoginName = this.authStatus.optString("LOGIN_NAME", null);
               String authDomainName = this.authStatus.optString("DOMAIN_NAME", null);
               if (!this.loginName.equalsIgnoreCase(authLoginName) || !this.domainName.equalsIgnoreCase(authDomainName)) {
                  this.loginName = authLoginName;
                  this.domainName = authDomainName;
                  this.auditType = "adssp.reports.audit_report.user_attempts.type_manual_login_text";
                  this.errMsg = "adssp.login.common.error.tfa.session_attrib_differs";
                  this.request.setAttribute("message", this.errMsg);
                  this.request.setAttribute("messageType", "error");
                  this.request.setAttribute("showLoginPage", "true");
                  this.session.invalidate();
                  throw new LoginException("TWO_FACTOR");
               }
            }

            if (!this.authStatus.has(this.authRule) && this.authRule.equals("RSAAuthenticator")) {
               String operation = (String)this.session.getAttribute("PSS_OPERATION");
               if (operation != null) {
                  if (operation.equalsIgnoreCase("twofactor") && this.session.getAttribute("MFA_CLIENT_PROPS") != null) {
                     JSONObject mfaClientProps = (JSONObject)this.session.getAttribute("MFA_CLIENT_PROPS");
                     if (mfaClientProps != null && mfaClientProps.has("MFA_STATUS")) {
                        JSONObject mfaStatus = mfaClientProps.optJSONObject("MFA_STATUS");
                        if (!mfaStatus.optString("STATUS").equalsIgnoreCase("SUCCESS")) {
                           throw new LoginException(mfaStatus.optString("STATUS_MESSAGE"));
                        }

                        if (mfaClientProps.has("TRUST")) {
                           EnrollmentToken enrollmentToken = (EnrollmentToken)this.session.getAttribute("ENROLLMENT_TOKEN");
                           this.session
                              .setAttribute(
                                 "ADSSPTFACookie",
                                 MFAUtil.createADSSPTFACookie(
                                    this.request,
                                    this.loginName,
                                    this.domainName,
                                    enrollmentToken.getPolicyId(),
                                    mfaClientProps.optLong("MFA_TRUST_MODE_ID", MFAUtil.TRUST_MODE_WEBPORTAL_LOGIN)
                                 )
                              );
                        }

                        if (mfaClientProps.has("AUDIT_TYPE")) {
                           this.auditType = "adssp.reports.audit_report.user_attempts.type_manual_login_text";
                           isTFAAudit = true;
                        }

                        authResult = true;
                        this.authStatus.put("TWO_FACTOR", new JSONObject().put("AUTH_STATE", 3));
                        if (this.session.getAttribute("PWD_EXPIRED") != null) {
                           throw new LoginException("adssp.login.common.error.must_change_pwd");
                        }
                     }
                  } else if (operation.equalsIgnoreCase("disclaimer") && (Boolean)this.session.getAttribute("DISCLAIMER_ACCEPTED")) {
                     isUserDisclaimer = true;
                     authResult = true;
                  }
               }
            } else {
               LoginUtil.clearAuthnCriticalSessionData();
               authResult = this.authenticate();
            }

            if (authResult
               && this.userLoggedOnCount(this.loginName, this.domainName) > 0
               && com.manageengine.ads.fw.util.CommonUtil.getCookie(this.request, "SAML_REQ_ID") == null) {
               authResult = false;
               this.session.removeAttribute("ADMP_SESSION_LOGIN_ID");
               throw new LoginException("adssp.login.common.error.user_already_loggedin");
            }
         } catch (LoginException var53) {
            if (this.authStatus.has(this.authRule)) {
               JSONObject authRuleJson = this.authStatus.getJSONObject(this.authRule);
               String retriveTrust = this.request.getParameter("TRUST") == null
                     && (authRuleJson.get("TRUST") == null || !"checked".equalsIgnoreCase((String)authRuleJson.get("TRUST")))
                  ? ""
                  : "checked";
               authRuleJson.put("TRUST", retriveTrust);
               this.authStatus.put(this.authRule, authRuleJson);
            }

            if (!Arrays.asList(POST_PROCESS_EXCEPTIONS).contains(var53.getMessage())) {
               throw var53;
            }

            if (this.userLoggedOnCount(this.loginName, this.domainName) > 0
               && com.manageengine.ads.fw.util.CommonUtil.getCookie(this.request, "SAML_REQ_ID") == null) {
               authResult = false;
               this.session.removeAttribute("ADMP_SESSION_LOGIN_ID");
               throw new LoginException("adssp.login.common.error.user_already_loggedin");
            }

            authResult = true;
            if (var53.getMessage().contains("must_change_pwd")) {
               this.session.setAttribute("IS_UMCP_REQUEST", true);
            }

            this.authStatus.getJSONArray("POST_PROCESS").put(var53.getMessage());
            this.authStatus.getJSONObject("POST_PROCESS_AUDIT_TYPES").put(var53.getMessage(), this.auditType);
            this.errMsg = "";
         }

         if ("".equals(this.auditType)) {
            this.auditType = "adssp.reports.audit_report.user_attempts.type_manual_login_text";
         }

         Boolean isCookieValid = false;
         if (authResult) {
            if (MFAUtil.hasSystemMFASession(this.session)) {
               this.auditType = MFAUtil.getSystemMFAAuditType(this.session);
            }

            if (!isUserDisclaimer && !IDMAPIFactory.getIdmApplicationsImpl().isSSOLoginRequest(this.request)) {
               AuditAPI.getInstance()
                  .addUserAttemptsAuditLog(
                     CommonUtil.getIPAddress(this.request),
                     ReportUtil.getSSPAccessMode(this.request),
                     this.loginName,
                     this.domainName,
                     this.auditType,
                     this.errMsg,
                     -1,
                     (Long)this.session.getAttribute("POLICY_ID")
                  );
            }

            if (Boolean.valueOf((String)this.session.getAttribute("isUMCPYetToBeAudited"))) {
               this.umcpAudit(this.session);
            }

            Long policyId = this.session.getAttribute("POLICY_ID") != null ? (Long)this.session.getAttribute("POLICY_ID") : new Long(-1L);
            if (policyId == -1L) {
               try {
                  Hashtable polPermission = ADMPADAuthenticator.isValidDomainUser(this.loginName, this.domainName);
                  policyId = (Long)polPermission.get("policyId");
                  ArrayList groupGUIDList = (ArrayList)polPermission.get("userGroupsGuid");
                  ArrayList roles = ADSSPRoleHandler.getRoles(this.request, policyId, this.loginName, this.domainName, groupGUIDList);
                  this.sessionHash.put("USER_DN", polPermission.get("distinguishedName"));
                  this.sessionHash.put("userGroups", polPermission.get("userGroups"));
                  this.sessionHash.put("ROLES", roles);
                  this.session.setAttribute("POLICY_ID", policyId);
                  this.session.setAttribute("USER_DN", polPermission.get("distinguishedName"));
                  this.session.setAttribute("userGroups", polPermission.get("userGroups"));
                  this.session.setAttribute("userGroupsGuid", polPermission.get("userGroups"));
                  this.session.setAttribute("ROLES", roles);
               } catch (Exception var51) {
                  logger.log(Level.SEVERE, ":: Exception in login():: " + var51.getMessage(), (Throwable)var51);
                  throw new LoginException(var51.getMessage());
               }
            }

            Boolean isSSOAPPSMFALogin = MFAUtil.hasSSOAPPSMFASession(this.request);
            boolean isApplicationDomainUser = ForcePasswordResetHandler.isDefaultAccount(this.loginName, this.domainName);
            String isTrustEnabled = MFAUtil.getRequiredPCValue(
               policyId, isSSOAPPSMFALogin ? "SSO_APPS_MFA_TRUST_VALIDITY" : "TFA_COOKIE_VALIDITY", "SSPSecurity"
            );
            isCookieValid = !isTrustEnabled.equals("0")
               && MFAUtil.isValidCookiePresent(
                  this.request,
                  this.loginName,
                  this.domainName,
                  policyId,
                  isSSOAPPSMFALogin ? MFAUtil.TRUST_MODE_SSO_APPS_MFA : MFAUtil.TRUST_MODE_WEBPORTAL_LOGIN
               );
            isCookieValid = isCookieValid
               || isApplicationDomainUser
                  && TechnicianUtil.getDefaultAdminName().equalsIgnoreCase(this.loginName)
                  && IDMCAPDataProviderImpl.isDefaultAdminMFAByPassEnabled();
            logger.log(
               Level.INFO,
               "isCookieValid : "
                  + isCookieValid
                  + "\t loginName : "
                  + this.loginName
                  + "\t domainName : "
                  + this.domainName
                  + "\t ip : "
                  + this.request.getRemoteAddr()
            );
            JSONObject requestObject = new JSONObject();
            CommonUtil.parseRequest(this.request, requestObject);
            MFAUtil.parseRequestForMFA(this.request, requestObject);
            boolean isSAMLLogin = com.manageengine.ads.fw.util.CommonUtil.getCookie(this.request, "SAML_REQ_ID") != null;
            Boolean isOauthLogin = com.manageengine.ads.fw.util.CommonUtil.getCookie(this.request, "OAUTH_REQUEST_ID") != null;
            boolean isSSOLogin = isSAMLLogin || isOauthLogin;
            String sessionExpiryTime = "";
            if (!isCookieValid && !this.authStatus.has("AUTHENTICATORS")) {
               JSONArray authenticators = new JSONArray();
               if (policyId != null) {
                  boolean isSAMLIDPSSOLogin = this.request.getSession().getAttribute("IS_SAML_AUTH_REQ") != null;
                  this.request.getSession().removeAttribute("IS_SAML_AUTH_REQ");
                  boolean includeSAMLSSOTFA = ADSSPPersUtil.getSyMParameter("INCLUDE_SAML_TFA_LOGIN") != null
                     ? Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("INCLUDE_SAML_TFA_LOGIN"))
                     : false;
                  DataObject accountDO = com.manageengine.adssp.server.authentication.ADAuthHandler.getAccountDO(
                     this.loginName, this.domainName, this.serviceName
                  );
                  if (!"ADSelfService Plus Authentication".equals(this.domainName) && (accountDO == null || accountDO.isEmpty())) {
                     try {
                        ADMPUserHandler.addDomainUser(this.loginName, this.domainName);
                        accountDO = com.manageengine.adssp.server.authentication.ADAuthHandler.getAccountDO(this.loginName, this.domainName, this.serviceName);
                        ArrayList groupGUIDList = GroupUtil.getGroupsGUIDListFromDN((ArrayList)this.sessionHash.get("userGroups"), this.domainName);
                        ArrayList roles = ADSSPRoleHandler.getRoles(this.request, policyId, this.loginName, this.domainName, groupGUIDList);
                        this.session.setAttribute("ROLES", roles);
                        this.sessionHash.put("ROLES", roles);
                     } catch (ADSSPException var49) {
                        throw new LoginException(var49.getMessage(this.request));
                     } catch (Exception var50) {
                        throw new LoginException(var50.getMessage());
                     }
                  }

                  Row row = accountDO.getRow("AaaLogin");
                  Long loginId = (Long)row.get("LOGIN_ID");
                  boolean isSSOAppsModuleLicensed = false;
                  if (isSSOLogin) {
                     try {
                        isSSOAppsModuleLicensed = LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0
                           ? MFAUtil.isEMFALicensed(loginId)
                           : LicenseManager.getInstance().isModuleLicensed("CLOUD_APPS_MFA");
                     } catch (com.manageengine.adssp.server.exception.ADSSPException var48) {
                        logger.log(Level.SEVERE, "Endpoint License Exception ", (Throwable)var48);
                     }
                  }

                  boolean tfaExemption = isSAMLIDPSSOLogin && !includeSAMLSSOTFA || LicenseUtil.isFreeToolModule() || isSSOLogin && !isSSOAppsModuleLicensed;
                  if (!tfaExemption) {
                     String tfaEndpoint = "";
                     if (!"ADSelfService Plus Authentication".equals(this.domainName)) {
                        tfaEndpoint = isSSOLogin ? "SSO_APPLICATIONS" : "PRODUCT";
                     } else {
                        tfaEndpoint = "PRODUCT";
                     }

                     Boolean isModuleEnabled = MFAUtil.isModuleEnabled(
                        policyId,
                        tfaEndpoint.equalsIgnoreCase("SSO_APPLICATIONS")
                           ? BlockingModule.CLOUD_APPLICATION_MFA.getBitValue()
                           : BlockingModule.PORTAL_LOGIN_MFA.getBitValue()
                     );
                     this.session.setAttribute("IS_MODULE_BLOCKING_ENABLED", isModuleEnabled);
                     this.session
                        .setAttribute(
                           "BLOCKING_MODULE_TYPE",
                           tfaEndpoint.equalsIgnoreCase("SSO_APPLICATIONS")
                              ? BlockingModule.CLOUD_APPLICATION_MFA.getBitValue()
                              : BlockingModule.PORTAL_LOGIN_MFA.getBitValue()
                        );
                     JSONArray tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, false, "LOGIN", tfaEndpoint, true);
                     if (tfaAuthDetails.length() > 0) {
                        JSONArray colNames = new JSONArray();
                        if (!"ADSelfService Plus Authentication".equals(this.domainName)) {
                           colNames = colNames.put("PRODUCT_MFA_NO_OF_FACTORS")
                              .put("SSO_APPS_MFA_NO_OF_FACTORS")
                              .put("PRODUCT_MFA_SESSION_EXPIRY_TIME")
                              .put("HIDE_CAPTCHA")
                              .put("PRODUCT_MFA_SESSION_EXPIRY")
                              .put("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY")
                              .put("SSO_APPS_MFA_SESSION_EXPIRY_TIME")
                              .put("SSO_APPS_MFA_PWDLESS_LOGIN")
                              .put("PRODUCT_MFA_PWDLESS_LOGIN")
                              .put("SSO_APPS_MFA_SKIP_AND_ENROLL")
                              .put("SSO_APPS_MFA_TRUST_VALIDITY")
                              .put("TFA_COOKIE_VALIDITY")
                              .put("SKIP_CHOOSE_RECIPIENT")
                              .put("PRODUCT_MFA_SKIP_AND_ENROLL");
                        } else {
                           colNames = colNames.put("PRODUCT_MFA_NO_OF_FACTORS")
                              .put("PRODUCT_MFA_SESSION_EXPIRY_TIME")
                              .put("HIDE_CAPTCHA")
                              .put("PRODUCT_MFA_SESSION_EXPIRY")
                              .put("PRODUCT_MFA_PWDLESS_LOGIN")
                              .put("TFA_COOKIE_VALIDITY");
                        }

                        JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
                        int noOfFactors = 0;
                        if (!"ADSelfService Plus Authentication".equals(this.domainName)) {
                           noOfFactors = isSSOLogin ? colValues.optInt("SSO_APPS_MFA_NO_OF_FACTORS", 1) : colValues.optInt("PRODUCT_MFA_NO_OF_FACTORS", 1);
                           sessionExpiryTime = isSSOLogin
                              ? (colValues.optBoolean("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY") ? (String)colValues.get("SSO_APPS_MFA_SESSION_EXPIRY_TIME") : "-1")
                              : (colValues.get("PRODUCT_MFA_SESSION_EXPIRY").equals("1") ? (String)colValues.get("PRODUCT_MFA_SESSION_EXPIRY_TIME") : "-1");
                        } else {
                           noOfFactors = colValues.optInt("PRODUCT_MFA_NO_OF_FACTORS", 1);
                           sessionExpiryTime = colValues.get("PRODUCT_MFA_SESSION_EXPIRY").equals("1")
                              ? (String)colValues.get("PRODUCT_MFA_SESSION_EXPIRY_TIME")
                              : "-1";
                        }

                        EnrollmentToken enrollmentToken = LoginUtil.getLoginEnrollmentToken(
                           loginId, policyId, tfaAuthDetails, MFAUtil.getMFAAccessModuleId("LOGIN", tfaEndpoint), noOfFactors, requestObject
                        );
                        this.session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
                        this.session.setAttribute("MFA_PROPS", null);
                        noOfFactors = enrollmentToken.getMandatoryEnrolledAuths().size() > noOfFactors
                           ? enrollmentToken.getMandatoryEnrolledAuths().size()
                           : noOfFactors;
                        if (enrollmentToken.isPartiallyEnrolled()) {
                           String errorApi = "/showLogin.cc?action=authenticationFailed&isFromTFA=true";
                           if (this.request.getSession().getAttribute("showDomainUserLogin") == "false" && !requestObject.optBoolean("isMobile")) {
                              errorApi = "/authorization.do?action=authenticationFailed&isFromTFA=true";
                           } else if (requestObject.optBoolean("isMobile")) {
                              errorApi = "/m/mAuthorization.do?action=authenticationFailed&isFromTFA=true";
                           }

                           requestObject.put("ERROR_API", errorApi);
                           requestObject.put("MFA_NO_OF_FACTORS", noOfFactors);
                           Boolean isPwdlessLoginEnabled = colValues.optBoolean(isSSOLogin ? "SSO_APPS_MFA_PWDLESS_LOGIN" : "PRODUCT_MFA_PWDLESS_LOGIN");
                           requestObject.put("SHOW_TRUST", !isPwdlessLoginEnabled);
                           requestObject.put("POLICY_ID", policyId);
                           JSONObject mfaProps = isSSOLogin
                              ? LoginUtil.constructSSOAppsLoginMFAProps(enrollmentToken, requestObject, colValues)
                              : LoginUtil.constructLoginMFAProps(enrollmentToken, requestObject, colValues);
                           authenticators.put("TWO_FACTOR");
                           this.session.setAttribute("MFA_CLIENT_PROPS", mfaProps);
                           this.session.setAttribute("PSS_OPERATION", "twoFactor");
                        }

                        if (!enrollmentToken.isEnrolled()) {
                           Boolean skipTFAAndEnroll = true;
                           if (!"ADSelfService Plus Authentication".equals(this.domainName)) {
                              skipTFAAndEnroll = isSSOLogin
                                 ? colValues.optBoolean("SSO_APPS_MFA_SKIP_AND_ENROLL")
                                 : colValues.optBoolean("PRODUCT_MFA_SKIP_AND_ENROLL");
                           }

                           if (!skipTFAAndEnroll || !enrollmentToken.isAbleToEnroll()) {
                              this.request.setAttribute("showLoginPage", "true");
                              this.request.setAttribute("message", "You are required to enroll to use this service.");
                              this.request.setAttribute("messageType", "error");
                              EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, new JSONObject());
                              throw new LoginException("adssp.login.tfa.tfa_not_configured");
                           }

                           this.session.setAttribute("SESSION_EXPIRY_TIME", sessionExpiryTime);
                           enrollmentToken.setEnrollAllowed(true);
                        }

                        try {
                           if (isSSOLogin && LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0) {
                              MFAUtil.consumeEMFALicenseIfNot(loginId, this.loginName, this.domainName);
                           }
                        } catch (com.manageengine.adssp.server.exception.ADSSPException var47) {
                           logger.log(Level.INFO, "Authenticator ::  login : Error occured during license consumption ", (Throwable)var47);
                           throw new LoginException("adssp.exception.java.license.license_exceeded_contact_admin");
                        }
                     }
                  }
               }

               this.authStatus.put("AUTHENTICATORS", authenticators);
               this.authStatus.put("CURRENT_AUTHENTICATOR", this.authRule);
               int validityPeriod = 1;
               JSONObject ssoAppsTrustValidity = MFAUtil.getTFACookieValidity(
                  policyId, new JSONArray(new Object[]{"TFA_COOKIE_VALIDITY", "TFA_COOKIE_VALIDITY_TYPE"})
               );
               if ("DAYS" == ssoAppsTrustValidity.optString("TFA_COOKIE_VALIDITY_TYPE", "DAYS")) {
                  validityPeriod = Integer.valueOf(ssoAppsTrustValidity.optString("TFA_COOKIE_VALIDITY", "180"));
               }

               this.authStatus.put("TFA_COOKIE_VALIDITY", validityPeriod);
            } else if (this.authStatus.has(this.authRule)) {
               this.authStatus.getJSONObject(this.authRule).put("AUTH_STATE", 3);
            }

            Boolean isAuthenticationCompleted = true;

            for (int i = 0; this.authStatus.has("AUTHENTICATORS") && i < this.authStatus.getJSONArray("AUTHENTICATORS").length(); i++) {
               String authenticator = this.authStatus.getJSONArray("AUTHENTICATORS").getString(i);
               if (!this.authStatus.has(authenticator)
                  || this.authStatus.has(authenticator)
                     && (
                        !this.authStatus.getJSONObject(authenticator).has("AUTH_STATE")
                           || this.authStatus.getJSONObject(authenticator).has("AUTH_STATE")
                              && this.authStatus.getJSONObject(authenticator).getInt("AUTH_STATE") != 3
                     )) {
                  this.authStatus.put("CURRENT_AUTHENTICATOR", authenticator);
                  isAuthenticationCompleted = false;
                  break;
               }
            }

            this.authStatus.put("LOGIN_NAME", this.loginName);
            this.authStatus.put("DOMAIN_NAME", this.domainName);
            this.session.setAttribute("AUTH_STATUS", this.authStatus);
            if (authResult && (isCookieValid || isAuthenticationCompleted)) {
               EnrollmentToken enrollmentTokenx = (EnrollmentToken)this.session.getAttribute("ENROLLMENT_TOKEN");
               JSONObject mfaProps = (JSONObject)this.session.getAttribute("MFA_CLIENT_PROPS");
               String tfaEndpointx = "";
               if (!"ADSelfService Plus Authentication".equals(this.domainName)) {
                  tfaEndpointx = isSSOAPPSMFALogin ? "SSO_APPLICATIONS" : "PRODUCT";
               } else {
                  tfaEndpointx = "PRODUCT";
               }

               JSONArray tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, false, "LOGIN", tfaEndpointx, true);
               if (tfaAuthDetails.length() > 0) {
                  if (!"ADSelfService Plus Authentication".equals(this.domainName)) {
                     int bitValue = (Integer)DBUtil.getColumnValue(
                        "SSPSecurity",
                        "MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK",
                        new Criteria(new Column("SSPSecurity", "POLICY_ID"), policyId, 0),
                        new SSPPersistenceBean[0]
                     );
                     int moduleBitValue = isSSOAPPSMFALogin ? MFAModule.SSO.getBitValue() : MFAModule.LOGIN.getBitValue();
                     Boolean postVerificationEnrollment = (bitValue & moduleBitValue) != 0;
                     if (postVerificationEnrollment) {
                        if (enrollmentTokenx != null) {
                           EnrollmentHandler.reComputeEnrollmentToken(enrollmentTokenx, requestObject);
                        } else {
                           enrollmentTokenx = EnrollmentHandler.getProductEnrollmentToken(
                              UserUtil.getLoginId(this.loginName, this.domainName), policyId, requestObject
                           );
                           if (!enrollmentTokenx.isEnrolled()) {
                              JSONArray colNamesx = new JSONArray();
                              colNamesx = colNamesx.put("PRODUCT_MFA_SESSION_EXPIRY_TIME")
                                 .put("PRODUCT_MFA_SESSION_EXPIRY")
                                 .put("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY")
                                 .put("SSO_APPS_MFA_SESSION_EXPIRY_TIME")
                                 .put("SSO_APPS_MFA_SKIP_AND_ENROLL")
                                 .put("PRODUCT_MFA_SKIP_AND_ENROLL");
                              JSONObject colValuesx = MFAUtil.getRequiredPCValues(policyId, colNamesx, "SSPSecurity");
                              Boolean skipTFAAndEnrollx = isSSOLogin
                                 ? colValuesx.optBoolean("SSO_APPS_MFA_SKIP_AND_ENROLL")
                                 : colValuesx.optBoolean("PRODUCT_MFA_SKIP_AND_ENROLL");
                              sessionExpiryTime = isSSOLogin
                                 ? (
                                    colValuesx.optBoolean("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY")
                                       ? (String)colValuesx.get("SSO_APPS_MFA_SESSION_EXPIRY_TIME")
                                       : "-1"
                                 )
                                 : (colValuesx.get("PRODUCT_MFA_SESSION_EXPIRY").equals("1") ? (String)colValuesx.get("PRODUCT_MFA_SESSION_EXPIRY_TIME") : "-1");
                              if (skipTFAAndEnrollx || enrollmentTokenx.isAbleToEnroll()) {
                                 this.session.setAttribute("SESSION_EXPIRY_TIME", sessionExpiryTime);
                                 enrollmentTokenx.setEnrollAllowed(true);
                              }
                           }
                        }
                     }
                  }

                  Boolean isMFAVerified = mfaProps != null && mfaProps.optJSONObject("MFA_STATUS").optString("STATUS").equals("SUCCESS");
                  if ((isCookieValid || isMFAVerified || enrollmentTokenx != null && enrollmentTokenx.isEnrollAllowed())
                     && enrollmentTokenx != null
                     && enrollmentTokenx.containsEnrollableAuths()) {
                     this.session.setAttribute("ENROLLMENT_TOKEN", enrollmentTokenx);
                     this.session.setAttribute("IS_TFA_SKIPPED_USER", true);
                     if (mfaProps != null) {
                        this.session.setAttribute("SESSION_EXPIRY_TIME", mfaProps.optString("SESSION_EXPIRY_TIME"));
                     }
                  }
               }

               if (this.authStatus.getJSONArray("POST_PROCESS").length() > 0) {
                  String exception = this.authStatus.getJSONArray("POST_PROCESS").getString(0);
                  JSONArray tempJSONArr = new JSONArray();
                  if (this.authStatus.getJSONArray("POST_PROCESS").length() > 1) {
                     for (int ix = 1; ix < this.authStatus.getJSONArray("POST_PROCESS").length(); ix++) {
                        tempJSONArr.put(this.authStatus.getJSONArray("POST_PROCESS").getString(ix));
                     }
                  }

                  this.authStatus.remove("POST_PROCESS");
                  this.authStatus.put("POST_PROCESS", tempJSONArr);
                  this.auditType = this.authStatus.getJSONObject("POST_PROCESS_AUDIT_TYPES").optString(exception, null);
                  throw new LoginException(exception);
               }

               ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
               if (ADSSPRoleHandler.isADSSPUser((Long)this.session.getAttribute("ADMP_SESSION_LOGIN_ID")) && MobileUtil.isMobileForward(this.request)) {
                  isForceLoginChangePasswordEnabled = false;
               }

               boolean technicianMustChangePwd = this.session.getAttribute("TECHNICIAN_MUST_CHANGE_PWD") != null
                  ? (Boolean)this.session.getAttribute("TECHNICIAN_MUST_CHANGE_PWD")
                  : false;
               this.session.removeAttribute("TECHNICIAN_MUST_CHANGE_PWD");
               if ((!isApplicationDomainUser || !isForceLoginChangePasswordEnabled) && !technicianMustChangePwd) {
                  if (adsobject.getProductDataProviderImpl().isAccessRestricted(this.loginName, this.domainName)
                     && ADSSPRoleHandler.isADSSPUser(UserUtil.getLoginId(this.loginName, this.domainName))) {
                     throw new LoginException("adssp.login.page.complete_admin_security_actions");
                  }
               } else {
                  JSONObject userObject = JSONUtil.getJSONObject(adsobject.getProductDataProviderImpl().getAllDefaultAccounts(), "USER_NAME", this.loginName);
                  if (userObject != null && userObject.optBoolean("FORCE_LOGIN_CHANGE_PASSWORD_ENABLED") || technicianMustChangePwd) {
                     boolean forceLoginChangePassword = this.session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD") != null
                        ? (Boolean)this.session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD")
                        : false;
                     boolean changePasswordSuccess = this.session.getAttribute("CHANGE_PASSWORD_SUCCESS") != null
                        ? (Boolean)this.session.getAttribute("CHANGE_PASSWORD_SUCCESS")
                        : false;
                     if (forceLoginChangePassword) {
                        logger.log(Level.INFO, "Re-Initiate default admin account password change...");
                        throw new LoginException("adssp.login.common.error.must_change_pwd");
                     }

                     if (technicianMustChangePwd || !ForcePasswordResetHandler.isDefaultPasswordChanged(userObject)) {
                        this.session.setAttribute("FORCE_LOGIN_CHANGE_PASSWORD", true);
                        this.session.setAttribute("FORCE_CHANGE_LOGIN_NAME", this.loginName);
                        this.session.setAttribute("FORCE_CHANGE_DOMAIN_NAME", this.domainName);
                        logger.log(Level.INFO, "Initiate default admin account password change...");
                        throw new LoginException("adssp.login.common.error.must_change_pwd");
                     }

                     if (changePasswordSuccess && !this.authRule.equals(ForcePasswordResetUtil.getResetPasswordParamValue("AUTHRULENAME"))) {
                        throw new LoginException("ads.login.page.invalid_auth_rule");
                     }
                  }
               }

               JSONObject disclaimerSettings = ADSSPPersUtil.getUserDisclaimerSettings();
               String disclaimerStatus = disclaimerSettings.optString("USER_DISCLAIMER_ENABLE_STATUS");
               String samlReqId = com.manageengine.ads.fw.util.CommonUtil.getCookie(this.request, "SAML_REQ_ID");
               Boolean isSAMLSSOAppsLogin = samlReqId != null;
               if ("true".equals(disclaimerStatus)
                  && !LicenseUtil.isFreeToolModule()
                  && !com.adventnet.sym.adsm.common.server.util.UserUtil.isUserDisclaimerAccepted(UserUtil.getLoginId(this.loginName, this.domainName))
                  && !"ADSelfService Plus Authentication".equalsIgnoreCase(this.domainName)
                  && MFAUtil.hasNoSystemMFASession(this.session)) {
                  this.needAudit = false;
                  Hashtable aaaDetails = (Hashtable)this.session.getAttribute("ADMP_AAA_DETAILS");
                  Long actionId = Handler.getActionId(PERMISSION.USER_DISCLAIMER);
                  if (aaaDetails == null) {
                     this.accountDO = ADAuthHandler.getAccountDO(this.loginName, this.domainName, this.serviceName);
                     this.setSessionAttributes(this.accountDO, this.session, this.sessionHash);
                     aaaDetails = (Hashtable)this.session.getAttribute("ADMP_AAA_DETAILS");
                  }

                  if (actionId != null) {
                     List featureBasedActionIds = new ArrayList();
                     featureBasedActionIds.add(actionId);
                     aaaDetails.put("FEATURE_BASED_ACTION_ID", featureBasedActionIds);
                  }

                  if (!isSAMLSSOAppsLogin) {
                     throw new LoginException("USER_DISCLAIMER");
                  }

                  this.session.setAttribute("USER_DISCLAIMER_ENABLE_STATUS", true);
               }

               this.createUserPrincipal();
               this.principal = new UserPrincipal(this.loginName);
               this.session.removeAttribute("AUTH_STATUS");
               logger.log(Level.INFO, "principal object constructed is : {0}", this.principal);
               return true;
            }

            throw new Exception("TWO_FACTOR");
         }

         logger.log(
            Level.INFO,
            "AuthRule [{2}] : authenticate failed for the user [{0}] of domain [{1}], and hence returning return false",
            new String[]{this.loginName, this.domainName, this.authRule}
         );
         var73 = false;
      } catch (LoginException var54) {
         if (this.errMsg != null && !"".equals(this.errMsg)) {
            logger.log(Level.SEVERE, ":: Exception in login():: " + var54.getMessage(), (Throwable)var54);
         } else {
            this.errMsg = var54.getMessage();
         }

         if (this.needAudit) {
            int status = 0;
            if ("".equals(this.errMsg) || Arrays.asList(POST_PROCESS_EXCEPTIONS).contains(this.errMsg)) {
               status = 1;
            }

            if (var54.getMessage().equals("adssp.login.common.error.incorrect_password") && !LicenseUtil.isFreeToolModule()) {
               status = LoginUtil.isBlockingModuleEnabled(this.loginName, this.domainName) ? 2 : status;
               this.session.setAttribute("IS_MODULE_BLOCKING_ENABLED", status == 2);
            }

            AuditAPI.getInstance()
               .addUserAttemptsAuditLog(
                  CommonUtil.getIPAddress(this.request),
                  ReportUtil.getSSPAccessMode(this.request),
                  StringUtil.isEmpty(this.loginName) ? this.inputUserName : this.loginName,
                  StringUtil.isEmpty(this.domainName) ? this.inputDomainName : this.domainName,
                  this.auditType,
                  this.errMsg,
                  System.currentTimeMillis(),
                  status,
                  (Long)this.session.getAttribute("POLICY_ID")
               );
         }

         if (var54.getMessage().equals("adssp.login.common.error.incorrect_password")) {
            String result = LoginUtil.enrollPrimaryFailure(this.loginName, this.domainName, this.request);
            throw new LoginException(result);
         }

         if (!this.errMsg.equalsIgnoreCase("USER_NOT_FOUND")
            && (
               ALLOWED_ALERT_MSGS.has(this.errMsg)
                  || !RESTRICTED_ALERT_MSGS.has(this.errMsg)
                  || !ADSSPPersUtil.isUserEnumerationEnabled()
                  || !ADSSPPersUtil.isUserEnumerationForced()
            )) {
            throw var54;
         }

         throw new LoginException("adssp.login.common.error.invalid_login");
      } catch (Exception var55) {
         if (!this.errMsg.equalsIgnoreCase("USER_NOT_FOUND")
            && (
               ALLOWED_ALERT_MSGS.has(this.errMsg)
                  || !RESTRICTED_ALERT_MSGS.has(this.errMsg)
                  || !ADSSPPersUtil.isUserEnumerationEnabled()
                  || !ADSSPPersUtil.isUserEnumerationForced()
            )) {
            if ("TWO_FACTOR".equals(var55.getMessage())) {
               throw new LoginException(var55.getMessage());
            }

            logger.log(Level.SEVERE, ":: Exception in login():: " + var55.getMessage(), (Throwable)var55);
            return true;
         }

         throw new LoginException("adssp.login.common.error.invalid_login");
      } catch (OutOfMemoryError var56) {
         logger.log(Level.SEVERE, ":: Exception in login():: " + var56.getMessage(), (Throwable)var56);
         this.errMsg = "adssp.error.text.out_of_memory";
         throw new LoginException(this.errMsg);
      } finally {
         String reqProtocol = this.request.getHeader("X-Forwarded-Proto") != null ? this.request.getHeader("X-Forwarded-Proto") : this.request.getScheme();
         this.request.setAttribute("LOGIN_NAME", this.loginName);
         this.request.setAttribute("DOMAIN_NAME", this.domainName);
         if (!this.errMsg.equalsIgnoreCase("adssp.login.common.error.tfa.session_attrib_differs")) {
            this.session.setAttribute("IS_HTTPS_ENABLED", "https".equalsIgnoreCase(reqProtocol) && AccessURLHandler.isHttpsEnabled());
            this.session.removeAttribute("PWD_EXPIRED");
         }

         IDMThreadLocal.clean();
         CAPUtil.clearThreadLocal();
      }

      return var73;
   }

   public boolean commit() throws LoginException {
      if (this.principal == null) {
         logger.log(Level.SEVERE, "principal obj is null, commit failed");
         return false;
      } else {
         if (!this.subject.getPrincipals().contains(this.principal)) {
            this.subject.getPrincipals().add(this.principal);
         }

         this.removeBadLoginStatusIfPresent();
         List roleList = this.getRoles();
         WritableCredential wcr = this.constructWritableCredential();
         wcr.setHostName(this.hostName);
         String roleName = null;
         int noOfRoles = roleList.size();

         for (int i = 0; i < noOfRoles; i++) {
            roleName = (String)roleList.get(i);
            this.subject.getPrincipals().add(new RolePrincipal(roleName));
            wcr.addRole(roleName);
         }

         Object sessionId = this.createAccSession();
         wcr.setSessionId(sessionId);
         this.subject.getPublicCredentials().add(wcr);
         logger.log(Level.FINEST, "[{0}] successfully logged in from the host [{1}]", new Object[]{this.principal.getName(), this.hostName});
         this.committed = true;
         return true;
      }
   }

   public boolean logout() throws LoginException {
      logger.log(Level.FINEST, "logout invoked");
      if (this.callbackHandler == null) {
         throw new LoginException("No callbackHandler specified");
      } else {
         Callback[] callbacks = new Callback[]{new SessionIdCallback()};
         Long sessionId = null;

         try {
            this.callbackHandler.handle(callbacks);
            sessionId = ((SessionIdCallback)callbacks[0]).getSessionId();
            logger.log(Level.FINEST, "sessionId obtained via callback is : {0}", sessionId);
         } catch (Exception var4) {
            logger.log(Level.FINEST, "Error occured while handling callbacks: ", (Throwable)var4);
            throw new LoginException("Error occured while handling callbacks");
         }

         this.closeAccSession(sessionId);
         return true;
      }
   }

   public boolean abort() throws LoginException {
      logger.log(Level.FINEST, "abort invoked");

      try {
         this.accountDO = ADAuthHandler.getAccountDO(this.loginName, this.domainName, this.serviceName);
         if (this.accountDO != null && !this.accountDO.isEmpty()) {
            this.updateBadLoginCount();
         }

         if (this.committed) {
            this.logout();
         }

         WritableCredential wcr = new WritableCredential();
         wcr.setHostName(this.hostName);
         wcr.setLoginName(this.loginName);
         wcr.setServiceName(this.serviceName);
         wcr.setDomainName(this.domainName);
         this.subject.getPublicCredentials().add(wcr);
         logger.log(Level.FINEST, "Login failed for [{0}] from the host [{1}]", new Object[]{this.loginName, this.hostName});
         this.principal = null;
      } catch (Exception var2) {
         logger.log(Level.SEVERE, ":: Exception in abort():: " + var2.getMessage(), (Throwable)var2);
      }

      return true;
   }

   public void createUserPrincipal() throws LoginException, DataAccessException, Exception {
      this.accountDO = ADAuthHandler.getAccountDO(this.loginName, this.domainName, this.serviceName);
      if (this.accountDO == null || this.accountDO.isEmpty()) {
         try {
            ADMPUserHandler.addDomainUser(this.loginName, this.domainName);
            this.accountDO = ADAuthHandler.getAccountDO(this.loginName, this.domainName, this.serviceName);
         } catch (ADSSPException var2) {
            throw new LoginException(var2.getMessage(this.request));
         } catch (Exception var3) {
            throw new LoginException(var3.getMessage());
         }
      }

      this.setSessionAttributes(this.accountDO, this.session, this.sessionHash);
   }

   public Long createAccSession(HttpServletRequest request) throws PAMException {
      this.serverHostName = request == null ? AuthUtil.getLocalHostName() : request.getServerName();
      this.hostName = request == null ? this.serverHostName : request.getRemoteHost();
      return (Long)super.createAccSession();
   }

   public void closeAccSession(Long sessionId) throws PAMException {
      logger.log(Level.FINEST, "");
      super.closeAccSession(sessionId);
   }

   public void setSessionAttributes(DataObject accountDO, HttpSession session, Hashtable sessionHash, Long policyId) throws LoginException {
      if (policyId != null) {
         sessionHash.put("POLICY_ID", policyId);
      }

      this.setSessionAttributes(accountDO, session, sessionHash);
   }

   public void setSessionAttributes(DataObject accountDO, HttpSession session, Hashtable sessionHash) {
      logger.fine("Entering method: setSessionAttributes");

      try {
         Row row = accountDO.getRow("AaaLogin");
         Long loginId = (Long)row.get("LOGIN_ID");
         session.setAttribute("LOGIN_NAME", this.loginName);
         session.setAttribute("ADMP_SESSION_LOGIN_ID", loginId);
         session.setAttribute("DOMAIN_NAME", (String)row.get("DOMAINNAME"));
         session.setAttribute("licenseMessage", "false");
         Enumeration e = sessionHash.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            session.setAttribute(key, sessionHash.get(key));
         }

         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(this.request);
         session.setAttribute("CUSTOM_DATE_FORMAT", TimeZoneUtil.getCustomDateFormat(loginId, this.request));
         Long policyId = session.getAttribute("POLICY_ID") != null ? (Long)session.getAttribute("POLICY_ID") : new Long(-1L);
         if (ADSSPRoleHandler.isDomainUser(loginId)) {
            this.isUserHasEnrollPermission(loginId, policyId, session);
         }

         session.setAttribute(
            "ADMP_AAA_DETAILS", ADSSPRoleHandler.getAAADetails(row, ResourceBundleMgr.getInstance().getBundle(rb.getLocale()), policyId, session)
         );
         this.setSessionExpiry(session);
         ADMPUserHandler.validateUserPersonalDetails(loginId);
         session.setAttribute(
            "HIDE_ENROLLMENT_TAB", MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "ENROLLMENT").optString("PERMIT_QA_CONFIG").equals("1")
         );
      } catch (Exception var11) {
         logger.log(Level.SEVERE, ":: Exception in setSessionAttributes():: " + var11.getMessage(), (Throwable)var11);
      } finally {
         logger.fine("Exiting method: setSessionAttributes");
      }
   }

   protected void isUserHasEnrollPermission(Long loginId, Long policyId, HttpSession session) {
      try {
         if (policyId != null && policyId != -1L) {
            JSONObject requestObject = new JSONObject();
            MFAUtil.parseRequest(this.request, requestObject);
            JSONObject jobject = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "ENROLLMENT");
            Long permitQAR = jobject.has("PERMIT_QA_CONFIG") ? new Long((String)jobject.get("PERMIT_QA_CONFIG")) : 1L;
            EnrollmentToken prodEnrollmentToken = null;
            if (EnrollmentHandler.isEnrollmentEnabled(policyId, loginId)) {
               prodEnrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, requestObject);
            }

            if (permitQAR != 0L && (prodEnrollmentToken == null || prodEnrollmentToken.isEnrolled())) {
               session.setAttribute("HAS_ENROLLMENT_PERMISSION", false);
            } else {
               session.setAttribute("HAS_ENROLLMENT_PERMISSION", true);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception in isUserHasEnrollPermission():: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public int userLoggedOnCount(String loginName, String domainName) {
      if (!"true".equalsIgnoreCase(ADSSPPersUtil.getSyMParameter("DENY_CONCURRENT_LOGIN"))) {
         return 0;
      } else {
         DataObject accountDobj = null;
         SelectQuery query = new SelectQueryImpl(new Table("AaaLogin"));
         query.addSelectColumn(new Column(null, "*"));
         query.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         query.addJoin(new Join("AaaAccount", "AaaAccSession", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
         query.addJoin(new Join("AaaLogin", "ADMPUsersRoleMapping", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
         Criteria criteria = new Criteria(new Column("AaaLogin", "NAME"), loginName, 0, false);
         criteria = criteria.and(new Criteria(new Column("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         criteria = criteria.and(new Criteria(new Column("AaaAccSession", "STATUS"), "Active", 0, false));
         if ("true".equalsIgnoreCase(ADSSPPersUtil.getSyMParameter("ALLOW_TECHNICIAN_CONCURRENT_LOGIN"))) {
            criteria = criteria.and(new Criteria(new Column("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), 10000L, 0));
         }

         query.setCriteria(criteria);

         try {
            accountDobj = DataAccess.get(query);
            return accountDobj.size("AaaAccSession");
         } catch (Exception var7) {
            logger.log(Level.SEVERE, ":: Exception in userLoggedOnCount():: " + var7.getMessage(), (Throwable)var7);
            return 0;
         }
      }
   }

   public void umcpAudit(HttpSession session) {
      try {
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long userId = SelfServiceHandler.getUserId(loginId);
         AuditAPI.getInstance()
            .addAuditLog(
               loginId,
               userId,
               "adssp.audit.change_pwd.umcp",
               System.currentTimeMillis(),
               this.request.getRemoteHost(),
               com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(this.request),
               new Hashtable(),
               new Integer(1),
               "adssp.common.text.success",
               CommonUtil.getSSPAccessMode(this.request)
            );
      } catch (Exception var4) {
         logger.log(Level.SEVERE, ":: Exception in umcpAudit():: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public void setSessionExpiry(HttpSession session) {
      try {
         String sessionExpiryTime = ServerConfig.getSessionTime();
         if (sessionExpiryTime != null) {
            int timeOut = Integer.parseInt(sessionExpiryTime);
            int timeInSec = timeOut * 60;
            session.setMaxInactiveInterval(MFAUtil.getBufferedSessionExpiryTime(timeInSec));
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, ":: Exception in setSessionExpiry():: " + var5.getMessage(), (Throwable)var5);
      }
   }

   static {
      if (System.getProperty("os.name").indexOf("Windows") != -1) {
         System.loadLibrary("ADAuth");
         System.loadLibrary("ADAuthWmi");
      }

      POST_PROCESS_EXCEPTIONS = new String[]{
         "adssp.error.native.user_must_change_pwd", "adssp.error.native.user_pwd_expired", "adssp.login.common.error.must_change_pwd"
      };
   }
}
