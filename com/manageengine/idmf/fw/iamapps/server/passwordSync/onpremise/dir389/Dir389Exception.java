package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.dir389;

public class Dir389Exception extends Exception {
   private String message;

   public Dir389Exception(String msg) {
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
