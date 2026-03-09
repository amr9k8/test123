package com.zoho.waf.core.validator.error;

import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class ValidationException extends GeneralException {
   private static final long serialVersionUID = 1L;
   private ValidationResult validationResult;

   public ValidationException(ErrorCode code) {
      super(code);
   }

   public ValidationException(ErrorCode code, String message) {
      super(code, message);
   }

   public ValidationException(ErrorCode code, Object[] objects) {
      super(code, objects);
   }

   public ValidationException(ErrorCode code, Object[] objects, Exception cause) {
      this(code, objects);
      this.setCause(cause);
   }

   public ValidationException(ErrorCode code, Throwable cause) {
      super(code, cause);
   }

   public ValidationException setCause(Throwable e) {
      this.initCause(e);
      return this;
   }

   public ValidationException setValidationResult(ValidationResult validationResult) {
      this.validationResult = validationResult;
      return this;
   }

   public ValidationResult getValidationResult() {
      return this.validationResult;
   }
}
