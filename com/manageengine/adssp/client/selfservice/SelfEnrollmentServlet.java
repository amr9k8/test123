package com.manageengine.adssp.client.selfservice;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthHandler;
import com.manageengine.adssp.client.mfa.MFAServlet;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_FEATURES;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mfa.RedirectException;
import com.manageengine.adssp.server.mfa.MFAConstants.BlockingModule;
import com.manageengine.adssp.server.mfa.MFAConstants.MFAAccessModule;
import com.manageengine.adssp.server.mfa.authenticators.MultiFactAuthenticatorInterface;
import com.manageengine.adssp.server.mfa.authenticators.VCMailAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.VCMobileAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants.SecureQRState;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.mfa.backupcode.BackupVerificationCodeHandler;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class SelfEnrollmentServlet {
   private static final Logger LOGGER = Logger.getLogger(SelfEnrollmentServlet.class.getName());
   private static volatile SelfEnrollmentServlet instance = null;

   public static SelfEnrollmentServlet getInstance() {
      if (instance == null) {
         synchronized (SelfEnrollmentServlet.class) {
            if (instance == null) {
               instance = new SelfEnrollmentServlet();
            }
         }
      }

      return instance;
   }

   public void doAction(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession(false);

      try {
         CommonUtil.parseRequest(request, requestObject);
         MFAServlet.getInstance().parseRequest(request, requestObject);
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         if (request.getUserPrincipal() == null && (enrollmentToken == null || !enrollmentToken.isEnrollAllowed())) {
            response.sendError(403);
            return;
         }

         EnrollmentHandler.doAction(requestObject, responseObject);
         if (MFAUtil.hasSystemMFASession(session)) {
            responseObject.put("IS_SYSTEM_MFA", true);
            responseObject.put("SYSTEM_MFA_DEFAULT_EXPIRE_TIME", session.getMaxInactiveInterval());
            responseObject.put("SYSTEM_MFA_TYPE", MFAUtil.getSystemMFATypeFromSession(session));
            session.setAttribute("IS_LOGON_AGENT_DEPRECATED_API", true);
            responseObject.put("IS_LOGON_AGENT_DEPRECATED_API", Boolean.valueOf(String.valueOf(session.getAttribute("IS_LOGON_AGENT_DEPRECATED_API"))));
         } else {
            if (MobileUtil.isUserAgentMobile(request.getHeader("User-Agent").toLowerCase())
               && session.getAttribute("FIDO_SECURE_QR_STATE") != null
               && ((String)session.getAttribute("FIDO_SECURE_QR_STATE")).equalsIgnoreCase(SecureQRState.LINK_ACCESSED.getStringValue())
               && !requestObject.has("FIDO_ENROLLMENT_RESPONSE")
               && !requestObject.has("CREDENTIAL_NAME")) {
               MobileUtil.doMobileForward(request, response, responseObject);
               return;
            }

            if (session.getAttribute("mfa_transaction_id") != null) {
               if (session.getAttribute("IS_FIDO_MACHINE_MFA_ENROLLMENT") != null) {
                  responseObject.put("IS_FIDO_SECURE_QR", true);
               } else {
                  responseObject.put("IS_RADIUS_MFA", true);
               }

               if (responseObject.has("IS_ENROLLED") && responseObject.getBoolean("IS_ENROLLED")) {
                  responseObject.put("REPLACE_LOCATION", "../SecureLinkMFAResponse.cc");
                  MFAController.setMFAClientResponse("MFA_STATUS", "SUCCESS", "SUCCESS", requestObject, false);
               }
            }
         }

         responseObject.put("IS_FROM_ENROLLMENT", true);
      } catch (RedirectException var14) {
         var14.doRedirect(request, response);
         return;
      } catch (ADSSPException var15) {
         if ("VC_OTP_ATTEMPT_THRESHOLD_REACHED".equalsIgnoreCase(var15.getMessage())) {
            session.invalidate();
            response.sendError(302);
            return;
         }

         if (var15.getMessage().equalsIgnoreCase("adssp.domain_user.enrollment.status_msg.failure_update_duov4")
            || var15.getMessage().equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")) {
            String url = request.getContextPath();
            String pssOperation = session.getAttribute("PSS_OPERATION") != null ? (String)session.getAttribute("PSS_OPERATION") : null;
            if (MFAUtil.hasOWATFASession(session)) {
               session.removeAttribute("MFA_CLIENT_PROPS");
               url = url + "/showLogin.cc?action=authenticationFailed&isFromTFA=true";
            } else if (MFAUtil.hasSystemMFASession(session)) {
               url = url + "/MachineMFAResponse.cc";
            } else if (session.getAttribute("IS_GINA") == null
               || !(Boolean)session.getAttribute("IS_GINA")
               || pssOperation == null
               || !pssOperation.equalsIgnoreCase("RESET") && !pssOperation.equalsIgnoreCase("UNLOCK")) {
               url = url + "/showLogin.cc?action=authenticationFailed&isFromTFA=true";
               AuthHandler.logout(request, response);
            } else {
               url = url + "/accounts/authVerify?operation=" + pssOperation + "&isGina=" + true;
            }

            responseObject.put("LOAD", "N/A");
            responseObject.put("REPLACE_LOCATION", url);
            request.getSession().setAttribute("ENROLLMENT_ERROR", var15.getMessage());
            LOGGER.log(Level.SEVERE, "Error occurred while verifying response from Duo or User is blocked. Logging out the user: ", (Throwable)var15);
         }
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Error Occurred While : " + var16.getMessage(), (Throwable)var16);
      } finally {
         if (request.getSession().getAttribute("PSS_OPERATION") != null) {
            responseObject.put("OPERATION", session.getAttribute("PSS_OPERATION").toString().toLowerCase());
         }
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getListViewData(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession(false);

      try {
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         Boolean isTFASkippedUser = session.getAttribute("IS_TFA_SKIPPED_USER") != null
            ? (Boolean)request.getSession().getAttribute("IS_TFA_SKIPPED_USER")
            : false;
         if (!isTFASkippedUser || enrollmentToken == null) {
            enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(
               AuthUtil.getUserCredential().getLoginId(), (Long)session.getAttribute("POLICY_ID"), requestObject
            );
         }

         session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
         session.setAttribute("IS_SUBFRAME_REQUEST", requestObject.optBoolean("IS_SUBFRAME_REQUEST"));
         if (!enrollmentToken.isEnrolled() && enrollmentToken.containsEnrollableAuths()) {
            this.doAction(request, response);
         } else {
            if (request.getSession().getAttribute("FORCE_ENROLL_TFA") != null) {
               request.getSession().removeAttribute("FORCE_ENROLL_TFA");
            }

            ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
            List<Long> rpMfaDetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(enrollmentToken.getPolicyId(), MFAAccessModule.RESET_MODULE_ID)
               .get("ENABLED_AUTHS");
            List<Long> uaMfaDetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(enrollmentToken.getPolicyId(), MFAAccessModule.UNLOCK_MODULE_ID)
               .get("ENABLED_AUTHS");
            List<Long> tfaDetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(enrollmentToken.getPolicyId(), MFAAccessModule.PRODUCT_LOGIN_MODULE_ID)
               .get("ENABLED_AUTHS");
            List<Long> ssoMfaDetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(enrollmentToken.getPolicyId(), MFAAccessModule.SSO_LOGIN_MODULE_ID)
               .get("ENABLED_AUTHS");
            List<Long> winTFADetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(
                  enrollmentToken.getPolicyId(), MFAAccessModule.MACHINE_LOGIN_MODULE_ID
               )
               .get("ENABLED_AUTHS");
            List<Long> vpnMFADetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(enrollmentToken.getPolicyId(), MFAAccessModule.VPN_LOGIN_MODULE_ID)
               .get("ENABLED_AUTHS");
            List<Long> owaMFADetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(enrollmentToken.getPolicyId(), MFAAccessModule.OWA_LOGIN_MODULE_ID)
               .get("ENABLED_AUTHS");
            List<Long> offlineMFADetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(
                  enrollmentToken.getPolicyId(), MFAAccessModule.OFFLINE_LOGIN_MODULE_ID
               )
               .get("ENABLED_AUTHS");
            String tfaString = rb.getString("adssp.selfservice.enrollment.configured_modes.adssp_login");
            String ssoMfaString = rb.getString("adssp.configuration.mfa.sso_apps_mfa.module_name");
            String winTFAString = rb.getString("adssp.admin.policies.gina_install.module_windows_tfa");
            String rpString = rb.getString("adssp.selfservice.enrollment.configured_modes.reset_password");
            String UAString = rb.getString("adssp.selfservice.enrollment.configured_modes.unlock_account");
            String owaMFAString = rb.getString("adssp.configuration.mfa.endpoint.owa_mfa.module_name");
            String vpnMFAString = rb.getString("adssp.configuration.mfa.endpoint.vpn_mfa.module_name");
            String offlineMFAString = rb.getString("adssp.configuration.mfa.endpoint.offline_mfa.module_name");

            for (Long authId : enrollmentToken.getEnrolledAuths()) {
               JSONObject authData = new JSONObject();
               JSONObject authObject = MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(authId));
               Class c = Class.forName(authObject.optString("AUTHENTICATOR_CLASS", null));
               MultiFactAuthenticatorInterface authInstance = (MultiFactAuthenticatorInterface)c.newInstance();
               authInstance.loadListViewData(requestObject, authData);
               List<String> enabledMfaModulesTextList = new ArrayList<>();
               if (rpMfaDetails.contains(authId)) {
                  enabledMfaModulesTextList.add(rpString);
               }

               if (uaMfaDetails.contains(authId)) {
                  enabledMfaModulesTextList.add(UAString);
               }

               if (tfaDetails.contains(authId)) {
                  enabledMfaModulesTextList.add(tfaString);
               }

               if (ssoMfaDetails.contains(authId)) {
                  enabledMfaModulesTextList.add(ssoMfaString);
               }

               if (winTFADetails.contains(authId)) {
                  enabledMfaModulesTextList.add(winTFAString);
               }

               if (vpnMFADetails.contains(authId)) {
                  enabledMfaModulesTextList.add(vpnMFAString);
               }

               if (owaMFADetails.contains(authId)) {
                  enabledMfaModulesTextList.add(owaMFAString);
               }

               if (offlineMFADetails.contains(authId)) {
                  enabledMfaModulesTextList.add(offlineMFAString);
               }

               if (enabledMfaModulesTextList.size() > 0) {
                  StringBuilder enabledMfaModulesText = new StringBuilder(rb.getString("adssp.selfservice.enrollment.common.configured_modes.one"));
                  enabledMfaModulesText.append(" ");
                  enabledMfaModulesText.append(enabledMfaModulesTextList.get(0));

                  for (int i = 1; i < enabledMfaModulesTextList.size(); i++) {
                     enabledMfaModulesText.append(", ");
                     enabledMfaModulesText.append(enabledMfaModulesTextList.get(i));
                  }

                  enabledMfaModulesText.append(".");
                  authData.put("CONFIGURED_MODE", enabledMfaModulesText.toString());
               }

               responseObject.put(Long.toString(authId), authData);
            }

            if (enrollmentToken.getEnabledAuths().contains(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID)
               && !responseObject.has(Long.toString(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID))) {
               Class cx = Class.forName(
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_CLASS", null)
               );
               MultiFactAuthenticatorInterface authInstancex = (MultiFactAuthenticatorInterface)cx.newInstance();
               JSONObject authDatax = new JSONObject();
               authInstancex.loadListViewData(requestObject, authDatax);
               responseObject.put(Long.toString(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID), authDatax);
            }

            if (enrollmentToken.getEnabledAuths().contains(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID)
               && !responseObject.has(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID))) {
               Class cx = Class.forName(
                  MFAConfigurationHandler.getAuthenticatorDetails()
                     .getJSONObject(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID))
                     .optString("AUTHENTICATOR_CLASS", null)
               );
               MultiFactAuthenticatorInterface authInstancex = (MultiFactAuthenticatorInterface)cx.newInstance();
               JSONObject authDatax = new JSONObject();
               authInstancex.loadListViewData(requestObject, authDatax);
               responseObject.put(Long.toString(MFAConfigurationHandler.FIDO_AUTH_VERIFICATION_ID), authDatax);
            }

            responseObject.put("SHOW_MANAGE", tfaDetails.size() > 0 || winTFADetails.size() > 0 || ssoMfaDetails.size() > 0 || owaMFADetails.size() > 0);
            String isBackupVCEnabled = MFAUtil.getRequiredPCValue(enrollmentToken.getPolicyId(), "BACKUP_VERIFICATION_CODE_ENABLED", "SSPSecurity");
            responseObject.put("SHOW_BACKUP_VC_MANAGE", "1".equals(isBackupVCEnabled));
            if ("1".equals(isBackupVCEnabled)) {
               String generatedTime = BackupVerificationCodeHandler.getBackupVerificationCodeGeneratedTime(
                  enrollmentToken.getLoginId(), enrollmentToken.getLoginId(), true
               );
               if (generatedTime != null) {
                  responseObject.put("BACKUP_VC_LAST_GENERATED_TIME", generatedTime);
               }
            }

            List<Long> enrolledAuths = new ArrayList<>(enrollmentToken.getEnrolledAuths());
            List<Long> optionalAuths = new ArrayList<>(enrollmentToken.getEnabledAuths());
            optionalAuths.removeAll(enrolledAuths);
            Boolean isHardwareToken = TOTPUtil.isHardwareToken(enrollmentToken.getPolicyId());
            if (optionalAuths.contains(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
               JSONObject totpConfigDetails = TOTPUtil.getConfigurationDetails(
                  enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0]
               );
               responseObject.put("CUSTOM_TOTP_AUTH_NAME", totpConfigDetails.optString("AUTHENTICATOR_NAME", null));
               responseObject.put("CUSTOM_TOTP_AUTH_LOGO", totpConfigDetails.optString("AUTH_LOGO", null));
            }

            responseObject.put("IS_HARDWARE_TOKEN", isHardwareToken);
            responseObject.put("IS_SEC_MAIL_ENROLLMENT_ALLOWED", VCMailAuthenticator.isSecondaryMailEnrollmentAllowed(enrollmentToken.getPolicyId()));
            responseObject.put("IS_SEC_MOBILE_ENROLLMENT_ALLOWED", VCMobileAuthenticator.isSecondaryMobileEnrollmentAllowed(enrollmentToken.getPolicyId()));
            responseObject.put("ENROLLED_AUTHS", EnrollmentHandler.getAuthsByDefaultPriority(enrolledAuths));
            responseObject.put("OPTIONAL_AUTHS", EnrollmentHandler.getAuthsByDefaultPriority(optionalAuths));
            responseObject.put("IS_ENROLLED", !enrollmentToken.containsEnrollableAuths());
            responseObject.put("LOAD", "N/A");
            responseObject.put("LOAD_LIST_VIEW", true);
            if (session.getAttribute("IS_TFA_SKIPPED_USER") != null) {
               session.removeAttribute("IS_TFA_SKIPPED_USER");
               session.setAttribute(
                  "ENROLLMENT_TOKEN", EnrollmentHandler.getProductEnrollmentToken(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject)
               );
            }
         }
      } catch (Exception var34) {
         LOGGER.log(Level.SEVERE, var34.getMessage());
         if ("Invalid module params".equalsIgnoreCase(var34.getMessage())) {
            response.setHeader("Location", "/Unauthorized.do");
            response.sendError(401);
         }
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void editEnrollmentData(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession(false);
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      String enrollmentAction = "REGISTER";

      label183: {
         try {
            CommonUtil.parseRequest(request, requestObject);
            MFAUtil.parseRequestForMFA(request, requestObject);
            if (!enrollmentToken.isEnrolled() && enrollmentToken.containsEnrollableAuths()) {
               this.doAction(request, response);
            } else {
               long authId = requestObject.optLong("AUTH_ID");
               Long enrollmentType = EnrollmentHandler.getEnrollmentType((Long)session.getAttribute("ADMP_SESSION_LOGIN_ID"));
               if ((enrollmentType & EnrollmentHandler.authIdVsEnrollment[(int)authId]) != 0L) {
                  enrollmentAction = "MODIFY";
               }

               if (authId > 0L && authId <= 20L) {
                  if (!requestObject.optString("ACTION").equalsIgnoreCase("REMOVE")
                     || EnrollmentHandler.isAbleToRemove(enrollmentToken, authId, enrollmentToken.getPolicyId(), requestObject, responseObject)) {
                     JSONObject authObject = MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(authId));
                     Boolean isModuleEnabled = MFAUtil.isModuleEnabled(enrollmentToken.getPolicyId(), BlockingModule.ENROLLMENT.getBitValue());
                     session.setAttribute("IS_MODULE_BLOCKING_ENABLED", isModuleEnabled);
                     session.setAttribute("BLOCKING_MODULE_TYPE", BlockingModule.ENROLLMENT.getBitValue());
                     Class c = Class.forName(authObject.optString("AUTHENTICATOR_CLASS", null));
                     MultiFactAuthenticatorInterface authInstance = (MultiFactAuthenticatorInterface)c.newInstance();
                     if (requestObject.optBoolean("REVERT_BACK")) {
                        authInstance.handleBack(requestObject, "ENROLLMENT");
                        responseObject.put("isEditEnrollment", true);
                     }

                     authInstance.doEnrollmentAction(requestObject, responseObject);
                     if (isModuleEnabled) {
                        JSONObject userBlockedDetails = MFAUtil.getUserBlockedDetails(enrollmentToken.getPolicyId(), enrollmentToken.getLoginId());
                        if (userBlockedDetails.has("attemptsRemaining")) {
                           responseObject.put("ATTEMPTS_REMAINING", userBlockedDetails.optLong("attemptsRemaining"));
                        }
                     }

                     responseObject.put("isOverflowHidden", false);
                  }
               } else {
                  responseObject.put("eSTATUS", "INVALID AUTH_ID");
                  responseObject.put("isOverflowHidden", true);
               }

               if (responseObject.has("eSTATUS")) {
                  session.removeAttribute("authListFailure");
                  EnrollmentHandler.setAuthListFailure(session, authId);
                  if (!new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_ENROLLMENT_ACKNOWLEDGEMENT_METHODS)).contains(authId)) {
                     enrollmentToken.setSupportEnrollmentAckNotification(true);
                  }

                  if (enrollmentToken.isSupportEnrollmentAckNotification()) {
                     if (!requestObject.optString("ACTION").equalsIgnoreCase("REMOVE")) {
                        EnrollmentHandler.sendEnrollmentFailureAcknowledgment(
                           requestObject,
                           enrollmentToken.getPolicyId(),
                           enrollmentToken.getDomainName(),
                           enrollmentToken.getLoginName(),
                           "ENROLLMENT_MODIFICATION"
                        );
                     } else if (requestObject.optString("ACTION").equalsIgnoreCase("REMOVE")) {
                        EnrollmentHandler.sendEnrollmentFailureAcknowledgment(
                           requestObject, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), "DISENROLLMENT"
                        );
                     }
                  }
               }
            }
            break label183;
         } catch (ADSSPException var20) {
            if (var20.getMessage().equalsIgnoreCase("REGISTRATION_SUCCESS") || var20.getMessage().equalsIgnoreCase("SUCCESS")) {
               enrollmentToken.addEnrolledAuths(requestObject.optLong("AUTH_ID"));
               session.removeAttribute("authList");
               Long authIdx = enrollmentToken.getCurrentAuthId();
               EnrollmentHandler.setAuthList(session, requestObject.optLong("AUTH_ID"));
               if (!new ArrayList<>(Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_ENROLLMENT_ACKNOWLEDGEMENT_METHODS)).contains(authIdx)) {
                  enrollmentToken.setSupportEnrollmentAckNotification(true);
               }

               if (var20.getMessage().equalsIgnoreCase("REGISTRATION_SUCCESS")) {
                  if (enrollmentToken.isSupportEnrollmentAckNotification()) {
                     if (enrollmentAction.equals("MODIFY")) {
                        EnrollmentHandler.sendEnrolledAcknowledgement(
                           requestObject,
                           enrollmentToken.getPolicyId(),
                           enrollmentToken.getDomainName(),
                           enrollmentToken.getLoginName(),
                           "ENROLLMENT_MODIFICATION"
                        );
                     } else {
                        EnrollmentHandler.sendEnrolledAcknowledgement(
                           requestObject, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), "NEW_USER_ENROLLMENT"
                        );
                     }
                  }
               } else if (var20.getMessage().equalsIgnoreCase("SUCCESS") && enrollmentToken.isSupportEnrollmentAckNotification()) {
                  EnrollmentHandler.sendEnrolledAcknowledgement(
                     requestObject, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), "DISENROLLMENT"
                  );
               }

               if (requestObject.optString("ACTION").equalsIgnoreCase("REMOVE") && !responseObject.optBoolean("ENROLLMENT_REMOVAL_NOT_ALLOWED")) {
                  enrollmentToken.removeEnrolledAuths(requestObject.optLong("AUTH_ID"));
               }

               enrollmentToken = EnrollmentHandler.getProductEnrollmentToken(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), requestObject);
               if (var20.getMessage().equalsIgnoreCase("SUCCESS")) {
                  authIdx = requestObject.optLong("AUTH_ID");
                  EnrollmentHandler.updateEnrollmentType(enrollmentToken.getLoginId(), true, authIdx, true);
               } else {
                  EnrollmentHandler.updateEnrollmentType(enrollmentToken, true);
               }

               session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
               responseObject.put("LOAD", "N/A");
               break label183;
            }

            if (var20.getMessage().equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")) {
               String url = request.getContextPath() + "/showLogin.cc?action=authenticationFailed&isFromTFA=true";
               responseObject.put("REPLACE_LOCATION", url);
               responseObject.put("eSTATUS", "ATTEMPT_REACHED");
               AuthHandler.logout(request, response);
               request.getSession().setAttribute("ENROLLMENT_ERROR", var20.getMessage());
               break label183;
            }

            if (!"VC_OTP_ATTEMPT_THRESHOLD_REACHED".equalsIgnoreCase(var20.getMessage())) {
               break label183;
            }

            session.invalidate();
            response.sendError(302);
         } catch (Exception var21) {
            LOGGER.log(Level.SEVERE, "Error Occurred While : " + var21.getMessage(), (Throwable)var21);
            break label183;
         } finally {
            responseObject.put("DOMAIN_USER_NAME", enrollmentToken.getLoginName());
            responseObject.put("DOMAIN_NAME", enrollmentToken.getDomainName());
         }

         return;
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getEnabledAuths(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession(false);

      try {
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         CommonUtil.parseRequest(request, requestObject);
         List<Long> rpMfaDetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(enrollmentToken.getPolicyId(), MFAAccessModule.RESET_MODULE_ID)
            .get("ENABLED_AUTHS");
         List<Long> uaMfaDetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(enrollmentToken.getPolicyId(), MFAAccessModule.UNLOCK_MODULE_ID)
            .get("ENABLED_AUTHS");
         Hashtable<String, List<Long>> tfaDetails = MFAConfigurationHandler.getAuthDetails(
            enrollmentToken.getPolicyId(), MFAAccessModule.PRODUCT_LOGIN_MODULE_ID
         );
         List<Long> tfaEnabledAuthDetails = tfaDetails.get("ENABLED_AUTHS");
         List<Long> tfaMandatoryAuthDetails = tfaDetails.get("MANDATORY_AUTHS");
         Hashtable<String, List<Long>> ssoMfaDetails = MFAConfigurationHandler.getAuthDetails(
            enrollmentToken.getPolicyId(), MFAAccessModule.SSO_LOGIN_MODULE_ID
         );
         List<Long> ssoMfaEnabledAuthDetails = ssoMfaDetails.get("ENABLED_AUTHS");
         List<Long> ssoMfaMandatoryAuthDetails = ssoMfaDetails.get("MANDATORY_AUTHS");
         Hashtable<String, List<Long>> winTFADetails = MFAConfigurationHandler.getAuthDetails(
            enrollmentToken.getPolicyId(), MFAAccessModule.MACHINE_LOGIN_MODULE_ID
         );
         List<Long> winTFAEnabledAuthDetails = winTFADetails.get("ENABLED_AUTHS");
         List<Long> winTFAMandatoryAuthDetails = winTFADetails.get("MANDATORY_AUTHS");
         List<Long> vpnMFADetails = (List<Long>)MFAConfigurationHandler.getAuthDetails(enrollmentToken.getPolicyId(), MFAAccessModule.VPN_LOGIN_MODULE_ID)
            .get("ENABLED_AUTHS");
         Hashtable<String, List<Long>> owaMFADetails = MFAConfigurationHandler.getAuthDetails(
            enrollmentToken.getPolicyId(), MFAAccessModule.OWA_LOGIN_MODULE_ID
         );
         List<Long> owaMFAEnabledAuthDetails = owaMFADetails.get("ENABLED_AUTHS");
         List<Long> owaMFAMandatoryAuthDetails = owaMFADetails.get("MANDATORY_AUTHS");
         Hashtable<String, List<Long>> offlineMFADetails = MFAConfigurationHandler.getAuthDetails(
            enrollmentToken.getPolicyId(), MFAAccessModule.OFFLINE_LOGIN_MODULE_ID
         );
         List<Long> offlineMFAEnabledAuthDetails = offlineMFADetails.get("ENABLED_AUTHS");
         List<Long> offlineMFAMandatoryAuthDetails = offlineMFADetails.get("MANDATORY_AUTHS");
         JSONArray authDetails = new JSONArray();
         JSONArray requiredColumns = new JSONArray();
         requiredColumns.put("DISABLED_TFA_ENROLLMENTS").put("DISABLED_WIN_TFA_ENROLLMENTS");
         Long tfaDisabledAuths = 0L;
         Long winTFADisabledAuths = 0L;
         Long owaMFADisabledAuths = 0L;
         Long offlineMFADisabledAuths = 0L;
         Long ssoMFADisabledAuths = 0L;
         Criteria criteria = new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), enrollmentToken.getLoginId(), 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPUserPropertyMap", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPUserPropertyMap");
            tfaDisabledAuths = (Long)row.get("DISABLED_TFA_ENROLLMENTS");
            winTFADisabledAuths = (Long)row.get("DISABLED_WIN_TFA_ENROLLMENTS");
            owaMFADisabledAuths = (Long)row.get("DISABLED_OWA_MFA_ENROLLMENTS");
            offlineMFADisabledAuths = (Long)row.get("DISABLED_OFFLINE_MFA_ENROLLMENTS");
            ssoMFADisabledAuths = (Long)row.get("DISABLED_SSO_APPS_MFA_ENROLLMENTS");
         }

         JSONObject authenticatorDetails = MFAConfigurationHandler.getAuthenticatorDetails();
         boolean isAnyTFAEnabled = false;
         boolean isAnyWinTFAEnabled = false;
         boolean isAnyOwaMFAEnabled = false;
         boolean isAnyOfflineMFAEnabled = false;
         boolean isAnySSOMFAEnabled = false;

         for (long authId = 1L; authId <= 20L; authId++) {
            boolean rpMfaEnabled = rpMfaDetails.contains(authId);
            boolean uaMfaEnabled = uaMfaDetails.contains(authId);
            boolean tfaEnabled = tfaEnabledAuthDetails.contains(authId);
            boolean winTFAEnabled = winTFAEnabledAuthDetails.contains(authId);
            boolean ssoMFAEnabled = ssoMfaEnabledAuthDetails.contains(authId);
            boolean vpnMFAEnabled = vpnMFADetails.contains(authId);
            boolean owaMFAEnabled = owaMFAEnabledAuthDetails.contains(authId);
            boolean offlineMFAEnabled = offlineMFAEnabledAuthDetails.contains(authId);
            if ((rpMfaEnabled || uaMfaEnabled || tfaEnabled || winTFAEnabled || ssoMFAEnabled || vpnMFAEnabled || owaMFAEnabled || offlineMFAEnabled)
               && enrollmentToken.getEnrolledAuths().contains(authId)) {
               long enrollmentType = EnrollmentHandler.authIdVsEnrollment[(int)authId];
               JSONObject authDetail = new JSONObject();
               authDetail.put("IS_TFA_ENABLED", tfaEnabled);
               authDetail.put("DISABLE_MODE_FOR_TFA", (tfaDisabledAuths & enrollmentType) == enrollmentType);
               if (tfaEnabled && !isAnyTFAEnabled) {
                  isAnyTFAEnabled = !authDetail.optBoolean("DISABLE_MODE_FOR_TFA");
               }

               authDetail.put("IS_SSO_APPS_MFA_ENABLED", ssoMFAEnabled);
               authDetail.put("DISABLE_MODE_FOR_SSO_APPS_MFA", (ssoMFADisabledAuths & enrollmentType) == enrollmentType);
               if (ssoMFAEnabled && !isAnySSOMFAEnabled) {
                  isAnySSOMFAEnabled = !authDetail.optBoolean("DISABLE_MODE_FOR_SSO_APPS_MFA");
               }

               authDetail.put("IS_WIN_TFA_ENABLED", winTFAEnabled);
               authDetail.put("DISABLE_MODE_FOR_WIN_TFA", (winTFADisabledAuths & enrollmentType) == enrollmentType);
               if (winTFAEnabled && !isAnyWinTFAEnabled) {
                  isAnyWinTFAEnabled = !authDetail.optBoolean("DISABLE_MODE_FOR_WIN_TFA");
               }

               authDetail.put("IS_RP_MFA_ENABLED", rpMfaEnabled);
               authDetail.put("IS_UA_MFA_ENABLED", uaMfaEnabled);
               authDetail.put("IS_VPN_MFA_ENABLED", vpnMFAEnabled);
               authDetail.put("IS_OWA_MFA_ENABLED", owaMFAEnabled);
               authDetail.put("DISABLE_MODE_FOR_OWA_MFA", (owaMFADisabledAuths & enrollmentType) == enrollmentType);
               if (owaMFAEnabled && !isAnyOwaMFAEnabled) {
                  isAnyOwaMFAEnabled = !authDetail.optBoolean("DISABLE_MODE_FOR_OWA_MFA");
               }

               authDetail.put("IS_OFFLINE_MFA_ENABLED", offlineMFAEnabled);
               authDetail.put("DISABLE_MODE_FOR_OFFLINE_MFA", (offlineMFADisabledAuths & enrollmentType) == enrollmentType);
               if (offlineMFAEnabled && !isAnyOfflineMFAEnabled) {
                  isAnyOfflineMFAEnabled = !authDetail.optBoolean("DISABLE_MODE_FOR_OFFLINE_MFA");
               }

               authDetail.put("AUTHENTICATOR_DISPLAY_NAME", authenticatorDetails.getJSONObject(Long.toString(authId)).optString("AUTHENTICATOR_DISPLAY_NAME"));
               if (authId == MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) {
                  authDetail.put(
                     "AUTHENTICATOR_DISPLAY_NAME",
                     TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0])
                        .optString("AUTHENTICATOR_NAME", null)
                  );
               } else {
                  authDetail.put(
                     "AUTHENTICATOR_DISPLAY_NAME", authenticatorDetails.getJSONObject(Long.toString(authId)).optString("AUTHENTICATOR_DISPLAY_NAME")
                  );
               }

               authDetail.put("AUTHENTICATOR_ID", authId);
               authDetail.put("IS_TFA_MANDATORY", tfaMandatoryAuthDetails.contains(authId));
               authDetail.put("IS_SSO_APPS_MFA_MANDATORY", ssoMfaMandatoryAuthDetails.contains(authId));
               authDetail.put("IS_WIN_TFA_MANDATORY", winTFAMandatoryAuthDetails.contains(authId));
               authDetail.put("IS_OWA_MFA_MANDATORY", owaMFAMandatoryAuthDetails.contains(authId));
               authDetail.put("IS_OFFLINE_MFA_MANDATORY", offlineMFAMandatoryAuthDetails.contains(authId));
               authDetails.put(authDetail);
            }
         }

         if (tfaEnabledAuthDetails.size() > 0 && !isAnyTFAEnabled) {
            for (int i = 0; i < authDetails.length(); i++) {
               JSONObject authDetailx = authDetails.getJSONObject(i);
               if (authDetailx.optBoolean("IS_TFA_ENABLED") && enrollmentToken.getEnrolledAuths().contains(authDetailx.optLong("AUTHENTICATOR_ID"))) {
                  authDetailx.put("DISABLE_MODE_FOR_TFA", false);
                  break;
               }
            }
         }

         if (ssoMfaEnabledAuthDetails.size() > 0 && !isAnySSOMFAEnabled) {
            for (int ix = 0; ix < authDetails.length(); ix++) {
               JSONObject authDetailx = authDetails.getJSONObject(ix);
               if (authDetailx.optBoolean("IS_SSO_APPS_MFA_ENABLED") && enrollmentToken.getEnrolledAuths().contains(authDetailx.optLong("AUTHENTICATOR_ID"))) {
                  authDetailx.put("DISABLE_MODE_FOR_SSO_APPS_MFA", false);
                  break;
               }
            }
         }

         if (winTFAEnabledAuthDetails.size() > 0 && !isAnyWinTFAEnabled) {
            for (int ixx = 0; ixx < authDetails.length(); ixx++) {
               JSONObject authDetailx = authDetails.getJSONObject(ixx);
               if (authDetailx.optBoolean("IS_WIN_TFA_ENABLED") && enrollmentToken.getEnrolledAuths().contains(authDetailx.optLong("AUTHENTICATOR_ID"))) {
                  authDetailx.put("DISABLE_MODE_FOR_WIN_TFA", false);
                  break;
               }
            }
         }

         if (owaMFADetails.size() > 0 && !isAnyOwaMFAEnabled) {
            for (int ixxx = 0; ixxx < authDetails.length(); ixxx++) {
               JSONObject authDetailx = authDetails.getJSONObject(ixxx);
               if (authDetailx.optBoolean("IS_OWA_MFA_ENABLED") && enrollmentToken.getEnrolledAuths().contains(authDetailx.optLong("AUTHENTICATOR_ID"))) {
                  authDetailx.put("DISABLE_MODE_FOR_OWA_MFA", false);
                  break;
               }
            }
         }

         if (offlineMFADetails.size() > 0 && !isAnyOfflineMFAEnabled) {
            for (int ixxxx = 0; ixxxx < authDetails.length(); ixxxx++) {
               JSONObject authDetailx = authDetails.getJSONObject(ixxxx);
               if (authDetailx.optBoolean("IS_OFFLINE_MFA_ENABLED") && enrollmentToken.getEnrolledAuths().contains(authDetailx.optLong("AUTHENTICATOR_ID"))) {
                  authDetailx.put("DISABLE_MODE_FOR_OFFLINE_MFA", false);
                  break;
               }
            }
         }

         JSONObject advancedAuthDetails = new JSONObject();
         advancedAuthDetails.put("AUTH_DETAILS", authDetails);
         advancedAuthDetails.put("IS_TFA_ENABLED", tfaEnabledAuthDetails.size() > 0);
         if (PolicyHandler.isEnrollAllowed(enrollmentToken.getPolicyId())) {
            advancedAuthDetails.put("IS_RP_MFA_ENABLED", rpMfaDetails.size() > 0);
            advancedAuthDetails.put("IS_UA_MFA_ENABLED", uaMfaDetails.size() > 0);
         } else {
            advancedAuthDetails.put("IS_RP_MFA_ENABLED", false);
            advancedAuthDetails.put("IS_UA_MFA_ENABLED", false);
         }

         LicenseManager licenseMgr = LicenseManager.getInstance();
         Boolean isMFAModLicensed = licenseMgr.isModuleLicensed("ENDPOINT_MFA");
         Boolean isSSOAppsModuleLicensed = LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_SSO_MFA);
         if (isMFAModLicensed) {
            advancedAuthDetails.put("IS_WIN_TFA_ENABLED", winTFAEnabledAuthDetails.size() > 0);
            advancedAuthDetails.put("IS_VPN_MFA_ENABLED", vpnMFADetails.size() > 0 && LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_VPN_MFA));
            advancedAuthDetails.put(
               "IS_OWA_MFA_ENABLED", owaMFAEnabledAuthDetails.size() > 0 && LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_OWA_MFA)
            );
            advancedAuthDetails.put(
               "IS_OFFLINE_MFA_ENABLED",
               offlineMFAEnabledAuthDetails.size() > 0 && LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.ENDPOINT_MACHINE_OFFLINE_MFA)
            );
         } else {
            advancedAuthDetails.put("IS_WIN_TFA_ENABLED", false);
            advancedAuthDetails.put("IS_VPN_MFA_ENABLED", false);
            advancedAuthDetails.put("IS_OWA_MFA_ENABLED", false);
            advancedAuthDetails.put("IS_OFFLINE_MFA_ENABLED", false);
         }

         if (isSSOAppsModuleLicensed) {
            advancedAuthDetails.put("IS_SSO_APPS_MFA_ENABLED", ssoMfaEnabledAuthDetails.size() > 0);
         } else {
            advancedAuthDetails.put("IS_SSO_APPS_MFA_ENABLED", false);
         }

         JSONArray columns = new JSONArray();
         columns.put("RP_MFA_NO_OF_FACTORS")
            .put("UA_MFA_NO_OF_FACTORS")
            .put("PRODUCT_MFA_NO_OF_FACTORS")
            .put("SYSTEM_MFA_NO_OF_FACTORS")
            .put("VPN_MFA_NO_OF_FACTORS")
            .put("SSO_APPS_MFA_NO_OF_FACTORS")
            .put("OWA_MFA_NO_OF_FACTORS");
         JSONObject values = MFAUtil.getRequiredPCValues(enrollmentToken.getPolicyId(), columns, "SSPSecurity");
         advancedAuthDetails.put("RP_MFA_NO_OF_FACTORS", values.optInt("RP_MFA_NO_OF_FACTORS", 1));
         advancedAuthDetails.put("UA_MFA_NO_OF_FACTORS", values.optInt("UA_MFA_NO_OF_FACTORS", 1));
         advancedAuthDetails.put("PRODUCT_MFA_NO_OF_FACTORS", values.optInt("PRODUCT_MFA_NO_OF_FACTORS", 1));
         advancedAuthDetails.put("SYSTEM_MFA_NO_OF_FACTORS", values.optInt("SYSTEM_MFA_NO_OF_FACTORS", 1));
         advancedAuthDetails.put("VPN_MFA_NO_OF_FACTORS", values.optInt("VPN_MFA_NO_OF_FACTORS", 1));
         advancedAuthDetails.put("OWA_MFA_NO_OF_FACTORS", values.optInt("OWA_MFA_NO_OF_FACTORS", 1));
         advancedAuthDetails.put("SSO_APPS_MFA_NO_OF_FACTORS", values.optInt("SSO_APPS_MFA_NO_OF_FACTORS", 1));
         int offlineNoOfFactors = Integer.parseInt(MFAUtil.getRequiredPCValue(enrollmentToken.getPolicyId(), "NO_OF_FACTORS", "SSPOfflineMFASettings"));
         advancedAuthDetails.put("OFFLINE_MFA_NO_OF_FACTORS", offlineNoOfFactors);
         responseObject.put("ADVANCED_DETAILS", advancedAuthDetails);
      } catch (Exception var53) {
         LOGGER.log(Level.SEVERE, "SelfEnrollmentServlet :: getEnabledAuths : Exception - ", (Throwable)var53);
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void setDisabledAuths(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession(false);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         CommonUtil.parseRequest(request, requestObject);
         JSONArray columns = new JSONArray();
         columns.put("PRODUCT_MFA_NO_OF_FACTORS").put("SYSTEM_MFA_NO_OF_FACTORS").put("SSO_APPS_MFA_NO_OF_FACTORS").put("OWA_MFA_NO_OF_FACTORS");
         JSONObject values = MFAUtil.getRequiredPCValues(enrollmentToken.getPolicyId(), columns, "SSPSecurity");
         JSONObject disabledAuthDetails = new JSONObject(StringUtil.decodeURIComponent(requestObject.optString("DISABLED_AUTH_DETAILS")));
         JSONArray disabledTFAAuths = disabledAuthDetails.optJSONArray("DISABLED_TFA_AUTHS");
         if (disabledTFAAuths != null
            && MFAConfigurationHandler.isNoOfAuthFactorNotSatisfied(
               enrollmentToken, values.optInt("PRODUCT_MFA_NO_OF_FACTORS"), MFAAccessModule.PRODUCT_LOGIN_MODULE_ID, disabledTFAAuths
            )) {
            throw new Exception(
               MessageFormat.format(rb.getString("adssp.domain_user.enrollment.min_auth.warn_alert"), values.optInt("PRODUCT_MFA_NO_OF_FACTORS"))
                  + " for "
                  + rb.getString("adssp.selfservice.enrollment.manage.heading.adssp_login")
                  + " Module"
            );
         }

         JSONArray disabledSSOMFAAuths = disabledAuthDetails.optJSONArray("DISABLED_SSO_APPS_MFA_AUTHS");
         if (disabledSSOMFAAuths != null
            && MFAConfigurationHandler.isNoOfAuthFactorNotSatisfied(
               enrollmentToken, values.optInt("SSO_APPS_MFA_NO_OF_FACTORS"), MFAAccessModule.SSO_LOGIN_MODULE_ID, disabledSSOMFAAuths
            )) {
            throw new Exception(
               MessageFormat.format(rb.getString("adssp.domain_user.enrollment.min_auth.warn_alert"), values.optInt("SSO_APPS_MFA_NO_OF_FACTORS"))
                  + " for "
                  + rb.getString("adssp.selfservice.enrollment.manage.heading.cloud_apps")
                  + " Module"
            );
         }

         JSONArray disabledWinTFAAuths = disabledAuthDetails.optJSONArray("DISABLED_WIN_TFA_AUTHS");
         if (disabledWinTFAAuths != null
            && MFAConfigurationHandler.isNoOfAuthFactorNotSatisfied(
               enrollmentToken, values.optInt("SYSTEM_MFA_NO_OF_FACTORS"), MFAAccessModule.MACHINE_LOGIN_MODULE_ID, disabledWinTFAAuths
            )) {
            throw new Exception(
               MessageFormat.format(rb.getString("adssp.domain_user.enrollment.min_auth.warn_alert"), values.optInt("SYSTEM_MFA_NO_OF_FACTORS"))
                  + " for "
                  + rb.getString("adssp.selfservice.enrollment.manage.heading.endpoint_mfa")
                  + " Module"
            );
         }

         JSONArray disabledOwaMFAAuths = disabledAuthDetails.optJSONArray("DISABLED_OWA_MFA_AUTHS");
         if (disabledOwaMFAAuths != null
            && MFAConfigurationHandler.isNoOfAuthFactorNotSatisfied(
               enrollmentToken, values.optInt("OWA_MFA_NO_OF_FACTORS"), MFAAccessModule.OWA_LOGIN_MODULE_ID, disabledOwaMFAAuths
            )) {
            throw new Exception(
               MessageFormat.format(rb.getString("adssp.domain_user.enrollment.min_auth.warn_alert"), values.optInt("OWA_MFA_NO_OF_FACTORS"))
                  + " for "
                  + rb.getString("adssp.selfservice.enrollment.manage.heading.owa_mfa")
                  + " Module"
            );
         }

         JSONArray disabledOfflineMFAAuths = disabledAuthDetails.optJSONArray("DISABLED_OFFLINE_MFA_AUTHS");
         Long disabledTFAModes = 0L;
         Long disabledWinTFAModes = 0L;
         Long disabledOwaMFAModes = 0L;
         Long disabledSSOMFAModes = 0L;
         Long disabledOfflineMFAModes = 0L;
         if (disabledTFAAuths != null) {
            for (int i = 0; i < disabledTFAAuths.length(); i++) {
               long authId = disabledTFAAuths.optLong(i);
               if (authId > 0L && authId <= 20L) {
                  disabledTFAModes = disabledTFAModes | EnrollmentHandler.authIdVsEnrollment[(int)authId];
               }
            }
         }

         if (disabledSSOMFAAuths != null) {
            for (int ix = 0; ix < disabledSSOMFAAuths.length(); ix++) {
               long authId = disabledSSOMFAAuths.optLong(ix);
               if (authId > 0L && authId <= 20L) {
                  disabledSSOMFAModes = disabledSSOMFAModes | EnrollmentHandler.authIdVsEnrollment[(int)authId];
               }
            }
         }

         if (disabledWinTFAAuths != null) {
            for (int ixx = 0; ixx < disabledWinTFAAuths.length(); ixx++) {
               long authId = disabledWinTFAAuths.optLong(ixx);
               if (authId > 0L && authId <= 20L) {
                  disabledWinTFAModes = disabledWinTFAModes | EnrollmentHandler.authIdVsEnrollment[(int)authId];
               }
            }
         }

         if (disabledOfflineMFAAuths != null) {
            for (int ixxx = 0; ixxx < disabledOfflineMFAAuths.length(); ixxx++) {
               long authId = disabledOfflineMFAAuths.optLong(ixxx);
               if (authId > 0L && authId <= 20L) {
                  disabledOfflineMFAModes = disabledOfflineMFAModes | EnrollmentHandler.authIdVsEnrollment[(int)authId];
               }
            }
         }

         if (disabledOwaMFAAuths != null) {
            for (int ixxxx = 0; ixxxx < disabledOwaMFAAuths.length(); ixxxx++) {
               long authId = disabledOwaMFAAuths.optLong(ixxxx);
               if (authId > 0L && authId <= 20L) {
                  disabledOwaMFAModes = disabledOwaMFAModes | EnrollmentHandler.authIdVsEnrollment[(int)authId];
               }
            }
         }

         if (!EnrollmentHandler.updateDisabledModes(
            enrollmentToken.getLoginId(), disabledTFAModes, disabledWinTFAModes, disabledSSOMFAModes, disabledOwaMFAModes, disabledOfflineMFAModes
         )) {
            throw new Exception("No records matched");
         }

         responseObject.put("sSTATUS", "adssp.domain_user.enrollment.manage.success");
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "SelfEnrollmentServlet :: setDisabledAuths : Exception - ", (Throwable)var24);
         responseObject.put("eSTATUS", var24.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void disEnrollOfflineDevice(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultData = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         String agentId = request.getParameter("AGENT_ID");
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         OfflineMFAHandler.disEnrollUserEnrollment(loginId, agentId);
         String computerName = (String)DBUtil.getColumnValue(
            "AgentComputerDetails", "COMPUTER_NAME", new Criteria(new Column("AgentComputerDetails", "AGENT_ID"), agentId, 0), new SSPPersistenceBean[0]
         );
         LOGGER.log(Level.INFO, "SelfEnrollmentServlet :: disEnrollOfflineDevice : Successfully disenrolled offline access for device - " + computerName);
         resultData.put(
            "sSTATUS", MessageFormat.format(rb.getString("adssp.domain_user.enrollment.offline.manage_enrolled_devices.disenroll_success"), computerName)
         );
      } catch (Exception var11) {
         resultData.put("eSTATUS", "adssp.common.text.unexpected_error");
         LOGGER.log(Level.SEVERE, "SelfEnrollmentServlet :: disEnrollOfflineDevice : Exception - ", (Throwable)var11);
      } finally {
         com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, resultData.toString());
      }
   }

   public void getOfflineEnrolledDevices(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultData = new JSONObject();
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      Locale locale = ResourceBundleMgr.getInstance().getBundle(request).getLocale();
      resultData.put("ENROLLMENT_DETAILS", OfflineMFAHandler.getEnrolledDevices(loginId, locale));
      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, resultData.toString());
   }
}
