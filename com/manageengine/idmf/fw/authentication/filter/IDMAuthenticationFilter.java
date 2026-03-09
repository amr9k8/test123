package com.manageengine.idmf.fw.authentication.filter;

import com.manageengine.idmf.fw.authentication.IDMAuthenticationUtil;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class IDMAuthenticationFilter implements Filter {
   private static final Logger LOGGER = Logger.getLogger(IDMAuthenticationFilter.class.getName());
   private Pattern allowedPattern = null;
   private Pattern ajaxPattern = null;

   public void init(FilterConfig fc) throws ServletException {
      try {
         String include = fc.getInitParameter("include");
         if (include != null && include.length() > 0) {
            this.allowedPattern = Pattern.compile(include);
            String ajax = fc.getInitParameter("ajax");
            if (ajax != null && ajax.length() > 0) {
               this.ajaxPattern = Pattern.compile(ajax);
            }
         }
      } catch (Exception var4) {
         throw new ServletException("Exception initializing AuthenticationFilter", var4);
      }
   }

   public void doFilter(ServletRequest req, ServletResponse res, FilterChain fc) throws IOException, ServletException {
      HttpServletRequest request = (HttpServletRequest)req;
      HttpServletResponse response = (HttpServletResponse)res;

      try {
         LOGGER.log(Level.FINE, "Entering into IDMAuthenticationFilter");
         String uri = request.getRequestURI();
         String path = uri.substring(request.getContextPath().length());
         String dispatcherType = request.getDispatcherType().name();
         JSONObject responseObj = new JSONObject();
         boolean isAjaxRequest = this.ajaxPattern != null && this.ajaxPattern.matcher(uri).matches();
         LOGGER.info("uri:" + uri + "\npath:" + path + "\ndispatcherType:" + dispatcherType);
         if (this.allowedPattern != null && this.allowedPattern.matcher(uri).matches()) {
            boolean isIDMAEnabled = IDMAuthenticationUtil.verifyIDMA(request);
            if (isIDMAEnabled) {
               boolean isSessionExists = IDMAuthenticationUtil.verifyUserSession();
               if (isSessionExists) {
                  if (isAjaxRequest) {
                     responseObj.put("idmfilterredirect", IDMAuthenticationUtil.getServiceUrl());
                     response.getWriter().println(responseObj.toString());
                     return;
                  }

                  response.sendRedirect("/");
               } else {
                  fc.doFilter(req, res);
               }
            } else {
               if (isAjaxRequest) {
                  responseObj.put("idmfilterredirect", IDMAuthenticationUtil.getBaseLoginRedirectUrl());
                  response.getWriter().println(responseObj.toString());
                  return;
               }

               response.sendRedirect(IDMAuthenticationUtil.getBaseLoginRedirectUrl());
            }
         } else {
            fc.doFilter(req, res);
         }

         LOGGER.log(Level.FINE, "Leaving from IDMAuthenticationFilter");
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, var13.getMessage(), (Throwable)var13);
      }
   }

   public void destroy() {
   }
}
