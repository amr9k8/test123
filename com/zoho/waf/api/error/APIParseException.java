package com.zoho.waf.api.error;

import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;

public class APIParseException extends ParseException {
   public APIParseException(ParseErrorCode code) {
      super(code);
   }

   public APIParseException(ParseErrorCode code, Throwable cause) {
      super(code, cause);
   }
}
