package com.zoho.waf.lib.error;

import com.zoho.waf.util.error.ErrorCode;

public enum ResourceAccessErrorCode implements ErrorCode {
   RESOURCE_ACCESS_DISCOVERY_FAILED,
   RESOURCE_ACCESS_VALIDATION_FAILED,
   RESOURCE_PARSING_FAILED;

   private final int statusCode = 400;
   private final String message;
   private final String localizedMessage = this.name();

   private ResourceAccessErrorCode() {
      this.message = this.name();
   }

   @Override
   public int getStatusCode() {
      return this.statusCode;
   }

   @Override
   public String getMessage() {
      return this.message;
   }

   @Override
   public String getLocalizedMessage() {
      return this.localizedMessage;
   }

   // $VF: synthetic method
   private static ResourceAccessErrorCode[] $values() {
      return new ResourceAccessErrorCode[]{RESOURCE_ACCESS_DISCOVERY_FAILED, RESOURCE_ACCESS_VALIDATION_FAILED, RESOURCE_PARSING_FAILED};
   }
}
