package com.zoho.waf.api.protection;

import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;

public class HSTSAPIProtectionValidator extends APIProtectionValidator {
   private HSTSAPIProtectionRule config;
   private HttpRequestDefinition request;

   public HSTSAPIProtectionValidator(HSTSAPIProtectionRule config, HttpAPIDefinition apiDefinition) {
      super(config, apiDefinition);
      this.config = config;
      this.request = apiDefinition;
   }

   @Override
   public boolean checkProtection() {
      String schema = this.request.getScheme();
      if (schema.equalsIgnoreCase("https")) {
         return true;
      } else {
         if (schema.equalsIgnoreCase("http")) {
            if (!this.config.isHSTSRedirect()) {
               return false;
            }

            String queryString = this.request.getQueryString() != null ? "?" + this.request.getQueryString() : "";
            String portNumber = this.request.getServerPort() != 80 ? ":" + this.request.getServerPort() : "";
            String redirectUrl = "https://" + this.request.getServerName() + portNumber + this.apiDefinition.getPath() + queryString;
            HttpResponseDefinition response = this.request.getResponse();
            response.setHeader("Location", redirectUrl);
            response.setStatus(301);
         }

         return true;
      }
   }
}
