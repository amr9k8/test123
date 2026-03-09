package com.zoho.waf.old.rule.policy;

import com.zoho.waf.old.util.error.GeneralException;
import com.zoho.waf.util.error.ErrorCode;

public class WAFPolicyException extends GeneralException {
   public WAFPolicyException(ErrorCode code) {
      super(code);
   }

   public WAFPolicyException(ErrorCode code, Throwable throwable) {
      super(code, throwable, null);
   }

   public WAFPolicyException(ErrorCode code, Object[] objects) {
      super(code, objects, null);
   }
}
