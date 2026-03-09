package com.zoho.waf.api.auth;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuthorizationProviderRegistry {
   private static final Logger LOGGER = Logger.getLogger(AuthorizationProviderRegistry.class.getName());
   private static Map<String, AuthorizationProvider> authorizationProviderMap = new HashMap<>();

   public static void addAuthorizationProvider(AuthorizationProvider provider) {
      String name = provider.getProviderName();
      if (!authorizationProviderMap.containsKey(name)) {
         authorizationProviderMap.put(name, provider);
      } else {
         LOGGER.log(Level.SEVERE, "Authorisation provider is already exists : {0}", name);
      }
   }

   public static AuthorizationProvider getAuthorizationProvider(String name) {
      return authorizationProviderMap.get(name);
   }

   static {
      addAuthorizationProvider(new WAFIntraDCSystemAuthProvider());
      addAuthorizationProvider(new WAFInterDCSystemAuthProvider());
   }
}
