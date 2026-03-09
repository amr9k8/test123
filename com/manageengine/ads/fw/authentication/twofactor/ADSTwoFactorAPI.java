package com.manageengine.ads.fw.authentication.twofactor;

import com.manageengine.ads.fw.authentication.twofactor.impl.ADSBackupVerificationCode;
import com.manageengine.ads.fw.authentication.twofactor.impl.ADSDuoWebAuthenticator;
import com.manageengine.ads.fw.authorization.ModuleAuthProvider;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.sso.cookie.TicketHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.security.Principal;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSTwoFactorAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile ADSTwoFactorAPI instance = null;

   public static ADSTwoFactorAPI getInstance() {
      if (instance == null) {
         synchronized (ADSTwoFactorAPI.class) {
            if (instance == null) {
               instance = new ADSTwoFactorAPI();
            }
         }
      }

      return instance;
   }

   private ADSTwoFactorAPI() {
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      Principal principal = request.getUserPrincipal();
      return principal != null ? "homePage" : "tfaLoginPage";
   }

   public String getTwoFactorAuthConfig(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();
      JSONObject tfaConfig = new JSONObject();

      try {
         auditDetails.put("AUDIT_NAME", "GetTwoFactorAuthConfig");
         tfaConfig.put("PRODUCT_DISPLAY_NAME", CommonUtil.getProductDisplayName());
         tfaConfig.put("IS_ENABLED", ADSTwoFactorHandler.isTwoFactorAuthEnabled());
         tfaConfig.put("TFA_INTEGRATED_PRODUCTS", ADSTwoFactorHandler.getTwoFactorIntegratedProductStatus());
         tfaConfig.put("TFA_CONFIG_LIST", ADSTwoFactorHandler.getTwoFactorAuthConfig(request));
         tfaConfig.put("USER_ENROLLMENT_NAVIGATION", ADSTwoFactorHandler.getUserEnrollmentNavigation(new JSONObject()));
         tfaConfig.put("MODE_OPTIONS", ADSTwoFactorHandler.getUserEnrolledModeOptions(request));
         auditDetails.put("RESPONSE", tfaConfig);
         if (request.getAttribute("PRE_AUDIT_REQUEST") == null || !(Boolean)request.getAttribute("PRE_AUDIT_REQUEST")) {
            ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
            CommonUtil.setResponseText(response, tfaConfig.toString());
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in getTwoFactorAuthConfig :", (Throwable)var11);
      }

      return tfaConfig.toString();
   }

   public String getTwoFactorModeConfig(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();

      try {
         auditDetails.put("AUDIT_NAME", "GetTwoFactorModeConfig");
         JSONObject tfaConfig = new JSONObject();
         String modeName = request.getParameter("TFA_MODE_NAME");
         ModuleAuthProvider authProvider = ADSObjectBuilder.getInstance().getModuleAuthProviderImpl();
         if (authProvider.isTFAModeAllowed(request, "READ")) {
            tfaConfig.put("TFA_MODE_CONFIG", ADSTwoFactorHandler.getTwoFactorModeConfig(modeName, request));
         } else {
            tfaConfig.put("eSTATUS", "ads.admin.logon_settings.tfa_settings.auth.failed");
            response.sendError(401);
         }

         auditDetails.put("RESPONSE", tfaConfig);
         ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
         CommonUtil.setResponseText(response, tfaConfig.toString());
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception in getTwoFactorAuthConfig :", (Throwable)var12);
      }

      return null;
   }

   public String getTechniciansConfig(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
         ADSSkipTwoFactorConfigInterface adsSkipTwoFactorConfigInterface = ADSObjectBuilder.getInstance().getSkipTFAImpl();
         if (adsSkipTwoFactorConfigInterface != null) {
            JSONObject tfaConfig = adsSkipTwoFactorConfigInterface.getTechniciansConfig(requestDetails);
            CommonUtil.setResponseJSON(response, tfaConfig.toString());
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in getTechniciansConfigConfig :", (Throwable)var6);
      }

      return null;
   }

   public String getUserEnrollmentConfig(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();

      try {
         auditDetails.put("AUDIT_NAME", "GetUserEnrollmentConfig");
         JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
         JSONObject tfaConfig = new JSONObject();
         tfaConfig.put("TFA_ENROLLED_USERS", ADSTwoFactorHandler.getUserEnrollmentDetails(requestDetails));
         tfaConfig.put("TFA_ENROLLED_USERS_COUNT", ADSTwoFactorHandler.getNumberOfEnrolledUsers(requestDetails));
         auditDetails.put("RESPONSE", tfaConfig);
         ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
         CommonUtil.setResponseText(response, tfaConfig.toString());
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in getUserEnrollmentDetails :", (Throwable)var11);
      }

      return null;
   }

   public String deleteEnrolledUsers(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "DeleteEnrolledUsers");
      JSONObject result = new JSONObject();

      try {
         JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
         JSONArray userIds = new JSONArray(requestDetails.optString("DELETE_USER_IDS", new JSONArray().toString()));
         auditDetails.put("DELETE_USER_IDS", userIds);
         ADSTwoFactorHandler.deleteUserEnrollment(userIds);
         auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.user_details_deleted_successfully");
         result.put("sSTATUS", "ads.admin.logon_settings.tfa_settings.user_details_deleted_successfully");
         boolean isUserEnrolled = false;
         JSONObject enrollmentDetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
         if (enrollmentDetails.optBoolean("IS_ENROLLED")) {
            isUserEnrolled = true;
         }

         result.put("IS_USER_ENROLLED", isUserEnrolled);
      } catch (Exception var14) {
         auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.failed_to_delete_user_details");
         logger.log(Level.INFO, "Exception in deleteTFAEnrolledUsers :", (Throwable)var14);
         result.put("sSTATUS", "ads.admin.logon_settings.tfa_settings.failed_to_delete_user_details");
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String saveTwoFactorModeConfig(HttpServletRequest request, HttpServletResponse response) {
      JSONObject requestParams = null;
      JSONObject fileJson = null;

      try {
         try {
            List requestItem = null;
            requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
            fileJson = requestParams.has("REQUEST_ITEMS")
               ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "RSA_SD_CONF_PATH")
               : FileUtil.getFileFromRequest(request, "RSA_SD_CONF_PATH");
         } catch (Exception var6) {
            var6.printStackTrace();
         }

         return this.saveTwoFactorModeConfig(request, response, requestParams.getJSONObject("REQUEST_PARAMS"), fileJson);
      } catch (JSONException var7) {
         var7.printStackTrace();
         return null;
      }
   }

   public String saveTwoFactorModeConfig(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams, JSONObject recFileJson) throws JSONException {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject result = new JSONObject();
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "SaveTwoFactorConfig");
      request.setAttribute("PRE_AUDIT_REQUEST", true);
      auditDetails.put("PRE_UPDATE_TFA_AUTH_CONFIG", this.getTwoFactorAuthConfig(request, response));

      try {
         ModuleAuthProvider authProvider = ADSObjectBuilder.getInstance().getModuleAuthProviderImpl();
         if (authProvider.isTFAModeAllowed(request, "WRITE")) {
            ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(request);
            String modeName = requestParams.optString("TFA_MODE_NAME", null);
            JSONObject config = new JSONObject(requestParams.optString("TFA_MODE_CONFIG", new JSONObject().toString()));
            auditDetails.put("MODE_NAME", modeName);
            auditDetails.put("IS_ENABLED", config.getBoolean("IS_ENABLED"));
            if ("TFA_RSA_AUTHENTICATOR".equalsIgnoreCase(modeName)) {
               JSONObject params = config.has("PARAMS") ? config.getJSONObject("PARAMS") : new JSONObject();
               String integType = params.has("INTEGRATION_TYPE") ? params.optString("INTEGRATION_TYPE") : "SDK";
               if ("SDK".equals(integType)) {
                  config.put("RSA_SD_CONF_PATH", recFileJson);
               }
            }

            if (modeName.equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")) {
               JSONObject imageFile = FileUtil.getFileFromRequest(request, "CUSTOM_TOTP_LOGO_PATH");
               if (!imageFile.isEmpty()) {
                  config.put("CUSTOM_TOTP_LOGO_PATH", imageFile);
               }
            }

            if (modeName.equalsIgnoreCase("TFA_DUO_AUTHENTICATOR")) {
               Integer duoWebSDKVersion = config.optJSONObject("PARAMS").optInt("WEB_SDK_VERSION", 2);
               String productAccessUrl = "";
               if (duoWebSDKVersion == 4) {
                  productAccessUrl = ProxyUtil.getRequestURL(request).toString();
                  if (!productAccessUrl.startsWith("https")) {
                     throw new Exception("ads.admin.logon_settings.tfa_settings.duo.https_not_enabled_api_config_error_text");
                  }
               }
            }

            ADSTwoFactorHandler.saveTwoFactorModeConfig(modeName, config, resourceBundle);
            if (ADSTwoFactorHandler.isTwoFactorAuthEnabled()) {
               auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.settings_saved_successfully");
               result.put("sSTATUS", "ads.admin.logon_settings.tfa_settings.settings_saved_successfully");
            } else {
               auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.settings_saved_alert_enable_atleast_one_mode");
               result.put("DISABLE_TFA", "ads.admin.logon_settings.tfa_settings.settings_saved_alert_enable_atleast_one_mode");
            }
         } else {
            result.put("eSTATUS", "ads.admin.logon_settings.tfa_settings.auth.failed");
            response.sendError(401);
         }
      } catch (Exception var18) {
         auditDetails.put("STATUS", var18.getMessage());
         result.put("eSTATUS", var18.getMessage());
         logger.log(Level.INFO, "Exception in saveTwoFactorModeConfig :" + var18.getMessage());
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String setTwoFactorIntegratedProducts(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "SetTwoFactorIntegrateProducts");
      JSONObject result = new JSONObject();

      try {
         JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
         String productsList = requestDetails.optString("ENABLED_PRODUCTS_LIST", null);
         JSONArray enabledProductList = productsList != null ? new JSONArray(productsList) : new JSONArray();
         auditDetails.put("ENABLE_PRODUCT_LIST", enabledProductList);
         ADSTwoFactorHandler.setTwoFactorIntegratedProductStatus(enabledProductList);
         auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.save_two_factor_integrated_products_success");
         result.put("sSTATUS", "ads.admin.logon_settings.tfa_settings.save_two_factor_integrated_products_success");
      } catch (Exception var13) {
         auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.save_two_factor_integrated_products_failed");
         logger.log(Level.INFO, "Exception in setTwoFactorIntegratedProducts :", (Throwable)var13);
         result.put("eSTATUS", "ads.admin.logon_settings.tfa_settings.save_two_factor_integrated_products_failed");
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String enableDisableTwoFactorAuthConfig(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject result = new JSONObject();
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "EnableDisableTwoFactorConfig");

      try {
         JSONObject data = JSONUtil.convertRequestToJSON(request);
         Boolean isEnabled = data.getBoolean("IS_ENABLED");
         boolean isUserEnrolled = false;
         ADSTwoFactorHandler.setTwoFactorConfigStatus(isEnabled);
         ADSTwoFactorHandler.disableTwoFactorSecondaryMode(isEnabled);
         auditDetails.put("IS_ENABLE", isEnabled);
         if (isEnabled) {
            if (ADSTwoFactorHandler.isTwoFactorAuthEnabled()) {
               auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.enable_success");
               result.put("sSTATUS", "ads.admin.logon_settings.tfa_settings.enable_success");
               JSONObject enrollmentDetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
               if (enrollmentDetails.optBoolean("IS_ENROLLED")) {
                  isUserEnrolled = true;
               }
            } else {
               auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.enable_atleast_one_config");
               result.put("wSTATUS", "ads.admin.logon_settings.tfa_settings.enable_atleast_one_config");
            }
         } else {
            auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.disable_success");
            result.put("sSTATUS", "ads.admin.logon_settings.tfa_settings.disable_success");
         }

         result.put("IS_USER_ENROLLED", isUserEnrolled);
      } catch (Exception var14) {
         auditDetails.put("STATUS", "ads.admin.logon_settings.tfa_settings.disable_failed");
         result.put("eSTATUS", "ads.admin.logon_settings.tfa_settings.disable_failed");
         logger.log(Level.INFO, "Exception in enableDisableTwoFactorAuthConfig :", (Throwable)var14);
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String getEnrollmentDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject result = new JSONObject();
      JSONObject auditDetails = new JSONObject();
      String loginName = null;
      String domainName = null;
      auditDetails.put("AUDIT_NAME", "GetEnrollmentDetails");

      try {
         HttpSession session = request.getSession();
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") == null
            && session.getAttribute("TFA_LOGIN_NAME") != null
            && session.getAttribute("TFA_DOMAIN_NAME") != null) {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
            String providerName = request.getParameter("AUTH_RULE");
            JSONObject userDetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
            boolean isEnrolled = false;
            if (userDetails.optBoolean("IS_ENROLLED")) {
               isEnrolled = true;
            }

            if (isEnrolled) {
               result.put("eSTATUS", "User has already been enrolled");
               CommonUtil.setResponseText(response, result.toString());
               return null;
            }

            if (ADSTwoFactorHandler.isTwoFactorAuthEnabled() && ADSTwoFactorHandler.isTFAModeEnabled(providerName)) {
               String className = ADSTwoFactorHandler.getTwoFactorAuthClassName(providerName);
               ADSTwoFactorAuthenticator authenticator = (ADSTwoFactorAuthenticator)CommonUtil.createClassInstance(className);
               JSONObject enrollmentDetails = authenticator.getEnrollmentDetails(request);
               result.put("MODE_DETAILS", enrollmentDetails);
               auditDetails.put("ENROLLMENT_DETAILS", enrollmentDetails);
               result.put("sSTATUS", "success");
               auditDetails.put("STATUS", "success");
            } else {
               auditDetails.put("STATUS", "REDIRECT_TO_LOGIN_PAGE");
               result.put("eSTATUS", "REDIRECT_TO_LOGIN_PAGE");
            }
         } else {
            auditDetails.put("STATUS", "REDIRECT_TO_LOGIN_PAGE");
            result.put("eSTATUS", "REDIRECT_TO_LOGIN_PAGE");
         }
      } catch (Exception var14) {
         auditDetails.put("STATUS", "failed");
         logger.log(Level.INFO, "Exception in getTwoFactorEnrollmentDetails :", (Throwable)var14);
         result.put("eSTATUS", "failed");
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String sendSecretCode(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject result = new JSONObject();
      JSONObject auditDetails = new JSONObject();
      String loginName = null;
      String domainName = null;
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      auditDetails.put("AUDIT_NAME", "SendSecretCode");

      try {
         HttpSession session = request.getSession();
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") == null
            && session.getAttribute("TFA_LOGIN_NAME") != null
            && session.getAttribute("TFA_DOMAIN_NAME") != null) {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
            String providerName = request.getParameter("AUTH_RULE");
            String enrollmentKey = request.getParameter("ENROLLMENT_KEY");
            if (ADSTwoFactorHandler.isTwoFactorAuthEnabled() && ADSTwoFactorHandler.isTFAModeEnabled(providerName)) {
               String className = ADSTwoFactorHandler.getTwoFactorAuthClassName(providerName);
               ADSTwoFactorAuthenticator authenticator = (ADSTwoFactorAuthenticator)CommonUtil.createClassInstance(className);
               result = authenticator.sendSecretCode(request, response, enrollmentKey);
               if (result.has("IS_SUCCESS") && !result.getBoolean("IS_SUCCESS")) {
                  result.put("ERROR_MESSAGE", result.optString("MESSAGE", rb.getString("ads.login.twofactor.alert_unable_to_send_secret_code")));
               }
            } else {
               auditDetails.put("STATUS", "REDIRECT_TO_LOGIN_PAGE");
               result.put("eSTATUS", "REDIRECT_TO_LOGIN_PAGE");
            }
         } else {
            auditDetails.put("STATUS", "REDIRECT_TO_LOGIN_PAGE");
            result.put("eSTATUS", "REDIRECT_TO_LOGIN_PAGE");
         }
      } catch (Exception var13) {
         auditDetails.put("STATUS", "ads.login.twofactor.alert_unable_to_send_secret_code");
         logger.log(Level.INFO, "Exception in sendTwoFactorSecretCode : ", (Throwable)var13);
         result.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.alert_unable_to_send_secret_code"));
      }

      auditDetails.put("RESULT", result);
      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String verifySecretCode(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject auditDetails = new JSONObject();
      String loginName = null;
      String domainName = null;
      JSONObject result = new JSONObject();
      auditDetails.put("AUDIT_NAME", "VerifySecretCode");
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         HttpSession session = request.getSession();
         if (session.getAttribute("ADS_SESSION_LOGIN_ID") == null
            && session.getAttribute("TFA_LOGIN_NAME") != null
            && session.getAttribute("TFA_DOMAIN_NAME") != null) {
            loginName = (String)session.getAttribute("TFA_LOGIN_NAME");
            domainName = (String)session.getAttribute("TFA_DOMAIN_NAME");
            JSONObject data = new JSONObject(request.getParameter("VERIFY_AUTH"));
            String providerName = data.optString("AUTH_RULE", null);
            if (ADSTwoFactorHandler.isTwoFactorAuthEnabled() && ADSTwoFactorHandler.isTFAModeEnabled(providerName)) {
               String className = ADSTwoFactorHandler.getTwoFactorAuthClassName(providerName);
               ADSTwoFactorAuthenticator authenticator = (ADSTwoFactorAuthenticator)CommonUtil.createClassInstance(className);
               result = authenticator.validate(request, response, data);
            } else {
               result.put("eSTATUS", "REDIRECT_TO_LOGIN_PAGE");
            }
         } else {
            result.put("eSTATUS", "REDIRECT_TO_LOGIN_PAGE");
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "Exception in verifyTwoFactorSecretCode : ", (Throwable)var13);
         result.put("ERROR_MESSAGE", rb.getString(var13.getMessage()));
      }

      auditDetails.put("RESULT", result);
      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String sessionInvalidate(HttpServletRequest request, HttpServletResponse response) {
      try {
         TicketHandler ticketHandler = TicketHandler.init();
         ticketHandler.removeTicket(request, response);
         request.getSession().invalidate();
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in sessionInvalidate : ", (Throwable)var4);
      }

      return null;
   }

   public String getSelfEnrollmentConfiguration(HttpServletRequest request, HttpServletResponse response) {
      Long loginId = null;
      String loginName = null;
      String domainName = null;
      JSONObject auditDetails = new JSONObject();
      JSONObject result = new JSONObject();

      try {
         auditDetails.put("AUDIT_NAME", "GetSelfEnrollmentConfiguration");
         loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
         Properties prop = CommonUtil.getUserDetails(loginId);
         loginName = prop.getProperty("NAME");
         domainName = prop.getProperty("DOMAINNAME");
         JSONArray tfaArray = ADSTwoFactorHandler.getEnabledTwoFactorAuthConfig();
         JSONObject tfaUserDetails = ADSTwoFactorHandler.getTwoFactorAuthUserDetails(loginName, domainName);
         if (tfaUserDetails.optString("MODE_NAME").equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")
            || tfaUserDetails.optString("MODE_NAME").equalsIgnoreCase("TFA_GOOGLE_AUTHENTICATOR")
            || tfaUserDetails.optString("MODE_NAME").equalsIgnoreCase("TFA_MS_AUTHENTICATOR")) {
            tfaUserDetails.remove("ATTRIBUTE_VALUE");
         }

         if (tfaUserDetails.has("MODE_NAME")) {
            tfaUserDetails.put("MODE_NAME", tfaUserDetails.get("MODE_NAME") + "_SELF");
         }

         result.put("IS_ENABLED", ADSTwoFactorHandler.isTwoFactorAuthEnabled());
         result.put("TFA_USER_DETAILS", tfaUserDetails);
         result.put("CONFIGURED_TFA_ARRAY", tfaArray);
         result.put("TRUSTED_BROWSERS_NAVIGATION", ADSTwoFactorHandler.getTrustedBrowsersNavigation(loginName, domainName, new JSONObject()));
         result.put("TFA_COOKIE_VALIDITY", ADSTwoFactorAuthenticatorUtil.getCookieValidity());
         result.put("IS_TFA_TRUST_ENABLED", ADSTwoFactorHandler.getDefaultTrustState());
         result.put("IS_BACKUP_VERIFICATION_CODE_ENABLED", ADSTwoFactorHandler.isBackupVerificationCodeConfigured());
         result.put("BVC_NO_OF_CODES", ADSTwoFactorAuthenticatorUtil.getBVCNoOfCodes());
         result.put("IS_DOMAIN_AUTHENTICATION", !domainName.equals(CommonUtil.getApplicationDomainName()));
         ADSBackupVerificationCode.maxBVCCodes = ADSTwoFactorAuthenticatorUtil.getBVCNoOfCodes();
         ADSBackupVerificationCode.maxBVCLength = ADSTwoFactorAuthenticatorUtil.getBVCCodeLength();
         auditDetails.put("RESPONSE", result);
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in getSelfEnrollmentConfiguration :", (Throwable)var11);
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String getSelfEnrollmentDetails(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();
      JSONObject result = new JSONObject();
      auditDetails.put("AUDIT_NAME", "GetSelfEnrollmentDetails");

      try {
         String providerName = request.getParameter("AUTH_RULE");
         providerName = providerName.replace("_SELF", "");
         if (ADSTwoFactorHandler.isTwoFactorAuthEnabled() && ADSTwoFactorHandler.isTFAModeEnabled(providerName)) {
            String className = ADSTwoFactorHandler.getTwoFactorAuthClassName(providerName);
            ADSTwoFactorAuthenticator authenticator = (ADSTwoFactorAuthenticator)CommonUtil.createClassInstance(className);
            JSONObject enrollmentDetails = authenticator.getEnrollmentDetails(request);
            auditDetails.put("ENROLLMENT_DETAILS", enrollmentDetails);
            result.put("MODE_DETAILS", enrollmentDetails);
            auditDetails.put("STATUS", "success");
            result.put("sSTATUS", "success");
         } else {
            auditDetails.put("STATUS", "failed");
            result.put("eSTATUS", "failed");
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception in getEnrollmentDetails :", (Throwable)var14);
         auditDetails.put("STATUS", "failed");
         result.put("eSTATUS", "failed");
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String verifySelfEnrollmentSecretCode(HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "verifySelfEnrollmentSecretCode");
      JSONObject result = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         JSONObject data = new JSONObject(request.getParameter("VERIFY_AUTH"));
         String providerName = data.optString("AUTH_RULE", null);
         providerName = providerName.replace("_SELF", "");
         if (ADSTwoFactorHandler.isTwoFactorAuthEnabled() && ADSTwoFactorHandler.isTFAModeEnabled(providerName)) {
            String className = ADSTwoFactorHandler.getTwoFactorAuthClassName(providerName);
            ADSTwoFactorAuthenticator authenticator = (ADSTwoFactorAuthenticator)CommonUtil.createClassInstance(className);
            result = authenticator.validate(request, response, data);
         } else {
            result.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.alert_unable_to_verify_secret_code"));
         }
      } catch (Exception var15) {
         logger.log(Level.INFO, "Exception in verifySecretCode : ", (Throwable)var15);
         result.put("ERROR_MESSAGE", rb.getString(var15.getMessage()));
      }

      auditDetails.put("RESULT", result);
      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String verifySelfEnrollmentDUOAuth(HttpServletRequest request, HttpServletResponse response) throws Exception {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "VerifySelfEnrollmentDUOAuth");
      JSONObject result = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         String className = ADSTwoFactorHandler.getTwoFactorAuthClassName("TFA_DUO_AUTHENTICATOR");
         ADSTwoFactorAuthenticator authenticator = (ADSTwoFactorAuthenticator)CommonUtil.createClassInstance(className);
         result = authenticator.validate(request, response, new JSONObject());
      } catch (Exception var13) {
         logger.log(Level.INFO, "Exception in verifyDUOWebAuthenticator : ", (Throwable)var13);
         result.put("ERROR_MESSAGE", rb.getString(var13.getMessage()));
      }

      auditDetails.put("RESULT", result);
      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String sendSelfEnrollmentSecretCode(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject result = new JSONObject();
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "SendSelfEnrollmentSecretCode");
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         String providerName = request.getParameter("AUTH_RULE");
         providerName = providerName.replace("_SELF", "");
         String enrollmentKey = request.getParameter("ENROLLMENT_KEY");
         if (ADSTwoFactorHandler.isTwoFactorAuthEnabled() && ADSTwoFactorHandler.isTFAModeEnabled(providerName)) {
            String className = ADSTwoFactorHandler.getTwoFactorAuthClassName(providerName);
            ADSTwoFactorAuthenticator authenticator = (ADSTwoFactorAuthenticator)CommonUtil.createClassInstance(className);
            result = authenticator.sendSecretCode(request, response, enrollmentKey);
            if (result.has("IS_SUCCESS") && !result.getBoolean("IS_SUCCESS")) {
               result.put("ERROR_MESSAGE", result.optString("MESSAGE", rb.getString("ads.login.twofactor.alert_unable_to_send_secret_code")));
            }
         } else {
            result.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.alert_unable_to_send_secret_code"));
         }
      } catch (Exception var15) {
         logger.log(Level.INFO, "Exception in sendSecretCode : ", (Throwable)var15);
         result.put("ERROR_MESSAGE", rb.getString("ads.login.twofactor.alert_unable_to_send_secret_code"));
      }

      auditDetails.put("RESULT", result);
      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String getUserTrustedBrowsers(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject auditDetails = new JSONObject();
         auditDetails.put("AUDIT_NAME", "GetUserTrustedBrowsers");
         JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
         JSONObject tfaConfig = new JSONObject();
         Long loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
         Properties prop = CommonUtil.getUserDetails(loginId);
         String loginName = prop.getProperty("NAME");
         String domainName = prop.getProperty("DOMAINNAME");
         tfaConfig.put("TRUSTED_BROWSERS", ADSTwoFactorHandler.getUserTrustedBrowsers(request, loginName, domainName, requestDetails));
         tfaConfig.put("TRUSTED_BROWSERS_COUNT", ADSTwoFactorHandler.getNumberOfTrustedBrowsers(loginName, domainName, requestDetails));
         auditDetails.put("RESPONSE", tfaConfig);
         ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
         CommonUtil.setResponseText(response, tfaConfig.toString());
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception in getUserTrustedBrowsers :", (Throwable)var10);
      }

      return null;
   }

   public String deleteUserTrustedBrowser(HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject result = new JSONObject();
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "DeleteUserTrustedBrowser");

      try {
         JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
         JSONArray browserIds = new JSONArray(requestDetails.optString("DELETE_BROWSER_IDS", new JSONArray().toString()));
         auditDetails.put("DELETE_BROWSER_IDS", browserIds);
         ADSTwoFactorHandler.deleteTrustedBrowsers(browserIds, loginName, domainName);
         result.put("sSTATUS", "ads.admin.logon_settings.tfa_settings.settings_saved_successfully");
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception in deleteUserTrustedBrowser :", (Throwable)var12);
         result.put("sSTATUS", "ads.admin.logon_settings.tfa_settings.failed_to_save");
      }

      auditDetails.put("RESULT", result);
      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String getBackupVerificationCode(HttpServletRequest request, HttpServletResponse response) {
      JSONObject tfaConfig = new JSONObject();
      Long loginId = null;
      String loginName = null;
      String domainName = null;
      JSONObject auditDetails = new JSONObject();

      try {
         auditDetails.put("AUDIT_NAME", "GetBackupVerificationCode");
         if (ADSTwoFactorHandler.isBackupVerificationCodeConfigured()) {
            loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            tfaConfig.put("TFA_BACKUP_VERIFICATION_CODE", ADSBackupVerificationCode.getEnrollmentDetails(request, loginName, domainName));
            tfaConfig.put("IS_MAIL_CONFIGURED", MailHandler.isMailConfigured());
         }

         auditDetails.put("RESPONSE", tfaConfig);
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception in getBackupVerificationCode :", (Throwable)var9);
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, tfaConfig.toString());
      return null;
   }

   public String generateBackupVerificationCode(HttpServletRequest request, HttpServletResponse response) {
      JSONObject tfaConfig = new JSONObject();
      Long loginId = null;
      String loginName = null;
      String domainName = null;
      JSONObject auditDetails = new JSONObject();

      try {
         auditDetails.put("AUDIT_NAME", "GenerateBackupVerificationCode");
         if (ADSTwoFactorHandler.isBackupVerificationCodeConfigured()) {
            loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            tfaConfig.put("TFA_BACKUP_VERIFICATION_CODE", ADSBackupVerificationCode.generateBackupVerificationCodeDetails(request, loginName, domainName));
         }

         auditDetails.put("RESPONSE", tfaConfig);
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception in generateBackupVerificationCode:", (Throwable)var9);
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, tfaConfig.toString());
      return null;
   }

   public String exportBackupVerificationCode(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject auditDetails = new JSONObject();
         auditDetails.put("AUDIT_NAME", "ExportBackupVerificationCode");
         if (ADSTwoFactorHandler.isBackupVerificationCodeConfigured()) {
            Long loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            String loginName = prop.getProperty("NAME");
            String domainName = prop.getProperty("DOMAINNAME");
            ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
            ADSTwoFactorHandler.exportBackupVerificationCode(request, response, loginName, domainName);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in exportBackupVerificationCode:", (Throwable)var8);
      }

      return null;
   }

   public String emailBackupVerificationCode(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject result = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      Long loginId = null;
      String loginName = null;
      String domainName = null;
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "EmailBackupVerificationCode");

      try {
         if (ADSTwoFactorHandler.isBackupVerificationCodeConfigured()) {
            JSONObject requestDetails = JSONUtil.convertRequestToJSON(request);
            loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            loginName = prop.getProperty("NAME");
            domainName = prop.getProperty("DOMAINNAME");
            result = ADSTwoFactorHandler.emailBackupVerificationCode(request, loginName, domainName, requestDetails);
         }
      } catch (Exception var11) {
         result.put("ERROR_MESSAGE", "ads.login.twofactor.unable_to_send_mail");
         logger.log(Level.INFO, "Exception in emailBackupVerificationCode :", (Throwable)var11);
      }

      auditDetails.put("RESPONSE", result);
      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseText(response, result.toString());
      return null;
   }

   public String printBackupVerificationCode(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject auditDetails = new JSONObject();
         auditDetails.put("AUDIT_NAME", "PrintBackupVerificationCode");
         if (ADSTwoFactorHandler.isBackupVerificationCodeConfigured()) {
            Long loginId = (Long)request.getSession().getAttribute("ADS_SESSION_LOGIN_ID");
            Properties prop = CommonUtil.getUserDetails(loginId);
            String loginName = prop.getProperty("NAME");
            String domainName = prop.getProperty("DOMAINNAME");
            ADSTwoFactorHandler.printBackupVerificationCode(request, response, loginName, domainName);
            ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in printBackupVerificationCode:", (Throwable)var8);
      }

      return null;
   }

   public String getTwoFactorAdvancedConfig(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject auditDetails = new JSONObject();
      JSONObject advancedConfig = new JSONObject();

      try {
         auditDetails.put("AUDIT_NAME", "getTwoFactorAdvancedConfig");
         advancedConfig = ADSTwoFactorHandler.getTwoFactorAdvancedConfig();
         auditDetails.put("RESPONSE", advancedConfig);
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in getTwoFactorAuthConfig :", (Throwable)var11);
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseJSON(response, advancedConfig.toString());
      return null;
   }

   public String saveTwoFactorAdvancedConfig(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADS_SESSION_LOGIN_ID");
      Properties prop = CommonUtil.getUserDetails(loginId);
      String loginName = prop.getProperty("NAME");
      String domainName = prop.getProperty("DOMAINNAME");
      JSONObject result = new JSONObject();
      JSONObject auditDetails = new JSONObject();
      auditDetails.put("AUDIT_NAME", "SaveTwoFactorAdvancedConfig");

      try {
         JSONObject data = JSONUtil.convertRequestToJSON(request);
         Boolean isTrustBrowser = data.getBoolean("IS_TRUST_BROWSER_ENABLED");
         String trustDays = "0";
         if (isTrustBrowser) {
            trustDays = data.optString("TRUST_DAYS", null);
         }

         Integer trustValue = Integer.parseInt(trustDays);
         if (trustValue >= 0 && trustValue <= ADSTwoFactorAuthenticatorUtil.getMaxAllowedCookieValidity()) {
            CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "TFA_COOKIE_VALIDITY", trustValue.toString());
            auditDetails.put("IS_ENABLE", isTrustBrowser);
            auditDetails.put("TRUST_DAYS", trustDays);
            auditDetails.put("STATUS", "ads.admin.logon_settings.saved_succesfully");
            result.put("sSTATUS", "ads.admin.logon_settings.saved_succesfully");
         } else {
            auditDetails.put("STATUS", "ads.admin.logon_settings.save_failed");
            result.put("eSTATUS", "ads.admin.logon_settings.save_failed");
         }

         ADSSkipTwoFactorConfigInterface adsSkipTwoFactorConfigInterface = ADSObjectBuilder.getInstance().getSkipTFAImpl();
         if (data.has("IS_SKIP_TFA_ENABLED") && adsSkipTwoFactorConfigInterface != null) {
            adsSkipTwoFactorConfigInterface.saveSkipTFAConfig(data);
         }
      } catch (Exception var15) {
         auditDetails.put("STATUS", "ads.admin.logon_settings.save_failed");
         result.put("eSTATUS", "ads.admin.logon_settings.save_failed");
         logger.log(Level.INFO, "Exception in saveTwoFactorAdvancedConfig :", (Throwable)var15);
      }

      ADSTwoFactorAuthenticator.updateTwoFactorConfigAudit(request, loginName, domainName, auditDetails);
      CommonUtil.setResponseJSON(response, result.toString());
      return null;
   }

   public String checkDuoV4Status(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject duoV4Status = new JSONObject();
      ADSDuoWebAuthenticator duoWebAuthenticator = new ADSDuoWebAuthenticator();
      duoWebAuthenticator.checkDuoV4Status(request, duoV4Status);
      CommonUtil.setResponseJSON(response, duoV4Status.toString());
      return null;
   }

   public JSONObject clearDuoV4State(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject result = new JSONObject();
      ADSDuoWebAuthenticator duoWebAuthenticator = new ADSDuoWebAuthenticator();
      if (duoWebAuthenticator.clearDuoV4State(request)) {
         result.put("STATUS", "Success");
      }

      CommonUtil.setResponseJSON(response, result.toString());
      return null;
   }
}
