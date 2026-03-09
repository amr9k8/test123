package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.hp;

public class HPUXException extends Exception {
   private String message;

   public HPUXException(String msg) {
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
