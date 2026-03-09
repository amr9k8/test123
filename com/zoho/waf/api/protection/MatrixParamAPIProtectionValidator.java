package com.zoho.waf.api.protection;

import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;

public class MatrixParamAPIProtectionValidator extends APIProtectionValidator {
   private MatrixParamAPIProtectionRule config;
   private HttpRequestDefinition request;

   public MatrixParamAPIProtectionValidator(MatrixParamAPIProtectionRule config, HttpAPIDefinition apiDefinition) {
      super(config, apiDefinition);
      this.config = config;
      this.request = apiDefinition;
   }

   @Override
   public boolean checkProtection() {
      if (this.config != null) {
         String path = this.request.getURI();
         if (path.contains(";")) {
            return false;
         }

         if (this.config.isBlockEncodedURI() && (path.contains("%3b") || path.contains("%3B"))) {
            return false;
         }
      }

      return true;
   }
}
