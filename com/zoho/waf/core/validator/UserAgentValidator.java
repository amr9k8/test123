package com.zoho.waf.core.validator;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.parser.UseragentParser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.Useragent;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.UseragentDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UserAgentValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(UserAgentValidator.class.getName());
   private UseragentDefinition useragent;

   public UserAgentValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof Useragent) {
         this.useragent = (Useragent)this.input;
      } else if (this.input instanceof String) {
         String key = (String)this.input;

         try {
            this.useragent = ((UseragentParser)this.valueRule.getRuleEngineManager().getParserInstance(TypeDefinition.TYPE.USERAGENT, key).parse())
               .getUseragent();
         } catch (Exception var3) {
            LOGGER.log(Level.SEVERE, "Exception while parsing the useragent : {0}, message : {1} ", new Object[]{key, var3.getMessage()});
            throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED, var3);
         }
      }
   }

   public UseragentDefinition getParsedObject() throws ParseException {
      if (this.useragent == null) {
         this.parse();
      }

      return this.useragent;
   }

   @Override
   protected boolean compare() throws ValidationException {
      OPERATOR operator = this.rule.getOperator();
      if (operator != null) {
         Useragent inputValue = (Useragent)this.input;
         Useragent referenceValue = (Useragent)this.rule.getReference();
         switch (operator) {
            case EQUAL_TO:
               return inputValue.equals(referenceValue);
            case NOT_EQUAL:
               return !inputValue.equals(referenceValue);
            default:
               return true;
         }
      } else {
         return true;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
