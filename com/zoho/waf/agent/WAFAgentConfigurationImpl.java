package com.zoho.waf.agent;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.util.ConfigLocationUtil;
import com.zoho.waf.util.FileUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.constant.AgentConfigurationConstant;
import java.io.File;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFAgentConfigurationImpl implements WAFAgentConfiguration {
   private static final Logger LOGGER = Logger.getLogger(WAFAgentConfigurationImpl.class.getName());
   protected Object object;
   protected String appName;
   protected String portalID;
   private Properties properties;
   private String wafPropertiesLocation;
   private String wafServerHost;
   private int agentPort = -1;
   private String agentConfigLocation;
   private String agentConfigCache;
   private AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE wafConfigSource;
   private String intraDCSystemAuthKey;
   private AgentAuthenticator agentAuthenticator;

   public WAFAgentConfigurationImpl(Object object) throws WAFAgentException {
      this.object = object;
      this.initProperties();
   }

   public WAFAgentConfigurationImpl(String wafPropertiesFilePath) throws WAFAgentException {
      this.wafPropertiesLocation = wafPropertiesFilePath;
      this.initProperties();
   }

   public WAFAgentConfigurationImpl() throws WAFAgentException {
      this.initProperties();
   }

   private void initProperties() throws WAFAgentException {
      if (this.object != null) {
         this.initProperties(this.object);
      } else {
         this.initProperties(this.getDefaultProperties());
      }

      this.validateProperties();
      if (this.getWAFConfigSource() == AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE.REMOTE) {
         this.agentAuthenticator = new IntraDCSystemAuthenticator(this.getAppName(), this.intraDCSystemAuthKey);
      }
   }

   protected void initProperties(Object object) throws WAFAgentException {
      this.properties = (Properties)object;
      this.appName = this.properties.getProperty("waf.app.name");
      this.portalID = this.properties.getProperty("waf.portal.id");
      this.setWafServerHost(this.properties.getProperty("waf.server.host"));
      this.setAgentPort(WAFCommonUtil.toInt(this.properties.getProperty("waf.agent.port")));
      this.setWafConfigSource(this.properties.getProperty("waf.config.source"));
      this.setAgentConfigLocation(this.properties.getProperty("waf.config.location"));
      this.setAgentConfigCache(this.properties.getProperty("waf.config.cache"));
      this.setIntraDCSystemAuthKey(this.properties.getProperty("waf.agent.authenticator.systemauth.intradc.privatekey"));
   }

   private Properties getDefaultProperties() throws WAFAgentException {
      File wafPropertiesFile;
      if (this.wafPropertiesLocation == null) {
         wafPropertiesFile = ConfigLocationUtil.getDefaultWAFPropertiesFile();
         this.wafPropertiesLocation = wafPropertiesFile.getAbsolutePath();
      } else {
         wafPropertiesFile = new File(this.wafPropertiesLocation);
      }

      if (!wafPropertiesFile.exists()) {
         LOGGER.log(Level.SEVERE, "WAF properties not found. Configured file location: {0}", this.wafPropertiesLocation);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.AGENT_CONFIGURATION_NOT_EXISTS);
      } else {
         return WAFCommonUtil.convertFileAsProperties(this.wafPropertiesLocation);
      }
   }

   protected void validateProperties() throws WAFAgentException {
      if (this.getPortalID() == null) {
         LOGGER.log(Level.SEVERE, "Portal ID is Null");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.PORTAL_NOT_CONFIGURED);
      } else if (this.getAppName() == null) {
         LOGGER.log(Level.SEVERE, "App is null");
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.APP_NOT_CONFIGURED);
      }
   }

   @Override
   public String getAppName() {
      return this.appName;
   }

   @Override
   public String getPortalID() {
      return this.portalID;
   }

   protected void setWafServerHost(String wafServerHost) {
      if (wafServerHost != null) {
         this.wafServerHost = wafServerHost;
      }
   }

   @Override
   public String getWAFServerHost() {
      return this.wafServerHost;
   }

   protected void setAgentPort(int agentPort) {
      if (agentPort > 0) {
         this.agentPort = agentPort;
      }
   }

   @Override
   public int getAgentPort() {
      return this.agentPort;
   }

   protected void setWafConfigSource(String source) {
      if (source != null) {
         this.wafConfigSource = AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE.valueOf(source);
      }
   }

   @Override
   public AgentConfigurationConstant.WAF_CONFIG_SOURCE_VALUE getWAFConfigSource() {
      return this.wafConfigSource;
   }

   @Override
   public String getAgentConfigLocation() {
      return this.agentConfigLocation;
   }

   protected void setAgentConfigLocation(String agentConfigLocation) {
      if (agentConfigLocation != null) {
         this.agentConfigLocation = agentConfigLocation;
      }
   }

   @Override
   public String getAgentConfigCache() {
      return this.agentConfigCache == null ? FileUtil.getUserHomeDir() : this.agentConfigCache;
   }

   protected void setAgentConfigCache(String agentConfigCache) {
      if (agentConfigCache != null && !"${home}".equalsIgnoreCase(agentConfigCache)) {
         this.agentConfigCache = agentConfigCache;
      }
   }

   protected void setIntraDCSystemAuthKey(String systemAuthKey) {
      this.intraDCSystemAuthKey = systemAuthKey;
   }

   @Override
   public AgentAuthenticator getAgentAuthenticator() {
      return this.agentAuthenticator;
   }
}
