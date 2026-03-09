package com.zoho.waf.lib.urlconnection.error;

import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class URLConnectionException extends GeneralException {
   public URLConnectionException(ErrorCode code) {
      super(code);
   }

   public URLConnectionException(ErrorCode errorCode, Throwable cause) {
      super(errorCode, cause);
   }
}
