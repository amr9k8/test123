package com.zoho.waf.old.validator;

import com.zoho.waf.old.TYPE;
import com.zoho.waf.old.rule.NumericRule;
import com.zoho.waf.old.rule.OPERATOR;
import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleException;
import com.zoho.waf.old.util.Range;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class NumericValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(NumericValidator.class.getName());
   private NumericRule numericRule;

   public NumericValidator(Object input, Rule rule, CleanResult result) {
      super(input, rule, result);
      this.numericRule = (NumericRule)rule;
   }

   @Override
   protected Object parse(Object input) throws ValidationException {
      TYPE type = this.rule.getTypeObject();

      try {
         switch (type) {
            case INT:
               if (!(input instanceof Integer)) {
                  return Integer.parseInt(input.toString());
               }

               return input;
            case LONG:
               if (!(input instanceof Long)) {
                  return Long.parseLong(input.toString());
               }

               return input;
            case FLOAT:
               if (!(input instanceof Float)) {
                  return Float.parseFloat(input.toString());
               }

               return input;
            case DOUBLE:
               if (!(input instanceof Double)) {
                  return Double.parseDouble(input.toString());
               }

               return input;
            case SHORT:
               if (!(input instanceof Short)) {
                  return Short.parseShort(input.toString());
               }

               return input;
            default:
               return null;
         }
      } catch (NumberFormatException var5) {
         CleanResult cleanResult = new CleanResult(input, this.rule);
         LOGGER.log(Level.SEVERE, "Number format exception while parsing the value {0} & Type : {1}", new Object[]{cleanResult.getMaskedValue(), type});
         throw new ValidationException(ValidatorErrorCode.ERROR_INPUT_PARSE, new Object[]{cleanResult.getMaskedValue(), type}, cleanResult).setCause(var5);
      }
   }

   @Override
   protected boolean compare(CleanResult cleanResult) throws ValidationException, RuleException {
      Object input = cleanResult.getParsedObject();
      OPERATOR operator = this.numericRule.getOperator();
      boolean match = false;
      List<String> valueList = this.numericRule.getValueList();
      if (valueList != null) {
         if (operator == null) {
            operator = OPERATOR.EQUALS;
         }

         if (OPERATOR.EQUALS.equals(operator)) {
            if (valueList.contains(input.toString())) {
               return true;
            }
         } else {
            for (String value : valueList) {
               match = operator.compare(input.toString(), value);
               if (match) {
                  return true;
               }
            }
         }

         String rulename = this.rule.getName() != null ? "for name=\"" + this.rule.getName() + "\"" : "";
         LOGGER.log(Level.SEVERE, " passed value =\"{0}\" {1} not a allowed/valid numeric value", new Object[]{cleanResult.getMaskedValue(), rulename});
         throw new ValidationException(ValidatorErrorCode.ERROR_INPUT_NOT_ALLOWED, new Object[]{cleanResult.getMaskedValue(), rulename}, cleanResult);
      } else if (operator != null && operator == OPERATOR.RANGE) {
         for (Range<?> range : this.numericRule.getRanges()) {
            if (operator.checkRange(input.toString(), range)) {
               return true;
            }
         }

         String rulename = this.rule.getName() != null ? "for name=\"" + this.rule.getName() + "\"" : "";
         LOGGER.log(Level.SEVERE, " passed value =\"{0}\" {1}  out of range", new Object[]{cleanResult.getMaskedValue(), rulename});
         throw new ValidationException(ValidatorErrorCode.ERROR_INPUT_OUTOFRANGE, new Object[]{cleanResult.getMaskedValue(), rulename}, cleanResult);
      } else if (this.numericRule.getValue() != null) {
         if (operator == null) {
            operator = OPERATOR.EQUALS;
         }

         return operator.compare(input, this.numericRule.getValue());
      } else {
         return true;
      }
   }

   @Override
   protected void updateParsedObject(CleanResult cleanResult) {
      cleanResult.setParsedObject(cleanResult.getOriginalValue());
   }
}
