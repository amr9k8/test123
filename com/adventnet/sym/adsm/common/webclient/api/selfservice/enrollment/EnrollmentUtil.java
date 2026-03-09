package com.adventnet.sym.adsm.common.webclient.api.selfservice.enrollment;

import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.webclient.api.ADSSPAPIUtil;
import com.adventnet.sym.adsm.common.webclient.util.ImageUtil;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONException;
import org.json.JSONObject;

public class EnrollmentUtil implements EnrollmentConstants {
   public static void enrollmentResponse(HttpServletRequest request, JSONObject responseObj) throws JSONException {
      responseObj.put("FORWARD", "FORWARD_ENROLLMENT");
      responseObj.put("PERMITED_FIELDS", getPermitedFields(request));
      responseObj.put("LOCALE", getUserLocale(request));
      HttpSession session = request.getSession();
      Long loginID = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      String appToken = (String)session.getAttribute("appToken");
      if (appToken != null && !appToken.equals("")) {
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
      ADSSPAPIUtil.setResponseObjet(request, responseObj);
   }

   public static void registerResponse(HttpServletRequest request, JSONObject responseObj) throws JSONException {
      responseObj.put("PERMITED_FIELDS", getPermitedFields(request));
      request.setAttribute("RESPONSE", responseObj);
      request.setAttribute("LOCALE", getUserLocale(request));
      ADSSPAPIUtil.setResponseObjet(request, responseObj);
   }

   public static String getUserLocale(HttpServletRequest request) {
      Long loginId = 1L;
      HttpSession session = request.getSession();
      if (session.getAttribute("ADMP_SESSION_LOGIN_ID") != null) {
         loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      }

      return ADSSPAPIUtil.getLocale(loginId, request);
   }

   public static JSONObject getPermitedFields(HttpServletRequest request) throws JSONException {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      return ADSSPAPIUtil.getPermitedFileds(request, loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"));
   }
}
