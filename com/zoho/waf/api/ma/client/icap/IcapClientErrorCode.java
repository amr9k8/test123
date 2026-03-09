package com.zoho.waf.api.ma.client.icap;

import com.zoho.waf.util.error.ErrorCode;

public enum IcapClientErrorCode implements ErrorCode {
   MALWARE_OTHER_FAILURE,
   INVALID_ATTACHMENT,
   MALWARE_SCAN_TIME_OUT,
   MALWARE_CONNECTION_FAILED,
   INVALID_INPUT,
   CHANNEL_CLOSED,
   INVALID_STATUS_CODE,
   PREVIEW_ERROR,
   PREVIEW_OPTIONS_ERROR,
   ICAP_HEADER_ERROR,
   DEFAULT_PREVIEW_SIZE_EXCEEDED;

   private final int statusCode = 400;
   private final String message;
   private final String localizedMessage = this.name();

   private IcapClientErrorCode() {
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
   private static IcapClientErrorCode[] $values() {
      return new IcapClientErrorCode[]{
         MALWARE_OTHER_FAILURE,
         INVALID_ATTACHMENT,
         MALWARE_SCAN_TIME_OUT,
         MALWARE_CONNECTION_FAILED,
         INVALID_INPUT,
         CHANNEL_CLOSED,
         INVALID_STATUS_CODE,
         PREVIEW_ERROR,
         PREVIEW_OPTIONS_ERROR,
         ICAP_HEADER_ERROR,
         DEFAULT_PREVIEW_SIZE_EXCEEDED
      };
   }
}
