package com.adventnet.sym.adsm.common.webclient.accounts.implementation;

import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.configuration.ADQuestionsHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.DuoWebAuthenticator;
import com.adventnet.sym.adsm.common.server.tfa.TFAHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.FormatUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.webclient.accounts.ChooseRecipient;
import com.adventnet.sym.adsm.common.webclient.accounts.MSAuthCode;
import com.adventnet.sym.adsm.common.webclient.accounts.MobileAuthCode;
import com.adventnet.sym.adsm.common.webclient.accounts.MobileOneAuth;
import com.adventnet.sym.adsm.common.webclient.accounts.RADIUSVerification;
import com.adventnet.sym.adsm.common.webclient.accounts.RSAVerification;
import com.adventnet.sym.adsm.common.webclient.accounts.Result;
import com.adventnet.sym.adsm.common.webclient.accounts.SAMLMFAVerification;
import com.adventnet.sym.adsm.common.webclient.accounts.SendSecureLink;
import com.adventnet.sym.adsm.common.webclient.accounts.ValidateAnswers;
import com.adventnet.sym.adsm.common.webclient.accounts.ValidateUser;
import com.adventnet.sym.adsm.common.webclient.accounts.ValidationUtil;
import com.adventnet.sym.adsm.common.webclient.accounts.VerificationCode;
import com.adventnet.sym.adsm.common.webclient.accounts.YubikeyAuthCode;
import com.adventnet.sym.adsm.common.webclient.accounts.interfaces.PasswordSelfService;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthTokenHandler;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSUtil;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.mfa.authenticators.SAMLAuthenticator;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.securelink.SecureLinkHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PasswordSelfServiceImpl implements PasswordSelfService, PSSConstants {
   private static Logger logger = Logger.getLogger(PasswordSelfServiceImpl.class.getName());

   @Override
   public JSONObject excute(HttpServletRequest request) throws Exception {
      String forward = "EnterUserRP";
      HttpSession session = request.getSession();
      DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
      String userName = (String)bean.get("USERNAME");
      String domainName = (String)bean.get("DOMAIN_NAME");
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");
      Long loginId = (Long)bean.get("LOGIN_ID");
      if (forwardList != null
         && forwardList.contains("Disclaimer")
         && (
            UserUtil.isUserDisclaimerAccepted(loginId)
               || request.getAttribute("MOBILE_API_ACCESS") != null && ((Boolean)request.getAttribute("MOBILE_API_ACCESS")).equals(true)
         )) {
         forwardList.remove("Disclaimer");
         bean.set("FORWARDLIST", forwardList);
      }

      Long policyId = (Long)bean.get("POLICY_ID");
      String operation = (String)bean.get("OPERATION");
      if (Boolean.valueOf(request.getParameter("RESEND_OTP"))) {
         ChooseRecipient.sendVerifyCode(request, bean);
         forward = "VerifyCode";
      } else {
         forward = this.getForwardPage(request, bean);
      }

      logger.log(Level.INFO, "PasswordSelfService :: " + forward);
      if (bean.get("USERNAME") != null) {
         userName = (String)bean.get("USERNAME");
      }

      if (bean.get("DOMAIN_NAME") != null) {
         domainName = (String)bean.get("DOMAIN_NAME");
      }

      JSONObject fields = this.construtFields(bean, forward, request, userName, domainName);
      if (MobileUtil.isNativeApp(request) && (forward.equalsIgnoreCase("RSA") || forward.equalsIgnoreCase("RADIUS") || forward.equalsIgnoreCase("DuoWeb"))) {
         String providerName = forward + "Authenticator";
         String modeName = forward.toUpperCase();
         TFAHandler.setPropsinRequest(request, policyId, providerName, modeName, fields);
      }

      if (MobileUtil.isNativeApp(request) && forward.equalsIgnoreCase("SAML_IDP_AUTH")) {
         SAMLAuthenticator.setSAMLIDPPropsForNapps(request, fields, fields.optLong("LOGIN_ID"), fields.optLong("POLICY_ID"));
      }

      if (forward.equalsIgnoreCase("ResetPassword") && MobileUtil.isThisFeatureSupported(request, 145L, 141L)) {
         SecurityHandler.setEncryptionKeyDetails(request.getSession(), fields);
      }

      return fields;
   }

   private JSONObject construtFields(DynaValidatorForm bean, String forward, HttpServletRequest request, String loginName, String domainName) throws Exception {
      JSONObject responseObj = new JSONObject();
      String type = "ERROR";
      responseObj.put("FORWARD", forward);
      bean.set("FORWARD", forward);
      long loginId = (Long)bean.get("LOGIN_ID");

      for (String key : bean.getMap().keySet()) {
         responseObj.put(key.toUpperCase(), bean.get(key));
      }

      Long policyId = (Long)bean.get("POLICY_ID");
      String hideLinkedAccounts = "0";
      if (policyId != null && policyId != 0L) {
         ArrayList cols = new ArrayList();
         cols.add("HIDE_LINK_ACCOUNTS");
         cols.add("MAKE_AD_OPTIONAL");
         Hashtable vals = APCUtil.getRequiredPCValues(policyId, cols, "SSPPolicyGeneral");
         String isADOptional = (String)vals.get("MAKE_AD_OPTIONAL");
         isADOptional = isADOptional.equals("1") ? "0" : "1";
         hideLinkedAccounts = (String)vals.get("HIDE_LINK_ACCOUNTS");
         responseObj.put("HIDE_LINK_ACCOUNTS", hideLinkedAccounts);
         responseObj.put("MAKE_AD_OPTIONAL", isADOptional);
      }

      String agent = request.getHeader("user-agent");
      if (!forward.equals("ResetPassword") && !forward.equals("UnlockAccount")) {
         if (forward.equals("VerifyCode")) {
            if (agent.contains("NAPP") && policyId != null && policyId != 0L) {
               String[] notIds = new String[]{Long.toString(5L)};
               Hashtable notify = APCUtil.getPolNotVals(policyId, notIds);
               Hashtable sms = (Hashtable)notify.get(5L);
               Long isSmsEn = (Long)sms.get("ENABLED");
               Long resendLimit = ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT") != null
                  ? Long.parseLong(ADSSPPersUtil.getSyMParameter("MAX_VC_RETRY_COUNT"))
                  : 5L;
               if (resendLimit != 0L) {
                  responseObj.put("ENABLE_RESEND", true);
               } else {
                  responseObj.put("ENABLE_RESEND", false);
               }

               if (isSmsEn == 1L) {
                  String smsText = (String)sms.get("MAIL_CONTENT");
                  if (smsText != null) {
                     smsText = smsText.replaceAll("\r", "");
                     Hashtable keyPairValue = new Hashtable();
                     if (bean.get("USERNAME") != null) {
                        keyPairValue.put("userName", (String)bean.get("USERNAME"));
                     }

                     String guid = null;
                     if (bean.get("OBJECT_GUID") != null) {
                        guid = (String)bean.get("OBJECT_GUID");
                     }

                     int pos = -1;
                     if (domainName != null && guid != null && smsText != null) {
                        smsText = FormatUtil.getNameFormats(domainName, smsText, guid, "objectGUID", keyPairValue);
                        pos = smsText.indexOf("%confirmCode%");
                        if (pos != -1) {
                           responseObj.put("OTP_POS", pos);
                        }
                     }
                  }
               }
            }

            responseObj.put("VerificationCodeLength", IdentityVerifyHandler.getVerificationCodeLength(policyId));
         }
      } else {
         responseObj.put("HOST_LIST", hideLinkedAccounts.equals("0") ? this.linkedAccountsList(bean) : new JSONArray());
      }

      if (forward.equalsIgnoreCase("PUSH_NOTIFICATION_AUTH") || forward.equalsIgnoreCase("FINGER_PRINT_AUTH")) {
         MobileOneAuth.handleMobileAppAuthRequest(responseObj, request, bean);
      }

      if (agent.contains("NAPP") && forward.equals("ChooseVerifyMode")) {
         responseObj.put("VERIFICATION_DETAILS", IdentityVerifyHandler.getMFAIdentityDetails(policyId, request, true));
      }

      if (forward.equals("ResetPassword") && bean.get("POLICY_ID") != null) {
         JSONObject passwordProperties = this.getPasswordProperties(bean, request);
         responseObj.put("PASSWORD_PROPERTIES", passwordProperties);
         if (passwordProperties.getJSONObject("PASSWORD_STRENGTHENER").optInt("SHOW_POLICY_REQUIREMENTS_Custom") != 1) {
            responseObj.put("PASSWORD_POLICY", PSSUtil.getPasswordPolicy(domainName, loginId, loginName, request));
         }
      }

      if (forward.equals("Result")
         && bean.get("IS_RETRY_ENABLED").equals("1")
         && ((String)request.getAttribute("status")).equalsIgnoreCase("error")
         && bean.get("OPERATION").equals("reset")) {
         JSONObject passwordProperties = this.getPasswordProperties(bean, request);
         responseObj.put("PASSWORD_PROPERTIES", passwordProperties);
         if (passwordProperties.getJSONObject("PASSWORD_STRENGTHENER").optInt("SHOW_POLICY_REQUIREMENTS_Custom") != 1) {
            responseObj.put("PASSWORD_POLICY", PSSUtil.getPasswordPolicy(domainName, loginId, loginName, request));
         }
      }

      if (forward.equals("WFResetUnlock")) {
         responseObj.put("WF_RESET_UNLOCK_DETAILS", ADQuestionsHandler.getWorkFlowADQuestions());
      }

      if (forward.equals("Result")) {
         responseObj.put("STATUS", getCustomizedStatus((JSONObject)request.getAttribute("STATUS"), request));
         if (agent.contains("NAPP")) {
            boolean isNewTokenGenerated = Boolean.parseBoolean(String.valueOf(request.getSession().getAttribute("IS_NEW_AUTH_TOKEN_GENERATED")));
            if (isNewTokenGenerated) {
               responseObj.put("AUTH_TOKEN", request.getAttribute("AUTH_TOKEN"));
               request.getSession().removeAttribute("IS_NEW_AUTH_TOKEN_GENERATED");
            }
         }
      } else {
         responseObj.put(
            "STATUS",
            getCustomizedStatus(
               ADSSPAPIUtil.getStatusObject((String)request.getAttribute("statusMessage"), "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECTORY"), request
            )
         );
      }

      if (request.getAttribute("StatusMessage_TOAST") != null) {
         responseObj.put("TOAST_MESSAGE", request.getAttribute("StatusMessage_TOAST").toString());
      }

      JSONObject json = IdentityVerifyHandler.getMFAModuleFlagValues(policyId);
      Long isVerCodeExist = 0L;
      Long isSecQAExist = 0L;
      Long isAuthEnabled = 0L;
      Long isDuoEnabled = 0L;
      Long isRSAEnabled = 0L;
      Long isYubikeyEnabled = 0L;
      Long isMSEnabled = 0L;
      Long isRadiusEnabled = 0L;
      Long isPushEnabled = 0L;
      Long isFPEnabled = 0L;
      Long isQREnabled = 0L;
      Long isTotpEnabled = 0L;
      Long isSAMLIDPEnabled = 0L;
      Long isADSecQAExist = 0L;
      if (json.has("VERIFICATION_CODE")) {
         isVerCodeExist = new Long((String)json.get("VERIFICATION_CODE"));
      }

      if (json.has("SECURITY_QA_AUTH")) {
         isSecQAExist = new Long((String)json.get("SECURITY_QA_AUTH"));
      }

      if (json.has("ENABLE_MOBILE_AUTH")) {
         isAuthEnabled = new Long((String)json.get("ENABLE_MOBILE_AUTH"));
      }

      if (json.has("DUO_WEB")) {
         isDuoEnabled = new Long((String)json.get("DUO_WEB"));
      }

      if (json.has("RSA")) {
         isRSAEnabled = new Long((String)json.get("RSA"));
      }

      if (json.has("RADIUS")) {
         isRadiusEnabled = new Long((String)json.get("RADIUS"));
      }

      if (json.has("YK_AUTH")) {
         isYubikeyEnabled = new Long((String)json.get("YK_AUTH"));
      }

      if (json.has("MS_AUTH")) {
         isMSEnabled = new Long((String)json.get("MS_AUTH"));
      }

      if (json.has("PUSH_NOTIFICATION_AUTH")) {
         isPushEnabled = new Long((String)json.get("PUSH_NOTIFICATION_AUTH"));
      }

      if (json.has("FINGER_PRINT_AUTH")) {
         isFPEnabled = new Long((String)json.get("FINGER_PRINT_AUTH"));
      }

      if (json.has("QR_CODE_AUTH")) {
         isQREnabled = new Long((String)json.get("QR_CODE_AUTH"));
      }

      if (json.has("TOTP_AUTH")) {
         isTotpEnabled = new Long((String)json.get("TOTP_AUTH"));
      }

      if (json.has("SAML_IDP_AUTH")) {
         isSAMLIDPEnabled = new Long((String)json.get("SAML_IDP_AUTH"));
      }

      if (json.has("AD_SECURITY_QUESTION")) {
         isADSecQAExist = new Long((String)json.get("AD_SECURITY_QUESTION"));
      }

      JSONObject jsonMobList = (JSONObject)responseObj.get("OTHER_MOBILE");
      JSONObject jsonMailList = (JSONObject)responseObj.get("OTHER_EMAIL");
      JSONObject mobileAppAuthReg = MobileOneAuth.getMobileAppAuthRegValues(request, loginId);
      Boolean showVer = false;
      Boolean showQA = false;
      Boolean showAuth = false;
      Boolean showYK = false;
      Boolean showMS = false;
      Boolean showDuo = false;
      Boolean showRSA = false;
      Boolean showRadius = false;
      Boolean showPush = false;
      Boolean showFP = false;
      Boolean showQR = false;
      Boolean showTOTP = false;
      Boolean showSamlIdp = false;
      Boolean showADSecQA = false;
      if (isVerCodeExist.equals(1L) && (jsonMobList.length() != 0 || jsonMailList.length() != 0)) {
         showVer = true;
      }

      if (isSecQAExist.equals(1L) && EnrollmentHandler.isUserQExist(loginId)) {
         showQA = true;
      }

      if (isAuthEnabled.equals(1L) && EnrollmentHandler.isMobAuthRegistered(loginId)) {
         showAuth = true;
      }

      if (isDuoEnabled.equals(1L) && EnrollmentHandler.isDuoEnrollmentRegistered(loginId)) {
         showDuo = true;
      }

      if (isYubikeyEnabled.equals(1L) && EnrollmentHandler.isYKAuthRegistered(loginId)) {
         showYK = true;
      }

      if (isRSAEnabled.equals(1L)) {
         showRSA = true;
      }

      if (isRadiusEnabled.equals(1L)) {
         showRadius = true;
      }

      if (isMSEnabled.equals(1L) && EnrollmentHandler.isMSAuthRegistered(loginId)) {
         showMS = true;
      }

      if (isPushEnabled.equals(1L) && mobileAppAuthReg.optString("PUSH_NOTIFICATION_AUTH", null).equals("true")) {
         showPush = true;
      }

      if (isFPEnabled.equals(1L) && mobileAppAuthReg.optString("FINGER_PRINT_AUTH", null).equals("true")) {
         showFP = true;
      }

      if (isQREnabled.equals(1L) && mobileAppAuthReg.optString("QR_CODE_AUTH", null).equals("true")) {
         showQR = true;
      }

      if (isTotpEnabled.equals(1L) && mobileAppAuthReg.optString("TOTP_AUTH", null).equals("true")) {
         showTOTP = true;
      }

      if (isSAMLIDPEnabled.equals(1L)) {
         showSamlIdp = true;
      }

      if (isADSecQAExist.equals(1L) && EnrollmentHandler.isADMFAAnswersExist(domainName, loginName, policyId)) {
         showADSecQA = true;
      }

      responseObj.put("SHOW_VC", showVer);
      responseObj.put("SHOW_SQA", showQA);
      responseObj.put("SHOW_GA", showAuth);
      responseObj.put("SHOW_DUO", showDuo);
      responseObj.put("SHOW_RSA", showRSA);
      responseObj.put("SHOW_RADIUS", showRadius);
      responseObj.put("SHOW_PUSH", showPush);
      responseObj.put("SHOW_FP", showFP);
      responseObj.put("SHOW_YK", showYK);
      responseObj.put("SHOW_MS", showMS);
      responseObj.put("SHOW_QR", showQR);
      responseObj.put("SHOW_TOTP", showTOTP);
      responseObj.put("SHOW_SAML_IDP", showSamlIdp);
      responseObj.put("SHOW_AD_SEC_QA", showADSecQA);
      responseObj.put("IS_RESET_LIMIT_EXCEEDED", SelfServiceHandler.isPSSLimitExceeded(loginName, domainName, "reset", policyId));
      responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(loginId, request));
      return responseObj;
   }

   public static JSONArray getCustomizedStatus(JSONObject status) throws JSONException {
      return getCustomizedStatus(status, null);
   }

   public static JSONArray getCustomizedStatus(JSONObject status, HttpServletRequest request) throws JSONException {
      String type = "";
      String msg = "";
      ResourceBundleMgr rbm = ResourceBundleMgr.getInstance();
      JSONArray statusGroup = new JSONArray();
      if (status != null) {
         if (status.has("STATUS")) {
            JSONArray statusArray = (JSONArray)status.get("STATUS");

            for (int i = 0; i < statusArray.length(); i++) {
               type = "SUCCESS";
               JSONObject Status = statusArray.getJSONObject(i);
               if (Status != null && Status.length() > 0) {
                  Iterator it = Status.keys();

                  while (it.hasNext()) {
                     type = "SUCCESS";
                     String cId = it.next().toString();
                     JSONObject message = Status.getJSONObject(cId);
                     if (message.has("DISPLAY_MESSAGE")) {
                        msg = (String)message.get("DISPLAY_MESSAGE");
                     }

                     if (message.has("eSTATUS")) {
                        type = "ERROR";
                     }

                     String hostName = message.optString("HOST_NAME", cId);
                     if (msg.contains(".dir389")
                        && request != null
                        && MobileUtil.isNativeApp(request)
                        && !MobileUtil.isThisFeatureSupported(request, 140L, 137L)) {
                        msg = rbm.getBundle(rbm.getLocale(rbm.getLocaleId("en_US"))).getString(msg);
                     }

                     if (msg.contains("idm.") && request != null && MobileUtil.isNativeApp(request) && !MobileUtil.isThisFeatureSupported(request, 146L, 143L)) {
                        if (MobileUtil.isProviderAndroid(request)) {
                           msg = "\n" + hostName + "-" + rbm.getBundle(request).getString(msg);
                        } else {
                           msg = rbm.getBundle(request).getString(msg);
                        }
                     }

                     statusGroup.put(ADSSPAPIUtil.getStatusObject(msg, "SEVERITY_HIGH", type, hostName));
                  }
               }
            }
         } else {
            statusGroup.put(status);
         }
      }

      return statusGroup;
   }

   private JSONArray linkedAccountsList(DynaValidatorForm bean) throws JSONException {
      long loginId = (Long)bean.get("LOGIN_ID");
      String userName = (String)bean.get("USERNAME");
      long policyId = (Long)bean.get("POLICY_ID");
      String operation = (String)bean.get("OPERATION");
      return ChangePasswordUtil.getLinkedAccounts(loginId, policyId, operation);
   }

   private JSONObject getPasswordProperties(DynaValidatorForm bean, HttpServletRequest request) throws Exception {
      String loginName = (String)bean.get("USERNAME");
      String domainName = (String)bean.get("DOMAIN_NAME");
      long policyId = (Long)bean.get("POLICY_ID");
      return ADSSPAPIUtil.getPasswordProperties(loginName, domainName, policyId, request);
   }

   private String getForwardPage(HttpServletRequest request, DynaValidatorForm bean) throws Exception {
      String forward = "";
      ArrayList forwardList = new ArrayList();
      Long policyId = (Long)bean.get("POLICY_ID");
      long loginId = (Long)bean.get("LOGIN_ID");
      String operation = (String)bean.get("OPERATION");
      String isGina = (String)bean.get("isGina");

      try {
         String userName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         forward = bean.get("FORWARD") == null ? "" : (String)bean.get("FORWARD");
         if (userName == null || domainName == null) {
            forwardList = ValidateUser.validate(request, bean);
         } else if (forward.equalsIgnoreCase("Disclaimer")) {
            forwardList = (ArrayList)bean.get("FORWARDLIST");
         } else if (forward.equalsIgnoreCase("ChooseRecipient") || forward.equalsIgnoreCase("ChooseVerifyMode")) {
            forwardList = ChooseRecipient.choose(request, bean);
         } else if (forward.equalsIgnoreCase("DuoWeb")) {
            forwardList = this.validateDuoResponse(bean, request, forwardList);
         } else if (forward.equalsIgnoreCase("RSA")) {
            if (loginId == 0L) {
               loginId = ADMPUserHandler.getLoginId(userName, domainName);
               bean.set("LOGIN_ID", loginId);
            }

            forwardList = (ArrayList)bean.get("FORWARDLIST");
            Boolean isRSAAuthenticated = request.getParameter("passCode") != null ? RSAVerification.authenticate(request, bean) : false;
            if (isRSAAuthenticated) {
               forwardList = this.checkForAutoGenPwd(bean, request, forwardList);
               forwardList.remove("RSA");
            } else if ("adssp.security.que.rp.ua.page.account.blocked".equals(request.getAttribute("statusMessage"))) {
               HttpSession session = request.getSession();
               AuthTokenHandler.invalidateAuthToken(session);
               session.invalidate();
               forwardList = ValidationUtil.getForwardPage(isGina, operation);
            }
         } else if (forward.equalsIgnoreCase("RADIUS")) {
            if (loginId == 0L) {
               loginId = ADMPUserHandler.getLoginId(userName, domainName);
               bean.set("LOGIN_ID", loginId);
            }

            forwardList = (ArrayList)bean.get("FORWARDLIST");
            String radiusPassword = request.getParameter("radiusPassword");
            Boolean isRADIUSAuthenticated = radiusPassword != null ? RADIUSVerification.radiusAuthenticate(request, bean) : false;
            if (isRADIUSAuthenticated) {
               forwardList = this.checkForAutoGenPwd(bean, request, forwardList);
               forwardList.remove("RADIUS");
            } else if ("adssp.security.que.rp.ua.page.account.blocked".equals(request.getAttribute("statusMessage"))) {
               HttpSession session = request.getSession();
               AuthTokenHandler.invalidateAuthToken(session);
               session.invalidate();
               forwardList = ValidationUtil.getForwardPage(isGina, operation);
            }
         } else if (forward.equalsIgnoreCase("VerifyCode")) {
            forwardList = VerificationCode.verify(request, bean);
         } else if (forward.equalsIgnoreCase("SecurityQA") || forward.equalsIgnoreCase("ADSecurityQA")) {
            forwardList = ValidateAnswers.validate(request, bean);
         } else if (forward.equalsIgnoreCase("MobileAuthCode")) {
            forwardList = MobileAuthCode.validateCode(request, bean);
         } else if (forward.equalsIgnoreCase("YK_AUTH")) {
            forwardList = YubikeyAuthCode.validateOTP(request, bean);
         } else if (forward.equalsIgnoreCase("MS_AUTH")) {
            forwardList = MSAuthCode.validateCode(request, bean);
         } else if (forward.equalsIgnoreCase("PUSH_NOTIFICATION_AUTH")) {
            forwardList = MobileOneAuth.validatePushNotification(request, bean);
         } else if (forward.equalsIgnoreCase("FINGER_PRINT_AUTH")) {
            forwardList = MobileOneAuth.validateFingerprint(request, bean);
         } else if (forward.equalsIgnoreCase("QR_CODE_AUTH")) {
            forwardList = MobileOneAuth.validateQRCode(request, bean);
         } else if (forward.equalsIgnoreCase("TOTP_AUTH")) {
            forwardList = MobileOneAuth.validateTotp(request, bean);
         } else if (forward.equalsIgnoreCase("SAML_IDP_AUTH")) {
            if (MobileUtil.isNativeApp(request)) {
               String token = request.getParameter("SAML_RESPONSE");
               JSONObject secureLinkParams = SecureLinkHandler.getSecureLinkParams(token, "NAPP_SAML");
               if (secureLinkParams.has("PARAMS")) {
                  JSONObject secureLinkExtras = new JSONObject(secureLinkParams.optString("PARAMS", null));
                  if (secureLinkExtras.has("SAML_USER_NAME")) {
                     request.getSession().setAttribute("SAML_USER_NAME", secureLinkExtras.optString("SAML_USER_NAME", null));
                  }

                  if (secureLinkExtras.has("SAML_URL_CONFIG_ID")) {
                     request.getSession().setAttribute("SAML_URL_CONFIG_ID", secureLinkExtras.optString("SAML_URL_CONFIG_ID", null));
                  }

                  if (secureLinkExtras.has("STATUS_MESSAGE")) {
                     request.setAttribute("statusMessage", secureLinkExtras.optString("STATUS_MESSAGE", null));
                  } else if (secureLinkExtras.has("SERVER_DOMAIN")) {
                     String audienceServerDomain = secureLinkExtras.optString("SERVER_DOMAIN", null);
                     String nappServerDomain = request.getServerName();
                     if (!audienceServerDomain.equalsIgnoreCase(nappServerDomain)) {
                        logger.log(
                           Level.SEVERE,
                           "Self service action initiated using domain:" + nappServerDomain + "; but saml response received at domain:" + audienceServerDomain
                        );
                        request.setAttribute("statusMessage", "adssp.security.saml.rp.ua.account.domain_mismatch");
                     }
                  }
               } else {
                  request.setAttribute("statusMessage", "adssp.login.common.error.saml_auth_failed");
               }
            }

            if (loginId == 0L) {
               loginId = ADMPUserHandler.getLoginId(userName, domainName);
               bean.set("LOGIN_ID", loginId);
            }

            forwardList = SAMLMFAVerification.verifySamlSubject(request, bean);
            if (request.getAttribute("statusMessage") == null) {
               forwardList = this.checkForAutoGenPwd(bean, request, forwardList);
               forwardList.remove("SAML_IDP_AUTH");
            } else {
               HttpSession session = request.getSession();
               AuthTokenHandler.invalidateAuthToken(session);
               session.invalidate();
               forwardList = ValidationUtil.getForwardPage(isGina, operation);
            }
         } else if (forward.equalsIgnoreCase("SecureLink")) {
            forwardList = SendSecureLink.validateLink(request, bean);
         } else if (userName != null || domainName != null) {
            MFAUtil.resetBlockCount(policyId, loginId);
            forwardList = Result.doAction(request, bean);
         }

         bean.set("FORWARDLIST", forwardList);
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return (String)forwardList.get(0);
   }

   private ArrayList validateDuoResponse(DynaValidatorForm bean, HttpServletRequest request, ArrayList forwardList) {
      Long loginId = (Long)bean.get("LOGIN_ID");
      String auditActionKey = "audit.action.duo_authentication";

      try {
         String authUser = "";
         forwardList = (ArrayList)bean.get("FORWARDLIST");
         String ikey = request.getParameter("I_KEY");
         String skey = request.getParameter("S_KEY");
         String akey = request.getParameter("A_KEY");
         authUser = DuoWebAuthenticator.verifyDuoResponse(request, ikey, skey, akey);
         if (authUser != null && !authUser.equals("")) {
            forwardList = this.checkForAutoGenPwd(bean, request, forwardList);
            forwardList.remove("DuoWeb");
         }
      } catch (Exception var10) {
         String duoError = var10.getMessage();
         request.setAttribute("statusMessage", duoError);
         request.setAttribute("status", "error");
         var10.printStackTrace();
      }

      return forwardList;
   }

   public ArrayList checkForAutoGenPwd(DynaValidatorForm bean, HttpServletRequest request, ArrayList forwardList) {
      try {
         ArrayList colNames = new ArrayList();
         String operation = (String)bean.get("OPERATION");
         Long policyId = (Long)bean.get("POLICY_ID");
         long loginId = (Long)bean.get("LOGIN_ID");
         colNames.add("SEND_AUTO_GEN_PWD");
         Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         String sendAutoGenPwd = (String)colValues.get("SEND_AUTO_GEN_PWD");
         if (operation.equals("reset") && sendAutoGenPwd.equals("1") && forwardList.get(1).equals("ResetPassword")) {
            String status = ValidationUtil.sendAutoGenPwd(request, bean);
            MFAUtil.resetBlockCount(policyId, loginId);
            if (status.equalsIgnoreCase("success")) {
               forwardList.remove("ResetPassword");
               ValidationUtil.resetBean(bean, operation);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return forwardList;
   }
}
