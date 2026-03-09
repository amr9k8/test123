package com.zoho.waf.old.validator;

import com.zoho.waf.util.error.ErrorCode;

public enum ValidatorErrorCode implements ErrorCode {
   ERROR_VALIDATOR_NOT_FOUND,
   ERROR_INPUT_LENGTH_MAX(400, "{0} maximum length criteria max-len=\"{1}\" not matched with input length = \"{2}\""),
   ERROR_INPUT_LENGTH_MIN(400, "{0} minimum length criteria min-len=\"{1}\" not matched with input length = \"{2}\""),
   ERROR_INPUT_OCCURRENCE_MIN(400, "{0} minimum occurence criteria min-occurrence=\"{1}\" not matched with input occurrence = \"{2}\""),
   ERROR_INPUT_OCCURRENCE_MAX(400, "{0} maximum occurence criteria max-occurrence=\"{1}\" not matched with input occurrence = \"{2}\""),
   ERROR_INPUT_LIMIT_MAX(400, "limit criteria limit=\"{0}\" not matched with input limit = \"{1}\""),
   ERROR_INPUT_INVALID_VALUE_NOT_ALLOWED(400, "\"{0}\" as a value is not allowed for the rule \"{1}\""),
   ERROR_INPUT_NOT_ALLOWED(400, "value \"{0}\" not allowed \"{1}\""),
   ERROR_INPUT_TRUSTED_IPS_ACCESS_ONLY,
   ERROR_INPUT_INTERNAL_IP_ACCESS_ONLY,
   ERROR_INPUT_INTERNAL_OR_TRUSTED_IP_ACCESS_ONLY,
   ERROR_INPUTSTREAM(400, "{0}"),
   ERROR_INPUT_PATTERN_NOT_MATCHED(400, "value \"{0}\" not matched with pattern"),
   ERROR_INPUT_NUMBER_INVALID(400, "passed value =\"{0}\" not type of {1}"),
   ERROR_INPUT_OUTOFRANGE(400, "value \"{0}\" out of range \"{1}\""),
   ERROR_INPUT_TYPE_NOT_MATCHED(400, "passed value =\"{0}\" not a matched with type value {1}"),
   ERROR_INPUT_PARSE(400, "passed value =\"{0}\" unable to parse with type - {1}"),
   ERROR_INPUT_FILE_NOT_FOUND,
   ERROR_INPUT_FILE_VALIDATION,
   ERROR_INPUT_FILE_NAME_VALIDATION_EXCEPTION(400, "file name \"{0}\" not matched with rule"),
   ERROR_INPUT_FILE_CONTENT_VALIDATION_EXCEPTION,
   ERROR_INPUT_FILE_MEDIATIYPE_VALIDATION_EXCEPTION,
   ERROR_INPUT_NUMBER_UNKNOWN_TYPE(400, "Type \"{0}\" not allowed"),
   ERROR_INPUT_JSON_VALIDATION,
   ERROR_INPUT_JSON_EXTRAKEY_NOT_ALLOWED(400, "Unconfigured JSONkey \"{0}\" not allowed"),
   ERROR_INPUT_JSON_KEY_NOT_ALLOWED(400, "JSONkey \"{0}\" not matched with Rule"),
   ERROR_INPUT_JSON_ARRAYSIZE_OUTOFRANGE(400, "JSONArray Size \"{0}\" out of range"),
   ERROR_INPUT_JSON_INDEX_RULE_NOT_FOUND(400, "Rule not found for the index \"{0}\""),
   ERROR_INPUT_VALIDATION(400, "The value : {0} is not matched with  rule : {1} in the component : {2}  "),
   ERROR_INPUT_CSV_HEADER_NOT_ALLOWED(400, "CSV header \"{0}\" not matched with Rule"),
   ERROR_INPUT_CSV_COLUMNS_NOT_MATHCED,
   ERROR_INPUT_CSV_DATA_IS_EMPTY,
   ERROR_INPUT_FILE_STREAM_ERROR;

   static final String GENERAL_MESSAGE = "Bad Request";
   private int statusCode;
   private String message;
   private String localizedMessage;

   private ValidatorErrorCode() {
      this.statusCode = 400;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private ValidatorErrorCode(int statusCode) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private ValidatorErrorCode(int statusCode, String message) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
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
   private static ValidatorErrorCode[] $values() {
      return new ValidatorErrorCode[]{
         ERROR_VALIDATOR_NOT_FOUND,
         ERROR_INPUT_LENGTH_MAX,
         ERROR_INPUT_LENGTH_MIN,
         ERROR_INPUT_OCCURRENCE_MIN,
         ERROR_INPUT_OCCURRENCE_MAX,
         ERROR_INPUT_LIMIT_MAX,
         ERROR_INPUT_INVALID_VALUE_NOT_ALLOWED,
         ERROR_INPUT_NOT_ALLOWED,
         ERROR_INPUT_TRUSTED_IPS_ACCESS_ONLY,
         ERROR_INPUT_INTERNAL_IP_ACCESS_ONLY,
         ERROR_INPUT_INTERNAL_OR_TRUSTED_IP_ACCESS_ONLY,
         ERROR_INPUTSTREAM,
         ERROR_INPUT_PATTERN_NOT_MATCHED,
         ERROR_INPUT_NUMBER_INVALID,
         ERROR_INPUT_OUTOFRANGE,
         ERROR_INPUT_TYPE_NOT_MATCHED,
         ERROR_INPUT_PARSE,
         ERROR_INPUT_FILE_NOT_FOUND,
         ERROR_INPUT_FILE_VALIDATION,
         ERROR_INPUT_FILE_NAME_VALIDATION_EXCEPTION,
         ERROR_INPUT_FILE_CONTENT_VALIDATION_EXCEPTION,
         ERROR_INPUT_FILE_MEDIATIYPE_VALIDATION_EXCEPTION,
         ERROR_INPUT_NUMBER_UNKNOWN_TYPE,
         ERROR_INPUT_JSON_VALIDATION,
         ERROR_INPUT_JSON_EXTRAKEY_NOT_ALLOWED,
         ERROR_INPUT_JSON_KEY_NOT_ALLOWED,
         ERROR_INPUT_JSON_ARRAYSIZE_OUTOFRANGE,
         ERROR_INPUT_JSON_INDEX_RULE_NOT_FOUND,
         ERROR_INPUT_VALIDATION,
         ERROR_INPUT_CSV_HEADER_NOT_ALLOWED,
         ERROR_INPUT_CSV_COLUMNS_NOT_MATHCED,
         ERROR_INPUT_CSV_DATA_IS_EMPTY,
         ERROR_INPUT_FILE_STREAM_ERROR
      };
   }
}
