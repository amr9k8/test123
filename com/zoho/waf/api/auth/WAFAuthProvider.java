package com.zoho.waf.api.auth;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.protection.AuthorizationRule;
import com.zoho.waf.util.WAFCommonUtil;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class WAFAuthProvider implements AuthorizationProvider {
   private static final Logger LOGGER = Logger.getLogger(WAFAuthProvider.class.getName());

   protected abstract List<String> getAppRoles(long var1, AuthenticateAPI var3);

   @Override
   public boolean authorize(AuthorizationRule rule, AuthenticateAPI input, WAFAppHttpAPI httpAPI) {
      Principal principal = input.getUserPrincipal();
      if (principal instanceof UserPrincipal) {
         UserPrincipal userPrincipal = (UserPrincipal)principal;
         List<String> roles = rule.getPermissions();
         WAFAgentProxy agentProxy = null;

         try {
            agentProxy = WAFAgentProxy.getInstance();
         } catch (WAFAgentException var15) {
            LOGGER.log(Level.SEVERE, "Exception while getting WAFAgentProxy", (Throwable)var15);
            return false;
         }

         if (roles != null) {
            List<String> appRoles = userPrincipal.getRoles();
            if (this.checkRoles(roles, appRoles)) {
               return true;
            }

            long appId = agentProxy.getWAFApp().getAppAutoId();
            appRoles = this.getAppRoles(WAFCommonUtil.toLong(userPrincipal.getUserID()), input);
            if (this.checkRoles(roles, appRoles)) {
               return true;
            }
         } else if (httpAPI.getFeature() != null) {
            List<String> appRolesx = this.getAppRoles(WAFCommonUtil.toLong(userPrincipal.getUserID()), input);
            if (appRolesx != null) {
               Map<String, WAFRoleFeatureOperation> roleFeatureAndOperation = agentProxy.getWAFApp().getRoleFeatureOperation();

               for (String role : appRolesx) {
                  if (roleFeatureAndOperation.containsKey(role)) {
                     WAFRoleFeatureOperation featureAndOperation = roleFeatureAndOperation.get(role);
                     String feature = httpAPI.getFeature();
                     String operation = httpAPI.getOperation();
                     if (featureAndOperation.containsFeatureOperation(feature, operation)) {
                        return true;
                     }
                  }
               }
            }
         }
      }

      return false;
   }

   private boolean checkRoles(List<String> roles, List<String> userRoles) {
      for (String userRole : userRoles) {
         if (roles.contains(userRole)) {
            return true;
         }
      }

      return false;
   }
}
