package com.adventnet.tools.prevalent;

public class ErrorDetails {
   private int errorCode = 0;
   private String errorCodeString = null;
   private String message = null;
   private String detailedMessage = null;

   public ErrorDetails() {
   }

   public ErrorDetails(int errorCode, String errorCodeString, String message, String detailedMessage) {
      this.errorCode = errorCode;
      this.errorCodeString = errorCodeString;
      this.message = message;
      this.detailedMessage = detailedMessage;
   }

   public void setErrorCode(int errorCode) {
      this.errorCode = errorCode;
   }

   public void setErrorCode(String errorCodeString) {
      this.errorCodeString = errorCodeString;
   }

   public void setErrorMessage(String message) {
      this.message = message;
   }

   public void setDetailedMessage(String detailedMessage) {
      this.detailedMessage = detailedMessage;
   }

   public int getErrorCode() {
      return this.errorCode;
   }

   public String getErrorCodeString() {
      return this.errorCodeString;
   }

   public String getErrorMessage() {
      return this.message;
   }

   public String getDetailedMessage() {
      return this.detailedMessage;
   }
}
