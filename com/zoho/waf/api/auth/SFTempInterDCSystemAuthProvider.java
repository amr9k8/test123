package com.zoho.waf.api.auth;

import com.zoho.waf.core.type.def.HttpRequestDefinition;
import java.security.Principal;
import java.util.List;

public class SFTempInterDCSystemAuthProvider extends SFTempIntraDCSystemAuthProvider {
   public SFTempInterDCSystemAuthProvider(String systemAuthToken, boolean isDevelopmentMode) {
      super(systemAuthToken, isDevelopmentMode);
   }

   @Override
   String getServicePublicKey(HttpRequestDefinition request, SystemAuthToken token) {
      return SFTempSystemAuthUtil.getServicePublicKey(request, token.getIssuer(), token.getPayload().getDcName());
   }

   @Override
   boolean isAllowed(List<String> permissions, String appName, Principal principal) {
      String issuer = ((SystemPrincipal)principal).getRemoteServiceName();
      Token token = ((WAFPrincipal)principal).getToken();
      String audience = ((SystemAuthToken)token).getPayload().getAudience();
      if (issuer.equals(appName)) {
         return audience != null ? audience.equals(appName) : true;
      } else {
         return false;
      }
   }
}
