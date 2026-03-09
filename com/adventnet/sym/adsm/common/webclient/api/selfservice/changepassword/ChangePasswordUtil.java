package com.adventnet.sym.adsm.common.webclient.api.selfservice.changepassword;

import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.util.ImageUtil;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMEntityMappedAppsHandler;
import java.util.ArrayList;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ChangePasswordUtil implements ChangePasswordConstants {
   public static void changePasswordResponse(HttpServletRequest request, JSONObject responseObj) throws JSONException {
      HttpSession session = request.getSession();
      Long loginID = null;
      if (responseObj.has("LOGIN_ID")) {
         loginID = (Long)responseObj.get("LOGIN_ID");
      }

      String appToken = "";
      appToken = (String)session.getAttribute("appToken");
      if (loginID != null && appToken != null && !appToken.equals("")) {
         boolean pushUpdate = PNEnrollmentHandler.updatePushConfigure(loginID, appToken);
         responseObj.put("IS_NEW_USER", pushUpdate);
         if (pushUpdate) {
            responseObj.put("PUSH_ENROLLMENT_SUCCESS", "true");
         }

         session.setAttribute("newAppToken", appToken);
      } else {
         responseObj.put("IS_NEW_USER", true);
      }

      responseObj.put("BUILD_NO", CommonUtil.getBuildNumber());
      responseObj.put("AUTO_LOGIN_STATUS", String.valueOf(MobileUtil.isAutoLoginEnabled()).toLowerCase());
      String authToken = (String)session.getAttribute("AUTH_TOKEN");
      if (authToken != null && !authToken.equals("")) {
         boolean isNewTokenGenerated = Boolean.parseBoolean(String.valueOf(session.getAttribute("IS_NEW_AUTH_TOKEN_GENERATED")));
         if (isNewTokenGenerated) {
            responseObj.put("AUTH_TOKEN", authToken);
            session.removeAttribute("IS_NEW_AUTH_TOKEN_GENERATED");
         }
      }

      try {
         byte[] profileImageBytes = ImageUtil.getUserProfilePhoto(request);
         if (profileImageBytes != null) {
            String base64String = Base64.encodeBase64String(profileImageBytes);
            responseObj.put("PROFILE_IMAGE", base64String);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      responseObj.put("PUSH_CONFIG_ALERT_DISABLE_PERIOD", MobileUtil.getPNConfigAlertDisablePeriod());
      responseObj.put("FORWARD", "FORWARD_CHANGE_PASSWORD");
      responseObj.put("PERMITED_FIELDS", getPermitedFields(request));
      responseObj.put("LOCALE", getUserLocale(request));
      fetchEnrolledStatus(loginID, responseObj, request);
      ADSSPAPIUtil.setResponseObjet(request, responseObj);
   }

   public static void fetchEnrolledStatus(Long loginID, JSONObject responseObj, HttpServletRequest request) {
      try {
         EnrollmentHandler.isEnrolled(loginID, request);
         String isEnrolled = String.valueOf((Boolean)request.getAttribute("NATIVE_MFA_ENROLL_STATUS"));
         Boolean mayShowReset = Boolean.valueOf(request.getAttribute("mayShowReset") + "");
         Boolean ignoreEnrollForcement = Boolean.valueOf(request.getAttribute("dontForceEnrol") + "");
         if (loginID != null && !ignoreEnrollForcement) {
            responseObj.put("FORCE_ENROLL", EnrollmentHandler.getForceEnrollStatus(loginID, request));
         }

         responseObj.put("IS_ENROLLED", isEnrolled);
         Long policyId = (Long)request.getSession().getAttribute("POLICY_ID");
         if (policyId == null) {
            policyId = PolicyHandler.getPolicyId(loginID);
         }

         boolean isResetAllowed = PolicyHandler.isSSOPAllowed(policyId, "RESET_PASSWORD");
         responseObj.put("ALLOW_TO_RESET", isResetAllowed && MobileUtil.isResetOptEnabled() && mayShowReset);
         if (MobileUtil.isMobileAppSettingEnabled("FORCE_SSL_PINNING")) {
            responseObj.put("FORCE_SSL_PINNING", "true");
         }

         if (MobileUtil.isMobileAppSettingEnabled("FORCE_TLS_VALIDATION")) {
            responseObj.put("FORCE_TLS_VALIDATION", "true");
         }

         responseObj.put("ALLOW_ROOTED_DEVICES", MobileUtil.isMobileAppSettingEnabled("ALLOW_ROOTED_DEVICES"));
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static void UMCPResponse(HttpServletRequest request, JSONObject responseObj) throws JSONException {
      HttpSession session = request.getSession();
      Long loginID = (Long)responseObj.get("LOGIN_ID");
      String appToken = "";
      if (request.getParameterMap().containsKey("UPDATE_NEW_USER") && request.getParameter("UPDATE_NEW_USER").equals("true")) {
         appToken = (String)session.getAttribute("appToken");
      }

      if (appToken != null && !appToken.equals("") && loginID != null) {
         boolean pushUpdate = PNEnrollmentHandler.updatePushConfigure(loginID, appToken);
         responseObj.put("IS_NEW_USER", pushUpdate);
         if (pushUpdate) {
            responseObj.put("PUSH_ENROLLMENT_SUCCESS", "true");
         }
      } else {
         responseObj.put("IS_NEW_USER", true);
      }

      String authToken = (String)session.getAttribute("AUTH_TOKEN");
      if (authToken != null && !authToken.equals("")) {
         responseObj.put("AUTH_TOKEN", authToken);
      }

      if (!responseObj.has("LOCALE")) {
         responseObj.put("LOCALE", getUserLocale(request));
      }

      ADSSPAPIUtil.setResponseObjet(request, responseObj);
   }

   private static String getUserLocale(HttpServletRequest request) {
      Long loginId = 1L;
      HttpSession session = request.getSession();
      if (session.getAttribute("ADMP_SESSION_LOGIN_ID") != null) {
         loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      }

      return ADSSPAPIUtil.getLocale(loginId, request);
   }

   public static JSONObject getPasswordProperties(HttpServletRequest request) throws Exception {
      String loginName = (String)request.getAttribute("loginName");
      String domainName = (String)request.getAttribute("domainName");
      long policyId = (Long)request.getAttribute("policyId");
      return ADSSPAPIUtil.getPasswordProperties(loginName, domainName, policyId, request);
   }

   private static JSONObject getPermitedFields(HttpServletRequest request) throws JSONException {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      return ADSSPAPIUtil.getPermitedFileds(request, loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"));
   }

   public static JSONArray linkedAccountsList(HttpServletRequest request) throws JSONException {
      Long loginId = 0L;
      HttpSession session = request.getSession();
      if (session.getAttribute("ADMP_SESSION_LOGIN_ID") != null) {
         loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      }

      return linkedAccountsList(request, loginId);
   }

   public static JSONArray linkedAccountsList(HttpServletRequest request, long loginId) throws JSONException {
      String loginName = (String)request.getAttribute("loginName");
      long policyId = (Long)request.getAttribute("policyId");
      String operation = "change";
      return getLinkedAccounts(loginId, policyId, operation);
   }

   public static JSONArray getLinkedAccounts(long loginId, long policyId, String operation) {
      JSONObject userDetails = ADSSPUserHandler.getLogonUserDetails(loginId);
      JSONArray linkedAccounts = IDMEntityMappedAppsHandler.getMappedUserAccounts(policyId, userDetails, operation);
      addHostDisplayNameForBackwardCompatibility(linkedAccounts);
      return linkedAccounts;
   }

   public static void addHostDisplayNameForBackwardCompatibility(JSONArray linkedAccounts) {
      try {
         if (linkedAccounts != null) {
            for (int i = 0; i < linkedAccounts.length(); i++) {
               JSONObject account = linkedAccounts.getJSONObject(i);
               account.put("HOST_DISPLAY_NAME", account.optString("APPLICATION_NAME", null));
            }
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }
}
