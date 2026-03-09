package com.manageengine.ads.fw.sso.cookie;

import com.manageengine.ads.fw.util.CommonUtil;
import java.net.URLDecoder;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class SSOutAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile SSOutAPI instance = null;

   public static SSOutAPI getInstance() {
      if (instance == null) {
         synchronized (SSOutAPI.class) {
            if (instance == null) {
               instance = new SSOutAPI();
            }
         }
      }

      return instance;
   }

   private SSOutAPI() {
   }

   public String logout(HttpServletRequest request, HttpServletResponse response) {
      String message = "FAILED";

      try {
         String userHashValue = URLDecoder.decode(request.getParameter("USER_HASH_VALUE"), "UTF-8");
         SSOutHandler.removeUserSession(userHashValue);
         message = "SUCCESS";
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in SSOutAction: logout() " + var5.getMessage());
      }

      CommonUtil.setResponseText(response, message);
      return null;
   }

   public String logoutAll(HttpServletRequest request, HttpServletResponse response) {
      try {
         try {
            request.setAttribute("SAML_SESSION_INDEX", request.getSession().getAttribute("SAML_SESSION_INDEX"));
            request.setAttribute("SAML_SUBJECT", request.getSession().getAttribute("SAML_SUBJECT"));
            request.setAttribute("SAML_NAMEID_FORMAT", request.getSession().getAttribute("SAML_NAMEID_FORMAT"));
            request.setAttribute("IS_LOGIN_VIA_SAML", request.getSession().getAttribute("IS_LOGIN_VIA_SAML"));
         } catch (Exception var4) {
            out.log(Level.INFO, "Exception in SSOutAction: setting SAML Parameters in request " + var4.getMessage());
         }

         if (CommonUtil.isProductIntegrated() && SSOutHandler.isSSOutEnabled()) {
            SSOutHandler ssout = new SSOutHandler();
            ssout.logoutIntegratedProducts(request);
         }
      } catch (Exception var5) {
         out.log(Level.INFO, "Exception in SSOutAction: logoutAll() " + var5.getMessage());
      }

      return "logoutPage";
   }

   public String isSSOutEnabled(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject message = new JSONObject();
         message.put("SSOut", SSOutHandler.isSSOutEnabled());
         CommonUtil.setResponseText(response, message.toString());
      } catch (Exception var4) {
         out.log(Level.INFO, "Exception in SSOutAction: isSSOutEnabled() " + var4.getMessage());
      }

      return null;
   }
}
