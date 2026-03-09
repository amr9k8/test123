package com.zoho.waf.lib.error;

import com.zoho.waf.util.error.ErrorCode;

public class ResourceAccessException extends CallException {
   public ResourceAccessException(ErrorCode code) {
      super(code);
   }

   public ResourceAccessException(ErrorCode errorCode, Throwable cause) {
      super(errorCode, cause);
   }
}
