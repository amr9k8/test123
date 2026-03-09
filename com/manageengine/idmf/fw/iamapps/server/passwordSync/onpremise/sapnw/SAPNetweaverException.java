package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.sapnw;

public class SAPNetweaverException extends Exception {
   private String message;

   public SAPNetweaverException(String msg) {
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
