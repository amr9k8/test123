package com.zoho.waf.core.http.error;

import com.zoho.waf.util.error.ErrorCode;

public enum HttpValidatorErrorCode implements ErrorCode {
   ERROR_HTTP_VALIDATION(400, "{0}");

   static final String GENERAL_MESSAGE = "Bad Request";
   private int statusCode;
   private String message;
   private String localizedMessage;

   private HttpValidatorErrorCode() {
      this.statusCode = 400;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private HttpValidatorErrorCode(int statusCode) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private HttpValidatorErrorCode(int statusCode, String message) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
      this.message = message;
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
   private static HttpValidatorErrorCode[] $values() {
      return new HttpValidatorErrorCode[]{ERROR_HTTP_VALIDATION};
   }
}
