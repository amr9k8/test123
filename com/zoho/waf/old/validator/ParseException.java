package com.zoho.waf.old.validator;

import com.zoho.waf.old.util.error.GeneralException;
import com.zoho.waf.util.error.ErrorCode;

public class ParseException extends GeneralException {
   public ParseException(ErrorCode code, CleanResult result) {
      super(code, result);
   }

   public ParseException(ErrorCode code, Throwable throwable, CleanResult result) {
      super(code, throwable, result);
   }

   public ParseException(ErrorCode code, Object[] objects, CleanResult result) {
      super(code, objects, result);
   }
}
