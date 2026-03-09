package com.adventnet.sym.common.filter;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.sym.adsm.common.server.admin.FilterHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.ads.fw.api.JSONAPIUtil;
import com.manageengine.adssp.client.directorysearch.DirectorySearchServlet;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.license.LicenseUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class AuthorizationFilter implements Filter {
   private static final Logger LOGGER = Logger.getLogger(AuthorizationFilter.class.getName());
   private static JSONObject apiMapping = new JSONObject();
   private static JSONObject apiVsLicEditionMapping = new JSONObject();
   private RequestDispatcher root = null;
   private FilterConfig config = null;
   private String forwardPage = null;

   public void destroy() {
      this.root = null;
   }

   public void init(FilterConfig filterconfig) {
      this.config = filterconfig;
      this.forwardPage = filterconfig.getInitParameter("forward");

      try {
         apiMapping = FilterHandler.getInstance().getAPIsMapping();
         apiVsLicEditionMapping = FilterHandler.getInstance().getAPIsVsLicenseEditionMap();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while initialing ServletAPI map", (Throwable)var3);
      }
   }

   public void doFilter(ServletRequest servletrequest, ServletResponse servletresponse, FilterChain filterchain) throws IOException, ServletException {
      LOGGER.log(Level.FINE, "AuthorizationFilter :: doFilter");
      String context = "";
      String path = "";

      try {
         HttpServletResponse response = (HttpServletResponse)servletresponse;
         HttpServletRequest request = (HttpServletRequest)servletrequest;
         HttpSession session = request.getSession();
         session.setAttribute("IS_APPS_PANE_LOADED", "true");
         FilterHandler filterHandlerInstance = FilterHandler.getInstance();
         List<String> allowedURLList = filterHandlerInstance.getAllowedURLsList();
         LOGGER.log(Level.FINE, "AuthorizationFilter :: defaultAllowedURLs :: " + allowedURLList);
         context = request.getContextPath();
         path = request.getServletPath();
         LOGGER.log(Level.INFO, "AuthorizationFilter :: " + path);
         boolean allow = false;
         boolean isValidURI = true;
         Credential cred = AuthUtil.getUserCredential();
         if ("/adminlogin.cc".equalsIgnoreCase(path)) {
            Cookie cookie = new Cookie("IS_ADMIN_LOGIN", "true");
            cookie.setPath("/");
            if (request.isSecure()) {
               cookie.setSecure(true);
            }

            response.addCookie(cookie);
            CommonUtil.setHttpOnly(response, "IS_ADMIN_LOGIN");
         }

         com.manageengine.adssp.server.util.CommonUtil.setSamesite(
            request, response, System.getProperty("org.apache.catalina.SESSION_COOKIE_NAME"), com.manageengine.adssp.server.util.CommonUtil.getSameSiteValue()
         );
         List<String> freeToolAllowedURLs = Arrays.asList(FilterHandler.getInstance().freeToolAllowedURLs);
         boolean isFreeToolModule = LicenseUtil.isFreeToolModule();
         if (isFreeToolModule && !freeToolAllowedURLs.contains(path)) {
            isValidURI = false;
         }

         if ("/ServletAPI".equals(path) || "/RestAPI".equals(path) || "/m".equals(path) || "/RestAPI/WC/Clustering".equals(path)) {
            path = request.getRequestURI().replaceAll("/+", "/");
            path = path.replaceFirst(context, "");
         } else if (path.startsWith("/api/json")) {
            path = JSONAPIUtil.getFormattedAPIURL(request);
         }

         if ("/j_security_check".equalsIgnoreCase(path)) {
            isValidURI = false;
         }

         if (isValidURI) {
            if (allowedURLList.contains(path)) {
               allow = true;
            } else if (cred == null) {
               if (FilterHandler.getInstance().isAuthorizedURLBL(path, request)) {
                  allow = true;
                  if (this.checkSSOPath(path) && isFreeToolModule) {
                     allow = false;
                  }
               }
            } else {
               if (FilterHandler.getInstance().isAuthorizedURL(path, request)) {
                  allow = true;
                  response.setHeader("Location", null);
                  Long loginID = session.getAttribute("ADMP_SESSION_LOGIN_ID") != null ? (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID") : null;
                  ArrayList roleList = (ArrayList)session.getAttribute("ROLES");
                  if (roleList == null) {
                     roleList = TechnicianUtil.getRolesForId(loginID);
                  }

                  if (loginID != null && (roleList.contains("Operator") || roleList.contains("Super Admin"))) {
                     session.setAttribute("IS_APPS_PANE_LOADED", "false");
                  }

                  if ((path.startsWith("/ServletAPI") || path.startsWith("/api/json"))
                     && FilterHandler.getInstance().isModifyActionRestricted(path, request, response)) {
                     allow = false;
                     return;
                  }

                  if (path.startsWith("/api/json") && FilterHandler.getInstance().isJSONAPIRestricted(path, request, response)) {
                     allow = false;
                     return;
                  }
               } else {
                  LOGGER.log(Level.INFO, "Not Authorized URL :: " + path);
                  if (!path.startsWith("/ServletAPI/admin/ForcePasswordReset/isDefaultPasswordChanged") && path.startsWith("/ServletAPI")
                     || path.startsWith("/api/json")) {
                     throw new ADSSPException("ACCESS_DENIED");
                  }

                  this.forwardPage = "/errorPage.do";
                  path = "/errorPage.do";
                  this.root = this.config.getServletContext().getRequestDispatcher(this.forwardPage);
               }

               if (!FilterHandler.getInstance().isAllowedForInstalledLicenseEdition(request.getRequestURI(), apiMapping, apiVsLicEditionMapping)) {
                  LOGGER.log(Level.INFO, "Dispatch to errorPage due to requested URL is not supported in purchased License Edition");
                  throw new ADSSPException("requested URL is not supported in purchased License Edition", "LICENSE_RESTRICTION");
               }
            }
         }

         if (allow) {
            if (!path.equals("/unAuth/OrganizationChart") && !path.equals("/unAuth/EmployeeSearch")) {
               filterchain.doFilter(servletrequest, response);
            } else {
               DirectorySearchServlet.getInstance().processUnAuth(request, response);
            }
         } else {
            LOGGER.log(Level.INFO, "Not Authorized URL :: " + path);
            if ("/adminlogin.cc".equalsIgnoreCase(path)) {
               LOGGER.log(Level.INFO, "Dispatch to adminLogin when adminLogin.cc is called with case-insenstive  ");
               this.root = this.config.getServletContext().getRequestDispatcher("/adminLogin.cc");
            } else if (this.checkSSOPath(path)) {
               if (isFreeToolModule) {
                  LOGGER.log(Level.INFO, "Dispatch to errorPage due SSO is not supported in freetool");
                  request.getSession().removeAttribute("SAML_SSO_LOGIN");
                  this.root = this.config.getServletContext().getRequestDispatcher("/jsp/tabcomponent/LicenseError.jsp?backToHome=true");
               } else {
                  LOGGER.log(Level.INFO, "Dispatch to errorPage when FilterHandler returns with inValidSAMLLogin or SSO is not supported in freetool");
                  this.root = this.config.getServletContext().getRequestDispatcher("/errorPage.do");
               }
            } else if (!"/AgentStatusUpdate.cc".equalsIgnoreCase(path) && !"/AgentPasswordSelfService.cc".equalsIgnoreCase(path)) {
               if (this.root == null) {
                  this.root = this.config.getServletContext().getRequestDispatcher(this.forwardPage);
               }
            } else if (isFreeToolModule) {
               LOGGER.log(Level.INFO, "Dispatch to Exception when Product is Free Tool");
               this.root = this.config.getServletContext().getRequestDispatcher("/jsp/tabcomponent/LicenseError.jsp");
            }

            if (servletresponse.isCommitted()) {
               this.root.include(servletrequest, servletresponse);
            } else {
               this.root.forward(servletrequest, servletresponse);
            }
         }
      } catch (ADSSPException | IAMSecurityException var18) {
         throw var18;
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, var19.getMessage());
         throw new ServletException(var19);
      }
   }

   private boolean checkSSOPath(String path) {
      try {
         return "/iamapps/ssologin".contains(path) || "/sso/oauth".contains(path);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception when checking the path ", var3.getMessage());
         return false;
      }
   }
}
