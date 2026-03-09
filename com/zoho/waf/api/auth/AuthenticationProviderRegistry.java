package com.zoho.waf.api.auth;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuthenticationProviderRegistry {
   private static final Logger LOGGER = Logger.getLogger(AuthenticationProviderRegistry.class.getName());
   private static Map<String, AuthenticationProvider> authenticationProviderMap = new HashMap<>();

   public static void addAuthenticationProvider(AuthenticationProvider provider) {
      String name = provider.getProviderName();
      if (!authenticationProviderMap.containsKey(name)) {
         authenticationProviderMap.put(provider.getProviderName(), provider);
      } else {
         LOGGER.log(Level.SEVERE, "Authorisation provider is already exists : {0}", name);
      }
   }

   public static AuthenticationProvider getAuthenticationProvider(String name) {
      return authenticationProviderMap.get(name);
   }

   static {
      addAuthenticationProvider(new WAFIntraDCSystemAuthProvider());
      addAuthenticationProvider(new WAFInterDCSystemAuthProvider());
   }
}
