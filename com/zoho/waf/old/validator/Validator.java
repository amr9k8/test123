package com.zoho.waf.old.validator;

import com.zoho.waf.old.TYPE;
import com.zoho.waf.old.rule.COMPONENT;
import com.zoho.waf.old.rule.NameValueRule;
import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Validator {
   private static final Logger LOGGER = Logger.getLogger(Validator.class.getName());
   protected Object originalInput;
   protected Rule rule;

   public Validator(Object input, Rule rule, CleanResult result) {
      this.originalInput = input;
      this.rule = rule;
   }

   protected void handleLimit(int limit, int matchedCount, NameValueRule dRule) throws ValidationException {
      LOGGER.log(Level.SEVERE, "limit criteria limit=\"{0}\" not matched with inputlimit = \"{1}\"", new Object[]{limit, matchedCount});
      if (dRule.isLearningModeEnabled()) {
         dRule.setLimit(matchedCount);
      } else {
         throw new ValidationException(ValidatorErrorCode.ERROR_INPUT_LIMIT_MAX, new Object[]{limit, matchedCount}, new CleanResult(null, dRule));
      }
   }

   public void validate(CleanResult cleanResult) throws ValidationException, RuleException, ParseException {
      this.preValidation(cleanResult);
      if (this.originalInput != null) {
         if (this.originalInput != null) {
            if (this.originalInput instanceof String[]) {
               String[] inputArray = (String[])this.originalInput;
               List<Object> parsedObject = new ArrayList<>();
               List<String> modifiedInput = new ArrayList<>();

               for (String inputStr : inputArray) {
                  CleanResult innerCleanResult = new CleanResult(inputStr, this.rule);
                  if (!this.parseAndvalidate(innerCleanResult, inputStr)) {
                     cleanResult.setValidatedResult(null, false);
                     return;
                  }

                  parsedObject.add(innerCleanResult.getParsedObject());
                  modifiedInput.add(innerCleanResult.getParsedObject().toString());
               }

               cleanResult.setValidatedResult(parsedObject.toArray(), true);
               cleanResult.updateOriginalInput(modifiedInput.toArray(new String[0]));
            } else {
               this.parseAndvalidate(cleanResult, this.originalInput);
            }
         }
      }
   }

   private boolean parseAndvalidate(CleanResult cleanResult, Object inputObj) throws ValidationException, RuleException, ParseException {
      String input = inputObj.toString();
      if (this.isVoidValue(input, cleanResult)) {
         cleanResult.setValidatedResult(inputObj, true);
         return true;
      } else {
         if (this.rule.getPreTrim()) {
            input = input.trim();
            inputObj = input;
         }

         if (this.rule.getPreSpilt() != null && TYPE.isPrimitiveType(this.rule.getTypeObject()) && input.indexOf(this.rule.getPreSpilt()) != -1) {
            String[] precessedArr = input.split(this.rule.getPreSpilt());
            List<String> processedVal = new ArrayList<>();

            for (String pval : precessedArr) {
               if (this.rule.getPreTrim()) {
                  pval = pval.trim();
               }

               CleanResult innerCleanResult = new CleanResult(pval, this.rule);
               Object object = this.parse(pval);
               if (object == null) {
                  object = pval;
               }

               innerCleanResult.setParsedObject(object);
               innerCleanResult.setMatch(this.compare(innerCleanResult));
               if (!innerCleanResult.isClean()) {
                  cleanResult.setParsedObject(null);
                  return false;
               }

               this.updateParsedObject(cleanResult);
               this.validateCharacteristics(innerCleanResult.getParsedObject(), innerCleanResult);
               processedVal.add(innerCleanResult.getParsedObject().toString());
            }

            if (processedVal.size() > 0) {
               StringBuilder sb = new StringBuilder();

               for (String pval : processedVal) {
                  sb.append(pval).append(this.rule.getPreSpilt());
               }

               cleanResult.setParsedObject(sb.substring(0, sb.length() - 1));
               cleanResult.setMatch(true);
               return true;
            }
         } else {
            Object objectx = this.parse(inputObj);
            if (objectx == null) {
               objectx = inputObj;
            }

            cleanResult.setParsedObject(objectx);
            cleanResult.setMatch(this.compare(cleanResult));
            if (cleanResult.isClean()) {
               this.updateParsedObject(cleanResult);
               this.validateCharacteristics(cleanResult.getParsedObject(), cleanResult);
               return true;
            }

            cleanResult.setParsedObject(null);
         }

         return false;
      }
   }

   protected void updateParsedObject(CleanResult cleanResult) {
   }

   protected Object parse(Object inputStr) throws ValidationException, ParseException {
      return inputStr;
   }

   protected void preValidation(CleanResult cleanResult) throws ValidationException {
      if (this.originalInput == null) {
         if (this.rule.getMinOccurrence() == 0) {
            cleanResult.setMatch(true);
         } else {
            throw new ValidationException(
               ValidatorErrorCode.ERROR_INPUT_OCCURRENCE_MIN, new Object[]{this.rule.getName(), this.rule.getMinOccurrence(), 0}, cleanResult
            );
         }
      }
   }

   protected boolean compare(CleanResult cleanResult) throws ValidationException, RuleException, ParseException {
      return false;
   }

   protected void validateCharacteristics(Object object, CleanResult validatorResult) throws ValidationException {
   }

   protected boolean isVoidValue(Object inputStr, CleanResult result) throws ValidationException {
      return false;
   }

   public static CleanResult validateObject(Object input, Rule rule) throws ValidationException, RuleException, ParseException {
      TYPE type = rule.getTypeObject();
      Validator validator = null;
      CleanResult result = new CleanResult(input, rule);
      switch (type) {
         case STRING:
            validator = new StringValueValidator(input, rule, result);
            break;
         case JSONOBJECT:
            validator = new JSONObjectValidator(input, rule, result);
            break;
         case JSONARRAY:
            validator = new JSONArrayValidator(input, rule, result);
            break;
         case INT:
         case LONG:
         case DOUBLE:
         case FLOAT:
         case SHORT:
            validator = new NumericValidator(input, rule, result);
            break;
         case BOOLEAN:
            validator = new BooleanValidator(input, rule, result);
      }

      if (validator != null) {
         validator.validate(result);
         return result;
      } else {
         LOGGER.log(Level.SEVERE, "Validator for the type : {0} is not found", type);
         throw new ValidationException(ValidatorErrorCode.ERROR_VALIDATOR_NOT_FOUND, result);
      }
   }

   protected void handleCleanResult(CleanResult result, boolean leaningMode, COMPONENT compName, ValidatorErrorCode errorcode) throws ValidationException {
      if (!result.isClean() && result.getOriginalValue() != null) {
         if (!leaningMode) {
            LOGGER.log(
               Level.SEVERE,
               "The value : {0} is not matched with  rule : {1} in the component : {2}  ",
               new Object[]{this.convertToString(result.getMaskedValue()), result.getMatchedRule().toJSON(), compName}
            );
            throw new ValidationException(
               errorcode, new Object[]{this.convertToString(result.getMaskedValue()), result.getMatchedRule().getName(), compName}, result
            );
         }

         Object originalValue = result.getOriginalValue();
         if (originalValue != null) {
            if (originalValue instanceof String[]) {
               String[] originalArr = (String[])originalValue;

               for (String value : originalArr) {
                  if (value.length() > 0) {
                     LOGGER.log(
                        Level.SEVERE,
                        "WAFLEARN : Updated the value {0} for Component {1} , RuleName -  {2} ",
                        new Object[]{value, compName.name(), result.getMatchedRule().getName()}
                     );
                     result.getMatchedRule().update(value);
                  }
               }
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "WAFLEARN : Updated the value {0} for Component {1} , RuleName -  {2} ",
                  new Object[]{this.convertToString(originalValue), compName.name(), result.getMatchedRule().getName()}
               );
               result.getMatchedRule().update(originalValue);
            }
         }
      }
   }

   public String convertToString(Object originalValue) {
      if (!(originalValue instanceof String[])) {
         return originalValue.toString();
      } else {
         String[] originalArr = (String[])originalValue;
         StringBuilder sb = new StringBuilder();

         for (String value : originalArr) {
            sb.append(value).append(",");
         }

         return sb.substring(0, sb.length() - 1);
      }
   }
}
