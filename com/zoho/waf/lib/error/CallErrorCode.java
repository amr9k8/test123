package com.zoho.waf.lib.error;

import com.zoho.waf.util.error.ErrorCode;

public enum CallErrorCode implements ErrorCode {
   AGENT_NOT_INITIALIZED,
   ATTACK_PROTECTION_INITIALIZATION_FAILED,
   ATTACK_PROTECTION;

   private final int statusCode = 400;
   private final String message;
   private final String localizedMessage = this.name();

   private CallErrorCode() {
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
   private static CallErrorCode[] $values() {
      return new CallErrorCode[]{AGENT_NOT_INITIALIZED, ATTACK_PROTECTION_INITIALIZATION_FAILED, ATTACK_PROTECTION};
   }
}
