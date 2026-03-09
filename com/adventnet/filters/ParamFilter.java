package com.adventnet.filters;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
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

public final class ParamFilter implements Filter {
   FilterConfig filterConfig = null;
   private static Logger logger = Logger.getLogger(ParamFilter.class.getName());

   public void init(FilterConfig filterConfig) throws ServletException {
      this.filterConfig = filterConfig;
   }

   public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
      String regex = this.filterConfig.getInitParameter("excludeParams");
      chain.doFilter(new ParamFilter.ParamFilteredRequest(request, regex), response);
   }

   public void destroy() {
   }

   static class ParamFilteredRequest extends HttpServletRequestWrapper {
      private HttpServletRequest originalRequest;
      private String regex;

      public ParamFilteredRequest(ServletRequest request, String regex) {
         super((HttpServletRequest)request);
         this.originalRequest = (HttpServletRequest)request;
         this.regex = regex;
      }

      public Enumeration getParameterNames() {
         List<String> requestParameterNames = Collections.list(super.getParameterNames());
         List finalParameterNames = new ArrayList();

         for (String parameterName : requestParameterNames) {
            if (!parameterName.matches(this.regex)) {
               finalParameterNames.add(parameterName);
               ParamFilter.logger.log(Level.FINER, "Param : " + parameterName);
            }
         }

         return Collections.enumeration(finalParameterNames);
      }
   }
}
