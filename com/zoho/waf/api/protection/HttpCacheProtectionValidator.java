package com.zoho.waf.api.protection;

import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.util.date.DateFormat;

public class HttpCacheProtectionValidator extends APIProtectionValidator {
   private HttpCacheProtectionRule config;
   private HttpRequestDefinition request;

   public HttpCacheProtectionValidator(HttpCacheProtectionRule config, HttpAPIDefinition apiDefinition) {
      super(config, apiDefinition);
      this.config = config;
      this.request = apiDefinition;
   }

   @Override
   public boolean checkProtection() {
      HttpResponseDefinition response = this.request.getResponse();
      if (this.config.enablePragmaHeader()) {
         response.setHeader("Pragma", "no-cache");
      }

      String cacheControlValue = this.config.getCacheControlValue();
      long expiresValue = this.config.getExpiresValue();
      String expireValuesAsDate = DateFormat.IMF_FIX_DATE.format(System.currentTimeMillis() + expiresValue);
      response.setHeader("Expires", expireValuesAsDate);
      response.setHeader("Cache-Control", cacheControlValue);
      return true;
   }
}
