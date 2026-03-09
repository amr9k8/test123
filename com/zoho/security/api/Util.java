package com.zoho.security.api;

import com.adventnet.iam.security.IAMSecurityException;
import com.zoho.waf.lib.urlconnection.error.URLConnectionErrorCode;
import com.zoho.waf.lib.urlconnection.error.URLConnectionException;
import com.zoho.waf.lib.urlconnection.util.URLUtil;
import com.zoho.waf.util.DomainUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.error.ErrorCode;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

public class Util {
   private static final Map<URLConnectionErrorCode, String> ERROR_CODE_MAPPING = new HashMap<>();

   public static void validateURL(String urlString) throws IAMSecurityException {
      validateURL(urlString, false);
   }

   public static void validateURL(String urlString, boolean allowLanAccess) throws IAMSecurityException {
      try {
         URLUtil.parseAndValidate(urlString, allowLanAccess);
      } catch (URLConnectionException var3) {
         throw newIAMSecurityException(var3);
      }
   }

   public static void validateURL(URL url, boolean allowLanAccess) throws IAMSecurityException {
      try {
         URLUtil.validate(url, allowLanAccess);
      } catch (URLConnectionException var3) {
         throw newIAMSecurityException(var3);
      }
   }

   public static boolean isFQDN(String domainName) {
      return DomainUtil.isFQDN(domainName);
   }

   public static String getMaskedUrl(String urlString) {
      return WAFCommonUtil.getMaskedUrl(urlString);
   }

   private static String getMappedErrorCode(ErrorCode urlConnectionErrorCode) {
      String mappedErrorCode = ERROR_CODE_MAPPING.get(urlConnectionErrorCode);
      return mappedErrorCode != null ? mappedErrorCode : urlConnectionErrorCode.getLocalizedMessage();
   }

   public static IAMSecurityException newIAMSecurityException(URLConnectionException e) {
      IAMSecurityException exception = new IAMSecurityException(getMappedErrorCode(e.getErrorCode()));
      exception.initCause(e);
      return exception;
   }

   static {
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.URL_PARSING_FAILED, "INVALID_URL");
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.UNSUPPORTED_URL_PROTOCOL, "UNSUPPORTED_URL_PROTOCOL");
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.UNKNOWN_HOST, "UNKNOWN_HOST");
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.INVALID_DOMAIN_NAME, "INVALID_DOMAIN_NAME");
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.INTERNAL_HOST_ACCESS_DENIED, "LAN_ACCESS_DENIED");
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.POLICY_INITIALIZATION_FAILED, URLConnectionErrorCode.POLICY_INITIALIZATION_FAILED.name());
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.URL_VALIDATION_FAILED, URLConnectionErrorCode.URL_VALIDATION_FAILED.name());
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.URL_CONNECTION_FAILED, "URL_CONNECTION_FAILED");
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.RESPONSE_BODY_LENGTH_LIMIT_EXCEEDED, URLConnectionErrorCode.RESPONSE_BODY_LENGTH_LIMIT_EXCEEDED.name());
      ERROR_CODE_MAPPING.put(URLConnectionErrorCode.URL_REDIRECT_LIMIT_EXCEEEDED, "URL_REDIRECT_LIMIT_EXCEEEDED");
   }
}
