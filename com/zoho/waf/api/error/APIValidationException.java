package com.zoho.waf.api.error;

import com.zoho.waf.core.validator.error.ValidationException;

public class APIValidationException extends ValidationException {
   public APIValidationException(APIValidationErrorCode code) {
      super(code);
   }

   public APIValidationException(APIValidationErrorCode code, Throwable cause) {
      super(code, cause);
   }
}
