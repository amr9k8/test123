package com.zoho.waf.api;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.http.WAFAppHttpAPIConfiguration;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.api.type.HttpAPIDefinition;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WAFAppAPIConfiguration {
   private static final Logger LOGGER = Logger.getLogger(WAFAppAPIConfiguration.class.getName());
   private Map<String, WAFAppAPIConfiguration> protocolVsConfiguration = new HashMap<>();
   private Set<WAFAppAPI> configurations = new HashSet<>();
   private WAFAgentProxy agent;

   public WAFAppAPIConfiguration(WAFAgentProxy agentProxy) {
      this.agent = agentProxy;
   }

   public WAFAgentProxy getWAFAgent() {
      return this.agent;
   }

   public void addAPI(WAFAppAPI api) throws APIException {
      if (!this.configurations.contains(api.getName())) {
         this.configurations.add(api);
      } else {
         LOGGER.log(Level.WARNING, "App API: {0} already Initialized so Duplicate API Initialization is not allowed", api.getName());
         throw new APIException(APIErrorCode.DUPLICATE_APP_API);
      }
   }

   public void removeAPI(WAFAppAPI api) {
      this.configurations.remove(api);
   }

   public WAFAppAPI getAPI(WAFAppAPI api) {
      return this.configurations.stream().filter(storedAPI -> {
         return storedAPI.equals(api);
      }).findFirst().orElse(null);
   }

   public WAFAppAPI getAPI(Object key) throws APIException, APIValidationException {
      return null;
   }

   public Collection<WAFAppAPI> getAPIs() {
      return this.configurations;
   }

   public WAFAppAPIConfiguration getProtocolConfiguration(APIDefinition.PROTOCOL protocol) {
      return this.protocolVsConfiguration.get(protocol.name());
   }

   public Map<String, WAFAppAPIConfiguration> getProtocolConfiguration() {
      return this.protocolVsConfiguration;
   }

   public Collection<WAFAppAPI> getConfigurations() {
      return this.configurations;
   }

   public WAFAppAPIConfiguration getInstance(WAFAgentProxy agentProxy, APIDefinition.PROTOCOL protocol) {
      WAFAppAPIConfiguration config = this.protocolVsConfiguration.get(protocol.name());
      if (config == null) {
         if (protocol == APIDefinition.PROTOCOL.HTTP) {
            config = new WAFAppHttpAPIConfiguration(agentProxy);
         } else {
            config = new WAFAppAPIConfiguration(agentProxy);
         }

         this.protocolVsConfiguration.put(protocol.name(), config);
      }

      return config;
   }

   public void handleAPINotFound(HttpAPIDefinition apiDefinition) throws APIValidationException, APIException {
   }
}
