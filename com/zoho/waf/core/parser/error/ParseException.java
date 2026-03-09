package com.zoho.waf.core.parser.error;

import com.zoho.waf.util.error.GeneralException;

public class ParseException extends GeneralException {
   public ParseException(ParseErrorCode code) {
      super(code);
   }

   public ParseException(ParseErrorCode code, Throwable t) {
      super(code, t);
   }

   public ParseException(ParseErrorCode code, String message) {
      super(code, message);
   }

   public ParseException(ParseErrorCode code, Object[] objects) {
      super(code, objects);
   }

   public ParseException setCause(Throwable e) {
      this.initCause(e);
      return this;
   }
}
