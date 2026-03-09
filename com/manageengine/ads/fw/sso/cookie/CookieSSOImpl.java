package com.manageengine.ads.fw.sso.cookie;

import com.adventnet.authentication.PAM;
import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.sso.CustomSSOAuthenticator;
import com.manageengine.ads.fw.sso.CustomSSOConstants;
import com.manageengine.ads.fw.sso.CustomSSOUserAuthentication;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class CookieSSOImpl implements CustomSSOConstants {
   public static boolean authenticated = false;

   public static void doAction(ServletRequest servletRequest, ServletResponse servletResponse, JSONObject config) throws IOException, ServletException {
      Logger out = Logger.getLogger("ADSLogger");
      HttpServletRequest request = (HttpServletRequest)servletRequest;
      HttpServletResponse response = (HttpServletResponse)servletResponse;
      HttpSession session = request.getSession();
      String uri = request.getRequestURI();

      try {
         TicketHandler ticketHandler = TicketHandler.init(config);
         String ticket = ticketHandler.getCookie(request, "CUSTOM_SSO_TICKET");
         String appName = ticketHandler.getCookie(request, "CUSTOM_SSO_APP_NAME");
         String tagName = ticketHandler.getCookie(request, "CUSTOM_SSO_APP_TAG_NAME");
         String prodName = CommonUtil.getProductName();
         if (appName != null && appName.isEmpty()) {
            appName = null;
         }

         if (appName == null && tagName != null) {
            appName = CommonUtil.getProductName(CommonUtil.getProductIdByTagName(tagName).toString());
         }

         if (appName != null && (tagName == null || tagName.equals("undefined"))) {
            tagName = CommonUtil.getProductTagName(CommonUtil.getProductId(appName));
            ticketHandler.setCookie(request, response, "CUSTOM_SSO_APP_TAG_NAME", tagName);
         }

         if (request.getUserPrincipal() != null && AuthUtil.getUserCredential() != null) {
            String logoutURI = uri.substring(request.getContextPath().length());
            if (!logoutURI.equals("/") && config.optString("LOGOUT_URL").indexOf(logoutURI) != -1) {
               out.log(Level.INFO, "Logout URL! Cookie cleanup in action!");
               ticketHandler.removeTicket(request, response);
               Cookie customSSOTicket = new Cookie("NTLM_LOGGED_OUT", "true");
               customSSOTicket.setSecure(request.isSecure() && CommonUtil.isSecureCookieEnabled());
               response.addCookie(customSSOTicket);
               return;
            }

            if (ticket == null || appName == null) {
               out.log(Level.INFO, "Already Authenticated! Set the ticket in cookies");
               session.setAttribute("Cookie_set", "true");
               ticketHandler.setTicket(request, response, config);
            }

            if (ticketHandler.getTicketFrmCache(ticket) != null) {
               Ticket updateTicket = ticketHandler.getTicketFrmCache(ticket);
               if (session.getMaxInactiveInterval() < 0) {
                  updateTicket.validUpTo = -1L;
               } else {
                  updateTicket.validUpTo = System.currentTimeMillis() / 1000L + session.getMaxInactiveInterval();
               }

               ticketHandler.updateTicket(updateTicket);
            }

            if (SSOutHandler.isSSOutEnabled()
               && ticket != null
               && (session.getAttribute("TICKET_FROM_CACHE") == null || !session.getAttribute("TICKET_FROM_CACHE").equals(ticket))) {
               Ticket ticketObject = ticketHandler.getTicketFrmCache(ticket);
               String clientIPAddress = TicketHandler.getClientIP(request);
               if (ticketObject == null
                  || clientIPAddress == null
                  || !ticketObject.isValidTicket
                  || ticketObject.validUpTo <= System.currentTimeMillis() / 1000L && ticketObject.validUpTo != -1L
                  || !clientIPAddress.equals(ticketObject.ipAddress) && !ReverseProxyHandler.isReverseProxyIP(request)) {
                  session.setAttribute("Cookie_set", "true");
                  ticketHandler.setTicket(request, response, config);
               } else {
                  String tableName = config.optString("DOMAIN_CONFIG_TABLE", null);
                  SSOutHandler.addUserSession(request, session, ticketObject, tableName);
               }
            }

            return;
         }

         if ("true".equals(session.getAttribute("IS_CUSTOM_SSO_AUTHENTICATED"))) {
            if (!uri.equals("/")) {
               out.log(Level.INFO, "Custom SSO is Authenticated. Remove the session attributes!");
               session.removeAttribute("IS_CUSTOM_SSO_AUTHENTICATED");
               session.removeAttribute("CUSTOM_SSO_TICKET_DETAILS");
               session.removeAttribute("CUSTOM_SSO_AUTH_CLASS");
            }

            return;
         }

         if ("false".equals(session.getAttribute("IS_CUSTOM_SSO_AUTHENTICATED"))) {
            String ssoTicket = (String)session.getAttribute("CUSTOM_SSO_TICKET");
            if (ticket.equalsIgnoreCase(ssoTicket)) {
               return;
            }

            session.setAttribute("CUSTOM_SSO_TICKET", ticket);
         }

         if (ticket != null
            && appName != null
            && (!appName.equals(prodName) || CommonUtil.isParentProduct())
            && (request.getAttribute("skipCustomSSO") == null || !(Boolean)request.getAttribute("skipCustomSSO"))) {
            Ticket ticketObj = ticketHandler.getTicket(ticket, appName, request, config);
            String clientIPAddress = TicketHandler.getClientIP(request);
            if (ticketObj != null
               && clientIPAddress != null
               && ticketObj.isValidTicket
               && (ticketObj.validUpTo > System.currentTimeMillis() / 1000L || ticketObj.validUpTo == -1L)
               && (clientIPAddress.equals(ticketObj.ipAddress) || ReverseProxyHandler.isReverseProxyIP(request))) {
               out.log(Level.INFO, "Valid Ticket! Setting SSO details in session for authentication!");
               session.setAttribute("CUSTOM_SSO_TICKET_DETAILS", ticketObj);
               String customSSOAuthClass = config.optString("CUSTOM_SSO_AUTH_CLASS", null);
               String customSSOUserAuthClass = config.optString("CUSTOM_SSO_USER_AUTH_CLASS", null);
               session.setAttribute("CUSTOM_SSO_AUTH_CLASS", customSSOAuthClass);
               if (customSSOUserAuthClass != null) {
                  CustomSSOUserAuthentication authenticator = (CustomSSOUserAuthentication)AuthUtil.createInstance(customSSOUserAuthClass);
                  authenticator.setUserDomainNamePattern(ticketObj, request);
               }

               session.setAttribute("CUSTOM_SSO_TWO_FACTOR_AUTHENTICATED", ticketObj.isTwoFactorAuthenticated);
               request.setAttribute("j_username", ticketObj.loginName);
               request.setAttribute("j_password", ticketObj.ticket);
               request.setAttribute("AUTHRULE_NAME", "CustomSSOAuthenticator");
               String domainName = !ticketObj.isDomainAuthentication ? CommonUtil.getApplicationDomainName() : ticketObj.domainName;
               if (domainName != null) {
                  request.setAttribute(PAM.DOMAINNAME, domainName);
               }

               session.setAttribute("Cookie_set", "true");
               session.setAttribute("sso_type", "cookie");
               session.setAttribute("authenticated", "true");
               session.setAttribute("CUSTOM_SSO_AUTH_COMPLETED", true);
               if (customSSOAuthClass != null) {
                  CustomSSOAuthenticator customSSOAuthenticator = (CustomSSOAuthenticator)AuthUtil.createInstance(customSSOAuthClass);
                  String authenticationUrl = customSSOAuthenticator.getAuthenticationUrl();
                  if (authenticationUrl != null) {
                     session.setAttribute("authenticationUrl", authenticationUrl);
                  }
               }

               request.getRequestDispatcher("/adsf/jsp/common/LoginFormSubmit.jsp").forward(request, response);
               return;
            }

            out.log(Level.INFO, "Invalid Ticket! Cookie cleanup in action!");
            ticketHandler.removeCookie(request, response, "CUSTOM_SSO_TICKET");
            ticketHandler.removeCookie(request, response, "CUSTOM_SSO_APP_NAME");
            ticketHandler.removeCookie(request, response, "CUSTOM_SSO_APP_TAG_NAME");
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      }
   }
}
