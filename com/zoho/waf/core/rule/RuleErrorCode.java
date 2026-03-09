package com.zoho.waf.core.rule;

import com.zoho.waf.util.error.ErrorCode;

public enum RuleErrorCode implements ErrorCode {
   ERROR_RULE_FILE_NAME_RULE_NOT_FOUND(400, "File NameRule for field \"{0}\" not found in configuration"),
   ERROR_RULE_FILE_CONTENT_RULE_NOT_FOUND(400, "File ContentRule for field \"{0}\" not found in configuration"),
   ERROR_RULE_FILE_MEDIATYPE_RULE_NOT_FOUND(400, "File MediaType for field \"{0}\" not found in configuration"),
   ERROR_RULE_FILE_RULE_NOT_FOUND(400, "File Configuration for disk file \"{0}\" not found in configuration"),
   ERROR_RULE_JSON_ARRAY_RULE_NOT_FOUND,
   ERROR_RULE_JSON_OBJECT_RULE_NOT_FOUND,
   ERROR_RULE_NUMERIC_TYPE_INVALID(400, "Type \"{0}\" must be from one of number types \"{1}\""),
   ERROR_POLICY_NOT_FOUND(400, "Policy \"{0}\" not found in configuration"),
   ERROR_RULE_EXPRESSION_INVALID(400, "Invalid rule expression"),
   ERROR_LEARNING_NOT_ALLOWED(400, "Learning not allowed for component/property \"{0}\""),
   RULE_INITIALIZATION_FAILED,
   INVALID_RULE,
   INVALID_RULE_OPERATOR,
   INVALID_RULE_TYPE,
   INVALID_JAVA_SOURCE_TYPE,
   RULE_ENGINE_MANAGER_INITIALIZATION_FAILED,
   INVALID_TRANSFORMER_TYPE,
   INVALID_ACTION_TYPE,
   ACTION_INITIALIZATION_FAILED,
   RULE_ENGINE_MANAGER_ALREADY_INITIALIZED,
   INVALID_RULE_REFERENCE,
   INVALID_RULE_REFERENCE_FORMATE,
   ERROR_VALIDATOR_NOT_FOUND,
   VALIDATOR_INITIALIZATION_FAILED,
   TEMPLATE_VALIDATOR_NOT_FOUND,
   ERROR_RULE_IP_CONFIGURATION_NOT_FOUND,
   ERROR_IP_GROUP_NOT_FOUND,
   PARSE_FAILED,
   INVALID_ATTACK_META,
   INVALID_ATTACK_PROTECTION;

   static final String GENERAL_MESSAGE = "Bad Request";
   private int statusCode;
   private String message;
   private String localizedMessage;

   private RuleErrorCode() {
      this.statusCode = 400;
      this.localizedMessage = this.name();
      this.message = this.name();
   }

   private RuleErrorCode(int statusCode) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private RuleErrorCode(int statuscode, String message) {
      this.statusCode = statuscode;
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
      return this.message;
   }

   // $VF: synthetic method
   private static RuleErrorCode[] $values() {
      return new RuleErrorCode[]{
         ERROR_RULE_FILE_NAME_RULE_NOT_FOUND,
         ERROR_RULE_FILE_CONTENT_RULE_NOT_FOUND,
         ERROR_RULE_FILE_MEDIATYPE_RULE_NOT_FOUND,
         ERROR_RULE_FILE_RULE_NOT_FOUND,
         ERROR_RULE_JSON_ARRAY_RULE_NOT_FOUND,
         ERROR_RULE_JSON_OBJECT_RULE_NOT_FOUND,
         ERROR_RULE_NUMERIC_TYPE_INVALID,
         ERROR_POLICY_NOT_FOUND,
         ERROR_RULE_EXPRESSION_INVALID,
         ERROR_LEARNING_NOT_ALLOWED,
         RULE_INITIALIZATION_FAILED,
         INVALID_RULE,
         INVALID_RULE_OPERATOR,
         INVALID_RULE_TYPE,
         INVALID_JAVA_SOURCE_TYPE,
         RULE_ENGINE_MANAGER_INITIALIZATION_FAILED,
         INVALID_TRANSFORMER_TYPE,
         INVALID_ACTION_TYPE,
         ACTION_INITIALIZATION_FAILED,
         RULE_ENGINE_MANAGER_ALREADY_INITIALIZED,
         INVALID_RULE_REFERENCE,
         INVALID_RULE_REFERENCE_FORMATE,
         ERROR_VALIDATOR_NOT_FOUND,
         VALIDATOR_INITIALIZATION_FAILED,
         TEMPLATE_VALIDATOR_NOT_FOUND,
         ERROR_RULE_IP_CONFIGURATION_NOT_FOUND,
         ERROR_IP_GROUP_NOT_FOUND,
         PARSE_FAILED,
         INVALID_ATTACK_META,
         INVALID_ATTACK_PROTECTION
      };
   }
}
