package com.zoho.waf.old.rule;

import com.zoho.waf.old.util.error.GeneralException;
import com.zoho.waf.old.validator.CleanResult;
import com.zoho.waf.util.error.ErrorCode;

public class RuleException extends GeneralException {
   public RuleException(ErrorCode code) {
      super(code);
   }

   public RuleException(ErrorCode code, Throwable throwable, CleanResult result) {
      super(code, throwable, result);
   }

   public RuleException(ErrorCode code, Object[] objects, CleanResult result) {
      super(code, objects, result);
   }

   public RuleException(ErrorCode code, CleanResult cleanResult) {
      super(code, cleanResult);
   }
}
