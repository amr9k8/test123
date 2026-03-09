package com.zoho.waf.old.validator;

import com.zoho.waf.old.rule.JSONArrayRule;
import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleErrorCode;
import com.zoho.waf.old.rule.RuleException;
import com.zoho.waf.old.rule.VoidValueType;
import com.zoho.waf.old.rule.policy.Policy;
import com.zoho.waf.old.util.Range;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;

public class JSONArrayValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(JSONArrayValidator.class.getName());
   private static final int DEFAULT_MAX_ARRAY_SIZE = 20;
   private static final Range<?> DEFAULT_ARRAY_SIZE_RANGE = Range.createRange(0, 20, null);
   private static final String INT_TYPE = Integer.class.getSimpleName();
   private JSONArrayRule arrayRule;
   private JSONArrayRule jsonPolicyRule;

   public JSONArrayValidator(Object input, Rule rule, CleanResult result) throws RuleException {
      super(input, rule, result);
      this.arrayRule = (JSONArrayRule)rule;
      if (rule.getPolicyReference() != null) {
         Policy templateRule = rule.getPolicy().getPolicy(Policy.POLICY_TYPE.JSONARRAY, rule.getPolicyReference());
         if (templateRule == null) {
            throw new RuleException(RuleErrorCode.ERROR_POLICY_NOT_FOUND, new Object[]{rule.getPolicyReference()}, result);
         }

         this.jsonPolicyRule = (JSONArrayRule)templateRule.getRule();
      } else {
         this.jsonPolicyRule = this.arrayRule;
      }
   }

   @Override
   protected Object parse(Object input) throws ValidationException, ParseException {
      if (input instanceof JSONArray) {
         return (JSONArray)input;
      } else {
         String inputString = input.toString();
         if (inputString.length() > 0) {
            try {
               return new JSONArray(inputString);
            } catch (JSONException var4) {
               LOGGER.log(Level.SEVERE, "Exception while parsing the JSON array : {0}", inputString);
               throw new ParseException(ParserErrorCode.ERROR_INPUT_JSON_PARSE_EXCEPTION, new CleanResult(inputString, this.rule));
            }
         } else {
            return input;
         }
      }
   }

   @Override
   protected boolean isVoidValue(Object input, CleanResult validatorResult) throws ValidationException {
      if (super.isVoidValue(input, validatorResult)) {
         return true;
      } else {
         if (input instanceof JSONArray) {
            JSONArray jsonArray = (JSONArray)input;
            if (jsonArray.length() == 0) {
               if (this.isVoidValueTypeAllowed(VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_ARRAY)) {
                  return true;
               }

               throw new ValidationException(
                  ValidatorErrorCode.ERROR_INPUT_INVALID_VALUE_NOT_ALLOWED,
                  new Object[]{VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_ARRAY, this.rule.getName()},
                  validatorResult
               );
            }
         }

         return false;
      }
   }

   @Override
   protected boolean compare(CleanResult cleanResult) throws ValidationException, RuleException, ParseException {
      Object input = cleanResult.getParsedObject();
      if (input instanceof JSONArray) {
         JSONArray array = (JSONArray)input;
         Rule valueRule = null;
         boolean isRangeAvailable = false;
         List<Rule> valueRuleList = this.jsonPolicyRule.getValueRulesList();
         if (!valueRuleList.isEmpty()) {
            if (this.isVoidValue(array, cleanResult)) {
               return true;
            }

            if (valueRuleList.size() == 1) {
               valueRule = valueRuleList.get(0);
               if (valueRule.getIndex() != null) {
                  isRangeAvailable = true;
               }
            } else {
               isRangeAvailable = true;
            }

            Range<?> arraySizeRange = this.arrayRule.getArraySizeRange() != null ? this.arrayRule.getArraySizeRange() : this.jsonPolicyRule.getArraySizeRange();
            if (arraySizeRange == null) {
               arraySizeRange = DEFAULT_ARRAY_SIZE_RANGE;
            }

            if (!arraySizeRange.contains(array.length())) {
               this.handleCleanResult(
                  array, this.jsonPolicyRule.isLearningModeEnabled(), ValidatorErrorCode.ERROR_INPUT_JSON_ARRAYSIZE_OUTOFRANGE, 0, valueRule, null
               );
            }

            boolean relearn = false;

            for (int i = 0; i < array.length(); i++) {
               if (isRangeAvailable) {
                  boolean isRangeMatch = false;

                  for (Rule itrRule : valueRuleList) {
                     if (itrRule.getIndex().contains(i, INT_TYPE)) {
                        valueRule = itrRule;
                        isRangeMatch = true;
                        break;
                     }
                  }

                  if (!isRangeMatch) {
                     this.handleCleanResult(
                        array, this.jsonPolicyRule.isLearningModeEnabled(), ValidatorErrorCode.ERROR_INPUT_JSON_INDEX_RULE_NOT_FOUND, i, valueRule, null
                     );
                  }
               }

               try {
                  CleanResult result = Validator.validateObject(array.get(i), valueRule);
                  if (!result.isClean()) {
                     throw new ValidationException(ValidatorErrorCode.ERROR_INPUT_JSON_VALIDATION, result);
                  }

                  array.put(i, result.getParsedObject());
               } catch (ValidationException var13) {
                  this.handleCleanResult(array, this.jsonPolicyRule.isLearningModeEnabled(), null, i, valueRule, var13);
               } catch (Exception var14) {
                  if (!this.jsonPolicyRule.isLearningModeEnabled()) {
                     throw var14;
                  }

                  relearn = true;
                  break;
               }
            }

            if (relearn) {
               this.jsonPolicyRule.update(array);
            }

            return true;
         }

         if (!this.jsonPolicyRule.isLearningModeEnabled()) {
            LOGGER.log(Level.SEVERE, "JSON Array Rule Not Found in Template : {0}", this.jsonPolicyRule.getName());
            throw new RuleException(RuleErrorCode.ERROR_RULE_JSON_ARRAY_RULE_NOT_FOUND, cleanResult);
         }

         if (array.length() > 0) {
            LOGGER.log(Level.SEVERE, "WAFLEARN : JSON Policy Rule : {0} updated", this.arrayRule.getPolicyReference());
            this.jsonPolicyRule.addValue(input.toString());
            this.jsonPolicyRule.create();
            return true;
         }
      }

      return false;
   }

   private void handleCleanResult(JSONArray array, boolean learningModeEnabled, ValidatorErrorCode errorcode, int index, Rule valueRule, ValidationException e) throws ValidationException {
      if (e != null) {
         if (!learningModeEnabled) {
            throw new ArrayValidationException(
                  ValidatorErrorCode.ERROR_INPUT_JSON_VALIDATION, String.valueOf(index), new CleanResult(null, this.jsonPolicyRule)
               )
               .setCause(e);
         }

         valueRule.update(array.get(index));
      } else {
         if (ValidatorErrorCode.ERROR_INPUT_JSON_ARRAYSIZE_OUTOFRANGE == errorcode) {
            if (!learningModeEnabled) {
               throw new ArrayValidationException(
                  errorcode,
                  new Object[]{array.length()},
                  new CleanResult(null, this.arrayRule.getArraySizeRange() != null ? this.arrayRule : this.jsonPolicyRule)
               );
            }

            this.jsonPolicyRule.updateArraySizeRange(array.length());
         }

         if (ValidatorErrorCode.ERROR_INPUT_JSON_INDEX_RULE_NOT_FOUND == errorcode) {
            if (!learningModeEnabled) {
               throw new ArrayValidationException(errorcode, new Object[]{index}, String.valueOf(index), new CleanResult(null, this.jsonPolicyRule));
            }

            LOGGER.log(
               Level.SEVERE,
               "WAFLEARN : errorcode : {0} : updating the value {1} for policy {2} ",
               new Object[]{errorcode, array, this.jsonPolicyRule.getName()}
            );
            this.jsonPolicyRule.update(array);
         }
      }
   }
}
