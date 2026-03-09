package com.adventnet.authentication.lm;

public class ADException extends Exception {
   int errorCode = -1;

   public ADException() {
   }

   public ADException(String msg) {
      super(msg);
   }

   public ADException(String msg, Throwable cause) {
      super(msg, cause);
   }

   public void setErrorCode(int error) {
      this.errorCode = error;
   }

   public int getErrorCode() {
      return this.errorCode;
   }
}
