package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.ZLogsBaseDefinition;

public class ZLogsBaseValidator extends ValueValidator {
   private ZLogsBaseDefinition requestDefinition;

   public ZLogsBaseValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof ZLogsBaseDefinition) {
         this.requestDefinition = (ZLogsBaseDefinition)this.input;
      }
   }

   public ZLogsBaseDefinition getParsedObject() throws ParseException {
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
