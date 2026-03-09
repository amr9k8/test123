package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.google;

public class GoogleException extends Exception {
   private String message;

   public GoogleException(String msg) {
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
