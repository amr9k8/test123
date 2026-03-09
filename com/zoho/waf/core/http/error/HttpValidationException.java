package com.zoho.waf.core.http.error;

import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.error.ErrorCode;

public class HttpValidationException extends ValidationException {
   private static final long serialVersionUID = 1L;

   public HttpValidationException(ErrorCode code) {
      super(code);
   }
}
