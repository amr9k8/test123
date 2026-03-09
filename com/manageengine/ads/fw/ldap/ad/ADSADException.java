package com.manageengine.ads.fw.ldap.ad;

public class ADSADException extends Exception {
   private String eSeverity;
   private String eCode;
   private String eMessage;
   private Object eKey;

   public ADSADException(String errorSeverity, String errorCode, String errorMessage, Object key) {
      this.eSeverity = errorSeverity;
      this.eCode = errorCode;
      this.eMessage = errorMessage;
      this.eKey = key;
   }

   public String getExceptionCode() {
      return this.eCode;
   }

   public String getExceptionKey() {
      return this.eKey.toString();
   }

   public String getExceptionMsg() {
      return this.eMessage;
   }

   public String getExceptionSeverity() {
      return this.eSeverity;
   }
}
