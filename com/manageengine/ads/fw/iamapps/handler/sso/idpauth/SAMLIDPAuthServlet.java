package com.manageengine.ads.fw.iamapps.handler.sso.idpauth;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.iamapps.interfaces.SAMLInterface;
import com.manageengine.ads.fw.sso.cookie.SSOutHandler;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletConfig;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class SAMLIDPAuthServlet extends HttpServlet {
   private ServletContext context;
   private static Logger logger = Logger.getLogger(SAMLIDPAuthServlet.class.getName());

   public void init(ServletConfig config) throws ServletException {
      super.init(config);
      this.context = config.getServletContext();
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.doPost(request, response);
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      String authFlow = null;
      String urlConfigId = null;
      String relayState = null;
      String uri = null;
      String contextPath = null;
      String reqMethod = null;
      String samlResponse = null;
      String errorPageUrl = null;
      String userName = null;
      String samlParamName = null;
      Boolean isValidUrl = false;

      try {
         errorPageUrl = SAMLIDPAuthHandler.getAuthParamValue("AUTH_ERROR_URL");
         uri = request.getRequestURI();
         contextPath = request.getContextPath().toString();
         samlParamName = uri.contains(SAMLIDPAuthHandler.getAuthParamValue("AUTH_LOGIN_URL")) ? "AUTH_LOGIN_URL" : "AUTH_LOGOUT_URL";
         urlConfigId = uri.replaceAll(contextPath + SAMLIDPAuthHandler.getAuthParamValue(samlParamName) + "/", "");
         request.setAttribute("URL_CONFIG_ID", urlConfigId);
         if (!SAMLIDPAuthHandler.isValidUrlConfigId(urlConfigId)) {
            request.setAttribute("statusMessage", "ads.login.common.error.invalid_configuration");
            this.context.getRequestDispatcher(errorPageUrl).forward(request, response);
         } else {
            relayState = request.getParameter("RelayState") != null ? request.getParameter("RelayState") : "";
            if (!"".equals(relayState)) {
               relayState = SAMLIDPUtil.decode(relayState);
            }

            if (uri.contains("samlLogin")) {
               authFlow = SAMLIDPAuthHandler.getAuthFlow(request, urlConfigId);
               reqMethod = request.getMethod();
               samlResponse = request.getParameter("SAMLResponse");
               logger.log(Level.INFO, "uri :: " + uri + "\tMethod :: " + reqMethod + "\t Authentication Flow :: " + authFlow + "\t URL ID :: " + urlConfigId);
               if ("POST".equalsIgnoreCase(reqMethod)
                  && samlResponse != null
                  && !"".equals(samlResponse)
                  && authFlow != null
                  && !"".equals(authFlow)
                  && urlConfigId != null
                  && !"".equals(urlConfigId)) {
                  request.setAttribute("AUTH_FLOW", authFlow);
                  request.getSession().setAttribute("SAML_RELAY_STATE", relayState);
                  JSONObject userDetails = SAMLIDPMessageValidator.validateSAMLResponse(request);
                  if (userDetails != null) {
                     userName = userDetails.optString("userName", null);
                     logger.log(Level.INFO, "userName=" + userName);
                     request.getSession().setAttribute("SAML_USER_NAME", userName);
                     request.getSession().setAttribute("SAML_URL_CONFIG_ID", urlConfigId);
                     request.getSession().setAttribute("statusMessage", request.getAttribute("statusMessage"));
                  }

                  if (authFlow.equals("SAML_LOGIN")) {
                     if (request.getSession().getAttribute("JSESSIONIDSSO") != null) {
                        response.sendRedirect(contextPath + "/");
                        return;
                     }

                     request.getSession().setAttribute("IS_SAML_AUTH_REQ", true);
                     request.getSession().setAttribute("IS_LOGIN_VIA_SAML", "true");
                     request.getSession().setAttribute("SAML_SUBJECT", userDetails.optString("SAML_SUBJECT", null));
                     request.getSession().setAttribute("SAML_SESSION_INDEX", userDetails.optString("SAML_SESSION_INDEX", null));
                     request.getSession().setAttribute("SAML_NAMEID_FORMAT", userDetails.optString("SAML_NAMEID_FORMAT", ""));
                     JSONObject samlConfigParams = SAMLIDPAuthHandler.getSAMLConfigDetails(urlConfigId);
                     if (samlConfigParams.has("SAML_AUTH_CLASS")) {
                        SAMLInterface samlAuthClass = (SAMLInterface)AuthUtil.createInstance(samlConfigParams.optString("SAML_AUTH_CLASS", "ADSSAMLImpl"));
                        samlAuthClass.samlLoginDispatch(request, response);
                     }
                  } else {
                     if (!authFlow.equals("FACTOR_AUTHENTICATION")) {
                        this.context.getRequestDispatcher(errorPageUrl).forward(request, response);
                        return;
                     }

                     JSONObject samlConfigParams = SAMLIDPAuthHandler.getSAMLConfigDetails(urlConfigId);
                     if (samlConfigParams.has("SAML_AUTH_CLASS")) {
                        SAMLInterface samlAuthClass = (SAMLInterface)AuthUtil.createInstance(samlConfigParams.optString("SAML_AUTH_CLASS", null));
                        samlAuthClass.samlMFADispatch(request, response, this.context);
                     }
                  }
               } else {
                  this.context.getRequestDispatcher(errorPageUrl).forward(request, response);
               }
            } else {
               boolean isLogoutSuccess = false;
               String logoutRedirecturl = "";
               if (request.getParameter("SAMLRequest") != null && SAMLIDPMessageValidator.isValidSAMLLogoutRequest(request)) {
                  JSONObject samlConfigDetails = SAMLIDPAuthHandler.getIDPLogoutDetails(request, false);
                  if (samlConfigDetails.has("SAML_LOGOUT_URL")) {
                     SSOutHandler ssout = new SSOutHandler();
                     if (SSOutHandler.isSSOutEnabled()) {
                        ssout.logoutIntegratedProducts(request);
                     }

                     isLogoutSuccess = true;
                     logoutRedirecturl = samlConfigDetails.optString("SAML_LOGOUT_URL", null);
                  }
               } else if (request.getParameter("SAMLResponse") != null && !"".equals(relayState) && SAMLIDPMessageValidator.isValidSAMLLogoutResponse(request)) {
                  isLogoutSuccess = true;
                  logoutRedirecturl = contextPath + relayState;
               }

               if (isLogoutSuccess) {
                  SAMLIDPAuthHandler.doLogout(urlConfigId, request, response);
                  response.sendRedirect(logoutRedirecturl);
               } else {
                  this.context.getRequestDispatcher(errorPageUrl).forward(request, response);
               }
            }
         }
      } catch (Exception var19) {
         Exception e = var19;

         try {
            if (authFlow != null && authFlow.equals("FACTOR_AUTHENTICATION")) {
               request.setAttribute("statusMessage", e.getMessage());
               JSONObject samlConfigParams = SAMLIDPAuthHandler.getSAMLConfigDetails(urlConfigId);
               if (samlConfigParams.has("SAML_AUTH_CLASS")) {
                  SAMLInterface samlAuthClass = (SAMLInterface)AuthUtil.createInstance(samlConfigParams.optString("SAML_AUTH_CLASS", null));
                  samlAuthClass.samlMFADispatch(request, response, this.context);
               }

               return;
            }
         } catch (Exception var18) {
            var18.printStackTrace();
         }

         var19.printStackTrace();
         this.context.getRequestDispatcher(errorPageUrl).forward(request, response);
      }
   }
}
