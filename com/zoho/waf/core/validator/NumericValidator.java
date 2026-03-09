package com.zoho.waf.core.validator;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.Numeric;
import com.zoho.waf.core.type.def.NumericDefinition;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class NumericValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(NumericValidator.class.getName());
   private NumericDefinition numericValue;
   private boolean isParsed;

   public NumericValidator(ValueRule rule, Object input) {
      super(rule, input);
   }

   @Override
   protected void parse() throws ParseException {
      this.isParsed = true;
      TypeDefinition.TYPE type = ((ValueRule)this.rule).getAssociatedType();

      try {
         if (this.input != null) {
            Number parsedObject;
            if (this.input instanceof Number) {
               parsedObject = (Number)this.input;
            } else if (this.input instanceof Numeric) {
               parsedObject = ((Numeric)this.input).getValue();
            } else {
               switch (type) {
                  case INT:
                     parsedObject = Integer.parseInt(this.input.toString());
                     break;
                  case LONG:
                     parsedObject = Long.parseLong(this.input.toString());
                     break;
                  case FLOAT:
                     parsedObject = Float.parseFloat(this.input.toString());
                     break;
                  case DOUBLE:
                     parsedObject = Double.parseDouble(this.input.toString());
                     break;
                  case SHORT:
                     parsedObject = Short.parseShort(this.input.toString());
                     break;
                  default:
                     throw new ParseException(ParseErrorCode.ERROR_UNSUPPORTED_DATATYPE, new Object[]{this.input, type});
               }
            }

            this.numericValue = new Numeric(type, parsedObject);
         }
      } catch (NumberFormatException var4) {
         LOGGER.log(Level.SEVERE, "Number format exception while parsing the value {0} & Type : {1}", new Object[]{this.input, type});
      }
   }

   public NumericDefinition getParsedObject() throws ParseException {
      if (!this.isParsed) {
         this.parse();
      }

      return this.numericValue;
   }

   @Override
   protected Comparable getInputForRangeCheck() throws ParseException {
      NumericDefinition numericDef = this.getParsedObject();
      return (Comparable)numericDef.getValue();
   }

   @Override
   public boolean compare() throws ValidationException, ParseException, RuleException {
      OPERATOR operator = this.rule.getOperator();
      switch (operator) {
         case LESS_THAN:
            return this.getInputValue() < this.getReferenceValue();
         case GREATER_THAN:
            return this.getInputValue() > this.getReferenceValue();
         case LESS_EQUAL:
            return this.getInputValue() <= this.getReferenceValue();
         case GREATER_EQUAL:
            return this.getInputValue() >= this.getReferenceValue();
         default:
            return super.compare();
      }
   }

   @Override
   protected boolean valueInReference(Object inputValue, Object reference, boolean isIgnoreCase) throws RuleException {
      if (this.valueRule.getReferenceFormat() == StringDefinition.STRING_REFERENCE_FORMAT.LIST) {
         return ((List)reference).contains(inputValue);
      } else {
         LOGGER.log(
            Level.WARNING, "ReferenceFormat : {0} of following ValueRule : {1} are invalid ", new Object[]{this.valueRule.getReferenceFormat(), this.valueRule}
         );
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      }
   }

   private double getInputValue() throws ParseException {
      return Double.parseDouble(this.getParsedObject().getValue().toString());
   }

   private double getReferenceValue() {
      return Double.parseDouble(this.rule.getReference().toString());
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
