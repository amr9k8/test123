package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.BooleanType;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.WAFCommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BooleanValidator extends ValueValidator {
   private BooleanType bool;
   private static final Logger LOGGER = Logger.getLogger(BooleanValidator.class.getName());

   public BooleanValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof Boolean) {
         this.bool = new BooleanType((Boolean)this.input);
      } else {
         if (!WAFCommonUtil.isBoolean(this.input)) {
            LOGGER.log(Level.SEVERE, "The input:{0} is not boolean", this.input);
            throw new ParseException(ParseErrorCode.ERROR_INVALID_INPUT);
         }

         this.bool = new BooleanType(Boolean.parseBoolean(this.input.toString()));
      }
   }

   public BooleanType getParsedObject() throws ParseException {
      if (this.bool == null) {
         this.parse();
      }

      return this.bool;
   }

   @Override
   public boolean validateInput() throws ValidationException, ParseException, RuleException {
      this.result = new ValidationResult(this, false);
      boolean isMatched = this.compare();
      if (isMatched) {
         if (this.result.getValidatedObject() == null) {
            this.result.setValidatedObject(this.getParsedObject());
         }

         this.result.setMatched(true);
         return true;
      } else {
         return isMatched;
      }
   }

   @Override
   public boolean compare() throws ValidationException, ParseException, RuleException {
      Boolean isMatched = null;
      if (this.rule.getOperator() == null) {
         if (this.rule.getReference() != null) {
            isMatched = this.rule.getReference().equals(this.getParsedObject().getValue());
         }
      } else {
         isMatched = super.compare();
      }

      if (isMatched == null) {
         LOGGER.log(Level.WARNING, "Boolean Rule is Invalid Boolean Rule : {0} ", new Object[]{this.valueRule});
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      } else {
         return isMatched;
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
