package com.manageengine.adssp.server.mfa;

import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.api.session.SessionFactory;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainTokenRegistry;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.BackupVerificationCodeAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.SAMLAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.VCMailAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.VCMobileAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.constants.FIDOConstants;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.mfa.backupcode.BackupVerificationCodeHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.apache.commons.lang3.StringEscapeUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class MFAController {
   private static Logger logger = Logger.getLogger(MFAController.class.getName());

   public static void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      doPrevalidationChecks(requestObject, responseObject);
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      JSONArray authTokenList = mfaProps.getJSONArray("AUTH_FACTOR_TOKEN");
      int noOfFactors = mfaProps.optInt("MFA_NO_OF_FACTORS");
      ArrayList<Long> optionAuthIds = new ArrayList<>();

      try {
         if (session.getAttribute("IS_AUDIT_INITIATED") == null && session.getAttribute("ENROLLMENT_TOKEN") != null) {
            MFAAudit.initMFAAccessAudit(requestObject);
         }

         if (!mfaProps.optBoolean("IS_BACKUP_VC_CONFIGURED") || !requestObject.has("BACKUP_VERIFICATION_CODE") && !requestObject.optBoolean("isBackupVC")) {
            if (authTokenList.length() > 0) {
               AuthFactorToken currAuthToken = (AuthFactorToken)authTokenList.get(0);
               if (currAuthToken.isMandatory) {
                  requestObject.put("CURR_AUTH_ID", currAuthToken.authenticatorId);
                  responseObject.put("AUTHENTICATOR_NAME", currAuthToken.getAuthName());
                  responseObject.put("CURR_AUTH_ID", currAuthToken.authenticatorId);
                  if (requestObject.optBoolean("REVERT_BACK")) {
                     currAuthToken.toAuthenticator().handleBack(requestObject, "MFA");
                  }

                  currAuthToken.toAuthenticator().doAuthenticate(requestObject, responseObject);
                  if (MobileUtil.isMobileForward(requestObject.optString("REQUEST_URI"), session, requestObject.optBoolean("IS_MOBILE"))) {
                     EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
                     handleMobileForwardResponse(mfaProps, enrollmentToken, currAuthToken.authenticatorId, requestObject, responseObject);
                  }
               } else {
                  optionAuthIds.add(currAuthToken.authenticatorId);
                  int tmp = 0;

                  while (++tmp < authTokenList.length()) {
                     AuthFactorToken authToken = (AuthFactorToken)authTokenList.get(tmp);
                     if (currAuthToken.priority != authToken.priority) {
                        break;
                     }

                     optionAuthIds.add(authToken.authenticatorId);
                  }

                  if (optionAuthIds.size() > 0) {
                     doChooseVerify(mfaProps, requestObject, responseObject, optionAuthIds);
                     if (mfaProps.has("CHOSEN_AUTH_ID") && optionAuthIds.contains(mfaProps.getLong("CHOSEN_AUTH_ID"))) {
                        Long verId = mfaProps.optLong("CHOSEN_AUTH_ID");

                        for (int i = 0; i < authTokenList.length(); i++) {
                           AuthFactorToken authFactorToken = (AuthFactorToken)authTokenList.get(i);
                           if (authFactorToken.authenticatorId == verId) {
                              requestObject.put("CURR_AUTH_ID", authFactorToken.authenticatorId);
                              responseObject.put("AUTHENTICATOR_NAME", authFactorToken.getAuthName());
                              responseObject.put("CURR_AUTH_ID", authFactorToken.authenticatorId);
                              if (requestObject.optBoolean("CHOOSE_ALTERNATIVE_FACTOR") || requestObject.optBoolean("REVERT_BACK")) {
                                 authFactorToken.toAuthenticator().handleBack(requestObject, "MFA");
                                 if (requestObject.optBoolean("CHOOSE_ALTERNATIVE_FACTOR")) {
                                    throw new ADSSPException("CHOOSE_VERIFY");
                                 }
                              }

                              authFactorToken.toAuthenticator(mfaProps.optBoolean("IS_USER_ENUMERATION_ACTION", false))
                                 .doAuthenticate(requestObject, responseObject);
                              if (MobileUtil.isMobileForward(requestObject.optString("REQUEST_URI"), session, requestObject.optBoolean("IS_MOBILE"))) {
                                 EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
                                 handleMobileForwardResponse(mfaProps, enrollmentToken, verId, requestObject, responseObject);
                              }
                              break;
                           }
                        }
                     } else {
                        mfaProps.remove("CHOSEN_AUTH_ID");
                     }
                  }
               }
            } else {
               setMFAClientResponse("MFA_STATUS", "SUCCESS", "SUCCESS", requestObject, false);
               MFAAudit.updateMFAAuditIdStatus(
                  (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID"), MFAAudit.getCurrentMFAAuditTableName(), 1, "adssp.common.text.success"
               );
               MFAAudit.updateMFAAccessAuditAttemptData(requestObject, (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID"));
               if (!mfaProps.optBoolean("IS_REDIRECT")) {
                  throw new RedirectException(mfaProps.optString("REDIRECT_TO", null), mfaProps.optBoolean("IS_REDIRECT"));
               }

               responseObject.put("REPLACE_LOCATION", StringUtil.getURI(mfaProps.optString("REDIRECT_TO", null)));
               responseObject.put("REDIRECT_TO_QUERY_PARAMS", StringUtil.getQueryParams(mfaProps.optString("REDIRECT_TO", null)));
               responseObject.put("IS_FORM_SUBMIT", mfaProps.optBoolean("IS_FORM_SUBMIT", false));
               responseObject.put("LOAD", "VERIFICATION_SUCCESS");
            }
         } else {
            new BackupVerificationCodeAuthenticator().doAuthenticate(requestObject, responseObject);
         }
      } catch (ADSSPException var18) {
         if (var18.getMessage().equals("VERIFICATION_SUCCESS")
            || var18.getMessage().equals("SECURE_LINK")
            || "BACKUP_CODE_VERIFICATION_SUCCESS".equals(var18.getMessage())) {
            AuthFactorToken currAuthToken = (AuthFactorToken)authTokenList.get(0);
            if (noOfFactors > 1 && !var18.getMessage().equals("SECURE_LINK")) {
               MFAAudit.updateMFAAuditIdStatus(
                  (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID"), MFAAudit.getCurrentMFAAuditTableName(), 5, "adssp.report.audit.mfa_partially_completed"
               );
            }

            mfaProps.put("MFA_NO_OF_FACTORS", --noOfFactors);
            if (mfaProps.optString("OPERATION").equalsIgnoreCase("TWOFACTOR")) {
               if ("BACKUP_CODE_VERIFICATION_SUCCESS".equals(var18.getMessage())) {
                  mfaProps.put("BACKUP_CODE", true);
               } else {
                  mfaProps.put("VERIFIED_AUTH", currAuthToken.isMandatory ? currAuthToken.authenticatorId : mfaProps.optLong("CHOSEN_AUTH_ID"));
               }
            }

            setVerifiedAuth(mfaProps, currAuthToken.isMandatory ? currAuthToken.authenticatorId : mfaProps.optLong("CHOSEN_AUTH_ID"));
            mfaProps.put(
               "AUTH_FACTOR_TOKEN",
               removeAuthToken(
                  mfaProps, currAuthToken.isMandatory ? currAuthToken.authenticatorId : mfaProps.optLong("CHOSEN_AUTH_ID", 0L), currAuthToken.priority
               )
            );
            mfaProps.remove("CHOOSE_VERIFICATION");
            mfaProps.remove("CHOSEN_AUTH_ID");
            mfaProps.remove("CURR_AUTH_ID");
            if (noOfFactors == 0
               && mfaProps.optBoolean("SHOW_TFA")
               && requestObject.optBoolean("TFA_TRUST")
               && !"BACKUP_CODE_VERIFICATION_SUCCESS".equals(var18.getMessage())) {
               mfaProps.put("TRUST", true);
            }

            if (var18.getMessage().equals("SECURE_LINK")) {
               if (!mfaProps.optBoolean("IS_USER_ENUMERATION_ACTION", false)) {
                  VCMailAuthenticator.sendSecureLink(requestObject);
                  if (noOfFactors != 0) {
                     MFAAudit.updateMFAAuditIdStatus(
                        (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID"),
                        MFAAudit.getCurrentMFAAuditTableName(),
                        5,
                        "adssp.report.audit.mfa_partially_completed"
                     );
                  }
               }

               if (!requestObject.optBoolean("IS_NATIVE_APP")) {
                  throw new RedirectException(mfaProps.optString("REDIRECT_TO", null));
               }

               if (!mfaProps.optString("OPERATION").equalsIgnoreCase("TWOFACTOR")) {
                  throw new RedirectException(mfaProps.optString("REDIRECT_TO", null));
               }
            } else {
               MFAUtil.clearRequestObject(requestObject);
               doAuthenticate(requestObject, responseObject);
            }
         } else if (var18.getMessage().equals("CHOOSE_VERIFY") && optionAuthIds.size() > 1 && optionAuthIds.size() != mfaProps.getInt("MFA_NO_OF_FACTORS")) {
            requestObject.remove("CURR_AUTH_ID");
            requestObject.remove("CHOSEN_AUTH_ID");
            mfaProps.remove("CURR_AUTH_ID");
            mfaProps.remove("CHOOSE_VERIFICATION");
            doChooseVerify(mfaProps, requestObject, responseObject, optionAuthIds);
         } else {
            String eMessage = var18.getMessage();
            if (eMessage.equals("CHOOSE_VERIFY") || "VC_OTP_ATTEMPT_THRESHOLD_REACHED".equals(eMessage)) {
               eMessage = responseObject.optString("eSTATUS");
            }

            if (responseObject.has("eSTATUS") && !eMessage.equalsIgnoreCase("VC_OTP_ATTEMPT_THRESHOLD_REACHED")) {
               MFAAudit.updateMFAAuditIdStatus(
                  (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID"), MFAAudit.getCurrentMFAAuditTableName(), 0, "adssp.report.audit.mfa_failed"
               );
            }

            setMFAClientResponse("MFA_STATUS", "FAILURE", eMessage, requestObject, false);
            if (session.getAttribute("SYSTEM_MFA_KEY") != null) {
               responseObject.put("LOAD", "N/A");
               responseObject.put("REPLACE_LOCATION", mfaProps.optString("ERROR_API", null));
            } else if (requestObject.optBoolean("IS_NATIVE_APP")) {
               responseObject.put("LOAD", "N/A");
            } else {
               if (!mfaProps.optBoolean("IS_REDIRECT")) {
                  throw new RedirectException(mfaProps.optString("ERROR_API", null), mfaProps.optBoolean("IS_REDIRECT"));
               }

               responseObject.put("REPLACE_LOCATION", mfaProps.optString("ERROR_API", null));
               responseObject.put("LOAD", "VERIFICATION_SUCCESS");
            }
         }
      } finally {
         if (MFAUtil.hasSystemMFASession(session)) {
            responseObject.put("IS_SYSTEM_MFA", true);
            responseObject.put("SYSTEM_MFA_DEFAULT_EXPIRE_TIME", session.getMaxInactiveInterval());
            responseObject.put("SYSTEM_MFA_TYPE", MFAUtil.getSystemMFATypeFromSession(session));
         } else if (mfaProps.optBoolean("IS_SECURE_LINK_MODE_ENABLED")) {
            responseObject.put("IS_RADIUS_MFA", true);
            responseObject.put("SYSTEM_MFA_DEFAULT_EXPIRE_TIME", session.getMaxInactiveInterval());
            if (SessionFactory.getSession((String)session.getAttribute("mfa_transaction_id")) == null) {
               if (MobileUtil.isMobileSite(session)) {
                  throw new RedirectException("../AccountSession.cc", true);
               }

               responseObject.put("REPLACE_LOCATION", "../AccountSession.cc");
            }
         } else if (session.getAttribute("FIDO_SECURE_QR_STATE") != null
            && ((String)session.getAttribute("FIDO_SECURE_QR_STATE")).equalsIgnoreCase(FIDOConstants.SecureQRState.LINK_ACCESSED.getStringValue())) {
            responseObject.put("IS_FIDO_SECURE_QR", true);
            if (SessionFactory.getSession((String)session.getAttribute("mfa_transaction_id")) == null) {
               if (MobileUtil.isMobileSite(session)) {
                  throw new RedirectException("../AccountSession.cc", true);
               }

               responseObject.put("REPLACE_LOCATION", "../AccountSession.cc");
            }
         }

         if (responseObject.has("eSTATUS") && session.getAttribute("MFA_ACCESS_AUDIT_ID") != null) {
            MFAAudit.updateMFAAuditIdStatus(
               (Long)session.getAttribute("MFA_ACCESS_AUDIT_ID"), MFAAudit.getCurrentMFAAuditTableName(), 0, "adssp.report.audit.mfa_failed"
            );
         }

         String domainName = mfaProps.optString("DOMAIN_NAME");
         if (mfaProps.optBoolean("SHOW_DOMAIN_INFO")) {
            String domainDisplayName = mfaProps.optString("DOMAIN_DISPLAY_NAME", null);
            responseObject.put(
               "DOMAIN_DISPLAY_NAME",
               domainDisplayName != null ? domainDisplayName : (mfaProps.optBoolean("IS_USER_ENUMERATION_ACTION", false) ? domainName.toUpperCase() : "")
            );
         }

         responseObject.put("ENABLE_AUDIO_CAPTCHA", mfaProps.optBoolean("ENABLE_AUDIO_CAPTCHA"));
         responseObject.put("ALLOW_BACK_OPTION", isBackAllowedNow(responseObject, requestObject, optionAuthIds.size()));
         if (responseObject.has("AUTH_DETAILS")) {
            JSONArray disabledAuthList = mfaProps.has("DISABLED_AUTH_LIST") ? (JSONArray)mfaProps.get("DISABLED_AUTH_LIST") : new JSONArray();
            MFAConfigurationHandler.setDisabledAuthStatus(responseObject.getJSONArray("AUTH_DETAILS"), disabledAuthList);
         }

         if (mfaProps.optBoolean("IS_BACKUP_VC_CONFIGURED")) {
            responseObject.put("IS_BACKUP_VC_CONFIGURED", true);
            responseObject.put("CAPTCHA_BC", mfaProps.optBoolean("CAPTCHA_BC"));
         }

         if (mfaProps != null) {
            if (mfaProps.optString("OPERATION") != null) {
               responseObject.put("OPERATION", mfaProps.optString("OPERATION").toLowerCase());
            }

            if (mfaProps.has("SESSION_EXPIRY_TIME")) {
               responseObject.put("SESSION_EXPIRY_TIME", mfaProps.optString("SESSION_EXPIRY_TIME"));
               int expiryTime = mfaProps.optInt("SESSION_EXPIRY_TIME", 5);
               session.setMaxInactiveInterval(MFAUtil.getBufferedSessionExpiryTime(expiryTime * 60));
            }

            if (mfaProps.optBoolean("IS_FROM_TFA")) {
               responseObject.put("IS_TFA", true);
               if (mfaProps.optBoolean("SHOW_TFA")) {
                  if (session.getAttribute("TFA_TRUST_CHECKED") != null) {
                     boolean tfaCheck = requestObject.has("TFA_TRUST") ? requestObject.optBoolean("TFA_TRUST") : mfaProps.optBoolean("TFA_TRUST_CHECKED");
                     mfaProps.put("TFA_TRUST_CHECKED", tfaCheck);
                  } else {
                     session.setAttribute("TFA_TRUST_CHECKED", mfaProps.optBoolean("TFA_TRUST_CHECKED"));
                  }

                  responseObject.put("SHOW_TFA", true);
                  responseObject.put("TFA_COOKIE_VALIDITY", mfaProps.optString("TFA_COOKIE_VALIDITY"));
                  responseObject.put("TFA_TRUST", mfaProps.optBoolean("TFA_TRUST_CHECKED"));
                  responseObject.put("TRUST_TYPE", mfaProps.optString("TRUST_TYPE"));
                  responseObject.put("TRUST_VALIDITY_TYPE", mfaProps.optString("TRUST_VALIDITY_TYPE"));
                  responseObject.put("TRUST_PERIOD_TYPE", mfaProps.optString("TRUST_PERIOD_TYPE"));
               }
            }

            responseObject.put("WELCOME_NAME", mfaProps.optString("WELCOME_NAME"));
         }
      }

      doPostValidationChecks(requestObject, responseObject);
   }

   public static Boolean isBackAllowedNow(JSONObject responseObject, JSONObject requestObject, Integer optionAuthCount) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Boolean allowBackOption = false;
      JSONArray authTokenList = mfaProps.getJSONArray("AUTH_FACTOR_TOKEN");

      for (int i = 0; i < authTokenList.length(); i++) {
         AuthFactorToken authFactorToken = (AuthFactorToken)authTokenList.get(i);
         Long authId = authFactorToken.isMandatory ? ((AuthFactorToken)authTokenList.get(0)).authenticatorId : mfaProps.optLong("CHOSEN_AUTH_ID");
         if (authFactorToken.authenticatorId == authId) {
            allowBackOption = authFactorToken.toAuthenticator()
               .isBackAllowedNow(requestObject, responseObject, optionAuthCount, mfaProps.optInt("MFA_NO_OF_FACTORS"), "MFA");
            break;
         }
      }

      return allowBackOption;
   }

   public static void doChooseVerify(JSONObject mfaProps, JSONObject requestObject, JSONObject responseObject, ArrayList optionAuthIds) throws Exception {
      Long captchaBitValueForCH = MFAUtil.getDefaultCaptchaBitValues().getLong("CHOOSE_VERIFICATION_PAGE");
      if (!mfaProps.optBoolean("CHOOSE_VERIFICATION")) {
         if (optionAuthIds.size() == mfaProps.getInt("MFA_NO_OF_FACTORS")) {
            mfaProps.put("CHOSEN_AUTH_ID", optionAuthIds.get(0));
         } else {
            if (requestObject.has("CHOSEN_AUTH_ID") && optionAuthIds.contains(requestObject.getLong("CHOSEN_AUTH_ID"))) {
               if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForCH) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
                  mfaProps.put("CHOSEN_AUTH_ID", requestObject.getLong("CHOSEN_AUTH_ID"));
                  mfaProps.put("CHOOSE_VERIFICATION", true);
                  return;
               }

               mfaProps.remove("CHOSEN_AUTH_ID");
               responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForCH) == 0L);
            } else {
               mfaProps.remove("CHOSEN_AUTH_ID");
               responseObject.remove("AUTHENTICATOR_NAME");
               responseObject.put("LOAD", "authenticators/choose-authenticator");
               responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForCH) == 0L);
            }

            JSONArray authParams = new JSONArray();
            HttpSession session = (HttpSession)requestObject.opt("SESSION");
            EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");

            for (long verId : optionAuthIds) {
               JSONObject authDetail = new JSONObject();
               if (verId == MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID) {
                  if (requestObject.getBoolean("IS_NATIVE_APP")) {
                     authDetail.put(
                        "AUTH_DISPLAY_NAME",
                        TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
                           .optString("AUTHENTICATOR_NAME", null)
                     );
                  } else {
                     authDetail.put(
                        "AUTH_DISPLAY_NAME",
                        StringEscapeUtils.escapeHtml4(
                           TOTPUtil.getConfigurationDetails(enrollmentToken.getPolicyId(), MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)
                              .optString("AUTHENTICATOR_NAME", null)
                        )
                     );
                  }
               } else {
                  authDetail.put(
                     "AUTH_DISPLAY_NAME",
                     MFAConfigurationHandler.getAuthenticatorDetails().getJSONObject(Long.toString(verId)).optString("AUTHENTICATOR_DISPLAY_NAME", null)
                  );
               }

               authDetail.put("AUTH_ID", verId);
               if (MobileUtil.isMobileForward(requestObject.optString("REQUEST_URI"), session, requestObject.optBoolean("IS_MOBILE"))) {
                  handleMobileForwardResponse(mfaProps, enrollmentToken, verId, requestObject, authDetail);
               }

               authParams.put(authDetail);
            }

            responseObject.put("AUTH_DETAILS", authParams);
         }
      }
   }

   public static JSONArray removeAuthToken(JSONObject mfaProps, Long verificationId, int priority) throws Exception {
      JSONArray authTokenList = mfaProps.optJSONArray("AUTH_FACTOR_TOKEN");
      JSONArray newTokenList = new JSONArray();
      if (authTokenList != null && authTokenList.length() > 0) {
         for (int i = 0; i < authTokenList.length(); i++) {
            AuthFactorToken authFactorToken = (AuthFactorToken)authTokenList.get(i);
            if (authFactorToken.priority != priority && authFactorToken.authenticatorId != verificationId) {
               newTokenList.put(authFactorToken);
            }
         }
      }

      return newTokenList;
   }

   public static void doPrevalidationChecks(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      if (mfaProps != null && mfaProps.length() != 0 && mfaProps.has("AUTH_FACTOR_TOKEN")) {
         boolean isVPNMfa = session.getAttribute("mfa_transaction_id") != null && !StringUtil.isEmpty((String)session.getAttribute("mfa_transaction_id"));
         boolean isEmailSecureLink = mfaProps.optBoolean("IS_EMAIL_SECURE_LINK");
         if (requestObject.has("CLIENT_AUTH_CERT") && (isVPNMfa && mfaProps.optBoolean("IS_SECURE_LINK_MODE_ENABLED") || isEmailSecureLink)) {
            mfaProps.put("CLIENT_AUTH_CERT", requestObject.get("CLIENT_AUTH_CERT"));
         }
      } else {
         mfaProps = new JSONObject();
         JSONObject clientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
         if (clientProps == null || clientProps.length() == 0) {
            throw new ADSSPException("INVALID_MFA_PROPS");
         }

         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         mfaProps.put("POLICY_ID", enrollmentToken.getPolicyId());
         mfaProps.put("LOGIN_ID", enrollmentToken.getLoginId());
         mfaProps.put("DOMAIN_USER_NAME", enrollmentToken.getLoginName());
         mfaProps.put("DOMAIN_NAME", enrollmentToken.getDomainName());
         mfaProps.put("ERROR_API", clientProps.optString("ERROR_API"));
         mfaProps.put("REDIRECT_TO", clientProps.optString("REDIRECT_TO"));
         mfaProps.put("IS_FORM_SUBMIT", clientProps.optBoolean("IS_FORM_SUBMIT", false));
         mfaProps.put("OPERATION", clientProps.optString("OPERATION"));
         mfaProps.put("IS_GINA", clientProps.optString("IS_GINA"));
         mfaProps.put("SESSION_EXPIRY_TIME", clientProps.optString("SESSION_EXPIRY_TIME"));
         mfaProps.put("OBJECT_GUID", enrollmentToken.getObjectGUID());
         mfaProps.put("HIDE_CAPTCHA", clientProps.optLong("HIDE_CAPTCHA", 0L));
         mfaProps.put("SEND_AUTO_GEN_PWD", clientProps.opt("SEND_AUTO_GEN_PWD"));
         mfaProps.put("MANDATORY_AUTHS", clientProps.get("MANDATORY_AUTHS"));
         mfaProps.put("OPTIONAL_AUTHS", clientProps.get("OPTIONAL_AUTHS"));
         mfaProps.put("MFA_NO_OF_FACTORS", clientProps.get("MFA_NO_OF_FACTORS"));
         mfaProps.put("ENABLE_AUDIO_CAPTCHA", clientProps.opt("ENABLE_AUDIO_CAPTCHA"));
         mfaProps.put("IS_REDIRECT", clientProps.optBoolean("IS_REDIRECT"));
         mfaProps.put("IS_FROM_TFA", clientProps.optBoolean("IS_FROM_TFA"));
         if (!requestObject.optBoolean("IS_NATIVE_APP", false)
            || requestObject.optBoolean("IS_NATIVE_APP", false)
               && com.adventnet.sym.adsm.common.server.mobile.MobileUtil.isThisFeatureSupported(requestObject, 163L, 158L)) {
            mfaProps.put("SKIP_CHOOSE_RECIPIENT", clientProps.optBoolean("SKIP_CHOOSE_RECIPIENT"));
         }

         mfaProps.put("ACCESS_MODE", MFAUtil.getAccessMode(requestObject));
         if (requestObject.has("CLIENT_AUTH_CERT")) {
            mfaProps.put("CLIENT_AUTH_CERT", requestObject.opt("CLIENT_AUTH_CERT"));
         }

         if (clientProps.optBoolean("SHOW_TFA")) {
            mfaProps.put("SHOW_TFA", true);
            mfaProps.put("TFA_TRUST_CHECKED", clientProps.optBoolean("TFA_TRUST_CHECKED"));
            mfaProps.put("TFA_COOKIE_VALIDITY", clientProps.optString("TFA_COOKIE_VALIDITY"));
            mfaProps.put("TRUST_TYPE", clientProps.optString("TRUST_TYPE"));
            mfaProps.put("TRUST_VALIDITY_TYPE", clientProps.optString("TRUST_VALIDITY_TYPE"));
            mfaProps.put("TRUST_PERIOD_TYPE", clientProps.optString("TRUST_PERIOD_TYPE"));
         }

         JSONObject objValues = MFAUtil.getRequiredPCValues(
            enrollmentToken.getPolicyId(), new JSONArray(new Object[]{"BACKUP_VERIFICATION_CODE_ENABLED", "SHOW_DOMAIN_INFO"}), "SSPSecurity"
         );
         boolean isBackupVCAccessible = objValues.optString("BACKUP_VERIFICATION_CODE_ENABLED").equals("1")
            && BackupVerificationCodeHandler.isBackupVerificationCodeEnrolled(enrollmentToken.getLoginId());
         mfaProps.put("IS_BACKUP_VC_CONFIGURED", isBackupVCAccessible);
         Long captchaBitValueForBackupCode = MFAUtil.getDefaultCaptchaBitValues().getLong("BACKUP_CODE_VERIFICATION_AUTHENTICATOR");
         mfaProps.put("CAPTCHA_BC", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForBackupCode) == 0L);
         constructFactorAuthToken(enrollmentToken, mfaProps, requestObject);
         JSONObject userPersonalizeSettings = PersonalizeHandler.getUserPersonalizedSettings(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId());
         if (userPersonalizeSettings != null) {
            mfaProps.put("WELCOME_NAME", userPersonalizeSettings.optString("WELCOME_NAME"));
         }

         boolean showdomain = objValues.optString("SHOW_DOMAIN_INFO").equals("1");
         mfaProps.put("SHOW_DOMAIN_INFO", showdomain);
         if (showdomain) {
            String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", enrollmentToken.getDomainName(), "DOMAIN_DISPLAY_NAME");
            mfaProps.put(
               "DOMAIN_DISPLAY_NAME",
               CommonUtil.isADSSPDomain(enrollmentToken.getDomainName())
                  ? ResourceBundleMgr.getInstance().getBundle(requestObject).getString("adssp.common.text.adssp_authentication")
                  : domainDisplayName
            );
         }

         mfaProps.put("MFA_ACCESS_MODULE_NAME", clientProps.optString("MFA_ACCESS_MODULE_NAME", "LOGIN"));
         session.setAttribute("MFA_PROPS", mfaProps);
         session.removeAttribute("MAIL_VC_OTP");
         session.removeAttribute("TFA_TRUST_CHECKED");
      }

      if (enrollBlocking(mfaProps, requestObject, responseObject)) {
         if (requestObject.optBoolean("IS_NATIVE_APP") && !MobileUtil.isThisFeatureSupported(requestObject, 172L, 166L)) {
            throw new Exception(ResourceBundleMgr.getInstance().getBundle(requestObject).getString("adssp.security.que.rp.ua.page.account.blocked_state"));
         } else {
            throw new Exception("adssp.security.que.rp.ua.page.account.blocked_state");
         }
      }
   }

   public static void doPostValidationChecks(JSONObject requestObject, JSONObject responseObject) throws Exception {
      responseObject.put("LOCALE", requestObject.optString("LOCALE"));
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      enrollBlocking(mfaProps, requestObject, responseObject);
   }

   public static Boolean enrollBlocking(JSONObject mfaProps, JSONObject requestObject, JSONObject responseObject) throws Exception {
      Boolean isBlocked = false;
      if (!mfaProps.optBoolean("SKIP_ENROLL_BLOCKING")) {
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         JSONObject userBlockedDetails = MFAUtil.getUserBlockedDetails(mfaProps.getLong("POLICY_ID"), mfaProps.getLong("LOGIN_ID"));
         if (userBlockedDetails.has("attemptsRemaining")
            && session != null
            && session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
            && (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")) {
            responseObject.put("ATTEMPTS_REMAINING", userBlockedDetails.optLong("attemptsRemaining"));
         }

         if (userBlockedDetails.optBoolean("blockStatus")) {
            isBlocked = true;
            setMFAClientResponse("MFA_STATUS", "FAILURE", "adssp.security.que.rp.ua.page.account.blocked", requestObject, false);
            if (MFAUtil.hasSystemMFASession(session)) {
               responseObject.put("LOAD", "N/A");
               responseObject.put("REPLACE_LOCATION", mfaProps.optString("ERROR_API", null));
            } else if (requestObject.optBoolean("IS_NATIVE_APP")
               && !mfaProps.optString("OPERATION").equalsIgnoreCase("RESET")
               && !mfaProps.optString("OPERATION").equalsIgnoreCase("UNLOCK")) {
               String eStatus = "adssp.security.que.rp.ua.page.account.blocked";
               if (!MobileUtil.isThisFeatureSupported(requestObject, 173L, 167L)) {
                  ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                  eStatus = rb.getString(eStatus);
               }

               responseObject.put("eSTATUS", eStatus);
               responseObject.put("LOAD", "N/A");
            } else {
               if (!mfaProps.optBoolean("IS_REDIRECT") || requestObject.optBoolean("IS_MOBILE")) {
                  throw new RedirectException(mfaProps.optString("ERROR_API", null), mfaProps.optBoolean("IS_REDIRECT"));
               }

               responseObject.put("REPLACE_LOCATION", mfaProps.optString("ERROR_API", null));
               responseObject.put("LOAD", "VERIFICATION_SUCCESS");
            }
         }
      }

      return isBlocked;
   }

   public static void constructFactorAuthToken(EnrollmentToken enrollmentToken, JSONObject mfaProps, JSONObject requestObject) throws Exception {
      int noOfFactors = mfaProps.optInt("MFA_NO_OF_FACTORS", 1);
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      Boolean allowPartialEnroll = session.getAttribute("IS_TFA_SKIPPED_USER") != null && (Boolean)session.getAttribute("IS_TFA_SKIPPED_USER");
      if (!enrollmentToken.isEnrolled() && !enrollmentToken.isPartiallyEnrolled()) {
         setMFAClientResponse("MFA_STATUS", "FAILURE", "ENROLLMENT_REQUIRED", requestObject, false);
         throw new RedirectException(mfaProps.optString("ERROR_API", null));
      } else {
         if (requestObject.optBoolean("IS_MOBILE") || requestObject.optBoolean("IS_NATIVE_APP")) {
            Set<Long> enrolledAuths = enrollmentToken.getEnrolledAuths();
            List<Long> mandatoryAuth = enrollmentToken.getMandatoryEnrolledAuths();
            boolean isSCAuthEnabled = enrolledAuths.contains(MFAConfigurationHandler.SMART_CARD_VERIFICATION_ID);
            if (allowPartialEnroll) {
               enrolledAuths.addAll(enrollmentToken.getPartiallyEnrolledAuths());
            }

            List<Long> unsupportedAuths = new ArrayList<>(
               requestObject.optBoolean("IS_MOBILE")
                  ? Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MOBILE_METHODS)
                  : MFAConfigurationHandler.getUnSupportedMobileAppMethods(requestObject, enrollmentToken)
            );
            enrolledAuths.removeAll(unsupportedAuths);
            if (enrolledAuths.isEmpty() || enrolledAuths.size() < noOfFactors) {
               String auditType = "adssp.reports.audit_report.user_attempts.type_manual_login_text";
               if (requestObject.optBoolean("IS_MOBILE")) {
                  String errorMessage = mfaProps.optString("OPERATION").equalsIgnoreCase("TWOFACTOR")
                     ? (
                        isSCAuthEnabled
                           ? "adssp.reset_unlock.accounts.not_reg.smart_card_auth.mobile_site.tfa"
                           : "adssp.reset_unlock.accounts.not_reg.mobile_one_auth.mobile_site.tfa"
                     )
                     : "adssp.reset_unlock.not_reg.mobile_one_auth.mobile_site";
                  MFAAudit.addMFAAccessLog(
                     requestObject,
                     enrollmentToken,
                     mfaProps.optString("OPERATION").equalsIgnoreCase("TWOFACTOR") ? "LOGIN" : mfaProps.optString("OPERATION"),
                     3,
                     errorMessage
                  );
                  AuditAPI.getInstance()
                     .addUserAttemptsAuditLog(
                        requestObject.optString("IP_ADDRESS", null),
                        SelfServiceUtil.getSSPAccessMode(requestObject),
                        enrollmentToken.getLoginName(),
                        enrollmentToken.getDomainName(),
                        auditType,
                        errorMessage,
                        0,
                        (Long)session.getAttribute("POLICY_ID")
                     );
                  setMFAClientResponse("MFA_STATUS", "FAILURE", errorMessage, requestObject, false);
                  throw new RedirectException("/showLogin.cc?action=authenticationFailed&isFromTFA=true");
               } else {
                  if (mfaProps.optBoolean("IS_FROM_TFA")) {
                     String errorMessage = "adssp.login.common.error.partially_enrolled_unsupported_authenticator";
                     AuditAPI.getInstance()
                        .addUserAttemptsAuditLog(
                           requestObject.optString("IP_ADDRESS", null),
                           SelfServiceUtil.getSSPAccessMode(requestObject),
                           enrollmentToken.getLoginName(),
                           enrollmentToken.getDomainName(),
                           auditType,
                           errorMessage,
                           0,
                           (Long)session.getAttribute("POLICY_ID")
                        );
                     MFAAudit.addMFAAccessLog(
                        requestObject,
                        enrollmentToken,
                        mfaProps.optString("OPERATION").equalsIgnoreCase("TWOFACTOR") ? "LOGIN" : mfaProps.optString("OPERATION"),
                        3,
                        errorMessage
                     );
                  }

                  requestObject.put("eSTATUS", "adssp.login.common.error.partially_enrolled_unsupported_authenticator");
                  requestObject.put("LOAD", "N/A");
                  throw new ADSSPException("adssp.login.common.error.partially_enrolled_unsupported_authenticator");
               }
            }

            for (Long authId : unsupportedAuths) {
               if (mandatoryAuth.contains(authId)) {
                  if (requestObject.optBoolean("IS_MOBILE")) {
                     setMFAClientResponse(
                        "MFA_STATUS",
                        "FAILURE",
                        mfaProps.optString("OPERATION").equalsIgnoreCase("TWOFACTOR")
                           ? (
                              isSCAuthEnabled
                                 ? "adssp.reset_unlock.accounts.not_reg.smart_card_auth.mobile_site.tfa"
                                 : "adssp.reset_unlock.accounts.not_reg.mobile_one_auth.mobile_site.tfa"
                           )
                           : "adssp.reset_unlock.not_reg.mobile_one_auth.mobile_site",
                        requestObject,
                        false
                     );
                     throw new RedirectException("/showLogin.cc?action=authenticationFailed&isFromTFA=true");
                  }

                  if (mfaProps.optBoolean("IS_FROM_TFA")) {
                     String auditType = "adssp.reports.audit_report.user_attempts.type_manual_login_text";
                     AuditAPI.getInstance()
                        .addUserAttemptsAuditLog(
                           requestObject.optString("IP_ADDRESS", null),
                           SelfServiceUtil.getSSPAccessMode(requestObject),
                           enrollmentToken.getLoginName(),
                           enrollmentToken.getDomainName(),
                           auditType,
                           "adssp.login.common.error.partially_enrolled_unsupported_authenticator",
                           0,
                           (Long)session.getAttribute("POLICY_ID")
                        );
                  }

                  requestObject.put("eSTATUS", "adssp.login.common.error.partially_enrolled_unsupported_authenticator");
                  requestObject.put("LOAD", "N/A");
                  throw new ADSSPException("adssp.login.common.error.partially_enrolled_unsupported_authenticator");
               }
            }
         }

         if (requestObject.optBoolean("IS_NATIVE_APP")) {
            SelfServiceUtil.checkMobileAppUnsupportedAuths(enrollmentToken, requestObject, mfaProps, noOfFactors);
         }

         JSONArray mandatoryAuths = mfaProps.optJSONArray("MANDATORY_AUTHS");
         JSONArray optionalAuths = mfaProps.optJSONArray("OPTIONAL_AUTHS");
         JSONArray authFactorTokenList = new JSONArray();
         if (!enrollmentToken.isEnrolled() && enrollmentToken.getOptionalEnrolledAuths().size() == 0 && enrollmentToken.getMandatoryEnrolledAuths().size() == 0
            )
          {
            optionalAuths = new JSONArray(enrollmentToken.getPartiallyEnrolledAuths());
         }

         int priority = 1;

         for (int i = 0; i < mandatoryAuths.length(); i++) {
            Long verId = mandatoryAuths.getLong(i);
            if (noOfFactors <= 0) {
               break;
            }

            authFactorTokenList.put(new AuthFactorToken(verId, true, false, priority++));
            noOfFactors--;
         }

         if (noOfFactors > optionalAuths.length()) {
            noOfFactors = optionalAuths.length();
         }

         if (noOfFactors > 0) {
            for (int i = noOfFactors; i > 0; priority++) {
               for (int j = 0; j < optionalAuths.length(); j++) {
                  authFactorTokenList.put(new AuthFactorToken(optionalAuths.getLong(j), false, true, priority));
               }

               i--;
            }
         }

         if (authFactorTokenList.length() == 0) {
            setMFAClientResponse("MFA_STATUS", "FAILURE", "ERROR_CONSTRUCTING_AUTH_TOKEN", requestObject, false);
            throw new RedirectException(mfaProps.optString("ERROR_API", null));
         } else {
            mfaProps.put("AUTH_FACTOR_TOKEN", authFactorTokenList);
         }
      }
   }

   public static void setMFAClientResponse(String key, String status, String message, JSONObject requestObject, boolean isSecureLink) throws Exception {
      JSONObject json = new JSONObject();
      json.put("STATUS", status);
      json.put("STATUS_MESSAGE", message);
      json.put("SECURE_LINK", isSecureLink);
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      JSONObject clientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
      if (mfaProps != null) {
         if (mfaProps.optString("OPERATION").equalsIgnoreCase("TWOFACTOR")) {
            if (mfaProps.has("BACKUP_CODE")) {
               clientProps.put("AUDIT_TYPE", "adssp.reports.audit_report.user_attempts.type_backup_code_login_text");
            } else if (mfaProps.has("VERIFIED_AUTH")) {
               JSONObject authObject = MFAConfigurationHandler.getAuthenticatorDetails().optJSONObject(Long.toString(mfaProps.optLong("VERIFIED_AUTH")));
               if (authObject != null) {
                  clientProps.put("AUDIT_TYPE", authObject.optString("TFA_AUDIT_TYPE"));
               }
            }
         }

         if (mfaProps.has("TRUST") && status.equalsIgnoreCase("SUCCESS")) {
            clientProps.put("TRUST", true);
         }

         clientProps.put("VERIFIED_MAIL", mfaProps.opt("VERIFIED_MAIL"));
         clientProps.put("VERIFIED_MOBILE", mfaProps.opt("VERIFIED_MOBILE"));
      }

      clientProps.put(key, json);
   }

   private static void setVerifiedAuth(JSONObject mfaProps, Long verificationId) throws Exception {
      if (mfaProps.has("VERIFIED_AUTHENTICATORS")) {
         mfaProps.getJSONArray("VERIFIED_AUTHENTICATORS").put(String.valueOf(verificationId));
      } else {
         JSONArray verifiedAuth = new JSONArray();
         verifiedAuth.put(String.valueOf(verificationId));
         mfaProps.put("VERIFIED_AUTHENTICATORS", verifiedAuth);
      }
   }

   public static void constructMFAPropsForInvalidUser(JSONObject requestObject) throws Exception {
      try {
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         JSONArray authFactorTokenList = new JSONArray();
         boolean isSQAConfigured = ADSSPPersUtil.isSQAConfiguredForEnumeration();
         boolean isMailMFAConfigured = ADSSPPersUtil.isMailConfiguredForEnumeration();
         if (isSQAConfigured) {
            authFactorTokenList.put(new AuthFactorToken(MFAConfigurationHandler.SQA_VERIFICATION_ID, false, true, 1));
         }

         if (isMailMFAConfigured) {
            authFactorTokenList.put(new AuthFactorToken(MFAConfigurationHandler.MAIL_VERIFICATION_ID, false, true, 1));
         }

         JSONObject mfaProps = new JSONObject();
         String operation = (String)session.getAttribute("PSS_OPERATION");
         String timeOut = ADSSPPersUtil.getSyMParameter("ENUMERATION_SESSION_EXPIRY_TIME");
         int expiryTimeOut = StringUtil.isEmpty(timeOut)
            ? 5
            : (Integer.parseInt(timeOut) > 10 ? 10 : (Integer.parseInt(timeOut) <= 0 ? 5 : Integer.parseInt(timeOut)));
         String userName = requestObject.optString("DOMAIN_USER_NAME");
         String domainName = requestObject.optString("SELECTED_DOMAIN");
         if (userName.length() > 1 && (userName.contains("\\") || userName.contains("@"))) {
            String upnName = userName;
            int backSlashindex = userName.indexOf("\\");
            int atIndex = userName.indexOf("@");
            if (backSlashindex != -1) {
               domainName = userName.substring(0, backSlashindex);
               userName = userName.substring(backSlashindex + 1);
            } else if (atIndex != -1) {
               userName = userName.substring(0, atIndex);
               domainName = upnName.substring(atIndex + 1);
            }

            if (userName.length() == 0) {
               userName = upnName;
               domainName = "";
            }
         }

         if (!requestObject.optString("SELECTED_DOMAIN", "").equals("")) {
            domainName = requestObject.optString("SELECTED_DOMAIN");
         }

         domainName = DomainTokenRegistry.getDomainNameForToken(domainName);
         mfaProps.put("AUTH_FACTOR_TOKEN", authFactorTokenList);
         mfaProps.put("MFA_NO_OF_FACTORS", 1);
         mfaProps.put("WELCOME_NAME", userName);
         mfaProps.put("DOMAIN_USER_NAME", userName);
         mfaProps.put("OPERATION", operation);
         mfaProps.put("SESSION_EXPIRY_TIME", expiryTimeOut);
         mfaProps.put("SKIP_ENROLL_BLOCKING", true);
         mfaProps.put("USER_ATTEMPT_COUNT", 1);
         mfaProps.put("IS_USER_ENUMERATION_ACTION", true);
         mfaProps.put("ENABLE_AUDIO_CAPTCHA", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("audioCaptcha")));
         if (!"twoFactor".equalsIgnoreCase(operation)) {
            mfaProps.put("ERROR_API", "/ServletAPI/accounts/selfservice");
            mfaProps.put("REDIRECT_TO", "/ServletAPI/accounts/selfservice");
         } else {
            String errorApi = "/showLogin.cc?action=authenticationFailed&isFromTFA=true";
            if (session.getAttribute("showDomainUserLogin") == "false" && !requestObject.optBoolean("isMobile")) {
               errorApi = "/authorization.do?action=authenticationFailed&isFromTFA=true";
               mfaProps.put("IS_REDIRECT", true);
            } else if (requestObject.optBoolean("isMobile")) {
               errorApi = "/m/mAuthorization.do?action=authenticationFailed&isFromTFA=true";
            }

            mfaProps.put("ERROR_API", errorApi);
            mfaProps.put("REDIRECT_TO", errorApi);
            mfaProps.put("IS_FROM_TFA", true);
         }

         if (!StringUtil.isEmpty(domainName)) {
            mfaProps.put("SHOW_DOMAIN_INFO", true);
            mfaProps.put("DOMAIN_NAME", domainName);
            String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
            mfaProps.put(
               "DOMAIN_DISPLAY_NAME",
               CommonUtil.isADSSPDomain(domainName)
                  ? ResourceBundleMgr.getInstance().getBundle(requestObject).getString("adssp.common.text.adssp_authentication")
                  : domainDisplayName
            );
         }

         mfaProps.put("SKIP_CHOOSE_RECIPIENT", false);
         session.setAttribute("MFA_PROPS", mfaProps);
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception Occurred during Construct MFA Props for Fake MFA : " + var14.getMessage());
      }
   }

   private static void handleMobileForwardResponse(
      JSONObject mfaProps, EnrollmentToken enrollmentToken, Long verId, JSONObject requestObject, JSONObject authDetail
   ) throws Exception {
      JSONObject detList = new JSONObject();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      boolean isSkipChooseRecipient = mfaProps.optBoolean("SKIP_CHOOSE_RECIPIENT", false);
      JSONArray disabledAuthList = mfaProps.has("DISABLED_AUTH_LIST") ? (JSONArray)mfaProps.get("DISABLED_AUTH_LIST") : new JSONArray();
      if (verId.equals(MFAConfigurationHandler.MAIL_VERIFICATION_ID)) {
         authDetail.put("ALERT_MSG", rb.getString("adssp.reset_unlock.accounts.select_mail_alert"));
         if (authDetail.has("MAIL_ADDRESSES")) {
            authDetail.put("VERIFY_ADDRESS", authDetail.optJSONArray("MAIL_ADDRESSES"));
            authDetail.remove("MAIL_ADDRESSES");
            authDetail.put("AUTH_DISPLAY_NAME", "adssp.mobile.rp_ua.identity_verification.button.vc_to_email");
            return;
         }

         if (mfaProps.optBoolean("IS_USER_ENUMERATION_ACTION")) {
            new com.manageengine.adssp.server.mfa.authenticators.userenumeration.VCMailAuthenticator().getMailAddresses(mfaProps, detList, requestObject);
            authDetail.put("VERIFY_ADDRESS", detList.getJSONArray("MAIL_ADDRESSES"));
         } else if (!mfaProps.optBoolean("IS_USER_ENUMERATION_ACTION") && !authDetail.has("MAIL_ADDRESSES") && !isSkipChooseRecipient) {
            new VCMailAuthenticator()
               .getMailAddresses(
                  enrollmentToken.getLoginId(),
                  enrollmentToken.getDomainName(),
                  enrollmentToken.getLoginName(),
                  enrollmentToken.getPolicyId(),
                  requestObject,
                  detList
               );
         }

         if (!isSkipChooseRecipient && !disabledAuthList.toList().contains(MFAConfigurationHandler.MAIL_VERIFICATION_ID)) {
            authDetail.put("VERIFY_ADDRESS", detList.getJSONArray("MAIL_ADDRESSES"));
         }
      } else if (verId.equals(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
         authDetail.put("ALERT_MSG", rb.getString("adssp.reset_unlock.accounts.select_mob_alert"));
         if (authDetail.has("MOBILE_NUMBERS")) {
            authDetail.put("VERIFY_ADDRESS", authDetail.optJSONArray("MOBILE_NUMBERS"));
            authDetail.remove("MOBILE_NUMBERS");
            authDetail.put("AUTH_DISPLAY_NAME", "adssp.mobile.rp_ua.identity_verification.button.vc_to_mobile");
            return;
         }

         if (!authDetail.has("MOBILE_NUMBERS") && !isSkipChooseRecipient) {
            new VCMobileAuthenticator()
               .getMobileNumbers(
                  enrollmentToken.getLoginId(),
                  enrollmentToken.getDomainName(),
                  enrollmentToken.getLoginName(),
                  enrollmentToken.getPolicyId(),
                  requestObject,
                  detList
               );
         }

         if (!isSkipChooseRecipient && !disabledAuthList.toList().contains(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
            authDetail.put("VERIFY_ADDRESS", detList.getJSONArray("MOBILE_NUMBERS"));
         }
      } else if (verId.equals(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID)) {
         authDetail.put("IDP_AUTH_NAME", new SAMLAuthenticator().getConfiguredIDPName(enrollmentToken.getPolicyId()));
      }
   }
}
