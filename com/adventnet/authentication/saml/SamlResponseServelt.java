package com.adventnet.authentication.saml;

import com.adventnet.authentication.saml.util.SamlUtil;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.authentication.util.AuthUtil.LOGIN_STATUS;
import com.adventnet.persistence.DataObject;
import java.io.IOException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class SamlResponseServelt extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(SamlResponseServelt.class.getName());
   private static String contextPath = null;
   private static final String USERNAME = "j_username";
   private static final String DOMAINNAME = "domainName";
   private static final String AUTHRULENAME = "AUTHRULE_NAME";

   private void processRequest(HttpServletRequest request, HttpServletResponse response) throws Exception {
      contextPath = SamlUtil.getContextPath(request);
      if (!SamlUtil.getSamlAuthHandler().isSamlEnabled(request)) {
         LOGGER.log(Level.INFO, "SAML authentication is disabled");
         request.getSession(false).setAttribute("SAML_errorCode", "SAML authentication is disabled");
         response.sendRedirect(contextPath);
      } else {
         Auth auth = new Auth(SamlUtil.getSamlAuthHandler().getSamlSettings(request), request, response);
         String domain = null;
         String name = null;

         try {
            auth.processResponse();
            Properties accountProps = this.getAccountDetails(request, auth);
            name = accountProps.getProperty("userName");
            domain = accountProps.getProperty("domain");
            if (auth.isAuthenticated()) {
               LOGGER.log(Level.INFO, "User has been Authenticated Successfully");
               SamlResponseServelt.loginStatus status = this.checkIfUserAlreadyLoggedIn(name, domain, request, auth);
               if (status == SamlResponseServelt.loginStatus.SAME_USER_LOGGED_IN) {
                  LOGGER.log(Level.INFO, "User already authenticated");
                  response.sendRedirect(contextPath);
                  return;
               }

               if (status == SamlResponseServelt.loginStatus.DIFFERENT_USER_LOGGED_IN) {
                  request.getSession().invalidate();
               }

               if (this.validateUserAccount(name, domain, request, auth)) {
                  String redirectURL = "j_security_check";
                  request.getSession().setAttribute("saml", "true");
                  request.getSession(false).setAttribute("login_status", "success");
                  request.getSession(false).setAttribute("saml.nameID", auth.getNameId());
                  request.getSession(false).setAttribute("saml.nameIDFormat", auth.getNameIdFormat());
                  request.getSession(false).setAttribute("j_username", name);
                  request.getSession(false).setAttribute("domainName", domain);
                  request.getSession(false).setAttribute("sessionIndex", auth.getSessionIndex());
                  response.sendRedirect(redirectURL);
               } else {
                  LOGGER.log(Level.SEVERE, "User account validation failed.");
                  this.createFailedLogin(name, domain, request, auth);
                  request.getSession(false).setAttribute("login_status", "failed");
                  request.getSession(false).setAttribute("skipSAML", "true");
                  response.sendRedirect(contextPath);
                  request.getSession(false).setAttribute("ERROR_MESSAGE", "User account validation failed.");
               }
            } else {
               SamlResponseServelt.loginStatus statusx = this.checkIfUserAlreadyLoggedIn(name, domain, request, auth);
               if (statusx != SamlResponseServelt.loginStatus.UNAUTHENTICATED) {
                  request.getSession().invalidate();
                  request.getSession(true);
               }

               this.createFailedLogin(name, domain, request, auth);
               LOGGER.log(Level.WARNING, "Authentication failed");
               request.getSession(false).setAttribute("login_status", "failed");
               request.getSession(false).setAttribute("skipSAML", "true");
               request.getSession(false).setAttribute("ERROR_MESSAGE", "Authentication failed");
               response.sendRedirect(contextPath);
            }
         } catch (Exception var9) {
            LOGGER.log(Level.WARNING, "Authentication failed for user :: " + auth.getNameId());
            this.createFailedLogin(name, domain, request, auth);
            request.getSession(false).setAttribute("login_status", "failed");
            request.getSession(false).setAttribute("ERROR_MESSAGE", var9.getMessage());
            request.getSession(false).setAttribute("skipSAML", "true");
            if (var9 instanceof SamlException) {
               request.getSession(false).setAttribute("SAML_errorCode", ((SamlException)var9).getErrorCode());
            }

            response.sendRedirect(contextPath);
            throw new ServletException("Exception occurred while processing response", var9);
         }
      }
   }

   protected Properties getAccountDetails(HttpServletRequest request, Auth auth) {
      Properties accountProps = new Properties();
      String name = auth.getNameId();
      if (name.contains("\\")) {
         String domain = name.substring(0, name.indexOf(92));
         name = name.substring(name.indexOf(92) + 1);
         accountProps.setProperty("domain", domain);
      }

      accountProps.setProperty("userName", name);
      return accountProps;
   }

   protected SamlResponseServelt.loginStatus checkIfUserAlreadyLoggedIn(String userName, String domain, HttpServletRequest request, Auth auth) {
      if (request.getUserPrincipal() != null) {
         return request.getUserPrincipal().getName().equalsIgnoreCase(userName)
               && domain != null
               && domain.equalsIgnoreCase(AuthUtil.getUserCredential().getDomainName())
            ? SamlResponseServelt.loginStatus.SAME_USER_LOGGED_IN
            : SamlResponseServelt.loginStatus.DIFFERENT_USER_LOGGED_IN;
      } else {
         return SamlResponseServelt.loginStatus.UNAUTHENTICATED;
      }
   }

   /** @deprecated */
   protected boolean validateUserAccount(String name, String domainName, HttpServletRequest request) throws Exception {
      return this.validateUserAccount(name, domainName, request, null);
   }

   protected boolean validateUserAccount(String name, String domainName, HttpServletRequest request, Auth auth) throws Exception {
      DataObject accDO = AuthDBUtil.getAccountDO(name, "System", domainName);
      if (accDO.isEmpty()) {
         String defaultRole = this.getInitParameter("DEFAULT_ROLE");
         if (defaultRole == null || defaultRole.isEmpty()) {
            LOGGER.log(Level.SEVERE, "User validated successfully from IDP but no such user is configured in our system");
            return false;
         }

         AuthDBUtil.addAccountDO(name, domainName, defaultRole);
         LOGGER.log(Level.FINE, "user successfully created");
      } else {
         LOGGER.log(Level.FINE, "user already exists, hence going to create a local session");
      }

      return true;
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         this.processRequest(request, response);
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new ServletException("Exception during SAML authentication" + var4);
      }
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      try {
         this.processRequest(request, response);
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new ServletException("Exception during SAML authentication" + var4);
      }
   }

   protected void createFailedLogin(String loginName, String domainName, HttpServletRequest request, Auth auth) {
      try {
         if (loginName == null) {
            Properties accountProps = this.getAccountDetails(request, auth);
            loginName = accountProps.getProperty("userName");
            domainName = accountProps.getProperty("domain");
         }

         request.setAttribute("AUTHRULE_NAME", "SAML");
         AuthUtil.auditLoginStatus(loginName, "System", domainName, LOGIN_STATUS.FAILED, request, null);
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "Exception occured while creating failed login audit", (Throwable)var6);
      }
   }

   protected static enum loginStatus {
      UNAUTHENTICATED,
      SAME_USER_LOGGED_IN,
      DIFFERENT_USER_LOGGED_IN;
   }
}
