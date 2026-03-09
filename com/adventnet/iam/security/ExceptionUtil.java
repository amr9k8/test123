package com.adventnet.iam.security;

import com.zoho.waf.agent.error.WAFAgentException.WAFAgentErrorCode;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.util.error.ErrorCode;
import java.util.HashMap;
import java.util.Map;

class ExceptionUtil {
   private static final Map<ErrorCode, String> ERROR_CODE_MAPPING = new HashMap<>();

   public static String getIAMSecurityErrorCode(ErrorCode errorCode) {
      return ERROR_CODE_MAPPING.get(errorCode);
   }

   static {
      ERROR_CODE_MAPPING.put(WAFAgentErrorCode.SYSTEM_AUTH_KEY_NOT_CONFIGURED, "ISC_PRIVATE_KEY_NOT_CONFIGURED");
      ERROR_CODE_MAPPING.put(WAFAgentErrorCode.SYSTEM_AUTH_TOKEN_GENERATION_FAILED, "ISC_SIGNATURE_GENERATION_FAILED");
      ERROR_CODE_MAPPING.put(APIValidationErrorCode.SYSTEM_AUTH_TOKEN_NOT_FOUND, "ISC_SIGNATURE_NOT_PRESENT");
      ERROR_CODE_MAPPING.put(APIValidationErrorCode.INVALID_SYSTEM_AUTH_TOKEN, "ISC_INVALID_SIGNATURE");
      ERROR_CODE_MAPPING.put(APIValidationErrorCode.SYSTEM_AUTH_TOKEN_EXPIRED, "ISC_SIGNATURE_EXPIRED");
      ERROR_CODE_MAPPING.put(APIValidationErrorCode.SYSTEM_AUTH_PUBLIC_KEY_NOT_FOUND, "ISC_PUBLIC_KEY_NOT_CONFIGURED");
      ERROR_CODE_MAPPING.put(APIValidationErrorCode.SYSTEM_AUTH_VALIDATION_FAILED, "ISC_SIGNATURE_VERIFICATION_FAILED");
   }
}
