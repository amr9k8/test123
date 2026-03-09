package com.zoho.waf.agent.error;

import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.error.ErrorCode;

public class AppProtectionException extends ValidationException {
   public AppProtectionException(ErrorCode code) {
      super(code);
   }

   public AppProtectionException(ErrorCode code, Throwable cause) {
      super(code, cause);
   }
}
