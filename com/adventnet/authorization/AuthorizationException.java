package com.adventnet.authorization;

public class AuthorizationException extends SecurityException {
   public AuthorizationException(String msg) {
      super(msg);
   }

   public AuthorizationException(String msg, Exception ex) {
      super(msg);
      this.initCause(new Throwable(msg, ex));
   }
}
