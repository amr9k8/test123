package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.adlds;

public class ADLDSException extends Exception {
   private String message;

   public ADLDSException(String msg) {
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
