package com.manageengine.ads.fw.onpremise.resetpassword;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.PasswordException;
import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.onpremise.passwordpolicy.PasswordPolicyHandler;
import com.manageengine.ads.fw.sso.cookie.TicketHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import java.security.Principal;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ForcePasswordResetAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile ForcePasswordResetAPI instance = null;

   public static ForcePasswordResetAPI getInstance() {
      if (instance == null) {
         synchronized (ForcePasswordResetAPI.class) {
            if (instance == null) {
               instance = new ForcePasswordResetAPI();
            }
         }
      }

      return instance;
   }

   public void isDefaultPasswordChanged(HttpServletRequest request, HttpServletResponse response) {
      JSONObject responseObject = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         JSONObject params = new JSONObject(request.getParameter("PASSWORD_PARAMS"));
         boolean isNotificationCall = Boolean.parseBoolean(params.optString("IS_NOTIFICATION_CALL", null));
         boolean skipLicenseCheck = params.optBoolean("SKIP_LICENSE_CHECK", false);
         boolean showPasswordAlert = session.getAttribute("SHOW_PASSWORD_ALERT") != null ? (Boolean)session.getAttribute("SHOW_PASSWORD_ALERT") : true;
         boolean isLicensePurchased = LicenseHandler.isLicensePurchased();
         if ((!showPasswordAlert || !ForcePasswordResetHandler.isAlertAvailable()) && !isLicensePurchased && !skipLicenseCheck && !isNotificationCall) {
            responseObject.put("CHANGE_PASSWORD_ALERT", "false");
         } else {
            responseObject = ForcePasswordResetHandler.isDefaultPasswordChanged(request);
            responseObject.put("IS_LICENSED_USER", isLicensePurchased);
            if (responseObject.optString("CHANGE_PASSWORD_ALERT").equals("true") && responseObject.optBoolean("IS_LICENSED_USER")) {
               session.setAttribute("SHOW_PASSWORD_ALERT", true);
            } else {
               session.setAttribute("SHOW_PASSWORD_ALERT", false);
            }
         }
      } catch (Exception var11) {
         responseObject.put("CHANGE_PASSWORD_ALERT", "false");
         out.log(Level.INFO, "Exception in ForcePasswordResetAPI  : " + var11);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void changeDefaultPassword(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         Credential credential = AuthUtil.getUserCredential();
         String currentLoginUser = credential.getLoginName();
         String domainName = credential.getDomainName();
         ADSObjectBuilder adsobject = ADSObjectBuilder.getInstance();
         if (!ForcePasswordResetHandler.isDefaultAccount(currentLoginUser, domainName)) {
            return;
         }

         String params = request.getParameter("PASSWORD_PARAMS");
         JSONArray userarray = new JSONArray(params);
         responseObject = ForcePasswordResetHandler.changeDefaultPassword(userarray, currentLoginUser, request);
      } catch (Exception var11) {
         responseObject.put("eSTATUS", rb.getString("ads.admin.forcepasswordreset.message.fail"));
         out.log(Level.INFO, "Exception in ForcePasswordResetAPI  : " + var11);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public String getPasswordChangePage(HttpServletRequest request, HttpServletResponse response) {
      Principal principal = request.getUserPrincipal();
      return principal != null ? "homePage" : "forceLoginChangePassword";
   }

   public void forceChangePassword(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject responseObject = new JSONObject();
      HttpSession session = request.getSession();
      Principal principal = request.getUserPrincipal();
      boolean forceLoginChangePassword = session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD") != null
         ? (Boolean)session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD")
         : false;

      try {
         String loginName = (String)session.getAttribute("FORCE_CHANGE_LOGIN_NAME");
         String domainName = (String)session.getAttribute("FORCE_CHANGE_DOMAIN_NAME");
         if (forceLoginChangePassword && principal == null && loginName != null && domainName != null) {
            JSONObject userObject = new JSONObject(request.getParameter("PARAMS"));
            if (loginName.equalsIgnoreCase(userObject.optString("LOGIN_NAME")) && domainName.equals(userObject.optString("DOMAIN_NAME"))) {
               responseObject = ForcePasswordResetHandler.forceChangePassword(userObject, request);
               if (responseObject.has("sSTATUS")) {
                  PasswordResetAdapter passwordResetAdapter = (PasswordResetAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_RESET_IMPL_CLASS");
                  passwordResetAdapter.postChangePassword(userObject);
                  PasswordPolicyHandler.setActivePasswordStatus(loginName, "System", domainName);
                  session.removeAttribute("FORCE_LOGIN_CHANGE_PASSWORD");
                  session.setAttribute("CHANGE_PASSWORD_SUCCESS", true);
               }
            }
         }
      } catch (PasswordException var12) {
         responseObject.put("eSTATUS", var12.getMessage());
         out.log(Level.WARNING, "Exception in ForcePasswordResetAPI  : ", (Throwable)var12);
      } catch (Exception var13) {
         responseObject.put("eSTATUS", rb.getString("ads.admin.forcepasswordreset.message.fail"));
         out.log(Level.INFO, "Exception in ForcePasswordResetAPI  : ", (Throwable)var13);
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void sessionInvalidate(HttpServletRequest request, HttpServletResponse response) {
      try {
         TicketHandler ticketHandler = TicketHandler.init();
         ticketHandler.removeTicket(request, response);
         request.getSession().invalidate();
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in ForcePasswordResetAPI.sessionInvalidate() : ", (Throwable)var4);
      }
   }
}
