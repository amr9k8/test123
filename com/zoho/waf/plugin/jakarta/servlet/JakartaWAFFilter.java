package com.zoho.waf.plugin.jakarta.servlet;

import com.zoho.waf.agent.WAFAgentConfiguration;
import com.zoho.waf.agent.WAFAgentConfigurationImpl;
import com.zoho.waf.agent.WAFContextManager;
import com.zoho.waf.agent.http.WAFHttpAPIInterceptor;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.util.constant.CommonConstant;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JakartaWAFFilter extends WAFHttpAPIInterceptor implements Filter {
   public static final Logger LOGGER = Logger.getLogger(JakartaWAFFilter.class.getName());

   public void init(FilterConfig filterConfig) throws ServletException {
      try {
         WAFAgentConfiguration agentConfiguration = new WAFAgentConfigurationImpl();
         super.init(agentConfiguration);
      } catch (Exception var3) {
         throw new ServletException(var3);
      }
   }

   public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
      if (!this.isAgentEnabled()) {
         filterChain.doFilter(servletRequest, servletResponse);
      } else {
         if (this.agentProxy.getApiHttpRequestCharacterEncoding() != null) {
            servletRequest.setCharacterEncoding(this.agentProxy.getApiHttpRequestCharacterEncoding());
         } else {
            servletRequest.setCharacterEncoding(CommonConstant.STD_CHARSET.name());
         }

         if (this.agentProxy.getApiHttpResponseCharacterEncoding() != null) {
            servletResponse.setCharacterEncoding(this.agentProxy.getApiHttpResponseCharacterEncoding());
         }

         HttpAPIDefinition inputHttpAPi = this.getWrappedRequest(servletRequest, servletResponse);
         if (inputHttpAPi == null) {
            LOGGER.log(Level.SEVERE, "Wrapped request is NULL");
            throw new ServletException(new NullPointerException("NULL"));
         } else {
            HttpResponseDefinition responseDefinition = inputHttpAPi.getResponse();

            try {
               this.interceptBefore(inputHttpAPi);
               if (!this.isWAFRequest(inputHttpAPi) && !responseDefinition.isCommitted()) {
                  HttpServletRequest wrappedRequest = (HttpServletRequest)inputHttpAPi;
                  HttpServletResponse wrappedResponse = (HttpServletResponse)responseDefinition;
                  filterChain.doFilter(wrappedRequest, wrappedResponse);
               }

               this.interceptAfter(inputHttpAPi);
            } catch (Exception var11) {
               LOGGER.log(
                  Level.SEVERE,
                  "Exception occurred while validating the request {0} : {1} , ReqContenttype : {2} , status {3}  ",
                  new Object[]{var11.getMessage(), inputHttpAPi.getURI(), inputHttpAPi.getContentType(), responseDefinition.getStatus()}
               );
               throw new ServletException(var11);
            } finally {
               WAFContextManager.getInstance().clear();
            }
         }
      }
   }

   public boolean isWAFRequest(HttpRequestDefinition requestDefinition) throws IOException {
      return requestDefinition instanceof APIDefinition ? super.isWAFRequest((HttpAPIDefinition)requestDefinition) : false;
   }

   protected HttpAPIDefinition getWrappedRequest(ServletRequest servletRequest, ServletResponse servletResponse) throws ServletException {
      HttpServletRequest request = (HttpServletRequest)servletRequest;
      HttpServletResponse response = (HttpServletResponse)servletResponse;
      return new JakartaWAFRequestWrapper(request, response);
   }
}
