package com.zoho.waf.old.rule.policy;

import com.zoho.waf.util.error.ErrorCode;

public enum WAFPolicyErrorCode implements ErrorCode {
   ERROR_POLICY_HTMLPOLICY_NOT_FOUND,
   ERROR_POLICY_CONFIGURATION_NAME_IS_NULL,
   ERROR_POLICY_FILE_NAME_STANDARD_VIOLATION,
   ERROR_HTTPPOLICY_PROTOCOL_NOT_SUPPORTED,
   ERROR_POLICY_INVALID,
   ERROR_POLICY_CONFIGURATION_IS_ALREADY_FOUND(500, "Configuration {0} already exists "),
   ERROR_POLICY_REGEXP_NAME_IS_NULL(500, "Regex name is null "),
   ERROR_POLICY_REGEXP_IS_ALREADY_FOUND(500, "Regex name - {0} already exists "),
   ERROR_POLICY_NAME_IS_ALREADY_FOUND,
   ERROR_POLICY_JSONOBJECT_RULE_IS_ALREADY_FOUND(500, "JSONObject rule with primaryKey - {0} already exists "),
   ERROR_POLICY_NOT_SUPPORTED(500, "Policy type \"{0}\" not supported  ");

   static final String GENERAL_MESSAGE = "Bad Request";
   private int statusCode;
   private String message;
   private String localizedMessage;

   private WAFPolicyErrorCode() {
      this.statusCode = 400;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private WAFPolicyErrorCode(int statusCode) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
   }

   private WAFPolicyErrorCode(int statuscode, String message) {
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
      return this.localizedMessage;
   }

   // $VF: synthetic method
   private static WAFPolicyErrorCode[] $values() {
      return new WAFPolicyErrorCode[]{
         ERROR_POLICY_HTMLPOLICY_NOT_FOUND,
         ERROR_POLICY_CONFIGURATION_NAME_IS_NULL,
         ERROR_POLICY_FILE_NAME_STANDARD_VIOLATION,
         ERROR_HTTPPOLICY_PROTOCOL_NOT_SUPPORTED,
         ERROR_POLICY_INVALID,
         ERROR_POLICY_CONFIGURATION_IS_ALREADY_FOUND,
         ERROR_POLICY_REGEXP_NAME_IS_NULL,
         ERROR_POLICY_REGEXP_IS_ALREADY_FOUND,
         ERROR_POLICY_NAME_IS_ALREADY_FOUND,
         ERROR_POLICY_JSONOBJECT_RULE_IS_ALREADY_FOUND,
         ERROR_POLICY_NOT_SUPPORTED
      };
   }
}
