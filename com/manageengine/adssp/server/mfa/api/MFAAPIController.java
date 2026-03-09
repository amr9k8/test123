package com.manageengine.adssp.server.mfa.api;

import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.api.session.SessionFactory;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.audit.AuditOperation;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.endpoint.RadiusMFAHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.mfa.AuthFactorToken;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.SSPMobileAppAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.VCMailAuthenticator;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.selfservice.securelink.SendSecureLink;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.mfa.backupcode.BackupVerificationCodeHandler;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class MFAAPIController {
   private static Logger logger = Logger.getLogger(MFAAPIController.class.getName());

   public static JSONObject doPreAuth(JSONObject requestObject) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         try {
            String userName = requestObject.optString("user_name", null);
            String domainName = requestObject.optString("domain_name", null);
            String licenseErrorMsg = "";
            Boolean isUserAllowedForMFA = false;
            Boolean isEMFALicenseRequired = false;
            Long userId = UserUtil.getLoginId(userName, domainName);
            userId = userId != null && userId > 0L ? userId : 0L;

            try {
               isUserAllowedForMFA = MFAUtil.isEMFALicensed(userId);
            } catch (ADSSPException var50) {
               licenseErrorMsg = var50.getMessage();
            }

            if (!isUserAllowedForMFA) {
               responseObject.put("result", "bypass");
               responseObject.put("status_msg", "Bypassing MFA due to Invalid license");
               logger.log(
                  Level.INFO,
                  "MFAAPIController :: doPreAuth : Product is not licensed or License limit Exceeded (PreLicense check failed), hence bypass given for MFA :: Exception -"
                     + licenseErrorMsg
               );
               return responseObject;
            }

            String objectGUID = UserUtil.getReqUserAttribute(userName, domainName, "OBJECT_GUID");
            if (PolicyHandler.isUserRestricted(objectGUID)) {
               responseObject.put("result", "bypass");
               responseObject.put("status_msg", "Bypassing MFA due to Account restriction");
               logger.log(Level.INFO, "MFAAPIController :: doPreAuth : Restricted user, hence bypass given for MFA");
               return responseObject;
            }

            JSONObject policyObj = PolicyHandler.checkPermission(domainName, userName);
            if (policyObj == null || policyObj.has("eSTATUS") || !policyObj.has("policyId")) {
               responseObject.put("result", "bypass");
               responseObject.put(
                  "status_msg",
                  policyObj != null && policyObj.has("eSTATUS")
                     ? policyObj.optString("eSTATUS", null)
                     : "Internal Server error. Please contact the administrator."
               );
               logger.log(
                  Level.INFO,
                  "MFAAPIController :: doPreAuth : "
                     + (
                        policyObj != null && policyObj.has("eSTATUS")
                           ? policyObj.optString("eSTATUS", null)
                           : "PolicyHandler.checkPermission failed with error or no policyId"
                     )
               );
               return responseObject;
            }

            final Long policyId = policyObj.getLong("policyId");
            JSONObject mfaModuleProps = MFAConfigurationHandler.getMFAProps(policyId, requestObject);
            String mfaModuleName = mfaModuleProps.optString("MFA_MODULE_NAME", null);
            String mfaEndpointName = mfaModuleProps.optString("MFA_ENDPOINT_NAME", null);
            JSONArray mfaConfigProps = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, false, mfaModuleName, mfaEndpointName, true);
            if (mfaConfigProps == null || mfaConfigProps.length() <= 0) {
               responseObject.put("result", "bypass");
               responseObject.put("status_msg", "Bypassing MFA as requested MFA mode is not applicable for the user.");
               return responseObject;
            }

            requestObject.put("LOGIN_ID", userId);
            if (userId != 0L && MFAUtil.isUserBlocked(policyId, userId)) {
               responseObject.put("result", "deny");
               responseObject.put("status_msg", "adssp.security.que.rp.ua.page.account.blocked_state");
               responseObject.put("status", "ACCOUNT_BLOCKED");
               logger.log(Level.INFO, "MFAAPIController :: doPreAuth : User Account Blocked");
               return responseObject;
            }

            JSONArray enrollmentModules = new JSONArray();
            JSONObject enrollmodule = new JSONObject();
            int noOfFactors = mfaModuleProps.getJSONObject("MFA_PROPS").optInt("MFA_NO_OF_FACTORS");
            enrollmodule.put("NO_OF_FACTORS", noOfFactors);
            enrollmodule.put("MODULE_ID", MFAUtil.getMFAAccessModuleId(mfaModuleName, mfaEndpointName));
            enrollmodule.put("AUTH_DETAILS", mfaConfigProps);
            enrollmentModules.put(enrollmodule);
            requestObject.put("ENROLL_MODULES", enrollmentModules);
            requestObject.put("UNSUPPORTED_ENROLL_METHODS", new JSONArray().put(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID));
            requestObject.put("LICENSE_COMPONENT", LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
            EnrollmentToken enrollmentToken = new EnrollmentToken(userId, policyId, userName, domainName, requestObject);
            userId = enrollmentToken.getLoginId();
            JSONObject mfaProps = mfaModuleProps.getJSONObject("MFA_PROPS");
            JSONObject mfaClientProps = mfaModuleProps.optJSONObject("MFA_CLIENT_PROPS");
            Boolean allowNotEnrolledUser = mfaModuleProps.has("MFA_PROPS") && mfaModuleProps.getJSONObject("MFA_PROPS").optBoolean("BYPASS_NOTENROLLED");
            Boolean isSecureLinkModeEnabled = mfaModuleProps.getJSONObject("MFA_PROPS").optBoolean("IS_SECURE_LINK_MODE_ENABLED");
            Boolean isEnrollmentAllowed = allowNotEnrolledUser
               && isSecureLinkModeEnabled
               && enrollmentToken.isPartiallyEnrolled()
               && enrollmentToken.isAbleToEnroll();
            if (isSecureLinkModeEnabled) {
               VCMailAuthenticator vcMailAuthenticator = new VCMailAuthenticator();
               String mailId = vcMailAuthenticator.getPriorityMailMobAttribute(
                  enrollmentToken.getPolicyId(), enrollmentToken.getLoginId(), enrollmentToken.getLoginName(), enrollmentToken.getDomainName(), "MAIL"
               );
               if (!StringUtil.isEmpty(mailId)) {
                  if (allowNotEnrolledUser && !enrollmentToken.isPartiallyEnrolled() && !enrollmentToken.isEnrolled()) {
                     isEnrollmentAllowed = true;
                     enrollmentToken.setEnrollAllowed(true);
                     mfaClientProps.put("OPERATION", "ENROLLMENT");

                     try {
                        userId = MFAUtil.consumeEMFALicenseIfNot(userId, userName, domainName);
                        enrollmentToken.setLoginId(userId);
                     } catch (ADSSPException var51) {
                        responseObject.put("result", "bypass");
                        responseObject.put("status_msg", "Bypassing MFA due to Invalid license");
                        logger.log(
                           Level.INFO,
                           "MFAAPIController :: doPreAuth : Product is not licensed or License limit Exceeded (License check failed), hence bypass given for MFA :: Exception -"
                              + licenseErrorMsg
                        );
                        return responseObject;
                     }
                  }

                  requestObject.put("USER_SECURE_LINK_MAIL_ID", mailId);
               } else if (allowNotEnrolledUser) {
                  logger.log(
                     Level.INFO,
                     "MFAAPIController :: doPreAuth : Not enrolled since user has no mail ID during secure link mode, user : "
                        + StringUtil.maskValue(enrollmentToken.getLoginName())
                        + "@"
                        + enrollmentToken.getDomainName()
                        + ", Policy ID: "
                        + enrollmentToken.getPolicyId()
                  );
                  handleNonEnrollmentCase(true, responseObject);
                  return responseObject;
               }
            }

            if (!enrollmentToken.isEnrolled() && !isEnrollmentAllowed) {
               logger.log(
                  Level.INFO,
                  "MFAAPIController :: doPreAuth : Not enrolled, user : "
                     + StringUtil.maskValue(enrollmentToken.getLoginName())
                     + "@"
                     + enrollmentToken.getDomainName()
                     + ", Policy ID: "
                     + enrollmentToken.getPolicyId()
               );
               handleNonEnrollmentCase(allowNotEnrolledUser, responseObject);
            } else {
               if (isEnrollmentAllowed) {
                  enrollmentToken.setUpdateEnrollmentType(true);
               }

               List<Long> mandatoryAuths = enrollmentToken.getMandatoryEnrolledAuths();
               List<Long> optionalAuths = enrollmentToken.getOptionalEnrolledAuths();
               if (mfaModuleProps.has("MFA_MODE_USER_COLUMN")) {
                  List<Long> userDisabledAuths = MFAConfigurationHandler.getUserDisabledAuths(userId, mfaModuleProps.optString("MFA_MODE_USER_COLUMN", null));
                  if (userDisabledAuths.size() > 0) {
                     optionalAuths.removeAll(userDisabledAuths);
                     if (optionalAuths.isEmpty()) {
                        Set<Long> enrolledAuths = enrollmentToken.getEnrolledAuths();

                        for (int i = 0; i < userDisabledAuths.size(); i++) {
                           if (enrolledAuths.contains(userDisabledAuths.get(i))) {
                              optionalAuths.add(userDisabledAuths.get(i));
                           }
                        }
                     }
                  }
               }

               long backupVCBit = MFAUtil.getRequiredPCValues(policyId, new JSONArray().put("BACKUP_VERIFICATION_CODE_ENABLED"), "SSPSecurity")
                  .optLong("BACKUP_VERIFICATION_CODE_ENABLED", 0L);
               boolean isBackupVCAllowed = backupVCBit == 1L && BackupVerificationCodeHandler.isBackupVerificationCodeEnrolled(enrollmentToken.getLoginId());
               mfaProps.put("IS_REDIRECT", true);
               Long mfaSessionTime = mfaProps.has("SESSION_EXPIRY_TIME") ? Long.parseLong(mfaProps.optString("SESSION_EXPIRY_TIME", null)) : 5L;
               if (!enrollmentToken.isEnrolled()) {
                  mfaProps.put("IS_RADIUS_MFA_ENROLLMENT", true);
                  if (enrollmentToken.getOptionalEnrolledAuths().size() == 0 && enrollmentToken.getMandatoryEnrolledAuths().size() == 0) {
                     mfaClientProps.put("OPTIONAL_AUTHS", enrollmentToken.getPartiallyEnrolledAuths());
                  }

                  int enrolledFactors = enrollmentToken.getMandatoryEnrolledAuths().size() + enrollmentToken.getOptionalEnrolledAuths().size();
                  noOfFactors = enrolledFactors < noOfFactors ? enrolledFactors : noOfFactors;
                  mfaProps.put("IS_REDIRECT", false);
               }

               mfaProps.put("MANDATORY_AUTHS", mandatoryAuths);
               mfaProps.put("OPTIONAL_AUTHS", optionalAuths);
               mfaProps.put("MFA_NO_OF_FACTORS", noOfFactors == 0 ? 1 : noOfFactors);
               mfaProps.put("POLICY_ID", enrollmentToken.getPolicyId());
               mfaProps.put("LOGIN_ID", enrollmentToken.getLoginId());
               mfaProps.put("DOMAIN_USER_NAME", enrollmentToken.getLoginName());
               mfaProps.put("DOMAIN_NAME", enrollmentToken.getDomainName());
               mfaProps.put("OBJECT_GUID", enrollmentToken.getObjectGUID());
               mfaProps.put("IS_BACKUP_VC_CONFIGURED", isBackupVCAllowed);
               long captchaBitValueForBackupCode = MFAUtil.getDefaultCaptchaBitValues().getLong("BACKUP_CODE_VERIFICATION_AUTHENTICATOR");
               mfaProps.put("CAPTCHA_BC", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForBackupCode) == 0L);
               mfaProps.put("ENABLE_AUDIO_CAPTCHA", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("audioCaptcha")));
               mfaProps.put("SUPRESS_MFA_BACKUP_FAILURE_AUDIT", "true".equalsIgnoreCase(ADSSPPersUtil.getSyMParameter("SUPRESS_VPN_MFA_BACKUP_FAILURE_AUDIT")));
               mfaProps.put("SKIP_CHOOSE_RECIPIENT", mfaClientProps.optBoolean("SKIP_CHOOSE_RECIPIENT"));
               requestObject.put("IS_SECURE_LINK_MODE_ENABLED", mfaProps.getBoolean("IS_SECURE_LINK_MODE_ENABLED"));
               if (!"ENROLLMENT".equalsIgnoreCase(mfaClientProps.optString("OPERATION"))) {
                  MFAController.constructFactorAuthToken(enrollmentToken, mfaProps, requestObject);
               }

               requestObject.put("POLICY_ID", policyId);
               JSONObject mfaApiSessionProps = new JSONObject();
               mfaApiSessionProps.put("ENROLLMENT_TOKEN", enrollmentToken);
               mfaApiSessionProps.put("MFA_PROPS", mfaProps);
               mfaApiSessionProps.put("MFA_CLIENT_PROPS", mfaClientProps);
               JSONObject reqHostDetails = CommonUtil.getHostDetails(requestObject.optString("IP_ADDRESS"));
               JSONObject sspMFAAccessAuditRow = MFAAudit.getSSPMFAAuditRowObject(
                  enrollmentToken.getLoginName(),
                  enrollmentToken.getDomainName(),
                  PolicyHandler.getPolicyName(enrollmentToken.getPolicyId()),
                  MFAAudit.getMFAAuditTypeId("Identity Verification"),
                  MFAAudit.getMFAAccessModuleId("LOGIN", MFAAudit.getMFAAccessEndPointID(requestObject)),
                  MFAAudit.getMFAAccessModeId(requestObject),
                  System.currentTimeMillis(),
                  requestObject.optString("USER_AGENT"),
                  4,
                  "adssp.report.audit.mfa_initiated"
               );
               sspMFAAccessAuditRow.put("ACCESS_HOST_NAME", reqHostDetails.optString("host"));
               sspMFAAccessAuditRow.put("ACCESS_IP", reqHostDetails.optString("ip"));
               Long mfaAccessAuditId = AuditOperation.getInstance(AuditOperation.AUDIT_TABLES.SSP_MFA_AUDIT.getName())
                  .addMFAReportsAudit("SSPMFAAudit", sspMFAAccessAuditRow);
               mfaApiSessionProps.put("MFA_ACCESS_AUDIT_ID", mfaAccessAuditId);
               MFAAudit.doLogForward(sspMFAAccessAuditRow.put("AUDIT_ID", mfaAccessAuditId));
               mfaApiSessionProps.put("IS_AUDIT_INITIATED", true);
               JSONObject mfaAuditEventData = MFAAudit.constructMFAAuditInitEventObject(sspMFAAccessAuditRow);
               mfaApiSessionProps.put("MFA_INIT_EVENT_DATA", mfaAuditEventData);
               String mfaTransId = null;
               if (requestObject.optBoolean("IS_SECURE_LINK_MODE_ENABLED")) {
                  Long secureLinkExpireTime = System.currentTimeMillis() + (long)SendSecureLink.getSecureLinkExpireTime() * 60L * 1000L;
                  JSONObject mfaSessionProps = mfaApiSessionProps.getJSONObject("MFA_PROPS");
                  mfaSessionProps.put("vpn_status", "check_auth_status");
                  JSONObject userPersonalizeSettings = PersonalizeHandler.getUserPersonalizedSettings(
                     enrollmentToken.getLoginId(), enrollmentToken.getPolicyId()
                  );
                  if (userPersonalizeSettings != null) {
                     mfaSessionProps.put("WELCOME_NAME", userPersonalizeSettings.optString("WELCOME_NAME"));
                  }

                  String isShowDomainInfo = MFAUtil.getRequiredPCValue(policyId, "SHOW_DOMAIN_INFO", "SSPSecurity");
                  if ("1".equals(isShowDomainInfo)) {
                     mfaSessionProps.put("SHOW_DOMAIN_INFO", true);
                     String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
                     mfaSessionProps.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
                  }

                  mfaTransId = SessionFactory.createSession(mfaApiSessionProps, secureLinkExpireTime);
                  JSONObject sessionMFAProps = SessionFactory.getSession(mfaTransId);
                  setMFASessionInHttpSession(requestObject, sessionMFAProps);
                  requestObject.put("mfa_transaction_id", mfaTransId);
                  if (!sendSecureLink(requestObject)) {
                     responseObject.put("result", "deny");
                     responseObject.put("status_msg", "adssp.mfa.endpoint.api.unable_to_send_secure_link");
                     deleteSession(mfaTransId);
                     mfaTransId = null;
                  }
               } else {
                  Long mfaSessionExpiryTime = System.currentTimeMillis() + mfaSessionTime * 60L * 1000L;
                  mfaTransId = SessionFactory.createSession(mfaApiSessionProps, mfaSessionExpiryTime);
               }

               if (!StringUtil.isEmpty(mfaTransId)) {
                  isEMFALicenseRequired = true;
                  responseObject.put("result", "allow");
                  responseObject.put("mfa_transaction_id", mfaTransId);
                  responseObject.put("status_msg", "Good to go for multi-factor authentication");
                  responseObject.put("max_idle_time", mfaSessionTime * 60L);
               }

               if (isEMFALicenseRequired) {
                  try {
                     MFAUtil.consumeEMFALicenseIfNot(userId, userName, domainName);
                  } catch (ADSSPException var49) {
                     responseObject.put("result", "bypass");
                     responseObject.put("status_msg", "Bypassing MFA due to Invalid license");
                     logger.log(
                        Level.INFO,
                        "MFAAPIController :: doPreAuth : Product is not licensed or License limit Exceeded (License check failed), hence bypass given for MFA :: Exception -"
                           + licenseErrorMsg
                     );
                  }
               }
            }

            if (userId > 0L) {
               final Long userLoginId = userId;
               (new Thread() {
                     @Override
                     public void run() {
                        try {
                           EnrollmentHandler.getProductEnrollmentToken(userLoginId, policyId, new JSONObject());
                        } catch (Exception var2) {
                           MFAAPIController.logger
                              .log(Level.INFO, "MFAAPIController :: doPreAuth : Exception occured in getProductEnrollmentToken - ", (Throwable)var2);
                        }
                     }
                  })
                  .start();
               return responseObject;
            }
         } catch (Exception var52) {
            logger.log(Level.SEVERE, "MFAAPIController:: doPreAuth : Exception - ", (Throwable)var52);
         }

         return responseObject;
      } finally {
         if (!responseObject.has("result")) {
            responseObject.put("result", "bypass");
            responseObject.put("status_msg", "Internal Server error");
         }
      }
   }

   public static void authenticate(String mfaTransId, JSONObject requestObject, JSONObject responseObject, boolean destroyHttpSessionPostAuth) {
      try {
         JSONObject sessionMFAProps = SessionFactory.getSession(mfaTransId);
         if (sessionMFAProps == null) {
            responseObject.put("result", "failure");
            responseObject.put("status_msg", "adssp.mfa.endpoint.api.status_msg.session_invalid");
            responseObject.put("status", "failure");
            logger.log(Level.INFO, "MFAAPIController :: authenticate : Invalid MFA Session transanction");
         } else {
            setMFASessionInHttpSession(requestObject, sessionMFAProps);
            HttpSession session = (HttpSession)requestObject.get("SESSION");
            JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
            String mfaVerificationStatus = "";
            Boolean isSecureLinkMode = mfaProps.optBoolean("IS_SECURE_LINK_MODE_ENABLED");
            if (!isSecureLinkMode) {
               MFAController.doAuthenticate(requestObject, responseObject);
            } else {
               JSONObject mfaClientProps = sessionMFAProps.optJSONObject("MFA_CLIENT_PROPS");
               JSONObject mfaStatus = mfaClientProps.optJSONObject("MFA_STATUS");
               mfaVerificationStatus = mfaStatus != null ? mfaStatus.optString("STATUS") : "";
            }

            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
            if ((!responseObject.has("LOAD") || !"VERIFICATION_SUCCESS".equals(responseObject.optString("LOAD", null))) && !isSecureLinkMode) {
               SessionFactory.updateSession(mfaTransId, "MFA_PROPS", mfaProps);
               responseObject.put("MFA_NO_OF_FACTORS", mfaProps.optString("MFA_NO_OF_FACTORS", null));
               responseObject.put("TOTAL_NO_OF_FACTORS", mfaProps.optString("TOTAL_NO_OF_FACTORS", null));
               responseObject.put("IS_BACKUP_VC_ALLOWED", mfaProps.optBoolean("IS_BACKUP_VC_CONFIGURED"));
            } else {
               if ("successRedirect".equals(responseObject.optString("REPLACE_LOCATION"))
                  || "allow".equalsIgnoreCase(mfaProps.optString("vpn_status")) && "SUCCESS".equals(mfaVerificationStatus)) {
                  logger.log(Level.INFO, "MFAAPIController :: authenticate : MFA success");
                  responseObject.put("result", "success");
                  responseObject.put("status", "success");
                  responseObject.put("status_msg", rb.getString("adssp.mfa.endpoint.api.status_msg.success"));
                  Long policyId = sessionMFAProps.optJSONObject("MFA_PROPS").optLong("POLICY_ID");
                  JSONArray radiusResponseAttributes = RadiusMFAHandler.getResponseAttributesForMFA(policyId);
                  if (radiusResponseAttributes != null && !radiusResponseAttributes.isEmpty()) {
                     responseObject.put("RADIUS_RESPONSE_ATTRIBUTES", radiusResponseAttributes);
                  }
               } else {
                  logger.log(Level.INFO, "MFAAPIController :: authenticate : MFA failure");
                  responseObject.put("result", "failure");
                  responseObject.put("status", "failure");
                  if (sessionMFAProps.getJSONObject("MFA_CLIENT_PROPS").has("MFA_STATUS")) {
                     JSONObject mfaStatusObj = sessionMFAProps.getJSONObject("MFA_CLIENT_PROPS").getJSONObject("MFA_STATUS");
                     responseObject.put("status_msg", mfaStatusObj.optString("STATUS_MESSAGE"));
                  } else {
                     responseObject.put("status_msg", "adssp.mfa.endpoint.api.status_msg.failure");
                  }
               }

               if (mfaProps != null) {
                  responseObject.put("DOMAIN_USER_NAME", mfaProps.optString("DOMAIN_USER_NAME", null));
                  responseObject.put("DOMAIN_NAME", mfaProps.optString("DOMAIN_NAME", null));
               }
            }
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "MFAAPIController:: authenticate : Exception - ", (Throwable)var20);
      } finally {
         if (destroyHttpSessionPostAuth) {
            logger.log(Level.INFO, "MFAAPIController :: Destroying MFA session");

            try {
               ((HttpSession)requestObject.get("SESSION")).invalidate();
            } catch (Exception var19) {
            }
         }
      }
   }

   public static void setMFASessionInHttpSession(JSONObject requestObject, JSONObject sessionMFAProps) {
      try {
         if (sessionMFAProps != null) {
            HttpSession session = (HttpSession)requestObject.get("SESSION");
            EnrollmentToken enrollmentToken = new EnrollmentToken(sessionMFAProps.optString("ENROLLMENT_TOKEN", null));
            session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
            JSONObject mfaProps = sessionMFAProps.optJSONObject("MFA_PROPS", null);
            if (mfaProps != null) {
               if (!"ENROLLMENT".equalsIgnoreCase(sessionMFAProps.optJSONObject("MFA_CLIENT_PROPS").optString("OPERATION"))) {
                  JSONArray authFactorTokenStrings = mfaProps.getJSONArray("AUTH_FACTOR_TOKEN");
                  JSONArray authFactorTokenObjs = new JSONArray();

                  for (int i = 0; i < authFactorTokenStrings.length(); i++) {
                     AuthFactorToken authFactorToken = new AuthFactorToken((String)authFactorTokenStrings.get(i));
                     authFactorTokenObjs.put(authFactorToken);
                  }

                  mfaProps.put("AUTH_FACTOR_TOKEN", authFactorTokenObjs);
               }

               session.setAttribute("MFA_PROPS", mfaProps);
               session.setAttribute("MFA_CLIENT_PROPS", sessionMFAProps.optJSONObject("MFA_CLIENT_PROPS"));
            }

            if (sessionMFAProps.has("PSS_PROPS")) {
               session.setAttribute("PSS_PROPS", sessionMFAProps.getJSONObject("PSS_PROPS"));
            }

            session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
            session.setAttribute("MFA_PROPS", mfaProps);
            session.setAttribute(
               "IS_MODULE_BLOCKING_ENABLED", MFAUtil.isModuleEnabled(enrollmentToken.getPolicyId(), MFAConstants.BlockingModule.EPVPN_MFA.getBitValue())
            );
            session.setAttribute("BLOCKING_MODULE_TYPE", MFAConstants.BlockingModule.EPVPN_MFA.getBitValue());
            session.setAttribute("MFA_ACCESS_AUDIT_ID", sessionMFAProps.optLong("MFA_ACCESS_AUDIT_ID"));
            session.setAttribute("IS_AUDIT_INITIATED", sessionMFAProps.optBoolean("IS_AUDIT_INITIATED"));
            JSONObject mfaAuditEventData = sessionMFAProps.optJSONObject("MFA_INIT_EVENT_DATA");
            session.setAttribute("MFA_INIT_EVENT_DATA", mfaAuditEventData);
            session.setAttribute("MFA_CLIENT_PROPS", sessionMFAProps.optJSONObject("MFA_CLIENT_PROPS"));
            if (mfaProps.has("IS_RADIUS_MFA_ENROLLMENT")) {
               session.setAttribute("IS_RADIUS_MFA_ENROLLMENT", mfaProps.getBoolean("IS_RADIUS_MFA_ENROLLMENT"));
               session.setAttribute("SESSION_EXPIRY_TIME", String.valueOf(mfaProps.getInt("SESSION_EXPIRY_TIME")));
            } else if (sessionMFAProps.has("IS_FIDO_MACHINE_MFA_ENROLLMENT")) {
               session.setAttribute("IS_FIDO_MACHINE_MFA_ENROLLMENT", sessionMFAProps.getBoolean("IS_FIDO_MACHINE_MFA_ENROLLMENT"));
               session.setAttribute("SESSION_EXPIRY_TIME", String.valueOf(sessionMFAProps.getInt("SESSION_EXPIRY_TIME")));
            }

            Locale userLocale = ResourceBundleMgr.getInstance().getLocale(ResourceBundleMgr.getInstance().getClientLocaleId(enrollmentToken.getLoginId()));
            requestObject.put("LOCALE", userLocale);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "MFAAPIController:: setMFASessionInHttpSession : Exception - ", (Throwable)var9);
      }
   }

   public static void deleteSession(String mfaTransId) {
      try {
         JSONObject sessionMFAProps = SessionFactory.getSession(mfaTransId);
         if (sessionMFAProps != null) {
            if (sessionMFAProps.has("MFA_PROPS") && sessionMFAProps.getJSONObject("MFA_PROPS").has("REQUEST_ID")) {
               SSPMobileAppAuthenticator.deleteRequest(sessionMFAProps.getJSONObject("MFA_PROPS").optString("REQUEST_ID", null));
            }

            SessionFactory.deleteSession(mfaTransId);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "MFAAPIController:: deleteSession : Exception - ", (Throwable)var2);
      }
   }

   public static boolean sendSecureLink(JSONObject requestObject) {
      try {
         String mailId = requestObject.optString("USER_SECURE_LINK_MAIL_ID");
         if (!StringUtil.isEmpty(mailId)) {
            requestObject.put("emailAddress", mailId);
            VCMailAuthenticator.sendSecureLink(requestObject);
            HttpSession session = (HttpSession)requestObject.get("SESSION");
            JSONObject clientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
            JSONObject mfaStatus = clientProps.getJSONObject("MFA_STATUS");
            if (mfaStatus.has("STATUS")
               && mfaStatus.getString("STATUS").equalsIgnoreCase("success")
               && mfaStatus.has("SECURE_LINK")
               && mfaStatus.getBoolean("SECURE_LINK")) {
               return true;
            }
         } else {
            String errorMessage = "adssp.reports.delivery_rep_invalid_contact.email";
            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
            AuditAPI.getInstance()
               .addUserAttemptsAuditLog(
                  requestObject.optString("IP_ADDRESS", null),
                  RadiusMFAHandler.getAuditAccessMode("VPN"),
                  requestObject.optString("user_name", null),
                  requestObject.optString("domain_name", null),
                  RadiusMFAHandler.getUserAttemptAuditType("VPN"),
                  rb.getString(errorMessage),
                  -1,
                  requestObject.getLong("POLICY_ID")
               );
         }

         return false;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "MFAAPIController:: sendSecureLink : Exception - ", (Throwable)var5);
         return false;
      }
   }

   public static void handleNonEnrollmentCase(Boolean allowNotEnrolledUser, JSONObject responseObject) {
      if (allowNotEnrolledUser) {
         responseObject.put("result", "bypass");
         responseObject.put("status_msg", "Bypassing MFA");
      } else {
         responseObject.put("result", "deny");
         responseObject.put("status", "enroll");
         responseObject.put("status_msg", "adssp.mfa.endpoint.api.status_msg.not_enrolled");
      }
   }
}
