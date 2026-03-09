package com.manageengine.ads.fw.ssl;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import org.json.JSONObject;

public class SSLErrorHandler extends ADSErrorHandler {
   public static final String INCORRECT_PASSWORD = "00006003";
   public static final String CA_CERTS_UNAVAILABLE = "00006004";
   public static final String EMPTY_ZIP_FILE = "00006005";
   public static final String INVALID_CERTIFICATE_FILE = "00006006";
   public static final String KEY_PAIR_MISSING = "00006007";
   public static final String UNSUPPORTED_ALGORITHM = "00006008";
   public static final String INVALID_CERTIFICATE_PATH = "00006009";
   public static final String KEYSTORE_NOT_INITIALIZED = "00006010";
   public static final String CERTIFICATE_EXPIRED = "00006011";
   public static final String CERTIFICATE_NOT_YET_VALID = "00006012";
   public static final String CERTIFICATE_SOON_TO_EXPIRE = "00006013";
   public static final String CN_MISMATCH = "00006014";
   public static final String PASSWORD_REQUIRED = "00006015";
   public static final String USER_CERTIFICATE_NOT_FOUND = "00006016";
   public static final String EMPTY_CERTIFICATE_FILE = "00006017";
   public static final String INVALID_FILE_TYPE = "00006018";
   public static final String MISSING_PARAMS = "00006019";
   public static final String INVALID_ZIP_FILE = "00006020";
   public static final String INSUFFICIENT_PASSWORD_LENGTH = "00006021";
   public static final String RESTRICTED_CERTIFICATE_TYPE = "00006022";
   public static final String UNEXPECTED_ERROR = "00006030";
   private static final String SEVERE = "ads.ssl_tool.severity.severe";

   public static JSONObject getErrorObject(String errorCode) {
      switch (errorCode) {
         case "00006003":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.incorrect_password", errorCode);
         case "00006004":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.ca_certs_unavailable", errorCode);
         case "00006005":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.empty_zip_file", errorCode);
         case "00006006":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.invalid_certificate_file", errorCode);
         case "00006007":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.key_pair_missing", errorCode);
         case "00006008":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.unsupported_algorithm", errorCode);
         case "00006009":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.invalid_certificate_path", errorCode);
         case "00006010":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.keystore_not_initialized", errorCode);
         case "00006011":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.certificate_expired", errorCode);
         case "00006012":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.certificate_not_yet_valid", errorCode);
         case "00006013":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.certificate_soon_to_expire", errorCode);
         case "00006014":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.cn_mismatch", errorCode);
         case "00006015":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.password_required", errorCode);
         case "00006016":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.user_certificate_not_found", errorCode);
         case "00006017":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.empty_certificate_file", errorCode);
         case "00006018":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.invalid_file_type", errorCode);
         case "00006020":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.invalid_zip_file", errorCode);
         case "00006019":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.missing_params", errorCode);
         case "00006021":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.fips_insufficient_password_length", errorCode);
         case "00006022":
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.restricted_certificate_extension", errorCode);
         default:
            return getFormattedStatus("ads.ssl_tool.severity.severe", "ads.ssl_tool.message.unexpected_error", "00006030");
      }
   }
}
