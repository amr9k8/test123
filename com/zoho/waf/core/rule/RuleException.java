package com.zoho.waf.core.rule;

import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class RuleException extends GeneralException {
   public RuleException(ErrorCode code) {
      super(code);
   }

   public RuleException(ErrorCode code, Throwable throwable) {
      super(code, throwable);
   }

   public RuleException(ErrorCode code, Object[] objects) {
      super(code, objects);
   }
}
