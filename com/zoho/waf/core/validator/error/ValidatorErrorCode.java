package com.zoho.waf.core.validator.error;

import com.zoho.waf.util.error.ErrorCode;

public enum ValidatorErrorCode implements ErrorCode {
   ERROR_INVALID_INPUT(400, "Invalid input \"{0}\""),
   ERROR_VALIDATION_ACTION,
   CAPTCHA_ACTION_FAILED,
   RULE_LEARNING_FAILED;

   static final String GENERAL_MESSAGE = "Bad Request";
   private int statusCode;
   private String message;
   private String localizedMessage;

   private ValidatorErrorCode() {
      this.statusCode = 400;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private ValidatorErrorCode(int statusCode) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private ValidatorErrorCode(int statusCode, String message) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
      this.message = message;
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
   private static ValidatorErrorCode[] $values() {
      return new ValidatorErrorCode[]{ERROR_INVALID_INPUT, ERROR_VALIDATION_ACTION, CAPTCHA_ACTION_FAILED, RULE_LEARNING_FAILED};
   }
}
