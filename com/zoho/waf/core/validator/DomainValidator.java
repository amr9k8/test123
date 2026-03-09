package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.Parser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.Domain;
import com.zoho.waf.core.type.def.DomainDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;

public class DomainValidator extends ValueValidator {
   private DomainDefinition domain = null;

   public DomainValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof Domain) {
         this.domain = (Domain)this.input;
      } else {
         try {
            Parser domainParser = this.rule.getRuleEngineManager().getParserInstance(super.valueRule.getAssociatedType(), this.input.toString());
            this.domain = (Domain)domainParser.parse();
         } catch (Exception var2) {
            throw new ParseException(ParseErrorCode.DOMAIN_PARSING_FAILED).setCause(var2);
         }
      }
   }

   public DomainDefinition getParsedObject() throws ParseException {
      if (this.domain == null) {
         this.parse();
      }

      return this.domain;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
