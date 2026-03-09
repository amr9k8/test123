package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.Parser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.Url;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.UrlDefinition;
import java.util.logging.Logger;

public class UrlValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(UrlValidator.class.getName());
   private UrlDefinition url = null;

   public UrlValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof Url) {
         this.url = (Url)this.input;
      } else if (this.input instanceof String) {
         try {
            Parser urlParser = this.rule.getRuleEngineManager().getParserInstance(super.valueRule.getAssociatedType(), this.input.toString());
            this.url = (Url)urlParser.parse();
         } catch (Exception var2) {
            throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED).setCause(var2);
         }
      }
   }

   public UrlDefinition getParsedObject() throws ParseException {
      if (this.url == null) {
         this.parse();
      }

      return this.url;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
