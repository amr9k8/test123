package com.zoho.waf.old.validator;

import com.zoho.waf.old.rule.NameValueRule;
import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleException;
import java.util.AbstractMap.SimpleEntry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class NameValueValidator extends Validator {
   private static final Logger LOGGER = Logger.getLogger(NameValueValidator.class.getName());
   private NameValueRule nameValueRule;
   private Rule nameRule;
   private Rule valueRule;

   public NameValueValidator(Object input, Rule rule, CleanResult result) {
      super(input, rule, result);
      this.nameValueRule = (NameValueRule)rule;
      this.nameRule = this.nameValueRule.getNameRule();
      this.valueRule = this.nameValueRule.getCompositeValueRule();
   }

   @Override
   protected boolean compare(CleanResult cleanResult) throws ValidationException, RuleException, ParseException {
      boolean isCompositeMatch = false;
      Object input = cleanResult.getParsedObject();
      if (input instanceof SimpleEntry) {
         SimpleEntry<String, Object> nameValuepair = (SimpleEntry<String, Object>)input;
         if (this.nameValueRule.getNameRule() != null) {
            try {
               CleanResult nameMatchResult = Validator.validateObject(nameValuepair.getKey(), this.nameRule);
               isCompositeMatch = nameMatchResult.isMatched();
               if (!isCompositeMatch) {
                  return false;
               }
            } catch (ValidationException var7) {
               return false;
            }
         }

         if (this.valueRule != null) {
            if (this.nameRule == null) {
               isCompositeMatch = true;
            }

            try {
               CleanResult valueMatchResult = Validator.validateObject(nameValuepair.getValue(), this.valueRule);
               isCompositeMatch = isCompositeMatch && valueMatchResult.isMatched();
            } catch (ValidationException var8) {
               String message = var8.getMessage();
               if (this.valueRule.getName() == null) {
                  message = message + " for name =\"" + nameValuepair.getKey() + "\"";
               }

               LOGGER.log(Level.SEVERE, "{0}  ", new Object[]{message});
               throw new ValidationException(ValidatorErrorCode.ERROR_INPUT_VALIDATION, message, nameValuepair.getKey(), cleanResult).setCause(var8);
            }
         }
      }

      return isCompositeMatch;
   }
}
