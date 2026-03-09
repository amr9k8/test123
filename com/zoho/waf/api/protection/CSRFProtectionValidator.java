package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.http.CSRFTokenUtil;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.rule.RuleException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CSRFProtectionValidator extends APIProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(CSRFProtectionValidator.class.getName());
   private static final String SET_COOKIE = "Set-Cookie";
   private static final Map<String, String> CSRF_TOKEN_CACHE = new HashMap<>();
   private CSRFProtectionRule csrfProtectionConfig;

   public CSRFProtectionValidator(CSRFProtectionRule config, HttpAPIDefinition apiDefinition) {
      super(config, apiDefinition);
      this.csrfProtectionConfig = config;
   }

   @Override
   public boolean checkProtection() throws APIValidationException, APIParseException, RuleException {
      String clientIdName = null;

      try {
         clientIdName = WAFAgentProxy.getInstance().getClientIdName();
      } catch (WAFAgentException var5) {
         LOGGER.log(Level.SEVERE, "Exception while WAFAgentProxyInstance", (Throwable)var5);
         throw new APIValidationException(APIValidationErrorCode.AGENT_NOT_INITIALIZED);
      }

      String clientID = this.apiDefinition.getCookie(clientIdName);
      if (clientID == null) {
         LOGGER.log(
            Level.SEVERE,
            "CSRF Client Token not found. Http API : {0}, Method : {1}, Remote IP : {2}, Client ID Name: {3}",
            new Object[]{this.apiDefinition.getPath(), this.apiDefinition.getMethod(), this.apiDefinition.getRemoteAddr(), clientIdName}
         );
         throw new APIValidationException(APIValidationErrorCode.CSRF_TOKEN_NOT_FOUND);
      } else {
         String csrfComponentName = this.csrfProtectionConfig.getVerificationIDName();
         String value = this.apiDefinition.getQueryParameter(csrfComponentName);
         if (value != null) {
            LOGGER.log(
               Level.SEVERE,
               "CSRF Verification Token is not allowed to sent in query string. Http API : {0}, Method : {1}, Remote IP : {2}, Verification ID Name: {3}",
               new Object[]{this.apiDefinition.getPath(), this.apiDefinition.getMethod(), this.apiDefinition.getRemoteAddr(), csrfComponentName}
            );
            throw new APIValidationException(APIValidationErrorCode.INVALID_CSRF_TOKEN);
         } else {
            value = this.apiDefinition.getBodyParameter(csrfComponentName);
            if (value == null) {
               value = this.apiDefinition.getHeader(csrfComponentName);
               if (value == null) {
                  LOGGER.log(
                     Level.SEVERE,
                     "CSRF Verification Token not found. Http API : {0}, Method : {1}, Remote IP : {2}, Verification ID Name: {3}",
                     new Object[]{this.apiDefinition.getPath(), this.apiDefinition.getMethod(), this.apiDefinition.getRemoteAddr(), csrfComponentName}
                  );
                  throw new APIValidationException(APIValidationErrorCode.CSRF_TOKEN_NOT_FOUND);
               }
            }

            if (clientID.equals(value)) {
               return this.csrfProtectionConfig.isUserSession() ? CSRFTokenUtil.isUserSessionCSRFToken(this.apiDefinition, clientID) : true;
            } else {
               return false;
            }
         }
      }
   }
}
