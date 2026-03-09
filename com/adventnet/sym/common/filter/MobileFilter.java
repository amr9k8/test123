package com.adventnet.sym.common.filter;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.sym.adsm.common.server.admin.FilterHandler;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.IOException;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletContext;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class MobileFilter implements Filter {
   private static final Logger LOGGER = Logger.getLogger(MobileFilter.class.getName());

   public void destroy() {
   }

   public void init(FilterConfig filterconfig) {
   }

   public void doFilter(ServletRequest servletrequest, ServletResponse servletresponse, FilterChain filterchain) throws IOException, ServletException {
      try {
         HttpSession sessionValid = ((HttpServletRequest)servletrequest).getSession(false);
         if (sessionValid != null) {
            sessionValid.removeAttribute("showDomainUserLogin");
         }

         String token = servletrequest.getParameter("Token");
         String requestURI = ((HttpServletRequest)servletrequest).getRequestURI();
         FilterHandler filterHandler = FilterHandler.getInstance();
         if (!filterHandler.isAuthorizedMobURL((HttpServletRequest)servletrequest)) {
            LOGGER.log(Level.SEVERE, "invalid url access URL:" + requestURI);
            HttpServletResponse response = (HttpServletResponse)servletresponse;
            response.sendError(404);
         } else {
            String operation = (String)((HttpServletRequest)servletrequest).getSession().getAttribute("PSS_OPERATION");
            JSONObject authStatus = (JSONObject)((HttpServletRequest)servletrequest).getSession().getAttribute("AUTH_STATUS");
            if ((
                  sessionValid == null
                     || !sessionValid.isNew()
                     || !StringUtil.isEmpty(token)
                     || requestURI.contains("/m/mDeviceEnrollment")
                     || requestURI.contains("/m/mReset")
                     || requestURI.contains("/m/mUnlock")
                     || requestURI.contains("/m/mSessionExpiry")
               )
               && (!requestURI.contains("/m/mDisclaimer") || operation != null && operation.equalsIgnoreCase("disclaimer") && authStatus != null)) {
               servletrequest.setCharacterEncoding(System.getProperty("file.encoding"));
               servletresponse.setCharacterEncoding(System.getProperty("file.encoding"));
               HttpSession session = ((HttpServletRequest)servletrequest).getSession();
               Locale locale = (Locale)session.getAttribute("USER_LOCALE");
               Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
               if (locale == null) {
                  locale = ResourceBundleMgr.getInstance().getClientLocale(loginId, (HttpServletRequest)servletrequest);
                  if (requestURI.contains("/m/mReset")
                     || requestURI.contains("/m/mUnlock")
                     || requestURI.contains("/m/mPasswordSelfService")
                     || requestURI.contains("/m/mSearch")) {
                     session.setAttribute("USER_LOCALE", locale);
                  }
               } else {
                  session.setAttribute("USER_LOCALE", locale);
               }

               HttpServletResponse response = (HttpServletResponse)servletresponse;
               if ((requestURI.contains("/m") || requestURI.contains("/m/")) && MobileUtil.isMobileSiteAccessRestricted(requestURI)) {
                  response.sendError(404);
               } else if (session.getAttribute("AUTH_STATUS") == null || !requestURI.contains("/mEnrollment") && !requestURI.contains("/mSelfChangePassword")) {
                  if (requestURI.endsWith("/m/") || requestURI.endsWith("/m") || requestURI.endsWith("/m/home")) {
                     ServletContext context = ((HttpServletRequest)servletrequest).getSession().getServletContext();
                     String contextPath = context.getContextPath();
                     if (!servletresponse.isCommitted()) {
                        if (loginId == null && !requestURI.endsWith("/m/home")) {
                           ((HttpServletResponse)servletresponse).sendRedirect(contextPath + "/m/home");
                           return;
                        }

                        if (loginId != null) {
                           ((HttpServletResponse)servletresponse).sendRedirect(contextPath + "/m/mAuthorization.do?isMobile=true");
                           return;
                        }
                     }
                  }

                  filterchain.doFilter(servletrequest, servletresponse);
               } else {
                  HttpServletResponse resp = (HttpServletResponse)servletresponse;
                  ServletContext context = ((HttpServletRequest)servletrequest).getSession().getServletContext();
                  String contextPath = context.getContextPath();
                  session.removeAttribute("ADMP_SESSION_LOGIN_ID");
                  resp.sendRedirect(contextPath + "/m/home");
               }
            } else {
               LOGGER.log(Level.INFO, "Incorrect session state. Redirecting to /m/home");
               HttpServletResponse response = (HttpServletResponse)servletresponse;
               ServletContext context = ((HttpServletRequest)servletrequest).getSession().getServletContext();
               String contextPath = context.getContextPath();
               response.sendRedirect(contextPath + "/m/home");
            }
         }
      } catch (ADSSPException | IAMSecurityException var17) {
         throw var17;
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, ":: Exception in Mobile filter ::" + var18.getMessage(), (Throwable)var18);
         throw new ServletException(var18);
      }
   }
}
