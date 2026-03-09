package com.zoho.waf.agent.call.error;

import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class WAFAgentServerCallException extends GeneralException {
   public WAFAgentServerCallException(ErrorCode code) {
      super(code);
   }

   public WAFAgentServerCallException(ErrorCode code, Throwable throwable) {
      super(code, throwable);
   }

   public WAFAgentServerCallException(ErrorCode code, String message, Throwable throwable) {
      super(code, message, throwable);
   }
}
