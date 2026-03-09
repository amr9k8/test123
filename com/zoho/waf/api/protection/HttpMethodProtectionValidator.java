package com.zoho.waf.api.protection;

import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.util.HttpMethod;
import com.zoho.waf.util.StringUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpMethodProtectionValidator extends APIProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(HttpMethodProtectionValidator.class.getName());
   private HttpMethodProtectionRule methodRule;
   private HttpAPIDefinition request;
   private static String overrideHeader = "X-HTTP-Method-Override".toLowerCase();

   public HttpMethodProtectionValidator(HttpMethodProtectionRule rule, HttpAPIDefinition requestDefinition) {
      super(rule, requestDefinition);
      this.methodRule = rule;
      this.request = requestDefinition;
   }

   @Override
   public boolean checkProtection() throws APIValidationException {
      String method = StringUtil.toUpperCase(this.request.getMethod());
      if (this.methodRule.isAllowHttpMethodOverride() && this.request.getParsedHeaderMap().get(overrideHeader) != null) {
         if (this.request.getParsedHeaderMap().get(overrideHeader).length > 1) {
            LOGGER.log(
               Level.SEVERE,
               "The X-HTTP-Method-Override header has extra value of path:{0} , method:{1}",
               new Object[]{this.request.getPath(), this.request.getMethod()}
            );
            throw new APIValidationException(APIValidationErrorCode.HTTP_API_EXTRA_REQUEST_HEADER);
         }

         String overriddenMethod = this.request.getParsedHeaderMap().get(overrideHeader)[0];
         if (!HttpMethod.POST.name().equals(method) || !this.methodRule.getHttpOverrideMethods().contains(overriddenMethod)) {
            LOGGER.log(Level.SEVERE, "The request method{0} cant be overridden with {1} ", new Object[]{method, overriddenMethod});
            return false;
         }

         method = overriddenMethod;
         this.request.setMethod(overriddenMethod);
         this.request.addValidatedHeader(overrideHeader, overriddenMethod);
      }

      if (this.methodRule.getDefaultAllowedMethods().contains(method)) {
         return true;
      } else if (HttpMethod.TRACE.name().equals(method)) {
         if (this.methodRule.isAllowTrace()) {
            return true;
         } else {
            LOGGER.log(Level.SEVERE, "Trace method is not allowed");
            throw new APIValidationException(APIValidationErrorCode.TRACE_METHOD_NOT_ALLOWED);
         }
      } else {
         return this.methodRule.getCustomMethods().contains(method);
      }
   }
}
