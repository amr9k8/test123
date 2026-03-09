package com.zoho.mickey.exception;

public class PasswordException extends Exception {
   public PasswordException(String message) {
      super(message);
   }

   public PasswordException(String message, Throwable throwable) {
      super(message, throwable);
   }

   public PasswordException(Throwable throwable) {
      super(throwable);
   }
}
