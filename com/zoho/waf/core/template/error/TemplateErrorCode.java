package com.zoho.waf.core.template.error;

import com.zoho.waf.util.error.ErrorCode;

public enum TemplateErrorCode implements ErrorCode {
   HOMOGENOUS_ARRAY_RULE_INITIALIZATION_FAILED,
   VALUE_RULE_INITIALIZATION_FAILED,
   TEMPLATE_SIZE_NEEDED,
   TEMPLATE_COMPONENT_INITIALIZATION_FAILED,
   INVALID_TEMPLATE_TYPE;

   private final int statusCode = 400;
   private final String message;
   private final String localizedMessage = this.name();

   private TemplateErrorCode() {
      this.message = this.name();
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
   private static TemplateErrorCode[] $values() {
      return new TemplateErrorCode[]{
         HOMOGENOUS_ARRAY_RULE_INITIALIZATION_FAILED,
         VALUE_RULE_INITIALIZATION_FAILED,
         TEMPLATE_SIZE_NEEDED,
         TEMPLATE_COMPONENT_INITIALIZATION_FAILED,
         INVALID_TEMPLATE_TYPE
      };
   }
}
