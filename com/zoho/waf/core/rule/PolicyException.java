package com.zoho.waf.core.rule;

import com.zoho.waf.core.validator.error.ValidationException;

public class PolicyException extends ValidationException {
   public PolicyException(PolicyErrorCode code) {
      super(code);
   }

   public PolicyException(PolicyErrorCode code, Throwable cause) {
      super(code, cause);
   }
}
