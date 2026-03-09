package com.zoho.waf.agent.call.error;

import com.zoho.waf.util.error.ErrorCode;

public enum WAFAgentServerCallErrorCode implements ErrorCode {
   INVALID_RESPONSE_STATUS("INVALID_RESPONSE_STATUS"),
   CALL_FAILED("CALL_FAILED"),
   BODY_WRITE_FAILED("BODY_WRITE_FAILED"),
   BODY_PARAM_INIT_FAILED("BODY_PARAM_INIT_FAILED");

   private final int statusCode = 400;
   private final String message;
   private final String localizedMessage = this.name();

   private WAFAgentServerCallErrorCode(String message) {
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
   private static WAFAgentServerCallErrorCode[] $values() {
      return new WAFAgentServerCallErrorCode[]{INVALID_RESPONSE_STATUS, CALL_FAILED, BODY_WRITE_FAILED, BODY_PARAM_INIT_FAILED};
   }
}
