package com.adventnet.filters;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Pattern;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

public class ParamWrapperFilter implements Filter {
   private static final Log LOG = LogFactory.getLog(ParamWrapperFilter.class);
   private static final String DEFAULT_BLACKLIST_PATTERN = "(.*\\.|^|.*|\\[('|\"))(c|C)lass(\\.|('|\")]|\\[).*";
   private static final String INIT_PARAM_NAME = "excludeParams";
   private Pattern pattern;

   public void init(FilterConfig filterConfig) throws ServletException {
      String initParameter = filterConfig.getInitParameter("excludeParams");
      String toCompile;
      if (initParameter != null && initParameter.trim().length() > 0) {
         toCompile = initParameter;
      } else {
         toCompile = "(.*\\.|^|.*|\\[('|\"))(c|C)lass(\\.|('|\")]|\\[).*";
      }

      this.pattern = Pattern.compile(toCompile, 32);
   }

   public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
      ParamWrapperFilter.ParamFilteredRequest wrapper = null;
      if (request instanceof HttpServletRequest) {
         wrapper = new ParamWrapperFilter.ParamFilteredRequest(request, this.pattern);
      }

      if (wrapper != null) {
         chain.doFilter(wrapper, response);
      } else {
         chain.doFilter(request, response);
      }
   }

   public void destroy() {
   }

   static class ParamFilteredRequest extends HttpServletRequestWrapper {
      private final Pattern pattern;
      private boolean read_stream = false;

      public ParamFilteredRequest(ServletRequest request, Pattern pattern) {
         super((HttpServletRequest)request);
         this.pattern = pattern;
      }

      public Enumeration getParameterNames() {
         List finalParameterNames = new ArrayList();

         for (String parameterName : Collections.list(super.getParameterNames())) {
            if (!this.pattern.matcher(parameterName).matches()) {
               finalParameterNames.add(parameterName);
            }
         }

         return Collections.enumeration(finalParameterNames);
      }

      private void logCatchedException(IOException ex) {
         ParamWrapperFilter.LOG.error("[ParamFilteredRequest]: Exception catched: ", ex);
      }
   }
}
