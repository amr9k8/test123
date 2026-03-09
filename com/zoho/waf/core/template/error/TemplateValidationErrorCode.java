package com.zoho.waf.core.template.error;

import com.zoho.waf.util.error.ErrorCode;

public enum TemplateValidationErrorCode implements ErrorCode {
   TEMPLATE_MISSING_MANDATOR_KEY,
   TEMPLATE_EXTRA_KEY,
   TEMPLATE_COMPONENT_INVALID_VALUE,
   TEMPLATE_EXTRA_VALUE_FOUND,
   TEMPLATE_COMPONENT_VALUE_PARSING_FAILED;

   private final int statusCode = 400;
   private final String message;
   private final String localizedMessage = this.name();

   private TemplateValidationErrorCode() {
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
   private static TemplateValidationErrorCode[] $values() {
      return new TemplateValidationErrorCode[]{
         TEMPLATE_MISSING_MANDATOR_KEY,
         TEMPLATE_EXTRA_KEY,
         TEMPLATE_COMPONENT_INVALID_VALUE,
         TEMPLATE_EXTRA_VALUE_FOUND,
         TEMPLATE_COMPONENT_VALUE_PARSING_FAILED
      };
   }
}
