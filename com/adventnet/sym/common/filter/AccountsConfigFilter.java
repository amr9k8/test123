package com.adventnet.sym.common.filter;

import com.adventnet.iam.security.IAMSecurityException;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceController;
import com.manageengine.adssp.server.util.StringUtil;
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
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class AccountsConfigFilter implements Filter {
   private RequestDispatcher root = null;
   private FilterConfig config = null;
   private String forward = null;
   private static Logger logger = Logger.getLogger(EncodingFilter.class.getName());
   private static List<String> unsecuredAccountsURLs = Arrays.asList(
      "/ServletAPI/accounts/initApplication",
      "/ServletAPI/accounts/selfservice",
      "/ServletAPI/accounts/mfa",
      "/ServletAPI/accounts/umcp",
      "/ServletAPI/accounts/disclaimer",
      "/ServletAPI/accounts/enrollment"
   );

   public void init(FilterConfig filterconfig) {
      this.config = filterconfig;
      this.forward = filterconfig.getInitParameter("forward");
   }

   public void doFilter(ServletRequest servletrequest, ServletResponse servletresponse, FilterChain filterchain) throws IOException, ServletException {
      String forwardPage = "/AccountSession.cc";

      try {
         String context = ((HttpServletRequest)servletrequest).getContextPath();
         String requestURI = ((HttpServletRequest)servletrequest).getRequestURI();
         requestURI = requestURI.replaceFirst(context, "");
         HttpServletResponse response = (HttpServletResponse)servletresponse;
         String isGina = servletrequest.getParameter("isGina");
         if (isGina != null && isGina.equalsIgnoreCase("true")) {
            isGina = "true";
            forwardPage = "/AccountSession.cc?isGina=true";
         } else {
            isGina = "false";
         }

         if (!requestURI.equalsIgnoreCase("/accounts/Reset")
            && !requestURI.equalsIgnoreCase("/accounts/UnLock")
            && servletrequest.getParameter("serviceName") == null) {
            HttpSession session = ((HttpServletRequest)servletrequest).getSession();
            String operation = (String)session.getAttribute("PSS_OPERATION");
            String redirectHomeURL = servletrequest.getParameter("REDIRECT_HOME_URL");
            if (redirectHomeURL != null) {
               session.setAttribute("REDIRECT_HOME_URL", redirectHomeURL);
            }

            if (((HttpServletRequest)servletrequest).getUserPrincipal() != null
               && (!MFAUtil.hasSystemMFASession(session) || !operation.equalsIgnoreCase("enrollment"))
               && (operation == null || !operation.equalsIgnoreCase("disclaimer"))
               && !requestURI.contains("accounts/SessionExpiry")
               && (!requestURI.contains("accounts/secureLink") || !"TWOFACTOR".equalsIgnoreCase(((HttpServletRequest)servletrequest).getParameter("operation")))
               && (
                  StringUtil.isEmpty((String)session.getAttribute("mfa_transaction_id"))
                     || !"TWOFACTOR".equalsIgnoreCase((String)session.getAttribute("PSS_OPERATION"))
               )) {
               ((HttpServletResponse)servletresponse).sendRedirect(((HttpServletRequest)servletrequest).getContextPath() + "/authorization.do");
            } else {
               if (unsecuredAccountsURLs.contains(requestURI)
                  && operation == null
                  && (
                     !requestURI.equals("/ServletAPI/accounts/selfservice")
                        || servletrequest.getParameter("isFromLoginPage") == null && servletrequest.getParameter("isFromEndUserPage") == null
                        || servletrequest.getParameter("OPERATION") == null
                  )) {
                  JSONObject responseObject = new JSONObject();
                  responseObject.put("LOAD", "N/A");
                  responseObject.put("REPLACE_LOCATION", context + "/AccountsSignOut.cc?isGina=" + isGina);
                  CommonUtil.setResponseText((HttpServletResponse)servletresponse, responseObject.toString());
                  return;
               }

               if (isGina.equalsIgnoreCase("true")) {
                  session.setAttribute("IS_GINA", true);
               }

               if (!requestURI.startsWith("/accounts/authVerify")) {
                  if (requestURI.contains("accounts/SessionExpiry")) {
                     servletrequest.setAttribute("isGina", isGina);

                     try {
                        ArrayList<String> excludeParams = new ArrayList<>();
                        if (session.getAttribute("SSPR_LOGONAGENT_PROPS") != null) {
                           excludeParams.add("SSPR_LOGONAGENT_PROPS");
                           if (session.getAttribute("FIDO_SECURE_QR_STATE") != null) {
                              FIDOAuthenticator.clearFIDOAuthTransaction(session, new JSONObject());
                           }
                        }

                        PasswordSelfServiceController.invalidateSession(session, true, excludeParams);
                     } catch (Exception var14) {
                        logger.log(Level.INFO, var14.getMessage());
                     }

                     response.setContentType("text/html");
                     servletrequest.getRequestDispatcher("/jsp/accounts/SessionExpire.jsp").include(servletrequest, servletresponse);
                     return;
                  }

                  filterchain.doFilter(servletrequest, servletresponse);
                  return;
               }

               session.removeAttribute("MOBILE_SITE");
               JSONObject logonAgentProps = null;
               if (session.getAttribute("SSPR_LOGONAGENT_PROPS") != null) {
                  logonAgentProps = (JSONObject)session.getAttribute("SSPR_LOGONAGENT_PROPS");
               }

               String logonAgentId = session.getAttribute("AUTHORIZED_LOGON_AGENT_ID") != null
                  ? (String)session.getAttribute("AUTHORIZED_LOGON_AGENT_ID")
                  : null;
               if (operation != null || servletrequest.getParameter("operation") != null) {
                  if (operation == null
                     || servletrequest.getParameter("operation") != null && !operation.equalsIgnoreCase(servletrequest.getParameter("operation"))) {
                     session.invalidate();
                     session = ((HttpServletRequest)servletrequest).getSession();
                     operation = servletrequest.getParameter("operation");
                     session.setAttribute("PSS_OPERATION", operation);
                     if (logonAgentProps != null && (operation.equalsIgnoreCase("reset") || operation.equalsIgnoreCase("unLock"))) {
                        session.setAttribute("SSPR_LOGONAGENT_PROPS", logonAgentProps);
                     }

                     if (!StringUtil.isEmpty(logonAgentId)) {
                        session.setAttribute("AUTHORIZED_LOGON_AGENT_ID", logonAgentId);
                     }
                  }

                  if (redirectHomeURL != null) {
                     session.setAttribute("REDIRECT_HOME_URL", redirectHomeURL);
                  }

                  filterchain.doFilter(servletrequest, servletresponse);
                  return;
               }

               this.root = this.config.getServletContext().getRequestDispatcher(forwardPage);
            }

            if (servletresponse.isCommitted()) {
               this.root.include(servletrequest, servletresponse);
            } else {
               this.root.forward(servletrequest, servletresponse);
            }
         } else {
            if (servletrequest.getParameter("isGina") != null && servletrequest.getParameter("isGina").equalsIgnoreCase("yes")) {
               isGina = "true";
            }

            boolean isReset = requestURI.toLowerCase().contains("reset")
               || servletrequest.getParameter("serviceName") != null && servletrequest.getParameter("serviceName").equalsIgnoreCase("reset");
            ((HttpServletResponse)servletresponse)
               .sendRedirect(context + "/accounts/authVerify?operation=" + (isReset ? "reset" : "unlock") + "&isGina=" + isGina);
         }
      } catch (IAMSecurityException var15) {
         throw var15;
      } catch (ADSSPException var16) {
         throw var16;
      } catch (Exception var17) {
         logger.log(Level.SEVERE, var17.getMessage());
         throw new ServletException(var17);
      }
   }

   public void destroy() {
      this.root = null;
   }
}
