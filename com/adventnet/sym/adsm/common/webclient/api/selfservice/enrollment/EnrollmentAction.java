package com.adventnet.sym.adsm.common.webclient.api.selfservice.enrollment;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.tfa.MobileOneAuthHandler;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthConstants;
import com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword.ChangePasswordUtil;
import com.adventnet.sym.adsm.common.webclient.selfservice.implementation.ChangePasswordImpl;
import com.adventnet.sym.adsm.common.webclient.selfservice.implementation.EnrollmentImpl;
import com.adventnet.sym.adsm.common.webclient.util.ImageUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.idmf.fw.mfa.backupcode.BackupVerificationCodeAPI;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.actions.DispatchAction;
import org.json.JSONObject;

public class EnrollmentAction extends DispatchAction implements EnrollmentConstants, AuthConstants {
   private static Logger logger = Logger.getLogger(EnrollmentAction.class.getName());

   public static ActionForward enrollment(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      logger.log(Level.INFO, "API:Enrollment calling View");

      try {
         if (!ADSSPAPIUtil.isValidUserSession(request)) {
            responseObj.put(
               "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
            );
            return mapping.findForward("success");
         }

         EnrollmentImpl eImpl = new EnrollmentImpl();
         responseObj = eImpl.excute(request, false);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var6);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      EnrollmentUtil.enrollmentResponse(request, responseObj);
      return mapping.findForward("success");
   }

   public static ActionForward generateBackupCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject jObject = new JSONObject();
      String LOGIN_NAME = "";

      try {
         if (!ADSSPAPIUtil.isValidUserSession(request)) {
            jObject.put("STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY")));
            request.setAttribute("RESPONSE", jObject);
            return mapping.findForward("success");
         }

         HttpSession session = request.getSession();
         Long loginID = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (MobileUtil.isNativeApp(request)) {
            Credential credential = AuthUtil.getUserCredential();
            Properties properties = new Properties();
            Properties domainDetails = ADAuthHandler.getLoginUserDetails((Long)session.getAttribute("ADMP_SESSION_LOGIN_ID"));
            properties.put("userName", domainDetails.getProperty("LOGIN_NAME"));
            LOGIN_NAME = domainDetails.getProperty("LOGIN_NAME");
            properties.put("domainName", DomainHandler.getDomainName((Long)session.getAttribute("ADMP_SESSION_LOGIN_ID")));
            properties.put("serviceName", ADSMPersUtil.getServiceName(domainDetails.getProperty("LOGIN_NAME")));
            properties.put("isProductUser", "false");
            RestAPI.setUserCredentials(properties);
         }

         Boolean ignoreEnrollForcement = Boolean.valueOf(request.getAttribute("dontForceEnrol") + "");
         if (loginID != null && !ignoreEnrollForcement) {
            jObject.put("FORCE_ENROLL", EnrollmentHandler.getForceEnrollStatus(loginID, request));
         }

         JSONObject inputObject = new JSONObject();
         if ("true".equals(request.getParameter("generateNew"))) {
            inputObject.put("generateNew", true);
         }

         JSONObject backupCodeObject = BackupVerificationCodeAPI.getInstance().getBackupVerificationCode(inputObject);
         jObject = backupCodeObject != null && backupCodeObject.has("data") ? backupCodeObject.getJSONObject("data").getJSONObject("attributes") : jObject;
         if (EnrollmentHandler.getForceEnrollStatus(loginID, request)) {
            jObject.remove("VERIFICATION_CODE");
            jObject.put("FORCE_ENROLL", "true");
         } else {
            jObject.put("FORCE_ENROLL", "false");
         }

         jObject.put("userName", LOGIN_NAME);
         MobileOneAuthHandler.validateAndSetOneAuthTokenDetails(request);
         MobileOneAuthHandler.setMobileOneAuthDetails(request, jObject);
         jObject.put("PERMITED_FIELDS", EnrollmentUtil.getPermitedFields(request));
         jObject.put("LOCALE", EnrollmentUtil.getUserLocale(request));

         try {
            byte[] profileImageBytes = ImageUtil.getUserProfilePhoto(request);
            if (profileImageBytes != null) {
               String base64String = Base64.encodeBase64String(profileImageBytes);
               jObject.put("PROFILE_IMAGE", base64String);
            }
         } catch (Exception var13) {
            logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var13);
         }

         jObject.put("PUSH_CONFIG_ALERT_DISABLE_PERIOD", MobileUtil.getPNConfigAlertDisablePeriod());
         ADSSPAPIUtil.setResponseObjet(request, jObject);
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var14);
         jObject.put("STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY")));
      }

      request.setAttribute("RESPONSE", jObject);
      return mapping.findForward("success");
   }

   public ActionForward exportBackupCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         if (!ADSSPAPIUtil.isValidUserSession(request)) {
            responseObj.put(
               "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
            );
            return mapping.findForward("success");
         }

         HttpSession session = request.getSession();
         Long loginID = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Credential credential = AuthUtil.getUserCredential();
         Properties properties = new Properties();
         Properties domainDetails = ADAuthHandler.getLoginUserDetails((Long)session.getAttribute("ADMP_SESSION_LOGIN_ID"));
         properties.put("userName", domainDetails.getProperty("LOGIN_NAME"));
         properties.put("domainName", DomainHandler.getDomainName((Long)session.getAttribute("ADMP_SESSION_LOGIN_ID")));
         properties.put("serviceName", ADSMPersUtil.getServiceName(domainDetails.getProperty("LOGIN_NAME")));
         properties.put("isProductUser", "false");
         RestAPI.setUserCredentials(properties);
         BackupVerificationCodeAPI.getInstance().exportBackupVerificationCode(request, response);
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var11);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      return mapping.findForward("success");
   }

   public ActionForward emailBackupCode(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();

      try {
         if (!ADSSPAPIUtil.isValidUserSession(request)) {
            responseObj.put(
               "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
            );
            request.setAttribute("RESPONSE", responseObj);
            return mapping.findForward("success");
         }

         JSONObject requestObj = new JSONObject();
         HttpSession session = request.getSession();
         requestObj.put("TO_MAILID", request.getParameter("TO_MAILID"));
         Credential credential = AuthUtil.getUserCredential();
         Properties properties = new Properties();
         Properties domainDetails = ADAuthHandler.getLoginUserDetails((Long)session.getAttribute("ADMP_SESSION_LOGIN_ID"));
         properties.put("userName", domainDetails.getProperty("LOGIN_NAME"));
         properties.put("domainName", DomainHandler.getDomainName((Long)session.getAttribute("ADMP_SESSION_LOGIN_ID")));
         properties.put("serviceName", ADSMPersUtil.getServiceName(domainDetails.getProperty("LOGIN_NAME")));
         properties.put("isProductUser", "false");
         RestAPI.setUserCredentials(properties);
         responseObj = BackupVerificationCodeAPI.getInstance().emailBackupVerificationCode(requestObj);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         if (responseObj.has("ERROR_MESSAGE")) {
            responseObj.put("STATUS_MESSAGE", rb.getString(responseObj.getString("ERROR_MESSAGE")));
            responseObj.put("STATUS_TYPE", 0);
         } else {
            responseObj.put("STATUS_MESSAGE", rb.getString(responseObj.getString("SUCCESS_MESSAGE")));
            responseObj.put("STATUS_TYPE", 1);
         }

         ADSSPAPIUtil.setResponseObjet(request, responseObj);
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var12);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      request.setAttribute("RESPONSE", responseObj);
      return mapping.findForward("success");
   }

   public static ActionForward register(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObj = new JSONObject();
      logger.log(Level.INFO, "API:Enrollment calling Register");

      try {
         if (!ADSSPAPIUtil.isValidUserSession(request)) {
            responseObj.put(
               "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
            );
            return mapping.findForward("success");
         }

         EnrollmentImpl eImpl = new EnrollmentImpl();
         responseObj = eImpl.register(request);
         EnrollmentUtil.enrollmentResponse(request, responseObj);
         String oneAuthUniqueToken = (String)request.getAttribute("ONE_AUTH_UNIQUE_TOKEN");
         boolean isNewTokenGenerated = Boolean.parseBoolean(String.valueOf(request.getAttribute("IS_NEW_ONE_AUTH_UNIQUE_TOKEN_GENERATED")));
         if (oneAuthUniqueToken != null && isNewTokenGenerated) {
            responseObj.put("ONE_AUTH_UNIQUE_TOKEN", oneAuthUniqueToken);
         }
      } catch (ADSSPException var8) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var8);
         if (var8.getMessage().equalsIgnoreCase("adssp.domain_user.enrollment.status_msg.failure_update_duov4")
            || var8.getMessage().equalsIgnoreCase("adssp.security.que.rp.ua.page.account.blocked")) {
            request.getSession().invalidate();
            responseObj.put("LOAD", "N/A");
            responseObj.put("eSTATUS", var8.getMessage());
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var9);
         responseObj.put(
            "STATUS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject("adssp_api_exception", "SEVERITY_HIGH", "TYPE", "ACTIVE DIRECOTRY"))
         );
      }

      ADSSPAPIUtil.setResponseObjet(request, responseObj);
      return mapping.findForward("success");
   }

   public static ActionForward enrollApp(ActionMapping mapping, ActionForm form, HttpServletRequest request, HttpServletResponse response) throws Exception {
      Long loginId = null;
      Boolean mAppEnrolled = false;
      String loginStatus = null;
      String moduleName = "DirectoryUpdate";
      if (!LicenseManager.getInstance().isModuleLicensed(moduleName)) {
         ADSSPAPIUtil.setLicenseError(request);
         return mapping.findForward("success");
      } else {
         JSONObject responseObj = new JSONObject();
         String domainName = request.getParameter("domainName");
         String loginName = request.getParameter("userName");
         if (loginName != null) {
            loginName = loginName.trim();
         }

         String password = SecurityHandler.getDecryptedPassword(
            Boolean.parseBoolean(request.getParameter("IS_ENCRYPTED")), request.getParameter("password"), request
         );
         String oldAppToken = request.getParameter("oldAppToken");
         String newAppToken = request.getParameter("newAppToken");
         String appBundleId = request.getParameter("appBundleId");
         String deviceModel = request.getParameter("DEVICE_MODEL");
         String osVersion = request.getParameter("OS_VERSION");
         String platform = request.getHeader("User-Agent");
         if (platform.equals("NAPP_Android")) {
            platform = "ANDROID";
         } else {
            platform = "IOS";
         }

         String deviceID = com.manageengine.adssp.server.mobile.MobileUtil.getDeviceUniqueID(request);
         HttpSession session = request.getSession();
         session.setAttribute("appToken", request.getParameter("oldAppToken") + "");
         session.setAttribute("newAppToken", request.getParameter("newAppToken") + "");
         logger.log(Level.INFO, "Login Request for the user :: " + loginName);
         loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         if (loginId != null) {
            if (!StringUtil.isEmpty(newAppToken)) {
               mAppEnrolled = PNEnrollmentHandler.enrollDevice(loginId, oldAppToken, newAppToken, platform, deviceID, deviceModel, osVersion, appBundleId);
               JSONObject jsonLog = new JSONObject();
               AdventNetResourceBundle rb = com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr.getInstance().getBundle();
               jsonLog.put("ACTION_NAME", rb.getString("adssp.reports.push_notify_rep.push_notification_enrollment"));
               jsonLog.put("NAME", loginName);
               jsonLog.put("DOMAIN_NAME", domainName);
               jsonLog.put("DEVICE_MODEL", deviceModel);
               jsonLog.put("DEVICE_OS_VERSION", osVersion);
               jsonLog.put("DATE_TIME", TimeZoneUtil.getPresentDateTime((HttpServletRequest)null, null));
               jsonLog.put("STATUS", rb.getString("adssp.reports.push_notify_rep.push_notify_success"));
               LogForwarderAPI.getInstance().sendMessage(jsonLog);
            }

            if (mAppEnrolled) {
               JSONObject permissionObj = ADSSPAPIUtil.getPermitedFileds(
                  request, loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups")
               );
               String forward = permissionObj.optString("FORWARD");
               if (forward.equals("Enrollment")) {
                  EnrollmentImpl eImpl = new EnrollmentImpl();
                  responseObj = eImpl.excute(request);
               } else if (forward.equals("ChangePwd")) {
                  request.setAttribute("MOBILE_API_ACCESS", true);
                  ChangePasswordImpl cImpl = new ChangePasswordImpl();
                  responseObj = cImpl.excute(request, response);
               } else if (StringUtil.isEmpty(forward)) {
                  RequestDispatcher disp = request.getRequestDispatcher("AuthenticationAPI?operation=error");
                  disp.forward(request, response);
               }

               responseObj.put("PERMITED_FIELDS", permissionObj);
               JSONObject permit = (JSONObject)responseObj.get("PERMITED_FIELDS");
               responseObj.put("FORWARD", permit.optString("FORWARD"));
               Boolean chPwdOptEnabled = MobileUtil.isChangePwdOptEnabled();
               if (!MobileUtil.isLoginOptEnabled() && !chPwdOptEnabled) {
                  permit.put("FORWARD", "UnAvailable");
               }

               responseObj.put("PERMITED_FIELDS", permit);
               responseObj.put("PUSH_ENROLLMENT_SUCCESS", "true");
               responseObj.put("AUTO_LOGIN_STATUS", String.valueOf(MobileUtil.isAutoLoginEnabled()).toLowerCase());
               responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(loginId, request));
               boolean isNewTokenGenerated = Boolean.parseBoolean(String.valueOf(session.getAttribute("IS_NEW_AUTH_TOKEN_GENERATED")));
               if (isNewTokenGenerated) {
                  responseObj.put("AUTH_TOKEN", (String)session.getAttribute("AUTH_TOKEN"));
                  session.removeAttribute("IS_NEW_AUTH_TOKEN_GENERATED");
               }

               session.setAttribute("appToken", "");
               loginStatus = "true";

               try {
                  byte[] profileImageBytes = ImageUtil.getUserProfilePhoto(request);
                  if (profileImageBytes != null) {
                     String base64String = Base64.encodeBase64String(profileImageBytes);
                     responseObj.put("PROFILE_IMAGE", base64String);
                  }
               } catch (Exception var27) {
                  logger.log(Level.INFO, "Exception occurred :: ", (Throwable)var27);
               }
            } else {
               responseObj.put("PUSH_ENROLLMENT_SUCCESS", "false");
               responseObj.put("LOAD", "N/A");
               responseObj.put("eSTATUS", "adssp.mobile.push_common.alert.push_fail_mismatched_version");
               loginStatus = "adssp.mobile.push_common.alert.push_fail_mismatched_version";
            }
         }

         if (loginId != null) {
            ChangePasswordUtil.fetchEnrolledStatus(loginId, responseObj, request);
         } else {
            loginId = 1L;
         }

         responseObj.put("LOGIN_STATUS", loginStatus);
         if (!responseObj.has("LOCALE")) {
            responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(loginId, request));
         }

         request.setAttribute("RESPONSE", responseObj);
         return mapping.findForward("success");
      }
   }
}
