package com.zoho.waf.internal.auth;

import com.zoho.waf.api.auth.AuthenticateAPI;
import com.zoho.waf.api.auth.AuthenticationProvider;
import com.zoho.waf.api.auth.AuthorizationProvider;
import com.zoho.waf.api.auth.PRINCIPAL_TYPE;
import com.zoho.waf.api.auth.UserPrincipal;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.protection.AuthenticationRule;
import com.zoho.waf.api.protection.AuthorizationRule;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.plugin.servlet.WAFRequestWrapper;
import java.security.Principal;
import java.util.List;
import java.util.logging.Logger;

public class IAMAuthenticationProvider implements AuthorizationProvider, AuthenticationProvider {
   private static final Logger LOGGER = Logger.getLogger(IAMAuthenticationProvider.class.getName());
   private static final String ZOHO_IAM = "zoho_iam";

   @Override
   public boolean authenticate(AuthenticationRule authenticationRule, AuthenticateAPI input) {
      if (input instanceof HttpRequestDefinition) {
         IAMTempAuthProvider authProvider = new IAMTempAuthProvider((WAFRequestWrapper)input);
         return authProvider.authenticate(authenticationRule);
      } else {
         return false;
      }
   }

   @Override
   public String getProviderName() {
      return "zoho_iam";
   }

   @Override
   public boolean authorize(AuthorizationRule rule, AuthenticateAPI input, WAFAppHttpAPI httpAPI) {
      if (input instanceof HttpRequestDefinition) {
         Principal principal = input.getUserPrincipal();
         if (PRINCIPAL_TYPE.USER.name().equals(rule.getPrincipal()) && principal instanceof UserPrincipal) {
            UserPrincipal userPrincipal = (UserPrincipal)principal;
            List roles = userPrincipal.getRoles();
            if (roles != null) {
               for (String permission : rule.getPermissions()) {
                  if (roles.contains(permission)) {
                     return true;
                  }
               }
            }
         }
      }

      return false;
   }
}
