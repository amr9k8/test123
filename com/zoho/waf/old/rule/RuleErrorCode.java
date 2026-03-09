package com.zoho.waf.old.rule;

import com.zoho.waf.util.error.ErrorCode;

public enum RuleErrorCode implements ErrorCode {
   ERROR_RULE_FILE_NAME_RULE_NOT_FOUND(400, "File NameRule for field \"{0}\" not found in configuration"),
   ERROR_RULE_FILE_CONTENT_RULE_NOT_FOUND(400, "File ContentRule for field \"{0}\" not found in configuration"),
   ERROR_RULE_FILE_MEDIATYPE_RULE_NOT_FOUND(400, "File MediaType for field \"{0}\" not found in configuration"),
   ERROR_POLICY_NOT_FOUND(400, "Policy \"{0}\" not found in configuration"),
   ERROR_RULE_FILE_RULE_NOT_FOUND(400, "File Configuration for field \"{0}\" not found in configuration"),
   ERROR_RULE_JSON_ARRAY_RULE_NOT_FOUND,
   ERROR_RULE_JSON_OBJECT_RULE_NOT_FOUND,
   ERROR_RULE_CSV_RULE_NOT_FOUND;

   static final String GENERAL_MESSAGE = "Bad Request";
   private int statusCode;
   private String message;
   private String localizedMessage;

   private RuleErrorCode() {
      this.statusCode = 400;
      this.localizedMessage = this.name();
      this.message = "Bad Request";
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
         ERROR_POLICY_NOT_FOUND,
         ERROR_RULE_FILE_RULE_NOT_FOUND,
         ERROR_RULE_JSON_ARRAY_RULE_NOT_FOUND,
         ERROR_RULE_JSON_OBJECT_RULE_NOT_FOUND,
         ERROR_RULE_CSV_RULE_NOT_FOUND
      };
   }
}
