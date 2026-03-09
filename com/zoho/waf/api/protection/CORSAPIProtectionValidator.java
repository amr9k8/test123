package com.zoho.waf.api.protection;

import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import java.util.Map;
import java.util.Map.Entry;

public class CORSAPIProtectionValidator extends APIProtectionValidator {
   private static final String CORS_PRIMARY_HEADER_NAME = "Access-Control-Allow-Origin";
   private static final String PREFLIGHT_METHOD_HEADER_NAME = "access-control-request-method";
   private static final String OPTIONS_METHOD = "OPTIONS";
   private CORSAPIProtectionRule config;
   private HttpRequestDefinition request;

   public CORSAPIProtectionValidator(CORSAPIProtectionRule config, HttpAPIDefinition apiDefinition) {
      super(config, apiDefinition);
      this.config = config;
      this.request = apiDefinition;
   }

   @Override
   public boolean checkProtection() {
      String host = this.request.getServerName();
      String origin = this.request.getHeader("Origin");
      if (!host.equals(origin)) {
         String methodRequestHeader = this.request.getHeader("access-control-request-method");
         String method = this.request.getMethod();
         boolean isCorsPreflight = "OPTIONS".equals(method) && methodRequestHeader != null;
         HttpResponseDefinition response = this.request.getResponse();
         response.setHeader("Access-Control-Allow-Origin", origin);
         Map<String, String> headers = this.config.getResponseHeaders();
         if (headers != null) {
            for (Entry<String, String> entry : headers.entrySet()) {
               response.setHeader(entry.getKey(), entry.getValue());
            }
         }

         if (isCorsPreflight) {
            this.request.getResponse().setCommitted(true);
         }
      }

      return true;
   }
}
