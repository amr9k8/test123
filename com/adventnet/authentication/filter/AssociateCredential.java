package com.adventnet.authentication.filter;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.RoleAssociator;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import java.io.IOException;
import java.security.Principal;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.lang3.StringUtils;

public class AssociateCredential implements Filter {
   private static Logger logger = Logger.getLogger(AssociateCredential.class.getName());
   private static final String SSOID = System.getProperty("org.apache.catalina.authenticator.Constants.SSO_SESSION_COOKIE_NAME", "JSESSIONIDSSO");
   private static RoleAssociator roleAssociator = null;

   public void init(FilterConfig filterConfig) throws ServletException {
      logger.log(Level.FINER, "init invoked with Filter Config : {0}", filterConfig);
      String roleAssociatorClass = filterConfig.getInitParameter("DynamicRoleAssociator");
      if (roleAssociatorClass == null || roleAssociatorClass.isEmpty()) {
         roleAssociatorClass = "com.adventnet.authentication.DefaultRoleAssociator";
      }

      try {
         logger.log(Level.INFO, "roleAssociator :: " + roleAssociatorClass);
         roleAssociator = (RoleAssociator)Class.forName(roleAssociatorClass).newInstance();
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new ServletException("Exception occurred while instantiating RoleAssociator class :: " + var4.getMessage());
      }
   }

   public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
      logger.log(Level.FINER, "doFilter invoked");
      String reqURI = null;
      HttpServletRequest hreq = (HttpServletRequest)servletRequest;
      StringBuffer debugmsg = new StringBuffer("debug info : ");
      String sessionIdName = servletRequest.getServletContext().getSessionCookieConfig().getName();
      sessionIdName = sessionIdName != null ? sessionIdName : "JSESSIONID";

      try {
         reqURI = hreq.getRequestURI();
         Principal principal = hreq.getUserPrincipal();
         if (principal == null) {
            logger.log(Level.FINE, "unauthenticated request, valve ignored");
            filterChain.doFilter(servletRequest, servletResponse);
            StringBuffer var21 = null;
            return;
         }

         debugmsg.append("\n principal = " + principal);
         if (this.ignoreCredentialForRequest(hreq, reqURI)) {
            filterChain.doFilter(servletRequest, servletResponse);
            StringBuffer var20 = null;
            return;
         }

         debugmsg.append("\n reqURI = " + reqURI);
         HttpSession httpSession = hreq.getSession();
         if (httpSession == null) {
            logger.log(Level.SEVERE, "httpSession obtained is null, ignoring credentialAssociation valve");
            logger.log(Level.FINE, "{0}", debugmsg.toString());
            filterChain.doFilter(servletRequest, servletResponse);
            StringBuffer var19 = null;
            return;
         }

         debugmsg.append("\n httpSession = " + httpSession);
         String ssoId = (String)httpSession.getAttribute("JSESSIONIDSSO");
         if (ssoId == null) {
            logger.log(Level.SEVERE, "ssoId obtained is null, ignoring credentialAssociation valve");
            logger.log(Level.FINE, "{0}", debugmsg.toString());
            filterChain.doFilter(servletRequest, servletResponse);
            StringBuffer var18 = null;
            return;
         }

         debugmsg.append("\n ssoId = " + ssoId);
         Credential credential = AuthDBUtil.constructCredential(hreq.getContextPath(), ssoId, hreq, roleAssociator.getDynamicRoles(hreq));
         if (credential == null || credential.isEmpty()) {
            debugmsg.append("\n credential constructed = " + credential);
            logger.log(Level.SEVERE, "unhandled case occured where credential could not be constructed");
            logger.log(Level.INFO, "{0}", debugmsg.toString());
            reqURI = hreq.getContextPath();
            httpSession.invalidate();
            logger.log(Level.WARNING, "session invalidated as credential could not be constructed, forwarding to servlet path : {0}", reqURI);
            HttpServletResponse hres = (HttpServletResponse)servletResponse;
            AuthUtil.clearCookies(hreq, hres, new String[]{SSOID, sessionIdName});
            reqURI = StringUtils.isEmpty(reqURI) ? "/" : reqURI;
            hres.sendRedirect(reqURI);
            StringBuffer var17 = null;
            return;
         }

         logger.log(Level.FINE, "credential constructed via ssoId is set in thread local");
         credential.setAuthRuleName((String)httpSession.getAttribute("AUTHRULE_NAME"));
         AuthUtil.setUserCredential(credential);
         httpSession.setAttribute("com.adventnet.authentication.Credential", credential);
         filterChain.doFilter(servletRequest, servletResponse);
         AuthUtil.flushCredentials();
         StringBuffer var16 = null;
      } finally {
         logger.log(Level.FINE, "associateCredential filter returned for reqURI : {0}", reqURI);
      }
   }

   protected boolean ignoreCredentialForRequest(HttpServletRequest hreq, String reqURI) {
      if (reqURI == null
         || !reqURI.endsWith(".png")
            && !reqURI.endsWith(".jpg")
            && !reqURI.endsWith(".css")
            && !reqURI.endsWith(".js")
            && !reqURI.endsWith(".gif")
            && !reqURI.endsWith(".jpeg")
            && !reqURI.endsWith(".bmp")
            && !reqURI.endsWith(".html")
            && !reqURI.endsWith(".eot")) {
         return false;
      } else {
         logger.log(Level.FINE, "ignored for reqURI : {0}", reqURI);
         return true;
      }
   }

   public void destroy() {
      logger.log(Level.INFO, "destroy invoked");
   }
}
