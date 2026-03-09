package com.zoho.waf.util.constant;

public class AgentConfigurationConstant {
   public static final String WAF_PROPERTIES_FILE = "waf.properties";
   public static final String WAF_APP_NAME = "waf.app.name";
   public static final String WAF_PORTAL_ID = "waf.portal.id";
   public static final String WAF_SERVER_HOST = "waf.server.host";
   public static final String WAF_SERVER_HOST_DEFAULT = "http://localhost:8080";
   public static final String WAF_AGENT_PORT = "waf.agent.port";
   public static final int WAF_AGENT_PORT_DEFAULT = 8080;
   public static final String WAF_CONFIG_SOURCE = "waf.config.source";
   public static final String WAF_CONFIG_LOCATION = "waf.config.location";
   public static final String WAF_CONFIG_CACHE = "waf.config.cache";
   public static final String WAF_AGENT_HOME_DIR_NAME = "${home}";
   public static final int AGENT_SCHEDULER_POOL_SIZE_DV = 4;
   public static final String SYSTEMAUTH_INTRADC_PRIVATEKEY = "waf.agent.authenticator.systemauth.intradc.privatekey";

   public static enum WAF_CONFIG_SOURCE_VALUE {
      REMOTE,
      LOCAL;

      // $VF: synthetic method
      private static AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE[] $values() {
         return new AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE[]{REMOTE, LOCAL};
      }
   }
}
