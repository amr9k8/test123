package com.zoho.waf.plugin.servlet;

import com.zoho.waf.agent.WAFAgentConfigurationImpl;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.WAFCommonUtil;
import javax.servlet.FilterConfig;

public class WAFAgentServletConfigImpl extends WAFAgentConfigurationImpl {
   private FilterConfig filterConfig;

   public WAFAgentServletConfigImpl(FilterConfig filterConfig) throws WAFAgentException {
      super(filterConfig);
   }

   @Override
   protected void initProperties(Object object) throws WAFAgentException {
      this.filterConfig = (FilterConfig)object;
      this.appName = this.filterConfig.getInitParameter("waf-app-name");
      this.portalID = this.filterConfig.getInitParameter("waf-portal-id");
      this.setAgentPort(WAFCommonUtil.toInt(this.filterConfig.getInitParameter("waf-agent-port")));
      this.setWafServerHost(this.filterConfig.getInitParameter("waf-server-host"));
      this.setAgentConfigCache(this.filterConfig.getInitParameter("waf-config-cache"));
      this.setWafConfigSource(this.filterConfig.getInitParameter("waf-config-source"));
      this.setAgentConfigLocation(this.filterConfig.getInitParameter("waf-config-location"));
   }
}
