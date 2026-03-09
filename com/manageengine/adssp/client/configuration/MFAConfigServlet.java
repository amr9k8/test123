package com.manageengine.adssp.client.configuration;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.sym.adsm.common.server.reports.ServerThreadPool;
import com.adventnet.sym.adsm.common.server.util.DNSIPCache;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.adssp.client.util.ClientUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.Handler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.PERMISSION;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentListener;
import com.manageengine.adssp.server.configuration.logonagent.mfa.EndpointMFAEnforceListener;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.SmartCardConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler.MFAModule;
import com.manageengine.adssp.server.configuration.mfa.endpoint.MachineMFAHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OWAMFAHandler;
import com.manageengine.adssp.server.configuration.mfa.endpoint.RadiusMFAHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_FEATURES;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.ADQuestionsAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.CustomTOTPAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.MultiFactAuthenticatorInterface;
import com.manageengine.adssp.server.mfa.authenticators.SQAAuthenticator;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.reports.license.LicenseReportHandler;
import com.manageengine.adssp.server.selfservice.securelink.SendSecureLink;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil.WHITE_LISTED_FILE_PATHS;
import com.manageengine.idmf.fw.mfa.backupcode.BackupVerificationCodeHandler;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MFAConfigServlet {
   private static Logger logger = Logger.getLogger(MFAConfigServlet.class.getName());
   private static volatile MFAConfigServlet instance = null;

   public static MFAConfigServlet getInstance() {
      if (instance == null) {
         synchronized (MFAConfigServlet.class) {
            if (instance == null) {
               instance = new MFAConfigServlet();
            }
         }
      }

      return instance;
   }

   public void setAuthConfiguration(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long reqPolicyId = requestObject.optLong("policyId");
         Long reqSmartCardId = requestObject.optLong("SMARTCARD_ID");
         Long reqUpdateSmartCardId = requestObject.has("UDPATE_SMARTCARD_CONFIG")
            ? new JSONObject(requestObject.optString("UDPATE_SMARTCARD_CONFIG")).optLong("SMARTCARD_ID")
            : null;
         if (requestObject.has("policyId") && !PrivilegeAuthorizer.isAuthorizedForPolicy(reqPolicyId)) {
            throw new ADSSPException("ads.restapi.error.user_not_authorized");
         }

         if (request.getParameter("RSA_CONFIG") != null) {
            requestObject.remove("RSA_CONFIG");
            JSONObject rsaConfigObj = new JSONObject(request.getParameter("RSA_CONFIG"));
            requestObject = JSONUtil.appendJSON(requestObject, rsaConfigObj);
            int integType = requestObject.optInt("INTEGRATION_TYPE");
            if (1 == integType) {
               JSONObject requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
               JSONObject fileJson = requestParams.has("REQUEST_ITEMS")
                  ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "RSA_SD_CONF")
                  : FileUtil.getFileFromRequest(request, "RSA_SD_CONF");
               requestObject.put("RSA_SD_CONF", fileJson);
            }
         } else if (request.getParameter("CUSTOM_TOTP_CONFIG") != null) {
            requestObject.remove("CUSTOM_TOTP_CONFIG");
            JSONObject customTOTPConfigObj = new JSONObject(request.getParameter("CUSTOM_TOTP_CONFIG"));
            requestObject = JSONUtil.appendJSON(requestObject, customTOTPConfigObj);
            File logoFile = com.manageengine.adssp.server.util.file.FileUtil.getFileFromRequest(request, "UPLOADED_FILE");
            if (logoFile != null) {
               String fileExtension = com.manageengine.adssp.server.util.file.FileUtil.getFileExtension(
                  ClientUtil.getUploadedFileName(request, "UPLOADED_FILE")
               );
               String logoName = "custom_totp_logo_" + System.currentTimeMillis() + "." + fileExtension;
               com.manageengine.adssp.server.util.file.FileUtil.storeFile(
                  logoFile, TOTPUtil.LOGO_LOCATION, logoName, WHITE_LISTED_FILE_PATHS.AUTHENTICATOR_LOGO
               );
               logoName = TOTPUtil.LOGO_RELATIVE_PATH + logoName;
               requestObject.put("AUTH_LOGO", logoName);
            } else if (requestObject.optLong("CONFIG_ID") <= 0L) {
               String logoName = TOTPUtil.LOGO_RELATIVE_PATH + "totp-default-logo.png";
               requestObject.put("AUTH_LOGO", logoName);
            }
         }

         Long verificationId = requestObject.has("CUSTOM_TOTP_CONFIG")
            ? new JSONObject(requestObject.getString("CUSTOM_TOTP_CONFIG")).getLong("AUTHENTICATOR_ID")
            : (
               requestObject.has("TOTP_CONFIG")
                  ? new JSONObject(requestObject.getString("TOTP_CONFIG")).getLong("AUTHENTICATOR_ID")
                  : (
                     requestObject.has("SAML_IDP_CONFIG")
                        ? new JSONObject(requestObject.getString("SAML_IDP_CONFIG")).getLong("AUTHENTICATOR_ID")
                        : (
                           requestObject.has("FIDO_AUTH_CONFIG")
                              ? new JSONObject(requestObject.getString("FIDO_AUTH_CONFIG")).getLong("AUTHENTICATOR_ID")
                              : requestObject.getLong("AUTHENTICATOR_ID")
                        )
                  )
            );
         LicenseManager licenseMgr = LicenseManager.getInstance();
         if (licenseMgr.getLicenseProductVersion(null) >= 6.0 && (licenseMgr.isFree() || licenseMgr.isStandard())) {
            if (verificationId.equals(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
               if (requestObject.getBoolean("IS_HARDWARE_TOKEN")) {
                  throw new ADSSPException("adssp.tabcomponents.license.authenticators_hardware_totp");
               }
            } else if (!LicenseComponentUtil.isAuthenticatorLicensed(verificationId, reqPolicyId)) {
               throw new ADSSPException("adssp.common.text.eval_profess2");
            }
         }

         if (requestObject.has("SMARTCARD_ID") && !reqPolicyId.equals(SmartCardConfigHandler.getPolicyId(reqSmartCardId))
            || requestObject.has("UDPATE_SMARTCARD_CONFIG") && !reqPolicyId.equals(SmartCardConfigHandler.getPolicyId(reqUpdateSmartCardId))) {
            throw new ADSSPException("ads.restapi.error.user_not_authorized");
         }

         if (request.getParameter("SAML_IDP_CONFIG") != null) {
            File uploadMetadataFile = ClientUtil.getFileFromRequest(request, "uploadMetadataFile");
            MFAConfigurationHandler.prePopulateDataFromRequest(request, requestObject, responseObject, uploadMetadataFile);
         } else if (request.getParameter("SMARTCARD_CONFIG") != null) {
            JSONObject requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
            JSONObject certFileJson = requestParams.has("REQUEST_ITEMS")
               ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "CERTIFICATE_PATH")
               : FileUtil.getFileFromRequest(request, "CERTIFICATE_PATH");
            requestObject.put("SMART_CARD_CERT", certFileJson);
         } else if (request.getParameter("CUSTOM_TOTP_CONFIG") == null) {
            if (request.getParameter("FIDO_AUTH_CONFIG") != null) {
               CommonUtil.setNestedObjectProperty(requestObject, "FIDO_AUTH_CONFIG");
            } else if (request.getParameter("TOTP_CONFIG") != null) {
               JSONObject tOTPConfigObj = new JSONObject(request.getParameter("TOTP_CONFIG"));
               Iterator i1 = tOTPConfigObj.keys();

               while (i1.hasNext()) {
                  String tmp_key = (String)i1.next();
                  requestObject.put(tmp_key, tOTPConfigObj.get(tmp_key));
               }
            }
         } else {
            requestObject.remove("CUSTOM_TOTP_CONFIG");
            JSONObject customTOTPConfigObj = new JSONObject(request.getParameter("CUSTOM_TOTP_CONFIG"));
            Iterator i1 = customTOTPConfigObj.keys();

            while (i1.hasNext()) {
               String tmp_key = (String)i1.next();
               requestObject.put(tmp_key, customTOTPConfigObj.get(tmp_key));
            }

            File logoFile = com.manageengine.adssp.server.util.file.FileUtil.getFileFromRequest(request, "UPLOADED_FILE");
            if (logoFile != null) {
               String fileExtension = com.manageengine.adssp.server.util.file.FileUtil.getFileExtension(
                  ClientUtil.getUploadedFileName(request, "UPLOADED_FILE")
               );
               String logoName = "custom_totp_logo_" + System.currentTimeMillis() + "." + fileExtension;
               com.manageengine.adssp.server.util.file.FileUtil.storeFile(
                  logoFile, TOTPUtil.LOGO_LOCATION, logoName, WHITE_LISTED_FILE_PATHS.AUTHENTICATOR_LOGO
               );
               logoName = TOTPUtil.LOGO_RELATIVE_PATH + logoName;
               requestObject.put("AUTH_LOGO", logoName);
            } else if (requestObject.optLong("CONFIG_ID") <= 0L) {
               String logoName = TOTPUtil.LOGO_RELATIVE_PATH + "totp-default-logo.png";
               requestObject.put("AUTH_LOGO", logoName);
            }
         }

         if (requestObject.has("policyId")) {
            MFAConfigurationHandler.updateParams(requestObject, responseObject);
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: setAuthConfiguration :: Exception  - ", (Throwable)var16);
         responseObject.put("eSTATUS", var16.getMessage());
      }

      CommonUtil.setResponsePlainText(request, response, responseObject);
   }

   public void getMFASettings(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         if (request.getParameter("POLICY_ID") != null && PrivilegeAuthorizer.isAuthorizedForPolicy(requestObject.getLong("POLICY_ID"))) {
            MFAConfigurationHandler.getMFASettings(requestObject, responseObject);
         } else {
            responseObject.put("eSTATUS", "Invalid Params");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: getMFASettings :: Exception  - ", (Throwable)var6);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getTechnicianMFASettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      JSONObject tempResponseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long currentLoginId = AuthUtil.getUserCredential().getLoginId();
         if (ADSSPRoleHandler.isADSSPUser(currentLoginId)) {
            Long policyId = PolicyHandler.getTechnicianPolicyID();
            requestObject.put("POLICY_ID", policyId);
            MFAConfigurationHandler.getMFASettings(requestObject, tempResponseObject);
            JSONObject enrollmentAuthDetails = tempResponseObject.getJSONObject("ENROLLMENT_AUTH_DETAILS");
            enrollmentAuthDetails.remove("MANDATORY_AUTHS");
            enrollmentAuthDetails.remove("ENFORCE_ENROLLMENT");
            responseObject.put("ENROLLMENT_AUTH_DETAILS", enrollmentAuthDetails);
            responseObject.put("IS_LOGON_TFA_ENABLED", tempResponseObject.getBoolean("IS_LOGON_TFA_ENABLED"));
            responseObject.put("PRODUCT_MFA_NO_OF_FACTORS", tempResponseObject.getInt("PRODUCT_MFA_NO_OF_FACTORS"));
            JSONObject authenticatorDetails = (JSONObject)tempResponseObject.get("AUTHENTICATOR_DETAILS");
            JSONArray jsonArray = tempResponseObject.getJSONArray("TFA_DETAILS");
            List<Long> tfaEnabledAuth = new ArrayList<>();
            List<Long> tfaConfiguredAuth = new ArrayList<>();

            for (JSONObject jsonObject : jsonArray) {
               tfaConfiguredAuth.add(jsonObject.getLong("AUTHENTICATOR_ID"));
               if (jsonObject.getBoolean("IS_ENABLED")) {
                  tfaEnabledAuth.add(jsonObject.getLong("AUTHENTICATOR_ID"));
               }
            }

            JSONArray adminIdentityDetails = new JSONArray();

            for (int i = 0; i < MFAConfigurationHandler.SUPPORTED_TECHNICIAN_AUTH_METHODS.length; i++) {
               JSONObject json = new JSONObject();
               json.put("AUTHENTICATOR_ID", MFAConfigurationHandler.SUPPORTED_TECHNICIAN_AUTH_METHODS[i]);
               json.put(
                  "AUTHENTICATOR_NAME",
                  authenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.SUPPORTED_TECHNICIAN_AUTH_METHODS[i]))
                     .getString("AUTHENTICATOR_NAME")
               );
               json.put(
                  "AUTHENTICATOR_DISPLAY_NAME",
                  authenticatorDetails.getJSONObject(Long.toString(MFAConfigurationHandler.SUPPORTED_TECHNICIAN_AUTH_METHODS[i]))
                     .getString("AUTHENTICATOR_DISPLAY_NAME")
               );
               if (tfaConfiguredAuth.contains(MFAConfigurationHandler.SUPPORTED_TECHNICIAN_AUTH_METHODS[i])) {
                  json.put("IS_CONFIGURED", true);
                  if (tfaEnabledAuth.contains(MFAConfigurationHandler.SUPPORTED_TECHNICIAN_AUTH_METHODS[i])) {
                     json.put("IS_ENABLED", true);
                  }
               } else {
                  json.put("IS_CONFIGURED", false);
                  json.put("IS_ENABLED", false);
               }

               boolean isLicensed = true;
               long authId = MFAConfigurationHandler.SUPPORTED_TECHNICIAN_AUTH_METHODS[i];
               LicenseManager licenseManager = LicenseManager.getInstance();
               if (licenseManager.getLicenseProductVersion(null) >= 6.0 && licenseManager.isTrial()) {
                  List<Long> professionalAuth = new ArrayList<>(Arrays.asList(LicenseComponentUtil.PROFESSIONAL_SUPPORTED_AUTH_METHODS));
                  if (professionalAuth.contains(authId)) {
                     isLicensed = false;
                  }
               } else {
                  isLicensed = LicenseComponentUtil.isAuthenticatorLicensed(authId, policyId);
               }

               json.put("IS_LICENSED", isLicensed);
               adminIdentityDetails.put(json);
            }

            responseObject.put("ADMIN_TFA_DETAILS", adminIdentityDetails);
            responseObject.put("POLICY_ID", policyId);
            JSONArray colNames = new JSONArray();
            colNames.put("TFA_COOKIE_VALIDITY").put("TFA_TRUST_CHECKED").put("TFA_COOKIE_VALIDITY_TYPE");
            colNames.put("PRODUCT_MFA_SESSION_EXPIRY_TIME").put("PRODUCT_MFA_SESSION_EXPIRY").put("BACKUP_VERIFICATION_CODE_ENABLED");
            colNames.put("HIDE_CAPTCHA");
            JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
            JSONObject applicationMfaData = new JSONObject();
            applicationMfaData.put("PRODUCT_MFA_SESSION_IDLE_STATUS", colValues.optString("PRODUCT_MFA_SESSION_EXPIRY"));
            applicationMfaData.put(
               "PRODUCT_MFA_SESSION_IDLE_TIME",
               "-1".equals(colValues.optString("PRODUCT_MFA_SESSION_EXPIRY_TIME")) ? "2" : colValues.optString("PRODUCT_MFA_SESSION_EXPIRY_TIME")
            );
            applicationMfaData.put("TFA_COOKIE_VALIDITY", colValues.optString("TFA_COOKIE_VALIDITY"));
            applicationMfaData.put("TFA_COOKIE_CHECKED", colValues.optString("TFA_TRUST_CHECKED"));
            applicationMfaData.put("TFA_COOKIE_TRUST_PERIOD_TYPE", colValues.optString("TFA_COOKIE_VALIDITY_TYPE"));
            responseObject.put("APPLICATION_MFA_SETTINGS", applicationMfaData);
            JSONObject generalSettings = new JSONObject();
            JSONArray captchaDetails = MFAAdvancedConfigHandler.getEnabledCaptchaDetails(colValues.getLong("HIDE_CAPTCHA"));
            captchaDetails.getJSONObject(9)
               .put(
                  "DISPLAY_TEXT",
                  rb.getString(
                        TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0])
                           .optString("AUTHENTICATOR_NAME", "adssp.domain_user.selfservice.enrollment.custom_totp_auth")
                     )
                     + " "
                     + rb.getString("adssp.configuration.advanced.captcha_custom_totp_text")
               );
            JSONArray captchaDetailsTechnician = new JSONArray();

            for (int i = 0; i < captchaDetails.length(); i++) {
               JSONObject captchaData = captchaDetails.getJSONObject(i);
               if (!captchaData.get("KEY").equals("RADIUS_AUTHENTICATOR")
                  && !captchaData.get("KEY").equals("SMARTCARD_AUTHENTICATOR")
                  && !captchaData.get("KEY").equals("TOTP_AUTHENTICATOR")
                  && !captchaData.get("KEY").equals("ADSQA_AUTHENTICATOR")
                  && !captchaData.get("KEY").equals("AZURE_NPS_MFA_AUTHENTICATOR")) {
                  captchaDetailsTechnician.put(captchaData);
               }
            }

            generalSettings.put("HIDE_CAPTCHA_DETAILS", captchaDetailsTechnician);
            generalSettings.put("BACKUP_VERIFICATION_CODE_ENABLED", colValues.optString("BACKUP_VERIFICATION_CODE_ENABLED"));
            responseObject.put("GENERAL_SETTINGS", generalSettings);
         } else {
            responseObject.put("eSTATUS", "adssp.common.error.access_denied");
         }
      } catch (Exception var24) {
         logger.log(Level.SEVERE, var24.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setMFASettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         if (request.getParameter("POLICY_ID") == null) {
            responseObject.put("eSTATUS", "Invalid Params");
         } else if (PolicyHandler.isPolicyPresent(requestObject.getLong("POLICY_ID"))
            && PrivilegeAuthorizer.isAuthorizedForPolicy(requestObject.getLong("POLICY_ID"))) {
            MFAConfigurationHandler.setMFASettings(request, requestObject, responseObject);
            if (responseObject.has("wSTATUS")) {
               responseObject.put("wSTATUS", rb.getString("ads.admin.logonsettings.message.success"));
            } else {
               responseObject.put("sSTATUS", rb.getString("ads.admin.logonsettings.message.success"));
            }
         } else {
            responseObject.put("eSTATUS", rb.getString("adssp.common.text.unexpected_error"));
            responseObject.put("RELOAD", true);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: setMFASettings :: Exception  - ", (Throwable)var7);
         responseObject.put("eSTATUS", var7.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setTechnicianMFASettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         Credential credential = AuthUtil.getUserCredential();
         Long loginId = credential.getLoginId();
         if (ADSSPRoleHandler.isADSSPUser(loginId)) {
            Long policyId = PolicyHandler.getTechnicianPolicyID();
            requestObject.put("POLICY_ID", policyId);
            MFAConfigurationHandler.setMFASettings(request, requestObject, responseObject);
            requestObject.remove("POLICY_ID");
            requestObject.put("policyId", policyId);
            this.setAdvancedIdentityDetails(requestObject, responseObject);
            responseObject.put("sSTATUS", rb.getString("ads.admin.logonsettings.message.success"));
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, var9.getMessage());
         responseObject.put("eSTATUS", var9.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getAdvancedIdentityDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long policyId = Long.parseLong(request.getParameter("policyId"));
         if (PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            Boolean isLocalUserPolicy = PolicyHandler.isLocalUserPolicyID(policyId);
            String domain = isLocalUserPolicy ? "localusers.domain" : CommonUtil.getDomainName(policyId);
            JSONObject json = new JSONObject();
            JSONObject json1 = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
            json.put("VC_SETTINGS", json1);
            JSONArray colNames = new JSONArray().put("MOBILE_FORMAT").put("MOBILE_FORMAT_RESTRICT_TYPE").put("MAIL_FORMAT").put("EMAIL_DOMAIN_RESTRICT_TYPE");
            colNames.put("VERIFICATION_CODE_LENGTH")
               .put("SHOW_SELECT_MAIL_MOB")
               .put("SHOW_IDENTITY_PARTIALLY")
               .put("SKIP_CHOOSE_RECIPIENT")
               .put("NOTIFY_VC_MANAGER")
               .put("NOTIFY_VC_AS_CC_EMAIL_ADDRESS")
               .put("DENY_DUPLICATE_EMAILID_ENROLLMENT")
               .put("DENY_DUPLICATE_MOBILENO_ENROLLMENT")
               .put("SEC_MAIL_MAX_LIMIT")
               .put("SEC_MOBILE_MAX_LIMIT");
            colNames.put("TFA_COOKIE_VALIDITY")
               .put("TFA_TRUST_CHECKED")
               .put("ENROLL_DURING_RP")
               .put("ENROLL_DURING_UA")
               .put("RP_SESSION_EXPIRY")
               .put("UA_SESSION_EXPIRY")
               .put("RP_SESSION_EXPIRY_TIME")
               .put("UA_SESSION_EXPIRY_TIME")
               .put("TFA_COOKIE_VALIDITY_TYPE");
            colNames.put("VPN_MFA_BYPASS_NOTENROLLED")
               .put("VPN_MFA_SESSION_TIMEOUT")
               .put("VPN_MFA_SESSION_EXPIRY")
               .put("VPN_MFA_SESSION_EXPIRY_TIME")
               .put("VPN_MFA_VERIFICATION_MODE")
               .put("ENDPOINT_MFA_TRUST_VALIDITY")
               .put("ENDPOINT_MFA_TRUST_CHECKED")
               .put("SYSTEM_MFA_UNENROLLED_ACTION")
               .put("ENDPOINT_MFA_TRUST_VALIDITY_TYPE")
               .put("IS_RADIUS_RESPONSE_ATTRIBUTES_CONFIGURED");
            colNames.put("HIDE_CAPTCHA")
               .put("PRODUCT_MFA_SESSION_EXPIRY_TIME")
               .put("BACKUP_VERIFICATION_CODE_ENABLED")
               .put("SYSTEM_MFA_SESSION_EXPIRY_TIME")
               .put("PRODUCT_MFA_SESSION_EXPIRY")
               .put("SYSTEM_MFA_SESSION_EXPIRY");
            colNames.put("OWA_MFA_SESSION_EXPIRY")
               .put("OWA_MFA_SESSION_EXPIRY_TIME")
               .put("OWA_MFA_TRUST_CHECKED")
               .put("OWA_MFA_TRUST_VALIDITY")
               .put("OWA_MFA_TRUST_VALIDITY_TYPE")
               .put("OWA_MFA_BYPASS_NOTENROLLED");
            colNames.put("SSO_APPS_MFA_SKIP_AND_ENROLL")
               .put("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY")
               .put("SSO_APPS_MFA_SESSION_EXPIRY_TIME")
               .put("SSO_APPS_MFA_TRUST_VALIDITY")
               .put("SSO_APPS_MFA_TRUST_CHECKED")
               .put("SSO_APPS_MFA_TRUST_VALIDITY_TYPE");
            colNames.put("PRODUCT_MFA_PWDLESS_LOGIN")
               .put("SSO_APPS_MFA_PWDLESS_LOGIN")
               .put("PRODUCT_MFA_SKIP_AND_ENROLL")
               .put("MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK")
               .put("MACHINE_MFA_USAGE_SCENARIO_MASK");
            JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
            String mobileFormat = colValues.optString("MOBILE_FORMAT", null);
            String mailFormat = colValues.optString("MAIL_FORMAT", null);
            int mobileFormatRestrictType = colValues.getInt("MOBILE_FORMAT_RESTRICT_TYPE");
            int emailDomainRestrictType = colValues.getInt("EMAIL_DOMAIN_RESTRICT_TYPE");
            int postVerificationBitMaskValue = colValues.getInt("MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK");
            JSONObject qaSettings = SQAAuthenticator.getAdvancedQASettings(policyId);
            qaSettings.put("NO_OF_AD_QUES", ADQuestionsAuthenticator.getMFAADSecurityQuestions(policyId, null).size());
            qaSettings.put("NO_OF_AD_MAND_QUES", ADQuestionsAuthenticator.getTotalMandatoryQuestions(policyId));
            qaSettings.put("SQA_MAND_COUNT", SQAAuthenticator.getMandatoryCount(policyId).size());
            json.put("QA_SETTINGS", qaSettings);
            json.put("ENCRYPTION_ALGORITHMS", MFAUtil.getAlgorithm(policyId));
            json1.put("MOBILE_FORMAT", mobileFormat);
            json1.put("MAIL_FORMAT", mailFormat);
            json1.put("EMAIL_DOMAIN_RESTRICT_TYPE", emailDomainRestrictType);
            json1.put("MOBILE_FORMAT_RESTRICT_TYPE", mobileFormatRestrictType);
            json1.put("VERIFICATION_CODE_LENGTH", colValues.optString("VERIFICATION_CODE_LENGTH"));
            json1.put("SHOW_SELECT_MAIL_MOB", colValues.optString("SHOW_SELECT_MAIL_MOB"));
            json1.put("SHOW_IDENTITY_PARTIALLY", colValues.optString("SHOW_IDENTITY_PARTIALLY"));
            json1.put("SKIP_CHOOSE_RECIPIENT", colValues.optBoolean("SKIP_CHOOSE_RECIPIENT", false));
            json1.put("NOTIFY_VC_MANAGER", colValues.optString("NOTIFY_VC_MANAGER"));
            json1.put("DENY_DUPLICATE_EMAILID_ENROLLMENT", colValues.optBoolean("DENY_DUPLICATE_EMAILID_ENROLLMENT"));
            json1.put("DENY_DUPLICATE_MOBILENO_ENROLLMENT", colValues.optBoolean("DENY_DUPLICATE_MOBILENO_ENROLLMENT"));
            json1.put("SEC_MAIL_MAX_LIMIT", colValues.optString("SEC_MAIL_MAX_LIMIT"));
            json1.put("SEC_MOBILE_MAX_LIMIT", colValues.optString("SEC_MOBILE_MAX_LIMIT"));
            JSONObject adsMailProp = MailHandler.getMailSettings();
            if (colValues.optString("NOTIFY_VC_AS_CC_EMAIL_ADDRESS", "").equals("")
               && adsMailProp.has("ADMIN_MAIL_ID")
               && adsMailProp.get("ADMIN_MAIL_ID") != null) {
               colValues.put("NOTIFY_VC_AS_CC_EMAIL_ADDRESS", adsMailProp.get("ADMIN_MAIL_ID"));
            }

            json1.put("NOTIFY_VC_AS_CC_EMAIL_ADDRESS", colValues.optString("NOTIFY_VC_AS_CC_EMAIL_ADDRESS"));
            json.put("DOMAIN", domain);
            JSONArray tmpArray = new JSONArray();
            JSONArray algorithms = MFAUtil.getEncryptionAlgorithms();

            for (int i = 0; i < algorithms.length(); i++) {
               JSONObject algorithm = algorithms.getJSONObject(i);
               tmpArray.put(
                  new JSONObject()
                     .put("CLIENT_VALUE", algorithm.optString("ALGORITHM_DISPLAY_NAME", null))
                     .put("SERVER_VALUE", algorithm.optString("ALGORITHM", null))
               );
            }

            json.put("ENCRYPTION_ALGORITHMS", tmpArray);
            JSONObject tfaTabData = new JSONObject();
            tfaTabData.put("RP_SESSION_IDLE_STATUS", colValues.optString("RP_SESSION_EXPIRY"));
            tfaTabData.put(
               "RP_SESSION_IDLE_TIME", "-1".equals(colValues.optString("RP_SESSION_EXPIRY_TIME")) ? "2" : colValues.optString("RP_SESSION_EXPIRY_TIME")
            );
            tfaTabData.put("UA_SESSION_IDLE_STATUS", colValues.optString("UA_SESSION_EXPIRY"));
            tfaTabData.put(
               "UA_SESSION_IDLE_TIME", "-1".equals(colValues.optString("UA_SESSION_EXPIRY_TIME")) ? "2" : colValues.optString("UA_SESSION_EXPIRY_TIME")
            );
            tfaTabData.put("RP_ENROLLMENT_FORCED", (postVerificationBitMaskValue & MFAModule.RP.getBitValue()) != 0);
            tfaTabData.put("UA_ENROLLMENT_FORCED", (postVerificationBitMaskValue & MFAModule.UA.getBitValue()) != 0);
            tfaTabData.put("DENY_DURING_RP", "1".equals(colValues.optString("ENROLL_DURING_RP")) ? "0" : "1");
            tfaTabData.put("DENY_DURING_UA", "1".equals(colValues.optString("ENROLL_DURING_UA")) ? "0" : "1");
            tfaTabData.put("IS_RP_MFA_ENABLED", PolicyHandler.isRPEnabled(policyId));
            tfaTabData.put("IS_UA_MFA_ENABLED", PolicyHandler.isUAEnabled(policyId));
            json.put("TFA_SETTINGS", tfaTabData);
            JSONObject applicationMfaData = new JSONObject();
            applicationMfaData.put("PRODUCT_MFA_SESSION_IDLE_STATUS", colValues.optString("PRODUCT_MFA_SESSION_EXPIRY"));
            applicationMfaData.put(
               "PRODUCT_MFA_SESSION_IDLE_TIME",
               "-1".equals(colValues.optString("PRODUCT_MFA_SESSION_EXPIRY_TIME")) ? "2" : colValues.optString("PRODUCT_MFA_SESSION_EXPIRY_TIME")
            );
            JSONArray tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "PRODUCT", true);
            JSONArray ssoMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "SSO_APPLICATIONS", true);
            applicationMfaData.put("IS_LOGON_TFA_ENABLED", tfaAuthDetails.length() > 0);
            applicationMfaData.put(
               "IS_SSO_APPS_MFA_ENABLED", ssoMfaAuthDetails.length() > 0 && LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_SSO_MFA)
            );
            applicationMfaData.put("TFA_COOKIE_VALIDITY", colValues.optString("TFA_COOKIE_VALIDITY"));
            applicationMfaData.put("TFA_COOKIE_TRUST_PERIOD_TYPE", colValues.optString("TFA_COOKIE_VALIDITY_TYPE"));
            applicationMfaData.put("TFA_COOKIE_CHECKED", colValues.optString("TFA_TRUST_CHECKED"));
            applicationMfaData.put("SSO_APPS_MFA_SKIP_AND_ENROLL", colValues.optBoolean("SSO_APPS_MFA_SKIP_AND_ENROLL"));
            applicationMfaData.put("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY", colValues.optBoolean("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY"));
            applicationMfaData.put("SSO_APPS_MFA_SESSION_EXPIRY_TIME", colValues.optString("SSO_APPS_MFA_SESSION_EXPIRY_TIME"));
            applicationMfaData.put("SSO_APPS_MFA_TRUST_VALIDITY", colValues.optString("SSO_APPS_MFA_TRUST_VALIDITY"));
            applicationMfaData.put("SSO_APPS_MFA_TRUST_PERIOD_TYPE", colValues.optString("SSO_APPS_MFA_TRUST_VALIDITY_TYPE"));
            applicationMfaData.put("SSO_APPS_MFA_TRUST_CHECKED", colValues.optString("SSO_APPS_MFA_TRUST_CHECKED"));
            applicationMfaData.put("PRODUCT_MFA_PWDLESS_LOGIN", colValues.optBoolean("PRODUCT_MFA_PWDLESS_LOGIN"));
            applicationMfaData.put("SSO_APPS_MFA_PWDLESS_LOGIN", colValues.optBoolean("SSO_APPS_MFA_PWDLESS_LOGIN"));
            applicationMfaData.put("PRODUCT_MFA_SKIP_AND_ENROLL", colValues.optBoolean("PRODUCT_MFA_SKIP_AND_ENROLL"));
            applicationMfaData.put("PRODUCT_MFA_ENROLLMENT_FORCED", (postVerificationBitMaskValue & MFAModule.LOGIN.getBitValue()) != 0);
            applicationMfaData.put("SSO_APPS_MFA_ENROLLMENT_FORCED", (postVerificationBitMaskValue & MFAModule.SSO.getBitValue()) != 0);
            json.put("APPLICATION_MFA_SETTINGS", applicationMfaData);
            json.put("IS_PASSWORDLESS_FEATURE_LICENSED", LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.PASSWORDLESS_APPLICATION_MFA));
            JSONObject endpointMfaData = new JSONObject();
            Boolean bypassMFA = (Boolean)AgentSchedulerHandler.getCustomPropValue("BYPASS_ADSSPSERVER_UNREACH");
            bypassMFA = bypassMFA != null ? bypassMFA : false;
            endpointMfaData.put("SYSTEM_MFA_BYPASS_CONNECTIONERROR", bypassMFA);
            tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGON", "MACHINE", true);
            endpointMfaData.put("IS_WIN_TFA_ENABLED", false);
            if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA) && tfaAuthDetails.length() > 0) {
               endpointMfaData.put("IS_WIN_TFA_ENABLED", true);
            }

            endpointMfaData.put("ENDPOINT_MFA_TRUST_VALIDITY", colValues.optString("ENDPOINT_MFA_TRUST_VALIDITY"));
            endpointMfaData.put("ENDPOINT_MFA_TRUST_CHECKED", colValues.optString("ENDPOINT_MFA_TRUST_CHECKED"));
            endpointMfaData.put("SYSTEM_MFA_UNENROLLED_ACTION", colValues.optInt("SYSTEM_MFA_UNENROLLED_ACTION"));
            endpointMfaData.put("ENDPOINT_MFA_TRUST_PERIOD_TYPE", colValues.optString("ENDPOINT_MFA_TRUST_VALIDITY_TYPE"));
            tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "OFFLINE_LOGIN", "MACHINE", true);
            endpointMfaData.put("IS_OFFLINE_MFA_ENABLED", false);
            if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA) && tfaAuthDetails.length() > 0) {
               endpointMfaData.put("IS_OFFLINE_MFA_ENABLED", true);
            }

            JSONObject offlineConfigValue = MFAUtil.getRequiredPCValues(
               policyId, new JSONArray().put("LIMIT_TYPE").put("LIMIT_VALUE").put("IS_ENROLLMENT_FORCED"), "SSPOfflineMFASettings"
            );
            int limitType = offlineConfigValue.optInt("LIMIT_TYPE", 1);
            int limit = offlineConfigValue.optInt("LIMIT_VALUE", 7);
            endpointMfaData.put("IS_OFFLINE_LIMITED", limitType != 0);
            endpointMfaData.put("OFFLINE_MFA_LIMIT_TYPE", limitType != 0 ? limitType : 1);
            endpointMfaData.put("OFFLINE_MFA_LIMIT_VALUE", limit);
            endpointMfaData.put("IS_OFFLINE_ENROLLMENT_FORCED", offlineConfigValue.optBoolean("IS_ENROLLMENT_FORCED", false));
            endpointMfaData.put("MACHINE_MFA_USAGE_SCENARIOS", MFAUtil.getMachineMFAScenarioDetails(colValues.optInt("MACHINE_MFA_USAGE_SCENARIO_MASK")));
            bypassMFA = (Boolean)AgentSchedulerHandler.getCustomPropValue("VPN_MFA_BYPASS_CONNECTIONERROR");
            bypassMFA = bypassMFA != null ? bypassMFA : false;
            Boolean isSecureLinkMode = colValues.optInt("VPN_MFA_VERIFICATION_MODE", 1) == 2;
            endpointMfaData.put("IS_VPN_SECURE_LINK_ENABLED", isSecureLinkMode);
            endpointMfaData.put("VPN_MFA_BYPASS_CONNECTIONERROR", bypassMFA);
            endpointMfaData.put("VPN_MFA_BYPASS_NOTENROLLED", colValues.optBoolean("VPN_MFA_BYPASS_NOTENROLLED"));
            endpointMfaData.put(
               "VPN_MFA_SESSION_TIMEOUT", isSecureLinkMode ? (long)SendSecureLink.getSecureLinkExpireTime() : colValues.optInt("VPN_MFA_SESSION_TIMEOUT", 2)
            );
            endpointMfaData.put("VPN_MFA_SESSION_IDLE_STATUS", colValues.optString("VPN_MFA_SESSION_EXPIRY"));
            endpointMfaData.put(
               "VPN_MFA_SESSION_IDLE_TIME",
               "-1".equals(colValues.optString("VPN_MFA_SESSION_EXPIRY_TIME")) ? "2" : colValues.optString("VPN_MFA_SESSION_EXPIRY_TIME")
            );
            endpointMfaData.put("IS_RADIUS_RESPONSE_ATTRIBUTES_CONFIGURED", colValues.optBoolean("IS_RADIUS_RESPONSE_ATTRIBUTES_CONFIGURED"));
            tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "VPN", true);
            endpointMfaData.put("IS_VPN_MFA_ENABLED", false);
            endpointMfaData.put("SYSTEM_MFA_SESSION_IDLE_STATUS", colValues.optString("SYSTEM_MFA_SESSION_EXPIRY"));
            endpointMfaData.put(
               "SYSTEM_MFA_SESSION_IDLE_TIME",
               "-1".equals(colValues.optString("SYSTEM_MFA_SESSION_EXPIRY_TIME")) ? "2" : colValues.optString("SYSTEM_MFA_SESSION_EXPIRY_TIME")
            );
            if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_VPN_MFA) && tfaAuthDetails.length() > 0) {
               endpointMfaData.put("IS_VPN_MFA_ENABLED", true);
            }

            json.put("ENDPOINT_MFA_SETTINGS", endpointMfaData);
            bypassMFA = (Boolean)AgentSchedulerHandler.getCustomPropValue("OWA_MFA_BYPASS_CONNECTIONERROR");
            bypassMFA = bypassMFA != null ? bypassMFA : false;
            endpointMfaData.put("OWA_MFA_BYPASS_CONNECTIONERROR", bypassMFA);
            endpointMfaData.put("OWA_MFA_SESSION_IDLE_STATUS", colValues.optString("OWA_MFA_SESSION_EXPIRY"));
            endpointMfaData.put(
               "OWA_MFA_SESSION_IDLE_TIME",
               "-1".equals(colValues.optString("OWA_MFA_SESSION_EXPIRY_TIME")) ? "2" : colValues.optString("OWA_MFA_SESSION_EXPIRY_TIME")
            );
            tfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "OWA", true);
            endpointMfaData.put("IS_OWA_TFA_ENABLED", false);
            if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_OWA_MFA) && tfaAuthDetails.length() > 0) {
               endpointMfaData.put("IS_OWA_TFA_ENABLED", true);
            }

            endpointMfaData.put("OWA_MFA_TRUST_VALIDITY", colValues.optString("OWA_MFA_TRUST_VALIDITY"));
            endpointMfaData.put("OWA_MFA_TRUST_PERIOD_TYPE", colValues.optString("OWA_MFA_TRUST_VALIDITY_TYPE"));
            endpointMfaData.put("OWA_MFA_TRUST_CHECKED", colValues.optString("OWA_MFA_TRUST_CHECKED"));
            endpointMfaData.put("OWA_MFA_BYPASS_NOTENROLLED", colValues.optBoolean("OWA_MFA_BYPASS_NOTENROLLED"));
            JSONObject radiusAttributeData = RadiusMFAHandler.getRadiusResponseAttributes(policyId);
            json.put("RADIUS_RESPONSE_ATTRIBUTES_SETTINGS", radiusAttributeData);
            JSONObject generalSettings = new JSONObject();
            JSONArray captchaDetails = MFAAdvancedConfigHandler.getEnabledCaptchaDetails(colValues.getLong("HIDE_CAPTCHA"));
            captchaDetails.getJSONObject(9)
               .put(
                  "DISPLAY_TEXT",
                  rb.getString(
                        TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0])
                           .optString("AUTHENTICATOR_NAME", "adssp.domain_user.selfservice.enrollment.custom_totp_auth")
                     )
                     + " "
                     + rb.getString("adssp.configuration.advanced.captcha_custom_totp_text")
               );
            JSONArray localUserCaptchaDetails = new JSONArray();
            if (isLocalUserPolicy) {
               for (int i = 0; i < captchaDetails.length(); i++) {
                  JSONObject captchaData = captchaDetails.getJSONObject(i);
                  List<String> localUserUnSupportedCaptcha = Arrays.asList(
                     "YUBIKEY_AUTHENTICATOR",
                     "RADIUS_AUTHENTICATOR",
                     "TOTP_AUTHENTICATOR",
                     "ADSQA_AUTHENTICATOR",
                     "AZURE_NPS_MFA_AUTHENTICATOR",
                     "SMARTCARD_AUTHENTICATOR"
                  );
                  if (!localUserUnSupportedCaptcha.contains(captchaData.get("KEY"))) {
                     localUserCaptchaDetails.put(captchaData);
                  }
               }

               generalSettings.put("BLOCKING_DETAILS", MFAConfigurationHandler.getBlockingSettings(policyId));
            }

            generalSettings.put("HIDE_CAPTCHA_DETAILS", isLocalUserPolicy ? localUserCaptchaDetails : captchaDetails);
            generalSettings.put("BACKUP_VERIFICATION_CODE_ENABLED", colValues.optString("BACKUP_VERIFICATION_CODE_ENABLED"));
            json.put("GENERAL_SETTINGS", generalSettings);
            json.put("IS_UNLOCK_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_UNLOCK_MFA));
            json.put("IS_UAC_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_UAC_MFA));
            json.put("IS_RDP_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_RDP_MFA));
            responseObject.put("ADVANCED_PROP", json);
         }
      } catch (Exception var39) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: getAdvancedIdentityDetails :: Exception  - ", (Throwable)var39);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setAdvancedIdentityDetails(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         this.setAdvancedIdentityDetails(requestObject, responseObject);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage());
         responseObject.put("eSTATUS", var7.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setAdvancedIdentityDetails(JSONObject requestObject, JSONObject responseObject) throws Exception {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);

      try {
         if (requestObject.optLong("policyId") != null && PrivilegeAuthorizer.isAuthorizedForPolicy(requestObject.optLong("policyId"))) {
            Long policyId = requestObject.optLong("policyId");
            Boolean isLocalUserPolicy = PolicyHandler.isLocalUserPolicyID(policyId);
            LicenseManager licenseMgr = LicenseManager.getInstance();
            boolean isMFAModLicensed = licenseMgr.isModuleLicensed("ENDPOINT_MFA");
            JSONObject colValues = MFAUtil.getRequiredPCValues(
               policyId,
               new JSONArray().put("MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK").put("MACHINE_MFA_USAGE_SCENARIO_MASK").put("VPN_MFA_VERIFICATION_MODE"),
               "SSPSecurity"
            );
            int postVerificationBitMaskValue = colValues.getInt("MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK");
            if (requestObject.has("QA_SETTINGS") && !policyId.equals(PolicyHandler.getTechnicianPolicyID())) {
               JSONObject qaSettings = new JSONObject(StringUtil.decodeURIComponent(requestObject.optString("QA_SETTINGS", null)));
               MFAConfigurationHandler.setQASettings(policyId, qaSettings);
            }

            JSONObject columnValues = new JSONObject();
            if (requestObject.has("VC_SETTINGS") && !policyId.equals(PolicyHandler.getTechnicianPolicyID())) {
               JSONObject vcTabData = new JSONObject(StringUtil.decodeURIComponent(requestObject.optString("VC_SETTINGS", null)));
               String mobileFormat = "";
               String mailFormat = "";
               int emailDomainRestrictType = 1;
               int mobileFormatRestrictType = 1;
               boolean isSkipChooseRecipient = vcTabData.optBoolean("SKIP_CHOOSE_RECIPIENT", false);
               if (vcTabData.optString("ENABLE_SEC_MAIL").equals("1")) {
                  if (vcTabData.has("MAIL_FORMAT")) {
                     mailFormat = vcTabData.getString("MAIL_FORMAT").trim();
                     Integer domainCount = mailFormat.split(",").length;
                     if (domainCount > 100) {
                        logger.log(Level.SEVERE, "MFAConfigServlet :: setAdvancedIdentityDetails :: The Mail whitelist/blacklist count exceeds 100");
                        throw new Exception("UNAUTHORIZED_ACTION");
                     }
                  }

                  emailDomainRestrictType = vcTabData.has("EMAIL_DOMAIN_RESTRICT_TYPE") ? vcTabData.getInt("EMAIL_DOMAIN_RESTRICT_TYPE") : 1;
               }

               if (vcTabData.optString("ENABLE_SEC_MOBILE").equals("1")) {
                  mobileFormat = vcTabData.has("MOBILE_FORMAT") ? vcTabData.getString("MOBILE_FORMAT").trim() : "";
                  mobileFormatRestrictType = vcTabData.has("MOBILE_FORMAT_RESTRICT_TYPE") ? vcTabData.getInt("MOBILE_FORMAT_RESTRICT_TYPE") : 1;
               }

               columnValues.put("MOBILE_FORMAT", mobileFormat.length() > 0 ? mobileFormat : JSONObject.NULL);
               columnValues.put("MAIL_FORMAT", mailFormat);
               columnValues.put("EMAIL_DOMAIN_RESTRICT_TYPE", emailDomainRestrictType);
               columnValues.put("MOBILE_FORMAT_RESTRICT_TYPE", mobileFormatRestrictType);
               if (isLocalUserPolicy) {
                  vcTabData.remove("FORCE_SEC_MAIL");
                  vcTabData.remove("FORCE_SEC_MOBILE");
               }

               columnValues.put("NOTIFY_VC_MANAGER", vcTabData.optString("NOTIFY_VC_MANAGER", "0"));
               columnValues.put("NOTIFY_VC_AS_CC_EMAIL_ADDRESS", vcTabData.optString("NOTIFY_VC_AS_CC_EMAIL_ADDRESS", ""));
               MFAAdvancedConfigHandler.setModuleValues(policyId, vcTabData, "VERIFICATION_CODE");
               columnValues.put("SEC_MAIL_MAX_LIMIT", vcTabData.optInt("SEC_MAIL_MAX_LIMIT", 5));
               columnValues.put("SEC_MOBILE_MAX_LIMIT", vcTabData.optInt("SEC_MOBILE_MAX_LIMIT", 5));
               columnValues.put("DENY_DUPLICATE_EMAILID_ENROLLMENT", vcTabData.optBoolean("DENY_DUPLICATE_EMAILID_ENROLLMENT"));
               columnValues.put("DENY_DUPLICATE_MOBILENO_ENROLLMENT", vcTabData.optBoolean("DENY_DUPLICATE_MOBILENO_ENROLLMENT"));
               columnValues.put("VERIFICATION_CODE_LENGTH", vcTabData.optInt("VERIFICATION_CODE_LENGTH", 8));
               if (isSkipChooseRecipient) {
                  columnValues.put("SHOW_SELECT_MAIL_MOB", "0");
               } else {
                  columnValues.put("SHOW_SELECT_MAIL_MOB", vcTabData.optString("SHOW_SELECT_MAIL_MOB", "0"));
               }

               columnValues.put("SHOW_IDENTITY_PARTIALLY", vcTabData.optString("SHOW_IDENTITY_PARTIALLY", "0"));
               columnValues.put("SKIP_CHOOSE_RECIPIENT", isSkipChooseRecipient);
            }

            if (requestObject.has("TFA_SETTINGS") && !policyId.equals(PolicyHandler.getTechnicianPolicyID()) && !isLocalUserPolicy) {
               JSONObject tfaTabData = new JSONObject(StringUtil.decodeURIComponent(requestObject.optString("TFA_SETTINGS", null)));
               if (PolicyHandler.isRPEnabled(policyId)) {
                  columnValues.put("ENROLL_DURING_RP", "0".equals(tfaTabData.optString("DENY_DURING_RP")) ? "1" : "0");
                  columnValues.put("RP_SESSION_EXPIRY", tfaTabData.optString("RP_SESSION_IDLE_STATUS", "1"));
                  columnValues.put("RP_SESSION_EXPIRY_TIME", tfaTabData.optString("RP_SESSION_IDLE_TIME", "2"));
                  postVerificationBitMaskValue = MFAConfigurationHandler.updateMFAModuleBitValue(
                     MFAModule.RP, tfaTabData.optBoolean("RP_ENROLLMENT_FORCED"), postVerificationBitMaskValue
                  );
               }

               if (PolicyHandler.isUAEnabled(policyId)) {
                  columnValues.put("ENROLL_DURING_UA", "0".equals(tfaTabData.optString("DENY_DURING_UA")) ? "1" : "0");
                  columnValues.put("UA_SESSION_EXPIRY", tfaTabData.optString("UA_SESSION_IDLE_STATUS", "1"));
                  columnValues.put("UA_SESSION_EXPIRY_TIME", tfaTabData.optString("UA_SESSION_IDLE_TIME", "2"));
                  postVerificationBitMaskValue = MFAConfigurationHandler.updateMFAModuleBitValue(
                     MFAModule.UA, tfaTabData.optBoolean("UA_ENROLLMENT_FORCED"), postVerificationBitMaskValue
                  );
               }

               MFAAdvancedConfigHandler.setModuleValues(policyId, tfaTabData, "ENROLLMENT");
            }

            if (requestObject.has("APPLICATION_MFA_SETTINGS") && !isLocalUserPolicy) {
               JSONObject applicationMfaSettings = new JSONObject(StringUtil.decodeURIComponent(requestObject.optString("APPLICATION_MFA_SETTINGS", null)));
               if (MFAConfigurationHandler.isMFAEnabledForPolicy("LOGIN", "PRODUCT", policyId)) {
                  columnValues.put("TFA_COOKIE_VALIDITY", applicationMfaSettings.optString("TFA_COOKIE_VALIDITY", "0"));
                  columnValues.put("TFA_COOKIE_VALIDITY_TYPE", applicationMfaSettings.optString("TFA_COOKIE_TRUST_PERIOD_TYPE", "DAYS"));
                  columnValues.put("TFA_TRUST_CHECKED", applicationMfaSettings.optString("TFA_COOKIE_CHECKED", "0"));
                  columnValues.put("PRODUCT_MFA_SESSION_EXPIRY", applicationMfaSettings.optString("PRODUCT_MFA_SESSION_IDLE_STATUS", "1"));
                  columnValues.put("PRODUCT_MFA_SESSION_EXPIRY_TIME", applicationMfaSettings.optString("PRODUCT_MFA_SESSION_IDLE_TIME", "2"));
                  columnValues.put("PRODUCT_MFA_SKIP_AND_ENROLL", applicationMfaSettings.optBoolean("PRODUCT_MFA_SKIP_AND_ENROLL", true));
                  postVerificationBitMaskValue = MFAConfigurationHandler.updateMFAModuleBitValue(
                     MFAModule.LOGIN, applicationMfaSettings.optBoolean("PRODUCT_MFA_ENROLLMENT_FORCED"), postVerificationBitMaskValue
                  );
                  if ((
                        LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.PASSWORDLESS_APPLICATION_MFA)
                           || !applicationMfaSettings.optBoolean("PRODUCT_MFA_PWDLESS_LOGIN")
                     )
                     && !policyId.equals(PolicyHandler.getTechnicianPolicyID())) {
                     columnValues.put("PRODUCT_MFA_PWDLESS_LOGIN", applicationMfaSettings.optBoolean("PRODUCT_MFA_PWDLESS_LOGIN"));
                  }
               }

               if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_SSO_MFA)
                  && !policyId.equals(PolicyHandler.getTechnicianPolicyID())
                  && MFAConfigurationHandler.isMFAEnabledForPolicy("LOGIN", "SSO_APPLICATIONS", policyId)) {
                  columnValues.put("SSO_APPS_MFA_SKIP_AND_ENROLL", applicationMfaSettings.optBoolean("SSO_APPS_MFA_SKIP_AND_ENROLL"));
                  columnValues.put("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY", applicationMfaSettings.optBoolean("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY"));
                  columnValues.put(
                     "SSO_APPS_MFA_SESSION_EXPIRY_TIME",
                     applicationMfaSettings.optBoolean("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY")
                        ? applicationMfaSettings.optInt("SSO_APPS_MFA_SESSION_EXPIRY_TIME")
                        : 5
                  );
                  columnValues.put("SSO_APPS_MFA_TRUST_VALIDITY", applicationMfaSettings.optString("SSO_APPS_MFA_TRUST_VALIDITY", "0"));
                  columnValues.put("SSO_APPS_MFA_TRUST_VALIDITY_TYPE", applicationMfaSettings.optString("SSO_APPS_MFA_TRUST_PERIOD_TYPE", "DAYS"));
                  columnValues.put("SSO_APPS_MFA_TRUST_CHECKED", applicationMfaSettings.optString("SSO_APPS_MFA_TRUST_CHECKED", "0"));
                  if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.PASSWORDLESS_APPLICATION_MFA)
                     || !applicationMfaSettings.optBoolean("SSO_APPS_MFA_PWDLESS_LOGIN")) {
                     columnValues.put("SSO_APPS_MFA_PWDLESS_LOGIN", applicationMfaSettings.optBoolean("SSO_APPS_MFA_PWDLESS_LOGIN"));
                  }

                  postVerificationBitMaskValue = MFAConfigurationHandler.updateMFAModuleBitValue(
                     MFAModule.SSO, applicationMfaSettings.optBoolean("SSO_APPS_MFA_ENROLLMENT_FORCED"), postVerificationBitMaskValue
                  );
               }
            }

            if (requestObject.has("ENDPOINT_MFA_SETTINGS") && !policyId.equals(PolicyHandler.getTechnicianPolicyID()) && isMFAModLicensed) {
               JSONObject endpointMfaSettings = new JSONObject(StringUtil.decodeURIComponent(requestObject.optString("ENDPOINT_MFA_SETTINGS", null)));
               if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_LOGON_MFA)
                  && MFAConfigurationHandler.isMFAEnabledForPolicy("LOGON", "MACHINE", policyId)) {
                  columnValues.put("ENDPOINT_MFA_TRUST_VALIDITY", endpointMfaSettings.optString("ENDPOINT_MFA_TRUST_VALIDITY", "0"));
                  columnValues.put("ENDPOINT_MFA_TRUST_VALIDITY_TYPE", endpointMfaSettings.optString("ENDPOINT_MFA_TRUST_PERIOD_TYPE", "DAYS"));
                  columnValues.put("ENDPOINT_MFA_TRUST_CHECKED", endpointMfaSettings.optString("ENDPOINT_MFA_TRUST_CHECKED", "0"));
                  columnValues.put("SYSTEM_MFA_UNENROLLED_ACTION", endpointMfaSettings.optInt("SYSTEM_MFA_UNENROLLED_ACTION"));
                  columnValues.put("SYSTEM_MFA_SESSION_EXPIRY", endpointMfaSettings.optString("SYSTEM_MFA_SESSION_IDLE_STATUS", "1"));
                  columnValues.put("SYSTEM_MFA_SESSION_EXPIRY_TIME", endpointMfaSettings.optString("SYSTEM_MFA_SESSION_IDLE_TIME", "2"));
                  JSONArray offlineMfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "OFFLINE_LOGIN", "MACHINE", true);
                  if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA) && offlineMfaAuthDetails.length() > 0) {
                     JSONObject offlineConfigValues = new JSONObject();
                     int limitType = endpointMfaSettings.optBoolean("IS_OFFLINE_LIMITED") ? endpointMfaSettings.optInt("OFFLINE_MFA_LIMIT_TYPE", 0) : 0;
                     offlineConfigValues.put("LIMIT_TYPE", limitType);
                     int limitValue = endpointMfaSettings.optInt("OFFLINE_MFA_LIMIT_VALUE", 7);
                     if (limitType == 1 && limitValue > 365 || limitType == 2 && limitValue > 1000) {
                        logger.log(Level.SEVERE, "MFAConfigServlet :: setAdvancedIdentityDetails :: Offline MFA limit is greater than allowed values");
                        throw new Exception("UNAUTHORIZED_ACTION");
                     }

                     offlineConfigValues.put("LIMIT_VALUE", limitValue);
                     offlineConfigValues.put("IS_ENROLLMENT_FORCED", endpointMfaSettings.optBoolean("IS_OFFLINE_ENROLLMENT_FORCED"));
                     MFAUtil.setRequestedPCValues(policyId, "SSPOfflineMFASettings", offlineConfigValues);
                  }

                  AgentSchedulerHandler.setCustomPropValue("BYPASS_ADSSPSERVER_UNREACH", endpointMfaSettings.optBoolean("SYSTEM_MFA_BYPASS_CONNECTIONERROR"));
                  JSONObject usageScenariosObj = new JSONObject(endpointMfaSettings.optString("MACHINE_MFA_USAGE_SCENARIOS"));
                  if (!usageScenariosObj.isEmpty()) {
                     JSONArray machineMfaScenarios = new JSONArray();

                     for (String key : usageScenariosObj.keySet()) {
                        JSONObject scenarioObj = new JSONObject();
                        scenarioObj.put("SCENARIO", key);
                        scenarioObj.put("IS_ENABLED", "RDP_CLIENT".equalsIgnoreCase(key) && isLocalUserPolicy ? false : usageScenariosObj.optBoolean(key));
                        machineMfaScenarios.put(scenarioObj);
                     }

                     columnValues.put(
                        "MACHINE_MFA_USAGE_SCENARIO_MASK",
                        MFAConfigurationHandler.getComputedMFAUsageScenarioMask(machineMfaScenarios, colValues.getInt("MACHINE_MFA_USAGE_SCENARIO_MASK"))
                     );
                  }
               }

               if (!isLocalUserPolicy) {
                  if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_OWA_MFA)
                     && MFAConfigurationHandler.isMFAEnabledForPolicy("LOGIN", "OWA", policyId)) {
                     columnValues.put("OWA_MFA_TRUST_VALIDITY", endpointMfaSettings.optString("OWA_MFA_TRUST_VALIDITY", "0"));
                     columnValues.put("OWA_MFA_TRUST_VALIDITY_TYPE", endpointMfaSettings.optString("OWA_MFA_TRUST_PERIOD_TYPE", "DAYS"));
                     columnValues.put("OWA_MFA_TRUST_CHECKED", endpointMfaSettings.optString("OWA_MFA_TRUST_CHECKED", "0"));
                     columnValues.put("OWA_MFA_SESSION_EXPIRY", endpointMfaSettings.optString("OWA_MFA_SESSION_IDLE_STATUS", "1"));
                     columnValues.put("OWA_MFA_SESSION_EXPIRY_TIME", endpointMfaSettings.optString("OWA_MFA_SESSION_IDLE_TIME", "2"));
                     AgentSchedulerHandler.setCustomPropValue(
                        "OWA_MFA_BYPASS_CONNECTIONERROR", endpointMfaSettings.optBoolean("OWA_MFA_BYPASS_CONNECTIONERROR")
                     );
                     columnValues.put("OWA_MFA_BYPASS_NOTENROLLED", endpointMfaSettings.optBoolean("OWA_MFA_BYPASS_NOTENROLLED"));
                  }

                  if (LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_VPN_MFA)
                     && MFAConfigurationHandler.isMFAEnabledForPolicy("LOGIN", "VPN", policyId)) {
                     columnValues.put("VPN_MFA_BYPASS_NOTENROLLED", endpointMfaSettings.optBoolean("VPN_MFA_BYPASS_NOTENROLLED"));
                     String vpnMfaSessionIdleStatus = endpointMfaSettings.optString("VPN_MFA_SESSION_IDLE_STATUS", "1");
                     String vpnMfaSessionIdleTime = endpointMfaSettings.optString("VPN_MFA_SESSION_IDLE_TIME", "2");
                     Boolean isSecureLinkMode = colValues.optInt("VPN_MFA_VERIFICATION_MODE", 1) == 2;
                     Integer vpnSessionTimeOut = endpointMfaSettings.optInt("VPN_MFA_SESSION_TIMEOUT", 2);
                     if (!isSecureLinkMode) {
                        columnValues.put("VPN_MFA_SESSION_TIMEOUT", vpnSessionTimeOut);
                     }

                     if (isSecureLinkMode
                        && vpnMfaSessionIdleStatus.equals("1")
                        && (long)SendSecureLink.getSecureLinkExpireTime() < Long.valueOf(vpnMfaSessionIdleTime)) {
                        logger.log(Level.SEVERE, "MFAConfigServlet :: setAdvancedIdentityDetails :: VPN MFA session idle time is greater than allowed values");
                        throw new Exception("UNAUTHORIZED_ACTION");
                     }

                     columnValues.put("VPN_MFA_SESSION_EXPIRY", vpnMfaSessionIdleStatus);
                     columnValues.put("VPN_MFA_SESSION_EXPIRY_TIME", vpnMfaSessionIdleTime);
                     AgentSchedulerHandler.setCustomPropValue(
                        "VPN_MFA_BYPASS_CONNECTIONERROR", endpointMfaSettings.optBoolean("VPN_MFA_BYPASS_CONNECTIONERROR")
                     );
                     columnValues.put("IS_RADIUS_RESPONSE_ATTRIBUTES_CONFIGURED", endpointMfaSettings.optBoolean("IS_RADIUS_RESPONSE_ATTRIBUTES_CONFIGURED"));
                     JSONObject radiusAttributeData = new JSONObject(
                        StringUtil.decodeURIComponent(requestObject.optString("RADIUS_RESPONSE_ATTRIBUTES_SETTINGS", null))
                     );
                     if (radiusAttributeData.optJSONArray("RADIUS_RESPONSE_ATTRIBUTES") == null) {
                        columnValues.put("IS_RADIUS_RESPONSE_ATTRIBUTES_CONFIGURED", false);
                     }
                  }
               }
            }

            if (requestObject.has("RADIUS_RESPONSE_ATTRIBUTES_SETTINGS")
               && !policyId.equals(PolicyHandler.getTechnicianPolicyID())
               && !isLocalUserPolicy
               && isMFAModLicensed
               && LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_VPN_MFA)
               && MFAConfigurationHandler.isMFAEnabledForPolicy("LOGIN", "VPN", policyId)) {
               JSONObject radiusAttributeData = new JSONObject(
                  StringUtil.decodeURIComponent(requestObject.optString("RADIUS_RESPONSE_ATTRIBUTES_SETTINGS", null))
               );
               RadiusMFAHandler.setRadiusMfaResponseAttributes(policyId, radiusAttributeData);
            }

            if (requestObject.has("GENERAL_SETTINGS")) {
               JSONObject generalSettings = new JSONObject(StringUtil.decodeURIComponent(requestObject.optString("GENERAL_SETTINGS", null)));
               Long hideCaptchaBitValue = MFAAdvancedConfigHandler.getEnabledCaptchaBitValue(generalSettings.getJSONArray("HIDE_CAPTCHA_DETAILS"));
               columnValues.put("HIDE_CAPTCHA", hideCaptchaBitValue);
               columnValues.put("BACKUP_VERIFICATION_CODE_ENABLED", generalSettings.optString("BACKUP_VERIFICATION_CODE_ENABLED", "0"));
               Boolean isBackupCodeEnabled = "1".equals(generalSettings.optString("BACKUP_VERIFICATION_CODE_ENABLED", "0"));
               Handler.setPrivilegeAccess(PERMISSION.BACKUP_CODE, policyId, new Boolean[]{isBackupCodeEnabled});
               if (generalSettings.has("BLOCKING_DETAILS") && isLocalUserPolicy) {
                  MFAConfigurationHandler.setBlockingSettings(new JSONObject(generalSettings.optString("BLOCKING_DETAILS")).put("POLICY_ID", policyId));
               }
            }

            columnValues.put("MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK", postVerificationBitMaskValue);
            MFAUtil.setRequestedPCValues(policyId, "SSPSecurity", columnValues);
            responseObject.put("sSTATUS", rb.getString("adssp.configuration.mfa.advanced.success"));
         }
      } catch (Exception var18) {
         responseObject.put("eSTATUS", rb.getString("adssp.configuration.mfa.advanced.failure"));
         logger.log(Level.SEVERE, "MFAConfigServlet :: setAdvancedIdentityDetails :: Exception  - ", (Throwable)var18);
      }
   }

   public void updateSecurityQuestions(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long policyId = Long.parseLong(request.getParameter("POLICY_ID"));
         if (PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            JSONObject questionDetails = new JSONObject(request.getParameter("QUESTION_DETAILS"));
            SQAAuthenticator.updateQuestionDetails(questionDetails, policyId);
            responseObject.put("sSTATUS", rb.getString("adssp.common.text.success_update"));
         }
      } catch (Exception var7) {
         responseObject.put("eSTATUS", rb.getString("adssp.config.admin_tools.helpdesk.update_failed"));
         logger.log(Level.SEVERE, "MFAConfigServlet :: updateSecurityQuestions :: Exception  - ", (Throwable)var7);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void downloadSPMetadata(HttpServletRequest request, HttpServletResponse response) throws Exception {
      InputStream in = null;
      ServletOutputStream outStream = response.getOutputStream();
      BufferedOutputStream bos = new BufferedOutputStream(outStream);

      try {
         String accessURL = AccessURLHandler.getCustomAccessUrl();
         String urlConfigId = request.getParameter("URL_CONFIG_ID");
         String samlAssertionEncrypted = request.getParameter("SAML_ASSERTION_ENCRYPTED");
         JSONObject spMetadata = new JSONObject();
         if ("true".equals(samlAssertionEncrypted)) {
            spMetadata.put("REQUIRE_ASSERTION_ENC_KEYINFO", true);
            spMetadata.put("SP_ENC_PUBLIC_KEY", SAMLIDPAuthHandler.getEncPublicKeyInfo(urlConfigId));
         }

         SAMLIDPAuthHandler.downloadSPMetadata(urlConfigId, accessURL, response, spMetadata);
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: downloadSPMetadata :: Exception  - ", (Throwable)var13);
      } finally {
         CommonUtil.closeResources(new Object[]{outStream, bos, in});
      }
   }

   public void getAuthConfiguration(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long defaultPolicyId = PolicyHandler.getDefaultDomainPolicyID();
         Long policyId = requestObject.has("POLICY_ID") ? requestObject.optLong("POLICY_ID") : defaultPolicyId;
         if (PrivilegeAuthorizer.isAuthorizedForPolicy(policyId)) {
            HttpSession session = request.getSession();
            requestObject.put("IS_NATIVE_APP", MobileUtil.isNativeApp(request));
            requestObject.put("IS_MFA_SUPPORTED", MobileUtil.isMFASupportedApp(request));
            requestObject.put("NON_SUPPORTED_LIST", MobileUtil.getNonSupportedList(request));
            requestObject.put("SESSION", session);
            JSONObject authenticatorDetails = MFAConfigurationHandler.getAuthenticatorDetails();
            Hashtable configuredAuths = MFAConfigurationHandler.getConfiguredAuthDetails(policyId);
            List enabledAuths = (List)configuredAuths.get("ENABLED_AUTHS");
            responseObject.put("POLICY_ID", policyId);
            if (requestObject.has("AUTH_ID")) {
               Long authId = requestObject.optLong("AUTH_ID");
               JSONObject authObject = authenticatorDetails.getJSONObject(Long.toString(authId));
               MultiFactAuthenticatorInterface mfaObject = (MultiFactAuthenticatorInterface)Class.forName(authObject.optString("AUTHENTICATOR_CLASS", null))
                  .getConstructor(null)
                  .newInstance(null);
               mfaObject.getConfiguration(authId, policyId, requestObject, responseObject);
               responseObject.put("IS_ENABLED", enabledAuths.contains(authId));
               if (requestObject.getInt("AUTH_ID") == 2) {
                  MFAUtil.removeUnsafeScriptInMailContent(request, responseObject);
               }
            } else {
               JSONObject authConfigDetails = new JSONObject();
               List<Long> technicianAuth = new ArrayList<>(Arrays.asList(MFAConfigurationHandler.SUPPORTED_TECHNICIAN_AUTH_METHODS));
               List<Long> localUserAuth = new ArrayList<>(Arrays.asList(MFAConfigurationHandler.SUPPORTED_LOCAL_USER_AUTH_METHODS));
               boolean isTechnicianPolicy = PolicyHandler.getTechnicianPolicyID().equals(policyId);
               boolean isLocalUserPolicy = PolicyHandler.isLocalUserPolicyID(policyId);

               for (int i = 1; i <= 20; i++) {
                  if (!isTechnicianPolicy && !isLocalUserPolicy
                     || isTechnicianPolicy && technicianAuth.contains((long)i)
                     || isLocalUserPolicy && localUserAuth.contains((long)i)) {
                     JSONObject authResponseObject = new JSONObject();
                     MultiFactAuthenticatorInterface mfaObject = (MultiFactAuthenticatorInterface)Class.forName(
                           authenticatorDetails.getJSONObject(Integer.toString(i)).optString("AUTHENTICATOR_CLASS", null)
                        )
                        .getConstructor(null)
                        .newInstance(null);
                     mfaObject.getConfiguration((long)i, policyId, requestObject, authResponseObject);
                     authResponseObject.put("IS_ENABLED", enabledAuths.contains((long)i));
                     authConfigDetails.put(Integer.toString(i), authResponseObject);
                  }
               }

               JSONArray authenticatorsDetails = MFAConfigurationHandler.getAuthenticatorDetails("PRIORITY", policyId);
               JSONObject mailAuth = authConfigDetails.getJSONObject("2");
               MFAUtil.removeUnsafeScriptInMailContent(request, mailAuth);
               authConfigDetails.put("2", mailAuth);
               responseObject.put("AUTHENTICATORS", authenticatorsDetails);
               if (!policyId.equals(PolicyHandler.getTechnicianPolicyID())) {
                  responseObject.put("AUTHENTICATORS", authenticatorsDetails);
                  responseObject.put("DEFAULT_POLICY_ID", defaultPolicyId);
                  Boolean isLocalUserPolicyNeeded = ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)session.getAttribute("ROLES"));
                  responseObject.put("ALL_POLICIES", PolicyHandler.getAllPoliciesByColumnsAndCriteria(null, null, isLocalUserPolicyNeeded));
               }

               responseObject.put("CONFIGURED_AUTHS", enabledAuths);
               responseObject.put("AUTH_CONFIG_DETAILS", authConfigDetails);
            }
         }

         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: getAuthConfiguration :: Exception  - ", (Throwable)var19);
      }
   }

   public void getAvailablePolicies(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         Boolean isLocalUserPolicyNeeded = ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)request.getSession().getAttribute("ROLES"));
         responseObject.put("ALL_POLICIES", PolicyHandler.getAllPoliciesByColumnsAndCriteria(null, null, isLocalUserPolicyNeeded));
         responseObject.put("DEFAULT_POLICY_ID", PolicyHandler.getDefaultDomainPolicyID());
         if (ADSSPRoleHandler.isDefaultAdmin()) {
            responseObject.put("CSV_DIRECTORY_DATA", DomainHandler.getCSVDirectoryData());
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: getAvailablePolicies :: Exception  - ", (Throwable)var5);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void removeConfiguration(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long configId = requestObject.optLong("CONFIG_ID");
         Long authId = requestObject.optLong("REMOVE_AUTH_ID");
         Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "CONFIG_ID"), configId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), authId, 0));
         List associatedPolicies = (List)(!MFAConfigurationHandler.AD_SQA_VERIFICATION_ID.equals(authId)
               && !MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID.equals(authId)
            ? DBUtil.getColumnValues("SSPAuthConfigVsPolicies", "POLICY_ID", criteria, new SSPPersistenceBean[0])
            : new ArrayList());
         boolean isSkipDisableConfig = false;
         boolean isDenyDelete = false;
         if (authId > 0L && configId > 0L) {
            if (authId.equals(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID)) {
               associatedPolicies.add(configId);
            } else if (authId.equals(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID)) {
               Long policyId = SmartCardConfigHandler.getPolicyId(configId);
               associatedPolicies.add(policyId);
               ArrayList<Hashtable> enabledSmartCardList = SmartCardConfigHandler.getEnabledSmartCardList(policyId);
               if (enabledSmartCardList.size() == 1 && enabledSmartCardList.get(0).get("SMARTCARD_ID").equals(configId)) {
                  isDenyDelete = true;
               } else {
                  isSkipDisableConfig = true;
               }
            }

            if (authId.equals(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
               && associatedPolicies != null
               && !associatedPolicies.contains(PolicyHandler.getTechnicianPolicyID())
               && CustomTOTPAuthenticator.isBulkEnrollmentScheduled()) {
               throw new Exception("adssp.configuration.mfa.configuration.remove.currently_in_use_scheduler_or_fetcher");
            }

            if (associatedPolicies.isEmpty()) {
               throw new Exception("INVALID_AUTH_ID");
            }

            if (MFAConfigurationHandler.isAuthenticatorInUse(associatedPolicies, authId)
               && (!authId.equals(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID) || isDenyDelete)) {
               String statusMessage = "adssp.configuration.mfa.configuration.remove.currently_in_use";
               throw new Exception(statusMessage);
            }

            if (!isSkipDisableConfig) {
               MFAConfigurationHandler.disableConfiguration(authId, associatedPolicies);
            }

            MFAConfigurationHandler.removeAuthConfiguration(configId, authId);
            responseObject.put("sSTATUS", rb.getString("adssp.configuration.mfa.configuration.remove.success"));
         }
      } catch (Exception var14) {
         responseObject.put("eSTATUS", rb.getString(var14.getMessage()));
         logger.log(Level.SEVERE, "MFAConfigServlet :: removeConfiguration :: Exception  - ", (Throwable)var14);
      }

      com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, responseObject.toString());
   }

   public void enableDisableSmartCard(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         Long policyId = requestObject.optLong("POLICY_ID");
         Long configId = requestObject.optLong("SMARTCARD_ID");
         boolean isEnabled = requestObject.optBoolean("IS_ENABLED");
         if (!PrivilegeAuthorizer.isAuthorizedForPolicy(policyId) || !policyId.equals(SmartCardConfigHandler.getPolicyId(configId))) {
            responseObject.put("eSTATUS", rb.getString("ads.restapi.error.user_not_authorized"));
         } else if (isEnabled && !LicenseComponentUtil.isAuthenticatorLicensed(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID, policyId)) {
            responseObject.put("eSTATUS", rb.getString("adssp.configuration.mfa.authenticators.requires_professional_license"));
         } else {
            Long authId = requestObject.optLong("AUTH_ID");
            if (SmartCardConfigHandler.enableDisableSCA(policyId, configId, authId, isEnabled)) {
               if (isEnabled) {
                  responseObject.put("sSTATUS", rb.getString("ads.admin.logon_settings.smartcard_settings.enable_success"));
               } else {
                  responseObject.put("sSTATUS", rb.getString("ads.admin.logon_settings.smartcard_settings.disable_success"));
               }
            }
         }
      } catch (Exception var10) {
         responseObject.put("eSTATUS", rb.getString(var10.getMessage()));
         logger.log(Level.SEVERE, "MFAConfigServlet :: enableDisableSmartCard :: Exception  - ", (Throwable)var10);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void downloadNPSExtension(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         RadiusMFAHandler.downloadNPSExtension(response);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: downloadNPSExtension :: Exception  - ", (Throwable)var4);
      }
   }

   public void downloadOWAIISModule(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         OWAMFAHandler.downloadOWAIISModule(response);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "MFAConfigServlet :: downloadOWAIISModule :: Exception  - ", (Throwable)var4);
      }
   }

   public void getBackupVerificationCode(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      JSONObject requestObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         MFAUtil.parseRequest(request, requestObject);
         String userName = request.getParameter("USER_NAME");
         String domainName = request.getParameter("DOMAIN_NAME");
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         boolean isADSSPDomain = CommonUtil.isADSSPDomain(domainName);
         boolean isAdminMFAEnabled = MFAConfigurationHandler.getIdentityDetails(
                  PolicyHandler.getTechnicianPolicyID(), new JSONObject(), true, "LOGIN", "PRODUCT", true
               )
               .length()
            != 0;
         boolean isLocalUserMFAEnabled = MFAConfigurationHandler.getIdentityDetails(
                  PolicyHandler.getLocalUserPolicyID(), new JSONObject(), true, "LOGON", "MACHINE", true
               )
               .length()
            != 0;
         if ((!isADSSPDomain || !isAdminMFAEnabled) && (!isLocalUserDomain || !isLocalUserMFAEnabled) && (isADSSPDomain || isLocalUserDomain)
            || !MFAAdvancedConfigHandler.isBackupVerificationCodeEnabled(domainName)
            || StringUtil.isEmpty(userName)
            || StringUtil.isEmpty(domainName)) {
            throw new Exception("UNAUTHORIZED_ACTION");
         }

         Long generatedBy = AuthUtil.getUserCredential().getLoginId();
         Long loginId = UserUtil.getLoginId(userName, domainName);
         if (loginId == null
            || AuthUtil.getUserCredential().getLoginName().equalsIgnoreCase(userName) && AuthUtil.getUserCredential().getDomainName().equals(domainName)
            || !LicenseReportHandler.isEnrolledUser(loginId, new Criteria(Column.getColumn("SSPUserPropertyMap", "ENROLLMENT_TYPE"), 0, 1))
            || !ADSSPRoleHandler.isOperationAllowed(domainName)) {
            throw new Exception("UNAUTHORIZED_ACTION");
         }

         if (CommonUtil.isADSSPDomain(domainName) && userName.equalsIgnoreCase("admin")) {
            throw new Exception("UNAUTHORIZED_ACTION");
         }

         JSONObject backupCodeDetails = BackupVerificationCodeHandler.getBackupVerificationCodes(loginId, generatedBy, 120L, "Minutes", 1);
         if (backupCodeDetails.optBoolean("IS_BACKUP_CODE_GENERATED", false)) {
            JSONObject reqHostDetails = CommonUtil.getHostDetails(requestObject.getString("IP_ADDRESS"));
            MFAAudit.addMFAEnrollmentAudit(
               userName,
               domainName,
               AuthUtil.getUserCredential().getLoginName(),
               AuthUtil.getUserCredential().getDomainName(),
               MFAAudit.getMFAAuditTypeId("Enroll"),
               MFAAudit.getMFAEnrollmentModuleId("ADMIN_ENROLLMENT_REPORT", MFAAudit.getMFAAccessEndPointID("PRODUCT")),
               MFAAudit.getMFAAccessModeId(requestObject),
               MFAConfigurationHandler.BACKUP_VC_AUTHENTICATOR_ID,
               "audit.action.backup_verification_code",
               System.currentTimeMillis(),
               reqHostDetails.optString("ip"),
               reqHostDetails.optString("host"),
               requestObject.optString("USER_AGENT"),
               1,
               "adssp.common.text.success"
            );
         }

         responseObject.put("BACKUP_CODE_DETAILS", backupCodeDetails);
      } catch (Exception var16) {
         responseObject.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         logger.log(Level.SEVERE, "MFAConfigServlet :: getBackupVerificationCode :: Exception  - ", (Throwable)var16);
      }

      com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, responseObject.toString());
   }

   public void updateBackupCodeExpiryAge(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         String userName = request.getParameter("USER_NAME");
         String domainName = request.getParameter("DOMAIN_NAME");
         Long expiryAge = Long.parseLong(request.getParameter("EXPIRY_AGE"));
         if (expiryAge >= 10L && expiryAge <= 360L && !StringUtil.isEmpty(userName) && !StringUtil.isEmpty(domainName)) {
            Long loginId = UserUtil.getLoginId(userName, domainName);
            if (loginId != null
               && (PrivilegeAuthorizer.isAuthorizedDomain(domainName) || ADSSPRoleHandler.isADSSPUser(AuthUtil.getUserCredential().getLoginId()))) {
               JSONObject requiredValues = BackupVerificationCodeHandler.getRequiredBackupVerificationCodeDetails(
                  new String[]{"UNIQUE_ID"}, loginId, null, true
               );
               boolean status = BackupVerificationCodeHandler.updateBackupCodeExpiryAge((Long)requiredValues.get("UNIQUE_ID"), expiryAge, "Minutes");
               if (status) {
                  responseObject.put("sSTATUS", rb.getString("adssp.common.text.success_update"));
               } else {
                  responseObject.put("eSTATUS", rb.getString("adssp.common.text.update_failed"));
               }
            }
         } else {
            responseObject.put("eSTATUS", rb.getString("adssp.mfa.admin.backupcode.expire_days.limit_alert_text"));
         }
      } catch (Exception var11) {
         responseObject.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         logger.log(Level.SEVERE, "MFAConfigServlet :: updateBackupCodeExpiryAge :: Exception  - ", (Throwable)var11);
      }

      com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, responseObject.toString());
   }

   public void enforceEndpointMFA(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         LogonAgentInstallationServlet.processComputerSelection(request.getSession(), requestObject, null);
         List<String> selectedComputers = (List<String>)request.getSession().getAttribute("GINA_SELECTED_COMPUTERS");
         boolean isMFAEnforced = requestObject.getBoolean("ENFORCE_MFA");
         String action = isMFAEnforced ? "MFA ENFORCE" : "MFA EXEMPT";
         if (isMFAEnforced && !LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_DEVICE_BASED_MFA)) {
            throw new ADSSPException(rb.getString("adssp.license.addon_buy.endpoint_mfa"));
         }

         if (selectedComputers != null && !selectedComputers.isEmpty()) {
            requestObject.put("SELECTED_GUIDS", selectedComputers);
            String domainName = requestObject.optString("DOMAIN_NAME", null);
            if (!PrivilegeAuthorizer.isAuthorizedDomain(domainName)) {
               Credential userCredential = AuthUtil.getUserCredential();
               logger.log(
                  Level.SEVERE,
                  "The Technician with name: "
                     + userCredential.getLoginName()
                     + " from the domain: "
                     + userCredential.getDomainName()
                     + " is trying to modify the values in the domain: "
                     + domainName
               );
               throw new ADSSPException("adssp.login.permission_denied_contact_admin");
            }

            if (CommonUtil.isLocalUserDomain(domainName)) {
               String[] selectedComputerArray = new String[selectedComputers.size()];
               selectedComputerArray = selectedComputers.toArray(selectedComputerArray);
               if (!MachineMFAHandler.setEnforcedStatusDB(selectedComputerArray, isMFAEnforced)) {
                  throw new Exception("adssp.common.custom.message_failed");
               }
            } else {
               ArrayList computers = new ArrayList();
               ArrayList computerDetails = LogonAgentInstallationHandler.getComputers(domainName, "INSTALLED", requestObject, true);

               for (int i = 0; i < computerDetails.size(); i++) {
                  JSONObject computerDetail = (JSONObject)computerDetails.get(i);
                  Properties proSelComp = new Properties();
                  proSelComp.put("sAMAccountName", computerDetail.optString("NAME", null));
                  proSelComp.put("objectGUID", computerDetail.optString("OBJECT_GUID"));
                  proSelComp.put("isMachineMFAEnforced", isMFAEnforced);
                  if (computerDetail.has("OS")) {
                     proSelComp.setProperty("os", computerDetail.optString("OS", null));
                  }

                  String ipAddr = DNSIPCache.getInstance().getIPFromCache(computerDetail.optString("NAME", null));
                  if (ipAddr != null) {
                     proSelComp.setProperty("computerIP", ipAddr);
                  }

                  if (!computerDetail.optString("DNS_NAME").isEmpty()) {
                     proSelComp.setProperty("dNSHostName", computerDetail.optString("DNS_NAME", null));
                  }

                  computers.add(proSelComp);
               }

               if (!computers.isEmpty()) {
                  Long loginId = AuthUtil.getUserCredential().getLoginId();
                  ServerThreadPool threadPool = ServerThreadPool.getInstance();
                  if (threadPool.hasSessions()) {
                     if (threadPool.isRunning(request.getSession().getId())) {
                        LogonAgentListener listener = (LogonAgentListener)request.getSession().getAttribute("GINA_LISTENER");
                        logger.log(Level.INFO, "ServerThreadPool is running in this session");
                        responseObject.put(
                           "eSTATUS",
                           MessageFormat.format(
                              rb.getString("adssp.admin.policies.gina_install.text_tryagain"),
                              rb.getString(LogonAgentInstallationHandler.getAction(listener.getInstallAction()))
                           )
                        );
                     } else {
                        logger.log(Level.INFO, "ServerThreadPool is running in another session or in scheduler");
                        responseObject.put(
                           "eSTATUS",
                           MessageFormat.format(
                              rb.getString("adssp.admin.policies.gina_install_uninstall.text_tryagain"),
                              rb.getString(LogonAgentInstallationHandler.getAction("MFA ENFORCE"))
                           )
                        );
                        responseObject.put("IS_ANOTHER_SESSION_AVAILABLE", true);
                     }
                  } else {
                     EndpointMFAEnforceListener listener = new EndpointMFAEnforceListener();
                     listener.setGenerationId(GinaUtil.addToAgentAuditActions(loginId, action.toLowerCase()));
                     listener.start(request.getSession().getId(), computers, domainName, null, action);
                     request.getSession().setAttribute("GINA_LISTENER", listener);
                     request.getSession().setAttribute("GINA_SELECTED_COMPUTERS", new ArrayList());
                  }
               }
            }
         }
      } catch (ADSSPException var20) {
         responseObject.put("eSTATUS", var20.getMessage());
         logger.log(Level.SEVERE, "MFAConfigServlet :: enforceEndpointMFA :: Exception  - ", (Throwable)var20);
      } catch (Exception var21) {
         responseObject.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         logger.log(Level.SEVERE, "MFAConfigServlet :: enforceEndpointMFA :: Exception  - ", (Throwable)var21);
      } finally {
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
      }
   }

   public void stopMFAEnforcement(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         CommonUtil.parseRequest(request, requestObject);
         ServerThreadPool threadPool = ServerThreadPool.getInstance();
         LogonAgentListener listener = (LogonAgentListener)request.getSession().getAttribute("GINA_LISTENER");
         if (threadPool.isRunning(request.getSession().getId()) && listener != null) {
            logger.log(Level.INFO, "Stopping the Customization Process");
            listener.stop();
            requestObject.put("sSTATUS", rb.getString("adssp.common.text.success"));
         }
      } catch (Exception var8) {
         responseObject.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         logger.log(Level.SEVERE, "MFAConfigServlet :: stopMFAEnforcement :: Exception  - " + var8.getMessage(), (Throwable)var8);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setMachineMFASettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         if (!AccessURLHandler.isHttpsEnabled()
            || !(Boolean)AgentSchedulerHandler.getCustomPropValue("WINDOWS_LOGON_TFA")
            || !LicenseManager.getInstance().isModuleLicensed("ENDPOINT_MFA")
            || LogonAgentInstallationHandler.getComputersCount("INSTALLED") <= 0) {
            throw new ADSSPException(rb.getString("adssp.common.text.update_failed"));
         }

         CommonUtil.parseRequest(request, requestObject);
         JSONArray usageScenarios = new JSONArray(request.getParameter("MACHINE_MFA_USAGE_SCENARIOS"));
         if (!usageScenarios.isEmpty()) {
            int mfaBitValueMask = (Integer)AgentSchedulerHandler.getCustomPropValue("MACHINE_MFA_USAGE_SCENARIO_MASK");
            AgentSchedulerHandler.setCustomPropValue(
               "MACHINE_MFA_USAGE_SCENARIO_MASK", MFAConfigurationHandler.getComputedMFAUsageScenarioMask(usageScenarios, mfaBitValueMask)
            );
            responseObject.put("sSTATUS", rb.getString("adssp.common.text.success_update"));
         } else {
            responseObject.put("eSTATUS", rb.getString("adssp.common.text.update_failed"));
         }
      } catch (ADSSPException var8) {
         responseObject.put("eSTATUS", rb.getString(var8.getMessage()));
         logger.log(Level.SEVERE, "MFAConfigServlet :: setMachineMFASettings :: Exception  - ", (Throwable)var8);
      } catch (Exception var9) {
         responseObject.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         logger.log(Level.SEVERE, "MFAConfigServlet :: setMachineMFASettings :: Exception  - ", (Throwable)var9);
      }

      com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, responseObject.toString());
   }

   public void getMachineMFASettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         if (LicenseManager.getInstance().isModuleLicensed("ENDPOINT_MFA")) {
            int mfaUsageScenarioMask = (Integer)AgentSchedulerHandler.getCustomPropValue("MACHINE_MFA_USAGE_SCENARIO_MASK");
            responseObject.put("MACHINE_MFA_USAGE_SCENARIOS", MFAUtil.getMachineMFAScenarioDetails(mfaUsageScenarioMask));
            responseObject.put("IS_OFFLINE_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA));
            responseObject.put("IS_UNLOCK_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_UNLOCK_MFA));
            responseObject.put("IS_UAC_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_UAC_MFA));
            responseObject.put("IS_RDP_MFA_LICENSE_SUPPORTED", LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_RDP_MFA));
         }
      } catch (Exception var6) {
         responseObject.put("eSTATUS", rb.getString("ads.common.text.unexpected_error"));
         logger.log(Level.SEVERE, "MFAConfigServlet :: getMachineMFASettings :: Exception  - ", (Throwable)var6);
      }

      com.manageengine.ads.fw.common.util.CommonUtil.setResponseText(response, responseObject.toString());
   }

   public static List removeUnAuthorizedPolicies(List policies) {
      try {
         String domainName = AuthUtil.getUserCredential().getDomainName();
         if (domainName.equalsIgnoreCase("ADSelfService Plus Authentication")) {
            return policies;
         } else {
            List policyList = PolicyHandler.getAllPolicies().toList();
            ArrayList authorizedPolicies = new ArrayList();

            for (int i = 0; i < policyList.size(); i++) {
               Long policyId = (Long)((HashMap)policyList.get(i)).get("POLICY_ID");
               if (policies.contains(policyId)) {
                  authorizedPolicies.add(policyId);
               }
            }

            return authorizedPolicies;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in removeUnAuthorizedPolicies", (Throwable)var6);
         return new ArrayList();
      }
   }
}
