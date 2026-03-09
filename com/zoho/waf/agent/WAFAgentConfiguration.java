package com.zoho.waf.agent;

import com.zoho.waf.util.ConfigLocationUtil;
import com.zoho.waf.util.FileUtil;
import com.zoho.waf.util.constant.AgentConfigurationConstant;
import java.io.IOException;

public interface WAFAgentConfiguration {
   String getAppName();

   String getPortalID();

   default String getWAFServerHost() {
      return "http://localhost:8080";
   }

   default int getAgentPort() {
      return 8080;
   }

   default AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE getWAFConfigSource() {
      return AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE.LOCAL;
   }

   default String getAgentConfigLocation() {
      try {
         return ConfigLocationUtil.getDefaultWAFConfigurationDir().getCanonicalPath();
      } catch (IOException var2) {
         return null;
      }
   }

   default String getAgentConfigCache() {
      return FileUtil.getUserHomeDir();
   }

   default AgentAuthenticator getAgentAuthenticator() {
      return null;
   }
}
