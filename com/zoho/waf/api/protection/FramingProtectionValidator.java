package com.zoho.waf.api.protection;

import com.zoho.waf.api.HttpSetCookie;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FramingProtectionValidator extends APIProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(FramingProtectionValidator.class.getName());
   private static final String CSP_HEADER_NAME = "Content-Security-Policy";
   private static final String CSP_HEADER_VALUE_FRAME_ANCESTOR = "frame-ancestors";
   private static final String SET_COOKIE = "Set-Cookie";
   private FramingProtectionRule config;

   public FramingProtectionValidator(FramingProtectionRule config, HttpAPIDefinition apiDefinition) {
      super(config, apiDefinition);
      this.config = config;
   }

   @Override
   public boolean checkProtection() throws APIValidationException, APIParseException, RuleException {
      boolean isCookie = false;
      String originPramName = this.config.getOriginParamName();
      String frameOrigin = this.apiDefinition.getParameter(originPramName);
      if (frameOrigin == null) {
         frameOrigin = this.apiDefinition.getCookie(this.config.getOriginCookieName());
         if (frameOrigin == null) {
            LOGGER.log(
               Level.SEVERE,
               "Rule for origin parameter not found. Http API : {0}, Method : {1}, Remote IP : {2}, Parameter : {3}",
               new Object[]{this.apiDefinition.getPath(), this.apiDefinition.getMethod(), this.apiDefinition.getRemoteAddr(), originPramName}
            );
            throw new APIValidationException(APIValidationErrorCode.INVALID_ORIGIN_PARAM);
         }
      }

      String originValue = null;
      if (frameOrigin != null) {
         String[] frameOriginURLs = frameOrigin.split("\\|");
         originValue = this.getDomainListAsString(frameOriginURLs);
      }

      String value = this.config.getDefaultValue();
      if (originValue != null) {
         if (this.config.isSameOrigin()) {
            value = value + "'self' ";
         }

         value = value + originValue;
      }

      HttpResponseDefinition response = this.apiDefinition.getResponse();
      response.addHeader("Content-Security-Policy", "frame-ancestors " + value);
      if (originValue == null) {
         originValue = "";
         isCookie = false;
      }

      if (!isCookie) {
         HttpSetCookie cookie = new HttpSetCookie(this.config.getOriginCookieName(), originValue);
         response.addHeader("Set-Cookie", cookie.generateCookie());
      }

      return true;
   }

   private String getDomainListAsString(String[] trustedDomains) {
      StringBuilder domainBuilder = new StringBuilder();

      for (String domain : trustedDomains) {
         domainBuilder.append(domain).append(" ");
      }

      return domainBuilder.toString();
   }
}
