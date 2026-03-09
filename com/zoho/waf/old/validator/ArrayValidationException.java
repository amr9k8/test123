package com.zoho.waf.old.validator;

import com.zoho.waf.util.error.ErrorCode;

public class ArrayValidationException extends ValidationException {
   public ArrayValidationException(ErrorCode code) {
      this(code, null);
   }

   public ArrayValidationException(ErrorCode code, CleanResult result) {
      super(code, result);
   }

   public ArrayValidationException(ErrorCode code, Object[] objects, CleanResult result) {
      super(code, objects, result);
   }

   public ArrayValidationException(ErrorCode code, String componentName, CleanResult result) {
      super(code, componentName, result);
   }

   public ArrayValidationException(ErrorCode code, String message, String componentName, CleanResult result) {
      super(code, message, componentName, result);
   }

   public ArrayValidationException(ErrorCode code, Object[] objects, String componentName, CleanResult result) {
      super(code, objects, componentName, result);
   }
}
