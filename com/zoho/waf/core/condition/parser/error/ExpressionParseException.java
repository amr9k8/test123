package com.zoho.waf.core.condition.parser.error;

import com.zoho.waf.util.error.GeneralException;

public class ExpressionParseException extends GeneralException {
   public ExpressionParseException(com.zoho.waf.util.error.ErrorCode code) {
      super(code);
   }

   public ExpressionParseException(com.zoho.waf.util.error.ErrorCode code, Throwable throwable) {
      super(code, throwable);
   }

   public static enum ErrorCode implements com.zoho.waf.util.error.ErrorCode {
      INVALID_EXPRESSION("INVALID_EXPRESSION"),
      INVALID_CONDITION("INVALID_CONDITION");

      private final int statusCode = 400;
      private final String message;
      private final String localizedMessage = this.name();

      private ErrorCode(String message) {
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
      private static ExpressionParseException.ErrorCode[] $values() {
         return new ExpressionParseException.ErrorCode[]{INVALID_EXPRESSION, INVALID_CONDITION};
      }
   }
}
