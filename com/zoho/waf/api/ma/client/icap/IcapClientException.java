package com.zoho.waf.api.ma.client.icap;

import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class IcapClientException extends GeneralException {
   public IcapClientException(ErrorCode code) {
      super(code);
   }

   public IcapClientException(ErrorCode code, String cause) {
      super(code, cause);
   }
}
