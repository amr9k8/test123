package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.configuration.WorkflowConfigHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.AgentSchedulerUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.mfa.authenticators.CustomTOTPAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.MicrosoftAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.YubiKeyAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.ZohoOneAuthenticator;
import com.manageengine.adssp.server.mfa.util.TOTPUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.servlet.jsp.jstl.core.Config;
import javax.servlet.jsp.jstl.fmt.LocalizationContext;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class ValidateUser implements PSSConstants {
   private static String forward = "";
   private static String configureMode = null;
   private static Logger logger = Logger.getLogger(ValidateUser.class.getName());

   public static ArrayList validate(HttpServletRequest request, DynaValidatorForm bean) {
      String isGina = "";
      String userName = "";
      String domainName = "";
      String auditType = "";
      String errorMessage = null;
      Long policyId = null;
      ArrayList forwardList = new ArrayList();
      String operation = (String)bean.get("OPERATION");

      try {
         try {
            AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
            HttpSession session = request.getSession();
            userName = request.getParameter("userName");
            if (userName != null) {
               userName = userName.trim();
            }

            domainName = request.getParameter("domainName");
            isGina = (String)bean.get("isGina");
            forward = "SecurityQA";
            configureMode = null;
            Long captcha = new Long((String)bean.get("HIDE_CAPTCHA_EUL"));
            if (captcha != 1L && !ValidationUtil.validateCaptcha(request, session)) {
               forwardList = ValidationUtil.getForwardPage(isGina, operation);
               forward = "Captcha_Failure";
               return forwardList;
            }

            if (userName != null) {
               auditType = operation.equals("reset")
                  ? "adssp.reports.audit_report.user_attempts.type_reset_password"
                  : (operation.equals("unlock") ? "adssp.reports.audit_report.user_attempts.type_unlock_account" : "");
               List<String> attributes = new ArrayList<>(
                  Arrays.asList("samAccountName", "distinguishedName", "objectGUID", "memberOf", "primaryGroupID", "objectSID", "displayName", "name")
               );
               attributes.addAll(SecondaryAttributesHandler.getAttributes(domainName, "MAIL"));
               attributes.addAll(SecondaryAttributesHandler.getAttributes(domainName, "MOBILE"));
               new Properties();
               Hashtable names = UserUtil.getUserNameAndDomainName(userName, domainName, attributes.toArray(new String[attributes.size()]));
               userName = (String)names.get("userName");
               domainName = (String)names.get("domainName");
               Properties userPro = (Properties)names.get("userProp");
               ArrayList userNameList = new ArrayList();
               ArrayList userDNList = new ArrayList();
               Boolean isMultipleAccountsMatched = false;
               if (userPro != null && userPro.size() > 0) {
                  if (userPro.containsKey("samAccountName")) {
                     userNameList = (ArrayList)userPro.get("samAccountName");
                  }

                  if (userPro.containsKey("distinguishedName")) {
                     userDNList = (ArrayList)userPro.get("distinguishedName");
                  }

                  if (userPro.containsKey("multipleAccountsMatched")) {
                     isMultipleAccountsMatched = (Boolean)userPro.get("multipleAccountsMatched");
                  }
               }

               if (isMultipleAccountsMatched) {
                  errorMessage = "adssp.reset_unlock.accounts.multiple_acc_matched";
               } else if (userDNList != null && userDNList.size() > 0 && userNameList != null && userNameList.size() > 0) {
                  userName = (String)userNameList.get(0);
                  if (userPro.containsKey("domainName")) {
                     domainName = (String)userPro.get("domainName");
                  }

                  String userDN = ((String)userDNList.get(0)).toLowerCase();
                  ArrayList userGroups = (ArrayList)userPro.get("memberOf");
                  String primaryGroup = GroupUtil.getPrimaryGroup(domainName, (String)((ArrayList)userPro.get("primaryGroupID")).get(0));
                  if (primaryGroup != null) {
                     userGroups.add(primaryGroup);
                  }

                  Hashtable hash = PolicyHandler.checkUserPermission(domainName, userDN, userGroups);
                  if ((Boolean)hash.get("status")) {
                     policyId = (Long)hash.get("policyId");
                     Hashtable polDetails = PolicyHandler.getDefaultDomainPolicy(policyId);
                     Row policyConfig = (Row)polDetails.get("policyConfig");
                     Boolean isRPAllowed = Boolean.parseBoolean((String)policyConfig.get("RESET_PASSWORD"));
                     Boolean isUAAllowed = Boolean.parseBoolean((String)policyConfig.get("UNLOCK_ACCOUNT"));
                     if (operation.equals("reset") && isRPAllowed || operation.equals("unlock") && isUAAllowed) {
                        String isRetryEnabled = AdvancedPolicyHandler.getRequiredPCValue(policyId, "ENABLE_RETRY", "SSPSecurity");
                        bean.set("IS_RETRY_ENABLED", isRetryEnabled);
                        Long loginId = 0L;
                        Boolean isWFEnabled = WorkflowConfigHandler.isWorkflowConfigured(
                           policyId, "adssp.config.admin_tools.helpdesk.action_reset_pwd_unlock_account"
                        );
                        bean.set("IS_WF_ENABLED", isWFEnabled.toString());
                        if (isWFEnabled && ADMPUserHandler.getLoginId(userName, domainName) == null) {
                           try {
                              loginId = ADMPUserHandler.addDomainUser(userName, domainName);
                           } catch (Exception var48) {
                              request.setAttribute("statusMessage", var48.getMessage());
                              return ValidationUtil.getForwardPage(isGina, operation);
                           }
                        }

                        DataObject accountDO = ADAuthHandler.getAccountDO(userName, domainName, "System");
                        if (accountDO != null && !accountDO.isEmpty()) {
                           Row row = accountDO.getRow("AaaLogin");
                           loginId = (Long)row.get("LOGIN_ID");
                        }

                        errorMessage = isUserReg(loginId, domainName, userName, policyId, bean, request);
                        if (errorMessage == null) {
                           Boolean isBlocked = false;
                           if (!loginId.equals(0L)) {
                              isBlocked = MFAUtil.isUserBlocked(policyId, loginId);
                           } else if (bean.get("LOGIN_ID") != null) {
                              loginId = (Long)bean.get("LOGIN_ID");
                           }

                           String objectGUID = UserUtil.getReqUserAttribute(userName, domainName, "OBJECT_GUID");
                           if (!PolicyHandler.isUserRestricted(objectGUID)) {
                              if (!isBlocked) {
                                 if (!SelfServiceHandler.isPSSLimitExceeded(userName, domainName, operation, policyId)) {
                                    if (forward.equals("SecurityQA")) {
                                       Locale locale = ResourceBundleMgr.getInstance().getClientLocale(loginId, request);
                                       session.setAttribute("USER_LOCALE", locale);
                                       LocalizationContext lContext = null;
                                       lContext = new LocalizationContext(ResourceBundleMgr.getInstance().getBundle(locale), locale);
                                       Config.set(request, "javax.servlet.jsp.jstl.fmt.localizationContext", lContext);
                                       fillUserIds(bean, domainName, userName);
                                       bean.set("POLICY_ID", policyId);
                                       bean.set("USERNAME", userName);
                                       bean.set("DOMAIN_NAME", domainName);
                                       bean.set("LOGIN_ID", loginId);
                                       bean.set("USER_DN", userDN);
                                       fillSecurityFeatures(domainName, userName, policyId, bean, session, request);
                                       ValidateAnswers.setQueList(request, bean);
                                       ValidateAnswers.setADSecurityQueList(request, bean);
                                    }
                                 } else {
                                    errorMessage = operation.equals("reset")
                                       ? rb.getString("adssp.common.error.reset_password_limit_exceed")
                                       : (operation.equals("unlock") ? rb.getString("adssp.common.error.unlock_account_limit_exceed") : "");
                                 }
                              } else {
                                 errorMessage = "adssp.security.que.rp.ua.page.account.blocked";
                              }
                           } else {
                              errorMessage = "adssp.common.error.permission_denied_restrict";
                           }
                        }
                     } else {
                        errorMessage = "adssp.reset_unlock.accounts.rp_ua.permission_denied_contact_admin";
                     }
                  } else {
                     errorMessage = "adssp.reset_unlock.accounts.rp_ua.permission_denied_contact_admin";
                  }
               } else if (userPro.containsKey("ERR_CODE")) {
                  String errVal = (String)userPro.get("ERR_CODE");
                  if (errVal.equals("8007052e")) {
                     errorMessage = "adssp.custom.error.text_service_acc_expired";
                  } else {
                     errorMessage = (String)userPro.get("ERR_MSG");
                  }
               } else {
                  errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled";
               }

               if (errorMessage != null) {
                  request.setAttribute("statusMessage", errorMessage);
                  forward = "failure";
               }

               return forwardList;
            }

            forward = "failure";
         } catch (Exception var49) {
            forward = "failure";
            var49.printStackTrace();
         }

         return forwardList;
      } finally {
         if (forward.equals("failure")) {
            forwardList = ValidationUtil.getForwardPage(isGina, operation);
         } else if (!forward.equals("Captcha_Failure")) {
            if (request.getAttribute("REMOVE_AUTH_TOKEN") != null && request.getAttribute("REMOVE_AUTH_TOKEN").equals("true")) {
               HttpSession sessionx = request.getSession();
               AuthTokenHandler.invalidateAuthToken(sessionx);
            }

            forwardList = setForwardList(request, bean);
            CommonUtil.getHostDetails(request, CommonUtil.getIPAddress(request));
         }

         JSONObject requestObject = new JSONObject();
         String accessMode = "-";
         com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);

         try {
            accessMode = SelfServiceUtil.getSSPAccessMode(requestObject);
         } catch (Exception var47) {
            logger.log(Level.SEVERE, "Error getting Access Mode ::", var47.getMessage());
         }

         AuditAPI.getInstance()
            .addUserAttemptsAuditLog(
               requestObject.optString("IP_ADDRESS"),
               accessMode,
               userName,
               domainName,
               auditType,
               errorMessage,
               -1,
               (Long)request.getSession().getAttribute("POLICY_ID")
            );
      }
   }

   private static String isUserReg(Long loginId, String domainName, String loginName, Long policyId, DynaValidatorForm bean, HttpServletRequest request) {
      String errorMessage = null;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Hashtable vcParams = new Hashtable();
         vcParams.put("LOGIN_ID", loginId);
         vcParams.put("DOMAIN_NAME", domainName);
         vcParams.put("LOGIN_NAME", loginName);
         vcParams.put("POLICY_ID", policyId);
         Boolean isNativeApp = MobileUtil.isNativeApp(request);
         Boolean isMFASupportedApp = MobileUtil.isMFASupportedApp(request);
         Boolean isMobileSite = MobileUtil.isMobile(request);
         new ArrayList();
         boolean isEnrolled = EnrollmentHandler.isEnrolledForMFA(loginId, request).equals("true");
         bean.set("isEnrolled", isEnrolled);
         ArrayList ids = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request, false);
         boolean SQAM = true;
         boolean VCM = true;
         boolean AuthM = true;
         boolean DuoM = true;
         boolean RsaM = true;
         boolean RadiusM = true;
         boolean PushM = true;
         boolean FPrintM = true;
         boolean QRCodeM = true;
         boolean TOTPM = true;
         boolean SAMLIDPM = true;
         boolean ADSQAM = true;
         boolean MsAuthM = true;
         boolean YkAuthM = true;
         boolean ZohoOneAuthM = true;
         boolean CustomTOTPAuthM = true;
         boolean AzureNPSMFAM = true;
         boolean isPushM = false;
         boolean isFPM = false;
         boolean isQRMandatory = false;
         boolean isTotpMandatory = false;
         boolean isDuoM = false;
         boolean isRsaM = false;
         boolean isRadiusM = false;
         boolean isSAMLIDPM = false;
         boolean isADSecM = false;
         boolean isMsAuthM = false;
         boolean isYkAuthM = false;
         boolean isZohoOneAuthM = false;
         boolean isCustomTOTPAuthM = false;
         boolean isAzureNPSMFAM = false;
         if (!ids.isEmpty()) {
            boolean flag = true;
            JSONObject mobileAppAuthStatus = MobileOneAuthHandler.getMobileAppAuthRegValues(request, loginId);

            int i;
            for (i = 0; i < ids.size(); i++) {
               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.DUO_VERIFICATION_ID)
                  && !EnrollmentHandler.isRegistered(request, loginId, (Long)ids.get(i), policyId, domainName, loginName)) {
                  flag = false;
                  break;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.PN_VERIFICATION_ID)
                  && !mobileAppAuthStatus.optString("PUSH_NOTIFICATION_AUTH", null).equals("true")) {
                  flag = false;
                  break;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID)
                  && !mobileAppAuthStatus.optString("FINGER_PRINT_AUTH", null).equals("true")) {
                  flag = false;
                  break;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID)
                  && !mobileAppAuthStatus.optString("QR_CODE_AUTH", null).equals("true")) {
                  flag = false;
                  break;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.TOTP_VERIFICATION_ID) && !mobileAppAuthStatus.optString("TOTP_AUTH", null).equals("true")) {
                  flag = false;
                  break;
               }

               if (!((Long)ids.get(i)).equals(IdentityVerifyHandler.CODE_VERIFICATION_ID)
                  && !((Long)ids.get(i)).equals(IdentityVerifyHandler.AD_SQA_VERIFICATION_ID)
                  && !EnrollmentHandler.isRegistered(request, loginId, (Long)ids.get(i), policyId, domainName, loginName)) {
                  flag = false;
                  break;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.CODE_VERIFICATION_ID) && !ChooseRecipient.fillVerificationRecipient(vcParams, bean, request)
                  )
                {
                  flag = false;
                  break;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.AD_SQA_VERIFICATION_ID)
                  && !EnrollmentHandler.isADMFAAnswersExist(domainName, loginName, policyId)) {
                  flag = false;
                  break;
               }
            }

            if (!flag) {
               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.SQA_VERIFICATION_ID)) {
                  return "adssp.reset_unlock.accounts.not_reg_security_qa";
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.CODE_VERIFICATION_ID)) {
                  return "adssp.reset_unlock.accounts.not_reg_verification_code";
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.AUTHENTICATOR_VERIFICATION_ID)) {
                  return "adssp.reset_unlock.accounts.not_reg_auth_app";
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.DUO_VERIFICATION_ID)) {
                  return "adssp.reset_unlock.accounts.not_reg_duo_app";
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.PN_VERIFICATION_ID)) {
                  String errorMsg = "adssp.reset_unlock.accounts.not_reg.mobile_app_auth.push";
                  if (isNativeApp && !isMFASupportedApp) {
                     errorMsg = rb.getString("adssp.reset_unlock.mobile_one_auth.update_app");
                  }

                  return errorMsg;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID)) {
                  String errorMsg = "adssp.reset_unlock.accounts.not_reg.mobile_app_auth.finger_print";
                  if (isNativeApp && !isMFASupportedApp) {
                     errorMsg = rb.getString("adssp.reset_unlock.mobile_one_auth.update_app");
                  }

                  return errorMsg;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID)) {
                  String errorMsg = "adssp.reset_unlock.accounts.not_reg.mobile_app_auth.qr_code";
                  if (isNativeApp && !isMFASupportedApp) {
                     errorMsg = rb.getString("adssp.reset_unlock.mobile_one_auth.update_app");
                  }

                  return errorMsg;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.TOTP_VERIFICATION_ID)) {
                  String errorMsg = "adssp.reset_unlock.accounts.not_reg.mobile_app_auth.totp";
                  if (isNativeApp && !isMFASupportedApp) {
                     errorMsg = rb.getString("adssp.reset_unlock.mobile_one_auth.update_app");
                  }

                  return errorMsg;
               }

               if (((Long)ids.get(i)).equals(IdentityVerifyHandler.AD_SQA_VERIFICATION_ID)) {
                  errorMessage = "adssp.reset_unlock.accounts.not_reg_ad_security_qa";
               } else {
                  if (((Long)ids.get(i)).equals(IdentityVerifyHandler.MS_AUTH_VERIFICATION_ID)) {
                     errorMessage = rb.getString("adssp.reset_unlock.accounts.cannot_perform_ms_auth_sec_mfa");
                     if (isNativeApp && MobileUtil.isThisFeatureSupported(request, 145L, 141L)) {
                        errorMessage = "adssp.reset_unlock.accounts.not_reg.microsoft_authenticator.mobile_app";
                     }

                     return errorMessage;
                  }

                  if (((Long)ids.get(i)).equals(IdentityVerifyHandler.YUBIKEY_AUTH_VERIFICATION_ID)) {
                     errorMessage = rb.getString("adssp.reset_unlock.accounts.cannot_perform_yk_auth_sec_mfa");
                     if (isNativeApp && MobileUtil.isThisFeatureSupported(request, 145L, 141L)) {
                        errorMessage = "adssp.reset_unlock.accounts.not_reg.yubikey_authenticator.mobile_app";
                     }

                     return errorMessage;
                  }

                  if (((Long)ids.get(i)).equals(IdentityVerifyHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
                     return rb.getString("adssp.reset_unlock.accounts.cannot_perform_zoho_one_auth_sec_mfa");
                  }

                  if (IdentityVerifyHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID.equals((Long)ids.get(i))) {
                     String authName = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0])
                        .optString("AUTHENTICATOR_NAME");
                     return MessageFormat.format(rb.getString("adssp.reset_unlock.accounts.cannot_perform_custom_auth_totp_mfa"), authName);
                  }
               }
            }

            SQAM = false;
            VCM = false;
            AuthM = false;
            DuoM = false;
            RsaM = false;
            RadiusM = false;
            PushM = false;
            FPrintM = false;
            QRCodeM = false;
            TOTPM = false;
            SAMLIDPM = false;
            ADSQAM = false;
            MsAuthM = false;
            YkAuthM = false;
            ZohoOneAuthM = false;
            CustomTOTPAuthM = false;
            AzureNPSMFAM = false;
            if (ids.contains(IdentityVerifyHandler.SQA_VERIFICATION_ID)) {
               SQAM = true;
            }

            if (ids.contains(IdentityVerifyHandler.CODE_VERIFICATION_ID)) {
               VCM = true;
            }

            if (ids.contains(IdentityVerifyHandler.AUTHENTICATOR_VERIFICATION_ID)) {
               AuthM = true;
            }

            if (ids.contains(IdentityVerifyHandler.DUO_VERIFICATION_ID)) {
               DuoM = true;
               isDuoM = true;
            }

            if (ids.contains(IdentityVerifyHandler.RSA_VERIFICATION_ID)) {
               RsaM = true;
               isRsaM = true;
            }

            if (ids.contains(IdentityVerifyHandler.RADIUS_VERIFICATION_ID)) {
               RadiusM = true;
               isRadiusM = true;
            }

            if (ids.contains(IdentityVerifyHandler.PN_VERIFICATION_ID)) {
               PushM = true;
               isPushM = true;
            }

            if (ids.contains(IdentityVerifyHandler.FINGER_PRINT_VERIFICATION_ID)) {
               FPrintM = true;
               isFPM = true;
            }

            if (ids.contains(IdentityVerifyHandler.QR_CODE_VERIFICATION_ID)) {
               QRCodeM = true;
               isQRMandatory = true;
            }

            if (ids.contains(IdentityVerifyHandler.TOTP_VERIFICATION_ID)) {
               TOTPM = true;
               isTotpMandatory = true;
            }

            if (ids.contains(IdentityVerifyHandler.SAML_IDP_VERIFICATION_ID)) {
               SAMLIDPM = true;
               isSAMLIDPM = true;
            }

            if (ids.contains(IdentityVerifyHandler.AD_SQA_VERIFICATION_ID)) {
               ADSQAM = true;
               isADSecM = true;
            }

            if (ids.contains(IdentityVerifyHandler.MS_AUTH_VERIFICATION_ID)) {
               MsAuthM = true;
               isMsAuthM = true;
            }

            if (ids.contains(IdentityVerifyHandler.YUBIKEY_AUTH_VERIFICATION_ID)) {
               YkAuthM = true;
               isYkAuthM = true;
            }

            if (ids.contains(IdentityVerifyHandler.ZOHO_ONE_AUTH_VERIFICATION_ID)) {
               ZohoOneAuthM = true;
               isZohoOneAuthM = true;
            }

            if (ids.contains(IdentityVerifyHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID)) {
               CustomTOTPAuthM = true;
               isCustomTOTPAuthM = true;
            }

            if (ids.contains(IdentityVerifyHandler.AZURE_NPS_MFA_VERIFICATION_ID)) {
               AzureNPSMFAM = true;
               isAzureNPSMFAM = true;
            }
         }

         JSONObject json = IdentityVerifyHandler.getMFAModuleFlagValues(policyId);
         JSONObject mobileAppAuth = MobileOneAuthHandler.getMobileAppAuthRegValues(request, loginId);
         String isSQAEnabled = (String)json.get("SECURITY_QA_AUTH");
         String isVerCodeExist = (String)json.get("VERIFICATION_CODE");
         String isIdentityForced = ids.size() == 0 ? "0" : "1";
         String isAuthEnabled = (String)json.get("ENABLE_MOBILE_AUTH");
         String isDuoEnabled = (String)json.get("DUO_WEB");
         String isRSAEnabled = (String)json.get("RSA");
         String isRADIUSEnabled = (String)json.get("RADIUS");
         String isPushEnabled = (String)json.get("PUSH_NOTIFICATION_AUTH");
         String isFPEnabled = (String)json.get("FINGER_PRINT_AUTH");
         String isQREnabled = (String)json.get("QR_CODE_AUTH");
         String isTotpEnabled = (String)json.get("TOTP_AUTH");
         String isSAMLIDPEnabled = (String)json.get("SAML_IDP_AUTH");
         String isADSecurityQuestEnabled = (String)json.get("AD_SECURITY_QUESTION");
         String isMSAuthEnabled = json.optString("MS_AUTH");
         String isYKAuthEnabled = json.optString("YK_AUTH");
         String isZohoOneAuthEnabled = json.optString("ZOHO_ONE_AUTH");
         String isCustomTOTPAuthEnabled = json.optString("CUSTOM_TOTP_AUTH");
         String isAzureNPSMFAEnabled = json.optString("AZURE_NPS_MFA");
         boolean QAReg = isSQAEnabled.equals("1") && EnrollmentHandler.isUserQExist(loginId) && SQAM;
         boolean verCodeReg = isVerCodeExist.equals("1") && ChooseRecipient.fillVerificationRecipient(vcParams, bean, request) && VCM;
         boolean mobAuthReg = isAuthEnabled.equals("1") && EnrollmentHandler.isMobAuthRegistered(loginId) && AuthM;
         boolean duoReg = isDuoEnabled.equals("1") && EnrollmentHandler.isDuoEnrollmentRegistered(loginId) && DuoM;
         boolean rsaReg = isRSAEnabled.equals("1");
         boolean radiusReg = isRADIUSEnabled.equals("1");
         boolean pushReg = isPushEnabled.equals("1") && mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("true") && PushM;
         boolean fpReg = isFPEnabled.equals("1") && mobileAppAuth.optString("FINGER_PRINT_AUTH", null).equals("true") && FPrintM;
         boolean qrReg = isQREnabled.equals("1") && mobileAppAuth.optString("QR_CODE_AUTH", null).equals("true") && QRCodeM;
         boolean totpReg = isTotpEnabled.equals("1") && mobileAppAuth.optString("TOTP_AUTH", null).equals("true") && TOTPM;
         boolean samlIdpReg = isSAMLIDPEnabled.equals("1");
         boolean ADSecQuestReg = isADSecurityQuestEnabled.equals("1") && EnrollmentHandler.isADMFAAnswersExist(domainName, loginName, policyId);
         boolean isMSAuthReg = isMSAuthEnabled.equals("1")
            && new MicrosoftAuthenticator()
               .isEnrolled(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID, loginId, policyId, loginName, domainName, new JSONObject())
               .equalsIgnoreCase("true");
         boolean isZohoOneAuthReg = isZohoOneAuthEnabled.equals("1")
            && new ZohoOneAuthenticator()
               .isEnrolled(MFAConfigurationHandler.ZOHO_ONE_AUTH_VERIFICATION_ID, loginId, policyId, loginName, domainName, new JSONObject())
               .equalsIgnoreCase("true");
         boolean isYKAuthReg = isYKAuthEnabled.equals("1")
            && new YubiKeyAuthenticator()
               .isEnrolled(MFAConfigurationHandler.YUBIKEY_AUTH_VERIFICATION_ID, loginId, policyId, loginName, domainName, new JSONObject())
               .equalsIgnoreCase("true");
         boolean isCustomTOTPAuthReg = "1".equals(isCustomTOTPAuthEnabled)
            && "TRUE"
               .equalsIgnoreCase(
                  new CustomTOTPAuthenticator()
                     .isEnrolled(MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, loginId, policyId, loginName, domainName, new JSONObject())
               );
         boolean isAzureNPSMFAReg = isAzureNPSMFAEnabled.equals("1");
         boolean[] reg = new boolean[]{
            QAReg,
            verCodeReg,
            mobAuthReg,
            duoReg,
            rsaReg,
            radiusReg,
            pushReg,
            fpReg,
            qrReg,
            totpReg,
            samlIdpReg,
            ADSecQuestReg,
            isMSAuthReg,
            isYKAuthReg,
            isZohoOneAuthReg,
            isCustomTOTPAuthReg,
            isAzureNPSMFAReg
         };
         int numEnabled = 0;

         for (int ix = 0; ix < reg.length; ix++) {
            if (reg[ix]) {
               numEnabled++;
            }
         }

         boolean isMulEnabled = numEnabled > 1;
         if (numEnabled > 0 && WorkflowConfigHandler.isWorkflowConfigured(policyId, "adssp.config.admin_tools.helpdesk.action_reset_pwd_unlock_account")) {
            configureMode = "WFResetUnlock";
         } else if (QAReg) {
            configureMode = "SecurityQA";
         } else if (verCodeReg) {
            configureMode = "ChooseRecipient";
         } else if (mobAuthReg) {
            configureMode = "MobileAuthCode";
         } else if (duoReg) {
            configureMode = "DuoWeb";
         } else if (rsaReg) {
            configureMode = "RSA";
         } else if (radiusReg) {
            configureMode = "RADIUS";
         } else if (pushReg) {
            configureMode = "PUSH_NOTIFICATION_AUTH";
         } else if (fpReg) {
            configureMode = "FINGER_PRINT_AUTH";
         } else if (qrReg) {
            configureMode = "QR_CODE_AUTH";
         } else if (totpReg) {
            configureMode = "TOTP_AUTH";
         } else if (samlIdpReg) {
            configureMode = "SAML_IDP_AUTH";
         } else if (ADSecQuestReg && ADSQAM) {
            configureMode = "ADSecurityQA";
         } else if (isMSAuthReg && MsAuthM) {
            configureMode = "MS_AUTH";
         } else if (isYKAuthReg && YkAuthM) {
            configureMode = "YK_AUTH";
         } else if (isZohoOneAuthReg && ZohoOneAuthM) {
            configureMode = "ZOHO_ONE_AUTH";
         } else if (isCustomTOTPAuthReg && CustomTOTPAuthM) {
            configureMode = "CUSTOM_TOTP_AUTH";
         } else if (isAzureNPSMFAReg) {
            configureMode = "AZURE_NPS_MFA";
         }

         if (isIdentityForced.equals("0") && isMulEnabled) {
            configureMode = "ChooseVerifyMode";
            bean.set("ChooseMode", true);
         }

         QAReg = isSQAEnabled.equals("1") && EnrollmentHandler.isUserQExist(loginId);
         verCodeReg = isVerCodeExist.equals("1") && ChooseRecipient.fillVerificationRecipient(vcParams, bean, request);
         mobAuthReg = isAuthEnabled.equals("1") && EnrollmentHandler.isMobAuthRegistered(loginId);
         duoReg = isDuoEnabled.equals("1") && EnrollmentHandler.isDuoEnrollmentRegistered(loginId);
         rsaReg = isRSAEnabled.equals("1");
         radiusReg = isRADIUSEnabled.equals("1");
         pushReg = isPushEnabled.equals("1") && mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("true");
         fpReg = isFPEnabled.equals("1") && mobileAppAuth.optString("FINGER_PRINT_AUTH", null).equals("true");
         qrReg = isQREnabled.equals("1") && mobileAppAuth.optString("QR_CODE_AUTH", null).equals("true");
         totpReg = isTotpEnabled.equals("1") && mobileAppAuth.optString("TOTP_AUTH", null).equals("true");
         samlIdpReg = isSAMLIDPEnabled.equals("1");
         boolean mobileAppAuthError = false;
         if (configureMode == null) {
            if (isSQAEnabled.equals("1") && SQAM) {
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isVerCodeExist.equals("1") && VCM) {
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isAuthEnabled.equals("1") && AuthM) {
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isDuoEnabled.equals("1") && DuoM) {
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isDuoEnabled.equals("1") && DuoM) {
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isPushEnabled.equals("1") && PushM) {
               mobileAppAuthError = true;
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isFPEnabled.equals("1") && FPrintM) {
               mobileAppAuthError = true;
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isQREnabled.equals("1") && QRCodeM) {
               mobileAppAuthError = true;
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isTotpEnabled.equals("1") && TOTPM) {
               mobileAppAuthError = true;
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isADSecurityQuestEnabled.equals("1") && ADSQAM) {
               errorMessage = "adssp.reset_unlock.accounts.not_reg_ad_security_qa";
            } else if (isMSAuthEnabled.equals("1") && MsAuthM) {
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isYKAuthEnabled.equals("1") && YkAuthM) {
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isZohoOneAuthEnabled.equals("1") && ZohoOneAuthM) {
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            } else if (isCustomTOTPAuthEnabled.equals("1") && CustomTOTPAuthM) {
               errorMessage = "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page";
            }
         } else if (QAReg
            || mobAuthReg
            || verCodeReg
            || rsaReg
            || duoReg
            || radiusReg
            || pushReg
            || fpReg
            || qrReg
            || totpReg
            || samlIdpReg
            || ADSecQuestReg
            || isMSAuthReg
            || isYKAuthReg
            || isZohoOneAuthReg
            || isCustomTOTPAuthReg
            || isAzureNPSMFAReg) {
            try {
               Long enrollmentType = 0L;
               enrollmentType = verCodeReg ? (Long)vcParams.get("VC_ENROLLMENT_TYPE") : enrollmentType;
               enrollmentType = QAReg ? enrollmentType | 2L : enrollmentType;
               enrollmentType = mobAuthReg ? enrollmentType | 16L : enrollmentType;
               enrollmentType = rsaReg ? enrollmentType | 64L : enrollmentType;
               enrollmentType = duoReg ? enrollmentType | 32L : enrollmentType;
               enrollmentType = radiusReg ? enrollmentType | 128L : enrollmentType;
               enrollmentType = pushReg ? enrollmentType | 256L : enrollmentType;
               enrollmentType = fpReg ? enrollmentType | 512L : enrollmentType;
               enrollmentType = qrReg ? enrollmentType | 1024L : enrollmentType;
               enrollmentType = totpReg ? enrollmentType | 2048L : enrollmentType;
               enrollmentType = samlIdpReg ? enrollmentType | 4096L : enrollmentType;
               enrollmentType = ADSecQuestReg ? enrollmentType | 8192L : enrollmentType;
               enrollmentType = isMSAuthReg ? enrollmentType | 16384L : enrollmentType;
               enrollmentType = isYKAuthReg ? enrollmentType | 32768L : enrollmentType;
               enrollmentType = isZohoOneAuthReg ? enrollmentType | 65536L : enrollmentType;
               enrollmentType = isCustomTOTPAuthReg ? enrollmentType | 262144L : enrollmentType;
               enrollmentType = isAzureNPSMFAReg ? enrollmentType | 524288L : enrollmentType;

               try {
                  if (loginId == 0L) {
                     loginId = ADMPUserHandler.addDomainUser(loginName, domainName);
                  }

                  EnrollmentHandler.updateEnrollmentType(loginId, enrollmentType);
                  bean.set("LOGIN_ID", loginId);
                  AgentSchedulerUtil.removeScriptPath(domainName, loginName);
               } catch (ADSSPException var89) {
                  errorMessage = var89.getMessage().contains("license_exceeded") ? "adssp.reset_unlock.accounts.license_exceeded" : var89.getMessage();
               } catch (Exception var90) {
                  var90.printStackTrace();
               }
            } catch (Exception var91) {
               var91.printStackTrace();
            }
         }

         if (isMobileSite
            && !QAReg
            && !verCodeReg
            && !mobAuthReg
            && !duoReg
            && !rsaReg
            && !radiusReg
            && !ADSecQuestReg
            && (pushReg || fpReg || qrReg || totpReg)) {
            errorMessage = "adssp.reset_unlock.not_reg.mobile_one_auth.mobile_site";
         }

         if (isMobileSite && (isPushM || isFPM || isQRMandatory || isTotpMandatory)) {
            errorMessage = "adssp.reset_unlock.not_reg.mobile_one_auth.mobile_site";
         }

         if (isNativeApp
            && !isMFASupportedApp
            && (
               !QAReg && !verCodeReg && !mobAuthReg && (duoReg || rsaReg || radiusReg || pushReg || fpReg || ADSecQuestReg)
                  || isDuoM
                  || isRsaM
                  || isRadiusM
                  || isPushM
                  || isFPM
                  || isQRMandatory
                  || isTotpMandatory
                  || isSAMLIDPM
            )) {
            return rb.getString("adssp.reset_unlock.mobile_one_auth.update_app_2");
         }

         if (isNativeApp && mobileAppAuthError) {
            return !isMFASupportedApp ? rb.getString("adssp.reset_unlock.mobile_one_auth.update_app") : errorMessage;
         }

         if (isNativeApp
            && isMFASupportedApp
            && (
               !QAReg
                     && (!isMSAuthReg || !MobileUtil.isThisFeatureSupported(request, 145L, 141L))
                     && (!isYKAuthReg || !MobileUtil.isThisFeatureSupported(request, 145L, 141L))
                     && !verCodeReg
                     && !mobAuthReg
                     && !duoReg
                     && !rsaReg
                     && !radiusReg
                     && !pushReg
                     && !fpReg
                     && !ADSecQuestReg
                     && !samlIdpReg
                     && (qrReg || totpReg)
                  || isQRMandatory
                  || isTotpMandatory
            )) {
            return "adssp.reset_unlock.accounts.not_reg_mobile_one_auth.native_app";
         }

         if (isNativeApp
            && (
               !QAReg
                     && !verCodeReg
                     && !mobAuthReg
                     && !duoReg
                     && (!isMSAuthReg || !MobileUtil.isThisFeatureSupported(request, 145L, 141L))
                     && (!isYKAuthReg || !MobileUtil.isThisFeatureSupported(request, 145L, 141L))
                     && !rsaReg
                     && !radiusReg
                     && !pushReg
                     && !fpReg
                     && !qrReg
                     && !totpReg
                     && !ADSecQuestReg
                     && !isADSecM
                     && samlIdpReg
                  || isSAMLIDPM
            )
            && !MobileUtil.isSAMLSupported(request)) {
            return rb.getString("adssp.reset_unlock.accounts.cannot_perform_saml_mfa");
         }

         if (isNativeApp
            && (
               !QAReg
                     && !verCodeReg
                     && !mobAuthReg
                     && !duoReg
                     && (!isMSAuthReg || !MobileUtil.isThisFeatureSupported(request, 145L, 141L))
                     && (!isYKAuthReg || !MobileUtil.isThisFeatureSupported(request, 145L, 141L))
                     && !rsaReg
                     && !radiusReg
                     && !pushReg
                     && !fpReg
                     && !qrReg
                     && !totpReg
                     && !samlIdpReg
                     && ADSecQuestReg
                  || isADSecM
            )
            && !MobileUtil.isADSQASupported(request)) {
            return rb.getString("adssp.reset_unlock.accounts.cannot_perform_ad_sec_mfa");
         }

         if (isNativeApp
            && !MobileUtil.isThisFeatureSupported(request, 145L, 141L)
            && (
               !QAReg
                     && !verCodeReg
                     && !mobAuthReg
                     && !duoReg
                     && !rsaReg
                     && !radiusReg
                     && !pushReg
                     && !fpReg
                     && !qrReg
                     && !totpReg
                     && !ADSecQuestReg
                     && !samlIdpReg
                     && isMSAuthEnabled.equals("1")
                  || isMsAuthM
            )) {
            if (!isMSAuthReg) {
               errorMessage = "adssp.reset_unlock.accounts.not_reg_mobile_one_auth.native_app";
            } else {
               errorMessage = rb.getString("adssp.reset_unlock.accounts.cannot_perform_ms_auth_sec_mfa");
            }

            return errorMessage;
         }

         if (isNativeApp
            && !MobileUtil.isThisFeatureSupported(request, 145L, 141L)
            && (
               !QAReg
                     && !verCodeReg
                     && !mobAuthReg
                     && !duoReg
                     && !rsaReg
                     && !radiusReg
                     && !pushReg
                     && !fpReg
                     && !qrReg
                     && !totpReg
                     && !ADSecQuestReg
                     && !samlIdpReg
                     && isYKAuthEnabled.equals("1")
                  || isYkAuthM
            )) {
            if (!isYKAuthReg) {
               errorMessage = "adssp.reset_unlock.accounts.not_reg_mobile_one_auth.native_app";
            } else {
               errorMessage = rb.getString("adssp.reset_unlock.accounts.cannot_perform_yk_auth_sec_mfa");
            }

            return errorMessage;
         }

         if (isNativeApp
            && (
               !QAReg
                     && !verCodeReg
                     && !mobAuthReg
                     && !duoReg
                     && !rsaReg
                     && !radiusReg
                     && !pushReg
                     && !fpReg
                     && !qrReg
                     && !totpReg
                     && !ADSecQuestReg
                     && !samlIdpReg
                     && isZohoOneAuthEnabled.equals("1")
                  || isZohoOneAuthM
            )) {
            return rb.getString("adssp.reset_unlock.accounts.cannot_perform_zoneauth_totp_mfa");
         }

         if (isNativeApp
            && (
               !QAReg
                     && !verCodeReg
                     && !mobAuthReg
                     && !duoReg
                     && !rsaReg
                     && !radiusReg
                     && !pushReg
                     && !fpReg
                     && !qrReg
                     && !totpReg
                     && !ADSecQuestReg
                     && !samlIdpReg
                     && isCustomTOTPAuthEnabled.equals("1")
                  || isCustomTOTPAuthM
            )) {
            String authName = TOTPUtil.getConfigurationDetails(policyId, MFAConfigurationHandler.CUSTOM_TOTP_AUTH_VERIFICATION_ID, new Boolean[0])
               .optString("AUTHENTICATOR_NAME");
            if (!isCustomTOTPAuthReg) {
               errorMessage = rb.getString("adssp.reset_unlock.accounts.username.error_invalid_not_enrolled.login_page");
            } else {
               errorMessage = MessageFormat.format(rb.getString("adssp.reset_unlock.accounts.cannot_perform_custom_auth_totp_mfa"), authName);
            }

            return errorMessage;
         }

         if (isNativeApp
            && (
               !QAReg
                     && !verCodeReg
                     && !mobAuthReg
                     && !duoReg
                     && !rsaReg
                     && !radiusReg
                     && !pushReg
                     && !fpReg
                     && !qrReg
                     && !totpReg
                     && !ADSecQuestReg
                     && !samlIdpReg
                     && isAzureNPSMFAEnabled.equals("1")
                  || isAzureNPSMFAM
            )) {
            return rb.getString("adssp.reset_unlock.accounts.cannot_perform_azure_mfa");
         }
      } catch (Exception var92) {
         var92.printStackTrace();
      }

      return errorMessage;
   }

   private static void fillSecurityFeatures(
      String domainName, String loginName, Long policyId, DynaValidatorForm bean, HttpSession session, HttpServletRequest request
   ) {
      try {
         ArrayList colNames = new ArrayList();
         colNames.add("SESSION_EXPIRY_TIME");
         colNames.add("HIDE_ANSWER");
         colNames.add("HIDE_CAPTCHA");
         Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         String confirmAns = (String)colValues.get("HIDE_ANSWER");
         bean.set("CONFIRM_ANS", confirmAns);
         String hideCap = (String)colValues.get("HIDE_CAPTCHA_QA");
         bean.set("HIDE_CAPTCHA_QA", hideCap);
         bean.set("HIDE_CAPTCHA_UV", (String)colValues.get("HIDE_CAPTCHA_UV"));
         bean.set("HIDE_CAPTCHA_RU", (String)colValues.get("HIDE_CAPTCHA_RU"));
         bean.set("HIDE_CAPTCHA_CH", (String)colValues.get("HIDE_CAPTCHA_CH"));
         bean.set("HIDE_CAPTCHA_RSA", (String)colValues.get("HIDE_CAPTCHA_RSA"));
         bean.set("HIDE_CAPTCHA_RADIUS", (String)colValues.get("HIDE_CAPTCHA_RADIUS"));
         bean.set("HIDE_CAPTCHA_TOTP", (String)colValues.get("HIDE_CAPTCHA_TOTP"));
         bean.set("HIDE_CAPTCHA_AD_SEC_QA", (String)colValues.get("HIDE_CAPTCHA_AD_SEC_QA"));
         String sesExpTime = (String)colValues.get("SESSION_EXPIRY_TIME");
         bean.set("SESSION_EXPIRY_TIME", sesExpTime);
         if (!sesExpTime.equals("-1")) {
            int time = Integer.parseInt(sesExpTime) * 60 + 10;
            session.setMaxInactiveInterval(time);
         }

         JSONObject json = IdentityVerifyHandler.getMFAModuleFlagValues(policyId);
         String isVerCodeExist = (String)json.get("VERIFICATION_CODE");
         ArrayList verifyId = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request);
         String isIdentityForced = verifyId.size() == 0 ? "0" : "1";
         if (isIdentityForced.equals("0")) {
            forward = configureMode;
         } else if (isVerCodeExist.equals("1")) {
            forward = "ChooseRecipient";
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   private static void fillUserIds(DynaValidatorForm bean, String domainName, String loginName) {
      try {
         String sId = null;
         String guid = null;
         String[] attrList = new String[]{"distinguishedName", "objectSID", "objectGUID"};
         Properties p = UserUtil.getUserObjectDetails(loginName, domainName, attrList);
         if (p != null) {
            sId = (String)p.get("objectSID");
            guid = (String)p.get("objectGUID");
         }

         bean.set("OBJECT_SID", sId);
         bean.set("OBJECT_GUID", guid);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   private static ArrayList setForwardList(HttpServletRequest request, DynaValidatorForm bean) {
      ArrayList forwardList = new ArrayList();

      try {
         String operation = (String)bean.get("OPERATION");
         Long loginId = (Long)bean.get("LOGIN_ID");
         Long policyId = (Long)bean.get("POLICY_ID");
         String loginName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         Hashtable vcParams = new Hashtable();
         vcParams.put("LOGIN_ID", loginId);
         vcParams.put("POLICY_ID", policyId);
         vcParams.put("LOGIN_NAME", loginName);
         vcParams.put("DOMAIN_NAME", domainName);
         Boolean isNativeApp = MobileUtil.isNativeApp(request);
         Boolean isMobileSite = MobileUtil.isMobile(request);
         boolean isMFASupported = true;
         boolean isADSQASupported = true;
         boolean isSAMLSupported = true;
         if (isNativeApp) {
            isMFASupported = MobileUtil.isMFASupportedApp(request);
            isADSQASupported = MobileUtil.isADSQASupported(request);
            isSAMLSupported = MobileUtil.isSAMLSupported(request);
         }

         JSONObject regData = EnrollmentHandler.getEnrollmentData(loginName, domainName, loginId, policyId, request);
         JSONObject mobileAppAuth = MobileOneAuth.getMobileAppAuthRegValues(request, loginId);
         boolean QAReg = (Boolean)regData.get("isSQAReg");
         boolean mobAuthReg = (Boolean)regData.get("isAuthReg");
         boolean ykAuthReg = (Boolean)regData.get("isYKAuthReg") && MobileUtil.isThisFeatureSupported(request, 145L, 141L);
         boolean msAuthReg = (Boolean)regData.get("isMSReg") && MobileUtil.isThisFeatureSupported(request, 145L, 141L);
         boolean verCodeReg = (Boolean)regData.get("isVCReg") && ChooseRecipient.fillVerificationRecipient(vcParams, bean, request);
         boolean duoReg = (Boolean)regData.get("isDuoReg") && isMFASupported;
         boolean rsaReg = (Boolean)regData.get("isRSAReg") && isMFASupported;
         boolean radiusReg = (Boolean)regData.get("isRadiusReg") && isMFASupported;
         boolean pushReg = (Boolean)regData.get("isPushReg") && mobileAppAuth.optString("PUSH_NOTIFICATION_AUTH", null).equals("true") && isMFASupported;
         boolean fpReg = (Boolean)regData.get("isFingerprintReg") && mobileAppAuth.optString("FINGER_PRINT_AUTH", null).equals("true") && isMFASupported;
         boolean qrReg = (Boolean)regData.get("isQRReg") && mobileAppAuth.optString("QR_CODE_AUTH", null).equals("true") && isMFASupported;
         boolean totpReg = (Boolean)regData.get("isTotpReg") && mobileAppAuth.optString("TOTP_AUTH", null).equals("true") && isMFASupported;
         boolean samlIdpAuthReg = (Boolean)regData.get("isSAMLIDPAuthReg") && isMFASupported && isSAMLSupported;
         boolean ADQuestReg = (Boolean)regData.get("isADQuestionsReg") && isADSQASupported;
         boolean isIdentityForced = (Boolean)regData.get("isIdentityForced");
         boolean isWFEnabled = WorkflowConfigHandler.isWorkflowConfigured(policyId, "adssp.config.admin_tools.helpdesk.action_reset_pwd_unlock_account");
         boolean[] reg = new boolean[]{
            QAReg, verCodeReg, mobAuthReg, ykAuthReg, msAuthReg, duoReg, rsaReg, radiusReg, pushReg, fpReg, qrReg, totpReg, samlIdpAuthReg, ADQuestReg
         };
         int numEnabled = 0;
         JSONObject disclaimerSettings = ADSSPPersUtil.getUserDisclaimerSettings();
         String disclaimerStatus = disclaimerSettings.optString("USER_DISCLAIMER_ENABLE_STATUS");

         for (int i = 0; i < reg.length; i++) {
            if (reg[i]) {
               numEnabled++;
            }
         }

         boolean isMulEnabled = numEnabled > 1;
         JSONObject identities = null;
         String agent = request.getHeader("user-agent");
         if (isMulEnabled) {
            if (isIdentityForced) {
               identities = IdentityVerifyHandler.getMFAIdentityDetails(policyId, request, true);
               JSONObject enabledJson = IdentityVerifyHandler.getMFAModuleFlagValues(policyId);
               String[] ids = new String[]{
                  "SECURITY_QA_AUTH",
                  "VERIFICATION_CODE",
                  "ENABLE_MOBILE_AUTH",
                  "DUO_WEB",
                  "RSA",
                  "RADIUS",
                  "PUSH_NOTIFICATION_AUTH",
                  "FINGER_PRINT_AUTH",
                  "QR_CODE_AUTH",
                  "TOTP_AUTH",
                  "SAML_IDP_AUTH",
                  "AD_SECURITY_QUESTION",
                  "MS_AUTH",
                  "YK_AUTH",
                  "ZOHO_ONE_AUTH",
                  "SC_AUTH",
                  "CUSTOM_TOTP_AUTH",
                  "AZURE_NPS_MFA"
               };

               for (int ix = 1; ix <= identities.length(); ix++) {
                  JSONObject json = (JSONObject)identities.get(Integer.toString(ix));
                  Long identityId = (Long)json.get("VERIFICATION_ID");
                  String mfaAppId = ids[identityId.intValue() - 1];
                  if ((Boolean)json.get("IS_MANDATORY")
                     && enabledJson.get(mfaAppId).equals("1")
                     && (
                        !identityId.equals(IdentityVerifyHandler.CODE_VERIFICATION_ID)
                              && !identityId.equals(IdentityVerifyHandler.AD_SQA_VERIFICATION_ID)
                              && EnrollmentHandler.isRegistered(request, loginId, identityId, policyId, domainName, loginName)
                           || verCodeReg
                           || rsaReg
                           || radiusReg
                           || ADQuestReg
                     )) {
                     String identityName = IdentityVerifyHandler.getIdentityName(identityId);
                     if (identityName.equalsIgnoreCase("VerifyCode")) {
                        forwardList.add("ChooseRecipient");
                     }

                     forwardList.add(identityName);
                  }
               }
            }

            if (forwardList.isEmpty()) {
               forwardList.add("ChooseVerifyMode");
            }
         }

         if (forwardList.isEmpty()) {
            if (QAReg) {
               forwardList.add("SecurityQA");
            } else if (verCodeReg) {
               forwardList.add("ChooseRecipient");
               forwardList.add("VerifyCode");
            } else if (mobAuthReg) {
               forwardList.add("MobileAuthCode");
            } else if (ykAuthReg) {
               forwardList.add("YK_AUTH");
            } else if (msAuthReg) {
               forwardList.add("MS_AUTH");
            } else if (duoReg) {
               forwardList.add("DuoWeb");
            } else if (rsaReg) {
               forwardList.add("RSA");
            } else if (radiusReg) {
               forwardList.add("RADIUS");
            } else if (pushReg) {
               forwardList.add("PUSH_NOTIFICATION_AUTH");
            } else if (fpReg) {
               forwardList.add("FINGER_PRINT_AUTH");
            } else if (qrReg) {
               forwardList.add("QR_CODE_AUTH");
            } else if (totpReg) {
               forwardList.add("TOTP_AUTH");
            } else if (samlIdpAuthReg) {
               forwardList.add("SAML_IDP_AUTH");
            } else if (ADQuestReg) {
               forwardList.add("ADSecurityQA");
            } else if (!isWFEnabled && agent.contains("NAPP")) {
               if (operation.equalsIgnoreCase("reset")) {
                  forwardList.add("EnterUserRP");
               } else {
                  forwardList.add("EnterUserUA");
               }

               new JSONObject();
               request.setAttribute("MFASTATUS", "none");
               return forwardList;
            }
         }

         if ("true".equalsIgnoreCase(disclaimerStatus) && !UserUtil.isUserDisclaimerAccepted(loginId)) {
            forwardList.add("Disclaimer");
         }

         if (isWFEnabled && !agent.contains("NAPP")) {
            forwardList.add("WFResetUnlock");
         } else if (operation.equalsIgnoreCase("reset")) {
            forwardList.add("ResetPassword");
         } else {
            forwardList.add("UnlockAccount");
         }

         forwardList.add("Result");
      } catch (Exception var46) {
         var46.printStackTrace();
      }

      return forwardList;
   }
}
