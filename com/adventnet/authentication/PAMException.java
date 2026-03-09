package com.adventnet.authentication;

import javax.security.auth.login.LoginException;

public class PAMException extends LoginException {
   String msg = "";
   Exception exception = null;

   public PAMException(String message) {
      super(message);
      this.msg = message;
   }

   public PAMException(String message, Exception e) {
      this.initCause(new Throwable(message, e));
      this.msg = message;
      this.exception = e;
   }
}
