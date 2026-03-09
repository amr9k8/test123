package com.zoho.waf.old.validator;

import com.zoho.waf.old.rule.OPERATOR;
import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleException;
import com.zoho.waf.old.rule.ValueRule;
import com.zoho.waf.old.rule.VoidValueType;
import com.zoho.waf.util.stream.LimitInputStreamReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public class ValueValidator extends Validator {
   private ValueRule valueRule;

   public ValueValidator(Object input, Rule rule, CleanResult result) {
      super(input, rule, result);
      this.valueRule = (ValueRule)rule;
   }

   @Override
   protected void preValidation(CleanResult result) throws ValidationException {
      super.preValidation(result);
      if (this.originalInput != null) {
         String value = null;
         if (this.originalInput instanceof String[]) {
            String[] valueArr = (String[])this.originalInput;

            for (String val : valueArr) {
               if (this.valueRule.getMaxLength() > 0L && this.valueRule.getMaxLength() < val.length()) {
                  throw new ValidationException(
                     ValidatorErrorCode.ERROR_INPUT_LENGTH_MAX, new Object[]{this.rule.getValidRuleName(), this.valueRule.getMaxLength(), val.length()}, result
                  );
               }

               if (this.valueRule.getMinLength() > val.length()) {
                  throw new ValidationException(
                     ValidatorErrorCode.ERROR_INPUT_LENGTH_MIN, new Object[]{this.rule.getValidRuleName(), this.valueRule.getMinLength(), val.length()}, result
                  );
               }
            }

            if (valueArr.length > this.valueRule.getMaxOccurrence()) {
               throw new ValidationException(
                  ValidatorErrorCode.ERROR_INPUT_OCCURRENCE_MAX,
                  new Object[]{this.rule.getValidRuleName(), this.rule.getMaxOccurrence(), valueArr.length},
                  result
               );
            }

            if (valueArr.length < this.valueRule.getMinOccurrence()) {
               throw new ValidationException(
                  ValidatorErrorCode.ERROR_INPUT_OCCURRENCE_MIN,
                  new Object[]{this.rule.getValidRuleName(), this.rule.getMinOccurrence(), valueArr.length},
                  result
               );
            }
         } else {
            if (this.originalInput instanceof InputStream) {
               ByteArrayOutputStream out = new ByteArrayOutputStream();
               InputStream is = (InputStream)this.originalInput;
               LimitInputStreamReader reader = new LimitInputStreamReader(is, out, this.valueRule.getMaxLength());

               try {
                  reader.read();
               } catch (IOException var8) {
                  throw new ValidationException(ValidatorErrorCode.ERROR_INPUTSTREAM, new Object[]{var8}, result);
               }

               value = out.toString();
               this.originalInput = value;
            } else {
               value = this.originalInput.toString();
            }

            int length = value.length();
            if (this.valueRule.getMaxLength() > 0L && this.valueRule.getMaxLength() < length) {
               throw new ValidationException(
                  ValidatorErrorCode.ERROR_INPUT_LENGTH_MAX, new Object[]{this.rule.getValidRuleName(), this.valueRule.getMaxLength(), length}, result
               );
            }

            if (this.valueRule.getMinLength() > length) {
               throw new ValidationException(
                  ValidatorErrorCode.ERROR_INPUT_LENGTH_MIN, new Object[]{this.rule.getValidRuleName(), this.valueRule.getMinLength(), length}, result
               );
            }
         }
      }
   }

   @Override
   protected boolean isVoidValue(Object input, CleanResult result) throws ValidationException {
      if (input instanceof String) {
         String inputStr = (String)input;
         if (inputStr.trim().length() == 0) {
            if (this.isVoidValueTypeAllowed(VoidValueType.VOID_VALUE_TYPE.EMPTY_VALUE)) {
               return true;
            }

            throw new ValidationException(
               ValidatorErrorCode.ERROR_INPUT_INVALID_VALUE_NOT_ALLOWED,
               new Object[]{VoidValueType.VOID_VALUE_TYPE.EMPTY_VALUE, this.rule.getValidRuleName()},
               result
            );
         }

         if ("null".equals(input)) {
            if (this.isVoidValueTypeAllowed(VoidValueType.VOID_VALUE_TYPE.NULL_VALUE)) {
               return true;
            }

            throw new ValidationException(
               ValidatorErrorCode.ERROR_INPUT_INVALID_VALUE_NOT_ALLOWED,
               new Object[]{VoidValueType.VOID_VALUE_TYPE.NULL_VALUE, this.rule.getValidRuleName()},
               result
            );
         }
      }

      return false;
   }

   protected boolean isVoidValueTypeAllowed(VoidValueType voidValueType) throws ValidationException {
      if (this.valueRule.isAllowVoid() && this.valueRule.getVoidValueTypeList().contains(voidValueType)) {
         return true;
      } else if (this.valueRule.isLearningModeEnabled()) {
         if (!this.valueRule.getVoidValueTypeList().contains(voidValueType)) {
            this.valueRule.addAndAllowVoidValueType(voidValueType);
         }

         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean compare(CleanResult cleanResult) throws ValidationException, RuleException, ParseException {
      Object input = cleanResult.getParsedObject();
      OPERATOR operator = this.valueRule.getOperator();
      List<String> valueList = this.valueRule.getValueList();
      if (valueList != null) {
         if (operator == null) {
            operator = OPERATOR.EQUALS;
         }

         return operator.compare(input, valueList);
      } else {
         return operator != null && this.valueRule.getValue() != null ? operator.compare(input, this.valueRule.getValue()) : false;
      }
   }
}
