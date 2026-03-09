package com.manageengine.adssp.client.login;

import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.login.LoginController;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class LoginServlet {
   private static Logger logger = Logger.getLogger(LoginServlet.class.getName());
   private static volatile LoginServlet instance = null;

   public static LoginServlet getInstance() {
      if (instance == null) {
         synchronized (LoginServlet.class) {
            if (instance == null) {
               instance = new LoginServlet();
            }
         }
      }

      return instance;
   }

   public void login(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();
      JSONObject requestObject = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         if (request.getParameter("loginName") != null && request.getParameter("loginName") != "") {
            CommonUtil.parseRequest(request, requestObject);
            LoginController.login(request, requestObject, responseObject);
            if (responseObject.has("sSTATUS") || responseObject.has("eSTATUS")) {
               if (responseObject.has("sSTATUS")) {
                  responseObject.put("sSTATUS", rb.getString(responseObject.getString("sSTATUS")));
               }

               if (responseObject.has("eSTATUS")) {
                  responseObject.put("eSTATUS", rb.getString(responseObject.getString("eSTATUS")));
               }
            }

            if (MobileUtil.isNativeApp(request) && responseObject.optString("LOGIN_STATUS").equalsIgnoreCase("PASSWORD")) {
               SecurityHandler.setEncryptionKeyDetails(request.getSession(), responseObject);
            }
         } else {
            responseObject.put("eSTATUS", rb.getString("adssp.login.common.error.enter_valid_input"));
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in LoginServlet login : ", (Throwable)var6);
         if (var6.getMessage().equalsIgnoreCase("REDIRECT_TO_MFA")) {
            request.setAttribute("init", true);
            request.getRequestDispatcher("/ServletAPI/accounts/mfa").forward(request, response);
            return;
         }

         if (var6.getMessage().equalsIgnoreCase("REDIRECT_TO_MOBILE_LOGIN")) {
            request.getRequestDispatcher("/RestAPI/AuthenticationAPI?operation=login").forward(request, response);
            return;
         }
      }

      com.manageengine.ads.fw.util.CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
