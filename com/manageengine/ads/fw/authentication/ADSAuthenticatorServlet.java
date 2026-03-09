package com.manageengine.ads.fw.authentication;

import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletConfig;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSAuthenticatorServlet extends HttpServlet {
   private static final long serialVersionUID = 1L;
   private static Logger logger = Logger.getLogger("ADSLogger");

   public void init(ServletConfig config) throws ServletException {
   }

   public void service(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         HttpSession session = request.getSession();
         Principal principal = request.getUserPrincipal();
         Long currentAuthFactor = null;
         boolean forceLoginChangePassword = session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD") != null
            ? (Boolean)session.getAttribute("FORCE_LOGIN_CHANGE_PASSWORD")
            : false;
         String redirectUrl = null;
         String login_status = request.getAttribute("login_status") != null ? (String)request.getAttribute("login_status") : null;
         if (forceLoginChangePassword) {
            redirectUrl = ForcePasswordResetUtil.getResetPasswordParamValue("REDIRECT_URL");
            request.removeAttribute("login_status");
         } else {
            TreeMap<Long, JSONObject> multiFactorAuth = null;
            if (session.getAttribute("MULTI_FACTOR_AUTH") == null) {
               multiFactorAuth = ADSAuthenticatorUtil.getMultiFactorConfig();
               session.setAttribute("MULTI_FACTOR_AUTH", multiFactorAuth);
            } else {
               multiFactorAuth = (TreeMap<Long, JSONObject>)session.getAttribute("MULTI_FACTOR_AUTH");
            }

            if (login_status != null && login_status.contains("FACTOR_AUTH~")) {
               currentAuthFactor = ADSAuthenticatorUtil.getCurrentAuthFactor(login_status);
               request.removeAttribute("login_status");
            } else {
               currentAuthFactor = ADSAuthenticatorUtil.getCurrentAuthFactor(multiFactorAuth);
            }

            JSONObject currentFactor = multiFactorAuth.get(currentAuthFactor);
            List<ADSAuthDO> authDOs = (List<ADSAuthDO>)currentFactor.get("AUTHDO_LIST");
            request.setAttribute("CURRENT_AUTHDOS", authDOs);
            redirectUrl = authDOs.get(0).getRedirectURL();
            if (authDOs.size() == 1) {
               redirectUrl = authDOs.get(0).getConfigURL();
            }
         }

         if (principal == null && (currentAuthFactor != null || forceLoginChangePassword)) {
            RequestDispatcher rd = null;
            request.setAttribute("includedURL", redirectUrl);
            rd = request.getRequestDispatcher(redirectUrl);
            response.setContentType("text/html");
            rd.include(request, response);
         }
      } catch (ServletException var12) {
         throw var12;
      } catch (IOException var13) {
         throw var13;
      } catch (Exception var14) {
         logger.log(Level.INFO, "", (Throwable)var14);
      }
   }

   public void destroy() {
   }
}
