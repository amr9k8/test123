package com.zoho.security.policy;

import com.adventnet.iam.security.ActionRule;
import com.adventnet.iam.security.Authenticator;
import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.zoho.waf.util.StringUtil;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class SecurityPolicyValidator {
   private static final Logger LOGGER = Logger.getLogger(SecurityPolicyValidator.class.getName());
   private static Authenticator authenticationImpl = null;
   static SecurityPolicyCache cacheImpl = new SecurityPolicyCache();

   public static void validatePolicy(HttpServletRequest request) {
      if (request instanceof SecurityRequestWrapper) {
         SecurityRequestWrapper secureRequest = (SecurityRequestWrapper)request;
         ActionRule rule = secureRequest.getURLActionRule();
         if (secureRequest.isIntegrationRequest()) {
            return;
         }

         if (rule != null) {
            validatePolicy(secureRequest, rule);
         }
      }
   }

   public static void validatePolicy(SecurityRequestWrapper request, ActionRule rule) {
      if (authenticationImpl == null) {
         authenticationImpl = SecurityFilterProperties.getInstance(request).getAuthenticationProvider();
      }

      String featureName = getFeatureName(rule);
      if (featureName != null) {
         List<SecurityPolicyRule> policyRules = cacheImpl.getPolicyRules(featureName);
         if (policyRules != null && !policyRules.isEmpty()) {
            String requestedOperation = getOperation(rule);
            if (requestedOperation != null) {
               for (SecurityPolicyRule policyRule : policyRules) {
                  String principal = policyRule.getPrincipal();
                  PRINCIPAL object = PRINCIPAL.valueOfString(principal);
                  if (object == null) {
                     LOGGER.log(Level.WARNING, "Principal {0} is not supported", principal);
                  } else if (policyRule.getOperation() == null || policyRule.getOperation().equals(requestedOperation)) {
                     boolean check = false;
                     switch (object) {
                        case USER:
                           String user = authenticationImpl.getCurrentUserId(request);
                           if (policyRule.getPrincipalValue().equals(user)) {
                              check = true;
                           }
                           break;
                        case PORTAL_USER:
                           String portalUser = authenticationImpl.getCurrentUserId(request);
                           if (policyRule.getPrincipalValue().equals(portalUser)) {
                              check = true;
                           }
                           break;
                        case ROLE:
                           if (authenticationImpl.isUserInRole(request, policyRule.getPrincipalValue())) {
                              check = true;
                           }
                           break;
                        case GROUP:
                           String group = policyRule.getPrincipalValue();
                           if (authenticationImpl.isUserInGroup(request, group)) {
                              check = true;
                           }
                     }

                     if (check) {
                        if (!policyRule.isAccessAllowed(request)) {
                           LOGGER.log(Level.SEVERE, "#-- Access Denied for the principal : {0} --#", principal);
                           throw new SecurityPolicyException("ACCESS_DENIED", policyRule, request.getRequestURI(), request.getRemoteAddr());
                        }

                        return;
                     }
                  }
               }

               LOGGER.log(Level.SEVERE, "Access Denied - None of the given policy rules are matched, PolicyRule Size :{0}", policyRules.size());
               throw new SecurityPolicyException("ACCESS_DENIED");
            }
         }
      }
   }

   private static String getFeatureName(ActionRule rule) {
      String featureName = rule.getModule();
      if (rule.getSubModule() != null) {
         featureName = featureName + "." + rule.getSubModule();
      }

      return featureName;
   }

   private static String getOperation(ActionRule rule) {
      String operation = rule.getOperation();
      if (operation == null) {
         String method = StringUtil.toLowerCase(rule.getMethod());
         switch (method) {
            case "get":
               return "read";
            case "post":
               return "create";
            case "put":
            case "patch":
               return "update";
            case "delete":
               return "delete";
         }
      }

      return operation;
   }
}
