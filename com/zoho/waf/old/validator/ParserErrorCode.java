package com.zoho.waf.old.validator;

import com.zoho.waf.util.error.ErrorCode;

public enum ParserErrorCode implements ErrorCode {
   ERROR_INPUT_JSON_PARSE_EXCEPTION,
   ERROR_INPUT_CSV_PARSE_EXCEPTION;

   static final String GENERAL_MESSAGE = "Bad Request";
   private int statusCode;
   private String message;
   private String localizedMessage;

   private ParserErrorCode() {
      this.statusCode = 400;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private ParserErrorCode(int statusCode) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private ParserErrorCode(int statusCode, String message) {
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
   private static ParserErrorCode[] $values() {
      return new ParserErrorCode[]{ERROR_INPUT_JSON_PARSE_EXCEPTION, ERROR_INPUT_CSV_PARSE_EXCEPTION};
   }
}
