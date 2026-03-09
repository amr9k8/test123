package com.adventnet.sym.adsm.common.webclient.selfservice.iamapps.sso;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.manageengine.ads.fw.sso.cookie.SSOutHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.api.idmf.IDMApplicationsDataProviderImpl;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLRequestHandler;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletConfig;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class SSOSAMLServlet extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(SSOSAMLServlet.class.getName());
   private ServletContext context;

   public void init(ServletConfig config) throws ServletException {
      super.init(config);
      this.context = config.getServletContext();
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.doPost(request, response);
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      String uri = request.getRequestURI();
      String contextPath = request.getContextPath().toString();
      if (AuthUtil.getUserCredential() == null) {
         CommonUtil.setCookie(response, "APP_SSO_LOGIN_REQ_BEFORE_LOGIN", "1", true);
      }

      if (uri.contains("/iamapps/ssologout")) {
         Boolean IS_SSOUT_ENABLED = false;

         try {
            IS_SSOUT_ENABLED = SSOutHandler.isSSOutEnabled();
         } catch (Exception var12) {
            LOGGER.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
         }

         String logoutUrl = IS_SSOUT_ENABLED ? "/SSOutAction.do?operation=logoutAll" : "/logout.do";
         String ua = request.getHeader("User-Agent").toLowerCase();
         if (MobileUtil.isUserAgentMobile(ua) && !MobileUtil.isMobileSiteAccessRestricted("/mLogout")) {
            logoutUrl = "/m/mLogout";
         }

         request.setAttribute("isSignOut", true);
         response.sendRedirect(contextPath + logoutUrl);
      } else if (uri.contains("/iamapps/ssologin")) {
         String servletPath = request.getServletPath();
         if (!servletPath.equals("")) {
            try {
               JSONObject samlAttributes = new JSONObject();
               boolean isValidRequest = SSOSAMLRequestHandler.isValidToSAMLLogin(request, samlAttributes);
               if (isValidRequest) {
                  String ssoReqID = samlAttributes.getString("SSO_REQ_ID");
                  Credential cred = AuthUtil.getUserCredential();
                  if (cred == null) {
                     Cookie cookie = new Cookie("SAML_REQ_ID", ssoReqID);
                     cookie.setPath("/");
                     if (request.isSecure()) {
                        cookie.setSecure(true);
                     }

                     cookie.setMaxAge(21600);
                     cookie.setHttpOnly(true);
                     response.addCookie(cookie);
                     response.sendRedirect(contextPath + "/showLogin.cc");
                  } else {
                     request.getSession().setAttribute("SSO_INITIATED_AFTER_AUTH", true);
                     IDMApplicationsInterface applicationsInterface = new IDMApplicationsDataProviderImpl();
                     String redUrl = applicationsInterface.getSSOInitURL(request, ssoReqID, "SAML");
                     response.sendRedirect(redUrl);
                  }
               } else {
                  IDMApplicationsInterface applicationsInterface = IDMAPIFactory.getIdmApplicationsImpl();
                  JSONObject samlResponseFormJSPPath = applicationsInterface.getSSORediectUrls();
                  response.setContentType("text/html");
                  this.context.getRequestDispatcher(samlResponseFormJSPPath.optString("SAML_RESP_ERROR_JSP_PATH", null)).include(request, response);
               }
            } catch (Exception var13) {
               LOGGER.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
            }
         }
      } else {
         response.sendError(404);
      }
   }
}
