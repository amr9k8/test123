package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.FormDataDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;

public class FormDataValidator extends ValueValidator {
   private FormDataDefinition formDataDefinition;

   public FormDataValidator(ValueRule rule, Object input) {
      super(rule, input);
      this.formDataDefinition = (FormDataDefinition)input;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof FormDataDefinition) {
         this.formDataDefinition = (FormDataDefinition)this.input;
      }
   }

   public FormDataDefinition getParsedObject() throws ParseException {
      if (this.formDataDefinition != null) {
         this.parse();
      }

      return this.formDataDefinition;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
