package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;

public class HttpResponseValidator extends ValueValidator {
   private HttpResponseDefinition responseDefinition;

   public HttpResponseValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof HttpResponseDefinition) {
         this.responseDefinition = (HttpResponseDefinition)this.input;
      }
   }

   public HttpResponseDefinition getParsedObject() throws ParseException {
      if (this.responseDefinition == null) {
         this.parse();
      }

      return this.responseDefinition;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
