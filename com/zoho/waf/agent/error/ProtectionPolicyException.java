package com.zoho.waf.agent.error;

import com.zoho.waf.util.error.ErrorCode;

public class ProtectionPolicyException extends PolicyException {
   private static final long serialVersionUID = 1L;

   public ProtectionPolicyException(ErrorCode code) {
      super(code);
   }

   public ProtectionPolicyException(ErrorCode code, Throwable cause) {
      super(code, cause);
   }

   public static enum ProtectonPolicyErrorCode implements ErrorCode {
      TOR_ACCESS,
      MALICIOUS_ACCESS,
      ANONYMOUS_ACCESS,
      BOT_ACCESS,
      PROXY_ACCESS,
      NOT_AN_ALLOWED_IP,
      BLACKLISTED_IP,
      PROTECTION_POLICY_VALIDATION_FAILED;

      private final int statusCode;
      private final String message;
      private final String localizedMessage;

      private ProtectonPolicyErrorCode() {
         this.statusCode = 400;
         this.localizedMessage = this.name();
         this.message = this.name();
      }

      private ProtectonPolicyErrorCode(int statusCode) {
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
      private static ProtectionPolicyException.ProtectonPolicyErrorCode[] $values() {
         return new ProtectionPolicyException.ProtectonPolicyErrorCode[]{
            TOR_ACCESS, MALICIOUS_ACCESS, ANONYMOUS_ACCESS, BOT_ACCESS, PROXY_ACCESS, NOT_AN_ALLOWED_IP, BLACKLISTED_IP, PROTECTION_POLICY_VALIDATION_FAILED
         };
      }
   }
}
