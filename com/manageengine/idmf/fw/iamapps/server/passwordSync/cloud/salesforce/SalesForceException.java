package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.salesforce;

public class SalesForceException extends Exception {
   private String message;

   public SalesForceException(String msg) {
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
