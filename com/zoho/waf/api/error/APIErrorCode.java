package com.zoho.waf.api.error;

import com.zoho.waf.util.error.ErrorCode;

public enum APIErrorCode implements ErrorCode {
   DUPLICATE_APP_API,
   PATH_PATTERN_NOT_VALID,
   PATH_PATTERN_DOES_NOT_EXIST,
   PATH_RESOURCE_SIZE_MISMATCH,
   PATH_ALREADY_EXIST,
   INVALID_PATH_PARAM,
   INVALID_PROTOCOL,
   PII_TYPE_INITIALIZATION_FAILED,
   INVALID_NAME_PATTERN,
   DUPLICATE_PARAM_RULE,
   DUPLICATE_COOKIE_RULE,
   DUPLICATE_REQUEST_HEADER_RULE,
   INVALID_HEADER_RULE,
   INVALID_PROTECTION_RULE,
   ERROR_RATE_LIMIT_LIVE_WINDOW_MISCONFIGURATION,
   ERROR_RATE_LIMIT_RULE_MISCONFIGURATION;

   private final int statusCode = 400;
   private final String message;
   private final String localizedMessage = this.name();

   private APIErrorCode() {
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
   private static APIErrorCode[] $values() {
      return new APIErrorCode[]{
         DUPLICATE_APP_API,
         PATH_PATTERN_NOT_VALID,
         PATH_PATTERN_DOES_NOT_EXIST,
         PATH_RESOURCE_SIZE_MISMATCH,
         PATH_ALREADY_EXIST,
         INVALID_PATH_PARAM,
         INVALID_PROTOCOL,
         PII_TYPE_INITIALIZATION_FAILED,
         INVALID_NAME_PATTERN,
         DUPLICATE_PARAM_RULE,
         DUPLICATE_COOKIE_RULE,
         DUPLICATE_REQUEST_HEADER_RULE,
         INVALID_HEADER_RULE,
         INVALID_PROTECTION_RULE,
         ERROR_RATE_LIMIT_LIVE_WINDOW_MISCONFIGURATION,
         ERROR_RATE_LIMIT_RULE_MISCONFIGURATION
      };
   }
}
