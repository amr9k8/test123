package com.zoho.waf.old.util.error;

import com.zoho.waf.util.error.ErrorCode;

public enum SystemErrorCode implements ErrorCode {
   ERROR_TEMP_DIRECTORY_CREATION;

   private int statusCode;
   private String message;

   private SystemErrorCode() {
      this.message = this.name();
   }

   private SystemErrorCode(String message) {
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
   private static SystemErrorCode[] $values() {
      return new SystemErrorCode[]{ERROR_TEMP_DIRECTORY_CREATION};
   }
}
