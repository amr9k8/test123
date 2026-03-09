package com.zoho.waf.agent.resource.protection.sqli;

public class SQLError {
   private final String errorCode;
   private final String errorMessage;

   public SQLError(String errorCode, String errorMessage) {
      this.errorCode = errorCode;
      this.errorMessage = errorMessage;
   }

   public String getErrorCode() {
      return this.errorCode;
   }

   public String getErrorMessage() {
      return this.errorMessage;
   }
}
