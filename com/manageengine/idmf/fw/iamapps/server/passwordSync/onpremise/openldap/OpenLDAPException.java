package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.openldap;

public class OpenLDAPException extends Exception {
   private String message;

   public OpenLDAPException(String msg) {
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
