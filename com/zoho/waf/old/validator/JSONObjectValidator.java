package com.zoho.waf.old.validator;

import com.zoho.waf.old.rule.COMPONENT;
import com.zoho.waf.old.rule.JSONObjectRule;
import com.zoho.waf.old.rule.NameValueRule;
import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleErrorCode;
import com.zoho.waf.old.rule.RuleException;
import com.zoho.waf.old.rule.VoidValueType;
import com.zoho.waf.old.rule.policy.JSONObjectPolicy;
import com.zoho.waf.old.rule.policy.Policy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class JSONObjectValidator extends ValueValidator {
   private static final Logger LOGGER = Logger.getLogger(JSONObjectValidator.class.getName());
   private JSONObjectRule jsonObjectRule;
   private JSONObjectRule jsonPolicyRule;
   private Map<String, JSONObjectRule> jsonPolicyRuleByPrimaryKey = null;
   private JSONObjectPolicy jsonPolicy;

   public JSONObjectValidator(Object input, Rule rule, CleanResult result) throws RuleException {
      super(input, rule, result);
      this.jsonObjectRule = (JSONObjectRule)rule;
      if (rule.getPolicyReference() != null) {
         this.jsonPolicy = (JSONObjectPolicy)rule.getPolicy().getPolicy(Policy.POLICY_TYPE.JSONOBJECT, rule.getPolicyReference());
         if (this.jsonPolicy == null) {
            throw new RuleException(RuleErrorCode.ERROR_POLICY_NOT_FOUND, new Object[]{rule.getPolicyReference()}, result);
         }

         if (this.jsonPolicy.getPrimaryKey() != null) {
            this.jsonPolicyRuleByPrimaryKey = this.jsonPolicy.getRulesByPrimaryKey();
         }

         this.jsonPolicyRule = (JSONObjectRule)this.jsonPolicy.getRule();
      } else {
         this.jsonPolicyRule = this.jsonObjectRule;
      }
   }

   @Override
   protected Object parse(Object input) throws ValidationException, ParseException {
      if (input instanceof JSONObject) {
         return (JSONObject)input;
      } else {
         String inputString = input.toString();
         if (inputString.length() > 0) {
            try {
               return new JSONObject(inputString);
            } catch (JSONException var4) {
               LOGGER.log(Level.SEVERE, "Exception while parsing the JSON object : {0}", inputString);
               throw new ParseException(ParserErrorCode.ERROR_INPUT_JSON_PARSE_EXCEPTION, new CleanResult(inputString, this.rule));
            }
         } else {
            return input;
         }
      }
   }

   @Override
   protected boolean isVoidValue(Object input, CleanResult result) throws ValidationException {
      if (super.isVoidValue(input, result)) {
         return true;
      } else {
         if (input instanceof JSONObject) {
            JSONObject object = (JSONObject)input;
            if (object.length() == 0) {
               if (this.isVoidValueTypeAllowed(VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_OBJECT)) {
                  return true;
               }

               throw new ValidationException(
                  ValidatorErrorCode.ERROR_INPUT_INVALID_VALUE_NOT_ALLOWED,
                  new Object[]{VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_OBJECT, this.rule.getName()},
                  result
               );
            }
         }

         return false;
      }
   }

   @Override
   protected boolean compare(CleanResult cleanResult) throws ValidationException, RuleException, ParseException {
      Object input = cleanResult.getParsedObject();
      if (!(input instanceof JSONObject)) {
         return false;
      } else {
         JSONObject jsonObject = (JSONObject)input;
         this.jsonPolicyRule = this.getJSONPolicyRule(jsonObject, cleanResult);
         Map<String, NameValueRule> keyRules = this.jsonPolicyRule.getValueRulesMap();
         List<NameValueRule> dynamicKeyRules = this.jsonPolicyRule.getDynamicRulesList();
         if (keyRules.isEmpty() && dynamicKeyRules.isEmpty() && !this.jsonPolicyRule.isLearningModeEnabled()) {
            LOGGER.log(Level.SEVERE, "JSON Object Rule Not Found in Template : {0}", this.jsonPolicyRule.getName());
            throw new RuleException(RuleErrorCode.ERROR_RULE_JSON_OBJECT_RULE_NOT_FOUND, cleanResult);
         } else if (this.isVoidValue(jsonObject, cleanResult)) {
            return true;
         } else {
            Set<String> rulekeys = new HashSet<>();

            for (Entry<String, NameValueRule> ruleEntry : keyRules.entrySet()) {
               String name = ruleEntry.getKey();
               this.validateWithNameValueRule(
                  jsonObject, name, ruleEntry.getValue(), rulekeys, jsonObject.opt(name), this.jsonPolicyRule, ruleEntry.getValue().isLearningModeEnabled()
               );
            }

            NameValueRule defaultLearningRule = null;
            if (dynamicKeyRules != null) {
               for (NameValueRule dRule : dynamicKeyRules) {
                  int limit = dRule.getLimit();
                  int matchedCount = 0;

                  for (String name : jsonObject.keySet()) {
                     if (!rulekeys.contains(name)) {
                        CleanResult nameResult = null;

                        try {
                           if (dRule.getNameRule() != null) {
                              nameResult = Validator.validateObject(name, dRule.getNameRule());
                           } else {
                              defaultLearningRule = dRule;
                           }
                        } catch (ValidationException var16) {
                           continue;
                        }

                        if (nameResult != null && nameResult.isClean()) {
                           this.validateWithNameValueRule(
                              jsonObject, name, dRule, rulekeys, jsonObject.opt(name), this.jsonPolicyRule, dRule.isLearningModeEnabled()
                           );
                           if (++matchedCount > limit) {
                              this.handleLimit(limit, matchedCount, dRule);
                           }
                        }
                     }
                  }
               }
            }

            List<String> ignoredExtraKeys = new ArrayList<>();

            for (String extrakey : jsonObject.keySet()) {
               if (!rulekeys.contains(extrakey)) {
                  if (!this.jsonPolicyRule.isLearningModeEnabled() && (defaultLearningRule == null || !defaultLearningRule.isLearningModeEnabled())) {
                     if (!this.jsonPolicyRule.isIgnoreExtraKey()) {
                        LOGGER.log(Level.SEVERE, "JSON Extrakey \"{0}\" not allowed", extrakey);
                        throw new ValidationException(
                           ValidatorErrorCode.ERROR_INPUT_JSON_EXTRAKEY_NOT_ALLOWED,
                           new Object[]{extrakey},
                           extrakey,
                           new CleanResult(null, this.jsonPolicyRule)
                        );
                     }

                     ignoredExtraKeys.add(extrakey);
                  } else {
                     this.jsonPolicyRule.updateKeyRule(extrakey, jsonObject.get(extrakey));
                  }
               }
            }

            for (String extraKey : ignoredExtraKeys) {
               jsonObject.remove(extraKey);
            }

            return true;
         }
      }
   }

   private JSONObjectRule getJSONPolicyRule(JSONObject jsonObject, CleanResult cleanResult) throws RuleException {
      if (this.jsonPolicyRuleByPrimaryKey != null) {
         boolean isPrimaryKeyExistInInput = false;
         String primaryKeyInputValue = null;
         if (jsonObject.has(this.jsonPolicy.getPrimaryKey().getKey())) {
            String value = jsonObject.optString(this.jsonPolicy.getPrimaryKey().getKey());
            isPrimaryKeyExistInInput = true;
            primaryKeyInputValue = value;

            for (Entry<String, JSONObjectRule> primaruKeyRule : this.jsonPolicyRuleByPrimaryKey.entrySet()) {
               if (primaruKeyRule.getKey().equals(value)) {
                  return primaruKeyRule.getValue();
               }
            }
         }

         if (isPrimaryKeyExistInInput) {
            if (!this.jsonPolicy.isLearningModeEnabled()) {
               LOGGER.log(
                  Level.SEVERE,
                  "JSON Object Rule Not Found in Template : {0} for primarykey - {1} : {2}",
                  new Object[]{this.jsonPolicy.getName(), this.jsonPolicy.getPrimaryKey().getKey(), primaryKeyInputValue}
               );
               throw new RuleException(RuleErrorCode.ERROR_RULE_JSON_OBJECT_RULE_NOT_FOUND, cleanResult);
            }

            return this.createdJSONObjectRule(jsonObject);
         }
      }

      if (this.jsonPolicyRule == null) {
         if (!this.jsonPolicy.isLearningModeEnabled()) {
            LOGGER.log(Level.SEVERE, "JSON Object Rule Not Found in Template : {0} ", new Object[]{this.jsonPolicyRule.getName()});
            throw new RuleException(RuleErrorCode.ERROR_RULE_JSON_OBJECT_RULE_NOT_FOUND, cleanResult);
         } else {
            return this.createdJSONObjectRule(jsonObject);
         }
      } else {
         return this.jsonPolicyRule;
      }
   }

   private JSONObjectRule createdJSONObjectRule(JSONObject jsonObject) {
      JSONObjectRule learnedRule = new JSONObjectRule(this.jsonPolicy, jsonObject);
      learnedRule.create();
      this.jsonPolicy.update(learnedRule);
      return learnedRule;
   }

   private void validateWithNameValueRule(
      JSONObject jsonObject,
      String name,
      NameValueRule nameValueRule,
      Set<String> validatedRuleKeys,
      Object data,
      JSONObjectRule policyRule,
      boolean nvleaningMode
   ) throws ValidationException {
      Rule valueRule = nameValueRule.getCompositeValueRule();
      CleanResult innerResult = new CleanResult(data, valueRule);

      try {
         innerResult = Validator.validateObject(data, valueRule);
         if (innerResult.isClean() && data != null) {
            validatedRuleKeys.add(name);
            if ("String".equals(data.getClass().getSimpleName())) {
               jsonObject.put(name, innerResult.getParsedObject().toString());
            } else {
               jsonObject.put(name, innerResult.getParsedObject());
            }
         }
      } catch (ParseException | RuleException | ValidationException var12) {
         if (!nvleaningMode) {
            String message = var12.getMessage() + " for name =\"" + name + "\"";
            LOGGER.log(Level.SEVERE, "{0}  ", new Object[]{message});
            throw new ValidationException(ValidatorErrorCode.ERROR_INPUT_JSON_KEY_NOT_ALLOWED, new Object[]{name}, name, new CleanResult(null, nameValueRule))
               .setCause(var12);
         }
      }

      this.handleCleanResult(innerResult, nvleaningMode, COMPONENT.jsonobject, ValidatorErrorCode.ERROR_INPUT_JSON_KEY_NOT_ALLOWED);
      if (innerResult.getOriginalValue() != null && !innerResult.isClean() && nvleaningMode && data != null) {
         jsonObject.put(name, innerResult.getOriginalValue());
         validatedRuleKeys.add(name);
      }
   }
}
