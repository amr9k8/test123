package com.zoho.waf.api.pathparam;

import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class APIDiscoveryException extends GeneralException {
   private static final long serialVersionUID = 1L;

   public APIDiscoveryException(ErrorCode code) {
      super(code);
   }

   public APIDiscoveryException(ErrorCode code, Throwable cause) {
      super(code, cause);
   }

   public static enum APIDiscoveryErrorCode implements ErrorCode {
      REQUEST_LEARN_THRESHOLD_EXCEEDED,
      PATH_RESOURCE_CLONE_FAILED,
      RESOURCE_MAP_SIZE_MISMATCH,
      EMPTY_RESOURCE_MAP,
      NO_PATH_PARAM_FOUND,
      API_DISCOVERY_FAILED;

      @Override
      public int getStatusCode() {
         return 0;
      }

      @Override
      public String getMessage() {
         return null;
      }

      @Override
      public String getLocalizedMessage() {
         return null;
      }

      // $VF: synthetic method
      private static APIDiscoveryException.APIDiscoveryErrorCode[] $values() {
         return new APIDiscoveryException.APIDiscoveryErrorCode[]{
            REQUEST_LEARN_THRESHOLD_EXCEEDED,
            PATH_RESOURCE_CLONE_FAILED,
            RESOURCE_MAP_SIZE_MISMATCH,
            EMPTY_RESOURCE_MAP,
            NO_PATH_PARAM_FOUND,
            API_DISCOVERY_FAILED
         };
      }
   }
}
