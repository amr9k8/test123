package com.zoho.waf.api.auth;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFSystemAuthUtil;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.api.protection.AuthorizationRule;
import java.security.Principal;

public class WAFInterDCSystemAuthProvider extends WAFIntraDCSystemAuthProvider {
   String getServicePublicKey(SystemAuthToken token) {
      String dcName = token.getPayload().getDcName();
      return WAFSystemAuthUtil.getServicePublicKey(token.getIssuer(), dcName);
   }

   @Override
   boolean isAllowed(AuthorizationRule authorizationRule, Principal principal) {
      String appName = null;

      try {
         appName = WAFAgentProxy.getInstance().getWAFApp().getName();
      } catch (WAFAgentException var7) {
         return false;
      }

      String issuer = ((SystemPrincipal)principal).getRemoteServiceName();
      Token token = ((WAFPrincipal)principal).getToken();
      String audience = ((SystemAuthToken)token).getPayload().getAudience();
      return issuer.equals(appName) && audience.equals(appName);
   }
}
