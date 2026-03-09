package com.zoho.waf.util.error;

public enum GeneralErrorCode implements ErrorCode {
   GENERAL_ERROR,
   UNKNOWN_ERROR,
   IOEXCEPTION,
   FILE_NOTFOUND_EXCEPTION,
   NULL_INPUT,
   INVALID_INPUT,
   ERROR_INTERNAL_CONFIG_FILE_NOT_LOADED,
   UNSUPPORTED_OPERATION,
   INVALID_ENCRYPTION_ALGORITHM;

   private int statusCode;
   private String message;

   private GeneralErrorCode() {
      this.statusCode = 400;
      this.message = this.name();
   }

   private GeneralErrorCode(int statusCode) {
      this.statusCode = statusCode;
      this.message = this.name();
   }

   private GeneralErrorCode(String message, int statusCode) {
      this.statusCode = statusCode;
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
      return this.message;
   }

   // $VF: synthetic method
   private static GeneralErrorCode[] $values() {
      return new GeneralErrorCode[]{
         GENERAL_ERROR,
         UNKNOWN_ERROR,
         IOEXCEPTION,
         FILE_NOTFOUND_EXCEPTION,
         NULL_INPUT,
         INVALID_INPUT,
         ERROR_INTERNAL_CONFIG_FILE_NOT_LOADED,
         UNSUPPORTED_OPERATION,
         INVALID_ENCRYPTION_ALGORITHM
      };
   }
}
