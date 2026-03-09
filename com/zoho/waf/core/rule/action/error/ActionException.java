package com.zoho.waf.core.rule.action.error;

import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class ActionException extends GeneralException {
   public ActionException(ErrorCode code) {
      super(code);
   }

   public ActionException(ErrorCode code, String message) {
      super(code, message);
   }
}
