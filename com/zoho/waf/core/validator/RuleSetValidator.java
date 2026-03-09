package com.zoho.waf.core.validator;

import com.zoho.waf.core.condition.LogicalExpression;
import com.zoho.waf.core.condition.LogicalOperator;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleErrorCode;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.rule.action.Action;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.core.validator.error.ValidatorErrorCode;
import com.zoho.waf.util.error.GeneralException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RuleSetValidator extends Validator {
   private static final Logger LOGGER = Logger.getLogger(RuleSetValidator.class.getName());
   protected RuleSet ruleSet;
   protected Object input;
   private Object parsedObject;

   public RuleSetValidator(RuleSet ruleSet, Object input) {
      super(ruleSet);
      this.ruleSet = ruleSet;
      this.input = input;
   }

   protected void parse() throws ParseException {
      this.parsedObject = this.input;
   }

   public Object getParsedObject() throws ParseException {
      if (this.parsedObject == null) {
         this.parse();
      }

      return this.parsedObject;
   }

   @Override
   public void validate() throws ValidationException, ParseException, RuleException {
      this.result = new ValidationResult(this.rule, false);
      boolean isMatched = this.iterateRules();
      if (isMatched) {
         if (this.result.getValidatedObject() == null) {
            this.result.setValidatedObject(this.getParsedObject());
         }

         this.result.setMatched(true);
      }

      super.validate();
   }

   public Map<Rule, ValidationResult> validateComponent(Component component) throws ValidationException, ParseException, RuleException {
      return null;
   }

   @Override
   public void validateAction() throws ValidationException {
      if (this.rule.getActions() != null) {
         List<Action> actions;
         if (this.result.isMatched()) {
            actions = this.rule.getTrueActions();
         } else {
            actions = this.rule.getFalseActions();
         }

         for (Action action : actions) {
            try {
               action.doAction(this.input, this.rule, this.result);
            } catch (GeneralException var5) {
               throw new ValidationException(ValidatorErrorCode.ERROR_VALIDATION_ACTION).setCause(var5);
            }
         }
      }
   }

   protected boolean iterateRules() throws ValidationException, ParseException, RuleException {
      Boolean isMatched = null;
      LogicalExpression expression = this.ruleSet.getLogicalExpression();
      if (expression != null) {
         isMatched = this.checkExpression(expression);
         if (!isMatched) {
            return false;
         }
      } else {
         for (Rule rule : this.ruleSet.getRules()) {
            isMatched = this.checkRule(rule);
            if (this.isValidMatch(isMatched)) {
               return isMatched;
            }
         }
      }

      if (isMatched == null) {
         LOGGER.log(Level.WARNING, "Rulset : {0} is Invalid ", this.ruleSet);
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      } else {
         return isMatched;
      }
   }

   protected final boolean checkRule(Rule rule) throws ValidationException, ParseException, RuleException {
      if (rule != null) {
         return this.validateRule(rule);
      } else if (this.ruleSet.isLearningModeEnabled()) {
         try {
            this.ruleSet.update(this.getParsedObject());
            return true;
         } catch (RuleException var3) {
            LOGGER.log(
               Level.SEVERE, "Rule learning failed at rule set \"{0}\" rule iteration. Exception: {1}", new Object[]{this.ruleSet.getName(), var3.getMessage()}
            );
            throw new ValidationException(ValidatorErrorCode.RULE_LEARNING_FAILED, var3);
         }
      } else {
         LOGGER.log(Level.WARNING, "Rule : {0} of following RuleSet : {1} is Invalid", new Object[]{rule, this.ruleSet});
         throw new RuleException(RuleErrorCode.INVALID_RULE);
      }
   }

   protected boolean validateRule(Rule rule) throws ValidationException, ParseException, RuleException {
      ValidationResult ruleResult = ValueValidator.validate(rule, this.getParsedObject());
      this.result.addCollectionRuleResult(ruleResult);
      return ruleResult.isMatched();
   }

   boolean isValidMatch(boolean isMatched) {
      return LogicalOperator.AND.equals(this.ruleSet.getLogicalOperator()) && !isMatched
         || LogicalOperator.OR.equals(this.ruleSet.getLogicalOperator()) && isMatched;
   }

   private boolean checkExpression(LogicalExpression expression) throws ValidationException, ParseException, RuleException {
      LogicalOperator logicalOperator = expression.getLogicalOperator();
      if (logicalOperator == null) {
         ValueRule conditionRule = (ValueRule)expression.getCondition();
         Validator validator = conditionRule.getRuleEngineManager().getValidatorInstance(conditionRule, this.getParsedObject());
         validator.validate();
         this.result.addCollectionRuleResult(validator.getResult());
         return validator.getResult().isMatched();
      } else {
         boolean lMatch = this.checkExpression(expression.getLeftExpr());
         if ((!LogicalOperator.AND.equals(logicalOperator) || lMatch) && (!LogicalOperator.OR.equals(logicalOperator) || !lMatch)) {
            boolean rMatch = this.checkExpression(expression.getRightExpr());
            switch (logicalOperator) {
               case AND:
                  return lMatch && rMatch;
               case OR:
                  return lMatch || rMatch;
               default:
                  LOGGER.log(Level.WARNING, "Expression : {0} of following RuleSet : {1} is Invalid", new Object[]{expression, this.ruleSet});
                  throw new RuleException(RuleErrorCode.INVALID_RULE);
            }
         } else {
            return lMatch;
         }
      }
   }
}
