package com.zoho.waf.api.auth;

import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.util.HashUtil;
import java.security.Principal;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SFTempIntraDCSystemAuthProvider extends WAFIntraDCSystemAuthProvider {
   private static final Logger LOGGER = Logger.getLogger(SFTempIntraDCSystemAuthProvider.class.getName());
   private String systemAuthToken = null;
   private boolean isDevelopmentMode = false;

   public SFTempIntraDCSystemAuthProvider(String systemAuthToken, boolean isDevelopmentMode) {
      this.systemAuthToken = systemAuthToken;
      this.isDevelopmentMode = isDevelopmentMode;
   }

   @Override
   String getSystemAuthTokenFromInput(HttpRequestDefinition request) {
      return this.systemAuthToken != null ? this.systemAuthToken : super.getSystemAuthTokenFromInput(request);
   }

   @Override
   String getServicePublicKey(HttpRequestDefinition request, SystemAuthToken token) {
      return SFTempSystemAuthUtil.getServicePublicKey(request, token.getIssuer(), null);
   }

   public boolean authorize(AuthenticateAPI input, List<String> permissions, String appName) {
      if (input instanceof HttpRequestDefinition) {
         Principal principal = input.getUserPrincipal();
         if (principal != null && principal instanceof SystemPrincipal) {
            if (!this.isAllowed(permissions, appName, principal)) {
               return false;
            }

            if (this.isDevelopmentMode) {
               return true;
            }

            String clientIp = ((SystemPrincipal)principal).getSystemID();
            String remoteAddr = ((HttpRequestDefinition)input).getRemoteAddr();
            if (!clientIp.contains(".")) {
               remoteAddr = HashUtil.getHash(remoteAddr, HashUtil.HashType.SHA256);
            }

            if (remoteAddr.equals(clientIp)) {
               return true;
            }

            LOGGER.log(
               Level.SEVERE,
               "System auth token authorization failed - client ip verification failed, ClientIP in JWT {0} , RemoteAddress {1}",
               new Object[]{((SystemPrincipal)principal).getSystemID(), ((HttpRequestDefinition)input).getRemoteAddr()}
            );
         }
      }

      return false;
   }

   boolean isAllowed(List<String> permissions, String appName, Principal principal) {
      if (!permissions.contains("all") && !permissions.contains(((SystemPrincipal)principal).getRemoteServiceName())) {
         LOGGER.log(
            Level.SEVERE,
            "System auth token authorization failed - issuer verification failed, Issuer in JWT {0}",
            new Object[]{((SystemPrincipal)principal).getRemoteServiceName()}
         );
         return false;
      } else {
         Token token = ((WAFPrincipal)principal).getToken();
         String audience = ((SystemAuthToken)token).getPayload().getAudience();
         if (audience != null) {
            if (audience.equals(appName)) {
               return true;
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "System auth token authorization failed - recipient verification failed, service name in JWT {0} , current service name {1}",
                  new Object[]{audience, appName}
               );
               return false;
            }
         } else {
            return true;
         }
      }
   }
}
