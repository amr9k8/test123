package com.zoho.waf.lib.urlconnection.error;

import com.zoho.waf.util.error.ErrorCode;

public enum URLConnectionErrorCode implements ErrorCode {
   URL_PARSING_FAILED,
   UNSUPPORTED_URL_PROTOCOL,
   UNKNOWN_HOST,
   INVALID_DOMAIN_NAME,
   INTERNAL_HOST_ACCESS_DENIED,
   POLICY_INITIALIZATION_FAILED,
   URL_VALIDATION_FAILED,
   URL_CONNECTION_FAILED,
   RESPONSE_BODY_LENGTH_LIMIT_EXCEEDED,
   URL_REDIRECT_LIMIT_EXCEEEDED,
   URL_RESOURCE_ACCESS_FAILED;

   static final String GENERAL_MESSAGE = "Bad Connection";
   private final int statusCode = 400;
   private final String message;
   private final String localizedMessage = this.name();

   private URLConnectionErrorCode() {
      this.message = "Bad Connection";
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
   private static URLConnectionErrorCode[] $values() {
      return new URLConnectionErrorCode[]{
         URL_PARSING_FAILED,
         UNSUPPORTED_URL_PROTOCOL,
         UNKNOWN_HOST,
         INVALID_DOMAIN_NAME,
         INTERNAL_HOST_ACCESS_DENIED,
         POLICY_INITIALIZATION_FAILED,
         URL_VALIDATION_FAILED,
         URL_CONNECTION_FAILED,
         RESPONSE_BODY_LENGTH_LIMIT_EXCEEDED,
         URL_REDIRECT_LIMIT_EXCEEEDED,
         URL_RESOURCE_ACCESS_FAILED
      };
   }
}
