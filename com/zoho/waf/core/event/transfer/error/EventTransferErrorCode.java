package com.zoho.waf.core.event.transfer.error;

import com.zoho.waf.util.error.ErrorCode;

public enum EventTransferErrorCode implements ErrorCode {
   EVENT_TRANSFER_FAILED,
   REST_TRANSFER_INVALID_RESPONSE;

   private int statusCode = 400;
   private String message;
   private String localizedMessage = this.name();
   static final String GENERAL_MESSAGE = "Bad Request";

   private EventTransferErrorCode() {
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
   private static EventTransferErrorCode[] $values() {
      return new EventTransferErrorCode[]{EVENT_TRANSFER_FAILED, REST_TRANSFER_INVALID_RESPONSE};
   }
}
