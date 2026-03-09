package com.adventnet.sym.adsm.common.webclient.api.authentication;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.Authenticator;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.metracker.METrackHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.webclient.LoginUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.client.login.LoginServlet;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.domain.DomainTokenRegistry;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_FEATURES;
import com.manageengine.adssp.server.login.util.LoginUtil.ALLOWED_ALERT_MSGS;
import com.manageengine.adssp.server.login.util.LoginUtil.RESTRICTED_ALERT_MSGS;
import com.manageengine.adssp.server.login.validators.ADAccountValidator;
import com.manageengine.adssp.server.login.validators.AccountValidator;
import com.manageengine.adssp.server.mfa.MFAConstants.BlockingModule;
import com.manageengine.adssp.server.mfa.MFAConstants.MFAAccessModule;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AuthAction extends DispatchAction implements AuthConstants {
   private static Logger logger = Logger.getLogger(AuthAction.class.getName());

   public static ActionForward doLogin(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      logger.log(Level.INFO, "API:doLogin calling View");

      try {
         if (Boolean.valueOf(String.valueOf(request.getSession().getAttribute("HANDLE_UMCP")))) {
            request.getRequestDispatcher("/RestAPI/AuthenticationAPI?operation=login").forward(request, response);
         } else {
            LoginServlet loginServlet = new LoginServlet();
            loginServlet.login(request, response);
         }
      } catch (Exception var6) {
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      return mapping.findForward("success");
   }

   public static ActionForward mobileLoginCallBack(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         HttpSession session = request.getSession();
         JSONObject mfaClientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         JSONObject mfaStatus = mfaClientProps.optJSONObject("MFA_STATUS");
         if (mfaStatus != null && mfaStatus.optString("STATUS").equalsIgnoreCase("SUCCESS")) {
            request.getRequestDispatcher("/RestAPI/AuthenticationAPI?operation=login&" + mfaClientProps.optString("REDIRECT_URI_PARAMS"))
               .forward(request, response);
         } else {
            session.removeAttribute("MFA_PROPS");
            session.removeAttribute("MFA_CLIENT_PROPS");
            request.getRequestDispatcher("/RestAPI/AuthenticationAPI?operation=error").forward(request, response);
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var9);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      return mapping.findForward("success");
   }

   public static ActionForward login(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String loginStatus = "null";
      JSONObject responseObj = new JSONObject();
      String domainName = DomainTokenRegistry.getDomainNameForToken(request.getParameter("domainName"));
      String loginName = request.getParameter("userName");
      if (loginName != null) {
         loginName = loginName.trim();
      }

      String password = SecurityHandler.getDecryptedPassword(
         Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("password"), request
      );
      HttpSession session = request.getSession();
      session.setAttribute("appToken", request.getParameter("oldAppToken") + "");
      if (MobileUtil.isThisFeatureSupported(request, 161L, 157L)) {
         loginStatus = loginAccount(loginName, password, domainName, request, response);
      } else if (ADSSPPersUtil.getSymParamInBool("ALLOW_APP_LOGIN_WITHOUT_MFA_IN_OLD_VERSION")) {
         loginStatus = loginAccountBC(loginName, password, domainName, request, response);
      } else {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         responseObj.put("eSTATUS", rb.getString("adssp.login.mobile.update_app_exception"));
      }

      if (loginStatus.equals("true")) {
         responseObj.put("LOGIN_STATUS", "success");
         ADSSPAPIUtil.goToAuthorizedAPI(request, response);
      }

      if (!MobileUtil.isThisFeatureSupported(request, 173L, 167L)
         && (
            loginStatus.equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked_state")
               || loginStatus.equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")
         )) {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         loginStatus = rb.getString(loginStatus);
      }

      responseObj.put("FORWARD", "LOGIN");
      responseObj.put("LOGIN_STATUS", loginStatus);
      responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(1L, request));
      request.setAttribute("RESPONSE", responseObj);
      return mapping.findForward("success");
   }

   public static ActionForward logout(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      HttpSession session = request.getSession();
      String authToken = (String)session.getAttribute("AUTH_TOKEN");
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      if (authToken != null) {
         AuthTokenHandler.invalidateAuthToken(session);
      }

      String requestID = MFAUtil.getRequestIdFromSession(session);
      if (requestID != null) {
         MobileOneAuthHandler.deleteRequest(requestID);
      }

      APIAuthenticator mADAuth = new APIAuthenticator();
      if (request.getSession().getAttribute("AAA_SESSION_ID") != null) {
         mADAuth.closeAccSession((Long)request.getSession().getAttribute("AAA_SESSION_ID"));
      }

      session.invalidate();
      responseObj.put("LOGOUT_STATUS", "success");
      responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(1L, request));
      request.setAttribute("RESPONSE", responseObj);
      logger.log(Level.INFO, "Logout successfull");
      return mapping.findForward("success");
   }

   public static ActionForward isServerAlive(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         if (!request.getParameterMap().containsKey("DEVICE_ID")
            && !request.getParameterMap().containsKey("DEVICE_DETAILS")
            && !request.getParameterMap().containsKey("ONE_AUTH_UNIQUE_TOKEN")) {
            responseObj.put("MOBILE_APP_AUTH_SUPPORTED", "true");
            request.setAttribute("RESPONSE", responseObj);
            return mapping.findForward("success");
         }

         String androidID = request.getParameter("ANDROID_ID");
         String deviceID = "";
         if (request.getParameterMap().containsKey("DEVICE_ID")) {
            deviceID = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceID(request);
         }

         if (request.getParameter("DEVICE_DETAILS") != null && request.getParameter("DEVICE_DETAILS").equals("true")) {
            int providerId = 0;
            String deviceOS = request.getHeader("User-Agent");
            byte var12;
            if (deviceOS.equals("NAPP_Android")) {
               var12 = 2;
            } else {
               var12 = 1;
            }

            String deviceModel = request.getParameter("DEVICE_MODEL") != null ? request.getParameter("DEVICE_MODEL") : "";
            String osVersion = request.getParameter("OS_VERSION") != null ? request.getParameter("OS_VERSION") : "";
            if (METrackHandler.enrollDeviceDetails(var12, deviceModel, deviceID, osVersion)) {
               logger.log(Level.INFO, "METrack Device details are updated");
            } else {
               logger.log(Level.INFO, "Exception occured while updating METrack device details");
            }
         }

         if (request.getParameterMap().containsKey("NEWLY_INSTALLED")) {
            logger.log(Level.INFO, "newly installed true");
            if (!StringUtil.isEmpty(deviceID)) {
               PNEnrollmentHandler.removeOldTokenEntry(deviceID);
               Long loginID = MobileOneAuthHandler.getLoginIDForDeviceID(deviceID);
               Long enrolledValues = MobileOneAuthHandler.getEnrolledValuesForDevice(deviceID);
               MobileOneAuthHandler.removeOldEnrollment(deviceID);
               MobileOneAuthHandler.removeOneAuthEnrollment(loginID, enrolledValues);
            }

            if (!StringUtil.isEmpty(androidID)) {
               PNEnrollmentHandler.removeOldTokenEntry(androidID);
               Long loginID = MobileOneAuthHandler.getLoginIDForDeviceID(androidID);
               Long enrolledValues = MobileOneAuthHandler.getEnrolledValuesForDevice(androidID);
               MobileOneAuthHandler.removeOldEnrollment(androidID);
               MobileOneAuthHandler.removeOneAuthEnrollment(loginID, enrolledValues);
            }
         } else {
            MobileOneAuthHandler.validateAndSetOneAuthTokenDetails(request);
            String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
            if (!MobileOneAuthHandler.isOneAuthTokenValid(oneAuthUniqueToken, deviceID)) {
               Long loginId = MobileOneAuthHandler.getLoginIDForDeviceID(deviceID);
               Long enrolledValues = MobileOneAuthHandler.getEnrolledValuesForDevice(deviceID);
               MobileOneAuthHandler.removeOldEnrollment(deviceID);
               MobileOneAuthHandler.removeOneAuthEnrollment(loginId, enrolledValues);
            }

            if (!StringUtil.isEmpty(androidID) && !MobileOneAuthHandler.isOneAuthTokenValid(oneAuthUniqueToken, androidID)) {
               Long loginId = MobileOneAuthHandler.getLoginIDForDeviceID(androidID);
               Long enrolledValues = MobileOneAuthHandler.getEnrolledValuesForDevice(androidID);
               MobileOneAuthHandler.removeOldEnrollment(androidID);
               MobileOneAuthHandler.removeOneAuthEnrollment(loginId, enrolledValues);
            }
         }

         responseObj.put("USE_ANDROID_ID", true);
         responseObj.put("MOBILE_APP_AUTH_SUPPORTED", "true");
         responseObj.put("REQUEST_TIMEOUT", ADSSPPersUtil.getSyMParameter("REQUEST_TIMEOUT"));
         responseObj.put("SERVER_STATUS", "success");
         responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(1L, request));
         if (com.manageengine.adssp.server.mobile.MobileUtil.isMobileAppSettingEnabled("FORCE_SSL_PINNING")) {
            responseObj.put("FORCE_SSL_PINNING", "true");
         }

         if (com.manageengine.adssp.server.mobile.MobileUtil.isMobileAppSettingEnabled("FORCE_TLS_VALIDATION")) {
            responseObj.put("FORCE_TLS_VALIDATION", "true");
         }

         request.setAttribute("RESPONSE", responseObj);
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var11);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
         request.setAttribute("RESPONSE", responseObj);
      }

      return mapping.findForward("success");
   }

   public static ActionForward domainList(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObj = new JSONObject();

      try {
         HttpSession session = request.getSession();
         String newAppToken = (String)session.getAttribute("newAppToken");
         String oldAppToken = (String)session.getAttribute("appToken");
         APIAuthenticator mADAuth = new APIAuthenticator();
         if (request.getSession().getAttribute("AAA_SESSION_ID") != null) {
            mADAuth.closeAccSession((Long)request.getSession().getAttribute("AAA_SESSION_ID"));
         }

         session.invalidate();
         ArrayList logonList = DomainUtil.getDropDownDomains(true, request);
         String captcha = ADSSPPersUtil.getSyMParameter("SHOW_CAPTCHA_LOGIN_PAGE");
         responseObj.put("CAPTCHA", captcha);
         responseObj.put("SHOW_DOMAIN", String.valueOf(MobileUtil.showDomainList()));
         responseObj.put("DOMAIN_LIST", logonList);
         responseObj.put("DEFAULT_DOMAIN", "");
         responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(1L, request));
         String deviceID = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceID(request);
         if (com.manageengine.adssp.server.mobile.MobileUtil.isMobileAppSettingEnabled("FORCE_SSL_PINNING")) {
            responseObj.put("FORCE_SSL_PINNING", "true");
         }

         if (com.manageengine.adssp.server.mobile.MobileUtil.isMobileAppSettingEnabled("FORCE_TLS_VALIDATION")) {
            responseObj.put("FORCE_TLS_VALIDATION", "true");
         }

         if (MobileUtil.isNativeApp(request) && request.getParameterMap().containsKey("NEWLY_INSTALLED")) {
            cleanOlderAppDetails(deviceID, responseObj);
         }

         responseObj.put(
            "PRODUCT_MFA_PWDLESS_LOGIN",
            MFAUtil.isProductPwdlessLoginEnabledForAnyPolicy() && LicenseComponentUtil.isFeatureLicensed(LICENSE_FEATURES.PASSWORDLESS_APPLICATION_MFA)
         );

         try {
            if (MobileUtil.isThisFeatureSupported(request, 145L, 141L)) {
               SecurityHandler.setEncryptionKeyDetails(request.getSession(), responseObj);
            }
         } catch (Exception var13) {
            logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var13);
         }

         if (newAppToken != null) {
            request.getSession().setAttribute("newAppToken", newAppToken);
         }

         if (oldAppToken != null) {
            request.getSession().setAttribute("appToken", oldAppToken);
         }

         request.setAttribute("RESPONSE", responseObj);
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var14);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
         request.setAttribute("RESPONSE", responseObj);
      }

      return mapping.findForward("success");
   }

   public static void cleanOlderAppDetails(String deviceUniqueId, JSONObject responseObj) throws Exception {
      logger.log(Level.INFO, "newly installed true");
      if (deviceUniqueId != null && !deviceUniqueId.equals("")) {
         PNEnrollmentHandler.removeOldTokenEntry(deviceUniqueId);
         Long loginID = MobileOneAuthHandler.getLoginIDForDeviceID(deviceUniqueId);
         Long enrolledValues = MobileOneAuthHandler.getEnrolledValuesForDevice(deviceUniqueId);
         MobileOneAuthHandler.removeOldEnrollment(deviceUniqueId);
         MobileOneAuthHandler.removeOneAuthEnrollment(loginID, enrolledValues);
         responseObj.put("NEW_INSTALLATION_SUCCESS", "true");
      }
   }

   public static ActionForward error(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObj = new JSONObject();

      try {
         logger.log(Level.INFO, "API: Error -Not authorized to view the content ");
         String message = "adssp.common.error.not_authorized";
         JSONObject status = ADSSPAPIUtil.getStatusObject(message, "SEVERITY_HIGH", "ERROR", "ACTIVE DIRECTORY");
         JSONArray statusArray = new JSONArray();
         statusArray.put(status);
         String requireHomeProps = String.valueOf(request.getAttribute("homePropsAPICall"));
         if (requireHomeProps != null && requireHomeProps.equalsIgnoreCase("true")) {
            AuthHandler.getHomeProps(request, responseObj);
         }

         responseObj.put("STATUS", statusArray);
         Long loginID = 1L;
         if (request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID") != null) {
            loginID = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
         }

         request.getSession().invalidate();
         responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(loginID, request));
         request.setAttribute("RESPONSE", responseObj);
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var10);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
         request.setAttribute("RESPONSE", responseObj);
      }

      return mapping.findForward("success");
   }

   public static ActionForward homeProps(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws JSONException {
      JSONObject responseObj = new JSONObject();

      try {
         String newAppToken = request.getParameter("newAppToken");
         String oldAppToken = request.getParameter("oldAppToken");
         String currentDeviceId = request.getParameter("CURRENT_DEVICE_ID");
         String oldDeviceId = request.getParameter("OLD_DEVICE_ID");
         String deviceID = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceID(request);
         if (newAppToken != null) {
            HttpSession session = request.getSession();
            session.setAttribute("newAppToken", newAppToken);
         }

         if (oldAppToken != null) {
            HttpSession session = request.getSession();
            session.setAttribute("appToken", oldAppToken);
         }

         if (currentDeviceId != null && oldDeviceId != null && !currentDeviceId.equals("") && !oldDeviceId.equals("") && !currentDeviceId.equals(oldDeviceId)) {
            logger.log(Level.INFO, "Updating Device Id......");
            MobileUtil.updateDeviceId(oldDeviceId, currentDeviceId);
            responseObj.put("USE_DEVICE_ID", currentDeviceId);
         }

         AuthHandler.getHomeProps(request, responseObj);
         request.setAttribute("homePropsAPICall", "true");
         if (MobileUtil.isNativeApp(request) && request.getParameterMap().containsKey("NEWLY_INSTALLED")) {
            cleanOlderAppDetails(deviceID, responseObj);
         }

         AuthHandler.setAutoLoginResponse(request, response, responseObj);
         MobileOneAuthHandler.validateAndSetOneAuthTokenDetails(request);
         MobileOneAuthHandler.setMobileOneAuthDetails(request, responseObj);
         if (com.manageengine.adssp.server.mobile.MobileUtil.isMobileAppSettingEnabled("FORCE_SSL_PINNING")) {
            responseObj.put("FORCE_SSL_PINNING", "true");
         }

         if (com.manageengine.adssp.server.mobile.MobileUtil.isMobileAppSettingEnabled("FORCE_TLS_VALIDATION")) {
            responseObj.put("FORCE_TLS_VALIDATION", "true");
         }

         responseObj.put("BUILD_NO", CommonUtil.getBuildNumber());
         responseObj.put("ALLOW_ROOTED_DEVICES", MobileUtil.isRootedDeviceAllowed());
         responseObj.put("REQUEST_TIMEOUT", ADSSPPersUtil.getSyMParameter("REQUEST_TIMEOUT"));
         request.setAttribute("RESPONSE", responseObj);
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var11);
      }

      return mapping.findForward("success");
   }

   public static String loginAccountBC(String loginName, String password, String domainName, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String loginStatus = "null";
      JSONObject responseObj = new JSONObject();

      try {
         APIAuthenticator mADAuth = new APIAuthenticator();
         mADAuth.init(loginName, password, domainName, request);
         if (mADAuth.userLoggedOnCount(loginName, domainName) > 0) {
            throw new LoginException("adssp.login.common.error.user_already_loggedin");
         }

         if (mADAuth.authenticate()) {
            mADAuth.createUserPrincipal();
            request.getSession().setAttribute("AAA_SESSION_ID", mADAuth.createAccSession(request));
            loginStatus = "true";
            HttpSession session = request.getSession();
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            if (MobileUtil.isAutoLoginEnabled() && loginId != null) {
               AuthTokenHandler.generateAuthToken(loginId, null, session, request, responseObj, true);
            }

            String deviceUniqueId = request.getParameter("DEVICE_UNIQUE_ID");
            if (deviceUniqueId != null) {
               MobileOneAuthHandler.checkOneAuthEnrollment(loginId, deviceUniqueId);
            }
         }

         if (Boolean.valueOf((String)request.getSession().getAttribute("isUMCPYetToBeAudited"))) {
            Authenticator auth = new Authenticator();
            auth.umcpAudit(request.getSession());
         }
      } catch (LoginException var11) {
         if (var11.getMessage().equals("adssp.login.common.error.must_change_pwd") && LoginUtil.isUserAllowedToChangePwd(request)) {
            logger.log(Level.INFO, "User must change password ");
            request.getSession().setAttribute("HANDLE_UMCP", true);
            request.getSession().setAttribute("IS_UMCP_REQUEST", true);
            loginName = (String)request.getAttribute("LOGIN_NAME");
            domainName = (String)request.getAttribute("DOMAIN_NAME");
            String apiToCall = "ChangePasswordAPI?operation=UMCP&loginName=" + URLEncoder.encode(loginName) + "&domainName=" + URLEncoder.encode(domainName);
            String deviceId = request.getParameter("DEVICE_UNIQUE_ID");
            if (deviceId != null) {
               Long loginIdx = ADMPUserHandler.getLoginId(loginName, domainName);
               MobileOneAuthHandler.checkOneAuthEnrollment(loginIdx, deviceId);
            }

            RequestDispatcher disp = request.getRequestDispatcher(apiToCall);
            disp.forward(request, response);
         }

         logger.log(Level.INFO, "API: login - Exception occured :: " + var11.getMessage());
         responseObj.put("FORWARD", "LOGIN");
         if ("adssp.login.common.error.incorrect_password".equals(var11.getMessage())) {
            loginStatus = com.manageengine.adssp.server.login.util.LoginUtil.enrollPrimaryFailure(loginName, domainName, request);
            responseObj.put("LOGIN_STATUS", loginStatus);
         } else if (!ALLOWED_ALERT_MSGS.has(var11.getMessage())
            && RESTRICTED_ALERT_MSGS.has(var11.getMessage())
            && ADSSPPersUtil.isUserEnumerationEnabled()
            && ADSSPPersUtil.isUserEnumerationForced()) {
            responseObj.put("LOGIN_STATUS", "adssp.login.common.error.invalid_login");
            loginStatus = "adssp.login.common.error.invalid_login";
         } else {
            responseObj.put("LOGIN_STATUS", var11.getMessage());
            if (!loginStatus.equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")) {
               loginStatus = var11.getMessage();
            }
         }
      } catch (Exception var12) {
         loginStatus = var12.getMessage();
         logger.log(Level.INFO, "API: login - Exception occurred :: " + var12.getMessage(), (Throwable)var12);
      }

      return loginStatus;
   }

   public static String loginAccount(String loginName, String password, String domainName, HttpServletRequest request, HttpServletResponse response) throws Exception {
      String loginStatus = "null";
      JSONObject responseObj = new JSONObject();
      HttpSession session = request.getSession();
      APIAuthenticator mADAuth = new APIAuthenticator();

      try {
         if (ADSSPAPIUtil.isMobileAppURIAuthenticated(request)) {
            if (!Boolean.valueOf(String.valueOf(session.getAttribute("HANDLE_UMCP")))) {
               throw new LoginException("adssp.login.common.error.user_already_loggedin");
            }

            loginName = (String)session.getAttribute("LOGIN_NAME");
            domainName = (String)session.getAttribute("DOMAIN_NAME");
         }

         mADAuth.init(loginName, password, domainName, request);
         boolean isAuthenticated = false;
         if (request.getParameter("AUTHRULE_NAME") != null && request.getParameter("AUTHRULE_NAME").equalsIgnoreCase("RSAAuthenticator")) {
            String operation = (String)session.getAttribute("PSS_OPERATION");
            if (operation != null && operation.equalsIgnoreCase("twofactor") && session.getAttribute("MFA_CLIENT_PROPS") != null) {
               JSONObject mfaClientProps = (JSONObject)session.getAttribute("MFA_CLIENT_PROPS");
               JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
               if (!loginName.equalsIgnoreCase(mfaProps.optString("DOMAIN_USER_NAME", null))
                  || !domainName.equalsIgnoreCase(mfaProps.optString("DOMAIN_NAME", null))) {
                  throw new LoginException("adssp.login.common.error.tfa.session_attrib_differs");
               }

               if (mfaClientProps != null && mfaClientProps.has("MFA_STATUS")) {
                  JSONObject mfaStatus = mfaClientProps.optJSONObject("MFA_STATUS");
                  session.removeAttribute("MFA_PROPS");
                  session.removeAttribute("MFA_CLIENT_PROPS");
                  Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
                  if (loginId != null && !EnrollmentHandler.getForceEnrollStatus(loginId, request)) {
                     session.removeAttribute("BLOCKING_MODULE_TYPE");
                     session.removeAttribute("IS_MODULE_BLOCKING_ENABLED");
                  }

                  if (!mfaStatus.optString("STATUS").equalsIgnoreCase("SUCCESS")) {
                     throw new LoginException(mfaStatus.optString("STATUS_MESSAGE"));
                  }

                  isAuthenticated = true;
                  if (mfaClientProps.has("AUDIT_TYPE")) {
                     String errMsg = "";
                     String auditType = "adssp.reports.audit_report.user_attempts.type_manual_login_text";
                     int status = 1;
                     JSONObject requestObject = new JSONObject();
                     com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
                     AuditAPI.getInstance()
                        .addUserAttemptsAuditLog(
                           com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request),
                           SelfServiceUtil.getSSPAccessMode(requestObject),
                           loginName,
                           domainName,
                           auditType,
                           errMsg,
                           status,
                           (Long)session.getAttribute("POLICY_ID")
                        );
                  }

                  if (loginId == null) {
                     if (mADAuth.userLoggedOnCount(loginName, domainName) > 0) {
                        throw new LoginException("adssp.login.common.error.user_already_loggedin");
                     }

                     String serviceName = null;
                     AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
                     Hashtable sessionHash = new Hashtable();

                     try {
                        Hashtable polPermission = ADMPADAuthenticator.isValidDomainUser(loginName, domainName);
                        Long policyId = (Long)polPermission.get("policyId");
                        sessionHash.put("USER_DN", (String)polPermission.get("distinguishedName"));
                        sessionHash.put("userGroups", polPermission.get("userGroups"));
                        DataObject accountDO = ADAuthHandler.getAccountDO(loginName, domainName, serviceName);
                        if (accountDO != null && !accountDO.isEmpty()) {
                           Row row = accountDO.getRow("AaaLogin");
                           Long userId = (Long)row.get("LOGIN_ID");

                           try {
                              LicenseUtil.consumeDefaultUserLicenseIfNot(loginId);
                           } catch (Exception var24) {
                              throw new LoginException("adssp.exception.java.license.license_exceeded_contact_admin");
                           }
                        } else {
                           try {
                              ADMPUserHandler.addDomainUser(loginName, domainName);
                              accountDO = ADAuthHandler.getAccountDO(loginName, domainName, serviceName);
                           } catch (ADSSPException var25) {
                              throw new LoginException(var25.getMessage(request));
                           } catch (Exception var26) {
                              throw new LoginException(var26.getMessage());
                           }
                        }

                        mADAuth.setSessionAttributes(accountDO, session, sessionHash, policyId, domainName);
                        mADAuth.createUserPrincipal();
                     } catch (Exception var27) {
                        throw new LoginException("adssp.login.common.error.invalid_login");
                     }
                  }

                  if (session.getAttribute("PWD_EXPIRED") != null) {
                     request.setAttribute("DOMAIN_NAME", domainName);
                     request.setAttribute("LOGIN_NAME", loginName);
                     throw new LoginException("adssp.login.common.error.must_change_pwd");
                  }
               }
            }
         } else {
            if (mADAuth.userLoggedOnCount(loginName, domainName) > 0) {
               throw new LoginException("adssp.login.common.error.user_already_loggedin");
            }

            if (mADAuth.authenticate()) {
               Long loginIdx = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
               Long policyId = session.getAttribute("POLICY_ID") != null ? (Long)session.getAttribute("POLICY_ID") : new Long(-1L);
               if (!Boolean.valueOf(String.valueOf(session.getAttribute("HANDLE_UMCP")))) {
                  CheckTFA(request, loginIdx, policyId, response, loginName, domainName);
               }

               isAuthenticated = session.getAttribute("MFA_CLIENT_PROPS") == null;
            }
         }

         if (isAuthenticated) {
            loginStatus = "true";
            Long loginIdx = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            if (MobileUtil.isAutoLoginEnabled() && loginIdx != null) {
               String deviceID = com.manageengine.adssp.server.mobile.MobileUtil.isAutoLoginTokenHashSupportedNativeApp(request)
                  ? com.manageengine.adssp.server.mobile.MobileUtil.getDeviceID(request)
                  : null;
               AuthTokenHandler.generateAuthToken(loginIdx, deviceID, session, request, responseObj, true);
            }

            String deviceID = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceUniqueID(request);
            if (deviceID != null) {
               MobileOneAuthHandler.checkOneAuthEnrollment(loginIdx, deviceID);
            }

            mADAuth.createUserPrincipal();
            session.setAttribute("AAA_SESSION_ID", mADAuth.createAccSession(request));
         }

         if (Boolean.valueOf((String)session.getAttribute("isUMCPYetToBeAudited"))) {
            Authenticator auth = new Authenticator();
            auth.umcpAudit(session);
         }
      } catch (LoginException var28) {
         if (var28.getMessage().equals("adssp.login.common.error.must_change_pwd") && LoginUtil.isUserAllowedToChangePwd(request)) {
            logger.log(Level.INFO, "User must change password ");
            session.setAttribute("HANDLE_UMCP", true);
            session.setAttribute("IS_UMCP_REQUEST", true);
            session.setAttribute("PWD_EXPIRED", true);
            AccountValidator validator = new ADAccountValidator(loginName, domainName);
            validator.validate();
            if (validator.isAccountValid() && validator.isLoginAllowed()) {
               Long loginIdxx = validator.getLoginId();
               Long policyId = ((ADAccountValidator)validator).getPolicyId();
               if (request != null && request.getParameter("AUTHRULE_NAME") != null && !request.getParameter("AUTHRULE_NAME").equals("RSAAuthenticator")) {
                  CheckTFA(request, loginIdxx, policyId, response, loginName, domainName);
               }
            }

            if (session.getAttribute("MFA_CLIENT_PROPS") == null) {
               loginName = (String)request.getAttribute("LOGIN_NAME");
               domainName = (String)request.getAttribute("DOMAIN_NAME");
               Long loginIdxx = ADMPUserHandler.getLoginId(loginName, domainName);
               session.setAttribute("DOMAIN_NAME", domainName);
               session.setAttribute("LOGIN_NAME", loginName);
               session.setAttribute("ADMP_SESSION_LOGIN_ID", loginIdxx);
               String apiToCall = "ChangePasswordAPI?operation=UMCP&loginName=" + URLEncoder.encode(loginName) + "&domainName=" + URLEncoder.encode(domainName);
               String deviceID = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceUniqueID(request);
               if (deviceID != null) {
                  MobileOneAuthHandler.checkOneAuthEnrollment(loginIdxx, deviceID);
               }

               RequestDispatcher disp = request.getRequestDispatcher(apiToCall);
               disp.forward(request, response);
            }
         } else {
            logger.log(Level.SEVERE, "API: login - Exception occured :: " + var28.getMessage());
            responseObj.put("FORWARD", "LOGIN");
            if ("adssp.login.common.error.incorrect_password".equals(var28.getMessage())) {
               loginStatus = com.manageengine.adssp.server.login.util.LoginUtil.enrollPrimaryFailure(loginName, domainName, request);
               responseObj.put("LOGIN_STATUS", loginStatus);
            } else if (!var28.getMessage().equalsIgnoreCase("USER_NOT_FOUND")
               && (
                  ALLOWED_ALERT_MSGS.has(var28.getMessage())
                     || !RESTRICTED_ALERT_MSGS.has(var28.getMessage())
                     || !ADSSPPersUtil.isUserEnumerationEnabled()
                     || !ADSSPPersUtil.isUserEnumerationForced()
               )) {
               responseObj.put("LOGIN_STATUS", var28.getMessage());
               if (!loginStatus.equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")) {
                  loginStatus = var28.getMessage();
               }
            } else {
               responseObj.put("LOGIN_STATUS", "adssp.login.common.error.invalid_login");
               loginStatus = "adssp.login.common.error.invalid_login";
            }

            if (session.getAttribute("AAA_SESSION_ID") != null) {
               mADAuth.closeAccSession((Long)session.getAttribute("AAA_SESSION_ID"));
            }

            session.removeAttribute("ADMP_SESSION_LOGIN_ID");
         }
      } catch (Exception var29) {
         loginStatus = var29.getMessage();
         session.removeAttribute("ADMP_SESSION_LOGIN_ID");
         logger.log(Level.SEVERE, "API: login - Exception occured :: " + var29.getMessage());
      }

      return loginStatus;
   }

   private static void CheckTFA(HttpServletRequest request, Long loginId, Long policyId, HttpServletResponse response, String loginName, String domainName) throws Exception {
      HttpSession session = request.getSession();
      JSONObject requestObject = new JSONObject();
      com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
      MFAUtil.parseRequest(request, requestObject);
      JSONArray authDetails = MFAConfigurationHandler.getIdentityDetails(policyId, requestObject, true, "LOGIN", "PRODUCT", true);
      if (authDetails.length() > 0) {
         JSONArray colNames = new JSONArray()
            .put("PRODUCT_MFA_NO_OF_FACTORS")
            .put("SSO_APPS_MFA_NO_OF_FACTORS")
            .put("PRODUCT_MFA_SESSION_EXPIRY_TIME")
            .put("SSO_APPS_MFA_SESSION_EXPIRY_TIME")
            .put("HIDE_CAPTCHA")
            .put("PRODUCT_MFA_SESSION_EXPIRY")
            .put("ENABLE_SSO_APPS_MFA_SESSION_EXPIRY")
            .put("SSO_APPS_MFA_SKIP_AND_ENROLL")
            .put("TFA_COOKIE_VALIDITY")
            .put("SSO_APPS_MFA_TRUST_VALIDITY")
            .put("SKIP_CHOOSE_RECIPIENT")
            .put("PRODUCT_MFA_SKIP_AND_ENROLL");
         JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         int noOfFactors = colValues.optInt("PRODUCT_MFA_NO_OF_FACTORS", 1);
         String sessionExpiryTime = colValues.get("PRODUCT_MFA_SESSION_EXPIRY").equals("1") ? (String)colValues.get("PRODUCT_MFA_SESSION_EXPIRY_TIME") : "-1";
         EnrollmentToken enrollmentToken = com.manageengine.adssp.server.login.util.LoginUtil.getLoginEnrollmentToken(
            loginId, policyId, authDetails, MFAAccessModule.PRODUCT_LOGIN_MODULE_ID, noOfFactors, requestObject
         );
         session.setAttribute("ENROLLMENT_TOKEN", enrollmentToken);
         session.setAttribute("MFA_PROPS", null);
         Boolean isModuleEnabled = MFAUtil.isModuleEnabled(policyId, BlockingModule.PORTAL_LOGIN_MFA.getBitValue());
         session.setAttribute("IS_MODULE_BLOCKING_ENABLED", isModuleEnabled);
         session.setAttribute("BLOCKING_MODULE_TYPE", BlockingModule.PORTAL_LOGIN_MFA.getBitValue());
         if (!enrollmentToken.isEnrolled()) {
            Boolean skipTFAAndEnroll = colValues.optBoolean("PRODUCT_MFA_SKIP_AND_ENROLL");
            if (!skipTFAAndEnroll || !enrollmentToken.isAbleToEnroll()) {
               EnrollmentHandler.getProductEnrollmentToken(loginId, policyId, new JSONObject());
               String errMsg = "adssp.login.tfa.tfa_not_configured";
               String auditType = "adssp.reports.audit_report.user_attempts.type_manual_login_text";
               Long auditPolicyId = policyId != null ? policyId : -1L;
               AuditAPI.getInstance()
                  .addUserAttemptsAuditLog(
                     requestObject.optString("IP_ADDRESS"),
                     SelfServiceUtil.getSSPAccessMode(requestObject),
                     loginName,
                     domainName,
                     auditType,
                     errMsg,
                     0,
                     auditPolicyId
                  );
               session.removeAttribute("ADMP_SESSION_LOGIN_ID");
               throw new LoginException(errMsg);
            }

            session.setAttribute("IS_TFA_SKIPPED_USER", true);
            session.setAttribute("SESSION_EXPIRY_TIME", sessionExpiryTime);
         }

         if (enrollmentToken.isPartiallyEnrolled()) {
            requestObject.put("SHOW_TRUST", false);
            requestObject.put("ERROR_API", "AuthenticationAPI?operation=error");
            requestObject.put("MFA_NO_OF_FACTORS", noOfFactors);
            JSONObject mfaProps = com.manageengine.adssp.server.login.util.LoginUtil.constructLoginMFAProps(enrollmentToken, requestObject, colValues);
            session.setAttribute("SESSION_EXPIRY_TIME", sessionExpiryTime);
            session.setAttribute("MFA_CLIENT_PROPS", mfaProps);
            session.removeAttribute("ADMP_SESSION_LOGIN_ID");
            session.setAttribute("PSS_OPERATION", "twoFactor");
            if (MobileUtil.isNativeApp(request)) {
               request.setAttribute("init", true);
               request.getRequestDispatcher("/ServletAPI/accounts/mfa").forward(request, response);
            }
         }
      }
   }

   public static ActionForward twofactor(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws JSONException {
      String forward = "twofactor";

      try {
         if (request.getSession().getAttribute("AUTH_STATUS") == null
            || request.getParameter("LOGIN_NAME") == null
            || request.getParameter("DOMAIN_NAME") == null) {
            RequestDispatcher disp = request.getRequestDispatcher("");
            disp.forward(request, response);
            return mapping.findForward(null);
         }

         request.setAttribute("LOGIN_NAME", request.getParameter("LOGIN_NAME"));
         request.setAttribute("DOMAIN_NAME", request.getParameter("DOMAIN_NAME"));
         if (request.getParameter("message") != null) {
            request.setAttribute("message", request.getParameter("message"));
            request.setAttribute("messageType", request.getParameter("messageType"));
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var6);
      }

      return mapping.findForward(forward);
   }

   public static ActionForward twofactorLogin(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws JSONException {
      try {
         if (request.getSession().getAttribute("AUTH_STATUS") == null
            || request.getParameter("j_username") == null
            || request.getParameter("j_password") == null) {
            RequestDispatcher disp = request.getRequestDispatcher("");
            disp.forward(request, response);
            return mapping.findForward(null);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var5);
      }

      return mapping.findForward(null);
   }
}
