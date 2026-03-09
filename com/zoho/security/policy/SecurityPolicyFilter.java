package com.zoho.security.policy;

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
import javax.servlet.http.HttpServletResponse;

public class SecurityPolicyFilter implements Filter {
   private static final Logger LOGGER = Logger.getLogger(SecurityPolicyFilter.class.getName());

   public void init(FilterConfig filterConfig) throws ServletException {
      String cacheImplClassString = filterConfig.getInitParameter("cache-impl");
      if (cacheImplClassString != null) {
         ClassLoader cl = Thread.currentThread().getContextClassLoader();

         try {
            SecurityPolicyValidator.cacheImpl = (SecurityPolicyCache)cl.loadClass(cacheImplClassString).newInstance();
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var5) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occurred while creating instance of SecurityPolicyCache impl. Name : {0}, Exception : {1}",
               new Object[]{cacheImplClassString, var5.getMessage()}
            );
         }
      }
   }

   public void doFilter(ServletRequest req, ServletResponse res, FilterChain fc) throws IOException, ServletException {
      HttpServletRequest request = (HttpServletRequest)req;
      HttpServletResponse response = (HttpServletResponse)res;

      try {
         SecurityPolicyValidator.validatePolicy(request);
      } catch (SecurityPolicyException var7) {
         request.setAttribute(SecurityPolicyException.class.getName(), var7);
         response.sendError(400, var7.getMessage());
         return;
      }

      fc.doFilter(request, response);
   }

   public void destroy() {
   }
}
