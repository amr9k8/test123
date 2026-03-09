package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;

public class HttpRequestValidator extends ValueValidator {
   private HttpRequestDefinition requestDefinition;

   public HttpRequestValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof HttpRequestDefinition) {
         this.requestDefinition = (HttpRequestDefinition)this.input;
      }
   }

   public HttpRequestDefinition getParsedObject() throws ParseException {
      if (this.requestDefinition == null) {
         this.parse();
      }

      return this.requestDefinition;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
