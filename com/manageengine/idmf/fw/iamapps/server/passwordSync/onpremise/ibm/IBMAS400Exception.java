package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.ibm;

public class IBMAS400Exception extends Exception {
   private String message;

   public IBMAS400Exception(String msg) {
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
