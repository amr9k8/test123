package com.manageengine.adssp.client.selfservice;

import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.changepassword.ChangePasswordHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChangePasswordServlet {
   private static Logger logger = Logger.getLogger(ChangePasswordServlet.class.getName());
   private static volatile ChangePasswordServlet instance = null;

   private ChangePasswordServlet() {
   }

   public static ChangePasswordServlet getInstance() {
      if (instance == null) {
         synchronized (ChangePasswordServlet.class) {
            if (instance == null) {
               instance = new ChangePasswordServlet();
            }
         }
      }

      return instance;
   }

   public void getChangePasswordProps(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();
      JSONObject requestObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         MFAUtil.parseRequestForMFA(request, requestObject);
         requestObject.put("SESSION", request.getSession(false));
         ChangePasswordHandler.getPasswordConstraints(requestObject, responseObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in getChangePasswordProps ::" + var6.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void changeDomainUserPassword(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();
      JSONObject requestObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         requestObject.put("SESSION", request.getSession(false));
         requestObject.put("IS_NATIVE_APP", MobileUtil.isNativeApp(request));
         requestObject.put("IP_ADDRESS", com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request));
         requestObject.put("OLD_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("OLD_PASSWORD", null)));
         requestObject.put("NEW_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("NEW_PASSWORD", null)));
         ChangePasswordHandler.changePassword(request, requestObject, responseObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, ":: Exception in changeDomainUserPassword ::" + var6.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void userMustChangePassword(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      JSONObject requestObject = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);
      HttpSession session = request.getSession(false);
      String loginName = (String)session.getAttribute("LOGIN_NAME");
      String domainName = (String)session.getAttribute("DOMAIN_NAME");
      Boolean isAdminForceChangePassword = session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD") != null
         ? (Boolean)session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD")
         : false;
      requestObject.put("OLD_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("OLD_PASSWORD")));
      requestObject.put("NEW_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("NEW_PASSWORD")));
      if (isAdminForceChangePassword && "ADSelfService Plus Authentication".equalsIgnoreCase(domainName)) {
         try {
            com.manageengine.adssp.server.admin.ChangePasswordHandler.doChangePassword(requestObject, responseObject);
            if (!responseObject.has("eSTATUS")) {
               session.setAttribute("CHANGE_PASSWORD_SUCCESS", true);
               session.removeAttribute("FORCE_LOGIN_CHANGE_PASSWORD");
               JSONObject jsonObj = new JSONObject();
               JSONArray succeededAccounts = new JSONArray();
               jsonObj.put("DOMAIN_NAME", domainName);
               jsonObj.put("DOMAIN_USER_NAME", loginName);
               jsonObj.put("DISPLAY_MESSAGE", "");
               succeededAccounts.put(jsonObj);
               responseObject.put("SUCCEEDED_ACCOUNTS", succeededAccounts);
            }
         } catch (Exception var14) {
            logger.log(Level.SEVERE, "Exception Occurred :: ", (Throwable)var14);
            String message = var14.getMessage();
            JSONObject jsonObj = new JSONObject();
            JSONArray failedAccounts = new JSONArray();
            jsonObj.put("DOMAIN_NAME", domainName);
            jsonObj.put("DOMAIN_USER_NAME", loginName);
            jsonObj.put("DISPLAY_MESSAGE", message);
            failedAccounts.put(jsonObj);
            responseObject.put("FAILED_ACCOUNTS", failedAccounts);
            responseObject.put("eSTATUS", message);
         }
      } else {
         try {
            if (!(Boolean)session.getAttribute("IS_UMCP_REQUEST")) {
               throw new Exception("adssp.custom.error.text.user_cannot_change_pwd");
            }

            requestObject.put("SESSION", request.getSession(false));
            requestObject.put("IS_NATIVE_APP", MobileUtil.isNativeApp(request));
            requestObject.put("IP_ADDRESS", com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request));
            requestObject.put("OLD_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("OLD_PASSWORD", null)));
            requestObject.put("NEW_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("NEW_PASSWORD", null)));
            ChangePasswordHandler.userMustChangePassword(request, requestObject, responseObject);
         } catch (Exception var13) {
            logger.log(Level.SEVERE, ":: Exception in userMustChangePassword ::" + var13.getMessage());
            responseObject.put("eSTATUS", var13.getMessage());
         }
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
