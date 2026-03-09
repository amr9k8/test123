package com.zoho.waf.core.rule.action.error;

import com.zoho.waf.util.error.ErrorCode;

public enum ActionErrorCode implements ErrorCode {
   EVENT_PROCESSING_FAILED,
   INVALID_ACTIVATION_DELAY;

   private int statusCode = 400;
   private String message;
   private String localizedMessage = this.name();
   static final String GENERAL_MESSAGE = "Bad Request";

   private ActionErrorCode() {
      this.message = "Bad Request";
   }

   @Override
   public int getStatusCode() {
      return this.statusCode;
   }

   @Override
   public String getMessage() {
      return this.message;
   }

   @Override
   public String getLocalizedMessage() {
      return this.localizedMessage;
   }

   // $VF: synthetic method
   private static ActionErrorCode[] $values() {
      return new ActionErrorCode[]{EVENT_PROCESSING_FAILED, INVALID_ACTIVATION_DELAY};
   }
}
