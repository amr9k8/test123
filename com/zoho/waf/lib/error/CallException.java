package com.zoho.waf.lib.error;

import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class CallException extends GeneralException {
   public CallException(ErrorCode code) {
      super(code);
   }

   public CallException(ErrorCode errorCode, Throwable cause) {
      super(errorCode, cause);
   }
}
