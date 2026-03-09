package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.oracle.db;

public class OracleDBException extends Exception {
   private String message;

   public OracleDBException(String msg) {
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
