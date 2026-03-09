package com.manageengine.adssp.server.selfservice.pss;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.configuration.ADQuestionsHandler;
import com.adventnet.sym.adsm.common.server.util.GroupUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSUtil;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.adssp.server.admin.PersonalizeHandler;
import com.manageengine.adssp.server.admin.VPNSettingsHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.mfa.MFAAdvancedConfigHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainTokenRegistry;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mfa.MFAConstants;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mfa.RedirectException;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.authenticators.SSPMobileAppAuthenticator;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.selfservice.securelink.SecureLinkHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.workflow.WorkFlowRequestHandler;
import com.manageengine.adssp.server.workflow.WorkflowConfigHandler;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class PasswordSelfServiceController {
   public static final String PSS_PROPS = "PSS_PROPS";
   public static final String MFA_CLIENT_PROPS = "MFA_CLIENT_PROPS";
   public static final String LOAD = "LOAD";
   public static final List<String> RESTRICTED_ACCESS_ALERT_MSGS = Arrays.asList(
      "adssp.account.common.invalid.user",
      "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled",
      "adssp.reset_unlock.accounts.multiple_acc_matched",
      "adssp.security.que.rp.ua.page.account.blocked",
      "adssp.common.error.reset_password_limit_exceed",
      "adssp.common.error.unlock_account_limit_exceed",
      "adssp.common.error.permission_denied_restrict",
      "adssp.reset_unlock.accounts.rp_ua.permission_denied_contact_admin",
      "adssp.custom.error.text_service_acc_expired",
      "adssp.exception.java.license.license_exceeded_contact_admin",
      "adssp.login.common.error.partially_enrolled_unsupported_authenticator"
   );
   private static Logger logger = Logger.getLogger(PasswordSelfServiceController.class.getName());

   public static void getEnterUserPageDetails(JSONObject requestObject, JSONObject responseObject) throws Exception {
      String showCap = ADSSPPersUtil.getSyMParameter("SHOW_CAPTCHA_RUL_PAGE");
      Boolean isMobileAccess = requestObject.optBoolean("IS_MOBILE_ACCESS");
      JSONArray domainList = DomainUtil.getDropDownDomains(isMobileAccess);
      JSONArray clientDomainList = new JSONArray();
      String selectedDomain = "";

      for (int i = 0; i < domainList.length(); i++) {
         JSONObject prop = domainList.getJSONObject(i);
         JSONObject json = new JSONObject();
         json.put("CLIENT_VALUE", prop.optString("DOMAIN_DISPLAY_NAME", null));
         json.put("SERVER_VALUE", prop.optString("DOMAIN_NAME", null));
         json.put("SELECT_DOMAIN", prop.optString("SELECT_DOMAIN", null));
         clientDomainList.put(json);
         if (prop.optString("SELECT_DOMAIN", null).equalsIgnoreCase("true")) {
            selectedDomain = prop.optString("DOMAIN_NAME", null);
         }
      }

      responseObject.put("SHOW_DOMAIN", isMobileAccess ? MobileUtil.showDomainList() : ADSSPPersUtil.getSyMParameter("showDomainBox").equalsIgnoreCase("true"));
      responseObject.put("DOMAIN_LIST", clientDomainList);
      responseObject.put("SELECTED_DOMAIN", selectedDomain);
      responseObject.put("OTHER_LOGON_ATTR_ENABLED", ADSSPPersUtil.getSyMParameter("otherLoginAttributes").equalsIgnoreCase("true"));
      responseObject.put("HIDE_CAPTCHA_EUL", showCap != null && showCap.equals("true"));
      responseObject.put("CAPTCHA", showCap != null && showCap.equals("true"));
      responseObject.put("LOAD", "selfservice-components/user-verification");
   }

   public static void getPSSProps(JSONObject requestObject, JSONObject responseObject) {
      JSONObject pssProps = new JSONObject();
      HttpSession session = (HttpSession)requestObject.opt("SESSION");

      try {
         getEnterUserPageDetails(requestObject, responseObject);
         Boolean isGina = requestObject.optString("isGina").equalsIgnoreCase("true");
         String showAudCap = ADSSPPersUtil.getSyMParameter("audioCaptcha");
         pssProps.put("HIDE_CAPTCHA_EUL", responseObject.getBoolean("HIDE_CAPTCHA_EUL"));
         pssProps.put("IS_GINA", isGina);
         String operation = (String)session.getAttribute("PSS_OPERATION");
         pssProps.put("OPERATION", operation.toLowerCase());
         pssProps.put("ENABLE_AUDIO_CAPTCHA", showAudCap != null && showAudCap.equalsIgnoreCase("true"));
         pssProps.put("IS_FROM_LOGIN_PAGE", requestObject.optBoolean("isFromLoginPage"));
         pssProps.put("IS_FROM_END_USER_PAGE", requestObject.optBoolean("isFromEndUserPage"));
         responseObject.put("ENABLE_AUDIO_CAPTCHA", pssProps.getBoolean("ENABLE_AUDIO_CAPTCHA"));
         responseObject.put("IS_GINA", pssProps.getBoolean("IS_GINA"));
         responseObject.put("OPERATION", pssProps.optString("OPERATION", null));
         String langSelectionEnabled = ADSSPPersUtil.getSyMParameter("langSelectionEnabled");
         if ("true".equalsIgnoreCase(langSelectionEnabled)) {
            JSONArray languageList = ADSSPPersUtil.getLocaleSettings();
            if (languageList.length() > 0 && languageList.optJSONObject(0).optInt("LOCALE_ID", 1) == 0) {
               languageList.optJSONObject(0).put("LOCALE_LANG_COUNTRY", "--_--");
            }

            responseObject.put("LANGUAGE_LIST", languageList);
            if (requestObject.opt("LOCALE") != null) {
               responseObject.put("SELECTED_LOCALE", requestObject.opt("LOCALE").toString());
            }

            String redirectHomeURL = (String)session.getAttribute("REDIRECT_HOME_URL");
            if (redirectHomeURL != null && !redirectHomeURL.isEmpty()) {
               pssProps.put("REDIRECT_HOME_URL", redirectHomeURL);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      session.setAttribute("PSS_PROPS", pssProps);
   }

   public static void doSelfService(HttpServletRequest request, JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject pssProps = (JSONObject)session.getAttribute("PSS_PROPS");

      try {
         if (pssProps == null
            || !pssProps.optBoolean("IS_VALID_USER") && requestObject.optBoolean("init") && !pssProps.optBoolean("isUserNamePreventionEnabled")) {
            getPSSProps(requestObject, responseObject);
         } else {
            doPreValidationChecks(pssProps, requestObject, responseObject);
            JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
            if (pssProps.optBoolean("isUserNamePreventionEnabled")) {
               JSONObject mfaStatus = mfaProps != null ? mfaProps.optJSONObject("MFA_STATUS") : null;
               if (mfaStatus != null && mfaStatus.optString("STATUS").equalsIgnoreCase("FAILURE")) {
                  throw new ADSSPException("adssp.security.que.rp.ua.page.account.blocked");
               } else if (mfaStatus != null && mfaStatus.optString("STATUS").equalsIgnoreCase("SECURE_LINK")) {
                  JSONObject statusObject = new JSONObject();
                  statusObject.put("STATUS", "SUCCESS");
                  statusObject.put("DISPLAY_MESSAGE", mfaStatus.optString("STATUS_MESSAGE", null));
                  JSONObject mfaUserProps = (JSONObject)session.getAttribute("MFA_PROPS");
                  responseObject.put("LOAD", "selfservice-components/result-page");
                  if (mfaUserProps.optBoolean("SHOW_DOMAIN_INFO")) {
                     String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", mfaUserProps.optString("DOMAIN_NAME"), "DOMAIN_DISPLAY_NAME");
                     responseObject.put(
                        "DOMAIN_DISPLAY_NAME",
                        domainDisplayName != null
                           ? domainDisplayName
                           : (mfaProps.optBoolean("IS_USER_ENUMERATION_ACTION", false) ? mfaUserProps.optString("DOMAIN_NAME").toUpperCase() : "")
                     );
                  }

                  responseObject.put("WELCOME_NAME", mfaUserProps.optString("WELCOME_NAME"));
                  responseObject.put("SL_STATUS", statusObject);
                  throw new ADSSPException("INVALIDATE_SESSION");
               } else {
                  if (mfaProps == null) {
                     session.setAttribute("MFA_CLIENT_PROPS", new JSONObject());
                  }

                  throw new ADSSPException("REDIRECT_TO_MFA");
               }
            } else {
               if (pssProps.optBoolean("IS_VALID_USER")) {
                  if (pssProps.get("LOGIN_ID") != null) {
                     Long loginId = pssProps.optLong("LOGIN_ID");
                     Long policyId = pssProps.optLong("POLICY_ID");
                     ResourceBundleMgr.getInstance().setLocale(loginId, request, null);
                     JSONObject welcomeNameJson = PersonalizeHandler.getUserDisplayName(loginId, policyId);
                     responseObject.put("WELCOME_NAME", welcomeNameJson.optString("WELCOME_NAME"));
                     String operation = pssProps.optString("OPERATION", null);
                     if (operation != null) {
                        int moduleBitValue = operation.equalsIgnoreCase("reset")
                           ? MFAConstants.BlockingModule.RP_MFA.getBitValue()
                           : (operation.equalsIgnoreCase("unlock") ? MFAConstants.BlockingModule.UA_MFA.getBitValue() : 0);
                        if (moduleBitValue != 0) {
                           Boolean isModuleEnabled = MFAUtil.isModuleEnabled(policyId, moduleBitValue);
                           session.setAttribute("IS_MODULE_BLOCKING_ENABLED", isModuleEnabled);
                           session.setAttribute("BLOCKING_MODULE_TYPE", moduleBitValue);
                        }
                     }
                  }

                  if (pssProps.optBoolean("SECURE_LINK")) {
                     session.removeAttribute("BLOCKING_MODULE_TYPE");
                     session.removeAttribute("IS_MODULE_BLOCKING_ENABLED");
                     if (pssProps.optString("OPERATION", null).equalsIgnoreCase("reset")) {
                        doResetPassword(requestObject, responseObject);
                     } else {
                        doUnlockAccount(requestObject, responseObject);
                     }
                  } else {
                     if (mfaProps == null || !mfaProps.has("MFA_STATUS")) {
                        throw new ADSSPException("REDIRECT_TO_MFA");
                     }

                     JSONObject mfaStatus = mfaProps.getJSONObject("MFA_STATUS");
                     JSONObject mfaUserProps = (JSONObject)session.getAttribute("MFA_PROPS");
                     String enrollmentStatus = session.getAttribute("ENROLLMENT_ERROR") != null ? (String)session.getAttribute("ENROLLMENT_ERROR") : null;
                     if (mfaStatus.optBoolean("SECURE_LINK")) {
                        JSONObject statusObject = new JSONObject();
                        statusObject.put("STATUS", mfaStatus.optString("STATUS", null));
                        statusObject.put("DISPLAY_MESSAGE", mfaStatus.optString("STATUS_MESSAGE", null));
                        responseObject.put("LOAD", "selfservice-components/result-page");
                        responseObject.put("DOMAIN_DISPLAY_NAME", mfaUserProps.optString("DOMAIN_DISPLAY_NAME"));
                        responseObject.put("WELCOME_NAME", mfaUserProps.optString("WELCOME_NAME"));
                        responseObject.put("SL_STATUS", statusObject);
                        throw new ADSSPException("INVALIDATE_SESSION");
                     }

                     if (enrollmentStatus != null && enrollmentStatus.equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")) {
                        throw new ADSSPException("adssp.security.que.rp.ua.page.account.blocked");
                     }

                     if (mfaStatus.has("STATUS") && mfaStatus.optString("STATUS").equalsIgnoreCase("FAILURE")) {
                        throw new ADSSPException(mfaStatus.optString("STATUS_MESSAGE", null));
                     }

                     if (mfaStatus.optString("STATUS").equals("SUCCESS")) {
                        EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
                        session.removeAttribute("BLOCKING_MODULE_TYPE");
                        session.removeAttribute("IS_MODULE_BLOCKING_ENABLED");
                        JSONObject colValues = MFAUtil.getRequiredPCValues(
                           enrollmentToken.getPolicyId(),
                           new JSONArray().put("ENROLL_DURING_RP").put("ENROLL_DURING_UA").put("MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK"),
                           "SSPSecurity"
                        );
                        JSONObject disclaimerSettings = ADSSPPersUtil.getUserDisclaimerSettings();
                        String isDisclaimerEnabled = disclaimerSettings.optString("USER_DISCLAIMER_ENABLE_STATUS");
                        pssProps.put("VERIFIED_MAIL", mfaProps.opt("VERIFIED_MAIL"));
                        pssProps.put("VERIFIED_MOBILE", mfaProps.opt("VERIFIED_MOBILE"));
                        if ("true".equalsIgnoreCase(isDisclaimerEnabled)
                           && !UserUtil.isUserDisclaimerAccepted(enrollmentToken.getLoginId())
                           && !requestObject.getBoolean("IS_NATIVE_APP")) {
                           String disclaimerStatus = requestObject.optString("Disclaimer");
                           if (!"update".equalsIgnoreCase(disclaimerStatus)) {
                              SelfServiceUtil.getUserDisclaimerDetails(responseObject);
                              responseObject.put("DISCLAIMER_POST_URL", "/ServletAPI/accounts/selfservice");
                              responseObject.put("SESSION_EXPIRY_TIME", pssProps.optString("SESSION_EXPIRY_TIME"));
                              int expiryTime = pssProps.optInt("SESSION_EXPIRY_TIME", 5);
                              session.setMaxInactiveInterval(MFAUtil.getBufferedSessionExpiryTime(expiryTime * 60));
                              if (pssProps.optBoolean("SHOW_DOMAIN_INFO")) {
                                 String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", enrollmentToken.getDomainName(), "DOMAIN_DISPLAY_NAME");
                                 responseObject.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
                              }

                              return;
                           }

                           UserUtil.updateUserDislaimerStatus(enrollmentToken.getLoginId(), true);
                        }

                        int bitValue = colValues.optInt("MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK", 0);
                        Boolean postVerificationEnrollment = (
                              bitValue
                                 & (
                                    pssProps.optString("OPERATION", null).equalsIgnoreCase("reset")
                                       ? MFAConfigurationHandler.MFAModule.RP.getBitValue()
                                       : MFAConfigurationHandler.MFAModule.UA.getBitValue()
                                 )
                           )
                           != 0;
                        if (postVerificationEnrollment && !requestObject.optBoolean("IS_MOBILE") && !requestObject.getBoolean("IS_NATIVE_APP")) {
                           EnrollmentHandler.reComputeEnrollmentToken(enrollmentToken, requestObject);
                           if (session.getAttribute("IS_GINA") != null && (Boolean)session.getAttribute("IS_GINA") && !enrollmentToken.isEnrolled()) {
                              String typeOfOS = null;
                              String version = null;
                              String moduleName = "";
                              String endpointName = "PRODUCT";
                              if (session.getAttribute("SSPR_LOGONAGENT_PROPS") != null) {
                                 JSONObject logonAgentProps = (JSONObject)session.getAttribute("SSPR_LOGONAGENT_PROPS");
                                 typeOfOS = logonAgentProps.optString("OS_TYPE", null);
                                 version = logonAgentProps.optString("VERSION", null);
                              }

                              if (pssProps.optString("OPERATION", null).equalsIgnoreCase("Reset")) {
                                 moduleName = "RESET_PASSWORD";
                              } else if (pssProps.optString("OPERATION", null).equalsIgnoreCase("UnLock")) {
                                 moduleName = "UNLOCK_ACCOUNT";
                              }

                              JSONArray productEnrollmentModules = requestObject.optJSONArray("ENROLL_MODULES");

                              for (int i = 0; i < productEnrollmentModules.length(); i++) {
                                 JSONObject productModule = productEnrollmentModules.getJSONObject(i);
                                 if (productModule.has("MODULE_ID")
                                    && productModule.optLong("MODULE_ID") != MFAUtil.getMFAAccessModuleId(moduleName, endpointName)) {
                                    MFAUtil.handleLogonAgentCompatibilityForEnrollmentModule(
                                       typeOfOS, version, SelfServiceHandler.SSPR_MFA_SUPPORTED_AUTHS_MAP, productModule
                                    );
                                 }
                              }

                              enrollmentToken.reComputeEnrollmentToken(requestObject);
                           }
                        }

                        if (enrollmentToken.containsEnrollableAuths()) {
                           enrollmentToken.setEnrollAllowed(true);
                           throw new RedirectException("/ServletAPI/accounts/enrollment");
                        }

                        if (pssProps.optBoolean("IS_WF_ENABLED") && !requestObject.getBoolean("IS_NATIVE_APP")) {
                           enrollmentToken.setEnrollAllowed(false);
                           Long captchaBitForSQA = MFAUtil.getDefaultCaptchaBitValues().getLong("SQA_AUTHENTICATOR");
                           if (requestObject.has("IS_WF_QUES_ANSWERED")) {
                              if (requestObject.has("WF_QN_ANS_DATA")) {
                                 String wfQnAnsStr = StringUtil.decodeURIComponent(requestObject.optString("WF_QN_ANS_DATA", ""));
                                 JSONObject wfQnAns = new JSONObject(ClientEncryptionHandler.getPlainText(wfQnAnsStr));
                                 requestObject = JSONUtil.appendJSON(requestObject, wfQnAns);
                              }

                              if ((pssProps.optLong("HIDE_CAPTCHA", 0L) & captchaBitForSQA) != 0L
                                 || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
                                 JSONObject status = new JSONObject();
                                 if (pssProps.optString("OPERATION", null).equalsIgnoreCase("Reset")) {
                                    status = WorkFlowRequestHandler.createPasswordResetRequest(pssProps, requestObject);
                                 } else if (pssProps.optString("OPERATION", null).equalsIgnoreCase("UnLock")) {
                                    status = WorkFlowRequestHandler.createUnlockAccountRequest(pssProps, requestObject);
                                 }

                                 responseObject.put("HIDE_HELP", ADSSPPersUtil.getSyMParameter("HIDE_DU_HELP"));
                                 responseObject.put("LOAD", "selfservice-components/result-page");
                                 responseObject.put("WELCOME_NAME", mfaUserProps.optString("WELCOME_NAME"));
                                 responseObject.put("DOMAIN_DISPLAY_NAME", mfaUserProps.optString("DOMAIN_DISPLAY_NAME"));
                                 responseObject.put("WF_STATUS", status);
                                 throw new ADSSPException("INVALIDATE_SESSION");
                              }
                           } else {
                              responseObject.put("LOAD", "selfservice-components/workflow-verification");
                           }

                           JSONArray workFlowQuestions = ADQuestionsHandler.getADQuestions();
                           JSONArray selectedQuestions = new JSONArray();

                           for (int ix = 0; ix < workFlowQuestions.length(); ix++) {
                              JSONObject question = workFlowQuestions.getJSONObject(ix);
                              if (ADQuestionsHandler.isADQuestionMappedInWF(question.optString("QUESTION_ID", null))) {
                                 question.put("IS_SELECTED", true);
                                 selectedQuestions.put(question);
                              }
                           }

                           responseObject.put("CAPTCHA", (pssProps.optLong("HIDE_CAPTCHA", 0L) & captchaBitForSQA) == 0L);
                           responseObject.put("WORKFLOW_QUESTIONS", selectedQuestions);
                           responseObject.put("SESSION_EXPIRY_TIME", pssProps.optString("SESSION_EXPIRY_TIME"));
                           int expiryTime = pssProps.optInt("SESSION_EXPIRY_TIME", 5);
                           session.setMaxInactiveInterval(MFAUtil.getBufferedSessionExpiryTime(expiryTime * 60));
                        } else if (!pssProps.optBoolean("IS_WF_ENABLED") || requestObject.getBoolean("IS_NATIVE_APP")) {
                           enrollmentToken.setEnrollAllowed(false);
                           if (pssProps.optString("OPERATION", null).equalsIgnoreCase("reset")) {
                              doResetPassword(requestObject, responseObject);
                           } else if (pssProps.optString("OPERATION", null).equalsIgnoreCase("unlock")) {
                              doUnlockAccount(requestObject, responseObject);
                           }
                        }
                     }
                  }
               } else {
                  responseObject.put("LOAD", "selfservice-components/user-verification");
               }

               doPostValidationChecks(pssProps, requestObject, responseObject);
            }
         }
      } catch (RedirectException var26) {
         throw var26;
      } catch (Exception var27) {
         if (!var27.getMessage().equalsIgnoreCase("REDIRECT_TO_MFA")
            && (!(var27 instanceof ADSSPException) || !"DEMO_RESTRICTION".equals(((ADSSPException)var27).getErrorCode()))) {
            Boolean isMobile = (Boolean)session.getAttribute("MOBILE_SITE");
            String logonAgentId = session.getAttribute("AUTHORIZED_LOGON_AGENT_ID") != null ? (String)session.getAttribute("AUTHORIZED_LOGON_AGENT_ID") : null;
            Boolean clearSession = !requestObject.optBoolean("IS_NATIVE_APP");
            invalidateSession(session, clearSession, new ArrayList<>(Arrays.asList("SSPR_LOGONAGENT_PROPS")));
            session = request.getSession();
            if (!StringUtil.isEmpty(logonAgentId)) {
               session.setAttribute("AUTHORIZED_LOGON_AGENT_ID", logonAgentId);
            }

            requestObject.put("SESSION", session);
            session.setAttribute("PSS_OPERATION", pssProps.optString("OPERATION"));
            session.setAttribute("MOBILE_SITE", isMobile != null ? isMobile : false);
            session.setAttribute("REDIRECT_HOME_URL", pssProps.optString("REDIRECT_HOME_URL"));
            if (!var27.getMessage().equalsIgnoreCase("INVALIDATE_SESSION")) {
               if (!requestObject.optBoolean("IS_MOBILE", false)
                  || !var27.getMessage().equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked_state")
                     && !var27.getMessage().equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")) {
                  if (pssProps.optBoolean("IS_FROM_LOGIN_PAGE") && !MobileUtil.isNativeApp(request)) {
                     session.setAttribute("PSS_ERROR", var27.getMessage());
                     responseObject.put("LOAD", "N/A");
                     responseObject.put("REPLACE_LOCATION", request.getContextPath() + "/authorization.do?action=authenticationFailed");
                  } else if (pssProps.optBoolean("IS_FROM_END_USER_PAGE") && !MobileUtil.isNativeApp(request)) {
                     session.setAttribute("PSS_ERROR", var27.getMessage());
                     session.setAttribute("showDomainUserLogin", "true");
                     responseObject.put("LOAD", "N/A");
                     responseObject.put(
                        "REPLACE_LOCATION",
                        request.getContextPath() + "/showLogin.cc?action=authenticationFailed&logoutFromSSO=true&isLoadResponseInParentFrame=true"
                     );
                  } else {
                     String eStatus = var27.getMessage();
                     if (MobileUtil.isNativeApp(request)
                        && !MobileUtil.isThisFeatureSupported(request, 173L, 167L)
                        && (
                           eStatus.equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked_state")
                              || eStatus.equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")
                        )) {
                        ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
                        eStatus = rb.getString(eStatus);
                     }

                     responseObject.put("eSTATUS", eStatus);
                     getPSSProps(requestObject, responseObject);
                     session.setAttribute("PSS_ERROR", eStatus);
                  }
               } else {
                  getPSSProps(requestObject, responseObject);
                  responseObject.put("eSTATUS", var27.getMessage());
                  session.setAttribute("PSS_ERROR", var27.getMessage());
                  session.setAttribute("showDomainUserLogin", pssProps.optBoolean("IS_FROM_END_USER_PAGE") ? "true" : "false");
               }
            }

            if (responseObject.optString("LOAD").equals("selfservice-components/user-verification")) {
               Boolean isClientEncryptionEnabled = ClientEncryptionHandler.isEnabled(true);
               responseObject.put("PII_CLIENT_ENCRYPTION_ENABLED", isClientEncryptionEnabled);
               if (isClientEncryptionEnabled) {
                  responseObject.put("PII_CLIENT_ENCRYPTION_PUBLIC_KEY", ClientEncryptionHandler.getPublicKey());
                  responseObject.put("PII_CLIENT_ENCRYPTION_AES_KEY", ClientEncryptionHandler.getAESSecretKey());
                  return;
               }
            }
         } else {
            throw var27;
         }
      } finally {
         if (session.getAttribute("PSS_OPERATION") != null) {
            responseObject.put("OPERATION", session.getAttribute("PSS_OPERATION").toString().toLowerCase());
         }
      }
   }

   public static void invalidateSession(HttpSession session, boolean clearSession, ArrayList excludedParams) {
      String requestId = MFAUtil.getRequestIdFromSession(session);
      if (requestId != null) {
         SSPMobileAppAuthenticator.deleteRequest(requestId);
      }

      if (clearSession) {
         if (excludedParams != null && !excludedParams.isEmpty()) {
            Enumeration<String> attributeNames = session.getAttributeNames();

            while (attributeNames.hasMoreElements()) {
               String key = attributeNames.nextElement();
               if (!excludedParams.contains(key)) {
                  session.removeAttribute(key);
               }
            }
         } else {
            AuthTokenHandler.invalidateAuthToken(session);
            session.invalidate();
         }
      }
   }

   public static void doPreValidationChecks(JSONObject props, JSONObject requestObject, JSONObject responseObject) throws Exception {
      if (props.optBoolean("HIDE_CAPTCHA_EUL", false)
         && !props.optBoolean("CAPTCHA_EUL_VERIFIED", false)
         && !SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
         getPSSProps(requestObject, responseObject);
         throw new ADSSPException(responseObject.optString("eSTATUS"));
      } else {
         if (!props.optBoolean("IS_VALID_USER", false)) {
            String domainUserName = requestObject.optString("DOMAIN_USER_NAME");
            String domainName = DomainTokenRegistry.getDomainNameForToken(requestObject.optString("SELECTED_DOMAIN"));
            if (domainUserName.length() > 0) {
               try {
                  if (validateUser(domainUserName, domainName, props.optString("OPERATION", null), props, requestObject)) {
                     props.put("IS_VALID_USER", true);
                     props.put("CAPTCHA_EUL_VERIFIED", true);
                  }
               } catch (Exception var9) {
                  boolean isUserNamePreventionEnabled = ADSSPPersUtil.isUserEnumerationEnabled();
                  boolean isAdvancedEnumerationEnabled = isUserNamePreventionEnabled && ADSSPPersUtil.isUserEnumerationForced();
                  String errMsg = var9.getMessage();
                  if (!errMsg.equalsIgnoreCase("adssp.account.common.invalid.user") || !isUserNamePreventionEnabled) {
                     if ((!RESTRICTED_ACCESS_ALERT_MSGS.contains(errMsg) || !isUserNamePreventionEnabled || !isAdvancedEnumerationEnabled)
                        && !"adssp.account.common.invalid.user".equalsIgnoreCase(errMsg)) {
                        throw var9;
                     }

                     throw new ADSSPException("adssp.reset_unlock.accounts.username.error_invalid_not_enrolled");
                  }

                  props.put("isUserNamePreventionEnabled", true);
                  props.put("CAPTCHA_EUL_VERIFIED", true);
                  MFAController.constructMFAPropsForInvalidUser(requestObject);
               }
            }
         }
      }
   }

   public static void doPostValidationChecks(JSONObject props, JSONObject requestObject, JSONObject responseObject) throws Exception {
      if (props.optBoolean("IS_VALID_USER", false)) {
         String domainName = props.optString("DOMAIN_NAME", null);
         responseObject.put("DOMAIN_USER_NAME", props.optString("DOMAIN_USER_NAME", null));
         if (props.optBoolean("SHOW_DOMAIN_INFO")) {
            String domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
            responseObject.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
         }
      }
   }

   public static boolean validateUser(String userName, String domainName, String operation, JSONObject props, JSONObject requestObject) throws Exception {
      String errorMessage = "";
      String requestedDomainName = domainName;
      String inputUserName = userName;
      String inputDomainName = domainName;

      boolean var28;
      try {
         Long policyId = null;
         Hashtable names = com.adventnet.sym.adsm.common.server.util.UserUtil.getUserNameAndDomainName(userName, domainName);
         userName = (String)names.get("userName");
         domainName = (String)names.get("domainName");
         domainName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_NAME");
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
            domainName = "";
            errorMessage = "adssp.reset_unlock.accounts.multiple_acc_matched";
            throw new ADSSPException("adssp.reset_unlock.accounts.multiple_acc_matched");
         }

         if (userDNList == null || userDNList.size() <= 0 || userNameList == null || userNameList.size() <= 0) {
            if (userPro.containsKey("ERR_CODE")) {
               String errVal = (String)userPro.get("ERR_CODE");
               if (errVal.equals("8007052e")) {
                  errorMessage = "adssp.custom.error.text_service_acc_expired";
               } else {
                  errorMessage = (String)userPro.get("ERR_MSG");
                  if (errorMessage.equals("adssp.error.native.domainutil.servers_not_operational")) {
                     errorMessage = "adssp.custom.error.text.servers_not_operational";
                     return false;
                  }
               }

               return false;
            } else {
               errorMessage = "adssp.account.common.invalid.user";
               return false;
            }
         }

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

         JSONObject hash = PolicyHandler.checkUserPermission(domainName, userDN, userGroups);
         if (!(Boolean)hash.get("status")) {
            errorMessage = "adssp.reset_unlock.accounts.rp_ua.permission_denied_contact_admin";
            return false;
         }

         policyId = (Long)hash.get("policyId");
         JSONObject polDetails = PolicyHandler.getPolicyConfigProps(policyId);
         Boolean isRPAllowed = polDetails.getBoolean("RESET_PASSWORD");
         Boolean isUAAllowed = polDetails.getBoolean("UNLOCK_ACCOUNT");
         if ((!operation.equals("reset") || !isRPAllowed) && (!operation.equals("unlock") || !isUAAllowed)) {
            errorMessage = "adssp.reset_unlock.accounts.rp_ua.permission_denied_contact_admin";
            return false;
         }

         String isRetryEnabled = MFAUtil.getRequiredPCValue(policyId, "ENABLE_RETRY", "SSPSecurity");
         props.put("IS_RETRY_ENABLED", isRetryEnabled);
         Long loginId = 0L;
         Boolean isWFEnabled = WorkflowConfigHandler.isWorkflowConfigured(policyId, "adssp.config.admin_tools.helpdesk.action_reset_pwd_unlock_account");
         props.put("IS_WF_ENABLED", isWFEnabled.toString());
         if (isWFEnabled && ADSSPUserHandler.getLoginId(userName, domainName) == null) {
            loginId = ADSSPUserHandler.addDomainUser(userName, domainName);
         }

         DataObject accountDO = ADAuthHandler.getAccountDO(userName, domainName, "System");

         try {
            ADSAuthenticatorUtil.isValidAccount(accountDO);
         } catch (LoginException var39) {
            if (var39.getMessage().equals("ads.login.authentication_error_user_is_disabled")) {
               throw new ADSSPException(var39.getMessage());
            }
         }

         if (accountDO != null && !accountDO.isEmpty()) {
            Row row = accountDO.getRow("AaaLogin");
            loginId = (Long)row.get("LOGIN_ID");
         }

         if (loginId == null) {
            return false;
         }

         if (loginId == 0L) {
            LicenseUtil.isSSPRUserCountExceeded();
         }

         String objectGUID = UserUtil.getReqUserAttribute(userName, domainName, "OBJECT_GUID");
         if (PolicyHandler.isUserRestricted(objectGUID)) {
            errorMessage = "adssp.common.error.permission_denied_restrict";
            return false;
         }

         try {
            EnrollmentToken productEnrollmentToken = EnrollmentHandler.getProductEnrollmentToken(loginId, userName, domainName, policyId, requestObject);
            if (loginId == 0L) {
               loginId = productEnrollmentToken.getLoginId();
            }

            requestObject.put("PRODUCT_ENROLLMENT_TOKEN", productEnrollmentToken);
         } catch (Exception var38) {
            var38.printStackTrace();
         }

         Boolean isBlocked = false;
         if (loginId != 0L) {
            isBlocked = MFAUtil.isUserBlocked(policyId, loginId);
         }

         if (isBlocked) {
            throw new ADSSPException("adssp.security.que.rp.ua.page.account.blocked_state");
         }

         if (UserUtil.isPSSLimitExceeded(userName, domainName, operation, policyId)) {
            errorMessage = operation.equals("reset") ? "adssp.common.error.reset_password_limit_exceed" : "adssp.common.error.unlock_account_limit_exceed";
            return false;
         }

         fillUserIds(props, domainName, userName);
         props.put("POLICY_ID", policyId);
         props.put("DOMAIN_USER_NAME", userName);
         props.put("DOMAIN_NAME", domainName);
         props.put("LOGIN_ID", loginId);
         props.put("USER_DN", userDN);
         fillSecurityFeatures(policyId, props, requestObject, operation);
         constructMFAEnrollmentToken(props, requestObject, operation);
         LicenseUtil.consumeSSPRLicenseIfNot(loginId);
         var28 = true;
      } catch (Exception var40) {
         errorMessage = var40.getMessage();
         return false;
      } finally {
         if (StringUtil.isEmpty(domainName)) {
            if (StringUtil.isEmpty(requestedDomainName)) {
               Hashtable userData = UserUtil.getLogonNameFromUPN(userName);
               if (!StringUtil.isEmpty((String)userData.get("domainName"))) {
                  userName = (String)userData.get("userName");
                  domainName = (String)userData.get("domainName");
               }
            } else {
               domainName = requestedDomainName;
            }
         }

         String auditType = operation.equals("reset")
            ? "adssp.reports.audit_report.user_attempts.type_reset_password"
            : (operation.equals("unlock") ? "adssp.reports.audit_report.user_attempts.type_unlock_account" : "");
         Long policyIdx = requestObject.opt("SESSION") != null ? (Long)((HttpSession)requestObject.opt("SESSION")).getAttribute("POLICY_ID") : null;
         AuditAPI.getInstance()
            .addUserAttemptsAuditLog(
               requestObject.optString("IP_ADDRESS", null),
               SelfServiceUtil.getSSPAccessMode(requestObject),
               "".equals(userName) ? inputUserName : userName,
               "".equals(domainName) ? inputDomainName : domainName,
               auditType,
               errorMessage,
               -1,
               policyIdx
            );
         if (errorMessage != null && !errorMessage.isEmpty()) {
            throw new ADSSPException(errorMessage);
         }
      }

      return var28;
   }

   private static void fillUserIds(JSONObject props, String domainName, String loginName) {
      try {
         String sId = null;
         String guid = null;
         String tableName = DomainUtil.getDomainUserTableName(domainName);
         Criteria c = new Criteria(new Column(tableName, "SAM_ACCOUNT_NAME"), loginName, 0);
         DataObject obj = CommonUtil.getPersistence().get(tableName, c);
         if (obj.isEmpty()) {
            String[] attrList = new String[]{"distinguishedName", "objectSID", "objectGUID"};
            Properties p = UserUtil.getUserObjectDetails(loginName, domainName, attrList);
            if (p != null) {
               sId = (String)p.get("objectSID");
               guid = (String)p.get("objectGUID");
            }
         } else {
            Row r = obj.getFirstRow(tableName);
            if (r != null) {
               sId = (String)r.get("SID_STRING");
               guid = (String)r.get("OBJECT_GUID");
            }
         }

         props.put("OBJECT_SID", sId);
         props.put("OBJECT_GUID", guid);
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static JSONObject getUserDetails(JSONObject pssProps) {
      JSONObject userDetails = new JSONObject();

      try {
         userDetails.put("LOGIN_ID", pssProps.getLong("LOGIN_ID"));
         userDetails.put("LOGON_NAME", pssProps.optString("DOMAIN_USER_NAME", null));
         userDetails.put("DOMAIN_NAME", pssProps.optString("DOMAIN_NAME", null));
         IDMAPIFactory.getInstance();
         userDetails.put("DIRECTORY_TYPE_ID", IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId());
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return userDetails;
   }

   private static void fillSecurityFeatures(Long policyId, JSONObject props, JSONObject requestObject, String operation) {
      try {
         HttpSession session = (HttpSession)requestObject.get("SESSION");
         JSONArray colNames = new JSONArray();
         colNames.put("HIDE_ANSWER");
         colNames.put("HIDE_CAPTCHA");
         colNames.put("HIDE_CAPTCHA_SELFSERVICE");
         colNames.put("SEND_AUTO_GEN_PWD");
         if (operation.equalsIgnoreCase("reset")) {
            colNames.put("RP_SESSION_EXPIRY_TIME");
            colNames.put("RP_SESSION_EXPIRY");
         } else if (operation.equalsIgnoreCase("unlock")) {
            colNames.put("UA_SESSION_EXPIRY_TIME");
            colNames.put("UA_SESSION_EXPIRY");
         }

         JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         String confirmAns = (String)colValues.get("HIDE_ANSWER");
         props.put("CONFIRM_ANS", confirmAns);
         props.put("HIDE_CAPTCHA", colValues.get("HIDE_CAPTCHA"));
         props.put("HIDE_CAPTCHA_SELFSERVICE", colValues.get("HIDE_CAPTCHA_SELFSERVICE"));
         props.put("SEND_AUTO_GEN_PWD", colValues.get("SEND_AUTO_GEN_PWD"));
         String sesExpTime = "";
         if (operation.equalsIgnoreCase("reset")) {
            sesExpTime = colValues.get("RP_SESSION_EXPIRY").equals("1") ? (String)colValues.get("RP_SESSION_EXPIRY_TIME") : "-1";
         } else if (operation.equalsIgnoreCase("unlock")) {
            sesExpTime = colValues.get("UA_SESSION_EXPIRY").equals("1") ? (String)colValues.get("UA_SESSION_EXPIRY_TIME") : "-1";
         }

         props.put("SESSION_EXPIRY_TIME", sesExpTime);
         if (!sesExpTime.equals("-1")) {
            int time = Integer.parseInt(sesExpTime) * 60 + 10;
            session.setMaxInactiveInterval(time);
         }

         JSONObject json = MFAAdvancedConfigHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
         props.put("RP_MAIL_SECURE_LINK", json.get("RP_MAIL_SECURE_LINK"));
         props.put("UA_MAIL_SECURE_LINK", json.get("UA_MAIL_SECURE_LINK"));
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static boolean checkForAutoGenPwd(JSONObject props, JSONObject request, JSONObject result) {
      try {
         String operation = props.optString("OPERATION", null);
         Long policyId = props.getLong("POLICY_ID");
         long loginId = props.getLong("LOGIN_ID");
         String sendAutoGenPwd = props.optString("SEND_AUTO_GEN_PWD", null);
         if (operation.equals("reset") && sendAutoGenPwd.equals("1")) {
            String status = SelfServiceUtil.sendAutoGenPwd(request, props, result);
            MFAUtil.resetBlockCount(policyId, loginId);
            if (status.equalsIgnoreCase("success")) {
               return true;
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return false;
   }

   private static void doResetPassword(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      JSONObject pssProps = (JSONObject)session.getAttribute("PSS_PROPS");
      if (session.getAttribute("MOBILE_SITE") != null && (Boolean)session.getAttribute("MOBILE_SITE") || requestObject.getBoolean("IS_NATIVE_APP")) {
         responseObject.put("DOMAIN_NAME", pssProps.optString("DOMAIN_NAME"));
         responseObject.put("SHOW_DOMAIN_INFO", pssProps.optBoolean("SHOW_DOMAIN_INFO"));
      }

      Long captchaBitValueForRP = PasswordSelfServiceConstants.RESET_PAGE_CAPTCHA_VALUE;
      JSONObject result = new JSONObject();
      responseObject.put("DOMAIN_USER_NAME", pssProps.optString("DOMAIN_USER_NAME", null));
      if (checkForAutoGenPwd(pssProps, requestObject, result)) {
         if (!result.optString("status", null).equals("error")) {
            SecureLinkHandler.clearSecureLink(pssProps);
         }

         setResultPageResponse(result, pssProps, requestObject, responseObject);
         if (result.optString("DISPLAY_MESSAGE").length() > 0) {
            responseObject.put("DISPLAY_MESSAGE", result.optString("DISPLAY_MESSAGE"));
         }

         if (!result.optString("status", null).equals("error")
            || !pssProps.optString("OPERATION", null).equalsIgnoreCase("reset")
            || !pssProps.optString("IS_RETRY_ENABLED", null).equals("1")) {
            throw new ADSSPException("INVALIDATE_SESSION");
         }
      } else if (requestObject.has("NEW_PASSWORD")
         && ((pssProps.optLong("HIDE_CAPTCHA_SELFSERVICE", 0L) & captchaBitValueForRP) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject))
         )
       {
         PasswordSelfServiceResult.doAction(requestObject, result, pssProps);
         if (result.optString("status", null).equals("error") && pssProps.optString("IS_RETRY_ENABLED", null).equals("1")) {
            pssProps.put("OPERATION_FAILED", "true");
         }

         if (!result.optString("status", null).equals("error")) {
            SecureLinkHandler.clearSecureLink(pssProps);
         }

         setResultPageResponse(result, pssProps, requestObject, responseObject);
         String domainName = pssProps.optString("DOMAIN_NAME");
         Long cacheUpdateTypeBit = VPNSettingsHandler.getCacheUpdateTypeBit(domainName);
         boolean isCCUEnabled = cacheUpdateTypeBit != null;
         if (responseObject.optJSONArray("SUCCEEDED_ACCOUNTS").length() > 0 && isCCUEnabled) {
            logger.log(Level.INFO, "PasswordSelfServiceController :: doResetPassword : Adding Cache update Config in Response Starts");
            String logonAgentId = session.getAttribute("AUTHORIZED_LOGON_AGENT_ID") != null ? (String)session.getAttribute("AUTHORIZED_LOGON_AGENT_ID") : null;
            String agentSecretKey = null;
            if (!StringUtil.isEmpty(logonAgentId)) {
               agentSecretKey = LogonAgentUtils.getAccessKey(logonAgentId);
            }

            session.removeAttribute("AUTHORIZED_LOGON_AGENT_ID");
            setCacheUpdateParamsInResponse(cacheUpdateTypeBit, domainName, agentSecretKey, responseObject);
         }

         responseObject.put("IS_CCU_ENABLED", isCCUEnabled);
         if (!result.optString("status", null).equals("error") || !pssProps.optString("IS_RETRY_ENABLED", null).equals("1")) {
            throw new ADSSPException("INVALIDATE_SESSION");
         }

         responseObject.put("IS_RETRY_ENABLED", pssProps.optString("IS_RETRY_ENABLED").equals("1"));
         responseObject.put(
            "IS_RESET_LIMIT_EXCEEDED",
            SelfServiceHandler.isPSSLimitExceeded(
               pssProps.optString("DOMAIN_USER_NAME", null), pssProps.optString("DOMAIN_NAME", null), "reset", pssProps.optLong("POLICY_ID")
            )
         );
      } else {
         pssProps.put("SEND_AUTO_GEN_PWD", "0");
         pssProps.remove("OPERATION_FAILED");
         JSONArray cols = new JSONArray();
         cols.put("HIDE_LINK_ACCOUNTS");
         cols.put("MAKE_AD_OPTIONAL");
         cols.put("DESELECT_PWD_SYNC_BY_DEFAULT");
         JSONObject vals = MFAUtil.getRequiredPCValues(pssProps.getLong("POLICY_ID"), cols, "SSPPolicyGeneral");
         String isADOptional = vals.optString("MAKE_AD_OPTIONAL", "0");
         String oldPassword = requestObject.optString("OLD_PASSWORD", "");
         String newPassword = requestObject.optString("NEW_PASSWORD", "");
         String confirmPassword = ClientEncryptionHandler.getPlainText(requestObject.optString("confirmPassword", ""), false);
         if (!requestObject.optBoolean("IS_NATIVE_APP")) {
            responseObject.put("CAPTCHA", (pssProps.optLong("HIDE_CAPTCHA_SELFSERVICE") & captchaBitValueForRP) == 0L);
            responseObject.put("OLD_PWD", oldPassword);
            responseObject.put("NEW_PWD", newPassword);
            responseObject.put("CONFIRM_PWD", confirmPassword);
            responseObject.put("ENABLE_AUDIO_CAPTCHA", pssProps.optBoolean("ENABLE_AUDIO_CAPTCHA"));
            responseObject.put(
               "DOMAIN_PASSWORD_POLICY",
               SelfServiceUtil.getPwdPolicy(requestObject, pssProps.optString("DOMAIN_USER_NAME", null), pssProps.optString("DOMAIN_NAME", null))
            );
            responseObject.put(
               "PASSWORD_PROPS",
               SelfServiceUtil.getPasswordProperties(
                  pssProps.optString("DOMAIN_USER_NAME", null), pssProps.optString("DOMAIN_NAME", null), pssProps.getLong("POLICY_ID"), requestObject
               )
            );
         } else {
            responseObject.put(
               "PASSWORD_PROPERTIES",
               ADSSPAPIUtil.getPasswordProperties(
                  pssProps.optString("DOMAIN_USER_NAME"), pssProps.optString("DOMAIN_NAME"), pssProps.optLong("POLICY_ID"), requestObject
               )
            );
            responseObject.put(
               "PASSWORD_POLICY",
               PSSUtil.getPasswordPolicy(pssProps.optString("DOMAIN_NAME"), pssProps.optLong("LOGIN_ID"), pssProps.optString("DOMAIN_USER_NAME"), requestObject)
            );
            responseObject.put("USERNAME", pssProps.optString("DOMAIN_USER_NAME"));
            if (requestObject.has("SEND_LOGIN_ID") && requestObject.optBoolean("SEND_LOGIN_ID")) {
               responseObject.put("LOGIN_ID", 0L);
            }

            SecurityHandler.setEncryptionKeyDetails(session, responseObject);
         }

         responseObject.put("SESSION_EXPIRY_TIME", pssProps.optString("SESSION_EXPIRY_TIME"));
         int expiryTime = pssProps.optInt("SESSION_EXPIRY_TIME", 5);
         session.setMaxInactiveInterval(MFAUtil.getBufferedSessionExpiryTime(expiryTime * 60));
         responseObject.put(
            "ACCOUNTS_LIST",
            SelfServiceUtil.getMatchedAccountsList(
               IDMEntityMappedAppsHandler.getMappedUserAccounts(pssProps.getLong("POLICY_ID"), getUserDetails(pssProps), pssProps.optString("OPERATION", null)),
               ResourceBundleMgr.getInstance().getBundle(requestObject)
            )
         );
         responseObject.put("HIDE_LINK_ACCOUNTS", vals.optString("HIDE_LINK_ACCOUNTS", "0"));
         JSONObject passSyncAccountsLists = new JSONObject().put("ACCOUNTS_LIST", responseObject.get("ACCOUNTS_LIST"));
         session.setAttribute("ACCOUNTS_LIST", passSyncAccountsLists);
         responseObject.put("MAKE_AD_OPTIONAL", isADOptional);
         responseObject.put("DESELECT_PWD_SYNC_BY_DEFAULT", vals.optString("DESELECT_PWD_SYNC_BY_DEFAULT", "0"));
         responseObject.put("LOAD", "selfservice-components/reset-password");
         responseObject.put("POLICY_ID", pssProps.getLong("POLICY_ID"));
      }
   }

   private static void doUnlockAccount(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.get("SESSION");
      JSONObject pssProps = (JSONObject)session.getAttribute("PSS_PROPS");
      if (session.getAttribute("MOBILE_SITE") != null && (Boolean)session.getAttribute("MOBILE_SITE") || requestObject.getBoolean("IS_NATIVE_APP")) {
         responseObject.put("DOMAIN_NAME", pssProps.optString("DOMAIN_NAME"));
         responseObject.put("SHOW_DOMAIN_INFO", pssProps.optBoolean("SHOW_DOMAIN_INFO"));
      }

      Long captchaBitValueForUA = PasswordSelfServiceConstants.UNLOCK_PAGE_CAPTCHA_VALUE;
      JSONObject result = new JSONObject();
      responseObject.put("DOMAIN_USER_NAME", pssProps.optString("DOMAIN_USER_NAME", null));
      if (!requestObject.has("unlock")
         || (pssProps.optLong("HIDE_CAPTCHA_SELFSERVICE", 0L) & captchaBitValueForUA) == 0L && !SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
         JSONArray cols = new JSONArray();
         cols.put("HIDE_LINK_ACCOUNTS");
         cols.put("MAKE_AD_OPTIONAL");
         cols.put("DESELECT_PWD_SYNC_BY_DEFAULT");
         JSONObject vals = MFAUtil.getRequiredPCValues(pssProps.getLong("POLICY_ID"), cols, "SSPPolicyGeneral");
         String isADOptional = vals.optString("MAKE_AD_OPTIONAL", "0");
         responseObject.put("CAPTCHA", (pssProps.optLong("HIDE_CAPTCHA_SELFSERVICE") & captchaBitValueForUA) == 0L);
         responseObject.put("ENABLE_AUDIO_CAPTCHA", pssProps.optBoolean("ENABLE_AUDIO_CAPTCHA"));
         responseObject.put("SESSION_EXPIRY_TIME", pssProps.optString("SESSION_EXPIRY_TIME"));
         int expiryTime = pssProps.optInt("SESSION_EXPIRY_TIME", 5);
         session.setMaxInactiveInterval(MFAUtil.getBufferedSessionExpiryTime(expiryTime * 60));
         responseObject.put(
            "ACCOUNTS_LIST",
            SelfServiceUtil.getMatchedAccountsList(
               IDMEntityMappedAppsHandler.getMappedUserAccounts(pssProps.getLong("POLICY_ID"), getUserDetails(pssProps), pssProps.optString("OPERATION", null)),
               ResourceBundleMgr.getInstance().getBundle(requestObject)
            )
         );
         responseObject.put("HIDE_LINK_ACCOUNTS", vals.optString("HIDE_LINK_ACCOUNTS", "0"));
         responseObject.put("MAKE_AD_OPTIONAL", isADOptional);
         responseObject.put("DESELECT_PWD_SYNC_BY_DEFAULT", vals.optString("DESELECT_PWD_SYNC_BY_DEFAULT", "0"));
         responseObject.put("LOAD", "selfservice-components/unlock-account");
         responseObject.put("POLICY_ID", pssProps.getLong("POLICY_ID"));
      } else {
         PasswordSelfServiceResult.doAction(requestObject, result, pssProps);
         if (result.optString("status", null).equals("error")
            && pssProps.optString("OPERATION", null).equalsIgnoreCase("reset")
            && pssProps.optString("IS_RETRY_ENABLED", null).equals("1")) {
            pssProps.put("OPERATION_FAILED", "true");
         }

         if (!result.optString("status", null).equals("error")) {
            SecureLinkHandler.clearSecureLink(pssProps);
         }

         setResultPageResponse(result, pssProps, requestObject, responseObject);
         throw new ADSSPException("INVALIDATE_SESSION");
      }
   }

   public static void setResultPageResponse(JSONObject result, JSONObject pssProps, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject status = result.getJSONObject("STATUS");
      JSONObject notifySTATUS = status.optJSONObject("notifyStatus");
      JSONArray rpStatus = status.optJSONArray("STATUS");
      JSONArray succeededAccounts = new JSONArray();
      JSONArray failedAccounts = new JSONArray();
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      String domainName = pssProps.optString("DOMAIN_NAME", null);
      String domainDisplayName = null;
      if (rpStatus != null) {
         new JSONObject();

         for (int i = 0; i < rpStatus.length(); i++) {
            JSONObject statusDetail = rpStatus.getJSONObject(i);
            Iterator it = statusDetail.keys();

            while (it.hasNext()) {
               String provider = (String)it.next();
               JSONObject providerDetails = statusDetail.getJSONObject(provider);
               JSONObject tmp = new JSONObject();
               if (providerDetails.has("HOST_NAME")) {
                  tmp.put("DOMAIN_DISPLAY_NAME", providerDetails.optString("HOST_NAME", null));
               } else if (providerDetails.has("HOST_DISPLAY_NAME")) {
                  tmp.put("DOMAIN_DISPLAY_NAME", providerDetails.optString("HOST_DISPLAY_NAME", null));
               } else if (pssProps.optBoolean("SHOW_DOMAIN_INFO")) {
                  domainDisplayName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
                  tmp.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
               }

               if (providerDetails.has("DOMAIN_USER_NAME")) {
                  tmp.put("DOMAIN_USER_NAME", providerDetails.optString("DOMAIN_USER_NAME", null));
               } else {
                  tmp.put("DOMAIN_USER_NAME", pssProps.optString("DOMAIN_USER_NAME", null));
               }

               tmp.put("DISPLAY_MESSAGE", providerDetails.optString("DISPLAY_MESSAGE", null));
               tmp.put("SOURCE", tmp.optString("DOMAIN_DISPLAY_NAME", null));
               if (providerDetails.has("eSTATUS")) {
                  failedAccounts.put(tmp);
                  if (provider.equalsIgnoreCase(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"))
                     && tmp.optString("DISPLAY_MESSAGE", null).equalsIgnoreCase("adssp.error.native.reset.password_policy")) {
                     tmp.put(
                        "DOMAIN_PASSWORD_POLICY",
                        SelfServiceUtil.getPwdPolicy(requestObject, pssProps.optString("DOMAIN_USER_NAME", null), pssProps.optString("DOMAIN_NAME", null))
                     );
                  }
               } else {
                  succeededAccounts.put(tmp);
               }
            }
         }
      }

      boolean showLimitedSSResult = Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("SHOW_LIMITED_SS_RESULT"));
      responseObject.put("SHOW_LIMITED_SS_RESULT", showLimitedSSResult);
      if (showLimitedSSResult) {
         boolean isAndroid = requestObject.optString("MOBILE_PROVIDER").equals("NApp_Android");
         if (!succeededAccounts.isEmpty()) {
            JSONArray succeededAccountsCopy = new JSONArray()
               .put(
                  succeededAccounts.getJSONObject(0)
                     .put(
                        "DISPLAY_MESSAGE",
                        pssProps.optString("OPERATION", null).equalsIgnoreCase("reset")
                           ? rb.getString("adssp.domain_user.reset_pwd.successful_limited_title")
                           : rb.getString("adssp.domain_user.unlock_acc.successful_limited_title")
                     )
               );
            if (requestObject.optBoolean("IS_NATIVE_APP") && !isAndroid) {
               succeededAccountsCopy.getJSONObject(0).put("SOURCE", "");
            }

            responseObject.put("FAILED_ACCOUNTS", new JSONArray());
            responseObject.put("SUCCEEDED_ACCOUNTS", succeededAccountsCopy);
         } else {
            JSONArray failedAccountsCopy = new JSONArray()
               .put(
                  failedAccounts.getJSONObject(0)
                     .put(
                        "DISPLAY_MESSAGE",
                        pssProps.optString("OPERATION", null).equalsIgnoreCase("reset")
                           ? rb.getString("adssp.domain_user.reset_pwd.failure_limited_title")
                           : rb.getString("adssp.domain_user.unlock_acc.failure_limited_title")
                     )
               );
            if (requestObject.optBoolean("IS_NATIVE_APP") && !isAndroid) {
               failedAccountsCopy.getJSONObject(0).put("SOURCE", "");
            }

            responseObject.put("SUCCEEDED_ACCOUNTS", new JSONArray());
            responseObject.put("FAILED_ACCOUNTS", failedAccountsCopy);
         }
      } else {
         responseObject.put("SUCCEEDED_ACCOUNTS", succeededAccounts);
         responseObject.put("FAILED_ACCOUNTS", failedAccounts);
      }

      if (status.has("AUTH_TOKEN")) {
         responseObject.put("AUTH_TOKEN", status.optString("AUTH_TOKEN"));
      }

      responseObject.put("HIDE_HELP", ADSSPPersUtil.getSyMParameter("HIDE_DU_HELP"));
      responseObject.put("LOAD", "selfservice-components/result-page");
      if (pssProps.optBoolean("SHOW_DOMAIN_INFO")) {
         responseObject.put("DOMAIN_DISPLAY_NAME", domainDisplayName);
      }
   }

   private static void constructMFAEnrollmentToken(JSONObject pssProps, JSONObject requestObject, String operation) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONArray enrollmentModules = new JSONArray();
      JSONArray productEnrollmentModules = new JSONArray(requestObject.optJSONArray("ENROLL_MODULES"));
      JSONObject enrollmodule = new JSONObject();
      String moduleName = "";
      String endpointName = "PRODUCT";
      String sspModuleFactor = "";
      String enrollDuringModule = "";
      String typeOfOS = null;
      String version = null;
      if (operation.equalsIgnoreCase("reset")) {
         moduleName = "RESET_PASSWORD";
         sspModuleFactor = "RP_MFA_NO_OF_FACTORS";
         enrollDuringModule = "ENROLL_DURING_RP";
      } else if (operation.equalsIgnoreCase("unlock")) {
         moduleName = "UNLOCK_ACCOUNT";
         sspModuleFactor = "UA_MFA_NO_OF_FACTORS";
         enrollDuringModule = "ENROLL_DURING_UA";
      }

      JSONArray mfaAuthDetails = MFAConfigurationHandler.getIdentityDetails(pssProps.getLong("POLICY_ID"), requestObject, false, moduleName, endpointName, true);
      int noOfFactors = MFAUtil.getRequiredPCValues(pssProps.getLong("POLICY_ID"), new JSONArray().put(sspModuleFactor), "SSPSecurity").optInt(sspModuleFactor);
      if (noOfFactors == 0) {
         noOfFactors = 1;
      }

      enrollmodule.put("MODULE_ID", MFAUtil.getMFAAccessModuleId(moduleName, endpointName));
      enrollmodule.put("NO_OF_FACTORS", noOfFactors);
      enrollmodule.put("AUTH_DETAILS", mfaAuthDetails);
      if (session.getAttribute("IS_GINA") != null && (Boolean)session.getAttribute("IS_GINA")) {
         if (session.getAttribute("SSPR_LOGONAGENT_PROPS") != null) {
            JSONObject logonAgentProps = (JSONObject)session.getAttribute("SSPR_LOGONAGENT_PROPS");
            typeOfOS = logonAgentProps.optString("OS_TYPE", null);
            version = logonAgentProps.optString("VERSION", null);
         }

         MFAUtil.handleLogonAgentCompatibilityForEnrollmentModule(typeOfOS, version, SelfServiceHandler.SSPR_MFA_SUPPORTED_AUTHS_MAP, enrollmodule);
      }

      enrollmentModules.put(enrollmodule);
      requestObject.put("ENROLL_MODULES", enrollmentModules);
      requestObject.put("UNSUPPORTED_ENROLL_METHODS", Arrays.asList(MFAConfigurationHandler.UNSUPPORTED_MFA_ENROLL_METHODS));
      requestObject.put("RESPONSE_API", "/ServletAPI/accounts/selfservice");
      String userName = pssProps.optString("DOMAIN_USER_NAME", null);
      String domainName = pssProps.optString("DOMAIN_NAME", null);
      EnrollmentToken enrollmentToken = new EnrollmentToken(pssProps.getLong("LOGIN_ID"), pssProps.getLong("POLICY_ID"), userName, domainName, requestObject);
      JSONObject colValues = MFAUtil.getRequiredPCValues(
         enrollmentToken.getPolicyId(),
         new JSONArray(
            new Object[]{"ENROLL_DURING_RP", "ENROLL_DURING_UA", "SHOW_DOMAIN_INFO", "SKIP_CHOOSE_RECIPIENT", "MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK"}
         ),
         "SSPSecurity"
      );
      boolean enrollDuringPSS = colValues.optString(enrollDuringModule).equals("1");
      pssProps.put("SHOW_DOMAIN_INFO", colValues.optString("SHOW_DOMAIN_INFO").equals("1"));
      boolean isADSQAEnrolled = enrollmentToken.getEnrolledAuths().contains(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID)
         && enrollmentToken.getEnrolledAuths().size() == 1;
      if (enrollmentToken.isEnrolled() || enrollmentToken.isPartiallyEnrolled() && enrollmentToken.isAbleToEnroll() && enrollDuringPSS && !isADSQAEnrolled) {
         JSONObject mfaClientProps = new JSONObject();
         pssProps.put("LOGIN_ID", enrollmentToken.getLoginId());
         if (!enrollmentToken.isEnrolled()) {
            pssProps.put("IS_PARTIAL_ENROLLMENT", true);
         }

         if (operation.equalsIgnoreCase("reset")) {
            String var10000 = "adssp.reports.audit_report.user_attempts.type_reset_password";
         } else {
            String var33 = operation.equalsIgnoreCase("unlock") ? "adssp.reports.audit_report.user_attempts.type_unlock_account" : "";
         }

         String currentOperation = operation.equalsIgnoreCase("reset") ? "RESET_PASSWORD" : (operation.equalsIgnoreCase("unlock") ? "UNLOCK_ACCOUNT" : "");
         if (requestObject.optBoolean("IS_MOBILE")) {
            try {
               SelfServiceUtil.checkMobileSiteUnsupportedAuths(enrollmentToken, noOfFactors);
            } catch (ADSSPException var30) {
               if (var30.getMessage().equalsIgnoreCase("adssp.login.common.error.partially_enrolled_unsupported_authenticator")) {
                  MFAAudit.addMFAAccessLog(requestObject, enrollmentToken, currentOperation, 3, var30.getMessage());
               }

               throw var30;
            }
         }

         EnrollmentToken productEnrollmentToken = new EnrollmentToken(requestObject.optString("PRODUCT_ENROLLMENT_TOKEN"));
         if (session.getAttribute("IS_GINA") != null && (Boolean)session.getAttribute("IS_GINA")) {
            int forceEnrollOtherBitValue = colValues.optInt("MFA_FORCE_ENROLLMENT_OTHER_MODULES_MASK", 0);
            Boolean postVerificationEnrollment = (
                  forceEnrollOtherBitValue
                     & (
                        operation.equalsIgnoreCase("reset")
                           ? MFAConfigurationHandler.MFAModule.RP.getBitValue()
                           : MFAConfigurationHandler.MFAModule.UA.getBitValue()
                     )
               )
               != 0;
            if (postVerificationEnrollment && !productEnrollmentToken.isEnrolled()) {
               for (int i = 0; i < productEnrollmentModules.length(); i++) {
                  JSONObject productModule = productEnrollmentModules.getJSONObject(i);
                  if (productModule.has("MODULE_ID") && productModule.optLong("MODULE_ID") != MFAUtil.getMFAAccessModuleId(moduleName, endpointName)) {
                     MFAUtil.handleLogonAgentCompatibilityForEnrollmentModule(typeOfOS, version, SelfServiceHandler.SSPR_MFA_SUPPORTED_AUTHS_MAP, productModule);
                  }
               }
            }
         }

         session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
         mfaClientProps.put("OPERATION", pssProps.optString("OPERATION", null));
         mfaClientProps.put("IS_GINA", pssProps.optString("IS_GINA", null));
         mfaClientProps.put("SESSION_EXPIRY_TIME", pssProps.optString("SESSION_EXPIRY_TIME", null));
         mfaClientProps.put("ERROR_API", "/ServletAPI/accounts/selfservice");
         mfaClientProps.put("REDIRECT_TO", "/ServletAPI/accounts/selfservice");
         mfaClientProps.put("RP_MAIL_SECURE_LINK", pssProps.get("RP_MAIL_SECURE_LINK"));
         mfaClientProps.put("UA_MAIL_SECURE_LINK", pssProps.get("UA_MAIL_SECURE_LINK"));
         mfaClientProps.put("MFA_MODULE_NAME", moduleName);
         mfaClientProps.put("SKIP_CHOOSE_RECIPIENT", colValues.optBoolean("SKIP_CHOOSE_RECIPIENT", false));
         if (requestObject.optBoolean("IS_NATIVE_APP")) {
            try {
               SelfServiceUtil.checkMobileAppUnsupportedAuths(enrollmentToken, requestObject, mfaClientProps, noOfFactors);
            } catch (ADSSPException var29) {
               if (var29.getMessage().equalsIgnoreCase("adssp.login.common.error.partially_enrolled_unsupported_authenticator")) {
                  MFAAudit.addMFAAccessLog(requestObject, enrollmentToken, currentOperation, 3, var29.getMessage());
               }

               throw var29;
            }
         } else {
            mfaClientProps.put("MANDATORY_AUTHS", enrollmentToken.getMandatoryEnrolledAuths());
            mfaClientProps.put("OPTIONAL_AUTHS", enrollmentToken.getOptionalEnrolledAuths());
         }

         if (!enrollmentToken.isEnrolled()) {
            if (enrollmentToken.getOptionalEnrolledAuths().size() == 0 && enrollmentToken.getMandatoryEnrolledAuths().size() == 0) {
               mfaClientProps.put("OPTIONAL_AUTHS", enrollmentToken.getPartiallyEnrolledAuths());
            }

            int enrolledFactors = enrollmentToken.getMandatoryEnrolledAuths().size() + mfaClientProps.getJSONArray("OPTIONAL_AUTHS").length();
            noOfFactors = enrolledFactors < noOfFactors ? enrolledFactors : noOfFactors;
         }

         mfaClientProps.put("MFA_NO_OF_FACTORS", noOfFactors == 0 ? 1 : noOfFactors);
         mfaClientProps.put("HIDE_CAPTCHA", pssProps.get("HIDE_CAPTCHA"));
         mfaClientProps.put("SEND_AUTO_GEN_PWD", pssProps.get("SEND_AUTO_GEN_PWD"));
         mfaClientProps.put("ENABLE_AUDIO_CAPTCHA", pssProps.get("ENABLE_AUDIO_CAPTCHA"));
         mfaClientProps.put(
            "MFA_ACCESS_MODULE_NAME", ((String)session.getAttribute("PSS_OPERATION")).equalsIgnoreCase("RESET") ? "RESET_PASSWORD" : "UNLOCK_ACCOUNT"
         );
         session.setAttribute("MFA_CLIENT_PROPS", mfaClientProps);
      } else {
         if (requestObject.optBoolean("IS_NATIVE_APP")) {
            requestObject.put("LOAD", "N/A");
            if (requestObject.optString("IS_FORGOTPWD_LINK").equalsIgnoreCase("true")) {
               requestObject.put("eSTATUS", "adssp.mobile.cannot_force_enroll_unsupported");
               throw new ADSSPException("adssp.mobile.cannot_force_enroll_unsupported");
            }

            requestObject.put("eSTATUS", "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled");
         }

         throw new ADSSPException("adssp.reset_unlock.accounts.username.error_invalid_not_enrolled");
      }
   }

   public static void setCacheUpdateParamsInResponse(Long cacheUpdateTypeBit, String domainName, String agentSecretKey, JSONObject responseObject) {
      try {
         logger.log(Level.INFO, "PasswordSelfServiceController :: setCacheUpdateParamsInResponse - Added User Name");
         boolean isAuthorizedRequest = !StringUtil.isEmpty(agentSecretKey);
         responseObject.put("IS_AUTHORIZED_REQUEST", isAuthorizedRequest);
         logger.log(Level.INFO, "PasswordSelfServiceController :: setCacheUpdateParamsInResponse - isAuthorizedRequest  - " + isAuthorizedRequest);
         boolean isCCUWithVPNEnabled = VPNSettingsHandler.isCCUTypeEnabled(cacheUpdateTypeBit, VPNSettingsHandler.WITH_VPN_CLIENT);
         if (isCCUWithVPNEnabled) {
            logger.log(
               Level.INFO,
               "PasswordSelfServiceController :: setCacheUpdateParamsInResponse - Going to add VPN Settings in Response, for Cached Credentials Update"
            );
            JSONObject VPNProviderSettings = VPNSettingsHandler.getVPNProviderSettings(true);
            boolean isServiceAccountConfigured = VPNProviderSettings.optBoolean("IS_SERVICE_ACCOUNT_CONFIGURED");
            if (!VPNProviderSettings.isEmpty()) {
               JSONObject VPNProviderParams = VPNProviderSettings.optJSONObject("VPN_PARAMS");
               String VPNGroupName = VPNProviderParams.optString("VPN_GROUP_NAME");
               VPNProviderParams.put("VPN_GROUP_NAME", VPNGroupName.trim());
               VPNProviderParams.put("VPN_TYPE", VPNProviderSettings.optString("VPN_TYPE"));
               VPNProviderParams.put("VPN_SERVER_NAME", VPNProviderSettings.optString("VPN_SERVER_NAME"));
               VPNProviderParams.put("VPN_PORT_NO", VPNProviderSettings.optString("VPN_PORT_NO"));
               logger.log(Level.INFO, "PasswordSelfServiceController :: setCacheUpdateParamsInResponse - Added VPN Type, VPN Server Name and Port no");
               String VPNProviderParamsString = VPNProviderParams.toString();
               if (!StringUtil.isEmpty(VPNProviderParamsString) && isAuthorizedRequest) {
                  responseObject.put("VPN_PROVIDER_PARAMS", LogonAgentUtils.getEncryptedText(VPNProviderParamsString, agentSecretKey));
                  logger.log(Level.INFO, "PasswordSelfServiceController :: setCacheUpdateParamsInResponse - Added VPNProvider Params");
               }

               if (isServiceAccountConfigured && isAuthorizedRequest) {
                  String serviceAccountUserName = VPNProviderSettings.optString("SERVICE_ACCOUNT_NAME");
                  String serviceAccountPassword = VPNProviderSettings.optString("SERVICE_ACCOUNT_PASSWORD");
                  if (!StringUtil.isEmpty(serviceAccountUserName) && !StringUtil.isEmpty(serviceAccountPassword)) {
                     logger.log(
                        Level.INFO, "PasswordSelfServiceController :: setCacheUpdateParamsInResponse - Service Account has been Configured to connect VPN"
                     );
                     responseObject.put("SERVICE_ACCOUNT_NAME", serviceAccountUserName);
                     responseObject.put("SERVICE_ACCOUNT_PASSWORD", LogonAgentUtils.getEncryptedText(serviceAccountPassword, agentSecretKey));
                  } else {
                     isServiceAccountConfigured = false;
                  }
               }
            }

            responseObject.put("IS_SERVICE_ACCOUNT_CONFIGURED", isServiceAccountConfigured);
         }

         boolean isCCUWithoutVPNEnabled = VPNSettingsHandler.isCCUTypeEnabled(cacheUpdateTypeBit, VPNSettingsHandler.WITHOUT_VPN_CLIENT);
         if (isCCUWithoutVPNEnabled && !StringUtil.isEmpty(domainName)) {
            logger.log(Level.INFO, "PasswordSelfServiceController :: setCacheUpdateParamsInResponse - Without VPN Enabled");
            String domainFlatName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_FLAT_NAME");
            if (!StringUtil.isEmpty(domainFlatName) && isAuthorizedRequest) {
               responseObject.put("DOMAIN_NAME", LogonAgentUtils.getEncryptedText(domainFlatName, agentSecretKey));
               logger.log(Level.INFO, "PasswordSelfServiceController :: setCacheUpdateParamsInResponse - Added DomainName");
            }
         }

         responseObject.put("IS_VPN_ENABLED", isCCUWithVPNEnabled);
         responseObject.put("IS_CACHED_CREDENTIAL_UPDATE_WITHOUT_VPN_ENABLED", isCCUWithoutVPNEnabled);
      } catch (Exception var13) {
         logger.log(Level.INFO, "PasswordSelfServiceController :: setCacheUpdateParamsInResponse - Failed with exception : " + var13.getMessage());
      }
   }
}
