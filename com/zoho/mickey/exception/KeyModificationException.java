package com.zoho.mickey.exception;

public class KeyModificationException extends Exception {
   public KeyModificationException(String str, Throwable cause) {
      super(str, cause);
   }

   public KeyModificationException(String str) {
      super(str);
   }

   public KeyModificationException(Throwable cause) {
      super(cause);
   }
}
