package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.zendesk;

public class ZendeskException extends Exception {
   private String message;

   public ZendeskException(String msg) {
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
