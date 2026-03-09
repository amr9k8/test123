package com.adventnet.sym.adsm.common.server.admin.authentication;

import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.reports.LicensedUsersHandler;
import com.adventnet.sym.adsm.common.server.util.CaptchaUtil;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.sso.ADSSAMLAuthenticator;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.api.idmf.IDMApplicationsDataProviderImpl;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.domain.DomainTokenRegistry;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_COMPONENT;
import com.manageengine.adssp.server.login.util.LoginUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthHandler;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONException;
import org.json.JSONObject;

public class ADMPADAuthenticator extends Authenticator {
   public static final String ADSSP_AUTHENTICATION = "ADSelfService Plus Authentication";
   public Boolean isSessionNeedToSet = true;

   public boolean authenticate() throws LoginException {
      boolean result = false;
      boolean isMultipleAccountsMatched = false;
      this.needAudit = true;
      this.auditType = this.session.getAttribute("NTLM") != null
         ? "adssp.reports.audit_report.user_attempts.type_ntlm_login_text"
         : "adssp.reports.audit_report.user_attempts.type_password_login_text";
      String loginStatus = "fail";
      this.errMsg = "";
      HttpSession session = this.request.getSession();
      Boolean isSAMLIDPSSOLogin = this.request.getSession().getAttribute("IS_SAML_AUTH_REQ") != null
         ? (Boolean)this.request.getSession().getAttribute("IS_SAML_AUTH_REQ")
         : false;

      try {
         Boolean isOtherLoginAttrEnabled = false;
         if (ADSSPPersUtil.getSyMParameter("otherLoginAttributes").equals("true")) {
            isOtherLoginAttrEnabled = true;
         }

         String serverName = null;
         if (this.sessionHash == null) {
            this.sessionHash = new Hashtable();
         }

         this.domainName = DomainTokenRegistry.getDomainNameForToken(this.request.getParameter("domainName"));
         String sso = ADSSPPersUtil.getSyMParameter("SingleSignOn");
         String ssoAuthType = ADSSPPersUtil.getSyMParameter("SSOAuthType");
         if (isSAMLIDPSSOLogin) {
            String samlFlow = (String)session.getAttribute("SAML_FLOW");
            this.auditType = "IDP_INITIATED_SAML_SSO".equals(samlFlow)
               ? "adssp.reports.audit_report.user_attempts.type_idp_saml_sso_login"
               : "adssp.reports.audit_report.user_attempts.type_saml_sp_sso_login";
            if (!"true".equalsIgnoreCase(sso) || !"SAML".equalsIgnoreCase(ssoAuthType)) {
               throw new LoginException("adssp.login.common.error.saml_not_enabled");
            }

            String samlErrorMsg = (String)this.request.getSession().getAttribute("statusMessage");
            String ua = this.request.getHeader("User-Agent").toLowerCase();
            Boolean isMobile = MobileUtil.isUserAgentMobile(ua);
            if (samlErrorMsg != null && !"".equals(samlErrorMsg) || isMobile) {
               if (this.domainName == null || "".equals(this.domainName)) {
                  Hashtable names = UserUtil.getUserNameAndDomainName(this.loginName, this.domainName);
                  this.loginName = (String)names.get("userName");
                  this.domainName = (String)names.get("domainName");
               }

               this.errMsg = isMobile ? "adssp.login.common.error.mobile_site_saml_not_supported" : samlErrorMsg;
               String loginExpMsg = isMobile ? "adssp.login.common.error.mobile_site_saml_not_supported" : "adssp.login.common.error.saml_auth_failed";
               throw new LoginException(loginExpMsg);
            }
         }

         if (this.loginName.startsWith(".\\")) {
            this.domainName = "ADSelfService Plus Authentication";
            this.loginName = this.loginName.substring(2);
         }

         if (this.domainName != null && !"".equals(this.domainName) && !this.domainName.equalsIgnoreCase("ADSelfService Plus Authentication")) {
            this.domainName = DomainHandler.getDomainDetails(this.domainName).optString("DOMAIN_NAME", null);
         }

         String ajaxLogin = this.request.getParameter("ajaxLogin");
         if ("true".equalsIgnoreCase(ajaxLogin)) {
            session.setAttribute("ajaxLogin", ajaxLogin);
         } else {
            session.removeAttribute("ajaxLogin");
         }

         if ("true".equalsIgnoreCase(sso) && "success".equals(session.getAttribute("NTLM")) && !"ADSelfService Plus Authentication".equals(this.domainName)) {
            String ntlmAuthDom = (String)session.getAttribute("NTLM_DOMAIN");
            this.loginName = (String)session.getAttribute("NTLM_USER");
            Properties properties = ADAuthHandler.getDomainDetails(ntlmAuthDom, "DOMAIN_FLAT_NAME");
            serverName = properties.getProperty("SERVER_NAME");
            this.domainName = properties.getProperty("DOMAIN_NAME");
         }

         new Long(-1L);
         boolean isCaptchaVerified = false;
         if (this.domainName == null
            || "".equals(this.domainName)
            || !this.domainName.equalsIgnoreCase("ADSelfService Plus Authentication") && isOtherLoginAttrEnabled) {
            this.inputUserName = this.loginName;
            this.inputDomainName = this.domainName;
            if ((!"true".equalsIgnoreCase(sso) || !"success".equals(session.getAttribute("NTLM"))) && !isSAMLIDPSSOLogin) {
               CaptchaUtil.verifyCaptchaOnLogin(this.loginName, this.domainName, this.request);
               isCaptchaVerified = true;
            }

            Hashtable names = UserUtil.getUserNameAndDomainName(this.loginName, this.domainName);
            this.loginName = (String)names.get("userName");
            this.domainName = (String)names.get("domainName");
            Properties userProp = (Properties)names.get("userProp");
            if (userProp != null) {
               isMultipleAccountsMatched = (Boolean)userProp.get("multipleAccountsMatched");
            }

            if (userProp.get("ERR_MSG") != null) {
               throw new LoginException(userProp.getProperty("ERR_MSG"));
            }

            if (this.domainName == "" || this.domainName == null) {
               String exceptionMsgKey = "adssp.login.common.error.no_such_account_for_choosen_domain";
               this.accountDO = ADAuthHandler.getAccountDO(this.loginName, "ADSelfService Plus Authentication", this.serviceName);
               if (this.accountDO.containsTable("AaaAccount") && this.accountDO.containsTable("AaaPassword")) {
                  exceptionMsgKey = "adssp.login.common.error.adssp_user.no_such_account_for_choosen_domain";
               }

               throw new LoginException(exceptionMsgKey);
            }

            if (isMultipleAccountsMatched) {
               this.domainName = "";
               throw new LoginException("adssp.login.common.error.multiple_accounts_matched");
            }
         }

         if (!"true".equalsIgnoreCase(sso) || !"success".equals(session.getAttribute("NTLM"))) {
            if (!this.domainName.equals("ADSelfService Plus Authentication")) {
               if (this.loginName.indexOf("\\") != -1 || this.loginName.indexOf("@") != -1) {
                  Hashtable namesx = UserUtil.getLogonNameFromUPN(this.loginName);
                  if (namesx.get("userName") != "" && namesx.get("domainName") != "") {
                     this.loginName = (String)namesx.get("userName");
                     this.domainName = (String)namesx.get("domainName");
                  }
               }

               serverName = ADAuthHandler.getDomainDetails(this.domainName, "DOMAIN_NAME").getProperty("SERVER_NAME");
            }

            if (!isSAMLIDPSSOLogin && !isCaptchaVerified) {
               CaptchaUtil.verifyCaptchaOnLogin(this.loginName, this.domainName, this.request);
            }
         }

         try {
            this.accountDO = AuthDBUtil.getAccountDO(this.loginName, this.serviceName, this.domainName);
            ADSAuthenticatorUtil.isValidAccount(this.accountDO);
         } catch (LoginException var45) {
            if (var45.getMessage().equals("ads.login.authentication_error_user_is_disabled")) {
               throw var45;
            }
         }

         Long userLoginId = ADSSPUserHandler.getLoginId(this.loginName, this.domainName);
         if (userLoginId != null) {
            Long var56;
            if (ADSSPRoleHandler.isADSSPUser(userLoginId)) {
               var56 = PolicyHandler.getTechnicianPolicyID();
            } else {
               var56 = PolicyHandler.getPolicyId(userLoginId);
            }

            if (var56 != null && MFAUtil.isUserBlocked(var56, userLoginId)) {
               loginStatus = "fail";
               result = false;
               throw new LoginException("adssp.security.que.rp.ua.page.account.blocked_state");
            }
         }

         JSONObject ppeValidationResult = new JSONObject();
         Long var57;
         if (this.domainName.equals("ADSelfService Plus Authentication")) {
            this.domainName = "ADSelfService Plus Authentication";
            logger.log(Level.INFO, "authenticate invoked with loginName and password");
            this.password = ClientEncryptionHandler.getPlainText(this.password);
            Row passwordRow = null;
            var57 = PolicyHandler.getTechnicianPolicyID();
            session.setAttribute("POLICY_ID", var57);

            try {
               this.accountDO = ADAuthHandler.getAccountDO(this.loginName, "ADSelfService Plus Authentication", this.serviceName);
               if (this.accountDO == null) {
                  throw new PAMException("adssp.login.common.error.dataobject_null");
               }

               if (!this.accountDO.containsTable("AaaAccount")) {
                  throw new LoginException("adssp.login.common.error.no_such_account_for_choosen_domain");
               }

               if (!this.accountDO.containsTable("AaaPassword")) {
                  throw new LoginException("adssp.login.common.error.no_password_configured");
               }

               if (this.accountDO != null && this.accountDO.containsTable("AaaLogin")) {
                  Row row = this.accountDO.getRow("AaaLogin");
                  Long loginId = (Long)row.get("LOGIN_ID");

                  try {
                     LicenseUtil.consumeDefaultUserLicenseIfNot(loginId);
                  } catch (Exception var44) {
                     throw new LoginException("adssp.exception.java.license.license_exceeded_contact_admin");
                  }
               }

               passwordRow = this.accountDO.getFirstRow("AaaPassword");
            } catch (DataAccessException var47) {
               throw new PAMException("adssp.login.common.error.dataaccess_exception", var47);
            }

            String passwordFromDb = (String)passwordRow.get("PASSWORD");
            String salt = (String)passwordRow.get("SALT");
            String algorithm = (String)passwordRow.get("ALGORITHM");
            if (algorithm == null || !algorithm.equals("MD5") && !algorithm.equalsIgnoreCase("bcrypt")) {
               throw new PAMException("adssp.login.common.error.unknown_algorithm");
            }

            String encPassword = AuthUtil.getEncryptedPassword(this.password, salt, algorithm);
            logger.log(Level.FINEST, "comparing encrypted passwords : {0} , {1}", new Object[]{passwordFromDb, encPassword});
            result = passwordFromDb.equals(encPassword);
            if (!result) {
               loginStatus = "fail";
               throw new LoginException("adssp.login.common.error.incorrect_password");
            }

            var57 = PolicyHandler.getTechnicianPolicyID();
            String samlReqId = CommonUtil.getCookie(this.request, "SAML_REQ_ID");
            String oauthReqId = CommonUtil.getCookie(this.request, "OAUTH_REQUEST_ID");
            if (!StringUtil.isEmpty(samlReqId) || !StringUtil.isEmpty(oauthReqId)) {
               Boolean isSamlLogin = !StringUtil.isEmpty(samlReqId);
               Long appConfigId;
               if (isSamlLogin) {
                  JSONObject samlRequestData = SSOSAMLHandler.getSAMLReqData(samlReqId);
                  appConfigId = samlRequestData.getLong("APP_CONFIG_ID");
               } else {
                  JSONObject oauthRequest = IDMOAuthHandler.getOAuthRequestParams(oauthReqId);
                  appConfigId = oauthRequest.getLong("APP_CONFIG_ID");
               }

               new IDMApplicationsDataProviderImpl()
                  .auditUnassignedApplicationAccess(this.request, appConfigId, this.loginName, this.domainName, var57, isSamlLogin);
               if (isSamlLogin) {
                  this.auditType = "adssp.reports.audit_report.user_attempts.type_saml_sso_login";
                  throw new LoginException("adssp.login.common.error.sso_login_permission_denied");
               }

               if (!StringUtil.isEmpty(oauthReqId)) {
                  this.auditType = "adssp.reports.audit_report.user_attempts.type_oauth_sso_login";
                  throw new LoginException("idmf.iamapps.sso.oauth.error.user_not_assigned");
               }
            }

            loginStatus = "success";
            if (PPEHandler.isForceCpEnabledForUsageScenario(this.request, var57)) {
               ppeValidationResult = PPEHandler.validatePasswordPolicy(this.password, "", var57, this.loginName);
               session.setAttribute("TECHNICIAN_MUST_CHANGE_PWD", !ppeValidationResult.optBoolean("pwdCheckResult"));
            }
         } else {
            String status = null;
            String isSSLEnabled = ADSSPPersUtil.checkLDAPSSL();
            if ("true".equalsIgnoreCase(sso) && "success".equals(session.getAttribute("NTLM"))) {
               session.setAttribute("isAuthenticatedViaSSO", "true");
               result = true;
               session.removeAttribute("NTLM");
            } else if (isSAMLIDPSSOLogin) {
               String samlUserName = (String)this.request.getSession().getAttribute("SAML_USER_NAME");
               String actualUserName = this.request.getParameter("j_username");
               this.request.getSession().removeAttribute("SAML_USER_NAME");
               if (samlUserName == null || actualUserName == null || !samlUserName.equals(actualUserName)) {
                  this.errMsg = "adssp.login.common.error.saml_auth_user_mismatch";
                  throw new LoginException("adssp.login.common.error.saml_auth_failed");
               }

               try {
                  ADSSAMLAuthenticator adsSamlAuthenticator = new ADSSAMLAuthenticator(this.loginName, this.domainName);
                  result = adsSamlAuthenticator.authenticate();
               } catch (LoginException var46) {
                  String errorMessage = var46.getMessage();
                  if (!errorMessage.equals("adssp.login.common.error.must_change_pwd")) {
                     throw new LoginException(errorMessage);
                  }

                  result = true;
                  status = var46.getMessage();
               }
            } else {
               this.password = ClientEncryptionHandler.getPlainText(this.password);
               if ("true".equalsIgnoreCase(ADSSPPersUtil.getSyMParameter("SINGLE_LOGIN"))) {
                  result = false;
               } else {
                  result = ADHandler.DomainUserSSPLogonAuth(serverName, this.domainName, this.loginName, this.password, isSSLEnabled);
               }
            }

            logger.log(Level.INFO, "Authentication Result for User {0} is {1}.", new Object[]{this.loginName, result});
            String auth = null;
            if (!result) {
               Properties statusProp = ADHandler.DomainUserADAuth(serverName, this.domainName, this.loginName, this.password, isSSLEnabled);
               auth = statusProp.getProperty("IsAuthenticated");
               status = statusProp.getProperty("Status");
               String bindError = statusProp.getProperty("Bind_Error");
               if (status == null || bindError != null && bindError.equalsIgnoreCase("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
                  status = statusProp.getProperty("Bind_Error");
               }

               result = auth != null && !auth.equalsIgnoreCase("false");
               if (!result) {
                  loginStatus = "fail";
                  throw new LoginException(
                     status == null
                        ? "adssp.login.common.error.invalid_login"
                        : (status.equals("adssp.error.native.incorrect_password") ? "adssp.login.common.error.incorrect_password" : getLoginStatusMsg(status))
                  );
               }
            }

            loginStatus = "success";
            String sid = "";

            try {
               Long loginUserId = ADSSPUserHandler.getLoginId(this.loginName, this.domainName);
               boolean isDomainUserTechnician = ADSSPRoleHandler.isDomainUserTechnician(loginUserId);
               if (!isDomainUserTechnician && LicenseUtil.isFreeToolModule()) {
                  throw new LoginException("adssp.login.freetool.domain_user_login");
               }

               Hashtable polPermission = isValidDomainUser(this.loginName, this.domainName);
               var57 = (Long)polPermission.get("policyId");
               sid = (String)polPermission.get("objectSID");
               String oauthReqIdx = CommonUtil.getCookie(this.request, "OAUTH_REQUEST_ID");
               String samlReqIdx = CommonUtil.getCookie(this.request, "SAML_REQ_ID");
               if (!StringUtil.isEmpty(samlReqIdx) || !StringUtil.isEmpty(oauthReqIdx)) {
                  Long appConfigIdx;
                  if (samlReqIdx != null) {
                     JSONObject samlRequestData = SSOSAMLHandler.getSAMLReqData(samlReqIdx);
                     appConfigIdx = samlRequestData.getLong("APP_CONFIG_ID");
                  } else {
                     JSONObject oauthRequest = IDMOAuthHandler.getOAuthRequestParams(oauthReqIdx);
                     appConfigIdx = oauthRequest.getLong("APP_CONFIG_ID");
                  }

                  boolean isInvalidPolicy = true;
                  if (var57 != null) {
                     JSONObject userDetails = new JSONObject();
                     userDetails.put("DOMAIN_NAME", this.domainName);
                     userDetails.put("LOGIN_NAME", this.loginName);
                     userDetails.put("LOGIN_ID", loginUserId);
                     userDetails.put("POLICY_ID", var57);
                     isInvalidPolicy = !IDMAPIFactory.getIdmApplicationsImpl().isAppAssignedForEntity(userDetails, appConfigIdx);
                  }

                  if (isInvalidPolicy) {
                     this.needAudit = false;
                     Boolean isSamlLoginx = !StringUtil.isEmpty(samlReqIdx);
                     new IDMApplicationsDataProviderImpl()
                        .auditUnassignedApplicationAccess(this.request, appConfigIdx, this.loginName, this.domainName, var57, isSamlLoginx);
                     if (isSamlLoginx) {
                        this.auditType = "adssp.reports.audit_report.user_attempts.type_saml_sso_login";
                        throw new LoginException("adssp.login.common.error.sso_login_permission_denied");
                     }

                     this.auditType = "adssp.reports.audit_report.user_attempts.type_oauth_sso_login";
                     throw new LoginException("idmf.iamapps.sso.oauth.error.user_not_assigned");
                  }
               }

               this.loginName = (String)polPermission.get("samAccountName");
               ArrayList groupGUIDList = GroupUtil.getGroupsGUIDListFromDN((ArrayList)polPermission.get("userGroups"), this.domainName);
               this.sessionHash.put("USER_DN", (String)polPermission.get("distinguishedName"));
               this.sessionHash.put("userGroups", polPermission.get("userGroups"));
               this.sessionHash.put("userGroupsGuid", groupGUIDList);
               if (!this.isSessionNeedToSet) {
                  this.request.setAttribute("POLICY_ID", var57);
               }
            } catch (LoginException var48) {
               throw new LoginException(var48.getMessage());
            } catch (Exception var49) {
               this.errMsg = var49.getMessage();
               this.errMsg = this.errMsg == null ? "adssp.login.common.error.invalid_login" : this.errMsg;
               throw new LoginException(this.errMsg);
            }

            boolean isSSOLogin = MFAUtil.hasSSOAPPSMFASession(this.request);
            this.accountDO = ADAuthHandler.getAccountDO(this.loginName, this.domainName, this.serviceName);
            if (this.accountDO != null && !this.accountDO.isEmpty()) {
               Row row = this.accountDO.getRow("AaaLogin");
               Long loginId = (Long)row.get("LOGIN_ID");

               try {
                  LicenseUtil.consumeDefaultUserLicenseIfNot(loginId, isSSOLogin ? LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() : null);
               } catch (Exception var41) {
                  throw new LoginException("adssp.exception.java.license.license_exceeded_contact_admin");
               }
            } else {
               try {
                  ADSSPUserHandler.addDomainUser(this.loginName, this.domainName, isSSOLogin ? LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() : null);
                  this.accountDO = ADAuthHandler.getAccountDO(this.loginName, this.domainName, this.serviceName);
               } catch (ADSSPException var42) {
                  this.errMsg = var42.getMessage();
                  throw new LoginException(var42.getMessage(this.request));
               } catch (Exception var43) {
                  throw new LoginException(var43.getMessage());
               }
            }

            if (!isSAMLIDPSSOLogin
               && !"true".equals(session.getAttribute("isAuthenticatedViaSSO"))
               && var57 != null
               && PPEHandler.isForceCpEnabledForUsageScenario(this.request, var57)) {
               Long loginId = ADSSPUserHandler.getLoginId(this.loginName, this.domainName);
               Boolean chCantCP = ADHandler.checkCantChangePassword(this.domainName, loginId, sid);
               if (!chCantCP) {
                  ppeValidationResult = PPEHandler.validatePasswordPolicy(this.password, "", var57, this.loginName);
               }
            }

            if (result
               && (
                  !ppeValidationResult.optBoolean("pwdCheckResult", true)
                     || status != null
                        && (
                           status.equals("adssp.error.native.user_must_change_pwd")
                              || status.equals("adssp.error.native.user_pwd_expired")
                              || status.equals("adssp.login.common.error.must_change_pwd")
                        )
               )) {
               if (!this.domainName.equals("ADSelfService Plus Authentication") && !"true".equals(session.getAttribute("isAuthenticatedViaSSO"))) {
                  Long loginId = ADSSPUserHandler.getLoginId(this.loginName, this.domainName);
                  com.adventnet.sym.adsm.common.server.configuration.PPEHandler.updatePasswordHistory(loginId, this.password, var57);
               }

               session.removeAttribute("ADMP_SESSION_LOGIN_ID");
               session.removeAttribute("POLICY_ID");
               throw new LoginException("adssp.login.common.error.must_change_pwd");
            }
         }

         if (this.isSessionNeedToSet) {
            session.setAttribute("DOMAIN_NAME", this.domainName);
            this.setSessionAttributes(this.accountDO, session, this.sessionHash, var57);
         }
      } catch (LoginException var50) {
         this.request.setAttribute("LOGIN_NAME", this.loginName);
         this.request.setAttribute("DOMAIN_NAME", this.domainName);
         session.removeAttribute("POLICY_ID");
         String errorMessage = var50.getMessage();
         if (errorMessage.equals("adssp.error.native.domainutil.servers_not_operational")) {
            errorMessage = "adssp.custom.error.text.servers_not_operational";
         }

         if (this.errMsg == null || "".equals(this.errMsg)) {
            this.errMsg = errorMessage;
         }

         if (!"adssp.login.common.error.no_such_account_for_choosen_domain".equalsIgnoreCase(this.errMsg)
            && !"adssp.login.common.error.adssp_user.no_such_account_for_choosen_domain".equalsIgnoreCase(this.errMsg)) {
            throw new LoginException(errorMessage);
         }

         if (isSAMLIDPSSOLogin) {
            throw new LoginException("adssp.login.common.error.invalid_saml_login");
         }

         throw new LoginException("adssp.login.common.error.invalid_login");
      } catch (Exception var51) {
         this.errMsg = var51.getMessage();
         session.removeAttribute("POLICY_ID");
         logger.log(Level.SEVERE, " Exception in authenticate():: " + this.errMsg, (Throwable)var51);
         if ("adssp.login.restricted".equals(this.errMsg) || "adssp.login.common.error.invalid_login".equals(this.errMsg)) {
            throw new LoginException(this.errMsg);
         }
      } finally {
         this.loginName = StringUtil.isEmpty(this.loginName) ? this.inputUserName.toLowerCase() : this.loginName.toLowerCase();
         CaptchaUtil.updateLoginStatus(this.loginName, this.domainName, this.request, loginStatus);
         if (this.needAudit && this.isAPIAuthentication) {
            int statusx = 0;
            if ("".equals(this.errMsg) || Arrays.asList(POST_PROCESS_EXCEPTIONS).contains(this.errMsg)) {
               statusx = 1;
            }

            if (this.errMsg.equals("adssp.login.common.error.incorrect_password") && !LicenseUtil.isFreeToolModule()) {
               statusx = LoginUtil.isBlockingModuleEnabled(this.loginName, this.domainName) ? 2 : statusx;
               session.setAttribute("IS_MODULE_BLOCKING_ENABLED", statusx == 2);
            }

            AuditAPI.getInstance()
               .addUserAttemptsAuditLog(
                  com.manageengine.adssp.server.util.CommonUtil.getIPAddress(this.request),
                  ReportUtil.getSSPAccessMode(this.request),
                  this.loginName,
                  this.domainName,
                  this.auditType,
                  this.errMsg,
                  System.currentTimeMillis(),
                  statusx,
                  (Long)session.getAttribute("POLICY_ID")
               );
            this.needAudit = false;
         }
      }

      return result;
   }

   private static JSONObject getUserLoginDetails(String loginName, String domainName) throws LoginException {
      boolean isMultipleAccountsMatched = false;
      Boolean isOtherLoginAttrEnabled = false;
      if (ADSSPPersUtil.getSyMParameter("otherLoginAttributes").equals("true")) {
         isOtherLoginAttrEnabled = true;
      }

      String serverName = ADAuthHandler.getDomainDetails(domainName, "DOMAIN_NAME").getProperty("SERVER_NAME");
      if (isOtherLoginAttrEnabled) {
         Properties multiLoginProp = multiLoginProcessor(loginName, domainName, isOtherLoginAttrEnabled);
         loginName = (String)multiLoginProp.get("loginName");
         domainName = (String)multiLoginProp.get("domainName");
         isMultipleAccountsMatched = (Boolean)multiLoginProp.get("isMultipleAccountsMatched");
         serverName = (String)multiLoginProp.get("serverName");
         if (isMultipleAccountsMatched) {
            throw new LoginException("adssp.login.common.error.multiple_accounts_matched");
         }
      }

      JSONObject object = new JSONObject();

      try {
         object.put("loginName", loginName);
         object.put("domainName", domainName);
         object.put("serverName", serverName);
      } catch (JSONException var7) {
         logger.log(Level.SEVERE, " Exception in getUserLoginDetails :: " + var7.getMessage(), (Throwable)var7);
      }

      return object;
   }

   public static String getLoginStatusMsg(String key) {
      String val = "";
      if (key.equals("adssp.error.native.invalid_login")) {
         val = "adssp.login.common.error.invalid_login";
      }

      if (key.equals("adssp.error.native.user_account_locked")) {
         val = "adssp.login.common.error.acc_has_locked";
      } else if (key.equals("adssp.error.native.user_account_expired")) {
         val = "adssp.login.common.error.acc_has_expired";
      } else if (key.equals("adssp.error.native.user_account_disabled")) {
         val = "adssp.login.common.error.acc_has_disabled";
      } else if (key.equals("adssp.error.native.user_logon_hrs_restricted")) {
         val = "adssp.login.common.error.acc_has_restricted";
      } else if (key.equals("adssp.error.native.user_pwd_expired")) {
         val = "adssp.login.common.error.pwd_expired";
      } else if (key.equals("adssp.login.common.error.multiple_accounts_matched")) {
         val = "adssp.login.common.error.multiple_accounts_matched";
      } else if (key.equals("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
         val = "adssp.custom.error.text_service_acc_expired";
      } else if (key.equals("adssp.error.native.domainutil.servers_not_operational")) {
         val = "adssp.custom.error.text.servers_not_operational";
      } else {
         val = "adssp.login.common.error.invalid_login";
      }

      return val;
   }

   public void setSessionAttributes(DataObject accountDO, HttpSession session, Hashtable sessionHash, Long policyId, String domainName) throws LoginException {
      this.domainName = domainName;
      this.setSessionAttributes(accountDO, session, sessionHash, policyId);
   }

   public void setSessionAttributes(DataObject accountDO, HttpSession session, Hashtable sessionHash, Long policyId, HttpServletRequest request) throws LoginException {
      this.request = request;
      this.setSessionAttributes(accountDO, session, sessionHash, policyId);
   }

   @Override
   public void setSessionAttributes(DataObject accountDO, HttpSession session, Hashtable sessionHash, Long policyId) throws LoginException {
      logger.fine("Entering method: setSessionAttributes");

      try {
         Row row = accountDO.getRow("AaaLogin");
         ADSSPResourceBundle rb = this.request != null ? ResourceBundleMgr.getInstance().getBundle(this.request) : ResourceBundleMgr.getInstance().getBundle();
         String loginName = (String)row.get("NAME");
         String domainName = (String)row.get("DOMAINNAME");
         ArrayList groupGUIDList = sessionHash.containsKey("userGroupsGuid") ? (ArrayList)sessionHash.get("userGroupsGuid") : new ArrayList();
         if (groupGUIDList.size() == 0 && !"ADSelfService Plus Authentication".equals(domainName)) {
            groupGUIDList = GroupUtil.getGroupsGUIDListFromDN((ArrayList)sessionHash.get("userGroups"), domainName);
         }

         session.setAttribute("ROLES", ADSSPRoleHandler.getRoles(this.request, policyId, loginName, domainName, groupGUIDList));
         Long loginId = (Long)row.get("LOGIN_ID");
         session.setAttribute("ADMP_SESSION_LOGIN_ID", loginId);
         session.setAttribute("POLICY_ID", policyId);
         session.setAttribute("licenseMessage", "false");
         session.setAttribute("DOMAIN_NAME", domainName);
         Enumeration e = sessionHash.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            session.setAttribute(key, sessionHash.get(key));
         }

         this.isUserHasEnrollPermission(loginId, policyId, session);
         session.setAttribute("CUSTOM_DATE_FORMAT", TimeZoneUtil.getCustomDateFormat(loginId, this.request));
         session.setAttribute(
            "ADMP_AAA_DETAILS", ADSSPRoleHandler.getAAADetails(row, ResourceBundleMgr.getInstance().getBundle(rb.getLocale()), policyId, session)
         );
         ADSSPUserHandler.validateUserPersonalDetails(loginId);
         if (!"ADSelfService Plus Authentication".equals(domainName) && !"true".equals(session.getAttribute("isAuthenticatedViaSSO"))) {
            session.removeAttribute("isAuthenticatedViaSSO");
            com.adventnet.sym.adsm.common.server.configuration.PPEHandler.updatePasswordHistory(loginId, this.password, policyId);
         }

         if (this.sessionHash == null) {
            this.sessionHash = sessionHash;
         }

         session.setAttribute(
            "HIDE_ENROLLMENT_TAB", MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "ENROLLMENT").optString("PERMIT_QA_CONFIG").equals("1")
         );
      } catch (ADSSPException var17) {
         throw new LoginException(var17.getMessage());
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "ADMPADAuthenticator ErrorMessage : " + var18.getMessage());
      } finally {
         logger.fine("Exiting method: setSessionAttributes");
      }
   }

   public static Hashtable isValidDomainUser(String loginName, String domainName) throws LoginException {
      logger.fine("Entering method: isValidDomainUser");
      Hashtable polPermission = null;

      try {
         List<String> attributes = new ArrayList<>(
            Arrays.asList("samAccountName", "distinguishedName", "objectGUID", "memberOf", "primaryGroupID", "objectSID", "displayName", "name")
         );
         attributes.addAll(SecondaryAttributesHandler.getAttributes(domainName, "MAIL"));
         attributes.addAll(SecondaryAttributesHandler.getAttributes(domainName, "MOBILE"));
         Properties userPro = com.adventnet.sym.adsm.common.server.util.UserUtil.getUserObjectDetails(
            loginName, domainName, attributes.toArray(new String[attributes.size()]), true
         );
         if (userPro.isEmpty()) {
            throw new LoginException("USER_NOT_FOUND");
         }

         String userDN = ((String)((ArrayList)userPro.get("distinguishedName")).get(0)).toLowerCase();
         String objGUID = (String)((ArrayList)userPro.get("objectGUID")).get(0);
         String objSID = (String)((ArrayList)userPro.get("objectSID")).get(0);
         String samAccountName = (String)((ArrayList)userPro.get("samAccountName")).get(0);
         ArrayList userGroups = (ArrayList)userPro.get("memberOf");
         String primaryGroup = GroupUtil.getPrimaryGroup(domainName, (String)((ArrayList)userPro.get("primaryGroupID")).get(0));
         if (primaryGroup != null) {
            userGroups.add(primaryGroup);
         }

         polPermission = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.checkUserPermission(domainName, userDN, userGroups);
         boolean isUserDNPermitted = (Boolean)polPermission.get("status");
         boolean isUserRestrict = com.adventnet.sym.adsm.common.server.admin.PolicyHandler.isUserRestricted(objGUID);
         ArrayList groupGUIDList = TechnicianUtil.hasDomainGroupRole(domainName) ? GroupUtil.getGroupsGUIDListFromDN(userGroups, domainName) : new ArrayList();
         boolean isTechUser = LicensedUsersHandler.isTechnicanUser(loginName, domainName, groupGUIDList) != null;
         logger.log(
            Level.INFO,
            "IsUserDNPermittedInPolicy : "
               + isUserDNPermitted
               + ", IsUserRestricted : "
               + isUserRestrict
               + ", userDN : "
               + userDN
               + ", isTechUser : "
               + isTechUser
               + ", userGoups : "
               + userGroups
               + ", Policy Id for the user  "
               + polPermission.get("policyId")
         );
         if (!isUserDNPermitted && !isTechUser) {
            throw new LoginException("adssp.login.common.error.permission_denied");
         }

         if (isUserRestrict) {
            throw new LoginException("adssp.login.common.error.permission_denied_restrict");
         }

         polPermission.put("distinguishedName", userDN);
         polPermission.put("objectGUID", objGUID);
         polPermission.put("samAccountName", samAccountName);
         polPermission.put("objectSID", objSID);
         if (userGroups != null && !userGroups.isEmpty()) {
            polPermission.put("userGroups", userGroups);
            polPermission.put("userGroupsGuid", groupGUIDList);
         }
      } catch (LoginException var18) {
         throw new LoginException(var18.getMessage());
      } finally {
         logger.fine("Exiting method: isValidDomainUser");
      }

      return polPermission;
   }

   private static Properties multiLoginProcessor(String loginName, String domainName, Boolean isOtherLoginAttrEnabled) {
      logger.fine("Entering method: multiLoginProcessor");
      Properties userPro = com.adventnet.sym.adsm.common.server.util.UserUtil.getUserObjectDetails(
         loginName,
         domainName,
         new String[]{"distinguishedName", "memberOf", "primaryGroupID", "objectSID", "objectGUID", "samAccountName"},
         true,
         isOtherLoginAttrEnabled
      );
      Boolean isMultipleAccountsMatched = false;
      if (userPro != null && userPro.size() > 0) {
         if (userPro.containsKey("samAccountName")) {
            loginName = (String)((ArrayList)userPro.get("samAccountName")).get(0);
         }

         if (userPro.containsKey("domainName")) {
            domainName = (String)userPro.get("domainName");
         }

         if (userPro.containsKey("multipleAccountsMatched")) {
            isMultipleAccountsMatched = (Boolean)userPro.get("multipleAccountsMatched");
         }
      }

      Properties properties = ADAuthHandler.getDomainDetails(domainName, "DOMAIN_NAME");
      String serverName = properties.getProperty("SERVER_NAME");
      Properties multiLoginProp = new Properties();
      multiLoginProp.put("loginName", loginName);
      multiLoginProp.put("domainName", domainName);
      multiLoginProp.put("isMultipleAccountsMatched", isMultipleAccountsMatched);
      multiLoginProp.put("serverName", serverName);
      logger.fine("Exiting method: multiLoginProcessor");
      return multiLoginProp;
   }
}
