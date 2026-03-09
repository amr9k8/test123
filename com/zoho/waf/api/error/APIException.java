package com.zoho.waf.api.error;

import com.zoho.waf.util.error.GeneralException;

public class APIException extends GeneralException {
   public APIException(APIErrorCode code) {
      super(code);
   }

   public APIException(APIErrorCode code, Throwable cause) {
      super(code, cause);
   }
}
