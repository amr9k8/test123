package com.manageengine.ads.fw.common.search.exception;

public enum ErrorCode {
   A101(" JSON Exception");

   private final String message;

   public String getMessage() {
      return this.message;
   }

   private ErrorCode(String message) {
      this.message = message;
   }
}
