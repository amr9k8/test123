package com.zoho.waf.pii;

import com.zoho.waf.util.error.ErrorCode;
import com.zoho.waf.util.error.GeneralException;

public class PIIException extends GeneralException {
   public PIIException(ErrorCode code) {
      super(code);
   }

   public PIIException(ErrorCode code, Throwable throwable) {
      super(code, throwable);
   }

   public static enum PIIErrorCode implements ErrorCode {
      DUPLICATE_PII_TYPE("DUPLICATE_PII_TYPE"),
      PII_DETECTOR_FACTORY_INITIALIZATION_FAILED("PII_DETECTOR_FACTORY_INITIALIZATION_FAILED"),
      PII_DETECTOR_FACTORY_ALREADY_INITIALIZED("PII_DETECTOR_FACTORY_ALREADY_INITIALIZED"),
      PII_DETECTION_FAILED("PII_DETECTION_FAILED"),
      ML_MODEL_NOT_FOUND("ML_MODEL_NOT_FOUND"),
      INVALID_PII_DETECTOR_FILTER_CONFIGURATION("INVALID_PII_DETECTOR_FILTER_CONFIGURATION");

      private final int statusCode = 400;
      private final String message;
      private final String localizedMessage = this.name();

      private PIIErrorCode(String message) {
         this.message = message;
      }

      @Override
      public int getStatusCode() {
         return this.statusCode;
      }

      @Override
      public String getMessage() {
         return this.message;
      }

      @Override
      public String getLocalizedMessage() {
         return this.localizedMessage;
      }

      // $VF: synthetic method
      private static PIIException.PIIErrorCode[] $values() {
         return new PIIException.PIIErrorCode[]{
            DUPLICATE_PII_TYPE,
            PII_DETECTOR_FACTORY_INITIALIZATION_FAILED,
            PII_DETECTOR_FACTORY_ALREADY_INITIALIZED,
            PII_DETECTION_FAILED,
            ML_MODEL_NOT_FOUND,
            INVALID_PII_DETECTOR_FILTER_CONFIGURATION
         };
      }
   }
}
