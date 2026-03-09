package com.zoho.waf.core.validator;

import com.zoho.waf.core.condition.LogicalExpression;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.KeyValuePairRule;
import com.zoho.waf.core.rule.KeyValuePairRuleSet;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.type.KeyValuePair;
import com.zoho.waf.core.type.def.KeyValuePairDefinition;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class KeyValuePairRuleSetValidator extends RuleSetValidator {
   private static final Logger LOGGER = Logger.getLogger(KeyValuePairRuleSetValidator.class.getName());
   private KeyValuePairRuleSet keyValuePairRuleSet;
   private KeyValuePairDefinition keyValuePairDef;

   public KeyValuePairRuleSetValidator(RuleSet ruleSet, Object input) {
      super(ruleSet, input);
      this.keyValuePairRuleSet = (KeyValuePairRuleSet)ruleSet;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof KeyValuePairDefinition) {
         this.keyValuePairDef = (KeyValuePairDefinition)this.input;
      } else if (this.input instanceof Entry) {
         Entry<Object, Object> entry = (Entry<Object, Object>)this.input;
         this.keyValuePairDef = new KeyValuePair(entry.getKey(), entry.getValue());
      }
   }

   public KeyValuePairDefinition getParsedObject() throws ParseException {
      if (this.keyValuePairDef == null) {
         this.parse();
      }

      return this.keyValuePairDef;
   }

   @Override
   protected boolean iterateRules() throws ValidationException, ParseException, RuleException {
      LogicalExpression expression = this.keyValuePairRuleSet.getLogicalExpression();
      if (expression != null) {
         return super.iterateRules();
      } else {
         Object key = this.getParsedObject().getKey();
         Object valObject = this.getParsedObject().getValue();
         KeyValuePairRule keyValuePairDefiniteRule = this.keyValuePairRuleSet.getRule(key);
         if (keyValuePairDefiniteRule == null) {
            for (KeyValuePairRule keyValuePairDynamicrule : this.keyValuePairRuleSet.getDynamicRules()) {
               ValidationResult keyValuePairResult = Validator.validate(keyValuePairDynamicrule, this.getParsedObject());
               if (keyValuePairResult.isMatched()) {
                  this.getResult().addCollectionRuleResult(keyValuePairResult);
                  return keyValuePairResult.isMatched();
               }
            }

            if (this.keyValuePairRuleSet.isLearningModeEnabled()) {
               try {
                  this.keyValuePairRuleSet.update(this.getParsedObject());
               } catch (RuleException var8) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Rule learning failed at KeyValuePair policy \"{0}\" rule iteration. Exception: {1}",
                     new Object[]{this.keyValuePairRuleSet.getName(), var8.getMessage()}
                  );
                  throw new ValidationException(ValidatorErrorCode.RULE_LEARNING_FAILED, var8);
               }
            }

            if (this.keyValuePairRuleSet.getRules().isEmpty()) {
               LOGGER.log(Level.WARNING, "KeyValuePairRulset : {0} is Invalid ", this.ruleSet);
               throw new RuleException(RuleErrorCode.INVALID_RULE);
            } else {
               return false;
            }
         } else {
            ValidationResult keyResult = new ValidationResult(keyValuePairDefiniteRule.getKeyRule(), true);
            ValidationResult keyValuePairResult;
            if (keyValuePairDefiniteRule.getValueRule() != null) {
               ValidationResult valueResult = Validator.validate(keyValuePairDefiniteRule.getValueRule(), valObject);
               keyValuePairResult = new ValidationResult(keyValuePairDefiniteRule, keyResult.isMatched() && valueResult.isMatched());
               keyValuePairResult.addComponentResult(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.KEY, keyResult);
               keyValuePairResult.addComponentResult(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.VALUE, valueResult);
            } else {
               keyValuePairResult = new ValidationResult(keyValuePairDefiniteRule, keyResult.isMatched());
               keyValuePairResult.addComponentResult(KeyValuePairDefinition.KEY_VALUE_PAIR_COMPONENT.KEY, keyResult);
            }

            this.getResult().addCollectionRuleResult(keyValuePairResult);
            return keyValuePairResult.isMatched();
         }
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
