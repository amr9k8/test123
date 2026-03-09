package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.oracle.ebs;

public class OracleEBSException {
   private String message;

   public OracleEBSException(String msg) {
      this.message = msg;
   }

   public String getMessage() {
      return this.message;
   }

   @Override
   public String toString() {
      return this.message;
   }
}
