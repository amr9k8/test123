package com.manageengine.ads.fw.common.search.exception;

public class CustomAntlrException extends RuntimeException {
   private final ErrorCode errorCode;

   public CustomAntlrException(ErrorCode errorCode) {
      this.errorCode = errorCode;
   }

   public CustomAntlrException(ErrorCode errorCode, Throwable e) {
      super(e);
      this.errorCode = errorCode;
   }

   public ErrorCode getErrorCode() {
      return this.errorCode;
   }
}
