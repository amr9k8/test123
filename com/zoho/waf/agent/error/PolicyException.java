package com.zoho.waf.agent.error;

import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.error.ErrorCode;

public class PolicyException extends ValidationException {
   private static final long serialVersionUID = 1L;

   public PolicyException(ErrorCode code) {
      super(code);
   }

   public PolicyException(ErrorCode code, String message) {
      super(code, message);
   }

   public PolicyException(ErrorCode code, Object[] objects) {
      super(code, objects);
   }

   public PolicyException(ErrorCode code, Object[] objects, Exception cause) {
      this(code, objects);
      this.setCause(cause);
   }

   public PolicyException(ErrorCode code, Throwable cause) {
      super(code, cause);
   }

   public static enum PolicyErrorCode implements ErrorCode {
      INVALID_POLICY_TRAFFIC_TYPE;

      private final int statusCode;
      private final String message;
      private final String localizedMessage;

      private PolicyErrorCode() {
         this.statusCode = 400;
         this.localizedMessage = this.name();
         this.message = this.name();
      }

      private PolicyErrorCode(int statusCode) {
         this.statusCode = statusCode;
         this.localizedMessage = this.name();
         this.message = this.name();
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
      private static PolicyException.PolicyErrorCode[] $values() {
         return new PolicyException.PolicyErrorCode[]{INVALID_POLICY_TRAFFIC_TYPE};
      }
   }
}
