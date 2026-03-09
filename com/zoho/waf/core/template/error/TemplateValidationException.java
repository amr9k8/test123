package com.zoho.waf.core.template.error;

import com.zoho.waf.core.validator.error.ValidationException;

public class TemplateValidationException extends ValidationException {
   public TemplateValidationException(TemplateValidationErrorCode code) {
      super(code);
   }

   public TemplateValidationException(TemplateValidationErrorCode code, Throwable cause) {
      super(code, cause);
   }
}
