package com.zoho.waf.core.event.transfer.error;

import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class EventTransferException extends GeneralException {
   private static final long serialVersionUID = 1L;

   public EventTransferException(ErrorCode code) {
      super(code);
   }

   public EventTransferException(ErrorCode code, String message) {
      super(code, message);
   }

   public EventTransferException(ErrorCode code, Throwable t) {
      super(code, t);
   }
}
