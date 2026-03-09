package com.adventnet.persistence;

import java.util.HashMap;
import java.util.Map;

public class ErrorCodes {
   @Deprecated
   public static final int UNDEFINED_ERROR_CODE = -9999;
   static Map<String, Map<Object, ErrorCodes.AdventNetErrorCode>> errorCodesMap = new HashMap<>();
   static Map<String, ErrorCodes.AdventNetErrorCode> advErrStr_Vs_ErrCode = new HashMap<>();

   public static Map<Object, ErrorCodes.AdventNetErrorCode> getErrorCodeMap(String errorCodeTableName) {
      return errorCodesMap.get(errorCodeTableName);
   }

   public static ErrorCodes.AdventNetErrorCode getAdventNetErrorCode(String adventNetErrorString) {
      return advErrStr_Vs_ErrCode.get(adventNetErrorString);
   }

   public static class AdventNetErrorCode {
      int errorCode;
      String errorMessage;
      String errorString;

      public int getErrorCode() {
         return this.errorCode;
      }

      public String getErrorMessage() {
         return this.errorMessage;
      }

      public String getErrorString() {
         return this.errorString;
      }

      @Override
      public String toString() {
         return this.errorCode + " - " + this.errorString;
      }
   }
}
