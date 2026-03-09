package com.zoho.waf.old.validator;

import com.zoho.waf.old.util.error.GeneralException;
import com.zoho.waf.util.error.ErrorCode;

public class ValidationException extends GeneralException {
   private String componentName;
   private GeneralException rootCauseException;

   public ValidationException(ErrorCode code) {
      this(code, null);
   }

   public ValidationException(ErrorCode code, CleanResult result) {
      super(code, result);
   }

   public ValidationException(ErrorCode code, Object[] objects, CleanResult result) {
      super(code, objects, result);
   }

   public ValidationException(ErrorCode code, String componentName, CleanResult result) {
      super(code, (String)null, result);
      this.componentName = componentName;
   }

   public ValidationException(ErrorCode code, String message, String componentName, CleanResult result) {
      super(code, message, result);
      this.componentName = componentName;
   }

   public ValidationException(ErrorCode code, Object[] objects, String componentName, CleanResult result) {
      super(code, objects, result);
      this.componentName = componentName;
   }

   public String getComponentName() {
      return this.componentName;
   }

   public ValidationException setCause(Throwable e) {
      this.initCause(e);
      return this;
   }

   public GeneralException getRootCause() {
      if (this.rootCauseException != null) {
         return this.rootCauseException;
      } else {
         GeneralException generalException = this;

         while (generalException != null && generalException.getCause() != null && generalException.getCause() instanceof GeneralException) {
            generalException = (GeneralException)generalException.getCause();
         }

         this.rootCauseException = generalException;
         return this.rootCauseException;
      }
   }

   public Throwable getRootCauseAsThrowable() {
      Throwable validationException = this;

      while (validationException.getCause() != null) {
         validationException = validationException.getCause();
      }

      return validationException;
   }
}
