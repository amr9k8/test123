package com.adventnet.sym.common.filter.sso;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.sym.adsm.common.server.admin.FilterHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.sso.NTLMHandler;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import jespa.http.HttpSecurityServletRequest;
import jespa.security.SecurityPrincipal;

public class CredentialHandler implements Filter {
   private static Logger logger = Logger.getLogger(CredentialHandler.class.getName());

   public void init(FilterConfig filterConfig) {
   }

   public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws ServletException, IOException {
      try {
         ServletRequest requestRef = request;
         if (request instanceof SecurityRequestWrapper) {
            requestRef = ((SecurityRequestWrapper)request).getRequest();
         }

         if (NTLMHandler.isJespaJarExist() && requestRef instanceof HttpSecurityServletRequest) {
            HttpSecurityServletRequest jespaReq = (HttpSecurityServletRequest)requestRef;
            SecurityPrincipal jespaPrincipal = (SecurityPrincipal)jespaReq.getUserPrincipal();
            String username = jespaPrincipal.getUsername();
            String domain = jespaPrincipal.getDomain();
            HttpServletRequest hreq = (HttpServletRequest)requestRef;
            if (username != null && domain != null) {
               logger.log(Level.FINE, "Successfully authenticated user : " + username + "\t| domain : " + domain);
               hreq.getSession().setAttribute("NTLM_DOMAIN", domain);
               hreq.getSession().setAttribute("NTLM_USER", username);
               hreq.getSession().setAttribute("NTLM", "success");
               hreq.getSession().setAttribute("SSP_SSO_AUTH", "true");
            }

            HttpServletRequestWrapper jRequestWrapper = (HttpServletRequestWrapper)requestRef;
            HttpServletRequest origRequest = (HttpServletRequest)jRequestWrapper.getRequest();
            CredentialHandler.CredRequestWrapper hreqWrapper = new CredentialHandler.CredRequestWrapper(jespaReq, origRequest);
            chain.doFilter(hreqWrapper, response);
         } else {
            chain.doFilter(request, response);
         }
      } catch (ADSSPException | IAMSecurityException var13) {
         throw var13;
      } catch (Exception var14) {
         logger.log(Level.SEVERE, var14.getMessage());
         throw new ServletException(var14);
      }
   }

   public void destroy() {
   }

   class CredRequestWrapper extends HttpSecurityServletRequest {
      HttpServletRequest origRequest = null;

      public CredRequestWrapper(HttpSecurityServletRequest request, HttpServletRequest origRequest) {
         super(request, FilterHandler.getInstance().getNTLMService(((SecurityPrincipal)request.getUserPrincipal()).getDomain()), request.getSecurityProvider());
         this.origRequest = origRequest;
      }

      public boolean isUserInRole(String role) {
         return this.origRequest.isUserInRole(role);
      }
   }
}
