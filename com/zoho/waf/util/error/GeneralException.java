package com.zoho.waf.util.error;

import java.text.MessageFormat;

public class GeneralException extends Exception {
   private ErrorCode errorCode;
   private Throwable cause;
   private Object[] objects;
   private String errorMessage;
   private GeneralException rootCauseException;

   public GeneralException(ErrorCode code) {
      this.errorCode = code;
   }

   public GeneralException(ErrorCode code, Throwable cause) {
      this.errorCode = code;
      this.cause = cause;
   }

   public GeneralException(ErrorCode code, Object[] objects) {
      this.errorCode = code;
      this.objects = objects;
   }

   public GeneralException(ErrorCode code, String message) {
      this.errorCode = code;
      this.errorMessage = message;
   }

   public GeneralException(ErrorCode code, String message, Throwable cause) {
      this.errorCode = code;
      this.errorMessage = message;
      this.cause = cause;
   }

   @Override
   public String getLocalizedMessage() {
      if (this.objects != null) {
         return MessageFormat.format(this.errorCode.getLocalizedMessage(), this.objects);
      } else {
         return this.errorMessage != null ? this.errorMessage : this.errorCode.getLocalizedMessage();
      }
   }

   @Override
   public String getMessage() {
      if (this.errorMessage != null) {
         return this.errorMessage;
      } else {
         return this.objects != null ? MessageFormat.format(this.errorCode.getMessage(), this.objects) : this.errorCode.getMessage();
      }
   }

   @Override
   public Throwable getCause() {
      return this.cause == null ? super.getCause() : this.cause;
   }

   public ErrorCode getErrorCode() {
      return this.errorCode;
   }

   public GeneralException getRootCause() {
      if (this.rootCauseException != null) {
         return this.rootCauseException;
      } else {
         GeneralException generalException = this;

         while (generalException != null && generalException.getCause() != null && generalException.getCause() instanceof GeneralException) {
            generalException = (GeneralException)generalException.getCause();
         }

         this.rootCauseException = generalException;
         return this.rootCauseException;
      }
   }
}
