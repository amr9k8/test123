package com.zoho.waf.old.util.error;

import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.validator.CleanResult;
import com.zoho.waf.util.error.ErrorCode;
import java.text.MessageFormat;
import org.json.JSONObject;

public class GeneralException extends Exception {
   private CleanResult result;
   private ErrorCode errorCode;
   private Throwable cause;
   private Object[] objects;
   private String errorMessage;

   public GeneralException(ErrorCode code) {
      this.errorCode = code;
   }

   public GeneralException(ErrorCode code, Throwable cause, CleanResult result) {
      this.errorCode = code;
      this.cause = cause;
      this.result = result;
   }

   public GeneralException(ErrorCode code, Object[] objects, CleanResult result) {
      this.errorCode = code;
      this.objects = objects;
      this.result = result;
   }

   public GeneralException(ErrorCode code, CleanResult result) {
      this.errorCode = code;
      this.result = result;
   }

   public GeneralException(ErrorCode code, String message, CleanResult result) {
      this.errorCode = code;
      this.errorMessage = message;
      this.result = result;
   }

   @Override
   public String getLocalizedMessage() {
      if (this.objects != null) {
         return MessageFormat.format(this.errorCode.getLocalizedMessage(), this.objects);
      } else {
         if (this.result != null && this.result.getException() != null) {
            this.result.getException().getLocalizedMessage();
         } else if (this.errorMessage != null) {
            return this.errorMessage;
         }

         return this.errorCode.getLocalizedMessage();
      }
   }

   @Override
   public String getMessage() {
      if (this.errorMessage != null) {
         return this.errorMessage;
      } else if (this.objects != null) {
         return MessageFormat.format(this.errorCode.getMessage(), this.objects);
      } else {
         return this.result != null && this.result.getException() != null ? this.result.getException().getMessage() : this.errorCode.getMessage();
      }
   }

   @Override
   public Throwable getCause() {
      return this.cause == null ? super.getCause() : this.cause;
   }

   public ErrorCode getErrorCode() {
      return this.errorCode;
   }

   public CleanResult getCleanResult() {
      return this.result;
   }

   public Rule getRule() {
      return this.result != null ? this.result.getMatchedRule() : null;
   }

   public JSONObject getRuleAsJSON() {
      Rule rule = this.getRule();
      return rule != null ? rule.toJSON() : null;
   }
}
