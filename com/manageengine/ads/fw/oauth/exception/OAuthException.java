package com.manageengine.ads.fw.oauth.exception;

public class OAuthException extends Exception {
   private String message;

   public OAuthException(String msg) {
      this.message = msg;
   }

   @Override
   public String getMessage() {
      return this.message;
   }

   @Override
   public String toString() {
      return this.message;
   }
}
