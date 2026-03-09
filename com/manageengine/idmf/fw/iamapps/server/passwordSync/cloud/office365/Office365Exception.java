package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.office365;

public class Office365Exception extends Exception {
   private String message;

   public Office365Exception(String msg) {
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
