package com.manageengine.adssp.client.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.adssp.server.admin.ChangePasswordHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ForcePasswordResetServlet {
   private static Logger logger = Logger.getLogger(ForcePasswordResetServlet.class.getName());
   private static volatile ForcePasswordResetServlet instance = null;

   public static ForcePasswordResetServlet getInstance() {
      if (instance == null) {
         synchronized (ForcePasswordResetServlet.class) {
            if (instance == null) {
               instance = new ForcePasswordResetServlet();
            }
         }
      }

      return instance;
   }

   public void isDefaultPasswordChanged(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         boolean changePasswordAlert = false;
         HttpSession session = request.getSession();
         CommonUtil.parseRequest(request, requestObject);
         boolean isNotificationCall = requestObject.optBoolean("IS_NOTIFICATION_CALL", false);
         boolean skipLicenseCheck = requestObject.optBoolean("SKIP_LICENSE_CHECK", false);
         boolean showPasswordAlert = session.getAttribute("SHOW_PASSWORD_ALERT") != null ? (Boolean)session.getAttribute("SHOW_PASSWORD_ALERT") : true;
         boolean isLicensePurchased = LicenseHandler.isLicensePurchased();
         boolean isAlertAvailable = ForcePasswordResetHandler.isAlertAvailable() || LicenseManager.getInstance().isFreeTool();
         boolean isSkipAlert = Boolean.valueOf(String.valueOf(request.getSession().getAttribute("IS_TFA_SKIPPED_USER")));
         if (showPasswordAlert && isAlertAvailable && !isSkipAlert || isLicensePurchased || skipLicenseCheck || isNotificationCall) {
            if (ADSSPRoleHandler.isDefaultAdmin() && !ForcePasswordResetHandler.isDefaultAdminPasswordChanged()) {
               changePasswordAlert = true;
               responseObject.put("LOGIN_NAME", AuthUtil.getUserCredential().getLoginName());
               if (isLicensePurchased) {
                  session.setAttribute("SHOW_PASSWORD_ALERT", true);
               }
            } else {
               session.setAttribute("SHOW_PASSWORD_ALERT", false);
            }

            responseObject.put("IS_LICENSED_USER", CommonUtil.isRegisteredUser());
         }

         responseObject.put("CHANGE_PASSWORD_ALERT", String.valueOf(changePasswordAlert));
      } catch (Exception var13) {
         responseObject.put("CHANGE_PASSWORD_ALERT", "false");
         logger.log(Level.SEVERE, ":: Exception in isDefaultPasswordChanged ::" + var13.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void changeDefaultPassword(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      JSONObject requestObject = new JSONObject();
      JSONObject responseObject = new JSONObject();

      try {
         CommonUtil.parseRequest(request, requestObject);
         requestObject.put("OLD_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("OLD_PASSWORD"), false));
         requestObject.put("NEW_PASSWORD", ClientEncryptionHandler.getPlainText(requestObject.optString("NEW_PASSWORD"), false));
         ChangePasswordHandler.doChangePassword(requestObject, responseObject);
         if (!responseObject.has("eSTATUS")) {
            responseObject.put("sSTATUS", "adssp.admin.personalize.change_pwd_success");
         }
      } catch (Exception var7) {
         String message = var7.getMessage();
         responseObject.put("eSTATUS", message);
         logger.log(Level.SEVERE, ":: Exception in changeDefaultPassword ::" + var7.getMessage());
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
