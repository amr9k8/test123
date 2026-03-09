package com.adventnet.iam.security;

import com.zoho.waf.agent.ratelimiter.Window;
import com.zoho.waf.agent.ratelimiter.agent.AgentRollingWindowHipLock;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IAMSecurityException extends RuntimeException {
   private static final long serialVersionUID = -4917011881729693873L;
   public static final String NOT_AUTHENTICATED = "NOT_AUTHENTICATED";
   public static final String UNAUTHORISED = "UNAUTHORISED";
   public static final String UPLOAD_RULE_NOT_CONFIGURED = "UPLOAD_RULE_NOT_CONFIGURED";
   public static final String URL_RULE_NOT_CONFIGURED = "URL_RULE_NOT_CONFIGURED";
   public static final String INVALID_METHOD = "INVALID_METHOD";
   public static final String POST_ONLY_URL = "POST_ONLY_URL";
   public static final String INVALID_CSRF_TOKEN = "INVALID_CSRF_TOKEN";
   public static final String MIGRATION_CSRF_COOKIE_PARAM_MISMATCH = "MIGRATION_CSRF_COOKIE_PARAM_MISMATCH";
   public static final String LESS_THAN_MIN_OCCURANCE = "LESS_THAN_MIN_OCCURANCE";
   public static final String MORE_THAN_MAX_OCCURANCE = "MORE_THAN_MAX_OCCURANCE";
   public static final String LESS_THAN_MIN_LENGTH = "LESS_THAN_MIN_LENGTH";
   public static final String MORE_THAN_MAX_LENGTH = "MORE_THAN_MAX_LENGTH";
   public static final String XSS_DETECTED = "XSS_DETECTED";
   public static final String PATTERN_NOT_MATCHED = "PATTERN_NOT_MATCHED";
   public static final String PATTERN_NOT_DEFINED = "PATTERN_NOT_DEFINED";
   public static final String EXTRA_PARAM_FOUND = "EXTRA_PARAM_FOUND";
   public static final String EXTRA_PARAM_LIMIT_EXCEEDED = "EXTRA_PARAM_LIMIT_EXCEEDED";
   public static final String URL_ACTION_PARAM_MISSING = "URL_ACTION_PARAM_MISSING";
   public static final String UNMATCHED_FILE_CONTENT_TYPE = "UNMATCHED_FILE_CONTENT_TYPE";
   public static final String FILE_SIZE_MORE_THAN_ALLOWED_SIZE = "FILE_SIZE_MORE_THAN_ALLOWED_SIZE";
   public static final String URL_FILE_UPLOAD_MAX_SIZE_LIMIT_EXCEEDED = "URL_FILE_UPLOAD_MAX_SIZE_LIMIT_EXCEEDED";
   public static final String INVALID_FILE_NAME = "INVALID_FILE_NAME";
   public static final String INVALID_FILE_EXTENSION = "INVALID_FILE_EXTENSION";
   public static final String FILE_NOT_FOUND = "FILE_NOT_FOUND";
   public static final String INTERNAL_IP_ACCESS_ONLY = "INTERNAL_IP_ACCESS_ONLY";
   public static final String TRUSTED_IP_ACCESS_ONLY = "TRUSTED_IP_ACCESS_ONLY";
   public static final String DATATYPE_NOT_MATCHED = "DATATYPE_NOT_MATCHED";
   public static final String MISSING_INPUT_VALIDATION = "MISSING_INPUT_VALIDATION";
   public static final String UNABLE_TO_PARSE_DATA_TYPE = "UNABLE_TO_PARSE_DATA_TYPE";
   public static final String INVALID_TICKET = "INVALID_TICKET";
   public static final String REQUEST_SIZE_MORE_THAN_ALLOWED_SIZE = "REQUEST_SIZE_MORE_THAN_ALLOWED_SIZE";
   public static final String AUTHENTICATION_FAILED = "AUTHENTICATION_FAILED";
   public static final String SERVICE_NOT_CONFIGURED = "SERVICE_NOT_CONFIGURED";
   public static final String USERNAME_NOT_SET = "USERNAME_NOT_SET";
   public static final String IP_NOT_ALLOWED = "IP_NOT_ALLOWED";
   public static final String PASSWORD_EXPIRED = "PASSWORD_EXPIRED";
   public static final String REGISTRATION_NOT_ALLOWED = "REGISTRATION_NOT_ALLOWED";
   public static final String REMOTE_SERVER_ERROR = "REMOTE_SERVER_ERROR";
   public static final String ACCOUNT_DOES_NOT_EXIST = "ACCOUNT_DOES_NOT_EXIST";
   public static final String ACCOUNT_NOT_ACTIVE = "ACCOUNT_NOT_ACTIVE";
   public static final String ACCOUNT_REGISTRATION_NOT_CONFIRMED = "ACCOUNT_REGISTRATION_NOT_CONFIRMED";
   public static final String ISCSCOPE_MISMATCH = "ISCSCOPE_MISMATCH";
   public static final String INVALID_ISCZUID = "INVALID_ISCZUID";
   public static final String INVALID_ISCTICKET = "INVALID_ISCTICKET";
   public static final String INVALID_SCOPE = "INVALID_SCOPE";
   public static final String INVALID_OAUTHTOKEN = "INVALID_OAUTHTOKEN";
   public static final String INVALID_OAUTHSCOPE = "INVALID_OAUTHSCOPE";
   public static final String OAUTHTOKEN_EXPIRED = "OAUTHTOKEN_EXPIRED";
   public static final String ISC_PARAMS_MISSING = "ISC_PARAMS_MISSING";
   public static final String EXCEEDS_ISCTICKETS_THRESHOLD = "EXCEEDS_ISCTICKETS_THRESHOLD";
   public static final String CANONICALIZE_FAILED = "CANONICALIZE_FAILED";
   public static final String INVALID_XSSFILTER_CONFIGURATION = "INVALID_XSSFILTER_CONFIGURATION";
   public static final String WRITE_OPERATION_NOT_ALLOWED = "WRITE_OPERATION_NOT_ALLOWED";
   public static final String OUT_OF_RANGE = "OUT_OF_RANGE";
   public static final String EMPTY_VALUE_NOT_ALLOWED = "EMPTY_VALUE_NOT_ALLOWED";
   public static final String INVALID_VALUE_NOT_ALLOWED = "INVALID_VALUE_NOT_ALLOWED";
   public static final String EMPTY_FILE_NOT_ALLOWED = "EMPTY_FILE_NOT_ALLOWED";
   public static final String INVALID_ARGUMENTS_PASSED = "INVALID_ARGUMENT(S)_PASSED";
   public static final String INVALID_CONTEXT_PATH = "INVALID_CONTEXT_PATH";
   public static final String IMPORT_URL_CERTIFICATE = "IMPORT_URL_CERTIFICATE";
   public static final String IMPORT_URL_SSL_HANDSHAKE_FAILED = "IMPORT_URL_SSL_HANDSHAKE_FAILED";
   public static final String IMAGE_DIMENSIONS_EXCEEDED = "IMAGE_DIMENSIONS_EXCEEDED";
   public static final String SUBIMAGES_LIMIT_EXCEEDED = "SUBIMAGES_LIMIT_EXCEEDED";
   public static final String REQUEST_HEADER_NOT_CONFIGURED = "REQUEST_HEADER_NOT_CONFIGURED";
   public static final String VERSION_MISMATCHED = "VERSION_MISMATCHED";
   public static final String UNABLE_TO_DETECT_VALUE = "UNABLE_TO_DETECT_VALUE";
   public static final String DEVICE_NOT_ALLOWED = "DEVICE_NOT_ALLOWED";
   public static final String BLACKLISTED_REQUEST_HEADER = "BLACKLISTED_REQUEST_HEADER";
   public static final String JSON_PARSER_INITIALIZATION_ERROR = "JSON_PARSER_INITIALIZATION_ERROR";
   public static final String JSON_TEMPLATE_RULE_NOT_DEFINED = "JSON_TEMPLATE_RULE_NOT_DEFINED";
   public static final String JSON_PARSE_ERROR = "JSON_PARSE_ERROR";
   public static final String INVALID_JSON_CONFIGURATION = "INVALID_JSON_CONFIGURATION";
   public static final String EXTRA_KEY_FOUND = "EXTRA_KEY_FOUND_IN_JSON";
   public static final String EXTRA_VALUE_FOUND = "EXTRA_VALUE_FOUND_IN_JSONARRAY";
   public static final String EXCEEDS_EXTRA_KEY_LIMIT = "EXCEEDS_EXTRA_KEY_LIMIT_IN_JSON";
   public static final String ARRAY_SIZE_OUT_OF_RANGE = "ARRAY_SIZE_OUT_OF_RANGE";
   public static final String TEMPLATE_RULE_NOT_DEFINED = "TEMPLATE_RULE_NOT_DEFINED";
   public static final String INVALID_TEMPLATE_CONFIGURATION = "INVALID_TEMPLATE_CONFIGURATION";
   public static final String VCARD_PARSE_ERROR = "VCARD/VCARDARRAY PARSE ERROR";
   public static final String INVALID_VCARD_CONFIGURATION = "INVALID_VCARD_CONFIGURATION";
   public static final String INVALID_VCARD = "INVALID VCARD OBJECT/ARRAY";
   public static final String PROPERTIES_PARSE_ERROR = "PROPERTIES_PARSE_ERROR";
   public static final String CSV_PARSE_ERROR = "CSV PARSE ERROR";
   public static final String INVALID_CSV_HEADER = "INVALID CSV HEADER";
   public static final String INVALID_CSV_FORMAT = " INVALID CSV FORMAT ";
   public static final String CORS_NOT_CONFIGURED = "CORS_NOT_CONFIGURED";
   public static final String UNAUTHORIZED_CORS_REQUEST = "UNAUTHORIZED_CORS_REQUEST";
   public static final String UNABLE_TO_PARSE_DOCUMENT = "UNABLE_TO_PARSE_DOCUMENT";
   public static final String XML_VALIDATION_ERROR = "XML_VALIDATION_ERROR";
   public static final String SCHEMA_NOT_DEFINED = "SCHEMA_NOT_DEFINED";
   public static final String UNABLE_TO_READ_INPUTSTREAM = "UNABLE_TO_READ_INPUTSTREAM";
   public static final String UNABLE_TO_ENCODE_INPUTSTREAM = "UNABLE_TO_ENCODE_INPUTSTREAM";
   public static final String INVALID_CONFIGURATION = "INVALID_CONFIGURATION";
   public static final String INVALID_THROTTLES_CONFIGURATION = "INVALID_THROTTLES_CONFIGURATION";
   public static final String INVALID_THROTTLE_CONFIGURATION = "INVALID_THROTTLE_CONFIGURATION";
   public static final String INVALID_INPUTSTREAM = "INVALID_INPUTSTREAM";
   public static final String ISC_UNSCOPED_SERVICE = "ISC_UNSCOPED_SERVICE";
   public static final String ISC_INVALID_SIGNATURE = "ISC_INVALID_SIGNATURE";
   public static final String ISC_SIGNATURE_EXPIRED = "ISC_SIGNATURE_EXPIRED";
   public static final String ISC_SIGNATURE_NOT_PRESENT = "ISC_SIGNATURE_NOT_PRESENT";
   public static final String ISC_SIGNATURE_NOT_SUPPORTED = "ISC_SIGNATURE_NOT_SUPPORTED";
   public static final String ISC_PUBLIC_KEY_NOT_CONFIGURED = "ISC_PUBLIC_KEY_NOT_CONFIGURED";
   public static final String ISC_PRIVATE_KEY_NOT_CONFIGURED = "ISC_PRIVATE_KEY_NOT_CONFIGURED";
   public static final String ISC_SIGNATURE_VERIFICATION_FAILED = "ISC_SIGNATURE_VERIFICATION_FAILED";
   public static final String ISC_SIGNATURE_INVALID_SERVICE_NAME = "ISC_SIGNATURE_INVALID_SERVICE_NAME";
   public static final String ISC_SIGNATURE_INVALID_ALGORITHM = "ISC_SIGNATURE_INVALID_ALGORITHM";
   public static final String ISC_SCOPED_SERVICES_NOT_CONFIGURED = "ISC_SCOPED_SERVICES_NOT_CONFIGURED";
   public static final String ISC_SIGNATURE_GENERATION_FAILED = "ISC_SIGNATURE_GENERATION_FAILED";
   public static final String BROWSER_COOKIES_DISABLED = "BROWSER_COOKIES_DISABLED";
   public static final String UNSUPPORTED_BROWSER_VERSION = "UNSUPPORTED_BROWSER_VERSION";
   public static final String HTML_PARSE_FAILED = "HTML_PARSE_FAILED";
   public static final String CSS_PARSE_FAILED = "CSS_PARSE_FAILED";
   ArrayList<IAMSecurityException.ErrorInfo> errorsAsList = new ArrayList<>();
   private static final Logger logger = Logger.getLogger(IAMSecurityException.class.getName());
   public static final String INVALID_IMPORT_URL = "INVALID_IMPORT_URL";
   public static final String UNABLE_TO_IMPORT = "UNABLE_TO_IMPORT";
   public static final String INVALID_URL = "INVALID_URL";
   public static final String UNSUPPORTED_URL_PROTOCOL = "UNSUPPORTED_URL_PROTOCOL";
   public static final String INVALID_DOMAIN_NAME = "INVALID_DOMAIN_NAME";
   public static final String LAN_ACCESS_DENIED = "LAN_ACCESS_DENIED";
   public static final String URL_REDIRECT_LIMIT_EXCEEEDED = "URL_REDIRECT_LIMIT_EXCEEEDED";
   public static final String DISALLOWED_URL_REDIRECT = "DISALLOWED_URL_REDIRECT";
   public static final String VIRUS_DETECTED = "VIRUS_DETECTED";
   public static final String INVALID_AV_CONFIGURATION = "INVALID_AV_CONFIGURATION";
   public static final String URL_VALIDATOR_TEMPLATE_NAME_NOT_CONFIGURED = "URL_VALIDATOR_TEMPLATE_NAME_NOT_CONFIGURED";
   public static final String URL_VALIDATOR_RULE_NOT_DEFINED = "URL_VALIDATOR_RULE_NOT_DEFINED";
   public static final String UNSUPPORTED_ENCODING_IN_DATAURI = "UNSUPPORTED_ENCODING_IN_DATAURI";
   public static final String URL_INVALID_SCHEME = "URL_INVALID_SCHEME";
   public static final String URL_INVALID_CHARACTER = "URL_INVALID_CHARACTER";
   public static final String DATAURL_INVALID_HEADER = "DATAURL_INVALID_HEADER";
   public static final String URL_MAX_LENGTH_EXCEEDED = "URL_MAX_LENGTH_EXCEEDED";
   public static final String INVALID_PROXY_CONFIGURATION = "INVALID_PROXY_CONFIGURATION";
   public static final String UNAUTHORIZED_PROXY_REQUEST = "UNAUTHORIZED_PROXY_REQUEST";
   public static final String PROXYPOLICY_NOT_CONFIGURED = "PROXYPOLICY_NOT_CONFIGURED";
   public static final String PROXY_ACCESS_DENIED_INCOMPATIBLE_CONFIGURATION = "PROXY_ACCESS_DENIED_INCOMPATIBLE_CONFIGURATION";
   public static final String INVALID_REDIRECT_URL = "INVALID_REDIRECT_URL";
   public static final String XML_SCHEMA_RULE_NOT_DEFINED = "XML_SCHEMA_RULE_NOT_DEFINED";
   public static final String INVALID_STATUS_CODE = "INVALID_STATUS_CODE";
   public static final String INVALID_SYNTAX = "INVALID_SYNTAX";
   public static final String INVALID_PROXY_HOST_HEADER = "INVALID_PROXY_HOST_HEADER";
   public static final String UNKNOWN_HOST = "UNKNOWN_HOST";
   public static List<String> anomalous_Error_Codes = null;
   public static final String INVALID_CHARACTER_ENCODING = "INVALID_CHARACTER_ENCODING";
   public static final String INVALID_DECIMAL_VALUE = "INVALID_DECIMAL_VALUE";
   public static final String INCOMPLETE_ESCAPE_PATTERN = "INCOMPLETE_ESCAPE_PATTERN";
   public static final String CHARACTER_DECODING_FAILED = "CHARACTER_DECODING_FAILED";
   public static final String URL_THROTTLES_LIMIT_EXCEEDED = "URL_THROTTLES_LIMIT_EXCEEDED";
   public static final String URL_LIVE_THROTTLES_LIMIT_EXCEEDED = "URL_LIVE_THROTTLES_LIMIT_EXCEEDED";
   public static final String URL_ROLLING_THROTTLES_LIMIT_EXCEEDED = "URL_ROLLING_THROTTLES_LIMIT_EXCEEDED";
   public static final String URL_FIXED_THROTTLES_LIMIT_EXCEEDED = "URL_FIXED_THROTTLES_LIMIT_EXCEEDED";
   public static final String HIP_REQUIRED = "HIP_REQUIRED";
   public static final String THROTTLE_HIP_VERIFICATION_FAILED = "THROTTLE_CAPTCHA_VERIFICATION_FAILED";
   public static final String CAPTCHA_VERIFICATION_FAILED = "CAPTCHA_VERIFICATION_FAILED";
   public static final String REMOTE_IP_LOCKED = "REMOTE_IP_LOCKED";
   public static final String SPAM_DETECTED = "SPAM_DETECTED";
   public static final String SPAM_DETECTION_FAILED = "SPAM_DETECTION_FAILED";
   public static final String REGEX_MAX_RECURSION_LIMIT_EXCEEEDED = "REGEX_MAX_RECURSION_LIMIT_EXCEEEDED";
   public static final String ZIPSANITIZER_RULE_NOT_CONFIGURED = "ZIPSANITIZER_RULE_NOT_CONFIGURED";
   public static final String ZIPSANITIZER_LEVEL_EXCEEDED = "ZIPSANITIZER_LEVEL_EXCEEDED";
   public static final String ZIPSANITIZER_FILES_SIZE_EXCEEDED = "ZIPSANITIZER_FILES_SIZE_EXCEEDED";
   public static final String ZIPSANITIZER_FILES_COUNT_EXCEEDED = "ZIPSANITIZER_FILES_COUNT_EXCEEDED";
   public static final String ZIPSANITIZER_ZIPSLIP_ATTACK = "ZIPSANITIZER_ZIPSLIP_ATTACK";
   public static final String ZIPSANITIZER_INVALID_FILE_EXTENSION = "ZIPSANITIZER_INVALID_FILE_EXTENSION";
   public static final String ZIPSANITIZER_INVALID_CONTENT_TYPE_FOUND = "ZIPSANITIZER_INVALID_CONTENT_TYPE_FOUND";
   public static final String ZIPSANITIZER_ZIP_DELETED = "ZIPSANITIZER_ZIP_DELETED";
   public static final String ZIPSANITIZER_UNSAFE_ZIP = "ZIPSANITIZER_UNSAFE_ZIP";
   public static final String ZIPSANITIZER_INVALID_ZIP = "ZIPSANITIZER_INVALID_ZIP";
   public static final String ZIPSANITIZER_UNSUPPORTED_ZIP = "ZIPSANITIZER_UNSUPPORTED_ZIP";
   public static final String ZIPSANITIZER_FILE_NOT_FOUND = "ZIPSANITIZER_FILE_NOT_FOUND";
   public static final String ZIPSANITIZER_ERROR = "ZIPSANITIZER_ERROR";
   public static final String URL_CONNECTION_FAILED = "URL_CONNECTION_FAILED";
   public static final String REQUEST_HEADER_NOT_FOUND = "REQUEST_HEADER_NOT_FOUND";
   public static final String COOKIE_NOT_FOUND = "COOKIE_NOT_FOUND";
   public static final String INPUTSTREAM_RULE_NOT_CONFIGURED = "INPUTSTREAM_RULE_NOT_CONFIGURED";
   public static final String PATTERN_MATCHER_TIMEDOUT = "PATTERN_MATCHER_TIMEDOUT";
   public static final String PATTERN_MATCHER_ITERATION_LIMIT_EXCEEDED = "PATTERN_MATCHER_ITERATION_LIMIT_EXCEEDED";
   public static final String INVALID_REQUEST_DISPATCH_PATH_URI = "INVALID_REQUEST_DISPATCH_PATH_URI";
   public static final String SENSITIVE_PARAM_NOT_ALLOWED_IN_QUERYSTRING = "SENSITIVE_PARAM_NOT_ALLOWED_IN_QUERYSTRING";
   public static final String BLACKLISTED_URL = "BLACKLISTED_URL";
   public static final String BLACKLISTED_IP = "BLACKLISTED_IP";
   public static final String UNSUPPORTED_IMAGE_FORMAT = "UNSUPPORTED_IMAGE_FORMAT";
   public static final String WEBHOOK_ACCESS_DENIED = "WEBHOOK_ACCESS_DENIED";
   public static final String UNABLE_TO_DECRYPT = "UNABLE_TO_DECRYPT";
   public static final String UNABLE_TO_ENCRYPT = "UNABLE_TO_ENCRYPT";
   public static final String PAYLOAD_ENCRYPTION_KEY_NOT_FOUND = "PAYLOAD_ENCRYPTION_KEY_NOT_FOUND";
   public static final String INVALID_PAYLOAD_ENCRYPTION_KEY = "INVALID_PAYLOAD_ENCRYPTION_KEY";
   public static final String PAYLOAD_ENCRYPTION_KEY_EXPIRED = "PAYLOAD_ENCRYPTION_KEY_EXPIRED";
   public static final String ENCRYPTION_PROTECTION_RULE_NOT_DEFINED = "ENCRYPTION_PROTECTION_RULE_NOT_DEFINED";
   public static final String INVALID_PAYLOAD_ENCRYPTION_REQUEST = "INVALID_PAYLOAD_ENCRYPTION_REQUEST";

   public IAMSecurityException() {
   }

   public IAMSecurityException(String errorCode) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode);
      this.errorsAsList.add(error);
      logger.log("INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO, "IAMSecurityException ErrorCode: {0}", errorCode);
   }

   public IAMSecurityException(String errorCode, String parameterName, ParameterRule parameterRule) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, parameterName, parameterRule);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0}, Parameter Name: {1}, Parameter Rule: {2}",
         new Object[]{errorCode, parameterName, parameterRule}
      );
   }

   IAMSecurityException(String errorCode, String requestURI, String remoteAddr, String referrer, List<String> fileFieldNames) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, requestURI, remoteAddr, referrer, fileFieldNames);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\" ",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer)}
      );
   }

   IAMSecurityException(String errorCode, String requestURI, String remoteAddr, String referrer, String fieldName, UploadFileRule fileRule) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, requestURI, remoteAddr, referrer, fieldName, fileRule);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", FieldName: \"{4}\", UploadFileRule: \"{5}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), fieldName, fileRule}
      );
   }

   IAMSecurityException(
      String errorCode,
      String requestURI,
      String remoteAddr,
      String referrer,
      String contentType,
      String fileName,
      long fileSize,
      String fieldName,
      UploadFileRule uploadFileRule
   ) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(
         errorCode, requestURI, remoteAddr, referrer, contentType, fileName, fileSize, fieldName, uploadFileRule
      );
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", Content-type: \"{4}\", Filename: \"{5}\", Filesize: \"{6}\" , FieldName : \"{7}\", UploadFileRule: \"{8}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), contentType, fileName, fileSize, fieldName, uploadFileRule}
      );
   }

   public void addIAMSecurityException(IAMSecurityException e) {
      this.errorsAsList.addAll(e.getErrorsList());
   }

   public IAMSecurityException(String errorCode, String requestURI, String remoteAddr, String referrer) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, requestURI, remoteAddr, referrer);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer)}
      );
   }

   public IAMSecurityException(String errorCode, String requestURI, String remoteAddr, String referrer, AccessInfo accessInfo, AccessInfoLock accessInfoLock) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, requestURI, remoteAddr, referrer, accessInfo, accessInfoLock);
      this.errorsAsList.add(error);
      if (accessInfoLock != null && accessInfoLock.cacheHitsAfterViolation > 0L) {
         logger.log(
            "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
            "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", [ {4}], [{5}], CacheHitsAfterViolation \"{6}\" .",
            new Object[]{
               errorCode,
               requestURI,
               remoteAddr,
               MaskUtil.getMaskedUrl(referrer),
               accessInfo.getThrottlesRule(),
               accessInfoLock.getViolatedThrottle(),
               accessInfoLock.cacheHitsAfterViolation
            }
         );
      } else {
         logger.log(
            "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
            "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", [ {4}], [{5}].",
            new Object[]{
               errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), accessInfo.getThrottlesRule(), accessInfoLock.getViolatedThrottle()
            }
         );
      }
   }

   public IAMSecurityException(String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, int noOfOccurance) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, requestURI, remoteAddr, referrer, parameterName, noOfOccurance);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", No Of Occurance: \"{5}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName, noOfOccurance}
      );
   }

   public IAMSecurityException(String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, requestURI, remoteAddr, referrer, parameterName);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName}
      );
   }

   public IAMSecurityException(String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, String paramValue) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, requestURI, remoteAddr, referrer, parameterName, paramValue);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", ParameterValue: \"{5}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName, paramValue}
      );
   }

   public IAMSecurityException(
      String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, String paramValue, String embedParam
   ) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(
         errorCode, requestURI, remoteAddr, referrer, parameterName, paramValue, embedParam
      );
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", ParameterValue: \"{5}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName, paramValue}
      );
   }

   public IAMSecurityException(
      String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, int noOfOccurance, ParameterRule parameterRule
   ) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(
         errorCode, requestURI, remoteAddr, referrer, parameterName, noOfOccurance, parameterRule
      );
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", No Of Occurance: \"{5}\", Parameter Rule: \"{6}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName, noOfOccurance, parameterRule}
      );
   }

   public IAMSecurityException(String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, ParameterRule parameterRule) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, requestURI, remoteAddr, referrer, parameterName, parameterRule);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", Parameter Rule: \"{5}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName, parameterRule}
      );
   }

   public IAMSecurityException(
      String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, String paramValue, ParameterRule parameterRule
   ) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(
         errorCode, requestURI, remoteAddr, referrer, parameterName, paramValue, parameterRule
      );
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", ParameterValue: \"{5}\", Parameter Rule: \"{6}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName, paramValue, parameterRule}
      );
   }

   public IAMSecurityException(
      String errorCode,
      String requestURI,
      String remoteAddr,
      String referrer,
      String parameterName,
      String paramValue,
      String embedParam,
      ParameterRule parameterRule
   ) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(
         errorCode, requestURI, remoteAddr, referrer, parameterName, paramValue, embedParam, parameterRule
      );
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", ParameterValue: \"{5}\", Parameter Rule: \"{6}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName, paramValue, parameterRule}
      );
   }

   public IAMSecurityException(
      String errorCode,
      String requestURI,
      String remoteAddr,
      String referrer,
      String parameterName,
      String paramValue,
      String embedParam,
      ParameterRule parameterRule,
      ParameterRule embedParameterRule
   ) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(
         errorCode, requestURI, remoteAddr, referrer, parameterName, paramValue, embedParam, parameterRule, embedParameterRule
      );
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", ParameterValue: \"{5}\", Parameter Rule: \"{6}\",Embed Parameter Rule: \"{7}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName, paramValue, parameterRule, embedParameterRule}
      );
   }

   public IAMSecurityException(String errorCode, String xmlErrorMessage, int xmlErrorLineNumber, int xmlErrorColumnNumber) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, xmlErrorMessage, xmlErrorLineNumber, xmlErrorColumnNumber);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0}, XML Error Message: \"{1}\", Line Number: \"{2}\", Column Number: \"{3}\"",
         new Object[]{errorCode, xmlErrorMessage, xmlErrorLineNumber, xmlErrorColumnNumber}
      );
   }

   public IAMSecurityException(
      String errorCode,
      String requestURI,
      String remoteAddr,
      String referrer,
      String parameterName,
      ParameterRule parameterRule,
      String xmlErrorMessage,
      int xmlErrorLineNumber,
      int xmlErrorColumnNumber
   ) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(
         errorCode, requestURI, remoteAddr, referrer, parameterName, parameterRule, xmlErrorMessage, xmlErrorLineNumber, xmlErrorColumnNumber
      );
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", Parameter Rule: \"{5}\",  XML Error Message: \"{6}\", Line Number: \"{7}\", Column Number: \"{8}\"",
         new Object[]{
            errorCode,
            requestURI,
            remoteAddr,
            MaskUtil.getMaskedUrl(referrer),
            parameterName,
            parameterRule,
            xmlErrorMessage,
            xmlErrorLineNumber,
            xmlErrorColumnNumber
         }
      );
   }

   public IAMSecurityException(
      String errorCode,
      String requestURI,
      String remoteAddr,
      String referrer,
      String parameterName,
      SecurityUtil.SENSITIVE_PARAM_TYPE paramType,
      ParameterRule paramRule
   ) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(
         errorCode, requestURI, remoteAddr, referrer, parameterName, paramType, paramRule
      );
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\", ParameterName: \"{4}\", ParamType : \"{5}\", ParameterRule: \"{6}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer), parameterName, paramType, paramRule}
      );
   }

   public IAMSecurityException(String errorCode, String requestURI, String remoteAddr, String referrer, Window window) {
      super(errorCode);
      IAMSecurityException.ErrorInfo error = new IAMSecurityException.ErrorInfo(errorCode, requestURI, remoteAddr, referrer, window);
      this.errorsAsList.add(error);
      logger.log(
         "INVALID_TICKET".equals(errorCode) ? Level.FINE : Level.INFO,
         "IAMSecurityException ErrorCode: {0},  RequestURI: \"{1}\", RemoteAddr: \"{2}\", Referrer: \"{3}\"",
         new Object[]{errorCode, requestURI, remoteAddr, MaskUtil.getMaskedUrl(referrer)}
      );
   }

   public ArrayList<IAMSecurityException.ErrorInfo> getErrorsList() {
      return this.errorsAsList;
   }

   public IAMSecurityException.ErrorInfo getErrorInfo() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0) : null;
   }

   public List<String> getErrorCodes() {
      List<String> errorCodes = new ArrayList<>(this.errorsAsList.size());

      for (IAMSecurityException.ErrorInfo errorInfo : this.errorsAsList) {
         errorCodes.add(errorInfo.getErrorCode());
      }

      return errorCodes;
   }

   public List<String> getFileFieldNames() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getFileFieldNames() : null;
   }

   public String getErrorCode() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getErrorCode() : null;
   }

   public List<JSONObject> getJsonExceptionTrace() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getJsonExceptionTraceList() : null;
   }

   public void setJsonExceptionTrace(List<JSONObject> jsonExceptionTraceList) {
      if (this.errorsAsList.size() > 0) {
         this.errorsAsList.get(0).setJsonExceptionTraceList(jsonExceptionTraceList);
      }
   }

   public void setJsonExceptionList(List<IAMSecurityException.ErrorInfo> jsonExceptionList) {
      if (this.errorsAsList.size() > 0 && jsonExceptionList != null && jsonExceptionList.size() > 0) {
         this.errorsAsList.get(0).setJsonExceptionList(jsonExceptionList);
      }
   }

   public List<IAMSecurityException.ErrorInfo> getJsonExceptionList() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getJsonExceptionList() : null;
   }

   public String getUri() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getUri() : null;
   }

   public String getRemoteAddr() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getRemoteAddr() : null;
   }

   public String getRemoteHost() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getRemoteAddr() : null;
   }

   public String getReferrer() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getReferrer() : null;
   }

   public String getEmbedParameterName() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getEmbedParameterName() : null;
   }

   public String getParameterName() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getParameterName() : null;
   }

   public ParameterRule getParameterRule() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getParameterRule() : null;
   }

   public int getNoOfOccurance() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getNoOfOccurance() : -1;
   }

   public String getParameterValue() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getParameterValue() : null;
   }

   public ParameterRule getEmbedParameterRule() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getEmbedParameterRule() : null;
   }

   public UploadFileRule getUploadFileRule() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getUploadFileRule() : null;
   }

   public long getFileSize() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getFileSize() : -1L;
   }

   public String getFieldName() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getFieldName() : null;
   }

   public String getFileName() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getFileName() : null;
   }

   public String getContentType() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getContentType() : null;
   }

   public AccessInfo getURLAccessInfo() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getAccessInfo() : null;
   }

   public String getXMLErrorMessage() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getXMLErrorMessage() : "";
   }

   public int getXMLErrorLineNumber() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getXMLErrorLineNumber() : -1;
   }

   public int getXMLErrorColumnNumber() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getXMLErrorColumnNumber() : -1;
   }

   public AccessInfo getAccessInfo() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getAccessInfo() : null;
   }

   public AccessInfoLock getAccessInfoLock() {
      return this.errorsAsList.size() > 0 ? this.errorsAsList.get(0).getAccessInfoLock() : null;
   }

   public String getHipDigest() {
      AccessInfo accessInfo = null;
      Window window = null;
      if (this.errorsAsList.size() > 0) {
         if ((accessInfo = this.errorsAsList.get(0).getAccessInfo()) != null) {
            return ((RollingWindowAccessInfoLock)accessInfo.getLock()).getHipDigest();
         }

         if ((window = this.errorsAsList.get(0).getWindow()) != null) {
            return ((AgentRollingWindowHipLock)window).getHipDigest();
         }
      }

      return null;
   }

   static {
      anomalous_Error_Codes = new ArrayList<>();
      anomalous_Error_Codes.add("INVALID_TICKET");
      anomalous_Error_Codes.add("INVALID_ISCTICKET");
      anomalous_Error_Codes.add("INVALID_SCOPE");
      anomalous_Error_Codes.add("INVALID_OAUTHTOKEN");
      anomalous_Error_Codes.add("INVALID_OAUTHSCOPE");
   }

   public static class ErrorInfo {
      private String errorCode = null;
      private String uri = null;
      private String remoteAddr = null;
      private String referrer = null;
      private String parameterName = null;
      private int noOfOccurance = 0;
      private String parameterValue;
      private String contentType = null;
      private long fileSize = -1L;
      private String fileName = null;
      private String fieldName = null;
      private String embedParameterName = null;
      private ParameterRule parameterRule = null;
      private ParameterRule embedParameterRule = null;
      private AccessInfo accessInfo = null;
      private AccessInfoLock accessInfoLock = null;
      private UploadFileRule uploadFileRule = null;
      private int xmlErrorLineNumber = -1;
      private int xmlErrorColumnNumber = -1;
      private String xmlErrorMessage = null;
      private List<JSONObject> jsonExceptionTraceList = null;
      private List<IAMSecurityException.ErrorInfo> jsonExceptionList = null;
      private List<String> fileFieldNames = null;
      private Window window = null;
      private SecurityUtil.SENSITIVE_PARAM_TYPE paramType;

      public ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer) {
         this.errorCode = errorCode;
         this.uri = requestURI;
         this.remoteAddr = remoteAddr;
         this.referrer = referrer;
      }

      public ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer, AccessInfo resourceAccessInfo, AccessInfoLock accessInfoLock) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.accessInfo = resourceAccessInfo;
         this.accessInfoLock = accessInfoLock;
      }

      public ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, int noOfOccurance) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.parameterName = parameterName;
         this.noOfOccurance = noOfOccurance;
      }

      public ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.parameterName = parameterName;
      }

      public ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, String paramValue) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.parameterName = parameterName;
         this.parameterValue = paramValue;
      }

      public ErrorInfo(String errorCode) {
         this.errorCode = errorCode;
      }

      public ErrorInfo(String errorCode, String parameterName, ParameterRule parameterRule) {
         this(errorCode);
         this.parameterName = parameterName;
         this.parameterRule = parameterRule;
      }

      private ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer, List<String> fileFieldNames) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.fileFieldNames = fileFieldNames;
      }

      private ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer, String fieldName, UploadFileRule fileRule) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.fieldName = fieldName;
         this.uploadFileRule = fileRule;
      }

      private ErrorInfo(
         String errorCode,
         String requestURI,
         String remoteAddr,
         String referrer,
         String contentType,
         String fileName,
         long fileSize,
         String fieldName,
         UploadFileRule fileRule
      ) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.contentType = contentType;
         this.fileSize = fileSize;
         this.fileName = fileName;
         this.fieldName = fieldName;
         this.uploadFileRule = fileRule;
      }

      public ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, String paramValue, String embedParam) {
         this(errorCode, requestURI, remoteAddr, referrer, parameterName, paramValue);
         this.embedParameterName = embedParam;
      }

      public ErrorInfo(
         String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, int noOfOccurance, ParameterRule paramRule
      ) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.parameterName = parameterName;
         this.noOfOccurance = noOfOccurance;
         this.parameterRule = paramRule;
      }

      public ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, ParameterRule paramRule) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.parameterName = parameterName;
         this.parameterRule = paramRule;
      }

      public ErrorInfo(
         String errorCode, String requestURI, String remoteAddr, String referrer, String parameterName, String paramValue, ParameterRule paramRule
      ) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.parameterName = parameterName;
         this.parameterValue = paramValue;
         this.parameterRule = paramRule;
      }

      public ErrorInfo(
         String errorCode,
         String requestURI,
         String remoteAddr,
         String referrer,
         String parameterName,
         String paramValue,
         String embedParam,
         ParameterRule parameterRule
      ) {
         this(errorCode, requestURI, remoteAddr, referrer, parameterName, paramValue, parameterRule);
         this.embedParameterName = embedParam;
      }

      public ErrorInfo(
         String errorCode,
         String requestURI,
         String remoteAddr,
         String referrer,
         String parameterName,
         String paramValue,
         String embedParam,
         ParameterRule parameterRule,
         ParameterRule embedParameterRule
      ) {
         this(errorCode, requestURI, remoteAddr, referrer, parameterName, paramValue, embedParam, parameterRule);
         this.embedParameterRule = embedParameterRule;
      }

      public ErrorInfo(String errorCode, String xmlErrorMessage, int tempxmlErrorLineNumber, int tempxmlErrorColumnNumber) {
         this(errorCode);
         this.xmlErrorMessage = xmlErrorMessage;
         this.xmlErrorLineNumber = tempxmlErrorLineNumber;
         this.xmlErrorColumnNumber = tempxmlErrorColumnNumber;
      }

      public ErrorInfo(
         String errorCode,
         String requestURI,
         String remoteAddr,
         String referrer,
         String parameterName,
         ParameterRule paramRule,
         String xmlErrorMessage,
         int tempxmlErrorLineNumber,
         int tempxmlErrorColumnNumber
      ) {
         this(errorCode, requestURI, remoteAddr, referrer, parameterName, paramRule);
         this.xmlErrorMessage = xmlErrorMessage;
         this.xmlErrorLineNumber = tempxmlErrorLineNumber;
         this.xmlErrorColumnNumber = tempxmlErrorColumnNumber;
      }

      public ErrorInfo(
         String errorCode,
         String requestURI,
         String remoteAddr,
         String referrer,
         String parameterName,
         SecurityUtil.SENSITIVE_PARAM_TYPE paramType,
         ParameterRule paramRule
      ) {
         this(errorCode, requestURI, remoteAddr, referrer, parameterName, paramRule);
         this.paramType = paramType;
      }

      public ErrorInfo(String errorCode, String requestURI, String remoteAddr, String referrer, Window window) {
         this(errorCode, requestURI, remoteAddr, referrer);
         this.window = window;
      }

      public void setUploadFileRule(UploadFileRule uploadFileRule) {
         this.uploadFileRule = uploadFileRule;
      }

      public UploadFileRule getUploadFileRule() {
         return this.uploadFileRule;
      }

      public List<String> getFileFieldNames() {
         return this.fileFieldNames;
      }

      public void setEmbedParameterRule(ParameterRule embedParamRule) {
         this.embedParameterRule = embedParamRule;
      }

      public ParameterRule getEmbedParameterRule() {
         return this.embedParameterRule;
      }

      public void setJsonExceptionTraceList(List<JSONObject> jsonExceptionTraceList) {
         this.jsonExceptionTraceList = jsonExceptionTraceList;
      }

      public List<JSONObject> getJsonExceptionTraceList() {
         return this.jsonExceptionTraceList;
      }

      public void setJsonExceptionList(List<IAMSecurityException.ErrorInfo> jsonExceptionList) {
         this.jsonExceptionList = jsonExceptionList;
      }

      public List<IAMSecurityException.ErrorInfo> getJsonExceptionList() {
         return this.jsonExceptionList;
      }

      public void setFileSize(long fileSize) {
         this.fileSize = fileSize;
      }

      public AccessInfo getAccessInfo() {
         return this.accessInfo;
      }

      public AccessInfoLock getAccessInfoLock() {
         return this.accessInfoLock;
      }

      public String getHipDigest() {
         return this.accessInfo == null ? null : ((RollingWindowAccessInfoLock)this.accessInfo.getLock()).getHipDigest();
      }

      public void setAccessInfo(AccessInfo accessInfo) {
         this.accessInfo = accessInfo;
      }

      public void setParameterRule(ParameterRule paramRule) {
         this.parameterRule = paramRule;
      }

      public ParameterRule getParameterRule() {
         return this.parameterRule;
      }

      public String getErrorCode() {
         return this.errorCode;
      }

      public void setErrorCode(String errorCode) {
         this.errorCode = errorCode;
      }

      public String getUri() {
         return this.uri;
      }

      public void setUri(String uri) {
         this.uri = uri;
      }

      public String getRemoteHost() {
         return this.remoteAddr;
      }

      public String getRemoteAddr() {
         return this.remoteAddr;
      }

      public void setRemoteAddr(String remoteAddr) {
         this.remoteAddr = remoteAddr;
      }

      public String getReferrer() {
         return this.referrer;
      }

      public void setReferrer(String referrer) {
         this.referrer = referrer;
      }

      public String getEmbedParameterName() {
         return this.embedParameterName;
      }

      public void setEmbedParameterName(String embedParam) {
         this.embedParameterName = embedParam;
      }

      public String getParameterName() {
         return this.parameterName;
      }

      public void setParameterName(String parameterName) {
         this.parameterName = parameterName;
      }

      public int getNoOfOccurance() {
         return this.noOfOccurance;
      }

      public void setNoOfOccurance(int noOfOccurance) {
         this.noOfOccurance = noOfOccurance;
      }

      public String getParameterValue() {
         return this.parameterValue;
      }

      public void setParameterValue(String parameterValue) {
         this.parameterValue = parameterValue;
      }

      public String getContentType() {
         return this.contentType;
      }

      public long getFileSize() {
         return this.fileSize;
      }

      public String getFileName() {
         return this.fileName;
      }

      public String getFieldName() {
         return this.fieldName;
      }

      public String getXMLErrorMessage() {
         return this.xmlErrorMessage;
      }

      public int getXMLErrorLineNumber() {
         return this.xmlErrorLineNumber;
      }

      public int getXMLErrorColumnNumber() {
         return this.xmlErrorColumnNumber;
      }

      public Window getWindow() {
         return this.window;
      }
   }
}
