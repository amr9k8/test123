package com.zoho.waf.core.parser.error;

import com.zoho.waf.util.error.ErrorCode;

public enum ParseErrorCode implements ErrorCode {
   ERROR_INVALID_INPUT,
   REQUEST_PARSING_FAILED,
   REQUEST_HEADER_PARSING_FAILED,
   REQUEST_PARAMETER_PARSING_FAILED,
   REQUEST_COOKIE_PARSING_FAILED,
   REQUEST_BODY_PARSING_FAILED,
   FILE_PARSING_FAILED,
   HTTP_API_BODY_PARSING_FAILED,
   DOMAIN_PARSING_FAILED,
   REMOTE_IP_PARSING_FAILED,
   ERROR_UNSUPPORTED_DATATYPE,
   ERROR_INPUT_PARSING_FAILED,
   ERROR_PARSER_NOT_INTIALIZED,
   PARSER_INITIALIZATION_FAILED;

   private int statusCode = 400;
   private String message;
   private String localizedMessage = this.name();
   static final String GENERAL_MESSAGE = "Bad Request";

   private ParseErrorCode() {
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
   private static ParseErrorCode[] $values() {
      return new ParseErrorCode[]{
         ERROR_INVALID_INPUT,
         REQUEST_PARSING_FAILED,
         REQUEST_HEADER_PARSING_FAILED,
         REQUEST_PARAMETER_PARSING_FAILED,
         REQUEST_COOKIE_PARSING_FAILED,
         REQUEST_BODY_PARSING_FAILED,
         FILE_PARSING_FAILED,
         HTTP_API_BODY_PARSING_FAILED,
         DOMAIN_PARSING_FAILED,
         REMOTE_IP_PARSING_FAILED,
         ERROR_UNSUPPORTED_DATATYPE,
         ERROR_INPUT_PARSING_FAILED,
         ERROR_PARSER_NOT_INTIALIZED,
         PARSER_INITIALIZATION_FAILED
      };
   }
}
