package com.adventnet.sym.adsm.common.webclient.api.authentication;

import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.DomainAction;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.util.ImageUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.util.CustomPolicyUtil;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;
import sun.misc.BASE64Encoder;

public class AuthHandler implements AuthConstants {
   private static final Logger LOGGER = Logger.getLogger(AuthHandler.class.getName());
   public static final Long LOGIN_AUTH_MODE_BIT = 1L;

   public static void setAutoLoginResponse(HttpServletRequest request, HttpServletResponse response, JSONObject responseObj) throws Exception {
      JSONObject autoLoginResponse = getAutoLoginResponse(request, response);
      if (autoLoginResponse.has("AUTO_LOGIN_STATUS")) {
         responseObj.put("AUTO_LOGIN_STATUS", autoLoginResponse.optString("AUTO_LOGIN_STATUS", null));
      }

      if (autoLoginResponse.has("FORWARD")) {
         responseObj.put("FORWARD", autoLoginResponse.optString("FORWARD", null));
      }

      if (request.getParameterMap().containsKey("OPERATION")) {
         responseObj.put("FORWARD", request.getParameter("OPERATION"));
      }
   }

   public static JSONObject getAutoLoginResponse(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String authToken = AuthTokenHandler.validateAndGetAutoLoginToken(request);
      request.setAttribute("AUTH_TOKEN", authToken);
      JSONObject userProps = new JSONObject();
      if (isValidToAutoLogin(request, response, authToken, userProps)) {
         doAutoLogin(request, response, userProps);
      } else {
         if (authToken != null && !authToken.equals("") && userProps.has("INVALIDATE_AUTH_TOKEN") && userProps.getBoolean("INVALIDATE_AUTH_TOKEN")) {
            AuthTokenHandler.invalidateAuthToken(authToken);
         }

         addAutoLoginAudit(request, userProps);
      }

      return userProps;
   }

   public static boolean isValidToAutoLogin(HttpServletRequest request, HttpServletResponse response, String authToken, JSONObject userProps) throws Exception {
      if (authToken != null && !authToken.equals("")) {
         authToken = AuthTokenHandler.decryptAuthToken(authToken);
         if (!AuthTokenHandler.isAuthTokenExist(authToken, userProps)) {
            userProps.put("AUTO_LOGIN_STATUS", "adssp.error.native.invalid_auth_token");
            return false;
         } else if (!MobileUtil.isAutoLoginEnabled()) {
            userProps.put("AUTO_LOGIN_STATUS", "adssp.error.native.auto_login_disabled");
            return false;
         } else if (!MobileUtil.isLoginOptEnabled() && !MobileUtil.isChangePwdOptEnabled()) {
            userProps.put("AUTO_LOGIN_STATUS", "adssp.error.native.auto_login.login_chpwd_previlege_restricted");
            return false;
         } else if (AuthTokenHandler.isExpiredAuthToken(authToken, (Long)userProps.get("GENERATED_DATE"))) {
            userProps.put("AUTO_LOGIN_STATUS", "adssp.error.native.expired_auth_token");
            return false;
         } else {
            return isValidUserAccountForLogin(request, response, authToken, userProps);
         }
      } else {
         return false;
      }
   }

   public static boolean isValidUserAccountForLogin(HttpServletRequest request, HttpServletResponse response, String authToken, JSONObject userProps) throws Exception {
      Long loginId = userProps.getLong("LOGIN_ID");
      String domainName = userProps.optString("DOMAINNAME", null);
      String userName = userProps.optString("NAME", null);
      Properties userObjProp = UserUtil.getUserObjectDetails(
         userName,
         domainName,
         new String[]{
            "pwdLastSet", "logonHours", "lockoutTime", "lockoutDuration", "accountExpires", "userAccountControl", "msDS-ResultantPSO", "userWorkstations"
         }
      );
      if (userObjProp != null) {
         String userWorkstations = (String)userObjProp.get("userWorkstations");
         Map hostDetails = (HashMap)CommonUtil.getHostDetails(request.getRemoteAddr());
         String hostName = (String)hostDetails.get("host");
         String hostAddress = (String)hostDetails.get("ip");
         if (userWorkstations != null && !userWorkstations.equals("") && !userWorkstations.contains(hostName) && !userWorkstations.contains(hostAddress)) {
            userProps.put("AUTO_LOGIN_STATUS", "adssp.login.common.error.acc_logon_to_machine_restricted");
            userProps.put("INVALIDATE_AUTH_TOKEN", false);
            return false;
         }

         Long pwdLastSetAD = Long.valueOf((String)userObjProp.get("pwdLastSet"));
         String userDn = UserUtil.getUserDNFrmAD(domainName, userName);
         if (!SelfServiceHandler.isUserAccountActive(request, userObjProp)) {
            if ("adssp.login.common.error.acc_has_restricted".equals((String)request.getAttribute("login_status"))) {
               userProps.put("INVALIDATE_AUTH_TOKEN", false);
            }

            LOGGER.log(Level.INFO, " Account Expired.");
            userProps.put("AUTO_LOGIN_STATUS", (String)request.getAttribute("login_status") + ".mob_autologin");
            return false;
         }

         if (isUserPasswordExpired(userObjProp, domainName, loginId) || pwdLastSetAD.equals(0L)) {
            LOGGER.log(
               Level.INFO, "login name " + StringUtil.maskValue(userName) + " domain name " + StringUtil.maskValue(domainName) + ": User must change password "
            );
            String apiToCall = "ChangePasswordAPI?operation=UMCP&loginName=" + userName + "&domainName=" + domainName;
            if (pwdLastSetAD.equals(0L)) {
               userProps.put("AUTO_LOGIN_STATUS", "adssp.error.native.need_to_login.need_new_password");
               userProps.put("INVALIDATE_AUTH_TOKEN", false);
               if (authToken != null && !authToken.equals("")) {
                  HttpSession session = request.getSession();
                  session.setAttribute("AUTH_TOKEN", AuthTokenHandler.encryptAuthToken(authToken));
               }
            } else {
               userProps.put("AUTO_LOGIN_STATUS", "adssp.error.native.need_to_login.password_expired");
            }

            HttpSession session = request.getSession();
            session.setAttribute("LOGIN_NAME", userName);
            session.setAttribute("DOMAIN_NAME", domainName);
            session.setAttribute("HANDLE_UMCP", true);
            session.setAttribute("ADMP_SESSION_LOGIN_ID", loginId);
            session.setAttribute("IS_UMCP_REQUEST", true);
            RequestDispatcher disp = request.getRequestDispatcher(apiToCall);
            disp.forward(request, response);
            return false;
         }

         if (AuthTokenHandler.isMismatchedPasswordLastSet((Long)userProps.get("PWD_LAST_SET"), pwdLastSetAD)) {
            LOGGER.log(Level.INFO, " Password has been changed newly in any other mode");
            AuthTokenHandler.removeAuthToken(authToken);
            userProps.put("AUTO_LOGIN_STATUS", "adssp.error.native.need_to_login.password_changed_newly");
            return false;
         }

         try {
            LicenseUtil.consumeDefaultUserLicenseIfNot(loginId);
         } catch (Exception var17) {
            LOGGER.log(Level.INFO, "License Count exceeded - " + var17.getMessage());
            return false;
         }
      }

      return true;
   }

   public static void doAutoLogin(HttpServletRequest request, HttpServletResponse response, JSONObject userProps) {
      String authToken = (String)request.getAttribute("AUTH_TOKEN");
      HttpSession session = request.getSession();
      String serviceName = null;
      String loginName = null;
      String domainName = null;
      Hashtable sessionHash = new Hashtable();
      String errMsg = "adssp.mobile.auto_login.common.success";

      try {
         Long policyId;
         try {
            session.setAttribute("AUTH_TOKEN", authToken);
            loginName = userProps.optString("NAME", null);
            domainName = userProps.optString("DOMAINNAME", null);
            Hashtable polPermission = ADMPADAuthenticator.isValidDomainUser(loginName, domainName);
            policyId = (Long)polPermission.get("policyId");
            sessionHash.put("USER_DN", (String)polPermission.get("distinguishedName"));
            sessionHash.put("userGroups", polPermission.get("userGroups"));
         } catch (LoginException var33) {
            throw new LoginException(var33.getMessage());
         } catch (Exception var34) {
            errMsg = var34.getMessage();
            errMsg = errMsg == null ? "adssp.login.common.error.invalid_login" : errMsg;
            throw new LoginException(errMsg);
         }

         if (MFAUtil.isUserBlocked(policyId, userProps.optLong("LOGIN_ID"))) {
            AuthTokenHandler.invalidateAuthToken(session);
            errMsg = "adssp.security.que.rp.ua.page.account.blocked_state";
         } else {
            DataObject accountDO = ADAuthHandler.getAccountDO(loginName, domainName, serviceName);
            if (accountDO == null || accountDO.isEmpty()) {
               try {
                  ADMPUserHandler.addDomainUser(loginName, domainName);
                  accountDO = ADAuthHandler.getAccountDO(loginName, domainName, serviceName);
               } catch (ADSSPException var31) {
                  throw new LoginException(var31.getMessage(request));
               } catch (Exception var32) {
                  throw new LoginException(var32.getMessage());
               }
            }

            new ADMPADAuthenticator().setSessionAttributes(accountDO, session, sessionHash, policyId, request);
            JSONObject responseObj = new JSONObject();
            Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            String agent = request.getHeader("user-agent");
            responseObj.put(
               "PERMITED_FIELDS",
               ADSSPAPIUtil.getPermitedFileds(request, loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"))
            );
            String apiToCall = ADSSPAPIUtil.getRequestedApi((JSONObject)responseObj.get("PERMITED_FIELDS"));
            if (apiToCall.equals("AuthenticationAPI?operation=error")) {
               AuthTokenHandler.invalidateAuthToken(session);
               errMsg = "adssp.error.native.auto_login.login_chpwd_previlege_restricted";
            }

            RequestDispatcher disp = request.getRequestDispatcher(apiToCall);
            disp.forward(request, response);
         }
      } catch (LoginException var35) {
         request.setAttribute("LOGIN_NAME", loginName);
         request.setAttribute("DOMAIN_NAME", domainName);
         errMsg = var35.getMessage();
      } catch (Exception var36) {
         errMsg = var36.getMessage();
         LOGGER.log(Level.SEVERE, ":: Exception in the doAutoLogin ::" + var36.getMessage(), (Throwable)var36);
      } finally {
         try {
            userProps.put("AUTO_LOGIN_STATUS", errMsg);
            addAutoLoginAudit(request, userProps);
         } catch (Exception var30) {
            LOGGER.log(Level.SEVERE, ":: Exception in the doAutoLogin ::" + var30.getMessage(), (Throwable)var30);
         }
      }
   }

   public static boolean isUserPolicyPermit(JSONObject userProps) throws Exception {
      String domainName = userProps.optString("DOMAINNAME", null);
      String loginName = userProps.optString("NAME", null);
      Hashtable hash = PolicyHandler.checkPermission(domainName, loginName);
      Long policyId = 0L;
      if (hash != null && hash.get("status") != null && (Boolean)hash.get("status")) {
         policyId = (Long)hash.get("policyId");
      }

      ArrayList cols = new ArrayList();
      cols.add("MOBILE_AUTO_LOGIN");
      cols.add("AUTH_TOKEN_AGE");
      Hashtable vals = APCUtil.getRequiredPCValues(policyId, cols, "SSPPolicyGeneral");
      String autoLoginEnabled = (String)vals.get("MOBILE_AUTO_LOGIN");
      userProps.put("AUTH_TOKEN_AGE", Integer.parseInt((String)vals.get("AUTH_TOKEN_AGE")));
      return autoLoginEnabled.equals("1");
   }

   public static Boolean isUserPasswordExpired(Properties userObjProp, String domainName, Long loginId) {
      Boolean ret = false;

      try {
         Long pwdExpireTime = 0L;
         if (!userObjProp.isEmpty()) {
            Long pwdNeverExpire = 65536L;
            Long uACFlag = Long.valueOf(userObjProp.get("userAccountControl") + "");
            if ((uACFlag & pwdNeverExpire) == pwdNeverExpire) {
               return false;
            }

            String resPSO = (String)userObjProp.get("msDS-ResultantPSO");
            ArrayList pso = null;
            if (resPSO != null) {
               pso = new ArrayList();
               pso.add(resPSO);
               DomainAction.addPwdSettingObjects(domainName, 1L);
            }

            String pwdLSStr = (String)userObjProp.get("pwdLastSet");
            Long pwdLastSet = !pwdLSStr.equals("0") ? CommonUtil.getTimeForPwdProp(Long.parseLong(pwdLSStr)) : 0L;
            long maxPwdDays = CustomPolicyUtil.getMaxPwdAge(pso, domainName);
            if (maxPwdDays != 0L && pwdLastSet != 0L) {
               pwdExpireTime = pwdLastSet + maxPwdDays;
               Long systemtime = System.currentTimeMillis();
               LOGGER.log(Level.INFO, "pwdExpireDate " + new Date(pwdExpireTime) + " : systemDate " + new Date(systemtime));
               if (TimeZoneUtil.dateCompare(pwdExpireTime, systemtime) < 0) {
                  ret = true;
               }
            }
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, ":: Exception in the isUserPasswordExpired ::" + var14.getMessage(), (Throwable)var14);
      }

      return ret;
   }

   public static void getHomeProps(HttpServletRequest request, JSONObject responseObj) throws Exception {
      Boolean isMultiLoginEnabled = Boolean.valueOf(ADSMPersUtil.getSyMParameter("otherLoginAttributes"));
      byte[] mobLogoImg = ImageUtil.getRawMobImage(request);
      if (mobLogoImg != null) {
         String base64String = new BASE64Encoder().encode(mobLogoImg);
         responseObj.put("RAW_IMAGE", base64String);
      }

      responseObj.put("IS_MULTI_LOGIN_ENABLED", isMultiLoginEnabled);
      responseObj.put("IS_DEFAULT_LOGO", MobileUtil.isMobDefaultLogo() && ImageUtil.isDefaultLogo(request));
      responseObj.put("LOCALE", ADSSPAPIUtil.getLocale(1L, request));
      JSONObject appCustomization = MobileUtil.getMobileAppSettings();
      if (appCustomization != null) {
         responseObj.put("APP_HOME_CUSTOMIZATION", appCustomization);
      }

      String newAppToken = request.getParameter("newAppToken");
      String oldAppToken = request.getParameter("oldAppToken");
      if (newAppToken != null && oldAppToken != null) {
         responseObj.put("IS_PUSH_CONFIGURED", PNEnrollmentHandler.isPushConfigured(oldAppToken, newAppToken));
      }

      responseObj.put("PUSH_CONFIG_ALERT_DISABLE_PERIOD", MobileUtil.getPNConfigAlertDisablePeriod());
   }

   private static void addAutoLoginAudit(HttpServletRequest request, JSONObject userProps) {
      try {
         if (userProps != null && userProps.length() > 0 && request.getSession().getAttribute("PSS_PROPS") == null) {
            String errMsg = userProps.has("AUTO_LOGIN_STATUS") ? userProps.optString("AUTO_LOGIN_STATUS", null) : null;
            if (errMsg != null && !errMsg.equals("") && !errMsg.equals("adssp.error.native.invalid_auth_token")) {
               String loginName = userProps.optString("NAME", null);
               String domainName = userProps.optString("DOMAINNAME", null);
               int loginStatus = 0;
               if (errMsg.equals("adssp.mobile.auto_login.common.success")) {
                  loginStatus = 1;
               }

               JSONObject requestObject = new JSONObject();
               com.manageengine.adssp.server.util.CommonUtil.parseRequest(request, requestObject);
               AuditAPI.getInstance()
                  .addUserAttemptsAuditLog(
                     com.manageengine.adssp.server.util.CommonUtil.getIPAddress(request),
                     SelfServiceUtil.getSSPAccessMode(requestObject),
                     loginName,
                     domainName,
                     "adssp.reports.audit_report.user_attempts.type_mob_auto_login",
                     errMsg,
                     loginStatus,
                     (Long)request.getSession().getAttribute("POLICY_ID")
                  );
            } else {
               LOGGER.log(Level.INFO, "AuthLogin Response : Invalid auth token");
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the addAutoLoginAudit ::" + var7.getMessage(), (Throwable)var7);
      }
   }

   public static String setSAMLRequest(HttpServletRequest request, Long authConfigId) {
      String samlRedirectUrl = null;

      try {
         String accessUrl = AccessURLHandler.getCustomAccessUrl();
         String relayState = accessUrl + "/samlLogin";
         String ua = request.getHeader("User-Agent").toLowerCase();
         String requestUri = request.getRequestURI();
         if (MobileUtil.isUserAgentMobile(ua) && !MobileUtil.isMobileSiteAccessRestricted("") && requestUri.contains("/m")) {
            relayState = relayState + "/mSite";
         }

         relayState = relayState + "/LOGIN_AUTH";
         JSONObject samlRequestProps = SAMLIDPAuthHandler.getIDPLoginUrl(LOGIN_AUTH_MODE_BIT, accessUrl, authConfigId, relayState);
         request.getSession().setAttribute(accessUrl, samlRequestProps.optString("IDP_SAML_REQUEST_ID", null));
         samlRedirectUrl = samlRequestProps.optString("SAML_REDIRECT_URL", null);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setSAMLRequest ::" + var8.getMessage(), (Throwable)var8);
      }

      return samlRedirectUrl;
   }

   public static String setSAMLRequest(HttpServletRequest request) {
      return setSAMLRequest(request, null);
   }

   public static void sendSAMLRequest(HttpServletRequest request, HttpServletResponse response) {
      try {
         String samlRedirectUrl = setSAMLRequest(request);
         response.sendRedirect(samlRedirectUrl);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, ":: Exception in the setSAMLRequest ::" + var3.getMessage(), (Throwable)var3);
      }
   }

   public static void logout(HttpServletRequest request, HttpServletResponse response) {
      HttpSession session = request.getSession();
      String domain = (String)session.getAttribute("DOMAIN_NAME");
      String showCaptcha = (String)session.getAttribute("showCaptcha");
      JSONObject logonAgentProps = (JSONObject)session.getAttribute("SSPR_LOGONAGENT_PROPS");
      String logonAgentId = session.getAttribute("AUTHORIZED_LOGON_AGENT_ID") != null ? (String)session.getAttribute("AUTHORIZED_LOGON_AGENT_ID") : null;

      try {
         SecurityUtil.removeCSRFCookie(request, response);
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Exception from SecurityAPI");
      }

      session.invalidate();
      if (domain != null) {
         request.getSession().setAttribute("DOMAIN_NAME", domain);
      }

      request.getSession().setAttribute("showCaptcha", showCaptcha);
      if (logonAgentProps != null) {
         request.getSession().setAttribute("SSPR_LOGONAGENT_PROPS", logonAgentProps);
      }

      if (!StringUtil.isEmpty(logonAgentId)) {
         request.getSession().setAttribute("AUTHORIZED_LOGON_AGENT_ID", logonAgentId);
      }
   }
}
