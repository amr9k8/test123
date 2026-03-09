package com.zoho.waf.core.rule;

import com.zoho.waf.util.error.ErrorCode;

public enum PolicyErrorCode implements ErrorCode {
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
   private static PolicyErrorCode[] $values() {
      return new PolicyErrorCode[]{INVALID_POLICY_TRAFFIC_TYPE};
   }
}
