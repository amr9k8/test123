package com.zoho.waf.internal;

import com.zoho.waf.agent.WAFAgentConfiguration;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.auth.AuthorizationProviderRegistry;
import com.zoho.waf.api.http.WAFAppHttpAPIConfiguration;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.event.transfer.WAFOrgEventTransferAPIRegistry;
import com.zoho.waf.internal.auth.IAMAuthenticationProvider;
import com.zoho.waf.internal.transferapi.ZohoLogsTransferAPI;
import com.zoho.waf.plugin.servlet.WAFFilter;
import java.util.logging.Level;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class SecurityFilter extends WAFFilter {
   private SecurityFilterProperties securityFilterProperties;

   @Override
   public void init(FilterConfig filterConfig) throws ServletException {
      try {
         ZohoAgentConfiguration agentConfiguration = new ZohoAgentConfiguration(filterConfig);
         this.init(agentConfiguration);
         WAFAgentV0 agentV0 = WAFAgentV0.getInstance(this.agentProxy, filterConfig);
         if (agentV0.isInitialised()) {
            this.initWAFAgentV0(agentV0);
         }
      } catch (Exception var4) {
         throw new ServletException(var4);
      }
   }

   @Override
   public void init(WAFAgentConfiguration agentConfiguration) throws WAFAgentException {
      AuthorizationProviderRegistry.addAuthorizationProvider(new IAMAuthenticationProvider());
      WAFOrgEventTransferAPIRegistry.addOrgEventTransferAPI(new ZohoLogsTransferAPI());
      this.securityFilterProperties = new SecurityFilterProperties(agentConfiguration);
      this.agentProxy = this.securityFilterProperties;
   }

   public SecurityRequestWrapper getWrappedRequest(ServletRequest servletRequest, ServletResponse servletResponse) throws ServletException {
      SecurityRequestWrapper requestWrapper = new SecurityRequestWrapper((HttpServletRequest)servletRequest, (HttpServletResponse)servletResponse);
      if (this.securityFilterProperties != null) {
         requestWrapper.setWafAgentV0(this.securityFilterProperties.getAgentV0());
      }

      return requestWrapper;
   }

   protected void initWAFAgentV0(WAFAgentV0 agentV0) throws WAFAgentException {
      if (this.securityFilterProperties.getAgentV0() != null) {
         LOGGER.log(Level.SEVERE, "WAFAgent V0 has already been initialized");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_V0_INITIALISATION_FAILED);
      } else {
         this.securityFilterProperties.setAgentV0(agentV0);
         WAFAppAPIConfiguration appAPIConfiguration = this.agentProxy.getWAFApp().getAppAPIConfiguration();
         if (appAPIConfiguration != null) {
            WAFAppHttpAPIConfiguration httpAPIConfiguration = (WAFAppHttpAPIConfiguration)appAPIConfiguration.getInstance(
               this.agentProxy, APIDefinition.PROTOCOL.HTTP
            );
            if (httpAPIConfiguration != null && !httpAPIConfiguration.getAPIs().isEmpty()) {
               agentV0.initHttpAPIConfiguration(httpAPIConfiguration);
            }
         }
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public HttpAPIDefinition getWrappedRequest(ServletRequest var1, ServletResponse var2) throws ServletException {
      return this.getWrappedRequest(var1, var2);
   }
}
